package com.reddy.vittify.presentation.common.core

import com.reddy.vittify.data.database.entity.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class MoneyFormatterTest {

    @Test
    fun `formats INR expense with direction glyph and drops zero decimals by default`() {
        val display = MoneyFormatter.forTransaction(
            amount = BigDecimal("2450.00"),
            currencyCode = "INR",
            transactionType = TransactionType.EXPENSE
        )

        assertEquals("₹", display.symbol)
        assertEquals("2,450", display.major)
        assertEquals("", display.minor)
        assertEquals("↓", display.directionGlyph)
        assertEquals(FinancialTone.EXPENSE, display.tone)
        assertEquals("↓ ₹2,450", display.formattedFull)
        assertTrue(display.accessibilityLabel.contains("Expense"))
        assertTrue(display.accessibilityLabel.contains("₹2,450"))
    }

    @Test
    fun `preserves non-zero decimals and splits major and minor cleanly`() {
        val display = MoneyFormatter.format(
            amount = BigDecimal("48250.75"),
            currencyCode = "INR",
            tone = FinancialTone.NEUTRAL,
            showDirection = false,
            includeZeroDecimals = false
        )

        assertEquals("₹", display.symbol)
        assertEquals("48,250", display.major)
        assertEquals(".75", display.minor)
        assertEquals("", display.directionGlyph)
        assertEquals("₹48,250.75", display.formattedFull)
        assertFalse(display.isNegative)
    }

    @Test
    fun `includes zero decimals when includeZeroDecimals is true`() {
        val display = MoneyFormatter.format(
            amount = BigDecimal("1200.00"),
            currencyCode = "USD",
            tone = FinancialTone.INCOME,
            showDirection = true,
            includeZeroDecimals = true
        )

        assertEquals("$", display.symbol)
        assertEquals("1,200", display.major)
        assertEquals(".00", display.minor)
        assertEquals("↑", display.directionGlyph)
        assertEquals("↑ $1,200.00", display.formattedFull)
    }

    @Test
    fun `explicit transfer context overrides direction tone`() {
        val outgoing = MoneyFormatter.forTransaction(
            amount = BigDecimal("500.00"),
            currencyCode = "USD",
            transactionType = TransactionType.TRANSFER,
            explicitSign = "-"
        )
        assertEquals(FinancialTone.EXPENSE, outgoing.tone)
        assertEquals("↓", outgoing.directionGlyph)

        val incoming = MoneyFormatter.forTransaction(
            amount = BigDecimal("500.00"),
            currencyCode = "USD",
            transactionType = TransactionType.TRANSFER,
            explicitSign = "+"
        )
        assertEquals(FinancialTone.INCOME, incoming.tone)
        assertEquals("↑", incoming.directionGlyph)
    }
}
