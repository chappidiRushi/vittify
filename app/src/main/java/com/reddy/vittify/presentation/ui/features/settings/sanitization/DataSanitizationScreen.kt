package com.reddy.vittify.presentation.ui.features.settings.sanitization

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import kotlin.math.roundToInt
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.model.DataHealthAudit
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLoadingIndicator
import com.reddy.vittify.presentation.ui.components.feedback.VittifySnackbarHost
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataSanitizationScreen(
    onNavigateBack: () -> Unit,
    onNavigateToAccountAudit: (String, String, String?) -> Unit = { _, _, _ -> },
    initialTabName: String? = null,
    viewModel: DataSanitizationViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptic = rememberAppHapticFeedback()
    val listState = rememberLazyListState()
    val spacing = VittifyTheme.spacing
    val motion = VittifyTheme.motion

    LaunchedEffect(initialTabName) {
        when (initialTabName?.lowercase()) {
            "archived" -> viewModel.selectTab(SanitizationTab.ARCHIVED)
            "accounts" -> viewModel.selectTab(SanitizationTab.ACCOUNTS)
            "ownership" -> viewModel.selectTab(SanitizationTab.OWNERSHIP)
            "transactions" -> viewModel.selectTab(SanitizationTab.TRANSACTIONS)
            "system" -> viewModel.selectTab(SanitizationTab.SYSTEM)
        }
    }

    LaunchedEffect(uiState.userMessage) {
        uiState.userMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    var confirmDialogAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var confirmDialogTitle by remember { mutableStateOf("") }
    var confirmDialogDesc by remember { mutableStateOf("") }
    var confirmDialogDanger by remember { mutableStateOf(false) }

    var accountToEdit by remember { mutableStateOf<AccountBalanceEntity?>(null) }
    var showAutoDeleteSheet by remember { mutableStateOf(false) }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    VittifyScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = stringResource(R.string.data_sanitization_title),
                    showBackButton = true,
                    onBackClick = onNavigateBack,
                    actions = {
                        val rotationAnim by animateFloatAsState(
                            targetValue = if (uiState.isScanning && !motion.reducedMotion) 360f else 0f,
                            animationSpec = if (uiState.isScanning && !motion.reducedMotion) {
                                infiniteRepeatable(
                                    animation = tween(1000, easing = LinearEasing),
                                    repeatMode = RepeatMode.Restart
                                )
                            } else {
                                tween(200)
                            },
                            label = "scan_spin"
                        )
                        VittifyIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.refresh),
                            variant = VittifyIconButtonVariant.Tonal,
                            onClick = {
                                haptic.click()
                                viewModel.runFullAudit()
                            },
                            modifier = Modifier.graphicsLayer { rotationZ = rotationAnim }
                        )
                    }
                ),
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = { VittifySnackbarHost(hostState = snackbarHostState) }
    ) { paddingValues ->
        if (uiState.isLoading && !uiState.isScanning && uiState.healthAudit.totalRecordsScanned == 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                VittifyLoadingIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(
                    top = paddingValues.calculateTopPadding() + spacing.compact,
                    bottom = paddingValues.calculateBottomPadding() + spacing.hero,
                    start = spacing.standard,
                    end = spacing.standard
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.standard)
            ) {
                item(key = "hero_score") {
                    HealthScoreHeroPlatter(
                        audit = uiState.healthAudit,
                        isScanning = uiState.isScanning,
                        onQuickSanitize = {
                            haptic.click()
                            viewModel.quickSanitizeAll()
                        }
                    )
                }

                item(key = "tabs_row") {
                    SanitizationTabBar(
                        activeTab = uiState.activeTab,
                        audit = uiState.healthAudit,
                        onTabSelected = { tab ->
                            haptic.selection()
                            viewModel.selectTab(tab)
                        }
                    )
                }

                when (uiState.activeTab) {
                    SanitizationTab.OVERVIEW -> {
                        overviewTabContent(
                            audit = uiState.healthAudit,
                            onSelectTab = { tab ->
                                haptic.selection()
                                viewModel.selectTab(tab)
                            }
                        )
                    }

                    SanitizationTab.OWNERSHIP -> {
                        ownershipTabContent(
                            issue = uiState.healthAudit.ownership,
                            myDeviceId = uiState.myDeviceId,
                            expandedSectionId = uiState.expandedSectionId,
                            onToggleSection = viewModel::toggleSection,
                            onClaimAll = {
                                haptic.click()
                                viewModel.claimAllUnassigned()
                            },
                            onClaimAccount = { accId ->
                                haptic.click()
                                viewModel.claimAccount(accId)
                            },
                            onClaimCard = { cardId ->
                                haptic.click()
                                viewModel.claimCard(cardId)
                            },
                            onAlignOwners = {
                                haptic.click()
                                viewModel.alignOwnersWithAccounts()
                            },
                            onReassignForeign = { fromId, toId ->
                                haptic.click()
                                viewModel.reassignForeignRecords(fromId, toId)
                            }
                        )
                    }

                    SanitizationTab.ACCOUNTS -> {
                        accountsTabContent(
                            issue = uiState.healthAudit.accounts,
                            expandedSectionId = uiState.expandedSectionId,
                            onToggleSection = viewModel::toggleSection,
                            onUnhideAll = {
                                haptic.click()
                                viewModel.unhideAllAccounts()
                            },
                            onUnhideSingle = { bank, last4 ->
                                haptic.click()
                                viewModel.unhideAccount(bank, last4)
                            },
                            onFixAllBalances = {
                                haptic.click()
                                viewModel.fixAllAccountDiscrepancies()
                            },
                            onFixBalance = { accId, expected ->
                                haptic.click()
                                viewModel.fixAccountDiscrepancy(accId, expected)
                            },
                            onAuditAccount = onNavigateToAccountAudit,
                            onEditAccount = { accountToEdit = it },
                            onDeleteAccount = { acc ->
                                confirmDialogTitle = "Delete Account"
                                confirmDialogDesc = "Are you sure you want to delete ${acc.bankName} (••• ${acc.accountLast4})? This cannot be undone."
                                confirmDialogDanger = true
                                confirmDialogAction = { viewModel.deleteAccount(acc) }
                            },
                            onDeleteCard = { cardId ->
                                confirmDialogTitle = "Delete Card"
                                confirmDialogDesc = "Are you sure you want to delete this orphaned card? This cannot be undone."
                                confirmDialogDanger = true
                                confirmDialogAction = { viewModel.deleteCard(cardId) }
                            }
                        )
                    }

                    SanitizationTab.TRANSACTIONS -> {
                        transactionsTabContent(
                            issue = uiState.healthAudit.transactions,
                            expandedSectionId = uiState.expandedSectionId,
                            onToggleSection = viewModel::toggleSection,
                            onDeduplicateAll = {
                                haptic.click()
                                viewModel.autoDeduplicateTransactions()
                            },
                            onDeleteSingleTransaction = { id ->
                                haptic.click()
                                viewModel.deleteTransaction(id)
                            },
                            onMarkDuplicateDismissed = { id ->
                                haptic.click()
                                viewModel.markDuplicateDismissed(id)
                            },
                            onMarkDuplicateGroupDismissed = { group ->
                                haptic.click()
                                viewModel.markDuplicateGroupDismissed(group)
                            },
                            onDeleteCorrupted = {
                                haptic.click()
                                viewModel.deleteCorruptedTransactions()
                            },
                            onUnlinkAllOrphaned = {
                                haptic.click()
                                viewModel.unlinkOrphanedTransactions()
                            },
                            onUnlinkSingleTransaction = { id ->
                                haptic.click()
                                viewModel.unlinkSingleTransaction(id)
                            },
                            onDeleteOrphanedTransactions = {
                                confirmDialogTitle = "Delete All Orphaned Transactions"
                                confirmDialogDesc = "Are you sure you want to permanently delete all ${uiState.healthAudit.transactions.orphanedTransactions.size} orphaned transactions? This cannot be undone."
                                confirmDialogDanger = true
                                confirmDialogAction = { viewModel.deleteOrphanedTransactions() }
                            },
                            onAutoResolveUnknownMerchants = {
                                haptic.click()
                                viewModel.autoResolveUnknownMerchants()
                            },
                            onUpdateMerchantName = { id, name ->
                                haptic.click()
                                viewModel.updateMerchantName(id, name)
                            }
                        )
                    }

                    SanitizationTab.ARCHIVED -> {
                        archivedTabContent(
                            uiState = uiState,
                            onSearchQueryChanged = viewModel::onArchivedSearchQueryChanged,
                            onToggleSelectionMode = {
                                haptic.click()
                                viewModel.toggleArchivedSelectionMode()
                            },
                            onToggleSelect = { id ->
                                haptic.selection()
                                viewModel.toggleSelectArchivedTransaction(id)
                            },
                            onSelectAll = {
                                haptic.click()
                                viewModel.selectAllArchived()
                            },
                            onRestoreSelected = {
                                haptic.click()
                                viewModel.restoreSelectedArchivedTransactions()
                            },
                            onRestoreSingle = {
                                haptic.click()
                                viewModel.restoreSingleArchivedTransaction(it)
                            },
                            onDeleteSelected = {
                                confirmDialogTitle = "Permanently Delete Selected"
                                confirmDialogDesc = "Are you sure you want to permanently delete ${uiState.archivedSelectedIds.size} transactions? This cannot be undone."
                                confirmDialogDanger = true
                                confirmDialogAction = { viewModel.permanentlyDeleteSelectedArchived() }
                            },
                            onDeleteSingle = { tx ->
                                confirmDialogTitle = "Permanently Delete"
                                confirmDialogDesc = "Permanently delete ${tx.merchantName} (${CurrencyFormatter.formatCurrency(tx.amount, tx.currency)})?"
                                confirmDialogDanger = true
                                confirmDialogAction = { viewModel.permanentlyDeleteSingleArchived(tx) }
                            },
                            onEmptyArchive = {
                                confirmDialogTitle = "Empty Archive Trash"
                                confirmDialogDesc = "Are you sure you want to permanently delete all ${uiState.allArchivedTransactions.size} archived transactions? This action is irreversible."
                                confirmDialogDanger = true
                                confirmDialogAction = { viewModel.emptyArchivedTrash() }
                            },
                            onConfigureAutoDelete = { showAutoDeleteSheet = true }
                        )
                    }

                    SanitizationTab.SYSTEM -> {
                        systemTabContent(
                            issue = uiState.healthAudit.system,
                            onPurgeSample = {
                                confirmDialogTitle = "Remove All Sample Data"
                                confirmDialogDesc = "This will permanently remove all generated demo transactions, sample accounts, cards, and budgets."
                                confirmDialogDanger = true
                                confirmDialogAction = { viewModel.purgeSampleData() }
                            },
                            onPurgeSms = {
                                confirmDialogTitle = "Purge Unrecognized SMS"
                                confirmDialogDesc = "Clear all ${uiState.healthAudit.system.unrecognizedSmsCount} unparsed SMS records?"
                                confirmDialogDanger = false
                                confirmDialogAction = { viewModel.purgeUnrecognizedSms() }
                            },
                            onPurgeTrash = {
                                confirmDialogTitle = "Empty Trash"
                                confirmDialogDesc = "Permanently delete all soft-deleted archived transactions?"
                                confirmDialogDanger = true
                                confirmDialogAction = { viewModel.purgeTrashTransactions() }
                            }
                        )
                    }
                }
            }
        }
    }

    if (confirmDialogAction != null) {
        VittifyDialog(
            title = confirmDialogTitle,
            message = confirmDialogDesc,
            tone = if (confirmDialogDanger) VittifyDialogTone.Destructive else VittifyDialogTone.Info,
            icon = if (confirmDialogDanger) Icons.Rounded.DeleteForever else Icons.Rounded.CleaningServices,
            confirmLabel = if (confirmDialogDanger) stringResource(R.string.delete) else "Confirm",
            dismissLabel = stringResource(R.string.cancel),
            onDismiss = { confirmDialogAction = null },
            onConfirm = {
                val action = confirmDialogAction
                confirmDialogAction = null
                action?.invoke()
            }
        )
    }

    accountToEdit?.let { account ->
        EditAccountQuickSheet(
            account = account,
            onDismiss = { accountToEdit = null },
            onSave = { updated ->
                viewModel.updateAccount(updated)
                accountToEdit = null
            }
        )
    }

    if (showAutoDeleteSheet) {
        AutoDeleteConfigSheet(
            enabled = uiState.autoDeleteArchivedEnabled,
            currentDays = uiState.autoDeleteArchivedDays,
            onDismiss = { showAutoDeleteSheet = false },
            onSave = { enabled, days ->
                viewModel.updateAutoDeleteSettings(enabled, days)
                showAutoDeleteSheet = false
            }
        )
    }
}

@Composable
private fun HealthScoreHeroPlatter(
    audit: DataHealthAudit,
    isScanning: Boolean,
    onQuickSanitize: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val semanticColors = VittifyTheme.colors

    val animatedScore by animateFloatAsState(
        targetValue = audit.healthScore.toFloat(),
        animationSpec = motion.bouncyFloatSpec,
        label = "health_score"
    )
    val animatedScoreInt = animatedScore.roundToInt()

    val (scoreColor, statusText, statusIcon) = when {
        audit.healthScore >= 90 -> Triple(
            semanticColors.income,
            stringResource(R.string.health_status_clean),
            Icons.Rounded.CheckCircle
        )
        audit.healthScore >= 70 -> Triple(
            semanticColors.warning,
            stringResource(R.string.health_status_good),
            Icons.Rounded.WarningAmber
        )
        else -> Triple(
            MaterialTheme.colorScheme.error,
            stringResource(R.string.health_status_warning),
            Icons.Rounded.ErrorOutline
        )
    }

    VittifyPlatter(
        modifier = Modifier.fillMaxWidth(),
        shape = shapes.hero,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.standard)
            ) {
                Box(
                    modifier = Modifier
                        .size(sizes.avatarMd)
                        .clip(CircleShape)
                        .background(scoreColor.copy(alpha = VittifyTheme.alpha.badgeContainer)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$animatedScoreInt%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = scoreColor
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.micro)
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = null,
                            tint = scoreColor,
                            modifier = Modifier.size(sizes.iconXs)
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = scoreColor
                        )
                    }
                    Text(
                        text = if (isScanning) {
                            "Scanning your financial records..."
                        } else {
                            "${audit.totalIssuesFound} issue(s) detected across ${audit.totalRecordsScanned} records"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                StatChipItem(
                    label = "Ownership",
                    count = audit.ownership.totalIssuesCount,
                    modifier = Modifier.weight(1f)
                )
                StatChipItem(
                    label = "Accounts",
                    count = audit.accounts.totalIssuesCount,
                    modifier = Modifier.weight(1f)
                )
                StatChipItem(
                    label = "Duplicates",
                    count = audit.transactions.totalDuplicateTxnCount,
                    modifier = Modifier.weight(1f)
                )
            }

            if (audit.totalIssuesFound > 0) {
                VittifyButton(
                    text = stringResource(R.string.quick_sanitize_action),
                    variant = VittifyButtonVariant.Primary,
                    size = VittifyButtonSize.Large,
                    leadingIcon = Icons.Rounded.AutoFixHigh,
                    onClick = onQuickSanitize,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun StatChipItem(
    label: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    val isHealthy = count == 0
    VittifyChip(
        label = "$label: ${if (isHealthy) "Clean" else count.toString()}",
        selected = !isHealthy,
        variant = VittifyChipVariant.StatusTag,
        accentColor = if (isHealthy) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        compact = true,
        modifier = modifier
    )
}

@Composable
private fun SanitizationTabBar(
    activeTab: SanitizationTab,
    audit: DataHealthAudit,
    onTabSelected: (SanitizationTab) -> Unit
) {
    val spacing = VittifyTheme.spacing
    val listState = rememberLazyListState()

    LaunchedEffect(activeTab) {
        listState.animateScrollToItem(activeTab.ordinal)
    }

    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
    ) {
        items(SanitizationTab.entries, key = { it.name }) { tab ->
            val badgeCount = when (tab) {
                SanitizationTab.OVERVIEW -> audit.totalIssuesFound
                SanitizationTab.OWNERSHIP -> audit.ownership.totalIssuesCount
                SanitizationTab.ACCOUNTS -> audit.accounts.totalIssuesCount
                SanitizationTab.TRANSACTIONS -> audit.transactions.totalIssuesCount
                SanitizationTab.ARCHIVED -> audit.system.archivedTransactionsCount
                SanitizationTab.SYSTEM -> audit.system.totalIssuesCount
            }
            val label = if (badgeCount > 0 && tab != SanitizationTab.OVERVIEW) {
                "${tab.title} (${if (badgeCount > 99) "99+" else badgeCount})"
            } else {
                tab.title
            }
            VittifyChip(
                label = label,
                selected = activeTab == tab,
                variant = VittifyChipVariant.Filter,
                onClick = { onTabSelected(tab) }
            )
        }
    }
}
