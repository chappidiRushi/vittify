package com.reddy.vittify.presentation.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@Deprecated("Use VittifyTheme tokens instead", ReplaceWith("VittifyTheme", "com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme"))
object Dimensions {

    object Padding {
        val content: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledStandard
        val card: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledComfortable
        val empty: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledHero
        val fab: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledStandard

        val scaledContent: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledStandard
        val scaledCard: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledComfortable
        val scaledEmpty: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledHero
        val scaledFab: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.spacing.scaledStandard
    }

    object Radius {
        val xs: Dp @Composable @ReadOnlyComposable get() = (4f * LocalVittifyTokens.current.cornerRadiusScale).dp
        val sm: Dp @Composable @ReadOnlyComposable get() = (8f * LocalVittifyTokens.current.cornerRadiusScale).dp
        val md: Dp @Composable @ReadOnlyComposable get() = (16f * LocalVittifyTokens.current.cornerRadiusScale).dp
        val lg: Dp @Composable @ReadOnlyComposable get() = (24f * LocalVittifyTokens.current.cornerRadiusScale).dp
        val xl: Dp @Composable @ReadOnlyComposable get() = (32f * LocalVittifyTokens.current.cornerRadiusScale).dp
        val xxl: Dp @Composable @ReadOnlyComposable get() = (48f * LocalVittifyTokens.current.cornerRadiusScale).dp

        val scaledXs: Dp @Composable @ReadOnlyComposable get() = xs
        val scaledSm: Dp @Composable @ReadOnlyComposable get() = sm
        val scaledMd: Dp @Composable @ReadOnlyComposable get() = md
        val scaledLg: Dp @Composable @ReadOnlyComposable get() = lg
        val scaledXl: Dp @Composable @ReadOnlyComposable get() = xl
        val scaledXxl: Dp @Composable @ReadOnlyComposable get() = xxl
    }

    object Elevation {
        val card = 1.dp
        val fab = 6.dp
        val bottomBar = 3.dp
        val dialog = 8.dp
    }

    object Alpha {
        const val high = 0.87f
        const val medium = 0.6f
        const val disabled = 0.38f
        const val divider = 0.12f
        const val surface = 0.7f
        const val subtitle = 0.8f

        val dynamicSurface: Float @Composable @ReadOnlyComposable get() = VittifyTheme.alpha.surfaceOpacity
        val dynamicDivider: Float @Composable @ReadOnlyComposable get() = VittifyTheme.alpha.divider
    }

    object Icon {
        val small = 16.dp
        val medium = 24.dp
        val large = 48.dp
        val extraLarge = 120.dp
    }

    object CornerRadius {
        val small: Dp @Composable @ReadOnlyComposable get() = Radius.xs
        val medium: Dp @Composable @ReadOnlyComposable get() = Radius.sm
        val large: Dp @Composable @ReadOnlyComposable get() = (12f * LocalVittifyTokens.current.cornerRadiusScale).dp
        val full = 50.dp

        val scaledSmall: Dp @Composable @ReadOnlyComposable get() = Radius.xs
        val scaledMedium: Dp @Composable @ReadOnlyComposable get() = Radius.sm
        val scaledLarge: Dp @Composable @ReadOnlyComposable get() = large
        val scaledFull: Dp @Composable @ReadOnlyComposable get() = 50.dp
    }

    object TextSize {
        val small = 12.sp
        val body = 14.sp
        val medium = 16.sp
        val large = 20.sp
        val title = 24.sp
        val display = 32.sp
    }

    object Component {
        val bottomBarHeight = 80.dp
        val buttonHeight = 48.dp
        val minTouchTarget = 48.dp
        val dividerThickness = 1.dp
        val progressIndicatorSize = 24.dp
        val chipHeight = 32.dp

        val dynamicBorderThickness: Dp @Composable @ReadOnlyComposable get() = VittifyTheme.current.borderThickness
    }

    object Animation {
        const val short = 150
        const val medium = 300
        const val long = 500
    }
}
