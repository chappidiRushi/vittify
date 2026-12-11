package com.reddy.vittify.presentation.ui.components.foundation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import com.reddy.vittify.presentation.ui.theme.VittifyShadowTier
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyPressScale
import com.reddy.vittify.presentation.ui.theme.vittifySurface
import kotlinx.collections.immutable.ImmutableList

/**
 * Single surface primitive applying Vittify's centralized 4-sided drop shadow,
 * surface fill, and uniform hairline border across all generic components.
 */
@Composable
fun VittifySurface(
    modifier: Modifier = Modifier,
    shape: Shape = VittifyTheme.shapes.platter,
    containerColor: Color = VittifyTheme.platterColor(),
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    border: BorderStroke? = null,
    tonalElevation: Dp = VittifyTheme.elevation.none,
    shadowElevation: Dp = VittifyTheme.elevation.none,
    shadowTier: VittifyShadowTier = VittifyShadowTier.Standard,
    applyShadow: Boolean = true,
    applyDefaultBorder: Boolean = true,
    onClick: (() -> Unit)? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit
) {
    val surfaceModifier = modifier.vittifySurface(
        shape = shape,
        containerColor = containerColor,
        shadowTier = shadowTier,
        border = border,
        applyShadow = applyShadow,
        applyDefaultBorder = applyDefaultBorder
    )

    if (onClick != null) {
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            shape = shape,
            color = Color.Transparent,
            contentColor = contentColor,
            tonalElevation = tonalElevation,
            shadowElevation = if (applyShadow) VittifyTheme.elevation.none else shadowElevation,
            modifier = surfaceModifier,
            content = content
        )
    } else {
        Surface(
            shape = shape,
            color = Color.Transparent,
            contentColor = contentColor,
            tonalElevation = tonalElevation,
            shadowElevation = if (applyShadow) VittifyTheme.elevation.none else shadowElevation,
            modifier = surfaceModifier,
            content = content
        )
    }
}

/**
 * Single seamless squircle platter surface for modular cards, summaries, charts, and forms.
 * Routes all platter rendering through [VittifySurface] for unified surface, border, and shadow theming.
 */
@Composable
fun VittifyPlatter(
    modifier: Modifier = Modifier,
    shape: Shape = VittifyTheme.shapes.platter,
    containerColor: Color = VittifyTheme.platterColor(),
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    border: BorderStroke? = null,
    tonalElevation: Dp = VittifyTheme.elevation.platter,
    contentPadding: PaddingValues = PaddingValues(VittifyTheme.spacing.standard),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val motion = VittifyTheme.motion
    val haptic = rememberAppHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }

    if (onClick != null) {
        VittifySurface(
            onClick = {
                haptic.click()
                onClick()
            },
            interactionSource = interactionSource,
            shape = shape,
            containerColor = containerColor,
            contentColor = contentColor,
            border = border,
            tonalElevation = tonalElevation,
            shadowTier = VittifyShadowTier.Standard,
            modifier = modifier
                .fillMaxWidth()
                .vittifyPressScale(
                    interactionSource = interactionSource,
                    pressedScale = motion.cardPressScale,
                    reducedMotion = motion.reducedMotion
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content
            )
        }
    } else {
        VittifySurface(
            shape = shape,
            containerColor = containerColor,
            contentColor = contentColor,
            border = border,
            tonalElevation = tonalElevation,
            shadowTier = VittifyShadowTier.Standard,
            modifier = modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content
            )
        }
    }
}

/**
 * Renders a list of items as segmented squircle cards separated by transparent gaps
 * (`listTop`, `listMiddle`, `listBottom`, `listSingle`) so the underlying canvas shows cleanly between rows.
 */
@Composable
fun <T> VittifyGroupedList(
    items: ImmutableList<T>,
    modifier: Modifier = Modifier,
    itemSpacing: Dp = VittifyTheme.spacing.segmentedGap,
    itemContent: @Composable (index: Int, position: ListItemPosition, item: T) -> Unit
) {
    if (items.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(itemSpacing)
    ) {
        items.forEachIndexed { index, item ->
            val position = ListItemPosition.from(index, items.size)
            itemContent(index, position, item)
        }
    }
}
