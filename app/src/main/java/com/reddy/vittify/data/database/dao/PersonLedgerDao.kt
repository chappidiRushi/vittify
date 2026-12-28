package com.reddy.vittify.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.reddy.vittify.data.database.entity.PersonLedgerEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonLedgerDao {

    @Query("SELECT * FROM person_ledger_entries ORDER BY date_time DESC, id DESC")
    fun getAllEntries(): Flow<List<PersonLedgerEntryEntity>>

    @Query("SELECT * FROM person_ledger_entries ORDER BY date_time DESC, id DESC")
    suspend fun getAllEntriesSync(): List<PersonLedgerEntryEntity>

    @Query("SELECT * FROM person_ledger_entries WHERE person_tag_id = :personTagId ORDER BY date_time DESC, id DESC")
    fun getEntriesForPerson(personTagId: Long): Flow<List<PersonLedgerEntryEntity>>

    @Query("SELECT * FROM person_ledger_entries WHERE person_tag_id = :personTagId ORDER BY date_time DESC, id DESC")
    suspend fun getEntriesForPersonSync(personTagId: Long): List<PersonLedgerEntryEntity>

    @Query("SELECT * FROM person_ledger_entries WHERE transaction_id = :transactionId ORDER BY id ASC")
    fun getEntriesForTransaction(transactionId: Long): Flow<List<PersonLedgerEntryEntity>>

    @Query("SELECT * FROM person_ledger_entries WHERE transaction_id = :transactionId ORDER BY id ASC")
    suspend fun getEntriesForTransactionSync(transactionId: Long): List<PersonLedgerEntryEntity>

    @Query("SELECT * FROM person_ledger_entries WHERE id = :id")
    suspend fun getEntryById(id: Long): PersonLedgerEntryEntity?

    @Query("SELECT * FROM person_ledger_entries WHERE uuid = :uuid LIMIT 1")
    suspend fun getEntryByUuid(uuid: String): PersonLedgerEntryEntity?

    @Query("SELECT DISTINCT transaction_id FROM person_ledger_entries WHERE transaction_id IS NOT NULL AND direction IN ('SETTLEMENT_RECEIVED', 'SETTLEMENT_PAID')")
    fun getSettlementTransactionIds(): Flow<List<Long>>

    @Query("SELECT DISTINCT transaction_id FROM person_ledger_entries WHERE transaction_id IS NOT NULL AND direction IN ('SETTLEMENT_RECEIVED', 'SETTLEMENT_PAID')")
    suspend fun getSettlementTransactionIdsSync(): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entry: PersonLedgerEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntries(entries: List<PersonLedgerEntryEntity>)

    @Update
    suspend fun updateEntry(entry: PersonLedgerEntryEntity)

    @Query("DELETE FROM person_ledger_entries WHERE id = :id")
    suspend fun deleteEntryById(id: Long)

    @Query("DELETE FROM person_ledger_entries WHERE uuid = :uuid")
    suspend fun deleteEntryByUuid(uuid: String)

    @Query("DELETE FROM person_ledger_entries WHERE transaction_id = :transactionId AND direction IN ('LENT', 'BORROWED')")
    suspend fun deleteDebtEntriesForTransaction(transactionId: Long)

    @Query("DELETE FROM person_ledger_entries WHERE transaction_id = :transactionId")
    suspend fun deleteEntriesForTransaction(transactionId: Long)

    @Query("DELETE FROM person_ledger_entries WHERE transaction_item_id IN (SELECT id FROM transaction_items WHERE transaction_id = :transactionId)")
    suspend fun deleteEntriesForTransactionItems(transactionId: Long)

    @Query("DELETE FROM person_ledger_entries")
    suspend fun deleteAllEntries()

    @Query("DELETE FROM person_ledger_entries WHERE (owner_id != '' AND owner_id != :myDeviceId) AND (:partnerDeviceId = '' OR owner_id = :partnerDeviceId)")
    suspend fun deletePartnerEntries(partnerDeviceId: String, myDeviceId: String): Int

    @Query("UPDATE person_ledger_entries SET owner_id = :newOwnerId WHERE owner_id IS NULL OR owner_id = ''")
    suspend fun updateOwnerIdForBlank(newOwnerId: String): Int
}
