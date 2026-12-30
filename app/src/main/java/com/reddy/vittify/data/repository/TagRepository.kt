package com.reddy.vittify.data.repository

import androidx.room.withTransaction
import com.reddy.vittify.data.database.VittifyDatabase
import com.reddy.vittify.data.database.dao.TagDao
import com.reddy.vittify.data.database.dao.TransactionDao
import com.reddy.vittify.data.database.dao.TransactionItemDao
import com.reddy.vittify.data.database.entity.TagEntity
import com.reddy.vittify.data.database.entity.TagType
import com.reddy.vittify.data.database.entity.TransactionItemTagEntity
import com.reddy.vittify.data.database.entity.TransactionTagEntity
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.SyncChangeTracker
import com.reddy.vittify.data.sync.model.SyncChangeEntity
import com.reddy.vittify.data.sync.model.TagNaturalKey
import com.reddy.vittify.data.sync.model.TagSyncPayload
import com.reddy.vittify.data.sync.model.TransactionItemTagSyncGroup
import com.reddy.vittify.data.sync.model.TransactionTagsSyncPayload
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

data class TransactionTagMaps(
    val tagsById: Map<Long, TagEntity> = emptyMap(),
    val txTagIds: Map<Long, Set<Long>> = emptyMap(),
    val itemTagIds: Map<Long, Set<Long>> = emptyMap()
)

@Singleton
class TagRepository @Inject constructor(
    private val database: VittifyDatabase,
    private val tagDao: TagDao,
    private val transactionDao: TransactionDao,
    private val transactionItemDao: TransactionItemDao,
    private val p2pPreferences: dagger.Lazy<P2pSyncPreferencesRepository>? = null,
    private val syncChangeTracker: dagger.Lazy<SyncChangeTracker>? = null
) {

    fun getAllTags(): Flow<List<TagEntity>> = tagDao.getAllTags()

    suspend fun getAllTagsSync(): List<TagEntity> = tagDao.getAllTagsSync()

    fun getTagsByType(type: TagType, includeArchived: Boolean = false): Flow<List<TagEntity>> =
        tagDao.getTagsByType(type, includeArchived)

    fun getActiveTags(type: TagType): Flow<List<TagEntity>> =
        tagDao.getTagsByType(type, includeArchived = false)

    suspend fun getTagById(id: Long): TagEntity? = tagDao.getTagById(id)

    fun getAllTransactionTags(): Flow<List<TransactionTagEntity>> = tagDao.getAllTransactionTags()

    fun getAllTransactionItemTags(): Flow<List<TransactionItemTagEntity>> =
        tagDao.getAllTransactionItemTags()

    fun getTagsForTransaction(transactionId: Long): Flow<List<TagEntity>> =
        tagDao.getTagsForTransaction(transactionId)

    suspend fun getTagIdsForTransactionSync(transactionId: Long): List<Long> =
        tagDao.getTagIdsForTransactionSync(transactionId)

    suspend fun getItemTagsMapForTransactionSync(transactionId: Long): Map<Long, Set<Long>> {
        return tagDao.getItemTagsForTransactionSync(transactionId)
            .groupBy { it.transactionItemId }
            .mapValues { (_, refs) -> refs.map { it.tagId }.toSet() }
    }

    fun observeTagMaps(): Flow<TransactionTagMaps> {
        return combine(
            tagDao.getAllTags(),
            tagDao.getAllTransactionTags(),
            tagDao.getAllTransactionItemTags()
        ) { tags, txTags, itemTags ->
            TransactionTagMaps(
                tagsById = tags.associateBy { it.id },
                txTagIds = txTags.groupBy { it.transactionId }
                    .mapValues { (_, list) -> list.map { it.tagId }.toSet() },
                itemTagIds = itemTags.groupBy { it.transactionItemId }
                    .mapValues { (_, list) -> list.map { it.tagId }.toSet() }
            )
        }
    }

    suspend fun createTag(
        name: String,
        type: TagType,
        color: String = defaultColorForType(type),
        iconName: String = ""
    ): Result<TagEntity> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Name cannot be empty"))
        }
        val normalized = TagEntity.normalize(trimmed)
        val ownerId = p2pPreferences?.get()?.getDeviceId() ?: ""
        val existing = tagDao.findTagByNaturalKey(ownerId, type, normalized)
            ?: tagDao.findTagByNaturalKey("", type, normalized)
        if (existing != null) {
            return Result.failure(
                IllegalStateException(
                    if (existing.isArchived) {
                        "\"${existing.name}\" already exists in archived ${if (type == TagType.PERSON) "people" else "tags"}"
                    } else {
                        "\"${existing.name}\" already exists"
                    }
                )
            )
        }
        val now = LocalDateTime.now()
        val entity = TagEntity(
            name = trimmed,
            normalizedName = normalized,
            type = type,
            color = color,
            iconName = iconName,
            isArchived = false,
            ownerId = ownerId,
            createdAt = now,
            updatedAt = now
        )
        val id = tagDao.insertTag(entity)
        val saved = entity.copy(id = id)
        trackTag(saved, SyncChangeEntity.OP_INSERT)
        return Result.success(saved)
    }

    /**
     * Returns an existing tag (case-insensitive) or creates a new one if absent.
     * Useful for inline quick-create and automatic rules.
     */
    suspend fun getOrCreateTag(
        name: String,
        type: TagType,
        color: String = defaultColorForType(type),
        ownerIdOverride: String? = null
    ): TagEntity? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val normalized = TagEntity.normalize(trimmed)
        val ownerId = ownerIdOverride ?: (p2pPreferences?.get()?.getDeviceId() ?: "")
        val partnerId = p2pPreferences?.get()?.getPartnerUserId()
        val existing = tagDao.findTagByNaturalKey(ownerId, type, normalized)
            ?: tagDao.findTagByNaturalKey("", type, normalized)
            ?: if (ownerIdOverride != null) {
                tagDao.findAnyTagByNormalizedName(type, normalized)
                    ?.takeIf { it.ownerId == ownerIdOverride }
            } else {
                tagDao.findAnyTagByNormalizedName(type, normalized)
                    ?.takeIf {
                        com.reddy.vittify.data.sync.model.isLocalOwnerRecord(
                            ownerId = it.ownerId,
                            myDeviceId = ownerId,
                            partnerDeviceId = partnerId
                        )
                    }
            }
        if (existing != null) {
            if (existing.isArchived) {
                val restored = existing.copy(isArchived = false, updatedAt = LocalDateTime.now())
                tagDao.updateTag(restored)
                trackTag(restored, SyncChangeEntity.OP_UPDATE)
                return restored
            }
            return existing
        }
        val now = LocalDateTime.now()
        val entity = TagEntity(
            name = trimmed,
            normalizedName = normalized,
            type = type,
            color = color,
            isArchived = false,
            ownerId = ownerId,
            createdAt = now,
            updatedAt = now
        )
        val id = tagDao.insertTag(entity)
        val saved = entity.copy(id = id)
        trackTag(saved, SyncChangeEntity.OP_INSERT)
        return saved
    }

    suspend fun updateTag(tag: TagEntity): Result<TagEntity> {
        val trimmed = tag.name.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Name cannot be empty"))
        }
        val normalized = TagEntity.normalize(trimmed)
        val conflict = tagDao.findTagByNaturalKey(tag.ownerId, tag.type, normalized)
        if (conflict != null && conflict.id != tag.id) {
            return Result.failure(IllegalStateException("Another entry named \"${conflict.name}\" already exists"))
        }
        val updated = tag.copy(
            name = trimmed,
            normalizedName = normalized,
            updatedAt = LocalDateTime.now()
        )
        tagDao.updateTag(updated)
        trackTag(updated, SyncChangeEntity.OP_UPDATE)
        return Result.success(updated)
    }

    suspend fun setArchived(tagId: Long, archived: Boolean) {
        val existing = tagDao.getTagById(tagId) ?: return
        val updated = existing.copy(isArchived = archived, updatedAt = LocalDateTime.now())
        tagDao.updateTag(updated)
        trackTag(updated, SyncChangeEntity.OP_UPDATE)
    }

    suspend fun getBudgetNamesUsingTag(tagId: Long): List<String> =
        tagDao.getBudgetNamesUsingTag(tagId)

    suspend fun countTransactionsUsingTag(tagId: Long): Int =
        tagDao.countTransactionsUsingTag(tagId)

    suspend fun deleteTag(tagId: Long) {
        val existing = tagDao.getTagById(tagId) ?: return
        tagDao.deleteTagById(tagId)
        trackTag(existing, SyncChangeEntity.OP_DELETE)
    }

    suspend fun deleteAllTags() {
        tagDao.deleteAllTransactionItemTags()
        tagDao.deleteAllTransactionTags()
        tagDao.deleteAllTags()
    }

    /**
     * Replaces parent tags for an unsplit transaction (or sets baseline tags on a transaction
     * before split items are created).
     */
    suspend fun replaceTransactionTags(transactionId: Long, tagIds: Set<Long>, syncChange: Boolean = true) {
        database.withTransaction {
            tagDao.deleteTransactionTags(transactionId)
            if (tagIds.isNotEmpty()) {
                tagDao.insertTransactionTags(tagIds.map { TransactionTagEntity(transactionId, it) })
            }
        }
        if (syncChange) {
            trackTransactionTagsSnapshot(transactionId)
        }
    }

    /**
     * Replaces tags for all items of a split transaction and keeps parent `transaction_tags`
     * synchronized as the union of its items' tags.
     */
    suspend fun replaceSplitTransactionTags(
        transactionId: Long,
        itemTagIdsByItemId: Map<Long, Set<Long>>,
        fallbackParentTagIds: Set<Long> = emptySet(),
        syncChange: Boolean = true
    ) {
        database.withTransaction {
            tagDao.deleteItemTagsForTransaction(transactionId)
            val allUnion = mutableSetOf<Long>()
            if (itemTagIdsByItemId.isNotEmpty()) {
                val refs = mutableListOf<TransactionItemTagEntity>()
                itemTagIdsByItemId.forEach { (itemId, tags) ->
                    tags.forEach { tagId ->
                        refs.add(TransactionItemTagEntity(itemId, tagId))
                        allUnion.add(tagId)
                    }
                }
                if (refs.isNotEmpty()) {
                    tagDao.insertTransactionItemTags(refs)
                }
            } else {
                allUnion.addAll(fallbackParentTagIds)
            }
            tagDao.deleteTransactionTags(transactionId)
            if (allUnion.isNotEmpty()) {
                tagDao.insertTransactionTags(allUnion.map { TransactionTagEntity(transactionId, it) })
            }
        }
        if (syncChange) {
            trackTransactionTagsSnapshot(transactionId)
        }
    }

    /**
     * Replaces tags for one line item and recomputes the parent transaction's union tag set.
     */
    suspend fun replaceItemTags(transactionId: Long, itemId: Long, tagIds: Set<Long>, syncChange: Boolean = true) {
        database.withTransaction {
            tagDao.deleteItemTags(itemId)
            if (tagIds.isNotEmpty()) {
                tagDao.insertTransactionItemTags(tagIds.map { TransactionItemTagEntity(itemId, it) })
            }
            val union = tagDao.getItemTagsForTransactionSync(transactionId).map { it.tagId }.toSet()
            tagDao.deleteTransactionTags(transactionId)
            if (union.isNotEmpty()) {
                tagDao.insertTransactionTags(union.map { TransactionTagEntity(transactionId, it) })
            }
        }
        if (syncChange) {
            trackTransactionTagsSnapshot(transactionId)
        }
    }

    suspend fun addTagsById(transactionId: Long, addTagIds: Set<Long>, removeTagIds: Set<Long> = emptySet()) {
        if (addTagIds.isEmpty() && removeTagIds.isEmpty()) return
        val items = transactionItemDao.getItemsForTransactionSync(transactionId)
        if (items.isNotEmpty()) {
            val currentMap = getItemTagsMapForTransactionSync(transactionId).toMutableMap()
            items.forEach { item ->
                val updated = (currentMap[item.id].orEmpty() - removeTagIds) + addTagIds
                currentMap[item.id] = updated
            }
            replaceSplitTransactionTags(transactionId, currentMap)
        } else {
            val current = tagDao.getTagIdsForTransactionSync(transactionId).toSet()
            val updated = (current - removeTagIds) + addTagIds
            replaceTransactionTags(transactionId, updated)
        }
    }

    suspend fun trackTransactionTagsSnapshot(transactionId: Long) {
        val tracker = syncChangeTracker?.get() ?: return
        val tx = transactionDao.getTransactionById(transactionId) ?: return
        if (tx.uuid.isBlank()) return
        val tagsById = tagDao.getAllTagsSync().associateBy { it.id }
        val fallbackOwner = tx.ownerId.ifBlank { p2pPreferences?.get()?.getDeviceId() ?: "" }

        fun toKey(tagId: Long): TagNaturalKey? {
            val tag = tagsById[tagId] ?: return null
            return TagNaturalKey(
                ownerId = tag.ownerId.ifBlank { fallbackOwner },
                type = tag.type,
                normalizedName = tag.normalizedName
            )
        }

        val txTagKeys = tagDao.getTagIdsForTransactionSync(transactionId).mapNotNull(::toKey)
        val items = transactionItemDao.getItemsForTransactionSync(transactionId).sortedBy { it.id }
        val itemTagsByItemId = getItemTagsMapForTransactionSync(transactionId)
        val itemGroups = items.mapIndexed { idx, item ->
            TransactionItemTagSyncGroup(
                itemIndex = idx,
                itemName = item.name,
                itemAmount = item.amount,
                tags = itemTagsByItemId[item.id].orEmpty().mapNotNull(::toKey)
            )
        }

        tracker.trackTransactionTags(
            TransactionTagsSyncPayload(
                transactionUuid = tx.uuid,
                transactionTags = txTagKeys,
                itemTags = itemGroups
            )
        )
    }

    private fun trackTag(tag: TagEntity, operation: String) {
        val tracker = syncChangeTracker?.get() ?: return
        val ownerId = tag.ownerId.ifBlank { p2pPreferences?.get()?.getDeviceId() ?: "" }
        tracker.trackTag(
            TagSyncPayload(
                ownerId = ownerId,
                name = tag.name,
                normalizedName = tag.normalizedName,
                type = tag.type,
                color = tag.color,
                iconName = tag.iconName,
                isArchived = tag.isArchived,
                updatedAt = tag.updatedAt
            ),
            operation = operation
        )
    }

    companion object {
        private val TAG_COLORS = listOf("#7C4DFF", "#00897B", "#F57C00", "#1E88E5", "#D81B60", "#43A047")
        private val PERSON_COLORS = listOf("#1E88E5", "#8E24AA", "#E53935", "#00897B", "#FB8C00", "#3949AB")

        fun defaultColorForType(type: TagType, seed: Int = 0): String {
            val palette = if (type == TagType.PERSON) PERSON_COLORS else TAG_COLORS
            return palette[seed.mod(palette.size)]
        }
    }
}
