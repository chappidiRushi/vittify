package com.reddy.vittify.presentation.ui.features.transactions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionItemEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.service.AttachmentService
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.rememberDecimalInputState
import com.reddy.vittify.presentation.ui.components.AttachmentSection
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyCheckbox
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceSwitch
import com.reddy.vittify.presentation.ui.components.financial.resolveAccountIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyFoldableSection
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.inputs.VittifyHeroAmountInput
import com.reddy.vittify.presentation.ui.components.inputs.VittifyPickerField
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.inputs.vittifyRequiredLabel
import com.reddy.vittify.presentation.ui.icons.Calendar
import com.reddy.vittify.presentation.ui.icons.Category2
import com.reddy.vittify.presentation.ui.icons.Clock
import com.reddy.vittify.presentation.ui.icons.DocumentText2
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.Messages
import com.reddy.vittify.presentation.ui.icons.ReceiptSearch
import com.reddy.vittify.presentation.ui.icons.RefreshCircle
import com.reddy.vittify.presentation.ui.icons.VideoTime
import com.reddy.vittify.presentation.ui.icons.Wallet3
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter
import com.reddy.vittify.utils.capitalizeFirst
import java.time.format.DateTimeFormatter

private val EDIT_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
private val EDIT_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a")

private val EDITABLE_TRANSACTION_TYPES = listOf(
    TransactionType.EXPENSE,
    TransactionType.INCOME,
    TransactionType.TRANSFER,
    TransactionType.CREDIT,
    TransactionType.INVESTMENT
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TransactionDetailEditContent(
    uiState: TransactionDetailUiState,
    transaction: TransactionEntity,
    selectedAccount: AccountBalanceEntity?,
    targetAccount: AccountBalanceEntity?,
    isAiEnabled: Boolean,
    editableAttachments: List<String>,
    attachmentService: AttachmentService,
    viewModel: TransactionDetailViewModel,
    onAmountClick: () -> Unit,
    onDateClick: () -> Unit,
    onTimeClick: () -> Unit,
    onCategoryClick: () -> Unit,
    onAccountClick: () -> Unit,
    onTargetAccountClick: () -> Unit,
    onBillingCycleClick: () -> Unit,
    onCustomCountClick: () -> Unit,
    onCustomUnitClick: () -> Unit,
    onCustomEndDateClick: () -> Unit,
    onScanReceiptClick: () -> Unit,
    onAddAttachment: (String) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onItemCategoryClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val colors = VittifyTheme.colors
    val context = LocalContext.current

    var isSmsExpanded by remember { mutableStateOf(false) }

    val formattedDate = remember(transaction.dateTime) {
        transaction.dateTime.format(EDIT_DATE_FORMATTER)
    }
    val formattedTime = remember(transaction.dateTime) {
        transaction.dateTime.format(EDIT_TIME_FORMATTER)
    }
    val customEndDateFormatted = remember(uiState.customCycleEndDate) {
        uiState.customCycleEndDate?.format(EDIT_DATE_FORMATTER)
    }
    val amountString = remember(transaction.amount) {
        transaction.amount.stripTrailingZeros().toPlainString()
    }
    val currencySymbol = remember(transaction.currency) {
        CurrencyFormatter.getCurrencySymbol(transaction.currency)
    }
    val tone = remember(transaction.transactionType) {
        FinancialTone.fromTransactionType(transaction.transactionType)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.standard)
    ) {
        VittifyHeroAmountInput(
            amountText = amountString,
            currencyCode = transaction.currency,
            currencySymbol = currencySymbol,
            tone = tone,
            label = stringResource(R.string.amount),
            isRequired = true,
            onClick = if (uiState.editableItems.isEmpty()) onAmountClick else null
        )

        VittifyPlatter {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                Text(
                    text = vittifyRequiredLabel(
                        label = stringResource(R.string.type),
                        isRequired = true
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                    verticalArrangement = Arrangement.spacedBy(spacing.tight)
                ) {
                    EDITABLE_TRANSACTION_TYPES.forEach { type ->
                        val typeColor = colors.colorForTone(
                            FinancialTone.fromTransactionType(type),
                            MaterialTheme.colorScheme.primary
                        )
                        VittifyChip(
                            label = type.name.lowercase().capitalizeFirst(),
                            variant = VittifyChipVariant.Filter,
                            selected = transaction.transactionType == type,
                            accentColor = typeColor,
                            compact = true,
                            onClick = { viewModel.updateTransactionType(type) }
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            VittifyPickerField(
                label = stringResource(R.string.date),
                value = formattedDate,
                placeholder = stringResource(R.string.date),
                leadingIcon = Iconax.Calendar,
                isRequired = true,
                onClick = onDateClick,
                modifier = Modifier.weight(1f)
            )
            VittifyPickerField(
                label = "Time",
                value = formattedTime,
                placeholder = "Time",
                leadingIcon = Iconax.Clock,
                onClick = onTimeClick,
                modifier = Modifier.weight(1f)
            )
        }

        VittifyPlatter {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                VittifyTextField(
                    value = transaction.merchantName,
                    onValueChange = viewModel::updateMerchantName,
                    label = stringResource(R.string.merchant_label),
                    placeholder = stringResource(R.string.merchant_label),
                    isRequired = true,
                    leadingContent = uiState.merchantIconSpec?.let { spec ->
                        {
                            VittifyCategoryBadge(
                                iconSpec = spec,
                                tone = uiState.badgeTone,
                                badgeShape = VittifyBadgeShape.Squircle,
                                badgeSize = sizes.iconXl,
                                iconSize = sizes.iconMd
                            )
                        }
                    }
                )
                VittifyTextField(
                    value = transaction.description ?: "",
                    onValueChange = viewModel::updateDescription,
                    label = stringResource(R.string.description_optional_label),
                    placeholder = stringResource(R.string.description),
                    leadingIcon = Iconax.DocumentText2,
                    singleLine = false,
                    maxLines = 4
                )
            }
        }

        VittifyPlatter {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                val isTransfer = transaction.transactionType == TransactionType.TRANSFER
                val sourceIcon = remember(selectedAccount?.id, selectedAccount?.iconResId, selectedAccount?.iconName) {
                    selectedAccount?.let {
                        resolveAccountIconSpec(context, it.bankName, it.accountName, it.iconResId, it.iconName, it.isCreditCard)
                    }
                }

                VittifyPickerField(
                    label = if (isTransfer) stringResource(R.string.select_source_account) else stringResource(R.string.account),
                    value = selectedAccount?.let { "${it.bankName} ••${it.accountLast4}" }
                        ?: transaction.fromAccount,
                    placeholder = stringResource(R.string.select_account),
                    leadingIcon = Iconax.Wallet3,
                    isRequired = isTransfer,
                    leadingContent = sourceIcon?.let { spec ->
                        {
                            VittifyCategoryBadge(
                                iconSpec = spec,
                                badgeShape = VittifyBadgeShape.Circle,
                                badgeSize = sizes.iconXl,
                                iconSize = sizes.iconMd
                            )
                        }
                    },
                    onClick = onAccountClick
                )

                if (isTransfer) {
                    val targetIcon = remember(targetAccount?.id, targetAccount?.iconResId, targetAccount?.iconName) {
                        targetAccount?.let {
                            resolveAccountIconSpec(context, it.bankName, it.accountName, it.iconResId, it.iconName, it.isCreditCard)
                        }
                    }
                    VittifyPickerField(
                        label = stringResource(R.string.select_target_account),
                        value = targetAccount?.let { "${it.bankName} ••${it.accountLast4}" }
                            ?: transaction.toAccount,
                        placeholder = stringResource(R.string.select_target_account),
                        leadingIcon = Iconax.Wallet3,
                        isRequired = true,
                        leadingContent = targetIcon?.let { spec ->
                            {
                                VittifyCategoryBadge(
                                    iconSpec = spec,
                                    badgeShape = VittifyBadgeShape.Circle,
                                    badgeSize = sizes.iconXl,
                                    iconSize = sizes.iconMd
                                )
                            }
                        },
                        onClick = onTargetAccountClick
                    )
                }

                val isSplit = uiState.editableItems.size > 1
                VittifyPickerField(
                    label = stringResource(R.string.category),
                    value = if (isSplit) {
                        stringResource(R.string.split_transaction)
                    } else {
                        listOfNotNull(
                            transaction.category.ifBlank { null },
                            transaction.subcategory?.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                    },
                    placeholder = stringResource(R.string.category),
                    leadingIcon = Iconax.Category2,
                    isRequired = true,
                    enabled = !isSplit,
                    leadingContent = uiState.categoryIconSpec?.let { spec ->
                        {
                            VittifyCategoryBadge(
                                iconSpec = spec,
                                tone = uiState.badgeTone,
                                badgeShape = VittifyBadgeShape.Squircle,
                                badgeSize = sizes.iconXl,
                                iconSize = sizes.iconMd
                            )
                        }
                    },
                    onClick = onCategoryClick
                )

                if (uiState.editableItems.isEmpty()) {
                    var showEditPeopleSheet by remember { mutableStateOf(false) }
                    var showEditTagsSheet by remember { mutableStateOf(false) }
                    val peopleOptions = remember(uiState.allTags) {
                        uiState.allTags.filter { it.type == com.reddy.vittify.data.database.entity.TagType.PERSON }
                    }
                    val eventTagOptions = remember(uiState.allTags) {
                        uiState.allTags.filter { it.type == com.reddy.vittify.data.database.entity.TagType.TAG }
                    }
                    com.reddy.vittify.presentation.ui.features.tags.TagFieldPickerRow(
                        type = com.reddy.vittify.data.database.entity.TagType.PERSON,
                        allTags = peopleOptions,
                        selectedIds = uiState.editablePeopleIds,
                        onClick = { showEditPeopleSheet = true }
                    )
                    com.reddy.vittify.presentation.ui.features.tags.TagFieldPickerRow(
                        type = com.reddy.vittify.data.database.entity.TagType.TAG,
                        allTags = eventTagOptions,
                        selectedIds = uiState.editableEventTagIds,
                        onClick = { showEditTagsSheet = true }
                    )
                    if (uiState.editablePeopleIds.isNotEmpty()) {
                        com.reddy.vittify.presentation.ui.features.tags.DebtTrackingModePicker(
                            selectedMode = uiState.editableDebtMode,
                            onModeChange = viewModel::updateEditableDebtMode
                        )
                    }
                    if (showEditPeopleSheet) {
                        com.reddy.vittify.presentation.ui.features.tags.TagMultiSelectBottomSheet(
                            type = com.reddy.vittify.data.database.entity.TagType.PERSON,
                            options = peopleOptions,
                            selectedIds = uiState.editablePeopleIds,
                            onApply = viewModel::updateEditablePeople,
                            onQuickCreate = { name, cb ->
                                viewModel.quickCreateTag(name, com.reddy.vittify.data.database.entity.TagType.PERSON, cb)
                            },
                            onDismiss = { showEditPeopleSheet = false }
                        )
                    }
                    if (showEditTagsSheet) {
                        com.reddy.vittify.presentation.ui.features.tags.TagMultiSelectBottomSheet(
                            type = com.reddy.vittify.data.database.entity.TagType.TAG,
                            options = eventTagOptions,
                            selectedIds = uiState.editableEventTagIds,
                            onApply = viewModel::updateEditableEventTags,
                            onQuickCreate = { name, cb ->
                                viewModel.quickCreateTag(name, com.reddy.vittify.data.database.entity.TagType.TAG, cb)
                            },
                            onDismiss = { showEditTagsSheet = false }
                        )
                    }
                }
            }
        }

        VittifyPlatter {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VittifyCheckbox(
                        checked = uiState.applyToAllFromMerchant,
                        onCheckedChange = { viewModel.toggleApplyToAllFromMerchant() }
                    )
                    Spacer(modifier = Modifier.width(spacing.tight))
                    Text(
                        text = stringResource(
                            R.string.apply_category_to_all_future_transactions_format,
                            transaction.merchantName
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                }

                AnimatedVisibility(visible = uiState.applyToAllFromMerchant) {
                    VittifyInlineBanner(
                        message = stringResource(R.string.manual_entry_warning),
                        tone = VittifyBannerTone.Info,
                        icon = Icons.Rounded.Info
                    )
                }

                if (uiState.existingTransactionCount > 0) {
                    VittifyHorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VittifyCheckbox(
                            checked = uiState.updateExistingTransactions,
                            onCheckedChange = { viewModel.toggleUpdateExistingTransactions() }
                        )
                        Spacer(modifier = Modifier.width(spacing.tight))
                        Text(
                            text = stringResource(
                                R.string.update_existing_transactions_format,
                                uiState.existingTransactionCount,
                                if (uiState.existingTransactionCount == 1) {
                                    stringResource(R.string.transaction)
                                } else {
                                    stringResource(R.string.transactions_plural)
                                },
                                transaction.merchantName
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    AnimatedVisibility(visible = uiState.updateExistingTransactions) {
                        VittifyButton(
                            text = stringResource(R.string.preview_transaction_matches),
                            onClick = viewModel::showMatchPreviewSheet,
                            variant = VittifyButtonVariant.Tonal,
                            size = VittifyButtonSize.Compact,
                            leadingIcon = Icons.Rounded.ExpandMore,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(spacing.hairline)) {
            VittifyPreferenceSwitch(
                title = stringResource(R.string.recurring_transaction),
                subtitle = stringResource(R.string.mark_as_repeating_payment),
                checked = transaction.isRecurring,
                onCheckedChange = viewModel::updateRecurringStatus,
                iconSpec = com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec.Vector(Iconax.VideoTime),
                position = if (transaction.isRecurring) ListItemPosition.Top else ListItemPosition.Single
            )

            AnimatedVisibility(visible = transaction.isRecurring) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    VittifyPickerField(
                        label = stringResource(R.string.billing_cycle),
                        value = transaction.billingCycle ?: stringResource(R.string.monthly_recurring),
                        placeholder = stringResource(R.string.billing_cycle),
                        leadingIcon = Iconax.VideoTime,
                        onClick = onBillingCycleClick
                    )

                    AnimatedVisibility(visible = uiState.isCustomCycle) {
                        VittifyPlatter {
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                                    ) {
                                        Icon(
                                            imageVector = Iconax.RefreshCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(sizes.iconSm),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = stringResource(R.string.repeat_every),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (uiState.customCycleEndDate != null) {
                                        VittifyIconButton(
                                            icon = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cancel),
                                            variant = VittifyIconButtonVariant.Standard,
                                            onClick = { viewModel.updateSubscriptionCustomCycleEndDate(null) }
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    VittifyChip(
                                        label = uiState.customCycleCount.toString(),
                                        variant = VittifyChipVariant.Action,
                                        onClick = onCustomCountClick
                                    )
                                    VittifyChip(
                                        label = uiState.customCycleUnit.capitalizeFirst(),
                                        variant = VittifyChipVariant.Filter,
                                        selected = true,
                                        onClick = onCustomUnitClick
                                    )
                                }

                                VittifyPickerField(
                                    label = "End date",
                                    value = customEndDateFormatted,
                                    placeholder = "Forever",
                                    leadingIcon = Iconax.Calendar,
                                    onClick = onCustomEndDateClick,
                                    onClear = if (uiState.customCycleEndDate != null) {
                                        { viewModel.updateSubscriptionCustomCycleEndDate(null) }
                                    } else null
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isAiEnabled) {
            VittifyListItem(
                position = ListItemPosition.Single,
                onClick = onScanReceiptClick,
                leading = {
                    VittifyCategoryBadge(
                        iconSpec = com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec.Vector(Iconax.ReceiptSearch),
                        badgeShape = VittifyBadgeShape.Circle,
                        badgeSize = sizes.categoryBadge,
                        iconSize = sizes.iconMd
                    )
                },
                headline = {
                    Text(
                        text = stringResource(R.string.scan_receipt),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                supporting = {
                    Text(
                        text = stringResource(R.string.scan_receipt_ai_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            )
        }

        AttachmentSection(
            attachments = editableAttachments,
            attachmentService = attachmentService,
            onAddAttachment = onAddAttachment,
            onRemoveAttachment = onRemoveAttachment,
            onAttachmentClick = {},
            isEditable = true
        )

        if (!transaction.smsBody.isNullOrBlank()) {
            VittifyPlatter {
                VittifyFoldableSection(
                    title = stringResource(R.string.original_sms),
                    leadingIcon = Iconax.Messages,
                    expanded = isSmsExpanded,
                    onToggle = { isSmsExpanded = !isSmsExpanded }
                ) {
                    Surface(
                        shape = shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = transaction.smsBody,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(spacing.compact)
                        )
                    }
                }
            }
        }

        EditableItemsSection(
            items = uiState.editableItems,
            allTags = uiState.allTags,
            itemPeopleIds = uiState.editableItemPeopleIds,
            itemEventTagIds = uiState.editableItemEventTagIds,
            itemDebtModes = uiState.editableItemDebtModes,
            onAddItem = viewModel::addEditableItem,
            onUpdateItem = viewModel::updateEditableItem,
            onRemoveItem = viewModel::removeEditableItem,
            onSelectCategory = onItemCategoryClick,
            onApplyItemPeople = viewModel::updateEditableItemPeople,
            onApplyItemTags = viewModel::updateEditableItemEventTags,
            onItemDebtModeChange = viewModel::updateEditableItemDebtMode,
            onQuickCreateTag = viewModel::quickCreateTag
        )
    }
}

@Composable
private fun EditableItemsSection(
    items: List<TransactionItemEntity>,
    allTags: List<com.reddy.vittify.data.database.entity.TagEntity>,
    itemPeopleIds: Map<Int, Set<Long>>,
    itemEventTagIds: Map<Int, Set<Long>>,
    itemDebtModes: Map<Int, com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode>,
    onAddItem: () -> Unit,
    onUpdateItem: (Int, TransactionItemEntity) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onSelectCategory: (Int) -> Unit,
    onApplyItemPeople: (Int, Set<Long>) -> Unit,
    onApplyItemTags: (Int, Set<Long>) -> Unit,
    onItemDebtModeChange: (Int, com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode) -> Unit,
    onQuickCreateTag: (String, com.reddy.vittify.data.database.entity.TagType, (com.reddy.vittify.data.database.entity.TagEntity) -> Unit) -> Unit
) {
    val spacing = VittifyTheme.spacing
    var pickingPeopleIdx by remember { mutableStateOf<Int?>(null) }
    var pickingTagsIdx by remember { mutableStateOf<Int?>(null) }
    val peopleOptions = remember(allTags) { allTags.filter { it.type == com.reddy.vittify.data.database.entity.TagType.PERSON } }
    val eventTagOptions = remember(allTags) { allTags.filter { it.type == com.reddy.vittify.data.database.entity.TagType.TAG } }

    pickingPeopleIdx?.let { idx ->
        com.reddy.vittify.presentation.ui.features.tags.TagMultiSelectBottomSheet(
            type = com.reddy.vittify.data.database.entity.TagType.PERSON,
            options = peopleOptions,
            selectedIds = itemPeopleIds[idx].orEmpty(),
            onApply = { onApplyItemPeople(idx, it) },
            onQuickCreate = { n, cb -> onQuickCreateTag(n, com.reddy.vittify.data.database.entity.TagType.PERSON, cb) },
            onDismiss = { pickingPeopleIdx = null }
        )
    }
    pickingTagsIdx?.let { idx ->
        com.reddy.vittify.presentation.ui.features.tags.TagMultiSelectBottomSheet(
            type = com.reddy.vittify.data.database.entity.TagType.TAG,
            options = eventTagOptions,
            selectedIds = itemEventTagIds[idx].orEmpty(),
            onApply = { onApplyItemTags(idx, it) },
            onQuickCreate = { n, cb -> onQuickCreateTag(n, com.reddy.vittify.data.database.entity.TagType.TAG, cb) },
            onDismiss = { pickingTagsIdx = null }
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.tight)
    ) {
        VittifySectionHeader(
            title = stringResource(R.string.split_transaction),
            trailingContent = {
                VittifyChip(
                    label = stringResource(R.string.add_item),
                    variant = VittifyChipVariant.Action,
                    leadingIcon = Icons.Rounded.Add,
                    compact = true,
                    onClick = onAddItem
                )
            }
        )

        items.forEachIndexed { index, item ->
            EditableSplitItemRow(
                index = index,
                item = item,
                peopleOptions = peopleOptions,
                eventTagOptions = eventTagOptions,
                selectedPeopleIds = itemPeopleIds[index].orEmpty(),
                selectedEventTagIds = itemEventTagIds[index].orEmpty(),
                debtMode = itemDebtModes[index] ?: com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode.NONE,
                onUpdateItem = onUpdateItem,
                onRemoveItem = onRemoveItem,
                onSelectCategory = onSelectCategory,
                onPickPeople = { pickingPeopleIdx = index },
                onPickTags = { pickingTagsIdx = index },
                onDebtModeChange = { onItemDebtModeChange(index, it) }
            )
        }
    }
}

@Composable
private fun EditableSplitItemRow(
    index: Int,
    item: TransactionItemEntity,
    peopleOptions: List<com.reddy.vittify.data.database.entity.TagEntity>,
    eventTagOptions: List<com.reddy.vittify.data.database.entity.TagEntity>,
    selectedPeopleIds: Set<Long>,
    selectedEventTagIds: Set<Long>,
    debtMode: com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode,
    onUpdateItem: (Int, TransactionItemEntity) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onSelectCategory: (Int) -> Unit,
    onPickPeople: () -> Unit,
    onPickTags: () -> Unit,
    onDebtModeChange: (com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode) -> Unit
) {
    val spacing = VittifyTheme.spacing
    val (amountText, onAmountInputChanged) = rememberDecimalInputState(
        amount = item.amount,
        key = index
    )
    VittifyPlatter {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                verticalAlignment = Alignment.Top
            ) {
                VittifyTextField(
                    value = item.name,
                    onValueChange = { onUpdateItem(index, item.copy(name = it)) },
                    label = stringResource(R.string.item_name),
                    placeholder = stringResource(R.string.item_name),
                    modifier = Modifier.weight(1.4f)
                )
                VittifyTextField(
                    value = amountText,
                    onValueChange = { str ->
                        onUpdateItem(index, item.copy(amount = onAmountInputChanged(str)))
                    },
                    label = stringResource(R.string.amount),
                    placeholder = "0",
                    isRequired = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    showClearButton = false,
                    modifier = Modifier.weight(1f)
                )
                VittifyIconButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.delete),
                    variant = VittifyIconButtonVariant.Standard,
                    tintOverride = MaterialTheme.colorScheme.error,
                    onClick = { onRemoveItem(index) }
                )
            }

            VittifyPickerField(
                label = stringResource(R.string.category),
                value = listOfNotNull(
                    item.category.ifBlank { null },
                    item.subcategory?.takeIf { it.isNotBlank() }
                ).joinToString(" • "),
                placeholder = stringResource(R.string.category),
                leadingIcon = Iconax.Category2,
                isRequired = true,
                onClick = { onSelectCategory(index) }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                com.reddy.vittify.presentation.ui.features.tags.TagFieldPickerRow(
                    type = com.reddy.vittify.data.database.entity.TagType.PERSON,
                    allTags = peopleOptions,
                    selectedIds = selectedPeopleIds,
                    compact = true,
                    onClick = onPickPeople,
                    modifier = Modifier.weight(1f)
                )
                com.reddy.vittify.presentation.ui.features.tags.TagFieldPickerRow(
                    type = com.reddy.vittify.data.database.entity.TagType.TAG,
                    allTags = eventTagOptions,
                    selectedIds = selectedEventTagIds,
                    compact = true,
                    onClick = onPickTags,
                    modifier = Modifier.weight(1f)
                )
            }
            if (selectedPeopleIds.isNotEmpty()) {
                com.reddy.vittify.presentation.ui.features.tags.DebtTrackingModePicker(
                    selectedMode = debtMode,
                    onModeChange = onDebtModeChange,
                    title = "Item balance"
                )
            }
        }
    }
}
