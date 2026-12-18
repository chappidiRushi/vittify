package com.reddy.vittify.presentation.ui.components.inputs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.foundation.VittifySurface
import com.reddy.vittify.presentation.ui.theme.VittifyShadowTier
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyPressScale

/**
 * Tappable form selector row for Date, Time, Account, Category, Currency, and Billing Cycle pickers.
 */
@Composable
fun VittifyPickerField(
    label: String,
    value: String?,
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    onClear: (() -> Unit)? = null,
    enabled: Boolean = true,
    isRequired: Boolean = false,
    errorText: String? = null,
    compact: Boolean = false
) {
    val shapes = VittifyTheme.shapes
    val sizes = VittifyTheme.sizes
    val spacing = VittifyTheme.spacing
    val alpha = VittifyTheme.alpha
    val motion = VittifyTheme.motion
    val haptic = rememberAppHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }

    val isError = !errorText.isNullOrBlank()
    val borderColor = if (isError) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha.divider)
    }

    val resolvedBorder = when {
        isError -> BorderStroke(sizes.borderFocused, MaterialTheme.colorScheme.error)
        else -> null
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.micro)
    ) {
        VittifySurface(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = sizes.inputHeight)
                .vittifyPressScale(
                    interactionSource = interactionSource,
                    pressedScale = if (enabled) motion.cardPressScale else 1f,
                    reducedMotion = motion.reducedMotion
                )
                .semantics { role = Role.Button }
                .clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = null
                ) {
                    haptic.click()
                    onClick()
                },
            shape = shapes.input,
            containerColor = if (enabled) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            shadowTier = VittifyShadowTier.Standard,
            border = resolvedBorder
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (compact) spacing.compact else spacing.standard,
                        vertical = spacing.compact
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) spacing.tight else spacing.compact)
            ) {
                if (leadingContent != null) {
                    Box(contentAlignment = Alignment.Center) { leadingContent() }
                } else if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(sizes.iconMd)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.hairline)
                ) {
                    Text(
                        text = vittifyRequiredLabel(
                            label = label,
                            isRequired = isRequired,
                            isError = isError
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (!value.isNullOrBlank()) value else placeholder,
                        style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                        fontWeight = if (!value.isNullOrBlank()) FontWeight.Medium else FontWeight.Normal,
                        color = if (!value.isNullOrBlank()) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha.mutedText)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (onClear != null && !value.isNullOrBlank() && enabled) {
                    VittifyIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Clear $label",
                        variant = VittifyIconButtonVariant.Standard,
                        onClick = onClear
                    )
                } else if (!compact) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(sizes.iconMd)
                    )
                }
            }
        }

        if (!errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = spacing.micro)
            )
        }
    }
}
