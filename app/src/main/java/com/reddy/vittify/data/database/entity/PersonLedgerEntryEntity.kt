package com.reddy.vittify.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.UUID

/**
 * Tracks money lent to, borrowed from, or settled with a [TagType.PERSON] tag.
 *
 * Balance per person:
 * - They owe you: sum(LENT) - sum(SETTLEMENT_RECEIVED)
 * - You owe them: sum(BORROWED) - sum(SETTLEMENT_PAID)
 * - Net balance: (LENT - SETTLEMENT_RECEIVED) - (BORROWED - SETTLEMENT_PAID)
 */
@Entity(
    tableName = "person_ledger_entries",
    foreignKeys = [
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["person_tag_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transaction_id"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = TransactionItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["transaction_item_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["uuid"], unique = true),
        Index(value = ["person_tag_id"]),
        Index(value = ["transaction_id"]),
        Index(value = ["transaction_item_id"])
    ]
)
data class PersonLedgerEntryEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    @ColumnInfo(name = "uuid", defaultValue = "")
    val uuid: String = UUID.randomUUID().toString(),

    @ColumnInfo(name = "person_tag_id")
    val personTagId: Long,

    @ColumnInfo(name = "transaction_id")
    val transactionId: Long? = null,

    @ColumnInfo(name = "transaction_item_id")
    val transactionItemId: Long? = null,

    @ColumnInfo(name = "direction", defaultValue = "LENT")
    val direction: LedgerDirection = LedgerDirection.LENT,

    @ColumnInfo(name = "amount")
    val amount: BigDecimal,

    @ColumnInfo(name = "currency", defaultValue = "INR")
    val currency: String = "INR",

    @ColumnInfo(name = "settled_entry_id")
    val settledEntryId: Long? = null,

    @ColumnInfo(name = "note")
    val note: String? = null,

    @ColumnInfo(name = "date_time")
    val dateTime: LocalDateTime = LocalDateTime.now(),

    @ColumnInfo(name = "owner_id", defaultValue = "")
    val ownerId: String = "",

    @ColumnInfo(name = "created_at")
    val createdAt: LocalDateTime = LocalDateTime.now(),

    @ColumnInfo(name = "updated_at")
    val updatedAt: LocalDateTime = LocalDateTime.now()
)
