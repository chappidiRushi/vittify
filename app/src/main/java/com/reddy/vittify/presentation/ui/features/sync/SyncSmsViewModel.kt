package com.reddy.vittify.presentation.ui.features.sync

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.parser.core.TransactionType as ParserTransactionType
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.manager.SmsScanner
import com.reddy.vittify.data.manager.SmsTransactionProcessor
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyDisplay
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class UnmappedBankPrompt(
    val bankName: String,
    val accountLast4: String,
    val accountType: String,
    val currency: String,
    val latestBalance: BigDecimal
)

@Immutable
data class SyncMessageRowUiModel(
    val id: String,
    val title: String,
    val formattedTime: String,
    val accountLast4: String?,
    val smsPreview: String,
    val isIncome: Boolean,
    val isTransfer: Boolean,
    val badgeTone: VittifyBadgeTone,
    val money: MoneyDisplay,
    val isSelected: Boolean
)

@Immutable
data class SyncMonthGroupUiModel(
    val monthLabel: String,
    val selectedCount: Int,
    val totalCount: Int,
    val itemIds: ImmutableList<String>,
    val items: ImmutableList<SyncMessageRowUiModel>
) {
    val allSelected: Boolean get() = totalCount > 0 && selectedCount == totalCount
    val partiallySelected: Boolean get() = selectedCount in 1 until totalCount
}

@Immutable
data class SyncSmsUiState(
    val isScanning: Boolean = false,
    val scanCompleted: Boolean = false,
    val isImporting: Boolean = false,
    val importCompleted: Boolean = false,
    val totalSmsCount: Int = 0,
    val scannedSmsCount: Int = 0,
    val discoveredMessages: ImmutableList<SyncMessageItem> = persistentListOf(),
    val monthGroups: ImmutableList<SyncMonthGroupUiModel> = persistentListOf(),
    val selectedCount: Int = 0,
    val totalDiscoveredCount: Int = 0,
    val canSelectBetween: Boolean = false,
    val selectBetweenCount: Int = 0,
    val isEditingSelection: Boolean = false,
    val importedCount: Int = 0,
    val importProgress: Int = 0,
    val hasPermission: Boolean = true,
    val forceResync: Boolean = false,
    val unmappedBankPrompt: UnmappedBankPrompt? = null,
    val unmappedBankQueue: ImmutableList<UnmappedBankPrompt> = persistentListOf(),
    val errorMessage: String? = null
) {
    companion object {
        fun fromMessages(messages: List<SyncMessageItem>): SyncSmsUiState {
            val sorted = messages.toImmutableList()
            val selectedCount = sorted.count { it.isSelected }
            val selectedIndices = sorted.mapIndexedNotNull { idx, item -> if (item.isSelected) idx else null }
            val canSelectBetween = selectedIndices.size == 2 && (selectedIndices[1] - selectedIndices[0] > 1)
            val selectBetweenCount = if (selectedIndices.size == 2) {
                selectedIndices[1] - selectedIndices[0] + 1
            } else {
                0
            }
            return SyncSmsUiState(
                discoveredMessages = sorted,
                selectedCount = selectedCount,
                totalDiscoveredCount = sorted.size,
                canSelectBetween = canSelectBetween,
                selectBetweenCount = selectBetweenCount
            )
        }
    }
}

private val SMS_MONTH_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")
private val SMS_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d • h:mm a")

@HiltViewModel
class SyncSmsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val smsScanner: SmsScanner,
    private val smsTransactionProcessor: SmsTransactionProcessor,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val accountBalanceRepository: AccountBalanceRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val forceResyncArg: Boolean = savedStateHandle.get<Boolean>("forceResync") ?: false

    private val _uiState = MutableStateFlow(SyncSmsUiState(forceResync = forceResyncArg))
    val uiState: StateFlow<SyncSmsUiState> = _uiState.asStateFlow()

    private var scanJob: Job? = null
    private var importJob: Job? = null

    init {
        checkPermissionStatus()
    }

    fun checkPermissionStatus() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
        _uiState.update { it.copy(hasPermission = hasPermission) }
    }

    fun toggleForceResync() {
        _uiState.update { it.copy(forceResync = !it.forceResync) }
    }

    fun setForceResync(value: Boolean) {
        _uiState.update { it.copy(forceResync = value) }
    }

    fun onPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasPermission = granted) }
        if (granted) {
            startScan()
        }
    }

    fun startScan(forceResync: Boolean? = null) {
        val isForceResync = forceResync ?: _uiState.value.forceResync
        scanJob?.cancel()
        _uiState.update {
            it.copy(
                forceResync = isForceResync,
                isScanning = true,
                scanCompleted = false,
                importCompleted = false,
                isImporting = false,
                isEditingSelection = false,
                scannedSmsCount = 0,
                totalSmsCount = 0,
                discoveredMessages = persistentListOf(),
                monthGroups = persistentListOf(),
                selectedCount = 0,
                totalDiscoveredCount = 0,
                canSelectBetween = false,
                selectBetweenCount = 0,
                errorMessage = null
            )
        }

        scanJob = viewModelScope.launch {
            try {
                val results = smsScanner.scanMessages(forceResync = isForceResync) { scanned, total ->
                    _uiState.update {
                        it.copy(scannedSmsCount = scanned, totalSmsCount = total)
                    }
                }

                val existingAccounts = accountBalanceRepository.getAllLatestBalances().firstOrNull() ?: emptyList()

                val prepared = withContext(Dispatchers.Default) {
                    val existingKeys = existingAccounts.map {
                        "${it.bankName.trim().lowercase()}:::${it.accountLast4.trim()}"
                    }.toSet()

                    val missing = results.mapNotNull { item ->
                        val pt = item.parsedTransaction
                        val bank = pt.bankName.trim()
                        val last4 = pt.accountLast4?.trim() ?: ""
                        if (bank.isNotBlank() && (last4.isNotBlank() || pt.isMobileWallet)) {
                            val key = "${bank.lowercase()}:::$last4"
                            if (!existingKeys.contains(key)) {
                                UnmappedBankPrompt(
                                    bankName = bank,
                                    accountLast4 = last4,
                                    accountType = when {
                                        pt.isFromCard -> "CREDIT"
                                        pt.isMobileWallet -> "WALLET"
                                        else -> "SAVINGS"
                                    },
                                    currency = pt.currency.ifBlank { "INR" },
                                    latestBalance = pt.balance ?: BigDecimal.ZERO
                                )
                            } else null
                        } else null
                    }.distinctBy { "${it.bankName.lowercase()}:::${it.accountLast4}" }
                        .toImmutableList()

                    val sorted = results.sortedByDescending { it.timestamp }.toImmutableList()
                    Pair(missing, buildProjection(sorted))
                }

                val (missing, projection) = prepared
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        scanCompleted = true,
                        discoveredMessages = projection.items,
                        monthGroups = projection.monthGroups,
                        selectedCount = projection.selectedCount,
                        totalDiscoveredCount = projection.totalCount,
                        canSelectBetween = projection.canSelectBetween,
                        selectBetweenCount = projection.selectBetweenCount,
                        unmappedBankQueue = missing,
                        unmappedBankPrompt = missing.firstOrNull()
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        scanCompleted = true,
                        errorMessage = e.message
                    )
                }
            }
        }
    }

    fun acceptAddUnmappedAccount() {
        val prompt = _uiState.value.unmappedBankPrompt ?: return
        viewModelScope.launch {
            val entity = AccountBalanceEntity(
                id = UUID.randomUUID().toString(),
                bankName = prompt.bankName,
                accountLast4 = prompt.accountLast4,
                accountName = prompt.bankName,
                balance = prompt.latestBalance,
                currency = prompt.currency,
                isCreditCard = prompt.accountType == "CREDIT",
                isWallet = prompt.accountType == "WALLET",
                color = "#33B5E5",
                iconName = "",
                iconResId = 0,
                timestamp = LocalDateTime.now()
            )
            accountBalanceRepository.insertBalance(entity)
            advanceUnmappedQueue()
        }
    }

    fun dismissUnmappedAccountPrompt() {
        advanceUnmappedQueue()
    }

    private fun advanceUnmappedQueue() {
        _uiState.update { state ->
            val remaining = state.unmappedBankQueue.drop(1).toImmutableList()
            state.copy(
                unmappedBankQueue = remaining,
                unmappedBankPrompt = remaining.firstOrNull()
            )
        }
    }

    fun cancelScan() {
        scanJob?.cancel()
        _uiState.update {
            it.copy(isScanning = false, scanCompleted = false)
        }
    }

    fun resetToReady() {
        scanJob?.cancel()
        _uiState.update {
            it.copy(
                isScanning = false,
                scanCompleted = false,
                importCompleted = false,
                isImporting = false,
                isEditingSelection = false,
                scannedSmsCount = 0,
                totalSmsCount = 0,
                discoveredMessages = persistentListOf(),
                monthGroups = persistentListOf(),
                selectedCount = 0,
                totalDiscoveredCount = 0,
                canSelectBetween = false,
                selectBetweenCount = 0,
                errorMessage = null
            )
        }
    }

    fun toggleEditMode(editing: Boolean) {
        _uiState.update { it.copy(isEditingSelection = editing) }
    }

    fun toggleItemSelection(id: String) {
        updateMessagesSelection { messages ->
            messages.map { item ->
                if (item.id == id) item.copy(isSelected = !item.isSelected) else item
            }
        }
    }

    fun toggleMonthSelection(itemIds: List<String>) {
        val idSet = itemIds.toHashSet()
        updateMessagesSelection { messages ->
            val monthItems = messages.filter { it.id in idSet }
            val allSelected = monthItems.isNotEmpty() && monthItems.all { it.isSelected }
            val targetState = !allSelected
            messages.map { item ->
                if (item.id in idSet) item.copy(isSelected = targetState) else item
            }
        }
    }

    fun selectAll() {
        updateMessagesSelection { messages ->
            messages.map { it.copy(isSelected = true) }
        }
    }

    fun unselectAll() {
        updateMessagesSelection { messages ->
            messages.map { it.copy(isSelected = false) }
        }
    }

    fun selectBetweenTwoSelected() {
        updateMessagesSelection { messages ->
            val selectedIndices = messages.mapIndexedNotNull { index, item ->
                if (item.isSelected) index else null
            }
            if (selectedIndices.size == 2) {
                val start = minOf(selectedIndices[0], selectedIndices[1])
                val end = maxOf(selectedIndices[0], selectedIndices[1])
                messages.mapIndexed { index, item ->
                    if (index in start..end) item.copy(isSelected = true) else item
                }
            } else {
                messages
            }
        }
    }

    private fun updateMessagesSelection(transform: (List<SyncMessageItem>) -> List<SyncMessageItem>) {
        _uiState.update { state ->
            val updated = transform(state.discoveredMessages).toImmutableList()
            val projection = buildProjection(updated)
            state.copy(
                discoveredMessages = projection.items,
                monthGroups = projection.monthGroups,
                selectedCount = projection.selectedCount,
                totalDiscoveredCount = projection.totalCount,
                canSelectBetween = projection.canSelectBetween,
                selectBetweenCount = projection.selectBetweenCount
            )
        }
    }

    private data class SelectionProjection(
        val items: ImmutableList<SyncMessageItem>,
        val monthGroups: ImmutableList<SyncMonthGroupUiModel>,
        val selectedCount: Int,
        val totalCount: Int,
        val canSelectBetween: Boolean,
        val selectBetweenCount: Int
    )

    private fun buildProjection(sortedItems: ImmutableList<SyncMessageItem>): SelectionProjection {
        val zoneId = ZoneId.systemDefault()
        var selectedCount = 0
        var firstSelectedIdx = -1
        var secondSelectedIdx = -1
        var moreThanTwo = false

        val grouped = LinkedHashMap<String, MutableList<SyncMessageRowUiModel>>()

        sortedItems.forEachIndexed { index, item ->
            if (item.isSelected) {
                selectedCount++
                when {
                    firstSelectedIdx == -1 -> firstSelectedIdx = index
                    secondSelectedIdx == -1 -> secondSelectedIdx = index
                    else -> moreThanTwo = true
                }
            }

            val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(item.timestamp), zoneId)
            val monthKey = dt.format(SMS_MONTH_FORMATTER)
            val parsed = item.parsedTransaction
            val (financialTone, badgeTone) = when (parsed.type) {
                ParserTransactionType.INCOME -> FinancialTone.INCOME to VittifyBadgeTone.GREEN
                ParserTransactionType.EXPENSE -> FinancialTone.EXPENSE to VittifyBadgeTone.RED
                ParserTransactionType.CREDIT -> FinancialTone.CREDIT to VittifyBadgeTone.ORANGE
                ParserTransactionType.TRANSFER -> FinancialTone.TRANSFER to VittifyBadgeTone.PURPLE
                ParserTransactionType.INVESTMENT -> FinancialTone.INVESTMENT to VittifyBadgeTone.CYAN
                ParserTransactionType.BALANCE_UPDATE -> FinancialTone.NEUTRAL to VittifyBadgeTone.BLUE
            }
            val title = parsed.merchant?.takeIf { it.isNotBlank() }
                ?: parsed.bankName.takeIf { it.isNotBlank() }
                ?: item.sender

            val rowModel = SyncMessageRowUiModel(
                id = item.id,
                title = title,
                formattedTime = dt.format(SMS_TIME_FORMATTER),
                accountLast4 = parsed.accountLast4?.takeIf { it.isNotBlank() },
                smsPreview = item.smsBody.trim(),
                isIncome = parsed.type == ParserTransactionType.INCOME || parsed.type == ParserTransactionType.INVESTMENT,
                isTransfer = parsed.type == ParserTransactionType.TRANSFER,
                badgeTone = badgeTone,
                money = MoneyFormatter.format(
                    amount = parsed.amount,
                    currencyCode = parsed.currency,
                    tone = financialTone
                ),
                isSelected = item.isSelected
            )

            grouped.getOrPut(monthKey) { mutableListOf() }.add(rowModel)
        }

        val monthGroups = grouped.map { (month, rows) ->
            SyncMonthGroupUiModel(
                monthLabel = month,
                selectedCount = rows.count { it.isSelected },
                totalCount = rows.size,
                itemIds = rows.map { it.id }.toImmutableList(),
                items = rows.toImmutableList()
            )
        }.toImmutableList()

        val canSelectBetween = !moreThanTwo && firstSelectedIdx != -1 && secondSelectedIdx != -1 &&
            (secondSelectedIdx - firstSelectedIdx > 1)
        val selectBetweenCount = if (!moreThanTwo && firstSelectedIdx != -1 && secondSelectedIdx != -1) {
            secondSelectedIdx - firstSelectedIdx + 1
        } else {
            0
        }

        return SelectionProjection(
            items = sortedItems,
            monthGroups = monthGroups,
            selectedCount = selectedCount,
            totalCount = sortedItems.size,
            canSelectBetween = canSelectBetween,
            selectBetweenCount = selectBetweenCount
        )
    }

    fun importSelectedMessages() {
        val selectedItems = _uiState.value.discoveredMessages.filter { it.isSelected }
        if (selectedItems.isEmpty()) return

        importJob?.cancel()
        _uiState.update {
            it.copy(
                isImporting = true,
                importCompleted = false,
                importProgress = 0
            )
        }

        importJob = viewModelScope.launch(Dispatchers.Default) {
            var successCount = 0
            for ((index, item) in selectedItems.withIndex()) {
                try {
                    val result = smsTransactionProcessor.saveParsedTransaction(
                        item.parsedTransaction,
                        item.smsBody
                    )
                    if (result.success) {
                        successCount++
                    }
                } catch (_: Exception) {
                }

                _uiState.update { it.copy(importProgress = index + 1) }
            }

            try {
                userPreferencesRepository.setLastScanTimestamp(System.currentTimeMillis())
            } catch (_: Exception) {
            }

            _uiState.update {
                it.copy(
                    isImporting = false,
                    importCompleted = true,
                    importedCount = successCount,
                    isEditingSelection = false
                )
            }
        }
    }
}
