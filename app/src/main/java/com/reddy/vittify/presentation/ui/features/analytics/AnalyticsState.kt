package com.reddy.vittify.presentation.ui.features.analytics

import androidx.compose.runtime.Immutable
import com.reddy.vittify.data.sync.ViewMode
import com.reddy.vittify.presentation.common.TimePeriod
import com.reddy.vittify.presentation.common.TransactionTypeFilter
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyDisplay
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.ui.components.charts.VittifyChartBar
import com.reddy.vittify.presentation.ui.components.charts.VittifyChartPoint
import com.reddy.vittify.presentation.ui.components.financial.TransactionRowUiModel
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyStatItem
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Filter state for combining all Analytics query parameters cleanly off the UI thread.
 */
@Immutable
data class FilterState(
    val period: TimePeriod,
    val customRange: Pair<LocalDate, LocalDate>?,
    val typeFilter: Set<TransactionTypeFilter>,
    val currency: String?
)

@Immutable
data class AnalyticsUiState(
    val totalSpending: BigDecimal = BigDecimal.ZERO,
    val totalDisplay: MoneyDisplay = MoneyFormatter.format(BigDecimal.ZERO, "INR", FinancialTone.NEUTRAL),
    val summaryStats: ImmutableList<VittifyStatItem> = persistentListOf(),
    val categoryBreakdown: ImmutableList<CategoryData> = persistentListOf(),
    val categoryRows: ImmutableList<CategoryBreakdownUiModel> = persistentListOf(),
    val peopleRows: ImmutableList<TagBreakdownUiModel> = persistentListOf(),
    val tagRows: ImmutableList<TagBreakdownUiModel> = persistentListOf(),
    val topMerchants: ImmutableList<MerchantBreakdownUiModel> = persistentListOf(),
    val transactionCount: Int = 0,
    val averageAmount: BigDecimal = BigDecimal.ZERO,
    val topCategory: String? = null,
    val topCategoryPercentage: Float = 0f,
    val currency: String = "INR",
    val baseCurrency: String = "INR",
    val availableCurrencies: ImmutableList<String> = persistentListOf(),
    val isLoading: Boolean = true,
    val chartPoints: ImmutableList<VittifyChartPoint> = persistentListOf(),
    val chartBars: ImmutableList<VittifyChartBar> = persistentListOf(),
    val heatmapCounts: ImmutableMap<LocalDate, Int> = persistentMapOf(),
    val heatmapIntensity: ImmutableMap<LocalDate, Float> = persistentMapOf(),
    val heatmapWeeks: Int = 20,
    val heatmapEndDate: LocalDate = LocalDate.now(),
    val isCoupleTrackingEnabled: Boolean = false,
    val activeViewMode: ViewMode = ViewMode.PERSONAL,
    val partnerName: String? = null,
    val myDeviceId: String = "",
    val conversionFailureCount: Int = 0,
    val isNetCashflowMode: Boolean = false
)

@Immutable
data class CategoryData(
    val name: String,
    val amount: BigDecimal,
    val percentage: Float,
    val transactionCount: Int
)

@Immutable
data class CategoryBreakdownUiModel(
    val name: String,
    val amount: BigDecimal,
    val percentage: Float,
    val percentageText: String,
    val money: MoneyDisplay,
    val transactionCount: Int,
    val iconSpec: VittifyIconSpec,
    val badgeTone: VittifyBadgeTone,
    val colorHex: String? = null
)

@Immutable
data class MerchantBreakdownUiModel(
    val name: String,
    val rowModel: TransactionRowUiModel
)

@Immutable
data class MerchantData(
    val name: String,
    val amount: BigDecimal,
    val transactionCount: Int,
    val isSubscription: Boolean,
    val categoryName: String? = null,
    val subcategoryName: String? = null,
    val accountIconName: String? = null
)

@Immutable
data class TagBreakdownUiModel(
    val tagId: Long,
    val name: String,
    val colorHex: String,
    val amount: BigDecimal,
    val money: MoneyDisplay,
    val transactionCount: Int,
    val balanceLabel: String? = null
)
