package com.reddy.vittify.data.sync.model

import com.reddy.vittify.data.database.entity.BudgetScopeMode
import com.reddy.vittify.data.database.entity.LedgerDirection
import com.reddy.vittify.data.database.entity.TagType
import java.math.BigDecimal
import java.time.LocalDateTime

data class TagNaturalKey(
    val ownerId: String,
    val type: TagType,
    val normalizedName: String
)

data class TagSyncPayload(
    val ownerId: String,
    val name: String,
    val normalizedName: String,
    val type: TagType,
    val color: String,
    val iconName: String,
    val isArchived: Boolean,
    val updatedAt: LocalDateTime = LocalDateTime.now()
)

data class TransactionItemSyncItem(
    val name: String,
    val amount: BigDecimal,
    val category: String,
    val subcategory: String? = null
)

data class TransactionItemsSyncPayload(
    val transactionUuid: String,
    val items: List<TransactionItemSyncItem>
)

data class TransactionItemTagSyncGroup(
    val itemIndex: Int,
    val itemName: String,
    val itemAmount: BigDecimal,
    val tags: List<TagNaturalKey>
)

data class TransactionTagsSyncPayload(
    val transactionUuid: String,
    val transactionTags: List<TagNaturalKey>,
    val itemTags: List<TransactionItemTagSyncGroup> = emptyList()
)

data class BudgetScopeCategorySyncItem(
    val categoryName: String,
    val subcategoryName: String = ""
)

data class BudgetScopeSyncPayload(
    val budgetOwnerId: String,
    val budgetName: String,
    val budgetYear: Int,
    val budgetMonth: Int,
    val scopeMode: BudgetScopeMode,
    val netReimbursements: Boolean,
    val categories: List<BudgetScopeCategorySyncItem>,
    val tags: List<TagNaturalKey>
)

data class PersonLedgerEntrySyncPayload(
    val uuid: String,
    val ownerId: String,
    val personKey: TagNaturalKey,
    val transactionUuid: String? = null,
    val itemIndex: Int? = null,
    val itemName: String? = null,
    val direction: LedgerDirection,
    val amount: BigDecimal,
    val currency: String,
    val settledEntryUuid: String? = null,
    val note: String? = null,
    val dateTime: LocalDateTime,
    val updatedAt: LocalDateTime
)
