package com.reddy.vittify.presentation.ui.features.settings.dataprivacy

import androidx.compose.runtime.Immutable
import com.reddy.parser.core.ParsedTransaction
import com.reddy.vittify.data.backup.BackupConfiguration
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import java.io.File

/**
 * Holds the result of the PDF analysis phase.
 */
@Immutable
data class PdfAnalysisResult(
    val pendingTransactions: ImmutableList<ParsedTransaction>,
    val transactionItems: ImmutableList<PdfTransactionImportItem>,
    val transactionCount: Int,
    val accountMatches: ImmutableList<PdfAccountMatch>
)

/**
 * Wrapper for a parsed transaction with enrichment for the import review process.
 */
@Immutable
data class PdfTransactionImportItem(
    val parsed: ParsedTransaction,
    val duplicateMatch: TransactionEntity? = null,
    val initialDecision: TransactionImportDecision = if (duplicateMatch != null) {
        TransactionImportDecision.SKIP
    } else {
        TransactionImportDecision.IMPORT_NEW
    }
)

/**
 * User's decision for a specific transaction being imported.
 */
enum class TransactionImportDecision { IMPORT_NEW, SKIP, OVERRIDE_EXISTING }

/**
 * Decision options for how to handle an account found in a PDF.
 */
@Immutable
data class PdfAccountMatch(
    val last4: String,
    val bankNameInPdf: String,
    val existingAccount: AccountBalanceEntity?
) {
    val hasExistingMatch: Boolean get() = existingAccount != null
}

/**
 * User's decision for each account found in the PDF.
 */
enum class AccountImportDecision { MERGE_WITH_EXISTING, CREATE_NEW }

/**
 * UI State for the Data & Privacy settings screen.
 */
@Immutable
data class DataPrivacyUiState(
    val importExportMessage: String? = null,
    val exportedBackupFile: File? = null,
    val backupConfiguration: BackupConfiguration = BackupConfiguration(),
    val isPdfProcessing: Boolean = false,
    val pdfAnalysisResult: PdfAnalysisResult? = null,
    val pdfProcessingError: String? = null,
    val hasNewAccountsCreated: Boolean = false,
    val availableAccounts: ImmutableList<AccountBalanceEntity> = persistentListOf()
)
