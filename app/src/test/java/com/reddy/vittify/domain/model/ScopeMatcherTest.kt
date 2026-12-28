package com.reddy.vittify.domain.model

import com.reddy.vittify.data.database.entity.BudgetScopeCategoryEntity
import com.reddy.vittify.data.database.entity.BudgetScopeMode
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionItemEntity
import com.reddy.vittify.data.database.entity.TransactionType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDateTime

class ScopeMatcherTest {

    private val tagPregnancy = 1L
    private val tagWedding = 2L
    private val personWife = 10L
    private val personMom = 11L

    private fun tx(
        id: Long = 1L,
        amount: String = "1000.00",
        category: String = "Healthcare",
        subcategory: String? = "Hospital"
    ) = TransactionEntity(
        id = id,
        amount = BigDecimal(amount),
        merchantName = "Apollo",
        category = category,
        subcategory = subcategory,
        transactionType = TransactionType.EXPENSE,
        dateTime = LocalDateTime.of(2026, 6, 15, 10, 0)
    )

    @Test
    fun allModeMatchesEverything() = runTest {
        val result = ScopeMatcher.evaluateTransaction(
            transaction = tx(amount = "500.00"),
            items = emptyList(),
            txTagIds = emptySet(),
            itemTagIds = emptyMap(),
            filter = ScopeFilter(scopeMode = BudgetScopeMode.ALL)
        )
        assertTrue(result.matches)
        assertEquals(0, result.matchedAmount.compareTo(BigDecimal("500.00")))
    }

    @Test
    fun emptyFilteredScopeMatchesNothing() = runTest {
        val filter = ScopeFilter(scopeMode = BudgetScopeMode.FILTERED)
        assertTrue(filter.isEmptyFiltered)

        val result = ScopeMatcher.evaluateTransaction(
            transaction = tx(amount = "500.00"),
            items = emptyList(),
            txTagIds = setOf(tagPregnancy, personWife),
            itemTagIds = emptyMap(),
            filter = filter
        )
        assertFalse(result.matches)
        assertEquals(0, result.matchedAmount.compareTo(BigDecimal.ZERO))
    }

    @Test
    fun orWithinSameField_andAcrossFields() = runTest {
        val filter = ScopeFilter(
            scopeMode = BudgetScopeMode.FILTERED,
            categories = listOf(
                BudgetScopeCategoryEntity(budgetId = 1, categoryName = "Healthcare", subcategoryName = ""),
                BudgetScopeCategoryEntity(budgetId = 1, categoryName = "Shopping", subcategoryName = "Baby")
            ),
            eventTagIds = setOf(tagPregnancy, tagWedding),
            personTagIds = setOf(personWife, personMom)
        )

        val match = ScopeMatcher.evaluateTransaction(
            transaction = tx(category = "Shopping", subcategory = "Baby"),
            items = emptyList(),
            txTagIds = setOf(tagPregnancy, personMom),
            itemTagIds = emptyMap(),
            filter = filter
        )
        assertTrue(match.matches)

        val wrongPerson = ScopeMatcher.evaluateTransaction(
            transaction = tx(category = "Healthcare", subcategory = "Hospital"),
            items = emptyList(),
            txTagIds = setOf(tagPregnancy),
            itemTagIds = emptyMap(),
            filter = filter
        )
        assertFalse(wrongPerson.matches)

        val wrongSubcategory = ScopeMatcher.evaluateTransaction(
            transaction = tx(category = "Shopping", subcategory = "Clothing"),
            items = emptyList(),
            txTagIds = setOf(tagPregnancy, personWife),
            itemTagIds = emptyMap(),
            filter = filter
        )
        assertFalse(wrongSubcategory.matches)
    }

    @Test
    fun splitReceiptCountsOnlyMatchingItemShare() = runTest {
        val parent = tx(id = 42L, amount = "2000.00", category = "Healthcare", subcategory = "Pharmacy")
        val itemWife = TransactionItemEntity(
            id = 100L,
            transactionId = 42L,
            name = "Prenatal vitamins",
            amount = BigDecimal("1200.00"),
            category = "Healthcare",
            subcategory = "Pharmacy"
        )
        val itemOther = TransactionItemEntity(
            id = 101L,
            transactionId = 42L,
            name = "Household items",
            amount = BigDecimal("800.00"),
            category = "Shopping",
            subcategory = "Home"
        )
        val itemTags = mapOf(
            100L to setOf(tagPregnancy, personWife),
            101L to emptySet()
        )
        val parentUnion = setOf(tagPregnancy, personWife)

        val pregnancyResult = ScopeMatcher.evaluateTransaction(
            transaction = parent,
            items = listOf(itemWife, itemOther),
            txTagIds = parentUnion,
            itemTagIds = itemTags,
            filter = ScopeFilter(
                scopeMode = BudgetScopeMode.FILTERED,
                eventTagIds = setOf(tagPregnancy)
            )
        )
        assertTrue(pregnancyResult.matches)
        assertEquals(0, pregnancyResult.matchedAmount.compareTo(BigDecimal("1200.00")))
        assertEquals(listOf(itemWife), pregnancyResult.matchedItems)

        val momResult = ScopeMatcher.evaluateTransaction(
            transaction = parent,
            items = listOf(itemWife, itemOther),
            txTagIds = parentUnion,
            itemTagIds = itemTags,
            filter = ScopeFilter(
                scopeMode = BudgetScopeMode.FILTERED,
                personTagIds = setOf(personMom)
            )
        )
        assertFalse(momResult.matches)
        assertEquals(0, momResult.matchedAmount.compareTo(BigDecimal.ZERO))

        assertEquals(
            0,
            ScopeMatcher.amountForTag(parent, listOf(itemWife, itemOther), parentUnion, itemTags, personWife)
                ?.compareTo(BigDecimal("1200.00"))
        )
        assertNull(
            ScopeMatcher.amountForTag(parent, listOf(itemWife, itemOther), parentUnion, itemTags, personMom)
        )
    }

    @Test
    fun twoItemsForSamePersonSumCleanlyAndRespectCurrencyConversion() = runTest {
        val parent = tx(id = 77L, amount = "100.00")
        val item1 = TransactionItemEntity(id = 1L, transactionId = 77L, name = "Scan", amount = BigDecimal("60.00"), category = "Healthcare")
        val item2 = TransactionItemEntity(id = 2L, transactionId = 77L, name = "Meds", amount = BigDecimal("40.00"), category = "Healthcare")
        val itemTags = mapOf(
            1L to setOf(personWife, tagPregnancy),
            2L to setOf(personWife)
        )

        val wifeAmountInr = ScopeMatcher.amountForTag(
            transaction = parent,
            items = listOf(item1, item2),
            txTagIds = setOf(personWife, tagPregnancy),
            itemTagIds = itemTags,
            tagId = personWife,
            convertAmount = { it.multiply(BigDecimal("80")) }
        )
        assertEquals(0, wifeAmountInr?.compareTo(BigDecimal("8000.00")))

        val pregnancyAmountInr = ScopeMatcher.amountForTag(
            transaction = parent,
            items = listOf(item1, item2),
            txTagIds = setOf(personWife, tagPregnancy),
            itemTagIds = itemTags,
            tagId = tagPregnancy,
            convertAmount = { it.multiply(BigDecimal("80")) }
        )
        assertEquals(0, pregnancyAmountInr?.compareTo(BigDecimal("4800.00")))
    }

    @Test
    fun overlapMatchesBothBudgetsIndependentlyAndCountsOnceInsideOneBudget() = runTest {
        val hospitalBill = tx(id = 99L, amount = "1000.00")
        val tags = setOf(tagPregnancy, personWife)

        val pregnancyFilter = ScopeFilter(BudgetScopeMode.FILTERED, eventTagIds = setOf(tagPregnancy))
        val wifeFilter = ScopeFilter(BudgetScopeMode.FILTERED, personTagIds = setOf(personWife))
        val bothInOneBudget = ScopeFilter(
            BudgetScopeMode.FILTERED,
            eventTagIds = setOf(tagPregnancy),
            personTagIds = setOf(personWife)
        )

        assertEquals(
            0,
            ScopeMatcher.evaluateTransaction(hospitalBill, emptyList(), tags, emptyMap(), pregnancyFilter)
                .matchedAmount.compareTo(BigDecimal("1000.00"))
        )
        assertEquals(
            0,
            ScopeMatcher.evaluateTransaction(hospitalBill, emptyList(), tags, emptyMap(), wifeFilter)
                .matchedAmount.compareTo(BigDecimal("1000.00"))
        )
        assertEquals(
            0,
            ScopeMatcher.evaluateTransaction(hospitalBill, emptyList(), tags, emptyMap(), bothInOneBudget)
                .matchedAmount.compareTo(BigDecimal("1000.00"))
        )
    }
}
