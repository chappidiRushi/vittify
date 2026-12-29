package com.reddy.vittify.presentation.navigation.graphs

import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.reddy.vittify.presentation.navigation.AppLock
import com.reddy.vittify.presentation.navigation.Home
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
    themeUiState: ThemeUiState,
    isAppLocked: Boolean = false
) {
    composable<Splash>(
        enterTransition = VittifyTransitions.noneEnter,
        exitTransition = VittifyTransitions.splashExitTransition,
        popEnterTransition = VittifyTransitions.noneEnter,
        popExitTransition = VittifyTransitions.splashExitTransition
    ) {
        val currentIsAppLocked by rememberUpdatedState(isAppLocked)
        val currentIsOnboardingFinished by rememberUpdatedState(themeUiState.isOnboardingFinished)
        SplashScreen(
            currentAppIcon = themeUiState.currentAppIcon,
            isReturningUser = themeUiState.isOnboardingFinished,
            onSplashFinished = {
                val target = when {
                    currentIsAppLocked -> AppLock
                    currentIsOnboardingFinished -> Home
                    else -> OnBoarding
                }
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
        val currentIsOnboardingFinished by rememberUpdatedState(themeUiState.isOnboardingFinished)
        AppLockScreen(
            onUnlocked = {
                if (navController.previousBackStackEntry != null) {
                    navController.popBackStack()
                } else {
                    val target = if (currentIsOnboardingFinished) Home else OnBoarding
                    navController.safeNavigate(target) {
                        popUpTo(AppLock) { inclusive = true }
                    }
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
            onNavigateToTerms = {
                navController.safeNavigate(TermsOfService)
            },
            onNavigateToPrivacy = {
                navController.safeNavigate(PrivacyPolicy)
            }
        )
    }
}
