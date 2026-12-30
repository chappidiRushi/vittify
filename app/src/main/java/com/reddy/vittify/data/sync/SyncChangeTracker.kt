package com.reddy.vittify.data.sync

import android.util.Log
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.BudgetEntity
import com.reddy.vittify.data.database.entity.CardEntity
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.RuleEntity
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.database.entity.SubscriptionEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.sync.dao.SyncChangeDao
import com.reddy.vittify.data.sync.model.BudgetCategoryLimitsSyncPayload
import com.reddy.vittify.data.sync.model.BudgetScopeSyncPayload
import com.reddy.vittify.data.sync.model.PersonLedgerEntrySyncPayload
import com.reddy.vittify.data.sync.model.SubcategorySyncPayload
import com.reddy.vittify.data.sync.model.SyncChangeEntity
import com.reddy.vittify.data.sync.model.TagSyncPayload
import com.reddy.vittify.data.sync.model.TransactionItemsSyncPayload
import com.reddy.vittify.data.sync.model.TransactionTagsSyncPayload
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SyncChangeTracker @Inject constructor(
    private val syncChangeDao: SyncChangeDao,
    private val p2pPreferences: P2pSyncPreferencesRepository,
    private val serializer: SyncJsonSerializer
) {
    companion object {
        private const val TAG = "SyncChangeTracker"
    }

    private val scope = CoroutineScope(Dispatchers.IO)
    private val trackMutex = Mutex()
    private val _liveChangesFlow = MutableSharedFlow<SyncChangeEntity>(extraBufferCapacity = 64)
    val liveChangesFlow: SharedFlow<SyncChangeEntity> = _liveChangesFlow.asSharedFlow()

    fun trackTransaction(entity: TransactionEntity, operation: String) {
        val entityId = if (entity.uuid.isNotBlank()) entity.uuid else entity.id.toString()
        trackChange(SyncChangeEntity.TYPE_TRANSACTION, entityId, operation, entity)
    }

    fun trackCategory(entity: CategoryEntity, operation: String) {
        trackChange(SyncChangeEntity.TYPE_CATEGORY, entity.name, operation, entity)
    }

    fun trackAccount(entity: AccountBalanceEntity, operation: String) {
        trackChange(SyncChangeEntity.TYPE_ACCOUNT, entity.id, operation, entity)
    }

    fun trackBudget(entity: BudgetEntity, operation: String) {
        trackChange(SyncChangeEntity.TYPE_BUDGET, entity.id.toString(), operation, entity)
    }

    fun trackBudgetCategoryLimits(payload: BudgetCategoryLimitsSyncPayload, operation: String = SyncChangeEntity.OP_UPDATE) {
        val key = "${payload.budgetOwnerId}:${payload.budgetName}:${payload.budgetYear}:${payload.budgetMonth}"
        trackChange(SyncChangeEntity.TYPE_BUDGET_CATEGORY_LIMITS, key, operation, payload)
    }

    fun trackSubcategory(payload: SubcategorySyncPayload, operation: String) {
        trackChange(SyncChangeEntity.TYPE_SUBCATEGORY, "${payload.categoryName}:${payload.name}", operation, payload)
    }

    fun trackSubcategory(entity: SubcategoryEntity, categoryName: String, operation: String) {
        val payload = SubcategorySyncPayload(
            categoryName = categoryName,
            name = entity.name,
            iconResId = entity.iconResId,
            iconName = entity.iconName,
            color = entity.color,
            isSystem = entity.isSystem,
            defaultName = entity.defaultName,
            defaultIconResId = entity.defaultIconResId,
            defaultIconName = entity.defaultIconName,
            defaultColor = entity.defaultColor
        )
        trackSubcategory(payload, operation)
    }

    fun trackSubcategory(entity: SubcategoryEntity, operation: String) {
        trackChange(SyncChangeEntity.TYPE_SUBCATEGORY, "${entity.categoryId}:${entity.name}", operation, entity)
    }

    fun trackRule(entity: RuleEntity, operation: String) {
        trackChange(SyncChangeEntity.TYPE_RULE, entity.id.toString(), operation, entity)
    }

    fun trackCard(entity: CardEntity, operation: String) {
        val entityId = "${entity.bankName}:${entity.cardLast4}"
        trackChange(SyncChangeEntity.TYPE_CARD, entityId, operation, entity)
    }

    fun trackSubscription(entity: SubscriptionEntity, operation: String) {
        val entityId = entity.id.toString()
        trackChange(SyncChangeEntity.TYPE_SUBSCRIPTION, entityId, operation, entity)
    }

    fun trackTag(payload: TagSyncPayload, operation: String) {
        val key = "${payload.ownerId}:${payload.type.name}:${payload.normalizedName}"
        trackChange(SyncChangeEntity.TYPE_TAG, key, operation, payload)
    }

    fun trackTransactionItems(payload: TransactionItemsSyncPayload, operation: String = SyncChangeEntity.OP_UPDATE) {
        trackChange(SyncChangeEntity.TYPE_TRANSACTION_ITEMS, payload.transactionUuid, operation, payload)
    }

    fun trackTransactionTags(payload: TransactionTagsSyncPayload, operation: String = SyncChangeEntity.OP_UPDATE) {
        trackChange(SyncChangeEntity.TYPE_TRANSACTION_TAGS, payload.transactionUuid, operation, payload)
    }

    fun trackBudgetScope(payload: BudgetScopeSyncPayload, operation: String = SyncChangeEntity.OP_UPDATE) {
        val key = "${payload.budgetOwnerId}:${payload.budgetName}:${payload.budgetYear}:${payload.budgetMonth}"
        trackChange(SyncChangeEntity.TYPE_BUDGET_SCOPE, key, operation, payload)
    }

    fun trackLedgerEntry(payload: PersonLedgerEntrySyncPayload, operation: String) {
        trackChange(SyncChangeEntity.TYPE_LEDGER_ENTRY, payload.uuid, operation, payload)
    }

    private fun trackChange(entityType: String, entityId: String, operation: String, entityObject: Any) {
        if (!p2pPreferences.isSyncEnabled()) return

        val snapshotOriginDeviceId = p2pPreferences.getDeviceId()
        val snapshotJson = serializer.toJson(entityObject)
        val snapshotTimestamp = System.currentTimeMillis()
        scope.launch {
            trackMutex.withLock {
                try {
                    val change = SyncChangeEntity(
                        entityType = entityType,
                        entityId = entityId,
                        operation = operation,
                        payloadJson = snapshotJson,
                        timestamp = snapshotTimestamp,
                        originDeviceId = snapshotOriginDeviceId,
                        isSynced = false
                    )
                    val rowId = syncChangeDao.insertChange(change)
                    val savedChange = change.copy(id = rowId)
                    _liveChangesFlow.tryEmit(savedChange)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to track $operation on $entityType:$entityId", e)
                }
            }
        }
    }
}

