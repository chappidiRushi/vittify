package com.reddy.vittify.presentation.ui.features.transactions.form

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.database.entity.TagEntity
import com.reddy.vittify.data.database.entity.TagType
import com.reddy.vittify.data.database.entity.TransactionItemEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import java.math.BigDecimal
import java.time.LocalDateTime

/**
 * Per-transaction-type field rules and contextual copy driving [TransactionFormContent].
 */
@Immutable
data class TransactionFormTypeRules(
    val isTransfer: Boolean,
    val requiresCategory: Boolean,
    val supportsReceiptScan: Boolean,
    val supportsPeopleDebt: Boolean,
    val supportsSplitItems: Boolean,
    val supportsSubscriptionLink: Boolean,
    @param:StringRes val merchantLabelRes: Int,
    @param:StringRes val merchantPlaceholderRes: Int,
    @param:StringRes val accountLabelRes: Int
)

fun resolveTransactionFormRules(
    type: TransactionType,
    hasExistingSplit: Boolean = false,
    hasExistingPeople: Boolean = false
): TransactionFormTypeRules = when (type) {
    TransactionType.EXPENSE -> TransactionFormTypeRules(
        isTransfer = false,
        requiresCategory = true,
        supportsReceiptScan = true,
        supportsPeopleDebt = true,
        supportsSplitItems = true,
        supportsSubscriptionLink = true,
        merchantLabelRes = R.string.txn_merchant_expense_label,
        merchantPlaceholderRes = R.string.txn_merchant_expense_placeholder,
        accountLabelRes = R.string.account
    )

    TransactionType.INCOME -> TransactionFormTypeRules(
        isTransfer = false,
        requiresCategory = true,
        supportsReceiptScan = false,
        supportsPeopleDebt = true,
        supportsSplitItems = hasExistingSplit,
        supportsSubscriptionLink = false,
        merchantLabelRes = R.string.txn_merchant_income_label,
        merchantPlaceholderRes = R.string.txn_merchant_income_placeholder,
        accountLabelRes = R.string.txn_account_income_label
    )

    TransactionType.CREDIT -> TransactionFormTypeRules(
        isTransfer = false,
        requiresCategory = true,
        supportsReceiptScan = false,
        supportsPeopleDebt = true,
        supportsSplitItems = hasExistingSplit,
        supportsSubscriptionLink = true,
        merchantLabelRes = R.string.txn_merchant_credit_label,
        merchantPlaceholderRes = R.string.txn_merchant_credit_placeholder,
        accountLabelRes = R.string.txn_account_credit_label
    )

    TransactionType.INVESTMENT -> TransactionFormTypeRules(
        isTransfer = false,
        requiresCategory = true,
        supportsReceiptScan = false,
        supportsPeopleDebt = hasExistingPeople,
        supportsSplitItems = hasExistingSplit,
        supportsSubscriptionLink = false,
        merchantLabelRes = R.string.txn_merchant_investment_label,
        merchantPlaceholderRes = R.string.txn_merchant_investment_placeholder,
        accountLabelRes = R.string.txn_account_investment_label
    )

    TransactionType.TRANSFER,
    TransactionType.BALANCE_UPDATE,
    TransactionType.INITIAL_BALANCE -> TransactionFormTypeRules(
        isTransfer = type == TransactionType.TRANSFER,
        requiresCategory = type != TransactionType.TRANSFER,
        supportsReceiptScan = false,
        supportsPeopleDebt = hasExistingPeople,
        supportsSplitItems = hasExistingSplit,
        supportsSubscriptionLink = false,
        merchantLabelRes = R.string.txn_merchant_transfer_label,
        merchantPlaceholderRes = R.string.txn_merchant_transfer_placeholder,
        accountLabelRes = R.string.select_source_account
    )
}

@Immutable
data class TransactionFormModel(
    val amountText: String,
    val amountError: String? = null,
    val currencyCode: String,
    val transactionType: TransactionType,
    val dateTime: LocalDateTime,
    val merchantName: String,
    val merchantError: String? = null,
    val merchantIconSpec: VittifyIconSpec? = null,
    val merchantBadgeTone: VittifyBadgeTone = VittifyBadgeTone.NEUTRAL,
    val notes: String,
    val categoryName: String,
    val subcategoryName: String? = null,
    val categoryIconSpec: VittifyIconSpec? = null,
    val categoryError: String? = null,
    val selectedAccount: AccountBalanceEntity? = null,
    val targetAccount: AccountBalanceEntity? = null,
    val hasAvailableAccounts: Boolean = false,
    val accountError: String? = null,
    val targetAccountError: String? = null,
    val transferExchangeRate: BigDecimal? = null,
    val transferTargetAmount: BigDecimal? = null,
    val isLoadingTransferRate: Boolean = false,
    val showSubscriptionLink: Boolean = false,
    val isLinkedToSubscription: Boolean = false,
    val linkedSubscriptionName: String? = null,
    val items: List<TransactionItemEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val allSubcategories: Map<Long, List<SubcategoryEntity>> = emptyMap(),
    val allTags: List<TagEntity> = emptyList(),
    val selectedPeopleIds: Set<Long> = emptySet(),
    val selectedEventTagIds: Set<Long> = emptySet(),
    val debtTrackingMode: DebtTrackingMode = DebtTrackingMode.NONE,
    val settleWithPersonId: Long? = null,
    val itemPeopleIds: Map<Int, Set<Long>> = emptyMap(),
    val itemEventTagIds: Map<Int, Set<Long>> = emptyMap(),
    val itemDebtModes: Map<Int, DebtTrackingMode> = emptyMap(),
    val attachments: List<String> = emptyList(),
    val isAiEnabled: Boolean = false,
    val generalError: String? = null
)

@Immutable
data class TransactionFormActions(
    val onTypeSelect: (TransactionType) -> Unit,
    val onAmountClick: () -> Unit,
    val onScanReceiptClick: () -> Unit,
    val onMerchantChange: (String) -> Unit,
    val onNotesChange: (String) -> Unit,
    val onCategoryClick: () -> Unit,
    val onAccountClick: () -> Unit,
    val onTargetAccountClick: () -> Unit,
    val onSwapAccounts: () -> Unit,
    val onDateClick: () -> Unit,
    val onTimeClick: () -> Unit,
    val onPeopleChange: (Set<Long>) -> Unit,
    val onTagsChange: (Set<Long>) -> Unit,
    val onDebtModeChange: (DebtTrackingMode) -> Unit,
    val onSettleWithPersonChange: (Long?) -> Unit,
    val onQuickCreateTag: (String, TagType, (TagEntity) -> Unit) -> Unit,
    val onAddAttachment: (String) -> Unit,
    val onRemoveAttachment: (String) -> Unit,
    val onAddSplitItem: () -> Unit,
    val onUpdateSplitItem: (Int, TransactionItemEntity) -> Unit,
    val onRemoveSplitItem: (Int) -> Unit,
    val onSplitItemCategoryClick: (Int) -> Unit,
    val onSplitItemPeopleChange: (Int, Set<Long>) -> Unit,
    val onSplitItemTagsChange: (Int, Set<Long>) -> Unit,
    val onSplitItemDebtModeChange: (Int, DebtTrackingMode) -> Unit,
    val onAddSubcategory: (CategoryEntity) -> Unit,
    val onSubscriptionLinkClick: () -> Unit = {}
)
