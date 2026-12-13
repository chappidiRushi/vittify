package com.reddy.vittify.bughunt

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.reddy.vittify.data.backup.BackupConfiguration
import com.reddy.vittify.data.backup.BackupExporter
import com.reddy.vittify.data.backup.BackupImporter
import com.reddy.vittify.data.backup.ExportResult
import com.reddy.vittify.data.backup.ImportResult
import com.reddy.vittify.data.backup.ImportStrategy
import com.reddy.vittify.data.backup.SelectiveImportFilter
import com.reddy.vittify.data.backup.importwizard.ImportSource
import com.reddy.vittify.data.backup.importwizard.parsers.CashewSqliteParser
import com.reddy.vittify.data.backup.importwizard.parsers.CsvImportParser
import com.reddy.vittify.data.backup.importwizard.parsers.ExcelImportParser
import com.reddy.vittify.data.backup.importwizard.parsers.VittifyBackupParser
import com.reddy.vittify.data.backup.importwizard.templates.CsvTemplateGenerator
import com.reddy.vittify.data.backup.importwizard.templates.ExcelTemplateGenerator
import com.reddy.vittify.data.database.VittifyDatabase
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.BudgetCategoryLimitEntity
import com.reddy.vittify.data.database.entity.BudgetEntity
import com.reddy.vittify.data.database.entity.BudgetPeriod
import com.reddy.vittify.data.database.entity.BudgetTrackType
import com.reddy.vittify.data.database.entity.BudgetType
import com.reddy.vittify.data.database.entity.CardEntity
import com.reddy.vittify.data.database.entity.CardType
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.CategoryType
import com.reddy.vittify.data.database.entity.ExchangeRateEntity
import com.reddy.vittify.data.database.entity.MerchantMappingEntity
import com.reddy.vittify.data.database.entity.RuleApplicationEntity
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.database.entity.SubscriptionEntity
import com.reddy.vittify.data.database.entity.SubscriptionState
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionItemEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.database.entity.UnrecognizedSmsEntity
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.BudgetRepository
import com.reddy.vittify.data.repository.CardRepository
import com.reddy.vittify.data.repository.CategoryRepository
import com.reddy.vittify.data.repository.DataSanitizationRepository
import com.reddy.vittify.data.repository.MerchantMappingRepository
import com.reddy.vittify.data.repository.SubcategoryRepository
import com.reddy.vittify.data.repository.SubscriptionRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.domain.model.rule.ActionType
import com.reddy.vittify.domain.model.rule.ConditionOperator
import com.reddy.vittify.domain.model.rule.RuleAction
import com.reddy.vittify.domain.model.rule.RuleCondition
import com.reddy.vittify.domain.model.rule.TransactionField
import com.reddy.vittify.domain.model.rule.TransactionRule
import com.reddy.vittify.domain.repository.RuleRepository
import com.reddy.vittify.domain.usecase.AddTransactionUseCase
import com.reddy.vittify.presentation.ui.features.settings.importwizard.ImportWizardStep
import com.reddy.vittify.presentation.ui.features.settings.importwizard.ImportWizardViewModel
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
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
 * Emulator bug-hunting suite targeting Vittify Backup & Restore:
 * - Export to ZIP via BackupExporter
 * - Restore via Settings -> Backup & Sync -> Restore -> Import Wizard (VittifyBackupParser + ImportWizardViewModel)
 * - Restore via BackupImporter (REPLACE_ALL, MERGE, SELECTIVE)
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class BackupAndRestoreBugHuntTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject lateinit var database: VittifyDatabase
    @Inject lateinit var backupExporter: BackupExporter
    @Inject lateinit var backupImporter: BackupImporter
    @Inject lateinit var vittifyBackupParser: VittifyBackupParser
    @Inject lateinit var cashewSqliteParser: CashewSqliteParser
    @Inject lateinit var excelImportParser: ExcelImportParser
    @Inject lateinit var csvImportParser: CsvImportParser
    @Inject lateinit var excelTemplateGenerator: ExcelTemplateGenerator
    @Inject lateinit var csvTemplateGenerator: CsvTemplateGenerator
    @Inject lateinit var categoryRepository: CategoryRepository
    @Inject lateinit var subcategoryRepository: SubcategoryRepository
    @Inject lateinit var accountBalanceRepository: AccountBalanceRepository
    @Inject lateinit var transactionRepository: TransactionRepository
    @Inject lateinit var subscriptionRepository: SubscriptionRepository
    @Inject lateinit var budgetRepository: BudgetRepository
    @Inject lateinit var ruleRepository: RuleRepository
    @Inject lateinit var cardRepository: CardRepository
    @Inject lateinit var merchantMappingRepository: MerchantMappingRepository
    @Inject lateinit var dataSanitizationRepository: DataSanitizationRepository
    @Inject lateinit var userPreferencesRepository: UserPreferencesRepository
    @Inject lateinit var p2pPreferences: P2pSyncPreferencesRepository
    @Inject lateinit var addTransactionUseCase: AddTransactionUseCase

    private lateinit var context: Context

    companion object {
        private var initialSystemCategories: List<CategoryEntity> = emptyList()
        private var initialSystemSubcategories: List<SubcategoryEntity> = emptyList()
    }

    @Before
    fun setUp() = runBlocking {
        hiltRule.inject()
        context = InstrumentationRegistry.getInstrumentation().targetContext
        BugHuntTestHarness.grantRuntimePermissions()
        userPreferencesRepository.setAppLockEnabled(false)
        userPreferencesRepository.updateHasShownScanTutorial(true)
        userPreferencesRepository.updateHasSkippedSmsPermission(true)

        // Capture system categories/subcategories once so destructive tests can restore baseline
        if (initialSystemCategories.isEmpty()) {
            initialSystemCategories = database.categoryDao().getAllCategories().first().filter { it.isSystem }
            initialSystemSubcategories = database.subcategoryDao().getAllSubcategories().first().filter { it.isSystem }
        }
        clearAllUserTablesAndRestoreBaselineCategories()
    }

    private suspend fun clearAllUserTablesAndRestoreBaselineCategories() {
        database.transactionItemDao().deleteAllItems()
        database.ruleApplicationDao().deleteAllApplications()
        database.ruleDao().deleteAllRules()
        database.transactionDao().deleteAllTransactions()
        database.accountBalanceDao().deleteAllBalances()
        database.budgetDao().deleteAllBudgets()
        database.subscriptionDao().deleteAllSubscriptions()
        database.exchangeRateDao().deleteAllRates()
        database.cardDao().deleteAllCards()
        database.merchantMappingDao().deleteAllMappings()
        database.unrecognizedSmsDao().purgeAll()
        database.subcategoryDao().deleteNonSystemSubcategories()
        database.categoryDao().deleteNonSystemCategories()

        if (database.categoryDao().getCategoryCount() == 0 && initialSystemCategories.isNotEmpty()) {
            initialSystemCategories.forEach { database.categoryDao().insertCategory(it) }
            initialSystemSubcategories.forEach { database.subcategoryDao().insertSubcategory(it) }
        }
    }

    private fun recordProof(bugId: String, details: String) {
        Log.e("VittifyBugHuntReport", "[$bugId] $details")
        BugHuntTestHarness.writeReportFile("proof_${bugId}.txt", "[$bugId]\n$details\n", context)
    }

    private suspend fun waitUntil(timeoutMs: Long = 8000L, predicate: suspend () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (predicate()) return
            delay(50)
        }
    }

    private fun createImportWizardViewModel(): ImportWizardViewModel {
        lateinit var vm: ImportWizardViewModel
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            vm = ImportWizardViewModel(
                context = context,
                database = database,
                backupImporter = backupImporter,
                cashewSqliteParser = cashewSqliteParser,
                vittifyBackupParser = vittifyBackupParser,
                excelImportParser = excelImportParser,
                csvImportParser = csvImportParser,
                excelTemplateGenerator = excelTemplateGenerator,
                csvTemplateGenerator = csvTemplateGenerator,
                categoryRepository = categoryRepository,
                subcategoryRepository = subcategoryRepository,
                accountBalanceRepository = accountBalanceRepository,
                p2pPreferences = p2pPreferences
            )
        }
        return vm
    }

    private suspend fun exportZip(config: BackupConfiguration = BackupConfiguration()): File {
        val res = backupExporter.exportBackup(config)
        assertTrue("Expected BackupExporter to succeed, got $res", res is ExportResult.Success)
        return (res as ExportResult.Success).file
    }

    private suspend fun runWizardImportFromZip(zipFile: File, beforeExecute: (suspend (ImportWizardViewModel) -> Unit)? = null): ImportWizardViewModel {
        val vm = createImportWizardViewModel()
        waitUntil { vm.uiState.value.existingCategories.isNotEmpty() }

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            vm.selectSource(ImportSource.VITTIFY)
            vm.parseSelectedFile(Uri.fromFile(zipFile))
        }
        waitUntil { !vm.uiState.value.isParsing && vm.uiState.value.currentStep != ImportWizardStep.PARSING }

        beforeExecute?.invoke(vm)

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            vm.executeImport()
        }
        waitUntil {
            val step = vm.uiState.value.currentStep
            step == ImportWizardStep.SUCCESS || step == ImportWizardStep.PREVIEW_SUMMARY
        }
        delay(200)
        return vm
    }

    @Test
    fun bug01_importWizardRestore_wipesRulesBudgetsCardsSplitItemsAttachmentsMappingsRatesAndMetadata() = runBlocking {
        // 1. Seed custom accounts (Bank, Credit Card, Wallet)
        val bankAcc = AccountBalanceEntity(
            id = "acc-bank-101",
            bankName = "HDFC Bank",
            accountLast4 = "1010",
            accountName = "Salary HDFC",
            balance = BigDecimal("50000.00"),
            currency = "INR",
            customId = "custom_hdfc_sal",
            iconName = "bank_hdfc",
            color = "#1E88E5"
        )
        val ccAcc = AccountBalanceEntity(
            id = "acc-cc-202",
            bankName = "ICICI Bank",
            accountLast4 = "2020",
            accountName = "Amazon Pay CC",
            balance = BigDecimal("4500.00"),
            currency = "INR",
            isCreditCard = true,
            creditLimit = BigDecimal("150000.00"),
            customId = "custom_icici_cc",
            iconName = "card_icici",
            color = "#E53935"
        )
        accountBalanceRepository.insertBalance(bankAcc)
        accountBalanceRepository.insertBalance(ccAcc)

        // 2. Seed cards (linked debit card + credit card)
        database.cardDao().insertCard(
            CardEntity(cardLast4 = "8881", cardType = CardType.DEBIT, bankName = "HDFC Bank", accountLast4 = "1010", nickname = "HDFC Millennia")
        )
        database.cardDao().insertCard(
            CardEntity(cardLast4 = "2020", cardType = CardType.CREDIT, bankName = "ICICI Bank", accountLast4 = null, nickname = "ICICI CC")
        )

        // 3. Seed custom rule + rule application
        val customRule = TransactionRule(
            id = "rule-custom-swiggy",
            name = "Tag Swiggy Orders",
            description = "Categorize Swiggy to Food & Drinks -> Swiggy",
            priority = 1,
            conditions = listOf(RuleCondition(TransactionField.MERCHANT, ConditionOperator.CONTAINS, "Swiggy")),
            actions = listOf(RuleAction(TransactionField.CATEGORY, ActionType.SET, "Food & Drinks"))
        )
        ruleRepository.insertRule(customRule)

        // 4. Seed attachment file on disk
        val attachmentsDir = File(context.filesDir, "attachments").apply { mkdirs() }
        val attachFile = File(attachmentsDir, "receipt_101.jpg").apply { writeText("fake-jpeg-receipt-bytes") }

        // 5. Seed diverse transactions: Expense with attachment/SMS/UTR/balanceAfter, Split transaction, Archived txn, BALANCE_UPDATE
        val expId = transactionRepository.insertTransaction(
            TransactionEntity(
                amount = BigDecimal("540.00"),
                merchantName = "Swiggy",
                category = "Food & Drinks",
                subcategory = "Swiggy",
                transactionType = TransactionType.EXPENSE,
                dateTime = LocalDateTime.now().minusDays(2),
                description = "Dinner order",
                smsBody = "Rs.540 spent on HDFC Card XX1010 at Swiggy",
                smsSender = "HDFCBK",
                balanceAfter = BigDecimal("49460.00"),
                reference = "UTR99887766",
                attachments = "attachments/receipt_101.jpg",
                accountId = bankAcc.id,
                fromAccountId = bankAcc.id,
                fromAccount = "1010",
                uuid = "stable-uuid-swiggy-1"
            )
        )
        database.ruleApplicationDao().insertApplication(
            RuleApplicationEntity(
                id = "ra-1",
                ruleId = customRule.id,
                ruleName = customRule.name,
                transactionId = expId.toString(),
                fieldsModified = "[]",
                appliedAt = LocalDateTime.now()
            )
        )

        val splitTxId = transactionRepository.insertTransaction(
            TransactionEntity(
                amount = BigDecimal("1200.00"),
                merchantName = "BigBasket Split",
                category = "Split",
                transactionType = TransactionType.EXPENSE,
                dateTime = LocalDateTime.now().minusDays(1),
                accountId = bankAcc.id,
                fromAccountId = bankAcc.id,
                fromAccount = "1010",
                uuid = "stable-uuid-split-2"
            )
        )
        transactionRepository.insertTransactionItems(
            listOf(
                TransactionItemEntity(transactionId = splitTxId, name = "Vegetables", amount = BigDecimal("700.00"), category = "Groceries", subcategory = "Vegetables"),
                TransactionItemEntity(transactionId = splitTxId, name = "Milk", amount = BigDecimal("500.00"), category = "Groceries", subcategory = "Dairy")
            )
        )

        val archivedTxId = transactionRepository.insertTransaction(
            TransactionEntity(
                amount = BigDecimal("99.00"),
                merchantName = "Archived Test",
                category = "Miscellaneous",
                transactionType = TransactionType.EXPENSE,
                dateTime = LocalDateTime.now().minusDays(3),
                isDeleted = true,
                accountId = bankAcc.id,
                fromAccount = "1010",
                uuid = "stable-uuid-archived-3"
            )
        )

        transactionRepository.insertTransaction(
            TransactionEntity(
                amount = BigDecimal("50000.00"),
                merchantName = "Balance Update",
                category = "Balance Correction",
                transactionType = TransactionType.BALANCE_UPDATE,
                dateTime = LocalDateTime.now().minusDays(4),
                accountId = bankAcc.id,
                fromAccount = "1010",
                uuid = "stable-uuid-balupd-4"
            )
        )

        // 6. Seed Budget + Category Limit, Subscriptions (ACTIVE + HIDDEN), MerchantMapping, ExchangeRate, UnrecognizedSms
        val now = LocalDateTime.now()
        val budgetId = budgetRepository.insertBudget(
            BudgetEntity(
                name = "Monthly Budget",
                amount = BigDecimal("25000.00"),
                year = now.year,
                month = now.monthValue,
                startDate = now.withDayOfMonth(1),
                endDate = now.plusDays(15),
                periodType = BudgetPeriod.MONTHLY,
                trackType = BudgetTrackType.ALL_TRANSACTIONS,
                budgetType = BudgetType.EXPENSE
            )
        )
        database.budgetDao().insertCategoryLimit(
            BudgetCategoryLimitEntity(budgetId = budgetId, categoryName = "Food & Drinks", limitAmount = BigDecimal("5000.00"))
        )

        subscriptionRepository.insertSubscription(
            SubscriptionEntity(
                merchantName = "Netflix",
                amount = BigDecimal("649.00"),
                nextPaymentDate = LocalDate.now().plusDays(10),
                state = SubscriptionState.HIDDEN,
                bankName = "HDFC Bank",
                umn = "UMN123456",
                category = "Subscription",
                subcategory = "OTT",
                lastPaidDate = LocalDate.now().minusDays(20)
            )
        )
        database.merchantMappingDao().insertMapping(
            MerchantMappingEntity(merchantName = "Swiggy", category = "Food & Drinks")
        )
        database.exchangeRateDao().upsertCustomRate(
            ExchangeRateEntity(
                fromCurrency = "USD",
                toCurrency = "INR",
                rate = BigDecimal("86.50"),
                provider = "custom",
                updatedAt = now,
                expiresAt = now.plusDays(30),
                isCustom = true
            )
        )
        database.unrecognizedSmsDao().insert(
            UnrecognizedSmsEntity(sender = "VM-TESTBK", smsBody = "Unrecognized bank alert 123", receivedAt = now)
        )

        val userNameBefore = "Tester Vittify"
        userPreferencesRepository.updateUserName(userNameBefore)
        userPreferencesRepository.setUnifiedCurrencyEnabled(true)
        userPreferencesRepository.setUnifiedCurrencyCode("USD")

        // 7. Export ZIP (Settings -> Backup & Sync -> Export)
        val zipFile = exportZip(BackupConfiguration())
        ZipFile(zipFile).use { zf ->
            assertNotNull("ZIP must contain backup.json", zf.getEntry("backup.json"))
            assertNotNull("ZIP must contain attachment", zf.getEntry("attachments/receipt_101.jpg"))
        }

        // Change preferences before restore to verify whether ImportWizard restores preferences
        userPreferencesRepository.updateUserName("Different User")
        userPreferencesRepository.setUnifiedCurrencyEnabled(false)
        userPreferencesRepository.setUnifiedCurrencyCode("INR")

        // 8. Import ZIP through Settings -> Restore -> "Restore & Import Data" (ImportWizard)
        val vm = runWizardImportFromZip(zipFile)
        assertEquals("ImportWizard must reach SUCCESS", ImportWizardStep.SUCCESS, vm.uiState.value.currentStep)
        val prefsAfter = userPreferencesRepository.userPreferences.first()
        val unifiedAfter = userPreferencesRepository.unifiedCurrencyEnabled.first()

        // 9. Inspect post-restore DB state
        val rulesAfter = ruleRepository.getAllRules().first()
        val ruleAppsAfter = database.ruleApplicationDao().getRecentApplications(100).first()
        val budgetsAfter = budgetRepository.getAllBudgets().first()
        val budgetLimitsAfter = database.budgetDao().getAllCategoryLimits().first()
        val cardsAfter = cardRepository.getAllCards().first()
        val itemsAfter = database.transactionItemDao().getAllItems().first()
        val mappingsAfter = database.merchantMappingDao().getAllMappings().first()
        val ratesAfter = database.exchangeRateDao().getAllRates().first()
        val unrecSmsAfter = database.unrecognizedSmsDao().getAllVisible().first()
        val txnsAfter = database.transactionDao().getAllTransactionsIncludingDeleted().first()
        val swiggyAfter = txnsAfter.firstOrNull { it.merchantName == "Swiggy" }
        val archivedAfter = txnsAfter.firstOrNull { it.merchantName == "Archived Test" }
        val ccAfter = accountBalanceRepository.getAccountById(ccAcc.id)
        val subAfter = subscriptionRepository.getAllSubscriptions().first().firstOrNull { it.merchantName == "Netflix" }

        val report = buildString {
            appendLine("Rules: before=1, after=${rulesAfter.size}")
            appendLine("RuleApplications: before=1, after=${ruleAppsAfter.size}")
            appendLine("Budgets: before=1, after=${budgetsAfter.size}, Limits: before=1, after=${budgetLimitsAfter.size}")
            appendLine("Cards: before=2, after=${cardsAfter.size}")
            appendLine("Split TransactionItems: before=2, after=${itemsAfter.size}")
            appendLine("MerchantMappings: before=1, after=${mappingsAfter.size}")
            appendLine("Custom ExchangeRates: before=1, after=${ratesAfter.size}")
            appendLine("UnrecognizedSMS visible: before=1, after=${unrecSmsAfter.size}")
            appendLine("Swiggy metadata after restore: uuid=${swiggyAfter?.uuid} (was stable-uuid-swiggy-1), smsBody=${swiggyAfter?.smsBody}, attachments='${swiggyAfter?.attachments}', reference=${swiggyAfter?.reference}, balanceAfter=${swiggyAfter?.balanceAfter}")
            appendLine("Archived txn isDeleted=${archivedAfter?.isDeleted} (expected true, resurrected to active!)")
            appendLine("CC Account metadata: creditLimit=${ccAfter?.creditLimit} (was 150000.00), customId=${ccAfter?.customId} (was custom_icici_cc), iconName='${ccAfter?.iconName}' (was card_icici)")
            appendLine("Subscription metadata: state=${subAfter?.state} (was HIDDEN), umn=${subAfter?.umn}, subcategory=${subAfter?.subcategory}, lastPaidDate=${subAfter?.lastPaidDate}")
            appendLine("Preferences after restore: userName='${prefsAfter.userName}' (was '$userNameBefore'), unifiedCurrencyEnabled=$unifiedAfter (was true)")
        }
        recordProof("BACKUP_BUG_01_IMPORT_WIZARD_DROPS_TABLES_AND_FIELDS", report)

        attachFile.delete()

        assertTrue("Custom rules were wiped by ImportWizard restore! ($report)", rulesAfter.isNotEmpty())
        assertEquals("RuleApplications lost!", 1, ruleAppsAfter.size)
        assertEquals("Budgets lost!", 1, budgetsAfter.size)
        assertEquals("Budget limits lost!", 1, budgetLimitsAfter.size)
        assertEquals("Cards lost!", 2, cardsAfter.size)
        assertEquals("Split TransactionItems lost!", 2, itemsAfter.size)
        assertEquals("MerchantMappings lost!", 1, mappingsAfter.size)
        assertEquals("Custom ExchangeRates lost!", 1, ratesAfter.size)
        assertEquals("UnrecognizedSMS lost!", 1, unrecSmsAfter.size)
        assertEquals("Swiggy uuid lost!", "stable-uuid-swiggy-1", swiggyAfter?.uuid)
        assertEquals("Swiggy attachments path lost!", "attachments/receipt_101.jpg", swiggyAfter?.attachments)
        assertEquals("Swiggy UTR reference lost!", "UTR99887766", swiggyAfter?.reference)
        assertEquals("Archived txn isDeleted was not preserved!", true, archivedAfter?.isDeleted)
        assertEquals(0, BigDecimal("150000.00").compareTo(ccAfter?.creditLimit))
        assertEquals("custom_icici_cc", ccAfter?.customId)
        assertEquals("card_icici", ccAfter?.iconName)
        assertEquals(SubscriptionState.HIDDEN, subAfter?.state)
        assertEquals("UMN123456", subAfter?.umn)
        assertEquals("OTT", subAfter?.subcategory)
        assertEquals(userNameBefore, prefsAfter.userName)
        assertTrue(unifiedAfter)
    }

    @Test
    fun bug02_importWizardRestore_sameDevice_deletesCustomCategoriesAndSubcategories() = runBlocking {
        // Create custom subcategory under existing system category "Food & Drinks"
        val foodCat = categoryRepository.getCategoryByName("Food & Drinks")!!
        subcategoryRepository.createSubcategory(
            categoryId = foodCat.id,
            name = "Bubble Tea Custom",
            color = "#FF4081"
        )
        // Create custom category + custom subcategory under it
        val customCatId = categoryRepository.createCategory(
            name = "Side Hustle",
            description = "Freelance income",
            color = "#009688",
            categoryType = CategoryType.INCOME
        )
        subcategoryRepository.createSubcategory(
            categoryId = customCatId,
            name = "Design Gig",
            color = "#26A69A"
        )

        val acc = AccountBalanceEntity(id = "acc-cat-1", bankName = "HDFC Bank", accountLast4 = "3030", balance = BigDecimal("1000.00"))
        accountBalanceRepository.insertBalance(acc)
        addTransactionUseCase.execute(
            amount = BigDecimal("250.00"),
            merchant = "Boba Shop",
            category = "Food & Drinks",
            subcategory = "Bubble Tea Custom",
            type = TransactionType.EXPENSE,
            date = LocalDateTime.now(),
            bankName = acc.bankName,
            accountLast4 = acc.accountLast4,
            sourceAccountId = acc.id
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("5000.00"),
            merchant = "Client A",
            category = "Side Hustle",
            subcategory = "Design Gig",
            type = TransactionType.INCOME,
            date = LocalDateTime.now(),
            bankName = acc.bankName,
            accountLast4 = acc.accountLast4,
            sourceAccountId = acc.id
        )

        val zipFile = exportZip()

        // Restore on the SAME device via ImportWizard
        val vm = runWizardImportFromZip(zipFile)
        assertEquals(ImportWizardStep.SUCCESS, vm.uiState.value.currentStep)

        val bubbleTeaAfter = subcategoryRepository.getSubcategoryByName("Bubble Tea Custom")
        val sideHustleAfter = categoryRepository.getCategoryByName("Side Hustle")
        val designGigAfter = subcategoryRepository.getSubcategoryByName("Design Gig")

        val report = buildString {
            appendLine("Same-device ImportWizard restore results:")
            appendLine("Subcategory 'Bubble Tea Custom' under 'Food & Drinks': $bubbleTeaAfter")
            appendLine("Custom Category 'Side Hustle': $sideHustleAfter")
            appendLine("Custom Subcategory 'Design Gig' under 'Side Hustle': $designGigAfter")
        }
        recordProof("BACKUP_BUG_02_SAME_DEVICE_WIPES_CUSTOM_CATS_AND_SUBCATS", report)

        assertNotNull("Custom subcategory 'Bubble Tea Custom' under existing category was DELETED on restore!", bubbleTeaAfter)
        assertNotNull("Custom category 'Side Hustle' was DELETED on restore!", sideHustleAfter)
        assertNotNull("Custom subcategory 'Design Gig' was DELETED on restore!", designGigAfter)
    }

    @Test
    fun bug03_importWizardRestore_corruptsTransfersSettlementsLast4AndTargetCurrency() = runBlocking {
        val hdfc = AccountBalanceEntity(id = "acc-tr-hdfc", bankName = "HDFC Bank", accountLast4 = "4444", balance = BigDecimal("10000.00"), currency = "INR")
        val iciciCc = AccountBalanceEntity(id = "acc-tr-icici", bankName = "ICICI Bank", accountLast4 = "5555", balance = BigDecimal("3000.00"), isCreditCard = true, currency = "INR")
        val usdAcc = AccountBalanceEntity(id = "acc-tr-chase", bankName = "Chase Bank", accountLast4 = "6666", balance = BigDecimal("500.00"), currency = "USD")

        accountBalanceRepository.insertBalance(hdfc)
        accountBalanceRepository.insertBalance(iciciCc)
        accountBalanceRepository.insertBalance(usdAcc)

        // Credit Card Settlement (TRANSFER from HDFC 4444 -> ICICI CC 5555)
        addTransactionUseCase.execute(
            amount = BigDecimal("1500.00"),
            merchant = "Credit Card Settlement",
            category = "Credit Card Payment",
            type = TransactionType.TRANSFER,
            date = LocalDateTime.now().minusHours(2),
            bankName = hdfc.bankName,
            accountLast4 = hdfc.accountLast4,
            currency = "INR",
            sourceAccountId = hdfc.id,
            targetAccountBankName = iciciCc.bankName,
            targetAccountLast4 = iciciCc.accountLast4,
            createSubscription = false
        )

        // Cross-currency Transfer (USD 100 from Chase 6666 -> INR 8500 to HDFC 4444)
        addTransactionUseCase.execute(
            amount = BigDecimal("100.00"),
            merchant = "Wise Transfer",
            category = "Self Transfer",
            type = TransactionType.TRANSFER,
            date = LocalDateTime.now().minusHours(1),
            bankName = usdAcc.bankName,
            accountLast4 = usdAcc.accountLast4,
            currency = "USD",
            sourceAccountId = usdAcc.id,
            targetAccountBankName = hdfc.bankName,
            targetAccountLast4 = hdfc.accountLast4,
            targetAmount = BigDecimal("8500.00"),
            createSubscription = false
        )

        val zipFile = exportZip()

        // Simulate clean device restore
        clearAllUserTablesAndRestoreBaselineCategories()

        val parsed = vittifyBackupParser.parse(Uri.fromFile(zipFile))
        val parsedCrossCurrency = parsed.transactions.firstOrNull { it.merchantName == "Wise Transfer" }

        val vm = runWizardImportFromZip(zipFile)
        assertEquals(ImportWizardStep.SUCCESS, vm.uiState.value.currentStep)

        val txnsAfter = database.transactionDao().getAllTransactionsIncludingDeleted().first()
        val settlementAfter = txnsAfter.firstOrNull { it.merchantName == "Credit Card Settlement" }
        val wiseAfter = txnsAfter.firstOrNull { it.merchantName == "Wise Transfer" }

        val report = buildString {
            appendLine("VittifyBackupParser parsed Wise Transfer targetAmount=${parsedCrossCurrency?.targetAmount}, targetCurrency=${parsedCrossCurrency?.targetCurrency} (Expected INR)")
            appendLine("Settlement after restore: fromAccount='${settlementAfter?.fromAccount}' (Expected '4444'), toAccount='${settlementAfter?.toAccount}' (Expected '5555'), fromAccountId=${settlementAfter?.fromAccountId}, toAccountId=${settlementAfter?.toAccountId}")
            appendLine("Wise transfer after restore: fromAccount='${wiseAfter?.fromAccount}' (Expected '6666'), toAccount='${wiseAfter?.toAccount}' (Expected '4444'), targetAmount=${wiseAfter?.targetAmount}")
        }
        recordProof("BACKUP_BUG_03_IMPORT_WIZARD_TRANSFER_SETTLEMENT_LAST4_CORRUPTED", report)

        assertEquals(
            "ImportWizard overwrote settlement fromAccount (expected last4 '4444', got '${settlementAfter?.fromAccount}')",
            "4444",
            settlementAfter?.fromAccount
        )
        assertEquals(
            "ImportWizard overwrote settlement toAccount (expected last4 '5555', got '${settlementAfter?.toAccount}')",
            "5555",
            settlementAfter?.toAccount
        )
    }

    @Test
    fun bug04_importWizardRestore_losesCategoryTypesAndCustomizedSystemCategoriesAndSubcatCollisions() = runBlocking {
        // 1. Customize a system category ("Transport" -> rename to "Commute & Transit")
        val transport = categoryRepository.getCategoryByName("Transport")!!
        categoryRepository.updateCategory(transport.copy(name = "Commute & Transit", color = "#123456"))

        // 2. Create custom INVESTMENT and CREDIT categories
        categoryRepository.createCategory(
            name = "Crypto Vault",
            color = "#00BCD4",
            categoryType = CategoryType.INVESTMENT
        )
        categoryRepository.createCategory(
            name = "BNPL Credit",
            color = "#FF9800",
            categoryType = CategoryType.CREDIT
        )

        // 3. Create duplicate subcategory names under two different categories ("Others" under Food & Drinks and Shopping)
        val food = categoryRepository.getCategoryByName("Food & Drinks")!!
        val shopping = categoryRepository.getCategoryByName("Shopping")!!
        subcategoryRepository.createSubcategory(categoryId = food.id, name = "SharedSubName")
        subcategoryRepository.createSubcategory(categoryId = shopping.id, name = "SharedSubName")

        val acc = AccountBalanceEntity(id = "acc-cat-4", bankName = "SBI", accountLast4 = "4141", balance = BigDecimal("1000.00"))
        accountBalanceRepository.insertBalance(acc)
        addTransactionUseCase.execute(
            amount = BigDecimal("100.00"),
            merchant = "Metro",
            category = "Commute & Transit",
            type = TransactionType.EXPENSE,
            date = LocalDateTime.now(),
            bankName = acc.bankName,
            accountLast4 = acc.accountLast4,
            sourceAccountId = acc.id
        )

        val zipFile = exportZip()

        // Restore on a fresh/clean device (revert system category back to "Transport" first)
        clearAllUserTablesAndRestoreBaselineCategories()
        database.categoryDao().deleteAllCategories()
        initialSystemCategories.forEach { database.categoryDao().insertCategory(it) }
        initialSystemSubcategories.forEach { database.subcategoryDao().insertSubcategory(it) }

        val vm = runWizardImportFromZip(zipFile)
        assertEquals(ImportWizardStep.SUCCESS, vm.uiState.value.currentStep)

        val cryptoAfter = categoryRepository.getCategoryByName("Crypto Vault")
        val bnplAfter = categoryRepository.getCategoryByName("BNPL Credit")
        val allCats = database.categoryDao().getAllCategories().first()
        val hasRenamedSystem = allCats.any { it.name == "Commute & Transit" }
        val allSubs = database.subcategoryDao().getAllSubcategories().first().filter { it.name == "SharedSubName" }

        val report = buildString {
            appendLine("Crypto Vault categoryType=${cryptoAfter?.categoryType} (Expected=INVESTMENT)")
            appendLine("BNPL Credit categoryType=${bnplAfter?.categoryType} (Expected=CREDIT)")
            appendLine("Customized system category 'Commute & Transit' preserved=$hasRenamedSystem (both 'Transport' and 'Commute & Transit' exist? ${allCats.count { it.name == "Transport" || it.name == "Commute & Transit" }})")
            appendLine("SharedSubName subcategories count=${allSubs.size}, categoryIds=${allSubs.map { it.categoryId }}")
        }
        recordProof("BACKUP_BUG_04_CATEGORY_TYPE_AND_SYSTEM_CUSTOMIZATION", report)

        assertEquals(
            "CategoryType.INVESTMENT was lost on restore: got ${cryptoAfter?.categoryType}",
            CategoryType.INVESTMENT,
            cryptoAfter?.categoryType
        )
        assertEquals(CategoryType.CREDIT, bnplAfter?.categoryType)
        assertTrue("Customized system category 'Commute & Transit' not preserved!", hasRenamedSystem)
        assertEquals("System category duplicated!", 1, allCats.count { it.name == "Transport" || it.name == "Commute & Transit" })
        assertEquals("Duplicate-named subcategories across categories lost!", 2, allSubs.size)
    }

    @Test
    fun bug05_importWizardRestore_orphanDataAndDeselectedAccountCreateOrphansAndBadAccounts() = runBlocking {
        val hdfc = AccountBalanceEntity(id = "acc-live-hdfc", bankName = "HDFC Bank", accountLast4 = "7070", balance = BigDecimal("2000.00"))
        val sbi = AccountBalanceEntity(id = "acc-deselect-sbi", bankName = "SBI", accountLast4 = "8080", balance = BigDecimal("3000.00"))
        accountBalanceRepository.insertBalance(hdfc)
        accountBalanceRepository.insertBalance(sbi)

        // Orphaned transaction pointing to a deleted accountId
        transactionRepository.insertTransaction(
            TransactionEntity(
                amount = BigDecimal("400.00"),
                merchantName = "Orphan Expense",
                category = "Shopping",
                transactionType = TransactionType.EXPENSE,
                dateTime = LocalDateTime.now().minusHours(2),
                accountId = "deleted-account-id-999",
                fromAccountId = "deleted-account-id-999",
                fromAccount = "9999",
                uuid = UUID.randomUUID().toString()
            )
        )
        // Transfer to an account that user will DESELECT in BankAccountsPreviewStep
        transactionRepository.insertTransaction(
            TransactionEntity(
                amount = BigDecimal("500.00"),
                merchantName = "Transfer To Deselected",
                category = "Self Transfer",
                transactionType = TransactionType.TRANSFER,
                dateTime = LocalDateTime.now().minusHours(1),
                accountId = hdfc.id,
                fromAccountId = hdfc.id,
                toAccountId = sbi.id,
                fromAccount = "7070",
                toAccount = "8080",
                uuid = UUID.randomUUID().toString()
            )
        )

        val zipFile = exportZip()
        clearAllUserTablesAndRestoreBaselineCategories()

        // Deselect SBI (index 1 or matching bankName == "SBI") during preview!
        val vm = runWizardImportFromZip(zipFile) { wizard ->
            val sbiIdx = wizard.uiState.value.accounts.indexOfFirst { it.bankName == "SBI" }
            if (sbiIdx >= 0) {
                InstrumentationRegistry.getInstrumentation().runOnMainSync {
                    wizard.toggleAccount(sbiIdx)
                }
            }
        }
        assertEquals(ImportWizardStep.SUCCESS, vm.uiState.value.currentStep)

        val audit = dataSanitizationRepository.runFullAudit(
            myDeviceId = p2pPreferences.getDeviceId(),
            partnerUserId = null,
            pairedDeviceIds = emptySet(),
            hiddenAccountKeys = emptySet()
        )
        val orphanCount = audit.transactions.orphanedTransactions.size
        val txnsAfter = database.transactionDao().getAllTransactionsIncludingDeleted().first()
        val transferAfter = txnsAfter.firstOrNull { it.merchantName == "Transfer To Deselected" }
        val orphanAfter = txnsAfter.firstOrNull { it.merchantName == "Orphan Expense" }

        val report = buildString {
            appendLine("Orphaned transactions flagged by Audit after ImportWizard restore: $orphanCount")
            appendLine("Orphan Expense accountId=${orphanAfter?.accountId} (still dangling!)")
            appendLine("Transfer To Deselected toAccountId=${transferAfter?.toAccountId} (points to deselected, non-existent SBI account!)")
            appendLine("HealthScore after restore=${audit.healthScore}, Discrepancies=${audit.accounts.discrepancies.size}")
        }
        recordProof("BACKUP_BUG_05_ORPHAN_AND_DESELECTED_ACCOUNT_CORRUPTION", report)

        assertEquals(
            "ImportWizard created $orphanCount orphaned transactions in database! ($report)",
            0,
            orphanCount
        )
    }

    @Test
    fun bug06_backupExporterPartialConfig_crashesBackupImporterWithFkAndWipesSystemCategories() = runBlocking {
        // 1. Seed a rule, a transaction, and a rule application
        val acc = AccountBalanceEntity(id = "acc-partial-1", bankName = "Axis Bank", accountLast4 = "5151", balance = BigDecimal("1000.00"))
        accountBalanceRepository.insertBalance(acc)
        val rule = TransactionRule(
            id = "rule-partial-1",
            name = "Test Rule",
            conditions = listOf(RuleCondition(TransactionField.MERCHANT, ConditionOperator.CONTAINS, "Uber")),
            actions = listOf(RuleAction(TransactionField.CATEGORY, ActionType.SET, "Transport"))
        )
        ruleRepository.insertRule(rule)
        val txId = addTransactionUseCase.execute(
            amount = BigDecimal("150.00"),
            merchant = "Uber Ride",
            category = "Transport",
            type = TransactionType.EXPENSE,
            date = LocalDateTime.now(),
            bankName = acc.bankName,
            accountLast4 = acc.accountLast4,
            sourceAccountId = acc.id
        )
        database.ruleApplicationDao().insertApplication(
            RuleApplicationEntity(
                id = "ra-partial-1",
                ruleId = rule.id,
                ruleName = rule.name,
                transactionId = txId.toString(),
                fieldsModified = "[]",
                appliedAt = LocalDateTime.now()
            )
        )

        // Case A: User unchecks "App Preferences" in BackupExportOptionsDialog while keeping "Transactional Data"
        val partialZipNoPrefs = exportZip(
            BackupConfiguration(
                includeTransactionalData = true,
                includeProfileData = true,
                includeBudgets = true,
                includeAppPreferences = false
            )
        )
        clearAllUserTablesAndRestoreBaselineCategories()

        val importNoPrefsResult = backupImporter.importBackup(Uri.fromFile(partialZipNoPrefs), ImportStrategy.REPLACE_ALL)

        // Case B: User unchecks "Profile Data" in BackupExportOptionsDialog and restores with REPLACE_ALL
        val partialZipNoProfile = exportZip(
            BackupConfiguration(
                includeTransactionalData = false,
                includeProfileData = false,
                includeBudgets = false,
                includeAppPreferences = true
            )
        )
        val importNoProfileResult = backupImporter.importBackup(Uri.fromFile(partialZipNoProfile), ImportStrategy.REPLACE_ALL)
        val catsRemainingAfterNoProfile = database.categoryDao().getCategoryCount()

        val report = buildString {
            appendLine("Case A (includeTransactionalData=true, includeAppPreferences=false) -> BackupImporter(REPLACE_ALL) result: $importNoPrefsResult")
            appendLine("Case B (includeProfileData=false) -> BackupImporter(REPLACE_ALL) result: $importNoProfileResult, Remaining categories in DB=$catsRemainingAfterNoProfile (Expected > 0 system categories!)")
        }
        recordProof("BACKUP_BUG_06_PARTIAL_EXPORT_FK_CRASH_AND_CATEGORY_WIPE", report)

        assertTrue(
            "Case A partial export (no App Preferences) failed on restore: $importNoPrefsResult",
            importNoPrefsResult is ImportResult.Success
        )
        assertTrue(
            "Case B partial export (no Profile Data) wiped ALL system categories! Remaining=$catsRemainingAfterNoProfile",
            catsRemainingAfterNoProfile > 0
        )
    }

    @Test
    fun bug07_backupImporterMergeAndSelective_duplicateSplitItemsAndOrphanFkCrash() = runBlocking {
        val acc = AccountBalanceEntity(id = "acc-merge-1", bankName = "HDFC Bank", accountLast4 = "6161", balance = BigDecimal("5000.00"))
        accountBalanceRepository.insertBalance(acc)
        val txId = transactionRepository.insertTransaction(
            TransactionEntity(
                amount = BigDecimal("300.00"),
                merchantName = "Split Store",
                category = "Split",
                transactionType = TransactionType.EXPENSE,
                dateTime = LocalDateTime.now(),
                accountId = acc.id,
                fromAccount = "6161",
                uuid = "uuid-split-merge-1"
            )
        )
        transactionRepository.insertTransactionItems(
            listOf(
                TransactionItemEntity(transactionId = txId, name = "Item A", amount = BigDecimal("100.00"), category = "Food & Drinks"),
                TransactionItemEntity(transactionId = txId, name = "Item B", amount = BigDecimal("200.00"), category = "Shopping")
            )
        )

        val zipFile = exportZip()

        // Re-import into same DB using MERGE
        val mergeRes1 = backupImporter.importBackup(Uri.fromFile(zipFile), ImportStrategy.MERGE)
        val itemsAfterMerge1 = database.transactionItemDao().getAllItems().first()

        // Selective import with includeRules = false, includeRuleApplications = true (or orphan item)
        val rule = TransactionRule(
            id = "rule-sel-1",
            name = "Sel Rule",
            conditions = listOf(RuleCondition(TransactionField.MERCHANT, ConditionOperator.CONTAINS, "Split")),
            actions = listOf(RuleAction(TransactionField.NARRATION, ActionType.SET, "Tagged"))
        )
        ruleRepository.insertRule(rule)
        database.ruleApplicationDao().insertApplication(
            RuleApplicationEntity(
                id = "ra-sel-1",
                ruleId = rule.id,
                ruleName = rule.name,
                transactionId = txId.toString(),
                fieldsModified = "[]",
                appliedAt = LocalDateTime.now()
            )
        )
        val zipWithRuleApp = exportZip()
        clearAllUserTablesAndRestoreBaselineCategories()

        val selectiveRes = backupImporter.importBackup(
            Uri.fromFile(zipWithRuleApp),
            ImportStrategy.SELECTIVE,
            SelectiveImportFilter(includeRules = false, includeRuleApplications = true)
        )

        val report = buildString {
            appendLine("MERGE re-import result=$mergeRes1 -> Split TransactionItems count=${itemsAfterMerge1.size} (Expected=2, duplicated!)")
            appendLine("SELECTIVE import (includeRules=false, includeRuleApplications=true) result=$selectiveRes")
        }
        recordProof("BACKUP_BUG_07_MERGE_DUPLICATE_SPLIT_ITEMS_AND_SELECTIVE_FK_CRASH", report)

        assertEquals(
            "MERGE import duplicated split transaction items! Expected 2, got ${itemsAfterMerge1.size}",
            2,
            itemsAfterMerge1.size
        )
        assertTrue(
            "SELECTIVE import with includeRules=false crashed with FK error: $selectiveRes",
            selectiveRes is ImportResult.Success
        )
    }

    @Test
    fun bug08_sharedLast4Collision_misroutesTransactionsInBackupExporterAndImporter() = runBlocking {
        val sbiSavings = AccountBalanceEntity(
            id = "acc-sbi-5555",
            bankName = "SBI",
            accountLast4 = "5555",
            balance = BigDecimal("10000.00"),
            isCreditCard = false
        )
        val iciciCc = AccountBalanceEntity(
            id = "acc-icici-5555",
            bankName = "ICICI Bank",
            accountLast4 = "5555",
            balance = BigDecimal("2500.00"),
            isCreditCard = true
        )
        val hdfc = AccountBalanceEntity(
            id = "acc-hdfc-4444",
            bankName = "HDFC Bank",
            accountLast4 = "4444",
            balance = BigDecimal("8000.00")
        )
        accountBalanceRepository.insertBalance(sbiSavings)
        accountBalanceRepository.insertBalance(iciciCc)
        accountBalanceRepository.insertBalance(hdfc)

        // Legacy/unlinked transaction on ICICI CC 5555 (accountId = null, fromAccount = "5555")
        transactionRepository.insertTransaction(
            TransactionEntity(
                amount = BigDecimal("350.00"),
                merchantName = "Legacy ICICI CC Txn",
                category = "Shopping",
                transactionType = TransactionType.EXPENSE,
                dateTime = LocalDateTime.now().minusHours(2),
                accountId = null,
                fromAccountId = null,
                fromAccount = "5555",
                smsBody = "Debited Rs.350 from ICICI Card XX5555",
                uuid = "uuid-shared-last4-1"
            )
        )

        // Settlement transfer from HDFC(4444) -> ICICI CC(5555) where toAccountId was null (legacy/SMS)
        transactionRepository.insertTransaction(
            TransactionEntity(
                amount = BigDecimal("1200.00"),
                merchantName = "CC Settlement Legacy",
                category = "Credit Bill",
                transactionType = TransactionType.TRANSFER,
                dateTime = LocalDateTime.now().minusHours(1),
                accountId = hdfc.id,
                fromAccountId = hdfc.id,
                toAccountId = null,
                fromAccount = "4444",
                toAccount = "5555",
                uuid = "uuid-shared-last4-settlement"
            )
        )

        val zipFile = exportZip()
        val parsedBeforeImport = vittifyBackupParser.parse(Uri.fromFile(zipFile))
        clearAllUserTablesAndRestoreBaselineCategories()

        val replaceRes = backupImporter.importBackup(Uri.fromFile(zipFile), ImportStrategy.REPLACE_ALL)
        val txnsAfter = database.transactionDao().getAllTransactionsIncludingDeleted().first()
        val txAfter = txnsAfter.firstOrNull { it.uuid == "uuid-shared-last4-1" }
        val settlementAfter = txnsAfter.firstOrNull { it.uuid == "uuid-shared-last4-settlement" }

        val report = buildString {
            appendLine("REPLACE_ALL result=$replaceRes")
            appendLine("Legacy ICICI_CC(5555) txn after BackupExporter/Importer round-trip: accountId=${txAfter?.accountId} (Expected ICICI_CC=${iciciCc.id}, SBI=${sbiSavings.id})")
            appendLine("Legacy Settlement HDFC(4444)->ICICI_CC(5555) toAccountId=${settlementAfter?.toAccountId} (Expected ICICI_CC=${iciciCc.id}, SBI=${sbiSavings.id})")
            appendLine("Parsed in VittifyBackupParser: mappedAccountId=${parsedBeforeImport.transactions.firstOrNull()?.mappedAccountId}, bank=${parsedBeforeImport.transactions.firstOrNull()?.originalBankName}")
        }
        recordProof("BACKUP_BUG_08_SHARED_LAST4_COLLISION", report)

        assertEquals(
            "Shared last4 '5555' caused ICICI CC transaction to be mislinked to ${txAfter?.accountId} instead of ICICI CC (${iciciCc.id})!",
            iciciCc.id,
            txAfter?.accountId
        )
    }

    @Test
    fun bug09_backupImporterReplaceAll_softDeletesUnrecognizedSmsMakingThemDisappearOnReimport() = runBlocking {
        val now = LocalDateTime.now()
        database.unrecognizedSmsDao().insert(
            UnrecognizedSmsEntity(
                sender = "AX-NEWBNK",
                smsBody = "Your ac XX1234 debited Rs.500 ref 999",
                receivedAt = now
            )
        )
        val zipFile = exportZip()

        // Restore with REPLACE_ALL onto same DB (where the unrecognized_sms row already exists!)
        val res = backupImporter.importBackup(Uri.fromFile(zipFile), ImportStrategy.REPLACE_ALL)
        assertTrue(res is ImportResult.Success)

        val visibleAfter = database.unrecognizedSmsDao().getAllVisible().first()
        val allAfter = database.unrecognizedSmsDao().getAllUnrecognizedSms().first()

        val report = buildString {
            appendLine("Before REPLACE_ALL: 1 visible unrecognized SMS")
            appendLine("After REPLACE_ALL: visible=${visibleAfter.size}, totalInDb=${allAfter.size}, isDeletedFlags=${allAfter.map { it.isDeleted }}")
        }
        recordProof("BACKUP_BUG_09_UNRECOGNIZED_SMS_SOFT_DELETE_COLLISION", report)

        assertEquals(
            "Unrecognized SMS vanished (stayed is_deleted=1) after REPLACE_ALL restore! ($report)",
            1,
            visibleAfter.size
        )
    }

    @Test
    fun bug10_previewSideEffects_corruptedZipError_and_preferencesOnlyWipe() = runBlocking {
        // 1. Test preview-only side effect: VittifyBackupParser.parse overwrites filesDir/attachments & profile/profile_image!
        val attachmentsDir = File(context.filesDir, "attachments").apply { mkdirs() }
        val existingAtt = File(attachmentsDir, "test_preview_leak.txt").apply { writeText("ORIGINAL_CONTENT") }
        val acc = AccountBalanceEntity(id = "acc-prev-1", bankName = "HDFC", accountLast4 = "9191", balance = BigDecimal("100.00"))
        accountBalanceRepository.insertBalance(acc)
        transactionRepository.insertTransaction(
            TransactionEntity(
                amount = BigDecimal("50.00"),
                merchantName = "Preview Test",
                category = "Shopping",
                transactionType = TransactionType.EXPENSE,
                dateTime = LocalDateTime.now(),
                attachments = "attachments/test_preview_leak.txt",
                accountId = acc.id,
                uuid = "uuid-prev-1"
            )
        )
        val zipWithAtt = exportZip()

        // Modify local attachment after export, then ONLY preview (parse) the ZIP without confirming import
        existingAtt.writeText("MODIFIED_LOCAL_CONTENT")
        vittifyBackupParser.parse(Uri.fromFile(zipWithAtt))
        val contentAfterPreviewOnly = existingAtt.readText()
        existingAtt.delete()

        // 2. Test Preferences-only backup imported via ImportWizard wipes all user data
        val prefsOnlyZip = exportZip(
            BackupConfiguration(
                includeTransactionalData = false,
                includeProfileData = false,
                includeBudgets = false,
                includeAppPreferences = true
            )
        )
        val vm = runWizardImportFromZip(prefsOnlyZip)
        val txnsRemainingAfterPrefsOnlyWizard = database.transactionDao().getAllTransactionsIncludingDeleted().first().size
        val accsAfterPrefsOnlyWizard = accountBalanceRepository.getAllBalances().first()
        val badAccs = dataSanitizationRepository.runFullAudit(
            p2pPreferences.getDeviceId(), null, emptySet(), emptySet()
        ).accounts.badAccounts

        // 3. Test corrupted backup.json inside ZIP passed to BackupImporter
        val corruptZip = File(context.cacheDir, "corrupt_test_backup.zip")
        ZipOutputStream(FileOutputStream(corruptZip)).use { zos ->
            zos.putNextEntry(ZipEntry("backup.json"))
            zos.write("{ invalid json !!!".toByteArray())
            zos.closeEntry()
        }
        val corruptRes = backupImporter.importBackup(Uri.fromFile(corruptZip), ImportStrategy.MERGE)
        corruptZip.delete()

        val report = buildString {
            appendLine("1. Attachment content after ONLY previewing ZIP (without importing): '$contentAfterPreviewOnly' (Expected='MODIFIED_LOCAL_CONTENT', overwritten by parse!)")
            appendLine("2. ImportWizard with prefs-only ZIP: step=${vm.uiState.value.currentStep}, txnsRemaining=$txnsRemainingAfterPrefsOnlyWizard, accountsCreated=${accsAfterPrefsOnlyWizard.map { "${it.bankName}|'${it.accountLast4}'" }}, badAccountsInAudit=${badAccs.size}")
            appendLine("3. Corrupted backup.json inside ZIP error message: $corruptRes")
        }
        recordProof("BACKUP_BUG_10_PREVIEW_LEAK_PREFS_WIPE_AND_CORRUPT_ERROR", report)

        assertEquals(
            "Previewing ZIP via VittifyBackupParser mutated filesDir/attachments before user confirmed import!",
            "MODIFIED_LOCAL_CONTENT",
            contentAfterPreviewOnly
        )
        assertTrue("Preferences-only ImportWizard wiped existing transactions!", txnsRemainingAfterPrefsOnlyWizard > 0)
        assertEquals("Preferences-only ImportWizard created malformed accounts!", 0, badAccs.size)
        assertTrue(
            "Corrupt ZIP error was masked instead of reporting malformed backup.json: $corruptRes",
            corruptRes is ImportResult.Error && corruptRes.message.contains("Malformed backup.json")
        )
    }

    @Test
    fun bug11_orphanSubcategoryLimitItemFkCrash_mergeBalanceDiscrepancy_and_wizardTransferMisrouting() = runBlocking {
        // Part A: Orphaned Subcategory / TransactionItem / BudgetCategoryLimit in backup JSON crashes BackupImporter(REPLACE_ALL) with FK error
        val orphanZip = File(context.cacheDir, "orphan_fk_backup.zip")
        val orphanJson = """
            {
              "_format": "Vittify Backup v1.0",
              "metadata": {
                "export_id": "exp-orphan",
                "app_version": "1.0.0",
                "database_version": 65,
                "device": "Emulator",
                "statistics": {}
              },
              "database": {
                "categories": [],
                "subcategories": [
                  { "id": 99, "categoryId": 9999, "name": "Orphan Sub", "color": "#757575", "isSystem": false }
                ],
                "transactions": [],
                "transaction_items": [
                  { "id": 50, "transactionId": 8888, "name": "Orphan Item", "amount": "100.00", "category": "Food" }
                ],
                "budgets": [],
                "budget_category_limits": [
                  { "id": 10, "budgetId": 7777, "categoryName": "Food", "limitAmount": "500.00" }
                ]
              }
            }
        """.trimIndent()
        ZipOutputStream(FileOutputStream(orphanZip)).use { zos ->
            zos.putNextEntry(ZipEntry("backup.json"))
            zos.write(orphanJson.toByteArray())
            zos.closeEntry()
        }
        val orphanReplaceRes = backupImporter.importBackup(Uri.fromFile(orphanZip), ImportStrategy.REPLACE_ALL)
        val orphanMergeRes = backupImporter.importBackup(Uri.fromFile(orphanZip), ImportStrategy.MERGE)
        orphanZip.delete()

        // Part B: MERGE new transaction into existing account skips balance update -> instant Audit Discrepancy
        clearAllUserTablesAndRestoreBaselineCategories()
        val acc = AccountBalanceEntity(
            id = "acc-merge-bal",
            bankName = "Kotak Bank",
            accountLast4 = "2121",
            balance = BigDecimal("5000.00"),
            timestamp = LocalDateTime.now()
        )
        accountBalanceRepository.insertBalance(acc)
        transactionRepository.insertTransaction(
            TransactionEntity(
                amount = BigDecimal("5000.00"),
                merchantName = "Initial Balance",
                category = "Balance Correction",
                transactionType = TransactionType.INCOME,
                dateTime = LocalDateTime.now().minusDays(2),
                accountId = acc.id,
                fromAccount = "2121",
                uuid = "uuid-merge-init"
            )
        )
        // Export a second backup containing a new expense of 800.00 on the same account (with earlier account timestamp so balance isn't overwritten)
        val extZip = File(context.cacheDir, "merge_new_txn.zip")
        val extJson = """
            {
              "_format": "Vittify Backup v1.0",
              "metadata": {
                "export_id": "exp-merge-bal",
                "app_version": "1.0.0",
                "database_version": 65,
                "device": "Other",
                "statistics": {}
              },
              "database": {
                "account_balances": [
                  { "id": "${acc.id}", "bankName": "Kotak Bank", "accountLast4": "2121", "balance": "4200.00", "currency": "INR", "timestamp": "${LocalDateTime.now().minusDays(5)}", "updatedAt": "${LocalDateTime.now().minusDays(5)}" }
                ],
                "transactions": [
                  { "id": 501, "amount": "800.00", "merchantName": "Merged Expense", "category": "Shopping", "transactionType": "EXPENSE", "dateTime": "${LocalDateTime.now().minusDays(1)}", "fromAccount": "2121", "accountId": "${acc.id}", "uuid": "uuid-merged-exp-800" }
                ]
              }
            }
        """.trimIndent()
        ZipOutputStream(FileOutputStream(extZip)).use { zos ->
            zos.putNextEntry(ZipEntry("backup.json"))
            zos.write(extJson.toByteArray())
            zos.closeEntry()
        }
        val mergeNewRes = backupImporter.importBackup(Uri.fromFile(extZip), ImportStrategy.MERGE)
        extZip.delete()

        val balanceAfterMerge = accountBalanceRepository.getAccountById(acc.id)!!.balance
        val auditAfterMerge = dataSanitizationRepository.runFullAudit(
            p2pPreferences.getDeviceId(), null, emptySet(), emptySet()
        )
        val mergeDisc = auditAfterMerge.accounts.discrepancies.firstOrNull { it.account.id == acc.id }

        // Part C: ImportWizard autoMapTransactions silently misroutes a transfer whose destination account is missing/deleted
        val bankA = AccountBalanceEntity(id = "acc-wiz-a", bankName = "Bank A", accountLast4 = "1111", balance = BigDecimal("1000.00"))
        val bankB = AccountBalanceEntity(id = "acc-wiz-b", bankName = "Bank B", accountLast4 = "2222", balance = BigDecimal("2000.00"))
        accountBalanceRepository.insertBalance(bankA)
        accountBalanceRepository.insertBalance(bankB)
        // Transfer from Bank A (1111) to deleted Bank C (9999) where toAccountId is null
        transactionRepository.insertTransaction(
            TransactionEntity(
                amount = BigDecimal("250.00"),
                merchantName = "Transfer to Deleted C",
                category = "Self Transfer",
                transactionType = TransactionType.TRANSFER,
                dateTime = LocalDateTime.now(),
                accountId = bankA.id,
                fromAccountId = bankA.id,
                toAccountId = null,
                fromAccount = "1111",
                toAccount = "9999",
                uuid = "uuid-wiz-orphan-dest"
            )
        )
        val wizZip = exportZip()
        val vm = createImportWizardViewModel()
        waitUntil { vm.uiState.value.existingCategories.isNotEmpty() }
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            vm.selectSource(ImportSource.VITTIFY)
            vm.parseSelectedFile(Uri.fromFile(wizZip))
        }
        waitUntil { !vm.uiState.value.isParsing && vm.uiState.value.currentStep != ImportWizardStep.PARSING }
        val transferPreview = vm.uiState.value.transactions.firstOrNull { it.merchantName == "Transfer to Deleted C" }

        val report = buildString {
            appendLine("Part A - Orphaned backup entities -> REPLACE_ALL=$orphanReplaceRes, MERGE=$orphanMergeRes")
            appendLine("Part B - MERGE new 800.00 expense -> result=$mergeNewRes, Balance=$balanceAfterMerge (Expected=4200.00), AuditExpected=${mergeDisc?.expectedBalance}, Discrepancy=${mergeDisc?.discrepancy}")
            appendLine("Part C - ImportWizard transfer to deleted '9999' auto-mapped to: mappedToAccountId=${transferPreview?.mappedToAccountId}, toBankName=${transferPreview?.toBankName} (silently hijacked to Bank B!)")
        }
        recordProof("BACKUP_BUG_11_ORPHAN_FK_MERGE_BALANCE_AND_TRANSFER_HIJACK", report)

        assertTrue("Orphaned backup entities crashed REPLACE_ALL: $orphanReplaceRes", orphanReplaceRes is ImportResult.Success)
        assertTrue("Orphaned backup entities crashed MERGE: $orphanMergeRes", orphanMergeRes is ImportResult.Success)
        assertEquals(0, BigDecimal("4200.00").compareTo(balanceAfterMerge))
        assertEquals("Merge left account discrepancy: $mergeDisc", null, mergeDisc)
        assertEquals(
            "ImportWizard hijacked deleted transfer destination to ${transferPreview?.mappedToAccountId} instead of null!",
            null,
            transferPreview?.mappedToAccountId
        )
    }
}
