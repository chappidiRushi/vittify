package com.reddy.vittify.data.sync

import com.reddy.vittify.data.backup.sanitize
import com.reddy.vittify.data.database.entity.CardEntity
import com.reddy.vittify.data.database.entity.CardType
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.manager.TransactionDeduplication
import com.reddy.vittify.data.sync.model.canDeleteOwnerRecord
import com.reddy.vittify.data.sync.model.canEditOwnerRecord
import com.reddy.vittify.data.sync.model.filterByViewMode
import com.reddy.vittify.data.sync.model.isLocalOwnerRecord
import com.reddy.vittify.data.sync.model.isPartnerOwnerRecord
import com.reddy.vittify.data.sync.model.resolveRecordOwnerId
import com.reddy.vittify.domain.model.BalanceCalculator
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PartnerSyncStressUnitTest {

    private val myId = "dev-local"
    private val partnerId = "dev-partner"

    @Test
    fun ownerResolutionPriorityAndDisabledTrackingPrivacy() {
        val accountOwners = mapOf("acc-partner" to partnerId, "acc-me" to myId)
        val uniqueLast4 = mapOf("1111" to partnerId, "2222" to myId)

        // 1. Account ID wins over blank recordOwnerId and last4
        assertEquals(
            partnerId,
            resolveRecordOwnerId(
                recordOwnerId = "",
                accountId = "acc-partner",
                accountLast4 = "2222",
                accountOwnerById = accountOwners,
                unambiguousLast4Owner = uniqueLast4,
                fallbackOwnerId = myId
            )
        )

        // 2. Explicit non-blank record owner is respected if no account ID
        assertEquals(
            partnerId,
            resolveRecordOwnerId(
                recordOwnerId = partnerId,
                accountId = null,
                accountLast4 = "9999",
                accountOwnerById = accountOwners,
                unambiguousLast4Owner = emptyMap(),
                fallbackOwnerId = myId
            )
        )

        // 3. Even when coupleTrackingEnabled = false, known partner records remain hidden
        val rows = listOf(myId, "", partnerId)
        val visibleWhenDisabled = rows.filterByViewMode(
            viewMode = ViewMode.COMBINED,
            coupleTrackingEnabled = false,
            myDeviceId = myId,
            partnerDeviceId = partnerId
        ) { it }
        assertEquals(listOf(myId, ""), visibleWhenDisabled)

        // 4. Edit/delete permission guards
        assertTrue(canEditOwnerRecord("", myId, partnerId, partnerAllowsEditData = false))
        assertTrue(canEditOwnerRecord(myId, myId, partnerId, partnerAllowsEditData = false))
        assertFalse(canEditOwnerRecord(partnerId, myId, partnerId, partnerAllowsEditData = false))
        assertTrue(canEditOwnerRecord(partnerId, myId, partnerId, partnerAllowsEditData = true))

        assertFalse(canDeleteOwnerRecord(partnerId, myId, partnerId, partnerAllowsDeleteData = false))
        assertTrue(canDeleteOwnerRecord(partnerId, myId, partnerId, partnerAllowsDeleteData = true))
        assertTrue(isLocalOwnerRecord("", myId, partnerId))
        assertTrue(isPartnerOwnerRecord(partnerId, myId, partnerId))
    }

    @Test
    fun deduplication_ignoresPartnerManualTransactionWithIdenticalAmountAndDate() {
        val t0 = LocalDateTime.of(2026, 12, 29, 14, 0)
        val incoming = TransactionEntity(
            id = 100L,
            amount = BigDecimal("500.00"),
            merchantName = "Swiggy",
            category = "Food",
            transactionType = TransactionType.EXPENSE,
            dateTime = t0,
            fromAccount = "1234",
            ownerId = myId,
            smsBody = "INR 500 debited from A/c XX1234 at Swiggy"
        )
        val partnerManual = TransactionEntity(
            id = 2L,
            amount = BigDecimal("500.00"),
            merchantName = "Swiggy",
            category = "Food",
            transactionType = TransactionType.EXPENSE,
            dateTime = t0.minusMinutes(10),
            fromAccount = "1234",
            ownerId = partnerId,
            smsBody = null
        )

        val match = TransactionDeduplication.findMatchingManualTransaction(
            incoming = incoming,
            incomingRawMerchant = "Swiggy",
            candidates = listOf(partnerManual),
            matchedSubscription = null,
            partnerDeviceId = partnerId
        )
        assertNull("Partner manual tx must NEVER be deduplicated against local SMS", match)
    }

    @Test
    fun duplicateDetection_doesNotFlagPartnerAndLocalIdenticalPurchases() {
        val t0 = LocalDateTime.of(2026, 12, 29, 15, 0)
        val myCoffee = TransactionEntity(
            id = 1L,
            amount = BigDecimal("250.00"),
            merchantName = "Blue Tokai",
            category = "Food",
            transactionType = TransactionType.EXPENSE,
            dateTime = t0,
            fromAccount = "1234",
            ownerId = myId,
            uuid = UUID.randomUUID().toString()
        )
        val partnerCoffee = TransactionEntity(
            id = 2L,
            amount = BigDecimal("250.00"),
            merchantName = "Blue Tokai",
            category = "Food",
            transactionType = TransactionType.EXPENSE,
            dateTime = t0.plusMinutes(1),
            fromAccount = "1234",
            ownerId = partnerId,
            uuid = UUID.randomUUID().toString()
        )

        val groups = BalanceCalculator.findDuplicateTransactions(listOf(myCoffee, partnerCoffee))
        assertTrue("Cross-owner purchases must not be flagged as duplicates", groups.isEmpty())

        val duplicateSameOwner = myCoffee.copy(id = 3L, uuid = UUID.randomUUID().toString(), dateTime = t0.plusMinutes(2))
        val sameOwnerGroups = BalanceCalculator.findDuplicateTransactions(listOf(myCoffee, duplicateSameOwner))
        assertEquals(1, sameOwnerGroups.size)
    }

    @Test
    fun sanitizationUtils_preservesSubscriptionIdAndCardAccountId() {
        val tx = TransactionEntity(
            id = 1L,
            amount = BigDecimal("499.00"),
            merchantName = "Netflix",
            category = "Subscriptions",
            transactionType = TransactionType.EXPENSE,
            dateTime = LocalDateTime.now(),
            subscriptionId = 42L,
            smsBody = "Raw sensitive SMS"
        )
        val card = CardEntity(
            id = 10L,
            bankName = "HDFC",
            cardLast4 = "9876",
            cardType = CardType.DEBIT,
            accountId = "acc-123"
        )

        val sanitizedTx = tx.sanitize()
        val sanitizedCard = card.sanitize()

        assertEquals(42L, sanitizedTx.subscriptionId)
        assertEquals("acc-123", sanitizedCard.accountId)
    }
}
