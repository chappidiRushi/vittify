package com.reddy.vittify.presentation.common.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.math.BigDecimal

/**
 * Sanitizes raw user input for a decimal amount field while preserving
 * intermediate editing states such as `"."`, `"0."`, and `"10.50"`.
 */
fun sanitizeDecimalInput(input: String, fallback: String): String {
    val normalized = input.replace(',', '.')
    val filtered = normalized.filter { it.isDigit() || it == '.' }
    return if (filtered.count { it == '.' } <= 1) filtered else fallback
}

fun BigDecimal.toEditableAmountString(): String =
    if (compareTo(BigDecimal.ZERO) == 0) "" else stripTrailingZeros().toPlainString()

/**
 * Remembers a local editable string synchronized with [amount] so typing
 * decimals or trailing zeros (e.g. `"10.50"`, `"0.50"`) is never stripped mid-edit.
 */
@Composable
fun rememberDecimalInputState(
    amount: BigDecimal,
    key: Any?
): Pair<String, (String) -> BigDecimal> {
    var text by remember(key) { mutableStateOf(amount.toEditableAmountString()) }

    LaunchedEffect(amount) {
        val localNumeric = text.toBigDecimalOrNull()
        val amountIsZero = amount.compareTo(BigDecimal.ZERO) == 0
        val matchesExternal = when {
            amountIsZero -> text.isEmpty() || text == "." || localNumeric?.compareTo(BigDecimal.ZERO) == 0
            else -> localNumeric != null && localNumeric.compareTo(amount) == 0
        }
        if (!matchesExternal) {
            text = amount.toEditableAmountString()
        }
    }

    val onValueChange: (String) -> BigDecimal = { raw ->
        val nextText = sanitizeDecimalInput(raw, text)
        text = nextText
        nextText.toBigDecimalOrNull() ?: BigDecimal.ZERO
    }

    return text to onValueChange
}
