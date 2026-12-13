package com.reddy.vittify.presentation.ui.components.feedback

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@Immutable
enum class VittifyBannerTone {
    Info,
    Success,
    Warning,
    Error
}

/**
 * Reusable inline status/alert banner following Vittify squircle geometry and semantic tokens.
 * Replaces ad-hoc error/warning platters inside cards and forms.
 */
@Composable
fun VittifyInlineBanner(
    message: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    tone: VittifyBannerTone = VittifyBannerTone.Info,
    icon: ImageVector? = null,
    onDismiss: (() -> Unit)? = null,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null
) {
    val shapes = VittifyTheme.shapes
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val alpha = VittifyTheme.alpha
    val semanticColors = VittifyTheme.colors

    val resolvedIcon = icon ?: when (tone) {
        VittifyBannerTone.Info -> Icons.Rounded.Info
        VittifyBannerTone.Success -> Icons.Rounded.CheckCircleOutline
        VittifyBannerTone.Warning -> Icons.Rounded.WarningAmber
        VittifyBannerTone.Error -> Icons.Rounded.ErrorOutline
    }

    val (container, content, accent) = when (tone) {
        VittifyBannerTone.Info -> Triple(
            semanticColors.infoContainer,
            semanticColors.onInfoContainer,
            semanticColors.info
        )
        VittifyBannerTone.Success -> Triple(
            semanticColors.successContainer,
            semanticColors.onSuccessContainer,
            semanticColors.success
        )
        VittifyBannerTone.Warning -> Triple(
            semanticColors.warningContainer,
            semanticColors.onWarningContainer,
            semanticColors.warning
        )
        VittifyBannerTone.Error -> Triple(
            MaterialTheme.colorScheme.errorContainer.copy(alpha = alpha.mutedText),
            MaterialTheme.colorScheme.onErrorContainer,
            MaterialTheme.colorScheme.error
        )
    }

    val hasActionRow = actions != null ||
        (primaryActionLabel != null && onPrimaryAction != null) ||
        (secondaryActionLabel != null && onSecondaryAction != null)

    VittifyPlatter(
        modifier = modifier,
        shape = shapes.input,
        containerColor = container,
        contentColor = content,
        border = BorderStroke(
            width = sizes.borderThin,
            color = accent.copy(alpha = alpha.scrim)
        ),
        contentPadding = PaddingValues(spacing.compact)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                Icon(
                    imageVector = resolvedIcon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(sizes.iconMd)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.hairline)
                ) {
                    if (!title.isNullOrBlank()) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = content
                        )
                    }
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = content
                    )
                }
                if (onDismiss != null) {
                    VittifyIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close),
                        variant = VittifyIconButtonVariant.Standard,
                        tintOverride = content,
                        onClick = onDismiss
                    )
                }
            }

            if (hasActionRow) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (actions != null) {
                        actions()
                    } else {
                        if (secondaryActionLabel != null && onSecondaryAction != null) {
                            VittifyButton(
                                text = secondaryActionLabel,
                                onClick = onSecondaryAction,
                                variant = VittifyButtonVariant.Text,
                                size = VittifyButtonSize.Compact
                            )
                        }
                        if (primaryActionLabel != null && onPrimaryAction != null) {
                            VittifyButton(
                                text = primaryActionLabel,
                                onClick = onPrimaryAction,
                                variant = if (tone == VittifyBannerTone.Error) {
                                    VittifyButtonVariant.Destructive
                                } else {
                                    VittifyButtonVariant.Tonal
                                },
                                size = VittifyButtonSize.Compact
                            )
                        }
                    }
                }
            }
        }
    }
}
