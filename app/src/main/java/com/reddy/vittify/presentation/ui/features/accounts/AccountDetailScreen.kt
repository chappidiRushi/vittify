package com.reddy.vittify.presentation.ui.features.accounts

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.reddy.vittify.R
import com.reddy.vittify.data.sync.ViewMode
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.common.mappers.mapAccountToCardModel
import com.reddy.vittify.presentation.common.mappers.mapTransactionToRowModel
import com.reddy.vittify.presentation.navigation.TransactionDetail
import com.reddy.vittify.presentation.navigation.safeNavigate
import com.reddy.vittify.presentation.navigation.safePopBackStack
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipItem
import com.reddy.vittify.presentation.ui.components.buttons.VittifyFilterChipRow
import com.reddy.vittify.presentation.ui.components.charts.VittifyBalanceChart
import com.reddy.vittify.presentation.ui.components.charts.VittifyChartPoint
import com.reddy.vittify.presentation.ui.components.feedback.VittifyAccountCardSkeleton
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.feedback.VittifyTransactionPlatterSkeleton
import com.reddy.vittify.presentation.ui.components.feedback.VittifyTransactionTotalsSkeleton
import com.reddy.vittify.presentation.ui.components.financial.VittifyAccountCard
import com.reddy.vittify.presentation.ui.components.financial.VittifyStatItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyStatStrip
import com.reddy.vittify.presentation.ui.components.financial.VittifyTransactionRow
import com.reddy.vittify.presentation.ui.components.foundation.VittifyFoldableSection
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SharedTransitionScope.AccountDetailScreen(
    navController: NavController,
    bankName: String = "",
    accountLast4: String = "",
    accountDetailViewModel: AccountDetailViewModel = hiltViewModel(),
    animatedContentScope: AnimatedVisibilityScope? = null
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing

    val uiState by accountDetailViewModel.uiState.collectAsState()
    val selectedDateRange by accountDetailViewModel.selectedDateRange.collectAsState()
    val categoriesMap by accountDetailViewModel.categoriesMap.collectAsStateWithLifecycle()
    val subcategoriesMap by accountDetailViewModel.subcategoriesMap.collectAsStateWithLifecycle()

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val lazyListState = rememberLazyListState()
    var chartExpanded by remember { mutableStateOf(false) }

    val rangeLabels = remember {
        mapOf(
            DateRange.LAST_7_DAYS to R.string.range_last_7_days,
            DateRange.LAST_30_DAYS to R.string.range_last_30_days,
            DateRange.LAST_3_MONTHS to R.string.range_last_3_months,
            DateRange.LAST_6_MONTHS to R.string.range_last_6_months,
            DateRange.LAST_YEAR to R.string.range_last_year,
            DateRange.ALL_TIME to R.string.range_all_time
        )
    }

    val rangeChipItems = DateRange.entries.map { range ->
        VittifyChipItem(
            key = range,
            label = stringResource(rangeLabels[range] ?: R.string.range_all_time),
            selected = selectedDateRange == range
        )
    }.toImmutableList()

    val accountsMap = remember(uiState.currentBalance) {
        uiState.currentBalance?.let { mapOf(it.id to it) } ?: emptyMap()
    }

    val chartPoints = remember(uiState.balanceChartData) {
        uiState.balanceChartData.toImmutableList()
    }

    val incomeLabel = stringResource(R.string.income)
    val expenseLabel = stringResource(R.string.expenses)
    val netLabel = stringResource(R.string.net_balance)
    val summaryStats = remember(uiState.totalIncome, uiState.totalExpenses, uiState.netBalance, uiState.primaryCurrency, incomeLabel, expenseLabel, netLabel) {
        persistentListOf(
            VittifyStatItem(
                label = incomeLabel,
                money = MoneyFormatter.format(uiState.totalIncome, uiState.primaryCurrency, FinancialTone.INCOME, showDirection = true)
            ),
            VittifyStatItem(
                label = expenseLabel,
                money = MoneyFormatter.format(uiState.totalExpenses, uiState.primaryCurrency, FinancialTone.EXPENSE, showDirection = true)
            ),
            VittifyStatItem(
                label = netLabel,
                money = MoneyFormatter.format(uiState.netBalance, uiState.primaryCurrency, FinancialTone.NEUTRAL)
            )
        )
    }

    val sharedModifier = if (animatedContentScope != null) {
        Modifier
            .sharedBounds(
                rememberSharedContentState(key = "account_${bankName}_${accountLast4}"),
                animatedVisibilityScope = animatedContentScope,
                boundsTransform = { _, _ ->
                    spring(
                        stiffness = Spring.StiffnessLow,
                        dampingRatio = Spring.DampingRatioLowBouncy
                    )
                },
                resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.Fit, Alignment.Center)
            )
            .skipToLookaheadSize()
    } else {
        Modifier
    }

    Box(modifier = Modifier.fillMaxSize().then(sharedModifier)) {
        VittifyScreenScaffold(
            scrollBehavior = scrollBehavior,
            bottomPadding = spacing.none,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            topBar = {
                VittifyTopAppBar(
                    scrollBehavior = scrollBehavior,
                    mode = VittifyTopBarMode.CollapsingLarge(
                        title = uiState.bankName.ifEmpty { stringResource(R.string.account_details) },
                        subtitle = if (accountLast4.isNotBlank()) "•••• $accountLast4" else null,
                        onBackClick = { navController.safePopBackStack() }
                    )
                )
            }
        ) { innerPadding ->
            LazyColumn(
                state = lazyListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + spacing.tight,
                    bottom = innerPadding.calculateBottomPadding() + spacing.hero
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.standard)
            ) {
                item(key = "account_card") {
                    Box(modifier = Modifier.padding(horizontal = spacing.standard)) {
                        val account = uiState.currentBalance
                        if (account != null) {
                            val model = remember(account, context) {
                                mapAccountToCardModel(context, account)
                            }
                            VittifyAccountCard(
                                model = model,
                                isCompactCarouselTile = false
                            )
                        } else if (uiState.isLoading) {
                            VittifyAccountCardSkeleton()
                        }
                    }
                }

                item(key = "date_ranges") {
                    VittifyFilterChipRow(
                        items = rangeChipItems,
                        onItemClick = { item -> accountDetailViewModel.selectDateRange(item.key) }
                    )
                }

                if (chartPoints.isNotEmpty()) {
                    item(key = "balance_chart") {
                        VittifyPlatter(modifier = Modifier.padding(horizontal = spacing.standard)) {
                            VittifyFoldableSection(
                                title = stringResource(R.string.balance_trend),
                                subtitle = selectedDateRange.getLocalizedLabel(),
                                leadingIcon = Icons.AutoMirrored.Rounded.ShowChart,
                                expanded = chartExpanded,
                                onToggle = { chartExpanded = !chartExpanded }
                            ) {
                                VittifyBalanceChart(
                                    points = chartPoints,
                                    currencyCode = uiState.primaryCurrency,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                item(key = "summary_stats") {
                    Box(modifier = Modifier.padding(horizontal = spacing.standard)) {
                        if (uiState.isLoading && uiState.transactions.isEmpty()) {
                            VittifyTransactionTotalsSkeleton()
                        } else {
                            VittifyStatStrip(stats = summaryStats)
                        }
                    }
                }

                item(key = "tx_header") {
                    VittifySectionHeader(
                        title = stringResource(R.string.transactions_count, uiState.transactions.size),
                        modifier = Modifier.padding(horizontal = spacing.standard)
                    )
                }

                if (uiState.isLoading && uiState.transactions.isEmpty()) {
                    item(key = "tx_skeleton") {
                        Box(modifier = Modifier.padding(horizontal = spacing.standard)) {
                            VittifyTransactionPlatterSkeleton(count = 4)
                        }
                    }
                } else if (uiState.transactions.isEmpty()) {
                    item(key = "tx_empty") {
                        VittifyPlatter(modifier = Modifier.padding(horizontal = spacing.standard)) {
                            VittifyStateView(
                                mode = VittifyStateMode.Empty,
                                title = stringResource(R.string.no_transactions_found),
                                message = stringResource(R.string.transactions_appear_here),
                                icon = Icons.AutoMirrored.Rounded.ReceiptLong
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = uiState.transactions,
                        key = { _, tx -> tx.id }
                    ) { index, transaction ->
                        val rowModel = remember(
                            transaction,
                            categoriesMap,
                            subcategoriesMap,
                            accountsMap,
                            uiState.convertedAmounts,
                            uiState.splitTransactionIds,
                            uiState.baseCurrency
                        ) {
                            mapTransactionToRowModel(
                                context = context,
                                transaction = transaction,
                                categoriesMap = categoriesMap,
                                subcategoriesMap = subcategoriesMap,
                                accountsMap = accountsMap,
                                convertedAmounts = uiState.convertedAmounts,
                                splitTransactionIds = uiState.splitTransactionIds,
                                baseCurrency = uiState.baseCurrency,
                                isCoupleTrackingEnabled = false,
                                activeViewMode = ViewMode.PERSONAL,
                                myUserId = "",
                                partnerName = null
                            )
                        }
                        VittifyTransactionRow(
                            model = rowModel,
                            position = ListItemPosition.from(index, uiState.transactions.size),
                            onClick = {
                                navController.safeNavigate(
                                    TransactionDetail(
                                        transactionId = transaction.id,
                                        sharedElementKey = "transaction_${transaction.id}"
                                    )
                                )
                            },
                            modifier = Modifier.padding(horizontal = spacing.standard)
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(spacing.standard)) }
            }
        }
    }
}

@Composable
fun DateRange.getLocalizedLabel(): String = when (this) {
    DateRange.LAST_7_DAYS -> stringResource(R.string.range_last_7_days)
    DateRange.LAST_30_DAYS -> stringResource(R.string.range_last_30_days)
    DateRange.LAST_3_MONTHS -> stringResource(R.string.range_last_3_months)
    DateRange.LAST_6_MONTHS -> stringResource(R.string.range_last_6_months)
    DateRange.LAST_YEAR -> stringResource(R.string.range_last_year)
    DateRange.ALL_TIME -> stringResource(R.string.range_all_time)
}
