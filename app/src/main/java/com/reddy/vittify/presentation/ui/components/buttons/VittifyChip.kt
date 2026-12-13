package com.reddy.vittify.presentation.ui.components.buttons

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.presentation.ui.theme.VittifyShadowTier
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyPressScale
import com.reddy.vittify.presentation.ui.theme.vittifySurface
import kotlinx.collections.immutable.ImmutableList

@Immutable
enum class VittifyChipVariant {
    Filter,
    StatusTag,
    Action
}

@Immutable
data class VittifyChipItem<K>(
    val key: K,
    val label: String,
    val selected: Boolean = false,
    val icon: ImageVector? = null,
    val accentColor: Color? = null
)

/**
 * Unified capsule chip for filters, status tags (Split/Recurring/Partner), and quick actions.
 * Interactive chips guarantee a 48dp minimum touch target wrapper per GEMINI.md Rule 22.
 */
@Composable
fun VittifyChip(
    label: String,
    modifier: Modifier = Modifier,
    variant: VittifyChipVariant = VittifyChipVariant.Filter,
    selected: Boolean = false,
    leadingIcon: ImageVector? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingIcon: ImageVector? = null,
    accentColor: Color? = null,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val sizes = VittifyTheme.sizes
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val alpha = VittifyTheme.alpha
    val motion = VittifyTheme.motion
    val haptic = rememberAppHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }

    val targetContainer = when {
        variant == VittifyChipVariant.StatusTag && accentColor != null ->
            accentColor.copy(alpha = alpha.badgeContainer)
        variant == VittifyChipVariant.StatusTag ->
            MaterialTheme.colorScheme.surfaceContainerHigh
        variant == VittifyChipVariant.Action && accentColor != null ->
            accentColor.copy(alpha = 0.22f)
        selected && accentColor != null ->
            accentColor.copy(alpha = alpha.badgeContainer)
        selected ->
            MaterialTheme.colorScheme.primaryContainer
        else ->
            MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val containerColor by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = motion.snappyColorSpec,
        label = "chip_container_color"
    )

    val contentColor = when {
        variant == VittifyChipVariant.StatusTag && accentColor != null -> accentColor
        variant == VittifyChipVariant.Action && accentColor != null -> MaterialTheme.colorScheme.onSurface
        selected && accentColor != null -> accentColor
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val borderStroke = if (selected) {
        BorderStroke(
            width = sizes.borderThin,
            color = (accentColor ?: MaterialTheme.colorScheme.primary).copy(alpha = alpha.focusedBorder)
        )
    } else {
        null
    }

    val isInteractive = onClick != null && variant != VittifyChipVariant.StatusTag

    val visualChip: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .heightIn(min = if (variant == VittifyChipVariant.StatusTag) sizes.iconLg else sizes.chipHeight)
                .vittifySurface(
                    shape = shapes.pill,
                    containerColor = containerColor,
                    shadowTier = VittifyShadowTier.Subtle,
                    border = borderStroke
                )
                .then(
                    if (isInteractive) {
                        Modifier.indication(
                            interactionSource = interactionSource,
                            indication = ripple(bounded = true)
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(
                    horizontal = if (variant == VittifyChipVariant.StatusTag) spacing.tight else spacing.compact,
                    vertical = spacing.micro
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.micro)
        ) {
            if (leadingContent != null) {
                leadingContent()
            } else if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(if (variant == VittifyChipVariant.StatusTag) sizes.iconXxs else sizes.iconXs)
                )
            }
            Text(
                text = label,
                style = if (variant == VittifyChipVariant.StatusTag) {
                    MaterialTheme.typography.labelSmall
                } else {
                    MaterialTheme.typography.labelMedium
                },
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (trailingIcon != null) {
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(sizes.iconXs)
                )
            }
        }
    }

    if (isInteractive) {
        val minHeight = if (compact) sizes.chipHeight else sizes.buttonCompactHeight
        Box(
            modifier = modifier
                .defaultMinSize(minWidth = sizes.minTouchTarget, minHeight = minHeight)
                .vittifyPressScale(
                    interactionSource = interactionSource,
                    pressedScale = motion.pressScale,
                    reducedMotion = motion.reducedMotion
                )
                .semantics {
                    role = if (variant == VittifyChipVariant.Filter) Role.Checkbox else Role.Button
                    if (variant == VittifyChipVariant.Filter) this.selected = selected
                }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null
                ) {
                    haptic.selection()
                    onClick?.invoke()
                },
            contentAlignment = Alignment.Center
        ) {
            visualChip()
        }
    } else {
        Surface(
            modifier = modifier,
            color = Color.Transparent,
            shape = shapes.pill
        ) {
            visualChip()
        }
    }
}

/**
 * Horizontal filter chip strip using tokenized padding and spacing.
 */
@Composable
fun <K> VittifyFilterChipRow(
    items: ImmutableList<VittifyChipItem<K>>,
    onItemClick: (VittifyChipItem<K>) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = VittifyTheme.spacing.standard),
    leadingItem: (@Composable () -> Unit)? = null,
    trailingItem: (@Composable () -> Unit)? = null
) {
    val spacing = VittifyTheme.spacing
    LazyRow(
        modifier = modifier,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(spacing.tight),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingItem != null) {
            item(key = "__leading_chip__") { leadingItem() }
        }
        items(items = items, key = { it.key.toString() }) { item ->
            VittifyChip(
                label = item.label,
                variant = VittifyChipVariant.Filter,
                selected = item.selected,
                leadingIcon = item.icon,
                accentColor = item.accentColor,
                onClick = { onItemClick(item) }
            )
        }
        if (trailingItem != null) {
            item(key = "__trailing_chip__") { trailingItem() }
        }
    }
}
