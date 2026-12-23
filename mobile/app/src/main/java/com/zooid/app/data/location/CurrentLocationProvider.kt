package com.zooid.app.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.zooid.app.data.model.GeoLocation
import com.zooid.app.data.model.LocationHierarchy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/**
  * Konum Tespit Sonuç Durumları
  */
sealed class LocationDetectionResult {
    data class Success(
        val location: GeoLocation,
        val latitude: Double,
        val longitude: Double,
        val provider: String,
        val accuracyMeters: Float
    ) : LocationDetectionResult()

    data class PermissionNeeded(val message: String) : LocationDetectionResult()
    data class ProviderDisabled(val message: String) : LocationDetectionResult()
    data class Error(val message: String) : LocationDetectionResult()
}

/**
 * Sınıflandırmadan bağımsız ham koordinat + serbest adres tespit sonucu.
 */
sealed class RawLocationResult {
    data class Success(
        val latitude: Double,
        val longitude: Double,
        val accuracyMeters: Float,
        val provider: String,
        val addressLabel: String,
        val cityLabel: String,
        val districtLabel: String,
        val neighborhoodLabel: String
    ) : RawLocationResult()

    data class PermissionNeeded(val message: String) : RawLocationResult()
    data class ProviderDisabled(val message: String) : RawLocationResult()
    data class Error(val message: String) : RawLocationResult()
}

/**
 * Otomatik Mevcut Konum Bulma ve Coğrafi Çözümleme Servisi (CurrentLocationProvider).
 *
 * Standart Android LocationManager (GPS_PROVIDER & NETWORK_PROVIDER) ve
 * Geocoder kullanarak harici Google Play Services bağımlılığı olmadan
 * cihazın anlık konumunu tespit eder.
 */
class CurrentLocationProvider {

    companion object {
        private const val LOCATION_TIMEOUT_MS: Long = 7000L
        private const val MAX_ACCURACY_METERS: Float = 100.0f
    }

    /**
     * Konum izinlerinin verilip verilmediğini denetler.
     */
    fun HasLocationPermission(context: Context): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        return fineGranted || coarseGranted
    }

    /**
     * Cihazda GPS veya Şebeke konum servisinin açık olup olmadığını kontrol eder.
     */
    fun IsLocationEnabled(context: Context): Boolean {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        val isGpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        val isNetworkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        return isGpsEnabled || isNetworkEnabled
    }

    /**
     * Cihazın anlık GPS / Ağ konumunu tespit eder ve Geocoder/Hiyerarşi ile çözümler.
     */
    @SuppressLint("MissingPermission")
    suspend fun DetectCurrentLocation(context: Context): LocationDetectionResult = withContext(Dispatchers.IO) {
        if (!HasLocationPermission(context)) {
            return@withContext LocationDetectionResult.PermissionNeeded(
                "Konum tespiti için lütfen konum iznini onaylayın."
            )
        }

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@withContext LocationDetectionResult.Error("Konum yöneticisi servisi başlatılamadı.")

        if (!IsLocationEnabled(context)) {
            return@withContext LocationDetectionResult.ProviderDisabled(
                "Cihazınızda GPS veya Konum servisi kapalı. Lütfen ayarlardan açın."
            )
        }

        var bestLocation: Location? = null

        // 1. Adım: En güncel son bilinen konumu (Last Known Location) kontrol et
        try {
            val gpsLast = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            val networkLast = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)

            bestLocation = when {
                gpsLast != null && networkLast != null -> {
                    if (gpsLast.time >= networkLast.time) gpsLast else networkLast
                }
                gpsLast != null -> gpsLast
                else -> networkLast
            }
        } catch (securityException: SecurityException) {
            return@withContext LocationDetectionResult.PermissionNeeded("Konum erişim izni kısıtlandı.")
        } catch (exception: Exception) {
            // Son bilinen konum alınamadıysa canlı dinleme ile devam et
        }

        // 2. Adım: Son bilinen konum yoksa veya eskiyse (5 dakikadan eski) canlı sinyal bekle
        val isLocationRecent = bestLocation != null && (System.currentTimeMillis() - bestLocation.time < 300_000L)

        if (!isLocationRecent) {
            val liveLocation = RequestSingleLocationUpdate(context, locationManager)
            if (liveLocation != null) {
                bestLocation = liveLocation
            }
        }

        val resolvedLocation = bestLocation ?: return@withContext LocationDetectionResult.Error(
            "GPS uydularından veya baz istasyonundan canlı konum sinyali alınamadı."
        )

        // 3. Adım: Koordinatları (Latitude, Longitude) Geocoder ve Hiyerarşi ile Adrese Çevir
        val geoResult = ResolveCoordinatesToGeoLocation(
            context = context,
            latitude = resolvedLocation.latitude,
            longitude = resolvedLocation.longitude
        )

        LocationDetectionResult.Success(
            location = geoResult,
            latitude = resolvedLocation.latitude,
            longitude = resolvedLocation.longitude,
            provider = resolvedLocation.provider ?: "GPS",
            accuracyMeters = if (resolvedLocation.hasAccuracy()) resolvedLocation.accuracy else 5.0f
        )
    }

    /**
     * İl/ilçe/mahalle hiyerarşisine sıkıştırmadan cihazın gerçek GPS/Ağ koordinatını ve
     * mümkünse serbest adres bilgisini döndürür. Harita ekranı için kullanılır.
     */
    @SuppressLint("MissingPermission")
    suspend fun DetectRawCoordinates(context: Context): RawLocationResult = withContext(Dispatchers.IO) {
        if (!HasLocationPermission(context)) {
            return@withContext RawLocationResult.PermissionNeeded(
                "Harita konum tespiti için lütfen konum iznini onaylayın."
            )
        }

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@withContext RawLocationResult.Error("Konum yöneticisi servisi başlatılamadı.")

        if (!IsLocationEnabled(context)) {
            return@withContext RawLocationResult.ProviderDisabled(
                "Cihazınızda GPS / Konum servisi kapalı. Lütfen konum ayarını açın."
            )
        }

        // Önce canlı GPS/Ağ güncellemesi dene (eski önbelleğe takılmamak için), zaman aşımında lastKnown kullan
        var resolvedLocation = RequestSingleLocationUpdate(context, locationManager)

        if (resolvedLocation == null) {
            try {
                val candidates = listOfNotNull(
                    locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER),
                    locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER),
                    locationManager.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
                )
                resolvedLocation = candidates.maxByOrNull { it.time }
            } catch (_: SecurityException) {
                return@withContext RawLocationResult.PermissionNeeded("Konum erişim izni kısıtlandı.")
            } catch (_: Exception) {
                // Devam
            }
        }

        val finalLocation = resolvedLocation ?: return@withContext RawLocationResult.Error(
            "GPS veya ağ konum sinyali alınamadı. Açık alanda tekrar deneyin."
        )

        val resolvedAddress = ResolveFreeformAddress(
            context = context,
            latitude = finalLocation.latitude,
            longitude = finalLocation.longitude
        )

        RawLocationResult.Success(
            latitude = finalLocation.latitude,
            longitude = finalLocation.longitude,
            accuracyMeters = if (finalLocation.hasAccuracy()) finalLocation.accuracy else 10.0f,
            provider = finalLocation.provider ?: "GPS",
            addressLabel = resolvedAddress.fullAddress,
            cityLabel = resolvedAddress.city,
            districtLabel = resolvedAddress.district,
            neighborhoodLabel = resolvedAddress.neighborhood
        )
    }

    data class FreeformAddress(
        val fullAddress: String,
        val city: String,
        val district: String,
        val neighborhood: String
    )

    /**
     * Koordinatı herhangi bir 5-il listesine kısıtlamadan gerçek açık adrese çevirir.
     */
    fun ResolveFreeformAddress(
        context: Context,
        latitude: Double,
        longitude: Double
    ): FreeformAddress {
        try {
            val geocoder = Geocoder(context, Locale("tr", "TR"))
            @Suppress("DEPRECATION")
            val addressList = geocoder.getFromLocation(latitude, longitude, 1)
            if (!addressList.isNullOrEmpty()) {
                val address = addressList[0]
                val city = address.adminArea?.trim().orEmpty()
                val district = (address.subAdminArea ?: address.locality)?.trim().orEmpty()
                val neighborhood = (address.subLocality ?: address.thoroughfare)?.trim().orEmpty()
                val parts = listOf(neighborhood, district, city).filter { it.isNotBlank() }.distinct()
                val full = if (parts.isNotEmpty()) {
                    parts.joinToString(", ")
                } else {
                    address.getAddressLine(0) ?: "${"%.4f".format(latitude)}, ${"%.4f".format(longitude)}"
                }
                return FreeformAddress(
                    fullAddress = full,
                    city = city.ifBlank { "Konum" },
                    district = district.ifBlank { "Merkez" },
                    neighborhood = neighborhood.ifBlank { "GPS" }
                )
            }
        } catch (_: Exception) {
            // Android Geocoder başarısız olursa çağıran Nominatim ile zenginleştirebilir
        }

        val fallbackCoords = "${"%.4f".format(latitude)}°K, ${"%.4f".format(longitude)}°D"
        return FreeformAddress(
            fullAddress = fallbackCoords,
            city = "Harita",
            district = "Koordinat",
            neighborhood = fallbackCoords
        )
    }

    /**
     * Tek seferlik canlı konum dinleyicisi başlatır (Zaman aşımlı).
     */
    @SuppressLint("MissingPermission")
    private suspend fun RequestSingleLocationUpdate(
        context: Context,
        locationManager: LocationManager
    ): Location? = withTimeoutOrNull(LOCATION_TIMEOUT_MS) {
        suspendCancellableCoroutine { continuation ->
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    try {
                        locationManager.removeUpdates(this)
                    } catch (ignored: Exception) {}
                    if (continuation.isActive) {
                        continuation.resume(location)
                    }
                }

                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }

            try {
                val hasGps = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
                val hasNetwork = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)

                if (hasGps) {
                    locationManager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        0L,
                        0f,
                        listener,
                        Looper.getMainLooper()
                    )
                }

                if (hasNetwork) {
                    locationManager.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER,
                        0L,
                        0f,
                        listener,
                        Looper.getMainLooper()
                    )
                }

                continuation.invokeOnCancellation {
                    try {
                        locationManager.removeUpdates(listener)
                    } catch (ignored: Exception) {}
                }
            } catch (exception: Exception) {
                if (continuation.isActive) {
                    continuation.resume(null)
                }
            }
        }
    }

    /**
     * Enlem ve Boylam koordinatlarını İl, İlçe ve Mahalle modeline çevirir.
     */
    private fun ResolveCoordinatesToGeoLocation(
        context: Context,
        latitude: Double,
        longitude: Double
    ): GeoLocation {
        // Önce Android Geocoder ile ters coğrafi çözümleme (Reverse Geocoding) dene
        try {
            val geocoder = Geocoder(context, Locale("tr", "TR"))
            @Suppress("DEPRECATION")
            val addressList = geocoder.getFromLocation(latitude, longitude, 1)

            if (!addressList.isNullOrEmpty()) {
                val address = addressList[0]
                val adminArea = address.adminArea // İl (örn: İstanbul)
                val subAdminArea = address.subAdminArea ?: address.locality // İlçe (örn: Kadıköy)
                val subLocality = address.subLocality ?: address.thoroughfare // Mahalle/Semt (örn: Moda)

                // Tespit edilen ili hiyerarşik veri setimizle eşleştir
                val matchedProvince = LocationHierarchy.GetProvinces().firstOrNull { province ->
                    adminArea?.contains(province, ignoreCase = true) == true
                }

                if (matchedProvince != null) {
                    val districts = LocationHierarchy.GetDistricts(matchedProvince)
                    val matchedDistrict = districts.firstOrNull { district ->
                        subAdminArea?.contains(district, ignoreCase = true) == true ||
                                address.locality?.contains(district, ignoreCase = true) == true
                    } ?: districts.firstOrNull() ?: "Merkez"

                    val neighborhoods = LocationHierarchy.GetNeighborhoods(matchedProvince, matchedDistrict)
                    val matchedNeighborhood = neighborhoods.firstOrNull { neighborhood ->
                        subLocality?.contains(neighborhood, ignoreCase = true) == true
                    } ?: subLocality?.trim()?.ifEmpty { null } ?: neighborhoods.firstOrNull() ?: "Merkez"

                    return GeoLocation(
                        province = matchedProvince,
                        district = matchedDistrict,
                        neighborhood = matchedNeighborhood,
                        latitude = latitude,
                        longitude = longitude
                    )
                }
            }
        } catch (exception: Exception) {
            // Geocoder çevrimdışı veya hata verdiyse en yakın koordinat merkezini hesapla
        }

        // Geocoder bulunamadıysa koordinat mesafesine göre en yakın il ve ilçeyi bağla
        return LocationHierarchy.FindNearestLocation(latitude, longitude)
    }
}
