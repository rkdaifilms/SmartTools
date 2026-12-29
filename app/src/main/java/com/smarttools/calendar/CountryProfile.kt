package com.smarttools.calendar

import android.os.Build
import java.util.Locale
import java.util.TimeZone

/** Shared country profile used by settings, calendar, clock and local-place search. */
fun countryDefaultLanguage(countryCode: String): String {
    val code = countryCode.uppercase(Locale.ROOT)
    // Android ICU's likely-subtag data covers territories and countries that
    // are not explicitly listed in the fallback table below.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        val likelyLanguage = runCatching {
            android.icu.util.ULocale.addLikelySubtags(
                android.icu.util.ULocale("und_$code")
            ).language
        }.getOrNull()
        if (!likelyLanguage.isNullOrBlank() && likelyLanguage != "und") {
            return likelyLanguage
        }
    }
    return when (code) {
        "NP" -> "ne"
        "IN" -> "hi"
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
        "NL", "BE" -> "nl"
        "UA" -> "uk"
        "GR" -> "el"
        "SE" -> "sv"
        "NO" -> "no"
        "DK" -> "da"
        "FI" -> "fi"
        "PL" -> "pl"
        "CZ" -> "cs"
        "SK" -> "sk"
        "RO" -> "ro"
        "HU" -> "hu"
        "BG" -> "bg"
        "HR" -> "hr"
        "RS" -> "sr"
        "IL" -> "he"
        "MY" -> "ms"
        "PH" -> "tl"
        "KE", "TZ" -> "sw"
        "ET" -> "am"
        "KH" -> "km"
        "LA" -> "lo"
        "MM" -> "my"
        "LK" -> "si"
        "IS" -> "is"
        "EE" -> "et"
        "LV" -> "lv"
        "LT" -> "lt"
        "GE" -> "ka"
        "AM" -> "hy"
        "AZ" -> "az"
        "UZ" -> "uz"
        "KZ" -> "kk"
        else -> "en"
    }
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
        "MX" -> "America/Mexico_City"
        "AR" -> "America/Argentina/Buenos_Aires"
        "CL" -> "America/Santiago"
        "CO" -> "America/Bogota"
        "PE" -> "America/Lima"
        "EC" -> "America/Guayaquil"
        "BO" -> "America/La_Paz"
        "PY" -> "America/Asuncion"
        "UY" -> "America/Montevideo"
        "VE" -> "America/Caracas"
        "CR" -> "America/Costa_Rica"
        "PA" -> "America/Panama"
        "GT" -> "America/Guatemala"
        "CU" -> "America/Havana"
        "DO" -> "America/Santo_Domingo"
        "JM" -> "America/Jamaica"
        "NG" -> "Africa/Lagos"
        "KE", "TZ" -> "Africa/Nairobi"
        "ZA" -> "Africa/Johannesburg"
        "EG" -> "Africa/Cairo"
        "MA" -> "Africa/Casablanca"
        "ET" -> "Africa/Addis_Ababa"
        "KR" -> "Asia/Seoul"
        "TH" -> "Asia/Bangkok"
        "VN" -> "Asia/Ho_Chi_Minh"
        "MY" -> "Asia/Kuala_Lumpur"
        "ID" -> "Asia/Jakarta"
        "PH" -> "Asia/Manila"
        "LK" -> "Asia/Colombo"
        "MM" -> "Asia/Yangon"
        "KH" -> "Asia/Phnom_Penh"
        "LA" -> "Asia/Vientiane"
        "IL" -> "Asia/Jerusalem"
        "TR" -> "Europe/Istanbul"
        "NL" -> "Europe/Amsterdam"
        "BE" -> "Europe/Brussels"
        "CH" -> "Europe/Zurich"
        "SE" -> "Europe/Stockholm"
        "NO" -> "Europe/Oslo"
        "DK" -> "Europe/Copenhagen"
        "FI" -> "Europe/Helsinki"
        "PL" -> "Europe/Warsaw"
        "UA" -> "Europe/Kyiv"
        "GR" -> "Europe/Athens"
        "IS" -> "Atlantic/Reykjavik"
        "UZ" -> "Asia/Tashkent"
        "KZ" -> "Asia/Almaty"
        "AM" -> "Asia/Yerevan"
        "GE" -> "Asia/Tbilisi"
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
    "CH" -> "CHF"
    "SE" -> "SEK"
    "NO" -> "NOK"
    "DK" -> "DKK"
    "PL" -> "PLN"
    "CZ" -> "CZK"
    "RO" -> "RON"
    "HU" -> "HUF"
    "UA" -> "UAH"
    "KR" -> "KRW"
    "MX" -> "MXN"
    "AR" -> "ARS"
    "CL" -> "CLP"
    "CO" -> "COP"
    "ZA" -> "ZAR"
    "NG" -> "NGN"
    "KE" -> "KES"
    "PH" -> "PHP"
    "MY" -> "MYR"
    else -> "USD"
}


/** Time zones available for a country, used for multi-zone country selection. */
fun countryTimeZoneChoices(countryCode: String): List<String> {
    val code = countryCode.uppercase(Locale.ROOT)
    val ids = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        android.icu.util.TimeZone.getAvailableIDs(code).toList()
    } else {
        emptyList()
    }
    return (ids.ifEmpty { listOf(countryTimeZoneId(code)) })
        .filter { it in TimeZone.getAvailableIDs() }
        .distinct()
        .sorted()
}
