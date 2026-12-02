package com.reddy.vittify.presentation.navigation.graphs

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.reddy.vittify.presentation.navigation.AppLock
import com.reddy.vittify.presentation.navigation.Home
import com.reddy.vittify.presentation.navigation.ImportWizard
import com.reddy.vittify.presentation.navigation.OnBoarding
import com.reddy.vittify.presentation.navigation.PrivacyPolicy
import com.reddy.vittify.presentation.navigation.Splash
import com.reddy.vittify.presentation.navigation.TermsOfService
import com.reddy.vittify.presentation.navigation.VittifyTransitions
import com.reddy.vittify.presentation.navigation.safeNavigate
import com.reddy.vittify.presentation.ui.features.onboarding.OnBoardingScreen
import com.reddy.vittify.presentation.ui.features.settings.appearance.ThemeUiState
import com.reddy.vittify.presentation.ui.features.settings.applock.AppLockScreen
import com.reddy.vittify.presentation.ui.features.splash.SplashScreen

fun NavGraphBuilder.onboardingAuthNavGraph(
    navController: NavHostController,
    themeUiState: ThemeUiState
) {
    composable<Splash>(
        enterTransition = VittifyTransitions.noneEnter,
        exitTransition = VittifyTransitions.splashExitTransition,
        popEnterTransition = VittifyTransitions.noneEnter,
        popExitTransition = VittifyTransitions.splashExitTransition
    ) {
        SplashScreen(
            currentAppIcon = themeUiState.currentAppIcon,
            onSplashFinished = {
                val target = if (themeUiState.isOnboardingFinished) Home else OnBoarding
                navController.safeNavigate(target) {
                    popUpTo(Splash) { inclusive = true }
                }
            }
        )
    }

    composable<AppLock>(
        enterTransition = VittifyTransitions.coldStartOrNoneEnter,
        exitTransition = VittifyTransitions.noneExit,
        popEnterTransition = VittifyTransitions.noneEnter,
        popExitTransition = VittifyTransitions.noneExit
    ) {
        AppLockScreen(
            onUnlocked = {
                navController.safeNavigate(Home) {
                    popUpTo(AppLock) { inclusive = true }
                }
            }
        )
    }

    composable<OnBoarding>(
        enterTransition = VittifyTransitions.coldStartOrNoneEnter,
        exitTransition = VittifyTransitions.noneExit,
        popEnterTransition = VittifyTransitions.noneEnter,
        popExitTransition = VittifyTransitions.noneExit
    ) {
        OnBoardingScreen(
            onOnBoardingComplete = {
                navController.safeNavigate(Home) {
                    popUpTo(OnBoarding) { inclusive = true }
                }
            },
            onRestoreBackup = {
                navController.safeNavigate(ImportWizard)
            },
            onNavigateToTerms = {
                navController.safeNavigate(TermsOfService)
            },
            onNavigateToPrivacy = {
                navController.safeNavigate(PrivacyPolicy)
            }
        )
    }
}
