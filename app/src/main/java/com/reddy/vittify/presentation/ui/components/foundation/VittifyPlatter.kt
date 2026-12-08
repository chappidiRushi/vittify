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
import com.reddy.vittify.presentation.ui.theme.VittifyGlassTier
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyFrostedGlass
import com.reddy.vittify.presentation.ui.theme.vittifyPressScale
import kotlinx.collections.immutable.ImmutableList

/**
 * Single surface primitive applying Vittify's centralized frosted glass background,
 * backdrop blur, frost sheen, and specular rim border across all generic components.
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
    glassTier: VittifyGlassTier = VittifyGlassTier.Standard,
    applyShadow: Boolean = true,
    applyDefaultSpecularBorder: Boolean = true,
    onClick: (() -> Unit)? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit
) {
    val frostedEnabled = VittifyTheme.current.isFrostedGlassEnabled
    val resolvedBorder = if (frostedEnabled) border else (border ?: VittifyTheme.platterBorder())
    val glassModifier = modifier.vittifyFrostedGlass(
        shape = shape,
        containerColor = containerColor,
        tier = glassTier,
        border = resolvedBorder,
        applyShadow = applyShadow,
        applyDefaultSpecularBorder = applyDefaultSpecularBorder,
        enabled = frostedEnabled
    )

    if (onClick != null) {
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            shape = shape,
            color = Color.Transparent,
            contentColor = contentColor,
            tonalElevation = if (frostedEnabled) VittifyTheme.elevation.none else tonalElevation,
            shadowElevation = if (frostedEnabled) VittifyTheme.elevation.none else shadowElevation,
            modifier = glassModifier,
            content = content
        )
    } else {
        Surface(
            shape = shape,
            color = Color.Transparent,
            contentColor = contentColor,
            tonalElevation = if (frostedEnabled) VittifyTheme.elevation.none else tonalElevation,
            shadowElevation = if (frostedEnabled) VittifyTheme.elevation.none else shadowElevation,
            modifier = glassModifier,
            content = content
        )
    }
}

/**
 * Single seamless squircle platter surface for modular cards, summaries, charts, and forms.
 * Routes all platter rendering through [VittifySurface] for unified frosted glass theming.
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
            glassTier = VittifyGlassTier.Standard,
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
            glassTier = VittifyGlassTier.Standard,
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
