package com.reddy.vittify.bughunt

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.reddy.parser.core.ParsedTransaction
import com.reddy.parser.core.TransactionType as ParserTransactionType
import com.reddy.vittify.data.ai.AiPreferencesRepository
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
import com.reddy.vittify.data.manager.SmsTransactionProcessor
import com.reddy.vittify.data.nlp.ReceiptTransactionParser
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
import com.reddy.vittify.data.service.AttachmentService
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.domain.model.BalanceCalculator
import com.reddy.vittify.domain.model.rule.ActionType
import com.reddy.vittify.domain.model.rule.ConditionOperator
import com.reddy.vittify.domain.model.rule.RuleAction
import com.reddy.vittify.domain.model.rule.RuleCondition
import com.reddy.vittify.domain.model.rule.TransactionField
import com.reddy.vittify.domain.model.rule.TransactionRule
import com.reddy.vittify.domain.repository.RuleRepository
import com.reddy.vittify.domain.service.TransactionBalanceService
import com.reddy.vittify.domain.usecase.AddTransactionUseCase
import com.reddy.vittify.domain.usecase.ApplyRulesToPastTransactionsUseCase
import com.reddy.vittify.presentation.ui.features.accounts.AccountAuditViewModel
import com.reddy.vittify.presentation.ui.features.accounts.ManageAccountsViewModel
import com.reddy.vittify.presentation.ui.features.transactions.TransactionDetailViewModel
import com.reddy.vittify.presentation.ui.features.transactions.TransactionsViewModel
import com.reddy.vittify.receiver.NotificationActionReceiver
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Emulator bug-hunting suite targeting business logic, transaction lifecycle,
 * balance integrity, and audit/sanitization invariants against live Room + Hilt on emulator.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class BusinessLogicTransactionAuditBugHuntTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject lateinit var database: VittifyDatabase
    @Inject lateinit var transactionRepository: TransactionRepository
    @Inject lateinit var accountBalanceRepository: AccountBalanceRepository
    @Inject lateinit var dataSanitizationRepository: DataSanitizationRepository
    @Inject lateinit var budgetRepository: BudgetRepository
    @Inject lateinit var subscriptionRepository: SubscriptionRepository
    @Inject lateinit var ruleRepository: RuleRepository
    @Inject lateinit var addTransactionUseCase: AddTransactionUseCase
    @Inject lateinit var applyRulesToPastTransactionsUseCase: ApplyRulesToPastTransactionsUseCase
    @Inject lateinit var smsTransactionProcessor: SmsTransactionProcessor
    @Inject lateinit var transactionBalanceService: TransactionBalanceService
    @Inject lateinit var currencyConversionService: CurrencyConversionService
    @Inject lateinit var currencyRepository: CurrencyRepository
    @Inject lateinit var userPreferencesRepository: UserPreferencesRepository
    @Inject lateinit var p2pPreferences: P2pSyncPreferencesRepository
    @Inject lateinit var cardRepository: CardRepository
    @Inject lateinit var categoryRepository: CategoryRepository
    @Inject lateinit var subcategoryRepository: SubcategoryRepository
    @Inject lateinit var merchantMappingRepository: MerchantMappingRepository
    @Inject lateinit var receiptTransactionParser: ReceiptTransactionParser
    @Inject lateinit var aiPreferencesRepository: AiPreferencesRepository
    @Inject lateinit var attachmentService: AttachmentService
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

    private fun recordProof(bugId: String, details: String) {
        Log.e("VittifyBugHuntReport", "[$bugId] $details")
        BugHuntTestHarness.writeReportFile("proof_${bugId}.txt", "[$bugId]\n$details\n", context)
    }

    private suspend fun waitUntil(timeoutMs: Long = 5000L, predicate: suspend () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (predicate()) return
            delay(50)
        }
    }

    @Test
    fun bug01_bulkDeleteTransactions_doubleRevertsAccountBalance() = runBlocking {
        val account = AccountBalanceEntity(
            id = "acc-bulk-del",
            bankName = "HDFC Bank",
            accountLast4 = "1111",
            balance = BigDecimal("1000.00"),
            currency = "INR"
        )
        accountBalanceRepository.insertBalance(account)

        val txId = addTransactionUseCase.execute(
            amount = BigDecimal("200.00"),
            merchant = "Coffee Shop",
            category = "Food & Drinks",
            type = TransactionType.EXPENSE,
            date = LocalDateTime.now(),
            bankName = "HDFC Bank",
            accountLast4 = "1111",
            sourceAccountId = account.id
        )
        val afterAdd = accountBalanceRepository.getAccountById(account.id)!!.balance
        assertEquals(0, BigDecimal("800.00").compareTo(afterAdd))

        val insertedTx = transactionRepository.getTransactionById(txId)!!
        transactionRepository.deleteTransactions(listOf(insertedTx), hardDelete = false)

        val afterBulkDelete = accountBalanceRepository.getAccountById(account.id)!!.balance
        recordProof(
            "BUG_01_BULK_DELETE_DOUBLE_REVERT",
            "Start=1000.00, Expense=200.00 -> AfterAdd=$afterAdd, AfterBulkDelete=$afterBulkDelete (Expected=1000.00)"
        )
        assertEquals(
            "Bulk delete double-reverted balance: expected 1000.00 but got $afterBulkDelete",
            0,
            BigDecimal("1000.00").compareTo(afterBulkDelete)
        )
    }

    @Test
    fun bug02_duplicateTransaction_neverUpdatesAccountBalanceAndCorruptsAudit() = runBlocking {
        val account = AccountBalanceEntity(
            id = "acc-dup-tx",
            bankName = "ICICI Bank",
            accountLast4 = "2222",
            balance = BigDecimal.ZERO,
            currency = "INR"
        )
        accountBalanceRepository.insertBalance(account)

        addTransactionUseCase.execute(
            amount = BigDecimal("5000.00"),
            merchant = "Initial Balance",
            category = "Balance Correction",
            type = TransactionType.INCOME,
            date = LocalDateTime.now().minusDays(1),
            bankName = "ICICI Bank",
            accountLast4 = "2222",
            sourceAccountId = account.id
        )
        val expenseId = addTransactionUseCase.execute(
            amount = BigDecimal("500.00"),
            merchant = "Swiggy",
            category = "Food & Drinks",
            type = TransactionType.EXPENSE,
            date = LocalDateTime.now(),
            bankName = "ICICI Bank",
            accountLast4 = "2222",
            sourceAccountId = account.id
        )
        val originalTx = transactionRepository.getTransactionById(expenseId)!!
        val balanceBeforeDup = accountBalanceRepository.getAccountById(account.id)!!.balance
        assertEquals(0, BigDecimal("4500.00").compareTo(balanceBeforeDup))

        val transactionsVm = TransactionsViewModel(
            transactionRepository = transactionRepository,
            categoryRepository = categoryRepository,
            subcategoryRepository = subcategoryRepository,
            accountBalanceRepository = accountBalanceRepository,
            currencyRepository = currencyRepository,
            currencyConversionService = currencyConversionService,
            p2pPreferences = p2pPreferences,
            tagRepository = tagRepository,
            savedStateHandle = SavedStateHandle(),
            context = context
        )
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            transactionsVm.duplicateTransaction(originalTx)
        }
        waitUntil { transactionRepository.getAllTransactions().first().size == 3 }
        delay(300)

        val balanceAfterDup = accountBalanceRepository.getAccountById(account.id)!!.balance
        val audit = dataSanitizationRepository.runFullAudit(
            myDeviceId = p2pPreferences.getDeviceId(),
            partnerUserId = null,
            pairedDeviceIds = emptySet(),
            hiddenAccountKeys = emptySet()
        )
        val disc = audit.accounts.discrepancies.firstOrNull { it.account.id == account.id }

        recordProof(
            "BUG_02_DUPLICATE_NO_BALANCE_UPDATE",
            "TxCount=${transactionRepository.getAllTransactions().first().size}, BalanceBeforeDup=$balanceBeforeDup, " +
                "BalanceAfterDup=$balanceAfterDup (Expected=4000.00), AuditExpected=${disc?.expectedBalance}, Discrepancy=${disc?.discrepancy}"
        )
        assertEquals(
            "Duplicate transaction failed to deduct 500.00 from account balance: expected 4000.00, got $balanceAfterDup",
            0,
            BigDecimal("4000.00").compareTo(balanceAfterDup)
        )
    }

    @Test
    fun bug03_dataSanitizationAutoDeduplicateAndDelete_corruptsAccountBalance() = runBlocking {
        val account = AccountBalanceEntity(
            id = "acc-sanit-dedup",
            bankName = "Axis Bank",
            accountLast4 = "3333",
            balance = BigDecimal.ZERO,
            currency = "INR"
        )
        accountBalanceRepository.insertBalance(account)

        addTransactionUseCase.execute(
            amount = BigDecimal("2000.00"),
            merchant = "Initial Balance",
            category = "Balance Correction",
            type = TransactionType.INCOME,
            date = LocalDateTime.now().minusHours(2),
            bankName = "Axis Bank",
            accountLast4 = "3333",
            sourceAccountId = account.id
        )
        val now = LocalDateTime.now()
        addTransactionUseCase.execute(
            amount = BigDecimal("300.00"),
            merchant = "Uber",
            category = "Transport",
            type = TransactionType.EXPENSE,
            date = now,
            bankName = "Axis Bank",
            accountLast4 = "3333",
            sourceAccountId = account.id
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("300.00"),
            merchant = "Uber",
            category = "Transport",
            type = TransactionType.EXPENSE,
            date = now.plusSeconds(10),
            bankName = "Axis Bank",
            accountLast4 = "3333",
            sourceAccountId = account.id
        )

        val preAudit = dataSanitizationRepository.runFullAudit(
            myDeviceId = p2pPreferences.getDeviceId(),
            partnerUserId = null,
            pairedDeviceIds = emptySet(),
            hiddenAccountKeys = emptySet()
        )
        assertTrue("Pre-dedup audit should be healthy", preAudit.accounts.discrepancies.isEmpty())
        assertEquals(1, preAudit.transactions.duplicateGroups.size)

        val res = dataSanitizationRepository.autoDeduplicateAll(preAudit.transactions.duplicateGroups)
        assertTrue(res.success)

        val balanceAfterDedup = accountBalanceRepository.getAccountById(account.id)!!.balance
        val postAudit = dataSanitizationRepository.runFullAudit(
            myDeviceId = p2pPreferences.getDeviceId(),
            partnerUserId = null,
            pairedDeviceIds = emptySet(),
            hiddenAccountKeys = emptySet()
        )
        val disc = postAudit.accounts.discrepancies.firstOrNull { it.account.id == account.id }

        recordProof(
            "BUG_03_SANITIZATION_DEDUP_BALANCE_CORRUPTION",
            "PreBalance=1400.00, AfterAutoDeduplicate=$balanceAfterDedup (Expected=1700.00), " +
                "PostAuditDiscrepancy=${disc?.discrepancy}, PostAuditExpected=${disc?.expectedBalance}"
        )
        assertEquals(
            "autoDeduplicateAll deleted transaction without reverting balance: expected 1700.00, got $balanceAfterDedup",
            0,
            BigDecimal("1700.00").compareTo(balanceAfterDedup)
        )
    }

    @Test
    fun bug04_transferViaAddTransactionUseCase_ignoresTargetBankAndMisroutesWhenLast4Shared() = runBlocking {
        val hdfc = AccountBalanceEntity(
            id = "acc-hdfc-src",
            bankName = "HDFC Bank",
            accountLast4 = "4444",
            balance = BigDecimal("10000.00"),
            currency = "INR"
        )
        val sbi = AccountBalanceEntity(
            id = "acc-sbi-5555",
            bankName = "State Bank of India",
            accountLast4 = "5555",
            balance = BigDecimal("1000.00"),
            isCreditCard = false,
            currency = "INR"
        )
        val iciciCard = AccountBalanceEntity(
            id = "acc-icici-5555",
            bankName = "ICICI Bank",
            accountLast4 = "5555",
            balance = BigDecimal("2000.00"),
            isCreditCard = true,
            currency = "INR"
        )
        accountBalanceRepository.insertBalance(hdfc)
        accountBalanceRepository.insertBalance(sbi)
        accountBalanceRepository.insertBalance(iciciCard)

        val txId = addTransactionUseCase.execute(
            amount = BigDecimal("500.00"),
            merchant = "Credit Card Settlement",
            category = "Credit Card Payment",
            type = TransactionType.TRANSFER,
            date = LocalDateTime.now(),
            bankName = hdfc.bankName,
            accountLast4 = hdfc.accountLast4,
            currency = hdfc.currency,
            sourceAccountId = hdfc.id,
            targetAccountBankName = iciciCard.bankName,
            targetAccountLast4 = iciciCard.accountLast4,
            createSubscription = false
        )

        val savedTx = transactionRepository.getTransactionById(txId)!!
        val hdfcAfter = accountBalanceRepository.getAccountById(hdfc.id)!!.balance
        val sbiAfter = accountBalanceRepository.getAccountById(sbi.id)!!.balance
        val iciciAfter = accountBalanceRepository.getAccountById(iciciCard.id)!!.balance

        recordProof(
            "BUG_04_TRANSFER_MISROUTED_SHARED_LAST4",
            "fromAccountId=${savedTx.fromAccountId}, toAccountId=${savedTx.toAccountId}, " +
                "HDFC=$hdfcAfter (Exp 9500), SBI=$sbiAfter (Exp 1000), ICICI_CC=$iciciAfter (Exp 1500)"
        )
        assertEquals(
            "Transfer misrouted: expected ICICI CC debt=1500.00 and SBI=1000.00, got ICICI=$iciciAfter, SBI=$sbiAfter (toAccountId=${savedTx.toAccountId})",
            0,
            BigDecimal("1500.00").compareTo(iciciAfter)
        )
    }

    @Test
    fun bug05a_balanceCalculatorAudit_ignoresForeignCurrencyConversion() = runBlocking {
        database.exchangeRateDao().upsertCustomRate(
            ExchangeRateEntity(
                fromCurrency = "USD",
                toCurrency = "INR",
                rate = BigDecimal("85.00"),
                provider = "custom",
                updatedAt = LocalDateTime.now(),
                expiresAt = LocalDateTime.now().plusDays(30),
                isCustom = true
            )
        )
        val account = AccountBalanceEntity(
            id = "acc-fx-audit",
            bankName = "HDFC Bank",
            accountLast4 = "6666",
            balance = BigDecimal.ZERO,
            currency = "INR"
        )
        accountBalanceRepository.insertBalance(account)

        addTransactionUseCase.execute(
            amount = BigDecimal("10000.00"),
            merchant = "Initial Balance",
            category = "Balance Correction",
            type = TransactionType.INCOME,
            date = LocalDateTime.now().minusDays(1),
            bankName = "HDFC Bank",
            accountLast4 = "6666",
            currency = "INR",
            sourceAccountId = account.id
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("10.00"),
            merchant = "GitHub",
            category = "Software",
            type = TransactionType.EXPENSE,
            date = LocalDateTime.now(),
            bankName = "HDFC Bank",
            accountLast4 = "6666",
            currency = "USD",
            sourceAccountId = account.id
        )

        val actualBalance = accountBalanceRepository.getAccountById(account.id)!!.balance
        val audit = dataSanitizationRepository.runFullAudit(
            myDeviceId = p2pPreferences.getDeviceId(),
            partnerUserId = null,
            pairedDeviceIds = emptySet(),
            hiddenAccountKeys = emptySet()
        )
        val disc = audit.accounts.discrepancies.firstOrNull { it.account.id == account.id }

        recordProof(
            "BUG_05A_AUDIT_FOREIGN_CURRENCY_DISCREPANCY",
            "ActualBalance=$actualBalance (10000 - 10*85 = 9150.00), " +
                "AuditExpected=${disc?.expectedBalance}, AuditDiscrepancy=${disc?.discrepancy}"
        )
        assertTrue(
            "Audit falsely flagged discrepancy ($disc) because BalanceCalculator failed to convert USD->INR",
            audit.accounts.discrepancies.none { it.account.id == account.id }
        )
    }

    @Test
    fun bug05b_creditCardAudit_misclassifiesCreditTypeInBreakdownVsExpectedDebt() = runBlocking {
        val cc = AccountBalanceEntity(
            id = "acc-cc-credit-type",
            bankName = "HDFC Bank",
            accountLast4 = "6767",
            balance = BigDecimal.ZERO,
            isCreditCard = true,
            currency = "INR"
        )
        accountBalanceRepository.insertBalance(cc)

        addTransactionUseCase.execute(
            amount = BigDecimal("1000.00"),
            merchant = "CC Charge",
            category = "Credit Bill",
            type = TransactionType.CREDIT,
            date = LocalDateTime.now(),
            bankName = cc.bankName,
            accountLast4 = cc.accountLast4,
            sourceAccountId = cc.id
        )

        val updatedCc = accountBalanceRepository.getAccountById(cc.id)!!
        val txns = transactionRepository.getTransactionsForAccount(cc.id, cc.bankName, cc.accountLast4)
        val summary = BalanceCalculator.computeAccountAudit(updatedCc, txns)

        recordProof(
            "BUG_05B_CC_AUDIT_CREDIT_TYPE_CONTRADICTION",
            "CC ActualBalance=${updatedCc.balance}, ExpectedDebt=${summary.expectedBalance}, " +
                "TotalIncome(labeled Total Payments -)=${summary.totalIncome}, TotalExpenses(labeled Total Spends +)=${summary.totalExpenses}"
        )
        assertTrue(
            "For CC with CREDIT txn increasing debt to +1000, computeAccountAudit put it in totalIncome=${summary.totalIncome} (shown as Total Payments -1000!) instead of totalExpenses=${summary.totalExpenses}",
            summary.totalIncome.compareTo(BigDecimal.ZERO) == 0 && summary.totalExpenses.compareTo(BigDecimal("1000.00")) == 0
        )
    }

    @Test
    fun bug06_backdatedTransactionBeforeBalanceAfterAnchor_corruptsBalanceAndAudit() = runBlocking {
        val t1 = LocalDateTime.now()
        val t0 = t1.minusDays(2)

        val account = AccountBalanceEntity(
            id = "acc-backdate",
            bankName = "Kotak Bank",
            accountLast4 = "7777",
            balance = BigDecimal("9500.00"),
            currency = "INR"
        )
        accountBalanceRepository.insertBalance(account)

        transactionRepository.insertTransaction(
            TransactionEntity(
                accountId = account.id,
                amount = BigDecimal("500.00"),
                merchantName = "Amazon",
                category = "Shopping",
                transactionType = TransactionType.EXPENSE,
                dateTime = t1,
                fromAccount = "7777",
                balanceAfter = BigDecimal("9500.00"),
                uuid = UUID.randomUUID().toString()
            )
        )

        // Backdated expense at t0 < t1
        addTransactionUseCase.execute(
            amount = BigDecimal("200.00"),
            merchant = "Bakery",
            category = "Food & Drinks",
            type = TransactionType.EXPENSE,
            date = t0,
            bankName = "Kotak Bank",
            accountLast4 = "7777",
            sourceAccountId = account.id
        )

        val balanceAfterBackdate = accountBalanceRepository.getAccountById(account.id)!!.balance
        val audit = dataSanitizationRepository.runFullAudit(
            myDeviceId = p2pPreferences.getDeviceId(),
            partnerUserId = null,
            pairedDeviceIds = emptySet(),
            hiddenAccountKeys = emptySet()
        )
        val disc = audit.accounts.discrepancies.firstOrNull { it.account.id == account.id }

        recordProof(
            "BUG_06_BACKDATED_TXN_ANCHOR_DISCREPANCY",
            "ActualBalance=$balanceAfterBackdate, AuditExpected=${disc?.expectedBalance}, Discrepancy=${disc?.discrepancy}"
        )
        assertTrue(
            "Backdated transaction before balanceAfter anchor created discrepancy: actual=$balanceAfterBackdate, expected=${disc?.expectedBalance}, discrepancy=${disc?.discrepancy}",
            disc == null
        )
    }

    @Test
    fun bug07_duplicateDetection_flagsDifferentCurrencyAndAccountTransactions() = runBlocking {
        val accUsd = AccountBalanceEntity(
            id = "acc-usd-1",
            bankName = "Chase",
            accountLast4 = "1001",
            balance = BigDecimal("1000.00"),
            currency = "USD"
        )
        val accInr = AccountBalanceEntity(
            id = "acc-inr-2",
            bankName = "HDFC Bank",
            accountLast4 = "1002",
            balance = BigDecimal("1000.00"),
            currency = "INR"
        )
        accountBalanceRepository.insertBalance(accUsd)
        accountBalanceRepository.insertBalance(accInr)

        val now = LocalDateTime.now()
        addTransactionUseCase.execute(
            amount = BigDecimal("100.00"),
            merchant = "Uber",
            category = "Transport",
            type = TransactionType.EXPENSE,
            date = now,
            bankName = "Chase",
            accountLast4 = "1001",
            currency = "USD",
            sourceAccountId = accUsd.id
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("100.00"),
            merchant = "Uber",
            category = "Transport",
            type = TransactionType.EXPENSE,
            date = now.plusSeconds(20),
            bankName = "HDFC Bank",
            accountLast4 = "1002",
            currency = "INR",
            sourceAccountId = accInr.id
        )

        val audit = dataSanitizationRepository.runFullAudit(
            myDeviceId = p2pPreferences.getDeviceId(),
            partnerUserId = null,
            pairedDeviceIds = emptySet(),
            hiddenAccountKeys = emptySet()
        )
        recordProof(
            "BUG_07_FALSE_DUPLICATE_DIFF_CURRENCY_ACCOUNT",
            "DuplicateGroupsFound=${audit.transactions.duplicateGroups.size} for $100 USD (Chase) vs ₹100 INR (HDFC)"
        )
        assertEquals(
            "Different currency/account transactions ($100 USD vs ₹100 INR) falsely flagged as duplicates!",
            0,
            audit.transactions.duplicateGroups.size
        )
    }

    @Test
    fun bug08_applyRulesToPastTransactions_blockAndTypeChangeSkipBalanceUpdates() = runBlocking {
        val account = AccountBalanceEntity(
            id = "acc-rule-past",
            bankName = "Canara Bank",
            accountLast4 = "8888",
            balance = BigDecimal("1000.00"),
            currency = "INR"
        )
        accountBalanceRepository.insertBalance(account)

        val txId = addTransactionUseCase.execute(
            amount = BigDecimal("250.00"),
            merchant = "SpamMerchant",
            category = "Miscellaneous",
            type = TransactionType.EXPENSE,
            date = LocalDateTime.now(),
            bankName = "Canara Bank",
            accountLast4 = "8888",
            sourceAccountId = account.id
        )
        assertEquals(0, BigDecimal("750.00").compareTo(accountBalanceRepository.getAccountById(account.id)!!.balance))

        val blockRule = TransactionRule(
            id = "rule-block-spam",
            name = "Block Spam",
            conditions = listOf(
                RuleCondition(TransactionField.MERCHANT, ConditionOperator.CONTAINS, "SpamMerchant")
            ),
            actions = listOf(
                RuleAction(TransactionField.MERCHANT, ActionType.BLOCK, "")
            )
        )
        ruleRepository.insertRule(blockRule)
        val result = applyRulesToPastTransactionsUseCase.applyRuleToAllTransactions(blockRule)

        val txAfter = transactionRepository.getTransactionById(txId)!!
        val balanceAfter = accountBalanceRepository.getAccountById(account.id)!!.balance

        recordProof(
            "BUG_08_PAST_RULE_BLOCK_NO_BALANCE_REVERT",
            "RuleResult=$result, tx.isDeleted=${txAfter.isDeleted}, BalanceAfter=$balanceAfter (Expected=1000.00)"
        )
        assertTrue(txAfter.isDeleted)
        assertEquals(
            "Blocking past transaction via rule left balance at $balanceAfter instead of reverting to 1000.00",
            0,
            BigDecimal("1000.00").compareTo(balanceAfter)
        )
    }

    @Test
    fun bug09_smsProcessor_overwritesRuleAssignedAccountBackToSmsAccount() = runBlocking {
        val hdfc = AccountBalanceEntity(
            id = "acc-sms-hdfc",
            bankName = "HDFC Bank",
            accountLast4 = "1234",
            balance = BigDecimal("5000.00"),
            currency = "INR"
        )
        val cash = AccountBalanceEntity(
            id = "acc-sms-cash",
            bankName = "Cash",
            accountLast4 = "wallet",
            isWallet = true,
            balance = BigDecimal("1000.00"),
            currency = "INR"
        )
        accountBalanceRepository.insertBalance(hdfc)
        accountBalanceRepository.insertBalance(cash)

        val routeRule = TransactionRule(
            id = "rule-route-cash",
            name = "Route LocalShop to Cash",
            conditions = listOf(
                RuleCondition(TransactionField.MERCHANT, ConditionOperator.CONTAINS, "LocalShop")
            ),
            actions = listOf(
                RuleAction(TransactionField.ACCOUNT, ActionType.SET, "Cash|wallet")
            )
        )
        ruleRepository.insertRule(routeRule)

        val parsed = ParsedTransaction(
            amount = BigDecimal("100.00"),
            type = ParserTransactionType.EXPENSE,
            merchant = "LocalShop",
            reference = null,
            accountLast4 = "1234",
            balance = null,
            smsBody = "Rs.100 spent on HDFC Bank Card XX1234 at LocalShop",
            sender = "HDFCBK",
            timestamp = System.currentTimeMillis(),
            bankName = "HDFC Bank"
        )
        val procResult = smsTransactionProcessor.saveParsedTransaction(parsed, parsed.smsBody)
        assertTrue("SMS save should succeed: ${procResult.reason}", procResult.success)

        val savedTx = transactionRepository.getTransactionById(procResult.transactionId!!)!!
        val hdfcAfter = accountBalanceRepository.getAccountById(hdfc.id)!!.balance
        val cashAfter = accountBalanceRepository.getAccountById(cash.id)!!.balance

        recordProof(
            "BUG_09_SMS_OVERWRITES_RULE_ACCOUNT",
            "savedTx.accountId=${savedTx.accountId} (Expected=${cash.id}), " +
                "HDFC=$hdfcAfter (Exp 5000.00), Cash=$cashAfter (Exp 900.00)"
        )
        assertEquals(
            "SmsTransactionProcessor overwrote rule-assigned accountId=${cash.id} back to ${savedTx.accountId}",
            cash.id,
            savedTx.accountId
        )
    }

    @Test
    fun bug10_budgetSplitTransactionForeignCurrency_skipsItemConversion() = runBlocking {
        database.exchangeRateDao().upsertCustomRate(
            ExchangeRateEntity(
                fromCurrency = "USD",
                toCurrency = "INR",
                rate = BigDecimal("85.00"),
                provider = "custom",
                updatedAt = LocalDateTime.now(),
                expiresAt = LocalDateTime.now().plusDays(30),
                isCustom = true
            )
        )
        val now = LocalDateTime.now()
        val budgetId = budgetRepository.insertBudget(
            BudgetEntity(
                name = "Monthly INR Budget",
                amount = BigDecimal("10000.00"),
                year = now.year,
                month = now.monthValue,
                currency = "INR",
                startDate = now.withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0),
                endDate = now.plusDays(10),
                periodType = BudgetPeriod.MONTHLY,
                trackType = BudgetTrackType.ALL_TRANSACTIONS,
                budgetType = BudgetType.EXPENSE
            )
        )
        val budget = budgetRepository.getBudgetById(budgetId)!!

        val txId = transactionRepository.insertTransaction(
            TransactionEntity(
                amount = BigDecimal("100.00"),
                merchantName = "Target USA",
                category = "Split",
                transactionType = TransactionType.EXPENSE,
                dateTime = now,
                currency = "USD",
                uuid = UUID.randomUUID().toString()
            )
        )
        transactionRepository.insertTransactionItems(
            listOf(
                TransactionItemEntity(transactionId = txId, name = "Groceries", amount = BigDecimal("60.00"), category = "Food"),
                TransactionItemEntity(transactionId = txId, name = "Taxi", amount = BigDecimal("40.00"), category = "Travel")
            )
        )

        val spending = budgetRepository.getBudgetWithSpending(budget)
        recordProof(
            "BUG_10_BUDGET_FOREIGN_SPLIT_NO_CONVERSION",
            "USD split ($60 + $40 = $100 @ 85.00 INR/USD) -> Budget currentSpending=${spending.currentSpending} INR (Expected=8500.00)"
        )
        assertEquals(
            "BudgetRepository failed to convert split item amounts from USD to INR: expected 8500.00, got ${spending.currentSpending}",
            0,
            BigDecimal("8500.00").compareTo(spending.currentSpending)
        )
    }

    @Test
    fun bug11_editingNonRecurringTxn_hidesMatchingActiveSubscription() = runBlocking {
        val subId = subscriptionRepository.insertSubscription(
            SubscriptionEntity(
                merchantName = "Netflix",
                amount = BigDecimal("649.00"),
                nextPaymentDate = LocalDate.now().plusDays(15),
                state = SubscriptionState.ACTIVE,
                currency = "INR"
            )
        )
        val txId = addTransactionUseCase.execute(
            amount = BigDecimal("649.00"),
            merchant = "Netflix",
            category = "Miscellaneous",
            type = TransactionType.EXPENSE,
            date = LocalDateTime.now(),
            isRecurring = false,
            createSubscription = false
        )

        val detailVm = TransactionDetailViewModel(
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
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            detailVm.loadTransaction(txId)
        }
        waitUntil { detailVm.uiState.value.transaction?.id == txId }

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            detailVm.quickUpdateDate(LocalDate.now().minusDays(1))
        }
        waitUntil { transactionRepository.getTransactionById(txId)?.dateTime?.toLocalDate() == LocalDate.now().minusDays(1) }
        waitUntil { !detailVm.uiState.value.isSaving }
        delay(200)

        val subAfter = subscriptionRepository.getSubscriptionById(subId)!!
        recordProof(
            "BUG_11_EDIT_NON_RECURRING_HIDES_SUBSCRIPTION",
            "Subscription state after categorizing non-recurring Netflix txn = ${subAfter.state} (Expected=ACTIVE)"
        )
        assertEquals(
            "Categorizing a non-recurring transaction silently hid active subscription! State=${subAfter.state}",
            SubscriptionState.ACTIVE,
            subAfter.state
        )
    }

    @Test
    fun bug12_notificationDeleteAction_ignoresTransferBalanceReversal() = runBlocking {
        val src = AccountBalanceEntity(
            id = "acc-notif-src",
            bankName = "HDFC Bank",
            accountLast4 = "9001",
            balance = BigDecimal("5000.00"),
            currency = "INR"
        )
        val dst = AccountBalanceEntity(
            id = "acc-notif-dst",
            bankName = "SBI",
            accountLast4 = "9002",
            balance = BigDecimal("1000.00"),
            currency = "INR"
        )
        accountBalanceRepository.insertBalance(src)
        accountBalanceRepository.insertBalance(dst)

        val txId = addTransactionUseCase.execute(
            amount = BigDecimal("1000.00"),
            merchant = "Self Transfer",
            category = "Self Transfer",
            type = TransactionType.TRANSFER,
            date = LocalDateTime.now(),
            bankName = src.bankName,
            accountLast4 = src.accountLast4,
            sourceAccountId = src.id,
            targetAccountBankName = dst.bankName,
            targetAccountLast4 = dst.accountLast4
        )
        assertEquals(0, BigDecimal("4000.00").compareTo(accountBalanceRepository.getAccountById(src.id)!!.balance))
        assertEquals(0, BigDecimal("2000.00").compareTo(accountBalanceRepository.getAccountById(dst.id)!!.balance))

        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_DELETE_TRANSACTION
            putExtra(NotificationActionReceiver.EXTRA_TRANSACTION_ID, txId)
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, 9999)
        }
        context.sendBroadcast(intent)

        waitUntil { transactionRepository.getTransactionById(txId)?.isDeleted == true }
        delay(300)

        val srcAfter = accountBalanceRepository.getAccountById(src.id)!!.balance
        val dstAfter = accountBalanceRepository.getAccountById(dst.id)!!.balance

        recordProof(
            "BUG_12_NOTIFICATION_DELETE_TRANSFER_NO_REVERT",
            "After NotificationActionReceiver delete: Src=$srcAfter (Exp 5000.00), Dst=$dstAfter (Exp 1000.00)"
        )
        assertEquals(
            "Notification delete failed to revert transfer source balance: expected 5000.00, got $srcAfter",
            0,
            BigDecimal("5000.00").compareTo(srcAfter)
        )
    }

    @Test
    fun bug13_handleAccountDeletion_corruptsSurvivingAccountSharingLast4() = runBlocking {
        val hdfc = AccountBalanceEntity(
            id = "acc-del-hdfc",
            bankName = "HDFC Bank",
            accountLast4 = "1234",
            balance = BigDecimal("5000.00"),
            currency = "INR"
        )
        val icici = AccountBalanceEntity(
            id = "acc-keep-icici",
            bankName = "ICICI Bank",
            accountLast4 = "1234",
            balance = BigDecimal("3000.00"),
            currency = "INR"
        )
        val sbi = AccountBalanceEntity(
            id = "acc-keep-sbi",
            bankName = "SBI",
            accountLast4 = "5678",
            balance = BigDecimal("1000.00"),
            currency = "INR"
        )
        accountBalanceRepository.insertBalance(hdfc)
        accountBalanceRepository.insertBalance(icici)
        accountBalanceRepository.insertBalance(sbi)

        val iciciTransferId = transactionRepository.insertTransaction(
            TransactionEntity(
                accountId = icici.id,
                fromAccountId = icici.id,
                toAccountId = sbi.id,
                fromAccount = "1234",
                toAccount = "5678",
                amount = BigDecimal("500.00"),
                merchantName = "ICICI to SBI",
                category = "Self Transfer",
                transactionType = TransactionType.TRANSFER,
                dateTime = LocalDateTime.now(),
                uuid = UUID.randomUUID().toString()
            )
        )

        // Delete HDFC (1234), NOT ICICI (1234)
        transactionRepository.handleAccountDeletion(hdfc.bankName, hdfc.accountLast4, listOf(hdfc.id))
        accountBalanceRepository.deleteAccount(hdfc.bankName, hdfc.accountLast4)

        val iciciTxAfter = transactionRepository.getTransactionById(iciciTransferId)!!
        recordProof(
            "BUG_13_DELETE_ACCOUNT_CORRUPTS_SHARED_LAST4",
            "After deleting HDFC(1234), unrelated ICICI(1234)->SBI(5678) transfer became: " +
                "type=${iciciTxAfter.transactionType}, accountId=${iciciTxAfter.accountId}, desc=${iciciTxAfter.description}"
        )
        assertEquals(
            "Deleting HDFC(1234) mutated unrelated ICICI(1234)->SBI(5678) TRANSFER into ${iciciTxAfter.transactionType}!",
            TransactionType.TRANSFER,
            iciciTxAfter.transactionType
        )
    }

    @Test
    fun bug14_mergeAccountsWithNullNewBalance_leavesTargetBalanceOutOfSync() = runBlocking {
        val accA = AccountBalanceEntity(
            id = "acc-merge-a",
            bankName = "Bank A",
            accountLast4 = "1122",
            balance = BigDecimal.ZERO,
            currency = "INR"
        )
        val accB = AccountBalanceEntity(
            id = "acc-merge-b",
            bankName = "Bank B",
            accountLast4 = "3344",
            balance = BigDecimal.ZERO,
            currency = "INR"
        )
        accountBalanceRepository.insertBalance(accA)
        accountBalanceRepository.insertBalance(accB)

        addTransactionUseCase.execute(
            amount = BigDecimal("1000.00"),
            merchant = "Initial A",
            category = "Balance Correction",
            type = TransactionType.INCOME,
            date = LocalDateTime.now().minusHours(2),
            bankName = accA.bankName,
            accountLast4 = accA.accountLast4,
            sourceAccountId = accA.id
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("200.00"),
            merchant = "Coffee A",
            category = "Food",
            type = TransactionType.EXPENSE,
            date = LocalDateTime.now().minusHours(1),
            bankName = accA.bankName,
            accountLast4 = accA.accountLast4,
            sourceAccountId = accA.id
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("500.00"),
            merchant = "Initial B",
            category = "Balance Correction",
            type = TransactionType.INCOME,
            date = LocalDateTime.now(),
            bankName = accB.bankName,
            accountLast4 = accB.accountLast4,
            sourceAccountId = accB.id
        )

        val manageVm = ManageAccountsViewModel(
            context = context,
            accountBalanceRepository = accountBalanceRepository,
            cardRepository = cardRepository,
            transactionRepository = transactionRepository,
            userPreferencesRepository = userPreferencesRepository,
            addTransactionUseCase = addTransactionUseCase,
            p2pPreferences = p2pPreferences,
            currencyConversionService = currencyConversionService
        )
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            manageVm.mergeAccounts(accB, listOf(accA), newBalance = null)
        }
        waitUntil { accountBalanceRepository.getAccountById(accA.id) == null }
        delay(200)

        val targetAfter = accountBalanceRepository.getAccountById(accB.id)!!
        val audit = dataSanitizationRepository.runFullAudit(
            myDeviceId = p2pPreferences.getDeviceId(),
            partnerUserId = null,
            pairedDeviceIds = emptySet(),
            hiddenAccountKeys = emptySet()
        )
        val disc = audit.accounts.discrepancies.firstOrNull { it.account.id == accB.id }

        recordProof(
            "BUG_14_MERGE_ACCOUNTS_NULL_BALANCE_DISCREPANCY",
            "Merged BankA(800) into BankB(500) -> TargetBalance=${targetAfter.balance} (Expected=1300.00), " +
                "AuditExpected=${disc?.expectedBalance}, Discrepancy=${disc?.discrepancy}"
        )
        assertTrue(
            "mergeAccounts(newBalance=null) left target balance=${targetAfter.balance} while audit expects=${disc?.expectedBalance}",
            disc == null
        )
    }

    @Test
    fun bug15_auditOrphanCheckAndAccountQuery_leakTransfersAndMissOrphanedTransferEndpoints() = runBlocking {
        val hdfc = AccountBalanceEntity(
            id = "acc-q-hdfc",
            bankName = "HDFC Bank",
            accountLast4 = "4321",
            balance = BigDecimal("5000.00"),
            currency = "INR"
        )
        val icici = AccountBalanceEntity(
            id = "acc-q-icici",
            bankName = "ICICI Bank",
            accountLast4 = "4321",
            balance = BigDecimal("2000.00"),
            currency = "INR"
        )
        accountBalanceRepository.insertBalance(hdfc)
        accountBalanceRepository.insertBalance(icici)

        // Transfer from HDFC(4321) -> deleted/non-existent account("missing-acc-id", "9876")
        val transferId = transactionRepository.insertTransaction(
            TransactionEntity(
                accountId = null,
                fromAccountId = hdfc.id,
                toAccountId = "missing-acc-id",
                fromAccount = "4321",
                toAccount = "9876",
                amount = BigDecimal("700.00"),
                merchantName = "HDFC Transfer",
                category = "Self Transfer",
                transactionType = TransactionType.TRANSFER,
                dateTime = LocalDateTime.now(),
                uuid = UUID.randomUUID().toString()
            )
        )

        val iciciTxns = transactionRepository.getTransactionsForAccount(icici.id, icici.bankName, icici.accountLast4)
        val leakedToIcici = iciciTxns.any { it.id == transferId }

        val audit = dataSanitizationRepository.runFullAudit(
            myDeviceId = p2pPreferences.getDeviceId(),
            partnerUserId = null,
            pairedDeviceIds = emptySet(),
            hiddenAccountKeys = emptySet()
        )
        val detectedOrphan = audit.transactions.orphanedTransactions.any { it.id == transferId }

        recordProof(
            "BUG_15_ACCOUNT_QUERY_LEAK_AND_MISSED_ORPHAN",
            "HDFC(4321)->missing(9876) leaked into ICICI(4321) audit txns=$leakedToIcici, " +
                "DataSanitization detected orphaned endpoint=$detectedOrphan"
        )
        assertFalse("HDFC transfer leaked into ICICI's account transactions!", leakedToIcici)
        assertTrue("DataSanitization missed orphaned transfer destination toAccountId='missing-acc-id'!", detectedOrphan)
    }

    @Test
    fun bug16_dataSanitizationDeleteTransaction_bypassesBalanceReversal() = runBlocking {
        val account = AccountBalanceEntity(
            id = "acc-sanit-del-one",
            bankName = "HDFC Bank",
            accountLast4 = "2468",
            balance = BigDecimal.ZERO,
            currency = "INR"
        )
        accountBalanceRepository.insertBalance(account)

        addTransactionUseCase.execute(
            amount = BigDecimal("2000.00"),
            merchant = "Initial Balance",
            category = "Balance Correction",
            type = TransactionType.INCOME,
            date = LocalDateTime.now().minusDays(1),
            bankName = account.bankName,
            accountLast4 = account.accountLast4,
            sourceAccountId = account.id
        )
        val expenseId = addTransactionUseCase.execute(
            amount = BigDecimal("400.00"),
            merchant = "Bookstore",
            category = "Shopping",
            type = TransactionType.EXPENSE,
            date = LocalDateTime.now(),
            bankName = account.bankName,
            accountLast4 = account.accountLast4,
            sourceAccountId = account.id
        )
        assertEquals(0, BigDecimal("1600.00").compareTo(accountBalanceRepository.getAccountById(account.id)!!.balance))

        val res = dataSanitizationRepository.deleteTransaction(expenseId)
        assertTrue(res.success)

        val balanceAfter = accountBalanceRepository.getAccountById(account.id)!!.balance
        val audit = dataSanitizationRepository.runFullAudit(
            myDeviceId = p2pPreferences.getDeviceId(),
            partnerUserId = null,
            pairedDeviceIds = emptySet(),
            hiddenAccountKeys = emptySet()
        )
        val disc = audit.accounts.discrepancies.firstOrNull { it.account.id == account.id }

        recordProof(
            "BUG_16_SANITIZATION_DELETE_NO_BALANCE_REVERT",
            "After DataSanitizationRepository.deleteTransaction(400.00): ActualBalance=$balanceAfter (Expected=2000.00), " +
                "AuditExpected=${disc?.expectedBalance}, Discrepancy=${disc?.discrepancy}"
        )
        assertEquals(
            "DataSanitizationRepository.deleteTransaction bypassed balance reversal: expected 2000.00, got $balanceAfter",
            0,
            BigDecimal("2000.00").compareTo(balanceAfter)
        )
    }

    @Test
    fun bug17_notificationDeleteIncome_clampsNegativeBalanceToZero() = runBlocking {
        val account = AccountBalanceEntity(
            id = "acc-notif-clamp",
            bankName = "SBI",
            accountLast4 = "1357",
            balance = BigDecimal("100.00"),
            currency = "INR"
        )
        accountBalanceRepository.insertBalance(account)

        val incomeId = addTransactionUseCase.execute(
            amount = BigDecimal("500.00"),
            merchant = "Refund",
            category = "Income",
            type = TransactionType.INCOME,
            date = LocalDateTime.now(),
            bankName = account.bankName,
            accountLast4 = account.accountLast4,
            sourceAccountId = account.id
        )
        // Suppose user spent 550.00 afterward, leaving balance = 50.00
        addTransactionUseCase.execute(
            amount = BigDecimal("550.00"),
            merchant = "Groceries",
            category = "Food",
            type = TransactionType.EXPENSE,
            date = LocalDateTime.now().plusSeconds(5),
            bankName = account.bankName,
            accountLast4 = account.accountLast4,
            sourceAccountId = account.id
        )
        assertEquals(0, BigDecimal("50.00").compareTo(accountBalanceRepository.getAccountById(account.id)!!.balance))

        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_DELETE_TRANSACTION
            putExtra(NotificationActionReceiver.EXTRA_TRANSACTION_ID, incomeId)
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, 9998)
        }
        context.sendBroadcast(intent)

        waitUntil { transactionRepository.getTransactionById(incomeId)?.isDeleted == true }
        delay(300)

        val balanceAfter = accountBalanceRepository.getAccountById(account.id)!!.balance
        recordProof(
            "BUG_17_NOTIFICATION_DELETE_CLAMPS_TO_ZERO",
            "Balance before reverting +500 income = 50.00 -> After NotificationActionReceiver delete: Balance=$balanceAfter (Expected=-450.00)"
        )
        assertEquals(
            "NotificationActionReceiver clamped reverted balance to $balanceAfter instead of -450.00",
            0,
            BigDecimal("-450.00").compareTo(balanceAfter)
        )
    }
}
