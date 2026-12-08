package com.reddy.vittify.presentation.ui.components.buttons

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.reddy.vittify.presentation.ui.theme.VittifyGlassTier
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyFrostedGlass
import com.reddy.vittify.presentation.ui.theme.vittifyPressScale

@Immutable
enum class VittifyIconButtonVariant {
    Standard,
    Tonal,
    Filled,
    ClosePill
}

/**
 * Accessible icon button guaranteeing [VittifySizeTokens.minTouchTarget] (48dp) hit area
 * regardless of visual badge size, with immediate haptic feedback and tactile compression.
 */
@Composable
fun VittifyIconButton(
    icon: ImageVector = Icons.Rounded.Close,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: VittifyIconButtonVariant = VittifyIconButtonVariant.Standard,
    enabled: Boolean = true,
    tintOverride: Color? = null,
    containerColorOverride: Color? = null,
    shapeOverride: Shape? = null,
    compactWidth: Boolean = false,
    iconSizeOverride: Dp? = null
) {
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val alpha = VittifyTheme.alpha
    val haptic = rememberAppHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }

    val visualSize = when {
        compactWidth -> sizes.iconXl
        variant == VittifyIconButtonVariant.ClosePill -> sizes.buttonCompactHeight
        else -> sizes.avatarSm
    }
    val iconSize = iconSizeOverride ?: when (variant) {
        VittifyIconButtonVariant.ClosePill -> sizes.iconMd
        else -> sizes.iconLg
    }
    val visualShape = shapeOverride ?: when (variant) {
        VittifyIconButtonVariant.ClosePill -> shapes.pill
        VittifyIconButtonVariant.Standard -> shapes.pill
        VittifyIconButtonVariant.Tonal, VittifyIconButtonVariant.Filled -> shapes.badge
    }

    val containerColor = containerColorOverride ?: when (variant) {
        VittifyIconButtonVariant.Standard -> Color.Transparent
        VittifyIconButtonVariant.Tonal -> MaterialTheme.colorScheme.surfaceContainerHigh
        VittifyIconButtonVariant.Filled -> MaterialTheme.colorScheme.primaryContainer
        VittifyIconButtonVariant.ClosePill -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val contentColor = tintOverride ?: when (variant) {
        VittifyIconButtonVariant.Standard -> MaterialTheme.colorScheme.onSurfaceVariant
        VittifyIconButtonVariant.Tonal -> MaterialTheme.colorScheme.onSurface
        VittifyIconButtonVariant.Filled -> MaterialTheme.colorScheme.onPrimaryContainer
        VittifyIconButtonVariant.ClosePill -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val resolvedContentColor = if (enabled) contentColor else contentColor.copy(alpha = alpha.disabled)

    Box(
        modifier = modifier
            .defaultMinSize(
                minWidth = if (compactWidth) sizes.iconXl else sizes.minTouchTarget,
                minHeight = sizes.minTouchTarget
            )
            .vittifyPressScale(
                interactionSource = interactionSource,
                pressedScale = if (enabled) motion.iconPressScale else 1f,
                reducedMotion = motion.reducedMotion
            )
            .semantics {
                this.role = Role.Button
                this.contentDescription = contentDescription
            }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(bounded = false, radius = sizes.minTouchTarget / 2),
                onClick = {
                    haptic.click()
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(visualSize)
                .vittifyFrostedGlass(
                    shape = visualShape,
                    containerColor = containerColor,
                    tier = VittifyGlassTier.Subtle,
                    applyDefaultSpecularBorder = variant != VittifyIconButtonVariant.Standard
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = resolvedContentColor,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}
