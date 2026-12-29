package com.reddy.vittify.presentation.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import com.reddy.vittify.presentation.navigation.graphs.coreTabsNavGraph
import com.reddy.vittify.presentation.navigation.graphs.financeNavGraph
import com.reddy.vittify.presentation.navigation.graphs.onboardingAuthNavGraph
import com.reddy.vittify.presentation.navigation.graphs.settingsNavGraph
import com.reddy.vittify.presentation.ui.features.home.HomeViewModel
import com.reddy.vittify.presentation.ui.features.settings.appearance.ThemeViewModel
import com.reddy.vittify.presentation.ui.features.transactions.TransactionsViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun VittifyNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    startDestination: Any = Home,
    isAppLocked: Boolean = false,
    onEditComplete: () -> Unit = {}
) {
    val stableStartDestination = remember { startDestination }

    val themeViewModel: ThemeViewModel = hiltViewModel()
    val homeViewModel: HomeViewModel = hiltViewModel()
    val transactionsViewModel: TransactionsViewModel = hiltViewModel()

    val themeUiState by themeViewModel.themeUiState.collectAsStateWithLifecycle()
    val coupleState by remember(homeViewModel) {
        homeViewModel.uiState
            .map { state ->
                AppShellCoupleState(
                    isCoupleTrackingEnabled = state.isCoupleTrackingEnabled,
                    activeViewMode = state.activeViewMode,
                    userName = state.userName,
                    partnerName = state.partnerName,
                    userProfileImageUri = state.profileImageUri,
                    userProfileBackgroundColor = state.profileBackgroundColor,
                    partnerProfileImageUri = state.partnerProfileImageUri,
                    partnerProfileBackgroundColor = state.partnerProfileBackgroundColor,
                    isPartnerOnline = state.isPartnerOnline
                )
            }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = AppShellCoupleState())

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    var showFullResyncDialog by remember { mutableStateOf(false) }

    VittifyAppShell(
        navController = navController,
        navBackStackEntry = navBackStackEntry,
        themeUiState = themeUiState,
        coupleState = coupleState,
        provideExportTransactions = { transactionsViewModel.uiState.value.transactions },
        showFullResyncDialog = showFullResyncDialog,
        onDismissFullResyncDialog = { showFullResyncDialog = false },
        onRequestFullResyncDialog = { showFullResyncDialog = true },
        onViewModeSelected = homeViewModel::setViewMode,
        onOpenEditWidgetsSheet = homeViewModel::openEditWidgetsSheet,
        onSyncDevices = homeViewModel::syncDevices,
        modifier = modifier
    ) { sharedTransitionScope ->
        NavHost(
            navController = navController,
            startDestination = stableStartDestination,
            modifier = Modifier.fillMaxSize()
        ) {
            onboardingAuthNavGraph(
                navController = navController,
                themeUiState = themeUiState,
                isAppLocked = isAppLocked
            )

            coreTabsNavGraph(
                navController = navController,
                homeViewModel = homeViewModel,
                transactionsViewModel = transactionsViewModel,
                themeUiState = themeUiState,
                sharedTransitionScope = sharedTransitionScope
            )

            financeNavGraph(
                navController = navController,
                sharedTransitionScope = sharedTransitionScope,
                onEditComplete = onEditComplete
            )

            settingsNavGraph(
                navController = navController
            )
        }
    }
}
