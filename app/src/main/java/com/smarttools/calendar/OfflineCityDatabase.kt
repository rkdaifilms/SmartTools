package com.smarttools.calendar

import android.content.Context
import java.util.Locale

data class OfflineCity(
    val name: String,
    val asciiName: String,
    val latitude: Double,
    val longitude: Double,
    val countryCode: String,
    val timeZoneId: String
) {
    fun countryName(language: String): String {
        val displayLocale = Locale.forLanguageTag(language)
        return Locale("", countryCode).getDisplayCountry(displayLocale)
            .ifBlank { Locale("", countryCode).getDisplayCountry(Locale.ENGLISH) }
            .ifBlank { countryCode }
    }
}

object OfflineCityDatabase {
    @Volatile private var cached: List<OfflineCity>? = null

    fun load(context: Context): List<OfflineCity> {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val loaded = context.applicationContext.assets
                .open("geonames_cities15000.tsv")
                .bufferedReader(Charsets.UTF_8)
                .useLines { lines ->
                    lines.mapNotNull { line ->
                        val fields = line.split('\t')
                        if (fields.size < 6) return@mapNotNull null
                        val latitude = fields[2].toDoubleOrNull() ?: return@mapNotNull null
                        val longitude = fields[3].toDoubleOrNull() ?: return@mapNotNull null
                        val name = fields[0].trim()
                        val country = fields[4].trim()
                        val zone = fields[5].trim()
                        if (name.isBlank() || country.isBlank() || zone.isBlank()) return@mapNotNull null
                        OfflineCity(
                            name = name,
                            asciiName = fields[1].trim(),
                            latitude = latitude,
                            longitude = longitude,
                            countryCode = country,
                            timeZoneId = zone
                        )
                    }.toList()
                }
            cached = loaded
            return loaded
        }
    }
}
