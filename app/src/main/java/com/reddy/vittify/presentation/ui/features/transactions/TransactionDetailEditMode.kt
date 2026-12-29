package com.reddy.vittify.presentation.ui.features.transactions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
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
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.service.AttachmentService
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyCheckbox
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.financial.resolveCategoryIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyFoldableSection
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.features.transactions.form.TransactionFormActions
import com.reddy.vittify.presentation.ui.features.transactions.form.TransactionFormContent
import com.reddy.vittify.presentation.ui.features.transactions.form.TransactionFormModel
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.Messages
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@Composable
internal fun TransactionDetailEditContent(
    uiState: TransactionDetailUiState,
    transaction: TransactionEntity,
    selectedAccount: AccountBalanceEntity?,
    targetAccount: AccountBalanceEntity?,
    hasAvailableAccounts: Boolean,
    categories: List<CategoryEntity>,
    allSubcategories: Map<Long, List<SubcategoryEntity>>,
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
    onSubscriptionLinkClick: () -> Unit,
    onScanReceiptClick: () -> Unit,
    onAddAttachment: (String) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onItemCategoryClick: (Int) -> Unit,
    onAddSubcategory: (CategoryEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val context = LocalContext.current

    var isSmsExpanded by remember { mutableStateOf(false) }

    val amountString = remember(transaction.amount) {
        transaction.amount.stripTrailingZeros().toPlainString()
    }
    val supportsSubscription = transaction.transactionType == TransactionType.EXPENSE ||
        transaction.transactionType == TransactionType.CREDIT
    val linkedSubscriptionLabel = when {
        uiState.createNewSubscriptionFromEdit -> transaction.merchantName.ifBlank {
            stringResource(R.string.create_subscription_from_txn)
        }
        uiState.editableLinkedSubscription != null -> uiState.editableLinkedSubscription.merchantName
        uiState.subscription != null && transaction.subscriptionId == uiState.subscription.id ->
            uiState.subscription.merchantName
        else -> null
    }
    val isLinkedToSubscription = supportsSubscription && (
        uiState.createNewSubscriptionFromEdit ||
            uiState.editableLinkedSubscription != null ||
            transaction.subscriptionId != null ||
            transaction.isRecurring
        )
    val liveCategoryIconSpec = remember(transaction.category, categories, context) {
        categories.find { it.name == transaction.category }?.let { cat ->
            resolveCategoryIconSpec(
                context = context,
                iconName = cat.iconName,
                iconResId = cat.iconResId,
                fallbackVector = Icons.Rounded.Category
            )
        }
    }
    val liveMerchantIconSpec = remember(
        uiState.merchantIconSpec,
        transaction.transactionType,
        uiState.transaction?.transactionType
    ) {
        uiState.merchantIconSpec.takeIf {
            transaction.transactionType != TransactionType.TRANSFER &&
                transaction.transactionType == uiState.transaction?.transactionType
        }
    }

    val formModel = remember(
        uiState,
        transaction,
        amountString,
        supportsSubscription,
        linkedSubscriptionLabel,
        isLinkedToSubscription,
        liveCategoryIconSpec,
        liveMerchantIconSpec,
        selectedAccount,
        targetAccount,
        hasAvailableAccounts,
        categories,
        allSubcategories,
        editableAttachments,
        isAiEnabled
    ) {
        TransactionFormModel(
            amountText = amountString,
            currencyCode = transaction.currency,
            transactionType = transaction.transactionType,
            dateTime = transaction.dateTime,
            merchantName = transaction.merchantName,
            merchantIconSpec = liveMerchantIconSpec,
            merchantBadgeTone = uiState.badgeTone,
            notes = transaction.description.orEmpty(),
            categoryName = transaction.category,
            subcategoryName = transaction.subcategory,
            categoryIconSpec = liveCategoryIconSpec ?: uiState.categoryIconSpec,
            selectedAccount = selectedAccount,
            targetAccount = targetAccount,
            hasAvailableAccounts = hasAvailableAccounts,
            transferExchangeRate = uiState.transferExchangeRate,
            transferTargetAmount = uiState.transferTargetAmount ?: transaction.targetAmount,
            isLoadingTransferRate = uiState.isLoadingTransferRate,
            showSubscriptionLink = supportsSubscription,
            isLinkedToSubscription = isLinkedToSubscription,
            linkedSubscriptionName = linkedSubscriptionLabel,
            items = uiState.editableItems,
            categories = categories,
            allSubcategories = allSubcategories,
            allTags = uiState.allTags,
            selectedPeopleIds = uiState.editablePeopleIds,
            selectedEventTagIds = uiState.editableEventTagIds,
            debtTrackingMode = uiState.editableDebtMode,
            settleWithPersonId = uiState.editableSettleWithPersonId,
            itemPeopleIds = uiState.editableItemPeopleIds,
            itemEventTagIds = uiState.editableItemEventTagIds,
            itemDebtModes = uiState.editableItemDebtModes,
            attachments = editableAttachments,
            isAiEnabled = isAiEnabled
        )
    }

    val formActions = remember(
        viewModel,
        onAmountClick,
        onScanReceiptClick,
        onCategoryClick,
        onAccountClick,
        onTargetAccountClick,
        onDateClick,
        onTimeClick,
        onAddAttachment,
        onRemoveAttachment,
        onItemCategoryClick,
        onAddSubcategory,
        onSubscriptionLinkClick
    ) {
        TransactionFormActions(
            onTypeSelect = viewModel::updateTransactionType,
            onAmountClick = onAmountClick,
            onScanReceiptClick = onScanReceiptClick,
            onMerchantChange = viewModel::updateMerchantName,
            onNotesChange = { viewModel.updateDescription(it) },
            onCategoryClick = onCategoryClick,
            onAccountClick = onAccountClick,
            onTargetAccountClick = onTargetAccountClick,
            onSwapAccounts = viewModel::swapTransferAccounts,
            onDateClick = onDateClick,
            onTimeClick = onTimeClick,
            onPeopleChange = viewModel::updateEditablePeople,
            onTagsChange = viewModel::updateEditableEventTags,
            onDebtModeChange = viewModel::updateEditableDebtMode,
            onSettleWithPersonChange = viewModel::updateEditableSettleWithPerson,
            onQuickCreateTag = viewModel::quickCreateTag,
            onAddAttachment = onAddAttachment,
            onRemoveAttachment = onRemoveAttachment,
            onAddSplitItem = viewModel::addEditableItem,
            onUpdateSplitItem = viewModel::updateEditableItem,
            onRemoveSplitItem = viewModel::removeEditableItem,
            onSplitItemCategoryClick = onItemCategoryClick,
            onSplitItemPeopleChange = viewModel::updateEditableItemPeople,
            onSplitItemTagsChange = viewModel::updateEditableItemEventTags,
            onSplitItemDebtModeChange = viewModel::updateEditableItemDebtMode,
            onAddSubcategory = onAddSubcategory,
            onSubscriptionLinkClick = onSubscriptionLinkClick
        )
    }

    TransactionFormContent(
        model = formModel,
        actions = formActions,
        attachmentService = attachmentService,
        modifier = modifier,
        trailingContent = {
            if (transaction.transactionType != TransactionType.TRANSFER && transaction.merchantName.isNotBlank()) {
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
            }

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
        }
    )
}
