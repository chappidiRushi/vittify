package com.reddy.vittify

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.reddy.vittify.presentation.navigation.AddTransaction
import com.reddy.vittify.presentation.navigation.AppLock
import com.reddy.vittify.presentation.navigation.Home
import com.reddy.vittify.presentation.navigation.OnBoarding
import com.reddy.vittify.presentation.navigation.Splash
import com.reddy.vittify.presentation.navigation.TransactionDetail
import com.reddy.vittify.presentation.navigation.VittifyNavHost
import com.reddy.vittify.presentation.ui.components.feedback.VittifyToastHost
import com.reddy.vittify.presentation.ui.features.settings.appearance.ThemeViewModel
import com.reddy.vittify.presentation.ui.features.settings.applock.AppLockViewModel
import com.reddy.vittify.presentation.ui.features.update.UpdateDialog
import com.reddy.vittify.presentation.ui.features.update.UpdateViewModel
import com.reddy.vittify.presentation.ui.theme.VittifyTheme

@Composable
fun VittifyApp(
    themeViewModel: ThemeViewModel = hiltViewModel(),
    appLockViewModel: AppLockViewModel = hiltViewModel(),
    updateViewModel: UpdateViewModel = hiltViewModel(),
    editTransactionId: Long? = null,
    onEditComplete: () -> Unit = {},
    addTransactionTab: Int? = null,
    addTransactionType: String? = null,
    autoScanReceipt: Boolean = false,
    nlpAmount: String? = null,
    nlpMerchant: String? = null,
    nlpType: String? = null,
    nlpBankName: String? = null,
    nlpNotes: String? = null,
    nlpCategory: String? = null,
    nlpSubcategory: String? = null,
    nlpDate: String? = null,
    onAddComplete: () -> Unit = {},
    pendingSettingsDestination: Any? = null,
    onSettingsDestinationHandled: () -> Unit = {}
) {
    val themeUiState by themeViewModel.themeUiState.collectAsStateWithLifecycle()
    val appLockUiState by appLockViewModel.uiState.collectAsStateWithLifecycle()
    val updateUiState by updateViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        updateViewModel.checkForUpdate(isManualCheck = false)
    }

    val darkTheme = themeUiState.isDarkTheme ?: isSystemInDarkTheme()
    val navController = rememberNavController()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                appLockViewModel.refreshLockState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (!themeUiState.isLoaded) return

    val startDestination = remember {
        val hasDeepLink = editTransactionId != null || addTransactionTab != null || pendingSettingsDestination != null
        when {
            !hasDeepLink -> Splash
            themeUiState.isOnboardingFinished -> Home
            else -> OnBoarding
        }
    }

    AppNavigationEffects(
        navController = navController,
        isLocked = appLockUiState.isLocked,
        isLockEnabled = appLockUiState.isLockEnabled,
        editTransactionId = editTransactionId,
        addTransactionTab = addTransactionTab,
        addTransactionType = addTransactionType,
        autoScanReceipt = autoScanReceipt,
        nlpAmount = nlpAmount,
        nlpMerchant = nlpMerchant,
        nlpType = nlpType,
        nlpBankName = nlpBankName,
        nlpNotes = nlpNotes,
        nlpCategory = nlpCategory,
        nlpSubcategory = nlpSubcategory,
        nlpDate = nlpDate,
        onAddComplete = onAddComplete,
        pendingSettingsDestination = pendingSettingsDestination,
        onSettingsDestinationHandled = onSettingsDestinationHandled
    )

    VittifyTheme(
        darkTheme = darkTheme,
        themeStyle = themeUiState.themeStyle,
        dynamicColor = themeUiState.isDynamicColorEnabled,
        isAmoledMode = themeUiState.isAmoledMode,
        accentColor = themeUiState.accentColor,
        appFont = themeUiState.appFont,
        customFontPath = themeUiState.customFontPath,
        dynamicSeedColor = themeUiState.dynamicSeedColor,
        playfulAnimation = themeUiState.isPlayfulAnimationEnabled,
        surfaceOpacity = themeUiState.surfaceOpacity,
        borderThickness = themeUiState.borderThickness,
        borderOpacity = themeUiState.borderOpacity,
        cornerRadiusScale = themeUiState.cornerRadiusScale,
        paddingScale = themeUiState.paddingScale,
        shadowScale = themeUiState.shadowScale
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            VittifyNavHost(
                navController = navController,
                startDestination = startDestination,
                isAppLocked = appLockUiState.isLockEnabled && appLockUiState.isLocked,
                onEditComplete = onEditComplete
            )
            VittifyToastHost()

            updateUiState.availableUpdate?.let { updateInfo ->
                UpdateDialog(
                    updateInfo = updateInfo,
                    isDownloading = updateUiState.isDownloading,
                    downloadProgress = updateUiState.downloadProgress,
                    onUpdateClick = updateViewModel::startUpdate,
                    onSkipClick = updateViewModel::dismissForNow,
                    onSkipThisUpdateClick = updateViewModel::skipThisUpdate,
                    onDismissRequest = updateViewModel::dismissForNow
                )
            }
        }
    }
}

@Composable
private fun AppNavigationEffects(
    navController: NavHostController,
    isLocked: Boolean,
    isLockEnabled: Boolean,
    editTransactionId: Long?,
    addTransactionTab: Int?,
    addTransactionType: String?,
    autoScanReceipt: Boolean,
    nlpAmount: String?,
    nlpMerchant: String?,
    nlpType: String?,
    nlpBankName: String?,
    nlpNotes: String?,
    nlpCategory: String?,
    nlpSubcategory: String?,
    nlpDate: String?,
    onAddComplete: () -> Unit,
    pendingSettingsDestination: Any?,
    onSettingsDestinationHandled: () -> Unit
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val isOnSplash = currentRoute == null || currentRoute.contains("Splash")

    LaunchedEffect(isLocked, isLockEnabled, isOnSplash) {
        if (!isOnSplash && isLocked && isLockEnabled) {
            if (currentRoute != AppLock::class.qualifiedName) {
                navController.navigate(AppLock) {
                    launchSingleTop = true
                }
            }
        }
    }

    LaunchedEffect(editTransactionId) {
        editTransactionId?.let { transactionId ->
            navController.navigate(TransactionDetail(transactionId))
        }
    }

    LaunchedEffect(
        addTransactionTab,
        addTransactionType,
        autoScanReceipt,
        nlpAmount,
        nlpMerchant,
        nlpType,
        nlpBankName,
        nlpNotes,
        nlpCategory,
        nlpSubcategory,
        nlpDate
    ) {
        addTransactionTab?.let { tab ->
            navController.navigate(
                AddTransaction(
                    initialTab = tab,
                    type = addTransactionType,
                    autoScanReceipt = autoScanReceipt,
                    nlpAmount = nlpAmount,
                    nlpMerchant = nlpMerchant,
                    nlpType = nlpType,
                    nlpBankName = nlpBankName,
                    nlpNotes = nlpNotes,
                    nlpCategory = nlpCategory,
                    nlpSubcategory = nlpSubcategory,
                    nlpDate = nlpDate
                )
            )
            onAddComplete()
        }
    }

    LaunchedEffect(pendingSettingsDestination) {
        pendingSettingsDestination?.let { destination ->
            navController.navigate(destination)
            onSettingsDestinationHandled()
        }
    }
}
