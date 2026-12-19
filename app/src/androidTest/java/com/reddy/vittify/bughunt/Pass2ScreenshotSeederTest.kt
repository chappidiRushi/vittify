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
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.BudgetRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.domain.service.TransactionBalanceService
import com.reddy.vittify.domain.usecase.AddTransactionUseCase
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Helper seeder for capturing live screenshots of second-pass confirmed bugs.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class Pass2ScreenshotSeederTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject lateinit var database: VittifyDatabase
    @Inject lateinit var transactionRepository: TransactionRepository
    @Inject lateinit var accountBalanceRepository: AccountBalanceRepository
    @Inject lateinit var budgetRepository: BudgetRepository
    @Inject lateinit var addTransactionUseCase: AddTransactionUseCase
    @Inject lateinit var transactionBalanceService: TransactionBalanceService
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
        context.getSharedPreferences("account_prefs", Context.MODE_PRIVATE).edit().clear().commit()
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
        database.exchangeRateDao().upsertCustomRate(
            ExchangeRateEntity(
                fromCurrency = "USD",
                toCurrency = "INR",
                rate = BigDecimal("85.00"),
                provider = "custom",
                updatedAt = now,
                updatedAtUnix = now.toEpochSecond(ZoneOffset.UTC),
                expiresAt = now.plusDays(30),
                expiresAtUnix = now.plusDays(30).toEpochSecond(ZoneOffset.UTC),
                isCustom = true
            )
        )
    }

    /**
     * Seeds:
     * 1. Analytics: ₹1,000 Salary (yesterday), ₹5,000 Rent (today), ₹2,000 Transfer to ICICI (today)
     * 2. Home: Secret hidden account with ₹50,000 bonus 3 days ago; visible ₹1,00,000; CC CREDIT ₹10,000 + INVESTMENT ₹5,000 -> wait separate or keep clean
     * 3. USD Travel Budget ($100, $50 Food limit) -> Edit shows ₹8,500 total vs ₹50 limit
     * 4. Over Budget (₹2,500 / ₹1,000 = 250%) -> History shows 110%
     * 5. Daily Coffee (₹250 yesterday) -> History shows ₹0 yesterday
     * 6. Deleted HDFC -> ICICI transfer carrying HDFC's balanceAfter=₹8,000 -> ICICI audit flags missing txn!
     */
    @Test
    fun seedPass2VisualBugs(): Unit = runBlocking {
        seedUsdRate()
        val now = LocalDateTime.now()
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)

        // 1. Deleted FROM account (HDFC 1111 -> ICICI 2222 with balanceAfter = 8000)
        val hdfcId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(
                bankName = "HDFC",
                accountLast4 = "1111",
                balance = BigDecimal("10000.00"),
                currency = "INR",
                timestamp = now.minusDays(5),
                createdAt = now.minusDays(5)
            )
        )
        val iciciId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(
                bankName = "ICICI",
                accountLast4 = "2222",
                balance = BigDecimal("5000.00"),
                currency = "INR",
                timestamp = now.minusDays(5),
                createdAt = now.minusDays(5)
            )
        )
        val txId = transactionRepository.insertTransaction(
            TransactionEntity(
                amount = BigDecimal("2000.00"),
                merchantName = "Transfer to ICICI",
                category = "Transfer",
                transactionType = TransactionType.TRANSFER,
                dateTime = now.minusDays(1),
                balanceAfter = BigDecimal("8000.00"),
                uuid = UUID.randomUUID().toString(),
                fromAccount = "1111",
                fromAccountId = hdfcId,
                accountId = hdfcId,
                toAccount = "2222",
                toAccountId = iciciId,
                currency = "INR"
            )
        )
        transactionBalanceService.applyTransaction(transactionRepository.getTransactionById(txId)!!, txId)
        transactionRepository.handleAccountDeletion("HDFC", "1111", listOf(hdfcId))
        accountBalanceRepository.deleteAccount("HDFC", "1111")

        // 2. USD Savings account for Merge dialog preview
        accountBalanceRepository.insertBalance(
            AccountBalanceEntity(
                bankName = "Chase",
                accountLast4 = "3333",
                balance = BigDecimal("100.00"),
                currency = "USD",
                timestamp = now.minusDays(5),
                createdAt = now.minusDays(5)
            )
        )

        // 3. Analytics & Budget transactions on ICICI (today Rent ₹5,000, yesterday Salary ₹1,000, today Transfer ₹2,000 to Chase? No, keep INR)
        val sbiId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(
                bankName = "SBI",
                accountLast4 = "4444",
                balance = BigDecimal("50000.00"),
                currency = "INR",
                timestamp = now.minusDays(5),
                createdAt = now.minusDays(5)
            )
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("5000.00"),
            merchant = "Landlord Rent",
            category = "Housing",
            type = TransactionType.EXPENSE,
            date = now,
            bankName = "SBI",
            accountLast4 = "4444",
            currency = "INR",
            sourceAccountId = sbiId,
            createSubscription = false
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("1000.00"),
            merchant = "Freelance",
            category = "Salary",
            type = TransactionType.INCOME,
            date = yesterday.atTime(11, 0),
            bankName = "SBI",
            accountLast4 = "4444",
            currency = "INR",
            sourceAccountId = sbiId,
            createSubscription = false
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("250.00"),
            merchant = "Starbucks",
            category = "Food",
            type = TransactionType.EXPENSE,
            date = yesterday.atTime(14, 30),
            bankName = "SBI",
            accountLast4 = "4444",
            currency = "INR",
            sourceAccountId = sbiId,
            createSubscription = false
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("3000.00"),
            merchant = "Transfer to ICICI",
            category = "Transfer",
            type = TransactionType.TRANSFER,
            date = now,
            bankName = "SBI",
            accountLast4 = "4444",
            currency = "INR",
            sourceAccountId = sbiId,
            targetAccountBankName = "ICICI",
            targetAccountLast4 = "2222",
            createSubscription = false
        )

        // 4. USD Travel Budget ($100, $50 Food limit)
        val travelId = budgetRepository.insertBudget(
            BudgetEntity(
                name = "USD Travel",
                amount = BigDecimal("100.00"),
                currency = "USD",
                budgetType = BudgetType.EXPENSE,
                periodType = BudgetPeriod.MONTHLY,
                year = today.year,
                month = today.monthValue,
                startDate = today.withDayOfMonth(1).atStartOfDay(),
                endDate = today.withDayOfMonth(today.lengthOfMonth()).atTime(LocalTime.MAX),
                createdAt = today.withDayOfMonth(1).atStartOfDay(),
                isActive = true
            )
        )
        budgetRepository.addCategoryLimit(travelId, "Food", BigDecimal("50.00"))

        // 5. Over Budget (₹2,500+ / ₹1,000 -> History shows 110%)
        budgetRepository.insertBudget(
            BudgetEntity(
                name = "Over Budget",
                amount = BigDecimal("1000.00"),
                currency = "INR",
                budgetType = BudgetType.EXPENSE,
                periodType = BudgetPeriod.MONTHLY,
                year = today.year,
                month = today.monthValue,
                startDate = today.withDayOfMonth(1).atStartOfDay(),
                endDate = today.withDayOfMonth(today.lengthOfMonth()).atTime(LocalTime.MAX),
                createdAt = today.withDayOfMonth(1).atStartOfDay(),
                isActive = true
            )
        )

        // 6. Daily Coffee (₹250 yesterday -> History shows ₹0)
        budgetRepository.insertBudget(
            BudgetEntity(
                name = "Daily Coffee",
                amount = BigDecimal("500.00"),
                currency = "INR",
                budgetType = BudgetType.EXPENSE,
                periodType = BudgetPeriod.DAILY,
                year = today.year,
                month = today.monthValue,
                startDate = today.atStartOfDay(),
                endDate = today.atTime(LocalTime.MAX),
                createdAt = yesterday.atStartOfDay(),
                isActive = true
            )
        )
    }
}
