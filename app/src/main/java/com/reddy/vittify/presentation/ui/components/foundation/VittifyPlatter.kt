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
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyPressScale
import kotlinx.collections.immutable.ImmutableList

/**
 * Single seamless squircle platter surface for modular cards, summaries, charts, and forms.
 * Applies surfaceOpacity at most once via [VittifyTheme.platterColor].
 */
@Composable
fun VittifyPlatter(
    modifier: Modifier = Modifier,
    shape: Shape = VittifyTheme.shapes.platter,
    containerColor: Color = VittifyTheme.platterColor(),
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    border: BorderStroke? = VittifyTheme.platterBorder(),
    tonalElevation: Dp = VittifyTheme.elevation.platter,
    contentPadding: PaddingValues = PaddingValues(VittifyTheme.spacing.standard),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val motion = VittifyTheme.motion
    val haptic = rememberAppHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }

    if (onClick != null) {
        Surface(
            onClick = {
                haptic.click()
                onClick()
            },
            interactionSource = interactionSource,
            shape = shape,
            color = containerColor,
            contentColor = contentColor,
            border = border,
            tonalElevation = tonalElevation,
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
        Surface(
            shape = shape,
            color = containerColor,
            contentColor = contentColor,
            border = border,
            tonalElevation = tonalElevation,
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
