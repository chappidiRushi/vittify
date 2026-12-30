package com.reddy.vittify.presentation.ui.features.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.data.database.entity.BudgetEntity
import com.reddy.vittify.data.repository.BudgetRepository
import com.reddy.vittify.data.repository.CategoryLimitWithSpending
import com.reddy.vittify.data.database.dao.AccountBalanceDao
import com.reddy.vittify.data.database.entity.BudgetPeriod
import com.reddy.vittify.data.database.entity.BudgetScopeMode
import com.reddy.vittify.data.database.entity.BudgetTrackType
import com.reddy.vittify.data.database.entity.BudgetType
import com.reddy.vittify.data.database.entity.TagEntity
import com.reddy.vittify.data.database.entity.TagType
import com.reddy.vittify.data.repository.CurrencyRepository
import com.reddy.vittify.data.repository.TagRepository
import com.reddy.vittify.data.repository.TransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import com.reddy.vittify.data.currency.CurrencyConversionService
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest


import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.ViewMode
import com.reddy.vittify.data.sync.model.filterByViewMode
import com.reddy.vittify.data.sync.model.coupleViewState

@HiltViewModel
class BudgetViewModel @Inject constructor(
    private val budgetRepository: BudgetRepository,
    private val transactionRepository: TransactionRepository,
    private val accountBalanceDao: AccountBalanceDao,
    private val currencyRepository: CurrencyRepository,
    private val currencyConversionService: CurrencyConversionService,
    private val p2pPreferences: P2pSyncPreferencesRepository,
    private val tagRepository: TagRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(BudgetUiState())
    val uiState: StateFlow<BudgetUiState> = _uiState.asStateFlow()

    private val _editBudgetState = MutableStateFlow(EditBudgetState())
    val editBudgetState: StateFlow<EditBudgetState> = _editBudgetState.asStateFlow()

    private var budgetsCollectionJob: kotlinx.coroutines.Job? = null
    private var editInitJob: kotlinx.coroutines.Job? = null
    private var transactionCollectionJob: kotlinx.coroutines.Job? = null
    private var selectedBudgetCollectionJob: kotlinx.coroutines.Job? = null

    init {
        loadBudgets()
        loadAccounts()
        loadTags()
        observeBaseCurrency()
    }

    private fun loadTags() {
        viewModelScope.launch {
            combine(
                tagRepository.getAllTags(),
                p2pPreferences.coupleViewState
            ) { tags, coupleState ->
                val myDeviceId = p2pPreferences.getDeviceId()
                tags.filterByViewMode(
                    coupleState.viewMode,
                    coupleState.coupleEnabled,
                    myDeviceId,
                    coupleState.partnerDeviceId
                ) { it.ownerId }
            }.collect { tags ->
                _uiState.update { it.copy(allTags = tags) }
            }
        }
    }

    fun setViewMode(mode: ViewMode) {
        p2pPreferences.setActiveViewMode(mode)
    }

    private fun observeBaseCurrency() {
        viewModelScope.launch {
            currencyRepository.effectiveBaseCurrencyCode.collect { currency ->
                _uiState.update { it.copy(baseCurrency = currency) }
            }
        }
    }

    private fun loadAccounts() {
        viewModelScope.launch {
            combine(
                accountBalanceDao.getAllLatestBalances(),
                p2pPreferences.coupleViewState
            ) { accounts, coupleState ->
                val myDeviceId = p2pPreferences.getDeviceId()
                accounts.filterByViewMode(coupleState.viewMode, coupleState.coupleEnabled, myDeviceId, coupleState.partnerDeviceId) { it.ownerId }
            }.collect { accounts ->
                _uiState.update { it.copy(allAccounts = accounts) }
            }
        }
    }

    private data class BudgetCombineResult(
        val budgets: List<com.reddy.vittify.data.repository.BudgetWithSpending>,
        val viewMode: ViewMode,
        val coupleEnabled: Boolean,
        val partnerName: String?,
        val myDeviceId: String
    )

    private fun buildTxOwnerFilter(
        accounts: List<com.reddy.vittify.data.database.entity.AccountBalanceEntity>,
        coupleState: com.reddy.vittify.data.sync.model.CoupleViewState,
        myDeviceId: String
    ): ((com.reddy.vittify.data.database.entity.TransactionEntity) -> Boolean)? {
        val partnerId = coupleState.partnerDeviceId
        val accountOwnerMap = accounts.associate { it.id to it.ownerId }
        val unambiguousLast4Owner = accounts
            .filter { it.accountLast4.isNotBlank() && it.ownerId.isNotBlank() }
            .groupBy { it.accountLast4 }
            .mapValues { (_, list) -> list.map { it.ownerId }.distinct() }
            .filter { (_, owners) -> owners.size == 1 }
            .mapValues { (_, owners) -> owners.first() }
        if (!coupleState.coupleEnabled) {
            return { tx ->
                val owner = com.reddy.vittify.data.sync.model.resolveRecordOwnerId(
                    recordOwnerId = tx.ownerId,
                    accountId = tx.accountId ?: tx.fromAccountId,
                    accountLast4 = tx.fromAccount,
                    accountOwnerById = accountOwnerMap,
                    unambiguousLast4Owner = unambiguousLast4Owner,
                    fallbackOwnerId = myDeviceId
                )
                com.reddy.vittify.data.sync.model.isLocalOwnerRecord(owner, myDeviceId, partnerId)
            }
        }
        if (coupleState.viewMode == ViewMode.COMBINED) return null
        return { tx ->
            val owner = com.reddy.vittify.data.sync.model.resolveRecordOwnerId(
                recordOwnerId = tx.ownerId,
                accountId = tx.accountId ?: tx.fromAccountId,
                accountLast4 = tx.fromAccount,
                accountOwnerById = accountOwnerMap,
                unambiguousLast4Owner = unambiguousLast4Owner,
                fallbackOwnerId = myDeviceId
            )
            when (coupleState.viewMode) {
                ViewMode.PERSONAL -> com.reddy.vittify.data.sync.model.isLocalOwnerRecord(owner, myDeviceId, partnerId)
                ViewMode.PARTNER -> com.reddy.vittify.data.sync.model.isPartnerOwnerRecord(owner, myDeviceId, partnerId)
                ViewMode.COMBINED -> true
            }
        }
    }

    fun loadBudgets() {
        budgetsCollectionJob?.cancel()
        budgetsCollectionJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                combine(
                    combine(
                        budgetRepository.getAllBudgets(),
                        transactionRepository.getAllTransactions(),
                        budgetRepository.getAllCategoryLimits(),
                        accountBalanceDao.getAllLatestBalances(),
                        combine(
                            budgetRepository.getAllBudgetTags(),
                            budgetRepository.getAllScopeCategories(),
                            tagRepository.getAllTransactionTags(),
                            tagRepository.getAllTransactionItemTags(),
                            budgetRepository.getAllLedgerEntries()
                        ) { _, _, _, _, _ -> Unit }
                    ) { budgets, _, _, accounts, _ -> budgets to accounts },
                    currencyRepository.effectiveBaseCurrencyCode,
                    p2pPreferences.coupleViewState,
                    currencyConversionService.rateChangeTrigger
                ) { (allRawBudgets, accounts), targetCurrency, coupleState, _ ->
                    val myDeviceId = p2pPreferences.getDeviceId()
                    val filteredBudgets = allRawBudgets.filterByViewMode(
                        coupleState.viewMode,
                        coupleState.coupleEnabled,
                        myDeviceId,
                        coupleState.partnerDeviceId
                    ) { it.ownerId }
                    val txFilter = buildTxOwnerFilter(accounts, coupleState, myDeviceId)
                    val converted = filteredBudgets.map { budget ->
                        budgetRepository.getBudgetWithSpending(
                            budget = budget,
                            displayCurrency = targetCurrency,
                            transactionFilter = txFilter
                        )
                    }
                    BudgetCombineResult(converted, coupleState.viewMode, coupleState.coupleEnabled, coupleState.partnerName, myDeviceId)
                }.collect { result ->
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            budgets = result.budgets,
                            isCoupleTrackingEnabled = result.coupleEnabled,
                            activeViewMode = result.viewMode,
                            partnerName = result.partnerName,
                            myDeviceId = result.myDeviceId,
                            error = null
                        )
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { 
                    it.copy(
                        isLoading = false,
                        error = e.message ?: "Failed to load budgets"
                    )
                }
            }
        }
    }

    fun selectBudget(budgetId: Long, startDate: String? = null, endDate: String? = null) {
        selectedBudgetCollectionJob?.cancel()
        selectedBudgetCollectionJob = viewModelScope.launch {
            combine(
                combine(
                    budgetRepository.getAllBudgets(),
                    transactionRepository.getAllTransactions(),
                    budgetRepository.getAllCategoryLimits(),
                    accountBalanceDao.getAllLatestBalances(),
                    combine(
                        budgetRepository.getAllBudgetTags(),
                        budgetRepository.getAllScopeCategories(),
                        tagRepository.getAllTransactionTags(),
                        tagRepository.getAllTransactionItemTags(),
                        budgetRepository.getAllLedgerEntries()
                    ) { _, _, _, _, _ -> Unit }
                ) { allBudgets, _, _, accounts, _ -> allBudgets to accounts },
                currencyRepository.effectiveBaseCurrencyCode,
                p2pPreferences.coupleViewState,
                currencyConversionService.rateChangeTrigger
            ) { (allBudgets, accounts), effectiveCurrency, coupleState, _ ->
                Triple(allBudgets.find { it.id == budgetId }, effectiveCurrency, accounts to coupleState)
            }.collect { (found, effectiveCurrency, ownerContext) ->
                if (found != null) {
                    var targetBudget = found
                    
                    // If custom dates provided, recalculate spending for that period
                    if (startDate != null && endDate != null) {
                        try {
                            val start = LocalDateTime.parse(startDate)
                            val end = LocalDateTime.parse(endDate)
                            targetBudget = targetBudget.copy(
                                startDate = start,
                                endDate = end
                            )
                        } catch (e: Exception) {
                            // Fallback to normal if parsing fails
                        }
                    }

                    val txFilter = buildTxOwnerFilter(ownerContext.first, ownerContext.second, p2pPreferences.getDeviceId())
                    // Compute spending, budget limit, and category limits directly in effectiveCurrency
                    // so there is zero double-FX round-trip drift or unconverted category limit.
                    val budgetWithSpending = budgetRepository.getBudgetWithSpending(
                        budget = targetBudget,
                        displayCurrency = effectiveCurrency,
                        transactionFilter = txFilter
                    )

                    val categoryLimitsWithSpending = budgetWithSpending.categoryLimits.map { limit ->
                        CategoryLimitWithSpending(
                            limit = limit,
                            currentSpending = budgetWithSpending.categorySpending[limit.categoryName] ?: BigDecimal.ZERO
                        )
                    }
                    _uiState.update { 
                        it.copy(
                            selectedBudget = budgetWithSpending,
                            categoryLimitsWithSpending = categoryLimitsWithSpending
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            selectedBudget = null,
                            categoryLimitsWithSpending = emptyList(),
                            selectedBudgetTransactions = emptyList()
                        )
                    }
                }
            }
        }

        // Collect transactions reactively so edits to budget dates/accounts/type update the list immediately
        transactionCollectionJob?.cancel()
        transactionCollectionJob = viewModelScope.launch {
            combine(
                budgetRepository.getAllBudgets(),
                currencyRepository.effectiveBaseCurrencyCode,
                currencyConversionService.rateChangeTrigger,
                accountBalanceDao.getAllLatestBalances(),
                p2pPreferences.coupleViewState
            ) { allBudgets, mainCurrency, _, accounts, coupleState ->
                Triple(allBudgets.find { it.id == budgetId }, mainCurrency, accounts to coupleState)
            }
                .distinctUntilChanged()
                .collectLatest { (latestBudget, mainCurrency, ownerContext) ->
                    val budget = latestBudget ?: return@collectLatest
                    val collectionBudget = if (startDate != null && endDate != null) {
                        try {
                            budget.copy(
                                startDate = LocalDateTime.parse(startDate),
                                endDate = LocalDateTime.parse(endDate)
                            )
                        } catch (e: Exception) { budget }
                    } else budget

                    val txFilter = buildTxOwnerFilter(ownerContext.first, ownerContext.second, p2pPreferences.getDeviceId())
                    budgetRepository.getTransactionsForBudget(
                        budget = collectionBudget,
                        preserveOriginalCurrency = true,
                        transactionFilter = txFilter
                    )
                        .collectLatest { transactions ->
                            val converted = transactions
                                .filter { !it.currency.equals(mainCurrency, ignoreCase = true) }
                                .associate { tx ->
                                    tx.id to currencyConversionService.convertAmount(tx.amount, tx.currency, mainCurrency)
                                }

                            val splitIds = transactionRepository.getSplitTransactionIds(transactions.map { it.id }).toSet()

                            _uiState.update { it.copy(
                                selectedBudgetTransactions = transactions,
                                convertedAmounts = converted,
                                splitTransactionIds = splitIds
                            ) }
                        }
                }
        }
    }

    fun clearSelectedBudget() {
        transactionCollectionJob?.cancel()
        transactionCollectionJob = null
        selectedBudgetCollectionJob?.cancel()
        selectedBudgetCollectionJob = null
        _uiState.update { 
            it.copy(
                selectedBudget = null,
                categoryLimitsWithSpending = emptyList(),
                selectedBudgetTransactions = emptyList()
            )
        }
    }

    // Edit budget state management
    fun initNewBudget(
        budgetType: BudgetType = BudgetType.EXPENSE,
        trackType: BudgetTrackType = BudgetTrackType.ALL_TRANSACTIONS
    ) {
        editInitJob?.cancel()
        val now = LocalDateTime.now()
        val startOfMonth = now.toLocalDate().withDayOfMonth(1).atStartOfDay()
        val cachedCurrency = _uiState.value.baseCurrency.ifBlank { "INR" }
        _editBudgetState.value = EditBudgetState(
            year = startOfMonth.year,
            month = startOfMonth.monthValue,
            startDate = startOfMonth,
            endDate = calculateEndDate(startOfMonth, BudgetPeriod.MONTHLY),
            periodType = BudgetPeriod.MONTHLY,
            trackType = trackType,
            budgetType = budgetType,
            currency = cachedCurrency
        )
        editInitJob = viewModelScope.launch {
            val currency = currencyRepository.effectiveBaseCurrencyCode.first()
            _editBudgetState.update { state ->
                if (state.isNewBudget && state.accountIds.isEmpty() &&
                    state.amount.compareTo(BigDecimal.ZERO) == 0 && state.categoryLimits.isEmpty()
                ) {
                    state.copy(currency = currency)
                } else {
                    state
                }
            }
        }
    }

    fun initEditBudget(budget: BudgetEntity) {
        editInitJob?.cancel()
        editInitJob = viewModelScope.launch {
            // Always load the raw DB entity so display-converted amounts/currencies never overwrite raw limits
            val rawBudget = budgetRepository.getBudgetById(budget.id) ?: budget
            val limits = budgetRepository.getCategoryLimitsForBudgetSync(rawBudget.id)
            val scopeCats = budgetRepository.getScopeCategoriesForBudgetSync(rawBudget.id)
            val scopeTagIds = budgetRepository.getTagIdsForBudgetSync(rawBudget.id).toSet()
            val allTagsById = tagRepository.getAllTagsSync().associateBy { it.id }
            val currentSpending = budgetRepository.getBudgetWithSpending(
                budget = rawBudget,
                displayCurrency = rawBudget.currency
            ).currentSpending
            _editBudgetState.value = EditBudgetState(
                budgetId = rawBudget.id,
                name = rawBudget.name,
                amount = rawBudget.amount,
                year = rawBudget.year,
                month = rawBudget.month,
                startDate = rawBudget.startDate,
                endDate = rawBudget.endDate,
                periodType = rawBudget.periodType,
                trackType = rawBudget.trackType,
                budgetType = rawBudget.budgetType,
                accountIds = rawBudget.accountIds,
                color = rawBudget.color,
                currency = rawBudget.currency,
                categoryLimits = limits.map { limit ->
                    EditCategoryLimit(
                        id = limit.id,
                        categoryName = limit.categoryName,
                        limitAmount = limit.limitAmount
                    )
                },
                currentSpending = currentSpending,
                scopeMode = rawBudget.scopeMode,
                netReimbursements = rawBudget.netReimbursements,
                scopeCategories = scopeCats.map { it.categoryName }.distinct(),
                scopeEventTagIds = scopeTagIds.filter { allTagsById[it]?.type == TagType.TAG }.toSet(),
                scopePersonTagIds = scopeTagIds.filter { allTagsById[it]?.type == TagType.PERSON }.toSet()
            )
        }
    }

    fun updateBudgetAmount(amount: BigDecimal) {
        _editBudgetState.update { it.copy(amount = amount, missingRatePair = null) }
    }

    fun updateBudgetName(name: String) {
        _editBudgetState.update { it.copy(name = name) }
    }

    fun updateBudgetMonth(year: Int, month: Int) {
        val startDate = LocalDateTime.of(year, month, 1, 0, 0)
        val endDate = startDate.plusMonths(1).minusDays(1).toLocalDate().atTime(LocalTime.MAX)
        
        _editBudgetState.update { 
            it.copy(
                year = year, 
                month = month,
                startDate = startDate,
                endDate = endDate
            ) 
        }
    }
    
    fun updateStartDate(date: LocalDateTime) {
        val normalizedStart = date.toLocalDate().atStartOfDay()
        _editBudgetState.update { state -> 
            val newEndDate = if (state.periodType == BudgetPeriod.CUSTOM &&
                !state.endDate.toLocalDate().isBefore(normalizedStart.toLocalDate())
            ) {
                state.endDate
            } else {
                calculateEndDate(normalizedStart, state.periodType)
            }
            state.copy(
                startDate = normalizedStart,
                endDate = newEndDate,
                year = normalizedStart.year,
                month = normalizedStart.monthValue
            )
        }
    }

    fun updateEndDate(date: LocalDateTime) {
        _editBudgetState.update { state ->
            val startLocalDate = state.startDate.toLocalDate()
            val chosen = date.toLocalDate()
            val clamped = if (chosen.isBefore(startLocalDate)) startLocalDate else chosen
            state.copy(endDate = clamped.atTime(LocalTime.MAX))
        }
    }

    fun updatePeriodType(periodType: BudgetPeriod) {
        _editBudgetState.update { state ->
            val normalizedStart = state.startDate.toLocalDate().atStartOfDay()
            val newEndDate = if (periodType == BudgetPeriod.CUSTOM &&
                !state.endDate.toLocalDate().isBefore(normalizedStart.toLocalDate())
            ) {
                state.endDate
            } else {
                calculateEndDate(normalizedStart, periodType)
            }
            state.copy(
                startDate = normalizedStart,
                periodType = periodType,
                endDate = newEndDate
            )
        }
    }

    fun updateTrackType(trackType: BudgetTrackType) {
        _editBudgetState.update { it.copy(trackType = trackType) }
    }

    fun updateBudgetType(budgetType: BudgetType) {
        _editBudgetState.update { it.copy(budgetType = budgetType) }
    }

    fun updateAccountIds(accountIds: List<String>) {
        viewModelScope.launch {
            val newCurrency = if (accountIds.isEmpty()) {
                currencyRepository.effectiveBaseCurrencyCode.first()
            } else {
                val accountKey = accountIds.first()
                val matchedAccount = _uiState.value.allAccounts.find {
                    it.id == accountKey
                } ?: _uiState.value.allAccounts.find {
                    "${it.bankName}:${it.accountLast4}" == accountKey
                }
                matchedAccount?.currency ?: currencyRepository.effectiveBaseCurrencyCode.first()
            }
            val current = _editBudgetState.value
            val currencyChanged = !newCurrency.equals(current.currency, ignoreCase = true)
            if (!currencyChanged) {
                _editBudgetState.update { it.copy(accountIds = accountIds, missingRatePair = null) }
                return@launch
            }

            val hasEnteredAmounts = current.amount > BigDecimal.ZERO || current.categoryLimits.isNotEmpty()
            if (!hasEnteredAmounts) {
                _editBudgetState.update { it.copy(accountIds = accountIds, currency = newCurrency, missingRatePair = null) }
                return@launch
            }

            val convertedAmount = if (current.amount > BigDecimal.ZERO) {
                currencyConversionService.convertAmountOrNull(current.amount, current.currency, newCurrency)
            } else {
                BigDecimal.ZERO
            }
            val convertedSpending = if (current.currentSpending > BigDecimal.ZERO) {
                currencyConversionService.convertAmountOrNull(current.currentSpending, current.currency, newCurrency)
            } else {
                BigDecimal.ZERO
            }
            val convertedLimits = if (convertedAmount != null) {
                current.categoryLimits.map { limit ->
                    val convertedLimit = currencyConversionService.convertAmountOrNull(limit.limitAmount, current.currency, newCurrency)
                    limit.copy(limitAmount = convertedLimit ?: limit.limitAmount)
                }
            } else {
                current.categoryLimits
            }

            _editBudgetState.update { state ->
                if (convertedAmount != null) {
                    state.copy(
                        accountIds = accountIds,
                        currency = newCurrency,
                        amount = convertedAmount,
                        currentSpending = convertedSpending ?: state.currentSpending,
                        categoryLimits = convertedLimits,
                        missingRatePair = null
                    )
                } else {
                    state.copy(
                        accountIds = accountIds,
                        currency = newCurrency,
                        missingRatePair = current.currency to newCurrency
                    )
                }
            }
        }
    }
    
    fun updateColor(color: String) {
        _editBudgetState.update { it.copy(color = color) }
    }

    fun updateScopeMode(mode: BudgetScopeMode) {
        _editBudgetState.update { it.copy(scopeMode = mode) }
    }

    fun updateNetReimbursements(enabled: Boolean) {
        _editBudgetState.update { it.copy(netReimbursements = enabled) }
    }

    fun updateScopeCategories(categories: List<String>) {
        _editBudgetState.update { it.copy(scopeCategories = categories) }
    }

    fun updateScopeEventTagIds(tagIds: Set<Long>) {
        _editBudgetState.update { it.copy(scopeEventTagIds = tagIds) }
    }

    fun updateScopePersonTagIds(personIds: Set<Long>) {
        _editBudgetState.update { it.copy(scopePersonTagIds = personIds) }
    }

    fun quickCreateTag(name: String, type: TagType, onCreated: (TagEntity) -> Unit) {
        viewModelScope.launch {
            tagRepository.getOrCreateTag(name, type)?.let(onCreated)
        }
    }

    private fun calculateEndDate(startDate: LocalDateTime, periodType: BudgetPeriod): LocalDateTime {
        val baseDate = startDate.toLocalDate()
        return when (periodType) {
            BudgetPeriod.DAILY -> baseDate.atTime(LocalTime.MAX)
            BudgetPeriod.WEEKLY -> baseDate.plusDays(6).atTime(LocalTime.MAX)
            BudgetPeriod.MONTHLY -> baseDate.plusMonths(1).minusDays(1).atTime(LocalTime.MAX)
            BudgetPeriod.YEARLY -> baseDate.plusYears(1).minusDays(1).atTime(LocalTime.MAX)
            BudgetPeriod.CUSTOM -> baseDate.atTime(LocalTime.MAX) // User selects end date manually
        }
    }

    fun addCategoryLimit(categoryName: String, limitAmount: BigDecimal) {
        _editBudgetState.update { state ->
            val existingIndex = state.categoryLimits.indexOfFirst { it.categoryName == categoryName }
            if (existingIndex >= 0) {
                // Update existing
                val updatedLimits = state.categoryLimits.toMutableList()
                updatedLimits[existingIndex] = updatedLimits[existingIndex].copy(limitAmount = limitAmount)
                state.copy(categoryLimits = updatedLimits)
            } else {
                // Add new
                state.copy(
                    categoryLimits = state.categoryLimits + EditCategoryLimit(
                        categoryName = categoryName,
                        limitAmount = limitAmount
                    )
                )
            }
        }
    }

    fun removeCategoryLimit(categoryName: String) {
        _editBudgetState.update { state ->
            state.copy(
                categoryLimits = state.categoryLimits.filter { it.categoryName != categoryName }
            )
        }
    }

    fun saveBudget(onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val state = _editBudgetState.value
                if (state.amount <= BigDecimal.ZERO) {
                    onError("Budget amount must be greater than zero")
                    return@launch
                }
                if (state.hasInvalidDateRange) {
                    onError("End date must be on or after start date")
                    return@launch
                }
                val name = state.name.ifBlank { state.getDefaultName() }
                val limitPairs = state.categoryLimits.map { it.categoryName to it.limitAmount }
                
                if (state.budgetId != null) {
                    // Update existing budget
                    val existingBudget = budgetRepository.getBudgetById(state.budgetId)
                    if (existingBudget != null) {
                        if (!com.reddy.vittify.data.sync.model.canEditOwnerRecord(
                                recordOwnerId = existingBudget.ownerId,
                                myDeviceId = p2pPreferences.getDeviceId(),
                                partnerDeviceId = p2pPreferences.getPartnerUserId(),
                                partnerAllowsEditData = p2pPreferences.isPartnerAllowsEditData()
                            )
                        ) {
                            onError("Partner has disabled editing shared budgets")
                            return@launch
                        }
                        budgetRepository.updateBudget(
                            existingBudget.copy(
                                name = name,
                                amount = state.amount,
                                year = state.startDate.year,
                                month = state.startDate.monthValue,
                                startDate = state.startDate,
                                endDate = state.endDate,
                                periodType = state.periodType,
                                trackType = state.trackType,
                                budgetType = state.budgetType,
                                accountIds = state.accountIds,
                                color = state.color,
                                currency = state.currency,
                                scopeMode = state.scopeMode,
                                netReimbursements = state.netReimbursements,
                                updatedAt = LocalDateTime.now()
                            )
                        )
                        budgetRepository.replaceCategoryLimits(state.budgetId, limitPairs)
                        budgetRepository.replaceBudgetScope(
                            budgetId = state.budgetId,
                            scopeMode = state.scopeMode,
                            netReimbursements = state.netReimbursements,
                            categories = state.scopeCategories.map { it to "" },
                            tagIds = state.scopeEventTagIds + state.scopePersonTagIds
                        )
                    } else {
                        onError("Budget no longer exists")
                        return@launch
                    }
                } else {
                    // Create new budget
                    val budget = BudgetEntity(
                        name = name,
                        amount = state.amount,
                        year = state.startDate.year,
                        month = state.startDate.monthValue,
                        startDate = state.startDate,
                        endDate = state.endDate,
                        periodType = state.periodType,
                        trackType = state.trackType,
                        budgetType = state.budgetType,
                        accountIds = state.accountIds,
                        color = state.color,
                        currency = state.currency,
                        scopeMode = state.scopeMode,
                        netReimbursements = state.netReimbursements
                    )
                    
                    val budgetId = budgetRepository.insertBudget(budget)
                    budgetRepository.replaceCategoryLimits(budgetId, limitPairs)
                    budgetRepository.replaceBudgetScope(
                        budgetId = budgetId,
                        scopeMode = state.scopeMode,
                        netReimbursements = state.netReimbursements,
                        categories = state.scopeCategories.map { it to "" },
                        tagIds = state.scopeEventTagIds + state.scopePersonTagIds
                    )
                }
                
                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Failed to save budget")
            }
        }
    }

    fun deleteBudget(budgetId: Long, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val existingBudget = budgetRepository.getBudgetById(budgetId)
                if (existingBudget != null && !com.reddy.vittify.data.sync.model.canDeleteOwnerRecord(
                        recordOwnerId = existingBudget.ownerId,
                        myDeviceId = p2pPreferences.getDeviceId(),
                        partnerDeviceId = p2pPreferences.getPartnerUserId(),
                        partnerAllowsDeleteData = p2pPreferences.isPartnerAllowsDeleteData()
                    )
                ) {
                    onError("Partner has disabled deleting shared budgets")
                    return@launch
                }
                budgetRepository.deleteBudget(budgetId)
                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Failed to delete budget")
            }
        }
    }

    fun clearEditState() {
        editInitJob?.cancel()
        editInitJob = null
        _editBudgetState.value = EditBudgetState()
    }
}
