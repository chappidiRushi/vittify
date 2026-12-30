package com.reddy.vittify.data.manager

import android.util.Log
import com.reddy.parser.core.ParsedTransaction
import com.reddy.parser.core.bank.BankParserFactory
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.mapper.toEntity
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.MerchantMappingRepository
import com.reddy.vittify.data.repository.SubscriptionRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.domain.model.rule.TransactionField
import com.reddy.vittify.domain.repository.RuleRepository
import com.reddy.vittify.domain.service.RuleEngine
import com.reddy.vittify.domain.service.RuleTagApplier
import com.reddy.vittify.data.manager.TransactionDeduplication
import com.reddy.vittify.data.manager.DedupResult
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shared processor for SMS transactions. Used by both SmsBroadcastReceiver
 * and OptimizedSmsReaderWorker to ensure consistent transaction processing.
 */
@Singleton
class SmsTransactionProcessor @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val accountBalanceRepository: AccountBalanceRepository,
    private val merchantMappingRepository: MerchantMappingRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val ruleRepository: RuleRepository,
    private val ruleEngine: RuleEngine,
    private val ruleTagApplier: RuleTagApplier,
    private val balanceUpdateProcessor: BalanceUpdateProcessor,
    private val userPreferencesRepository: UserPreferencesRepository
) {
    companion object {
        private const val TAG = "SmsTransactionProcessor"
    }

    /**
     * Result of processing an SMS message
     */
    data class ProcessingResult(
        val success: Boolean,
        val transactionId: Long? = null,
        val reason: String? = null
    )

    /**
     * Parses and saves a transaction from an SMS message.
     *
     * @param sender SMS sender address
     * @param body SMS body text
     * @param timestamp SMS timestamp in milliseconds
     * @return ProcessingResult indicating success/failure and transaction ID
     */
    suspend fun processAndSaveTransaction(
        sender: String,
        body: String,
        timestamp: Long
    ): ProcessingResult {
        try {
            // Get all parsers that can handle this sender and let content decide
            val parsers = BankParserFactory.getParsers(sender).ifEmpty {
                BankParserFactory.getAllParsers()
            }
            if (parsers.isEmpty()) return ProcessingResult(
                false,
                reason = "No parser found for sender: $sender"
            )

            // Parse the SMS — try each matching parser in order, return first result
            val parsedTransaction = parsers.firstNotNullOfOrNull { parser ->
                parser.parse(body, sender, timestamp)
            } ?: return ProcessingResult(
                false,
                reason = "Could not parse transaction from SMS"
            )

            Log.d(TAG, "Parsed transaction: ${parsedTransaction.amount} from ${parsedTransaction.bankName}")

            // Save the transaction
            return saveParsedTransaction(parsedTransaction, body)
        } catch (e: Exception) {
            Log.e(TAG, "Error processing SMS", e)
            return ProcessingResult(false, reason = e.message)
        }
    }

    /**
     * Saves a parsed transaction to the database with all necessary processing:
     * - Duplicate detection
     * - Merchant mapping
     * - Rule application
     * - Subscription matching
     * - Balance updates
     */
    suspend fun saveParsedTransaction(
        parsedTransaction: ParsedTransaction,
        smsBody: String
    ): ProcessingResult {
        return try {
            // Convert to entity and resolve account
            val entity = parsedTransaction.toEntity()
            val resolvedEntity = accountBalanceRepository.resolveEntityAccountNumber(entity, parsedTransaction)

            // Check if this transaction was previously deleted or is a duplicate
            val existingTransaction = transactionRepository.getTransactionBySmsBody(smsBody)
            if (existingTransaction != null) {
                when (TransactionDeduplication.checkDuplicate(existingTransaction)) {
                    DedupResult.PreviouslyDeleted -> {
                        Log.d(TAG, "Skipping previously deleted transaction for SMS")
                        return ProcessingResult(false, reason = "Transaction was previously deleted")
                    }
                    DedupResult.Duplicate -> {
                        Log.d(TAG, "Transaction already exists for SMS")
                        return ProcessingResult(false, reason = "Duplicate transaction")
                    }
                    else -> {} // Not reached
                }
            }

            // Check for UPI duplicate within the time window
            if (TransactionDeduplication.hasUpiReference(resolvedEntity)) {
                val windowEnd = resolvedEntity.dateTime
                val windowStart = windowEnd.minus(TransactionDeduplication.UPI_DUPLICATE_WINDOW)
                val upiCandidates = transactionRepository.getTransactionsByReferenceAndAmount(
                    reference = resolvedEntity.reference!!,
                    amount = resolvedEntity.amount,
                    accountId = resolvedEntity.accountId,
                    startDate = windowStart,
                    endDate = windowEnd
                )
                val incomingBankName = resolvedEntity.accountId?.let { accountBalanceRepository.getAccountById(it)?.bankName }
                val candidateForReplacement = upiCandidates.firstOrNull { existing ->
                    val existingBankName = existing.accountId?.let { accountBalanceRepository.getAccountById(it)?.bankName }
                    TransactionDeduplication.shouldReplaceWithIncoming(existing, resolvedEntity, existingBankName, incomingBankName)
                }
                if (candidateForReplacement != null) {
                    Log.d(TAG, "Replacing UPI transaction ${candidateForReplacement.id} with incoming from $incomingBankName")
                    transactionRepository.deleteTransaction(candidateForReplacement, hardDelete = false)
                } else {
                    val upiDuplicate = upiCandidates.any { existing ->
                        TransactionDeduplication.isSameUpiTransaction(existing, resolvedEntity)
                    }
                    if (upiDuplicate) {
                        Log.d(TAG, "UPI duplicate transaction detected for reference: ${resolvedEntity.reference}")
                        return ProcessingResult(false, reason = "UPI duplicate transaction")
                    }
                }
            }

            // Check for custom merchant mapping
            val customCategory = merchantMappingRepository.getCategoryForMerchant(resolvedEntity.merchantName)
            val entityWithMapping = if (customCategory != null) {
                Log.d(TAG, "Found custom category mapping: ${resolvedEntity.merchantName} -> $customCategory")
                resolvedEntity.copy(category = customCategory)
            } else {
                resolvedEntity
            }

            // Apply rule engine to the transaction
            val activeRules = ruleRepository.getActiveRulesByType(entityWithMapping.transactionType)

            // Check if this transaction should be blocked
            val blockingRule = ruleEngine.shouldBlockTransaction(
                entityWithMapping,
                smsBody,
                activeRules
            )

            if (blockingRule != null) {
                Log.d(TAG, "Transaction blocked by rule: ${blockingRule.name}")
                return ProcessingResult(false, reason = "Blocked by rule: ${blockingRule.name}")
            }

            val (entityWithRules, ruleApplications) = ruleEngine.evaluateRules(
                entityWithMapping,
                smsBody,
                activeRules
            )

            if (ruleApplications.isNotEmpty()) {
                Log.d(TAG, "Applied ${ruleApplications.size} rules to transaction")
            }

            // Check if this transaction matches an active subscription (via prior merchant link or fuzzy match)
            val knownSubId = transactionRepository.findLatestSubscriptionIdByMerchant(entityWithRules.merchantName)
            val matchedSubscription = subscriptionRepository.matchTransactionToSubscription(
                merchantName = entityWithRules.merchantName,
                amount = entityWithRules.amount,
                knownMerchantSubscriptionId = knownSubId
            )

            val rawSmsMerchant = entityWithRules.merchantName
            val finalEntity = if (matchedSubscription != null) {
                Log.d(TAG, "Transaction matched to active subscription: ${matchedSubscription.merchantName}")
                entityWithRules.copy(
                    isRecurring = true,
                    subscriptionId = matchedSubscription.id,
                    billingCycle = matchedSubscription.billingCycle
                )
            } else {
                entityWithRules
            }
            val entityWithPreferredMerchant = if (userPreferencesRepository.useCategoryAsMerchantSms.first()) {
                val preferred = finalEntity.subcategory?.takeIf { it.isNotBlank() } ?: finalEntity.category.takeIf { it.isNotBlank() }
                if (!preferred.isNullOrBlank()) {
                    finalEntity.copy(merchantName = preferred)
                } else {
                    finalEntity
                }
            } else {
                finalEntity
            }
            val ruleModifiedAccount = ruleApplications.any { app ->
                app.fieldsModified.any { it.field == TransactionField.ACCOUNT }
            }
            val finalEntityForInsert = if (!ruleModifiedAccount && entityWithPreferredMerchant.accountId.isNullOrBlank()) {
                accountBalanceRepository.resolveEntityAccountNumber(entityWithPreferredMerchant, parsedTransaction)
            } else {
                entityWithPreferredMerchant
            }

            // Deduplicate against recent manual transactions (e.g. user logged subscription payment manually before SMS arrived)
            val windowHours = TransactionDeduplication.MANUAL_SMS_MATCH_WINDOW_HOURS
            val recentCandidates = transactionRepository.getTransactionsInDateWindow(
                startDate = finalEntityForInsert.dateTime.minusHours(windowHours),
                endDate = finalEntityForInsert.dateTime.plusHours(windowHours)
            )
            val matchingManual = TransactionDeduplication.findMatchingManualTransaction(
                incoming = finalEntityForInsert,
                incomingRawMerchant = rawSmsMerchant,
                candidates = recentCandidates,
                matchedSubscription = matchedSubscription
            )
            if (matchingManual != null) {
                val merged = TransactionDeduplication.mergeSmsIntoManualTransaction(
                    manual = matchingManual,
                    incoming = finalEntityForInsert,
                    smsBody = smsBody,
                    matchedSubscription = matchedSubscription
                )
                balanceUpdateProcessor.updateMergedTransaction(matchingManual, merged)
                transactionRepository.updateTransaction(merged)
                val linkedSubId = merged.subscriptionId
                if (linkedSubId != null) {
                    subscriptionRepository.updateNextPaymentDateAfterCharge(
                        linkedSubId,
                        merged.dateTime.toLocalDate()
                    )
                }
                Log.d(TAG, "Merged incoming SMS into existing manual transaction ${matchingManual.id}")
                return ProcessingResult(true, transactionId = merged.id, reason = "Merged with existing manual transaction")
            }

            val rowId = transactionRepository.insertTransaction(finalEntityForInsert)
            if (rowId != -1L) {
                Log.d(TAG, "Saved new transaction with ID: $rowId${if (finalEntityForInsert.isRecurring) " (Recurring)" else ""}")

                if (matchedSubscription != null) {
                    subscriptionRepository.updateNextPaymentDateAfterCharge(
                        matchedSubscription.id,
                        finalEntityForInsert.dateTime.toLocalDate()
                    )
                }

                // Save rule applications if any rules were applied
                if (ruleApplications.isNotEmpty()) {
                    val applicationsWithId = ruleApplications.map { 
                        it.copy(transactionId = rowId.toString())
                    }
                    ruleTagApplier.applyTagModifications(rowId, applicationsWithId, finalEntityForInsert.ownerId.ifBlank { null })
                    ruleRepository.saveRuleApplications(applicationsWithId)
                }

                // Process balance updates
                balanceUpdateProcessor.process(parsedTransaction, finalEntityForInsert, rowId)

                return ProcessingResult(true, transactionId = rowId)
            } else {
                Log.d(TAG, "Transaction already exists (duplicate)")
                return ProcessingResult(false, reason = "Duplicate transaction")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error saving transaction: ${e.message}")
            return ProcessingResult(false, reason = e.message)
        }
    }

}
