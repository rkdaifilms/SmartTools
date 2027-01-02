package com.smarttools.calendar

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/** Inserts keypad text at the current selection/cursor without moving other text. */
// Shared by the calculator UI and unit tests.
internal fun insertCalculatorText(value: TextFieldValue, insertion: String): TextFieldValue {
    val start = minOf(value.selection.start, value.selection.end).coerceIn(0, value.text.length)
    val end = maxOf(value.selection.start, value.selection.end).coerceIn(start, value.text.length)
    val updated = value.text.replaceRange(start, end, insertion)
    val cursor = start + insertion.length
    return TextFieldValue(updated, selection = TextRange(cursor))
}

/** Deletes the selected range, or the character immediately before the cursor. */
internal fun deleteCalculatorText(value: TextFieldValue): TextFieldValue {
    val start = minOf(value.selection.start, value.selection.end).coerceIn(0, value.text.length)
    val end = maxOf(value.selection.start, value.selection.end).coerceIn(start, value.text.length)
    if (start != end) {
        val updated = value.text.removeRange(start, end)
        return TextFieldValue(updated, selection = TextRange(start))
    }
    if (start == 0) return value
    val updated = value.text.removeRange(start - 1, start)
    return TextFieldValue(updated, selection = TextRange(start - 1))
}

/**
 * Returns a live display value without throwing for incomplete expressions.
 * A trailing binary operator is ignored so e.g. "12+" still displays 12.
 */
internal fun calculatorLiveResult(expression: String, useRadians: Boolean = false): String? {
    var candidate = expression.trim()
    if (candidate.isEmpty()) return null
    while (candidate.isNotEmpty() && candidate.last() in charArrayOf('+', '-', '−', '*', '/', '×', '÷', '^')) {
        candidate = candidate.dropLast(1).trimEnd()
    }
    if (candidate.isEmpty()) return null
    return runCatching {
        val normalized = candidate.replace('−', '-').replace("√", "sqrt")
        val answer = ExpressionEvaluator(normalized, useRadians).evaluate()
        if (answer == answer.toLong().toDouble()) answer.toLong().toString() else answer.toString()
    }.getOrNull()
}
