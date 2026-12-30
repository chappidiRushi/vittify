package com.reddy.vittify.data.backup

import android.content.Context
import android.net.Uri
import android.util.Log
import com.google.gson.GsonBuilder
import androidx.room.withTransaction
import com.reddy.vittify.data.database.VittifyDatabase
import com.reddy.vittify.data.database.entity.*
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.WebhookRepository
import com.reddy.vittify.data.preferences.NavigationBarStyle
import com.reddy.vittify.data.preferences.AppFont
import com.reddy.vittify.data.preferences.ThemeStyle
import com.reddy.vittify.data.preferences.AccentColor
import com.reddy.vittify.data.preferences.AppIcon
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import java.io.BufferedReader
import java.io.InputStreamReader
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import java.util.zip.ZipInputStream
import java.io.FileOutputStream
import java.io.File
import java.math.BigDecimal
import com.reddy.vittify.data.backup.importwizard.parsers.ImportParserUtils
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupImporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: VittifyDatabase,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val webhookRepository: WebhookRepository,
    private val p2pPreferences: P2pSyncPreferencesRepository,
    private val transactionBalanceService: dagger.Lazy<com.reddy.vittify.domain.service.TransactionBalanceService>
) {

    private val gson = GsonBuilder()
        .setDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
        .registerTypeAdapter(LocalDateTime::class.java, LocalDateTimeTypeAdapter())
        .registerTypeAdapter(LocalDate::class.java, LocalDateTypeAdapter())
        .registerTypeAdapter(BigDecimal::class.java, BigDecimalTypeAdapter())
        .registerTypeAdapter(String::class.java, FlexibleStringTypeAdapter())
        .registerTypeAdapter(DatabaseSnapshot::class.java, DatabaseSnapshotDeserializer())
        .create()

    /**
     * Import backup from a file URI
     */
    suspend fun importBackup(
        uri: Uri,
        strategy: ImportStrategy = ImportStrategy.MERGE
    ): ImportResult = withContext(Dispatchers.IO) {
        importBackup(uri, strategy, SelectiveImportFilter.ALL)
    }

    suspend fun importBackup(
        uri: Uri,
        strategy: ImportStrategy,
        filter: SelectiveImportFilter
    ): ImportResult = withContext(Dispatchers.IO) {
        try {
            // Read and parse the backup file
            val backup = readBackupFile(uri) ?: return@withContext ImportResult.Error("Failed to read backup file")

            // Validate backup version
            if (!isCompatibleVersion(backup)) {
                return@withContext ImportResult.Error("Incompatible backup version")
            }

            val partnerId = p2pPreferences.getPartnerUserId()
            val clusterId = p2pPreferences.getClusterId()
            val isPaired = !partnerId.isNullOrBlank() || !clusterId.isNullOrBlank() || p2pPreferences.isCoupleTrackingEnabled()
            val currentDeviceId = p2pPreferences.getDeviceId()
            val existingLocalTxnCount = database.transactionDao().getAllTransactionsIncludingDeleted().first()
                .count {
                    !it.isDeleted && com.reddy.vittify.data.sync.model.isLocalOwnerRecord(
                        ownerId = it.ownerId,
                        myDeviceId = currentDeviceId,
                        partnerDeviceId = partnerId
                    )
                }
            val existingLocalAccCount = database.accountBalanceDao().getAllBalances().first()
                .count {
                    com.reddy.vittify.data.sync.model.isLocalOwnerRecord(
                        ownerId = it.ownerId,
                        myDeviceId = currentDeviceId,
                        partnerDeviceId = partnerId
                    )
                }
            val hasExistingLocalData = (existingLocalTxnCount > 0 || existingLocalAccCount > 0)

            val targetOwnerId: String = if (!hasExistingLocalData && !isPaired) {
                val backupOwnerId = backup.metadata.ownerId?.trim()?.ifBlank { null }
                    ?: findDominantOwnerId(backup)?.trim()?.ifBlank { null }
                if (!backupOwnerId.isNullOrBlank()) {
                    Log.d("BackupImporter", "Restoring owner ID from backup: $backupOwnerId (was $currentDeviceId)")
                    p2pPreferences.setDeviceId(backupOwnerId)
                    backupOwnerId
                } else {
                    currentDeviceId
                }
            } else {
                Log.d("BackupImporter", "Retaining current device ID ($currentDeviceId) for restored records")
                currentDeviceId
            }

            // Import based on strategy
            val result = when (strategy) {
                ImportStrategy.REPLACE_ALL -> replaceAllData(backup, targetOwnerId)
                ImportStrategy.MERGE -> mergeData(backup, targetOwnerId)
                ImportStrategy.SELECTIVE -> selectiveImport(backup, filter, targetOwnerId)
            }

            // Run post-import migration to map NanoIDs and link legacy account transactions
            runPostImportMigrations()

            if (result is ImportResult.Success &&
                (strategy == ImportStrategy.REPLACE_ALL || result.importedTransactions > 0 || result.importedCategories > 0)
            ) {
                p2pPreferences.setInitialDataSeeded(false)
            }

            result
        } catch (e: Exception) {
            Log.e("BackupImporter", "Import failed", e)
            ImportResult.Error("Import failed: ${e.message}")
        }
    }

    suspend fun readBackup(uri: Uri, extractFiles: Boolean = false): VittifyBackup? =
        readBackupFile(uri, extractFiles)

    suspend fun extractBackupFiles(uri: Uri) = withContext(Dispatchers.IO) {
        readBackupFile(uri, extractFiles = true)
    }

    suspend fun restorePreferences(preferences: PreferencesSnapshot?) = importPreferences(preferences)

    suspend fun restoreWebhookProfiles(profiles: List<WebhookProfileBackup>) {
        if (profiles.isEmpty()) return
        val baseCurrency = userPreferencesRepository.baseCurrency.first()
        profiles.forEach { profile ->
            webhookRepository.saveProfile(profile.toDraft(baseCurrency))
        }
    }

    /**
     * Read and parse backup file (ZIP or JSON).
     * When [extractFiles] is false (e.g. previewing in Import Wizard), no files are written to filesDir.
     */
    private suspend fun readBackupFile(uri: Uri, extractFiles: Boolean = true): VittifyBackup? {
        return withContext(Dispatchers.IO) {
            val isZip = context.contentResolver.openInputStream(uri)?.use { stream ->
                val header = ByteArray(2)
                val read = stream.read(header)
                read == 2 && header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte()
            } ?: throw Exception("Failed to open backup file")

            if (isZip) {
                context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    val zipInput = ZipInputStream(inputStream)
                    var backup: VittifyBackup? = null
                    var entry = zipInput.nextEntry

                    val attachmentsDir = File(context.filesDir, "attachments")
                    val profileDir = File(context.filesDir, "profile")

                    while (entry != null) {
                        val name = entry.name
                        if (name == "backup.json") {
                            val bytes = zipInput.readBytes()
                            val content = String(bytes, Charsets.UTF_8)
                            backup = try {
                                gson.fromJson(content, VittifyBackup::class.java)?.also { parsed ->
                                    verifyChecksumIfPresent(content, parsed)
                                }
                            } catch (e: SecurityException) {
                                throw e
                            } catch (e: Exception) {
                                throw IllegalArgumentException("Malformed backup.json in archive: ${e.message}", e)
                            }
                        } else if (extractFiles && name.startsWith("attachments/") && !entry.isDirectory) {
                            val fileName = File(name).name
                            if (fileName.isNotBlank()) {
                                if (!attachmentsDir.exists()) attachmentsDir.mkdirs()
                                val outFile = File(attachmentsDir, fileName)
                                FileOutputStream(outFile).use { output ->
                                    zipInput.copyTo(output)
                                }
                            }
                        } else if (extractFiles && name.startsWith("profile/") && !entry.isDirectory) {
                            val fileName = File(name).name
                            if (fileName.isNotBlank()) {
                                if (!profileDir.exists()) profileDir.mkdirs()
                                val outFile = File(profileDir, fileName)
                                FileOutputStream(outFile).use { output ->
                                    zipInput.copyTo(output)
                                }
                            }
                        }
                        zipInput.closeEntry()
                        entry = zipInput.nextEntry
                    }

                    return@withContext backup
                        ?: throw IllegalArgumentException("Backup archive does not contain backup.json")
                } ?: throw Exception("Failed to read backup archive")
            }

            // Legacy JSON handling
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                val reader = BufferedReader(InputStreamReader(inputStream))
                val content = reader.readText()
                gson.fromJson(content, VittifyBackup::class.java)?.also { parsed ->
                    verifyChecksumIfPresent(content, parsed)
                }
            } ?: throw Exception("Failed to read backup file")
        }
    }

    private fun verifyChecksumIfPresent(rawJson: String, backup: VittifyBackup) {
        val rawChecksum: String? = backup.checksum
        val expectedChecksum = rawChecksum?.trim().orEmpty()
        if (expectedChecksum.isBlank()) return

        val canonicalRaw = rawJson.replaceFirst(
            Regex("""("_checksum"\s*:\s*)"${Regex.escape(rawChecksum!!)}""""),
            """$1"""""
        )
        val digest = MessageDigest.getInstance("SHA-256")
        if (canonicalRaw != rawJson) {
            val rawHash = digest.digest(canonicalRaw.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            if (rawHash.equals(expectedChecksum, ignoreCase = true)) return
        }

        // Fallback to pretty-printed canonical serialization in case whitespace was reformatted
        val prettyGson = GsonBuilder()
            .setPrettyPrinting()
            .setDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
            .registerTypeAdapter(LocalDateTime::class.java, LocalDateTimeTypeAdapter())
            .registerTypeAdapter(LocalDate::class.java, LocalDateTypeAdapter())
            .registerTypeAdapter(BigDecimal::class.java, BigDecimalTypeAdapter())
            .create()
        val prettyCanonical = prettyGson.toJson(backup.copy(checksum = ""))
        val prettyHash = MessageDigest.getInstance("SHA-256")
            .digest(prettyCanonical.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        if (!prettyHash.equals(expectedChecksum, ignoreCase = true)) {
            throw SecurityException("Backup integrity check failed: checksum mismatch. File may be corrupted or tampered with.")
        }
    }

    /**
     * Check if backup version is compatible
     */
    private fun isCompatibleVersion(backup: VittifyBackup): Boolean {
        // For now, accept all v1.x backups
        return backup.format.startsWith("Vittify Backup v1")
    }

    private fun findDominantOwnerId(backup: VittifyBackup): String? {
        val partnerId = p2pPreferences.getPartnerUserId()
        val txns = backup.database.transactions ?: emptyList()
        val accounts = backup.database.accountBalances ?: emptyList()

        val candidateOwners = (txns.map { it.ownerId } + accounts.map { it.ownerId })
            .filter { it.isNotBlank() && (partnerId.isNullOrBlank() || it != partnerId) }
            .groupingBy { it }
            .eachCount()

        return candidateOwners.maxByOrNull { it.value }?.key
    }

    /**
     * Replace all existing data with backup data
     */
    private suspend fun replaceAllData(backup: VittifyBackup, targetOwnerId: String): ImportResult {
        var importedTransactions = 0
        var importedCategories = 0

        return database.withTransaction {
            try {
                val backupCategories = backup.database.categories ?: emptyList()
                val myDeviceId = p2pPreferences.getDeviceId()
                val partnerId = p2pPreferences.getPartnerUserId()
                val preservePartnerRows = !partnerId.isNullOrBlank() || p2pPreferences.isCoupleTrackingEnabled()

                // Clear existing local data (preserve paired partner data so Replace-All never wipes partner records)
                if (preservePartnerRows) {
                    val isLocal: (String) -> Boolean = { owner ->
                        com.reddy.vittify.data.sync.model.isLocalOwnerRecord(owner, myDeviceId, partnerId)
                    }
                    val localTxIds = database.transactionDao().getAllTransactionsIncludingDeleted().first()
                        .filter { isLocal(it.ownerId) }
                        .map { it.id }
                    localTxIds.chunked(500).forEach { chunk ->
                        database.transactionDao().deleteTransactionsByIds(chunk)
                    }
                    database.cardDao().getAllCards().first()
                        .filter { isLocal(it.ownerId) }
                        .forEach { database.cardDao().deleteCard(it) }
                    database.accountBalanceDao().getAllBalances().first()
                        .filter { isLocal(it.ownerId) }
                        .forEach { database.accountBalanceDao().deleteBalance(it) }
                    database.subscriptionDao().getAllSubscriptions().first()
                        .filter { isLocal(it.ownerId) }
                        .forEach { database.subscriptionDao().deleteSubscription(it) }
                    database.budgetDao().getAllBudgets().first()
                        .filter { isLocal(it.ownerId) }
                        .forEach { b ->
                            database.budgetDao().deleteBudgetTagsForBudget(b.id)
                            database.budgetDao().deleteScopeCategoriesForBudget(b.id)
                            database.budgetDao().deleteCategoryLimitsForBudget(b.id)
                            database.budgetDao().deleteBudget(b.id)
                        }
                    database.personLedgerDao().getAllEntriesSync()
                        .filter { isLocal(it.ownerId) }
                        .forEach { database.personLedgerDao().deleteEntryById(it.id) }
                    database.tagDao().getAllTagsSync()
                        .filter { isLocal(it.ownerId) }
                        .forEach { database.tagDao().deleteTagById(it.id) }
                } else {
                    database.transactionDao().deleteAllTransactions()
                    database.cardDao().deleteAllCards()
                    database.accountBalanceDao().deleteAllBalances()
                    database.subscriptionDao().deleteAllSubscriptions()
                    database.budgetDao().deleteAllBudgets()
                    database.transactionItemDao().deleteAllItems()
                    database.personLedgerDao().deleteAllEntries()
                    database.budgetDao().deleteAllBudgetTags()
                    database.budgetDao().deleteAllScopeCategories()
                    database.tagDao().deleteAllTransactionItemTags()
                    database.tagDao().deleteAllTransactionTags()
                    database.tagDao().deleteAllTags()
                }
                database.merchantMappingDao().deleteAllMappings()
                database.unrecognizedSmsDao().purgeAll()
                database.ruleDao().deleteAllRules()
                database.ruleApplicationDao().deleteAllApplications()
                database.exchangeRateDao().deleteAllRates()

                val categoryIdMap = mutableMapOf<Long, Long>()
                val validCategoryIds = mutableSetOf<Long>()

                if (backupCategories.isNotEmpty()) {
                    database.categoryDao().deleteAllCategories()
                    backupCategories.forEach { category ->
                        val sanitized = category.sanitize()
                        val existingByName = database.categoryDao().getCategoryByName(sanitized.name)
                        if (existingByName == null) {
                            val rowId = database.categoryDao().insertCategory(sanitized)
                            val insertedId = if (rowId > 0L) rowId else sanitized.id
                            if (sanitized.id != 0L) categoryIdMap[sanitized.id] = insertedId
                            validCategoryIds.add(insertedId)
                            importedCategories++
                        } else {
                            if (sanitized.id != 0L) categoryIdMap[sanitized.id] = existingByName.id
                            validCategoryIds.add(existingByName.id)
                        }
                    }

                    // Import subcategories only if their parent category exists
                    (backup.database.subcategories ?: emptyList()).forEach { subcategory ->
                        val sanitized = subcategory.sanitize()
                        val resolvedCatId = categoryIdMap[sanitized.categoryId]
                            ?: sanitized.categoryId.takeIf { it in validCategoryIds }
                            ?: return@forEach
                        database.subcategoryDao().insertSubcategory(sanitized.copy(categoryId = resolvedCatId))
                    }
                } else {
                    // Partial backup (e.g. includeProfileData = false): preserve existing system categories
                    database.subcategoryDao().deleteNonSystemSubcategories()
                    database.categoryDao().deleteNonSystemCategories()
                    val existingCats = database.categoryDao().getAllCategories().first()
                    existingCats.forEach { validCategoryIds.add(it.id) }
                    (backup.database.subcategories ?: emptyList()).forEach { subcategory ->
                        val sanitized = subcategory.sanitize()
                        if (sanitized.categoryId in validCategoryIds) {
                            database.subcategoryDao().insertSubcategory(sanitized)
                        }
                    }
                }

                // Import account balances
                val accountIdMap = mutableMapOf<String, String>()
                val insertedBalances = (backup.database.accountBalances ?: emptyList())
                    .map { it.sanitize() }
                    .groupBy { it.bankName to it.accountLast4 }
                    .values
                    .mapNotNull { group ->
                        val chosen = group.maxByOrNull { it.timestamp } ?: return@mapNotNull null
                        val finalId = chosen.id.ifBlank { com.reddy.vittify.utils.NanoId.generate() }
                        val toInsert = chosen.copy(id = finalId, ownerId = targetOwnerId)
                        database.accountBalanceDao().insertBalance(toInsert)
                        group.forEach { b ->
                            if (b.id.isNotBlank()) {
                                accountIdMap[b.id] = finalId
                            }
                        }
                        toInsert
                    }
                val accountsByLast4 = insertedBalances
                    .filter { it.accountLast4.isNotBlank() }
                    .groupBy { it.accountLast4 }

                // Import cards
                (backup.database.cards ?: emptyList()).forEach { card ->
                    database.cardDao().insertCard(card.sanitize().copy(ownerId = targetOwnerId))
                }

                // Import transactions and track old -> new ID mapping for child rows
                val transactionIdMap = mutableMapOf<Long, Long>()
                val validTransactionIds = mutableSetOf<Long>()
                (backup.database.transactions ?: emptyList()).forEach { transaction ->
                    val sanitized = transaction.sanitize()
                    val fromAcc = sanitized.fromAccount?.let { resolveAccountByLast4(accountsByLast4[it], sanitized.smsBody) }
                    val toAcc = sanitized.toAccount?.let { resolveAccountByLast4(accountsByLast4[it], sanitized.smsBody) }

                    val mappedAccountId = (sanitized.accountId?.let { accountIdMap[it] } ?: sanitized.accountId)
                        ?.takeIf { it.isNotBlank() }
                        ?: fromAcc?.id
                        ?: toAcc?.id

                    val mappedFromAccountId = (sanitized.fromAccountId?.let { accountIdMap[it] } ?: sanitized.fromAccountId)
                        ?.takeIf { it.isNotBlank() }
                        ?: fromAcc?.id

                    val mappedToAccountId = (sanitized.toAccountId?.let { accountIdMap[it] } ?: sanitized.toAccountId)
                        ?.takeIf { it.isNotBlank() }
                        ?: toAcc?.id

                    val insertedRowId = database.transactionDao().insertTransaction(
                        sanitized.copy(
                            merchantName = ImportParserUtils.resolveImportedMerchantName(
                                rawMerchant = sanitized.merchantName,
                                subcategory = sanitized.subcategory,
                                category = sanitized.category
                            ),
                            accountId = mappedAccountId,
                            fromAccountId = mappedFromAccountId,
                            toAccountId = mappedToAccountId,
                            ownerId = targetOwnerId
                        )
                    )
                    val finalTxnId = if (insertedRowId > 0L) insertedRowId else sanitized.id
                    if (finalTxnId > 0L) {
                        if (sanitized.id != 0L) transactionIdMap[sanitized.id] = finalTxnId
                        validTransactionIds.add(finalTxnId)
                    }
                    importedTransactions++
                }

                // Import transaction items only when parent transaction exists (track oldItemId -> newItemId)
                val itemIdMap = mutableMapOf<Long, Long>()
                val validItemIds = mutableSetOf<Long>()
                (backup.database.transactionItems ?: emptyList()).forEach { item ->
                    val sanitized = item.sanitize()
                    val resolvedTxId = transactionIdMap[sanitized.transactionId]
                        ?: sanitized.transactionId.takeIf { it in validTransactionIds }
                        ?: return@forEach
                    val insertedItemId = database.transactionItemDao().insertItem(sanitized.copy(id = 0, transactionId = resolvedTxId))
                    if (insertedItemId > 0L) {
                        if (sanitized.id != 0L) itemIdMap[sanitized.id] = insertedItemId
                        validItemIds.add(insertedItemId)
                    }
                }

                // Import tags & people with old -> new ID remapping
                val tagIdMap = importTagsWithMerge(
                    tags = backup.database.tags ?: emptyList(),
                    targetOwnerId = targetOwnerId
                )

                // Import transaction tags & split item tags
                val txTagRefs = (backup.database.transactionTags ?: emptyList()).mapNotNull { ref ->
                    val newTxId = transactionIdMap[ref.transactionId] ?: ref.transactionId.takeIf { it in validTransactionIds } ?: return@mapNotNull null
                    val newTagId = tagIdMap[ref.tagId] ?: return@mapNotNull null
                    TransactionTagEntity(newTxId, newTagId)
                }
                if (txTagRefs.isNotEmpty()) database.tagDao().insertTransactionTags(txTagRefs)

                val itemTagRefs = (backup.database.transactionItemTags ?: emptyList()).mapNotNull { ref ->
                    val newItemId = itemIdMap[ref.transactionItemId] ?: ref.transactionItemId.takeIf { it in validItemIds } ?: return@mapNotNull null
                    val newTagId = tagIdMap[ref.tagId] ?: return@mapNotNull null
                    TransactionItemTagEntity(newItemId, newTagId)
                }
                if (itemTagRefs.isNotEmpty()) database.tagDao().insertTransactionItemTags(itemTagRefs)

                // Import subscriptions
                (backup.database.subscriptions ?: emptyList()).forEach { subscription ->
                    database.subscriptionDao().insertSubscription(subscription.sanitize().copy(ownerId = targetOwnerId))
                }

                // Import merchant mappings
                (backup.database.merchantMappings ?: emptyList()).forEach { mapping ->
                    database.merchantMappingDao().insertMapping(mapping.sanitize())
                }

                // Import unrecognized SMS
                (backup.database.unrecognizedSms ?: emptyList()).forEach { sms ->
                    database.unrecognizedSmsDao().insert(sms.sanitize().copy(isDeleted = false))
                }

                // Import exchange rates
                (backup.database.exchangeRates ?: emptyList()).forEach { rate ->
                    database.exchangeRateDao().insertExchangeRate(rate.sanitize())
                }

                // Import budgets and track valid budget IDs for limits (remap accountIds!)
                val budgetIdMap = mutableMapOf<Long, Long>()
                val validBudgetIds = mutableSetOf<Long>()
                (backup.database.budgets ?: emptyList()).forEach { budget ->
                    val sanitized = budget.sanitize()
                    val remappedAccounts = sanitized.accountIds.map { ref -> accountIdMap[ref] ?: ref }
                    val finalBudget = sanitized.copy(accountIds = remappedAccounts, ownerId = targetOwnerId)
                    val rowId = database.budgetDao().insertBudget(finalBudget)
                    val finalBudgetId = if (rowId > 0L) rowId else sanitized.id
                    if (sanitized.id != 0L) budgetIdMap[sanitized.id] = finalBudgetId
                    validBudgetIds.add(finalBudgetId)
                }

                (backup.database.budgetCategoryLimits ?: emptyList()).forEach { limit ->
                    val resolvedBudgetId = budgetIdMap[limit.budgetId]
                        ?: limit.budgetId.takeIf { it in validBudgetIds }
                        ?: return@forEach
                    database.budgetDao().insertCategoryLimit(limit.copy(budgetId = resolvedBudgetId))
                }

                // Import budget scope tags and categories
                val budgetTagRefs = (backup.database.budgetTags ?: emptyList()).mapNotNull { ref ->
                    val resolvedBudgetId = budgetIdMap[ref.budgetId] ?: ref.budgetId.takeIf { it in validBudgetIds } ?: return@mapNotNull null
                    val resolvedTagId = tagIdMap[ref.tagId] ?: return@mapNotNull null
                    BudgetTagEntity(resolvedBudgetId, resolvedTagId)
                }
                if (budgetTagRefs.isNotEmpty()) database.budgetDao().insertBudgetTags(budgetTagRefs)

                val budgetScopeCats = (backup.database.budgetScopeCategories ?: emptyList()).mapNotNull { scope ->
                    val sanitized = scope.sanitize()
                    val resolvedBudgetId = budgetIdMap[sanitized.budgetId] ?: sanitized.budgetId.takeIf { it in validBudgetIds } ?: return@mapNotNull null
                    sanitized.copy(id = 0, budgetId = resolvedBudgetId)
                }
                if (budgetScopeCats.isNotEmpty()) database.budgetDao().insertScopeCategories(budgetScopeCats)

                // Import person ledger entries (two-pass so settledEntryId remaps cleanly)
                importPersonLedgerEntriesWithMerge(
                    entries = backup.database.personLedgerEntries ?: emptyList(),
                    tagIdMap = tagIdMap,
                    transactionIdMap = transactionIdMap,
                    itemIdMap = itemIdMap,
                    targetOwnerId = targetOwnerId
                )

                // Import rules and rule applications only when both rule & transaction exist
                val validRuleIds = mutableSetOf<String>()
                (backup.database.rules ?: emptyList()).forEach { rule ->
                    val sanitized = rule.sanitize()
                    database.ruleDao().insertRule(sanitized)
                    validRuleIds.add(sanitized.id)
                }

                (backup.database.ruleApplications ?: emptyList()).forEach { app ->
                    val sanitized = app.sanitize()
                    if (sanitized.ruleId !in validRuleIds) return@forEach
                    val oldTxId = sanitized.transactionId.toLongOrNull() ?: return@forEach
                    val resolvedTxId = transactionIdMap[oldTxId]
                        ?: oldTxId.takeIf { it in validTransactionIds }
                        ?: return@forEach
                    database.ruleApplicationDao().insertApplication(
                        sanitized.copy(transactionId = resolvedTxId.toString())
                    )
                }

                val webhookProfiles = backup.database.webhookProfiles ?: emptyList()
                if (webhookProfiles.isNotEmpty()) {
                    val baseCurrency = userPreferencesRepository.baseCurrency.first()
                    webhookProfiles.forEach { profile ->
                        webhookRepository.saveProfile(profile.toDraft(baseCurrency))
                    }
                }

                // Import preferences
                backup.preferences?.let { importPreferences(it) }

                ImportResult.Success(
                    importedTransactions = importedTransactions,
                    importedCategories = importedCategories,
                    skippedDuplicates = 0
                )
            } catch (e: Exception) {
                throw e
            }
        }
    }

    /**
     * Merge backup data with existing data
     */
    private suspend fun mergeData(backup: VittifyBackup, targetOwnerId: String): ImportResult {
        var importedTransactions = 0
        var importedCategories = 0
        var skippedDuplicates = 0

        return database.withTransaction {
            try {
                // Build identity lookup maps — UUID takes priority, smsBody is the fallback
                // for backups that pre-date the UUID column.
                val myDeviceId = p2pPreferences.getDeviceId()
                val partnerId = p2pPreferences.getPartnerUserId()
                val localTransactions = database.transactionDao()
                    .getAllTransactionsIncludingDeleted().first()
                    .filter {
                        com.reddy.vittify.data.sync.model.isLocalOwnerRecord(it.ownerId, myDeviceId, partnerId)
                    }
                val existingByUuid = localTransactions
                    .filter { it.uuid.isNotBlank() }
                    .associateBy { it.uuid }
                val existingBySmsBody = localTransactions
                    .filter { !it.smsBody.isNullOrBlank() && it.smsBody != "[REDACTED]" }
                    .associateBy { it.smsBody!! }

                val existingCategories = database.categoryDao()
                    .getAllCategories().first()
                    .map { it.name }
                    .toSet()

                // Mapping to track OldCategoryID -> NewCategoryID for subcategories
                val categoryIdMap = mutableMapOf<Long, Long>()

                // Import categories (merge by name)
                (backup.database.categories ?: emptyList()).forEach { category ->
                    val sanitizedCategory = category.sanitize()
                    val existingCategory = database.categoryDao().getCategoryByName(sanitizedCategory.name)
                    if (existingCategory == null) {
                        // Generate new ID for imported category
                        val newCategory = sanitizedCategory.copy(id = 0)
                        val newId = database.categoryDao().insertCategory(newCategory)
                        categoryIdMap[sanitizedCategory.id] = newId
                        importedCategories++
                    } else {
                        categoryIdMap[sanitizedCategory.id] = existingCategory.id
                    }
                }

                // Import subcategories (merge by name within category)
                (backup.database.subcategories ?: emptyList()).forEach { subcategory ->
                    val sanitizedSubcategory = subcategory.sanitize()
                    val newCategoryId = categoryIdMap[sanitizedSubcategory.categoryId] ?: return@forEach
                    val existingSubcategories = database.subcategoryDao().getSubcategoriesByCategoryId(newCategoryId).first()
                    val alreadyExists = existingSubcategories.any { it.name == sanitizedSubcategory.name }

                    if (!alreadyExists) {
                        val newSubcategory = sanitizedSubcategory.copy(id = 0, categoryId = newCategoryId)
                        database.subcategoryDao().insertSubcategory(newSubcategory)
                    }
                }

                // Import accounts and cards before transactions to resolve and remap account references
                val accountsWithBackupBalance = mutableSetOf<String>()
                val accountIdMap = importAccountBalancesWithMerge(
                    balances = backup.database.accountBalances ?: emptyList(),
                    targetOwnerId = targetOwnerId,
                    accountsWithBackupBalance = accountsWithBackupBalance
                )
                importCardsWithMerge(backup.database.cards ?: emptyList(), targetOwnerId)

                val accountsInDb = database.accountBalanceDao().getAllBalances().first()
                    .filter {
                        com.reddy.vittify.data.sync.model.isLocalOwnerRecord(
                            ownerId = it.ownerId,
                            myDeviceId = myDeviceId,
                            partnerDeviceId = partnerId
                        )
                    }
                val accountsByLast4 = accountsInDb
                    .filter { it.accountLast4.isNotBlank() }
                    .groupBy { it.accountLast4 }

                // Mapping to track OldTransactionID -> (NewTransactionID, shouldImportItems)
                val transactionIdMap = mutableMapOf<Long, Long>()
                val txnItemsActionMap = mutableMapOf<Long, Pair<Long, Boolean>>()
                val newlyInsertedTxns = mutableListOf<TransactionEntity>()
                val updatedTxnsForRecalc = mutableListOf<Pair<TransactionEntity, TransactionEntity>>()

                // Import transactions — UUID-first identity, smsBody fallback
                (backup.database.transactions ?: emptyList()).forEach { backupTxn ->
                    val sanitizedTxn = backupTxn.sanitize()
                    val fromAcc = sanitizedTxn.fromAccount?.let { resolveAccountByLast4(accountsByLast4[it], sanitizedTxn.smsBody) }
                    val toAcc = sanitizedTxn.toAccount?.let { resolveAccountByLast4(accountsByLast4[it], sanitizedTxn.smsBody) }

                    // Remap account IDs using the accountIdMap or unambiguous accountLast4
                    val mappedAccountId = (sanitizedTxn.accountId?.let { accountIdMap[it] } ?: sanitizedTxn.accountId)
                        ?.takeIf { it.isNotBlank() }
                        ?: fromAcc?.id
                        ?: toAcc?.id

                    val mappedFromAccountId = (sanitizedTxn.fromAccountId?.let { accountIdMap[it] } ?: sanitizedTxn.fromAccountId)
                        ?.takeIf { it.isNotBlank() }
                        ?: fromAcc?.id

                    val mappedToAccountId = (sanitizedTxn.toAccountId?.let { accountIdMap[it] } ?: sanitizedTxn.toAccountId)
                        ?.takeIf { it.isNotBlank() }
                        ?: toAcc?.id

                    val preparedTxn = sanitizedTxn.copy(
                        merchantName = ImportParserUtils.resolveImportedMerchantName(
                            rawMerchant = sanitizedTxn.merchantName,
                            subcategory = sanitizedTxn.subcategory,
                            category = sanitizedTxn.category
                        ),
                        accountId = mappedAccountId,
                        fromAccountId = mappedFromAccountId,
                        toAccountId = mappedToAccountId
                    )

                    // Look up by UUID first (stable identity), then fall back to raw (non-redacted) smsBody
                    val existingTxn = when {
                        preparedTxn.uuid.isNotBlank() -> existingByUuid[preparedTxn.uuid]
                        !preparedTxn.smsBody.isNullOrBlank() && preparedTxn.smsBody != "[REDACTED]" -> existingBySmsBody[preparedTxn.smsBody]
                        else -> null
                    }
                    if (existingTxn == null) {
                        // New transaction — ensure it gets a UUID and ownerId even if missing
                        val currentOwner = targetOwnerId.ifBlank { preparedTxn.ownerId.ifBlank { p2pPreferences.getDeviceId() } }
                        val newTransaction = preparedTxn.copy(
                            id = 0,
                            uuid = preparedTxn.uuid.ifBlank { UUID.randomUUID().toString() },
                            ownerId = currentOwner
                        )
                        val newId = database.transactionDao().insertTransaction(newTransaction)
                        transactionIdMap[backupTxn.id] = newId
                        txnItemsActionMap[backupTxn.id] = newId to true
                        newlyInsertedTxns.add(newTransaction.copy(id = newId))
                        importedTransactions++
                    } else {
                        transactionIdMap[backupTxn.id] = existingTxn.id
                        // Transaction exists locally. Should we update it with backup data?
                        val shouldUpdate = when {
                            preparedTxn.updatedAt.isAfter(existingTxn.updatedAt) -> true
                            preparedTxn.updatedAt.isAfter(preparedTxn.dateTime) &&
                                    !existingTxn.updatedAt.isAfter(existingTxn.dateTime) -> true
                            else -> false
                        }

                        if (shouldUpdate) {
                            // Preserve local id, UUID, and avoid overwriting existing account link with null
                            val updatedTxn = preparedTxn.copy(
                                id = existingTxn.id,
                                uuid = if (existingTxn.uuid.isNotBlank()) existingTxn.uuid
                                       else preparedTxn.uuid.ifBlank { UUID.randomUUID().toString() },
                                accountId = preparedTxn.accountId ?: existingTxn.accountId,
                                fromAccountId = preparedTxn.fromAccountId ?: existingTxn.fromAccountId,
                                toAccountId = preparedTxn.toAccountId ?: existingTxn.toAccountId,
                                ownerId = existingTxn.ownerId.ifBlank { targetOwnerId }
                            )
                            database.transactionDao().updateTransaction(updatedTxn)
                            database.transactionItemDao().deleteItemsForTransaction(existingTxn.id)
                            txnItemsActionMap[backupTxn.id] = existingTxn.id to true
                            updatedTxnsForRecalc.add(existingTxn to updatedTxn)
                            importedTransactions++
                        } else {
                            // Even if not updating, ensure existingTxn gets accountId linked if it was missing
                            if (existingTxn.accountId.isNullOrBlank() && !preparedTxn.accountId.isNullOrBlank()) {
                                database.transactionDao().updateTransaction(existingTxn.copy(
                                    accountId = preparedTxn.accountId,
                                    fromAccountId = preparedTxn.fromAccountId ?: existingTxn.fromAccountId,
                                    toAccountId = preparedTxn.toAccountId ?: existingTxn.toAccountId
                                ))
                            }
                            val existingItemCount = database.transactionItemDao().getItemsForTransactionSync(existingTxn.id).size
                            txnItemsActionMap[backupTxn.id] = existingTxn.id to (existingItemCount == 0)
                            skippedDuplicates++
                        }
                    }
                }

                // Apply balance effect for newly merged transactions on accounts whose balance was NOT replaced by backup snapshot
                newlyInsertedTxns.forEach { inserted ->
                    val primaryId = inserted.accountId ?: inserted.fromAccountId
                    val toId = inserted.toAccountId
                    val needsBalanceUpdate = (primaryId != null && primaryId !in accountsWithBackupBalance) ||
                        (inserted.transactionType == TransactionType.TRANSFER && toId != null && toId !in accountsWithBackupBalance)
                    if (needsBalanceUpdate) {
                        transactionBalanceService.get().applyTransaction(
                            transaction = inserted,
                            transactionId = inserted.id,
                            skipAccounts = accountsWithBackupBalance
                        )
                    }
                }
                updatedTxnsForRecalc.forEach { (oldTxn, newTxn) ->
                    val touchedAccounts = listOfNotNull(
                        oldTxn.accountId, oldTxn.fromAccountId, oldTxn.toAccountId,
                        newTxn.accountId, newTxn.fromAccountId, newTxn.toAccountId
                    )
                    if (touchedAccounts.any { it !in accountsWithBackupBalance }) {
                        transactionBalanceService.get().updateTransaction(oldTxn, newTxn)
                    }
                }

                // Import transaction items with re-parenting (skip orphans, never duplicate on skipped txns)
                val itemIdMap = mutableMapOf<Long, Long>()
                val refreshedTxIds = mutableSetOf<Long>()
                (backup.database.transactionItems ?: emptyList()).forEach { item ->
                    val action = txnItemsActionMap[item.transactionId] ?: return@forEach
                    val (newTxId, shouldInsertItems) = action
                    if (newTxId != 0L && shouldInsertItems) {
                        val newItemId = database.transactionItemDao().insertItem(item.sanitize().copy(id = 0, transactionId = newTxId))
                        if (item.id != 0L && newItemId > 0L) itemIdMap[item.id] = newItemId
                        refreshedTxIds.add(newTxId)
                    }
                }

                // Import tags & people (merge by ownerId + type + normalizedName)
                val tagIdMap = importTagsWithMerge(backup.database.tags ?: emptyList(), targetOwnerId)

                // Import transaction & item tags for newly inserted or updated transactions
                importTransactionTagsWithMerge(
                    txTags = backup.database.transactionTags ?: emptyList(),
                    itemTags = backup.database.transactionItemTags ?: emptyList(),
                    transactionIdMap = transactionIdMap,
                    txnItemsActionMap = txnItemsActionMap,
                    itemIdMap = itemIdMap,
                    tagIdMap = tagIdMap
                )

                // Import person ledger entries
                importPersonLedgerEntriesWithMerge(
                    entries = backup.database.personLedgerEntries ?: emptyList(),
                    tagIdMap = tagIdMap,
                    transactionIdMap = transactionIdMap,
                    itemIdMap = itemIdMap,
                    targetOwnerId = targetOwnerId
                )

                // Import rules (merge by name/ID)
                (backup.database.rules ?: emptyList()).forEach { rule ->
                    database.ruleDao().insertRule(rule.sanitize())
                }

                // Import rule applications only when both rule & transaction exist
                (backup.database.ruleApplications ?: emptyList()).forEach { app ->
                    val sanitized = app.sanitize()
                    if (database.ruleDao().getRuleById(sanitized.ruleId) == null) return@forEach
                    val newTxId = transactionIdMap[sanitized.transactionId.toLongOrNull() ?: -1L] ?: return@forEach
                    val newApp = sanitized.copy(transactionId = newTxId.toString())
                    database.ruleApplicationDao().insertApplication(newApp)
                }

                // Import other entities with duplicate checking
                importSubscriptionsWithMerge(backup.database.subscriptions ?: emptyList(), targetOwnerId)
                importMerchantMappingsWithMerge(backup.database.merchantMappings ?: emptyList())
                importBudgetsWithMerge(
                    budgets = backup.database.budgets ?: emptyList(),
                    limits = backup.database.budgetCategoryLimits ?: emptyList(),
                    budgetTags = backup.database.budgetTags ?: emptyList(),
                    scopeCategories = backup.database.budgetScopeCategories ?: emptyList(),
                    tagIdMap = tagIdMap,
                    targetOwnerId = targetOwnerId
                )
                importWebhookProfilesWithMerge(backup.database.webhookProfiles ?: emptyList())
                importExchangeRatesWithMerge(backup.database.exchangeRates ?: emptyList())

                // Import preferences (merge with existing)
                backup.preferences?.let { importPreferences(it) }

                ImportResult.Success(
                    importedTransactions = importedTransactions,
                    importedCategories = importedCategories,
                    skippedDuplicates = skippedDuplicates
                )
            } catch (e: Exception) {
                throw e
            }
        }
    }

    /**
     * Selective import: merge only the entity types selected in [filter].
     */
    private suspend fun selectiveImport(
        backup: VittifyBackup,
        filter: SelectiveImportFilter,
        targetOwnerId: String
    ): ImportResult {
        var importedTransactions = 0
        var importedCategories = 0
        var skippedDuplicates = 0

        return database.withTransaction {
            try {
                // Build identity lookup maps — UUID takes priority, smsBody is the fallback
                // for backups that pre-date the UUID column.
                val myDeviceId = p2pPreferences.getDeviceId()
                val partnerId = p2pPreferences.getPartnerUserId()
                val localTransactions = database.transactionDao()
                    .getAllTransactionsIncludingDeleted().first()
                    .filter {
                        com.reddy.vittify.data.sync.model.isLocalOwnerRecord(it.ownerId, myDeviceId, partnerId)
                    }
                val existingByUuid = localTransactions
                    .filter { it.uuid.isNotBlank() }
                    .associateBy { it.uuid }
                val existingBySmsBody = localTransactions
                    .filter { !it.smsBody.isNullOrBlank() && it.smsBody != "[REDACTED]" }
                    .associateBy { it.smsBody!! }

                val existingCategories = database.categoryDao()
                    .getAllCategories().first()
                    .map { it.name }
                    .toSet()

                val categoryIdMap = mutableMapOf<Long, Long>()

                if (filter.includeCategories) {
                    (backup.database.categories ?: emptyList()).forEach { category ->
                        val sanitizedCategory = category.sanitize()
                        val existingCategory = database.categoryDao().getCategoryByName(sanitizedCategory.name)
                        if (existingCategory == null) {
                            val newCategory = sanitizedCategory.copy(id = 0)
                            val newId = database.categoryDao().insertCategory(newCategory)
                            categoryIdMap[sanitizedCategory.id] = newId
                            importedCategories++
                        } else {
                            categoryIdMap[sanitizedCategory.id] = existingCategory.id
                        }
                    }
                } else if (filter.includeSubcategories) {
                    // Populate categoryIdMap from backup category names against existing DB categories
                    (backup.database.categories ?: emptyList()).forEach { category ->
                        val sanitized = category.sanitize()
                        database.categoryDao().getCategoryByName(sanitized.name)?.let { existing ->
                            categoryIdMap[sanitized.id] = existing.id
                        }
                    }
                }

                if (filter.includeSubcategories) {
                    (backup.database.subcategories ?: emptyList()).forEach { subcategory ->
                        val sanitizedSubcategory = subcategory.sanitize()
                        val newCategoryId = categoryIdMap[sanitizedSubcategory.categoryId] ?: return@forEach
                        val existingSubcategories = database.subcategoryDao()
                            .getSubcategoriesByCategoryId(newCategoryId).first()
                        val alreadyExists = existingSubcategories.any { it.name == sanitizedSubcategory.name }
                        if (!alreadyExists) {
                            val newSubcategory = sanitizedSubcategory.copy(id = 0, categoryId = newCategoryId)
                            database.subcategoryDao().insertSubcategory(newSubcategory)
                        }
                    }
                }

                // Import accounts and cards before transactions to resolve and remap account references
                val accountsWithBackupBalance = mutableSetOf<String>()
                val accountIdMap: Map<String, String> = if (filter.includeAccountBalances) {
                    importAccountBalancesWithMerge(
                        balances = backup.database.accountBalances ?: emptyList(),
                        targetOwnerId = targetOwnerId,
                        accountsWithBackupBalance = accountsWithBackupBalance
                    )
                } else {
                    emptyMap()
                }

                if (filter.includeCards) {
                    importCardsWithMerge(backup.database.cards ?: emptyList(), targetOwnerId)
                }

                val accountsInDb = database.accountBalanceDao().getAllBalances().first()
                    .filter {
                        com.reddy.vittify.data.sync.model.isLocalOwnerRecord(
                            ownerId = it.ownerId,
                            myDeviceId = myDeviceId,
                            partnerDeviceId = partnerId
                        )
                    }
                val accountsByLast4 = accountsInDb
                    .filter { it.accountLast4.isNotBlank() }
                    .groupBy { it.accountLast4 }

                val transactionIdMap = mutableMapOf<Long, Long>()
                val txnItemsActionMap = mutableMapOf<Long, Pair<Long, Boolean>>()
                val newlyInsertedTxns = mutableListOf<TransactionEntity>()

                if (filter.includeTransactions) {
                    (backup.database.transactions ?: emptyList()).forEach { backupTxn ->
                        val sanitizedTxn = backupTxn.sanitize()
                        val fromAcc = sanitizedTxn.fromAccount?.let { resolveAccountByLast4(accountsByLast4[it], sanitizedTxn.smsBody) }
                        val toAcc = sanitizedTxn.toAccount?.let { resolveAccountByLast4(accountsByLast4[it], sanitizedTxn.smsBody) }

                        // Remap account IDs using accountIdMap or unambiguous accountLast4
                        val mappedAccountId = (sanitizedTxn.accountId?.let { accountIdMap[it] } ?: sanitizedTxn.accountId)
                            ?.takeIf { it.isNotBlank() }
                            ?: fromAcc?.id
                            ?: toAcc?.id

                        val mappedFromAccountId = (sanitizedTxn.fromAccountId?.let { accountIdMap[it] } ?: sanitizedTxn.fromAccountId)
                            ?.takeIf { it.isNotBlank() }
                            ?: fromAcc?.id

                        val mappedToAccountId = (sanitizedTxn.toAccountId?.let { accountIdMap[it] } ?: sanitizedTxn.toAccountId)
                            ?.takeIf { it.isNotBlank() }
                            ?: toAcc?.id

                        val preparedTxn = sanitizedTxn.copy(
                            merchantName = ImportParserUtils.resolveImportedMerchantName(
                                rawMerchant = sanitizedTxn.merchantName,
                                subcategory = sanitizedTxn.subcategory,
                                category = sanitizedTxn.category
                            ),
                            accountId = mappedAccountId,
                            fromAccountId = mappedFromAccountId,
                            toAccountId = mappedToAccountId
                        )

                        // Look up by UUID first (stable identity), then fall back to non-redacted smsBody
                        val existingTxn = when {
                            preparedTxn.uuid.isNotBlank() -> existingByUuid[preparedTxn.uuid]
                            !preparedTxn.smsBody.isNullOrBlank() && preparedTxn.smsBody != "[REDACTED]" -> existingBySmsBody[preparedTxn.smsBody]
                            else -> null
                        }
                        if (existingTxn == null) {
                            // New transaction — ensure it gets a UUID and ownerId even if missing
                            val currentOwner = targetOwnerId.ifBlank { preparedTxn.ownerId.ifBlank { p2pPreferences.getDeviceId() } }
                            val newTransaction = preparedTxn.copy(
                                id = 0,
                                uuid = preparedTxn.uuid.ifBlank { UUID.randomUUID().toString() },
                                ownerId = currentOwner
                            )
                            val newId = database.transactionDao().insertTransaction(newTransaction)
                            transactionIdMap[backupTxn.id] = newId
                            txnItemsActionMap[backupTxn.id] = newId to true
                            newlyInsertedTxns.add(newTransaction.copy(id = newId))
                            importedTransactions++
                        } else {
                            transactionIdMap[backupTxn.id] = existingTxn.id
                            val shouldUpdate = when {
                                preparedTxn.updatedAt.isAfter(existingTxn.updatedAt) -> true
                                preparedTxn.updatedAt.isAfter(preparedTxn.dateTime) &&
                                        !existingTxn.updatedAt.isAfter(existingTxn.dateTime) -> true
                                else -> false
                            }
                            if (shouldUpdate) {
                                // Preserve local id, UUID, and avoid overwriting existing account link with null
                                val updatedTxn = preparedTxn.copy(
                                    id = existingTxn.id,
                                    uuid = if (existingTxn.uuid.isNotBlank()) existingTxn.uuid
                                           else preparedTxn.uuid.ifBlank { UUID.randomUUID().toString() },
                                    accountId = preparedTxn.accountId ?: existingTxn.accountId,
                                    fromAccountId = preparedTxn.fromAccountId ?: existingTxn.fromAccountId,
                                    toAccountId = preparedTxn.toAccountId ?: existingTxn.toAccountId,
                                    ownerId = existingTxn.ownerId.ifBlank { targetOwnerId }
                                )
                                database.transactionDao().updateTransaction(updatedTxn)
                                database.transactionItemDao().deleteItemsForTransaction(existingTxn.id)
                                txnItemsActionMap[backupTxn.id] = existingTxn.id to true
                                importedTransactions++
                            } else {
                                if (existingTxn.accountId.isNullOrBlank() && !preparedTxn.accountId.isNullOrBlank()) {
                                    database.transactionDao().updateTransaction(existingTxn.copy(
                                        accountId = preparedTxn.accountId,
                                        fromAccountId = preparedTxn.fromAccountId ?: existingTxn.fromAccountId,
                                        toAccountId = preparedTxn.toAccountId ?: existingTxn.toAccountId
                                    ))
                                }
                                val existingItemCount = database.transactionItemDao().getItemsForTransactionSync(existingTxn.id).size
                                txnItemsActionMap[backupTxn.id] = existingTxn.id to (existingItemCount == 0)
                                skippedDuplicates++
                            }
                        }
                    }

                    newlyInsertedTxns.forEach { inserted ->
                        val primaryId = inserted.accountId ?: inserted.fromAccountId
                        val toId = inserted.toAccountId
                        val needsBalanceUpdate = (primaryId != null && primaryId !in accountsWithBackupBalance) ||
                            (inserted.transactionType == TransactionType.TRANSFER && toId != null && toId !in accountsWithBackupBalance)
                        if (needsBalanceUpdate) {
                            transactionBalanceService.get().applyTransaction(
                                transaction = inserted,
                                transactionId = inserted.id,
                                skipAccounts = accountsWithBackupBalance
                            )
                        }
                    }
                }

                val itemIdMap = mutableMapOf<Long, Long>()
                if (filter.includeTransactionItems && filter.includeTransactions) {
                    (backup.database.transactionItems ?: emptyList()).forEach { item ->
                        val action = txnItemsActionMap[item.transactionId] ?: return@forEach
                        val (newTxId, shouldInsertItems) = action
                        if (newTxId != 0L && shouldInsertItems) {
                            val newItemId = database.transactionItemDao().insertItem(item.sanitize().copy(id = 0, transactionId = newTxId))
                            if (item.id != 0L && newItemId > 0L) itemIdMap[item.id] = newItemId
                        }
                    }
                }

                val tagIdMap = if (filter.includeTransactions || filter.includeBudgets || filter.includeCategories) {
                    importTagsWithMerge(backup.database.tags ?: emptyList(), targetOwnerId)
                } else {
                    emptyMap()
                }

                if (filter.includeTransactions && tagIdMap.isNotEmpty()) {
                    importTransactionTagsWithMerge(
                        txTags = backup.database.transactionTags ?: emptyList(),
                        itemTags = backup.database.transactionItemTags ?: emptyList(),
                        transactionIdMap = transactionIdMap,
                        txnItemsActionMap = txnItemsActionMap,
                        itemIdMap = itemIdMap,
                        tagIdMap = tagIdMap
                    )
                    importPersonLedgerEntriesWithMerge(
                        entries = backup.database.personLedgerEntries ?: emptyList(),
                        tagIdMap = tagIdMap,
                        transactionIdMap = transactionIdMap,
                        itemIdMap = itemIdMap,
                        targetOwnerId = targetOwnerId
                    )
                }

                if (filter.includeRules) {
                    (backup.database.rules ?: emptyList()).forEach { rule ->
                        database.ruleDao().insertRule(rule.sanitize())
                    }
                }

                if (filter.includeRuleApplications) {
                    (backup.database.ruleApplications ?: emptyList()).forEach { app ->
                        val sanitized = app.sanitize()
                        if (database.ruleDao().getRuleById(sanitized.ruleId) == null) return@forEach
                        val newTxId = transactionIdMap[sanitized.transactionId.toLongOrNull() ?: -1L] ?: return@forEach
                        val newApp = sanitized.copy(transactionId = newTxId.toString())
                        database.ruleApplicationDao().insertApplication(newApp)
                    }
                }

                if (filter.includeSubscriptions) {
                    importSubscriptionsWithMerge(backup.database.subscriptions ?: emptyList(), targetOwnerId)
                }
                if (filter.includeMerchantMappings) {
                    importMerchantMappingsWithMerge(backup.database.merchantMappings ?: emptyList())
                }
                if (filter.includeBudgets) {
                    importBudgetsWithMerge(
                    budgets = backup.database.budgets ?: emptyList(),
                    limits = backup.database.budgetCategoryLimits ?: emptyList(),
                    budgetTags = backup.database.budgetTags ?: emptyList(),
                    scopeCategories = backup.database.budgetScopeCategories ?: emptyList(),
                    tagIdMap = tagIdMap,
                    targetOwnerId = targetOwnerId
                )
                }
                if (filter.includeWebhookProfiles) {
                    importWebhookProfilesWithMerge(backup.database.webhookProfiles ?: emptyList())
                }
                if (filter.includeExchangeRates) {
                    importExchangeRatesWithMerge(backup.database.exchangeRates ?: emptyList())
                }
                if (filter.includePreferences) {
                    backup.preferences?.let { importPreferences(it) }
                }

                ImportResult.Success(
                    importedTransactions = importedTransactions,
                    importedCategories = importedCategories,
                    skippedDuplicates = skippedDuplicates
                )
            } catch (e: Exception) {
                throw e
            }
        }
    }

    /**
     * Import cards with duplicate checking
     * Import cards with duplicate checking and merging.
     */
    private suspend fun importCardsWithMerge(cards: List<CardEntity>, targetOwnerId: String) {
        val myDeviceId = p2pPreferences.getDeviceId()
        val partnerId = p2pPreferences.getPartnerUserId()
        val localCards = database.cardDao().getAllCards().first().filter { card ->
            card.ownerId == targetOwnerId ||
                com.reddy.vittify.data.sync.model.isLocalOwnerRecord(card.ownerId, myDeviceId, partnerId)
        }
        cards.forEach { card ->
            val sanitizedCard = card.sanitize()
            val owner = targetOwnerId.ifBlank { sanitizedCard.ownerId }
            val existing = localCards.firstOrNull {
                it.bankName == sanitizedCard.bankName && it.cardLast4 == sanitizedCard.cardLast4
            }
            if (existing == null) {
                val newCard = sanitizedCard.copy(id = 0, ownerId = owner)
                database.cardDao().insertCard(newCard)
            } else if (sanitizedCard.updatedAt.isAfter(existing.updatedAt)) {
                val updatedCard = sanitizedCard.copy(
                    id = existing.id,
                    createdAt = existing.createdAt,
                    ownerId = existing.ownerId.ifBlank { owner }
                )
                database.cardDao().updateCard(updatedCard)
            }
        }
    }

    /**
     * Import account balances with duplicate checking and merging.
     * Returns a mapping of backup AccountBalance ID -> final AccountBalance ID.
     */
    private suspend fun importAccountBalancesWithMerge(
        balances: List<AccountBalanceEntity>,
        targetOwnerId: String,
        accountsWithBackupBalance: MutableSet<String> = mutableSetOf()
    ): Map<String, String> {
        val accountIdMap = mutableMapOf<String, String>()
        val myDeviceId = p2pPreferences.getDeviceId()
        val partnerId = p2pPreferences.getPartnerUserId()
        val allBalances = database.accountBalanceDao().getAllBalances().first()
        val localBalances = allBalances.filter { bal ->
            bal.ownerId == targetOwnerId ||
                com.reddy.vittify.data.sync.model.isLocalOwnerRecord(bal.ownerId, myDeviceId, partnerId)
        }
        val allIds = allBalances.map { it.id }.toSet()

        balances
            .groupBy { it.bankName to it.accountLast4 }
            .values
            .forEach { group ->
                val latest = group.maxByOrNull { it.timestamp } ?: return@forEach
                val sanitized = latest.sanitize()
                val existing = localBalances.firstOrNull {
                    it.bankName == sanitized.bankName && it.accountLast4 == sanitized.accountLast4
                } ?: localBalances.firstOrNull { sanitized.id.isNotBlank() && it.id == sanitized.id }

                val owner = targetOwnerId.ifBlank { sanitized.ownerId }
                val finalId = if (existing == null) {
                    val id = if (sanitized.id.isNotBlank() && sanitized.id !in allIds) {
                        sanitized.id
                    } else {
                        com.reddy.vittify.utils.NanoId.generate()
                    }
                    database.accountBalanceDao().insertBalance(sanitized.copy(id = id, ownerId = owner))
                    accountsWithBackupBalance.add(id)
                    id
                } else {
                    val toUpdate = if (sanitized.updatedAt.isAfter(existing.updatedAt)) {
                        accountsWithBackupBalance.add(existing.id)
                        sanitized.copy(
                            id = existing.id,
                            createdAt = existing.createdAt,
                            ownerId = existing.ownerId.ifBlank { owner }
                        )
                    } else {
                        val useBackupBalance = sanitized.timestamp.isAfter(existing.timestamp)
                        if (useBackupBalance) {
                            accountsWithBackupBalance.add(existing.id)
                        }
                        existing.copy(
                            accountName = existing.accountName ?: sanitized.accountName,
                            customId = existing.customId ?: sanitized.customId,
                            creditLimit = existing.creditLimit ?: sanitized.creditLimit,
                            iconName = existing.iconName.ifBlank { sanitized.iconName },
                            iconResId = if (existing.iconResId == 0) sanitized.iconResId else existing.iconResId,
                            color = if (existing.color == "#33B5E5") sanitized.color else existing.color,
                            balance = if (useBackupBalance) sanitized.balance else existing.balance,
                            timestamp = if (useBackupBalance) sanitized.timestamp else existing.timestamp,
                            ownerId = existing.ownerId.ifBlank { owner }
                        )
                    }
                    database.accountBalanceDao().insertBalance(toUpdate)
                    existing.id
                }

                group.forEach { b ->
                    if (b.id.isNotBlank()) {
                        accountIdMap[b.id] = finalId
                    }
                }
            }

        return accountIdMap
    }

    /**
     * Import subscriptions with duplicate checking
     */
    private fun normalizedAmountKey(amount: BigDecimal): String {
        return if (amount.compareTo(BigDecimal.ZERO) == 0) "0" else amount.stripTrailingZeros().toPlainString()
    }

    private suspend fun importSubscriptionsWithMerge(
        subscriptions: List<SubscriptionEntity>,
        targetOwnerId: String
    ) {
        val myDeviceId = p2pPreferences.getDeviceId()
        val partnerId = p2pPreferences.getPartnerUserId()
        val existingSubscriptions = database.subscriptionDao().getAllSubscriptions().first().filter { sub ->
            sub.ownerId == targetOwnerId ||
                com.reddy.vittify.data.sync.model.isLocalOwnerRecord(sub.ownerId, myDeviceId, partnerId)
        }
        val existingKeys = existingSubscriptions.map {
            "${it.merchantName.trim().lowercase()}_${normalizedAmountKey(it.amount)}"
        }.toSet()

        subscriptions.forEach { subscription ->
            val sanitizedSubscription = subscription.sanitize()
            val key = "${sanitizedSubscription.merchantName.trim().lowercase()}_${normalizedAmountKey(sanitizedSubscription.amount)}"
            if (!existingKeys.contains(key)) {
                val owner = targetOwnerId.ifBlank { sanitizedSubscription.ownerId }
                val newSubscription = sanitizedSubscription.copy(id = 0, ownerId = owner)
                database.subscriptionDao().insertSubscription(newSubscription)
            }
        }
    }

    /**
     * Import merchant mappings with merge
     */
    private suspend fun importMerchantMappingsWithMerge(mappings: List<MerchantMappingEntity>) {
        mappings.forEach { mapping ->
            // Merchant mappings use merchant name as primary key, so just insert/replace
            database.merchantMappingDao().insertMapping(mapping)
        }
    }

    /**
     * Import budgets with merge and ID remapping
     */
    private suspend fun importBudgetsWithMerge(
        budgets: List<BudgetEntity>,
        limits: List<BudgetCategoryLimitEntity>,
        budgetTags: List<BudgetTagEntity> = emptyList(),
        scopeCategories: List<BudgetScopeCategoryEntity> = emptyList(),
        tagIdMap: Map<Long, Long> = emptyMap(),
        targetOwnerId: String
    ) {
        val existingBudgets = database.budgetDao().getAllBudgets().first()
        // Key by Name + Year + Month + Owner so partner/device budgets with the same name never collide
        val existingKeys = existingBudgets.map { existing ->
            val owner = targetOwnerId.ifBlank { existing.ownerId }
            "${existing.name}_${existing.year}_${existing.month}_${existing.ownerId.ifBlank { owner }}"
        }.toSet()

        // Map to track OldID -> NewID for limits & scopes
        val idMap = mutableMapOf<Long, Long>()

        budgets.forEach { budget ->
            val sanitizedBudget = budget.sanitize()
            val owner = targetOwnerId.ifBlank { sanitizedBudget.ownerId }
            val key = "${sanitizedBudget.name}_${sanitizedBudget.year}_${sanitizedBudget.month}_$owner"
            if (!existingKeys.contains(key)) {
                val oldId = sanitizedBudget.id
                val newBudget = sanitizedBudget.copy(id = 0, ownerId = owner)
                val newId = database.budgetDao().insertBudget(newBudget)

                if (oldId != 0L) {
                    idMap[oldId] = newId
                }
            }
        }

        // Import limits using new budget IDs
        limits.forEach { limit ->
            val newBudgetId = idMap[limit.budgetId]
            if (newBudgetId != null) {
                val newLimit = limit.copy(id = 0, budgetId = newBudgetId)
                database.budgetDao().insertCategoryLimit(newLimit)
            }
        }

        // Import budget scope tags and categories using remapped IDs
        val mappedBudgetTags = budgetTags.mapNotNull { ref ->
            val newBudgetId = idMap[ref.budgetId] ?: return@mapNotNull null
            val newTagId = tagIdMap[ref.tagId] ?: return@mapNotNull null
            BudgetTagEntity(newBudgetId, newTagId)
        }
        if (mappedBudgetTags.isNotEmpty()) database.budgetDao().insertBudgetTags(mappedBudgetTags)

        val mappedScopeCats = scopeCategories.mapNotNull { sc ->
            val newBudgetId = idMap[sc.budgetId] ?: return@mapNotNull null
            sc.sanitize().copy(id = 0, budgetId = newBudgetId)
        }
        if (mappedScopeCats.isNotEmpty()) database.budgetDao().insertScopeCategories(mappedScopeCats)
    }

    private suspend fun importTagsWithMerge(
        tags: List<TagEntity>,
        targetOwnerId: String
    ): Map<Long, Long> {
        val idMap = mutableMapOf<Long, Long>()
        tags.forEach { rawTag ->
            val tag = rawTag.sanitize()
            if (tag.name.isBlank()) return@forEach
            val owner = targetOwnerId.ifBlank { tag.ownerId }
            val existing = database.tagDao().findTagByNaturalKey(owner, tag.type, tag.normalizedName)
                ?: database.tagDao().findTagByNaturalKey("", tag.type, tag.normalizedName)
            val resolvedId = if (existing == null) {
                database.tagDao().insertTagReplace(tag.copy(id = 0, ownerId = owner))
            } else {
                if (tag.updatedAt.isAfter(existing.updatedAt)) {
                    database.tagDao().updateTag(
                        tag.copy(
                            id = existing.id,
                            ownerId = existing.ownerId.ifBlank { owner }
                        )
                    )
                }
                existing.id
            }
            if (rawTag.id != 0L && resolvedId > 0L) {
                idMap[rawTag.id] = resolvedId
            }
        }
        return idMap
    }

    private suspend fun importTransactionTagsWithMerge(
        txTags: List<TransactionTagEntity>,
        itemTags: List<TransactionItemTagEntity>,
        transactionIdMap: Map<Long, Long>,
        txnItemsActionMap: Map<Long, Pair<Long, Boolean>>,
        itemIdMap: Map<Long, Long>,
        tagIdMap: Map<Long, Long>
    ) {
        val txRefs = txTags.mapNotNull { ref ->
            val action = txnItemsActionMap[ref.transactionId]
            val newTxId = transactionIdMap[ref.transactionId] ?: return@mapNotNull null
            if (action != null && !action.second) {
                // Existing transaction was older/unchanged — only fill if currently untagged
                if (database.tagDao().getTagIdsForTransactionSync(newTxId).isNotEmpty()) return@mapNotNull null
            }
            val newTagId = tagIdMap[ref.tagId] ?: return@mapNotNull null
            TransactionTagEntity(newTxId, newTagId)
        }
        if (txRefs.isNotEmpty()) database.tagDao().insertTransactionTags(txRefs)

        val itemRefs = itemTags.mapNotNull { ref ->
            val newItemId = itemIdMap[ref.transactionItemId] ?: return@mapNotNull null
            val newTagId = tagIdMap[ref.tagId] ?: return@mapNotNull null
            TransactionItemTagEntity(newItemId, newTagId)
        }
        if (itemRefs.isNotEmpty()) database.tagDao().insertTransactionItemTags(itemRefs)
    }

    private suspend fun importPersonLedgerEntriesWithMerge(
        entries: List<PersonLedgerEntryEntity>,
        tagIdMap: Map<Long, Long>,
        transactionIdMap: Map<Long, Long>,
        itemIdMap: Map<Long, Long>,
        targetOwnerId: String
    ) {
        if (entries.isEmpty()) return
        val entryIdMap = mutableMapOf<Long, Long>()
        val pendingSettledLinks = mutableListOf<Pair<Long, Long>>()

        entries.forEach { raw ->
            val entry = raw.sanitize()
            val newPersonId = tagIdMap[entry.personTagId] ?: return@forEach
            val existing = database.personLedgerDao().getEntryByUuid(entry.uuid)
            val newTxId = entry.transactionId?.let { transactionIdMap[it] }
            val newItemId = entry.transactionItemId?.let { itemIdMap[it] }
            val owner = targetOwnerId.ifBlank { entry.ownerId }

            val finalId = if (existing == null) {
                database.personLedgerDao().insertEntry(
                    entry.copy(
                        id = 0,
                        personTagId = newPersonId,
                        transactionId = newTxId,
                        transactionItemId = newItemId,
                        settledEntryId = null,
                        ownerId = owner
                    )
                )
            } else {
                if (entry.updatedAt.isAfter(existing.updatedAt)) {
                    database.personLedgerDao().updateEntry(
                        entry.copy(
                            id = existing.id,
                            personTagId = newPersonId,
                            transactionId = newTxId ?: existing.transactionId,
                            transactionItemId = newItemId ?: existing.transactionItemId,
                            settledEntryId = existing.settledEntryId,
                            ownerId = existing.ownerId.ifBlank { owner }
                        )
                    )
                }
                existing.id
            }
            if (raw.id != 0L && finalId > 0L) {
                entryIdMap[raw.id] = finalId
            }
            if (raw.settledEntryId != null && finalId > 0L) {
                pendingSettledLinks.add(finalId to raw.settledEntryId)
            }
        }

        // Second pass: wire settledEntryId links once all entries exist
        pendingSettledLinks.forEach { (newEntryId, oldSettledId) ->
            val resolvedTarget = entryIdMap[oldSettledId] ?: return@forEach
            val entry = database.personLedgerDao().getEntryById(newEntryId) ?: return@forEach
            if (entry.settledEntryId != resolvedTarget) {
                database.personLedgerDao().updateEntry(entry.copy(settledEntryId = resolvedTarget))
            }
        }
    }

    private suspend fun importWebhookProfilesWithMerge(profiles: List<WebhookProfileBackup>) {
        if (profiles.isEmpty()) return
        val baseCurrency = userPreferencesRepository.baseCurrency.first()
        profiles.forEach { profile ->
            val existing = database.webhookProfileDao().getProfileById(profile.id)
            if (existing == null) {
                webhookRepository.saveProfile(profile.toDraft(baseCurrency))
            }
        }
    }

    private suspend fun importExchangeRatesWithMerge(rates: List<ExchangeRateEntity>) {
        rates.forEach { rate ->
            database.exchangeRateDao().insertExchangeRate(rate)
        }
    }

    private fun parseRangePreset(value: String): WebhookRangePreset =
        runCatching { WebhookRangePreset.valueOf(value) }
            .getOrElse { WebhookRangePreset.SINCE_LAST_SUCCESS }

    private fun parseLocalDateTime(value: String?): java.time.LocalDateTime? =
        value?.let { runCatching { java.time.LocalDateTime.parse(it) }.getOrNull() }

    // Currency is no longer part of the backup model — derive from the importing user's own
    // baseCurrency preference, same as the runtime sync path does. Caller passes it in so we
    // don't re-read DataStore once per profile when restoring multiple webhooks.
    private fun WebhookProfileBackup.toDraft(currency: String): com.reddy.vittify.data.webhook.WebhookProfileDraft =
        com.reddy.vittify.data.webhook.WebhookProfileDraft(
            id = id,
            name = name,
            url = url,
            enabled = enabled,
            dataTypes = dataTypes
                .mapNotNull {
                    runCatching {
                        com.reddy.vittify.data.database.entity.WebhookDataType.valueOf(it)
                    }.getOrNull()
                }
                .toSet(),
            rangePreset = parseRangePreset(rangePreset),
            customStart = parseLocalDateTime(customStart),
            customEnd = parseLocalDateTime(customEnd),
            currency = currency,
            headers = headers
        )

    /**
     * Import user preferences
     */
    private suspend fun importPreferences(preferences: PreferencesSnapshot?) {
        if (preferences == null) return

        // Theme preferences
        preferences.theme?.let { theme ->
            theme.isDarkThemeEnabled?.let {
                userPreferencesRepository.updateDarkTheme(it)
            }
            userPreferencesRepository.updateDynamicColor(theme.isDynamicColorEnabled)

            // Extended Theme Preferences
            theme.isAmoledMode?.let {
                userPreferencesRepository.updateAmoledMode(it)
            }

            theme.navigationBarStyle?.let { styleName ->
                try {
                    val style = NavigationBarStyle.valueOf(styleName)
                    userPreferencesRepository.updateNavigationBarStyle(style)
                } catch (e: Exception) {
                    // Ignore invalid style
                }
            }

            theme.appFont?.let { fontName ->
                try {
                    val font = AppFont.valueOf(fontName)
                    userPreferencesRepository.updateAppFont(font)
                } catch (e: Exception) {
                    // Ignore invalid font
                }
            }

            theme.themeStyle?.let { styleName ->
                try {
                    val style = ThemeStyle.valueOf(styleName)
                    userPreferencesRepository.updateThemeStyle(style)
                } catch (e: Exception) {
                    // Ignore invalid style
                }
            }

            theme.accentColor?.let { colorName ->
                try {
                    val color = AccentColor.valueOf(colorName)
                    userPreferencesRepository.updateAccentColor(color)
                } catch (e: Exception) {
                    // Ignore invalid color
                }
            }

            theme.hideNavigationLabels?.let {
                userPreferencesRepository.updateHideNavigationLabels(it)
            }

            theme.hidePillIndicator?.let {
                userPreferencesRepository.updateHidePillIndicator(it)
            }

            theme.profileSwitcherInFooter?.let {
                userPreferencesRepository.updateProfileSwitcherInFooter(it)
            }

            theme.shadowScale?.let {
                userPreferencesRepository.updateShadowScale(it)
            }

            theme.appIcon?.let { iconName ->
                try {
                    val icon = AppIcon.valueOf(iconName)
                    userPreferencesRepository.updateAppIcon(icon)
                } catch (e: Exception) {
                    // Ignore invalid icon
                }
            }
        }

        // SMS preferences
        preferences.sms?.let { sms ->
            userPreferencesRepository.updateHasSkippedSmsPermission(sms.hasSkippedSmsPermission)
            userPreferencesRepository.updateSmsScanMonths(sms.smsScanMonths)
            sms.lastScanTimestamp?.let {
                userPreferencesRepository.updateLastScanTimestamp(it)
            }
            sms.lastScanPeriod?.let {
                userPreferencesRepository.updateLastScanPeriod(it)
            }
        }

        // Developer preferences
        preferences.developer?.let { developer ->
            userPreferencesRepository.updateDeveloperMode(developer.isDeveloperModeEnabled)
            userPreferencesRepository.setWebhookModeEnabled(developer.isWebhookModeEnabled)
            userPreferencesRepository.setTokenInfoEnabled(developer.isTokenInfoEnabled)
            developer.systemPrompt?.let {
                userPreferencesRepository.updateSystemPrompt(it)
            }
        }

        // App preferences
        preferences.app?.let { app ->
            userPreferencesRepository.updateHasShownScanTutorial(app.hasShownScanTutorial)
            app.firstLaunchTime?.let {
                userPreferencesRepository.updateFirstLaunchTime(it)
            }
            app.lastReviewPromptTime?.let {
                userPreferencesRepository.updateLastReviewPromptTime(it)
            }
        }

        // Profile Preferences
        preferences.profile?.let { profile ->
            userPreferencesRepository.updateUserName(profile.userName)

            // Profile Image
            if (profile.profileImageUri == "profile/profile_image") {
                val file = File(context.filesDir, "profile/profile_image")
                if (file.exists()) {
                    userPreferencesRepository.updateProfileImageUri(Uri.fromFile(file).toString())
                }
            } else {
                userPreferencesRepository.updateProfileImageUri(profile.profileImageUri)
            }

            userPreferencesRepository.updateProfileBackgroundColor(profile.profileBackgroundColor)
        }

        // Currency Preferences
        preferences.currency?.let { currencyPrefs ->
            userPreferencesRepository.setUnifiedCurrencyEnabled(currencyPrefs.unifiedCurrencyEnabled)
            currencyPrefs.unifiedCurrencyCode?.let {
                userPreferencesRepository.setUnifiedCurrencyCode(it)
            }
            userPreferencesRepository.setDefaultCurrencyEnabled(currencyPrefs.defaultCurrencyEnabled)
            currencyPrefs.defaultCurrencyCode?.let {
                userPreferencesRepository.setDefaultCurrencyCode(it)
            }
            (currencyPrefs.customCurrencies ?: emptyList()).forEach { customCurrency ->
                userPreferencesRepository.addCustomCurrency(customCurrency)
            }
        }

        // Account Preferences (main_account & hidden_accounts in account_prefs)
        preferences.account?.let { accountPrefs ->
            val shared = context.getSharedPreferences("account_prefs", Context.MODE_PRIVATE)
            shared.edit().apply {
                accountPrefs.mainAccount?.let { putString("main_account", it) }
                accountPrefs.hiddenAccounts?.let { putStringSet("hidden_accounts", it) }
                apply()
            }
        }
    }

    private fun resolveAccountByLast4(
        candidates: List<AccountBalanceEntity>?,
        smsBody: String?
    ): AccountBalanceEntity? {
        if (candidates.isNullOrEmpty()) return null
        if (candidates.size == 1) return candidates.first()
        if (smsBody.isNullOrBlank()) return null

        val lowerSms = smsBody.lowercase()
        val bankMatches = candidates.filter { acc ->
            val bankToken = acc.bankName.trim().lowercase()
            val shortToken = bankToken.removeSuffix(" bank").trim()
            bankToken.isNotBlank() && (lowerSms.contains(bankToken) || (shortToken.length >= 3 && lowerSms.contains(shortToken)))
        }
        if (bankMatches.size == 1) return bankMatches.first()

        val pool = bankMatches.ifEmpty { candidates }
        val looksLikeCard = lowerSms.contains("credit card") || lowerSms.contains(" card ")
        val looksLikeBank = lowerSms.contains("a/c") || lowerSms.contains("acct") || lowerSms.contains("account")
        if (looksLikeCard && !looksLikeBank) {
            val cards = pool.filter { it.isCreditCard }
            if (cards.size == 1) return cards.first()
        } else if (looksLikeBank && !looksLikeCard) {
            val banks = pool.filter { !it.isCreditCard && !it.isWallet }
            if (banks.size == 1) return banks.first()
        }
        return null
    }

    /**
     * Post-import migration script to link imported transactions with unambiguous account balances.
     */
    private suspend fun runPostImportMigrations() {
        val db = database.openHelper.writableDatabase
        val myDeviceId = p2pPreferences.getDeviceId()
        val partnerId = p2pPreferences.getPartnerUserId().orEmpty()

        // 1. Fetch account_balances with owner_id
        val balanceCursor = db.query("SELECT id, bank_name, account_last4, owner_id FROM account_balances")
        data class AccMigrationInfo(val id: String, val bankName: String, val last4: String, val ownerId: String)
        val accounts = mutableListOf<AccMigrationInfo>()
        while (balanceCursor.moveToNext()) {
            val id = balanceCursor.getString(0) ?: ""
            val bankName = balanceCursor.getString(1) ?: ""
            val accountLast4 = balanceCursor.getString(2) ?: ""
            val ownerId = balanceCursor.getString(3) ?: ""
            if (id.isNotBlank() && bankName.isNotBlank() && accountLast4.isNotBlank()) {
                accounts.add(AccMigrationInfo(id, bankName, accountLast4, ownerId))
            }
        }
        balanceCursor.close()

        // Only auto-link by account_last4 when it uniquely identifies a single local account
        val localAccounts = accounts.filter {
            com.reddy.vittify.data.sync.model.isLocalOwnerRecord(it.ownerId, myDeviceId, partnerId)
        }
        val localLast4Counts = localAccounts.groupingBy { it.last4 }.eachCount()

        // 2. Link local transactions to unambiguous local account_balances
        for (acc in localAccounts) {
            if ((localLast4Counts[acc.last4] ?: 0) != 1) continue
            val accountLast4 = acc.last4
            val id = acc.id
            val ownerPredicate = "(owner_id = '' OR owner_id = ? OR (? != '' AND owner_id != ?))"
            val useSuffixLike = accountLast4.length >= 4 && accountLast4.all { it.isDigit() }
            if (useSuffixLike) {
                db.execSQL(
                    "UPDATE transactions SET from_account_id = ? WHERE (from_account_id IS NULL OR from_account_id = '') AND (from_account = ? OR from_account LIKE '%' || ?) AND $ownerPredicate",
                    arrayOf<Any?>(id, accountLast4, accountLast4, myDeviceId, partnerId, partnerId)
                )
                db.execSQL(
                    "UPDATE transactions SET to_account_id = ? WHERE (to_account_id IS NULL OR to_account_id = '') AND (to_account = ? OR to_account LIKE '%' || ?) AND $ownerPredicate",
                    arrayOf<Any?>(id, accountLast4, accountLast4, myDeviceId, partnerId, partnerId)
                )
                db.execSQL(
                    "UPDATE transactions SET account_id = ? WHERE (account_id IS NULL OR account_id = '') AND (from_account = ? OR from_account LIKE '%' || ? OR to_account = ? OR to_account LIKE '%' || ?) AND $ownerPredicate",
                    arrayOf<Any?>(id, accountLast4, accountLast4, accountLast4, accountLast4, myDeviceId, partnerId, partnerId)
                )
            } else {
                db.execSQL(
                    "UPDATE transactions SET from_account_id = ? WHERE (from_account_id IS NULL OR from_account_id = '') AND from_account = ? AND $ownerPredicate",
                    arrayOf<Any?>(id, accountLast4, myDeviceId, partnerId, partnerId)
                )
                db.execSQL(
                    "UPDATE transactions SET to_account_id = ? WHERE (to_account_id IS NULL OR to_account_id = '') AND to_account = ? AND $ownerPredicate",
                    arrayOf<Any?>(id, accountLast4, myDeviceId, partnerId, partnerId)
                )
                db.execSQL(
                    "UPDATE transactions SET account_id = ? WHERE (account_id IS NULL OR account_id = '') AND (from_account = ? OR to_account = ?) AND $ownerPredicate",
                    arrayOf<Any?>(id, accountLast4, accountLast4, myDeviceId, partnerId, partnerId)
                )
            }
        }
    }
}
