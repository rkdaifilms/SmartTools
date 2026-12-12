package com.smarttools.calendar

import org.junit.Assert.assertEquals
import org.junit.Test

class DirectionMathTest {
    @Test fun normalizesPositiveAndNegativeHeadings() {
        assertEquals(10f, normalizeHeading(370f), 0.001f)
        assertEquals(350f, normalizeHeading(-10f), 0.001f)
        assertEquals(0f, normalizeHeading(720f), 0.001f)
    }

    @Test fun computesShortestTurnAcrossNorth() {
        assertEquals(20f, relativeBearingDegrees(10f, 350f), 0.001f)
        assertEquals(-20f, relativeBearingDegrees(350f, 10f), 0.001f)
        assertEquals(0f, relativeBearingDegrees(90f, 450f), 0.001f)
    }

    @Test fun mapsHeadingsToEightPointCompass() {
        assertEquals("N", compassPoint(0f))
        assertEquals("NE", compassPoint(45f))
        assertEquals("E", compassPoint(90f))
        assertEquals("S", compassPoint(180f))
        assertEquals("W", compassPoint(270f))
        assertEquals("N", compassPoint(359f))
    }
}
