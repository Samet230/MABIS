package com.zooid.app.data.location

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Harita yer/adres arama sonucu modeli (OSM Nominatim).
 */
data class MapPlaceSearchResult(
    val displayName: String,
    val primaryTitle: String,
    val subtitle: String,
    val latitude: Double,
    val longitude: Double,
    val city: String,
    val district: String,
    val neighborhood: String
)

/**
 * İl/ilçe/mahalle sabit hiyerarşisinden bağımsız gerçek OpenStreetMap Nominatim
 * yer arama ve koordinat mesafe hesaplama servisi.
 */
object NominatimGeocodingService {

    private const val USER_AGENT = "ZooID-MABIS-Android/1.0 (contact@mabis.local)"
    private const val CONNECT_TIMEOUT_MS = 6000
    private const val READ_TIMEOUT_MS = 6000

    /**
     * Serbest metin (şehir, sokak, klinik, park, adres) veya "enlem, boylam" koordinat çifti arar.
     */
    suspend fun SearchPlaces(queryText: String): List<MapPlaceSearchResult> = withContext(Dispatchers.IO) {
        val trimmedQuery = queryText.trim()
        if (trimmedQuery.isBlank()) return@withContext emptyList()

        // Eğer doğrudan "40.1885, 29.0610" şeklinde koordinat girildiyse hemen döndür
        ParseCoordinatePair(trimmedQuery)?.let { (lat, lon) ->
            val reversed = ReverseGeocode(lat, lon)
            return@withContext listOf(
                reversed ?: MapPlaceSearchResult(
                    displayName = "Koordinat: ${"%.5f".format(lat)}, ${"%.5f".format(lon)}",
                    primaryTitle = "Özel Koordinat Noktası",
                    subtitle = "${"%.5f".format(lat)}°K, ${"%.5f".format(lon)}°D",
                    latitude = lat,
                    longitude = lon,
                    city = "Koordinat",
                    district = "Harita",
                    neighborhood = "Özel Pin"
                )
            )
        }

        try {
            val encodedQuery = URLEncoder.encode(trimmedQuery, StandardCharsets.UTF_8.name())
            val urlString =
                "https://nominatim.openstreetmap.org/search?format=json&addressdetails=1&accept-language=tr&limit=6&q=$encodedQuery"
            val responseText = ExecuteGetRequest(urlString) ?: return@withContext emptyList()
            val jsonArray = JSONArray(responseText)
            val resultsList = mutableListOf<MapPlaceSearchResult>()

            for (index in 0 until jsonArray.length()) {
                val itemObj = jsonArray.optJSONObject(index) ?: continue
                val lat = itemObj.optString("lat").toDoubleOrNull() ?: continue
                val lon = itemObj.optString("lon").toDoubleOrNull() ?: continue
                val displayName = itemObj.optString("display_name", trimmedQuery)
                val addressObj = itemObj.optJSONObject("address")

                val city = ExtractFirstNonBlank(
                    addressObj,
                    listOf("province", "state", "city", "town")
                )
                val district = ExtractFirstNonBlank(
                    addressObj,
                    listOf("county", "district", "town", "city_district", "municipality")
                )
                val neighborhood = ExtractFirstNonBlank(
                    addressObj,
                    listOf("suburb", "neighbourhood", "quarter", "village", "road")
                )

                val displayParts = displayName.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val primaryTitle = itemObj.optString("name").ifBlank {
                    displayParts.firstOrNull() ?: trimmedQuery
                }
                val subtitle = displayParts.drop(1).take(3).joinToString(", ").ifBlank {
                    "${"%.4f".format(lat)}, ${"%.4f".format(lon)}"
                }

                resultsList.add(
                    MapPlaceSearchResult(
                        displayName = displayName,
                        primaryTitle = primaryTitle,
                        subtitle = subtitle,
                        latitude = lat,
                        longitude = lon,
                        city = city.ifBlank { "Harita" },
                        district = district.ifBlank { "Merkez" },
                        neighborhood = neighborhood.ifBlank { primaryTitle }
                    )
                )
            }
            resultsList
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Verilen enlem ve boylam için Nominatim üzerinden serbest adres çözümlemesi yapar.
     */
    suspend fun ReverseGeocode(latitude: Double, longitude: Double): MapPlaceSearchResult? =
        withContext(Dispatchers.IO) {
            try {
                val urlString =
                    "https://nominatim.openstreetmap.org/reverse?format=json&addressdetails=1&accept-language=tr&lat=$latitude&lon=$longitude"
                val responseText = ExecuteGetRequest(urlString) ?: return@withContext null
                val itemObj = JSONObject(responseText)
                val displayName = itemObj.optString("display_name", "")
                if (displayName.isBlank()) return@withContext null

                val addressObj = itemObj.optJSONObject("address")
                val city = ExtractFirstNonBlank(addressObj, listOf("province", "state", "city", "town"))
                val district = ExtractFirstNonBlank(
                    addressObj,
                    listOf("county", "district", "town", "city_district", "municipality")
                )
                val neighborhood = ExtractFirstNonBlank(
                    addressObj,
                    listOf("suburb", "neighbourhood", "quarter", "village", "road")
                )

                val parts = displayName.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val primaryTitle = parts.firstOrNull() ?: "${"%.4f".format(latitude)}, ${"%.4f".format(longitude)}"
                val subtitle = parts.drop(1).take(3).joinToString(", ")

                MapPlaceSearchResult(
                    displayName = displayName,
                    primaryTitle = primaryTitle,
                    subtitle = subtitle,
                    latitude = latitude,
                    longitude = longitude,
                    city = city.ifBlank { "Harita" },
                    district = district.ifBlank { "Merkez" },
                    neighborhood = neighborhood.ifBlank { primaryTitle }
                )
            } catch (_: Exception) {
                null
            }
        }

    /**
     * İki koordinat arasındaki Haversine mesafesini kilometre cinsinden hesaplar.
     */
    fun CalculateHaversineDistanceKm(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val earthRadiusKm = 6371.0
        val deltaLatRad = Math.toRadians(lat2 - lat1)
        val deltaLonRad = Math.toRadians(lon2 - lon1)
        val lat1Rad = Math.toRadians(lat1)
        val lat2Rad = Math.toRadians(lat2)

        val haversineA = sin(deltaLatRad / 2.0) * sin(deltaLatRad / 2.0) +
            cos(lat1Rad) * cos(lat2Rad) * sin(deltaLonRad / 2.0) * sin(deltaLonRad / 2.0)
        val haversineC = 2.0 * atan2(sqrt(haversineA), sqrt(1.0 - haversineA))
        return earthRadiusKm * haversineC
    }

    /**
     * Mesafeyi okunabilir biçimde formatlar (örn: "420 m", "2.4 km").
     */
    fun FormatDistanceLabel(distanceKm: Double): String {
        return if (distanceKm < 1.0) {
            "${(distanceKm * 1000).toInt().coerceAtLeast(1)} m"
        } else {
            "${"%.1f".format(distanceKm)} km"
        }
    }

    private fun ParseCoordinatePair(rawInput: String): Pair<Double, Double>? {
        val cleaned = rawInput.replace(";", ",").trim()
        val parts = cleaned.split(",").map { it.trim() }
        if (parts.size != 2) return null
        val lat = parts[0].toDoubleOrNull() ?: return null
        val lon = parts[1].toDoubleOrNull() ?: return null
        if (lat < -90.0 || lat > 90.0 || lon < -180.0 || lon > 180.0) return null
        return Pair(lat, lon)
    }

    private fun ExtractFirstNonBlank(jsonObj: JSONObject?, keys: List<String>): String {
        if (jsonObj == null) return ""
        for (key in keys) {
            val value = jsonObj.optString(key, "").trim()
            if (value.isNotBlank()) return value
        }
        return ""
    }

    private fun ExecuteGetRequest(urlString: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(urlString)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            if (connection.responseCode !in 200..299) {
                return null
            }
            BufferedReader(InputStreamReader(connection.inputStream, StandardCharsets.UTF_8)).use { reader ->
                reader.readText()
            }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }
}
