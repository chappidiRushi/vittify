package com.reddy.vittify.presentation.ui.components.foundation

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.ImmutableList
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * Generic drag-to-reorder segmented list using sh.calvin.reorderable + VittifyTheme tokens.
 * Computes [ListItemPosition] automatically and provides immediate haptic feedback on move.
 */
@Composable
fun <T> VittifyReorderableList(
    items: ImmutableList<T>,
    keyOf: (T) -> Any,
    onMove: (fromIndex: Int, toIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = VittifyTheme.spacing.standard),
    itemContent: @Composable (
        item: T,
        position: ListItemPosition,
        dragHandleModifier: Modifier,
        isDragging: Boolean
    ) -> Unit
) {
    val spacing = VittifyTheme.spacing
    val elevation = VittifyTheme.elevation
    val shapes = VittifyTheme.shapes
    val haptic = rememberAppHapticFeedback()

    val listState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(listState) { from, to ->
        haptic.selection()
        onMove(from.index, to.index)
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)
    ) {
        itemsIndexed(
            items = items,
            key = { _, item -> keyOf(item) }
        ) { index, item ->
            val key = keyOf(item)
            val position = when {
                items.size == 1 -> ListItemPosition.Single
                index == 0 -> ListItemPosition.Top
                index == items.lastIndex -> ListItemPosition.Bottom
                else -> ListItemPosition.Middle
            }
            ReorderableItem(state = reorderableState, key = key) { isDragging ->
                val dragShadow by animateDpAsState(
                    targetValue = if (isDragging) elevation.toast else elevation.none,
                    label = "reorder_drag_elevation"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(dragShadow, shape = shapes.forListPosition(position))
                ) {
                    itemContent(
                        item,
                        position,
                        Modifier.draggableHandle(),
                        isDragging
                    )
                }
            }
        }
    }
}
