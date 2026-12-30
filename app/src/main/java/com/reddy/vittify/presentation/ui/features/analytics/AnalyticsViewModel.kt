package com.reddy.vittify.presentation.ui.features.analytics

import android.content.Context
import android.util.Log
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.R
import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.PersonLedgerEntryEntity
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.database.entity.TagType
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.CategoryRepository
import com.reddy.vittify.data.repository.CurrencyRepository
import com.reddy.vittify.data.repository.PersonLedgerRepository
import com.reddy.vittify.data.repository.SubcategoryRepository
import com.reddy.vittify.data.repository.TagRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.repository.TransactionTagMaps
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.ViewMode
import com.reddy.vittify.data.sync.model.CoupleViewState
import com.reddy.vittify.data.sync.model.coupleViewState
import com.reddy.vittify.data.sync.model.filterByViewMode
import com.reddy.vittify.domain.model.ScopeMatcher
import com.reddy.vittify.presentation.common.TimePeriod
import com.reddy.vittify.presentation.common.TransactionTypeFilter
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.common.getDateRangeForPeriod
import com.reddy.vittify.presentation.common.icons.CategoryMapping
import com.reddy.vittify.presentation.common.icons.IconProvider
import com.reddy.vittify.presentation.ui.components.charts.VittifyChartBar
import com.reddy.vittify.presentation.ui.components.charts.VittifyChartPoint
import com.reddy.vittify.presentation.ui.components.financial.TransactionRowUiModel
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyStatItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyTransactionBadge
import com.reddy.vittify.presentation.ui.components.financial.toVittifyIconSpec
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.utils.CurrencyUtils
import com.reddy.vittify.utils.IconResolutionUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlin.math.roundToInt

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    categoryRepository: CategoryRepository,
    subcategoryRepository: SubcategoryRepository,
    accountBalanceRepository: AccountBalanceRepository,
    currencyRepository: CurrencyRepository,
    private val currencyConversionService: CurrencyConversionService,
    private val tagRepository: TagRepository,
    private val personLedgerRepository: PersonLedgerRepository,
    private val p2pPreferences: P2pSyncPreferencesRepository,
    private val savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private data class TrendAggregation(
        val points: ImmutableList<VittifyChartPoint>,
        val bars: ImmutableList<VittifyChartBar>,
        val heatmapCounts: ImmutableMap<LocalDate, Int>,
        val heatmapIntensity: ImmutableMap<LocalDate, Float>,
        val heatmapWeeks: Int,
        val heatmapEndDate: LocalDate
    )

    private val avgLabel by lazy { context.getString(R.string.average) }
    private val topCategoryLabel by lazy { "Top Category" }

    private val dayLabelFormatter = DateTimeFormatter.ofPattern("d")
    private val monthLabelFormatter = DateTimeFormatter.ofPattern("MMM")
    private val yearLabelFormatter = DateTimeFormatter.ofPattern("yyyy")

    private val _selectedPeriod = MutableStateFlow(TimePeriod.THIS_MONTH)
    val selectedPeriod: StateFlow<TimePeriod> = _selectedPeriod.asStateFlow()

    private val _transactionTypeFilter = MutableStateFlow<Set<TransactionTypeFilter>>(setOf(TransactionTypeFilter.EXPENSE))
    val transactionTypeFilter: StateFlow<Set<TransactionTypeFilter>> = _transactionTypeFilter.asStateFlow()

    private val _selectedCurrency = MutableStateFlow<String?>(null)
    val selectedCurrency: StateFlow<String?> = _selectedCurrency.asStateFlow()

    private val _customDateRangeEpochDays = savedStateHandle.getStateFlow<Pair<Long, Long>?>("customDateRange", null)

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

    private val categoriesMapFlow = categoryRepository.getAllCategories()
        .distinctUntilChanged()
        .map { list -> list.associateBy { it.name } }
        .flowOn(Dispatchers.Default)

    private val subcategoriesMapFlow = subcategoryRepository.getAllSubcategories()
        .distinctUntilChanged()
        .map { list -> list.associateBy { it.name } }
        .flowOn(Dispatchers.Default)

    private val filterStateFlow = combine(
        _selectedPeriod,
        customDateRange,
        _transactionTypeFilter,
        _selectedCurrency
    ) { period, customRange, typeFilter, currency ->
        FilterState(period, customRange, typeFilter, currency)
    }
        .debounce(16)
        .distinctUntilChanged()

    private val _uiState = MutableStateFlow(
        AnalyticsUiState(
            isLoading = true,
            isCoupleTrackingEnabled = p2pPreferences.isCoupleTrackingEnabled(),
            activeViewMode = p2pPreferences.getActiveViewMode(),
            partnerName = p2pPreferences.getPartnerName(),
            myDeviceId = p2pPreferences.getDeviceId()
        )
    )
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()

    init {
        combine(
            filterStateFlow,
            accountBalanceRepository.getAllLatestBalances().distinctUntilChanged(),
            currencyRepository.effectiveBaseCurrencyCode.distinctUntilChanged(),
            p2pPreferences.coupleViewState,
            currencyConversionService.rateChangeTrigger
        ) { filterState, allAccounts, baseCurrency, coupleState, _ ->
            QuadData(filterState, allAccounts, baseCurrency, coupleState)
        }.flatMapLatest { (filterState, allAccounts, baseCurrency, coupleState) ->
            val dateRange = if (filterState.period == TimePeriod.CUSTOM) {
                filterState.customRange ?: run {
                    Log.e(
                        "AnalyticsViewModel",
                        "CUSTOM period selected but no date range set - falling back to THIS_MONTH"
                    )
                    _selectedPeriod.value = TimePeriod.THIS_MONTH
                    getDateRangeForPeriod(TimePeriod.THIS_MONTH)
                }
            } else {
                getDateRangeForPeriod(filterState.period)
            }

            if (dateRange == null) {
                flowOf(
                    AnalyticsUiState(
                        isLoading = false,
                        isCoupleTrackingEnabled = coupleState.coupleEnabled,
                        activeViewMode = coupleState.viewMode,
                        partnerName = coupleState.partnerName,
                        myDeviceId = p2pPreferences.getDeviceId(),
                        baseCurrency = baseCurrency,
                        currency = baseCurrency
                    )
                )
            } else {
                combine(
                    transactionRepository.getTransactionsBetweenDates(dateRange.first, dateRange.second)
                        .distinctUntilChanged(),
                    categoriesMapFlow,
                    subcategoriesMapFlow,
                    tagRepository.observeTagMaps().distinctUntilChanged(),
                    personLedgerRepository.getAllEntries().distinctUntilChanged()
                ) { rawTransactions, categoriesMap, subcategoriesMap, tagMaps, ledgerEntries ->
                    AnalyticsInputs(rawTransactions, categoriesMap, subcategoriesMap, tagMaps, ledgerEntries)
                }.mapLatest { inputs ->
                    computeAnalyticsUiState(
                        rawTransactions = inputs.rawTransactions,
                        allAccounts = allAccounts,
                        categoriesMap = inputs.categoriesMap,
                        subcategoriesMap = inputs.subcategoriesMap,
                        tagMaps = inputs.tagMaps,
                        ledgerEntries = inputs.ledgerEntries,
                        filterState = filterState,
                        dateRange = dateRange,
                        baseCurrency = baseCurrency,
                        coupleState = coupleState
                    )
                }
            }
        }
            .flowOn(Dispatchers.Default)
            .conflate()
            .onEach { computed -> _uiState.value = computed }
            .launchIn(viewModelScope)
    }

    private data class AnalyticsInputs(
        val rawTransactions: List<TransactionEntity>,
        val categoriesMap: Map<String, CategoryEntity>,
        val subcategoriesMap: Map<String, SubcategoryEntity>,
        val tagMaps: TransactionTagMaps,
        val ledgerEntries: List<PersonLedgerEntryEntity>
    )

    private data class QuadData(
        val filterState: FilterState,
        val allAccounts: List<AccountBalanceEntity>,
        val baseCurrency: String,
        val coupleState: CoupleViewState
    )

    private suspend fun computeAnalyticsUiState(
        rawTransactions: List<TransactionEntity>,
        allAccounts: List<AccountBalanceEntity>,
        categoriesMap: Map<String, CategoryEntity>,
        subcategoriesMap: Map<String, SubcategoryEntity>,
        tagMaps: TransactionTagMaps,
        ledgerEntries: List<PersonLedgerEntryEntity>,
        filterState: FilterState,
        dateRange: Pair<LocalDate, LocalDate>,
        baseCurrency: String,
        coupleState: CoupleViewState
    ): AnalyticsUiState {
        val myDeviceId = p2pPreferences.getDeviceId()
        val accountsById = allAccounts.associateBy { it.id }
        val accountOwnerMap = allAccounts.associate { it.id to it.ownerId }
        val unambiguousLast4OwnerMap = allAccounts
            .filter { it.accountLast4.isNotBlank() && it.ownerId.isNotBlank() }
            .groupBy { it.accountLast4 }
            .mapValues { (_, list) -> list.map { it.ownerId }.distinct() }
            .filter { (_, owners) -> owners.size == 1 }
            .mapValues { (_, owners) -> owners.first() }

        val settlementTxIds = ledgerEntries
            .filter {
                it.transactionId != null && (
                    it.direction == com.reddy.vittify.data.database.entity.LedgerDirection.SETTLEMENT_RECEIVED ||
                        it.direction == com.reddy.vittify.data.database.entity.LedgerDirection.SETTLEMENT_PAID
                    )
            }
            .mapNotNull { it.transactionId }
            .toSet()

        val viewModeFiltered = rawTransactions
            .asSequence()
            .filter { !it.transactionType.isBalanceMarker() && it.id !in settlementTxIds }
            .toList()
            .filterByViewMode(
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

        val allCurrencies = CurrencyUtils.sortCurrencies(
            viewModeFiltered.map { it.currency }.distinct()
        ).toImmutableList()

        val activeCurrencyFilter = filterState.currency?.takeIf {
            allCurrencies.isEmpty() || it in allCurrencies
        }
        val displayCurrency = activeCurrencyFilter ?: baseCurrency

        val dbTransactionTypes = filterState.typeFilter.mapNotNull { type ->
            when (type) {
                TransactionTypeFilter.ALL -> null
                TransactionTypeFilter.INCOME -> TransactionType.INCOME
                TransactionTypeFilter.EXPENSE -> TransactionType.EXPENSE
                TransactionTypeFilter.CREDIT -> TransactionType.CREDIT
                TransactionTypeFilter.TRANSFER -> TransactionType.TRANSFER
                TransactionTypeFilter.INVESTMENT -> TransactionType.INVESTMENT
            }
        }.toSet()

        val typeFiltered = if (filterState.typeFilter.contains(TransactionTypeFilter.ALL)) {
            viewModeFiltered
        } else {
            viewModeFiltered.filter { it.transactionType in dbTransactionTypes }
        }

        val transactionIds = typeFiltered.map { it.id }
        val allItems = if (transactionIds.isNotEmpty()) {
            transactionRepository.getItemsForTransactions(transactionIds)
        } else {
            emptyList()
        }
        val itemsByTransactionId = allItems.groupBy { it.transactionId }

        val expandedItems = typeFiltered.flatMap { tx ->
            val items = itemsByTransactionId[tx.id]
            if (!items.isNullOrEmpty()) {
                items.map { item ->
                    tx.copy(
                        amount = item.amount,
                        category = item.category,
                        subcategory = item.subcategory
                    )
                }
            } else {
                listOf(tx)
            }
        }

        val currencyTargetList = if (activeCurrencyFilter != null) {
            expandedItems.filter { it.currency.equals(activeCurrencyFilter, ignoreCase = true) }
        } else {
            expandedItems
        }

        // Resolve exchange rates once per distinct currency instead of per-transaction.
        val foreignCurrencies = currencyTargetList
            .asSequence()
            .map { it.currency }
            .distinct()
            .filter { !it.equals(displayCurrency, ignoreCase = true) }
            .toList()
        val ratesByCurrency = foreignCurrencies.associateWith { currency ->
            currencyConversionService.getExchangeRate(currency, displayCurrency)
        }
        var conversionFailureCount = 0
        val convertedTransactions = currencyTargetList.map { tx ->
            if (!tx.currency.equals(displayCurrency, ignoreCase = true)) {
                val rate = ratesByCurrency[tx.currency]
                val convertedAmt = if (rate != null) {
                    tx.amount.multiply(rate).setScale(2, RoundingMode.HALF_UP)
                } else {
                    conversionFailureCount++
                    tx.amount
                }
                tx.copy(amount = convertedAmt, currency = displayCurrency)
            } else {
                tx
            }
        }

        fun toneForTransaction(tx: TransactionEntity): FinancialTone = when (tx.transactionType) {
            TransactionType.INCOME -> FinancialTone.INCOME
            TransactionType.EXPENSE -> FinancialTone.EXPENSE
            TransactionType.TRANSFER -> FinancialTone.TRANSFER
            TransactionType.INVESTMENT -> FinancialTone.INVESTMENT
            TransactionType.CREDIT -> {
                val explicitId = tx.accountId?.ifBlank { null } ?: tx.fromAccountId?.ifBlank { null }
                val isCc = if (explicitId != null) {
                    accountsById[explicitId]?.isCreditCard == true
                } else {
                    val last4 = tx.fromAccount?.trim()?.takeIf { it.isNotEmpty() }
                    val matches = if (last4 != null) {
                        allAccounts.filter { it.accountLast4.equals(last4, ignoreCase = true) }
                    } else emptyList()
                    matches.isNotEmpty() && matches.all { it.isCreditCard }
                }
                if (isCc) FinancialTone.CREDIT else FinancialTone.INCOME
            }
            else -> FinancialTone.NEUTRAL
        }

        fun toneForGroup(txns: List<TransactionEntity>): FinancialTone {
            return txns
                .groupBy { toneForTransaction(it) }
                .maxByOrNull { (_, group) -> group.fold(BigDecimal.ZERO) { acc, tx -> acc.add(tx.amount) } }
                ?.key
                ?: FinancialTone.NEUTRAL
        }

        val hasNonTransferSelected = filterState.typeFilter.contains(TransactionTypeFilter.ALL) ||
            filterState.typeFilter.any { it != TransactionTypeFilter.TRANSFER }
        val nonTransferTransactions = if (filterState.typeFilter.contains(TransactionTypeFilter.ALL)) {
            convertedTransactions.filter { it.transactionType != TransactionType.TRANSFER }
        } else {
            convertedTransactions
        }

        val hasInflow = nonTransferTransactions.any { toneForTransaction(it) == FinancialTone.INCOME }
        val hasOutflow = nonTransferTransactions.any {
            val tone = toneForTransaction(it)
            tone == FinancialTone.EXPENSE || tone == FinancialTone.INVESTMENT || tone == FinancialTone.CREDIT
        }
        val isNetCashflowMode = filterState.typeFilter.contains(TransactionTypeFilter.ALL) ||
            (hasInflow && hasOutflow)
        val cashflowTransactions = nonTransferTransactions

        fun signedCashflowAmount(tx: TransactionEntity): BigDecimal {
            if (!isNetCashflowMode) return tx.amount
            return when (toneForTransaction(tx)) {
                FinancialTone.INCOME -> tx.amount
                FinancialTone.EXPENSE, FinancialTone.INVESTMENT, FinancialTone.CREDIT -> tx.amount.negate()
                else -> BigDecimal.ZERO
            }
        }

        val totalSpending = cashflowTransactions.fold(BigDecimal.ZERO) { acc, tx ->
            acc.add(signedCashflowAmount(tx))
        }
        val totalMagnitude = cashflowTransactions.fold(BigDecimal.ZERO) { acc, tx ->
            acc.add(tx.amount)
        }
        val dominantTone = when {
            isNetCashflowMode -> when {
                totalSpending.signum() > 0 -> FinancialTone.INCOME
                totalSpending.signum() < 0 -> FinancialTone.EXPENSE
                else -> FinancialTone.NEUTRAL
            }
            !hasNonTransferSelected -> FinancialTone.TRANSFER
            filterState.typeFilter == setOf(TransactionTypeFilter.CREDIT) ->
                if (hasInflow) FinancialTone.INCOME else FinancialTone.CREDIT
            hasInflow && !hasOutflow -> FinancialTone.INCOME
            else -> dominantTone(filterState.typeFilter)
        }
        val totalDisplay = MoneyFormatter.format(
            amount = totalSpending,
            currencyCode = displayCurrency,
            tone = dominantTone
        )

        val categoryGroups = cashflowTransactions
            .groupBy { it.category.ifBlank { "Miscellaneous" } }
            .map { (categoryName, txns) ->
                val categoryTotal = if (isNetCashflowMode) {
                    val hasMixedSigns = txns.any { signedCashflowAmount(it).signum() > 0 } &&
                        txns.any { signedCashflowAmount(it).signum() < 0 }
                    if (hasMixedSigns) {
                        txns.fold(BigDecimal.ZERO) { acc, tx -> acc.add(signedCashflowAmount(tx)) }
                    } else {
                        txns.fold(BigDecimal.ZERO) { acc, tx -> acc.add(tx.amount) }
                    }
                } else {
                    txns.fold(BigDecimal.ZERO) { acc, tx -> acc.add(tx.amount) }
                }
                val pct = if (totalMagnitude.signum() > 0) {
                    categoryTotal.abs().divide(totalMagnitude, 4, RoundingMode.HALF_UP)
                        .multiply(BigDecimal(100))
                        .toFloat()
                } else {
                    0f
                }
                CategoryData(
                    name = categoryName,
                    amount = categoryTotal,
                    percentage = pct,
                    transactionCount = txns.size
                ) to toneForGroup(txns)
            }
            .sortedByDescending { it.first.amount.abs() }

        val categoryBreakdown = categoryGroups.map { it.first }.toImmutableList()

        val categoryRows = categoryGroups.map { (cat, rowTone) ->
            val entity = categoriesMap[cat.name]
            CategoryBreakdownUiModel(
                name = cat.name,
                amount = cat.amount,
                percentage = cat.percentage,
                percentageText = "${cat.percentage.roundToInt()}%",
                money = MoneyFormatter.format(cat.amount, displayCurrency, rowTone),
                transactionCount = cat.transactionCount,
                iconSpec = resolveCategoryIconSpec(cat.name, entity),
                badgeTone = badgeToneForIndex(cat.name),
                colorHex = entity?.color
            )
        }.toImmutableList()

        val merchantRate = if (activeCurrencyFilter != null && !activeCurrencyFilter.equals(baseCurrency, ignoreCase = true)) {
            currencyConversionService.getExchangeRate(activeCurrencyFilter, baseCurrency)
        } else {
            null
        }

        val topMerchants = cashflowTransactions
            .groupBy { it.merchantName }
            .values
            .map { txns ->
                val merchant = txns.first().merchantName
                val totalAmount = if (isNetCashflowMode) {
                    val hasMixedSigns = txns.any { signedCashflowAmount(it).signum() > 0 } &&
                        txns.any { signedCashflowAmount(it).signum() < 0 }
                    if (hasMixedSigns) {
                        txns.fold(BigDecimal.ZERO) { acc, tx -> acc.add(signedCashflowAmount(tx)) }
                    } else {
                        txns.fold(BigDecimal.ZERO) { acc, tx -> acc.add(tx.amount) }
                    }
                } else {
                    txns.fold(BigDecimal.ZERO) { acc, tx -> acc.add(tx.amount) }
                }
                val primaryCategory = txns.groupBy { it.category }.maxByOrNull { it.value.size }?.key
                val primarySubcategory = txns.groupBy { it.subcategory }.maxByOrNull { it.value.size }?.key
                val firstTxn = txns.first()
                val accountEntity = firstTxn.accountId?.let { accountsById[it] }
                val isSubscription = txns.any { it.isRecurring }
                val merchantTone = toneForGroup(txns)
                Triple(
                    MerchantData(
                        name = merchant,
                        amount = totalAmount,
                        transactionCount = txns.size,
                        isSubscription = isSubscription,
                        categoryName = primaryCategory,
                        subcategoryName = primarySubcategory,
                        accountIconName = accountEntity?.iconName
                    ),
                    accountEntity,
                    merchantTone
                )
            }
            .sortedByDescending { it.first.amount.abs() }
            .take(10)
            .mapIndexed { idx, (merchant, accountEntity, merchantTone) ->
                val catEntity = merchant.categoryName?.let { categoriesMap[it] }
                val subEntity = merchant.subcategoryName?.let { subcategoriesMap[it] }
                val iconSpec = IconProvider.getIconForTransaction(
                    context = context,
                    merchantName = merchant.name,
                    categoryEntity = catEntity,
                    subcategoryEntity = subEntity,
                    category = merchant.categoryName,
                    subcategory = merchant.subcategoryName,
                    accountIconResId = accountEntity?.iconResId ?: 0,
                    accountIconName = merchant.accountIconName
                ).toVittifyIconSpec()

                val convertedMoney = merchantRate?.let { rate ->
                    val convertedAmt = merchant.amount.multiply(rate).setScale(2, RoundingMode.HALF_UP)
                    MoneyFormatter.format(convertedAmt, baseCurrency, merchantTone)
                }

                val countLabel = if (merchant.transactionCount == 1) {
                    "1 TXN"
                } else {
                    context.getString(R.string.transactions_format, merchant.transactionCount)
                }
                val subtitle = if (merchant.isSubscription) {
                    "$countLabel • ${context.getString(R.string.subscription)}"
                } else {
                    countLabel
                }
                val badges = if (merchant.isSubscription) {
                    persistentListOf(VittifyTransactionBadge.Recurring)
                } else {
                    persistentListOf()
                }
                MerchantBreakdownUiModel(
                    name = merchant.name,
                    rowModel = TransactionRowUiModel(
                        id = idx.toLong(),
                        merchantName = merchant.name,
                        subtitle = subtitle,
                        money = MoneyFormatter.format(merchant.amount, displayCurrency, merchantTone),
                        iconSpec = iconSpec,
                        badgeTone = badgeToneForIndex(merchant.categoryName ?: merchant.name),
                        convertedMoney = convertedMoney,
                        badges = badges
                    )
                )
            }
            .toImmutableList()

        val averageAmount = if (cashflowTransactions.isNotEmpty()) {
            totalSpending.divide(BigDecimal(cashflowTransactions.size), 2, RoundingMode.HALF_UP)
        } else {
            BigDecimal.ZERO
        }
        val topCategory = categoryBreakdown.firstOrNull()
        val topCategoryTone = categoryGroups.firstOrNull()?.second ?: dominantTone

        val summaryStats = buildList {
            add(
                VittifyStatItem(
                    label = avgLabel,
                    money = MoneyFormatter.format(averageAmount, displayCurrency, FinancialTone.NEUTRAL)
                )
            )
            add(
                VittifyStatItem(
                    label = topCategoryLabel,
                    money = MoneyFormatter.format(
                        amount = topCategory?.amount ?: BigDecimal.ZERO,
                        currencyCode = displayCurrency,
                        tone = topCategoryTone
                    )
                )
            )
        }.toImmutableList()

        val trendTransactions = if (isNetCashflowMode) {
            cashflowTransactions.map { tx -> tx.copy(amount = signedCashflowAmount(tx)) }
        } else {
            cashflowTransactions
        }
        val trend = computeTrendAggregation(
            transactions = trendTransactions,
            period = filterState.period,
            startDate = dateRange.first,
            endDate = dateRange.second
        )

        val visibleParentTxs = if (activeCurrencyFilter != null) {
            typeFiltered.filter { it.currency.equals(activeCurrencyFilter, ignoreCase = true) }
        } else {
            typeFiltered
        }.filter {
            !filterState.typeFilter.contains(TransactionTypeFilter.ALL) || it.transactionType != TransactionType.TRANSFER
        }

        val visibleLedgerEntries = ledgerEntries.filterByViewMode(
            coupleState.viewMode,
            coupleState.coupleEnabled,
            myDeviceId,
            coupleState.partnerDeviceId
        ) { it.ownerId }

        val referencedTagIds = buildSet {
            visibleParentTxs.forEach { tx ->
                addAll(tagMaps.txTagIds[tx.id].orEmpty())
                itemsByTransactionId[tx.id].orEmpty().forEach { addAll(tagMaps.itemTagIds[it.id].orEmpty()) }
            }
            visibleLedgerEntries.forEach { add(it.personTagId) }
        }
        val ownerFilteredTagIds = tagMaps.tagsById.values.toList().filterByViewMode(
            coupleState.viewMode,
            coupleState.coupleEnabled,
            myDeviceId,
            coupleState.partnerDeviceId
        ) { it.ownerId }.map { it.id }.toSet()

        val visibleTags = tagMaps.tagsById.values.filter {
            it.id in ownerFilteredTagIds || it.id in referencedTagIds
        }

        val balancesByPerson = personLedgerRepository.computeBalancesByPerson(
            tags = visibleTags,
            entries = visibleLedgerEntries,
            displayCurrency = displayCurrency
        )

        suspend fun buildTagRows(targetType: TagType): ImmutableList<TagBreakdownUiModel> {
            val tagsOfType = visibleTags.filter { it.type == targetType }
            val rows = mutableListOf<TagBreakdownUiModel>()
            for (tag in tagsOfType) {
                var sum = BigDecimal.ZERO
                var txCount = 0
                for (tx in visibleParentTxs) {
                    val items = itemsByTransactionId[tx.id].orEmpty()
                    val needsFx = !tx.currency.equals(displayCurrency, ignoreCase = true)
                    val matchedAmt = ScopeMatcher.amountForTag(
                        transaction = tx,
                        items = items,
                        txTagIds = tagMaps.txTagIds[tx.id].orEmpty(),
                        itemTagIds = tagMaps.itemTagIds,
                        tagId = tag.id,
                        convertAmount = { amt ->
                            if (needsFx) {
                                val rate = ratesByCurrency[tx.currency]
                                if (rate != null) amt.multiply(rate).setScale(2, RoundingMode.HALF_UP) else amt
                            } else amt
                        }
                    )
                    if (matchedAmt != null) {
                        val signedAmt = if (isNetCashflowMode) {
                            when (toneForTransaction(tx)) {
                                FinancialTone.INCOME -> matchedAmt
                                FinancialTone.EXPENSE, FinancialTone.INVESTMENT, FinancialTone.CREDIT -> matchedAmt.negate()
                                else -> BigDecimal.ZERO
                            }
                        } else matchedAmt
                        sum += signedAmt
                        txCount++
                    }
                }
                val balance = if (targetType == TagType.PERSON) balancesByPerson[tag.id] else null
                val balanceLabel = when {
                    balance == null || balance.netBalance.compareTo(BigDecimal.ZERO) == 0 -> null
                    balance.netBalance > BigDecimal.ZERO -> "Owes you ${MoneyFormatter.format(balance.netBalance, displayCurrency, FinancialTone.INCOME).formattedFull}"
                    else -> "You owe ${MoneyFormatter.format(balance.netBalance.abs(), displayCurrency, FinancialTone.EXPENSE).formattedFull}"
                }
                if (txCount > 0 || balanceLabel != null) {
                    val rowTone = when {
                        isNetCashflowMode && sum.signum() > 0 -> FinancialTone.INCOME
                        isNetCashflowMode && sum.signum() < 0 -> FinancialTone.EXPENSE
                        else -> dominantTone
                    }
                    rows.add(
                        TagBreakdownUiModel(
                            tagId = tag.id,
                            name = tag.name,
                            colorHex = tag.color,
                            amount = sum,
                            money = MoneyFormatter.format(sum, displayCurrency, rowTone),
                            transactionCount = txCount,
                            balanceLabel = balanceLabel
                        )
                    )
                }
            }
            return rows.sortedWith(
                compareByDescending<TagBreakdownUiModel> { it.amount.abs() }
                    .thenByDescending { it.transactionCount }
                    .thenBy { it.name.lowercase() }
            ).toImmutableList()
        }

        val peopleRows = buildTagRows(TagType.PERSON)
        val tagRows = buildTagRows(TagType.TAG)

        return AnalyticsUiState(
            totalSpending = totalSpending,
            totalDisplay = totalDisplay,
            summaryStats = summaryStats,
            categoryBreakdown = categoryBreakdown,
            categoryRows = categoryRows,
            peopleRows = peopleRows,
            tagRows = tagRows,
            topMerchants = topMerchants,
            transactionCount = cashflowTransactions.size,
            averageAmount = averageAmount,
            topCategory = topCategory?.name,
            topCategoryPercentage = topCategory?.percentage ?: 0f,
            currency = displayCurrency,
            baseCurrency = baseCurrency,
            availableCurrencies = allCurrencies,
            isLoading = false,
            chartPoints = trend.points,
            chartBars = trend.bars,
            heatmapCounts = trend.heatmapCounts,
            heatmapIntensity = trend.heatmapIntensity,
            heatmapWeeks = trend.heatmapWeeks,
            heatmapEndDate = trend.heatmapEndDate,
            isCoupleTrackingEnabled = coupleState.coupleEnabled,
            activeViewMode = coupleState.viewMode,
            partnerName = coupleState.partnerName,
            myDeviceId = myDeviceId,
            conversionFailureCount = conversionFailureCount,
            isNetCashflowMode = isNetCashflowMode
        )
    }

    private fun computeTrendAggregation(
        transactions: List<TransactionEntity>,
        period: TimePeriod,
        startDate: LocalDate,
        endDate: LocalDate
    ): TrendAggregation {
        val today = LocalDate.now()
        val maxTxnDate = transactions.maxOfOrNull { it.dateTime.toLocalDate() }
        val effectiveEndDate = if (maxTxnDate != null && maxTxnDate.isAfter(minOf(endDate, today))) {
            minOf(endDate, maxTxnDate)
        } else {
            minOf(endDate, today)
        }
        val daysInRange = ChronoUnit.DAYS.between(startDate, effectiveEndDate).coerceAtLeast(0L)
        val yearsInRange = ChronoUnit.YEARS.between(startDate, effectiveEndDate).coerceAtLeast(0L)

        val shouldAggregateByYear = (period == TimePeriod.ALL || period == TimePeriod.CUSTOM) && yearsInRange >= 2
        val shouldAggregateByMonth = period == TimePeriod.CURRENT_FY ||
            ((period == TimePeriod.ALL || period == TimePeriod.CUSTOM) && daysInRange > 31 && !shouldAggregateByYear)

        val points = mutableListOf<VittifyChartPoint>()
        val bars = mutableListOf<VittifyChartBar>()

        // Single-pass daily sums for both line/bar daily mode and Canvas heatmap.
        val dailyAmounts = HashMap<LocalDate, BigDecimal>(64)
        val dailyCounts = HashMap<LocalDate, Int>(64)
        var maxAbsDailyAmount = BigDecimal.ZERO
        for (tx in transactions) {
            val d = tx.dateTime.toLocalDate()
            val updated = (dailyAmounts[d] ?: BigDecimal.ZERO).add(tx.amount)
            dailyAmounts[d] = updated
            val updatedAbs = updated.abs()
            if (updatedAbs > maxAbsDailyAmount) maxAbsDailyAmount = updatedAbs
            dailyCounts[d] = (dailyCounts[d] ?: 0) + 1
        }

        when {
            shouldAggregateByYear -> {
                val byYear = HashMap<Int, BigDecimal>()
                for (tx in transactions) {
                    val y = tx.dateTime.year
                    byYear[y] = (byYear[y] ?: BigDecimal.ZERO).add(tx.amount)
                }
                val actualStartYear = if (period == TimePeriod.ALL && transactions.isNotEmpty()) {
                    transactions.minOf { it.dateTime.year }.coerceAtLeast(startDate.year)
                } else {
                    startDate.year
                }
                val endYear = effectiveEndDate.year
                for (year in actualStartYear..endYear) {
                    val date = LocalDate.of(year, 1, 1)
                    val amount = byYear[year] ?: BigDecimal.ZERO
                    points.add(VittifyChartPoint(timestamp = date.atStartOfDay(), value = amount))
                    bars.add(VittifyChartBar(label = date.format(yearLabelFormatter), value = amount))
                }
            }
            shouldAggregateByMonth -> {
                val byMonth = HashMap<YearMonth, BigDecimal>()
                for (tx in transactions) {
                    val ym = YearMonth.from(tx.dateTime)
                    byMonth[ym] = (byMonth[ym] ?: BigDecimal.ZERO).add(tx.amount)
                }
                var currentMonth = if (period == TimePeriod.ALL && transactions.isNotEmpty()) {
                    val minDate = transactions.minOf { it.dateTime.toLocalDate() }
                    YearMonth.from(if (minDate.isAfter(startDate)) minDate else startDate)
                } else {
                    YearMonth.from(startDate)
                }
                val lastMonth = YearMonth.from(effectiveEndDate)
                while (!currentMonth.isAfter(lastMonth)) {
                    val date = currentMonth.atDay(1)
                    val amount = byMonth[currentMonth] ?: BigDecimal.ZERO
                    points.add(VittifyChartPoint(timestamp = date.atStartOfDay(), value = amount))
                    bars.add(VittifyChartBar(label = date.format(monthLabelFormatter), value = amount))
                    currentMonth = currentMonth.plusMonths(1)
                }
            }
            else -> {
                var currentDate = startDate
                while (!currentDate.isAfter(effectiveEndDate)) {
                    val amount = dailyAmounts[currentDate] ?: BigDecimal.ZERO
                    points.add(VittifyChartPoint(timestamp = currentDate.atStartOfDay(), value = amount))
                    bars.add(VittifyChartBar(label = currentDate.format(dayLabelFormatter), value = amount))
                    currentDate = currentDate.plusDays(1)
                }
            }
        }

        val heatmapIntensity = if (maxAbsDailyAmount > BigDecimal.ZERO) {
            val maxFloat = maxAbsDailyAmount.toFloat()
            dailyAmounts.mapValues { (_, amt) -> (amt.abs().toFloat() / maxFloat).coerceIn(0f, 1f) }.toImmutableMap()
        } else {
            persistentMapOf()
        }
        val heatmapStart = if (period == TimePeriod.ALL && transactions.isNotEmpty()) {
            maxOf(startDate, transactions.minOf { it.dateTime.toLocalDate() })
        } else {
            startDate
        }
        val weeksToShow = ((ChronoUnit.DAYS.between(heatmapStart, effectiveEndDate).coerceAtLeast(7L) / 7L) + 1L)
            .toInt()
            .coerceIn(4, 52)

        return TrendAggregation(
            points = points.toImmutableList(),
            bars = bars.toImmutableList(),
            heatmapCounts = dailyCounts.toImmutableMap(),
            heatmapIntensity = heatmapIntensity,
            heatmapWeeks = weeksToShow,
            heatmapEndDate = effectiveEndDate
        )
    }

    private fun resolveCategoryIconSpec(categoryName: String, entity: CategoryEntity?): VittifyIconSpec {
        val resolvedRes = when {
            entity != null && !entity.iconName.isNullOrBlank() -> {
                val res = IconResolutionUtils.nameToResId(context, entity.iconName)
                if (res != 0) res else IconResolutionUtils.getSafeResId(context, entity.iconResId, 0)
            }
            entity != null && entity.iconResId != 0 -> IconResolutionUtils.getSafeResId(context, entity.iconResId, 0)
            else -> CategoryMapping.categories[categoryName]?.iconResId ?: 0
        }
        return if (resolvedRes != 0) {
            VittifyIconSpec.Drawable(resId = resolvedRes, preserveOriginalTint = true)
        } else {
            VittifyIconSpec.Vector(Icons.Rounded.Category)
        }
    }

    private fun dominantTone(typeFilter: Set<TransactionTypeFilter>): FinancialTone = when {
        typeFilter == setOf(TransactionTypeFilter.INCOME) -> FinancialTone.INCOME
        typeFilter == setOf(TransactionTypeFilter.TRANSFER) -> FinancialTone.TRANSFER
        typeFilter == setOf(TransactionTypeFilter.INVESTMENT) -> FinancialTone.INVESTMENT
        typeFilter == setOf(TransactionTypeFilter.CREDIT) -> FinancialTone.CREDIT
        TransactionTypeFilter.EXPENSE in typeFilter -> FinancialTone.EXPENSE
        else -> FinancialTone.NEUTRAL
    }

    private fun badgeToneForIndex(key: String): VittifyBadgeTone {
        val tones = VittifyBadgeTone.entries
        val idx = (key.hashCode() and 0x7FFFFFFF) % tones.size
        return tones[idx]
    }

    fun setViewMode(mode: ViewMode) {
        p2pPreferences.setActiveViewMode(mode)
    }

    fun selectPeriod(period: TimePeriod) {
        if (_selectedPeriod.value == period) return
        _uiState.update { it.copy(isLoading = true) }
        _selectedPeriod.value = period
    }

    fun toggleTransactionTypeFilter(filter: TransactionTypeFilter) {
        val current = _transactionTypeFilter.value
        val next = if (filter == TransactionTypeFilter.ALL) {
            setOf(TransactionTypeFilter.ALL)
        } else {
            val updated = current.toMutableSet()
            updated.remove(TransactionTypeFilter.ALL)
            if (!updated.add(filter)) {
                updated.remove(filter)
            }
            if (updated.isEmpty()) setOf(TransactionTypeFilter.ALL) else updated
        }
        if (next != current) {
            _uiState.update { it.copy(isLoading = true) }
            _transactionTypeFilter.value = next
        }
    }

    fun selectCurrency(currency: String?) {
        if (_selectedCurrency.value == currency) return
        _uiState.update { it.copy(isLoading = true) }
        _selectedCurrency.value = currency
    }

    fun setCustomDateRange(startDate: LocalDate, endDate: LocalDate) {
        require(startDate <= endDate) {
            "Start date ($startDate) must be before or equal to end date ($endDate)"
        }
        val newRange = startDate.toEpochDay() to endDate.toEpochDay()
        if (_selectedPeriod.value != TimePeriod.CUSTOM || _customDateRangeEpochDays.value != newRange) {
            _uiState.update { it.copy(isLoading = true) }
        }
        savedStateHandle["customDateRange"] = newRange
        _selectedPeriod.value = TimePeriod.CUSTOM
    }

    fun clearCustomDateRange() {
        savedStateHandle["customDateRange"] = null
        if (_selectedPeriod.value == TimePeriod.CUSTOM) {
            _uiState.update { it.copy(isLoading = true) }
            _selectedPeriod.value = TimePeriod.THIS_MONTH
        }
    }
}
