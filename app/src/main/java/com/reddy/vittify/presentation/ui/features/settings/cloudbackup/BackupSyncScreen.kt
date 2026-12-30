package com.reddy.vittify.presentation.ui.features.settings.cloudbackup

import android.app.Activity
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.reddy.vittify.R
import com.reddy.vittify.data.cloud.BackupSchedule
import com.reddy.vittify.data.cloud.CloudFileInfo
import com.reddy.vittify.data.cloud.CloudProviderType
import com.reddy.vittify.data.cloud.DeviceSyncSchedule
import com.reddy.vittify.data.cloud.SyncStatus
import com.reddy.vittify.presentation.navigation.SettingsDeepLink
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLinearProgress
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLoadingIndicator
import com.reddy.vittify.presentation.ui.components.feedback.VittifySnackbarHost
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceSwitch
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionOption
import com.reddy.vittify.presentation.ui.theme.settingOptionHighlight
import com.reddy.vittify.presentation.ui.features.settings.components.BackupExportOptionsDialog
import com.reddy.vittify.presentation.ui.features.settings.dataprivacy.DataPrivacyViewModel
import com.reddy.vittify.presentation.ui.features.settings.dataprivacy.PdfImportSheet
import com.reddy.vittify.presentation.ui.features.settings.dataprivacy.PdfProcessingDialog
import com.reddy.vittify.presentation.ui.features.settings.pdfreport.PdfReportViewModel
import com.reddy.vittify.presentation.ui.features.settings.statementsreports.ExportReportTab
import com.reddy.vittify.presentation.ui.icons.Bag
import com.reddy.vittify.presentation.ui.icons.DirectboxReceive
import com.reddy.vittify.presentation.ui.icons.DirectboxSend
import com.reddy.vittify.presentation.ui.icons.Folder2
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SNAPSHOT_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BackupSyncScreen(
    onNavigateBack: () -> Unit,
    targetOptionId: String? = null,
    initialTab: Int = 0,
    onNavigateToAccounts: () -> Unit = {},
    onNavigateToImportWizard: () -> Unit = {},
    onRestoreSuccess: () -> Unit = {},
    viewModel: BackupSyncViewModel = hiltViewModel(),
    dataPrivacyViewModel: DataPrivacyViewModel = hiltViewModel(),
    pdfReportViewModel: PdfReportViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val dataPrivacyUiState by dataPrivacyViewModel.uiState.collectAsStateWithLifecycle()
    val reportUiState by pdfReportViewModel.uiState.collectAsStateWithLifecycle()
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val bringIntoViewRequesters = remember {
        mapOf(
            "google-drive" to BringIntoViewRequester(),
            "webdav" to BringIntoViewRequester(),
            "auto-backup-schedule" to BringIntoViewRequester(),
            "backup-passphrase" to BringIntoViewRequester()
        )
    }
    var highlightedOptionId by remember { mutableStateOf<String?>(null) }

    var webDavUrl by remember(uiState.webDavConfig.url) { mutableStateOf(uiState.webDavConfig.url) }
    var webDavUser by remember(uiState.webDavConfig.username) { mutableStateOf(uiState.webDavConfig.username) }
    var webDavPass by remember(uiState.webDavConfig.passwordOrToken) { mutableStateOf(uiState.webDavConfig.passwordOrToken) }

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var showScheduleSheet by remember { mutableStateOf(false) }
    var showDeviceSyncScheduleSheet by remember { mutableStateOf(false) }
    var showRetentionSheet by remember { mutableStateOf(false) }
    var showE2eDialog by remember { mutableStateOf(false) }
    var e2ePassphraseInput by remember { mutableStateOf("") }
    var restorePassphraseInput by remember { mutableStateOf("") }
    var snapshotToDelete by remember { mutableStateOf<CloudFileInfo?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showGDriveDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showGDriveDeleteSyncedDataConfirmDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
        onResult = { uri ->
            if (uri != null) {
                dataPrivacyViewModel.saveBackupToFile(uri)
            } else {
                dataPrivacyViewModel.clearExportedFile()
            }
        }
    )

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri -> uri?.let { dataPrivacyViewModel.importBackup(it) } }
    )

    val pdfImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri -> uri?.let { dataPrivacyViewModel.analyzePdfStatement(it) } }
    )

    LaunchedEffect(dataPrivacyUiState.exportedBackupFile) {
        dataPrivacyUiState.exportedBackupFile?.let { file ->
            exportLauncher.launch(file.name)
        }
    }

    LaunchedEffect(dataPrivacyUiState.importExportMessage) {
        dataPrivacyUiState.importExportMessage?.let { message ->
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = if (dataPrivacyUiState.hasNewAccountsCreated) context.getString(R.string.review) else null,
                withDismissAction = true
            )
            if (result == SnackbarResult.ActionPerformed) {
                onNavigateToAccounts()
            }
            dataPrivacyViewModel.clearImportExportMessage()
            onRestoreSuccess()
        }
    }

    val gDriveSignInClient = remember(context) {
        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope("https://www.googleapis.com/auth/drive.appdata"))
            .build()
        GoogleSignIn.getClient(context, options)
    }

    val gDriveSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                viewModel.handleGoogleSignInResult(task.getResult(ApiException::class.java))
            } catch (e: ApiException) {
                Log.e("BackupSyncScreen", "Google Sign-In failed code=${e.statusCode}", e)
                scope.launch {
                    snackbarHostState.showSnackbar(context.getString(R.string.signin_failed_code_format, e.statusCode))
                }
            }
        }
    }

    val recoverableAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.handleGoogleSignInResult(GoogleSignIn.getLastSignedInAccount(context))
        }
        viewModel.clearRecoverableAuthIntent()
    }

    LaunchedEffect(uiState.recoverableAuthIntent) {
        uiState.recoverableAuthIntent?.let { recoverableAuthLauncher.launch(it) }
    }

    LaunchedEffect(targetOptionId) {
        targetOptionId?.let { rawId ->
            when (val id = SettingsDeepLink.normalizeOptionSlug("backup", rawId)) {
                "import-tab" -> {
                    selectedTab = 1
                }
                "import-backup" -> {
                    selectedTab = 1
                    importLauncher.launch("*/*")
                }
                "import-pdf" -> {
                    selectedTab = 1
                    pdfImportLauncher.launch("application/pdf")
                }
                "export-backup" -> {
                    selectedTab = 0
                    showExportDialog = true
                }
                "statements", "export-report", "pdf-report" -> {
                    selectedTab = 2
                }
                else -> {
                    selectedTab = 0
                    delay(300)
                    bringIntoViewRequesters[id]?.bringIntoView()
                    highlightedOptionId = id
                    delay(2500)
                    highlightedOptionId = null
                }
            }
        }
    }

    LaunchedEffect(reportUiState.errorMessage) {
        reportUiState.errorMessage?.takeIf { it.isNotBlank() }?.let { message ->
            snackbarHostState.showSnackbar(message)
            pdfReportViewModel.dismissError()
        }
    }

    LaunchedEffect(reportUiState.downloadResult?.id) {
        val result = reportUiState.downloadResult ?: return@LaunchedEffect
        try {
            val actionResult = snackbarHostState.showSnackbar(
                message = "Saved ${result.fileName} to Downloads",
                actionLabel = "Show in Files",
                duration = SnackbarDuration.Long
            )
            if (actionResult == SnackbarResult.ActionPerformed) {
                pdfReportViewModel.openDownloadsInFiles(result.contentUri)
            }
        } finally {
            pdfReportViewModel.clearDownloadResult(result.id)
        }
    }

    LaunchedEffect(uiState.syncStatus) {
        when (val status = uiState.syncStatus) {
            is SyncStatus.Success -> {
                snackbarHostState.showSnackbar(status.message)
                viewModel.dismissSyncStatus()
                onRestoreSuccess()
            }
            is SyncStatus.Error -> {
                snackbarHostState.showSnackbar(context.getString(R.string.error_format, status.message))
                viewModel.dismissSyncStatus()
            }
            else -> Unit
        }
    }

    val backupTabLabel = stringResource(R.string.backup_tab)
    val tabOptions = remember(backupTabLabel) {
        persistentListOf(
            VittifySwitcherOption(value = 0, label = backupTabLabel, icon = Icons.Rounded.Backup),
            VittifySwitcherOption(value = 1, label = "Import", icon = Icons.Rounded.Restore),
            VittifySwitcherOption(value = 2, label = "Statements", icon = Icons.Rounded.PictureAsPdf)
        )
    }

    VittifyScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = "Backup, Import & Reports",
                    showBackButton = true,
                    onBackClick = onNavigateBack
                ),
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = {
            Column(
                modifier = Modifier
                    .padding(horizontal = spacing.standard, vertical = spacing.compact)
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                AnimatedVisibility(
                    visible = uiState.syncStatus is SyncStatus.Syncing ||
                        uiState.syncStatus is SyncStatus.BackingUp ||
                        uiState.syncStatus is SyncStatus.Restoring
                ) {
                    when (val status = uiState.syncStatus) {
                        is SyncStatus.Syncing -> OperationProgressPlatter(message = status.message)
                        is SyncStatus.BackingUp -> OperationProgressPlatter(message = status.message, progress = status.progress)
                        is SyncStatus.Restoring -> OperationProgressPlatter(message = status.message, progress = status.progress)
                        else -> Unit
                    }
                }
                VittifySnackbarHost(hostState = snackbarHostState)
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                top = paddingValues.calculateTopPadding() + spacing.compact,
                bottom = paddingValues.calculateBottomPadding() + spacing.hero
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.section)
        ) {
            item(key = "tab_switcher") {
                VittifySegmentedSwitcher(
                    options = tabOptions,
                    selected = selectedTab,
                    onSelect = { selectedTab = it },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            uiState.connectionTestResult?.let { resultMessage ->
                item(key = "connection_banner") {
                    VittifyInlineBanner(
                        message = resultMessage,
                        tone = if (uiState.isConnectionTestSuccess) {
                            VittifyBannerTone.Success
                        } else {
                            VittifyBannerTone.Error
                        },
                        onDismiss = viewModel::clearConnectionTestResult
                    )
                }
            }

            item(key = "tab_content") {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        if (motion.reducedMotion) {
                            fadeIn().togetherWith(fadeOut())
                        } else if (targetState > initialState) {
                            (slideInHorizontally { it / 3 } + fadeIn()).togetherWith(slideOutHorizontally { -it / 3 } + fadeOut())
                        } else {
                            (slideInHorizontally { -it / 3 } + fadeIn()).togetherWith(slideOutHorizontally { it / 3 } + fadeOut())
                        }
                    },
                    label = "backup_restore_tabs"
                ) { tab ->
                    when (tab) {
                        0 -> BackupTabContent(
                            uiState = uiState,
                            webDavUrl = webDavUrl,
                            onWebDavUrlChange = { webDavUrl = it },
                            webDavUser = webDavUser,
                            onWebDavUserChange = { webDavUser = it },
                            webDavPass = webDavPass,
                            onWebDavPassChange = { webDavPass = it },
                            bringIntoViewRequesters = bringIntoViewRequesters,
                            highlightedOptionId = highlightedOptionId,
                            onSelectProvider = viewModel::setActiveProviderType,
                            onTestConnection = viewModel::testConnection,
                            onSaveWebDavConfig = {
                                viewModel.updateWebDavConfig(webDavUrl, webDavUser, webDavPass, true)
                            },
                            onSignInGoogleDrive = { gDriveSignInLauncher.launch(gDriveSignInClient.signInIntent) },
                            onSignOutGoogleDrive = {
                                gDriveSignInClient.signOut()
                                viewModel.onGoogleDriveSignOut()
                            },
                            onShowGDriveDeleteAll = { showGDriveDeleteConfirmDialog = true },
                            onShowGDriveDeleteSynced = { showGDriveDeleteSyncedDataConfirmDialog = true },
                            onShowExportDialog = { showExportDialog = true },
                            onToggleE2e = { enabled ->
                                if (enabled) {
                                    e2ePassphraseInput = uiState.e2ePassphrase
                                    showE2eDialog = true
                                } else {
                                    viewModel.setE2eEncryption(false, "")
                                }
                            },
                            onShowBackupSchedule = { showScheduleSheet = true },
                            onShowDeviceSyncSchedule = { showDeviceSyncScheduleSheet = true },
                            onShowRetention = { showRetentionSheet = true },
                            onPerformBackup = viewModel::performManualBackup,
                            onPerformSync = viewModel::performManualSync,
                            onRestoreSnapshot = viewModel::restoreSnapshot,
                            onDeleteSnapshot = { snapshotToDelete = it }
                        )
                        1 -> RestoreTabContent(
                            onNavigateToImportWizard = onNavigateToImportWizard,
                            onImportPdf = { pdfImportLauncher.launch("application/pdf") }
                        )
                        else -> ExportReportTab(
                            reportUiState = reportUiState,
                            onToggleAccount = pdfReportViewModel::toggleAccount,
                            onSelectAllAccounts = pdfReportViewModel::selectAllAccounts,
                            onDeselectAllAccounts = pdfReportViewModel::deselectAllAccounts,
                            onSelectDateRange = pdfReportViewModel::setDateRange,
                            onSelectCustomStartDate = pdfReportViewModel::setCustomStartDate,
                            onSelectCustomEndDate = pdfReportViewModel::setCustomEndDate,
                            onSelectGroupingMode = pdfReportViewModel::setGroupingMode,
                            onSelectSortOrder = pdfReportViewModel::setSortOrder,
                            onSelectTransactionTypeFilter = pdfReportViewModel::setTransactionTypeFilter,
                            onToggleCategoryChart = pdfReportViewModel::setIncludeCategoryChart,
                            onGeneratePdf = pdfReportViewModel::generatePdf,
                            onRenamePdf = pdfReportViewModel::renameGeneratedFile,
                            onOpenPdf = pdfReportViewModel::openPdf,
                            onDownloadPdf = pdfReportViewModel::downloadPdf,
                            onSharePdf = pdfReportViewModel::sharePdf
                        )
                    }
                }
            }
        }
    }

    if (showScheduleSheet) {
        val scheduleOptions = BackupSchedule.entries.map { schedule ->
            VittifySelectionOption(
                key = schedule,
                title = schedule.getLocalizedDisplayName(),
                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Schedule)
            )
        }.toImmutableList()

        VittifySelectionBottomSheet(
            title = stringResource(R.string.backup_schedule),
            options = scheduleOptions,
            selectedKeys = persistentSetOf(uiState.backupSchedule),
            searchable = false,
            onDismiss = { showScheduleSheet = false },
            onSingleSelect = { selected ->
                viewModel.setBackupSchedule(selected)
            }
        )
    }

    if (showDeviceSyncScheduleSheet) {
        val deviceOptions = DeviceSyncSchedule.entries.map { schedule ->
            VittifySelectionOption(
                key = schedule,
                title = schedule.getLocalizedDisplayName(uiState.backupSchedule),
                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Sync)
            )
        }.toImmutableList()

        VittifySelectionBottomSheet(
            title = stringResource(R.string.automatic_device_sync_schedule),
            options = deviceOptions,
            selectedKeys = persistentSetOf(uiState.deviceSyncSchedule),
            searchable = false,
            onDismiss = { showDeviceSyncScheduleSheet = false },
            onSingleSelect = { selected ->
                viewModel.setDeviceSyncSchedule(selected)
            }
        )
    }

    if (showRetentionSheet) {
        val limits = listOf(5, 10, 20, 50)
        val retentionOptions = limits.map { limit ->
            VittifySelectionOption(
                key = limit,
                title = stringResource(R.string.keep_backups_format, limit),
                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Storage)
            )
        }.toImmutableList()

        VittifySelectionBottomSheet(
            title = stringResource(R.string.retention_limit),
            options = retentionOptions,
            selectedKeys = persistentSetOf(uiState.retentionLimit),
            searchable = false,
            onDismiss = { showRetentionSheet = false },
            onSingleSelect = { selected ->
                viewModel.setRetentionLimit(selected)
            }
        )
    }

    if (showE2eDialog) {
        VittifyDialog(
            title = stringResource(R.string.e2e_encryption),
            message = stringResource(R.string.enter_passphrase_desc),
            tone = VittifyDialogTone.Info,
            icon = Icons.Rounded.Security,
            confirmLabel = stringResource(R.string.enable_and_save),
            dismissLabel = stringResource(R.string.cancel),
            confirmEnabled = e2ePassphraseInput.isNotBlank(),
            onDismiss = { showE2eDialog = false },
            onConfirm = {
                viewModel.setE2eEncryption(true, e2ePassphraseInput)
                showE2eDialog = false
            },
            bodyContent = {
                VittifyTextField(
                    value = e2ePassphraseInput,
                    onValueChange = { e2ePassphraseInput = it },
                    label = stringResource(R.string.passphrase),
                    isRequired = true,
                    visualTransformation = PasswordVisualTransformation(),
                    leadingIcon = Icons.Rounded.Lock
                )
            }
        )
    }

    if (uiState.showRestorePassphraseDialog) {
        VittifyDialog(
            title = stringResource(R.string.e2e_encryption),
            message = stringResource(R.string.restore_passphrase_desc),
            tone = VittifyDialogTone.Warning,
            icon = Icons.Rounded.Lock,
            confirmLabel = stringResource(R.string.restore),
            dismissLabel = stringResource(R.string.cancel),
            confirmEnabled = restorePassphraseInput.isNotBlank(),
            onDismiss = {
                restorePassphraseInput = ""
                viewModel.dismissRestorePassphraseDialog()
            },
            onConfirm = {
                viewModel.retryRestoreWithPassphrase(restorePassphraseInput)
                restorePassphraseInput = ""
            },
            bodyContent = {
                VittifyTextField(
                    value = restorePassphraseInput,
                    onValueChange = { restorePassphraseInput = it },
                    label = stringResource(R.string.passphrase),
                    errorText = uiState.restorePassphraseError,
                    isRequired = true,
                    visualTransformation = PasswordVisualTransformation(),
                    leadingIcon = Icons.Rounded.Lock
                )
            }
        )
    }

    snapshotToDelete?.let { snapshot ->
        VittifyDialog(
            title = stringResource(R.string.delete_cloud_snapshot_title),
            message = stringResource(R.string.delete_cloud_snapshot_confirm, snapshot.name),
            tone = VittifyDialogTone.Destructive,
            icon = Icons.Rounded.DeleteForever,
            confirmLabel = stringResource(R.string.delete),
            dismissLabel = stringResource(R.string.cancel),
            onDismiss = { snapshotToDelete = null },
            onConfirm = {
                viewModel.deleteSnapshot(snapshot)
                snapshotToDelete = null
            }
        )
    }

    if (showGDriveDeleteConfirmDialog) {
        VittifyDialog(
            title = stringResource(R.string.delete_everything_google_drive_confirm_title),
            message = stringResource(R.string.delete_everything_google_drive_confirm_desc),
            tone = VittifyDialogTone.Destructive,
            icon = Icons.Rounded.DeleteForever,
            confirmLabel = stringResource(R.string.delete),
            dismissLabel = stringResource(R.string.cancel),
            onDismiss = { showGDriveDeleteConfirmDialog = false },
            onConfirm = {
                viewModel.deleteEverythingFromGoogleDrive()
                showGDriveDeleteConfirmDialog = false
            }
        )
    }

    if (showGDriveDeleteSyncedDataConfirmDialog) {
        VittifyDialog(
            title = stringResource(R.string.delete_synced_data_google_drive_confirm_title),
            message = stringResource(R.string.delete_synced_data_google_drive_confirm_desc),
            tone = VittifyDialogTone.Destructive,
            icon = Icons.Rounded.Delete,
            confirmLabel = stringResource(R.string.delete),
            dismissLabel = stringResource(R.string.cancel),
            onDismiss = { showGDriveDeleteSyncedDataConfirmDialog = false },
            onConfirm = {
                viewModel.deleteSyncedDataFromGoogleDrive()
                showGDriveDeleteSyncedDataConfirmDialog = false
            }
        )
    }

    if (showExportDialog) {
        BackupExportOptionsDialog(
            onDismiss = { showExportDialog = false },
            onConfirm = { config ->
                dataPrivacyViewModel.exportBackup(config)
                showExportDialog = false
            }
        )
    }

    if (dataPrivacyUiState.isPdfProcessing || dataPrivacyUiState.pdfProcessingError != null) {
        PdfProcessingDialog(
            isVisible = dataPrivacyUiState.isPdfProcessing,
            error = dataPrivacyUiState.pdfProcessingError,
            onDismissError = dataPrivacyViewModel::dismissPdfImport
        )
    }

    dataPrivacyUiState.pdfAnalysisResult?.let { result ->
        PdfImportSheet(
            analysisResult = result,
            availableAccounts = dataPrivacyUiState.availableAccounts,
            onConfirm = { transactionDecisions, accountDecisions, accountMappings, shouldUpdateBalances ->
                dataPrivacyViewModel.confirmPdfImport(
                    accountDecisions = accountDecisions,
                    accountMappings = accountMappings,
                    transactionDecisions = transactionDecisions,
                    shouldUpdateBalances = shouldUpdateBalances
                )
            },
            onDismiss = dataPrivacyViewModel::dismissPdfImport
        )
    }
}

@Composable
private fun BackupTabContent(
    uiState: BackupSyncState,
    webDavUrl: String,
    onWebDavUrlChange: (String) -> Unit,
    webDavUser: String,
    onWebDavUserChange: (String) -> Unit,
    webDavPass: String,
    onWebDavPassChange: (String) -> Unit,
    bringIntoViewRequesters: Map<String, BringIntoViewRequester>,
    highlightedOptionId: String?,
    onSelectProvider: (CloudProviderType) -> Unit,
    onTestConnection: (CloudProviderType) -> Unit,
    onSaveWebDavConfig: () -> Unit,
    onSignInGoogleDrive: () -> Unit,
    onSignOutGoogleDrive: () -> Unit,
    onShowGDriveDeleteAll: () -> Unit,
    onShowGDriveDeleteSynced: () -> Unit,
    onShowExportDialog: () -> Unit,
    onToggleE2e: (Boolean) -> Unit,
    onShowBackupSchedule: () -> Unit,
    onShowDeviceSyncSchedule: () -> Unit,
    onShowRetention: () -> Unit,
    onPerformBackup: () -> Unit,
    onPerformSync: () -> Unit,
    onRestoreSnapshot: (CloudFileInfo) -> Unit,
    onDeleteSnapshot: (CloudFileInfo) -> Unit
) {
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion

    Column(verticalArrangement = Arrangement.spacedBy(spacing.section)) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            VittifySectionHeader(title = stringResource(R.string.storage_provider))

            Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                ProviderOptionItem(
                    title = CloudProviderType.LOCAL_ONLY.getLocalizedDisplayName(),
                    subtitle = stringResource(R.string.store_backups_local_desc),
                    providerType = CloudProviderType.LOCAL_ONLY,
                    isSelected = uiState.activeProviderType == CloudProviderType.LOCAL_ONLY,
                    position = ListItemPosition.Top,
                    onClick = { onSelectProvider(CloudProviderType.LOCAL_ONLY) }
                )

                ProviderOptionItem(
                    title = CloudProviderType.WEBDAV.getLocalizedDisplayName(),
                    subtitle = stringResource(R.string.webdav_provider_desc),
                    providerType = CloudProviderType.WEBDAV,
                    isSelected = uiState.activeProviderType == CloudProviderType.WEBDAV,
                    position = ListItemPosition.Middle,
                    modifier = Modifier.settingOptionHighlight(
                        id = "webdav",
                        requester = bringIntoViewRequesters["webdav"],
                        highlightedId = highlightedOptionId,
                        shape = shapes.forListPosition(ListItemPosition.Middle)
                    ),
                    onClick = { onSelectProvider(CloudProviderType.WEBDAV) }
                )

                ProviderOptionItem(
                    title = CloudProviderType.GOOGLE_DRIVE.getLocalizedDisplayName(),
                    subtitle = stringResource(R.string.google_drive_provider_desc),
                    providerType = CloudProviderType.GOOGLE_DRIVE,
                    isSelected = uiState.activeProviderType == CloudProviderType.GOOGLE_DRIVE,
                    position = ListItemPosition.Bottom,
                    modifier = Modifier.settingOptionHighlight(
                        id = "google-drive",
                        requester = bringIntoViewRequesters["google-drive"],
                        highlightedId = highlightedOptionId,
                        shape = shapes.forListPosition(ListItemPosition.Bottom)
                    ),
                    onClick = { onSelectProvider(CloudProviderType.GOOGLE_DRIVE) }
                )
            }
        }

        AnimatedVisibility(
            visible = uiState.activeProviderType == CloudProviderType.WEBDAV,
            enter = if (motion.reducedMotion) fadeIn() else expandVertically() + fadeIn(),
            exit = if (motion.reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
        ) {
            VittifyPlatter(shape = shapes.large) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                    Text(
                        text = stringResource(R.string.webdav_credentials_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    VittifyTextField(
                        value = webDavUrl,
                        onValueChange = onWebDavUrlChange,
                        label = stringResource(R.string.server_url_hint),
                        isRequired = true
                    )
                    VittifyTextField(
                        value = webDavUser,
                        onValueChange = onWebDavUserChange,
                        label = stringResource(R.string.username),
                        isRequired = true
                    )
                    VittifyTextField(
                        value = webDavPass,
                        onValueChange = onWebDavPassChange,
                        label = stringResource(R.string.password_or_token),
                        isRequired = true,
                        visualTransformation = PasswordVisualTransformation()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                    ) {
                        VittifyButton(
                            text = stringResource(R.string.test_connection),
                            variant = VittifyButtonVariant.Tonal,
                            size = VittifyButtonSize.Medium,
                            state = if (uiState.isTestingConnection) VittifyButtonState.Loading else VittifyButtonState.Default,
                            onClick = { onTestConnection(CloudProviderType.WEBDAV) },
                            modifier = Modifier.weight(1f)
                        )
                        VittifyButton(
                            text = stringResource(R.string.save_configuration),
                            variant = VittifyButtonVariant.Primary,
                            size = VittifyButtonSize.Medium,
                            onClick = onSaveWebDavConfig,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = uiState.activeProviderType == CloudProviderType.GOOGLE_DRIVE,
            enter = if (motion.reducedMotion) fadeIn() else expandVertically() + fadeIn(),
            exit = if (motion.reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
        ) {
            VittifyPlatter(shape = shapes.large) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                    Text(
                        text = stringResource(R.string.google_drive_configuration),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    if (uiState.isGoogleDriveSignedIn) {
                        VittifyListItem(
                            position = ListItemPosition.Single,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            leading = {
                                VittifyCategoryBadge(
                                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Email),
                                    tone = VittifyBadgeTone.GREEN,
                                    badgeShape = VittifyBadgeShape.Squircle,
                                    badgeSize = VittifyTheme.sizes.iconLg
                                )
                            },
                            headline = { Text(uiState.googleDriveConfig.accountEmail) },
                            supporting = { Text(stringResource(R.string.connected_to_google_drive)) }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                        ) {
                            VittifyButton(
                                text = stringResource(R.string.sign_out),
                                variant = VittifyButtonVariant.Tonal,
                                size = VittifyButtonSize.Medium,
                                onClick = onSignOutGoogleDrive,
                                modifier = Modifier.weight(1f)
                            )
                            VittifyButton(
                                text = stringResource(R.string.test_connection),
                                variant = VittifyButtonVariant.Secondary,
                                size = VittifyButtonSize.Medium,
                                state = if (uiState.isTestingConnection) VittifyButtonState.Loading else VittifyButtonState.Default,
                                onClick = { onTestConnection(CloudProviderType.GOOGLE_DRIVE) },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        VittifyHorizontalDivider()

                        VittifyButton(
                            text = stringResource(R.string.delete_everything_google_drive),
                            variant = VittifyButtonVariant.Destructive,
                            size = VittifyButtonSize.Compact,
                            leadingIcon = Icons.Rounded.DeleteForever,
                            onClick = onShowGDriveDeleteAll,
                            modifier = Modifier.fillMaxWidth()
                        )
                        VittifyButton(
                            text = stringResource(R.string.delete_synced_data_google_drive),
                            variant = VittifyButtonVariant.Text,
                            size = VittifyButtonSize.Compact,
                            leadingIcon = Icons.Rounded.Delete,
                            onClick = onShowGDriveDeleteSynced,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.google_drive_signin_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        VittifyButton(
                            text = stringResource(R.string.sign_in_with_google),
                            variant = VittifyButtonVariant.Primary,
                            size = VittifyButtonSize.Large,
                            leadingIcon = Icons.Rounded.Email,
                            onClick = onSignInGoogleDrive,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        if (uiState.activeProviderType == CloudProviderType.LOCAL_ONLY) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                VittifySectionHeader(title = stringResource(R.string.local_backup_section))
                VittifyListItem(
                    position = ListItemPosition.Single,
                    leading = {
                        VittifyCategoryBadge(
                            iconSpec = VittifyIconSpec.Vector(Iconax.DirectboxSend),
                            tone = VittifyBadgeTone.ORANGE,
                            badgeShape = VittifyBadgeShape.Squircle,
                            badgeSize = VittifyTheme.sizes.iconLg
                        )
                    },
                    headline = { Text(stringResource(R.string.export_data)) },
                    supporting = { Text(stringResource(R.string.export_data_sub)) },
                    trailing = {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    onClick = onShowExportDialog
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                VittifySectionHeader(title = stringResource(R.string.encryption_and_automation))

                Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                    VittifyPreferenceSwitch(
                        modifier = Modifier.settingOptionHighlight(
                            id = "backup-passphrase",
                            requester = bringIntoViewRequesters["backup-passphrase"],
                            highlightedId = highlightedOptionId,
                            shape = shapes.forListPosition(ListItemPosition.Top)
                        ),
                        title = stringResource(R.string.e2e_encryption),
                        subtitle = if (uiState.isE2eEnabled) {
                            stringResource(R.string.e2e_enabled_desc)
                        } else {
                            stringResource(R.string.e2e_disabled_desc)
                        },
                        checked = uiState.isE2eEnabled,
                        onCheckedChange = onToggleE2e,
                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Security),
                        badgeTone = VittifyBadgeTone.GREEN,
                        badgeShape = VittifyBadgeShape.Flower,
                        position = ListItemPosition.Top
                    )

                    VittifyListItem(
                        modifier = Modifier.settingOptionHighlight(
                            id = "auto-backup-schedule",
                            requester = bringIntoViewRequesters["auto-backup-schedule"],
                            highlightedId = highlightedOptionId,
                            shape = shapes.forListPosition(ListItemPosition.Middle)
                        ),
                        position = ListItemPosition.Middle,
                        leading = {
                            VittifyCategoryBadge(
                                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.CloudSync),
                                tone = VittifyBadgeTone.ORANGE,
                                badgeShape = VittifyBadgeShape.Squircle,
                                badgeSize = VittifyTheme.sizes.iconLg
                            )
                        },
                        headline = { Text(stringResource(R.string.automatic_backup_schedule)) },
                        supporting = { Text(uiState.backupSchedule.getLocalizedDisplayName()) },
                        trailing = {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = onShowBackupSchedule
                    )

                    VittifyListItem(
                        position = ListItemPosition.Middle,
                        leading = {
                            VittifyCategoryBadge(
                                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Sync),
                                tone = VittifyBadgeTone.BLUE,
                                badgeShape = VittifyBadgeShape.Flower,
                                badgeSize = VittifyTheme.sizes.iconLg
                            )
                        },
                        headline = { Text(stringResource(R.string.automatic_device_sync_schedule)) },
                        supporting = { Text(uiState.deviceSyncSchedule.getLocalizedDisplayName(uiState.backupSchedule)) },
                        trailing = {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = onShowDeviceSyncSchedule
                    )

                    VittifyListItem(
                        position = ListItemPosition.Bottom,
                        leading = {
                            VittifyCategoryBadge(
                                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Storage),
                                tone = VittifyBadgeTone.PURPLE,
                                badgeShape = VittifyBadgeShape.Pentagon,
                                badgeSize = VittifyTheme.sizes.iconLg
                            )
                        },
                        headline = { Text(stringResource(R.string.backup_retention_limit)) },
                        supporting = {
                            Text(stringResource(R.string.keep_snapshots_format, uiState.retentionLimit))
                        },
                        trailing = {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = onShowRetention
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                VittifySectionHeader(title = stringResource(R.string.manual_actions))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                ) {
                    val idle = uiState.syncStatus is SyncStatus.Idle
                    VittifyButton(
                        text = stringResource(R.string.create_backup),
                        variant = VittifyButtonVariant.Primary,
                        size = VittifyButtonSize.Medium,
                        leadingIcon = Icons.Rounded.Cloud,
                        state = if (idle) VittifyButtonState.Default else VittifyButtonState.Disabled,
                        onClick = onPerformBackup,
                        modifier = Modifier.weight(1f)
                    )
                    VittifyButton(
                        text = stringResource(R.string.sync_devices),
                        variant = VittifyButtonVariant.Tonal,
                        size = VittifyButtonSize.Medium,
                        leadingIcon = Icons.Rounded.CloudDone,
                        state = if (idle) VittifyButtonState.Default else VittifyButtonState.Disabled,
                        onClick = onPerformSync,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                VittifySectionHeader(title = stringResource(R.string.cloud_snapshots))
                if (uiState.isLoadingSnapshots) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = spacing.section),
                        contentAlignment = Alignment.Center
                    ) {
                        VittifyLoadingIndicator()
                    }
                } else if (uiState.remoteSnapshots.isEmpty()) {
                    VittifyStateView(
                        mode = VittifyStateMode.Empty,
                        icon = Icons.Rounded.CloudOff,
                        title = stringResource(R.string.cloud_snapshots),
                        message = stringResource(R.string.no_cloud_snapshots)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                        uiState.remoteSnapshots.forEachIndexed { index, snapshot ->
                            SnapshotListItem(
                                snapshot = snapshot,
                                position = ListItemPosition.from(index, uiState.remoteSnapshots.size),
                                onRestore = { onRestoreSnapshot(snapshot) },
                                onDelete = { onDeleteSnapshot(snapshot) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RestoreTabContent(
    onNavigateToImportWizard: () -> Unit,
    onImportPdf: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes

    Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
            VittifyListItem(
                position = ListItemPosition.Top,
                leading = {
                    VittifyCategoryBadge(
                        iconSpec = VittifyIconSpec.Vector(Iconax.DirectboxReceive),
                        tone = VittifyBadgeTone.GREEN,
                        badgeShape = VittifyBadgeShape.Squircle,
                        badgeSize = sizes.iconLg
                    )
                },
                headline = {
                    Text(
                        text = "Restore & Import Data",
                        fontWeight = FontWeight.SemiBold
                    )
                },
                supporting = {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
                        Text(
                            text = "Restore from Vittify backups, or import from Excel, Cashew, or CSV files.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(spacing.micro),
                            verticalArrangement = Arrangement.spacedBy(spacing.micro)
                        ) {
                            listOf("Vittify", "Excel (Beta)", "Cashew (Beta)", "CSV (Beta)").forEach { label ->
                                VittifyChip(
                                    label = label,
                                    selected = false,
                                    variant = VittifyChipVariant.StatusTag,
                                    compact = true
                                )
                            }
                        }
                    }
                },
                trailing = {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                onClick = onNavigateToImportWizard
            )

            VittifyListItem(
                position = ListItemPosition.Bottom,
                leading = {
                    VittifyCategoryBadge(
                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.PictureAsPdf),
                        tone = VittifyBadgeTone.ORANGE,
                        badgeShape = VittifyBadgeShape.TiltedOval,
                        badgeSize = sizes.iconLg
                    )
                },
                headline = { Text(stringResource(R.string.import_pdf_statement)) },
                supporting = { Text(stringResource(R.string.import_pdf_statement_sub)) },
                trailing = {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                onClick = onImportPdf
            )
        }

        VittifyInlineBanner(
            title = stringResource(R.string.pdf_support_warning_title),
            message = stringResource(R.string.pdf_support_warning_sub),
            tone = VittifyBannerTone.Warning
        )
    }
}

@Composable
private fun OperationProgressPlatter(
    message: String,
    progress: Int? = null
) {
    val spacing = VittifyTheme.spacing
    val shapes = VittifyTheme.shapes

    VittifyPlatter(
        modifier = Modifier.fillMaxWidth(),
        shape = shapes.large,
        containerColor = MaterialTheme.colorScheme.primaryContainer
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            VittifyLinearProgress(
                progress = progress?.let { it / 100f }
            )
        }
    }
}

@Composable
private fun ProviderOptionItem(
    title: String,
    subtitle: String,
    providerType: CloudProviderType,
    isSelected: Boolean,
    position: ListItemPosition,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val sizes = VittifyTheme.sizes
    VittifyListItem(
        modifier = modifier,
        position = position,
        isHighlighted = isSelected,
        onClick = onClick,
        leading = {
            when (providerType) {
                CloudProviderType.WEBDAV -> Icon(
                    painter = painterResource(R.drawable.ic_brand_nextcloud),
                    contentDescription = title,
                    modifier = Modifier.size(sizes.iconMd),
                    tint = Color.Unspecified
                )
                CloudProviderType.GOOGLE_DRIVE -> Icon(
                    painter = painterResource(R.drawable.ic_brand_google_drive),
                    contentDescription = title,
                    modifier = Modifier.size(sizes.iconMd),
                    tint = Color.Unspecified
                )
                CloudProviderType.LOCAL_ONLY -> Icon(
                    imageVector = Iconax.Folder2,
                    contentDescription = title,
                    modifier = Modifier.size(sizes.iconMd),
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }
        },
        headline = {
            Text(
                text = title,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            )
        },
        supporting = { Text(subtitle) }
    )
}

@Composable
private fun SnapshotListItem(
    snapshot: CloudFileInfo,
    position: ListItemPosition,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val timeStr = remember(snapshot.lastModified) {
        Instant.ofEpochMilli(snapshot.lastModified)
            .atZone(ZoneId.systemDefault())
            .format(SNAPSHOT_DATE_FORMATTER)
    }
    val sizeMb = stringResource(R.string.size_mb_format, snapshot.size / (1024f * 1024f))

    VittifyListItem(
        position = position,
        onClick = onRestore,
        headline = { Text(snapshot.name) },
        supporting = { Text(stringResource(R.string.snapshot_subtitle_format, timeStr, sizeMb)) },
        trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.micro)) {
                VittifyIconButton(
                    icon = Icons.Rounded.Restore,
                    contentDescription = stringResource(R.string.restore_snapshot),
                    variant = VittifyIconButtonVariant.Tonal,
                    onClick = onRestore
                )
                VittifyIconButton(
                    icon = Iconax.Bag,
                    contentDescription = stringResource(R.string.delete_snapshot),
                    variant = VittifyIconButtonVariant.Standard,
                    tintOverride = MaterialTheme.colorScheme.error,
                    onClick = onDelete
                )
            }
        }
    )
}

@Composable
private fun CloudProviderType.getLocalizedDisplayName(): String = when (this) {
    CloudProviderType.LOCAL_ONLY -> stringResource(R.string.provider_local_only)
    CloudProviderType.WEBDAV -> stringResource(R.string.provider_webdav)
    CloudProviderType.GOOGLE_DRIVE -> stringResource(R.string.provider_google_drive)
}

@Composable
private fun BackupSchedule.getLocalizedDisplayName(): String = when (this) {
    BackupSchedule.MANUAL -> stringResource(R.string.schedule_manual)
    BackupSchedule.DAILY -> stringResource(R.string.schedule_daily)
    BackupSchedule.WEEKLY -> stringResource(R.string.schedule_weekly)
    BackupSchedule.MONTHLY -> stringResource(R.string.schedule_monthly)
}

@Composable
private fun DeviceSyncSchedule.getLocalizedDisplayName(backupSchedule: BackupSchedule): String = when (this) {
    DeviceSyncSchedule.MANUAL -> stringResource(R.string.schedule_manual)
    DeviceSyncSchedule.EVERY_3_HOURS -> stringResource(R.string.schedule_every_3_hours)
    DeviceSyncSchedule.EVERY_6_HOURS -> stringResource(R.string.schedule_every_6_hours)
    DeviceSyncSchedule.DAILY -> stringResource(R.string.schedule_daily)
    DeviceSyncSchedule.WEEKLY -> stringResource(R.string.schedule_weekly)
    DeviceSyncSchedule.SAME_AS_BACKUP -> "${stringResource(R.string.schedule_same_as_backup)} (${backupSchedule.getLocalizedDisplayName()})"
}
