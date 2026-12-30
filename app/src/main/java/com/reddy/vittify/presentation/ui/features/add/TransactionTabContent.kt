package com.reddy.vittify.presentation.ui.features.add

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.effects.rememberOverscrollFlingBehavior
import com.reddy.vittify.presentation.ui.components.CategorySelectionSheet
import com.reddy.vittify.presentation.ui.components.financial.resolveCategoryIconSpec
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDatePickerDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifyNumberPadSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifyTimePickerDialog
import com.reddy.vittify.presentation.ui.features.transactions.form.TransactionFormActions
import com.reddy.vittify.presentation.ui.features.transactions.form.TransactionFormContent
import com.reddy.vittify.presentation.ui.features.transactions.form.TransactionFormModel
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionTabContent(
    viewModel: AddViewModel,
    onSave: () -> Unit,
    onScanReceipt: () -> Unit = {},
    isTransitioning: Boolean = false
) {
    val spacing = VittifyTheme.spacing
    val context = LocalContext.current

    val uiState by viewModel.transactionUiState.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val transactionCategories by viewModel.transactionCategories.collectAsStateWithLifecycle()
    val allSubcategories by viewModel.allSubcategories.collectAsStateWithLifecycle(initialValue = emptyMap())
    val recentSubcategories by viewModel.recentSubcategories.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val transactionAttachments by viewModel.transactionAttachments.collectAsStateWithLifecycle()
    val isAiEnabled by viewModel.isAiEnabled.collectAsStateWithLifecycle()
    val allTags by viewModel.allTags.collectAsStateWithLifecycle()

    if (uiState.isInitializing) {
        AddFormSkeleton()
        return
    }

    val selectedCategoryObj = remember(uiState.category, categories) {
        categories.find { it.name == uiState.category }
    }
    val categoryIconSpec = remember(selectedCategoryObj, context) {
        selectedCategoryObj?.let { cat ->
            resolveCategoryIconSpec(
                context = context,
                iconName = cat.iconName,
                iconResId = cat.iconResId,
                fallbackVector = Icons.Rounded.Category
            )
        }
    }

    var showNumberPad by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }
    var showTargetAccountSheet by remember { mutableStateOf(false) }
    var showCategorySheet by remember { mutableStateOf(false) }
    var editingItemCategoryIndex by remember { mutableStateOf<Int?>(null) }
    var targetCategoryForSubcategory by remember { mutableStateOf<CategoryEntity?>(null) }

    val scrollState = rememberScrollState()
    val isTransfer = uiState.transactionType == TransactionType.TRANSFER
    val amountTone = remember(uiState.transactionType) {
        FinancialTone.fromTransactionType(uiState.transactionType)
    }

    val formModel = remember(
        uiState,
        categoryIconSpec,
        transactionCategories,
        allSubcategories,
        allTags,
        transactionAttachments,
        isAiEnabled,
        accounts.size
    ) {
        TransactionFormModel(
            amountText = uiState.amount,
            amountError = uiState.amountError,
            currencyCode = uiState.currency,
            transactionType = uiState.transactionType,
            dateTime = uiState.date,
            merchantName = uiState.merchant,
            merchantError = uiState.merchantError,
            merchantBadgeTone = when (uiState.transactionType) {
                TransactionType.INCOME -> VittifyBadgeTone.GREEN
                TransactionType.TRANSFER -> VittifyBadgeTone.PURPLE
                TransactionType.CREDIT -> VittifyBadgeTone.ORANGE
                TransactionType.INVESTMENT -> VittifyBadgeTone.CYAN
                else -> VittifyBadgeTone.BLUE
            },
            notes = uiState.notes,
            categoryName = uiState.category,
            subcategoryName = uiState.subcategory,
            categoryIconSpec = categoryIconSpec,
            categoryError = uiState.categoryError,
            selectedAccount = uiState.selectedAccount,
            targetAccount = uiState.targetAccount,
            hasAvailableAccounts = accounts.isNotEmpty(),
            accountError = uiState.accountError,
            targetAccountError = uiState.targetAccountError,
            transferExchangeRate = uiState.transferExchangeRate,
            transferTargetAmount = uiState.targetAmount,
            isLoadingTransferRate = uiState.isLoadingTransferRate,
            showSubscriptionLink = false,
            items = uiState.items,
            categories = transactionCategories,
            allSubcategories = allSubcategories,
            allTags = allTags,
            selectedPeopleIds = uiState.selectedPeopleIds,
            selectedEventTagIds = uiState.selectedEventTagIds,
            debtTrackingMode = uiState.debtTrackingMode,
            settleWithPersonId = uiState.settleWithPersonId,
            itemPeopleIds = uiState.itemPeopleIds,
            itemEventTagIds = uiState.itemEventTagIds,
            itemDebtModes = uiState.itemDebtModes,
            attachments = transactionAttachments,
            isAiEnabled = isAiEnabled,
            generalError = uiState.error
        )
    }

    val formActions = remember(viewModel, onScanReceipt) {
        TransactionFormActions(
            onTypeSelect = viewModel::updateTransactionType,
            onAmountClick = { showNumberPad = true },
            onScanReceiptClick = onScanReceipt,
            onMerchantChange = viewModel::updateTransactionMerchant,
            onNotesChange = viewModel::updateTransactionNotes,
            onCategoryClick = { showCategorySheet = true },
            onAccountClick = { showAccountSheet = true },
            onTargetAccountClick = { showTargetAccountSheet = true },
            onSwapAccounts = viewModel::swapTransferAccounts,
            onDateClick = { showDatePicker = true },
            onTimeClick = { showTimePicker = true },
            onPeopleChange = viewModel::updateTransactionPeople,
            onTagsChange = viewModel::updateTransactionEventTags,
            onDebtModeChange = viewModel::updateDebtTrackingMode,
            onSettleWithPersonChange = viewModel::updateSettleWithPerson,
            onQuickCreateTag = viewModel::quickCreateTag,
            onAddAttachment = viewModel::addTransactionAttachment,
            onRemoveAttachment = viewModel::removeTransactionAttachment,
            onAddSplitItem = viewModel::addTransactionItem,
            onUpdateSplitItem = viewModel::updateTransactionItem,
            onRemoveSplitItem = viewModel::removeTransactionItem,
            onSplitItemCategoryClick = { editingItemCategoryIndex = it },
            onSplitItemPeopleChange = viewModel::updateItemPeople,
            onSplitItemTagsChange = viewModel::updateItemEventTags,
            onSplitItemDebtModeChange = viewModel::updateItemDebtMode,
            onAddSubcategory = { targetCategoryForSubcategory = it }
        )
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
                .padding(horizontal = spacing.standard, vertical = spacing.compact)
        ) {
            TransactionFormContent(
                model = formModel,
                actions = formActions,
                attachmentService = viewModel.attachmentService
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
        val selectableAccounts = remember(accounts, isTransfer, uiState.targetAccount?.id) {
            if (isTransfer && uiState.targetAccount != null) {
                accounts.filter { it.id != uiState.targetAccount?.id }
            } else {
                accounts
            }
        }
        AddAccountPickerSheet(
            title = if (isTransfer) stringResource(R.string.select_source_account) else stringResource(R.string.select_account),
            accounts = selectableAccounts,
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
}
