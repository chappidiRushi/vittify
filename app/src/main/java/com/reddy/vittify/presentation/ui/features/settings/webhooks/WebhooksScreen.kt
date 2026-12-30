package com.reddy.vittify.presentation.ui.features.settings.webhooks

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Webhook
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.reddy.vittify.data.database.entity.WebhookLogEntity
import com.reddy.vittify.data.database.entity.WebhookLogStatus
import com.reddy.vittify.data.database.entity.WebhookProfileEntity
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyCircularProgress
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitch
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenu
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenuItem
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

private val LogTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d yyyy, HH:mm", Locale.getDefault())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebhooksScreen(
    onNavigateBack: () -> Unit,
    onNavigateToEditor: (String?) -> Unit,
    showTopBar: Boolean = true,
    viewModel: WebhooksViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val bodyList: @Composable (PaddingValues) -> Unit = { contentPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                top = spacing.compact,
                bottom = spacing.hero
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            item(key = "byoapi_intro") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    VittifySectionHeader(title = stringResource(R.string.byoapi_sync_title))
                    Text(
                        text = stringResource(R.string.byoapi_sync_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    VittifyInlineBanner(
                        message = stringResource(R.string.byoapi_sync_warning),
                        tone = VittifyBannerTone.Error,
                        icon = Icons.Rounded.Info
                    )
                }
            }

            item(key = "flash_message") {
                AnimatedVisibility(visible = uiState.message != null) {
                    uiState.message?.let { message ->
                        LaunchedEffect(message) {
                            delay(3_000)
                            viewModel.clearMessage()
                        }
                        VittifyInlineBanner(
                            message = message,
                            tone = VittifyBannerTone.Info,
                            onDismiss = viewModel::clearMessage
                        )
                    }
                }
            }

            item(key = "sync_now") {
                VittifyListItem(
                    position = ListItemPosition.Single,
                    onClick = { if (!uiState.isSyncing) viewModel.syncNow() },
                    leading = {
                        VittifyCategoryBadge(
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.PlayArrow),
                            tone = VittifyBadgeTone.GREEN
                        )
                    },
                    headline = {
                        Text(
                            text = stringResource(R.string.sync_now),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                    },
                    supporting = {
                        Text(
                            text = stringResource(R.string.sync_now_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailing = {
                        if (uiState.isSyncing) {
                            VittifyCircularProgress()
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            }

            if (uiState.settingsLoaded) {
                item(key = "sync_schedule_header") {
                    VittifySectionHeader(
                        title = stringResource(R.string.sync_schedule_title),
                        modifier = Modifier.padding(top = spacing.tight)
                    )
                }
                item(key = "sync_schedule_card") {
                    WebhookSyncSettingsCard(
                        settings = uiState.settings,
                        onSettingsChange = viewModel::saveSettings
                    )
                }
            }

            item(key = "profiles_header") {
                VittifySectionHeader(
                    title = stringResource(R.string.webhook_profiles_title),
                    modifier = Modifier.padding(top = spacing.tight)
                )
            }

            if (uiState.profiles.isEmpty()) {
                item(key = "empty_profiles") {
                    VittifyListItem(
                        position = ListItemPosition.Single,
                        onClick = { onNavigateToEditor(null) },
                        leading = {
                            VittifyCategoryBadge(
                                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Webhook),
                                tone = VittifyBadgeTone.PURPLE
                            )
                        },
                        headline = {
                            Text(
                                text = stringResource(R.string.no_webhook_profiles),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                        },
                        supporting = {
                            Text(
                                text = stringResource(R.string.no_webhook_profiles_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailing = {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    )
                }
            } else {
                itemsIndexed(
                    items = uiState.profiles,
                    key = { _, profile -> "profile_${profile.id}" }
                ) { index, profile ->
                    WebhookProfileRow(
                        profile = profile,
                        position = ListItemPosition.from(index, uiState.profiles.size + 1),
                        onClick = { onNavigateToEditor(profile.id) },
                        onToggle = { viewModel.toggleProfile(profile, it) },
                        onEdit = { onNavigateToEditor(profile.id) },
                        onDelete = { viewModel.deleteProfile(profile.id) }
                    )
                }

                item(key = "add_webhook_cta") {
                    VittifyListItem(
                        position = ListItemPosition.Bottom,
                        isHighlighted = true,
                        onClick = { onNavigateToEditor(null) },
                        leading = {
                            VittifyCategoryBadge(
                                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Add),
                                tone = VittifyBadgeTone.BLUE
                            )
                        },
                        headline = {
                            Text(
                                text = stringResource(R.string.add_webhook),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        supporting = {
                            Text(
                                text = stringResource(R.string.create_webhook_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailing = {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    )
                }
            }

            item(key = "delivery_logs_header") {
                VittifySectionHeader(
                    title = stringResource(R.string.delivery_logs_title),
                    modifier = Modifier.padding(top = spacing.tight),
                    trailingContent = if (uiState.logs.isNotEmpty()) {
                        {
                            Text(
                                text = "${uiState.logs.size} / 100",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        null
                    }
                )
            }

            if (uiState.logs.isEmpty()) {
                item(key = "empty_logs") {
                    VittifyListItem(
                        position = ListItemPosition.Single,
                        leading = {
                            VittifyCategoryBadge(
                                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.History),
                                tone = VittifyBadgeTone.BLUE
                            )
                        },
                        headline = {
                            Text(
                                text = stringResource(R.string.no_deliveries_yet),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                        },
                        supporting = {
                            Text(
                                text = stringResource(R.string.no_deliveries_yet_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    )
                }
            } else {
                itemsIndexed(
                    items = uiState.logs,
                    key = { _, log -> "log_${log.id}" }
                ) { index, log ->
                    DeliveryLogItem(
                        log = log,
                        position = ListItemPosition.from(index, uiState.logs.size)
                    )
                }
            }
        }
    }

    if (showTopBar) {
        VittifyScreenScaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                VittifyTopAppBar(
                    mode = VittifyTopBarMode.Standard(
                        title = stringResource(R.string.webhooks),
                        showBackButton = true,
                        onBackClick = onNavigateBack
                    ),
                    scrollBehavior = scrollBehavior
                )
            }
        ) { contentPadding ->
            bodyList(contentPadding)
        }
    } else {
        bodyList(PaddingValues())
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WebhookProfileRow(
    profile: WebhookProfileEntity,
    position: ListItemPosition,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    var showMenu by remember { mutableStateOf(false) }

    VittifyListItem(
        position = position,
        isHighlighted = profile.enabled,
        onClick = onClick,
        leading = {
            VittifyCategoryBadge(
                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Webhook),
                tone = VittifyBadgeTone.PURPLE
            )
        },
        headline = {
            Text(
                text = profile.name.ifBlank { stringResource(R.string.untitled_webhook) },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        supporting = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
                Text(
                    text = profile.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (profile.dataTypes.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.micro),
                        verticalArrangement = Arrangement.spacedBy(spacing.micro),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        profile.dataTypes.forEach { dataType ->
                            val localizedType = when (dataType.uppercase()) {
                                "SUMMARY" -> stringResource(R.string.datatype_summary)
                                "TRANSACTIONS" -> stringResource(R.string.datatype_transactions)
                                "BUDGETS" -> stringResource(R.string.datatype_budgets)
                                "ACCOUNTS" -> stringResource(R.string.datatype_accounts)
                                "SUBSCRIPTIONS" -> stringResource(R.string.datatype_subscriptions)
                                else -> dataType.lowercase()
                            }
                            VittifyChip(
                                label = localizedType,
                                variant = VittifyChipVariant.StatusTag,
                                compact = true,
                                onClick = onClick
                            )
                        }
                    }
                }

                profile.lastError?.let { err ->
                    Text(
                        text = stringResource(R.string.latest_error_format, err),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        trailing = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.micro)
            ) {
                Box {
                    VittifyIconButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.more_options_desc),
                        onClick = { showMenu = true },
                        compactWidth = true,
                        iconSizeOverride = sizes.iconMd
                    )
                    VittifyDropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        VittifyDropdownMenuItem(
                            text = stringResource(R.string.edit_webhook),
                            leadingIcon = Icons.Rounded.Edit,
                            position = ListItemPosition.Top,
                            onClick = {
                                showMenu = false
                                onEdit()
                            }
                        )
                        VittifyDropdownMenuItem(
                            text = stringResource(R.string.delete),
                            leadingIcon = Icons.Rounded.Delete,
                            position = ListItemPosition.Bottom,
                            isDestructive = true,
                            onClick = {
                                showMenu = false
                                onDelete()
                            }
                        )
                    }
                }
                VittifySwitch(
                    checked = profile.enabled,
                    onCheckedChange = onToggle
                )
            }
        }
    )
}

@Composable
private fun DeliveryLogItem(
    log: WebhookLogEntity,
    position: ListItemPosition
) {
    val semanticColors = VittifyTheme.colors
    val isSuccess = log.status == WebhookLogStatus.SUCCESS
    val statusColor = if (isSuccess) semanticColors.income else semanticColors.expense

    VittifyListItem(
        position = position,
        leading = {
            VittifyCategoryBadge(
                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.History),
                tone = if (isSuccess) VittifyBadgeTone.GREEN else VittifyBadgeTone.RED
            )
        },
        headline = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VittifyTheme.spacing.tight)
            ) {
                Text(
                    text = log.profileName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = log.status.name,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = statusColor
                )
            }
        },
        supporting = {
            Column(verticalArrangement = Arrangement.spacedBy(VittifyTheme.spacing.micro)) {
                Text(
                    text = "${log.syncReason.name.lowercase()} • ${log.message}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = log.createdAt.format(LogTimeFormatter),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}
