package com.reddy.vittify.data.repository

import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.data.database.VittifyDatabase
import com.reddy.vittify.data.database.dao.*
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.model.*
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.SyncChangeTracker
import com.reddy.vittify.data.sync.model.SyncChangeEntity
import com.reddy.vittify.data.sync.model.isLocalOwnerRecord
import com.reddy.vittify.data.sync.model.isPartnerOwnerRecord
import com.reddy.vittify.domain.model.BalanceCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.Duration
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DataSanitizationRepository @Inject constructor(
    private val database: VittifyDatabase,
    private val transactionDao: TransactionDao,
    private val accountBalanceDao: AccountBalanceDao,
    private val cardDao: CardDao,
    private val subscriptionDao: SubscriptionDao,
    private val budgetDao: BudgetDao,
    private val unrecognizedSmsDao: UnrecognizedSmsDao,
    private val transactionRepository: dagger.Lazy<TransactionRepository>,
    private val accountBalanceRepository: dagger.Lazy<AccountBalanceRepository>,
    private val cardRepository: dagger.Lazy<CardRepository>,
    private val p2pPreferences: dagger.Lazy<P2pSyncPreferencesRepository>,
    private val syncChangeTracker: dagger.Lazy<SyncChangeTracker>,
    private val currencyConversionService: CurrencyConversionService
) {

    private fun isPartnerOwner(ownerId: String, myDeviceId: String, partnerUserId: String?, pairedDeviceIds: Set<String> = emptySet()): Boolean {
        if (isPartnerOwnerRecord(ownerId, myDeviceId, partnerUserId)) return true
        return ownerId.isNotBlank() && ownerId != myDeviceId && ownerId in pairedDeviceIds
    }

    private fun isLocalScope(ownerId: String): Boolean {
        val prefs = p2pPreferences.get()
        return isLocalOwnerRecord(ownerId, prefs.getDeviceId(), prefs.getPartnerDeviceId())
    }

    suspend fun runFullAudit(
        myDeviceId: String,
        partnerUserId: String?,
        pairedDeviceIds: Set<String>,
        hiddenAccountKeys: Set<String>
    ): DataHealthAudit = withContext(Dispatchers.IO) {
        // 1. Fetch raw data
        val allTransactions = transactionDao.getAllTransactionsIncludingDeleted().first()
        val activeTransactions = allTransactions.filter { !it.isDeleted }
        val allAccounts = accountBalanceDao.getAllBalances().first()
        val allCards = cardDao.getAllCards().first()
        val allSubscriptions = subscriptionDao.getAllSubscriptions().first()
        val allBudgets = budgetDao.getAllBudgets().first()
        val allUnrecognizedSms = unrecognizedSmsDao.getAllUnrecognizedSms().first()

        val localActiveTransactions = activeTransactions.filter { !isPartnerOwner(it.ownerId, myDeviceId, partnerUserId, pairedDeviceIds) }
        val localAllTransactions = allTransactions.filter { !isPartnerOwner(it.ownerId, myDeviceId, partnerUserId, pairedDeviceIds) }
        val localAccounts = allAccounts.filter { !isPartnerOwner(it.ownerId, myDeviceId, partnerUserId, pairedDeviceIds) }
        val localCards = allCards.filter { !isPartnerOwner(it.ownerId, myDeviceId, partnerUserId, pairedDeviceIds) }
        val localSubscriptions = allSubscriptions.filter { !isPartnerOwner(it.ownerId, myDeviceId, partnerUserId, pairedDeviceIds) }
        val localBudgets = allBudgets.filter { !isPartnerOwner(it.ownerId, myDeviceId, partnerUserId, pairedDeviceIds) }

        val knownOwnerIds = buildSet {
            if (myDeviceId.isNotBlank()) add(myDeviceId)
            if (!partnerUserId.isNullOrBlank()) add(partnerUserId)
            addAll(pairedDeviceIds.filter { it.isNotBlank() })
        }

        val allAccountMapById = allAccounts.associateBy { it.id }
        val localAccountMapById = localAccounts.associateBy { it.id }
        val localAccountLast4Set = localAccounts.map { it.accountLast4.trim().lowercase() }.toSet()

        // 2. Ownership Issues
        val unassignedTxns = activeTransactions.filter { it.ownerId.isBlank() }
        val unassignedAccs = allAccounts.filter { it.ownerId.isBlank() }
        val unassignedCards = allCards.filter { it.ownerId.isBlank() }
        val unassignedSubs = allSubscriptions.filter { it.ownerId.isBlank() }
        val unassignedBudgets = allBudgets.filter { it.ownerId.isBlank() }

        val foreignTxns = activeTransactions.filter { it.ownerId.isNotBlank() && it.ownerId !in knownOwnerIds }
        val foreignAccs = allAccounts.filter { it.ownerId.isNotBlank() && it.ownerId !in knownOwnerIds }
        val foreignCards = allCards.filter { it.ownerId.isNotBlank() && it.ownerId !in knownOwnerIds }
        val foreignSubs = allSubscriptions.filter { it.ownerId.isNotBlank() && it.ownerId !in knownOwnerIds }
        val foreignBudgets = allBudgets.filter { it.ownerId.isNotBlank() && it.ownerId !in knownOwnerIds }

        val ownerMismatchedTxns = localActiveTransactions.filter { tx ->
            val linkedAcc = tx.accountId?.let { allAccountMapById[it] }
            linkedAcc != null && linkedAcc.ownerId.isNotBlank() && tx.ownerId.isNotBlank() && linkedAcc.ownerId != tx.ownerId
        }

        val ownershipIssue = OwnershipIssue(
            unassignedTransactions = unassignedTxns,
            unassignedAccounts = unassignedAccs,
            unassignedCards = unassignedCards,
            unassignedSubscriptions = unassignedSubs,
            unassignedBudgets = unassignedBudgets,
            foreignTransactions = foreignTxns,
            foreignAccounts = foreignAccs,
            foreignCards = foreignCards,
            foreignSubscriptions = foreignSubs,
            foreignBudgets = foreignBudgets,
            ownerMismatchedTransactions = ownerMismatchedTxns
        )

        // 3. Account Health Issues (local-owned records only)
        val duplicateAccountGroups = localAccounts
            .filter { !it.isWallet && !it.accountLast4.equals("wallet", ignoreCase = true) }
            .groupBy { "${it.bankName.trim().lowercase()}|${it.accountLast4.trim().lowercase()}" }
            .filter { (key, list) -> key.isNotBlank() && list.size > 1 }

        val badAccounts = localAccounts.filter { acc ->
            if (acc.isWallet || acc.accountLast4.equals("wallet", ignoreCase = true)) false
            else {
                val last4 = acc.accountLast4.trim()
                val invalidLast4 = last4.length != 4 || !last4.all { it.isDigit() }
                val missingBank = acc.bankName.isBlank() || acc.bankName.equals("Unknown", ignoreCase = true)
                invalidLast4 || missingBank
            }
        }

        val orphanedCards = localCards.filter { card ->
            if (card.cardType == com.reddy.vittify.data.database.entity.CardType.DEBIT) {
                val cardAccId = card.accountId?.ifBlank { null }
                if (cardAccId != null) {
                    cardAccId !in localAccountMapById
                } else {
                    val cardAccLast4 = card.accountLast4?.trim()?.lowercase() ?: ""
                    cardAccLast4.isBlank() || cardAccLast4 !in localAccountLast4Set
                }
            } else {
                false
            }
        }

        val hiddenAccounts = localAccounts.filter { acc ->
            hiddenAccountKeys.contains(acc.id) ||
                hiddenAccountKeys.contains("${acc.bankName}_${acc.accountLast4}")
        }

        // Account Discrepancies (Unified with AccountAudit single source of truth, owner-isolated)
        val discrepancies = mutableListOf<AccountDiscrepancy>()
        val ghostAccounts = mutableListOf<AccountBalanceEntity>()

        localAccounts.forEach { acc ->
            val accTxns = transactionRepository.get().getTransactionsForAccount(
                accountId = acc.id,
                bankName = acc.bankName,
                accountLast4 = acc.accountLast4
            ).filter { !isPartnerOwner(it.ownerId, myDeviceId, partnerUserId, pairedDeviceIds) }

            if (accTxns.isEmpty() && acc.balance.compareTo(BigDecimal.ZERO) == 0) {
                if (!acc.isWallet && !acc.accountLast4.equals("wallet", ignoreCase = true)) {
                    ghostAccounts.add(acc)
                }
            } else if (accTxns.isNotEmpty()) {
                val convertedAmounts = if (acc.currency.isNotBlank()) {
                    accTxns
                        .filter { it.currency.isNotBlank() && !it.currency.equals(acc.currency, ignoreCase = true) }
                        .associate { tx ->
                            tx.id to currencyConversionService.convertAmount(
                                amount = tx.amount,
                                fromCurrency = tx.currency,
                                toCurrency = acc.currency,
                                date = tx.dateTime.toLocalDate()
                            )
                        }
                } else emptyMap()
                val audit = BalanceCalculator.computeAccountAudit(acc, accTxns, convertedAmounts)
                if (!audit.isHealthy) {
                    discrepancies.add(
                        AccountDiscrepancy(
                            account = acc,
                            currentBalance = acc.balance,
                            expectedBalance = audit.expectedBalance,
                            discrepancy = audit.discrepancy
                        )
                    )
                }
            }
        }

        val accountHealthIssue = AccountHealthIssue(
            duplicateAccountGroups = duplicateAccountGroups,
            badAccounts = badAccounts,
            orphanedCards = orphanedCards,
            hiddenAccounts = hiddenAccounts,
            discrepancies = discrepancies,
            ghostAccounts = ghostAccounts
        )

        // 4. Transaction Anomalies (local-owned records only)
        val duplicateTxnGroups = BalanceCalculator.findDuplicateTransactions(localActiveTransactions)

        val orphanedTxns = localActiveTransactions.filter { tx ->
            val accIdOrphan = !tx.accountId.isNullOrBlank() && tx.accountId !in localAccountMapById
            val fromIdOrphan = !tx.fromAccountId.isNullOrBlank() && tx.fromAccountId !in localAccountMapById
            val toIdOrphan = !tx.toAccountId.isNullOrBlank() && tx.toAccountId !in localAccountMapById
            accIdOrphan || fromIdOrphan || toIdOrphan
        }

        val corruptedTxns = localActiveTransactions.filter { tx ->
            tx.amount <= BigDecimal.ZERO && !tx.transactionType.isBalanceMarker()
        }

        val blankMerchantTxns = localActiveTransactions.filter { tx ->
            val m = tx.merchantName.trim().lowercase()
            m.isBlank() || m == "unknown" || m == "null" || m == "n/a"
        }

        val now = LocalDateTime.now()
        val extremeDateTxns = localActiveTransactions.filter { tx ->
            tx.dateTime.isAfter(now.plusDays(1)) || tx.dateTime.year < 2000
        }

        val transactionAnomalyIssue = TransactionAnomalyIssue(
            duplicateGroups = duplicateTxnGroups,
            orphanedTransactions = orphanedTxns,
            corruptedTransactions = corruptedTxns,
            blankMerchantTransactions = blankMerchantTxns,
            extremeDateTransactions = extremeDateTxns
        )

        // 5. System / Junk Issues (local-owned records only)
        val sampleTxnCount = localAllTransactions.count { it.isSample }
        val sampleAccCount = localAccounts.count { it.isSample }
        val sampleCardCount = localCards.count { it.isSample }
        val sampleSubCount = localSubscriptions.count { it.isSample }
        val sampleBudgetCount = localBudgets.count { it.isSample }
        val archivedCount = localAllTransactions.count { it.isDeleted }

        val systemJunkIssue = SystemJunkIssue(
            sampleTransactionsCount = sampleTxnCount,
            sampleAccountsCount = sampleAccCount,
            sampleCardsCount = sampleCardCount,
            sampleSubscriptionsCount = sampleSubCount,
            sampleBudgetsCount = sampleBudgetCount,
            unrecognizedSmsCount = allUnrecognizedSms.size,
            archivedTransactionsCount = archivedCount
        )

        // 6. Calculate Overall Health Score
        val totalScanned = localActiveTransactions.size + localAccounts.size + localCards.size + localSubscriptions.size + localBudgets.size
        val totalIssues = ownershipIssue.totalIssuesCount +
                accountHealthIssue.totalIssuesCount +
                transactionAnomalyIssue.totalIssuesCount +
                systemJunkIssue.totalSampleCount

        // Deductions weighted by severity
        val penalty = (accountHealthIssue.discrepancies.size * 12) +
                (accountHealthIssue.duplicateAccountGroups.size * 10) +
                (accountHealthIssue.badAccounts.size * 8) +
                (transactionAnomalyIssue.corruptedTransactions.size * 10) +
                (transactionAnomalyIssue.totalDuplicateTxnCount * 5) +
                (ownershipIssue.totalIssuesCount * 3) +
                (transactionAnomalyIssue.orphanedTransactions.size * 4) +
                (systemJunkIssue.totalSampleCount * 2)

        val healthScore = (100 - penalty).coerceIn(0, 100)

        DataHealthAudit(
            healthScore = healthScore,
            totalRecordsScanned = totalScanned,
            totalIssuesFound = totalIssues,
            ownership = ownershipIssue,
            accounts = accountHealthIssue,
            transactions = transactionAnomalyIssue,
            system = systemJunkIssue
        )
    }

    // --- Sanitization Mutation Methods ---

    suspend fun updateAccount(account: AccountBalanceEntity): SanitizationOperationResult = withContext(Dispatchers.IO) {
        try {
            if (!isLocalScope(account.ownerId)) {
                return@withContext SanitizationOperationResult(false, "Cannot modify a partner-owned account in Data Sanitization.")
            }
            val existing = accountBalanceRepository.get().getLatestBalanceForLocalOwner(account.bankName, account.accountLast4)
            if (existing != null && existing.id != account.id) {
                return@withContext SanitizationOperationResult(false, "An account with ${account.bankName} (••• ${account.accountLast4}) already exists.")
            }
            val updated = account.copy(updatedAt = LocalDateTime.now())
            accountBalanceRepository.get().updateBalance(updated)
            SanitizationOperationResult(true, "Account format updated successfully", 1)
        } catch (e: Exception) {
            SanitizationOperationResult(false, "Failed to update account: ${e.message}")
        }
    }

    suspend fun claimAllUnassigned(myDeviceId: String): SanitizationOperationResult = withContext(Dispatchers.IO) {
        try {
            val txns = transactionDao.updateOwnerIdForBlank(myDeviceId)
            val accs = accountBalanceDao.updateOwnerIdForBlank(myDeviceId)
            val cards = cardDao.updateOwnerIdForBlank(myDeviceId)
            val subs = subscriptionDao.updateOwnerIdForBlank(myDeviceId)
            val budgets = budgetDao.updateOwnerIdForBlank(myDeviceId)
            val total = txns + accs + cards + subs + budgets
            SanitizationOperationResult(true, "Claimed $total unassigned records as yours", total)
        } catch (e: Exception) {
            SanitizationOperationResult(false, "Failed to claim unassigned records: ${e.message}")
        }
    }

    suspend fun claimAccount(accountId: String, myDeviceId: String): SanitizationOperationResult = withContext(Dispatchers.IO) {
        try {
            val acc = accountBalanceDao.getAccountById(accountId)
            if (acc != null && !isLocalScope(acc.ownerId)) {
                return@withContext SanitizationOperationResult(false, "Cannot claim partner's account")
            }
            accountBalanceDao.updateOwnerIdForAccount(accountId, myDeviceId)
            accountBalanceDao.getAccountById(accountId)?.let {
                syncChangeTracker.get().trackAccount(it.copy(updatedAt = LocalDateTime.now()), SyncChangeEntity.OP_UPDATE)
            }
            SanitizationOperationResult(true, "Account claimed to your device", 1)
        } catch (e: Exception) {
            SanitizationOperationResult(false, "Failed to claim account: ${e.message}")
        }
    }

    suspend fun claimCard(cardId: Long, myDeviceId: String): SanitizationOperationResult = withContext(Dispatchers.IO) {
        try {
            val card = cardDao.getCardById(cardId)
            if (card != null && !isLocalScope(card.ownerId)) {
                return@withContext SanitizationOperationResult(false, "Cannot claim partner's card")
            }
            cardDao.updateOwnerIdForCard(cardId, myDeviceId)
            cardDao.getCardById(cardId)?.let {
                syncChangeTracker.get().trackCard(it.copy(updatedAt = LocalDateTime.now()), SyncChangeEntity.OP_UPDATE)
            }
            SanitizationOperationResult(true, "Card claimed to your device", 1)
        } catch (e: Exception) {
            SanitizationOperationResult(false, "Failed to claim card: ${e.message}")
        }
    }

    suspend fun deleteCard(cardId: Long): SanitizationOperationResult = withContext(Dispatchers.IO) {
        try {
            val card = cardDao.getCardById(cardId)
            if (card != null && !isLocalScope(card.ownerId)) {
                return@withContext SanitizationOperationResult(false, "Cannot delete partner's card")
            }
            cardRepository.get().deleteCard(cardId)
            SanitizationOperationResult(true, "Card removed", 1)
        } catch (e: Exception) {
            SanitizationOperationResult(false, "Failed to delete card: ${e.message}")
        }
    }

    suspend fun reassignForeignRecords(fromOwnerId: String, toOwnerId: String): SanitizationOperationResult = withContext(Dispatchers.IO) {
        try {
            val prefs = p2pPreferences.get()
            if (isPartnerOwner(fromOwnerId, prefs.getDeviceId(), prefs.getPartnerDeviceId())) {
                return@withContext SanitizationOperationResult(false, "Cannot reassign partner's records")
            }
            val txns = transactionDao.updateOwnerIdForOwner(fromOwnerId, toOwnerId)
            val accs = accountBalanceDao.updateOwnerIdForOwner(fromOwnerId, toOwnerId)
            val cards = cardDao.updateOwnerIdForOwner(fromOwnerId, toOwnerId)
            val subs = subscriptionDao.updateOwnerIdForOwner(fromOwnerId, toOwnerId)
            val budgets = budgetDao.updateOwnerIdForOwner(fromOwnerId, toOwnerId)
            val total = txns + accs + cards + subs + budgets
            SanitizationOperationResult(true, "Reassigned $total records", total)
        } catch (e: Exception) {
            SanitizationOperationResult(false, "Failed to reassign records: ${e.message}")
        }
    }

    suspend fun alignTransactionOwnersWithAccounts(): SanitizationOperationResult = withContext(Dispatchers.IO) {
        try {
            val accountsById = accountBalanceDao.getAllBalances().first().associateBy { it.id }
            val localTxns = transactionDao.getAllTransactionsIncludingDeleted().first()
                .filter { isLocalScope(it.ownerId) }
            var aligned = 0
            val now = LocalDateTime.now()
            localTxns.forEach { tx ->
                val acc = tx.accountId?.let { accountsById[it] } ?: return@forEach
                if (acc.ownerId.isNotBlank() && isLocalScope(acc.ownerId) && tx.ownerId != acc.ownerId) {
                    transactionRepository.get().updateTransaction(tx.copy(ownerId = acc.ownerId, updatedAt = now))
                    aligned++
                }
            }
            SanitizationOperationResult(true, "Aligned $aligned transactions with their bank account owners", aligned)
        } catch (e: Exception) {
            SanitizationOperationResult(false, "Failed to align owners: ${e.message}")
        }
    }

    suspend fun autoDeduplicateAll(duplicateGroups: List<DuplicateTransactionGroup>): SanitizationOperationResult = withContext(Dispatchers.IO) {
        try {
            // Keep the first record in each group, delete the subsequent local ones via repository
            // so affected account balances are reverted and sync changes are tracked.
            val redundantTxns = duplicateGroups
                .flatMap { group -> group.transactions.drop(1) }
                .filter { isLocalScope(it.ownerId) }
                .distinctBy { it.id }
            if (redundantTxns.isNotEmpty()) {
                transactionRepository.get().deleteTransactions(redundantTxns, hardDelete = true)
            }
            SanitizationOperationResult(true, "Removed ${redundantTxns.size} duplicate transactions", redundantTxns.size)
        } catch (e: Exception) {
            SanitizationOperationResult(false, "Failed to deduplicate: ${e.message}")
        }
    }

    suspend fun deleteCorruptedTransactions(): SanitizationOperationResult = withContext(Dispatchers.IO) {
        try {
            val corrupted = transactionDao.getAllTransactions().first()
                .filter { !it.isDeleted && it.amount <= BigDecimal.ZERO && !it.transactionType.isBalanceMarker() && isLocalScope(it.ownerId) }
            if (corrupted.isNotEmpty()) {
                transactionRepository.get().deleteTransactions(corrupted, hardDelete = true)
            }
            SanitizationOperationResult(true, "Deleted ${corrupted.size} corrupted zero-amount transactions", corrupted.size)
        } catch (e: Exception) {
            SanitizationOperationResult(false, "Failed to delete corrupted transactions: ${e.message}")
        }
    }

    suspend fun purgeTrashTransactions(): SanitizationOperationResult = withContext(Dispatchers.IO) {
        try {
            transactionRepository.get().permanentlyDeleteAllArchivedTransactions()
            SanitizationOperationResult(true, "Archived trash purged permanently", 1)
        } catch (e: Exception) {
            SanitizationOperationResult(false, "Failed to purge trash: ${e.message}")
        }
    }

    suspend fun purgeSampleData(): SanitizationOperationResult = withContext(Dispatchers.IO) {
        try {
            transactionDao.deleteSampleTransactions()
            accountBalanceDao.deleteSampleBalances()
            cardDao.deleteSampleCards()
            subscriptionDao.deleteSampleSubscriptions()
            budgetDao.deleteSampleBudgets()
            SanitizationOperationResult(true, "All demo and sample data removed successfully", 1)
        } catch (e: Exception) {
            SanitizationOperationResult(false, "Failed to remove sample data: ${e.message}")
        }
    }

    suspend fun purgeUnrecognizedSms(): SanitizationOperationResult = withContext(Dispatchers.IO) {
        try {
            val purged = unrecognizedSmsDao.purgeAll()
            SanitizationOperationResult(true, "Purged $purged unrecognized messages", purged)
        } catch (e: Exception) {
            SanitizationOperationResult(false, "Failed to purge unrecognized SMS: ${e.message}")
        }
    }

    suspend fun fixAccountDiscrepancy(accountId: String, expectedBalance: BigDecimal): SanitizationOperationResult = withContext(Dispatchers.IO) {
        try {
            val acc = accountBalanceDao.getAccountById(accountId)
            if (acc != null && !isLocalScope(acc.ownerId)) {
                return@withContext SanitizationOperationResult(false, "Cannot modify partner's account balance")
            }
            accountBalanceRepository.get().updateBalanceById(accountId, expectedBalance)
            SanitizationOperationResult(true, "Account balance updated to match verified ledger", 1)
        } catch (e: Exception) {
            SanitizationOperationResult(false, "Failed to fix balance: ${e.message}")
        }
    }

    suspend fun fixAllAccountDiscrepancies(discrepancies: List<AccountDiscrepancy>): SanitizationOperationResult = withContext(Dispatchers.IO) {
        try {
            var count = 0
            discrepancies.filter { isLocalScope(it.account.ownerId) }.forEach { disc ->
                accountBalanceRepository.get().updateBalanceById(disc.account.id, disc.expectedBalance)
                count++
            }
            SanitizationOperationResult(true, "Updated $count account balances to match verified ledgers", count)
        } catch (e: Exception) {
            SanitizationOperationResult(false, "Failed to fix balances: ${e.message}")
        }
    }

    suspend fun mergeAccounts(
        targetAccount: AccountBalanceEntity,
        sourceAccounts: List<AccountBalanceEntity>,
        newBalance: BigDecimal?
    ): SanitizationOperationResult = withContext(Dispatchers.IO) {
        try {
            if (!isLocalScope(targetAccount.ownerId) || sourceAccounts.any { !isLocalScope(it.ownerId) }) {
                return@withContext SanitizationOperationResult(false, "Only your own accounts can be merged together")
            }
            val latestTarget = accountBalanceDao.getAccountById(targetAccount.id) ?: targetAccount
            val targetSigned = if (latestTarget.isCreditCard) latestTarget.balance.negate() else latestTarget.balance
            val mergedSourcesSigned = sourceAccounts.fold(BigDecimal.ZERO) { acc, src ->
                val latestSrc = accountBalanceDao.getAccountById(src.id) ?: src
                val converted = if (!latestSrc.currency.equals(latestTarget.currency, ignoreCase = true)) {
                    currencyConversionService.convertAmount(
                        amount = latestSrc.balance,
                        fromCurrency = latestSrc.currency,
                        toCurrency = latestTarget.currency
                    )
                } else {
                    latestSrc.balance
                }
                val signed = if (latestSrc.isCreditCard) converted.negate() else converted
                acc + signed
            }
            val combinedSigned = targetSigned + mergedSourcesSigned
            val combinedBalance = if (latestTarget.isCreditCard) combinedSigned.negate() else combinedSigned

            sourceAccounts.forEach { source ->
                val latestSrc = accountBalanceDao.getAccountById(source.id) ?: source
                if (latestSrc.isCreditCard != latestTarget.isCreditCard) {
                    val srcTxns = transactionRepository.get().getTransactionsForAccount(
                        accountId = latestSrc.id,
                        bankName = latestSrc.bankName,
                        accountLast4 = latestSrc.accountLast4
                    ).filter { isLocalScope(it.ownerId) }
                    srcTxns.forEach { tx ->
                        if (!BalanceCalculator.matchesPrimaryAccount(latestSrc, tx)) return@forEach
                        when (tx.transactionType) {
                            com.reddy.vittify.data.database.entity.TransactionType.INITIAL_BALANCE -> {
                                transactionRepository.get().updateTransaction(
                                    tx.copy(amount = tx.amount.negate(), updatedAt = LocalDateTime.now())
                                )
                            }
                            com.reddy.vittify.data.database.entity.TransactionType.CREDIT -> {
                                val mapped = if (latestSrc.isCreditCard) {
                                    com.reddy.vittify.data.database.entity.TransactionType.EXPENSE
                                } else {
                                    com.reddy.vittify.data.database.entity.TransactionType.INCOME
                                }
                                transactionRepository.get().updateTransaction(
                                    tx.copy(transactionType = mapped, updatedAt = LocalDateTime.now())
                                )
                            }
                            else -> Unit
                        }
                    }
                }
                transactionRepository.get().updateAccountIdForTransactions(
                    oldAccountId = source.id,
                    newAccountId = targetAccount.id
                )
                accountBalanceRepository.get().deleteAccountById(source.id)
            }
            val targetNewBalance = newBalance ?: combinedBalance
            accountBalanceRepository.get().updateBalanceById(targetAccount.id, targetNewBalance)
            SanitizationOperationResult(true, "Accounts successfully merged into ${targetAccount.bankName}", sourceAccounts.size)
        } catch (e: Exception) {
            SanitizationOperationResult(false, "Failed to merge accounts: ${e.message}")
        }
    }

    suspend fun deleteAccount(account: AccountBalanceEntity): SanitizationOperationResult = withContext(Dispatchers.IO) {
        try {
            if (!isLocalScope(account.ownerId)) {
                return@withContext SanitizationOperationResult(false, "Cannot delete partner's account")
            }
            transactionRepository.get().handleAccountDeletion(account.bankName, account.accountLast4, listOf(account.id))
            accountBalanceRepository.get().deleteAccountById(account.id)
            SanitizationOperationResult(true, "Account and associated transactions handled", 1)
        } catch (e: Exception) {
            SanitizationOperationResult(false, "Failed to delete account: ${e.message}")
        }
    }

    suspend fun deleteTransaction(transactionId: Long): SanitizationOperationResult = withContext(Dispatchers.IO) {
        try {
            val tx = transactionDao.getTransactionById(transactionId)
            if (tx != null && !isLocalScope(tx.ownerId)) {
                return@withContext SanitizationOperationResult(false, "Cannot delete partner's transaction")
            }
            transactionRepository.get().deleteTransactionById(transactionId, hardDelete = true)
            SanitizationOperationResult(true, "Transaction deleted", 1)
        } catch (e: Exception) {
            SanitizationOperationResult(false, "Failed to delete transaction: ${e.message}")
        }
    }

    suspend fun unlinkOrphanedTransactions(transactionIds: List<Long> = emptyList()): SanitizationOperationResult = withContext(Dispatchers.IO) {
        try {
            val allTxns = transactionDao.getAllTransactionsIncludingDeleted().first()
            val accIds = accountBalanceDao.getAllBalances().first().filter { isLocalScope(it.ownerId) }.map { it.id }.toSet()
            val targetIdSet = transactionIds.toSet()
            var count = 0
            allTxns.filter { isLocalScope(it.ownerId) }.forEach { tx ->
                if (targetIdSet.isNotEmpty() && tx.id !in targetIdSet) return@forEach
                val clearAccountId = !tx.accountId.isNullOrBlank() && tx.accountId !in accIds
                val clearFromId = !tx.fromAccountId.isNullOrBlank() && tx.fromAccountId !in accIds
                val clearToId = !tx.toAccountId.isNullOrBlank() && tx.toAccountId !in accIds
                if (clearAccountId || clearFromId || clearToId) {
                    transactionRepository.get().updateTransaction(
                        tx.copy(
                            accountId = if (clearAccountId) null else tx.accountId,
                            fromAccountId = if (clearFromId) null else tx.fromAccountId,
                            toAccountId = if (clearToId) null else tx.toAccountId,
                            updatedAt = LocalDateTime.now()
                        )
                    )
                    count++
                }
            }
            SanitizationOperationResult(true, "Unlinked $count transactions from deleted accounts", count)
        } catch (e: Exception) {
            SanitizationOperationResult(false, "Failed to unlink transactions: ${e.message}")
        }
    }

    suspend fun deleteOrphanedTransactions(transactionIds: List<Long>): SanitizationOperationResult = withContext(Dispatchers.IO) {
        try {
            val toDelete = transactionIds.mapNotNull { transactionDao.getTransactionById(it) }
                .filter { isLocalScope(it.ownerId) }
            if (toDelete.isNotEmpty()) {
                transactionRepository.get().deleteTransactions(toDelete, hardDelete = true)
            }
            SanitizationOperationResult(true, "Deleted ${toDelete.size} orphaned transactions", toDelete.size)
        } catch (e: Exception) {
            SanitizationOperationResult(false, "Failed to delete orphaned transactions: ${e.message}")
        }
    }

    suspend fun autoResolveUnknownMerchants(transactions: List<TransactionEntity> = emptyList()): SanitizationOperationResult = withContext(Dispatchers.IO) {
        try {
            val targets = (if (transactions.isNotEmpty()) transactions else {
                val all = transactionDao.getAllTransactionsIncludingDeleted().first().filter { !it.isDeleted }
                all.filter { tx ->
                    val m = tx.merchantName.trim().lowercase()
                    m.isBlank() || m == "unknown" || m == "null" || m == "n/a"
                }
            }).filter { isLocalScope(it.ownerId) }
            var updated = 0
            val now = LocalDateTime.now()
            targets.forEach { tx ->
                val fallback = when {
                    !tx.subcategory.isNullOrBlank() -> tx.subcategory
                    !tx.category.isBlank() && !tx.category.equals("Miscellaneous", ignoreCase = true) -> "${tx.category} Expense"
                    else -> "General Expense"
                }
                transactionRepository.get().updateTransaction(tx.copy(merchantName = fallback, updatedAt = now))
                updated++
            }
            SanitizationOperationResult(true, "Resolved $updated unknown merchant names", updated)
        } catch (e: Exception) {
            SanitizationOperationResult(false, "Failed to resolve merchant names: ${e.message}")
        }
    }

    suspend fun updateMerchantName(transactionId: Long, newName: String): SanitizationOperationResult = withContext(Dispatchers.IO) {
        try {
            val tx = transactionDao.getTransactionById(transactionId)
                ?: return@withContext SanitizationOperationResult(false, "Transaction not found")
            if (!isLocalScope(tx.ownerId)) {
                return@withContext SanitizationOperationResult(false, "Cannot modify partner's transaction")
            }
            transactionRepository.get().updateTransaction(tx.copy(merchantName = newName, updatedAt = LocalDateTime.now()))
            SanitizationOperationResult(true, "Updated merchant name", 1)
        } catch (e: Exception) {
            SanitizationOperationResult(false, "Failed to update merchant name: ${e.message}")
        }
    }
}
