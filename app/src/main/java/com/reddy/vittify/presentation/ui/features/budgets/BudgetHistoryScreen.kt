package com.reddy.vittify.presentation.ui.features.budgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.BudgetType
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.charts.VittifyBalanceChart
import com.reddy.vittify.presentation.ui.components.charts.VittifyChartPoint
import com.reddy.vittify.presentation.ui.components.charts.VittifyProgressBar
import com.reddy.vittify.presentation.ui.components.feedback.VittifyChartCardSkeleton
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.feedback.VittifyTransactionPlatterSkeleton
import com.reddy.vittify.presentation.ui.components.financial.VittifyMoneyText
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.toImmutableList
import java.time.LocalDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetHistoryScreen(
    budgetId: Long,
    onNavigateBack: () -> Unit,
    onNavigateToDetail: (Long, LocalDateTime?, LocalDateTime?) -> Unit = { _, _, _ -> },
    viewModel: BudgetHistoryViewModel = hiltViewModel()
) {
    val spacing = VittifyTheme.spacing
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val lazyListState = rememberLazyListState()

    LaunchedEffect(budgetId) {
        viewModel.loadBudgetHistory(budgetId)
    }

    val chartPoints = remember(uiState.chartPoints) {
        uiState.chartPoints.toImmutableList()
    }

    VittifyScreenScaffold(
        scrollBehavior = scrollBehavior,
        bottomPadding = spacing.none,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        isLoading = uiState.isLoading,
        isEmpty = !uiState.isLoading && uiState.periods.isEmpty(),
        loadingContent = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = spacing.standard, vertical = spacing.standard),
                verticalArrangement = Arrangement.spacedBy(spacing.standard)
            ) {
                VittifyChartCardSkeleton()
                VittifyTransactionPlatterSkeleton(count = 4)
            }
        },
        emptyContent = {
            VittifyStateView(
                mode = VittifyStateMode.Empty,
                title = stringResource(R.string.budget_history),
                message = stringResource(R.string.no_transactions_yet),
                icon = Icons.Rounded.History
            )
        },
        topBar = {
            VittifyTopAppBar(
                scrollBehavior = scrollBehavior,
                mode = VittifyTopBarMode.CollapsingLarge(
                    title = uiState.budget?.name ?: stringResource(R.string.budget_history),
                    onBackClick = onNavigateBack
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            state = lazyListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                top = innerPadding.calculateTopPadding() + spacing.tight,
                bottom = innerPadding.calculateBottomPadding() + spacing.hero
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)
        ) {
            if (chartPoints.isNotEmpty()) {
                item(key = "history_chart") {
                    VittifyBalanceChart(
                        points = chartPoints,
                        currencyCode = uiState.budget?.currency ?: "INR",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = spacing.compact)
                    )
                }
            }

            itemsIndexed(
                items = uiState.periods,
                key = { _, period -> period.startDate.toString() }
            ) { index, period ->
                BudgetHistoryItem(
                    period = period,
                    isSavings = uiState.budget?.budgetType == BudgetType.SAVINGS,
                    position = ListItemPosition.from(index, uiState.periods.size),
                    onClick = {
                        uiState.budget?.let { budget ->
                            onNavigateToDetail(budget.id, period.startDate, period.endDate)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun BudgetHistoryItem(
    period: BudgetPeriodHistory,
    isSavings: Boolean,
    position: ListItemPosition,
    onClick: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val colors = VittifyTheme.colors
    val percent = (period.percentUsed * 100).toInt()
    val tone = when {
        isSavings && period.isOverBudget -> FinancialTone.INCOME
        isSavings -> FinancialTone.NEUTRAL
        period.isOverBudget -> FinancialTone.EXPENSE
        else -> FinancialTone.NEUTRAL
    }
    val chipAccent = when {
        isSavings -> colors.income
        period.isOverBudget -> colors.expense
        else -> colors.income
    }

    VittifyPlatter(
        shape = VittifyTheme.shapes.forListPosition(position),
        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
        onClick = onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = period.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                VittifyChip(
                    label = "$percent%",
                    variant = VittifyChipVariant.StatusTag,
                    accentColor = chipAccent,
                    compact = true
                )
            }

            VittifyProgressBar(
                progress = period.percentUsed,
                useThresholdColors = !isSavings,
                fillColorOverride = if (isSavings) colors.income else null
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                VittifyMoneyText(
                    money = MoneyFormatter.format(period.spent, period.currency, tone = tone),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    showDirection = false
                )
                VittifyMoneyText(
                    money = MoneyFormatter.format(period.amount, period.currency),
                    style = MaterialTheme.typography.bodySmall,
                    showDirection = false,
                    colorOverride = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
