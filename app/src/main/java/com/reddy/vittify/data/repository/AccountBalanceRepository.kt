package com.reddy.vittify.data.repository

import android.content.Context
import com.reddy.vittify.data.database.dao.AccountBalanceDao
import com.reddy.vittify.data.database.dao.CardDao
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.parser.core.ParsedTransaction
import com.reddy.vittify.data.database.entity.CardEntity
import com.reddy.vittify.data.database.entity.CardType
import com.reddy.vittify.utils.IconResolutionUtils
import com.reddy.vittify.utils.NanoId
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AccountBalanceRepository @Inject constructor(
    private val accountBalanceDao: AccountBalanceDao,
    @ApplicationContext private val context: Context,
    private val cardDao: CardDao? = null,
    private val syncChangeTracker: dagger.Lazy<com.reddy.vittify.data.sync.SyncChangeTracker>? = null,
    private val p2pPreferences: dagger.Lazy<com.reddy.vittify.data.sync.P2pSyncPreferencesRepository>? = null
) {
    suspend fun insertBalance(balance: AccountBalanceEntity): String {
        val owner = if (balance.ownerId.isBlank()) {
            p2pPreferences?.get()?.getDeviceId() ?: ""
        } else balance.ownerId
        val baseEntity = balance.copy(ownerId = owner)
        val balanceWithIconName = if (baseEntity.iconName.isEmpty() && baseEntity.iconResId != 0) {
            baseEntity.copy(iconName = IconResolutionUtils.resIdToName(context, baseEntity.iconResId))
        } else {
            baseEntity
        }
        accountBalanceDao.insertAccount(balanceWithIconName)
        syncChangeTracker?.get()?.trackAccount(balanceWithIconName, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_INSERT)
        return balanceWithIconName.id
    }
    
    suspend fun getAccountById(id: String): AccountBalanceEntity? {
        return accountBalanceDao.getAccountById(id)
    }

    suspend fun getLatestBalance(bankName: String, accountLast4: String): AccountBalanceEntity? {
        return accountBalanceDao.getLatestBalance(bankName, accountLast4)
    }

    suspend fun getLatestBalanceOnOrBefore(
        bankName: String,
        accountLast4: String,
        timestamp: LocalDateTime
    ): AccountBalanceEntity? {
        return accountBalanceDao.getLatestBalanceOnOrBefore(bankName, accountLast4, timestamp)
    }

    suspend fun resolveAccountLast4(bankName: String, accountLast4: String): String {
        if (accountLast4.isBlank()) {
            return accountLast4
        }

        if (!accountLast4.all { it.isDigit() }) {
            return accountLast4
        }

        if (accountLast4.length >= 4) {
            return accountLast4.takeLast(4)
        }

        val matches = accountBalanceDao.getAccountLast4sEndingWith(bankName, accountLast4)
        return if (matches.size == 1) matches.first() else accountLast4
    }

    suspend fun resolveEntityAccountNumber(
        entity: TransactionEntity,
        parsedTransaction: ParsedTransaction
    ): TransactionEntity {
        val candidateBank = parsedTransaction.bankName.trim().takeIf { it.isNotBlank() }
        val candidateLast4 = parsedTransaction.accountLast4?.trim()?.takeIf { it.isNotBlank() }
            ?: if (parsedTransaction.isMobileWallet) "WALLET" else null

        if (candidateLast4 != null) {
            val isCardTransaction = parsedTransaction.isFromCard ||
                parsedTransaction.type == com.reddy.parser.core.TransactionType.CREDIT

            val matchedAccount = findMatchingAccount(
                candidateBank = candidateBank,
                candidateLast4 = candidateLast4,
                isCardTransaction = isCardTransaction
            )
            if (matchedAccount != null) {
                return entity.copy(
                    accountId = matchedAccount.id,
                    fromAccount = entity.fromAccount ?: matchedAccount.accountLast4,
                    ownerId = if (entity.ownerId.isBlank() && matchedAccount.ownerId.isNotBlank()) matchedAccount.ownerId else entity.ownerId
                )
            }

            // 3. Check cards table if cardDao is available (4-digit first, then 3-digit fallback)
            if (cardDao != null) {
                val matchedCard = findMatchingCard(candidateBank, candidateLast4)
                if (matchedCard != null) {
                    val linkedAccount = matchedCard.accountLast4?.let { linkedLast4 ->
                        findMatchingAccount(
                            candidateBank = matchedCard.bankName,
                            candidateLast4 = linkedLast4,
                            isCardTransaction = matchedCard.cardType == CardType.CREDIT
                        )
                    }
                    val cardOrAccountOwner = linkedAccount?.ownerId?.takeIf { it.isNotBlank() }
                        ?: matchedCard.ownerId.takeIf { it.isNotBlank() }
                    return entity.copy(
                        accountId = linkedAccount?.id,
                        fromAccount = entity.fromAccount ?: linkedAccount?.accountLast4 ?: matchedCard.cardLast4,
                        ownerId = if (entity.ownerId.isBlank() && cardOrAccountOwner != null) cardOrAccountOwner else entity.ownerId
                    )
                }
            }
        }

        return entity.copy(
            accountId = entity.accountId,
            fromAccount = entity.fromAccount ?: candidateLast4,
            toAccount = entity.toAccount
        )
    }

    /**
     * Checks whether [account] matches the bank/account digits extracted by an SMS parser,
     * checking 4-digit match first and falling back to 3-digit suffix.
     */
    fun matchesParsedAccount(
        account: AccountBalanceEntity,
        parsedBankName: String?,
        parsedAccountLast4: String?
    ): Boolean {
        val bankMatches = parsedBankName.isNullOrBlank() || banksMatch(parsedBankName, account.bankName)
        if (!bankMatches) return false

        val candidate = parsedAccountLast4?.trim().orEmpty()
        if (candidate.isBlank()) return true

        val stored = account.accountLast4.trim()
        if (candidate.all { it.isDigit() } && stored.all { it.isDigit() }) {
            if (candidate.length >= 4 && stored.equals(candidate.takeLast(4), ignoreCase = true)) {
                return true
            }
            if (candidate.length >= 3 && stored.length >= 3 && stored.endsWith(candidate.takeLast(3))) {
                return true
            }
            return false
        }
        return stored.equals(candidate, ignoreCase = true)
    }

    private suspend fun findMatchingAccount(
        candidateBank: String?,
        candidateLast4: String,
        isCardTransaction: Boolean
    ): AccountBalanceEntity? {
        // 1. Direct exact match in account_balances for bank + accountLast4
        if (candidateBank != null) {
            accountBalanceDao.getLatestBalance(candidateBank, candidateLast4)?.let { return it }
        }

        val allAccounts = accountBalanceDao.getAllBalances().first()
        val isAllDigits = candidateLast4.all { it.isDigit() }

        // 2a. First check for 4-digit (or non-digit exact, e.g. "WALLET") match
        val last4Query = if (isAllDigits) {
            candidateLast4.takeLast(4).takeIf { it.length == 4 }
        } else {
            candidateLast4
        }
        if (last4Query != null) {
            val exact4Candidates = allAccounts.filter { acc ->
                acc.accountLast4.trim().equals(last4Query, ignoreCase = true) &&
                    (candidateBank == null || banksMatch(candidateBank, acc.bankName))
            }
            pickBestAccountCandidate(exact4Candidates, candidateBank, isCardTransaction)?.let { return it }

            if (allAccounts.isEmpty()) {
                val accByLast4 = accountBalanceDao.getAccountByLast4(last4Query)
                if (accByLast4 != null &&
                    (candidateBank == null || banksMatch(candidateBank, accByLast4.bankName))
                ) {
                    return accByLast4
                }
            }
        }

        // 2b. Fallback to last 3 digits when no 4-digit match exists
        if (isAllDigits && candidateLast4.length >= 3) {
            val last3Suffix = candidateLast4.takeLast(3)
            val suffix3Candidates = allAccounts.filter { acc ->
                val stored = acc.accountLast4.trim()
                stored.isNotBlank() &&
                    stored.all { it.isDigit() } &&
                    stored.length >= 3 &&
                    stored.endsWith(last3Suffix) &&
                    (candidateBank == null || banksMatch(candidateBank, acc.bankName))
            }
            pickBestAccountCandidate(suffix3Candidates, candidateBank, isCardTransaction, requireUnique = true)
                ?.let { return it }
        }

        return null
    }

    private fun pickBestAccountCandidate(
        candidates: List<AccountBalanceEntity>,
        candidateBank: String?,
        isCardTransaction: Boolean,
        requireUnique: Boolean = false
    ): AccountBalanceEntity? {
        if (candidates.isEmpty()) return null
        if (candidates.size == 1) return candidates.first()

        if (candidateBank != null) {
            val exactBank = candidates.filter { it.bankName.equals(candidateBank, ignoreCase = true) }
            if (exactBank.size == 1) return exactBank.first()
            if (exactBank.isNotEmpty() && !requireUnique) return exactBank.first()
        }

        val typeFiltered = candidates.filter { it.isCreditCard == isCardTransaction }
        if (typeFiltered.size == 1) return typeFiltered.first()

        return if (requireUnique) null else candidates.first()
    }

    private suspend fun findMatchingCard(
        candidateBank: String?,
        candidateLast4: String
    ): CardEntity? {
        val dao = cardDao ?: return null
        val isAllDigits = candidateLast4.all { it.isDigit() }

        // First check 4-digit (or exact) card match
        val last4Query = if (isAllDigits) {
            candidateLast4.takeLast(4).takeIf { it.length == 4 }
        } else {
            candidateLast4
        }
        if (last4Query != null) {
            if (candidateBank != null) {
                dao.getCard(candidateBank, last4Query)?.let { return it }
            }
            val byLast4 = dao.getCardsByLast4(last4Query)
            val bankMatched = byLast4.filter { candidateBank == null || banksMatch(candidateBank, it.bankName) }
            if (bankMatched.size == 1) return bankMatched.first()
            if (bankMatched.isNotEmpty()) return bankMatched.first()
            if (byLast4.size == 1 && candidateBank == null) return byLast4.first()
        }

        // Fallback to last 3 digits across cards
        if (isAllDigits && candidateLast4.length >= 3) {
            val last3Suffix = candidateLast4.takeLast(3)
            val allCards = dao.getAllCards().first()
            val suffixMatches = allCards.filter { card ->
                val stored = card.cardLast4.trim()
                stored.all { it.isDigit() } &&
                    stored.length >= 3 &&
                    stored.endsWith(last3Suffix) &&
                    (candidateBank == null || banksMatch(candidateBank, card.bankName))
            }
            if (suffixMatches.size == 1) return suffixMatches.first()
        }

        return null
    }

    private fun banksMatch(parsedBank: String?, storedBank: String): Boolean {
        val a = parsedBank?.trim().orEmpty()
        val b = storedBank.trim()
        if (a.isBlank() || b.isBlank()) return false
        if (a.equals(b, ignoreCase = true)) return true

        val tokensA = meaningfulBankTokens(a)
        val tokensB = meaningfulBankTokens(b)
        if (tokensA.isEmpty() || tokensB.isEmpty()) return false

        if (tokensA == tokensB) return true
        val intersection = tokensA.intersect(tokensB)
        if (intersection.isNotEmpty()) {
            val hasConflictingQualifier = (tokensA - tokensB + (tokensB - tokensA))
                .any { it in DISTINCT_BANK_QUALIFIERS }
            if (!hasConflictingQualifier) return true
        }

        val acronymA = bankAcronym(a)
        val acronymB = bankAcronym(b)
        if (acronymA.length >= 3 && acronymA in tokensB) return true
        if (acronymB.length >= 3 && acronymB in tokensA) return true

        return false
    }

    private fun meaningfulBankTokens(name: String): Set<String> {
        return name.lowercase(Locale.ROOT)
            .split(NON_ALNUM_REGEX)
            .filter { it.isNotBlank() && it !in BANK_NOISE_WORDS }
            .toSet()
    }

    private fun bankAcronym(name: String): String {
        return name.lowercase(Locale.ROOT)
            .split(NON_ALNUM_REGEX)
            .filter { it.isNotBlank() && it != "of" && it != "the" }
            .map { it.first() }
            .joinToString("")
    }

    private companion object {
        val NON_ALNUM_REGEX = Regex("""[^a-z0-9]+""")
        val BANK_NOISE_WORDS = setOf(
            "bank", "of", "card", "credit", "debit", "savings",
            "current", "account", "acct", "wallet", "ltd", "limited", "payments"
        )
        val DISTINCT_BANK_QUALIFIERS = setOf(
            "overseas", "union", "central", "south", "karnataka", "baroda",
            "maharashtra", "punjab", "sind", "kerala", "gramin", "federal",
            "standard", "chartered"
        )
    }

    fun getLatestBalanceFlow(bankName: String, accountLast4: String): Flow<AccountBalanceEntity?> {
        return accountBalanceDao.getLatestBalanceFlow(bankName, accountLast4)
    }
    
    fun getAllLatestBalances(): Flow<List<AccountBalanceEntity>> {
        return accountBalanceDao.getAllLatestBalances()
    }
    
    fun getTotalBalance(): Flow<BigDecimal?> {
        return accountBalanceDao.getTotalBalance()
    }
    
    fun getBalanceHistory(
        bankName: String,
        accountLast4: String,
        startDate: LocalDateTime,
        endDate: LocalDateTime
    ): Flow<List<AccountBalanceEntity>> {
        return accountBalanceDao.getBalanceHistory(bankName, accountLast4, startDate, endDate)
    }
    
    fun getAccountCount(): Flow<Int> {
        return accountBalanceDao.getAccountCount()
    }
    
    suspend fun deleteOldBalances(beforeDate: LocalDateTime): Int {
        return accountBalanceDao.deleteOldBalances(beforeDate)
    }
    
    suspend fun updateBalance(balance: AccountBalanceEntity) {
        accountBalanceDao.updateBalance(balance)
        val owner = balance.ownerId.ifBlank { p2pPreferences?.get()?.getDeviceId() ?: "" }
        val updated = balance.copy(ownerId = owner, updatedAt = LocalDateTime.now())
        accountBalanceDao.updateBalance(updated)
        syncChangeTracker?.get()?.trackAccount(updated, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE)
    }
    
    fun getAllBalances(): Flow<List<AccountBalanceEntity>> {
        return accountBalanceDao.getAllBalances()
    }

    suspend fun deleteBalance(balance: AccountBalanceEntity) {
        accountBalanceDao.deleteBalance(balance)
        syncChangeTracker?.get()?.trackAccount(balance, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_DELETE)
    }

    suspend fun insertBalanceFromTransaction(
        bankName: String?,
        accountLast4: String?,
        balance: BigDecimal?,
        creditLimit: BigDecimal? = null,
        timestamp: LocalDateTime,
        transactionId: Long?,
        isCreditCard: Boolean = false
    ) {
        if (bankName != null && accountLast4 != null && (balance != null || creditLimit != null)) {
            val latest = getLatestBalance(bankName, accountLast4)
            val balanceEntity = AccountBalanceEntity(
                id = latest?.id ?: NanoId.generate(),
                bankName = bankName,
                accountLast4 = accountLast4,
                balance = balance ?: latest?.balance ?: BigDecimal.ZERO,
                timestamp = timestamp,
                creditLimit = creditLimit ?: latest?.creditLimit,
                isCreditCard = isCreditCard || (latest?.isCreditCard ?: false),
                iconResId = latest?.iconResId ?: 0,
                iconName = latest?.iconName ?: "",
                isWallet = latest?.isWallet ?: false,
                color = latest?.color ?: "#33B5E5"
            )
            insertBalance(balanceEntity)
        }
    }

    suspend fun insertTransactionBalance(
        bankName: String,
        accountLast4: String,
        amount: BigDecimal,
        transactionType: TransactionType,
        explicitBalance: BigDecimal?,
        timestamp: LocalDateTime,
        transactionId: Long?,
        creditLimit: BigDecimal?,
        isCreditCard: Boolean,
        smsSource: String?,
        currency: String,
        fromAccount: String? = null,
        toAccount: String? = null
    ): String {
        val latest = getLatestBalance(bankName, accountLast4)
        val newBalance = explicitBalance ?: latest?.balance ?: BigDecimal.ZERO
        val balanceEntity = AccountBalanceEntity(
            id = latest?.id ?: NanoId.generate(),
            bankName = bankName,
            accountLast4 = accountLast4,
            balance = newBalance,
            timestamp = timestamp,
            creditLimit = creditLimit ?: latest?.creditLimit,
            isCreditCard = isCreditCard || (latest?.isCreditCard ?: false),
            currency = currency,
            iconResId = latest?.iconResId ?: 0,
            iconName = latest?.iconName ?: "",
            isWallet = latest?.isWallet ?: false,
            color = latest?.color ?: "#33B5E5"
        )
        return insertBalance(balanceEntity)
    }

    suspend fun insertBalanceUpdate(
        bankName: String,
        accountLast4: String,
        balance: BigDecimal,
        timestamp: LocalDateTime,
        smsSource: String? = null,
        currency: String = "INR"
    ): String {
        val latest = getLatestBalance(bankName, accountLast4)
        val balanceEntity = AccountBalanceEntity(
            id = latest?.id ?: NanoId.generate(),
            bankName = bankName,
            accountLast4 = accountLast4,
            balance = balance,
            timestamp = timestamp,
            currency = currency,
            iconResId = latest?.iconResId ?: 0,
            iconName = latest?.iconName ?: "",
            isWallet = latest?.isWallet ?: false,
            isCreditCard = latest?.isCreditCard ?: false,
            creditLimit = latest?.creditLimit,
            color = latest?.color ?: "#33B5E5"
        )
        return insertBalance(balanceEntity)
    }
    
    suspend fun getBalanceHistoryForAccount(bankName: String, accountLast4: String): List<AccountBalanceEntity> {
        return accountBalanceDao.getBalanceHistoryForAccount(bankName, accountLast4)
    }
    
    suspend fun deleteBalanceById(id: String) {
        val existing = accountBalanceDao.getBalanceById(id)
        accountBalanceDao.deleteBalanceById(id)
        if (existing != null) {
            syncChangeTracker?.get()?.trackAccount(existing, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_DELETE)
        }
    }
    
    suspend fun updateBalanceById(id: String, newBalance: BigDecimal) {
        accountBalanceDao.updateBalanceById(id, newBalance)
        val updated = accountBalanceDao.getBalanceById(id)
        if (updated != null) {
            syncChangeTracker?.get()?.trackAccount(updated, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE)
        }
    }
    
    suspend fun getBalanceCountForAccount(bankName: String, accountLast4: String): Int {
        return accountBalanceDao.getBalanceCountForAccount(bankName, accountLast4)
    }

    suspend fun deleteAccount(bankName: String, accountLast4: String): Int {
        val existing = accountBalanceDao.getLatestBalance(bankName, accountLast4)
        val result = accountBalanceDao.deleteAccount(bankName, accountLast4)
        if (existing != null) {
            syncChangeTracker?.get()?.trackAccount(existing, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_DELETE)
        }
        return result
    }

    suspend fun deleteAccountById(id: String) {
        val existing = accountBalanceDao.getBalanceById(id)
        accountBalanceDao.deleteBalanceById(id)
        if (existing != null) {
            syncChangeTracker?.get()?.trackAccount(existing, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_DELETE)
        }
    }

    suspend fun updateAccountBankName(oldBankName: String, accountLast4: String, newBankName: String): Int {
        val result = accountBalanceDao.updateAccountBankName(oldBankName, accountLast4, newBankName)
        val updated = accountBalanceDao.getLatestBalance(newBankName, accountLast4)
        if (updated != null) {
            syncChangeTracker?.get()?.trackAccount(updated, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE)
        }
        return result
    }

    suspend fun updateAccountCustomId(bankName: String, accountLast4: String, customId: String?): Int {
        val result = accountBalanceDao.updateAccountCustomId(bankName, accountLast4, customId)
        val updated = accountBalanceDao.getLatestBalance(bankName, accountLast4)
        if (updated != null) {
            syncChangeTracker?.get()?.trackAccount(updated, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE)
        }
        return result
    }

    suspend fun deleteAllBalances() {
        accountBalanceDao.deleteAllBalances()
    }

    suspend fun deleteSampleBalances() {
        accountBalanceDao.deleteSampleBalances()
    }

    suspend fun getAccountByLast4(accountLast4: String): AccountBalanceEntity? {
        return accountBalanceDao.getAccountByLast4(accountLast4)
    }

    suspend fun getBalanceByTransactionId(transactionId: Long): AccountBalanceEntity? {
        return null
    }

    suspend fun getBalancesByTransactionId(transactionId: Long): List<AccountBalanceEntity> {
        return emptyList()
    }

    suspend fun recalculateBalancesAfter(
        bankName: String,
        accountLast4: String,
        timestamp: LocalDateTime,
        startingBalance: BigDecimal
    ) {
        // Balances stored directly on AccountBalanceEntity
    }
}
