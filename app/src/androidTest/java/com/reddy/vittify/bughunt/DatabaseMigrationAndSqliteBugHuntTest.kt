package com.reddy.vittify.bughunt

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.reddy.vittify.data.database.MIGRATION_48_49
import com.reddy.vittify.data.database.MIGRATION_49_50
import com.reddy.vittify.data.database.MIGRATION_50_51
import com.reddy.vittify.data.database.MIGRATION_51_52
import com.reddy.vittify.data.database.MIGRATION_52_53
import com.reddy.vittify.data.database.MIGRATION_53_54
import com.reddy.vittify.data.database.MIGRATION_58_59
import com.reddy.vittify.data.database.MIGRATION_59_60
import com.reddy.vittify.data.database.MIGRATION_60_61
import com.reddy.vittify.data.database.MIGRATION_61_62
import com.reddy.vittify.data.database.MIGRATION_62_63
import com.reddy.vittify.data.database.MIGRATION_63_64
import com.reddy.vittify.data.database.MIGRATION_64_65
import com.reddy.vittify.data.database.MIGRATION_65_66
import com.reddy.vittify.data.database.MIGRATION_66_67
import com.reddy.vittify.data.database.MIGRATION_67_68
import com.reddy.vittify.data.database.VittifyDatabase
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import java.math.BigDecimal
import java.time.LocalDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests Room schema migrations and edge-case SQLite queries against the real Android SQLite
 * engine on the emulator to catch schema mismatches, migration crashes, and precision/escaping bugs.
 */
@RunWith(AndroidJUnit4::class)
class DatabaseMigrationAndSqliteBugHuntTest {

    private val testDbName = "vittify_migration_bug_hunt.db"

    private val allMigrations = arrayOf(
        VittifyDatabase.MIGRATION_12_14,
        VittifyDatabase.MIGRATION_13_14,
        VittifyDatabase.MIGRATION_14_15,
        VittifyDatabase.MIGRATION_20_21,
        VittifyDatabase.MIGRATION_21_22,
        VittifyDatabase.MIGRATION_22_23,
        MIGRATION_48_49,
        MIGRATION_49_50,
        MIGRATION_50_51,
        MIGRATION_51_52,
        MIGRATION_52_53,
        MIGRATION_53_54,
        VittifyDatabase.MIGRATION_54_55,
        VittifyDatabase.MIGRATION_55_56,
        MIGRATION_58_59,
        MIGRATION_59_60,
        MIGRATION_60_61,
        MIGRATION_61_62,
        MIGRATION_62_63,
        MIGRATION_63_64,
        MIGRATION_64_65,
        MIGRATION_65_66,
        MIGRATION_66_67
    )

    @get:Rule
    val migrationHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        VittifyDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun migrate27To65_validatesCompleteUpgradePath() {
        migrationHelper.createDatabase(testDbName, 27).close()
        val migratedDb = migrationHelper.runMigrationsAndValidate(
            testDbName,
            65,
            true,
            *allMigrations
        )
        migratedDb.close()
    }

    @Test
    fun migrate48To65_validatesRecentUpgradePath() {
        migrationHelper.createDatabase(testDbName, 48).close()
        val migratedDb = migrationHelper.runMigrationsAndValidate(
            testDbName,
            65,
            true,
            *allMigrations
        )
        migratedDb.close()
    }

    @Test
    fun migrate58To65_and_64To65_preserveExistingRows() {
        migrationHelper.createDatabase(testDbName, 58).apply {
            execSQL(
                """
                INSERT INTO account_balances (bank_name, account_last4, balance, currency, timestamp, created_at)
                VALUES ('HDFC Bank', '4321', '12500.50', 'INR', '2026-01-01T10:00:00', '2026-01-01T10:00:00')
                """.trimIndent()
            )
            close()
        }

        val migratedDb = migrationHelper.runMigrationsAndValidate(
            testDbName,
            65,
            true,
            *allMigrations
        )
        migratedDb.query("SELECT bank_name, account_last4 FROM account_balances WHERE account_last4 = '4321'").use { cursor ->
            assertTrue("Expected migrated account row to survive upgrade", cursor.moveToFirst())
            assertEquals("HDFC Bank", cursor.getString(0))
            assertEquals("4321", cursor.getString(1))
        }
        migratedDb.close()
    }

    @Test
    fun migrate66To67_preservesBudgetsAndCreatesTagAndLedgerTables() {
        migrationHelper.createDatabase(testDbName, 66).apply {
            execSQL(
                """
                INSERT INTO budgets (name, amount, year, month, currency, is_active, created_at, updated_at)
                VALUES ('Legacy June', '20000.00', 2026, 6, 'INR', 1, '2026-06-01T00:00:00', '2026-06-01T00:00:00')
                """.trimIndent()
            )
            close()
        }

        val migratedDb = migrationHelper.runMigrationsAndValidate(
            testDbName,
            67,
            true,
            MIGRATION_66_67
        )
        migratedDb.query("SELECT name, scope_mode, net_reimbursements FROM budgets WHERE name = 'Legacy June'").use { cursor ->
            assertTrue("Expected legacy budget row to survive 66->67 migration", cursor.moveToFirst())
            assertEquals("ALL", cursor.getString(1))
            assertEquals(0, cursor.getInt(2))
        }
        migratedDb.close()
    }

    @Test
    fun migrate67To68_scopesUniqueCardAndAccountIndicesByOwner() {
        migrationHelper.createDatabase(testDbName, 67).apply {
            execSQL(
                """
                INSERT INTO account_balances (id, bank_name, account_last4, balance, currency, is_credit_card, is_wallet, icon_res_id, icon_name, color, is_sample, timestamp, created_at, updated_at, owner_id)
                VALUES ('acc-me', 'HDFC', '4321', '1000.00', 'INR', 0, 0, 0, '', '#33B5E5', 0, '2026-12-01T00:00:00', '2026-12-01T00:00:00', '2026-12-01T00:00:00', 'dev-me')
                """.trimIndent()
            )
            execSQL(
                """
                INSERT INTO cards (card_last4, card_type, bank_name, is_active, created_at, updated_at, currency, is_sample, owner_id)
                VALUES ('4321', 'CREDIT', 'HDFC', 1, '2026-12-01T00:00:00', '2026-12-01T00:00:00', 'INR', 0, 'dev-me')
                """.trimIndent()
            )
            close()
        }

        val migratedDb = migrationHelper.runMigrationsAndValidate(
            testDbName,
            68,
            true,
            MIGRATION_67_68
        )
        migratedDb.execSQL(
            """
            INSERT INTO account_balances (id, bank_name, account_last4, balance, currency, is_credit_card, is_wallet, icon_res_id, icon_name, color, is_sample, timestamp, created_at, updated_at, owner_id)
            VALUES ('acc-partner', 'HDFC', '4321', '5000.00', 'INR', 0, 0, 0, '', '#33B5E5', 0, '2026-12-01T00:00:00', '2026-12-01T00:00:00', '2026-12-01T00:00:00', 'dev-partner')
            """.trimIndent()
        )
        migratedDb.execSQL(
            """
            INSERT INTO cards (card_last4, card_type, bank_name, is_active, created_at, updated_at, currency, is_sample, owner_id)
            VALUES ('4321', 'CREDIT', 'HDFC', 1, '2026-12-01T00:00:00', '2026-12-01T00:00:00', 'INR', 0, 'dev-partner')
            """.trimIndent()
        )
        migratedDb.query("SELECT COUNT(*) FROM account_balances WHERE bank_name = 'HDFC' AND account_last4 = '4321'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(2, cursor.getInt(0))
        }
        migratedDb.query("SELECT COUNT(*) FROM cards WHERE bank_name = 'HDFC' AND card_last4 = '4321'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(2, cursor.getInt(0))
        }
        migratedDb.close()
    }


    @Test
    fun sqliteEdgeCaseStress_specialCharactersExtremePrecisionAndSoftDelete() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, VittifyDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            val txDao = db.transactionDao()
            val accountDao = db.accountBalanceDao()
            val now = LocalDateTime.now()

            accountDao.insertAccount(
                AccountBalanceEntity(
                    id = "acc-edge-1",
                    bankName = "O'Bank & Co.",
                    accountLast4 = "9999",
                    balance = BigDecimal("9999999999.99"),
                    currency = "INR"
                )
            )

            val adversarialMerchants = listOf(
                "O'Reilly'; DROP TABLE transactions; --",
                "☕ Café & ₹100 🎉",
                "   ",
                "VeryLongMerchant_" + "X".repeat(300)
            )

            val insertedIds = adversarialMerchants.mapIndexed { index, merchant ->
                txDao.insertTransaction(
                    TransactionEntity(
                        amount = if (index == 0) BigDecimal("0.01") else BigDecimal("123456789.87"),
                        merchantName = merchant,
                        category = "Food & Drinks",
                        transactionType = TransactionType.EXPENSE,
                        dateTime = now.minusMinutes(index.toLong()),
                        description = "Edge case #$index % _ \\ ' \"",
                        accountId = "acc-edge-1",
                        fromAccount = "9999"
                    )
                )
            }

            // SQL-like search wildcard & quote safety
            val searchQuoted = txDao.searchTransactionsList("DROP TABLE")
            assertEquals(1, searchQuoted.size)
            assertEquals("O'Reilly'; DROP TABLE transactions; --", searchQuoted.first().merchantName)

            val searchPercent = txDao.searchTransactionsList("%")
            assertTrue("Search for '%' should match description containing '%'", searchPercent.isNotEmpty())

            // Precision preserved on large BigDecimal amounts
            val largeRow = txDao.getTransactionById(insertedIds[1])
            assertNotNull(largeRow)
            assertEquals(0, BigDecimal("123456789.87").compareTo(largeRow!!.amount))

            // Soft delete and restore round-trip
            txDao.softDeleteTransaction(insertedIds.first())
            assertTrue(txDao.getTransactionById(insertedIds.first())?.isDeleted == true)
            txDao.restoreTransaction(insertedIds.first())
            assertTrue(txDao.getTransactionById(insertedIds.first())?.isDeleted == false)
        } finally {
            db.close()
        }
    }
}
