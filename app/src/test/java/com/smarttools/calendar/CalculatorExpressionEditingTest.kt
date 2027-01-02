package com.smarttools.calendar

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalculatorExpressionEditingTest {
    @Test fun insertsAtCursorAndReplacesSelection() {
        val middle = TextFieldValue("1234", selection = TextRange(2))
        assertEquals("12+34", insertCalculatorText(middle, "+").text)
        val selected = TextFieldValue("1234", selection = TextRange(1, 3))
        assertEquals("1x4", insertCalculatorText(selected, "x").text)
    }

    @Test fun backspaceDeletesAtCursorOrSelectedRange() {
        assertEquals("124", deleteCalculatorText(TextFieldValue("1234", selection = TextRange(3))).text)
        assertEquals("14", deleteCalculatorText(TextFieldValue("1234", selection = TextRange(1, 3))).text)
        assertEquals("1234", deleteCalculatorText(TextFieldValue("1234", selection = TextRange(0))).text)
    }

    @Test fun liveResultHandlesTrailingOperatorAndIncompleteInput() {
        assertEquals("12", calculatorLiveResult("12+"))
        assertEquals("14", calculatorLiveResult("12+2"))
        assertNull(calculatorLiveResult("sqrt("))
        assertNull(calculatorLiveResult(""))
    }
}
