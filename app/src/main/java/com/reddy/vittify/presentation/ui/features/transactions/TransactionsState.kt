package com.reddy.vittify.presentation.ui.features.transactions

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.sync.ViewMode
import com.reddy.vittify.presentation.ui.components.financial.TransactionRowUiModel
import com.reddy.vittify.presentation.ui.components.financial.VittifyStatItem
import com.reddy.vittify.presentation.ui.components.foundation.VittifyListGroup
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import java.math.BigDecimal

@Immutable
data class TransactionListRow(
    val transaction: TransactionEntity,
    val model: TransactionRowUiModel
)

@Immutable
data class TransactionsUiState(
    val transactions: List<TransactionEntity> = emptyList(),
    val listGroups: ImmutableList<VittifyListGroup<DateGroup, Long, TransactionListRow>> = persistentListOf(),
    val totals: FilteredTotals = FilteredTotals(),
    val totalsStats: ImmutableList<VittifyStatItem> = persistentListOf(),
    val convertedAmounts: Map<Long, BigDecimal> = emptyMap(),
    val splitTransactionIds: Set<Long> = emptySet(),
    val isLoading: Boolean = true,
    val isCoupleTrackingEnabled: Boolean = false,
    val activeViewMode: ViewMode = ViewMode.PERSONAL,
    val partnerName: String? = null,
    val myDeviceId: String = ""
)

enum class DateGroup(@StringRes val labelRes: Int) {
    TODAY(R.string.today_lbl),
    YESTERDAY(R.string.yesterday_lbl),
    THIS_WEEK(R.string.this_week_lbl),
    EARLIER(R.string.earlier_lbl)
}

enum class SortOption(@StringRes val labelRes: Int) {
    DATE_NEWEST(R.string.sort_date_newest),
    DATE_OLDEST(R.string.sort_date_oldest),
    AMOUNT_HIGHEST(R.string.sort_amount_highest),
    AMOUNT_LOWEST(R.string.sort_amount_lowest),
    MERCHANT_AZ(R.string.sort_merchant_az),
    MERCHANT_ZA(R.string.sort_merchant_za)
}

@Immutable
data class FilteredTotals(
    val income: BigDecimal = BigDecimal.ZERO,
    val expenses: BigDecimal = BigDecimal.ZERO,
    val credit: BigDecimal = BigDecimal.ZERO,
    val transfer: BigDecimal = BigDecimal.ZERO,
    val investment: BigDecimal = BigDecimal.ZERO,
    val netBalance: BigDecimal = BigDecimal.ZERO,
    val transactionCount: Int = 0
)
