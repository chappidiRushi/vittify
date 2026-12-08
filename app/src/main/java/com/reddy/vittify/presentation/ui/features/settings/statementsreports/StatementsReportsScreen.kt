package com.reddy.vittify.presentation.ui.features.settings.statementsreports

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.feedback.VittifySnackbarHost
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.inputs.VittifyPickerField
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDatePickerDialog
import com.reddy.vittify.presentation.ui.features.settings.dataprivacy.DataPrivacyViewModel
import com.reddy.vittify.presentation.ui.features.settings.dataprivacy.PdfImportSheet
import com.reddy.vittify.presentation.ui.features.settings.dataprivacy.PdfProcessingDialog
import com.reddy.vittify.presentation.ui.features.settings.pdfreport.DateRangeOption
import com.reddy.vittify.presentation.ui.features.settings.pdfreport.PdfReportUiState
import com.reddy.vittify.presentation.ui.features.settings.pdfreport.PdfReportViewModel
import com.reddy.vittify.presentation.ui.features.settings.pdfreport.accountKey
import com.reddy.vittify.presentation.ui.features.settings.pdfreport.resolvedDateRange
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.collections.immutable.persistentListOf

private val REPORT_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault())

private enum class StatementsTab {
    EXPORT,
    IMPORT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatementsReportsScreen(
    onNavigateBack: () -> Unit,
    @Suppress("UNUSED_PARAMETER") blurEffects: Boolean = true,
    pdfReportViewModel: PdfReportViewModel = hiltViewModel(),
    dataPrivacyViewModel: DataPrivacyViewModel = hiltViewModel()
) {
    val reportUiState by pdfReportViewModel.uiState.collectAsStateWithLifecycle()
    val privacyUiState by dataPrivacyViewModel.uiState.collectAsStateWithLifecycle()
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var selectedTab by remember { mutableStateOf(StatementsTab.EXPORT) }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(dataPrivacyViewModel::analyzePdfStatement) }
    )

    LaunchedEffect(reportUiState.errorMessage) {
        reportUiState.errorMessage?.takeIf { it.isNotBlank() }?.let { message ->
            snackbarHostState.showSnackbar(message)
            pdfReportViewModel.dismissError()
        }
    }

    val tabOptions = persistentListOf(
        VittifySwitcherOption(StatementsTab.EXPORT, stringResource(R.string.export_report_tab)),
        VittifySwitcherOption(StatementsTab.IMPORT, stringResource(R.string.import_statement_tab))
    )

    VittifyScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { VittifySnackbarHost(snackbarHostState) },
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = stringResource(R.string.statements_reports_title),
                    showBackButton = true,
                    onBackClick = onNavigateBack
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                top = spacing.compact,
                bottom = (sizes.fabSize + spacing.hero)
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            item(key = "tab_switcher") {
                VittifySegmentedSwitcher(
                    options = tabOptions,
                    selected = selectedTab,
                    onSelect = { selectedTab = it },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item(key = "tab_content") {
                AnimatedContent(
                    targetState = selectedTab,
                    label = "statements_reports_tab"
                ) { tab ->
                    when (tab) {
                        StatementsTab.EXPORT -> ExportReportTab(
                            reportUiState = reportUiState,
                            onToggleAccount = pdfReportViewModel::toggleAccount,
                            onSelectAllAccounts = pdfReportViewModel::selectAllAccounts,
                            onDeselectAllAccounts = pdfReportViewModel::deselectAllAccounts,
                            onSelectDateRange = pdfReportViewModel::setDateRange,
                            onSelectCustomStartDate = pdfReportViewModel::setCustomStartDate,
                            onSelectCustomEndDate = pdfReportViewModel::setCustomEndDate,
                            onGeneratePdf = pdfReportViewModel::generatePdf,
                            onDownloadPdf = pdfReportViewModel::downloadPdf,
                            onSharePdf = pdfReportViewModel::sharePdf
                        )

                        StatementsTab.IMPORT -> ImportStatementTab(
                            onPickPdf = { pdfLauncher.launch(arrayOf("application/pdf")) }
                        )
                    }
                }
            }
        }
    }

    if (privacyUiState.isPdfProcessing || privacyUiState.pdfProcessingError != null) {
        PdfProcessingDialog(
            isVisible = privacyUiState.isPdfProcessing,
            error = privacyUiState.pdfProcessingError,
            onDismissError = dataPrivacyViewModel::dismissPdfImport
        )
    }

    privacyUiState.pdfAnalysisResult?.let { result ->
        PdfImportSheet(
            analysisResult = result,
            availableAccounts = privacyUiState.availableAccounts,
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ExportReportTab(
    reportUiState: PdfReportUiState,
    onToggleAccount: (String) -> Unit,
    onSelectAllAccounts: () -> Unit,
    onDeselectAllAccounts: () -> Unit,
    onSelectDateRange: (DateRangeOption) -> Unit,
    onSelectCustomStartDate: (java.time.LocalDate) -> Unit,
    onSelectCustomEndDate: (java.time.LocalDate) -> Unit,
    onGeneratePdf: () -> Unit,
    onDownloadPdf: () -> Unit,
    onSharePdf: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(spacing.standard)) {
        VittifyPlatter {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                VittifyCategoryBadge(
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.PictureAsPdf),
                    tone = VittifyBadgeTone.BLUE
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.micro)
                ) {
                    Text(
                        text = "Transaction Report PDF",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Branded summary with category breakdowns and full ledger",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            VittifySectionHeader(
                title = stringResource(R.string.title_accounts),
                trailingContent = if (reportUiState.accounts.isNotEmpty()) {
                    {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            VittifyButton(
                                text = stringResource(R.string.all),
                                onClick = onSelectAllAccounts,
                                variant = VittifyButtonVariant.Text,
                                size = VittifyButtonSize.Compact
                            )
                            VittifyButton(
                                text = "None",
                                onClick = onDeselectAllAccounts,
                                variant = VittifyButtonVariant.Text,
                                size = VittifyButtonSize.Compact
                            )
                        }
                    }
                } else {
                    null
                }
            )
            VittifyPlatter {
                if (reportUiState.accounts.isEmpty()) {
                    VittifyStateView(
                        title = stringResource(R.string.title_accounts),
                        message = "No accounts found yet.",
                        mode = VittifyStateMode.Empty,
                        icon = Icons.Rounded.AccountBalance
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                        verticalArrangement = Arrangement.spacedBy(spacing.tight),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        reportUiState.accounts.forEach { account ->
                            val key = account.accountKey()
                            val selected = key in reportUiState.selectedAccountKeys
                            VittifyChip(
                                label = "${account.bankName} •••${account.accountLast4}",
                                selected = selected,
                                variant = VittifyChipVariant.Filter,
                                leadingIcon = if (selected) Icons.Rounded.CheckCircle else null,
                                compact = true,
                                onClick = { onToggleAccount(key) }
                            )
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            VittifySectionHeader(title = "Date Range")
            VittifyPlatter {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                        verticalArrangement = Arrangement.spacedBy(spacing.tight),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        DateRangeOption.entries.forEach { option ->
                            val selected = reportUiState.dateRangeOption == option
                            VittifyChip(
                                label = option.label,
                                selected = selected,
                                variant = VittifyChipVariant.Filter,
                                leadingIcon = if (selected) Icons.Rounded.DateRange else null,
                                compact = true,
                                onClick = { onSelectDateRange(option) }
                            )
                        }
                    }

                    AnimatedVisibility(visible = reportUiState.dateRangeOption == DateRangeOption.CUSTOM) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                        ) {
                            VittifyPickerField(
                                label = "From",
                                value = reportUiState.customStartDate.format(REPORT_DATE_FORMATTER),
                                placeholder = stringResource(R.string.pick_a_date),
                                leadingIcon = Icons.Rounded.CalendarToday,
                                onClick = { pickingStartDate = true },
                                modifier = Modifier.weight(1f)
                            )
                            VittifyPickerField(
                                label = "To",
                                value = reportUiState.customEndDate.format(REPORT_DATE_FORMATTER),
                                placeholder = stringResource(R.string.pick_a_date),
                                leadingIcon = Icons.Rounded.CalendarToday,
                                onClick = { pickingEndDate = true },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        if (reportUiState.selectedAccountKeys.isNotEmpty()) {
            val (start, end) = remember(
                reportUiState.dateRangeOption,
                reportUiState.customStartDate,
                reportUiState.customEndDate
            ) {
                reportUiState.resolvedDateRange()
            }
            VittifyInlineBanner(
                title = "Report Preview",
                message = "${reportUiState.selectedAccountKeys.size} account(s) • ${start.format(REPORT_DATE_FORMATTER)} → ${end.format(REPORT_DATE_FORMATTER)}\nIncludes account summaries, category breakdown, and transaction ledger.",
                tone = VittifyBannerTone.Info,
                icon = Icons.Rounded.Description
            )
        }

        VittifyButton(
            text = if (reportUiState.isGenerating) {
                stringResource(R.string.pdf_generating)
            } else {
                stringResource(R.string.pdf_generate)
            },
            onClick = onGeneratePdf,
            variant = VittifyButtonVariant.Primary,
            size = VittifyButtonSize.Large,
            state = when {
                reportUiState.isGenerating -> VittifyButtonState.Loading
                reportUiState.selectedAccountKeys.isEmpty() -> VittifyButtonState.Disabled
                else -> VittifyButtonState.Default
            },
            leadingIcon = Icons.Rounded.Download,
            modifier = Modifier.fillMaxWidth()
        )

        AnimatedVisibility(visible = reportUiState.generatedFile != null) {
            reportUiState.generatedFile?.let { file ->
                VittifyInlineBanner(
                    title = "PDF Ready",
                    message = file.name,
                    tone = VittifyBannerTone.Success,
                    icon = Icons.Rounded.CheckCircle,
                    primaryActionLabel = "Share",
                    onPrimaryAction = onSharePdf,
                    secondaryActionLabel = "Download",
                    onSecondaryAction = onDownloadPdf
                )
            }
        }
    }

    if (pickingStartDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = reportUiState.customStartDate
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        )
        VittifyDatePickerDialog(
            state = state,
            onConfirm = {
                state.selectedDateMillis?.let { millis ->
                    val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                    onSelectCustomStartDate(picked)
                }
                pickingStartDate = false
            },
            onDismiss = { pickingStartDate = false }
        )
    }

    if (pickingEndDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = reportUiState.customEndDate
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        )
        VittifyDatePickerDialog(
            state = state,
            onConfirm = {
                state.selectedDateMillis?.let { millis ->
                    val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                    onSelectCustomEndDate(picked)
                }
                pickingEndDate = false
            },
            onDismiss = { pickingEndDate = false }
        )
    }
}

@Composable
private fun ImportStatementTab(
    onPickPdf: () -> Unit
) {
    val spacing = VittifyTheme.spacing

    VittifyPlatter {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.compact),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            VittifyCategoryBadge(
                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.PictureAsPdf),
                tone = VittifyBadgeTone.BLUE
            )
            Text(
                text = stringResource(R.string.import_pdf_statement),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.import_pdf_statement_sub),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            VittifyButton(
                text = "Select PDF Statement",
                onClick = onPickPdf,
                variant = VittifyButtonVariant.Primary,
                size = VittifyButtonSize.Large,
                leadingIcon = Icons.Rounded.FileDownload,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
