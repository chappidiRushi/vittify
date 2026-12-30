package com.reddy.vittify.data.manager

import com.reddy.vittify.data.database.entity.SubscriptionEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import java.math.BigDecimal
import java.time.Duration
import java.time.LocalDateTime

sealed class DedupResult {
    data object NotDuplicate : DedupResult()
    data object PreviouslyDeleted : DedupResult()
    data object Duplicate : DedupResult()
    data object HashDuplicate : DedupResult()
    data object UpiDuplicate : DedupResult()
    data class Replaced(val replacementId: Long) : DedupResult()
}

object TransactionDeduplication {

    private val upiReferencePattern = Regex("""\d{12}""")
    val UPI_DUPLICATE_WINDOW: Duration = Duration.ofMinutes(3)
    const val MANUAL_SMS_MATCH_WINDOW_HOURS: Long = 36L
    private val DEFAULT_AMOUNT_TOLERANCE = BigDecimal("0.05")
    private val GENERIC_MERCHANT_TOKENS = setOf(
        "payment", "payments", "india", "pvt", "ltd", "limited", "online",
        "bill", "autopay", "mandate", "subscription", "monthly", "transfer",
        "card", "bank", "razorpay", "paytm", "phonepe", "gpay", "bharatpe", "upi"
    )

    fun checkDuplicate(existing: TransactionEntity): DedupResult {
        return if (existing.isDeleted) {
            DedupResult.PreviouslyDeleted
        } else {
            DedupResult.Duplicate
        }
    }

    fun checkHash(existing: TransactionEntity): DedupResult = checkDuplicate(existing)

    fun hasUpiReference(transaction: TransactionEntity): Boolean =
        transaction.reference?.let { upiReferencePattern.matches(it) } == true

    fun isSameUpiTransaction(
        existing: TransactionEntity,
        incoming: TransactionEntity,
        window: Duration = UPI_DUPLICATE_WINDOW
    ): Boolean {
        if (!hasUpiReference(existing) || !hasUpiReference(incoming)) return false
        if (existing.reference != incoming.reference) return false
        if (existing.transactionType != incoming.transactionType) return false
        if (existing.amount.compareTo(incoming.amount) != 0) return false

        val gap = Duration.between(existing.dateTime, incoming.dateTime).abs()
        return gap <= window
    }

    fun shouldReplaceWithIncoming(
        existing: TransactionEntity,
        incoming: TransactionEntity,
        existingBankName: String? = null,
        incomingBankName: String? = null
    ): Boolean {
        if (!isSameUpiTransaction(existing, incoming)) return false

        val existingIsPartnerBank = existingBankName?.equals("State Bank of India", ignoreCase = true) == true
        val incomingIsPartnerBank = incomingBankName?.equals("State Bank of India", ignoreCase = true) == true
        if (existingIsPartnerBank && !incomingIsPartnerBank) return true
        if (!existingIsPartnerBank && incomingIsPartnerBank) return false

        return existing.balanceAfter == null && incoming.balanceAfter != null
    }

    fun areAmountsWithinTolerance(
        amount1: BigDecimal,
        amount2: BigDecimal,
        toleranceFraction: BigDecimal = DEFAULT_AMOUNT_TOLERANCE
    ): Boolean {
        if (amount1.compareTo(amount2) == 0) return true
        if (amount1 <= BigDecimal.ZERO || amount2 <= BigDecimal.ZERO) return false
        val maxVal = if (amount1 >= amount2) amount1 else amount2
        val tolerance = maxVal.multiply(toleranceFraction)
        val diff = amount1.subtract(amount2).abs()
        return diff <= tolerance
    }

    fun hasMerchantOverlap(
        merchantA: String,
        merchantB: String,
        subscriptionName: String? = null
    ): Boolean {
        val normA = normalizeAlnum(merchantA)
        val normB = normalizeAlnum(merchantB)
        if (normA.isBlank() || normB.isBlank()) return false

        if (pairOverlaps(normA, normB, merchantA, merchantB)) return true

        if (!subscriptionName.isNullOrBlank()) {
            val normSub = normalizeAlnum(subscriptionName)
            if (normSub.length >= 4 &&
                pairOverlaps(normA, normSub, merchantA, subscriptionName) &&
                pairOverlaps(normB, normSub, merchantB, subscriptionName)
            ) {
                return true
            }
        }
        return false
    }

    private fun pairOverlaps(
        normA: String,
        normB: String,
        rawA: String,
        rawB: String
    ): Boolean {
        if (normA == normB) return true
        val minLen = minOf(normA.length, normB.length)
        if (minLen >= 4 && (normA.contains(normB) || normB.contains(normA))) {
            return true
        }
        val tokensA = extractDistinctTokens(rawA)
        val tokensB = extractDistinctTokens(rawB)
        return tokensA.any { tA ->
            tokensB.any { tB -> tA == tB || (minOf(tA.length, tB.length) >= 4 && (tA.contains(tB) || tB.contains(tA))) }
        }
    }

    private fun normalizeAlnum(value: String): String =
        value.lowercase().replace(Regex("[^a-z0-9]"), "")

    private fun extractDistinctTokens(value: String): Set<String> =
        value.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 4 && it !in GENERIC_MERCHANT_TOKENS }
            .toSet()

    private fun accountsCompatible(
        existing: TransactionEntity,
        incoming: TransactionEntity
    ): Boolean {
        val existingId = existing.accountId?.ifBlank { null } ?: existing.fromAccountId?.ifBlank { null }
        val incomingId = incoming.accountId?.ifBlank { null } ?: incoming.fromAccountId?.ifBlank { null }
        if (existingId != null && incomingId != null) {
            return existingId == incomingId
        }
        val existingLast4 = existing.fromAccount?.ifBlank { null }
        val incomingLast4 = incoming.fromAccount?.ifBlank { null }
        if (existingLast4 != null && incomingLast4 != null) {
            return existingLast4.equals(incomingLast4, ignoreCase = true)
        }
        return true
    }

    /**
     * Finds a recent manual transaction that corresponds to an incoming parsed SMS transaction
     * so we enrich it with SMS metadata instead of creating a duplicate debit/credit.
     */
    fun findMatchingManualTransaction(
        incoming: TransactionEntity,
        incomingRawMerchant: String,
        candidates: List<TransactionEntity>,
        matchedSubscription: SubscriptionEntity? = null,
        partnerDeviceId: String? = null
    ): TransactionEntity? {
        return candidates
            .asSequence()
            .filter { candidate ->
                val compatibleOwner = when {
                    com.reddy.vittify.data.sync.model.isPartnerOwnerRecord(
                        candidate.ownerId,
                        incoming.ownerId,
                        partnerDeviceId
                    ) -> false
                    incoming.ownerId.isNotBlank() && candidate.ownerId.isNotBlank() ->
                        candidate.ownerId == incoming.ownerId
                    else -> true
                }
                compatibleOwner &&
                    !candidate.isDeleted &&
                    !candidate.isDuplicateDismissed &&
                    candidate.smsBody.isNullOrBlank() &&
                    candidate.transactionType == incoming.transactionType &&
                    Duration.between(candidate.dateTime, incoming.dateTime).abs().toHours() <= MANUAL_SMS_MATCH_WINDOW_HOURS &&
                    areAmountsWithinTolerance(candidate.amount, incoming.amount) &&
                    accountsCompatible(candidate, incoming) &&
                    (
                        (matchedSubscription != null &&
                            candidate.subscriptionId == matchedSubscription.id &&
                            (hasMerchantOverlap(incoming.merchantName, matchedSubscription.merchantName) ||
                                hasMerchantOverlap(incomingRawMerchant, matchedSubscription.merchantName))) ||
                            hasMerchantOverlap(candidate.merchantName, incomingRawMerchant, matchedSubscription?.merchantName)
                        )
            }
            .minWithOrNull(
                compareBy<TransactionEntity>(
                    { it.amount.subtract(incoming.amount).abs() },
                    { Duration.between(it.dateTime, incoming.dateTime).abs().toMinutes() }
                )
            )
    }

    /**
     * Enriches an existing manual transaction with authoritative bank SMS fields while preserving
     * user-entered title, category, notes, attachments, and subscription links.
     */
    fun mergeSmsIntoManualTransaction(
        manual: TransactionEntity,
        incoming: TransactionEntity,
        smsBody: String,
        matchedSubscription: SubscriptionEntity?
    ): TransactionEntity {
        val resolvedSubscriptionId = manual.subscriptionId ?: matchedSubscription?.id
        val resolvedRecurring = manual.isRecurring || resolvedSubscriptionId != null
        val resolvedBillingCycle = manual.billingCycle ?: matchedSubscription?.billingCycle
        return manual.copy(
            amount = incoming.amount,
            merchantName = manual.merchantName.ifBlank { incoming.merchantName },
            smsBody = smsBody,
            smsSender = incoming.smsSender ?: manual.smsSender,
            reference = incoming.reference ?: manual.reference,
            balanceAfter = incoming.balanceAfter ?: manual.balanceAfter,
            accountId = manual.accountId ?: incoming.accountId,
            fromAccountId = manual.fromAccountId ?: incoming.fromAccountId,
            fromAccount = manual.fromAccount ?: incoming.fromAccount,
            isRecurring = resolvedRecurring,
            subscriptionId = resolvedSubscriptionId,
            billingCycle = resolvedBillingCycle,
            updatedAt = LocalDateTime.now()
        )
    }
}
