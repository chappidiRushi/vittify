package com.reddy.vittify.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "transaction_item_tags",
    primaryKeys = ["transaction_item_id", "tag_id"],
    foreignKeys = [
        ForeignKey(
            entity = TransactionItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["transaction_item_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tag_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["tag_id"])
    ]
)
data class TransactionItemTagEntity(
    @ColumnInfo(name = "transaction_item_id")
    val transactionItemId: Long,

    @ColumnInfo(name = "tag_id")
    val tagId: Long
)
