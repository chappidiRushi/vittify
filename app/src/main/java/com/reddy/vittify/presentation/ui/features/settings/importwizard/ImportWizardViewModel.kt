package com.reddy.vittify.presentation.ui.features.settings.importwizard

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.reddy.vittify.data.backup.BackupImporter
import com.reddy.vittify.data.backup.importwizard.CategoryMatchStatus
import com.reddy.vittify.data.backup.importwizard.ImportAccountItem
import com.reddy.vittify.data.backup.importwizard.ImportCategoryItem
import com.reddy.vittify.data.backup.importwizard.ImportSource
import com.reddy.vittify.data.backup.importwizard.ImportSubscriptionItem
import com.reddy.vittify.data.backup.importwizard.ImportTransactionItem
import com.reddy.vittify.data.backup.importwizard.ParsedImportData
import com.reddy.vittify.data.backup.importwizard.parsers.CashewSqliteParser
import com.reddy.vittify.data.backup.importwizard.parsers.CsvImportParser
import com.reddy.vittify.data.backup.importwizard.parsers.ExcelImportParser
import com.reddy.vittify.data.backup.importwizard.parsers.ImportParserUtils
import com.reddy.vittify.data.backup.importwizard.parsers.VittifyBackupParser
import com.reddy.vittify.data.backup.importwizard.templates.CsvTemplateGenerator
import com.reddy.vittify.data.backup.importwizard.templates.ExcelTemplateGenerator
import com.reddy.vittify.data.backup.sanitize
import com.reddy.vittify.data.database.VittifyDatabase
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.BudgetTagEntity
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.CategoryType
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.database.entity.SubscriptionEntity
import com.reddy.vittify.data.database.entity.SubscriptionState
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionItemTagEntity
import com.reddy.vittify.data.database.entity.TransactionTagEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.CategoryRepository
import com.reddy.vittify.data.repository.SubcategoryRepository
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.utils.NanoId
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDateTime
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ImportWizardViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: VittifyDatabase,
    private val backupImporter: BackupImporter,
    private val cashewSqliteParser: CashewSqliteParser,
    private val vittifyBackupParser: VittifyBackupParser,
    private val excelImportParser: ExcelImportParser,
    private val csvImportParser: CsvImportParser,
    private val excelTemplateGenerator: ExcelTemplateGenerator,
    private val csvTemplateGenerator: CsvTemplateGenerator,
    private val categoryRepository: CategoryRepository,
    private val subcategoryRepository: SubcategoryRepository,
    private val accountBalanceRepository: AccountBalanceRepository,
    private val p2pPreferences: P2pSyncPreferencesRepository
) : ViewModel() {

    companion object {
        private const val TAG = "ImportWizardViewModel"

        /**
         * Resolves the ownerId to store for a restored/imported record.
         * Preserves known partner and paired-device attribution while remapping
         * unknown foreign device IDs (e.g. backups from an old device/install)
         * to the current device ID so Data Sanitization does not flag them.
         */
        internal fun resolveRestoredOwnerId(
            rawOwnerId: String?,
            currentDeviceId: String,
            partnerUserId: String?,
            pairedDeviceIds: Set<String>
        ): String {
            val candidate = rawOwnerId?.trim().orEmpty()
            return when {
                candidate.isBlank() -> currentDeviceId
                candidate == currentDeviceId -> currentDeviceId
                !partnerUserId.isNullOrBlank() && candidate == partnerUserId -> candidate
                candidate in pairedDeviceIds -> candidate
                else -> currentDeviceId
            }
        }
    }

    private val _uiState = MutableStateFlow(ImportWizardUiState())
    val uiState: StateFlow<ImportWizardUiState> = _uiState.asStateFlow()

    init {
        loadExistingAppData()
    }

    private fun loadExistingAppData() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val cats = categoryRepository.getAllCategories().first()
                val subcats = subcategoryRepository.getAllSubcategories().first()
                val accounts = accountBalanceRepository.getAllBalances().first()
                val subcatMap = subcats.groupBy { it.categoryId }

                _uiState.update {
                    it.copy(
                        existingCategories = cats,
                        existingSubcategories = subcats,
                        subcategoriesMap = subcatMap,
                        existingAccounts = accounts
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error loading existing app data", e)
            }
        }
    }

    fun selectSource(source: ImportSource) {
        _uiState.update {
            it.copy(
                selectedSource = source,
                currentStep = ImportWizardStep.WARNING,
                errorMessage = null
            )
        }
    }

    fun parseSelectedFile(uri: Uri) {
        val source = _uiState.value.selectedSource ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isParsing = true, currentStep = ImportWizardStep.PARSING, errorMessage = null) }
            try {
                val updatedState = withContext(Dispatchers.Default) {
                    val parsed: ParsedImportData = withContext(Dispatchers.IO) {
                        when (source) {
                            ImportSource.VITTIFY -> vittifyBackupParser.parse(uri)
                            ImportSource.EXCEL -> excelImportParser.parse(uri)
                            ImportSource.CASHEW_SQLITE -> cashewSqliteParser.parse(uri)
                            ImportSource.CSV -> csvImportParser.parse(uri)
                        }
                    }

                    val matchedCategories = autoMapCategories(parsed.categories, source)
                    val matchedTransactions = autoMapTransactions(parsed.transactions, parsed.accounts, source)

                    _uiState.value.copy(
                        isParsing = false,
                        sourceUri = uri,
                        parsedData = parsed,
                        accounts = parsed.accounts,
                        categories = matchedCategories,
                        subscriptions = parsed.subscriptions,
                        transactions = matchedTransactions,
                        currentStep = determineFirstPreviewStep(parsed)
                    ).withDerivedCounts()
                }
                _uiState.value = updatedState
            } catch (e: Exception) {
                Log.e(TAG, "Parsing failed", e)
                _uiState.update {
                    it.copy(
                        isParsing = false,
                        errorMessage = "Failed to parse file: ${e.message}",
                        currentStep = ImportWizardStep.SELECT_SOURCE
                    )
                }
            }
        }
    }

    private fun determineFirstPreviewStep(data: ParsedImportData): ImportWizardStep {
        return when {
            data.accounts.isNotEmpty() -> ImportWizardStep.PREVIEW_BANKS
            data.categories.isNotEmpty() -> ImportWizardStep.PREVIEW_CATEGORIES
            data.subscriptions.isNotEmpty() -> ImportWizardStep.PREVIEW_SUBSCRIPTIONS
            data.transactions.isNotEmpty() -> ImportWizardStep.PREVIEW_TRANSACTIONS
            else -> ImportWizardStep.PREVIEW_SUMMARY
        }
    }

    private fun autoMapCategories(
        imported: List<ImportCategoryItem>,
        source: ImportSource
    ): List<ImportCategoryItem> {
        val appCats = _uiState.value.existingCategories
        val appSubcats = _uiState.value.existingSubcategories

        return imported.map { item ->
            val cleanName = item.name.trim().lowercase(Locale.ROOT)

            // For native Vittify backup restores:
            // - System categories/subcategories match existing system entries (createAsNew = false)
            // - Custom (non-system) categories/subcategories MUST be restored after wipe (createAsNew = true)
            if (source == ImportSource.VITTIFY) {
                if (item.isSystem) {
                    if (item.parentCategoryName.isNullOrBlank()) {
                        val matchKey = (item.defaultName ?: item.name).trim().lowercase(Locale.ROOT)
                        val exactSys = appCats.firstOrNull {
                            it.isSystem && (
                                (it.defaultName ?: it.name).trim().lowercase(Locale.ROOT) == matchKey ||
                                    it.name.trim().lowercase(Locale.ROOT) == cleanName
                                )
                        }
                        if (exactSys != null) {
                            return@map item.copy(
                                matchStatus = CategoryMatchStatus.EXACT_MATCH,
                                mappedCategoryId = exactSys.id,
                                mappedCategoryName = item.name,
                                createAsNew = false
                            )
                        }
                    } else {
                        val parentNameLow = item.parentCategoryName.trim().lowercase(Locale.ROOT)
                        val exactParent = appCats.firstOrNull {
                            it.name.trim().lowercase(Locale.ROOT) == parentNameLow ||
                                (it.defaultName ?: "").trim().lowercase(Locale.ROOT) == parentNameLow
                        }
                        val exactSysSub = if (exactParent != null) {
                            appSubcats.firstOrNull {
                                it.categoryId == exactParent.id &&
                                    it.isSystem &&
                                    ((it.defaultName ?: it.name).trim().lowercase(Locale.ROOT) == cleanName ||
                                        it.name.trim().lowercase(Locale.ROOT) == cleanName)
                            }
                        } else null
                        if (exactSysSub != null && exactParent != null) {
                            return@map item.copy(
                                matchStatus = CategoryMatchStatus.EXACT_MATCH,
                                mappedCategoryId = exactParent.id,
                                mappedCategoryName = exactParent.name,
                                mappedSubcategoryId = exactSysSub.id,
                                mappedSubcategoryName = item.name,
                                createAsNew = false
                            )
                        }
                    }
                }
                return@map item.copy(
                    matchStatus = CategoryMatchStatus.NEW_CATEGORY,
                    createAsNew = true
                )
            }

            // External sources (CSV / Excel / Cashew): map onto existing in-app categories/subcategories
            if (!item.parentCategoryName.isNullOrBlank()) {
                val parentLow = item.parentCategoryName.trim().lowercase(Locale.ROOT)
                val exactParent = appCats.firstOrNull { it.name.trim().lowercase(Locale.ROOT) == parentLow }
                val exactSub = if (exactParent != null) {
                    appSubcats.firstOrNull {
                        it.categoryId == exactParent.id && it.name.trim().lowercase(Locale.ROOT) == cleanName
                    }
                } else {
                    appSubcats.firstOrNull { it.name.trim().lowercase(Locale.ROOT) == cleanName }
                }
                if (exactSub != null) {
                    val parent = appCats.firstOrNull { it.id == exactSub.categoryId }
                    return@map item.copy(
                        matchStatus = CategoryMatchStatus.EXACT_MATCH,
                        mappedCategoryId = exactSub.categoryId,
                        mappedCategoryName = parent?.name,
                        mappedSubcategoryId = exactSub.id,
                        mappedSubcategoryName = exactSub.name,
                        createAsNew = false
                    )
                }
                return@map item.copy(
                    matchStatus = CategoryMatchStatus.NEW_CATEGORY,
                    createAsNew = true
                )
            }

            // 1. Exact match on parent category
            val exactCat = appCats.firstOrNull { it.name.trim().lowercase(Locale.ROOT) == cleanName }
            if (exactCat != null) {
                return@map item.copy(
                    matchStatus = CategoryMatchStatus.EXACT_MATCH,
                    mappedCategoryId = exactCat.id,
                    mappedCategoryName = exactCat.name,
                    createAsNew = false
                )
            }

            // 2. Exact match on subcategory
            val exactSub = appSubcats.firstOrNull { it.name.trim().lowercase(Locale.ROOT) == cleanName }
            if (exactSub != null) {
                val parent = appCats.firstOrNull { it.id == exactSub.categoryId }
                return@map item.copy(
                    matchStatus = CategoryMatchStatus.EXACT_MATCH,
                    mappedCategoryId = exactSub.categoryId,
                    mappedCategoryName = parent?.name,
                    mappedSubcategoryId = exactSub.id,
                    mappedSubcategoryName = exactSub.name,
                    createAsNew = false
                )
            }

            // 3. Fuzzy / partial match
            val fuzzyCat = appCats.firstOrNull {
                val catLow = it.name.trim().lowercase(Locale.ROOT)
                cleanName.contains(catLow) || catLow.contains(cleanName)
            }
            if (fuzzyCat != null) {
                return@map item.copy(
                    matchStatus = CategoryMatchStatus.SUGGESTED_MATCH,
                    mappedCategoryId = fuzzyCat.id,
                    mappedCategoryName = fuzzyCat.name,
                    createAsNew = false
                )
            }

            // Otherwise, keep as new category
            item.copy(
                matchStatus = CategoryMatchStatus.NEW_CATEGORY,
                createAsNew = true
            )
        }
    }

    private fun autoMapTransactions(
        transactions: List<ImportTransactionItem>,
        accounts: List<ImportAccountItem>,
        source: ImportSource
    ): List<ImportTransactionItem> {
        val validAccountIds = accounts.map { it.id }.toSet()
        val accountsByName = accounts.groupBy { it.bankName.trim().lowercase(Locale.ROOT) }
        val accountsByLast4 = accounts.filter { it.accountLast4.isNotBlank() }.groupBy { it.accountLast4.trim() }

        return transactions.map { txn ->
            val existingValidFrom = txn.mappedAccountId?.takeIf { it in validAccountIds }
            val bankMatch = txn.originalBankName?.let { accountsByName[it.trim().lowercase(Locale.ROOT)]?.singleOrNull() }
            val last4Match = txn.originalAccountLast4?.takeIf { it.isNotBlank() }?.let { accountsByLast4[it.trim()]?.singleOrNull() }

            val fromAccount = if (source == ImportSource.VITTIFY) {
                existingValidFrom ?: bankMatch?.id ?: last4Match?.id
            } else {
                existingValidFrom ?: bankMatch?.id ?: last4Match?.id ?: accounts.firstOrNull()?.id
            }

            val isTransfer = txn.transactionType == TransactionType.TRANSFER
            val toAccount = if (isTransfer) {
                val existingValidTo = txn.mappedToAccountId?.takeIf { it in validAccountIds }
                val toBankMatch = txn.toBankName?.let { accountsByName[it.trim().lowercase(Locale.ROOT)]?.singleOrNull() }
                val toLast4Match = txn.toAccountLast4?.takeIf { it.isNotBlank() }?.let { accountsByLast4[it.trim()]?.singleOrNull() }
                if (source == ImportSource.VITTIFY) {
                    existingValidTo ?: toBankMatch?.id ?: toLast4Match?.id
                } else {
                    existingValidTo ?: toBankMatch?.id ?: toLast4Match?.id
                        ?: accounts.firstOrNull { it.id != fromAccount }?.id ?: accounts.firstOrNull()?.id
                }
            } else null

            txn.copy(
                mappedAccountId = fromAccount,
                mappedToAccountId = toAccount
            )
        }
    }

    fun mapTransactionToAccount(index: Int, toAccountId: String) {
        val list = _uiState.value.transactions.toMutableList()
        if (index in list.indices) {
            val toAcc = _uiState.value.accounts.firstOrNull { it.id == toAccountId }
            list[index] = list[index].copy(
                mappedToAccountId = toAccountId,
                toBankName = toAcc?.bankName,
                toAccountLast4 = toAcc?.accountLast4,
                targetCurrency = toAcc?.currency ?: list[index].targetCurrency
            )
            _uiState.update { it.copy(transactions = list).withDerivedCounts() }
        }
    }

    // --- STEP NAVIGATION ---
    fun goToNextStep() {
        val current = _uiState.value.currentStep
        val next = when (current) {
            ImportWizardStep.PREVIEW_BANKS -> ImportWizardStep.PREVIEW_CATEGORIES
            ImportWizardStep.PREVIEW_CATEGORIES -> {
                if (_uiState.value.subscriptions.isNotEmpty()) ImportWizardStep.PREVIEW_SUBSCRIPTIONS
                else ImportWizardStep.PREVIEW_TRANSACTIONS
            }
            ImportWizardStep.PREVIEW_SUBSCRIPTIONS -> ImportWizardStep.PREVIEW_TRANSACTIONS
            ImportWizardStep.PREVIEW_TRANSACTIONS -> ImportWizardStep.PREVIEW_SUMMARY
            ImportWizardStep.PREVIEW_SUMMARY -> ImportWizardStep.IMPORTING
            else -> current
        }
        _uiState.update { it.copy(currentStep = next) }
    }

    fun goToPreviousStep() {
        val current = _uiState.value.currentStep
        val prev = when (current) {
            ImportWizardStep.WARNING -> ImportWizardStep.SELECT_SOURCE
            ImportWizardStep.PARSING -> ImportWizardStep.WARNING
            ImportWizardStep.PREVIEW_BANKS -> ImportWizardStep.WARNING
            ImportWizardStep.PREVIEW_CATEGORIES -> {
                if (_uiState.value.accounts.isNotEmpty()) ImportWizardStep.PREVIEW_BANKS
                else ImportWizardStep.WARNING
            }
            ImportWizardStep.PREVIEW_SUBSCRIPTIONS -> ImportWizardStep.PREVIEW_CATEGORIES
            ImportWizardStep.PREVIEW_TRANSACTIONS -> {
                if (_uiState.value.subscriptions.isNotEmpty()) ImportWizardStep.PREVIEW_SUBSCRIPTIONS
                else ImportWizardStep.PREVIEW_CATEGORIES
            }
            ImportWizardStep.PREVIEW_SUMMARY -> ImportWizardStep.PREVIEW_TRANSACTIONS
            else -> current
        }
        _uiState.update { it.copy(currentStep = prev) }
    }

    // --- ACCOUNTS PREVIEW OPERATIONS ---
    fun toggleAccount(index: Int) {
        val list = _uiState.value.accounts.toMutableList()
        if (index in list.indices) {
            list[index] = list[index].copy(isSelected = !list[index].isSelected)
            val updatedTracker = _uiState.value.rangeTrackerBanks.withToggled(index)
            _uiState.update { it.copy(accounts = list, rangeTrackerBanks = updatedTracker).withDerivedCounts() }
        }
    }

    fun selectAllAccounts() {
        _uiState.update { state ->
            state.copy(
                accounts = state.accounts.map { it.copy(isSelected = true) },
                rangeTrackerBanks = state.rangeTrackerBanks.reset()
            ).withDerivedCounts()
        }
    }

    fun deselectAllAccounts() {
        _uiState.update { state ->
            state.copy(
                accounts = state.accounts.map { it.copy(isSelected = false) },
                rangeTrackerBanks = state.rangeTrackerBanks.reset()
            ).withDerivedCounts()
        }
    }

    fun applyRangeSelectionAccounts() {
        val range = _uiState.value.rangeTrackerBanks.rangeIndices ?: return
        _uiState.update { state ->
            state.copy(
                accounts = state.accounts.mapIndexed { idx, item ->
                    if (idx in range) item.copy(isSelected = true) else item
                },
                rangeTrackerBanks = state.rangeTrackerBanks.reset()
            ).withDerivedCounts()
        }
    }

    fun updateAccount(index: Int, updatedAccount: ImportAccountItem) {
        val list = _uiState.value.accounts.toMutableList()
        if (index in list.indices) {
            val oldAccount = list[index]
            list[index] = updatedAccount
            val updatedTxns = _uiState.value.transactions.map { txn ->
                var next = txn
                if (next.mappedAccountId == oldAccount.id) {
                    next = next.copy(
                        mappedAccountId = updatedAccount.id,
                        originalBankName = updatedAccount.bankName,
                        originalAccountLast4 = updatedAccount.accountLast4,
                        currency = updatedAccount.currency
                    )
                }
                if (next.mappedToAccountId == oldAccount.id) {
                    next = next.copy(
                        mappedToAccountId = updatedAccount.id,
                        toBankName = updatedAccount.bankName,
                        toAccountLast4 = updatedAccount.accountLast4,
                        targetCurrency = updatedAccount.currency
                    )
                }
                next
            }
            _uiState.update { it.copy(accounts = list, transactions = updatedTxns).withDerivedCounts() }
        }
    }

    // --- CATEGORIES PREVIEW OPERATIONS ---
    fun toggleCategory(index: Int) {
        val list = _uiState.value.categories.toMutableList()
        if (index in list.indices) {
            list[index] = list[index].copy(isSelected = !list[index].isSelected)
            val updatedTracker = _uiState.value.rangeTrackerCategories.withToggled(index)
            _uiState.update { it.copy(categories = list, rangeTrackerCategories = updatedTracker).withDerivedCounts() }
        }
    }

    fun selectAllCategories() {
        _uiState.update { state ->
            state.copy(
                categories = state.categories.map { it.copy(isSelected = true) },
                rangeTrackerCategories = state.rangeTrackerCategories.reset()
            ).withDerivedCounts()
        }
    }

    fun deselectAllCategories() {
        _uiState.update { state ->
            state.copy(
                categories = state.categories.map { it.copy(isSelected = false) },
                rangeTrackerCategories = state.rangeTrackerCategories.reset()
            ).withDerivedCounts()
        }
    }

    fun applyRangeSelectionCategories() {
        val range = _uiState.value.rangeTrackerCategories.rangeIndices ?: return
        _uiState.update { state ->
            state.copy(
                categories = state.categories.mapIndexed { idx, item ->
                    if (idx in range) item.copy(isSelected = true) else item
                },
                rangeTrackerCategories = state.rangeTrackerCategories.reset()
            ).withDerivedCounts()
        }
    }

    fun mapCategorySelection(index: Int, category: CategoryEntity, subcategory: SubcategoryEntity?) {
        val list = _uiState.value.categories.toMutableList()
        if (index in list.indices) {
            if (subcategory == null) {
                // User picked parent category: will create a subcategory named item.name under this category
                list[index] = list[index].copy(
                    matchStatus = CategoryMatchStatus.EXACT_MATCH,
                    mappedCategoryId = category.id,
                    mappedCategoryName = category.name,
                    mappedSubcategoryId = null,
                    mappedSubcategoryName = null,
                    createAsSubcategoryUnderParent = true,
                    createAsNew = false
                )
            } else {
                // User picked existing subcategory: map directly to this subcategory
                list[index] = list[index].copy(
                    matchStatus = CategoryMatchStatus.EXACT_MATCH,
                    mappedCategoryId = category.id,
                    mappedCategoryName = category.name,
                    mappedSubcategoryId = subcategory.id,
                    mappedSubcategoryName = subcategory.name,
                    createAsSubcategoryUnderParent = false,
                    createAsNew = false
                )
            }
            _uiState.update { it.copy(categories = list).withDerivedCounts() }
        }
    }

    fun toggleCreateCategoryAsNew(index: Int, isNew: Boolean) {
        val list = _uiState.value.categories.toMutableList()
        if (index in list.indices) {
            list[index] = list[index].copy(
                createAsNew = isNew,
                createAsSubcategoryUnderParent = false,
                matchStatus = if (isNew) CategoryMatchStatus.NEW_CATEGORY else list[index].matchStatus,
                mappedCategoryId = if (isNew) null else list[index].mappedCategoryId,
                mappedCategoryName = if (isNew) null else list[index].mappedCategoryName,
                mappedSubcategoryId = if (isNew) null else list[index].mappedSubcategoryId,
                mappedSubcategoryName = if (isNew) null else list[index].mappedSubcategoryName
            )
            _uiState.update { it.copy(categories = list).withDerivedCounts() }
        }
    }

    // --- SUBSCRIPTIONS PREVIEW OPERATIONS ---
    fun toggleSubscription(index: Int) {
        val list = _uiState.value.subscriptions.toMutableList()
        if (index in list.indices) {
            list[index] = list[index].copy(isSelected = !list[index].isSelected)
            val updatedTracker = _uiState.value.rangeTrackerSubscriptions.withToggled(index)
            _uiState.update { it.copy(subscriptions = list, rangeTrackerSubscriptions = updatedTracker).withDerivedCounts() }
        }
    }

    fun selectAllSubscriptions() {
        _uiState.update { state ->
            state.copy(
                subscriptions = state.subscriptions.map { it.copy(isSelected = true) },
                rangeTrackerSubscriptions = state.rangeTrackerSubscriptions.reset()
            ).withDerivedCounts()
        }
    }

    fun deselectAllSubscriptions() {
        _uiState.update { state ->
            state.copy(
                subscriptions = state.subscriptions.map { it.copy(isSelected = false) },
                rangeTrackerSubscriptions = state.rangeTrackerSubscriptions.reset()
            ).withDerivedCounts()
        }
    }

    fun applyRangeSelectionSubscriptions() {
        val range = _uiState.value.rangeTrackerSubscriptions.rangeIndices ?: return
        _uiState.update { state ->
            state.copy(
                subscriptions = state.subscriptions.mapIndexed { idx, item ->
                    if (idx in range) item.copy(isSelected = true) else item
                },
                rangeTrackerSubscriptions = state.rangeTrackerSubscriptions.reset()
            ).withDerivedCounts()
        }
    }

    // --- TRANSACTIONS PREVIEW OPERATIONS ---
    fun toggleTransaction(index: Int) {
        val list = _uiState.value.transactions.toMutableList()
        if (index in list.indices) {
            list[index] = list[index].copy(isSelected = !list[index].isSelected)
            val updatedTracker = _uiState.value.rangeTrackerTransactions.withToggled(index)
            _uiState.update { it.copy(transactions = list, rangeTrackerTransactions = updatedTracker).withDerivedCounts() }
        }
    }

    fun selectAllTransactions() {
        _uiState.update { state ->
            state.copy(
                transactions = state.transactions.map { it.copy(isSelected = true) },
                rangeTrackerTransactions = state.rangeTrackerTransactions.reset()
            ).withDerivedCounts()
        }
    }

    fun deselectAllTransactions() {
        _uiState.update { state ->
            state.copy(
                transactions = state.transactions.map { it.copy(isSelected = false) },
                rangeTrackerTransactions = state.rangeTrackerTransactions.reset()
            ).withDerivedCounts()
        }
    }

    fun applyRangeSelectionTransactions() {
        val range = _uiState.value.rangeTrackerTransactions.rangeIndices ?: return
        _uiState.update { state ->
            state.copy(
                transactions = state.transactions.mapIndexed { idx, item ->
                    if (idx in range) item.copy(isSelected = true) else item
                },
                rangeTrackerTransactions = state.rangeTrackerTransactions.reset()
            ).withDerivedCounts()
        }
    }

    fun mapTransactionAccount(index: Int, accountId: String) {
        val list = _uiState.value.transactions.toMutableList()
        if (index in list.indices) {
            val acc = _uiState.value.accounts.firstOrNull { it.id == accountId }
            list[index] = list[index].copy(
                mappedAccountId = accountId,
                originalBankName = acc?.bankName ?: list[index].originalBankName,
                originalAccountLast4 = acc?.accountLast4 ?: list[index].originalAccountLast4
            )
            _uiState.update { it.copy(transactions = list).withDerivedCounts() }
        }
    }

    fun bulkMapUnmappedTransactions(accountId: String) {
        _uiState.update { state ->
            state.copy(
                transactions = state.transactions.map { txn ->
                    if (txn.mappedAccountId.isNullOrBlank()) txn.copy(mappedAccountId = accountId) else txn
                }
            ).withDerivedCounts()
        }
    }

    // --- IMPORT EXECUTION WITH DATA WIPE ---
    fun executeImport() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    currentStep = ImportWizardStep.IMPORTING,
                    importProgressFraction = 0.05f,
                    importProgressMessage = "Preparing database..."
                )
            }

            try {
                withContext(Dispatchers.IO) {
                    val stateSnapshot = _uiState.value
                    val source = stateSnapshot.selectedSource
                    val vittifyBackup = stateSnapshot.parsedData?.vittifyBackup
                    val currentDeviceId = p2pPreferences.getDeviceId()
                    val partnerUserId = p2pPreferences.getPartnerUserId()
                    val pairedDeviceIds = p2pPreferences.getPairedDevices()
                        .map { it.deviceId }
                        .filter { it.isNotBlank() }
                        .toSet()

                    // Guard: preferences/rules/budgets-only Vittify backup should restore those settings
                    // without wiping user transactions/accounts or creating dummy accounts.
                    val isMetadataOnlyVittifyBackup = source == ImportSource.VITTIFY &&
                        vittifyBackup != null &&
                        stateSnapshot.accounts.isEmpty() &&
                        stateSnapshot.transactions.isEmpty() &&
                        stateSnapshot.subscriptions.isEmpty() &&
                        stateSnapshot.categories.none { !it.isSystem }

                    if (isMetadataOnlyVittifyBackup && vittifyBackup != null) {
                        _uiState.update { it.copy(importProgressFraction = 0.45f, importProgressMessage = "Restoring settings & rules...") }
                        stateSnapshot.sourceUri?.let { backupImporter.extractBackupFiles(it) }
                        database.withTransaction {
                            val dbSnap = vittifyBackup.database
                            if (dbSnap.rules.isNotEmpty()) {
                                database.ruleDao().deleteAllRules()
                                dbSnap.rules.forEach { database.ruleDao().insertRule(it.sanitize()) }
                            }
                            if (dbSnap.exchangeRates.isNotEmpty()) {
                                dbSnap.exchangeRates.forEach { database.exchangeRateDao().insertExchangeRate(it.sanitize()) }
                            }
                            if (dbSnap.merchantMappings.isNotEmpty()) {
                                dbSnap.merchantMappings.forEach { database.merchantMappingDao().insertMapping(it.sanitize()) }
                            }
                            if (dbSnap.budgets.isNotEmpty() || dbSnap.tags.isNotEmpty()) {
                                val tagIdMap = mutableMapOf<Long, Long>()
                                dbSnap.tags.forEach { rawTag ->
                                    val tag = rawTag.sanitize()
                                    if (tag.name.isBlank()) return@forEach
                                    val owner = resolveRestoredOwnerId(tag.ownerId, currentDeviceId, partnerUserId, pairedDeviceIds)
                                    val existing = database.tagDao().findTagByNaturalKey(owner, tag.type, tag.normalizedName)
                                        ?: database.tagDao().findTagByNaturalKey("", tag.type, tag.normalizedName)
                                    val newId = existing?.id ?: database.tagDao().insertTagReplace(tag.copy(id = 0, ownerId = owner))
                                    if (rawTag.id != 0L && newId > 0L) tagIdMap[rawTag.id] = newId
                                }
                                val budgetIdMap = mutableMapOf<Long, Long>()
                                dbSnap.budgets.forEach { b ->
                                    val sanitized = b.sanitize().copy(
                                        id = 0,
                                        ownerId = resolveRestoredOwnerId(b.ownerId, currentDeviceId, partnerUserId, pairedDeviceIds)
                                    )
                                    val newId = database.budgetDao().insertBudget(sanitized)
                                    if (b.id != 0L) budgetIdMap[b.id] = newId
                                }
                                dbSnap.budgetCategoryLimits.forEach { limit ->
                                    val newBudgetId = budgetIdMap[limit.budgetId] ?: return@forEach
                                    database.budgetDao().insertCategoryLimit(limit.copy(id = 0, budgetId = newBudgetId))
                                }
                                val bTags = dbSnap.budgetTags.mapNotNull { ref ->
                                    val nb = budgetIdMap[ref.budgetId] ?: return@mapNotNull null
                                    val nt = tagIdMap[ref.tagId] ?: return@mapNotNull null
                                    BudgetTagEntity(nb, nt)
                                }
                                if (bTags.isNotEmpty()) database.budgetDao().insertBudgetTags(bTags)
                                val bCats = dbSnap.budgetScopeCategories.mapNotNull { sc ->
                                    val nb = budgetIdMap[sc.budgetId] ?: return@mapNotNull null
                                    sc.sanitize().copy(id = 0, budgetId = nb)
                                }
                                if (bCats.isNotEmpty()) database.budgetDao().insertScopeCategories(bCats)
                            }
                            if (dbSnap.webhookProfiles.isNotEmpty()) {
                                backupImporter.restoreWebhookProfiles(dbSnap.webhookProfiles)
                            }
                            backupImporter.restorePreferences(vittifyBackup.preferences)
                        }
                        p2pPreferences.setInitialDataSeeded(false)

                        _uiState.update {
                            it.copy(
                                importProgressFraction = 1f,
                                importProgressMessage = "Import completed successfully!",
                                importedAccountsCount = 0,
                                importedCategoriesCount = 0,
                                importedSubscriptionsCount = 0,
                                importedTransactionsCount = 0,
                                currentStep = ImportWizardStep.SUCCESS
                            )
                        }
                        return@withContext
                    }

                    // Extract ZIP attachments and profile images ONLY once user confirms import
                    if (source == ImportSource.VITTIFY) {
                        stateSnapshot.sourceUri?.let { backupImporter.extractBackupFiles(it) }
                    }

                    database.withTransaction {
                        // 1. Wipe existing local data while PRESERVING default system categories & paired partner data
                        _uiState.update { it.copy(importProgressFraction = 0.15f, importProgressMessage = "Wiping existing data...") }
                        val preservePartnerRows = !partnerUserId.isNullOrBlank() || p2pPreferences.isCoupleTrackingEnabled()
                        if (preservePartnerRows) {
                            val isLocal: (String) -> Boolean = { owner ->
                                com.reddy.vittify.data.sync.model.isLocalOwnerRecord(owner, currentDeviceId, partnerUserId)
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
                        database.subcategoryDao().deleteNonSystemSubcategories()
                        database.categoryDao().deleteNonSystemCategories()
                        database.merchantMappingDao().deleteAllMappings()
                        database.unrecognizedSmsDao().purgeAll()
                        database.ruleDao().deleteAllRules()
                        database.ruleApplicationDao().deleteAllApplications()
                        database.exchangeRateDao().deleteAllRates()

                        // 2. Insert Selected Bank Accounts (preserving full metadata)
                        _uiState.update { it.copy(importProgressFraction = 0.35f, importProgressMessage = "Importing bank accounts...") }
                        val activeAccounts = stateSnapshot.accounts.filter { it.isSelected }
                        val accountIdMap = mutableMapOf<String, String>() // oldId -> newId

                        activeAccounts.forEach { acc ->
                            val finalId = acc.id.ifBlank { NanoId.generate() }
                            val entity = AccountBalanceEntity(
                                id = finalId,
                                bankName = acc.bankName,
                                accountLast4 = acc.accountLast4,
                                accountName = acc.accountName,
                                balance = acc.balance,
                                currency = acc.currency,
                                isCreditCard = acc.isCreditCard,
                                isWallet = acc.isWallet,
                                creditLimit = acc.creditLimit,
                                iconResId = acc.iconResId,
                                iconName = acc.iconName,
                                color = acc.color,
                                isSample = acc.isSample,
                                customId = acc.customId,
                                timestamp = acc.timestamp ?: LocalDateTime.now(),
                                createdAt = acc.createdAt ?: LocalDateTime.now(),
                                updatedAt = acc.updatedAt ?: LocalDateTime.now(),
                                ownerId = resolveRestoredOwnerId(acc.ownerId, currentDeviceId, partnerUserId, pairedDeviceIds)
                            )
                            database.accountBalanceDao().insertBalance(entity)
                            acc.originalId?.let { accountIdMap[it] = finalId }
                            accountIdMap[acc.id] = finalId
                        }

                        // Fallback default wallet only for non-empty non-Vittify imports with no accounts selected
                        val activeTransactions = stateSnapshot.transactions.filter { it.isSelected }
                        val primaryAccountId: String? = activeAccounts.firstOrNull()?.id ?: if (
                            source != ImportSource.VITTIFY && activeTransactions.isNotEmpty()
                        ) {
                            val defaultAcc = AccountBalanceEntity(
                                id = NanoId.generate(),
                                bankName = "Primary Account",
                                accountLast4 = "wallet",
                                accountName = "Primary Account",
                                isWallet = true,
                                ownerId = currentDeviceId
                            )
                            database.accountBalanceDao().insertBalance(defaultAcc)
                            defaultAcc.id
                        } else null

                        // 3. Insert / Map Categories & Subcategories
                        _uiState.update { it.copy(importProgressFraction = 0.55f, importProgressMessage = "Configuring categories...") }
                        val activeCategories = stateSnapshot.categories.filter { it.isSelected }
                        val categoryNameToFinalName = mutableMapOf<String, String>()
                        val subcategoryKeyToFinalPair = mutableMapOf<Pair<String, String>, Pair<String, String>>()
                        val subcategoryNameFallbackMap = mutableMapOf<String, String>()

                        // Pass 3a: Parent categories first (so subcategories always find customized/new parents)
                        activeCategories.filter { it.parentCategoryName.isNullOrBlank() }.forEach { cat ->
                            if (source == ImportSource.VITTIFY && cat.isSystem) {
                                val defaultKey = (cat.defaultName ?: cat.name).trim()
                                val allExisting = database.categoryDao().getAllCategories().first()
                                val existingSys = allExisting.firstOrNull {
                                    it.isSystem && (
                                        (it.defaultName ?: it.name).equals(defaultKey, ignoreCase = true) ||
                                            it.name.equals(cat.name, ignoreCase = true)
                                        )
                                }
                                if (existingSys != null) {
                                    val nameCollision = existingSys.name != cat.name &&
                                        database.categoryDao().getCategoryByName(cat.name) != null
                                    val targetName = if (nameCollision) existingSys.name else cat.name
                                    database.categoryDao().updateCategory(
                                        existingSys.copy(
                                            name = targetName,
                                            description = cat.description.ifBlank { existingSys.description },
                                            color = cat.color,
                                            iconResId = if (cat.iconResId != 0) cat.iconResId else existingSys.iconResId,
                                            iconName = cat.iconName.ifBlank { existingSys.iconName },
                                            isIncome = cat.categoryType == CategoryType.INCOME,
                                            categoryType = cat.categoryType,
                                            displayOrder = cat.displayOrder
                                        )
                                    )
                                    categoryNameToFinalName[cat.name] = targetName
                                    return@forEach
                                }
                            }

                            if (cat.createAsNew) {
                                val existing = database.categoryDao().getCategoryByName(cat.name)
                                if (existing == null) {
                                    val catEntity = CategoryEntity(
                                        name = cat.name,
                                        color = cat.color,
                                        iconResId = cat.iconResId,
                                        iconName = cat.iconName,
                                        description = cat.description,
                                        isSystem = cat.isSystem,
                                        isIncome = cat.categoryType == CategoryType.INCOME,
                                        categoryType = cat.categoryType,
                                        displayOrder = cat.displayOrder,
                                        defaultName = cat.defaultName,
                                        defaultColor = cat.defaultColor,
                                        defaultIconResId = cat.defaultIconResId,
                                        defaultIconName = cat.defaultIconName,
                                        defaultDescription = cat.defaultDescription,
                                        defaultCategoryType = cat.defaultCategoryType
                                    )
                                    database.categoryDao().insertCategory(catEntity)
                                }
                                categoryNameToFinalName[cat.name] = cat.name
                            } else if (cat.createAsSubcategoryUnderParent && cat.mappedCategoryId != null) {
                                val existingSubs = database.subcategoryDao().getSubcategoriesByCategoryId(cat.mappedCategoryId).first()
                                if (existingSubs.none { it.name.equals(cat.name, ignoreCase = true) }) {
                                    database.subcategoryDao().insertSubcategory(
                                        SubcategoryEntity(
                                            categoryId = cat.mappedCategoryId,
                                            name = cat.name,
                                            color = cat.color,
                                            iconResId = cat.iconResId,
                                            iconName = cat.iconName
                                        )
                                    )
                                }
                                val parentFinal = cat.mappedCategoryName ?: ""
                                categoryNameToFinalName[cat.name] = parentFinal
                                subcategoryKeyToFinalPair[cat.name to cat.name] = parentFinal to cat.name
                                subcategoryNameFallbackMap[cat.name] = cat.name
                            } else {
                                cat.mappedCategoryName?.let { mappedParent ->
                                    categoryNameToFinalName[cat.name] = mappedParent
                                }
                                cat.mappedSubcategoryName?.let { mappedSub ->
                                    val mappedParent = cat.mappedCategoryName ?: cat.name
                                    subcategoryKeyToFinalPair[cat.name to cat.name] = mappedParent to mappedSub
                                    subcategoryNameFallbackMap[cat.name] = mappedSub
                                }
                            }
                        }

                        // Pass 3b: Subcategories (keyed by parentCategoryName + name to avoid collisions)
                        activeCategories.filter { !it.parentCategoryName.isNullOrBlank() }.forEach { sub ->
                            val rawParentName = sub.parentCategoryName!!
                            val resolvedParentName = categoryNameToFinalName[rawParentName] ?: rawParentName

                            if (sub.createAsNew || (source == ImportSource.VITTIFY && !sub.isSystem)) {
                                if (sub.createAsNew || sub.mappedCategoryId == null) {
                                    var parent = database.categoryDao().getCategoryByName(resolvedParentName)
                                    if (parent == null) {
                                        val parentEntity = CategoryEntity(
                                            name = resolvedParentName,
                                            color = "#757575",
                                            isIncome = sub.isIncome,
                                            categoryType = sub.categoryType
                                        )
                                        val pId = database.categoryDao().insertCategory(parentEntity)
                                        parent = database.categoryDao().getCategoryById(pId)
                                    }
                                    if (parent != null) {
                                        val existingSubs = database.subcategoryDao().getSubcategoriesByCategoryId(parent.id).first()
                                        if (existingSubs.none { it.name.equals(sub.name, ignoreCase = true) }) {
                                            database.subcategoryDao().insertSubcategory(
                                                SubcategoryEntity(
                                                    categoryId = parent.id,
                                                    name = sub.name,
                                                    color = sub.color,
                                                    iconResId = sub.iconResId,
                                                    iconName = sub.iconName,
                                                    isSystem = sub.isSystem,
                                                    defaultName = sub.defaultName,
                                                    defaultColor = sub.defaultColor,
                                                    defaultIconResId = sub.defaultIconResId,
                                                    defaultIconName = sub.defaultIconName
                                                )
                                            )
                                        }
                                        subcategoryKeyToFinalPair[rawParentName to sub.name] = parent.name to sub.name
                                        subcategoryNameFallbackMap[sub.name] = sub.name
                                    }
                                } else {
                                    val parentName = sub.mappedCategoryName ?: resolvedParentName
                                    val subName = sub.mappedSubcategoryName ?: sub.name
                                    subcategoryKeyToFinalPair[rawParentName to sub.name] = parentName to subName
                                    subcategoryNameFallbackMap[sub.name] = subName
                                }
                            } else if (sub.createAsSubcategoryUnderParent && sub.mappedCategoryId != null) {
                                val existingSubs = database.subcategoryDao().getSubcategoriesByCategoryId(sub.mappedCategoryId).first()
                                if (existingSubs.none { it.name.equals(sub.name, ignoreCase = true) }) {
                                    database.subcategoryDao().insertSubcategory(
                                        SubcategoryEntity(
                                            categoryId = sub.mappedCategoryId,
                                            name = sub.name,
                                            color = sub.color,
                                            iconResId = sub.iconResId,
                                            iconName = sub.iconName
                                        )
                                    )
                                }
                                val parentName = sub.mappedCategoryName ?: resolvedParentName
                                subcategoryKeyToFinalPair[rawParentName to sub.name] = parentName to sub.name
                                subcategoryNameFallbackMap[sub.name] = sub.name
                            } else {
                                val parentName = sub.mappedCategoryName ?: resolvedParentName
                                val subName = sub.mappedSubcategoryName ?: sub.name
                                subcategoryKeyToFinalPair[rawParentName to sub.name] = parentName to subName
                                subcategoryNameFallbackMap[sub.name] = subName
                            }
                        }

                        // 4. Insert Subscriptions (preserving full metadata and tracking ID map)
                        _uiState.update { it.copy(importProgressFraction = 0.70f, importProgressMessage = "Adding subscriptions...") }
                        val activeSubscriptions = stateSnapshot.subscriptions.filter { it.isSelected }
                        val subscriptionIdMap = mutableMapOf<Long, Long>()
                        activeSubscriptions.forEach { sub ->
                            val finalCat = sub.categoryName?.let { categoryNameToFinalName[it] ?: it }
                            val subEntity = SubscriptionEntity(
                                merchantName = sub.merchantName,
                                amount = sub.amount,
                                billingCycle = sub.billingCycle,
                                nextPaymentDate = sub.nextPaymentDate,
                                category = finalCat,
                                subcategory = sub.subcategory,
                                bankName = sub.bankName,
                                umn = sub.umn,
                                smsBody = sub.smsBody,
                                lastPaidDate = sub.lastPaidDate,
                                currency = sub.currency,
                                ownerId = resolveRestoredOwnerId(sub.ownerId, currentDeviceId, partnerUserId, pairedDeviceIds),
                                state = sub.state,
                                isSample = sub.isSample,
                                createdAt = sub.createdAt ?: LocalDateTime.now(),
                                updatedAt = sub.updatedAt ?: LocalDateTime.now()
                            )
                            val insertedSubId = database.subscriptionDao().insertSubscription(subEntity)
                            if (sub.id != 0L && insertedSubId > 0L) {
                                subscriptionIdMap[sub.id] = insertedSubId
                            }
                        }

                        // 5. Insert Transactions (preserving last4s, metadata, and strict accountIdMap resolution)
                        _uiState.update { it.copy(importProgressFraction = 0.85f, importProgressMessage = "Writing transactions...") }
                        val txnIdMap = mutableMapOf<Long, Long>()
                        activeTransactions.forEach { txn ->
                            val isTransfer = txn.transactionType == TransactionType.TRANSFER
                            val finalAccountId = txn.mappedAccountId?.let { accountIdMap[it] }
                                ?: if (source != ImportSource.VITTIFY) primaryAccountId else null
                            val finalToAccountId = if (isTransfer) {
                                txn.mappedToAccountId?.let { accountIdMap[it] }
                            } else null

                            val finalFromLast4 = if (finalAccountId != null || source != ImportSource.VITTIFY) {
                                txn.originalAccountLast4?.takeIf { it.isNotBlank() }
                                    ?: if (source != ImportSource.VITTIFY) txn.originalBankName else null
                            } else null
                            val finalToLast4 = if (isTransfer && (finalToAccountId != null || source != ImportSource.VITTIFY)) {
                                txn.toAccountLast4?.takeIf { it.isNotBlank() }
                                    ?: if (source != ImportSource.VITTIFY) txn.toBankName else null
                            } else null

                            val subPair = txn.subcategoryName?.let { subcategoryKeyToFinalPair[txn.categoryName to it] }
                            val finalCat = subPair?.first ?: (categoryNameToFinalName[txn.categoryName] ?: txn.categoryName)
                            val finalSubcat = subPair?.second ?: txn.subcategoryName?.let { subcategoryNameFallbackMap[it] ?: it }

                            val entity = TransactionEntity(
                                amount = txn.amount,
                                targetAmount = if (isTransfer) txn.targetAmount else null,
                                merchantName = ImportParserUtils.resolveImportedMerchantName(
                                    rawMerchant = txn.merchantName,
                                    subcategory = finalSubcat,
                                    category = finalCat
                                ),
                                category = finalCat,
                                subcategory = finalSubcat,
                                transactionType = txn.transactionType,
                                dateTime = txn.dateTime,
                                description = txn.description,
                                smsBody = txn.smsBody,
                                smsSender = txn.smsSender,
                                balanceAfter = txn.balanceAfter,
                                reference = txn.reference,
                                billingCycle = txn.billingCycle,
                                attachments = txn.attachments,
                                isRecurring = txn.isRecurring,
                                subscriptionId = txn.subscriptionId?.let { subscriptionIdMap[it] },
                                isDeleted = txn.isDeleted,
                                isSample = txn.isSample,
                                isDuplicateDismissed = txn.isDuplicateDismissed,
                                createdAt = txn.createdAt ?: LocalDateTime.now(),
                                updatedAt = txn.updatedAt ?: LocalDateTime.now(),
                                currency = txn.currency,
                                accountId = finalAccountId,
                                fromAccountId = if (isTransfer) finalAccountId else finalAccountId,
                                toAccountId = finalToAccountId,
                                fromAccount = finalFromLast4,
                                toAccount = finalToLast4,
                                uuid = txn.uuid?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                                ownerId = resolveRestoredOwnerId(txn.ownerId, currentDeviceId, partnerUserId, pairedDeviceIds)
                            )
                            val insertedId = database.transactionDao().insertTransaction(entity)
                            if (txn.id != 0L && insertedId > 0L) {
                                txnIdMap[txn.id] = insertedId
                            }
                        }

                        // 6. For Vittify Backup restores, also restore all non-wizard tables & preferences
                        if (source == ImportSource.VITTIFY && vittifyBackup != null) {
                            val dbSnap = vittifyBackup.database
                            val validTxnIds = txnIdMap.values.toSet()

                            // Transaction split line items (track oldItemId -> newItemId)
                            val itemIdMap = mutableMapOf<Long, Long>()
                            dbSnap.transactionItems.forEach { rawItem ->
                                val item = rawItem.sanitize()
                                val mappedTxId = txnIdMap[item.transactionId] ?: return@forEach
                                if (mappedTxId in validTxnIds) {
                                    val newItemId = database.transactionItemDao().insertItem(
                                        item.copy(id = 0, transactionId = mappedTxId)
                                    )
                                    if (rawItem.id != 0L && newItemId > 0L) itemIdMap[rawItem.id] = newItemId
                                }
                            }

                            // Tags & people
                            val tagIdMap = mutableMapOf<Long, Long>()
                            dbSnap.tags.forEach { rawTag ->
                                val tag = rawTag.sanitize()
                                if (tag.name.isBlank()) return@forEach
                                val owner = resolveRestoredOwnerId(tag.ownerId, currentDeviceId, partnerUserId, pairedDeviceIds)
                                val existing = database.tagDao().findTagByNaturalKey(owner, tag.type, tag.normalizedName)
                                val newTagId = existing?.id ?: database.tagDao().insertTagReplace(tag.copy(id = 0, ownerId = owner))
                                if (rawTag.id != 0L && newTagId > 0L) tagIdMap[rawTag.id] = newTagId
                            }
                            val txTagRefs = dbSnap.transactionTags.mapNotNull { ref ->
                                val nt = txnIdMap[ref.transactionId] ?: return@mapNotNull null
                                val ng = tagIdMap[ref.tagId] ?: return@mapNotNull null
                                TransactionTagEntity(nt, ng)
                            }
                            if (txTagRefs.isNotEmpty()) database.tagDao().insertTransactionTags(txTagRefs)
                            val itemTagRefs = dbSnap.transactionItemTags.mapNotNull { ref ->
                                val ni = itemIdMap[ref.transactionItemId] ?: return@mapNotNull null
                                val ng = tagIdMap[ref.tagId] ?: return@mapNotNull null
                                TransactionItemTagEntity(ni, ng)
                            }
                            if (itemTagRefs.isNotEmpty()) database.tagDao().insertTransactionItemTags(itemTagRefs)

                            // Cards
                            dbSnap.cards.forEach { rawCard ->
                                val card = rawCard.sanitize()
                                database.cardDao().insertCard(
                                    card.copy(
                                        id = 0,
                                        ownerId = resolveRestoredOwnerId(card.ownerId, currentDeviceId, partnerUserId, pairedDeviceIds)
                                    )
                                )
                            }

                            // Merchant mappings
                            dbSnap.merchantMappings.forEach { mapping ->
                                database.merchantMappingDao().insertMapping(mapping.sanitize())
                            }

                            // Unrecognized SMS
                            dbSnap.unrecognizedSms.forEach { sms ->
                                database.unrecognizedSmsDao().insert(sms.sanitize().copy(id = 0))
                            }

                            // Exchange rates
                            dbSnap.exchangeRates.forEach { rate ->
                                database.exchangeRateDao().insertExchangeRate(rate.sanitize().copy(id = 0))
                            }

                            // Budgets + category limits (remap edited account keys/ids & preserve ownerId)
                            val originalById = stateSnapshot.parsedData?.accounts?.associateBy { it.id } ?: emptyMap()
                            val accountKeyRemap = mutableMapOf<String, String>()
                            activeAccounts.forEach { finalAcc ->
                                val origAcc = originalById[finalAcc.id] ?: finalAcc.originalId?.let { originalById[it] }
                                if (origAcc != null) {
                                    accountKeyRemap["${origAcc.bankName}:${origAcc.accountLast4}"] =
                                        "${finalAcc.bankName}:${finalAcc.accountLast4}"
                                }
                            }
                            val budgetIdMap = mutableMapOf<Long, Long>()
                            dbSnap.budgets.forEach { rawBudget ->
                                val budget = rawBudget.sanitize()
                                val remappedAccountIds = budget.accountIds.map { ref ->
                                    accountKeyRemap[ref] ?: accountIdMap[ref] ?: ref
                                }
                                val newId = database.budgetDao().insertBudget(
                                    budget.copy(
                                        id = 0,
                                        accountIds = remappedAccountIds,
                                        ownerId = resolveRestoredOwnerId(budget.ownerId, currentDeviceId, partnerUserId, pairedDeviceIds)
                                    )
                                )
                                if (budget.id != 0L) budgetIdMap[budget.id] = newId
                            }
                            dbSnap.budgetCategoryLimits.forEach { limit ->
                                val newBudgetId = budgetIdMap[limit.budgetId] ?: return@forEach
                                database.budgetDao().insertCategoryLimit(limit.copy(id = 0, budgetId = newBudgetId))
                            }
                            val restoredBudgetTags = dbSnap.budgetTags.mapNotNull { ref ->
                                val nb = budgetIdMap[ref.budgetId] ?: return@mapNotNull null
                                val nt = tagIdMap[ref.tagId] ?: return@mapNotNull null
                                BudgetTagEntity(nb, nt)
                            }
                            if (restoredBudgetTags.isNotEmpty()) database.budgetDao().insertBudgetTags(restoredBudgetTags)
                            val restoredScopeCats = dbSnap.budgetScopeCategories.mapNotNull { sc ->
                                val nb = budgetIdMap[sc.budgetId] ?: return@mapNotNull null
                                sc.sanitize().copy(id = 0, budgetId = nb)
                            }
                            if (restoredScopeCats.isNotEmpty()) database.budgetDao().insertScopeCategories(restoredScopeCats)

                            // Person ledger entries (two-pass settledEntryId remap)
                            val ledgerIdMap = mutableMapOf<Long, Long>()
                            val pendingLinks = mutableListOf<Pair<Long, Long>>()
                            dbSnap.personLedgerEntries.forEach { rawEntry ->
                                val entry = rawEntry.sanitize()
                                val newPersonId = tagIdMap[entry.personTagId] ?: return@forEach
                                val newEntryId = database.personLedgerDao().insertEntry(
                                    entry.copy(
                                        id = 0,
                                        personTagId = newPersonId,
                                        transactionId = entry.transactionId?.let { txnIdMap[it] },
                                        transactionItemId = entry.transactionItemId?.let { itemIdMap[it] },
                                        settledEntryId = null,
                                        ownerId = resolveRestoredOwnerId(entry.ownerId, currentDeviceId, partnerUserId, pairedDeviceIds)
                                    )
                                )
                                if (rawEntry.id != 0L && newEntryId > 0L) ledgerIdMap[rawEntry.id] = newEntryId
                                if (rawEntry.settledEntryId != null && newEntryId > 0L) pendingLinks.add(newEntryId to rawEntry.settledEntryId)
                            }
                            pendingLinks.forEach { (newId, oldTarget) ->
                                val resolved = ledgerIdMap[oldTarget] ?: return@forEach
                                val cur = database.personLedgerDao().getEntryById(newId) ?: return@forEach
                                database.personLedgerDao().updateEntry(cur.copy(settledEntryId = resolved))
                            }

                            // Custom rules + rule applications
                            val validRuleIds = mutableSetOf<String>()
                            dbSnap.rules.forEach { rawRule ->
                                val rule = rawRule.sanitize()
                                database.ruleDao().insertRule(rule)
                                validRuleIds.add(rule.id)
                            }
                            dbSnap.ruleApplications.forEach { rawApp ->
                                val app = rawApp.sanitize()
                                if (app.ruleId !in validRuleIds) return@forEach
                                val oldTxId = app.transactionId.toLongOrNull() ?: return@forEach
                                val newTxId = txnIdMap[oldTxId] ?: return@forEach
                                database.ruleApplicationDao().insertApplication(
                                    app.copy(transactionId = newTxId.toString())
                                )
                            }

                            // Webhook profiles
                            if (dbSnap.webhookProfiles.isNotEmpty()) {
                                backupImporter.restoreWebhookProfiles(dbSnap.webhookProfiles)
                            }

                            // User preferences
                            backupImporter.restorePreferences(vittifyBackup.preferences)
                        }

                        p2pPreferences.setInitialDataSeeded(false)

                        _uiState.update {
                            it.copy(
                                importProgressFraction = 1f,
                                importProgressMessage = "Import completed successfully!",
                                importedAccountsCount = activeAccounts.size,
                                importedCategoriesCount = activeCategories.size,
                                importedSubscriptionsCount = activeSubscriptions.size,
                                importedTransactionsCount = activeTransactions.size,
                                currentStep = ImportWizardStep.SUCCESS
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Import execution failed", e)
                _uiState.update {
                    it.copy(
                        errorMessage = "Import failed: ${e.message}",
                        currentStep = ImportWizardStep.PREVIEW_SUMMARY
                    )
                }
            }
        }
    }

    // --- TEMPLATE EXPORTS ---
    fun downloadExcelTemplate(uri: Uri) {
        viewModelScope.launch {
            try {
                val ok = withContext(Dispatchers.IO) { excelTemplateGenerator.saveTemplateToUri(uri) }
                if (ok) {
                    _uiState.update { it.copy(infoMessage = "Excel template saved successfully!") }
                } else {
                    _uiState.update { it.copy(errorMessage = "Could not save Excel template") }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Error generating template: ${e.message}") }
            }
        }
    }

    fun downloadCsvTemplate(uri: Uri) {
        viewModelScope.launch {
            try {
                val ok = withContext(Dispatchers.IO) { csvTemplateGenerator.saveTemplateToUri(uri) }
                if (ok) {
                    _uiState.update { it.copy(infoMessage = "CSV template saved successfully!") }
                } else {
                    _uiState.update { it.copy(errorMessage = "Could not save CSV template") }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Error generating template: ${e.message}") }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }
}
