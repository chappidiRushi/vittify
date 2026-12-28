package com.reddy.vittify.presentation.ui.features.add

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.effects.rememberOverscrollFlingBehavior
import com.reddy.vittify.presentation.ui.components.AttachmentSection
import com.reddy.vittify.presentation.ui.components.CategorySelectionSheet
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.inputs.vittifyRequiredLabel
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDatePickerDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifyNumberPadSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifyTimePickerDialog
import com.reddy.vittify.presentation.ui.icons.DocumentText2
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.ReceiptSearch
import com.reddy.vittify.presentation.ui.icons.Shop
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter
import java.math.BigDecimal
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionTabContent(
    viewModel: AddViewModel,
    onSave: () -> Unit,
    onScanReceipt: () -> Unit = {},
    isTransitioning: Boolean = false
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val semanticColors = VittifyTheme.colors
    val focusManager = LocalFocusManager.current

    val uiState by viewModel.transactionUiState.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val transactionCategories by viewModel.transactionCategories.collectAsStateWithLifecycle()
    val transactionSubcategories by viewModel.transactionSubcategories.collectAsStateWithLifecycle()
    val allSubcategories by viewModel.allSubcategories.collectAsStateWithLifecycle(initialValue = emptyMap())
    val recentSubcategories by viewModel.recentSubcategories.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val transactionAttachments by viewModel.transactionAttachments.collectAsStateWithLifecycle()
    val isAiEnabled by viewModel.isAiEnabled.collectAsStateWithLifecycle()
    val allTags by viewModel.allTags.collectAsStateWithLifecycle()
    val peopleOptions = remember(allTags) { allTags.filter { it.type == com.reddy.vittify.data.database.entity.TagType.PERSON } }
    val eventTagOptions = remember(allTags) { allTags.filter { it.type == com.reddy.vittify.data.database.entity.TagType.TAG } }

    if (uiState.isInitializing) {
        AddFormSkeleton()
        return
    }

    val selectedCategoryObj = remember(uiState.category, categories) {
        categories.find { it.name == uiState.category }
    }
    val selectedSubcategoryObj = remember(uiState.subcategory, transactionSubcategories) {
        transactionSubcategories.find { it.name == uiState.subcategory }
    }
    val transactionTypes = remember {
        TransactionType.entries.filter { !it.isBalanceMarker() }
    }

    var showNumberPad by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }
    var showTargetAccountSheet by remember { mutableStateOf(false) }
    var showCategorySheet by remember { mutableStateOf(false) }
    var editingItemCategoryIndex by remember { mutableStateOf<Int?>(null) }
    var targetCategoryForSubcategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var showPeopleSheet by remember { mutableStateOf(false) }
    var showTagsSheet by remember { mutableStateOf(false) }
    var editingItemPeopleIndex by remember { mutableStateOf<Int?>(null) }
    var editingItemTagsIndex by remember { mutableStateOf<Int?>(null) }

    val scrollState = rememberScrollState()
    val isTransfer = uiState.transactionType == TransactionType.TRANSFER
    val amountTone = remember(uiState.transactionType) {
        FinancialTone.fromTransactionType(uiState.transactionType)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(
                    state = scrollState,
                    flingBehavior = rememberOverscrollFlingBehavior { scrollState },
                    enabled = !isTransitioning
                )
                .padding(horizontal = spacing.standard, vertical = spacing.compact),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            uiState.error?.let { errorMsg ->
                VittifyInlineBanner(
                    message = errorMsg,
                    tone = VittifyBannerTone.Error
                )
            }

            if (isAiEnabled) {
                VittifyPlatter(
                    shape = shapes.input,
                    containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainerLow),
                    contentPadding = PaddingValues(spacing.none)
                ) {
                    VittifyListItem(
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
                        },
                        leading = {
                            VittifyCategoryBadge(
                                iconSpec = VittifyIconSpec.Vector(Iconax.ReceiptSearch),
                                tone = VittifyBadgeTone.BLUE,
                                badgeShape = VittifyBadgeShape.Circle,
                                badgeSize = sizes.avatarSm,
                                iconSize = sizes.iconMd
                            )
                        },
                        trailing = {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(sizes.iconMd)
                            )
                        },
                        onClick = onScanReceipt
                    )
                }
            }

            AddHeroAmountCard(
                amount = uiState.amount,
                currencyCode = uiState.currency,
                tone = amountTone,
                label = stringResource(R.string.enter_amount),
                enabled = uiState.items.isEmpty(),
                isRequired = true,
                errorText = uiState.amountError,
                onClick = { showNumberPad = true }
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                Text(
                    text = vittifyRequiredLabel(
                        label = stringResource(R.string.transaction_type_required),
                        isRequired = true
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = spacing.micro)
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                    verticalArrangement = Arrangement.spacedBy(spacing.micro)
                ) {
                    transactionTypes.forEach { type ->
                        val typeAccent = when (type) {
                            TransactionType.INCOME -> semanticColors.income
                            TransactionType.EXPENSE -> semanticColors.expense
                            TransactionType.CREDIT -> semanticColors.credit
                            TransactionType.TRANSFER -> semanticColors.transfer
                            TransactionType.INVESTMENT -> semanticColors.investment
                            TransactionType.BALANCE_UPDATE,
                            TransactionType.INITIAL_BALANCE -> null
                        }
                        VittifyChip(
                            label = stringResource(type.labelRes),
                            variant = VittifyChipVariant.Filter,
                            selected = uiState.transactionType == type,
                            leadingIcon = type.typeIcon(),
                            accentColor = typeAccent,
                            onClick = { viewModel.updateTransactionType(type) }
                        )
                    }
                }
            }

            AddDateTimePickerRow(
                date = uiState.date.toLocalDate(),
                time = uiState.date.toLocalTime(),
                onDateClick = { showDatePicker = true },
                onTimeClick = { showTimePicker = true }
            )

            if (isTransfer) {
                AddAccountPickerField(
                    label = stringResource(R.string.select_source_account),
                    accounts = accounts,
                    selectedAccount = uiState.selectedAccount,
                    onAccountSelected = viewModel::updateTransactionAccount,
                    onOpenSheet = { showAccountSheet = true },
                    isRequired = true
                )

                AddAccountPickerField(
                    label = stringResource(R.string.select_target_account),
                    accounts = accounts.filter { it.id != uiState.selectedAccount?.id },
                    selectedAccount = uiState.targetAccount,
                    onAccountSelected = viewModel::updateTransactionTargetAccount,
                    onOpenSheet = { showTargetAccountSheet = true },
                    isRequired = true
                )

                AnimatedVisibility(
                    visible = uiState.selectedAccount != null && uiState.targetAccount != null,
                    enter = if (motion.reducedMotion) fadeIn() else fadeIn() + expandVertically(),
                    exit = if (motion.reducedMotion) fadeOut() else fadeOut() + shrinkVertically()
                ) {
                    val sourceAcc = uiState.selectedAccount
                    val targetAcc = uiState.targetAccount
                    if (sourceAcc != null && targetAcc != null) {
                        val fromAmt = uiState.amount.toBigDecimalOrNull() ?: BigDecimal.ZERO
                        val toAmt = uiState.targetAmount ?: fromAmt
                        TransferCurrencyBreakdownCard(
                            fromAccountName = "${sourceAcc.bankName} (•••• ${sourceAcc.accountLast4})",
                            fromCurrency = sourceAcc.currency,
                            fromAmount = fromAmt,
                            toAccountName = "${targetAcc.bankName} (•••• ${targetAcc.accountLast4})",
                            toCurrency = targetAcc.currency,
                            toAmount = toAmt,
                            exchangeRate = uiState.transferExchangeRate,
                            isLoadingRate = uiState.isLoadingTransferRate
                        )
                    }
                }
            } else {
                AddAccountPickerField(
                    label = stringResource(R.string.select_account),
                    accounts = accounts,
                    selectedAccount = uiState.selectedAccount,
                    onAccountSelected = viewModel::updateTransactionAccount,
                    onOpenSheet = { showAccountSheet = true }
                )
            }

            AddCategoryAndSubcategoryFields(
                categoryName = uiState.category,
                subcategoryName = uiState.subcategory,
                selectedCategory = selectedCategoryObj,
                selectedSubcategory = selectedSubcategoryObj,
                isSplit = uiState.items.size > 1,
                categoryError = uiState.categoryError,
                onOpenCategorySheet = { showCategorySheet = true }
            )

            if (uiState.items.isEmpty()) {
                com.reddy.vittify.presentation.ui.features.tags.TagFieldPickerRow(
                    type = com.reddy.vittify.data.database.entity.TagType.PERSON,
                    allTags = peopleOptions,
                    selectedIds = uiState.selectedPeopleIds,
                    onClick = { showPeopleSheet = true }
                )

                com.reddy.vittify.presentation.ui.features.tags.TagFieldPickerRow(
                    type = com.reddy.vittify.data.database.entity.TagType.TAG,
                    allTags = eventTagOptions,
                    selectedIds = uiState.selectedEventTagIds,
                    onClick = { showTagsSheet = true }
                )

                if (uiState.selectedPeopleIds.isNotEmpty()) {
                    com.reddy.vittify.presentation.ui.features.tags.DebtTrackingModePicker(
                        selectedMode = uiState.debtTrackingMode,
                        onModeChange = viewModel::updateDebtTrackingMode
                    )
                    if (uiState.selectedPeopleIds.size == 1 && uiState.debtTrackingMode == com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode.NONE) {
                        val onlyPersonId = uiState.selectedPeopleIds.first()
                        val onlyPersonName = peopleOptions.find { it.id == onlyPersonId }?.name ?: "them"
                        val isSettlement = uiState.settleWithPersonId == onlyPersonId
                        val settleLabel = if (uiState.transactionType == TransactionType.INCOME) {
                            "Mark as repayment from $onlyPersonName"
                        } else {
                            "Mark as repayment to $onlyPersonName"
                        }
                        VittifyChip(
                            label = settleLabel,
                            variant = VittifyChipVariant.Filter,
                            selected = isSettlement,
                            onClick = {
                                viewModel.updateSettleWithPerson(if (isSettlement) null else onlyPersonId)
                            }
                        )
                    }
                }
            }

            VittifyTextField(
                value = uiState.merchant,
                onValueChange = viewModel::updateTransactionMerchant,
                label = stringResource(R.string.merchant_lbl),
                placeholder = stringResource(R.string.merchant_lbl),
                leadingIcon = Iconax.Shop,
                isRequired = true,
                errorText = uiState.merchantError,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )

            VittifyTextField(
                value = uiState.notes,
                onValueChange = viewModel::updateTransactionNotes,
                label = stringResource(R.string.notes_optional),
                placeholder = stringResource(R.string.notes_placeholder),
                leadingIcon = Iconax.DocumentText2,
                singleLine = false,
                maxLines = 3,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
            )

            AttachmentSection(
                attachments = transactionAttachments,
                attachmentService = viewModel.attachmentService,
                onAddAttachment = viewModel::addTransactionAttachment,
                onRemoveAttachment = viewModel::removeTransactionAttachment,
                isEditable = true
            )

            AddSplitItemsSection(
                items = uiState.items,
                onAddItem = viewModel::addTransactionItem,
                onUpdateItem = viewModel::updateTransactionItem,
                onRemoveItem = viewModel::removeTransactionItem,
                categories = transactionCategories,
                subcategoriesMap = allSubcategories,
                onAddSubcategory = { targetCategoryForSubcategory = it },
                onEditItemCategory = { editingItemCategoryIndex = it },
                allTags = allTags,
                itemPeopleIds = uiState.itemPeopleIds,
                itemEventTagIds = uiState.itemEventTagIds,
                itemDebtModes = uiState.itemDebtModes,
                onPickItemPeople = { editingItemPeopleIndex = it },
                onPickItemTags = { editingItemTagsIndex = it },
                onItemDebtModeChange = viewModel::updateItemDebtMode
            )
        }

        AddStickySaveBar(
            isValid = uiState.isValid,
            isLoading = uiState.isLoading,
            onSaveClick = { viewModel.saveTransaction(onSuccess = onSave) }
        )
    }

    if (showNumberPad) {
        VittifyNumberPadSheet(
            title = stringResource(R.string.enter_amount),
            initialValue = uiState.amount.ifBlank { "0" },
            currencyCode = uiState.currency,
            currencySymbol = CurrencyFormatter.getCurrencySymbol(uiState.currency),
            tone = amountTone,
            doneButtonLabel = stringResource(R.string.confirm),
            onDone = { newAmount ->
                viewModel.updateTransactionAmount(newAmount)
                showNumberPad = false
            },
            onDismissRequest = { showNumberPad = false }
        )
    }

    if (showAccountSheet) {
        AddAccountPickerSheet(
            title = if (isTransfer) stringResource(R.string.select_source_account) else stringResource(R.string.select_account),
            accounts = accounts,
            selectedAccount = uiState.selectedAccount,
            onAccountSelected = { account ->
                viewModel.updateTransactionAccount(account)
                showAccountSheet = false
            },
            onDismiss = { showAccountSheet = false }
        )
    }

    if (showTargetAccountSheet) {
        AddAccountPickerSheet(
            title = stringResource(R.string.select_target_account),
            accounts = accounts.filter { it.id != uiState.selectedAccount?.id },
            selectedAccount = uiState.targetAccount,
            onAccountSelected = { account ->
                viewModel.updateTransactionTargetAccount(account)
                showTargetAccountSheet = false
            },
            onDismiss = { showTargetAccountSheet = false }
        )
    }

    AddCategoryAndSubcategoryModals(
        showCategorySheet = showCategorySheet,
        onDismissCategorySheet = { showCategorySheet = false },
        categories = transactionCategories,
        subcategoriesMap = allSubcategories,
        recentSubcategories = recentSubcategories,
        onSelectionComplete = { category, subcategory ->
            viewModel.updateTransactionCategory(category.name, subcategory?.name)
        },
        targetCategoryForSubcategory = targetCategoryForSubcategory,
        onOpenAddSubcategory = { targetCategoryForSubcategory = it },
        onDismissAddSubcategory = { targetCategoryForSubcategory = null },
        onSaveSubcategory = viewModel::saveSubcategory
    )

    editingItemCategoryIndex?.let { itemIndex ->
        val existingItem = uiState.items.getOrNull(itemIndex)
        if (existingItem != null) {
            VittifyModalBottomSheet(
                onDismissRequest = { editingItemCategoryIndex = null },
                title = stringResource(R.string.category_label)
            ) {
                CategorySelectionSheet(
                    categories = transactionCategories,
                    subcategoriesMap = allSubcategories,
                    recentSubcategories = recentSubcategories,
                    onSelectionComplete = { category, subcategory ->
                        viewModel.updateTransactionItem(
                            itemIndex,
                            existingItem.copy(
                                category = category.name,
                                subcategory = subcategory?.name
                            )
                        )
                        editingItemCategoryIndex = null
                    },
                    onDismiss = { editingItemCategoryIndex = null },
                    onAddSubcategory = { targetCategoryForSubcategory = it }
                )
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = uiState.date
                .toLocalDate()
                .atStartOfDay()
                .toInstant(ZoneOffset.UTC)
                .toEpochMilli()
        )
        VittifyDatePickerDialog(
            state = datePickerState,
            confirmLabel = stringResource(R.string.confirm),
            dismissLabel = stringResource(R.string.cancel),
            onDismiss = { showDatePicker = false },
            onConfirm = {
                datePickerState.selectedDateMillis?.let(viewModel::updateTransactionDate)
                showDatePicker = false
            }
        )
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = uiState.date.hour,
            initialMinute = uiState.date.minute
        )
        VittifyTimePickerDialog(
            state = timePickerState,
            confirmLabel = stringResource(R.string.confirm),
            dismissLabel = stringResource(R.string.cancel),
            onDismiss = { showTimePicker = false },
            onConfirm = {
                viewModel.updateTransactionTime(timePickerState.hour, timePickerState.minute)
                showTimePicker = false
            }
        )
    }

    if (showPeopleSheet) {
        com.reddy.vittify.presentation.ui.features.tags.TagMultiSelectBottomSheet(
            type = com.reddy.vittify.data.database.entity.TagType.PERSON,
            options = peopleOptions,
            selectedIds = uiState.selectedPeopleIds,
            onApply = viewModel::updateTransactionPeople,
            onQuickCreate = { name, cb ->
                viewModel.quickCreateTag(name, com.reddy.vittify.data.database.entity.TagType.PERSON, cb)
            },
            onDismiss = { showPeopleSheet = false }
        )
    }

    if (showTagsSheet) {
        com.reddy.vittify.presentation.ui.features.tags.TagMultiSelectBottomSheet(
            type = com.reddy.vittify.data.database.entity.TagType.TAG,
            options = eventTagOptions,
            selectedIds = uiState.selectedEventTagIds,
            onApply = viewModel::updateTransactionEventTags,
            onQuickCreate = { name, cb ->
                viewModel.quickCreateTag(name, com.reddy.vittify.data.database.entity.TagType.TAG, cb)
            },
            onDismiss = { showTagsSheet = false }
        )
    }

    editingItemPeopleIndex?.let { idx ->
        com.reddy.vittify.presentation.ui.features.tags.TagMultiSelectBottomSheet(
            type = com.reddy.vittify.data.database.entity.TagType.PERSON,
            options = peopleOptions,
            selectedIds = uiState.itemPeopleIds[idx].orEmpty(),
            onApply = { viewModel.updateItemPeople(idx, it) },
            onQuickCreate = { name, cb ->
                viewModel.quickCreateTag(name, com.reddy.vittify.data.database.entity.TagType.PERSON, cb)
            },
            onDismiss = { editingItemPeopleIndex = null }
        )
    }

    editingItemTagsIndex?.let { idx ->
        com.reddy.vittify.presentation.ui.features.tags.TagMultiSelectBottomSheet(
            type = com.reddy.vittify.data.database.entity.TagType.TAG,
            options = eventTagOptions,
            selectedIds = uiState.itemEventTagIds[idx].orEmpty(),
            onApply = { viewModel.updateItemEventTags(idx, it) },
            onQuickCreate = { name, cb ->
                viewModel.quickCreateTag(name, com.reddy.vittify.data.database.entity.TagType.TAG, cb)
            },
            onDismiss = { editingItemTagsIndex = null }
        )
    }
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
