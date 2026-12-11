package com.reddy.vittify.presentation.ui.features.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.reddy.vittify.data.update.model.AppUpdateInfo
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLinearProgress
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import java.util.Locale

@Composable
fun UpdateDialog(
    updateInfo: AppUpdateInfo,
    isDownloading: Boolean,
    downloadProgress: Float,
    onUpdateClick: () -> Unit,
    onSkipClick: () -> Unit,
    onSkipThisUpdateClick: () -> Unit,
    onDismissRequest: () -> Unit
) {
    val shapes = VittifyTheme.shapes
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes

    VittifyDialog(
        title = if (updateInfo.isBeta) "New Beta Build Available" else "New Update Available",
        tone = VittifyDialogTone.Info,
        icon = if (updateInfo.isBeta) Icons.Rounded.RocketLaunch else Icons.Rounded.SystemUpdate,
        confirmLabel = "",
        dismissLabel = "",
        isConfirmLoading = isDownloading,
        onDismiss = { if (!isDownloading) onDismissRequest() }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                VittifyChip(
                    label = "v${updateInfo.versionName}",
                    variant = VittifyChipVariant.StatusTag,
                    accentColor = MaterialTheme.colorScheme.primary
                )

                if (updateInfo.apkSize > 0) {
                    val sizeMb = String.format(
                        Locale.US,
                        "%.1f MB",
                        updateInfo.apkSize / (1024.0 * 1024.0)
                    )
                    Text(
                        text = sizeMb,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            VittifyPlatter(
                modifier = Modifier.heightIn(max = sizes.chartHeight),
                shape = shapes.input,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                border = null,
                contentPadding = PaddingValues(spacing.compact)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(spacing.tight)
                ) {
                    Text(
                        text = "What's new",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = updateInfo.changelog,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isDownloading) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.tight)
                ) {
                    VittifyLinearProgress(progress = downloadProgress)

                    val percentage = (downloadProgress * 100).toInt()
                    Text(
                        text = if (downloadProgress > 0f) {
                            "Downloading update... $percentage%"
                        } else {
                            "Starting download..."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.tight),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                VittifyButton(
                    text = if (isDownloading) "Downloading..." else "Update Now",
                    onClick = onUpdateClick,
                    variant = VittifyButtonVariant.Primary,
                    size = VittifyButtonSize.Large,
                    state = if (isDownloading) VittifyButtonState.Loading else VittifyButtonState.Default,
                    leadingIcon = if (isDownloading) null else Icons.Rounded.Download,
                    modifier = Modifier.fillMaxWidth()
                )

                VittifyButton(
                    text = "Skip",
                    onClick = onSkipClick,
                    variant = VittifyButtonVariant.Tonal,
                    size = VittifyButtonSize.Medium,
                    state = if (isDownloading) VittifyButtonState.Disabled else VittifyButtonState.Default,
                    modifier = Modifier.fillMaxWidth()
                )

                VittifyButton(
                    text = "Skip this update",
                    onClick = onSkipThisUpdateClick,
                    variant = VittifyButtonVariant.Text,
                    size = VittifyButtonSize.Compact,
                    state = if (isDownloading) VittifyButtonState.Disabled else VittifyButtonState.Default
                )
            }
        }
    }
}
