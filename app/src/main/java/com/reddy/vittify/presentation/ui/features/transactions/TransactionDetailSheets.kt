package com.reddy.vittify.presentation.ui.features.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.database.entity.SubscriptionEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.ui.components.CategorySelectionSheet
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyCheckbox
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLoadingIndicator
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyMoneyText
import com.reddy.vittify.presentation.ui.components.financial.resolveAccountIconSpec
import com.reddy.vittify.presentation.ui.components.inputs.VittifySearchBar
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyConfirmDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDatePickerDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifyNumberPadSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionOption
import com.reddy.vittify.presentation.ui.components.overlays.VittifyTimePickerDialog
import com.reddy.vittify.presentation.ui.features.categories.EditSubcategorySheet
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.ReceiptSearch
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter
import com.reddy.vittify.utils.IconResolutionUtils
import com.reddy.vittify.utils.SubscriptionUtils
import com.reddy.vittify.utils.capitalizeFirst
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

internal sealed interface DetailOverlay {
    data object None : DetailOverlay
    data object AmountPad : DetailOverlay
    data object SubscriptionLinkSheet : DetailOverlay
    data object BillingCycleSheet : DetailOverlay
    data object CustomCycleSheet : DetailOverlay
    data object DatePicker : DetailOverlay
    data object TimePicker : DetailOverlay
    data object TypeSheet : DetailOverlay
    data object MerchantDialog : DetailOverlay
    data object CategorySheet : DetailOverlay
    data class ItemCategorySheet(val itemIndex: Int) : DetailOverlay
    data object AccountSheet : DetailOverlay
    data object TargetAccountSheet : DetailOverlay
    data class AddSubcategory(val category: CategoryEntity) : DetailOverlay
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TransactionDetailOverlaysHost(
    activeOverlay: DetailOverlay,
    onDismissOverlay: () -> Unit,
    onOpenOverlay: (DetailOverlay) -> Unit,
    onOpenAddSubcategory: (CategoryEntity) -> Unit,
    uiState: TransactionDetailUiState,
    transaction: TransactionEntity?,
    categories: List<CategoryEntity>,
    allSubcategories: Map<Long, List<SubcategoryEntity>>,
    recentSubcategories: List<Pair<CategoryEntity, SubcategoryEntity>>,
    availableAccounts: List<AccountBalanceEntity>,
    selectedAccount: AccountBalanceEntity?,
    targetAccount: AccountBalanceEntity?,
    isScanningReceipt: Boolean,
    showAiNotConfigured: Boolean,
    receiptScanError: String?,
    viewModel: TransactionDetailViewModel,
    onNavigateToAi: () -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    val context = LocalContext.current
    val activeTxn = if (uiState.isEditMode) uiState.editableTransaction else transaction

    when (activeOverlay) {
        DetailOverlay.None -> Unit

        DetailOverlay.AmountPad -> {
            val txn = uiState.editableTransaction ?: return
            VittifyNumberPadSheet(
                title = stringResource(R.string.enter_amount),
                initialValue = txn.amount.stripTrailingZeros().toPlainString(),
                currencyCode = txn.currency,
                currencySymbol = CurrencyFormatter.getCurrencySymbol(txn.currency),
                tone = FinancialTone.fromTransactionType(txn.transactionType),
                doneButtonLabel = stringResource(R.string.save),
                onDone = { newAmount ->
                    viewModel.updateAmount(newAmount)
                    onDismissOverlay()
                },
                onDismissRequest = onDismissOverlay
            )
        }

        DetailOverlay.SubscriptionLinkSheet -> {
            val spacing = VittifyTheme.spacing
            val sizes = VittifyTheme.sizes
            val linkedId = uiState.editableLinkedSubscription?.id ?: uiState.editableTransaction?.subscriptionId
            val isLinked = uiState.createNewSubscriptionFromEdit ||
                linkedId != null ||
                uiState.editableTransaction?.isRecurring == true
            val dateFormatter = remember { DateTimeFormatter.ofPattern("dd MMM yyyy") }

            VittifyModalBottomSheet(
                onDismissRequest = onDismissOverlay,
                title = stringResource(R.string.link_subscription_title),
                subtitle = stringResource(R.string.link_subscription_subtitle)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.standard)
                        .padding(bottom = spacing.standard),
                    verticalArrangement = Arrangement.spacedBy(spacing.compact)
                ) {
                    VittifyListItem(
                        position = if (isLinked) ListItemPosition.Top else ListItemPosition.Single,
                        selected = uiState.createNewSubscriptionFromEdit,
                        onClick = { onOpenOverlay(DetailOverlay.BillingCycleSheet) },
                        leading = {
                            VittifyCategoryBadge(
                                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Add),
                                tone = VittifyBadgeTone.BLUE,
                                badgeShape = VittifyBadgeShape.Squircle
                            )
                        },
                        headline = {
                            Text(
                                text = stringResource(R.string.create_subscription_from_txn),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        supporting = {
                            Text(
                                text = stringResource(R.string.create_subscription_from_txn_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    )

                    if (isLinked) {
                        VittifyListItem(
                            position = ListItemPosition.Bottom,
                            onClick = {
                                viewModel.unlinkSubscription()
                                onDismissOverlay()
                            },
                            leading = {
                                VittifyCategoryBadge(
                                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Close),
                                    tone = VittifyBadgeTone.RED,
                                    badgeShape = VittifyBadgeShape.Squircle
                                )
                            },
                            headline = {
                                Text(
                                    text = stringResource(R.string.unlink_subscription),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = VittifyTheme.colors.expense
                                )
                            }
                        )
                    }

                    if (uiState.activeSubscriptions.isEmpty()) {
                        VittifyStateView(
                            mode = VittifyStateMode.Empty,
                            title = stringResource(R.string.no_active_subscriptions_yet),
                            message = ""
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = sizes.bottomBarHeight * 4),
                            verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)
                        ) {
                            itemsIndexed(
                                items = uiState.activeSubscriptions,
                                key = { _, sub -> sub.id }
                            ) { index, sub ->
                                val isSelected = !uiState.createNewSubscriptionFromEdit && linkedId == sub.id
                                val cycleLabel = SubscriptionUtils.formatBillingCycle(sub.billingCycle)
                                val nextLabel = sub.nextPaymentDate?.format(dateFormatter)
                                val supportText = listOfNotNull(cycleLabel, nextLabel).joinToString(" • ")

                                VittifyListItem(
                                    position = ListItemPosition.from(index, uiState.activeSubscriptions.size),
                                    selected = isSelected,
                                    onClick = {
                                        viewModel.linkToExistingSubscription(sub)
                                        onDismissOverlay()
                                    },
                                    headline = {
                                        Text(
                                            text = sub.merchantName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    supporting = if (supportText.isNotEmpty()) {
                                        {
                                            Text(
                                                text = supportText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    } else null,
                                    trailing = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                                        ) {
                                            Text(
                                                text = CurrencyFormatter.formatCurrency(sub.amount, sub.currency),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        DetailOverlay.BillingCycleSheet -> {
            val spacing = VittifyTheme.spacing
            val customLabel = stringResource(R.string.custom_recurring)
            val cycles = listOf(
                stringResource(R.string.weekly_recurring),
                stringResource(R.string.monthly_recurring),
                stringResource(R.string.quarterly_recurring),
                stringResource(R.string.semi_annual_recurring),
                stringResource(R.string.annual_recurring),
                customLabel
            )
            VittifyModalBottomSheet(
                onDismissRequest = onDismissOverlay,
                title = stringResource(R.string.billing_cycle),
                subtitle = stringResource(R.string.create_subscription_from_txn)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.standard)
                        .padding(bottom = spacing.standard),
                    verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)
                ) {
                    cycles.forEachIndexed { index, cycle ->
                        val isSelected = uiState.createNewSubscriptionFromEdit &&
                            uiState.editableTransaction?.billingCycle == cycle
                        VittifyListItem(
                            position = ListItemPosition.from(index, cycles.size),
                            selected = isSelected,
                            onClick = {
                                if (cycle == customLabel) {
                                    onOpenOverlay(DetailOverlay.CustomCycleSheet)
                                } else {
                                    viewModel.markCreateNewSubscriptionFromEdit(cycle)
                                    onDismissOverlay()
                                }
                            },
                            headline = {
                                Text(
                                    text = cycle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        )
                    }
                }
            }
        }

        DetailOverlay.CustomCycleSheet -> {
            val spacing = VittifyTheme.spacing
            val units = remember { listOf("day", "week", "month", "year") }
            var countText by remember(uiState.customCycleCount) {
                mutableStateOf(uiState.customCycleCount.coerceIn(1, 365).toString())
            }
            var selectedUnit by remember(uiState.customCycleUnit) {
                mutableStateOf(uiState.customCycleUnit.ifBlank { "month" })
            }
            val parsedCount = countText.toIntOrNull()?.takeIf { it in 1..365 }

            VittifyModalBottomSheet(
                onDismissRequest = onDismissOverlay,
                title = stringResource(R.string.custom_recurring),
                subtitle = stringResource(R.string.repeat_every)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.standard)
                        .padding(bottom = spacing.standard),
                    verticalArrangement = Arrangement.spacedBy(spacing.compact)
                ) {
                    VittifyTextField(
                        value = countText,
                        onValueChange = { raw ->
                            countText = raw.filter { it.isDigit() }.take(3)
                        },
                        placeholder = "1",
                        label = stringResource(R.string.repeat_every),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        units.forEach { unit ->
                            VittifyChip(
                                label = unit.capitalizeFirst(),
                                variant = VittifyChipVariant.Filter,
                                selected = selectedUnit == unit,
                                compact = true,
                                onClick = { selectedUnit = unit }
                            )
                        }
                    }
                    VittifyButton(
                        text = stringResource(R.string.apply),
                        variant = VittifyButtonVariant.Primary,
                        state = if (parsedCount != null) VittifyButtonState.Default else VittifyButtonState.Disabled,
                        onClick = {
                            if (parsedCount != null) {
                                viewModel.markCreateNewSubscriptionCustom(parsedCount, selectedUnit)
                                onDismissOverlay()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        DetailOverlay.DatePicker -> {
            val txn = activeTxn ?: return
            val initialMillis = remember(txn.dateTime) {
                txn.dateTime.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            }
            val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
            VittifyDatePickerDialog(
                state = datePickerState,
                confirmLabel = stringResource(R.string.apply),
                dismissLabel = stringResource(R.string.cancel),
                onConfirm = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val pickedDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        if (uiState.isEditMode) {
                            viewModel.updateDateTime(pickedDate.atTime(txn.dateTime.toLocalTime()))
                        } else {
                            viewModel.quickUpdateDate(pickedDate)
                        }
                    }
                    onDismissOverlay()
                },
                onDismiss = onDismissOverlay
            )
        }

        DetailOverlay.TimePicker -> {
            val txn = activeTxn ?: return
            val timePickerState = rememberTimePickerState(
                initialHour = txn.dateTime.hour,
                initialMinute = txn.dateTime.minute,
                is24Hour = false
            )
            VittifyTimePickerDialog(
                state = timePickerState,
                confirmLabel = stringResource(R.string.apply),
                dismissLabel = stringResource(R.string.cancel),
                onConfirm = {
                    if (uiState.isEditMode) {
                        viewModel.updateDateTime(
                            txn.dateTime.toLocalDate().atTime(timePickerState.hour, timePickerState.minute)
                        )
                    } else {
                        viewModel.quickUpdateTime(timePickerState.hour, timePickerState.minute)
                    }
                    onDismissOverlay()
                },
                onDismiss = onDismissOverlay
            )
        }

        DetailOverlay.TypeSheet -> {
            val txn = transaction ?: return
            val editableTypes = remember {
                listOf(
                    TransactionType.EXPENSE,
                    TransactionType.INCOME,
                    TransactionType.TRANSFER,
                    TransactionType.CREDIT,
                    TransactionType.INVESTMENT
                )
            }
            val options = editableTypes.map { type ->
                VittifySelectionOption(
                    key = type,
                    title = type.name.lowercase().capitalizeFirst()
                )
            }.toImmutableList()
            VittifySelectionBottomSheet(
                title = stringResource(R.string.type),
                options = options,
                selectedKeys = persistentSetOf(txn.transactionType),
                searchable = false,
                onSingleSelect = { selectedType ->
                    viewModel.quickUpdateType(selectedType)
                },
                onDismiss = onDismissOverlay
            )
        }

        DetailOverlay.MerchantDialog -> {
            val txn = transaction ?: return
            var editedMerchant by remember(txn.merchantName) { mutableStateOf(txn.merchantName) }
            VittifyDialog(
                title = stringResource(R.string.merchant_label),
                icon = Icons.Rounded.Edit,
                tone = VittifyDialogTone.Info,
                confirmLabel = stringResource(R.string.save),
                dismissLabel = stringResource(R.string.cancel),
                confirmEnabled = editedMerchant.isNotBlank(),
                onConfirm = {
                    viewModel.quickUpdateMerchant(editedMerchant)
                    onDismissOverlay()
                },
                onDismiss = onDismissOverlay
            ) {
                VittifyTextField(
                    value = editedMerchant,
                    onValueChange = { editedMerchant = it },
                    placeholder = stringResource(R.string.merchant_label)
                )
            }
        }

        DetailOverlay.CategorySheet -> {
            VittifyModalBottomSheet(
                onDismissRequest = onDismissOverlay,
                title = stringResource(R.string.category)
            ) {
                CategorySelectionSheet(
                    categories = categories,
                    subcategoriesMap = allSubcategories,
                    recentSubcategories = recentSubcategories,
                    onSelectionComplete = { category, subcategory ->
                        if (uiState.isEditMode) {
                            viewModel.updateCategory(category.name, subcategory?.name)
                        } else {
                            viewModel.quickUpdateCategory(category.name, subcategory?.name)
                        }
                        onDismissOverlay()
                    },
                    onDismiss = onDismissOverlay,
                    onAddSubcategory = onOpenAddSubcategory
                )
            }
        }

        is DetailOverlay.ItemCategorySheet -> {
            val idx = activeOverlay.itemIndex
            val item = uiState.editableItems.getOrNull(idx)
            VittifyModalBottomSheet(
                onDismissRequest = onDismissOverlay,
                title = stringResource(R.string.category)
            ) {
                CategorySelectionSheet(
                    categories = categories,
                    subcategoriesMap = allSubcategories,
                    recentSubcategories = recentSubcategories,
                    onSelectionComplete = { category, subcategory ->
                        if (item != null) {
                            viewModel.updateEditableItem(
                                idx,
                                item.copy(category = category.name, subcategory = subcategory?.name)
                            )
                        }
                        onDismissOverlay()
                    },
                    onDismiss = onDismissOverlay,
                    onAddSubcategory = onOpenAddSubcategory
                )
            }
        }

        DetailOverlay.AccountSheet -> {
            val activeTxn = if (uiState.isEditMode) uiState.editableTransaction else transaction
            val excludedTargetId = if (activeTxn?.transactionType == TransactionType.TRANSFER) targetAccount?.id else null
            val selectableAccounts = remember(availableAccounts, excludedTargetId) {
                if (excludedTargetId == null) availableAccounts else availableAccounts.filter { it.id != excludedTargetId }
            }
            val options = remember(selectableAccounts, context) {
                selectableAccounts.map { account ->
                    VittifySelectionOption(
                        key = account.id,
                        title = account.bankName,
                        subtitle = "••${account.accountLast4}",
                        trailingText = CurrencyFormatter.formatCurrency(account.balance, account.currency),
                        iconSpec = resolveAccountIconSpec(
                            context,
                            account.bankName,
                            account.accountName,
                            account.iconResId,
                            account.iconName,
                            account.isCreditCard
                        )
                    )
                }.toImmutableList()
            }
            VittifySelectionBottomSheet(
                title = stringResource(R.string.select_account),
                options = options,
                selectedKeys = selectedAccount?.let { persistentSetOf(it.id) } ?: persistentSetOf(),
                searchable = options.size > 6,
                onSingleSelect = { accountId ->
                    val picked = selectableAccounts.find { it.id == accountId }
                    if (uiState.isEditMode) {
                        viewModel.updateTransactionAccount(picked)
                    } else {
                        viewModel.quickUpdateAccount(picked)
                    }
                },
                onDismiss = onDismissOverlay
            )
        }

        DetailOverlay.TargetAccountSheet -> {
            val excludedSourceId = selectedAccount?.id
            val selectableAccounts = remember(availableAccounts, excludedSourceId) {
                if (excludedSourceId == null) availableAccounts else availableAccounts.filter { it.id != excludedSourceId }
            }
            val options = remember(selectableAccounts, context) {
                selectableAccounts.map { account ->
                    VittifySelectionOption(
                        key = account.id,
                        title = account.bankName,
                        subtitle = "••${account.accountLast4}",
                        trailingText = CurrencyFormatter.formatCurrency(account.balance, account.currency),
                        iconSpec = resolveAccountIconSpec(
                            context,
                            account.bankName,
                            account.accountName,
                            account.iconResId,
                            account.iconName,
                            account.isCreditCard
                        )
                    )
                }.toImmutableList()
            }
            VittifySelectionBottomSheet(
                title = stringResource(R.string.select_target_account),
                options = options,
                selectedKeys = targetAccount?.let { persistentSetOf(it.id) } ?: persistentSetOf(),
                searchable = options.size > 6,
                onSingleSelect = { accountId ->
                    val picked = selectableAccounts.find { it.id == accountId }
                    if (uiState.isEditMode) {
                        viewModel.updateTransactionTargetAccount(picked)
                    } else {
                        viewModel.quickUpdateTargetAccount(picked)
                    }
                },
                onDismiss = onDismissOverlay
            )
        }

        is DetailOverlay.AddSubcategory -> {
            val cat = activeOverlay.category
            val iconRes = remember(cat, context) {
                if (cat.iconName.isNotEmpty()) {
                    IconResolutionUtils.nameToResId(context, cat.iconName).takeIf { it != 0 } ?: cat.iconResId
                } else {
                    cat.iconResId
                }.takeIf { it != 0 } ?: R.drawable.type_food_dining
            }
            VittifyModalBottomSheet(
                onDismissRequest = onDismissOverlay,
                title = stringResource(R.string.subcategory)
            ) {
                EditSubcategorySheet(
                    subcategory = null,
                    categoryColor = cat.color,
                    categoryIconResId = iconRes,
                    onDismiss = onDismissOverlay,
                    onSave = { name, iconResId, iconName, color ->
                        viewModel.saveSubcategory(cat.id, name, iconResId, iconName, color)
                        onDismissOverlay()
                    }
                )
            }
        }
    }

    if (uiState.showMatchPreviewSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        VittifyModalBottomSheet(
            onDismissRequest = viewModel::hideMatchPreviewSheet,
            sheetState = sheetState,
            title = stringResource(R.string.matches_preview),
            subtitle = stringResource(
                R.string.matches_selected_format,
                uiState.selectedMatchIds.size,
                uiState.matchedRows.size
            ),
            footerContent = {
                val categoryName = uiState.editableTransaction?.category ?: ""
                VittifyButton(
                    text = stringResource(
                        R.string.apply_to_transactions_format,
                        categoryName,
                        uiState.selectedMatchIds.size
                    ),
                    onClick = {
                        val count = uiState.selectedMatchIds.size
                        viewModel.applyToSelectedMatches()
                        onShowSnackbar(context.getString(R.string.updated_transactions_format, count))
                    },
                    variant = VittifyButtonVariant.Primary,
                    state = if (uiState.selectedMatchIds.isNotEmpty()) {
                        com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState.Default
                    } else {
                        com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState.Disabled
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        ) {
            MatchPreviewSheetContent(
                matchedRows = uiState.matchedRows,
                selectedMatchIds = uiState.selectedMatchIds,
                searchQuery = uiState.matchSearchQuery,
                searchRows = uiState.matchSearchRows,
                onSearchQueryChange = viewModel::updateMatchSearchQuery,
                onAddSearchResult = viewModel::addTransactionToMatchList,
                onToggleSelection = viewModel::toggleMatchSelection,
                onSelectAll = viewModel::selectAllMatches,
                onDeselectAll = viewModel::deselectAllMatches
            )
        }
    }

    if (uiState.showDeleteDialog) {
        VittifyConfirmDialog(
            title = stringResource(R.string.delete_transaction_title),
            message = stringResource(R.string.delete_transaction_confirm),
            confirmLabel = stringResource(R.string.delete),
            dismissLabel = stringResource(R.string.cancel),
            tone = VittifyDialogTone.Destructive,
            isLoading = uiState.isDeleting,
            onConfirm = viewModel::deleteTransaction,
            onDismiss = viewModel::hideDeleteDialog
        )
    }

    if (isScanningReceipt) {
        VittifyDialog(
            title = stringResource(R.string.analyzing_receipt_title),
            message = stringResource(R.string.analyzing_receipt_desc),
            icon = Iconax.ReceiptSearch,
            tone = VittifyDialogTone.Info,
            onDismiss = {}
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                VittifyLoadingIndicator()
            }
        }
    }

    if (showAiNotConfigured) {
        VittifyDialog(
            title = stringResource(R.string.ai_not_configured_title),
            message = stringResource(R.string.ai_not_configured_receipt_desc),
            icon = Icons.Rounded.Settings,
            tone = VittifyDialogTone.Info,
            confirmLabel = stringResource(R.string.open_ai_settings),
            dismissLabel = stringResource(R.string.cancel),
            onConfirm = {
                viewModel.dismissAiNotConfiguredDialog()
                onNavigateToAi()
            },
            onDismiss = viewModel::dismissAiNotConfiguredDialog
        )
    }

    if (!receiptScanError.isNullOrBlank()) {
        VittifyDialog(
            title = stringResource(R.string.receipt_scan_failed_title),
            message = receiptScanError,
            icon = Icons.Rounded.ErrorOutline,
            tone = VittifyDialogTone.Warning,
            confirmLabel = stringResource(R.string.ok),
            dismissLabel = stringResource(R.string.cancel),
            onConfirm = viewModel::clearReceiptScanError,
            onDismiss = viewModel::clearReceiptScanError
        )
    }
}

@Composable
private fun MatchPreviewSheetContent(
    matchedRows: ImmutableList<MatchPreviewRowUiModel>,
    selectedMatchIds: Set<Long>,
    searchQuery: String,
    searchRows: ImmutableList<MatchPreviewRowUiModel>,
    onSearchQueryChange: (String) -> Unit,
    onAddSearchResult: (TransactionEntity) -> Unit,
    onToggleSelection: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val allSelected = matchedRows.isNotEmpty() && selectedMatchIds.size == matchedRows.size

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.standard),
        verticalArrangement = Arrangement.spacedBy(spacing.compact)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VittifyChip(
                label = if (allSelected) stringResource(R.string.deselect_all) else stringResource(R.string.select_all),
                variant = VittifyChipVariant.Action,
                selected = allSelected,
                compact = true,
                onClick = { if (allSelected) onDeselectAll() else onSelectAll() }
            )
            Text(
                text = "${selectedMatchIds.size}/${matchedRows.size}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
        }

        VittifySearchBar(
            query = searchQuery,
            onQueryChange = onSearchQueryChange,
            placeholder = stringResource(R.string.search_transactions_to_add),
            isCompact = true
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = sizes.bottomBarHeight * 5),
            contentPadding = PaddingValues(bottom = spacing.standard),
            verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)
        ) {
            if (searchQuery.isNotBlank()) {
                if (searchRows.isEmpty()) {
                    item(key = "no_search_results", contentType = "state") {
                        VittifyStateView(
                            mode = VittifyStateMode.Empty,
                            title = stringResource(R.string.no_additional_transactions_found),
                            message = ""
                        )
                    }
                } else {
                    itemsIndexed(
                        items = searchRows,
                        key = { _, item -> "search_${item.transaction.id}" },
                        contentType = { _, _ -> "match_search_row" }
                    ) { index, row ->
                        VittifyListItem(
                            position = ListItemPosition.from(index, searchRows.size),
                            onClick = { onAddSearchResult(row.transaction) },
                            headline = {
                                Text(
                                    text = row.transaction.merchantName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            supporting = {
                                Text(
                                    text = row.formattedDate,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            trailing = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                                ) {
                                    VittifyMoneyText(
                                        money = row.money,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    VittifyIconButton(
                                        icon = Icons.Rounded.Add,
                                        contentDescription = stringResource(R.string.add_transaction_cd),
                                        variant = VittifyIconButtonVariant.Tonal,
                                        compactWidth = true,
                                        onClick = { onAddSearchResult(row.transaction) }
                                    )
                                }
                            }
                        )
                    }
                }
            } else if (matchedRows.isEmpty()) {
                item(key = "no_matches", contentType = "state") {
                    VittifyStateView(
                        mode = VittifyStateMode.Empty,
                        title = stringResource(R.string.no_matching_transactions_found),
                        message = ""
                    )
                }
            } else {
                itemsIndexed(
                    items = matchedRows,
                    key = { _, item -> "match_${item.transaction.id}" },
                    contentType = { _, _ -> "match_row" }
                ) { index, row ->
                    val isSelected = row.transaction.id in selectedMatchIds
                    VittifyListItem(
                        position = ListItemPosition.from(index, matchedRows.size),
                        selected = isSelected,
                        onClick = { onToggleSelection(row.transaction.id) },
                        leading = {
                            VittifyCheckbox(
                                checked = isSelected,
                                onCheckedChange = { onToggleSelection(row.transaction.id) }
                            )
                        },
                        headline = {
                            Text(
                                text = row.transaction.merchantName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        supporting = {
                            Text(
                                text = "${row.transaction.category} • ${row.formattedDate}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        trailing = {
                            VittifyMoneyText(
                                money = row.money,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    )
                }
            }
        }
    }
}
