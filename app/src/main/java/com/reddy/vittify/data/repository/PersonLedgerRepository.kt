package com.reddy.vittify.data.repository

import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.data.database.dao.PersonLedgerDao
import com.reddy.vittify.data.database.dao.TagDao
import com.reddy.vittify.data.database.dao.TransactionDao
import com.reddy.vittify.data.database.dao.TransactionItemDao
import com.reddy.vittify.data.database.entity.LedgerDirection
import com.reddy.vittify.data.database.entity.PersonLedgerEntryEntity
import com.reddy.vittify.data.database.entity.TagEntity
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.SyncChangeTracker
import com.reddy.vittify.data.sync.model.PersonLedgerEntrySyncPayload
import com.reddy.vittify.data.sync.model.SyncChangeEntity
import com.reddy.vittify.data.sync.model.TagNaturalKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class PersonBalanceSummary(
    val person: TagEntity,
    val theyOweYou: BigDecimal,
    val youOweThem: BigDecimal,
    val netBalance: BigDecimal,
    val currency: String,
    val entryCount: Int
) {
    val isSettled: Boolean get() = netBalance.compareTo(BigDecimal.ZERO) == 0
}

@Singleton
class PersonLedgerRepository @Inject constructor(
    private val personLedgerDao: PersonLedgerDao,
    private val tagDao: TagDao,
    private val transactionDao: TransactionDao,
    private val transactionItemDao: TransactionItemDao,
    private val currencyConversionService: CurrencyConversionService,
    private val p2pPreferences: dagger.Lazy<P2pSyncPreferencesRepository>? = null,
    private val syncChangeTracker: dagger.Lazy<SyncChangeTracker>? = null
) {

    fun getAllEntries(): Flow<List<PersonLedgerEntryEntity>> = personLedgerDao.getAllEntries()

    suspend fun getAllEntriesSync(): List<PersonLedgerEntryEntity> = personLedgerDao.getAllEntriesSync()

    fun getEntriesForPerson(personTagId: Long): Flow<List<PersonLedgerEntryEntity>> =
        personLedgerDao.getEntriesForPerson(personTagId)

    fun getEntriesForTransaction(transactionId: Long): Flow<List<PersonLedgerEntryEntity>> =
        personLedgerDao.getEntriesForTransaction(transactionId)

    suspend fun getEntriesForTransactionSync(transactionId: Long): List<PersonLedgerEntryEntity> =
        personLedgerDao.getEntriesForTransactionSync(transactionId)

    fun getSettlementTransactionIds(): Flow<List<Long>> =
        personLedgerDao.getSettlementTransactionIds()

    suspend fun getSettlementTransactionIdsSync(): List<Long> =
        personLedgerDao.getSettlementTransactionIdsSync()

    suspend fun addEntry(
        personTagId: Long,
        direction: LedgerDirection,
        amount: BigDecimal,
        currency: String = "INR",
        transactionId: Long? = null,
        transactionItemId: Long? = null,
        settledEntryId: Long? = null,
        note: String? = null,
        dateTime: LocalDateTime = LocalDateTime.now()
    ): Long {
        require(amount > BigDecimal.ZERO) { "Ledger amount must be positive" }
        val ownerId = p2pPreferences?.get()?.getDeviceId() ?: ""
        val now = LocalDateTime.now()
        val entry = PersonLedgerEntryEntity(
            uuid = UUID.randomUUID().toString(),
            personTagId = personTagId,
            transactionId = transactionId,
            transactionItemId = transactionItemId,
            direction = direction,
            amount = amount.abs(),
            currency = currency,
            settledEntryId = settledEntryId,
            note = note?.trim()?.takeIf { it.isNotEmpty() },
            dateTime = dateTime,
            ownerId = ownerId,
            createdAt = now,
            updatedAt = now
        )
        val id = personLedgerDao.insertEntry(entry)
        trackEntry(entry.copy(id = id), SyncChangeEntity.OP_INSERT)
        return id
    }

    suspend fun updateEntry(entry: PersonLedgerEntryEntity) {
        val updated = entry.copy(amount = entry.amount.abs(), updatedAt = LocalDateTime.now())
        personLedgerDao.updateEntry(updated)
        trackEntry(updated, SyncChangeEntity.OP_UPDATE)
    }

    suspend fun deleteEntry(entryId: Long) {
        val existing = personLedgerDao.getEntryById(entryId) ?: return
        personLedgerDao.deleteEntryById(entryId)
        trackEntry(existing, SyncChangeEntity.OP_DELETE)
    }

    suspend fun replaceDebtEntriesForTransaction(
        transactionId: Long,
        entries: List<PersonLedgerEntryEntity>
    ) {
        val existing = personLedgerDao.getEntriesForTransactionSync(transactionId)
            .filter { it.direction == LedgerDirection.LENT || it.direction == LedgerDirection.BORROWED }
        existing.forEach { old ->
            personLedgerDao.deleteEntryById(old.id)
            trackEntry(old, SyncChangeEntity.OP_DELETE)
        }
        val ownerId = p2pPreferences?.get()?.getDeviceId() ?: ""
        val now = LocalDateTime.now()
        entries.filter { it.amount > BigDecimal.ZERO }.forEach { entry ->
            val clean = entry.copy(
                id = 0,
                uuid = entry.uuid.ifBlank { UUID.randomUUID().toString() },
                transactionId = transactionId,
                amount = entry.amount.abs(),
                ownerId = entry.ownerId.ifBlank { ownerId },
                createdAt = now,
                updatedAt = now
            )
            val id = personLedgerDao.insertEntry(clean)
            trackEntry(clean.copy(id = id), SyncChangeEntity.OP_INSERT)
        }
    }

    suspend fun deleteEntriesForTransaction(transactionId: Long) {
        val existing = personLedgerDao.getEntriesForTransactionSync(transactionId)
        personLedgerDao.deleteEntriesForTransaction(transactionId)
        existing.forEach { trackEntry(it, SyncChangeEntity.OP_DELETE) }
    }

    suspend fun deleteAllEntries() {
        personLedgerDao.deleteAllEntries()
    }

    suspend fun computeBalancesByPerson(
        tags: List<TagEntity>,
        entries: List<PersonLedgerEntryEntity>,
        displayCurrency: String
    ): Map<Long, PersonBalanceSummary> {
        val peopleById = tags.filter { it.type == com.reddy.vittify.data.database.entity.TagType.PERSON }
            .associateBy { it.id }
        val grouped = entries.groupBy { it.personTagId }
        val result = mutableMapOf<Long, PersonBalanceSummary>()
        for ((personId, person) in peopleById) {
            val personEntries = grouped[personId].orEmpty()
            var lent = BigDecimal.ZERO
            var borrowed = BigDecimal.ZERO
            var settledReceived = BigDecimal.ZERO
            var settledPaid = BigDecimal.ZERO
            for (entry in personEntries) {
                val amt = if (!entry.currency.equals(displayCurrency, ignoreCase = true)) {
                    currencyConversionService.convertAmount(entry.amount, entry.currency, displayCurrency)
                } else {
                    entry.amount
                }
                when (entry.direction) {
                    LedgerDirection.LENT -> lent += amt
                    LedgerDirection.BORROWED -> borrowed += amt
                    LedgerDirection.SETTLEMENT_RECEIVED -> settledReceived += amt
                    LedgerDirection.SETTLEMENT_PAID -> settledPaid += amt
                }
            }
            val theyOwe = lent - settledReceived
            val youOwe = borrowed - settledPaid
            val net = theyOwe - youOwe
            result[personId] = PersonBalanceSummary(
                person = person,
                theyOweYou = theyOwe,
                youOweThem = youOwe,
                netBalance = net,
                currency = displayCurrency,
                entryCount = personEntries.size
            )
        }
        return result
    }

    fun observePersonBalances(displayCurrency: String): Flow<Map<Long, PersonBalanceSummary>> {
        return combine(
            tagDao.getAllTags(),
            personLedgerDao.getAllEntries(),
            currencyConversionService.rateChangeTrigger
        ) { tags, entries, _ ->
            computeBalancesByPerson(tags, entries, displayCurrency)
        }
    }

    private suspend fun trackEntry(entry: PersonLedgerEntryEntity, operation: String) {
        val tracker = syncChangeTracker?.get() ?: return
        val person = tagDao.getTagById(entry.personTagId) ?: return
        val fallbackOwner = entry.ownerId.ifBlank { p2pPreferences?.get()?.getDeviceId() ?: "" }
        val tx = entry.transactionId?.let { transactionDao.getTransactionById(it) }
        val itemInfo = if (entry.transactionItemId != null && entry.transactionId != null) {
            val items = transactionItemDao.getItemsForTransactionSync(entry.transactionId).sortedBy { it.id }
            val idx = items.indexOfFirst { it.id == entry.transactionItemId }
            if (idx >= 0) idx to items[idx].name else null
        } else null
        val settledUuid = entry.settledEntryId?.let { personLedgerDao.getEntryById(it)?.uuid }

        tracker.trackLedgerEntry(
            PersonLedgerEntrySyncPayload(
                uuid = entry.uuid,
                ownerId = fallbackOwner,
                personKey = TagNaturalKey(
                    ownerId = person.ownerId.ifBlank { fallbackOwner },
                    type = person.type,
                    normalizedName = person.normalizedName
                ),
                transactionUuid = tx?.uuid?.takeIf { it.isNotBlank() },
                itemIndex = itemInfo?.first,
                itemName = itemInfo?.second,
                direction = entry.direction,
                amount = entry.amount,
                currency = entry.currency,
                settledEntryUuid = settledUuid,
                note = entry.note,
                dateTime = entry.dateTime,
                updatedAt = entry.updatedAt
            ),
            operation = operation
        )
    }
}
