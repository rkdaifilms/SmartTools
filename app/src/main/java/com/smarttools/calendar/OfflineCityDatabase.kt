package com.smarttools.calendar

import android.content.Context
import java.util.Locale

data class OfflineCity(
    val name: String,
    val asciiName: String,
    val alternateNames: String,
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
    private val cachedByCountry = mutableMapOf<String, List<OfflineCity>>()

    fun load(context: Context, countryCode: String): List<OfflineCity> {
        val normalizedCountry = countryCode.uppercase(Locale.ROOT)
        synchronized(cachedByCountry) {
            cachedByCountry[normalizedCountry]?.let { return it }
            // CI packages every GeoNames populated-place record (feature class P),
            // including villages and smaller settlements, in a compressed per-country index.
            // Older/local builds fall back to the previous city-only indexes.
            val input = runCatching {
                java.util.zip.GZIPInputStream(
                    context.applicationContext.assets.open("geonames_places/${normalizedCountry}.tsv.gz")
                )
            }.getOrElse {
                runCatching { context.applicationContext.assets.open("geonames_cities500.tsv") }
                    .getOrElse { context.applicationContext.assets.open("geonames_cities15000.tsv") }
            }
            val loaded = input.bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.mapNotNull { line ->
                    val fields = line.split('\t')
                    if (fields.size < 6) return@mapNotNull null
                    val name = fields[0].trim()
                    val hasAlternateNames = fields.size >= 7
                    val alternateNames = if (hasAlternateNames) fields[4].trim() else ""
                    val country = fields[if (hasAlternateNames) 5 else 4].trim()
                    if (!country.equals(normalizedCountry, ignoreCase = true) || name.isBlank()) return@mapNotNull null
                    val latitude = fields[2].toDoubleOrNull() ?: return@mapNotNull null
                    val longitude = fields[3].toDoubleOrNull() ?: return@mapNotNull null
                    val zone = fields[if (hasAlternateNames) 6 else 5].trim()
                    if (zone.isBlank()) return@mapNotNull null
                    OfflineCity(name, fields[1].trim(), alternateNames, latitude, longitude, country, zone)
                }.toList()
            }
            cachedByCountry[normalizedCountry] = loaded
            return loaded
        }
    }
}
