package com.reddy.vittify.presentation.ui.components.feedback

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@Immutable
enum class VittifyStateMode {
    Empty,
    Error,
    PermissionRequired
}

/**
 * Calm, human state screen/section for empty, error, and permission-required states
 * following GEMINI.md Rules 31, 32, 48, and 51.
 */
@Composable
fun VittifyStateView(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    mode: VittifyStateMode = VittifyStateMode.Empty,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    actionIcon: ImageVector? = null,
    onAction: (() -> Unit)? = null
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val semanticColors = VittifyTheme.colors

    val resolvedIcon = icon ?: when (mode) {
        VittifyStateMode.Empty -> Icons.AutoMirrored.Rounded.ReceiptLong
        VittifyStateMode.Error -> Icons.Rounded.ErrorOutline
        VittifyStateMode.PermissionRequired -> Icons.Rounded.LockOpen
    }
    val (badgeBg, badgeTint) = when (mode) {
        VittifyStateMode.Empty -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        VittifyStateMode.Error -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        VittifyStateMode.PermissionRequired -> semanticColors.infoContainer to semanticColors.onInfoContainer
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(spacing.hero),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(sizes.emptyIllustration)
                .clip(shapes.hero)
                .background(badgeBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = resolvedIcon,
                contentDescription = null,
                tint = badgeTint,
                modifier = Modifier.size(sizes.iconXl)
            )
        }

        Spacer(modifier = Modifier.height(spacing.section))

        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(spacing.tight))

        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(spacing.section))
            VittifyButton(
                text = actionLabel,
                onClick = onAction,
                variant = if (mode == VittifyStateMode.Error) VittifyButtonVariant.Tonal else VittifyButtonVariant.Primary,
                size = VittifyButtonSize.Medium,
                leadingIcon = actionIcon
            )
        }
    }
}
