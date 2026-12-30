package com.reddy.vittify.presentation.ui.features.transactions.form

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.TagType
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.service.AttachmentService
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.ui.components.AttachmentSection
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.resolveAccountIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.inputs.VittifyHeroAmountInput
import com.reddy.vittify.presentation.ui.components.inputs.VittifyPickerField
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.features.add.AddSplitItemsSection
import com.reddy.vittify.presentation.ui.features.add.TransferCurrencyBreakdownCard
import com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode
import com.reddy.vittify.presentation.ui.features.tags.DebtTrackingModePicker
import com.reddy.vittify.presentation.ui.features.tags.TagFieldPickerRow
import com.reddy.vittify.presentation.ui.features.tags.TagMultiSelectBottomSheet
import com.reddy.vittify.presentation.ui.icons.Calendar
import com.reddy.vittify.presentation.ui.icons.Category2
import com.reddy.vittify.presentation.ui.icons.Clock
import com.reddy.vittify.presentation.ui.icons.DocumentText2
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.ReceiptSearch
import com.reddy.vittify.presentation.ui.icons.Shop
import com.reddy.vittify.presentation.ui.icons.VideoPlay
import com.reddy.vittify.presentation.ui.icons.Wallet3
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter
import java.math.BigDecimal
import java.time.format.DateTimeFormatter

private val FORM_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
private val FORM_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a")

private val SELECTABLE_TRANSACTION_TYPES = listOf(
    TransactionType.EXPENSE,
    TransactionType.INCOME,
    TransactionType.TRANSFER,
    TransactionType.CREDIT,
    TransactionType.INVESTMENT
)

/**
 * Shared Add/Edit transaction form arranged in logical intent-first order:
 * 1. Type selector (adapts tone, labels, and required fields)
 * 2. Hero amount (+ inline AI receipt scan for expenses)
 * 3. Core essentials platter (single-account or From/Swap/To transfer flow + date/time)
 * 4. Optional details chip rail with progressive disclosure platters
 * 5. Caller-provided trailing content (e.g. merchant rules / SMS source in Edit mode)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionFormContent(
    model: TransactionFormModel,
    actions: TransactionFormActions,
    attachmentService: AttachmentService,
    modifier: Modifier = Modifier,
    trailingContent: @Composable () -> Unit = {}
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val colors = VittifyTheme.colors
    val motion = VittifyTheme.motion
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current

    val rules = remember(
        model.transactionType,
        model.items.isNotEmpty(),
        model.selectedPeopleIds.isNotEmpty()
    ) {
        resolveTransactionFormRules(
            type = model.transactionType,
            hasExistingSplit = model.items.isNotEmpty(),
            hasExistingPeople = model.selectedPeopleIds.isNotEmpty()
        )
    }

    val tone = remember(model.transactionType) {
        FinancialTone.fromTransactionType(model.transactionType)
    }
    val currencySymbol = remember(model.currencyCode) {
        CurrencyFormatter.getCurrencySymbol(model.currencyCode)
    }
    val formattedDate = remember(model.dateTime) {
        model.dateTime.format(FORM_DATE_FORMATTER)
    }
    val formattedTime = remember(model.dateTime) {
        model.dateTime.format(FORM_TIME_FORMATTER)
    }

    var notesExpanded by rememberSaveable { mutableStateOf(model.notes.isNotBlank()) }
    var attachmentsExpanded by rememberSaveable { mutableStateOf(model.attachments.isNotEmpty()) }
    var showPeopleSheet by remember { mutableStateOf(false) }
    var showTagsSheet by remember { mutableStateOf(false) }
    var editingItemPeopleIndex by remember { mutableStateOf<Int?>(null) }
    var editingItemTagsIndex by remember { mutableStateOf<Int?>(null) }

    // Auto-reveal optional sections if pre-filled asynchronously (e.g. receipt scan, NLP draft, or load).
    LaunchedEffect(model.notes) {
        if (model.notes.isNotBlank()) notesExpanded = true
    }
    LaunchedEffect(model.attachments.size) {
        if (model.attachments.isNotEmpty()) attachmentsExpanded = true
    }

    val peopleOptions = remember(model.allTags) {
        model.allTags.filter { it.type == TagType.PERSON }
    }
    val eventTagOptions = remember(model.allTags) {
        model.allTags.filter { it.type == TagType.TAG }
    }

    val expandAnim = if (motion.reducedMotion) fadeIn() else fadeIn() + expandVertically()
    val collapseAnim = if (motion.reducedMotion) fadeOut() else fadeOut() + shrinkVertically()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.compact)
    ) {
        model.generalError?.let { errorMsg ->
            VittifyInlineBanner(
                message = errorMsg,
                tone = VittifyBannerTone.Error
            )
        }

        // 1. Transaction Type Selector
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.tight),
            verticalArrangement = Arrangement.spacedBy(spacing.micro)
        ) {
            SELECTABLE_TRANSACTION_TYPES.forEach { type ->
                val accent = colors.colorForTone(
                    FinancialTone.fromTransactionType(type),
                    MaterialTheme.colorScheme.primary
                )
                VittifyChip(
                    label = stringResource(type.labelRes),
                    variant = VittifyChipVariant.Filter,
                    selected = model.transactionType == type,
                    leadingIcon = type.typeIcon(),
                    accentColor = accent,
                    compact = true,
                    onClick = { actions.onTypeSelect(type) }
                )
            }
        }

        // 2. Hero Amount Card
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            VittifyHeroAmountInput(
                amountText = model.amountText.ifBlank { "0" },
                currencyCode = model.currencyCode,
                currencySymbol = currencySymbol,
                tone = tone,
                label = stringResource(R.string.amount),
                isRequired = true,
                onClick = if (model.items.isEmpty()) actions.onAmountClick else null
            )

            if (model.items.isNotEmpty() || (model.isAiEnabled && rules.supportsReceiptScan)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (model.items.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.txn_split_autosum_format, model.items.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = spacing.micro)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    if (model.isAiEnabled && rules.supportsReceiptScan) {
                        VittifyChip(
                            label = stringResource(R.string.scan_receipt),
                            leadingIcon = Iconax.ReceiptSearch,
                            variant = VittifyChipVariant.Action,
                            accentColor = MaterialTheme.colorScheme.primary,
                            compact = true,
                            onClick = actions.onScanReceiptClick
                        )
                    }
                }
            }

            if (!model.amountError.isNullOrBlank()) {
                Text(
                    text = model.amountError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = spacing.micro)
                )
            }
        }

        // 3. Core Essentials Platter
        VittifyPlatter {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                if (rules.isTransfer) {
                    AccountPickerRow(
                        label = stringResource(R.string.select_source_account),
                        account = model.selectedAccount,
                        hasAccounts = model.hasAvailableAccounts,
                        isRequired = true,
                        errorText = model.accountError,
                        onClick = actions.onAccountClick
                    )

                    if (model.selectedAccount != null || model.targetAccount != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            VittifyChip(
                                label = stringResource(R.string.txn_swap_accounts),
                                leadingIcon = Icons.Rounded.SwapVert,
                                variant = VittifyChipVariant.Action,
                                compact = true,
                                onClick = actions.onSwapAccounts
                            )
                        }
                    }

                    AccountPickerRow(
                        label = stringResource(R.string.select_target_account),
                        account = model.targetAccount,
                        hasAccounts = model.hasAvailableAccounts,
                        isRequired = true,
                        errorText = model.targetAccountError,
                        onClick = actions.onTargetAccountClick
                    )

                    AnimatedVisibility(
                        visible = model.selectedAccount != null && model.targetAccount != null,
                        enter = expandAnim,
                        exit = collapseAnim
                    ) {
                        val sourceAcc = model.selectedAccount
                        val targetAcc = model.targetAccount
                        if (sourceAcc != null && targetAcc != null) {
                            val fromAmt = model.amountText.toBigDecimalOrNull() ?: BigDecimal.ZERO
                            val toAmt = model.transferTargetAmount ?: fromAmt
                            TransferCurrencyBreakdownCard(
                                fromAccountName = "${sourceAcc.bankName} (•••• ${sourceAcc.accountLast4})",
                                fromCurrency = sourceAcc.currency,
                                fromAmount = fromAmt,
                                toAccountName = "${targetAcc.bankName} (•••• ${targetAcc.accountLast4})",
                                toCurrency = targetAcc.currency,
                                toAmount = toAmt,
                                exchangeRate = model.transferExchangeRate,
                                isLoadingRate = model.isLoadingTransferRate
                            )
                        }
                    }

                    VittifyHorizontalDivider()

                    VittifyTextField(
                        value = model.merchantName,
                        onValueChange = actions.onMerchantChange,
                        label = stringResource(rules.merchantLabelRes),
                        placeholder = stringResource(rules.merchantPlaceholderRes),
                        leadingIcon = Icons.Rounded.SwapHoriz,
                        isRequired = true,
                        errorText = model.merchantError,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
                    )
                } else {
                    VittifyTextField(
                        value = model.merchantName,
                        onValueChange = actions.onMerchantChange,
                        label = stringResource(rules.merchantLabelRes),
                        placeholder = stringResource(rules.merchantPlaceholderRes),
                        leadingIcon = if (model.merchantIconSpec == null) Iconax.Shop else null,
                        leadingContent = model.merchantIconSpec?.let { spec ->
                            {
                                VittifyCategoryBadge(
                                    iconSpec = spec,
                                    tone = model.merchantBadgeTone,
                                    badgeShape = VittifyBadgeShape.Squircle,
                                    badgeSize = sizes.iconXl,
                                    iconSize = sizes.iconMd
                                )
                            }
                        },
                        isRequired = true,
                        errorText = model.merchantError,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
                    )

                    if (rules.requiresCategory) {
                        val isSplit = model.items.size > 1
                        val categoryValue = if (isSplit) {
                            stringResource(R.string.split_transaction)
                        } else {
                            listOfNotNull(
                                model.categoryName.ifBlank { null },
                                model.subcategoryName?.takeIf { it.isNotBlank() }
                            ).joinToString(" • ")
                        }
                        VittifyPickerField(
                            label = stringResource(R.string.category),
                            value = categoryValue,
                            placeholder = stringResource(R.string.category),
                            leadingIcon = if (model.categoryIconSpec == null) Iconax.Category2 else null,
                            leadingContent = model.categoryIconSpec?.let { spec ->
                                {
                                    VittifyCategoryBadge(
                                        iconSpec = spec,
                                        tone = model.merchantBadgeTone,
                                        badgeShape = VittifyBadgeShape.Squircle,
                                        badgeSize = sizes.iconXl,
                                        iconSize = sizes.iconMd
                                    )
                                }
                            },
                            isRequired = true,
                            enabled = !isSplit,
                            errorText = model.categoryError,
                            onClick = actions.onCategoryClick
                        )
                    }

                    AccountPickerRow(
                        label = stringResource(rules.accountLabelRes),
                        account = model.selectedAccount,
                        hasAccounts = model.hasAvailableAccounts,
                        isRequired = model.hasAvailableAccounts,
                        errorText = model.accountError,
                        onClick = actions.onAccountClick
                    )
                }

                // When row (Date + Time side-by-side inside Core Platter)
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
                        compact = true,
                        onClick = actions.onDateClick,
                        modifier = Modifier.weight(1f)
                    )
                    VittifyPickerField(
                        label = stringResource(R.string.txn_time_label),
                        value = formattedTime,
                        placeholder = stringResource(R.string.txn_time_label),
                        leadingIcon = Iconax.Clock,
                        compact = true,
                        onClick = actions.onTimeClick,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Optional Details Chip Rail (Progressive Disclosure)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            VittifySectionHeader(title = stringResource(R.string.txn_optional_details))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                verticalArrangement = Arrangement.spacedBy(spacing.micro)
            ) {
                val hasNote = model.notes.isNotBlank()
                VittifyChip(
                    label = stringResource(R.string.txn_chip_note),
                    leadingIcon = if (hasNote) Icons.Rounded.Check else Icons.Rounded.Add,
                    variant = VittifyChipVariant.Filter,
                    selected = notesExpanded || hasNote,
                    compact = true,
                    onClick = { notesExpanded = !notesExpanded }
                )

                if (rules.supportsPeopleDebt && model.items.isEmpty()) {
                    val count = model.selectedPeopleIds.size
                    VittifyChip(
                        label = if (count > 0) {
                            stringResource(R.string.txn_chip_people_count, count)
                        } else {
                            stringResource(R.string.txn_chip_people)
                        },
                        leadingIcon = Icons.Rounded.Person,
                        variant = VittifyChipVariant.Filter,
                        selected = count > 0,
                        compact = true,
                        onClick = { showPeopleSheet = true }
                    )
                }

                if (model.items.isEmpty()) {
                    val tagCount = model.selectedEventTagIds.size
                    VittifyChip(
                        label = if (tagCount > 0) {
                            stringResource(R.string.txn_chip_tags_count, tagCount)
                        } else {
                            stringResource(R.string.txn_chip_tag)
                        },
                        leadingIcon = Icons.Rounded.LocalOffer,
                        variant = VittifyChipVariant.Filter,
                        selected = tagCount > 0,
                        compact = true,
                        onClick = { showTagsSheet = true }
                    )
                }

                if (rules.supportsSplitItems) {
                    val itemCount = model.items.size
                    VittifyChip(
                        label = if (itemCount > 0) {
                            stringResource(R.string.txn_chip_split_count, itemCount)
                        } else {
                            stringResource(R.string.txn_chip_split)
                        },
                        leadingIcon = Icons.Rounded.Splitscreen,
                        variant = VittifyChipVariant.Filter,
                        selected = itemCount > 0,
                        compact = true,
                        onClick = actions.onAddSplitItem
                    )
                }

                val fileCount = model.attachments.size
                VittifyChip(
                    label = if (fileCount > 0) {
                        stringResource(R.string.txn_chip_attachment_count, fileCount)
                    } else {
                        stringResource(R.string.txn_chip_attachment)
                    },
                    leadingIcon = Icons.Rounded.AttachFile,
                    variant = VittifyChipVariant.Filter,
                    selected = attachmentsExpanded || fileCount > 0,
                    compact = true,
                    onClick = { attachmentsExpanded = !attachmentsExpanded }
                )

                if (model.showSubscriptionLink && (rules.supportsSubscriptionLink || model.isLinkedToSubscription)) {
                    val subLabel = model.linkedSubscriptionName?.takeIf { it.isNotBlank() }?.let { name ->
                        stringResource(R.string.txn_chip_subscription_linked, name)
                    } ?: stringResource(R.string.txn_chip_subscription)
                    VittifyChip(
                        label = subLabel,
                        leadingIcon = Iconax.VideoPlay,
                        variant = VittifyChipVariant.Filter,
                        selected = model.isLinkedToSubscription,
                        compact = true,
                        onClick = actions.onSubscriptionLinkClick
                    )
                }
            }
        }

        // Expanded Optional Platters
        AnimatedVisibility(
            visible = notesExpanded || model.notes.isNotBlank(),
            enter = expandAnim,
            exit = collapseAnim
        ) {
            VittifyPlatter {
                VittifyTextField(
                    value = model.notes,
                    onValueChange = actions.onNotesChange,
                    label = stringResource(R.string.notes_optional),
                    placeholder = stringResource(R.string.notes_placeholder),
                    leadingIcon = Iconax.DocumentText2,
                    singleLine = false,
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
                )
            }
        }

        AnimatedVisibility(
            visible = model.items.isEmpty() && (model.selectedPeopleIds.isNotEmpty() || model.selectedEventTagIds.isNotEmpty()),
            enter = expandAnim,
            exit = collapseAnim
        ) {
            VittifyPlatter {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                    if (model.selectedPeopleIds.isNotEmpty()) {
                        TagFieldPickerRow(
                            type = TagType.PERSON,
                            allTags = peopleOptions,
                            selectedIds = model.selectedPeopleIds,
                            label = stringResource(R.string.txn_label_people),
                            onClick = { showPeopleSheet = true }
                        )

                        DebtTrackingModePicker(
                            selectedMode = model.debtTrackingMode,
                            onModeChange = actions.onDebtModeChange
                        )

                        if (model.selectedPeopleIds.size == 1 && model.debtTrackingMode == DebtTrackingMode.NONE) {
                            val onlyPersonId = model.selectedPeopleIds.first()
                            val onlyPersonName = peopleOptions.find { it.id == onlyPersonId }?.name ?: "them"
                            val isSettlement = model.settleWithPersonId == onlyPersonId
                            val settleLabel = if (model.transactionType == TransactionType.INCOME) {
                                stringResource(R.string.txn_repayment_from, onlyPersonName)
                            } else {
                                stringResource(R.string.txn_repayment_to, onlyPersonName)
                            }
                            VittifyChip(
                                label = settleLabel,
                                variant = VittifyChipVariant.Filter,
                                selected = isSettlement,
                                onClick = {
                                    actions.onSettleWithPersonChange(if (isSettlement) null else onlyPersonId)
                                }
                            )
                        }
                    }

                    if (model.selectedEventTagIds.isNotEmpty()) {
                        if (model.selectedPeopleIds.isNotEmpty()) {
                            VittifyHorizontalDivider()
                        }
                        TagFieldPickerRow(
                            type = TagType.TAG,
                            allTags = eventTagOptions,
                            selectedIds = model.selectedEventTagIds,
                            label = stringResource(R.string.txn_label_tags),
                            onClick = { showTagsSheet = true }
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = attachmentsExpanded || model.attachments.isNotEmpty(),
            enter = expandAnim,
            exit = collapseAnim
        ) {
            AttachmentSection(
                attachments = model.attachments,
                attachmentService = attachmentService,
                onAddAttachment = actions.onAddAttachment,
                onRemoveAttachment = actions.onRemoveAttachment,
                onAttachmentClick = {},
                isEditable = true
            )
        }

        AnimatedVisibility(
            visible = rules.supportsSplitItems && model.items.isNotEmpty(),
            enter = expandAnim,
            exit = collapseAnim
        ) {
            AddSplitItemsSection(
                items = model.items,
                onAddItem = actions.onAddSplitItem,
                onUpdateItem = actions.onUpdateSplitItem,
                onRemoveItem = actions.onRemoveSplitItem,
                categories = model.categories,
                subcategoriesMap = model.allSubcategories,
                onAddSubcategory = actions.onAddSubcategory,
                onEditItemCategory = actions.onSplitItemCategoryClick,
                allTags = model.allTags,
                itemPeopleIds = model.itemPeopleIds,
                itemEventTagIds = model.itemEventTagIds,
                itemDebtModes = model.itemDebtModes,
                onPickItemPeople = { editingItemPeopleIndex = it },
                onPickItemTags = { editingItemTagsIndex = it },
                onItemDebtModeChange = actions.onSplitItemDebtModeChange
            )
        }

        // 5. Caller Trailing Content (e.g. Edit-mode merchant rules & SMS)
        trailingContent()
    }

    if (showPeopleSheet) {
        TagMultiSelectBottomSheet(
            type = TagType.PERSON,
            options = peopleOptions,
            selectedIds = model.selectedPeopleIds,
            onApply = actions.onPeopleChange,
            onQuickCreate = { name, cb -> actions.onQuickCreateTag(name, TagType.PERSON, cb) },
            onDismiss = { showPeopleSheet = false }
        )
    }

    if (showTagsSheet) {
        TagMultiSelectBottomSheet(
            type = TagType.TAG,
            options = eventTagOptions,
            selectedIds = model.selectedEventTagIds,
            onApply = actions.onTagsChange,
            onQuickCreate = { name, cb -> actions.onQuickCreateTag(name, TagType.TAG, cb) },
            onDismiss = { showTagsSheet = false }
        )
    }

    editingItemPeopleIndex?.let { idx ->
        TagMultiSelectBottomSheet(
            type = TagType.PERSON,
            options = peopleOptions,
            selectedIds = model.itemPeopleIds[idx].orEmpty(),
            onApply = { actions.onSplitItemPeopleChange(idx, it) },
            onQuickCreate = { name, cb -> actions.onQuickCreateTag(name, TagType.PERSON, cb) },
            onDismiss = { editingItemPeopleIndex = null }
        )
    }

    editingItemTagsIndex?.let { idx ->
        TagMultiSelectBottomSheet(
            type = TagType.TAG,
            options = eventTagOptions,
            selectedIds = model.itemEventTagIds[idx].orEmpty(),
            onApply = { actions.onSplitItemTagsChange(idx, it) },
            onQuickCreate = { name, cb -> actions.onQuickCreateTag(name, TagType.TAG, cb) },
            onDismiss = { editingItemTagsIndex = null }
        )
    }
}

@Composable
private fun AccountPickerRow(
    label: String,
    account: AccountBalanceEntity?,
    hasAccounts: Boolean,
    isRequired: Boolean,
    errorText: String?,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val sizes = VittifyTheme.sizes
    val formattedValue = remember(account) {
        account?.let { acc ->
            val suffix = if (acc.isWallet || acc.accountLast4.equals("wallet", ignoreCase = true)) {
                "Wallet"
            } else {
                "••${acc.accountLast4}"
            }
            val balanceText = CurrencyFormatter.formatCurrency(acc.balance, acc.currency)
            "${acc.bankName} $suffix • $balanceText"
        }
    }
    val accountIconSpec = remember(account, context) {
        account?.let { acc ->
            resolveAccountIconSpec(
                context = context,
                bankName = acc.bankName,
                accountName = acc.accountName,
                iconResId = acc.iconResId,
                iconName = acc.iconName,
                isCreditCard = acc.isCreditCard
            )
        }
    }

    VittifyPickerField(
        label = label,
        value = formattedValue,
        placeholder = if (!hasAccounts) "No available accounts" else stringResource(R.string.select_account),
        leadingIcon = if (accountIconSpec == null) Iconax.Wallet3 else null,
        leadingContent = accountIconSpec?.let { spec ->
            {
                VittifyCategoryBadge(
                    iconSpec = spec,
                    tone = if (account?.isCreditCard == true) VittifyBadgeTone.ORANGE else VittifyBadgeTone.BLUE,
                    badgeShape = VittifyBadgeShape.Squircle,
                    badgeSize = sizes.avatarSm,
                    iconSize = sizes.iconMd
                )
            }
        },
        isRequired = isRequired,
        enabled = hasAccounts,
        errorText = errorText,
        onClick = onClick
    )
}

private fun TransactionType.typeIcon(): ImageVector = when (this) {
    TransactionType.INCOME -> Icons.AutoMirrored.Rounded.TrendingUp
    TransactionType.EXPENSE -> Icons.AutoMirrored.Rounded.TrendingDown
    TransactionType.CREDIT -> Icons.Rounded.CreditCard
    TransactionType.TRANSFER -> Icons.Rounded.SwapHoriz
    TransactionType.INVESTMENT -> Icons.AutoMirrored.Rounded.ShowChart
    TransactionType.BALANCE_UPDATE,
    TransactionType.INITIAL_BALANCE -> Icons.AutoMirrored.Rounded.TrendingDown
}
