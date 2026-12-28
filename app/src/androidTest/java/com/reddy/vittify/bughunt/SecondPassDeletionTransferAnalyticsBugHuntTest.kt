package com.reddy.vittify.bughunt

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.reddy.vittify.data.ai.AiPreferencesRepository
import com.reddy.vittify.data.cloud.engine.CloudSyncEngine
import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.data.database.VittifyDatabase
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.BudgetEntity
import com.reddy.vittify.data.database.entity.BudgetCategoryLimitEntity
import com.reddy.vittify.data.database.entity.BudgetPeriod
import com.reddy.vittify.data.database.entity.BudgetType
import com.reddy.vittify.data.database.entity.CardEntity
import com.reddy.vittify.data.database.entity.CardType
import com.reddy.vittify.data.database.entity.ExchangeRateEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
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
import com.reddy.vittify.data.repository.DataSanitizationRepository
import com.reddy.vittify.data.repository.MerchantMappingRepository
import com.reddy.vittify.data.repository.SubcategoryRepository
import com.reddy.vittify.data.repository.SubscriptionRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.repository.UnrecognizedSmsRepository
import com.reddy.vittify.data.service.AttachmentService
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.webcompanion.AppWebCompanionGateway
import com.reddy.vittify.domain.model.BalanceCalculator
import com.reddy.vittify.domain.service.TransactionBalanceService
import com.reddy.vittify.domain.usecase.AddTransactionUseCase
import com.reddy.vittify.presentation.common.TimePeriod
import com.reddy.vittify.presentation.common.TransactionTypeFilter
import com.reddy.vittify.presentation.ui.features.accounts.AccountDetailViewModel
import com.reddy.vittify.presentation.ui.features.accounts.DateRange
import com.reddy.vittify.presentation.ui.features.accounts.ManageAccountsViewModel
import com.reddy.vittify.presentation.ui.features.analytics.AnalyticsViewModel
import com.reddy.vittify.presentation.ui.features.budgets.BudgetHistoryViewModel
import com.reddy.vittify.presentation.ui.features.budgets.BudgetViewModel
import com.reddy.vittify.presentation.ui.features.home.HomeViewModel
import com.reddy.vittify.presentation.ui.features.transactions.TransactionDetailViewModel
import com.reddy.vittify.utils.SubscriptionUtils
import com.reddy.vittify.webcompanion.contract.UpsertTransactionRequest
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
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
 * Second-pass bug-hunt suite targeting account deletion, transfer deletion/editing,
 * multi-currency transfers, account merging, web companion gateway, budgets, home,
 * and analytics edge cases.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class SecondPassDeletionTransferAnalyticsBugHuntTest {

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
    @Inject lateinit var merchantMappingRepository: MerchantMappingRepository
    @Inject lateinit var aiPreferencesRepository: AiPreferencesRepository
    @Inject lateinit var attachmentService: AttachmentService
    @Inject lateinit var receiptTransactionParser: com.reddy.vittify.data.nlp.ReceiptTransactionParser
    @Inject lateinit var nlpTransactionParser: NlpTransactionParser
    @Inject lateinit var inAppUpdateManager: InAppUpdateManager
    @Inject lateinit var inAppReviewManager: InAppReviewManager
    @Inject lateinit var unrecognizedSmsRepository: UnrecognizedSmsRepository
    @Inject lateinit var cloudSyncEngine: CloudSyncEngine
    @Inject lateinit var dataSanitizationRepository: DataSanitizationRepository
    @Inject lateinit var webCompanionGateway: AppWebCompanionGateway
    @Inject lateinit var tagRepository: com.reddy.vittify.data.repository.TagRepository
    @Inject lateinit var personLedgerRepository: com.reddy.vittify.data.repository.PersonLedgerRepository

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

    private suspend fun seedAccount(
        bank: String,
        last4: String,
        balance: String,
        currency: String = "INR",
        isCreditCard: Boolean = false,
        timestamp: LocalDateTime = LocalDateTime.now().minusDays(5)
    ): String = accountBalanceRepository.insertBalance(
        AccountBalanceEntity(
            bankName = bank,
            accountLast4 = last4,
            balance = BigDecimal(balance),
            currency = currency,
            isCreditCard = isCreditCard,
            timestamp = timestamp,
            createdAt = timestamp
        )
    )

    private fun newManageAccountsVm() = ManageAccountsViewModel(
        context = context,
        accountBalanceRepository = accountBalanceRepository,
        cardRepository = cardRepository,
        transactionRepository = transactionRepository,
        userPreferencesRepository = userPreferencesRepository,
        addTransactionUseCase = addTransactionUseCase,
        p2pPreferences = p2pPreferences,
        currencyConversionService = currencyConversionService
    )

    private fun newDetailVm() = TransactionDetailViewModel(
        transactionRepository = transactionRepository,
        merchantMappingRepository = merchantMappingRepository,
        categoryRepository = categoryRepository,
        subcategoryRepository = subcategoryRepository,
        accountBalanceRepository = accountBalanceRepository,
        subscriptionRepository = subscriptionRepository,
        currencyConversionService = currencyConversionService,
        currencyRepository = currencyRepository,
        userPreferencesRepository = userPreferencesRepository,
        transactionBalanceService = transactionBalanceService,
        p2pPreferences = p2pPreferences,
        receiptTransactionParser = receiptTransactionParser,
        aiPreferencesRepository = aiPreferencesRepository,
        tagRepository = tagRepository,
        personLedgerRepository = personLedgerRepository,
        attachmentService = attachmentService,
        context = context
    )

    private fun newAnalyticsVm() = AnalyticsViewModel(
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

    private fun newHomeVm() = HomeViewModel(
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

    // ─── BUG 1: Deleting FROM account of multi-currency transfer with targetAmount == null ───
    @Test
    fun bug01_deleteFromAccount_multiCurrencyTransferWithoutTargetAmount_keepsUsdOnInrAccount(): Unit = runBlocking {
        seedRate("USD", "INR", "85.00")
        val usdId = seedAccount("Chase", "1111", "500.00", "USD")
        val inrId = seedAccount("HDFC", "2222", "10000.00", "INR")

        // Transfer $100 USD -> HDFC INR without explicit targetAmount (as created by settleCreditCardBill / WebCompanion)
        val txId = addTransactionUseCase.execute(
            amount = BigDecimal("100.00"),
            merchant = "Transfer to HDFC",
            category = "Transfer",
            type = TransactionType.TRANSFER,
            date = LocalDateTime.now(),
            bankName = "Chase",
            accountLast4 = "1111",
            currency = "USD",
            sourceAccountId = usdId,
            targetAccountBankName = "HDFC",
            targetAccountLast4 = "2222",
            createSubscription = false
        )

        transactionRepository.handleAccountDeletion("Chase", "1111", listOf(usdId))
        accountBalanceRepository.deleteAccount("Chase", "1111")

        val surviving = transactionRepository.getTransactionById(txId)!!
        if (!surviving.currency.equals("INR", ignoreCase = true) || surviving.amount.compareTo(BigDecimal("8500.00")) != 0) {
            fail(
                "BUG CONFIRMED [deleteFromAccount multi-currency targetAmount==null]: " +
                    "Expected surviving INCOME on INR account to be 8500.00 INR, " +
                    "actual=${surviving.amount.toPlainString()} ${surviving.currency} (type=${surviving.transactionType})"
            )
        }
    }

    // ─── BUG 2: Deleting FROM account leaves stale balanceAfter on surviving account -> false audit alert ───
    @Test
    fun bug02_deleteFromAccount_retainsSourceBalanceAfterOnSurvivingAccount(): Unit = runBlocking {
        val hdfcId = seedAccount("HDFC", "1111", "10000.00", "INR")
        val iciciId = seedAccount("ICICI", "2222", "5000.00", "INR")

        val txId = transactionRepository.insertTransaction(
            TransactionEntity(
                amount = BigDecimal("2000.00"),
                merchantName = "Transfer to ICICI",
                category = "Transfer",
                transactionType = TransactionType.TRANSFER,
                dateTime = LocalDateTime.now(),
                balanceAfter = BigDecimal("8000.00"), // HDFC's balance after transfer!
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

        // Delete source HDFC; transfer becomes INCOME on ICICI
        transactionRepository.handleAccountDeletion("HDFC", "1111", listOf(hdfcId))
        accountBalanceRepository.deleteAccount("HDFC", "1111")

        val icici = accountBalanceRepository.getAccountById(iciciId)!!
        val iciciTxns = transactionRepository.getTransactionsForAccount(iciciId, "ICICI", "2222")
        val audit = BalanceCalculator.computeAccountAudit(icici, iciciTxns)
        val convertedTx = transactionRepository.getTransactionById(txId)!!
        if (!audit.isHealthy || audit.flaggedMissingCount > 0 || convertedTx.balanceAfter != null) {
            fail(
                "BUG CONFIRMED [deleteFromAccount stale balanceAfter]: " +
                    "ICICI balance=${icici.balance.toPlainString()}, expected=${audit.expectedBalance.toPlainString()}, " +
                    "flaggedMissingCount=${audit.flaggedMissingCount}, isHealthy=${audit.isHealthy}, " +
                    "surviving tx.balanceAfter=${convertedTx.balanceAfter}"
            )
        }
    }

    // ─── BUG 3: Deleting TO account of multi-currency transfer leaves stale targetAmount & wrong currency ───
    @Test
    fun bug03_deleteToAccount_multiCurrencyTransferLeavesStaleTargetAmount(): Unit = runBlocking {
        seedRate("USD", "INR", "85.00")
        val usdId = seedAccount("Chase", "1111", "500.00", "USD")
        val inrId = seedAccount("HDFC", "2222", "10000.00", "INR")

        val txId = addTransactionUseCase.execute(
            amount = BigDecimal("100.00"),
            merchant = "Transfer to HDFC",
            category = "Transfer",
            type = TransactionType.TRANSFER,
            date = LocalDateTime.now(),
            bankName = "Chase",
            accountLast4 = "1111",
            currency = "USD",
            sourceAccountId = usdId,
            targetAccountBankName = "HDFC",
            targetAccountLast4 = "2222",
            targetAmount = BigDecimal("8500.00"),
            createSubscription = false
        )

        transactionRepository.handleAccountDeletion("HDFC", "2222", listOf(inrId))
        accountBalanceRepository.deleteAccount("HDFC", "2222")

        val surviving = transactionRepository.getTransactionById(txId)!!
        if (surviving.targetAmount != null) {
            fail(
                "BUG CONFIRMED [deleteToAccount stale targetAmount]: " +
                    "Converted EXPENSE still carries stale targetAmount=${surviving.targetAmount} " +
                    "(type=${surviving.transactionType}, amount=${surviving.amount} ${surviving.currency})"
            )
        }
    }

    // ─── BUG 4: Deleted account's soft-deleted rows retain last4 -> restoring mutates another account with same last4 ───
    @Test
    fun bug04_restoreSoftDeletedTxnFromDeletedAccount_mutatesDifferentAccountWithSameLast4(): Unit = runBlocking {
        val hdfcId = seedAccount("HDFC", "1234", "10000.00", "INR")
        val iciciId = seedAccount("ICICI", "1234", "5000.00", "INR")

        val expId = addTransactionUseCase.execute(
            amount = BigDecimal("1500.00"),
            merchant = "Swiggy",
            category = "Food",
            type = TransactionType.EXPENSE,
            date = LocalDateTime.now(),
            bankName = "HDFC",
            accountLast4 = "1234",
            currency = "INR",
            sourceAccountId = hdfcId,
            createSubscription = false
        )

        // Delete HDFC — soft-deletes & unlinks its transactions (but leaves fromAccount="1234")
        transactionRepository.handleAccountDeletion("HDFC", "1234", listOf(hdfcId))
        accountBalanceRepository.deleteAccount("HDFC", "1234")

        val trashed = transactionRepository.getTransactionById(expId)!!
        val iciciBefore = accountBalanceRepository.getAccountById(iciciId)!!.balance

        // Restore the trashed HDFC expense from Trash
        transactionRepository.restoreArchivedTransaction(trashed)
        val iciciAfter = accountBalanceRepository.getAccountById(iciciId)!!.balance

        if (iciciAfter.compareTo(iciciBefore) != 0) {
            fail(
                "BUG CONFIRMED [restore trashed txn from deleted account]: " +
                    "Trashed HDFC txn retained fromAccount='${trashed.fromAccount}'. " +
                    "Restoring it changed ICICI (same last4 1234) balance from $iciciBefore to $iciciAfter!"
            )
        }
    }

    // ─── BUG 5: Deleting/merging account unlinks cards by last4 only (hits other bank sharing last4) ───
    @Test
    fun bug05_deleteAccount_unlinksOtherBanksCardWithSameLast4(): Unit = runBlocking {
        seedAccount("HDFC", "1234", "10000.00", "INR")
        seedAccount("ICICI", "1234", "5000.00", "INR")
        val iciciCardId = cardRepository.insertCard(
            CardEntity(
                bankName = "ICICI",
                cardLast4 = "9999",
                cardType = CardType.DEBIT,
                accountLast4 = "1234"
            )
        )

        val vm = newManageAccountsVm()
        delay(300)
        vm.deleteAccount("HDFC", "1234")
        delay(500)

        val iciciCardAfter = cardRepository.getCardById(iciciCardId)!!
        if (iciciCardAfter.accountLast4 == null) {
            fail(
                "BUG CONFIRMED [deleteAccount card unlink collision]: " +
                    "Deleting HDFC •••1234 also unlinked ICICI's debit card •••9999 (accountLast4 became null)!"
            )
        }
    }

    // ─── BUG 6: Deleting multi-currency transfer offline reverts 1:1 instead of FX amount ───
    @Test
    fun bug06_deleteMultiCurrencyTransferOffline_revertsOnlyOneToOne(): Unit = runBlocking {
        seedRate("USD", "INR", "85.00")
        val usdId = seedAccount("Chase", "1111", "500.00", "USD")
        val inrId = seedAccount("HDFC", "2222", "10000.00", "INR")

        // Create transfer WITHOUT explicit targetAmount (e.g. from settleCreditCardBill / WebCompanion)
        val txId = addTransactionUseCase.execute(
            amount = BigDecimal("100.00"),
            merchant = "Transfer to HDFC",
            category = "Transfer",
            type = TransactionType.TRANSFER,
            date = LocalDateTime.now(),
            bankName = "Chase",
            accountLast4 = "1111",
            currency = "USD",
            sourceAccountId = usdId,
            targetAccountBankName = "HDFC",
            targetAccountLast4 = "2222",
            createSubscription = false
        )
        val inrAfterTransfer = accountBalanceRepository.getAccountById(inrId)!!.balance

        // Simulate rate drift ($1 = ₹85 -> ₹90) after transfer was created
        currencyConversionService.saveCustomRate("USD", "INR", BigDecimal("90.00"))

        transactionRepository.deleteTransactionById(txId, hardDelete = false)
        val inrAfterDelete = accountBalanceRepository.getAccountById(inrId)!!.balance

        if (inrAfterDelete.compareTo(BigDecimal("10000.00")) != 0) {
            fail(
                "BUG CONFIRMED [delete multi-currency transfer after rate change]: " +
                    "INR started at 10000.00, after \$100 transfer (at ₹85)=$inrAfterTransfer, " +
                    "after deleting transfer (at ₹90)=$inrAfterDelete (expected 10000.00, off by ${inrAfterDelete - BigDecimal("10000.00")}!)."
            )
        }
    }

    // ─── BUG 7: Editing note on multi-currency transfer after FX rate change silently alters destination balance ───
    @Test
    fun bug07_editNoteOnMultiCurrencyTransferOffline_corruptsDestinationBalance(): Unit = runBlocking {
        seedRate("USD", "INR", "85.00")
        val usdId = seedAccount("Chase", "1111", "500.00", "USD")
        val inrId = seedAccount("HDFC", "2222", "10000.00", "INR")

        val txId = addTransactionUseCase.execute(
            amount = BigDecimal("100.00"),
            merchant = "Wire to India",
            category = "Transfer",
            type = TransactionType.TRANSFER,
            date = LocalDateTime.now(),
            bankName = "Chase",
            accountLast4 = "1111",
            currency = "USD",
            sourceAccountId = usdId,
            targetAccountBankName = "HDFC",
            targetAccountLast4 = "2222",
            targetAmount = BigDecimal("8500.00"),
            createSubscription = false
        )

        val detailVm = newDetailVm()
        detailVm.loadTransaction(txId)
        delay(500)

        // Rate drifts from ₹85 to ₹90 and user edits ONLY the description/note
        currencyConversionService.saveCustomRate("USD", "INR", BigDecimal("90.00"))
        detailVm.enterEditMode()
        detailVm.updateDescription("Family support")
        detailVm.saveChanges()
        delay(800)

        val inrAfter = accountBalanceRepository.getAccountById(inrId)!!.balance
        val txAfter = transactionRepository.getTransactionById(txId)!!
        if (inrAfter.compareTo(BigDecimal("18500.00")) != 0) {
            fail(
                "BUG CONFIRMED [edit note on multi-currency transfer]: " +
                    "Edited only note after FX moved ₹85->₹90: INR expected=18500.00, actual=$inrAfter, " +
                    "tx.targetAmount=${txAfter.targetAmount} (changed by ${inrAfter - BigDecimal("18500.00")}!)."
            )
        }
    }

    // ─── BUG 8: Merging CC into Savings corrupts INITIAL_BALANCE and CREDIT ledger signs ───
    @Test
    fun bug08_mergeCreditCardIntoSavings_corruptsLedgerAudit(): Unit = runBlocking {
        val savingsId = seedAccount("HDFC", "1111", "10000.00", "INR", isCreditCard = false)
        val ccId = seedAccount("ICICI", "2222", "3000.00", "INR", isCreditCard = true)

        val savings = accountBalanceRepository.getAccountById(savingsId)!!
        val cc = accountBalanceRepository.getAccountById(ccId)!!

        val vm = newManageAccountsVm()
        delay(300)
        vm.mergeAccounts(targetAccount = savings, sourceAccounts = listOf(cc), newBalance = null)
        delay(600)

        val mergedSavings = accountBalanceRepository.getAccountById(savingsId)!!
        val txns = transactionRepository.getTransactionsForAccount(savingsId, "HDFC", "1111")
        val audit = BalanceCalculator.computeAccountAudit(mergedSavings, txns)

        if (mergedSavings.balance.compareTo(BigDecimal("7000.00")) != 0 || audit.discrepancy.abs() >= BigDecimal("0.01")) {
            fail(
                "BUG CONFIRMED [merge CC into Savings audit]: " +
                    "Merged balance=${mergedSavings.balance}, expected audit balance=${audit.expectedBalance}, " +
                    "discrepancy=${audit.discrepancy} (CC's +3000 debt INITIAL_BALANCE flipped to +3000 cash!)"
            )
        }
    }

    // ─── BUG 9: DataSanitizationRepository.mergeAccounts ignores FX & CC debt ───
    @Test
    fun bug09_dataSanitizationMergeAccounts_ignoresFxAndCreditCardSign(): Unit = runBlocking {
        seedRate("USD", "INR", "85.00")
        val savingsId = seedAccount("HDFC", "1111", "10000.00", "INR", isCreditCard = false)
        val usdId = seedAccount("Chase", "2222", "100.00", "USD", isCreditCard = false)
        val ccId = seedAccount("ICICI", "3333", "3000.00", "INR", isCreditCard = true)

        val savings = accountBalanceRepository.getAccountById(savingsId)!!
        val usd = accountBalanceRepository.getAccountById(usdId)!!
        val cc = accountBalanceRepository.getAccountById(ccId)!!

        dataSanitizationRepository.mergeAccounts(savings, listOf(usd, cc), newBalance = null)
        val merged = accountBalanceRepository.getAccountById(savingsId)!!
        val expected = BigDecimal("15500.00") // 10000 + 8500 - 3000

        if (merged.balance.compareTo(expected) != 0) {
            fail(
                "BUG CONFIRMED [DataSanitizationRepository.mergeAccounts]: " +
                    "Merged INR 10000 + USD 100 (8500) + CC debt 3000 -> actual=${merged.balance}, expected=$expected"
            )
        }
    }

    // ─── BUG 10: AppWebCompanionGateway.deleteAccount skips handleAccountDeletion (orphans txns & transfers) ───
    @Test
    fun bug10_webCompanionDeleteAccount_orphansTransactionsAndTransfers(): Unit = runBlocking {
        val hdfcId = seedAccount("HDFC", "1111", "10000.00", "INR")
        val iciciId = seedAccount("ICICI", "2222", "5000.00", "INR")

        val transferId = addTransactionUseCase.execute(
            amount = BigDecimal("2000.00"),
            merchant = "Transfer to ICICI",
            category = "Transfer",
            type = TransactionType.TRANSFER,
            date = LocalDateTime.now(),
            bankName = "HDFC",
            accountLast4 = "1111",
            currency = "INR",
            sourceAccountId = hdfcId,
            targetAccountBankName = "ICICI",
            targetAccountLast4 = "2222",
            createSubscription = false
        )

        webCompanionGateway.deleteAccount(hdfcId)
        val surviving = transactionRepository.getTransactionById(transferId)
        if (surviving != null && surviving.transactionType == TransactionType.TRANSFER) {
            fail(
                "BUG CONFIRMED [WebCompanion deleteAccount]: " +
                    "Account HDFC deleted, but transfer $transferId remained TRANSFER with dangling fromAccountId=${surviving.fromAccountId}!"
            )
        }
    }

    // ─── BUG 11: AppWebCompanionGateway.upsertTransaction leaves stale targetAmount on multi-currency transfer edit ───
    @Test
    fun bug11_webCompanionEditMultiCurrencyTransfer_leavesStaleTargetAmount(): Unit = runBlocking {
        seedRate("USD", "INR", "85.00")
        val usdId = seedAccount("Chase", "1111", "500.00", "USD")
        val inrId = seedAccount("HDFC", "2222", "10000.00", "INR")

        val txId = addTransactionUseCase.execute(
            amount = BigDecimal("100.00"),
            merchant = "Wire",
            category = "Transfer",
            type = TransactionType.TRANSFER,
            date = LocalDateTime.now(),
            bankName = "Chase",
            accountLast4 = "1111",
            currency = "USD",
            sourceAccountId = usdId,
            targetAccountBankName = "HDFC",
            targetAccountLast4 = "2222",
            targetAmount = BigDecimal("8500.00"),
            createSubscription = false
        )

        // Edit amount from $100 to $200 via Web Companion
        webCompanionGateway.upsertTransaction(
            UpsertTransactionRequest(
                id = txId,
                amount = "200.00",
                merchantName = "Wire",
                category = "Transfer",
                transactionType = "TRANSFER",
                dateTimeIso = LocalDateTime.now().toString(),
                currency = "USD",
                accountId = usdId,
                toAccountId = inrId
            )
        )

        val usdAfter = accountBalanceRepository.getAccountById(usdId)!!.balance
        val inrAfter = accountBalanceRepository.getAccountById(inrId)!!.balance
        val updated = transactionRepository.getTransactionById(txId)!!
        if (inrAfter.compareTo(BigDecimal("27000.00")) != 0) {
            fail(
                "BUG CONFIRMED [WebCompanion edit multi-currency transfer]: " +
                    "Edited \$100->\$200: USD=$usdAfter (expected 300.00), " +
                    "INR=$inrAfter (expected 27000.00), stale targetAmount=${updated.targetAmount}"
            )
        }
    }

    // ─── BUG 12: editAccount changing currency USD $100 -> INR ₹100 desyncs INITIAL_BALANCE ledger ───
    @Test
    fun bug12_editAccountCurrencyOnly_desyncsLedgerAudit(): Unit = runBlocking {
        seedRate("USD", "INR", "85.00")
        val accId = seedAccount("Travel", "4444", "100.00", "USD")

        val vm = newManageAccountsVm()
        delay(300)
        vm.editAccount(
            oldBankName = "Travel",
            accountLast4 = "4444",
            newBankName = "Travel",
            newBalance = BigDecimal("100.00"),
            newCreditLimit = null,
            isCreditCard = false,
            isWallet = false,
            newIconResId = 0,
            newIconName = "",
            newColorHex = "#33B5E5",
            newCurrency = "INR"
        )
        delay(500)

        val acc = accountBalanceRepository.getAccountById(accId)!!
        val txns = transactionRepository.getTransactionsForAccount(accId, "Travel", "4444")
        val converted = mutableMapOf<Long, BigDecimal>()
        for (tx in txns) {
            if (!tx.currency.equals(acc.currency, ignoreCase = true)) {
                converted[tx.id] = currencyConversionService.convertAmount(tx.amount, tx.currency, acc.currency)
            }
        }
        val audit = BalanceCalculator.computeAccountAudit(acc, txns, converted)
        if (audit.discrepancy.abs() >= BigDecimal("0.01")) {
            fail(
                "BUG CONFIRMED [editAccount currency change]: " +
                    "Account balance=${acc.balance} ${acc.currency}, INITIAL_BALANCE still in old currency -> " +
                    "audit expected=${audit.expectedBalance}, discrepancy=${audit.discrepancy}"
            )
        }
    }

    // ─── BUG 13: ensureInitialBalanceForAccount ignores FX conversion ───
    @Test
    fun bug13_ensureInitialBalanceForAccount_ignoresForeignCurrency(): Unit = runBlocking {
        seedRate("USD", "INR", "85.00")
        val accId = UUID.randomUUID().toString()
        val acc = AccountBalanceEntity(
            id = accId,
            bankName = "HDFC",
            accountLast4 = "5555",
            balance = BigDecimal("1500.00"), // Started at 10,000, spent $100 (8,500)
            currency = "INR",
            timestamp = LocalDateTime.now().minusDays(2)
        )
        // Insert account row directly without INITIAL_BALANCE, add USD expense, then run backfill
        database.accountBalanceDao().insertAccount(acc)
        transactionRepository.insertTransaction(
            TransactionEntity(
                amount = BigDecimal("100.00"),
                merchantName = "OpenAI",
                category = "Software",
                transactionType = TransactionType.EXPENSE,
                dateTime = LocalDateTime.now().minusDays(1),
                uuid = UUID.randomUUID().toString(),
                fromAccount = "5555",
                fromAccountId = accId,
                accountId = accId,
                currency = "USD"
            )
        )

        accountBalanceRepository.ensureInitialBalanceForAccount(acc)
        val initTx = transactionRepository.getTransactionsForAccount(accId, "HDFC", "5555")
            .first { it.transactionType == TransactionType.INITIAL_BALANCE }

        if (initTx.amount.compareTo(BigDecimal("10000.00")) != 0) {
            fail(
                "BUG CONFIRMED [ensureInitialBalanceForAccount FX]: " +
                    "Backfilled INITIAL_BALANCE=${initTx.amount} INR (expected 10000.00 INR; " +
                    "used raw 100 instead of 8500!)."
            )
        }
    }

    // ─── BUG 14: settleCreditCardBill across currencies locks targetAmount using configured rate ───
    @Test
    fun bug14_settleCreditCardBill_multiCurrencyMissingTargetAmount(): Unit = runBlocking {
        seedRate("USD", "INR", "85.00")
        val usdId = seedAccount("Chase", "1111", "500.00", "USD", isCreditCard = false)
        val ccId = seedAccount("HDFC CC", "2222", "10000.00", "INR", isCreditCard = true)

        val usd = accountBalanceRepository.getAccountById(usdId)!!
        val cc = accountBalanceRepository.getAccountById(ccId)!!

        val vm = newManageAccountsVm()
        delay(300)
        vm.settleCreditCardBill(creditCard = cc, fromAccount = usd, amount = BigDecimal("100.00"))
        delay(800)

        val usdAfter = accountBalanceRepository.getAccountById(usdId)!!.balance
        val ccAfter = accountBalanceRepository.getAccountById(ccId)!!.balance
        if (usdAfter.compareTo(BigDecimal("400.00")) != 0 || ccAfter.compareTo(BigDecimal("1500.00")) != 0) {
            fail(
                "BUG CONFIRMED [settleCreditCardBill multi-currency]: " +
                    "USD=$usdAfter (expected 400.00), CC=$ccAfter (expected 1500.00), " +
                    "vmError=${vm.uiState.value.errorMessage}, vmSuccess=${vm.uiState.value.successMessage}"
            )
        }
    }

    // ─── BUG 15: BudgetDetailScreen Edit (initEditBudget) corrupts multi-currency budget & category limits ───
    @Test
    fun bug15_budgetEditAfterDisplayConversion_corruptsCategoryLimitCurrency(): Unit = runBlocking {
        seedRate("USD", "INR", "85.00")
        val now = LocalDateTime.now()
        val budgetId = budgetRepository.insertBudget(
            BudgetEntity(
                name = "USD Travel",
                amount = BigDecimal("100.00"),
                currency = "USD",
                budgetType = BudgetType.EXPENSE,
                periodType = BudgetPeriod.MONTHLY,
                year = now.year,
                month = now.monthValue,
                startDate = now.withDayOfMonth(1).toLocalDate().atStartOfDay(),
                endDate = now.toLocalDate().withDayOfMonth(now.toLocalDate().lengthOfMonth()).atTime(LocalTime.MAX),
                isActive = true
            )
        )
        budgetRepository.addCategoryLimit(
            budgetId = budgetId,
            categoryName = "Food",
            limitAmount = BigDecimal("50.00")
        )

        val rawBudget = budgetRepository.getBudgetById(budgetId)!!
        // Exactly what BudgetDetailScreen passes to initEditBudget: converted copy!
        val convertedWithSpending = budgetRepository.getBudgetWithSpending(rawBudget, displayCurrency = "INR")

        val vm = BudgetViewModel(
            budgetRepository = budgetRepository,
            transactionRepository = transactionRepository,
            accountBalanceDao = database.accountBalanceDao(),
            currencyRepository = currencyRepository,
            currencyConversionService = currencyConversionService,
            p2pPreferences = p2pPreferences,
            tagRepository = tagRepository
        )
        vm.initEditBudget(convertedWithSpending.budget)
        delay(400)
        val editState = vm.editBudgetState.value
        val foodLimitInEditor = editState.categoryLimits.find { it.categoryName == "Food" }?.limitAmount

        if (editState.currency == "INR" && foodLimitInEditor != null && foodLimitInEditor.compareTo(BigDecimal("4250.00")) != 0) {
            fail(
                "BUG CONFIRMED [BudgetDetail Edit multi-currency]: " +
                    "Edit sheet shows Total=${editState.amount} ${editState.currency} (converted) " +
                    "but Food limit=$foodLimitInEditor ${editState.currency} (raw USD 50 instead of 4250)!"
            )
        }
    }

    // ─── BUG 16: BudgetHistoryViewModel DAILY period returns ₹0 spent for previous days ───
    @Test
    fun bug16_budgetHistoryDailyPeriod_returnsZeroForYesterday(): Unit = runBlocking {
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)
        val budgetId = budgetRepository.insertBudget(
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
        val accId = seedAccount("HDFC", "1111", "5000.00", "INR")
        addTransactionUseCase.execute(
            amount = BigDecimal("250.00"),
            merchant = "Starbucks",
            category = "Food",
            type = TransactionType.EXPENSE,
            date = yesterday.atTime(14, 30),
            bankName = "HDFC",
            accountLast4 = "1111",
            currency = "INR",
            sourceAccountId = accId,
            createSubscription = false
        )

        val historyVm = BudgetHistoryViewModel(budgetRepository)
        historyVm.loadBudgetHistory(budgetId)
        delay(600)

        val history = historyVm.uiState.value.periods
        val yesterdayEntry = history.find { it.startDate.toLocalDate() == yesterday }
        if (yesterdayEntry == null || yesterdayEntry.spent.compareTo(BigDecimal("250.00")) != 0) {
            fail(
                "BUG CONFIRMED [BudgetHistory DAILY prevEnd==prevStart]: " +
                    "Yesterday spent=${yesterdayEntry?.spent} (expected 250.00); " +
                    "range=${yesterdayEntry?.startDate}..${yesterdayEntry?.endDate}"
            )
        }
    }

    // ─── BUG 17: BudgetHistoryViewModel caps percentUsed at 1.1f (250% shows 110%) ───
    @Test
    fun bug17_budgetHistoryPercentUsed_clampedTo110Percent(): Unit = runBlocking {
        val today = LocalDate.now()
        val budgetId = budgetRepository.insertBudget(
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
        val accId = seedAccount("HDFC", "1111", "10000.00", "INR")
        addTransactionUseCase.execute(
            amount = BigDecimal("2500.00"),
            merchant = "Electronics",
            category = "Shopping",
            type = TransactionType.EXPENSE,
            date = today.atTime(12, 0),
            bankName = "HDFC",
            accountLast4 = "1111",
            currency = "INR",
            sourceAccountId = accId,
            createSubscription = false
        )

        val historyVm = BudgetHistoryViewModel(budgetRepository)
        historyVm.loadBudgetHistory(budgetId)
        delay(600)

        val current = historyVm.uiState.value.periods.first()
        val shownPct = (current.percentUsed * 100).toInt()
        if (shownPct != 250) {
            fail(
                "BUG CONFIRMED [BudgetHistory percentUsed clamped]: " +
                    "Spent 2500 / 1000 = 250%, but History displays ${shownPct}% (percentUsed=${current.percentUsed})!"
            )
        }
    }

    // ─── BUG 18: BudgetRepository.daysRemaining wrong on second-to-last day & daily spendingPerDay=0 ───
    @Test
    fun bug18_budgetDaysRemainingAndDailyAverage_offByOne(): Unit = runBlocking {
        val today = LocalDate.now()
        val tomorrow = today.plusDays(1)
        val budgetId = budgetRepository.insertBudget(
            BudgetEntity(
                name = "2-Day Trip",
                amount = BigDecimal("1000.00"),
                currency = "INR",
                budgetType = BudgetType.EXPENSE,
                periodType = BudgetPeriod.CUSTOM,
                year = today.year,
                month = today.monthValue,
                startDate = today.atStartOfDay(),
                endDate = tomorrow.atTime(LocalTime.MAX),
                isActive = true
            )
        )
        val res = budgetRepository.getBudgetWithSpending(budgetRepository.getBudgetById(budgetId)!!)
        if (res.daysRemaining != 2) {
            fail(
                "BUG CONFIRMED [BudgetRepository.daysRemaining]: " +
                    "Budget covers today + tomorrow (2 calendar days), but daysRemaining=${res.daysRemaining} " +
                    "(doubles recommendedDailySpending=${res.recommendedDailySpending})!"
            )
        }
    }

    // ─── BUG 19: Analytics silently drops TRANSFER when combined with EXPENSE ───
    @Test
    fun bug19_analyticsExpensePlusTransfer_silentlyDropsTransfers(): Unit = runBlocking {
        val hdfcId = seedAccount("HDFC", "1111", "20000.00", "INR")
        val iciciId = seedAccount("ICICI", "2222", "5000.00", "INR")
        addTransactionUseCase.execute(
            amount = BigDecimal("1000.00"),
            merchant = "Swiggy",
            category = "Food",
            type = TransactionType.EXPENSE,
            date = LocalDateTime.now(),
            bankName = "HDFC",
            accountLast4 = "1111",
            currency = "INR",
            sourceAccountId = hdfcId,
            createSubscription = false
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("5000.00"),
            merchant = "Transfer to ICICI",
            category = "Transfer",
            type = TransactionType.TRANSFER,
            date = LocalDateTime.now(),
            bankName = "HDFC",
            accountLast4 = "1111",
            currency = "INR",
            sourceAccountId = hdfcId,
            targetAccountBankName = "ICICI",
            targetAccountLast4 = "2222",
            createSubscription = false
        )

        val vm = newAnalyticsVm()
        vm.selectPeriod(TimePeriod.THIS_MONTH)
        // EXPENSE is selected by default; toggling TRANSFER selects EXPENSE + TRANSFER
        vm.toggleTransactionTypeFilter(TransactionTypeFilter.TRANSFER)
        delay(600)

        val state = vm.uiState.value
        val hasTransferCategory = state.categoryBreakdown.any { it.name.equals("Transfer", ignoreCase = true) }
        if (!hasTransferCategory || state.transactionCount < 2) {
            fail(
                "BUG CONFIRMED [Analytics EXPENSE+TRANSFER drops transfers]: " +
                    "Explicitly selected EXPENSE + TRANSFER, but transactionCount=${state.transactionCount}, " +
                    "total=${state.totalSpending}, categories=${state.categoryBreakdown.map { it.name }}"
            )
        }
    }

    // ─── BUG 20: Analytics Net Cash Flow heatmap hides all negative days (maxDailyAmount stays 0) ───
    @Test
    fun bug20_analyticsAllFilterWithOnlyExpenses_heatmapAndBarsBlank(): Unit = runBlocking {
        val hdfcId = seedAccount("HDFC", "1111", "20000.00", "INR")
        addTransactionUseCase.execute(
            amount = BigDecimal("5000.00"),
            merchant = "Rent",
            category = "Housing",
            type = TransactionType.EXPENSE,
            date = LocalDateTime.now(),
            bankName = "HDFC",
            accountLast4 = "1111",
            currency = "INR",
            sourceAccountId = hdfcId,
            createSubscription = false
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("1000.00"),
            merchant = "Salary",
            category = "Salary",
            type = TransactionType.INCOME,
            date = LocalDateTime.now().minusDays(1),
            bankName = "HDFC",
            accountLast4 = "1111",
            currency = "INR",
            sourceAccountId = hdfcId,
            createSubscription = false
        )

        val vm = newAnalyticsVm()
        vm.selectPeriod(TimePeriod.THIS_MONTH)
        vm.toggleTransactionTypeFilter(TransactionTypeFilter.ALL)
        delay(600)

        val state = vm.uiState.value
        val todayIntensity = state.heatmapIntensity[LocalDate.now()] ?: -1f
        val barTodayValue = state.chartBars.lastOrNull()?.value
        if (todayIntensity <= 0f) {
            fail(
                "BUG CONFIRMED [Analytics Net Cash Flow heatmap & bar chart]: " +
                    "Today has ₹5,000 net outflow (barValue=$barTodayValue), " +
                    "but heatmap intensity=$todayIntensity (invisible!) and VittifyBarChart clamps negative bars to 0 height!"
            )
        }
    }

    // ─── BUG 21: Home monthly breakdown omits Credit Card CREDIT & INVESTMENT ───
    @Test
    fun bug21_homeMonthlyBreakdown_omitsCreditAndInvestment(): Unit = runBlocking {
        val savingsId = seedAccount("HDFC", "1111", "50000.00", "INR", isCreditCard = false)
        val ccId = seedAccount("ICICI CC", "2222", "0.00", "INR", isCreditCard = true)
        addTransactionUseCase.execute(
            amount = BigDecimal("10000.00"),
            merchant = "Apple Store",
            category = "Shopping",
            type = TransactionType.CREDIT,
            date = LocalDateTime.now(),
            bankName = "ICICI CC",
            accountLast4 = "2222",
            currency = "INR",
            sourceAccountId = ccId,
            createSubscription = false
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("5000.00"),
            merchant = "Zerodha SIP",
            category = "Investment",
            type = TransactionType.INVESTMENT,
            date = LocalDateTime.now(),
            bankName = "HDFC",
            accountLast4 = "1111",
            currency = "INR",
            sourceAccountId = savingsId,
            createSubscription = false
        )

        val breakdown = transactionRepository.getCurrentMonthBreakdownByCurrency().first()["INR"]
        if (breakdown == null || breakdown.expenses.compareTo(BigDecimal("15000.00")) != 0) {
            fail(
                "BUG CONFIRMED [Home monthly breakdown omits CREDIT & INVESTMENT]: " +
                    "Spent ₹10,000 on CC (CREDIT) + ₹5,000 INVESTMENT, " +
                    "but Home monthly expenses=${breakdown?.expenses ?: BigDecimal.ZERO} (expected 15000.00)!"
            )
        }
    }

    // ─── BUG 22: Home Net Worth balanceHistory includes hidden accounts ───
    @Test
    fun bug22_homeNetWorthHistory_includesHiddenAccountTransactions(): Unit = runBlocking {
        val visibleId = seedAccount("HDFC", "1111", "100000.00", "INR")
        val hiddenId = seedAccount("Secret", "9999", "50000.00", "INR")
        context.getSharedPreferences("account_prefs", Context.MODE_PRIVATE)
            .edit().putStringSet("hidden_accounts", setOf("Secret_9999")).commit()

        addTransactionUseCase.execute(
            amount = BigDecimal("50000.00"),
            merchant = "Bonus",
            category = "Salary",
            type = TransactionType.INCOME,
            date = LocalDateTime.now().minusDays(3),
            bankName = "Secret",
            accountLast4 = "9999",
            currency = "INR",
            sourceAccountId = hiddenId,
            createSubscription = false
        )

        val homeVm = newHomeVm()
        delay(800)

        val state = homeVm.uiState.value
        val earliestPoint = state.balanceHistory.firstOrNull()?.value
        if (earliestPoint != null && earliestPoint.compareTo(state.totalBalance) != 0) {
            fail(
                "BUG CONFIRMED [Home Net Worth history includes hidden accounts]: " +
                    "Visible totalBalance=${state.totalBalance}, hidden account had ₹50,000 INCOME 3 days ago, " +
                    "causing history start point=$earliestPoint instead of ${state.totalBalance}!"
            )
        }
    }

    // ─── BUG 23: SubscriptionUtils custom_7_day != weekly ───
    @Test
    fun bug23_subscriptionUtils_custom7DayDiffersFromWeekly(): Unit = runBlocking {
        val amount = BigDecimal("100.00")
        val weekly = SubscriptionUtils.monthlyEquivalent(amount, "weekly")
        val every7Days = SubscriptionUtils.monthlyEquivalent(amount, "custom_7_day")
        if (weekly.compareTo(every7Days) != 0) {
            fail(
                "BUG CONFIRMED [SubscriptionUtils custom_7_day vs weekly]: " +
                    "weekly=$weekly/mo vs custom_7_day=$every7Days/mo for identical 7-day ₹100 billing!"
            )
        }
    }

    // ─── BUG 24: ManageAccountsScreen Merge "SUM" option previews FX total & passes null (no fake expense) ───
    @Test
    fun bug24_mergeAccountsUiSum_undoesFxAndCreatesFakeExpense(): Unit = runBlocking {
        seedRate("USD", "INR", "85.00")
        val inrId = seedAccount("HDFC", "1111", "10000.00", "INR")
        val usdId = seedAccount("Chase", "2222", "100.00", "USD")

        val inr = accountBalanceRepository.getAccountById(inrId)!!
        val usd = accountBalanceRepository.getAccountById(usdId)!!

        val vm = newManageAccountsVm()
        delay(300)
        // Matches fixed ManageAccountsScreen.kt: preview uses previewMergedBalance, SUM passes newBalance = null
        val preview = vm.previewMergedBalance(inr, listOf(usd))
        vm.mergeAccounts(targetAccount = inr, sourceAccounts = listOf(usd), newBalance = null)
        delay(600)

        val merged = accountBalanceRepository.getAccountById(inrId)!!
        val fakeCorrection = transactionRepository.getTransactionsForAccount(inrId, "HDFC", "1111")
            .find { it.merchantName == "Merge Correction" }
        if (preview.compareTo(BigDecimal("18500.00")) != 0 ||
            merged.balance.compareTo(BigDecimal("18500.00")) != 0 ||
            fakeCorrection != null
        ) {
            fail(
                "BUG CONFIRMED [Merge Accounts UI SUM]: preview=$preview, balance=${merged.balance} " +
                    "(expected 18500.00), fakeCorrection=$fakeCorrection"
            )
        }
    }
}
