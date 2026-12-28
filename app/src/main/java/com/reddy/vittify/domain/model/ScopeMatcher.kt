package com.reddy.vittify.domain.model

import com.reddy.vittify.data.database.entity.BudgetScopeCategoryEntity
import com.reddy.vittify.data.database.entity.BudgetScopeMode
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionItemEntity
import java.math.BigDecimal

/**
 * Shared matching criteria for scoped budgets.
 * - Multiple values inside the same field match with OR.
 * - Values across different fields (categories, tags, people) match with AND.
 */
data class ScopeFilter(
    val scopeMode: BudgetScopeMode = BudgetScopeMode.ALL,
    val categories: List<BudgetScopeCategoryEntity> = emptyList(),
    val eventTagIds: Set<Long> = emptySet(),
    val personTagIds: Set<Long> = emptySet()
) {
    val isEmptyFiltered: Boolean
        get() = scopeMode == BudgetScopeMode.FILTERED &&
            categories.isEmpty() &&
            eventTagIds.isEmpty() &&
            personTagIds.isEmpty()
}

data class ScopeMatchResult(
    val matches: Boolean,
    val matchedAmount: BigDecimal,
    val matchedItems: List<TransactionItemEntity>,
    val categoryAmounts: Map<String, BigDecimal>
)

object ScopeMatcher {

    fun matchesCategoryScope(
        category: String,
        subcategory: String?,
        scopes: List<BudgetScopeCategoryEntity>
    ): Boolean {
        if (scopes.isEmpty()) return true
        val normSub = subcategory?.trim().orEmpty()
        return scopes.any { scope ->
            scope.categoryName.equals(category.trim(), ignoreCase = true) &&
                (scope.subcategoryName.isBlank() || scope.subcategoryName.equals(normSub, ignoreCase = true))
        }
    }

    fun matchesTagAndCategory(
        category: String,
        subcategory: String?,
        assignedTagIds: Set<Long>,
        filter: ScopeFilter
    ): Boolean {
        if (filter.scopeMode == BudgetScopeMode.ALL) return true
        if (filter.isEmptyFiltered) return false

        val categoryMatch = matchesCategoryScope(category, subcategory, filter.categories)
        val eventMatch = filter.eventTagIds.isEmpty() || assignedTagIds.any { it in filter.eventTagIds }
        val personMatch = filter.personTagIds.isEmpty() || assignedTagIds.any { it in filter.personTagIds }
        return categoryMatch && eventMatch && personMatch
    }

    /**
     * Evaluates a transaction (and its split line items, if any) against [filter].
     * When [items] is non-empty, each item is evaluated using its own category/subcategory
     * and item-level tag IDs from [itemTagIds].
     */
    suspend fun evaluateTransaction(
        transaction: TransactionEntity,
        items: List<TransactionItemEntity>,
        txTagIds: Set<Long>,
        itemTagIds: Map<Long, Set<Long>>,
        filter: ScopeFilter,
        convertAmount: suspend (BigDecimal) -> BigDecimal = { it }
    ): ScopeMatchResult {
        if (filter.isEmptyFiltered) {
            return ScopeMatchResult(
                matches = false,
                matchedAmount = BigDecimal.ZERO,
                matchedItems = emptyList(),
                categoryAmounts = emptyMap()
            )
        }

        if (items.isEmpty()) {
            val isMatch = matchesTagAndCategory(
                category = transaction.category,
                subcategory = transaction.subcategory,
                assignedTagIds = txTagIds,
                filter = filter
            )
            if (!isMatch) {
                return ScopeMatchResult(false, BigDecimal.ZERO, emptyList(), emptyMap())
            }
            val amt = convertAmount(transaction.amount)
            return ScopeMatchResult(
                matches = true,
                matchedAmount = amt,
                matchedItems = emptyList(),
                categoryAmounts = mapOf(transaction.category to amt)
            )
        }

        var total = BigDecimal.ZERO
        val matchedItems = mutableListOf<TransactionItemEntity>()
        val categoryTotals = mutableMapOf<String, BigDecimal>()
        for (item in items) {
            val tagsForItem = itemTagIds[item.id].orEmpty()
            val isMatch = matchesTagAndCategory(
                category = item.category,
                subcategory = item.subcategory,
                assignedTagIds = tagsForItem,
                filter = filter
            )
            if (isMatch) {
                val amt = convertAmount(item.amount)
                total += amt
                matchedItems.add(item)
                categoryTotals[item.category] = (categoryTotals[item.category] ?: BigDecimal.ZERO) + amt
            }
        }
        return ScopeMatchResult(
            matches = matchedItems.isNotEmpty(),
            matchedAmount = total,
            matchedItems = matchedItems,
            categoryAmounts = categoryTotals
        )
    }

    /**
     * Amount attributable specifically to [tagId] on a single transaction.
     * Split items use per-item tag assignment so only matching items count.
     */
    suspend fun amountForTag(
        transaction: TransactionEntity,
        items: List<TransactionItemEntity>,
        txTagIds: Set<Long>,
        itemTagIds: Map<Long, Set<Long>>,
        tagId: Long,
        convertAmount: suspend (BigDecimal) -> BigDecimal = { it }
    ): BigDecimal? {
        if (items.isEmpty()) {
            return if (tagId in txTagIds) convertAmount(transaction.amount) else null
        }
        var sum = BigDecimal.ZERO
        var anyMatched = false
        for (item in items) {
            if (tagId in itemTagIds[item.id].orEmpty()) {
                sum += convertAmount(item.amount)
                anyMatched = true
            }
        }
        return if (anyMatched) sum else null
    }
}
