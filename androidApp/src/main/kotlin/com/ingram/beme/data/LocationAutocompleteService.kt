package com.ingram.beme.data

import android.content.Context
import android.location.Geocoder
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Live worldwide location autocomplete service combining:
 * 1. Instant local popular cities/metros (zero latency)
 * 2. Live Photon/OpenStreetMap typeahead API (no API key needed)
 * 3. Nominatim & Android Geocoder fallback
 */
object LocationAutocompleteService {

    private val popularLocations = listOf(
        "Atlanta, GA",
        "New York, NY",
        "Los Angeles, CA",
        "Beverly Hills, CA",
        "West Hollywood, CA",
        "Miami, FL",
        "Miami Beach, FL",
        "Chicago, IL",
        "Houston, TX",
        "Dallas, TX",
        "Austin, TX",
        "Las Vegas, NV",
        "San Francisco, CA",
        "San Diego, CA",
        "Seattle, WA",
        "Boston, MA",
        "Washington, DC",
        "Philadelphia, PA",
        "Charlotte, NC",
        "Nashville, TN",
        "Phoenix, AZ",
        "Denver, CO",
        "Orlando, FL",
        "Detroit, MI",
        "Minneapolis, MN",
        "New Orleans, LA",
        "Brooklyn, NY",
        "SoHo, New York, NY",
        "Tribeca, New York, NY",
        "Buckhead, Atlanta, GA",
        "Midtown, Atlanta, GA",
        "Paris, France",
        "London, United Kingdom",
        "Milan, Italy",
        "Rome, Italy",
        "Tokyo, Japan",
        "Seoul, South Korea",
        "Dubai, United Arab Emirates",
        "Toronto, Canada",
        "Vancouver, Canada",
        "Montreal, Canada",
        "Sydney, Australia",
        "Melbourne, Australia",
        "Madrid, Spain",
        "Barcelona, Spain",
        "Berlin, Germany",
        "Amsterdam, Netherlands",
        "Cannes, France"
    )

    fun instantLocalMatches(query: String): List<String> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val startsWith = popularLocations.filter {
            it.startsWith(q, ignoreCase = true) && !it.equals(q, ignoreCase = true)
        }
        val contains = popularLocations.filter {
            !it.startsWith(q, ignoreCase = true) && it.contains(q, ignoreCase = true) && !it.equals(q, ignoreCase = true)
        }
        return (startsWith + contains).take(5)
    }

    suspend fun searchLocations(context: Context, query: String): List<String> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 2) return@withContext instantLocalMatches(q)

        val local = instantLocalMatches(q)
        val remote = fetchFromPhoton(q).ifEmpty {
            fetchFromNominatim(q).ifEmpty {
                fetchFromAndroidGeocoder(context, q)
            }
        }

        val seen = LinkedHashSet<String>()
        val results = mutableListOf<String>()
        // Show instant major-city prefix matches first (e.g. "Atlanta, GA" for "Atla"),
        // followed by live worldwide Photon / Nominatim / Geocoder matches.
        for (item in (local + remote)) {
            val clean = item.trim()
            if (clean.isNotEmpty() && !clean.equals(q, ignoreCase = true)) {
                val key = clean.lowercase(Locale.ROOT)
                if (seen.add(key)) {
                    results.add(clean)
                    if (results.size >= 5) break
                }
            }
        }
        results
    }

    private fun fetchFromPhoton(query: String): List<String> {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = URL("https://photon.komoot.io/api/?q=$encoded&limit=8&lang=en&lat=37.09&lon=-95.71")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3500
                readTimeout = 3500
                setRequestProperty("User-Agent", "BeMeAndroidApp/2.22")
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return emptyList()
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val root = JSONObject(body)
            val features = root.optJSONArray("features") ?: return emptyList()
            val list = mutableListOf<String>()
            for (i in 0 until features.length()) {
                val props = features.optJSONObject(i)?.optJSONObject("properties") ?: continue
                val name = props.optString("name").trim()
                val city = props.optString("city").trim()
                val state = props.optString("state").trim()
                val country = props.optString("country").trim()

                val parts = linkedSetOf<String>()
                if (name.isNotEmpty()) parts.add(name)
                if (city.isNotEmpty() && !city.equals(name, ignoreCase = true)) parts.add(city)
                if (state.isNotEmpty() && !state.equals(name, ignoreCase = true) && !state.equals(city, ignoreCase = true)) parts.add(state)
                if (country.isNotEmpty() && parts.size < 3) parts.add(country)

                val formatted = parts.joinToString(", ")
                if (formatted.isNotEmpty()) list.add(formatted)
            }
            list
        } catch (t: Throwable) {
            Log.d("LocationAutocomplete", "Photon lookup skipped: ${t.message}")
            emptyList()
        }
    }

    private fun fetchFromNominatim(query: String): List<String> {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = URL("https://nominatim.openstreetmap.org/search?format=json&addressdetails=1&limit=5&q=$encoded")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3500
                readTimeout = 3500
                setRequestProperty("User-Agent", "BeMeAndroidApp/2.22 (contact@beme.beauty)")
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return emptyList()
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONArray(body)
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val addr = obj.optJSONObject("address")
                val formatted = if (addr != null) {
                    val primary = listOf(
                        addr.optString("city"),
                        addr.optString("town"),
                        addr.optString("village"),
                        addr.optString("suburb"),
                        obj.optString("name")
                    ).firstOrNull { it.isNotBlank() }.orEmpty()
                    val state = addr.optString("state").trim()
                    val country = addr.optString("country").trim()
                    linkedSetOf(primary, state, country).filter { it.isNotBlank() }.take(3).joinToString(", ")
                } else {
                    obj.optString("display_name").split(",").take(3).joinToString(",") { it.trim() }
                }
                if (formatted.isNotBlank()) list.add(formatted)
            }
            list
        } catch (t: Throwable) {
            Log.d("LocationAutocomplete", "Nominatim lookup skipped: ${t.message}")
            emptyList()
        }
    }

    @Suppress("DEPRECATION")
    private fun fetchFromAndroidGeocoder(context: Context, query: String): List<String> {
        return try {
            if (!Geocoder.isPresent()) return emptyList()
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses = geocoder.getFromLocationName(query, 5).orEmpty()
            addresses.mapNotNull { addr ->
                val parts = linkedSetOf<String>()
                addr.featureName?.takeIf { it.isNotBlank() && it != addr.postalCode }?.let { parts.add(it) }
                addr.locality?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
                addr.adminArea?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
                addr.countryName?.takeIf { it.isNotBlank() && parts.size < 3 }?.let { parts.add(it) }
                parts.joinToString(", ").takeIf { it.isNotBlank() }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }
}
