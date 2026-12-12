package com.smarttools.calendar

import android.os.Build
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale

/**
 * Formats a Gregorian date using an ICU calendar system available on Android 7.0+.
 * Calendar conversion is display-only; public-holiday data remains a separate feed.
 */
fun formatAlternateCalendarDate(
    date: LocalDate,
    calendarType: String,
    displayLocale: Locale
): String? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return null
    val icuCalendarType = when (calendarType) {
        "islamic" -> "islamic"
        "hebrew" -> "hebrew"
        "chinese" -> "chinese"
        "buddhist" -> "buddhist"
        "indian" -> "indian"
        else -> return null
    }
    return runCatching {
        val locale = Locale.Builder()
            .setLocale(displayLocale)
            .setUnicodeLocaleKeyword("ca", icuCalendarType)
            .build()
        val formatter = android.icu.text.DateFormat.getDateInstance(
            android.icu.text.DateFormat.FULL,
            locale
        )
        formatter.timeZone = android.icu.util.TimeZone.getTimeZone("UTC")
        formatter.format(Date.from(date.atStartOfDay(ZoneOffset.UTC).toInstant()))
    }.getOrNull()
}
