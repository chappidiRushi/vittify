package com.reddy.vittify.domain.model

import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.model.DuplicateTransactionGroup
import java.math.BigDecimal
import java.time.Duration
import java.time.LocalDate

data class LedgerRow(
    val rowNumber: Int,
    val transaction: TransactionEntity,
    val paid: BigDecimal?,
    val income: BigDecimal?,
    val balance: BigDecimal,
    val hasMissingTransactionsBefore: Boolean = false,
    val balanceAfterSnapshot: BigDecimal? = null
)

data class AccountAuditSummary(
    val initialBalance: BigDecimal,
    val expectedBalance: BigDecimal,
    val discrepancy: BigDecimal,
    val totalIncome: BigDecimal,
    val totalExpenses: BigDecimal,
    val totalTransfersIn: BigDecimal,
    val totalTransfersOut: BigDecimal,
    val isHealthy: Boolean,
    val chronologicalTransactions: List<TransactionEntity>,
    val flaggedMissingCount: Int = 0
)

/**
 * Single source of truth for balance calculations.
 *
 * This object contains pure functions that determine how a transaction affects
 * an account balance. All balance math in the app should flow through here.
 *
 * Design principles:
 * - No dependencies — pure math only
 * - Explicit direction for transfers (no fuzzy matching)
 * - Credit card balance = outstanding debt (positive = owed)
 */
object BalanceCalculator {

    /**
     * Direction of money flow for a transfer transaction relative to an account.
     */
    enum class TransferDirection {
        /** Money is leaving this account (balance decreases for savings, debt decreases for CC). */
        SOURCE,
        /** Money is entering this account (balance increases for savings, debt increases for CC). */
        DESTINATION,
        /** Not a transfer, or direction cannot be determined — no balance change. */
        NONE
    }

    /**
     * Calculates the new balance after applying a transaction.
     *
     * For regular accounts (savings/current/wallet):
     * - INCOME / CREDIT → balance increases
     * - EXPENSE / INVESTMENT → balance decreases
     * - TRANSFER as SOURCE → balance decreases
     * - TRANSFER as DESTINATION → balance increases
     *
     * For credit cards (balance = outstanding debt):
     * - EXPENSE / INVESTMENT / CREDIT → debt increases (spent more / card charge)
     * - INCOME → debt decreases (repayment)
     * - TRANSFER as DESTINATION → debt decreases (receiving a payment towards bill)
     * - TRANSFER as SOURCE → debt increases (cash advance or similar)
     *
     * @param currentBalance The account's balance before this transaction.
     * @param amount The transaction amount (always positive).
     * @param transactionType The type of transaction.
     * @param isCreditCard Whether this is a credit card account (balance = outstanding debt).
     * @param direction For TRANSFER transactions, the direction relative to this account.
     *                  Ignored for non-TRANSFER types.
     * @return The new balance after applying the transaction.
     */
    fun apply(
        currentBalance: BigDecimal,
        amount: BigDecimal,
        transactionType: TransactionType,
        isCreditCard: Boolean,
        direction: TransferDirection = TransferDirection.NONE
    ): BigDecimal {
        if (transactionType == TransactionType.BALANCE_UPDATE) {
            return currentBalance
        }

        if (transactionType == TransactionType.TRANSFER) {
            return applyTransfer(currentBalance, amount, isCreditCard, direction)
        }

        return if (isCreditCard) {
            applyCreditCard(currentBalance, amount, transactionType)
        } else {
            applyRegular(currentBalance, amount, transactionType)
        }
    }

    /**
     * Resolves the transfer direction for a given account in a transfer transaction.
     *
     * Uses suffix matching: if the account's last-4 appears as a suffix of `fromAccount`
     * or `toAccount`, the direction is determined. If both or neither match, returns NONE.
     *
     * @param accountLast4 The last-4 digits of the account to resolve direction for.
     * @param fromAccount The source account identifier from the transaction.
     * @param toAccount The destination account identifier from the transaction.
     * @return The resolved transfer direction.
     */
    /**
     * Resolves the transfer direction for a given account in a transfer transaction.
     *
     * Uses suffix matching: if the account's last-4 appears as a suffix of `fromAccount`
     * or `toAccount`, the direction is determined. If both or neither match, returns NONE.
     *
     * @param accountLast4 The last-4 digits of the account to resolve direction for.
     * @param fromAccount The source account identifier from the transaction.
     * @param toAccount The destination account identifier from the transaction.
     * @return The resolved transfer direction.
     */
    fun resolveTransferDirection(
        accountLast4: String,
        fromAccount: String?,
        toAccount: String?
    ): TransferDirection {
        val isSource = isAccountMatch(accountLast4, fromAccount)
        val isDestination = isAccountMatch(accountLast4, toAccount)

        return when {
            isSource && !isDestination -> TransferDirection.SOURCE
            isDestination && !isSource -> TransferDirection.DESTINATION
            // Both match (self-transfer) or neither match — no balance change
            else -> TransferDirection.NONE
        }
    }

    /**
     * Resolves transfer direction using full account context (ID, bank name, last-4, and nickname).
     * Handles accounts without last-4 (e.g. wallets or imported accounts), cross-account transfers,
     * and explicit fromAccountId / toAccountId relations.
     */
    fun resolveTransferDirection(
        accountId: String?,
        bankName: String?,
        accountLast4: String?,
        accountName: String?,
        transaction: TransactionEntity
    ): TransferDirection {
        if (transaction.transactionType != TransactionType.TRANSFER) {
            return TransferDirection.NONE
        }

        // 1. Direct ID matching (most reliable).
        // When both sides carry explicit account IDs, never fall back to fuzzy last-4/name matching
        // so a deleted or unrelated account sharing the same last-4 digits is never matched.
        val hasExplicitSourceId = !transaction.fromAccountId.isNullOrBlank() || !transaction.accountId.isNullOrBlank()
        val hasExplicitDestId = !transaction.toAccountId.isNullOrBlank()

        val isSourceById = accountId != null && (
            transaction.fromAccountId == accountId ||
            (transaction.fromAccountId.isNullOrBlank() && transaction.accountId == accountId)
        )
        val isDestById = accountId != null && transaction.toAccountId == accountId

        if (isSourceById || isDestById) {
            return when {
                isSourceById && !isDestById -> TransferDirection.SOURCE
                isDestById && !isSourceById -> TransferDirection.DESTINATION
                else -> TransferDirection.NONE
            }
        }
        if (hasExplicitSourceId && hasExplicitDestId) {
            return TransferDirection.NONE
        }

        // 2. Account last-4 suffix matching (only for sides without an explicit ID)
        val cleanLast4 = accountLast4?.trim() ?: ""
        if (cleanLast4.isNotEmpty()) {
            val isSourceByLast4 = !hasExplicitSourceId && isAccountMatch(cleanLast4, transaction.fromAccount)
            val isDestByLast4 = !hasExplicitDestId && isAccountMatch(cleanLast4, transaction.toAccount)

            if (isSourceByLast4 || isDestByLast4) {
                return when {
                    isSourceByLast4 && !isDestByLast4 -> TransferDirection.SOURCE
                    isDestByLast4 && !isSourceByLast4 -> TransferDirection.DESTINATION
                    else -> TransferDirection.NONE
                }
            }
        }

        // 3. Bank name & Account name matching (only for sides without an explicit ID)
        val isSourceByName = !hasExplicitSourceId && (
            (!bankName.isNullOrBlank() && transaction.fromAccount?.trim().equals(bankName.trim(), ignoreCase = true)) ||
                (!accountName.isNullOrBlank() && transaction.fromAccount?.trim().equals(accountName.trim(), ignoreCase = true))
            )
        val isDestByName = !hasExplicitDestId && (
            (!bankName.isNullOrBlank() && transaction.toAccount?.trim().equals(bankName.trim(), ignoreCase = true)) ||
                (!accountName.isNullOrBlank() && transaction.toAccount?.trim().equals(accountName.trim(), ignoreCase = true))
            )

        return when {
            isSourceByName && !isDestByName -> TransferDirection.SOURCE
            isDestByName && !isSourceByName -> TransferDirection.DESTINATION
            else -> TransferDirection.NONE
        }
    }

    /**
     * Returns the effective amount for a transaction relative to an account and its direction.
     * For transfers entering an account (DESTINATION), uses targetAmount if available.
     * Otherwise uses convertedAmounts[transaction.id] if present, falling back to transaction.amount.
     */
    @JvmOverloads
    fun getEffectiveAmount(
        transaction: TransactionEntity,
        direction: TransferDirection,
        convertedAmounts: Map<Long, BigDecimal> = emptyMap()
    ): BigDecimal {
        return if (direction == TransferDirection.DESTINATION && transaction.targetAmount != null) {
            transaction.targetAmount
        } else {
            convertedAmounts[transaction.id] ?: transaction.amount
        }
    }

    /**
     * Calculates the net balance effect of a transaction (signed).
     * Positive = balance increases, Negative = balance decreases.
     *
     * Useful for audit calculations where you need the signed delta.
     */
    fun balanceEffect(
        amount: BigDecimal,
        transactionType: TransactionType,
        isCreditCard: Boolean,
        direction: TransferDirection = TransferDirection.NONE
    ): BigDecimal {
        if (transactionType == TransactionType.BALANCE_UPDATE) {
            return BigDecimal.ZERO
        }

        if (transactionType == TransactionType.TRANSFER) {
            return transferEffect(amount, isCreditCard, direction)
        }

        return if (isCreditCard) {
            creditCardEffect(amount, transactionType)
        } else {
            regularEffect(amount, transactionType)
        }
    }

    data class AuditBalances(
        val initialBalance: BigDecimal,
        val expectedBalance: BigDecimal
    )

    /**
     * Sorts transactions chronologically with INITIAL_BALANCE guaranteed first so running
     * balance calculation always starts from the account's opening transaction.
     */
    fun sortChronological(transactions: List<TransactionEntity>): List<TransactionEntity> {
        return transactions.sortedWith(
            compareBy<TransactionEntity> { if (it.transactionType == TransactionType.INITIAL_BALANCE) 0 else 1 }
                .thenBy { it.dateTime }
                .thenBy { it.id }
        )
    }

    /**
     * Calculates expected balance and initial balance strictly from the account's
     * INITIAL_BALANCE transaction and all subsequent transactions (ignoring SMS balanceAfter).
     */
    @JvmOverloads
    fun calculateAuditBalances(
        transactions: List<TransactionEntity>,
        accountLast4: String,
        isCreditCard: Boolean,
        currentBalance: BigDecimal,
        accountId: String? = null,
        bankName: String? = null,
        accountName: String? = null,
        convertedAmounts: Map<Long, BigDecimal> = emptyMap()
    ): AuditBalances {
        val chronologicalTransactions = sortChronological(transactions)
        if (chronologicalTransactions.isEmpty()) {
            return AuditBalances(
                initialBalance = BigDecimal.ZERO,
                expectedBalance = BigDecimal.ZERO
            )
        }

        fun getDirection(t: TransactionEntity): TransferDirection {
            return if (t.transactionType == TransactionType.TRANSFER) {
                if (accountId != null || bankName != null) {
                    resolveTransferDirection(accountId, bankName, accountLast4, accountName, t)
                } else {
                    resolveTransferDirection(accountLast4, t.fromAccount, t.toAccount)
                }
            } else {
                TransferDirection.NONE
            }
        }

        var initialBalance = BigDecimal.ZERO
        var runningBalance = BigDecimal.ZERO

        for (t in chronologicalTransactions) {
            val direction = getDirection(t)
            val effAmount = getEffectiveAmount(t, direction, convertedAmounts)
            val effect = balanceEffect(effAmount, t.transactionType, isCreditCard, direction)
            if (t.transactionType == TransactionType.INITIAL_BALANCE) {
                initialBalance += effect
            }
            runningBalance += effect
        }

        return AuditBalances(
            initialBalance = initialBalance,
            expectedBalance = runningBalance
        )
    }

    /**
     * Unified single-source-of-truth method to compute audit balances and totals for any account.
     * Always calculates strictly from INITIAL_BALANCE forward, and checks any non-null SMS
     * balanceAfter only to flag suspected missing transactions prior to that entry.
     */
    @JvmOverloads
    fun computeAccountAudit(
        account: AccountBalanceEntity,
        transactions: List<TransactionEntity>,
        convertedAmounts: Map<Long, BigDecimal> = emptyMap()
    ): AccountAuditSummary {
        val chronological = sortChronological(transactions)

        fun resolveDirection(tx: TransactionEntity): TransferDirection {
            return resolveTransferDirection(
                accountId = account.id.ifBlank { null },
                bankName = account.bankName,
                accountLast4 = account.accountLast4,
                accountName = account.accountName,
                transaction = tx
            )
        }

        val totalIncome = chronological
            .filter {
                if (account.isCreditCard) {
                    it.transactionType == TransactionType.INCOME
                } else {
                    it.transactionType == TransactionType.INCOME || it.transactionType == TransactionType.CREDIT
                }
            }
            .fold(BigDecimal.ZERO) { acc, t ->
                acc + getEffectiveAmount(t, TransferDirection.NONE, convertedAmounts)
            }

        val totalExpenses = chronological
            .filter {
                if (account.isCreditCard) {
                    it.transactionType == TransactionType.EXPENSE ||
                        it.transactionType == TransactionType.INVESTMENT ||
                        it.transactionType == TransactionType.CREDIT
                } else {
                    it.transactionType == TransactionType.EXPENSE ||
                        it.transactionType == TransactionType.INVESTMENT
                }
            }
            .fold(BigDecimal.ZERO) { acc, t ->
                acc + getEffectiveAmount(t, TransferDirection.NONE, convertedAmounts)
            }

        val totalTransfersIn = chronological
            .filter {
                it.transactionType == TransactionType.TRANSFER &&
                resolveDirection(it) == TransferDirection.DESTINATION
            }
            .fold(BigDecimal.ZERO) { acc, t ->
                acc + getEffectiveAmount(t, TransferDirection.DESTINATION, convertedAmounts)
            }

        val totalTransfersOut = chronological
            .filter {
                it.transactionType == TransactionType.TRANSFER &&
                resolveDirection(it) == TransferDirection.SOURCE
            }
            .fold(BigDecimal.ZERO) { acc, t ->
                acc + getEffectiveAmount(t, TransferDirection.SOURCE, convertedAmounts)
            }

        val auditBalances = calculateAuditBalances(
            transactions = chronological,
            accountLast4 = account.accountLast4,
            isCreditCard = account.isCreditCard,
            currentBalance = account.balance,
            accountId = account.id.ifBlank { null },
            bankName = account.bankName,
            accountName = account.accountName,
            convertedAmounts = convertedAmounts
        )

        val discrepancy = auditBalances.expectedBalance - account.balance
        val ledgerRows = buildLedgerRows(
            account = account,
            chronologicalTransactions = chronological,
            initialBalance = BigDecimal.ZERO,
            convertedAmounts = convertedAmounts
        )
        val flaggedMissingCount = ledgerRows.count { it.hasMissingTransactionsBefore }

        return AccountAuditSummary(
            initialBalance = auditBalances.initialBalance,
            expectedBalance = auditBalances.expectedBalance,
            discrepancy = discrepancy,
            totalIncome = totalIncome,
            totalExpenses = totalExpenses,
            totalTransfersIn = totalTransfersIn,
            totalTransfersOut = totalTransfersOut,
            isHealthy = discrepancy.abs() < BigDecimal("0.01") && flaggedMissingCount == 0,
            chronologicalTransactions = chronological,
            flaggedMissingCount = flaggedMissingCount
        )
    }

    /**
     * Builds chronological bank-statement ledger rows starting from BigDecimal.ZERO so
     * INITIAL_BALANCE sets the opening balance and each transaction's running balance is checked
     * against any recorded balanceAfter snapshot to flag potentially missing earlier transactions.
     */
    @JvmOverloads
    fun buildLedgerRows(
        account: AccountBalanceEntity,
        chronologicalTransactions: List<TransactionEntity>,
        initialBalance: BigDecimal = BigDecimal.ZERO,
        convertedAmounts: Map<Long, BigDecimal> = emptyMap()
    ): List<LedgerRow> {
        var runningBalance = initialBalance
        val tolerance = BigDecimal("0.01")
        return chronologicalTransactions.mapIndexed { index, tx ->
            val direction = if (tx.transactionType == TransactionType.TRANSFER) {
                resolveTransferDirection(
                    accountId = account.id.ifBlank { null },
                    bankName = account.bankName,
                    accountLast4 = account.accountLast4,
                    accountName = account.accountName,
                    transaction = tx
                )
            } else {
                TransferDirection.NONE
            }

            val effAmount = getEffectiveAmount(tx, direction, convertedAmounts)

            val effect = balanceEffect(
                amount = effAmount,
                transactionType = tx.transactionType,
                isCreditCard = account.isCreditCard,
                direction = direction
            )

            runningBalance += effect

            val shouldVerifyBalanceAfter = !tx.transactionType.isBalanceMarker() &&
                tx.balanceAfter != null &&
                direction != TransferDirection.DESTINATION

            val hasMissingBefore = shouldVerifyBalanceAfter &&
                (runningBalance - tx.balanceAfter!!).abs() >= tolerance

            val (paid, income) = when {
                tx.transactionType == TransactionType.INITIAL_BALANCE -> {
                    if (effect >= BigDecimal.ZERO) null to effect else effect.abs() to null
                }
                account.isCreditCard -> {
                    when {
                        effect > BigDecimal.ZERO -> effect to null
                        effect < BigDecimal.ZERO -> null to effect.abs()
                        else -> null to null
                    }
                }
                else -> {
                    when {
                        effect > BigDecimal.ZERO -> null to effect
                        effect < BigDecimal.ZERO -> effect.abs() to null
                        else -> null to null
                    }
                }
            }

            LedgerRow(
                rowNumber = index + 1,
                transaction = tx,
                paid = paid,
                income = income,
                balance = runningBalance,
                hasMissingTransactionsBefore = hasMissingBefore,
                balanceAfterSnapshot = if (hasMissingBefore) tx.balanceAfter else null
            )
        }
    }

    /**
     * Single source of truth for detecting suspected duplicate transactions:
     * - Filters out transactions already marked as intentional (isDuplicateDismissed == true)
     * - Matches identical amount, merchant name (case-insensitive), transaction type, within 5 minutes
     */
    fun findDuplicateTransactions(transactions: List<TransactionEntity>): List<DuplicateTransactionGroup> {
        val nonDismissed = transactions.filter { !it.isDuplicateDismissed }
        val groups = mutableListOf<DuplicateTransactionGroup>()
        val seen = mutableSetOf<Long>()

        for (i in nonDismissed.indices) {
            val current = nonDismissed[i]
            if (current.id in seen) continue

            val duplicates = mutableListOf(current)
            for (j in i + 1 until nonDismissed.size) {
                val other = nonDismissed[j]
                if (other.id in seen) continue

                val sameAmount = current.amount.compareTo(other.amount) == 0
                val sameCurrency = current.currency.equals(other.currency, ignoreCase = true)
                val sameMerchant = current.merchantName.equals(other.merchantName, ignoreCase = true)
                val sameType = current.transactionType == other.transactionType
                val sameOwner = haveCompatibleOwnerContext(current, other)
                val sameAccount = haveCompatibleAccountContext(current, other)
                val withinWindow = kotlin.math.abs(
                    Duration.between(current.dateTime, other.dateTime).toMinutes()
                ) <= 5

                if (sameAmount && sameCurrency && sameMerchant && sameType && sameOwner && sameAccount && withinWindow) {
                    duplicates.add(other)
                    seen.add(other.id)
                }
            }

            if (duplicates.size > 1) {
                seen.add(current.id)
                groups.add(
                    DuplicateTransactionGroup(
                        key = "${current.merchantName}_${current.amount}_${current.id}",
                        transactions = duplicates,
                        amount = current.amount,
                        merchantName = current.merchantName
                    )
                )
            }
        }
        return groups
    }

    private fun haveCompatibleOwnerContext(a: TransactionEntity, b: TransactionEntity): Boolean {
        val ownerA = a.ownerId.trim()
        val ownerB = b.ownerId.trim()
        if (ownerA.isNotEmpty() && ownerB.isNotEmpty() && ownerA != ownerB) return false
        return true
    }

    private fun haveCompatibleAccountContext(a: TransactionEntity, b: TransactionEntity): Boolean {
        val primaryA = a.accountId?.ifBlank { null } ?: a.fromAccountId?.ifBlank { null }
        val primaryB = b.accountId?.ifBlank { null } ?: b.fromAccountId?.ifBlank { null }
        if (primaryA != null && primaryB != null && primaryA != primaryB) return false

        val last4A = a.fromAccount?.trim()?.ifBlank { null }
        val last4B = b.fromAccount?.trim()?.ifBlank { null }
        if (last4A != null && last4B != null && !last4A.equals(last4B, ignoreCase = true)) return false

        if (a.transactionType == TransactionType.TRANSFER) {
            val toIdA = a.toAccountId?.ifBlank { null }
            val toIdB = b.toAccountId?.ifBlank { null }
            if (toIdA != null && toIdB != null && toIdA != toIdB) return false
            if (toIdA == null && toIdB == null) {
                val toLast4A = a.toAccount?.trim()?.ifBlank { null }
                val toLast4B = b.toAccount?.trim()?.ifBlank { null }
                if (toLast4A != null && toLast4B != null && !toLast4A.equals(toLast4B, ignoreCase = true)) return false
            }
        }
        return true
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Private helpers
    // ─────────────────────────────────────────────────────────────────────────

    private fun applyRegular(
        currentBalance: BigDecimal,
        amount: BigDecimal,
        type: TransactionType
    ): BigDecimal = when (type) {
        TransactionType.INITIAL_BALANCE, TransactionType.INCOME, TransactionType.CREDIT -> currentBalance + amount
        TransactionType.EXPENSE, TransactionType.INVESTMENT -> currentBalance - amount
        else -> currentBalance
    }

    private fun applyCreditCard(
        currentBalance: BigDecimal,
        amount: BigDecimal,
        type: TransactionType
    ): BigDecimal = when (type) {
        // Opening debt or spending increases outstanding debt
        TransactionType.INITIAL_BALANCE, TransactionType.EXPENSE, TransactionType.INVESTMENT, TransactionType.CREDIT -> currentBalance + amount
        // Repayments reduce outstanding debt
        TransactionType.INCOME -> currentBalance - amount
        else -> currentBalance
    }

    private fun applyTransfer(
        currentBalance: BigDecimal,
        amount: BigDecimal,
        isCreditCard: Boolean,
        direction: TransferDirection
    ): BigDecimal = when (direction) {
        TransferDirection.SOURCE -> {
            if (isCreditCard) {
                // Cash advance or similar — debt increases
                currentBalance + amount
            } else {
                // Money leaving savings/current
                currentBalance - amount
            }
        }
        TransferDirection.DESTINATION -> {
            if (isCreditCard) {
                // Bill payment — debt decreases
                currentBalance - amount
            } else {
                // Money arriving in savings/current
                currentBalance + amount
            }
        }
        TransferDirection.NONE -> currentBalance
    }

    private fun regularEffect(amount: BigDecimal, type: TransactionType): BigDecimal = when (type) {
        TransactionType.INITIAL_BALANCE, TransactionType.INCOME, TransactionType.CREDIT -> amount
        TransactionType.EXPENSE, TransactionType.INVESTMENT -> amount.negate()
        else -> BigDecimal.ZERO
    }

    private fun creditCardEffect(amount: BigDecimal, type: TransactionType): BigDecimal = when (type) {
        TransactionType.INITIAL_BALANCE, TransactionType.EXPENSE, TransactionType.INVESTMENT, TransactionType.CREDIT -> amount
        TransactionType.INCOME -> amount.negate()
        else -> BigDecimal.ZERO
    }

    private fun transferEffect(
        amount: BigDecimal,
        isCreditCard: Boolean,
        direction: TransferDirection
    ): BigDecimal = when (direction) {
        TransferDirection.SOURCE -> {
            if (isCreditCard) amount else amount.negate()
        }
        TransferDirection.DESTINATION -> {
            if (isCreditCard) amount.negate() else amount
        }
        TransferDirection.NONE -> BigDecimal.ZERO
    }

    /**
     * Checks if [transaction] belongs to [account] as its primary/source account,
     * preferring explicit IDs before falling back to last-4 or bank/account names.
     */
    fun matchesPrimaryAccount(
        account: AccountBalanceEntity,
        transaction: TransactionEntity
    ): Boolean {
        val txAccountId = transaction.accountId ?: transaction.fromAccountId
        if (!txAccountId.isNullOrBlank()) {
            return txAccountId == account.id
        }
        val candidate = transaction.fromAccount?.trim()?.ifBlank { null } ?: return false
        val cleanLast4 = account.accountLast4.trim()
        if (cleanLast4.isNotEmpty() && isAccountMatch(cleanLast4, candidate)) {
            return true
        }
        return candidate.equals(account.bankName.trim(), ignoreCase = true) ||
            (!account.accountName.isNullOrBlank() && candidate.equals(account.accountName.trim(), ignoreCase = true))
    }

    /**
     * Checks if [accountLast4] matches [candidate] using suffix comparison.
     * Returns true if either string ends with the other (digit-normalized).
     */
    private fun isAccountMatch(accountLast4: String, candidate: String?): Boolean {
        if (candidate == null) return false
        val clean = candidate.trim()
        val acct = accountLast4.trim()
        if (clean.isEmpty() || acct.isEmpty()) return false

        // Direct equality
        if (clean.equals(acct, ignoreCase = true)) return true

        // Suffix matching: either direction
        if (clean.endsWith(acct, ignoreCase = true) || acct.endsWith(clean, ignoreCase = true)) {
            return true
        }

        // Digit-only suffix matching for cases like "XX1234" vs "1234"
        val digits1 = clean.filter { it.isDigit() }
        val digits2 = acct.filter { it.isDigit() }
        if (digits1.isNotEmpty() && digits2.isNotEmpty()) {
            if (digits1.endsWith(digits2) || digits2.endsWith(digits1)) return true
        }

        return false
    }

    /**
     * Calculates the start date for portfolio balance history.
     * Takes the least of maxDays (default 180 days) or the duration since the first transaction date.
     *
     * @param firstTransactionDate The date of the user's first transaction (using transaction dateTime).
     * @param endDate The end date for the history range (defaults to today).
     * @param maxDays Maximum number of days of history to include (default 180).
     * @return The starting LocalDate for computing portfolio balance history.
     */
    fun calculatePortfolioStartDate(
        firstTransactionDate: LocalDate?,
        endDate: LocalDate = LocalDate.now(),
        maxDays: Long = 180
    ): LocalDate {
        val defaultStartDate = endDate.minusDays(maxDays)
        if (firstTransactionDate == null) {
            return defaultStartDate
        }
        val candidate = if (firstTransactionDate.isAfter(defaultStartDate)) {
            firstTransactionDate
        } else {
            defaultStartDate
        }
        return if (candidate.isAfter(endDate)) endDate else candidate
    }
}
