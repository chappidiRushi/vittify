package com.reddy.vittify.domain.service

import android.content.ContextWrapper
import com.reddy.vittify.data.database.dao.AccountBalanceDao
import com.reddy.vittify.data.database.dao.CategoryDao
import com.reddy.vittify.data.database.dao.SubcategoryDao
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.CategoryRepository
import com.reddy.vittify.data.repository.SubcategoryRepository
import com.reddy.vittify.domain.model.rule.ActionType
import com.reddy.vittify.domain.model.rule.ConditionOperator
import com.reddy.vittify.domain.model.rule.RuleAction
import com.reddy.vittify.domain.model.rule.RuleCondition
import com.reddy.vittify.domain.model.rule.TransactionField
import com.reddy.vittify.domain.model.rule.TransactionRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.math.BigDecimal
import java.time.LocalDateTime

class RuleEngineTagActionsTest {

    private fun emptyProxy(clazz: Class<*>): Any = Proxy.newProxyInstance(
        clazz.classLoader,
        arrayOf(clazz)
    ) { _, method, _ ->
        when {
            method.returnType == Flow::class.java -> flowOf(emptyList<Any>())
            method.returnType == List::class.java -> emptyList<Any>()
            method.returnType == Int::class.javaPrimitiveType -> 0
            method.returnType == Long::class.javaPrimitiveType -> 0L
            method.returnType == Boolean::class.javaPrimitiveType -> false
            else -> null
        }
    }

    private fun buildEngine(): RuleEngine {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val context = ContextWrapper(null)
        val categoryDao = emptyProxy(CategoryDao::class.java) as CategoryDao
        val subcategoryDao = emptyProxy(SubcategoryDao::class.java) as SubcategoryDao
        val categoryRepo = CategoryRepository(categoryDao, context, scope)
        val subcategoryRepo = SubcategoryRepository(subcategoryDao, categoryDao, context, scope)
        val accountRepo = AccountBalanceRepository(StubAccountBalanceDao(), context)
        return RuleEngine(subcategoryRepo, categoryRepo, accountRepo)
    }

    private fun sampleTx(merchant: String = "Apollo Hospital") = TransactionEntity(
        id = 10L,
        amount = BigDecimal("1500.00"),
        merchantName = merchant,
        category = "Healthcare",
        transactionType = TransactionType.EXPENSE,
        dateTime = LocalDateTime.of(2026, 6, 15, 11, 30)
    )

    @Test
    fun addAndRemoveTagActionsEmitFieldModifications() = runTest {
        val engine = buildEngine()
        val addTagRule = TransactionRule(
            id = "r1",
            name = "Auto-tag Pregnancy",
            priority = 10,
            conditions = listOf(RuleCondition(TransactionField.MERCHANT, ConditionOperator.CONTAINS, "Apollo")),
            actions = listOf(
                RuleAction(TransactionField.TAG, ActionType.ADD_TAG, "Pregnancy"),
                RuleAction(TransactionField.PERSON, ActionType.ADD_TAG, "Wife")
            )
        )
        val removeTagRule = TransactionRule(
            id = "r2",
            name = "Remove old tag",
            priority = 20,
            conditions = listOf(RuleCondition(TransactionField.MERCHANT, ConditionOperator.CONTAINS, "Apollo")),
            actions = listOf(RuleAction(TransactionField.TAG, ActionType.REMOVE_TAG, "Misc"))
        )

        val (_, applications) = engine.evaluateRules(
            transaction = sampleTx(),
            smsText = "Paid Rs 1500 at Apollo Hospital",
            rules = listOf(addTagRule, removeTagRule)
        )

        val mods = applications.flatMap { it.fieldsModified }
        assertEquals(3, mods.size)
        assertTrue(mods.any { it.field == TransactionField.TAG && it.actionType == ActionType.ADD_TAG && it.newValue == "Pregnancy" })
        assertTrue(mods.any { it.field == TransactionField.PERSON && it.actionType == ActionType.ADD_TAG && it.newValue == "Wife" })
        assertTrue(mods.any { it.field == TransactionField.TAG && it.actionType == ActionType.REMOVE_TAG && it.newValue == "Misc" })
    }

    @Test
    fun tagAndPersonConditionFieldsDoNotCrashEngine() = runTest {
        val engine = buildEngine()
        val rule = TransactionRule(
            id = "r3",
            name = "Tag condition check",
            priority = 10,
            conditions = listOf(RuleCondition(TransactionField.TAG, ConditionOperator.EQUALS, "Pregnancy")),
            actions = listOf(RuleAction(TransactionField.PERSON, ActionType.ADD_TAG, "Wife"))
        )

        val (_, applications) = engine.evaluateRules(
            transaction = sampleTx(),
            smsText = "Paid Rs 1500 at Apollo",
            rules = listOf(rule)
        )
        assertTrue(applications.isEmpty())
    }

    private class StubAccountBalanceDao : AccountBalanceDao() {
        override suspend fun insertAccount(account: AccountBalanceEntity): Long = 1L
        override suspend fun insertBalance(balance: AccountBalanceEntity): Long = 1L
        override suspend fun getAccountById(id: String): AccountBalanceEntity? = null
        override fun getAccountByIdFlow(id: String): Flow<AccountBalanceEntity?> = flowOf(null)
        override suspend fun getBalanceById(id: String): AccountBalanceEntity? = null
        override suspend fun getLatestBalance(bankName: String, accountLast4: String): AccountBalanceEntity? = null
        override suspend fun getLatestBalanceForOwner(bankName: String, accountLast4: String, ownerId: String): AccountBalanceEntity? = null
        override suspend fun getAccountLast4sEndingWith(bankName: String, suffix: String): List<String> = emptyList()
        override suspend fun getLatestBalanceOnOrBefore(bankName: String, accountLast4: String, timestamp: LocalDateTime): AccountBalanceEntity? = null
        override fun getLatestBalanceFlow(bankName: String, accountLast4: String): Flow<AccountBalanceEntity?> = flowOf(null)
        override fun getAllLatestBalances(): Flow<List<AccountBalanceEntity>> = flowOf(emptyList())
        override fun getAllBalances(): Flow<List<AccountBalanceEntity>> = flowOf(emptyList())
        override suspend fun deleteAllBalances() = Unit
        override suspend fun deleteSampleBalances() = Unit
        override fun getCurrentMonthLatestBalances(): Flow<List<AccountBalanceEntity>> = flowOf(emptyList())
        override fun getTotalBalance(): Flow<BigDecimal?> = flowOf(BigDecimal.ZERO)
        override fun getBalanceHistory(bankName: String, accountLast4: String, startDate: LocalDateTime, endDate: LocalDateTime): Flow<List<AccountBalanceEntity>> = flowOf(emptyList())
        override fun getAccountCount(): Flow<Int> = flowOf(0)
        override suspend fun deleteOldBalances(beforeDate: LocalDateTime): Int = 0
        override suspend fun updateBalance(balance: AccountBalanceEntity) = Unit
        override suspend fun deleteBalance(balance: AccountBalanceEntity) = Unit
        override suspend fun getBalanceHistoryForAccount(bankName: String, accountLast4: String): List<AccountBalanceEntity> = emptyList()
        override suspend fun deleteBalanceById(id: String) = Unit
        override suspend fun updateBalanceById(id: String, newBalance: BigDecimal) = Unit
        override suspend fun getBalanceCountForAccount(bankName: String, accountLast4: String): Int = 0
        override suspend fun deleteAccount(bankName: String, accountLast4: String): Int = 0
        override suspend fun updateAccountBankName(oldBankName: String, accountLast4: String, newBankName: String): Int = 0
        override suspend fun updateAccountCustomId(bankName: String, accountLast4: String, customId: String?): Int = 0
        override suspend fun getAccountByLast4(accountLast4: String): AccountBalanceEntity? = null
        override suspend fun getEarliestBalance(bankName: String, accountLast4: String): AccountBalanceEntity? = null
        override suspend fun deletePartnerBalances(partnerDeviceId: String, myDeviceId: String): Int = 0
        override suspend fun updateOwnerIdForBlank(newOwnerId: String): Int = 0
        override suspend fun updateOwnerIdForAccount(accountId: String, newOwnerId: String): Int = 0
        override suspend fun updateOwnerIdForOwner(oldOwnerId: String, newOwnerId: String): Int = 0
    }
}
