package com.reddy.vittify.presentation.ui.features.tags

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.data.database.entity.LedgerDirection
import com.reddy.vittify.data.database.entity.PersonLedgerEntryEntity
import com.reddy.vittify.data.database.entity.TagEntity
import com.reddy.vittify.data.database.entity.TagType
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.repository.CurrencyRepository
import com.reddy.vittify.data.repository.PersonBalanceSummary
import com.reddy.vittify.data.repository.PersonLedgerRepository
import com.reddy.vittify.data.repository.TagRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.model.coupleViewState
import com.reddy.vittify.data.sync.model.filterByViewMode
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
        currencyRepository.effectiveBaseCurrencyCode,
        combine(p2pPreferences.coupleViewState, currencyConversionService.rateChangeTrigger) { c, _ -> c }
    ) { tagMaps, allTxns, ledgerEntries, baseCurrency, coupleState ->
        RawTagInputs(tagMaps, allTxns, ledgerEntries, baseCurrency, coupleState)
    }

    private data class RawTagInputs(
        val tagMaps: com.reddy.vittify.data.repository.TransactionTagMaps,
        val allTxns: List<TransactionEntity>,
        val ledgerEntries: List<PersonLedgerEntryEntity>,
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
        val visibleTags = raw.tagMaps.tagsById.values.toList().filterByViewMode(
            raw.coupleState.viewMode,
            raw.coupleState.coupleEnabled,
            myDeviceId,
            raw.coupleState.partnerDeviceId
        ) { it.ownerId }

        val visibleTxns = raw.allTxns.filterByViewMode(
            raw.coupleState.viewMode,
            raw.coupleState.coupleEnabled,
            myDeviceId,
            raw.coupleState.partnerDeviceId
        ) { it.ownerId }.filter { !it.isDeleted }

        val settlementIds = raw.ledgerEntries
            .filter { it.transactionId != null && (it.direction == LedgerDirection.SETTLEMENT_RECEIVED || it.direction == LedgerDirection.SETTLEMENT_PAID) }
            .mapNotNull { it.transactionId }
            .toSet()

        val itemsByTx = visibleTxns.associate { tx ->
            tx.id to transactionRepository.getItemsForTransactionSync(tx.id)
        }

        val balances = personLedgerRepository.computeBalancesByPerson(
            tags = visibleTags,
            entries = raw.ledgerEntries,
            displayCurrency = raw.baseCurrency
        )

        val models = visibleTags
            .filter { showArchived || !it.isArchived }
            .map { tag ->
                var spent = BigDecimal.ZERO
                var txCount = 0
                for (tx in visibleTxns) {
                    if (tx.id in settlementIds) continue
                    if (tx.transactionType != TransactionType.EXPENSE && tx.transactionType != TransactionType.CREDIT) continue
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
            allLedgerEntriesByPerson = raw.ledgerEntries.groupBy { it.personTagId }.toImmutableMap(),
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
            tagRepository.setArchived(tagId, archived)
        }
    }

    fun requestDeleteTag(tag: TagEntity) {
        viewModelScope.launch {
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
            personLedgerRepository.deleteEntry(entryId)
        }
    }
}
