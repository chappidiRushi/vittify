package com.reddy.vittify.presentation.ui.features.onboarding.steps

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.foundation.VittifyExpressiveHeadline
import com.reddy.vittify.presentation.ui.components.foundation.VittifyGroupedList
import com.reddy.vittify.presentation.ui.components.foundation.VittifyRollingNumber
import com.reddy.vittify.presentation.ui.components.foundation.VittifySurface
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTextEffect
import com.reddy.vittify.presentation.ui.theme.VittifyShadowTier
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.persistentListOf

private const val COUNT_MARKER = "\u0000COUNT\u0000"

private enum class PermissionRowStatus {
    GRANTED,
    REJECTED,
    NOT_DETERMINED
}

@Immutable
private data class PermissionEntry(
    val id: String,
    val icon: ImageVector,
    val titleRes: Int,
    val descRes: Int,
    val defaultTone: VittifyBadgeTone,
    val isGranted: Boolean,
    val isDenied: Boolean,
    val onGrantClick: () -> Unit
)

/**
 * Step 2: Permissions setup with live rolling progress count and calm capability rows.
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
    val sizes = VittifyTheme.sizes

    val entries = remember(
        smsGranted,
        notificationGranted,
        cameraGranted,
        nearbyGranted,
        smsDenied,
        notificationDenied,
        cameraDenied,
        nearbyDenied,
        onRequestSms,
        onRequestNotification,
        onRequestCamera,
        onRequestNearby
    ) {
        persistentListOf(
            PermissionEntry(
                id = "sms",
                icon = Icons.AutoMirrored.Rounded.Message,
                titleRes = R.string.perm_messages_title,
                descRes = R.string.perm_messages_desc,
                defaultTone = VittifyBadgeTone.BLUE,
                isGranted = smsGranted,
                isDenied = smsDenied,
                onGrantClick = onRequestSms
            ),
            PermissionEntry(
                id = "notifications",
                icon = Icons.Rounded.Notifications,
                titleRes = R.string.perm_notifications_title,
                descRes = R.string.perm_notifications_desc,
                defaultTone = VittifyBadgeTone.ORANGE,
                isGranted = notificationGranted,
                isDenied = notificationDenied,
                onGrantClick = onRequestNotification
            ),
            PermissionEntry(
                id = "camera",
                icon = Icons.Rounded.CameraAlt,
                titleRes = R.string.perm_camera_title,
                descRes = R.string.perm_camera_desc,
                defaultTone = VittifyBadgeTone.CYAN,
                isGranted = cameraGranted,
                isDenied = cameraDenied,
                onGrantClick = onRequestCamera
            ),
            PermissionEntry(
                id = "nearby",
                icon = Icons.AutoMirrored.Rounded.BluetoothSearching,
                titleRes = R.string.perm_nearby_title,
                descRes = R.string.perm_nearby_desc,
                defaultTone = VittifyBadgeTone.PURPLE,
                isGranted = nearbyGranted,
                isDenied = nearbyDenied,
                onGrantClick = onRequestNearby
            )
        )
    }

    val totalCount = entries.size
    val grantedCount = remember(smsGranted, notificationGranted, cameraGranted, nearbyGranted) {
        listOf(smsGranted, notificationGranted, cameraGranted, nearbyGranted).count { it }
    }
    val allGranted = grantedCount == totalCount
    val headlineText = stringResource(R.string.permissions_headline)
    val headlineAccent = stringResource(R.string.permissions_headline_accent)

    OnboardingStepLayout(
        title = headlineText,
        subtitle = stringResource(R.string.permissions_hub_subtitle),
        modifier = modifier,
        centerContent = true,
        titleContent = {
            VittifyExpressiveHeadline(
                text = headlineText,
                accentText = headlineAccent.ifBlank { null },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                effect = VittifyTextEffect.WordRise
            )
        },
        footer = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                if (allGranted) {
                    VittifyButton(
                        text = stringResource(R.string.continue_action),
                        onClick = onContinue,
                        variant = VittifyButtonVariant.Primary,
                        size = VittifyButtonSize.Large,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    val primaryText = if (grantedCount == 0) {
                        stringResource(R.string.grant_all_permissions)
                    } else {
                        stringResource(R.string.allow_remaining_format, totalCount - grantedCount)
                    }
                    val secondaryText = if (grantedCount == 0) {
                        stringResource(R.string.skip_for_now)
                    } else {
                        stringResource(R.string.continue_action)
                    }
                    VittifyButton(
                        text = primaryText,
                        onClick = onRequestAllPermissions,
                        variant = VittifyButtonVariant.Primary,
                        size = VittifyButtonSize.Large,
                        modifier = Modifier.fillMaxWidth()
                    )
                    VittifyButton(
                        text = secondaryText,
                        onClick = onContinue,
                        variant = VittifyButtonVariant.Text,
                        size = VittifyButtonSize.Medium,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            PermissionsCountPill(
                grantedCount = grantedCount,
                totalCount = totalCount
            )
        }

        VittifyGroupedList(items = entries) { _, position, entry ->
            PermissionRowItem(
                icon = entry.icon,
                title = stringResource(entry.titleRes),
                description = stringResource(entry.descRes),
                defaultTone = entry.defaultTone,
                isGranted = entry.isGranted,
                isDenied = entry.isDenied,
                position = position,
                onGrantClick = entry.onGrantClick
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.compact, vertical = spacing.micro),
            horizontalArrangement = Arrangement.spacedBy(spacing.tight, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(sizes.iconSm)
            )
            Text(
                text = stringResource(R.string.permissions_privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PermissionsCountPill(
    grantedCount: Int,
    totalCount: Int,
    modifier: Modifier = Modifier
) {
    val allGranted = grantedCount >= totalCount
    val colors = VittifyTheme.colors
    val alpha = VittifyTheme.alpha
    val shapes = VittifyTheme.shapes
    val spacing = VittifyTheme.spacing
    val motion = VittifyTheme.motion

    val targetContainer = if (allGranted) {
        colors.income.copy(alpha = alpha.badgeContainer)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val targetContent = if (allGranted) {
        colors.income
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    val containerColor by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = motion.snappyColorSpec,
        label = "perm_count_pill_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = targetContent,
        animationSpec = motion.snappyColorSpec,
        label = "perm_count_pill_fg"
    )

    val templateRes = if (allGranted) {
        R.string.permissions_count_all_set_format
    } else {
        R.string.permissions_count_format
    }
    val formattedWithMarker = stringResource(templateRes, COUNT_MARKER, totalCount)
    val markerIndex = formattedWithMarker.indexOf(COUNT_MARKER)
    val prefix = if (markerIndex > 0) formattedWithMarker.substring(0, markerIndex) else ""
    val suffix = if (markerIndex >= 0) {
        formattedWithMarker.substring(markerIndex + COUNT_MARKER.length)
    } else {
        formattedWithMarker
    }
    val labelStyle = MaterialTheme.typography.labelMedium

    VittifySurface(
        shape = shapes.pill,
        containerColor = containerColor,
        contentColor = contentColor,
        shadowTier = VittifyShadowTier.Subtle,
        border = null,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = spacing.compact, vertical = spacing.micro)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (prefix.isNotEmpty()) {
                Text(
                    text = prefix,
                    style = labelStyle,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                    maxLines = 1
                )
            }
            if (markerIndex >= 0) {
                VittifyRollingNumber(
                    value = grantedCount,
                    style = labelStyle,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
            }
            if (suffix.isNotEmpty()) {
                Text(
                    text = suffix,
                    style = labelStyle,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PermissionRowItem(
    icon: ImageVector,
    title: String,
    description: String,
    defaultTone: VittifyBadgeTone,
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
        PermissionRowStatus.NOT_DETERMINED -> defaultTone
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
                        label = stringResource(R.string.retry),
                        variant = VittifyChipVariant.Filter,
                        selected = true,
                        leadingIcon = Icons.Rounded.Refresh,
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
