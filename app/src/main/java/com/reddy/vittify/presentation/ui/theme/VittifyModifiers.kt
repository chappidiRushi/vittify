package com.reddy.vittify.presentation.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.DropShadowPainter
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Immutable
enum class VittifyShadowTier {
    /** Subtle 4-sided shadow for list rows, chips, buttons, and compact controls */
    Subtle,
    /** Standard 4-sided shadow for cards, platters, inputs, and switchers */
    Standard,
    /** Elevated 4-sided shadow for floating bars, dialogs, FABs, and toasts */
    Elevated
}

@Immutable
internal data class VittifyShadowSpec(
    val radius: Dp,
    val spread: Dp,
    val alpha: Float,
    val color: Color
)

internal fun resolveDropShadowSpec(
    tier: VittifyShadowTier,
    isDark: Boolean,
    shadowScale: Float = 1.0f
): VittifyShadowSpec {
    val safeScale = shadowScale.coerceIn(0.0f, 2.0f)
    if (safeScale <= 0.01f) {
        return VittifyShadowSpec(
            radius = 0.dp,
            spread = 0.dp,
            alpha = 0f,
            color = Color.Transparent
        )
    }
    return if (isDark) {
        when (tier) {
            VittifyShadowTier.Subtle -> VittifyShadowSpec(
                radius = (7.5f * safeScale).dp,
                spread = (0.5f * safeScale).dp,
                alpha = (0.28f * safeScale).coerceIn(0f, 0.65f),
                color = Color.Black
            )
            VittifyShadowTier.Standard -> VittifyShadowSpec(
                radius = (13f * safeScale).dp,
                spread = (0.75f * safeScale).dp,
                alpha = (0.39f * safeScale).coerceIn(0f, 0.80f),
                color = Color.Black
            )
            VittifyShadowTier.Elevated -> VittifyShadowSpec(
                radius = (19.75f * safeScale).dp,
                spread = (1.25f * safeScale).dp,
                alpha = (0.505f * safeScale).coerceIn(0f, 0.90f),
                color = Color.Black
            )
        }
    } else {
        val lightShadowColor = Color(0xFF0F172A)
        when (tier) {
            VittifyShadowTier.Subtle -> VittifyShadowSpec(
                radius = (6.5f * safeScale).dp,
                spread = (0.25f * safeScale).dp,
                alpha = (0.053f * safeScale).coerceIn(0f, 0.22f),
                color = lightShadowColor
            )
            VittifyShadowTier.Standard -> VittifyShadowSpec(
                radius = (11.25f * safeScale).dp,
                spread = (0.5f * safeScale).dp,
                alpha = (0.081f * safeScale).coerceIn(0f, 0.28f),
                color = lightShadowColor
            )
            VittifyShadowTier.Elevated -> VittifyShadowSpec(
                radius = (17f * safeScale).dp,
                spread = (1.0f * safeScale).dp,
                alpha = (0.120f * safeScale).coerceIn(0f, 0.36f),
                color = lightShadowColor
            )
        }
    }
}

/**
 * Renders an equal 4-sided exterior-only drop shadow driven by [VittifyDesignSystem.shadowScale].
 */
@Composable
fun Modifier.vittifyDropShadow(
    shape: Shape,
    tier: VittifyShadowTier = VittifyShadowTier.Standard,
    enabled: Boolean = true
): Modifier {
    val sys = VittifyTheme.current
    val shadowScale = sys.shadowScale.coerceIn(0.0f, 2.0f)
    if (!enabled || shadowScale <= 0.01f) return this

    val spec = resolveDropShadowSpec(
        tier = tier,
        isDark = sys.colors.isDark,
        shadowScale = shadowScale
    )
    if (spec.alpha <= 0.001f || spec.radius <= 0.dp) return this

    val shadow = Shadow(
        radius = spec.radius,
        color = spec.color,
        spread = spec.spread,
        offset = DpOffset.Zero,
        alpha = spec.alpha
    )
    return this.drawWithCache {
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
}

/**
 * Unified surface modifier applying an equal 4-sided drop shadow, solid surface fill,
 * and clean hairline border across generic Vittify components.
 */
@Composable
fun Modifier.vittifySurface(
    shape: Shape,
    containerColor: Color,
    shadowTier: VittifyShadowTier = VittifyShadowTier.Standard,
    border: BorderStroke? = null,
    applyShadow: Boolean = true,
    applyDefaultBorder: Boolean = true
): Modifier {
    if (containerColor.alpha <= 0.001f) {
        return if (border != null) {
            this.clip(shape).border(border, shape)
        } else {
            this
        }
    }

    val sys = VittifyTheme.current
    val shadowModifier = Modifier.vittifyDropShadow(
        shape = shape,
        tier = shadowTier,
        enabled = applyShadow
    )

    val outlineVariant = MaterialTheme.colorScheme.outlineVariant
    val defaultBorderColor = if (sys.colors.isDark) {
        lerp(outlineVariant, Color.White, 0.14f).copy(alpha = 0.22f)
    } else {
        lerp(outlineVariant, Color.White, 0.32f).copy(alpha = 0.43f)
    }
    val defaultBorderWidth = if (sys.borderThickness > 0.dp) sys.borderThickness else sys.sizes.hairlineThickness
    val resolvedCustomBorder = border ?: if (sys.borderThickness > 0.55.dp) VittifyTheme.platterBorder() else null

    val borderModifier = when {
        resolvedCustomBorder != null -> Modifier.border(resolvedCustomBorder, shape)
        applyDefaultBorder -> Modifier.border(
            width = defaultBorderWidth,
            color = defaultBorderColor,
            shape = shape
        )
        else -> Modifier
    }

    return this
        .then(shadowModifier)
        .clip(shape)
        .background(color = containerColor, shape = shape)
        .then(borderModifier)
}

/**
 * Reusable modifier to highlight a settings option when navigated via Global Search or Deep Link.
 * Plays a smooth border pulse and attaches to a [BringIntoViewRequester].
 */
@Composable
fun Modifier.settingOptionHighlight(
    id: String,
    requester: BringIntoViewRequester?,
    highlightedId: String?,
    shape: Shape = VittifyTheme.shapes.medium,
    borderWidth: Dp = VittifyTheme.sizes.borderSelected
): Modifier {
    val isHighlighted = id.equals(highlightedId, ignoreCase = true)
    val borderColor by animateColorAsState(
        targetValue = if (isHighlighted) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = VittifyTheme.motion.snappyColorSpec,
        label = "setting_option_highlight_border"
    )

    return this
        .then(if (requester != null) Modifier.bringIntoViewRequester(requester) else Modifier)
        .border(
            width = if (isHighlighted) borderWidth else VittifyTheme.spacing.none,
            color = borderColor,
            shape = shape
        )
}

/**
 * Reusable tactile click modifier combining spring press-scale compression,
 * bounded indication ripple, and semantic haptic click/selection feedback.
 */
@Composable
fun Modifier.vittifyClickable(
    enabled: Boolean = true,
    pressedScale: Float = VittifyTheme.motion.pressScale,
    hapticSelection: Boolean = false,
    showIndication: Boolean = true,
    role: Role? = null,
    onClickLabel: String? = null,
    onClick: () -> Unit
): Modifier {
    val motion = VittifyTheme.motion
    val haptic = rememberAppHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }
    val indication = if (showIndication) LocalIndication.current else null

    return this
        .then(
            if (enabled) {
                Modifier.vittifyPressScale(
                    interactionSource = interactionSource,
                    pressedScale = pressedScale,
                    reducedMotion = motion.reducedMotion
                )
            } else {
                Modifier
            }
        )
        .clickable(
            interactionSource = interactionSource,
            indication = indication,
            enabled = enabled,
            onClickLabel = onClickLabel,
            role = role,
            onClick = {
                if (hapticSelection) haptic.selection() else haptic.click()
                onClick()
            }
        )
}

/**
 * High-performance [Modifier.Node] tactile press-scale modifier that avoids `Modifier.composed`
 * allocations and respects [reducedMotion].
 */
fun Modifier.vittifyPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f,
    reducedMotion: Boolean = false
): Modifier = if (reducedMotion || pressedScale == 1f) {
    this
} else {
    this then VittifyPressScaleElement(
        interactionSource = interactionSource,
        pressedScale = pressedScale
    )
}

private data class VittifyPressScaleElement(
    private val interactionSource: InteractionSource,
    private val pressedScale: Float
) : ModifierNodeElement<VittifyPressScaleNode>() {
    override fun create(): VittifyPressScaleNode =
        VittifyPressScaleNode(interactionSource, pressedScale)

    override fun update(node: VittifyPressScaleNode) {
        node.updateParams(interactionSource, pressedScale)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "vittifyPressScale"
        properties["pressedScale"] = pressedScale
    }
}

private class VittifyPressScaleNode(
    private var interactionSource: InteractionSource,
    private var pressedScale: Float
) : Modifier.Node(), DrawModifierNode {

    private val scaleAnim = Animatable(1f)
    private var collectJob: Job? = null

    override fun onAttach() {
        startCollecting()
    }

    override fun onDetach() {
        collectJob?.cancel()
        collectJob = null
    }

    fun updateParams(newSource: InteractionSource, newPressedScale: Float) {
        val sourceChanged = newSource !== interactionSource
        interactionSource = newSource
        pressedScale = newPressedScale
        if (sourceChanged && isAttached) {
            startCollecting()
        }
    }

    private fun startCollecting() {
        collectJob?.cancel()
        collectJob = coroutineScope.launch {
            interactionSource.interactions.collectLatest { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        scaleAnim.animateTo(
                            targetValue = pressedScale,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        )
                    }
                    is PressInteraction.Release,
                    is PressInteraction.Cancel -> {
                        scaleAnim.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        )
                    }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val currentScale = scaleAnim.value
        if (currentScale == 1f) {
            drawContent()
        } else {
            scale(scaleX = currentScale, scaleY = currentScale, pivot = center) {
                this@draw.drawContent()
            }
        }
    }
}
