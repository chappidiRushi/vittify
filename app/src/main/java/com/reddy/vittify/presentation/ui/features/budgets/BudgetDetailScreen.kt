package com.reddy.vittify.presentation.ui.features.budgets

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.core.graphics.toColorInt
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.BudgetType
import com.reddy.vittify.data.sync.ViewMode
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.common.icons.CategoryMapping
import com.reddy.vittify.presentation.common.mappers.mapBudgetToCardModel
import com.reddy.vittify.presentation.common.mappers.mapTransactionToRowModel
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.charts.VittifyChartSlice
import com.reddy.vittify.presentation.ui.components.charts.VittifyDonutChart
import com.reddy.vittify.presentation.ui.components.charts.VittifyProgressBar
import com.reddy.vittify.presentation.ui.components.feedback.VittifyAccountCardSkeleton
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.feedback.VittifyTransactionPlatterSkeleton
import com.reddy.vittify.presentation.ui.components.financial.VittifyBudgetCard
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyMoneyText
import com.reddy.vittify.presentation.ui.components.financial.VittifyTransactionRow
import com.reddy.vittify.presentation.ui.components.financial.resolveCategoryIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyDashedDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.features.categories.CategoriesViewModel
import com.reddy.vittify.presentation.ui.util.ToastManager
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter
import kotlinx.collections.immutable.toImmutableList
import java.math.BigDecimal
import java.time.format.DateTimeFormatter

private val BUDGET_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SharedTransitionScope.BudgetDetailScreen(
    budgetId: Long,
    startDate: String? = null,
    endDate: String? = null,
    onNavigateBack: () -> Unit,
    onNavigateToHistory: (Long) -> Unit = {},
    onTransactionClick: (Long, String?) -> Unit,
    budgetViewModel: BudgetViewModel = hiltViewModel(),
    categoriesViewModel: CategoriesViewModel = hiltViewModel(),
    animatedContentScope: AnimatedContentScope? = null,
    sharedElementKey: String? = null
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing

    val uiState by budgetViewModel.uiState.collectAsStateWithLifecycle()
    val editBudgetState by budgetViewModel.editBudgetState.collectAsStateWithLifecycle()
    val categories by categoriesViewModel.categories.collectAsStateWithLifecycle()
    val subcategories by categoriesViewModel.subcategories.collectAsStateWithLifecycle()

    val categoriesMap = remember(categories) { categories.associateBy { it.name } }
    val subcategoriesMap = remember(subcategories) {
        subcategories.values.flatten().associateBy { it.name }
    }
    val accountsMap = remember(uiState.allAccounts) {
        uiState.allAccounts.associateBy { it.id }
    }

    var showEditSheet by remember { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val lazyListState = rememberLazyListState()

    LaunchedEffect(budgetId, startDate, endDate) {
        budgetViewModel.selectBudget(budgetId, startDate, endDate)
    }

    DisposableEffect(Unit) {
        onDispose { budgetViewModel.clearSelectedBudget() }
    }

    val budgetWithSpending = uiState.selectedBudget
    val transactions = uiState.selectedBudgetTransactions

    if (showEditSheet) {
        VittifyModalBottomSheet(
            onDismissRequest = {
                showEditSheet = false
                budgetViewModel.clearEditState()
            }
        ) {
            EditBudgetSheet(
                budgetState = editBudgetState,
                categories = categories,
                subcategoriesMap = subcategories,
                allAccounts = uiState.allAccounts,
                allTags = uiState.allTags,
                onAmountChange = budgetViewModel::updateBudgetAmount,
                onNameChange = budgetViewModel::updateBudgetName,
                onStartDateChange = budgetViewModel::updateStartDate,
                onEndDateChange = budgetViewModel::updateEndDate,
                onPeriodTypeChange = budgetViewModel::updatePeriodType,
                onTrackTypeChange = budgetViewModel::updateTrackType,
                onBudgetTypeChange = budgetViewModel::updateBudgetType,
                onAccountIdsChange = budgetViewModel::updateAccountIds,
                onColorChange = budgetViewModel::updateColor,
                onAddCategoryLimit = budgetViewModel::addCategoryLimit,
                onRemoveCategoryLimit = budgetViewModel::removeCategoryLimit,
                onScopeModeChange = budgetViewModel::updateScopeMode,
                onNetReimbursementsChange = budgetViewModel::updateNetReimbursements,
                onScopeCategoriesChange = budgetViewModel::updateScopeCategories,
                onScopeEventTagIdsChange = budgetViewModel::updateScopeEventTagIds,
                onScopePersonTagIdsChange = budgetViewModel::updateScopePersonTagIds,
                onQuickCreateTag = budgetViewModel::quickCreateTag,
                onSave = {
                    budgetViewModel.saveBudget(
                        onSuccess = {
                            showEditSheet = false
                            budgetViewModel.clearEditState()
                        },
                        onError = { ToastManager.showError(it) }
                    )
                },
                onDelete = {
                    val currentId = budgetWithSpending?.budget?.id
                    if (currentId != null) {
                        budgetViewModel.deleteBudget(
                            budgetId = currentId,
                            onSuccess = {
                                showEditSheet = false
                                budgetViewModel.clearEditState()
                                onNavigateBack()
                            },
                            onError = { ToastManager.showError(it) }
                        )
                    }
                },
                onDismiss = {
                    showEditSheet = false
                    budgetViewModel.clearEditState()
                }
            )
        }
    }

    val sharedModifier = if (animatedContentScope != null && sharedElementKey != null) {
        Modifier.sharedBounds(
            rememberSharedContentState(key = sharedElementKey),
            animatedVisibilityScope = animatedContentScope,
            boundsTransform = { _, _ ->
                spring(stiffness = Spring.StiffnessLow, dampingRatio = Spring.DampingRatioNoBouncy)
            }
        )
    } else {
        Modifier
    }

    Box(modifier = Modifier.fillMaxSize().then(sharedModifier)) {
        VittifyScreenScaffold(
            scrollBehavior = scrollBehavior,
            bottomPadding = spacing.none,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            isLoading = uiState.isLoading && budgetWithSpending == null,
            loadingContent = {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = spacing.standard, vertical = spacing.standard),
                    verticalArrangement = Arrangement.spacedBy(spacing.standard)
                ) {
                    VittifyAccountCardSkeleton()
                    VittifyTransactionPlatterSkeleton(count = 4)
                }
            },
            topBar = {
                VittifyTopAppBar(
                    scrollBehavior = scrollBehavior,
                    mode = VittifyTopBarMode.CollapsingLarge(
                        title = budgetWithSpending?.budget?.name ?: stringResource(R.string.budgets),
                        onBackClick = onNavigateBack,
                        actions = {
                            if (budgetWithSpending != null) {
                                VittifyIconButton(
                                    icon = Icons.Rounded.Edit,
                                    contentDescription = stringResource(R.string.edit_budget),
                                    onClick = {
                                        budgetViewModel.initEditBudget(budgetWithSpending.budget)
                                        showEditSheet = true
                                    },
                                    variant = VittifyIconButtonVariant.Tonal
                                )
                            }
                        }
                    )
                )
            }
        ) { innerPadding ->
            if (budgetWithSpending != null) {
                val cardModel = remember(budgetWithSpending) {
                    mapBudgetToCardModel(budgetWithSpending)
                }
                val isSavings = budgetWithSpending.budget.budgetType == BudgetType.SAVINGS
                val otherLabel = stringResource(R.string.other_categories)
                val fallbackColor = VittifyTheme.colors.income
                val otherColor = MaterialTheme.colorScheme.outlineVariant
                val donutSlices = remember(uiState.categoryLimitsWithSpending, categoriesMap, budgetWithSpending, context, fallbackColor, otherColor, otherLabel) {
                    val limits = uiState.categoryLimitsWithSpending
                    val allocatedSum = limits.fold(BigDecimal.ZERO) { acc, item -> acc + item.currentSpending }
                    val unallocated = (budgetWithSpending.currentSpending - allocatedSum).coerceAtLeast(BigDecimal.ZERO)
                    val total = allocatedSum + unallocated
                    val limitSlices = limits.filter { it.currentSpending > BigDecimal.ZERO }.map { limitWithSpending ->
                        val cat = categoriesMap[limitWithSpending.limit.categoryName]
                        val mappedColor = cat?.color?.let { hex ->
                            runCatching { Color(hex.toColorInt()) }.getOrNull()
                        } ?: CategoryMapping.categories[limitWithSpending.limit.categoryName]?.color ?: fallbackColor
                        val pct = if (total > BigDecimal.ZERO) {
                            (limitWithSpending.currentSpending.toFloat() / total.toFloat()) * 100f
                        } else 0f
                        VittifyChartSlice(
                            id = limitWithSpending.limit.categoryName,
                            label = limitWithSpending.limit.categoryName,
                            formattedAmount = CurrencyFormatter.formatCurrency(
                                limitWithSpending.currentSpending,
                                budgetWithSpending.budget.currency
                            ),
                            percentage = pct,
                            color = mappedColor,
                            iconSpec = resolveCategoryIconSpec(
                                context = context,
                                iconName = cat?.iconName,
                                iconResId = cat?.iconResId ?: 0,
                                fallbackVector = Icons.Rounded.Category
                            )
                        )
                    }
                    val allSlices = if (unallocated > BigDecimal.ZERO) {
                        val otherPct = if (total > BigDecimal.ZERO) {
                            (unallocated.toFloat() / total.toFloat()) * 100f
                        } else 0f
                        limitSlices + VittifyChartSlice(
                            id = "__other__",
                            label = otherLabel,
                            formattedAmount = CurrencyFormatter.formatCurrency(
                                unallocated,
                                budgetWithSpending.budget.currency
                            ),
                            percentage = otherPct,
                            color = otherColor,
                            iconSpec = resolveCategoryIconSpec(
                                context = context,
                                iconName = null,
                                iconResId = 0,
                                fallbackVector = Icons.Rounded.Category
                            )
                        )
                    } else {
                        limitSlices
                    }
                    allSlices.toImmutableList()
                }
                val totalAllocatedSpent = remember(uiState.categoryLimitsWithSpending, budgetWithSpending) {
                    val allocatedSum = uiState.categoryLimitsWithSpending.fold(BigDecimal.ZERO) { acc, item -> acc + item.currentSpending }
                    val displaySum = allocatedSum.max(budgetWithSpending.currentSpending)
                    CurrencyFormatter.formatCurrency(displaySum, budgetWithSpending.budget.currency)
                }

                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = innerPadding.calculateTopPadding() + spacing.tight,
                        bottom = innerPadding.calculateBottomPadding() + spacing.hero * 3
                    ),
                    verticalArrangement = Arrangement.spacedBy(spacing.standard)
                ) {
                    item(key = "hero_budget") {
                        Box(modifier = Modifier.padding(horizontal = spacing.standard)) {
                            VittifyBudgetCard(
                                model = cardModel,
                                onHistoryClick = { onNavigateToHistory(budgetWithSpending.budget.id) },
                                historyContentDescription = stringResource(R.string.budget_history)
                            )
                        }
                    }

                    if (budgetWithSpending.hasEmptyScopeWarning || budgetWithSpending.reimbursedAmount > BigDecimal.ZERO) {
                        item(key = "scope_notice") {
                            Column(
                                modifier = Modifier.padding(horizontal = spacing.standard),
                                verticalArrangement = Arrangement.spacedBy(spacing.micro)
                            ) {
                                if (budgetWithSpending.hasEmptyScopeWarning) {
                                    Text(
                                        text = "No active scope filters remain. Edit this budget to choose a category, tag, or person.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VittifyTheme.colors.warning
                                    )
                                }
                                if (budgetWithSpending.reimbursedAmount > BigDecimal.ZERO) {
                                    Text(
                                        text = "Gross ${CurrencyFormatter.formatCurrency(budgetWithSpending.grossSpending, budgetWithSpending.budget.currency)} minus ${CurrencyFormatter.formatCurrency(budgetWithSpending.reimbursedAmount, budgetWithSpending.budget.currency)} repaid",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VittifyTheme.colors.income
                                    )
                                }
                            }
                        }
                    }

                    item(key = "date_span") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.standard),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                        ) {
                            Text(
                                text = budgetWithSpending.budget.startDate.format(BUDGET_DATE_FORMATTER),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            VittifyDashedDivider(modifier = Modifier.weight(1f))
                            Text(
                                text = budgetWithSpending.budget.endDate.format(BUDGET_DATE_FORMATTER),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (uiState.categoryLimitsWithSpending.isNotEmpty()) {
                        item(key = "category_limits") {
                            val colors = VittifyTheme.colors
                            Column(
                                modifier = Modifier.padding(horizontal = spacing.standard),
                                verticalArrangement = Arrangement.spacedBy(spacing.tight)
                            ) {
                                VittifySectionHeader(title = stringResource(R.string.category_limits))
                                VittifyPlatter {
                                    Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                                        uiState.categoryLimitsWithSpending.forEachIndexed { idx, limitWithSpending ->
                                            val cat = categoriesMap[limitWithSpending.limit.categoryName]
                                            val currency = budgetWithSpending.budget.currency
                                            val isOver = limitWithSpending.isOverLimit
                                            val rawPercent = if (limitWithSpending.limit.limitAmount > BigDecimal.ZERO) {
                                                ((limitWithSpending.currentSpending.toFloat() / limitWithSpending.limit.limitAmount.toFloat()) * 100f).toInt()
                                            } else 0
                                            val statusTone = when {
                                                isSavings && isOver -> FinancialTone.INCOME
                                                isSavings -> FinancialTone.NEUTRAL
                                                isOver -> FinancialTone.EXPENSE
                                                else -> FinancialTone.NEUTRAL
                                            }
                                            val statusColor = when {
                                                isSavings -> colors.income
                                                isOver -> colors.expense
                                                else -> colors.income
                                            }
                                            val statusText = when {
                                                isSavings && isOver -> stringResource(R.string.goal_reached)
                                                isOver -> stringResource(
                                                    R.string.exceeded_by
                                                ) + " " + CurrencyFormatter.formatCurrency(limitWithSpending.remaining.abs(), currency)
                                                isSavings -> CurrencyFormatter.formatCurrency(limitWithSpending.remaining.abs(), currency) + " " + stringResource(R.string.to_go).lowercase()
                                                else -> stringResource(
                                                    R.string.budget_left_format,
                                                    CurrencyFormatter.formatCurrency(limitWithSpending.remaining.abs(), currency),
                                                    CurrencyFormatter.formatCurrency(limitWithSpending.limit.limitAmount, currency)
                                                )
                                            }
                                            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                                                ) {
                                                    VittifyCategoryBadge(
                                                        iconSpec = resolveCategoryIconSpec(
                                                            context = context,
                                                            iconName = cat?.iconName,
                                                            iconResId = cat?.iconResId ?: 0,
                                                            fallbackVector = Icons.Rounded.Category
                                                        ),
                                                        tone = if (isSavings) VittifyBadgeTone.GREEN else VittifyBadgeTone.ORANGE
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = limitWithSpending.limit.categoryName,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Text(
                                                            text = statusText,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = statusColor
                                                        )
                                                    }
                                                    Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                                                        VittifyMoneyText(
                                                            money = MoneyFormatter.format(limitWithSpending.currentSpending, currency, tone = statusTone),
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            showDirection = false
                                                        )
                                                        Text(
                                                            text = stringResource(
                                                                R.string.of_limit_format,
                                                                CurrencyFormatter.formatCurrency(limitWithSpending.limit.limitAmount, currency)
                                                            ) + " • $rawPercent%",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                VittifyProgressBar(
                                                    progress = limitWithSpending.percentUsed,
                                                    useThresholdColors = !isSavings,
                                                    fillColorOverride = if (isSavings) colors.income else null
                                                )
                                            }
                                            if (idx < uiState.categoryLimitsWithSpending.lastIndex) {
                                                VittifyHorizontalDivider()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (donutSlices.isNotEmpty()) {
                        item(key = "category_breakdown") {
                            Column(
                                modifier = Modifier.padding(horizontal = spacing.standard),
                                verticalArrangement = Arrangement.spacedBy(spacing.tight)
                            ) {
                                VittifySectionHeader(
                                    title = stringResource(
                                        if (isSavings) R.string.income_breakdown else R.string.spending_breakdown
                                    )
                                )
                                VittifyDonutChart(
                                    slices = donutSlices,
                                    totalFormatted = totalAllocatedSpent,
                                    totalLabel = stringResource(if (isSavings) R.string.saved_label else R.string.spent_label)
                                )
                            }
                        }
                    }

                    item(key = "tx_header") {
                        val hasSplitItem = transactions.any { it.id in uiState.splitTransactionIds }
                        Column(
                            modifier = Modifier.padding(horizontal = spacing.standard),
                            verticalArrangement = Arrangement.spacedBy(spacing.micro)
                        ) {
                            VittifySectionHeader(
                                title = stringResource(R.string.transactions),
                                trailingContent = {
                                    VittifyChip(
                                        label = transactions.size.toString(),
                                        variant = VittifyChipVariant.StatusTag,
                                        compact = true
                                    )
                                }
                            )
                            if (hasSplitItem) {
                                Text(
                                    text = "Split receipts show full amount below; the budget total counts only matching items.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (transactions.isEmpty()) {
                        item(key = "tx_empty") {
                            VittifyPlatter(modifier = Modifier.padding(horizontal = spacing.standard)) {
                                VittifyStateView(
                                    mode = VittifyStateMode.Empty,
                                    title = stringResource(R.string.no_transactions_yet),
                                    message = stringResource(R.string.budget_transactions_appear_here),
                                    icon = Icons.AutoMirrored.Rounded.ReceiptLong
                                )
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = transactions,
                            key = { _, tx -> tx.id }
                        ) { index, transaction ->
                            val rowModel = remember(
                                transaction,
                                categoriesMap,
                                subcategoriesMap,
                                accountsMap,
                                uiState.convertedAmounts,
                                uiState.splitTransactionIds,
                                uiState.baseCurrency,
                                uiState.isCoupleTrackingEnabled,
                                uiState.activeViewMode,
                                uiState.myDeviceId,
                                uiState.partnerName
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
                                    isCoupleTrackingEnabled = uiState.isCoupleTrackingEnabled,
                                    activeViewMode = uiState.activeViewMode,
                                    myUserId = uiState.myDeviceId,
                                    partnerName = uiState.partnerName
                                )
                            }
                            VittifyTransactionRow(
                                model = rowModel,
                                position = ListItemPosition.from(index, transactions.size),
                                onClick = {
                                    onTransactionClick(transaction.id, "budget_txn_${transaction.id}")
                                },
                                modifier = Modifier.padding(horizontal = spacing.standard)
                            )
                        }
                    }
                }
            }
        }
    }
}
