package com.reddy.vittify.domain.model

import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

class BalanceCalculatorTest {

    @Test
    fun testResolveTransferDirection_Destination() {
        val direction = BalanceCalculator.resolveTransferDirection(
            accountLast4 = "1234",
            fromAccount = "5678",
            toAccount = "1234"
        )
        assertEquals(BalanceCalculator.TransferDirection.DESTINATION, direction)
    }

    @Test
    fun testResolveTransferDirection_Source() {
        val direction = BalanceCalculator.resolveTransferDirection(
            accountLast4 = "1234",
            fromAccount = "1234",
            toAccount = "5678"
        )
        assertEquals(BalanceCalculator.TransferDirection.SOURCE, direction)
    }

    @Test
    fun testResolveTransferDirection_None() {
        val direction = BalanceCalculator.resolveTransferDirection(
            accountLast4 = "1234",
            fromAccount = "5678",
            toAccount = "9999"
        )
        assertEquals(BalanceCalculator.TransferDirection.NONE, direction)
    }

    @Test
    fun testBalanceEffect_RegularAccount_Income() {
        val effect = BalanceCalculator.balanceEffect(
            amount = BigDecimal("100"),
            transactionType = TransactionType.INCOME,
            isCreditCard = false,
            direction = BalanceCalculator.TransferDirection.NONE
        )
        assertEquals(BigDecimal("100"), effect)
    }

    @Test
    fun testBalanceEffect_RegularAccount_Expense() {
        val effect = BalanceCalculator.balanceEffect(
            amount = BigDecimal("100"),
            transactionType = TransactionType.EXPENSE,
            isCreditCard = false,
            direction = BalanceCalculator.TransferDirection.NONE
        )
        assertEquals(BigDecimal("-100"), effect)
    }

    @Test
    fun testBalanceEffect_CreditCard_Income() {
        // Income/Payment reduces the outstanding debt on a credit card
        val effect = BalanceCalculator.balanceEffect(
            amount = BigDecimal("100"),
            transactionType = TransactionType.INCOME,
            isCreditCard = true,
            direction = BalanceCalculator.TransferDirection.NONE
        )
        assertEquals(BigDecimal("-100"), effect)
    }

    @Test
    fun testBalanceEffect_CreditCard_Expense() {
        // Expense increases the outstanding debt on a credit card
        val effect = BalanceCalculator.balanceEffect(
            amount = BigDecimal("100"),
            transactionType = TransactionType.EXPENSE,
            isCreditCard = true,
            direction = BalanceCalculator.TransferDirection.NONE
        )
        assertEquals(BigDecimal("100"), effect)
    }

    @Test
    fun testBalanceEffect_RegularAccount_TransferDestination() {
        val effect = BalanceCalculator.balanceEffect(
            amount = BigDecimal("100"),
            transactionType = TransactionType.TRANSFER,
            isCreditCard = false,
            direction = BalanceCalculator.TransferDirection.DESTINATION
        )
        assertEquals(BigDecimal("100"), effect)
    }

    @Test
    fun testBalanceEffect_CreditCard_Credit_IncreasesDebt() {
        val effect = BalanceCalculator.balanceEffect(
            amount = BigDecimal("250"),
            transactionType = TransactionType.CREDIT,
            isCreditCard = true,
            direction = BalanceCalculator.TransferDirection.NONE
        )
        assertEquals(BigDecimal("250"), effect)
    }

    @Test
    fun testBalanceEffect_RegularAccount_Credit_IncreasesBalance() {
        val effect = BalanceCalculator.balanceEffect(
            amount = BigDecimal("250"),
            transactionType = TransactionType.CREDIT,
            isCreditCard = false,
            direction = BalanceCalculator.TransferDirection.NONE
        )
        assertEquals(BigDecimal("250"), effect)
    }

    @Test
    fun testComputeAccountAudit_CreditSemantics_RegularVsCreditCard() {
        val now = LocalDateTime.now()
        val regularAcc = com.reddy.vittify.data.database.entity.AccountBalanceEntity(
            id = "acc_reg",
            bankName = "HDFC",
            accountLast4 = "7762",
            balance = BigDecimal("1000"),
            isCreditCard = false
        )
        val ccAcc = com.reddy.vittify.data.database.entity.AccountBalanceEntity(
            id = "acc_cc",
            bankName = "Chase",
            accountLast4 = "7643",
            balance = BigDecimal("1000"),
            isCreditCard = true
        )
        val regularTx = TransactionEntity(
            id = 1,
            amount = BigDecimal("1000"),
            merchantName = "CreditInflow",
            category = "Credit Bill",
            transactionType = TransactionType.CREDIT,
            dateTime = now,
            accountId = "acc_reg"
        )
        val ccTx = regularTx.copy(id = 2, accountId = "acc_cc")

        val regularAudit = BalanceCalculator.computeAccountAudit(regularAcc, listOf(regularTx))
        assertEquals(BigDecimal("1000"), regularAudit.totalIncome)
        assertEquals(BigDecimal.ZERO, regularAudit.totalExpenses)
        assertTrue(regularAudit.isHealthy)

        val ccAudit = BalanceCalculator.computeAccountAudit(ccAcc, listOf(ccTx))
        assertEquals(BigDecimal.ZERO, ccAudit.totalIncome)
        assertEquals(BigDecimal("1000"), ccAudit.totalExpenses)
        assertTrue(ccAudit.isHealthy)
    }

    @Test
    fun testBalanceEffect_CreditCard_TransferDestination() {
        // Transferring money TO a credit card (e.g., paying it off) decreases the debt
        val effect = BalanceCalculator.balanceEffect(
            amount = BigDecimal("100"),
            transactionType = TransactionType.TRANSFER,
            isCreditCard = true,
            direction = BalanceCalculator.TransferDirection.DESTINATION
        )
        assertEquals(BigDecimal("-100"), effect)
    }

    @Test
    fun testApply_CreditLimitNotExceeded() {
        val currentBalance = BigDecimal("500") // Owe 500
        val amount = BigDecimal("100") // Spend 100
        
        val newBalance = BalanceCalculator.apply(
            currentBalance = currentBalance,
            amount = amount,
            transactionType = TransactionType.EXPENSE,
            isCreditCard = true,
            direction = BalanceCalculator.TransferDirection.NONE
        )
        assertEquals(BigDecimal("600"), newBalance)
    }

    @Test
    fun testCalculateAuditBalances_EmptyTransactions() {
        val result = BalanceCalculator.calculateAuditBalances(
            transactions = emptyList(),
            accountLast4 = "1234",
            isCreditCard = false,
            currentBalance = BigDecimal("1500")
        )
        assertEquals(BigDecimal.ZERO, result.initialBalance)
        assertEquals(BigDecimal.ZERO, result.expectedBalance)
    }

    @Test
    fun testCalculateAuditBalances_WithInitialBalanceTransaction() {
        val now = LocalDateTime.now()
        val initTx = TransactionEntity(
            id = 1,
            amount = BigDecimal("1500"),
            merchantName = "Initial Balance",
            category = "Initial Balance",
            transactionType = TransactionType.INITIAL_BALANCE,
            dateTime = now.minusDays(5),
            fromAccount = "1234"
        )
        val result = BalanceCalculator.calculateAuditBalances(
            transactions = listOf(initTx),
            accountLast4 = "1234",
            isCreditCard = false,
            currentBalance = BigDecimal("1500")
        )
        assertEquals(BigDecimal("1500"), result.initialBalance)
        assertEquals(BigDecimal("1500"), result.expectedBalance)
    }

    @Test
    fun testCalculateAuditBalances_RegularAccount_WithoutAnchor() {
        val now = LocalDateTime.now()
        val txs = listOf(
            TransactionEntity(
                id = 1,
                amount = BigDecimal("2600"),
                merchantName = "Transfer In",
                category = "Transfer",
                transactionType = TransactionType.TRANSFER,
                dateTime = now.minusDays(5),
                toAccount = "4362"
            ),
            TransactionEntity(
                id = 2,
                amount = BigDecimal("9926.3"),
                merchantName = "Store",
                category = "Shopping",
                transactionType = TransactionType.EXPENSE,
                dateTime = now.minusDays(3),
                fromAccount = "4362"
            ),
            TransactionEntity(
                id = 3,
                amount = BigDecimal("10000"),
                merchantName = "Transfer In 2",
                category = "Transfer",
                transactionType = TransactionType.TRANSFER,
                dateTime = now.minusDays(1),
                toAccount = "4362"
            )
        )
        val result = BalanceCalculator.calculateAuditBalances(
            transactions = txs,
            accountLast4 = "4362",
            isCreditCard = false,
            currentBalance = BigDecimal.ZERO
        )
        // initialBalance should be ZERO, NOT negative!
        assertEquals(BigDecimal.ZERO, result.initialBalance)
        // expectedBalance = 0 + 2600 - 9926.3 + 10000 = 2673.7
        assertEquals(BigDecimal("2673.7"), result.expectedBalance)
    }

    @Test
    fun testCalculateAuditBalances_InitialBalanceAndMissingFlag() {
        val now = LocalDateTime.now()
        val account = com.reddy.vittify.data.database.entity.AccountBalanceEntity(
            id = "acc_1",
            bankName = "HDFC",
            accountLast4 = "1234",
            balance = BigDecimal("3000")
        )
        val txs = listOf(
            TransactionEntity(
                id = 1,
                amount = BigDecimal("5000"),
                merchantName = "Initial Balance",
                category = "Initial Balance",
                transactionType = TransactionType.INITIAL_BALANCE,
                dateTime = now.minusDays(5),
                accountId = "acc_1",
                fromAccount = "1234"
            ),
            TransactionEntity(
                id = 2,
                amount = BigDecimal("1000"),
                merchantName = "Dinner",
                category = "Food",
                transactionType = TransactionType.EXPENSE,
                dateTime = now.minusDays(3),
                accountId = "acc_1",
                fromAccount = "1234",
                balanceAfter = BigDecimal("4000")
            ),
            TransactionEntity(
                id = 3,
                amount = BigDecimal("500"),
                merchantName = "Coffee",
                category = "Food",
                transactionType = TransactionType.EXPENSE,
                dateTime = now.minusDays(1),
                accountId = "acc_1",
                fromAccount = "1234",
                // Bank says 3000, but 4000 - 500 = 3500 -> ₹500 missing before tx3!
                balanceAfter = BigDecimal("3000")
            )
        )
        val audit = BalanceCalculator.computeAccountAudit(account, txs)
        assertEquals(BigDecimal("5000"), audit.initialBalance)
        // Expected strictly from Initial Balance: 5000 - 1000 - 500 = 3500 (NOT snapped to 3000)
        assertEquals(BigDecimal("3500"), audit.expectedBalance)
        assertEquals(1, audit.flaggedMissingCount)
        assertEquals(false, audit.isHealthy)

        val ledger = BalanceCalculator.buildLedgerRows(account, audit.chronologicalTransactions)
        assertEquals(false, ledger[0].hasMissingTransactionsBefore)
        assertEquals(false, ledger[1].hasMissingTransactionsBefore)
        assertEquals(true, ledger[2].hasMissingTransactionsBefore)
        assertEquals(BigDecimal("3000"), ledger[2].balanceAfterSnapshot)
    }

    @Test
    fun testCalculateAuditBalances_CreditCard() {
        val now = LocalDateTime.now()
        val txs = listOf(
            TransactionEntity(
                id = 1,
                amount = BigDecimal("500"),
                merchantName = "Shopping",
                category = "Shopping",
                transactionType = TransactionType.EXPENSE,
                dateTime = now.minusDays(2),
                fromAccount = "0005"
            ),
            TransactionEntity(
                id = 2,
                amount = BigDecimal("200"),
                merchantName = "Bill Payment",
                category = "Payment",
                transactionType = TransactionType.INCOME,
                dateTime = now.minusDays(1),
                toAccount = "0005"
            )
        )
        val result = BalanceCalculator.calculateAuditBalances(
            transactions = txs,
            accountLast4 = "0005",
            isCreditCard = true,
            currentBalance = BigDecimal("300")
        )
        assertEquals(BigDecimal.ZERO, result.initialBalance)
        // Credit card debt: +500 (expense) - 200 (payment) = 300
        assertEquals(BigDecimal("300"), result.expectedBalance)
    }

    @Test
    fun testResolveTransferDirection_WithAccountContext() {
        val transferTx = TransactionEntity(
            id = 10,
            amount = BigDecimal("10.00"),
            targetAmount = BigDecimal("952.34"),
            merchantName = "US ACCOUNT → Primary",
            category = "Self Transfer",
            transactionType = TransactionType.TRANSFER,
            dateTime = LocalDateTime.now(),
            accountId = "acc_us",
            fromAccountId = "acc_us",
            toAccountId = "acc_primary",
            fromAccount = "US ACCOUNT",
            toAccount = "Primary",
            currency = "USD"
        )

        // For US ACCOUNT: direction must be SOURCE
        val sourceDir = BalanceCalculator.resolveTransferDirection(
            accountId = "acc_us",
            bankName = "US ACCOUNT",
            accountLast4 = "",
            accountName = "US ACCOUNT",
            transaction = transferTx
        )
        assertEquals(BalanceCalculator.TransferDirection.SOURCE, sourceDir)
        assertEquals(BigDecimal("10.00"), BalanceCalculator.getEffectiveAmount(transferTx, sourceDir))

        // For Primary: direction must be DESTINATION
        val destDir = BalanceCalculator.resolveTransferDirection(
            accountId = "acc_primary",
            bankName = "Primary",
            accountLast4 = "",
            accountName = "Primary",
            transaction = transferTx
        )
        assertEquals(BalanceCalculator.TransferDirection.DESTINATION, destDir)
        assertEquals(BigDecimal("952.34"), BalanceCalculator.getEffectiveAmount(transferTx, destDir))

        // Audit calculation for Primary (DESTINATION) with empty last-4
        val resultPrimary = BalanceCalculator.calculateAuditBalances(
            transactions = listOf(transferTx),
            accountLast4 = "",
            isCreditCard = false,
            currentBalance = BigDecimal("952.34"),
            accountId = "acc_primary",
            bankName = "Primary",
            accountName = "Primary"
        )
        assertEquals(BigDecimal.ZERO, resultPrimary.initialBalance)
        assertEquals(BigDecimal("952.34"), resultPrimary.expectedBalance)

        // Audit calculation for US ACCOUNT (SOURCE) with empty last-4
        val resultUS = BalanceCalculator.calculateAuditBalances(
            transactions = listOf(transferTx),
            accountLast4 = "",
            isCreditCard = false,
            currentBalance = BigDecimal("-10.00"),
            accountId = "acc_us",
            bankName = "US ACCOUNT",
            accountName = "US ACCOUNT"
        )
        assertEquals(BigDecimal.ZERO, resultUS.initialBalance)
        assertEquals(BigDecimal("-10.00"), resultUS.expectedBalance)
    }

    @Test
    fun testComputeAccountAudit_UnifiedCalculations() {
        val now = LocalDateTime.now()
        val account = com.reddy.vittify.data.database.entity.AccountBalanceEntity(
            id = "acc_primary",
            bankName = "Primary",
            accountLast4 = "1234",
            balance = BigDecimal("1500.00")
        )

        val tx1 = TransactionEntity(
            id = 1,
            amount = BigDecimal("2000.00"),
            merchantName = "Salary",
            category = "Income",
            transactionType = TransactionType.INCOME,
            dateTime = now.minusDays(2),
            accountId = "acc_primary"
        )

        val tx2 = TransactionEntity(
            id = 2,
            amount = BigDecimal("500.00"),
            merchantName = "Groceries",
            category = "Food",
            transactionType = TransactionType.EXPENSE,
            dateTime = now.minusDays(1),
            accountId = "acc_primary"
        )

        val audit = BalanceCalculator.computeAccountAudit(account, listOf(tx1, tx2))
        assertEquals(BigDecimal("2000.00"), audit.totalIncome)
        assertEquals(BigDecimal("500.00"), audit.totalExpenses)
        assertEquals(BigDecimal("1500.00"), audit.expectedBalance)
        assertEquals(0, BigDecimal.ZERO.compareTo(audit.discrepancy))
        assertTrue(audit.isHealthy)
    }

    @Test
    fun testFindDuplicateTransactions_FiltersDismissed() {
        val now = LocalDateTime.now()
        val tx1 = TransactionEntity(
            id = 1,
            amount = BigDecimal("100.00"),
            merchantName = "Uber",
            category = "Transport",
            transactionType = TransactionType.EXPENSE,
            dateTime = now
        )
        val tx2 = TransactionEntity(
            id = 2,
            amount = BigDecimal("100.00"),
            merchantName = "Uber",
            category = "Transport",
            transactionType = TransactionType.EXPENSE,
            dateTime = now.plusMinutes(2),
            isDuplicateDismissed = true // marked intentional
        )
        val tx3 = TransactionEntity(
            id = 3,
            amount = BigDecimal("100.00"),
            merchantName = "Uber",
            category = "Transport",
            transactionType = TransactionType.EXPENSE,
            dateTime = now.plusMinutes(3)
        )

        // tx2 is dismissed. Only tx1 and tx3 should form the duplicate group!
        val groups = BalanceCalculator.findDuplicateTransactions(listOf(tx1, tx2, tx3))
        assertEquals(1, groups.size)
        assertEquals(2, groups[0].transactions.size)
        assertTrue(groups[0].transactions.none { it.id == 2L })

        // When all are dismissed
        val tx1Dismissed = tx1.copy(isDuplicateDismissed = true)
        val tx3Dismissed = tx3.copy(isDuplicateDismissed = true)
        val emptyGroups = BalanceCalculator.findDuplicateTransactions(listOf(tx1Dismissed, tx2, tx3Dismissed))
        assertTrue(emptyGroups.isEmpty())
    }

    @Test
    fun testCalculatePortfolioStartDate_NullTransactionDate_ReturnsDefault180DaysAgo() {
        val today = LocalDate.of(2026, 9, 6)
        val startDate = BalanceCalculator.calculatePortfolioStartDate(
            firstTransactionDate = null,
            endDate = today,
            maxDays = 180
        )
        assertEquals(today.minusDays(180), startDate)
    }

    @Test
    fun testCalculatePortfolioStartDate_FirstTransactionWithin180Days_ReturnsFirstTransactionDate() {
        val today = LocalDate.of(2026, 9, 6)
        val firstTxDate = LocalDate.of(2026, 8, 10) // 27 days ago
        val startDate = BalanceCalculator.calculatePortfolioStartDate(
            firstTransactionDate = firstTxDate,
            endDate = today,
            maxDays = 180
        )
        assertEquals(firstTxDate, startDate)
    }

    @Test
    fun testCalculatePortfolioStartDate_FirstTransactionOlderThan180Days_Returns180DaysAgo() {
        val today = LocalDate.of(2026, 9, 6)
        val firstTxDate = LocalDate.of(2024, 1, 1) // > 900 days ago
        val startDate = BalanceCalculator.calculatePortfolioStartDate(
            firstTransactionDate = firstTxDate,
            endDate = today,
            maxDays = 180
        )
        assertEquals(today.minusDays(180), startDate)
    }

    @Test
    fun testCalculatePortfolioStartDate_FirstTransactionExactly180DaysAgo_Returns180DaysAgo() {
        val today = LocalDate.of(2026, 9, 6)
        val firstTxDate = today.minusDays(180)
        val startDate = BalanceCalculator.calculatePortfolioStartDate(
            firstTransactionDate = firstTxDate,
            endDate = today,
            maxDays = 180
        )
        assertEquals(firstTxDate, startDate)
    }

    @Test
    fun testCalculatePortfolioStartDate_FirstTransactionToday_ReturnsToday() {
        val today = LocalDate.of(2026, 9, 6)
        val startDate = BalanceCalculator.calculatePortfolioStartDate(
            firstTransactionDate = today,
            endDate = today,
            maxDays = 180
        )
        assertEquals(today, startDate)
    }

    @Test
    fun testCalculatePortfolioStartDate_FirstTransactionInFuture_ClampedToToday() {
        val today = LocalDate.of(2026, 9, 6)
        val futureTxDate = today.plusDays(10)
        val startDate = BalanceCalculator.calculatePortfolioStartDate(
            firstTransactionDate = futureTxDate,
            endDate = today,
            maxDays = 180
        )
        assertEquals(today, startDate)
    }
}
