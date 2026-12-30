package com.reddy.vittify.data.webcompanion

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.BudgetEntity
import com.reddy.vittify.data.database.entity.CardEntity
import com.reddy.vittify.data.database.entity.CardType
import com.reddy.vittify.data.database.entity.CategoryType
import com.reddy.vittify.data.database.entity.SubscriptionEntity
import com.reddy.vittify.data.database.entity.SubscriptionState
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.nlp.NlpTransactionParser
import com.reddy.vittify.data.preferences.AccentColor
import com.reddy.vittify.data.preferences.ThemeStyle
import com.reddy.vittify.data.preferences.UserPreferences
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.BudgetRepository
import com.reddy.vittify.data.repository.BudgetWithSpending
import com.reddy.vittify.data.repository.CardRepository
import com.reddy.vittify.data.repository.CategoryRepository
import com.reddy.vittify.data.repository.CurrencyRepository
import com.reddy.vittify.data.repository.PersonLedgerRepository
import com.reddy.vittify.data.repository.SubcategoryRepository
import com.reddy.vittify.data.repository.SubscriptionRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.model.CoupleViewState
import com.reddy.vittify.data.sync.model.canDeleteOwnerRecord
import com.reddy.vittify.data.sync.model.canEditOwnerRecord
import com.reddy.vittify.data.sync.model.coupleViewState
import com.reddy.vittify.data.sync.model.filterByViewMode
import com.reddy.vittify.data.sync.model.isLocalOwnerRecord
import com.reddy.vittify.data.sync.model.isPartnerOwnerRecord
import com.reddy.vittify.data.sync.model.resolveRecordOwnerId
import com.reddy.vittify.domain.service.TransactionBalanceService
import com.reddy.vittify.domain.usecase.AddTransactionUseCase
import com.reddy.vittify.utils.SubscriptionUtils
import com.reddy.vittify.webcompanion.contract.BulkUpdateTransactionsRequest
import com.reddy.vittify.webcompanion.contract.CompanionAccountDto
import com.reddy.vittify.webcompanion.contract.CompanionBootstrapSettingsDto
import com.reddy.vittify.webcompanion.contract.CompanionBudgetDto
import com.reddy.vittify.webcompanion.contract.CompanionCardDto
import com.reddy.vittify.webcompanion.contract.CompanionCategoryDto
import com.reddy.vittify.webcompanion.contract.CompanionCategorySpendDto
import com.reddy.vittify.webcompanion.contract.CompanionDailySpendDto
import com.reddy.vittify.webcompanion.contract.CompanionOverviewDto
import com.reddy.vittify.webcompanion.contract.CompanionShortcutDto
import com.reddy.vittify.webcompanion.contract.CompanionSubcategoryDto
import com.reddy.vittify.webcompanion.contract.CompanionSubscriptionDto
import com.reddy.vittify.webcompanion.contract.CompanionTransactionDto
import com.reddy.vittify.webcompanion.contract.CreateCategoryRequest
import com.reddy.vittify.webcompanion.contract.GlobalSearchResponse
import com.reddy.vittify.webcompanion.contract.ListTransactionsRequest
import com.reddy.vittify.webcompanion.contract.ListTransactionsResponse
import com.reddy.vittify.webcompanion.contract.MutationResultDto
import com.reddy.vittify.webcompanion.contract.ParsedTransactionDraftDto
import com.reddy.vittify.webcompanion.contract.PhoneThemeStateDto
import com.reddy.vittify.webcompanion.contract.UpsertAccountRequest
import com.reddy.vittify.webcompanion.contract.UpsertBudgetRequest
import com.reddy.vittify.webcompanion.contract.UpsertCardRequest
import com.reddy.vittify.webcompanion.contract.UpsertSubscriptionRequest
import com.reddy.vittify.webcompanion.contract.UpsertTransactionRequest
import com.reddy.vittify.webcompanion.contract.WebCompanionGateway
import com.reddy.vittify.webcompanion.contract.WebCompanionPreferencesDto
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppWebCompanionGateway @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val accountBalanceRepository: AccountBalanceRepository,
    private val cardRepository: CardRepository,
    private val transactionRepository: TransactionRepository,
    private val addTransactionUseCase: AddTransactionUseCase,
    private val transactionBalanceService: TransactionBalanceService,
    private val categoryRepository: CategoryRepository,
    private val subcategoryRepository: SubcategoryRepository,
    private val budgetRepository: BudgetRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val personLedgerRepository: PersonLedgerRepository,
    private val nlpTransactionParser: NlpTransactionParser,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val currencyRepository: CurrencyRepository,
    private val currencyConversionService: CurrencyConversionService,
    private val p2pPreferences: P2pSyncPreferencesRepository,
) : WebCompanionGateway {

    private val accountPrefs by lazy {
        context.getSharedPreferences("account_prefs", Context.MODE_PRIVATE)
    }

    private data class PartnerScope(
        val myDeviceId: String,
        val coupleState: CoupleViewState,
        val partnerAllowsSeeBalances: Boolean,
        val partnerAllowsEdit: Boolean,
        val partnerAllowsDelete: Boolean,
        val hiddenAccountKeys: Set<String>
    )

    private suspend fun loadPartnerScope(): PartnerScope {
        return PartnerScope(
            myDeviceId = p2pPreferences.getDeviceId(),
            coupleState = p2pPreferences.coupleViewState.first(),
            partnerAllowsSeeBalances = p2pPreferences.partnerAllowsSeeBalancesFlow.first(),
            partnerAllowsEdit = p2pPreferences.partnerAllowsEditDataFlow.first(),
            partnerAllowsDelete = p2pPreferences.partnerAllowsDeleteDataFlow.first(),
            hiddenAccountKeys = accountPrefs.getStringSet("hidden_accounts", emptySet()).orEmpty()
        )
    }

    private fun PartnerScope.ownerMaps(accounts: List<AccountBalanceEntity>): Pair<Map<String, String>, Map<String, String>> {
        val byId = accounts.associate { it.id to it.ownerId }
        val unambiguousLast4 = accounts
            .filter { it.accountLast4.isNotBlank() }
            .groupBy { it.accountLast4 }
            .mapNotNull { (last4, list) ->
                val owners = list.map { it.ownerId }.filter { it.isNotBlank() }.distinct()
                if (owners.size == 1) last4 to owners.first() else null
            }
            .toMap()
        return byId to unambiguousLast4
    }

    private fun PartnerScope.visibleAccounts(allAccounts: List<AccountBalanceEntity>): List<AccountBalanceEntity> {
        return allAccounts
            .filterByViewMode(coupleState.viewMode, coupleState.coupleEnabled, myDeviceId, coupleState.partnerDeviceId) { it.ownerId }
            .filter { acc ->
                if (!partnerAllowsSeeBalances && isPartnerOwnerRecord(acc.ownerId, myDeviceId, coupleState.partnerDeviceId)) {
                    return@filter false
                }
                acc.id !in hiddenAccountKeys && "${acc.bankName}_${acc.accountLast4}" !in hiddenAccountKeys
            }
    }

    private fun PartnerScope.filterTransactions(
        allTxns: List<TransactionEntity>,
        allAccounts: List<AccountBalanceEntity>
    ): List<TransactionEntity> {
        val (byId, unambiguousLast4) = ownerMaps(allAccounts)
        return allTxns.filterByViewMode(
            coupleState.viewMode,
            coupleState.coupleEnabled,
            myDeviceId,
            coupleState.partnerDeviceId
        ) { tx ->
            resolveRecordOwnerId(
                recordOwnerId = tx.ownerId,
                accountId = tx.fromAccountId ?: tx.toAccountId,
                accountLast4 = tx.fromAccount ?: tx.toAccount,
                accountOwnerById = byId,
                unambiguousLast4Owner = unambiguousLast4,
                fallbackOwnerId = myDeviceId
            )
        }
    }

    private suspend fun convertAmountSafe(amount: BigDecimal, fromCurrency: String, toCurrency: String): BigDecimal {
        if (fromCurrency.equals(toCurrency, ignoreCase = true) || amount.compareTo(BigDecimal.ZERO) == 0) {
            return amount
        }
        return currencyConversionService.convertAmount(
            amount = amount,
            fromCurrency = fromCurrency,
            toCurrency = toCurrency
        )
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override suspend fun getDeviceDisplayName(): String {
        val model = Build.MODEL.orEmpty().trim()
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        return when {
            model.isEmpty() -> "Vittify Android"
            manufacturer.isNotEmpty() && !model.startsWith(manufacturer, ignoreCase = true) ->
                "$manufacturer $model"
            else -> model
        }
    }

    override suspend fun getOverview(): CompanionOverviewDto {
        val scope = loadPartnerScope()
        val rawAccounts = accountBalanceRepository.getAllLatestBalances().first()
        val accounts = scope.visibleAccounts(rawAccounts)
        val cards = cardRepository.getAllCards().first()
            .filterByViewMode(scope.coupleState.viewMode, scope.coupleState.coupleEnabled, scope.myDeviceId, scope.coupleState.partnerDeviceId) { it.ownerId }
        val transactions = scope.filterTransactions(
            transactionRepository.getAllTransactions().first().filter { !it.isDeleted && !it.transactionType.isBalanceMarker() },
            rawAccounts
        )
        val settlementIds = personLedgerRepository.getSettlementTransactionIdsSync().toSet()
        val subscriptions = subscriptionRepository.getActiveSubscriptions().first()
            .filterByViewMode(scope.coupleState.viewMode, scope.coupleState.coupleEnabled, scope.myDeviceId, scope.coupleState.partnerDeviceId) { it.ownerId }
        val primaryCurrency = currencyRepository.effectiveBaseCurrencyCode.first()

        val ccAccountIds = rawAccounts.filter { it.isCreditCard }.map { it.id }.toSet()
        val ccLast4Keys = rawAccounts.filter { it.isCreditCard && it.accountLast4.isNotBlank() }
            .map { "${it.accountLast4}|${isLocalOwnerRecord(it.ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId)}" }
            .toSet()

        fun TransactionEntity.isCcExpense(): Boolean =
            transactionType == TransactionType.EXPENSE ||
                (transactionType == TransactionType.CREDIT && (
                    accountId in ccAccountIds ||
                        fromAccountId in ccAccountIds ||
                        "${fromAccount.orEmpty()}|${isLocalOwnerRecord(ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId)}" in ccLast4Keys
                    ))

        fun TransactionEntity.isCashInflow(): Boolean =
            transactionType == TransactionType.INCOME ||
                (transactionType == TransactionType.CREDIT && !isCcExpense())

        var totalLiquidity = BigDecimal.ZERO
        for (item in accounts) {
            val converted = convertAmountSafe(item.balance, item.currency, primaryCurrency)
            totalLiquidity = if (item.isCreditCard) {
                totalLiquidity - converted
            } else {
                totalLiquidity + converted
            }
        }

        val currentMonth = YearMonth.now()
        val monthTxns = transactions.filter {
            it.id !in settlementIds && YearMonth.from(it.dateTime) == currentMonth
        }

        var monthIncome = BigDecimal.ZERO
        val expenseTxns = mutableListOf<TransactionEntity>()
        var monthExpense = BigDecimal.ZERO
        for (t in monthTxns) {
            when {
                t.isCashInflow() -> monthIncome += convertAmountSafe(t.amount, t.currency, primaryCurrency)
                t.isCcExpense() -> {
                    expenseTxns.add(t)
                    monthExpense += convertAmountSafe(t.amount, t.currency, primaryCurrency)
                }
            }
        }

        val savingsRate = if (monthIncome > BigDecimal.ZERO) {
            val saved = (monthIncome - monthExpense).coerceAtLeast(BigDecimal.ZERO)
            saved.multiply(BigDecimal(100))
                .divide(monthIncome, 0, RoundingMode.HALF_UP)
                .toInt()
                .coerceIn(0, 100)
        } else 0

        val today = LocalDate.now()
        val dailySpendLast7 = (6L downTo 0L).map { offset ->
            val day = today.minusDays(offset)
            var totalForDay = BigDecimal.ZERO
            transactions
                .filter { it.id !in settlementIds && it.dateTime.toLocalDate() == day && it.isCcExpense() }
                .forEach { t ->
                    totalForDay += convertAmountSafe(t.amount, t.currency, primaryCurrency)
                }
            CompanionDailySpendDto(
                dateIso = day.toString(),
                label = day.dayOfWeek.getDisplayName(JavaTextStyle.SHORT, Locale.ENGLISH).take(3),
                amount = totalForDay.toMoneyString(),
            )
        }

        val topCategories = expenseTxns
            .groupBy { it.category.ifBlank { "Miscellaneous" } }
            .map { (cat, list) ->
                var total = BigDecimal.ZERO
                list.forEach { t ->
                    total += convertAmountSafe(t.amount, t.currency, primaryCurrency)
                }
                val pct = if (monthExpense > BigDecimal.ZERO) {
                    total.multiply(BigDecimal(100))
                        .divide(monthExpense, 0, RoundingMode.HALF_UP)
                        .toInt()
                        .coerceIn(0, 100)
                } else 0
                Triple(cat, total, Pair(pct, list.size))
            }
            .sortedByDescending { it.second }
            .take(5)
            .map { (cat, total, meta) ->
                CompanionCategorySpendDto(
                    category = cat,
                    amount = total.toMoneyString(),
                    percentage = meta.first,
                    count = meta.second,
                )
            }

        var subMonthlyTotal = BigDecimal.ZERO
        subscriptions.forEach { s ->
            val converted = convertAmountSafe(s.amount, s.currency, primaryCurrency)
            subMonthlyTotal += SubscriptionUtils.monthlyEquivalent(converted, s.billingCycle)
        }

        return CompanionOverviewDto(
            deviceName = getDeviceDisplayName(),
            accountCount = accounts.size,
            cardCount = cards.size,
            transactionCount = transactions.size,
            primaryCurrency = primaryCurrency,
            totalLiquidity = totalLiquidity.toMoneyString(),
            monthIncome = monthIncome.toMoneyString(),
            monthExpense = monthExpense.toMoneyString(),
            monthSavingsRatePct = savingsRate,
            activeSubscriptionCount = subscriptions.size,
            monthlySubscriptionTotal = subMonthlyTotal.toMoneyString(),
            dailySpendLast7 = dailySpendLast7,
            topCategoriesThisMonth = topCategories,
        )
    }

    // --- Accounts CRUD ---

    override suspend fun listAccounts(): List<CompanionAccountDto> {
        val scope = loadPartnerScope()
        return scope.visibleAccounts(accountBalanceRepository.getAllLatestBalances().first())
            .sortedByDescending { it.updatedAt }
            .map { it.toDto() }
    }

    override suspend fun upsertAccount(request: UpsertAccountRequest): CompanionAccountDto {
        val bankName = request.bankName.trim()
        val last4 = request.accountLast4.trim()
        require(bankName.isNotEmpty()) { "Bank or wallet name is required." }
        require(last4.isNotEmpty()) { "Account identifier (e.g. last 4 digits or WALLET) is required." }

        val parsedBalance = parseDecimal(request.balance, "balance")
        val parsedLimit = request.creditLimit?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { parseDecimal(it, "credit limit") }
        val now = LocalDateTime.now()
        val scope = loadPartnerScope()

        val existing = request.id?.takeIf { it.isNotBlank() }?.let {
            accountBalanceRepository.getAccountById(it)
        }

        return if (existing != null) {
            if (!canEditOwnerRecord(existing.ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId, scope.partnerAllowsEdit)) {
                throw IllegalStateException("Read-only: partner editing is disabled.")
            }
            val updated = existing.copy(
                bankName = bankName,
                accountLast4 = last4,
                accountName = request.accountName?.trim()?.takeIf { it.isNotEmpty() },
                balance = parsedBalance,
                currency = request.currency.ifBlank { "INR" },
                isCreditCard = request.isCreditCard,
                isWallet = request.isWallet,
                creditLimit = parsedLimit,
                timestamp = now,
                updatedAt = now,
            )
            accountBalanceRepository.updateBalance(updated)
            updated.toDto()
        } else {
            val entity = AccountBalanceEntity(
                bankName = bankName,
                accountLast4 = last4,
                accountName = request.accountName?.trim()?.takeIf { it.isNotEmpty() },
                balance = parsedBalance,
                currency = request.currency.ifBlank { "INR" },
                isCreditCard = request.isCreditCard,
                isWallet = request.isWallet,
                creditLimit = parsedLimit,
                timestamp = now,
                ownerId = scope.myDeviceId,
                createdAt = now,
                updatedAt = now,
            )
            val id = accountBalanceRepository.insertBalance(entity)
            entity.copy(id = id).toDto()
        }
    }

    override suspend fun deleteAccount(id: String): MutationResultDto {
        require(id.isNotBlank()) { "Account ID is required." }
        val scope = loadPartnerScope()
        val existing = accountBalanceRepository.getAccountById(id)
        if (existing != null) {
            if (!canDeleteOwnerRecord(existing.ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId, scope.partnerAllowsDelete)) {
                throw IllegalStateException("Read-only: partner deletion is disabled.")
            }
            transactionRepository.handleAccountDeletion(
                bankName = existing.bankName,
                accountLast4 = existing.accountLast4,
                accountIds = listOf(existing.id)
            )
        }
        accountBalanceRepository.deleteAccountById(id)
        return MutationResultDto(success = true, id = id, affectedCount = if (existing != null) 1 else 0)
    }

    // --- Cards CRUD ---

    override suspend fun listCards(): List<CompanionCardDto> {
        val scope = loadPartnerScope()
        return cardRepository.getAllCards().first()
            .filterByViewMode(scope.coupleState.viewMode, scope.coupleState.coupleEnabled, scope.myDeviceId, scope.coupleState.partnerDeviceId) { it.ownerId }
            .filter { card ->
                scope.partnerAllowsSeeBalances || !isPartnerOwnerRecord(card.ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId)
            }
            .sortedByDescending { it.updatedAt }
            .map { it.toDto() }
    }

    override suspend fun upsertCard(request: UpsertCardRequest): CompanionCardDto {
        val bankName = request.bankName.trim()
        val last4 = request.cardLast4.trim()
        require(bankName.isNotEmpty()) { "Bank name is required." }
        require(last4.isNotEmpty()) { "Card last 4 digits are required." }

        val cardType = runCatching {
            CardType.valueOf(request.cardType.trim().uppercase())
        }.getOrElse {
            throw IllegalArgumentException("Card type must be DEBIT or CREDIT.")
        }

        val parsedLastBalance = request.lastBalance?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { parseDecimal(it, "card balance") }
        val now = LocalDateTime.now()
        val scope = loadPartnerScope()

        val existing = request.id?.takeIf { it > 0L }?.let {
            cardRepository.getCardById(it)
        }

        return if (existing != null) {
            if (!canEditOwnerRecord(existing.ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId, scope.partnerAllowsEdit)) {
                throw IllegalStateException("Read-only: partner editing is disabled.")
            }
            val updated = existing.copy(
                bankName = bankName,
                cardLast4 = last4,
                cardType = cardType,
                accountLast4 = request.accountLast4?.trim()?.takeIf { it.isNotEmpty() },
                nickname = request.nickname?.trim()?.takeIf { it.isNotEmpty() },
                currency = request.currency.ifBlank { "INR" },
                isActive = request.isActive,
                lastBalance = parsedLastBalance,
                updatedAt = now,
            )
            cardRepository.updateCard(updated)
            updated.toDto()
        } else {
            val entity = CardEntity(
                bankName = bankName,
                cardLast4 = last4,
                cardType = cardType,
                accountLast4 = request.accountLast4?.trim()?.takeIf { it.isNotEmpty() },
                nickname = request.nickname?.trim()?.takeIf { it.isNotEmpty() },
                currency = request.currency.ifBlank { "INR" },
                isActive = request.isActive,
                lastBalance = parsedLastBalance,
                ownerId = scope.myDeviceId,
                createdAt = now,
                updatedAt = now,
            )
            val newId = cardRepository.insertCard(entity)
            entity.copy(id = newId).toDto()
        }
    }

    override suspend fun deleteCard(id: Long): MutationResultDto {
        require(id > 0L) { "Card ID is required." }
        val scope = loadPartnerScope()
        val existing = cardRepository.getCardById(id)
        if (existing != null && !canDeleteOwnerRecord(existing.ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId, scope.partnerAllowsDelete)) {
            throw IllegalStateException("Read-only: partner deletion is disabled.")
        }
        cardRepository.deleteCard(id)
        return MutationResultDto(success = true, id = id.toString(), affectedCount = 1)
    }

    // --- Transactions CRUD, Bulk Operations & NLP ---

    override suspend fun listTransactions(request: ListTransactionsRequest): ListTransactionsResponse {
        val scope = loadPartnerScope()
        val queryLower = request.query?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val typeFilter = request.type?.trim()?.uppercase()?.takeIf { it.isNotEmpty() && it != "ALL" }
        val catFilter = request.category?.trim()?.takeIf { it.isNotEmpty() && !it.equals("ALL", ignoreCase = true) }
        val accFilter = request.accountId?.trim()?.takeIf { it.isNotEmpty() && !it.equals("ALL", ignoreCase = true) }
        val targetAccount = accFilter?.let { accountBalanceRepository.getAccountById(it) }
        val rawAccounts = accountBalanceRepository.getAllLatestBalances().first()
        if (targetAccount != null && isPartnerOwnerRecord(targetAccount.ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId) && !scope.partnerAllowsSeeBalances) {
            return ListTransactionsResponse(items = emptyList(), totalCount = 0)
        }

        val baseTransactions = if (targetAccount != null) {
            val isTargetPartner = isPartnerOwnerRecord(targetAccount.ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId)
            if (!isTargetPartner) {
                accountBalanceRepository.ensureInitialBalanceForAccount(targetAccount)
            }
            transactionRepository.getTransactionsForAccount(
                accountId = targetAccount.id,
                bankName = targetAccount.bankName,
                accountLast4 = targetAccount.accountLast4,
            ).filter { tx ->
                isPartnerOwnerRecord(tx.ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId) == isTargetPartner
            }
        } else {
            scope.filterTransactions(transactionRepository.getAllTransactions().first(), rawAccounts)
        }

        val filtered = baseTransactions
            .asSequence()
            .filter { !it.isDeleted }
            .filter { targetAccount != null || !it.transactionType.isBalanceMarker() }
            .filter { typeFilter == null || it.transactionType.name == typeFilter }
            .filter { catFilter == null || it.category.equals(catFilter, ignoreCase = true) }
            .filter {
                accFilter == null ||
                    it.accountId == accFilter ||
                    it.fromAccountId == accFilter ||
                    it.toAccountId == accFilter ||
                    (targetAccount != null && (
                        (it.accountId.isNullOrBlank() && it.fromAccountId.isNullOrBlank() && (
                            it.fromAccount.equals(targetAccount.bankName, ignoreCase = true) ||
                            (targetAccount.accountLast4.isNotBlank() && it.fromAccount?.endsWith(targetAccount.accountLast4) == true)
                        )) ||
                        (it.toAccountId.isNullOrBlank() && (
                            it.toAccount.equals(targetAccount.bankName, ignoreCase = true) ||
                            (targetAccount.accountLast4.isNotBlank() && it.toAccount?.endsWith(targetAccount.accountLast4) == true)
                        ))
                    ))
            }
            .filter { txn ->
                if (queryLower == null) true
                else {
                    txn.merchantName.lowercase().contains(queryLower) ||
                        txn.category.lowercase().contains(queryLower) ||
                        (txn.subcategory?.lowercase()?.contains(queryLower) == true) ||
                        (txn.description?.lowercase()?.contains(queryLower) == true) ||
                        txn.amount.toPlainString().contains(queryLower)
                }
            }
            .sortedWith(compareByDescending<TransactionEntity> { it.dateTime }.thenByDescending { it.id })
            .toList()

        val safeOffset = request.offset.coerceAtLeast(0)
        val safeLimit = request.limit.coerceIn(1, 500)
        val page = filtered.drop(safeOffset).take(safeLimit).map {
            val dto = it.toDto()
            if (!scope.partnerAllowsSeeBalances && isPartnerOwnerRecord(it.ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId)) {
                dto.copy(balanceAfter = null)
            } else {
                dto
            }
        }

        return ListTransactionsResponse(items = page, totalCount = filtered.size)
    }

    override suspend fun upsertTransaction(request: UpsertTransactionRequest): CompanionTransactionDto {
        val merchant = request.merchantName.trim()
        require(merchant.isNotEmpty()) { "Merchant or title is required." }
        val amount = parseDecimal(request.amount, "amount")
        require(amount > BigDecimal.ZERO) { "Amount must be greater than zero." }

        val txType = runCatching {
            TransactionType.valueOf(request.transactionType.trim().uppercase())
        }.getOrElse {
            throw IllegalArgumentException("Invalid transaction type.")
        }

        val category = request.category.trim().ifBlank { "Miscellaneous" }
        val subcategory = request.subcategory?.trim()?.takeIf { it.isNotEmpty() }
        val description = request.description?.trim()?.takeIf { it.isNotEmpty() }
        val currency = request.currency.trim().ifBlank { "INR" }
        val dateTime = request.dateTimeIso?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { parseDateTime(it) } ?: LocalDateTime.now()

        val sourceAcc = request.accountId?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { accountBalanceRepository.getAccountById(it) }
        val targetAcc = if (txType == TransactionType.TRANSFER) {
            request.toAccountId?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { accountBalanceRepository.getAccountById(it) }
        } else null

        val scope = loadPartnerScope()
        val existing = request.id?.takeIf { it > 0L }?.let {
            transactionRepository.getTransactionById(it)
        }

        return if (existing != null && !existing.isDeleted) {
            if (!canEditOwnerRecord(existing.ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId, scope.partnerAllowsEdit)) {
                throw IllegalStateException("Read-only: partner editing is disabled.")
            }
            val resolvedToAccountId = targetAcc?.id ?: if (txType == TransactionType.TRANSFER) request.toAccountId else null
            val resolvedTargetAmount = if (txType == TransactionType.TRANSFER) {
                val transferInputsChanged = existing.transactionType != TransactionType.TRANSFER ||
                    existing.amount.compareTo(amount) != 0 ||
                    !existing.currency.equals(currency, ignoreCase = true) ||
                    existing.toAccountId != resolvedToAccountId
                when {
                    !transferInputsChanged && existing.targetAmount != null -> existing.targetAmount
                    targetAcc != null && !targetAcc.currency.equals(currency, ignoreCase = true) -> {
                        currencyConversionService.convertAmountOrNull(
                            amount = amount,
                            fromCurrency = currency,
                            toCurrency = targetAcc.currency,
                            date = dateTime.toLocalDate()
                        ) ?: if (!transferInputsChanged) existing.targetAmount else null
                    }
                    else -> amount
                }
            } else null

            val updated = existing.copy(
                amount = amount,
                merchantName = merchant,
                category = category,
                subcategory = subcategory,
                transactionType = txType,
                dateTime = dateTime,
                description = description,
                currency = currency,
                accountId = sourceAcc?.id ?: request.accountId,
                fromAccountId = sourceAcc?.id ?: request.accountId,
                toAccountId = resolvedToAccountId,
                fromAccount = sourceAcc?.accountLast4 ?: existing.fromAccount,
                toAccount = targetAcc?.accountLast4 ?: if (txType == TransactionType.TRANSFER) existing.toAccount else null,
                targetAmount = resolvedTargetAmount,
                updatedAt = LocalDateTime.now(),
            )
            transactionRepository.updateTransaction(updated)
            transactionBalanceService.updateTransaction(existing, updated)
            updated.toDto()
        } else {
            val newTargetAmount = if (txType == TransactionType.TRANSFER && targetAcc != null) {
                if (!targetAcc.currency.equals(currency, ignoreCase = true)) {
                    currencyConversionService.convertAmountOrNull(
                        amount = amount,
                        fromCurrency = currency,
                        toCurrency = targetAcc.currency,
                        date = dateTime.toLocalDate()
                    )
                } else {
                    amount
                }
            } else null
            val newId = addTransactionUseCase.execute(
                amount = amount,
                merchant = merchant,
                category = category,
                type = txType,
                date = dateTime,
                notes = description,
                subcategory = subcategory,
                currency = currency,
                sourceAccountId = sourceAcc?.id,
                bankName = sourceAcc?.bankName,
                accountLast4 = sourceAcc?.accountLast4,
                targetAccountBankName = targetAcc?.bankName,
                targetAccountLast4 = targetAcc?.accountLast4,
                targetAccountId = targetAcc?.id,
                targetAmount = newTargetAmount,
            )
            transactionRepository.getTransactionById(newId)?.toDto()
                ?: throw IllegalStateException("Saved transaction could not be loaded.")
        }
    }

    override suspend fun bulkUpdateTransactions(request: BulkUpdateTransactionsRequest): MutationResultDto {
        val ids = request.ids.distinct().filter { it > 0L }
        require(ids.isNotEmpty()) { "Select at least one transaction." }
        val scope = loadPartnerScope()

        val newType = request.transactionType?.trim()?.takeIf { it.isNotEmpty() }?.let {
            runCatching { TransactionType.valueOf(it.uppercase()) }.getOrNull()
        }
        val targetAcc = request.accountId?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { accountBalanceRepository.getAccountById(it) }
        val newCat = request.category?.trim()?.takeIf { it.isNotEmpty() }
        val newSub = request.subcategory?.trim()?.takeIf { it.isNotEmpty() }
        val tag = request.appendNoteTag?.trim()?.takeIf { it.isNotEmpty() }

        var count = 0
        for (id in ids) {
            val old = transactionRepository.getTransactionById(id) ?: continue
            if (old.isDeleted) continue
            if (!canEditOwnerRecord(old.ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId, scope.partnerAllowsEdit)) {
                continue
            }
            val mergedDesc = if (tag != null) {
                val base = old.description?.trim().orEmpty()
                if (base.contains(tag)) base else listOf(base, tag).filter { it.isNotEmpty() }.joinToString(" ")
            } else old.description

            val resolvedType = newType ?: old.transactionType
            val isTransfer = resolvedType == TransactionType.TRANSFER
            val updated = old.copy(
                category = newCat ?: old.category,
                subcategory = newSub ?: old.subcategory,
                transactionType = resolvedType,
                accountId = targetAcc?.id ?: old.accountId,
                fromAccountId = targetAcc?.id ?: old.fromAccountId,
                fromAccount = targetAcc?.accountLast4 ?: old.fromAccount,
                toAccountId = if (isTransfer) old.toAccountId else null,
                toAccount = if (isTransfer) old.toAccount else null,
                targetAmount = if (isTransfer) old.targetAmount else null,
                description = mergedDesc,
                updatedAt = LocalDateTime.now(),
            )
            transactionRepository.updateTransaction(updated)
            if (updated.transactionType != old.transactionType || updated.accountId != old.accountId) {
                transactionBalanceService.updateTransaction(old, updated)
            }
            count += 1
        }
        return MutationResultDto(success = true, affectedCount = count)
    }

    override suspend fun bulkDeleteTransactions(ids: List<Long>): MutationResultDto {
        val validIds = ids.distinct().filter { it > 0L }
        require(validIds.isNotEmpty()) { "Select at least one transaction." }
        val scope = loadPartnerScope()
        val entities = validIds.mapNotNull { transactionRepository.getTransactionById(it) }
            .filter {
                !it.isDeleted && canDeleteOwnerRecord(it.ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId, scope.partnerAllowsDelete)
            }
        if (entities.isNotEmpty()) {
            transactionRepository.deleteTransactions(entities, hardDelete = false)
        }
        return MutationResultDto(success = true, affectedCount = entities.size)
    }

    override suspend fun restoreTransactions(ids: List<Long>): MutationResultDto {
        val validIds = ids.distinct().filter { it > 0L }
        val scope = loadPartnerScope()
        val entities = validIds.mapNotNull { transactionRepository.getTransactionById(it) }
            .filter {
                it.isDeleted && canDeleteOwnerRecord(it.ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId, scope.partnerAllowsDelete)
            }
        if (entities.isNotEmpty()) {
            transactionRepository.undoDeleteTransactions(entities)
        }
        return MutationResultDto(success = true, affectedCount = entities.size)
    }

    override suspend fun parseNlpDraft(input: String): ParsedTransactionDraftDto {
        val trimmed = input.trim()
        require(trimmed.isNotEmpty()) { "Enter a transaction phrase like 'Coffee 240 via HDFC'." }
        val draft = nlpTransactionParser.parse(trimmed) ?: nlpTransactionParser.parseWithRegex(trimmed)
        val matchedAccount = if (draft.bankName.isNotBlank()) {
            val scope = loadPartnerScope()
            val needle = draft.bankName.lowercase()
            accountBalanceRepository.getAllLatestBalances().first()
                .filter { isLocalOwnerRecord(it.ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId) }
                .firstOrNull { acc ->
                    acc.bankName.lowercase().contains(needle) ||
                        (acc.accountName?.lowercase()?.contains(needle) == true) ||
                        acc.accountLast4.lowercase().contains(needle)
                }
        } else null

        return ParsedTransactionDraftDto(
            amount = draft.amount,
            merchantName = draft.merchant,
            transactionType = draft.type.name,
            bankName = draft.bankName,
            accountId = matchedAccount?.id,
            category = draft.category.ifBlank { "Miscellaneous" },
            subcategory = draft.subcategory,
            description = draft.notes,
            dateTimeIso = draft.date?.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
        )
    }

    // --- Categories ---

    override suspend fun listCategories(): List<CompanionCategoryDto> {
        val cats = categoryRepository.getAllCategories().first()
        val subs = subcategoryRepository.getAllSubcategories().first().groupBy { it.categoryId }
        return cats.map { cat ->
            CompanionCategoryDto(
                id = cat.id,
                name = cat.name,
                description = cat.description,
                color = cat.color,
                categoryType = cat.categoryType.name,
                isSystem = cat.isSystem,
                iconName = cat.iconName.takeIf { it.isNotBlank() },
                subcategories = (subs[cat.id] ?: emptyList()).map { sub ->
                    CompanionSubcategoryDto(
                        id = sub.id,
                        categoryId = sub.categoryId,
                        name = sub.name,
                        color = sub.color,
                        iconName = sub.iconName.takeIf { it.isNotBlank() },
                    )
                },
            )
        }
    }

    override suspend fun createCategory(request: CreateCategoryRequest): CompanionCategoryDto {
        val name = request.name.trim()
        require(name.isNotEmpty()) { "Category name is required." }
        val type = runCatching {
            CategoryType.valueOf(request.categoryType.trim().uppercase())
        }.getOrDefault(CategoryType.EXPENSE)
        val id = categoryRepository.createCategory(
            name = name,
            description = request.description.trim(),
            color = request.color.ifBlank { "#5E43D6" },
            categoryType = type,
        )
        val created = categoryRepository.getCategoryById(id)
            ?: throw IllegalStateException("Could not load created category.")
        return CompanionCategoryDto(
            id = created.id,
            name = created.name,
            description = created.description,
            color = created.color,
            categoryType = created.categoryType.name,
            isSystem = created.isSystem,
        )
    }

    override suspend fun deleteCategory(id: Long): MutationResultDto {
        val deleted = categoryRepository.deleteCategory(id)
        if (!deleted) {
            throw IllegalStateException("System categories cannot be deleted.")
        }
        return MutationResultDto(success = true, id = id.toString(), affectedCount = 1)
    }

    // --- Budgets & Subscriptions CRUD ---

    override suspend fun listBudgets(): List<CompanionBudgetDto> {
        val scope = loadPartnerScope()
        return budgetRepository.getAllBudgetsWithSpending().first()
            .filterByViewMode(scope.coupleState.viewMode, scope.coupleState.coupleEnabled, scope.myDeviceId, scope.coupleState.partnerDeviceId) { it.budget.ownerId }
            .sortedWith(compareByDescending<BudgetWithSpending> { it.budget.year }.thenByDescending { it.budget.month })
            .map { it.toDto() }
    }

    override suspend fun upsertBudget(request: UpsertBudgetRequest): CompanionBudgetDto {
        val name = request.name.trim()
        require(name.isNotEmpty()) { "Budget name is required." }
        val amount = parseDecimal(request.amount, "budget limit")
        require(amount > BigDecimal.ZERO) { "Budget limit must be greater than zero." }
        val yearMonth = YearMonth.of(request.year.coerceIn(2000, 2100), request.month.coerceIn(1, 12))
        val start = yearMonth.atDay(1).atStartOfDay()
        val end = yearMonth.atEndOfMonth().atTime(java.time.LocalTime.MAX)
        val scope = loadPartnerScope()

        val existing = request.id?.takeIf { it > 0L }?.let { budgetRepository.getBudgetById(it) }
        val savedId = if (existing != null) {
            if (!canEditOwnerRecord(existing.ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId, scope.partnerAllowsEdit)) {
                throw IllegalStateException("Read-only: partner editing is disabled.")
            }
            val updated = existing.copy(
                name = name,
                amount = amount,
                currency = request.currency.ifBlank { "INR" },
                year = yearMonth.year,
                month = yearMonth.monthValue,
                startDate = start,
                endDate = end,
                color = request.color.ifBlank { "#34D399" },
                updatedAt = LocalDateTime.now(),
            )
            budgetRepository.updateBudget(updated)
            updated.id
        } else {
            budgetRepository.insertBudget(
                BudgetEntity(
                    name = name,
                    amount = amount,
                    year = yearMonth.year,
                    month = yearMonth.monthValue,
                    currency = request.currency.ifBlank { "INR" },
                    startDate = start,
                    endDate = end,
                    color = request.color.ifBlank { "#34D399" },
                    ownerId = scope.myDeviceId,
                ),
            )
        }
        val fresh = budgetRepository.getBudgetById(savedId)
            ?: throw IllegalStateException("Saved budget could not be loaded.")
        return budgetRepository.getBudgetWithSpending(fresh).toDto()
    }

    override suspend fun deleteBudget(id: Long): MutationResultDto {
        require(id > 0L) { "Budget ID is required." }
        val scope = loadPartnerScope()
        val existing = budgetRepository.getBudgetById(id)
        if (existing != null && !canDeleteOwnerRecord(existing.ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId, scope.partnerAllowsDelete)) {
            throw IllegalStateException("Read-only: partner deletion is disabled.")
        }
        budgetRepository.deleteBudget(id)
        return MutationResultDto(success = true, id = id.toString(), affectedCount = 1)
    }

    override suspend fun listSubscriptions(): List<CompanionSubscriptionDto> {
        val scope = loadPartnerScope()
        return subscriptionRepository.getAllSubscriptions().first()
            .filterByViewMode(scope.coupleState.viewMode, scope.coupleState.coupleEnabled, scope.myDeviceId, scope.coupleState.partnerDeviceId) { it.ownerId }
            .sortedWith(compareBy<SubscriptionEntity> { it.state.name }.thenBy { it.nextPaymentDate ?: LocalDate.MAX })
            .map { it.toDto() }
    }

    override suspend fun upsertSubscription(request: UpsertSubscriptionRequest): CompanionSubscriptionDto {
        val merchant = request.merchantName.trim()
        require(merchant.isNotEmpty()) { "Merchant name is required." }
        val amount = parseDecimal(request.amount, "amount")
        require(amount > BigDecimal.ZERO) { "Amount must be greater than zero." }
        val nextDate = request.nextPaymentDateIso?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { parseLocalDate(it) }
        val state = runCatching {
            SubscriptionState.valueOf(request.state.trim().uppercase())
        }.getOrDefault(SubscriptionState.ACTIVE)
        val scope = loadPartnerScope()

        val existing = request.id?.takeIf { it > 0L }?.let { subscriptionRepository.getSubscriptionById(it) }
        return if (existing != null) {
            if (!canEditOwnerRecord(existing.ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId, scope.partnerAllowsEdit)) {
                throw IllegalStateException("Read-only: partner editing is disabled.")
            }
            val updated = existing.copy(
                merchantName = merchant,
                amount = amount,
                currency = request.currency.ifBlank { "INR" },
                nextPaymentDate = nextDate,
                bankName = request.bankName?.trim()?.takeIf { it.isNotEmpty() },
                category = request.category?.trim()?.takeIf { it.isNotEmpty() },
                billingCycle = request.billingCycle?.trim()?.takeIf { it.isNotEmpty() },
                state = state,
                updatedAt = LocalDateTime.now(),
            )
            subscriptionRepository.updateSubscription(updated)
            updated.toDto()
        } else {
            val entity = SubscriptionEntity(
                merchantName = merchant,
                amount = amount,
                currency = request.currency.ifBlank { "INR" },
                nextPaymentDate = nextDate,
                bankName = request.bankName?.trim()?.takeIf { it.isNotEmpty() },
                category = request.category?.trim()?.takeIf { it.isNotEmpty() },
                billingCycle = request.billingCycle?.trim()?.takeIf { it.isNotEmpty() } ?: "MONTHLY",
                state = state,
                ownerId = scope.myDeviceId,
            )
            val newId = subscriptionRepository.insertSubscription(entity)
            entity.copy(id = newId).toDto()
        }
    }

    override suspend fun deleteSubscription(id: Long): MutationResultDto {
        require(id > 0L) { "Subscription ID is required." }
        val scope = loadPartnerScope()
        val existing = subscriptionRepository.getSubscriptionById(id)
        if (existing != null && !canDeleteOwnerRecord(existing.ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId, scope.partnerAllowsDelete)) {
            throw IllegalStateException("Read-only: partner deletion is disabled.")
        }
        subscriptionRepository.deleteSubscription(id)
        return MutationResultDto(success = true, id = id.toString(), affectedCount = 1)
    }

    // --- Shortcuts ---

    override suspend fun listShortcuts(): List<CompanionShortcutDto> {
        val raw = userPreferencesRepository.webCompanionShortcutsJson.first()
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<CompanionShortcutDto>>(raw) }
            .getOrDefault(emptyList())
    }

    override suspend fun saveShortcuts(items: List<CompanionShortcutDto>): List<CompanionShortcutDto> {
        val normalized = items.take(32)
        userPreferencesRepository.saveWebCompanionShortcutsJson(json.encodeToString(normalized))
        return normalized
    }

    // --- Global Search ---

    override suspend fun globalSearch(query: String): GlobalSearchResponse {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return GlobalSearchResponse()
        val scope = loadPartnerScope()
        val rawAccounts = accountBalanceRepository.getAllLatestBalances().first()
        val visibleAccounts = scope.visibleAccounts(rawAccounts)

        val txns = scope.filterTransactions(transactionRepository.getAllTransactions().first(), rawAccounts)
            .asSequence()
            .filter { !it.isDeleted && !it.transactionType.isBalanceMarker() }
            .filter {
                it.merchantName.lowercase().contains(needle) ||
                    it.category.lowercase().contains(needle) ||
                    (it.description?.lowercase()?.contains(needle) == true)
            }
            .sortedByDescending { it.dateTime }
            .take(6)
            .map { tx ->
                val dto = tx.toDto()
                if (!scope.partnerAllowsSeeBalances && isPartnerOwnerRecord(tx.ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId)) {
                    dto.copy(balanceAfter = null)
                } else {
                    dto
                }
            }
            .toList()

        val accounts = visibleAccounts
            .filter {
                it.bankName.lowercase().contains(needle) ||
                    it.accountLast4.lowercase().contains(needle) ||
                    (it.accountName?.lowercase()?.contains(needle) == true)
            }
            .take(5)
            .map { it.toDto() }

        val cards = cardRepository.getAllCards().first()
            .filterByViewMode(scope.coupleState.viewMode, scope.coupleState.coupleEnabled, scope.myDeviceId, scope.coupleState.partnerDeviceId) { it.ownerId }
            .filter { card ->
                scope.partnerAllowsSeeBalances || !isPartnerOwnerRecord(card.ownerId, scope.myDeviceId, scope.coupleState.partnerDeviceId)
            }
            .filter {
                it.bankName.lowercase().contains(needle) ||
                    it.cardLast4.lowercase().contains(needle) ||
                    (it.nickname?.lowercase()?.contains(needle) == true)
            }
            .take(5)
            .map { it.toDto() }

        val budgets = budgetRepository.getAllBudgetsWithSpending().first()
            .filterByViewMode(scope.coupleState.viewMode, scope.coupleState.coupleEnabled, scope.myDeviceId, scope.coupleState.partnerDeviceId) { it.budget.ownerId }
            .filter { it.budget.name.lowercase().contains(needle) }
            .take(5)
            .map { it.toDto() }

        return GlobalSearchResponse(
            transactions = txns,
            accounts = accounts,
            cards = cards,
            budgets = budgets,
        )
    }

    // --- Two-Tier Settings & Phone Theme Sync ---

    override suspend fun getBootstrapSettings(): CompanionBootstrapSettingsDto {
        val userPrefs = userPreferencesRepository.userPreferences.first()
        val rawWeb = userPreferencesRepository.webCompanionPrefsJson.first()
        val webPrefs = if (!rawWeb.isNullOrBlank()) {
            runCatching { json.decodeFromString<WebCompanionPreferencesDto>(rawWeb) }
                .getOrDefault(WebCompanionPreferencesDto())
        } else {
            WebCompanionPreferencesDto()
        }
        return CompanionBootstrapSettingsDto(
            phoneTheme = mapPhoneTheme(userPrefs),
            webPreferences = webPrefs,
        )
    }

    override suspend fun saveWebPreferences(prefs: WebCompanionPreferencesDto): CompanionBootstrapSettingsDto {
        userPreferencesRepository.saveWebCompanionPrefsJson(json.encodeToString(prefs))
        val userPrefs = userPreferencesRepository.userPreferences.first()
        return CompanionBootstrapSettingsDto(
            phoneTheme = mapPhoneTheme(userPrefs),
            webPreferences = prefs,
        )
    }

    override fun observePhoneTheme(): Flow<PhoneThemeStateDto> {
        return userPreferencesRepository.userPreferences
            .map { mapPhoneTheme(it) }
            .distinctUntilChanged()
    }

    private fun mapPhoneTheme(prefs: UserPreferences): PhoneThemeStateDto {
        val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val isDark = prefs.isDarkThemeEnabled ?: systemDark
        val isPine = prefs.themeStyle == ThemeStyle.DEFAULT && prefs.accentColor.name.startsWith("PINE_")

        val suggestedThemeId = when {
            isDark && prefs.isAmoledMode -> "amoled-black"
            isDark && isPine -> "rose-pine"
            !isDark && isPine -> "rose-pine-dawn"
            isDark -> "catppuccin-macchiato"
            else -> "catppuccin-latte"
        }

        val accentHex = if (prefs.themeStyle == ThemeStyle.DYNAMIC && prefs.dynamicSeedColor != -1) {
            String.format(Locale.US, "#%06X", prefs.dynamicSeedColor and 0xFFFFFF)
        } else {
            accentColorToHex(prefs.accentColor, isDark)
        }

        return PhoneThemeStateDto(
            isDark = isDark,
            isAmoled = isDark && prefs.isAmoledMode,
            themeStyle = prefs.themeStyle.name,
            accentName = prefs.accentColor.name,
            accentHex = accentHex,
            suggestedWebThemeId = suggestedThemeId,
        )
    }

    private fun accentColorToHex(accent: AccentColor, isDark: Boolean): String = when (accent) {
        AccentColor.ROSEWATER -> if (isDark) "#F4DBD6" else "#DC8A78"
        AccentColor.FLAMINGO -> if (isDark) "#F0C6C6" else "#DD7878"
        AccentColor.PINK -> if (isDark) "#F5BDE6" else "#EA76CB"
        AccentColor.MAUVE, AccentColor.LAVENDER -> if (isDark) "#B79EFF" else "#5E43D6"
        AccentColor.RED -> if (isDark) "#FF7A7A" else "#D20F39"
        AccentColor.PEACH -> if (isDark) "#F5A97F" else "#FE640B"
        AccentColor.YELLOW -> if (isDark) "#FBBF24" else "#B45309"
        AccentColor.GREEN -> if (isDark) "#34D399" else "#15803D"
        AccentColor.TEAL -> if (isDark) "#2DD4BF" else "#0F766E"
        AccentColor.SAPPHIRE, AccentColor.BLUE -> if (isDark) "#7DC4E4" else "#1E66F5"
        AccentColor.PINE_IRIS, AccentColor.PINE_ROSE -> if (isDark) "#C4A7E7" else "#785CA0"
        AccentColor.PINE_FOAM -> if (isDark) "#9CCFD8" else "#286983"
        AccentColor.PINE_PINE -> if (isDark) "#569F9F" else "#286983"
        AccentColor.PINE_LOVE -> if (isDark) "#EB6F92" else "#B44365"
        AccentColor.PINE_GOLD -> if (isDark) "#F6C177" else "#B36B12"
        else -> if (isDark) "#B79EFF" else "#5E43D6"
    }

    private fun AccountBalanceEntity.toDto() = CompanionAccountDto(
        id = id,
        bankName = bankName,
        accountLast4 = accountLast4,
        accountName = accountName,
        balance = balance.toMoneyString(),
        currency = currency,
        isCreditCard = isCreditCard,
        isWallet = isWallet,
        creditLimit = creditLimit?.toMoneyString(),
        iconName = iconName.takeIf { it.isNotBlank() },
        updatedAtIso = updatedAt.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
    )

    private fun CardEntity.toDto() = CompanionCardDto(
        id = id,
        bankName = bankName,
        cardLast4 = cardLast4,
        cardType = cardType.name,
        accountLast4 = accountLast4,
        nickname = nickname,
        currency = currency,
        isActive = isActive,
        lastBalance = lastBalance?.toMoneyString(),
        updatedAtIso = updatedAt.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
    )

    private fun TransactionEntity.toDto() = CompanionTransactionDto(
        id = id,
        uuid = uuid,
        amount = amount.toMoneyString(),
        merchantName = merchantName,
        category = category,
        subcategory = subcategory,
        transactionType = transactionType.name,
        dateTimeIso = dateTime.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
        description = description,
        currency = currency,
        accountId = accountId ?: fromAccountId,
        fromAccount = fromAccount,
        toAccount = toAccount,
        balanceAfter = balanceAfter?.toMoneyString(),
        updatedAtIso = updatedAt.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
    )

    private fun BudgetWithSpending.toDto() = CompanionBudgetDto(
        id = budget.id,
        name = budget.name,
        amount = budget.amount.toMoneyString(),
        spent = currentSpending.toMoneyString(),
        remaining = remaining.toMoneyString(),
        percentUsed = percentUsed,
        isOverBudget = isOverBudget,
        currency = budget.currency,
        year = budget.year,
        month = budget.month,
        periodType = budget.periodType.name,
        color = budget.color,
        daysRemaining = daysRemaining,
        updatedAtIso = budget.updatedAt.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
    )

    private fun SubscriptionEntity.toDto() = CompanionSubscriptionDto(
        id = id,
        merchantName = merchantName,
        amount = amount.toMoneyString(),
        currency = currency,
        nextPaymentDateIso = nextPaymentDate?.toString(),
        state = state.name,
        bankName = bankName,
        category = category,
        billingCycle = billingCycle,
        updatedAtIso = updatedAt.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
    )

    private fun BigDecimal.toMoneyString(): String = setScale(2, RoundingMode.HALF_UP).toPlainString()

    private fun parseDecimal(raw: String, fieldName: String): BigDecimal {
        val cleaned = raw.trim().replace(",", "")
        return runCatching { BigDecimal(cleaned) }.getOrElse {
            throw IllegalArgumentException("Enter a valid numeric $fieldName.")
        }
    }

    private fun parseDateTime(raw: String): LocalDateTime {
        return runCatching { LocalDateTime.parse(raw) }.getOrElse {
            runCatching { LocalDate.parse(raw).atStartOfDay() }.getOrElse {
                throw IllegalArgumentException("Invalid date/time format.")
            }
        }
    }

    private fun parseLocalDate(raw: String): LocalDate {
        return runCatching { LocalDate.parse(raw) }.getOrElse {
            throw IllegalArgumentException("Invalid date format (expected YYYY-MM-DD).")
        }
    }
}
