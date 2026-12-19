package com.reddy.vittify.presentation.ui.features.accounts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.CategoryRepository
import com.reddy.vittify.data.repository.SubcategoryRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.repository.CurrencyRepository
import com.reddy.vittify.domain.model.BalanceCalculator
import com.reddy.vittify.presentation.ui.components.charts.VittifyChartPoint
import com.reddy.vittify.presentation.ui.components.foundation.VittifyListState
import com.reddy.vittify.utils.CurrencyFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AccountDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val transactionRepository: TransactionRepository,
    private val accountBalanceRepository: AccountBalanceRepository,
    private val categoryRepository: CategoryRepository,
    private val subcategoryRepository: SubcategoryRepository,
    private val currencyRepository: CurrencyRepository,
    private val currencyConversionService: CurrencyConversionService
) : ViewModel() {
    
    private val bankName: String = savedStateHandle.get<String>("bankName") ?: ""
    private val accountLast4: String = savedStateHandle.get<String>("accountLast4") ?: ""
    private val accountIdParam: String = savedStateHandle.get<String>("accountId") ?: ""

    private fun latestBalanceFlow(): Flow<AccountBalanceEntity?> =
        if (accountIdParam.isNotBlank()) {
            accountBalanceRepository.getAccountByIdFlow(accountIdParam)
        } else {
            accountBalanceRepository.getLatestBalanceFlow(bankName, accountLast4)
        }

    private fun accountTransactionsFlow(): Flow<List<TransactionEntity>> =
        if (accountIdParam.isNotBlank()) {
            transactionRepository.getTransactionsByAccountId(accountIdParam, accountLast4)
        } else {
            transactionRepository.getTransactionsByAccount(bankName, accountLast4)
        }
    
    private val _uiState = MutableStateFlow(AccountDetailUiState())
    val uiState: StateFlow<AccountDetailUiState> = _uiState.asStateFlow()

    val categoriesMap = categoryRepository.getAllCategories()
        .map { cats -> cats.associateBy { it.name } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val subcategoriesMap = subcategoryRepository.getAllSubcategories()
        .map { subcats -> subcats.associateBy { it.name } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())
    
    private val _selectedDateRange = MutableStateFlow(DateRange.LAST_30_DAYS)
    val selectedDateRange: StateFlow<DateRange> = _selectedDateRange.asStateFlow()

    private val _listState = MutableStateFlow(VittifyListState<Long>())
    val listState: StateFlow<VittifyListState<Long>> = _listState.asStateFlow()

    private val _deletedTransaction = MutableStateFlow<TransactionEntity?>(null)
    val deletedTransaction: StateFlow<TransactionEntity?> = _deletedTransaction.asStateFlow()

    private val _deletedTransactions = MutableStateFlow<List<TransactionEntity>?>(null)
    val deletedTransactions: StateFlow<List<TransactionEntity>?> = _deletedTransactions.asStateFlow()
    
    init {
        loadAccountData()
        observeTransactions()
        observeBalanceHistory()
        observeBalanceChartData()
    }
    
    private fun loadAccountData() {
        _uiState.update { it.copy(
            bankName = bankName,
            accountLast4 = accountLast4,
            isLoading = true
        ) }
    }
    
    private fun observeTransactions() {
        viewModelScope.launch {
            combine(
                selectedDateRange,
                accountTransactionsFlow(),
                currencyRepository.effectiveBaseCurrencyCode,
                latestBalanceFlow(),
                currencyConversionService.rateChangeTrigger
            ) { dateRange, allTransactions, mainCurrency, latestBalance, _ ->
                val (startDate, endDate) = getDateRangeValues(dateRange)

                val filteredTransactions = if (dateRange == DateRange.ALL_TIME) {
                    allTransactions
                } else {
                    allTransactions.filter { transaction ->
                        transaction.dateTime.isAfter(startDate) &&
                        transaction.dateTime.isBefore(endDate)
                    }
                }

                val accountPrimaryCurrency = latestBalance?.currency ?: getPrimaryCurrencyForAccount(bankName)
                val isCreditCard = latestBalance?.isCreditCard == true
                val accountId = latestBalance?.id
                val fullAccountName = latestBalance?.accountName
                val hasMultipleCurrencies = filteredTransactions
                    .map { it.currency }
                    .distinct()
                    .size > 1

                // Refresh exchange rates if we have multiple currencies
                if (hasMultipleCurrencies) {
                    val accountCurrencies = filteredTransactions.map { it.currency }.distinct()
                    currencyConversionService.refreshExchangeRatesForAccount(accountCurrencies)
                }

                // Calculate total income and expenses converted to the effective base currency
                var totalIncome = BigDecimal.ZERO
                var totalExpenses = BigDecimal.ZERO

                filteredTransactions.forEach { transaction ->
                    val convertedAmount = if (transaction.currency != mainCurrency) {
                        currencyConversionService.convertAmount(
                            amount = transaction.amount,
                            fromCurrency = transaction.currency,
                            toCurrency = mainCurrency
                        ) ?: transaction.amount
                    } else {
                        transaction.amount
                    }

                    when {
                        transaction.transactionType.isBalanceMarker() -> {
                            // Balance markers (INITIAL_BALANCE / BALANCE_UPDATE) do not count as period income/spending
                        }
                        transaction.transactionType == TransactionType.INCOME -> {
                            totalIncome += convertedAmount
                        }
                        transaction.transactionType == TransactionType.CREDIT -> {
                            if (isCreditCard) {
                                totalExpenses += convertedAmount
                            } else {
                                totalIncome += convertedAmount
                            }
                        }
                        transaction.transactionType == TransactionType.TRANSFER -> {
                            val direction = BalanceCalculator.resolveTransferDirection(
                                transaction = transaction,
                                accountId = accountId,
                                accountLast4 = accountLast4,
                                bankName = bankName,
                                accountName = fullAccountName
                            )
                            when (direction) {
                                BalanceCalculator.TransferDirection.DESTINATION -> {
                                    val targetAmt = transaction.targetAmount
                                    val incomingConverted = if (targetAmt != null) {
                                        if (accountPrimaryCurrency != mainCurrency) {
                                            currencyConversionService.convertAmount(
                                                amount = targetAmt,
                                                fromCurrency = accountPrimaryCurrency,
                                                toCurrency = mainCurrency
                                            )
                                        } else {
                                            targetAmt
                                        }
                                    } else {
                                        convertedAmount
                                    }
                                    totalIncome += incomingConverted
                                }
                                BalanceCalculator.TransferDirection.SOURCE -> {
                                    totalExpenses += convertedAmount
                                }
                                BalanceCalculator.TransferDirection.NONE -> Unit
                            }
                        }
                        else -> {
                            totalExpenses += convertedAmount
                        }
                    }
                }

                // Calculate converted amounts for the UI (TransactionItem) based on Main App Currency
                val converted = filteredTransactions
                    .filter { it.currency != mainCurrency }
                    .associate { tx ->
                        tx.id to (currencyConversionService.convertAmount(tx.amount, tx.currency, mainCurrency) ?: tx.amount)
                    }

                val splitIds = transactionRepository.getSplitTransactionIds(filteredTransactions.map { it.id }).toSet()

                _uiState.update { state ->
                    state.copy(
                        transactions = filteredTransactions,
                        totalIncome = totalIncome,
                        totalExpenses = totalExpenses,
                        netBalance = totalIncome - totalExpenses,
                        primaryCurrency = mainCurrency,
                        baseCurrency = mainCurrency,
                        hasMultipleCurrencies = hasMultipleCurrencies,
                        convertedAmounts = converted,
                        splitTransactionIds = splitIds,
                        isLoading = false
                    )
                }
            }.collectLatest { }
        }
    }
    
    private fun observeBalanceHistory() {
        viewModelScope.launch {
            latestBalanceFlow()
                .collect { latestBalance ->
                    _uiState.update { state ->
                        state.copy(currentBalance = latestBalance)
                    }
                }
        }
        
        viewModelScope.launch {
            selectedDateRange.flatMapLatest { dateRange ->
                val (startDate, endDate) = getDateRangeValues(dateRange)
                accountBalanceRepository.getBalanceHistory(
                    bankName, 
                    accountLast4,
                    startDate,
                    endDate
                )
            }.collect { balanceHistory ->
                _uiState.update { state ->
                    state.copy(balanceHistory = balanceHistory)
                }
            }
        }
    }
    
    private fun observeBalanceChartData() {
        viewModelScope.launch {
            combine(
                selectedDateRange,
                latestBalanceFlow(),
                accountTransactionsFlow(),
                currencyRepository.effectiveBaseCurrencyCode,
                currencyConversionService.rateChangeTrigger
            ) { dateRange, latestBalanceEntity, transactions, effectiveCurrency, _ ->
                val (startDate, endDate) = getDateRangeValues(dateRange)
                val validTransactions = transactions.filter { !it.isDeleted }

                val chartStartDate = when (dateRange) {
                    DateRange.LAST_7_DAYS -> endDate.minusDays(7)
                    DateRange.LAST_30_DAYS -> endDate.minusDays(30)
                    DateRange.LAST_3_MONTHS -> endDate.minusMonths(3)
                    DateRange.LAST_6_MONTHS -> endDate.minusMonths(6)
                    DateRange.LAST_YEAR -> endDate.minusYears(1)
                    DateRange.ALL_TIME -> validTransactions.minOfOrNull { it.dateTime }
                        ?.toLocalDate()?.atStartOfDay()
                        ?: endDate.minusDays(30)
                }

                val currentBalance = latestBalanceEntity?.balance ?: BigDecimal.ZERO
                val accountCurrency = latestBalanceEntity?.currency ?: "INR"
                val isCreditCard = latestBalanceEntity?.isCreditCard == true
                val accountId = latestBalanceEntity?.id
                val fullAccountName = latestBalanceEntity?.accountName

                val convertedToAccountCurrency = validTransactions
                    .filter { it.currency.isNotBlank() && !it.currency.equals(accountCurrency, ignoreCase = true) }
                    .associate { tx ->
                        tx.id to currencyConversionService.convertAmount(
                            amount = tx.amount,
                            fromCurrency = tx.currency,
                            toCurrency = accountCurrency,
                            date = tx.dateTime.toLocalDate()
                        )
                    }
                val txByDate = validTransactions.groupBy { it.dateTime.toLocalDate() }

                val startLocalDate = chartStartDate.toLocalDate()
                val endLocalDate = endDate.toLocalDate()

                val historyMap = mutableMapOf<java.time.LocalDate, BigDecimal>()
                var runningBalance = currentBalance

                var currentDate = endLocalDate
                while (!currentDate.isBefore(startLocalDate)) {
                    historyMap[currentDate] = runningBalance

                    val dayTransactions = txByDate[currentDate] ?: emptyList()
                    var dayNetChange = BigDecimal.ZERO

                    for (tx in dayTransactions) {
                        val direction = if (tx.transactionType == TransactionType.TRANSFER) {
                            BalanceCalculator.resolveTransferDirection(
                                transaction = tx,
                                accountId = accountId,
                                accountLast4 = accountLast4,
                                bankName = bankName,
                                accountName = fullAccountName
                            )
                        } else {
                            BalanceCalculator.TransferDirection.NONE
                        }
                        val effectiveAmount = BalanceCalculator.getEffectiveAmount(tx, direction, convertedToAccountCurrency)
                        val delta = BalanceCalculator.balanceEffect(
                            amount = effectiveAmount,
                            transactionType = tx.transactionType,
                            isCreditCard = isCreditCard,
                            direction = direction
                        )
                        dayNetChange = dayNetChange.add(delta)
                    }

                    runningBalance = runningBalance.subtract(dayNetChange)
                    currentDate = currentDate.minusDays(1)
                }

                historyMap.toSortedMap().map { (date, balance) ->
                    val convertedBalance = if (accountCurrency != effectiveCurrency) {
                        currencyConversionService.convertAmount(
                            balance,
                            accountCurrency,
                            effectiveCurrency
                        ) ?: balance
                    } else balance

                    VittifyChartPoint(
                        timestamp = date.atStartOfDay(),
                        value = convertedBalance
                    )
                }
            }.collectLatest { chartData ->
                _uiState.update { state ->
                    state.copy(balanceChartData = chartData)
                }
            }
        }
    }
    
    fun selectDateRange(dateRange: DateRange) {
        _selectedDateRange.value = dateRange
    }

    fun updateListState(next: VittifyListState<Long>) {
        _listState.value = next
    }

    fun archiveTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            _deletedTransaction.value = transaction
            transactionRepository.deleteTransaction(transaction, hardDelete = false)
        }
    }

    fun hardDeleteTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            transactionRepository.deleteTransaction(transaction, hardDelete = true)
        }
    }

    fun archiveSelectedTransactions() {
        viewModelScope.launch {
            val selectedIds = _listState.value.selectedKeys
            if (selectedIds.isEmpty()) return@launch
            val toArchive = _uiState.value.transactions.filter { it.id in selectedIds }
            _deletedTransactions.value = toArchive
            transactionRepository.deleteTransactions(toArchive, hardDelete = false)
            _listState.update { it.exitSelection() }
        }
    }

    fun undoDeleteTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            transactionRepository.undoDeleteTransaction(transaction)
        }
    }

    fun undoDeleteTransactions(transactions: List<TransactionEntity>) {
        viewModelScope.launch {
            transactionRepository.undoDeleteTransactions(transactions)
        }
    }

    fun clearDeletedTransaction() {
        _deletedTransaction.value = null
    }

    fun clearDeletedTransactions() {
        _deletedTransactions.value = null
    }

    fun duplicateTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            transactionRepository.duplicateTransaction(transaction)
        }
    }
    
    private fun getDateRangeValues(dateRange: DateRange): Pair<LocalDateTime, LocalDateTime> {
        val endDate = LocalDateTime.now()
        val startDate = when (dateRange) {
            DateRange.LAST_7_DAYS -> endDate.minusDays(7)
            DateRange.LAST_30_DAYS -> endDate.minusDays(30)
            DateRange.LAST_3_MONTHS -> endDate.minusMonths(3)
            DateRange.LAST_6_MONTHS -> endDate.minusMonths(6)
            DateRange.LAST_YEAR -> endDate.minusYears(1)
            DateRange.ALL_TIME -> LocalDateTime.of(2000, 1, 1, 0, 0)
        }
        return startDate to endDate
    }

    private fun getPrimaryCurrencyForAccount(bankName: String): String {
        return CurrencyFormatter.getBankBaseCurrency(bankName)
    }
}