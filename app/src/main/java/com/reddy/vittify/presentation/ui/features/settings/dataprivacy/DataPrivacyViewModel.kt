package com.reddy.vittify.presentation.ui.features.settings.dataprivacy

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.reddy.parser.core.ParsedTransaction
import com.reddy.vittify.data.backup.BackupConfiguration
import com.reddy.vittify.data.backup.BackupExporter
import com.reddy.vittify.data.backup.BackupImporter
import com.reddy.vittify.data.backup.importwizard.parsers.ImportParserUtils
import com.reddy.vittify.data.backup.ExportResult
import com.reddy.vittify.data.backup.ImportResult
import com.reddy.vittify.data.backup.ImportStrategy
import com.reddy.vittify.data.database.VittifyDatabase
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.mapper.toEntity
import com.reddy.vittify.data.parser.pdf.GPayPdfParser
import com.reddy.vittify.data.parser.pdf.PhonePePdfParser
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.domain.repository.RuleRepository
import com.reddy.vittify.domain.service.RuleEngine
import com.reddy.vittify.domain.service.RuleTagApplier
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel for managing data privacy settings, import/export functionality,
 * and PDF statement processing.
 */
@HiltViewModel
class DataPrivacyViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backupExporter: BackupExporter,
    private val backupImporter: BackupImporter,
    private val transactionRepository: TransactionRepository,
    private val accountBalanceRepository: AccountBalanceRepository,
    private val ruleRepository: RuleRepository,
    private val ruleEngine: RuleEngine,
    private val ruleTagApplier: RuleTagApplier,
    private val database: VittifyDatabase
) : ViewModel() {

    private companion object {
        val NON_DIGIT_REGEX = Regex("""\D""")
        val MASK_12_DIGIT_REGEX = Regex("""\b\d{12}\b""")
        val MASK_LONG_DIGIT_REGEX = Regex("""\b\d{8,11}\b""")
        val UTR_REGEX = Regex(
            """(?:UPI[:\s]*|UTR\s+No\.?[:\s]*|Ref\s+No\.?[:\s]*|ID[:\s]*)([\d\s]+)""",
            RegexOption.IGNORE_CASE
        )
    }

    private val _uiState = MutableStateFlow(DataPrivacyUiState())
    val uiState: StateFlow<DataPrivacyUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            accountBalanceRepository.getAllLatestBalances()
                .catch { e ->
                    Log.e("DataPrivacyViewModel", "Error fetching accounts", e)
                    _uiState.update { it.copy(pdfProcessingError = "Failed to load accounts: ${e.message}") }
                }
                .collect { accounts ->
                    _uiState.update { it.copy(availableAccounts = accounts.toImmutableList()) }
                }
        }
    }

    fun exportBackup(config: BackupConfiguration) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _uiState.update { it.copy(importExportMessage = "Creating backup...") }
                when (val result = backupExporter.exportBackup(config)) {
                    is ExportResult.Success -> {
                        _uiState.update {
                            it.copy(
                                exportedBackupFile = result.file,
                                importExportMessage = "Backup created successfully! Choose where to save it."
                            )
                        }
                    }
                    is ExportResult.Error -> {
                        _uiState.update { it.copy(importExportMessage = "Export failed: ${result.message}") }
                    }
                    else -> Unit
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(importExportMessage = "Export error: ${e.message}") }
            }
        }
    }

    fun saveBackupToFile(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _uiState.value.exportedBackupFile?.let { file ->
                    context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                        file.inputStream().use { inputStream ->
                            inputStream.copyTo(outputStream)
                        }
                    }
                    _uiState.update {
                        it.copy(
                            importExportMessage = "Backup saved successfully!",
                            exportedBackupFile = null
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(importExportMessage = "Failed to save backup: ${e.message}") }
            }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _uiState.update { it.copy(importExportMessage = "Importing backup...") }
                when (val result = backupImporter.importBackup(uri, ImportStrategy.MERGE)) {
                    is ImportResult.Success -> {
                        _uiState.update {
                            it.copy(
                                importExportMessage = "Import successful! Imported ${result.importedTransactions} transactions, ${result.importedCategories} categories."
                            )
                        }
                    }
                    is ImportResult.Error -> {
                        _uiState.update { it.copy(importExportMessage = "Import failed: ${result.message}") }
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(importExportMessage = "Import error: ${e.message}") }
            }
        }
    }

    fun analyzePdfStatement(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _uiState.update { it.copy(isPdfProcessing = true, pdfAnalysisResult = null, pdfProcessingError = null) }

                PDFBoxResourceLoader.init(context)
                val text = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    PDDocument.load(inputStream).use { document ->
                        PDFTextStripper().getText(document)
                    }
                } ?: throw IllegalStateException("Failed to open PDF")

                val parsers = listOf(GPayPdfParser(), PhonePePdfParser())
                var parsedTransactions = emptyList<ParsedTransaction>()
                for (parser in parsers) {
                    if (parser.canHandle(text)) {
                        val result = parser.parse(text)
                        if (result.isNotEmpty()) {
                            parsedTransactions = result
                            break
                        }
                    }
                }

                if (parsedTransactions.isEmpty()) {
                    throw IllegalStateException("No transactions found in this PDF. Please ensure you are importing a supported GPay or PhonePe statement.")
                }

                val distinctAccounts = parsedTransactions
                    .map { it.bankName to (it.accountLast4 ?: "Unknown") }
                    .distinct()

                val accountMatches = distinctAccounts.map { (bankName, last4) ->
                    val existing = if (last4 != "Unknown") {
                        accountBalanceRepository.getAccountByLast4(last4)
                    } else {
                        null
                    }
                    PdfAccountMatch(
                        last4 = last4,
                        bankNameInPdf = bankName,
                        existingAccount = existing
                    )
                }.toImmutableList()

                val accountsMap = accountBalanceRepository.getAllBalances().first()
                    .associateBy { it.id.toString() }

                val zoneId = ZoneId.systemDefault()
                val transactionItems = parsedTransactions.map { parsed ->
                    val dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(parsed.timestamp), zoneId)
                    val potentialDuplicates = transactionRepository.findPotentialDuplicates(
                        amount = parsed.amount,
                        startDate = dateTime.minusMinutes(15),
                        endDate = dateTime.plusMinutes(15)
                    )

                    val parsedUtr = parsed.reference?.replace(NON_DIGIT_REGEX, "")
                    val duplicateMatch = potentialDuplicates.find { existing ->
                        if (!parsedUtr.isNullOrEmpty()) {
                            val existingUtr = extractUtr(existing.smsBody) ?: extractUtr(existing.description)
                            if (existingUtr == parsedUtr) return@find true
                        }

                        val existingAcc = existing.accountId?.let { accountsMap[it]?.accountLast4 }
                            ?: existing.fromAccount
                            ?: existing.toAccount
                        val parsedAcc = parsed.accountLast4

                        if (existingAcc == null || parsedAcc == null) {
                            return@find true
                        }

                        val existingLast4 = existingAcc.replace(NON_DIGIT_REGEX, "").takeLast(4)
                        val parsedLast4 = parsedAcc.replace(NON_DIGIT_REGEX, "").takeLast(4)
                        existingLast4.isNotEmpty() && existingLast4 == parsedLast4
                    }

                    PdfTransactionImportItem(
                        parsed = parsed,
                        duplicateMatch = duplicateMatch
                    )
                }.toImmutableList()

                _uiState.update {
                    it.copy(
                        isPdfProcessing = false,
                        pdfAnalysisResult = PdfAnalysisResult(
                            pendingTransactions = parsedTransactions.toImmutableList(),
                            transactionItems = transactionItems,
                            transactionCount = parsedTransactions.size,
                            accountMatches = accountMatches
                        )
                    )
                }
            } catch (e: Exception) {
                Log.e("DataPrivacyViewModel", "Error analyzing PDF", e)
                _uiState.update { it.copy(isPdfProcessing = false, pdfProcessingError = e.message) }
            }
        }
    }

    fun confirmPdfImport(
        accountDecisions: Map<String, AccountImportDecision>,
        accountMappings: Map<String, AccountBalanceEntity?>,
        transactionDecisions: Map<Int, TransactionImportDecision>,
        shouldUpdateBalances: Boolean
    ) {
        val analysis = _uiState.value.pdfAnalysisResult ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _uiState.update { it.copy(isPdfProcessing = true) }

                database.withTransaction {
                    val resolvedAccountEntities = mutableMapOf<String, AccountBalanceEntity>()

                    val firstTransactionTimestamp = analysis.transactionItems
                        .filterIndexed { index, item ->
                            (transactionDecisions[index] ?: item.initialDecision) != TransactionImportDecision.SKIP
                        }
                        .minOfOrNull { it.parsed.timestamp } ?: System.currentTimeMillis()
                    val initialBalanceTime = LocalDateTime.ofInstant(
                        Instant.ofEpochMilli(firstTransactionTimestamp),
                        ZoneId.systemDefault()
                    ).minusSeconds(1)

                    var newAccountsCreated = false
                    for (match in analysis.accountMatches) {
                        val compositeKey = "${match.bankNameInPdf}|${match.last4}"
                        val decision = accountDecisions[match.last4] ?: AccountImportDecision.MERGE_WITH_EXISTING

                        if (decision == AccountImportDecision.MERGE_WITH_EXISTING) {
                            val mappedAccount = accountMappings[match.last4] ?: match.existingAccount
                            if (mappedAccount != null) {
                                resolvedAccountEntities[compositeKey] = mappedAccount
                            } else {
                                val existing = accountBalanceRepository.getLatestBalance(match.bankNameInPdf, match.last4)
                                val accountToUse = if (existing == null) {
                                    val newAccount = AccountBalanceEntity(
                                        bankName = match.bankNameInPdf,
                                        accountLast4 = match.last4,
                                        balance = BigDecimal.ZERO,
                                        timestamp = initialBalanceTime,
                                        iconName = "type_finance_bank"
                                    )
                                    val id = accountBalanceRepository.insertBalance(newAccount)
                                    newAccountsCreated = true
                                    newAccount.copy(id = id)
                                } else {
                                    existing
                                }
                                resolvedAccountEntities[compositeKey] = accountToUse
                            }
                        } else {
                            val existingCollision = accountBalanceRepository.getLatestBalance(match.bankNameInPdf, match.last4)
                            val finalBankName = if (existingCollision != null) {
                                "${match.bankNameInPdf} (PDF)"
                            } else {
                                match.bankNameInPdf
                            }
                            val newAccount = AccountBalanceEntity(
                                bankName = finalBankName,
                                accountLast4 = match.last4,
                                balance = BigDecimal.ZERO,
                                timestamp = initialBalanceTime,
                                iconName = "type_finance_bank"
                            )
                            val id = accountBalanceRepository.insertBalance(newAccount)
                            newAccountsCreated = true
                            resolvedAccountEntities[compositeKey] = newAccount.copy(id = id)
                        }
                    }

                    var importedCount = 0
                    val sortedItems = analysis.transactionItems
                        .mapIndexed { index, item -> index to item }
                        .sortedBy { it.second.parsed.timestamp }

                    sortedItems.forEach { (index, item) ->
                        val decision = transactionDecisions[index] ?: item.initialDecision
                        if (decision == TransactionImportDecision.SKIP) return@forEach

                        val parsed = item.parsed
                        if (decision == TransactionImportDecision.OVERRIDE_EXISTING && item.duplicateMatch != null) {
                            transactionRepository.deleteTransaction(item.duplicateMatch, hardDelete = true)
                        }

                        val existingTxn = parsed.smsBody.takeIf { it.isNotBlank() }
                            ?.let { transactionRepository.getTransactionBySmsBody(it) }

                        if (existingTxn == null) {
                            val compositeKey = "${parsed.bankName}|${parsed.accountLast4 ?: "Unknown"}"
                            val resolvedAccount = resolvedAccountEntities[compositeKey]
                            val baseTransaction = parsed.toEntity()

                            val transaction = baseTransaction.copy(
                                accountId = resolvedAccount?.id,
                                fromAccountId = if (baseTransaction.transactionType != TransactionType.INCOME) resolvedAccount?.id else null,
                                toAccountId = if (baseTransaction.transactionType == TransactionType.INCOME) resolvedAccount?.id else null,
                                fromAccount = if (baseTransaction.transactionType != TransactionType.INCOME) {
                                    resolvedAccount?.accountLast4 ?: baseTransaction.fromAccount
                                } else {
                                    null
                                },
                                toAccount = if (baseTransaction.transactionType == TransactionType.INCOME) {
                                    resolvedAccount?.accountLast4 ?: baseTransaction.toAccount
                                } else {
                                    null
                                }
                            )

                            val activeRules = ruleRepository.getActiveRulesByType(transaction.transactionType)
                            val blockingRule = ruleEngine.shouldBlockTransaction(
                                transaction,
                                transaction.smsBody,
                                activeRules
                            )

                            if (blockingRule != null) {
                                Log.d("DataPrivacyViewModel", "Transaction blocked by rule: ${blockingRule.name}")
                                return@forEach
                            }

                            val (evaluatedEntity, ruleApplications) = ruleEngine.evaluateRules(
                                transaction,
                                transaction.smsBody,
                                activeRules
                            )
                            val entityWithRules = evaluatedEntity.copy(
                                merchantName = ImportParserUtils.resolveImportedMerchantName(
                                    rawMerchant = evaluatedEntity.merchantName,
                                    subcategory = evaluatedEntity.subcategory,
                                    category = evaluatedEntity.category,
                                    fallback = "Unknown Merchant"
                                )
                            )

                            val rowId = transactionRepository.insertTransaction(entityWithRules)
                            if (rowId != -1L) {
                                if (ruleApplications.isNotEmpty()) {
                                    val applicationsWithId = ruleApplications.map {
                                        it.copy(transactionId = rowId.toString())
                                    }
                                    ruleRepository.saveRuleApplications(applicationsWithId)
                                    ruleTagApplier.applyTagModifications(rowId, applicationsWithId, entityWithRules.ownerId.ifBlank { null })
                                }

                                val accountEntity = resolvedAccountEntities[compositeKey]
                                if (accountEntity != null && shouldUpdateBalances) {
                                    accountBalanceRepository.insertTransactionBalance(
                                        bankName = accountEntity.bankName,
                                        accountLast4 = accountEntity.accountLast4,
                                        amount = entityWithRules.amount,
                                        transactionType = entityWithRules.transactionType,
                                        explicitBalance = null,
                                        timestamp = entityWithRules.dateTime,
                                        transactionId = rowId,
                                        creditLimit = accountEntity.creditLimit,
                                        isCreditCard = accountEntity.isCreditCard,
                                        smsSource = sanitizeSmsBody("PDF Import: ${parsed.smsBody.take(200)}"),
                                        currency = entityWithRules.currency
                                    )
                                }

                                importedCount++
                            }
                        }
                    }

                    _uiState.update {
                        it.copy(
                            isPdfProcessing = false,
                            pdfAnalysisResult = null,
                            importExportMessage = "Successfully imported $importedCount transactions from PDF!",
                            hasNewAccountsCreated = newAccountsCreated
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e("DataPrivacyViewModel", "Error committing PDF import", e)
                _uiState.update { it.copy(isPdfProcessing = false, pdfProcessingError = e.message) }
            }
        }
    }

    fun dismissPdfImport() {
        _uiState.update { it.copy(isPdfProcessing = false, pdfAnalysisResult = null, pdfProcessingError = null) }
    }

    fun clearImportExportMessage() {
        _uiState.update { it.copy(importExportMessage = null, hasNewAccountsCreated = false) }
    }

    fun clearExportedFile() {
        _uiState.update { it.copy(exportedBackupFile = null) }
    }

    private fun sanitizeSmsBody(body: String): String {
        return body
            .replace(MASK_12_DIGIT_REGEX, "XXXXXXXXXXXX")
            .replace(MASK_LONG_DIGIT_REGEX, "XXXXXXXX")
    }

    private fun extractUtr(text: String?): String? {
        if (text == null) return null
        return UTR_REGEX.find(text)?.groupValues?.get(1)?.replace(NON_DIGIT_REGEX, "")
    }
}
