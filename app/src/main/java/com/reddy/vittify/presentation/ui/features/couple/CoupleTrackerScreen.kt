package com.reddy.vittify.presentation.ui.features.couple

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.data.sync.engine.SyncProgressPhase
import com.reddy.vittify.data.sync.engine.SyncProgressState
import com.reddy.vittify.data.sync.transport.ConnectionState
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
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
import com.reddy.vittify.presentation.ui.components.feedback.VittifySnackbarHost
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
import com.reddy.vittify.presentation.ui.components.overlays.VittifyConfirmDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.features.sync.P2pConnectionStatusBadge
import com.reddy.vittify.presentation.ui.features.sync.P2pPairCodeDialog
import com.reddy.vittify.presentation.ui.features.sync.P2pPermissionBanner
import com.reddy.vittify.presentation.ui.features.sync.P2pQrCodeDialog
import com.reddy.vittify.presentation.ui.features.sync.P2pStatRow
import com.reddy.vittify.presentation.ui.features.sync.formatNextUtcHourWindow
import com.reddy.vittify.presentation.ui.features.sync.formatP2pTimestamp
import com.reddy.vittify.presentation.ui.features.sync.hasAllP2pPermissions
import com.reddy.vittify.presentation.ui.features.sync.requiredP2pPermissions
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoupleTrackerScreen(
    onNavigateBack: () -> Unit,
    viewModel: CoupleTrackerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var permissionsGranted by remember { mutableStateOf(hasAllP2pPermissions(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        permissionsGranted = results.values.all { it }
        if (permissionsGranted) {
            viewModel.toggleCoupleTracking(true)
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val semanticColors = VittifyTheme.colors
    val isPaired = !uiState.partnerUserId.isNullOrBlank() || !uiState.partnerName.isNullOrBlank()

    VittifyScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        scrollBehavior = scrollBehavior,
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = "Partner Sync",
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
            item(key = "couple_master_toggle") {
                VittifyPreferenceSwitch(
                    title = "Partner Sync",
                    subtitle = if (uiState.isCoupleTrackingEnabled) {
                        "Direct P2P sync enabled"
                    } else {
                        "Track shared finances with your partner"
                    },
                    checked = uiState.isCoupleTrackingEnabled,
                    onCheckedChange = { enable ->
                        if (enable && uiState.isLocalP2pEnabled && !permissionsGranted) {
                            permissionLauncher.launch(requiredP2pPermissions().toTypedArray())
                        }
                        viewModel.toggleCoupleTracking(enable)
                    },
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Favorite),
                    badgeTone = VittifyBadgeTone.PINK,
                    isHighlighted = uiState.isCoupleTrackingEnabled,
                    position = ListItemPosition.Single
                )
            }

            if (uiState.isCoupleTrackingEnabled && uiState.isLocalP2pEnabled && !permissionsGranted) {
                item(key = "couple_permission_banner") {
                    P2pPermissionBanner(
                        title = "Permissions Required for Local Sync",
                        message = "Grant Bluetooth and Nearby Wi-Fi Device permissions to connect directly with your partner nearby.",
                        actionLabel = "Grant Permissions",
                        onGrantClick = { permissionLauncher.launch(requiredP2pPermissions().toTypedArray()) }
                    )
                }
            }

            if (uiState.isCoupleTrackingEnabled) {
                if (uiState.syncProgress.isVisible) {
                    item(key = "couple_sync_progress_pill") {
                        VittifyPlatter(
                            modifier = Modifier.fillMaxWidth(),
                            shape = shapes.hero,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            onClick = viewModel::showSyncProgressModal
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                            ) {
                                VittifyLoadingIndicator(modifier = Modifier.size(sizes.iconLg))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = uiState.syncProgress.statusMessage.ifBlank { "Syncing with partner..." },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val fraction = if (uiState.syncProgress.total > 0) {
                                        (uiState.syncProgress.current.toFloat() / uiState.syncProgress.total).coerceIn(0f, 1f)
                                    } else {
                                        null
                                    }
                                    VittifyLinearProgress(
                                        progress = fraction,
                                        modifier = Modifier.padding(top = spacing.micro)
                                    )
                                }
                                if (uiState.syncProgress.phase != SyncProgressPhase.COMPLETED) {
                                    VittifyButton(
                                        text = "Cancel",
                                        variant = VittifyButtonVariant.Destructive,
                                        size = VittifyButtonSize.Compact,
                                        onClick = viewModel::cancelSync
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "couple_status_card") {
                    val lastConnectedStr = remember(uiState.lastConnectedTimestamp) {
                        formatP2pTimestamp(uiState.lastConnectedTimestamp, includeYear = true)
                    }
                    val lastSyncStr = remember(uiState.lastSyncTimestamp) {
                        formatP2pTimestamp(uiState.lastSyncTimestamp, includeYear = true)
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
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(spacing.hairline)
                                ) {
                                    Text(
                                        text = if (isPaired) {
                                            uiState.partnerName ?: "Partner Linked"
                                        } else {
                                            "Ready to Pair"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    P2pConnectionStatusBadge(
                                        isEnabled = uiState.isLocalP2pEnabled,
                                        connectionState = uiState.localConnectionState,
                                        prefix = "Local"
                                    )
                                }

                                if (isPaired) {
                                    VittifyIconButton(
                                        icon = Icons.Rounded.LinkOff,
                                        contentDescription = "Unpair",
                                        variant = VittifyIconButtonVariant.Tonal,
                                        tintOverride = MaterialTheme.colorScheme.error,
                                        onClick = viewModel::showUnpairDialog
                                    )
                                }
                            }

                            VittifyHorizontalDivider()

                            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                                P2pStatRow(label = "Last connected", value = lastConnectedStr)
                                P2pStatRow(label = "Last synced", value = lastSyncStr)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Changes to sync",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (uiState.pendingChangesCount > 0) {
                                        VittifyChip(
                                            label = "${uiState.pendingChangesCount} pending",
                                            variant = VittifyChipVariant.StatusTag,
                                            accentColor = semanticColors.warning,
                                            compact = true
                                        )
                                    } else {
                                        Text(
                                            text = "All synced",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = semanticColors.success
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                            ) {
                                if (!isAnyConnected) {
                                    VittifyButton(
                                        text = "Try Again",
                                        variant = VittifyButtonVariant.Tonal,
                                        size = VittifyButtonSize.Medium,
                                        leadingIcon = Icons.Rounded.Refresh,
                                        modifier = Modifier.weight(1f),
                                        onClick = viewModel::retryConnection
                                    )
                                }

                                VittifyButton(
                                    text = if (uiState.isSyncing) "Syncing..." else "Sync Now",
                                    variant = VittifyButtonVariant.Primary,
                                    size = VittifyButtonSize.Medium,
                                    state = if (uiState.isSyncing) VittifyButtonState.Loading else VittifyButtonState.Default,
                                    leadingIcon = Icons.Rounded.Sync,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        viewModel.showSyncProgressModal()
                                        if (!uiState.isSyncing) {
                                            viewModel.triggerSync()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                if (!isPaired) {
                    item(key = "couple_pair_section_header") {
                        VittifySectionHeader(title = "Pair with Partner")
                    }

                    item(key = "couple_pair_options") {
                        VittifyPlatter(
                            modifier = Modifier.fillMaxWidth(),
                            shape = shapes.hero,
                            containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                                Text(
                                    text = "Link devices directly to share transactions in real time without cloud storage.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                uiState.clusterId?.let { cluster ->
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
                                                text = cluster,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        supporting = {
                                            Text(
                                                text = "Your Pairing Code",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        },
                                        trailing = {
                                            VittifyIconButton(
                                                icon = Icons.Rounded.ContentCopy,
                                                contentDescription = "Copy pairing code",
                                                variant = VittifyIconButtonVariant.Tonal,
                                                onClick = {
                                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    clipboard.setPrimaryClip(ClipData.newPlainText("Pairing Code", cluster))
                                                    coroutineScope.launch {
                                                        snackbarHostState.showSnackbar("Code copied to clipboard")
                                                    }
                                                }
                                            )
                                        }
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                                ) {
                                    VittifyButton(
                                        text = "Show QR",
                                        variant = VittifyButtonVariant.Tonal,
                                        size = VittifyButtonSize.Medium,
                                        leadingIcon = Icons.Rounded.QrCode2,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            if (!permissionsGranted) {
                                                permissionLauncher.launch(requiredP2pPermissions().toTypedArray())
                                            }
                                            viewModel.showQrCodeDialog()
                                        }
                                    )
                                    VittifyButton(
                                        text = "Scan QR",
                                        variant = VittifyButtonVariant.Tonal,
                                        size = VittifyButtonSize.Medium,
                                        leadingIcon = Icons.Rounded.QrCodeScanner,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            if (!permissionsGranted) {
                                                permissionLauncher.launch(requiredP2pPermissions().toTypedArray())
                                            }
                                            viewModel.scanQrCode(context)
                                        }
                                    )
                                }

                                VittifyButton(
                                    text = "Enter Partner's Code",
                                    variant = VittifyButtonVariant.Primary,
                                    size = VittifyButtonSize.Large,
                                    leadingIcon = Icons.Rounded.Key,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = viewModel::showPairCodeDialog
                                )
                            }
                        }
                    }
                }

                item(key = "couple_background_sync_header") {
                    VittifySectionHeader(title = "Background Sync")
                }

                item(key = "couple_background_sync_switch") {
                    val (utcStr, localStr) = remember(uiState.isHourlySyncEnabled) {
                        formatNextUtcHourWindow()
                    }
                    val subtitleText = if (uiState.isHourlySyncEnabled) {
                        "Next window at $utcStr ($localStr local). Both devices attempt connection for 5 minutes."
                    } else {
                        "Sync with partner every hour even when the app is closed. Both devices align to UTC hour and try for 5 minutes."
                    }

                    VittifyPreferenceSwitch(
                        title = "Hourly Background Sync (UTC)",
                        subtitle = subtitleText,
                        checked = uiState.isHourlySyncEnabled,
                        onCheckedChange = viewModel::toggleHourlySync,
                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Schedule),
                        badgeTone = VittifyBadgeTone.CYAN,
                        position = ListItemPosition.Single
                    )
                }

                item(key = "couple_my_privacy_header") {
                    VittifySectionHeader(title = "My Sharing & Privacy")
                }

                item(key = "couple_my_privacy_group") {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                        VittifyPreferenceSwitch(
                            title = "Share my data with partner",
                            subtitle = "Allow partner to receive transactions and budgets",
                            checked = uiState.shareMyData,
                            onCheckedChange = viewModel::setShareMyData,
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Share),
                            badgeTone = VittifyBadgeTone.GREEN,
                            position = ListItemPosition.Top
                        )
                        VittifyPreferenceSwitch(
                            title = "Partner can edit my data",
                            subtitle = "Allow partner to edit transactions you created",
                            checked = uiState.partnerCanEditMyData,
                            onCheckedChange = viewModel::setPartnerCanEditMyData,
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Edit),
                            badgeTone = VittifyBadgeTone.BLUE,
                            position = ListItemPosition.Middle
                        )
                        VittifyPreferenceSwitch(
                            title = "Partner can delete my data",
                            subtitle = "Allow partner to delete transactions you created",
                            checked = uiState.partnerCanDeleteMyData,
                            onCheckedChange = viewModel::setPartnerCanDeleteMyData,
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.DeleteSweep),
                            badgeTone = VittifyBadgeTone.RED,
                            position = ListItemPosition.Middle
                        )
                        VittifyPreferenceSwitch(
                            title = "Partner can see my bank balances",
                            subtitle = "Share real-time account balances and card limits",
                            checked = uiState.partnerCanSeeMyBalances,
                            onCheckedChange = viewModel::setPartnerCanSeeMyBalances,
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Visibility),
                            badgeTone = VittifyBadgeTone.PURPLE,
                            position = ListItemPosition.Bottom
                        )
                    }
                }

                item(key = "couple_partner_perms_header") {
                    VittifySectionHeader(title = "Partner's Permissions")
                }

                item(key = "couple_partner_perms_content") {
                    if (isPaired) {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                            PartnerPermissionStatusRow(
                                title = "Partner shares data",
                                allowed = uiState.partnerAllowsShareData,
                                position = ListItemPosition.Top
                            )
                            PartnerPermissionStatusRow(
                                title = "You can edit partner's data",
                                allowed = uiState.partnerAllowsEditData,
                                position = ListItemPosition.Middle
                            )
                            PartnerPermissionStatusRow(
                                title = "You can delete partner's data",
                                allowed = uiState.partnerAllowsDeleteData,
                                position = ListItemPosition.Middle
                            )
                            PartnerPermissionStatusRow(
                                title = "You can see partner's balances",
                                allowed = uiState.partnerAllowsSeeBalances,
                                position = ListItemPosition.Bottom
                            )
                        }
                    } else {
                        VittifyPlatter(
                            modifier = Modifier.fillMaxWidth(),
                            shape = shapes.hero
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = spacing.tight),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Partner permissions will be visible here once paired.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.showQrDialog) {
        P2pQrCodeDialog(
            title = "Pair with Partner",
            subtitle = "Have your partner scan this QR code from Partner Sync",
            helperHint = "On Partner's device, tap Scan QR or enter the code below.",
            qrBitmap = uiState.qrBitmap,
            clusterId = uiState.clusterId,
            codePrefix = "Code",
            onDismiss = viewModel::dismissQrCodeDialog
        )
    }

    if (uiState.showPairCodeDialog) {
        P2pPairCodeDialog(
            title = "Enter Partner's Code",
            prompt = "Enter the pairing code displayed on your partner's screen:",
            placeholder = "e.g. vittify-a8f3b2",
            confirmLabel = "Pair",
            code = uiState.pairingCodeInput,
            errorText = uiState.pairingCodeError,
            onCodeChange = viewModel::updatePairingCodeInput,
            onConfirm = { viewModel.applyPairingInput(uiState.pairingCodeInput) },
            onDismiss = viewModel::dismissPairCodeDialog
        )
    }

    if (uiState.showUnpairDialog) {
        VittifyConfirmDialog(
            title = "Unpair Partner?",
            message = "Syncing between your devices will stop. Partner data will be removed from this device and your view will return to your personal profile.",
            confirmLabel = "Unpair",
            tone = VittifyDialogTone.Destructive,
            icon = Icons.Rounded.LinkOff,
            onConfirm = viewModel::confirmUnpair,
            onDismiss = viewModel::dismissUnpairDialog
        )
    }

    if (uiState.syncProgress.isVisible) {
        SyncProgressModal(
            progressState = uiState.syncProgress,
            onDismiss = viewModel::dismissSyncProgressModal,
            onCancel = viewModel::cancelSync
        )
    }
}

@Composable
private fun PartnerPermissionStatusRow(
    title: String,
    allowed: Boolean,
    position: ListItemPosition
) {
    val sizes = VittifyTheme.sizes
    val semanticColors = VittifyTheme.colors

    VittifyListItem(
        position = position,
        leading = {
            VittifyCategoryBadge(
                iconSpec = VittifyIconSpec.Vector(
                    if (allowed) Icons.Rounded.CheckCircle else Icons.Rounded.Block
                ),
                tone = if (allowed) VittifyBadgeTone.GREEN else VittifyBadgeTone.RED,
                badgeShape = VittifyBadgeShape.Squircle,
                badgeSize = sizes.categoryBadge,
                iconSize = sizes.iconMd
            )
        },
        headline = {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
        },
        trailing = {
            VittifyChip(
                label = if (allowed) "Allowed" else "Restricted",
                variant = VittifyChipVariant.StatusTag,
                accentColor = if (allowed) semanticColors.success else MaterialTheme.colorScheme.error,
                compact = true
            )
        }
    )
}

@Composable
private fun SyncProgressModal(
    progressState: SyncProgressState,
    onDismiss: () -> Unit,
    onCancel: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val semanticColors = VittifyTheme.colors

    val title = when (progressState.phase) {
        SyncProgressPhase.IDLE -> "Syncing"
        SyncProgressPhase.CONNECTING -> "Connecting"
        SyncProgressPhase.PREPARING -> "Preparing Data"
        SyncProgressPhase.SENDING -> "Sending to Partner"
        SyncProgressPhase.RECEIVING -> "Receiving from Partner"
        SyncProgressPhase.COMPLETED -> "Sync Complete"
        SyncProgressPhase.ERROR -> "Sync Interrupted"
    }

    val dialogTone = when (progressState.phase) {
        SyncProgressPhase.ERROR -> VittifyDialogTone.Destructive
        else -> VittifyDialogTone.Info
    }

    val confirmLabel = when (progressState.phase) {
        SyncProgressPhase.COMPLETED -> "Done"
        SyncProgressPhase.ERROR -> "Dismiss"
        else -> "Minimize"
    }

    val dismissLabel = if (
        progressState.phase != SyncProgressPhase.COMPLETED &&
        progressState.phase != SyncProgressPhase.ERROR
    ) {
        "Cancel Sync"
    } else {
        ""
    }

    VittifyDialog(
        title = title,
        tone = dialogTone,
        icon = when (progressState.phase) {
            SyncProgressPhase.COMPLETED -> Icons.Rounded.CheckCircle
            SyncProgressPhase.ERROR -> Icons.Rounded.Error
            else -> Icons.Rounded.Sync
        },
        confirmLabel = confirmLabel,
        dismissLabel = dismissLabel,
        onConfirm = onDismiss,
        onDismiss = if (dismissLabel.isNotEmpty()) onCancel else onDismiss
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            AnimatedVisibility(
                visible = progressState.phase != SyncProgressPhase.COMPLETED &&
                    progressState.phase != SyncProgressPhase.ERROR,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                VittifyLoadingIndicator(modifier = Modifier.size(sizes.avatarMd))
            }

            if (progressState.partnerDeviceName.isNotBlank()) {
                Text(
                    text = progressState.partnerDeviceName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = progressState.errorMessage ?: progressState.statusMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = if (progressState.phase == SyncProgressPhase.ERROR) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center
            )

            val fraction = when {
                progressState.phase == SyncProgressPhase.COMPLETED -> 1f
                progressState.total > 0 -> (progressState.current.toFloat() / progressState.total).coerceIn(0f, 1f)
                else -> null
            }
            if (progressState.phase != SyncProgressPhase.IDLE && progressState.phase != SyncProgressPhase.ERROR) {
                VittifyLinearProgress(
                    progress = fraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(sizes.progressTrackHeight),
                    color = if (progressState.phase == SyncProgressPhase.COMPLETED) {
                        semanticColors.success
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }

            if (progressState.sentCount > 0 || progressState.receivedCount > 0) {
                VittifyPlatter(
                    modifier = Modifier.fillMaxWidth(),
                    shape = shapes.input,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentPadding = PaddingValues(horizontal = spacing.standard, vertical = spacing.tight)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        Text(
                            text = "Sent: ${progressState.sentCount}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Received: ${progressState.receivedCount}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
    }
}
