package com.reddy.vittify.presentation.ui.features.onboarding.steps

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCode
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Sync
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
import androidx.compose.ui.text.font.FontWeight
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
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
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.persistentListOf

private enum class PartnerSyncTab {
    SHOW_QR,
    SCAN_QR
}

/**
 * Step 6: Partner Sync (Couple Pairing Hub).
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
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    var selectedTab by remember { mutableStateOf(PartnerSyncTab.SHOW_QR) }

    val showQrLabel = stringResource(R.string.tab_show_qr)
    val scanQrLabel = stringResource(R.string.tab_scan_qr)
    val tabOptions = remember(showQrLabel, scanQrLabel) {
        persistentListOf(
            VittifySwitcherOption(PartnerSyncTab.SHOW_QR, showQrLabel, Icons.Rounded.QrCode),
            VittifySwitcherOption(PartnerSyncTab.SCAN_QR, scanQrLabel, Icons.Rounded.QrCodeScanner)
        )
    }

    OnboardingStepLayout(
        title = stringResource(R.string.partner_sync_onboarding_title),
        subtitle = stringResource(R.string.partner_sync_onboarding_subtitle),
        modifier = modifier,
        footer = {
            VittifyButton(
                text = stringResource(R.string.finish_and_enter_app),
                onClick = onCompleteSetup,
                variant = VittifyButtonVariant.Primary,
                size = VittifyButtonSize.Large,
                modifier = Modifier.fillMaxWidth()
            )
            VittifyButton(
                text = stringResource(R.string.pair_later_action),
                onClick = onPairLater,
                variant = VittifyButtonVariant.Text,
                size = VittifyButtonSize.Medium,
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        // 1. P2P Security Notice
        VittifyPlatter {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.compact),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VittifyCategoryBadge(
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Lock),
                    tone = VittifyBadgeTone.BLUE,
                    badgeShape = VittifyBadgeShape.Circle,
                    badgeSize = sizes.avatarSm,
                    iconSize = sizes.iconMd
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.partner_p2p_badge_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.partner_p2p_badge_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 2. Live Pairing Status Banner
        VittifyInlineBanner(
            message = if (isPartnerPaired) {
                stringResource(R.string.status_paired_partner, partnerName ?: "Partner")
            } else {
                stringResource(R.string.status_listening_partner)
            },
            tone = if (isPartnerPaired) VittifyBannerTone.Success else VittifyBannerTone.Info,
            icon = if (isPartnerPaired) Icons.Rounded.CheckCircle else Icons.Rounded.Sync
        )

        // 3. Mode Switcher
        VittifySegmentedSwitcher(
            options = tabOptions,
            selected = selectedTab,
            onSelect = { selectedTab = it },
            style = VittifySwitcherStyle.Compact,
            modifier = Modifier.fillMaxWidth()
        )

        // 4. Mode Content
        if (selectedTab == PartnerSyncTab.SHOW_QR) {
            VittifyPlatter {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.standard)
                ) {
                    // White quiet zone required for camera QR readability even in dark mode
                    Surface(
                        shape = shapes.hero,
                        color = Color.White,
                        tonalElevation = VittifyTheme.elevation.platter,
                        modifier = Modifier
                            .widthIn(max = sizes.chartHeight)
                            .fillMaxWidth()
                            .aspectRatio(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(spacing.standard),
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

                    val displayCode = pairingCode ?: clusterId
                    displayCode?.let { code ->
                        VittifyListItem(
                            position = ListItemPosition.Single,
                            headline = {
                                Text(
                                    text = "PAIRING CODE",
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

                    Text(
                        text = stringResource(R.string.or_enter_code_manually),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    VittifyTextField(
                        value = pairingInput,
                        onValueChange = onPairingInputChange,
                        placeholder = stringResource(R.string.pairing_code_placeholder)
                    )

                    VittifyButton(
                        text = stringResource(R.string.pair_devices_action),
                        onClick = { onApplyPairingCode(pairingInput) },
                        variant = VittifyButtonVariant.Outlined,
                        size = VittifyButtonSize.Medium,
                        state = if (pairingInput.isNotBlank()) {
                            VittifyButtonState.Default
                        } else {
                            VittifyButtonState.Disabled
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
