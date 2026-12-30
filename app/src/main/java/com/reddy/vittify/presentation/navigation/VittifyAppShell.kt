package com.reddy.vittify.presentation.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.zIndex
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.toRoute
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.preferences.NavigationBarStyle
import com.reddy.vittify.data.sync.ViewMode
import com.reddy.vittify.presentation.ui.components.PlayfulBackgroundCanvas
import com.reddy.vittify.presentation.ui.components.buttons.VittifyFab
import com.reddy.vittify.presentation.ui.components.buttons.VittifyFabSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyFabStack
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherStyle
import com.reddy.vittify.presentation.ui.components.financial.VittifyProfileAvatar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyBottomBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyNavItem
import com.reddy.vittify.presentation.ui.components.foundation.VittifyNavUtilityAction
import com.reddy.vittify.presentation.ui.components.foundation.VittifyNavigationRail
import com.reddy.vittify.presentation.ui.components.foundation.usesNavigationRail
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.components.overlays.VittifyMenuAction
import com.reddy.vittify.presentation.ui.features.add.AddScreen
import com.reddy.vittify.presentation.ui.features.settings.appearance.ThemeUiState
import com.reddy.vittify.presentation.ui.features.sync.CoupleOverlapAvatars
import com.reddy.vittify.presentation.ui.features.sync.rememberCoupleSwitcherOptions
import com.reddy.vittify.presentation.ui.features.transactions.ExportTransactionsDialog
import com.reddy.vittify.presentation.ui.icons.Convertshape2
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.ImportArrow01
import com.reddy.vittify.presentation.ui.icons.Search
import com.reddy.vittify.presentation.ui.icons.Setting2
import com.reddy.vittify.presentation.ui.theme.LocalBaseBackgroundColor
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Narrow, Compose-immutable projection of couple tracking state needed by the global app shell,
 * isolating chrome recomposition from unrelated home dashboard state changes.
 */
@Immutable
data class AppShellCoupleState(
    val isCoupleTrackingEnabled: Boolean = false,
    val activeViewMode: ViewMode = ViewMode.PERSONAL,
    val userName: String = "",
    val partnerName: String? = null,
    val userProfileImageUri: Uri? = null,
    val userProfileBackgroundColor: Color = Color.Transparent,
    val partnerProfileImageUri: Uri? = null,
    val partnerProfileBackgroundColor: Color = Color.Transparent,
    val isPartnerOnline: Boolean = false
)

/**
 * Top-level adaptive application shell hosting navigation chrome, floating actions,
 * couple mode switcher, AddScreen overlay, playful backdrop, and global dialogs.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun VittifyAppShell(
    navController: NavHostController,
    navBackStackEntry: NavBackStackEntry?,
    themeUiState: ThemeUiState,
    coupleState: AppShellCoupleState,
    provideExportTransactions: () -> List<TransactionEntity>,
    showFullResyncDialog: Boolean,
    onDismissFullResyncDialog: () -> Unit,
    onRequestFullResyncDialog: () -> Unit,
    onViewModeSelected: (ViewMode) -> Unit,
    onOpenEditWidgetsSheet: () -> Unit,
    onSyncDevices: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (SharedTransitionScope) -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val motion = VittifyTheme.motion
    val usesRail = VittifyTheme.windowWidthClass.usesNavigationRail()

    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route

    val isSettingsRoute = remember(currentRoute) {
        SETTINGS_ROUTES.any { qualifiedName ->
            currentRoute?.contains(qualifiedName.orEmpty()) == true
        }
    }
    val isSettingsHub = remember(currentRoute) {
        val hubName = Settings::class.qualifiedName.orEmpty()
        currentRoute == hubName ||
            currentRoute?.startsWith("$hubName?") == true ||
            currentRoute?.startsWith("$hubName/") == true
    }
    val showBottomNav = remember(currentRoute, themeUiState.navigationBarStyle, isSettingsHub) {
        BOTTOM_NAV_ROUTES.any { qualifiedName ->
            currentRoute?.contains(qualifiedName.orEmpty()) == true
        } || (themeUiState.navigationBarStyle == NavigationBarStyle.NORMAL && isSettingsHub)
    }

    val isHomeScreen = currentRoute.matchesRoute<Home>()
    val isAnalyticsScreen = currentRoute.matchesRoute<Analytics>()
    val isTransactionsScreen = currentRoute.matchesRoute<Transactions>()
    val isAddTransactionScreen = currentRoute.matchesRoute<AddTransaction>()
    val isSubscriptionsScreen = currentRoute.matchesRoute<Subscriptions>()
    val isBudgetDetailScreen = currentRoute.matchesRoute<BudgetDetail>()
    val isBudgetsScreen = currentRoute.matchesRoute<Budgets>()
    val isManageAccountsScreen = currentRoute.matchesRoute<ManageAccounts>()

    var showExportDialog by remember { mutableStateOf(false) }

    val isFloatingNav = !usesRail && themeUiState.navigationBarStyle == NavigationBarStyle.FLOATING
    val hideFabsForFloatingNav = isFloatingNav && (isHomeScreen || isTransactionsScreen)
    val showFloatingFab = isFloatingNav && (isHomeScreen || isTransactionsScreen || isAnalyticsScreen)

    val showFloatingProfileSwitcher = coupleState.isCoupleTrackingEnabled &&
        !themeUiState.profileSwitcherInFooter &&
        !isHomeScreen &&
        ((showBottomNav && !isSettingsRoute) || isBudgetsScreen || isSubscriptionsScreen || isManageAccountsScreen)

    val bottomNavPadding = if (!usesRail && showBottomNav && themeUiState.navigationBarStyle == NavigationBarStyle.NORMAL) {
        sizes.bottomBarHeight + spacing.standard
    } else {
        spacing.none
    }

    val selectedTab = remember(currentRoute, isSettingsRoute) {
        resolveSelectedBottomNavItem(currentDestination, isSettingsRoute)
    }

    val homeLabel = stringResource(BottomNavItem.Home.titleRes)
    val analyticsLabel = stringResource(BottomNavItem.Analytics.titleRes)
    val transactionsLabel = stringResource(BottomNavItem.Transactions.titleRes)
    val settingsLabel = stringResource(BottomNavItem.Settings.titleRes)

    val fullNavItems: ImmutableList<VittifyNavItem<BottomNavItem>> = remember(
        homeLabel,
        analyticsLabel,
        transactionsLabel,
        settingsLabel
    ) {
        persistentListOf(
            VittifyNavItem(route = BottomNavItem.Home, label = homeLabel, icon = BottomNavItem.Home.icon),
            VittifyNavItem(route = BottomNavItem.Analytics, label = analyticsLabel, icon = BottomNavItem.Analytics.icon),
            VittifyNavItem(route = BottomNavItem.Transactions, label = transactionsLabel, icon = BottomNavItem.Transactions.icon),
            VittifyNavItem(route = BottomNavItem.Settings, label = settingsLabel, icon = BottomNavItem.Settings.icon)
        )
    }

    val floatingNavItems: ImmutableList<VittifyNavItem<BottomNavItem>> = remember(fullNavItems) {
        fullNavItems.take(3).toImmutableList()
    }

    val effectiveUserName = remember(coupleState.userName) {
        coupleState.userName.ifBlank { null }?.takeIf { it != "User" }?.substringBefore(" ") ?: "Me"
    }
    val effectivePartnerName = remember(coupleState.partnerName) {
        coupleState.partnerName?.ifBlank { null }?.substringBefore(" ") ?: "Partner"
    }
    val partnerOnlineDotColor = if (coupleState.isPartnerOnline) {
        VittifyTheme.colors.success
    } else {
        MaterialTheme.colorScheme.outline
    }

    val footerProfileAction = if (themeUiState.profileSwitcherInFooter && coupleState.isCoupleTrackingEnabled) {
        val (label, icon) = when (coupleState.activeViewMode) {
            ViewMode.PERSONAL -> effectiveUserName to Icons.Rounded.Person
            ViewMode.COMBINED -> "Both" to Icons.Rounded.Favorite
            ViewMode.PARTNER -> effectivePartnerName to Icons.Rounded.Favorite
        }
        val footerAvatarSize = if (themeUiState.hidePillIndicator && themeUiState.hideNavigationLabels) {
            sizes.iconXl
        } else {
            sizes.iconLg
        }
        VittifyNavUtilityAction(
            label = label,
            icon = icon,
            contentDescription = label,
            statusDotColor = if (coupleState.activeViewMode == ViewMode.PARTNER) partnerOnlineDotColor else null,
            iconContent = {
                when (coupleState.activeViewMode) {
                    ViewMode.PERSONAL -> VittifyProfileAvatar(
                        profileImageUri = coupleState.userProfileImageUri,
                        backgroundColor = coupleState.userProfileBackgroundColor,
                        size = footerAvatarSize,
                        defaultAvatarRes = R.drawable.avatar_1
                    )
                    ViewMode.COMBINED -> CoupleOverlapAvatars(
                        userProfileImageUri = coupleState.userProfileImageUri,
                        userBackgroundColor = coupleState.userProfileBackgroundColor,
                        partnerProfileImageUri = coupleState.partnerProfileImageUri,
                        partnerBackgroundColor = coupleState.partnerProfileBackgroundColor,
                        avatarSize = sizes.avatarMicro
                    )
                    ViewMode.PARTNER -> VittifyProfileAvatar(
                        profileImageUri = coupleState.partnerProfileImageUri,
                        backgroundColor = coupleState.partnerProfileBackgroundColor,
                        size = footerAvatarSize,
                        defaultAvatarRes = R.drawable.avatar_2
                    )
                }
            },
            onClick = { onViewModeSelected(nextViewMode(coupleState.activeViewMode)) }
        )
    } else {
        null
    }

    val coupleSwitcherOptions = rememberCoupleSwitcherOptions(
        effectiveUserName = effectiveUserName,
        effectivePartnerName = effectivePartnerName,
        userProfileImageUri = coupleState.userProfileImageUri,
        userBackgroundColor = coupleState.userProfileBackgroundColor,
        partnerProfileImageUri = coupleState.partnerProfileImageUri,
        partnerBackgroundColor = coupleState.partnerProfileBackgroundColor,
        isPartnerOnline = coupleState.isPartnerOnline
    )

    val optionsDesc = stringResource(R.string.options_desc)
    val addTransactionLbl = stringResource(R.string.add_transaction)
    val syncSmsLbl = stringResource(R.string.sync_sms)
    val exportLbl = stringResource(R.string.export)
    val searchLbl = stringResource(R.string.search)
    val syncAccountsLbl = stringResource(R.string.sync_accounts)
    val accountsLbl = stringResource(R.string.title_accounts)
    val editWidgetsLbl = stringResource(R.string.edit_widgets)
    val settingsLbl = stringResource(R.string.settings)
    val addSubscriptionLbl = stringResource(R.string.add_subscription)
    val addBudgetLbl = "Add Budget"

    val addFabLongClickActions = remember(addSubscriptionLbl, addBudgetLbl) {
        persistentListOf(
            VittifyMenuAction(
                text = addSubscriptionLbl,
                icon = Icons.Rounded.Autorenew,
                onClick = { navController.safeNavigate(AddTransaction(initialTab = 1)) }
            ),
            VittifyMenuAction(
                text = addBudgetLbl,
                icon = Icons.Rounded.Savings,
                onClick = { navController.safeNavigate(Budgets(openCreateBudget = true)) }
            )
        )
    }

    val floatingFabMenuActions = remember(
        showFloatingFab,
        isHomeScreen,
        isTransactionsScreen,
        isAnalyticsScreen,
        addTransactionLbl,
        editWidgetsLbl,
        settingsLbl,
        syncSmsLbl,
        syncAccountsLbl,
        accountsLbl,
        exportLbl,
        searchLbl
    ) {
        if (!showFloatingFab) {
            persistentListOf()
        } else {
            buildFloatingFabMenuActions(
                isHomeScreen = isHomeScreen,
                isTransactionsScreen = isTransactionsScreen,
                isAnalyticsScreen = isAnalyticsScreen,
                addTransactionLbl = addTransactionLbl,
                editWidgetsLbl = editWidgetsLbl,
                settingsLbl = settingsLbl,
                syncSmsLbl = syncSmsLbl,
                syncAccountsLbl = syncAccountsLbl,
                accountsLbl = accountsLbl,
                exportLbl = exportLbl,
                searchLbl = searchLbl,
                onAddTransaction = { navController.safeNavigate(AddTransaction(initialTab = 0)) },
                onEditWidgets = onOpenEditWidgetsSheet,
                onSettings = { navController.safeNavigate(Settings()) },
                onSyncSms = { navController.safeNavigate(SyncSms()) },
                onFullResync = onRequestFullResyncDialog,
                onSyncDevices = onSyncDevices,
                onAccounts = { navController.safeNavigate(ManageAccounts) },
                onExport = { showExportDialog = true },
                onAnalyticsSearch = {
                    navController.safeNavigate(Transactions(focusSearch = true)) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = false
                    }
                }
            )
        }
    }

    val onNavItemSelect: (BottomNavItem) -> Unit = { item ->
        navigateToTopLevelTab(
            navController = navController,
            item = item,
            isCurrentlySelected = item == selectedTab
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LocalBaseBackgroundColor.current)
    ) {
        val isSplashScreen = currentRoute.matchesRoute<Splash>()
        if (themeUiState.isPlayfulAnimationEnabled && !isSplashScreen && !isSettingsRoute) {
            PlayfulBackgroundCanvas(
                modifier = Modifier.fillMaxSize(),
                style = themeUiState.backgroundStyle,
                backgroundOpacity = themeUiState.backgroundOpacity
            )
        }

        CompositionLocalProvider(LocalBottomNavPadding provides bottomNavPadding) {
            SharedTransitionLayout {
                val sharedTransitionScope = this
                Box(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (usesRail) {
                            AnimatedVisibility(
                                visible = showBottomNav,
                                modifier = Modifier.zIndex(1f)
                            ) {
                                VittifyNavigationRail(
                                    items = fullNavItems,
                                    selectedRoute = selectedTab,
                                    onSelect = onNavItemSelect,
                                    utilityAction = footerProfileAction
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clipToBounds()
                        ) {
                            content(sharedTransitionScope)
                        }
                    }

                    // Add Screen Overlay using shared bounds transition from FAB / toolbar Quick Add
                    AnimatedVisibility(
                        visible = isAddTransactionScreen,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        val addEntryId = remember(navBackStackEntry?.id, isAddTransactionScreen) {
                            if (isAddTransactionScreen) navBackStackEntry?.id else null
                        }
                        val addTransaction = remember(navBackStackEntry?.id, isAddTransactionScreen) {
                            if (isAddTransactionScreen) {
                                try {
                                    navBackStackEntry?.toRoute<AddTransaction>() ?: AddTransaction()
                                } catch (_: Exception) {
                                    AddTransaction()
                                }
                            } else {
                                AddTransaction()
                            }
                        }

                        AddScreen(
                            onNavigateBack = { navController.safePopBackStack() },
                            animatedVisibilityScope = this@AnimatedVisibility,
                            entryId = addEntryId,
                            initialTab = addTransaction.initialTab,
                            subscriptionId = addTransaction.subscriptionId,
                            transactionType = addTransaction.type,
                            autoScanReceipt = addTransaction.autoScanReceipt,
                            nlpAmount = addTransaction.nlpAmount,
                            nlpMerchant = addTransaction.nlpMerchant,
                            nlpType = addTransaction.nlpType,
                            nlpBankName = addTransaction.nlpBankName,
                            nlpNotes = addTransaction.nlpNotes,
                            nlpCategory = addTransaction.nlpCategory,
                            nlpSubcategory = addTransaction.nlpSubcategory,
                            nlpDate = addTransaction.nlpDate,
                            onNavigateToTransactionSettings = { navController.safeNavigate(TransactionSettings()) },
                            onNavigateToAi = { navController.safeNavigate(AiSettings()) }
                        )
                    }

                    // Contextual FAB stack for primary entry and quick transactions export
                    val showStandaloneFab = (isHomeScreen || isTransactionsScreen || isSubscriptionsScreen || isBudgetDetailScreen) &&
                        (!hideFabsForFloatingNav || usesRail)
                    val fabBottomPadding = when {
                        !usesRail && showBottomNav && themeUiState.navigationBarStyle == NavigationBarStyle.FLOATING -> sizes.fabSize
                        !usesRail && showBottomNav && themeUiState.navigationBarStyle == NavigationBarStyle.NORMAL -> sizes.bottomBarHeight + spacing.micro
                        else -> spacing.tight
                    }

                    VittifyFabStack(
                        visible = showStandaloneFab,
                        bottomPadding = fabBottomPadding
                    ) { animScope ->
                        if (isTransactionsScreen) {
                            VittifyFab(
                                onClick = { showExportDialog = true },
                                contentDescription = stringResource(R.string.export_transactions),
                                icon = Iconax.ImportArrow01,
                                size = VittifyFabSize.Small,
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }

                        val standardFabSharedBoundsModifier = if (!isFloatingNav || !showBottomNav) {
                            Modifier.fabToAddSharedBounds(
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animScope
                            )
                        } else {
                            Modifier
                        }

                        VittifyFab(
                            onClick = {
                                val initialTab = if (isSubscriptionsScreen) 1 else 0
                                navController.safeNavigate(AddTransaction(initialTab = initialTab))
                            },
                            contentDescription = stringResource(R.string.add_transaction_subscription_cd),
                            icon = Icons.Rounded.Add,
                            longClickMenuActions = addFabLongClickActions,
                            modifier = standardFabSharedBoundsModifier
                        )
                    }

                    // Couple profile mode switcher
                    val switcherBottomPadding = when {
                        usesRail -> spacing.section
                        showBottomNav && themeUiState.navigationBarStyle == NavigationBarStyle.NORMAL -> sizes.bottomBarHeight + spacing.standard
                        showBottomNav -> sizes.bottomBarHeight
                        else -> spacing.section
                    }

                    AnimatedVisibility(
                        visible = showFloatingProfileSwitcher,
                        enter = if (motion.reducedMotion) fadeIn() else fadeIn() + slideInVertically { it },
                        exit = if (motion.reducedMotion) fadeOut() else fadeOut() + slideOutVertically { it },
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .navigationBarsPadding()
                            .padding(start = spacing.standard, bottom = switcherBottomPadding)
                    ) {
                        VittifySegmentedSwitcher(
                            options = coupleSwitcherOptions,
                            selected = coupleState.activeViewMode,
                            onSelect = onViewModeSelected,
                            style = VittifySwitcherStyle.Compact
                        )
                    }

                    // Compact adaptive Bottom Bar (Normal or Expressive Floating Toolbar)
                    if (!usesRail) {
                        VittifyBottomBar(
                            items = if (isFloatingNav) floatingNavItems else fullNavItems,
                            selectedRoute = selectedTab,
                            onSelect = onNavItemSelect,
                            modifier = Modifier.align(Alignment.BottomCenter),
                            style = themeUiState.navigationBarStyle,
                            visible = showBottomNav,
                            hideLabels = themeUiState.hideNavigationLabels,
                            hidePillIndicator = themeUiState.hidePillIndicator,
                            onQuickAddClick = { navController.safeNavigate(AddTransaction(initialTab = 0)) },
                            quickAddLongClickActions = addFabLongClickActions,
                            quickAddContentDescription = addTransactionLbl,
                            quickAddModifier = if (isFloatingNav && showBottomNav) {
                                {
                                    Modifier.fabToAddSharedBounds(
                                        sharedTransitionScope = sharedTransitionScope,
                                        animatedVisibilityScope = this
                                    )
                                }
                            } else {
                                null
                            },
                            utilityAction = footerProfileAction,
                            trailingFabContent = if (showFloatingFab) {
                                {
                                    VittifyFab(
                                        onClick = {},
                                        contentDescription = optionsDesc,
                                        icon = Icons.Rounded.Add,
                                        menuActions = floatingFabMenuActions
                                    )
                                }
                            } else {
                                null
                            }
                        )
                    }

                    // Full Resync Confirmation Dialog
                    if (showFullResyncDialog) {
                        VittifyDialog(
                            title = stringResource(R.string.full_resync),
                            message = stringResource(R.string.full_resync_desc),
                            tone = VittifyDialogTone.Info,
                            icon = Icons.Rounded.Sync,
                            confirmLabel = stringResource(R.string.resync_all),
                            dismissLabel = stringResource(R.string.cancel),
                            onDismiss = onDismissFullResyncDialog,
                            onConfirm = {
                                onDismissFullResyncDialog()
                                navController.safeNavigate(SyncSms(forceResync = true))
                            }
                        )
                    }

                    // Export Transactions Dialog (only when on TransactionsScreen; reads latest filtered snapshot)
                    if (showExportDialog && isTransactionsScreen) {
                        val exportTransactions = provideExportTransactions()
                        ExportTransactionsDialog(
                            transactions = exportTransactions,
                            onDismiss = { showExportDialog = false }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Modifier.fabToAddSharedBounds(
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope
): Modifier = with(sharedTransitionScope) {
    sharedBounds(
        rememberSharedContentState(key = "fab_to_add"),
        animatedVisibilityScope = animatedVisibilityScope,
        boundsTransform = { _, _ ->
            spring(
                stiffness = Spring.StiffnessLow,
                dampingRatio = Spring.DampingRatioLowBouncy
            )
        },
        resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(
            contentScale = ContentScale.FillBounds,
            alignment = Alignment.Center
        )
    ).skipToLookaheadSize()
}

private inline fun <reified T : Any> String?.matchesRoute(): Boolean {
    val qualifiedName = T::class.qualifiedName ?: return false
    return this?.contains(qualifiedName) == true
}

private fun nextViewMode(mode: ViewMode): ViewMode = when (mode) {
    ViewMode.PERSONAL -> ViewMode.COMBINED
    ViewMode.COMBINED -> ViewMode.PARTNER
    ViewMode.PARTNER -> ViewMode.PERSONAL
}

private fun resolveSelectedBottomNavItem(
    currentDestination: NavDestination?,
    isSettingsRoute: Boolean
): BottomNavItem? {
    if (currentDestination == null) return null
    val routes = currentDestination.hierarchy.mapNotNull { it.route }.toList()
    return when {
        routes.any { it.contains(Home::class.qualifiedName.orEmpty()) } -> BottomNavItem.Home
        routes.any { it.contains(Analytics::class.qualifiedName.orEmpty()) } -> BottomNavItem.Analytics
        routes.any { it.contains(Transactions::class.qualifiedName.orEmpty()) } -> BottomNavItem.Transactions
        isSettingsRoute || routes.any { it.contains(Settings::class.qualifiedName.orEmpty()) } -> BottomNavItem.Settings
        else -> null
    }
}

private fun navigateToTopLevelTab(
    navController: NavHostController,
    item: BottomNavItem,
    isCurrentlySelected: Boolean
) {
    if (item == BottomNavItem.Home) {
        navController.popBackStack(Home, inclusive = false, saveState = true)
        return
    }
    if (isCurrentlySelected) {
        navController.safeNavigate(item.destination) {
            popUpTo(item.destinationType) {
                inclusive = true
            }
            launchSingleTop = true
        }
    } else {
        val startDestId = navController.graph.findStartDestination().id
        navController.safeNavigate(item.destination) {
            popUpTo(startDestId) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }
}

private fun buildFloatingFabMenuActions(
    isHomeScreen: Boolean,
    isTransactionsScreen: Boolean,
    isAnalyticsScreen: Boolean,
    addTransactionLbl: String,
    editWidgetsLbl: String,
    settingsLbl: String,
    syncSmsLbl: String,
    syncAccountsLbl: String,
    accountsLbl: String,
    exportLbl: String,
    searchLbl: String,
    onAddTransaction: () -> Unit,
    onEditWidgets: () -> Unit,
    onSettings: () -> Unit,
    onSyncSms: () -> Unit,
    onFullResync: () -> Unit,
    onSyncDevices: () -> Unit,
    onAccounts: () -> Unit,
    onExport: () -> Unit,
    onAnalyticsSearch: () -> Unit
): ImmutableList<VittifyMenuAction> = buildList {
    if (isHomeScreen || isTransactionsScreen) {
        add(VittifyMenuAction(text = addTransactionLbl, icon = Icons.Rounded.Add, onClick = onAddTransaction))
    }
    when {
        isHomeScreen -> {
            add(VittifyMenuAction(text = editWidgetsLbl, icon = Iconax.Convertshape2, onClick = onEditWidgets))
            add(VittifyMenuAction(text = settingsLbl, icon = Iconax.Setting2, onClick = onSettings))
            add(VittifyMenuAction(text = syncSmsLbl, icon = Icons.Rounded.Sync, onClick = onSyncSms, onLongClick = onFullResync))
            add(VittifyMenuAction(text = syncAccountsLbl, icon = Icons.Rounded.Sync, onClick = onSyncDevices))
            add(VittifyMenuAction(text = accountsLbl, icon = Icons.Rounded.AccountBalance, onClick = onAccounts))
        }
        isTransactionsScreen -> {
            add(VittifyMenuAction(text = exportLbl, icon = Iconax.ImportArrow01, onClick = onExport))
        }
        isAnalyticsScreen -> {
            add(VittifyMenuAction(text = searchLbl, icon = Iconax.Search, onClick = onAnalyticsSearch))
        }
    }
}.toImmutableList()
