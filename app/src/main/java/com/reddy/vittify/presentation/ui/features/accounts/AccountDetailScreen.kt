package com.reddy.vittify.presentation.ui.features.accounts

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.sync.ViewMode
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.common.mappers.mapAccountToCardModel
import com.reddy.vittify.presentation.common.mappers.mapTransactionToRowModel
import com.reddy.vittify.presentation.effects.rememberOverscrollFlingBehavior
import com.reddy.vittify.presentation.navigation.TransactionDetail
import com.reddy.vittify.presentation.navigation.safeNavigate
import com.reddy.vittify.presentation.navigation.safePopBackStack
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipItem
import com.reddy.vittify.presentation.ui.components.buttons.VittifyFilterChipRow
import com.reddy.vittify.presentation.ui.components.charts.VittifyBalanceChart
import com.reddy.vittify.presentation.ui.components.feedback.VittifyAccountCardSkeleton
import com.reddy.vittify.presentation.ui.components.feedback.VittifySnackbarHost
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.feedback.VittifyTransactionPlatterSkeleton
import com.reddy.vittify.presentation.ui.components.feedback.VittifyTransactionTotalsSkeleton
import com.reddy.vittify.presentation.ui.components.financial.TransactionRowUiModel
import com.reddy.vittify.presentation.ui.components.financial.VittifyAccountCard
import com.reddy.vittify.presentation.ui.components.financial.VittifyStatItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyStatStrip
import com.reddy.vittify.presentation.ui.components.financial.VittifyTransactionRow
import com.reddy.vittify.presentation.ui.components.foundation.VittifyFoldableSection
import com.reddy.vittify.presentation.ui.components.foundation.VittifyListAction
import com.reddy.vittify.presentation.ui.components.foundation.VittifyListGroup
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifySelectableList
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifyConfirmDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import java.time.LocalDate
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch

private const val ACTION_ARCHIVE_SELECTED = "archive_selected"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SharedTransitionScope.AccountDetailScreen(
    navController: NavController,
    bankName: String = "",
    accountLast4: String = "",
    accountId: String = "",
    accountDetailViewModel: AccountDetailViewModel = hiltViewModel(),
    animatedContentScope: AnimatedVisibilityScope? = null
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val scope = rememberCoroutineScope()

    val uiState by accountDetailViewModel.uiState.collectAsState()
    val selectedDateRange by accountDetailViewModel.selectedDateRange.collectAsState()
    val listState by accountDetailViewModel.listState.collectAsStateWithLifecycle()
    val deletedTransaction by accountDetailViewModel.deletedTransaction.collectAsStateWithLifecycle()
    val deletedTransactions by accountDetailViewModel.deletedTransactions.collectAsStateWithLifecycle()
    val categoriesMap by accountDetailViewModel.categoriesMap.collectAsStateWithLifecycle()
    val subcategoriesMap by accountDetailViewModel.subcategoriesMap.collectAsStateWithLifecycle()

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val lazyListState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    var chartExpanded by remember { mutableStateOf(false) }
    var transactionPendingHardDelete by remember { mutableStateOf<TransactionEntity?>(null) }

    val deletedMsg = stringResource(R.string.transaction_deleted)
    val undoLabel = stringResource(R.string.undo)

    LaunchedEffect(deletedTransaction) {
        val tx = deletedTransaction ?: return@LaunchedEffect
        accountDetailViewModel.clearDeletedTransaction()
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = deletedMsg,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                accountDetailViewModel.undoDeleteTransaction(tx)
            }
        }
    }

    LaunchedEffect(deletedTransactions) {
        val txs = deletedTransactions ?: return@LaunchedEffect
        accountDetailViewModel.clearDeletedTransactions()
        val msg = context.getString(R.string.transactions_deleted_format, txs.size)
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                accountDetailViewModel.undoDeleteTransactions(txs)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { snackbarHostState.currentSnackbarData?.dismiss() }
    }

    BackHandler(enabled = listState.isSelectionMode) {
        accountDetailViewModel.updateListState(listState.exitSelection())
    }

    val rangeLabels = remember {
        mapOf(
            DateRange.LAST_7_DAYS to R.string.range_last_7_days,
            DateRange.LAST_30_DAYS to R.string.range_last_30_days,
            DateRange.LAST_3_MONTHS to R.string.range_last_3_months,
            DateRange.LAST_6_MONTHS to R.string.range_last_6_months,
            DateRange.LAST_YEAR to R.string.range_last_year,
            DateRange.ALL_TIME to R.string.range_all_time
        )
    }

    val rangeChipItems = DateRange.entries.map { range ->
        VittifyChipItem(
            key = range,
            label = stringResource(rangeLabels[range] ?: R.string.range_all_time),
            selected = selectedDateRange == range
        )
    }.toImmutableList()

    val accountsMap = remember(uiState.currentBalance) {
        uiState.currentBalance?.let { mapOf(it.id to it) } ?: emptyMap()
    }

    val chartPoints = remember(uiState.balanceChartData) {
        uiState.balanceChartData.toImmutableList()
    }

    val incomeLabel = stringResource(R.string.income)
    val expenseLabel = stringResource(R.string.expenses)
    val netLabel = stringResource(R.string.net_balance)
    val summaryStats = remember(uiState.totalIncome, uiState.totalExpenses, uiState.netBalance, uiState.primaryCurrency, incomeLabel, expenseLabel, netLabel) {
        persistentListOf(
            VittifyStatItem(
                label = incomeLabel,
                money = MoneyFormatter.format(uiState.totalIncome, uiState.primaryCurrency, FinancialTone.INCOME, showDirection = true)
            ),
            VittifyStatItem(
                label = expenseLabel,
                money = MoneyFormatter.format(uiState.totalExpenses, uiState.primaryCurrency, FinancialTone.EXPENSE, showDirection = true)
            ),
            VittifyStatItem(
                label = netLabel,
                money = MoneyFormatter.format(uiState.netBalance, uiState.primaryCurrency, FinancialTone.NEUTRAL)
            )
        )
    }

    val todayLabel = stringResource(R.string.today_lbl)
    val yesterdayLabel = stringResource(R.string.yesterday_lbl)
    val thisWeekLabel = stringResource(R.string.this_week_lbl)
    val earlierLabel = stringResource(R.string.earlier_lbl)

    val listGroups = remember(
        uiState.transactions,
        categoriesMap,
        subcategoriesMap,
        accountsMap,
        uiState.convertedAmounts,
        uiState.splitTransactionIds,
        uiState.baseCurrency,
        todayLabel,
        yesterdayLabel,
        thisWeekLabel,
        earlierLabel
    ) {
        if (uiState.transactions.isEmpty()) {
            persistentListOf()
        } else {
            val today = LocalDate.now()
            val yesterday = today.minusDays(1)
            val weekStart = today.minusDays(7)
            val grouped = linkedMapOf<String, MutableList<Pair<TransactionEntity, TransactionRowUiModel>>>()
            uiState.transactions.forEach { tx ->
                val date = tx.dateTime.toLocalDate()
                val groupTitle = when {
                    date == today -> todayLabel
                    date == yesterday -> yesterdayLabel
                    date.isAfter(weekStart) -> thisWeekLabel
                    else -> earlierLabel
                }
                val rowModel = mapTransactionToRowModel(
                    context = context,
                    transaction = tx,
                    categoriesMap = categoriesMap,
                    subcategoriesMap = subcategoriesMap,
                    accountsMap = accountsMap,
                    convertedAmounts = uiState.convertedAmounts,
                    splitTransactionIds = uiState.splitTransactionIds,
                    baseCurrency = uiState.baseCurrency,
                    isCoupleTrackingEnabled = false,
                    activeViewMode = ViewMode.PERSONAL,
                    myUserId = "",
                    partnerName = null
                )
                grouped.getOrPut(groupTitle) { mutableListOf() }.add(tx to rowModel)
            }
            grouped.map { (title, items) ->
                VittifyListGroup<String, Long, Pair<TransactionEntity, TransactionRowUiModel>>(
                    id = title,
                    title = title,
                    items = items.toImmutableList(),
                    keyOf = { it.first.id },
                    badgeText = items.size.toString()
                )
            }.toImmutableList()
        }
    }

    val customListActions = remember {
        persistentListOf(
            VittifyListAction(
                id = ACTION_ARCHIVE_SELECTED,
                label = "Archive",
                icon = Icons.Rounded.Archive
            )
        )
    }

    val sharedModifier = if (animatedContentScope != null) {
        Modifier
            .sharedBounds(
                rememberSharedContentState(key = "account_${bankName}_${accountLast4}"),
                animatedVisibilityScope = animatedContentScope,
                boundsTransform = { _, _ ->
                    spring(
                        stiffness = Spring.StiffnessLow,
                        dampingRatio = Spring.DampingRatioLowBouncy
                    )
                },
                resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.Fit, Alignment.Center)
            )
            .skipToLookaheadSize()
    } else {
        Modifier
    }

    Box(modifier = Modifier.fillMaxSize().then(sharedModifier)) {
        VittifyScreenScaffold(
            scrollBehavior = scrollBehavior,
            bottomPadding = spacing.none,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            snackbarHost = { VittifySnackbarHost(hostState = snackbarHostState) },
            topBar = {
                VittifyTopAppBar(
                    scrollBehavior = scrollBehavior,
                    mode = VittifyTopBarMode.Standard(
                        title = "",
                        showBackButton = true,
                        onBackClick = { navController.safePopBackStack() }
                    )
                )
            }
        ) { innerPadding ->
            VittifySelectableList(
                groups = listGroups,
                state = listState,
                onStateChange = accountDetailViewModel::updateListState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding()),
                isLoading = uiState.isLoading && uiState.transactions.isEmpty(),
                isScrollable = true,
                collapsibleGroups = true,
                alwaysShowToolbar = false,
                customActions = customListActions,
                onCustomAction = { action, _ ->
                    if (action.id == ACTION_ARCHIVE_SELECTED) {
                        accountDetailViewModel.archiveSelectedTransactions()
                    }
                },
                lazyListState = lazyListState,
                flingBehavior = rememberOverscrollFlingBehavior { lazyListState },
                itemContentType = { "transaction" },
                contentPadding = PaddingValues(
                    start = spacing.standard,
                    end = spacing.standard,
                    top = spacing.micro,
                    bottom = innerPadding.calculateBottomPadding() + spacing.hero
                ),
                headerContent = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(spacing.compact)
                    ) {
                        val account = uiState.currentBalance
                        if (account != null) {
                            val model = remember(account, context) {
                                mapAccountToCardModel(context, account)
                            }
                            VittifyAccountCard(
                                model = model,
                                isCompactCarouselTile = false
                            )
                        } else if (uiState.isLoading) {
                            VittifyAccountCardSkeleton()
                        }

                        VittifyFilterChipRow(
                            items = rangeChipItems,
                            contentPadding = PaddingValues(horizontal = spacing.none),
                            onItemClick = { item -> accountDetailViewModel.selectDateRange(item.key) }
                        )

                        if (chartPoints.isNotEmpty()) {
                            VittifyPlatter {
                                VittifyFoldableSection(
                                    title = stringResource(R.string.balance_trend),
                                    subtitle = selectedDateRange.getLocalizedLabel(),
                                    leadingIcon = Icons.AutoMirrored.Rounded.ShowChart,
                                    expanded = chartExpanded,
                                    onToggle = { chartExpanded = !chartExpanded }
                                ) {
                                    VittifyBalanceChart(
                                        points = chartPoints,
                                        currencyCode = uiState.primaryCurrency,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        if (uiState.isLoading && uiState.transactions.isEmpty()) {
                            VittifyTransactionTotalsSkeleton()
                        } else {
                            VittifyStatStrip(stats = summaryStats)
                        }

                        VittifySectionHeader(
                            title = stringResource(R.string.transactions_count, uiState.transactions.size)
                        )
                    }
                },
                footerContent = {
                    Spacer(modifier = Modifier.height(spacing.standard))
                },
                loadingContent = {
                    VittifyTransactionPlatterSkeleton(count = 4)
                },
                emptyContent = {
                    VittifyPlatter {
                        VittifyStateView(
                            mode = VittifyStateMode.Empty,
                            title = stringResource(R.string.no_transactions_found),
                            message = stringResource(R.string.transactions_appear_here),
                            icon = Icons.AutoMirrored.Rounded.ReceiptLong
                        )
                    }
                }
            ) { (transaction, rowModel), id, position, isSelectionMode, isSelected, onToggleSelection, onRangeSelect ->
                VittifyTransactionRow(
                    model = rowModel,
                    position = position,
                    isSelectionMode = isSelectionMode,
                    isSelected = isSelected,
                    onClick = {
                        navController.safeNavigate(
                            TransactionDetail(
                                transactionId = transaction.id,
                                sharedElementKey = "transaction_${transaction.id}"
                            )
                        )
                    },
                    onSelectionToggle = onToggleSelection,
                    onLongClick = {
                        val nextState = if (listState.isSelectionMode) {
                            onRangeSelect()
                            return@VittifyTransactionRow
                        } else {
                            listState.enterSelection(id)
                        }
                        accountDetailViewModel.updateListState(nextState)
                    },
                    onDuplicate = if (transaction.transactionType.isBalanceMarker()) null else {
                        { accountDetailViewModel.duplicateTransaction(transaction) }
                    },
                    onDelete = { accountDetailViewModel.archiveTransaction(transaction) },
                    onHardDelete = { transactionPendingHardDelete = transaction }
                )
            }
        }
    }

    transactionPendingHardDelete?.let { tx ->
        VittifyConfirmDialog(
            title = stringResource(R.string.delete_archived_single_title),
            message = stringResource(R.string.delete_archived_single_desc),
            confirmLabel = stringResource(R.string.delete),
            dismissLabel = stringResource(R.string.cancel),
            tone = VittifyDialogTone.Destructive,
            onDismiss = { transactionPendingHardDelete = null },
            onConfirm = {
                accountDetailViewModel.hardDeleteTransaction(tx)
                transactionPendingHardDelete = null
            }
        )
    }
}

@Composable
fun DateRange.getLocalizedLabel(): String = when (this) {
    DateRange.LAST_7_DAYS -> stringResource(R.string.range_last_7_days)
    DateRange.LAST_30_DAYS -> stringResource(R.string.range_last_30_days)
    DateRange.LAST_3_MONTHS -> stringResource(R.string.range_last_3_months)
    DateRange.LAST_6_MONTHS -> stringResource(R.string.range_last_6_months)
    DateRange.LAST_YEAR -> stringResource(R.string.range_last_year)
    DateRange.ALL_TIME -> stringResource(R.string.range_all_time)
}
