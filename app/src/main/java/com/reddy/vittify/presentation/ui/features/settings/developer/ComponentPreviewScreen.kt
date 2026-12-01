package com.reddy.vittify.presentation.ui.features.settings.developer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberSliderState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.reddy.vittify.R
import com.reddy.vittify.data.preferences.NavigationBarStyle
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.common.core.VittifyCalculatorState
import com.reddy.vittify.presentation.ui.components.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyCheckbox
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipItem
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyFab
import com.reddy.vittify.presentation.ui.components.buttons.VittifyFilterChipRow
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyRadio
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySlider
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitch
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherStyle
import com.reddy.vittify.presentation.ui.components.charts.VittifyBalanceChart
import com.reddy.vittify.presentation.ui.components.charts.VittifyChartPoint
import com.reddy.vittify.presentation.ui.components.charts.VittifyHeatmap
import com.reddy.vittify.presentation.ui.components.charts.VittifyProgressBar
import com.reddy.vittify.presentation.ui.components.feedback.VittifyCircularProgress
import com.reddy.vittify.presentation.ui.components.feedback.VittifyDetailHeroSkeleton
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLinearProgress
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLoadingIndicator
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStepProgressBar
import com.reddy.vittify.presentation.ui.components.feedback.VittifyToastCard
import com.reddy.vittify.presentation.ui.components.feedback.VittifyTransactionPlatterSkeleton
import com.reddy.vittify.presentation.ui.components.financial.AccountCardUiModel
import com.reddy.vittify.presentation.ui.components.financial.BudgetCardUiModel
import com.reddy.vittify.presentation.ui.components.financial.TransactionRowUiModel
import com.reddy.vittify.presentation.ui.components.financial.VittifyAccountCard
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyBrandAvatar
import com.reddy.vittify.presentation.ui.components.financial.VittifyBudgetCard
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyHeroBalanceText
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyMoneyText
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceRow
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceSlider
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceSwitch
import com.reddy.vittify.presentation.ui.components.financial.VittifyStatItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyStatStrip
import com.reddy.vittify.presentation.ui.components.financial.VittifySummaryCard
import com.reddy.vittify.presentation.ui.components.financial.VittifyTransactionBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyTransactionRow
import com.reddy.vittify.presentation.ui.components.foundation.VittifyAdaptiveGrid
import com.reddy.vittify.presentation.ui.components.foundation.VittifyBottomBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyCarousel
import com.reddy.vittify.presentation.ui.components.foundation.VittifyDashedDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyFoldableSection
import com.reddy.vittify.presentation.ui.components.foundation.VittifyGroupedList
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyListAction
import com.reddy.vittify.presentation.ui.components.foundation.VittifyListGroup
import com.reddy.vittify.presentation.ui.components.foundation.VittifyNavItem
import com.reddy.vittify.presentation.ui.components.foundation.VittifyNavigationRail
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifySelectableList
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.foundation.rememberVittifyListState
import com.reddy.vittify.presentation.ui.components.inputs.VittifyHeroAmountInput
import com.reddy.vittify.presentation.ui.components.inputs.VittifyNumberPad
import com.reddy.vittify.presentation.ui.components.inputs.VittifyPickerField
import com.reddy.vittify.presentation.ui.components.inputs.VittifySearchBar
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyConfirmDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDatePickerDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDateRangePickerDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionLayout
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionOption
import com.reddy.vittify.presentation.ui.components.overlays.VittifyTimePickerDialog
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.util.ToastData
import com.reddy.vittify.presentation.ui.util.ToastManager
import com.reddy.vittify.presentation.ui.util.ToastType
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

private enum class PreviewCategory(val label: String) {
    ALL("All"),
    FOUNDATION("Foundation"),
    LIST("List"),
    BUTTONS("Buttons"),
    INPUTS("Inputs"),
    FINANCIAL("Financial"),
    OVERLAYS("Overlays"),
    FEEDBACK("Feedback & Charts")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ComponentPreviewScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var activeCategory by remember { mutableStateOf(PreviewCategory.ALL) }
    var isAmountsMasked by remember { mutableStateOf(false) }

    // Interactive state for Overlays
    var showStandardSheet by remember { mutableStateOf(false) }
    var showListSelectionSheet by remember { mutableStateOf(false) }
    var showGridSelectionSheet by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDateRangePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var selectedSheetKeys by remember { mutableStateOf(persistentSetOf("INR")) }
    var multiSheetKeys by remember { mutableStateOf(persistentSetOf("food", "travel")) }

    val categoryOptions = remember {
        PreviewCategory.entries.map {
            VittifyChipItem(key = it, label = it.label, selected = false)
        }.toImmutableList()
    }

    val show: (PreviewCategory) -> Boolean = { cat ->
        activeCategory == PreviewCategory.ALL || activeCategory == cat
    }

    VittifyScreenScaffold(
        modifier = modifier,
        scrollBehavior = scrollBehavior,
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.CollapsingLarge(
                    title = "Component Showcase",
                    subtitle = "Token-only generic UI library",
                    onBackClick = onNavigateBack,
                    actions = {
                        VittifyIconButton(
                            icon = if (isAmountsMasked) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (isAmountsMasked) "Show amounts" else "Mask amounts",
                            variant = VittifyIconButtonVariant.Tonal,
                            onClick = { isAmountsMasked = !isAmountsMasked }
                        )
                    }
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + spacing.tight,
                bottom = innerPadding.calculateBottomPadding() + spacing.hero,
                start = spacing.standard,
                end = spacing.standard
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.section)
        ) {
            item(key = "category_filter_row") {
                VittifyFilterChipRow(
                    items = categoryOptions.map { it.copy(selected = it.key == activeCategory) }.toImmutableList(),
                    onItemClick = { activeCategory = it.key },
                    contentPadding = PaddingValues(spacing.none)
                )
            }

            if (show(PreviewCategory.LIST)) {
                item(key = "selectable_list_section") {
                    SelectableListShowcase(isAmountsMasked = isAmountsMasked)
                }
            }

            if (show(PreviewCategory.BUTTONS)) {
                item(key = "buttons_section") {
                    ButtonsAndControlsShowcase()
                }
            }

            if (show(PreviewCategory.INPUTS)) {
                item(key = "inputs_section") {
                    InputsShowcase()
                }
            }

            if (show(PreviewCategory.FINANCIAL)) {
                item(key = "financial_section") {
                    FinancialShowcase(isAmountsMasked = isAmountsMasked)
                }
            }

            if (show(PreviewCategory.FOUNDATION)) {
                item(key = "foundation_section") {
                    FoundationAndNavShowcase()
                }
            }

            if (show(PreviewCategory.OVERLAYS)) {
                item(key = "overlays_section") {
                    OverlaysTriggersShowcase(
                        onOpenStandardSheet = { showStandardSheet = true },
                        onOpenListSelection = { showListSelectionSheet = true },
                        onOpenGridSelection = { showGridSelectionSheet = true },
                        onOpenInfoDialog = { showInfoDialog = true },
                        onOpenConfirmDialog = { showConfirmDialog = true },
                        onOpenDatePicker = { showDatePicker = true },
                        onOpenDateRangePicker = { showDateRangePicker = true },
                        onOpenTimePicker = { showTimePicker = true }
                    )
                }
            }

            if (show(PreviewCategory.FEEDBACK)) {
                item(key = "feedback_charts_section") {
                    FeedbackAndChartsShowcase()
                }
            }
        }
    }

    // --- Live Overlays ---
    if (showStandardSheet) {
        VittifyModalBottomSheet(
            title = "Modal Bottom Sheet",
            subtitle = "32dp top squircle + segmented cards inside",
            onDismissRequest = { showStandardSheet = false },
            footerContent = {
                VittifyButton(
                    text = "Done",
                    onClick = { showStandardSheet = false },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        ) {
            VittifyGroupedList(
                items = persistentListOf(
                    "Export as CSV" to "All filtered transactions",
                    "Export as PDF" to "Branded monthly statement",
                    "Share Summary" to "Send snapshot to partner"
                ),
                modifier = Modifier.padding(horizontal = spacing.standard)
            ) { _, position, (itemTitle, itemSub) ->
                VittifyListItem(
                    position = position,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    headline = { Text(itemTitle, fontWeight = FontWeight.Medium) },
                    supporting = { Text(itemSub) },
                    onClick = { ToastManager.showSuccess("$itemTitle tapped") }
                )
            }
        }
    }

    if (showListSelectionSheet) {
        VittifySelectionBottomSheet(
            title = "Select Currency",
            subtitle = "Single-select searchable list",
            options = persistentListOf(
                VittifySelectionOption("INR", "Indian Rupee", "INR • Primary", "₹", VittifyIconSpec.Monogram("₹"), VittifyBadgeTone.BLUE),
                VittifySelectionOption("USD", "US Dollar", "United States", "$", VittifyIconSpec.Monogram("$"), VittifyBadgeTone.GREEN),
                VittifySelectionOption("EUR", "Euro", "European Union", "€", VittifyIconSpec.Monogram("€"), VittifyBadgeTone.PURPLE),
                VittifySelectionOption("GBP", "British Pound", "United Kingdom", "£", VittifyIconSpec.Monogram("£"), VittifyBadgeTone.ORANGE),
                VittifySelectionOption("AED", "UAE Dirham", "United Arab Emirates", "د.إ", VittifyIconSpec.Monogram("د"), VittifyBadgeTone.CYAN),
                VittifySelectionOption("JPY", "Japanese Yen", "Japan", "¥", VittifyIconSpec.Monogram("¥"), VittifyBadgeTone.PINK),
                VittifySelectionOption("SGD", "Singapore Dollar", "Singapore", "S$", VittifyIconSpec.Monogram("S$"), VittifyBadgeTone.YELLOW)
            ),
            selectedKeys = selectedSheetKeys,
            searchable = true,
            noneOptionLabel = "None (Clear selection)",
            onNoneSelected = { selectedSheetKeys = persistentSetOf() },
            onSingleSelect = { key ->
                selectedSheetKeys = persistentSetOf(key)
                ToastManager.showSuccess("Selected $key")
            },
            onDismiss = { showListSelectionSheet = false }
        )
    }

    if (showGridSelectionSheet) {
        VittifySelectionBottomSheet(
            title = "Select Categories",
            subtitle = "Multi-select grid layout",
            layout = VittifySelectionLayout.Grid,
            multiSelect = true,
            options = persistentListOf(
                VittifySelectionOption("food", "Food & Dining", "24 txns", null, VittifyIconSpec.Vector(Icons.Rounded.Fastfood), VittifyBadgeTone.ORANGE),
                VittifySelectionOption("travel", "Travel", "9 txns", null, VittifyIconSpec.Vector(Icons.Rounded.CalendarMonth), VittifyBadgeTone.BLUE),
                VittifySelectionOption("shopping", "Shopping", "15 txns", null, VittifyIconSpec.Vector(Icons.Rounded.ShoppingBag), VittifyBadgeTone.PINK),
                VittifySelectionOption("bills", "Utilities", "6 txns", null, VittifyIconSpec.Vector(Icons.AutoMirrored.Rounded.ReceiptLong), VittifyBadgeTone.GREEN)
            ),
            selectedKeys = multiSheetKeys,
            onMultiSelectApply = { chosen ->
                multiSheetKeys = chosen.toSet().let { persistentSetOf(*it.toTypedArray()) }
                ToastManager.showSuccess("Applied ${chosen.size} categories")
            },
            onDismiss = { showGridSelectionSheet = false }
        )
    }

    if (showInfoDialog) {
        VittifyDialog(
            title = "Vittify Dialog",
            message = "Uses 28dp squircle geometry, semantic icon badge, and split-pill buttons.",
            tone = VittifyDialogTone.Info,
            confirmLabel = "Got it",
            onConfirm = { showInfoDialog = false },
            onDismiss = { showInfoDialog = false }
        )
    }

    if (showConfirmDialog) {
        VittifyConfirmDialog(
            title = "Delete sample items?",
            message = "Destructive dialogs use calm non-bouncy presentation and warning haptics.",
            confirmLabel = "Delete",
            tone = VittifyDialogTone.Destructive,
            onConfirm = {
                showConfirmDialog = false
                ToastManager.showWarning("Deleted preview item")
            },
            onDismiss = { showConfirmDialog = false }
        )
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState()
        VittifyDatePickerDialog(
            state = dateState,
            onConfirm = {
                showDatePicker = false
                ToastManager.showSuccess("Date picked")
            },
            onDismiss = { showDatePicker = false }
        )
    }

    if (showDateRangePicker) {
        VittifyDateRangePickerDialog(
            initialStartDate = LocalDate.now().minusDays(7),
            initialEndDate = LocalDate.now(),
            onConfirm = { start, end ->
                showDateRangePicker = false
                ToastManager.showSuccess("Range: $start to $end")
            },
            onDismiss = { showDateRangePicker = false }
        )
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState()
        VittifyTimePickerDialog(
            state = timeState,
            onConfirm = {
                showTimePicker = false
                ToastManager.showSuccess("Time: ${timeState.hour}:${timeState.minute.toString().padStart(2, '0')}")
            },
            onDismiss = { showTimePicker = false }
        )
    }
}

@Composable
private fun SelectableListShowcase(isAmountsMasked: Boolean) {
    val spacing = VittifyTheme.spacing
    var listState by rememberVittifyListState<Long>()

    val sampleGroups = remember {
        persistentListOf(
            VittifyListGroup(
                id = "today",
                title = "Today",
                subtitle = "Tap Select, pick 2+ items, then try Select Range",
                badgeText = "3 items",
                keyOf = { it.id },
                items = persistentListOf(
                    TransactionRowUiModel(
                        id = 1L,
                        merchantName = "Swiggy Instamart",
                        subtitle = "Groceries • HDFC **1234",
                        money = MoneyFormatter.format(BigDecimal("540.50"), "INR", FinancialTone.EXPENSE, showDirection = true),
                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Fastfood),
                        badgeTone = VittifyBadgeTone.ORANGE,
                        badges = persistentListOf(VittifyTransactionBadge.HasItems)
                    ),
                    TransactionRowUiModel(
                        id = 2L,
                        merchantName = "Spotify Duo",
                        subtitle = "Subscription • Auto-renew",
                        money = MoneyFormatter.format(BigDecimal("149.00"), "INR", FinancialTone.EXPENSE, showDirection = true),
                        iconSpec = VittifyIconSpec.Vector(Icons.AutoMirrored.Rounded.ReceiptLong),
                        badgeTone = VittifyBadgeTone.GREEN,
                        badges = persistentListOf(VittifyTransactionBadge.Recurring, VittifyTransactionBadge.Split)
                    ),
                    TransactionRowUiModel(
                        id = 3L,
                        merchantName = "Salary Credit",
                        subtitle = "Employer • Axis **8891",
                        money = MoneyFormatter.format(BigDecimal("85000.00"), "INR", FinancialTone.INCOME, showDirection = true),
                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.AccountBalance),
                        badgeTone = VittifyBadgeTone.BLUE
                    )
                )
            ),
            VittifyListGroup(
                id = "yesterday",
                title = "Yesterday",
                badgeText = "2 items",
                keyOf = { it.id },
                items = persistentListOf(
                    TransactionRowUiModel(
                        id = 4L,
                        merchantName = "Vanguard Index SIP",
                        subtitle = "Investment • Mutual Fund",
                        money = MoneyFormatter.format(BigDecimal("15000.00"), "INR", FinancialTone.INVESTMENT, showDirection = true),
                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Analytics),
                        badgeTone = VittifyBadgeTone.CYAN
                    ),
                    TransactionRowUiModel(
                        id = 5L,
                        merchantName = "Transfer to Savings",
                        subtitle = "HDFC -> SBI Vault",
                        money = MoneyFormatter.format(BigDecimal("10000.00"), "INR", FinancialTone.TRANSFER, showDirection = true),
                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Wallet),
                        badgeTone = VittifyBadgeTone.PURPLE,
                        badges = persistentListOf(VittifyTransactionBadge.Partner),
                        partnerLabel = "Joint"
                    )
                )
            )
        )
    }

    val customActions = remember {
        persistentListOf(
            VittifyListAction(id = "archive", label = "Archive", icon = Icons.Rounded.Archive),
            VittifyListAction(id = "delete", label = "Delete", icon = Icons.Rounded.DeleteOutline, isDestructive = true),
            VittifyListAction(id = "export", label = "Export CSV", icon = Icons.AutoMirrored.Rounded.ReceiptLong, enabledWhenEmptySelection = true)
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
        VittifySectionHeader(
            title = "Selectable & Collapsible List",
            subtitle = "Long-press a row, or tap Select for range/select-all/collapse"
        )
        VittifySelectableList(
            groups = sampleGroups,
            state = listState,
            onStateChange = { listState = it },
            isScrollable = false,
            alwaysShowToolbar = true,
            customActions = customActions,
            onCustomAction = { action, keys ->
                ToastManager.showSuccess("${action.label} on ${keys.size} item(s)")
            }
        ) { item, _, position, isSelectionMode, isSelected, onToggleSelection, _ ->
            VittifyTransactionRow(
                model = item,
                position = position,
                isSelectionMode = isSelectionMode,
                isSelected = isSelected,
                isAmountMasked = isAmountsMasked,
                onSelectionToggle = onToggleSelection,
                onLongClick = {
                    listState = if (listState.isSelectionMode) {
                        listState.toggleItem(item.id)
                    } else {
                        listState.enterSelection(item.id)
                    }
                },
                onClick = { ToastManager.show("Opened ${item.merchantName}") },
                onDuplicate = { ToastManager.showSuccess("Duplicated ${item.merchantName}") },
                onDelete = { ToastManager.showWarning("Deleted ${item.merchantName}") }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ButtonsAndControlsShowcase() {
    val spacing = VittifyTheme.spacing
    var buttonStateIndex by remember { mutableIntStateOf(0) }
    var switcherValue by remember { mutableStateOf("expense") }
    var compactSwitcherValue by remember { mutableStateOf("both") }
    var checked by remember { mutableStateOf(true) }
    var switched by remember { mutableStateOf(true) }
    var radioIndex by remember { mutableIntStateOf(0) }
    val sliderState = rememberSliderState(value = 60f, valueRange = 0f..100f)
    var fabExpanded by remember { mutableStateOf(true) }

    val currentButtonState = when (buttonStateIndex) {
        1 -> VittifyButtonState.Loading
        2 -> VittifyButtonState.Success
        3 -> VittifyButtonState.Disabled
        else -> VittifyButtonState.Default
    }

    Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
        VittifySectionHeader(
            title = "Buttons & Interactive Controls",
            subtitle = "All variants, states, touch targets & segmented switchers"
        )

        VittifyPlatter {
            VittifySegmentedSwitcher(
                options = persistentListOf(
                    VittifySwitcherOption(0, "Default"),
                    VittifySwitcherOption(1, "Loading"),
                    VittifySwitcherOption(2, "Success"),
                    VittifySwitcherOption(3, "Disabled")
                ),
                selected = buttonStateIndex,
                onSelect = { buttonStateIndex = it }
            )

            Spacer(modifier = Modifier.height(spacing.standard))

            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                VittifyButton(
                    text = "Primary Action",
                    onClick = { ToastManager.showSuccess("Primary clicked") },
                    variant = VittifyButtonVariant.Primary,
                    state = currentButtonState,
                    leadingIcon = Icons.Rounded.CheckCircle,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                ) {
                    VittifyButton(
                        text = "Tonal",
                        onClick = {},
                        variant = VittifyButtonVariant.Tonal,
                        state = currentButtonState,
                        size = VittifyButtonSize.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    VittifyButton(
                        text = "Secondary",
                        onClick = {},
                        variant = VittifyButtonVariant.Secondary,
                        state = currentButtonState,
                        size = VittifyButtonSize.Medium,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                ) {
                    VittifyButton(
                        text = "Outlined",
                        onClick = {},
                        variant = VittifyButtonVariant.Outlined,
                        state = currentButtonState,
                        size = VittifyButtonSize.Compact,
                        modifier = Modifier.weight(1f)
                    )
                    VittifyButton(
                        text = "Text",
                        onClick = {},
                        variant = VittifyButtonVariant.Text,
                        state = currentButtonState,
                        size = VittifyButtonSize.Compact,
                        modifier = Modifier.weight(1f)
                    )
                    VittifyButton(
                        text = "Delete",
                        onClick = {},
                        variant = VittifyButtonVariant.Destructive,
                        state = currentButtonState,
                        size = VittifyButtonSize.Compact,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(spacing.standard))
            VittifyHorizontalDivider()
            Spacer(modifier = Modifier.height(spacing.standard))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    VittifyIconButton(icon = Icons.Rounded.Notifications, contentDescription = "Standard", variant = VittifyIconButtonVariant.Standard, onClick = {})
                    VittifyIconButton(icon = Icons.Rounded.Palette, contentDescription = "Tonal", variant = VittifyIconButtonVariant.Tonal, onClick = {})
                    VittifyIconButton(icon = Icons.Rounded.Add, contentDescription = "Filled", variant = VittifyIconButtonVariant.Filled, onClick = {})
                    VittifyIconButton(contentDescription = "Close pill", variant = VittifyIconButtonVariant.ClosePill, onClick = {})
                }
                VittifyFab(
                    onClick = { fabExpanded = !fabExpanded },
                    contentDescription = "Quick Add",
                    label = "Add",
                    expanded = fabExpanded,
                    dropdownContent = { dismiss ->
                        DropdownMenuItem(
                            text = { Text("Add Expense") },
                            onClick = {
                                dismiss()
                                ToastManager.show("Expense selected")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Toggle Extended") },
                            onClick = {
                                dismiss()
                                fabExpanded = !fabExpanded
                            }
                        )
                    }
                )
            }

            Spacer(modifier = Modifier.height(spacing.standard))

            VittifySegmentedSwitcher(
                options = persistentListOf(
                    VittifySwitcherOption("expense", "Expense", badgeCount = 12, accentColor = VittifyTheme.colors.expense),
                    VittifySwitcherOption("income", "Income", badgeCount = 3, accentColor = VittifyTheme.colors.income),
                    VittifySwitcherOption("transfer", "Transfer", accentColor = VittifyTheme.colors.transfer)
                ),
                selected = switcherValue,
                onSelect = { switcherValue = it }
            )

            Spacer(modifier = Modifier.height(spacing.tight))

            VittifySegmentedSwitcher(
                options = persistentListOf(
                    VittifySwitcherOption("both", "Both", Icons.Rounded.Person),
                    VittifySwitcherOption("me", "Me"),
                    VittifySwitcherOption("partner", "Partner")
                ),
                selected = compactSwitcherValue,
                onSelect = { compactSwitcherValue = it },
                style = VittifySwitcherStyle.Compact
            )

            Spacer(modifier = Modifier.height(spacing.standard))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                verticalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                VittifyChip(label = "Filter On", variant = VittifyChipVariant.Filter, selected = true, onClick = {})
                VittifyChip(label = "Filter Off", variant = VittifyChipVariant.Filter, selected = false, onClick = {})
                VittifyChip(label = "Split", variant = VittifyChipVariant.StatusTag, accentColor = VittifyTheme.colors.transfer)
                VittifyChip(label = "Recurring", variant = VittifyChipVariant.StatusTag, accentColor = VittifyTheme.colors.investment)
                VittifyChip(label = "Quick Action", variant = VittifyChipVariant.Action, leadingIcon = Icons.Rounded.Add, onClick = {})
            }

            Spacer(modifier = Modifier.height(spacing.standard))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                VittifyCheckbox(checked = checked, onCheckedChange = { checked = it })
                VittifySwitch(checked = switched, onCheckedChange = { switched = it })
                Row {
                    VittifyRadio(selected = radioIndex == 0, onClick = { radioIndex = 0 })
                    VittifyRadio(selected = radioIndex == 1, onClick = { radioIndex = 1 })
                }
            }

            Spacer(modifier = Modifier.height(spacing.tight))

            VittifySlider(
                title = "Surface opacity",
                state = sliderState,
                resetValue = 85f,
                valueFormatter = { "${it.toInt()}%" }
            )
        }
    }
}

@Composable
private fun InputsShowcase() {
    val spacing = VittifyTheme.spacing
    var textValue by remember { mutableStateOf("Coffee with team") }
    var errorInput by remember { mutableStateOf("") }
    var searchValue by remember { mutableStateOf("") }
    var calcState by remember { mutableStateOf(VittifyCalculatorState.fromInitial("2450.50")) }

    Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
        VittifySectionHeader(
            title = "Inputs & Hero Amount Entry",
            subtitle = "Text fields, search bars, picker rows & math keypad"
        )

        VittifyPlatter {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                VittifyTextField(
                    value = textValue,
                    onValueChange = { textValue = it },
                    label = "Merchant / Note",
                    placeholder = "Enter description",
                    leadingIcon = Icons.AutoMirrored.Rounded.ReceiptLong
                )

                VittifyTextField(
                    value = errorInput,
                    onValueChange = { errorInput = it },
                    label = "Account Last 4 (Validation demo)",
                    placeholder = "e.g. 1234",
                    errorText = if (errorInput.length != 4) "Enter 4 digits" else null
                )

                VittifySearchBar(
                    query = searchValue,
                    onQueryChange = { searchValue = it },
                    placeholder = "Editable search bar..."
                )

                VittifySearchBar(
                    query = "",
                    onQueryChange = {},
                    placeholder = "Trigger mode search bar (tap me)",
                    onTriggerClick = { ToastManager.show("Search trigger tapped") }
                )

                VittifyPickerField(
                    label = "Category",
                    value = "Food & Dining",
                    placeholder = "Choose category",
                    leadingIcon = Icons.Rounded.Category,
                    onClick = { ToastManager.show("Category picker tapped") }
                )

                VittifyHeroAmountInput(
                    amountText = calcState.displayValue,
                    expressionText = if (calcState.hasOperator) calcState.expression else null,
                    currencyCode = "INR",
                    currencySymbol = "₹",
                    tone = FinancialTone.EXPENSE,
                    label = "Enter transaction amount",
                    onCurrencyClick = { ToastManager.show("Currency pill tapped") }
                )

                VittifyNumberPad(
                    state = calcState,
                    onStateChange = { calcState = it },
                    doneButtonLabel = "Apply Amount",
                    onDone = { finalAmount -> ToastManager.showSuccess("Applied ₹$finalAmount") }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FinancialShowcase(isAmountsMasked: Boolean) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    var summaryExpanded by remember { mutableStateOf(false) }
    var prefSwitchChecked by remember { mutableStateOf(true) }
    val prefSliderState = rememberSliderState(value = 16f, valueRange = 8f..32f)

    val netWorthMoney = remember {
        MoneyFormatter.format(BigDecimal("48250.75"), "INR", FinancialTone.NEUTRAL)
    }
    val statItems = remember {
        persistentListOf(
            VittifyStatItem("Income", MoneyFormatter.format(BigDecimal("85000"), "INR", FinancialTone.INCOME, showDirection = true)),
            VittifyStatItem("Expenses", MoneyFormatter.format(BigDecimal("36749.25"), "INR", FinancialTone.EXPENSE, showDirection = true)),
            VittifyStatItem("Net", MoneyFormatter.format(BigDecimal("48250.75"), "INR", FinancialTone.TRANSFER, showDirection = true))
        )
    }
    val accounts = remember {
        persistentListOf(
            AccountCardUiModel(
                id = "hdfc",
                bankName = "HDFC Bank",
                accountMask = "•••• 1234",
                accountTypeLabel = "SAVINGS",
                balance = MoneyFormatter.format(BigDecimal("124500.50"), "INR", FinancialTone.NEUTRAL),
                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.AccountBalance),
                badgeTone = VittifyBadgeTone.BLUE
            ),
            AccountCardUiModel(
                id = "icici_cc",
                bankName = "ICICI Sapphiro",
                accountMask = "•••• 9012",
                accountTypeLabel = "CREDIT",
                balance = MoneyFormatter.format(BigDecimal("42800.00"), "INR", FinancialTone.CREDIT),
                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.CreditCard),
                badgeTone = VittifyBadgeTone.ORANGE,
                creditLimit = MoneyFormatter.format(BigDecimal("100000"), "INR", FinancialTone.NEUTRAL),
                utilizationProgress = 0.43f
            )
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
        VittifySectionHeader(
            title = "Financial Display, Badges & Cards",
            subtitle = "Money text, semantic tones, summary, accounts & budgets"
        )

        VittifySummaryCard(
            title = "Total Net Worth",
            heroAmount = netWorthMoney,
            deltaLabel = "+12% this month",
            subtitle = "Across 3 accounts",
            isExpanded = summaryExpanded,
            isMasked = isAmountsMasked,
            onToggleExpand = { summaryExpanded = !summaryExpanded }
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.standard),
                verticalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                FinancialTone.entries.forEach { tone ->
                    VittifyMoneyText(
                        money = MoneyFormatter.format(BigDecimal("1250.50"), "INR", tone, showDirection = true),
                        isMasked = isAmountsMasked
                    )
                }
            }
        }

        VittifyStatStrip(stats = statItems, isMasked = isAmountsMasked)

        VittifyCarousel(
            items = accounts,
            keyOf = { it.id },
            contentPadding = PaddingValues(spacing.none)
        ) { _, account ->
            VittifyAccountCard(model = account, isMasked = isAmountsMasked)
        }

        VittifyBudgetCard(
            model = BudgetCardUiModel(
                id = 1L,
                name = "Dining & Coffee",
                periodLabel = "Monthly Budget",
                spent = MoneyFormatter.format(BigDecimal("8400"), "INR", FinancialTone.EXPENSE),
                limit = MoneyFormatter.format(BigDecimal("10000"), "INR", FinancialTone.NEUTRAL),
                remaining = MoneyFormatter.format(BigDecimal("1600"), "INR", FinancialTone.INCOME),
                progress = 0.84f,
                isExceeded = false
            ),
            isMasked = isAmountsMasked
        )

        VittifyPlatter {
            Text(
                text = "Expressive Category Badges & Avatars",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(spacing.tight))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.compact),
                verticalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                VittifyBadgeShape.entries.forEachIndexed { idx, shape ->
                    val tone = VittifyBadgeTone.entries[idx % VittifyBadgeTone.entries.size]
                    VittifyCategoryBadge(
                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Fastfood),
                        tone = tone,
                        badgeShape = shape,
                        badgeSize = sizes.settingsBadge
                    )
                }
                VittifyBrandAvatar(
                    iconSpec = VittifyIconSpec.Drawable(R.drawable.avatar_1),
                    size = sizes.avatarMd
                )
                VittifyBrandAvatar(
                    iconSpec = VittifyIconSpec.Monogram("VR"),
                    size = sizes.avatarMd,
                    tone = VittifyBadgeTone.PURPLE
                )
            }
        }

        VittifyGroupedList(
            items = persistentListOf("row", "switch", "slider")
        ) { _, position, kind ->
            when (kind) {
                "row" -> VittifyPreferenceRow(
                    title = "Appearance & Tokens",
                    subtitle = "Navigation row with badge & chevron",
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Palette),
                    badgeTone = VittifyBadgeTone.BLUE,
                    badgeShape = VittifyBadgeShape.Clover,
                    position = position,
                    onClick = { ToastManager.show("Preference row tapped") }
                )
                "switch" -> VittifyPreferenceSwitch(
                    title = "Automatic SMS Sync",
                    subtitle = "Preference row with switch",
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Notifications),
                    badgeTone = VittifyBadgeTone.GREEN,
                    badgeShape = VittifyBadgeShape.Scallop,
                    checked = prefSwitchChecked,
                    onCheckedChange = { prefSwitchChecked = it },
                    position = position
                )
                else -> VittifyPreferenceSlider(
                    title = "Card Corner Scale",
                    state = prefSliderState,
                    resetValue = 16f,
                    valueFormatter = { "${it.toInt()}dp" },
                    position = position
                )
            }
        }
    }
}

@Composable
private fun FoundationAndNavShowcase() {
    val spacing = VittifyTheme.spacing
    var foldableExpanded by remember { mutableStateOf(true) }
    var navStyle by remember { mutableStateOf(NavigationBarStyle.NORMAL) }
    var selectedNav by remember { mutableStateOf("home") }
    val navItems = remember {
        persistentListOf(
            VittifyNavItem("home", "Home", Icons.Rounded.Home),
            VittifyNavItem("analytics", "Analytics", Icons.Rounded.Analytics),
            VittifyNavItem("txns", "Activity", Icons.AutoMirrored.Rounded.ReceiptLong)
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
        VittifySectionHeader(
            title = "Foundation, Dividers & Navigation Chrome",
            subtitle = "Platter, Adaptive Grid, Bottom Bar & Rail previews"
        )

        VittifyFoldableSection(
            title = "Foldable Section & Dividers",
            subtitle = "Tap header to collapse",
            expanded = foldableExpanded,
            onToggle = { foldableExpanded = !foldableExpanded }
        ) {
            VittifyPlatter {
                Text("Solid divider below:", style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(spacing.tight))
                VittifyHorizontalDivider()
                Spacer(modifier = Modifier.height(spacing.tight))
                Text("Dashed divider below:", style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(spacing.tight))
                VittifyDashedDivider()
            }
        }

        VittifyAdaptiveGrid(
            items = persistentListOf("Tile 1", "Tile 2", "Tile 3", "Tile 4")
        ) { _, label ->
            VittifyListItem(
                position = ListItemPosition.Single,
                headline = { Text(label, fontWeight = FontWeight.Medium) },
                supporting = { Text("Adaptive grid cell") },
                onClick = { ToastManager.show("$label tapped") }
            )
        }

        VittifyPlatter {
            VittifySegmentedSwitcher(
                options = persistentListOf(
                    VittifySwitcherOption(NavigationBarStyle.NORMAL, "Normal Bar"),
                    VittifySwitcherOption(NavigationBarStyle.FLOATING, "Floating Bar")
                ),
                selected = navStyle,
                onSelect = { navStyle = it }
            )
            Spacer(modifier = Modifier.height(spacing.compact))
            VittifyBottomBar(
                items = navItems,
                selectedRoute = selectedNav,
                onSelect = { selectedNav = it },
                style = navStyle,
                onQuickAddClick = { ToastManager.show("Quick Add tapped") }
            )
            Spacer(modifier = Modifier.height(spacing.compact))
            Row(verticalAlignment = Alignment.CenterVertically) {
                VittifyNavigationRail(
                    items = navItems,
                    selectedRoute = selectedNav,
                    onSelect = { selectedNav = it }
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(spacing.standard)
                ) {
                    Text(
                        text = "Adaptive NavigationRail automatically activates on Medium & Expanded screens.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun OverlaysTriggersShowcase(
    onOpenStandardSheet: () -> Unit,
    onOpenListSelection: () -> Unit,
    onOpenGridSelection: () -> Unit,
    onOpenInfoDialog: () -> Unit,
    onOpenConfirmDialog: () -> Unit,
    onOpenDatePicker: () -> Unit,
    onOpenDateRangePicker: () -> Unit,
    onOpenTimePicker: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
        VittifySectionHeader(
            title = "Sheets, Dialogs & Pickers",
            subtitle = "Tap any item to launch live overlay"
        )
        VittifyGroupedList(
            items = persistentListOf(
                "Modal Bottom Sheet" to onOpenStandardSheet,
                "Selection Sheet (List)" to onOpenListSelection,
                "Selection Sheet (Multi Grid)" to onOpenGridSelection,
                "Info Dialog" to onOpenInfoDialog,
                "Destructive Confirm Dialog" to onOpenConfirmDialog,
                "Date Picker Dialog" to onOpenDatePicker,
                "Date Range Picker Dialog" to onOpenDateRangePicker,
                "Time Picker Dialog" to onOpenTimePicker
            )
        ) { _, position, (label, action) ->
            VittifyPreferenceRow(
                title = label,
                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Schedule),
                badgeTone = VittifyBadgeTone.PURPLE,
                position = position,
                onClick = action
            )
        }
    }
}

@Composable
private fun FeedbackAndChartsShowcase() {
    val spacing = VittifyTheme.spacing
    var stateMode by remember { mutableStateOf(VittifyStateMode.Empty) }
    var currentStep by remember { mutableIntStateOf(2) }
    var showSkeleton by remember { mutableStateOf(true) }

    val chartPoints = remember {
        val now = LocalDateTime.now()
        persistentListOf(
            VittifyChartPoint(now.minusDays(6), BigDecimal("41000")),
            VittifyChartPoint(now.minusDays(5), BigDecimal("43200")),
            VittifyChartPoint(now.minusDays(4), BigDecimal("39800")),
            VittifyChartPoint(now.minusDays(3), BigDecimal("45500")),
            VittifyChartPoint(now.minusDays(2), BigDecimal("46100")),
            VittifyChartPoint(now.minusDays(1), BigDecimal("44900")),
            VittifyChartPoint(now, BigDecimal("48250"))
        )
    }
    val heatmapCounts = remember {
        val today = LocalDate.now()
        (0..40).associate { offset ->
            today.minusDays(offset.toLong()) to ((offset * 3) % 5)
        }.toImmutableMap()
    }

    Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
        VittifySectionHeader(
            title = "Feedback, Skeletons & Charts",
            subtitle = "Toasts, state views, loaders, progress bars, chart & heatmap"
        )

        VittifyPlatter {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                Text(
                    text = "Global Toasts (Tap to trigger)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                ) {
                    VittifyButton(
                        text = "Success",
                        onClick = { ToastManager.showSuccess("Transaction saved") },
                        variant = VittifyButtonVariant.Tonal,
                        size = VittifyButtonSize.Compact,
                        modifier = Modifier.weight(1f)
                    )
                    VittifyButton(
                        text = "Warning",
                        onClick = { ToastManager.showWarning("Budget at 85%") },
                        variant = VittifyButtonVariant.Tonal,
                        size = VittifyButtonSize.Compact,
                        modifier = Modifier.weight(1f)
                    )
                    VittifyButton(
                        text = "Error",
                        onClick = { ToastManager.showError("Could not sync SMS") },
                        variant = VittifyButtonVariant.Destructive,
                        size = VittifyButtonSize.Compact,
                        modifier = Modifier.weight(1f)
                    )
                }
                VittifyToastCard(
                    toast = ToastData(message = "Inline Toast Card Preview", type = ToastType.SUCCESS),
                    actionLabel = "Undo",
                    onAction = { ToastManager.show("Undone") },
                    onDismiss = {}
                )
            }
        }

        VittifyPlatter {
            VittifyStepProgressBar(
                currentStep = currentStep,
                totalSteps = 5,
                stepTitle = "Step Progress Indicator",
                trailingAction = {
                    VittifyButton(
                        text = if (currentStep < 5) "Next" else "Reset",
                        onClick = { currentStep = if (currentStep < 5) currentStep + 1 else 1 },
                        variant = VittifyButtonVariant.Text,
                        size = VittifyButtonSize.Compact
                    )
                }
            )
            Spacer(modifier = Modifier.height(spacing.compact))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                VittifyLoadingIndicator()
                VittifyCircularProgress(progress = 0.65f)
            }
            Spacer(modifier = Modifier.height(spacing.compact))
            VittifyLinearProgress(progress = 0.72f)
        }

        VittifyPlatter {
            VittifySegmentedSwitcher(
                options = persistentListOf(
                    VittifySwitcherOption(VittifyStateMode.Empty, "Empty"),
                    VittifySwitcherOption(VittifyStateMode.Error, "Error"),
                    VittifySwitcherOption(VittifyStateMode.PermissionRequired, "Permission")
                ),
                selected = stateMode,
                onSelect = { stateMode = it }
            )
            VittifyStateView(
                mode = stateMode,
                title = when (stateMode) {
                    VittifyStateMode.Empty -> "No transactions yet"
                    VittifyStateMode.Error -> "We couldn't read this message yet"
                    VittifyStateMode.PermissionRequired -> "SMS permission needed"
                },
                message = when (stateMode) {
                    VittifyStateMode.Empty -> "Your spending story starts here."
                    VittifyStateMode.Error -> "Try scanning again in a moment."
                    VittifyStateMode.PermissionRequired -> "Grant read-only SMS access to auto-track bank alerts on-device."
                },
                actionLabel = when (stateMode) {
                    VittifyStateMode.Empty -> "Add transaction"
                    VittifyStateMode.Error -> "Try again"
                    VittifyStateMode.PermissionRequired -> "Grant access"
                },
                onAction = { ToastManager.show("State CTA tapped") }
            )
        }

        VittifySectionHeader(
            title = "Structural Skeletons",
            actionLabel = if (showSkeleton) "Show Hero" else "Show Rows",
            onActionClick = { showSkeleton = !showSkeleton }
        )
        if (showSkeleton) {
            VittifyTransactionPlatterSkeleton(count = 3)
        } else {
            VittifyDetailHeroSkeleton()
        }

        VittifyPlatter {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                Text("Progress Thresholds (55%, 85%, 100%)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                VittifyProgressBar(progress = 0.55f)
                VittifyProgressBar(progress = 0.85f)
                VittifyProgressBar(progress = 1.0f)
            }
        }

        VittifyBalanceChart(points = chartPoints, currencyCode = "INR")
        VittifyHeatmap(countsByDate = heatmapCounts)
    }
}
