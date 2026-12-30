package com.reddy.vittify.presentation.ui.features.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.model.canDeleteOwnerRecord
import com.reddy.vittify.data.sync.model.canEditOwnerRecord
import com.reddy.vittify.data.sync.model.coupleViewState
import com.reddy.vittify.data.sync.model.filterByViewMode
import com.reddy.vittify.data.sync.model.isLocalOwnerRecord
import com.reddy.vittify.data.sync.model.isPartnerOwnerRecord
import com.reddy.vittify.domain.model.BalanceCalculator
import com.reddy.vittify.domain.usecase.AddTransactionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDateTime
import javax.inject.Inject

typealias LedgerRow = com.reddy.vittify.domain.model.LedgerRow
typealias DuplicateGroup = com.reddy.vittify.data.model.DuplicateTransactionGroup

data class AccountAuditUiState(
    val isLoading: Boolean = true,
    val accountId: String = "",
    val bankName: String = "",
    val accountLast4: String = "",
    val currency: String = "INR",
    val isCreditCard: Boolean = false,
    val creditLimit: BigDecimal? = null,
    val initialBalance: BigDecimal = BigDecimal.ZERO,
    val currentBalance: BigDecimal = BigDecimal.ZERO,
    val expectedBalance: BigDecimal = BigDecimal.ZERO,
    val discrepancy: BigDecimal = BigDecimal.ZERO,
    val isHealthy: Boolean = true,
    val totalIncome: BigDecimal = BigDecimal.ZERO,
    val totalExpenses: BigDecimal = BigDecimal.ZERO,
    val totalTransfersIn: BigDecimal = BigDecimal.ZERO,
    val totalTransfersOut: BigDecimal = BigDecimal.ZERO,
    val transactionCount: Int = 0,
    val duplicateSuspects: List<DuplicateGroup> = emptyList(),
    val allTransactions: List<TransactionEntity> = emptyList(),
    /** Chronological (oldest → newest) bank-statement rows with running balance. */
    val ledgerRows: List<LedgerRow> = emptyList(),
    val flaggedMissingCount: Int = 0,
    val canEdit: Boolean = true,
    val canDelete: Boolean = true,
    val successMessage: String? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class AccountAuditViewModel private constructor(
    private val transactionRepository: TransactionRepository,
    private val accountBalanceRepository: AccountBalanceRepository,
    private val addTransactionUseCase: AddTransactionUseCase,
    private val currencyConversionService: CurrencyConversionService,
    private val p2pPreferences: P2pSyncPreferencesRepository?,
    @Suppress("UNUSED_PARAMETER") constructorMarker: Unit
) : ViewModel() {

    @Inject
    constructor(
        transactionRepository: TransactionRepository,
        accountBalanceRepository: AccountBalanceRepository,
        addTransactionUseCase: AddTransactionUseCase,
        currencyConversionService: CurrencyConversionService,
        p2pPreferences: P2pSyncPreferencesRepository
    ) : this(
        transactionRepository = transactionRepository,
        accountBalanceRepository = accountBalanceRepository,
        addTransactionUseCase = addTransactionUseCase,
        currencyConversionService = currencyConversionService,
        p2pPreferences = p2pPreferences,
        constructorMarker = Unit
    )

    constructor(
        transactionRepository: TransactionRepository,
        accountBalanceRepository: AccountBalanceRepository,
        addTransactionUseCase: AddTransactionUseCase,
        currencyConversionService: CurrencyConversionService
    ) : this(
        transactionRepository = transactionRepository,
        accountBalanceRepository = accountBalanceRepository,
        addTransactionUseCase = addTransactionUseCase,
        currencyConversionService = currencyConversionService,
        p2pPreferences = null,
        constructorMarker = Unit
    )

    private val _uiState = MutableStateFlow(AccountAuditUiState())
    val uiState: StateFlow<AccountAuditUiState> = _uiState.asStateFlow()

    private suspend fun resolveTargetAccount(
        accountId: String?,
        bankName: String,
        accountLast4: String
    ): AccountBalanceEntity? {
        if (!accountId.isNullOrBlank()) {
            return accountBalanceRepository.getAccountById(accountId)
        }
        val allAccounts = accountBalanceRepository.getAllLatestBalances().first()
        val prefs = p2pPreferences
        val scopedAccounts = if (prefs != null) {
            val coupleState = prefs.coupleViewState.first()
            allAccounts.filterByViewMode(
                coupleState.viewMode,
                coupleState.coupleEnabled,
                prefs.getDeviceId(),
                coupleState.partnerDeviceId
            ) { it.ownerId }
        } else {
            allAccounts
        }
        val candidates = scopedAccounts.filter {
            it.bankName.equals(bankName, ignoreCase = true) &&
                (accountLast4.isBlank() || it.accountLast4 == accountLast4)
        }
        return if (prefs != null) {
            val myId = prefs.getDeviceId()
            val partnerId = prefs.getPartnerDeviceId()
            candidates.firstOrNull { isLocalOwnerRecord(it.ownerId, myId, partnerId) }
                ?: candidates.firstOrNull()
                ?: accountBalanceRepository.getLatestBalanceForLocalOwner(bankName, accountLast4)
        } else {
            candidates.firstOrNull() ?: accountBalanceRepository.getLatestBalance(bankName, accountLast4)
        }
    }

    private suspend fun filterTransactionsForAccountOwner(
        transactions: List<TransactionEntity>,
        account: AccountBalanceEntity
    ): List<TransactionEntity> {
        val prefs = p2pPreferences ?: return transactions
        val myId = prefs.getDeviceId()
        val partnerId = prefs.getPartnerDeviceId()
        val accountIsPartner = isPartnerOwnerRecord(account.ownerId, myId, partnerId)
        return transactions.filter { isPartnerOwnerRecord(it.ownerId, myId, partnerId) == accountIsPartner }
    }

    fun runAudit(
        accountId: String? = null,
        bankName: String = "",
        accountLast4: String = ""
    ) {
        _uiState.update {
            it.copy(
                isLoading = true,
                accountId = accountId ?: it.accountId,
                bankName = bankName.ifBlank { it.bankName },
                accountLast4 = accountLast4.ifBlank { it.accountLast4 }
            )
        }

        viewModelScope.launch {
            try {
                // 1. Prioritize fetching by account unique ID; fallback to owner-scoped bankName + accountLast4
                val latestBalance = resolveTargetAccount(accountId, bankName, accountLast4)
                val prefs = p2pPreferences
                val myId = prefs?.getDeviceId() ?: ""
                val partnerId = prefs?.getPartnerDeviceId()
                val canSeeBalances = prefs?.partnerAllowsSeeBalances() ?: true
                val canEditPartner = prefs?.partnerAllowsEditData() ?: false
                val canDeletePartner = prefs?.partnerAllowsDeleteData() ?: false
                if (latestBalance != null && isPartnerOwnerRecord(latestBalance.ownerId, myId, partnerId) && !canSeeBalances) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Balance auditing is hidden because partner disabled balance sharing"
                        )
                    }
                    return@launch
                }

                val resolvedAccountId = latestBalance?.id ?: accountId ?: ""
                val resolvedBankName = latestBalance?.bankName ?: bankName
                val resolvedLast4 = latestBalance?.accountLast4 ?: accountLast4

                val account = latestBalance ?: AccountBalanceEntity(
                    id = resolvedAccountId,
                    bankName = resolvedBankName,
                    accountLast4 = resolvedLast4,
                    balance = BigDecimal.ZERO
                )

                if (latestBalance != null && !isPartnerOwnerRecord(latestBalance.ownerId, myId, partnerId)) {
                    accountBalanceRepository.ensureInitialBalanceForAccount(latestBalance)
                }

                val currency = account.currency
                val isCreditCard = account.isCreditCard
                val creditLimit = account.creditLimit
                val currentBalance = account.balance

                // 2. Get all transactions for this account and filter strictly by owner
                val rawTransactions = transactionRepository.getTransactionsForAccount(
                    accountId = account.id,
                    bankName = account.bankName,
                    accountLast4 = account.accountLast4
                )
                val transactions = filterTransactionsForAccountOwner(rawTransactions, account)

                // 3. Compute audit summary using unified BalanceCalculator single source of truth
                val convertedAmounts = buildConvertedAmounts(account, transactions)
                val audit = BalanceCalculator.computeAccountAudit(account, transactions, convertedAmounts)

                // 4. Find suspected duplicates using unified method
                val duplicateSuspects = BalanceCalculator.findDuplicateTransactions(transactions)

                // 5. Build chronological ledger rows starting from BigDecimal.ZERO (INITIAL_BALANCE is row #1)
                val ledgerRows = BalanceCalculator.buildLedgerRows(
                    account = account,
                    chronologicalTransactions = audit.chronologicalTransactions,
                    initialBalance = BigDecimal.ZERO,
                    convertedAmounts = convertedAmounts
                )

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        accountId = resolvedAccountId,
                        bankName = resolvedBankName,
                        accountLast4 = resolvedLast4,
                        currency = currency,
                        isCreditCard = isCreditCard,
                        creditLimit = creditLimit,
                        initialBalance = audit.initialBalance,
                        currentBalance = currentBalance,
                        expectedBalance = audit.expectedBalance,
                        discrepancy = audit.discrepancy,
                        isHealthy = audit.isHealthy,
                        totalIncome = audit.totalIncome,
                        totalExpenses = audit.totalExpenses,
                        totalTransfersIn = audit.totalTransfersIn,
                        totalTransfersOut = audit.totalTransfersOut,
                        transactionCount = transactions.size,
                        duplicateSuspects = duplicateSuspects,
                        allTransactions = transactions,
                        ledgerRows = ledgerRows,
                        flaggedMissingCount = audit.flaggedMissingCount,
                        canEdit = canEditOwnerRecord(account.ownerId, myId, partnerId, canEditPartner),
                        canDelete = canDeleteOwnerRecord(account.ownerId, myId, partnerId, canDeletePartner)
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Audit failed: ${e.message}"
                    )
                }
            }
        }
    }

    /**
     * Creates a balance correction transaction to fix the discrepancy.
     */
    fun fixDiscrepancyWithCorrection() {
        val state = _uiState.value
        if (state.discrepancy.compareTo(BigDecimal.ZERO) == 0) return

        viewModelScope.launch {
            try {
                val latestBalance = resolveTargetAccount(state.accountId, state.bankName, state.accountLast4)

                if (latestBalance != null) {
                    val prefs = p2pPreferences
                    if (prefs != null && !canEditOwnerRecord(latestBalance.ownerId, prefs.getDeviceId(), prefs.getPartnerDeviceId(), prefs.partnerAllowsEditData())) {
                        _uiState.update { it.copy(errorMessage = "Read-only: partner editing is disabled") }
                        return@launch
                    }
                    accountBalanceRepository.updateBalanceById(latestBalance.id, state.expectedBalance)
                    _uiState.update { it.copy(successMessage = "Balance fixed successfully") }
                    // Re-run audit to reflect updated state
                    runAudit(accountId = latestBalance.id, bankName = latestBalance.bankName, accountLast4 = latestBalance.accountLast4)
                } else {
                    _uiState.update { it.copy(errorMessage = "No balance record found to update") }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(errorMessage = "Failed to fix balance: ${e.message}")
                }
            }
        }
    }

    /**
     * Deletes a suspected duplicate transaction.
     */
    fun deleteDuplicateTransaction(transactionId: Long) {
        deleteTransaction(transactionId, "Duplicate removed")
    }

    /**
     * Marks a suspected duplicate transaction as intentional (not duplicate).
     */
    fun markDuplicateDismissed(transactionId: Long) {
        viewModelScope.launch {
            try {
                val tx = transactionRepository.getTransactionById(transactionId)
                val prefs = p2pPreferences
                if (tx != null && prefs != null && !canEditOwnerRecord(tx.ownerId, prefs.getDeviceId(), prefs.getPartnerDeviceId(), prefs.partnerAllowsEditData())) {
                    _uiState.update { it.copy(errorMessage = "Read-only: partner editing is disabled") }
                    return@launch
                }
                transactionRepository.markDuplicateDismissed(transactionId, true)
                _uiState.update { it.copy(successMessage = "Marked as intentional") }

                val state = _uiState.value
                runAudit(accountId = state.accountId, bankName = state.bankName, accountLast4 = state.accountLast4)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(errorMessage = "Failed to update: ${e.message}")
                }
            }
        }
    }

    /**
     * Marks all transactions in a duplicate group as intentional (not duplicate).
     */
    fun markGroupAsNotDuplicate(group: DuplicateGroup) {
        viewModelScope.launch {
            try {
                val prefs = p2pPreferences
                val editableIds = if (prefs != null) {
                    val myId = prefs.getDeviceId()
                    val partnerId = prefs.getPartnerDeviceId()
                    val canEditPartner = prefs.partnerAllowsEditData()
                    group.transactions.filter { canEditOwnerRecord(it.ownerId, myId, partnerId, canEditPartner) }.map { it.id }
                } else {
                    group.transactions.map { it.id }
                }
                if (editableIds.isEmpty()) {
                    _uiState.update { it.copy(errorMessage = "Read-only: partner editing is disabled") }
                    return@launch
                }
                transactionRepository.markDuplicatesDismissed(editableIds, true)
                _uiState.update { it.copy(successMessage = "All marked as intentional") }

                val state = _uiState.value
                runAudit(accountId = state.accountId, bankName = state.bankName, accountLast4 = state.accountLast4)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(errorMessage = "Failed to update: ${e.message}")
                }
            }
        }
    }

    /**
     * Deletes any transaction (like a bogus balance correction).
     */
    fun deleteTransaction(transactionId: Long, successMsg: String = "Transaction removed") {
        viewModelScope.launch {
            try {
                val tx = transactionRepository.getTransactionById(transactionId)
                val prefs = p2pPreferences
                if (tx != null && prefs != null && !canDeleteOwnerRecord(tx.ownerId, prefs.getDeviceId(), prefs.getPartnerDeviceId(), prefs.partnerAllowsDeleteData())) {
                    _uiState.update { it.copy(errorMessage = "Read-only: partner deletion is disabled") }
                    return@launch
                }
                transactionRepository.deleteTransactionById(transactionId)
                _uiState.update { it.copy(successMessage = successMsg) }

                // Re-run audit
                val state = _uiState.value
                runAudit(accountId = state.accountId, bankName = state.bankName, accountLast4 = state.accountLast4)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(errorMessage = "Failed to delete: ${e.message}")
                }
            }
        }
    }

    /**
     * Triggers a full balance recalculation from scratch using transaction history.
     */
    fun recalculateBalances() {
        val state = _uiState.value
        val bankName = state.bankName
        val accountLast4 = state.accountLast4

        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isLoading = true) }

                val latestBalance = resolveTargetAccount(state.accountId, bankName, accountLast4)

                if (latestBalance != null) {
                    val prefs = p2pPreferences
                    if (prefs != null && !canEditOwnerRecord(latestBalance.ownerId, prefs.getDeviceId(), prefs.getPartnerDeviceId(), prefs.partnerAllowsEditData())) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = "Read-only: partner editing is disabled"
                            )
                        }
                        return@launch
                    }
                    val rawTransactions = transactionRepository.getTransactionsForAccount(
                        accountId = latestBalance.id,
                        bankName = latestBalance.bankName,
                        accountLast4 = latestBalance.accountLast4
                    )
                    val transactions = filterTransactionsForAccountOwner(rawTransactions, latestBalance)
                    val convertedAmounts = buildConvertedAmounts(latestBalance, transactions)
                    val audit = BalanceCalculator.computeAccountAudit(latestBalance, transactions, convertedAmounts)
                    accountBalanceRepository.updateBalanceById(latestBalance.id, audit.expectedBalance)
                }

                _uiState.update { it.copy(successMessage = "Balances recalculated from scratch") }

                // Re-run audit
                runAudit(accountId = latestBalance?.id, bankName = latestBalance?.bankName ?: bankName, accountLast4 = latestBalance?.accountLast4 ?: accountLast4)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Recalculation failed: ${e.message}"
                    )
                }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(successMessage = null, errorMessage = null) }
    }

    private suspend fun buildConvertedAmounts(
        account: AccountBalanceEntity,
        transactions: List<TransactionEntity>
    ): Map<Long, BigDecimal> {
        val accCurrency = account.currency
        if (accCurrency.isBlank()) return emptyMap()
        return transactions
            .filter { it.currency.isNotBlank() && !it.currency.equals(accCurrency, ignoreCase = true) }
            .associate { tx ->
                tx.id to currencyConversionService.convertAmount(
                    amount = tx.amount,
                    fromCurrency = tx.currency,
                    toCurrency = accCurrency,
                    date = tx.dateTime.toLocalDate()
                )
            }
    }
}
