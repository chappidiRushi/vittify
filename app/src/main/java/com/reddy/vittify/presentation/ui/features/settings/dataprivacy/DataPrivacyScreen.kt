package com.reddy.vittify.presentation.ui.features.settings.dataprivacy

import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.fragment.app.FragmentActivity
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.presentation.navigation.SettingsDeepLink
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyRadio
import com.reddy.vittify.presentation.ui.components.feedback.VittifySnackbarHost
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceSwitch
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.theme.settingOptionHighlight
import com.reddy.vittify.presentation.ui.features.settings.SettingsViewModel
import com.reddy.vittify.presentation.ui.features.settings.applock.AppLockViewModel
import com.reddy.vittify.presentation.ui.features.settings.components.BackupExportOptionsDialog
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataPrivacyScreen(
    onNavigateBack: () -> Unit,
    targetOptionId: String? = null,
    onNavigateToAccounts: () -> Unit = {},
    onNavigateToDataSanitization: (String?) -> Unit = {},
    onNavigateToArchivedTransactions: () -> Unit = {},
    appLockViewModel: AppLockViewModel = hiltViewModel(),
    viewModel: DataPrivacyViewModel = hiltViewModel(),
    settingsViewModel: SettingsViewModel = hiltViewModel()
) {
    val appLockUiState by appLockViewModel.uiState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion

    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var showTimeoutDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showDeleteAllDataDialog by remember { mutableStateOf(false) }

    val bringIntoViewRequesters = remember {
        mapOf(
            "app-lock" to BringIntoViewRequester(),
            "lock-timeout" to BringIntoViewRequester(),
            "data-sanitization" to BringIntoViewRequester(),
            "delete-all-data" to BringIntoViewRequester()
        )
    }
    var highlightedOptionId by remember { mutableStateOf<String?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let { viewModel.importBackup(it) } }
    )

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let { viewModel.analyzePdfStatement(it) } }
    )

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
        onResult = { uri ->
            if (uri != null) {
                viewModel.saveBackupToFile(uri)
            } else {
                viewModel.clearExportedFile()
            }
        }
    )

    LaunchedEffect(uiState.importExportMessage) {
        uiState.importExportMessage?.let { message ->
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = if (uiState.hasNewAccountsCreated) "View Accounts" else null
            )
            if (result == SnackbarResult.ActionPerformed) {
                onNavigateToAccounts()
            }
            viewModel.clearImportExportMessage()
        }
    }

    LaunchedEffect(uiState.exportedBackupFile) {
        uiState.exportedBackupFile?.let {
            exportLauncher.launch("vittify_backup_${System.currentTimeMillis()}.zip")
        }
    }

    LaunchedEffect(targetOptionId) {
        targetOptionId?.let { rawId ->
            when (val id = SettingsDeepLink.normalizeOptionSlug("dataprivacy", rawId)) {
                "export-backup" -> showExportDialog = true
                "import-backup" -> importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                "import-pdf" -> pdfLauncher.launch(arrayOf("application/pdf"))
                else -> {
                    delay(300)
                    bringIntoViewRequesters[id]?.bringIntoView()
                    highlightedOptionId = id
                    delay(2500)
                    highlightedOptionId = null
                }
            }
        }
    }

    VittifyScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = stringResource(R.string.data_privacy_title),
                    showBackButton = true,
                    onBackClick = onNavigateBack
                ),
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = { VittifySnackbarHost(hostState = snackbarHostState) }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                top = paddingValues.calculateTopPadding() + spacing.compact,
                bottom = paddingValues.calculateBottomPadding() + spacing.hero
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.section)
        ) {
            item(key = "security_section") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    VittifySectionHeader(title = stringResource(R.string.security_section))

                    Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                        VittifyPreferenceSwitch(
                            modifier = Modifier.settingOptionHighlight(
                                id = "app-lock",
                                requester = bringIntoViewRequesters["app-lock"],
                                highlightedId = highlightedOptionId,
                                shape = shapes.forListPosition(
                                    if (appLockUiState.isLockEnabled) ListItemPosition.Top else ListItemPosition.Single
                                )
                            ),
                            title = stringResource(R.string.app_lock),
                            subtitle = if (appLockUiState.canUseBiometric) {
                                stringResource(R.string.app_lock_biometric_sub)
                            } else {
                                appLockUiState.biometricCapability.getErrorMessage()
                            },
                            checked = appLockUiState.isLockEnabled,
                            onCheckedChange = { enabled ->
                                if (!enabled && appLockUiState.isLockEnabled) {
                                    val activity = generateSequence(context) { (it as? ContextWrapper)?.baseContext }
                                        .filterIsInstance<FragmentActivity>()
                                        .firstOrNull()
                                    if (appLockUiState.canUseBiometric && activity != null) {
                                        appLockViewModel.authenticateToDisable(activity)
                                    } else {
                                        appLockViewModel.setAppLockEnabled(false)
                                    }
                                } else {
                                    appLockViewModel.setAppLockEnabled(enabled)
                                }
                            },
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Lock),
                            badgeTone = VittifyBadgeTone.GREEN,
                            badgeShape = VittifyBadgeShape.Flower,
                            position = if (appLockUiState.isLockEnabled) ListItemPosition.Top else ListItemPosition.Single
                        )

                        AnimatedVisibility(
                            visible = appLockUiState.isLockEnabled,
                            enter = if (motion.reducedMotion) fadeIn() else expandVertically() + fadeIn(),
                            exit = if (motion.reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
                        ) {
                            VittifyListItem(
                                modifier = Modifier.settingOptionHighlight(
                                    id = "lock-timeout",
                                    requester = bringIntoViewRequesters["lock-timeout"],
                                    highlightedId = highlightedOptionId,
                                    shape = shapes.forListPosition(ListItemPosition.Bottom)
                                ),
                                position = ListItemPosition.Bottom,
                                leading = {
                                    VittifyCategoryBadge(
                                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Timer),
                                        tone = VittifyBadgeTone.BLUE,
                                        badgeShape = VittifyBadgeShape.Squircle,
                                        badgeSize = sizes.settingsBadge
                                    )
                                },
                                headline = { Text(stringResource(R.string.lock_timeout)) },
                                supporting = {
                                    Text(
                                        when (appLockUiState.timeoutMinutes) {
                                            0 -> stringResource(R.string.lock_timeout_immediate)
                                            1 -> stringResource(R.string.lock_timeout_1min)
                                            else -> stringResource(R.string.lock_timeout_minutes, appLockUiState.timeoutMinutes)
                                        }
                                    )
                                },
                                trailing = {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = { showTimeoutDialog = true }
                            )
                        }
                    }
                }
            }

            item(key = "hygiene_section") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    VittifySectionHeader(title = "Data Hygiene & Health")

                    Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                        VittifyListItem(
                            modifier = Modifier.settingOptionHighlight(
                                id = "data-sanitization",
                                requester = bringIntoViewRequesters["data-sanitization"],
                                highlightedId = highlightedOptionId,
                                shape = shapes.forListPosition(ListItemPosition.Top)
                            ),
                            position = ListItemPosition.Top,
                            leading = {
                                VittifyCategoryBadge(
                                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.AutoFixHigh),
                                    tone = VittifyBadgeTone.PURPLE,
                                    badgeShape = VittifyBadgeShape.Pentagon,
                                    badgeSize = sizes.settingsBadge
                                )
                            },
                            headline = {
                                Text(
                                    text = stringResource(R.string.data_sanitization_title),
                                    fontWeight = FontWeight.Medium
                                )
                            },
                            supporting = {
                                Text(stringResource(R.string.data_sanitization_subtitle))
                            },
                            trailing = {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            onClick = { onNavigateToDataSanitization(null) }
                        )

                        VittifyListItem(
                            position = ListItemPosition.Bottom,
                            leading = {
                                VittifyCategoryBadge(
                                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Restore),
                                    tone = VittifyBadgeTone.CYAN,
                                    badgeShape = VittifyBadgeShape.TiltedOval,
                                    badgeSize = sizes.settingsBadge
                                )
                            },
                            headline = {
                                Text(
                                    text = stringResource(R.string.manage_archived_transactions),
                                    fontWeight = FontWeight.Medium
                                )
                            },
                            supporting = {
                                Text(stringResource(R.string.archived_transactions_subtitle))
                            },
                            trailing = {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            onClick = onNavigateToArchivedTransactions
                        )
                    }
                }
            }

            item(key = "danger_section") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    VittifySectionHeader(title = stringResource(R.string.delete_all_data))

                    VittifyListItem(
                        modifier = Modifier.settingOptionHighlight(
                            id = "delete-all-data",
                            requester = bringIntoViewRequesters["delete-all-data"],
                            highlightedId = highlightedOptionId,
                            shape = shapes.forListPosition(ListItemPosition.Single)
                        ),
                        position = ListItemPosition.Single,
                        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.errorContainer),
                        leading = {
                            VittifyCategoryBadge(
                                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.DeleteForever),
                                tone = VittifyBadgeTone.RED,
                                badgeShape = VittifyBadgeShape.Scallop,
                                badgeSize = sizes.settingsBadge,
                                containerColorOverride = MaterialTheme.colorScheme.error,
                                contentColorOverride = MaterialTheme.colorScheme.onError
                            )
                        },
                        headline = {
                            Text(
                                text = stringResource(R.string.delete_all_data),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        supporting = {
                            Text(
                                text = stringResource(R.string.delete_all_data_desc),
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = VittifyTheme.alpha.mutedText)
                            )
                        },
                        onClick = { showDeleteAllDataDialog = true }
                    )
                }
            }
        }
    }

    if (showDeleteAllDataDialog) {
        VittifyDialog(
            title = stringResource(R.string.delete_all_data_confirm_title),
            message = stringResource(R.string.delete_all_data_confirm_desc),
            tone = VittifyDialogTone.Destructive,
            icon = Icons.Rounded.DeleteForever,
            confirmLabel = stringResource(R.string.delete),
            dismissLabel = stringResource(R.string.cancel),
            onDismiss = { showDeleteAllDataDialog = false },
            onConfirm = {
                settingsViewModel.deleteAllData()
                showDeleteAllDataDialog = false
            }
        )
    }

    if (showTimeoutDialog) {
        val options = remember { listOf(0, 1, 5, 15, 30) }
        VittifyDialog(
            title = stringResource(R.string.lock_timeout),
            tone = VittifyDialogTone.Info,
            icon = Icons.Rounded.Timer,
            confirmLabel = "",
            dismissLabel = stringResource(R.string.cancel),
            onDismiss = { showTimeoutDialog = false },
            bodyContent = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                    options.forEachIndexed { index, minutes ->
                        val selected = appLockUiState.timeoutMinutes == minutes
                        val label = when (minutes) {
                            0 -> stringResource(R.string.immediately)
                            1 -> stringResource(R.string.one_minute)
                            else -> stringResource(R.string.minutes_format, minutes)
                        }
                        VittifyListItem(
                            position = ListItemPosition.from(index, options.size),
                            isHighlighted = selected,
                            onClick = {
                                appLockViewModel.setTimeoutMinutes(minutes)
                                showTimeoutDialog = false
                            },
                            leading = {
                                VittifyRadio(
                                    selected = selected,
                                    onClick = null
                                )
                            },
                            headline = { Text(label) }
                        )
                    }
                }
            }
        )
    }

    if (showExportDialog) {
        BackupExportOptionsDialog(
            onDismiss = { showExportDialog = false },
            onConfirm = { config ->
                viewModel.exportBackup(config)
                showExportDialog = false
            }
        )
    }

    if (uiState.isPdfProcessing || uiState.pdfProcessingError != null) {
        PdfProcessingDialog(
            isVisible = uiState.isPdfProcessing,
            error = uiState.pdfProcessingError,
            onDismissError = viewModel::dismissPdfImport
        )
    }

    uiState.pdfAnalysisResult?.let { result ->
        PdfImportSheet(
            analysisResult = result,
            availableAccounts = uiState.availableAccounts,
            onConfirm = { transactionDecisions, accountDecisions, accountMappings, shouldUpdateBalances ->
                viewModel.confirmPdfImport(
                    accountDecisions = accountDecisions,
                    accountMappings = accountMappings,
                    transactionDecisions = transactionDecisions,
                    shouldUpdateBalances = shouldUpdateBalances
                )
            },
            onDismiss = viewModel::dismissPdfImport
        )
    }
}
