package com.reddy.vittify.presentation.ui.features.settings.sanitization

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.model.DuplicateTransactionGroup
import com.reddy.vittify.data.model.SanitizationOperationResult
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.DataSanitizationRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.model.isLocalOwnerRecord
import com.reddy.vittify.worker.ArchiveAutoDeleteScheduler
import com.reddy.vittify.worker.ArchiveAutoDeleteWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class DataSanitizationViewModel @Inject constructor(
    private val sanitizationRepository: DataSanitizationRepository,
    private val transactionRepository: TransactionRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val p2pPreferences: P2pSyncPreferencesRepository,
    private val archiveAutoDeleteScheduler: ArchiveAutoDeleteScheduler,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val sharedPrefs by lazy {
        context.getSharedPreferences("account_prefs", Context.MODE_PRIVATE)
    }

    private val _uiState = MutableStateFlow(DataSanitizationUiState())
    val uiState: StateFlow<DataSanitizationUiState> = _uiState.asStateFlow()

    private val _archivedSearchQuery = MutableStateFlow("")
    private val _isArchivedSelectionMode = MutableStateFlow(false)
    private val _archivedSelectedIds = MutableStateFlow<Set<Long>>(emptySet())

    init {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (userPreferencesRepository.getAutoDeleteArchivedEnabled()) {
                    val days = userPreferencesRepository.getAutoDeleteArchivedDays()
                    transactionRepository.autoDeleteArchivedTransactions(days)
                }
            } catch (_: Exception) {
            }
        }

        val selectionFlow = combine(_isArchivedSelectionMode, _archivedSelectedIds) { isMode, ids ->
            isMode to ids
        }

        val autoDeleteConfigFlow = combine(
            userPreferencesRepository.autoDeleteArchivedEnabled,
            userPreferencesRepository.autoDeleteArchivedDays
        ) { enabled, days ->
            enabled to days
        }

        viewModelScope.launch {
            combine(
                transactionRepository.getArchivedTransactions(),
                _archivedSearchQuery,
                selectionFlow,
                autoDeleteConfigFlow
            ) { rawTxList, query, (selMode, selIds), (autoDelEnabled, autoDelDays) ->
                val myDeviceId = p2pPreferences.getDeviceId()
                val partnerId = p2pPreferences.getPartnerDeviceId()
                val txList = rawTxList.filter { isLocalOwnerRecord(it.ownerId, myDeviceId, partnerId) }
                val filtered = if (query.isBlank()) {
                    txList
                } else {
                    val q = query.trim().lowercase()
                    txList.filter { tx ->
                        tx.merchantName.lowercase().contains(q) ||
                            tx.category.lowercase().contains(q) ||
                            (tx.subcategory?.lowercase()?.contains(q) == true) ||
                            (tx.description?.lowercase()?.contains(q) == true) ||
                            tx.amount.toPlainString().contains(q)
                    }
                }
                ArchiveProjection(
                    allArchived = txList.toImmutableList(),
                    filteredArchived = filtered.toImmutableList(),
                    query = query,
                    selectionMode = selMode,
                    selectedIds = selIds.toImmutableSet(),
                    autoDeleteEnabled = autoDelEnabled,
                    autoDeleteDays = autoDelDays
                )
            }
                .flowOn(Dispatchers.Default)
                .collect { projection ->
                    _uiState.update { current ->
                        current.copy(
                            allArchivedTransactions = projection.allArchived,
                            archivedTransactions = projection.filteredArchived,
                            archivedSearchQuery = projection.query,
                            isArchivedSelectionMode = projection.selectionMode,
                            archivedSelectedIds = projection.selectedIds,
                            autoDeleteArchivedEnabled = projection.autoDeleteEnabled,
                            autoDeleteArchivedDays = projection.autoDeleteDays
                        )
                    }
                }
        }

        runFullAudit()
    }

    private data class ArchiveProjection(
        val allArchived: kotlinx.collections.immutable.ImmutableList<TransactionEntity>,
        val filteredArchived: kotlinx.collections.immutable.ImmutableList<TransactionEntity>,
        val query: String,
        val selectionMode: Boolean,
        val selectedIds: kotlinx.collections.immutable.ImmutableSet<Long>,
        val autoDeleteEnabled: Boolean,
        val autoDeleteDays: Int
    )

    fun selectTab(tab: SanitizationTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun toggleSection(sectionId: String) {
        _uiState.update { current ->
            val next = if (current.expandedSectionId == sectionId) null else sectionId
            current.copy(expandedSectionId = next)
        }
    }

    fun runFullAudit() {
        _uiState.update { it.copy(isScanning = true) }
        viewModelScope.launch {
            try {
                val snapshot = withContext(Dispatchers.IO) {
                    val myDeviceId = p2pPreferences.getDeviceId()
                    val partnerUserId = p2pPreferences.getPartnerUserId()
                    val partnerName = p2pPreferences.getPartnerName()
                    val isCoupleTracking = p2pPreferences.isCoupleTrackingEnabled()
                    val pairedDeviceIds = p2pPreferences.getPairedDevices().map { it.deviceId }.toSet()
                    val hiddenKeys = sharedPrefs.getStringSet("hidden_accounts", emptySet()) ?: emptySet()
                    val audit = sanitizationRepository.runFullAudit(
                        myDeviceId = myDeviceId,
                        partnerUserId = partnerUserId,
                        pairedDeviceIds = pairedDeviceIds,
                        hiddenAccountKeys = hiddenKeys
                    )
                    AuditSnapshot(audit, myDeviceId, partnerUserId, partnerName, isCoupleTracking)
                }

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isScanning = false,
                        healthAudit = snapshot.audit,
                        myDeviceId = snapshot.myDeviceId,
                        partnerUserId = snapshot.partnerUserId,
                        partnerName = snapshot.partnerName,
                        isCoupleTrackingEnabled = snapshot.isCoupleTrackingEnabled
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isScanning = false,
                        errorMessage = "Audit failed: ${e.message}"
                    )
                }
            }
        }
    }

    private data class AuditSnapshot(
        val audit: com.reddy.vittify.data.model.DataHealthAudit,
        val myDeviceId: String,
        val partnerUserId: String?,
        val partnerName: String?,
        val isCoupleTrackingEnabled: Boolean
    )

    fun quickSanitizeAll() {
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val myDeviceId = p2pPreferences.getDeviceId()
                    sanitizationRepository.claimAllUnassigned(myDeviceId)
                    sanitizationRepository.alignTransactionOwnersWithAccounts()

                    val duplicates = _uiState.value.healthAudit.transactions.duplicateGroups
                    if (duplicates.isNotEmpty()) {
                        sanitizationRepository.autoDeduplicateAll(duplicates)
                    }

                    val corrupted = _uiState.value.healthAudit.transactions.corruptedTransactions
                    if (corrupted.isNotEmpty()) {
                        sanitizationRepository.deleteCorruptedTransactions()
                    }

                    val orphaned = _uiState.value.healthAudit.transactions.orphanedTransactions
                    if (orphaned.isNotEmpty()) {
                        sanitizationRepository.unlinkOrphanedTransactions(orphaned.map { it.id })
                    }

                    val blankMerchants = _uiState.value.healthAudit.transactions.blankMerchantTransactions
                    if (blankMerchants.isNotEmpty()) {
                        sanitizationRepository.autoResolveUnknownMerchants(blankMerchants)
                    }
                }
                _uiState.update { it.copy(userMessage = "Quick sanitization completed!") }
                runFullAudit()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Sanitization error: ${e.message}") }
            }
        }
    }

    fun claimAllUnassigned() {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                val myDeviceId = p2pPreferences.getDeviceId()
                sanitizationRepository.claimAllUnassigned(myDeviceId)
            }
            handleOpResult(res)
        }
    }

    fun claimAccount(accountId: String) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                val myDeviceId = p2pPreferences.getDeviceId()
                sanitizationRepository.claimAccount(accountId, myDeviceId)
            }
            handleOpResult(res)
        }
    }

    fun claimCard(cardId: Long) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                val myDeviceId = p2pPreferences.getDeviceId()
                sanitizationRepository.claimCard(cardId, myDeviceId)
            }
            handleOpResult(res)
        }
    }

    fun deleteCard(cardId: Long) {
        viewModelScope.launch {
            handleOpResult(withContext(Dispatchers.IO) { sanitizationRepository.deleteCard(cardId) })
        }
    }

    fun reassignForeignRecords(fromOwnerId: String, toOwnerId: String) {
        viewModelScope.launch {
            handleOpResult(
                withContext(Dispatchers.IO) {
                    sanitizationRepository.reassignForeignRecords(fromOwnerId, toOwnerId)
                }
            )
        }
    }

    fun alignOwnersWithAccounts() {
        viewModelScope.launch {
            handleOpResult(
                withContext(Dispatchers.IO) { sanitizationRepository.alignTransactionOwnersWithAccounts() }
            )
        }
    }

    fun autoDeduplicateTransactions() {
        viewModelScope.launch {
            val groups = _uiState.value.healthAudit.transactions.duplicateGroups
            handleOpResult(
                withContext(Dispatchers.IO) { sanitizationRepository.autoDeduplicateAll(groups) }
            )
        }
    }

    fun deleteTransaction(transactionId: Long) {
        viewModelScope.launch {
            handleOpResult(
                withContext(Dispatchers.IO) { sanitizationRepository.deleteTransaction(transactionId) }
            )
        }
    }

    fun markDuplicateDismissed(transactionId: Long) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { transactionRepository.markDuplicateDismissed(transactionId, true) }
                _uiState.update { it.copy(userMessage = "Marked as intentional (not duplicate)") }
                runFullAudit()
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Failed to update: ${e.message}") }
            }
        }
    }

    fun markDuplicateGroupDismissed(group: DuplicateTransactionGroup) {
        viewModelScope.launch {
            try {
                val ids = group.transactions.map { it.id }
                withContext(Dispatchers.IO) { transactionRepository.markDuplicatesDismissed(ids, true) }
                _uiState.update { it.copy(userMessage = "All marked as intentional (not duplicate)") }
                runFullAudit()
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Failed to update: ${e.message}") }
            }
        }
    }

    fun deleteCorruptedTransactions() {
        viewModelScope.launch {
            handleOpResult(
                withContext(Dispatchers.IO) { sanitizationRepository.deleteCorruptedTransactions() }
            )
        }
    }

    fun fixAccountDiscrepancy(accountId: String, expectedBalance: BigDecimal) {
        viewModelScope.launch {
            handleOpResult(
                withContext(Dispatchers.IO) { sanitizationRepository.fixAccountDiscrepancy(accountId, expectedBalance) }
            )
        }
    }

    fun fixAllAccountDiscrepancies() {
        viewModelScope.launch {
            val discrepancies = _uiState.value.healthAudit.accounts.discrepancies
            handleOpResult(
                withContext(Dispatchers.IO) { sanitizationRepository.fixAllAccountDiscrepancies(discrepancies) }
            )
        }
    }

    fun updateAccount(account: AccountBalanceEntity) {
        viewModelScope.launch {
            handleOpResult(
                withContext(Dispatchers.IO) { sanitizationRepository.updateAccount(account) }
            )
        }
    }

    fun unhideAccount(bankName: String, accountLast4: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val key = "${bankName}_${accountLast4}"
                val current = sharedPrefs.getStringSet("hidden_accounts", emptySet())?.toMutableSet() ?: mutableSetOf()
                current.remove(key)
                sharedPrefs.edit().putStringSet("hidden_accounts", current).apply()
            }
            _uiState.update { it.copy(userMessage = "Account unhidden") }
            runFullAudit()
        }
    }

    fun unhideAllAccounts() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                sharedPrefs.edit().remove("hidden_accounts").apply()
            }
            _uiState.update { it.copy(userMessage = "All accounts unhidden") }
            runFullAudit()
        }
    }

    fun deleteAccount(account: AccountBalanceEntity) {
        viewModelScope.launch {
            handleOpResult(
                withContext(Dispatchers.IO) { sanitizationRepository.deleteAccount(account) }
            )
        }
    }

    fun unlinkOrphanedTransactions() {
        viewModelScope.launch {
            val orphaned = _uiState.value.healthAudit.transactions.orphanedTransactions
            handleOpResult(
                withContext(Dispatchers.IO) {
                    sanitizationRepository.unlinkOrphanedTransactions(orphaned.map { it.id })
                }
            )
        }
    }

    fun unlinkSingleTransaction(transactionId: Long) {
        viewModelScope.launch {
            handleOpResult(
                withContext(Dispatchers.IO) {
                    sanitizationRepository.unlinkOrphanedTransactions(listOf(transactionId))
                }
            )
        }
    }

    fun deleteOrphanedTransactions() {
        viewModelScope.launch {
            val orphaned = _uiState.value.healthAudit.transactions.orphanedTransactions
            handleOpResult(
                withContext(Dispatchers.IO) {
                    sanitizationRepository.deleteOrphanedTransactions(orphaned.map { it.id })
                }
            )
        }
    }

    fun autoResolveUnknownMerchants() {
        viewModelScope.launch {
            val blanks = _uiState.value.healthAudit.transactions.blankMerchantTransactions
            handleOpResult(
                withContext(Dispatchers.IO) { sanitizationRepository.autoResolveUnknownMerchants(blanks) }
            )
        }
    }

    fun updateMerchantName(transactionId: Long, newName: String) {
        viewModelScope.launch {
            handleOpResult(
                withContext(Dispatchers.IO) { sanitizationRepository.updateMerchantName(transactionId, newName) }
            )
        }
    }

    fun purgeSampleData() {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                val result = sanitizationRepository.purgeSampleData()
                userPreferencesRepository.setSampleDataSeeded(false)
                result
            }
            handleOpResult(res)
        }
    }

    fun purgeUnrecognizedSms() {
        viewModelScope.launch {
            handleOpResult(
                withContext(Dispatchers.IO) { sanitizationRepository.purgeUnrecognizedSms() }
            )
        }
    }

    fun purgeTrashTransactions() {
        viewModelScope.launch {
            handleOpResult(
                withContext(Dispatchers.IO) { sanitizationRepository.purgeTrashTransactions() }
            )
        }
    }

    fun onArchivedSearchQueryChanged(query: String) {
        _archivedSearchQuery.value = query
    }

    fun toggleArchivedSelectionMode() {
        _isArchivedSelectionMode.update { !it }
        _archivedSelectedIds.value = emptySet()
    }

    fun toggleSelectArchivedTransaction(id: Long) {
        _archivedSelectedIds.update { current ->
            if (current.contains(id)) current - id else current + id
        }
    }

    fun selectAllArchived() {
        _archivedSelectedIds.value = _uiState.value.archivedTransactions.map { it.id }.toSet()
    }

    fun restoreSelectedArchivedTransactions() {
        viewModelScope.launch {
            val selected = _archivedSelectedIds.value
            if (selected.isNotEmpty()) {
                val toRestore = _uiState.value.archivedTransactions.filter { it.id in selected }
                withContext(Dispatchers.IO) { transactionRepository.restoreArchivedTransactions(toRestore) }
                _archivedSelectedIds.value = emptySet()
                _isArchivedSelectionMode.value = false
                _uiState.update { it.copy(userMessage = "${toRestore.size} transactions restored") }
                runFullAudit()
            }
        }
    }

    fun restoreSingleArchivedTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { transactionRepository.restoreArchivedTransactions(listOf(transaction)) }
            _uiState.update { it.copy(userMessage = "Transaction restored") }
            runFullAudit()
        }
    }

    fun permanentlyDeleteSelectedArchived() {
        viewModelScope.launch {
            val selected = _archivedSelectedIds.value
            if (selected.isNotEmpty()) {
                val toDelete = _uiState.value.archivedTransactions.filter { it.id in selected }
                withContext(Dispatchers.IO) { transactionRepository.permanentlyDeleteArchivedTransactions(toDelete) }
                _archivedSelectedIds.value = emptySet()
                _isArchivedSelectionMode.value = false
                _uiState.update { it.copy(userMessage = "${toDelete.size} transactions permanently removed") }
                runFullAudit()
            }
        }
    }

    fun permanentlyDeleteSingleArchived(transaction: TransactionEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { transactionRepository.permanentlyDeleteArchivedTransactions(listOf(transaction)) }
            _uiState.update { it.copy(userMessage = "Transaction permanently removed") }
            runFullAudit()
        }
    }

    fun emptyArchivedTrash() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { transactionRepository.permanentlyDeleteAllArchivedTransactions() }
            _archivedSelectedIds.value = emptySet()
            _isArchivedSelectionMode.value = false
            _uiState.update { it.copy(userMessage = "Archive emptied") }
            runFullAudit()
        }
    }

    fun updateAutoDeleteSettings(enabled: Boolean, days: Int) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                userPreferencesRepository.updateAutoDeleteArchivedEnabled(enabled)
                userPreferencesRepository.updateAutoDeleteArchivedDays(days)
                if (enabled) {
                    transactionRepository.autoDeleteArchivedTransactions(days)
                    archiveAutoDeleteScheduler.schedulePeriodicCleanup()
                } else {
                    WorkManager.getInstance(context).cancelUniqueWork(ArchiveAutoDeleteWorker.WORK_NAME)
                }
            }
            _uiState.update {
                it.copy(
                    autoDeleteArchivedEnabled = enabled,
                    autoDeleteArchivedDays = days,
                    userMessage = "Auto-delete policy updated"
                )
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(userMessage = null, errorMessage = null) }
    }

    private fun handleOpResult(result: SanitizationOperationResult) {
        if (result.success) {
            _uiState.update { it.copy(userMessage = result.message) }
            runFullAudit()
        } else {
            _uiState.update { it.copy(errorMessage = result.message) }
        }
    }
}
