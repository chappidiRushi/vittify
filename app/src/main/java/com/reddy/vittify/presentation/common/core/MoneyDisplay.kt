package com.reddy.vittify.presentation.common.core

import androidx.compose.runtime.Immutable
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.utils.CurrencyFormatter
import java.math.BigDecimal

/**
 * Immutable UI representation of a monetary value.
 * Separates currency symbol, major digits, fractional digits, directional indicator,
 * semantic tone, and TalkBack label so money rendering has a single source of truth.
 */
@Immutable
data class MoneyDisplay(
    val symbol: String,
    val major: String,
    val minor: String,
    val directionGlyph: String,
    val tone: FinancialTone,
    val currencyCode: String,
    val isNegative: Boolean,
    val formattedFull: String,
    val accessibilityLabel: String
)

/**
 * Deterministic monetary display formatter used by all financial ViewModels and UI components.
 */
object MoneyFormatter {

    fun format(
        amount: BigDecimal,
        currencyCode: String = "INR",
        tone: FinancialTone = FinancialTone.NEUTRAL,
        showDirection: Boolean = false,
        includeZeroDecimals: Boolean = false,
        explicitSign: String? = null
    ): MoneyDisplay {
        val isNegative = amount < BigDecimal.ZERO
        val absAmount = amount.abs()
        val symbol = CurrencyFormatter.getCurrencySymbol(currencyCode)
        val rawFormatted = CurrencyFormatter.formatAmount(absAmount, currencyCode)

        val dotIndex = rawFormatted.lastIndexOf('.')
        val major = if (dotIndex >= 0) rawFormatted.substring(0, dotIndex) else rawFormatted
        val rawMinor = if (dotIndex >= 0) rawFormatted.substring(dotIndex) else ""
        val minor = if (!includeZeroDecimals && (rawMinor == ".00" || rawMinor == ".0")) {
            ""
        } else {
            rawMinor
        }

        val directionGlyph = when {
            explicitSign == "-" -> "↓"
            explicitSign == "+" -> "↑"
            !showDirection -> ""
            else -> when (tone) {
                FinancialTone.INCOME -> "↑"
                FinancialTone.EXPENSE, FinancialTone.CREDIT -> "↓"
                FinancialTone.TRANSFER -> "⇄"
                FinancialTone.INVESTMENT -> "↗"
                FinancialTone.NEUTRAL -> if (isNegative) "-" else ""
            }
        }

        val amountBody = "$symbol$major$minor"
        val formattedFull = buildString {
            if (directionGlyph.isNotEmpty()) {
                append(directionGlyph)
                if (directionGlyph != "-") append(' ')
            } else if (isNegative) {
                append('-')
            }
            append(amountBody)
        }

        val toneLabel = when (tone) {
            FinancialTone.INCOME -> "Income"
            FinancialTone.EXPENSE -> "Expense"
            FinancialTone.TRANSFER -> "Transfer"
            FinancialTone.INVESTMENT -> "Investment"
            FinancialTone.CREDIT -> "Credit"
            FinancialTone.NEUTRAL -> if (isNegative) "Negative" else ""
        }

        val accessibilityLabel = buildString {
            if (toneLabel.isNotEmpty()) {
                append(toneLabel)
                append(' ')
            }
            append(amountBody)
        }

        return MoneyDisplay(
            symbol = symbol,
            major = major,
            minor = minor,
            directionGlyph = directionGlyph,
            tone = tone,
            currencyCode = currencyCode,
            isNegative = isNegative,
            formattedFull = formattedFull,
            accessibilityLabel = accessibilityLabel
        )
    }

    fun forTransaction(
        amount: BigDecimal,
        currencyCode: String,
        transactionType: TransactionType,
        explicitSign: String? = null,
        includeZeroDecimals: Boolean = false
    ): MoneyDisplay {
        val tone = when (explicitSign) {
            "-" -> FinancialTone.EXPENSE
            "+" -> FinancialTone.INCOME
            else -> FinancialTone.fromTransactionType(transactionType)
        }
        return format(
            amount = amount,
            currencyCode = currencyCode,
            tone = tone,
            showDirection = true,
            includeZeroDecimals = includeZeroDecimals,
            explicitSign = explicitSign
        )
    }
}
