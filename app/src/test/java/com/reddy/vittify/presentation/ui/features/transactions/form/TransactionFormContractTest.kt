package com.reddy.vittify.presentation.ui.features.transactions.form

import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.TransactionItemEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.presentation.ui.features.add.TransactionUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDateTime

class TransactionFormContractTest {

    private val accountA = AccountBalanceEntity(
        id = "acc-1",
        bankName = "HDFC",
        accountLast4 = "1234",
        balance = BigDecimal("10000"),
        timestamp = LocalDateTime.of(2026, 1, 1, 10, 0)
    )

    private val accountB = AccountBalanceEntity(
        id = "acc-2",
        bankName = "ICICI",
        accountLast4 = "5678",
        balance = BigDecimal("5000"),
        timestamp = LocalDateTime.of(2026, 1, 1, 10, 0)
    )

    @Test
    fun `resolveTransactionFormRules adapts fields per type`() {
        val expense = resolveTransactionFormRules(TransactionType.EXPENSE)
        assertFalse(expense.isTransfer)
        assertTrue(expense.requiresCategory)
        assertTrue(expense.supportsReceiptScan)
        assertTrue(expense.supportsPeopleDebt)
        assertTrue(expense.supportsSplitItems)
        assertTrue(expense.supportsSubscriptionLink)
        assertEquals(R.string.txn_merchant_expense_label, expense.merchantLabelRes)

        val income = resolveTransactionFormRules(TransactionType.INCOME)
        assertFalse(income.isTransfer)
        assertTrue(income.requiresCategory)
        assertFalse(income.supportsReceiptScan)
        assertTrue(income.supportsPeopleDebt)
        assertFalse(income.supportsSplitItems)
        assertFalse(income.supportsSubscriptionLink)
        assertEquals(R.string.txn_merchant_income_label, income.merchantLabelRes)
        assertEquals(R.string.txn_account_income_label, income.accountLabelRes)

        val transfer = resolveTransactionFormRules(TransactionType.TRANSFER)
        assertTrue(transfer.isTransfer)
        assertFalse(transfer.requiresCategory)
        assertFalse(transfer.supportsReceiptScan)
        assertFalse(transfer.supportsPeopleDebt)
        assertFalse(transfer.supportsSplitItems)
        assertFalse(transfer.supportsSubscriptionLink)
        assertEquals(R.string.txn_merchant_transfer_label, transfer.merchantLabelRes)

        val credit = resolveTransactionFormRules(TransactionType.CREDIT)
        assertTrue(credit.requiresCategory)
        assertTrue(credit.supportsPeopleDebt)
        assertTrue(credit.supportsSubscriptionLink)
        assertEquals(R.string.txn_merchant_credit_label, credit.merchantLabelRes)

        val investment = resolveTransactionFormRules(TransactionType.INVESTMENT)
        assertTrue(investment.requiresCategory)
        assertFalse(investment.supportsPeopleDebt)
        assertFalse(investment.supportsSplitItems)
        assertFalse(investment.supportsSubscriptionLink)
        assertEquals(R.string.txn_merchant_investment_label, investment.merchantLabelRes)
    }

    @Test
    fun `TransactionUiState isValid requires account when accounts exist for non-transfer`() {
        val missingAccount = TransactionUiState(
            amount = "250",
            transactionType = TransactionType.EXPENSE,
            merchant = "Coffee Shop",
            category = "Food",
            hasAvailableAccounts = true,
            selectedAccount = null
        )
        assertFalse(missingAccount.isValid)

        val withAccount = missingAccount.copy(selectedAccount = accountA)
        assertTrue(withAccount.isValid)

        val noAccountsInApp = missingAccount.copy(hasAvailableAccounts = false, selectedAccount = null)
        assertTrue(noAccountsInApp.isValid)
    }

    @Test
    fun `TransactionUiState isValid enforces distinct source and target for transfer without category`() {
        val missingTarget = TransactionUiState(
            amount = "1000",
            transactionType = TransactionType.TRANSFER,
            merchant = "HDFC → ICICI",
            category = "",
            hasAvailableAccounts = true,
            selectedAccount = accountA,
            targetAccount = null
        )
        assertFalse(missingTarget.isValid)

        val sameAccount = missingTarget.copy(targetAccount = accountA)
        assertFalse(sameAccount.isValid)

        val validTransfer = missingTarget.copy(targetAccount = accountB)
        assertTrue(validTransfer.isValid)
    }

    @Test
    fun `TransactionUiState isValid checks split items amounts and categories`() {
        val badSplit = TransactionUiState(
            amount = "500",
            transactionType = TransactionType.EXPENSE,
            merchant = "Supermarket",
            category = "Shopping",
            hasAvailableAccounts = true,
            selectedAccount = accountA,
            items = listOf(
                TransactionItemEntity(transactionId = 0, name = "Milk", amount = BigDecimal("100"), category = "Groceries"),
                TransactionItemEntity(transactionId = 0, name = "Bread", amount = BigDecimal.ZERO, category = "Groceries")
            )
        )
        assertFalse(badSplit.isValid)

        val goodSplit = badSplit.copy(
            items = listOf(
                TransactionItemEntity(transactionId = 0, name = "Milk", amount = BigDecimal("100"), category = "Groceries"),
                TransactionItemEntity(transactionId = 0, name = "Bread", amount = BigDecimal("400"), category = "Groceries")
            )
        )
        assertTrue(goodSplit.isValid)
    }
}
