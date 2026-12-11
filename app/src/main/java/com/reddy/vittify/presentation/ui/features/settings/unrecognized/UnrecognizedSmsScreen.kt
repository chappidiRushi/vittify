package com.reddy.vittify.presentation.ui.features.settings.unrecognized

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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.UnrecognizedSmsEntity
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.icons.Bag
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.Send
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import java.time.format.DateTimeFormatter

private val SMS_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM dd, yyyy • HH:mm")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnrecognizedSmsScreen(
    modifier: Modifier = Modifier,
    onNavigateBack: () -> Unit,
    unrecognizedSmsViewModel: UnrecognizedSmsViewModel = hiltViewModel()
) {
    val uiState by unrecognizedSmsViewModel.uiState.collectAsStateWithLifecycle()
    val showReported by unrecognizedSmsViewModel.showReported.collectAsStateWithLifecycle()
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var selectedMessage by remember { mutableStateOf<UnrecognizedSmsEntity?>(null) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }

    VittifyScreenScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = stringResource(R.string.unrecognized_messages_title),
                    showBackButton = true,
                    onBackClick = onNavigateBack
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                top = paddingValues.calculateTopPadding() + spacing.compact,
                bottom = paddingValues.calculateBottomPadding() + spacing.hero
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            item(key = "header_platter") {
                VittifyPlatter(
                    shape = shapes.hero,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.unrecognized_bank_messages),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = stringResource(R.string.unrecognized_bank_messages_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            VittifyChip(
                                label = stringResource(R.string.show_reported),
                                selected = showReported,
                                variant = VittifyChipVariant.Filter,
                                leadingIcon = if (showReported) Icons.Rounded.Check else null,
                                onClick = unrecognizedSmsViewModel::toggleShowReported
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(spacing.micro)) {
                                if (uiState.unreportedCount > 0) {
                                    VittifyChip(
                                        label = stringResource(R.string.count_new_format, uiState.unreportedCount),
                                        selected = true,
                                        variant = VittifyChipVariant.StatusTag,
                                        compact = true
                                    )
                                }
                                if (uiState.reportedCount > 0) {
                                    VittifyChip(
                                        label = stringResource(R.string.count_reported_format, uiState.reportedCount),
                                        selected = false,
                                        variant = VittifyChipVariant.StatusTag,
                                        compact = true
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.messages.isEmpty()) {
                item(key = "empty_state") {
                    VittifyStateView(
                        mode = VittifyStateMode.Empty,
                        icon = Icons.Rounded.CheckCircle,
                        title = stringResource(R.string.unrecognized_messages_title),
                        message = stringResource(R.string.no_unrecognized_messages),
                        modifier = Modifier.padding(top = spacing.hero)
                    )
                }
            } else {
                itemsIndexed(
                    items = uiState.messages,
                    key = { _, item -> item.id }
                ) { index, message ->
                    UnrecognizedSmsRow(
                        message = message,
                        position = ListItemPosition.from(index, uiState.messages.size),
                        onReport = { unrecognizedSmsViewModel.reportMessage(message) },
                        onDelete = {
                            selectedMessage = message
                            showDeleteConfirmation = true
                        }
                    )
                }
            }
        }
    }

    if (showDeleteConfirmation && selectedMessage != null) {
        VittifyDialog(
            title = stringResource(R.string.delete_message),
            message = stringResource(R.string.delete_message_confirm_desc),
            tone = VittifyDialogTone.Destructive,
            icon = Icons.Rounded.DeleteForever,
            confirmLabel = stringResource(R.string.delete),
            dismissLabel = stringResource(R.string.cancel),
            onDismiss = {
                showDeleteConfirmation = false
                selectedMessage = null
            },
            onConfirm = {
                selectedMessage?.let { unrecognizedSmsViewModel.deleteMessage(it) }
                showDeleteConfirmation = false
                selectedMessage = null
            }
        )
    }
}

@Composable
private fun UnrecognizedSmsRow(
    message: UnrecognizedSmsEntity,
    position: ListItemPosition,
    onReport: () -> Unit,
    onDelete: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val formattedDate = remember(message.receivedAt) {
        message.receivedAt.format(SMS_DATE_FORMATTER)
    }

    VittifyListItem(
        position = position,
        headline = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = message.sender,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (message.reported) {
                    VittifyChip(
                        label = stringResource(R.string.reported),
                        selected = false,
                        variant = VittifyChipVariant.StatusTag,
                        compact = true
                    )
                }
            }
        },
        supporting = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = message.smsBody,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VittifyButton(
                        text = stringResource(R.string.delete),
                        variant = VittifyButtonVariant.Text,
                        size = VittifyButtonSize.Compact,
                        leadingIcon = Iconax.Bag,
                        onClick = onDelete
                    )
                    if (!message.reported) {
                        VittifyButton(
                            text = stringResource(R.string.report),
                            variant = VittifyButtonVariant.Primary,
                            size = VittifyButtonSize.Compact,
                            leadingIcon = Iconax.Send,
                            onClick = onReport
                        )
                    }
                }
            }
        }
    )
}
