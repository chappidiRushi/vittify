package com.reddy.vittify.presentation.ui.components.foundation

import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyWindowWidthClass
import kotlinx.collections.immutable.ImmutableList

/**
 * Horizontal snapping carousel using tokenized spacing and padding.
 */
@Composable
fun <T> VittifyCarousel(
    items: ImmutableList<T>,
    keyOf: (T) -> Any,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(
        horizontal = VittifyTheme.spacing.standard,
        vertical = VittifyTheme.spacing.compact
    ),
    itemSpacing: androidx.compose.ui.unit.Dp = VittifyTheme.spacing.compact,
    itemContent: @Composable (index: Int, item: T) -> Unit
) {
    val listState = rememberLazyListState()
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    LazyRow(
        state = listState,
        flingBehavior = flingBehavior,
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(itemSpacing)
    ) {
        itemsIndexed(
            items = items,
            key = { _, item -> keyOf(item) }
        ) { index, item ->
            itemContent(index, item)
        }
    }
}

/**
 * Non-scrollable responsive grid that adapts columns cleanly across Compact, Medium, and Expanded windows
 * without nested scrollable LazyGrid conflicts inside scrollable screens.
 */
@Composable
fun <T> VittifyAdaptiveGrid(
    items: ImmutableList<T>,
    modifier: Modifier = Modifier,
    compactColumns: Int = 2,
    mediumColumns: Int = 3,
    expandedColumns: Int = 4,
    itemContent: @Composable (index: Int, item: T) -> Unit
) {
    val spacing = VittifyTheme.spacing
    val columns = when (VittifyTheme.windowWidthClass) {
        VittifyWindowWidthClass.COMPACT -> compactColumns
        VittifyWindowWidthClass.MEDIUM -> mediumColumns
        VittifyWindowWidthClass.EXPANDED -> expandedColumns
    }.coerceAtLeast(1)

    val rows = items.chunked(columns)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.compact)
    ) {
        rows.forEachIndexed { rowIndex, rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                rowItems.forEachIndexed { colIndex, item ->
                    Box(modifier = Modifier.weight(1f)) {
                        itemContent(rowIndex * columns + colIndex, item)
                    }
                }
                repeat(columns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
