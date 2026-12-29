package com.reddy.vittify.presentation.ui.features.transactions

import android.content.Intent
import android.os.Build
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyReceiptSkeleton
import com.reddy.vittify.presentation.ui.components.feedback.VittifySnackbarHost
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenu
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenuList
import com.reddy.vittify.presentation.ui.components.overlays.VittifyMenuAction
import com.reddy.vittify.presentation.ui.components.rememberReceiptScannerLauncher
import com.reddy.vittify.presentation.ui.icons.Bag
import com.reddy.vittify.presentation.ui.icons.Copy
import com.reddy.vittify.presentation.ui.icons.Edit2
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.ReceiptSearch
import com.reddy.vittify.presentation.ui.icons.Setting2
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun TransactionDetailScreen(
    transactionId: Long,
    onNavigateBack: () -> Unit,
    onNavigateToAi: () -> Unit = {},
    onNavigateToTransactionSettings: () -> Unit = {},
    transactionDetailViewModel: TransactionDetailViewModel = hiltViewModel(),
    sharedElementKey: String? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedContentScope: AnimatedContentScope? = null
) {
    val context = LocalContext.current
    val rootView = LocalView.current
    val density = LocalDensity.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes

    val uiState by transactionDetailViewModel.uiState.collectAsStateWithLifecycle()
    val isAiEnabled by transactionDetailViewModel.isAiEnabled.collectAsStateWithLifecycle()
    val isScanningReceipt by transactionDetailViewModel.isScanningReceipt.collectAsStateWithLifecycle()
    val receiptScanError by transactionDetailViewModel.receiptScanError.collectAsStateWithLifecycle()
    val showAiNotConfigured by transactionDetailViewModel.showAiNotConfiguredDialog.collectAsStateWithLifecycle()
    val directFieldEditing by transactionDetailViewModel.directFieldEditing.collectAsStateWithLifecycle()
    val categories by transactionDetailViewModel.categories.collectAsStateWithLifecycle()
    val availableAccounts by transactionDetailViewModel.availableAccounts.collectAsStateWithLifecycle()
    val selectedAccount by transactionDetailViewModel.selectedAccount.collectAsStateWithLifecycle()
    val targetAccount by transactionDetailViewModel.targetAccount.collectAsStateWithLifecycle()
    val allSubcategories by transactionDetailViewModel.allSubcategories.collectAsStateWithLifecycle()
    val recentSubcategories by transactionDetailViewModel.recentSubcategories.collectAsStateWithLifecycle()
    val editableAttachments by transactionDetailViewModel.editableAttachments.collectAsStateWithLifecycle()

    var activeOverlay by remember { mutableStateOf<DetailOverlay>(DetailOverlay.None) }
    var showMoreMenu by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val isDarkTheme = VittifyTheme.colors.isDark
    val receiptWidthPx = with(density) { sizes.receiptCaptureWidth.roundToPx() }

    val launchReceiptScanner = rememberReceiptScannerLauncher { uri ->
        transactionDetailViewModel.processScannedReceipt(uri)
    }

    LaunchedEffect(transactionId) {
        transactionDetailViewModel.loadTransaction(transactionId)
    }

    val updatedMsg = stringResource(R.string.transaction_updated_successfully)
    LaunchedEffect(uiState.saveSuccess) {
        if (uiState.saveSuccess) {
            transactionDetailViewModel.clearSaveSuccess()
            snackbarHostState.showSnackbar(updatedMsg)
        }
    }

    val duplicatedMsg = stringResource(R.string.transaction_duplicated)
    LaunchedEffect(uiState.duplicateSuccess) {
        if (uiState.duplicateSuccess) {
            transactionDetailViewModel.clearDuplicateSuccess()
            snackbarHostState.showSnackbar(duplicatedMsg)
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        val msg = uiState.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        transactionDetailViewModel.clearErrorMessage()
    }

    LaunchedEffect(uiState.deleteSuccess) {
        if (uiState.deleteSuccess) {
            onNavigateBack()
        }
    }

    val reportLbl = stringResource(R.string.report_issue)
    val duplicateLbl = stringResource(R.string.duplicate_transaction)
    val deleteLbl = stringResource(R.string.delete_transaction)

    val viewMenuActions = remember(reportLbl, duplicateLbl, deleteLbl) {
        persistentListOf(
            VittifyMenuAction(
                text = reportLbl,
                icon = Icons.Rounded.BugReport,
                onClick = {
                    val reportUrl = transactionDetailViewModel.getReportUrl()
                    if (reportUrl.isNotBlank()) {
                        context.startActivity(Intent(Intent.ACTION_VIEW, reportUrl.toUri()))
                    }
                }
            ),
            VittifyMenuAction(
                text = duplicateLbl,
                icon = Iconax.Copy,
                onClick = transactionDetailViewModel::duplicateTransaction
            ),
            VittifyMenuAction(
                text = deleteLbl,
                icon = Iconax.Bag,
                isDestructive = true,
                onClick = transactionDetailViewModel::showDeleteDialog
            )
        )
    }

    val currentTransaction = if (uiState.isEditMode) uiState.editableTransaction else uiState.transaction

    VittifyScreenScaffold(
        scrollBehavior = scrollBehavior,
        bottomPadding = spacing.none,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        isLoading = uiState.isInitialLoading,
        isEmpty = !uiState.isInitialLoading && currentTransaction == null,
        loadingContent = {
            VittifyReceiptSkeleton(
                modifier = Modifier.padding(top = spacing.standard)
            )
        },
        emptyContent = {
            VittifyStateView(
                mode = VittifyStateMode.Empty,
                title = "Transaction not found",
                message = "It may have been deleted or archived.",
                actionLabel = stringResource(R.string.cancel),
                onAction = onNavigateBack
            )
        },
        snackbarHost = {
            VittifySnackbarHost(hostState = snackbarHostState)
        },
        topBar = {
            VittifyTopAppBar(
                scrollBehavior = scrollBehavior,
                mode = VittifyTopBarMode.Standard(
                    title = stringResource(
                        if (uiState.isEditMode) R.string.edit_transaction else R.string.transaction_details
                    ),
                    showBackButton = true,
                    navigationIcon = if (uiState.isEditMode) Icons.Rounded.Close else null,
                    onBackClick = {
                        if (uiState.isEditMode) {
                            transactionDetailViewModel.cancelEdit()
                        } else {
                            onNavigateBack()
                        }
                    },
                    actions = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.micro)
                        ) {
                            if (!uiState.isEditMode && uiState.transaction != null) {
                                if (isAiEnabled) {
                                    VittifyIconButton(
                                        icon = Iconax.ReceiptSearch,
                                        contentDescription = stringResource(R.string.scan_receipt),
                                        variant = VittifyIconButtonVariant.Tonal,
                                        onClick = {
                                            transactionDetailViewModel.onScanReceiptClicked(launchReceiptScanner)
                                        }
                                    )
                                }
                                VittifyIconButton(
                                    icon = Iconax.Edit2,
                                    contentDescription = stringResource(R.string.edit),
                                    variant = VittifyIconButtonVariant.Tonal,
                                    onClick = transactionDetailViewModel::enterEditMode
                                )
                            } else if (uiState.isEditMode && uiState.transaction != null) {
                                VittifyIconButton(
                                    icon = Iconax.Setting2,
                                    contentDescription = stringResource(R.string.transaction_settings),
                                    variant = VittifyIconButtonVariant.Standard,
                                    onClick = onNavigateToTransactionSettings
                                )
                            }
                        }
                    }
                )
            )
        },
        bottomBar = {
            val activeTxn = uiState.transaction
            if (!uiState.isInitialLoading && activeTxn != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    tonalElevation = VittifyTheme.elevation.floatingBar
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = spacing.standard, vertical = spacing.tight),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (uiState.isEditMode) {
                            VittifyButton(
                                text = stringResource(R.string.save),
                                onClick = transactionDetailViewModel::saveChanges,
                                variant = VittifyButtonVariant.Primary,
                                size = VittifyButtonSize.Large,
                                state = if (uiState.isSaving) VittifyButtonState.Loading else VittifyButtonState.Default,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            VittifyButton(
                                text = stringResource(R.string.share),
                                leadingIcon = Icons.Rounded.Share,
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        val bitmap = captureReceiptToBitmap(
                                            rootView = rootView,
                                            context = context,
                                            uiState = uiState,
                                            transaction = activeTxn,
                                            selectedAccount = selectedAccount,
                                            targetAccount = targetAccount,
                                            attachmentService = transactionDetailViewModel.attachmentService,
                                            receiptWidthPx = receiptWidthPx,
                                            isDarkTheme = isDarkTheme,
                                            isAmoledMode = uiState.isAmoledMode
                                        )
                                        scope.launch {
                                            shareReceiptAsPngAsync(
                                                context = context,
                                                bitmap = bitmap,
                                                fileName = "receipt_${activeTxn.id}"
                                            )
                                        }
                                    }
                                },
                                variant = VittifyButtonVariant.Tonal,
                                size = VittifyButtonSize.Medium,
                                state = if (uiState.isSaving) VittifyButtonState.Disabled else VittifyButtonState.Default,
                                modifier = Modifier.weight(1f)
                            )

                            Box {
                                VittifyIconButton(
                                    icon = Icons.Rounded.MoreHoriz,
                                    contentDescription = stringResource(R.string.more_options_desc),
                                    variant = VittifyIconButtonVariant.Tonal,
                                    onClick = { showMoreMenu = true }
                                )
                                VittifyDropdownMenu(
                                    expanded = showMoreMenu,
                                    onDismissRequest = { showMoreMenu = false }
                                ) {
                                    VittifyDropdownMenuList(
                                        actions = viewMenuActions,
                                        onDismiss = { showMoreMenu = false }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        val txn = currentTransaction ?: return@VittifyScreenScaffold
        val scrollState = rememberScrollState()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(
                    top = innerPadding.calculateTopPadding() + spacing.tight,
                    bottom = innerPadding.calculateBottomPadding() + spacing.hero,
                    start = spacing.standard,
                    end = spacing.standard
                )
        ) {
            if (uiState.isEditMode) {
                TransactionDetailEditContent(
                    uiState = uiState,
                    transaction = txn,
                    selectedAccount = selectedAccount,
                    targetAccount = targetAccount,
                    hasAvailableAccounts = availableAccounts.isNotEmpty(),
                    categories = categories,
                    allSubcategories = allSubcategories,
                    isAiEnabled = isAiEnabled,
                    editableAttachments = editableAttachments,
                    attachmentService = transactionDetailViewModel.attachmentService,
                    viewModel = transactionDetailViewModel,
                    onAmountClick = { activeOverlay = DetailOverlay.AmountPad },
                    onDateClick = { activeOverlay = DetailOverlay.DatePicker },
                    onTimeClick = { activeOverlay = DetailOverlay.TimePicker },
                    onCategoryClick = { activeOverlay = DetailOverlay.CategorySheet },
                    onAccountClick = { activeOverlay = DetailOverlay.AccountSheet },
                    onTargetAccountClick = { activeOverlay = DetailOverlay.TargetAccountSheet },
                    onSubscriptionLinkClick = { activeOverlay = DetailOverlay.SubscriptionLinkSheet },
                    onScanReceiptClick = {
                        transactionDetailViewModel.onScanReceiptClicked(launchReceiptScanner)
                    },
                    onAddAttachment = transactionDetailViewModel::addAttachment,
                    onRemoveAttachment = transactionDetailViewModel::removeAttachment,
                    onItemCategoryClick = { index ->
                        activeOverlay = DetailOverlay.ItemCategorySheet(index)
                    },
                    onAddSubcategory = { category ->
                        activeOverlay = DetailOverlay.AddSubcategory(category)
                    }
                )
            } else {
                TransactionDetailReceiptCard(
                    uiState = uiState,
                    transaction = txn,
                    selectedAccount = selectedAccount,
                    targetAccount = targetAccount,
                    attachmentService = transactionDetailViewModel.attachmentService,
                    showAttachments = true,
                    onMerchantClick = if (directFieldEditing) {
                        { activeOverlay = DetailOverlay.MerchantDialog }
                    } else null,
                    onDateClick = if (directFieldEditing) {
                        { activeOverlay = DetailOverlay.DatePicker }
                    } else null,
                    onTimeClick = if (directFieldEditing) {
                        { activeOverlay = DetailOverlay.TimePicker }
                    } else null,
                    onTypeClick = if (directFieldEditing) {
                        { activeOverlay = DetailOverlay.TypeSheet }
                    } else null,
                    onCategoryClick = if (directFieldEditing) {
                        { activeOverlay = DetailOverlay.CategorySheet }
                    } else null,
                    onAccountClick = if (directFieldEditing) {
                        { activeOverlay = DetailOverlay.AccountSheet }
                    } else null,
                    onTargetAccountClick = if (directFieldEditing) {
                        { activeOverlay = DetailOverlay.TargetAccountSheet }
                    } else null
                )
            }
            Spacer(modifier = Modifier.height(spacing.standard))
        }
    }

    TransactionDetailOverlaysHost(
        activeOverlay = activeOverlay,
        onDismissOverlay = { activeOverlay = DetailOverlay.None },
        onOpenOverlay = { overlay -> activeOverlay = overlay },
        onOpenAddSubcategory = { cat -> activeOverlay = DetailOverlay.AddSubcategory(cat) },
        uiState = uiState,
        transaction = uiState.transaction,
        categories = categories,
        allSubcategories = allSubcategories,
        recentSubcategories = recentSubcategories,
        availableAccounts = availableAccounts,
        selectedAccount = selectedAccount,
        targetAccount = targetAccount,
        isScanningReceipt = isScanningReceipt,
        showAiNotConfigured = showAiNotConfigured,
        receiptScanError = receiptScanError,
        viewModel = transactionDetailViewModel,
        onNavigateToAi = onNavigateToAi,
        onShowSnackbar = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
    )
}
