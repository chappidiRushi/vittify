package com.reddy.vittify.presentation.ui.features.accounts

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.CardEntity
import com.reddy.vittify.data.database.entity.CardType
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.CardRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.domain.usecase.AddTransactionUseCase
import com.reddy.vittify.data.database.entity.TransactionType as DBTransactionType
import com.reddy.vittify.utils.CurrencyFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.math.BigDecimal
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import com.reddy.vittify.R
import com.reddy.vittify.utils.IconResolutionUtils
import androidx.core.content.edit

import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.ViewMode
import com.reddy.vittify.data.sync.model.filterByViewMode
import com.reddy.vittify.data.sync.model.coupleViewState

data class ManageAccountsUiState(
    val accounts: List<AccountBalanceEntity> = emptyList(),
    val hiddenAccounts: Set<String> = emptySet(),
    val balanceHistory: List<AccountBalanceEntity> = emptyList(),
    val linkedCards: Map<String, List<CardEntity>> = emptyMap(),
    val orphanedCards: List<CardEntity> = emptyList(),
    val duplicateAccountGroups: Map<String, List<AccountBalanceEntity>> = emptyMap(),
    val badAccounts: List<AccountBalanceEntity> = emptyList(),
    val issueCount: Int = 0,
    val isLoading: Boolean = false,
    val mainAccountKey: String? = null,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val isCoupleTrackingEnabled: Boolean = false,
    val activeViewMode: ViewMode = ViewMode.PERSONAL,
    val partnerName: String? = null,
    val myDeviceId: String = "",
    val isDeletingAccount: Boolean = false
)

enum class AccountType {
    SAVINGS,
    CURRENT,
    CREDIT,
    WALLET
}

@HiltViewModel
class ManageAccountsViewModel
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val accountBalanceRepository: AccountBalanceRepository,
    private val cardRepository: CardRepository,
    private val transactionRepository: TransactionRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val addTransactionUseCase: AddTransactionUseCase,
    private val p2pPreferences: P2pSyncPreferencesRepository,
    private val currencyConversionService: CurrencyConversionService
) : ViewModel() {

    private val sharedPrefs = context.getSharedPreferences("account_prefs", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(ManageAccountsUiState())
    val uiState: StateFlow<ManageAccountsUiState> = _uiState.asStateFlow()

    val defaultCurrencyForNewAccounts: StateFlow<String> = combine(
        userPreferencesRepository.defaultCurrencyEnabled,
        userPreferencesRepository.defaultCurrencyCode
    ) { enabled, code ->
        if (enabled && !code.isNullOrBlank()) code else "INR"
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "INR")

    init {
        loadAccounts()
        loadHiddenAccounts()
        loadMainAccount()
        loadCards()
        initializeDefaultWallet()
    }

    private fun initializeDefaultWallet() {
        viewModelScope.launch {
            val wallet = accountBalanceRepository.getLatestBalance("Cash", "wallet")
            if (wallet == null) {
                val baseCurrency = userPreferencesRepository.userPreferences.first().baseCurrency
                accountBalanceRepository.insertBalance(
                    AccountBalanceEntity(
                        bankName = "Cash",
                        accountLast4 = "wallet",
                        balance = BigDecimal.ZERO,
                        timestamp = LocalDateTime.now(),
                        isWallet = true,
                        iconResId = R.drawable.type_finance_dollar_banknote,
                        iconName = "type_finance_dollar_banknote",
                        color = "#4CAF50",
                        currency = baseCurrency
                    )
                )
            }
        }
    }

    fun setViewMode(mode: ViewMode) {
        p2pPreferences.setActiveViewMode(mode)
    }

    private fun loadAccounts() {
        viewModelScope.launch {
            combine(
                accountBalanceRepository.getAllLatestBalances(),
                p2pPreferences.coupleViewState
            ) { accounts, coupleState ->
                val myDeviceId = p2pPreferences.getDeviceId()
                val filteredAccounts = accounts.filterByViewMode(coupleState.viewMode, coupleState.coupleEnabled, myDeviceId, coupleState.partnerDeviceId) { it.ownerId }
                _uiState.update { currentState ->
                    val newState = currentState.copy(
                        accounts = filteredAccounts,
                        isCoupleTrackingEnabled = coupleState.coupleEnabled,
                        activeViewMode = coupleState.viewMode,
                        partnerName = coupleState.partnerName,
                        myDeviceId = myDeviceId
                    )
                    computeDiagnostics(newState)
                }
            }.collectLatest { }
        }
    }

    private fun loadCards() {
        viewModelScope.launch {
            combine(
                cardRepository.getAllCards(),
                p2pPreferences.coupleViewState
            ) { allCards, coupleState ->
                val myDeviceId = p2pPreferences.getDeviceId()
                val filteredCards = allCards.filterByViewMode(coupleState.viewMode, coupleState.coupleEnabled, myDeviceId, coupleState.partnerDeviceId) { it.ownerId }
                // Group cards by linked account ID (with legacy fallback to accountLast4)
                val linkedCardsMap = mutableMapOf<String, MutableList<CardEntity>>()
                val orphaned = mutableListOf<CardEntity>()

                for (card in filteredCards) {
                    val linkKey = card.accountId?.ifBlank { null } ?: card.accountLast4?.ifBlank { null }
                    when {
                        card.cardType == CardType.DEBIT && linkKey != null -> {
                            linkedCardsMap.getOrPut(linkKey) { mutableListOf() }.add(card)
                        }
                        card.cardType == CardType.DEBIT -> {
                            orphaned.add(card)
                        }
                    // Credit cards are not orphaned, they're standalone
                    }
                }

                _uiState.update { currentState ->
                    val newState = currentState.copy(linkedCards = linkedCardsMap, orphanedCards = orphaned)
                    computeDiagnostics(newState)
                }
            }.collectLatest { }
        }
    }

    private fun loadHiddenAccounts() {
        val hidden = sharedPrefs.getStringSet("hidden_accounts", emptySet()) ?: emptySet()
        _uiState.update { currentState ->
            val newState = currentState.copy(hiddenAccounts = hidden)
            computeDiagnostics(newState)
        }
    }

    private fun computeDiagnostics(state: ManageAccountsUiState): ManageAccountsUiState {
        val accounts = state.accounts
        val hidden = state.hiddenAccounts

        // 1. Detect duplicate accounts by bank + last4 (excluding wallets),
        // so two different banks sharing the same last 4 digits are not flagged as duplicates.
        val duplicates = accounts
            .filter { !it.isWallet && !it.accountLast4.equals("wallet", ignoreCase = true) }
            .groupBy { "${it.bankName.trim().lowercase()}|${it.accountLast4.trim().lowercase()}" }
            .filter { (key, list) -> key.isNotBlank() && list.size > 1 }

        // 2. Detect bad / malformed accounts
        // 2. Detect bad / malformed accounts (excluding wallets)
        val badAccounts = accounts.filter { account ->
            if (account.isWallet || account.accountLast4.equals("wallet", ignoreCase = true)) {
                return@filter false
            }
            val last4 = account.accountLast4.trim()
            val invalidLast4 = last4.length != 4 || !last4.all { it.isDigit() }
            val missingBank = account.bankName.isBlank() || account.bankName.equals("Unknown", ignoreCase = true)
            invalidLast4 || missingBank
        }

        // 3. Count total diagnostic issues
        val duplicateCount = duplicates.values.sumOf { it.size }
        val badCount = badAccounts.size
        val hiddenCount = hidden.size
        val orphanedCount = state.orphanedCards.size
        val totalIssues = duplicateCount + badCount + hiddenCount + orphanedCount

        val updatedState = state.copy(
            duplicateAccountGroups = duplicates,
            badAccounts = badAccounts,
            issueCount = totalIssues
        )

        _uiState.value = updatedState
        return updatedState
    }

    fun unhideAllAccounts() {
        sharedPrefs.edit().remove("hidden_accounts").apply()
        _uiState.update { currentState ->
            val newState = currentState.copy(
                hiddenAccounts = emptySet(),
                successMessage = "All hidden accounts restored"
            )
            computeDiagnostics(newState)
        }
        viewModelScope.launch {
            delay(3000)
            _uiState.update { it.copy(successMessage = null) }
        }
    }

    private fun loadMainAccount() {
        val main = sharedPrefs.getString("main_account", null)
        _uiState.update { it.copy(mainAccountKey = main) }
    }

    fun setAsMainAccount(bankName: String, accountLast4: String, accountId: String? = null) {
        viewModelScope.launch {
            val account = if (!accountId.isNullOrBlank()) {
                _uiState.value.accounts.find { it.id == accountId }
                    ?: accountBalanceRepository.getAccountById(accountId)
            } else {
                _uiState.value.accounts.find {
                    it.bankName == bankName && it.accountLast4 == accountLast4
                }
            }
            val key = account?.id ?: "${bankName}_${accountLast4}"
            sharedPrefs.edit { putString("main_account", key) }
            _uiState.update { it.copy(mainAccountKey = key, successMessage = "Main account set successfully") }
            if (account != null) {
                userPreferencesRepository.updateBaseCurrency(account.currency)
                
                // Also update the in-built Cash wallet to match the main account's currency,
                // converting its balance when a rate exists so value is never inflated.
                val cashWallet = accountBalanceRepository.getLatestBalance("Cash", "wallet")
                if (cashWallet != null && !cashWallet.currency.equals(account.currency, ignoreCase = true)) {
                    val convertedBalance = if (cashWallet.balance.compareTo(BigDecimal.ZERO) == 0) {
                        BigDecimal.ZERO
                    } else {
                        val rate = currencyConversionService.getExchangeRate(cashWallet.currency, account.currency)
                        if (rate != null) {
                            cashWallet.balance.multiply(rate).setScale(2, java.math.RoundingMode.HALF_UP)
                        } else {
                            null
                        }
                    }
                    if (convertedBalance != null) {
                        accountBalanceRepository.insertBalance(
                            cashWallet.copy(
                                balance = convertedBalance,
                                currency = account.currency,
                                timestamp = LocalDateTime.now()
                            )
                        )
                    }
                }
            }
            delay(3000)
            _uiState.update { it.copy(successMessage = null) }
        }
    }

    fun addAccount(
        bankName: String,
        balance: BigDecimal,
        accountLast4: String,
        iconResId: Int,
        iconName: String,
        colorHex: String,
        isCreditCard: Boolean = false,
        isWallet: Boolean = false,
        creditLimit: BigDecimal? = null,
        currency: String = "INR",
        customId: String? = null
    ) {
        viewModelScope.launch {
            // Check for duplicates by bank+last4 only so different banks can share the same last 4 digits
            val existingAccount = accountBalanceRepository.getLatestBalance(bankName, accountLast4)

            if (existingAccount != null) {
                _uiState.update {
                    it.copy(
                        errorMessage = "An account with $bankName ending in '$accountLast4' already exists"
                    )
                }
                return@launch
            }

            // Create the account with its starting balance (AccountBalanceRepository auto-inserts INITIAL_BALANCE)
            accountBalanceRepository.insertBalance(
                AccountBalanceEntity(
                    bankName = bankName,
                    accountLast4 = accountLast4,
                    balance = balance,
                    creditLimit = creditLimit,
                    timestamp = LocalDateTime.now().minusSeconds(1),
                    isCreditCard = isCreditCard,
                    isWallet = isWallet,
                    iconResId = iconResId,
                    iconName = iconName,
                    currency = currency,
                    color = colorHex,
                    customId = customId
                )
            )

            _uiState.update { it.copy(successMessage = "Account added successfully") }
            delay(3000)
            _uiState.update { it.copy(successMessage = null) }
        }
    }

    fun updateAccountBalance(bankName: String, accountLast4: String, newBalance: BigDecimal) {
        viewModelScope.launch {
            val latestBalance = accountBalanceRepository.getLatestBalance(bankName, accountLast4) ?: return@launch
            val currentBalance = latestBalance.balance
            val delta = newBalance - currentBalance

            if (delta.compareTo(BigDecimal.ZERO) == 0) return@launch

            val type = if (delta > BigDecimal.ZERO) DBTransactionType.INCOME else DBTransactionType.EXPENSE
            
            addTransactionUseCase.execute(
                amount = delta.abs(),
                merchant = "Balance Correction",
                category = "Balance Correction",
                type = type,
                date = LocalDateTime.now(),
                bankName = bankName,
                accountLast4 = accountLast4,
                currency = latestBalance.currency,
                createSubscription = false
            )
        }
    }

    fun updateCreditCard(
            bankName: String,
            accountLast4: String,
            newBalance: BigDecimal,
            newLimit: BigDecimal
    ) {
        viewModelScope.launch {
            val latestBalance = accountBalanceRepository.getLatestBalance(bankName, accountLast4)
            val currentBalance = latestBalance?.balance ?: BigDecimal.ZERO
            val delta = newBalance - currentBalance

            // For Credit Cards, increasing outstanding (positive delta) is an EXPENSE
            // Decreasing outstanding (negative delta) is an INCOME

            if (delta.compareTo(BigDecimal.ZERO) != 0) {
                val type = if (delta > BigDecimal.ZERO) DBTransactionType.EXPENSE else DBTransactionType.INCOME
                
                addTransactionUseCase.execute(
                    amount = delta.abs(),
                    merchant = "Balance Correction",
                    category = "Balance Correction",
                    type = type,
                    date = LocalDateTime.now(),
                    bankName = bankName,
                    accountLast4 = accountLast4,
                    currency = latestBalance?.currency ?: "INR",
                    createSubscription = false,
                    isCreditCardAccount = true
                )
            }
            
            // If credit limit changed, we still need to update the balance record for the limit
            if (newLimit.compareTo(latestBalance?.creditLimit ?: BigDecimal.ZERO) != 0 || latestBalance?.creditLimit == null) {
                val currentLatest = accountBalanceRepository.getLatestBalance(bankName, accountLast4)
                accountBalanceRepository.insertBalance(
                    (currentLatest ?: AccountBalanceEntity(
                        bankName = bankName,
                        accountLast4 = accountLast4,
                        balance = newBalance,
                        timestamp = LocalDateTime.now(),
                        isCreditCard = true
                    )).copy(creditLimit = newLimit, timestamp = LocalDateTime.now())
                )
            }
        }
    }

    fun toggleAccountVisibility(bankName: String, accountLast4: String, accountId: String? = null) {
        val legacyKey = "${bankName}_${accountLast4}"
        val idKey = accountId?.ifBlank { null }
            ?: _uiState.value.accounts.find { it.bankName == bankName && it.accountLast4 == accountLast4 }?.id
            ?: legacyKey
        val hidden = _uiState.value.hiddenAccounts.toMutableSet()

        if (hidden.contains(idKey) || hidden.contains(legacyKey)) {
            hidden.remove(idKey)
            hidden.remove(legacyKey)
        } else {
            hidden.add(idKey)
        }

        // Save to SharedPreferences
        sharedPrefs.edit().putStringSet("hidden_accounts", hidden).apply()

        // Update UI state
        _uiState.update { it.copy(hiddenAccounts = hidden) }
    }

    fun isAccountHidden(bankName: String, accountLast4: String, accountId: String? = null): Boolean {
        val legacyKey = "${bankName}_${accountLast4}"
        val hidden = _uiState.value.hiddenAccounts
        return (!accountId.isNullOrBlank() && hidden.contains(accountId)) || hidden.contains(legacyKey)
    }

    fun isMainAccount(account: AccountBalanceEntity): Boolean {
        val mainKey = _uiState.value.mainAccountKey ?: return false
        return mainKey == account.id || mainKey == "${account.bankName}_${account.accountLast4}"
    }

    fun getLinkedCardsForAccount(account: AccountBalanceEntity): List<CardEntity> {
        val byId = _uiState.value.linkedCards[account.id].orEmpty()
        val legacyByLast4 = _uiState.value.linkedCards[account.accountLast4]
            .orEmpty()
            .filter { it.accountId.isNullOrBlank() && it.bankName.equals(account.bankName, ignoreCase = true) }
        return (byId + legacyByLast4).distinctBy { it.id }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun loadBalanceHistory(bankName: String, accountLast4: String) {
        viewModelScope.launch {
            val history =
                    accountBalanceRepository.getBalanceHistoryForAccount(bankName, accountLast4)
            _uiState.update { it.copy(balanceHistory = history) }
        }
    }

    fun deleteBalanceRecord(id: String, bankName: String, accountLast4: String) {
        viewModelScope.launch {
            // Check if this is the only record
            val count = accountBalanceRepository.getBalanceCountForAccount(bankName, accountLast4)
            if (count > 1) {
                accountBalanceRepository.deleteBalanceById(id)
                // Reload history and accounts
                loadBalanceHistory(bankName, accountLast4)
                loadAccounts()
            }
        }
    }

    fun updateBalanceRecord(
            id: String,
            newBalance: BigDecimal,
            bankName: String,
            accountLast4: String
    ) {
        viewModelScope.launch {
            accountBalanceRepository.updateBalanceById(id, newBalance)
            // Reload history and accounts
            loadBalanceHistory(bankName, accountLast4)
            loadAccounts()
        }
    }

    fun clearBalanceHistory() {
        _uiState.update { it.copy(balanceHistory = emptyList()) }
    }

    fun linkCardToAccount(cardId: Long, accountLast4: String, accountId: String? = null) {
        viewModelScope.launch {
            try {
                Log.d(
                        "ManageAccountsViewModel",
                        "Starting to link card $cardId to account $accountId / $accountLast4"
                )

                // Get card info first to know if there's a balance to copy
                val card = cardRepository.getCardById(cardId)
                val hasBalance = card?.lastBalance != null
                val resolvedAccountId = accountId?.ifBlank { null }
                    ?: card?.let { accountBalanceRepository.getLatestBalance(it.bankName, accountLast4)?.id }

                // Link the card to the account using ID (and keep last4 for legacy compatibility)
                cardRepository.linkCardToAccount(cardId, resolvedAccountId, accountLast4)

                // If card had a balance, copy it to the account
                if (card != null && hasBalance) {
                    try {
                        val insertedId =
                                accountBalanceRepository.insertBalanceUpdate(
                                        bankName = card.bankName,
                                        accountLast4 = accountLast4,
                                        balance = card.lastBalance!!,
                                        timestamp = card.lastBalanceDate ?: LocalDateTime.now(),
                                        smsSource = card.lastBalanceSource
                                )
                        Log.d(
                                "ManageAccountsViewModel",
                                "Balance copied to account. Insert ID: $insertedId"
                        )

                        // Show success message with balance
                        val message =
                                "Card linked successfully. Balance updated to ${CurrencyFormatter.formatCurrency(card.lastBalance)}"
                        _uiState.update { it.copy(successMessage = message) }
                    } catch (e: Exception) {
                        Log.e(
                                "ManageAccountsViewModel",
                                "Failed to copy balance: ${e.message}",
                                e
                        )
                        // Still show success for linking, but note the balance issue
                        _uiState.update {
                            it.copy(
                                    successMessage =
                                            "Card linked successfully (balance update failed)"
                            )
                        }
                    }
                } else {
                    // No balance to copy, just show link success
                    _uiState.update { it.copy(successMessage = "Card linked successfully") }
                }

                // Clear message after delay
                delay(3000)
                _uiState.update { it.copy(successMessage = null) }

                loadCards()
                loadAccounts()
            } catch (e: Exception) {
                Log.e("ManageAccountsViewModel", "Failed to link card", e)
                _uiState.update { it.copy(errorMessage = "Failed to link card: ${e.message}") }
            }
        }
    }

    fun unlinkCard(cardId: Long) {
        viewModelScope.launch {
            cardRepository.unlinkCard(cardId)
            loadCards()
        }
    }

    fun deleteCard(cardId: Long) {
        viewModelScope.launch {
            try {
                Log.d("ManageAccountsViewModel", "Deleting card with ID: $cardId")
                cardRepository.deleteCard(cardId)
                _uiState.update { it.copy(successMessage = "Card deleted successfully") }

                // Clear message after delay
                delay(2000)
                _uiState.update { it.copy(successMessage = null) }

                loadCards()
            } catch (e: Exception) {
               Log.e("ManageAccountsViewModel", "Failed to delete card", e)
                _uiState.update { it.copy(errorMessage = "Failed to delete card: ${e.message}") }
            }
        }
    }

    fun setCardActive(cardId: Long, isActive: Boolean) {
        viewModelScope.launch {
            cardRepository.setCardActive(cardId, isActive)
            loadCards()
        }
    }

    fun deleteAccount(bankName: String, accountLast4: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isDeletingAccount = true) }
            try {
                // Unlink any cards linked to this account by ID (or legacy bankName + accountLast4)
                val history = accountBalanceRepository.getBalanceHistoryForAccount(bankName, accountLast4)
                val accountIds = history.map { it.id }.toSet()
                val cardsById = accountIds.flatMap { id -> _uiState.value.linkedCards[id].orEmpty() }
                val legacyCards = _uiState.value.linkedCards[accountLast4].orEmpty()
                    .filter { it.accountId.isNullOrBlank() && it.bankName.equals(bankName, ignoreCase = true) }
                (cardsById + legacyCards).distinctBy { it.id }.forEach { card -> cardRepository.unlinkCard(card.id) }

                // Clean up transactions: convert transfers and delete account transactions
                transactionRepository.handleAccountDeletion(bankName, accountLast4, accountIds.toList())

                // Delete all balance records for this account
                val deletedCount = accountBalanceRepository.deleteAccount(bankName, accountLast4)

                // Remove from hidden accounts if present (both ID and legacy key)
                val key = "${bankName}_${accountLast4}"
                val hidden = _uiState.value.hiddenAccounts.toMutableSet()
                hidden.remove(key)
                accountIds.forEach { hidden.remove(it) }
                sharedPrefs.edit().putStringSet("hidden_accounts", hidden).apply()

                // Remove from main account if present (both ID and legacy key)
                val currentMain = _uiState.value.mainAccountKey
                val clearMain = currentMain == key || (currentMain != null && currentMain in accountIds)
                if (clearMain) {
                    sharedPrefs.edit().remove("main_account").apply()
                }

                _uiState.update {
                    it.copy(
                            hiddenAccounts = hidden,
                            mainAccountKey = if (clearMain) null else it.mainAccountKey,
                            successMessage =
                                    "Account deleted successfully ($deletedCount balance records removed)"
                    )
                }

                // Clear message after delay
                delay(3000)
                _uiState.update { it.copy(successMessage = null) }

                loadCards() // Reload cards to update UI
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Failed to delete account: ${e.message}") }
            } finally {
                _uiState.update { it.copy(isDeletingAccount = false) }
            }
        }
    }

    fun editAccount(
            oldBankName: String,
            accountLast4: String,
            newBankName: String,
            newBalance: BigDecimal,
            newCreditLimit: BigDecimal?,
            isCreditCard: Boolean,
            isWallet: Boolean,
            newIconResId: Int,
            newIconName: String,
            newColorHex: String,
            newCurrency: String = "INR",
            newCustomId: String? = null
    ) {
        viewModelScope.launch {
            try {
                // Update custom ID first (affects all history)
                accountBalanceRepository.updateAccountCustomId(oldBankName, accountLast4, newCustomId)

                val latestBalance = accountBalanceRepository.getLatestBalance(oldBankName, accountLast4)
                val currentBalance = latestBalance?.balance ?: BigDecimal.ZERO
                val oldCurrency = latestBalance?.currency ?: newCurrency
                val oldIsCreditCard = latestBalance?.isCreditCard ?: isCreditCard

                // Check rename collision before mutating bank name
                if (newBankName != oldBankName) {
                    val existingTarget = accountBalanceRepository.getLatestBalance(newBankName, accountLast4)
                    if (existingTarget != null && existingTarget.id != latestBalance?.id) {
                        _uiState.update {
                            it.copy(errorMessage = "An account with $newBankName (••$accountLast4) already exists")
                        }
                        return@launch
                    }

                    accountBalanceRepository.updateAccountBankName(
                        oldBankName,
                        accountLast4,
                        newBankName
                    )

                    // Update hidden accounts preference if bank name changed
                    val oldKey = "${oldBankName}_${accountLast4}"
                    val newKey = "${newBankName}_${accountLast4}"
                    val hidden = _uiState.value.hiddenAccounts.toMutableSet()
                    if (hidden.contains(oldKey)) {
                        hidden.remove(oldKey)
                        hidden.add(newKey)
                        sharedPrefs.edit { putStringSet("hidden_accounts", hidden) }
                        _uiState.update { it.copy(hiddenAccounts = hidden) }
                    }

                    // Update main account preference if bank name changed
                    if (_uiState.value.mainAccountKey == oldKey) {
                        sharedPrefs.edit { putString("main_account", newKey) }
                        _uiState.update { it.copy(mainAccountKey = newKey) }
                    }
                }

                // Update account metadata (currency, isCreditCard, icon, limit, etc.) first
                // so any balance correction transaction reads the updated account flags.
                val currencyChanged = !oldCurrency.equals(newCurrency, ignoreCase = true)
                val currentLatest = accountBalanceRepository.getLatestBalance(newBankName, accountLast4)
                accountBalanceRepository.insertBalance(
                    (currentLatest ?: AccountBalanceEntity(
                        bankName = newBankName,
                        accountLast4 = accountLast4,
                        balance = if (currencyChanged) newBalance else currentBalance,
                        timestamp = LocalDateTime.now()
                    )).copy(
                        balance = if (currencyChanged) newBalance else currentBalance,
                        creditLimit = newCreditLimit,
                        isCreditCard = isCreditCard,
                        isWallet = isWallet,
                        iconResId = newIconResId,
                        iconName = newIconName,
                        color = newColorHex,
                        currency = newCurrency,
                        timestamp = LocalDateTime.now()
                    )
                )

                if (currencyChanged || oldIsCreditCard != isCreditCard) {
                    val accId = currentLatest?.id
                    val accountTxns = transactionRepository.getTransactionsForAccount(accId, newBankName, accountLast4)
                    val initTxns = accountTxns.filter { it.transactionType == DBTransactionType.INITIAL_BALANCE }
                    if (currencyChanged) {
                        // Align existing INITIAL_BALANCE to new currency so ledger audit stays consistent
                        val otherNetFlow = accountTxns
                            .filter { !it.transactionType.isBalanceMarker() }
                            .fold(BigDecimal.ZERO) { acc, tx ->
                                val dir = if (tx.transactionType == DBTransactionType.TRANSFER) {
                                    com.reddy.vittify.domain.model.BalanceCalculator.resolveTransferDirection(
                                        accountId = accId,
                                        bankName = newBankName,
                                        accountLast4 = accountLast4,
                                        accountName = currentLatest?.accountName,
                                        transaction = tx
                                    )
                                } else {
                                    com.reddy.vittify.domain.model.BalanceCalculator.TransferDirection.NONE
                                }
                                val amt = if (!tx.currency.equals(newCurrency, ignoreCase = true)) {
                                    currencyConversionService.convertAmountOrNull(
                                        amount = tx.amount,
                                        fromCurrency = tx.currency,
                                        toCurrency = newCurrency,
                                        date = tx.dateTime.toLocalDate()
                                    ) ?: tx.amount
                                } else {
                                    tx.amount
                                }
                                acc + com.reddy.vittify.domain.model.BalanceCalculator.balanceEffect(amt, tx.transactionType, isCreditCard, dir)
                            }
                        val desiredInitAmount = newBalance - otherNetFlow
                        if (initTxns.isNotEmpty()) {
                            val firstInit = initTxns.first()
                            transactionRepository.updateTransaction(
                                firstInit.copy(
                                    amount = desiredInitAmount,
                                    currency = newCurrency,
                                    updatedAt = LocalDateTime.now()
                                )
                            )
                        }
                    } else if (oldIsCreditCard != isCreditCard) {
                        initTxns.forEach { initTx ->
                            transactionRepository.updateTransaction(
                                initTx.copy(
                                    amount = initTx.amount.negate(),
                                    updatedAt = LocalDateTime.now()
                                )
                            )
                        }
                        val delta = newBalance - currentBalance
                        if (delta.compareTo(BigDecimal.ZERO) != 0) {
                            val type = if (isCreditCard) {
                                if (delta > BigDecimal.ZERO) DBTransactionType.EXPENSE else DBTransactionType.INCOME
                            } else {
                                if (delta > BigDecimal.ZERO) DBTransactionType.INCOME else DBTransactionType.EXPENSE
                            }
                            addTransactionUseCase.execute(
                                amount = delta.abs(),
                                merchant = "Balance Correction",
                                category = "Balance Correction",
                                type = type,
                                date = LocalDateTime.now(),
                                bankName = newBankName,
                                accountLast4 = accountLast4,
                                currency = newCurrency,
                                createSubscription = false,
                                isCreditCardAccount = isCreditCard
                            )
                        }
                    }
                } else {
                    // Same currency and account type: create correction transaction if balance changed
                    val delta = newBalance - currentBalance
                    if (delta.compareTo(BigDecimal.ZERO) != 0) {
                        val type = if (isCreditCard) {
                            if (delta > BigDecimal.ZERO) DBTransactionType.EXPENSE else DBTransactionType.INCOME
                        } else {
                            if (delta > BigDecimal.ZERO) DBTransactionType.INCOME else DBTransactionType.EXPENSE
                        }

                        addTransactionUseCase.execute(
                            amount = delta.abs(),
                            merchant = "Balance Correction",
                            category = "Balance Correction",
                            type = type,
                            date = LocalDateTime.now(),
                            bankName = newBankName,
                            accountLast4 = accountLast4,
                            currency = newCurrency,
                            createSubscription = false,
                            isCreditCardAccount = isCreditCard
                        )
                    }
                }

                _uiState.update { it.copy(successMessage = "Account updated successfully") }

                delay(3000)
                _uiState.update { it.copy(successMessage = null) }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Failed to update account: ${e.message}") }
            }
        }
    }

    suspend fun previewMergedBalance(
        targetAccount: AccountBalanceEntity,
        sourceAccounts: List<AccountBalanceEntity>
    ): BigDecimal {
        val currentTargetBalance = accountBalanceRepository.getLatestBalance(
            targetAccount.bankName,
            targetAccount.accountLast4
        )?.balance ?: targetAccount.balance
        val targetSignedBalance = if (targetAccount.isCreditCard) {
            currentTargetBalance.negate()
        } else {
            currentTargetBalance
        }
        val mergedSourcesSigned = sourceAccounts.fold(BigDecimal.ZERO) { acc, src ->
            val latestSrc = accountBalanceRepository.getLatestBalance(src.bankName, src.accountLast4) ?: src
            val converted = if (!latestSrc.currency.equals(targetAccount.currency, ignoreCase = true)) {
                currencyConversionService.convertAmount(
                    amount = latestSrc.balance,
                    fromCurrency = latestSrc.currency,
                    toCurrency = targetAccount.currency
                )
            } else {
                latestSrc.balance
            }
            val signed = if (latestSrc.isCreditCard) converted.negate() else converted
            acc + signed
        }
        val combinedSigned = targetSignedBalance + mergedSourcesSigned
        return if (targetAccount.isCreditCard) combinedSigned.negate() else combinedSigned
    }

    fun mergeAccounts(targetAccount: AccountBalanceEntity, sourceAccounts: List<AccountBalanceEntity>, newBalance: BigDecimal?
    ) {
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isLoading = true) }

                // Adjust signs on INITIAL_BALANCE and CREDIT transactions when merging across CC boundary
                // BEFORE reassigning account IDs so Balance Audit stays consistent with the merged balance.
                sourceAccounts.forEach { source ->
                    val latestSrc = accountBalanceRepository.getLatestBalance(source.bankName, source.accountLast4) ?: source
                    if (latestSrc.isCreditCard != targetAccount.isCreditCard) {
                        val srcTxns = transactionRepository.getTransactionsForAccount(
                            accountId = latestSrc.id,
                            bankName = latestSrc.bankName,
                            accountLast4 = latestSrc.accountLast4
                        )
                        srcTxns.forEach { tx ->
                            val isPrimary = com.reddy.vittify.domain.model.BalanceCalculator.matchesPrimaryAccount(latestSrc, tx)
                            if (!isPrimary) return@forEach
                            when (tx.transactionType) {
                                DBTransactionType.INITIAL_BALANCE -> {
                                    transactionRepository.updateTransaction(
                                        tx.copy(
                                            amount = tx.amount.negate(),
                                            updatedAt = LocalDateTime.now()
                                        )
                                    )
                                }
                                DBTransactionType.CREDIT -> {
                                    // CC CREDIT = spending/debt (+debt), regular CREDIT = inflow (+cash).
                                    // Moving across the boundary turns it into EXPENSE (for CC->Savings) or INCOME (for Savings->CC).
                                    val mappedType = if (latestSrc.isCreditCard) DBTransactionType.EXPENSE else DBTransactionType.INCOME
                                    transactionRepository.updateTransaction(
                                        tx.copy(
                                            transactionType = mappedType,
                                            updatedAt = LocalDateTime.now()
                                        )
                                    )
                                }
                                else -> Unit
                            }
                        }
                    }

                    transactionRepository.updateAccountIdForTransactions(
                        oldAccountId = source.id.toString(),
                        newAccountId = targetAccount.id.toString()
                    )
                }

                val combinedBalance = previewMergedBalance(targetAccount, sourceAccounts)

                if (newBalance != null) {
                    val delta = newBalance - combinedBalance
                    if (delta.compareTo(BigDecimal.ZERO) != 0) {
                        val type = if (targetAccount.isCreditCard) {
                            if (delta > BigDecimal.ZERO) DBTransactionType.EXPENSE else DBTransactionType.INCOME
                        } else {
                            if (delta > BigDecimal.ZERO) DBTransactionType.INCOME else DBTransactionType.EXPENSE
                        }

                        accountBalanceRepository.updateBalanceById(targetAccount.id, combinedBalance)
                        addTransactionUseCase.execute(
                            amount = delta.abs(),
                            merchant = "Merge Correction",
                            category = "Balance Correction",
                            type = type,
                            date = LocalDateTime.now(),
                            bankName = targetAccount.bankName,
                            accountLast4 = targetAccount.accountLast4,
                            currency = targetAccount.currency,
                            sourceAccountId = targetAccount.id,
                            createSubscription = false,
                            isCreditCardAccount = targetAccount.isCreditCard
                        )
                    } else {
                        accountBalanceRepository.updateBalanceById(targetAccount.id, combinedBalance)
                    }
                } else {
                    accountBalanceRepository.updateBalanceById(targetAccount.id, combinedBalance)
                }

                // Delete source accounts
                sourceAccounts.forEach { source ->
                    // Unlink cards by account ID (and legacy bankName + accountLast4)
                    val linkedCards = getLinkedCardsForAccount(source)
                    linkedCards.forEach { card -> cardRepository.unlinkCard(card.id) }

                    // Delete account balances
                    accountBalanceRepository.deleteAccount(source.bankName, source.accountLast4)
                }

                // Reload data
                loadAccounts()
                loadCards()

                _uiState.update {
                    it.copy(isLoading = false, successMessage = "Accounts merged successfully")
                }
                delay(3000)
                _uiState.update { it.copy(successMessage = null) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Failed to merge accounts: ${e.message}"
                    )
                }
            }
        }
    }

    fun settleCreditCardBill(
        creditCard: AccountBalanceEntity,
        fromAccount: AccountBalanceEntity,
        amount: BigDecimal
    ) {
        viewModelScope.launch {
            try {
                val targetAmount = if (!fromAccount.currency.equals(creditCard.currency, ignoreCase = true)) {
                    val converted = currencyConversionService.convertAmountOrNull(
                        amount = amount,
                        fromCurrency = fromAccount.currency,
                        toCurrency = creditCard.currency
                    )
                    if (converted == null) {
                        _uiState.update {
                            it.copy(
                                errorMessage = "Exchange rate unavailable for ${fromAccount.currency} → ${creditCard.currency}. Please set a custom rate and try again."
                            )
                        }
                        return@launch
                    }
                    converted
                } else {
                    amount
                }

                addTransactionUseCase.execute(
                    amount = amount,
                    merchant = "Credit Card Settlement",
                    category = "Credit Card Payment",
                    type = DBTransactionType.TRANSFER,
                    date = LocalDateTime.now(),
                    bankName = fromAccount.bankName,
                    accountLast4 = fromAccount.accountLast4,
                    currency = fromAccount.currency,
                    sourceAccountId = fromAccount.id,
                    targetAccountBankName = creditCard.bankName,
                    targetAccountLast4 = creditCard.accountLast4,
                    targetAccountId = creditCard.id,
                    targetAmount = targetAmount,
                    createSubscription = false
                )

                _uiState.update {
                    it.copy(successMessage = "Credit card bill settled successfully")
                }
                delay(3000)
                _uiState.update { it.copy(successMessage = null) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(errorMessage = "Failed to settle credit card bill: ${e.message}")
                }
            }
        }
    }
}

