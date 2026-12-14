package com.smarttools.calendar

import android.os.Build
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale


import io.github.sanamhub.nepdate.NepaliDate
import io.github.sanamhub.nepdate.NepaliDateRange
import io.github.sanamhub.nepdate.Lang
import io.github.sanamhub.nepdate.patro.Patro
import io.github.sanamhub.nepdate.Weekday

/**
 * The default calendar follows the selected country's civil tradition where
 * Android ICU or the bundled Nepali calendar has a suitable calendar system.
 * Countries without a distinct civil calendar use ICU's locale default.
 */
fun countryDefaultCalendarSystem(countryCode: String): String = when (countryCode.uppercase(Locale.ROOT)) {
    "NP" -> "nepali"
    "TH" -> "buddhist"
    "IR" -> "persian"
    "IL" -> "hebrew"
    "SA" -> "islamic-umalqura"
    "JP" -> "japanese"
    "CN" -> "chinese"
    "TW" -> "roc"
    "ET" -> "ethiopic"
    "IN" -> "indian"
    else -> "auto"
}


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


data class CalendarMonthCell(
    val date: LocalDate?,
    val dayNumber: Int?,
    val tithiLabel: String? = null,
    val isPublicHoliday: Boolean = false,
    val eventLabels: List<String> = emptyList()
)

data class CalendarMonthModel(
    val title: String,
    val weekdays: List<String>,
    val cells: List<CalendarMonthCell>,
    val firstDate: LocalDate,
    val dates: List<LocalDate>
)

private fun calendarLocaleForSystem(
    calendarType: String,
    displayLocale: Locale,
    countryCode: String
): Locale? {
    val locale = Locale.Builder()
        .setLocale(displayLocale)
        .setRegion(countryCode)
        .build()
    if (calendarType == "auto") return locale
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
    return Locale.Builder()
        .setLocale(locale)
        .setUnicodeLocaleKeyword("ca", icuType)
        .build()
}

/**
 * Builds a real month grid in the selected ICU calendar. Each cell also keeps
 * its Gregorian LocalDate so reminders and public-holiday lookups stay stable.
 * API 23 falls back to the Gregorian calendar.
 */
fun buildCalendarMonth(
    anchorDate: LocalDate,
    calendarType: String,
    displayLocale: Locale,
    countryCode: String,
    firstDayIso: Int
): CalendarMonthModel {
    val safeFirstDay = firstDayIso.coerceIn(1, 7)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        runCatching {
            val locale = calendarLocaleForSystem(calendarType, displayLocale, countryCode)
                ?: error("Unsupported calendar")
            val zone = android.icu.util.TimeZone.getTimeZone("UTC")
            val calendar = android.icu.util.Calendar.getInstance(zone, locale)
            calendar.time = Date.from(anchorDate.atStartOfDay(ZoneOffset.UTC).toInstant())
            calendar.set(android.icu.util.Calendar.DAY_OF_MONTH, 1)
            val firstDate = java.time.Instant.ofEpochMilli(calendar.timeInMillis)
                .atZone(ZoneOffset.UTC).toLocalDate()
            val monthLength = calendar.getActualMaximum(android.icu.util.Calendar.DAY_OF_MONTH)
            val firstIsoDay = ((calendar.get(android.icu.util.Calendar.DAY_OF_WEEK) + 5) % 7) + 1
            val offset = (firstIsoDay - safeFirstDay + 7) % 7
            val cellCount = ((offset + monthLength + 6) / 7) * 7
            val cells = (0 until cellCount).map { index ->
                if (index < offset || index >= offset + monthLength) {
                    CalendarMonthCell(null, null)
                } else {
                    val cellCalendar = calendar.clone() as android.icu.util.Calendar
                    cellCalendar.add(android.icu.util.Calendar.DAY_OF_MONTH, index - offset)
                    val date = java.time.Instant.ofEpochMilli(cellCalendar.timeInMillis)
                        .atZone(ZoneOffset.UTC).toLocalDate()
                    CalendarMonthCell(
                        date,
                        cellCalendar.get(android.icu.util.Calendar.DAY_OF_MONTH)
                    )
                }
            }
            val weekdayNames = android.icu.text.DateFormatSymbols(locale).weekdays
            val weekdays = (0 until 7).map { index ->
                val icuDay = ((safeFirstDay - 1 + index) % 7) + 1
                weekdayNames.getOrNull(icuDay)?.takeIf(String::isNotBlank)
                    ?: java.time.DayOfWeek.of(if (icuDay == 1) 7 else icuDay - 1)
                        .getDisplayName(java.time.format.TextStyle.SHORT, displayLocale)
            }
            val titleFormatter = android.icu.text.SimpleDateFormat("LLLL y", locale)
            titleFormatter.timeZone = zone
            val title = titleFormatter.format(Date.from(firstDate.atStartOfDay(ZoneOffset.UTC).toInstant()))
            CalendarMonthModel(
                title = title,
                weekdays = weekdays,
                cells = cells,
                firstDate = firstDate,
                dates = cells.mapNotNull { it.date }
            )
        }.getOrNull()?.let { return it }
    }

    val gregorianMonth = java.time.YearMonth.from(anchorDate)
    val firstDate = gregorianMonth.atDay(1)
    val offset = (firstDate.dayOfWeek.value - safeFirstDay + 7) % 7
    val cellCount = ((offset + gregorianMonth.lengthOfMonth() + 6) / 7) * 7
    val cells = (0 until cellCount).map { index ->
        val day = index - offset + 1
        if (day !in 1..gregorianMonth.lengthOfMonth()) CalendarMonthCell(null, null)
        else CalendarMonthCell(gregorianMonth.atDay(day), day)
    }
    val weekdays = (0 until 7).map { index ->
        val iso = ((safeFirstDay - 1 + index) % 7) + 1
        java.time.DayOfWeek.of(iso).getDisplayName(java.time.format.TextStyle.SHORT, displayLocale)
    }
    return CalendarMonthModel(
        title = gregorianMonth.month.getDisplayName(java.time.format.TextStyle.FULL, displayLocale) +
            " " + gregorianMonth.year,
        weekdays = weekdays,
        cells = cells,
        firstDate = firstDate,
        dates = cells.mapNotNull { it.date }
    )
}

/** Moves by one month in the active calendar, preserving Gregorian date mapping. */
fun shiftCalendarMonth(
    anchorDate: LocalDate,
    calendarType: String,
    displayLocale: Locale,
    countryCode: String,
    amount: Int
): LocalDate {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        runCatching {
            val locale = calendarLocaleForSystem(calendarType, displayLocale, countryCode)
                ?: error("Unsupported calendar")
            val calendar = android.icu.util.Calendar.getInstance(
                android.icu.util.TimeZone.getTimeZone("UTC"),
                locale
            )
            calendar.time = Date.from(anchorDate.atStartOfDay(ZoneOffset.UTC).toInstant())
            calendar.set(android.icu.util.Calendar.DAY_OF_MONTH, 1)
            calendar.add(android.icu.util.Calendar.MONTH, amount)
            return java.time.Instant.ofEpochMilli(calendar.timeInMillis)
                .atZone(ZoneOffset.UTC).toLocalDate()
        }
    }
    return java.time.YearMonth.from(anchorDate).plusMonths(amount.toLong()).atDay(1)
}


/**
 * Builds a complete Bikram Sambat month. Each cell retains its Gregorian date
 * for reminders and holiday matching while displaying the actual BS day.
 */
private fun NepaliDate.asGregorianLocalDate(): LocalDate =
    LocalDate.of(gregorianYear, gregorianMonth, gregorianDay)

fun buildNepaliCalendarMonth(
    anchorDate: LocalDate,
    firstDayIso: Int,
    lang: Lang
): CalendarMonthModel {
    val anchorBs = NepaliDate.ofGregorian(anchorDate.year, anchorDate.monthValue, anchorDate.dayOfMonth)
    val firstBs = anchorBs.firstDayOfMonth()
    val range = NepaliDateRange.ofMonth(firstBs.year, firstBs.monthValue)
    val firstDayOrdinal = if (firstDayIso.coerceIn(1, 7) == 7) 0 else firstDayIso.coerceIn(1, 7)
    val offset = (firstBs.dayOfWeek.ordinal - firstDayOrdinal + 7) % 7
    val cellCount = ((offset + range.size + 6) / 7) * 7
    val dates = range.map { it.asGregorianLocalDate() }
    val cells = (0 until cellCount).map { index ->
        val dayIndex = index - offset
        if (dayIndex !in range.indices) {
            CalendarMonthCell(null, null)
        } else {
            val bsDate = range[dayIndex]
            val patroInfo = Patro.info(bsDate)
            CalendarMonthCell(
                date = bsDate.asGregorianLocalDate(),
                dayNumber = bsDate.dayOfMonth,
                tithiLabel = patroInfo.tithi?.name(lang),
                isPublicHoliday = patroInfo.isPublicHoliday,
                eventLabels = patroInfo.events.map { it.name(lang) }
            )
        }
    }
    val weekdays = (0 until 7).map { index ->
        Weekday.entries[(firstDayOrdinal + index) % 7].shortName(lang)
    }
    val title = firstBs.month.displayName(lang) + " " +
        if (lang == Lang.NEPALI) io.github.sanamhub.nepdate.nepaliDigits(firstBs.year.toLong()) else firstBs.year.toString()
    return CalendarMonthModel(
        title = title,
        weekdays = weekdays,
        cells = cells,
        firstDate = firstBs.asGregorianLocalDate(),
        dates = dates
    )
}

/** Moves the selected BS month while retaining a Gregorian anchor for the UI. */
fun shiftNepaliCalendarMonth(anchorDate: LocalDate, amount: Int): LocalDate {
    val firstBs = NepaliDate.ofGregorian(anchorDate.year, anchorDate.monthValue, anchorDate.dayOfMonth)
        .firstDayOfMonth()
    return firstBs.plusMonths(amount.toLong()).firstDayOfMonth().asGregorianLocalDate()
}
