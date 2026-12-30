package com.reddy.vittify.presentation.ui.features.transactions

import android.content.Context
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.R
import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.CategoryRepository
import com.reddy.vittify.data.repository.CurrencyRepository
import com.reddy.vittify.data.repository.SubcategoryRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.ViewMode
import com.reddy.vittify.data.sync.model.CoupleViewState
import com.reddy.vittify.data.sync.model.coupleViewState
import com.reddy.vittify.data.sync.model.filterByViewMode
import com.reddy.vittify.presentation.common.TimePeriod
import com.reddy.vittify.presentation.common.TransactionTypeFilter
import com.reddy.vittify.presentation.common.getDateRangeForPeriod
import com.reddy.vittify.presentation.common.mappers.mapTransactionToRowModel
import com.reddy.vittify.presentation.ui.components.financial.VittifyStatItem
import com.reddy.vittify.presentation.ui.components.foundation.VittifyListGroup
import com.reddy.vittify.presentation.ui.components.foundation.VittifyListState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URLDecoder
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    categoryRepository: CategoryRepository,
    subcategoryRepository: SubcategoryRepository,
    private val accountBalanceRepository: AccountBalanceRepository,
    currencyRepository: CurrencyRepository,
    private val currencyConversionService: CurrencyConversionService,
    private val p2pPreferences: P2pSyncPreferencesRepository,
    private val tagRepository: com.reddy.vittify.data.repository.TagRepository,
    private val savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private data class AttributeFilters(
        val category: Set<String>,
        val subcategory: Set<String>,
        val amountRange: Pair<BigDecimal, BigDecimal>?,
        val accounts: Set<String>,
        val currencies: Set<String>,
        val peopleTagIds: Set<Long>,
        val eventTagIds: Set<Long>
    )

    private data class FilterCriteria(
        val query: String,
        val period: TimePeriod,
        val customRange: Pair<LocalDate, LocalDate>?,
        val category: Set<String>,
        val subcategory: Set<String>,
        val amountRange: Pair<BigDecimal, BigDecimal>?,
        val accounts: Set<String>,
        val currencies: Set<String>,
        val typeFilter: Set<TransactionTypeFilter>,
        val sortOption: SortOption,
        val peopleTagIds: Set<Long> = emptySet(),
        val eventTagIds: Set<Long> = emptySet()
    )

    private data class ComputedTransactionsSnapshot(
        val transactions: List<TransactionEntity>,
        val listGroups: ImmutableList<VittifyListGroup<DateGroup, Long, TransactionListRow>>,
        val totals: FilteredTotals,
        val totalsStats: ImmutableList<VittifyStatItem>,
        val convertedAmounts: Map<Long, BigDecimal>,
        val splitTransactionIds: Set<Long>
    )

    private val incomeLabel by lazy { context.getString(R.string.income) }
    private val expensesLabel by lazy { context.getString(R.string.expense) }
    private val netLabel by lazy { context.getString(R.string.net_worth) }
    private val todayLabel by lazy { context.getString(DateGroup.TODAY.labelRes) }
    private val yesterdayLabel by lazy { context.getString(DateGroup.YESTERDAY.labelRes) }
    private val thisWeekLabel by lazy { context.getString(DateGroup.THIS_WEEK.labelRes) }
    private val earlierLabel by lazy { context.getString(DateGroup.EARLIER.labelRes) }

    companion object {
        const val NO_ACCOUNT_FILTER = "NO_ACCOUNT"
    }

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedPeriod = MutableStateFlow(TimePeriod.THIS_MONTH)
    val selectedPeriod: StateFlow<TimePeriod> = _selectedPeriod.asStateFlow()

    private val _categoryFilter = MutableStateFlow<Set<String>>(emptySet())
    val categoryFilter: StateFlow<Set<String>> = _categoryFilter.asStateFlow()

    private val _subcategoryFilter = MutableStateFlow<Set<String>>(emptySet())
    val subcategoryFilter: StateFlow<Set<String>> = _subcategoryFilter.asStateFlow()

    private val _amountRangeFilter = MutableStateFlow<Pair<BigDecimal, BigDecimal>?>(null)
    val amountRangeFilter: StateFlow<Pair<BigDecimal, BigDecimal>?> = _amountRangeFilter.asStateFlow()

    private val _accountsFilter = MutableStateFlow<Set<String>>(emptySet())
    val accountsFilter: StateFlow<Set<String>> = _accountsFilter.asStateFlow()

    private val _currenciesFilter = MutableStateFlow<Set<String>>(emptySet())
    val currenciesFilter: StateFlow<Set<String>> = _currenciesFilter.asStateFlow()

    private val _peopleTagFilter = MutableStateFlow<Set<Long>>(emptySet())
    val peopleTagFilter: StateFlow<Set<Long>> = _peopleTagFilter.asStateFlow()

    private val _eventTagFilter = MutableStateFlow<Set<Long>>(emptySet())
    val eventTagFilter: StateFlow<Set<Long>> = _eventTagFilter.asStateFlow()

    val allTags: StateFlow<List<com.reddy.vittify.data.database.entity.TagEntity>> = combine(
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
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _transactionTypeFilter = MutableStateFlow<Set<TransactionTypeFilter>>(emptySet())
    val transactionTypeFilter: StateFlow<Set<TransactionTypeFilter>> = _transactionTypeFilter.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.DATE_NEWEST)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    val baseCurrency: StateFlow<String> = currencyRepository.effectiveBaseCurrencyCode
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = "INR"
        )

    private val _customDateRangeEpochDays =
        savedStateHandle.getStateFlow<Pair<Long, Long>?>("customDateRange", null)

    val customDateRange: StateFlow<Pair<LocalDate, LocalDate>?> = _customDateRangeEpochDays
        .map { epochDays ->
            epochDays?.let { (startEpochDay, endEpochDay) ->
                LocalDate.ofEpochDay(startEpochDay) to LocalDate.ofEpochDay(endEpochDay)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )

    private val _uiState = MutableStateFlow(
        TransactionsUiState(
            isCoupleTrackingEnabled = p2pPreferences.isCoupleTrackingEnabled(),
            activeViewMode = p2pPreferences.getActiveViewMode(),
            partnerName = p2pPreferences.getPartnerName(),
            myDeviceId = p2pPreferences.getDeviceId()
        )
    )
    val uiState: StateFlow<TransactionsUiState> = _uiState.asStateFlow()

    private val _canLoadData = MutableStateFlow(false)

    val activeFilterCount: StateFlow<Int> = combine(
        listOf(
            _transactionTypeFilter,
            _categoryFilter,
            _subcategoryFilter,
            _amountRangeFilter,
            _accountsFilter,
            _currenciesFilter,
            _peopleTagFilter,
            _eventTagFilter
        )
    ) { filters ->
        @Suppress("UNCHECKED_CAST")
        val typeEmpty = (filters[0] as Set<*>).isEmpty()
        @Suppress("UNCHECKED_CAST")
        val catEmpty = (filters[1] as Set<*>).isEmpty()
        @Suppress("UNCHECKED_CAST")
        val subEmpty = (filters[2] as Set<*>).isEmpty()
        val amountNull = filters[3] == null
        @Suppress("UNCHECKED_CAST")
        val accEmpty = (filters[4] as Set<*>).isEmpty()
        @Suppress("UNCHECKED_CAST")
        val curEmpty = (filters[5] as Set<*>).isEmpty()
        @Suppress("UNCHECKED_CAST")
        val peopleEmpty = (filters[6] as Set<*>).isEmpty()
        @Suppress("UNCHECKED_CAST")
        val tagsEmpty = (filters[7] as Set<*>).isEmpty()
        listOf(!typeEmpty, !catEmpty, !subEmpty, !amountNull, !accEmpty, !curEmpty, !peopleEmpty, !tagsEmpty).count { it }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0
    )

    val availableCurrencies: StateFlow<List<String>> = combine(
        selectedPeriod,
        customDateRange,
        accountBalanceRepository.getAllLatestBalances(),
        transactionRepository.getAllTransactions(),
        p2pPreferences.coupleViewState
    ) { period, customRange, accounts, transactions, coupleState ->
        val myDeviceId = p2pPreferences.getDeviceId()
        val partnerId = coupleState.partnerDeviceId
        val accountOwnerMap = accounts.associate { it.id to it.ownerId }
        val unambiguousLast4OwnerMap = accounts
            .filter { it.accountLast4.isNotBlank() && it.ownerId.isNotBlank() }
            .groupBy { it.accountLast4 }
            .mapValues { (_, list) -> list.map { it.ownerId }.distinct() }
            .filter { (_, owners) -> owners.size == 1 }
            .mapValues { (_, owners) -> owners.first() }

        val visibleAccounts = accounts.filterByViewMode(
            coupleState.viewMode,
            coupleState.coupleEnabled,
            myDeviceId,
            partnerId
        ) { it.ownerId }

        val dateRange = when {
            period == TimePeriod.ALL -> null
            period == TimePeriod.CUSTOM && customRange != null ->
                customRange.first.atStartOfDay() to customRange.second.atTime(23, 59, 59)
            else -> getDateRangeForPeriod(period)?.let { (s, e) -> s.atStartOfDay() to e.atTime(23, 59, 59) }
        }
        val visibleTxCurrencies = transactions
            .asSequence()
            .filter { tx ->
                dateRange == null || (!tx.dateTime.isBefore(dateRange.first) && !tx.dateTime.isAfter(dateRange.second))
            }
            .filter { tx ->
                val owner = com.reddy.vittify.data.sync.model.resolveRecordOwnerId(
                    recordOwnerId = tx.ownerId,
                    accountId = tx.accountId ?: tx.fromAccountId,
                    accountLast4 = tx.fromAccount,
                    accountOwnerById = accountOwnerMap,
                    unambiguousLast4Owner = unambiguousLast4OwnerMap,
                    fallbackOwnerId = myDeviceId
                )
                if (!coupleState.coupleEnabled) {
                    com.reddy.vittify.data.sync.model.isLocalOwnerRecord(owner, myDeviceId, partnerId)
                } else {
                    when (coupleState.viewMode) {
                        ViewMode.PERSONAL -> com.reddy.vittify.data.sync.model.isLocalOwnerRecord(owner, myDeviceId, partnerId)
                        ViewMode.PARTNER -> com.reddy.vittify.data.sync.model.isPartnerOwnerRecord(owner, myDeviceId, partnerId)
                        ViewMode.COMBINED -> true
                    }
                }
            }
            .map { it.currency }
            .distinct()
            .toList()

        (visibleTxCurrencies + visibleAccounts.map { it.currency })
            .distinct()
            .sortedWith { a, b ->
                when {
                    a == "INR" -> -1
                    b == "INR" -> 1
                    else -> a.compareTo(b)
                }
            }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val filteredTotals: StateFlow<FilteredTotals> = _uiState.map { it.totals }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = FilteredTotals()
        )

    private val _deletedTransaction = MutableStateFlow<TransactionEntity?>(null)
    val deletedTransaction: StateFlow<TransactionEntity?> = _deletedTransaction.asStateFlow()

    private val _listState = MutableStateFlow(VittifyListState<Long>())
    val listState: StateFlow<VittifyListState<Long>> = _listState.asStateFlow()

    private val _deletedTransactions = MutableStateFlow<List<TransactionEntity>?>(null)
    val deletedTransactions: StateFlow<List<TransactionEntity>?> = _deletedTransactions.asStateFlow()

    private var hasAppliedInitialFilters = false

    val categories: StateFlow<Map<String, CategoryEntity>> = categoryRepository.getAllCategories()
        .distinctUntilChanged()
        .map { list -> list.associateBy { it.name } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val subcategories: StateFlow<Map<String, SubcategoryEntity>> = subcategoryRepository.getAllSubcategories()
        .distinctUntilChanged()
        .map { list -> list.associateBy { it.name } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val accountsMap: StateFlow<Map<String, AccountBalanceEntity>> = accountBalanceRepository.getAllLatestBalances()
        .distinctUntilChanged()
        .map { list -> list.associateBy { it.id } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val maxTransactionAmount: StateFlow<Float> = combine(
        transactionRepository.getAllTransactions().distinctUntilChanged(),
        accountBalanceRepository.getAllLatestBalances().distinctUntilChanged(),
        p2pPreferences.coupleViewState
    ) { transactions, accounts, coupleState ->
        val myDeviceId = p2pPreferences.getDeviceId()
        val accountOwnerMap = accounts.associate { it.id to it.ownerId }
        val unambiguousLast4OwnerMap = accounts
            .filter { it.accountLast4.isNotBlank() && it.ownerId.isNotBlank() }
            .groupBy { it.accountLast4 }
            .mapValues { (_, list) -> list.map { it.ownerId }.distinct() }
            .filter { (_, owners) -> owners.size == 1 }
            .mapValues { (_, owners) -> owners.first() }
        transactions.filterByViewMode(
            coupleState.viewMode,
            coupleState.coupleEnabled,
            myDeviceId,
            coupleState.partnerDeviceId
        ) { tx ->
            com.reddy.vittify.data.sync.model.resolveRecordOwnerId(
                recordOwnerId = tx.ownerId,
                accountId = tx.accountId ?: tx.fromAccountId,
                accountLast4 = tx.fromAccount,
                accountOwnerById = accountOwnerMap,
                unambiguousLast4Owner = unambiguousLast4OwnerMap,
                fallbackOwnerId = myDeviceId
            )
        }.maxOfOrNull { tx -> tx.amount }?.toFloat() ?: 0f
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0f)

    private val filterCriteriaFlow: Flow<FilterCriteria> = combine(
        searchQuery
            .debounce { query -> if (query.isBlank()) 0L else 250L }
            .distinctUntilChanged(),
        combine(selectedPeriod, customDateRange) { period, customRange -> period to customRange },
        combine(
            categoryFilter,
            subcategoryFilter,
            amountRangeFilter,
            accountsFilter,
            combine(currenciesFilter, peopleTagFilter, eventTagFilter) { c, p, t -> Triple(c, p, t) }
        ) { category, subcategory, amountRange, accounts, (currencies, peopleIds, eventIds) ->
            AttributeFilters(category, subcategory, amountRange, accounts, currencies, peopleIds, eventIds)
        },
        transactionTypeFilter,
        sortOption
    ) { query, (period, customRange), attr, typeFilter, sort ->
        FilterCriteria(
            query = query,
            period = period,
            customRange = customRange,
            category = attr.category,
            subcategory = attr.subcategory,
            amountRange = attr.amountRange,
            accounts = attr.accounts,
            currencies = attr.currencies,
            typeFilter = typeFilter,
            sortOption = sort,
            peopleTagIds = attr.peopleTagIds,
            eventTagIds = attr.eventTagIds
        )
    }
        .debounce(16)
        .distinctUntilChanged()

    init {
        combine(
            p2pPreferences.coupleTrackingEnabledFlow,
            p2pPreferences.activeViewModeFlow,
            p2pPreferences.partnerNameFlow
        ) { enabled, viewMode, partnerName ->
            Triple(enabled, viewMode, partnerName)
        }
            .onEach { (enabled, viewMode, partnerName) ->
                _uiState.update {
                    it.copy(
                        isCoupleTrackingEnabled = enabled,
                        activeViewMode = viewMode,
                        partnerName = partnerName,
                        myDeviceId = p2pPreferences.getDeviceId()
                    )
                }
            }
            .launchIn(viewModelScope)

        _canLoadData
            .filter { it }
            .flatMapLatest { filterCriteriaFlow }
            .flatMapLatest { criteria ->
                val sourceTransactionsFlow = getPeriodTransactionsFlow(criteria.period, criteria.customRange)
                val prefsFlow = combine(
                    baseCurrency,
                    currencyConversionService.rateChangeTrigger,
                    p2pPreferences.coupleViewState
                ) { base, _, coupleState -> base to coupleState }

                combine(
                    sourceTransactionsFlow,
                    categories,
                    subcategories,
                    accountsMap,
                    combine(prefsFlow, tagRepository.observeTagMaps()) { p, tm -> p to tm }
                ) { sourceTransactions, categoriesMap, subcategoriesMap, accMap, (prefPair, tagMaps) ->
                    Triple(
                        sourceTransactions,
                        Triple(categoriesMap, subcategoriesMap, accMap),
                        Triple(prefPair.first, prefPair.second, tagMaps)
                    )
                }.mapLatest { (sourceTransactions, maps, config) ->
                    val (categoriesMap, subcategoriesMap, accMap) = maps
                    val (baseCurrencyCode, coupleState, tagMaps) = config
                    computeTransactionsSnapshot(
                        sourceTransactions = sourceTransactions,
                        criteria = criteria,
                        categoriesMap = categoriesMap,
                        subcategoriesMap = subcategoriesMap,
                        accountsMap = accMap,
                        baseCurrencyCode = baseCurrencyCode,
                        coupleState = coupleState,
                        tagMaps = tagMaps
                    )
                }
            }
            .flowOn(Dispatchers.Default)
            .conflate()
            .onEach { snapshot ->
                _uiState.update {
                    it.copy(
                        transactions = snapshot.transactions,
                        listGroups = snapshot.listGroups,
                        totals = snapshot.totals,
                        totalsStats = snapshot.totalsStats,
                        convertedAmounts = snapshot.convertedAmounts,
                        splitTransactionIds = snapshot.splitTransactionIds,
                        isLoading = false
                    )
                }
            }
            .launchIn(viewModelScope)
    }

    fun startLoading() {
        if (!_canLoadData.value) {
            _canLoadData.value = true
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectPeriod(period: TimePeriod) {
        if (_selectedPeriod.value == period) return
        _uiState.update { it.copy(isLoading = true) }
        _selectedPeriod.value = period
    }

    fun setCategoryFilter(category: String) {
        val current = _categoryFilter.value
        val updated = if (current.contains(category)) current - category else current + category
        _categoryFilter.value = updated
        pruneOrphanedSubcategories(updated)
    }

    fun clearCategoryFilter() {
        _categoryFilter.value = emptySet()
        _subcategoryFilter.value = emptySet()
    }

    private fun pruneOrphanedSubcategories(selectedCategories: Set<String>) {
        if (selectedCategories.isEmpty()) {
            _subcategoryFilter.value = emptySet()
            return
        }
        val categoriesMap = categories.value
        val subcategoriesMap = subcategories.value
        if (categoriesMap.isEmpty() || subcategoriesMap.isEmpty()) return

        val allowedCategoryIds = selectedCategories.mapNotNull { categoriesMap[it]?.id }.toSet()
        val allowedSubcategories = subcategoriesMap.values
            .filter { it.categoryId in allowedCategoryIds }
            .map { it.name }
            .toSet()

        _subcategoryFilter.update { current ->
            current.filter { it in allowedSubcategories }.toSet()
        }
    }

    fun setSubcategoryFilter(subcategory: String?) {
        if (subcategory == null) {
            _subcategoryFilter.value = emptySet()
            return
        }
        val current = _subcategoryFilter.value
        _subcategoryFilter.value = if (current.contains(subcategory)) current - subcategory else current + subcategory
    }

    fun toggleAccountFilter(accountKey: String) {
        val current = _accountsFilter.value
        _accountsFilter.value = if (current.contains(accountKey)) current - accountKey else current + accountKey
    }

    fun clearAccountFilter() {
        _accountsFilter.value = emptySet()
    }

    fun toggleCurrencyFilter(currencyCode: String) {
        val current = _currenciesFilter.value
        _currenciesFilter.value = if (current.contains(currencyCode)) current - currencyCode else current + currencyCode
    }

    fun clearCurrencyFilter() {
        _currenciesFilter.value = emptySet()
    }

    fun setAmountRangeFilter(min: BigDecimal, max: BigDecimal) {
        _amountRangeFilter.value = Pair(min, max)
    }

    fun clearAmountRangeFilter() {
        _amountRangeFilter.value = null
    }

    fun clearExtendedFilters() {
        _subcategoryFilter.value = emptySet()
        _amountRangeFilter.value = null
        _accountsFilter.value = emptySet()
        _currenciesFilter.value = emptySet()
        _peopleTagFilter.value = emptySet()
        _eventTagFilter.value = emptySet()
    }

    fun togglePeopleTagFilter(tagId: Long) {
        _peopleTagFilter.update { cur -> if (tagId in cur) cur - tagId else cur + tagId }
    }

    fun clearPeopleTagFilter() {
        _peopleTagFilter.value = emptySet()
    }

    fun toggleEventTagFilter(tagId: Long) {
        _eventTagFilter.update { cur -> if (tagId in cur) cur - tagId else cur + tagId }
    }

    fun clearEventTagFilter() {
        _eventTagFilter.value = emptySet()
    }

    fun setTransactionTypeFilter(filter: TransactionTypeFilter) {
        if (filter == TransactionTypeFilter.ALL) {
            _transactionTypeFilter.value = emptySet()
            return
        }
        val current = _transactionTypeFilter.value
        _transactionTypeFilter.value = if (current.contains(filter)) current - filter else current + filter
    }

    fun setSortOption(option: SortOption) {
        _sortOption.value = option
    }

    fun setCustomDateRange(startDate: LocalDate, endDate: LocalDate) {
        require(startDate <= endDate) {
            "Start date ($startDate) must be before or equal to end date ($endDate)"
        }
        val newRange = startDate.toEpochDay() to endDate.toEpochDay()
        val prevRange = _customDateRangeEpochDays.value
        val prevPeriod = _selectedPeriod.value
        if (prevPeriod != TimePeriod.CUSTOM || prevRange != newRange) {
            _uiState.update { it.copy(isLoading = true) }
        }
        savedStateHandle["customDateRange"] = newRange
        _selectedPeriod.value = TimePeriod.CUSTOM
    }

    fun clearCustomDateRange() {
        savedStateHandle["customDateRange"] = null
        if (_selectedPeriod.value == TimePeriod.CUSTOM) {
            _selectedPeriod.value = TimePeriod.THIS_MONTH
        }
    }

    fun deleteTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            if (!com.reddy.vittify.data.sync.model.canDeleteOwnerRecord(
                    recordOwnerId = transaction.ownerId,
                    myDeviceId = p2pPreferences.getDeviceId(),
                    partnerDeviceId = p2pPreferences.getPartnerUserId(),
                    partnerAllowsDeleteData = p2pPreferences.isPartnerAllowsDeleteData()
                )
            ) {
                com.reddy.vittify.presentation.ui.util.ToastManager.show(
                    "Partner has disabled deleting shared transactions",
                    com.reddy.vittify.presentation.ui.util.ToastType.WARNING
                )
                return@launch
            }
            _deletedTransaction.value = transaction
            transactionRepository.deleteTransaction(transaction, hardDelete = false)
        }
    }

    fun hardDeleteTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            if (!com.reddy.vittify.data.sync.model.canDeleteOwnerRecord(
                    recordOwnerId = transaction.ownerId,
                    myDeviceId = p2pPreferences.getDeviceId(),
                    partnerDeviceId = p2pPreferences.getPartnerUserId(),
                    partnerAllowsDeleteData = p2pPreferences.isPartnerAllowsDeleteData()
                )
            ) {
                com.reddy.vittify.presentation.ui.util.ToastManager.show(
                    "Partner has disabled deleting shared transactions",
                    com.reddy.vittify.presentation.ui.util.ToastType.WARNING
                )
                return@launch
            }
            transactionRepository.deleteTransaction(transaction, hardDelete = true)
        }
    }

    fun duplicateTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            try {
                transactionRepository.duplicateTransaction(transaction)
            } catch (e: Exception) {
                Log.e("TransactionsViewModel", "Failed to duplicate transaction", e)
            }
        }
    }

    fun undoDeleteTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            transactionRepository.undoDeleteTransaction(transaction)
        }
    }

    fun clearDeletedTransaction() {
        _deletedTransaction.value = null
    }

    fun updateListState(next: VittifyListState<Long>) {
        _listState.value = next
    }

    fun deleteSelectedTransactions() {
        viewModelScope.launch {
            val selectedIds = _listState.value.selectedKeys
            if (selectedIds.isEmpty()) return@launch

            val myId = p2pPreferences.getDeviceId()
            val partnerId = p2pPreferences.getPartnerUserId()
            val allowPartnerDelete = p2pPreferences.isPartnerAllowsDeleteData()
            val selectedTxns = _uiState.value.transactions.filter { it.id in selectedIds }
            val transactionsToDelete = selectedTxns.filter {
                com.reddy.vittify.data.sync.model.canDeleteOwnerRecord(
                    recordOwnerId = it.ownerId,
                    myDeviceId = myId,
                    partnerDeviceId = partnerId,
                    partnerAllowsDeleteData = allowPartnerDelete
                )
            }
            if (transactionsToDelete.isEmpty()) {
                com.reddy.vittify.presentation.ui.util.ToastManager.show(
                    "Partner has disabled deleting shared transactions",
                    com.reddy.vittify.presentation.ui.util.ToastType.WARNING
                )
                _listState.update { it.exitSelection() }
                return@launch
            }
            if (transactionsToDelete.size < selectedTxns.size) {
                com.reddy.vittify.presentation.ui.util.ToastManager.show(
                    "Skipped read-only partner transactions",
                    com.reddy.vittify.presentation.ui.util.ToastType.INFO
                )
            }
            _deletedTransactions.value = transactionsToDelete
            transactionRepository.deleteTransactions(transactionsToDelete)

            _listState.update { it.exitSelection() }
        }
    }

    fun undoDeleteTransactions(transactions: List<TransactionEntity>) {
        viewModelScope.launch {
            transactionRepository.undoDeleteTransactions(transactions)
        }
    }

    fun clearDeletedTransactions() {
        _deletedTransactions.value = null
    }

    private fun filterStateSignature(): List<Any?> = listOf(
        _searchQuery.value,
        _selectedPeriod.value,
        _customDateRangeEpochDays.value,
        _categoryFilter.value,
        _subcategoryFilter.value,
        _amountRangeFilter.value,
        _accountsFilter.value,
        _currenciesFilter.value,
        _transactionTypeFilter.value,
        _sortOption.value
    )

    private inline fun runWithFilterChangeLoading(block: () -> Unit) {
        val before = filterStateSignature()
        block()
        if (filterStateSignature() != before) {
            _uiState.update { it.copy(isLoading = true) }
        }
    }

    fun resetFilters() {
        hasAppliedInitialFilters = false
        runWithFilterChangeLoading {
            clearCategoryFilter()
            clearExtendedFilters()
            updateSearchQuery("")
            clearCustomDateRange()
            _selectedPeriod.value = TimePeriod.THIS_MONTH
            setTransactionTypeFilter(TransactionTypeFilter.ALL)
            setSortOption(SortOption.DATE_NEWEST)
        }
    }

    fun applyInitialFilters(
        category: String?,
        merchant: String?,
        period: String?,
        currency: String?,
        type: String?,
        tagId: Long? = null
    ) {
        if (!hasAppliedInitialFilters) {
            applyRouteFilters(category, merchant, period, currency, type, tagId)
            hasAppliedInitialFilters = true
        }
    }

    fun applyNavigationFilters(
        category: String?,
        merchant: String?,
        period: String?,
        currency: String?,
        type: String?,
        tagId: Long? = null
    ) {
        runWithFilterChangeLoading {
            applyRouteFilters(category, merchant, period, currency, type, tagId)
        }
    }

    private fun applyRouteFilters(
        category: String?,
        merchant: String?,
        period: String?,
        currency: String?,
        type: String?,
        tagId: Long? = null
    ) {
        clearCategoryFilter()
        clearExtendedFilters()
        updateSearchQuery("")
        clearCustomDateRange()
        setTransactionTypeFilter(TransactionTypeFilter.ALL)
        setSortOption(SortOption.DATE_NEWEST)

        category?.let {
            val decoded = decodeUrlParam(it)
            _categoryFilter.value = setOf(decoded)
        }

        merchant?.let {
            updateSearchQuery(decodeUrlParam(it))
        }

        val targetPeriod = when (period) {
            "THIS_MONTH" -> TimePeriod.THIS_MONTH
            "LAST_MONTH" -> TimePeriod.LAST_MONTH
            "CURRENT_FY" -> TimePeriod.CURRENT_FY
            "ALL" -> TimePeriod.ALL
            else -> TimePeriod.THIS_MONTH
        }
        _selectedPeriod.value = targetPeriod

        type?.let { typeName ->
            val mappedType = when (typeName) {
                "INCOME" -> TransactionTypeFilter.INCOME
                "EXPENSE" -> TransactionTypeFilter.EXPENSE
                "CREDIT" -> TransactionTypeFilter.CREDIT
                "TRANSFER" -> TransactionTypeFilter.TRANSFER
                "INVESTMENT" -> TransactionTypeFilter.INVESTMENT
                else -> TransactionTypeFilter.ALL
            }
            _transactionTypeFilter.value = if (mappedType == TransactionTypeFilter.ALL) {
                emptySet()
            } else {
                setOf(mappedType)
            }
        }

        currency?.takeIf { it.isNotBlank() }?.let {
            _currenciesFilter.value = setOf(it)
        }

        tagId?.let { id ->
            viewModelScope.launch {
                val tag = tagRepository.getTagById(id) ?: return@launch
                if (tag.type == com.reddy.vittify.data.database.entity.TagType.PERSON) {
                    _peopleTagFilter.value = setOf(id)
                } else {
                    _eventTagFilter.value = setOf(id)
                }
            }
        }
    }

    private fun decodeUrlParam(value: String): String {
        return if (value.contains("+") || value.contains("%")) {
            URLDecoder.decode(value, "UTF-8")
        } else {
            value
        }
    }

    private fun getPeriodTransactionsFlow(
        period: TimePeriod,
        customRange: Pair<LocalDate, LocalDate>?
    ): Flow<List<TransactionEntity>> {
        val dateRange = when (period) {
            TimePeriod.ALL -> null
            TimePeriod.CUSTOM -> customRange ?: run {
                Log.e(
                    "TransactionsViewModel",
                    "CUSTOM period selected but no date range set - falling back to THIS_MONTH"
                )
                _selectedPeriod.value = TimePeriod.THIS_MONTH
                getDateRangeForPeriod(TimePeriod.THIS_MONTH)
            }
            else -> getDateRangeForPeriod(period)
        }
        return if (dateRange != null) {
            transactionRepository.getTransactionsBetweenDates(dateRange.first, dateRange.second)
                .map { list -> list.filter { !it.transactionType.isBalanceMarker() } }
                .distinctUntilChanged()
        } else {
            transactionRepository.getAllTransactions().distinctUntilChanged()
        }
    }

    private suspend fun computeTransactionsSnapshot(
        sourceTransactions: List<TransactionEntity>,
        criteria: FilterCriteria,
        categoriesMap: Map<String, CategoryEntity>,
        subcategoriesMap: Map<String, SubcategoryEntity>,
        accountsMap: Map<String, AccountBalanceEntity>,
        baseCurrencyCode: String,
        coupleState: CoupleViewState,
        tagMaps: com.reddy.vittify.data.repository.TransactionTagMaps = com.reddy.vittify.data.repository.TransactionTagMaps()
    ): ComputedTransactionsSnapshot {
        val myDeviceId = p2pPreferences.getDeviceId()
        val accountOwnerMap = accountsMap.values.associate { it.id to it.ownerId }
        val unambiguousLast4OwnerMap = accountsMap.values
            .filter { it.accountLast4.isNotBlank() && it.ownerId.isNotBlank() }
            .groupBy { it.accountLast4 }
            .mapValues { (_, list) -> list.map { it.ownerId }.distinct() }
            .filter { (_, owners) -> owners.size == 1 }
            .mapValues { (_, owners) -> owners.first() }

        val viewModeFiltered = sourceTransactions.filterByViewMode(
            coupleState.viewMode,
            coupleState.coupleEnabled,
            myDeviceId,
            coupleState.partnerDeviceId
        ) { tx ->
            com.reddy.vittify.data.sync.model.resolveRecordOwnerId(
                recordOwnerId = tx.ownerId,
                accountId = tx.accountId ?: tx.fromAccountId,
                accountLast4 = tx.fromAccount,
                accountOwnerById = accountOwnerMap,
                unambiguousLast4Owner = unambiguousLast4OwnerMap,
                fallbackOwnerId = myDeviceId
            )
        }

        val query = criteria.query
        val hasQuery = query.isNotBlank()
        val cleanedNumericQuery = if (hasQuery) query.replace(",", "").replace(" ", "").trim() else ""
        val isNumericQuery = cleanedNumericQuery.isNotEmpty() && cleanedNumericQuery.all { it.isDigit() || it == '.' }

        val filtered = viewModeFiltered.filter { tx ->
            val matchesType = criteria.typeFilter.isEmpty() || criteria.typeFilter.any { filter ->
                when (filter) {
                    TransactionTypeFilter.ALL -> true
                    TransactionTypeFilter.INCOME -> tx.transactionType == TransactionType.INCOME
                    TransactionTypeFilter.EXPENSE -> tx.transactionType == TransactionType.EXPENSE
                    TransactionTypeFilter.CREDIT -> tx.transactionType == TransactionType.CREDIT
                    TransactionTypeFilter.TRANSFER -> tx.transactionType == TransactionType.TRANSFER
                    TransactionTypeFilter.INVESTMENT -> tx.transactionType == TransactionType.INVESTMENT
                }
            }
            if (!matchesType) return@filter false

            val matchesCategory = criteria.category.isEmpty() || criteria.category.contains(tx.category)
            if (!matchesCategory) return@filter false

            val matchesSubcat = criteria.subcategory.isEmpty() ||
                (tx.subcategory != null && criteria.subcategory.contains(tx.subcategory))
            if (!matchesSubcat) return@filter false

            val amountRange = criteria.amountRange
            val matchesAmount = amountRange == null || (tx.amount >= amountRange.first && tx.amount <= amountRange.second)
            if (!matchesAmount) return@filter false

            val matchesAccount = if (criteria.accounts.isEmpty()) {
                true
            } else {
                val isNoAccount =
                    (tx.accountId.isNullOrBlank() || (accountsMap.isNotEmpty() && !accountsMap.containsKey(tx.accountId))) &&
                        (tx.fromAccountId.isNullOrBlank() || (accountsMap.isNotEmpty() && !accountsMap.containsKey(tx.fromAccountId))) &&
                        (tx.toAccountId.isNullOrBlank() || (accountsMap.isNotEmpty() && !accountsMap.containsKey(tx.toAccountId)))
                val matchesNoAccount = criteria.accounts.contains(NO_ACCOUNT_FILTER) && isNoAccount
                val matchesSpecific = (tx.accountId != null && criteria.accounts.contains(tx.accountId)) ||
                    (tx.fromAccountId != null && criteria.accounts.contains(tx.fromAccountId)) ||
                    (tx.toAccountId != null && criteria.accounts.contains(tx.toAccountId))
                matchesNoAccount || matchesSpecific
            }
            if (!matchesAccount) return@filter false

            val matchesCurrency = criteria.currencies.isEmpty() || criteria.currencies.contains(tx.currency)
            if (!matchesCurrency) return@filter false

            val assignedTagIds = tagMaps.txTagIds[tx.id].orEmpty()
            val matchesPeople = criteria.peopleTagIds.isEmpty() || assignedTagIds.any { it in criteria.peopleTagIds }
            if (!matchesPeople) return@filter false

            val matchesTags = criteria.eventTagIds.isEmpty() || assignedTagIds.any { it in criteria.eventTagIds }
            if (!matchesTags) return@filter false

            if (!hasQuery) return@filter true

            val matchesMerchant = tx.merchantName.contains(query, ignoreCase = true)
            val matchesDescription = tx.description?.contains(query, ignoreCase = true) == true
            val matchesSmsBody = tx.smsBody?.contains(query, ignoreCase = true) == true
            val matchesTagNames = assignedTagIds.any { tid ->
                tagMaps.tagsById[tid]?.name?.contains(query, ignoreCase = true) == true
            }
            val matchesNumericAmount = isNumericQuery && try {
                tx.amount.toPlainString().replace(",", "").contains(cleanedNumericQuery)
            } catch (_: Exception) {
                false
            }
            matchesMerchant || matchesDescription || matchesSmsBody || matchesTagNames || matchesNumericAmount
        }

        val sorted = sortTransactions(filtered, criteria.sortOption)

        // Resolve exchange rates once per distinct foreign currency instead of once per transaction.
        val foreignCurrencies = sorted
            .asSequence()
            .map { it.currency }
            .distinct()
            .filter { !it.equals(baseCurrencyCode, ignoreCase = true) }
            .toList()
        val ratesByCurrency = foreignCurrencies.associateWith { currency ->
            currencyConversionService.getExchangeRate(currency, baseCurrencyCode)
        }
        val convertedAmounts = if (ratesByCurrency.isEmpty()) {
            emptyMap()
        } else {
            buildMap(sorted.size) {
                for (tx in sorted) {
                    if (!tx.currency.equals(baseCurrencyCode, ignoreCase = true)) {
                        val rate = ratesByCurrency[tx.currency]
                        val converted = if (rate != null) {
                            tx.amount.multiply(rate).setScale(2, RoundingMode.HALF_UP)
                        } else {
                            tx.amount
                        }
                        put(tx.id, converted)
                    }
                }
            }
        }

        val splitIds = transactionRepository.getSplitTransactionIds(sorted.map { it.id }).toSet()

        val hasTagFilter = criteria.peopleTagIds.isNotEmpty() || criteria.eventTagIds.isNotEmpty()
        val splitItemsByTxId = if (hasTagFilter && splitIds.isNotEmpty()) {
            transactionRepository.getItemsForTransactions(splitIds.toList()).groupBy { it.transactionId }
        } else {
            emptyMap()
        }
        val activeScopeFilter = if (hasTagFilter) {
            com.reddy.vittify.domain.model.ScopeFilter(
                scopeMode = com.reddy.vittify.data.database.entity.BudgetScopeMode.FILTERED,
                eventTagIds = criteria.eventTagIds,
                personTagIds = criteria.peopleTagIds
            )
        } else null

        var income = BigDecimal.ZERO
        var expenses = BigDecimal.ZERO
        var credit = BigDecimal.ZERO
        var ccCredit = BigDecimal.ZERO
        var nonCcCredit = BigDecimal.ZERO
        var transfer = BigDecimal.ZERO
        var investment = BigDecimal.ZERO
        for (tx in sorted) {
            val baseAmount = if (activeScopeFilter != null && tx.id in splitIds) {
                val items = splitItemsByTxId[tx.id].orEmpty()
                val rate = if (!tx.currency.equals(baseCurrencyCode, ignoreCase = true)) {
                    ratesByCurrency[tx.currency]
                } else null
                com.reddy.vittify.domain.model.ScopeMatcher.evaluateTransaction(
                    transaction = tx,
                    items = items,
                    txTagIds = tagMaps.txTagIds[tx.id].orEmpty(),
                    itemTagIds = tagMaps.itemTagIds,
                    filter = activeScopeFilter,
                    convertAmount = { amt ->
                        if (rate != null) amt.multiply(rate).setScale(2, RoundingMode.HALF_UP) else amt
                    }
                ).matchedAmount
            } else {
                convertedAmounts[tx.id] ?: tx.amount
            }
            when (tx.transactionType) {
                TransactionType.INCOME -> income += baseAmount
                TransactionType.EXPENSE -> expenses += baseAmount
                TransactionType.CREDIT -> {
                    credit += baseAmount
                    val explicitId = tx.accountId?.ifBlank { null } ?: tx.fromAccountId?.ifBlank { null }
                    val isCc = if (explicitId != null) {
                        accountsMap[explicitId]?.isCreditCard == true
                    } else {
                        val last4 = tx.fromAccount?.trim()?.takeIf { it.isNotEmpty() }
                        if (last4 != null) {
                            val matches = accountsMap.values.filter { it.accountLast4.equals(last4, ignoreCase = true) }
                            matches.isNotEmpty() && matches.all { it.isCreditCard }
                        } else false
                    }
                    if (isCc) ccCredit += baseAmount else nonCcCredit += baseAmount
                }
                TransactionType.TRANSFER -> transfer += baseAmount
                TransactionType.INVESTMENT -> investment += baseAmount
                else -> Unit
            }
        }
        val totals = FilteredTotals(
            income = income,
            expenses = expenses,
            credit = credit,
            transfer = transfer,
            investment = investment,
            netBalance = income + nonCcCredit - expenses - ccCredit - investment,
            transactionCount = sorted.size
        )
        val totalsStats = buildTransactionTotalsStats(
            totals = totals,
            baseCurrency = baseCurrencyCode,
            incomeLabel = incomeLabel,
            expensesLabel = expensesLabel,
            netLabel = netLabel
        )

        val partnerName = p2pPreferences.getPartnerName()
        fun toListRow(tx: TransactionEntity, showDate: Boolean) = TransactionListRow(
            transaction = tx,
            model = mapTransactionToRowModel(
                context = context,
                transaction = tx,
                categoriesMap = categoriesMap,
                subcategoriesMap = subcategoriesMap,
                accountsMap = accountsMap,
                convertedAmounts = convertedAmounts,
                splitTransactionIds = splitIds,
                baseCurrency = baseCurrencyCode,
                isCoupleTrackingEnabled = coupleState.coupleEnabled,
                activeViewMode = coupleState.viewMode,
                myUserId = myDeviceId,
                partnerName = partnerName,
                showDate = showDate
            )
        )

        val listGroups = when (criteria.sortOption) {
            SortOption.DATE_NEWEST, SortOption.DATE_OLDEST -> {
                val grouped = groupTransactionsByDate(sorted)
                val groupOrder = if (criteria.sortOption == SortOption.DATE_OLDEST) {
                    listOf(DateGroup.EARLIER, DateGroup.THIS_WEEK, DateGroup.YESTERDAY, DateGroup.TODAY)
                } else {
                    listOf(DateGroup.TODAY, DateGroup.YESTERDAY, DateGroup.THIS_WEEK, DateGroup.EARLIER)
                }
                groupOrder.mapNotNull { group ->
                    val groupTransactions = grouped[group]
                    if (groupTransactions.isNullOrEmpty()) {
                        null
                    } else {
                        val title = when (group) {
                            DateGroup.TODAY -> todayLabel
                            DateGroup.YESTERDAY -> yesterdayLabel
                            DateGroup.THIS_WEEK -> thisWeekLabel
                            DateGroup.EARLIER -> earlierLabel
                        }
                        val rows = groupTransactions.map { tx ->
                            toListRow(tx, showDate = group == DateGroup.EARLIER)
                        }.toImmutableList()
                        VittifyListGroup(
                            id = group,
                            title = title,
                            items = rows,
                            keyOf = { entry -> entry.transaction.id },
                            badgeText = rows.size.toString()
                        )
                    }
                }.toImmutableList()
            }
            SortOption.AMOUNT_HIGHEST,
            SortOption.AMOUNT_LOWEST,
            SortOption.MERCHANT_AZ,
            SortOption.MERCHANT_ZA -> {
                if (sorted.isEmpty()) {
                    persistentListOf()
                } else {
                    val rows = sorted.map { tx -> toListRow(tx, showDate = true) }.toImmutableList()
                    persistentListOf(
                        VittifyListGroup(
                            id = DateGroup.EARLIER,
                            title = "",
                            items = rows,
                            keyOf = { entry -> entry.transaction.id },
                            badgeText = rows.size.toString()
                        )
                    )
                }
            }
        }

        return ComputedTransactionsSnapshot(
            transactions = sorted,
            listGroups = listGroups,
            totals = totals,
            totalsStats = totalsStats,
            convertedAmounts = convertedAmounts,
            splitTransactionIds = splitIds
        )
    }

    private fun sortTransactions(
        transactions: List<TransactionEntity>,
        sortOption: SortOption
    ): List<TransactionEntity> = when (sortOption) {
        SortOption.DATE_NEWEST -> transactions.sortedByDescending { it.dateTime }
        SortOption.DATE_OLDEST -> transactions.sortedBy { it.dateTime }
        SortOption.AMOUNT_HIGHEST -> transactions.sortedByDescending { it.amount }
        SortOption.AMOUNT_LOWEST -> transactions.sortedBy { it.amount }
        SortOption.MERCHANT_AZ -> transactions.sortedBy { it.merchantName.lowercase() }
        SortOption.MERCHANT_ZA -> transactions.sortedByDescending { it.merchantName.lowercase() }
    }

    private fun groupTransactionsByDate(
        transactions: List<TransactionEntity>
    ): Map<DateGroup, List<TransactionEntity>> {
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)
        val weekStart = today.minusWeeks(1)

        return transactions.groupBy { transaction ->
            val transactionDate = transaction.dateTime.toLocalDate()
            when {
                transactionDate == today -> DateGroup.TODAY
                transactionDate == yesterday -> DateGroup.YESTERDAY
                transactionDate > weekStart -> DateGroup.THIS_WEEK
                else -> DateGroup.EARLIER
            }
        }
    }

    fun getReportUrl(transaction: TransactionEntity): String {
        val isLocal = com.reddy.vittify.data.sync.model.isLocalOwnerRecord(
            ownerId = transaction.ownerId,
            myDeviceId = p2pPreferences.getDeviceId(),
            partnerDeviceId = p2pPreferences.getPartnerUserId()
        )
        val smsBody = if (isLocal) {
            transaction.smsBody ?: "Transaction: ${transaction.merchantName} - ${transaction.amount}"
        } else {
            "[Partner transaction — raw SMS omitted for privacy]"
        }
        val sender = if (isLocal) transaction.smsSender ?: "Unknown Sender" else "[Redacted]"
        val bank = transaction.accountId?.let { accountsMap.value[it]?.bankName } ?: "Manual"

        val issueTitle = "[Parsing Issue] ${transaction.merchantName} - ${transaction.amount}"
        val issueBody = """
            ### Transaction Details
            - **Merchant:** ${transaction.merchantName}
            - **Amount:** ${transaction.amount} ${transaction.currency}
            - **Type:** ${transaction.transactionType}
            - **Bank:** $bank
            - **Sender:** $sender

            ### Original SMS
            ```
            $smsBody
            ```

            ### Expected Behavior
            _Describe what was wrong (e.g., wrong category, wrong date, etc.)_
        """.trimIndent()

        val encodedTitle = URLEncoder.encode(issueTitle, "UTF-8")
        val encodedBody = URLEncoder.encode(issueBody, "UTF-8")

        return "https://github.com/chappidiRushi/Vittify/issues/new?title=$encodedTitle&body=$encodedBody"
    }
}
