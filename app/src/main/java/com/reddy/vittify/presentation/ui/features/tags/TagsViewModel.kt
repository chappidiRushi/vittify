package com.reddy.vittify.presentation.ui.features.tags

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.LedgerDirection
import com.reddy.vittify.data.database.entity.PersonLedgerEntryEntity
import com.reddy.vittify.data.database.entity.TagEntity
import com.reddy.vittify.data.database.entity.TagType
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.CurrencyRepository
import com.reddy.vittify.data.repository.PersonBalanceSummary
import com.reddy.vittify.data.repository.PersonLedgerRepository
import com.reddy.vittify.data.repository.TagRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.model.canDeleteOwnerRecord
import com.reddy.vittify.data.sync.model.canEditOwnerRecord
import com.reddy.vittify.data.sync.model.coupleViewState
import com.reddy.vittify.data.sync.model.filterByViewMode
import com.reddy.vittify.data.sync.model.isLocalOwnerRecord
import com.reddy.vittify.data.sync.model.resolveRecordOwnerId
import com.reddy.vittify.domain.model.ScopeMatcher
import com.reddy.vittify.utils.ImageUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.LocalDateTime
import javax.inject.Inject

@Immutable
data class TagUsageUiModel(
    val tag: TagEntity,
    val totalSpent: BigDecimal,
    val transactionCount: Int,
    val balanceSummary: PersonBalanceSummary? = null
)

@Immutable
data class TagsUiState(
    val isLoading: Boolean = true,
    val selectedTab: TagType = TagType.PERSON,
    val showArchived: Boolean = false,
    val baseCurrency: String = "INR",
    val people: ImmutableList<TagUsageUiModel> = persistentListOf(),
    val tags: ImmutableList<TagUsageUiModel> = persistentListOf(),
    val allTags: ImmutableList<TagEntity> = persistentListOf(),
    val allLedgerEntriesByPerson: ImmutableMap<Long, List<PersonLedgerEntryEntity>> = persistentMapOf(),
    val selectedPersonId: Long? = null,
    val deleteWarningBudgets: List<String> = emptyList(),
    val pendingDeleteTag: TagEntity? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class TagsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tagRepository: TagRepository,
    private val personLedgerRepository: PersonLedgerRepository,
    private val transactionRepository: TransactionRepository,
    private val accountBalanceRepository: AccountBalanceRepository,
    private val currencyRepository: CurrencyRepository,
    private val currencyConversionService: CurrencyConversionService,
    private val p2pPreferences: P2pSyncPreferencesRepository
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(TagType.PERSON)
    private val _showArchived = MutableStateFlow(false)
    private val _selectedPersonId = MutableStateFlow<Long?>(null)
    private val _deleteWarning = MutableStateFlow<Pair<TagEntity?, List<String>>>(null to emptyList())
    private val _errorMessage = MutableStateFlow<String?>(null)

    private val rawDataFlow = combine(
        tagRepository.observeTagMaps(),
        transactionRepository.getAllTransactions(),
        personLedgerRepository.getAllEntries(),
        accountBalanceRepository.getAllLatestBalances(),
        combine(
            currencyRepository.effectiveBaseCurrencyCode,
            p2pPreferences.coupleViewState,
            currencyConversionService.rateChangeTrigger
        ) { baseCurrency, coupleState, _ -> baseCurrency to coupleState }
    ) { tagMaps, allTxns, ledgerEntries, accounts, (baseCurrency, coupleState) ->
        RawTagInputs(tagMaps, allTxns, ledgerEntries, accounts, baseCurrency, coupleState)
    }

    private data class RawTagInputs(
        val tagMaps: com.reddy.vittify.data.repository.TransactionTagMaps,
        val allTxns: List<TransactionEntity>,
        val ledgerEntries: List<PersonLedgerEntryEntity>,
        val accounts: List<AccountBalanceEntity>,
        val baseCurrency: String,
        val coupleState: com.reddy.vittify.data.sync.model.CoupleViewState
    )

    val uiState: StateFlow<TagsUiState> = combine(
        rawDataFlow,
        _selectedTab,
        _showArchived,
        _selectedPersonId,
        combine(_deleteWarning, _errorMessage) { d, e -> d to e }
    ) { raw, tab, showArchived, selectedPersonId, (delPair, err) ->
        val myDeviceId = p2pPreferences.getDeviceId()
        val partnerId = raw.coupleState.partnerDeviceId
        val accountOwnerById = raw.accounts.associate { it.id to it.ownerId }
        val unambiguousLast4Owner = raw.accounts
            .filter { it.accountLast4.isNotBlank() }
            .groupBy { it.accountLast4 }
            .mapNotNull { (last4, list) ->
                val owners = list.map { it.ownerId }.filter { it.isNotBlank() }.distinct()
                if (owners.size == 1) last4 to owners.first() else null
            }
            .toMap()

        val ccAccountIds = raw.accounts.filter { it.isCreditCard }.map { it.id }.toSet()
        val ccLast4Keys = raw.accounts.filter { it.isCreditCard && it.accountLast4.isNotBlank() }
            .map { "${it.accountLast4}|${isLocalOwnerRecord(it.ownerId, myDeviceId, partnerId)}" }
            .toSet()

        val visibleTxns = raw.allTxns.filter { !it.isDeleted }.filterByViewMode(
            raw.coupleState.viewMode,
            raw.coupleState.coupleEnabled,
            myDeviceId,
            partnerId
        ) { tx ->
            resolveRecordOwnerId(
                recordOwnerId = tx.ownerId,
                accountId = tx.fromAccountId ?: tx.toAccountId,
                accountLast4 = tx.fromAccount ?: tx.toAccount,
                accountOwnerById = accountOwnerById,
                unambiguousLast4Owner = unambiguousLast4Owner,
                fallbackOwnerId = myDeviceId
            )
        }
        val visibleTxIds = visibleTxns.map { it.id }.toSet()
        val txOwnerById = visibleTxns.associateBy { it.id }

        val visibleLedgerEntries = raw.ledgerEntries.filterByViewMode(
            raw.coupleState.viewMode,
            raw.coupleState.coupleEnabled,
            myDeviceId,
            partnerId
        ) { entry ->
            val linkedTx = entry.transactionId?.let { txOwnerById[it] }
            linkedTx?.let {
                resolveRecordOwnerId(
                    recordOwnerId = entry.ownerId.ifBlank { it.ownerId },
                    accountId = it.fromAccountId ?: it.toAccountId,
                    accountLast4 = it.fromAccount ?: it.toAccount,
                    accountOwnerById = accountOwnerById,
                    unambiguousLast4Owner = unambiguousLast4Owner,
                    fallbackOwnerId = myDeviceId
                )
            } ?: entry.ownerId
        }

        val itemsByTx = visibleTxns.associate { tx ->
            tx.id to transactionRepository.getItemsForTransactionSync(tx.id)
        }
        val referencedTagIds = buildSet {
            visibleTxns.forEach { tx -> addAll(raw.tagMaps.txTagIds[tx.id].orEmpty()) }
            itemsByTx.values.flatten().forEach { item -> addAll(raw.tagMaps.itemTagIds[item.id].orEmpty()) }
            visibleLedgerEntries.forEach { add(it.personTagId) }
        }
        val visibleTags = raw.tagMaps.tagsById.values.toList().filter { tag ->
            val matchesMode = listOf(tag).filterByViewMode(
                raw.coupleState.viewMode,
                raw.coupleState.coupleEnabled,
                myDeviceId,
                partnerId
            ) { it.ownerId }.isNotEmpty()
            matchesMode || tag.id in referencedTagIds
        }

        val settlementIds = visibleLedgerEntries
            .filter { it.transactionId != null && (it.direction == LedgerDirection.SETTLEMENT_RECEIVED || it.direction == LedgerDirection.SETTLEMENT_PAID) }
            .mapNotNull { it.transactionId }
            .toSet()

        val balances = personLedgerRepository.computeBalancesByPerson(
            tags = visibleTags,
            entries = visibleLedgerEntries,
            displayCurrency = raw.baseCurrency
        )

        val models = visibleTags
            .filter { showArchived || !it.isArchived }
            .map { tag ->
                var spent = BigDecimal.ZERO
                var txCount = 0
                for (tx in visibleTxns) {
                    if (tx.id in settlementIds) continue
                    val isCreditCardCharge = tx.transactionType == TransactionType.CREDIT && (
                        tx.fromAccountId in ccAccountIds ||
                            "${tx.fromAccount.orEmpty()}|${isLocalOwnerRecord(tx.ownerId, myDeviceId, partnerId)}" in ccLast4Keys
                        )
                    if (tx.transactionType != TransactionType.EXPENSE && !isCreditCardCharge) continue
                    val items = itemsByTx[tx.id].orEmpty()
                    val txTags = raw.tagMaps.txTagIds[tx.id].orEmpty()
                    val attr = ScopeMatcher.amountForTag(
                        transaction = tx,
                        items = items,
                        txTagIds = txTags,
                        itemTagIds = raw.tagMaps.itemTagIds,
                        tagId = tag.id,
                        convertAmount = { amt ->
                            if (!tx.currency.equals(raw.baseCurrency, ignoreCase = true)) {
                                currencyConversionService.convertAmount(amt, tx.currency, raw.baseCurrency)
                            } else amt
                        }
                    )
                    if (attr != null) {
                        spent += attr
                        txCount++
                    }
                }
                TagUsageUiModel(
                    tag = tag,
                    totalSpent = spent,
                    transactionCount = txCount,
                    balanceSummary = if (tag.type == TagType.PERSON) balances[tag.id] else null
                )
            }

        val people = models.filter { it.tag.type == TagType.PERSON }
            .sortedWith(compareBy<TagUsageUiModel> { it.tag.isArchived }.thenBy { it.tag.name.lowercase() })
            .toImmutableList()
        val tags = models.filter { it.tag.type == TagType.TAG }
            .sortedWith(compareBy<TagUsageUiModel> { it.tag.isArchived }.thenBy { it.tag.name.lowercase() })
            .toImmutableList()

        TagsUiState(
            isLoading = false,
            selectedTab = tab,
            showArchived = showArchived,
            baseCurrency = raw.baseCurrency,
            people = people,
            tags = tags,
            allTags = visibleTags.toImmutableList(),
            allLedgerEntriesByPerson = visibleLedgerEntries.groupBy { it.personTagId }.toImmutableMap(),
            selectedPersonId = selectedPersonId,
            pendingDeleteTag = delPair.first,
            deleteWarningBudgets = delPair.second,
            errorMessage = err
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TagsUiState())

    fun selectTab(type: TagType) {
        _selectedTab.value = type
    }

    fun toggleShowArchived() {
        _showArchived.update { !it }
    }

    fun openPersonLedger(personId: Long?) {
        _selectedPersonId.value = personId
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun createTag(
        name: String,
        type: TagType,
        color: String,
        iconName: String = "",
        onSuccess: (TagEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val resolvedIconName = if (type == TagType.PERSON && iconName.isNotBlank()) {
                persistPersonAvatarUri(iconName)
            } else {
                iconName
            }
            tagRepository.createTag(name, type, color, resolvedIconName)
                .onSuccess { onSuccess(it) }
                .onFailure { _errorMessage.value = it.message ?: "Failed to create" }
        }
    }

    fun quickCreateTag(name: String, type: TagType, onCreated: (TagEntity) -> Unit) {
        viewModelScope.launch {
            val tag = tagRepository.getOrCreateTag(name, type)
            if (tag != null) onCreated(tag)
        }
    }

    fun updateTag(
        tag: TagEntity,
        newName: String,
        newColor: String,
        newIconName: String = tag.iconName,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            if (!canEditOwnerRecord(tag.ownerId, p2pPreferences.getDeviceId(), p2pPreferences.getPartnerDeviceId(), p2pPreferences.partnerAllowsEditData())) {
                _errorMessage.value = "Read-only: partner editing is disabled"
                return@launch
            }
            val resolvedIconName = if (tag.type == TagType.PERSON && newIconName.isNotBlank()) {
                persistPersonAvatarUri(newIconName)
            } else {
                newIconName
            }
            tagRepository.updateTag(tag.copy(name = newName, color = newColor, iconName = resolvedIconName))
                .onSuccess { onSuccess() }
                .onFailure { _errorMessage.value = it.message ?: "Failed to update" }
        }
    }

    private suspend fun persistPersonAvatarUri(rawUri: String): String {
        val parsed = runCatching { Uri.parse(rawUri) }.getOrNull() ?: return ""
        val persisted = withContext(Dispatchers.IO) {
            ImageUtils.saveImageToInternalStorage(context, parsed, "person")
        }
        return persisted?.toString() ?: rawUri
    }

    fun setArchived(tagId: Long, archived: Boolean) {
        viewModelScope.launch {
            val tag = tagRepository.getTagById(tagId)
            if (tag != null && !canEditOwnerRecord(tag.ownerId, p2pPreferences.getDeviceId(), p2pPreferences.getPartnerDeviceId(), p2pPreferences.partnerAllowsEditData())) {
                _errorMessage.value = "Read-only: partner editing is disabled"
                return@launch
            }
            tagRepository.setArchived(tagId, archived)
        }
    }

    fun requestDeleteTag(tag: TagEntity) {
        viewModelScope.launch {
            if (!canDeleteOwnerRecord(tag.ownerId, p2pPreferences.getDeviceId(), p2pPreferences.getPartnerDeviceId(), p2pPreferences.partnerAllowsDeleteData())) {
                _errorMessage.value = "Read-only: partner deletion is disabled"
                return@launch
            }
            val budgets = tagRepository.getBudgetNamesUsingTag(tag.id)
            _deleteWarning.value = tag to budgets
        }
    }

    fun cancelDeleteTag() {
        _deleteWarning.value = null to emptyList()
    }

    fun confirmDeleteTag() {
        val target = _deleteWarning.value.first ?: return
        viewModelScope.launch {
            if (!canDeleteOwnerRecord(target.ownerId, p2pPreferences.getDeviceId(), p2pPreferences.getPartnerDeviceId(), p2pPreferences.partnerAllowsDeleteData())) {
                _errorMessage.value = "Read-only: partner deletion is disabled"
                _deleteWarning.value = null to emptyList()
                return@launch
            }
            tagRepository.deleteTag(target.id)
            if (_selectedPersonId.value == target.id) {
                _selectedPersonId.value = null
            }
            _deleteWarning.value = null to emptyList()
        }
    }

    fun addManualLedgerEntry(
        personTagId: Long,
        direction: LedgerDirection,
        amount: BigDecimal,
        currency: String,
        note: String?,
        settledEntryId: Long? = null,
        onSuccess: () -> Unit = {}
    ) {
        if (amount <= BigDecimal.ZERO) {
            _errorMessage.value = "Amount must be greater than zero"
            return
        }
        viewModelScope.launch {
            val tag = tagRepository.getTagById(personTagId)
            if (tag != null && !canEditOwnerRecord(tag.ownerId, p2pPreferences.getDeviceId(), p2pPreferences.getPartnerDeviceId(), p2pPreferences.partnerAllowsEditData())) {
                _errorMessage.value = "Read-only: partner editing is disabled"
                return@launch
            }
            personLedgerRepository.addEntry(
                personTagId = personTagId,
                direction = direction,
                amount = amount,
                currency = currency,
                settledEntryId = settledEntryId,
                note = note,
                dateTime = LocalDateTime.now()
            )
            onSuccess()
        }
    }

    fun deleteLedgerEntry(entryId: Long) {
        viewModelScope.launch {
            val existing = personLedgerRepository.getAllEntriesSync().find { it.id == entryId }
            if (existing != null && !canDeleteOwnerRecord(existing.ownerId, p2pPreferences.getDeviceId(), p2pPreferences.getPartnerDeviceId(), p2pPreferences.partnerAllowsDeleteData())) {
                _errorMessage.value = "Read-only: partner deletion is disabled"
                return@launch
            }
            personLedgerRepository.deleteEntry(entryId)
        }
    }
}
