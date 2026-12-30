package com.reddy.vittify.presentation.ui.features.transactions.popup

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.R
import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.data.database.dao.RecentSubcategoryInfo
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.CategoryType
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.database.entity.LedgerDirection
import com.reddy.vittify.data.database.entity.PersonLedgerEntryEntity
import com.reddy.vittify.data.database.entity.TagEntity
import com.reddy.vittify.data.database.entity.TagType
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.CategoryRepository
import com.reddy.vittify.data.repository.MerchantMappingRepository
import com.reddy.vittify.data.repository.PersonLedgerRepository
import com.reddy.vittify.data.repository.SubcategoryRepository
import com.reddy.vittify.data.repository.TagRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.domain.service.TransactionBalanceService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject

@Immutable
data class TransactionPopupUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val isDeleting: Boolean = false,
    val originalTransaction: TransactionEntity? = null,
    val merchant: String = "",
    val description: String = "",
    val category: String = "Miscellaneous",
    val subcategory: String? = null,
    val transactionType: TransactionType = TransactionType.EXPENSE,
    val selectedAccountId: String? = null,
    val targetAccountId: String? = null,
    val categoryChanged: Boolean = false,
    val rememberCategoryForMerchant: Boolean = false,
    val showRawSms: Boolean = false,
    val merchantError: String? = null,
    val errorMessage: String? = null,
    val queuePosition: Int = 1,
    val queueTotal: Int = 1,
    val shouldClose: Boolean = false,
    val openInAppTransactionId: Long? = null,
    val selectedPeopleIds: Set<Long> = emptySet(),
    val selectedEventTagIds: Set<Long> = emptySet(),
    val debtTrackingMode: DebtTrackingMode = DebtTrackingMode.NONE
) {
    val hasMoreQueued: Boolean get() = queuePosition < queueTotal
}

/**
 * ViewModel backing [TransactionPopupActivity], managing a queue of incoming transactions
 * and persisting edits (merchant, description, category/subcategory, type, and accounts).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TransactionPopupViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    subcategoryRepository: SubcategoryRepository,
    private val accountBalanceRepository: AccountBalanceRepository,
    private val merchantMappingRepository: MerchantMappingRepository,
    private val transactionBalanceService: TransactionBalanceService,
    private val currencyConversionService: CurrencyConversionService,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val p2pPreferences: P2pSyncPreferencesRepository,
    private val tagRepository: TagRepository,
    private val personLedgerRepository: PersonLedgerRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TransactionPopupUiState())
    val uiState: StateFlow<TransactionPopupUiState> = _uiState.asStateFlow()

    private val activeOwnerIdFlow = _uiState
        .map { it.originalTransaction?.ownerId ?: "" }
        .distinctUntilChanged()

    val allTags: StateFlow<List<TagEntity>> = combine(
        tagRepository.getAllTags(),
        activeOwnerIdFlow
    ) { tags, txnOwnerId ->
        val myDeviceId = p2pPreferences.getDeviceId()
        val partnerId = p2pPreferences.getPartnerUserId()
        val isPartnerTxn = com.reddy.vittify.data.sync.model.isPartnerOwnerRecord(txnOwnerId, myDeviceId, partnerId)
        tags.filter { tag ->
            if (isPartnerTxn) tag.ownerId == txnOwnerId
            else com.reddy.vittify.data.sync.model.isLocalOwnerRecord(tag.ownerId, myDeviceId, partnerId)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    companion object {
        const val EXTRA_TRANSACTION_ID = "extra_transaction_id"
    }

    private val sharedPrefs = context.getSharedPreferences("account_prefs", Context.MODE_PRIVATE)
    private val pendingQueue = ArrayDeque<Long>()
    private var completedCount = 0
    private var currentActiveId: Long? = null

    val categories: StateFlow<List<CategoryEntity>> = _uiState
        .map { state -> CategoryType.fromTransactionType(state.transactionType) }
        .distinctUntilChanged()
        .flatMapLatest { catType ->
            if (catType != null) {
                categoryRepository.getCategoriesByType(catType)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subcategoriesMap: StateFlow<Map<Long, List<SubcategoryEntity>>> =
        subcategoryRepository.subcategoriesMap

    private val recentlyUsedSubcategoriesFlow: Flow<List<RecentSubcategoryInfo>> =
        transactionRepository.getRecentlyUsedSubcategories(10)

    val recentSubcategories: StateFlow<List<Pair<CategoryEntity, SubcategoryEntity>>> =
        combine(
            categories,
            subcategoriesMap,
            recentlyUsedSubcategoriesFlow
        ) { catList, subMap, recentInfos ->
            val result = mutableListOf<Pair<CategoryEntity, SubcategoryEntity>>()
            for (info in recentInfos) {
                val cat = catList.find { it.name.equals(info.category, ignoreCase = true) }
                val sub = cat?.let { category ->
                    subMap[category.id]?.find { it.name.equals(info.subcategory, ignoreCase = true) }
                }
                if (cat != null && sub != null) {
                    result.add(Pair(cat, sub))
                }
            }
            result
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val availableAccounts: StateFlow<List<AccountBalanceEntity>> = combine(
        accountBalanceRepository.getAllLatestBalances().distinctUntilChanged(),
        userPreferencesRepository.preserveAccountOrder.distinctUntilChanged(),
        activeOwnerIdFlow
    ) { balances, preserveOrder, txnOwnerId ->
        val hiddenAccounts = sharedPrefs.getStringSet("hidden_accounts", emptySet()) ?: emptySet()
        val myDeviceId = p2pPreferences.getDeviceId()
        val isPartnerTxn = txnOwnerId.isNotBlank() && txnOwnerId != myDeviceId

        val filtered = balances
            .filter { balance ->
                val key = "${balance.bankName}_${balance.accountLast4}"
                !hiddenAccounts.contains(balance.id) && !hiddenAccounts.contains(key)
            }
            .filter { balance ->
                if (isPartnerTxn) {
                    p2pPreferences.isPartnerAllowsSeeBalances() &&
                        balance.ownerId.isNotBlank() && balance.ownerId != myDeviceId
                } else {
                    balance.ownerId.isBlank() || balance.ownerId == myDeviceId
                }
            }
            .distinctBy { "${it.bankName}_${it.accountLast4}" }

        if (preserveOrder) {
            filtered.sortedWith(compareBy({ it.bankName.lowercase() }, { it.accountLast4 }))
        } else {
            filtered
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedAccount: StateFlow<AccountBalanceEntity?> = combine(
        _uiState.map { it.selectedAccountId to it.originalTransaction?.fromAccount }.distinctUntilChanged(),
        availableAccounts
    ) { (accountId, fromLast4), accounts ->
        accounts.find {
            (accountId != null && it.id == accountId) ||
                (accountId == null && fromLast4 != null && it.accountLast4 == fromLast4)
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val targetAccount: StateFlow<AccountBalanceEntity?> = combine(
        _uiState.map { it.targetAccountId to it.originalTransaction?.toAccount }.distinctUntilChanged(),
        availableAccounts
    ) { (toId, toLast4), accounts ->
        if (toId == null && toLast4 == null) null
        else accounts.find { it.id == toId || (toId == null && it.accountLast4 == toLast4) }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        val initialId = savedStateHandle.get<Long>(EXTRA_TRANSACTION_ID) ?: -1L
        if (initialId != -1L) {
            enqueueTransaction(initialId)
        } else {
            _uiState.update { it.copy(isLoading = false, shouldClose = true) }
        }
    }

    fun enqueueTransaction(transactionId: Long) {
        if (transactionId == -1L) return
        if (currentActiveId == transactionId || pendingQueue.contains(transactionId)) return

        if (currentActiveId == null) {
            loadTransaction(transactionId)
        } else {
            pendingQueue.addLast(transactionId)
            updateQueueCounts()
        }
    }

    private fun updateQueueCounts() {
        val activeCount = if (currentActiveId != null) 1 else 0
        val total = completedCount + activeCount + pendingQueue.size
        val position = (completedCount + activeCount).coerceAtLeast(1)
        _uiState.update {
            it.copy(
                queuePosition = position,
                queueTotal = total.coerceAtLeast(position)
            )
        }
    }

    private fun loadTransaction(transactionId: Long) {
        currentActiveId = transactionId
        _uiState.update { it.copy(isLoading = true, errorMessage = null, merchantError = null) }
        viewModelScope.launch {
            val txn = withContext(Dispatchers.IO) {
                transactionRepository.getTransactionById(transactionId)
            }
            if (txn == null || txn.isDeleted) {
                advanceOrClose()
                return@launch
            }

            val resolvedSourceAccountId = withContext(Dispatchers.IO) {
                val explicitId = txn.accountId?.takeIf { it.isNotBlank() }
                    ?: txn.fromAccountId?.takeIf { it.isNotBlank() }
                explicitId ?: txn.fromAccount?.takeIf { it.isNotBlank() }?.let { last4 ->
                    accountBalanceRepository.getAccountByLast4(last4)?.id
                }
            }
            val resolvedTargetAccountId = withContext(Dispatchers.IO) {
                val explicitId = txn.toAccountId?.takeIf { it.isNotBlank() }
                explicitId ?: txn.toAccount?.takeIf { it.isNotBlank() }?.let { last4 ->
                    accountBalanceRepository.getAccountByLast4(last4)?.id
                }
            }

            val activeCount = 1
            val total = completedCount + activeCount + pendingQueue.size
            val position = completedCount + activeCount

            val existingTagIds = withContext(Dispatchers.IO) {
                tagRepository.getTagIdsForTransactionSync(txn.id).toSet()
            }
            val tagsById = withContext(Dispatchers.IO) {
                tagRepository.getAllTagsSync().associateBy { it.id }
            }
            val existingPeopleIds = existingTagIds.filter { tagsById[it]?.type == TagType.PERSON }.toSet()
            val existingEventTagIds = existingTagIds.filter { tagsById[it]?.type == TagType.TAG }.toSet()
            val existingDebtMode = withContext(Dispatchers.IO) {
                val entry = personLedgerRepository.getEntriesForTransactionSync(txn.id)
                    .firstOrNull { it.direction == LedgerDirection.LENT || it.direction == LedgerDirection.BORROWED }
                DebtTrackingMode.fromLedgerDirection(entry?.direction)
            }

            _uiState.update {
                TransactionPopupUiState(
                    isLoading = false,
                    originalTransaction = txn,
                    merchant = txn.merchantName,
                    description = txn.description.orEmpty(),
                    category = txn.category.ifBlank { "Miscellaneous" },
                    subcategory = txn.subcategory?.takeIf { s -> s.isNotBlank() },
                    transactionType = txn.transactionType,
                    selectedAccountId = resolvedSourceAccountId,
                    targetAccountId = resolvedTargetAccountId,
                    categoryChanged = false,
                    rememberCategoryForMerchant = false,
                    showRawSms = false,
                    queuePosition = position,
                    queueTotal = total,
                    selectedPeopleIds = existingPeopleIds,
                    selectedEventTagIds = existingEventTagIds,
                    debtTrackingMode = existingDebtMode
                )
            }
        }
    }

    fun updateMerchant(value: String) {
        _uiState.update {
            it.copy(
                merchant = value,
                merchantError = null,
                errorMessage = null
            )
        }
    }

    fun updateDescription(value: String) {
        _uiState.update { it.copy(description = value, errorMessage = null) }
    }

    fun updatePeople(personIds: Set<Long>) {
        _uiState.update {
            it.copy(
                selectedPeopleIds = personIds,
                debtTrackingMode = if (personIds.isEmpty()) DebtTrackingMode.NONE else it.debtTrackingMode
            )
        }
    }

    fun updateEventTags(tagIds: Set<Long>) {
        _uiState.update { it.copy(selectedEventTagIds = tagIds) }
    }

    fun updateDebtTrackingMode(mode: DebtTrackingMode) {
        _uiState.update { it.copy(debtTrackingMode = mode) }
    }

    fun quickCreateTag(name: String, type: TagType, onCreated: (TagEntity) -> Unit) {
        viewModelScope.launch {
            tagRepository.getOrCreateTag(name, type)?.let(onCreated)
        }
    }

    fun updateCategory(category: String, subcategory: String?) {
        viewModelScope.launch {
            val useCatAsMerchant = userPreferencesRepository.useCategoryAsMerchant.first()
            _uiState.update { state ->
                val effectiveCategory = category.ifBlank { "Miscellaneous" }
                val effectiveSub = subcategory?.takeIf { it.isNotBlank() }
                val newMerchant = if (useCatAsMerchant) {
                    val preferred = effectiveSub ?: effectiveCategory
                    if (preferred.isNotBlank()) preferred else state.merchant
                } else {
                    state.merchant
                }
                val changed = !effectiveCategory.equals(state.originalTransaction?.category, ignoreCase = true) ||
                    effectiveSub != state.originalTransaction?.subcategory?.takeIf { it.isNotBlank() }
                state.copy(
                    category = effectiveCategory,
                    subcategory = effectiveSub,
                    merchant = newMerchant,
                    merchantError = if (newMerchant.isNotBlank()) null else state.merchantError,
                    categoryChanged = changed,
                    errorMessage = null
                )
            }
        }
    }

    fun updateTransactionType(type: TransactionType) {
        _uiState.update { state ->
            if (state.transactionType == type) return@update state
            val updatedCategory = when (type) {
                TransactionType.TRANSFER -> "Transfer"
                else -> if (state.transactionType == TransactionType.TRANSFER) "Miscellaneous" else state.category
            }
            val updatedSubcategory = if (type == TransactionType.TRANSFER) null else state.subcategory
            state.copy(
                transactionType = type,
                category = updatedCategory,
                subcategory = updatedSubcategory,
                errorMessage = null
            )
        }
    }

    fun updateAccount(account: AccountBalanceEntity?) {
        _uiState.update { it.copy(selectedAccountId = account?.id, errorMessage = null) }
    }

    fun updateTargetAccount(account: AccountBalanceEntity?) {
        _uiState.update { it.copy(targetAccountId = account?.id, errorMessage = null) }
    }

    fun toggleRememberCategory(enabled: Boolean) {
        _uiState.update { it.copy(rememberCategoryForMerchant = enabled) }
    }

    fun toggleRawSms() {
        _uiState.update { it.copy(showRawSms = !it.showRawSms) }
    }

    fun saveAndAdvance() {
        val state = _uiState.value
        val original = state.originalTransaction ?: return
        if (!com.reddy.vittify.data.sync.model.canEditOwnerRecord(
                recordOwnerId = original.ownerId,
                myDeviceId = p2pPreferences.getDeviceId(),
                partnerDeviceId = p2pPreferences.getPartnerUserId(),
                partnerAllowsEditData = p2pPreferences.isPartnerAllowsEditData()
            )
        ) {
            _uiState.update { it.copy(errorMessage = "Partner has disabled editing shared transactions") }
            return
        }
        val trimmedMerchant = state.merchant.trim()
        if (trimmedMerchant.isEmpty()) {
            _uiState.update {
                it.copy(merchantError = context.getString(R.string.err_merchant_required))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                persistEdits(state, original, trimmedMerchant)
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        context.applicationContext,
                        context.getString(R.string.transaction_popup_saved),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                advanceOrClose()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = e.message ?: "Failed to save changes"
                    )
                }
            }
        }
    }

    fun saveAndShowInApp() {
        val state = _uiState.value
        val original = state.originalTransaction ?: return
        if (!com.reddy.vittify.data.sync.model.canEditOwnerRecord(
                recordOwnerId = original.ownerId,
                myDeviceId = p2pPreferences.getDeviceId(),
                partnerDeviceId = p2pPreferences.getPartnerUserId(),
                partnerAllowsEditData = p2pPreferences.isPartnerAllowsEditData()
            )
        ) {
            _uiState.update { it.copy(openInAppTransactionId = original.id) }
            return
        }
        val trimmedMerchant = state.merchant.trim()

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                if (trimmedMerchant.isNotEmpty()) {
                    persistEdits(state, original, trimmedMerchant)
                }
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        openInAppTransactionId = original.id
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = e.message ?: "Failed to save changes"
                    )
                }
            }
        }
    }

    fun discardCurrentAndAdvance() {
        val original = _uiState.value.originalTransaction ?: return
        if (!com.reddy.vittify.data.sync.model.canDeleteOwnerRecord(
                recordOwnerId = original.ownerId,
                myDeviceId = p2pPreferences.getDeviceId(),
                partnerDeviceId = p2pPreferences.getPartnerUserId(),
                partnerAllowsDeleteData = p2pPreferences.isPartnerAllowsDeleteData()
            )
        ) {
            _uiState.update { it.copy(errorMessage = "Partner has disabled deleting shared transactions") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true, errorMessage = null) }
            try {
                withContext(Dispatchers.IO) {
                    transactionRepository.deleteTransaction(original)
                }
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        context.applicationContext,
                        context.getString(R.string.transaction_deleted),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                advanceOrClose()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isDeleting = false,
                        errorMessage = e.message ?: "Failed to delete transaction"
                    )
                }
            }
        }
    }

    private suspend fun persistEdits(
        state: TransactionPopupUiState,
        original: TransactionEntity,
        trimmedMerchant: String
    ) {
        withContext(Dispatchers.IO) {
            val accounts = availableAccounts.value.ifEmpty {
                accountBalanceRepository.getAllLatestBalances().first()
            }
            val sourceAccount = state.selectedAccountId?.let { id ->
                accounts.find { it.id == id } ?: accountBalanceRepository.getAccountById(id)
            }
            val destAccount = state.targetAccountId?.let { id ->
                accounts.find { it.id == id } ?: accountBalanceRepository.getAccountById(id)
            }

            val finalCurrency = sourceAccount?.currency ?: original.currency
            val finalTargetAmount = if (state.transactionType == TransactionType.TRANSFER) {
                if (destAccount != null && !destAccount.currency.equals(finalCurrency, ignoreCase = true)) {
                    currencyConversionService.convertAmount(
                        amount = original.amount,
                        fromCurrency = finalCurrency,
                        toCurrency = destAccount.currency,
                        date = original.dateTime.toLocalDate()
                    )
                } else {
                    original.amount
                }
            } else {
                null
            }

            val updated = original.copy(
                merchantName = trimmedMerchant,
                description = state.description.trim().ifBlank { null },
                category = if (state.transactionType == TransactionType.TRANSFER) "Transfer" else state.category,
                subcategory = if (state.transactionType == TransactionType.TRANSFER) null else state.subcategory,
                transactionType = state.transactionType,
                accountId = sourceAccount?.id ?: original.accountId,
                fromAccountId = sourceAccount?.id ?: original.fromAccountId,
                fromAccount = sourceAccount?.accountLast4 ?: original.fromAccount,
                toAccountId = if (state.transactionType == TransactionType.TRANSFER) {
                    destAccount?.id ?: original.toAccountId
                } else {
                    null
                },
                toAccount = if (state.transactionType == TransactionType.TRANSFER) {
                    destAccount?.accountLast4 ?: original.toAccount
                } else {
                    null
                },
                currency = finalCurrency,
                targetAmount = finalTargetAmount,
                uuid = if (original.uuid.isBlank()) UUID.randomUUID().toString() else original.uuid,
                updatedAt = LocalDateTime.now()
            )

            transactionBalanceService.updateTransaction(original, updated)
            transactionRepository.updateTransaction(updated)

            tagRepository.replaceTransactionTags(
                transactionId = updated.id,
                tagIds = state.selectedPeopleIds + state.selectedEventTagIds
            )
            val ledgerDir = state.debtTrackingMode.toLedgerDirection()
            if (ledgerDir != null && state.selectedPeopleIds.isNotEmpty() && updated.amount > java.math.BigDecimal.ZERO) {
                val count = java.math.BigDecimal(state.selectedPeopleIds.size)
                val base = updated.amount.divide(count, 2, java.math.RoundingMode.DOWN)
                val rem = updated.amount - base.multiply(count)
                val entries = state.selectedPeopleIds.toList().mapIndexed { idx, pid ->
                    PersonLedgerEntryEntity(
                        personTagId = pid,
                        transactionId = updated.id,
                        direction = ledgerDir,
                        amount = if (idx == 0) base + rem else base,
                        currency = updated.currency,
                        note = updated.description ?: updated.merchantName,
                        dateTime = updated.dateTime,
                        ownerId = updated.ownerId
                    )
                }
                personLedgerRepository.replaceDebtEntriesForTransaction(updated.id, entries)
            } else {
                personLedgerRepository.replaceDebtEntriesForTransaction(updated.id, emptyList())
            }

            if (state.rememberCategoryForMerchant &&
                state.transactionType != TransactionType.TRANSFER &&
                updated.merchantName.isNotBlank() &&
                updated.category.isNotBlank()
            ) {
                merchantMappingRepository.setMapping(updated.merchantName, updated.category)
            }
        }
    }

    private fun advanceOrClose() {
        completedCount++
        val nextId = pendingQueue.removeFirstOrNull()
        if (nextId != null) {
            loadTransaction(nextId)
        } else {
            currentActiveId = null
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isSaving = false,
                    isDeleting = false,
                    shouldClose = true
                )
            }
        }
    }
}
