package com.reddy.vittify.presentation.ui.features.update

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.DialogProperties
import com.reddy.vittify.data.update.model.AppUpdateInfo
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLinearProgress
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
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
    val elevation = VittifyTheme.elevation
    val border = VittifyTheme.platterBorder()

    BasicAlertDialog(
        onDismissRequest = {
            if (!isDownloading) onDismissRequest()
        },
        properties = DialogProperties(
            dismissOnBackPress = !isDownloading,
            dismissOnClickOutside = !isDownloading,
            usePlatformDefaultWidth = false
        ),
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .padding(vertical = spacing.standard)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shapes.dialog)
                .then(if (border != null) Modifier.border(border, shapes.dialog) else Modifier),
            shape = shapes.dialog,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            tonalElevation = elevation.dialog
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(spacing.section),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.standard)
            ) {
                VittifyCategoryBadge(
                    iconSpec = VittifyIconSpec.Vector(
                        if (updateInfo.isBeta) Icons.Rounded.RocketLaunch else Icons.Rounded.SystemUpdate
                    ),
                    badgeShape = VittifyBadgeShape.Squircle,
                    badgeSize = sizes.settingsBadge,
                    iconSize = sizes.iconLg,
                    containerColorOverride = if (updateInfo.isBeta) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColorOverride = if (updateInfo.isBeta) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    }
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.tight)
                ) {
                    Text(
                        text = if (updateInfo.isBeta) "New Beta Build Available" else "New Update Available",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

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
}
