package com.reddy.vittify.presentation.ui.components.financial

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

/**
 * Bidirectional swipe container following GEMINI.md Rule 28:
 * - Swipe Left (EndToStart): Delete (semantic coral/error with warning haptic)
 * - Swipe Right (StartToEnd): Duplicate/Edit (semantic emerald/income with selection haptic)
 * Disabled automatically when [enabled] is false (e.g., multi-selection mode).
 */
@Composable
fun VittifySwipeableRow(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = VittifyTheme.shapes.platter,
    onSwipeLeftDelete: (() -> Unit)? = null,
    onSwipeRightAction: (() -> Unit)? = null,
    swipeLeftLabel: String = "Delete",
    swipeRightLabel: String = "Duplicate",
    swipeRightIcon: ImageVector = Icons.Rounded.ContentCopy,
    content: @Composable RowScope.() -> Unit
) {
    if (!enabled || (onSwipeLeftDelete == null && onSwipeRightAction == null)) {
        Row(modifier = modifier, content = content)
        return
    }

    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val colors = VittifyTheme.colors
    val haptic = rememberAppHapticFeedback()

    val dismissState = rememberSwipeToDismissBoxState()

    LaunchedEffect(dismissState.targetValue) {
        when (dismissState.targetValue) {
            SwipeToDismissBoxValue.EndToStart -> if (onSwipeLeftDelete != null) haptic.warning()
            SwipeToDismissBoxValue.StartToEnd -> if (onSwipeRightAction != null) haptic.selection()
            SwipeToDismissBoxValue.Settled -> Unit
        }
    }

    LaunchedEffect(dismissState.currentValue) {
        when (dismissState.currentValue) {
            SwipeToDismissBoxValue.EndToStart -> {
                onSwipeLeftDelete?.invoke()
                dismissState.snapTo(SwipeToDismissBoxValue.Settled)
            }
            SwipeToDismissBoxValue.StartToEnd -> {
                onSwipeRightAction?.invoke()
                dismissState.snapTo(SwipeToDismissBoxValue.Settled)
            }
            SwipeToDismissBoxValue.Settled -> Unit
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier.clip(shape),
        enableDismissFromStartToEnd = onSwipeRightAction != null,
        enableDismissFromEndToStart = onSwipeLeftDelete != null,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val bgColor = when (direction) {
                SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.errorContainer
                SwipeToDismissBoxValue.StartToEnd -> colors.incomeContainer
                SwipeToDismissBoxValue.Settled -> MaterialTheme.colorScheme.surfaceContainerLow
            }
            val fgColor = when (direction) {
                SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.onErrorContainer
                SwipeToDismissBoxValue.StartToEnd -> colors.onIncomeContainer
                SwipeToDismissBoxValue.Settled -> MaterialTheme.colorScheme.onSurfaceVariant
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
                    .padding(horizontal = spacing.comfortable),
                contentAlignment = if (direction == SwipeToDismissBoxValue.StartToEnd) {
                    Alignment.CenterStart
                } else {
                    Alignment.CenterEnd
                }
            ) {
                when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        Icon(
                            imageVector = swipeRightIcon,
                            contentDescription = null,
                            tint = fgColor,
                            modifier = Modifier.size(sizes.iconMd)
                        )
                        Text(
                            text = swipeRightLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = fgColor
                        )
                    }
                    SwipeToDismissBoxValue.EndToStart -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        Text(
                            text = swipeLeftLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = fgColor
                        )
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = fgColor,
                            modifier = Modifier.size(sizes.iconMd)
                        )
                    }
                    SwipeToDismissBoxValue.Settled -> Unit
                }
            }
        },
        content = content
    )
}
