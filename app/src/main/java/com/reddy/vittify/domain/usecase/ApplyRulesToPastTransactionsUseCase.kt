package com.reddy.vittify.domain.usecase

import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.model.isLocalOwnerRecord
import com.reddy.vittify.domain.model.rule.TransactionRule
import com.reddy.vittify.domain.repository.RuleRepository
import com.reddy.vittify.domain.service.RuleEngine
import com.reddy.vittify.domain.service.RuleTagApplier
import com.reddy.vittify.domain.service.TransactionBalanceService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

data class BatchApplyResult(
    val totalProcessed: Int,
    val totalUpdated: Int,
    val totalDeleted: Int = 0,
    val errors: List<String> = emptyList()
)

class ApplyRulesToPastTransactionsUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val ruleRepository: RuleRepository,
    private val ruleEngine: RuleEngine,
    private val ruleTagApplier: RuleTagApplier,
    private val transactionBalanceService: TransactionBalanceService,
    private val p2pPreferences: P2pSyncPreferencesRepository? = null
) {
    /**
     * Apply a specific rule to all past transactions
     */
    suspend fun applyRuleToAllTransactions(
        rule: TransactionRule,
        onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> }
    ): BatchApplyResult {
        val allTransactions = transactionRepository.getAllTransactionsList()
        return processTransactionsWithRule(allTransactions, rule, onProgress)
    }

    /**
     * Apply a specific rule to uncategorized transactions only
     */
    suspend fun applyRuleToUncategorizedTransactions(
        rule: TransactionRule,
        onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> }
    ): BatchApplyResult {
        val uncategorizedTransactions = transactionRepository.getUncategorizedTransactions()
        return processTransactionsWithRule(uncategorizedTransactions, rule, onProgress)
    }

    /**
     * Apply all active rules to all past transactions
     */
    suspend fun applyAllActiveRulesToTransactions(
        onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> }
    ): BatchApplyResult {
        val activeRules = ruleRepository.getActiveRules()
        val allTransactions = transactionRepository.getAllTransactionsList()
        return processTransactionsWithRules(allTransactions, activeRules, onProgress)
    }

    private suspend fun processTransactionsWithRule(
        transactions: List<TransactionEntity>,
        rule: TransactionRule,
        onProgress: (processed: Int, total: Int) -> Unit
    ): BatchApplyResult = processTransactionsWithRules(transactions, listOf(rule), onProgress)

    private suspend fun processTransactionsWithRules(
        transactions: List<TransactionEntity>,
        rules: List<TransactionRule>,
        onProgress: (processed: Int, total: Int) -> Unit
    ): BatchApplyResult {
        var totalUpdated = 0
        var totalDeleted = 0
        val errors = mutableListOf<String>()

        transactions.forEachIndexed { index, transaction ->
            onProgress(index + 1, transactions.size)

            try {
                if (transaction.isDeleted) {
                    return@forEachIndexed
                }
                if (p2pPreferences != null && !isLocalOwnerRecord(
                        ownerId = transaction.ownerId,
                        myDeviceId = p2pPreferences.getDeviceId(),
                        partnerDeviceId = p2pPreferences.getPartnerUserId()
                    )
                ) {
                    return@forEachIndexed
                }

                val smsBody = transaction.smsBody
                val blockingRule = ruleEngine.shouldBlockTransaction(transaction, smsBody, rules)

                if (blockingRule != null) {
                    // Soft-delete via repository so account balances are reverted and sync is tracked
                    transactionRepository.deleteTransaction(transaction, hardDelete = false)
                    totalDeleted++
                } else {
                    val (updatedTransaction, ruleApplications) = ruleEngine.evaluateRules(
                        transaction,
                        smsBody,
                        rules
                    )

                    if (ruleApplications.isNotEmpty()) {
                        transactionBalanceService.updateTransaction(transaction, updatedTransaction)
                        transactionRepository.updateTransaction(updatedTransaction)
                        ruleTagApplier.applyTagModifications(transaction.id, ruleApplications, transaction.ownerId.ifBlank { null })
                        ruleRepository.saveRuleApplications(ruleApplications)
                        totalUpdated++
                    }
                }
            } catch (e: Exception) {
                errors.add("Error processing transaction ${transaction.id}: ${e.message}")
            }
        }

        return BatchApplyResult(
            totalProcessed = transactions.size,
            totalUpdated = totalUpdated,
            totalDeleted = totalDeleted,
            errors = errors
        )
    }

    /**
     * Preview what would happen if rules were applied (without actually applying)
     */
    suspend fun previewRuleApplication(
        rule: TransactionRule,
        limit: Int = 10
    ): Flow<List<Pair<TransactionEntity, TransactionEntity>>> = flow {
        val transactions = transactionRepository.getAllTransactionsList()
            .filter { tx ->
                p2pPreferences == null || isLocalOwnerRecord(
                    ownerId = tx.ownerId,
                    myDeviceId = p2pPreferences.getDeviceId(),
                    partnerDeviceId = p2pPreferences.getPartnerUserId()
                )
            }
            .take(limit)
        val previews = mutableListOf<Pair<TransactionEntity, TransactionEntity>>()

        transactions.forEach { transaction ->
            val smsBody = transaction.smsBody
            val (updatedTransaction, ruleApplications) = ruleEngine.evaluateRules(
                transaction,
                smsBody,
                listOf(rule)
            )

            if (ruleApplications.isNotEmpty()) {
                previews.add(transaction to updatedTransaction)
            }
        }

        emit(previews)
    }
}