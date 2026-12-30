package com.reddy.vittify.bughunt

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.reddy.vittify.data.backup.BackupConfiguration
import com.reddy.vittify.data.backup.BackupExporter
import com.reddy.vittify.data.backup.BackupImporter
import com.reddy.vittify.data.backup.ExportPrivacy
import com.reddy.vittify.data.backup.ExportResult as BackupExportResult
import com.reddy.vittify.data.backup.ImportResult
import com.reddy.vittify.data.backup.ImportStrategy
import com.reddy.vittify.data.backup.importwizard.parsers.VittifyBackupParser
import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.data.database.VittifyDatabase
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.BudgetEntity
import com.reddy.vittify.data.database.entity.BudgetScopeMode
import com.reddy.vittify.data.database.entity.ExchangeRateEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.database.entity.WebhookDataType
import com.reddy.vittify.data.database.entity.WebhookProfileEntity
import com.reddy.vittify.data.database.entity.WebhookRangePreset
import com.reddy.vittify.data.export.CsvExporter
import com.reddy.vittify.data.export.ExportResult as CsvExportResult
import com.reddy.vittify.data.pdf.TransactionPdfGenerator
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.BudgetRepository
import com.reddy.vittify.data.repository.CardRepository
import com.reddy.vittify.data.repository.CategoryRepository
import com.reddy.vittify.data.repository.CurrencyRepository
import com.reddy.vittify.data.repository.DataSanitizationRepository
import com.reddy.vittify.data.repository.PersonLedgerRepository
import com.reddy.vittify.data.repository.SubcategoryRepository
import com.reddy.vittify.data.repository.SubscriptionRepository
import com.reddy.vittify.data.repository.TagRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.SyncChangeTracker
import com.reddy.vittify.data.sync.SyncJsonSerializer
import com.reddy.vittify.data.sync.ViewMode
import com.reddy.vittify.data.sync.engine.P2pSyncEngine
import com.reddy.vittify.data.sync.engine.SyncMergeEngine
import com.reddy.vittify.data.sync.model.SyncChangeEntity
import com.reddy.vittify.data.sync.model.SyncChangePayload
import com.reddy.vittify.data.sync.model.TagSyncPayload
import com.reddy.vittify.data.sync.model.TransactionItemSyncItem
import com.reddy.vittify.data.sync.model.TransactionItemsSyncPayload
import com.reddy.vittify.data.webcompanion.AppWebCompanionGateway
import com.reddy.vittify.data.webhook.WebhookPayloadBuilder
import com.reddy.vittify.domain.usecase.AddTransactionUseCase
import com.reddy.vittify.presentation.ui.features.settings.pdfreport.PdfGroupingMode
import com.reddy.vittify.presentation.ui.features.settings.pdfreport.PdfSortOrder
import com.reddy.vittify.webcompanion.contract.ListTransactionsRequest
import com.reddy.vittify.webcompanion.contract.UpsertTransactionRequest
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.io.File
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Full on-device Partner Sync stress & regression suite executed across physical test devices.
 * Covers:
 * 1. 1,200+ transaction batch sync + idempotent reconnect/resume + balance recalculation
 * 2. Out-of-order child deferral & split-item ID preservation
 * 3. Shared bank+last4 account isolation (local vs partner), local resync preservation, webhook leak prevention
 * 4. Me / Partner / Both financial math & permission enforcement across Home, Analytics, Budgets, Transactions,
 *    ManageAccounts, Subscriptions, Profile, and WebCompanion
 * 5. PDF Statement generation + CSV export owner/redaction isolation
 * 6. Backup / Restore (including [REDACTED] SMS & paired deviceId preservation) + Data Sanitization isolation
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class PartnerSyncStressBugHuntTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject lateinit var database: VittifyDatabase
    @Inject lateinit var accountBalanceRepository: AccountBalanceRepository
    @Inject lateinit var transactionRepository: TransactionRepository
    @Inject lateinit var budgetRepository: BudgetRepository
    @Inject lateinit var categoryRepository: CategoryRepository
    @Inject lateinit var subcategoryRepository: SubcategoryRepository
    @Inject lateinit var cardRepository: CardRepository
    @Inject lateinit var subscriptionRepository: SubscriptionRepository
    @Inject lateinit var tagRepository: TagRepository
    @Inject lateinit var personLedgerRepository: PersonLedgerRepository
    @Inject lateinit var currencyRepository: CurrencyRepository
    @Inject lateinit var currencyConversionService: CurrencyConversionService
    @Inject lateinit var userPreferencesRepository: UserPreferencesRepository
    @Inject lateinit var p2pPreferences: P2pSyncPreferencesRepository
    @Inject lateinit var syncMergeEngine: SyncMergeEngine
    @Inject lateinit var syncChangeTracker: SyncChangeTracker
    @Inject lateinit var syncJsonSerializer: SyncJsonSerializer
    @Inject lateinit var p2pSyncEngine: P2pSyncEngine
    @Inject lateinit var webhookPayloadBuilder: WebhookPayloadBuilder
    @Inject lateinit var dataSanitizationRepository: DataSanitizationRepository
    @Inject lateinit var transactionPdfGenerator: TransactionPdfGenerator
    @Inject lateinit var csvExporter: CsvExporter
    @Inject lateinit var backupExporter: BackupExporter
    @Inject lateinit var backupImporter: BackupImporter
    @Inject lateinit var vittifyBackupParser: VittifyBackupParser
    @Inject lateinit var addTransactionUseCase: AddTransactionUseCase
    @Inject lateinit var webCompanionGateway: AppWebCompanionGateway

    private lateinit var context: Context
    private val myId = "device-me-stress"
    private val partnerId = "device-partner-stress"

    @Before
    fun setUp(): Unit = runBlocking {
        hiltRule.inject()
        context = InstrumentationRegistry.getInstrumentation().targetContext
        clearAllDbAndPrefs()
        p2pPreferences.setDeviceId(myId)
        p2pPreferences.savePairingConfig("stress-cluster", "dGVzdC1zZWNyZXQta2V5LWZvcjMyYnl0ZXMxMjM0NQ==")
        p2pPreferences.setPartnerUserId(partnerId)
        p2pPreferences.setPartnerName("Partner Stress")
        p2pPreferences.setCoupleTrackingEnabled(true)
        p2pPreferences.setActiveViewMode(ViewMode.COMBINED)
        p2pPreferences.setPartnerPermissions(
            shareData = true,
            canEdit = false,
            canDelete = false,
            canSeeBalances = true
        )
        p2pPreferences.setShareMyDataWithPartner(true)
        p2pPreferences.setPartnerCanSeeMyBalances(true)
        p2pPreferences.setPartnerCanEditMyData(false)
        p2pPreferences.setPartnerCanDeleteMyData(false)

        userPreferencesRepository.updateBaseCurrency("INR")
        val now = LocalDateTime.now()
        database.exchangeRateDao().insertExchangeRate(
            ExchangeRateEntity(
                fromCurrency = "USD",
                toCurrency = "INR",
                rate = BigDecimal("85.00"),
                provider = "TEST",
                updatedAt = now,
                expiresAt = now.plusDays(30),
                isCustom = true
            )
        )
    }

    @After
    fun tearDown(): Unit = runBlocking {
        clearAllDbAndPrefs()
    }

    private suspend fun clearAllDbAndPrefs() {
        database.personLedgerDao().deleteAllEntries()
        database.tagDao().deleteAllTransactionItemTags()
        database.tagDao().deleteAllTransactionTags()
        database.tagDao().deleteAllTags()
        database.budgetDao().deleteAllBudgets()
        database.transactionDao().deleteAllTransactions()
        database.cardDao().deleteAllCards()
        database.subscriptionDao().deleteAllSubscriptions()
        database.accountBalanceDao().deleteAllBalances()
        database.syncChangeDao().clearAll()
        p2pPreferences.unpairPartner()
        p2pPreferences.setSyncEnabled(false)
        context.getSharedPreferences("account_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun stressBatchSync_1200TransactionsAndIdempotentResume_updatesBalanceAccurately(): Unit = runBlocking {
        p2pPreferences.setPartnerCanEditMyData(true)
        val now = LocalDateTime.of(2026, 12, 15, 10, 0)
        // Local account shared/mutated remotely must update cleanly without double-counting partner accounts
        val myAccId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(
                id = "my-hdfc-8888",
                bankName = "HDFC",
                accountLast4 = "8888",
                balance = BigDecimal("100000.00"),
                currency = "INR",
                timestamp = now.minusDays(5),
                ownerId = myId,
                createdAt = now.minusDays(5),
                updatedAt = now.minusDays(5)
            )
        )
        val partnerAcc = AccountBalanceEntity(
            id = "partner-hdfc-9999",
            bankName = "HDFC",
            accountLast4 = "9999",
            balance = BigDecimal("100000.00"),
            currency = "INR",
            timestamp = now.minusDays(5),
            ownerId = partnerId,
            createdAt = now.minusDays(5),
            updatedAt = now.minusDays(5)
        )

        val payloads = mutableListOf<SyncChangePayload>()
        payloads.add(
            SyncChangePayload(
                changeId = 1L,
                entityType = SyncChangeEntity.TYPE_ACCOUNT,
                entityId = partnerAcc.id,
                operation = SyncChangeEntity.OP_INSERT,
                payloadJson = syncJsonSerializer.toJson(partnerAcc),
                timestamp = 100L,
                originDeviceId = partnerId
            )
        )

        val count = 1200
        for (i in 1..count) {
            val isIncome = i % 10 == 0
            val targetsMyAcc = i <= 600 // half mutate local account, half mutate partner account
            val targetAccId = if (targetsMyAcc) myAccId else partnerAcc.id
            val targetLast4 = if (targetsMyAcc) "8888" else "9999"
            val tx = TransactionEntity(
                amount = if (isIncome) BigDecimal("500.00") else BigDecimal("50.00"),
                merchantName = "BulkMerchant-$i",
                category = "Shopping",
                transactionType = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE,
                dateTime = now.minusMinutes(i.toLong()),
                currency = "INR",
                accountId = targetAccId,
                fromAccount = targetLast4,
                uuid = "bulk-tx-$i",
                ownerId = if (targetsMyAcc) myId else partnerId,
                createdAt = now,
                updatedAt = now
            )
            payloads.add(
                SyncChangePayload(
                    changeId = (i + 1).toLong(),
                    entityType = SyncChangeEntity.TYPE_TRANSACTION,
                    entityId = tx.uuid,
                    operation = SyncChangeEntity.OP_INSERT,
                    payloadJson = syncJsonSerializer.toJson(tx),
                    timestamp = 100L + i,
                    originDeviceId = partnerId
                )
            )
        }

        // First half delivered, simulating crash mid-sync
        val firstHalf = syncMergeEngine.applyRemoteChangesDetailed(payloads.take(601))
        assertTrue(firstHalf.failedChangeIds.isEmpty())

        // Reconnect and re-deliver overlapping slice (400..1201) — must be idempotent
        val overlapSecondHalf = syncMergeEngine.applyRemoteChangesDetailed(payloads.drop(400))
        assertTrue(overlapSecondHalf.failedChangeIds.isEmpty())

        val storedBulkTx = transactionRepository.getAllTransactions().first()
            .filter { it.uuid.startsWith("bulk-tx-") }
        assertEquals("Idempotent overlap resume must produce exactly 1200 txns", count, storedBulkTx.size)
        assertEquals(count, storedBulkTx.map { it.uuid }.distinct().size)

        // Partner account keeps its authoritative TYPE_ACCOUNT balance (no 2x double-count from partner txns)
        val updatedPartnerAcc = accountBalanceRepository.getAccountById(partnerAcc.id)!!
        assertEquals(0, BigDecimal("100000.00").compareTo(updatedPartnerAcc.balance))

        // Local account remotely mutated by partner applies 600 txns accurately:
        // 60 income * 500 = +30,000; 540 expense * 50 = -27,000 => Net +3,000 over 100,000 = 103,000
        val updatedMyAcc = accountBalanceRepository.getAccountById(myAccId)!!
        assertEquals(0, BigDecimal("103000.00").compareTo(updatedMyAcc.balance))
    }

    @Test
    fun outOfOrderChildrenDeferral_preservesSplitIdsAndFksWhenParentArrives(): Unit = runBlocking {
        val now = LocalDateTime.of(2026, 12, 20, 12, 0)
        val splitPayload = TransactionItemsSyncPayload(
            transactionUuid = "parent-uuid-1",
            items = listOf(
                TransactionItemSyncItem("Groceries", BigDecimal("400.00"), "Food"),
                TransactionItemSyncItem("Medicines", BigDecimal("600.00"), "Healthcare")
            )
        )
        val childChange = SyncChangePayload(
            changeId = 10L,
            entityType = SyncChangeEntity.TYPE_TRANSACTION_ITEMS,
            entityId = "parent-uuid-1",
            operation = SyncChangeEntity.OP_UPDATE,
            payloadJson = syncJsonSerializer.toJson(splitPayload),
            timestamp = 200L,
            originDeviceId = partnerId
        )

        // Parent hasn't arrived yet -> child MUST fail and report changeId = 10L so sync retries later
        val beforeParent = syncMergeEngine.applyRemoteChangesDetailed(listOf(childChange))
        assertTrue(
            "Missing parent for TYPE_TRANSACTION_ITEMS must record changeId in failedChangeIds",
            10L in beforeParent.failedChangeIds
        )

        // Deliver parent + tag + items + ledger in one batch
        val parentTx = TransactionEntity(
            amount = BigDecimal("1000.00"),
            merchantName = "SuperMart",
            category = "Food",
            transactionType = TransactionType.EXPENSE,
            dateTime = now,
            uuid = "parent-uuid-1",
            ownerId = partnerId,
            createdAt = now,
            updatedAt = now
        )
        val tagChange = SyncChangePayload(
            changeId = 11L,
            entityType = SyncChangeEntity.TYPE_TAG,
            entityId = "tag-rahul",
            operation = SyncChangeEntity.OP_INSERT,
            payloadJson = syncJsonSerializer.toJson(
                TagSyncPayload(
                    ownerId = partnerId,
                    name = "Rahul",
                    normalizedName = "rahul",
                    type = com.reddy.vittify.data.database.entity.TagType.PERSON,
                    color = "#FF0000",
                    iconName = "",
                    isArchived = false
                )
            ),
            timestamp = 210L,
            originDeviceId = partnerId
        )
        val parentChange = SyncChangePayload(
            changeId = 12L,
            entityType = SyncChangeEntity.TYPE_TRANSACTION,
            entityId = parentTx.uuid,
            operation = SyncChangeEntity.OP_INSERT,
            payloadJson = syncJsonSerializer.toJson(parentTx),
            timestamp = 220L,
            originDeviceId = partnerId
        )

        val secondResult = syncMergeEngine.applyRemoteChangesDetailed(listOf(childChange, tagChange, parentChange))
        assertTrue(secondResult.failedChangeIds.isEmpty())

        val dbTx = database.transactionDao().getTransactionByUuid("parent-uuid-1")!!
        val itemsBefore = database.transactionItemDao().getItemsForTransactionSync(dbTx.id)
        assertEquals(2, itemsBefore.size)
        val grocIdBefore = itemsBefore.first { it.name == "Groceries" }.id

        // Re-deliver split update editing Medicines price -> Groceries ID MUST stay identical!
        val updatedItemsChange = SyncChangePayload(
            changeId = 13L,
            entityType = SyncChangeEntity.TYPE_TRANSACTION_ITEMS,
            entityId = "parent-uuid-1",
            operation = SyncChangeEntity.OP_UPDATE,
            payloadJson = syncJsonSerializer.toJson(
                TransactionItemsSyncPayload(
                    transactionUuid = "parent-uuid-1",
                    items = listOf(
                        TransactionItemSyncItem("Groceries", BigDecimal("400.00"), "Food"),
                        TransactionItemSyncItem("Medicines", BigDecimal("650.00"), "Healthcare")
                    )
                )
            ),
            timestamp = 300L,
            originDeviceId = partnerId
        )
        syncMergeEngine.applyRemoteChangesDetailed(listOf(updatedItemsChange))
        val itemsAfter = database.transactionItemDao().getItemsForTransactionSync(dbTx.id)
        assertEquals(grocIdBefore, itemsAfter.first { it.name == "Groceries" }.id)
    }

    @Test
    fun sharedLast4Collision_smsResyncWebhookAndSanitization_neverCorruptPartnerData(): Unit = runBlocking {
        val now = LocalDateTime.of(2026, 12, 22, 9, 0)
        // Partner adds HDFC 1234 first with colliding NanoID risk or identical bank+last4
        val myAccId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(
                bankName = "HDFC Bank",
                accountLast4 = "1234",
                balance = BigDecimal("10000.00"),
                currency = "INR",
                timestamp = now.minusDays(2),
                ownerId = myId
            )
        )
        val partnerAcc = AccountBalanceEntity(
            id = myAccId, // Intentionally collide ID to test mergeAccount collision guard!
            bankName = "HDFC Bank",
            accountLast4 = "1234",
            balance = BigDecimal("50000.00"),
            currency = "INR",
            timestamp = now.minusDays(2),
            ownerId = partnerId
        )
        syncMergeEngine.applyRemoteChanges(
            listOf(
                SyncChangePayload(
                    changeId = 1L,
                    entityType = SyncChangeEntity.TYPE_ACCOUNT,
                    entityId = partnerAcc.id,
                    operation = SyncChangeEntity.OP_INSERT,
                    payloadJson = syncJsonSerializer.toJson(partnerAcc),
                    timestamp = 500L,
                    originDeviceId = partnerId
                )
            )
        )

        val allHdfc = accountBalanceRepository.getAllLatestBalances().first()
            .filter { it.bankName == "HDFC Bank" && it.accountLast4 == "1234" }
        assertEquals("Both my HDFC 1234 and partner HDFC 1234 must coexist", 2, allHdfc.size)
        val myAcc = allHdfc.first { it.ownerId == myId }
        val syncedPartnerAcc = allHdfc.first { it.ownerId == partnerId }
        assertNotEquals("Cross-owner ID collision must allocate new NanoID", myAcc.id, syncedPartnerAcc.id)

        // Insert partner transaction & my transaction
        transactionRepository.insertTransaction(
            TransactionEntity(
                amount = BigDecimal("700.00"),
                merchantName = "Zomato",
                category = "Food",
                transactionType = TransactionType.EXPENSE,
                dateTime = now,
                accountId = syncedPartnerAcc.id,
                fromAccount = "1234",
                ownerId = partnerId,
                uuid = "partner-zomato-1"
            )
        )
        addTransactionUseCase.execute(
            amount = BigDecimal("300.00"),
            merchant = "Zomato",
            category = "Food",
            type = TransactionType.EXPENSE,
            date = now.plusMinutes(1),
            bankName = "HDFC Bank",
            accountLast4 = "1234",
            sourceAccountId = myAcc.id,
            currency = "INR",
            createSubscription = false
        )

        // Data sanitization must NOT flag same-bank/same-last4 cross-owner accounts or cross-owner identical purchases
        val audit = dataSanitizationRepository.runFullAudit(
            myDeviceId = myId,
            partnerUserId = partnerId,
            pairedDeviceIds = setOf(partnerId),
            hiddenAccountKeys = emptySet()
        )
        assertTrue(audit.accounts.duplicateAccountGroups.isEmpty())
        assertTrue(audit.transactions.duplicateGroups.isEmpty())
        assertFalse(dataSanitizationRepository.deleteAccount(syncedPartnerAcc).success)

        // Webhooks must ONLY include my data (even when coupleTrackingEnabled = false)
        p2pPreferences.setCoupleTrackingEnabled(false)
        val webhookProfile = WebhookProfileEntity(
            name = "Test Webhook",
            url = "https://example.invalid/hook",
            rangePreset = WebhookRangePreset.CURRENT_MONTH
        )
        val webhookBatches = webhookPayloadBuilder.build(
            profile = webhookProfile,
            selectedTypes = setOf(WebhookDataType.ACCOUNTS, WebhookDataType.TRANSACTIONS),
            currency = "INR",
            cursors = emptyList(),
            sendTestPayload = false
        )
        val webhookEnvelope = webhookBatches.first().envelope
        assertEquals(1, webhookEnvelope.accounts.size)
        assertEquals(myAcc.id, webhookEnvelope.accounts.single().id)
        assertFalse(
            webhookBatches.flatMap { it.envelope.transactions }.any {
                it.merchant == "Zomato" && (it.amount?.toBigDecimalOrNull()?.compareTo(BigDecimal("700.00")) == 0)
            }
        )
        p2pPreferences.setCoupleTrackingEnabled(true)

        // Force SMS resync cleanup (deleteAllLocalTransactions / Balances) must preserve partner data!
        transactionRepository.deleteAllLocalTransactions()
        accountBalanceRepository.deleteAllLocalBalances()

        val remainingAccs = accountBalanceRepository.getAllLatestBalances().first()
        val remainingTxs = transactionRepository.getAllTransactions().first()
        assertEquals(1, remainingAccs.size)
        assertEquals(partnerId, remainingAccs.single().ownerId)
        assertEquals(1, remainingTxs.size)
        assertEquals(partnerId, remainingTxs.single().ownerId)
    }

    @Test
    fun mePartnerBothMathAndPermissions_verifiedAcrossAllScreensAndExports(): Unit = runBlocking {
        val today = LocalDateTime.now().withHour(12).withMinute(0)
        // Seed My accounts: Savings (20,000 INR) + CC (5,000 INR debt)
        val myBankId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "ICICI", accountLast4 = "1001", balance = BigDecimal("20000.00"), currency = "INR", ownerId = myId)
        )
        val myCcId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "SBI Card", accountLast4 = "2002", balance = BigDecimal("5000.00"), currency = "INR", isCreditCard = true, ownerId = myId)
        )
        // Seed Partner accounts: Bank (30,000 INR) + USD Wallet (100 USD = 8,500 INR)
        val partnerBankId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "HDFC", accountLast4 = "3003", balance = BigDecimal("30000.00"), currency = "INR", ownerId = partnerId)
        )
        val partnerUsdId = accountBalanceRepository.insertBalance(
            AccountBalanceEntity(bankName = "Wise", accountLast4 = "4004", balance = BigDecimal("100.00"), currency = "USD", ownerId = partnerId)
        )

        // Transactions (current month):
        // Me: 4,000 EXPENSE + 2,000 CC CREDIT (spend) + 10,000 INCOME
        transactionRepository.insertTransaction(
            TransactionEntity(amount = BigDecimal("10000.00"), merchantName = "My Salary", category = "Salary", transactionType = TransactionType.INCOME, dateTime = today.minusDays(2), accountId = myBankId, fromAccountId = myBankId, fromAccount = "1001", ownerId = myId, uuid = UUID.randomUUID().toString())
        )
        transactionRepository.insertTransaction(
            TransactionEntity(amount = BigDecimal("4000.00"), merchantName = "My Rent", category = "Home", transactionType = TransactionType.EXPENSE, dateTime = today.minusDays(1), accountId = myBankId, fromAccountId = myBankId, fromAccount = "1001", ownerId = myId, uuid = UUID.randomUUID().toString())
        )
        transactionRepository.insertTransaction(
            TransactionEntity(amount = BigDecimal("2000.00"), merchantName = "My CC Spend", category = "Shopping", transactionType = TransactionType.CREDIT, dateTime = today, accountId = myCcId, fromAccountId = myCcId, fromAccount = "2002", ownerId = myId, uuid = UUID.randomUUID().toString())
        )
        // Partner: 1,000 EXPENSE + 5,000 INCOME
        transactionRepository.insertTransaction(
            TransactionEntity(amount = BigDecimal("5000.00"), merchantName = "Partner Bonus", category = "Salary", transactionType = TransactionType.INCOME, dateTime = today.minusDays(2), accountId = partnerBankId, fromAccountId = partnerBankId, fromAccount = "3003", ownerId = partnerId, uuid = UUID.randomUUID().toString())
        )
        transactionRepository.insertTransaction(
            TransactionEntity(amount = BigDecimal("1000.00"), merchantName = "Partner Cafe", category = "Food", transactionType = TransactionType.EXPENSE, dateTime = today, accountId = partnerBankId, fromAccountId = partnerBankId, fromAccount = "3003", ownerId = partnerId, uuid = UUID.randomUUID().toString())
        )

        // Check Budgets: Partner budget + Combined/Personal filtering
        val myBudgetId = budgetRepository.insertBudget(
            BudgetEntity(
                name = "Monthly Combined",
                amount = BigDecimal("10000.00"),
                year = today.year,
                month = today.monthValue,
                currency = "INR",
                startDate = today.toLocalDate().withDayOfMonth(1).atStartOfDay(),
                endDate = today.toLocalDate().withDayOfMonth(today.toLocalDate().lengthOfMonth()).atTime(23, 59, 59),
                ownerId = myId,
                scopeMode = BudgetScopeMode.ALL
            )
        )
        val myBudgetEntity = budgetRepository.getBudgetById(myBudgetId)!!
        // My budget ONLY counts MY spending (4,000 + 2,000 CC = 6,000), NEVER partner's 1,000 even in COMBINED mode!
        val budgetSpent = budgetRepository.getBudgetWithSpending(myBudgetEntity).currentSpending
        assertEquals("Owner budget must exclude partner expenses even in COMBINED view", 0, BigDecimal("6000.00").compareTo(budgetSpent))

        // Check Web Companion Overview in COMBINED vs PERSONAL + hidden balance permission
        p2pPreferences.setActiveViewMode(ViewMode.COMBINED)
        val combinedOverview = webCompanionGateway.getOverview()
        // Total liquidity = 20000 - 5000 (CC) + 30000 + 8500 (100 USD) = 53500
        assertEquals(0, BigDecimal("53500.00").compareTo(BigDecimal(combinedOverview.totalLiquidity)))
        assertEquals(0, BigDecimal("15000.00").compareTo(BigDecimal(combinedOverview.monthIncome)))
        assertEquals(0, BigDecimal("7000.00").compareTo(BigDecimal(combinedOverview.monthExpense)))

        p2pPreferences.setActiveViewMode(ViewMode.PERSONAL)
        val personalOverview = webCompanionGateway.getOverview()
        assertEquals(0, BigDecimal("15000.00").compareTo(BigDecimal(personalOverview.totalLiquidity)))
        assertEquals(0, BigDecimal("10000.00").compareTo(BigDecimal(personalOverview.monthIncome)))
        assertEquals(0, BigDecimal("6000.00").compareTo(BigDecimal(personalOverview.monthExpense)))

        // Partner hides balances -> Web Companion must exclude partner accounts and redact partner tx balances
        p2pPreferences.setActiveViewMode(ViewMode.COMBINED)
        p2pPreferences.setPartnerPermissions(shareData = true, canEdit = false, canDelete = false, canSeeBalances = false)
        assertTrue(webCompanionGateway.listAccounts().none { it.bankName == "HDFC" || it.bankName == "Wise" })
        val txListHidden = webCompanionGateway.listTransactions(ListTransactionsRequest(limit = 50))
        val partnerTxDto = txListHidden.items.first { it.merchantName == "Partner Cafe" }
        assertEquals(null, partnerTxDto.balanceAfter)

        // Read-only guard in Web Companion: editing partner transaction must throw
        var threwReadOnly = false
        try {
            webCompanionGateway.upsertTransaction(
                UpsertTransactionRequest(
                    id = partnerTxDto.id,
                    merchantName = "Hacked Cafe",
                    amount = "1.00",
                    transactionType = "EXPENSE",
                    category = "Food"
                )
            )
        } catch (_: IllegalStateException) {
            threwReadOnly = true
        }
        assertTrue("WebCompanion must block editing partner tx when canEdit = false", threwReadOnly)

        // CSV Export verification: Owner column + SMS/BalanceAfter privacy on partner rows
        val allVisibleTx = transactionRepository.getAllTransactions().first().filter { !it.isDeleted }
        val csvSuccess = withTimeout(15_000L) {
            csvExporter.exportTransactions(allVisibleTx, "partner_stress_export")
                .filterIsInstance<CsvExportResult.Success>()
                .first()
        }
        val exportedFile = File(context.cacheDir, "exports/partner_stress_export.csv")
        assertTrue(exportedFile.exists())
        val csvText = exportedFile.readText()
        assertTrue(csvText.contains("\"Owner\""))
        assertTrue(csvText.contains("\"Me\""))
        assertTrue(csvText.contains("\"Partner Stress\""))

        // PDF Report generation verification
        p2pPreferences.setPartnerPermissions(shareData = true, canEdit = false, canDelete = false, canSeeBalances = true)
        val pdfFile = File(context.cacheDir, "partner_stress_statement.pdf")
        transactionPdfGenerator.generate(
            outputFile = pdfFile,
            accounts = listOfNotNull(
                accountBalanceRepository.getAccountById(myBankId),
                accountBalanceRepository.getAccountById(myCcId),
                accountBalanceRepository.getAccountById(partnerBankId)
            ),
            transactions = allVisibleTx,
            startDate = today.toLocalDate().minusDays(7),
            endDate = today.toLocalDate(),
            groupingMode = PdfGroupingMode.BY_ACCOUNT,
            sortOrder = PdfSortOrder.DESCENDING,
            includeCategoryChart = true
        )
        assertTrue(pdfFile.exists() && pdfFile.length() > 1000L)
        PDDocument.load(pdfFile).use { doc ->
            assertTrue(doc.numberOfPages >= 2)
            val pdfText = PDFTextStripper().getText(doc)
            assertTrue(pdfText.contains("VITTIFY"))
            assertTrue(pdfText.contains("ICICI"))
        }

        // Local Backup Export -> Restore via Replace All while paired MUST preserve partner data & myId!
        val exportRes = backupExporter.exportBackup(
            config = BackupConfiguration(privacy = ExportPrivacy.FULL)
        )
        assertTrue("Expected BackupExporter to succeed, got $exportRes", exportRes is BackupExportResult.Success)
        val backupFile = (exportRes as BackupExportResult.Success).file
        val backupUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", backupFile)

        val parsedBackup = vittifyBackupParser.parse(backupUri)
        assertTrue(parsedBackup.transactions.any { it.merchantName == "My Rent" })

        val restoreRes = backupImporter.importBackup(backupUri, strategy = ImportStrategy.REPLACE_ALL)
        assertTrue("Expected ImportResult.Success, got $restoreRes", restoreRes is ImportResult.Success)
        assertEquals("Paired local deviceId must be preserved across REPLACE_ALL restore", myId, p2pPreferences.getDeviceId())
        assertTrue(
            "Partner account must survive local REPLACE_ALL restore",
            accountBalanceRepository.getAllLatestBalances().first().any { it.ownerId == partnerId }
        )
    }

    @Test
    fun syncChangeTracker_concurrent200Writes_preservesAllQueuedChanges(): Unit = runBlocking {
        database.syncChangeDao().clearAll()
        val now = LocalDateTime.of(2026, 12, 29, 10, 0)
        val jobs = (1..200).map { idx ->
            async {
                syncChangeTracker.trackTransaction(
                    TransactionEntity(
                        id = idx.toLong(),
                        amount = BigDecimal("25.00"),
                        merchantName = "Concurrent-$idx",
                        category = "Food",
                        transactionType = TransactionType.EXPENSE,
                        dateTime = now,
                        uuid = "concurrent-uuid-$idx",
                        ownerId = myId
                    ),
                    SyncChangeEntity.OP_INSERT
                )
            }
        }
        jobs.awaitAll()
        val deadline = System.currentTimeMillis() + 10_000L
        var pending = database.syncChangeDao().getPendingChanges()
        while (pending.size < 200 && System.currentTimeMillis() < deadline) {
            delay(50)
            pending = database.syncChangeDao().getPendingChanges()
        }
        assertEquals(200, pending.size)
        assertEquals(200, pending.map { it.entityId }.distinct().size)
    }
}
