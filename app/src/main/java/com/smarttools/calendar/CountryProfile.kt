package com.smarttools.calendar

import android.os.Build
import java.util.Locale
import java.util.TimeZone

/** Shared country profile used by settings, calendar, clock and local-place search. */
fun countryDefaultLanguage(countryCode: String): String = when (countryCode.uppercase(Locale.ROOT)) {
    "NP" -> "ne"
    "IN" -> "hi"
    "US", "GB", "CA", "AU", "NZ", "IE", "SG" -> "en"
    "BD" -> "bn"
    "PK" -> "ur"
    "CN", "TW", "HK" -> "zh"
    "JP" -> "ja"
    "KR" -> "ko"
    "FR" -> "fr"
    "DE", "AT" -> "de"
    "ES", "MX", "AR", "CL", "CO" -> "es"
    "BR", "PT" -> "pt"
    "RU" -> "ru"
    "ID" -> "id"
    "TR" -> "tr"
    "SA", "AE", "EG" -> "ar"
    "TH" -> "th"
    "VN" -> "vi"
    "IR" -> "fa"
    "IT" -> "it"
    "NL" -> "nl"
    else -> "en"
}

/** Representative civil time zone for the selected country. */
fun countryTimeZoneId(countryCode: String): String {
    val preferred = when (countryCode.uppercase(Locale.ROOT)) {
        "NP" -> "Asia/Kathmandu"
        "IN" -> "Asia/Kolkata"
        "US" -> "America/New_York"
        "CA" -> "America/Toronto"
        "AU" -> "Australia/Sydney"
        "GB", "IE" -> "Europe/London"
        "CN" -> "Asia/Shanghai"
        "JP" -> "Asia/Tokyo"
        "BD" -> "Asia/Dhaka"
        "PK" -> "Asia/Karachi"
        "AE" -> "Asia/Dubai"
        "SA" -> "Asia/Riyadh"
        "SG" -> "Asia/Singapore"
        "NZ" -> "Pacific/Auckland"
        "BR" -> "America/Sao_Paulo"
        "RU" -> "Europe/Moscow"
        "FR" -> "Europe/Paris"
        "DE" -> "Europe/Berlin"
        else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            android.icu.util.TimeZone.getAvailableIDs(countryCode.uppercase(Locale.ROOT)).sorted().firstOrNull()
        } else null
    }
    return preferred?.takeIf { it in TimeZone.getAvailableIDs() } ?: TimeZone.getDefault().id
}

/** ISO 4217 currency commonly used by the selected country. */
fun countryDefaultCurrency(countryCode: String): String = when (countryCode.uppercase(Locale.ROOT)) {
    "NP" -> "NPR"
    "IN" -> "INR"
    "US" -> "USD"
    "GB" -> "GBP"
    "CA" -> "CAD"
    "AU" -> "AUD"
    "NZ" -> "NZD"
    "CN" -> "CNY"
    "JP" -> "JPY"
    "BD" -> "BDT"
    "PK" -> "PKR"
    "AE" -> "AED"
    "SA" -> "SAR"
    "SG" -> "SGD"
    "EU", "FR", "DE", "IT", "ES", "NL", "PT", "IE", "AT" -> "EUR"
    "BR" -> "BRL"
    "RU" -> "RUB"
    "TR" -> "TRY"
    "ID" -> "IDR"
    "TH" -> "THB"
    "VN" -> "VND"
    else -> "USD"
}
