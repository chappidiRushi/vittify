package com.reddy.vittify.presentation.ui.features.settings.importwizard

import androidx.compose.runtime.Immutable
import com.reddy.vittify.data.backup.importwizard.ImportAccountItem
import com.reddy.vittify.data.backup.importwizard.ImportCategoryItem
import com.reddy.vittify.data.backup.importwizard.ImportSource
import com.reddy.vittify.data.backup.importwizard.ImportSubscriptionItem
import com.reddy.vittify.data.backup.importwizard.ImportTransactionItem
import com.reddy.vittify.data.backup.importwizard.ParsedImportData
import com.reddy.vittify.data.backup.importwizard.RangeSelectionTracker
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.SubcategoryEntity

enum class ImportWizardStep(val stepNumber: Int, val title: String) {
    SELECT_SOURCE(1, "Select Source"),
    WARNING(2, "Data Wipe Warning"),
    PARSING(3, "Reading File"),
    PREVIEW_BANKS(4, "Bank Accounts"),
    PREVIEW_CATEGORIES(5, "Categories"),
    PREVIEW_SUBSCRIPTIONS(6, "Subscriptions"),
    PREVIEW_TRANSACTIONS(7, "Transactions"),
    PREVIEW_SUMMARY(8, "Import Preview"),
    IMPORTING(9, "Importing Data"),
    SUCCESS(10, "Import Completed")
}

@Immutable
data class ImportWizardUiState(
    val currentStep: ImportWizardStep = ImportWizardStep.SELECT_SOURCE,
    val selectedSource: ImportSource? = null,
    val parsedData: ParsedImportData? = null,
    val isParsing: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val accounts: List<ImportAccountItem> = emptyList(),
    val selectedAccounts: List<ImportAccountItem> = emptyList(),
    val categories: List<ImportCategoryItem> = emptyList(),
    val subscriptions: List<ImportSubscriptionItem> = emptyList(),
    val transactions: List<ImportTransactionItem> = emptyList(),
    val existingAccounts: List<AccountBalanceEntity> = emptyList(),
    val existingCategories: List<CategoryEntity> = emptyList(),
    val existingSubcategories: List<SubcategoryEntity> = emptyList(),
    val subcategoriesMap: Map<Long, List<SubcategoryEntity>> = emptyMap(),
    val rangeTrackerBanks: RangeSelectionTracker = RangeSelectionTracker(),
    val rangeTrackerCategories: RangeSelectionTracker = RangeSelectionTracker(),
    val rangeTrackerSubscriptions: RangeSelectionTracker = RangeSelectionTracker(),
    val rangeTrackerTransactions: RangeSelectionTracker = RangeSelectionTracker(),
    val selectedAccountsCount: Int = 0,
    val selectedCategoriesCount: Int = 0,
    val newCategoriesCount: Int = 0,
    val selectedSubscriptionsCount: Int = 0,
    val selectedTransactionsCount: Int = 0,
    val unmappedTransactionsCount: Int = 0,
    val importProgressFraction: Float = 0f,
    val importProgressMessage: String = "",
    val importedAccountsCount: Int = 0,
    val importedCategoriesCount: Int = 0,
    val importedSubscriptionsCount: Int = 0,
    val importedTransactionsCount: Int = 0
) {
    val hasUnmappedTransactions: Boolean
        get() = unmappedTransactionsCount > 0

    fun withDerivedCounts(): ImportWizardUiState = copy(
        selectedAccounts = accounts.filter { it.isSelected },
        selectedAccountsCount = accounts.count { it.isSelected },
        selectedCategoriesCount = categories.count { it.isSelected },
        newCategoriesCount = categories.count { it.isSelected && it.createAsNew },
        selectedSubscriptionsCount = subscriptions.count { it.isSelected },
        selectedTransactionsCount = transactions.count { it.isSelected },
        unmappedTransactionsCount = transactions.count { it.isSelected && it.mappedAccountId.isNullOrBlank() }
    )
}
