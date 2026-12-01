package com.reddy.vittify.presentation.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.Dp
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@Deprecated("Use VittifyTheme.spacing instead", ReplaceWith("VittifyTheme.spacing", "com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme"))
object Spacing {
    val xs: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledMicro
    val sm: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledTight
    val md: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledStandard
    val lg: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledSection
    val xl: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledHero
    val xxl: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledHuge

    val scaledXs: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledMicro
    val scaledSm: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledTight
    val scaledMd: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledStandard
    val scaledLg: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledSection
    val scaledXl: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledHero
    val scaledXxl: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledHuge
}
