package com.reddy.vittify.presentation.ui.features.settings.pdfreport

import androidx.compose.runtime.Immutable
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import java.io.File
import java.time.LocalDate
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

@Immutable
data class PdfReportUiState(
    val accounts: ImmutableList<AccountBalanceEntity> = persistentListOf(),
    /** Keys are "bankName|accountLast4" */
    val selectedAccountKeys: ImmutableSet<String> = persistentSetOf(),
    val dateRangeOption: DateRangeOption = DateRangeOption.CURRENT_MONTH,
    val customStartDate: LocalDate = LocalDate.now().withDayOfMonth(1),
    val customEndDate: LocalDate = LocalDate.now(),
    val isGenerating: Boolean = false,
    val generatedFile: File? = null,
    val errorMessage: String? = null
)

enum class DateRangeOption(val label: String) {
    CURRENT_MONTH("Current Month"),
    PREVIOUS_MONTH("Previous Month"),
    CURRENT_YEAR("Current Year"),
    ALL_TIME("All Time"),
    CUSTOM("Custom Range")
}

fun AccountBalanceEntity.accountKey(): String = "$bankName|$accountLast4"

fun PdfReportUiState.resolvedDateRange(): Pair<LocalDate, LocalDate> {
    val today = LocalDate.now()
    return when (dateRangeOption) {
        DateRangeOption.CURRENT_MONTH -> today.withDayOfMonth(1) to today
        DateRangeOption.PREVIOUS_MONTH -> {
            val prev = today.minusMonths(1)
            prev.withDayOfMonth(1) to prev.withDayOfMonth(prev.lengthOfMonth())
        }
        DateRangeOption.CURRENT_YEAR -> today.withDayOfYear(1) to today
        DateRangeOption.ALL_TIME -> LocalDate.of(2000, 1, 1) to today
        DateRangeOption.CUSTOM -> customStartDate to customEndDate
    }
}
