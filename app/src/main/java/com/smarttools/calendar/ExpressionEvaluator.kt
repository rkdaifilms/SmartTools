package com.smarttools.calendar

import kotlin.math.*

/** Offline scientific evaluator; trigonometric inputs are in degrees. */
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
        var value = unary()
        while (true) {
            skipSpaces()
            value = when {
                take('*') || take('×') -> value * unary()
                take('/') || take('÷') -> value / unary()
                else -> return value
            }
        }
    }

    // Unary signs bind less tightly than powers: -2^2 is -(2^2).
    private fun unary(): Double {
        skipSpaces()
        return when {
            take('+') -> unary()
            take('-') -> -unary()
            else -> power()
        }
    }

    // Parsing the exponent as unary makes powers right-associative and
    // permits negative exponents, e.g. 2^-2.
    private fun power(): Double {
        val base = postfix()
        skipSpaces()
        return if (take('^')) base.pow(unary()) else base
    }

    private fun postfix(): Double {
        var value = primary()
        skipSpaces()
        while (take('%')) {
            value /= 100.0
            skipSpaces()
        }
        return value
    }

    private fun primary(): Double {
        skipSpaces()
        return when {
            take('(') -> expression().also {
                skipSpaces()
                require(take(')')) { "Missing )" }
            }
            matchWord("sqrt") -> {
                val argument = functionArgument()
                require(argument >= 0.0) { "Invalid square root" }
                sqrt(argument)
            }
            matchWord("sin") -> sin(Math.toRadians(functionArgument()))
            matchWord("cos") -> cos(Math.toRadians(functionArgument()))
            matchWord("tan") -> tan(Math.toRadians(functionArgument()))
            else -> number()
        }
    }

    private fun functionArgument(): Double {
        skipSpaces()
        return if (take('(')) expression().also {
            skipSpaces()
            require(take(')')) { "Missing )" }
        } else unary()
    }

    private fun number(): Double {
        skipSpaces()
        val start = index
        var dot = false
        while (index < expressionText.length) {
            val c = expressionText[index]
            if (c.isDigit()) index++
            else if (c == '.' && !dot) {
                dot = true
                index++
            } else break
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
        if (index < expressionText.length && expressionText[index] == char) {
            index++
            return true
        }
        return false
    }

    private fun skipSpaces() {
        while (index < expressionText.length && expressionText[index].isWhitespace()) {
            index++
        }
    }
}
