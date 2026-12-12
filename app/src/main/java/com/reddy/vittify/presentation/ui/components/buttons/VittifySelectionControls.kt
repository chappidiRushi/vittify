package com.reddy.vittify.presentation.ui.components.buttons

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.toggleableState
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyPressScale

/**
 * Accessible circular checkbox decoupling the 48dp touch target from the 24dp visual circle.
 */
@Composable
fun VittifyCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    indeterminate: Boolean = false,
    shape: Shape = VittifyTheme.shapes.pill,
    checkedColor: Color = MaterialTheme.colorScheme.primary,
    uncheckedBorderColor: Color = MaterialTheme.colorScheme.outline,
    checkmarkColor: Color = MaterialTheme.colorScheme.onPrimary
) {
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val alpha = VittifyTheme.alpha
    val haptic = rememberAppHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }

    val isActive = checked || indeterminate
    val effectiveCheckedColor = if (enabled) checkedColor else checkedColor.copy(alpha = alpha.disabled)
    val effectiveIndeterminateColor = effectiveCheckedColor.copy(alpha = alpha.divider)
    val effectiveUncheckedBorder = if (enabled) {
        uncheckedBorderColor.copy(alpha = alpha.focusedBorder)
    } else {
        uncheckedBorderColor.copy(alpha = alpha.disabled)
    }

    val backgroundColor by animateColorAsState(
        targetValue = when {
            checked -> effectiveCheckedColor
            indeterminate -> effectiveIndeterminateColor
            else -> Color.Transparent
        },
        animationSpec = motion.snappyColorSpec,
        label = "checkbox_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) effectiveCheckedColor else effectiveUncheckedBorder,
        animationSpec = motion.snappyColorSpec,
        label = "checkbox_border"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (isActive) 1f else 0f,
        animationSpec = motion.snappyFloatSpec,
        label = "checkbox_scale"
    )

    val clickableModifier = if (onCheckedChange != null) {
        Modifier
            .vittifyPressScale(
                interactionSource = interactionSource,
                pressedScale = if (enabled) motion.iconPressScale else 1f,
                reducedMotion = motion.reducedMotion
            )
            .semantics {
                role = Role.Checkbox
                toggleableState = when {
                    checked -> ToggleableState.On
                    indeterminate -> ToggleableState.Indeterminate
                    else -> ToggleableState.Off
                }
            }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(bounded = false, radius = sizes.minTouchTarget / 2)
            ) {
                haptic.selection()
                onCheckedChange(!checked)
            }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = sizes.minTouchTarget, minHeight = sizes.minTouchTarget)
            .then(clickableModifier),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(sizes.checkboxVisual)
                .clip(shape)
                .background(backgroundColor)
                .border(sizes.borderSelected, borderColor, shape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (!checked && indeterminate) Icons.Rounded.Remove else Icons.Rounded.Check,
                contentDescription = null,
                tint = if (!checked && indeterminate) effectiveCheckedColor else checkmarkColor,
                modifier = Modifier
                    .size(sizes.iconXs)
                    .scale(checkScale)
            )
        }
    }
}

@Composable
fun VittifySwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val haptic = rememberAppHapticFeedback()
    Switch(
        checked = checked,
        onCheckedChange = { newValue ->
            haptic.toggle()
            onCheckedChange(newValue)
        },
        enabled = enabled,
        modifier = modifier,
        thumbContent = {
            Icon(
                imageVector = if (checked) Icons.Rounded.Check else Icons.Rounded.Close,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize)
            )
        }
    )
}

@Composable
fun VittifyRadio(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val haptic = rememberAppHapticFeedback()
    RadioButton(
        selected = selected,
        onClick = if (onClick != null) {
            {
                haptic.selection()
                onClick()
            }
        } else null,
        enabled = enabled,
        modifier = modifier,
        colors = RadioButtonDefaults.colors(
            selectedColor = MaterialTheme.colorScheme.primary,
            unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    )
}
