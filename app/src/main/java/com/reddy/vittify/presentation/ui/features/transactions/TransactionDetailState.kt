package com.reddy.vittify.presentation.ui.features.transactions

import androidx.compose.runtime.Immutable
import com.reddy.vittify.data.database.entity.PersonLedgerEntryEntity
import com.reddy.vittify.data.database.entity.SubscriptionEntity
import com.reddy.vittify.data.database.entity.TagEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionItemEntity
import com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode
import com.reddy.vittify.presentation.common.core.MoneyDisplay
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import java.math.BigDecimal
import java.time.LocalDate

@Immutable
data class ReceiptSplitItemDisplay(
    val id: Long,
    val name: String,
    val category: String,
    val subcategory: String?,
    val iconSpec: VittifyIconSpec,
    val badgeTone: VittifyBadgeTone,
    val money: MoneyDisplay,
    val peopleNames: List<String> = emptyList(),
    val tagNames: List<String> = emptyList()
)

@Immutable
data class MatchPreviewRowUiModel(
    val transaction: TransactionEntity,
    val formattedDate: String,
    val money: MoneyDisplay
)

@Immutable
data class TransactionDetailUiState(
    val isInitialLoading: Boolean = true,
    val transaction: TransactionEntity? = null,
    val primaryCurrency: String = "INR",
    val convertedAmount: BigDecimal? = null,
    val isEditMode: Boolean = false,
    val editableTransaction: TransactionEntity? = null,
    val isSaving: Boolean = false,
    val saveSuccess: Boolean = false,
    val errorMessage: String? = null,
    val applyToAllFromMerchant: Boolean = false,
    val updateExistingTransactions: Boolean = false,
    val existingTransactionCount: Int = 0,
    val showDeleteDialog: Boolean = false,
    val isDeleting: Boolean = false,
    val deleteSuccess: Boolean = false,
    val duplicateSuccess: Boolean = false,
    val subscription: SubscriptionEntity? = null,
    val activeSubscriptions: List<SubscriptionEntity> = emptyList(),
    val editableLinkedSubscription: SubscriptionEntity? = null,
    val createNewSubscriptionFromEdit: Boolean = false,
    val accountIconName: String? = null,
    val isCustomCycle: Boolean = false,
    val customCycleCount: Int = 1,
    val customCycleUnit: String = "month",
    val customCycleEndDate: LocalDate? = null,
    val showMatchPreviewSheet: Boolean = false,
    val matchedTransactions: List<TransactionEntity> = emptyList(),
    val matchedRows: ImmutableList<MatchPreviewRowUiModel> = persistentListOf(),
    val selectedMatchIds: Set<Long> = emptySet(),
    val matchSearchQuery: String = "",
    val matchSearchResults: List<TransactionEntity> = emptyList(),
    val matchSearchRows: ImmutableList<MatchPreviewRowUiModel> = persistentListOf(),
    val isAmoledMode: Boolean = false,
    val darkThemeConfig: Boolean? = null,
    val transactionItems: List<TransactionItemEntity> = emptyList(),
    val editableItems: List<TransactionItemEntity> = emptyList(),
    // Precomputed off-main-thread view/receipt presentation models
    val merchantIconSpec: VittifyIconSpec? = null,
    val categoryIconSpec: VittifyIconSpec? = null,
    val subcategoryIconSpec: VittifyIconSpec? = null,
    val badgeTone: VittifyBadgeTone = VittifyBadgeTone.NEUTRAL,
    val amountMoney: MoneyDisplay? = null,
    val convertedMoney: MoneyDisplay? = null,
    val balanceAfterMoney: MoneyDisplay? = null,
    val formattedDate: String = "",
    val formattedHour: String = "",
    val formattedMinute: String = "",
    val isAm: Boolean = true,
    val formattedNextBillingDate: String? = null,
    val receiptItems: ImmutableList<ReceiptSplitItemDisplay> = persistentListOf(),
    val allTags: List<TagEntity> = emptyList(),
    val assignedPeople: List<TagEntity> = emptyList(),
    val assignedEventTags: List<TagEntity> = emptyList(),
    val ledgerEntries: List<PersonLedgerEntryEntity> = emptyList(),
    val editablePeopleIds: Set<Long> = emptySet(),
    val editableEventTagIds: Set<Long> = emptySet(),
    val editableDebtMode: DebtTrackingMode = DebtTrackingMode.NONE,
    val editableSettleWithPersonId: Long? = null,
    val editableItemPeopleIds: Map<Int, Set<Long>> = emptyMap(),
    val editableItemEventTagIds: Map<Int, Set<Long>> = emptyMap(),
    val editableItemDebtModes: Map<Int, DebtTrackingMode> = emptyMap(),
    val isTransferLabelAuto: Boolean = false,
    val transferExchangeRate: BigDecimal? = null,
    val transferTargetAmount: BigDecimal? = null,
    val isLoadingTransferRate: Boolean = false
)
