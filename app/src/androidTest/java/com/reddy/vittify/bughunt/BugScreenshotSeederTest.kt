package com.reddy.vittify.bughunt

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.reddy.vittify.data.database.VittifyDatabase
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.BudgetEntity
import com.reddy.vittify.data.database.entity.BudgetPeriod
import com.reddy.vittify.data.database.entity.BudgetType
import com.reddy.vittify.data.database.entity.ExchangeRateEntity
import com.reddy.vittify.data.database.entity.SubscriptionEntity
import com.reddy.vittify.data.database.entity.SubscriptionState
import com.reddy.vittify.data.database.entity.TransactionItemEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.BudgetRepository
import com.reddy.vittify.data.repository.SubscriptionRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.domain.usecase.AddTransactionUseCase
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Helper seeder invoked via `adb shell am instrument` to populate deterministic
 * reproduction states so real UI screenshots can be captured from the live app.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class BugScreenshotSeederTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject lateinit var database: VittifyDatabase
    @Inject lateinit var transactionRepository: TransactionRepository
    @Inject lateinit var accountBalanceRepository: AccountBalanceRepository
    @Inject lateinit var budgetRepository: BudgetRepository
    @Inject lateinit var subscriptionRepository: SubscriptionRepository
    @Inject lateinit var addTransactionUseCase: AddTransactionUseCase
    @Inject lateinit var userPreferencesRepository: UserPreferencesRepository

    private lateinit var context: Context

    @Before
    fun setUp() = runBlocking {
        hiltRule.inject()
        context = InstrumentationRegistry.getInstrumentation().targetContext
        userPreferencesRepository.setAppLockEnabled(false)
        userPreferencesRepository.updateHasShownScanTutorial(true)
        userPreferencesRepository.updateHasSkippedSmsPermission(true)
        userPreferencesRepository.updateBaseCurrency("INR")
        clearAll()
    }

    private suspend fun clearAll() {
        database.transactionItemDao().deleteAllItems()
        database.transactionDao().deleteAllTransactions()
        database.accountBalanceDao().deleteAllBalances()
        database.budgetDao().deleteAllBudgets()
        database.subscriptionDao().deleteAllSubscriptions()
        database.exchangeRateDao().deleteAllRates()
        database.cardDao().deleteAllCards()
    }

    private suspend fun seedUsdRate() {
        val now = LocalDateTime.now()
        val exp = now.plusDays(30)
        database.exchangeRateDao().upsertCustomRate(
            ExchangeRateEntity(
                fromCurrency = "USD",
                toCurrency = "INR",
                rate = BigDecimal("85.00"),
                provider = "custom",
                updatedAt = now,
                updatedAtUnix = now.toEpochSecond(ZoneOffset.UTC),
                expiresAt = exp,
                expiresAtUnix = exp.toEpochSecond(ZoneOffset.UTC),
                isCustom = true
            )
        )
    }

    /**
     * Seeds Scenario A: Pure Analytics split-item inflation + HDFC self-transfer bug +
     * USD Travel Budget currency mismatch + Daily Coffee budget 0-window + Credit-as-Expense +
     * Home -50% / Subscriptions 12500 vs 1500/mo.
     */
    @Test
    fun seedScenarioA_CoreVisualBugs(): Unit = runBlocking {
        seedUsdRate()
        val now = LocalDateTime.now()
        val today = LocalDate.now()

        // Account 1: HDFC 1111 with ₹10,000 opening, then ₹2,500 self-transfer -> actual ₹7,500 vs expected ₹10,000
        val hdfcId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(
                bankName = "HDFC",
                accountLast4 = "1111",
                balance = BigDecimal("10000.00"),
                currency = "INR",
                timestamp = now.minusDays(2)
            )
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("2500.00"),
            merchant = "Self Transfer",
            category = "Self Transfer",
            type = TransactionType.TRANSFER,
            date = now.minusHours(2),
            bankName = "HDFC",
            accountLast4 = "1111",
            currency = "INR",
            sourceAccountId = hdfcId,
            targetAccountBankName = "HDFC",
            targetAccountLast4 = "1111",
            createSubscription = false
        )

        // Account 2: ICICI 2222 with ₹50,000 opening
        val iciciId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(
                bankName = "ICICI",
                accountLast4 = "2222",
                balance = BigDecimal("50000.00"),
                currency = "INR",
                timestamp = now.minusMonths(2)
            )
        )
        // Last month expense: ₹10,000 (lastMonthTotal = -10000)
        addTransactionUseCase.execute(
            amount = BigDecimal("10000.00"),
            merchant = "Rent Last Month",
            category = "Housing",
            type = TransactionType.EXPENSE,
            date = today.minusMonths(1).withDayOfMonth(1).atTime(10, 0),
            bankName = "ICICI",
            accountLast4 = "2222",
            currency = "INR",
            sourceAccountId = iciciId,
            createSubscription = false
        )
        // This month: 1 split expense of ₹1,000 split into 4 items of ₹250 each
        val splitTxId = addTransactionUseCase.execute(
            amount = BigDecimal("1000.00"),
            merchant = "BigBasket",
            category = "Split",
            type = TransactionType.EXPENSE,
            date = today.atTime(9, 30),
            bankName = "ICICI",
            accountLast4 = "2222",
            currency = "INR",
            sourceAccountId = iciciId,
            createSubscription = false
        )
        transactionRepository.insertTransactionItems(
            listOf(
                TransactionItemEntity(transactionId = splitTxId, name = "Milk", amount = BigDecimal("250.00"), category = "Groceries"),
                TransactionItemEntity(transactionId = splitTxId, name = "Bread", amount = BigDecimal("250.00"), category = "Groceries"),
                TransactionItemEntity(transactionId = splitTxId, name = "Soap", amount = BigDecimal("250.00"), category = "Personal Care"),
                TransactionItemEntity(transactionId = splitTxId, name = "Notebook", amount = BigDecimal("250.00"), category = "Shopping")
            )
        )
        // Regular savings-account CREDIT refund of ₹5,000 (wrongly counted as Expense spending in Budget!)
        addTransactionUseCase.execute(
            amount = BigDecimal("5000.00"),
            merchant = "Amazon Refund",
            category = "Shopping",
            type = TransactionType.CREDIT,
            date = today.atTime(10, 0),
            bankName = "ICICI",
            accountLast4 = "2222",
            currency = "INR",
            sourceAccountId = iciciId,
            createSubscription = false
        )

        // Account 3: Axis 1212 INR account with $100 USD expense (chart ignores FX!)
        val axisId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(
                bankName = "Axis",
                accountLast4 = "1212",
                balance = BigDecimal("10000.00"),
                currency = "INR",
                timestamp = now.minusDays(5)
            )
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("100.00"),
            merchant = "OpenAI",
            category = "Software",
            type = TransactionType.EXPENSE,
            date = today.minusDays(1).atTime(12, 0),
            bankName = "Axis",
            accountLast4 = "1212",
            sourceAccountId = axisId,
            currency = "USD",
            createSubscription = false
        )

        // Subscriptions: Monthly ₹500 + Annual ₹12,000 -> Home shows ₹12,500 vs Subscriptions ₹1,500/mo
        subscriptionRepository.insertSubscription(
            SubscriptionEntity(
                merchantName = "Netflix",
                amount = BigDecimal("500.00"),
                billingCycle = "Monthly",
                nextPaymentDate = today.plusDays(5),
                state = SubscriptionState.ACTIVE,
                currency = "INR"
            )
        )
        subscriptionRepository.insertSubscription(
            SubscriptionEntity(
                merchantName = "Amazon Prime",
                amount = BigDecimal("12000.00"),
                billingCycle = "Annual",
                nextPaymentDate = today.plusDays(10),
                state = SubscriptionState.ACTIVE,
                currency = "INR"
            )
        )

        // Budget 1: USD Travel Budget ($100) with $50 Food limit -> converted to ₹8,500, Food limit stuck at ₹50!
        val usdBudgetId = budgetRepository.insertBudget(
            BudgetEntity(
                name = "USD Travel Budget",
                amount = BigDecimal("100.00"),
                year = now.year,
                month = now.monthValue,
                currency = "USD",
                startDate = now.withDayOfMonth(1).withHour(0).withMinute(0),
                endDate = now.withDayOfMonth(today.lengthOfMonth()).withHour(23).withMinute(59),
                periodType = BudgetPeriod.MONTHLY,
                budgetType = BudgetType.EXPENSE
            )
        )
        budgetRepository.addCategoryLimit(usdBudgetId, "Food", BigDecimal("50.00"))
        // Expense of $40 USD in Food (Wait: keep outside INR Analytics or tag Food)
        addTransactionUseCase.execute(
            amount = BigDecimal("40.00"),
            merchant = "Cafe NYC",
            category = "Food",
            type = TransactionType.EXPENSE,
            date = today.atTime(8, 30),
            currency = "USD",
            createSubscription = false
        )

        // Budget 2: Daily Coffee budget created via full-day window (00:00..23:59:59.999999999)
        budgetRepository.insertBudget(
            BudgetEntity(
                name = "Daily Coffee",
                amount = BigDecimal("500.00"),
                year = now.year,
                month = now.monthValue,
                currency = "INR",
                startDate = today.atStartOfDay(),
                endDate = today.atTime(java.time.LocalTime.MAX),
                periodType = BudgetPeriod.DAILY,
                budgetType = BudgetType.EXPENSE
            )
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("200.00"),
            merchant = "Starbucks",
            category = "Food",
            type = TransactionType.EXPENSE,
            date = today.atTime(11, 0),
            bankName = "ICICI",
            accountLast4 = "2222",
            sourceAccountId = iciciId,
            currency = "INR",
            createSubscription = false
        )
    }

    /**
     * Seeds Scenario B: Pure Home -50% monthly change & Analytics Split-Item inflation &
     * Analytics ALL filter = ₹65,000 (Salary + Grocery + Transfer) with zero noise.
     */
    @Test
    fun seedScenarioB_AnalyticsAllAndSplit(): Unit = runBlocking {
        val now = LocalDateTime.now()
        val today = LocalDate.now()

        val hdfcId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "HDFC", accountLast4 = "4001", balance = BigDecimal("50000.00"), currency = "INR", timestamp = now.minusMonths(2))
        )
        val iciciId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "ICICI", accountLast4 = "4002", balance = BigDecimal("10000.00"), currency = "INR", timestamp = now.minusMonths(2))
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("50000.00"), merchant = "Salary", category = "Salary",
            type = TransactionType.INCOME, date = today.atTime(9, 0),
            bankName = "HDFC", accountLast4 = "4001", sourceAccountId = hdfcId, createSubscription = false
        )
        val splitId = addTransactionUseCase.execute(
            amount = BigDecimal("5000.00"), merchant = "BigBasket", category = "Split",
            type = TransactionType.EXPENSE, date = today.atTime(10, 0),
            bankName = "HDFC", accountLast4 = "4001", sourceAccountId = hdfcId, createSubscription = false
        )
        transactionRepository.insertTransactionItems(
            listOf(
                TransactionItemEntity(transactionId = splitId, name = "Rice", amount = BigDecimal("1500.00"), category = "Groceries"),
                TransactionItemEntity(transactionId = splitId, name = "Oil", amount = BigDecimal("1500.00"), category = "Groceries"),
                TransactionItemEntity(transactionId = splitId, name = "Shampoo", amount = BigDecimal("1000.00"), category = "Personal Care"),
                TransactionItemEntity(transactionId = splitId, name = "Stationery", amount = BigDecimal("1000.00"), category = "Shopping")
            )
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("10000.00"), merchant = "Self Transfer", category = "Self Transfer",
            type = TransactionType.TRANSFER, date = today.atTime(11, 0),
            bankName = "HDFC", accountLast4 = "4001", sourceAccountId = hdfcId,
            targetAccountBankName = "ICICI", targetAccountLast4 = "4002", createSubscription = false
        )
    }

    /**
     * Seeds Scenario C: Home -50% monthly change when last month = -₹10,000, this month = -₹5,000.
     */
    @Test
    fun seedScenarioC_HomeNegativeChangeSign(): Unit = runBlocking {
        val today = LocalDate.now()
        val accId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "Kotak", accountLast4 = "9001", balance = BigDecimal("50000.00"), currency = "INR", timestamp = today.minusMonths(2).atStartOfDay())
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("10000.00"), merchant = "Rent Last Month", category = "Housing",
            type = TransactionType.EXPENSE, date = today.minusMonths(1).withDayOfMonth(1).atTime(10, 0),
            bankName = "Kotak", accountLast4 = "9001", sourceAccountId = accId, currency = "INR",
            createSubscription = false
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("5000.00"), merchant = "Rent This Month", category = "Housing",
            type = TransactionType.EXPENSE, date = today.withDayOfMonth(1).atTime(10, 0),
            bankName = "Kotak", accountLast4 = "9001", sourceAccountId = accId, currency = "INR",
            createSubscription = false
        )
        subscriptionRepository.insertSubscription(
            SubscriptionEntity(
                merchantName = "Netflix", amount = BigDecimal("500.00"), billingCycle = "Monthly",
                nextPaymentDate = today.plusDays(5), state = SubscriptionState.ACTIVE, currency = "INR"
            )
        )
        subscriptionRepository.insertSubscription(
            SubscriptionEntity(
                merchantName = "Amazon Prime", amount = BigDecimal("12000.00"), billingCycle = "Annual",
                nextPaymentDate = today.plusDays(10), state = SubscriptionState.ACTIVE, currency = "INR"
            )
        )
    }
}
