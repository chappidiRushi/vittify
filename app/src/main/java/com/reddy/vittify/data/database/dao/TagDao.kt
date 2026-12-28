package com.reddy.vittify.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.reddy.vittify.data.database.entity.TagEntity
import com.reddy.vittify.data.database.entity.TagType
import com.reddy.vittify.data.database.entity.TransactionItemTagEntity
import com.reddy.vittify.data.database.entity.TransactionTagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {

    // --- Tags / People ---
    @Query("SELECT * FROM tags ORDER BY is_archived ASC, type ASC, name COLLATE NOCASE ASC")
    fun getAllTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags ORDER BY is_archived ASC, type ASC, name COLLATE NOCASE ASC")
    suspend fun getAllTagsSync(): List<TagEntity>

    @Query("SELECT * FROM tags WHERE type = :type AND (:includeArchived = 1 OR is_archived = 0) ORDER BY is_archived ASC, name COLLATE NOCASE ASC")
    fun getTagsByType(type: TagType, includeArchived: Boolean = false): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags WHERE id = :id")
    suspend fun getTagById(id: Long): TagEntity?

    @Query("SELECT * FROM tags WHERE owner_id = :ownerId AND type = :type AND normalized_name = :normalizedName LIMIT 1")
    suspend fun findTagByNaturalKey(ownerId: String, type: TagType, normalizedName: String): TagEntity?

    @Query("SELECT * FROM tags WHERE type = :type AND normalized_name = :normalizedName LIMIT 1")
    suspend fun findAnyTagByNormalizedName(type: TagType, normalizedName: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTag(tag: TagEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTagIgnore(tag: TagEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTagReplace(tag: TagEntity): Long

    @Update
    suspend fun updateTag(tag: TagEntity)

    @Query("UPDATE tags SET is_archived = :archived, updated_at = :updatedAt WHERE id = :tagId")
    suspend fun setArchived(tagId: Long, archived: Boolean, updatedAt: java.time.LocalDateTime)

    @Query("DELETE FROM tags WHERE id = :tagId")
    suspend fun deleteTagById(tagId: Long)

    @Query("DELETE FROM tags")
    suspend fun deleteAllTags()

    @Query("DELETE FROM tags WHERE (owner_id != '' AND owner_id != :myDeviceId) AND (:partnerDeviceId = '' OR owner_id = :partnerDeviceId)")
    suspend fun deletePartnerTags(partnerDeviceId: String, myDeviceId: String): Int

    @Query("UPDATE tags SET owner_id = :newOwnerId WHERE owner_id IS NULL OR owner_id = ''")
    suspend fun updateOwnerIdForBlank(newOwnerId: String): Int

    // --- Transaction tags ---
    @Query("SELECT * FROM transaction_tags")
    fun getAllTransactionTags(): Flow<List<TransactionTagEntity>>

    @Query("SELECT * FROM transaction_tags")
    suspend fun getAllTransactionTagsSync(): List<TransactionTagEntity>

    @Query("SELECT tag_id FROM transaction_tags WHERE transaction_id = :transactionId")
    fun getTagIdsForTransaction(transactionId: Long): Flow<List<Long>>

    @Query("SELECT tag_id FROM transaction_tags WHERE transaction_id = :transactionId")
    suspend fun getTagIdsForTransactionSync(transactionId: Long): List<Long>

    @Query("SELECT t.* FROM tags t INNER JOIN transaction_tags tt ON t.id = tt.tag_id WHERE tt.transaction_id = :transactionId ORDER BY t.type ASC, t.name COLLATE NOCASE ASC")
    fun getTagsForTransaction(transactionId: Long): Flow<List<TagEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransactionTags(refs: List<TransactionTagEntity>)

    @Query("DELETE FROM transaction_tags WHERE transaction_id = :transactionId")
    suspend fun deleteTransactionTags(transactionId: Long)

    @Query("DELETE FROM transaction_tags WHERE transaction_id = :transactionId AND tag_id = :tagId")
    suspend fun deleteTransactionTag(transactionId: Long, tagId: Long)

    @Query("DELETE FROM transaction_tags")
    suspend fun deleteAllTransactionTags()

    // --- Transaction item tags ---
    @Query("SELECT * FROM transaction_item_tags")
    fun getAllTransactionItemTags(): Flow<List<TransactionItemTagEntity>>

    @Query("SELECT * FROM transaction_item_tags")
    suspend fun getAllTransactionItemTagsSync(): List<TransactionItemTagEntity>

    @Query("SELECT tag_id FROM transaction_item_tags WHERE transaction_item_id = :itemId")
    suspend fun getTagIdsForItemSync(itemId: Long): List<Long>

    @Query("SELECT tit.* FROM transaction_item_tags tit INNER JOIN transaction_items ti ON ti.id = tit.transaction_item_id WHERE ti.transaction_id = :transactionId")
    suspend fun getItemTagsForTransactionSync(transactionId: Long): List<TransactionItemTagEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransactionItemTags(refs: List<TransactionItemTagEntity>)

    @Query("DELETE FROM transaction_item_tags WHERE transaction_item_id = :itemId")
    suspend fun deleteItemTags(itemId: Long)

    @Query("DELETE FROM transaction_item_tags WHERE transaction_item_id IN (SELECT id FROM transaction_items WHERE transaction_id = :transactionId)")
    suspend fun deleteItemTagsForTransaction(transactionId: Long)

    @Query("DELETE FROM transaction_item_tags")
    suspend fun deleteAllTransactionItemTags()

    // --- Usage lookups ---
    @Query("SELECT b.name FROM budgets b INNER JOIN budget_tags bt ON b.id = bt.budget_id WHERE bt.tag_id = :tagId ORDER BY b.name COLLATE NOCASE ASC")
    suspend fun getBudgetNamesUsingTag(tagId: Long): List<String>

    @Query("SELECT COUNT(DISTINCT transaction_id) FROM transaction_tags WHERE tag_id = :tagId")
    suspend fun countTransactionsUsingTag(tagId: Long): Int
}
