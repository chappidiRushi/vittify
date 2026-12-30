package com.reddy.vittify.presentation.ui.features.transactions

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.MoreVert
import com.reddy.vittify.data.database.entity.TransactionEntity
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.presentation.common.TimePeriod
import com.reddy.vittify.presentation.effects.rememberOverscrollFlingBehavior
import com.reddy.vittify.presentation.navigation.LocalBottomNavPadding
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifySnackbarHost
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.feedback.VittifyTransactionPlatterSkeleton
import com.reddy.vittify.presentation.ui.components.feedback.VittifyTransactionTotalsSkeleton
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyStatStrip
import com.reddy.vittify.presentation.ui.components.financial.VittifyTransactionRow
import com.reddy.vittify.presentation.ui.components.foundation.VittifyListAction
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySelectableList
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.inputs.VittifySearchBar
import com.reddy.vittify.presentation.ui.components.overlays.VittifyConfirmDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDateRangePickerDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenu
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenuList
import com.reddy.vittify.presentation.ui.components.overlays.VittifyMenuAction
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionOption
import com.reddy.vittify.presentation.ui.icons.Bag
import com.reddy.vittify.presentation.ui.icons.BagTimer
import com.reddy.vittify.presentation.ui.icons.Folder2
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.Menu
import com.reddy.vittify.presentation.ui.icons.ReceiptItem
import com.reddy.vittify.presentation.ui.icons.Search
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.DateRangeUtils
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch

private const val ACTION_DELETE_SELECTED = "delete_selected"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    initialCategory: String? = null,
    initialMerchant: String? = null,
    initialPeriod: String? = null,
    initialCurrency: String? = null,
    initialType: String? = null,
    initialTagId: Long? = null,
    focusSearch: Boolean = false,
    transactionsViewModel: TransactionsViewModel = hiltViewModel(),
    onTransactionClick: (Long, String) -> Unit = { _, _ -> },
    onNavigateToArchivedTransactions: () -> Unit = {}
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val motion = VittifyTheme.motion
    val density = LocalDensity.current

    val uiState by transactionsViewModel.uiState.collectAsStateWithLifecycle()
    val listState by transactionsViewModel.listState.collectAsStateWithLifecycle()
    val searchQuery by transactionsViewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedPeriod by transactionsViewModel.selectedPeriod.collectAsStateWithLifecycle()
    val categoryFilter by transactionsViewModel.categoryFilter.collectAsStateWithLifecycle()
    val deletedTransaction by transactionsViewModel.deletedTransaction.collectAsStateWithLifecycle()
    val sortOption by transactionsViewModel.sortOption.collectAsStateWithLifecycle()
    val customDateRange by transactionsViewModel.customDateRange.collectAsStateWithLifecycle()
    val deletedTransactions by transactionsViewModel.deletedTransactions.collectAsStateWithLifecycle()
    val activeFilterCount by transactionsViewModel.activeFilterCount.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showMainMenu by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showDateRangePicker by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var transactionPendingHardDelete by remember { mutableStateOf<TransactionEntity?>(null) }

    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val lazyListState = rememberSaveable(saver = LazyListState.Saver) {
        LazyListState()
    }
    val collapseThresholdPx = with(density) { sizes.smallFabSize.roundToPx() }
    val isCollapsed by remember(collapseThresholdPx) {
        derivedStateOf {
            lazyListState.firstVisibleItemIndex > 0 ||
                lazyListState.firstVisibleItemScrollOffset > collapseThresholdPx
        }
    }

    val timePeriods = remember { TimePeriod.entries }
    val customRangeLabel = remember(customDateRange) {
        DateRangeUtils.formatDateRange(customDateRange)
    }

    val routeKey = listOf(
        initialCategory,
        initialMerchant,
        initialPeriod,
        initialCurrency,
        initialType,
        initialTagId?.toString()
    ).joinToString("|")
    val hasRouteFilters = initialCategory != null ||
        initialMerchant != null ||
        initialPeriod != null ||
        initialCurrency != null ||
        initialType != null ||
        initialTagId != null
    var lastAppliedRouteKey by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(routeKey) {
        transactionsViewModel.startLoading()
        if (lastAppliedRouteKey == null) {
            lastAppliedRouteKey = routeKey
            transactionsViewModel.applyInitialFilters(
                initialCategory,
                initialMerchant,
                initialPeriod,
                initialCurrency,
                initialType,
                initialTagId
            )
        } else if (hasRouteFilters && lastAppliedRouteKey != routeKey) {
            lastAppliedRouteKey = routeKey
            transactionsViewModel.applyNavigationFilters(
                initialCategory,
                initialMerchant,
                initialPeriod,
                initialCurrency,
                initialType,
                initialTagId
            )
        }
    }

    val deletedMsg = stringResource(R.string.transaction_deleted)
    val undoLabel = stringResource(R.string.undo)

    LaunchedEffect(deletedTransaction) {
        val transaction = deletedTransaction ?: return@LaunchedEffect
        transactionsViewModel.clearDeletedTransaction()
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = deletedMsg,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                transactionsViewModel.undoDeleteTransaction(transaction)
            }
        }
    }

    LaunchedEffect(deletedTransactions) {
        val transactions = deletedTransactions ?: return@LaunchedEffect
        transactionsViewModel.clearDeletedTransactions()
        val msg = context.getString(R.string.transactions_deleted_format, transactions.size)
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                transactionsViewModel.undoDeleteTransactions(transactions)
            }
        }
    }

    LaunchedEffect(focusSearch) {
        if (focusSearch) {
            searchFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    DisposableEffect(Unit) {
        onDispose { snackbarHostState.currentSnackbarData?.dismiss() }
    }

    BackHandler(enabled = listState.isSelectionMode) {
        transactionsViewModel.updateListState(listState.exitSelection())
    }

    val filtersLbl = stringResource(R.string.filters)
    val sortLbl = stringResource(R.string.sort)
    val archivedLbl = stringResource(R.string.archived_transactions)
    val deleteLbl = stringResource(R.string.delete)

    val menuActions = remember(filtersLbl, sortLbl, archivedLbl) {
        persistentListOf(
            VittifyMenuAction(
                text = filtersLbl,
                icon = Iconax.Folder2,
                onClick = { showFilterSheet = true }
            ),
            VittifyMenuAction(
                text = sortLbl,
                icon = Iconax.Menu,
                onClick = { showSortSheet = true }
            ),
            VittifyMenuAction(
                text = archivedLbl,
                icon = Iconax.BagTimer,
                onClick = onNavigateToArchivedTransactions
            )
        )
    }

    val customListActions = remember(deleteLbl) {
        persistentListOf(
            VittifyListAction(
                id = ACTION_DELETE_SELECTED,
                label = deleteLbl,
                icon = Iconax.Bag,
                isDestructive = true
            )
        )
    }

    val searchPlaceholder = if (categoryFilter.isNotEmpty()) {
        stringResource(R.string.search_in_categories_format, categoryFilter.joinToString(", "))
    } else {
        stringResource(R.string.search_transactions)
    }

    VittifyScreenScaffold(
        scrollBehavior = scrollBehavior,
        containerColor = Color.Transparent,
        topBar = {
            VittifyTopAppBar(
                scrollBehavior = scrollBehavior,
                mode = VittifyTopBarMode.Standard(
                    title = stringResource(R.string.transactions),
                    showBackButton = false
                )
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
            ) {
                VittifySearchBar(
                    query = searchQuery,
                    onQueryChange = transactionsViewModel::updateSearchQuery,
                    placeholder = searchPlaceholder,
                    leadingIcon = Iconax.Search,
                    focusRequester = searchFocusRequester,
                    isCompact = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.standard)
                        .padding(top = spacing.hairline),
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            VittifyIconButton(
                                icon = Iconax.Folder2,
                                contentDescription = filtersLbl,
                                variant = if (activeFilterCount > 0) {
                                    VittifyIconButtonVariant.Tonal
                                } else {
                                    VittifyIconButtonVariant.Standard
                                },
                                tintOverride = if (activeFilterCount > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    null
                                },
                                onClick = { showFilterSheet = true }
                            )
                            Box {
                                VittifyIconButton(
                                    icon = Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(R.string.more_options),
                                    variant = VittifyIconButtonVariant.Standard,
                                    onClick = { showMainMenu = true }
                                )
                                VittifyDropdownMenu(
                                    expanded = showMainMenu,
                                    onDismissRequest = { showMainMenu = false }
                                ) {
                                    VittifyDropdownMenuList(
                                        actions = menuActions,
                                        onDismiss = { showMainMenu = false }
                                    )
                                }
                            }
                        }
                    }
                )

                AnimatedVisibility(
                    visible = !isCollapsed,
                    enter = if (motion.reducedMotion) fadeIn() else expandVertically() + fadeIn(),
                    exit = if (motion.reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
                ) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = spacing.tight),
                        contentPadding = PaddingValues(horizontal = spacing.standard),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item(key = "chip_filters") {
                            VittifyChip(
                                label = if (activeFilterCount > 0) "$filtersLbl ($activeFilterCount)" else filtersLbl,
                                variant = VittifyChipVariant.Filter,
                                selected = activeFilterCount > 0,
                                leadingIcon = Iconax.Folder2,
                                compact = true,
                                onClick = { showFilterSheet = true }
                            )
                        }

                        item(key = "chip_sort") {
                            VittifyChip(
                                label = stringResource(sortOption.labelRes),
                                variant = VittifyChipVariant.Filter,
                                selected = sortOption != SortOption.DATE_NEWEST,
                                leadingIcon = Icons.AutoMirrored.Rounded.Sort,
                                compact = true,
                                onClick = { showSortSheet = true }
                            )
                        }

                        items(timePeriods, key = { it.name }) { period ->
                            val isPeriodSelected = if (period == TimePeriod.CUSTOM) {
                                selectedPeriod == period && customDateRange != null
                            } else {
                                selectedPeriod == period
                            }
                            val label = if (period == TimePeriod.CUSTOM && customRangeLabel != null) {
                                customRangeLabel
                            } else {
                                stringResource(period.labelRes)
                            }
                            VittifyChip(
                                label = label,
                                variant = VittifyChipVariant.Filter,
                                selected = isPeriodSelected,
                                compact = true,
                                onClick = {
                                    if (period == TimePeriod.CUSTOM) {
                                        showDateRangePicker = true
                                    } else {
                                        transactionsViewModel.selectPeriod(period)
                                    }
                                }
                            )
                        }

                        item(key = "chip_archived") {
                            VittifyChip(
                                label = archivedLbl,
                                variant = VittifyChipVariant.Action,
                                leadingIcon = Iconax.BagTimer,
                                compact = true,
                                onClick = onNavigateToArchivedTransactions
                            )
                        }
                    }
                }

                val hasResettableFilters = searchQuery.isNotEmpty() ||
                    activeFilterCount > 0 ||
                    selectedPeriod != TimePeriod.THIS_MONTH
                val emptyTitle = when {
                    searchQuery.isNotEmpty() -> stringResource(R.string.no_transactions_matching_format, searchQuery)
                    selectedPeriod != TimePeriod.ALL -> stringResource(
                        R.string.no_transactions_for_format,
                        stringResource(selectedPeriod.labelRes).lowercase()
                    )
                    else -> stringResource(R.string.no_transactions_yet)
                }
                val emptyMessage = if (hasResettableFilters) {
                    stringResource(R.string.global_search_no_results_tip)
                } else {
                    stringResource(R.string.sync_sms_to_see_transactions)
                }

                val isDateGrouped = sortOption == SortOption.DATE_NEWEST || sortOption == SortOption.DATE_OLDEST
                VittifySelectableList(
                    groups = uiState.listGroups,
                    state = listState,
                    onStateChange = transactionsViewModel::updateListState,
                    modifier = Modifier.weight(1f),
                    isLoading = uiState.isLoading,
                    isScrollable = true,
                    collapsibleGroups = isDateGrouped,
                    showGroupHeaders = isDateGrouped,
                    alwaysShowToolbar = false,
                    customActions = customListActions,
                    onCustomAction = { action, _ ->
                        if (action.id == ACTION_DELETE_SELECTED) {
                            showDeleteConfirmation = true
                        }
                    },
                    lazyListState = lazyListState,
                    flingBehavior = rememberOverscrollFlingBehavior { lazyListState },
                    itemContentType = { "transaction" },
                    contentPadding = PaddingValues(
                        horizontal = spacing.standard,
                        vertical = spacing.micro
                    ),
                    headerContent = {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
                            VittifyStatStrip(stats = uiState.totalsStats)
                            val countText = if (uiState.totals.transactionCount == 1) {
                                "1 transaction"
                            } else {
                                "${uiState.totals.transactionCount} transactions"
                            }
                            Text(
                                text = countText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = spacing.micro)
                            )
                        }
                    },
                    footerContent = {
                        Spacer(modifier = Modifier.height(sizes.bottomBarHeight + spacing.hero))
                    },
                    loadingContent = {
                        VittifyTransactionTotalsSkeleton()
                        VittifyTransactionPlatterSkeleton(count = 5)
                    },
                    emptyContent = {
                        VittifyPlatter(modifier = Modifier.fillMaxWidth()) {
                            VittifyStateView(
                                title = emptyTitle,
                                message = emptyMessage,
                                mode = VittifyStateMode.Empty,
                                icon = Iconax.ReceiptItem,
                                actionLabel = if (hasResettableFilters) stringResource(R.string.reset) else null,
                                onAction = if (hasResettableFilters) {
                                    { transactionsViewModel.resetFilters() }
                                } else null
                            )
                        }
                    }
                ) { (transaction, rowModel), id, position, isSelectionMode, isSelected, onToggleSelection, onRangeSelect ->
                    VittifyTransactionRow(
                        model = rowModel,
                        position = position,
                        isSelectionMode = isSelectionMode,
                        isSelected = isSelected,
                        onClick = { onTransactionClick(id, "transaction_$id") },
                        onSelectionToggle = onToggleSelection,
                        onLongClick = {
                            val nextState = if (listState.isSelectionMode) {
                                onRangeSelect()
                                return@VittifyTransactionRow
                            } else {
                                listState.enterSelection(id)
                            }
                            transactionsViewModel.updateListState(nextState)
                        },
                        onDuplicate = if (transaction.transactionType.isBalanceMarker()) null else {
                            { transactionsViewModel.duplicateTransaction(transaction) }
                        },
                        onDelete = { transactionsViewModel.deleteTransaction(transaction) },
                        onHardDelete = { transactionPendingHardDelete = transaction },
                        onReport = {
                            val reportUrl = transactionsViewModel.getReportUrl(transaction)
                            context.startActivity(Intent(Intent.ACTION_VIEW, reportUrl.toUri()))
                        }
                    )
                }
            }

            VittifySnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = LocalBottomNavPadding.current)
            )
        }
    }

    if (showDateRangePicker) {
        VittifyDateRangePickerDialog(
            initialStartDate = customDateRange?.first,
            initialEndDate = customDateRange?.second,
            confirmLabel = stringResource(R.string.apply),
            dismissLabel = stringResource(R.string.cancel),
            onDismiss = { showDateRangePicker = false },
            onConfirm = { startDate, endDate ->
                transactionsViewModel.setCustomDateRange(startDate, endDate)
                showDateRangePicker = false
            }
        )
    }

    if (showSortSheet) {
        val sortOptions = SortOption.entries.map { option ->
            VittifySelectionOption(
                key = option,
                title = stringResource(option.labelRes),
                iconSpec = VittifyIconSpec.Vector(option.optionIcon())
            )
        }.toImmutableList()

        VittifySelectionBottomSheet(
            title = sortLbl,
            options = sortOptions,
            selectedKeys = persistentSetOf(sortOption),
            searchable = false,
            onSingleSelect = { selected -> transactionsViewModel.setSortOption(selected) },
            onDismiss = { showSortSheet = false }
        )
    }

    if (showDeleteConfirmation) {
        val count = listState.selectedKeys.size
        VittifyConfirmDialog(
            title = stringResource(R.string.delete_selected),
            message = "Delete $count selected transaction(s)?",
            confirmLabel = deleteLbl,
            dismissLabel = stringResource(R.string.cancel),
            tone = VittifyDialogTone.Destructive,
            onDismiss = { showDeleteConfirmation = false },
            onConfirm = {
                transactionsViewModel.deleteSelectedTransactions()
                showDeleteConfirmation = false
            }
        )
    }

    if (showFilterSheet) {
        TransactionsFilterBottomSheet(
            viewModel = transactionsViewModel,
            onDismiss = { showFilterSheet = false }
        )
    }

    transactionPendingHardDelete?.let { tx ->
        VittifyConfirmDialog(
            title = stringResource(R.string.delete_archived_single_title),
            message = stringResource(R.string.delete_archived_single_desc),
            confirmLabel = deleteLbl,
            dismissLabel = stringResource(R.string.cancel),
            tone = VittifyDialogTone.Destructive,
            onDismiss = { transactionPendingHardDelete = null },
            onConfirm = {
                transactionsViewModel.hardDeleteTransaction(tx)
                transactionPendingHardDelete = null
            }
        )
    }
}
