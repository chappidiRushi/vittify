package com.reddy.vittify.data.repository

import com.reddy.vittify.data.database.dao.BudgetDao
import com.reddy.vittify.data.database.dao.TransactionDao
import com.reddy.vittify.data.database.dao.TransactionItemDao
import com.reddy.vittify.data.database.entity.BudgetCategoryLimitEntity
import com.reddy.vittify.data.database.entity.BudgetEntity
import com.reddy.vittify.data.database.entity.BudgetTrackType
import com.reddy.vittify.data.database.entity.BudgetType
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionItemEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.database.dao.AccountBalanceDao
import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton

data class BudgetWithSpending(
    val budget: BudgetEntity,
    val currentSpending: BigDecimal,
    val categoryLimits: List<BudgetCategoryLimitEntity>,
    val categorySpending: Map<String, BigDecimal>,
    val daysRemaining: Int,
    val daysInMonth: Int
) {
    val remaining: BigDecimal get() = budget.amount - currentSpending
    val percentUsed: Float get() = if (budget.amount > BigDecimal.ZERO) {
        (currentSpending.toFloat() / budget.amount.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val isOverBudget: Boolean get() = currentSpending > budget.amount
    val spendingPerDay: BigDecimal get() {
        val daysPassed = daysInMonth - daysRemaining
        return if (daysPassed > 0) {
            currentSpending.divide(BigDecimal(daysPassed), 2, RoundingMode.HALF_UP)
        } else BigDecimal.ZERO
    }
    val recommendedDailySpending: BigDecimal get() {
        return if (daysRemaining > 0 && remaining > BigDecimal.ZERO) {
            remaining.divide(BigDecimal(daysRemaining), 2, RoundingMode.HALF_UP)
        } else BigDecimal.ZERO
    }
}

data class CategoryLimitWithSpending(
    val limit: BudgetCategoryLimitEntity,
    val currentSpending: BigDecimal
) {
    val remaining: BigDecimal get() = limit.limitAmount - currentSpending
    val percentUsed: Float get() = if (limit.limitAmount > BigDecimal.ZERO) {
        (currentSpending.toFloat() / limit.limitAmount.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val isOverLimit: Boolean get() = currentSpending > limit.limitAmount
}

@Singleton
class BudgetRepository @Inject constructor(
    private val budgetDao: BudgetDao,
    private val transactionDao: TransactionDao,
    private val transactionItemDao: TransactionItemDao,
    private val accountBalanceDao: AccountBalanceDao,
    private val currencyConversionService: CurrencyConversionService,
    @ApplicationScope private val externalScope: CoroutineScope,
    private val p2pPreferences: dagger.Lazy<com.reddy.vittify.data.sync.P2pSyncPreferencesRepository>? = null,
    private val syncChangeTracker: dagger.Lazy<com.reddy.vittify.data.sync.SyncChangeTracker>? = null
) {

    val allBudgets: StateFlow<List<BudgetEntity>> = budgetDao.getAllBudgets()
        .stateIn(
            scope = externalScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    fun getAllBudgets(): Flow<List<BudgetEntity>> {
        return budgetDao.getAllBudgets()
    }

    fun getActiveBudgets(): Flow<List<BudgetEntity>> {
        return budgetDao.getActiveBudgets()
    }

    suspend fun getBudgetById(budgetId: Long): BudgetEntity? {
        return budgetDao.getBudgetById(budgetId)
    }

    suspend fun getBudgetByYearMonth(year: Int, month: Int): BudgetEntity? {
        return budgetDao.getBudgetByYearMonth(year, month)
    }

    fun getActiveBudgetsForMonth(year: Int, month: Int): Flow<List<BudgetEntity>> {
        return budgetDao.getActiveBudgetsForMonth(year, month)
    }

    suspend fun createBudget(
        name: String,
        amount: BigDecimal,
        year: Int,
        month: Int,
        currency: String = "INR"
    ): Long {
        val myDeviceId = p2pPreferences?.get()?.getDeviceId() ?: ""
        val budget = BudgetEntity(
            name = name,
            amount = amount,
            year = year,
            month = month,
            currency = currency,
            isActive = true,
            createdAt = LocalDateTime.now(),
            updatedAt = LocalDateTime.now(),
            ownerId = myDeviceId
        )
        val id = budgetDao.insertBudget(budget)
        syncChangeTracker?.get()?.trackBudget(budget.copy(id = id), com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_INSERT)
        return id
    }

    suspend fun insertBudget(budget: BudgetEntity): Long {
        val owner = if (budget.ownerId.isBlank()) {
            p2pPreferences?.get()?.getDeviceId() ?: ""
        } else budget.ownerId
        val id = budgetDao.insertBudget(budget.copy(ownerId = owner))
        syncChangeTracker?.get()?.trackBudget(budget.copy(id = id, ownerId = owner), com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_INSERT)
        return id
    }

    suspend fun updateBudget(budget: BudgetEntity) {
        val updated = budget.copy(updatedAt = LocalDateTime.now())
        budgetDao.updateBudget(updated)
        syncChangeTracker?.get()?.trackBudget(updated, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE)
    }

    suspend fun deleteBudget(budgetId: Long) {
        val existing = budgetDao.getBudgetById(budgetId)
        budgetDao.deleteBudget(budgetId)
        if (existing != null) {
            syncChangeTracker?.get()?.trackBudget(existing, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_DELETE)
        }
    }

    suspend fun deleteSampleBudgets() {
        budgetDao.deleteSampleBudgets()
    }

    suspend fun deleteAllBudgets() {
        budgetDao.deleteAllBudgets()
    }

    fun getAllCategoryLimits(): Flow<List<BudgetCategoryLimitEntity>> {
        return budgetDao.getAllCategoryLimits()
    }

    fun getCategoryLimitsForBudget(budgetId: Long): Flow<List<BudgetCategoryLimitEntity>> {
        return budgetDao.getCategoryLimitsForBudget(budgetId)
    }

    suspend fun getCategoryLimitsForBudgetSync(budgetId: Long): List<BudgetCategoryLimitEntity> {
        return budgetDao.getCategoryLimitsForBudgetSync(budgetId)
    }

    suspend fun addCategoryLimit(
        budgetId: Long,
        categoryName: String,
        limitAmount: BigDecimal
    ): Long {
        val limit = BudgetCategoryLimitEntity(
            budgetId = budgetId,
            categoryName = categoryName,
            limitAmount = limitAmount,
            createdAt = LocalDateTime.now(),
            updatedAt = LocalDateTime.now()
        )
        val id = budgetDao.insertCategoryLimit(limit)
        trackCategoryLimitsSnapshot(budgetId)
        return id
    }

    suspend fun updateCategoryLimit(limit: BudgetCategoryLimitEntity) {
        budgetDao.updateCategoryLimit(limit.copy(updatedAt = LocalDateTime.now()))
        trackCategoryLimitsSnapshot(limit.budgetId)
    }

    suspend fun deleteCategoryLimit(limitId: Long) {
        val parentBudgetId = budgetDao.getAllCategoryLimits().first().firstOrNull { it.id == limitId }?.budgetId
        budgetDao.deleteCategoryLimit(limitId)
        if (parentBudgetId != null) {
            trackCategoryLimitsSnapshot(parentBudgetId)
        }
    }

    suspend fun deleteCategoryLimitsForBudget(budgetId: Long) {
        budgetDao.deleteCategoryLimitsForBudget(budgetId)
        trackCategoryLimitsSnapshot(budgetId)
    }

    suspend fun replaceCategoryLimits(
        budgetId: Long,
        limits: List<Pair<String, BigDecimal>>
    ) {
        budgetDao.deleteCategoryLimitsForBudget(budgetId)
        val now = LocalDateTime.now()
        if (limits.isNotEmpty()) {
            val entities = limits.map { (categoryName, limitAmount) ->
                BudgetCategoryLimitEntity(
                    budgetId = budgetId,
                    categoryName = categoryName,
                    limitAmount = limitAmount,
                    createdAt = now,
                    updatedAt = now
                )
            }
            budgetDao.insertCategoryLimits(entities)
        }
        trackCategoryLimitsSnapshot(budgetId)
    }

    private suspend fun trackCategoryLimitsSnapshot(budgetId: Long) {
        val tracker = syncChangeTracker?.get() ?: return
        val budget = budgetDao.getBudgetById(budgetId) ?: return
        val ownerId = budget.ownerId.ifBlank { p2pPreferences?.get()?.getDeviceId() ?: "" }
        val limits = budgetDao.getCategoryLimitsForBudgetSync(budgetId)
        tracker.trackBudgetCategoryLimits(
            com.reddy.vittify.data.sync.model.BudgetCategoryLimitsSyncPayload(
                budgetOwnerId = ownerId,
                budgetName = budget.name,
                budgetYear = budget.year,
                budgetMonth = budget.month,
                limits = limits.map {
                    com.reddy.vittify.data.sync.model.BudgetCategoryLimitSyncItem(
                        categoryName = it.categoryName,
                        limitAmount = it.limitAmount
                    )
                }
            )
        )
    }

    // Spending calculation methods
    suspend fun getBudgetWithSpending(
        budget: BudgetEntity,
        displayCurrency: String? = null,
        excludeSampleTransactions: Boolean = false
    ): BudgetWithSpending {
        val startDate = budget.startDate
        val endDate = budget.endDate
        val effectiveCurrency = displayCurrency ?: budget.currency
        val rawCategoryLimits = budgetDao.getCategoryLimitsForBudgetSync(budget.id)
        val convertedBudget = if (!effectiveCurrency.equals(budget.currency, ignoreCase = true)) {
            budget.copy(
                amount = currencyConversionService.convertAmount(budget.amount, budget.currency, effectiveCurrency),
                currency = effectiveCurrency
            )
        } else {
            budget
        }
        val categoryLimits = if (!effectiveCurrency.equals(budget.currency, ignoreCase = true)) {
            rawCategoryLimits.map { limit ->
                limit.copy(
                    limitAmount = currencyConversionService.convertAmount(
                        limit.limitAmount,
                        budget.currency,
                        effectiveCurrency
                    )
                )
            }
        } else {
            rawCategoryLimits
        }

        if (endDate.isBefore(startDate)) {
            return BudgetWithSpending(
                budget = convertedBudget,
                currentSpending = BigDecimal.ZERO,
                categoryLimits = categoryLimits,
                categorySpending = emptyMap(),
                daysRemaining = 0,
                daysInMonth = 1
            )
        }

        val now = LocalDateTime.now()
        val accountsById = accountBalanceDao.getAllLatestBalances().first().associateBy { it.id }

        // Get transactions for the budget period
        var transactions = transactionDao.getTransactionsBetweenDatesList(startDate, endDate)
            .filter { !it.isDeleted && (!excludeSampleTransactions || !it.isSample) }
            
        // Filter by budget type (only count CREDIT as spending on credit cards, not bank-account refunds)
        transactions = if (budget.budgetType == BudgetType.EXPENSE) {
            transactions.filter { tx ->
                tx.transactionType == TransactionType.EXPENSE ||
                    (tx.transactionType == TransactionType.CREDIT && isCreditCardTransaction(tx, accountsById))
            }
        } else {
            transactions.filter { it.transactionType == TransactionType.INCOME }
        }
        
        // Filter by tracking type
        if (budget.trackType == BudgetTrackType.ADDED_ONLY) {
            transactions = transactions.filter { it.smsBody.isNullOrBlank() }
        }
        
        // Filter by accounts if specified (supports account IDs and legacy "BankName:Last4" keys)
        if (budget.accountIds.isNotEmpty()) {
            transactions = transactions.filter { txn ->
                matchesBudgetAccounts(txn, budget.accountIds, accountsById)
            }
        }
        
        val (totalSpending, categorySpending) = computeSpendingTotals(transactions, effectiveCurrency)

        // Calculate days remaining (inclusive of start and end calendar days)
        val totalDays = (java.time.temporal.ChronoUnit.DAYS.between(startDate.toLocalDate(), endDate.toLocalDate()).toInt() + 1)
            .coerceAtLeast(1)

        val daysRemaining = if (now.isBefore(startDate)) {
            totalDays
        } else if (now.isAfter(endDate)) {
            0
        } else {
            (java.time.temporal.ChronoUnit.DAYS.between(now.toLocalDate(), endDate.toLocalDate()).toInt() + 1)
                .coerceIn(0, totalDays)
        }

        return BudgetWithSpending(
            budget = convertedBudget,
            currentSpending = totalSpending,
            categoryLimits = categoryLimits,
            categorySpending = categorySpending,
            daysRemaining = daysRemaining,
            daysInMonth = totalDays
        )
    }

    private fun matchesBudgetAccounts(
        txn: TransactionEntity,
        budgetAccountIds: List<String>,
        accountsById: Map<String, com.reddy.vittify.data.database.entity.AccountBalanceEntity>
    ): Boolean {
        val primaryId = txn.accountId?.ifBlank { null } ?: txn.fromAccountId?.ifBlank { null }
        if (primaryId != null) {
            if (budgetAccountIds.contains(primaryId)) return true
            val account = accountsById[primaryId] ?: return false
            val legacyKey = "${account.bankName}:${account.accountLast4}"
            return budgetAccountIds.contains(legacyKey)
        }
        val last4 = txn.fromAccount?.trim()?.ifBlank { null } ?: return false
        val matched = accountsById.values
            .filter { it.accountLast4.equals(last4, ignoreCase = true) }
            .singleOrNull() ?: return false
        return budgetAccountIds.contains(matched.id) ||
            budgetAccountIds.contains("${matched.bankName}:${matched.accountLast4}")
    }

    private fun isCreditCardTransaction(
        tx: TransactionEntity,
        accountsById: Map<String, com.reddy.vittify.data.database.entity.AccountBalanceEntity>
    ): Boolean {
        val explicitId = tx.accountId?.ifBlank { null } ?: tx.fromAccountId?.ifBlank { null }
        if (explicitId != null) {
            return accountsById[explicitId]?.isCreditCard == true
        }
        val last4 = tx.fromAccount?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        val matches = accountsById.values.filter { it.accountLast4.equals(last4, ignoreCase = true) }
        return matches.isNotEmpty() && matches.all { it.isCreditCard }
    }

    fun getBudgetsWithSpendingForMonth(
        year: Int,
        month: Int,
        displayCurrency: String? = null
    ): Flow<List<BudgetWithSpending>> {
        val startOfMonth = YearMonth.of(year, month).atDay(1).atStartOfDay()
        val endOfMonth = YearMonth.of(year, month).atEndOfMonth().atTime(java.time.LocalTime.MAX)
        
        return combine(
            budgetDao.getAllBudgets(),
            transactionDao.getAllTransactions(),
            budgetDao.getAllCategoryLimits(),
            accountBalanceDao.getAllLatestBalances()
        ) { budgets, transactions, categoryLimits, accounts ->
            val accountsById = accounts.associateBy { it.id }
            budgets.filter { budget ->
                budget.isActive &&
                    !budget.endDate.isBefore(budget.startDate) &&
                    (budget.startDate.isBefore(endOfMonth) || budget.startDate.isEqual(endOfMonth)) &&
                    (budget.endDate.isAfter(startOfMonth) || budget.endDate.isEqual(startOfMonth))
            }.map { budget ->
                calculateSpending(budget, transactions, categoryLimits, accountsById, displayCurrency)
            }
        }
    }

    fun getAllBudgetsWithSpending(displayCurrency: String? = null): Flow<List<BudgetWithSpending>> {
        return combine(
            budgetDao.getAllBudgets(),
            transactionDao.getAllTransactions(),
            budgetDao.getAllCategoryLimits(),
            accountBalanceDao.getAllLatestBalances()
        ) { budgets, transactions, categoryLimits, accounts ->
            val accountsById = accounts.associateBy { it.id }
            budgets.map { budget ->
                calculateSpending(budget, transactions, categoryLimits, accountsById, displayCurrency)
            }
        }
    }

    private suspend fun calculateSpending(
        budget: BudgetEntity,
        allTransactions: List<TransactionEntity>,
        allCategoryLimits: List<BudgetCategoryLimitEntity>,
        accountsById: Map<String, com.reddy.vittify.data.database.entity.AccountBalanceEntity>,
        displayCurrency: String? = null
    ): BudgetWithSpending {
        val startDate = budget.startDate
        val endDate = budget.endDate
        val effectiveCurrency = displayCurrency ?: budget.currency
        val convertedBudget = if (!effectiveCurrency.equals(budget.currency, ignoreCase = true)) {
            budget.copy(
                amount = currencyConversionService.convertAmount(budget.amount, budget.currency, effectiveCurrency),
                currency = effectiveCurrency
            )
        } else {
            budget
        }

        // Get category limits for this budget (converted directly into effectiveCurrency)
        val rawLimits = allCategoryLimits.filter { it.budgetId == budget.id }
        val categoryLimits = if (!effectiveCurrency.equals(budget.currency, ignoreCase = true)) {
            rawLimits.map { limit ->
                limit.copy(
                    limitAmount = currencyConversionService.convertAmount(
                        limit.limitAmount,
                        budget.currency,
                        effectiveCurrency
                    )
                )
            }
        } else {
            rawLimits
        }

        if (endDate.isBefore(startDate)) {
            return BudgetWithSpending(
                budget = convertedBudget,
                currentSpending = BigDecimal.ZERO,
                categoryLimits = categoryLimits,
                categorySpending = emptyMap(),
                daysRemaining = 0,
                daysInMonth = 1
            )
        }

        val now = LocalDateTime.now()

        // Filter transactions for this specific budget (already excludes deleted by DAO)
        var transactions = allTransactions.filter { txn ->
            (txn.dateTime.isAfter(startDate) || txn.dateTime.isEqual(startDate)) &&
            (txn.dateTime.isBefore(endDate) || txn.dateTime.isEqual(endDate))
        }

        // Filter by budget type (only count CREDIT as spending on credit cards, not bank-account refunds)
        transactions = if (budget.budgetType == BudgetType.EXPENSE) {
            transactions.filter { tx ->
                tx.transactionType == TransactionType.EXPENSE ||
                    (tx.transactionType == TransactionType.CREDIT && isCreditCardTransaction(tx, accountsById))
            }
        } else {
            transactions.filter { it.transactionType == TransactionType.INCOME }
        }
        
        // Filter by tracking type
        if (budget.trackType == BudgetTrackType.ADDED_ONLY) {
            transactions = transactions.filter { it.smsBody.isNullOrBlank() }
        }
        
        // Filter by accounts if specified (supports account IDs and legacy "BankName:Last4" keys)
        if (budget.accountIds.isNotEmpty()) {
            transactions = transactions.filter { txn ->
                matchesBudgetAccounts(txn, budget.accountIds, accountsById)
            }
        }

        val (totalSpending, categorySpending) = computeSpendingTotals(transactions, effectiveCurrency)

        // Calculate days remaining (inclusive of start and end calendar days)
        val totalDays = (java.time.temporal.ChronoUnit.DAYS.between(startDate.toLocalDate(), endDate.toLocalDate()).toInt() + 1)
            .coerceAtLeast(1)

        val daysRemaining = if (now.isBefore(startDate)) {
            totalDays
        } else if (now.isAfter(endDate)) {
            0
        } else {
            (java.time.temporal.ChronoUnit.DAYS.between(now.toLocalDate(), endDate.toLocalDate()).toInt() + 1)
                .coerceIn(0, totalDays)
        }

        return BudgetWithSpending(
            budget = convertedBudget,
            currentSpending = totalSpending,
            categoryLimits = categoryLimits,
            categorySpending = categorySpending,
            daysRemaining = daysRemaining,
            daysInMonth = totalDays
        )
    }

    private suspend fun computeSpendingTotals(
        transactions: List<TransactionEntity>,
        targetCurrency: String
    ): Pair<BigDecimal, Map<String, BigDecimal>> {
        var totalSpending = BigDecimal.ZERO
        val categorySpending = mutableMapOf<String, BigDecimal>()

        for (txn in transactions) {
            val needsConversion = !txn.currency.equals(targetCurrency, ignoreCase = true)
            val items = transactionItemDao.getItemsForTransactionSync(txn.id)
            if (items.isNotEmpty()) {
                for (item in items) {
                    val itemAmount = if (needsConversion) {
                        currencyConversionService.convertAmount(item.amount, txn.currency, targetCurrency)
                    } else {
                        item.amount
                    }
                    totalSpending += itemAmount
                    categorySpending[item.category] = (categorySpending[item.category] ?: BigDecimal.ZERO) + itemAmount
                }
            } else {
                val txnAmount = if (needsConversion) {
                    currencyConversionService.convertAmount(txn.amount, txn.currency, targetCurrency)
                } else {
                    txn.amount
                }
                totalSpending += txnAmount
                categorySpending[txn.category] = (categorySpending[txn.category] ?: BigDecimal.ZERO) + txnAmount
            }
        }

        return totalSpending to categorySpending
    }

    suspend fun getCategoryLimitsWithSpending(budgetId: Long): List<CategoryLimitWithSpending> {
        val budget = budgetDao.getBudgetById(budgetId) ?: return emptyList()
        val budgetWithSpending = getBudgetWithSpending(budget)

        return budgetWithSpending.categoryLimits.map { limit ->
            CategoryLimitWithSpending(
                limit = limit,
                currentSpending = budgetWithSpending.categorySpending[limit.categoryName] ?: BigDecimal.ZERO
            )
        }
    }

    fun getTransactionsForBudget(
        budget: BudgetEntity,
        displayCurrency: String? = null,
        preserveOriginalCurrency: Boolean = false
    ): Flow<List<TransactionEntity>> {
        val startDate = budget.startDate
        val endDate = budget.endDate
        val targetCurrency = displayCurrency ?: budget.currency

        return combine(
            transactionDao.getTransactionsBetweenDates(startDate, endDate),
            accountBalanceDao.getAllLatestBalances()
        ) { transactions, accounts ->
            val accountsMap = accounts.associateBy { it.id }
            var filtered = transactions.filter { !it.isDeleted }
            
            // Filter by budget type (only count CREDIT as spending on credit cards, not bank-account refunds)
            filtered = if (budget.budgetType == BudgetType.EXPENSE) {
                filtered.filter { tx ->
                    tx.transactionType == TransactionType.EXPENSE ||
                        (tx.transactionType == TransactionType.CREDIT && isCreditCardTransaction(tx, accountsMap))
                }
            } else {
                filtered.filter { it.transactionType == TransactionType.INCOME }
            }
            
            // Filter by tracking type
            if (budget.trackType == BudgetTrackType.ADDED_ONLY) {
                filtered = filtered.filter { it.smsBody.isNullOrBlank() }
            }
            
            // Filter by accounts if specified (supports account IDs and legacy "BankName:Last4" keys)
            if (budget.accountIds.isNotEmpty()) {
                filtered = filtered.filter { txn ->
                    matchesBudgetAccounts(txn, budget.accountIds, accountsMap)
                }
            }

            // Convert directly into displayCurrency to avoid double-FX round-trip drift,
            // or preserve original currencies when caller renders secondary converted amounts.
            if (preserveOriginalCurrency) {
                filtered
            } else {
                filtered.map { txn ->
                    if (!txn.currency.equals(targetCurrency, ignoreCase = true)) {
                        val convertedAmount = currencyConversionService.convertAmount(txn.amount, txn.currency, targetCurrency)
                        txn.copy(amount = convertedAmount, currency = targetCurrency)
                    } else {
                        txn
                    }
                }
            }
        }
    }
}
