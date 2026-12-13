package com.smarttools.calendar

import kotlin.math.*

/** Offline scientific evaluator. Trigonometric mode can be degrees or radians. */
internal class ExpressionEvaluator(
    private val expressionText: String,
    private val useRadians: Boolean = false
) {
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
                startsImplicitFactor() -> value * unary()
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
        while (true) {
            when {
                take('%') -> value /= 100.0
                take('!') -> {
                    require(value >= 0.0 && value == floor(value) && value <= 170.0) { "Factorial requires an integer from 0 to 170" }
                    var product = 1.0
                    for (n in 2..value.toInt()) product *= n
                    value = product
                }
                else -> return value
            }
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
            matchWord("pi") -> Math.PI
            matchWord("e") -> Math.E
            matchWord("sqrt") -> {
                val argument = functionArgument()
                require(argument >= 0.0) { "Invalid square root" }
                sqrt(argument)
            }
            matchWord("log") -> log10(functionArgument())
            matchWord("ln") -> ln(functionArgument())
            matchWord("exp") -> exp(functionArgument())
            matchWord("abs") -> abs(functionArgument())
            matchWord("asin") -> angleResult(asin(functionArgument()))
            matchWord("acos") -> angleResult(acos(functionArgument()))
            matchWord("atan") -> angleResult(atan(functionArgument()))
            matchWord("sinh") -> sinh(functionArgument())
            matchWord("cosh") -> cosh(functionArgument())
            matchWord("tanh") -> tanh(functionArgument())
            matchWord("sin") -> sin(angleInput(functionArgument()))
            matchWord("cos") -> cos(angleInput(functionArgument()))
            matchWord("tan") -> tan(angleInput(functionArgument()))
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

    private fun angleInput(value: Double): Double = if (useRadians) value else Math.toRadians(value)

    private fun angleResult(value: Double): Double = if (useRadians) value else Math.toDegrees(value)

    private fun startsImplicitFactor(): Boolean {
        if (index >= expressionText.length) return false
        val c = expressionText[index]
        return c == '(' || c == '.' || c.isDigit() || c.isLetter()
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
            val end = index + word.length
            if (end < expressionText.length && expressionText[end].isLetter()) return false
            index = end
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
