package com.reddy.vittify.bughunt

import android.content.Context
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.reddy.vittify.data.cloud.engine.CloudSyncEngine
import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.data.database.VittifyDatabase
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.BudgetEntity
import com.reddy.vittify.data.database.entity.BudgetPeriod
import com.reddy.vittify.data.database.entity.BudgetTrackType
import com.reddy.vittify.data.database.entity.BudgetType
import com.reddy.vittify.data.database.entity.ExchangeRateEntity
import com.reddy.vittify.data.database.entity.SubscriptionEntity
import com.reddy.vittify.data.database.entity.SubscriptionState
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionItemEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.manager.InAppReviewManager
import com.reddy.vittify.data.manager.InAppUpdateManager
import com.reddy.vittify.data.nlp.NlpTransactionParser
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.BudgetRepository
import com.reddy.vittify.data.repository.CardRepository
import com.reddy.vittify.data.repository.CategoryRepository
import com.reddy.vittify.data.repository.CurrencyRepository
import com.reddy.vittify.data.repository.SubcategoryRepository
import com.reddy.vittify.data.repository.SubscriptionRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.repository.UnrecognizedSmsRepository
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.domain.model.BalanceCalculator
import com.reddy.vittify.domain.service.TransactionBalanceService
import com.reddy.vittify.domain.usecase.AddTransactionUseCase
import com.reddy.vittify.presentation.common.TimePeriod
import com.reddy.vittify.presentation.common.TransactionTypeFilter
import com.reddy.vittify.presentation.ui.features.accounts.AccountDetailViewModel
import com.reddy.vittify.presentation.ui.features.accounts.DateRange
import com.reddy.vittify.presentation.ui.features.accounts.ManageAccountsViewModel
import com.reddy.vittify.presentation.ui.features.analytics.AnalyticsViewModel
import com.reddy.vittify.presentation.ui.features.budgets.BudgetViewModel
import com.reddy.vittify.presentation.ui.features.home.HomeViewModel
import com.reddy.vittify.presentation.ui.features.subscriptions.SubscriptionsViewModel
import com.reddy.vittify.presentation.ui.features.transactions.TransactionsViewModel
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Brand-new instrumented bug-hunting suite covering previously untested transaction balance
 * mutations, multi-currency conversion failures, analytics aggregations, budget math,
 * and Home/AccountDetail chart calculations.
 *
 * Each test asserts the mathematically correct invariant and records proof when violated.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class NewBalanceAndAnalyticsMathBugHuntTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject lateinit var database: VittifyDatabase
    @Inject lateinit var transactionRepository: TransactionRepository
    @Inject lateinit var accountBalanceRepository: AccountBalanceRepository
    @Inject lateinit var budgetRepository: BudgetRepository
    @Inject lateinit var subscriptionRepository: SubscriptionRepository
    @Inject lateinit var addTransactionUseCase: AddTransactionUseCase
    @Inject lateinit var transactionBalanceService: TransactionBalanceService
    @Inject lateinit var currencyConversionService: CurrencyConversionService
    @Inject lateinit var currencyRepository: CurrencyRepository
    @Inject lateinit var userPreferencesRepository: UserPreferencesRepository
    @Inject lateinit var p2pPreferences: P2pSyncPreferencesRepository
    @Inject lateinit var cardRepository: CardRepository
    @Inject lateinit var categoryRepository: CategoryRepository
    @Inject lateinit var subcategoryRepository: SubcategoryRepository
    @Inject lateinit var nlpTransactionParser: NlpTransactionParser
    @Inject lateinit var inAppUpdateManager: InAppUpdateManager
    @Inject lateinit var inAppReviewManager: InAppReviewManager
    @Inject lateinit var unrecognizedSmsRepository: UnrecognizedSmsRepository
    @Inject lateinit var cloudSyncEngine: CloudSyncEngine
    @Inject lateinit var tagRepository: com.reddy.vittify.data.repository.TagRepository
    @Inject lateinit var personLedgerRepository: com.reddy.vittify.data.repository.PersonLedgerRepository

    private lateinit var context: Context

    @Before
    fun setUp() = runBlocking {
        hiltRule.inject()
        context = InstrumentationRegistry.getInstrumentation().targetContext
        BugHuntTestHarness.grantRuntimePermissions()
        userPreferencesRepository.setAppLockEnabled(false)
        userPreferencesRepository.updateHasShownScanTutorial(true)
        userPreferencesRepository.updateHasSkippedSmsPermission(true)
        userPreferencesRepository.updateBaseCurrency("INR")
        clearTransactionalTables()
    }

    private suspend fun clearTransactionalTables() {
        database.transactionItemDao().deleteAllItems()
        database.transactionDao().deleteAllTransactions()
        database.accountBalanceDao().deleteAllBalances()
        database.budgetDao().deleteAllBudgets()
        database.subscriptionDao().deleteAllSubscriptions()
        database.ruleApplicationDao().deleteAllApplications()
        database.ruleDao().deleteAllRules()
        database.exchangeRateDao().deleteAllRates()
        database.cardDao().deleteAllCards()
    }

    private suspend fun seedRate(from: String, to: String, rate: String) {
        val now = LocalDateTime.now()
        val expires = now.plusDays(30)
        database.exchangeRateDao().upsertCustomRate(
            ExchangeRateEntity(
                fromCurrency = from,
                toCurrency = to,
                rate = BigDecimal(rate),
                provider = "custom",
                updatedAt = now,
                updatedAtUnix = now.toEpochSecond(ZoneOffset.UTC),
                expiresAt = expires,
                expiresAtUnix = expires.toEpochSecond(ZoneOffset.UTC),
                isCustom = true
            )
        )
    }

    private fun recordProof(bugId: String, details: String) {
        Log.e("VittifyBugHuntReport", "[$bugId] $details")
        BugHuntTestHarness.writeReportFile("new_proof_${bugId}.txt", "[$bugId]\n$details\n", context)
    }

    private suspend fun waitUntil(timeoutMs: Long = 6000L, predicate: suspend () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (predicate()) return
            delay(60)
        }
    }

    private fun newAnalyticsVm(): AnalyticsViewModel = AnalyticsViewModel(
        transactionRepository = transactionRepository,
        categoryRepository = categoryRepository,
        subcategoryRepository = subcategoryRepository,
        accountBalanceRepository = accountBalanceRepository,
        currencyRepository = currencyRepository,
        currencyConversionService = currencyConversionService,
        p2pPreferences = p2pPreferences,
        tagRepository = tagRepository,
        personLedgerRepository = personLedgerRepository,
        savedStateHandle = SavedStateHandle(),
        context = context
    )

    private fun newHomeVm(): HomeViewModel = HomeViewModel(
        transactionRepository = transactionRepository,
        subscriptionRepository = subscriptionRepository,
        accountBalanceRepository = accountBalanceRepository,
        nlpTransactionParser = nlpTransactionParser,
        currencyConversionService = currencyConversionService,
        currencyRepository = currencyRepository,
        inAppUpdateManager = inAppUpdateManager,
        inAppReviewManager = inAppReviewManager,
        userPreferencesRepository = userPreferencesRepository,
        unrecognizedSmsRepository = unrecognizedSmsRepository,
        categoryRepository = categoryRepository,
        subcategoryRepository = subcategoryRepository,
        budgetRepository = budgetRepository,
        cloudSyncEngine = cloudSyncEngine,
        p2pPreferences = p2pPreferences,
        personLedgerRepository = personLedgerRepository,
        context = context
    )

    /**
     * NEW-BUG-01: Self-transfer via TransactionBalanceService.applyTransfer deducts money
     * from source and skips crediting destination when fromAcc.id == toAcc.id, permanently
     * corrupting the account balance by -amount and disagreeing with BalanceCalculator audit.
     */
    @Test
    fun newBug01_selfTransfer_deductsBalanceInsteadOfZeroNetEffect() = runBlocking {
        val accId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(
                bankName = "HDFC",
                accountLast4 = "1111",
                balance = BigDecimal("10000.00"),
                currency = "INR",
                timestamp = LocalDateTime.now().minusDays(2)
            )
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("2500.00"),
            merchant = "Self Transfer",
            category = "Self Transfer",
            type = TransactionType.TRANSFER,
            date = LocalDateTime.now(),
            bankName = "HDFC",
            accountLast4 = "1111",
            currency = "INR",
            sourceAccountId = accId,
            targetAccountBankName = "HDFC",
            targetAccountLast4 = "1111",
            createSubscription = false
        )

        val actualBalance = accountBalanceRepository.getAccountById(accId)!!.balance
        val acc = accountBalanceRepository.getAccountById(accId)!!
        val txns = transactionRepository.getTransactionsForAccount(acc.id, acc.bankName, acc.accountLast4)
        val audit = BalanceCalculator.computeAccountAudit(acc, txns)

        val details = "Account balance after 2500 self-transfer: actual=$actualBalance, " +
            "expected=${audit.expectedBalance}, discrepancy=${audit.discrepancy}, isHealthy=${audit.isHealthy}"
        if (actualBalance.compareTo(BigDecimal("10000.00")) != 0) {
            recordProof("NEW-BUG-01_self_transfer_balance_loss", details)
            fail("BUG FOUND: $details")
        }
    }

    /**
     * NEW-BUG-02: AnalyticsViewModel counts split LINE ITEMS as separate transactions,
     * inflating transactionCount, Top Merchants count, and shrinking Average Transaction Amount.
     */
    @Test
    fun newBug02_analytics_splitItemsInflateCountAndShrinkAverage() = runBlocking {
        val accId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "ICICI", accountLast4 = "2222", balance = BigDecimal("5000.00"), currency = "INR")
        )
        val txId = addTransactionUseCase.execute(
            amount = BigDecimal("1000.00"),
            merchant = "BigBasket",
            category = "Split",
            type = TransactionType.EXPENSE,
            date = LocalDateTime.now().withHour(10).withMinute(0),
            bankName = "ICICI",
            accountLast4 = "2222",
            currency = "INR",
            sourceAccountId = accId,
            createSubscription = false
        )
        transactionRepository.insertTransactionItems(
            listOf(
                TransactionItemEntity(transactionId = txId, name = "Milk", amount = BigDecimal("250.00"), category = "Groceries"),
                TransactionItemEntity(transactionId = txId, name = "Bread", amount = BigDecimal("250.00"), category = "Groceries"),
                TransactionItemEntity(transactionId = txId, name = "Soap", amount = BigDecimal("250.00"), category = "Personal Care"),
                TransactionItemEntity(transactionId = txId, name = "Pen", amount = BigDecimal("250.00"), category = "Shopping")
            )
        )

        val vm = newAnalyticsVm()
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.totalSpending > BigDecimal.ZERO }
        val state = vm.uiState.value
        val merchantSubtitle = state.topMerchants.firstOrNull()?.rowModel?.subtitle

        val details = "1 transaction of 1000 split into 4 items of 250:\n" +
            "  totalSpending=${state.totalSpending}\n" +
            "  transactionCount=${state.transactionCount} (expected 4 line items per user preference)\n" +
            "  averageAmount=${state.averageAmount} (expected 250.00)\n" +
            "  topMerchantSubtitle='$merchantSubtitle'"
        if (state.transactionCount != 4 || state.averageAmount.compareTo(BigDecimal("250.00")) != 0) {
            recordProof("NEW-BUG-02_analytics_split_average_count", details)
            fail("REGRESSION: $details")
        }
    }

    /**
     * NEW-BUG-03: AnalyticsViewModel includes future-dated transactions within THIS_MONTH in
     * totalSpending/categoryBreakdown, but truncates chart & heatmap to today (effectiveEndDate),
     * so sum(chartBars) != totalSpending.
     */
    @Test
    fun newBug03_analytics_futureDatedTxnIncludedInTotalButExcludedFromChart() = runBlocking {
        val today = LocalDate.now()
        val futureDay = if (today.dayOfMonth < today.lengthOfMonth()) today.plusDays(1) else today
        if (futureDay == today) return@runBlocking // skip only on last day of month

        val accId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "SBI", accountLast4 = "3333", balance = BigDecimal("20000.00"), currency = "INR")
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("1000.00"),
            merchant = "Coffee",
            category = "Food",
            type = TransactionType.EXPENSE,
            date = today.atTime(10, 0),
            bankName = "SBI",
            accountLast4 = "3333",
            sourceAccountId = accId,
            createSubscription = false
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("4000.00"),
            merchant = "Scheduled Rent",
            category = "Housing",
            type = TransactionType.EXPENSE,
            date = futureDay.atTime(10, 0),
            bankName = "SBI",
            accountLast4 = "3333",
            sourceAccountId = accId,
            createSubscription = false
        )

        val vm = newAnalyticsVm()
        vm.setCustomDateRange(today, futureDay)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.totalSpending > BigDecimal.ZERO }
        val state = vm.uiState.value
        val chartSum = state.chartBars.fold(BigDecimal.ZERO) { acc, bar -> acc + bar.value }

        val details = "CUSTOM range($today..$futureDay): totalSpending=${state.totalSpending}, sum(chartBars)=$chartSum, " +
            "diff=${state.totalSpending - chartSum}, heatmapTotalCount=${state.heatmapCounts.values.sum()}"
        if (chartSum.compareTo(state.totalSpending) != 0) {
            recordProof("NEW-BUG-03_analytics_chart_total_mismatch", details)
            fail("BUG FOUND: $details")
        }
    }

    /**
     * NEW-BUG-04: AnalyticsViewModel sums INCOME + EXPENSE + TRANSFER + CREDIT + INVESTMENT
     * as one unsigned positive total when TransactionTypeFilter.ALL is active.
     */
    @Test
    fun newBug04_analytics_allFilterSumsInflowsOutflowsAndTransfers() = runBlocking {
        val a1 = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "HDFC", accountLast4 = "4001", balance = BigDecimal("50000.00"), currency = "INR")
        )
        val a2 = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "ICICI", accountLast4 = "4002", balance = BigDecimal("10000.00"), currency = "INR")
        )
        val now = LocalDateTime.now().withHour(11).withMinute(0)
        addTransactionUseCase.execute(
            amount = BigDecimal("50000.00"), merchant = "Salary", category = "Salary",
            type = TransactionType.INCOME, date = now, bankName = "HDFC", accountLast4 = "4001",
            sourceAccountId = a1, createSubscription = false
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("5000.00"), merchant = "Groceries", category = "Food",
            type = TransactionType.EXPENSE, date = now, bankName = "HDFC", accountLast4 = "4001",
            sourceAccountId = a1, createSubscription = false
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("10000.00"), merchant = "Self Transfer", category = "Self Transfer",
            type = TransactionType.TRANSFER, date = now, bankName = "HDFC", accountLast4 = "4001",
            sourceAccountId = a1, targetAccountBankName = "ICICI", targetAccountLast4 = "4002",
            createSubscription = false
        )

        val vm = newAnalyticsVm()
        waitUntil { !vm.uiState.value.isLoading }
        vm.toggleTransactionTypeFilter(TransactionTypeFilter.ALL)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.isNetCashflowMode }
        val state = vm.uiState.value

        val details = "With ALL filter: Salary(+50000) + Grocery(-5000) + Transfer(10000) " +
            "produced totalSpending=${state.totalSpending} (expected net 45000.00, transfer excluded)"
        if (state.totalSpending.compareTo(BigDecimal("45000.00")) != 0) {
            recordProof("NEW-BUG-04_analytics_all_filter_unsigned_sum", details)
            fail("BUG FOUND: $details")
        }
    }

    /**
     * NEW-BUG-05: BudgetViewModel.selectBudget converts budget.amount, currentSpending,
     * and categorySpending to base currency, but leaves categoryLimits[i].limit.limitAmount
     * unconverted in the original budget currency!
     */
    @Test
    fun newBug05_budgetDetail_categoryLimitNotConvertedToBaseCurrency() = runBlocking {
        seedRate("USD", "INR", "85.00")
        val now = LocalDateTime.now()
        val budgetId = budgetRepository.insertBudget(
            BudgetEntity(
                name = "USD Travel Budget",
                amount = BigDecimal("100.00"),
                year = now.year,
                month = now.monthValue,
                currency = "USD",
                startDate = now.withDayOfMonth(1).withHour(0).withMinute(0),
                endDate = now.withDayOfMonth(now.toLocalDate().lengthOfMonth()).withHour(23).withMinute(59),
                periodType = BudgetPeriod.MONTHLY,
                budgetType = BudgetType.EXPENSE
            )
        )
        budgetRepository.addCategoryLimit(budgetId, "Food", BigDecimal("50.00"))
        addTransactionUseCase.execute(
            amount = BigDecimal("40.00"),
            merchant = "Cafe NYC",
            category = "Food",
            type = TransactionType.EXPENSE,
            date = now,
            currency = "USD",
            createSubscription = false
        )

        val vm = BudgetViewModel(
            budgetRepository = budgetRepository,
            transactionRepository = transactionRepository,
            accountBalanceDao = database.accountBalanceDao(),
            currencyRepository = currencyRepository,
            currencyConversionService = currencyConversionService,
            p2pPreferences = p2pPreferences,
            tagRepository = tagRepository
        )
        vm.selectBudget(budgetId)
        waitUntil { vm.uiState.value.selectedBudget != null && vm.uiState.value.categoryLimitsWithSpending.isNotEmpty() }

        val b = vm.uiState.value.selectedBudget!!
        val foodLimit = vm.uiState.value.categoryLimitsWithSpending.first()
        val details = "Budget currency=${b.budget.currency}, budget.amount=${b.budget.amount} (expected 8500 INR), " +
            "currentSpending=${b.currentSpending} (expected 3400 INR), " +
            "Food limitAmount=${foodLimit.limit.limitAmount} (expected 4250 INR!), " +
            "Food currentSpending=${foodLimit.currentSpending}, isOverLimit=${foodLimit.isOverLimit}"
        if (foodLimit.limit.limitAmount.compareTo(BigDecimal("4250.00")) != 0) {
            recordProof("NEW-BUG-05_budget_category_limit_currency_mismatch", details)
            fail("BUG FOUND: $details")
        }
    }

    /**
     * NEW-BUG-06: BudgetPeriod.DAILY sets endDate = startDate (exact millisecond),
     * excluding every transaction added during the day from the daily budget.
     */
    @Test
    fun newBug06_dailyBudget_exactTimestampExcludesSameDayTransactions() = runBlocking {
        val now = LocalDateTime.now().withHour(9).withMinute(0).withSecond(0).withNano(0)
        val vm = BudgetViewModel(
            budgetRepository = budgetRepository,
            transactionRepository = transactionRepository,
            accountBalanceDao = database.accountBalanceDao(),
            currencyRepository = currencyRepository,
            currencyConversionService = currencyConversionService,
            p2pPreferences = p2pPreferences,
            tagRepository = tagRepository
        )
        vm.initNewBudget()
        waitUntil { vm.editBudgetState.value.currency.isNotBlank() }
        vm.updateBudgetName("Daily Coffee")
        vm.updateBudgetAmount(BigDecimal("500"))
        vm.updateStartDate(now)
        vm.updatePeriodType(BudgetPeriod.DAILY)
        var saved = false
        vm.saveBudget(onSuccess = { saved = true }, onError = { fail(it) })
        waitUntil { saved }

        // Add an expense 3 hours later on the exact same day
        addTransactionUseCase.execute(
            amount = BigDecimal("200.00"),
            merchant = "Starbucks",
            category = "Food",
            type = TransactionType.EXPENSE,
            date = now.plusHours(3),
            currency = "INR",
            createSubscription = false
        )

        val budgets = budgetRepository.getAllBudgetsWithSpending().first()
        val daily = budgets.first { it.budget.name == "Daily Coffee" }
        val details = "Daily budget startDate=${daily.budget.startDate}, endDate=${daily.budget.endDate}, " +
            "expenseAt=${now.plusHours(3)}, currentSpending=${daily.currentSpending} (expected 200.00)"
        if (daily.currentSpending.compareTo(BigDecimal("200.00")) != 0) {
            recordProof("NEW-BUG-06_daily_budget_zero_window", details)
            fail("BUG FOUND: $details")
        }
    }

    /**
     * NEW-BUG-07: BudgetRepository counts regular savings-account CREDIT transactions
     * (refunds/cashback/salary credits) as EXPENSE budget spending!
     */
    @Test
    fun newBug07_budget_countsRegularAccountCreditAsSpending() = runBlocking {
        val accId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(
                bankName = "Axis",
                accountLast4 = "7777",
                balance = BigDecimal("10000.00"),
                isCreditCard = false,
                currency = "INR"
            )
        )
        val now = LocalDateTime.now()
        val budgetId = budgetRepository.insertBudget(
            BudgetEntity(
                name = "Monthly Expenses",
                amount = BigDecimal("20000.00"),
                year = now.year,
                month = now.monthValue,
                currency = "INR",
                startDate = now.withDayOfMonth(1).withHour(0).withMinute(0),
                endDate = now.withDayOfMonth(now.toLocalDate().lengthOfMonth()).withHour(23).withMinute(59),
                periodType = BudgetPeriod.MONTHLY,
                budgetType = BudgetType.EXPENSE
            )
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("1000.00"), merchant = "Dinner", category = "Food",
            type = TransactionType.EXPENSE, date = now, bankName = "Axis", accountLast4 = "7777",
            sourceAccountId = accId, currency = "INR", createSubscription = false
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("5000.00"), merchant = "Amazon Refund", category = "Shopping",
            type = TransactionType.CREDIT, date = now, bankName = "Axis", accountLast4 = "7777",
            sourceAccountId = accId, currency = "INR", createSubscription = false
        )

        val budget = budgetRepository.getBudgetById(budgetId)!!
        val result = budgetRepository.getBudgetWithSpending(budget)
        val details = "Regular savings account has EXPENSE=1000 and CREDIT(refund)=5000. " +
            "Budget currentSpending=${result.currentSpending} (expected 1000, not 6000!)"
        if (result.currentSpending.compareTo(BigDecimal("1000.00")) != 0) {
            recordProof("NEW-BUG-07_budget_credit_counted_as_expense", details)
            fail("BUG FOUND: $details")
        }
    }

    /**
     * NEW-BUG-08: TransactionRepository.handleAccountDeletion converts a cross-currency
     * transfer FROM deleted USD account TO surviving INR account into INCOME with amount=targetAmount
     * (8500) while KEEPING the old source currency ("USD") -> becomes $8,500 USD (₹7,22,500)!
     */
    @Test
    fun newBug08_handleAccountDeletion_corruptsCurrencyOnCrossCurrencyTransfer() = runBlocking {
        seedRate("USD", "INR", "85.00")
        val usdAccId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "Wise", accountLast4 = "8001", balance = BigDecimal("1000.00"), currency = "USD")
        )
        val inrAccId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "HDFC", accountLast4 = "8002", balance = BigDecimal("5000.00"), currency = "INR")
        )
        val txId = addTransactionUseCase.execute(
            amount = BigDecimal("100.00"),
            merchant = "Remittance",
            category = "Self Transfer",
            type = TransactionType.TRANSFER,
            date = LocalDateTime.now(),
            bankName = "Wise",
            accountLast4 = "8001",
            currency = "USD",
            sourceAccountId = usdAccId,
            targetAccountBankName = "HDFC",
            targetAccountLast4 = "8002",
            targetAmount = BigDecimal("8500.00"),
            createSubscription = false
        )

        transactionRepository.handleAccountDeletion("Wise", "8001", listOf(usdAccId))
        val converted = transactionRepository.getTransactionById(txId)!!
        val details = "After deleting USD source account, transfer(100 USD -> 8500 INR) became: " +
            "type=${converted.transactionType}, amount=${converted.amount}, currency=${converted.currency} " +
            "(expected 8500 INR, NOT 8500 USD!)"
        if (!converted.currency.equals("INR", ignoreCase = true)) {
            recordProof("NEW-BUG-08_delete_account_currency_corruption", details)
            fail("BUG FOUND: $details")
        }
    }

    /**
     * NEW-BUG-09: HomeViewModel.calculateMonthlyChange() computes negative percent for a positive
     * improvement when lastMonthTotal < 0 (e.g., -10000 -> -5000 gives -50% instead of +50%)!
     */
    @Test
    fun newBug09_homeMonthlyChangePercent_wrongSignWhenLastMonthNegative() = runBlocking {
        val accId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "Kotak", accountLast4 = "9001", balance = BigDecimal("50000.00"), currency = "INR")
        )
        val today = LocalDate.now()
        val lastMonthDay = today.minusMonths(1).withDayOfMonth(1)
        val thisMonthDay = today.withDayOfMonth(1)

        addTransactionUseCase.execute(
            amount = BigDecimal("10000.00"), merchant = "Rent Last", category = "Housing",
            type = TransactionType.EXPENSE, date = lastMonthDay.atTime(10, 0),
            bankName = "Kotak", accountLast4 = "9001", sourceAccountId = accId, currency = "INR",
            createSubscription = false
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("5000.00"), merchant = "Rent Now", category = "Housing",
            type = TransactionType.EXPENSE, date = thisMonthDay.atTime(10, 0),
            bankName = "Kotak", accountLast4 = "9001", sourceAccountId = accId, currency = "INR",
            createSubscription = false
        )

        val vm = newHomeVm()
        waitUntil { vm.uiState.value.lastMonthTotal.compareTo(BigDecimal("-10000.00")) == 0 && vm.uiState.value.currentMonthTotal.compareTo(BigDecimal("-5000.00")) == 0 }
        val state = vm.uiState.value
        val details = "lastMonthTotal=${state.lastMonthTotal}, currentMonthTotal=${state.currentMonthTotal}, " +
            "monthlyChange=${state.monthlyChange}, monthlyChangePercent=${state.monthlyChangePercent}% " +
            "(expected +50%, got ${state.monthlyChangePercent}%!)"
        if (state.monthlyChange > BigDecimal.ZERO && state.monthlyChangePercent < 0) {
            recordProof("NEW-BUG-09_home_monthly_change_wrong_sign", details)
            fail("BUG FOUND: $details")
        }
    }

    /**
     * NEW-BUG-10: ManageAccountsViewModel.mergeAccounts sums raw balances across currencies
     * (100 USD + 10000 INR = 10100 INR) and treats Credit Card debt as positive cash!
     */
    @Test
    fun newBug10_mergeAccounts_crossCurrencyAndCreditCardDebtCorruptBalance() = runBlocking {
        seedRate("USD", "INR", "85.00")
        val targetInr = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "HDFC", accountLast4 = "1001", balance = BigDecimal("10000.00"), currency = "INR", isCreditCard = false)
        )
        val srcUsd = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "Wise", accountLast4 = "1002", balance = BigDecimal("100.00"), currency = "USD", isCreditCard = false)
        )
        val srcCc = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "ICICI", accountLast4 = "1003", balance = BigDecimal("5000.00"), currency = "INR", isCreditCard = true)
        )
        val targetEntity = accountBalanceRepository.getAccountById(targetInr)!!
        val srcUsdEntity = accountBalanceRepository.getAccountById(srcUsd)!!
        val srcCcEntity = accountBalanceRepository.getAccountById(srcCc)!!

        val vm = ManageAccountsViewModel(
            context = context,
            accountBalanceRepository = accountBalanceRepository,
            cardRepository = cardRepository,
            transactionRepository = transactionRepository,
            userPreferencesRepository = userPreferencesRepository,
            addTransactionUseCase = addTransactionUseCase,
            p2pPreferences = p2pPreferences,
            currencyConversionService = currencyConversionService
        )
        vm.mergeAccounts(targetEntity, listOf(srcUsdEntity, srcCcEntity), newBalance = null)
        waitUntil { vm.uiState.value.successMessage != null || vm.uiState.value.errorMessage != null }

        val merged = accountBalanceRepository.getAccountById(targetInr)!!
        // Expected: 10000 INR + (100 USD * 85 = 8500 INR) - 5000 INR CC debt = 13500 INR
        val expected = BigDecimal("13500.00")
        val details = "Merged 10000 INR + 100 USD (8500 INR) + 5000 INR CC debt: " +
            "actual=${merged.balance} INR, expected=$expected INR"
        if (merged.balance.compareTo(expected) != 0) {
            recordProof("NEW-BUG-10_merge_accounts_cross_currency_cc_debt", details)
            fail("BUG FOUND: $details")
        }
    }

    /**
     * NEW-BUG-11: TransactionRepository.getTransactionsBetweenDates(LocalDate, LocalDate) uses
     * endDate.atTime(23, 59, 59) instead of 23:59:59.999999999, dropping sub-second last-day txns.
     */
    @Test
    fun newBug11_getTransactionsBetweenDates_dropsLastSecondNanos() = runBlocking {
        val today = LocalDate.now()
        val txId = transactionRepository.insertTransaction(
            TransactionEntity(
                amount = BigDecimal("777.00"),
                merchantName = "Midnight Shop",
                category = "Shopping",
                transactionType = TransactionType.EXPENSE,
                dateTime = today.atTime(23, 59, 59, 500_000_000),
                currency = "INR",
                uuid = UUID.randomUUID().toString()
            )
        )
        val fetched = transactionRepository.getTransactionsBetweenDates(today, today).first()
        val found = fetched.any { it.id == txId }
        val details = "Transaction at ${today.atTime(23, 59, 59, 500_000_000)} found in getTransactionsBetweenDates($today, $today)? $found"
        if (!found) {
            recordProof("NEW-BUG-11_date_range_drops_last_second_nanos", details)
            fail("BUG FOUND: $details")
        }
    }

    /**
     * NEW-BUG-12: AccountDetailViewModel.observeBalanceChartData omits convertedAmounts when
     * walking backward over foreign-currency transactions on an account, so a $100 USD charge
     * on an INR account is plotted as ₹100 instead of ₹8,500.
     */
    @Test
    fun newBug12_accountDetailBalanceChart_ignoresForeignCurrencyConversion() = runBlocking {
        seedRate("USD", "INR", "85.00")
        val accId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(
                bankName = "Axis",
                accountLast4 = "1212",
                balance = BigDecimal("10000.00"),
                currency = "INR",
                timestamp = LocalDateTime.now().minusDays(5)
            )
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("100.00"),
            merchant = "OpenAI",
            category = "Software",
            type = TransactionType.EXPENSE,
            date = LocalDateTime.now().minusDays(1),
            bankName = "Axis",
            accountLast4 = "1212",
            sourceAccountId = accId,
            currency = "USD",
            createSubscription = false
        )

        val vm = AccountDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("bankName" to "Axis", "accountLast4" to "1212")),
            transactionRepository = transactionRepository,
            accountBalanceRepository = accountBalanceRepository,
            categoryRepository = categoryRepository,
            subcategoryRepository = subcategoryRepository,
            currencyRepository = currencyRepository,
            currencyConversionService = currencyConversionService
        )
        vm.selectDateRange(DateRange.LAST_7_DAYS)
        waitUntil { vm.uiState.value.balanceChartData.size >= 2 }

        val chart = vm.uiState.value.balanceChartData
        val latestPoint = chart.last().value
        val beforeTxnPoint = chart[chart.size - 3].value
        val delta = latestPoint - beforeTxnPoint
        val details = "Current balance after 100 USD (8500 INR) expense is $latestPoint INR. " +
            "Balance before txn in chart=$beforeTxnPoint INR (delta=$delta, expected -8500.00!)"
        if (delta.compareTo(BigDecimal("-8500.00")) != 0) {
            recordProof("NEW-BUG-12_account_detail_chart_missing_fx", details)
            fail("BUG FOUND: $details")
        }
    }

    /**
     * NEW-BUG-13: HomeViewModel.upcomingSubscriptionsTotal adds raw amounts across billing
     * cycles (yearly + monthly) without normalizing to monthly equivalent, while
     * SubscriptionsViewModel normalizes yearly / 12.
     */
    @Test
    fun newBug13_homeVsSubscriptions_inconsistentRecurringTotal() = runBlocking {
        subscriptionRepository.insertSubscription(
            SubscriptionEntity(
                merchantName = "Netflix",
                amount = BigDecimal("500.00"),
                billingCycle = "Monthly",
                nextPaymentDate = LocalDate.now().plusDays(5),
                state = SubscriptionState.ACTIVE,
                currency = "INR"
            )
        )
        subscriptionRepository.insertSubscription(
            SubscriptionEntity(
                merchantName = "Amazon Prime",
                amount = BigDecimal("12000.00"),
                billingCycle = "Annual",
                nextPaymentDate = LocalDate.now().plusDays(10),
                state = SubscriptionState.ACTIVE,
                currency = "INR"
            )
        )

        val homeVm = newHomeVm()
        val subsVm = SubscriptionsViewModel(
            subscriptionRepository = subscriptionRepository,
            accountBalanceRepository = accountBalanceRepository,
            categoryRepository = categoryRepository,
            subcategoryRepository = subcategoryRepository,
            currencyConversionService = currencyConversionService,
            currencyRepository = currencyRepository,
            p2pPreferences = p2pPreferences,
            context = context
        )
        waitUntil { homeVm.uiState.value.upcomingSubscriptions.size == 2 && subsVm.uiState.value.activeSubscriptions.size == 2 }

        val homeTotal = homeVm.uiState.value.upcomingSubscriptionsTotal
        val subsMonthly = subsVm.uiState.value.totalMonthlyAmount
        val details = "Monthly(500) + Annual(12000): Home upcomingSubscriptionsTotal=$homeTotal, " +
            "SubscriptionsViewModel totalMonthlyAmount=$subsMonthly (expected 1500.00/mo)"
        if (homeTotal.compareTo(subsMonthly) != 0) {
            recordProof("NEW-BUG-13_home_subscriptions_total_mismatch", details)
            fail("BUG FOUND: $details")
        }
    }

    /**
     * NEW-BUG-14: TransactionRepository.duplicateTransaction() allows duplicating an
     * INITIAL_BALANCE transaction, which applies the opening balance a second time and
     * doubles the account balance!
     */
    @Test
    fun newBug14_duplicateInitialBalance_doublesAccountBalance() = runBlocking {
        val accId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "SBI", accountLast4 = "1414", balance = BigDecimal("15000.00"), currency = "INR")
        )
        val initialTxn = transactionRepository.getTransactionsForAccount(accId, "SBI", "1414")
            .firstOrNull { it.transactionType == TransactionType.INITIAL_BALANCE }
            ?: run {
                val id = transactionRepository.insertTransaction(
                    TransactionEntity(
                        accountId = accId, fromAccountId = accId, fromAccount = "1414",
                        amount = BigDecimal("15000.00"), merchantName = "Initial Balance",
                        category = "Opening Balance", transactionType = TransactionType.INITIAL_BALANCE,
                        dateTime = LocalDateTime.now().minusDays(1), currency = "INR",
                        uuid = UUID.randomUUID().toString()
                    )
                )
                transactionRepository.getTransactionById(id)!!
            }

        transactionRepository.duplicateTransaction(initialTxn)
        val balanceAfter = accountBalanceRepository.getAccountById(accId)!!.balance
        val details = "After duplicating INITIAL_BALANCE(15000), account balance became $balanceAfter (expected 15000.00)"
        if (balanceAfter.compareTo(BigDecimal("15000.00")) != 0) {
            recordProof("NEW-BUG-14_duplicate_initial_balance_doubles_balance", details)
            fail("BUG FOUND: $details")
        }
    }

    /**
     * NEW-BUG-15: CurrencyConversionService.convertAmount silently returns raw unconverted
     * amount when no exchange rate exists (offline), causing Analytics/Transactions/Subscriptions
     * to add $100 USD as ₹100 INR with zero conversion failure warning.
     */
    @Test
    fun newBug15_offlineMissingFxRate_silentlySumsForeignCurrencyOneToOne() = runBlocking {
        // Deliberately NO exchange rate seeded for XYZ -> INR
        val accId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "HDFC", accountLast4 = "1515", balance = BigDecimal("10000.00"), currency = "INR")
        )
        val now = LocalDateTime.now().withHour(10).withMinute(0)
        addTransactionUseCase.execute(
            amount = BigDecimal("1000.00"), merchant = "Local Store", category = "Food",
            type = TransactionType.EXPENSE, date = now, bankName = "HDFC", accountLast4 = "1515",
            sourceAccountId = accId, currency = "INR", createSubscription = false
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("100.00"), merchant = "Foreign Shop", category = "Shopping",
            type = TransactionType.EXPENSE, date = now, bankName = "HDFC", accountLast4 = "1515",
            sourceAccountId = accId, currency = "XYZ", createSubscription = false
        )
        subscriptionRepository.insertSubscription(
            SubscriptionEntity(
                merchantName = "Foreign Sub", amount = BigDecimal("50.00"), billingCycle = "Monthly",
                nextPaymentDate = LocalDate.now().plusDays(3), state = SubscriptionState.ACTIVE, currency = "XYZ"
            )
        )

        val analyticsVm = newAnalyticsVm()
        val subsVm = SubscriptionsViewModel(
            subscriptionRepository = subscriptionRepository,
            accountBalanceRepository = accountBalanceRepository,
            categoryRepository = categoryRepository,
            subcategoryRepository = subcategoryRepository,
            currencyConversionService = currencyConversionService,
            currencyRepository = currencyRepository,
            p2pPreferences = p2pPreferences,
            context = context
        )
        waitUntil { !analyticsVm.uiState.value.isLoading && subsVm.uiState.value.activeSubscriptions.isNotEmpty() }

        val aState = analyticsVm.uiState.value
        val sState = subsVm.uiState.value
        val details = "No rate exists for XYZ->INR:\n" +
            "  Analytics totalSpending=${aState.totalSpending} ${aState.currency} (1000 INR + 100 XYZ silently summed as 1100 INR!)\n" +
            "  Subscriptions totalMonthlyAmount=${sState.totalMonthlyAmount} ${sState.targetCurrency}, " +
            "conversionFailureCount=${sState.conversionFailureCount} (dead null-check always reports 0!)"
        if (sState.conversionFailureCount == 0 || aState.conversionFailureCount == 0) {
            recordProof("NEW-BUG-15_missing_fx_silent_1to1_sum", details)
            fail("BUG FOUND: $details")
        }
    }

    /**
     * NEW-BUG-16: ManageAccountsViewModel.updateAccountBalance uses scale-sensitive
     * `delta == BigDecimal.ZERO`, inserting a bogus 0.00 Balance Correction transaction
     * when updating e.g. 1000.00 to 1000.
     */
    @Test
    fun newBug16_updateAccountBalance_scaleSensitiveZeroCreatesBogusTxn() = runBlocking {
        accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "HDFC", accountLast4 = "1616", balance = BigDecimal("1000.00"), currency = "INR")
        )
        val beforeCount = transactionRepository.getAllTransactions().first().size

        val vm = ManageAccountsViewModel(
            context = context,
            accountBalanceRepository = accountBalanceRepository,
            cardRepository = cardRepository,
            transactionRepository = transactionRepository,
            userPreferencesRepository = userPreferencesRepository,
            addTransactionUseCase = addTransactionUseCase,
            p2pPreferences = p2pPreferences,
            currencyConversionService = currencyConversionService
        )
        vm.updateAccountBalance("HDFC", "1616", BigDecimal("1000"))
        delay(600)

        val afterTxns = transactionRepository.getAllTransactions().first()
        val bogus = afterTxns.filter { it.merchantName == "Balance Correction" }
        val details = "Before txns=$beforeCount, after updating 1000.00->1000: total=${afterTxns.size}, " +
            "bogus Balance Correction count=${bogus.size}, amounts=${bogus.map { it.amount }}"
        if (bogus.isNotEmpty()) {
            recordProof("NEW-BUG-16_scale_sensitive_zero_balance_correction", details)
            fail("BUG FOUND: $details")
        }
    }

    /**
     * NEW-BUG-17: ManageAccountsViewModel.setAsMainAccount changes the built-in Cash wallet's
     * currency to the new main account's currency WITHOUT converting its balance.
     */
    @Test
    fun newBug17_setAsMainAccount_changesCashWalletCurrencyWithoutConversion() = runBlocking {
        val cashId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "Cash", accountLast4 = "wallet", balance = BigDecimal("5000.00"), isWallet = true, currency = "INR")
        )
        accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "Wise", accountLast4 = "1717", balance = BigDecimal("100.00"), currency = "USD")
        )
        val vm = ManageAccountsViewModel(
            context = context,
            accountBalanceRepository = accountBalanceRepository,
            cardRepository = cardRepository,
            transactionRepository = transactionRepository,
            userPreferencesRepository = userPreferencesRepository,
            addTransactionUseCase = addTransactionUseCase,
            p2pPreferences = p2pPreferences,
            currencyConversionService = currencyConversionService
        )
        waitUntil { vm.uiState.value.accounts.size >= 2 }
        vm.setAsMainAccount("Wise", "1717")
        delay(600)

        val cashAfter = accountBalanceRepository.getLatestBalance("Cash", "wallet")!!
        val details = "Cash wallet was 5000.00 INR. After setting Wise (USD) as main account (no FX rate seeded), " +
            "Cash wallet became ${cashAfter.balance} ${cashAfter.currency}"
        if (cashAfter.currency == "USD" && cashAfter.balance.compareTo(BigDecimal("5000.00")) == 0) {
            recordProof("NEW-BUG-17_cash_wallet_currency_without_conversion", details)
            fail("BUG FOUND: $details")
        }
    }

    /**
     * Verifies every meaningful Analytics transaction-type filter combination has the right
     * total, Net Cash Flow vs Total mode, transfer exclusion, and per-row semantic color tone.
     */
    @Test
    fun analytics_allFilterCombinations_totalsAndSemanticTonesAreCorrect(): Unit = runBlocking {
        val bankId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "HDFC", accountLast4 = "5501", balance = BigDecimal("100000.00"), isCreditCard = false, currency = "INR")
        )
        val bank2Id = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "ICICI", accountLast4 = "5502", balance = BigDecimal("10000.00"), isCreditCard = false, currency = "INR")
        )
        val ccId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "Axis", accountLast4 = "5503", balance = BigDecimal("0.00"), isCreditCard = true, currency = "INR")
        )
        val now = LocalDateTime.now().withHour(11).withMinute(0)

        addTransactionUseCase.execute(
            amount = BigDecimal("50000.00"), merchant = "Salary", category = "Salary",
            type = TransactionType.INCOME, date = now, bankName = "HDFC", accountLast4 = "5501",
            sourceAccountId = bankId, createSubscription = false
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("5000.00"), merchant = "BigBasket", category = "Groceries",
            type = TransactionType.EXPENSE, date = now, bankName = "HDFC", accountLast4 = "5501",
            sourceAccountId = bankId, createSubscription = false
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("10000.00"), merchant = "Vanguard", category = "Mutual Fund",
            type = TransactionType.INVESTMENT, date = now, bankName = "HDFC", accountLast4 = "5501",
            sourceAccountId = bankId, createSubscription = false
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("12000.00"), merchant = "Self Transfer", category = "Self Transfer",
            type = TransactionType.TRANSFER, date = now, bankName = "HDFC", accountLast4 = "5501",
            sourceAccountId = bankId, targetAccountBankName = "ICICI", targetAccountLast4 = "5502",
            createSubscription = false
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("3000.00"), merchant = "Amazon Refund", category = "Refund",
            type = TransactionType.CREDIT, date = now, bankName = "HDFC", accountLast4 = "5501",
            sourceAccountId = bankId, createSubscription = false
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("2000.00"), merchant = "Card Purchase", category = "Card Spend",
            type = TransactionType.CREDIT, date = now, bankName = "Axis", accountLast4 = "5503",
            sourceAccountId = ccId, createSubscription = false
        )

        suspend fun selectExact(vararg filters: TransactionTypeFilter): com.reddy.vittify.presentation.ui.features.analytics.AnalyticsUiState {
            val vm = newAnalyticsVm()
            waitUntil { !vm.uiState.value.isLoading }
            val currentDefault = vm.transactionTypeFilter.value
            // Clear default filter by switching to ALL first, then selecting desired filters
            vm.toggleTransactionTypeFilter(TransactionTypeFilter.ALL)
            waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.isNetCashflowMode }
            if (!(filters.size == 1 && filters[0] == TransactionTypeFilter.ALL)) {
                filters.forEach { vm.toggleTransactionTypeFilter(it) }
                delay(150)
                waitUntil { !vm.uiState.value.isLoading }
            }
            return vm.uiState.value
        }

        val toneIncome = com.reddy.vittify.presentation.common.core.FinancialTone.INCOME
        val toneExpense = com.reddy.vittify.presentation.common.core.FinancialTone.EXPENSE
        val toneInvestment = com.reddy.vittify.presentation.common.core.FinancialTone.INVESTMENT
        val toneTransfer = com.reddy.vittify.presentation.common.core.FinancialTone.TRANSFER
        val toneCredit = com.reddy.vittify.presentation.common.core.FinancialTone.CREDIT

        // 1. {INCOME, EXPENSE} -> Net +45,000 (GREEN), Salary row GREEN, Groceries row RED, Top Category stat GREEN
        val incExp = selectExact(TransactionTypeFilter.INCOME, TransactionTypeFilter.EXPENSE)
        org.junit.Assert.assertTrue("INCOME+EXPENSE must be net mode", incExp.isNetCashflowMode)
        org.junit.Assert.assertEquals(0, incExp.totalSpending.compareTo(BigDecimal("45000.00")))
        org.junit.Assert.assertEquals(toneIncome, incExp.totalDisplay.tone)
        org.junit.Assert.assertEquals(toneIncome, incExp.categoryRows.first { it.name == "Salary" }.money.tone)
        org.junit.Assert.assertEquals(toneExpense, incExp.categoryRows.first { it.name == "Groceries" }.money.tone)
        org.junit.Assert.assertEquals(toneIncome, incExp.summaryStats.last().money.tone)

        // 2. {EXPENSE, INVESTMENT} -> Outflow sum +15,000 (RED), Groceries RED, Mutual Fund TEAL
        val expInv = selectExact(TransactionTypeFilter.EXPENSE, TransactionTypeFilter.INVESTMENT)
        org.junit.Assert.assertFalse("EXPENSE+INVESTMENT are both outflows", expInv.isNetCashflowMode)
        org.junit.Assert.assertEquals(0, expInv.totalSpending.compareTo(BigDecimal("15000.00")))
        org.junit.Assert.assertEquals(toneExpense, expInv.totalDisplay.tone)
        org.junit.Assert.assertEquals(toneExpense, expInv.categoryRows.first { it.name == "Groceries" }.money.tone)
        org.junit.Assert.assertEquals(toneInvestment, expInv.categoryRows.first { it.name == "Mutual Fund" }.money.tone)

        // 3. {INCOME, INVESTMENT} -> Net +40,000 (GREEN), Salary GREEN, Mutual Fund TEAL
        val incInv = selectExact(TransactionTypeFilter.INCOME, TransactionTypeFilter.INVESTMENT)
        org.junit.Assert.assertTrue(incInv.isNetCashflowMode)
        org.junit.Assert.assertEquals(0, incInv.totalSpending.compareTo(BigDecimal("40000.00")))
        org.junit.Assert.assertEquals(toneIncome, incInv.totalDisplay.tone)
        org.junit.Assert.assertEquals(toneIncome, incInv.categoryRows.first { it.name == "Salary" }.money.tone)
        org.junit.Assert.assertEquals(toneInvestment, incInv.categoryRows.first { it.name == "Mutual Fund" }.money.tone)

        // 4. {EXPENSE, TRANSFER} -> Explicitly selected Transfer is now included -> 17,000 (5k + 12k)
        val expTr = selectExact(TransactionTypeFilter.EXPENSE, TransactionTypeFilter.TRANSFER)
        org.junit.Assert.assertEquals(0, expTr.totalSpending.compareTo(BigDecimal("17000.00")))
        org.junit.Assert.assertEquals(toneExpense, expTr.totalDisplay.tone)
        org.junit.Assert.assertEquals(toneTransfer, expTr.categoryRows.first { it.name == "Self Transfer" }.money.tone)

        // 5. {INCOME, TRANSFER} -> Explicitly selected Transfer is now included -> 62,000 (50k + 12k)
        val incTr = selectExact(TransactionTypeFilter.INCOME, TransactionTypeFilter.TRANSFER)
        org.junit.Assert.assertEquals(0, incTr.totalSpending.compareTo(BigDecimal("62000.00")))
        org.junit.Assert.assertEquals(toneIncome, incTr.totalDisplay.tone)
        org.junit.Assert.assertEquals(toneTransfer, incTr.categoryRows.first { it.name == "Self Transfer" }.money.tone)

        // 6. {TRANSFER} alone -> 12,000 (PURPLE)
        val trOnly = selectExact(TransactionTypeFilter.TRANSFER)
        org.junit.Assert.assertEquals(0, trOnly.totalSpending.compareTo(BigDecimal("12000.00")))
        org.junit.Assert.assertEquals(toneTransfer, trOnly.totalDisplay.tone)

        // 7. {CREDIT} mixed bank refund (+3,000) + CC charge (-2,000) -> Net +1,000 (GREEN)
        val creditMixed = selectExact(TransactionTypeFilter.CREDIT)
        org.junit.Assert.assertTrue(creditMixed.isNetCashflowMode)
        org.junit.Assert.assertEquals(0, creditMixed.totalSpending.compareTo(BigDecimal("1000.00")))
        org.junit.Assert.assertEquals(toneIncome, creditMixed.totalDisplay.tone)
        org.junit.Assert.assertEquals(toneIncome, creditMixed.categoryRows.first { it.name == "Refund" }.money.tone)
        org.junit.Assert.assertEquals(toneCredit, creditMixed.categoryRows.first { it.name == "Card Spend" }.money.tone)

        // 8. {ALL} -> 50,000 + 3,000 - 5,000 - 10,000 - 2,000 = +36,000 (transfer excluded!)
        val allState = selectExact(TransactionTypeFilter.ALL)
        org.junit.Assert.assertTrue(allState.isNetCashflowMode)
        org.junit.Assert.assertEquals(0, allState.totalSpending.compareTo(BigDecimal("36000.00")))
        org.junit.Assert.assertEquals(toneIncome, allState.totalDisplay.tone)
        org.junit.Assert.assertEquals(toneIncome, allState.categoryRows.first { it.name == "Salary" }.money.tone)
        org.junit.Assert.assertEquals(toneExpense, allState.categoryRows.first { it.name == "Groceries" }.money.tone)
        org.junit.Assert.assertEquals(toneInvestment, allState.categoryRows.first { it.name == "Mutual Fund" }.money.tone)
        org.junit.Assert.assertEquals(toneIncome, allState.categoryRows.first { it.name == "Refund" }.money.tone)
        org.junit.Assert.assertEquals(toneCredit, allState.categoryRows.first { it.name == "Card Spend" }.money.tone)
    }
}
