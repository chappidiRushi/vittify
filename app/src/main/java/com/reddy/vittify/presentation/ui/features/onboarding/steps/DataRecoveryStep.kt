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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.R
import com.reddy.vittify.data.cloud.CloudFileInfo
import com.reddy.vittify.data.generator.RandomDataConfig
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
import com.reddy.vittify.presentation.ui.components.foundation.VittifyExpressiveHeadline
import com.reddy.vittify.presentation.ui.components.foundation.VittifyGroupedList
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyRollingNumber
import com.reddy.vittify.presentation.ui.components.foundation.VittifySurface
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTextEffect
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.theme.VittifyShadowTier
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.persistentListOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Immutable
private enum class RecoveryOption {
    GOOGLE_DRIVE,
    DEVICE_BACKUP,
    SAMPLE_DATA
}

/**
 * Step 3: Data Recovery (Google Drive backup, local backup file, sample data, or start fresh).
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
    val shapes = VittifyTheme.shapes
    val sizes = VittifyTheme.sizes
    val alpha = VittifyTheme.alpha
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let(onRestoreLocalBackup)
    }

    var showRandomDataConfigSheet by remember { mutableStateOf(false) }
    val isBusy = isRestoring || isGeneratingSampleData
    val actionState = if (isBusy) VittifyButtonState.Disabled else VittifyButtonState.Default
    val headlineText = stringResource(R.string.data_recovery_title)
    val headlineAccent = stringResource(R.string.data_recovery_headline_accent)
    val recoveryOptions = remember {
        persistentListOf(
            RecoveryOption.GOOGLE_DRIVE,
            RecoveryOption.DEVICE_BACKUP,
            RecoveryOption.SAMPLE_DATA
        )
    }

    OnboardingStepLayout(
        title = headlineText,
        subtitle = stringResource(R.string.data_recovery_subtitle),
        modifier = modifier,
        centerContent = true,
        titleContent = {
            VittifyExpressiveHeadline(
                text = headlineText,
                accentText = headlineAccent,
                effect = VittifyTextEffect.WordRise,
                replayKey = "restore_headline"
            )
        },
        footer = {
            VittifyButton(
                text = if (isSampleDataSeeded) {
                    stringResource(R.string.continue_action)
                } else {
                    stringResource(R.string.start_fresh_action)
                },
                onClick = onSkip,
                variant = VittifyButtonVariant.Primary,
                size = VittifyButtonSize.Large,
                trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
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
            val activeProgress = (if (isGeneratingSampleData) sampleDataProgress else restoreProgress)
                .coerceIn(0, 100)
            val activeMessage = if (isGeneratingSampleData) {
                sampleDataStatusMessage ?: stringResource(R.string.sample_data_generating_default)
            } else {
                restoreStatusMessage ?: stringResource(R.string.restoring_backup_default)
            }
            VittifyPlatter(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeMessage,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = spacing.tight),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        VittifySurface(
                            shape = shapes.pill,
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = alpha.badgeContainer),
                            shadowTier = VittifyShadowTier.Subtle
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = spacing.tight,
                                    vertical = spacing.micro
                                ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                VittifyRollingNumber(
                                    value = activeProgress,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    VittifyLinearProgress(progress = activeProgress / 100f)
                }
            }
        }

        VittifyGroupedList(items = recoveryOptions) { _, position, option ->
            VittifySurface(
                shape = shapes.forListPosition(position),
                containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainerLow),
                shadowTier = VittifyShadowTier.Subtle,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    when (option) {
                        RecoveryOption.GOOGLE_DRIVE -> {
                            VittifyListItem(
                                position = null,
                                containerColor = Color.Transparent,
                                onClick = if (!isBusy && !isGoogleDriveSignedIn) onSignInGoogleDrive else null,
                                leading = {
                                    VittifyCategoryBadge(
                                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.CloudQueue),
                                        tone = VittifyBadgeTone.BLUE,
                                        badgeShape = VittifyBadgeShape.Squircle,
                                        badgeSize = sizes.avatarSm,
                                        iconSize = sizes.iconMd
                                    )
                                },
                                headline = {
                                    Text(
                                        text = stringResource(R.string.restore_online_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                supporting = {
                                    Text(
                                        text = stringResource(R.string.restore_online_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                trailing = if (!isGoogleDriveSignedIn) {
                                    {
                                        VittifyChip(
                                            label = stringResource(R.string.restore_connect_action),
                                            variant = VittifyChipVariant.Action,
                                            accentColor = MaterialTheme.colorScheme.primary,
                                            compact = true,
                                            onClick = if (isBusy) null else onSignInGoogleDrive
                                        )
                                    }
                                } else null
                            )

                            AnimatedVisibility(
                                visible = isGoogleDriveSignedIn,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = spacing.standard,
                                            end = spacing.standard,
                                            bottom = spacing.standard
                                        ),
                                    verticalArrangement = Arrangement.spacedBy(spacing.tight)
                                ) {
                                    VittifySurface(
                                        shape = shapes.input,
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shadowTier = VittifyShadowTier.Subtle,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(
                                                    horizontal = spacing.compact,
                                                    vertical = spacing.tight
                                                ),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                                        ) {
                                            Text(
                                                text = googleDriveEmail.orEmpty(),
                                                modifier = Modifier.weight(1f),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            VittifyIconButton(
                                                icon = Icons.Rounded.Refresh,
                                                contentDescription = stringResource(R.string.refresh),
                                                variant = VittifyIconButtonVariant.Tonal,
                                                compactWidth = true,
                                                enabled = !isBusy && !isLoadingSnapshots,
                                                onClick = onRefreshSnapshots
                                            )
                                            VittifyChip(
                                                label = stringResource(R.string.sign_out),
                                                variant = VittifyChipVariant.Action,
                                                accentColor = VittifyTheme.colors.expense,
                                                compact = true,
                                                onClick = if (isBusy) null else onSignOutGoogleDrive
                                            )
                                        }
                                    }

                                    when {
                                        isLoadingSnapshots -> {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = spacing.tight),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                VittifyLoadingIndicator()
                                            }
                                        }

                                        remoteSnapshots.isEmpty() -> {
                                            Text(
                                                text = stringResource(R.string.no_cloud_backups_found),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = spacing.micro)
                                            )
                                        }

                                        else -> {
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)
                                            ) {
                                                remoteSnapshots.forEachIndexed { index, snapshot ->
                                                    RemoteSnapshotItemRow(
                                                        snapshot = snapshot,
                                                        position = ListItemPosition.from(
                                                            index,
                                                            remoteSnapshots.size
                                                        ),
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

                        RecoveryOption.DEVICE_BACKUP -> {
                            val openLocalPicker = {
                                filePickerLauncher.launch(
                                    arrayOf("application/zip", "application/json", "*/*")
                                )
                            }
                            VittifyListItem(
                                position = null,
                                containerColor = Color.Transparent,
                                onClick = if (isBusy) null else openLocalPicker,
                                leading = {
                                    VittifyCategoryBadge(
                                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.FolderOpen),
                                        tone = VittifyBadgeTone.CYAN,
                                        badgeShape = VittifyBadgeShape.Squircle,
                                        badgeSize = sizes.avatarSm,
                                        iconSize = sizes.iconMd
                                    )
                                },
                                headline = {
                                    Text(
                                        text = stringResource(R.string.restore_local_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                supporting = {
                                    Text(
                                        text = stringResource(R.string.restore_local_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                trailing = {
                                    VittifyChip(
                                        label = stringResource(R.string.restore_browse_action),
                                        variant = VittifyChipVariant.Action,
                                        compact = true,
                                        onClick = if (isBusy) null else openLocalPicker
                                    )
                                }
                            )
                        }

                        RecoveryOption.SAMPLE_DATA -> {
                            val openSampleConfig = { showRandomDataConfigSheet = true }
                            VittifyListItem(
                                position = null,
                                containerColor = Color.Transparent,
                                onClick = if (isBusy) null else openSampleConfig,
                                leading = {
                                    VittifyCategoryBadge(
                                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.AutoAwesome),
                                        tone = if (isSampleDataSeeded) {
                                            VittifyBadgeTone.GREEN
                                        } else {
                                            VittifyBadgeTone.PURPLE
                                        },
                                        badgeShape = VittifyBadgeShape.Squircle,
                                        badgeSize = sizes.avatarSm,
                                        iconSize = sizes.iconMd
                                    )
                                },
                                headline = {
                                    Text(
                                        text = stringResource(R.string.sample_data_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                supporting = {
                                    Text(
                                        text = if (isSampleDataSeeded) {
                                            stringResource(R.string.sample_data_ready_desc)
                                        } else {
                                            stringResource(R.string.sample_data_desc)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                trailing = {
                                    if (isSampleDataSeeded) {
                                        VittifyChip(
                                            label = stringResource(R.string.sample_data_ready_badge),
                                            variant = VittifyChipVariant.StatusTag,
                                            accentColor = VittifyTheme.colors.income,
                                            compact = true
                                        )
                                    } else {
                                        VittifyChip(
                                            label = stringResource(R.string.restore_try_action),
                                            variant = VittifyChipVariant.Action,
                                            compact = true,
                                            onClick = if (isBusy) null else openSampleConfig
                                        )
                                    }
                                }
                            )

                            AnimatedVisibility(
                                visible = isSampleDataSeeded,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = spacing.standard,
                                            end = spacing.standard,
                                            bottom = spacing.compact
                                        ),
                                    horizontalArrangement = Arrangement.spacedBy(
                                        spacing.tight,
                                        Alignment.End
                                    )
                                ) {
                                    VittifyChip(
                                        label = stringResource(R.string.sample_data_regenerate_action),
                                        variant = VittifyChipVariant.Action,
                                        compact = true,
                                        onClick = if (isBusy) null else openSampleConfig
                                    )
                                    VittifyChip(
                                        label = stringResource(R.string.sample_data_clear_action),
                                        variant = VittifyChipVariant.Action,
                                        accentColor = VittifyTheme.colors.expense,
                                        compact = true,
                                        onClick = if (isBusy) null else onClearRandomData
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.tight),
            horizontalArrangement = Arrangement.spacedBy(spacing.tight, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                modifier = Modifier.size(sizes.iconXs),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.data_recovery_privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
private fun RemoteSnapshotItemRow(
    snapshot: CloudFileInfo,
    position: ListItemPosition,
    isBusy: Boolean,
    onRestoreClick: () -> Unit
) {
    val shapes = VittifyTheme.shapes
    val sizes = VittifyTheme.sizes
    val isEncrypted = snapshot.name.endsWith(".enc")
    val formattedDate = remember(snapshot.lastModified) {
        SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.getDefault()).format(Date(snapshot.lastModified))
    }
    val formattedSize = remember(snapshot.size) {
        val kb = snapshot.size / 1024
        if (kb > 1024) String.format(Locale.getDefault(), "%.1f MB", kb / 1024f) else "$kb KB"
    }

    VittifySurface(
        shape = shapes.forListPosition(position),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowTier = VittifyShadowTier.Subtle,
        modifier = Modifier.fillMaxWidth()
    ) {
        VittifyListItem(
            position = null,
            containerColor = Color.Transparent,
            onClick = if (isBusy) null else onRestoreClick,
            leading = if (isEncrypted) {
                {
                    VittifyCategoryBadge(
                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Lock),
                        tone = VittifyBadgeTone.BLUE,
                        badgeShape = VittifyBadgeShape.Circle,
                        badgeSize = sizes.avatarSm,
                        iconSize = sizes.iconSm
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
}
