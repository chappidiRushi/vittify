package com.reddy.vittify.data.sync.model

import java.math.BigDecimal

/**
 * Sync payload replacing all category limits for a budget identified by its natural key
 * (ownerId + name + year + month) so cross-device auto-generated IDs never diverge.
 */
data class BudgetCategoryLimitsSyncPayload(
    val budgetOwnerId: String,
    val budgetName: String,
    val budgetYear: Int,
    val budgetMonth: Int,
    val limits: List<BudgetCategoryLimitSyncItem>
)

data class BudgetCategoryLimitSyncItem(
    val categoryName: String,
    val limitAmount: BigDecimal
)
