package com.reddy.vittify.presentation.ui.features.home

import android.content.Context
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.graphics.Color
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.reddy.vittify.R
import com.reddy.vittify.data.cloud.engine.CloudSyncEngine
import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.manager.InAppReviewManager
import com.reddy.vittify.data.manager.InAppUpdateManager
import com.reddy.vittify.data.nlp.NlpParsingMode
import com.reddy.vittify.data.nlp.NlpTransactionParser
import com.reddy.vittify.data.nlp.ParsedTransactionDraft
import com.reddy.vittify.data.preferences.HomeWidget
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.BudgetRepository
import com.reddy.vittify.data.repository.CategoryRepository
import com.reddy.vittify.data.repository.CurrencyRepository
import com.reddy.vittify.data.repository.PersonLedgerRepository
import com.reddy.vittify.data.repository.SubcategoryRepository
import com.reddy.vittify.data.repository.SubscriptionRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.repository.UnrecognizedSmsRepository
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.ViewMode
import com.reddy.vittify.data.sync.model.coupleViewState
import com.reddy.vittify.data.sync.model.filterByViewMode
import com.reddy.vittify.domain.model.BalanceCalculator
import com.reddy.vittify.presentation.ui.components.charts.VittifyChartPoint
import com.reddy.vittify.presentation.ui.util.ToastManager
import com.reddy.vittify.presentation.ui.util.ToastType
import com.reddy.vittify.utils.SubscriptionUtils
import com.reddy.vittify.widget.FinancialOverviewWidgetProvider
import com.reddy.vittify.worker.OptimizedSmsReaderWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import javax.inject.Inject

private val DEFAULT_HOME_SHORTCUTS = persistentSetOf(
    "PROFILE",
    "BACKUP_SYNC",
    "ACCOUNTS",
    "CATEGORIES",
    "BUDGETS",
    "RULES"
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val accountBalanceRepository: AccountBalanceRepository,
    private val nlpTransactionParser: NlpTransactionParser,
    private val currencyConversionService: CurrencyConversionService,
    private val currencyRepository: CurrencyRepository,
    private val inAppUpdateManager: InAppUpdateManager,
    private val inAppReviewManager: InAppReviewManager,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val unrecognizedSmsRepository: UnrecognizedSmsRepository,
    categoryRepository: CategoryRepository,
    subcategoryRepository: SubcategoryRepository,
    private val budgetRepository: BudgetRepository,
    private val personLedgerRepository: PersonLedgerRepository,
    private val cloudSyncEngine: CloudSyncEngine,
    private val p2pPreferences: P2pSyncPreferencesRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val sharedPrefs = context.getSharedPreferences("account_prefs", Context.MODE_PRIVATE)

    private val initialUserName = "User"
    private val initialCoupleEnabled = p2pPreferences.isCoupleTrackingEnabled()
    private val initialViewMode = p2pPreferences.getActiveViewMode()
    private val initialPartnerName = p2pPreferences.getPartnerName()
    private val initialDisplayName = resolveEffectiveDisplayName(
        isCoupleEnabled = initialCoupleEnabled,
        viewMode = initialViewMode,
        userName = initialUserName,
        partnerName = initialPartnerName
    )

    private val _uiState = MutableStateFlow(
        HomeUiState(
            isCoupleTrackingEnabled = initialCoupleEnabled,
            activeViewMode = initialViewMode,
            partnerName = initialPartnerName,
            myUserId = p2pPreferences.getDeviceId(),
            effectiveDisplayName = initialDisplayName,
            abbreviatedName = abbreviateName(initialDisplayName)
        )
    )
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _deletedTransaction = MutableStateFlow<TransactionEntity?>(null)
    val deletedTransaction: StateFlow<TransactionEntity?> = _deletedTransaction.asStateFlow()

    private val _homeWidgets = MutableStateFlow<ImmutableList<HomeWidgetUiModel>>(persistentListOf())
    val homeWidgets: StateFlow<ImmutableList<HomeWidgetUiModel>> = _homeWidgets.asStateFlow()

    private val _showEditWidgetsSheet = MutableStateFlow(false)
    val showEditWidgetsSheet: StateFlow<Boolean> = _showEditWidgetsSheet.asStateFlow()

    private val _showMoreBottomSheet = MutableStateFlow(false)
    val showMoreBottomSheet: StateFlow<Boolean> = _showMoreBottomSheet.asStateFlow()

    val categoriesMap = categoryRepository.getAllCategories()
        .distinctUntilChanged()
        .map { cats -> cats.associateBy { it.name }.toImmutableMap() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), persistentMapOf())

    val subcategoriesMap = subcategoryRepository.getAllSubcategories()
        .distinctUntilChanged()
        .map { subcats -> subcats.associateBy { it.name }.toImmutableMap() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), persistentMapOf())

    val accountsMap = accountBalanceRepository.getAllLatestBalances()
        .distinctUntilChanged()
        .map { accountList -> accountList.associateBy { it.id }.toImmutableMap() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), persistentMapOf())

    private var currentMonthBreakdownMap: Map<String, TransactionRepository.MonthlyBreakdown> = emptyMap()
    private var lastMonthBreakdownMap: Map<String, TransactionRepository.MonthlyBreakdown> = emptyMap()
    private var currentYearBreakdownMap: Map<String, TransactionRepository.MonthlyBreakdown> = emptyMap()

    private val baseCurrency = currencyRepository.effectiveBaseCurrencyCode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "INR")

    private val _selectedCurrency = MutableStateFlow<String?>(null)
    private val selectedCurrencyCombined = combine(baseCurrency, _selectedCurrency) { base, selected ->
        selected ?: base
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "INR")

    private var smsWorkObserverJob: Job? = null
    private var saveOrderJob: Job? = null

    init {
        loadHomeData()
        loadUserData()
        observeCoupleTracker()
    }

    private fun observeCoupleTracker() {
        viewModelScope.launch {
            combine<Any?, CoupleUiProjection>(
                p2pPreferences.coupleTrackingEnabledFlow,
                p2pPreferences.activeViewModeFlow,
                p2pPreferences.partnerNameFlow,
                p2pPreferences.partnerProfileImageUriFlow,
                p2pPreferences.partnerProfileBackgroundColorFlow,
                p2pPreferences.partnerOnlineFlow
            ) { values ->
                val enabled = values[0] as Boolean
                val viewMode = values[1] as ViewMode
                val partnerName = values[2] as String?
                val partnerAvatarStr = values[3] as String?
                val partnerAvatarBg = values[4] as Int?
                val isOnline = values[5] as Boolean
                CoupleUiProjection(enabled, viewMode, partnerName, partnerAvatarStr, partnerAvatarBg, isOnline)
            }.collectLatest { proj ->
                val myUserId = p2pPreferences.getDeviceId()
                _uiState.update { state ->
                    val displayName = resolveEffectiveDisplayName(
                        proj.enabled,
                        proj.viewMode,
                        state.userName,
                        proj.partnerName
                    )
                    state.copy(
                        isCoupleTrackingEnabled = proj.enabled,
                        activeViewMode = proj.viewMode,
                        partnerName = proj.partnerName,
                        partnerProfileImageUri = proj.partnerAvatarStr?.let { it.toUri() },
                        partnerProfileBackgroundColor = proj.partnerAvatarBg?.let(::Color) ?: Color.Transparent,
                        isPartnerOnline = proj.isOnline,
                        myUserId = myUserId,
                        effectiveDisplayName = displayName,
                        abbreviatedName = abbreviateName(displayName)
                    )
                }
            }
        }
    }

    private data class CoupleUiProjection(
        val enabled: Boolean,
        val viewMode: ViewMode,
        val partnerName: String?,
        val partnerAvatarStr: String?,
        val partnerAvatarBg: Int?,
        val isOnline: Boolean
    )

    fun setViewMode(mode: ViewMode) {
        p2pPreferences.setActiveViewMode(mode)
    }

    private fun loadUserData() {
        viewModelScope.launch {
            userPreferencesRepository.userPreferences
                .distinctUntilChanged()
                .collect { preferences ->
                    _uiState.update { state ->
                        val displayName = resolveEffectiveDisplayName(
                            isCoupleEnabled = state.isCoupleTrackingEnabled,
                            viewMode = state.activeViewMode,
                            userName = preferences.userName,
                            partnerName = state.partnerName
                        )
                        state.copy(
                            userName = preferences.userName,
                            profileImageUri = preferences.profileImageUri?.toUri(),
                            profileBackgroundColor = Color(preferences.profileBackgroundColor),
                            effectiveDisplayName = displayName,
                            abbreviatedName = abbreviateName(displayName)
                        )
                    }
                }
        }

        viewModelScope.launch {
            unrecognizedSmsRepository.getUnreportedCount()
                .distinctUntilChanged()
                .collect { count ->
                    _uiState.update { it.copy(unreadUpdatesCount = count) }
                }
        }

        viewModelScope.launch {
            combine(
                userPreferencesRepository.homeWidgetsOrder,
                userPreferencesRepository.hiddenHomeWidgets
            ) { order, hidden ->
                val orderedWidgets = order.map { widget ->
                    HomeWidgetUiModel(widget, !hidden.contains(widget))
                }.toMutableList()

                HomeWidget.entries
                    .filter { it !in order }
                    .sortedBy { it.defaultOrder }
                    .forEach { widget ->
                        val insertIndex = widget.defaultOrder.coerceIn(0, orderedWidgets.size)
                        orderedWidgets.add(insertIndex, HomeWidgetUiModel(widget, !hidden.contains(widget)))
                    }

                orderedWidgets.toImmutableList()
            }
                .distinctUntilChanged()
                .collect { widgets -> _homeWidgets.value = widgets }
        }

        viewModelScope.launch {
            _uiState
                .map { Triple(it.totalBalance, it.currentMonthIncome to it.currentMonthExpenses, it.upcomingSubscriptions.size) }
                .distinctUntilChanged()
                .conflate()
                .collectLatest {
                    FinancialOverviewWidgetProvider.requestUpdate(context)
                }
        }
    }

    private fun getOwnerFilter(
        viewMode: ViewMode,
        coupleEnabled: Boolean,
        accountsList: List<AccountBalanceEntity>,
        partnerDeviceId: String? = p2pPreferences.getPartnerUserId()
    ): ((TransactionEntity) -> Boolean) {
        val myDeviceId = p2pPreferences.getDeviceId()
        val accountOwnerMap = accountsList.associate { it.id to it.ownerId }
        val unambiguousLast4OwnerMap = accountsList
            .filter { it.accountLast4.isNotBlank() && it.ownerId.isNotBlank() }
            .groupBy { it.accountLast4 }
            .mapValues { (_, list) -> list.map { it.ownerId }.distinct() }
            .filter { (_, owners) -> owners.size == 1 }
            .mapValues { (_, owners) -> owners.first() }

        val effectiveMode = if (!coupleEnabled) ViewMode.PERSONAL else viewMode
        return { tx ->
            if (effectiveMode == ViewMode.COMBINED) {
                true
            } else {
                val owner = com.reddy.vittify.data.sync.model.resolveRecordOwnerId(
                    recordOwnerId = tx.ownerId,
                    accountId = tx.accountId ?: tx.fromAccountId,
                    accountLast4 = tx.fromAccount,
                    accountOwnerById = accountOwnerMap,
                    unambiguousLast4Owner = unambiguousLast4OwnerMap,
                    fallbackOwnerId = myDeviceId
                )
                when (effectiveMode) {
                    ViewMode.PERSONAL -> com.reddy.vittify.data.sync.model.isLocalOwnerRecord(owner, myDeviceId, partnerDeviceId)
                    ViewMode.PARTNER -> com.reddy.vittify.data.sync.model.isPartnerOwnerRecord(owner, myDeviceId, partnerDeviceId)
                    ViewMode.COMBINED -> true
                }
            }
        }
    }

    private fun filterTransactionsByViewMode(
        transactions: List<TransactionEntity>,
        viewMode: ViewMode,
        coupleEnabled: Boolean,
        accountsList: List<AccountBalanceEntity>
    ): List<TransactionEntity> {
        val filter = getOwnerFilter(viewMode, coupleEnabled, accountsList)
        return transactions.filter(filter)
    }

    private suspend fun filterAndPartitionBalances(
        allBalances: List<AccountBalanceEntity>,
        selectedCurrency: String,
        viewMode: ViewMode,
        coupleEnabled: Boolean,
        refreshRates: Boolean,
        partnerAllowsSeeBalances: Boolean = p2pPreferences.isPartnerAllowsSeeBalances()
    ): VisibleBalancesSnapshot {
        val myDeviceId = p2pPreferences.getDeviceId()
        val partnerId = p2pPreferences.getPartnerUserId()
        val effectiveMode = if (!coupleEnabled) ViewMode.PERSONAL else viewMode
        val viewModeFiltered = allBalances.filterByViewMode(
            viewMode = effectiveMode,
            coupleTrackingEnabled = coupleEnabled,
            myDeviceId = myDeviceId,
            partnerDeviceId = partnerId
        ) { it.ownerId }.filter { acc ->
            partnerAllowsSeeBalances || com.reddy.vittify.data.sync.model.isLocalOwnerRecord(acc.ownerId, myDeviceId, partnerId)
        }

        val hiddenAccounts = sharedPrefs.getStringSet("hidden_accounts", emptySet()) ?: emptySet()
        val visible = viewModeFiltered.filter { account ->
            !hiddenAccounts.contains(account.id) &&
                !hiddenAccounts.contains("${account.bankName}_${account.accountLast4}")
        }

        val regularAccounts = visible.filter { !it.isCreditCard && it.balance.compareTo(BigDecimal.ZERO) != 0 }
        val creditCards = visible.filter { it.isCreditCard }

        val accountCurrencies = (regularAccounts.map { it.currency } + creditCards.map { it.currency }).distinct()
        if (refreshRates && accountCurrencies.size > 1) {
            currencyConversionService.refreshExchangeRatesForAccount(accountCurrencies)
        }

        var assetBalance = BigDecimal.ZERO
        for (account in regularAccounts) {
            assetBalance = assetBalance.add(convertIfNeeded(account.balance, account.currency, selectedCurrency))
        }

        var liabilityBalance = BigDecimal.ZERO
        for (card in creditCards) {
            liabilityBalance = liabilityBalance.add(convertIfNeeded(card.balance, card.currency, selectedCurrency))
        }

        return VisibleBalancesSnapshot(
            regularAccounts = regularAccounts.toImmutableList(),
            creditCards = creditCards.toImmutableList(),
            totalBalance = assetBalance - liabilityBalance,
            accountCurrencies = accountCurrencies
        )
    }

    private suspend fun convertIfNeeded(amount: BigDecimal, from: String, to: String): BigDecimal =
        if (from == to) amount else currencyConversionService.convertAmount(amount, from, to)

    private fun observePeriodBreakdown(
        period: FinancialPeriod,
        source: (((TransactionEntity) -> Boolean)?) -> kotlinx.coroutines.flow.Flow<Map<String, TransactionRepository.MonthlyBreakdown>>
    ) {
        viewModelScope.launch {
            combine(
                combine(
                    p2pPreferences.coupleViewState,
                    accountBalanceRepository.getAllLatestBalances().distinctUntilChanged()
                ) { coupleState, accountsList ->
                    getOwnerFilter(
                        viewMode = coupleState.viewMode,
                        coupleEnabled = coupleState.coupleEnabled,
                        accountsList = accountsList,
                        partnerDeviceId = coupleState.partnerDeviceId
                    )
                },
                selectedCurrencyCombined,
                currencyConversionService.rateChangeTrigger,
                personLedgerRepository.getSettlementTransactionIds().distinctUntilChanged()
            ) { ownerFilter, selectedCurrency, _, settlementIds ->
                val settlementSet = settlementIds.toSet()
                val combinedFilter: (TransactionEntity) -> Boolean = { tx ->
                    tx.id !in settlementSet && ownerFilter(tx)
                }
                combinedFilter to selectedCurrency
            }
                .flatMapLatest { (filter, selectedCurrency) ->
                    source(filter)
                        .distinctUntilChanged()
                        .conflate()
                        .map { breakdown -> breakdown to selectedCurrency }
                }
                .conflate()
                .collectLatest { (breakdownByCurrency, selectedCurrency) ->
                    updateBreakdownForSelectedCurrency(breakdownByCurrency, period, selectedCurrency)
                }
        }
    }

    private fun loadHomeData() {
        viewModelScope.launch {
            baseCurrency.collect { mainAccountCurrency ->
                val prevCurrency = _uiState.value.selectedCurrency
                if (mainAccountCurrency != prevCurrency) {
                    _uiState.update {
                        it.copy(selectedCurrency = mainAccountCurrency, baseCurrency = mainAccountCurrency)
                    }
                    _selectedCurrency.value = mainAccountCurrency
                    val availableCurrencies = _uiState.value.availableCurrencies
                    if (availableCurrencies.isNotEmpty()) {
                        updateUIStateForCurrency(mainAccountCurrency, availableCurrencies)
                    }
                }
            }
        }

        observePeriodBreakdown(FinancialPeriod.CURRENT_MONTH) { transactionRepository.getCurrentMonthBreakdownByCurrency(it) }
        observePeriodBreakdown(FinancialPeriod.LAST_MONTH) { transactionRepository.getLastMonthBreakdownByCurrency(it) }
        observePeriodBreakdown(FinancialPeriod.CURRENT_YEAR) { transactionRepository.getCurrentYearBreakdownByCurrency(it) }

        viewModelScope.launch {
            combine(
                accountBalanceRepository.getAllLatestBalances().distinctUntilChanged(),
                selectedCurrencyCombined,
                currencyConversionService.rateChangeTrigger,
                p2pPreferences.coupleViewState,
                p2pPreferences.partnerAllowsSeeBalancesFlow
            ) { allBalances, selectedCurrency, _, coupleState, partnerAllowsSeeBalances ->
                val snapshot = filterAndPartitionBalances(
                    allBalances = allBalances,
                    selectedCurrency = selectedCurrency,
                    viewMode = coupleState.viewMode,
                    coupleEnabled = coupleState.coupleEnabled,
                    refreshRates = true,
                    partnerAllowsSeeBalances = partnerAllowsSeeBalances
                )
                Log.d("HomeViewModel", "Loaded ${snapshot.regularAccounts.size + snapshot.creditCards.size} account(s)")
                _uiState.update {
                    it.copy(
                        accountBalances = snapshot.regularAccounts,
                        creditCards = snapshot.creditCards,
                        totalBalance = snapshot.totalBalance,
                        selectedCurrency = selectedCurrency
                    )
                }
            }
                .distinctUntilChanged()
                .conflate()
                .collectLatest { }
        }

        viewModelScope.launch {
            val endOfHeatmap = LocalDate.now()
            val startOfHeatmap = endOfHeatmap.minusWeeks(26).with(DayOfWeek.MONDAY)

            combine(
                transactionRepository.getTransactionsBetweenDates(startOfHeatmap, endOfHeatmap).distinctUntilChanged(),
                p2pPreferences.activeViewModeFlow,
                p2pPreferences.coupleTrackingEnabledFlow,
                accountBalanceRepository.getAllLatestBalances().distinctUntilChanged()
            ) { allTransactions, viewMode, coupleEnabled, accountsList ->
                val filtered = filterTransactionsByViewMode(allTransactions, viewMode, coupleEnabled, accountsList)
                filtered.groupBy { it.dateTime.toLocalDate() }.mapValues { it.value.size }.toImmutableMap()
            }
                .distinctUntilChanged()
                .conflate()
                .collectLatest { heatmap ->
                    _uiState.update { it.copy(transactionHeatmap = heatmap) }
                }
        }

        viewModelScope.launch {
            combine(
                transactionRepository.getAllTransactions().distinctUntilChanged(),
                selectedCurrencyCombined,
                currencyConversionService.rateChangeTrigger,
                p2pPreferences.coupleViewState,
                accountBalanceRepository.getAllLatestBalances().distinctUntilChanged()
            ) { allTransactions, selectedCurrency, _, coupleState, accountsList ->
                val recent = filterTransactionsByViewMode(
                    allTransactions,
                    coupleState.viewMode,
                    coupleState.coupleEnabled,
                    accountsList
                )
                    .filter { !it.transactionType.isBalanceMarker() }
                    .sortedByDescending { it.dateTime }
                    .take(3)
                    .toImmutableList()

                val converted = recent
                    .filter { it.currency != selectedCurrency }
                    .associate { tx ->
                        tx.id to convertIfNeeded(tx.amount, tx.currency, selectedCurrency)
                    }.toImmutableMap()

                val splitIds = transactionRepository.getSplitTransactionIds(recent.map { it.id }).toImmutableSet()

                _uiState.update {
                    it.copy(
                        recentTransactions = recent,
                        convertedAmounts = converted,
                        splitTransactionIds = splitIds,
                        isLoading = false
                    )
                }
            }
                .distinctUntilChanged()
                .conflate()
                .collectLatest { }
        }

        viewModelScope.launch {
            combine(
                subscriptionRepository.getActiveSubscriptions().distinctUntilChanged(),
                selectedCurrencyCombined,
                p2pPreferences.coupleViewState,
                currencyConversionService.rateChangeTrigger
            ) { allSubscriptions, targetCurrency, coupleState, _ ->
                val myDeviceId = p2pPreferences.getDeviceId()
                val subscriptions = allSubscriptions.filterByViewMode(
                    coupleState.viewMode,
                    coupleState.coupleEnabled,
                    myDeviceId,
                    coupleState.partnerDeviceId
                ) { it.ownerId }.toImmutableList()

                val subscriptionCurrencies = subscriptions.map { it.currency }.distinct()
                if (subscriptionCurrencies.any { it != targetCurrency }) {
                    currencyConversionService.refreshExchangeRatesForAccount(subscriptionCurrencies + targetCurrency)
                }

                var totalAmount = BigDecimal.ZERO
                for (subscription in subscriptions) {
                    val converted = convertIfNeeded(subscription.amount, subscription.currency, targetCurrency)
                    totalAmount = totalAmount.add(
                        SubscriptionUtils.monthlyEquivalent(converted, subscription.billingCycle)
                    )
                }

                _uiState.update {
                    it.copy(
                        upcomingSubscriptions = subscriptions,
                        upcomingSubscriptionsTotal = totalAmount,
                        upcomingSubscriptionsCurrency = targetCurrency
                    )
                }
            }
                .distinctUntilChanged()
                .conflate()
                .collectLatest { }
        }

        viewModelScope.launch {
            @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
            selectedCurrencyCombined
                .flatMapLatest { targetCurrency ->
                    val yearMonth = YearMonth.now()
                    combine(
                        budgetRepository.getBudgetsWithSpendingForMonth(
                            year = yearMonth.year,
                            month = yearMonth.monthValue,
                            displayCurrency = targetCurrency
                        ).distinctUntilChanged(),
                        p2pPreferences.coupleViewState,
                        currencyConversionService.rateChangeTrigger
                    ) { allBudgets, coupleState, _ ->
                        val myDeviceId = p2pPreferences.getDeviceId()
                        allBudgets.filterByViewMode(
                            coupleState.viewMode,
                            coupleState.coupleEnabled,
                            myDeviceId,
                            coupleState.partnerDeviceId
                        ) { it.budget.ownerId }.toImmutableList()
                    }
                }
                .distinctUntilChanged()
                .conflate()
                .collectLatest { convertedBudgets ->
                    _uiState.update { it.copy(activeBudgets = convertedBudgets) }
                }
        }

        viewModelScope.launch {
            combine(
                accountBalanceRepository.getAllLatestBalances().distinctUntilChanged(),
                transactionRepository.getAllTransactions().distinctUntilChanged(),
                selectedCurrencyCombined,
                currencyConversionService.rateChangeTrigger,
                combine(p2pPreferences.coupleViewState, p2pPreferences.partnerAllowsSeeBalancesFlow) { c, b -> c to b }
            ) { allBalances, allTransactions, selectedCurrency, _, (coupleState, partnerAllowsSeeBalances) ->
                val snapshot = filterAndPartitionBalances(
                    allBalances = allBalances,
                    selectedCurrency = selectedCurrency,
                    viewMode = coupleState.viewMode,
                    coupleEnabled = coupleState.coupleEnabled,
                    refreshRates = false,
                    partnerAllowsSeeBalances = partnerAllowsSeeBalances
                )

                val hiddenAccounts = sharedPrefs.getStringSet("hidden_accounts", emptySet()) ?: emptySet()
                val hiddenAccountIds = allBalances
                    .filter {
                        hiddenAccounts.contains(it.id) ||
                            hiddenAccounts.contains("${it.bankName}_${it.accountLast4}")
                    }
                    .map { it.id }
                    .toSet()

                val todayEnd = LocalDate.now().atTime(java.time.LocalTime.MAX)
                val validTransactions = filterTransactionsByViewMode(
                    allTransactions,
                    coupleState.viewMode,
                    coupleState.coupleEnabled,
                    allBalances
                )
                    .filter { !it.isDeleted && !it.dateTime.isAfter(todayEnd) }
                    .filter { tx ->
                        val primaryId = tx.accountId ?: tx.fromAccountId
                        if (primaryId != null && primaryId in hiddenAccountIds) {
                            false
                        } else if (hiddenAccountIds.isNotEmpty() && tx.transactionType == TransactionType.TRANSFER) {
                            // Keep transfers crossing between visible and hidden accounts
                            val toId = tx.toAccountId
                            !(primaryId in hiddenAccountIds && toId in hiddenAccountIds)
                        } else {
                            true
                        }
                    }
                    .sortedBy { it.dateTime }

                val txByDate = validTransactions.groupBy { it.dateTime.toLocalDate() }
                val endDate = LocalDate.now()
                val startDate = BalanceCalculator.calculatePortfolioStartDate(
                    firstTransactionDate = validTransactions.minOfOrNull { it.dateTime.toLocalDate() },
                    endDate = endDate,
                    maxDays = 180
                )

                val historyMap = mutableMapOf<LocalDate, BigDecimal>()
                var runningNetWorth = snapshot.totalBalance
                var currentDate = endDate
                while (!currentDate.isBefore(startDate)) {
                    historyMap[currentDate] = runningNetWorth
                    var dayNetChange = BigDecimal.ZERO
                    for (tx in (txByDate[currentDate] ?: emptyList()).sortedByDescending { it.dateTime }) {
                        val convertedAmt = convertIfNeeded(tx.amount, tx.currency, selectedCurrency)
                        when (tx.transactionType) {
                            TransactionType.INCOME -> dayNetChange = dayNetChange.add(convertedAmt)
                            TransactionType.CREDIT -> {
                                val isCreditCard = isCreditCardTransaction(tx, allBalances)
                                // Credit-card CREDIT increases debt (reduces net worth); regular-account CREDIT increases balance
                                dayNetChange = if (isCreditCard) {
                                    dayNetChange.subtract(convertedAmt)
                                } else {
                                    dayNetChange.add(convertedAmt)
                                }
                            }
                            TransactionType.EXPENSE, TransactionType.INVESTMENT -> dayNetChange = dayNetChange.subtract(convertedAmt)
                            else -> {}
                        }
                    }
                    runningNetWorth = runningNetWorth.subtract(dayNetChange)
                    currentDate = currentDate.minusDays(1)
                }
                historyMap[startDate.minusDays(1)] = runningNetWorth

                val points = historyMap.toSortedMap().map { (date, total) ->
                    VittifyChartPoint(timestamp = date.atStartOfDay(), value = total)
                }.toImmutableList()

                val days = if (points.size >= 2) {
                    ChronoUnit.DAYS.between(
                        points.first().timestamp.toLocalDate(),
                        points.last().timestamp.toLocalDate()
                    )
                } else {
                    0L
                }
                points to days
            }
                .distinctUntilChanged()
                .conflate()
                .collectLatest { (points, days) ->
                    _uiState.update { it.copy(balanceHistory = points, balanceHistoryDays = days) }
                }
        }
    }

    private fun calculateMonthlyChange() {
        val currentTotal = _uiState.value.currentMonthTotal
        val lastTotal = _uiState.value.lastMonthTotal
        val totalChange = currentTotal - lastTotal

        val monthlyChangePercent = if (lastTotal.compareTo(BigDecimal.ZERO) != 0) {
            ((totalChange.toDouble() / lastTotal.abs().toDouble()) * 100).toInt()
        } else {
            // Avoid misleading "-100% vs Last Month" when last month has no baseline data.
            0
        }

        _uiState.update {
            it.copy(
                monthlyChange = totalChange,
                monthlyChangePercent = monthlyChangePercent
            )
        }
    }

    fun refreshHiddenAccounts() {
        viewModelScope.launch {
            val allBalances = accountBalanceRepository.getAllLatestBalances().first()
            val selectedCurrency = _uiState.value.selectedCurrency
            val snapshot = filterAndPartitionBalances(
                allBalances = allBalances,
                selectedCurrency = selectedCurrency,
                viewMode = p2pPreferences.getActiveViewMode(),
                coupleEnabled = p2pPreferences.isCoupleTrackingEnabled(),
                refreshRates = false
            )
            _uiState.update {
                it.copy(
                    accountBalances = snapshot.regularAccounts,
                    creditCards = snapshot.creditCards,
                    totalBalance = snapshot.totalBalance
                )
            }
        }
    }

    fun scanSmsMessages(forceResync: Boolean = false) {
        val inputData = workDataOf(OptimizedSmsReaderWorker.INPUT_FORCE_RESYNC to forceResync)
        val workRequest = OneTimeWorkRequestBuilder<OptimizedSmsReaderWorker>()
            .setInputData(inputData)
            .addTag(OptimizedSmsReaderWorker.WORK_NAME)
            .build()

        val workManager = WorkManager.getInstance(context)
        workManager.enqueueUniqueWork(
            OptimizedSmsReaderWorker.WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            workRequest
        )
        _uiState.update { it.copy(isScanning = true) }

        smsWorkObserverJob?.cancel()
        smsWorkObserverJob = viewModelScope.launch {
            workManager.getWorkInfosByTagFlow(OptimizedSmsReaderWorker.WORK_NAME)
                .collectLatest { workInfos ->
                    val currentWork = workInfos.firstOrNull { it.tags.contains(OptimizedSmsReaderWorker.WORK_NAME) }
                        ?: return@collectLatest
                    val isActive = when (currentWork.state) {
                        WorkInfo.State.SUCCEEDED,
                        WorkInfo.State.FAILED,
                        WorkInfo.State.CANCELLED,
                        WorkInfo.State.BLOCKED -> false
                        else -> true
                    }
                    _uiState.update { it.copy(isScanning = isActive) }
                }
        }
    }

    fun refreshAccountBalances() {
        viewModelScope.launch {
            val allBalances = accountBalanceRepository.getAllLatestBalances().first()
            val selectedCurrency = _selectedCurrency.value ?: baseCurrency.value
            val snapshot = filterAndPartitionBalances(
                allBalances = allBalances,
                selectedCurrency = selectedCurrency,
                viewMode = p2pPreferences.getActiveViewMode(),
                coupleEnabled = p2pPreferences.isCoupleTrackingEnabled(),
                refreshRates = true
            )

            val updatedAvailableCurrencies = (_uiState.value.availableCurrencies.toSet() + snapshot.accountCurrencies)
                .sortedWith(CURRENCY_COMPARATOR)
                .toImmutableList()

            _uiState.update {
                it.copy(
                    accountBalances = snapshot.regularAccounts,
                    creditCards = snapshot.creditCards,
                    totalBalance = snapshot.totalBalance,
                    availableCurrencies = updatedAvailableCurrencies,
                    selectedCurrency = selectedCurrency
                )
            }
        }
    }

    fun checkForAppUpdate(
        activity: ComponentActivity,
        snackbarHostState: SnackbarHostState? = null,
        scope: CoroutineScope? = null
    ) {
        inAppUpdateManager.checkForUpdate(activity, snackbarHostState, scope)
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
                ToastManager.show("Partner has disabled deleting shared transactions", ToastType.WARNING)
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
                ToastManager.show("Partner has disabled deleting shared transactions", ToastType.WARNING)
                return@launch
            }
            transactionRepository.deleteTransaction(transaction, hardDelete = true)
        }
    }

    fun undoDeleteTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            transactionRepository.undoDeleteTransaction(transaction)
        }
    }

    fun duplicateTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            try {
                transactionRepository.duplicateTransaction(transaction)
            } catch (e: Exception) {
                Log.e("HomeViewModel", "Failed to duplicate transaction", e)
            }
        }
    }

    fun clearDeletedTransaction() {
        _deletedTransaction.value = null
    }

    fun checkForInAppReview(activity: ComponentActivity) {
        viewModelScope.launch {
            val transactionCount = transactionRepository.getAllTransactions().first().size
            inAppReviewManager.checkAndShowReviewIfEligible(activity, transactionCount)
        }
    }

    fun selectCurrency(currency: String) {
        _selectedCurrency.value = currency
    }

    private suspend fun updateBreakdownForSelectedCurrency(
        breakdownByCurrency: Map<String, TransactionRepository.MonthlyBreakdown>,
        period: FinancialPeriod,
        selectedCurrency: String
    ) {
        when (period) {
            FinancialPeriod.CURRENT_MONTH -> currentMonthBreakdownMap = breakdownByCurrency
            FinancialPeriod.LAST_MONTH -> lastMonthBreakdownMap = breakdownByCurrency
            FinancialPeriod.CURRENT_YEAR -> currentYearBreakdownMap = breakdownByCurrency
        }

        val effectiveCurrency = currencyRepository.effectiveBaseCurrencyCode.first()
        val availableCurrencies = (
            currentMonthBreakdownMap.keys +
                lastMonthBreakdownMap.keys +
                currentYearBreakdownMap.keys +
                effectiveCurrency
            )
            .distinct()
            .sortedWith(CURRENCY_COMPARATOR)
            .toImmutableList()

        updateUIStateForCurrency(selectedCurrency, availableCurrencies)
    }

    private suspend fun calculateAggregatedBreakdown(
        selectedCurrency: String,
        breakdownMap: Map<String, TransactionRepository.MonthlyBreakdown>
    ): TransactionRepository.MonthlyBreakdown {
        var total = BigDecimal.ZERO
        var income = BigDecimal.ZERO
        var expenses = BigDecimal.ZERO

        breakdownMap.forEach { (currency, breakdown) ->
            total += convertIfNeeded(breakdown.total, currency, selectedCurrency)
            income += convertIfNeeded(breakdown.income, currency, selectedCurrency)
            expenses += convertIfNeeded(breakdown.expenses, currency, selectedCurrency)
        }
        return TransactionRepository.MonthlyBreakdown(total, income, expenses)
    }

    private suspend fun updateUIStateForCurrency(
        selectedCurrency: String,
        availableCurrencies: ImmutableList<String>
    ) {
        val currentBreakdown = calculateAggregatedBreakdown(selectedCurrency, currentMonthBreakdownMap)
        val lastBreakdown = calculateAggregatedBreakdown(selectedCurrency, lastMonthBreakdownMap)
        val currentYearBreakdown = calculateAggregatedBreakdown(selectedCurrency, currentYearBreakdownMap)

        _uiState.update {
            it.copy(
                currentMonthTotal = currentBreakdown.total,
                currentYearTotal = currentYearBreakdown.total,
                currentMonthIncome = currentBreakdown.income,
                currentMonthExpenses = currentBreakdown.expenses,
                lastMonthTotal = lastBreakdown.total,
                lastMonthIncome = lastBreakdown.income,
                lastMonthExpenses = lastBreakdown.expenses,
                selectedCurrency = selectedCurrency,
                availableCurrencies = availableCurrencies
            )
        }
        calculateMonthlyChange()
    }

    private enum class FinancialPeriod {
        CURRENT_MONTH,
        LAST_MONTH,
        CURRENT_YEAR
    }

    private data class VisibleBalancesSnapshot(
        val regularAccounts: ImmutableList<AccountBalanceEntity>,
        val creditCards: ImmutableList<AccountBalanceEntity>,
        val totalBalance: BigDecimal,
        val accountCurrencies: List<String>
    )

    fun openEditWidgetsSheet() { _showEditWidgetsSheet.value = true }
    fun closeEditWidgetsSheet() { _showEditWidgetsSheet.value = false }
    fun openMoreBottomSheet() { _showMoreBottomSheet.value = true }
    fun closeMoreBottomSheet() { _showMoreBottomSheet.value = false }

    fun toggleHomeWidgetVisibility(widget: HomeWidget, visible: Boolean) {
        viewModelScope.launch {
            val currentHidden = userPreferencesRepository.hiddenHomeWidgets.first().toMutableSet()
            if (visible) currentHidden.remove(widget) else currentHidden.add(widget)
            userPreferencesRepository.updateHiddenHomeWidgets(currentHidden)
        }
    }

    fun updateWidgetsOrder(widgets: List<HomeWidget>) {
        saveOrderJob?.cancel()
        saveOrderJob = viewModelScope.launch {
            delay(500)
            userPreferencesRepository.updateHomeWidgetsOrder(widgets)
        }
    }

    val homeShortcuts: StateFlow<ImmutableSet<String>> = userPreferencesRepository.homeShortcuts
        .map { it.toImmutableSet() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DEFAULT_HOME_SHORTCUTS
        )

    fun updateHomeShortcuts(shortcuts: Set<String>) {
        viewModelScope.launch {
            userPreferencesRepository.updateHomeShortcuts(shortcuts)
        }
    }

    private val _nlpDraft = MutableStateFlow<ParsedTransactionDraft?>(null)
    val nlpDraft: StateFlow<ParsedTransactionDraft?> = _nlpDraft.asStateFlow()

    fun parseNaturalLanguageTransaction(input: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(nlpIsProcessing = true, nlpError = null) }
            try {
                val draft = nlpTransactionParser.parse(
                    input = input,
                    onStatusChange = { mode ->
                        _uiState.update { it.copy(nlpParsingMode = mode) }
                    },
                    onAiError = { errorMessage ->
                        _uiState.update { it.copy(nlpError = errorMessage) }
                    }
                )
                if (draft != null) _nlpDraft.value = draft
            } catch (e: Exception) {
                Log.e("HomeViewModel", "NLP parse error", e)
                _nlpDraft.value = null
            } finally {
                _uiState.update { it.copy(nlpIsProcessing = false, nlpParsingMode = null) }
            }
        }
    }

    fun parseNaturalLanguageWithRegex(input: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(nlpIsProcessing = true, nlpError = null, nlpParsingMode = NlpParsingMode.REGEX) }
            try {
                _nlpDraft.value = nlpTransactionParser.parseWithRegex(input)
            } catch (e: Exception) {
                Log.e("HomeViewModel", "Regex parse error", e)
                _nlpDraft.value = null
            } finally {
                _uiState.update { it.copy(nlpIsProcessing = false, nlpParsingMode = null) }
            }
        }
    }

    fun clearNlpError() {
        _uiState.update { it.copy(nlpError = null) }
    }

    fun clearNlpDraft() {
        _nlpDraft.value = null
    }

    fun syncDevices() {
        viewModelScope.launch {
            ToastManager.show(context.getString(R.string.synchronizing_devices), ToastType.INFO)
            val result = cloudSyncEngine.synchronize()
            if (result.isSuccess) {
                val syncData = result.getOrNull()
                val message = if (syncData != null) {
                    context.getString(R.string.sync_complete_format, syncData.peersSynced, syncData.importedTransactions)
                } else {
                    "Sync complete"
                }
                ToastManager.show(message, ToastType.SUCCESS)
            } else {
                val errorMsg = result.exceptionOrNull()?.message ?: context.getString(R.string.device_sync_failed)
                ToastManager.show(errorMsg, ToastType.ERROR)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        inAppUpdateManager.cleanup()
    }

    private companion object {
        val CURRENCY_COMPARATOR = Comparator<String> { a, b ->
            when {
                a == "INR" -> -1
                b == "INR" -> 1
                else -> a.compareTo(b)
            }
        }

        fun resolveEffectiveDisplayName(
            isCoupleEnabled: Boolean,
            viewMode: ViewMode,
            userName: String,
            partnerName: String?
        ): String {
            if (!isCoupleEnabled) return userName
            return when (viewMode) {
                ViewMode.PARTNER -> partnerName?.ifBlank { null } ?: "Partner"
                ViewMode.COMBINED -> "Shared"
                ViewMode.PERSONAL -> userName
            }
        }

        fun isCreditCardTransaction(
            tx: TransactionEntity,
            balances: List<AccountBalanceEntity>
        ): Boolean {
            return balances.firstOrNull { acc ->
                BalanceCalculator.matchesPrimaryAccount(acc, tx)
            }?.isCreditCard == true
        }

        fun abbreviateName(name: String): String {
            if (name.contains(" ")) {
                return name.split(" ")
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.first().toString() }
                    .uppercase()
            }
            if (name.length > 4) {
                return name.filter { it !in "aeiouAEIOU" }
                    .take(4)
                    .uppercase()
                    .ifEmpty { name.take(4).uppercase() }
            }
            return name.uppercase()
        }
    }
}
