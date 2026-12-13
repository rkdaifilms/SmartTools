package com.smarttools.calendar

import android.os.Build
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale

/**
 * Formats a selected Gregorian date using Android ICU.
 * In Auto mode, the selected country is used to ask ICU for its locale-default
 * calendar. Explicit modes override that default. Holiday feeds remain separate.
 */
fun formatAlternateCalendarDate(
    date: LocalDate,
    calendarType: String,
    displayLocale: Locale,
    countryCode: String
): String? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return null
    return runCatching {
        val locale = Locale.Builder()
            .setLocale(displayLocale)
            .setRegion(countryCode)
            .build()
        val formatterLocale = if (calendarType == "auto") {
            val detected = android.icu.util.Calendar.getInstance(locale).type
            if (detected == "gregorian") return null
            locale
        } else {
            val icuType = when (calendarType) {
                "islamic" -> "islamic"
                "islamic-civil" -> "islamic-civil"
                "islamic-umalqura" -> "islamic-umalqura"
                "hebrew" -> "hebrew"
                "chinese" -> "chinese"
                "buddhist" -> "buddhist"
                "indian" -> "indian"
                "japanese" -> "japanese"
                "persian" -> "persian"
                "roc" -> "roc"
                "coptic" -> "coptic"
                "ethiopic" -> "ethiopic"
                else -> return null
            }
            Locale.Builder()
                .setLocale(locale)
                .setUnicodeLocaleKeyword("ca", icuType)
                .build()
        }
        val formatter = android.icu.text.DateFormat.getDateInstance(
            android.icu.text.DateFormat.FULL,
            formatterLocale
        )
        formatter.timeZone = android.icu.util.TimeZone.getTimeZone("UTC")
        formatter.format(Date.from(date.atStartOfDay(ZoneOffset.UTC).toInstant()))
    }.getOrNull()
}

/**
 * Returns the day number in the chosen ICU calendar for a Gregorian date.
 * This is a secondary day label; the main month grid remains Gregorian.
 */
fun formatAlternateCalendarDay(
    date: LocalDate,
    calendarType: String,
    displayLocale: Locale,
    countryCode: String
): String? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return null
    return runCatching {
        val locale = Locale.Builder()
            .setLocale(displayLocale)
            .setRegion(countryCode)
            .build()
        val calendarLocale = if (calendarType == "auto") {
            val detected = android.icu.util.Calendar.getInstance(locale).type
            if (detected == "gregorian") return null
            locale
        } else {
            val icuType = when (calendarType) {
                "islamic" -> "islamic"
                "islamic-civil" -> "islamic-civil"
                "islamic-umalqura" -> "islamic-umalqura"
                "hebrew" -> "hebrew"
                "chinese" -> "chinese"
                "buddhist" -> "buddhist"
                "indian" -> "indian"
                "japanese" -> "japanese"
                "persian" -> "persian"
                "roc" -> "roc"
                "coptic" -> "coptic"
                "ethiopic" -> "ethiopic"
                else -> return null
            }
            Locale.Builder()
                .setLocale(locale)
                .setUnicodeLocaleKeyword("ca", icuType)
                .build()
        }
        val calendar = android.icu.util.Calendar.getInstance(calendarLocale)
        calendar.timeZone = android.icu.util.TimeZone.getTimeZone("UTC")
        calendar.time = Date.from(date.atStartOfDay(ZoneOffset.UTC).toInstant())
        calendar.get(android.icu.util.Calendar.DAY_OF_MONTH).toString()
    }.getOrNull()
}
