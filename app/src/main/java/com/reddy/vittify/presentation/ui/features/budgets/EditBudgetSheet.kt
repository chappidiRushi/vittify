package com.reddy.vittify.presentation.ui.features.budgets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.core.graphics.toColorInt
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.BudgetPeriod
import com.reddy.vittify.data.database.entity.BudgetTrackType
import com.reddy.vittify.data.database.entity.BudgetType
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipItem
import com.reddy.vittify.presentation.ui.components.buttons.VittifyFilterChipRow
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.financial.BudgetCardUiModel
import com.reddy.vittify.presentation.ui.components.financial.VittifyBudgetCard
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyMoneyText
import com.reddy.vittify.presentation.ui.components.financial.resolveAccountIconSpec
import com.reddy.vittify.presentation.ui.components.financial.resolveCategoryIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifySurface
import com.reddy.vittify.presentation.ui.components.inputs.VittifyColorPickerSheet
import com.reddy.vittify.presentation.ui.components.inputs.VittifyPickerField
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyConfirmDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDatePickerDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.components.overlays.VittifyNumberPadSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionOption
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter
import com.reddy.vittify.utils.titlecaseFirst
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val EDIT_BUDGET_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditBudgetSheet(
    budgetState: EditBudgetState,
    categories: List<CategoryEntity>,
    subcategoriesMap: Map<Long, List<SubcategoryEntity>> = emptyMap(),
    allAccounts: List<AccountBalanceEntity> = emptyList(),
    allTags: List<com.reddy.vittify.data.database.entity.TagEntity> = emptyList(),
    onAmountChange: (BigDecimal) -> Unit,
    onNameChange: (String) -> Unit,
    onStartDateChange: (LocalDateTime) -> Unit,
    onEndDateChange: (LocalDateTime) -> Unit,
    onPeriodTypeChange: (BudgetPeriod) -> Unit,
    onTrackTypeChange: (BudgetTrackType) -> Unit,
    onBudgetTypeChange: (BudgetType) -> Unit,
    onAccountIdsChange: (List<String>) -> Unit,
    onColorChange: (String) -> Unit,
    onAddCategoryLimit: (String, BigDecimal) -> Unit,
    onRemoveCategoryLimit: (String) -> Unit,
    onScopeModeChange: (com.reddy.vittify.data.database.entity.BudgetScopeMode) -> Unit = {},
    onNetReimbursementsChange: (Boolean) -> Unit = {},
    onScopeCategoriesChange: (List<String>) -> Unit = {},
    onScopeEventTagIdsChange: (Set<Long>) -> Unit = {},
    onScopePersonTagIdsChange: (Set<Long>) -> Unit = {},
    onQuickCreateTag: (String, com.reddy.vittify.data.database.entity.TagType, (com.reddy.vittify.data.database.entity.TagEntity) -> Unit) -> Unit = { _, _, _ -> },
    onSave: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes

    var showNumberPad by remember { mutableStateOf(false) }
    var editingCategoryLimit by remember { mutableStateOf<String?>(null) }
    var showCategorySheet by remember { mutableStateOf(false) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var pendingCategoryName by remember { mutableStateOf<String?>(null) }
    var showTypeInfoSheet by remember { mutableStateOf(false) }
    var showTrackInfoSheet by remember { mutableStateOf(false) }
    var showScopeCategoriesSheet by remember { mutableStateOf(false) }
    var showScopeTagsSheet by remember { mutableStateOf(false) }
    var showScopePeopleSheet by remember { mutableStateOf(false) }

    val peopleOptions = remember(allTags) { allTags.filter { it.type == com.reddy.vittify.data.database.entity.TagType.PERSON } }
    val eventTagOptions = remember(allTags) { allTags.filter { it.type == com.reddy.vittify.data.database.entity.TagType.TAG } }

    val fallbackColor = VittifyTheme.colors.income
    val parsedColor = remember(budgetState.color, fallbackColor) {
        runCatching { Color(budgetState.color.toColorInt()) }.getOrElse { fallbackColor }
    }
    val currencySymbol = remember(budgetState.currency) {
        CurrencyFormatter.getCurrencySymbol(budgetState.currency)
    }

    if (showStartDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = budgetState.startDate.toLocalDate().atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        VittifyDatePickerDialog(
            state = datePickerState,
            onDismiss = { showStartDatePicker = false },
            onConfirm = {
                datePickerState.selectedDateMillis?.let {
                    onStartDateChange(Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate().atStartOfDay())
                }
                showStartDatePicker = false
            }
        )
    }

    if (showEndDatePicker) {
        val minEndDateMillis = budgetState.startDate.toLocalDate()
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val initialEndMillis = budgetState.endDate.toLocalDate()
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
            .coerceAtLeast(minEndDateMillis)
        val selectableDates = remember(minEndDateMillis) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return utcTimeMillis >= minEndDateMillis
                }
            }
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialEndMillis,
            selectableDates = selectableDates
        )
        VittifyDatePickerDialog(
            state = datePickerState,
            onDismiss = { showEndDatePicker = false },
            onConfirm = {
                datePickerState.selectedDateMillis?.let {
                    onEndDateChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().atTime(java.time.LocalTime.MAX))
                }
                showEndDatePicker = false
            }
        )
    }

    if (showDeleteConfirmation) {
        VittifyConfirmDialog(
            title = stringResource(R.string.delete_budget_title),
            message = stringResource(R.string.delete_budget_confirm),
            confirmLabel = stringResource(R.string.delete),
            dismissLabel = stringResource(R.string.cancel),
            tone = VittifyDialogTone.Destructive,
            onConfirm = {
                showDeleteConfirmation = false
                onDelete?.invoke()
            },
            onDismiss = { showDeleteConfirmation = false }
        )
    }

    if (showAccountSheet) {
        val accountOptions = remember(allAccounts, context) {
            allAccounts.map { acc ->
                VittifySelectionOption(
                    key = acc.id,
                    title = acc.bankName,
                    subtitle = if (acc.isWallet) context.getString(R.string.type_wallet) else "•••• ${acc.accountLast4}",
                    trailingText = CurrencyFormatter.formatCurrency(acc.balance, acc.currency),
                    iconSpec = resolveAccountIconSpec(
                        context = context,
                        bankName = acc.bankName,
                        iconResId = acc.iconResId,
                        iconName = acc.iconName,
                        isCreditCard = acc.isCreditCard
                    ),
                    badgeTone = if (acc.isCreditCard) VittifyBadgeTone.ORANGE else VittifyBadgeTone.BLUE
                )
            }.toImmutableList()
        }
        VittifySelectionBottomSheet(
            title = stringResource(R.string.select_account),
            options = accountOptions,
            selectedKeys = budgetState.accountIds.toImmutableSet(),
            multiSelect = true,
            noneOptionLabel = stringResource(R.string.all_accounts),
            onNoneSelected = {
                onAccountIdsChange(emptyList())
                showAccountSheet = false
            },
            applyButtonLabel = stringResource(R.string.done),
            onMultiSelectApply = { selected ->
                onAccountIdsChange(selected.toList())
                showAccountSheet = false
            },
            onDismiss = { showAccountSheet = false }
        )
    }

    if (showColorPicker) {
        val colorInt = remember(budgetState.color) {
            runCatching { budgetState.color.toColorInt() }.getOrElse { 0xFF4CAF50.toInt() }
        }
        VittifyColorPickerSheet(
            initialColor = colorInt,
            onColorSelected = { chosen ->
                onColorChange(String.format("#%06X", 0xFFFFFF and chosen))
            },
            onDismissRequest = { showColorPicker = false }
        )
    }

    if (showNumberPad && editingCategoryLimit == null && pendingCategoryName == null) {
        VittifyNumberPadSheet(
            title = if (budgetState.isNewBudget) stringResource(R.string.set_budget_amount) else stringResource(R.string.update_budget_amount),
            initialValue = budgetState.amount.toPlainString(),
            currencyCode = budgetState.currency,
            currencySymbol = currencySymbol,
            onDone = { value ->
                onAmountChange(value.toBigDecimalOrNull() ?: BigDecimal.ZERO)
                showNumberPad = false
            },
            onDismissRequest = { showNumberPad = false }
        )
    }

    if (showNumberPad && (editingCategoryLimit != null || pendingCategoryName != null)) {
        val categoryName = editingCategoryLimit ?: pendingCategoryName ?: ""
        val existingLimit = budgetState.categoryLimits.find { it.categoryName == categoryName }
        VittifyNumberPadSheet(
            title = stringResource(R.string.set_limit_for_format, categoryName),
            initialValue = existingLimit?.limitAmount?.toPlainString() ?: "0",
            currencyCode = budgetState.currency,
            currencySymbol = currencySymbol,
            onDone = { value ->
                val amount = value.toBigDecimalOrNull() ?: BigDecimal.ZERO
                if (amount > BigDecimal.ZERO) {
                    onAddCategoryLimit(categoryName, amount)
                }
                showNumberPad = false
                editingCategoryLimit = null
                pendingCategoryName = null
            },
            onDismissRequest = {
                showNumberPad = false
                editingCategoryLimit = null
                pendingCategoryName = null
            }
        )
    }

    if (showCategorySheet) {
        val isSavings = budgetState.budgetType == BudgetType.SAVINGS
        val filteredCategories = remember(categories, context, isSavings) {
            categories.filter { if (isSavings) it.isIncome else !it.isIncome }.map { cat ->
                VittifySelectionOption(
                    key = cat.name,
                    title = cat.name,
                    iconSpec = resolveCategoryIconSpec(context, cat.iconName, cat.iconResId, Icons.Rounded.Category),
                    badgeTone = if (isSavings) VittifyBadgeTone.GREEN else VittifyBadgeTone.ORANGE
                )
            }.toImmutableList()
        }
        VittifySelectionBottomSheet(
            title = stringResource(R.string.category),
            options = filteredCategories,
            selectedKeys = persistentSetOf(),
            onSingleSelect = { categoryName ->
                showCategorySheet = false
                pendingCategoryName = categoryName
                showNumberPad = true
            },
            onDismiss = { showCategorySheet = false }
        )
    }

    if (showTypeInfoSheet) {
        val savingsTitle = stringResource(R.string.savings_budget)
        val savingsDesc = stringResource(R.string.savings_budget_desc)
        val expenseTitle = stringResource(R.string.expense_budget)
        val expenseDesc = stringResource(R.string.expense_budget_desc)
        VittifySelectionBottomSheet(
            title = stringResource(R.string.select_budget_type),
            options = persistentListOf(
                VittifySelectionOption(
                    key = BudgetType.SAVINGS,
                    title = savingsTitle,
                    subtitle = savingsDesc,
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Savings),
                    badgeTone = VittifyBadgeTone.GREEN
                ),
                VittifySelectionOption(
                    key = BudgetType.EXPENSE,
                    title = expenseTitle,
                    subtitle = expenseDesc,
                    iconSpec = VittifyIconSpec.Vector(Icons.AutoMirrored.Rounded.ReceiptLong),
                    badgeTone = VittifyBadgeTone.ORANGE
                )
            ),
            selectedKeys = persistentSetOf(budgetState.budgetType),
            searchable = false,
            onSingleSelect = {
                onBudgetTypeChange(it)
                showTypeInfoSheet = false
            },
            onDismiss = { showTypeInfoSheet = false }
        )
    }

    if (showTrackInfoSheet) {
        val addedTitle = stringResource(R.string.added_only)
        val addedDesc = stringResource(R.string.added_only_desc)
        val allTitle = stringResource(R.string.all_transactions)
        val allDesc = stringResource(R.string.all_transactions_desc)
        VittifySelectionBottomSheet(
            title = stringResource(R.string.select_tracking_mode),
            options = persistentListOf(
                VittifySelectionOption(
                    key = BudgetTrackType.ADDED_ONLY,
                    title = addedTitle,
                    subtitle = addedDesc,
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.FolderCopy),
                    badgeTone = VittifyBadgeTone.BLUE
                ),
                VittifySelectionOption(
                    key = BudgetTrackType.ALL_TRANSACTIONS,
                    title = allTitle,
                    subtitle = allDesc,
                    iconSpec = VittifyIconSpec.Vector(Icons.AutoMirrored.Rounded.List),
                    badgeTone = VittifyBadgeTone.PURPLE
                )
            ),
            selectedKeys = persistentSetOf(budgetState.trackType),
            searchable = false,
            onSingleSelect = {
                onTrackTypeChange(it)
                showTrackInfoSheet = false
            },
            onDismiss = { showTrackInfoSheet = false }
        )
    }

    val isSavingsBudget = budgetState.budgetType == BudgetType.SAVINGS
    val daysRemaining = remember(budgetState.startDate, budgetState.endDate) {
        val today = LocalDate.now()
        val start = budgetState.startDate.toLocalDate()
        val end = budgetState.endDate.toLocalDate()
        when {
            end.isBefore(start) -> 0L
            today.isBefore(start) -> ChronoUnit.DAYS.between(start, end) + 1L
            today.isAfter(end) -> 0L
            else -> (ChronoUnit.DAYS.between(today, end) + 1L).coerceAtLeast(0L)
        }
    }
    val previewCardModel = remember(budgetState, parsedColor, daysRemaining, isSavingsBudget) {
        val spent = budgetState.currentSpending
        val remaining = budgetState.amount - spent
        val isExceeded = spent > budgetState.amount
        val progress = if (budgetState.amount > BigDecimal.ZERO) {
            (spent.toFloat() / budgetState.amount.toFloat()).coerceIn(0f, 1f)
        } else 0f
        val spentTone = when {
            isSavingsBudget && isExceeded -> FinancialTone.INCOME
            isSavingsBudget -> FinancialTone.NEUTRAL
            isExceeded -> FinancialTone.EXPENSE
            else -> FinancialTone.NEUTRAL
        }
        val remainingTone = if (isSavingsBudget) FinancialTone.INCOME else spentTone
        BudgetCardUiModel(
            id = budgetState.budgetId ?: 0L,
            name = budgetState.name.ifBlank { budgetState.getDefaultName() },
            periodLabel = "${daysRemaining}d left",
            spent = MoneyFormatter.format(spent, budgetState.currency, spentTone),
            limit = MoneyFormatter.format(budgetState.amount, budgetState.currency),
            remaining = MoneyFormatter.format(remaining.abs(), budgetState.currency, remainingTone),
            progress = progress,
            isExceeded = isExceeded,
            accentColor = parsedColor,
            isSavings = isSavingsBudget
        )
    }

    val periodChipItems = remember(budgetState.periodType) {
        BudgetPeriod.entries.map { period ->
            VittifyChipItem(
                key = period,
                label = period.name.lowercase().titlecaseFirst(),
                selected = budgetState.periodType == period
            )
        }.toImmutableList()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.standard, vertical = spacing.tight),
        verticalArrangement = Arrangement.spacedBy(spacing.standard)
    ) {
        Text(
            text = if (budgetState.isNewBudget) stringResource(R.string.create_budget) else stringResource(R.string.edit_budget),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        VittifyBudgetCard(model = previewCardModel)

        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            VittifySectionHeader(title = stringResource(R.string.budget_period))
            VittifyFilterChipRow(
                items = periodChipItems,
                contentPadding = PaddingValues(horizontal = spacing.none),
                onItemClick = { onPeriodTypeChange(it.key) }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            VittifyPickerField(
                label = stringResource(R.string.starts),
                value = budgetState.startDate.format(EDIT_BUDGET_DATE_FMT),
                placeholder = stringResource(R.string.starts),
                leadingIcon = Icons.Rounded.CalendarToday,
                isRequired = true,
                compact = true,
                onClick = { showStartDatePicker = true },
                modifier = Modifier.weight(1f)
            )
            VittifyPickerField(
                label = stringResource(R.string.ends),
                value = budgetState.endDate.format(EDIT_BUDGET_DATE_FMT),
                placeholder = stringResource(R.string.ends),
                leadingIcon = Icons.Rounded.CalendarToday,
                enabled = budgetState.periodType == BudgetPeriod.CUSTOM,
                isRequired = budgetState.periodType == BudgetPeriod.CUSTOM,
                compact = true,
                errorText = if (budgetState.hasInvalidDateRange) stringResource(R.string.invalid_date_range) else null,
                onClick = { showEndDatePicker = true },
                modifier = Modifier.weight(1f)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VittifySectionHeader(title = stringResource(R.string.track), modifier = Modifier.weight(1f))
                VittifyIconButton(
                    icon = Icons.Rounded.Info,
                    contentDescription = stringResource(R.string.track_info),
                    onClick = { showTrackInfoSheet = true },
                    compactWidth = true
                )
            }
            VittifySegmentedSwitcher(
                options = persistentListOf(
                    VittifySwitcherOption(BudgetTrackType.ADDED_ONLY, stringResource(R.string.added)),
                    VittifySwitcherOption(BudgetTrackType.ALL_TRANSACTIONS, stringResource(R.string.all))
                ),
                selected = budgetState.trackType,
                onSelect = onTrackTypeChange
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VittifySectionHeader(title = stringResource(R.string.type), modifier = Modifier.weight(1f))
                VittifyIconButton(
                    icon = Icons.Rounded.Info,
                    contentDescription = stringResource(R.string.type_info),
                    onClick = { showTypeInfoSheet = true },
                    compactWidth = true
                )
            }
            VittifySegmentedSwitcher(
                options = persistentListOf(
                    VittifySwitcherOption(BudgetType.EXPENSE, stringResource(R.string.expense)),
                    VittifySwitcherOption(BudgetType.SAVINGS, stringResource(R.string.savings))
                ),
                selected = budgetState.budgetType,
                onSelect = onBudgetTypeChange
            )
        }

        VittifyPickerField(
            label = stringResource(R.string.accounts),
            value = if (budgetState.accountIds.isEmpty()) stringResource(R.string.all_accounts)
            else pluralStringResource(R.plurals.accounts_selected_plurals, budgetState.accountIds.size, budgetState.accountIds.size),
            placeholder = stringResource(R.string.all_accounts),
            leadingIcon = Icons.Rounded.AccountBalance,
            onClick = { showAccountSheet = true }
        )

        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            VittifySectionHeader(title = "Scope")
            VittifySegmentedSwitcher(
                options = persistentListOf(
                    VittifySwitcherOption(com.reddy.vittify.data.database.entity.BudgetScopeMode.ALL, "All transactions"),
                    VittifySwitcherOption(com.reddy.vittify.data.database.entity.BudgetScopeMode.FILTERED, "Filtered")
                ),
                selected = budgetState.scopeMode,
                onSelect = onScopeModeChange
            )
            if (budgetState.scopeMode == com.reddy.vittify.data.database.entity.BudgetScopeMode.FILTERED) {
                VittifyPickerField(
                    label = "Categories",
                    value = if (budgetState.scopeCategories.isEmpty()) null else budgetState.scopeCategories.joinToString(", "),
                    placeholder = "Any category",
                    leadingIcon = Icons.Rounded.Category,
                    onClick = { showScopeCategoriesSheet = true }
                )
                com.reddy.vittify.presentation.ui.features.tags.TagFieldPickerRow(
                    type = com.reddy.vittify.data.database.entity.TagType.TAG,
                    allTags = eventTagOptions,
                    selectedIds = budgetState.scopeEventTagIds,
                    placeholder = "Any tag (e.g. Pregnancy)",
                    onClick = { showScopeTagsSheet = true }
                )
                com.reddy.vittify.presentation.ui.features.tags.TagFieldPickerRow(
                    type = com.reddy.vittify.data.database.entity.TagType.PERSON,
                    allTags = peopleOptions,
                    selectedIds = budgetState.scopePersonTagIds,
                    placeholder = "Any person (e.g. Mom, Wife)",
                    onClick = { showScopePeopleSheet = true }
                )
                val catPart = budgetState.scopeCategories.takeIf { it.isNotEmpty() }?.let { "in ${it.joinToString(" or ")}" }
                val tagNames = eventTagOptions.filter { it.id in budgetState.scopeEventTagIds }.map { it.name }
                val peopleNames = peopleOptions.filter { it.id in budgetState.scopePersonTagIds }.map { it.name }
                val tagPart = tagNames.takeIf { it.isNotEmpty() }?.let { "tagged ${it.joinToString(" or ")}" }
                val personPart = peopleNames.takeIf { it.isNotEmpty() }?.let { "for ${it.joinToString(" or ")}" }
                val parts = listOfNotNull(catPart, tagPart, personPart)
                val summary = if (parts.isEmpty()) {
                    "Pick at least one category, tag, or person. Empty filtered budgets track nothing."
                } else {
                    "Counts matching transactions ${parts.joinToString(" and ")}."
                }
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (parts.isEmpty()) VittifyTheme.colors.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = spacing.micro)
                )
                if (budgetState.budgetType == BudgetType.EXPENSE && (budgetState.scopePersonTagIds.isNotEmpty() || budgetState.scopeEventTagIds.isNotEmpty())) {
                    com.reddy.vittify.presentation.ui.components.buttons.VittifyChip(
                        label = if (budgetState.netReimbursements) "Subtracting repayments (Net)" else "Subtract repayments",
                        variant = com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant.Filter,
                        selected = budgetState.netReimbursements,
                        onClick = { onNetReimbursementsChange(!budgetState.netReimbursements) }
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.compact),
                verticalAlignment = Alignment.Top
            ) {
                VittifyPickerField(
                    label = stringResource(R.string.amount),
                    value = CurrencyFormatter.formatCurrency(budgetState.amount, budgetState.currency),
                    placeholder = stringResource(R.string.set_budget_amount),
                    leadingIcon = Icons.Rounded.Wallet,
                    isRequired = true,
                    onClick = {
                        editingCategoryLimit = null
                        pendingCategoryName = null
                        showNumberPad = true
                    },
                    modifier = Modifier.weight(1f)
                )
                VittifySurface(
                    shape = VittifyTheme.shapes.input,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    onClick = { showColorPicker = true },
                    modifier = Modifier.height(sizes.inputHeight)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = spacing.standard),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(sizes.iconLg)
                                .clip(VittifyTheme.shapes.pill)
                                .background(parsedColor)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = stringResource(R.string.color),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            budgetState.missingRatePair?.let { (from, to) ->
                Text(
                    text = stringResource(R.string.currency_rate_missing_notice, from, to),
                    style = MaterialTheme.typography.bodySmall,
                    color = VittifyTheme.colors.warning,
                    modifier = Modifier.padding(horizontal = spacing.micro)
                )
            }
        }

        VittifyTextField(
            value = budgetState.name,
            onValueChange = onNameChange,
            label = stringResource(R.string.budget_name_optional),
            placeholder = budgetState.getDefaultName(),
            leadingIcon = Icons.Rounded.Edit
        )

        VittifyPlatter {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                VittifySectionHeader(
                    title = stringResource(R.string.category_limits),
                    actionLabel = stringResource(R.string.add_limit),
                    onActionClick = { showCategorySheet = true }
                )

                if (budgetState.categoryLimits.isEmpty()) {
                    Text(
                        text = stringResource(R.string.no_category_limits_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    budgetState.categoryLimits.forEachIndexed { idx, limit ->
                        val cat = categories.find { it.name == limit.categoryName }
                        VittifyListItem(
                            headline = {
                                Text(
                                    text = limit.categoryName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            supporting = {
                                VittifyMoneyText(
                                    money = MoneyFormatter.format(limit.limitAmount, budgetState.currency),
                                    style = MaterialTheme.typography.bodySmall,
                                    showDirection = false
                                )
                            },
                            leading = {
                                VittifyCategoryBadge(
                                    iconSpec = resolveCategoryIconSpec(
                                        context = context,
                                        iconName = cat?.iconName,
                                        iconResId = cat?.iconResId ?: 0,
                                        fallbackVector = Icons.Rounded.Category
                                    ),
                                    tone = VittifyBadgeTone.ORANGE
                                )
                            },
                            trailing = {
                                VittifyIconButton(
                                    icon = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.delete),
                                    tintOverride = MaterialTheme.colorScheme.error,
                                    onClick = { onRemoveCategoryLimit(limit.categoryName) },
                                    compactWidth = true
                                )
                            },
                            onClick = {
                                editingCategoryLimit = limit.categoryName
                                showNumberPad = true
                            }
                        )
                        if (idx < budgetState.categoryLimits.lastIndex) {
                            VittifyHorizontalDivider()
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            if (onDelete != null && !budgetState.isNewBudget) {
                VittifyButton(
                    text = stringResource(R.string.delete),
                    onClick = { showDeleteConfirmation = true },
                    variant = VittifyButtonVariant.Destructive,
                    leadingIcon = Icons.Rounded.DeleteOutline
                )
            }
            VittifyButton(
                text = if (budgetState.isNewBudget) stringResource(R.string.create_budget) else stringResource(R.string.save_changes),
                onClick = onSave,
                state = if (budgetState.amount > BigDecimal.ZERO && !budgetState.hasInvalidDateRange) VittifyButtonState.Default else VittifyButtonState.Disabled,
                variant = VittifyButtonVariant.Primary,
                size = VittifyButtonSize.Large,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(spacing.standard))
    }

    if (showScopeCategoriesSheet) {
        val isSavings = budgetState.budgetType == BudgetType.SAVINGS
        val options = remember(categories, context, isSavings) {
            categories.filter { if (isSavings) it.isIncome else !it.isIncome }.map { cat ->
                VittifySelectionOption(
                    key = cat.name,
                    title = cat.name,
                    iconSpec = resolveCategoryIconSpec(context, cat.iconName, cat.iconResId, Icons.Rounded.Category),
                    badgeTone = if (isSavings) VittifyBadgeTone.GREEN else VittifyBadgeTone.ORANGE
                )
            }.toImmutableList()
        }
        VittifySelectionBottomSheet(
            title = "Filter categories",
            options = options,
            selectedKeys = budgetState.scopeCategories.toImmutableSet(),
            multiSelect = true,
            noneOptionLabel = "Any category",
            onNoneSelected = {
                onScopeCategoriesChange(emptyList())
                showScopeCategoriesSheet = false
            },
            applyButtonLabel = stringResource(R.string.done),
            onMultiSelectApply = { selected ->
                onScopeCategoriesChange(selected.toList())
                showScopeCategoriesSheet = false
            },
            onDismiss = { showScopeCategoriesSheet = false }
        )
    }

    if (showScopeTagsSheet) {
        com.reddy.vittify.presentation.ui.features.tags.TagMultiSelectBottomSheet(
            type = com.reddy.vittify.data.database.entity.TagType.TAG,
            options = eventTagOptions,
            selectedIds = budgetState.scopeEventTagIds,
            onApply = onScopeEventTagIdsChange,
            onQuickCreate = { n, cb -> onQuickCreateTag(n, com.reddy.vittify.data.database.entity.TagType.TAG, cb) },
            onDismiss = { showScopeTagsSheet = false }
        )
    }

    if (showScopePeopleSheet) {
        com.reddy.vittify.presentation.ui.features.tags.TagMultiSelectBottomSheet(
            type = com.reddy.vittify.data.database.entity.TagType.PERSON,
            options = peopleOptions,
            selectedIds = budgetState.scopePersonTagIds,
            onApply = onScopePersonTagIdsChange,
            onQuickCreate = { n, cb -> onQuickCreateTag(n, com.reddy.vittify.data.database.entity.TagType.PERSON, cb) },
            onDismiss = { showScopePeopleSheet = false }
        )
    }
}
