package com.reddy.vittify.presentation.ui.features.settings.pdfreport

import android.net.Uri
import androidx.compose.runtime.Immutable
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.TransactionType
import java.io.File
import java.time.LocalDate
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

enum class PdfGroupingMode(val label: String) {
    BY_ACCOUNT("By Account"),
    BY_DATE("By Date")
}

enum class PdfSortOrder(val label: String) {
    DESCENDING("Newest First"),
    ASCENDING("Oldest First")
}

enum class PdfTransactionTypeFilter(val label: String) {
    ALL("All"),
    EXPENSES("Expenses"),
    INCOME("Income"),
    TRANSFERS("Transfers"),
    INVESTMENTS("Investments");

    fun matches(type: TransactionType): Boolean = when (this) {
        ALL -> true
        EXPENSES -> type == TransactionType.EXPENSE || type == TransactionType.CREDIT
        INCOME -> type == TransactionType.INCOME
        TRANSFERS -> type == TransactionType.TRANSFER
        INVESTMENTS -> type == TransactionType.INVESTMENT
    }
}

@Immutable
data class PdfDownloadResult(
    val id: Long = System.currentTimeMillis(),
    val fileName: String,
    val contentUri: Uri?
)

@Immutable
data class PdfReportUiState(
    val accounts: ImmutableList<AccountBalanceEntity> = persistentListOf(),
    /** Keys are "bankName|accountLast4" */
    val selectedAccountKeys: ImmutableSet<String> = persistentSetOf(),
    val dateRangeOption: DateRangeOption = DateRangeOption.CURRENT_MONTH,
    val customStartDate: LocalDate = LocalDate.now().withDayOfMonth(1),
    val customEndDate: LocalDate = LocalDate.now(),
    val groupingMode: PdfGroupingMode = PdfGroupingMode.BY_ACCOUNT,
    val sortOrder: PdfSortOrder = PdfSortOrder.DESCENDING,
    val transactionTypeFilter: PdfTransactionTypeFilter = PdfTransactionTypeFilter.ALL,
    val includeCategoryChart: Boolean = true,
    val isGenerating: Boolean = false,
    val generatedFile: File? = null,
    val downloadResult: PdfDownloadResult? = null,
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
