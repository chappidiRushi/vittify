package com.reddy.vittify.presentation.ui.components.overlays

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import com.reddy.vittify.presentation.ui.components.foundation.VittifySurface
import com.reddy.vittify.presentation.ui.theme.VittifyGlassTier
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.resolveFrostedTintAlpha
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyPressScale
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class VittifyMenuAction(
    val text: String,
    val icon: ImageVector? = null,
    val trailingIcon: ImageVector? = null,
    val subtitle: String? = null,
    val enabled: Boolean = true,
    val isDestructive: Boolean = false,
    val onLongClick: (() -> Unit)? = null,
    val onClick: () -> Unit
)

/**
 * Single tokenized DropdownMenu container with squircle platter shape, border token,
 * and segmented-card inset column spacing.
 */
@Composable
fun VittifyDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shapes = VittifyTheme.shapes
    val sys = VittifyTheme.current
    val border = VittifyTheme.platterBorder()
    val baseContainer = MaterialTheme.colorScheme.surfaceContainerHighest
    val containerColor = if (sys.isFrostedGlassEnabled) {
        val alpha = resolveFrostedTintAlpha(
            baseAlpha = 1f,
            tier = VittifyGlassTier.Elevated,
            intensity = sys.frostedGlassIntensity,
            surfaceOpacity = sys.alpha.surfaceOpacity,
            isDark = sys.colors.isDark
        )
        baseContainer.copy(alpha = (alpha + 0.08f).coerceIn(0.75f, 0.96f))
    } else {
        baseContainer
    }

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        shape = shapes.platter,
        containerColor = containerColor,
        modifier = modifier
            .clip(shapes.platter)
            .then(if (border != null) Modifier.border(border, shapes.platter) else Modifier)
    ) {
        VittifyDropdownMenuContent(content = content)
    }
}

/**
 * Container column for [VittifyDropdownMenuItem] entries inside a DropdownMenu,
 * applying segmented-card gap and tokenized inset padding.
 */
@Composable
fun VittifyDropdownMenuContent(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val spacing = VittifyTheme.spacing
    Column(
        modifier = modifier.padding(horizontal = spacing.tight, vertical = spacing.micro),
        verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap),
        content = content
    )
}

/**
 * Renders a list of [VittifyMenuAction] items as segmented-card [VittifyDropdownMenuItem] rows,
 * computing [ListItemPosition] and dismissing automatically on click/long-click.
 */
@Composable
fun ColumnScope.VittifyDropdownMenuList(
    actions: ImmutableList<VittifyMenuAction>,
    onDismiss: () -> Unit
) {
    actions.forEachIndexed { index, action ->
        val position = when {
            actions.size == 1 -> ListItemPosition.Single
            index == 0 -> ListItemPosition.Top
            index == actions.lastIndex -> ListItemPosition.Bottom
            else -> ListItemPosition.Middle
        }
        VittifyDropdownMenuItem(
            text = action.text,
            leadingIcon = action.icon,
            trailingIcon = action.trailingIcon,
            subtitle = action.subtitle,
            enabled = action.enabled,
            isDestructive = action.isDestructive,
            position = position,
            onClick = {
                onDismiss()
                action.onClick()
            },
            onLongClick = action.onLongClick?.let { longAction ->
                {
                    onDismiss()
                    longAction()
                }
            }
        )
    }
}

/**
 * Tokenized segmented-card dropdown menu item with tactile press scale, immediate haptics,
 * optional subtitle/trailing icon, and optional long-press secondary action.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VittifyDropdownMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    subtitle: String? = null,
    onLongClick: (() -> Unit)? = null,
    position: ListItemPosition = ListItemPosition.Single,
    enabled: Boolean = true,
    isDestructive: Boolean = false
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val alpha = VittifyTheme.alpha
    val haptic = rememberAppHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }

    val itemShape = shapes.forListPosition(position)
    val containerColor = if (isDestructive) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = alpha.scrim)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = alpha.disabled)
        isDestructive -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    val secondaryColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha.disabled)
        isDestructive -> MaterialTheme.colorScheme.error.copy(alpha = alpha.mutedText)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    VittifySurface(
        shape = itemShape,
        containerColor = containerColor,
        contentColor = contentColor,
        glassTier = VittifyGlassTier.Subtle,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = sizes.minTouchTarget)
            .vittifyPressScale(
                interactionSource = interactionSource,
                pressedScale = if (enabled) motion.pressScale else 1f,
                reducedMotion = motion.reducedMotion
            )
            .semantics { role = Role.Button }
            .combinedClickable(
                enabled = enabled,
                interactionSource = interactionSource,
                onClick = {
                    haptic.click()
                    onClick()
                },
                onLongClick = onLongClick?.let { longAction ->
                    {
                        haptic.longClick()
                        longAction()
                    }
                }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.compact, vertical = spacing.tight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (isDestructive) contentColor else secondaryColor,
                    modifier = Modifier.size(sizes.iconMd)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (trailingIcon != null) {
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    tint = secondaryColor,
                    modifier = Modifier.size(sizes.iconSm)
                )
            }
        }
    }
}
