package com.reddy.vittify.presentation.ui.theme.tokens

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Root immutable design token bundle provided once per theme configuration via [LocalVittifyDesignSystem].
 */
@Immutable
data class VittifyDesignSystem(
    val colors: VittifySemanticColors,
    val spacing: VittifySpacingTokens,
    val shapes: VittifyShapeTokens,
    val sizes: VittifySizeTokens,
    val motion: VittifyMotionTokens,
    val alpha: VittifyAlphaTokens,
    val elevation: VittifyElevationTokens,
    val borderThickness: Dp = 0.dp,
    val isPlayfulBackground: Boolean = false,
    val isFrostedGlassEnabled: Boolean = true,
    val frostedGlassIntensity: Float = 0.75f
)

val LocalVittifyDesignSystem = staticCompositionLocalOf {
    VittifyDesignSystem(
        colors = createVittifySemanticColors(isDark = false),
        spacing = createVittifySpacingTokens(paddingScale = 1.0f),
        shapes = createVittifyShapeTokens(cornerRadiusScale = 1.0f),
        sizes = VittifySizeTokens(),
        motion = createVittifyMotionTokens(reducedMotion = false),
        alpha = VittifyAlphaTokens(),
        elevation = VittifyElevationTokens()
    )
}

/**
 * Single source of truth for consuming Vittify design tokens in Composables.
 */
object VittifyTheme {
    val current: VittifyDesignSystem
        @Composable
        @ReadOnlyComposable
        get() = LocalVittifyDesignSystem.current

    val colors: VittifySemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalVittifyDesignSystem.current.colors

    val spacing: VittifySpacingTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalVittifyDesignSystem.current.spacing

    val shapes: VittifyShapeTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalVittifyDesignSystem.current.shapes

    val sizes: VittifySizeTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalVittifyDesignSystem.current.sizes

    val motion: VittifyMotionTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalVittifyDesignSystem.current.motion

    val alpha: VittifyAlphaTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalVittifyDesignSystem.current.alpha

    val elevation: VittifyElevationTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalVittifyDesignSystem.current.elevation

    val windowWidthClass: VittifyWindowWidthClass
        @Composable
        @ReadOnlyComposable
        get() = LocalVittifyWindowSize.current

    /**
     * Resolves a card/platter container color with single-pass [VittifyAlphaTokens.surfaceOpacity].
     * Standard screen canvases, sheets, and dialogs consume opaque `MaterialTheme.colorScheme` directly.
     */
    @Composable
    @ReadOnlyComposable
    fun platterColor(
        base: Color = MaterialTheme.colorScheme.surfaceContainer
    ): Color {
        val sys = LocalVittifyDesignSystem.current
        return if (sys.alpha.surfaceOpacity >= 0.999f) {
            base
        } else {
            base.copy(alpha = sys.alpha.surfaceOpacity)
        }
    }

    @Composable
    @ReadOnlyComposable
    fun elevatedPlatterColor(): Color = platterColor(MaterialTheme.colorScheme.surfaceContainerHigh)

    @Composable
    @ReadOnlyComposable
    fun dividerColor(): Color =
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = LocalVittifyDesignSystem.current.alpha.divider)

    @Composable
    @ReadOnlyComposable
    fun platterBorder(strokeColor: Color? = null): BorderStroke? {
        val sys = LocalVittifyDesignSystem.current
        if (sys.borderThickness <= 0.dp || sys.alpha.borderOpacity <= 0f) return null
        val color = (strokeColor ?: MaterialTheme.colorScheme.outlineVariant)
            .copy(alpha = sys.alpha.borderOpacity)
        return BorderStroke(width = sys.borderThickness, color = color)
    }
}
