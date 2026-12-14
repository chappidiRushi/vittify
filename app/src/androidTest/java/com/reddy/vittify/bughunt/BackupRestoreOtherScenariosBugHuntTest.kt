package com.reddy.vittify.bughunt

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import com.reddy.vittify.data.backup.BackupConfiguration
import com.reddy.vittify.data.backup.BackupExporter
import com.reddy.vittify.data.backup.BackupImporter
import com.reddy.vittify.data.backup.ExportResult
import com.reddy.vittify.data.backup.ImportResult
import com.reddy.vittify.data.backup.ImportStrategy
import com.reddy.vittify.data.backup.importwizard.ImportSource
import com.reddy.vittify.data.backup.importwizard.parsers.CashewSqliteParser
import com.reddy.vittify.data.backup.importwizard.parsers.CsvImportParser
import com.reddy.vittify.data.backup.importwizard.parsers.ExcelImportParser
import com.reddy.vittify.data.backup.importwizard.parsers.VittifyBackupParser
import com.reddy.vittify.data.backup.importwizard.templates.CsvTemplateGenerator
import com.reddy.vittify.data.backup.importwizard.templates.ExcelTemplateGenerator
import com.reddy.vittify.data.cloud.CloudFileInfo
import com.reddy.vittify.data.cloud.CloudProviderConfig
import com.reddy.vittify.data.cloud.CloudProviderType
import com.reddy.vittify.data.cloud.SyncStatus
import com.reddy.vittify.data.cloud.engine.CloudBackupManager
import com.reddy.vittify.data.cloud.engine.CloudSyncEngine
import com.reddy.vittify.data.cloud.providers.WebDavStorageProvider
import com.reddy.vittify.data.cloud.security.BackupEncryptionEngine
import com.reddy.vittify.data.cloud.security.CloudCredentialStore
import com.reddy.vittify.data.database.VittifyDatabase
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.BudgetEntity
import com.reddy.vittify.data.database.entity.BudgetPeriod
import com.reddy.vittify.data.database.entity.BudgetTrackType
import com.reddy.vittify.data.database.entity.BudgetType
import com.reddy.vittify.data.database.entity.CardEntity
import com.reddy.vittify.data.database.entity.CardType
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.CategoryType
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.database.entity.SubscriptionEntity
import com.reddy.vittify.data.database.entity.SubscriptionState
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.export.CsvExporter
import com.reddy.vittify.data.generator.RandomDataGeneratorService
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.BudgetRepository
import com.reddy.vittify.data.repository.CategoryRepository
import com.reddy.vittify.data.repository.SubcategoryRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.engine.P2pSyncEngine
import com.reddy.vittify.data.sync.security.P2pCryptoEngine
import com.reddy.vittify.presentation.ui.features.onboarding.OnBoardingViewModel
import com.reddy.vittify.presentation.ui.features.settings.cloudbackup.BackupSyncViewModel
import com.reddy.vittify.presentation.ui.features.settings.importwizard.ImportWizardStep
import com.reddy.vittify.presentation.ui.features.settings.importwizard.ImportWizardViewModel
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Emulator bug-hunting suite targeting OTHER backup, restore, import, export, and sync scenarios:
 * - Cross-device / post-reinstall ownerId re-backup loss
 * - Couple Mode partner attribution wipe in Import Wizard
 * - Onboarding restore overwriting restored main_account preference
 * - Tampered/corrupted backup _checksum validation
 * - CloudSyncEngine (E2E bypass, substring deviceId skip, deleting un-republished peer snapshots)
 * - WebDavStorageProvider base-path doubling on standard root-relative <D:href>
 * - CloudBackupManager E2E enabled + blank passphrase silent plaintext upload
 * - CSV Export -> CSV Import round-trip
 * - Excel Template -> Excel Import parser & Import Wizard
 * - Cashew SQLite parser & Import Wizard
 * - ImportWizardViewModel.updateAccount side effects
 * - BudgetEntity numeric accountIds stale mapping after restore
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class BackupRestoreOtherScenariosBugHuntTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject lateinit var database: VittifyDatabase
    @Inject lateinit var backupExporter: BackupExporter
    @Inject lateinit var backupImporter: BackupImporter
    @Inject lateinit var cashewSqliteParser: CashewSqliteParser
    @Inject lateinit var vittifyBackupParser: VittifyBackupParser
    @Inject lateinit var excelImportParser: ExcelImportParser
    @Inject lateinit var csvImportParser: CsvImportParser
    @Inject lateinit var excelTemplateGenerator: ExcelTemplateGenerator
    @Inject lateinit var csvTemplateGenerator: CsvTemplateGenerator
    @Inject lateinit var csvExporter: CsvExporter
    @Inject lateinit var categoryRepository: CategoryRepository
    @Inject lateinit var subcategoryRepository: SubcategoryRepository
    @Inject lateinit var accountBalanceRepository: AccountBalanceRepository
    @Inject lateinit var transactionRepository: TransactionRepository
    @Inject lateinit var budgetRepository: BudgetRepository
    @Inject lateinit var dataSanitizationRepository: com.reddy.vittify.data.repository.DataSanitizationRepository
    @Inject lateinit var userPreferencesRepository: UserPreferencesRepository
    @Inject lateinit var p2pPreferences: P2pSyncPreferencesRepository
    @Inject lateinit var p2pSyncEngine: P2pSyncEngine
    @Inject lateinit var p2pCryptoEngine: P2pCryptoEngine
    @Inject lateinit var cloudBackupManager: CloudBackupManager
    @Inject lateinit var cloudSyncEngine: CloudSyncEngine
    @Inject lateinit var cloudCredentialStore: CloudCredentialStore
    @Inject lateinit var backupEncryptionEngine: BackupEncryptionEngine
    @Inject lateinit var webDavProvider: WebDavStorageProvider
    @Inject lateinit var googleDriveProvider: com.reddy.vittify.data.cloud.providers.GoogleDriveStorageProvider
    @Inject lateinit var randomDataGeneratorService: RandomDataGeneratorService

    private lateinit var context: Context

    @Before
    fun setUp() {
        hiltRule.inject()
        context = InstrumentationRegistry.getInstrumentation().targetContext
        BugHuntTestHarness.grantRuntimePermissions()
        runBlocking {
            clearAllTables()
            p2pPreferences.setDeviceId("device-test-primary")
            p2pPreferences.setPartnerUserId(null)
            cloudCredentialStore.setActiveProviderType(CloudProviderType.LOCAL_ONLY)
            cloudCredentialStore.setE2eEncryptionEnabled(false)
            cloudCredentialStore.setE2ePassphrase("")
            context.getSharedPreferences("vittify_prefs", Context.MODE_PRIVATE).edit().clear().commit()
            context.getSharedPreferences("account_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    private suspend fun insertAccountReturningId(entity: AccountBalanceEntity): String {
        database.accountBalanceDao().insertBalance(entity)
        return entity.id
    }

    private suspend fun clearAllTables() {
        database.ruleApplicationDao().deleteAllApplications()
        database.ruleDao().deleteAllRules()
        database.transactionItemDao().deleteAllItems()
        database.transactionDao().deleteAllTransactions()
        database.budgetDao().deleteAllBudgets()
        database.subscriptionDao().deleteAllSubscriptions()
        database.cardDao().deleteAllCards()
        database.accountBalanceDao().deleteAllBalances()
        database.merchantMappingDao().deleteAllMappings()
        database.unrecognizedSmsDao().deleteAll()
        database.exchangeRateDao().deleteAllRates()
        database.subcategoryDao().deleteNonSystemSubcategories()
        database.categoryDao().deleteNonSystemCategories()
    }

    private fun recordProof(bugId: String, details: String) {
        val line = "PROOF [$bugId] $details"
        Log.e("VittifyBugHuntReport", line)
        BugHuntTestHarness.writeReportFile("backup_other_bugs.txt", line, context)
    }

    private fun readBackupJsonFromZip(zipFile: File): String {
        ZipFile(zipFile).use { zip ->
            val entry = zip.getEntry("backup.json")
            requireNotNull(entry) { "backup.json missing in ${zipFile.name}" }
            return zip.getInputStream(entry).bufferedReader().use { it.readText() }
        }
    }

    private suspend fun createImportWizardViewModel(): ImportWizardViewModel {
        return withContext(Dispatchers.Main) {
            ImportWizardViewModel(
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
    }

    private suspend fun createOnBoardingViewModel(): OnBoardingViewModel {
        return withContext(Dispatchers.Main) {
            OnBoardingViewModel(
                context = context,
                userPreferencesRepository = userPreferencesRepository,
                accountBalanceRepository = accountBalanceRepository,
                transactionRepository = transactionRepository,
                cloudBackupManager = cloudBackupManager,
                googleDriveProvider = googleDriveProvider,
                cloudCredentialStore = cloudCredentialStore,
                backupImporter = backupImporter,
                p2pPreferences = p2pPreferences,
                syncEngine = p2pSyncEngine,
                cryptoEngine = p2pCryptoEngine,
                randomDataGeneratorService = randomDataGeneratorService
            )
        }
    }

    private suspend fun waitUntilWizardNotParsing(vm: ImportWizardViewModel) {
        repeat(120) {
            val step = vm.uiState.value.currentStep
            if (step != ImportWizardStep.PARSING && step != ImportWizardStep.SELECT_SOURCE) return
            delay(100)
        }
    }

    private suspend fun waitUntilWizardFinishesImport(vm: ImportWizardViewModel) {
        repeat(120) {
            val step = vm.uiState.value.currentStep
            if (step == ImportWizardStep.SUCCESS || step == ImportWizardStep.PREVIEW_SUMMARY) {
                if (vm.uiState.value.errorMessage != null || step == ImportWizardStep.SUCCESS) return
            }
            delay(100)
        }
    }

    // ---------------------------------------------------------------------------------------------
    // BUG 13: Import Wizard (Vittify Backup) Wipes Partner ownerId Attribution in Couple Mode
    // ---------------------------------------------------------------------------------------------
    @Test
    fun bug13_importWizardVittify_wipesPartnerOwnerIdAttribution() = runBlocking {
        p2pPreferences.setDeviceId("my-device")
        p2pPreferences.setPartnerUserId("partner-device")

        val accId = database.accountBalanceDao().insertBalance(
            AccountBalanceEntity(
                bankName = "SBI",
                accountLast4 = "1001",
                balance = BigDecimal("10000"),
                currency = "INR",
                timestamp = LocalDateTime.now(),
                ownerId = "my-device"
            )
        )
        database.transactionDao().insertTransaction(
            TransactionEntity(
                amount = BigDecimal("400"),
                merchantName = "My Coffee",
                category = "Food & Drinks",
                transactionType = TransactionType.EXPENSE,
                dateTime = LocalDateTime.now(),
                accountId = accId.toString(),
                fromAccount = "1001",
                uuid = UUID.randomUUID().toString(),
                ownerId = "my-device"
            )
        )
        val exportRes = backupExporter.exportBackup(BackupConfiguration()) as ExportResult.Success
        // Simulate a backup file containing both my-device and partner-device records
        val partnerPatchZip = File(context.cacheDir, "bug13_couple.zip")
        val originalJson = JsonParser.parseString(readBackupJsonFromZip(exportRes.file)).asJsonObject
        val txnsArr = originalJson.getAsJsonObject("database").getAsJsonArray("transactions")
        val partnerTxn = txnsArr[0].asJsonObject.deepCopy().apply {
            addProperty("id", 999)
            addProperty("merchantName", "Partner Dinner")
            addProperty("ownerId", "partner-device")
            addProperty("uuid", UUID.randomUUID().toString())
        }
        txnsArr.add(partnerTxn)
        originalJson.addProperty("_checksum", "")
        ZipOutputStream(FileOutputStream(partnerPatchZip)).use { zos ->
            zos.putNextEntry(ZipEntry("backup.json"))
            zos.write(originalJson.toString().toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }

        clearAllTables()
        val vm = createImportWizardViewModel()
        withContext(Dispatchers.Main) {
            vm.selectSource(ImportSource.VITTIFY)
            vm.parseSelectedFile(Uri.fromFile(partnerPatchZip))
        }
        waitUntilWizardNotParsing(vm)
        withContext(Dispatchers.Main) { vm.executeImport() }
        waitUntilWizardFinishesImport(vm)

        val restoredTxns = database.transactionDao().getAllTransactions().first()
        val partnerRow = restoredTxns.firstOrNull { it.merchantName == "Partner Dinner" }
        recordProof(
            "BUG_13_IMPORT_WIZARD_WIPES_OWNER_ID",
            "Restored Partner Dinner ownerId='${partnerRow?.ownerId}' (expected 'partner-device', currentDeviceId='my-device')"
        )
        assertEquals("Partner transaction ownerId must be preserved across Vittify restore", "partner-device", partnerRow?.ownerId)
    }

    @Test
    fun importWizardVittify_crossDeviceBackupRestore_remapsForeignOwnerIdToCurrentDevice() = runBlocking {
        // Export from original device ("85ec0c77-5f4a-4000-8000-000000000001")
        val sourceDeviceId = "85ec0c77-5f4a-4000-8000-000000000001"
        p2pPreferences.setDeviceId(sourceDeviceId)
        val accId = "acc-cross-device-1"
        database.accountBalanceDao().insertBalance(
            AccountBalanceEntity(
                id = accId,
                bankName = "ICICI Bank",
                accountLast4 = "3259",
                balance = BigDecimal("436278.65"),
                currency = "INR",
                timestamp = LocalDateTime.now(),
                ownerId = sourceDeviceId
            )
        )
        database.transactionDao().insertTransaction(
            TransactionEntity(
                amount = BigDecimal("500.00"),
                merchantName = "Swiggy",
                category = "Food & Drinks",
                transactionType = TransactionType.EXPENSE,
                dateTime = LocalDateTime.now(),
                accountId = accId,
                fromAccount = "3259",
                uuid = UUID.randomUUID().toString(),
                ownerId = sourceDeviceId
            )
        )
        database.transactionDao().insertTransaction(
            TransactionEntity(
                amount = BigDecimal("120.00"),
                merchantName = "Miscellaneous",
                category = "Food & Drinks",
                subcategory = "Tea & Coffee",
                transactionType = TransactionType.EXPENSE,
                dateTime = LocalDateTime.now().minusHours(1),
                accountId = accId,
                fromAccount = "3259",
                uuid = UUID.randomUUID().toString(),
                ownerId = sourceDeviceId
            )
        )
        database.transactionDao().insertTransaction(
            TransactionEntity(
                amount = BigDecimal("80.00"),
                merchantName = "",
                category = "Transport",
                subcategory = null,
                transactionType = TransactionType.EXPENSE,
                dateTime = LocalDateTime.now().minusHours(2),
                accountId = accId,
                fromAccount = "3259",
                uuid = UUID.randomUUID().toString(),
                ownerId = sourceDeviceId
            )
        )
        database.cardDao().insertCard(
            CardEntity(
                cardLast4 = "3259",
                cardType = CardType.DEBIT,
                bankName = "ICICI Bank",
                accountLast4 = "3259",
                ownerId = sourceDeviceId
            )
        )
        database.subscriptionDao().insertSubscription(
            SubscriptionEntity(
                merchantName = "YouTube Premium",
                amount = BigDecimal("149.00"),
                billingCycle = "MONTHLY",
                nextPaymentDate = LocalDate.now().plusDays(10),
                category = "Entertainment",
                state = SubscriptionState.ACTIVE,
                ownerId = sourceDeviceId
            )
        )
        database.budgetDao().insertBudget(
            BudgetEntity(
                name = "Monthly Budget",
                amount = BigDecimal("20000.00"),
                budgetType = BudgetType.EXPENSE,
                periodType = BudgetPeriod.MONTHLY,
                trackType = BudgetTrackType.ALL_TRANSACTIONS,
                startDate = LocalDateTime.now().withDayOfMonth(1),
                endDate = LocalDateTime.now().withDayOfMonth(1).plusMonths(1).minusDays(1),
                month = LocalDate.now().monthValue,
                year = LocalDate.now().year,
                ownerId = sourceDeviceId
            )
        )
        val exportRes = backupExporter.exportBackup(BackupConfiguration()) as ExportResult.Success
        val zipFile = File(context.cacheDir, "cross_device_restore.zip").apply {
            exportRes.file.copyTo(this, overwrite = true)
        }

        // Simulate restoring on a fresh emulator with a different device ID
        clearAllTables()
        val emulatorDeviceId = "emulator-device-999"
        p2pPreferences.setDeviceId(emulatorDeviceId)

        val vm = createImportWizardViewModel()
        withContext(Dispatchers.Main) {
            vm.selectSource(ImportSource.VITTIFY)
            vm.parseSelectedFile(Uri.fromFile(zipFile))
        }
        waitUntilWizardNotParsing(vm)
        withContext(Dispatchers.Main) { vm.executeImport() }
        waitUntilWizardFinishesImport(vm)

        val audit = dataSanitizationRepository.runFullAudit(
            myDeviceId = emulatorDeviceId,
            partnerUserId = null,
            pairedDeviceIds = emptySet(),
            hiddenAccountKeys = emptySet()
        )
        assertEquals("Foreign ownership issues must be 0 after cross-device restore", 0, audit.ownership.totalForeignCount)
        assertEquals("Total ownership issues must be 0 after cross-device restore", 0, audit.ownership.totalIssuesCount)

        val restoredTxns = database.transactionDao().getAllTransactions().first()
        val miscMerchantTxn = restoredTxns.firstOrNull { it.amount.compareTo(BigDecimal("120.00")) == 0 }
        val blankMerchantTxn = restoredTxns.firstOrNull { it.amount.compareTo(BigDecimal("80.00")) == 0 }
        assertEquals("Tea & Coffee", miscMerchantTxn?.merchantName)
        assertEquals("Transport", blankMerchantTxn?.merchantName)
    }

    // ---------------------------------------------------------------------------------------------
    // BUG 14: OnBoardingViewModel.restoreLocalBackup Overwrites Restored main_account Preference
    // ---------------------------------------------------------------------------------------------
    @Test
    fun bug14_onBoardingRestoreLocalBackup_overwritesRestoredMainAccountPref() = runBlocking {
        // Seed two accounts where main_account is explicitly the SECOND account
        database.accountBalanceDao().insertBalance(
            AccountBalanceEntity(
                bankName = "ICICI Bank",
                accountLast4 = "9876",
                balance = BigDecimal("95000"),
                currency = "INR",
                timestamp = LocalDateTime.now().minusMinutes(5)
            )
        )
        database.accountBalanceDao().insertBalance(
            AccountBalanceEntity(
                bankName = "Axis Bank",
                accountLast4 = "1111",
                balance = BigDecimal("5000"),
                currency = "INR",
                timestamp = LocalDateTime.now()
            )
        )
        val prefs = context.getSharedPreferences("account_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("main_account", "ICICI Bank_9876").commit()

        val exportRes = backupExporter.exportBackup(BackupConfiguration()) as ExportResult.Success
        val zipFile = File(context.cacheDir, "bug14_main_account.zip").apply {
            exportRes.file.copyTo(this, overwrite = true)
        }
        val exportedJson = readBackupJsonFromZip(zipFile)

        clearAllTables()
        prefs.edit().clear().commit()

        val onboardingVm = createOnBoardingViewModel()
        withContext(Dispatchers.Main) {
            onboardingVm.restoreLocalBackup(Uri.fromFile(zipFile))
        }
        repeat(100) {
            if (!onboardingVm.uiState.value.isRestoring && onboardingVm.uiState.value.restoreSuccessful) return@repeat
            delay(100)
        }
        delay(200)

        val restoredMain = prefs.getString("main_account", null)
        val backupContainedMainAcc = exportedJson.contains("ICICI Bank_9876")
        recordProof(
            "BUG_14_ONBOARDING_AND_PREFS_MAIN_ACCOUNT",
            "backupContainedMainAcc=$backupContainedMainAcc; Expected restored main_account='ICICI Bank_9876', actual account_prefs.main_account='$restoredMain', vm.mainAccountKey='${onboardingVm.uiState.value.mainAccountKey}'"
        )
        assertTrue("Backup export must include account_prefs main_account", backupContainedMainAcc)
        assertEquals("Onboarding restore must preserve the user's backed-up main_account", "ICICI Bank_9876", restoredMain)
    }

    // ---------------------------------------------------------------------------------------------
    // BUG 15: Backup SHA-256 _checksum Is Ignored on Import (Silently Imports Tampered/Corrupt JSON)
    // ---------------------------------------------------------------------------------------------
    @Test
    fun bug15_tamperedBackupChecksum_silentlyAcceptedOnImport() = runBlocking {
        database.accountBalanceDao().insertBalance(
            AccountBalanceEntity(
                bankName = "Kotak",
                accountLast4 = "3322",
                balance = BigDecimal("1000"),
                currency = "INR",
                timestamp = LocalDateTime.now()
            )
        )
        database.transactionDao().insertTransaction(
            TransactionEntity(
                amount = BigDecimal("250.00"),
                merchantName = "Metro",
                category = "Transport",
                transactionType = TransactionType.EXPENSE,
                dateTime = LocalDateTime.now(),
                uuid = UUID.randomUUID().toString()
            )
        )
        val exportRes = backupExporter.exportBackup(BackupConfiguration()) as ExportResult.Success
        val jsonObj = JsonParser.parseString(readBackupJsonFromZip(exportRes.file)).asJsonObject
        val checksumBeforeTamper = jsonObj.get("_checksum").asString
        // Corrupt/tamper transaction amount AND set bogus _checksum
        jsonObj.getAsJsonObject("database").getAsJsonArray("transactions")[0].asJsonObject
            .addProperty("amount", "9999999.00")
        jsonObj.addProperty("_checksum", "0000000000000000deadbeef")

        val tamperedZip = File(context.cacheDir, "bug15_tampered.zip")
        ZipOutputStream(FileOutputStream(tamperedZip)).use { zos ->
            zos.putNextEntry(ZipEntry("backup.json"))
            zos.write(jsonObj.toString().toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }

        clearAllTables()
        val importRes = backupImporter.importBackup(Uri.fromFile(tamperedZip), ImportStrategy.REPLACE_ALL)
        val importedTxns = database.transactionDao().getAllTransactions().first()
        recordProof(
            "BUG_15_CHECKSUM_UNVERIFIED",
            "originalChecksum=$checksumBeforeTamper; tampered _checksum imported result=$importRes, importedAmount=${importedTxns.firstOrNull()?.amount}"
        )
        assertTrue("Tampered backup with mismatched _checksum must be rejected", importRes is ImportResult.Error)
    }

    // ---------------------------------------------------------------------------------------------
    // BUG 16: Local / LAN HTTP WebDAV Servers Blocked by Cleartext Policy
    // ---------------------------------------------------------------------------------------------
    @Test
    fun bug16_webDavCleartextLocalServer_blockedByNetworkSecurityPolicy() = runBlocking {
        val remoteFiles = ConcurrentHashMap<String, ByteArray>()
        val server = LoopbackWebDavServer(basePrefix = "", files = remoteFiles)
        server.start()
        try {
            val cfg = CloudProviderConfig.WebDavConfig(
                url = "http://127.0.0.1:${server.port}",
                username = "u",
                passwordOrToken = "p",
                isEnabled = true
            )
            val res = webDavProvider.testConnection(cfg)
            recordProof(
                "BUG_16_WEBDAV_CLEARTEXT_BLOCKED",
                "WebDAV http://127.0.0.1 testConnection result=$res"
            )
            assertTrue(
                "Self-hosted HTTP WebDAV connection failed: ${res.exceptionOrNull()?.message}",
                res.isSuccess
            )
        } finally {
            server.stop()
        }
    }

    // ---------------------------------------------------------------------------------------------
    // BUG 17: WebDavStorageProvider Subpath + CloudSyncEngine E2E, Substring Peer & No Peer Deletion
    // ---------------------------------------------------------------------------------------------
    @Test
    fun bug17_cloudSyncAndWebDavSubpath_e2eAndSubstringAndPathPreservation() = runBlocking {
        val remoteFiles = ConcurrentHashMap<String, ByteArray>()
        val remoteLastMod = ConcurrentHashMap<String, Long>()
        val deletedPaths = mutableListOf<String>()
        val passphrase = "SyncStrongPassword!42"

        // Export & encrypt peer tablet backup (whose deviceId contains local deviceId as substring!)
        p2pPreferences.setDeviceId("peer-sub-dev")
        database.accountBalanceDao().insertBalance(
            AccountBalanceEntity(
                bankName = "Peer Tablet Bank",
                accountLast4 = "4455",
                balance = BigDecimal("12000"),
                currency = "INR",
                timestamp = LocalDateTime.now(),
                ownerId = "peer-sub-dev"
            )
        )
        val tabletPlainZip = (backupExporter.exportBackup(BackupConfiguration()) as ExportResult.Success).file
        val tabletEnc = File(context.cacheDir, "bug17_tablet.enc")
        assertTrue(backupEncryptionEngine.encryptFile(tabletPlainZip, tabletEnc, passphrase).isSuccess)

        // Export & encrypt peerB backup containing ONLY an account + subscription (0 txns, 0 custom cats)
        clearAllTables()
        p2pPreferences.setDeviceId("peerB")
        database.accountBalanceDao().insertBalance(
            AccountBalanceEntity(
                bankName = "PeerB Savings",
                accountLast4 = "6677",
                balance = BigDecimal("33000"),
                currency = "INR",
                timestamp = LocalDateTime.now(),
                ownerId = "peerB"
            )
        )
        database.subscriptionDao().insertSubscription(
            SubscriptionEntity(
                merchantName = "Spotify Family",
                amount = BigDecimal("179"),
                billingCycle = "MONTHLY",
                nextPaymentDate = LocalDate.now().plusDays(15),
                category = "Entertainment",
                state = SubscriptionState.ACTIVE,
                ownerId = "peerB"
            )
        )
        val peerBPlainZip = (backupExporter.exportBackup(BackupConfiguration()) as ExportResult.Success).file
        val peerBEnc = File(context.cacheDir, "bug17_peerB.enc")
        assertTrue(backupEncryptionEngine.encryptFile(peerBPlainZip, peerBEnc, passphrase).isSuccess)

        // Local database account
        clearAllTables()
        database.accountBalanceDao().insertBalance(
            AccountBalanceEntity(
                bankName = "Local Main",
                accountLast4 = "1234",
                balance = BigDecimal("5000"),
                currency = "INR",
                timestamp = LocalDateTime.now()
            )
        )

        val server = LoopbackWebDavServer(
            basePrefix = "/remote.php/dav/files/alice",
            files = remoteFiles,
            lastMods = remoteLastMod,
            deletedPaths = deletedPaths
        )
        server.start()
        try {
            cloudCredentialStore.setActiveProviderType(CloudProviderType.WEBDAV)
            cloudCredentialStore.saveWebDavConfig(
                CloudProviderConfig.WebDavConfig(
                    url = "http://127.0.0.1:${server.port}/remote.php/dav/files/alice",
                    username = "alice",
                    passwordOrToken = "secret",
                    isEnabled = true
                )
            )
            cloudCredentialStore.setE2eEncryptionEnabled(true)
            cloudCredentialStore.setE2ePassphrase(passphrase)

            val activeSyncDeviceId = cloudCredentialStore.getDeviceId()
            val now = System.currentTimeMillis()
            val subPeerPath = "/remote.php/dav/files/alice/vittify_sync/sync-${activeSyncDeviceId}-tablet.enc"
            val peerBPath = "/remote.php/dav/files/alice/vittify_sync/sync-peerB.enc"
            remoteFiles[subPeerPath] = tabletEnc.readBytes()
            remoteLastMod[subPeerPath] = now - 2000
            remoteFiles[peerBPath] = peerBEnc.readBytes()
            remoteLastMod[peerBPath] = now - 2000

            // Also upload a backup snapshot via CloudBackupManager and verify list + restore on subpath WebDAV!
            val backupUploadRes = cloudBackupManager.performBackup()
            assertTrue("Subpath WebDAV E2E backup must succeed: ${backupUploadRes.exceptionOrNull()}", backupUploadRes.isSuccess)
            val listedBackups = cloudBackupManager.listRemoteBackups().getOrThrow()
            assertTrue("Subpath WebDAV backup must be listed", listedBackups.isNotEmpty())

            val syncRes = cloudSyncEngine.synchronize()
            assertTrue("Subpath E2E CloudSync must succeed: ${syncRes.exceptionOrNull()}", syncRes.isSuccess)

            val selfSyncPath = remoteFiles.keys.firstOrNull { it.endsWith("sync-$activeSyncDeviceId.enc") }
            val selfBytes = selfSyncPath?.let { remoteFiles[it] }
            val selfIsEncrypted = selfBytes != null && selfBytes.size >= 8 &&
                String(selfBytes.sliceArray(0..7), Charsets.US_ASCII) == "CSH_ENC1"

            val syncedAccounts = database.accountBalanceDao().getAllLatestBalances().first()
            val hasTablet = syncedAccounts.any { it.bankName == "Peer Tablet Bank" }
            val hasPeerB = syncedAccounts.any { it.bankName == "PeerB Savings" }
            val peerBStillOnServer = remoteFiles.containsKey(peerBPath) && deletedPaths.none { it == peerBPath }

            recordProof(
                "BUG_17_CLOUDSYNC_WEBDAV_SUBPATH",
                "selfSyncPath=$selfSyncPath, selfIsEncrypted=$selfIsEncrypted, hasTablet=$hasTablet, hasPeerB=$hasPeerB, peerBStillOnServer=$peerBStillOnServer"
            )

            assertTrue("CloudSync must upload encrypted CSH_ENC1 sync snapshot when E2E is enabled", selfIsEncrypted)
            assertTrue("CloudSync must NOT skip peer whose ID contains local deviceId as substring", hasTablet)
            assertTrue("CloudSync must import peerB account/subscription", hasPeerB)
            assertTrue("CloudSync must NOT delete peerB sync snapshot on server", peerBStillOnServer)
        } finally {
            server.stop()
        }
    }

    // ---------------------------------------------------------------------------------------------
    // BUG 18: CloudBackupManager Silently Uploads Unencrypted Plaintext When E2E Enabled + Blank Passphrase
    // ---------------------------------------------------------------------------------------------
    @Test
    fun bug18_cloudBackupManager_e2eEnabledBlankPassphrase_uploadsPlaintextZip() = runBlocking {
        val remoteFiles = ConcurrentHashMap<String, ByteArray>()
        val server = LoopbackWebDavServer(basePrefix = "", files = remoteFiles)
        server.start()
        try {
            cloudCredentialStore.setActiveProviderType(CloudProviderType.WEBDAV)
            cloudCredentialStore.saveWebDavConfig(
                CloudProviderConfig.WebDavConfig(
                    url = "http://127.0.0.1:${server.port}",
                    username = "u",
                    passwordOrToken = "p",
                    isEnabled = true
                )
            )
            cloudCredentialStore.setE2eEncryptionEnabled(true)
            cloudCredentialStore.setE2ePassphrase("") // Blank passphrase!

            val res = cloudBackupManager.performBackup()
            val errMsg = res.exceptionOrNull()?.message ?: ""
            val uploaded = remoteFiles.entries.firstOrNull()
            recordProof(
                "BUG_18_E2E_BLANK_PASSPHRASE_PLAINTEXT",
                "performBackup with E2E=true & blank passphrase returned=$res, uploadedKey=${uploaded?.key}, startsWithPK=${uploaded?.value?.take(2) == listOf('P'.code.toByte(), 'K'.code.toByte())}"
            )
            assertTrue(
                "performBackup must reject blank E2E passphrase before attempting plaintext network upload (got '$errMsg')",
                res.isFailure && errMsg.contains("passphrase", ignoreCase = true)
            )
        } finally {
            server.stop()
        }
    }

    // ---------------------------------------------------------------------------------------------
    // BUG 19: CSV Export -> CSV Import Round-Trip Loses Subcategory, Currency, Transfers, and
    //         Collapses Same-Bank Accounts
    // ---------------------------------------------------------------------------------------------
    @Test
    fun bug19_csvExportThenCsvImport_roundTripCorruptsData() = runBlocking {
        val hdfc1 = insertAccountReturningId(
            AccountBalanceEntity(
                bankName = "HDFC Bank",
                accountLast4 = "1111",
                balance = BigDecimal("20000"),
                currency = "INR",
                timestamp = LocalDateTime.now()
            )
        )
        val hdfc2 = insertAccountReturningId(
            AccountBalanceEntity(
                bankName = "HDFC Bank",
                accountLast4 = "2222",
                balance = BigDecimal("500"),
                currency = "USD",
                timestamp = LocalDateTime.now()
            )
        )
        val t1 = TransactionEntity(
            amount = BigDecimal("420.00"),
            merchantName = "Artisan Roasters",
            category = "Food & Drinks",
            subcategory = "Tea & Coffee",
            transactionType = TransactionType.EXPENSE,
            dateTime = LocalDateTime.of(2026, 10, 5, 10, 15),
            currency = "INR",
            accountId = hdfc1,
            fromAccountId = hdfc1,
            fromAccount = "1111",
            uuid = UUID.randomUUID().toString()
        )
        val t2 = TransactionEntity(
            amount = BigDecimal("100.00"),
            targetAmount = BigDecimal("8400.00"),
            merchantName = "USD to INR Transfer",
            category = "Other",
            subcategory = null,
            transactionType = TransactionType.TRANSFER,
            dateTime = LocalDateTime.of(2026, 10, 6, 14, 0),
            currency = "USD",
            accountId = hdfc2,
            fromAccountId = hdfc2,
            toAccountId = hdfc1,
            fromAccount = "2222",
            toAccount = "1111",
            uuid = UUID.randomUUID().toString()
        )

        val csvUri = csvExporter.exportTransactionsToFile(listOf(t1, t2), "roundtrip_test")
        val csvText = context.contentResolver.openInputStream(csvUri)?.bufferedReader()?.use { it.readText() } ?: ""

        clearAllTables()
        val vm = createImportWizardViewModel()
        withContext(Dispatchers.Main) {
            vm.selectSource(ImportSource.CSV)
            vm.parseSelectedFile(csvUri)
        }
        waitUntilWizardNotParsing(vm)
        val previewState = vm.uiState.value

        withContext(Dispatchers.Main) { vm.executeImport() }
        waitUntilWizardFinishesImport(vm)

        val restoredAccounts = database.accountBalanceDao().getAllLatestBalances().first()
        val restoredTxns = database.transactionDao().getAllTransactions().first()
        val restoredCoffee = restoredTxns.firstOrNull { it.merchantName == "Artisan Roasters" }
        val restoredTransfer = restoredTxns.firstOrNull { it.transactionType == TransactionType.TRANSFER }

        recordProof(
            "BUG_19_CSV_ROUNDTRIP",
            "csvHeader='${csvText.lineSequence().firstOrNull()}'; previewAccounts=${previewState.accounts.map { "${it.bankName}:${it.accountLast4}" }}; restoredAccounts=${restoredAccounts.size}; coffeeSubcat=${restoredCoffee?.subcategory}; transferToId=${restoredTransfer?.toAccountId}, transferToLast4=${restoredTransfer?.toAccount}, transferCurrency=${restoredTransfer?.currency}, targetAmount=${restoredTransfer?.targetAmount}"
        )

        assertEquals("Both HDFC Bank accounts (1111 & 2222) must remain distinct", 2, previewState.accounts.size)
        assertEquals("Subcategory must survive CSV export/import round-trip", "Tea & Coffee", restoredCoffee?.subcategory)
        assertNotNull("Transfer destination account must survive CSV export/import round-trip", restoredTransfer?.toAccountId)
        assertEquals("USD transaction currency must survive CSV round-trip", "USD", restoredTransfer?.currency)
    }

    // ---------------------------------------------------------------------------------------------
    // BUG 20: Excel Template + ExcelImportParser Ignores Transaction Account Column, Collapses
    //         Same-Bank Accounts, Breaks Transfers, Leaves Blank accountLast4, Bad Time Fallback
    // ---------------------------------------------------------------------------------------------
    @Test
    fun bug20_excelImport_ignoresAccountColumnCollapsesAccountsBreaksTransfersAndBadTimes() = runBlocking {
        val xlsxFile = File(context.cacheDir, "bug20_multi_account.xlsx")
        XSSFWorkbook().use { wb ->
            val accSheet = wb.createSheet("Bank Accounts")
            accSheet.createRow(0).apply {
                createCell(0).setCellValue("Bank Name")
                createCell(1).setCellValue("Account Name / Last 4")
                createCell(2).setCellValue("Balance")
                createCell(3).setCellValue("Currency")
                createCell(4).setCellValue("Account Type")
            }
            accSheet.createRow(1).apply {
                createCell(0).setCellValue("HDFC Bank")
                createCell(1).setCellValue("4321")
                createCell(2).setCellValue(25000.0)
                createCell(3).setCellValue("INR")
                createCell(4).setCellValue("SAVINGS")
            }
            accSheet.createRow(2).apply {
                createCell(0).setCellValue("HDFC Bank")
                createCell(1).setCellValue("8888")
                createCell(2).setCellValue(9000.0)
                createCell(3).setCellValue("INR")
                createCell(4).setCellValue("CURRENT")
            }
            accSheet.createRow(3).apply {
                createCell(0).setCellValue("State Bank of India")
                createCell(1).setCellValue("Salary")
                createCell(2).setCellValue(50000.0)
                createCell(3).setCellValue("INR")
                createCell(4).setCellValue("SAVINGS")
            }

            val txSheet = wb.createSheet("Transactions")
            txSheet.createRow(0).apply {
                listOf("Date", "Time", "Merchant", "Category", "Subcategory", "Type", "Amount", "Bank", "Account", "Note")
                    .forEachIndexed { idx, title -> createCell(idx).setCellValue(title) }
            }
            txSheet.createRow(1).apply {
                createCell(0).setCellValue("2026-10-01")
                createCell(1).setCellValue("9:30:00") // 1-digit hour common in spreadsheets!
                createCell(2).setCellValue("Office Cafeteria")
                createCell(3).setCellValue("Food & Drinks")
                createCell(4).setCellValue("Tea & Coffee")
                createCell(5).setCellValue("EXPENSE")
                createCell(6).setCellValue(120.0)
                createCell(7).setCellValue("HDFC Bank")
                createCell(8).setCellValue("8888")
                createCell(9).setCellValue("Paid from 8888")
            }
            txSheet.createRow(2).apply {
                createCell(0).setCellValue("2026-10-02")
                createCell(1).setCellValue("11:00:00")
                createCell(2).setCellValue("Self Transfer")
                createCell(3).setCellValue("Other")
                createCell(4).setCellValue("")
                createCell(5).setCellValue("TRANSFER")
                createCell(6).setCellValue(5000.0)
                createCell(7).setCellValue("HDFC Bank")
                createCell(8).setCellValue("4321")
                createCell(9).setCellValue("Transfer to SBI")
            }

            FileOutputStream(xlsxFile).use { wb.write(it) }
        }

        val parsed = excelImportParser.parse(Uri.fromFile(xlsxFile))
        val tx1 = parsed.transactions.firstOrNull { it.merchantName == "Office Cafeteria" }
        val hdfc2Account = parsed.accounts.firstOrNull { it.bankName == "HDFC Bank" && it.accountLast4 == "8888" }
        val sbiAccount = parsed.accounts.firstOrNull { it.bankName == "State Bank of India" }

        val vm = createImportWizardViewModel()
        withContext(Dispatchers.Main) {
            vm.selectSource(ImportSource.EXCEL)
            vm.parseSelectedFile(Uri.fromFile(xlsxFile))
        }
        waitUntilWizardNotParsing(vm)
        withContext(Dispatchers.Main) { vm.executeImport() }
        waitUntilWizardFinishesImport(vm)

        val dbAccounts = database.accountBalanceDao().getAllLatestBalances().first()
        val cafeTxn = database.transactionDao().getAllTransactions().first().firstOrNull { it.merchantName == "Office Cafeteria" }
        val transferTxn = database.transactionDao().getAllTransactions().first().firstOrNull { it.transactionType == TransactionType.TRANSFER }

        recordProof(
            "BUG_20_EXCEL_IMPORT",
            "cafeMappedAcc=${tx1?.mappedAccountId} vs hdfc8888Id=${hdfc2Account?.id}; cafeOrigLast4='${tx1?.originalAccountLast4}'; cafeDate=${tx1?.dateTime}; transferToId=${transferTxn?.toAccountId}; sbiLast4='${sbiAccount?.accountLast4}'; dbCafeAccountId=${cafeTxn?.accountId}, dbCafeFromLast4=${cafeTxn?.fromAccount}"
        )

        assertEquals("Office Cafeteria must map to HDFC 8888, not HDFC 4321", hdfc2Account?.id, tx1?.mappedAccountId)
        assertEquals("Spreadsheet time '9:30:00' must parse as 2026-10-01T09:30 instead of LocalDateTime.now()", 2026, tx1?.dateTime?.year)
        assertNotEquals("Named account 'Salary' should not result in empty accountLast4", "", sbiAccount?.accountLast4)
        assertNotNull("Excel TRANSFER must resolve or preserve a destination account", transferTxn?.toAccountId)
    }

    // ---------------------------------------------------------------------------------------------
    // BUG 21: Cashew SQLite Parser & Import Bugs (Empty last4, Orphan Wallet Reassignment,
    //         Transfer Destination Loss / Paired Sides Handling)
    // ---------------------------------------------------------------------------------------------
    @Test
    fun bug21_cashewSqliteImport_dropsTransferDestinationOrHijacksOrphanWallet() = runBlocking {
        val dbFile = File(context.cacheDir, "bug21_cashew.sqlite")
        if (dbFile.exists()) dbFile.delete()

        val sqliteDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            sqliteDb.execSQL(
                """
                CREATE TABLE wallets (
                    wallet_pk TEXT PRIMARY KEY,
                    name TEXT,
                    colour TEXT,
                    currency TEXT,
                    archived INTEGER DEFAULT 0,
                    `order` INTEGER DEFAULT 0
                )
                """.trimIndent()
            )
            sqliteDb.execSQL(
                """
                CREATE TABLE categories (
                    category_pk TEXT PRIMARY KEY,
                    name TEXT,
                    colour TEXT,
                    icon_name TEXT,
                    income INTEGER DEFAULT 0,
                    main_category_pk TEXT,
                    archived INTEGER DEFAULT 0,
                    `order` INTEGER DEFAULT 0
                )
                """.trimIndent()
            )
            sqliteDb.execSQL(
                """
                CREATE TABLE transactions (
                    transaction_pk TEXT PRIMARY KEY,
                    paired_transaction_fk TEXT,
                    name TEXT,
                    amount REAL,
                    note TEXT,
                    category_fk TEXT,
                    sub_category_fk TEXT,
                    wallet_fk TEXT,
                    income INTEGER DEFAULT 0,
                    date_created INTEGER
                )
                """.trimIndent()
            )

            sqliteDb.execSQL("INSERT INTO wallets VALUES ('w1', 'Cash', '0xff4caf50', 'inr', 0, 0)")
            sqliteDb.execSQL("INSERT INTO wallets VALUES ('w2', 'HDFC Bank', '0xff2196f3', 'inr', 0, 1)")
            sqliteDb.execSQL("INSERT INTO wallets VALUES ('w_arch', 'Old Closed Card', '0xff999999', 'inr', 1, 2)")

            sqliteDb.execSQL("INSERT INTO categories VALUES ('c1', 'Food', '0xfff44336', 'food', 0, NULL, 0, 0)")
            sqliteDb.execSQL("INSERT INTO categories VALUES ('c0', 'Balance Correction', '0xff607d8b', 'swap', 0, NULL, 0, 1)")

            val epochSec = 1791100000L
            // Normal expense in Cash
            sqliteDb.execSQL("INSERT INTO transactions VALUES ('t1', NULL, 'Lunch', -320.0, 'Biryani', 'c1', NULL, 'w1', 0, $epochSec)")
            // Paired transfer: w2 (HDFC) -> w1 (Cash)
            sqliteDb.execSQL("INSERT INTO transactions VALUES ('t2_out', 't2_in', 'Transfer to Cash', -2000.0, 'ATM', 'c0', NULL, 'w2', 0, ${epochSec + 60})")
            sqliteDb.execSQL("INSERT INTO transactions VALUES ('t2_in', 't2_out', 'Transfer from HDFC', 2000.0, 'ATM', 'c0', NULL, 'w1', 1, ${epochSec + 60})")
            // Transaction referencing an ARCHIVED wallet 'w_arch'
            sqliteDb.execSQL("INSERT INTO transactions VALUES ('t3_arch', NULL, 'Old Card Spend', -999.0, 'Legacy', 'c1', NULL, 'w_arch', 0, ${epochSec + 120})")
        } finally {
            sqliteDb.close()
        }

        val parsed = cashewSqliteParser.parse(Uri.fromFile(dbFile))
        val vm = createImportWizardViewModel()
        withContext(Dispatchers.Main) {
            vm.selectSource(ImportSource.CASHEW_SQLITE)
            vm.parseSelectedFile(Uri.fromFile(dbFile))
        }
        waitUntilWizardNotParsing(vm)
        withContext(Dispatchers.Main) { vm.executeImport() }
        waitUntilWizardFinishesImport(vm)

        val dbAccounts = database.accountBalanceDao().getAllLatestBalances().first()
        val dbTxns = database.transactionDao().getAllTransactions().first()
        val transfers = dbTxns.filter { it.transactionType == TransactionType.TRANSFER }
        val archTxn = dbTxns.firstOrNull { it.merchantName == "Old Card Spend" }

        recordProof(
            "BUG_21_CASHEW_IMPORT",
            "parsedAccounts=${parsed.accounts.map { "${it.bankName}:last4='${it.accountLast4}',bal=${it.balance}" }}; parsedTxns=${parsed.transactions.map { "${it.merchantName}:${it.transactionType}:from=${it.mappedAccountId}->to=${it.mappedToAccountId}" }}; dbTransfers=${transfers.map { "from=${it.accountId},to=${it.toAccountId},amt=${it.amount}" }}; archTxnAccountId=${archTxn?.accountId}, cashWalletId=${dbAccounts.firstOrNull { it.bankName == "Cash" }?.id}"
        )

        assertTrue("Cashew wallets must not have empty accountLast4", parsed.accounts.all { it.accountLast4.isNotBlank() })
        val cashWalletId = dbAccounts.firstOrNull { it.bankName == "Cash" }?.id
        assertNotEquals("Archived wallet txn must NOT be silently reassigned to Cash", cashWalletId, archTxn?.accountId)
        assertTrue(
            "Cashew paired transfer must have a resolved destination toAccountId",
            transfers.isNotEmpty() && transfers.all { !it.toAccountId.isNullOrBlank() }
        )
    }

    // ---------------------------------------------------------------------------------------------
    // BUG 22: ImportWizardViewModel.updateAccount Hijacks Sibling Accounts, Leaves Stale
    //         originalAccountLast4 on Transactions, and Drops Transfer Destinations
    // ---------------------------------------------------------------------------------------------
    @Test
    fun bug22_importWizardUpdateAccount_hijacksSiblingLeavesStaleLast4AndDropsTransferTarget() = runBlocking {
        val h1 = insertAccountReturningId(
            AccountBalanceEntity(
                bankName = "HDFC Bank",
                accountLast4 = "1111",
                balance = BigDecimal("10000"),
                currency = "INR",
                timestamp = LocalDateTime.now()
            )
        )
        val h2 = insertAccountReturningId(
            AccountBalanceEntity(
                bankName = "HDFC Bank",
                accountLast4 = "2222",
                balance = BigDecimal("20000"),
                currency = "INR",
                timestamp = LocalDateTime.now()
            )
        )
        val icici = insertAccountReturningId(
            AccountBalanceEntity(
                bankName = "ICICI Bank",
                accountLast4 = "3333",
                balance = BigDecimal("30000"),
                currency = "INR",
                timestamp = LocalDateTime.now()
            )
        )
        database.transactionDao().insertTransaction(
            TransactionEntity(
                amount = BigDecimal("100"),
                merchantName = "TxnOn1111",
                category = "Shopping",
                transactionType = TransactionType.EXPENSE,
                dateTime = LocalDateTime.now(),
                accountId = h1,
                fromAccount = "1111",
                uuid = UUID.randomUUID().toString()
            )
        )
        database.transactionDao().insertTransaction(
            TransactionEntity(
                amount = BigDecimal("200"),
                merchantName = "TxnOn2222",
                category = "Shopping",
                transactionType = TransactionType.EXPENSE,
                dateTime = LocalDateTime.now(),
                accountId = h2,
                fromAccount = "2222",
                uuid = UUID.randomUUID().toString()
            )
        )
        database.transactionDao().insertTransaction(
            TransactionEntity(
                amount = BigDecimal("500"),
                merchantName = "TransferTo1111",
                category = "Other",
                transactionType = TransactionType.TRANSFER,
                dateTime = LocalDateTime.now(),
                accountId = icici,
                fromAccountId = icici,
                toAccountId = h1,
                fromAccount = "3333",
                toAccount = "1111",
                uuid = UUID.randomUUID().toString()
            )
        )

        val exportRes = backupExporter.exportBackup(BackupConfiguration()) as ExportResult.Success
        val zipFile = File(context.cacheDir, "bug22_edit_acc.zip").apply { exportRes.file.copyTo(this, overwrite = true) }

        clearAllTables()
        val vm = createImportWizardViewModel()
        withContext(Dispatchers.Main) {
            vm.selectSource(ImportSource.VITTIFY)
            vm.parseSelectedFile(Uri.fromFile(zipFile))
        }
        waitUntilWizardNotParsing(vm)

        val idx1111 = vm.uiState.value.accounts.indexOfFirst { it.accountLast4 == "1111" }
        assertTrue(idx1111 >= 0)
        val oldAcc1111 = vm.uiState.value.accounts[idx1111]

        // User renames bankName & updates accountLast4 from 1111 -> 9999
        withContext(Dispatchers.Main) {
            vm.updateAccount(idx1111, oldAcc1111.copy(bankName = "HDFC Renamed", accountLast4 = "9999"))
        }

        val stateAfterEdit = vm.uiState.value
        val txn1111After = stateAfterEdit.transactions.first { it.merchantName == "TxnOn1111" }
        val txn2222After = stateAfterEdit.transactions.first { it.merchantName == "TxnOn2222" }
        val transferAfter = stateAfterEdit.transactions.first { it.merchantName == "TransferTo1111" }

        recordProof(
            "BUG_22_UPDATE_ACCOUNT",
            "txn2222.mappedAccountId=${txn2222After.mappedAccountId}, origBank='${txn2222After.originalBankName}'; txn1111.origLast4='${txn1111After.originalAccountLast4}'; transfer.toBank='${transferAfter.toBankName}', toLast4='${transferAfter.toAccountLast4}'"
        )

        assertEquals("Editing HDFC 1111 must NOT hijack HDFC 2222 transactions", "HDFC Bank", txn2222After.originalBankName)
        assertEquals("Editing accountLast4 must update txn.originalAccountLast4", "9999", txn1111After.originalAccountLast4)
        assertEquals("Editing transfer target account must update txn.toAccountLast4", "9999", transferAfter.toAccountLast4)
    }

    // ---------------------------------------------------------------------------------------------
    // BUG 23: BudgetEntity.accountIds Not Remapped When Account Is Edited/Remapped on Import
    // ---------------------------------------------------------------------------------------------
    @Test
    fun bug23_budgetAccountIds_staleAfterWizardAccountEditYieldsZeroSpending() = runBlocking {
        val targetAccId = insertAccountReturningId(
            AccountBalanceEntity(
                bankName = "Target Bank",
                accountLast4 = "7788",
                balance = BigDecimal("50000"),
                currency = "INR",
                timestamp = LocalDateTime.now()
            )
        )
        val today = LocalDate.now()
        database.transactionDao().insertTransaction(
            TransactionEntity(
                amount = BigDecimal("3500"),
                merchantName = "Target Grocery",
                category = "Groceries",
                transactionType = TransactionType.EXPENSE,
                dateTime = LocalDateTime.now(),
                currency = "INR",
                accountId = targetAccId,
                fromAccount = "7788",
                uuid = UUID.randomUUID().toString()
            )
        )
        database.budgetDao().insertBudget(
            BudgetEntity(
                name = "Account Scoped Budget",
                amount = BigDecimal("10000"),
                year = today.year,
                month = today.monthValue,
                startDate = LocalDateTime.now().minusDays(1),
                endDate = LocalDateTime.now().plusDays(10),
                periodType = BudgetPeriod.MONTHLY,
                budgetType = BudgetType.EXPENSE,
                trackType = BudgetTrackType.ALL_TRANSACTIONS,
                accountIds = listOf("Target Bank:7788"),
                isActive = true
            )
        )

        val beforeSpending = budgetRepository.getBudgetWithSpending(budgetRepository.getAllBudgets().first().first()).currentSpending
        val exportRes = backupExporter.exportBackup(BackupConfiguration()) as ExportResult.Success
        val zipFile = File(context.cacheDir, "bug23_budget_ids.zip").apply { exportRes.file.copyTo(this, overwrite = true) }

        clearAllTables()
        val vm = createImportWizardViewModel()
        withContext(Dispatchers.Main) {
            vm.selectSource(ImportSource.VITTIFY)
            vm.parseSelectedFile(Uri.fromFile(zipFile))
        }
        waitUntilWizardNotParsing(vm)

        val accIdx = vm.uiState.value.accounts.indexOfFirst { it.bankName == "Target Bank" }
        assertTrue(accIdx >= 0)
        val origAcc = vm.uiState.value.accounts[accIdx]
        withContext(Dispatchers.Main) {
            vm.updateAccount(accIdx, origAcc.copy(bankName = "Target Renamed", accountLast4 = "9900"))
            vm.executeImport()
        }
        waitUntilWizardFinishesImport(vm)

        val restoredBudget = budgetRepository.getAllBudgets().first().first()
        val afterSpending = budgetRepository.getBudgetWithSpending(restoredBudget).currentSpending

        recordProof(
            "BUG_23_BUDGET_ACCOUNT_IDS_STALE",
            "beforeSpending=$beforeSpending; restoredBudget.accountIds=${restoredBudget.accountIds}; afterSpending=$afterSpending"
        )
        assertEquals(
            "Budget spending must still count restored account transactions (3500) after account edit in Import Wizard",
            0,
            BigDecimal("3500").compareTo(afterSpending)
        )
    }

    // ---------------------------------------------------------------------------------------------
    // BUG 24: MERGE Duplicate Subscriptions When BigDecimal Scale Differs ("649" vs "649.00")
    // ---------------------------------------------------------------------------------------------
    @Test
    fun bug24_mergeBackup_duplicateSubscriptionWhenBigDecimalScaleDiffers() = runBlocking {
        database.subscriptionDao().insertSubscription(
            SubscriptionEntity(
                merchantName = "Netflix",
                amount = BigDecimal("649.00"),
                billingCycle = "MONTHLY",
                nextPaymentDate = LocalDate.now().plusDays(12),
                category = "Entertainment",
                state = SubscriptionState.ACTIVE
            )
        )
        val exportRes = backupExporter.exportBackup(BackupConfiguration()) as ExportResult.Success
        val zipFile = File(context.cacheDir, "bug24_sub_scale.zip").apply { exportRes.file.copyTo(this, overwrite = true) }

        // Local DB has identical subscription with scale=0 ("649" instead of "649.00")
        clearAllTables()
        database.subscriptionDao().insertSubscription(
            SubscriptionEntity(
                merchantName = "Netflix",
                amount = BigDecimal("649"),
                billingCycle = "MONTHLY",
                nextPaymentDate = LocalDate.now().plusDays(12),
                category = "Entertainment",
                state = SubscriptionState.ACTIVE
            )
        )

        val mergeRes = backupImporter.importBackup(Uri.fromFile(zipFile), ImportStrategy.MERGE)
        assertTrue(mergeRes is ImportResult.Success)
        val allSubs = database.subscriptionDao().getAllSubscriptions().first()
        recordProof(
            "BUG_24_MERGE_SUBSCRIPTION_BIGDECIMAL_SCALE",
            "Netflix count after MERGE=${allSubs.size}, amounts=${allSubs.map { it.amount }}"
        )
        assertEquals("MERGE must deduplicate identical subscriptions regardless of BigDecimal trailing-zero scale", 1, allSubs.size)
    }

    // ---------------------------------------------------------------------------------------------
    // BUG 25: Official Vittify CSV & Excel Sample Templates Lose Transfer Destination & Empty last4 on Self-Import
    // ---------------------------------------------------------------------------------------------
    @Test
    fun bug25_officialVittifyTemplates_failSelfImportFidelity() = runBlocking {
        val csvSample = csvTemplateGenerator.generateTemplateFile()
        val excelSample = excelTemplateGenerator.generateTemplateFile()

        val parsedCsv = csvImportParser.parse(Uri.fromFile(csvSample))
        val parsedExcel = excelImportParser.parse(Uri.fromFile(excelSample))

        val vm = createImportWizardViewModel()
        withContext(Dispatchers.Main) {
            vm.selectSource(ImportSource.EXCEL)
            vm.parseSelectedFile(Uri.fromFile(excelSample))
        }
        waitUntilWizardNotParsing(vm)
        withContext(Dispatchers.Main) { vm.executeImport() }
        waitUntilWizardFinishesImport(vm)

        val excelTransfer = database.transactionDao().getAllTransactions().first()
            .firstOrNull { it.transactionType == TransactionType.TRANSFER }
        val excelEmptyLast4Accounts = parsedExcel.accounts.filter { it.accountLast4.isBlank() }.map { it.bankName }
        val csvEmptyLast4Accounts = parsedCsv.accounts.filter { it.accountLast4.isBlank() }.map { it.bankName }

        recordProof(
            "BUG_25_OFFICIAL_TEMPLATES_SELF_IMPORT",
            "csvEmptyLast4=$csvEmptyLast4Accounts; excelEmptyLast4=$excelEmptyLast4Accounts; excelTransferToAccountId=${excelTransfer?.toAccountId}, excelTransferToLast4=${excelTransfer?.toAccount}"
        )
        assertTrue("Generated CSV template accounts must not parse with empty last4 ($csvEmptyLast4Accounts)", csvEmptyLast4Accounts.isEmpty())
        assertTrue("Generated Excel template accounts must not parse with empty last4 ($excelEmptyLast4Accounts)", excelEmptyLast4Accounts.isEmpty())
        assertNotNull("Generated Excel template TRANSFER must have resolved destination toAccountId", excelTransfer?.toAccountId)
    }

    // ---------------------------------------------------------------------------------------------
    // BUG 26: BackupEncryptionEngine Accepts Empty Passphrase & BackupSyncViewModel Never Prompts
    //         for Snapshot Passphrase When a Different Saved Passphrase Is Present
    // ---------------------------------------------------------------------------------------------
    @Test
    fun bug26_e2eEncryption_acceptsEmptyPassphraseAndVmSkipsPromptOnWrongSavedPassphrase() = runBlocking {
        val plainZip = File(context.cacheDir, "bug26_plain.zip").apply { writeText("test-zip-payload") }
        val encOut = File(context.cacheDir, "bug26_empty_pass.enc")
        val emptyPassEncRes = backupEncryptionEngine.encryptFile(plainZip, encOut, "")

        val realEncOut = File(context.cacheDir, "bug26_real.enc")
        assertTrue(backupEncryptionEngine.encryptFile(plainZip, realEncOut, "actual-snapshot-pass").isSuccess)

        val remoteFiles = ConcurrentHashMap<String, ByteArray>().apply {
            put("vittify_backups/Vittify_Backup_Test.enc", realEncOut.readBytes())
        }
        val server = LoopbackWebDavServer(basePrefix = "", files = remoteFiles)
        server.start()
        try {
            cloudCredentialStore.setActiveProviderType(CloudProviderType.WEBDAV)
            cloudCredentialStore.saveWebDavConfig(
                CloudProviderConfig.WebDavConfig(
                    url = "http://127.0.0.1:${server.port}",
                    username = "u",
                    passwordOrToken = "p",
                    isEnabled = true
                )
            )
            cloudCredentialStore.setE2eEncryptionEnabled(true)
            cloudCredentialStore.setE2ePassphrase("old-saved-passphrase")

            val vm = withContext(Dispatchers.Main) {
                BackupSyncViewModel(
                    context = context,
                    cloudBackupManager = cloudBackupManager,
                    cloudSyncEngine = cloudSyncEngine,
                    cloudCredentialStore = cloudCredentialStore,
                    webDavProvider = webDavProvider,
                    googleDriveProvider = googleDriveProvider
                )
            }
            val remoteEnc = CloudFileInfo(
                id = "Vittify_Backup_Test.enc",
                name = "Vittify_Backup_Test.enc",
                path = "vittify_backups/Vittify_Backup_Test.enc",
                size = realEncOut.length(),
                lastModified = System.currentTimeMillis(),
                providerType = CloudProviderType.WEBDAV
            )
            withContext(Dispatchers.Main) {
                vm.restoreSnapshot(remoteEnc)
            }
            repeat(50) {
                if (vm.uiState.value.showRestorePassphraseDialog) return@repeat
                delay(100)
            }
            val prompted = vm.uiState.value.showRestorePassphraseDialog

            recordProof(
                "BUG_26_E2E_EMPTY_AND_PROMPT",
                "encryptWithEmptyPassphrase=$emptyPassEncRes; showRestorePassphraseDialogWhenSavedPassphraseDiffers=$prompted"
            )
            assertTrue("BackupEncryptionEngine must reject empty passphrase", emptyPassEncRes.isFailure)
            assertTrue("BackupSyncViewModel must prompt for passphrase when saved passphrase fails decryption", prompted)
        } finally {
            server.stop()
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Minimal embedded HTTP/WebDAV loopback server for emulator CloudSync/Backup tests
    // ---------------------------------------------------------------------------------------------
    private class LoopbackWebDavServer(
        private val basePrefix: String,
        private val files: ConcurrentHashMap<String, ByteArray>,
        private val lastMods: ConcurrentHashMap<String, Long> = ConcurrentHashMap(),
        private val deletedPaths: MutableList<String>? = null,
        private val recordedUris: MutableList<String>? = null
    ) {
        private var serverSocket: ServerSocket? = null
        private val running = AtomicBoolean(false)
        private var acceptThread: Thread? = null
        var port: Int = 0
            private set

        fun start() {
            serverSocket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
            port = serverSocket!!.localPort
            running.set(true)
            acceptThread = Thread {
                while (running.get()) {
                    try {
                        val socket = serverSocket?.accept() ?: break
                        Thread { handleClient(socket) }.start()
                    } catch (_: Exception) {
                        if (!running.get()) break
                    }
                }
            }.apply { start() }
        }

        fun stop() {
            running.set(false)
            runCatching { serverSocket?.close() }
            runCatching { acceptThread?.join(500) }
        }

        private fun handleClient(socket: Socket) {
            socket.use { s ->
                val input = BufferedInputStream(s.getInputStream())
                val requestLine = readLine(input) ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return
                val method = parts[0].uppercase()
                val rawUri = parts[1].substringBefore("?")
                recordedUris?.add("$method $rawUri")

                val headers = mutableMapOf<String, String>()
                while (true) {
                    val line = readLine(input) ?: break
                    if (line.isEmpty()) break
                    val idx = line.indexOf(':')
                    if (idx > 0) {
                        headers[line.substring(0, idx).trim().lowercase()] = line.substring(idx + 1).trim()
                    }
                }
                val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
                val body = ByteArray(contentLength)
                var readTotal = 0
                while (readTotal < contentLength) {
                    val n = input.read(body, readTotal, contentLength - readTotal)
                    if (n <= 0) break
                    readTotal += n
                }

                val out = s.getOutputStream()
                val cleanPrefix = basePrefix.trimEnd('/')
                val relPath = rawUri.removePrefix("/")

                when (method) {
                    "MKCOL" -> {
                        writeResponse(out, 201, "Created", "text/plain", ByteArray(0))
                    }
                    "PUT" -> {
                        val storageKey = if (cleanPrefix.isEmpty()) relPath else rawUri
                        files[storageKey] = body
                        lastMods[storageKey] = System.currentTimeMillis()
                        writeResponse(out, 201, "Created", "text/plain", ByteArray(0))
                    }
                    "GET" -> {
                        val storageKey = if (cleanPrefix.isEmpty()) relPath else rawUri
                        val data = files[storageKey]
                        if (data != null) {
                            writeResponse(out, 200, "OK", "application/octet-stream", data)
                        } else {
                            writeResponse(out, 404, "Not Found", "text/plain", "Not Found".toByteArray())
                        }
                    }
                    "DELETE" -> {
                        val storageKey = if (cleanPrefix.isEmpty()) relPath else rawUri
                        deletedPaths?.add(storageKey)
                        files.remove(storageKey)
                        writeResponse(out, 204, "No Content", "text/plain", ByteArray(0))
                    }
                    "PROPFIND" -> {
                        val depth = headers["depth"] ?: "0"
                        val rfc1123 = java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", java.util.Locale.US).apply {
                            timeZone = java.util.TimeZone.getTimeZone("GMT")
                        }
                        if (depth == "0") {
                            val xml = """<?xml version="1.0" encoding="utf-8"?><D:multistatus xmlns:D="DAV:"><D:response><D:href>$rawUri</D:href><D:propstat><D:prop><D:resourcetype><D:collection/></D:resourcetype></D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response></D:multistatus>"""
                            writeResponse(out, 207, "Multi-Status", "application/xml", xml.toByteArray())
                        } else {
                            val folderNorm = rawUri.trimEnd('/') + "/"
                            val matchingKeys = files.keys.filter { key ->
                                val keyNorm = if (cleanPrefix.isEmpty()) "/$key" else key
                                keyNorm.startsWith(folderNorm)
                            }
                            val entriesXml = matchingKeys.joinToString("\n") { key ->
                                val name = key.substringAfterLast('/')
                                val len = files[key]?.size ?: 0
                                val lm = rfc1123.format(java.util.Date(lastMods[key] ?: System.currentTimeMillis()))
                                val href = if (cleanPrefix.isEmpty()) key else key
                                """<D:response><D:href>$href</D:href><D:propstat><D:prop><D:displayname>$name</D:displayname><D:getcontentlength>$len</D:getcontentlength><D:getlastmodified>$lm</D:getlastmodified><D:resourcetype/></D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response>"""
                            }
                            val xml = """<?xml version="1.0" encoding="utf-8"?><D:multistatus xmlns:D="DAV:">$entriesXml</D:multistatus>"""
                            writeResponse(out, 207, "Multi-Status", "application/xml", xml.toByteArray())
                        }
                    }
                    else -> writeResponse(out, 405, "Method Not Allowed", "text/plain", ByteArray(0))
                }
                out.flush()
            }
        }

        private fun readLine(input: BufferedInputStream): String? {
            val baos = ByteArrayOutputStream()
            var b = input.read()
            if (b == -1) return null
            while (b != -1) {
                if (b == '\n'.code) break
                if (b != '\r'.code) baos.write(b)
                b = input.read()
            }
            return baos.toString("UTF-8")
        }

        private fun writeResponse(out: java.io.OutputStream, code: Int, reason: String, contentType: String, body: ByteArray) {
            val header = "HTTP/1.1 $code $reason\r\nContent-Type: $contentType\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
            out.write(header.toByteArray(Charsets.US_ASCII))
            if (body.isNotEmpty()) out.write(body)
        }
    }
}
