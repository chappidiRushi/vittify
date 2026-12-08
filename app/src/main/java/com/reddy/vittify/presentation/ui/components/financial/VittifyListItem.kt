package com.reddy.vittify.presentation.ui.components.financial

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.presentation.ui.theme.VittifyGlassTier
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifySlider
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitch
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyFrostedGlass

/**
 * Unified row primitive replacing ListItem, VittifyBottomSheetListItem, PreferenceSwitch,
 * PreferenceSlider, and SettingItemHighlight.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VittifyListItem(
    headline: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    supporting: (@Composable () -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    position: ListItemPosition? = null,
    shapeOverride: Shape? = null,
    containerColor: Color? = null,
    selected: Boolean = false,
    isHighlighted: Boolean = false,
    contentPadding: PaddingValues? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null
) {
    val shapes = VittifyTheme.shapes
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val alpha = VittifyTheme.alpha
    val motion = VittifyTheme.motion
    val haptic = rememberAppHapticFeedback()

    val resolvedShape = shapeOverride ?: position?.let { shapes.forListPosition(it) }
    val resolvedContainer = when {
        selected -> MaterialTheme.colorScheme.primaryContainer
        containerColor != null -> containerColor
        resolvedShape != null -> VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainerLow)
        else -> Color.Transparent
    }

    val targetHighlightBorder by animateColorAsState(
        targetValue = when {
            isHighlighted || selected -> MaterialTheme.colorScheme.primary
            else -> Color.Transparent
        },
        animationSpec = motion.snappyColorSpec,
        label = "list_item_highlight_border"
    )

    val borderStroke = when {
        isHighlighted || selected -> BorderStroke(sizes.borderSelected, targetHighlightBorder)
        resolvedShape != null && !VittifyTheme.current.isFrostedGlassEnabled -> VittifyTheme.platterBorder()
        else -> null
    }

    val padding = contentPadding ?: PaddingValues(
        horizontal = spacing.scaledStandard,
        vertical = spacing.scaledCompact
    )

    val containerModifier = if (resolvedShape != null) {
        Modifier.vittifyFrostedGlass(
            shape = resolvedShape,
            containerColor = resolvedContainer,
            tier = VittifyGlassTier.Subtle,
            border = borderStroke
        )
    } else {
        Modifier.background(resolvedContainer)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(containerModifier)
            .then(
                if (onClick != null || onLongClick != null) {
                    Modifier.combinedClickable(
                        role = Role.Button,
                        onClick = {
                            haptic.click()
                            onClick?.invoke()
                        },
                        onLongClick = onLongClick?.let { callback ->
                            {
                                haptic.longClick()
                                callback()
                            }
                        }
                    )
                } else {
                    Modifier
                }
            )
            .defaultMinSize(minHeight = sizes.listItemMinHeight)
            .padding(padding)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.scaledCompact)
        ) {
            if (leading != null) {
                CompositionLocalProvider(
                    LocalContentColor provides if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondary
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) { leading() }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.micro)
            ) {
                CompositionLocalProvider(
                    LocalContentColor provides if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                ) {
                    ProvideTextStyle(MaterialTheme.typography.bodyLarge) {
                        headline()
                    }
                }

                if (supporting != null) {
                    CompositionLocalProvider(
                        LocalContentColor provides if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = alpha.mutedText)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    ) {
                        ProvideTextStyle(MaterialTheme.typography.bodySmall) {
                            supporting()
                        }
                    }
                }
            }

            if (trailing != null) {
                CompositionLocalProvider(
                    LocalContentColor provides if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) { trailing() }
                }
            }
        }
    }
}

@Composable
fun VittifyPreferenceRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    iconSpec: VittifyIconSpec? = null,
    badgeTone: VittifyBadgeTone = VittifyBadgeTone.NEUTRAL,
    badgeShape: VittifyBadgeShape = VittifyBadgeShape.Squircle,
    position: ListItemPosition? = null,
    isHighlighted: Boolean = false,
    showChevron: Boolean = true,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val sizes = VittifyTheme.sizes
    VittifyListItem(
        modifier = modifier,
        position = position,
        isHighlighted = isHighlighted,
        onClick = onClick,
        leading = iconSpec?.let { spec ->
            {
                VittifyCategoryBadge(
                    iconSpec = spec,
                    tone = badgeTone,
                    badgeShape = badgeShape,
                    badgeSize = sizes.settingsBadge,
                    iconSize = sizes.iconLg
                )
            }
        },
        headline = {
            Text(
                text = title,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        supporting = subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
            {
                Text(
                    text = sub,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        trailing = {
            if (trailingContent != null) {
                trailingContent()
            } else if (showChevron) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(sizes.iconMd)
                )
            }
        }
    )
}

@Composable
fun VittifyPreferenceSwitch(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    iconSpec: VittifyIconSpec? = null,
    badgeTone: VittifyBadgeTone = VittifyBadgeTone.NEUTRAL,
    badgeShape: VittifyBadgeShape = VittifyBadgeShape.Squircle,
    position: ListItemPosition? = null,
    isHighlighted: Boolean = false,
    enabled: Boolean = true
) {
    val sizes = VittifyTheme.sizes
    VittifyListItem(
        modifier = modifier,
        position = position,
        isHighlighted = isHighlighted,
        onClick = if (enabled) {
            { onCheckedChange(!checked) }
        } else null,
        leading = iconSpec?.let { spec ->
            {
                VittifyCategoryBadge(
                    iconSpec = spec,
                    tone = badgeTone,
                    badgeShape = badgeShape,
                    badgeSize = sizes.settingsBadge,
                    iconSize = sizes.iconLg
                )
            }
        },
        headline = {
            Text(
                text = title,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        supporting = subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
            {
                Text(
                    text = sub,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        trailing = {
            VittifySwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled
            )
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VittifyPreferenceSlider(
    title: String,
    state: SliderState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    resetValue: Float? = null,
    valueFormatter: (Float) -> String = { it.toInt().toString() },
    position: ListItemPosition? = null
) {
    VittifyListItem(
        modifier = modifier,
        position = position,
        headline = {
            VittifySlider(
                title = title,
                state = state,
                enabled = enabled,
                resetValue = resetValue,
                valueFormatter = valueFormatter
            )
        }
    )
}
