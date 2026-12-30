package com.reddy.vittify.data.repository

import android.content.Context
import com.reddy.vittify.data.database.dao.AccountBalanceDao
import com.reddy.vittify.data.database.dao.CardDao
import com.reddy.vittify.data.database.dao.TransactionDao
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.parser.core.ParsedTransaction
import com.reddy.vittify.data.database.entity.CardEntity
import com.reddy.vittify.data.database.entity.CardType
import com.reddy.vittify.domain.model.BalanceCalculator
import com.reddy.vittify.utils.IconResolutionUtils
import com.reddy.vittify.utils.NanoId
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AccountBalanceRepository @Inject constructor(
    private val accountBalanceDao: AccountBalanceDao,
    @ApplicationContext private val context: Context,
    private val cardDao: CardDao? = null,
    private val syncChangeTracker: dagger.Lazy<com.reddy.vittify.data.sync.SyncChangeTracker>? = null,
    private val p2pPreferences: dagger.Lazy<com.reddy.vittify.data.sync.P2pSyncPreferencesRepository>? = null,
    private val transactionDao: dagger.Lazy<TransactionDao>? = null,
    private val currencyConversionService: dagger.Lazy<com.reddy.vittify.data.currency.CurrencyConversionService>? = null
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
        val isNewAccount = accountBalanceDao.getAccountById(balanceWithIconName.id) == null
        accountBalanceDao.insertAccount(balanceWithIconName)
        if (isNewAccount) {
            ensureInitialBalanceForAccount(balanceWithIconName)
        }
        syncChangeTracker?.get()?.trackAccount(balanceWithIconName, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_INSERT)
        return balanceWithIconName.id
    }

    /**
     * Ensures [account] has an explicit INITIAL_BALANCE transaction in the ledger.
     * Existing accounts without one are backfilled with (account.balance - netFlow)
     * so current balances stay unchanged.
     */
    suspend fun ensureInitialBalanceForAccount(account: AccountBalanceEntity) {
        val dao = transactionDao?.get() ?: return
        val byId = dao.getTransactionsByAccountId(account.id, account.accountLast4).first()
        val byAcc = dao.getTransactionsByAccount(account.bankName, account.accountLast4).first()
        val activeTxns = (byId + byAcc).distinctBy { it.id }
            .filter { !it.isDeleted }
            .filter { tx ->
                account.ownerId.isBlank() || tx.ownerId.isBlank() || tx.ownerId == account.ownerId
            }
        if (activeTxns.any { it.transactionType == TransactionType.INITIAL_BALANCE }) {
            return
        }

        val fxService = currencyConversionService?.get()
        val convertedAmounts = mutableMapOf<Long, BigDecimal>()
        for (tx in activeTxns) {
            if (!tx.transactionType.isBalanceMarker() &&
                tx.currency.isNotBlank() &&
                account.currency.isNotBlank() &&
                !tx.currency.equals(account.currency, ignoreCase = true)
            ) {
                fxService?.convertAmountOrNull(
                    amount = tx.amount,
                    fromCurrency = tx.currency,
                    toCurrency = account.currency,
                    date = tx.dateTime.toLocalDate()
                )?.let { convertedAmounts[tx.id] = it }
            }
        }

        val netFlow = activeTxns
            .filter { !it.transactionType.isBalanceMarker() }
            .fold(BigDecimal.ZERO) { acc, tx ->
                val dir = if (tx.transactionType == TransactionType.TRANSFER) {
                    BalanceCalculator.resolveTransferDirection(
                        accountId = account.id,
                        bankName = account.bankName,
                        accountLast4 = account.accountLast4,
                        accountName = account.accountName,
                        transaction = tx
                    )
                } else {
                    BalanceCalculator.TransferDirection.NONE
                }
                val eff = BalanceCalculator.getEffectiveAmount(tx, dir, convertedAmounts)
                acc + BalanceCalculator.balanceEffect(eff, tx.transactionType, account.isCreditCard, dir)
            }

        val initialAmount = account.balance - netFlow
        val accountAnchorDate = if (account.timestamp.isBefore(account.createdAt)) account.timestamp else account.createdAt
        val earliestDate = activeTxns.minOfOrNull { it.dateTime }?.minusSeconds(1) ?: accountAnchorDate
        val now = LocalDateTime.now()
        val owner = account.ownerId.ifBlank { p2pPreferences?.get()?.getDeviceId() ?: "" }

        val initialEntity = TransactionEntity(
            amount = initialAmount,
            merchantName = "Initial Balance",
            category = "Initial Balance",
            transactionType = TransactionType.INITIAL_BALANCE,
            dateTime = earliestDate,
            description = "Opening balance for ${account.bankName} ••${account.accountLast4}",
            balanceAfter = null,
            uuid = UUID.randomUUID().toString(),
            fromAccount = account.accountLast4,
            accountId = account.id,
            fromAccountId = account.id,
            currency = account.currency,
            createdAt = now,
            updatedAt = now,
            ownerId = owner
        )
        val insertedId = dao.insertTransaction(initialEntity)
        if (insertedId != -1L) {
            syncChangeTracker?.get()?.trackTransaction(
                initialEntity.copy(id = insertedId),
                com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_INSERT
            )
        }
    }

    /** Backfills mandatory INITIAL_BALANCE transactions for all existing accounts missing one. */
    suspend fun ensureInitialBalanceTransactionsForAllAccounts() {
        val accounts = accountBalanceDao.getAllLatestBalances().first()
        for (acc in accounts) {
            ensureInitialBalanceForAccount(acc)
        }
    }
    
    suspend fun getAccountById(id: String): AccountBalanceEntity? {
        return accountBalanceDao.getAccountById(id)
    }

    fun getAccountByIdFlow(id: String): Flow<AccountBalanceEntity?> {
        return accountBalanceDao.getAccountByIdFlow(id)
    }

    private fun isLocalOwner(ownerId: String): Boolean {
        val prefs = p2pPreferences?.get() ?: return true
        return com.reddy.vittify.data.sync.model.isLocalOwnerRecord(
            ownerId = ownerId,
            myDeviceId = prefs.getDeviceId(),
            partnerDeviceId = prefs.getPartnerUserId()
        )
    }

    suspend fun getLatestBalance(bankName: String, accountLast4: String): AccountBalanceEntity? {
        return getLatestLocalBalance(bankName, accountLast4) ?: accountBalanceDao.getLatestBalance(bankName, accountLast4)
    }

    suspend fun getLatestBalanceForLocalOwner(bankName: String, accountLast4: String): AccountBalanceEntity? {
        val myOwnerId = p2pPreferences?.get()?.getDeviceId() ?: ""
        val candidate = if (myOwnerId.isNotBlank()) {
            accountBalanceDao.getLatestBalanceForOwner(bankName, accountLast4, myOwnerId)
        } else {
            accountBalanceDao.getLatestBalance(bankName, accountLast4)
        }
        return candidate?.takeIf { isLocalOwner(it.ownerId) }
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

        val allBalances = accountBalanceDao.getAllBalances().first()
        val localMatches = allBalances
            .filter {
                it.bankName == bankName &&
                    it.accountLast4.length >= 4 &&
                    it.accountLast4.endsWith(accountLast4) &&
                    isLocalOwner(it.ownerId)
            }
            .map { it.accountLast4 }
            .distinct()
        if (localMatches.size == 1) return localMatches.first()
        if (localMatches.size > 1) return accountLast4
        if (allBalances.any { !isLocalOwner(it.ownerId) }) return accountLast4

        val matches = accountBalanceDao.getAccountLast4sEndingWith(bankName, accountLast4)
            .map { it.trim() }
            .filter { it.length >= 4 && it.endsWith(accountLast4) }
            .distinct()
        return if (matches.size == 1) matches.first() else accountLast4
    }

    suspend fun resolveEntityAccountNumber(
        entity: TransactionEntity,
        parsedTransaction: ParsedTransaction
    ): TransactionEntity {
        val myOwnerId = p2pPreferences?.get()?.getDeviceId() ?: ""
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
            if (matchedAccount != null && isLocalOwner(matchedAccount.ownerId)) {
                val resolvedOwner = matchedAccount.ownerId.takeIf { it.isNotBlank() } ?: myOwnerId
                return entity.copy(
                    accountId = matchedAccount.id,
                    fromAccount = entity.fromAccount ?: matchedAccount.accountLast4,
                    ownerId = entity.ownerId.ifBlank { resolvedOwner }
                )
            }

            // 3. Check cards table if cardDao is available (4-digit first, then 3-digit fallback)
            if (cardDao != null) {
                val matchedCard = findMatchingCard(candidateBank, candidateLast4)
                if (matchedCard != null && isLocalOwner(matchedCard.ownerId)) {
                    val linkedAccount = matchedCard.accountLast4?.let { linkedLast4 ->
                        findMatchingAccount(
                            candidateBank = matchedCard.bankName,
                            candidateLast4 = linkedLast4,
                            isCardTransaction = matchedCard.cardType == CardType.CREDIT
                        )?.takeIf { isLocalOwner(it.ownerId) }
                    }
                    val cardOrAccountOwner = linkedAccount?.ownerId?.takeIf { it.isNotBlank() }
                        ?: matchedCard.ownerId.takeIf { it.isNotBlank() }
                        ?: myOwnerId
                    return entity.copy(
                        accountId = linkedAccount?.id,
                        fromAccount = entity.fromAccount ?: linkedAccount?.accountLast4 ?: matchedCard.cardLast4,
                        ownerId = entity.ownerId.ifBlank { cardOrAccountOwner }
                    )
                }
            }
        }

        return entity.copy(
            accountId = entity.accountId,
            fromAccount = entity.fromAccount ?: candidateLast4,
            toAccount = entity.toAccount,
            ownerId = entity.ownerId.ifBlank { myOwnerId }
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
        // 1. Direct exact match in local account_balances for bank + accountLast4
        if (candidateBank != null) {
            getLatestBalanceForLocalOwner(candidateBank, candidateLast4)?.let { return it }
        }

        val allAccounts = accountBalanceDao.getAllBalances().first().filter { isLocalOwner(it.ownerId) }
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
                    isLocalOwner(accByLast4.ownerId) &&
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
        val myId = p2pPreferences?.get()?.getDeviceId() ?: ""
        val isAllDigits = candidateLast4.all { it.isDigit() }

        // First check 4-digit (or exact) local card match
        val last4Query = if (isAllDigits) {
            candidateLast4.takeLast(4).takeIf { it.length == 4 }
        } else {
            candidateLast4
        }
        if (last4Query != null) {
            if (candidateBank != null) {
                val card = if (myId.isNotBlank()) {
                    dao.getCardForOwner(candidateBank, last4Query, myId)
                } else {
                    dao.getCard(candidateBank, last4Query)
                }
                if (card != null && isLocalOwner(card.ownerId)) return card
            }
            val byLast4 = dao.getCardsByLast4(last4Query).filter { isLocalOwner(it.ownerId) }
            val bankMatched = byLast4.filter { candidateBank == null || banksMatch(candidateBank, it.bankName) }
            if (bankMatched.size == 1) return bankMatched.first()
            if (bankMatched.isNotEmpty()) return bankMatched.first()
            if (byLast4.size == 1 && candidateBank == null) return byLast4.first()
        }

        // Fallback to last 3 digits across local cards
        if (isAllDigits && candidateLast4.length >= 3) {
            val last3Suffix = candidateLast4.takeLast(3)
            val allCards = dao.getAllCards().first().filter { isLocalOwner(it.ownerId) }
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

    private suspend fun getLatestLocalBalance(bankName: String, accountLast4: String): AccountBalanceEntity? {
        val prefs = p2pPreferences?.get() ?: return accountBalanceDao.getLatestBalance(bankName, accountLast4)
        val myOwnerId = prefs.getDeviceId()
        return if (myOwnerId.isNotBlank()) {
            accountBalanceDao.getLatestBalanceForOwner(bankName, accountLast4, myOwnerId)
                ?.takeIf { isLocalOwner(it.ownerId) }
        } else {
            accountBalanceDao.getLatestBalance(bankName, accountLast4)?.takeIf { isLocalOwner(it.ownerId) }
        }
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
            val latest = getLatestLocalBalance(bankName, accountLast4)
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
                color = latest?.color ?: "#33B5E5",
                ownerId = latest?.ownerId?.ifBlank { p2pPreferences?.get()?.getDeviceId() ?: "" }
                    ?: (p2pPreferences?.get()?.getDeviceId() ?: "")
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
        val latest = getLatestLocalBalance(bankName, accountLast4)
        if (latest != null) {
            return latest.id
        }
        val balanceEntity = AccountBalanceEntity(
            id = NanoId.generate(),
            bankName = bankName,
            accountLast4 = accountLast4,
            balance = BigDecimal.ZERO,
            timestamp = timestamp,
            creditLimit = creditLimit,
            isCreditCard = isCreditCard,
            currency = currency,
            color = "#33B5E5",
            ownerId = p2pPreferences?.get()?.getDeviceId() ?: ""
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
        val latest = getLatestLocalBalance(bankName, accountLast4)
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
            color = latest?.color ?: "#33B5E5",
            ownerId = latest?.ownerId?.ifBlank { p2pPreferences?.get()?.getDeviceId() ?: "" }
                ?: (p2pPreferences?.get()?.getDeviceId() ?: "")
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
        val now = LocalDateTime.now()
        val existing = accountBalanceDao.getBalanceById(id)
        if (existing != null) {
            val updated = existing.copy(balance = newBalance, updatedAt = now)
            accountBalanceDao.updateBalance(updated)
            syncChangeTracker?.get()?.trackAccount(updated, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE)
        } else {
            accountBalanceDao.updateBalanceById(id, newBalance)
        }
    }
    
    suspend fun getBalanceCountForAccount(bankName: String, accountLast4: String): Int {
        return accountBalanceDao.getBalanceCountForAccount(bankName, accountLast4)
    }

    suspend fun deleteAccount(bankName: String, accountLast4: String): Int {
        val matching = accountBalanceDao.getBalanceHistoryForAccount(bankName, accountLast4)
            .filter { isLocalOwner(it.ownerId) }
        matching.forEach { acc ->
            accountBalanceDao.deleteBalanceById(acc.id)
            syncChangeTracker?.get()?.trackAccount(acc, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_DELETE)
        }
        return matching.size
    }

    suspend fun deleteAccountById(id: String) {
        val existing = accountBalanceDao.getBalanceById(id)
        accountBalanceDao.deleteBalanceById(id)
        if (existing != null) {
            syncChangeTracker?.get()?.trackAccount(existing, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_DELETE)
        }
    }

    suspend fun updateAccountBankName(oldBankName: String, accountLast4: String, newBankName: String): Int {
        val now = LocalDateTime.now()
        val matching = accountBalanceDao.getBalanceHistoryForAccount(oldBankName, accountLast4)
            .filter { isLocalOwner(it.ownerId) }
        matching.forEach { acc ->
            val updated = acc.copy(bankName = newBankName, updatedAt = now)
            accountBalanceDao.updateBalance(updated)
            syncChangeTracker?.get()?.trackAccount(updated, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE)
        }
        return matching.size
    }

    suspend fun updateAccountCustomId(bankName: String, accountLast4: String, customId: String?): Int {
        val now = LocalDateTime.now()
        val matching = accountBalanceDao.getBalanceHistoryForAccount(bankName, accountLast4)
            .filter { isLocalOwner(it.ownerId) }
        matching.forEach { acc ->
            val updated = acc.copy(customId = customId, updatedAt = now)
            accountBalanceDao.updateBalance(updated)
            syncChangeTracker?.get()?.trackAccount(updated, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE)
        }
        return matching.size
    }

    suspend fun deleteAllBalances() {
        accountBalanceDao.deleteAllBalances()
    }

    suspend fun deleteAllLocalBalances(): Int {
        val localBalances = accountBalanceDao.getAllBalances().first().filter { isLocalOwner(it.ownerId) }
        localBalances.forEach { accountBalanceDao.deleteBalanceById(it.id) }
        return localBalances.size
    }

    suspend fun deleteSampleBalances() {
        accountBalanceDao.deleteSampleBalances()
    }

    suspend fun getAccountByLast4(accountLast4: String): AccountBalanceEntity? {
        return accountBalanceDao.getAllBalances().first()
            .firstOrNull {
                isLocalOwner(it.ownerId) &&
                    (it.accountLast4 == accountLast4 || it.accountLast4.endsWith(accountLast4))
            }
            ?: accountBalanceDao.getAccountByLast4(accountLast4)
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
