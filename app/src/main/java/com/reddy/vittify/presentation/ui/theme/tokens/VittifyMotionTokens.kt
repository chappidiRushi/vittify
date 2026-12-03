package com.reddy.vittify.presentation.ui.theme.tokens

import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp

/**
 * Centralized spring and duration tokens following GEMINI.md Rules 23-26.
 * Automatically honors reduced-motion system settings by disabling bounce and scale compression.
 */
@Immutable
data class VittifyMotionTokens(
    val reducedMotion: Boolean,
    val pressScale: Float,
    val iconPressScale: Float,
    val cardPressScale: Float,
    val quickDurationMs: Int = 150,
    val standardDurationMs: Int = 250,
    val slowDurationMs: Int = 450,
    val shimmerDurationMs: Int = 1200,
    val snappyFloatSpec: FiniteAnimationSpec<Float>,
    val snappyDpSpec: FiniteAnimationSpec<Dp>,
    val snappyColorSpec: FiniteAnimationSpec<Color>,
    val bouncyFloatSpec: FiniteAnimationSpec<Float>,
    val bouncyRectSpec: FiniteAnimationSpec<Rect>,
    val smoothFloatSpec: FiniteAnimationSpec<Float>,
    val smoothDpSpec: FiniteAnimationSpec<Dp>,
    val quickTweenFloatSpec: TweenSpec<Float>
)

fun createVittifyMotionTokens(reducedMotion: Boolean = false): VittifyMotionTokens {
    val quickMs = 150
    val standardMs = 250
    return if (reducedMotion) {
        VittifyMotionTokens(
            reducedMotion = true,
            pressScale = 1f,
            iconPressScale = 1f,
            cardPressScale = 1f,
            snappyFloatSpec = tween(quickMs),
            snappyDpSpec = tween(quickMs),
            snappyColorSpec = tween(quickMs),
            bouncyFloatSpec = tween(standardMs),
            bouncyRectSpec = tween(standardMs),
            smoothFloatSpec = tween(standardMs),
            smoothDpSpec = tween(standardMs),
            quickTweenFloatSpec = tween(quickMs)
        )
    } else {
        VittifyMotionTokens(
            reducedMotion = false,
            pressScale = 0.96f,
            iconPressScale = 0.92f,
            cardPressScale = 0.98f,
            snappyFloatSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            snappyDpSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            snappyColorSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            bouncyFloatSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessLow
            ),
            bouncyRectSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessLow
            ),
            smoothFloatSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessLow
            ),
            smoothDpSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessLow
            ),
            quickTweenFloatSpec = tween(quickMs)
        )
    }
}

@Composable
fun rememberSystemReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale == 0f
        } catch (_: Exception) {
            false
        }
    }
}
