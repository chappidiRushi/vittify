package com.reddy.vittify.presentation.ui.features.home

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.data.preferences.HomeWidget
import com.reddy.vittify.data.sync.ViewMode
import com.reddy.vittify.presentation.effects.rememberOverscrollFlingBehavior
import com.reddy.vittify.presentation.navigation.AccountDetail
import com.reddy.vittify.presentation.navigation.AddTransaction
import com.reddy.vittify.presentation.navigation.AiSettings
import com.reddy.vittify.presentation.navigation.Analytics
import com.reddy.vittify.presentation.navigation.Categories
import com.reddy.vittify.presentation.navigation.CloudBackup
import com.reddy.vittify.presentation.navigation.CoupleTracker
import com.reddy.vittify.presentation.navigation.Home
import com.reddy.vittify.presentation.navigation.LocalBottomNavPadding
import com.reddy.vittify.presentation.navigation.ManageAccounts
import com.reddy.vittify.presentation.navigation.NotificationSettings
import com.reddy.vittify.presentation.navigation.PdfReport
import com.reddy.vittify.presentation.navigation.Profile
import com.reddy.vittify.presentation.navigation.Rules
import com.reddy.vittify.presentation.navigation.Settings
import com.reddy.vittify.presentation.navigation.SmsSettings
import com.reddy.vittify.presentation.navigation.SyncSms
import com.reddy.vittify.presentation.navigation.UnrecognizedSms
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifySnackbarHost
import com.reddy.vittify.presentation.ui.components.financial.VittifyProfileAvatar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.inputs.VittifySearchBar
import com.reddy.vittify.presentation.ui.components.overlays.VittifyActionSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifyConfirmDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.presentation.ui.components.overlays.VittifyMenuAction
import com.reddy.vittify.presentation.ui.features.globalsearch.GlobalSearchResultsOverlay
import com.reddy.vittify.presentation.ui.features.globalsearch.GlobalSearchViewModel
import com.reddy.vittify.presentation.ui.features.sync.LedgerLensPill
import com.reddy.vittify.presentation.ui.features.sync.LedgerLensState
import com.reddy.vittify.presentation.ui.icons.Convertshape2
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.Setting2
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.util.ToastManager
import com.reddy.vittify.presentation.ui.util.ToastType
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    homeViewModel: HomeViewModel = hiltViewModel(),
    globalSearchViewModel: GlobalSearchViewModel = hiltViewModel(),
    isNormalNav: Boolean = true,
    onNavigate: (Any) -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onNavigateToTransactions: () -> Unit = {},
    onNavigateToTransactionsWithSearch: () -> Unit = {},
    onNavigateToSubscriptions: () -> Unit = {},
    onNavigateToBudgets: (Long?) -> Unit = {},
    onTransactionClick: (Long, String) -> Unit = { _, _ -> }
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes

    val context = LocalContext.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val uiState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val deletedTransaction by homeViewModel.deletedTransaction.collectAsStateWithLifecycle()
    val homeWidgets by homeViewModel.homeWidgets.collectAsStateWithLifecycle()
    val homeShortcuts by homeViewModel.homeShortcuts.collectAsStateWithLifecycle()
    val categoriesMap by homeViewModel.categoriesMap.collectAsStateWithLifecycle()
    val subcategoriesMap by homeViewModel.subcategoriesMap.collectAsStateWithLifecycle()
    val accountsMap by homeViewModel.accountsMap.collectAsStateWithLifecycle()
    val searchQuery by globalSearchViewModel.searchQuery.collectAsStateWithLifecycle()
    val searchUiState by globalSearchViewModel.uiState.collectAsStateWithLifecycle()
    val nlpDraft by homeViewModel.nlpDraft.collectAsStateWithLifecycle()
    val showMoreBottomSheet by homeViewModel.showMoreBottomSheet.collectAsStateWithLifecycle()
    val showEditWidgetsSheet by homeViewModel.showEditWidgetsSheet.collectAsStateWithLifecycle()
    var transactionPendingHardDelete by remember { mutableStateOf<TransactionEntity?>(null) }

    var isSearchActive by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val lazyListState = rememberLazyListState()
    var lastBackPressTime by remember { mutableLongStateOf(0L) }
    val pressBackAgainMsg = stringResource(R.string.press_back_again_to_close)

    val clearAndCloseSearch = {
        isSearchActive = false
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        globalSearchViewModel.clearSearch()
    }

    BackHandler(enabled = isSearchActive) { clearAndCloseSearch() }

    BackHandler(enabled = !isSearchActive) {
        val now = System.currentTimeMillis()
        if (now - lastBackPressTime < 2000L) {
            activity?.finish()
        } else {
            lastBackPressTime = now
            ToastManager.show(pressBackAgainMsg, ToastType.INFO)
        }
    }

    LaunchedEffect(Unit) {
        homeViewModel.refreshAccountBalances()
        (activity as? ComponentActivity)?.let { componentActivity ->
            homeViewModel.checkForAppUpdate(componentActivity, snackbarHostState, scope)
            homeViewModel.checkForInAppReview(componentActivity)
        }
    }

    DisposableEffect(Unit) {
        homeViewModel.refreshHiddenAccounts()
        onDispose {}
    }

    val deletedMessage = stringResource(R.string.transaction_deleted)
    val undoLabel = stringResource(R.string.undo)

    LaunchedEffect(deletedTransaction) {
        val tx = deletedTransaction ?: return@LaunchedEffect
        homeViewModel.clearDeletedTransaction()
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = deletedMessage,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                homeViewModel.undoDeleteTransaction(tx)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { snackbarHostState.currentSnackbarData?.dismiss() }
    }

    LaunchedEffect(nlpDraft) {
        val draft = nlpDraft ?: return@LaunchedEffect
        homeViewModel.clearNlpDraft()
        onNavigate(
            AddTransaction(
                initialTab = 0,
                nlpAmount = draft.amount,
                nlpMerchant = draft.merchant,
                nlpType = draft.type.name,
                nlpBankName = draft.bankName,
                nlpNotes = draft.notes,
                nlpCategory = draft.category,
                nlpSubcategory = draft.subcategory,
                nlpDate = draft.date?.toString()
            )
        )
    }

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            val start = scrollBehavior.state.heightOffset
            val target = scrollBehavior.state.heightOffsetLimit
            if (start != target && target < 0f) {
                animate(
                    initialValue = start,
                    targetValue = target,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ) { value, _ -> scrollBehavior.state.heightOffset = value }
            }
        } else if (lazyListState.firstVisibleItemIndex == 0 && lazyListState.firstVisibleItemScrollOffset == 0) {
            val start = scrollBehavior.state.heightOffset
            if (start < 0f) {
                animate(
                    initialValue = start,
                    targetValue = 0f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ) { value, _ -> scrollBehavior.state.heightOffset = value }
            }
        }
    }

    val effectiveUserName = remember(uiState.userName) {
        uiState.userName.ifBlank { null }?.takeIf { it != "User" }?.substringBefore(" ") ?: "Me"
    }
    val effectivePartnerName = remember(uiState.partnerName) {
        uiState.partnerName?.ifBlank { null }?.substringBefore(" ") ?: "Partner"
    }
    val homeLensState = remember(
        uiState.isCoupleTrackingEnabled,
        uiState.activeViewMode,
        effectiveUserName,
        effectivePartnerName,
        uiState.profileImageUri,
        uiState.profileBackgroundColor,
        uiState.partnerProfileImageUri,
        uiState.partnerProfileBackgroundColor,
        uiState.isPartnerOnline
    ) {
        if (uiState.isCoupleTrackingEnabled) {
            LedgerLensState(
                activeViewMode = uiState.activeViewMode,
                userName = effectiveUserName,
                partnerName = effectivePartnerName,
                userProfileImageUri = uiState.profileImageUri,
                userBackgroundColor = uiState.profileBackgroundColor,
                partnerProfileImageUri = uiState.partnerProfileImageUri,
                partnerBackgroundColor = uiState.partnerProfileBackgroundColor,
                isPartnerOnline = uiState.isPartnerOnline,
                onSelectViewMode = homeViewModel::setViewMode
            )
        } else {
            null
        }
    }
    val partnerStatusDotColor = if (uiState.isPartnerOnline) {
        VittifyTheme.colors.success
    } else {
        MaterialTheme.colorScheme.outline
    }

    val searchPlaceholder = stringResource(R.string.search_transactions)

    VittifyScreenScaffold(
        scrollBehavior = scrollBehavior,
        containerColor = Color.Transparent,
        topBar = {
            VittifyTopAppBar(
                scrollBehavior = scrollBehavior,
                mode = VittifyTopBarMode.HomeSticky(
                    avatarContent = {
                        val showPartnerAvatar = uiState.isCoupleTrackingEnabled && uiState.activeViewMode == ViewMode.PARTNER
                        VittifyProfileAvatar(
                            profileImageUri = if (showPartnerAvatar) uiState.partnerProfileImageUri else uiState.profileImageUri,
                            backgroundColor = if (showPartnerAvatar) uiState.partnerProfileBackgroundColor else uiState.profileBackgroundColor,
                            size = sizes.avatarMd,
                            defaultAvatarRes = if (showPartnerAvatar) R.drawable.avatar_2 else R.drawable.avatar_1,
                            onClick = onNavigateToSettings
                        )
                    },
                    greetingContent = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                if (uiState.isCoupleTrackingEnabled && uiState.activeViewMode == ViewMode.PARTNER) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(spacing.micro)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(sizes.statusDot)
                                                .clip(VittifyTheme.shapes.pill)
                                                .background(partnerStatusDotColor)
                                        )
                                        Text(
                                            text = effectivePartnerName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    Text(
                                        text = uiState.userName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = when {
                                        uiState.isCoupleTrackingEnabled && uiState.activeViewMode == ViewMode.COMBINED ->
                                            "Combined • $effectiveUserName + $effectivePartnerName"
                                        uiState.isCoupleTrackingEnabled && uiState.activeViewMode == ViewMode.PARTNER ->
                                            "Viewing $effectivePartnerName's ledger"
                                        else -> stringResource(resolveGreetingRes())
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.micro)
                            ) {
                                homeLensState?.let { lensState ->
                                    LedgerLensPill(state = lensState)
                                }
                                if (uiState.unreadUpdatesCount > 0) {
                                    VittifyIconButton(
                                        icon = Icons.Rounded.WarningAmber,
                                        contentDescription = stringResource(R.string.unrecognized_messages_title),
                                        variant = VittifyIconButtonVariant.Tonal,
                                        tintOverride = VittifyTheme.colors.warning,
                                        onClick = { onNavigate(UnrecognizedSms) }
                                    )
                                }
                                VittifyIconButton(
                                    icon = Icons.Rounded.NotificationsNone,
                                    contentDescription = stringResource(R.string.notifications),
                                    variant = VittifyIconButtonVariant.Standard,
                                    onClick = { onNavigate(NotificationSettings()) }
                                )
                                if (isNormalNav) {
                                    VittifyIconButton(
                                        icon = Icons.Rounded.MoreVert,
                                        contentDescription = stringResource(R.string.more_options),
                                        variant = VittifyIconButtonVariant.Standard,
                                        onClick = { homeViewModel.openMoreBottomSheet() }
                                    )
                                }
                            }
                        }
                    },
                    searchBarContent = { isCollapsed ->
                        VittifySearchBar(
                            query = searchQuery,
                            onQueryChange = globalSearchViewModel::onQueryChange,
                            placeholder = searchPlaceholder,
                            focusRequester = searchFocusRequester,
                            isCompact = isCollapsed,
                            onFocusChange = { focused ->
                                if (focused) isSearchActive = true
                            },
                            trailingContent = if (isNormalNav && isCollapsed) {
                                {
                                    VittifyIconButton(
                                        icon = Icons.Rounded.MoreVert,
                                        contentDescription = stringResource(R.string.more_options),
                                        variant = VittifyIconButtonVariant.Standard,
                                        onClick = { homeViewModel.openMoreBottomSheet() }
                                    )
                                }
                            } else {
                                null
                            }
                        )
                    }
                )
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier.fillMaxSize(),
                flingBehavior = rememberOverscrollFlingBehavior { lazyListState },
                contentPadding = innerPadding,
                verticalArrangement = Arrangement.spacedBy(spacing.scaledStandard)
            ) {
                homeWidgets.forEach { widgetModel ->
                    if (!widgetModel.isVisible) return@forEach
                    when (widgetModel.widget) {
                        HomeWidget.QUICK_ADD -> item(key = "quick_add") {
                            QuickAddCard(
                                isProcessing = uiState.nlpIsProcessing,
                                parsingMode = uiState.nlpParsingMode,
                                errorMessage = uiState.nlpError,
                                onNavigateToAiSettings = {
                                    homeViewModel.clearNlpError()
                                    onNavigate(AiSettings(targetOptionId = "ai-model"))
                                },
                                onDismissError = { homeViewModel.clearNlpError() },
                                onParseOffline = { homeViewModel.parseNaturalLanguageWithRegex(it) },
                                onSubmit = { homeViewModel.parseNaturalLanguageTransaction(it) }
                            )
                        }

                        HomeWidget.NETWORTH_SUMMARY -> item(key = "net_worth") {
                            NetworthSummaryWidget(
                                uiState = uiState,
                                onCurrencySelected = homeViewModel::selectCurrency
                            )
                        }

                        HomeWidget.FINANCIAL_OVERVIEW -> item(key = "financial_overview") {
                            FinancialOverviewWidget(uiState = uiState)
                        }

                        HomeWidget.TRANSACTION_HEATMAP -> item(key = "transaction_heatmap") {
                            HeatmapDashboardWidget(uiState = uiState)
                        }

                        HomeWidget.BUDGET_CAROUSEL -> if (uiState.activeBudgets.isNotEmpty()) {
                            item(key = "budget_carousel") {
                                BudgetCarouselWidget(
                                    uiState = uiState,
                                    onNavigateToBudgets = onNavigateToBudgets
                                )
                            }
                        }

                        HomeWidget.ACCOUNT_CAROUSEL -> item(key = "account_carousel") {
                            AccountCarouselWidget(
                                uiState = uiState,
                                onManageAccounts = { onNavigate(ManageAccounts) },
                                onAccountClick = { bankName, accountLast4, accountId ->
                                    onNavigate(AccountDetail(bankName = bankName, accountLast4 = accountLast4, accountId = accountId))
                                }
                            )
                        }

                        HomeWidget.UPCOMING_SUBSCRIPTIONS -> if (uiState.upcomingSubscriptions.isNotEmpty()) {
                            item(key = "upcoming_subscriptions") {
                                UpcomingSubscriptionsWidget(
                                    uiState = uiState,
                                    categoriesMap = categoriesMap,
                                    subcategoriesMap = subcategoriesMap,
                                    onClick = onNavigateToSubscriptions
                                )
                            }
                        }

                        HomeWidget.RECENT_TRANSACTIONS -> item(key = "recent_transactions") {
                            RecentTransactionsWidget(
                                uiState = uiState,
                                categoriesMap = categoriesMap,
                                subcategoriesMap = subcategoriesMap,
                                accountsMap = accountsMap,
                                onSearchClick = onNavigateToTransactionsWithSearch,
                                onViewAllClick = onNavigateToTransactions,
                                onTransactionClick = onTransactionClick,
                                onDeleteTransaction = homeViewModel::deleteTransaction,
                                onHardDeleteTransaction = { transactionPendingHardDelete = it },
                                onDuplicateTransaction = homeViewModel::duplicateTransaction
                            )
                        }

                        HomeWidget.SHORTCUTS -> item(key = "home_shortcuts") {
                            HomeShortcutsWidget(
                                activeShortcuts = homeShortcuts,
                                onShortcutClick = { shortcut ->
                                    val target = when (shortcut) {
                                        HomeShortcutItem.PROFILE -> Profile
                                        HomeShortcutItem.BACKUP_SYNC -> CloudBackup()
                                        HomeShortcutItem.ACCOUNTS -> ManageAccounts
                                        HomeShortcutItem.CATEGORIES -> Categories
                                        HomeShortcutItem.BUDGETS -> {
                                            onNavigateToBudgets(null)
                                            null
                                        }
                                        HomeShortcutItem.RULES -> Rules
                                        HomeShortcutItem.ANALYTICS -> Analytics
                                        HomeShortcutItem.SMS -> SmsSettings()
                                        HomeShortcutItem.REPORTS -> PdfReport
                                        HomeShortcutItem.COUPLE -> CoupleTracker
                                        HomeShortcutItem.SCAN_RECEIPT -> AddTransaction(autoScanReceipt = true)
                                    }
                                    if (target != null) onNavigate(target)
                                },
                                onUpdateShortcuts = homeViewModel::updateHomeShortcuts
                            )
                        }
                    }
                }

                item(key = "home_bottom_spacer") {
                    Spacer(modifier = Modifier.height(sizes.bottomBarHeight))
                }
            }

            if (isSearchActive) {
                GlobalSearchResultsOverlay(
                    uiState = searchUiState,
                    onAccountClick = { bankName, accountLast4 ->
                        clearAndCloseSearch()
                        onNavigate(AccountDetail(bankName = bankName, accountLast4 = accountLast4))
                    },
                    onSettingClick = { setting ->
                        clearAndCloseSearch()
                        onNavigate(setting.destination ?: Settings(targetSettingId = setting.targetSettingId))
                    },
                    onTransactionClick = { transactionId ->
                        clearAndCloseSearch()
                        onTransactionClick(transactionId, "HOME")
                    },
                    onPageClick = { destination ->
                        clearAndCloseSearch()
                        if (destination != Home) onNavigate(destination)
                    },
                    contentPadding = innerPadding
                )
            }

            VittifySnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = LocalBottomNavPadding.current)
            )
        }
    }

    if (!uiState.nlpError.isNullOrBlank()) {
        VittifyDialog(
            title = stringResource(R.string.ai_error_title),
            message = uiState.nlpError.orEmpty(),
            tone = VittifyDialogTone.Warning,
            icon = Icons.Rounded.ErrorOutline,
            confirmLabel = stringResource(R.string.change_model),
            dismissLabel = stringResource(R.string.dismiss),
            onDismiss = { homeViewModel.clearNlpError() },
            onConfirm = {
                homeViewModel.clearNlpError()
                onNavigate(AiSettings(targetOptionId = "ai-model"))
            }
        )
    }

    if (showMoreBottomSheet) {
        HomeMoreOptionsSheet(
            onDismiss = { homeViewModel.closeMoreBottomSheet() },
            onAddTransaction = { onNavigate(AddTransaction(initialTab = 0)) },
            onEditWidgets = { homeViewModel.openEditWidgetsSheet() },
            onSyncSms = { onNavigate(SyncSms()) },
            onSyncDevices = { homeViewModel.syncDevices() },
            onManageAccounts = { onNavigate(ManageAccounts) },
            onSettings = onNavigateToSettings
        )
    }

    if (showEditWidgetsSheet) {
        EditWidgetsSheet(
            onDismissRequest = { homeViewModel.closeEditWidgetsSheet() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            widgets = homeWidgets,
            onToggleVisibility = homeViewModel::toggleHomeWidgetVisibility,
            onReorder = homeViewModel::updateWidgetsOrder
        )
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
                homeViewModel.hardDeleteTransaction(tx)
                transactionPendingHardDelete = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeMoreOptionsSheet(
    onDismiss: () -> Unit,
    onAddTransaction: () -> Unit,
    onEditWidgets: () -> Unit,
    onSyncSms: () -> Unit,
    onSyncDevices: () -> Unit,
    onManageAccounts: () -> Unit,
    onSettings: () -> Unit
) {
    val addLbl = stringResource(R.string.add_transaction)
    val editWidgetsLbl = stringResource(R.string.edit_widgets)
    val syncSmsLbl = stringResource(R.string.sync_sms)
    val syncAccountsLbl = stringResource(R.string.sync_accounts)
    val accountsLbl = stringResource(R.string.title_accounts)
    val settingsLbl = stringResource(R.string.settings)

    val actions = remember(addLbl, editWidgetsLbl, syncSmsLbl, syncAccountsLbl, accountsLbl, settingsLbl) {
        persistentListOf(
            VittifyMenuAction(text = addLbl, icon = Icons.Rounded.Add, onClick = onAddTransaction),
            VittifyMenuAction(text = editWidgetsLbl, icon = Iconax.Convertshape2, onClick = onEditWidgets),
            VittifyMenuAction(text = syncSmsLbl, icon = Icons.Rounded.Sync, onClick = onSyncSms),
            VittifyMenuAction(text = syncAccountsLbl, icon = Icons.Rounded.Sync, onClick = onSyncDevices),
            VittifyMenuAction(text = accountsLbl, icon = Icons.Rounded.AccountBalance, onClick = onManageAccounts),
            VittifyMenuAction(text = settingsLbl, icon = Iconax.Setting2, onClick = onSettings)
        )
    }

    VittifyActionSheet(
        title = stringResource(R.string.more_options),
        actions = actions,
        onDismissRequest = onDismiss
    )
}
