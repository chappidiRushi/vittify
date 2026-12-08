package com.reddy.vittify.presentation.ui.components.financial

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.reddy.vittify.presentation.ui.theme.VittifyGlassTier
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyFrostedGlass
import com.reddy.vittify.presentation.ui.theme.vittifyPressScale

/**
 * Compact selectable squircle artwork tile with an optional checkmark badge and marquee label.
 * Designed for horizontal/grid Category & Subcategory pickers and filters.
 */
@Composable
fun VittifySelectableBadgeTile(
    label: String,
    iconSpec: VittifyIconSpec,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: VittifyBadgeTone = VittifyBadgeTone.NEUTRAL,
    containerColorOverride: Color? = null,
    compact: Boolean = false,
    fillAvailableWidth: Boolean = false
) {
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val spacing = VittifyTheme.spacing
    val motion = VittifyTheme.motion
    val haptic = rememberAppHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }

    val tileWidth = if (compact) sizes.avatarInnerLg else sizes.avatarLg
    val badgeSize = if (compact) sizes.settingsBadge else sizes.fabSize
    val iconSize = if (compact) sizes.iconLg else sizes.iconXl
    val tonalPair = VittifyTheme.colors.badgePair(tone)
    val targetBg = when {
        selected -> MaterialTheme.colorScheme.primaryContainer
        containerColorOverride != null -> containerColorOverride
        else -> tonalPair.container
    }
    val backgroundColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = motion.snappyColorSpec,
        label = "selectable_badge_tile_bg"
    )
    val borderStroke = if (selected) {
        BorderStroke(sizes.borderSelected, MaterialTheme.colorScheme.primary)
    } else if (!VittifyTheme.current.isFrostedGlassEnabled) {
        VittifyTheme.platterBorder()
    } else {
        null
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.micro),
        modifier = modifier
            .then(if (fillAvailableWidth) Modifier else Modifier.width(tileWidth))
            .vittifyPressScale(
                interactionSource = interactionSource,
                pressedScale = motion.pressScale,
                reducedMotion = motion.reducedMotion
            )
            .semantics {
                role = Role.Checkbox
                this.selected = selected
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                haptic.selection()
                onClick()
            }
    ) {
        Box(
            modifier = Modifier
                .size(badgeSize)
                .vittifyFrostedGlass(
                    shape = shapes.button,
                    containerColor = backgroundColor,
                    tier = VittifyGlassTier.Subtle,
                    border = borderStroke
                ),
            contentAlignment = Alignment.Center
        ) {
            VittifyCategoryBadge(
                iconSpec = iconSpec,
                tone = tone,
                badgeShape = VittifyBadgeShape.Squircle,
                badgeSize = badgeSize,
                iconSize = iconSize,
                containerColorOverride = Color.Transparent,
                contentColorOverride = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else tonalPair.content
            )

            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(spacing.micro)
                        .size(sizes.iconXs)
                        .clip(shapes.pill)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .padding(spacing.hairline)
                            .fillMaxSize()
                    )
                }
            }
        }

        Text(
            text = label,
            style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .then(
                    if (fillAvailableWidth) {
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.hairline)
                    } else {
                        Modifier
                    }
                )
                .basicMarquee(
                    iterations = Int.MAX_VALUE,
                    repeatDelayMillis = 1000
                )
        )
    }
}
