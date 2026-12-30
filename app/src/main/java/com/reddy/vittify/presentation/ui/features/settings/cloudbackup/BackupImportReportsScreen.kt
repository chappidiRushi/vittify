package com.reddy.vittify.presentation.ui.features.settings.cloudbackup

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.reddy.vittify.presentation.ui.features.settings.dataprivacy.DataPrivacyViewModel
import com.reddy.vittify.presentation.ui.features.settings.pdfreport.PdfReportViewModel

@Composable
fun BackupImportReportsScreen(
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
    BackupSyncScreen(
        onNavigateBack = onNavigateBack,
        targetOptionId = targetOptionId,
        initialTab = initialTab,
        onNavigateToAccounts = onNavigateToAccounts,
        onNavigateToImportWizard = onNavigateToImportWizard,
        onRestoreSuccess = onRestoreSuccess,
        viewModel = viewModel,
        dataPrivacyViewModel = dataPrivacyViewModel,
        pdfReportViewModel = pdfReportViewModel
    )
}
