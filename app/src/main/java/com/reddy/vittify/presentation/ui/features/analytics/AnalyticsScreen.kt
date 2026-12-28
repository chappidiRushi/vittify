package com.reddy.vittify.presentation.ui.features.analytics

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.graphics.toColorInt
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.presentation.common.TimePeriod
import com.reddy.vittify.presentation.common.TransactionTypeFilter
import com.reddy.vittify.presentation.navigation.LocalBottomNavPadding
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherStyle
import com.reddy.vittify.presentation.ui.components.charts.VittifyBalanceChart
import com.reddy.vittify.presentation.ui.components.charts.VittifyBarChart
import com.reddy.vittify.presentation.ui.components.charts.VittifyChartSlice
import com.reddy.vittify.presentation.ui.components.charts.VittifyDonutChart
import com.reddy.vittify.presentation.ui.components.charts.VittifyHeatmap
import com.reddy.vittify.presentation.ui.components.charts.VittifyProgressBar
import com.reddy.vittify.presentation.ui.components.feedback.VittifyChartCardSkeleton
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.feedback.VittifyTransactionPlatterSkeleton
import com.reddy.vittify.presentation.ui.components.feedback.VittifyTransactionTotalsSkeleton
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyMoneyText
import com.reddy.vittify.presentation.ui.components.financial.VittifySummaryCard
import com.reddy.vittify.presentation.ui.components.financial.VittifyStatStrip
import com.reddy.vittify.presentation.ui.components.financial.VittifyTransactionRow
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDateRangePickerDialog
import com.reddy.vittify.presentation.ui.icons.Chart2
import com.reddy.vittify.presentation.ui.icons.Grid2
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.StatusUp
import com.reddy.vittify.presentation.ui.theme.tokens.VittifySemanticColors
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.DateRangeUtils
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import java.math.BigDecimal
import kotlin.math.roundToInt

enum class ChartType(val icon: ImageVector, @StringRes val labelRes: Int) {
    LINE(Iconax.StatusUp, R.string.chart_type_line),
    BAR(Iconax.Chart2, R.string.chart_type_bar),
    HEATMAP(Iconax.Grid2, R.string.chart_type_heatmap)
}

enum class BreakdownType {
    PIE,
    LIST
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun AnalyticsScreen(
    analyticsViewModel: AnalyticsViewModel = hiltViewModel(),
    onNavigateToTransactions: (category: String?, merchant: String?, period: String?, currency: String?) -> Unit = { _, _, _, _ -> },
    onNavigateToTagTransactions: (tagId: Long, period: String?, currency: String?) -> Unit = { _, _, _ -> },
    animatedContentScope: AnimatedContentScope? = null
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val motion = VittifyTheme.motion
    val colors = VittifyTheme.colors

    val uiState by analyticsViewModel.uiState.collectAsStateWithLifecycle()
    val selectedPeriod by analyticsViewModel.selectedPeriod.collectAsStateWithLifecycle()
    val transactionTypeFilter by analyticsViewModel.transactionTypeFilter.collectAsStateWithLifecycle()
    val selectedCurrency by analyticsViewModel.selectedCurrency.collectAsStateWithLifecycle()
    val customDateRange by analyticsViewModel.customDateRange.collectAsStateWithLifecycle()

    var selectedChartType by remember { mutableStateOf(ChartType.LINE) }
    var breakdownType by remember { mutableStateOf(BreakdownType.LIST) }
    var showDateRangePicker by remember { mutableStateOf(false) }
    var showTypeFilters by remember { mutableStateOf(false) }
    var isSummaryExpanded by remember { mutableStateOf(true) }
    var showAllMerchants by remember { mutableStateOf(false) }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val lazyListState = rememberLazyListState()
    val timePeriods = remember { TimePeriod.entries }
    val typeFilters = remember { TransactionTypeFilter.entries }

    val customRangeLabel = remember(customDateRange) {
        DateRangeUtils.formatDateRange(customDateRange)
    }

    val lineLbl = stringResource(R.string.chart_type_line)
    val barLbl = stringResource(R.string.chart_type_bar)
    val heatmapLbl = stringResource(R.string.chart_type_heatmap)
    val chartOptions = remember(lineLbl, barLbl, heatmapLbl) {
        persistentListOf(
            VittifySwitcherOption(value = ChartType.LINE, label = lineLbl, icon = ChartType.LINE.icon),
            VittifySwitcherOption(value = ChartType.BAR, label = barLbl, icon = ChartType.BAR.icon),
            VittifySwitcherOption(value = ChartType.HEATMAP, label = heatmapLbl, icon = ChartType.HEATMAP.icon)
        )
    }

    val activeTypeFilterCount = if (transactionTypeFilter.contains(TransactionTypeFilter.ALL)) 0 else transactionTypeFilter.size

    val primaryScheme = MaterialTheme.colorScheme.primary
    val secondaryScheme = MaterialTheme.colorScheme.secondary
    val tertiaryScheme = MaterialTheme.colorScheme.tertiary
    val donutSlices = remember(uiState.categoryRows, colors, primaryScheme, secondaryScheme, tertiaryScheme) {
        val fallbackColors = listOf(
            primaryScheme,
            secondaryScheme,
            tertiaryScheme,
            colors.expense,
            colors.income,
            colors.investment,
            colors.transfer,
            colors.credit
        )
        uiState.categoryRows.take(6).mapIndexed { idx, row ->
            val parsedColor = row.colorHex?.let { hex ->
                runCatching { Color(hex.toColorInt()) }.getOrNull()
            } ?: fallbackColors[idx % fallbackColors.size]
            VittifyChartSlice(
                id = row.name,
                label = row.name,
                formattedAmount = row.money.formattedFull,
                percentage = row.percentage,
                color = parsedColor,
                iconSpec = row.iconSpec
            )
        }.toImmutableList()
    }

    val visibleCategories = remember(uiState.categoryRows) {
        uiState.categoryRows.take(5).toImmutableList()
    }
    val visibleMerchants = remember(uiState.topMerchants, showAllMerchants) {
        if (showAllMerchants) uiState.topMerchants else uiState.topMerchants.take(3).toImmutableList()
    }

    VittifyScreenScaffold(
        scrollBehavior = scrollBehavior,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        topBar = {
            VittifyTopAppBar(
                scrollBehavior = scrollBehavior,
                mode = VittifyTopBarMode.Standard(
                    title = stringResource(R.string.analytics),
                    showBackButton = false
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            state = lazyListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + spacing.tight,
                bottom = LocalBottomNavPadding.current + sizes.bottomBarHeight + spacing.hero
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            item(key = "period_filters", contentType = "filter_row") {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = spacing.standard),
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item(key = "chip_type_toggle") {
                        VittifyChip(
                            label = if (activeTypeFilterCount > 0) {
                                "${stringResource(R.string.filters)} ($activeTypeFilterCount)"
                            } else {
                                stringResource(R.string.filters)
                            },
                            variant = VittifyChipVariant.Filter,
                            selected = showTypeFilters || activeTypeFilterCount > 0,
                            leadingIcon = Icons.Rounded.Tune,
                            compact = true,
                            onClick = { showTypeFilters = !showTypeFilters }
                        )
                    }

                    items(timePeriods, key = { it.name }, contentType = { "period_chip" }) { period ->
                        val isSelected = if (period == TimePeriod.CUSTOM) {
                            selectedPeriod == period && customDateRange != null
                        } else {
                            selectedPeriod == period
                        }
                        val label = if (period == TimePeriod.CUSTOM && customRangeLabel != null) {
                            customRangeLabel
                        } else {
                            stringResource(period.labelRes)
                        }
                        VittifyChip(
                            label = label,
                            variant = VittifyChipVariant.Filter,
                            selected = isSelected,
                            compact = true,
                            onClick = {
                                if (period == TimePeriod.CUSTOM) {
                                    showDateRangePicker = true
                                } else {
                                    analyticsViewModel.selectPeriod(period)
                                }
                            }
                        )
                    }
                }
            }

            if (showTypeFilters) {
                item(key = "type_filters", contentType = "filter_row") {
                    AnimatedVisibility(
                        visible = showTypeFilters,
                        enter = if (motion.reducedMotion) fadeIn() else expandVertically() + fadeIn(),
                        exit = if (motion.reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
                    ) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = spacing.standard),
                            horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items(typeFilters, key = { it.name }, contentType = { "type_chip" }) { filter ->
                                VittifyChip(
                                    label = stringResource(filter.labelRes),
                                    variant = VittifyChipVariant.Filter,
                                    selected = transactionTypeFilter.contains(filter),
                                    leadingIcon = filter.analyticsIcon(),
                                    accentColor = filter.analyticsAccentColor(colors),
                                    compact = true,
                                    onClick = { analyticsViewModel.toggleTransactionTypeFilter(filter) }
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.availableCurrencies.size > 1) {
                item(key = "currency_filters", contentType = "filter_row") {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = spacing.standard),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item(key = "currency_all") {
                            VittifyChip(
                                label = stringResource(R.string.all),
                                variant = VittifyChipVariant.Filter,
                                selected = selectedCurrency == null,
                                compact = true,
                                onClick = { analyticsViewModel.selectCurrency(null) }
                            )
                        }
                        items(uiState.availableCurrencies, key = { it }, contentType = { "currency_chip" }) { currency ->
                            VittifyChip(
                                label = currency,
                                variant = VittifyChipVariant.Filter,
                                selected = selectedCurrency == currency,
                                compact = true,
                                onClick = {
                                    analyticsViewModel.selectCurrency(
                                        if (selectedCurrency == currency) null else currency
                                    )
                                }
                            )
                        }
                    }
                }
            }

            when {
                uiState.isLoading -> {
                    item(key = "skeleton_summary", contentType = "skeleton") {
                        VittifyTransactionTotalsSkeleton(
                            modifier = Modifier.padding(horizontal = spacing.standard)
                        )
                    }
                    item(key = "skeleton_chart", contentType = "skeleton") {
                        VittifyChartCardSkeleton(
                            modifier = Modifier.padding(horizontal = spacing.standard)
                        )
                    }
                    item(key = "skeleton_list", contentType = "skeleton") {
                        VittifyTransactionPlatterSkeleton(
                            count = 4,
                            modifier = Modifier.padding(horizontal = spacing.standard)
                        )
                    }
                }

                uiState.totalSpending <= BigDecimal.ZERO &&
                    uiState.transactionCount == 0 &&
                    uiState.categoryRows.isEmpty() &&
                    uiState.peopleRows.isEmpty() &&
                    uiState.tagRows.isEmpty() &&
                    uiState.topMerchants.isEmpty() -> {
                    item(key = "empty_analytics", contentType = "empty") {
                        VittifyPlatter(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.standard)
                        ) {
                            VittifyStateView(
                                mode = VittifyStateMode.Empty,
                                title = "No analytics yet",
                                message = "Try switching the period or adding transactions to see trends.",
                                icon = Icons.Rounded.BarChart
                            )
                        }
                    }
                }

                else -> {
                    if (uiState.conversionFailureCount > 0) {
                        item(key = "fx_warning", contentType = "banner") {
                            VittifyPlatter(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = spacing.standard),
                                containerColor = colors.warning.copy(alpha = VittifyTheme.alpha.badgeContainer)
                            ) {
                                Text(
                                    text = "Exchange rate unavailable for ${uiState.conversionFailureCount} item(s). Totals may mix currencies.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    item(key = "summary_card", contentType = "summary") {
                        val txnLabel = if (uiState.transactionCount == 1) {
                            "1 TXN"
                        } else {
                            stringResource(R.string.transactions_format, uiState.transactionCount)
                        }
                        val subtitle = if (!uiState.topCategory.isNullOrBlank()) {
                            "$txnLabel • ${uiState.topCategory}"
                        } else {
                            txnLabel
                        }
                        val deltaLabel = if (uiState.topCategoryPercentage > 0f) {
                            "${uiState.topCategoryPercentage.roundToInt()}%"
                        } else {
                            null
                        }
                        val summaryTitle = if (uiState.isNetCashflowMode) {
                            "Net Cash Flow"
                        } else {
                            stringResource(R.string.total)
                        }
                        VittifySummaryCard(
                            title = summaryTitle,
                            heroAmount = uiState.totalDisplay,
                            subtitle = subtitle,
                            deltaLabel = deltaLabel,
                            isExpanded = isSummaryExpanded,
                            onToggleExpand = { isSummaryExpanded = !isSummaryExpanded },
                            expandedContent = {
                                VittifyStatStrip(stats = uiState.summaryStats)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.standard)
                        )
                    }

                    if (uiState.chartPoints.isNotEmpty()) {
                        item(key = "trends_header", contentType = "section_header") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = spacing.standard),
                                verticalArrangement = Arrangement.spacedBy(spacing.tight)
                            ) {
                                VittifySectionHeader(
                                    title = stringResource(R.string.trends)
                                )
                                VittifySegmentedSwitcher(
                                    options = chartOptions,
                                    selected = selectedChartType,
                                    onSelect = { selectedChartType = it },
                                    style = VittifySwitcherStyle.Compact,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        item(key = "trends_chart", contentType = "chart") {
                            val chartAccent = colors.colorForTone(
                                uiState.totalDisplay.tone,
                                MaterialTheme.colorScheme.primary
                            )
                            when (selectedChartType) {
                                ChartType.LINE -> VittifyBalanceChart(
                                    points = uiState.chartPoints,
                                    currencyCode = uiState.currency,
                                    lineColor = chartAccent,
                                    modifier = Modifier.padding(horizontal = spacing.standard)
                                )

                                ChartType.BAR -> VittifyBarChart(
                                    bars = uiState.chartBars,
                                    currencyCode = uiState.currency,
                                    defaultBarColor = chartAccent,
                                    modifier = Modifier.padding(horizontal = spacing.standard)
                                )

                                ChartType.HEATMAP -> VittifyHeatmap(
                                    countsByDate = uiState.heatmapCounts,
                                    intensityByDate = uiState.heatmapIntensity,
                                    weeksToShow = uiState.heatmapWeeks,
                                    endDate = uiState.heatmapEndDate,
                                    baseColor = chartAccent,
                                    modifier = Modifier.padding(horizontal = spacing.standard)
                                )
                            }
                        }
                    }

                    if (uiState.categoryRows.isNotEmpty()) {
                        item(key = "categories_header", contentType = "section_header") {
                            VittifySectionHeader(
                                title = stringResource(R.string.top_categories),
                                trailingContent = {
                                    VittifyIconButton(
                                        icon = if (breakdownType == BreakdownType.PIE) {
                                            Icons.AutoMirrored.Rounded.FormatListBulleted
                                        } else {
                                            Icons.Rounded.PieChart
                                        },
                                        contentDescription = stringResource(R.string.toggle_view),
                                        variant = VittifyIconButtonVariant.Tonal,
                                        onClick = {
                                            breakdownType = if (breakdownType == BreakdownType.PIE) {
                                                BreakdownType.LIST
                                            } else {
                                                BreakdownType.PIE
                                            }
                                        }
                                    )
                                },
                                modifier = Modifier.padding(horizontal = spacing.standard)
                            )
                        }

                        if (breakdownType == BreakdownType.PIE) {
                            item(key = "categories_donut", contentType = "chart") {
                                VittifyDonutChart(
                                    slices = donutSlices,
                                    totalFormatted = uiState.totalDisplay.formattedFull,
                                    totalLabel = if (uiState.isNetCashflowMode) "Net Cash Flow" else stringResource(R.string.total),
                                    onSliceClick = { slice ->
                                        onNavigateToTransactions(
                                            slice.id,
                                            null,
                                            selectedPeriod.name,
                                            selectedCurrency
                                        )
                                    },
                                    modifier = Modifier.padding(horizontal = spacing.standard)
                                )
                            }
                        } else {
                            itemsIndexed(
                                items = visibleCategories,
                                key = { _, item -> "category_${item.name}" },
                                contentType = { _, _ -> "category_row" }
                            ) { index, category ->
                                CategoryBreakdownRow(
                                    item = category,
                                    position = ListItemPosition.from(index, visibleCategories.size),
                                    onClick = {
                                        onNavigateToTransactions(
                                            category.name,
                                            null,
                                            selectedPeriod.name,
                                            selectedCurrency
                                        )
                                    },
                                    modifier = Modifier.padding(horizontal = spacing.standard)
                                )
                            }
                        }
                    }

                    if (uiState.peopleRows.isNotEmpty()) {
                        item(key = "people_header", contentType = "section_header") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = spacing.standard),
                                verticalArrangement = Arrangement.spacedBy(spacing.micro)
                            ) {
                                VittifySectionHeader(title = "People")
                                Text(
                                    text = "Shared bills count under each person assigned. Split items show each person's share.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        itemsIndexed(
                            items = uiState.peopleRows,
                            key = { _, item -> "person_${item.tagId}" },
                            contentType = { _, _ -> "tag_row" }
                        ) { index, person ->
                            TagBreakdownRow(
                                item = person,
                                isPerson = true,
                                position = ListItemPosition.from(index, uiState.peopleRows.size),
                                onClick = {
                                    onNavigateToTagTransactions(
                                        person.tagId,
                                        selectedPeriod.name,
                                        selectedCurrency
                                    )
                                },
                                modifier = Modifier.padding(horizontal = spacing.standard)
                            )
                        }
                    }

                    if (uiState.tagRows.isNotEmpty()) {
                        item(key = "tags_header", contentType = "section_header") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = spacing.standard),
                                verticalArrangement = Arrangement.spacedBy(spacing.micro)
                            ) {
                                VittifySectionHeader(title = "Tags")
                                Text(
                                    text = "Bills with multiple tags count under each tag, so rows may overlap.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        itemsIndexed(
                            items = uiState.tagRows,
                            key = { _, item -> "tag_${item.tagId}" },
                            contentType = { _, _ -> "tag_row" }
                        ) { index, tag ->
                            TagBreakdownRow(
                                item = tag,
                                isPerson = false,
                                position = ListItemPosition.from(index, uiState.tagRows.size),
                                onClick = {
                                    onNavigateToTagTransactions(
                                        tag.tagId,
                                        selectedPeriod.name,
                                        selectedCurrency
                                    )
                                },
                                modifier = Modifier.padding(horizontal = spacing.standard)
                            )
                        }
                    }

                    if (uiState.topMerchants.isNotEmpty()) {
                        item(key = "merchants_header", contentType = "section_header") {
                            VittifySectionHeader(
                                title = stringResource(R.string.top_merchants),
                                trailingContent = if (uiState.topMerchants.size > 3) {
                                    {
                                        VittifyChip(
                                            label = if (showAllMerchants) "Show less" else "Show all (${uiState.topMerchants.size})",
                                            variant = VittifyChipVariant.Action,
                                            leadingIcon = if (showAllMerchants) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            compact = true,
                                            onClick = { showAllMerchants = !showAllMerchants }
                                        )
                                    }
                                } else {
                                    null
                                },
                                modifier = Modifier.padding(horizontal = spacing.standard)
                            )
                        }

                        itemsIndexed(
                            items = visibleMerchants,
                            key = { _, item -> "merchant_${item.name}" },
                            contentType = { _, _ -> "merchant_row" }
                        ) { index, merchant ->
                            VittifyTransactionRow(
                                model = merchant.rowModel,
                                position = ListItemPosition.from(index, visibleMerchants.size),
                                onClick = {
                                    onNavigateToTransactions(
                                        null,
                                        merchant.name,
                                        selectedPeriod.name,
                                        selectedCurrency
                                    )
                                },
                                modifier = Modifier.padding(horizontal = spacing.standard)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDateRangePicker) {
        VittifyDateRangePickerDialog(
            initialStartDate = customDateRange?.first,
            initialEndDate = customDateRange?.second,
            confirmLabel = stringResource(R.string.apply),
            dismissLabel = stringResource(R.string.cancel),
            onDismiss = { showDateRangePicker = false },
            onConfirm = { startDate, endDate ->
                analyticsViewModel.setCustomDateRange(startDate, endDate)
                showDateRangePicker = false
            }
        )
    }
}

@Composable
private fun CategoryBreakdownRow(
    item: CategoryBreakdownUiModel,
    position: ListItemPosition,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val colors = VittifyTheme.colors
    val progressFill = colors.colorForTone(item.money.tone, MaterialTheme.colorScheme.primary)

    VittifyListItem(
        position = position,
        onClick = onClick,
        modifier = modifier,
        leading = {
            VittifyCategoryBadge(
                iconSpec = item.iconSpec,
                tone = item.badgeTone,
                badgeShape = VittifyBadgeShape.Squircle,
                badgeSize = sizes.categoryBadge,
                iconSize = sizes.iconLg
            )
        },
        headline = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(spacing.tight))
                VittifyMoneyText(
                    money = item.money,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    showDirection = false
                )
            }
        },
        supporting = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.micro),
                verticalArrangement = Arrangement.spacedBy(spacing.micro)
            ) {
                VittifyProgressBar(
                    progress = (item.percentage / 100f).coerceIn(0f, 1f),
                    useThresholdColors = false,
                    fillColorOverride = progressFill
                )
                val catCountLabel = if (item.transactionCount == 1) {
                    "1 TXN"
                } else {
                    stringResource(R.string.transactions_format, item.transactionCount)
                }
                Text(
                    text = "${item.percentageText} • $catCountLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    )
}

@Composable
private fun TagBreakdownRow(
    item: TagBreakdownUiModel,
    isPerson: Boolean,
    position: ListItemPosition,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val fallbackColor = if (isPerson) MaterialTheme.colorScheme.primary else VittifyTheme.colors.transfer
    val tint = remember(item.colorHex, fallbackColor) {
        runCatching { Color(item.colorHex.toColorInt()) }.getOrElse { fallbackColor }
    }
    val countText = when (item.transactionCount) {
        0 -> "No transactions in period"
        1 -> "1 TXN"
        else -> stringResource(R.string.transactions_format, item.transactionCount)
    }
    val supportingText = if (!item.balanceLabel.isNullOrBlank()) {
        "$countText • ${item.balanceLabel}"
    } else {
        countText
    }

    VittifyListItem(
        position = position,
        onClick = onClick,
        modifier = modifier,
        leading = {
            Box(
                modifier = Modifier
                    .size(sizes.categoryBadge)
                    .clip(shapes.badge)
                    .background(tint.copy(alpha = VittifyTheme.alpha.badgeContainer)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPerson) Icons.Rounded.Person else Icons.Rounded.LocalOffer,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(sizes.iconLg)
                )
            }
        },
        headline = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(spacing.tight))
                VittifyMoneyText(
                    money = item.money,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    showDirection = false
                )
            }
        },
        supporting = {
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    )
}

private fun TransactionTypeFilter.analyticsIcon(): ImageVector = when (this) {
    TransactionTypeFilter.ALL -> Icons.Rounded.AllInclusive
    TransactionTypeFilter.INCOME -> Icons.AutoMirrored.Rounded.TrendingUp
    TransactionTypeFilter.EXPENSE -> Icons.AutoMirrored.Rounded.TrendingDown
    TransactionTypeFilter.CREDIT -> Icons.Rounded.CreditCard
    TransactionTypeFilter.TRANSFER -> Icons.Rounded.SwapHoriz
    TransactionTypeFilter.INVESTMENT -> Icons.AutoMirrored.Rounded.ShowChart
}

private fun TransactionTypeFilter.analyticsAccentColor(colors: VittifySemanticColors): Color? = when (this) {
    TransactionTypeFilter.ALL -> null
    TransactionTypeFilter.INCOME -> colors.income
    TransactionTypeFilter.EXPENSE -> colors.expense
    TransactionTypeFilter.CREDIT -> colors.credit
    TransactionTypeFilter.TRANSFER -> colors.transfer
    TransactionTypeFilter.INVESTMENT -> colors.investment
}
