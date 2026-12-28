package com.reddy.vittify.data.backup

import com.google.gson.GsonBuilder
import com.reddy.vittify.data.database.entity.BudgetEntity
import com.reddy.vittify.data.database.entity.BudgetScopeCategoryEntity
import com.reddy.vittify.data.database.entity.BudgetScopeMode
import com.reddy.vittify.data.database.entity.BudgetTagEntity
import com.reddy.vittify.data.database.entity.LedgerDirection
import com.reddy.vittify.data.database.entity.PersonLedgerEntryEntity
import com.reddy.vittify.data.database.entity.TagEntity
import com.reddy.vittify.data.database.entity.TagType
import com.reddy.vittify.data.database.entity.TransactionItemTagEntity
import com.reddy.vittify.data.database.entity.TransactionTagEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

class TagAndLedgerBackupSerializationTest {

    private val gson = GsonBuilder()
        .registerTypeAdapter(LocalDateTime::class.java, LocalDateTimeTypeAdapter())
        .registerTypeAdapter(LocalDate::class.java, LocalDateTypeAdapter())
        .registerTypeAdapter(BigDecimal::class.java, BigDecimalTypeAdapter())
        .registerTypeAdapter(String::class.java, FlexibleStringTypeAdapter())
        .registerTypeAdapter(DatabaseSnapshot::class.java, DatabaseSnapshotDeserializer())
        .create()

    @Test
    fun roundTripPreservesTagsItemTagsBudgetScopesAndLedgerEntries() {
        val now = LocalDateTime.of(2026, 6, 15, 9, 30)
        val snapshot = DatabaseSnapshot(
            budgets = listOf(
                BudgetEntity(
                    id = 1L,
                    name = "Pregnancy Fund",
                    amount = BigDecimal("200000.00"),
                    year = 2026,
                    month = 6,
                    scopeMode = BudgetScopeMode.FILTERED,
                    netReimbursements = true,
                    createdAt = now,
                    updatedAt = now
                )
            ),
            tags = listOf(
                TagEntity(
                    id = 10L,
                    name = "Pregnancy",
                    normalizedName = "pregnancy",
                    type = TagType.TAG,
                    color = "#E91E63",
                    createdAt = now,
                    updatedAt = now
                ),
                TagEntity(
                    id = 11L,
                    name = "Rahul",
                    normalizedName = "rahul",
                    type = TagType.PERSON,
                    color = "#2196F3",
                    isArchived = false,
                    createdAt = now,
                    updatedAt = now
                )
            ),
            transactionTags = listOf(TransactionTagEntity(transactionId = 50L, tagId = 10L)),
            transactionItemTags = listOf(TransactionItemTagEntity(transactionItemId = 99L, tagId = 11L)),
            budgetTags = listOf(BudgetTagEntity(budgetId = 1L, tagId = 10L)),
            budgetScopeCategories = listOf(
                BudgetScopeCategoryEntity(id = 3L, budgetId = 1L, categoryName = "Healthcare", subcategoryName = "Hospital")
            ),
            personLedgerEntries = listOf(
                PersonLedgerEntryEntity(
                    id = 7L,
                    uuid = "ledger-uuid-1",
                    personTagId = 11L,
                    transactionId = 50L,
                    transactionItemId = 99L,
                    direction = LedgerDirection.LENT,
                    amount = BigDecimal("1200.00"),
                    currency = "INR",
                    settledEntryId = null,
                    note = "Pharmacy share",
                    dateTime = now,
                    createdAt = now,
                    updatedAt = now
                ),
                PersonLedgerEntryEntity(
                    id = 8L,
                    uuid = "ledger-uuid-2",
                    personTagId = 11L,
                    transactionId = 51L,
                    direction = LedgerDirection.SETTLEMENT_RECEIVED,
                    amount = BigDecimal("500.00"),
                    currency = "INR",
                    settledEntryId = 7L,
                    note = "Partial payback",
                    dateTime = now,
                    createdAt = now,
                    updatedAt = now
                )
            )
        )

        val json = gson.toJson(snapshot)
        val decoded = gson.fromJson(json, DatabaseSnapshot::class.java)

        assertEquals(BudgetScopeMode.FILTERED, decoded.budgets.single().scopeMode)
        assertTrue(decoded.budgets.single().netReimbursements)
        assertEquals(2, decoded.tags.size)
        assertEquals(TagType.PERSON, decoded.tags[1].type)
        assertEquals(1, decoded.transactionTags.size)
        assertEquals(1, decoded.transactionItemTags.size)
        assertEquals(1, decoded.budgetTags.size)
        assertEquals("Hospital", decoded.budgetScopeCategories.single().subcategoryName)
        assertEquals(2, decoded.personLedgerEntries.size)
        assertEquals(7L, decoded.personLedgerEntries[1].settledEntryId)
        assertEquals(LedgerDirection.SETTLEMENT_RECEIVED, decoded.personLedgerEntries[1].direction)
    }

    @Test
    fun legacyV66SnapshotDefaultsNewTablesAndBudgetFieldsSafely() {
        val legacyJson = """
            {
              "budgets": [
                {
                  "id": 1,
                  "name": "June Budget",
                  "amount": "25000.00",
                  "year": 2026,
                  "month": 6,
                  "currency": "INR",
                  "is_active": true,
                  "created_at": "2026-06-01T00:00:00",
                  "updated_at": "2026-06-01T00:00:00"
                }
              ]
            }
        """.trimIndent()

        val decoded = gson.fromJson(legacyJson, DatabaseSnapshot::class.java)
        assertEquals(1, decoded.budgets.size)
        assertTrue(decoded.tags.isEmpty())
        assertTrue(decoded.transactionTags.isEmpty())
        assertTrue(decoded.transactionItemTags.isEmpty())
        assertTrue(decoded.budgetTags.isEmpty())
        assertTrue(decoded.budgetScopeCategories.isEmpty())
        assertTrue(decoded.personLedgerEntries.isEmpty())
    }
}
