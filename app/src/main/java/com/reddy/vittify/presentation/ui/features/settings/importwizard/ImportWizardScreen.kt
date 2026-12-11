package com.reddy.vittify.presentation.ui.features.settings.importwizard

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.data.backup.importwizard.ImportSource
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLoadingIndicator
import com.reddy.vittify.presentation.ui.components.feedback.VittifySnackbarHost
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStepProgressBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.features.settings.importwizard.steps.BankAccountsPreviewStep
import com.reddy.vittify.presentation.ui.features.settings.importwizard.steps.CategoriesPreviewStep
import com.reddy.vittify.presentation.ui.features.settings.importwizard.steps.ImportProgressStep
import com.reddy.vittify.presentation.ui.features.settings.importwizard.steps.ImportSuccessStep
import com.reddy.vittify.presentation.ui.features.settings.importwizard.steps.ImportSummaryStep
import com.reddy.vittify.presentation.ui.features.settings.importwizard.steps.SourceSelectionStep
import com.reddy.vittify.presentation.ui.features.settings.importwizard.steps.SubscriptionsPreviewStep
import com.reddy.vittify.presentation.ui.features.settings.importwizard.steps.TransactionsPreviewStep
import com.reddy.vittify.presentation.ui.features.settings.importwizard.steps.WipeWarningStep
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportWizardScreen(
    onNavigateBack: () -> Unit,
    onNavigateHome: () -> Unit,
    onNavigateAccounts: () -> Unit,
    onNavigateAudit: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ImportWizardViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val spacing = VittifyTheme.spacing
    val motion = VittifyTheme.motion
    val elevation = VittifyTheme.elevation

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri -> uri?.let { viewModel.parseSelectedFile(it) } }
    )

    val excelExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
        onResult = { uri -> uri?.let { viewModel.downloadExcelTemplate(it) } }
    )

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
        onResult = { uri -> uri?.let { viewModel.downloadCsvTemplate(it) } }
    )

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    LaunchedEffect(uiState.infoMessage) {
        uiState.infoMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    BackHandler {
        if (uiState.currentStep == ImportWizardStep.SELECT_SOURCE || uiState.currentStep == ImportWizardStep.SUCCESS) {
            onNavigateBack()
        } else if (uiState.currentStep != ImportWizardStep.IMPORTING) {
            viewModel.goToPreviousStep()
        }
    }

    val totalSteps = if (uiState.subscriptions.isNotEmpty()) 6 else 5
    val currentStepNumber = when (uiState.currentStep) {
        ImportWizardStep.SELECT_SOURCE -> 1
        ImportWizardStep.WARNING, ImportWizardStep.PARSING -> 2
        ImportWizardStep.PREVIEW_BANKS -> 3
        ImportWizardStep.PREVIEW_CATEGORIES -> 4
        ImportWizardStep.PREVIEW_SUBSCRIPTIONS -> 5
        ImportWizardStep.PREVIEW_TRANSACTIONS,
        ImportWizardStep.PREVIEW_SUMMARY,
        ImportWizardStep.IMPORTING,
        ImportWizardStep.SUCCESS -> totalSteps
    }

    VittifyScreenScaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { VittifySnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                VittifyStepProgressBar(
                    currentStep = currentStepNumber,
                    totalSteps = totalSteps,
                    stepTitle = uiState.currentStep.title,
                    leadingAction = if (uiState.currentStep != ImportWizardStep.SELECT_SOURCE && uiState.currentStep != ImportWizardStep.IMPORTING) {
                        {
                            VittifyIconButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                                variant = VittifyIconButtonVariant.Tonal,
                                onClick = viewModel::goToPreviousStep
                            )
                        }
                    } else null,
                    trailingAction = {
                        VittifyIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Close",
                            variant = VittifyIconButtonVariant.Tonal,
                            onClick = onNavigateBack
                        )
                    }
                )
            }
        },
        bottomBar = {
            if (isStepInPreviewMode(uiState.currentStep)) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    tonalElevation = elevation.card,
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.standard, vertical = spacing.compact),
                        horizontalArrangement = Arrangement.spacedBy(spacing.compact),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VittifyButton(
                            text = stringResource(R.string.back),
                            variant = VittifyButtonVariant.Tonal,
                            size = VittifyButtonSize.Medium,
                            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
                            onClick = viewModel::goToPreviousStep,
                            modifier = Modifier.weight(1f)
                        )
                        VittifyButton(
                            text = "Next Step",
                            variant = VittifyButtonVariant.Primary,
                            size = VittifyButtonSize.Medium,
                            trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                            onClick = viewModel::goToNextStep,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        AnimatedContent(
            targetState = uiState.currentStep,
            transitionSpec = {
                if (motion.reducedMotion) {
                    fadeIn().togetherWith(fadeOut())
                } else if (targetState.stepNumber > initialState.stepNumber) {
                    (slideInHorizontally { it / 3 } + fadeIn()).togetherWith(slideOutHorizontally { -it / 3 } + fadeOut())
                } else {
                    (slideInHorizontally { -it / 3 } + fadeIn()).togetherWith(slideOutHorizontally { it / 3 } + fadeOut())
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            label = "wizard_step_content"
        ) { step ->
            when (step) {
                ImportWizardStep.SELECT_SOURCE -> {
                    SourceSelectionStep(
                        onSelectSource = viewModel::selectSource,
                        onDownloadExcelTemplate = { excelExportLauncher.launch("vittify_template.xlsx") },
                        onDownloadCsvTemplate = { csvExportLauncher.launch("vittify_template.csv") }
                    )
                }

                ImportWizardStep.WARNING -> {
                    WipeWarningStep(
                        source = uiState.selectedSource ?: ImportSource.VITTIFY,
                        onProceed = { filePickerLauncher.launch("*/*") },
                        onCancel = viewModel::goToPreviousStep
                    )
                }

                ImportWizardStep.PARSING -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(spacing.standard)
                        ) {
                            VittifyLoadingIndicator()
                            Text(
                                text = "Reading and analyzing file...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                ImportWizardStep.PREVIEW_BANKS -> {
                    BankAccountsPreviewStep(
                        accounts = uiState.accounts,
                        rangeTracker = uiState.rangeTrackerBanks,
                        onToggleAccount = viewModel::toggleAccount,
                        onSelectAll = viewModel::selectAllAccounts,
                        onDeselectAll = viewModel::deselectAllAccounts,
                        onApplyRange = viewModel::applyRangeSelectionAccounts,
                        onUpdateAccount = viewModel::updateAccount
                    )
                }

                ImportWizardStep.PREVIEW_CATEGORIES -> {
                    CategoriesPreviewStep(
                        categories = uiState.categories,
                        existingAppCategories = uiState.existingCategories,
                        subcategoriesMap = uiState.subcategoriesMap,
                        rangeTracker = uiState.rangeTrackerCategories,
                        onToggleCategory = viewModel::toggleCategory,
                        onSelectAll = viewModel::selectAllCategories,
                        onDeselectAll = viewModel::deselectAllCategories,
                        onApplyRange = viewModel::applyRangeSelectionCategories,
                        onMapCategorySelection = viewModel::mapCategorySelection,
                        onToggleCreateAsNew = viewModel::toggleCreateCategoryAsNew
                    )
                }

                ImportWizardStep.PREVIEW_SUBSCRIPTIONS -> {
                    SubscriptionsPreviewStep(
                        subscriptions = uiState.subscriptions,
                        rangeTracker = uiState.rangeTrackerSubscriptions,
                        onToggleSubscription = viewModel::toggleSubscription,
                        onSelectAll = viewModel::selectAllSubscriptions,
                        onDeselectAll = viewModel::deselectAllSubscriptions,
                        onApplyRange = viewModel::applyRangeSelectionSubscriptions
                    )
                }

                ImportWizardStep.PREVIEW_TRANSACTIONS -> {
                    TransactionsPreviewStep(
                        transactions = uiState.transactions,
                        accounts = uiState.selectedAccounts,
                        rangeTracker = uiState.rangeTrackerTransactions,
                        hasUnmappedTransactions = uiState.hasUnmappedTransactions,
                        unmappedTransactionsCount = uiState.unmappedTransactionsCount,
                        onToggleTransaction = viewModel::toggleTransaction,
                        onSelectAll = viewModel::selectAllTransactions,
                        onDeselectAll = viewModel::deselectAllTransactions,
                        onApplyRange = viewModel::applyRangeSelectionTransactions,
                        onMapAccount = viewModel::mapTransactionAccount,
                        onMapToAccount = viewModel::mapTransactionToAccount,
                        onBulkMapUnmapped = viewModel::bulkMapUnmappedTransactions
                    )
                }

                ImportWizardStep.PREVIEW_SUMMARY -> {
                    ImportSummaryStep(
                        source = uiState.selectedSource,
                        accountsCount = uiState.selectedAccountsCount,
                        categoriesCount = uiState.selectedCategoriesCount,
                        newCategoriesCount = uiState.newCategoriesCount,
                        subscriptionsCount = uiState.selectedSubscriptionsCount,
                        transactionsCount = uiState.selectedTransactionsCount,
                        onStartImport = viewModel::executeImport
                    )
                }

                ImportWizardStep.IMPORTING -> {
                    ImportProgressStep(
                        progressFraction = uiState.importProgressFraction,
                        statusMessage = uiState.importProgressMessage
                    )
                }

                ImportWizardStep.SUCCESS -> {
                    ImportSuccessStep(
                        accountsCount = uiState.importedAccountsCount,
                        categoriesCount = uiState.importedCategoriesCount,
                        subscriptionsCount = uiState.importedSubscriptionsCount,
                        transactionsCount = uiState.importedTransactionsCount,
                        onNavigateHome = onNavigateHome,
                        onNavigateAccounts = onNavigateAccounts,
                        onNavigateAudit = onNavigateAudit
                    )
                }
            }
        }
    }
}

private fun isStepInPreviewMode(step: ImportWizardStep): Boolean =
    step == ImportWizardStep.PREVIEW_BANKS ||
        step == ImportWizardStep.PREVIEW_CATEGORIES ||
        step == ImportWizardStep.PREVIEW_SUBSCRIPTIONS ||
        step == ImportWizardStep.PREVIEW_TRANSACTIONS
