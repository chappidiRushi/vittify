package com.reddy.vittify.presentation.ui.components.buttons

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.presentation.ui.theme.VittifyShadowTier
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyDropShadow
import com.reddy.vittify.presentation.ui.theme.vittifyPressScale
import com.reddy.vittify.presentation.ui.theme.vittifySurface

@Immutable
enum class VittifyButtonVariant {
    Primary,
    Tonal,
    Secondary,
    Outlined,
    Text,
    Destructive
}

@Immutable
enum class VittifyButtonState {
    Default,
    Disabled,
    Loading,
    Success
}

@Immutable
enum class VittifyButtonSize {
    Large,
    Medium,
    Compact
}

/**
 * Single source of truth for buttons across Vittify.
 * Enforces GEMINI.md Rules 19-22 (18dp squircle, 56dp primary height, 48dp min touch target,
 * immediate haptic + tactile press compression, and unified Default/Disabled/Loading/Success states).
 */
@Composable
fun VittifyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: VittifyButtonVariant = VittifyButtonVariant.Primary,
    state: VittifyButtonState = VittifyButtonState.Default,
    size: VittifyButtonSize = VittifyButtonSize.Large,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    shapeOverride: Shape? = null
) {
    val sizes = VittifyTheme.sizes
    val spacing = VittifyTheme.spacing
    val motion = VittifyTheme.motion
    val shapes = VittifyTheme.shapes
    val alpha = VittifyTheme.alpha
    val semanticColors = VittifyTheme.colors
    val haptic = rememberAppHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }

    val isEnabled = state == VittifyButtonState.Default
    val shape = shapeOverride ?: shapes.button

    val minHeight = when (size) {
        VittifyButtonSize.Large -> sizes.buttonLargeHeight
        VittifyButtonSize.Medium -> sizes.buttonMediumHeight
        VittifyButtonSize.Compact -> sizes.buttonCompactHeight
    }

    val contentPadding = when (size) {
        VittifyButtonSize.Large -> PaddingValues(horizontal = spacing.section, vertical = spacing.compact)
        VittifyButtonSize.Medium -> PaddingValues(horizontal = spacing.comfortable, vertical = spacing.tight)
        VittifyButtonSize.Compact -> PaddingValues(horizontal = spacing.standard, vertical = spacing.tight)
    }

    val textStyle = when (size) {
        VittifyButtonSize.Large -> MaterialTheme.typography.titleMedium
        VittifyButtonSize.Medium, VittifyButtonSize.Compact -> MaterialTheme.typography.labelLarge
    }

    val pressModifier = modifier
        .defaultMinSize(minWidth = sizes.minTouchTarget, minHeight = sizes.minTouchTarget)
        .heightIn(min = minHeight)
        .vittifyPressScale(
            interactionSource = interactionSource,
            pressedScale = if (isEnabled) motion.pressScale else 1f,
            reducedMotion = motion.reducedMotion
        )
        .semantics { role = Role.Button }

    val handleClick = {
        if (isEnabled) {
            if (variant == VittifyButtonVariant.Destructive) {
                haptic.warning()
            } else {
                haptic.click()
            }
            onClick()
        }
    }

    val buttonContent: @Composable () -> Unit = {
        AnimatedContent(
            targetState = state,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "vittify_button_state"
        ) { currentState ->
            when (currentState) {
                VittifyButtonState.Loading -> {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(sizes.iconMd),
                            strokeWidth = sizes.borderFocused,
                            color = when (variant) {
                                VittifyButtonVariant.Primary -> MaterialTheme.colorScheme.onPrimary
                                VittifyButtonVariant.Tonal -> MaterialTheme.colorScheme.onSecondaryContainer
                                VittifyButtonVariant.Secondary -> MaterialTheme.colorScheme.onSurface
                                VittifyButtonVariant.Outlined, VittifyButtonVariant.Text -> MaterialTheme.colorScheme.primary
                                VittifyButtonVariant.Destructive -> MaterialTheme.colorScheme.onErrorContainer
                            }
                        )
                    }
                }
                VittifyButtonState.Success -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(sizes.iconMd),
                            tint = when (variant) {
                                VittifyButtonVariant.Primary -> MaterialTheme.colorScheme.onPrimary
                                else -> semanticColors.success
                            }
                        )
                        Spacer(modifier = Modifier.width(spacing.tight))
                        Text(
                            text = text,
                            style = textStyle,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                VittifyButtonState.Default, VittifyButtonState.Disabled -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (leadingIcon != null) {
                            Icon(
                                imageVector = leadingIcon,
                                contentDescription = null,
                                modifier = Modifier.size(sizes.iconSm)
                            )
                            Spacer(modifier = Modifier.width(spacing.tight))
                        }
                        Text(
                            text = text,
                            style = textStyle,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (trailingIcon != null) {
                            Spacer(modifier = Modifier.width(spacing.tight))
                            Icon(
                                imageVector = trailingIcon,
                                contentDescription = null,
                                modifier = Modifier.size(sizes.iconSm)
                            )
                        }
                    }
                }
            }
        }
    }

    val noButtonElevation = ButtonDefaults.buttonElevation(
        defaultElevation = VittifyTheme.elevation.none,
        pressedElevation = VittifyTheme.elevation.none,
        focusedElevation = VittifyTheme.elevation.none,
        hoveredElevation = VittifyTheme.elevation.none,
        disabledElevation = VittifyTheme.elevation.none
    )

    when (variant) {
        VittifyButtonVariant.Primary -> Button(
            onClick = handleClick,
            enabled = isEnabled,
            shape = shape,
            interactionSource = interactionSource,
            contentPadding = contentPadding,
            elevation = noButtonElevation,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha.disabled)
            ),
            modifier = pressModifier.vittifyDropShadow(
                shape = shape,
                tier = VittifyShadowTier.Subtle,
                enabled = isEnabled
            )
        ) { buttonContent() }

        VittifyButtonVariant.Tonal -> Button(
            onClick = handleClick,
            enabled = isEnabled,
            shape = shape,
            interactionSource = interactionSource,
            contentPadding = contentPadding,
            elevation = noButtonElevation,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha.disabled)
            ),
            modifier = pressModifier.vittifyDropShadow(
                shape = shape,
                tier = VittifyShadowTier.Subtle,
                enabled = isEnabled
            )
        ) { buttonContent() }

        VittifyButtonVariant.Secondary -> {
            val secondaryContainer = if (isEnabled) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
            Button(
                onClick = handleClick,
                enabled = isEnabled,
                shape = shape,
                interactionSource = interactionSource,
                contentPadding = contentPadding,
                elevation = noButtonElevation,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    disabledContainerColor = Color.Transparent,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha.disabled)
                ),
                modifier = pressModifier.vittifySurface(
                    shape = shape,
                    containerColor = secondaryContainer,
                    shadowTier = VittifyShadowTier.Subtle
                )
            ) { buttonContent() }
        }

        VittifyButtonVariant.Outlined -> OutlinedButton(
            onClick = handleClick,
            enabled = isEnabled,
            shape = shape,
            interactionSource = interactionSource,
            contentPadding = contentPadding,
            border = BorderStroke(
                width = sizes.borderThin,
                color = if (isEnabled) {
                    MaterialTheme.colorScheme.outline
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha.disabled)
                }
            ),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.primary,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha.disabled)
            ),
            modifier = pressModifier
        ) { buttonContent() }

        VittifyButtonVariant.Text -> TextButton(
            onClick = handleClick,
            enabled = isEnabled,
            shape = shape,
            interactionSource = interactionSource,
            contentPadding = contentPadding,
            colors = ButtonDefaults.textButtonColors(
                contentColor = MaterialTheme.colorScheme.primary,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha.disabled)
            ),
            modifier = pressModifier
        ) { buttonContent() }

        VittifyButtonVariant.Destructive -> Button(
            onClick = handleClick,
            enabled = isEnabled,
            shape = shape,
            interactionSource = interactionSource,
            contentPadding = contentPadding,
            elevation = noButtonElevation,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha.disabled)
            ),
            modifier = pressModifier.vittifyDropShadow(
                shape = shape,
                tier = VittifyShadowTier.Subtle,
                enabled = isEnabled
            )
        ) { buttonContent() }
    }
}
