package com.reddy.vittify.data.manager

import com.reddy.vittify.data.database.entity.SubscriptionEntity
import com.reddy.vittify.data.database.entity.SubscriptionState
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

class TransactionDeduplicationTest {

    private val baseTime = LocalDateTime.of(2026, 12, 15, 10, 0)

    private fun tx(
        id: Long = 1L,
        merchant: String = "Netflix",
        amount: BigDecimal = BigDecimal("649.00"),
        type: TransactionType = TransactionType.EXPENSE,
        dateTime: LocalDateTime = baseTime,
        accountId: String? = "acc-hdfc",
        last4: String? = "1716",
        smsBody: String? = null,
        subscriptionId: Long? = null,
        isRecurring: Boolean = false
    ) = TransactionEntity(
        id = id,
        merchantName = merchant,
        amount = amount,
        transactionType = type,
        category = "Entertainment",
        dateTime = dateTime,
        accountId = accountId,
        fromAccountId = accountId,
        fromAccount = last4,
        smsBody = smsBody,
        subscriptionId = subscriptionId,
        isRecurring = isRecurring
    )

    private val netflixSub = SubscriptionEntity(
        id = 10L,
        merchantName = "Netflix",
        amount = BigDecimal("649.00"),
        nextPaymentDate = LocalDate.of(2027, 1, 15),
        state = SubscriptionState.ACTIVE,
        billingCycle = "Monthly"
    )

    @Test
    fun `matches manual entry within 36h and merges SMS metadata while keeping user title and link`() {
        val manual = tx(
            id = 42L,
            merchant = "Netflix Plan",
            amount = BigDecimal("649.00"),
            dateTime = baseTime.minusHours(12),
            subscriptionId = 10L,
            isRecurring = true
        )
        val incoming = tx(
            id = 0L,
            merchant = "NETFLIX COM",
            amount = BigDecimal("665.00"), // within 5% tolerance (~2.4%)
            dateTime = baseTime,
            smsBody = "Rs.665.00 spent on HDFC Bank Card 1716 at RAZORPAY*NETFLIX"
        ).copy(
            smsSender = "AD-HDFCBK",
            reference = "634912345678",
            balanceAfter = BigDecimal("49335.00")
        )

        val match = TransactionDeduplication.findMatchingManualTransaction(
            incoming = incoming,
            incomingRawMerchant = "RAZORPAY*NETFLIX",
            candidates = listOf(manual),
            matchedSubscription = netflixSub
        )
        assertNotNull(match)
        assertEquals(42L, match!!.id)

        val merged = TransactionDeduplication.mergeSmsIntoManualTransaction(
            manual = match,
            incoming = incoming,
            smsBody = incoming.smsBody!!,
            matchedSubscription = netflixSub
        )
        assertEquals("Netflix Plan", merged.merchantName)
        assertEquals("Entertainment", merged.category)
        assertEquals(BigDecimal("665.00"), merged.amount)
        assertEquals(10L, merged.subscriptionId)
        assertTrue(merged.isRecurring)
        assertEquals("Monthly", merged.billingCycle)
        assertEquals("634912345678", merged.reference)
        assertEquals(BigDecimal("49335.00"), merged.balanceAfter)
    }

    @Test
    fun `matches manually nicknamed subscription entry via shared subscription link`() {
        val manualNickname = tx(
            id = 77L,
            merchant = "Family Streaming",
            amount = BigDecimal("649"),
            dateTime = baseTime.minusHours(3),
            subscriptionId = 10L,
            isRecurring = true
        )
        val incoming = tx(
            id = 0L,
            merchant = "Netflix",
            amount = BigDecimal("649"),
            dateTime = baseTime,
            smsBody = "Rs 649 debited towards RAZORPAY*NETFLIX"
        )

        val match = TransactionDeduplication.findMatchingManualTransaction(
            incoming = incoming,
            incomingRawMerchant = "RAZORPAY*NETFLIX",
            candidates = listOf(manualNickname),
            matchedSubscription = netflixSub
        )
        assertNotNull(match)
        assertEquals(77L, match!!.id)
    }

    @Test
    fun `rejects manual match when amount diff exceeds 5 percent or window exceeds 36h`() {
        val bigDiff = tx(id = 1L, amount = BigDecimal("500"))
        val tooOld = tx(id = 2L, dateTime = baseTime.minusHours(40))
        val differentAccount = tx(id = 3L, accountId = "acc-sbi", last4 = "9999")
        val alreadySms = tx(id = 4L, smsBody = "Existing bank SMS")
        val differentMerchant = tx(id = 5L, merchant = "Swiggy")

        val incoming = tx(
            id = 0L,
            merchant = "Netflix",
            amount = BigDecimal("649"),
            dateTime = baseTime,
            smsBody = "Rs 649 debited at Netflix"
        )

        val match = TransactionDeduplication.findMatchingManualTransaction(
            incoming = incoming,
            incomingRawMerchant = "RAZORPAY*NETFLIX",
            candidates = listOf(bigDiff, tooOld, differentAccount, alreadySms, differentMerchant),
            matchedSubscription = netflixSub
        )
        assertNull(match)
    }
}
