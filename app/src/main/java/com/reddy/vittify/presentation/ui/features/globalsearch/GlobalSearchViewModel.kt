package com.reddy.vittify.presentation.ui.features.globalsearch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.data.preferences.GlobalSearchPreferences
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.TransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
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
    private val transactionRepository: TransactionRepository,
    private val accountBalanceRepository: AccountBalanceRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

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
        allAccounts
    ) { query, prefs, accounts ->
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            GlobalSearchUiState(
                query = query,
                isSearching = false,
                preferences = prefs,
                results = GlobalSearchGroupedResults()
            )
        } else {
            val matchingAccounts = if (prefs.includeAccounts) {
                accounts.asSequence()
                    .filter { account ->
                        account.bankName.contains(trimmed, ignoreCase = true) ||
                            (account.accountName?.contains(trimmed, ignoreCase = true) == true) ||
                            account.accountLast4.contains(trimmed)
                    }
                    .take(prefs.resultsPerType)
                    .map(GlobalSearchAccountUiItem::fromEntity)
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
        preferences
    ) { query, prefs -> query.trim() to prefs }
        .flatMapLatest { (trimmed, prefs) ->
            flow {
                if (trimmed.isEmpty() || !prefs.includeTransactions) {
                    emit(persistentListOf())
                } else {
                    val transactions = transactionRepository.searchTransactionsForGlobal(
                        query = trimmed,
                        limit = prefs.resultsPerType
                    )
                    emit(transactions.map(GlobalSearchTransactionUiItem::fromEntity).toImmutableList())
                }
            }
        }
        .flowOn(Dispatchers.Default)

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
