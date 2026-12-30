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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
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
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherStyle
import com.reddy.vittify.presentation.ui.components.feedback.VittifySnackbarHost
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceSwitch
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.inputs.VittifyPickerField
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDatePickerDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.features.settings.dataprivacy.DataPrivacyViewModel
import com.reddy.vittify.presentation.ui.features.settings.dataprivacy.PdfImportSheet
import com.reddy.vittify.presentation.ui.features.settings.dataprivacy.PdfProcessingDialog
import com.reddy.vittify.presentation.ui.features.settings.pdfreport.DateRangeOption
import com.reddy.vittify.presentation.ui.features.settings.pdfreport.PdfGroupingMode
import com.reddy.vittify.presentation.ui.features.settings.pdfreport.PdfReportUiState
import com.reddy.vittify.presentation.ui.features.settings.pdfreport.PdfReportViewModel
import com.reddy.vittify.presentation.ui.features.settings.pdfreport.PdfSortOrder
import com.reddy.vittify.presentation.ui.features.settings.pdfreport.PdfTransactionTypeFilter
import com.reddy.vittify.presentation.ui.features.settings.pdfreport.accountKey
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
internal fun ExportReportTab(
    reportUiState: PdfReportUiState,
    onToggleAccount: (String) -> Unit,
    onSelectAllAccounts: () -> Unit,
    onDeselectAllAccounts: () -> Unit,
    onSelectDateRange: (DateRangeOption) -> Unit,
    onSelectCustomStartDate: (java.time.LocalDate) -> Unit,
    onSelectCustomEndDate: (java.time.LocalDate) -> Unit,
    onSelectGroupingMode: (PdfGroupingMode) -> Unit,
    onSelectSortOrder: (PdfSortOrder) -> Unit,
    onSelectTransactionTypeFilter: (PdfTransactionTypeFilter) -> Unit,
    onToggleCategoryChart: (Boolean) -> Unit,
    onGeneratePdf: () -> Unit,
    onRenamePdf: (String) -> Unit,
    onOpenPdf: () -> Unit,
    onDownloadPdf: () -> Unit,
    onSharePdf: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val colors = VittifyTheme.colors
    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }

    val groupingOptions = remember {
        persistentListOf(
            VittifySwitcherOption(PdfGroupingMode.BY_ACCOUNT, PdfGroupingMode.BY_ACCOUNT.label, Icons.Rounded.AccountBalance),
            VittifySwitcherOption(PdfGroupingMode.BY_DATE, PdfGroupingMode.BY_DATE.label, Icons.Rounded.CalendarMonth)
        )
    }

    val sortOptions = remember {
        persistentListOf(
            VittifySwitcherOption(PdfSortOrder.DESCENDING, PdfSortOrder.DESCENDING.label, Icons.Rounded.ArrowDownward),
            VittifySwitcherOption(PdfSortOrder.ASCENDING, PdfSortOrder.ASCENDING.label, Icons.Rounded.ArrowUpward)
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(spacing.standard)) {
        // Hero Header Platter
        VittifyPlatter(
            shape = VittifyTheme.shapes.hero,
            containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                VittifyCategoryBadge(
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.PictureAsPdf),
                    tone = VittifyBadgeTone.BLUE,
                    badgeSize = sizes.settingsBadge,
                    iconSize = sizes.iconLg
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.hairline)
                ) {
                    Text(
                        text = "Export Statement PDF",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Generate bank-style statements with Debit, Credit & Balance columns or chronological ledgers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Accounts Selection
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
            VittifyPlatter(shape = VittifyTheme.shapes.hero) {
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

        // Date Range
        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            VittifySectionHeader(title = "Date Range")
            VittifyPlatter(shape = VittifyTheme.shapes.hero) {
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

        // Layout, Ordering & Filters
        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            VittifySectionHeader(title = "Statement Layout & Filters")
            VittifyPlatter(shape = VittifyTheme.shapes.hero) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
                        Text(
                            text = "Group Transactions",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        VittifySegmentedSwitcher(
                            options = groupingOptions,
                            selected = reportUiState.groupingMode,
                            onSelect = onSelectGroupingMode,
                            style = VittifySwitcherStyle.Standard
                        )
                        Text(
                            text = if (reportUiState.groupingMode == PdfGroupingMode.BY_ACCOUNT) {
                                "Each account displays its own summary followed by Debit, Credit & Balance rows."
                            } else {
                                "All transactions combined in a single chronological ledger."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    VittifyHorizontalDivider()

                    Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
                        Text(
                            text = "Date Order",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        VittifySegmentedSwitcher(
                            options = sortOptions,
                            selected = reportUiState.sortOrder,
                            onSelect = onSelectSortOrder,
                            style = VittifySwitcherStyle.Compact
                        )
                    }

                    VittifyHorizontalDivider()

                    Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
                        Text(
                            text = "Transaction Types",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                            verticalArrangement = Arrangement.spacedBy(spacing.tight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            PdfTransactionTypeFilter.entries.forEach { filter ->
                                VittifyChip(
                                    label = filter.label,
                                    selected = reportUiState.transactionTypeFilter == filter,
                                    variant = VittifyChipVariant.Filter,
                                    compact = true,
                                    onClick = { onSelectTransactionTypeFilter(filter) }
                                )
                            }
                        }
                    }

                    VittifyHorizontalDivider()

                    VittifyPreferenceSwitch(
                        title = "Category Chart",
                        subtitle = "Include spending distribution donut chart page",
                        checked = reportUiState.includeCategoryChart,
                        onCheckedChange = onToggleCategoryChart,
                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.PieChart),
                        badgeTone = VittifyBadgeTone.PURPLE
                    )
                }
            }
        }

        // Primary Generate CTA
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
            leadingIcon = Icons.Rounded.PictureAsPdf,
            modifier = Modifier.fillMaxWidth()
        )

        // PDF Ready Result Card with Editable Filename + Open / Download / Share
        AnimatedVisibility(visible = reportUiState.generatedFile != null) {
            reportUiState.generatedFile?.let { file ->
                VittifyPlatter(
                    shape = VittifyTheme.shapes.hero,
                    containerColor = colors.successContainer.copy(alpha = 0.35f)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                        ) {
                            VittifyCategoryBadge(
                                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.CheckCircle),
                                tone = VittifyBadgeTone.GREEN,
                                badgeSize = sizes.categoryBadge,
                                iconSize = sizes.iconMd
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "PDF Ready",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = file.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            VittifyIconButton(
                                icon = Icons.Rounded.Edit,
                                contentDescription = "Rename PDF",
                                variant = VittifyIconButtonVariant.Tonal,
                                onClick = { showRenameDialog = true }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                        ) {
                            VittifyButton(
                                text = "Open",
                                onClick = onOpenPdf,
                                variant = VittifyButtonVariant.Tonal,
                                size = VittifyButtonSize.Compact,
                                leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                                modifier = Modifier.weight(1f)
                            )
                            VittifyButton(
                                text = "Save",
                                onClick = onDownloadPdf,
                                variant = VittifyButtonVariant.Tonal,
                                size = VittifyButtonSize.Compact,
                                leadingIcon = Icons.Rounded.Download,
                                modifier = Modifier.weight(1f)
                            )
                            VittifyButton(
                                text = "Share",
                                onClick = onSharePdf,
                                variant = VittifyButtonVariant.Primary,
                                size = VittifyButtonSize.Compact,
                                leadingIcon = Icons.Rounded.Share,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog && reportUiState.generatedFile != null) {
        val currentName = reportUiState.generatedFile.nameWithoutExtension
        var editedName by remember(currentName) { mutableStateOf(currentName) }
        VittifyDialog(
            title = "Rename PDF",
            tone = VittifyDialogTone.Info,
            icon = Icons.Rounded.Edit,
            confirmLabel = stringResource(R.string.save),
            dismissLabel = stringResource(R.string.cancel),
            onDismiss = { showRenameDialog = false },
            onConfirm = {
                onRenamePdf(editedName)
                showRenameDialog = false
            }
        ) {
            VittifyTextField(
                value = editedName,
                onValueChange = { editedName = it },
                label = "File name",
                placeholder = "vittify_report_08-12-2026",
                singleLine = true,
                suffix = ".pdf"
            )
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

    VittifyPlatter(shape = VittifyTheme.shapes.hero) {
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
