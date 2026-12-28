package com.reddy.vittify.presentation.ui.features.sync.p2p

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.data.sync.transport.ConnectionState
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifySnackbarHost
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceSwitch
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyConfirmDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.features.sync.P2pConnectionStatusBadge
import com.reddy.vittify.presentation.ui.features.sync.P2pPairCodeDialog
import com.reddy.vittify.presentation.ui.features.sync.P2pPermissionBanner
import com.reddy.vittify.presentation.ui.features.sync.P2pQrCodeDialog
import com.reddy.vittify.presentation.ui.features.sync.P2pStatRow
import com.reddy.vittify.presentation.ui.features.sync.formatP2pTimestamp
import com.reddy.vittify.presentation.ui.features.sync.hasAllP2pPermissions
import com.reddy.vittify.presentation.ui.features.sync.requiredP2pPermissions
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun P2pSyncScreen(
    onNavigateBack: () -> Unit,
    viewModel: P2pSyncViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var permissionsGranted by remember { mutableStateOf(hasAllP2pPermissions(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        permissionsGranted = results.values.all { it }
        if (permissionsGranted) {
            viewModel.toggleSync(true)
        }
    }

    var showResetConfirmDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.statusBanner) {
        uiState.statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    VittifyScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        scrollBehavior = scrollBehavior,
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = "Device-to-Device Sync",
                    showBackButton = true,
                    onBackClick = onNavigateBack
                ),
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = { VittifySnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                top = spacing.tight,
                bottom = sizes.bottomBarHeight + spacing.standard
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            item(key = "p2p_master_switch") {
                VittifyPreferenceSwitch(
                    title = "Peer-to-Peer Sync",
                    subtitle = "Sync directly between devices without cloud servers",
                    checked = uiState.isSyncEnabled,
                    onCheckedChange = { checked ->
                        if (checked && uiState.isLocalP2pEnabled && !permissionsGranted) {
                            permissionLauncher.launch(requiredP2pPermissions().toTypedArray())
                        }
                        viewModel.toggleSync(checked)
                    },
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Sync),
                    badgeTone = VittifyBadgeTone.BLUE,
                    isHighlighted = uiState.isSyncEnabled,
                    position = ListItemPosition.Single
                )
            }

            item(key = "p2p_transport_header") {
                VittifySectionHeader(title = "Transport Methods")
            }

            item(key = "p2p_transport_local") {
                VittifyPreferenceSwitch(
                    title = "Local Direct P2P",
                    subtitle = "Wi-Fi Direct & Bluetooth (Zero internet required)",
                    checked = uiState.isLocalP2pEnabled,
                    onCheckedChange = { checked ->
                        if (checked && !permissionsGranted) {
                            permissionLauncher.launch(requiredP2pPermissions().toTypedArray())
                        }
                        viewModel.toggleLocalP2p(checked)
                    },
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Wifi),
                    badgeTone = VittifyBadgeTone.CYAN,
                    position = ListItemPosition.Single
                )
            }

            if (!permissionsGranted && uiState.isSyncEnabled && uiState.isLocalP2pEnabled) {
                item(key = "p2p_permission_banner") {
                    P2pPermissionBanner(
                        title = "Permissions Required for Local Direct P2P",
                        message = "Grant Bluetooth and Nearby Device permissions so Vittify can discover and sync directly with other devices.",
                        actionLabel = "Grant Permissions",
                        onGrantClick = { permissionLauncher.launch(requiredP2pPermissions().toTypedArray()) }
                    )
                }
            }

            if (uiState.isSyncEnabled) {
                item(key = "p2p_status_overview") {
                    val lastSyncStr = remember(uiState.lastSyncTimestamp) {
                        formatP2pTimestamp(uiState.lastSyncTimestamp, includeSeconds = true)
                    }
                    val isAnyConnected = uiState.localConnectionState is ConnectionState.Connected ||
                        uiState.remoteConnectionState is ConnectionState.Connected

                    VittifyPlatter(
                        modifier = Modifier.fillMaxWidth(),
                        shape = shapes.hero,
                        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                P2pConnectionStatusBadge(
                                    isEnabled = uiState.isLocalP2pEnabled,
                                    connectionState = uiState.localConnectionState,
                                    prefix = "Local"
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(spacing.tight)) {
                                    if (!isAnyConnected) {
                                        VittifyButton(
                                            text = "Try Again",
                                            variant = VittifyButtonVariant.Outlined,
                                            size = VittifyButtonSize.Compact,
                                            leadingIcon = Icons.Rounded.Refresh,
                                            onClick = viewModel::retryConnection
                                        )
                                    }

                                    VittifyButton(
                                        text = "Sync",
                                        variant = VittifyButtonVariant.Primary,
                                        size = VittifyButtonSize.Compact,
                                        leadingIcon = Icons.Rounded.Sync,
                                        onClick = viewModel::triggerManualSync
                                    )
                                }
                            }

                            VittifyHorizontalDivider()

                            Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
                                P2pStatRow(label = "Last synced", value = lastSyncStr)
                                if (uiState.pendingChangesCount > 0) {
                                    P2pStatRow(
                                        label = "Pending changes",
                                        value = "${uiState.pendingChangesCount} unsynced"
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "p2p_this_device_header") {
                    VittifySectionHeader(title = "This Device")
                }

                item(key = "p2p_this_device_row") {
                    VittifyListItem(
                        position = ListItemPosition.Single,
                        onClick = {
                            viewModel.openRenameDialog(
                                targetDeviceId = null,
                                initialName = uiState.deviceName
                            )
                        },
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
                                text = uiState.deviceName.ifBlank { "My Android Device" },
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        supporting = {
                            Text(
                                text = "ID: ${uiState.deviceId.take(8)}...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailing = {
                            VittifyIconButton(
                                icon = Icons.Rounded.Edit,
                                contentDescription = "Rename this device",
                                variant = VittifyIconButtonVariant.Tonal,
                                onClick = {
                                    viewModel.openRenameDialog(
                                        targetDeviceId = null,
                                        initialName = uiState.deviceName
                                    )
                                }
                            )
                        }
                    )
                }

                item(key = "p2p_pairing_header") {
                    VittifySectionHeader(title = "Pairing & Link")
                }

                item(key = "p2p_pairing_actions") {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                        VittifyListItem(
                            position = ListItemPosition.Top,
                            onClick = {
                                if (uiState.isLocalP2pEnabled && !permissionsGranted) {
                                    permissionLauncher.launch(requiredP2pPermissions().toTypedArray())
                                }
                                viewModel.showQrCodeDialog()
                            },
                            leading = {
                                VittifyCategoryBadge(
                                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.QrCode2),
                                    tone = VittifyBadgeTone.BLUE,
                                    badgeShape = VittifyBadgeShape.Squircle,
                                    badgeSize = sizes.categoryBadge,
                                    iconSize = sizes.iconMd
                                )
                            },
                            headline = { Text("Show My Pairing QR") },
                            supporting = { Text("Display QR code for other devices to scan") }
                        )

                        VittifyListItem(
                            position = ListItemPosition.Middle,
                            onClick = {
                                if (uiState.isLocalP2pEnabled && !permissionsGranted) {
                                    permissionLauncher.launch(requiredP2pPermissions().toTypedArray())
                                }
                                viewModel.scanQrCode(context)
                            },
                            leading = {
                                VittifyCategoryBadge(
                                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.QrCodeScanner),
                                    tone = VittifyBadgeTone.GREEN,
                                    badgeShape = VittifyBadgeShape.Squircle,
                                    badgeSize = sizes.categoryBadge,
                                    iconSize = sizes.iconMd
                                )
                            },
                            headline = { Text("Scan QR Code") },
                            supporting = { Text("Scan pairing QR code on another device") }
                        )

                        VittifyListItem(
                            position = ListItemPosition.Bottom,
                            onClick = viewModel::showPairCodeDialog,
                            leading = {
                                VittifyCategoryBadge(
                                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Add),
                                    tone = VittifyBadgeTone.PURPLE,
                                    badgeShape = VittifyBadgeShape.Squircle,
                                    badgeSize = sizes.categoryBadge,
                                    iconSize = sizes.iconMd
                                )
                            },
                            headline = { Text("Enter Code Manually") },
                            supporting = { Text("Join sync group using a text code") }
                        )
                    }
                }

                item(key = "p2p_devices_header") {
                    VittifySectionHeader(title = "Paired Devices (${uiState.pairedDevices.size})")
                }

                if (uiState.pairedDevices.isEmpty()) {
                    item(key = "p2p_no_devices") {
                        VittifyPlatter(
                            modifier = Modifier.fillMaxWidth(),
                            shape = shapes.hero
                        ) {
                            VittifyStateView(
                                title = "No other devices linked yet",
                                message = "Tap 'Show My Pairing QR' or 'Scan QR Code' to link your other phone.",
                                mode = VittifyStateMode.Empty,
                                icon = Icons.Rounded.Devices
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = uiState.pairedDevices,
                        key = { _, device -> "paired_${device.deviceId}" }
                    ) { index, device ->
                        val lastSeenStr = remember(device.lastSeen) {
                            formatP2pTimestamp(device.lastSeen, fallback = "Unknown")
                        }
                        val subText = if (!device.customNickname.isNullOrBlank()) {
                            "Name: ${device.deviceName} • Last active: $lastSeenStr"
                        } else {
                            "Last active: $lastSeenStr"
                        }

                        VittifyListItem(
                            position = ListItemPosition.from(index, uiState.pairedDevices.size),
                            leading = {
                                VittifyCategoryBadge(
                                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Devices),
                                    tone = VittifyBadgeTone.CYAN,
                                    badgeShape = VittifyBadgeShape.Squircle,
                                    badgeSize = sizes.categoryBadge,
                                    iconSize = sizes.iconMd
                                )
                            },
                            headline = {
                                Text(
                                    text = device.displayName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                            },
                            supporting = {
                                Text(
                                    text = subText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            trailing = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.micro)
                                ) {
                                    VittifyIconButton(
                                        icon = Icons.Rounded.Edit,
                                        contentDescription = "Rename device",
                                        variant = VittifyIconButtonVariant.Standard,
                                        tintOverride = MaterialTheme.colorScheme.primary,
                                        onClick = {
                                            viewModel.openRenameDialog(
                                                targetDeviceId = device.deviceId,
                                                initialName = device.displayName
                                            )
                                        }
                                    )
                                    VittifyIconButton(
                                        icon = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove device",
                                        variant = VittifyIconButtonVariant.Standard,
                                        tintOverride = MaterialTheme.colorScheme.error,
                                        onClick = { showResetConfirmDialog = true }
                                    )
                                }
                            }
                        )
                    }
                }

                item(key = "p2p_reset_group") {
                    VittifyButton(
                        text = "Reset Sync Group & Unpair All",
                        variant = VittifyButtonVariant.Destructive,
                        size = VittifyButtonSize.Large,
                        leadingIcon = Icons.Rounded.LinkOff,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { showResetConfirmDialog = true }
                    )
                }
            }
        }
    }

    if (uiState.showQrDialog) {
        P2pQrCodeDialog(
            title = "Pair New Device",
            subtitle = "Scan this QR code from Vittify on your second device:",
            helperHint = "Keep this screen open. On Device 2, tap 'Scan QR Code' to join.",
            qrBitmap = uiState.qrBitmap,
            clusterId = uiState.clusterId,
            codePrefix = "Sync Code",
            onDismiss = viewModel::dismissQrCodeDialog
        )
    }

    if (uiState.showPairCodeDialog) {
        P2pPairCodeDialog(
            title = "Enter Pairing Code",
            prompt = "Enter the Sync Code displayed on your first device:",
            placeholder = "e.g. vittify-8f9b1c2d",
            confirmLabel = "Connect",
            code = uiState.pairingCodeInput,
            errorText = uiState.pairingCodeError,
            onCodeChange = viewModel::updatePairingCodeInput,
            onConfirm = { viewModel.applyPairingInput(uiState.pairingCodeInput) },
            onDismiss = viewModel::dismissPairCodeDialog
        )
    }

    if (uiState.showRenameDialog) {
        var nameInput by remember(uiState.renameTargetInitialName) {
            mutableStateOf(uiState.renameTargetInitialName)
        }
        val isRenamingSelf = uiState.renameTargetDeviceId == null
        VittifyDialog(
            title = if (isRenamingSelf) "Rename My Device" else "Rename Connected Device",
            tone = VittifyDialogTone.Info,
            icon = Icons.Rounded.Edit,
            confirmLabel = "Save",
            dismissLabel = "Cancel",
            confirmEnabled = nameInput.isNotBlank(),
            onConfirm = { viewModel.confirmRename(nameInput) },
            onDismiss = viewModel::dismissRenameDialog
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                Text(
                    text = if (isRenamingSelf) {
                        "Enter a display name so other devices can recognize your phone:"
                    } else {
                        "Assign a friendly nickname for this connected device:"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                VittifyTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    placeholder = "e.g. Living Room Tablet",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showResetConfirmDialog) {
        VittifyConfirmDialog(
            title = "Reset Sync Group?",
            message = "All linked devices will be unpaired and local P2P sync will stop.",
            confirmLabel = "Unpair All",
            tone = VittifyDialogTone.Destructive,
            icon = Icons.Rounded.LinkOff,
            onConfirm = {
                showResetConfirmDialog = false
                viewModel.unpairAndReset()
            },
            onDismiss = { showResetConfirmDialog = false }
        )
    }
}
