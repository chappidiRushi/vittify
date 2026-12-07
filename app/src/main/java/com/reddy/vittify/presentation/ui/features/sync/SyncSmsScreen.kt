package com.reddy.vittify.presentation.ui.features.sync

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.components.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyCheckbox
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLinearProgress
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLoadingIndicator
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyMoneyText
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncSmsScreen(
    onNavigateBack: () -> Unit,
    viewModel: SyncSmsViewModel = hiltViewModel(),
    @Suppress("UNUSED_PARAMETER") blurEffects: Boolean = false
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        viewModel.onPermissionResult(isGranted)
    }

    VittifyScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        scrollBehavior = scrollBehavior,
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = stringResource(R.string.sync_sms_title),
                    showBackButton = true,
                    onBackClick = {
                        if (uiState.isEditingSelection) {
                            viewModel.toggleEditMode(false)
                        } else {
                            onNavigateBack()
                        }
                    },
                    actions = {
                        if (uiState.isEditingSelection) {
                            TextButton(onClick = { viewModel.toggleEditMode(false) }) {
                                Text(
                                    text = stringResource(R.string.done),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                !uiState.hasPermission -> {
                    SyncSmsStatusPlatter(
                        icon = Icons.AutoMirrored.Rounded.Message,
                        badgeTone = VittifyBadgeTone.BLUE,
                        title = stringResource(R.string.permission_sms_title),
                        subtitle = stringResource(R.string.grant_sms_permission_desc)
                    ) {
                        VittifyButton(
                            text = stringResource(R.string.grant_permission),
                            variant = VittifyButtonVariant.Primary,
                            size = VittifyButtonSize.Large,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { permissionLauncher.launch(Manifest.permission.READ_SMS) }
                        )
                    }
                }

                uiState.isScanning -> {
                    ScanningProgressView(
                        scannedCount = uiState.scannedSmsCount,
                        totalCount = uiState.totalSmsCount,
                        onCancelClick = viewModel::cancelScan
                    )
                }

                uiState.isImporting -> {
                    ImportingProgressView(
                        progress = uiState.importProgress,
                        total = uiState.selectedCount
                    )
                }

                uiState.importCompleted -> {
                    SyncSmsStatusPlatter(
                        icon = Icons.Rounded.Check,
                        badgeTone = VittifyBadgeTone.GREEN,
                        title = stringResource(R.string.import_success_format, uiState.importedCount)
                    ) {
                        VittifyButton(
                            text = stringResource(R.string.done),
                            variant = VittifyButtonVariant.Primary,
                            size = VittifyButtonSize.Large,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onNavigateBack
                        )
                    }
                }

                uiState.scanCompleted -> {
                    AnimatedContent(
                        targetState = uiState.isEditingSelection,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "SyncSmsViewMode"
                    ) { isEditing ->
                        if (isEditing) {
                            MessageSelectionListView(
                                uiState = uiState,
                                onToggleItem = viewModel::toggleItemSelection,
                                onToggleMonth = viewModel::toggleMonthSelection,
                                onSelectAll = viewModel::selectAll,
                                onUnselectAll = viewModel::unselectAll,
                                onSelectBetween = viewModel::selectBetweenTwoSelected,
                                onDone = { viewModel.toggleEditMode(false) },
                                onImport = viewModel::importSelectedMessages
                            )
                        } else {
                            ScanSummaryView(
                                uiState = uiState,
                                onEditClick = { viewModel.toggleEditMode(true) },
                                onCloseClick = onNavigateBack,
                                onImportClick = viewModel::importSelectedMessages,
                                onScanAgainClick = viewModel::resetToReady
                            )
                        }
                    }
                }

                else -> {
                    ReadyToScanView(
                        forceResync = uiState.forceResync,
                        onToggleForceResync = viewModel::toggleForceResync,
                        onScanClick = {
                            if (!uiState.hasPermission) {
                                permissionLauncher.launch(Manifest.permission.READ_SMS)
                            } else {
                                viewModel.startScan()
                            }
                        }
                    )
                }
            }
        }
    }

    uiState.unmappedBankPrompt?.let { prompt ->
        val accountSuffix = if (prompt.accountLast4.isNotBlank()) " (•••• ${prompt.accountLast4})" else ""
        VittifyDialog(
            title = "New Bank Account Found",
            message = "Transactions were discovered for ${prompt.bankName}$accountSuffix, which isn't in your accounts list yet. Would you like to create this account now?",
            tone = VittifyDialogTone.Info,
            icon = Icons.Rounded.Sync,
            confirmLabel = "Add Account",
            dismissLabel = "Not Now",
            onConfirm = viewModel::acceptAddUnmappedAccount,
            onDismiss = viewModel::dismissUnmappedAccountPrompt
        )
    }
}

@Composable
private fun SyncSmsStatusPlatter(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    badgeTone: VittifyBadgeTone = VittifyBadgeTone.BLUE,
    showLoadingIndicator: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(spacing.standard),
        contentAlignment = Alignment.Center
    ) {
        VittifyPlatter(
            modifier = Modifier.fillMaxWidth(),
            shape = shapes.hero,
            containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
            contentPadding = PaddingValues(spacing.section)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.standard)
            ) {
                if (showLoadingIndicator) {
                    VittifyLoadingIndicator(modifier = Modifier.size(sizes.avatarMd))
                } else if (icon != null) {
                    VittifyCategoryBadge(
                        iconSpec = VittifyIconSpec.Vector(icon),
                        tone = badgeTone,
                        badgeShape = VittifyBadgeShape.Squircle,
                        badgeSize = sizes.emptyIllustration - spacing.section,
                        iconSize = sizes.iconXl
                    )
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                content()
            }
        }
    }
}

@Composable
private fun ReadyToScanView(
    forceResync: Boolean,
    onToggleForceResync: () -> Unit,
    onScanClick: () -> Unit
) {
    val spacing = VittifyTheme.spacing

    SyncSmsStatusPlatter(
        icon = Icons.Rounded.Sync,
        badgeTone = VittifyBadgeTone.BLUE,
        title = stringResource(R.string.ready_to_scan_title),
        subtitle = stringResource(R.string.ready_to_scan_desc)
    ) {
        VittifyChip(
            label = stringResource(R.string.full_resync_chip),
            variant = VittifyChipVariant.Filter,
            selected = forceResync,
            leadingIcon = if (forceResync) Icons.Rounded.Check else null,
            onClick = onToggleForceResync
        )

        if (forceResync) {
            Text(
                text = stringResource(R.string.full_resync_chip_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(spacing.micro))

        VittifyButton(
            text = stringResource(
                if (forceResync) R.string.start_full_resync else R.string.scan_sms_button
            ),
            variant = VittifyButtonVariant.Primary,
            size = VittifyButtonSize.Large,
            leadingIcon = Icons.Rounded.Sync,
            modifier = Modifier.fillMaxWidth(),
            onClick = onScanClick
        )
    }
}

@Composable
private fun ScanningProgressView(
    scannedCount: Int,
    totalCount: Int,
    onCancelClick: () -> Unit
) {
    val sizes = VittifyTheme.sizes

    SyncSmsStatusPlatter(
        showLoadingIndicator = true,
        title = stringResource(R.string.scanning_sms_messages_title)
    ) {
        val progress = if (totalCount > 0) {
            (scannedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
        } else {
            null
        }
        VittifyLinearProgress(
            progress = progress,
            modifier = Modifier
                .fillMaxWidth()
                .height(sizes.progressTrackHeight)
        )

        Text(
            text = if (totalCount > 0) {
                stringResource(R.string.scanning_sms_messages_progress, scannedCount, totalCount)
            } else {
                stringResource(R.string.starting_scan)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        VittifyButton(
            text = stringResource(R.string.cancel_scan),
            variant = VittifyButtonVariant.Destructive,
            size = VittifyButtonSize.Medium,
            leadingIcon = Icons.Rounded.Cancel,
            modifier = Modifier.fillMaxWidth(),
            onClick = onCancelClick
        )
    }
}

@Composable
private fun ImportingProgressView(
    progress: Int,
    total: Int
) {
    val sizes = VittifyTheme.sizes

    SyncSmsStatusPlatter(
        showLoadingIndicator = true,
        title = stringResource(R.string.importing_transactions)
    ) {
        if (total > 0) {
            val ratio = (progress.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            VittifyLinearProgress(
                progress = ratio,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(sizes.progressTrackHeight)
            )
            Text(
                text = stringResource(R.string.import_progress_format, progress, total),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ScanSummaryView(
    uiState: SyncSmsUiState,
    onEditClick: () -> Unit,
    onCloseClick: () -> Unit,
    onImportClick: () -> Unit,
    onScanAgainClick: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val hasMessages = uiState.totalDiscoveredCount > 0

    SyncSmsStatusPlatter(
        icon = if (hasMessages) Icons.Rounded.Check else Icons.Rounded.Inbox,
        badgeTone = if (hasMessages) VittifyBadgeTone.GREEN else VittifyBadgeTone.NEUTRAL,
        title = if (hasMessages) {
            when {
                uiState.selectedCount == uiState.totalDiscoveredCount && uiState.totalDiscoveredCount == 1 ->
                    stringResource(R.string.new_message_found_format)
                uiState.selectedCount == uiState.totalDiscoveredCount ->
                    stringResource(R.string.new_messages_found_format, uiState.totalDiscoveredCount)
                else ->
                    stringResource(
                        R.string.selected_messages_format,
                        uiState.selectedCount,
                        uiState.totalDiscoveredCount
                    )
            }
        } else {
            stringResource(R.string.no_new_messages_found)
        },
        subtitle = if (hasMessages) {
            stringResource(R.string.scan_completed_desc)
        } else {
            stringResource(R.string.no_new_messages_desc)
        }
    ) {
        if (!hasMessages) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                VittifyButton(
                    text = stringResource(R.string.scan_again),
                    variant = VittifyButtonVariant.Outlined,
                    size = VittifyButtonSize.Medium,
                    modifier = Modifier.weight(1f),
                    onClick = onScanAgainClick
                )
                VittifyButton(
                    text = stringResource(R.string.close),
                    variant = VittifyButtonVariant.Primary,
                    size = VittifyButtonSize.Medium,
                    modifier = Modifier.weight(1f),
                    onClick = onCloseClick
                )
            }
        } else {
            VittifyIconButton(
                icon = Icons.Rounded.Edit,
                contentDescription = stringResource(R.string.edit_selection_cd),
                variant = VittifyIconButtonVariant.Tonal,
                onClick = onEditClick
            )

            VittifyHorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                VittifyButton(
                    text = stringResource(R.string.close),
                    variant = VittifyButtonVariant.Outlined,
                    size = VittifyButtonSize.Medium,
                    modifier = Modifier.weight(1f),
                    onClick = onCloseClick
                )
                VittifyButton(
                    text = stringResource(R.string.import_selected_count, uiState.selectedCount),
                    variant = VittifyButtonVariant.Primary,
                    size = VittifyButtonSize.Medium,
                    state = if (uiState.selectedCount > 0) VittifyButtonState.Default else VittifyButtonState.Disabled,
                    modifier = Modifier.weight(1.3f),
                    onClick = onImportClick
                )
            }

            TextButton(onClick = onScanAgainClick) {
                Text(
                    text = stringResource(R.string.scan_again),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageSelectionListView(
    uiState: SyncSmsUiState,
    onToggleItem: (String) -> Unit,
    onToggleMonth: (List<String>) -> Unit,
    onSelectAll: () -> Unit,
    onUnselectAll: () -> Unit,
    onSelectBetween: () -> Unit,
    onDone: () -> Unit,
    onImport: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = spacing.standard, vertical = spacing.tight),
            horizontalArrangement = Arrangement.spacedBy(spacing.tight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VittifyChip(
                label = stringResource(R.string.select_all),
                variant = VittifyChipVariant.Filter,
                selected = uiState.selectedCount == uiState.totalDiscoveredCount && uiState.totalDiscoveredCount > 0,
                onClick = onSelectAll
            )
            VittifyChip(
                label = stringResource(R.string.deselect_all),
                variant = VittifyChipVariant.Filter,
                selected = uiState.selectedCount == 0,
                onClick = onUnselectAll
            )
            if (uiState.canSelectBetween) {
                VittifyChip(
                    label = stringResource(R.string.select_between_count, uiState.selectBetweenCount),
                    variant = VittifyChipVariant.Action,
                    leadingIcon = Icons.Rounded.SwapHoriz,
                    onClick = onSelectBetween
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                top = spacing.micro,
                bottom = sizes.bottomBarHeight
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)
        ) {
            uiState.monthGroups.forEach { group ->
                stickyHeader(key = "header_${group.monthLabel}", contentType = "month_header") {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = spacing.micro)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shapes.input)
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .clickable { onToggleMonth(group.itemIds) }
                                .padding(horizontal = spacing.compact, vertical = spacing.tight),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                            ) {
                                Spacer(
                                    modifier = Modifier
                                        .height(sizes.iconSm)
                                        .width(spacing.micro)
                                        .background(MaterialTheme.colorScheme.tertiary, shapes.pill)
                                )
                                Text(
                                    text = group.monthLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                VittifyChip(
                                    label = "${group.selectedCount}/${group.totalCount}",
                                    variant = VittifyChipVariant.StatusTag,
                                    compact = true
                                )
                            }

                            VittifyCheckbox(
                                checked = group.allSelected,
                                indeterminate = group.partiallySelected,
                                onCheckedChange = { onToggleMonth(group.itemIds) }
                            )
                        }
                    }
                }

                itemsIndexed(
                    items = group.items,
                    key = { _, item -> item.id },
                    contentType = { _, _ -> "sms_item" }
                ) { index, item ->
                    MessageSelectionRow(
                        item = item,
                        position = ListItemPosition.from(index, group.items.size),
                        onToggle = { onToggleItem(item.id) }
                    )
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = spacing.standard, vertical = spacing.compact),
                horizontalArrangement = Arrangement.spacedBy(spacing.compact),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VittifyButton(
                    text = stringResource(R.string.done),
                    variant = VittifyButtonVariant.Outlined,
                    size = VittifyButtonSize.Medium,
                    modifier = Modifier.weight(1f),
                    onClick = onDone
                )
                VittifyButton(
                    text = stringResource(R.string.import_selected_count, uiState.selectedCount),
                    variant = VittifyButtonVariant.Primary,
                    size = VittifyButtonSize.Medium,
                    state = if (uiState.selectedCount > 0) VittifyButtonState.Default else VittifyButtonState.Disabled,
                    modifier = Modifier.weight(1.3f),
                    onClick = onImport
                )
            }
        }
    }
}

@Composable
private fun MessageSelectionRow(
    item: SyncMessageRowUiModel,
    position: ListItemPosition,
    onToggle: () -> Unit
) {
    val sizes = VittifyTheme.sizes
    val spacing = VittifyTheme.spacing

    val leadingIcon = when {
        item.isTransfer -> Icons.Rounded.SwapHoriz
        item.isIncome -> Icons.AutoMirrored.Rounded.TrendingUp
        else -> Icons.AutoMirrored.Rounded.TrendingDown
    }

    VittifyListItem(
        position = position,
        isHighlighted = item.isSelected,
        onClick = onToggle,
        leading = {
            VittifyCategoryBadge(
                iconSpec = VittifyIconSpec.Vector(leadingIcon),
                tone = item.badgeTone,
                badgeShape = VittifyBadgeShape.Squircle,
                badgeSize = sizes.avatarSm,
                iconSize = sizes.iconMd
            )
        },
        headline = {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        supporting = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.hairline)) {
                val metaText = if (!item.accountLast4.isNullOrBlank()) {
                    "${item.formattedTime} • A/C ${item.accountLast4}"
                } else {
                    item.formattedTime
                }
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.smsPreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = VittifyTheme.alpha.mutedText),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        trailing = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.micro)
            ) {
                VittifyMoneyText(
                    money = item.money,
                    showDirection = true,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                VittifyCheckbox(
                    checked = item.isSelected,
                    onCheckedChange = { onToggle() }
                )
            }
        }
    )
}
