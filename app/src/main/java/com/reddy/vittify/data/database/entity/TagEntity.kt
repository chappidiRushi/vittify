package com.reddy.vittify.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDateTime
import java.util.Locale

enum class TagType {
    TAG,
    PERSON
}

enum class BudgetScopeMode {
    ALL,
    FILTERED
}

enum class LedgerDirection {
    LENT,
    BORROWED,
    SETTLEMENT_RECEIVED,
    SETTLEMENT_PAID
}

/**
 * Shared label entity representing both event/topic tags ([TagType.TAG]) and
 * people/family members ([TagType.PERSON]).
 */
@Entity(
    tableName = "tags",
    indices = [
        Index(
            value = ["owner_id", "type", "normalized_name"],
            unique = true
        )
    ]
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "normalized_name")
    val normalizedName: String = normalize(name),

    @ColumnInfo(name = "type", defaultValue = "TAG")
    val type: TagType = TagType.TAG,

    @ColumnInfo(name = "color", defaultValue = "#4CAF50")
    val color: String = "#4CAF50",

    @ColumnInfo(name = "icon_name", defaultValue = "")
    val iconName: String = "",

    @ColumnInfo(name = "is_archived", defaultValue = "0")
    val isArchived: Boolean = false,

    @ColumnInfo(name = "owner_id", defaultValue = "")
    val ownerId: String = "",

    @ColumnInfo(name = "created_at")
    val createdAt: LocalDateTime = LocalDateTime.now(),

    @ColumnInfo(name = "updated_at")
    val updatedAt: LocalDateTime = LocalDateTime.now()
) {
    companion object {
        fun normalize(raw: String): String = raw.trim().lowercase(Locale.ROOT)
    }
}
