package com.reddy.vittify.presentation.ui.features.sync

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.core.content.ContextCompat
import com.reddy.vittify.data.sync.transport.ConnectionState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLoadingIndicator
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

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
    prefix: String,
    modifier: Modifier = Modifier
) {
    val semanticColors = VittifyTheme.colors
    val colorScheme = MaterialTheme.colorScheme

    val isConnected = connectionState is ConnectionState.Connected
    val isConnecting = connectionState is ConnectionState.Searching || connectionState is ConnectionState.Connecting
    val (label, icon, accent) = when {
        !isEnabled -> Triple("$prefix: Off", Icons.Rounded.LinkOff, colorScheme.outline)
        isConnected -> Triple("$prefix: Connected", Icons.Rounded.CheckCircle, semanticColors.success)
        isConnecting -> Triple(
            "$prefix: ${if (connectionState is ConnectionState.Searching) "Searching" else "Connecting"}",
            Icons.Rounded.Sync,
            semanticColors.warning
        )
        else -> Triple("$prefix: Disconnected", Icons.Rounded.ErrorOutline, colorScheme.error)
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
