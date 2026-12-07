package com.reddy.vittify.presentation.ui.features.settings.pdfreport

import android.content.Context
import android.content.Intent
import android.os.Environment
import android.util.Log
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.pdf.TransactionPdfGenerator
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.TransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class PdfReportViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val accountBalanceRepository: AccountBalanceRepository,
    private val transactionRepository: TransactionRepository,
    private val pdfGenerator: TransactionPdfGenerator
) : ViewModel() {

    private val _uiState = MutableStateFlow(PdfReportUiState())
    val uiState: StateFlow<PdfReportUiState> = _uiState.asStateFlow()

    init {
        loadAccounts()
    }

    private fun loadAccounts() {
        viewModelScope.launch(Dispatchers.IO) {
            val accounts = accountBalanceRepository.getAllLatestBalances().first()
            val allKeys = accounts.map { it.accountKey() }.toImmutableSet()
            _uiState.update {
                it.copy(
                    accounts = accounts.toImmutableList(),
                    selectedAccountKeys = allKeys
                )
            }
        }
    }

    fun toggleAccount(key: String) {
        _uiState.update { state ->
            val updated = if (key in state.selectedAccountKeys) {
                state.selectedAccountKeys - key
            } else {
                state.selectedAccountKeys + key
            }
            state.copy(selectedAccountKeys = updated.toImmutableSet())
        }
    }

    fun selectAllAccounts() {
        _uiState.update { state ->
            state.copy(
                selectedAccountKeys = state.accounts.map { it.accountKey() }.toImmutableSet()
            )
        }
    }

    fun deselectAllAccounts() {
        _uiState.update { it.copy(selectedAccountKeys = persistentSetOf()) }
    }

    fun setDateRange(option: DateRangeOption) {
        _uiState.update { it.copy(dateRangeOption = option) }
    }

    fun setCustomStartDate(date: LocalDate) {
        _uiState.update { state ->
            val adjustedEnd = if (state.customEndDate.isBefore(date)) date else state.customEndDate
            state.copy(customStartDate = date, customEndDate = adjustedEnd)
        }
    }

    fun setCustomEndDate(date: LocalDate) {
        _uiState.update { state ->
            val adjustedStart = if (date.isBefore(state.customStartDate)) date else state.customStartDate
            state.copy(customStartDate = adjustedStart, customEndDate = date)
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun generatePdf() {
        val state = _uiState.value
        if (state.selectedAccountKeys.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Please select at least one account.") }
            return
        }
        _uiState.update { it.copy(isGenerating = true, errorMessage = null) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val (startDate, endDate) = state.resolvedDateRange()
                val selectedAccounts = state.accounts.filter { it.accountKey() in state.selectedAccountKeys }

                val allTx = transactionRepository.getTransactionsBetweenDates(startDate, endDate).first()
                val filteredTx = allTx.filter { tx ->
                    (selectedAccounts.any { acc -> acc.id == tx.accountId } || tx.accountId == null) &&
                        tx.transactionType != TransactionType.BALANCE_UPDATE
                }

                val outputDir = File(context.cacheDir, "pdf_reports").also { it.mkdirs() }
                val fileName = "vittify_report_${System.currentTimeMillis()}.pdf"
                val outputFile = File(outputDir, fileName)

                pdfGenerator.generate(
                    outputFile = outputFile,
                    accounts = selectedAccounts,
                    transactions = filteredTx,
                    startDate = startDate,
                    endDate = endDate,
                    reportTitle = "Transaction Report"
                )

                _uiState.update { it.copy(isGenerating = false, generatedFile = outputFile) }
            } catch (e: Exception) {
                Log.e("PdfReportViewModel", "PDF generation failed", e)
                _uiState.update {
                    it.copy(isGenerating = false, errorMessage = "Failed to generate PDF: ${e.message}")
                }
            }
        }
    }

    fun sharePdf() {
        val file = _uiState.value.generatedFile ?: return
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Vittify Transaction Report")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(
                Intent.createChooser(intent, "Share Report").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        } catch (e: Exception) {
            Log.e("PdfReportViewModel", "Share failed", e)
            _uiState.update { it.copy(errorMessage = "Could not share PDF: ${e.message}") }
        }
    }

    fun downloadPdf() {
        val file = _uiState.value.generatedFile ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val destFile = File(downloadsDir, file.name)
                file.copyTo(destFile, overwrite = true)
                _uiState.update { it.copy(errorMessage = "PDF downloaded to Downloads folder") }
            } catch (e: Exception) {
                Log.e("PdfReportViewModel", "Download failed", e)
                _uiState.update { it.copy(errorMessage = "Could not download PDF: ${e.message}") }
            }
        }
    }
}
