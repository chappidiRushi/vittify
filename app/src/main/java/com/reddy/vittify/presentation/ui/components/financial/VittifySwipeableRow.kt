package com.reddy.vittify.presentation.ui.components.financial

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

internal enum class SwipeRevealDirection {
    Settled,
    StartToEnd,
    EndToStart
}

internal fun resolveSwipeRevealTarget(
    currentOffset: Float,
    velocity: Float,
    revealWidthPx: Float,
    flingVelocityThreshold: Float,
    canRevealStart: Boolean,
    canRevealEnd: Boolean
): SwipeRevealDirection {
    if (revealWidthPx <= 0f) return SwipeRevealDirection.Settled

    if (velocity > flingVelocityThreshold) {
        return when {
            currentOffset < 0f -> SwipeRevealDirection.Settled
            canRevealStart -> SwipeRevealDirection.StartToEnd
            else -> SwipeRevealDirection.Settled
        }
    }

    if (velocity < -flingVelocityThreshold) {
        return when {
            currentOffset > 0f -> SwipeRevealDirection.Settled
            canRevealEnd -> SwipeRevealDirection.EndToStart
            else -> SwipeRevealDirection.Settled
        }
    }

    val revealThreshold = revealWidthPx * 0.45f
    return when {
        currentOffset >= revealThreshold && canRevealStart -> SwipeRevealDirection.StartToEnd
        currentOffset <= -revealThreshold && canRevealEnd -> SwipeRevealDirection.EndToStart
        else -> SwipeRevealDirection.Settled
    }
}

/**
 * Bidirectional swipe container following GEMINI.md Rule 28:
 * - When [tapToExecute] is true, swiping reveals the respective action button ("Duplicate" / "Delete")
 *   and executes the action only when the revealed button is tapped.
 * - Otherwise, swiping triggers Delete (or 3-second delayed Archive countdown when [archiveCountdownMillis] > 0)
 *   on Swipe Left and [onSwipeRightAction] on Swipe Right.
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
    tapToExecute: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    if (!enabled || (onSwipeLeftDelete == null && onSwipeRightAction == null)) {
        Row(modifier = modifier, content = content)
        return
    }

    if (tapToExecute) {
        SwipeToRevealRow(
            modifier = modifier,
            enabled = enabled,
            shape = shape,
            onSwipeLeftDelete = onSwipeLeftDelete,
            onSwipeRightAction = onSwipeRightAction,
            swipeLeftLabel = swipeLeftLabel,
            swipeLeftIcon = swipeLeftIcon,
            swipeRightLabel = swipeRightLabel,
            swipeRightIcon = swipeRightIcon,
            content = content
        )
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

@Composable
private fun SwipeToRevealRow(
    modifier: Modifier = Modifier,
    enabled: Boolean,
    shape: Shape,
    onSwipeLeftDelete: (() -> Unit)?,
    onSwipeRightAction: (() -> Unit)?,
    swipeLeftLabel: String,
    swipeLeftIcon: ImageVector,
    swipeRightLabel: String,
    swipeRightIcon: ImageVector,
    content: @Composable RowScope.() -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val colors = VittifyTheme.colors
    val motion = VittifyTheme.motion
    val haptic = rememberAppHapticFeedback()
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scope = rememberCoroutineScope()

    val revealWidthPx = with(density) { sizes.swipeActionWidth.toPx() }
    val flingVelocityThreshold = revealWidthPx * 4f
    val minOffset = if (onSwipeLeftDelete != null) -revealWidthPx else 0f
    val maxOffset = if (onSwipeRightAction != null) revealWidthPx else 0f

    val offsetX = remember { Animatable(0f) }
    var revealedDirection by remember { mutableStateOf(SwipeRevealDirection.Settled) }

    LaunchedEffect(enabled, minOffset, maxOffset) {
        val clamped = offsetX.value.coerceIn(minOffset, maxOffset)
        if (!enabled || clamped != offsetX.value) {
            revealedDirection = SwipeRevealDirection.Settled
            offsetX.snapTo(0f)
        }
    }

    val draggableState = rememberDraggableState { delta ->
        scope.launch {
            val next = (offsetX.value + delta).coerceIn(minOffset, maxOffset)
            offsetX.snapTo(next)
        }
    }

    val currentOffset = offsetX.value
    val isSwipingOrRevealed = abs(currentOffset) > 0.5f || revealedDirection != SwipeRevealDirection.Settled

    Box(
        modifier = if (isSwipingOrRevealed) modifier.clip(shape) else modifier
    ) {
        if (abs(currentOffset) > 0.5f) {
            val isStartRevealed = currentOffset > 0f
            val bgColor = if (isStartRevealed) colors.incomeContainer else MaterialTheme.colorScheme.errorContainer
            val fgColor = if (isStartRevealed) colors.onIncomeContainer else MaterialTheme.colorScheme.onErrorContainer
            val actionLabel = if (isStartRevealed) swipeRightLabel else swipeLeftLabel
            val actionIcon = if (isStartRevealed) swipeRightIcon else swipeLeftIcon
            val actionEnabled = if (isStartRevealed) onSwipeRightAction != null else onSwipeLeftDelete != null
            val revealFraction = (abs(currentOffset) / revealWidthPx).coerceIn(0f, 1f)
            val contentScale = if (motion.reducedMotion) 1f else 0.85f + 0.15f * revealFraction

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape)
                    .background(bgColor)
            ) {
                Box(
                    modifier = Modifier
                        .align(if (isStartRevealed) Alignment.CenterStart else Alignment.CenterEnd)
                        .width(sizes.swipeActionWidth)
                        .fillMaxHeight()
                        .clickable(
                            role = Role.Button,
                            onClickLabel = actionLabel,
                            enabled = actionEnabled
                        ) {
                            revealedDirection = SwipeRevealDirection.Settled
                            if (isStartRevealed) {
                                haptic.success()
                                scope.launch { offsetX.animateTo(0f, motion.snappyFloatSpec) }
                                onSwipeRightAction?.invoke()
                            } else {
                                haptic.warning()
                                scope.launch { offsetX.animateTo(0f, motion.snappyFloatSpec) }
                                onSwipeLeftDelete?.invoke()
                            }
                        }
                        .padding(horizontal = spacing.tight),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.micro),
                        modifier = Modifier.graphicsLayer {
                            alpha = revealFraction.coerceIn(0.35f, 1f)
                            scaleX = contentScale
                            scaleY = contentScale
                        }
                    ) {
                        Icon(
                            imageVector = actionIcon,
                            contentDescription = actionLabel,
                            tint = fgColor,
                            modifier = Modifier.size(sizes.iconMd)
                        )
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = fgColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(currentOffset.roundToInt(), 0) }
                .draggable(
                    state = draggableState,
                    orientation = Orientation.Horizontal,
                    enabled = enabled,
                    reverseDirection = isRtl,
                    onDragStopped = { velocity ->
                        val target = resolveSwipeRevealTarget(
                            currentOffset = offsetX.value,
                            velocity = velocity,
                            revealWidthPx = revealWidthPx,
                            flingVelocityThreshold = flingVelocityThreshold,
                            canRevealStart = onSwipeRightAction != null,
                            canRevealEnd = onSwipeLeftDelete != null
                        )
                        if (target != revealedDirection) {
                            when (target) {
                                SwipeRevealDirection.EndToStart -> haptic.warning()
                                SwipeRevealDirection.StartToEnd -> haptic.selection()
                                SwipeRevealDirection.Settled -> Unit
                            }
                        }
                        revealedDirection = target
                        val targetOffset = when (target) {
                            SwipeRevealDirection.StartToEnd -> revealWidthPx
                            SwipeRevealDirection.EndToStart -> -revealWidthPx
                            SwipeRevealDirection.Settled -> 0f
                        }
                        scope.launch {
                            offsetX.animateTo(targetOffset, motion.snappyFloatSpec)
                        }
                    }
                )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )

            if (revealedDirection != SwipeRevealDirection.Settled) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            revealedDirection = SwipeRevealDirection.Settled
                            scope.launch {
                                offsetX.animateTo(0f, motion.snappyFloatSpec)
                            }
                        }
                )
            }
        }
    }
}
