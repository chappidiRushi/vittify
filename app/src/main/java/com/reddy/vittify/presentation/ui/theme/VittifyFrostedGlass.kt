package com.reddy.vittify.presentation.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.DropShadowPainter
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@Immutable
enum class VittifyGlassTier {
    /** Subtle frosted glass with light 4-sided shadow for list rows, chips, and compact controls */
    Subtle,
    /** Standard frosted glass with balanced 4-sided shadow for cards, platters, inputs, and switchers */
    Standard,
    /** Elevated frosted glass with deeper 4-sided shadow for floating bars, dialogs, and toasts */
    Elevated
}

@Immutable
internal data class VittifyShadowSpec(
    val radius: Dp,
    val spread: Dp,
    val alpha: Float,
    val color: Color
)

internal fun resolveFrostedTintAlpha(
    baseAlpha: Float,
    tier: VittifyGlassTier,
    intensity: Float,
    surfaceOpacity: Float,
    isDark: Boolean
): Float {
    val safeIntensity = intensity.coerceIn(0.15f, 1.0f)
    val safeSurfaceOpacity = surfaceOpacity.coerceIn(0.10f, 1.0f)
    val tierBase = when (tier) {
        VittifyGlassTier.Subtle -> if (isDark) 0.76f else 0.86f
        VittifyGlassTier.Standard -> if (isDark) 0.80f else 0.90f
        VittifyGlassTier.Elevated -> if (isDark) 0.88f else 0.94f
    }
    val intensityOffset = (0.75f - safeIntensity) * 0.14f
    val glassAlpha = (tierBase + intensityOffset).coerceIn(0.62f, 0.97f)
    return if (baseAlpha >= 0.999f) {
        (glassAlpha * safeSurfaceOpacity).coerceIn(0.18f, 0.98f)
    } else {
        (baseAlpha * (glassAlpha + 0.08f)).coerceIn(0.16f, 0.97f)
    }
}

internal fun resolveFrostedShadowSpec(
    tier: VittifyGlassTier,
    intensity: Float,
    isDark: Boolean
): VittifyShadowSpec {
    val safeIntensity = intensity.coerceIn(0.15f, 1.0f)
    return if (isDark) {
        when (tier) {
            VittifyGlassTier.Subtle -> VittifyShadowSpec(
                radius = (5f + 2f * safeIntensity).dp,
                spread = 0.5.dp,
                alpha = (0.18f + 0.10f * safeIntensity).coerceIn(0.12f, 0.30f),
                color = Color.Black
            )
            VittifyGlassTier.Standard -> VittifyShadowSpec(
                radius = (10f + 4f * safeIntensity).dp,
                spread = 1.dp,
                alpha = (0.24f + 0.12f * safeIntensity).coerceIn(0.16f, 0.38f),
                color = Color.Black
            )
            VittifyGlassTier.Elevated -> VittifyShadowSpec(
                radius = (16f + 6f * safeIntensity).dp,
                spread = 1.5.dp,
                alpha = (0.32f + 0.14f * safeIntensity).coerceIn(0.22f, 0.48f),
                color = Color.Black
            )
        }
    } else {
        val lightShadowColor = Color(0xFF141824)
        when (tier) {
            VittifyGlassTier.Subtle -> VittifyShadowSpec(
                radius = (4f + 2f * safeIntensity).dp,
                spread = 0.25.dp,
                alpha = (0.030f + 0.022f * safeIntensity).coerceIn(0.02f, 0.06f),
                color = lightShadowColor
            )
            VittifyGlassTier.Standard -> VittifyShadowSpec(
                radius = (8f + 3f * safeIntensity).dp,
                spread = 0.5.dp,
                alpha = (0.050f + 0.030f * safeIntensity).coerceIn(0.035f, 0.085f),
                color = lightShadowColor
            )
            VittifyGlassTier.Elevated -> VittifyShadowSpec(
                radius = (13f + 4f * safeIntensity).dp,
                spread = 1.dp,
                alpha = (0.075f + 0.045f * safeIntensity).coerceIn(0.05f, 0.13f),
                color = lightShadowColor
            )
        }
    }
}

/**
 * Single centralized zero-overhead glassmorphic / frosted glass background modifier for Vittify.
 * Renders an equal 4-sided exterior-only drop shadow (clipping out the interior so translucent glass
 * never turns muddy), a clean frosted surface fill tuned for Light & Dark contrast, and a uniform
 * 4-sided border — with zero offscreen screen-blur captures.
 */
@Composable
fun Modifier.vittifyFrostedGlass(
    shape: Shape,
    containerColor: Color,
    tier: VittifyGlassTier = VittifyGlassTier.Standard,
    border: BorderStroke? = null,
    applyShadow: Boolean = true,
    applyDefaultSpecularBorder: Boolean = true,
    enabled: Boolean = VittifyTheme.current.isFrostedGlassEnabled
): Modifier {
    if (containerColor.alpha <= 0.001f) {
        return if (border != null) {
            this.clip(shape).border(border, shape)
        } else {
            this
        }
    }

    val sys = VittifyTheme.current
    if (!enabled) {
        return this
            .clip(shape)
            .background(containerColor, shape)
            .then(if (border != null) Modifier.border(border, shape) else Modifier)
    }

    val isDark = sys.colors.isDark
    val intensity = sys.frostedGlassIntensity.coerceIn(0.15f, 1.0f)
    val sizes = sys.sizes
    val frostedAlpha = resolveFrostedTintAlpha(
        baseAlpha = containerColor.alpha,
        tier = tier,
        intensity = intensity,
        surfaceOpacity = sys.alpha.surfaceOpacity,
        isDark = isDark
    )
    val midAlpha = (frostedAlpha - 0.02f).coerceIn(0.14f, 0.97f)
    val opaqueBase = containerColor.copy(alpha = 1f)
    val isCustomTinted = containerColor.alpha < 0.999f

    val frostBrush = if (isDark) {
        val topColor = lerp(opaqueBase, Color.White, 0.05f * intensity).copy(alpha = frostedAlpha)
        val midColor = opaqueBase.copy(alpha = midAlpha)
        val bottomColor = lerp(opaqueBase, Color.Black, 0.08f * intensity).copy(alpha = frostedAlpha)
        Brush.verticalGradient(listOf(topColor, midColor, bottomColor))
    } else if (isCustomTinted) {
        val topColor = lerp(opaqueBase, Color.White, 0.18f * intensity).copy(alpha = frostedAlpha)
        val bottomColor = opaqueBase.copy(alpha = frostedAlpha)
        Brush.verticalGradient(listOf(topColor, bottomColor))
    } else {
        val topColor = lerp(opaqueBase, Color.White, (0.50f * intensity + 0.18f).coerceAtMost(0.78f))
            .copy(alpha = frostedAlpha)
        val midColor = lerp(opaqueBase, Color.White, (0.32f * intensity + 0.10f).coerceAtMost(0.56f))
            .copy(alpha = midAlpha)
        val bottomColor = lerp(opaqueBase, Color.White, 0.22f).copy(alpha = frostedAlpha)
        Brush.verticalGradient(listOf(topColor, midColor, bottomColor))
    }

    val shadowModifier = if (applyShadow) {
        val spec = resolveFrostedShadowSpec(tier = tier, intensity = intensity, isDark = isDark)
        val shadow = Shadow(
            radius = spec.radius,
            color = spec.color,
            spread = spec.spread,
            offset = DpOffset.Zero,
            alpha = spec.alpha
        )
        Modifier.drawWithCache {
            val outlinePath = Path().apply {
                addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache))
            }
            val shadowPainter = DropShadowPainter(shape = shape, shadow = shadow)
            onDrawBehind {
                clipPath(path = outlinePath, clipOp = ClipOp.Difference) {
                    with(shadowPainter) {
                        draw(size)
                    }
                }
            }
        }
    } else {
        Modifier
    }

    val outlineVariant = MaterialTheme.colorScheme.outlineVariant
    val uniformBorderColor = if (isDark) {
        lerp(outlineVariant, Color.White, 0.14f)
            .copy(alpha = (0.16f + 0.08f * intensity).coerceIn(0.12f, 0.26f))
    } else {
        lerp(outlineVariant, Color.White, 0.32f)
            .copy(alpha = (0.34f + 0.12f * intensity).coerceIn(0.26f, 0.48f))
    }

    val defaultBorderWidth = if (sys.borderThickness > 0.dp) sys.borderThickness else sizes.hairlineThickness
    val resolvedCustomBorder = border ?: if (sys.borderThickness > 0.55.dp) VittifyTheme.platterBorder() else null
    val borderModifier = when {
        resolvedCustomBorder != null -> Modifier.border(resolvedCustomBorder, shape)
        applyDefaultSpecularBorder -> Modifier.border(
            width = defaultBorderWidth,
            color = uniformBorderColor,
            shape = shape
        )
        else -> Modifier
    }

    return this
        .then(shadowModifier)
        .clip(shape)
        .background(brush = frostBrush, shape = shape)
        .then(borderModifier)
}
