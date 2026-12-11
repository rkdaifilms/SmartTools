package com.smarttools.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ExpressionEvaluatorTest {
    private fun evaluate(expression: String): Double =
        ExpressionEvaluator(expression).evaluate()

    @Test fun arithmeticPrecedence() {
        assertEquals(14.0, evaluate("2+3*4"), 1e-10)
        assertEquals(20.0, evaluate("(2+3)*4"), 1e-10)
    }

    @Test fun exponentiationIsRightAssociative() {
        assertEquals(512.0, evaluate("2^3^2"), 1e-10)
        assertEquals(-4.0, evaluate("-2^2"), 1e-10)
        assertEquals(0.25, evaluate("2^-2"), 1e-10)
    }

    @Test fun scientificFunctionsUseDegrees() {
        assertEquals(3.0, evaluate("sqrt(9)"), 1e-10)
        assertEquals(0.5, evaluate("sin(30)"), 1e-10)
        assertEquals(0.5, evaluate("cos(60)"), 1e-10)
        assertEquals(1.0, evaluate("tan(45)"), 1e-10)
    }

    @Test fun advancedScientificFunctionsAndConstants() {
        assertEquals(2.0, evaluate("log(100)"), 1e-10)
        assertEquals(1.0, evaluate("ln(e)"), 1e-10)
        assertEquals(Math.PI, evaluate("pi"), 1e-10)
        assertEquals(Math.E, evaluate("e"), 1e-10)
        assertEquals(120.0, evaluate("5!"), 1e-10)
        assertEquals(90.0, evaluate("asin(1)"), 1e-10)
        assertEquals(3.0, evaluate("abs(-3)"), 1e-10)
        assertEquals(1.0, evaluate("exp(0)"), 1e-10)
    }

    @Test fun percentageAndUnicodeOperators() {
        assertEquals(0.5, evaluate("50%"), 1e-10)
        assertEquals(14.0, evaluate("2×7"), 1e-10)
        assertEquals(4.0, evaluate("8÷2"), 1e-10)
    }

    @Test fun rejectsInvalidAndNonFiniteExpressions() {
        assertThrows(IllegalArgumentException::class.java) { evaluate("sqrt(-1)") }
        assertThrows(IllegalArgumentException::class.java) { evaluate("1/0") }
        assertThrows(IllegalArgumentException::class.java) { evaluate("2+") }
    }
}
