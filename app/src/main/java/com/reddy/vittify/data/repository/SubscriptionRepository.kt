package com.reddy.vittify.data.repository

import com.reddy.vittify.data.database.dao.SubscriptionDao
import com.reddy.vittify.data.database.entity.SubscriptionEntity
import com.reddy.vittify.data.database.entity.SubscriptionState
import com.reddy.vittify.data.manager.TransactionDeduplication
import com.reddy.vittify.utils.SubscriptionUtils
import com.reddy.parser.core.bank.HDFCBankParser
import com.reddy.parser.core.bank.IndianBankParser
import com.reddy.parser.core.bank.SBIBankParser
import com.reddy.parser.core.bank.FederalBankParser
import com.reddy.parser.core.MandateInfo
import com.reddy.vittify.presentation.common.icons.CategoryMapping
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton
import android.util.Log

@Singleton
class SubscriptionRepository @Inject constructor(
    private val subscriptionDao: SubscriptionDao,
    private val p2pPreferences: dagger.Lazy<com.reddy.vittify.data.sync.P2pSyncPreferencesRepository>? = null,
    private val syncChangeTracker: dagger.Lazy<com.reddy.vittify.data.sync.SyncChangeTracker>? = null
) {
    
    companion object {
        private const val TAG = "SubscriptionRepository"
    }
    
    fun getAllSubscriptions(): Flow<List<SubscriptionEntity>> = 
        subscriptionDao.getAllSubscriptions()
    
    fun getActiveSubscriptions(): Flow<List<SubscriptionEntity>> = 
        subscriptionDao.getActiveSubscriptions()

    suspend fun getActiveSubscriptionsList(): List<SubscriptionEntity> =
        subscriptionDao.getActiveSubscriptionsList()
    
    fun getUpcomingSubscriptions(daysAhead: Int = 7): Flow<List<SubscriptionEntity>> {
        val futureDate = LocalDate.now().plusDays(daysAhead.toLong())
        return subscriptionDao.getUpcomingSubscriptions(futureDate)
    }
    
    suspend fun getSubscriptionById(id: Long): SubscriptionEntity? = 
        subscriptionDao.getSubscriptionById(id)
    
    suspend fun insertSubscription(subscription: SubscriptionEntity): Long {
        val owner = if (subscription.ownerId.isBlank()) p2pPreferences?.get()?.getDeviceId() ?: "" else subscription.ownerId
        val toInsert = subscription.copy(ownerId = owner)
        val id = subscriptionDao.insertSubscription(toInsert)
        val stamped = if (toInsert.id == 0L) toInsert.copy(id = id) else toInsert
        syncChangeTracker?.get()?.trackSubscription(stamped, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_INSERT)
        return id
    }
    
    suspend fun updateSubscription(subscription: SubscriptionEntity) {
        val updated = subscription.copy(updatedAt = LocalDateTime.now())
        subscriptionDao.updateSubscription(updated)
        syncChangeTracker?.get()?.trackSubscription(updated, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE)
    }
    
    suspend fun updateSubscriptionState(id: Long, state: SubscriptionState) = 
        subscriptionDao.updateSubscriptionState(id, state)
    
    suspend fun hideSubscription(id: Long) {
        Log.d(TAG, "Hiding subscription with ID: $id")
        updateSubscriptionState(id, SubscriptionState.HIDDEN)
    }
    
    suspend fun unhideSubscription(id: Long) = 
        updateSubscriptionState(id, SubscriptionState.ACTIVE)
    
    suspend fun deleteSubscription(id: Long) = 
        subscriptionDao.deleteSubscriptionById(id)

    suspend fun deleteSampleSubscriptions() =
        subscriptionDao.deleteSampleSubscriptions()

    suspend fun deleteAllSubscriptions() =
        subscriptionDao.deleteAllSubscriptions()
    
    /**
     * Creates or updates a subscription from HDFC E-Mandate info
     */
    suspend fun createOrUpdateFromEMandate(
        eMandateInfo: HDFCBankParser.EMandateInfo,
        bankName: String = "HDFC Bank",
        smsBody: String? = null
    ): Long = createOrUpdateFromMandate(eMandateInfo, bankName, smsBody)
    
    /**
     * Resolves an active subscription for a transaction using explicit ID, prior merchant link,
     * exact merchant name, or normalized merchant overlap within amount tolerance.
     */
    suspend fun matchTransactionToSubscription(
        merchantName: String,
        amount: BigDecimal,
        explicitSubscriptionId: Long? = null,
        knownMerchantSubscriptionId: Long? = null
    ): SubscriptionEntity? {
        if (explicitSubscriptionId != null) {
            val explicit = subscriptionDao.getSubscriptionById(explicitSubscriptionId)
            if (explicit != null && explicit.state == SubscriptionState.ACTIVE) {
                return explicit
            }
        }

        if (knownMerchantSubscriptionId != null) {
            val known = subscriptionDao.getSubscriptionById(knownMerchantSubscriptionId)
            if (known != null && known.state == SubscriptionState.ACTIVE &&
                TransactionDeduplication.areAmountsWithinTolerance(known.amount, amount)
            ) {
                return known
            }
        }

        val activeList = subscriptionDao.getActiveSubscriptionsList()
        if (activeList.isEmpty()) return null

        val trimmedMerchant = merchantName.trim()
        val exactMatch = activeList.firstOrNull { sub ->
            sub.merchantName.equals(trimmedMerchant, ignoreCase = true) &&
                TransactionDeduplication.areAmountsWithinTolerance(sub.amount, amount)
        }
        if (exactMatch != null) return exactMatch

        return activeList.firstOrNull { sub ->
            TransactionDeduplication.areAmountsWithinTolerance(sub.amount, amount) &&
                TransactionDeduplication.hasMerchantOverlap(trimmedMerchant, sub.merchantName)
        }
    }

    /**
     * Records a charge against a subscription and advances [SubscriptionEntity.nextPaymentDate]
     * only when [chargeDate] is genuinely in a newer billing cycle (preventing backward shifts
     * on historical SMS and double-advancing when manual + SMS settle for the same cycle).
     */
    suspend fun updateNextPaymentDateAfterCharge(
        subscriptionId: Long,
        chargeDate: LocalDate = LocalDate.now()
    ) {
        val subscription = subscriptionDao.getSubscriptionById(subscriptionId) ?: return
        val lastPaid = subscription.lastPaidDate
        if (lastPaid != null) {
            if (!chargeDate.isAfter(lastPaid)) {
                return
            }
            val gapDays = ChronoUnit.DAYS.between(lastPaid, chargeDate)
            if (gapDays < SubscriptionUtils.minSettlementGapDays(subscription.billingCycle)) {
                return
            }
        }
        val nextDate = SubscriptionUtils.calculateNextPaymentDate(chargeDate, subscription.billingCycle)
        subscriptionDao.updatePaymentStatus(subscriptionId, nextDate, chargeDate)
    }
    
    /**
     * Creates or updates a subscription from Indian Bank Mandate info
     */
    suspend fun createOrUpdateFromIndianBankMandate(
        mandateInfo: IndianBankParser.IndianMandateInfo,
        bankName: String = "Indian Bank",
        smsBody: String? = null
    ): Long = createOrUpdateFromMandate(mandateInfo, bankName, smsBody)
    
    /**
     * Creates or updates a subscription from SBI UPI-Mandate info
     */
    suspend fun createOrUpdateFromSBIMandate(
        upiMandateInfo: SBIBankParser.UPIMandateInfo,
        bankName: String = "SBI",
        smsBody: String? = null
    ): Long = createOrUpdateFromMandate(upiMandateInfo, bankName, smsBody)

    /**
     * Creates or updates a subscription from Federal Bank E-Mandate info
     */
    suspend fun createOrUpdateFromFederalBankMandate(
        mandateInfo: FederalBankParser.EMandateInfo,
        bankName: String = "Federal Bank",
        smsBody: String? = null
    ): Long = createOrUpdateFromMandate(mandateInfo, bankName, smsBody)

    /**
     * Creates or updates a subscription from any MandateInfo implementation.
     * This is the unified method that can handle mandates from any bank.
     */
    suspend fun createOrUpdateFromMandate(
        mandateInfo: MandateInfo,
        bankName: String,
        smsBody: String? = null
    ): Long {
        val nextPaymentDate = mandateInfo.nextDeductionDate?.let { dateStr ->
            try {
                // Use the date format specified by the mandate implementation
                LocalDate.parse(dateStr, DateTimeFormatter.ofPattern(mandateInfo.dateFormat))
            } catch (e: Exception) {
                // Fallback to 30 days from now if parsing fails
                LocalDate.now().plusDays(30)
            }
        } ?: LocalDate.now().plusDays(30)

        // For banks that provide UMN (HDFC, SBI, Federal), use it as primary identifier
        val existing = if (mandateInfo.umn != null) {
            subscriptionDao.getSubscriptionByUmn(mandateInfo.umn!!)
        } else {
            // For other banks or when no UMN, use merchant and amount matching
            subscriptionDao.getSubscriptionByMerchantAndAmount(
                mandateInfo.merchant,
                mandateInfo.amount
            )
        }

        Log.d(TAG, "Unified Mandate lookup - Bank: $bankName, Merchant: ${mandateInfo.merchant}, " +
                  "Amount: ${mandateInfo.amount}, UMN: ${mandateInfo.umn}, " +
                  "Next Date: $nextPaymentDate, Existing: ${existing?.let { "ID=${it.id}, State=${it.state}, " +
                  "StoredDate=${it.nextPaymentDate}" } ?: "NOT FOUND"}")

        val subscription = if (existing != null) {
            // Check if this is a hidden subscription that should be reactivated
            // Only reactivate if the new payment date is LATER than the stored date
            val shouldReactivate = existing.state == SubscriptionState.HIDDEN &&
                                  nextPaymentDate.isAfter(existing.nextPaymentDate) &&
                                  nextPaymentDate.isAfter(LocalDate.now())

            Log.d(TAG, "Subscription state check - Hidden: ${existing.state == SubscriptionState.HIDDEN}, " +
                      "New date after stored: ${nextPaymentDate.isAfter(existing.nextPaymentDate)}, " +
                      "New date is future: ${nextPaymentDate.isAfter(LocalDate.now())}, " +
                      "Should reactivate: $shouldReactivate")

            // If hidden and payment date hasn't changed, don't update
            if (existing.state == SubscriptionState.HIDDEN && !shouldReactivate) {
                // Return the existing ID without any updates
                Log.d(TAG, "Subscription ${existing.id} is HIDDEN and won't be reactivated " +
                          "(payment date not newer). Skipping update.")
                return existing.id
            }

            // Update existing subscription (reactivate if needed)
            if (shouldReactivate) {
                Log.i(TAG, "REACTIVATING subscription ${existing.id} - ${existing.merchantName} " +
                          "(old date: ${existing.nextPaymentDate}, new date: $nextPaymentDate)")
            }
            existing.copy(
                amount = mandateInfo.amount,
                nextPaymentDate = nextPaymentDate,
                merchantName = mandateInfo.merchant,
                umn = mandateInfo.umn ?: existing.umn, // Update UMN if provided
                state = if (shouldReactivate) SubscriptionState.ACTIVE else existing.state,
                smsBody = smsBody ?: existing.smsBody, // Update SMS body if provided
                updatedAt = java.time.LocalDateTime.now()
            )
        } else {
            // Create new subscription
            Log.d(TAG, "Creating NEW subscription - Bank: $bankName, Merchant: ${mandateInfo.merchant}, " +
                      "Amount: ${mandateInfo.amount}, Date: $nextPaymentDate")
            SubscriptionEntity(
                merchantName = mandateInfo.merchant,
                amount = mandateInfo.amount,
                nextPaymentDate = nextPaymentDate,
                state = SubscriptionState.ACTIVE,
                bankName = bankName,
                umn = mandateInfo.umn,
                category = determineCategory(mandateInfo.merchant),
                smsBody = smsBody
            )
        }

        return subscriptionDao.insertSubscription(subscription)
    }

    suspend fun updatePaymentStatus(id: Long, nextPaymentDate: LocalDate, lastPaidDate: LocalDate?) =
        subscriptionDao.updatePaymentStatus(id, nextPaymentDate, lastPaidDate)

    private fun determineCategory(merchantName: String): String {
        // Use unified category mapping
        return CategoryMapping.getCategory(merchantName)
    }
}