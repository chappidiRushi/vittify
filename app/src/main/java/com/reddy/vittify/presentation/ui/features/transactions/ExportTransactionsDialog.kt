package com.reddy.vittify.presentation.ui.features.transactions

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.export.ExportResult
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLinearProgress
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.ImportArrow01
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import java.time.format.DateTimeFormatter

private val EXPORT_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy")

@Composable
fun ExportTransactionsDialog(
    transactions: List<TransactionEntity>,
    onDismiss: () -> Unit,
    viewModel: ExportViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val alpha = VittifyTheme.alpha

    var exportState by remember { mutableStateOf<ExportState>(ExportState.Ready) }

    val startExport: () -> Unit = {
        scope.launch {
            viewModel.exportTransactions(transactions).collect { result ->
                exportState = when (result) {
                    is ExportResult.Progress -> ExportState.Exporting(
                        progress = result.progress,
                        message = result.message
                    )
                    is ExportResult.Success -> ExportState.Success(
                        uri = result.uri,
                        fileName = result.fileName,
                        transactionCount = result.transactionCount,
                        fileSizeBytes = result.fileSizeBytes
                    )
                    is ExportResult.Error -> ExportState.Error(message = result.message)
                }
            }
        }
    }

    val state = exportState
    val (title, message, icon, tone) = when (state) {
        is ExportState.Ready -> DialogHeaderMeta(
            title = stringResource(R.string.export_transactions),
            message = stringResource(R.string.export_transactions_desc, transactions.size),
            icon = Iconax.ImportArrow01,
            tone = VittifyDialogTone.Info
        )
        is ExportState.Exporting -> DialogHeaderMeta(
            title = stringResource(R.string.exporting),
            message = state.message,
            icon = Icons.Rounded.HourglassTop,
            tone = VittifyDialogTone.Info
        )
        is ExportState.Success -> DialogHeaderMeta(
            title = stringResource(R.string.export_complete),
            message = stringResource(R.string.export_success_msg_format, state.transactionCount),
            icon = Icons.Rounded.CheckCircle,
            tone = VittifyDialogTone.Info
        )
        is ExportState.Error -> DialogHeaderMeta(
            title = stringResource(R.string.export_failed),
            message = state.message,
            icon = Icons.Rounded.ErrorOutline,
            tone = VittifyDialogTone.Destructive
        )
    }

    val confirmLabel = when (state) {
        is ExportState.Ready -> stringResource(R.string.export)
        is ExportState.Exporting -> stringResource(R.string.exporting)
        is ExportState.Success -> stringResource(R.string.share)
        is ExportState.Error -> stringResource(R.string.retry)
    }

    val dismissLabel = when (state) {
        is ExportState.Ready, is ExportState.Exporting -> stringResource(R.string.cancel)
        is ExportState.Success -> stringResource(R.string.done)
        is ExportState.Error -> stringResource(R.string.close)
    }

    VittifyDialog(
        title = title,
        message = message,
        tone = tone,
        icon = icon,
        confirmLabel = confirmLabel,
        dismissLabel = dismissLabel,
        isConfirmLoading = state is ExportState.Exporting,
        onDismiss = {
            if (state !is ExportState.Exporting) onDismiss()
        },
        onConfirm = {
            when (state) {
                is ExportState.Ready -> startExport()
                is ExportState.Exporting -> Unit
                is ExportState.Success -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_STREAM, state.uri)
                        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.csv_export_subject))
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(
                        Intent.createChooser(shareIntent, context.getString(R.string.share_csv))
                    )
                }
                is ExportState.Error -> exportState = ExportState.Ready
            }
        },
        bodyContent = when (state) {
            is ExportState.Ready -> {
                {
                    VittifyPlatter(
                        shape = shapes.input,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = null,
                        contentPadding = PaddingValues(spacing.compact)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.total_transactions_export),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = transactions.size.toString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            if (transactions.isNotEmpty()) {
                                val minDate = transactions.minOf { it.dateTime }
                                val maxDate = transactions.maxOf { it.dateTime }
                                val startDate = minDate.format(EXPORT_DATE_FORMATTER)
                                val endDate = maxDate.format(EXPORT_DATE_FORMATTER)
                                Column(verticalArrangement = Arrangement.spacedBy(spacing.hairline)) {
                                    Text(
                                        text = stringResource(R.string.date_range),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "$startDate - $endDate",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
            is ExportState.Exporting -> {
                {
                    VittifyLinearProgress(progress = state.progress)
                }
            }
            is ExportState.Success -> {
                {
                    VittifyPlatter(
                        shape = shapes.input,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        border = null,
                        contentPadding = PaddingValues(spacing.compact)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.micro)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.InsertDriveFile,
                                    contentDescription = null,
                                    modifier = Modifier.size(sizes.iconXs),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = state.fileName,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Text(
                                text = stringResource(R.string.size_format, formatFileSize(state.fileSizeBytes)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = alpha.mutedText)
                            )
                        }
                    }
                }
            }
            is ExportState.Error -> null
        }
    )
}

private data class DialogHeaderMeta(
    val title: String,
    val message: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val tone: VittifyDialogTone
)

private sealed class ExportState {
    object Ready : ExportState()
    data class Exporting(val progress: Float, val message: String) : ExportState()
    data class Success(
        val uri: Uri,
        val fileName: String,
        val transactionCount: Int,
        val fileSizeBytes: Long
    ) : ExportState()
    data class Error(val message: String) : ExportState()
}

private fun formatFileSize(bytes: Long): String {
    val df = DecimalFormat("#.##")
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${df.format(bytes / 1024.0)} KB"
        else -> "${df.format(bytes / (1024.0 * 1024.0))} MB"
    }
}
