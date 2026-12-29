package com.reddy.vittify.presentation.ui.features.onboarding.steps

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCode
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherStyle
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLoadingIndicator
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.foundation.VittifyExpressiveHeadline
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifySurface
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTextEffect
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.theme.VittifyShadowTier
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.persistentListOf

private enum class PartnerSyncTab {
    SHOW_QR,
    SCAN_QR
}

/**
 * Step 6: Partner Sync (Couple Pairing Hub) with status pill, QR/scan tabs, and local P2P privacy note.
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
    val motion = VittifyTheme.motion
    val alpha = VittifyTheme.alpha
    val semanticColors = VittifyTheme.colors

    var selectedTab by remember { mutableStateOf(PartnerSyncTab.SHOW_QR) }

    val showQrLabel = stringResource(R.string.tab_show_qr)
    val scanQrLabel = stringResource(R.string.tab_scan_qr)
    val tabOptions = remember(showQrLabel, scanQrLabel) {
        persistentListOf(
            VittifySwitcherOption(PartnerSyncTab.SHOW_QR, showQrLabel, Icons.Rounded.QrCode),
            VittifySwitcherOption(PartnerSyncTab.SCAN_QR, scanQrLabel, Icons.Rounded.QrCodeScanner)
        )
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
        // 1. Compact Live Pairing Status Pill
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

        // 2. Mode Switcher
        VittifySegmentedSwitcher(
            options = tabOptions,
            selected = selectedTab,
            onSelect = { selectedTab = it },
            style = VittifySwitcherStyle.Standard,
            modifier = Modifier.fillMaxWidth()
        )

        // 3. Mode Content
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                fadeIn(motion.quickTweenFloatSpec) togetherWith fadeOut(motion.quickTweenFloatSpec)
            },
            label = "partner_sync_tab"
        ) { tab ->
            if (tab == PartnerSyncTab.SHOW_QR) {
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

                        val displayCode = pairingCode ?: clusterId
                        displayCode?.let { code ->
                            VittifyListItem(
                                position = ListItemPosition.Single,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                            placeholder = stringResource(R.string.pairing_code_placeholder)
                        )

                        VittifyButton(
                            text = stringResource(R.string.pair_devices_action),
                            onClick = { onApplyPairingCode(pairingInput) },
                            variant = VittifyButtonVariant.Tonal,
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

        // 4. Quiet Local P2P Privacy Note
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
}
