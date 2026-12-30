package com.reddy.vittify.presentation.ui.features.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.common.mappers.mapAccountToCardModel
import com.reddy.vittify.presentation.common.mappers.mapBudgetToCardModel
import com.reddy.vittify.presentation.common.mappers.mapTransactionToRowModel
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.charts.VittifyBalanceChart
import com.reddy.vittify.presentation.ui.components.charts.VittifyHeatmap
import com.reddy.vittify.presentation.ui.components.feedback.VittifyAccountCarouselSkeleton
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.feedback.VittifyTransactionPlatterSkeleton
import com.reddy.vittify.presentation.ui.components.financial.VittifyAccountCard
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeStack
import com.reddy.vittify.presentation.ui.components.financial.VittifyBudgetCard
import com.reddy.vittify.presentation.ui.components.financial.VittifyMoneyText
import com.reddy.vittify.presentation.ui.components.financial.VittifyStatStrip
import com.reddy.vittify.presentation.ui.components.financial.VittifySummaryCard
import com.reddy.vittify.presentation.ui.components.financial.VittifyTransactionRow
import com.reddy.vittify.presentation.ui.components.foundation.VittifyCarousel
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionOption
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.ReceiptItem
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList

@Composable
internal fun NetworthSummaryWidget(
    uiState: HomeUiState,
    onCurrencySelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    var isExpanded by remember { mutableStateOf(false) }
    var showCurrencySheet by remember { mutableStateOf(false) }

    val heroMoney = remember(uiState.totalBalance, uiState.selectedCurrency) {
        MoneyFormatter.format(uiState.totalBalance, uiState.selectedCurrency, FinancialTone.NEUTRAL)
    }
    val deltaLabel = remember(uiState.monthlyChangePercent) {
        if (uiState.monthlyChangePercent == 0) null
        else "${if (uiState.monthlyChangePercent > 0) "+" else ""}${uiState.monthlyChangePercent}%"
    }
    val subtitleText = when {
        deltaLabel != null -> "Cash flow vs ${stringResource(R.string.time_period_last_month)}"
        uiState.balanceHistoryDays > 0L -> stringResource(R.string.last_days_format, uiState.balanceHistoryDays)
        else -> stringResource(R.string.time_period_this_month)
    }

    val thisMonthLabel = stringResource(R.string.time_period_this_month)
    val lastMonthLabel = stringResource(R.string.time_period_last_month)
    val thisYearLabel = stringResource(R.string.this_year_lbl)
    val breakdownStats = remember(uiState.currentMonthTotal, uiState.lastMonthTotal, uiState.currentYearTotal, uiState.selectedCurrency) {
        buildSummaryBreakdownStats(uiState, thisMonthLabel, lastMonthLabel, thisYearLabel)
    }

    VittifySummaryCard(
        title = uiState.effectiveDisplayName.ifBlank { stringResource(R.string.net_worth) },
        heroAmount = heroMoney,
        subtitle = subtitleText,
        deltaLabel = deltaLabel,
        isExpanded = isExpanded,
        onToggleExpand = { isExpanded = !isExpanded },
        headerTrailing = if (uiState.availableCurrencies.size > 1) {
            {
                VittifyChip(
                    label = uiState.selectedCurrency,
                    variant = VittifyChipVariant.Action,
                    onClick = { showCurrencySheet = true }
                )
            }
        } else {
            null
        },
        expandedContent = {
            VittifyStatStrip(stats = breakdownStats)
            if (uiState.balanceHistory.size >= 2) {
                Spacer(modifier = Modifier.height(spacing.compact))
                VittifyBalanceChart(
                    points = uiState.balanceHistory,
                    currencyCode = uiState.selectedCurrency
                )
            }
        },
        modifier = modifier.padding(horizontal = spacing.scaledStandard)
    )

    if (showCurrencySheet) {
        val options = remember(uiState.availableCurrencies) {
            uiState.availableCurrencies.map { code ->
                VittifySelectionOption(
                    key = code,
                    title = code,
                    trailingText = CurrencyFormatter.getCurrencySymbol(code)
                )
            }.toImmutableList()
        }
        VittifySelectionBottomSheet(
            title = stringResource(R.string.select_currency),
            options = options,
            selectedKeys = persistentSetOf(uiState.selectedCurrency),
            onDismiss = { showCurrencySheet = false },
            onSingleSelect = { code: String ->
                onCurrencySelected(code)
                showCurrencySheet = false
            }
        )
    }
}

@Composable
internal fun FinancialOverviewWidget(
    uiState: HomeUiState,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes

    val netWorthLabel = stringResource(R.string.net_worth)
    val incomeLabel = stringResource(R.string.income)
    val expensesLabel = stringResource(R.string.expense)
    val stats = remember(uiState.totalBalance, uiState.currentMonthIncome, uiState.currentMonthExpenses, uiState.selectedCurrency) {
        buildFinancialOverviewStats(uiState, netWorthLabel, incomeLabel, expensesLabel)
    }

    val subsCount = uiState.upcomingSubscriptions.size
    val subtitle = stringResource(R.string.subscriptions_count_format, subsCount)

    VittifyPlatter(
        modifier = modifier.padding(horizontal = spacing.scaledStandard),
        shape = shapes.hero,
        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        VittifySectionHeader(
            title = stringResource(R.string.financial_overview),
            subtitle = subtitle
        )
        Spacer(modifier = Modifier.height(spacing.tight))
        VittifyStatStrip(stats = stats, wrappedInPlatter = false)
    }
}

@Composable
internal fun HeatmapDashboardWidget(
    uiState: HomeUiState,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    Column(
        modifier = modifier.padding(horizontal = spacing.scaledStandard),
        verticalArrangement = Arrangement.spacedBy(spacing.tight)
    ) {
        VittifySectionHeader(title = stringResource(R.string.chart_type_heatmap))
        VittifyHeatmap(countsByDate = uiState.transactionHeatmap)
    }
}

@Composable
internal fun BudgetCarouselWidget(
    uiState: HomeUiState,
    onNavigateToBudgets: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val cards = remember(uiState.activeBudgets) {
        uiState.activeBudgets.map(::mapBudgetToCardModel).toImmutableList()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.tight)
    ) {
        VittifySectionHeader(
            title = stringResource(R.string.budgets),
            actionLabel = stringResource(R.string.view_all),
            onActionClick = { onNavigateToBudgets(null) },
            modifier = Modifier.padding(horizontal = spacing.scaledStandard)
        )
        VittifyCarousel(
            items = cards,
            keyOf = { it.id }
        ) { _, cardModel ->
            VittifyBudgetCard(
                model = cardModel,
                onClick = { onNavigateToBudgets(cardModel.id) },
                modifier = Modifier.width(sizes.carouselCardWidth)
            )
        }
    }
}

@Composable
internal fun AccountCarouselWidget(
    uiState: HomeUiState,
    onManageAccounts: () -> Unit,
    onAccountClick: (bankName: String, accountLast4: String, accountId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing

    if (uiState.isLoading) {
        VittifyAccountCarouselSkeleton(modifier = modifier)
        return
    }

    val combinedAccounts = remember(uiState.creditCards, uiState.accountBalances) {
        (uiState.creditCards + uiState.accountBalances).toImmutableList()
    }
    if (combinedAccounts.isEmpty()) return

    val accountPairs = remember(combinedAccounts, context) {
        combinedAccounts.map { account -> account to mapAccountToCardModel(context, account) }.toImmutableList()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.tight)
    ) {
        VittifySectionHeader(
            title = stringResource(R.string.accounts),
            actionLabel = stringResource(R.string.view_all),
            onActionClick = onManageAccounts,
            modifier = Modifier.padding(horizontal = spacing.scaledStandard)
        )
        VittifyCarousel(
            items = accountPairs,
            keyOf = { (account, _) -> account.id }
        ) { _, (account, cardModel) ->
            VittifyAccountCard(
                model = cardModel,
                isCompactCarouselTile = true,
                onClick = { onAccountClick(account.bankName, account.accountLast4, account.id) }
            )
        }
    }
}

@Composable
internal fun UpcomingSubscriptionsWidget(
    uiState: HomeUiState,
    categoriesMap: ImmutableMap<String, CategoryEntity>,
    subcategoriesMap: ImmutableMap<String, SubcategoryEntity>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val badgeItems = remember(uiState.upcomingSubscriptions, categoriesMap, subcategoriesMap, context) {
        mapSubscriptionsToBadgeStack(context, uiState.upcomingSubscriptions, categoriesMap, subcategoriesMap)
    }
    val totalDisplay = remember(uiState.upcomingSubscriptionsTotal, uiState.upcomingSubscriptionsCurrency) {
        MoneyFormatter.format(
            amount = uiState.upcomingSubscriptionsTotal,
            currencyCode = uiState.upcomingSubscriptionsCurrency,
            tone = FinancialTone.NEUTRAL
        )
    }

    VittifyPlatter(
        modifier = modifier.padding(horizontal = spacing.scaledStandard),
        shape = shapes.hero,
        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.micro)
            ) {
                Text(
                    text = stringResource(R.string.subscriptions_count_format, uiState.upcomingSubscriptions.size),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                    verticalAlignment = Alignment.Bottom
                ) {
                    VittifyMoneyText(
                        money = totalDisplay,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        showDirection = false
                    )
                    Text(
                        text = stringResource(R.string.per_month),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            VittifyBadgeStack(items = badgeItems)
        }
    }
}

@Composable
internal fun RecentTransactionsWidget(
    uiState: HomeUiState,
    categoriesMap: ImmutableMap<String, CategoryEntity>,
    subcategoriesMap: ImmutableMap<String, SubcategoryEntity>,
    accountsMap: ImmutableMap<String, AccountBalanceEntity>,
    onSearchClick: () -> Unit,
    onViewAllClick: () -> Unit,
    onTransactionClick: (Long, String) -> Unit,
    onDeleteTransaction: (TransactionEntity) -> Unit,
    onHardDeleteTransaction: (TransactionEntity) -> Unit = {},
    onDuplicateTransaction: ((TransactionEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes

    val mappedRows = remember(
        uiState.recentTransactions,
        categoriesMap,
        subcategoriesMap,
        accountsMap,
        uiState.convertedAmounts,
        uiState.splitTransactionIds,
        uiState.selectedCurrency,
        uiState.isCoupleTrackingEnabled,
        uiState.activeViewMode,
        uiState.myUserId,
        uiState.partnerName,
        context
    ) {
        uiState.recentTransactions.map { transaction ->
            transaction to mapTransactionToRowModel(
                context = context,
                transaction = transaction,
                categoriesMap = categoriesMap,
                subcategoriesMap = subcategoriesMap,
                accountsMap = accountsMap,
                convertedAmounts = uiState.convertedAmounts,
                splitTransactionIds = uiState.splitTransactionIds,
                baseCurrency = uiState.selectedCurrency,
                isCoupleTrackingEnabled = uiState.isCoupleTrackingEnabled,
                activeViewMode = uiState.activeViewMode,
                myUserId = uiState.myUserId,
                partnerName = uiState.partnerName
            )
        }.toImmutableList()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.scaledStandard),
        verticalArrangement = Arrangement.spacedBy(spacing.tight)
    ) {
        VittifySectionHeader(
            title = stringResource(R.string.recent),
            actionLabel = stringResource(R.string.search),
            onActionClick = onSearchClick
        )

        when {
            uiState.isLoading -> {
                VittifyTransactionPlatterSkeleton(count = 3)
            }
            mappedRows.isEmpty() -> {
                VittifyPlatter(shape = shapes.hero) {
                    VittifyStateView(
                        mode = VittifyStateMode.Empty,
                        title = stringResource(R.string.no_transactions_yet),
                        message = "Your spending story starts here.",
                        icon = Iconax.ReceiptItem
                    )
                }
            }
            else -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)
                ) {
                    mappedRows.forEachIndexed { index, (transaction, rowModel) ->
                        val position = when {
                            mappedRows.size == 1 -> ListItemPosition.Single
                            index == 0 -> ListItemPosition.Top
                            index == mappedRows.lastIndex -> ListItemPosition.Bottom
                            else -> ListItemPosition.Middle
                        }
                        VittifyTransactionRow(
                            model = rowModel,
                            position = position,
                            onClick = { onTransactionClick(transaction.id, "transaction_${transaction.id}") },
                            onDuplicate = if (transaction.transactionType.isBalanceMarker()) null else {
                                onDuplicateTransaction?.let { duplicate -> { duplicate(transaction) } }
                            },
                            onDelete = { onDeleteTransaction(transaction) },
                            onHardDelete = { onHardDeleteTransaction(transaction) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(spacing.micro))
                VittifyButton(
                    text = stringResource(R.string.view_all),
                    onClick = onViewAllClick,
                    variant = VittifyButtonVariant.Tonal,
                    size = VittifyButtonSize.Medium,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
