package com.reddy.vittify.data.repository

import androidx.room.withTransaction
import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.data.database.VittifyDatabase
import com.reddy.vittify.data.database.dao.AccountBalanceDao
import com.reddy.vittify.data.database.dao.BudgetDao
import com.reddy.vittify.data.database.dao.PersonLedgerDao
import com.reddy.vittify.data.database.dao.TagDao
import com.reddy.vittify.data.database.dao.TransactionDao
import com.reddy.vittify.data.database.dao.TransactionItemDao
import com.reddy.vittify.data.database.entity.BudgetCategoryLimitEntity
import com.reddy.vittify.data.database.entity.BudgetEntity
import com.reddy.vittify.data.database.entity.BudgetScopeCategoryEntity
import com.reddy.vittify.data.database.entity.BudgetScopeMode
import com.reddy.vittify.data.database.entity.BudgetTagEntity
import com.reddy.vittify.data.database.entity.BudgetTrackType
import com.reddy.vittify.data.database.entity.BudgetType
import com.reddy.vittify.data.database.entity.LedgerDirection
import com.reddy.vittify.data.database.entity.TagEntity
import com.reddy.vittify.data.database.entity.TagType
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.SyncChangeTracker
import com.reddy.vittify.data.sync.model.BudgetCategoryLimitSyncItem
import com.reddy.vittify.data.sync.model.BudgetCategoryLimitsSyncPayload
import com.reddy.vittify.data.sync.model.BudgetScopeCategorySyncItem
import com.reddy.vittify.data.sync.model.BudgetScopeSyncPayload
import com.reddy.vittify.data.sync.model.SyncChangeEntity
import com.reddy.vittify.data.sync.model.TagNaturalKey
import com.reddy.vittify.di.ApplicationScope
import com.reddy.vittify.domain.model.ScopeFilter
import com.reddy.vittify.domain.model.ScopeMatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

data class BudgetWithSpending(
    val budget: BudgetEntity,
    val currentSpending: BigDecimal,
    val categoryLimits: List<BudgetCategoryLimitEntity>,
    val categorySpending: Map<String, BigDecimal>,
    val daysRemaining: Int,
    val daysInMonth: Int,
    val scopeCategories: List<BudgetScopeCategoryEntity> = emptyList(),
    val scopeEventTags: List<TagEntity> = emptyList(),
    val scopePeople: List<TagEntity> = emptyList(),
    val hasEmptyScopeWarning: Boolean = false,
    val grossSpending: BigDecimal = currentSpending,
    val reimbursedAmount: BigDecimal = BigDecimal.ZERO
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
    private val database: VittifyDatabase,
    private val budgetDao: BudgetDao,
    private val transactionDao: TransactionDao,
    private val transactionItemDao: TransactionItemDao,
    private val accountBalanceDao: AccountBalanceDao,
    private val tagDao: TagDao,
    private val personLedgerDao: PersonLedgerDao,
    private val currencyConversionService: CurrencyConversionService,
    @ApplicationScope private val externalScope: CoroutineScope,
    private val p2pPreferences: dagger.Lazy<P2pSyncPreferencesRepository>? = null,
    private val syncChangeTracker: dagger.Lazy<SyncChangeTracker>? = null
) {

    val allBudgets: StateFlow<List<BudgetEntity>> = budgetDao.getAllBudgets()
        .stateIn(
            scope = externalScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    fun getAllBudgets(): Flow<List<BudgetEntity>> = budgetDao.getAllBudgets()

    fun getActiveBudgets(): Flow<List<BudgetEntity>> = budgetDao.getActiveBudgets()

    suspend fun getBudgetById(budgetId: Long): BudgetEntity? = budgetDao.getBudgetById(budgetId)

    suspend fun getBudgetByYearMonth(year: Int, month: Int): BudgetEntity? =
        budgetDao.getBudgetByYearMonth(year, month)

    fun getActiveBudgetsForMonth(year: Int, month: Int): Flow<List<BudgetEntity>> =
        budgetDao.getActiveBudgetsForMonth(year, month)

    fun getAllBudgetTags(): Flow<List<BudgetTagEntity>> = budgetDao.getAllBudgetTags()

    fun getAllScopeCategories(): Flow<List<BudgetScopeCategoryEntity>> = budgetDao.getAllScopeCategories()

    fun getAllLedgerEntries(): Flow<List<com.reddy.vittify.data.database.entity.PersonLedgerEntryEntity>> =
        personLedgerDao.getAllEntries()

    suspend fun getTagIdsForBudgetSync(budgetId: Long): List<Long> =
        budgetDao.getTagIdsForBudgetSync(budgetId)

    suspend fun getScopeCategoriesForBudgetSync(budgetId: Long): List<BudgetScopeCategoryEntity> =
        budgetDao.getScopeCategoriesForBudgetSync(budgetId)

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
        syncChangeTracker?.get()?.trackBudget(budget.copy(id = id), SyncChangeEntity.OP_INSERT)
        return id
    }

    suspend fun insertBudget(budget: BudgetEntity): Long {
        val owner = if (budget.ownerId.isBlank()) {
            p2pPreferences?.get()?.getDeviceId() ?: ""
        } else budget.ownerId
        val id = budgetDao.insertBudget(budget.copy(ownerId = owner))
        syncChangeTracker?.get()?.trackBudget(budget.copy(id = id, ownerId = owner), SyncChangeEntity.OP_INSERT)
        return id
    }

    suspend fun updateBudget(budget: BudgetEntity) {
        val updated = budget.copy(updatedAt = LocalDateTime.now())
        budgetDao.updateBudget(updated)
        syncChangeTracker?.get()?.trackBudget(updated, SyncChangeEntity.OP_UPDATE)
    }

    suspend fun deleteBudget(budgetId: Long) {
        val existing = budgetDao.getBudgetById(budgetId)
        budgetDao.deleteBudget(budgetId)
        if (existing != null) {
            syncChangeTracker?.get()?.trackBudget(existing, SyncChangeEntity.OP_DELETE)
        }
    }

    suspend fun deleteSampleBudgets() {
        budgetDao.deleteSampleBudgets()
    }

    suspend fun deleteAllBudgets() {
        budgetDao.deleteAllBudgetTags()
        budgetDao.deleteAllScopeCategories()
        budgetDao.deleteAllBudgets()
    }

    fun getAllCategoryLimits(): Flow<List<BudgetCategoryLimitEntity>> = budgetDao.getAllCategoryLimits()

    fun getCategoryLimitsForBudget(budgetId: Long): Flow<List<BudgetCategoryLimitEntity>> =
        budgetDao.getCategoryLimitsForBudget(budgetId)

    suspend fun getCategoryLimitsForBudgetSync(budgetId: Long): List<BudgetCategoryLimitEntity> =
        budgetDao.getCategoryLimitsForBudgetSync(budgetId)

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

    suspend fun replaceBudgetScope(
        budgetId: Long,
        scopeMode: BudgetScopeMode,
        netReimbursements: Boolean,
        categories: List<Pair<String, String>>,
        tagIds: Set<Long>
    ) {
        database.withTransaction {
            val budget = budgetDao.getBudgetById(budgetId) ?: return@withTransaction
            budgetDao.updateBudget(
                budget.copy(
                    scopeMode = scopeMode,
                    netReimbursements = netReimbursements,
                    updatedAt = LocalDateTime.now()
                )
            )
            budgetDao.deleteScopeCategoriesForBudget(budgetId)
            budgetDao.deleteBudgetTagsForBudget(budgetId)
            if (scopeMode == BudgetScopeMode.FILTERED) {
                val catEntities = categories
                    .map { (cat, sub) -> cat.trim() to sub.trim() }
                    .filter { it.first.isNotEmpty() }
                    .distinct()
                    .map { (cat, sub) ->
                        BudgetScopeCategoryEntity(
                            budgetId = budgetId,
                            categoryName = cat,
                            subcategoryName = sub
                        )
                    }
                if (catEntities.isNotEmpty()) {
                    budgetDao.insertScopeCategories(catEntities)
                }
                if (tagIds.isNotEmpty()) {
                    budgetDao.insertBudgetTags(tagIds.map { BudgetTagEntity(budgetId, it) })
                }
            }
        }
        trackBudgetScopeSnapshot(budgetId)
    }

    private suspend fun trackCategoryLimitsSnapshot(budgetId: Long) {
        val tracker = syncChangeTracker?.get() ?: return
        val budget = budgetDao.getBudgetById(budgetId) ?: return
        val ownerId = budget.ownerId.ifBlank { p2pPreferences?.get()?.getDeviceId() ?: "" }
        val limits = budgetDao.getCategoryLimitsForBudgetSync(budgetId)
        tracker.trackBudgetCategoryLimits(
            BudgetCategoryLimitsSyncPayload(
                budgetOwnerId = ownerId,
                budgetName = budget.name,
                budgetYear = budget.year,
                budgetMonth = budget.month,
                limits = limits.map {
                    BudgetCategoryLimitSyncItem(
                        categoryName = it.categoryName,
                        limitAmount = it.limitAmount
                    )
                }
            )
        )
    }

    suspend fun trackBudgetScopeSnapshot(budgetId: Long) {
        val tracker = syncChangeTracker?.get() ?: return
        val budget = budgetDao.getBudgetById(budgetId) ?: return
        val ownerId = budget.ownerId.ifBlank { p2pPreferences?.get()?.getDeviceId() ?: "" }
        val tagsById = tagDao.getAllTagsSync().associateBy { it.id }
        val tagIds = budgetDao.getTagIdsForBudgetSync(budgetId)
        val categories = budgetDao.getScopeCategoriesForBudgetSync(budgetId)
        tracker.trackBudgetScope(
            BudgetScopeSyncPayload(
                budgetOwnerId = ownerId,
                budgetName = budget.name,
                budgetYear = budget.year,
                budgetMonth = budget.month,
                scopeMode = budget.scopeMode,
                netReimbursements = budget.netReimbursements,
                categories = categories.map {
                    BudgetScopeCategorySyncItem(
                        categoryName = it.categoryName,
                        subcategoryName = it.subcategoryName
                    )
                },
                tags = tagIds.mapNotNull { tid ->
                    val tag = tagsById[tid] ?: return@mapNotNull null
                    TagNaturalKey(
                        ownerId = tag.ownerId.ifBlank { ownerId },
                        type = tag.type,
                        normalizedName = tag.normalizedName
                    )
                }
            )
        )
    }

    private suspend fun loadScopeContext(budgetId: Long): Triple<List<BudgetScopeCategoryEntity>, List<TagEntity>, List<TagEntity>> {
        val categories = budgetDao.getScopeCategoriesForBudgetSync(budgetId)
        val tagIds = budgetDao.getTagIdsForBudgetSync(budgetId).toSet()
        if (tagIds.isEmpty()) return Triple(categories, emptyList(), emptyList())
        val allTags = tagDao.getAllTagsSync()
        val matched = allTags.filter { it.id in tagIds }
        val eventTags = matched.filter { it.type == TagType.TAG }
        val people = matched.filter { it.type == TagType.PERSON }
        return Triple(categories, eventTags, people)
    }

    // Spending calculation methods
    suspend fun getBudgetWithSpending(
        budget: BudgetEntity,
        displayCurrency: String? = null,
        excludeSampleTransactions: Boolean = false,
        transactionFilter: ((TransactionEntity) -> Boolean)? = null
    ): BudgetWithSpending {
        val accountsById = accountBalanceDao.getAllLatestBalances().first().associateBy { it.id }
        val rawCategoryLimits = budgetDao.getCategoryLimitsForBudgetSync(budget.id)
        val rawTransactions = if (budget.endDate.isBefore(budget.startDate)) {
            emptyList()
        } else {
            transactionDao.getTransactionsBetweenDatesList(budget.startDate, budget.endDate)
                .filter {
                    !it.isDeleted &&
                        (!excludeSampleTransactions || !it.isSample) &&
                        (transactionFilter == null || transactionFilter(it))
                }
        }
        val (scopeCategories, scopeEventTags, scopePeople) = loadScopeContext(budget.id)
        val txTagIdsMap = tagDao.getAllTransactionTagsSync()
            .groupBy { it.transactionId }
            .mapValues { (_, list) -> list.map { it.tagId }.toSet() }
        val itemTagIdsMap = tagDao.getAllTransactionItemTagsSync()
            .groupBy { it.transactionItemId }
            .mapValues { (_, list) -> list.map { it.tagId }.toSet() }
        val ledgerEntries = if (budget.netReimbursements) personLedgerDao.getAllEntriesSync() else emptyList()

        return calculateBudgetSpendingInternal(
            budget = budget,
            candidateTransactions = rawTransactions,
            rawCategoryLimits = rawCategoryLimits,
            accountsById = accountsById,
            scopeCategories = scopeCategories,
            scopeEventTags = scopeEventTags,
            scopePeople = scopePeople,
            txTagIdsMap = txTagIdsMap,
            itemTagIdsMap = itemTagIdsMap,
            allLedgerEntries = ledgerEntries,
            displayCurrency = displayCurrency
        )
    }

    private fun matchesBudgetOwner(
        recordOwnerId: String,
        budgetOwnerId: String,
        myDeviceId: String,
        partnerDeviceId: String?
    ): Boolean {
        if (budgetOwnerId.isBlank()) return true
        val budgetIsLocal = com.reddy.vittify.data.sync.model.isLocalOwnerRecord(budgetOwnerId, myDeviceId, partnerDeviceId)
        val recordIsLocal = com.reddy.vittify.data.sync.model.isLocalOwnerRecord(recordOwnerId, myDeviceId, partnerDeviceId)
        return if (budgetIsLocal) recordIsLocal else recordOwnerId == budgetOwnerId
    }

    private suspend fun calculateBudgetSpendingInternal(
        budget: BudgetEntity,
        candidateTransactions: List<TransactionEntity>,
        rawCategoryLimits: List<BudgetCategoryLimitEntity>,
        accountsById: Map<String, com.reddy.vittify.data.database.entity.AccountBalanceEntity>,
        scopeCategories: List<BudgetScopeCategoryEntity>,
        scopeEventTags: List<TagEntity>,
        scopePeople: List<TagEntity>,
        txTagIdsMap: Map<Long, Set<Long>>,
        itemTagIdsMap: Map<Long, Set<Long>>,
        allLedgerEntries: List<com.reddy.vittify.data.database.entity.PersonLedgerEntryEntity>,
        displayCurrency: String?
    ): BudgetWithSpending {
        val startDate = budget.startDate
        val endDate = budget.endDate
        val effectiveCurrency = displayCurrency ?: budget.currency
        val convertedBudget = if (!effectiveCurrency.equals(budget.currency, ignoreCase = true)) {
            budget.copy(
                amount = currencyConversionService.convertAmount(budget.amount, budget.currency, effectiveCurrency),
                currency = effectiveCurrency
            )
        } else budget

        val categoryLimits = if (!effectiveCurrency.equals(budget.currency, ignoreCase = true)) {
            rawCategoryLimits.map { limit ->
                limit.copy(
                    limitAmount = currencyConversionService.convertAmount(limit.limitAmount, budget.currency, effectiveCurrency)
                )
            }
        } else rawCategoryLimits

        val filter = ScopeFilter(
            scopeMode = budget.scopeMode,
            categories = scopeCategories,
            eventTagIds = scopeEventTags.map { it.id }.toSet(),
            personTagIds = scopePeople.map { it.id }.toSet()
        )
        val hasEmptyScope = filter.isEmptyFiltered

        if (endDate.isBefore(startDate)) {
            return BudgetWithSpending(
                budget = convertedBudget,
                currentSpending = BigDecimal.ZERO,
                categoryLimits = categoryLimits,
                categorySpending = emptyMap(),
                daysRemaining = 0,
                daysInMonth = 1,
                scopeCategories = scopeCategories,
                scopeEventTags = scopeEventTags,
                scopePeople = scopePeople,
                hasEmptyScopeWarning = hasEmptyScope
            )
        }

        val now = LocalDateTime.now()
        val totalDays = (ChronoUnit.DAYS.between(startDate.toLocalDate(), endDate.toLocalDate()).toInt() + 1)
            .coerceAtLeast(1)
        val daysRemaining = when {
            now.isBefore(startDate) -> totalDays
            now.isAfter(endDate) -> 0
            else -> (ChronoUnit.DAYS.between(now.toLocalDate(), endDate.toLocalDate()).toInt() + 1)
                .coerceIn(0, totalDays)
        }

        if (hasEmptyScope) {
            return BudgetWithSpending(
                budget = convertedBudget,
                currentSpending = BigDecimal.ZERO,
                categoryLimits = categoryLimits,
                categorySpending = emptyMap(),
                daysRemaining = daysRemaining,
                daysInMonth = totalDays,
                scopeCategories = scopeCategories,
                scopeEventTags = scopeEventTags,
                scopePeople = scopePeople,
                hasEmptyScopeWarning = true
            )
        }

        val settlementTxIds = if (budget.budgetType == BudgetType.SAVINGS) {
            allLedgerEntries.ifEmpty { personLedgerDao.getAllEntriesSync() }
                .filter { it.transactionId != null && (it.direction == LedgerDirection.SETTLEMENT_RECEIVED || it.direction == LedgerDirection.SETTLEMENT_PAID) }
                .mapNotNull { it.transactionId }
                .toSet()
        } else emptySet()

        val prefs = p2pPreferences?.get()
        val myDeviceId = prefs?.getDeviceId() ?: ""
        val partnerDeviceId = prefs?.getPartnerUserId()
        val accountOwnerMap = accountsById.mapValues { it.value.ownerId }
        val unambiguousLast4Owner = accountsById.values
            .filter { it.accountLast4.isNotBlank() && it.ownerId.isNotBlank() }
            .groupBy { it.accountLast4 }
            .mapValues { (_, list) -> list.map { it.ownerId }.distinct() }
            .filter { (_, owners) -> owners.size == 1 }
            .mapValues { (_, owners) -> owners.first() }

        var transactions = candidateTransactions.filter { txn ->
            val inRange = (txn.dateTime.isAfter(startDate) || txn.dateTime.isEqual(startDate)) &&
                (txn.dateTime.isBefore(endDate) || txn.dateTime.isEqual(endDate))
            if (!inRange) return@filter false
            if (prefs == null) return@filter true
            val resolvedOwner = com.reddy.vittify.data.sync.model.resolveRecordOwnerId(
                recordOwnerId = txn.ownerId,
                accountId = txn.accountId ?: txn.fromAccountId,
                accountLast4 = txn.fromAccount,
                accountOwnerById = accountOwnerMap,
                unambiguousLast4Owner = unambiguousLast4Owner,
                fallbackOwnerId = myDeviceId
            )
            matchesBudgetOwner(resolvedOwner, budget.ownerId, myDeviceId, partnerDeviceId)
        }

        // Filter by budget type (only count CREDIT as spending on credit cards, not bank-account refunds)
        transactions = if (budget.budgetType == BudgetType.EXPENSE) {
            transactions.filter { tx ->
                tx.transactionType == TransactionType.EXPENSE ||
                    (tx.transactionType == TransactionType.CREDIT && isCreditCardTransaction(tx, accountsById))
            }
        } else {
            transactions.filter { it.transactionType == TransactionType.INCOME && it.id !in settlementTxIds }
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

        var grossSpending = BigDecimal.ZERO
        val categorySpending = mutableMapOf<String, BigDecimal>()
        val matchedTxIds = mutableSetOf<Long>()
        val matchedItemIds = mutableSetOf<Long>()

        val itemsByTxId = if (transactions.isNotEmpty()) {
            transactionItemDao.getItemsForTransactions(transactions.map { it.id })
                .groupBy { it.transactionId }
        } else {
            emptyMap()
        }

        for (txn in transactions) {
            val needsConversion = !txn.currency.equals(effectiveCurrency, ignoreCase = true)
            val items = itemsByTxId[txn.id].orEmpty()
            val txTags = txTagIdsMap[txn.id].orEmpty()
            val result = ScopeMatcher.evaluateTransaction(
                transaction = txn,
                items = items,
                txTagIds = txTags,
                itemTagIds = itemTagIdsMap,
                filter = filter,
                convertAmount = { amt ->
                    if (needsConversion) currencyConversionService.convertAmount(amt, txn.currency, effectiveCurrency)
                    else amt
                }
            )
            if (result.matches) {
                grossSpending += result.matchedAmount
                matchedTxIds.add(txn.id)
                result.matchedItems.forEach { matchedItemIds.add(it.id) }
                result.categoryAmounts.forEach { (cat, amt) ->
                    categorySpending[cat] = (categorySpending[cat] ?: BigDecimal.ZERO) + amt
                }
            }
        }

        val relevantLedgerEntries = if (budget.netReimbursements && budget.budgetType == BudgetType.EXPENSE && allLedgerEntries.isNotEmpty()) {
            if (prefs != null) {
                allLedgerEntries.filter { matchesBudgetOwner(it.ownerId, budget.ownerId, myDeviceId, partnerDeviceId) }
            } else allLedgerEntries
        } else emptyList()

        val reimbursedAmount = if (relevantLedgerEntries.isNotEmpty()) {
            computeReimbursedAmount(
                budget = budget,
                filter = filter,
                matchedTxIds = matchedTxIds,
                matchedItemIds = matchedItemIds,
                allLedgerEntries = relevantLedgerEntries,
                effectiveCurrency = effectiveCurrency
            )
        } else BigDecimal.ZERO

        val netSpending = (grossSpending - reimbursedAmount).coerceAtLeast(BigDecimal.ZERO)
        if (reimbursedAmount > BigDecimal.ZERO && grossSpending > BigDecimal.ZERO) {
            val netRatio = netSpending.divide(grossSpending, 8, java.math.RoundingMode.HALF_UP)
            categorySpending.replaceAll { _, amt ->
                amt.multiply(netRatio).setScale(2, java.math.RoundingMode.HALF_UP)
            }
        }

        return BudgetWithSpending(
            budget = convertedBudget,
            currentSpending = netSpending,
            categoryLimits = categoryLimits,
            categorySpending = categorySpending,
            daysRemaining = daysRemaining,
            daysInMonth = totalDays,
            scopeCategories = scopeCategories,
            scopeEventTags = scopeEventTags,
            scopePeople = scopePeople,
            hasEmptyScopeWarning = false,
            grossSpending = grossSpending,
            reimbursedAmount = reimbursedAmount
        )
    }

    private suspend fun computeReimbursedAmount(
        budget: BudgetEntity,
        filter: ScopeFilter,
        matchedTxIds: Set<Long>,
        matchedItemIds: Set<Long>,
        allLedgerEntries: List<com.reddy.vittify.data.database.entity.PersonLedgerEntryEntity>,
        effectiveCurrency: String
    ): BigDecimal {
        // Direct settlements linked to specific debt entries whose tx/item belongs to this budget
        val debtEntriesById = allLedgerEntries
            .filter { it.direction == LedgerDirection.LENT || it.direction == LedgerDirection.BORROWED }
            .associateBy { it.id }

        val relevantDebtPersonIds = debtEntriesById.values
            .filter { entry ->
                (entry.transactionItemId != null && entry.transactionItemId in matchedItemIds) ||
                    (entry.transactionItemId == null && entry.transactionId != null && entry.transactionId in matchedTxIds)
            }
            .map { it.personTagId }
            .toSet()

        val trackedPeopleIds = if (filter.personTagIds.isNotEmpty()) {
            filter.personTagIds
        } else {
            relevantDebtPersonIds
        }

        if (trackedPeopleIds.isEmpty()) return BigDecimal.ZERO

        var reimbursed = BigDecimal.ZERO
        for (entry in allLedgerEntries) {
            if (entry.direction != LedgerDirection.SETTLEMENT_RECEIVED) continue
            val matchesDirectDebt = entry.settledEntryId?.let { debtId ->
                val debt = debtEntriesById[debtId] ?: return@let false
                (debt.transactionItemId != null && debt.transactionItemId in matchedItemIds) ||
                    (debt.transactionItemId == null && debt.transactionId != null && debt.transactionId in matchedTxIds)
            } == true

            val matchesPersonWindow = filter.personTagIds.isNotEmpty() &&
                entry.personTagId in filter.personTagIds &&
                (entry.dateTime.isAfter(budget.startDate) || entry.dateTime.isEqual(budget.startDate)) &&
                (entry.dateTime.isBefore(budget.endDate) || entry.dateTime.isEqual(budget.endDate))

            if (matchesDirectDebt || (entry.settledEntryId == null && matchesPersonWindow)) {
                val amt = if (!entry.currency.equals(effectiveCurrency, ignoreCase = true)) {
                    currencyConversionService.convertAmount(entry.amount, entry.currency, effectiveCurrency)
                } else {
                    entry.amount
                }
                reimbursed += amt
            }
        }
        return reimbursed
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
        val prefs = p2pPreferences?.get()
        val myId = prefs?.getDeviceId() ?: ""
        val partnerId = prefs?.getPartnerUserId()
        val matched = accountsById.values
            .filter { acc ->
                acc.accountLast4.equals(last4, ignoreCase = true) &&
                    (prefs == null || matchesBudgetOwner(acc.ownerId, txn.ownerId.ifBlank { myId }, myId, partnerId))
            }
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
        val prefs = p2pPreferences?.get()
        val myId = prefs?.getDeviceId() ?: ""
        val partnerId = prefs?.getPartnerUserId()
        val matches = accountsById.values.filter { acc ->
            acc.accountLast4.equals(last4, ignoreCase = true) &&
                (prefs == null || matchesBudgetOwner(acc.ownerId, tx.ownerId.ifBlank { myId }, myId, partnerId))
        }
        return matches.isNotEmpty() && matches.all { it.isCreditCard }
    }

    fun getBudgetsWithSpendingForMonth(
        year: Int,
        month: Int,
        displayCurrency: String? = null
    ): Flow<List<BudgetWithSpending>> {
        val startOfMonth = YearMonth.of(year, month).atDay(1).atStartOfDay()
        val endOfMonth = YearMonth.of(year, month).atEndOfMonth().atTime(LocalTime.MAX)

        return getAllBudgetsWithSpending(displayCurrency).let { flow ->
            combine(
                flow,
                budgetDao.getAllBudgets()
            ) { list, _ ->
                list.filter { item ->
                    val b = item.budget
                    b.isActive &&
                        !b.endDate.isBefore(b.startDate) &&
                        (b.startDate.isBefore(endOfMonth) || b.startDate.isEqual(endOfMonth)) &&
                        (b.endDate.isAfter(startOfMonth) || b.endDate.isEqual(startOfMonth))
                }
            }
        }
    }

    fun getAllBudgetsWithSpending(displayCurrency: String? = null): Flow<List<BudgetWithSpending>> {
        val coreFlow = combine(
            budgetDao.getAllBudgets(),
            transactionDao.getAllTransactions(),
            budgetDao.getAllCategoryLimits(),
            accountBalanceDao.getAllLatestBalances()
        ) { budgets, transactions, categoryLimits, accounts ->
            CoreBudgetData(budgets, transactions, categoryLimits, accounts)
        }
        val scopeFlow = combine(
            budgetDao.getAllBudgetTags(),
            budgetDao.getAllScopeCategories(),
            tagDao.getAllTags(),
            tagDao.getAllTransactionTags(),
            tagDao.getAllTransactionItemTags()
        ) { budgetTags, scopeCats, tags, txTags, itemTags ->
            ScopeBudgetData(budgetTags, scopeCats, tags, txTags, itemTags)
        }
        return combine(
            coreFlow,
            scopeFlow,
            personLedgerDao.getAllEntries()
        ) { core, scope, ledgerEntries ->
            val accountsById = core.accounts.associateBy { it.id }
            val tagsById = scope.tags.associateBy { it.id }
            val budgetTagsMap = scope.budgetTags.groupBy { it.budgetId }.mapValues { (_, list) -> list.map { it.tagId }.toSet() }
            val scopeCatsMap = scope.scopeCats.groupBy { it.budgetId }
            val txTagIdsMap = scope.txTags.groupBy { it.transactionId }.mapValues { (_, list) -> list.map { it.tagId }.toSet() }
            val itemTagIdsMap = scope.itemTags.groupBy { it.transactionItemId }.mapValues { (_, list) -> list.map { it.tagId }.toSet() }

            core.budgets.map { budget ->
                val rawLimits = core.categoryLimits.filter { it.budgetId == budget.id }
                val bTagIds = budgetTagsMap[budget.id].orEmpty()
                val matchedTags = bTagIds.mapNotNull { tagsById[it] }
                val eventTags = matchedTags.filter { it.type == TagType.TAG }
                val people = matchedTags.filter { it.type == TagType.PERSON }
                val sCats = scopeCatsMap[budget.id].orEmpty()

                calculateBudgetSpendingInternal(
                    budget = budget,
                    candidateTransactions = core.transactions,
                    rawCategoryLimits = rawLimits,
                    accountsById = accountsById,
                    scopeCategories = sCats,
                    scopeEventTags = eventTags,
                    scopePeople = people,
                    txTagIdsMap = txTagIdsMap,
                    itemTagIdsMap = itemTagIdsMap,
                    allLedgerEntries = ledgerEntries,
                    displayCurrency = displayCurrency
                )
            }
        }
    }

    private data class CoreBudgetData(
        val budgets: List<BudgetEntity>,
        val transactions: List<TransactionEntity>,
        val categoryLimits: List<BudgetCategoryLimitEntity>,
        val accounts: List<com.reddy.vittify.data.database.entity.AccountBalanceEntity>
    )

    private data class ScopeBudgetData(
        val budgetTags: List<BudgetTagEntity>,
        val scopeCats: List<BudgetScopeCategoryEntity>,
        val tags: List<TagEntity>,
        val txTags: List<com.reddy.vittify.data.database.entity.TransactionTagEntity>,
        val itemTags: List<com.reddy.vittify.data.database.entity.TransactionItemTagEntity>
    )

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
        preserveOriginalCurrency: Boolean = false,
        transactionFilter: ((TransactionEntity) -> Boolean)? = null
    ): Flow<List<TransactionEntity>> {
        val startDate = budget.startDate
        val endDate = budget.endDate
        val targetCurrency = displayCurrency ?: budget.currency

        val metaFlow = combine(
            budgetDao.getAllBudgetTags(),
            budgetDao.getAllScopeCategories(),
            tagDao.getAllTags(),
            tagDao.getAllTransactionTags(),
            tagDao.getAllTransactionItemTags()
        ) { budgetTags, scopeCats, tags, txTags, itemTags ->
            ScopeBudgetData(budgetTags, scopeCats, tags, txTags, itemTags)
        }

        return combine(
            transactionDao.getTransactionsBetweenDates(startDate, endDate),
            accountBalanceDao.getAllLatestBalances(),
            metaFlow,
            personLedgerDao.getSettlementTransactionIds()
        ) { transactions, accounts, meta, settlementIdsList ->
            val settlementIds = settlementIdsList.toSet()
            val accountsMap = accounts.associateBy { it.id }
            val tagsById = meta.tags.associateBy { it.id }
            val bTagIds = meta.budgetTags.filter { it.budgetId == budget.id }.map { it.tagId }.toSet()
            val eventTagIds = bTagIds.filter { tagsById[it]?.type == TagType.TAG }.toSet()
            val personTagIds = bTagIds.filter { tagsById[it]?.type == TagType.PERSON }.toSet()
            val sCats = meta.scopeCats.filter { it.budgetId == budget.id }
            val filter = ScopeFilter(
                scopeMode = budget.scopeMode,
                categories = sCats,
                eventTagIds = eventTagIds,
                personTagIds = personTagIds
            )
            if (filter.isEmptyFiltered) return@combine emptyList()

            val txTagIdsMap = meta.txTags.groupBy { it.transactionId }.mapValues { (_, list) -> list.map { it.tagId }.toSet() }
            val itemTagIdsMap = meta.itemTags.groupBy { it.transactionItemId }.mapValues { (_, list) -> list.map { it.tagId }.toSet() }

            val prefs = p2pPreferences?.get()
            val myId = prefs?.getDeviceId() ?: ""
            val partnerId = prefs?.getPartnerUserId()
            val accountOwnerMap = accountsMap.mapValues { it.value.ownerId }
            val unambiguousLast4Owner = accountsMap.values
                .filter { it.accountLast4.isNotBlank() && it.ownerId.isNotBlank() }
                .groupBy { it.accountLast4 }
                .mapValues { (_, list) -> list.map { it.ownerId }.distinct() }
                .filter { (_, owners) -> owners.size == 1 }
                .mapValues { (_, owners) -> owners.first() }

            var filtered = transactions.filter { tx ->
                if (tx.isDeleted) return@filter false
                if (transactionFilter != null && !transactionFilter(tx)) return@filter false
                if (prefs != null) {
                    val txOwner = com.reddy.vittify.data.sync.model.resolveRecordOwnerId(
                        recordOwnerId = tx.ownerId,
                        accountId = tx.accountId ?: tx.fromAccountId,
                        accountLast4 = tx.fromAccount,
                        accountOwnerById = accountOwnerMap,
                        unambiguousLast4Owner = unambiguousLast4Owner,
                        fallbackOwnerId = myId
                    )
                    if (!matchesBudgetOwner(txOwner, budget.ownerId, myId, partnerId)) return@filter false
                }
                true
            }
            filtered = if (budget.budgetType == BudgetType.EXPENSE) {
                filtered.filter { tx ->
                    tx.transactionType == TransactionType.EXPENSE ||
                        (tx.transactionType == TransactionType.CREDIT && isCreditCardTransaction(tx, accountsMap))
                }
            } else {
                filtered.filter { it.transactionType == TransactionType.INCOME && it.id !in settlementIds }
            }

            if (budget.trackType == BudgetTrackType.ADDED_ONLY) {
                filtered = filtered.filter { it.smsBody.isNullOrBlank() }
            }
            if (budget.accountIds.isNotEmpty()) {
                filtered = filtered.filter { txn ->
                    matchesBudgetAccounts(txn, budget.accountIds, accountsMap)
                }
            }

            val itemsByTxId = if (filtered.isNotEmpty()) {
                transactionItemDao.getItemsForTransactions(filtered.map { it.id })
                    .groupBy { it.transactionId }
            } else {
                emptyMap()
            }

            val scoped = filtered.mapNotNull { txn ->
                val items = itemsByTxId[txn.id].orEmpty()
                val result = ScopeMatcher.evaluateTransaction(
                    transaction = txn,
                    items = items,
                    txTagIds = txTagIdsMap[txn.id].orEmpty(),
                    itemTagIds = itemTagIdsMap,
                    filter = filter
                )
                if (!result.matches) null
                else if (preserveOriginalCurrency) txn
                else if (!txn.currency.equals(targetCurrency, ignoreCase = true)) {
                    val amtToConvert = if (items.isNotEmpty()) result.matchedAmount else txn.amount
                    txn.copy(
                        amount = currencyConversionService.convertAmount(amtToConvert, txn.currency, targetCurrency),
                        currency = targetCurrency
                    )
                } else txn
            }
            scoped
        }
    }
}
