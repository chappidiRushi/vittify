package com.reddy.vittify.presentation.ui.components.financial

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

/**
 * Bidirectional swipe container following GEMINI.md Rule 28:
 * - Swipe Left (EndToStart): Delete or 3-second delayed Archive countdown (when [archiveCountdownMillis] > 0)
 * - Swipe Right (StartToEnd): Cancel pending archive if archiving, otherwise Duplicate/Edit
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
    swipeLeftIcon: ImageVector = Icons.Rounded.DeleteOutline,
    swipeRightLabel: String = "Duplicate",
    swipeRightIcon: ImageVector = Icons.Rounded.ContentCopy,
    archiveCountdownMillis: Long = 0L,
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
    var isPendingArchive by remember { mutableStateOf(false) }
    val archiveProgress = remember { Animatable(0f) }

    LaunchedEffect(isPendingArchive) {
        if (isPendingArchive) {
            archiveProgress.snapTo(0f)
            archiveProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = archiveCountdownMillis.toInt().coerceAtLeast(1),
                    easing = LinearEasing
                )
            )
            isPendingArchive = false
            onSwipeLeftDelete?.invoke()
        } else {
            archiveProgress.snapTo(0f)
        }
    }

    LaunchedEffect(dismissState.targetValue) {
        when (dismissState.targetValue) {
            SwipeToDismissBoxValue.EndToStart -> if (onSwipeLeftDelete != null && !isPendingArchive) haptic.warning()
            SwipeToDismissBoxValue.StartToEnd -> if (isPendingArchive || onSwipeRightAction != null) haptic.selection()
            SwipeToDismissBoxValue.Settled -> Unit
        }
    }

    LaunchedEffect(dismissState.currentValue) {
        when (dismissState.currentValue) {
            SwipeToDismissBoxValue.EndToStart -> {
                if (archiveCountdownMillis > 0L && onSwipeLeftDelete != null) {
                    isPendingArchive = true
                } else {
                    onSwipeLeftDelete?.invoke()
                }
                dismissState.snapTo(SwipeToDismissBoxValue.Settled)
            }
            SwipeToDismissBoxValue.StartToEnd -> {
                if (isPendingArchive) {
                    isPendingArchive = false
                } else {
                    onSwipeRightAction?.invoke()
                }
                dismissState.snapTo(SwipeToDismissBoxValue.Settled)
            }
            SwipeToDismissBoxValue.Settled -> Unit
        }
    }

    val isSwiping = dismissState.targetValue != SwipeToDismissBoxValue.Settled ||
        dismissState.currentValue != SwipeToDismissBoxValue.Settled

    SwipeToDismissBox(
        state = dismissState,
        modifier = if (isSwiping) modifier.clip(shape) else modifier,
        enableDismissFromStartToEnd = isPendingArchive || onSwipeRightAction != null,
        enableDismissFromEndToStart = !isPendingArchive && onSwipeLeftDelete != null,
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
                    .clip(shape)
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
                            imageVector = if (isPendingArchive) Icons.AutoMirrored.Rounded.Undo else swipeRightIcon,
                            contentDescription = null,
                            tint = fgColor,
                            modifier = Modifier.size(sizes.iconMd)
                        )
                        Text(
                            text = if (isPendingArchive) "Cancel Archive" else swipeRightLabel,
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
                            imageVector = swipeLeftIcon,
                            contentDescription = null,
                            tint = fgColor,
                            modifier = Modifier.size(sizes.iconMd)
                        )
                    }
                    SwipeToDismissBoxValue.Settled -> Unit
                }
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )

            androidx.compose.animation.AnimatedVisibility(
                visible = isPendingArchive,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.matchParentSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = spacing.standard),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                        ) {
                            Box(
                                modifier = Modifier.size(sizes.avatarSm),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    progress = { 1f - archiveProgress.value },
                                    modifier = Modifier.size(sizes.avatarSm),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    trackColor = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.2f),
                                    strokeWidth = sizes.borderSelected,
                                    strokeCap = StrokeCap.Round
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Archive,
                                    contentDescription = "Archiving",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(sizes.iconSm)
                                )
                            }
                            Text(
                                text = "Archiving… Swipe right to cancel",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }
    }
}
