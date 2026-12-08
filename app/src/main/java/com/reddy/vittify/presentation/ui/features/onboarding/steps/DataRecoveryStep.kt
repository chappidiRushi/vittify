package com.reddy.vittify.presentation.ui.features.onboarding.steps

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.R
import com.reddy.vittify.data.cloud.CloudFileInfo
import com.reddy.vittify.data.generator.RandomDataConfig
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.RandomDataConfigSheet
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLinearProgress
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLoadingIndicator
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Step 3: Data Recovery (Cloud Backup, Local Backup, or Sample Data).
 */
@Composable
fun DataRecoveryStep(
    isGoogleDriveSignedIn: Boolean,
    googleDriveEmail: String?,
    remoteSnapshots: List<CloudFileInfo>,
    isLoadingSnapshots: Boolean,
    isRestoring: Boolean,
    restoreProgress: Int,
    restoreStatusMessage: String?,
    showPassphraseDialog: Boolean,
    passphraseInput: String,
    onPassphraseChange: (String) -> Unit,
    onConfirmPassphrase: () -> Unit,
    onDismissPassphraseDialog: () -> Unit,
    onSignInGoogleDrive: () -> Unit,
    onSignOutGoogleDrive: () -> Unit,
    onRefreshSnapshots: () -> Unit,
    onRestoreSnapshot: (CloudFileInfo) -> Unit,
    onRestoreLocalBackup: (Uri) -> Unit,
    isGeneratingSampleData: Boolean = false,
    sampleDataProgress: Int = 0,
    sampleDataStatusMessage: String? = null,
    isSampleDataSeeded: Boolean = false,
    onGenerateRandomData: (RandomDataConfig) -> Unit = {},
    onClearRandomData: () -> Unit = {},
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let(onRestoreLocalBackup)
    }

    var showRandomDataConfigSheet by remember { mutableStateOf(false) }
    val isBusy = isRestoring || isGeneratingSampleData
    val actionState = if (isBusy) VittifyButtonState.Disabled else VittifyButtonState.Default

    OnboardingStepLayout(
        title = stringResource(R.string.data_recovery_title),
        subtitle = stringResource(R.string.data_recovery_subtitle),
        modifier = modifier,
        footer = {
            VittifyButton(
                text = stringResource(R.string.skip_restore_action),
                onClick = onSkip,
                variant = VittifyButtonVariant.Primary,
                size = VittifyButtonSize.Large,
                state = actionState,
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        AnimatedVisibility(
            visible = isBusy,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            val activeProgress = if (isGeneratingSampleData) sampleDataProgress else restoreProgress
            val activeMessage = if (isGeneratingSampleData) {
                sampleDataStatusMessage ?: "Generating random financial history..."
            } else {
                restoreStatusMessage ?: stringResource(R.string.restoring_progress_format, restoreProgress)
            }
            VittifyPlatter(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    Text(
                        text = activeMessage,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    VittifyLinearProgress(progress = activeProgress / 100f)
                }
            }
        }

        // Section 1: Cloud Restore (Google Drive)
        VittifyPlatter {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                RecoverySectionHeader(
                    icon = Icons.Rounded.CloudQueue,
                    tone = VittifyBadgeTone.BLUE,
                    title = stringResource(R.string.restore_online_title),
                    subtitle = stringResource(R.string.restore_online_desc),
                    trailingContent = if (isGoogleDriveSignedIn) {
                        {
                            VittifyIconButton(
                                icon = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.refresh),
                                variant = VittifyIconButtonVariant.Tonal,
                                onClick = onRefreshSnapshots
                            )
                        }
                    } else null
                )

                if (!isGoogleDriveSignedIn) {
                    VittifyButton(
                        text = stringResource(R.string.sign_in_with_google_drive),
                        onClick = onSignInGoogleDrive,
                        variant = VittifyButtonVariant.Tonal,
                        size = VittifyButtonSize.Medium,
                        leadingIcon = Icons.Rounded.CloudQueue,
                        state = actionState,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    VittifyListItem(
                        position = ListItemPosition.Single,
                        headline = {
                            Text(
                                text = stringResource(R.string.signed_in),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        supporting = {
                            Text(
                                text = googleDriveEmail.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        trailing = {
                            VittifyChip(
                                label = stringResource(R.string.sign_out),
                                variant = VittifyChipVariant.Action,
                                accentColor = VittifyTheme.colors.expense,
                                compact = true,
                                onClick = onSignOutGoogleDrive
                            )
                        }
                    )

                    when {
                        isLoadingSnapshots -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = spacing.compact),
                                contentAlignment = Alignment.Center
                            ) {
                                VittifyLoadingIndicator()
                            }
                        }

                        remoteSnapshots.isEmpty() -> {
                            Text(
                                text = stringResource(R.string.no_cloud_backups_found),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        else -> {
                            Text(
                                text = stringResource(R.string.available_cloud_backups),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.hairline)) {
                                remoteSnapshots.forEachIndexed { index, snapshot ->
                                    RemoteSnapshotItemRow(
                                        snapshot = snapshot,
                                        position = ListItemPosition.from(index, remoteSnapshots.size),
                                        isBusy = isBusy,
                                        onRestoreClick = { onRestoreSnapshot(snapshot) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 2: Local Backup File
        VittifyPlatter {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                RecoverySectionHeader(
                    icon = Icons.Rounded.FolderOpen,
                    tone = VittifyBadgeTone.CYAN,
                    title = stringResource(R.string.restore_local_title),
                    subtitle = stringResource(R.string.restore_local_desc)
                )

                VittifyButton(
                    text = stringResource(R.string.browse_backup_file),
                    onClick = {
                        filePickerLauncher.launch(arrayOf("application/zip", "application/json", "*/*"))
                    },
                    variant = VittifyButtonVariant.Outlined,
                    size = VittifyButtonSize.Medium,
                    leadingIcon = Icons.Rounded.CloudDownload,
                    state = actionState,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Section 3: Explore with Sample Data
        VittifyPlatter {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                RecoverySectionHeader(
                    icon = Icons.Rounded.AutoAwesome,
                    tone = VittifyBadgeTone.PURPLE,
                    title = "Explore with Sample Data",
                    subtitle = "Generate realistic accounts, multi-currency history & budgets to preview"
                )

                VittifyButton(
                    text = if (isSampleDataSeeded) "Regenerate Sample Data" else "Generate Sample Data",
                    onClick = { showRandomDataConfigSheet = true },
                    variant = VittifyButtonVariant.Tonal,
                    size = VittifyButtonSize.Medium,
                    state = actionState,
                    modifier = Modifier.fillMaxWidth()
                )

                if (isSampleDataSeeded) {
                    VittifyButton(
                        text = "Clear Sample Data",
                        onClick = onClearRandomData,
                        variant = VittifyButtonVariant.Text,
                        size = VittifyButtonSize.Compact,
                        state = actionState,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (showRandomDataConfigSheet) {
        RandomDataConfigSheet(
            onDismiss = { showRandomDataConfigSheet = false },
            onGenerate = { config ->
                showRandomDataConfigSheet = false
                onGenerateRandomData(config)
            }
        )
    }

    if (showPassphraseDialog) {
        VittifyDialog(
            title = stringResource(R.string.enter_decrypt_passphrase),
            onDismiss = onDismissPassphraseDialog,
            icon = Icons.Rounded.Lock,
            tone = VittifyDialogTone.Info,
            confirmLabel = stringResource(R.string.decrypt_and_restore),
            dismissLabel = stringResource(R.string.cancel),
            confirmEnabled = passphraseInput.isNotBlank(),
            onConfirm = onConfirmPassphrase
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                Text(
                    text = stringResource(R.string.encrypted_backup_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                VittifyTextField(
                    value = passphraseInput,
                    onValueChange = onPassphraseChange,
                    placeholder = stringResource(R.string.passphrase_hint),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
            }
        }
    }
}

@Composable
private fun RecoverySectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tone: VittifyBadgeTone,
    title: String,
    subtitle: String,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.compact),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VittifyCategoryBadge(
            iconSpec = VittifyIconSpec.Vector(icon),
            tone = tone,
            badgeShape = VittifyBadgeShape.Circle,
            badgeSize = sizes.avatarSm,
            iconSize = sizes.iconMd
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        trailingContent?.invoke()
    }
}

@Composable
private fun RemoteSnapshotItemRow(
    snapshot: CloudFileInfo,
    position: ListItemPosition,
    isBusy: Boolean,
    onRestoreClick: () -> Unit
) {
    val isEncrypted = snapshot.name.endsWith(".enc")
    val formattedDate = remember(snapshot.lastModified) {
        SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.getDefault()).format(Date(snapshot.lastModified))
    }
    val formattedSize = remember(snapshot.size) {
        val kb = snapshot.size / 1024
        if (kb > 1024) String.format(Locale.getDefault(), "%.1f MB", kb / 1024f) else "$kb KB"
    }

    VittifyListItem(
        position = position,
        onClick = if (isBusy) null else onRestoreClick,
        leading = if (isEncrypted) {
            {
                VittifyCategoryBadge(
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Lock),
                    tone = VittifyBadgeTone.BLUE,
                    badgeShape = VittifyBadgeShape.Circle,
                    badgeSize = VittifyTheme.sizes.avatarSm,
                    iconSize = VittifyTheme.sizes.iconSm
                )
            }
        } else null,
        headline = {
            Text(
                text = formattedDate,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        supporting = {
            Text(
                text = "$formattedSize • ${snapshot.name}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailing = {
            VittifyChip(
                label = stringResource(R.string.restore_action),
                variant = VittifyChipVariant.Action,
                compact = true,
                onClick = if (isBusy) null else onRestoreClick
            )
        }
    )
}
