package com.reddy.vittify.presentation.ui.components.financial

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.ImmutableList
import kotlin.math.roundToInt

@Immutable
data class VittifyBadgeStackItem(
    val iconSpec: VittifyIconSpec,
    val tone: VittifyBadgeTone = VittifyBadgeTone.NEUTRAL
)

/**
 * Compact overlapping horizontal badge stack replacing SubscriptionIconsStack
 * with zero hardcoded pixel/dp offsets.
 */
@Composable
fun VittifyBadgeStack(
    items: ImmutableList<VittifyBadgeStackItem>,
    modifier: Modifier = Modifier,
    maxVisible: Int = 3,
    badgeSize: Dp = VittifyTheme.sizes.avatarSm,
    iconSize: Dp = VittifyTheme.sizes.iconMd,
    borderColor: Color = MaterialTheme.colorScheme.surfaceContainerLow
) {
    if (items.isEmpty()) return

    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val visibleItems = items.take(maxVisible)
    val extraCount = (items.size - visibleItems.size).coerceAtLeast(0)

    Layout(
        modifier = modifier,
        content = {
            visibleItems.forEach { item ->
                Box(
                    modifier = Modifier
                        .size(badgeSize)
                        .clip(shapes.pill)
                        .background(borderColor)
                        .border(sizes.borderSelected, borderColor, shapes.pill),
                    contentAlignment = Alignment.Center
                ) {
                    VittifyCategoryBadge(
                        iconSpec = item.iconSpec,
                        tone = item.tone,
                        badgeShape = VittifyBadgeShape.Circle,
                        badgeSize = badgeSize - sizes.borderSelected * 2,
                        iconSize = iconSize
                    )
                }
            }
            if (extraCount > 0) {
                Box(
                    modifier = Modifier
                        .size(badgeSize)
                        .clip(shapes.pill)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .border(sizes.borderSelected, borderColor, shapes.pill),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+$extraCount",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        if (placeables.isEmpty()) {
            return@Layout layout(0, 0) {}
        }
        val itemSize = placeables.first().width
        val stepPx = (itemSize * 0.65f).roundToInt().coerceAtLeast(1)
        val totalWidth = itemSize + stepPx * (placeables.size - 1)
        val totalHeight = placeables.maxOf { it.height }

        layout(totalWidth, totalHeight) {
            placeables.forEachIndexed { index, placeable ->
                placeable.placeRelative(
                    x = index * stepPx,
                    y = (totalHeight - placeable.height) / 2,
                    zIndex = index.toFloat()
                )
            }
        }
    }
}
