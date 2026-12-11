package com.reddy.vittify.presentation.navigation.graphs

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.runtime.Composable
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.reddy.vittify.presentation.navigation.VittifyTransitions

internal inline fun <reified T : Any> NavGraphBuilder.slideComposable(
    noinline content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit
) {
    composable<T>(
        enterTransition = VittifyTransitions.horizontalSlideEnter,
        exitTransition = VittifyTransitions.horizontalSlideExit,
        popEnterTransition = VittifyTransitions.horizontalSlidePopEnter,
        popExitTransition = VittifyTransitions.horizontalSlidePopExit,
        content = content
    )
}

internal inline fun <reified T : Any> NavGraphBuilder.bottomTabComposable(
    noinline content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit
) {
    composable<T>(
        enterTransition = VittifyTransitions.bottomNavEnterTransition,
        exitTransition = VittifyTransitions.bottomNavExitTransition,
        popEnterTransition = VittifyTransitions.bottomNavPopEnterTransition,
        popExitTransition = VittifyTransitions.bottomNavPopExitTransition,
        content = content
    )
}

internal inline fun <reified T : Any> NavGraphBuilder.fadeComposable(
    noinline content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit
) {
    composable<T>(
        enterTransition = VittifyTransitions.noneEnter,
        exitTransition = VittifyTransitions.noneExit,
        popEnterTransition = VittifyTransitions.noneEnter,
        popExitTransition = VittifyTransitions.noneExit,
        content = content
    )
}
