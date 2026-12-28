package com.reddy.vittify.bughunt

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.reddy.vittify.data.database.VittifyDatabase
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.BudgetEntity
import com.reddy.vittify.data.database.entity.BudgetScopeMode
import com.reddy.vittify.data.database.entity.CardEntity
import com.reddy.vittify.data.database.entity.CardType
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.CategoryType
import com.reddy.vittify.data.database.entity.LedgerDirection
import com.reddy.vittify.data.database.entity.PersonLedgerEntryEntity
import com.reddy.vittify.data.database.entity.SubscriptionEntity
import com.reddy.vittify.data.database.entity.SubscriptionState
import com.reddy.vittify.data.database.entity.TagEntity
import com.reddy.vittify.data.database.entity.TagType
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionItemEntity
import com.reddy.vittify.data.database.entity.TransactionItemTagEntity
import com.reddy.vittify.data.database.entity.TransactionTagEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.SyncJsonSerializer
import com.reddy.vittify.data.sync.engine.SyncMergeEngine
import com.reddy.vittify.data.sync.model.BudgetCategoryLimitSyncItem
import com.reddy.vittify.data.sync.model.BudgetCategoryLimitsSyncPayload
import com.reddy.vittify.data.sync.model.BudgetScopeCategorySyncItem
import com.reddy.vittify.data.sync.model.BudgetScopeSyncPayload
import com.reddy.vittify.data.sync.model.PersonLedgerEntrySyncPayload
import com.reddy.vittify.data.sync.model.SubcategorySyncPayload
import com.reddy.vittify.data.sync.model.SyncChangeEntity
import com.reddy.vittify.data.sync.model.SyncChangePayload
import com.reddy.vittify.data.sync.model.TagNaturalKey
import com.reddy.vittify.data.sync.model.TagSyncPayload
import com.reddy.vittify.data.sync.model.TransactionItemSyncItem
import com.reddy.vittify.data.sync.model.TransactionItemTagSyncGroup
import com.reddy.vittify.data.sync.model.TransactionItemsSyncPayload
import com.reddy.vittify.data.sync.model.TransactionTagsSyncPayload
import com.reddy.vittify.data.sync.qr.P2pPairingParser
import com.reddy.vittify.data.sync.security.P2pCryptoEngine
import java.math.BigDecimal
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented end-to-end tests exercising real Room v67 schema, foreign keys, cascades,
 * SyncMergeEngine ordering/permissions/LWW, split-item syncing, tags/ledger syncing,
 * malformed packet isolation, partner deletion, and P2pPairingParser URI handling.
 */
@RunWith(AndroidJUnit4::class)
class P2pSyncAndMergeBugHuntTest {

    private lateinit var context: Context
    private lateinit var db: VittifyDatabase
    private lateinit var prefs: P2pSyncPreferencesRepository
    private lateinit var serializer: SyncJsonSerializer
    private lateinit var mergeEngine: SyncMergeEngine
    private lateinit var cryptoEngine: P2pCryptoEngine

    private val myId = "dev-local"
    private val partnerId = "dev-partner"
    private val t0 = LocalDateTime.of(2026, 12, 20, 10, 0, 0)

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, VittifyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = P2pSyncPreferencesRepository(context)
        prefs.unpairPartner()
        prefs.setDeviceId(myId)
        prefs.setPartnerUserId(partnerId)
        prefs.setPartnerCanEditMyData(true)
        prefs.setPartnerCanDeleteMyData(true)
        serializer = SyncJsonSerializer()
        mergeEngine = SyncMergeEngine(db, serializer, prefs)
        cryptoEngine = P2pCryptoEngine()
    }

    @After
    fun tearDown() {
        prefs.unpairPartner()
        db.close()
    }

    @Test
    fun fullOutOfOrderBatch_syncsSplitItemsTagsBudgetsScopesAndSettlements() = runBlocking {
        val partnerPersonKey = TagNaturalKey(partnerId, TagType.PERSON, "wife")
        val partnerEventKey = TagNaturalKey(partnerId, TagType.TAG, "pregnancy")
        val tx = TransactionEntity(
            amount = BigDecimal("2000.00"),
            merchantName = "Apollo Pharmacy",
            category = "Healthcare",
            transactionType = TransactionType.EXPENSE,
            dateTime = t0,
            uuid = "tx-apollo-1",
            ownerId = partnerId,
            createdAt = t0,
            updatedAt = t0
        )
        val budget = BudgetEntity(
            name = "Pregnancy Fund",
            amount = BigDecimal("50000.00"),
            year = 2026,
            month = 12,
            ownerId = partnerId,
            scopeMode = BudgetScopeMode.FILTERED,
            netReimbursements = true,
            createdAt = t0,
            updatedAt = t0
        )
        val debt = PersonLedgerEntrySyncPayload(
            uuid = "led-debt-1",
            ownerId = partnerId,
            personKey = partnerPersonKey,
            transactionUuid = tx.uuid,
            itemIndex = 0,
            itemName = "Prenatal",
            direction = LedgerDirection.LENT,
            amount = BigDecimal("1200.00"),
            currency = "INR",
            settledEntryUuid = null,
            note = "Prenatal meds",
            dateTime = t0,
            updatedAt = t0
        )
        val settlement = debt.copy(
            uuid = "led-settle-1",
            direction = LedgerDirection.SETTLEMENT_RECEIVED,
            amount = BigDecimal("500.00"),
            settledEntryUuid = "led-debt-1",
            updatedAt = t0.plusMinutes(5)
        )

        // Deliberately send dependents BEFORE their dependencies
        val batch = listOf(
            SyncChangePayload(SyncChangeEntity.TYPE_LEDGER_ENTRY, settlement.uuid, SyncChangeEntity.OP_INSERT, serializer.toJson(settlement), 1L, partnerId, 1L),
            SyncChangePayload(SyncChangeEntity.TYPE_TRANSACTION_TAGS, tx.uuid, SyncChangeEntity.OP_UPDATE, serializer.toJson(
                TransactionTagsSyncPayload(
                    transactionUuid = tx.uuid,
                    transactionTags = listOf(partnerPersonKey, partnerEventKey),
                    itemTags = listOf(
                        TransactionItemTagSyncGroup(0, "Prenatal", BigDecimal("1200.00"), listOf(partnerPersonKey, partnerEventKey))
                    )
                )
            ), 2L, partnerId, 2L),
            SyncChangePayload(SyncChangeEntity.TYPE_BUDGET_SCOPE, "scope-1", SyncChangeEntity.OP_UPDATE, serializer.toJson(
                BudgetScopeSyncPayload(
                    budgetOwnerId = partnerId,
                    budgetName = budget.name,
                    budgetYear = budget.year,
                    budgetMonth = budget.month,
                    scopeMode = BudgetScopeMode.FILTERED,
                    netReimbursements = true,
                    categories = listOf(BudgetScopeCategorySyncItem("Healthcare", "Pharmacy")),
                    tags = listOf(partnerEventKey)
                )
            ), 3L, partnerId, 3L),
            SyncChangePayload(SyncChangeEntity.TYPE_BUDGET_CATEGORY_LIMITS, "lim-1", SyncChangeEntity.OP_UPDATE, serializer.toJson(
                BudgetCategoryLimitsSyncPayload(partnerId, budget.name, budget.year, budget.month, listOf(BudgetCategoryLimitSyncItem("Healthcare", BigDecimal("30000"))))
            ), 4L, partnerId, 4L),
            SyncChangePayload(SyncChangeEntity.TYPE_LEDGER_ENTRY, debt.uuid, SyncChangeEntity.OP_INSERT, serializer.toJson(debt), 5L, partnerId, 5L),
            SyncChangePayload(SyncChangeEntity.TYPE_TRANSACTION_ITEMS, tx.uuid, SyncChangeEntity.OP_UPDATE, serializer.toJson(
                TransactionItemsSyncPayload(tx.uuid, listOf(
                    TransactionItemSyncItem("Prenatal", BigDecimal("1200.00"), "Healthcare", "Pharmacy"),
                    TransactionItemSyncItem("Soap", BigDecimal("800.00"), "Shopping", null)
                ))
            ), 6L, partnerId, 6L),
            SyncChangePayload(SyncChangeEntity.TYPE_BUDGET, "b-1", SyncChangeEntity.OP_INSERT, serializer.toJson(budget), 7L, partnerId, 7L),
            SyncChangePayload(SyncChangeEntity.TYPE_TRANSACTION, tx.uuid, SyncChangeEntity.OP_INSERT, serializer.toJson(tx), 8L, partnerId, 8L),
            SyncChangePayload(SyncChangeEntity.TYPE_TAG, "t-1", SyncChangeEntity.OP_INSERT, serializer.toJson(
                TagSyncPayload(partnerId, "Wife", "wife", TagType.PERSON, "#FF00AA", "", false, t0)
            ), 9L, partnerId, 9L),
            SyncChangePayload(SyncChangeEntity.TYPE_TAG, "t-2", SyncChangeEntity.OP_INSERT, serializer.toJson(
                TagSyncPayload(partnerId, "Pregnancy", "pregnancy", TagType.TAG, "#00AAFF", "", false, t0)
            ), 10L, partnerId, 10L),
            SyncChangePayload(SyncChangeEntity.TYPE_SUBCATEGORY, "Healthcare:Pharmacy", SyncChangeEntity.OP_INSERT, serializer.toJson(
                SubcategorySyncPayload("Healthcare", "Pharmacy", 0, "medical", "#22AA66", false)
            ), 11L, partnerId, 11L),
            SyncChangePayload(SyncChangeEntity.TYPE_CATEGORY, "Healthcare", SyncChangeEntity.OP_INSERT, serializer.toJson(
                CategoryEntity(name = "Healthcare", iconResId = 0, iconName = "heart", color = "#FF0000", categoryType = CategoryType.EXPENSE, isSystem = false)
            ), 12L, partnerId, 12L)
        )

        val result = mergeEngine.applyRemoteChangesDetailed(batch)
        assertTrue("Expected zero failed changes, got ${result.failedChangeIds}", result.failedChangeIds.isEmpty())
        assertEquals(12, result.appliedCount)

        val savedTx = db.transactionDao().getTransactionByUuid(tx.uuid)
        assertNotNull(savedTx)
        val savedItems = db.transactionItemDao().getItemsForTransactionSync(savedTx!!.id).sortedBy { it.id }
        assertEquals(2, savedItems.size)
        assertEquals("Prenatal", savedItems[0].name)

        val itemTagRefs = db.tagDao().getItemTagsForTransactionSync(savedTx.id)
        assertEquals(2, itemTagRefs.filter { it.transactionItemId == savedItems[0].id }.size)
        assertEquals(0, itemTagRefs.filter { it.transactionItemId == savedItems[1].id }.size)

        val savedDebt = db.personLedgerDao().getEntryByUuid("led-debt-1")
        val savedSettlement = db.personLedgerDao().getEntryByUuid("led-settle-1")
        assertNotNull(savedDebt)
        assertNotNull(savedSettlement)
        assertEquals(savedItems[0].id, savedDebt!!.transactionItemId)
        assertEquals(savedDebt.id, savedSettlement!!.settledEntryId)

        val savedBudget = db.budgetDao().getAllBudgets().first().single()
        assertEquals(BudgetScopeMode.FILTERED, savedBudget.scopeMode)
        assertTrue(savedBudget.netReimbursements)
        assertEquals(1, db.budgetDao().getScopeCategoriesForBudgetSync(savedBudget.id).size)
        assertEquals(1, db.budgetDao().getTagIdsForBudgetSync(savedBudget.id).size)
        assertEquals(1, db.budgetDao().getCategoryLimitsForBudgetSync(savedBudget.id).size)

        // In-place item update preserves item IDs, item tags, and ledger link
        val itemRenameRes = mergeEngine.applyRemoteChangesDetailed(
            listOf(
                SyncChangePayload(SyncChangeEntity.TYPE_TRANSACTION_ITEMS, tx.uuid, SyncChangeEntity.OP_UPDATE, serializer.toJson(
                    TransactionItemsSyncPayload(tx.uuid, listOf(
                        TransactionItemSyncItem("Prenatal Vitamins", BigDecimal("1250.00"), "Healthcare", "Pharmacy"),
                        TransactionItemSyncItem("Soap", BigDecimal("750.00"), "Shopping", null)
                    ))
                ), 20L, partnerId, 20L)
            )
        )
        assertTrue(itemRenameRes.failedChangeIds.isEmpty())
        val updatedItems = db.transactionItemDao().getItemsForTransactionSync(savedTx.id).sortedBy { it.id }
        assertEquals(savedItems[0].id, updatedItems[0].id)
        assertEquals("Prenatal Vitamins", updatedItems[0].name)
        assertEquals(2, db.tagDao().getItemTagsForTransactionSync(savedTx.id).size)
        assertEquals(updatedItems[0].id, db.personLedgerDao().getEntryByUuid("led-debt-1")!!.transactionItemId)

        // Clearing item tags removes stale item tags cleanly
        mergeEngine.applyRemoteChangesDetailed(
            listOf(
                SyncChangePayload(SyncChangeEntity.TYPE_TRANSACTION_TAGS, tx.uuid, SyncChangeEntity.OP_UPDATE, serializer.toJson(
                    TransactionTagsSyncPayload(tx.uuid, emptyList(), emptyList())
                ), 21L, partnerId, 21L)
            )
        )
        assertEquals(0, db.tagDao().getTagIdsForTransactionSync(savedTx.id).size)
        assertEquals(0, db.tagDao().getItemTagsForTransactionSync(savedTx.id).size)

        // Reverting budget scope FILTERED -> ALL clears scope rows
        mergeEngine.applyRemoteChangesDetailed(
            listOf(
                SyncChangePayload(SyncChangeEntity.TYPE_BUDGET_SCOPE, "scope-2", SyncChangeEntity.OP_UPDATE, serializer.toJson(
                    BudgetScopeSyncPayload(partnerId, budget.name, budget.year, budget.month, BudgetScopeMode.ALL, false, emptyList(), emptyList())
                ), 22L, partnerId, 22L)
            )
        )
        val revertedBudget = db.budgetDao().getAllBudgets().first().single()
        assertEquals(BudgetScopeMode.ALL, revertedBudget.scopeMode)
        assertFalse(revertedBudget.netReimbursements)
        assertEquals(0, db.budgetDao().getScopeCategoriesForBudgetSync(revertedBudget.id).size)
        assertEquals(0, db.budgetDao().getTagIdsForBudgetSync(revertedBudget.id).size)

        // OP_DELETE transaction keeps remote updatedAt and deletes linked ledger entries
        val deleteTime = t0.plusHours(2)
        mergeEngine.applyRemoteChangesDetailed(
            listOf(
                SyncChangePayload(SyncChangeEntity.TYPE_TRANSACTION, tx.uuid, SyncChangeEntity.OP_DELETE, serializer.toJson(
                    tx.copy(isDeleted = true, updatedAt = deleteTime)
                ), 23L, partnerId, 23L)
            )
        )
        val deletedTx = db.transactionDao().getTransactionByUuid(tx.uuid)!!
        assertTrue(deletedTx.isDeleted)
        assertEquals(deleteTime, deletedTx.updatedAt)
        assertNull(db.personLedgerDao().getEntryByUuid("led-debt-1"))
        assertNull(db.personLedgerDao().getEntryByUuid("led-settle-1"))
    }

    @Test
    fun permissionsBlockEditsAndDeletesAcrossAllOwnedEntities() = runBlocking {
        val localTxId = db.transactionDao().insertTransaction(
            TransactionEntity(
                amount = BigDecimal("100.00"),
                merchantName = "Local Coffee",
                category = "Food",
                transactionType = TransactionType.EXPENSE,
                dateTime = t0,
                uuid = "tx-local-1",
                ownerId = myId,
                createdAt = t0,
                updatedAt = t0
            )
        )
        val localItemId = db.transactionItemDao().insertItem(
            TransactionItemEntity(transactionId = localTxId, name = "Latte", amount = BigDecimal("100.00"), category = "Food")
        )
        val localTagId = db.tagDao().insertTag(
            TagEntity(name = "Work", normalizedName = "work", type = TagType.TAG, ownerId = myId, createdAt = t0, updatedAt = t0)
        )
        db.tagDao().insertTransactionTags(listOf(TransactionTagEntity(localTxId, localTagId)))
        db.tagDao().insertTransactionItemTags(listOf(TransactionItemTagEntity(localItemId, localTagId)))

        db.accountBalanceDao().insertBalance(
            AccountBalanceEntity(id = "acc-local", bankName = "HDFC", accountLast4 = "1111", balance = BigDecimal("5000"), timestamp = t0, ownerId = myId, updatedAt = t0)
        )
        db.cardDao().insertCard(
            CardEntity(cardLast4 = "2222", cardType = CardType.CREDIT, bankName = "HDFC", nickname = "My Card", ownerId = myId, updatedAt = t0)
        )
        db.budgetDao().insertBudget(
            BudgetEntity(name = "My Budget", amount = BigDecimal("1000"), year = 2026, month = 12, ownerId = myId, updatedAt = t0)
        )
        db.subscriptionDao().insertSubscription(
            SubscriptionEntity(merchantName = "Netflix", amount = BigDecimal("499"), nextPaymentDate = null, ownerId = myId, state = SubscriptionState.ACTIVE, updatedAt = t0)
        )
        db.personLedgerDao().insertEntry(
            PersonLedgerEntryEntity(uuid = "led-local", personTagId = localTagId, direction = LedgerDirection.LENT, amount = BigDecimal("50"), currency = "INR", dateTime = t0, ownerId = myId, createdAt = t0, updatedAt = t0)
        )

        prefs.setPartnerCanEditMyData(false)
        prefs.setPartnerCanDeleteMyData(false)

        val later = t0.plusHours(1)
        val hostileChanges = listOf(
            SyncChangePayload(SyncChangeEntity.TYPE_TRANSACTION, "tx-local-1", SyncChangeEntity.OP_UPDATE, serializer.toJson(
                TransactionEntity(amount = BigDecimal("999"), merchantName = "Hacked", category = "Food", transactionType = TransactionType.EXPENSE, dateTime = t0, uuid = "tx-local-1", ownerId = myId, updatedAt = later)
            ), 1L, partnerId, 1L),
            SyncChangePayload(SyncChangeEntity.TYPE_TRANSACTION, "tx-local-1", SyncChangeEntity.OP_DELETE, serializer.toJson(
                TransactionEntity(amount = BigDecimal("100"), merchantName = "Local Coffee", category = "Food", transactionType = TransactionType.EXPENSE, dateTime = t0, uuid = "tx-local-1", ownerId = myId, isDeleted = true, updatedAt = later)
            ), 2L, partnerId, 2L),
            SyncChangePayload(SyncChangeEntity.TYPE_TRANSACTION_ITEMS, "tx-local-1", SyncChangeEntity.OP_UPDATE, serializer.toJson(
                TransactionItemsSyncPayload("tx-local-1", emptyList())
            ), 3L, partnerId, 3L),
            SyncChangePayload(SyncChangeEntity.TYPE_TRANSACTION_TAGS, "tx-local-1", SyncChangeEntity.OP_DELETE, serializer.toJson(
                TransactionTagsSyncPayload("tx-local-1", emptyList(), emptyList())
            ), 4L, partnerId, 4L),
            SyncChangePayload(SyncChangeEntity.TYPE_ACCOUNT, "acc-local", SyncChangeEntity.OP_UPDATE, serializer.toJson(
                AccountBalanceEntity(id = "acc-local", bankName = "HDFC", accountLast4 = "1111", balance = BigDecimal("0"), timestamp = later, ownerId = myId, updatedAt = later)
            ), 5L, partnerId, 5L),
            SyncChangePayload(SyncChangeEntity.TYPE_CARD, "HDFC:2222", SyncChangeEntity.OP_DELETE, serializer.toJson(
                CardEntity(cardLast4 = "2222", cardType = CardType.CREDIT, bankName = "HDFC", nickname = "My Card", ownerId = myId, updatedAt = later)
            ), 6L, partnerId, 6L),
            SyncChangePayload(SyncChangeEntity.TYPE_BUDGET, "b", SyncChangeEntity.OP_UPDATE, serializer.toJson(
                BudgetEntity(name = "My Budget", amount = BigDecimal("1"), year = 2026, month = 12, ownerId = myId, updatedAt = later)
            ), 7L, partnerId, 7L),
            SyncChangePayload(SyncChangeEntity.TYPE_BUDGET_SCOPE, "bs", SyncChangeEntity.OP_UPDATE, serializer.toJson(
                BudgetScopeSyncPayload(myId, "My Budget", 2026, 12, BudgetScopeMode.FILTERED, true, emptyList(), emptyList())
            ), 8L, partnerId, 8L),
            SyncChangePayload(SyncChangeEntity.TYPE_SUBSCRIPTION, "s", SyncChangeEntity.OP_DELETE, serializer.toJson(
                SubscriptionEntity(merchantName = "Netflix", amount = BigDecimal("499"), nextPaymentDate = null, ownerId = myId, updatedAt = later)
            ), 9L, partnerId, 9L),
            SyncChangePayload(SyncChangeEntity.TYPE_TAG, "t", SyncChangeEntity.OP_DELETE, serializer.toJson(
                TagSyncPayload(myId, "Work", "work", TagType.TAG, "#000000", "", false, later)
            ), 10L, partnerId, 10L),
            SyncChangePayload(SyncChangeEntity.TYPE_LEDGER_ENTRY, "led-local", SyncChangeEntity.OP_DELETE, serializer.toJson(
                PersonLedgerEntrySyncPayload("led-local", myId, TagNaturalKey(myId, TagType.TAG, "work"), direction = LedgerDirection.LENT, amount = BigDecimal("50"), currency = "INR", dateTime = t0, updatedAt = later)
            ), 11L, partnerId, 11L)
        )

        val result = mergeEngine.applyRemoteChangesDetailed(hostileChanges)
        assertEquals(0, result.appliedCount)
        assertEquals("Local Coffee", db.transactionDao().getTransactionById(localTxId)!!.merchantName)
        assertFalse(db.transactionDao().getTransactionById(localTxId)!!.isDeleted)
        assertEquals(1, db.transactionItemDao().getItemsForTransactionSync(localTxId).size)
        assertEquals(1, db.tagDao().getTagIdsForTransactionSync(localTxId).size)
        assertEquals(1, db.tagDao().getItemTagsForTransactionSync(localTxId).size)
        assertEquals(0, BigDecimal("5000").compareTo(db.accountBalanceDao().getBalanceById("acc-local")!!.balance))
        assertEquals(1, db.cardDao().getAllCards().first().size)
        assertEquals(0, BigDecimal("1000").compareTo(db.budgetDao().getAllBudgets().first().single().amount))
        assertEquals(BudgetScopeMode.ALL, db.budgetDao().getAllBudgets().first().single().scopeMode)
        assertEquals(SubscriptionState.ACTIVE, db.subscriptionDao().getAllSubscriptions().first().single().state)
        assertEquals(1, db.tagDao().getAllTagsSync().size)
        assertNotNull(db.personLedgerDao().getEntryByUuid("led-local"))
    }

    @Test
    fun malformedChangeIsReportedWithoutAbortingHealthyChangesInBatch() = runBlocking {
        val validTag = SyncChangePayload(
            SyncChangeEntity.TYPE_TAG, "t-good", SyncChangeEntity.OP_INSERT,
            serializer.toJson(TagSyncPayload(partnerId, "Goa Trip", "goa trip", TagType.TAG, "#11AA99", "", false, t0)),
            1L, partnerId, 101L
        )
        val broken = SyncChangePayload(
            SyncChangeEntity.TYPE_TRANSACTION, "tx-bad", SyncChangeEntity.OP_INSERT,
            "{not-valid-json", 2L, partnerId, 102L
        )
        val res = mergeEngine.applyRemoteChangesDetailed(listOf(broken, validTag))
        assertEquals(1, res.appliedCount)
        assertEquals(setOf(102L), res.failedChangeIds)
        assertNotNull(db.tagDao().findTagByNaturalKey(partnerId, TagType.TAG, "goa trip"))
    }

    @Test
    fun sameCardLast4AndSubscriptionDifferentOwnersDoNotCollide() = runBlocking {
        db.accountBalanceDao().insertBalance(
            AccountBalanceEntity(id = "acc-mine", bankName = "HDFC", accountLast4 = "4321", balance = BigDecimal("1000"), timestamp = t0, ownerId = myId, updatedAt = t0)
        )
        db.cardDao().insertCard(
            CardEntity(cardLast4 = "4321", cardType = CardType.CREDIT, bankName = "HDFC", nickname = "Mine", ownerId = myId, updatedAt = t0)
        )
        db.subscriptionDao().insertSubscription(
            SubscriptionEntity(merchantName = "Spotify", amount = BigDecimal("119"), nextPaymentDate = null, ownerId = myId, updatedAt = t0)
        )

        mergeEngine.applyRemoteChangesDetailed(
            listOf(
                SyncChangePayload(SyncChangeEntity.TYPE_ACCOUNT, "acc-p", SyncChangeEntity.OP_INSERT, serializer.toJson(
                    AccountBalanceEntity(id = "acc-p", bankName = "HDFC", accountLast4 = "4321", balance = BigDecimal("9999"), timestamp = t0.plusMinutes(10), ownerId = partnerId, updatedAt = t0.plusMinutes(10))
                ), 0L, partnerId, 0L),
                SyncChangePayload(SyncChangeEntity.TYPE_CARD, "HDFC:4321", SyncChangeEntity.OP_INSERT, serializer.toJson(
                    CardEntity(cardLast4 = "4321", cardType = CardType.CREDIT, bankName = "HDFC", nickname = "Partner Card", ownerId = partnerId, updatedAt = t0.plusMinutes(10))
                ), 1L, partnerId, 1L),
                SyncChangePayload(SyncChangeEntity.TYPE_SUBSCRIPTION, "sub-p", SyncChangeEntity.OP_INSERT, serializer.toJson(
                    SubscriptionEntity(merchantName = "Spotify", amount = BigDecimal("119"), nextPaymentDate = null, ownerId = partnerId, updatedAt = t0.plusMinutes(10))
                ), 2L, partnerId, 2L)
            )
        )

        assertEquals(2, db.accountBalanceDao().getAllBalances().first().size)
        assertEquals(2, db.cardDao().getAllCards().first().size)
        assertEquals(2, db.subscriptionDao().getAllSubscriptions().first().size)
    }

    @Test
    fun distinctUuidsWithSameContentDoNotCollapse() = runBlocking {
        val tx1 = TransactionEntity(amount = BigDecimal("50"), merchantName = "Chai", category = "Food", transactionType = TransactionType.EXPENSE, dateTime = t0, uuid = "uuid-chai-1", ownerId = partnerId, createdAt = t0, updatedAt = t0)
        val tx2 = tx1.copy(uuid = "uuid-chai-2")
        mergeEngine.applyRemoteChangesDetailed(
            listOf(
                SyncChangePayload(SyncChangeEntity.TYPE_TRANSACTION, tx1.uuid, SyncChangeEntity.OP_INSERT, serializer.toJson(tx1), 1L, partnerId, 1L),
                SyncChangePayload(SyncChangeEntity.TYPE_TRANSACTION, tx2.uuid, SyncChangeEntity.OP_INSERT, serializer.toJson(tx2), 2L, partnerId, 2L)
            )
        )
        assertEquals(2, db.transactionDao().getAllTransactionsIncludingDeleted().first().size)
    }

    @Test
    fun pairingParserHandlesUriPlainCodeBlankAndSelfPairing() {
        val uri = P2pPairingParser.buildPairingUri("vittify-abc12345", "dev-other", "Pixel 9")
        val valid = P2pPairingParser.parse(uri, "vittify-mine", "dev-me", cryptoEngine)
        assertTrue(valid is P2pPairingParser.ParseResult.Valid)
        val v = valid as P2pPairingParser.ParseResult.Valid
        assertEquals("vittify-abc12345", v.clusterId)
        assertEquals("dev-other", v.partnerDeviceId)
        assertEquals("Pixel 9", v.partnerDeviceName)

        assertTrue(P2pPairingParser.parse("   ", "vittify-mine", "dev-me", cryptoEngine) is P2pPairingParser.ParseResult.BlankInput)
        assertTrue(P2pPairingParser.parse("vittify-mine", "vittify-mine", "dev-me", cryptoEngine) is P2pPairingParser.ParseResult.SelfPairingError)
        val selfUri = P2pPairingParser.buildPairingUri("vittify-other", "dev-me", "Same Phone")
        assertTrue(P2pPairingParser.parse(selfUri, "vittify-mine", "dev-me", cryptoEngine) is P2pPairingParser.ParseResult.SelfPairingError)
    }

    @Test
    fun ownerScopedCardAndAccountRepos_doNotHijackPartnerRecords() = runBlocking {
        val partnerAccId = db.accountBalanceDao().insertBalance(
            AccountBalanceEntity(
                id = "acc-partner-hdfc",
                bankName = "HDFC",
                accountLast4 = "4321",
                balance = BigDecimal("77777.00"),
                timestamp = t0,
                ownerId = partnerId,
                updatedAt = t0
            )
        )
        assertTrue(partnerAccId > 0)
        db.cardDao().insertCard(
            CardEntity(
                cardLast4 = "4321",
                cardType = CardType.CREDIT,
                bankName = "HDFC",
                nickname = "Partner HDFC",
                ownerId = partnerId,
                updatedAt = t0
            )
        )

        val lazyPrefs = dagger.Lazy<P2pSyncPreferencesRepository> { prefs }
        val cardRepo = com.reddy.vittify.data.repository.CardRepository(
            cardDao = db.cardDao(),
            p2pPreferences = lazyPrefs
        )
        val accountRepo = com.reddy.vittify.data.repository.AccountBalanceRepository(
            accountBalanceDao = db.accountBalanceDao(),
            context = context,
            cardDao = db.cardDao(),
            p2pPreferences = lazyPrefs
        )

        val localCard = cardRepo.findOrCreateCard("4321", "HDFC", isCredit = true)
        assertEquals(myId, localCard.ownerId)
        assertEquals(2, db.cardDao().getAllCards().first().size)

        accountRepo.insertBalanceFromTransaction(
            bankName = "HDFC",
            accountLast4 = "4321",
            balance = BigDecimal("1234.00"),
            timestamp = t0.plusMinutes(5),
            transactionId = null,
            isCreditCard = false
        )
        val localAccId = accountRepo.insertTransactionBalance(
            bankName = "HDFC",
            accountLast4 = "4321",
            amount = BigDecimal("50"),
            transactionType = TransactionType.EXPENSE,
            explicitBalance = null,
            timestamp = t0.plusMinutes(10),
            transactionId = null,
            creditLimit = null,
            isCreditCard = false,
            smsSource = null,
            currency = "INR"
        )
        accountRepo.insertBalanceUpdate(
            bankName = "HDFC",
            accountLast4 = "4321",
            balance = BigDecimal("5000.00"),
            timestamp = t0.plusMinutes(15)
        )

        val allAccounts = db.accountBalanceDao().getAllBalances().first()
        assertEquals(2, allAccounts.size)
        val partnerAcc = db.accountBalanceDao().getBalanceById("acc-partner-hdfc")!!
        assertEquals(partnerId, partnerAcc.ownerId)
        assertEquals(0, BigDecimal("77777.00").compareTo(partnerAcc.balance))
        val myAcc = db.accountBalanceDao().getBalanceById(localAccId)!!
        assertEquals(myId, myAcc.ownerId)
        assertEquals(0, BigDecimal("5000.00").compareTo(myAcc.balance))
    }

    @Test
    fun largeBatch250TransactionsWithSplitsAndReplay_isIdempotent() = runBlocking {
        val changes = mutableListOf<SyncChangePayload>()
        val tagKey = TagNaturalKey(partnerId, TagType.TAG, "stress")
        changes += SyncChangePayload(
            SyncChangeEntity.TYPE_TAG, "t-stress", SyncChangeEntity.OP_INSERT,
            serializer.toJson(TagSyncPayload(partnerId, "Stress", "stress", TagType.TAG, "#0088FF", "", false, t0)),
            1L, partnerId, 1L
        )
        for (i in 1..250) {
            val uuid = "stress-tx-$i"
            val tx = TransactionEntity(
                amount = BigDecimal(i * 10),
                merchantName = "Merchant $i",
                category = "Food",
                transactionType = TransactionType.EXPENSE,
                dateTime = t0.plusMinutes(i.toLong()),
                uuid = uuid,
                ownerId = partnerId,
                createdAt = t0,
                updatedAt = t0
            )
            changes += SyncChangePayload(SyncChangeEntity.TYPE_TRANSACTION, uuid, SyncChangeEntity.OP_INSERT, serializer.toJson(tx), i.toLong(), partnerId, (100 + i).toLong())
            if (i % 5 == 0) {
                changes += SyncChangePayload(
                    SyncChangeEntity.TYPE_TRANSACTION_ITEMS, uuid, SyncChangeEntity.OP_UPDATE,
                    serializer.toJson(TransactionItemsSyncPayload(uuid, listOf(
                        TransactionItemSyncItem("Part A", BigDecimal(i * 6), "Food"),
                        TransactionItemSyncItem("Part B", BigDecimal(i * 4), "Shopping")
                    ))),
                    i.toLong(), partnerId, (1000 + i).toLong()
                )
                changes += SyncChangePayload(
                    SyncChangeEntity.TYPE_TRANSACTION_TAGS, uuid, SyncChangeEntity.OP_UPDATE,
                    serializer.toJson(TransactionTagsSyncPayload(uuid, listOf(tagKey), listOf(
                        TransactionItemTagSyncGroup(0, "Part A", BigDecimal(i * 6), listOf(tagKey))
                    ))),
                    i.toLong(), partnerId, (2000 + i).toLong()
                )
            }
        }

        // Reverse order to stress dependency sorting across 351 records
        val firstRun = mergeEngine.applyRemoteChangesDetailed(changes.reversed())
        assertTrue(firstRun.failedChangeIds.isEmpty())
        assertEquals(250, db.transactionDao().getAllTransactionsIncludingDeleted().first().size)
        assertEquals(100, db.transactionItemDao().getAllItemsSync().size)
        assertEquals(50, db.tagDao().getAllTransactionItemTagsSync().size)

        // Replay entire batch; counts must remain identical
        val replay = mergeEngine.applyRemoteChangesDetailed(changes)
        assertTrue(replay.failedChangeIds.isEmpty())
        assertEquals(250, db.transactionDao().getAllTransactionsIncludingDeleted().first().size)
        assertEquals(100, db.transactionItemDao().getAllItemsSync().size)
        assertEquals(50, db.tagDao().getAllTransactionItemTagsSync().size)
    }

    @Test
    fun deletePartnerData_removesAllPartnerTablesAndPreservesLocalAndBlankOwner() = runBlocking {
        // Seed local + blank + partner data
        val localTx = db.transactionDao().insertTransaction(
            TransactionEntity(amount = BigDecimal("10"), merchantName = "Mine", category = "Food", transactionType = TransactionType.EXPENSE, dateTime = t0, uuid = "tx-mine", ownerId = myId)
        )
        val blankTx = db.transactionDao().insertTransaction(
            TransactionEntity(amount = BigDecimal("20"), merchantName = "Legacy", category = "Food", transactionType = TransactionType.EXPENSE, dateTime = t0, uuid = "tx-blank", ownerId = "")
        )
        val partnerTx = db.transactionDao().insertTransaction(
            TransactionEntity(amount = BigDecimal("30"), merchantName = "Partner", category = "Food", transactionType = TransactionType.EXPENSE, dateTime = t0, uuid = "tx-partner", ownerId = partnerId)
        )
        db.transactionItemDao().insertItem(TransactionItemEntity(transactionId = partnerTx, name = "PItem", amount = BigDecimal("30"), category = "Food"))
        val myTag = db.tagDao().insertTag(TagEntity(name = "MineTag", normalizedName = "minetag", type = TagType.PERSON, ownerId = myId))
        val pTag = db.tagDao().insertTag(TagEntity(name = "PartnerTag", normalizedName = "partnertag", type = TagType.PERSON, ownerId = partnerId))
        db.personLedgerDao().insertEntry(PersonLedgerEntryEntity(uuid = "led-m", personTagId = myTag, transactionId = localTx, direction = LedgerDirection.LENT, amount = BigDecimal("10"), currency = "INR", dateTime = t0, ownerId = myId))
        db.personLedgerDao().insertEntry(PersonLedgerEntryEntity(uuid = "led-p", personTagId = pTag, transactionId = partnerTx, direction = LedgerDirection.LENT, amount = BigDecimal("30"), currency = "INR", dateTime = t0, ownerId = partnerId))
        db.accountBalanceDao().insertBalance(AccountBalanceEntity(id = "a-m", bankName = "HDFC", accountLast4 = "1111", balance = BigDecimal("100"), timestamp = t0, ownerId = myId))
        db.accountBalanceDao().insertBalance(AccountBalanceEntity(id = "a-p", bankName = "HDFC", accountLast4 = "1111", balance = BigDecimal("200"), timestamp = t0, ownerId = partnerId))
        db.cardDao().insertCard(CardEntity(cardLast4 = "1111", cardType = CardType.CREDIT, bankName = "HDFC", ownerId = myId))
        db.cardDao().insertCard(CardEntity(cardLast4 = "1111", cardType = CardType.CREDIT, bankName = "HDFC", ownerId = partnerId))
        db.budgetDao().insertBudget(BudgetEntity(name = "MineB", amount = BigDecimal("500"), year = 2026, month = 12, ownerId = myId))
        db.budgetDao().insertBudget(BudgetEntity(name = "PartnerB", amount = BigDecimal("600"), year = 2026, month = 12, ownerId = partnerId))
        db.subscriptionDao().insertSubscription(SubscriptionEntity(merchantName = "S1", amount = BigDecimal("99"), nextPaymentDate = null, ownerId = myId))
        db.subscriptionDao().insertSubscription(SubscriptionEntity(merchantName = "S2", amount = BigDecimal("99"), nextPaymentDate = null, ownerId = partnerId))

        // Execute the exact partner deletion queries P2pSyncEngine.deletePartnerData runs
        db.transactionDao().deletePartnerTransactions(partnerId, myId)
        db.accountBalanceDao().deletePartnerBalances(partnerId, myId)
        db.cardDao().deletePartnerCards(partnerId, myId)
        db.budgetDao().deletePartnerBudgetCategoryLimits(partnerId, myId)
        db.budgetDao().deletePartnerBudgets(partnerId, myId)
        db.personLedgerDao().deletePartnerEntries(partnerId, myId)
        db.tagDao().deletePartnerTags(partnerId, myId)
        db.subscriptionDao().deletePartnerSubscriptions(partnerId, myId)

        assertEquals(2, db.transactionDao().getAllTransactionsIncludingDeleted().first().size)
        assertNotNull(db.transactionDao().getTransactionById(localTx))
        assertNotNull(db.transactionDao().getTransactionById(blankTx))
        assertEquals(0, db.transactionItemDao().getAllItemsSync().size)
        assertEquals(1, db.tagDao().getAllTagsSync().size)
        assertEquals(1, db.personLedgerDao().getAllEntriesSync().size)
        assertEquals(1, db.accountBalanceDao().getAllBalances().first().size)
        assertEquals(1, db.cardDao().getAllCards().first().size)
        assertEquals(1, db.budgetDao().getAllBudgets().first().size)
        assertEquals(1, db.subscriptionDao().getAllSubscriptions().first().size)
    }

    @Test
    fun cryptoEngine_randomIvAndTamperRejection() {
        val key = cryptoEngine.deriveKey("vittify-brute-secret")
        val pt = "Sensitive transaction ₹99,999.99".toByteArray()
        val c1 = cryptoEngine.encrypt(pt, key)
        val c2 = cryptoEngine.encrypt(pt, key)
        assertFalse("Each encryption must use a fresh random IV", c1.contentEquals(c2))
        assertEquals(String(pt), String(cryptoEngine.decrypt(c1, key)))
        assertEquals(String(pt), String(cryptoEngine.decrypt(c2, key)))

        val bad = c1.clone()
        bad[bad.lastIndex] = (bad.last().toInt() xor 0x01).toByte()
        var threw = false
        try {
            cryptoEngine.decrypt(bad, key)
        } catch (_: Exception) {
            threw = true
        }
        assertTrue("Tampered ciphertext must fail authentication", threw)
    }
}
