package com.reddy.vittify.presentation.common.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VittifyMathEvaluatorTest {

    @Test
    fun `evaluates arithmetic precedence and parentheses`() {
        assertEquals("200", VittifyMathEvaluator.evaluateToString("100+50*2"))
        assertEquals("250", VittifyMathEvaluator.evaluateToString("(500+250)/3"))
        assertEquals("1.5", VittifyMathEvaluator.evaluateToString("3/2"))
    }

    @Test
    fun `handles modulo and safe division by zero`() {
        assertEquals("2", VittifyMathEvaluator.evaluateToString("17%5"))
        assertEquals("0", VittifyMathEvaluator.evaluateToString("100/0"))
        assertEquals("0", VittifyMathEvaluator.evaluateToString("100%0"))
    }

    @Test
    fun `calculator state updates live result and handles equals AC and backspace`() {
        var state = VittifyCalculatorState()
        for (k in listOf("1", "0", "0", "+", "5", "0", "*", "2")) {
            state = state.appendKey(k)
        }
        assertTrue(state.hasOperator)
        assertEquals("100+50*2", state.expression)
        assertEquals("200", state.result)

        state = state.appendKey("=")
        assertFalse(state.hasOperator)
        assertEquals("200", state.displayValue)

        state = state.appendKey("⌫")
        assertEquals("20", state.displayValue)

        state = state.appendKey("AC")
        assertEquals("0", state.displayValue)
    }

    @Test
    fun `prevents duplicate decimals and handles parentheses toggle`() {
        var state = VittifyCalculatorState()
        for (k in listOf("()", "1", "2", ".", "5", ".", "0", "+", "7", ".", "5", "()", "/", "2")) {
            state = state.appendKey(k)
        }
        assertEquals("(12.50+7.5)/2", state.expression)
        assertEquals("10", state.result)
    }
}
