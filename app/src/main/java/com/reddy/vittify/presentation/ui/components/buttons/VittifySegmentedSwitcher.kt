package com.reddy.vittify.presentation.ui.components.buttons

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.reddy.vittify.presentation.ui.theme.vittifyDropShadow
import com.reddy.vittify.presentation.ui.theme.vittifyPressScale
import com.reddy.vittify.presentation.ui.theme.vittifySurface
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class VittifySwitcherOption<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null,
    val leadingContent: (@Composable () -> Unit)? = null,
    val statusDotColor: Color? = null,
    val badgeCount: Int? = null,
    val accentColor: Color? = null
)

@Immutable
enum class VittifySwitcherStyle {
    Standard,
    Compact
}

/**
 * Generic spring-animated segmented switcher replacing GenericTypeSwitcher,
 * CoupleViewModeSwitcher, CompactCoupleViewModeSwitcher, and FloatingProfileSwitcher.
 */
@Composable
fun <T> VittifySegmentedSwitcher(
    options: ImmutableList<VittifySwitcherOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    style: VittifySwitcherStyle = VittifySwitcherStyle.Standard
) {
    if (options.isEmpty()) return

    val sizes = VittifyTheme.sizes
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val alpha = VittifyTheme.alpha
    val haptic = rememberAppHapticFeedback()

    val selectedIndex = options.indexOfFirst { it.value == selected }.coerceAtLeast(0)
    val selectedOption = options[selectedIndex]

    val containerHeight = when (style) {
        VittifySwitcherStyle.Standard -> sizes.switcherHeight
        VittifySwitcherStyle.Compact -> sizes.switcherCompactHeight
    }
    val containerShape = when (style) {
        VittifySwitcherStyle.Standard -> shapes.input
        VittifySwitcherStyle.Compact -> shapes.pill
    }
    val indicatorShape = when (style) {
        VittifySwitcherStyle.Standard -> shapes.badge
        VittifySwitcherStyle.Compact -> shapes.pill
    }
    BoxWithConstraints(
        modifier = modifier
            .defaultMinSize(minHeight = if (style == VittifySwitcherStyle.Standard) sizes.minTouchTarget else containerHeight)
            .height(containerHeight)
            .vittifySurface(
                shape = containerShape,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowTier = VittifyShadowTier.Standard
            )
            .padding(spacing.micro)
    ) {
        val slotWidth = maxWidth / options.size
        val indicatorOffset by animateDpAsState(
            targetValue = slotWidth * selectedIndex,
            animationSpec = motion.snappyDpSpec,
            label = "switcher_indicator_offset"
        )

        val targetIndicatorColor = selectedOption.accentColor?.copy(alpha = 0.22f)
            ?: MaterialTheme.colorScheme.primaryContainer
        val indicatorColor by animateColorAsState(
            targetValue = targetIndicatorColor,
            animationSpec = motion.snappyColorSpec,
            label = "switcher_indicator_color"
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(slotWidth)
                .fillMaxHeight()
                .vittifyDropShadow(shape = indicatorShape, tier = VittifyShadowTier.Subtle)
                .clip(indicatorShape)
                .background(indicatorColor)
        )

        Row(modifier = Modifier.fillMaxSize()) {
            options.forEach { option ->
                val isSelected = option.value == selected
                val contentColor = if (isSelected) {
                    option.accentColor ?: MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                val isCrowded = options.size >= 4
                val labelStyle = when {
                    isCrowded -> MaterialTheme.typography.labelSmall
                    style == VittifySwitcherStyle.Standard -> MaterialTheme.typography.labelLarge
                    else -> MaterialTheme.typography.labelMedium
                }

                val slotInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .vittifyPressScale(
                            interactionSource = slotInteraction,
                            pressedScale = motion.pressScale,
                            reducedMotion = motion.reducedMotion
                        )
                        .clip(indicatorShape)
                        .semantics {
                            role = Role.Tab
                            this.selected = isSelected
                        }
                        .clickable(
                            interactionSource = slotInteraction,
                            indication = LocalIndication.current
                        ) {
                            haptic.selection()
                            if (!isSelected) {
                                onSelect(option.value)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = if (isCrowded) spacing.micro else spacing.tight),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (option.leadingContent != null) {
                            option.leadingContent.invoke()
                            Spacer(modifier = Modifier.width(if (isCrowded) spacing.hairline else spacing.micro))
                        } else if (option.icon != null) {
                            Icon(
                                imageVector = option.icon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(if (isCrowded) sizes.iconXxs else sizes.iconXs)
                            )
                            Spacer(modifier = Modifier.width(if (isCrowded) spacing.hairline else spacing.micro))
                        }
                        if (option.statusDotColor != null) {
                            Box(
                                modifier = Modifier
                                    .size(sizes.statusDot)
                                    .clip(shapes.pill)
                                    .background(option.statusDotColor)
                            )
                            Spacer(modifier = Modifier.width(spacing.micro))
                        }
                        Text(
                            text = option.label,
                            style = labelStyle,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val count = option.badgeCount
                        if (count != null && count > 0) {
                            Spacer(modifier = Modifier.width(spacing.micro))
                            Box(
                                modifier = Modifier
                                    .clip(shapes.pill)
                                    .background(contentColor.copy(alpha = alpha.badgeContainer))
                                    .padding(horizontal = spacing.micro),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = count.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = contentColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
