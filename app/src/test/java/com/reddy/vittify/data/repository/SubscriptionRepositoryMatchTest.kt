package com.reddy.vittify.data.repository

import com.reddy.vittify.data.database.dao.SubscriptionDao
import com.reddy.vittify.data.database.entity.SubscriptionEntity
import com.reddy.vittify.data.database.entity.SubscriptionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class SubscriptionRepositoryMatchTest {

    @Test
    fun `matchTransactionToSubscription prioritizes explicit id then normalized merchant within tolerance`() = runTest {
        val dao = InMemorySubscriptionDao(
            mutableListOf(
                SubscriptionEntity(
                    id = 1L,
                    merchantName = "Netflix",
                    amount = BigDecimal("649.00"),
                    nextPaymentDate = LocalDate.of(2026, 12, 20),
                    state = SubscriptionState.ACTIVE,
                    billingCycle = "Monthly"
                ),
                SubscriptionEntity(
                    id = 2L,
                    merchantName = "Hidden Music",
                    amount = BigDecimal("199.00"),
                    nextPaymentDate = LocalDate.of(2026, 12, 25),
                    state = SubscriptionState.HIDDEN,
                    billingCycle = "Monthly"
                ),
                SubscriptionEntity(
                    id = 3L,
                    merchantName = "Spotify",
                    amount = BigDecimal("119.00"),
                    nextPaymentDate = LocalDate.of(2026, 12, 28),
                    state = SubscriptionState.ACTIVE,
                    billingCycle = "Monthly"
                )
            )
        )
        val repo = SubscriptionRepository(dao)

        val explicit = repo.matchTransactionToSubscription(
            merchantName = "Custom Alias",
            amount = BigDecimal("999.00"),
            explicitSubscriptionId = 3L
        )
        assertEquals(3L, explicit?.id)

        val fuzzy = repo.matchTransactionToSubscription(
            merchantName = "RAZORPAY*NETFLIX INDIA",
            amount = BigDecimal("660.00")
        )
        assertEquals(1L, fuzzy?.id)

        val hidden = repo.matchTransactionToSubscription(
            merchantName = "Hidden Music",
            amount = BigDecimal("199.00")
        )
        assertNull(hidden)
    }

    @Test
    fun `updateNextPaymentDateAfterCharge guards historical SMS and same-cycle settlements`() = runTest {
        val today = LocalDate.now()
        val monthlyLastPaid = today
        val monthlyExpectedNext = today.plusMonths(1)
        val weeklyLastPaid = today
        val weeklyExpectedNext = today.plusWeeks(1)

        val dao = InMemorySubscriptionDao(
            mutableListOf(
                SubscriptionEntity(
                    id = 10L,
                    merchantName = "iCloud+",
                    amount = BigDecimal("219.00"),
                    nextPaymentDate = monthlyExpectedNext,
                    lastPaidDate = monthlyLastPaid,
                    state = SubscriptionState.ACTIVE,
                    billingCycle = "Monthly"
                ),
                SubscriptionEntity(
                    id = 11L,
                    merchantName = "Weekly Gym",
                    amount = BigDecimal("300.00"),
                    nextPaymentDate = weeklyExpectedNext,
                    lastPaidDate = weeklyLastPaid,
                    state = SubscriptionState.ACTIVE,
                    billingCycle = "Weekly"
                )
            )
        )
        val repo = SubscriptionRepository(dao)

        // Historical backfill SMS should not move nextPaymentDate backward
        repo.updateNextPaymentDateAfterCharge(10L, monthlyLastPaid.minusMonths(1))
        assertEquals(monthlyExpectedNext, dao.getSubscriptionById(10L)?.nextPaymentDate)

        // Same-cycle SMS (1 day after manual payment) should not double-advance Monthly sub
        repo.updateNextPaymentDateAfterCharge(10L, monthlyLastPaid.plusDays(1))
        assertEquals(monthlyExpectedNext, dao.getSubscriptionById(10L)?.nextPaymentDate)

        // Next month charge advances properly
        repo.updateNextPaymentDateAfterCharge(10L, monthlyExpectedNext)
        val updatedMonthly = dao.getSubscriptionById(10L)
        assertNotNull(updatedMonthly)
        assertEquals(monthlyExpectedNext.plusMonths(1), updatedMonthly?.nextPaymentDate)
        assertEquals(monthlyExpectedNext, updatedMonthly?.lastPaidDate)

        // Weekly subscription advances on day +7 (>= 5 day gap)
        repo.updateNextPaymentDateAfterCharge(11L, weeklyExpectedNext)
        assertEquals(weeklyExpectedNext.plusWeeks(1), dao.getSubscriptionById(11L)?.nextPaymentDate)
    }

    private class InMemorySubscriptionDao(
        private val items: MutableList<SubscriptionEntity>
    ) : SubscriptionDao {
        override fun getAllSubscriptions(): Flow<List<SubscriptionEntity>> = flowOf(items.toList())
        override fun getSubscriptionsByState(state: SubscriptionState): Flow<List<SubscriptionEntity>> =
            flowOf(items.filter { it.state == state })
        override fun getActiveSubscriptions(): Flow<List<SubscriptionEntity>> =
            flowOf(items.filter { it.state == SubscriptionState.ACTIVE })
        override suspend fun getActiveSubscriptionsList(): List<SubscriptionEntity> =
            items.filter { it.state == SubscriptionState.ACTIVE }
        override fun getUpcomingSubscriptions(date: LocalDate): Flow<List<SubscriptionEntity>> =
            flowOf(emptyList())
        override suspend fun getActiveSubscriptionByMerchant(merchantName: String): SubscriptionEntity? =
            items.firstOrNull { it.state == SubscriptionState.ACTIVE && it.merchantName == merchantName }
        override suspend fun getHiddenSubscriptionByMerchant(merchantName: String): SubscriptionEntity? =
            items.firstOrNull { it.state == SubscriptionState.HIDDEN && it.merchantName == merchantName }
        override suspend fun getSubscriptionByUmn(umn: String): SubscriptionEntity? =
            items.firstOrNull { it.umn == umn }
        override suspend fun getSubscriptionByMerchantAmountAndDate(
            merchantName: String, amount: BigDecimal, paymentDate: LocalDate
        ): SubscriptionEntity? = null
        override suspend fun getSubscriptionByMerchantAndAmount(
            merchantName: String, amount: BigDecimal
        ): SubscriptionEntity? = null
        override suspend fun getSubscriptionById(id: Long): SubscriptionEntity? =
            items.firstOrNull { it.id == id }
        override suspend fun insertSubscription(subscription: SubscriptionEntity): Long {
            val idx = items.indexOfFirst { it.id == subscription.id && subscription.id != 0L }
            return if (idx >= 0) {
                items[idx] = subscription
                subscription.id
            } else {
                val nextId = (items.maxOfOrNull { it.id } ?: 0L) + 1L
                items.add(subscription.copy(id = nextId))
                nextId
            }
        }
        override suspend fun updateSubscription(subscription: SubscriptionEntity) {
            val idx = items.indexOfFirst { it.id == subscription.id }
            if (idx >= 0) items[idx] = subscription
        }
        override suspend fun updateSubscriptionState(id: Long, state: SubscriptionState) {
            val idx = items.indexOfFirst { it.id == id }
            if (idx >= 0) items[idx] = items[idx].copy(state = state)
        }
        override suspend fun updateNextPaymentDate(id: Long, nextPaymentDate: LocalDate) {
            val idx = items.indexOfFirst { it.id == id }
            if (idx >= 0) items[idx] = items[idx].copy(nextPaymentDate = nextPaymentDate)
        }
        override suspend fun updatePaymentStatus(id: Long, nextPaymentDate: LocalDate, lastPaidDate: LocalDate?) {
            val idx = items.indexOfFirst { it.id == id }
            if (idx >= 0) items[idx] = items[idx].copy(nextPaymentDate = nextPaymentDate, lastPaidDate = lastPaidDate)
        }
        override suspend fun deleteSubscription(subscription: SubscriptionEntity) {
            items.removeAll { it.id == subscription.id }
        }
        override suspend fun deleteSubscriptionById(id: Long) {
            items.removeAll { it.id == id }
        }
        override suspend fun getSubscriptionsByStateList(state: SubscriptionState): List<SubscriptionEntity> =
            items.filter { it.state == state }
        override suspend fun deleteSampleSubscriptions() = Unit
        override suspend fun deleteAllSubscriptions() = items.clear()
        override suspend fun deletePartnerSubscriptions(partnerDeviceId: String, myDeviceId: String): Int = 0
        override suspend fun updateOwnerIdForBlank(newOwnerId: String): Int = 0
        override suspend fun updateOwnerIdForSubscription(subscriptionId: Long, newOwnerId: String): Int = 0
        override suspend fun updateOwnerIdForOwner(oldOwnerId: String, newOwnerId: String): Int = 0
    }
}
