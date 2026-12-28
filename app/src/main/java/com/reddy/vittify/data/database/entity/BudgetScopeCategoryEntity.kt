package com.reddy.vittify.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "budget_scope_categories",
    foreignKeys = [
        ForeignKey(
            entity = BudgetEntity::class,
            parentColumns = ["id"],
            childColumns = ["budget_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["budget_id"]),
        Index(value = ["budget_id", "category_name", "subcategory_name"], unique = true)
    ]
)
data class BudgetScopeCategoryEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    @ColumnInfo(name = "budget_id")
    val budgetId: Long,

    @ColumnInfo(name = "category_name")
    val categoryName: String,

    /** Empty string sentinel matches the entire category cleanly under SQLite unique index. */
    @ColumnInfo(name = "subcategory_name", defaultValue = "")
    val subcategoryName: String = ""
)
