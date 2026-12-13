package com.smarttools.calendar

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class HourlyChimeScheduleTest {
    @Test
    fun nextHourUsesTheNextRealHourBoundary() {
        val now = ZonedDateTime.parse("2026-12-13T18:50:00+05:45[Asia/Kathmandu]")

        assertEquals(
            Instant.parse("2026-12-13T13:15:00Z"),
            nextHourlyChimeInstant(now)
        )
    }

    @Test
    fun springForwardSkipsTheMissingLocalHour() {
        val now = ZonedDateTime.parse("2024-03-31T01:45:00+01:00[Europe/Berlin]")

        val next = nextHourlyChimeInstant(now).atZone(ZoneId.of("Europe/Berlin"))

        assertEquals("2024-03-31T03:00+02:00[Europe/Berlin]", next.toString())
    }

    @Test
    fun fallBackUsesTheNextOccurrenceOnTheTimeline() {
        val now = ZonedDateTime.parse("2024-10-27T02:45:00+02:00[Europe/Berlin]")

        val next = nextHourlyChimeInstant(now).atZone(ZoneId.of("Europe/Berlin"))

        assertEquals("2024-10-27T02:00+01:00[Europe/Berlin]", next.toString())
    }
}
