package com.smarttools.calendar

import kotlin.math.*

/** Small offline expression evaluator. Supports +, -, ×, ÷, parentheses,
 * unary signs, postfix percent, sqrt(...), sin(...), cos(...), tan(...).
 * Trigonometric input is in degrees.
 */
internal class ExpressionEvaluator(private val expressionText: String) {
    private var index = 0

    fun evaluate(): Double {
        val value = expression()
        skipSpaces()
        require(index == expressionText.length) { "Unexpected input" }
        require(value.isFinite()) { "Result is not finite" }
        return value
    }

    private fun expression(): Double {
        var value = term()
        while (true) {
            skipSpaces()
            value = when {
                take('+') -> value + term()
                take('-') -> value - term()
                else -> return value
            }
        }
    }

    private fun term(): Double {
        var value = factor()
        while (true) {
            skipSpaces()
            value = when {
                take('*') || take('×') -> value * factor()
                take('/') || take('÷') -> value / factor()
                else -> return value
            }
        }
    }

    private fun factor(): Double {
        skipSpaces()
        if (take('+')) return factor()
        if (take('-')) return -factor()
        var value = when {
            take('(') -> expression().also { skipSpaces(); require(take(')')) { "Missing )" } }
            matchWord("sqrt") -> sqrt(functionArgument().also { require(it >= 0) { "Invalid square root" } })
            matchWord("sin") -> sin(Math.toRadians(functionArgument()))
            matchWord("cos") -> cos(Math.toRadians(functionArgument()))
            matchWord("tan") -> tan(Math.toRadians(functionArgument()))
            else -> number()
        }
        skipSpaces()
        if (take('^')) value = value.pow(factor())
        skipSpaces()
        if (take('%')) value /= 100.0
        return value
    }

    private fun functionArgument(): Double {
        skipSpaces()
        return if (take('(')) expression().also { skipSpaces(); require(take(')')) { "Missing )" } }
        else factor()
    }

    private fun number(): Double {
        skipSpaces()
        val start = index
        var dot = false
        while (index < expressionText.length) {
            val c = expressionText[index]
            if (c.isDigit()) index++
            else if (c == '.' && !dot) { dot = true; index++ }
            else break
        }
        require(index > start) { "Enter a valid expression" }
        return expressionText.substring(start, index).toDouble()
    }

    private fun matchWord(word: String): Boolean {
        skipSpaces()
        if (expressionText.regionMatches(index, word, 0, word.length, ignoreCase = true)) {
            index += word.length
            return true
        }
        return false
    }

    private fun take(char: Char): Boolean {
        if (index < expressionText.length && expressionText[index] == char) { index++; return true }
        return false
    }

    private fun skipSpaces() {
        while (index < expressionText.length) {
            if (!expressionText[index].isWhitespace()) break
            index += 1
        }
    }
}
