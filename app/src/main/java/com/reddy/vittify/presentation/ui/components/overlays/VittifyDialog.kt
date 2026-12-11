package com.reddy.vittify.presentation.ui.components.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.DialogProperties
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.foundation.VittifySurface
import com.reddy.vittify.presentation.ui.theme.VittifyShadowTier
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@Immutable
enum class VittifyDialogTone {
    Info,
    Warning,
    Destructive
}

/**
 * Single dialog primitive replacing 58 raw AlertDialog usages and the 1,562-line DeleteDialogs.kt.
 * Uses 28dp squircle container, semantic badge icon, split-pill button pair, and calm destructive styling.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VittifyDialog(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    tone: VittifyDialogTone = VittifyDialogTone.Info,
    icon: ImageVector? = null,
    confirmLabel: String = "Confirm",
    dismissLabel: String = "Cancel",
    isConfirmLoading: Boolean = false,
    confirmEnabled: Boolean = true,
    onConfirm: (() -> Unit)? = null,
    bodyContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    val shapes = VittifyTheme.shapes
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val colors = VittifyTheme.colors
    val elevation = VittifyTheme.elevation

    val resolvedIcon = icon ?: when (tone) {
        VittifyDialogTone.Info -> Icons.Rounded.Info
        VittifyDialogTone.Warning -> Icons.Rounded.WarningAmber
        VittifyDialogTone.Destructive -> Icons.Rounded.DeleteOutline
    }
    val (badgeBg, badgeFg) = when (tone) {
        VittifyDialogTone.Info -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        VittifyDialogTone.Warning -> colors.warningContainer to colors.onWarningContainer
        VittifyDialogTone.Destructive -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    val border = VittifyTheme.platterBorder()

    BasicAlertDialog(
        onDismissRequest = { if (!isConfirmLoading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.standard)
            .widthIn(max = sizes.dialogMaxWidth)
    ) {
        VittifySurface(
            shape = shapes.dialog,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            tonalElevation = elevation.dialog,
            shadowTier = VittifyShadowTier.Elevated,
            border = border,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.compact, vertical = spacing.section),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.standard)
            ) {
                Box(
                    modifier = Modifier
                        .size(sizes.settingsBadge)
                        .clip(shapes.badge)
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = resolvedIcon,
                        contentDescription = null,
                        tint = badgeFg,
                        modifier = Modifier.size(sizes.iconLg)
                    )
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                if (!message.isNullOrBlank()) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                if (bodyContent != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(spacing.tight),
                        content = bodyContent
                    )
                }

                if (onConfirm != null || dismissLabel.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.hairline)
                    ) {
                        if (onConfirm != null) {
                            if (dismissLabel.isNotBlank()) {
                                VittifyButton(
                                    text = dismissLabel,
                                    onClick = onDismiss,
                                    variant = VittifyButtonVariant.Secondary,
                                    size = VittifyButtonSize.Medium,
                                    state = if (isConfirmLoading) VittifyButtonState.Disabled else VittifyButtonState.Default,
                                    shapeOverride = shapes.splitLeft,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            VittifyButton(
                                text = confirmLabel,
                                onClick = onConfirm,
                                variant = if (tone == VittifyDialogTone.Destructive) {
                                    VittifyButtonVariant.Destructive
                                } else {
                                    VittifyButtonVariant.Primary
                                },
                                size = VittifyButtonSize.Medium,
                                state = when {
                                    isConfirmLoading -> VittifyButtonState.Loading
                                    !confirmEnabled -> VittifyButtonState.Disabled
                                    else -> VittifyButtonState.Default
                                },
                                shapeOverride = if (dismissLabel.isNotBlank()) shapes.splitRight else shapes.button,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            VittifyButton(
                                text = dismissLabel,
                                onClick = onDismiss,
                                variant = VittifyButtonVariant.Tonal,
                                size = VittifyButtonSize.Medium,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VittifyConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dismissLabel: String = "Cancel",
    tone: VittifyDialogTone = VittifyDialogTone.Destructive,
    icon: ImageVector? = null,
    isLoading: Boolean = false
) {
    VittifyDialog(
        title = title,
        message = message,
        tone = tone,
        icon = icon,
        confirmLabel = confirmLabel,
        dismissLabel = dismissLabel,
        isConfirmLoading = isLoading,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        modifier = modifier
    )
}
