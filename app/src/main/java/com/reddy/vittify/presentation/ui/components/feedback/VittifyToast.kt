package com.reddy.vittify.presentation.ui.components.feedback

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.foundation.VittifySurface
import com.reddy.vittify.presentation.ui.theme.VittifyShadowTier
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.util.ToastData
import com.reddy.vittify.presentation.ui.util.ToastManager
import com.reddy.vittify.presentation.ui.util.ToastType
import kotlinx.coroutines.delay

/**
 * Theme-aware global toast host reading semantic colors from [VittifyTheme.colors]
 * (fixing the legacy dark-mode bug) with swipe-up dismiss and polite TalkBack announcements.
 */
@Composable
fun VittifyToastHost(
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val currentToast by ToastManager.currentToast.collectAsStateWithLifecycle()
    val spacing = VittifyTheme.spacing
    val motion = VittifyTheme.motion

    LaunchedEffect(currentToast?.id) {
        val toast = currentToast ?: return@LaunchedEffect
        delay(toast.durationMillis)
        if (ToastManager.currentToast.value?.id == toast.id) {
            ToastManager.dismiss()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(
                top = spacing.tight,
                start = spacing.standard,
                end = spacing.standard
            )
            .zIndex(9999f),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedVisibility(
            visible = currentToast != null,
            enter = if (motion.reducedMotion) fadeIn() else slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = if (motion.reducedMotion) fadeOut() else slideOutVertically(targetOffsetY = { -it }) + fadeOut()
        ) {
            currentToast?.let { toast ->
                VittifyToastCard(
                    toast = toast,
                    onDismiss = { ToastManager.dismiss() },
                    actionLabel = actionLabel,
                    onAction = onAction
                )
            }
        }
    }
}

@Composable
fun VittifyToastCard(
    toast: ToastData,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val shapes = VittifyTheme.shapes
    val sizes = VittifyTheme.sizes
    val spacing = VittifyTheme.spacing
    val elevation = VittifyTheme.elevation
    val colors = VittifyTheme.colors

    val (icon, iconTint, iconBg) = when (toast.type) {
        ToastType.SUCCESS -> Triple(Icons.Rounded.CheckCircle, colors.success, colors.successContainer)
        ToastType.ERROR -> Triple(
            Icons.Rounded.Error,
            MaterialTheme.colorScheme.error,
            MaterialTheme.colorScheme.errorContainer
        )
        ToastType.WARNING -> Triple(Icons.Rounded.Warning, colors.warning, colors.warningContainer)
        ToastType.INFO -> Triple(Icons.Rounded.Info, colors.info, colors.infoContainer)
    }

    VittifySurface(
        modifier = modifier
            .widthIn(min = sizes.toastMinWidth, max = sizes.toastMaxWidth)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .pointerInput(toast.id) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount < -12f) {
                        onDismiss()
                    }
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        shape = shapes.button,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        shadowTier = VittifyShadowTier.Elevated,
        shadowElevation = elevation.toast,
        tonalElevation = elevation.dialog
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.standard, vertical = spacing.tight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            Surface(
                shape = shapes.pill,
                color = iconBg,
                modifier = Modifier.size(sizes.toastBadge)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(sizes.iconSm)
                    )
                }
            }

            Text(
                text = toast.message,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f, fill = false)
            )

            if (actionLabel != null && onAction != null) {
                VittifyButton(
                    text = actionLabel,
                    onClick = {
                        onAction()
                        onDismiss()
                    },
                    variant = VittifyButtonVariant.Text,
                    size = VittifyButtonSize.Compact
                )
            }
        }
    }
}
