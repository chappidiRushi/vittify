package com.reddy.vittify.presentation.ui.features.add

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.R
import com.reddy.vittify.data.ai.AiPreferencesRepository
import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.data.database.dao.RecentSubcategoryInfo
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.CategoryType
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.database.entity.TransactionItemEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.nlp.ParsedTransactionDraft
import com.reddy.vittify.data.nlp.ReceiptTransactionParser
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.PersonLedgerRepository
import com.reddy.vittify.data.repository.SubcategoryRepository
import com.reddy.vittify.data.repository.SubscriptionRepository
import com.reddy.vittify.data.repository.TagRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.database.entity.LedgerDirection
import com.reddy.vittify.data.database.entity.TagEntity
import com.reddy.vittify.data.database.entity.TagType
import com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode
import com.reddy.vittify.data.service.AttachmentService
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.model.coupleViewState
import com.reddy.vittify.domain.usecase.AddSubscriptionUseCase
import com.reddy.vittify.domain.usecase.AddTransactionUseCase
import com.reddy.vittify.domain.usecase.GetCategoriesUseCase
import com.reddy.vittify.domain.usecase.UpdateSubscriptionUseCase
import com.reddy.vittify.utils.SubscriptionUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AddViewModel
@Inject
constructor(
    private val addTransactionUseCase: AddTransactionUseCase,
    private val transactionRepository: TransactionRepository,
    private val addSubscriptionUseCase: AddSubscriptionUseCase,
    private val getCategoriesUseCase: GetCategoriesUseCase,
    private val subcategoryRepository: SubcategoryRepository,
    private val accountBalanceRepository: AccountBalanceRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val updateSubscriptionUseCase: UpdateSubscriptionUseCase,
    private val currencyConversionService: CurrencyConversionService,
    private val p2pPreferences: P2pSyncPreferencesRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val receiptTransactionParser: ReceiptTransactionParser,
    private val aiPreferencesRepository: AiPreferencesRepository,
    private val tagRepository: TagRepository,
    private val personLedgerRepository: PersonLedgerRepository,
    val attachmentService: AttachmentService,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val sharedPrefs by lazy {
        context.getSharedPreferences("account_prefs", Context.MODE_PRIVATE)
    }

    private var initDataJob: Job? = null
    private var transferRateJob: Job? = null

    val allTags: StateFlow<List<TagEntity>> = combine(
        tagRepository.getAllTags(),
        p2pPreferences.coupleViewState
    ) { tags, coupleState ->
        val myDeviceId = p2pPreferences.getDeviceId()
        tags.filter { tag ->
            com.reddy.vittify.data.sync.model.isLocalOwnerRecord(
                ownerId = tag.ownerId,
                myDeviceId = myDeviceId,
                partnerDeviceId = coupleState.partnerDeviceId
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Receipt scanning states
    val isAiEnabled: StateFlow<Boolean> = aiPreferencesRepository.isAiEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private val _isScanningReceipt = MutableStateFlow(false)
    val isScanningReceipt: StateFlow<Boolean> = _isScanningReceipt.asStateFlow()

    private val _receiptScanError = MutableStateFlow<String?>(null)
    val receiptScanError: StateFlow<String?> = _receiptScanError.asStateFlow()

    private val _showAiNotConfiguredDialog = MutableStateFlow(false)
    val showAiNotConfiguredDialog: StateFlow<Boolean> = _showAiNotConfiguredDialog.asStateFlow()


    // General UI State
    private val _uiState = MutableStateFlow(AddUiState())
    val uiState: StateFlow<AddUiState> = _uiState.asStateFlow()

    // Transaction Tab State
    private val _transactionUiState = MutableStateFlow(TransactionUiState())
    val transactionUiState: StateFlow<TransactionUiState> = _transactionUiState.asStateFlow()

    // Subscription Tab State
    private val _subscriptionUiState = MutableStateFlow(SubscriptionUiState())
    val subscriptionUiState: StateFlow<SubscriptionUiState> = _subscriptionUiState.asStateFlow()

    // Categories for dropdowns
    val categories =
        getCategoriesUseCase
            .execute()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    // Filtered categories for current transaction type
    val transactionCategories: StateFlow<List<CategoryEntity>> =
        combine(
            categories,
            _transactionUiState.map { it.transactionType }.distinctUntilChanged()
        ) { allCats, txType ->
            val expectedCategoryType = CategoryType.fromTransactionType(txType)
            if (expectedCategoryType == null) {
                emptyList()
            } else {
                allCats.filter { it.categoryType == expectedCategoryType }
            }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    val useCategoryAsMerchant: StateFlow<Boolean> = userPreferencesRepository.useCategoryAsMerchant
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    // Accounts for dropdown (filtered to current user only, respecting preserveAccountOrder)
    val accounts: StateFlow<List<AccountBalanceEntity>> = combine(
        accountBalanceRepository.getAllLatestBalances().distinctUntilChanged(),
        userPreferencesRepository.preserveAccountOrder.distinctUntilChanged(),
        p2pPreferences.coupleViewState
    ) { list, preserveOrder, coupleState ->
        val myDeviceId = p2pPreferences.getDeviceId()
        val filtered = list.filter {
            com.reddy.vittify.data.sync.model.isLocalOwnerRecord(
                ownerId = it.ownerId,
                myDeviceId = myDeviceId,
                partnerDeviceId = coupleState.partnerDeviceId
            )
        }
        if (preserveOrder) {
            filtered.sortedWith(compareBy({ it.bankName.lowercase() }, { it.accountLast4 }))
        } else {
            filtered
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // All Subcategories for sheet
    val allSubcategories = subcategoryRepository.subcategoriesMap

    // Recently used last 10 subcategories with their parent category
    private val recentlyUsedSubcategoriesFlow: Flow<List<RecentSubcategoryInfo>> =
        transactionRepository.getRecentlyUsedSubcategories(10)

    val recentSubcategories: StateFlow<List<Pair<CategoryEntity, SubcategoryEntity>>> =
        combine(
            transactionCategories,
            allSubcategories,
            recentlyUsedSubcategoriesFlow
        ) { catList: List<CategoryEntity>, subMap: Map<Long, List<SubcategoryEntity>>, recentInfos: List<RecentSubcategoryInfo> ->
            val result = mutableListOf<Pair<CategoryEntity, SubcategoryEntity>>()
            for (info in recentInfos) {
                val cat = catList.find { it.name.equals(info.category, ignoreCase = true) }
                val sub = cat?.let { category ->
                    subMap[category.id]?.find { it.name.equals(info.subcategory, ignoreCase = true) }
                }
                if (cat != null && sub != null) {
                    result.add(Pair(cat, sub))
                }
            }
            result
        }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    // Reactively derived subcategories (prevents leaked collectors on repeated category switches)
    val transactionSubcategories: StateFlow<List<SubcategoryEntity>> =
        combine(
            categories,
            _transactionUiState.map { it.category }.distinctUntilChanged()
        ) { cats, categoryName ->
            cats.find { it.name == categoryName }?.id
        }
            .distinctUntilChanged()
            .flatMapLatest { categoryId ->
                if (categoryId == null) flowOf(emptyList())
                else subcategoryRepository.getSubcategoriesByCategoryId(categoryId)
            }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    val subscriptionSubcategories: StateFlow<List<SubcategoryEntity>> =
        combine(
            categories,
            _subscriptionUiState.map { it.category }.distinctUntilChanged()
        ) { cats, categoryName ->
            cats.find { it.name == categoryName }?.id
        }
            .distinctUntilChanged()
            .flatMapLatest { categoryId ->
                if (categoryId == null) flowOf(emptyList())
                else subcategoryRepository.getSubcategoriesByCategoryId(categoryId)
            }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    // Transaction attachments
    private val _transactionAttachments = MutableStateFlow<List<String>>(emptyList())
    val transactionAttachments: StateFlow<List<String>> = _transactionAttachments.asStateFlow()

    // Subscription attachments
    private val _subscriptionAttachments = MutableStateFlow<List<String>>(emptyList())
    val subscriptionAttachments: StateFlow<List<String>> = _subscriptionAttachments.asStateFlow()

    init {
        initializeData()
    }

    private fun initializeData() {
        initDataJob?.cancel()
        initDataJob = viewModelScope.launch {
            try {
                val (availableAccounts, mainAccountKey) = withContext(Dispatchers.IO) {
                    val myDeviceId = p2pPreferences.getDeviceId()
                    val partnerId = p2pPreferences.getPartnerUserId()
                    val list = accountBalanceRepository.getAllLatestBalances().first()
                        .filter {
                            com.reddy.vittify.data.sync.model.isLocalOwnerRecord(
                                ownerId = it.ownerId,
                                myDeviceId = myDeviceId,
                                partnerDeviceId = partnerId
                            )
                        }
                    val key = sharedPrefs.getString("main_account", null)
                    list to key
                }
                val mainAccount = if (mainAccountKey != null) {
                    availableAccounts.find {
                        it.id == mainAccountKey || "${it.bankName}_${it.accountLast4}" == mainAccountKey
                    }
                } else {
                    availableAccounts.firstOrNull()
                }
                _transactionUiState.update { state ->
                    val resolvedAccount = state.selectedAccount ?: mainAccount
                    state.copy(
                        selectedAccount = resolvedAccount,
                        currency = resolvedAccount?.currency ?: state.currency,
                        hasAvailableAccounts = availableAccounts.isNotEmpty(),
                        accountError = null,
                        isInitializing = false
                    )
                }
                _subscriptionUiState.update { state ->
                    state.copy(
                        selectedAccount = state.selectedAccount ?: mainAccount,
                        currency = state.selectedAccount?.currency ?: mainAccount?.currency ?: state.currency,
                        isInitializing = false
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AddViewModel", "Error initializing Add form data", e)
                _transactionUiState.update { it.copy(isInitializing = false) }
                _subscriptionUiState.update { it.copy(isInitializing = false) }
            }
        }
    }

    private var lastInitializedEntryId: String? = null

    fun resetAllStates() {
        transferRateJob?.cancel()
        _transactionUiState.value = TransactionUiState(isInitializing = true)
        _subscriptionUiState.value = SubscriptionUiState(isInitializing = true)
        _transactionAttachments.value = emptyList()
        _subscriptionAttachments.value = emptyList()
        initializeData()
    }

    /**
     * Marks [entryId] as initialized and resets prior form state once per navigation entry.
     * Returns `true` only on first presentation of that entry, preserving edits across rotation
     * and child-destination round trips (e.g., Transaction Settings).
     */
    fun consumeEntryInitialization(entryId: String): Boolean {
        if (lastInitializedEntryId == entryId) return false
        lastInitializedEntryId = entryId
        resetAllStates()
        return true
    }

    fun prepareForEntry() {
        _transactionUiState.update { it.copy(isInitializing = true) }
        _subscriptionUiState.update { it.copy(isInitializing = true) }
    }

    fun ensureInitialized() {
        if (_transactionUiState.value.isInitializing || _subscriptionUiState.value.isInitializing) {
            initializeData()
        }
    }

    // Transaction Tab Functions
    fun updateTransactionAmount(amount: String) {
        if (_transactionUiState.value.items.isNotEmpty()) return

        val filtered = amount.filter { it.isDigit() || it == '.' }
        val decimalCount = filtered.count { it == '.' }
        val validAmount = if (decimalCount <= 1) filtered else _transactionUiState.value.amount

        _transactionUiState.update { currentState ->
            currentState.copy(amount = validAmount, amountError = validateAmount(validAmount))
        }
        updateTransferRateCalculation()
    }

    fun updateTransactionType(type: TransactionType) {
        val currentState = _transactionUiState.value
        val newCategory = when (type) {
            TransactionType.INCOME -> "Income"
            TransactionType.EXPENSE -> "Miscellaneous"
            TransactionType.INVESTMENT -> "Investment"
            TransactionType.CREDIT -> "Credit Bill"
            TransactionType.TRANSFER -> if (currentState.targetAccount?.accountLast4 == "wallet") {
                "Cash Withdrawal"
            } else {
                "Self Transfer"
            }
            else -> currentState.category
        }

        _transactionUiState.update { state ->
            val switchingToTransfer = type == TransactionType.TRANSFER
            val switchingFromTransfer = state.transactionType == TransactionType.TRANSFER && !switchingToTransfer
            val autoTransferLabel = if (switchingToTransfer) {
                buildTransferLabel(state.selectedAccount, state.targetAccount)
            } else {
                null
            }
            val nextMerchant = when {
                switchingToTransfer && (state.merchant.isBlank() || state.isTransferLabelAuto) ->
                    autoTransferLabel.orEmpty()
                switchingFromTransfer && state.isTransferLabelAuto -> ""
                else -> state.merchant
            }
            val nextIsAuto = when {
                switchingToTransfer && (state.merchant.isBlank() || state.isTransferLabelAuto) ->
                    !autoTransferLabel.isNullOrBlank()
                switchingFromTransfer && state.isTransferLabelAuto -> false
                else -> state.isTransferLabelAuto
            }
            state.copy(
                transactionType = type,
                category = newCategory,
                subcategory = null,
                categoryError = if (switchingToTransfer) null else validateCategory(newCategory),
                merchant = nextMerchant,
                merchantError = null,
                isTransferLabelAuto = nextIsAuto,
                targetAccountError = null,
                error = null
            )
        }

        // Subcategories update reactively from _transactionUiState.category
        updateTransferRateCalculation()
    }

    fun updateTransactionMerchant(merchant: String) {
        _transactionUiState.update { currentState ->
            currentState.copy(
                merchant = merchant,
                merchantError = validateMerchant(merchant),
                isTransferLabelAuto = false
            )
        }
    }

    fun updateTransactionCategory(category: String, subcategory: String? = null) {
        _transactionUiState.update { currentState ->
            val updatedMerchant = if (useCategoryAsMerchant.value) {
                if (!subcategory.isNullOrBlank()) subcategory else category
            } else {
                currentState.merchant
            }
            currentState.copy(
                category = category,
                subcategory = subcategory,
                categoryError = validateCategory(category),
                merchant = updatedMerchant,
                merchantError = validateMerchant(updatedMerchant)
            )
        }
    }

    fun updateTransactionSubcategory(subcategory: String?) {
        _transactionUiState.update { currentState ->
            val updatedMerchant = if (useCategoryAsMerchant.value) {
                if (!subcategory.isNullOrBlank()) {
                    subcategory
                } else if (currentState.category.isNotBlank()) {
                    currentState.category
                } else {
                    currentState.merchant
                }
            } else {
                currentState.merchant
            }
            currentState.copy(
                subcategory = subcategory,
                merchant = updatedMerchant,
                merchantError = validateMerchant(updatedMerchant)
            )
        }
    }

    fun updateTransactionDate(dateMillis: Long) {
        val instant = Instant.ofEpochMilli(dateMillis)
        val localDate = instant.atZone(ZoneId.systemDefault()).toLocalDate()
        val currentTime = _transactionUiState.value.date.toLocalTime()
        val newDateTime = LocalDateTime.of(localDate, currentTime)

        _transactionUiState.update { currentState -> currentState.copy(date = newDateTime) }
        updateTransferRateCalculation()
    }

    fun updateTransactionTime(hour: Int, minute: Int) {
        val currentDate = _transactionUiState.value.date.toLocalDate()
        val newDateTime = currentDate.atTime(hour, minute)

        _transactionUiState.update { currentState -> currentState.copy(date = newDateTime) }
        updateTransferRateCalculation()
    }

    fun updateTransactionNotes(notes: String) {
        _transactionUiState.update { currentState -> currentState.copy(notes = notes) }
    }

    fun saveTransaction(onSuccess: () -> Unit) {
        val state = _transactionUiState.value
        if (state.isLoading) return
        val isTransfer = state.transactionType == TransactionType.TRANSFER

        val effectiveMerchant = if (isTransfer && state.merchant.isBlank()) {
            buildTransferLabel(state.selectedAccount, state.targetAccount).orEmpty()
        } else {
            state.merchant
        }

        val amountError = validateAmount(state.amount)
        val merchantError = validateMerchant(effectiveMerchant)
        val categoryError = if (isTransfer) null else validateCategory(state.category)
        val accountError = when {
            isTransfer && state.selectedAccount == null -> context.getString(R.string.err_source_account_required)
            !isTransfer && state.hasAvailableAccounts && state.selectedAccount == null ->
                context.getString(R.string.err_account_required)
            else -> null
        }
        val targetAccountError = when {
            isTransfer && state.targetAccount == null -> context.getString(R.string.err_target_account_required)
            isTransfer && state.selectedAccount != null && state.selectedAccount.id == state.targetAccount?.id ->
                context.getString(R.string.err_accounts_different)
            else -> null
        }

        if (state.items.isNotEmpty() && state.items.any { it.amount <= BigDecimal.ZERO }) {
            _transactionUiState.update { currentState ->
                currentState.copy(error = "Each split item must have a positive amount")
            }
            return
        }

        if (amountError != null || merchantError != null || categoryError != null ||
            accountError != null || targetAccountError != null
        ) {
            _transactionUiState.update { currentState ->
                currentState.copy(
                    merchant = effectiveMerchant,
                    amountError = amountError,
                    merchantError = merchantError,
                    categoryError = categoryError,
                    accountError = accountError,
                    targetAccountError = targetAccountError,
                    error = targetAccountError ?: accountError
                )
            }
            return
        }

        _transactionUiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            try {

                val amount = if (state.items.isNotEmpty()) {
                    state.items.fold(BigDecimal.ZERO) { acc, item -> acc + item.amount }
                } else {
                    BigDecimal(state.amount)
                }

                val resolvedTargetAmount = if (isTransfer) {
                    val sourceAcc = state.selectedAccount
                    val targetAcc = state.targetAccount
                    when {
                        sourceAcc != null && targetAcc != null &&
                            sourceAcc.currency.equals(targetAcc.currency, ignoreCase = true) -> amount
                        state.transferExchangeRate != null ->
                            amount.multiply(state.transferExchangeRate).setScale(2, RoundingMode.HALF_UP)
                        else -> state.targetAmount ?: amount
                    }
                } else {
                    null
                }

                val finalCategory = when {
                    isTransfer && state.targetAccount?.accountLast4 == "wallet" -> "Cash Withdrawal"
                    isTransfer -> "Self Transfer"
                    state.items.size > 1 -> "Split"
                    else -> state.category
                }
                val finalSubcategory = if (isTransfer || state.items.size > 1) null else state.subcategory

                val transactionId = addTransactionUseCase.execute(
                    amount = amount,
                    merchant = effectiveMerchant.trim(),
                    category = finalCategory,
                    subcategory = finalSubcategory,
                    type = state.transactionType,
                    date = state.date,
                    notes = state.notes.takeIf { it.isNotBlank() },
                    isRecurring = false,
                    billingCycle = null,
                    createSubscription = false,
                    bankName = state.selectedAccount?.bankName,
                    accountLast4 = state.selectedAccount?.accountLast4,
                    currency = state.currency,
                    sourceAccountId = state.selectedAccount?.id,
                    targetAccountBankName = state.targetAccount?.bankName,
                    targetAccountLast4 = state.targetAccount?.accountLast4,
                    targetAccountId = state.targetAccount?.id,
                    attachments = attachmentService.joinAttachments(_transactionAttachments.value),
                    targetAmount = resolvedTargetAmount
                )

                // Insert items & tags/people/ledger entries
                if (transactionId != -1L) {
                    if (state.items.isNotEmpty()) {
                        val itemTagIdsByItemId = mutableMapOf<Long, Set<Long>>()
                        state.items.forEachIndexed { idx, item ->
                            val newItemId = transactionRepository.insertTransactionItem(
                                item.copy(id = 0, transactionId = transactionId)
                            )
                            val pIds = state.itemPeopleIds[idx].orEmpty()
                            val tIds = state.itemEventTagIds[idx].orEmpty()
                            itemTagIdsByItemId[newItemId] = pIds + tIds

                            val itemDebtMode = state.itemDebtModes[idx] ?: DebtTrackingMode.NONE
                            val ledgerDir = itemDebtMode.toLedgerDirection()
                            if (ledgerDir != null && pIds.isNotEmpty() && item.amount > BigDecimal.ZERO) {
                                val shares = splitEqually(item.amount, pIds.toList())
                                shares.forEach { (personId, shareAmt) ->
                                    personLedgerRepository.addEntry(
                                        personTagId = personId,
                                        direction = ledgerDir,
                                        amount = shareAmt,
                                        currency = state.currency,
                                        transactionId = transactionId,
                                        transactionItemId = newItemId,
                                        note = item.name.ifBlank { state.merchant.trim() },
                                        dateTime = state.date
                                    )
                                }
                            }
                        }
                        transactionRepository.trackTransactionItemsSnapshot(transactionId)
                        tagRepository.replaceSplitTransactionTags(transactionId, itemTagIdsByItemId)
                    } else {
                        val allSelectedTagIds = state.selectedPeopleIds + state.selectedEventTagIds
                        if (allSelectedTagIds.isNotEmpty()) {
                            tagRepository.replaceTransactionTags(transactionId, allSelectedTagIds)
                        }
                        val ledgerDir = state.debtTrackingMode.toLedgerDirection()
                        if (ledgerDir != null && state.selectedPeopleIds.isNotEmpty() && amount > BigDecimal.ZERO) {
                            val shares = splitEqually(amount, state.selectedPeopleIds.toList())
                            shares.forEach { (personId, shareAmt) ->
                                personLedgerRepository.addEntry(
                                    personTagId = personId,
                                    direction = ledgerDir,
                                    amount = shareAmt,
                                    currency = state.currency,
                                    transactionId = transactionId,
                                    note = state.notes.trim().ifBlank { state.merchant.trim() },
                                    dateTime = state.date
                                )
                            }
                        } else if (state.settleWithPersonId != null && amount > BigDecimal.ZERO) {
                            val settleDir = if (state.transactionType == TransactionType.INCOME) {
                                LedgerDirection.SETTLEMENT_RECEIVED
                            } else {
                                LedgerDirection.SETTLEMENT_PAID
                            }
                            personLedgerRepository.addEntry(
                                personTagId = state.settleWithPersonId,
                                direction = settleDir,
                                amount = amount,
                                currency = state.currency,
                                transactionId = transactionId,
                                note = state.notes.trim().ifBlank { "Settlement" },
                                dateTime = state.date
                            )
                        }
                    }
                }

                _transactionUiState.update { it.copy(isLoading = false) }
                onSuccess()
            } catch (e: Exception) {
                _transactionUiState.update { currentState ->
                    currentState.copy(
                        isLoading = false,
                        error = e.message ?: context.getString(R.string.err_save_transaction)
                    )
                }
            } finally {
                _transactionUiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun updateTransactionAccount(
        account: AccountBalanceEntity?
    ) {
        _transactionUiState.update { currentState ->
            val isTransfer = currentState.transactionType == TransactionType.TRANSFER
            val autoLabel = if (isTransfer && (currentState.merchant.isBlank() || currentState.isTransferLabelAuto)) {
                buildTransferLabel(account, currentState.targetAccount)
            } else {
                null
            }
            val sameAcc = isTransfer && account != null && account.id == currentState.targetAccount?.id
            currentState.copy(
                selectedAccount = account,
                currency = account?.currency ?: currentState.currency,
                accountError = null,
                targetAccountError = if (sameAcc) context.getString(R.string.err_accounts_different) else null,
                merchant = autoLabel ?: currentState.merchant,
                isTransferLabelAuto = if (autoLabel != null) true else currentState.isTransferLabelAuto,
                merchantError = if (autoLabel != null) null else currentState.merchantError
            )
        }
        updateTransferRateCalculation()
    }

    fun updateTransactionTargetAccount(
        account: AccountBalanceEntity?
    ) {
        _transactionUiState.update { currentState ->
            val isTransfer = currentState.transactionType == TransactionType.TRANSFER
            val autoLabel = if (isTransfer && (currentState.merchant.isBlank() || currentState.isTransferLabelAuto)) {
                buildTransferLabel(currentState.selectedAccount, account)
            } else {
                null
            }
            val sameAcc = isTransfer && account != null && account.id == currentState.selectedAccount?.id
            val nextCategory = if (isTransfer) {
                if (account?.accountLast4 == "wallet") "Cash Withdrawal" else "Self Transfer"
            } else {
                currentState.category
            }
            currentState.copy(
                targetAccount = account,
                category = nextCategory,
                targetAccountError = if (sameAcc) context.getString(R.string.err_accounts_different) else null,
                merchant = autoLabel ?: currentState.merchant,
                isTransferLabelAuto = if (autoLabel != null) true else currentState.isTransferLabelAuto,
                merchantError = if (autoLabel != null) null else currentState.merchantError
            )
        }
        updateTransferRateCalculation()
    }

    fun swapTransferAccounts() {
        _transactionUiState.update { currentState ->
            val oldSource = currentState.selectedAccount
            val oldTarget = currentState.targetAccount
            val isTransfer = currentState.transactionType == TransactionType.TRANSFER
            val autoLabel = if (isTransfer && (currentState.merchant.isBlank() || currentState.isTransferLabelAuto)) {
                buildTransferLabel(oldTarget, oldSource)
            } else {
                null
            }
            currentState.copy(
                selectedAccount = oldTarget,
                targetAccount = oldSource,
                currency = oldTarget?.currency ?: currentState.currency,
                accountError = null,
                targetAccountError = null,
                merchant = autoLabel ?: currentState.merchant,
                isTransferLabelAuto = if (autoLabel != null) true else currentState.isTransferLabelAuto
            )
        }
        updateTransferRateCalculation()
    }

    private fun buildTransferLabel(
        source: AccountBalanceEntity?,
        target: AccountBalanceEntity?
    ): String? {
        if (source == null || target == null) return null
        val isCashWithdrawal = target.isWallet || target.accountLast4.equals("wallet", ignoreCase = true)
        return if (isCashWithdrawal) {
            "Cash Withdrawal"
        } else {
            "${source.bankName} → ${target.bankName}"
        }
    }

    private fun updateTransferRateCalculation() {
        transferRateJob?.cancel()
        val state = _transactionUiState.value
        if (state.transactionType != TransactionType.TRANSFER || state.selectedAccount == null || state.targetAccount == null) {
            _transactionUiState.update { it.copy(transferExchangeRate = null, targetAmount = null, isLoadingTransferRate = false) }
            return
        }

        val fromCurrency = state.selectedAccount.currency
        val toCurrency = state.targetAccount.currency
        val amount = state.amount.toBigDecimalOrNull() ?: BigDecimal.ZERO

        if (fromCurrency.equals(toCurrency, ignoreCase = true)) {
            _transactionUiState.update {
                it.copy(
                    transferExchangeRate = BigDecimal.ONE,
                    targetAmount = amount,
                    isLoadingTransferRate = false
                )
            }
            return
        }

        _transactionUiState.update { it.copy(isLoadingTransferRate = true) }

        val targetDate = state.date.toLocalDate()
        transferRateJob = viewModelScope.launch {
            try {
                val rate = withContext(Dispatchers.IO) {
                    currencyConversionService.getExchangeRate(
                        fromCurrency = fromCurrency,
                        toCurrency = toCurrency,
                        date = targetDate
                    )
                }
                val calculatedTargetAmount = if (rate != null) {
                    amount.multiply(rate).setScale(2, RoundingMode.HALF_UP)
                } else amount

                _transactionUiState.update {
                    it.copy(
                        transferExchangeRate = rate,
                        targetAmount = calculatedTargetAmount,
                        isLoadingTransferRate = false
                    )
                }
            } catch (e: Exception) {
                _transactionUiState.update { it.copy(isLoadingTransferRate = false) }
            }
        }
    }

    fun updateTransactionPeople(personIds: Set<Long>) {
        _transactionUiState.update { state ->
            state.copy(
                selectedPeopleIds = personIds,
                debtTrackingMode = if (personIds.isEmpty()) DebtTrackingMode.NONE else state.debtTrackingMode,
                settleWithPersonId = state.settleWithPersonId?.takeIf { it in personIds }
            )
        }
    }

    fun updateTransactionEventTags(tagIds: Set<Long>) {
        _transactionUiState.update { it.copy(selectedEventTagIds = tagIds) }
    }

    fun updateDebtTrackingMode(mode: DebtTrackingMode) {
        _transactionUiState.update { it.copy(debtTrackingMode = mode, settleWithPersonId = null) }
    }

    fun updateSettleWithPerson(personId: Long?) {
        _transactionUiState.update {
            it.copy(
                settleWithPersonId = personId,
                debtTrackingMode = if (personId != null) DebtTrackingMode.NONE else it.debtTrackingMode
            )
        }
    }

    fun quickCreateTag(name: String, type: TagType, onCreated: (TagEntity) -> Unit) {
        viewModelScope.launch {
            val tag = tagRepository.getOrCreateTag(name, type)
            if (tag != null) onCreated(tag)
        }
    }

    fun updateItemPeople(index: Int, personIds: Set<Long>) {
        _transactionUiState.update { state ->
            val updatedPeople = state.itemPeopleIds.toMutableMap()
            updatedPeople[index] = personIds
            val updatedDebt = state.itemDebtModes.toMutableMap()
            if (personIds.isEmpty()) updatedDebt[index] = DebtTrackingMode.NONE
            state.copy(itemPeopleIds = updatedPeople, itemDebtModes = updatedDebt)
        }
    }

    fun updateItemEventTags(index: Int, tagIds: Set<Long>) {
        _transactionUiState.update { state ->
            val updated = state.itemEventTagIds.toMutableMap()
            updated[index] = tagIds
            state.copy(itemEventTagIds = updated)
        }
    }

    fun updateItemDebtMode(index: Int, mode: DebtTrackingMode) {
        _transactionUiState.update { state ->
            val updated = state.itemDebtModes.toMutableMap()
            updated[index] = mode
            state.copy(itemDebtModes = updated)
        }
    }

    private fun splitEqually(total: BigDecimal, ids: List<Long>): List<Pair<Long, BigDecimal>> {
        if (ids.isEmpty()) return emptyList()
        if (ids.size == 1) return listOf(ids.first() to total)
        val count = BigDecimal(ids.size)
        val baseShare = total.divide(count, 2, RoundingMode.DOWN)
        val remainder = total - baseShare.multiply(count)
        return ids.mapIndexed { idx, id ->
            val amt = if (idx == 0) baseShare + remainder else baseShare
            id to amt
        }
    }

    fun addTransactionItem() {
        val state = _transactionUiState.value
        val currentItems = state.items
        val newIndex = currentItems.size
        val newItem = TransactionItemEntity(
            transactionId = 0,
            name = "",
            amount = BigDecimal.ZERO,
            category = state.category
        )
        // Copy parent tags/people down when splitting an already-tagged transaction
        val newItemPeople = state.itemPeopleIds.toMutableMap()
        val newItemTags = state.itemEventTagIds.toMutableMap()
        val newItemDebt = state.itemDebtModes.toMutableMap()
        if (state.selectedPeopleIds.isNotEmpty() && !newItemPeople.containsKey(newIndex)) {
            newItemPeople[newIndex] = state.selectedPeopleIds
        }
        if (state.selectedEventTagIds.isNotEmpty() && !newItemTags.containsKey(newIndex)) {
            newItemTags[newIndex] = state.selectedEventTagIds
        }
        if (state.debtTrackingMode != DebtTrackingMode.NONE && !newItemDebt.containsKey(newIndex)) {
            newItemDebt[newIndex] = state.debtTrackingMode
        }
        _transactionUiState.update {
            it.copy(
                items = currentItems + newItem,
                itemPeopleIds = newItemPeople,
                itemEventTagIds = newItemTags,
                itemDebtModes = newItemDebt
            )
        }
    }

    fun updateTransactionItem(index: Int, updatedItem: TransactionItemEntity) {
        val currentItems = _transactionUiState.value.items.toMutableList()
        if (index in currentItems.indices) {
            currentItems[index] = updatedItem
            _transactionUiState.update { it.copy(items = currentItems) }
            recalculateTransactionTotalFromItems()
        }
    }

    fun removeTransactionItem(index: Int) {
        val state = _transactionUiState.value
        val currentItems = state.items.toMutableList()
        if (index in currentItems.indices) {
            currentItems.removeAt(index)
            fun <V> shiftDown(map: Map<Int, V>): Map<Int, V> = buildMap {
                map.forEach { (k, v) ->
                    when {
                        k < index -> put(k, v)
                        k > index -> put(k - 1, v)
                    }
                }
            }
            _transactionUiState.update {
                it.copy(
                    items = currentItems,
                    itemPeopleIds = shiftDown(state.itemPeopleIds),
                    itemEventTagIds = shiftDown(state.itemEventTagIds),
                    itemDebtModes = shiftDown(state.itemDebtModes)
                )
            }
            recalculateTransactionTotalFromItems()
        }
    }

    private fun recalculateTransactionTotalFromItems() {
        val items = _transactionUiState.value.items
        if (items.isNotEmpty()) {
            val total = items.fold(BigDecimal.ZERO) { acc, item -> acc + item.amount }
            val totalStr = total.stripTrailingZeros().toPlainString()
            _transactionUiState.update {
                it.copy(
                    amount = totalStr,
                    amountError = validateAmount(totalStr)
                )
            }
            updateTransferRateCalculation()
        }
    }

    // Attachment management for transactions
    fun addTransactionAttachment(path: String) {
        _transactionAttachments.update { it + path }
    }

    fun removeTransactionAttachment(path: String) {
        attachmentService.deleteAttachment(path)
        _transactionAttachments.update { it - path }
    }

    // Attachment management for subscriptions
    fun addSubscriptionAttachment(path: String) {
        _subscriptionAttachments.update { it + path }
    }

    fun removeSubscriptionAttachment(path: String) {
        attachmentService.deleteAttachment(path)
        _subscriptionAttachments.update { it - path }
    }

    fun saveSubcategory(
        categoryId: Long,
        name: String,
        iconResId: Int,
        iconName: String,
        color: String
    ) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    subcategoryRepository.createSubcategory(
                        categoryId = categoryId,
                        name = name,
                        iconResId = iconResId,
                        iconName = iconName,
                        color = color
                    )
                }
            } catch (e: Exception) {
                Log.e("AddViewModel", "Error saving subcategory", e)
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────
    // NLP Quick Add — Prefill
    // ─────────────────────────────────────────────────────────────────────

    /**
     * Applies a [ParsedTransactionDraft] from the NLP parser or receipt scanner to pre-fill
     * the transaction form. Bank name matching is fuzzy (case-insensitive contains).
     *
     * This is idempotent — calling it multiple times with the same draft produces
     * the same result. The user can still edit any field before saving.
     */
    fun prefillFromNlpDraft(
        draft: ParsedTransactionDraft,
        attachmentPath: String? = null
    ) {
        val hasMultipleItems = draft.items.size > 1 || draft.category.equals("Split", ignoreCase = true)
        val initialCategory = if (hasMultipleItems) "Split" else draft.category.ifBlank { _transactionUiState.value.category }
        val initialSubcategory = if (hasMultipleItems) null else draft.subcategory.takeIf { it.isNotBlank() }

        // Apply amount, merchant, type, notes, date, category and subcategory
        _transactionUiState.update { current ->
            current.copy(
                amount = draft.amount,
                amountError = validateAmount(draft.amount),
                merchant = draft.merchant,
                merchantError = validateMerchant(draft.merchant),
                transactionType = draft.type,
                notes = draft.notes,
                date = draft.date ?: current.date,
                category = initialCategory,
                subcategory = initialSubcategory,
                isInitializing = false
            )
        }
        if (draft.date != null) {
            updateTransferRateCalculation()
        }

        // Match bank name, account last4, or Custom ID against user's accounts
        if (draft.bankName.isNotBlank()) {
            viewModelScope.launch {
                val availableAccounts = withContext(Dispatchers.IO) {
                    val myDeviceId = p2pPreferences.getDeviceId()
                    accountBalanceRepository.getAllLatestBalances().first()
                        .filter { it.ownerId.isBlank() || it.ownerId == myDeviceId }
                }
                val lowerBank = draft.bankName.lowercase()
                val matched = availableAccounts.firstOrNull { account ->
                    account.customId?.lowercase() == lowerBank ||
                    account.accountLast4.lowercase() == lowerBank ||
                    account.bankName.lowercase().contains(lowerBank) ||
                    lowerBank.contains(account.bankName.lowercase())
                }
                if (matched != null) {
                    updateTransactionAccount(matched)
                }
            }
        }

        // Match category & subcategory - imitating manual selection flow
        if (hasMultipleItems) {
            updateTransactionCategory("Split", null)
        } else if (draft.category.isNotBlank()) {
            viewModelScope.launch {
                val availableCategories = withContext(Dispatchers.IO) {
                    getCategoriesUseCase.execute().first()
                }
                val cat = findBestMatchingCategory(availableCategories, draft.category)
                if (cat != null) {
                    val subName = if (draft.subcategory.isNotBlank()) {
                        val subList = withContext(Dispatchers.IO) {
                            subcategoryRepository.getSubcategoriesByCategoryId(cat.id).first()
                        }
                        val matchedSub = findBestMatchingSubcategory(subList, draft.subcategory)
                        matchedSub?.name ?: draft.subcategory
                    } else null

                    updateTransactionCategory(cat.name, subName)
                }
            }
        }

        // If receipt contains itemized lines, populate editable items
        if (draft.items.isNotEmpty()) {
            viewModelScope.launch {
                val availableCategories = withContext(Dispatchers.IO) {
                    getCategoriesUseCase.execute().first()
                }
                val convertedItems = withContext(Dispatchers.Default) {
                    draft.items.map { itemDraft ->
                        val cat = findBestMatchingCategory(availableCategories, itemDraft.category)
                        val catName = cat?.name ?: itemDraft.category.ifBlank { "Miscellaneous" }
                        val subName = if (cat != null && itemDraft.subcategory.isNotBlank()) {
                            val subList = subcategoryRepository.getSubcategoriesByCategoryId(cat.id).first()
                            val matchedSub = findBestMatchingSubcategory(subList, itemDraft.subcategory)
                            matchedSub?.name ?: itemDraft.subcategory
                        } else itemDraft.subcategory.ifBlank { null }

                        TransactionItemEntity(
                            transactionId = 0L,
                            name = itemDraft.name,
                            amount = itemDraft.amount.toBigDecimalOrNull() ?: BigDecimal.ZERO,
                            category = catName,
                            subcategory = subName
                        )
                    }
                }
                _transactionUiState.update { it.copy(items = convertedItems) }
            }
        }

        // Add attachment path if available
        if (attachmentPath != null) {
            addTransactionAttachment(attachmentPath)
        }
    }

    /**
     * Checks AI configuration before initiating receipt scanning.
     * If configured, invokes [onLaunchScanner]; otherwise shows AI configuration prompt dialog.
     */
    fun onScanReceiptClicked(onLaunchScanner: () -> Unit) {
        viewModelScope.launch {
            if (receiptTransactionParser.isAiConfigured()) {
                onLaunchScanner()
            } else {
                _showAiNotConfiguredDialog.value = true
            }
        }
    }

    /**
     * Analyzes a scanned receipt image with Gemini AI and auto-fills transaction fields & items.
     */
    fun processScannedReceipt(uri: Uri) {
        viewModelScope.launch {
            _isScanningReceipt.value = true
            _receiptScanError.value = null
            try {
                // Save attachment image first into internal storage
                val savedPath = attachmentService.saveAttachment(uri, 0L)
                val savedFile = savedPath?.let { java.io.File(context.filesDir, it) }
                val parseResult = receiptTransactionParser.parseReceipt(uri, savedFile)
                parseResult.fold(
                    onSuccess = { draft ->
                        prefillFromNlpDraft(draft, savedPath)
                        _isScanningReceipt.value = false
                    },
                    onFailure = { error ->
                        Log.e("AddViewModel", "Receipt scan failed", error)
                        if (savedPath != null) {
                            addTransactionAttachment(savedPath)
                        }
                        _receiptScanError.value = error.message ?: "Failed to read receipt"
                        _isScanningReceipt.value = false
                    }
                )
            } catch (e: Exception) {
                Log.e("AddViewModel", "Unexpected error scanning receipt", e)
                _receiptScanError.value = e.message ?: "Failed to read receipt"
                _isScanningReceipt.value = false
            }
        }
    }

    fun clearReceiptScanError() {
        _receiptScanError.value = null
    }

    fun dismissAiNotConfiguredDialog() {
        _showAiNotConfiguredDialog.value = false
    }

    private fun findBestMatchingCategory(
        categories: List<CategoryEntity>,
        rawName: String
    ): CategoryEntity? {
        val trimmed = rawName.trim()
        if (trimmed.isBlank()) return null

        // 1. Exact case-insensitive match
        categories.find { it.name.equals(trimmed, ignoreCase = true) }?.let { return it }

        // 2. Normalized match
        val normRaw = normalizeForMatching(trimmed)
        categories.find { normalizeForMatching(it.name) == normRaw }?.let { return it }

        // 3. Contains match
        categories.find {
            val normCat = normalizeForMatching(it.name)
            normCat.contains(normRaw) || normRaw.contains(normCat)
        }?.let { return it }

        return null
    }

    private fun findBestMatchingSubcategory(
        subcategories: List<SubcategoryEntity>,
        rawName: String
    ): SubcategoryEntity? {
        val trimmed = rawName.trim()
        if (trimmed.isBlank()) return null

        // 1. Exact case-insensitive match
        subcategories.find { it.name.equals(trimmed, ignoreCase = true) }?.let { return it }

        // 2. Normalized match
        val normRaw = normalizeForMatching(trimmed)
        subcategories.find { normalizeForMatching(it.name) == normRaw }?.let { return it }

        // 3. Contains match
        subcategories.find {
            val normSub = normalizeForMatching(it.name)
            normSub.contains(normRaw) || normRaw.contains(normSub)
        }?.let { return it }

        return null
    }

    private fun normalizeForMatching(text: String): String {
        return text.lowercase()
            .replace("&", "and")
            .replace(Regex("[^a-z0-9]"), "")
    }

    // Subscription Edit Loading
    fun loadSubscriptionForEdit(id: Long) {
        viewModelScope.launch {
            try {
                _subscriptionUiState.update { it.copy(isLoading = true, isInitializing = true) }
                val subscription = withContext(Dispatchers.IO) {
                    subscriptionRepository.getSubscriptionById(id)
                }
                if (subscription != null) {
                    val cycle = subscription.billingCycle ?: "Monthly"
                    val isCustom = cycle.startsWith("custom_")
                    var customCount = 1
                    var customUnit = "month"
                    var customEndDate: LocalDate? = null
                    var displayCycle = cycle

                    if (isCustom) {
                        val parts = cycle.split("_")
                        customCount = parts.getOrNull(1)?.toIntOrNull() ?: 1
                        customUnit = parts.getOrNull(2) ?: "month"
                        val endDateStr = parts.getOrNull(3)
                        if (endDateStr != null && endDateStr != "forever") {
                            customEndDate = try { LocalDate.parse(endDateStr) } catch (e: Exception) { null }
                        }
                        displayCycle = "Custom"
                    }

                    val matchedAccount = withContext(Dispatchers.IO) {
                        val myDeviceId = p2pPreferences.getDeviceId()
                        accountBalanceRepository.getAllLatestBalances().first()
                            .filter { it.ownerId.isBlank() || it.ownerId == myDeviceId }
                            .find { it.bankName == subscription.bankName }
                    }

                    _subscriptionUiState.update { state ->
                        state.copy(
                            subscriptionId = subscription.id,
                            serviceName = subscription.merchantName,
                            amount = subscription.amount.toString(),
                            billingCycle = displayCycle,
                            isCustomCycle = isCustom,
                            customCycleCount = customCount,
                            customCycleUnit = customUnit,
                            customCycleEndDate = customEndDate,
                            nextPaymentDate = subscription.nextPaymentDate ?: LocalDate.now(),
                            category = subscription.category ?: "Subscription",
                            subcategory = subscription.subcategory,
                            currency = subscription.currency,
                            selectedAccount = matchedAccount ?: state.selectedAccount,
                            notes = subscription.smsBody ?: "",
                            isLoading = false,
                            isInitializing = false
                        )
                    }
                } else {
                    _subscriptionUiState.update {
                        it.copy(
                            isLoading = false,
                            isInitializing = false,
                            error = context.getString(R.string.err_subscription_not_found)
                        )
                    }
                }
            } catch (e: Exception) {
                _subscriptionUiState.update {
                    it.copy(isLoading = false, isInitializing = false, error = e.message)
                }
            }
        }
    }


    // Subscription Tab Functions
    fun updateSubscriptionService(service: String) {
        _subscriptionUiState.update { currentState ->
            currentState.copy(
                serviceName = service,
                serviceError = if (service.isBlank()) context.getString(R.string.err_service_required) else null
            )
        }
    }

    fun updateSubscriptionAmount(amount: String) {
        val filtered = amount.filter { it.isDigit() || it == '.' }
        val decimalCount = filtered.count { it == '.' }
        val validAmount = if (decimalCount <= 1) filtered else _subscriptionUiState.value.amount

        _subscriptionUiState.update { currentState ->
            currentState.copy(amount = validAmount, amountError = validateAmount(validAmount))
        }
    }

    fun updateSubscriptionBillingCycle(cycle: String) {
        _subscriptionUiState.update { currentState ->
            currentState.copy(
                billingCycle = cycle, 
                billingCycleError = null,
                isCustomCycle = cycle == "Custom"
            )
        }
    }

    fun updateSubscriptionCustomCycleCount(count: Int) {
        _subscriptionUiState.update { it.copy(customCycleCount = count) }
    }

    fun updateSubscriptionCustomCycleUnit(unit: String) {
        _subscriptionUiState.update { it.copy(customCycleUnit = unit) }
    }

    fun updateSubscriptionCustomCycleEndDate(date: LocalDate?) {
        _subscriptionUiState.update { it.copy(customCycleEndDate = date) }
    }

    fun updateSubscriptionNextPaymentDate(dateMillis: Long) {
        val instant = Instant.ofEpochMilli(dateMillis)
        val localDate = instant.atZone(ZoneId.systemDefault()).toLocalDate()

        _subscriptionUiState.update { currentState ->
            currentState.copy(nextPaymentDate = localDate)
        }
    }

    fun updateSubscriptionCategory(category: String) {
        _subscriptionUiState.update { currentState ->
            currentState.copy(
                category = category,
                subcategory = null,
                categoryError = validateCategory(category)
            )
        }
    }

    fun updateSubscriptionSubcategory(subcategory: String?) {
        _subscriptionUiState.update { currentState -> currentState.copy(subcategory = subcategory) }
    }

    fun updateSubscriptionNotes(notes: String) {
        _subscriptionUiState.update { currentState -> currentState.copy(notes = notes) }
    }

    fun updateSubscriptionAccount(
        account: AccountBalanceEntity?
    ) {
        _subscriptionUiState.update { currentState -> 
            currentState.copy(
                selectedAccount = account,
                currency = account?.currency ?: "INR"
            ) 
        }
    }

    fun saveSubscription(onSuccess: () -> Unit) {
        val state = _subscriptionUiState.value
        Log.d("AddViewModel", "saveSubscription called with state: $state")

        // Validate all fields
        val serviceError = if (state.serviceName.isBlank()) context.getString(R.string.err_service_required) else null
        val amountError = validateAmount(state.amount)
        val categoryError = validateCategory(state.category)

        Log.d(
            "AddViewModel",
            "Validation - serviceError: $serviceError, amountError: $amountError, categoryError: $categoryError"
        )

        if (serviceError != null || amountError != null || categoryError != null) {
            _subscriptionUiState.update { currentState ->
                currentState.copy(
                    serviceError = serviceError,
                    amountError = amountError,
                    categoryError = categoryError
                )
            }
            return
        }

        viewModelScope.launch {
            try {
                Log.d("AddViewModel", "Starting to save subscription...")
                _subscriptionUiState.update { it.copy(isLoading = true) }

                val amount = BigDecimal(state.amount)

                val billingCycleToSave = if (state.isCustomCycle) {
                    "custom_${state.customCycleCount}_${state.customCycleUnit.lowercase()}_${state.customCycleEndDate ?: "forever"}"
                } else {
                    state.billingCycle
                }

                if (state.subscriptionId != null) {
                    // Update existing subscription
                    val existingSubscription = subscriptionRepository.getSubscriptionById(state.subscriptionId)
                    if (existingSubscription != null) {
                        val updatedSubscription = existingSubscription.copy(
                            merchantName = state.serviceName.trim(),
                            amount = amount,
                            nextPaymentDate = state.nextPaymentDate,
                            billingCycle = billingCycleToSave,
                            category = state.category,
                            subcategory = state.subcategory,
                            bankName = state.selectedAccount?.bankName,
                            currency = state.currency,
                            smsBody = state.notes.takeIf { it.isNotBlank() },
                            updatedAt = java.time.LocalDateTime.now()
                        )
                        updateSubscriptionUseCase.execute(updatedSubscription)
                        Log.d("AddViewModel", "Subscription updated successfully: ${state.subscriptionId}")
                    } else {
                        throw Exception(context.getString(R.string.err_subscription_not_found))
                    }
                } else {
                    // Create new subscription first so the initial transaction carries its subscriptionId
                    val actualNextPaymentDate = SubscriptionUtils.calculateNextPaymentDate(state.nextPaymentDate, billingCycleToSave)
                    Log.d("AddViewModel", "DEBUG_SUBSCRIPTION: fromDate=${state.nextPaymentDate}, billingCycle=$billingCycleToSave, today=${LocalDate.now()}, result=$actualNextPaymentDate")

                    val subscriptionId =
                        addSubscriptionUseCase.execute(
                            merchantName = state.serviceName.trim(),
                            amount = amount,
                            nextPaymentDate = actualNextPaymentDate,
                            billingCycle = billingCycleToSave,
                            category = state.category,
                            subcategory = state.subcategory,
                            bankName = state.selectedAccount?.bankName,
                            autoRenewal = false, // Not implemented yet
                            paymentReminder = false, // Not implemented yet
                            currency = state.currency,
                            notes = state.notes.takeIf { it.isNotBlank() },
                            lastPaidDate = state.nextPaymentDate
                        )

                    val transactionDate = state.nextPaymentDate.atTime(LocalTime.now())

                    addTransactionUseCase.execute(
                        amount = amount,
                        merchant = state.serviceName.trim(),
                        category = state.category,
                        subcategory = state.subcategory,
                        type = TransactionType.EXPENSE, // Subscriptions are expenses
                        date = transactionDate,
                        notes = state.notes.takeIf { it.isNotBlank() },
                        isRecurring = true, // It is part of a subscription
                        bankName = state.selectedAccount?.bankName,
                        accountLast4 = state.selectedAccount?.accountLast4,
                        currency = state.currency,
                        sourceAccountId = state.selectedAccount?.id,
                        billingCycle = billingCycleToSave,
                        createSubscription = false,
                        subscriptionId = subscriptionId
                    )

                    Log.d("AddViewModel", "Subscription saved successfully with ID: $subscriptionId")
                }
                onSuccess()
            } catch (e: Exception) {
                Log.e("AddViewModel", "Error saving subscription", e)
                e.printStackTrace()
                _subscriptionUiState.update { currentState ->
                    currentState.copy(
                        isLoading = false,
                        error = e.message ?: context.getString(R.string.err_save_subscription)
                    )
                }
            } finally {
                _subscriptionUiState.update { it.copy(isLoading = false) }
            }
        }
    }
    

    // Validation helpers
    private fun validateAmount(amount: String): String? {
        return when {
            amount.isBlank() -> context.getString(R.string.err_amount_required)
            amount.toDoubleOrNull() == null -> context.getString(R.string.err_invalid_amount)
            amount.toDouble() <= 0 -> context.getString(R.string.err_amount_positive)
            else -> null
        }
    }

    private fun validateMerchant(merchant: String): String? {
        return when {
            merchant.isBlank() -> context.getString(R.string.err_merchant_required)
            merchant.length < 2 -> context.getString(R.string.err_too_short)
            else -> null
        }
    }

    private fun validateCategory(category: String): String? {
        return when {
            category.isBlank() -> context.getString(R.string.err_category_required)
            else -> null
        }
    }
}

// UI State Classes
@Immutable
data class AddUiState(val currentTab: Int = 0)

@Immutable
data class TransactionUiState(
    val amount: String = "",
    val amountError: String? = null,
    val transactionType: TransactionType = TransactionType.EXPENSE,
    val merchant: String = "",
    val merchantError: String? = null,
    val isTransferLabelAuto: Boolean = false,
    val category: String = "Miscellaneous",
    val subcategory: String? = null,
    val categoryError: String? = null,
    val date: LocalDateTime = LocalDateTime.now(),
    val notes: String = "",
    val selectedAccount: AccountBalanceEntity? = null,
    val targetAccount: AccountBalanceEntity? = null,
    val hasAvailableAccounts: Boolean = false,
    val accountError: String? = null,
    val targetAccountError: String? = null,
    val currency: String = "INR",
    val transferExchangeRate: BigDecimal? = null,
    val targetAmount: BigDecimal? = null,
    val isLoadingTransferRate: Boolean = false,
    val isInitializing: Boolean = true,
    val isLoading: Boolean = false,
    val error: String? = null,
    val items: List<TransactionItemEntity> = emptyList(),
    val selectedPeopleIds: Set<Long> = emptySet(),
    val selectedEventTagIds: Set<Long> = emptySet(),
    val debtTrackingMode: DebtTrackingMode = DebtTrackingMode.NONE,
    val settleWithPersonId: Long? = null,
    val itemPeopleIds: Map<Int, Set<Long>> = emptyMap(),
    val itemEventTagIds: Map<Int, Set<Long>> = emptyMap(),
    val itemDebtModes: Map<Int, DebtTrackingMode> = emptyMap()
) {
    val isValid: Boolean
        get() {
            val isTransfer = transactionType == TransactionType.TRANSFER
            val parsedAmount = amount.toBigDecimalOrNull()
            val hasPositiveAmount = parsedAmount != null && parsedAmount > BigDecimal.ZERO
            val hasValidMerchant = merchant.trim().length >= 2
            val hasValidAccounts = if (isTransfer) {
                selectedAccount != null && targetAccount != null && selectedAccount.id != targetAccount.id
            } else {
                !hasAvailableAccounts || selectedAccount != null
            }
            val hasValidCategory = isTransfer || (category.isNotBlank() && categoryError == null)
            val hasValidItems = items.isEmpty() || items.all {
                it.amount > BigDecimal.ZERO && it.category.isNotBlank()
            }
            return hasPositiveAmount &&
                hasValidMerchant &&
                hasValidAccounts &&
                hasValidCategory &&
                hasValidItems &&
                amountError == null &&
                merchantError == null &&
                accountError == null &&
                targetAccountError == null
        }
}

@Immutable
data class SubscriptionUiState(
    val subscriptionId: Long? = null,
    val serviceName: String = "",
    val serviceError: String? = null,
    val amount: String = "",
    val amountError: String? = null,
    val billingCycle: String = "Monthly",
    val billingCycleError: String? = null,
    val nextPaymentDate: LocalDate = LocalDate.now(), // Default to today as "First Payment Date"
    val category: String = "Subscription",
    val subcategory: String? = null,
    val categoryError: String? = null,
    val selectedAccount: AccountBalanceEntity? = null,
    val currency: String = "INR",
    val notes: String = "",
    val isCustomCycle: Boolean = false,
    val customCycleCount: Int = 1,
    val customCycleUnit: String = "month",
    val customCycleEndDate: LocalDate? = null,
    val isInitializing: Boolean = true,
    val isLoading: Boolean = false,
    val error: String? = null
) {
    val isValid: Boolean
        get() =
            serviceName.isNotBlank() &&
                    amount.isNotBlank() &&
                    amount.toDoubleOrNull() != null &&
                    amount.toDouble() > 0 &&
                    billingCycle.isNotBlank() &&
                    category.isNotBlank() &&
                    serviceError == null &&
                    amountError == null &&
                    categoryError == null
}
