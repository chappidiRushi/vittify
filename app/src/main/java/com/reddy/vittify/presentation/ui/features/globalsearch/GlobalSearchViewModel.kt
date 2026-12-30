package com.reddy.vittify.presentation.ui.features.globalsearch

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.data.preferences.GlobalSearchPreferences
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.ViewMode
import com.reddy.vittify.data.sync.model.coupleViewState
import com.reddy.vittify.data.sync.model.filterByViewMode
import com.reddy.vittify.data.sync.model.isPartnerOwnerRecord
import com.reddy.vittify.data.sync.model.resolveRecordOwnerId
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class GlobalSearchViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val transactionRepository: TransactionRepository,
    private val accountBalanceRepository: AccountBalanceRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val p2pPreferences: P2pSyncPreferencesRepository
) : ViewModel() {

    private val accountPrefs by lazy {
        context.getSharedPreferences("account_prefs", Context.MODE_PRIVATE)
    }

    val preferences: StateFlow<GlobalSearchPreferences> =
        userPreferencesRepository.globalSearchPreferences
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = GlobalSearchPreferences()
            )

    private val allAccounts = accountBalanceRepository.getAllLatestBalances()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val instantResultsFlow = combine(
        _searchQuery,
        preferences,
        allAccounts,
        p2pPreferences.coupleViewState,
        p2pPreferences.partnerAllowsSeeBalancesFlow
    ) { query, prefs, accounts, coupleState, partnerAllowsSeeBalances ->
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            GlobalSearchUiState(
                query = query,
                isSearching = false,
                preferences = prefs,
                results = GlobalSearchGroupedResults()
            )
        } else {
            val myDeviceId = p2pPreferences.getDeviceId()
            val partnerId = coupleState.partnerDeviceId
            val hiddenKeys = accountPrefs.getStringSet("hidden_accounts", emptySet()).orEmpty()
            val visibleAccounts = accounts
                .filterByViewMode(coupleState.viewMode, coupleState.coupleEnabled, myDeviceId, partnerId) { it.ownerId }
                .filter { acc ->
                    if (!partnerAllowsSeeBalances && isPartnerOwnerRecord(acc.ownerId, myDeviceId, partnerId)) {
                        return@filter false
                    }
                    acc.id !in hiddenKeys && "${acc.bankName}_${acc.accountLast4}" !in hiddenKeys
                }
            val matchingAccounts = if (prefs.includeAccounts) {
                visibleAccounts.asSequence()
                    .filter { account ->
                        account.bankName.contains(trimmed, ignoreCase = true) ||
                            (account.accountName?.contains(trimmed, ignoreCase = true) == true) ||
                            account.accountLast4.contains(trimmed)
                    }
                    .take(prefs.resultsPerType)
                    .map { acc ->
                        val ownerLabel = if (coupleState.coupleEnabled && coupleState.viewMode != ViewMode.PERSONAL) {
                            if (isPartnerOwnerRecord(acc.ownerId, myDeviceId, partnerId)) {
                                coupleState.partnerName ?: "Partner"
                            } else {
                                "Me"
                            }
                        } else null
                        GlobalSearchAccountUiItem.fromEntity(acc, ownerLabel)
                    }
                    .toImmutableList()
            } else {
                persistentListOf()
            }

            val matchingSettings = if (prefs.includeSettings) {
                GlobalSearchIndex.allSettings.asSequence()
                    .filter { setting ->
                        setting.title.contains(trimmed, ignoreCase = true) ||
                            setting.subtitle.contains(trimmed, ignoreCase = true) ||
                            (setting.parentSection?.contains(trimmed, ignoreCase = true) == true) ||
                            setting.keywords.any { it.contains(trimmed, ignoreCase = true) }
                    }
                    .take(prefs.resultsPerType)
                    .toImmutableList()
            } else {
                persistentListOf()
            }

            val matchingPages = if (prefs.includePages) {
                GlobalSearchIndex.allPages.asSequence()
                    .filter { page ->
                        page.title.contains(trimmed, ignoreCase = true) ||
                            page.subtitle.contains(trimmed, ignoreCase = true) ||
                            page.keywords.any { it.contains(trimmed, ignoreCase = true) }
                    }
                    .take(prefs.resultsPerType)
                    .toImmutableList()
            } else {
                persistentListOf()
            }

            GlobalSearchUiState(
                query = query,
                isSearching = false,
                preferences = prefs,
                results = GlobalSearchGroupedResults(
                    accounts = matchingAccounts,
                    settings = matchingSettings,
                    transactions = persistentListOf(),
                    pages = matchingPages
                )
            )
        }
    }.flowOn(Dispatchers.Default)

    private val transactionSearchFlow = combine(
        _searchQuery.debounce(150).distinctUntilChanged(),
        preferences,
        allAccounts,
        p2pPreferences.coupleViewState
    ) { query, prefs, accounts, coupleState ->
        SearchTxInput(query.trim(), prefs, accounts, coupleState)
    }
        .flatMapLatest { input ->
            flow {
                if (input.trimmed.isEmpty() || !input.prefs.includeTransactions) {
                    emit(persistentListOf())
                } else {
                    val myDeviceId = p2pPreferences.getDeviceId()
                    val partnerId = input.coupleState.partnerDeviceId
                    val accountOwnerById = input.accounts.associate { it.id to it.ownerId }
                    val unambiguousLast4Owner = input.accounts
                        .filter { it.accountLast4.isNotBlank() }
                        .groupBy { it.accountLast4 }
                        .mapNotNull { (last4, list) ->
                            val owners = list.map { it.ownerId }.filter { it.isNotBlank() }.distinct()
                            if (owners.size == 1) last4 to owners.first() else null
                        }
                        .toMap()

                    val transactions = transactionRepository.searchTransactionsForGlobal(
                        query = input.trimmed,
                        limit = (input.prefs.resultsPerType * 3).coerceAtLeast(30)
                    ).filterByViewMode(
                        input.coupleState.viewMode,
                        input.coupleState.coupleEnabled,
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
                    }.take(input.prefs.resultsPerType)
                    emit(transactions.map(GlobalSearchTransactionUiItem::fromEntity).toImmutableList())
                }
            }
        }
        .flowOn(Dispatchers.Default)

    private data class SearchTxInput(
        val trimmed: String,
        val prefs: GlobalSearchPreferences,
        val accounts: List<com.reddy.vittify.data.database.entity.AccountBalanceEntity>,
        val coupleState: com.reddy.vittify.data.sync.model.CoupleViewState
    )

    val uiState: StateFlow<GlobalSearchUiState> = combine(
        instantResultsFlow,
        transactionSearchFlow
    ) { state, transactions ->
        if (state.query.trim().isEmpty()) {
            state.copy(results = GlobalSearchGroupedResults())
        } else {
            state.copy(
                results = state.results.copy(
                    transactions = if (state.preferences.includeTransactions) {
                        transactions
                    } else {
                        persistentListOf()
                    }
                )
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GlobalSearchUiState()
    )

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onQueryChange(query: String) = onSearchQueryChange(query)

    fun clearSearch() {
        _searchQuery.value = ""
    }

    fun toggleAccounts(enabled: Boolean) {
        viewModelScope.launch { userPreferencesRepository.updateGlobalSearchAccounts(enabled) }
    }

    fun toggleSettings(enabled: Boolean) {
        viewModelScope.launch { userPreferencesRepository.updateGlobalSearchSettings(enabled) }
    }

    fun toggleTransactions(enabled: Boolean) {
        viewModelScope.launch { userPreferencesRepository.updateGlobalSearchTransactions(enabled) }
    }

    fun togglePages(enabled: Boolean) {
        viewModelScope.launch { userPreferencesRepository.updateGlobalSearchPages(enabled) }
    }

    fun updateResultsPerType(count: Int) {
        viewModelScope.launch { userPreferencesRepository.updateGlobalSearchResultsPerType(count) }
    }
}
