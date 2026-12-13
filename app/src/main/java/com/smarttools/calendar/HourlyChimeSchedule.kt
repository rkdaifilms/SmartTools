package com.smarttools.calendar

import java.time.Instant
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * Returns the next real clock-hour boundary in the supplied time zone.
 *
 * Adding one timeline hour after truncation handles daylight-saving gaps and
 * overlaps without constructing an invalid or ambiguous local date-time.
 */
internal fun nextHourlyChimeInstant(now: ZonedDateTime): Instant =
    now.truncatedTo(ChronoUnit.HOURS).plusHours(1).toInstant()
