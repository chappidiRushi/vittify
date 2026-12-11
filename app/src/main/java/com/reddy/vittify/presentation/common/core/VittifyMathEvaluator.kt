package com.reddy.vittify.presentation.common.core

import androidx.compose.runtime.Immutable
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Pure, immutable state for the math-capable Vittify calculator numpad.
 */
@Immutable
data class VittifyCalculatorState(
    val expression: String = "",
    val result: String = "0"
) {
    val hasOperator: Boolean
        get() = expression.any { it in OPERATORS_OR_PARENS }

    val displayValue: String
        get() = if (hasOperator) result else expression.ifEmpty { "0" }

    fun clear(): VittifyCalculatorState = VittifyCalculatorState(expression = "", result = "0")

    fun backspace(): VittifyCalculatorState {
        if (expression.isEmpty()) return this
        val next = expression.dropLast(1)
        return recompute(next)
    }

    fun applyEquals(): VittifyCalculatorState {
        if (expression.isEmpty()) return this
        val evaluated = VittifyMathEvaluator.evaluateToString(expression, fallback = result)
        return VittifyCalculatorState(
            expression = if (evaluated == "0") "" else evaluated,
            result = evaluated
        )
    }

    fun appendParenthesis(): VittifyCalculatorState {
        val openCount = expression.count { it == '(' }
        val closeCount = expression.count { it == ')' }
        val last = expression.lastOrNull()
        val ch = if (openCount == closeCount || last == null || last in "+-*/%(") '(' else ')'
        return recompute(expression + ch)
    }

    fun appendKey(key: String): VittifyCalculatorState {
        return when (key) {
            "AC" -> clear()
            "⌫" -> backspace()
            "=" -> applyEquals()
            "()" -> appendParenthesis()
            "." -> {
                val currentSegment = expression.takeLastWhile { it !in "+-*/%()" }
                if (currentSegment.contains('.')) return this
                val prefix = if (currentSegment.isEmpty()) "0" else ""
                recompute(expression + prefix + ".")
            }
            in "0".."9" -> recompute(expression + key)
            "+", "-", "*", "/", "%" -> {
                val last = expression.lastOrNull()
                when {
                    expression.isEmpty() && key == "-" -> recompute("-")
                    expression.isEmpty() -> this
                    last != null && last in "+-*/%" -> recompute(expression.dropLast(1) + key)
                    last == '.' || last == '(' -> this
                    else -> recompute(expression + key)
                }
            }
            else -> this
        }
    }

    private fun recompute(nextExpr: String): VittifyCalculatorState {
        if (nextExpr.isEmpty()) return VittifyCalculatorState(expression = "", result = "0")
        val last = nextExpr.last()
        val nextResult = if (last.isDigit() || last == ')' || last == '%') {
            VittifyMathEvaluator.evaluateToString(nextExpr, fallback = result)
        } else {
            result
        }
        return VittifyCalculatorState(expression = nextExpr, result = nextResult)
    }

    companion object {
        private const val OPERATORS_OR_PARENS = "+-*/%()"

        fun fromInitial(initialValue: String): VittifyCalculatorState {
            val cleaned = initialValue.trim()
            return if (cleaned.isEmpty() || cleaned == "0") {
                VittifyCalculatorState()
            } else {
                VittifyCalculatorState(
                    expression = cleaned,
                    result = VittifyMathEvaluator.evaluateToString(cleaned, fallback = cleaned)
                )
            }
        }
    }
}

/**
 * Recursive-descent math expression evaluator matching the legacy NumberPad behavior
 * (`+`, `-`, `*`, `/`, `%`, `()`, unary signs, and safe divide-by-zero handling).
 */
object VittifyMathEvaluator {

    fun evaluateToString(expr: String, fallback: String = "0"): String {
        if (expr.isBlank()) return "0"
        return try {
            val value = eval(expr)
            if (value.isInfinite() || value.isNaN()) return fallback
            val bd = BigDecimal(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
            if (bd.compareTo(BigDecimal.ZERO) == 0) "0" else bd.toPlainString()
        } catch (_: Exception) {
            fallback
        }
    }

    fun eval(str: String): Double {
        return object : Any() {
            var pos = -1
            var ch = 0

            fun nextChar() {
                ch = if (++pos < str.length) str[pos].code else -1
            }

            fun eat(charToEat: Int): Boolean {
                while (ch == ' '.code) nextChar()
                if (ch == charToEat) {
                    nextChar()
                    return true
                }
                return false
            }

            fun parse(): Double {
                nextChar()
                val x = parseExpression()
                return x
            }

            fun parseExpression(): Double {
                var x = parseTerm()
                while (true) {
                    if (eat('+'.code)) x += parseTerm()
                    else if (eat('-'.code)) x -= parseTerm()
                    else return x
                }
            }

            fun parseTerm(): Double {
                var x = parseFactor()
                while (true) {
                    if (eat('*'.code)) x *= parseFactor()
                    else if (eat('/'.code)) {
                        val divisor = parseFactor()
                        if (divisor == 0.0) return 0.0
                        x /= divisor
                    } else if (eat('%'.code)) {
                        val divisor = parseFactor()
                        if (divisor == 0.0) return 0.0
                        x %= divisor
                    } else return x
                }
            }

            fun parseFactor(): Double {
                if (eat('+'.code)) return parseFactor()
                if (eat('-'.code)) return -parseFactor()

                val x: Double
                val startPos = pos
                if (eat('('.code)) {
                    x = parseExpression()
                    eat(')'.code)
                } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                    while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                    val subString = str.substring(startPos, pos)
                    x = subString.toDoubleOrNull() ?: 0.0
                } else {
                    x = 0.0
                }
                return x
            }
        }.parse()
    }
}
