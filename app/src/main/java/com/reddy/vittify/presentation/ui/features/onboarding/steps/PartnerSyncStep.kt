package com.reddy.vittify.presentation.ui.features.onboarding.steps

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.reddy.vittify.R
import com.reddy.vittify.data.sync.model.DiscoveredNearbyDevice
import com.reddy.vittify.data.sync.model.IncomingPairRequest
import com.reddy.vittify.data.sync.model.OutgoingPairState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.foundation.VittifyExpressiveHeadline
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifySurface
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTextEffect
import com.reddy.vittify.presentation.ui.features.sync.DeviceNameRow
import com.reddy.vittify.presentation.ui.features.sync.DeviceRenameDialog
import com.reddy.vittify.presentation.ui.features.sync.InlineQrPairingCard
import com.reddy.vittify.presentation.ui.features.sync.NearbyDevicesCard
import com.reddy.vittify.presentation.ui.features.sync.PairApprovalDialog
import com.reddy.vittify.presentation.ui.features.sync.hasAllP2pPermissions
import com.reddy.vittify.presentation.ui.features.sync.requiredP2pPermissions
import com.reddy.vittify.presentation.ui.theme.VittifyShadowTier
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Step 6: Partner Sync with device naming, Nearby tap-to-pair approval, and inline QR/code fallback.
 */
@Composable
fun PartnerSyncStep(
    clusterId: String?,
    pairingCode: String?,
    qrBitmap: Bitmap?,
    isGeneratingQr: Boolean,
    isPartnerPaired: Boolean,
    partnerName: String?,
    pairingInput: String,
    onPairingInputChange: (String) -> Unit,
    onApplyPairingCode: (String) -> Unit,
    onScanPartnerQrCamera: () -> Unit,
    onCopyCode: (String) -> Unit,
    onCompleteSetup: () -> Unit,
    onPairLater: () -> Unit,
    modifier: Modifier = Modifier,
    myDeviceName: String = "",
    showDeviceRenameDialog: Boolean = false,
    deviceNameInput: String = "",
    onOpenDeviceRename: () -> Unit = {},
    onDismissDeviceRename: () -> Unit = {},
    onDeviceNameInputChange: (String) -> Unit = {},
    onSaveDeviceName: () -> Unit = {},
    isDiscoveryActive: Boolean = false,
    nearbyDevices: ImmutableList<DiscoveredNearbyDevice> = persistentListOf(),
    incomingPairRequest: IncomingPairRequest? = null,
    outgoingPairState: OutgoingPairState = OutgoingPairState.Idle,
    pairingCodeError: String? = null,
    onDiscoveryStateChange: (Boolean, Boolean) -> Unit = { _, _ -> },
    onTapNearbyDevice: (DiscoveredNearbyDevice) -> Unit = {},
    onAcceptIncomingPair: (String) -> Unit = {},
    onRejectIncomingPair: (String) -> Unit = {},
    onCancelOutgoingPair: () -> Unit = {},
    onDismissPairError: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val alpha = VittifyTheme.alpha
    val semanticColors = VittifyTheme.colors

    var permissionsGranted by remember { mutableStateOf(hasAllP2pPermissions(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        permissionsGranted = results.values.all { it }
        onDiscoveryStateChange(true, permissionsGranted)
    }

    DisposableEffect(lifecycleOwner, permissionsGranted, isPartnerPaired) {
        onDiscoveryStateChange(true, permissionsGranted)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    permissionsGranted = hasAllP2pPermissions(context)
                    onDiscoveryStateChange(true, permissionsGranted)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    onDiscoveryStateChange(false, permissionsGranted)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onDiscoveryStateChange(false, permissionsGranted)
        }
    }

    val headlineText = stringResource(R.string.partner_sync_headline)
    val headlineAccent = stringResource(R.string.partner_sync_headline_accent)

    OnboardingStepLayout(
        title = headlineText,
        subtitle = stringResource(R.string.partner_sync_onboarding_subtitle),
        modifier = modifier,
        centerContent = true,
        titleContent = {
            VittifyExpressiveHeadline(
                text = headlineText,
                accentText = headlineAccent,
                effect = VittifyTextEffect.WordRise,
                replayKey = "partner_headline"
            )
        },
        footer = {
            VittifyButton(
                text = stringResource(R.string.finish_and_enter_app),
                onClick = onCompleteSetup,
                variant = VittifyButtonVariant.Primary,
                size = VittifyButtonSize.Large,
                trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                modifier = Modifier.fillMaxWidth()
            )
            AnimatedVisibility(
                visible = !isPartnerPaired,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                VittifyButton(
                    text = stringResource(R.string.pair_later_action),
                    onClick = onPairLater,
                    variant = VittifyButtonVariant.Text,
                    size = VittifyButtonSize.Compact,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    ) {
        // 1. Live Pairing Status Pill
        val pillContainerColor = if (isPartnerPaired) {
            semanticColors.income.copy(alpha = alpha.badgeContainer)
        } else {
            VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer)
        }
        val pillContentColor = if (isPartnerPaired) {
            semanticColors.income
        } else {
            MaterialTheme.colorScheme.onSurface
        }
        VittifySurface(
            shape = shapes.pill,
            containerColor = pillContainerColor,
            shadowTier = VittifyShadowTier.Subtle
        ) {
            Row(
                modifier = Modifier.padding(horizontal = spacing.standard, vertical = spacing.tight),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                Icon(
                    imageVector = if (isPartnerPaired) Icons.Rounded.CheckCircle else Icons.Rounded.Sync,
                    contentDescription = null,
                    tint = if (isPartnerPaired) semanticColors.income else semanticColors.info,
                    modifier = Modifier.size(sizes.iconXs)
                )
                Text(
                    text = if (isPartnerPaired) {
                        stringResource(
                            R.string.partner_status_paired_short,
                            partnerName ?: stringResource(R.string.partner_default_name)
                        )
                    } else {
                        stringResource(R.string.partner_status_listening_short)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = pillContentColor
                )
            }
        }

        // 2. Editable Device Name
        DeviceNameRow(
            deviceName = myDeviceName,
            onEditClick = onOpenDeviceRename
        )

        if (!isPartnerPaired) {
            // 3. Nearby Devices Discovery & Tap-to-Pair Approval
            NearbyDevicesCard(
                nearbyDevices = nearbyDevices,
                outgoingPairState = outgoingPairState,
                isDiscoveryActive = isDiscoveryActive,
                hasPermissions = permissionsGranted,
                onRequestPermissions = {
                    permissionLauncher.launch(requiredP2pPermissions().toTypedArray())
                },
                onTapDevice = onTapNearbyDevice,
                onCancelOutgoing = onCancelOutgoingPair,
                onDismissError = onDismissPairError
            )

            // 4. Inline QR / Scan Switcher Fallback
            VittifySectionHeader(title = stringResource(R.string.partner_or_pair_qr_header))

            InlineQrPairingCard(
                clusterId = pairingCode ?: clusterId,
                qrBitmap = qrBitmap,
                isGeneratingQr = isGeneratingQr,
                pairingInput = pairingInput,
                pairingError = pairingCodeError,
                onPairingInputChange = onPairingInputChange,
                onApplyPairingCode = onApplyPairingCode,
                onScanPartnerQrCamera = onScanPartnerQrCamera,
                onCopyCode = onCopyCode
            )
        }

        // 5. Quiet Privacy Note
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
                text = stringResource(R.string.partner_p2p_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showDeviceRenameDialog) {
        DeviceRenameDialog(
            name = deviceNameInput,
            onNameChange = onDeviceNameInputChange,
            onSave = onSaveDeviceName,
            onDismiss = onDismissDeviceRename
        )
    }

    incomingPairRequest?.let { request ->
        PairApprovalDialog(
            request = request,
            onAccept = { onAcceptIncomingPair(request.endpointId) },
            onDecline = { onRejectIncomingPair(request.endpointId) }
        )
    }
}
