package com.ferefit.libre.module.maps

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject

data class SavedPlace(
    val name: String,
    val latitude: Double,
    val longitude: Double,
)

class SavedPlacesStore(context: Context) {
    private val prefs = context.getSharedPreferences("saved_places", Context.MODE_PRIVATE)
    val places = mutableStateListOf<SavedPlace>()

    init {
        val raw = prefs.getString("places", "[]") ?: "[]"
        runCatching {
            val array = JSONArray(raw)
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                places.add(
                    SavedPlace(
                        name = item.optString("name"),
                        latitude = item.optDouble("lat"),
                        longitude = item.optDouble("lng"),
                    ),
                )
            }
        }
    }

    fun add(place: SavedPlace) {
        val cleanName = place.name.trim().ifEmpty { "Lugar" }
        val normalized = place.copy(name = cleanName)
        places.removeAll { it.name.equals(cleanName, ignoreCase = true) }
        places.add(0, normalized)
        save()
    }

    fun remove(place: SavedPlace) {
        places.remove(place)
        save()
    }

    private fun save() {
        val array = JSONArray()
        places.forEach { place ->
            array.put(
                JSONObject()
                    .put("name", place.name)
                    .put("lat", place.latitude)
                    .put("lng", place.longitude),
            )
        }
        prefs.edit().putString("places", array.toString()).apply()
    }
}
