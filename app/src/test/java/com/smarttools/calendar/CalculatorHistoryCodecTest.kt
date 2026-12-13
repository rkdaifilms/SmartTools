package com.smarttools.calendar

import org.junit.Assert.assertEquals
import org.junit.Test

class CalculatorHistoryCodecTest {
    @Test
    fun roundTripsMultipleHistoryEntries() {
        val entries = listOf(
            "2+2" to "4",
            "sin(30)" to "0.5",
            "(8×7)" to "56"
        )

        assertEquals(entries, CalculatorHistoryCodec.decode(CalculatorHistoryCodec.encode(entries)))
    }

    @Test
    fun readsHistoryWrittenByOlderEscapedFormat() {
        val legacy = "2+2\\u001F4\\nsin(30)\\u001F0.5"

        assertEquals(
            listOf("2+2" to "4", "sin(30)" to "0.5"),
            CalculatorHistoryCodec.decode(legacy)
        )
    }

    @Test
    fun historyIsLimitedToOneHundredEntries() {
        val entries = (1..125).map { "\${it}+1" to "\${it + 1}" }

        assertEquals(100, CalculatorHistoryCodec.decode(CalculatorHistoryCodec.encode(entries)).size)
    }

    @Test
    fun ignoresMalformedHistoryLines() {
        assertEquals(
            listOf("3*3" to "9"),
            CalculatorHistoryCodec.decode("bad-line\n3*3\u001F9\nalso-bad")
        )
    }
}
