package com.reddy.vittify.presentation.ui.features.sync

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.core.content.ContextCompat
import com.reddy.vittify.R
import com.reddy.vittify.data.sync.ViewMode
import com.reddy.vittify.data.sync.model.DiscoveredNearbyDevice
import com.reddy.vittify.data.sync.model.IncomingPairRequest
import com.reddy.vittify.data.sync.model.OutgoingPairState
import com.reddy.vittify.data.sync.transport.ConnectionState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherStyle
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLoadingIndicator
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyProfileAvatar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

private val SYNC_FULL_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, yyyy · HH:mm", Locale.getDefault())
private val SYNC_SHORT_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM dd, HH:mm:ss", Locale.getDefault())
private val SYNC_COMPACT_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM dd, HH:mm", Locale.getDefault())
private val UTC_HOUR_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:00 'UTC'", Locale.US)
private val LOCAL_TIME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

private enum class InlineQrTab {
    SHOW_QR,
    SCAN_QR
}

fun requiredP2pPermissions(): List<String> = buildList {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(Manifest.permission.BLUETOOTH_SCAN)
        add(Manifest.permission.BLUETOOTH_ADVERTISE)
        add(Manifest.permission.BLUETOOTH_CONNECT)
        add(Manifest.permission.NEARBY_WIFI_DEVICES)
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        add(Manifest.permission.BLUETOOTH_SCAN)
        add(Manifest.permission.BLUETOOTH_ADVERTISE)
        add(Manifest.permission.BLUETOOTH_CONNECT)
        add(Manifest.permission.ACCESS_FINE_LOCATION)
    } else {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
    }
}

fun hasAllP2pPermissions(context: Context): Boolean = requiredP2pPermissions().all { permission ->
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}

fun formatP2pTimestamp(
    timestampMillis: Long,
    includeSeconds: Boolean = false,
    includeYear: Boolean = false,
    fallback: String = "Never"
): String {
    if (timestampMillis <= 0L) return fallback
    val instant = Instant.ofEpochMilli(timestampMillis)
    val zoneId = ZoneId.systemDefault()
    val formatter = when {
        includeYear -> SYNC_FULL_FORMATTER
        includeSeconds -> SYNC_SHORT_FORMATTER
        else -> SYNC_COMPACT_FORMATTER
    }
    return formatter.format(instant.atZone(zoneId))
}

fun formatNextUtcHourWindow(): Pair<String, String> {
    val nextUtcMillis = ((System.currentTimeMillis() / 3_600_000L) + 1L) * 3_600_000L
    val instant = Instant.ofEpochMilli(nextUtcMillis)
    val utcText = UTC_HOUR_FORMATTER.format(instant.atOffset(ZoneOffset.UTC))
    val localText = LOCAL_TIME_FORMATTER.format(instant.atZone(ZoneId.systemDefault()))
    return utcText to localText
}

fun formatNextHourlySyncLocalTime(): String {
    val nextUtcMillis = ((System.currentTimeMillis() / 3_600_000L) + 1L) * 3_600_000L
    return LOCAL_TIME_FORMATTER.format(Instant.ofEpochMilli(nextUtcMillis).atZone(ZoneId.systemDefault()))
}

@Composable
fun P2pPermissionBanner(
    title: String,
    message: String,
    actionLabel: String,
    onGrantClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    VittifyInlineBanner(
        title = title,
        message = message,
        tone = VittifyBannerTone.Error,
        icon = Icons.Rounded.Bluetooth,
        primaryActionLabel = actionLabel,
        onPrimaryAction = onGrantClick,
        modifier = modifier
    )
}

@Composable
fun P2pConnectionStatusBadge(
    isEnabled: Boolean,
    connectionState: ConnectionState,
    prefix: String? = "Local",
    calmOfflineLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val semanticColors = VittifyTheme.colors
    val colorScheme = MaterialTheme.colorScheme

    val isConnected = connectionState is ConnectionState.Connected
    val isConnecting = connectionState is ConnectionState.Searching || connectionState is ConnectionState.Connecting
    val formatLabel: (String) -> String = { text ->
        if (prefix.isNullOrBlank()) text else "$prefix: $text"
    }

    val (label, icon, accent) = when {
        !isEnabled -> Triple(
            formatLabel(stringResource(R.string.partner_status_off)),
            Icons.Rounded.LinkOff,
            colorScheme.outline
        )
        isConnected -> Triple(
            if (prefix.isNullOrBlank()) stringResource(R.string.partner_status_nearby) else "$prefix: Connected",
            Icons.Rounded.CheckCircle,
            semanticColors.success
        )
        isConnecting -> Triple(
            if (prefix.isNullOrBlank()) {
                if (connectionState is ConnectionState.Searching) {
                    stringResource(R.string.partner_status_searching)
                } else {
                    stringResource(R.string.partner_status_connecting)
                }
            } else {
                "$prefix: ${if (connectionState is ConnectionState.Searching) "Searching" else "Connecting"}"
            },
            Icons.Rounded.Sync,
            semanticColors.warning
        )
        else -> Triple(
            calmOfflineLabel ?: formatLabel("Disconnected"),
            Icons.Rounded.ErrorOutline,
            if (calmOfflineLabel != null) colorScheme.onSurfaceVariant else colorScheme.error
        )
    }

    VittifyChip(
        label = label,
        variant = VittifyChipVariant.StatusTag,
        leadingIcon = icon,
        accentColor = accent,
        compact = true,
        modifier = modifier
    )
}

@Composable
fun DeviceNameRow(
    deviceName: String,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sizes = VittifyTheme.sizes

    VittifyListItem(
        position = ListItemPosition.Single,
        onClick = onEditClick,
        modifier = modifier,
        leading = {
            VittifyCategoryBadge(
                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Devices),
                tone = VittifyBadgeTone.BLUE,
                badgeShape = VittifyBadgeShape.Squircle,
                badgeSize = sizes.categoryBadge,
                iconSize = sizes.iconMd
            )
        },
        headline = {
            Text(
                text = stringResource(R.string.partner_your_device_label),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        supporting = {
            Text(
                text = deviceName.ifBlank { Build.MODEL ?: "Android" },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailing = {
            VittifyIconButton(
                icon = Icons.Rounded.Edit,
                contentDescription = stringResource(R.string.partner_edit_device_name_cd),
                variant = VittifyIconButtonVariant.Tonal,
                onClick = onEditClick
            )
        }
    )
}

@Composable
fun DeviceRenameDialog(
    name: String,
    onNameChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val spacing = VittifyTheme.spacing

    VittifyDialog(
        title = stringResource(R.string.partner_rename_device_title),
        tone = VittifyDialogTone.Info,
        icon = Icons.Rounded.Devices,
        confirmLabel = stringResource(R.string.save),
        dismissLabel = stringResource(R.string.cancel),
        confirmEnabled = name.trim().isNotBlank(),
        onConfirm = onSave,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            Text(
                text = stringResource(R.string.partner_rename_device_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            VittifyTextField(
                value = name,
                onValueChange = onNameChange,
                placeholder = stringResource(R.string.partner_rename_device_placeholder),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun NearbyDevicesCard(
    nearbyDevices: ImmutableList<DiscoveredNearbyDevice>,
    outgoingPairState: OutgoingPairState,
    isDiscoveryActive: Boolean,
    hasPermissions: Boolean,
    onRequestPermissions: () -> Unit,
    onTapDevice: (DiscoveredNearbyDevice) -> Unit,
    onCancelOutgoing: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val semanticColors = VittifyTheme.colors

    if (!hasPermissions) {
        P2pPermissionBanner(
            title = stringResource(R.string.partner_permissions_title),
            message = stringResource(R.string.partner_permissions_message),
            actionLabel = stringResource(R.string.partner_permissions_grant),
            onGrantClick = onRequestPermissions,
            modifier = modifier
        )
        return
    }

    when (outgoingPairState) {
        is OutgoingPairState.Requesting -> {
            VittifyPlatter(
                modifier = modifier.fillMaxWidth(),
                shape = shapes.hero,
                containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(
                                R.string.partner_waiting_approval_title,
                                outgoingPairState.targetDeviceName
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        VittifyChip(
                            label = stringResource(R.string.partner_waiting_approval_pending),
                            variant = VittifyChipVariant.StatusTag,
                            accentColor = semanticColors.warning,
                            compact = true
                        )
                    }

                    Text(
                        text = if (outgoingPairState.authDigits != null) {
                            stringResource(R.string.partner_waiting_approval_hint)
                        } else {
                            stringResource(R.string.partner_waiting_connecting)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (outgoingPairState.authDigits != null) {
                        VittifyPlatter(
                            modifier = Modifier.fillMaxWidth(),
                            shape = shapes.input,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentPadding = PaddingValues(vertical = spacing.compact)
                        ) {
                            Text(
                                text = outgoingPairState.authDigits,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = spacing.tight),
                            contentAlignment = Alignment.Center
                        ) {
                            VittifyLoadingIndicator(modifier = Modifier.size(sizes.iconLg))
                        }
                    }

                    VittifyButton(
                        text = stringResource(R.string.cancel),
                        variant = VittifyButtonVariant.Tonal,
                        size = VittifyButtonSize.Medium,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onCancelOutgoing
                    )
                }
            }
        }

        is OutgoingPairState.Failed -> {
            VittifyInlineBanner(
                title = outgoingPairState.reason,
                message = stringResource(R.string.partner_nearby_empty),
                tone = VittifyBannerTone.Warning,
                icon = Icons.Rounded.ErrorOutline,
                primaryActionLabel = stringResource(R.string.partner_sync_dismiss),
                onPrimaryAction = onDismissError,
                modifier = modifier
            )
        }

        is OutgoingPairState.Idle -> {
            VittifyPlatter(
                modifier = modifier.fillMaxWidth(),
                shape = shapes.hero,
                containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                        ) {
                            VittifyCategoryBadge(
                                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Wifi),
                                tone = VittifyBadgeTone.CYAN,
                                badgeShape = VittifyBadgeShape.Squircle,
                                badgeSize = sizes.categoryBadge,
                                iconSize = sizes.iconMd
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.partner_nearby_devices_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = stringResource(R.string.partner_nearby_devices_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (isDiscoveryActive) {
                            VittifyChip(
                                label = stringResource(R.string.partner_nearby_scanning),
                                variant = VittifyChipVariant.StatusTag,
                                leadingIcon = Icons.Rounded.Sync,
                                accentColor = semanticColors.success,
                                compact = true
                            )
                        }
                    }

                    if (nearbyDevices.isEmpty()) {
                        VittifyPlatter(
                            modifier = Modifier.fillMaxWidth(),
                            shape = shapes.input,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentPadding = PaddingValues(
                                horizontal = spacing.standard,
                                vertical = spacing.compact
                            )
                        ) {
                            Text(
                                text = stringResource(R.string.partner_nearby_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                            nearbyDevices.forEachIndexed { index, device ->
                                val position = when {
                                    nearbyDevices.size == 1 -> ListItemPosition.Single
                                    index == 0 -> ListItemPosition.Top
                                    index == nearbyDevices.lastIndex -> ListItemPosition.Bottom
                                    else -> ListItemPosition.Middle
                                }
                                VittifyListItem(
                                    position = position,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    onClick = { onTapDevice(device) },
                                    leading = {
                                        VittifyCategoryBadge(
                                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.DevicesOther),
                                            tone = VittifyBadgeTone.BLUE,
                                            badgeShape = VittifyBadgeShape.Squircle,
                                            badgeSize = sizes.categoryBadge,
                                            iconSize = sizes.iconMd
                                        )
                                    },
                                    headline = {
                                        Text(
                                            text = device.deviceName,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    supporting = {
                                        Text(
                                            text = stringResource(R.string.partner_nearby_tap_to_pair),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    trailing = {
                                        VittifyButton(
                                            text = stringResource(R.string.partner_nearby_pair_action),
                                            variant = VittifyButtonVariant.Primary,
                                            size = VittifyButtonSize.Compact,
                                            onClick = { onTapDevice(device) }
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PairApprovalDialog(
    request: IncomingPairRequest,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes

    VittifyDialog(
        title = stringResource(R.string.partner_approval_dialog_title, request.deviceName),
        tone = VittifyDialogTone.Info,
        icon = Icons.Rounded.Favorite,
        confirmLabel = stringResource(R.string.partner_approval_accept),
        dismissLabel = stringResource(R.string.partner_approval_decline),
        onConfirm = onAccept,
        onDismiss = onDecline
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            Text(
                text = stringResource(R.string.partner_approval_dialog_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            VittifyPlatter(
                modifier = Modifier.fillMaxWidth(),
                shape = shapes.input,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentPadding = PaddingValues(vertical = spacing.compact)
            ) {
                Text(
                    text = request.authDigits,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun InlineQrPairingCard(
    clusterId: String?,
    qrBitmap: Bitmap?,
    isGeneratingQr: Boolean,
    pairingInput: String,
    pairingError: String?,
    onPairingInputChange: (String) -> Unit,
    onApplyPairingCode: (String) -> Unit,
    onScanPartnerQrCamera: () -> Unit,
    onCopyCode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion

    var selectedTab by remember { mutableStateOf(InlineQrTab.SHOW_QR) }
    val showQrLabel = stringResource(R.string.tab_show_qr)
    val scanQrLabel = stringResource(R.string.tab_scan_qr)
    val tabOptions = remember(showQrLabel, scanQrLabel) {
        persistentListOf(
            VittifySwitcherOption(InlineQrTab.SHOW_QR, showQrLabel, Icons.Rounded.QrCode2),
            VittifySwitcherOption(InlineQrTab.SCAN_QR, scanQrLabel, Icons.Rounded.QrCodeScanner)
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.compact)
    ) {
        VittifySegmentedSwitcher(
            options = tabOptions,
            selected = selectedTab,
            onSelect = { selectedTab = it },
            style = VittifySwitcherStyle.Standard,
            modifier = Modifier.fillMaxWidth()
        )

        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                fadeIn(motion.quickTweenFloatSpec) togetherWith fadeOut(motion.quickTweenFloatSpec)
            },
            label = "inline_qr_pairing_tab"
        ) { tab ->
            if (tab == InlineQrTab.SHOW_QR) {
                VittifyPlatter(contentPadding = PaddingValues(spacing.compact)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.compact)
                    ) {
                        // White quiet zone required for camera QR readability even in dark mode
                        Surface(
                            shape = shapes.large,
                            color = Color.White,
                            tonalElevation = VittifyTheme.elevation.none,
                            modifier = Modifier
                                .widthIn(max = sizes.chartHeight + spacing.huge)
                                .fillMaxWidth()
                                .aspectRatio(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(spacing.micro),
                                contentAlignment = Alignment.Center
                            ) {
                                if (qrBitmap != null && !isGeneratingQr) {
                                    Image(
                                        bitmap = qrBitmap.asImageBitmap(),
                                        contentDescription = stringResource(R.string.qr_code),
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    VittifyLoadingIndicator()
                                }
                            }
                        }

                        clusterId?.let { code ->
                            VittifyListItem(
                                position = ListItemPosition.Single,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                leading = {
                                    VittifyCategoryBadge(
                                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Key),
                                        tone = VittifyBadgeTone.BLUE,
                                        badgeShape = VittifyBadgeShape.Squircle,
                                        badgeSize = sizes.categoryBadge,
                                        iconSize = sizes.iconMd
                                    )
                                },
                                headline = {
                                    Text(
                                        text = stringResource(R.string.partner_pairing_key_label),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                supporting = {
                                    Text(
                                        text = code,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                trailing = {
                                    VittifyChip(
                                        label = stringResource(R.string.copy_code_action),
                                        variant = VittifyChipVariant.Action,
                                        leadingIcon = Icons.Rounded.ContentCopy,
                                        compact = true,
                                        onClick = { onCopyCode(code) }
                                    )
                                }
                            )
                        }
                    }
                }
            } else {
                VittifyPlatter {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.compact)
                    ) {
                        VittifyButton(
                            text = stringResource(R.string.scan_partner_qr_camera),
                            onClick = onScanPartnerQrCamera,
                            variant = VittifyButtonVariant.Primary,
                            size = VittifyButtonSize.Large,
                            leadingIcon = Icons.Rounded.QrCodeScanner,
                            modifier = Modifier.fillMaxWidth()
                        )

                        HorizontalDivider(color = VittifyTheme.dividerColor())

                        VittifyTextField(
                            value = pairingInput,
                            onValueChange = onPairingInputChange,
                            label = stringResource(R.string.or_enter_code_manually),
                            placeholder = stringResource(R.string.pairing_code_placeholder),
                            errorText = pairingError,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        VittifyButton(
                            text = stringResource(R.string.pair_with_code_action),
                            onClick = { onApplyPairingCode(pairingInput) },
                            variant = VittifyButtonVariant.Tonal,
                            size = VittifyButtonSize.Medium,
                            state = if (pairingInput.isNotBlank()) VittifyButtonState.Default else VittifyButtonState.Disabled,
                            leadingIcon = Icons.Rounded.Key,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun P2pQrCodeDialog(
    title: String,
    subtitle: String,
    helperHint: String,
    qrBitmap: Bitmap?,
    clusterId: String?,
    codePrefix: String,
    confirmLabel: String = "Done",
    onDismiss: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    VittifyDialog(
        title = title,
        tone = VittifyDialogTone.Info,
        icon = Icons.Rounded.QrCode2,
        confirmLabel = confirmLabel,
        dismissLabel = "",
        onConfirm = onDismiss,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Text(
                text = helperHint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(spacing.micro))

            if (qrBitmap != null) {
                val imageBitmap = remember(qrBitmap) { qrBitmap.asImageBitmap() }
                VittifyPlatter(
                    modifier = Modifier.size(sizes.chartHeight + spacing.huge),
                    shape = shapes.hero,
                    containerColor = Color.White,
                    contentPadding = PaddingValues(spacing.tight)
                ) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = title,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                Box(
                    modifier = Modifier.size(sizes.avatarLg),
                    contentAlignment = Alignment.Center
                ) {
                    VittifyLoadingIndicator()
                }
            }

            if (!clusterId.isNullOrBlank()) {
                Text(
                    text = "$codePrefix: $clusterId",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun P2pPairCodeDialog(
    title: String,
    prompt: String,
    placeholder: String,
    confirmLabel: String,
    code: String,
    onCodeChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    errorText: String? = null
) {
    val spacing = VittifyTheme.spacing

    VittifyDialog(
        title = title,
        tone = VittifyDialogTone.Info,
        icon = Icons.Rounded.QrCodeScanner,
        confirmLabel = confirmLabel,
        dismissLabel = "Cancel",
        confirmEnabled = code.isNotBlank(),
        onConfirm = onConfirm,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            Text(
                text = prompt,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            VittifyTextField(
                value = code,
                onValueChange = onCodeChange,
                placeholder = placeholder,
                errorText = errorText,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun P2pStatRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun CoupleOverlapAvatars(
    userProfileImageUri: Uri?,
    userBackgroundColor: Color,
    partnerProfileImageUri: Uri?,
    partnerBackgroundColor: Color,
    avatarSize: Dp = VittifyTheme.sizes.iconXs,
    modifier: Modifier = Modifier
) {
    val shapes = VittifyTheme.shapes
    val sizes = VittifyTheme.sizes
    val ringColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val overlapOffset = avatarSize * 0.6f

    Box(
        modifier = modifier
            .width(avatarSize + overlapOffset)
            .height(avatarSize),
        contentAlignment = Alignment.CenterStart
    ) {
        VittifyProfileAvatar(
            profileImageUri = userProfileImageUri,
            backgroundColor = userBackgroundColor,
            size = avatarSize,
            defaultAvatarRes = R.drawable.avatar_1,
            modifier = Modifier.border(sizes.borderThin, ringColor, shapes.pill)
        )
        VittifyProfileAvatar(
            profileImageUri = partnerProfileImageUri,
            backgroundColor = partnerBackgroundColor,
            size = avatarSize,
            defaultAvatarRes = R.drawable.avatar_2,
            modifier = Modifier
                .offset(x = overlapOffset)
                .border(sizes.borderThin, ringColor, shapes.pill)
        )
    }
}

@Composable
fun rememberCoupleSwitcherOptions(
    effectiveUserName: String,
    effectivePartnerName: String,
    userProfileImageUri: Uri?,
    userBackgroundColor: Color,
    partnerProfileImageUri: Uri?,
    partnerBackgroundColor: Color,
    isPartnerOnline: Boolean
): ImmutableList<VittifySwitcherOption<ViewMode>> {
    val sizes = VittifyTheme.sizes
    val onlineDotColor = if (isPartnerOnline) {
        VittifyTheme.colors.success
    } else {
        MaterialTheme.colorScheme.outline
    }

    return remember(
        effectiveUserName,
        effectivePartnerName,
        userProfileImageUri,
        userBackgroundColor,
        partnerProfileImageUri,
        partnerBackgroundColor,
        onlineDotColor
    ) {
        persistentListOf(
            VittifySwitcherOption(
                value = ViewMode.PERSONAL,
                label = effectiveUserName,
                leadingContent = {
                    VittifyProfileAvatar(
                        profileImageUri = userProfileImageUri,
                        backgroundColor = userBackgroundColor,
                        size = sizes.avatarMicro,
                        defaultAvatarRes = R.drawable.avatar_1
                    )
                }
            ),
            VittifySwitcherOption(
                value = ViewMode.COMBINED,
                label = "Both",
                leadingContent = {
                    CoupleOverlapAvatars(
                        userProfileImageUri = userProfileImageUri,
                        userBackgroundColor = userBackgroundColor,
                        partnerProfileImageUri = partnerProfileImageUri,
                        partnerBackgroundColor = partnerBackgroundColor,
                        avatarSize = sizes.iconXxs
                    )
                }
            ),
            VittifySwitcherOption(
                value = ViewMode.PARTNER,
                label = effectivePartnerName,
                statusDotColor = onlineDotColor,
                leadingContent = {
                    VittifyProfileAvatar(
                        profileImageUri = partnerProfileImageUri,
                        backgroundColor = partnerBackgroundColor,
                        size = sizes.avatarMicro,
                        defaultAvatarRes = R.drawable.avatar_2
                    )
                }
            )
        )
    }
}
