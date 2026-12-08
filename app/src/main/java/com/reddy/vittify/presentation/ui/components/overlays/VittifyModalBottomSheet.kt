package com.reddy.vittify.presentation.ui.components.overlays

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.theme.VittifyGlassTier
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.resolveFrostedTintAlpha
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.coroutines.launch

/**
 * Universal Material 3 Expressive bottom sheet following GEMINI.md Rule 41:
 * - 32dp top squircle corners
 * - 32dp × 4dp spring drag handle
 * - Sticky header & optional sticky footer CTA
 * - Crisp opaque surfaceContainerLow without legacy Haze overhead
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VittifyModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    showCloseButton: Boolean = title != null,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentColor: Color = contentColorFor(containerColor),
    dragHandle: @Composable (() -> Unit)? = { VittifySpringDragHandle() },
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.windowInsets },
    properties: ModalBottomSheetProperties = ModalBottomSheetDefaults.properties,
    footerContent: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shapes = VittifyTheme.shapes
    val spacing = VittifyTheme.spacing
    val motion = VittifyTheme.motion
    val elevation = VittifyTheme.elevation
    val haptic = rememberAppHapticFeedback()

    val slideProgress = remember { Animatable(if (motion.reducedMotion) 1f else 0f) }
    val scaleProgress = remember { Animatable(if (motion.reducedMotion) 1f else 0.92f) }

    LaunchedEffect(Unit) {
        haptic.click()
        if (!motion.reducedMotion) {
            launch { slideProgress.animateTo(1f, motion.smoothFloatSpec) }
            launch { scaleProgress.animateTo(1f, motion.smoothFloatSpec) }
        }
    }

    val sys = VittifyTheme.current
    val frostedEnabled = sys.isFrostedGlassEnabled
    val resolvedContainerColor = if (frostedEnabled && containerColor.alpha > 0.01f) {
        val alpha = resolveFrostedTintAlpha(
            baseAlpha = containerColor.alpha,
            tier = VittifyGlassTier.Elevated,
            intensity = sys.frostedGlassIntensity,
            surfaceOpacity = sys.alpha.surfaceOpacity,
            isDark = sys.colors.isDark
        )
        val tinted = if (sys.colors.isDark) {
            containerColor
        } else {
            lerp(containerColor, Color.White, 0.36f * sys.frostedGlassIntensity)
        }
        tinted.copy(alpha = (alpha + 0.05f).coerceIn(0.84f, 0.97f))
    } else {
        containerColor
    }
    val sheenTopAlpha = if (frostedEnabled) {
        if (sys.colors.isDark) 0.08f * sys.frostedGlassIntensity else 0.28f * sys.frostedGlassIntensity
    } else 0f

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        sheetMaxWidth = sheetMaxWidth,
        shape = shapes.bottomSheet,
        containerColor = resolvedContainerColor,
        contentColor = contentColor,
        tonalElevation = elevation.none,
        scrimColor = BottomSheetDefaults.ScrimColor,
        dragHandle = dragHandle,
        contentWindowInsets = contentWindowInsets,
        properties = properties
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (sheenTopAlpha > 0f) {
                        Modifier.drawBehind {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = sheenTopAlpha),
                                        Color.Transparent
                                    )
                                )
                            )
                        }
                    } else {
                        Modifier
                    }
                )
                .navigationBarsPadding()
                .imePadding()
                .graphicsLayer {
                    if (!motion.reducedMotion) {
                        translationY = (1f - slideProgress.value) * spacing.hero.toPx()
                        scaleX = scaleProgress.value
                        scaleY = scaleProgress.value
                        alpha = (0.5f + 0.5f * slideProgress.value).coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                }
        ) {
            if (title != null || showCloseButton) {
                VittifyBottomSheetHeader(
                    title = title.orEmpty(),
                    subtitle = subtitle,
                    onClose = if (showCloseButton) onDismissRequest else null
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                content = content
            )

            if (footerContent != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = spacing.standard,
                            vertical = spacing.compact
                        )
                ) {
                    footerContent()
                }
            }
        }
    }
}

@Composable
fun VittifyBottomSheetHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClose: (() -> Unit)? = null
) {
    val spacing = VittifyTheme.spacing

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = spacing.comfortable,
                end = spacing.standard,
                bottom = spacing.compact
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.hairline)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (onClose != null) {
            VittifyIconButton(
                contentDescription = "Close",
                variant = VittifyIconButtonVariant.ClosePill,
                onClick = onClose
            )
        }
    }
}

@Composable
fun VittifySpringDragHandle(
    modifier: Modifier = Modifier
) {
    val sizes = VittifyTheme.sizes
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val alpha = VittifyTheme.alpha
    var isPressed by remember { mutableStateOf(false) }

    val handleWidth by animateDpAsState(
        targetValue = if (isPressed && !motion.reducedMotion) sizes.dragHandlePressedWidth else sizes.dragHandleWidth,
        animationSpec = motion.snappyDpSpec,
        label = "drag_handle_width"
    )
    val handleHeight by animateDpAsState(
        targetValue = if (isPressed && !motion.reducedMotion) sizes.dragHandlePressedHeight else sizes.dragHandleHeight,
        animationSpec = motion.snappyDpSpec,
        label = "drag_handle_height"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    waitForUpOrCancellation()
                    isPressed = false
                }
            }
            .padding(vertical = spacing.compact),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = handleWidth, height = handleHeight)
                .clip(shapes.pill)
                .background(
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(
                        alpha = if (isPressed) alpha.focusedBorder else alpha.disabled
                    )
                )
        )
    }
}
