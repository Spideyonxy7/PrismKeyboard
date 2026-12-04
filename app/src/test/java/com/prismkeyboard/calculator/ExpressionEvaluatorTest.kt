package com.prismkeyboard.calculator

import org.junit.Test
import org.junit.Assert.*

/**
 * Unit tests for the calculator expression evaluator. Pure Kotlin - no Android
 * SDK required - so these run on any JVM.
 */
class ExpressionEvaluatorTest {

    private fun eval(expression: String): ExpressionEvaluator.Result =
        ExpressionEvaluator.evaluate(expression)

    @Test
    fun addition() {
        assertEquals(7.0, eval("3 + 4").value!!, 0.001)
        assertNull(eval("3 + 4").error)
    }

    @Test
    fun subtraction() {
        assertEquals(2.0, eval("10 - 8").value!!, 0.001)
    }

    @Test
    fun multiplication() {
        assertEquals(15.0, eval("3 * 5").value!!, 0.001)
    }

    @Test
    fun division() {
        assertEquals(4.0, eval("20 / 5").value!!, 0.001)
    }

    @Test
    fun decimals() {
        assertEquals(0.3, eval("0.1 + 0.2").value!!, 0.01)
        assertEquals(2.5, eval("1.25 * 2").value!!, 0.001)
    }

    @Test
    fun brackets() {
        assertEquals(20.0, eval("(2 + 3) * 4").value!!, 0.001)
        assertEquals(2.0, eval("10 / (2 + 3)").value!!, 0.001)
        assertEquals(29.0, eval("2 + 3 * (4 + 5)").value!!, 0.001)
    }

    @Test
    fun percent() {
        assertEquals(0.5, eval("50%").value!!, 0.001)
        assertEquals(1.1, eval("1 + 10%").value!!, 0.001)
    }

    @Test
    fun unaryMinus() {
        assertEquals(-5.0, eval("-5").value!!, 0.001)
        assertEquals(7.0, eval("10 + -3").value!!, 0.001)
    }

    @Test
    fun divisionByZeroIsError() {
        assertNotNull(eval("5 / 0").error)
    }

    @Test
    fun garbageIsError() {
        assertNotNull(eval("abc").error)
        assertNotNull(eval("").error)
    }

    @Test
    fun operatorPrecedence() {
        assertEquals(14.0, eval("2 + 3 * 4").value!!, 0.001)
        assertEquals(10.0, eval("2 * 3 + 4").value!!, 0.001)
    }
}
