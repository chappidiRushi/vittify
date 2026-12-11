package com.reddy.vittify.presentation.ui.features.onboarding.steps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

private enum class PermissionRowStatus {
    GRANTED,
    REJECTED,
    NOT_DETERMINED
}

/**
 * Step 2: Unified Permissions Hub.
 */
@Composable
fun PermissionsHubStep(
    smsGranted: Boolean,
    notificationGranted: Boolean,
    nearbyGranted: Boolean,
    cameraGranted: Boolean,
    smsDenied: Boolean = false,
    notificationDenied: Boolean = false,
    nearbyDenied: Boolean = false,
    cameraDenied: Boolean = false,
    onRequestSms: () -> Unit,
    onRequestNotification: () -> Unit,
    onRequestNearby: () -> Unit,
    onRequestCamera: () -> Unit,
    onRequestAllPermissions: () -> Unit = {},
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val allGranted = smsGranted && notificationGranted && nearbyGranted && cameraGranted

    OnboardingStepLayout(
        title = stringResource(R.string.permissions_hub_title),
        subtitle = stringResource(R.string.permissions_hub_subtitle),
        modifier = modifier,
        footer = {
            if (!allGranted) {
                VittifyButton(
                    text = stringResource(R.string.grant_all_permissions),
                    onClick = onRequestAllPermissions,
                    variant = VittifyButtonVariant.Primary,
                    size = VittifyButtonSize.Large,
                    modifier = Modifier.fillMaxWidth()
                )
                VittifyButton(
                    text = stringResource(R.string.continue_action),
                    onClick = onContinue,
                    variant = VittifyButtonVariant.Tonal,
                    size = VittifyButtonSize.Medium,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                VittifyButton(
                    text = stringResource(R.string.continue_action),
                    onClick = onContinue,
                    variant = VittifyButtonVariant.Primary,
                    size = VittifyButtonSize.Large,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.hairline)
        ) {
            PermissionRowItem(
                icon = Icons.AutoMirrored.Rounded.Message,
                title = stringResource(R.string.perm_messages_title),
                description = stringResource(R.string.perm_messages_desc),
                isGranted = smsGranted,
                isDenied = smsDenied,
                position = ListItemPosition.Top,
                onGrantClick = onRequestSms
            )
            PermissionRowItem(
                icon = Icons.Rounded.Notifications,
                title = stringResource(R.string.perm_notifications_title),
                description = stringResource(R.string.perm_notifications_desc),
                isGranted = notificationGranted,
                isDenied = notificationDenied,
                position = ListItemPosition.Middle,
                onGrantClick = onRequestNotification
            )
            PermissionRowItem(
                icon = Icons.AutoMirrored.Rounded.BluetoothSearching,
                title = stringResource(R.string.perm_nearby_title),
                description = stringResource(R.string.perm_nearby_desc),
                isGranted = nearbyGranted,
                isDenied = nearbyDenied,
                position = ListItemPosition.Middle,
                onGrantClick = onRequestNearby
            )
            PermissionRowItem(
                icon = Icons.Rounded.CameraAlt,
                title = stringResource(R.string.perm_camera_title),
                description = stringResource(R.string.perm_camera_desc),
                isGranted = cameraGranted,
                isDenied = cameraDenied,
                position = ListItemPosition.Bottom,
                onGrantClick = onRequestCamera
            )
        }

        VittifyInlineBanner(
            message = stringResource(R.string.permissions_privacy_note),
            tone = VittifyBannerTone.Info,
            icon = Icons.Rounded.Lock
        )
    }
}

@Composable
private fun PermissionRowItem(
    icon: ImageVector,
    title: String,
    description: String,
    isGranted: Boolean,
    isDenied: Boolean,
    position: ListItemPosition,
    onGrantClick: () -> Unit
) {
    val colors = VittifyTheme.colors
    val status = when {
        isGranted -> PermissionRowStatus.GRANTED
        isDenied -> PermissionRowStatus.REJECTED
        else -> PermissionRowStatus.NOT_DETERMINED
    }
    val badgeTone = when (status) {
        PermissionRowStatus.GRANTED -> VittifyBadgeTone.GREEN
        PermissionRowStatus.REJECTED -> VittifyBadgeTone.RED
        PermissionRowStatus.NOT_DETERMINED -> VittifyBadgeTone.NEUTRAL
    }

    VittifyListItem(
        position = position,
        onClick = if (status == PermissionRowStatus.GRANTED) null else onGrantClick,
        leading = {
            VittifyCategoryBadge(
                iconSpec = VittifyIconSpec.Vector(icon),
                tone = badgeTone,
                badgeShape = VittifyBadgeShape.Circle
            )
        },
        headline = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        supporting = {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailing = {
            when (status) {
                PermissionRowStatus.GRANTED -> {
                    VittifyChip(
                        label = stringResource(R.string.perm_status_granted),
                        variant = VittifyChipVariant.StatusTag,
                        leadingIcon = Icons.Rounded.Check,
                        accentColor = colors.income,
                        compact = true
                    )
                }

                PermissionRowStatus.REJECTED -> {
                    VittifyChip(
                        label = stringResource(R.string.perm_status_rejected),
                        variant = VittifyChipVariant.Filter,
                        selected = true,
                        leadingIcon = Icons.Rounded.Close,
                        accentColor = colors.expense,
                        compact = true,
                        onClick = onGrantClick
                    )
                }

                PermissionRowStatus.NOT_DETERMINED -> {
                    VittifyChip(
                        label = stringResource(R.string.perm_status_grant),
                        variant = VittifyChipVariant.Action,
                        compact = true,
                        onClick = onGrantClick
                    )
                }
            }
        }
    )
}
