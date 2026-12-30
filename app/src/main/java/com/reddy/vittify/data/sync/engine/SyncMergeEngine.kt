package com.reddy.vittify.data.sync.engine

import android.util.Log
import androidx.room.withTransaction
import com.reddy.vittify.data.database.VittifyDatabase
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.BudgetCategoryLimitEntity
import com.reddy.vittify.data.database.entity.BudgetEntity
import com.reddy.vittify.data.database.entity.CardEntity
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.RuleEntity
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.database.entity.SubscriptionEntity
import com.reddy.vittify.data.database.entity.SubscriptionState
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.BudgetScopeCategoryEntity
import com.reddy.vittify.data.database.entity.BudgetTagEntity
import com.reddy.vittify.data.database.entity.PersonLedgerEntryEntity
import com.reddy.vittify.data.database.entity.TagEntity
import com.reddy.vittify.data.database.entity.TransactionItemEntity
import com.reddy.vittify.data.database.entity.TransactionItemTagEntity
import com.reddy.vittify.data.database.entity.TransactionTagEntity
import com.reddy.vittify.data.sync.SyncJsonSerializer
import com.reddy.vittify.data.sync.model.BudgetCategoryLimitsSyncPayload
import com.reddy.vittify.data.sync.model.BudgetScopeSyncPayload
import com.reddy.vittify.data.sync.model.PersonLedgerEntrySyncPayload
import com.reddy.vittify.data.sync.model.SubcategorySyncPayload
import com.reddy.vittify.data.sync.model.SyncChangeEntity
import com.reddy.vittify.data.sync.model.SyncChangePayload
import com.reddy.vittify.data.sync.model.TagNaturalKey
import com.reddy.vittify.data.sync.model.TagSyncPayload
import com.reddy.vittify.data.sync.model.TransactionItemSyncItem
import com.reddy.vittify.data.sync.model.TransactionItemsSyncPayload
import com.reddy.vittify.data.sync.model.TransactionTagsSyncPayload
import kotlinx.coroutines.flow.first
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.UUID
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.domain.service.TransactionBalanceService
import com.reddy.vittify.utils.NanoId
import javax.inject.Inject
import javax.inject.Singleton

data class MergeBatchResult(
    val appliedCount: Int,
    val failedChangeIds: Set<Long> = emptySet()
)

@Singleton
class SyncMergeEngine @Inject constructor(
    private val database: VittifyDatabase,
    private val serializer: SyncJsonSerializer,
    private val p2pPreferences: P2pSyncPreferencesRepository,
    private val transactionBalanceService: dagger.Lazy<TransactionBalanceService>? = null
) {
    companion object {
        private const val TAG = "SyncMergeEngine"
    }

    private sealed class RecalcAction {
        data class Insert(val tx: TransactionEntity) : RecalcAction()
        data class Update(val oldTx: TransactionEntity, val newTx: TransactionEntity) : RecalcAction()
        data class Delete(val oldTx: TransactionEntity, val deletedAtMs: Long) : RecalcAction()
    }

    suspend fun applyRemoteChanges(changes: List<SyncChangePayload>): Int =
        applyRemoteChangesDetailed(changes).appliedCount

    suspend fun applyRemoteChangesDetailed(changes: List<SyncChangePayload>): MergeBatchResult {
        val recalcActions = mutableListOf<RecalcAction>()
        val mergedAccountTimes = mutableMapOf<String, Long>()
        val result = database.withTransaction {
            var appliedCount = 0
            val failedChangeIds = mutableSetOf<Long>()

            val existingTxns = database.transactionDao().getAllTransactionsIncludingDeleted().first()
            val existingByUuid = existingTxns.filter { it.uuid.isNotBlank() }.associateBy { it.uuid }.toMutableMap()
            val existingByContent = existingTxns.associateBy {
                "${it.merchantName}_${it.amount}_${it.dateTime}_${it.ownerId}"
            }.toMutableMap()

            // Sort so dependencies (tags, subscriptions, rules, accounts, transactions, split items, budgets, debt entries) merge before links and settlements
            val ordered = changes.sortedWith(
                compareBy(
                    {
                        when (it.entityType) {
                            SyncChangeEntity.TYPE_CATEGORY -> 0
                            SyncChangeEntity.TYPE_SUBCATEGORY -> 1
                            SyncChangeEntity.TYPE_ACCOUNT -> 2
                            SyncChangeEntity.TYPE_CARD -> 3
                            SyncChangeEntity.TYPE_SUBSCRIPTION -> 4
                            SyncChangeEntity.TYPE_RULE -> 5
                            SyncChangeEntity.TYPE_TAG -> 6
                            SyncChangeEntity.TYPE_TRANSACTION -> 7
                            SyncChangeEntity.TYPE_TRANSACTION_ITEMS -> 8
                            SyncChangeEntity.TYPE_BUDGET -> 9
                            SyncChangeEntity.TYPE_BUDGET_CATEGORY_LIMITS -> 10
                            SyncChangeEntity.TYPE_BUDGET_SCOPE -> 11
                            SyncChangeEntity.TYPE_TRANSACTION_TAGS -> 12
                            SyncChangeEntity.TYPE_LEDGER_ENTRY -> 13
                            else -> 14
                        }
                    },
                    {
                        if (it.entityType == SyncChangeEntity.TYPE_LEDGER_ENTRY && hasSettledEntryUuid(it)) 1 else 0
                    }
                )
            )

            for (change in ordered) {
                try {
                    val applied = when (change.entityType) {
                        SyncChangeEntity.TYPE_TRANSACTION -> mergeTransaction(change, existingByUuid, existingByContent, recalcActions)
                        SyncChangeEntity.TYPE_TRANSACTION_ITEMS -> mergeTransactionItems(change, existingByUuid)
                        SyncChangeEntity.TYPE_CATEGORY -> mergeCategory(change)
                        SyncChangeEntity.TYPE_ACCOUNT -> mergeAccount(change, mergedAccountTimes)
                        SyncChangeEntity.TYPE_CARD -> mergeCard(change)
                        SyncChangeEntity.TYPE_BUDGET -> mergeBudget(change)
                        SyncChangeEntity.TYPE_BUDGET_CATEGORY_LIMITS -> mergeBudgetCategoryLimits(change)
                        SyncChangeEntity.TYPE_BUDGET_SCOPE -> mergeBudgetScope(change)
                        SyncChangeEntity.TYPE_TAG -> mergeTag(change)
                        SyncChangeEntity.TYPE_TRANSACTION_TAGS -> mergeTransactionTags(change, existingByUuid)
                        SyncChangeEntity.TYPE_LEDGER_ENTRY -> mergeLedgerEntry(change, existingByUuid)
                        SyncChangeEntity.TYPE_SUBSCRIPTION -> mergeSubscription(change)
                        SyncChangeEntity.TYPE_SUBCATEGORY -> mergeSubcategory(change)
                        SyncChangeEntity.TYPE_RULE -> mergeRule(change)
                        else -> false
                    }
                    if (applied) appliedCount++
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to apply remote change for ${change.entityType}:${change.entityId}", e)
                    change.changeId?.let(failedChangeIds::add)
                }
            }

            MergeBatchResult(appliedCount = appliedCount, failedChangeIds = failedChangeIds)
        }

        if (recalcActions.isNotEmpty()) {
            transactionBalanceService?.get()?.let { svc ->
                runCatching {
                    val accountsById = database.accountBalanceDao().getAllBalances().first()
                        .associateBy { it.id }
                    val netDeltaByAccountId = linkedMapOf<String, BigDecimal>()

                    for (action in recalcActions) {
                        val actionTimestampMs: Long
                        val deltasByAccount: Map<String, BigDecimal>
                        when (action) {
                            is RecalcAction.Insert -> {
                                actionTimestampMs = toEpochMillis(action.tx.updatedAt)
                                deltasByAccount = svc.computeTransactionEffectsByAccountId(action.tx, accountsById)
                            }
                            is RecalcAction.Update -> {
                                actionTimestampMs = toEpochMillis(action.newTx.updatedAt)
                                val oldEffects = svc.computeTransactionEffectsByAccountId(action.oldTx, accountsById)
                                val newEffects = svc.computeTransactionEffectsByAccountId(action.newTx, accountsById)
                                val combined = linkedMapOf<String, BigDecimal>()
                                for (accId in (oldEffects.keys + newEffects.keys)) {
                                    val diff = (newEffects[accId] ?: BigDecimal.ZERO) - (oldEffects[accId] ?: BigDecimal.ZERO)
                                    if (diff.compareTo(BigDecimal.ZERO) != 0) combined[accId] = diff
                                }
                                deltasByAccount = combined
                            }
                            is RecalcAction.Delete -> {
                                actionTimestampMs = action.deletedAtMs
                                deltasByAccount = svc.computeTransactionEffectsByAccountId(action.oldTx, accountsById)
                                    .mapValues { (_, effect) -> effect.negate() }
                            }
                        }

                        for ((accountId, delta) in deltasByAccount) {
                            val acc = accountsById[accountId] ?: continue
                            // Partner-owned accounts already replicate their authoritative balances via TYPE_ACCOUNT
                            // (e.g. Sample Data, SMS balanceAfter, or category edits after creation); applying txn
                            // deltas on top of them double-counts balances across two phones.
                            if (!isLocalOwnerRecord(acc.ownerId)) continue
                            val batchAccountTime = mergedAccountTimes[accountId]
                            val skipBecauseAuthoritativeAccountSynced =
                                batchAccountTime != null && batchAccountTime >= actionTimestampMs
                            if (!skipBecauseAuthoritativeAccountSynced) {
                                netDeltaByAccountId[accountId] =
                                    (netDeltaByAccountId[accountId] ?: BigDecimal.ZERO) + delta
                            }
                        }
                    }

                    for ((accountId, netDelta) in netDeltaByAccountId) {
                        if (netDelta.compareTo(BigDecimal.ZERO) == 0) continue
                        val freshAcc = database.accountBalanceDao().getBalanceById(accountId) ?: continue
                        val updatedBalance = freshAcc.balance + netDelta
                        if (isLocalOwnerRecord(freshAcc.ownerId)) {
                            svc.updateLocalAccountBalanceFromMerge(freshAcc, updatedBalance)
                        } else {
                            database.accountBalanceDao().updateBalance(freshAcc.copy(balance = updatedBalance))
                        }
                    }
                }.onFailure { Log.w(TAG, "Balance recalculation failed after remote merge", it) }
            }
        }
        return result
    }

    private fun hasSettledEntryUuid(change: SyncChangePayload): Boolean {
        return runCatching {
            val payload = serializer.fromJson(change.payloadJson, PersonLedgerEntrySyncPayload::class.java)
            !payload.settledEntryUuid.isNullOrBlank()
        }.getOrDefault(false)
    }

    private fun isLocalOwnerRecord(ownerId: String): Boolean {
        val myDeviceId = p2pPreferences.getDeviceId()
        return ownerId.isBlank() || ownerId == myDeviceId
    }

    private suspend fun mergeTransaction(
        change: SyncChangePayload,
        existingByUuid: MutableMap<String, TransactionEntity>,
        existingByContent: MutableMap<String, TransactionEntity>,
        recalcActions: MutableList<RecalcAction>
    ): Boolean {
        val remoteTxn = serializer.fromJson(change.payloadJson, TransactionEntity::class.java)
        val txnUuid = remoteTxn.uuid.ifBlank { change.entityId }
        val myDeviceId = p2pPreferences.getDeviceId()
        val effectiveOwnerId = remoteTxn.ownerId.ifBlank { change.originDeviceId }

        val existing = when {
            txnUuid.isNotBlank() && existingByUuid.containsKey(txnUuid) -> existingByUuid[txnUuid]
            else -> {
                val contentKey = "${remoteTxn.merchantName}_${remoteTxn.amount}_${remoteTxn.dateTime}_${effectiveOwnerId}"
                val candidate = existingByContent[contentKey] ?: existingByContent["${remoteTxn.merchantName}_${remoteTxn.amount}_${remoteTxn.dateTime}_"]
                // Avoid collapsing two distinct transactions that have different non-blank UUIDs
                if (candidate != null && (txnUuid.isBlank() || candidate.uuid.isBlank() || candidate.uuid == txnUuid)) {
                    candidate
                } else null
            }
        }
        val isMyRecord = existing != null && (existing.ownerId == myDeviceId || existing.ownerId.isBlank())

        return when (change.operation) {
            SyncChangeEntity.OP_INSERT -> {
                if (existing == null) {
                    val finalUuid = txnUuid.ifBlank { UUID.randomUUID().toString() }
                    val toInsert = remoteTxn.copy(
                        id = 0,
                        uuid = finalUuid,
                        ownerId = effectiveOwnerId
                    )
                    val newId = database.transactionDao().insertTransaction(toInsert)
                    val inserted = toInsert.copy(id = newId)
                    existingByUuid[finalUuid] = inserted
                    existingByContent["${inserted.merchantName}_${inserted.amount}_${inserted.dateTime}_${inserted.ownerId}"] = inserted
                    if (!inserted.isDeleted) recalcActions.add(RecalcAction.Insert(inserted))
                    true
                } else {
                    if (isMyRecord && !p2pPreferences.isPartnerCanEditMyData()) {
                        Log.d(TAG, "Rejecting remote update on local transaction: partnerCanEditMyData disabled")
                        return false
                    }
                    // Conflict: Last-Write-Wins
                    val remoteTime = toEpochMillis(remoteTxn.updatedAt)
                    val localTime = toEpochMillis(existing.updatedAt)
                    if (remoteTime > localTime) {
                        val toUpdate = remoteTxn.copy(
                            id = existing.id,
                            uuid = existing.uuid,
                            ownerId = existing.ownerId.ifBlank { effectiveOwnerId }
                        )
                        database.transactionDao().updateTransaction(toUpdate)
                        if (toUpdate.uuid.isNotBlank()) {
                            existingByUuid[toUpdate.uuid] = toUpdate
                        }
                        existingByContent["${toUpdate.merchantName}_${toUpdate.amount}_${toUpdate.dateTime}_${toUpdate.ownerId}"] = toUpdate
                        recalcActions.add(RecalcAction.Update(existing, toUpdate))
                        true
                    } else false
                }
            }
            SyncChangeEntity.OP_UPDATE -> {
                if (existing != null) {
                    if (isMyRecord && !p2pPreferences.isPartnerCanEditMyData()) {
                        Log.d(TAG, "Rejecting remote update on local transaction: partnerCanEditMyData disabled")
                        return false
                    }
                    val remoteTime = toEpochMillis(remoteTxn.updatedAt)
                    val localTime = toEpochMillis(existing.updatedAt)
                    if (remoteTime > localTime) {
                        val toUpdate = remoteTxn.copy(
                            id = existing.id,
                            uuid = existing.uuid,
                            ownerId = existing.ownerId.ifBlank { effectiveOwnerId }
                        )
                        database.transactionDao().updateTransaction(toUpdate)
                        if (toUpdate.uuid.isNotBlank()) {
                            existingByUuid[toUpdate.uuid] = toUpdate
                        }
                        existingByContent["${toUpdate.merchantName}_${toUpdate.amount}_${toUpdate.dateTime}_${toUpdate.ownerId}"] = toUpdate
                        recalcActions.add(RecalcAction.Update(existing, toUpdate))
                        true
                    } else false
                } else {
                    val finalUuid = txnUuid.ifBlank { UUID.randomUUID().toString() }
                    val toInsert = remoteTxn.copy(
                        id = 0,
                        uuid = finalUuid,
                        ownerId = effectiveOwnerId
                    )
                    val newId = database.transactionDao().insertTransaction(toInsert)
                    val inserted = toInsert.copy(id = newId)
                    existingByUuid[finalUuid] = inserted
                    existingByContent["${inserted.merchantName}_${inserted.amount}_${inserted.dateTime}_${inserted.ownerId}"] = inserted
                    if (!inserted.isDeleted) recalcActions.add(RecalcAction.Insert(inserted))
                    true
                }
            }
            SyncChangeEntity.OP_DELETE -> {
                if (existing != null && !existing.isDeleted) {
                    if (isMyRecord && !p2pPreferences.isPartnerCanDeleteMyData()) {
                        Log.d(TAG, "Rejecting remote delete on local transaction: partnerCanDeleteMyData disabled")
                        return false
                    }
                    val remoteTime = toEpochMillis(remoteTxn.updatedAt)
                    val localTime = toEpochMillis(existing.updatedAt)
                    if (remoteTime < localTime) {
                        return false
                    }
                    val toDelete = existing.copy(isDeleted = true, updatedAt = remoteTxn.updatedAt)
                    database.transactionDao().updateTransaction(toDelete)
                    database.personLedgerDao().deleteEntriesForTransaction(existing.id)
                    if (toDelete.uuid.isNotBlank()) {
                        existingByUuid[toDelete.uuid] = toDelete
                    }
                    existingByContent["${toDelete.merchantName}_${toDelete.amount}_${toDelete.dateTime}_${toDelete.ownerId}"] = toDelete
                    recalcActions.add(RecalcAction.Delete(existing, remoteTime))
                    true
                } else false
            }
            else -> false
        }
    }

    private suspend fun mergeTransactionItems(
        change: SyncChangePayload,
        existingByUuid: Map<String, TransactionEntity>
    ): Boolean {
        val payload = serializer.fromJson(change.payloadJson, TransactionItemsSyncPayload::class.java)
        val targetTx = existingByUuid[payload.transactionUuid]
            ?: database.transactionDao().getTransactionByUuid(payload.transactionUuid)
            ?: if (change.operation == SyncChangeEntity.OP_DELETE) {
                return false
            } else {
                throw IllegalStateException("Parent transaction ${payload.transactionUuid} missing for split items")
            }

        if (isLocalOwnerRecord(targetTx.ownerId) && !p2pPreferences.isPartnerCanEditMyData()) {
            Log.d(TAG, "Rejecting remote split-item update on local transaction: partnerCanEditMyData disabled")
            return false
        }

        val existingItems = database.transactionItemDao().getItemsForTransactionSync(targetTx.id).sortedBy { it.id }
        if (change.operation == SyncChangeEntity.OP_DELETE) {
            if (existingItems.isEmpty()) return false
            database.transactionItemDao().deleteItemsForTransaction(targetTx.id)
            return true
        }

        val isUnchanged = existingItems.size == payload.items.size && existingItems.zip(payload.items).all { (local, remote) ->
            local.name == remote.name &&
                local.amount.compareTo(remote.amount) == 0 &&
                local.category == remote.category &&
                local.subcategory == remote.subcategory
        }
        if (isUnchanged) return false

        // Match existing items in-place (preserving IDs so TransactionItemTag & Ledger item FKs remain intact)
        val unmatchedExisting = existingItems.toMutableList()
        val matchedPairs = ArrayList<Pair<TransactionItemEntity, TransactionItemSyncItem>>(payload.items.size)
        val unmatchedRemote = ArrayList<TransactionItemSyncItem>()

        payload.items.forEach { remote ->
            val matchIndex = unmatchedExisting.indexOfFirst {
                it.name == remote.name && it.amount.compareTo(remote.amount) == 0 && it.category == remote.category
            }.takeIf { it >= 0 }
                ?: unmatchedExisting.indexOfFirst { it.name == remote.name && it.category == remote.category }
            if (matchIndex >= 0) {
                val local = unmatchedExisting.removeAt(matchIndex)
                matchedPairs.add(local to remote)
            } else {
                unmatchedRemote.add(remote)
            }
        }

        matchedPairs.forEach { (local, remote) ->
            database.transactionItemDao().updateItem(
                local.copy(
                    name = remote.name,
                    amount = remote.amount,
                    category = remote.category,
                    subcategory = remote.subcategory
                )
            )
        }
        // Pair remaining surplus local rows in order to preserve IDs where possible
        val reusableCount = minOf(unmatchedExisting.size, unmatchedRemote.size)
        for (i in 0 until reusableCount) {
            val local = unmatchedExisting[i]
            val remote = unmatchedRemote[i]
            database.transactionItemDao().updateItem(
                local.copy(
                    name = remote.name,
                    amount = remote.amount,
                    category = remote.category,
                    subcategory = remote.subcategory
                )
            )
        }
        for (i in reusableCount until unmatchedExisting.size) {
            database.transactionItemDao().deleteItem(unmatchedExisting[i])
        }
        if (reusableCount < unmatchedRemote.size) {
            database.transactionItemDao().insertItems(
                unmatchedRemote.drop(reusableCount).map { remote ->
                    TransactionItemEntity(
                        transactionId = targetTx.id,
                        name = remote.name,
                        amount = remote.amount,
                        category = remote.category,
                        subcategory = remote.subcategory
                    )
                }
            )
        }
        return true
    }

    private suspend fun mergeCategory(change: SyncChangePayload): Boolean {
        val remoteCat = serializer.fromJson(change.payloadJson, CategoryEntity::class.java)
        val existing = database.categoryDao().getCategoryByName(remoteCat.name)

        return when (change.operation) {
            SyncChangeEntity.OP_INSERT -> {
                if (existing == null) {
                    database.categoryDao().insertCategory(remoteCat.copy(id = 0))
                    true
                } else {
                    val remoteTime = toEpochMillis(remoteCat.updatedAt)
                    val localTime = toEpochMillis(existing.updatedAt)
                    if (remoteTime > localTime && p2pPreferences.isPartnerCanEditMyData()) {
                        database.categoryDao().updateCategory(remoteCat.copy(id = existing.id))
                        true
                    } else false
                }
            }
            SyncChangeEntity.OP_UPDATE -> {
                if (existing != null) {
                    val remoteTime = toEpochMillis(remoteCat.updatedAt)
                    val localTime = toEpochMillis(existing.updatedAt)
                    if (remoteTime > localTime && p2pPreferences.isPartnerCanEditMyData()) {
                        database.categoryDao().updateCategory(remoteCat.copy(id = existing.id))
                        true
                    } else false
                } else {
                    database.categoryDao().insertCategory(remoteCat.copy(id = 0))
                    true
                }
            }
            SyncChangeEntity.OP_DELETE -> {
                if (existing != null && !existing.isSystem && p2pPreferences.isPartnerCanDeleteMyData()) {
                    database.categoryDao().deleteCategory(existing.id)
                    true
                } else false
            }
            else -> false
        }
    }

    private suspend fun mergeAccount(
        change: SyncChangePayload,
        mergedAccountTimes: MutableMap<String, Long>
    ): Boolean {
        val remoteAccount = serializer.fromJson(change.payloadJson, AccountBalanceEntity::class.java)
        val effectiveOwnerId = remoteAccount.ownerId.ifBlank { change.originDeviceId }
        val byIdCandidate = database.accountBalanceDao().getBalanceById(remoteAccount.id)
        val byIdMatchingOwner = byIdCandidate?.takeIf {
            it.ownerId == effectiveOwnerId || (it.ownerId.isBlank() && isLocalOwnerRecord(effectiveOwnerId))
        }
        val existing = byIdMatchingOwner
            ?: database.accountBalanceDao().getAllBalances().first().firstOrNull {
                it.bankName == remoteAccount.bankName &&
                    it.accountLast4 == remoteAccount.accountLast4 &&
                    (it.ownerId == effectiveOwnerId || (it.ownerId.isBlank() && isLocalOwnerRecord(effectiveOwnerId)))
            }
        val isMyRecord = existing != null && isLocalOwnerRecord(existing.ownerId)
        val safeInsertId = if (existing == null && byIdCandidate != null) NanoId.generate() else (existing?.id ?: remoteAccount.id)
        val accountWithOwner = remoteAccount.copy(
            id = safeInsertId,
            ownerId = existing?.ownerId?.ifBlank { effectiveOwnerId } ?: effectiveOwnerId
        )

        return when (change.operation) {
            SyncChangeEntity.OP_INSERT -> {
                if (existing == null) {
                    database.accountBalanceDao().insertBalance(accountWithOwner)
                    mergedAccountTimes[accountWithOwner.id] = maxOf(
                        mergedAccountTimes[accountWithOwner.id] ?: Long.MIN_VALUE,
                        toEpochMillis(accountWithOwner.updatedAt)
                    )
                    true
                } else {
                    if (isMyRecord && !p2pPreferences.isPartnerCanEditMyData()) return false
                    val remoteTime = toEpochMillis(remoteAccount.updatedAt)
                    val localTime = toEpochMillis(existing.updatedAt)
                    if (remoteTime > localTime) {
                        database.accountBalanceDao().updateBalance(accountWithOwner)
                        mergedAccountTimes[accountWithOwner.id] = maxOf(
                            mergedAccountTimes[accountWithOwner.id] ?: Long.MIN_VALUE,
                            remoteTime
                        )
                        true
                    } else false
                }
            }
            SyncChangeEntity.OP_UPDATE -> {
                if (existing != null) {
                    if (isMyRecord && !p2pPreferences.isPartnerCanEditMyData()) return false
                    val remoteTime = toEpochMillis(remoteAccount.updatedAt)
                    val localTime = toEpochMillis(existing.updatedAt)
                    if (remoteTime > localTime) {
                        database.accountBalanceDao().updateBalance(accountWithOwner)
                        mergedAccountTimes[accountWithOwner.id] = maxOf(
                            mergedAccountTimes[accountWithOwner.id] ?: Long.MIN_VALUE,
                            remoteTime
                        )
                        true
                    } else false
                } else {
                    database.accountBalanceDao().insertBalance(accountWithOwner)
                    mergedAccountTimes[accountWithOwner.id] = maxOf(
                        mergedAccountTimes[accountWithOwner.id] ?: Long.MIN_VALUE,
                        toEpochMillis(accountWithOwner.updatedAt)
                    )
                    true
                }
            }
            SyncChangeEntity.OP_DELETE -> {
                if (existing != null) {
                    if (isMyRecord && !p2pPreferences.isPartnerCanDeleteMyData()) return false
                    database.accountBalanceDao().deleteBalance(existing)
                    true
                } else false
            }
            else -> false
        }
    }

    private suspend fun mergeBudget(change: SyncChangePayload): Boolean {
        val remoteBudget = serializer.fromJson(change.payloadJson, BudgetEntity::class.java)
        val effectiveOwnerId = remoteBudget.ownerId.ifBlank { change.originDeviceId }
        val existingList = database.budgetDao().getAllBudgets().first()
        val existing = existingList.firstOrNull {
            it.name == remoteBudget.name &&
                it.year == remoteBudget.year &&
                it.month == remoteBudget.month &&
                (it.ownerId == effectiveOwnerId || (it.ownerId.isBlank() && isLocalOwnerRecord(effectiveOwnerId)))
        }
        val isMyRecord = existing != null && isLocalOwnerRecord(existing.ownerId)

        return when (change.operation) {
            SyncChangeEntity.OP_INSERT -> {
                if (existing == null) {
                    database.budgetDao().insertBudget(remoteBudget.copy(id = 0, ownerId = effectiveOwnerId))
                    true
                } else {
                    if (isMyRecord && !p2pPreferences.isPartnerCanEditMyData()) return false
                    if (toEpochMillis(remoteBudget.updatedAt) > toEpochMillis(existing.updatedAt)) {
                        database.budgetDao().updateBudget(remoteBudget.copy(id = existing.id, ownerId = existing.ownerId.ifBlank { effectiveOwnerId }))
                        true
                    } else false
                }
            }
            SyncChangeEntity.OP_UPDATE -> {
                if (existing != null) {
                    if (isMyRecord && !p2pPreferences.isPartnerCanEditMyData()) return false
                    if (toEpochMillis(remoteBudget.updatedAt) >= toEpochMillis(existing.updatedAt)) {
                        database.budgetDao().updateBudget(remoteBudget.copy(id = existing.id, ownerId = existing.ownerId.ifBlank { effectiveOwnerId }))
                        true
                    } else false
                } else {
                    database.budgetDao().insertBudget(remoteBudget.copy(id = 0, ownerId = effectiveOwnerId))
                    true
                }
            }
            SyncChangeEntity.OP_DELETE -> {
                if (existing != null) {
                    if (isMyRecord && !p2pPreferences.isPartnerCanDeleteMyData()) return false
                    database.budgetDao().deleteBudgetTagsForBudget(existing.id)
                    database.budgetDao().deleteScopeCategoriesForBudget(existing.id)
                    database.budgetDao().deleteCategoryLimitsForBudget(existing.id)
                    database.budgetDao().deleteBudget(existing.id)
                    true
                } else false
            }
            else -> false
        }
    }

    private suspend fun mergeSubcategory(change: SyncChangePayload): Boolean {
        var catName = ""
        var subName = ""
        var iconRes = 0
        var iconN = ""
        var col = "#757575"
        var isSys = false
        var defName: String? = null
        var defIconRes: Int? = null
        var defIconName: String? = null
        var defColor: String? = null

        try {
            val payload = serializer.fromJson(change.payloadJson, SubcategorySyncPayload::class.java)
            if (payload != null && payload.categoryName.isNotBlank() && payload.name.isNotBlank()) {
                catName = payload.categoryName
                subName = payload.name
                iconRes = payload.iconResId
                iconN = payload.iconName
                col = payload.color
                isSys = payload.isSystem
                defName = payload.defaultName
                defIconRes = payload.defaultIconResId
                defIconName = payload.defaultIconName
                defColor = payload.defaultColor
            }
        } catch (_: Exception) {}

        if (catName.isBlank() || subName.isBlank()) {
            try {
                val remoteSub = serializer.fromJson(change.payloadJson, SubcategoryEntity::class.java)
                subName = remoteSub.name
                iconRes = remoteSub.iconResId
                iconN = remoteSub.iconName
                col = remoteSub.color
                isSys = remoteSub.isSystem
                defName = remoteSub.defaultName
                defIconRes = remoteSub.defaultIconResId
                defIconName = remoteSub.defaultIconName
                defColor = remoteSub.defaultColor
                catName = database.categoryDao().getCategoryById(remoteSub.categoryId)?.name ?: ""
            } catch (e: Exception) {
                Log.e(TAG, "Failed to parse subcategory payload", e)
                return false
            }
        }

        if (catName.isBlank() || subName.isBlank()) {
            Log.w(TAG, "Cannot merge subcategory without valid categoryName and subcategory name")
            return false
        }

        val parentCategory = database.categoryDao().getCategoryByName(catName)
            ?: if (change.operation == SyncChangeEntity.OP_DELETE) {
                return false
            } else {
                throw IllegalStateException("Parent category '$catName' not found yet for subcategory '$subName'")
            }

        val existingList = database.subcategoryDao().getSubcategoriesByCategoryId(parentCategory.id).first()
        val existing = existingList.firstOrNull { it.name.equals(subName, ignoreCase = true) }

        return when (change.operation) {
            SyncChangeEntity.OP_INSERT -> {
                if (existing == null) {
                    database.subcategoryDao().insertSubcategory(
                        SubcategoryEntity(
                            id = 0,
                            categoryId = parentCategory.id,
                            name = subName,
                            iconResId = iconRes,
                            iconName = iconN,
                            color = col,
                            isSystem = isSys,
                            defaultName = defName,
                            defaultIconResId = defIconRes,
                            defaultIconName = defIconName,
                            defaultColor = defColor
                        )
                    )
                    true
                } else false
            }
            SyncChangeEntity.OP_UPDATE -> {
                if (existing != null) {
                    database.subcategoryDao().updateSubcategory(
                        existing.copy(
                            name = subName,
                            iconResId = iconRes,
                            iconName = iconN,
                            color = col,
                            isSystem = isSys,
                            defaultName = defName,
                            defaultIconResId = defIconRes,
                            defaultIconName = defIconName,
                            defaultColor = defColor
                        )
                    )
                    true
                } else {
                    database.subcategoryDao().insertSubcategory(
                        SubcategoryEntity(
                            id = 0,
                            categoryId = parentCategory.id,
                            name = subName,
                            iconResId = iconRes,
                            iconName = iconN,
                            color = col,
                            isSystem = isSys,
                            defaultName = defName,
                            defaultIconResId = defIconRes,
                            defaultIconName = defIconName,
                            defaultColor = defColor
                        )
                    )
                    true
                }
            }
            SyncChangeEntity.OP_DELETE -> {
                if (existing != null && !existing.isSystem && p2pPreferences.isPartnerCanDeleteMyData()) {
                    database.subcategoryDao().deleteSubcategory(existing)
                    true
                } else false
            }
            else -> false
        }
    }

    private suspend fun mergeRule(change: SyncChangePayload): Boolean {
        val remoteRule = serializer.fromJson(change.payloadJson, RuleEntity::class.java)
        val existingList = database.ruleDao().getAllRules().first()
        val existing = existingList.firstOrNull { it.id == remoteRule.id }

        return when (change.operation) {
            SyncChangeEntity.OP_INSERT -> {
                if (existing == null) {
                    database.ruleDao().insertRule(remoteRule)
                    true
                } else false
            }
            SyncChangeEntity.OP_UPDATE -> {
                if (existing != null) {
                    if (!p2pPreferences.isPartnerCanEditMyData()) return false
                    if (toEpochMillis(remoteRule.updatedAt) >= toEpochMillis(existing.updatedAt)) {
                        database.ruleDao().updateRule(remoteRule.copy(id = existing.id))
                        true
                    } else false
                } else {
                    database.ruleDao().insertRule(remoteRule)
                    true
                }
            }
            SyncChangeEntity.OP_DELETE -> {
                if (existing != null && p2pPreferences.isPartnerCanDeleteMyData()) {
                    database.ruleDao().deleteRule(existing)
                    true
                } else false
            }
            else -> false
        }
    }

    private suspend fun mergeCard(change: SyncChangePayload): Boolean {
        val remoteCard = serializer.fromJson(change.payloadJson, CardEntity::class.java)
        val effectiveOwnerId = remoteCard.ownerId.ifBlank { change.originDeviceId }
        val existing = database.cardDao().getAllCards().first().firstOrNull {
            it.bankName == remoteCard.bankName &&
                it.cardLast4 == remoteCard.cardLast4 &&
                (it.ownerId == effectiveOwnerId || (it.ownerId.isBlank() && isLocalOwnerRecord(effectiveOwnerId)))
        }
        val isMyRecord = existing != null && isLocalOwnerRecord(existing.ownerId)

        return when (change.operation) {
            SyncChangeEntity.OP_INSERT, SyncChangeEntity.OP_UPDATE -> {
                if (existing == null) {
                    database.cardDao().insertCard(
                        remoteCard.copy(id = 0, ownerId = effectiveOwnerId)
                    )
                    true
                } else {
                    if (isMyRecord && !p2pPreferences.isPartnerCanEditMyData()) return false
                    val remoteTime = toEpochMillis(remoteCard.updatedAt)
                    val localTime = toEpochMillis(existing.updatedAt)
                    if (remoteTime >= localTime) {
                        database.cardDao().updateCard(
                            remoteCard.copy(id = existing.id, ownerId = existing.ownerId.ifBlank { effectiveOwnerId })
                        )
                        true
                    } else false
                }
            }
            SyncChangeEntity.OP_DELETE -> {
                if (existing != null) {
                    if (isMyRecord && !p2pPreferences.isPartnerCanDeleteMyData()) return false
                    database.cardDao().deleteCard(existing)
                    true
                } else false
            }
            else -> false
        }
    }

    private suspend fun mergeBudgetCategoryLimits(change: SyncChangePayload): Boolean {
        val payload = serializer.fromJson(change.payloadJson, BudgetCategoryLimitsSyncPayload::class.java)
        val effectiveOwnerId = payload.budgetOwnerId.ifBlank { change.originDeviceId }
        val targetBudget = database.budgetDao().getAllBudgets().first().firstOrNull {
            it.name == payload.budgetName &&
                it.year == payload.budgetYear &&
                it.month == payload.budgetMonth &&
                (it.ownerId == effectiveOwnerId || (it.ownerId.isBlank() && isLocalOwnerRecord(effectiveOwnerId)))
        } ?: if (change.operation == SyncChangeEntity.OP_DELETE) {
            return false
        } else {
            throw IllegalStateException("Parent budget '${payload.budgetName}' missing for category limits")
        }
        if (isLocalOwnerRecord(targetBudget.ownerId) && !p2pPreferences.isPartnerCanEditMyData()) return false

        database.budgetDao().deleteCategoryLimitsForBudget(targetBudget.id)
        if (payload.limits.isNotEmpty()) {
            val now = LocalDateTime.now()
            database.budgetDao().insertCategoryLimits(
                payload.limits.map { item ->
                    BudgetCategoryLimitEntity(
                        budgetId = targetBudget.id,
                        categoryName = item.categoryName,
                        limitAmount = item.limitAmount,
                        createdAt = now,
                        updatedAt = now
                    )
                }
            )
        }
        return true
    }

    private suspend fun mergeSubscription(change: SyncChangePayload): Boolean {
        val remoteSub = serializer.fromJson(change.payloadJson, SubscriptionEntity::class.java)
        val effectiveOwnerId = remoteSub.ownerId.ifBlank { change.originDeviceId }
        val existingList = database.subscriptionDao().getAllSubscriptions().first()
        fun ownerMatches(it: SubscriptionEntity) =
            it.ownerId == effectiveOwnerId || (it.ownerId.isBlank() && isLocalOwnerRecord(effectiveOwnerId))
        val existing = (!remoteSub.umn.isNullOrBlank()).let { hasUmn ->
            if (hasUmn) existingList.firstOrNull { it.umn == remoteSub.umn && ownerMatches(it) } else null
        }
            ?: existingList.firstOrNull {
                it.merchantName.equals(remoteSub.merchantName, ignoreCase = true) &&
                    it.amount.compareTo(remoteSub.amount) == 0 &&
                    ownerMatches(it)
            }
            ?: existingList.filter { it.merchantName.equals(remoteSub.merchantName, ignoreCase = true) && ownerMatches(it) }
                .singleOrNull()
            ?: existingList.filter {
                it.amount.compareTo(remoteSub.amount) == 0 &&
                    it.billingCycle == remoteSub.billingCycle &&
                    it.nextPaymentDate == remoteSub.nextPaymentDate &&
                    ownerMatches(it)
            }.singleOrNull()
        val isMyRecord = existing != null && isLocalOwnerRecord(existing.ownerId)

        return when (change.operation) {
            SyncChangeEntity.OP_INSERT, SyncChangeEntity.OP_UPDATE -> {
                if (existing == null) {
                    database.subscriptionDao().insertSubscription(
                        remoteSub.copy(id = 0, ownerId = effectiveOwnerId)
                    )
                    true
                } else {
                    if (isMyRecord && !p2pPreferences.isPartnerCanEditMyData()) return false
                    val remoteTime = toEpochMillis(remoteSub.updatedAt)
                    val localTime = toEpochMillis(existing.updatedAt)
                    if (remoteTime >= localTime) {
                        database.subscriptionDao().updateSubscription(
                            remoteSub.copy(id = existing.id, ownerId = existing.ownerId.ifBlank { effectiveOwnerId })
                        )
                        true
                    } else false
                }
            }
            SyncChangeEntity.OP_DELETE -> {
                if (existing != null) {
                    if (isMyRecord && !p2pPreferences.isPartnerCanDeleteMyData()) return false
                    database.subscriptionDao().updateSubscriptionState(existing.id, SubscriptionState.HIDDEN)
                    true
                } else false
            }
            else -> false
        }
    }

    private suspend fun resolveOrCreateTag(key: TagNaturalKey, fallbackOwner: String, defaultName: String? = null): Long {
        val owner = key.ownerId.ifBlank { fallbackOwner }
        val existing = database.tagDao().findTagByNaturalKey(owner, key.type, key.normalizedName)
            ?: if (isLocalOwnerRecord(owner)) {
                database.tagDao().findTagByNaturalKey("", key.type, key.normalizedName)
            } else null
        if (existing != null) return existing.id
        val now = LocalDateTime.now()
        val displayName = defaultName?.takeIf { it.isNotBlank() } ?: key.normalizedName.replaceFirstChar { it.uppercase() }
        val insertedId = database.tagDao().insertTagIgnore(
            TagEntity(
                name = displayName,
                normalizedName = key.normalizedName,
                type = key.type,
                ownerId = owner,
                createdAt = now,
                updatedAt = now
            )
        )
        if (insertedId != -1L) return insertedId
        return database.tagDao().findTagByNaturalKey(owner, key.type, key.normalizedName)?.id
            ?: throw IllegalStateException("Failed to resolve or create tag for $owner/${key.type}/${key.normalizedName}")
    }

    private suspend fun mergeTag(change: SyncChangePayload): Boolean {
        val payload = serializer.fromJson(change.payloadJson, TagSyncPayload::class.java)
        val owner = payload.ownerId.ifBlank { change.originDeviceId }
        val existing = database.tagDao().findTagByNaturalKey(owner, payload.type, payload.normalizedName)
        val isMyRecord = existing != null && isLocalOwnerRecord(existing.ownerId)
        return when (change.operation) {
            SyncChangeEntity.OP_INSERT, SyncChangeEntity.OP_UPDATE -> {
                if (existing == null) {
                    val insertedId = database.tagDao().insertTagIgnore(
                        TagEntity(
                            name = payload.name,
                            normalizedName = payload.normalizedName,
                            type = payload.type,
                            color = payload.color,
                            iconName = payload.iconName,
                            isArchived = payload.isArchived,
                            ownerId = owner,
                            createdAt = payload.updatedAt,
                            updatedAt = payload.updatedAt
                        )
                    )
                    insertedId != -1L
                } else {
                    if (isMyRecord && !p2pPreferences.isPartnerCanEditMyData()) return false
                    if (toEpochMillis(payload.updatedAt) >= toEpochMillis(existing.updatedAt)) {
                        database.tagDao().updateTag(
                            existing.copy(
                                name = payload.name,
                                color = payload.color,
                                iconName = payload.iconName,
                                isArchived = payload.isArchived,
                                updatedAt = payload.updatedAt
                            )
                        )
                        true
                    } else false
                }
            }
            SyncChangeEntity.OP_DELETE -> {
                if (existing != null) {
                    if (isMyRecord && !p2pPreferences.isPartnerCanDeleteMyData()) return false
                    database.tagDao().deleteTagById(existing.id)
                    true
                } else false
            }
            else -> false
        }
    }

    private suspend fun mergeTransactionTags(
        change: SyncChangePayload,
        existingByUuid: Map<String, TransactionEntity>
    ): Boolean {
        val payload = serializer.fromJson(change.payloadJson, TransactionTagsSyncPayload::class.java)
        val targetTx = existingByUuid[payload.transactionUuid]
            ?: database.transactionDao().getTransactionByUuid(payload.transactionUuid)
            ?: if (change.operation == SyncChangeEntity.OP_DELETE) {
                return false
            } else {
                throw IllegalStateException("Parent transaction ${payload.transactionUuid} missing for tags")
            }
        if (isLocalOwnerRecord(targetTx.ownerId) && !p2pPreferences.isPartnerCanEditMyData()) return false

        if (change.operation == SyncChangeEntity.OP_DELETE) {
            database.tagDao().deleteItemTagsForTransaction(targetTx.id)
            database.tagDao().deleteTransactionTags(targetTx.id)
            return true
        }

        val parentIds = payload.transactionTags.map {
            resolveOrCreateTag(it, change.originDeviceId)
        }.toSet()
        database.tagDao().deleteTransactionTags(targetTx.id)
        if (parentIds.isNotEmpty()) {
            database.tagDao().insertTransactionTags(parentIds.map { TransactionTagEntity(targetTx.id, it) })
        }

        // Always clear existing item tags so removing item tags or un-splitting cleans stale links
        database.tagDao().deleteItemTagsForTransaction(targetTx.id)
        if (payload.itemTags.isNotEmpty()) {
            val localItems = database.transactionItemDao().getItemsForTransactionSync(targetTx.id).sortedBy { it.id }
            val refs = mutableListOf<TransactionItemTagEntity>()
            payload.itemTags.forEach { group ->
                val matchedItem = localItems.getOrNull(group.itemIndex)
                    ?: localItems.firstOrNull { it.name == group.itemName && it.amount.compareTo(group.itemAmount) == 0 }
                    ?: return@forEach
                group.tags.forEach { key ->
                    val tid = resolveOrCreateTag(key, change.originDeviceId)
                    refs.add(TransactionItemTagEntity(matchedItem.id, tid))
                }
            }
            if (refs.isNotEmpty()) {
                database.tagDao().insertTransactionItemTags(refs)
            }
        }
        return true
    }

    private suspend fun mergeBudgetScope(change: SyncChangePayload): Boolean {
        val payload = serializer.fromJson(change.payloadJson, BudgetScopeSyncPayload::class.java)
        val effectiveOwnerId = payload.budgetOwnerId.ifBlank { change.originDeviceId }
        val targetBudget = database.budgetDao().getAllBudgets().first().firstOrNull {
            it.name == payload.budgetName &&
                it.year == payload.budgetYear &&
                it.month == payload.budgetMonth &&
                (it.ownerId == effectiveOwnerId || (it.ownerId.isBlank() && isLocalOwnerRecord(effectiveOwnerId)))
        } ?: if (change.operation == SyncChangeEntity.OP_DELETE) {
            return false
        } else {
            throw IllegalStateException("Parent budget '${payload.budgetName}' missing for scope")
        }
        if (isLocalOwnerRecord(targetBudget.ownerId) && !p2pPreferences.isPartnerCanEditMyData()) return false

        database.budgetDao().updateBudget(
            targetBudget.copy(
                scopeMode = payload.scopeMode,
                netReimbursements = payload.netReimbursements
            )
        )
        database.budgetDao().deleteScopeCategoriesForBudget(targetBudget.id)
        database.budgetDao().deleteBudgetTagsForBudget(targetBudget.id)
        if (payload.categories.isNotEmpty()) {
            database.budgetDao().insertScopeCategories(
                payload.categories.map {
                    BudgetScopeCategoryEntity(
                        budgetId = targetBudget.id,
                        categoryName = it.categoryName,
                        subcategoryName = it.subcategoryName
                    )
                }
            )
        }
        if (payload.tags.isNotEmpty()) {
            val tagIds = payload.tags.map { resolveOrCreateTag(it, effectiveOwnerId) }.distinct()
            database.budgetDao().insertBudgetTags(tagIds.map { BudgetTagEntity(targetBudget.id, it) })
        }
        return true
    }

    private suspend fun mergeLedgerEntry(
        change: SyncChangePayload,
        existingByUuid: Map<String, TransactionEntity>
    ): Boolean {
        val payload = serializer.fromJson(change.payloadJson, PersonLedgerEntrySyncPayload::class.java)
        val existing = database.personLedgerDao().getEntryByUuid(payload.uuid)
        val isMyRecord = existing != null && isLocalOwnerRecord(existing.ownerId)
        if (change.operation == SyncChangeEntity.OP_DELETE) {
            if (existing != null) {
                if (isMyRecord && !p2pPreferences.isPartnerCanDeleteMyData()) return false
                if (toEpochMillis(payload.updatedAt) < toEpochMillis(existing.updatedAt)) return false
                database.personLedgerDao().deleteEntryById(existing.id)
                return true
            }
            return false
        }
        val owner = payload.ownerId.ifBlank { change.originDeviceId }
        if (isMyRecord && !p2pPreferences.isPartnerCanEditMyData()) return false
        val personId = resolveOrCreateTag(payload.personKey, owner)
        val tx = payload.transactionUuid?.let { uuid ->
            existingByUuid[uuid]
                ?: database.transactionDao().getTransactionByUuid(uuid)
                ?: throw IllegalStateException("Parent transaction $uuid missing for ledger entry ${payload.uuid}")
        }
        val itemId = if (tx != null && payload.itemIndex != null) {
            val items = database.transactionItemDao().getItemsForTransactionSync(tx.id).sortedBy { it.id }
            items.getOrNull(payload.itemIndex)?.id
                ?: payload.itemName?.let { n -> items.firstOrNull { it.name == n }?.id }
        } else null
        val settledId = payload.settledEntryUuid?.let { targetUuid ->
            database.personLedgerDao().getEntryByUuid(targetUuid)?.id
                ?: throw IllegalStateException("Settled ledger entry $targetUuid missing for settlement ${payload.uuid}")
        }

        if (existing == null) {
            database.personLedgerDao().insertEntry(
                PersonLedgerEntryEntity(
                    uuid = payload.uuid,
                    personTagId = personId,
                    transactionId = tx?.id,
                    transactionItemId = itemId,
                    direction = payload.direction,
                    amount = payload.amount.abs(),
                    currency = payload.currency,
                    settledEntryId = settledId,
                    note = payload.note,
                    dateTime = payload.dateTime,
                    ownerId = owner,
                    createdAt = payload.updatedAt,
                    updatedAt = payload.updatedAt
                )
            )
            return true
        } else if (toEpochMillis(payload.updatedAt) >= toEpochMillis(existing.updatedAt)) {
            database.personLedgerDao().updateEntry(
                existing.copy(
                    personTagId = personId,
                    transactionId = tx?.id,
                    transactionItemId = itemId,
                    direction = payload.direction,
                    amount = payload.amount.abs(),
                    currency = payload.currency,
                    settledEntryId = settledId,
                    note = payload.note,
                    dateTime = payload.dateTime,
                    updatedAt = payload.updatedAt
                )
            )
            return true
        }
        return false
    }

    private fun toEpochMillis(dateTime: LocalDateTime): Long {
        return dateTime.toInstant(ZoneOffset.UTC).toEpochMilli()
    }
}
