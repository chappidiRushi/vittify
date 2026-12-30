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
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.MoreVert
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.data.sync.engine.SyncProgressPhase
import com.reddy.vittify.data.sync.engine.SyncProgressState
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
import com.reddy.vittify.presentation.ui.components.financial.VittifyProfileAvatar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifyConfirmDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenu
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenuList
import com.reddy.vittify.presentation.ui.components.overlays.VittifyMenuAction
import com.reddy.vittify.presentation.ui.features.sync.DeviceNameRow
import com.reddy.vittify.presentation.ui.features.sync.DeviceRenameDialog
import com.reddy.vittify.presentation.ui.features.sync.InlineQrPairingCard
import com.reddy.vittify.presentation.ui.features.sync.NearbyDevicesCard
import com.reddy.vittify.presentation.ui.features.sync.P2pConnectionStatusBadge
import com.reddy.vittify.presentation.ui.features.sync.P2pStatRow
import com.reddy.vittify.presentation.ui.features.sync.PairApprovalDialog
import com.reddy.vittify.presentation.ui.features.sync.formatNextHourlySyncLocalTime
import com.reddy.vittify.presentation.ui.features.sync.formatP2pTimestamp
import com.reddy.vittify.presentation.ui.features.sync.hasAllP2pPermissions
import com.reddy.vittify.presentation.ui.features.sync.requiredP2pPermissions
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoupleTrackerScreen(
    onNavigateBack: () -> Unit,
    showTopBar: Boolean = true,
    viewModel: CoupleTrackerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var permissionsGranted by remember { mutableStateOf(hasAllP2pPermissions(context)) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        permissionsGranted = results.values.all { it }
        viewModel.updatePairingScreenState(isVisible = true, hasPermissions = permissionsGranted)
        if (permissionsGranted && !uiState.isCoupleTrackingEnabled) {
            viewModel.toggleCoupleTracking(true)
        }
    }

    DisposableEffect(lifecycleOwner, permissionsGranted, uiState.isCoupleTrackingEnabled, uiState.isPaired) {
        viewModel.updatePairingScreenState(isVisible = true, hasPermissions = permissionsGranted)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    permissionsGranted = hasAllP2pPermissions(context)
                    viewModel.updatePairingScreenState(isVisible = true, hasPermissions = permissionsGranted)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.updatePairingScreenState(isVisible = false, hasPermissions = permissionsGranted)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.updatePairingScreenState(isVisible = false, hasPermissions = permissionsGranted)
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg.asString(context))
            viewModel.clearStatusMessage()
        }
    }

    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val semanticColors = VittifyTheme.colors
    val partnerFallback = stringResource(R.string.partner_default_name)
    val effectivePartnerName = uiState.partnerName?.takeIf { it.isNotBlank() } ?: partnerFallback
    val unpairActionText = stringResource(R.string.partner_unpair_action)

    val bodyList: @Composable (PaddingValues) -> Unit = { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                top = spacing.tight,
                bottom = spacing.hero
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            item(key = "couple_master_toggle") {
                val subtitle = when {
                    !uiState.isCoupleTrackingEnabled ->
                        stringResource(R.string.partner_master_toggle_off_subtitle)
                    uiState.isPaired ->
                        stringResource(R.string.partner_master_toggle_paired_subtitle, effectivePartnerName)
                    else ->
                        stringResource(R.string.partner_master_toggle_waiting_subtitle)
                }

                VittifyPreferenceSwitch(
                    title = stringResource(R.string.partner_master_toggle_title),
                    subtitle = subtitle,
                    checked = uiState.isCoupleTrackingEnabled,
                    onCheckedChange = { enable ->
                        if (enable && uiState.isLocalP2pEnabled && !permissionsGranted) {
                            permissionLauncher.launch(requiredP2pPermissions().toTypedArray())
                        }
                        viewModel.toggleCoupleTracking(enable)
                    },
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Favorite),
                    badgeTone = VittifyBadgeTone.PINK,
                    isHighlighted = false,
                    position = ListItemPosition.Single
                )
            }

            if (!uiState.isCoupleTrackingEnabled) {
                item(key = "couple_off_intro") {
                    VittifyPlatter(
                        modifier = Modifier.fillMaxWidth(),
                        shape = shapes.hero,
                        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = spacing.tight),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(spacing.tight)
                        ) {
                            VittifyCategoryBadge(
                                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Favorite),
                                tone = VittifyBadgeTone.PINK,
                                badgeShape = VittifyBadgeShape.Squircle,
                                badgeSize = sizes.categoryBadge,
                                iconSize = sizes.iconMd
                            )
                            Text(
                                text = stringResource(R.string.partner_off_card_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.partner_off_card_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else if (!uiState.isPaired) {
                item(key = "couple_device_name") {
                    DeviceNameRow(
                        deviceName = uiState.myDeviceName,
                        onEditClick = viewModel::openDeviceRenameDialog
                    )
                }

                item(key = "couple_nearby_devices") {
                    NearbyDevicesCard(
                        nearbyDevices = uiState.nearbyDevices,
                        outgoingPairState = uiState.outgoingPairState,
                        isDiscoveryActive = uiState.isPairingDiscoveryActive,
                        hasPermissions = permissionsGranted,
                        onRequestPermissions = {
                            permissionLauncher.launch(requiredP2pPermissions().toTypedArray())
                        },
                        onTapDevice = { device ->
                            viewModel.requestNearbyPairing(device.endpointId)
                        },
                        onCancelOutgoing = viewModel::cancelOutgoingPair,
                        onDismissError = viewModel::clearOutgoingPairError
                    )
                }

                item(key = "couple_qr_header") {
                    VittifySectionHeader(title = stringResource(R.string.partner_or_pair_qr_header))
                }

                item(key = "couple_inline_qr") {
                    val codeCopiedText = stringResource(R.string.code_copied_toast)
                    InlineQrPairingCard(
                        clusterId = uiState.clusterId,
                        qrBitmap = uiState.qrBitmap,
                        isGeneratingQr = uiState.isGeneratingQr,
                        pairingInput = uiState.pairingCodeInput,
                        pairingError = uiState.pairingCodeError?.asString(),
                        onPairingInputChange = viewModel::updatePairingCodeInput,
                        onApplyPairingCode = viewModel::applyPairingInput,
                        onScanPartnerQrCamera = { viewModel.scanQrCode(context) },
                        onCopyCode = { code ->
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Pairing Code", code))
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(codeCopiedText)
                            }
                        }
                    )
                }
            } else {
                val isSyncActive = uiState.isSyncing ||
                    uiState.syncProgress.phase == SyncProgressPhase.CONNECTING ||
                    uiState.syncProgress.phase == SyncProgressPhase.PREPARING ||
                    uiState.syncProgress.phase == SyncProgressPhase.SENDING ||
                    uiState.syncProgress.phase == SyncProgressPhase.RECEIVING
                if (isSyncActive) {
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
                                        text = uiState.syncProgress.statusMessage.ifBlank {
                                            stringResource(R.string.partner_sync_progress_default)
                                        },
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
                                        text = stringResource(R.string.cancel),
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
                    val neverLabel = stringResource(R.string.partner_never)
                    val lastSyncStr = remember(uiState.lastSyncTimestamp, neverLabel) {
                        formatP2pTimestamp(
                            timestampMillis = uiState.lastSyncTimestamp,
                            includeYear = true,
                            fallback = neverLabel
                        )
                    }

                    VittifyPlatter(
                        modifier = Modifier.fillMaxWidth(),
                        shape = shapes.hero,
                        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                                ) {
                                    VittifyProfileAvatar(
                                        profileImageUri = uiState.partnerProfileImageUri,
                                        backgroundColor = uiState.partnerProfileBackgroundColor,
                                        size = sizes.avatarMd,
                                        defaultAvatarRes = R.drawable.avatar_2
                                    )
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(spacing.micro)
                                    ) {
                                        Text(
                                            text = effectivePartnerName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        P2pConnectionStatusBadge(
                                            isEnabled = uiState.isLocalP2pEnabled,
                                            connectionState = uiState.localConnectionState,
                                            prefix = null,
                                            calmOfflineLabel = stringResource(R.string.partner_status_not_nearby)
                                        )
                                    }
                                }

                                if (uiState.pendingChangesCount > 0) {
                                    VittifyChip(
                                        label = stringResource(
                                            R.string.partner_changes_waiting,
                                            uiState.pendingChangesCount
                                        ),
                                        variant = VittifyChipVariant.StatusTag,
                                        accentColor = semanticColors.warning,
                                        compact = true
                                    )
                                } else {
                                    VittifyChip(
                                        label = stringResource(R.string.partner_all_synced),
                                        variant = VittifyChipVariant.StatusTag,
                                        accentColor = semanticColors.success,
                                        compact = true
                                    )
                                }
                            }

                            VittifyHorizontalDivider()

                            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                                P2pStatRow(
                                    label = stringResource(R.string.partner_last_synced_label),
                                    value = lastSyncStr
                                )
                                P2pStatRow(
                                    label = stringResource(R.string.partner_your_device_label),
                                    value = uiState.myDeviceName
                                )
                            }

                            VittifyButton(
                                text = stringResource(
                                    if (uiState.isSyncing) R.string.partner_syncing else R.string.partner_sync_now
                                ),
                                variant = VittifyButtonVariant.Primary,
                                size = VittifyButtonSize.Medium,
                                state = if (uiState.isSyncing) VittifyButtonState.Loading else VittifyButtonState.Default,
                                leadingIcon = Icons.Rounded.Sync,
                                modifier = Modifier.fillMaxWidth(),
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

                item(key = "couple_device_name_paired") {
                    DeviceNameRow(
                        deviceName = uiState.myDeviceName,
                        onEditClick = viewModel::openDeviceRenameDialog
                    )
                }

                item(key = "couple_background_sync_header") {
                    VittifySectionHeader(title = stringResource(R.string.partner_autosync_section))
                }

                item(key = "couple_background_sync_switch") {
                    val localNextTime = remember(uiState.isHourlySyncEnabled) {
                        formatNextHourlySyncLocalTime()
                    }
                    val subtitleText = if (uiState.isHourlySyncEnabled) {
                        stringResource(R.string.partner_hourly_sync_on_subtitle, localNextTime)
                    } else {
                        stringResource(R.string.partner_hourly_sync_off_subtitle)
                    }

                    VittifyPreferenceSwitch(
                        title = stringResource(R.string.partner_hourly_sync_title),
                        subtitle = subtitleText,
                        checked = uiState.isHourlySyncEnabled,
                        onCheckedChange = viewModel::toggleHourlySync,
                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Schedule),
                        badgeTone = VittifyBadgeTone.CYAN,
                        position = ListItemPosition.Single
                    )
                }

                item(key = "couple_my_privacy_header") {
                    VittifySectionHeader(title = stringResource(R.string.partner_what_you_share_section))
                }

                item(key = "couple_my_privacy_group") {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                        VittifyPreferenceSwitch(
                            title = stringResource(R.string.partner_share_entries_title),
                            subtitle = stringResource(R.string.partner_share_entries_subtitle),
                            checked = uiState.shareMyData,
                            onCheckedChange = viewModel::setShareMyData,
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Share),
                            badgeTone = VittifyBadgeTone.GREEN,
                            position = ListItemPosition.Top
                        )
                        VittifyPreferenceSwitch(
                            title = stringResource(R.string.partner_allow_edit_title),
                            subtitle = stringResource(R.string.partner_allow_edit_subtitle),
                            checked = uiState.partnerCanEditMyData,
                            onCheckedChange = viewModel::setPartnerCanEditMyData,
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Edit),
                            badgeTone = VittifyBadgeTone.BLUE,
                            position = ListItemPosition.Middle
                        )
                        VittifyPreferenceSwitch(
                            title = stringResource(R.string.partner_allow_delete_title),
                            subtitle = stringResource(R.string.partner_allow_delete_subtitle),
                            checked = uiState.partnerCanDeleteMyData,
                            onCheckedChange = viewModel::setPartnerCanDeleteMyData,
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.DeleteSweep),
                            badgeTone = VittifyBadgeTone.RED,
                            position = ListItemPosition.Middle
                        )
                        VittifyPreferenceSwitch(
                            title = stringResource(R.string.partner_show_balances_title),
                            subtitle = stringResource(R.string.partner_show_balances_subtitle),
                            checked = uiState.partnerCanSeeMyBalances,
                            onCheckedChange = viewModel::setPartnerCanSeeMyBalances,
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Visibility),
                            badgeTone = VittifyBadgeTone.PURPLE,
                            position = ListItemPosition.Bottom
                        )
                    }
                }

                item(key = "couple_partner_perms_header") {
                    VittifySectionHeader(
                        title = stringResource(R.string.partner_what_partner_shares_section, effectivePartnerName)
                    )
                }

                item(key = "couple_partner_perms_content") {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                        PartnerPermissionStatusRow(
                            title = stringResource(R.string.partner_share_entries_title),
                            allowed = uiState.partnerAllowsShareData,
                            allowedLabel = stringResource(R.string.partner_perm_shared),
                            position = ListItemPosition.Top
                        )
                        PartnerPermissionStatusRow(
                            title = stringResource(R.string.partner_perm_edit_theirs),
                            allowed = uiState.partnerAllowsEditData,
                            allowedLabel = stringResource(R.string.partner_perm_allowed),
                            position = ListItemPosition.Middle
                        )
                        PartnerPermissionStatusRow(
                            title = stringResource(R.string.partner_perm_delete_theirs),
                            allowed = uiState.partnerAllowsDeleteData,
                            allowedLabel = stringResource(R.string.partner_perm_allowed),
                            position = ListItemPosition.Middle
                        )
                        PartnerPermissionStatusRow(
                            title = stringResource(R.string.partner_show_balances_title),
                            allowed = uiState.partnerAllowsSeeBalances,
                            allowedLabel = stringResource(R.string.partner_perm_shared),
                            position = ListItemPosition.Bottom
                        )
                    }
                }

                item(key = "couple_unpair_action_bottom") {
                    VittifyButton(
                        text = stringResource(R.string.partner_unpair_action),
                        variant = VittifyButtonVariant.Destructive,
                        size = VittifyButtonSize.Large,
                        leadingIcon = Icons.Rounded.LinkOff,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = viewModel::showUnpairDialog
                    )
                }
            }
        }
    }

    if (showTopBar) {
        VittifyScreenScaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            scrollBehavior = scrollBehavior,
            topBar = {
                VittifyTopAppBar(
                    mode = VittifyTopBarMode.Standard(
                        title = stringResource(R.string.couple_tracker),
                        showBackButton = true,
                        onBackClick = onNavigateBack,
                        actions = if (uiState.isPaired) {
                            {
                                Box {
                                    VittifyIconButton(
                                        icon = Icons.Rounded.MoreVert,
                                        contentDescription = stringResource(R.string.partner_more_options_cd),
                                        variant = VittifyIconButtonVariant.Tonal,
                                        onClick = { showOverflowMenu = true }
                                    )
                                    VittifyDropdownMenu(
                                        expanded = showOverflowMenu,
                                        onDismissRequest = { showOverflowMenu = false }
                                    ) {
                                        VittifyDropdownMenuList(
                                            actions = persistentListOf(
                                                VittifyMenuAction(
                                                    text = unpairActionText,
                                                    icon = Icons.Rounded.LinkOff,
                                                    isDestructive = true,
                                                    onClick = viewModel::showUnpairDialog
                                                )
                                            ),
                                            onDismiss = { showOverflowMenu = false }
                                        )
                                    }
                                }
                            }
                        } else {
                            null
                        }
                    ),
                    scrollBehavior = scrollBehavior
                )
            },
            snackbarHost = { VittifySnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
            bodyList(innerPadding)
        }
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            bodyList(PaddingValues())
            VittifySnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    if (uiState.showDeviceRenameDialog) {
        DeviceRenameDialog(
            name = uiState.deviceNameInput,
            onNameChange = viewModel::updateDeviceNameInput,
            onSave = viewModel::saveDeviceName,
            onDismiss = viewModel::dismissDeviceRenameDialog
        )
    }

    uiState.incomingPairRequest?.let { request ->
        PairApprovalDialog(
            request = request,
            onAccept = { viewModel.acceptIncomingPair(request.endpointId) },
            onDecline = { viewModel.rejectIncomingPair(request.endpointId) }
        )
    }

    if (uiState.showUnpairDialog) {
        VittifyConfirmDialog(
            title = stringResource(R.string.partner_unpair_dialog_title, effectivePartnerName),
            message = stringResource(R.string.partner_unpair_dialog_message, effectivePartnerName),
            confirmLabel = stringResource(R.string.partner_unpair_confirm),
            dismissLabel = stringResource(R.string.partner_unpair_keep),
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
    allowedLabel: String,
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
                label = if (allowed) allowedLabel else stringResource(R.string.partner_perm_off),
                variant = VittifyChipVariant.StatusTag,
                accentColor = if (allowed) semanticColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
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
        SyncProgressPhase.IDLE -> stringResource(R.string.partner_sync_phase_idle)
        SyncProgressPhase.CONNECTING -> stringResource(R.string.partner_sync_phase_connecting)
        SyncProgressPhase.PREPARING -> stringResource(R.string.partner_sync_phase_preparing)
        SyncProgressPhase.SENDING -> stringResource(R.string.partner_sync_phase_sending)
        SyncProgressPhase.RECEIVING -> stringResource(R.string.partner_sync_phase_receiving)
        SyncProgressPhase.COMPLETED -> stringResource(R.string.partner_sync_phase_completed)
        SyncProgressPhase.ERROR -> stringResource(R.string.partner_sync_phase_error)
    }

    val dialogTone = when (progressState.phase) {
        SyncProgressPhase.ERROR -> VittifyDialogTone.Destructive
        else -> VittifyDialogTone.Info
    }

    val confirmLabel = when (progressState.phase) {
        SyncProgressPhase.COMPLETED -> stringResource(R.string.done)
        SyncProgressPhase.ERROR -> stringResource(R.string.partner_sync_dismiss)
        else -> stringResource(R.string.partner_sync_minimize)
    }

    val dismissLabel = if (
        progressState.phase != SyncProgressPhase.COMPLETED &&
        progressState.phase != SyncProgressPhase.ERROR
    ) {
        stringResource(R.string.cancel)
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
                            text = stringResource(R.string.partner_sync_sent_count, progressState.sentCount),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.partner_sync_received_count, progressState.receivedCount),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = semanticColors.success
                        )
                    }
                }
            }
        }
    }
}
