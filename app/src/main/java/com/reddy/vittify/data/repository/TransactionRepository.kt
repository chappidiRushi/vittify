package com.reddy.vittify.data.repository

import com.reddy.vittify.data.database.dao.RecentSubcategoryInfo
import com.reddy.vittify.data.database.dao.TransactionDao
import com.reddy.vittify.data.database.dao.TransactionItemDao
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionItemEntity
import com.reddy.vittify.data.database.entity.TransactionType
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min
import com.reddy.vittify.domain.model.BalanceCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

@Singleton
class TransactionRepository @Inject constructor(
    private val transactionDao: TransactionDao,
    private val transactionItemDao: TransactionItemDao,
    private val transactionBalanceService: dagger.Lazy<com.reddy.vittify.domain.service.TransactionBalanceService>,
    private val syncChangeTracker: dagger.Lazy<com.reddy.vittify.data.sync.SyncChangeTracker>? = null,
    private val p2pPreferences: dagger.Lazy<com.reddy.vittify.data.sync.P2pSyncPreferencesRepository>? = null,
    private val accountBalanceDao: dagger.Lazy<com.reddy.vittify.data.database.dao.AccountBalanceDao>? = null,
    private val currencyConversionService: dagger.Lazy<com.reddy.vittify.data.currency.CurrencyConversionService>? = null,
    private val personLedgerRepository: dagger.Lazy<PersonLedgerRepository>? = null
) {
    fun getAllTransactions(): Flow<List<TransactionEntity>> = transactionDao.getAllTransactions()
        .map { list -> list.filter { !it.transactionType.isBalanceMarker() } }

    fun getTransactionCount(): Flow<Int> = transactionDao.getTransactionCount()

    suspend fun getTransactionById(id: Long): TransactionEntity? =
            transactionDao.getTransactionById(id)

    suspend fun getTransactionsUpdatedBetween(
            updatedAfter: LocalDateTime,
            updatedBefore: LocalDateTime,
            currency: String
    ): List<TransactionEntity> =
            transactionDao.getTransactionsUpdatedBetween(updatedAfter, updatedBefore, currency)

    suspend fun getTransactionsBetweenDatesByCurrency(
            startDate: LocalDateTime,
            endDate: LocalDateTime,
            currency: String
    ): List<TransactionEntity> =
            transactionDao.getTransactionsBetweenDatesByCurrency(startDate, endDate, currency)

    fun getTransactionsBetweenDates(
            startDate: LocalDateTime,
            endDate: LocalDateTime
    ): Flow<List<TransactionEntity>> =
            transactionDao.getTransactionsBetweenDates(startDate, endDate)

    fun getTransactionsBetweenDates(
            startDate: LocalDate,
            endDate: LocalDate
    ): Flow<List<TransactionEntity>> =
            transactionDao.getTransactionsBetweenDates(
                    startDate.atStartOfDay(),
                    endDate.atTime(LocalTime.MAX)
            )

    /**
     * Gets transactions filtered at the database level for better performance. Combines date range,
     * currency, and transaction type filters to reduce memory usage.
     *
     * @param startDate Start of the date range (inclusive)
     * @param endDate End of the date range (inclusive)
     * @param currency Currency code to filter by (e.g., "INR", "USD")
     * @param transactionType Optional transaction type filter (null means all types)
     * @return Flow of filtered transactions
     */
    fun getTransactionsFiltered(
            startDate: LocalDate,
            endDate: LocalDate,
            currency: String,
            transactionType: TransactionType? = null
    ): Flow<List<TransactionEntity>> =
            transactionDao.getTransactionsFiltered(
                    startDate.atStartOfDay(),
                    endDate.atTime(LocalTime.MAX),
                    currency,
                    transactionType
            )

    fun getTransactionsByType(type: TransactionType): Flow<List<TransactionEntity>> =
            transactionDao.getTransactionsByType(type)

    fun getTransactionsByCategory(category: String): Flow<List<TransactionEntity>> =
            transactionDao.getTransactionsByCategory(category)

    fun searchTransactions(query: String): Flow<List<TransactionEntity>> =
            transactionDao.searchTransactions(query)

    fun getAllCurrencies(): Flow<List<String>> = transactionDao.getAllCurrencies()

    fun getCurrenciesForPeriod(
            startDate: LocalDateTime,
            endDate: LocalDateTime
    ): Flow<List<String>> = transactionDao.getCurrenciesForPeriod(startDate, endDate)

    fun getAllCategories(): Flow<List<String>> = transactionDao.getAllCategories()

    /**
     * Gets the top N categories by usage count (number of transactions). Useful for showing user's
     * most frequently used categories in notifications.
     *
     * @param limit Maximum number of categories to return (default: 3)
     * @return List of category names ordered by usage count (most used first)
     */
    suspend fun getTopCategoriesByUsage(limit: Int = 3): List<String> =
            transactionDao.getTopCategoriesByUsage(limit)

    fun getAllMerchants(): Flow<List<String>> = transactionDao.getAllMerchants()

    suspend fun getTotalAmountByTypeAndPeriod(
            type: TransactionType,
            startDate: LocalDateTime,
            endDate: LocalDateTime
    ): Double? = transactionDao.getTotalAmountByTypeAndPeriod(type, startDate, endDate)

    private fun isLocalOwner(ownerId: String): Boolean {
        val prefs = p2pPreferences?.get() ?: return ownerId.isBlank()
        return com.reddy.vittify.data.sync.model.isLocalOwnerRecord(
            ownerId = ownerId,
            myDeviceId = prefs.getDeviceId(),
            partnerDeviceId = prefs.getPartnerUserId()
        )
    }

    suspend fun insertTransaction(transaction: TransactionEntity): Long {
        val myDeviceId = p2pPreferences?.get()?.getDeviceId() ?: ""
        val owner = if (transaction.ownerId.isBlank()) {
            val accDao = accountBalanceDao?.get()
            val resolvedAcc = transaction.accountId?.let { accDao?.getBalanceById(it) }
                ?: transaction.fromAccount?.let { last4 ->
                    accDao?.getAllBalances()?.first()?.firstOrNull {
                        isLocalOwner(it.ownerId) && (it.accountLast4 == last4 || it.accountLast4.endsWith(last4))
                    } ?: accDao?.getAccountByLast4(last4)
                }
            val localAccOwner = resolvedAcc?.ownerId?.takeIf {
                it.isNotBlank() && isLocalOwner(it)
            }
            localAccOwner ?: myDeviceId
        } else transaction.ownerId
        val stamped = transaction.copy(ownerId = owner)
        val id = transactionDao.insertTransaction(stamped)
        val entity = if (stamped.id == 0L) stamped.copy(id = id) else stamped
        syncChangeTracker?.get()?.trackTransaction(entity, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_INSERT)
        return id
    }

    suspend fun insertTransactions(transactions: List<TransactionEntity>) {
        val myDeviceId = p2pPreferences?.get()?.getDeviceId() ?: ""
        val accDao = accountBalanceDao?.get()
        val allAccounts by lazy { mutableListOf<com.reddy.vittify.data.database.entity.AccountBalanceEntity>() }
        var accountsLoaded = false
        suspend fun findLocalAccByLast4(last4: String): com.reddy.vittify.data.database.entity.AccountBalanceEntity? {
            if (!accountsLoaded && accDao != null) {
                allAccounts.addAll(accDao.getAllBalances().first())
                accountsLoaded = true
            }
            return allAccounts.firstOrNull {
                isLocalOwner(it.ownerId) && (it.accountLast4 == last4 || it.accountLast4.endsWith(last4))
            } ?: accDao?.getAccountByLast4(last4)
        }
        val stampedList = transactions.map { tx ->
            if (tx.ownerId.isBlank()) {
                val resolvedAcc = tx.accountId?.let { accDao?.getBalanceById(it) }
                    ?: tx.fromAccount?.let { findLocalAccByLast4(it) }
                val localAccOwner = resolvedAcc?.ownerId?.takeIf {
                    it.isNotBlank() && isLocalOwner(it)
                }
                val owner = localAccOwner ?: myDeviceId
                tx.copy(ownerId = owner)
            } else tx
        }
        transactionDao.insertTransactions(stampedList)
        stampedList.forEach {
            syncChangeTracker?.get()?.trackTransaction(it, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_INSERT)
        }
    }

    suspend fun updateTransaction(transaction: TransactionEntity) {
        transactionDao.updateTransaction(transaction)
        syncChangeTracker?.get()?.trackTransaction(transaction, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE)
    }

    suspend fun deleteTransaction(transaction: TransactionEntity, hardDelete: Boolean = false) {
        val existing = transactionDao.getTransactionById(transaction.id) ?: return
        val now = LocalDateTime.now()
        if (hardDelete) {
            transactionDao.deleteTransaction(existing)
        } else {
            if (existing.isDeleted) return
            transactionDao.softDeleteTransaction(existing.id, now)
        }
        if (!existing.isDeleted) {
            val deletedEntity = existing.copy(isDeleted = true, updatedAt = now)
            triggerRecalculationForTransaction(deletedEntity)
            personLedgerRepository?.get()?.deleteEntriesForTransaction(existing.id)
            syncChangeTracker?.get()?.trackTransaction(deletedEntity, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_DELETE)
        } else if (hardDelete) {
            personLedgerRepository?.get()?.deleteEntriesForTransaction(existing.id)
        }
    }

    suspend fun deleteTransactionById(id: Long, hardDelete: Boolean = false) {
        val transaction = transactionDao.getTransactionById(id) ?: return
        val now = LocalDateTime.now()
        if (hardDelete) {
            transactionDao.deleteTransactionById(id)
        } else {
            if (transaction.isDeleted) return
            transactionDao.softDeleteTransaction(id, now)
        }
        if (!transaction.isDeleted) {
            val deletedEntity = transaction.copy(isDeleted = true, updatedAt = now)
            triggerRecalculationForTransaction(deletedEntity)
            personLedgerRepository?.get()?.deleteEntriesForTransaction(id)
            syncChangeTracker?.get()?.trackTransaction(deletedEntity, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_DELETE)
        } else if (hardDelete) {
            personLedgerRepository?.get()?.deleteEntriesForTransaction(id)
        }
    }

    suspend fun deleteAllTransactions() = transactionDao.deleteAllTransactions()

    suspend fun deleteAllLocalTransactions(): Int {
        val myId = p2pPreferences?.get()?.getDeviceId() ?: ""
        val partnerId = p2pPreferences?.get()?.getPartnerUserId().orEmpty()
        return transactionDao.deleteAllTransactionsForOwner(myId, partnerId)
    }

    suspend fun deleteSampleTransactions() = transactionDao.deleteSampleTransactions()

    // Helper method to check if local transaction exists by SMS body (isolated from partner rows)
    suspend fun getTransactionBySmsBody(smsBody: String): TransactionEntity? =
        transactionDao.getTransactionsBySmsBody(smsBody).firstOrNull { isLocalOwner(it.ownerId) }

    // Helper method to look up a transaction by its stable UUID
    suspend fun getTransactionByUuid(uuid: String): TransactionEntity? =
            transactionDao.getTransactionByUuid(uuid)

    suspend fun getTransactionsByReferenceAndAmount(
        reference: String,
        amount: BigDecimal,
        accountId: String?,
        startDate: LocalDateTime,
        endDate: LocalDateTime
    ): List<TransactionEntity> =
        transactionDao.getTransactionsByReferenceAndAmount(
            reference = reference,
            amount = amount,
            accountId = accountId,
            startDate = startDate,
            endDate = endDate
        ).filter { isLocalOwner(it.ownerId) }

    suspend fun undoDeleteTransaction(transaction: TransactionEntity) {
        val existing = transactionDao.getTransactionById(transaction.id) ?: return
        if (!existing.isDeleted) return
        val now = LocalDateTime.now()
        val restored = existing.copy(isDeleted = false, updatedAt = now)
        transactionDao.updateTransaction(restored)
        triggerRecalculationForTransaction(restored)
        syncChangeTracker?.get()?.trackTransaction(restored, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_INSERT)
    }

    suspend fun deleteTransactions(transactions: List<TransactionEntity>, hardDelete: Boolean = false) {
        val existingRows = transactions
            .mapNotNull { transactionDao.getTransactionById(it.id) }
            .distinctBy { it.id }
        val toMutate = if (hardDelete) existingRows else existingRows.filter { !it.isDeleted }
        if (toMutate.isEmpty()) return

        val now = LocalDateTime.now()
        val transactionIds = toMutate.map { it.id }
        if (hardDelete) {
            transactionDao.deleteTransactionsByIds(transactionIds)
        } else {
            transactionDao.softDeleteTransactions(transactionIds, now)
        }
        toMutate.filter { !it.isDeleted }.forEach {
            val deleted = it.copy(isDeleted = true, updatedAt = now)
            triggerRecalculationForTransaction(deleted)
            personLedgerRepository?.get()?.deleteEntriesForTransaction(it.id)
            syncChangeTracker?.get()?.trackTransaction(deleted, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_DELETE)
        }
    }

    /**
     * Duplicates an active transaction, clears stale anchor/sync metadata,
     * copies any split line items, and applies the balance effect to the affected account(s).
     */
    suspend fun duplicateTransaction(transaction: TransactionEntity): Long {
        if (transaction.transactionType.isBalanceMarker()) {
            return -1L
        }
        val myDeviceId = p2pPreferences?.get()?.getDeviceId() ?: ""
        val copyingPartnerRecord = !isLocalOwner(transaction.ownerId)
        val now = LocalDateTime.now()
        val duplicate = transaction.copy(
            id = 0,
            uuid = java.util.UUID.randomUUID().toString(),
            balanceAfter = null,
            isDeleted = false,
            ownerId = myDeviceId,
            accountId = if (copyingPartnerRecord) null else transaction.accountId,
            fromAccountId = if (copyingPartnerRecord) null else transaction.fromAccountId,
            toAccountId = if (copyingPartnerRecord) null else transaction.toAccountId,
            fromAccount = if (copyingPartnerRecord) null else transaction.fromAccount,
            toAccount = if (copyingPartnerRecord) null else transaction.toAccount,
            subscriptionId = if (copyingPartnerRecord) null else transaction.subscriptionId,
            isRecurring = if (copyingPartnerRecord) false else transaction.isRecurring,
            createdAt = now,
            updatedAt = now
        )
        val newId = insertTransaction(duplicate)
        if (newId != -1L) {
            val items = getItemsForTransactionSync(transaction.id)
            if (items.isNotEmpty()) {
                insertTransactionItems(items.map { it.copy(id = 0, transactionId = newId) })
                trackTransactionItemsSnapshot(newId)
            }
            transactionBalanceService.get().applyTransaction(
                transaction = duplicate.copy(id = newId),
                transactionId = newId
            )
        }
        return newId
    }

    suspend fun undoDeleteTransactions(transactions: List<TransactionEntity>) {
        val toRestore = transactions
            .mapNotNull { transactionDao.getTransactionById(it.id) }
            .distinctBy { it.id }
            .filter { it.isDeleted }
        if (toRestore.isEmpty()) return

        val now = LocalDateTime.now()
        toRestore.forEach { existing ->
            val restored = existing.copy(isDeleted = false, updatedAt = now)
            transactionDao.updateTransaction(restored)
            triggerRecalculationForTransaction(restored)
            syncChangeTracker?.get()?.trackTransaction(restored, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_INSERT)
        }
    }

    // Archived transactions operations
    fun getArchivedTransactions(): Flow<List<TransactionEntity>> =
        transactionDao.getArchivedTransactions()

    fun getArchivedTransactionsCount(): Flow<Int> =
        transactionDao.getArchivedTransactionsCount()

    suspend fun restoreArchivedTransaction(transaction: TransactionEntity) {
        undoDeleteTransaction(transaction)
    }

    suspend fun restoreArchivedTransactions(transactions: List<TransactionEntity>) {
        undoDeleteTransactions(transactions)
    }

    suspend fun permanentlyDeleteArchivedTransactions(transactions: List<TransactionEntity>) {
        val archivedIds = transactions
            .mapNotNull { transactionDao.getTransactionById(it.id) }
            .filter { it.isDeleted }
            .map { it.id }
        if (archivedIds.isNotEmpty()) {
            transactionDao.deleteTransactionsByIds(archivedIds)
        }
    }

    suspend fun permanentlyDeleteArchivedTransaction(transaction: TransactionEntity) {
        val existing = transactionDao.getTransactionById(transaction.id) ?: return
        if (existing.isDeleted) {
            transactionDao.deleteTransaction(existing)
        }
    }

    suspend fun permanentlyDeleteAllArchivedTransactions(): Int {
        val prefs = p2pPreferences?.get()
        return if (prefs == null || prefs.isPartnerAllowsDeleteData()) {
            transactionDao.deleteAllArchivedTransactions()
        } else {
            transactionDao.deleteAllArchivedTransactionsForOwner(
                myDeviceId = prefs.getDeviceId(),
                partnerDeviceId = prefs.getPartnerUserId().orEmpty()
            )
        }
    }

    suspend fun autoDeleteArchivedTransactions(days: Int): Int {
        val cutoffDate = LocalDateTime.now().minusDays(days.toLong())
        val prefs = p2pPreferences?.get() ?: return transactionDao.deleteArchivedTransactionsOlderThan(cutoffDate)
        return transactionDao.deleteArchivedTransactionsOlderThanForOwner(
            cutoffDate = cutoffDate,
            myDeviceId = prefs.getDeviceId(),
            partnerDeviceId = prefs.getPartnerUserId().orEmpty()
        )
    }

    private suspend fun triggerRecalculationForTransaction(transaction: TransactionEntity) {
        transactionBalanceService.get().recalculateAffectedAccounts(transaction)
    }

    suspend fun updateCategoryForMerchant(merchantName: String, newCategory: String) {
        val myId = p2pPreferences?.get()?.getDeviceId() ?: ""
        val partnerId = p2pPreferences?.get()?.getPartnerUserId().orEmpty()
        val now = LocalDateTime.now()
        val affected = transactionDao.getTransactionsByMerchantForOwner(merchantName, myId, partnerId)
        transactionDao.updateCategoryForMerchantForOwner(merchantName, newCategory, myId, partnerId, now)
        affected.forEach { tx ->
            syncChangeTracker?.get()?.trackTransaction(
                tx.copy(category = newCategory, updatedAt = now),
                com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE
            )
        }
    }

    suspend fun updateCategoryAndSubcategoryForMerchantContains(merchantName: String, newCategory: String, newSubcategory: String?) {
        val myId = p2pPreferences?.get()?.getDeviceId() ?: ""
        val partnerId = p2pPreferences?.get()?.getPartnerUserId().orEmpty()
        val now = LocalDateTime.now()
        val affected = transactionDao.getTransactionsByMerchantContainsForOwner(merchantName, myId, partnerId)
        transactionDao.updateCategoryAndSubcategoryForMerchantContainsForOwner(merchantName, newCategory, newSubcategory, myId, partnerId, now)
        affected.forEach { tx ->
            syncChangeTracker?.get()?.trackTransaction(
                tx.copy(category = newCategory, subcategory = newSubcategory, updatedAt = now),
                com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE
            )
        }
    }

    // Transaction Items
    fun getItemsForTransaction(transactionId: Long): Flow<List<TransactionItemEntity>> =
        transactionItemDao.getItemsForTransaction(transactionId)

    suspend fun getItemsForTransactionSync(transactionId: Long): List<TransactionItemEntity> =
        transactionItemDao.getItemsForTransactionSync(transactionId)

    suspend fun getItemsForTransactions(transactionIds: List<Long>): List<TransactionItemEntity> {
        if (transactionIds.isEmpty()) return emptyList()
        if (transactionIds.size <= 500) return transactionItemDao.getItemsForTransactions(transactionIds)
        return transactionIds.chunked(500).flatMap { chunk ->
            transactionItemDao.getItemsForTransactions(chunk)
        }
    }

    suspend fun getSplitTransactionIds(transactionIds: List<Long>): List<Long> {
        if (transactionIds.isEmpty()) return emptyList()
        if (transactionIds.size <= 500) return transactionItemDao.getSplitTransactionIds(transactionIds)
        return transactionIds.chunked(500).flatMap { chunk ->
            transactionItemDao.getSplitTransactionIds(chunk)
        }
    }

    suspend fun insertTransactionItem(item: TransactionItemEntity) =
        transactionItemDao.insertItem(item)

    suspend fun insertTransactionItems(items: List<TransactionItemEntity>) =
        transactionItemDao.insertItems(items)

    suspend fun updateTransactionItem(item: TransactionItemEntity) =
        transactionItemDao.updateItem(item)

    suspend fun deleteTransactionItem(item: TransactionItemEntity) =
        transactionItemDao.deleteItem(item)

    suspend fun deleteItemsForTransaction(transactionId: Long) =
        transactionItemDao.deleteItemsForTransaction(transactionId)

    suspend fun trackTransactionItemsSnapshot(transactionId: Long) {
        val tracker = syncChangeTracker?.get() ?: return
        val tx = transactionDao.getTransactionById(transactionId) ?: return
        if (tx.uuid.isBlank()) return
        val items = transactionItemDao.getItemsForTransactionSync(transactionId).sortedBy { it.id }
        tracker.trackTransactionItems(
            com.reddy.vittify.data.sync.model.TransactionItemsSyncPayload(
                transactionUuid = tx.uuid,
                items = items.map {
                    com.reddy.vittify.data.sync.model.TransactionItemSyncItem(
                        name = it.name,
                        amount = it.amount,
                        category = it.category,
                        subcategory = it.subcategory
                    )
                }
            )
        )
    }

    suspend fun getOtherTransactionCountForMerchant(merchantName: String, excludeId: Long): Int {
        return transactionDao.getTransactionCountForMerchant(merchantName, excludeId)
    }

    /** Returns non-deleted transactions whose merchant name contains the given keyword, excluding one id. */
    suspend fun getTransactionsByMerchantContains(
        merchantName: String,
        excludeId: Long
    ): List<TransactionEntity> {
        return transactionDao.getTransactionsByMerchantContains(merchantName, excludeId)
    }

    suspend fun searchTransactionsList(searchQuery: String): List<TransactionEntity> {
        return transactionDao.searchTransactionsList(searchQuery)
    }

    suspend fun searchTransactionsForGlobal(query: String, limit: Int = 20): List<TransactionEntity> {
        return transactionDao.searchTransactionsForGlobal(query, limit)
    }

    // Additional methods for Home screen
    data class MonthlyBreakdown(
            val total: BigDecimal,
            val income: BigDecimal,
            val expenses: BigDecimal
    )

    fun getCurrentMonthBreakdown(): Flow<MonthlyBreakdown> {
        val now = LocalDate.now()
        val startDate = now.withDayOfMonth(1).atStartOfDay()
        val endDate = now.atTime(LocalTime.MAX)

        return transactionDao.getTransactionsBetweenDates(startDate, endDate).map { transactions ->
            val income =
                    transactions.filter { it.transactionType == TransactionType.INCOME }.fold(
                                    BigDecimal.ZERO
                            ) { acc, transaction -> acc + transaction.amount }
            val expenses =
                    transactions.filter { it.transactionType == TransactionType.EXPENSE }.fold(
                                    BigDecimal.ZERO
                            ) { acc, transaction -> acc + transaction.amount }
            MonthlyBreakdown(total = income - expenses, income = income, expenses = expenses)
        }
    }

    fun getCurrentMonthTotal(): Flow<BigDecimal> {
        return getCurrentMonthBreakdown().map { it.total }
    }

    fun getLastMonthBreakdown(): Flow<MonthlyBreakdown> {
        val now = LocalDate.now()
        val dayOfMonth = now.dayOfMonth
        val lastMonth = now.minusMonths(1)

        // Compare same period: if today is 10th, compare 1st-10th of last month
        val startDate = lastMonth.withDayOfMonth(1).atStartOfDay()
        val lastMonthMaxDay = min(dayOfMonth, lastMonth.lengthOfMonth())
        val endDate = lastMonth.withDayOfMonth(lastMonthMaxDay).atTime(LocalTime.MAX)

        return transactionDao.getTransactionsBetweenDates(startDate, endDate).map { transactions ->
            val income =
                    transactions.filter { it.transactionType == TransactionType.INCOME }.fold(
                                    BigDecimal.ZERO
                            ) { acc, transaction -> acc + transaction.amount }
            val expenses =
                    transactions.filter { it.transactionType == TransactionType.EXPENSE }.fold(
                                    BigDecimal.ZERO
                            ) { acc, transaction -> acc + transaction.amount }
            MonthlyBreakdown(total = income - expenses, income = income, expenses = expenses)
        }
    }

    fun getLastMonthTotal(): Flow<BigDecimal> {
        return getLastMonthBreakdown().map { it.total }
    }

    private suspend fun computeBreakdownByCurrency(
        transactions: List<TransactionEntity>,
        filter: ((TransactionEntity) -> Boolean)?
    ): Map<String, MonthlyBreakdown> {
        val allBalances = accountBalanceDao?.get()?.getAllBalances()?.first() ?: emptyList()
        val accountsById = allBalances.associateBy { it.id }
        val prefs = p2pPreferences?.get()
        val myId = prefs?.getDeviceId() ?: ""
        val partnerId = prefs?.getPartnerUserId()
        val effectiveList = if (filter != null) transactions.filter(filter) else transactions
        return effectiveList.groupBy { it.currency }.mapValues { (_, currencyTransactions) ->
            var income = BigDecimal.ZERO
            var expenses = BigDecimal.ZERO
            for (transaction in currencyTransactions) {
                when (transaction.transactionType) {
                    TransactionType.INCOME -> income += transaction.amount
                    TransactionType.EXPENSE, TransactionType.INVESTMENT -> expenses += transaction.amount
                    TransactionType.CREDIT -> {
                        val explicitId = transaction.accountId?.ifBlank { null } ?: transaction.fromAccountId?.ifBlank { null }
                        val isCc = if (explicitId != null) {
                            accountsById[explicitId]?.isCreditCard == true
                        } else {
                            val last4 = transaction.fromAccount?.trim()?.takeIf { it.isNotEmpty() }
                            if (last4 != null) {
                                val matching = allBalances.filter { acc ->
                                    acc.accountLast4.equals(last4, ignoreCase = true) &&
                                        (prefs == null ||
                                            com.reddy.vittify.data.sync.model.isLocalOwnerRecord(acc.ownerId, myId, partnerId) ==
                                            com.reddy.vittify.data.sync.model.isLocalOwnerRecord(transaction.ownerId.ifBlank { myId }, myId, partnerId))
                                }
                                matching.isNotEmpty() && matching.all { it.isCreditCard }
                            } else false
                        }
                        if (isCc) {
                            expenses += transaction.amount
                        } else {
                            income += transaction.amount
                        }
                    }
                    else -> Unit
                }
            }
            MonthlyBreakdown(total = income - expenses, income = income, expenses = expenses)
        }
    }

    // Currency-grouped breakdown methods
    fun getCurrentMonthBreakdownByCurrency(filter: ((TransactionEntity) -> Boolean)? = null): Flow<Map<String, MonthlyBreakdown>> {
        val now = LocalDate.now()
        val startDate = now.withDayOfMonth(1).atStartOfDay()
        val endDate = now.atTime(LocalTime.MAX)

        return transactionDao.getTransactionsBetweenDates(startDate, endDate).map { transactions ->
            computeBreakdownByCurrency(transactions, filter)
        }
    }

    fun getLastMonthBreakdownByCurrency(filter: ((TransactionEntity) -> Boolean)? = null): Flow<Map<String, MonthlyBreakdown>> {
        val now = LocalDate.now()
        val dayOfMonth = now.dayOfMonth
        val lastMonth = now.minusMonths(1)

        // Compare same period: if today is 10th, compare 1st-10th of last month
        val startDate = lastMonth.withDayOfMonth(1).atStartOfDay()
        val lastMonthMaxDay = min(dayOfMonth, lastMonth.lengthOfMonth())
        val endDate = lastMonth.withDayOfMonth(lastMonthMaxDay).atTime(LocalTime.MAX)

        return transactionDao.getTransactionsBetweenDates(startDate, endDate).map { transactions ->
            computeBreakdownByCurrency(transactions, filter)
        }
    }

    fun getCurrentYearBreakdownByCurrency(filter: ((TransactionEntity) -> Boolean)? = null): Flow<Map<String, MonthlyBreakdown>> {
        val now = LocalDate.now()
        val startDate = now.withDayOfYear(1).atStartOfDay()
        val endDate = now.atTime(LocalTime.MAX)

        return transactionDao.getTransactionsBetweenDates(startDate, endDate).map { transactions ->
            computeBreakdownByCurrency(transactions, filter)
        }
    }

    fun getRecentTransactions(limit: Int = 5, filter: ((TransactionEntity) -> Boolean)? = null): Flow<List<TransactionEntity>> {
        return transactionDao.getAllTransactions().map { transactions ->
            val effectiveList = if (filter != null) transactions.filter(filter) else transactions
            effectiveList
                .filter { !it.transactionType.isBalanceMarker() }
                .sortedByDescending { it.dateTime }
                .take(limit)
        }
    }

    fun getTransactionsByAccountId(
            accountId: String,
            accountLast4: String
    ): Flow<List<TransactionEntity>> {
        return transactionDao.getTransactionsByAccountId(accountId, accountLast4)
    }

    fun getTransactionsByAccount(
            bankName: String,
            accountLast4: String
    ): Flow<List<TransactionEntity>> {
        return transactionDao.getTransactionsByAccount(bankName, accountLast4)
    }

    /**
     * Unified method to fetch all transactions related to an account:
     * Combines query by account unique ID and query by bank name + last-4 (including transfers),
     * deduplicates them, and filters out deleted records and balance update markers.
     */
    suspend fun getTransactionsForAccount(
        accountId: String?,
        bankName: String,
        accountLast4: String
    ): List<TransactionEntity> {
        val byId = if (!accountId.isNullOrBlank()) {
            transactionDao.getTransactionsByAccountId(accountId, accountLast4).first()
        } else emptyList()
        val byAcc = transactionDao.getTransactionsByAccount(bankName, accountLast4).first()
        return (byId + byAcc)
            .distinctBy { it.id }
            .filter { !it.isDeleted && it.transactionType != TransactionType.BALANCE_UPDATE }
    }

    fun getTransactionsByAccountIdAndDateRange(
            accountId: String,
            accountLast4: String,
            startDate: LocalDateTime,
            endDate: LocalDateTime
    ): Flow<List<TransactionEntity>> {
        return transactionDao.getTransactionsByAccountIdAndDateRange(
                accountId,
                accountLast4,
                startDate,
                endDate
        )
    }

    fun getTransactionsByAccountAndDateRange(
            bankName: String,
            accountLast4: String,
            startDate: LocalDateTime,
            endDate: LocalDateTime
    ): Flow<List<TransactionEntity>> {
        return transactionDao.getTransactionsByAccountAndDateRange(
                bankName,
                accountLast4,
                startDate,
                endDate
        )
    }

    // Methods for batch rule application
    suspend fun getAllTransactionsList(): List<TransactionEntity> {
        // Get all non-deleted transactions as a list (not Flow) for batch processing
        // Use a large date range to get all transactions
        val startDate = LocalDateTime.of(2000, 1, 1, 0, 0)
        val endDate = LocalDateTime.now().plusYears(10)
        return transactionDao.getTransactionsBetweenDatesList(startDate, endDate)
    }

    suspend fun getUncategorizedTransactions(): List<TransactionEntity> {
        // Get all transactions without a category or with "Others" category
        return getAllTransactionsList().filter { transaction ->
            transaction.category.isNullOrBlank() || transaction.category == "Others"
        }
    }

    suspend fun updateAccountIdForTransactions(
            oldAccountId: String,
            newAccountId: String
    ) {
        val affected = transactionDao.getAllTransactionsIncludingDeleted().first().filter {
            it.accountId == oldAccountId || it.fromAccountId == oldAccountId || it.toAccountId == oldAccountId
        }
        transactionDao.updateAccountIdForTransactions(
                oldAccountId,
                newAccountId
        )
        val now = LocalDateTime.now()
        affected.forEach { tx ->
            val updated = tx.copy(
                accountId = if (tx.accountId == oldAccountId) newAccountId else tx.accountId,
                fromAccountId = if (tx.fromAccountId == oldAccountId) newAccountId else tx.fromAccountId,
                toAccountId = if (tx.toAccountId == oldAccountId) newAccountId else tx.toAccountId,
                updatedAt = now
            )
            syncChangeTracker?.get()?.trackTransaction(updated, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE)
        }
    }

    suspend fun updateTransactionsCategory(oldCategory: String, newCategory: String, newSubcategory: String?) {
        val affected = transactionDao.getAllTransactionsIncludingDeleted().first().filter {
            it.category == oldCategory && isLocalOwner(it.ownerId)
        }
        val now = LocalDateTime.now()
        affected.forEach { tx ->
            val updated = tx.copy(
                category = newCategory,
                subcategory = newSubcategory,
                updatedAt = now
            )
            transactionDao.updateTransaction(updated)
            syncChangeTracker?.get()?.trackTransaction(
                updated,
                com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE
            )
        }
    }

    suspend fun getTransactionCountByCategory(category: String): Int {
        return transactionDao.getAllTransactionsIncludingDeleted().first()
            .count { !it.isDeleted && it.category == category && isLocalOwner(it.ownerId) }
    }

    suspend fun findPotentialDuplicates(
        amount: BigDecimal,
        startDate: LocalDateTime,
        endDate: LocalDateTime
    ): List<TransactionEntity> {
        return transactionDao.findPotentialDuplicates(startDate, endDate)
            .filter { it.amount.compareTo(amount) == 0 && isLocalOwner(it.ownerId) }
    }

    suspend fun getTransactionsInDateWindow(
        startDate: LocalDateTime,
        endDate: LocalDateTime
    ): List<TransactionEntity> {
        return transactionDao.findPotentialDuplicates(startDate, endDate)
            .filter { isLocalOwner(it.ownerId) }
    }

    suspend fun findLatestSubscriptionIdByMerchant(merchantName: String): Long? {
        if (merchantName.isBlank()) return null
        val trimmed = merchantName.trim()
        val prefs = p2pPreferences?.get() ?: return transactionDao.findLatestSubscriptionIdByMerchant(trimmed)
        return transactionDao.getTransactionsByMerchantForOwner(
            merchantName = trimmed,
            myDeviceId = prefs.getDeviceId(),
            partnerDeviceId = prefs.getPartnerUserId().orEmpty()
        )
            .filter { !it.isDeleted && it.subscriptionId != null }
            .maxByOrNull { it.dateTime }
            ?.subscriptionId
            ?: transactionDao.findLatestSubscriptionIdByMerchant(trimmed)
    }

    fun getRecentlyUsedSubcategories(limit: Int = 10): Flow<List<RecentSubcategoryInfo>> =
        transactionDao.getRecentlyUsedSubcategories(limit)

    suspend fun unlinkTransactionsByIds(transactionIds: List<Long>): Int {
        val count = transactionDao.unlinkTransactionsByIds(transactionIds)
        val now = LocalDateTime.now()
        transactionIds.forEach { id ->
            transactionDao.getTransactionById(id)?.let { updated ->
                syncChangeTracker?.get()?.trackTransaction(
                    updated.copy(updatedAt = now),
                    com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE
                )
            }
        }
        return count
    }

    suspend fun clearAccountLinksForIds(transactionIds: List<Long>): Int {
        val count = transactionDao.clearAccountLinksForIds(transactionIds)
        val now = LocalDateTime.now()
        transactionIds.forEach { id ->
            transactionDao.getTransactionById(id)?.let { updated ->
                syncChangeTracker?.get()?.trackTransaction(
                    updated.copy(updatedAt = now),
                    com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE
                )
            }
        }
        return count
    }

    suspend fun unlinkTransactionsForAccount(accountId: String): Int {
        val affected = transactionDao.getAllTransactionsIncludingDeleted().first().filter {
            it.accountId == accountId || it.fromAccountId == accountId || it.toAccountId == accountId
        }
        val count = transactionDao.unlinkTransactionsForAccount(accountId)
        val now = LocalDateTime.now()
        affected.forEach { tx ->
            val updated = tx.copy(
                accountId = null,
                fromAccountId = null,
                toAccountId = null,
                updatedAt = now
            )
            syncChangeTracker?.get()?.trackTransaction(updated, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE)
        }
        return count
    }

    suspend fun updateMerchantName(transactionId: Long, merchantName: String): Int {
        val now = LocalDateTime.now()
        val count = transactionDao.updateMerchantName(transactionId, merchantName, now)
        transactionDao.getTransactionById(transactionId)?.let { updated ->
            syncChangeTracker?.get()?.trackTransaction(updated, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE)
        }
        return count
    }

    suspend fun markDuplicateDismissed(transactionId: Long, isDismissed: Boolean = true): Int {
        val now = LocalDateTime.now()
        val count = transactionDao.updateDuplicateDismissed(transactionId, isDismissed, now)
        transactionDao.getTransactionById(transactionId)?.let { updated ->
            syncChangeTracker?.get()?.trackTransaction(updated, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE)
        }
        return count
    }

    suspend fun markDuplicatesDismissed(transactionIds: List<Long>, isDismissed: Boolean = true): Int {
        val now = LocalDateTime.now()
        val count = transactionDao.updateDuplicatesDismissed(transactionIds, isDismissed, now)
        transactionIds.forEach { id ->
            transactionDao.getTransactionById(id)?.let { updated ->
                syncChangeTracker?.get()?.trackTransaction(updated, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE)
            }
        }
        return count
    }

    /**
     * Handles transaction cleanup when an account is deleted:
     * 1. Transfers FROM this deleted account TO a surviving account are converted to INCOME on the surviving account.
     * 2. Transfers FROM a surviving account TO this deleted account are converted to EXPENSE on the surviving account.
     * 3. All other transactions (ordinary expenses, incomes, or transfers within this deleted account) are deleted.
     */
    suspend fun handleAccountDeletion(
        bankName: String,
        accountLast4: String,
        accountIds: List<String>
    ) {
        val deletedIdSet = accountIds.filter { it.isNotBlank() }.toSet()
        val allBalances = accountBalanceDao?.get()?.getAllBalances()?.first() ?: emptyList()
        val deletedOwnerIds = allBalances.filter { it.id in deletedIdSet }.map { it.ownerId }.toSet()
        val myId = p2pPreferences?.get()?.getDeviceId() ?: ""
        val partnerId = p2pPreferences?.get()?.getPartnerUserId()
        fun matchesDeletedOwner(ownerId: String): Boolean {
            if (deletedOwnerIds.isEmpty()) {
                return com.reddy.vittify.data.sync.model.isLocalOwnerRecord(ownerId, myId, partnerId)
            }
            return ownerId in deletedOwnerIds ||
                (deletedOwnerIds.any { com.reddy.vittify.data.sync.model.isLocalOwnerRecord(it, myId, partnerId) } &&
                    com.reddy.vittify.data.sync.model.isLocalOwnerRecord(ownerId, myId, partnerId))
        }

        val allSurvivingAccounts = allBalances.filter { it.id !in deletedIdSet && matchesDeletedOwner(it.ownerId) }
        val survivingById = allSurvivingAccounts.associateBy { it.id }
        val survivingByLast4 = allSurvivingAccounts.associateBy { it.accountLast4.trim().lowercase() }

        // Fetch all active transactions
        val allTxns = transactionDao.getAllTransactionsIncludingDeleted().first().filter { !it.isDeleted }

        // Find transactions related to the deleted account.
        // When explicit account IDs are present, match strictly by ID so surviving accounts
        // sharing the same accountLast4 are never corrupted.
        fun isSourceDeletedAccount(tx: TransactionEntity): Boolean {
            if (!tx.fromAccountId.isNullOrBlank()) return tx.fromAccountId in deletedIdSet
            if (!tx.accountId.isNullOrBlank()) return tx.accountId in deletedIdSet
            return matchesDeletedOwner(tx.ownerId) && isAccountMatch(accountLast4, tx.fromAccount)
        }

        fun isDestDeletedAccount(tx: TransactionEntity): Boolean {
            if (!tx.toAccountId.isNullOrBlank()) return tx.toAccountId in deletedIdSet
            return matchesDeletedOwner(tx.ownerId) && isAccountMatch(accountLast4, tx.toAccount)
        }

        val relatedTxns = allTxns.filter { tx ->
            if (tx.transactionType == TransactionType.TRANSFER) {
                isSourceDeletedAccount(tx) || isDestDeletedAccount(tx) ||
                    (!tx.accountId.isNullOrBlank() && tx.accountId in deletedIdSet)
            } else {
                if (!tx.accountId.isNullOrBlank() || !tx.fromAccountId.isNullOrBlank()) {
                    (tx.accountId != null && tx.accountId in deletedIdSet) ||
                        (tx.fromAccountId != null && tx.fromAccountId in deletedIdSet)
                } else {
                    matchesDeletedOwner(tx.ownerId) && isAccountMatch(accountLast4, tx.fromAccount)
                }
            }
        }

        val toDelete = mutableListOf<TransactionEntity>()

        for (tx in relatedTxns) {
            if (tx.transactionType == TransactionType.TRANSFER) {
                val isSourceDeleted = isSourceDeletedAccount(tx)
                val isDestDeleted = isDestDeletedAccount(tx)

                when {
                    isSourceDeleted && !isDestDeleted -> {
                        // Transfer from deleted Account A -> surviving Account B
                        // Converted to INCOME on Account B
                        val targetAcc = tx.toAccountId?.let { survivingById[it] }
                            ?: tx.toAccount?.let { survivingByLast4[it.trim().lowercase()] }

                        val (resolvedAmount, resolvedCurrency) = when {
                            tx.targetAmount != null -> tx.targetAmount to (targetAcc?.currency ?: tx.currency)
                            targetAcc != null && !tx.currency.equals(targetAcc.currency, ignoreCase = true) -> {
                                val converted = currencyConversionService?.get()?.convertAmountOrNull(
                                    amount = tx.amount,
                                    fromCurrency = tx.currency,
                                    toCurrency = targetAcc.currency,
                                    date = tx.dateTime.toLocalDate()
                                )
                                if (converted != null) converted to targetAcc.currency else tx.amount to tx.currency
                            }
                            else -> tx.amount to (targetAcc?.currency ?: tx.currency)
                        }

                        val note = "Transferred from deleted account ($bankName ••• $accountLast4)"
                        val newDesc = if (tx.description.isNullOrBlank()) note else "${tx.description} • $note"
                        val converted = tx.copy(
                            transactionType = TransactionType.INCOME,
                            accountId = targetAcc?.id ?: tx.toAccountId,
                            fromAccount = null,
                            fromAccountId = null,
                            toAccount = null,
                            toAccountId = null,
                            targetAmount = null,
                            balanceAfter = null,
                            amount = resolvedAmount,
                            currency = resolvedCurrency,
                            description = newDesc,
                            category = if (tx.category.isBlank() || tx.category.equals("Transfer", ignoreCase = true) || tx.category.equals("Self Transfer", ignoreCase = true)) "Income" else tx.category,
                            ownerId = targetAcc?.ownerId?.takeIf { it.isNotBlank() } ?: tx.ownerId,
                            updatedAt = LocalDateTime.now()
                        )
                        updateTransaction(converted)
                    }
                    !isSourceDeleted && isDestDeleted -> {
                        // Transfer from surviving Account B -> deleted Account A
                        // Converted to EXPENSE on Account B
                        val sourceAcc = tx.fromAccountId?.let { survivingById[it] }
                            ?: tx.fromAccount?.let { survivingByLast4[it.trim().lowercase()] }

                        val (resolvedAmount, resolvedCurrency) = if (
                            sourceAcc != null && !tx.currency.equals(sourceAcc.currency, ignoreCase = true)
                        ) {
                            val converted = currencyConversionService?.get()?.convertAmountOrNull(
                                amount = tx.amount,
                                fromCurrency = tx.currency,
                                toCurrency = sourceAcc.currency,
                                date = tx.dateTime.toLocalDate()
                            )
                            if (converted != null) converted to sourceAcc.currency else tx.amount to tx.currency
                        } else {
                            tx.amount to (sourceAcc?.currency ?: tx.currency)
                        }

                        val note = "Transferred to deleted account ($bankName ••• $accountLast4)"
                        val newDesc = if (tx.description.isNullOrBlank()) note else "${tx.description} • $note"
                        val converted = tx.copy(
                            transactionType = TransactionType.EXPENSE,
                            accountId = sourceAcc?.id ?: tx.fromAccountId,
                            fromAccount = null,
                            fromAccountId = null,
                            toAccount = null,
                            toAccountId = null,
                            targetAmount = null,
                            balanceAfter = null,
                            amount = resolvedAmount,
                            currency = resolvedCurrency,
                            description = newDesc,
                            category = if (tx.category.isBlank() || tx.category.equals("Transfer", ignoreCase = true) || tx.category.equals("Self Transfer", ignoreCase = true)) "Miscellaneous" else tx.category,
                            ownerId = sourceAcc?.ownerId?.takeIf { it.isNotBlank() } ?: tx.ownerId,
                            updatedAt = LocalDateTime.now()
                        )
                        updateTransaction(converted)
                    }
                    else -> {
                        // Both source and destination belong to deleted account (self-transfer)
                        toDelete.add(tx)
                    }
                }
            } else {
                // Ordinary non-transfer transaction belonging to deleted account
                toDelete.add(tx)
            }
        }

        if (toDelete.isNotEmpty()) {
            deleteTransactions(toDelete, hardDelete = false)
            clearAccountLinksForIds(toDelete.map { it.id })
        }
    }

    private fun isAccountMatch(accountLast4: String, candidate: String?): Boolean {
        if (candidate == null) return false
        val clean = candidate.trim()
        val acct = accountLast4.trim()
        if (clean.isEmpty() || acct.isEmpty()) return false
        if (clean.equals(acct, ignoreCase = true)) return true
        if (clean.endsWith(acct, ignoreCase = true) || acct.endsWith(clean, ignoreCase = true)) return true
        val digits1 = clean.filter { it.isDigit() }
        val digits2 = acct.filter { it.isDigit() }
        if (digits1.isNotEmpty() && digits2.isNotEmpty()) {
            if (digits1.endsWith(digits2) || digits2.endsWith(digits1)) return true
        }
        return false
    }
}
