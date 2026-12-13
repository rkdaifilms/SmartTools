package com.smarttools.calendar

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class SavedPlace(
    val name: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val displayAddress: String = ""
)

class LocalPlacesStore(context: Context) {
    private val preferences = context.getSharedPreferences(
        "smarttools_saved_places",
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun getAll(): List<SavedPlace> {
        val json = preferences.getString("places", "[]") ?: "[]"
        val array = runCatching { JSONArray(json) }.getOrElse { JSONArray() }
        return buildList {
            for (index in 0 until array.length()) {
                val item = runCatching { array.getJSONObject(index) }.getOrNull() ?: continue
                val name = item.optString("name").trim()
                val country = item.optString("country").trim()
                val latitude = item.optDouble("latitude", Double.NaN)
                val longitude = item.optDouble("longitude", Double.NaN)
                if (name.isNotBlank() && latitude.isFinite() && longitude.isFinite() &&
                    latitude in -90.0..90.0 && longitude in -180.0..180.0
                ) {
                    add(SavedPlace(name, country, latitude, longitude, item.optString("displayAddress")))
                }
            }
        }
    }

    @Synchronized
    fun save(place: SavedPlace): Boolean {
        if (place.name.isBlank() || !place.latitude.isFinite() || !place.longitude.isFinite() ||
            place.latitude !in -90.0..90.0 || place.longitude !in -180.0..180.0
        ) return false

        val places = getAll().toMutableList()
        val existingIndex = places.indexOfFirst {
            kotlin.math.abs(it.latitude - place.latitude) < 0.00001 &&
                kotlin.math.abs(it.longitude - place.longitude) < 0.00001
        }
        if (existingIndex >= 0) places[existingIndex] = place else places.add(place)

        val array = JSONArray()
        places.forEach {
            array.put(
                JSONObject()
                    .put("name", it.name)
                    .put("country", it.country)
                    .put("latitude", it.latitude)
                    .put("longitude", it.longitude)
                    .put("displayAddress", it.displayAddress)
            )
        }
        preferences.edit().putString("places", array.toString()).apply()
        return true
    }

    @Synchronized
    fun delete(place: SavedPlace) {
        val places = getAll().filterNot {
            kotlin.math.abs(it.latitude - place.latitude) < 0.00001 &&
                kotlin.math.abs(it.longitude - place.longitude) < 0.00001
        }
        val array = JSONArray()
        places.forEach {
            array.put(
                JSONObject()
                    .put("name", it.name)
                    .put("country", it.country)
                    .put("latitude", it.latitude)
                    .put("longitude", it.longitude)
                    .put("displayAddress", it.displayAddress)
            )
        }
        preferences.edit().putString("places", array.toString()).apply()
    }
}
