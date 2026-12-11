package com.reddy.vittify.presentation.ui.features.settings.pdfreport

import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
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
import java.time.format.DateTimeFormatter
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

    companion object {
        private val FILE_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd-MM-yyyy")
    }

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

    fun setGroupingMode(mode: PdfGroupingMode) {
        _uiState.update { it.copy(groupingMode = mode) }
    }

    fun setSortOrder(order: PdfSortOrder) {
        _uiState.update { it.copy(sortOrder = order) }
    }

    fun setTransactionTypeFilter(filter: PdfTransactionTypeFilter) {
        _uiState.update { it.copy(transactionTypeFilter = filter) }
    }

    fun setIncludeCategoryChart(include: Boolean) {
        _uiState.update { it.copy(includeCategoryChart = include) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun clearDownloadResult(resultId: Long? = null) {
        _uiState.update { state ->
            if (resultId == null || state.downloadResult?.id == resultId) {
                state.copy(downloadResult = null)
            } else {
                state
            }
        }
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
                val selectedIds = selectedAccounts.map { it.id }.toSet()
                val selectedLast4s = selectedAccounts.map { it.accountLast4 }.toSet()

                val allTx = transactionRepository.getTransactionsBetweenDates(startDate, endDate).first()
                val filteredTx = allTx.filter { tx ->
                    val belongsToSelected = (tx.accountId != null && tx.accountId in selectedIds) ||
                        (tx.transactionType == TransactionType.TRANSFER &&
                            (tx.fromAccount in selectedLast4s || tx.toAccount in selectedLast4s)) ||
                        tx.accountId == null
                    belongsToSelected &&
                        tx.transactionType != TransactionType.BALANCE_UPDATE &&
                        state.transactionTypeFilter.matches(tx.transactionType)
                }

                val outputDir = File(context.cacheDir, "pdf_reports").also { it.mkdirs() }
                val defaultDate = LocalDate.now().format(FILE_DATE_FORMATTER)
                val fileName = "vittify_report_${defaultDate}.pdf"
                val outputFile = File(outputDir, fileName)

                pdfGenerator.generate(
                    outputFile = outputFile,
                    accounts = selectedAccounts,
                    transactions = filteredTx,
                    startDate = startDate,
                    endDate = endDate,
                    reportTitle = if (state.groupingMode == PdfGroupingMode.BY_ACCOUNT) {
                        "Account Statement"
                    } else {
                        "Transaction Report"
                    },
                    groupingMode = state.groupingMode,
                    sortOrder = state.sortOrder,
                    includeCategoryChart = state.includeCategoryChart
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

    fun renameGeneratedFile(rawName: String) {
        val currentFile = _uiState.value.generatedFile ?: return
        val sanitized = rawName
            .trim()
            .removeSuffix(".pdf")
            .removeSuffix(".PDF")
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .trim()
        if (sanitized.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter a valid file name.") }
            return
        }
        val targetFile = File(currentFile.parentFile, "$sanitized.pdf")
        if (targetFile.absolutePath == currentFile.absolutePath) return

        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (targetFile.exists()) targetFile.delete()
                val renamed = currentFile.renameTo(targetFile)
                if (renamed) {
                    _uiState.update { it.copy(generatedFile = targetFile) }
                } else {
                    currentFile.copyTo(targetFile, overwrite = true)
                    currentFile.delete()
                    _uiState.update { it.copy(generatedFile = targetFile) }
                }
            } catch (e: Exception) {
                Log.e("PdfReportViewModel", "Rename failed", e)
                _uiState.update { it.copy(errorMessage = "Could not rename PDF: ${e.message}") }
            }
        }
    }

    fun openPdf() {
        val file = _uiState.value.generatedFile ?: return
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(
                Intent.createChooser(intent, "Open PDF").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        } catch (e: Exception) {
            Log.e("PdfReportViewModel", "Open PDF failed", e)
            _uiState.update { it.copy(errorMessage = "No PDF viewer app found to open this file.") }
        }
    }

    fun sharePdf() {
        val file = _uiState.value.generatedFile ?: return
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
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
                val savedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, file.name)
                        put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    if (uri != null) {
                        resolver.openOutputStream(uri)?.use { out ->
                            file.inputStream().use { input -> input.copyTo(out) }
                        }
                        values.clear()
                        values.put(MediaStore.Downloads.IS_PENDING, 0)
                        resolver.update(uri, values, null, null)
                    }
                    uri
                } else {
                    @Suppress("DEPRECATION")
                    val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    downloadsDir.mkdirs()
                    val destFile = File(downloadsDir, file.name)
                    file.copyTo(destFile, overwrite = true)
                    MediaScannerConnection.scanFile(context, arrayOf(destFile.absolutePath), arrayOf("application/pdf"), null)
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", destFile)
                }

                _uiState.update {
                    it.copy(
                        downloadResult = PdfDownloadResult(
                            fileName = file.name,
                            contentUri = savedUri
                        )
                    )
                }
            } catch (e: Exception) {
                Log.e("PdfReportViewModel", "Download failed", e)
                _uiState.update { it.copy(errorMessage = "Could not download PDF: ${e.message}") }
            }
        }
    }

    fun openDownloadsInFiles(contentUri: Uri? = null) {
        try {
            val downloadsIntent = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (downloadsIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(downloadsIntent)
                return
            }
            if (contentUri != null) {
                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(contentUri, "application/pdf")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(viewIntent)
            }
        } catch (e: Exception) {
            Log.e("PdfReportViewModel", "Open Files failed", e)
            _uiState.update { it.copy(errorMessage = "Could not open Files app.") }
        }
    }
}
