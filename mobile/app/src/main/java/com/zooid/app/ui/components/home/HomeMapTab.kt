package com.zooid.app.ui.components.home

import android.content.ClipData
import android.content.ClipboardManager
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.zooid.app.R
import com.zooid.app.data.api.ApiLinkedAnimalSnapshot
import com.zooid.app.data.api.ApiMapFocusPoint
import com.zooid.app.data.api.ApiMapPointReplyItem
import com.zooid.app.data.api.ApiNearbyInstitutionItem
import com.zooid.app.data.api.NetworkResult
import com.zooid.app.data.api.ZooIdApiClient
import com.zooid.app.data.image.ImageProcessingHelpers
import com.zooid.app.data.location.CurrentLocationProvider
import com.zooid.app.data.location.MapPlaceSearchResult
import com.zooid.app.data.location.NominatimGeocodingService
import com.zooid.app.data.location.RawLocationResult
import com.zooid.app.data.model.AnimalRecord
import com.zooid.app.data.model.GeoLocation
import com.zooid.app.ui.components.AnimalAdaptivePhotoCell
import com.zooid.app.ui.components.AnimalPassportDetailModal
import com.zooid.app.ui.components.AnimalPhotoStrip
import com.zooid.app.ui.components.AnimalThumbnailImage
import com.zooid.app.ui.components.MabisLiquidGlassBorderBrush
import com.zooid.app.ui.components.mabisTactilePress
import com.zooid.app.ui.theme.BorderSubtle
import com.zooid.app.ui.theme.MabisCardSubtle
import com.zooid.app.ui.theme.MabisCardSurface
import com.zooid.app.ui.theme.MabisCyanSecondary
import com.zooid.app.ui.theme.MabisDarkBackground
import com.zooid.app.ui.theme.MabisGreenPrimary
import com.zooid.app.ui.theme.TextPrimary
import com.zooid.app.ui.theme.TextPure
import com.zooid.app.ui.theme.TextSecondary
import com.zooid.app.ui.theme.TextTertiary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import java.io.File
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.math.roundToInt

private const val DEFAULT_MAP_LATITUDE = 39.9208
private const val DEFAULT_MAP_LONGITUDE = 32.8541
private const val DEFAULT_MAP_ZOOM = 13.5
private const val SELECTED_PIN_ZOOM = 15.5
private const val ANIMATION_SPEED_MS = 750L

private enum class MapLayerStyle(val label: String) {
    STREET("Sokak"),
    DARK("Karanlık"),
    SATELLITE("Uydu")
}

private data class DroppedMapPin(
    val latitude: Double,
    val longitude: Double,
    val addressTitle: String,
    val addressSubtitle: String,
    val city: String,
    val district: String,
    val neighborhood: String
)

/**
 * Açık, ücretsiz ve API anahtarı gerektirmeyen OpenStreetMap sokak haritası katmanı.
 */
private val MABIS_OSM_STREET_TILE_SOURCE: OnlineTileSourceBase = XYTileSource(
    "MabisOsmStreet",
    1,
    19,
    256,
    ".png",
    arrayOf("https://tile.openstreetmap.org/"),
    "© OpenStreetMap contributors"
)

/**
 * Gece (Karanlık) harita modu için koyu antrasit/turkuaz renk dönüşüm matrisi (sıfır API key, tüm Türkçe etiketler görünür).
 */
private val DARK_MAP_COLOR_FILTER: ColorMatrixColorFilter by lazy {
    val invertMatrix = ColorMatrix(
        floatArrayOf(
            -0.88f, 0f, 0f, 0f, 232f,
            0f, -0.84f, 0f, 0f, 238f,
            0f, 0f, -0.80f, 0f, 240f,
            0f, 0f, 0f, 1f, 0f
        )
    )
    ColorMatrixColorFilter(invertMatrix)
}

private val ESRI_SATELLITE_TILE_SOURCE: OnlineTileSourceBase = object : OnlineTileSourceBase(
    "MabisEsriSatellite",
    1,
    18,
    256,
    ".jpg",
    arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/"),
    "© Esri"
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val zoom = MapTileIndex.getZoom(pMapTileIndex)
        val tileX = MapTileIndex.getX(pMapTileIndex)
        val tileY = MapTileIndex.getY(pMapTileIndex)
        return "$baseUrl$zoom/$tileY/$tileX$mImageFilenameEnding"
    }
}

/**
 * osmdroid yapılandırmasını SharedPreferences, OSM uyumlu User-Agent ve önbellek temizliğiyle başlatır.
 */
private fun InitializeOsmDroidConfig(context: Context) {
    val appContext = context.applicationContext
    val osmPrefs = appContext.getSharedPreferences("mabis_osmdroid_prefs", Context.MODE_PRIVATE)
    val osmConfig = Configuration.getInstance()
    osmConfig.load(appContext, osmPrefs)
    osmConfig.userAgentValue = "ZooID-MABIS-Android/1.0 (${appContext.packageName})"
    osmConfig.tileDownloadThreads = 4
    osmConfig.tileFileSystemThreads = 4
    osmConfig.tileDownloadMaxQueueSize = 40
    osmConfig.cacheMapTileCount = 16
    val baseDir = File(appContext.filesDir, "osmdroid")
    val tileCacheDir = File(appContext.cacheDir, "osmdroid_tiles")
    if (!baseDir.exists()) baseDir.mkdirs()
    if (!tileCacheDir.exists()) tileCacheDir.mkdirs()

    // Önceki sürümden kalmış API-key uyarı PNG önbelleklerini temizle
    try {
        listOf("CartoVoyagerStreet", "CartoDarkMatter").forEach { staleDirName ->
            val staleDir = File(tileCacheDir, staleDirName)
            if (staleDir.exists()) staleDir.deleteRecursively()
        }
    } catch (_: Exception) {
        // Önbellek temizleme hatası haritayı engellemez
    }

    osmConfig.osmdroidBasePath = baseDir
    osmConfig.osmdroidTileCache = tileCacheDir
}

/**
 * Nokta türüne göre harita üzerinde yüksek çözünürlüklü dairesel marker ikonu üretir.
 */
private fun CreateCustomPinDrawable(
    context: Context,
    pointType: String,
    isSelected: Boolean = false,
    tags: List<String> = emptyList()
): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val sizePx = ((if (isSelected) 44f else 36f) * density).toInt()
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val centerCoord = sizePx / 2f

    val resolvedColor = ResolvePinColorForPoint(pointType, tags)
    val (fillColorInt, symbolText, textColorInt) = when (pointType) {
        "municipality" -> Triple(resolvedColor, "B", 0xFFFFFFFF.toInt())
        "vet_clinic" -> Triple(resolvedColor, "+", 0xFF031410.toInt())
        "shelter" -> Triple(resolvedColor, "S", 0xFF031410.toInt())
        "barn" -> Triple(resolvedColor, "A", 0xFF031410.toInt())
        "pasture" -> Triple(resolvedColor, "M", 0xFF031410.toInt())
        "report" -> Triple(resolvedColor, "!", 0xFFFFFFFF.toInt())
        "dropped_pin" -> Triple(resolvedColor, "?", 0xFFFFFFFF.toInt())
        "gps_self" -> Triple(resolvedColor, "", 0xFFFFFFFF.toInt())
        else -> Triple(resolvedColor, "P", 0xFF031410.toInt())
    }

    if (pointType == "gps_self") {
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x4400E5FF
            style = Paint.Style.FILL
        }
        canvas.drawCircle(centerCoord, centerCoord, centerCoord * 0.92f, haloPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawCircle(centerCoord, centerCoord, centerCoord * 0.56f, borderPaint)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColorInt
            style = Paint.Style.FILL
        }
        canvas.drawCircle(centerCoord, centerCoord, centerCoord * 0.40f, dotPaint)
        return BitmapDrawable(context.resources, bitmap)
    }

    // Dış parlama / seçim halkası
    if (isSelected) {
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x99FFFFFF.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 3f * density
        }
        canvas.drawCircle(centerCoord, centerCoord, centerCoord * 0.88f, ringPaint)
    }

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF041C1A.toInt()
        style = Paint.Style.FILL
    }
    canvas.drawCircle(centerCoord, centerCoord, centerCoord * 0.80f, borderPaint)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColorInt
        style = Paint.Style.FILL
    }
    canvas.drawCircle(centerCoord, centerCoord, centerCoord * 0.68f, fillPaint)

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColorInt
        textSize = 14f * density
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val textYOffset = centerCoord - ((textPaint.descent() + textPaint.ascent()) / 2f)
    canvas.drawText(symbolText, centerCoord, textYOffset, textPaint)

    return BitmapDrawable(context.resources, bitmap)
}

/**
 * 3. Sekme: İl/İlçe/Mahalle Sınıflandırmasından Bağımsız Gerçek İnteraktif Harita (osmdroid).
 *
 * Özellikler:
 * - Gerçek OSM / Karanlık / Uydu harita motoru (WebView ve dış CDN yok, önbellekli ve akıcı)
 * - İl/ilçe/mahalle zorlaması olmadan doğrudan canlı GPS koordinatları
 * - Gerçek yer, sokak, kurum ve koordinat araması (OSM Nominatim)
 * - Yarıçap (5 km, 15 km, 50 km, Tümü) ve kategori filtrelemesi + Haversine mesafe hesabı
 * - Haritaya dokunarak pin bırakma, adres çözümleme ve doğrudan koordinata kuruluş/nokta ekleme
 */
@Composable
fun MapTabContent(
    currentLocation: GeoLocation,
    isStray: Boolean,
    isCorporateAccount: Boolean = false,
    isGuestMode: Boolean = false,
    userRegisteredAnimals: List<AnimalRecord> = emptyList(),
    currentUserId: String? = null,
    onOpenLocationModal: () -> Unit = {},
    onOpenReportModal: () -> Unit = {},
    onLocationUpdated: (GeoLocation) -> Unit = {},
    onMapPointCreated: () -> Unit = {}
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    val locationProvider = remember { CurrentLocationProvider() }
    val apiClient = remember { ZooIdApiClient.GetInstance() }

    LaunchedEffect(Unit) {
        InitializeOsmDroidConfig(context)
    }

    // Harita & GPS Durumları (İl/İlçe/Mahalle hiyerarşisinden bağımsız)
    var mapCenterLat by remember {
        mutableDoubleStateOf(currentLocation.latitude ?: DEFAULT_MAP_LATITUDE)
    }
    var mapCenterLon by remember {
        mutableDoubleStateOf(currentLocation.longitude ?: DEFAULT_MAP_LONGITUDE)
    }
    var liveGpsLat by remember { mutableStateOf<Double?>(null) }
    var liveGpsLon by remember { mutableStateOf<Double?>(null) }
    var liveGpsAccuracy by remember { mutableStateOf<Float?>(null) }
    var isDetectingGps by remember { mutableStateOf(false) }
    var centerAddressLabel by remember { mutableStateOf("Canlı Harita Merkezi") }

    // Arama Durumları (Nominatim + Mevcut Noktalar)
    var searchText by remember { mutableStateOf("") }
    var isSearchingPlace by remember { mutableStateOf(false) }
    var placeSearchResults by remember { mutableStateOf<List<MapPlaceSearchResult>>(emptyList()) }

    // Harita Katmanı, Yarıçap (Varsayılan 5 km) ve Çoklu Kategori/Tag Filtreleri
    var selectedLayerStyle by remember { mutableStateOf(MapLayerStyle.STREET) }
    var selectedPointTypes by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedReportTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var onlyPrivateForMyInstitution by remember { mutableStateOf(false) }
    var selectedRadiusKm by remember { mutableStateOf<Double?>(5.0) }
    var isFilterSheetOpen by remember { mutableStateOf(false) }
    var isUploadingReport by remember { mutableStateOf(false) }

    // Sunucudan gelen + Kullanıcının haritaya eklediği noktalar
    var serverPoints by remember { mutableStateOf<List<ApiMapFocusPoint>>(emptyList()) }
    var userAddedPoints by remember { mutableStateOf<List<ApiMapFocusPoint>>(emptyList()) }
    var isLoadingPoints by remember { mutableStateOf(false) }
    var apiOfflineNotice by remember { mutableStateOf(false) }
    var latestLoadRequestNonce by remember { mutableStateOf(0) }
    var hasFinishedInitialGpsCheck by remember { mutableStateOf(false) }

    // Seçilen Nokta / Haritada Dokunulan Pin / Liste Çekmecesi / Ekleme Modalı
    var selectedPointDetail by remember { mutableStateOf<ApiMapFocusPoint?>(null) }
    var droppedPin by remember { mutableStateOf<DroppedMapPin?>(null) }
    var showPointsDrawer by remember { mutableStateOf(false) }
    var showAddPointModal by remember { mutableStateOf(false) }

    // Harita programatik kamera komutu (her tetiklendiğinde sayaç artar)
    var cameraTargetPoint by remember { mutableStateOf<Pair<GeoPoint, Double>?>(null) }
    var cameraMoveNonce by remember { mutableStateOf(0) }
    var osmMapViewRef by remember { mutableStateOf<MapView?>(null) }

    // Sunucudan tüm noktaları koordinat/yarıçap bazlı getir (yarış durumu korumalı)
    val loadMapPoints = { centerLat: Double, centerLon: Double, radiusValue: Double? ->
        val requestNonce = ++latestLoadRequestNonce
        coroutineScope.launch {
            isLoadingPoints = true
            val result = apiClient.GetMapFocusPoints(
                species = null,
                province = null,
                district = null,
                pointType = null,
                latitude = centerLat,
                longitude = centerLon,
                radiusKm = radiusValue,
                searchQuery = null
            )
            if (requestNonce == latestLoadRequestNonce) {
                when (result) {
                    is NetworkResult.Success -> {
                        serverPoints = result.data
                        apiOfflineNotice = false
                    }
                    else -> {
                        apiOfflineNotice = true
                    }
                }
                isLoadingPoints = false
            }
        }
    }

    // GPS ile gerçek koordinatı tespit et (5 il sınırı olmadan)
    val detectRealGpsLocation = { centerMapOnFind: Boolean ->
        coroutineScope.launch {
            isDetectingGps = true
            when (val gpsResult = locationProvider.DetectRawCoordinates(context)) {
                is RawLocationResult.Success -> {
                    liveGpsLat = gpsResult.latitude
                    liveGpsLon = gpsResult.longitude
                    liveGpsAccuracy = gpsResult.accuracyMeters
                    centerAddressLabel = gpsResult.addressLabel
                    if (centerMapOnFind) {
                        mapCenterLat = gpsResult.latitude
                        mapCenterLon = gpsResult.longitude
                        cameraTargetPoint = Pair(GeoPoint(gpsResult.latitude, gpsResult.longitude), SELECTED_PIN_ZOOM)
                        cameraMoveNonce++
                        loadMapPoints(gpsResult.latitude, gpsResult.longitude, selectedRadiusKm)
                    }
                    onLocationUpdated(
                        GeoLocation(
                            province = gpsResult.cityLabel,
                            district = gpsResult.districtLabel,
                            neighborhood = gpsResult.neighborhoodLabel,
                            latitude = gpsResult.latitude,
                            longitude = gpsResult.longitude
                        )
                    )
                }
                is RawLocationResult.ProviderDisabled -> {
                    if (centerMapOnFind) {
                        loadMapPoints(mapCenterLat, mapCenterLon, selectedRadiusKm)
                        Toast.makeText(context, gpsResult.message, Toast.LENGTH_LONG).show()
                    }
                }
                is RawLocationResult.Error -> {
                    if (centerMapOnFind) {
                        loadMapPoints(mapCenterLat, mapCenterLon, selectedRadiusKm)
                        Toast.makeText(context, gpsResult.message, Toast.LENGTH_SHORT).show()
                    }
                }
                is RawLocationResult.PermissionNeeded -> {
                    // İzin launcher üzerinden yönetilir
                }
            }
            hasFinishedInitialGpsCheck = true
            isDetectingGps = false
        }
    }

    var hasLocationPermissionState by remember {
        mutableStateOf(locationProvider.HasLocationPermission(context))
    }
    var hasAutoPromptedPermission by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissionsMap ->
        val fineGranted = permissionsMap[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissionsMap[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermissionState = fineGranted || coarseGranted
        if (hasLocationPermissionState) {
            detectRealGpsLocation(true)
        } else {
            Toast.makeText(
                context,
                "Konum izni verilmedi. Haritayı kaydırarak veya yer arayarak kullanabilirsiniz.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val triggerGpsButtonClick = {
        val currentlyGranted = locationProvider.HasLocationPermission(context)
        hasLocationPermissionState = currentlyGranted
        if (!currentlyGranted) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } else {
            detectRealGpsLocation(true)
        }
    }

    // İlk açılışta: izin varsa gerçek GPS'i bul, yoksa otomatik konum izni iste
    LaunchedEffect(Unit) {
        val grantedNow = locationProvider.HasLocationPermission(context)
        hasLocationPermissionState = grantedNow
        if (grantedNow) {
            detectRealGpsLocation(true)
        } else {
            loadMapPoints(mapCenterLat, mapCenterLon, selectedRadiusKm)
            hasFinishedInitialGpsCheck = true
            if (!hasAutoPromptedPermission) {
                hasAutoPromptedPermission = true
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        }
    }

    // Yarıçap değişince (ilk GPS çözümlemesi tamamlandıktan sonra) canlı merkez etrafında yeniden çek
    LaunchedEffect(selectedRadiusKm) {
        if (!hasFinishedInitialGpsCheck) return@LaunchedEffect
        val targetQueryLat = liveGpsLat ?: mapCenterLat
        val targetQueryLon = liveGpsLon ?: mapCenterLon
        loadMapPoints(targetQueryLat, targetQueryLon, selectedRadiusKm)
    }

    // Tüm birleşik noktalar (sunucu + kullanıcının ekledikleri), mesafeye göre sıralı
    val referenceLat = liveGpsLat ?: mapCenterLat
    val referenceLon = liveGpsLon ?: mapCenterLon

    val combinedSortedPoints = remember(
        serverPoints,
        userAddedPoints,
        selectedPointTypes,
        selectedReportTags,
        onlyPrivateForMyInstitution,
        selectedRadiusKm,
        referenceLat,
        referenceLon
    ) {
        val mergedById = LinkedHashMap<String, ApiMapFocusPoint>()
        (serverPoints + userAddedPoints).forEach { point ->
            mergedById[point.id] = point
        }
        val withDistances = mergedById.values.map { point ->
            val computedKm = NominatimGeocodingService.CalculateHaversineDistanceKm(
                referenceLat,
                referenceLon,
                point.latitude,
                point.longitude
            )
            point.copy(distanceKm = computedKm)
        }
        FilterMapPointsCombined(
            points = withDistances,
            selectedCorporateTypes = selectedPointTypes,
            selectedReportTags = selectedReportTags,
            onlyPrivateForMyInstitution = onlyPrivateForMyInstitution,
            selectedRadiusKm = selectedRadiusKm
        ).sortedBy { it.distanceKm ?: Double.MAX_VALUE }
    }
    val activeFilterCount = CountActiveMapFilters(
        selectedCorporateTypes = selectedPointTypes,
        selectedReportTags = selectedReportTags,
        onlyPrivateForMyInstitution = onlyPrivateForMyInstitution,
        selectedRadiusKm = selectedRadiusKm
    )

    // Haritaya dokunulduğunda adres çözümle
    val handleMapPinDropped: (Double, Double) -> Unit = { droppedLat, droppedLon ->
        selectedPointDetail = null
        val instantAddress = locationProvider.ResolveFreeformAddress(context, droppedLat, droppedLon)
        droppedPin = DroppedMapPin(
            latitude = droppedLat,
            longitude = droppedLon,
            addressTitle = instantAddress.neighborhood,
            addressSubtitle = instantAddress.fullAddress,
            city = instantAddress.city,
            district = instantAddress.district,
            neighborhood = instantAddress.neighborhood
        )
        coroutineScope.launch {
            val nominatimResult = NominatimGeocodingService.ReverseGeocode(droppedLat, droppedLon)
            if (nominatimResult != null) {
                droppedPin = DroppedMapPin(
                    latitude = droppedLat,
                    longitude = droppedLon,
                    addressTitle = nominatimResult.primaryTitle,
                    addressSubtitle = nominatimResult.displayName,
                    city = nominatimResult.city,
                    district = nominatimResult.district,
                    neighborhood = nominatimResult.neighborhood
                )
            }
        }
    }

    // Yer/Adres Arama Tetikleyici
    val executePlaceSearch = {
        focusManager.clearFocus()
        if (searchText.isNotBlank()) {
            coroutineScope.launch {
                isSearchingPlace = true
                placeSearchResults = NominatimGeocodingService.SearchPlaces(searchText)
                isSearchingPlace = false
                if (placeSearchResults.isEmpty()) {
                    Toast.makeText(
                        context,
                        "Haritada eşleşen yer bulunamadı. Koordinat (ör: 39.92, 32.85) de yazabilirsiniz.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    // =========================================================================
    // TAM EKRAN HARİTA DÜZENİ (Harita ekranın tamamını kaplar; yüzen tek filtre sembolü)
    // =========================================================================
    val activePin = droppedPin
    val activePoint = selectedPointDetail
    val isBottomOverlayVisible = activePin != null || activePoint != null || showPointsDrawer

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MabisDarkBackground)
            .clipToBounds()
    ) {
        // 1. TAM ALAN NATIVE OSMDROID HARİTA
        NativeOsmMapCanvas(
            initialLatitude = mapCenterLat,
            initialLongitude = mapCenterLon,
            liveGpsLatitude = liveGpsLat,
            liveGpsLongitude = liveGpsLon,
            layerStyle = selectedLayerStyle,
            radiusKm = selectedRadiusKm,
            points = combinedSortedPoints,
            selectedPointId = selectedPointDetail?.id,
            droppedPin = droppedPin,
            cameraTargetPoint = cameraTargetPoint,
            cameraMoveNonce = cameraMoveNonce,
            onMapViewReady = { osmMapViewRef = it },
            onCenterChanged = { newLat, newLon ->
                mapCenterLat = newLat
                mapCenterLon = newLon
            },
            onMarkerSelected = { point ->
                droppedPin = null
                selectedPointDetail = point
            },
            onMapEmptyTapped = { tappedLat, tappedLon ->
                handleMapPinDropped(tappedLat, tappedLon)
            }
        )

        // 2. ÜST YÜZEN İNCE ARAMA ÇUBUĞU + TEK MODERN FİLTRE SEMBOLÜ
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .zIndex(3f)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xE0061B20))
                        .border(
                            width = 1.dp,
                            color = if (searchText.isNotEmpty()) MabisCyanSecondary else Color(0x5500E5FF),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Ara",
                        tint = MabisCyanSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchText.isEmpty()) {
                            Text(
                                text = "Yer, adres veya koordinat ara...",
                                fontSize = 12.sp,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchText,
                            onValueChange = { newValue ->
                                searchText = newValue
                                if (newValue.isBlank()) {
                                    placeSearchResults = emptyList()
                                }
                            },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = TextPure,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Normal
                            ),
                            cursorBrush = SolidColor(MabisCyanSecondary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { executePlaceSearch() }),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    when {
                        isSearchingPlace -> {
                            CircularProgressIndicator(
                                color = MabisCyanSecondary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        searchText.isNotEmpty() -> {
                            IconButton(
                                onClick = {
                                    searchText = ""
                                    placeSearchResults = emptyList()
                                },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Temizle",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                }

                // Tek Modern Filtre Sembol Butonu (Rozetli)
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (activeFilterCount > 0) MabisGreenPrimary.copy(alpha = 0.28f) else Color(0xE0061B20)
                        )
                        .border(
                            1.2.dp,
                            if (activeFilterCount > 0) MabisGreenPrimary else Color(0x6600E5FF),
                            RoundedCornerShape(16.dp)
                        )
                        .mabisTactilePress { isFilterSheetOpen = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Harita Filtreleri",
                        tint = if (activeFilterCount > 0) MabisGreenPrimary else MabisCyanSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    if (activeFilterCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(MabisGreenPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$activeFilterCount",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF031410)
                            )
                        }
                    }

                }
            }

            // Arama Sonuç Önerileri Açılır Listesi
            AnimatedVisibility(visible = placeSearchResults.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xF00A2125)),
                    border = BorderStroke(1.dp, MabisCyanSecondary.copy(alpha = 0.5f))
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                    ) {
                        items(placeSearchResults) { placeItem ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .mabisTactilePress(pressedScale = 0.985f) {
                                        placeSearchResults = emptyList()
                                        focusManager.clearFocus()
                                        mapCenterLat = placeItem.latitude
                                        mapCenterLon = placeItem.longitude
                                        centerAddressLabel = placeItem.primaryTitle
                                        cameraTargetPoint = Pair(
                                            GeoPoint(placeItem.latitude, placeItem.longitude),
                                            SELECTED_PIN_ZOOM
                                        )
                                        cameraMoveNonce++
                                        droppedPin = DroppedMapPin(
                                            latitude = placeItem.latitude,
                                            longitude = placeItem.longitude,
                                            addressTitle = placeItem.primaryTitle,
                                            addressSubtitle = placeItem.displayName,
                                            city = placeItem.city,
                                            district = placeItem.district,
                                            neighborhood = placeItem.neighborhood
                                        )
                                        loadMapPoints(placeItem.latitude, placeItem.longitude, selectedRadiusKm)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = MabisGreenPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = placeItem.primaryTitle,
                                        color = TextPure,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = placeItem.subtitle,
                                        color = TextSecondary,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            HorizontalDivider(color = BorderSubtle, thickness = 0.5.dp)
                        }
                    }

                }
            }

            if (apiOfflineNotice) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xE62E1400))
                        .border(1.dp, Color(0xAAFF9100), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sunucu bağlantısı kurulamadı • Kurumlar ve ihbarlar yüklenemedi.",
                        fontSize = 9.5.sp,
                        color = Color(0xFFFFD180),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color(0xFFFF9100))
                            .mabisTactilePress {
                                loadMapPoints(liveGpsLat ?: mapCenterLat, liveGpsLon ?: mapCenterLon, selectedRadiusKm)
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Yeniden Dene",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF031410)
                        )
                    }
                }
            }

            if (!hasLocationPermissionState) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xDD1F1400))
                        .border(1.dp, Color(0x88FF9100), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Konum izni kapalı • Yakını görmek için izin verin.",
                        fontSize = 9.5.sp,
                        color = Color(0xFFFFD180),
                        modifier = Modifier.weight(1f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(Color(0xFFFF9100))
                                .mabisTactilePress { triggerGpsButtonClick() }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "İzin Ver",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF031410)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .border(1.dp, Color(0xAAFF9100), RoundedCornerShape(7.dp))
                                .mabisTactilePress {
                                    com.zooid.app.ExternalActivityTracker.isExpectingExternalResult = true
                                    val settingsIntent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null)
                                    )
                                    context.startActivity(settingsIntent)
                                }
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Ayarlar",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFFFD180)
                            )
                        }
                    }

                }
            }
        }

        // 3. SOL ALT: AKTİF SAYI & YENİLE HAPLARI (Kart açıkken gizlenir)
        if (!isBottomOverlayVisible) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .zIndex(2f)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xE0041417))
                        .border(1.dp, MabisCyanSecondary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .mabisTactilePress { showPointsDrawer = true }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "${combinedSortedPoints.size} Nokta",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MabisCyanSecondary
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0xE0041417))
                        .border(1.dp, BorderSubtle, CircleShape)
                        .mabisTactilePress {
                            loadMapPoints(liveGpsLat ?: mapCenterLat, liveGpsLon ?: mapCenterLon, selectedRadiusKm)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoadingPoints) {
                        CircularProgressIndicator(
                            color = MabisGreenPrimary,
                            strokeWidth = 1.8.dp,
                            modifier = Modifier.size(14.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Bu Alanda Ara",
                            tint = MabisGreenPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // 4. SAĞ ALT: KOMPAKT ZOOM, GPS VE + BİLDİRİM BUTONLARI
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .zIndex(2f)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
                horizontalAlignment = Alignment.End
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0xE0041417))
                        .border(1.dp, MabisGreenPrimary.copy(alpha = 0.55f), CircleShape)
                        .mabisTactilePress { osmMapViewRef?.controller?.zoomIn() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("+", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MabisGreenPrimary)
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0xE0041417))
                        .border(1.dp, MabisGreenPrimary.copy(alpha = 0.55f), CircleShape)
                        .mabisTactilePress { osmMapViewRef?.controller?.zoomOut() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("-", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MabisGreenPrimary)
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xE0041417))
                        .border(1.2.dp, MabisCyanSecondary, CircleShape)
                        .mabisTactilePress { triggerGpsButtonClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_ui_gps),
                        contentDescription = "Konumuma Git",
                        tint = MabisCyanSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.horizontalGradient(listOf(MabisGreenPrimary, MabisCyanSecondary))
                        )
                        .border(1.dp, MabisLiquidGlassBorderBrush, RoundedCornerShape(18.dp))
                        .mabisTactilePress { showAddPointModal = true }
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Nokta Ekle",
                            tint = Color(0xFF031410),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isCorporateAccount) "Nokta Ekle" else "Bildirim Ekle",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF031410)
                        )
                    }
                }
            }
        }

        // 5. ALT ETKİLEŞİM KARTI (Yüzen katman)
        AnimatedVisibility(
            visible = isBottomOverlayVisible,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .zIndex(4f),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xF5061619))
                    .border(1.dp, BorderSubtle)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                when {
                    activePin != null -> {
                        DroppedPinActionCard(
                            pin = activePin,
                            isCorporateAccount = isCorporateAccount,
                            onDismiss = { droppedPin = null },
                            onCenterSearchHere = {
                                mapCenterLat = activePin.latitude
                                mapCenterLon = activePin.longitude
                                centerAddressLabel = activePin.addressTitle
                                loadMapPoints(activePin.latitude, activePin.longitude, selectedRadiusKm)
                            },
                            onOpenNavigation = {
                                OpenExternalDirections(
                                    context = context,
                                    latitude = activePin.latitude,
                                    longitude = activePin.longitude,
                                    label = activePin.addressTitle
                                )
                            },
                            onAddOrganizationHere = { showAddPointModal = true }
                        )
                    }
                    activePoint != null -> {
                        SelectedFocusPointCard(
                            point = activePoint,
                            isCorporateAccount = isCorporateAccount && !isGuestMode,
                            apiClient = apiClient,
                            onClose = { selectedPointDetail = null },
                            onCenterMap = {
                                cameraTargetPoint = Pair(
                                    GeoPoint(activePoint.latitude, activePoint.longitude),
                                    SELECTED_PIN_ZOOM
                                )
                                cameraMoveNonce++
                            },
                            onOpenNavigation = {
                                OpenExternalDirections(
                                    context = context,
                                    latitude = activePoint.latitude,
                                    longitude = activePoint.longitude,
                                    label = activePoint.title
                                )
                            }
                        )
                    }
                    showPointsDrawer -> {
                        NearbyPointsListPanel(
                            points = combinedSortedPoints,
                            apiOfflineNotice = apiOfflineNotice,
                            onPointClick = { clickedPoint ->
                                selectedPointDetail = clickedPoint
                                showPointsDrawer = false
                                cameraTargetPoint = Pair(
                                    GeoPoint(clickedPoint.latitude, clickedPoint.longitude),
                                    SELECTED_PIN_ZOOM
                                )
                                cameraMoveNonce++
                            },
                            onRetryLoad = {
                                loadMapPoints(mapCenterLat, mapCenterLon, selectedRadiusKm)
                            },
                            onAddNewPoint = {
                                showPointsDrawer = false
                                showAddPointModal = true
                            }
                        )
                    }
                }
            }
        }
    }

    // MODERN FİLTRE BOTTOM SHEET (Yarıçap + Çoklu Taglar + Kurumsal Türler + Katman)
    MapFilterBottomSheet(
        isOpen = isFilterSheetOpen,
        isCorporateAccount = isCorporateAccount,
        isGuestMode = isGuestMode,
        selectedRadiusKm = selectedRadiusKm,
        selectedCorporateTypes = selectedPointTypes,
        selectedReportTags = selectedReportTags,
        onlyPrivateForMyInstitution = onlyPrivateForMyInstitution,
        selectedLayerStyleLabel = selectedLayerStyle.label,
        layerOptions = MapLayerStyle.entries.map { entry -> entry.label },
        resultCount = combinedSortedPoints.size,
        onRadiusSelected = { newRadius -> selectedRadiusKm = newRadius },
        onToggleCorporateType = { typeKey ->
            selectedPointTypes = if (typeKey in selectedPointTypes) {
                selectedPointTypes - typeKey
            } else {
                selectedPointTypes + typeKey
            }
        },
        onToggleReportTag = { tagKey ->
            selectedReportTags = if (tagKey in selectedReportTags) {
                selectedReportTags - tagKey
            } else {
                selectedReportTags + tagKey
            }
        },
        onToggleOnlyPrivate = { onlyPrivateForMyInstitution = !onlyPrivateForMyInstitution },
        onLayerSelected = { chosenLabel ->
            MapLayerStyle.entries.firstOrNull { entry -> entry.label == chosenLabel }?.let { matched ->
                selectedLayerStyle = matched
            }
        },
        onResetAll = {
            selectedRadiusKm = 5.0
            selectedPointTypes = emptySet()
            selectedReportTags = emptySet()
            onlyPrivateForMyInstitution = false
            selectedLayerStyle = MapLayerStyle.STREET
        },
        onDismiss = { isFilterSheetOpen = false }
    )

    // 4. HARİTAYA YENİ NOKTA / KURULUŞ EKLEME DİALOGU
    if (showAddPointModal) {
        val targetLat = droppedPin?.latitude ?: mapCenterLat
        val targetLon = droppedPin?.longitude ?: mapCenterLon
        val targetCity = droppedPin?.city ?: "Harita"
        val targetDistrict = droppedPin?.district ?: "Merkez"
        val targetNeighborhood = droppedPin?.neighborhood ?: "${"%.4f".format(targetLat)}, ${"%.4f".format(targetLon)}"

        AddMapOrganizationDialog(
            latitude = targetLat,
            longitude = targetLon,
            resolvedAddress = droppedPin?.addressSubtitle ?: centerAddressLabel,
            isStrayDefault = isStray,
            isCorporateAccount = isCorporateAccount,
            userRegisteredAnimals = if (isGuestMode) emptyList() else userRegisteredAnimals,
            isSubmitting = isUploadingReport,
            apiClient = apiClient,
            onDismiss = { if (!isUploadingReport) showAddPointModal = false },
            onSavePoint = { title, pointType, species, animalCount, details, visibility, targetFacilityId, targetFacilityIds, targetInstitutionName, durationHours, selectedTags, attachedPhotoFile, linkedAnimal ->
                coroutineScope.launch {
                    isUploadingReport = true
                    var uploadedImageUrl: String? = null
                    if (attachedPhotoFile != null && attachedPhotoFile.exists()) {
                        when (val uploadRes = apiClient.UploadMapPointImage(attachedPhotoFile)) {
                            is NetworkResult.Success -> {
                                uploadedImageUrl = uploadRes.data
                            }
                            is NetworkResult.Error -> {
                                isUploadingReport = false
                                Toast.makeText(context, "Fotoğraf yüklenemedi: ${uploadRes.errorMessage}", Toast.LENGTH_LONG).show()
                                return@launch
                            }
                            is NetworkResult.Failure -> {
                                isUploadingReport = false
                                Toast.makeText(
                                    context,
                                    "Fotoğraf yüklenirken bağlantı hatası (${uploadRes.exception.localizedMessage ?: "Sunucuya ulaşılamadı"}).",
                                    Toast.LENGTH_LONG
                                ).show()
                                return@launch
                            }
                        }
                    }

                    var builtLinkedSnapshot: ApiLinkedAnimalSnapshot? = null
                    if (linkedAnimal != null) {
                        val candidateLocalFiles = buildList {
                            linkedAnimal.localImagePath?.trim()?.takeIf { it.isNotBlank() }?.let { add(it) }
                            linkedAnimal.photoPaths.forEach { pathEntry ->
                                val cleanEntry = pathEntry.trim()
                                if (cleanEntry.isNotBlank() && cleanEntry !in this) add(cleanEntry)
                            }
                        }.filter { pathItem ->
                            !com.zooid.app.ui.components.IsRemoteAnimalImagePath(pathItem)
                        }.map { File(it) }.filter { fileItem ->
                            fileItem.exists() && fileItem.isFile
                        }.take(3)

                        val existingRemoteUrls = linkedAnimal.photoPaths
                            .map { it.trim() }
                            .filter { com.zooid.app.ui.components.IsRemoteAnimalImagePath(it) }
                            .distinct()
                            .take(3)

                        var resolvedAnimalPhotoUrls = existingRemoteUrls
                        if (candidateLocalFiles.isNotEmpty() && ZooIdApiClient.GetAuthToken() != null) {
                            when (val animalUploadRes = apiClient.UploadAnimalPassportPhotos(linkedAnimal.animalId, candidateLocalFiles)) {
                                is NetworkResult.Success -> {
                                    if (animalUploadRes.data.photoUrls.isNotEmpty()) {
                                        resolvedAnimalPhotoUrls = animalUploadRes.data.photoUrls
                                    }
                                }
                                else -> Unit
                            }
                        }

                        builtLinkedSnapshot = ApiLinkedAnimalSnapshot(
                            animalId = linkedAnimal.animalId,
                            species = linkedAnimal.species,
                            name = linkedAnimal.name,
                            breed = linkedAnimal.breed,
                            age = linkedAnimal.age,
                            gender = linkedAnimal.gender,
                            coatColor = linkedAnimal.coatColor,
                            healthStatus = linkedAnimal.healthStatus,
                            vaccinationStatus = linkedAnimal.vaccines.joinToString(", ") { entry -> entry.name },
                            notes = linkedAnimal.notes,
                            contactName = linkedAnimal.contactName,
                            contactPhone = linkedAnimal.contactPhone,
                            contactEmail = linkedAnimal.contactEmail,
                            barnName = linkedAnimal.barnName,
                            province = targetCity,
                            district = targetDistrict,
                            ownerUserId = currentUserId?.takeIf { it.isNotBlank() },
                            photoUrls = resolvedAnimalPhotoUrls
                        )
                    }

                    val result = apiClient.AddMapFocusPoint(
                        title = title,
                        pointType = pointType,
                        latitude = targetLat,
                        longitude = targetLon,
                        animalCount = animalCount,
                        species = species,
                        province = targetCity,
                        district = targetDistrict,
                        neighborhood = targetNeighborhood,
                        details = details,
                        visibility = visibility,
                        targetFacilityId = targetFacilityId,
                        targetFacilityIds = targetFacilityIds,
                        targetInstitutionName = targetInstitutionName,
                        durationHours = durationHours,
                        tags = selectedTags,
                        imageUrl = uploadedImageUrl,
                        linkedAnimalId = linkedAnimal?.animalId,
                        linkedAnimalSnapshot = builtLinkedSnapshot
                    )
                    isUploadingReport = false
                    showAddPointModal = false
                    val localPoint = ApiMapFocusPoint(
                        id = "usr_${UUID.randomUUID().toString().take(8)}",
                        title = title,
                        pointType = pointType,
                        latitude = targetLat,
                        longitude = targetLon,
                        animalCount = animalCount,
                        species = species,
                        province = targetCity,
                        district = targetDistrict,
                        neighborhood = targetNeighborhood,
                        status = "active",
                        details = details,
                        visibility = visibility,
                        targetFacilityId = targetFacilityId,
                        targetFacilityIds = targetFacilityIds,
                        targetInstitutionName = targetInstitutionName,
                        durationHours = durationHours,
                        tags = selectedTags,
                        imageUrl = uploadedImageUrl,
                        linkedAnimalId = linkedAnimal?.animalId,
                        linkedAnimalSnapshot = builtLinkedSnapshot
                    )
                    when (result) {
                        is NetworkResult.Success -> {
                            val successText = if (visibility == "private_institution") {
                                "Özel kurumsal bildiri (${targetInstitutionName ?: targetFacilityId ?: "Kurum"}) iletildi."
                            } else {
                                "Bildirim topluluk haritasına kaydedildi."
                            }
                            Toast.makeText(context, successText, Toast.LENGTH_SHORT).show()
                            droppedPin = null
                            loadMapPoints(targetLat, targetLon, selectedRadiusKm)
                            onMapPointCreated()
                        }
                        is NetworkResult.Error -> {
                            Toast.makeText(context, result.errorMessage, Toast.LENGTH_LONG).show()
                        }
                        else -> {
                            if (visibility == "private_institution") {
                                Toast.makeText(
                                    context,
                                    "Sunucuya ulaşılamadı — özel kurumsal bildiri için çevrimiçi bağlantı gerekli.",
                                    Toast.LENGTH_LONG
                                ).show()
                            } else {
                                userAddedPoints = userAddedPoints + localPoint
                                droppedPin = null
                                selectedPointDetail = localPoint
                                Toast.makeText(
                                    context,
                                    "Sunucu çevrimdışı — nokta yerel harita oturumuna eklendi.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }

                }
            }
        )
    }
}

@Composable
private fun NativeOsmMapCanvas(
    initialLatitude: Double,
    initialLongitude: Double,
    liveGpsLatitude: Double?,
    liveGpsLongitude: Double?,
    layerStyle: MapLayerStyle,
    radiusKm: Double?,
    points: List<ApiMapFocusPoint>,
    selectedPointId: String?,
    droppedPin: DroppedMapPin?,
    cameraTargetPoint: Pair<GeoPoint, Double>?,
    cameraMoveNonce: Int,
    onMapViewReady: (MapView) -> Unit,
    onCenterChanged: (Double, Double) -> Unit,
    onMarkerSelected: (ApiMapFocusPoint) -> Unit,
    onMapEmptyTapped: (Double, Double) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var mapViewInstance by remember { mutableStateOf<MapView?>(null) }
    var isMapDetached by remember { mutableStateOf(false) }
    val latestOnMapEmptyTapped by rememberUpdatedState(onMapEmptyTapped)
    val latestOnMarkerSelected by rememberUpdatedState(onMarkerSelected)

    // Yaşam döngüsü yönetimi (onDetach sadece AndroidView onRelease içinde yapılır!)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val currentMapView = mapViewInstance ?: return@LifecycleEventObserver
            if (isMapDetached) return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_RESUME -> currentMapView.onResume()
                Lifecycle.Event.ON_PAUSE -> currentMapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Kamera hedefi değiştiğinde haritayı yumuşakça uçur
    LaunchedEffect(cameraMoveNonce) {
        if (isMapDetached) return@LaunchedEffect
        val target = cameraTargetPoint ?: return@LaunchedEffect
        try {
            mapViewInstance?.controller?.animateTo(target.first, target.second, ANIMATION_SPEED_MS)
        } catch (_: Exception) {
            // Harita henüz hazır değilse yutulur
        }
    }

    // Harita katmanı değiştiğinde tile kaynağını ve gece filtresini güncelle
    LaunchedEffect(layerStyle, mapViewInstance) {
        if (isMapDetached) return@LaunchedEffect
        val map = mapViewInstance ?: return@LaunchedEffect
        val targetTileSource = when (layerStyle) {
            MapLayerStyle.STREET -> MABIS_OSM_STREET_TILE_SOURCE
            MapLayerStyle.DARK -> MABIS_OSM_STREET_TILE_SOURCE
            MapLayerStyle.SATELLITE -> ESRI_SATELLITE_TILE_SOURCE
        }
        try {
            map.setTileSource(targetTileSource)
            map.overlayManager?.tilesOverlay?.setColorFilter(
                if (layerStyle == MapLayerStyle.DARK) DARK_MAP_COLOR_FILTER else null
            )
            map.invalidate()
        } catch (_: Exception) {
            // Güvenli karo değiştirme
        }
    }

    // İşaretçileri, yarıçap çemberini, canlı GPS pinini ve dokunulan pini güncelle
    // NOT: Sürükleme sırasındaki her piksel hareketinde marker silip yaratmamak için mapCenter dependency dışı bırakıldı!
    LaunchedEffect(
        mapViewInstance,
        points,
        selectedPointId,
        liveGpsLatitude,
        liveGpsLongitude,
        droppedPin,
        radiusKm
    ) {
        if (isMapDetached) return@LaunchedEffect
        val map = mapViewInstance ?: return@LaunchedEffect
        try {
            // Repository null kontrolü (osmdroid InfoWindow NPE koruması)
            if (map.repository == null) return@LaunchedEffect

            map.overlays.clear()

            // 1. Katman (En alt): Yarıçap arama çemberi - tıklamaları MapEventsOverlay'e geçirir
            if (radiusKm != null && radiusKm > 0.0) {
                val circleCenterLat = liveGpsLatitude ?: droppedPin?.latitude ?: initialLatitude
                val circleCenterLon = liveGpsLongitude ?: droppedPin?.longitude ?: initialLongitude
                val circlePolygon = Polygon(map).apply {
                    infoWindow = null
                    setPoints(
                        Polygon.pointsAsCircle(
                            GeoPoint(circleCenterLat, circleCenterLon),
                            radiusKm * 1000.0
                        )
                    )
                    fillPaint.color = 0x1600E676
                    outlinePaint.color = 0xAA00E676.toInt()
                    outlinePaint.strokeWidth = 2.5f
                    setOnClickListener { _, _, _ -> false }
                }
                map.overlays.add(circlePolygon)
            }

            // 2. Katman (Orta): Tek dokunuş / uzun basma olay yakalayıcısı (poligon üstünde olmalı)
            map.overlays.add(
                CreateTapEventsOverlay(
                    onTapped = { tappedLat, tappedLon ->
                        latestOnMapEmptyTapped(tappedLat, tappedLon)
                    }
                )
            )

            // 3. Katman (Üst): Gerçek nokta/kuruluş işaretçileri
            points.forEach { focusPoint ->
                val isSelected = focusPoint.id == selectedPointId
                val marker = Marker(map).apply {
                    infoWindow = null
                    position = GeoPoint(focusPoint.latitude, focusPoint.longitude)
                    title = focusPoint.title
                    snippet = focusPoint.details
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = CreateCustomPinDrawable(context, focusPoint.pointType, isSelected, focusPoint.tags)
                    setOnMarkerClickListener { _, _ ->
                        latestOnMarkerSelected(focusPoint)
                        true
                    }
                }
                map.overlays.add(marker)
            }

            // Haritaya dokunularak bırakılan geçici pin
            if (droppedPin != null) {
                val pinMarker = Marker(map).apply {
                    infoWindow = null
                    position = GeoPoint(droppedPin.latitude, droppedPin.longitude)
                    title = droppedPin.addressTitle
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = CreateCustomPinDrawable(context, "dropped_pin", isSelected = true)
                    setOnMarkerClickListener { _, _ -> true }
                }
                map.overlays.add(pinMarker)
            }

            // Canlı GPS Konum Noktası
            if (liveGpsLatitude != null && liveGpsLongitude != null) {
                val gpsMarker = Marker(map).apply {
                    infoWindow = null
                    position = GeoPoint(liveGpsLatitude, liveGpsLongitude)
                    title = "Mevcut GPS Konumunuz"
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = CreateCustomPinDrawable(context, "gps_self", isSelected = false)
                    setOnMarkerClickListener { _, _ -> true }
                }
                map.overlays.add(gpsMarker)
            }

            map.invalidate()
        } catch (_: Exception) {
            // Compose yeniden oluşturma / detach yarış durumlarında çökme önlenir
        }
    }

    AndroidView(
        factory = { viewContext ->
            InitializeOsmDroidConfig(viewContext)
            isMapDetached = false
            MapView(viewContext).apply {
                setDestroyMode(false)
                setUseDataConnection(true)
                isTilesScaledToDpi = true
                setTileSource(MABIS_OSM_STREET_TILE_SOURCE)
                overlayManager?.tilesOverlay?.setColorFilter(null)
                setMultiTouchControls(true)
                zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                minZoomLevel = 4.0
                maxZoomLevel = 19.5
                controller.setZoom(DEFAULT_MAP_ZOOM)
                controller.setCenter(GeoPoint(initialLatitude, initialLongitude))

                overlays.add(
                    CreateTapEventsOverlay(
                        onTapped = { tappedLat, tappedLon ->
                            latestOnMapEmptyTapped(tappedLat, tappedLon)
                        }
                    )
                )

                addMapListener(object : MapListener {
                    override fun onScroll(event: ScrollEvent?): Boolean {
                        val center = mapCenter
                        onCenterChanged(center.latitude, center.longitude)
                        return false
                    }

                    override fun onZoom(event: ZoomEvent?): Boolean {
                        val center = mapCenter
                        onCenterChanged(center.latitude, center.longitude)
                        return false
                    }
                })

                onResume()
                mapViewInstance = this
                onMapViewReady(this)
            }
        },
        onRelease = { releasedMap ->
            isMapDetached = true
            mapViewInstance = null
            try {
                releasedMap.onPause()
                releasedMap.onDetach()
            } catch (_: Exception) {
                // Temizlik sırasında hata yutulur
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

private fun CreateTapEventsOverlay(
    onTapped: (Double, Double) -> Unit
): MapEventsOverlay {
    return MapEventsOverlay(object : MapEventsReceiver {
        override fun singleTapConfirmedHelper(point: GeoPoint?): Boolean {
            if (point != null) {
                onTapped(point.latitude, point.longitude)
                return true
            }
            return false
        }

        override fun longPressHelper(point: GeoPoint?): Boolean {
            if (point != null) {
                onTapped(point.latitude, point.longitude)
                return true
            }
            return false
        }
    })
}

@Composable
private fun DroppedPinActionCard(
    pin: DroppedMapPin,
    isCorporateAccount: Boolean,
    onDismiss: () -> Unit,
    onCenterSearchHere: () -> Unit,
    onOpenNavigation: () -> Unit,
    onAddOrganizationHere: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MabisCardSurface),
        border = BorderStroke(1.dp, Color(0xFFEC4899).copy(alpha = 0.7f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Seçilen Harita Noktası",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFEC4899)
                    )
                    Text(
                        text = pin.addressTitle,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${"%.5f".format(pin.latitude)}°K, ${"%.5f".format(pin.longitude)}°D • ${pin.addressSubtitle}",
                        fontSize = 10.sp,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Kapat",
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(0.95f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MabisCardSubtle)
                        .border(1.dp, MabisCyanSecondary.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .mabisTactilePress { onCenterSearchHere() }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Merkez Yap",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MabisCyanSecondary,
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(0.95f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MabisCyanSecondary)
                        .mabisTactilePress { onOpenNavigation() }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_ui_route),
                            contentDescription = null,
                            tint = Color(0xFF031410),
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Yol Tarifi",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF031410),
                            maxLines = 1
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1.25f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.horizontalGradient(listOf(MabisGreenPrimary, MabisCyanSecondary)))
                        .mabisTactilePress { onAddOrganizationHere() }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isCorporateAccount) "+ Kuruluş Ekle" else "+ Bildirim Ekle",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF031410),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectedFocusPointCard(
    point: ApiMapFocusPoint,
    isCorporateAccount: Boolean,
    apiClient: ZooIdApiClient,
    onClose: () -> Unit,
    onCenterMap: () -> Unit,
    onOpenNavigation: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var repliesList by remember(point.id) { mutableStateOf<List<ApiMapPointReplyItem>>(emptyList()) }
    var isReplyModalOpen by remember { mutableStateOf(false) }
    var replyText by remember { mutableStateOf("") }
    var replyStatus by remember { mutableStateOf("inceleniyor") }
    var isSendingReply by remember { mutableStateOf(false) }
    var linkedAnimalPassportModal by remember(point.id) { mutableStateOf<AnimalRecord?>(null) }
    var fullscreenLinkedPhoto by remember(point.id) { mutableStateOf<String?>(null) }
    var isLoadingLinkedProfile by remember(point.id) { mutableStateOf(false) }

    LaunchedEffect(point.id) {
        when (val result = apiClient.GetMapPointReplies(point.id)) {
            is NetworkResult.Success -> {
                repliesList = result.data
            }
            else -> {}
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MabisCardSurface),
        border = BorderStroke(1.2.dp, MabisCyanSecondary.copy(alpha = 0.75f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = MapPointTypeLabel(point.pointType),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MabisGreenPrimary
                        )
                        point.distanceKm?.let { km ->
                            Text(
                                text = " • ${NominatimGeocodingService.FormatDistanceLabel(km)} uzaklıkta",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MabisCyanSecondary
                            )
                        }
                    }
                    if (point.visibility.equals("private_institution", ignoreCase = true)) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0x33FF9100))
                                .border(1.dp, Color(0xFFFF9100), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            val targetLabel = point.targetInstitutionName ?: point.targetFacilityId ?: "Kurum"
                            Text(
                                text = "ÖZEL KURUMSAL BİLDİRİ • $targetLabel",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFF9100),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = point.title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${"%.4f".format(point.latitude)}°K, ${"%.4f".format(point.longitude)}°D • ${point.animalCount} Kayıt",
                        fontSize = 10.sp,
                        color = TextSecondary
                    )
                    val remainingLabel = FormatRemainingDurationLabel(point.expiresAt, point.durationHours)
                    if (remainingLabel != null) {
                        Text(
                            text = remainingLabel,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MabisCyanSecondary
                        )
                    }
                }
                IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Kapat",
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (point.tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                ReportTagBadgesRow(tags = point.tags)
            }

            if (!point.imageUrl.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                RemoteReportImageThumbnail(imageUrl = point.imageUrl, heightDp = 128)
            }

            if (point.details.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = point.details,
                    fontSize = 11.sp,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val linkedSnapshot = point.linkedAnimalSnapshot
            val linkedId = point.linkedAnimalId ?: linkedSnapshot?.animalId
            if (!linkedId.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF041D21))
                        .border(1.dp, MabisCyanSecondary.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Paylaşılan Kayıtlı Hayvan • $linkedId",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MabisCyanSecondary
                    )
                    if (linkedSnapshot != null) {
                        val animalTitle = linkedSnapshot.name.ifBlank { linkedSnapshot.animalId }
                        val metaLine = listOfNotNull(
                            linkedSnapshot.species.uppercase(),
                            linkedSnapshot.breed.takeIf { it.isNotBlank() },
                            linkedSnapshot.age.takeIf { it.isNotBlank() },
                            linkedSnapshot.coatColor.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        Text(
                            text = "$animalTitle ($metaLine)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPure,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (linkedSnapshot.photoUrls.isNotEmpty()) {
                            AnimalPhotoStrip(
                                photoPaths = linkedSnapshot.photoUrls,
                                species = linkedSnapshot.species,
                                cellHeightDp = 64.dp,
                                borderColor = MabisCyanSecondary.copy(alpha = 0.5f),
                                onPhotoClick = { clickedUrl -> fullscreenLinkedPhoto = clickedUrl }
                            )
                        }
                        if (linkedSnapshot.contactPhone.isNotBlank() || linkedSnapshot.contactName.isNotBlank() || linkedSnapshot.contactEmail.isNotBlank()) {
                            val contactLabel = listOfNotNull(
                                linkedSnapshot.contactName.takeIf { it.isNotBlank() }
                                    ?: linkedSnapshot.barnName.takeIf { it.isNotBlank() },
                                linkedSnapshot.contactPhone.takeIf { it.isNotBlank() }
                            ).joinToString(" • ")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "İletişim: $contactLabel",
                                    fontSize = 10.sp,
                                    color = MabisGreenPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (linkedSnapshot.contactPhone.isNotBlank()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(MabisGreenPrimary.copy(alpha = 0.2f))
                                                .border(0.8.dp, MabisGreenPrimary, RoundedCornerShape(6.dp))
                                                .mabisTactilePress {
                                                    val cleanPhone = linkedSnapshot.contactPhone.replace(Regex("[^+0-9]"), "")
                                                    runCatching {
                                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanPhone")))
                                                    }.onFailure {
                                                        Toast.makeText(context, "Arama başlatılamadı.", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text("Ara", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = MabisGreenPrimary)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(MabisCardSubtle)
                                                .border(0.8.dp, BorderSubtle, RoundedCornerShape(6.dp))
                                                .mabisTactilePress {
                                                    val clipManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    clipManager.setPrimaryClip(ClipData.newPlainText("Telefon", linkedSnapshot.contactPhone))
                                                    Toast.makeText(context, "Telefon kopyalandı.", Toast.LENGTH_SHORT).show()
                                                }
                                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                        ) {
                                            Text("Kopyala", fontSize = 9.5.sp, color = TextPure)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MabisCyanSecondary.copy(alpha = 0.16f))
                            .border(0.8.dp, MabisCyanSecondary, RoundedCornerShape(8.dp))
                            .mabisTactilePress(enabled = !isLoadingLinkedProfile) {
                                coroutineScope.launch {
                                    isLoadingLinkedProfile = true
                                    val publicRes = apiClient.GetAnimalPublicProfile(linkedId, linkedSnapshot?.species)
                                    val recordToOpen = when (publicRes) {
                                        is NetworkResult.Success -> {
                                            val prof = publicRes.data
                                            val mergedPhotos = (prof.photoUrls + (linkedSnapshot?.photoUrls ?: emptyList())).distinct().take(3)
                                            AnimalRecord(
                                                animalId = prof.animalId,
                                                name = prof.name.ifBlank { linkedSnapshot?.name ?: "" },
                                                species = prof.species,
                                                breed = prof.breed.ifBlank { linkedSnapshot?.breed ?: "" },
                                                healthStatus = prof.healthStatus,
                                                registrationDate = prof.createdAt.take(10),
                                                barnName = prof.barnName.ifBlank { linkedSnapshot?.barnName ?: "" },
                                                templateCount = prof.shotCount,
                                                notes = prof.notes.ifBlank { linkedSnapshot?.notes ?: "" },
                                                localImagePath = mergedPhotos.firstOrNull(),
                                                gender = prof.gender.ifBlank { linkedSnapshot?.gender ?: "" },
                                                age = prof.age.ifBlank { linkedSnapshot?.age ?: "" },
                                                coatColor = prof.coatColor.ifBlank { linkedSnapshot?.coatColor ?: "" },
                                                neuteredStatus = prof.neuteredStatus,
                                                ownershipType = prof.ownershipType,
                                                microchipOrTag = prof.microchipOrTag,
                                                lastSeenLocation = listOf(prof.district, prof.province).filter { it.isNotBlank() }.joinToString(" / "),
                                                contactName = prof.contactName.ifBlank { linkedSnapshot?.contactName ?: "" },
                                                contactPhone = prof.contactPhone.ifBlank { linkedSnapshot?.contactPhone ?: "" },
                                                contactEmail = prof.contactEmail.ifBlank { linkedSnapshot?.contactEmail ?: "" },
                                                photoPaths = mergedPhotos
                                            )
                                        }
                                        else -> AnimalRecord(
                                            animalId = linkedId,
                                            name = linkedSnapshot?.name ?: "",
                                            species = linkedSnapshot?.species ?: point.species,
                                            breed = linkedSnapshot?.breed ?: "",
                                            healthStatus = linkedSnapshot?.healthStatus ?: AnimalRecord.HEALTHY,
                                            registrationDate = point.createdAt?.take(10) ?: "",
                                            barnName = linkedSnapshot?.barnName ?: "",
                                            notes = linkedSnapshot?.notes ?: "",
                                            localImagePath = linkedSnapshot?.photoUrls?.firstOrNull(),
                                            gender = linkedSnapshot?.gender ?: "",
                                            age = linkedSnapshot?.age ?: "",
                                            coatColor = linkedSnapshot?.coatColor ?: "",
                                            lastSeenLocation = listOf(point.district, point.province).filter { it.isNotBlank() }.joinToString(" / "),
                                            contactName = linkedSnapshot?.contactName ?: "",
                                            contactPhone = linkedSnapshot?.contactPhone ?: "",
                                            contactEmail = linkedSnapshot?.contactEmail ?: "",
                                            photoPaths = linkedSnapshot?.photoUrls ?: emptyList()
                                        )
                                    }
                                    isLoadingLinkedProfile = false
                                    linkedAnimalPassportModal = recordToOpen
                                }
                            }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isLoadingLinkedProfile) "Yükleniyor..." else "Detaylı Hayvan Bilgi Kartını Aç (Salt Okunur)",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MabisCyanSecondary
                        )
                    }
                }
            }

            linkedAnimalPassportModal?.let { passportRecord ->
                AnimalPassportDetailModal(
                    animal = passportRecord,
                    isReadOnly = true,
                    onDismiss = { linkedAnimalPassportModal = null },
                    onVerifyClick = { linkedAnimalPassportModal = null }
                )
            }

            fullscreenLinkedPhoto?.let { photoUrl ->
                Dialog(onDismissRequest = { fullscreenLinkedPhoto = null }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xF0021417))
                            .padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimalAdaptivePhotoCell(
                            photoPath = photoUrl,
                            species = linkedSnapshot?.species ?: point.species,
                            maxDimensionPx = 1280,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp),
                            onClick = { fullscreenLinkedPhoto = null }
                        )
                    }
                }
            }

            if (repliesList.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF041D21))
                        .border(1.dp, MabisGreenPrimary.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Kurumsal Yanıtlar (${repliesList.size})",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MabisGreenPrimary
                    )
                    repliesList.takeLast(2).forEach { replyItem ->
                        val statusTag = if (replyItem.statusUpdate.isNotBlank()) " [${replyItem.statusUpdate}]" else ""
                        Text(
                            text = "${replyItem.responderName}$statusTag: ${replyItem.replyMessage}",
                            fontSize = 10.5.sp,
                            color = TextPure,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MabisCardSubtle)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                        .mabisTactilePress { onCenterMap() }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Haritada Odakla",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPure
                    )
                }

                if (isCorporateAccount) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x2600E676))
                            .border(1.dp, MabisGreenPrimary, RoundedCornerShape(10.dp))
                            .mabisTactilePress { isReplyModalOpen = true }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Cevap Yaz",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MabisGreenPrimary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MabisCyanSecondary)
                        .mabisTactilePress { onOpenNavigation() }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_ui_route),
                            contentDescription = null,
                            tint = Color(0xFF031410),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Yol Tarifi",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF031410)
                        )
                    }
                }
            }
        }
    }

    if (isReplyModalOpen) {
        Dialog(onDismissRequest = { isReplyModalOpen = false }) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MabisCardSurface),
                border = BorderStroke(1.dp, MabisGreenPrimary.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Bildirime Kurumsal Cevap Yaz",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure
                    )
                    Text(
                        text = point.title,
                        fontSize = 11.sp,
                        color = MabisCyanSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "inceleniyor" to "İnceleniyor",
                            "ekip_yonlendirildi" to "Ekip Yönlendirildi",
                            "cozuldu" to "Çözüldü"
                        ).forEach { (statusKey, statusLabel) ->
                            val isSelected = replyStatus == statusKey
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) MabisGreenPrimary.copy(alpha = 0.22f) else MabisCardSubtle)
                                    .border(1.dp, if (isSelected) MabisGreenPrimary else BorderSubtle, RoundedCornerShape(8.dp))
                                    .mabisTactilePress { replyStatus = statusKey }
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = statusLabel,
                                    fontSize = 9.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MabisGreenPrimary else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        label = { Text("Kurumsal Yanıt Mesajı *", fontSize = 11.sp) },
                        placeholder = { Text("Örn: Ekibimiz konuma yönlendirildi...", fontSize = 11.sp) },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MabisGreenPrimary,
                            unfocusedBorderColor = BorderSubtle,
                            focusedTextColor = TextPure,
                            unfocusedTextColor = TextPure
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MabisCardSubtle)
                                .mabisTactilePress { isReplyModalOpen = false }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Vazgeç", fontSize = 11.5.sp, color = TextSecondary)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MabisGreenPrimary)
                                .mabisTactilePress {
                                    val cleanReply = replyText.trim()
                                    if (cleanReply.length < 2) {
                                        Toast.makeText(context, "Lütfen geçerli bir yanıt yazın.", Toast.LENGTH_SHORT).show()
                                        return@mabisTactilePress
                                    }
                                    if (isSendingReply) return@mabisTactilePress
                                    isSendingReply = true
                                    coroutineScope.launch {
                                        when (val result = apiClient.AddMapPointReply(point.id, cleanReply, replyStatus)) {
                                            is NetworkResult.Success -> {
                                                repliesList = repliesList + result.data
                                                replyText = ""
                                                isReplyModalOpen = false
                                                Toast.makeText(context, "Kurumsal yanıtınız kaydedildi.", Toast.LENGTH_SHORT).show()
                                            }
                                            is NetworkResult.Error -> {
                                                Toast.makeText(context, result.errorMessage, Toast.LENGTH_LONG).show()
                                            }
                                            is NetworkResult.Failure -> {
                                                Toast.makeText(context, "Sunucuya erişilemedi.", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        isSendingReply = false
                                    }
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isSendingReply) "Gönderiliyor..." else "Yanıtı Gönder",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF031410)
                            )
                        }
                    }

                }
            }
        }
    }
}

@Composable
private fun NearbyPointsListPanel(
    points: List<ApiMapFocusPoint>,
    apiOfflineNotice: Boolean,
    onPointClick: (ApiMapFocusPoint) -> Unit,
    onRetryLoad: () -> Unit,
    onAddNewPoint: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Mesafeye Göre Sıralı Noktalar (${points.size})",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = TextPure
            )
            if (apiOfflineNotice) {
                Text(
                    text = "Sunucu çevrimdışı • Tekrar dene",
                    fontSize = 10.sp,
                    color = Color(0xFFFF9100),
                    modifier = Modifier.mabisTactilePress { onRetryLoad() }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (points.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MabisCardSurface),
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (apiOfflineNotice) {
                            "Sunucuya bağlanılamadı. Haritaya dokunarak veya + Nokta Ekle ile kuruluş ekleyebilirsiniz."
                        } else {
                            "Bu yarıçap ve filtrede kayıtlı kuruluş/nokta yok."
                        },
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(MabisGreenPrimary.copy(alpha = 0.2f))
                            .border(1.dp, MabisGreenPrimary, RoundedCornerShape(10.dp))
                            .mabisTactilePress { onAddNewPoint() }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "+ Yeni Kuruluş / Nokta Ekle",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MabisGreenPrimary
                        )
                    }
                }
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 6.dp)
            ) {
                items(points, key = { it.id }) { pointItem ->
                    Card(
                        modifier = Modifier
                            .width(220.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .mabisTactilePress { onPointClick(pointItem) },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MabisCardSurface),
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = MapPointTypeLabel(pointItem.pointType),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MabisGreenPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (pointItem.visibility.equals("private_institution", ignoreCase = true)) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(Color(0x33FF9100))
                                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = "ÖZEL",
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFFF9100)
                                            )
                                        }
                                    }
                                }
                                pointItem.distanceKm?.let { km ->
                                    Text(
                                        text = NominatimGeocodingService.FormatDistanceLabel(km),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MabisCyanSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = pointItem.title,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPure,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = pointItem.details.ifBlank { "${pointItem.animalCount} Kayıt" },
                                fontSize = 10.sp,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddMapOrganizationDialog(
    latitude: Double,
    longitude: Double,
    resolvedAddress: String,
    isStrayDefault: Boolean,
    isCorporateAccount: Boolean,
    userRegisteredAnimals: List<AnimalRecord> = emptyList(),
    isSubmitting: Boolean = false,
    apiClient: ZooIdApiClient,
    onDismiss: () -> Unit,
    onSavePoint: (
        title: String,
        pointType: String,
        species: String,
        animalCount: Int,
        details: String,
        visibility: String,
        targetFacilityId: String?,
        targetFacilityIds: List<String>,
        targetInstitutionName: String?,
        durationHours: Int?,
        selectedTags: List<String>,
        attachedPhotoFile: File?,
        linkedAnimal: AnimalRecord?
    ) -> Unit
) {
    val context = LocalContext.current
    val dialogScope = rememberCoroutineScope()
    var titleInput by remember { mutableStateOf("") }
    var isCorporateReportMode by remember { mutableStateOf(true) }
    var selectedFacilityType by remember {
        mutableStateOf(if (isStrayDefault) "vet_clinic" else "barn")
    }
    var selectedSpecies by remember { mutableStateOf(if (isStrayDefault) "dog" else "cattle") }
    var countInput by remember { mutableStateOf("1") }
    var detailsInput by remember { mutableStateOf("") }
    var selectedVisibility by remember { mutableStateOf("public") }
    var selectedDurationHours by remember { mutableStateOf(72) }
    var isPermanentFacility by remember { mutableStateOf(false) }
    var selectedReportTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedLinkedAnimal by remember { mutableStateOf<AnimalRecord?>(null) }
    var isAnimalPickerExpanded by remember { mutableStateOf(false) }
    var attachedPhotoFile by remember { mutableStateOf<File?>(null) }
    var isPreparingPhoto by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val selectedType = if (!isCorporateAccount || isCorporateReportMode) "report" else selectedFacilityType

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { pickedUri ->
        com.zooid.app.ExternalActivityTracker.isExpectingExternalResult = false
        if (pickedUri != null) {
            dialogScope.launch {
                isPreparingPhoto = true
                val preparedFile = withContext(Dispatchers.IO) {
                    val targetFile = File(context.cacheDir, "map_report_gal_${System.currentTimeMillis()}.jpg")
                    val compressedOk = ImageProcessingHelpers.SaveCompressedUriToFile(
                        context = context,
                        sourceUri = pickedUri,
                        destinationFile = targetFile,
                        maxDimensionPx = 1280,
                        jpegQuality = 86
                    )
                    if (compressedOk && targetFile.exists() && targetFile.length() > 0L) {
                        targetFile
                    } else {
                        runCatching {
                            context.contentResolver.openInputStream(pickedUri)?.use { inputStream ->
                                targetFile.outputStream().use { outputStream -> inputStream.copyTo(outputStream) }
                            }
                            targetFile.takeIf { fileItem -> fileItem.exists() && fileItem.length() > 0L }
                        }.getOrNull()
                    }
                }
                isPreparingPhoto = false
                if (preparedFile != null) {
                    attachedPhotoFile = preparedFile
                    validationError = null
                } else {
                    Toast.makeText(
                        context,
                        "Fotoğraf okunamadı. Lütfen galeriden başka bir görsel seçin.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    val cameraPreviewLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { capturedBitmap ->
        com.zooid.app.ExternalActivityTracker.isExpectingExternalResult = false
        if (capturedBitmap != null) {
            val savedFile = runCatching {
                SaveBitmapToTempReportFile(context.cacheDir, capturedBitmap)
            }.getOrNull()
            if (savedFile != null && savedFile.exists() && savedFile.length() > 0L) {
                attachedPhotoFile = savedFile
                validationError = null
            } else {
                Toast.makeText(
                    context,
                    "Kamera fotoğrafı kaydedilemedi. Lütfen tekrar deneyin.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            com.zooid.app.ExternalActivityTracker.isExpectingExternalResult = true
            runCatching { cameraPreviewLauncher.launch(null) }.onFailure {
                com.zooid.app.ExternalActivityTracker.isExpectingExternalResult = false
                Toast.makeText(context, "Kamera başlatılamadı.", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(
                context,
                "Fotoğraf çekmek için kamera izni vermeniz gerekiyor.",
                Toast.LENGTH_LONG
            ).show()
        }
    }
    var nearbyInstitutions by remember { mutableStateOf<List<ApiNearbyInstitutionItem>>(emptyList()) }
    var focusedPreviewInstitution by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var isLoadingInstitutions by remember { mutableStateOf(false) }
    var institutionLoadError by remember { mutableStateOf<String?>(null) }
    var selectedInstitutionIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val isEphemeralReportType = selectedType == "report" || selectedType == "feeding_point" || !isCorporateAccount
    if (isEphemeralReportType && isPermanentFacility) {
        isPermanentFacility = false
    }

    LaunchedEffect(selectedVisibility, latitude, longitude) {
        if (selectedVisibility != "private_institution") return@LaunchedEffect
        isLoadingInstitutions = true
        institutionLoadError = null
        when (val result = apiClient.GetNearbyInstitutions(latitude, longitude, maxDistanceKm = 10.0)) {
            is NetworkResult.Success -> {
                nearbyInstitutions = result.data
                val validIds = result.data.map { it.institutionId }.toSet()
                val keptSelection = selectedInstitutionIds.filter { it in validIds }.toSet()
                selectedInstitutionIds = if (keptSelection.isNotEmpty()) {
                    keptSelection
                } else {
                    result.data.firstOrNull()?.let { setOf(it.institutionId) } ?: emptySet()
                }
            }
            is NetworkResult.Error -> {
                institutionLoadError = result.errorMessage
            }
            else -> {
                institutionLoadError = "10 km çevresindeki kayıtlı kurumlar yüklenemedi. Sunucu bağlantısını kontrol edin."
            }
        }
        isLoadingInstitutions = false
    }

    val facilityTypeChoices = listOf(
        Pair("municipality", "Belediye"),
        Pair("vet_clinic", "Veteriner Kliniği"),
        Pair("shelter", "Barınak / Bakımevi"),
        Pair("barn", "Çiftlik / Ahır"),
        Pair("pasture", "Mera / Otlak")
    )

    val durationPresets = listOf(
        12 to "12 Saat",
        24 to "24 Saat",
        72 to "3 Gün",
        168 to "1 Hafta",
        336 to "2 Hafta",
        720 to "1 Ay"
    )

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MabisCardSurface),
            border = BorderStroke(1.dp, MabisCyanSecondary.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isCorporateAccount) "Haritaya Kuruluş / Nokta Ekle" else "Haritaya Bildirim Ekle",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(26.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Kapat",
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Text(
                    text = "Koordinat: ${"%.5f".format(latitude)}°K, ${"%.5f".format(longitude)}°D\n$resolvedAddress",
                    fontSize = 10.5.sp,
                    color = MabisCyanSecondary,
                    lineHeight = 14.sp
                )

                if (validationError != null) {
                    Text(
                        text = validationError ?: "",
                        fontSize = 11.sp,
                        color = Color(0xFFFF4D6D),
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedTextField(
                    value = titleInput,
                    onValueChange = {
                        titleInput = it
                        validationError = null
                    },
                    label = {
                        Text(
                            text = if (isCorporateAccount) "Kuruluş / Nokta Adı *" else "Bildirim Başlığı *",
                            fontSize = 11.sp
                        )
                    },
                    placeholder = {
                        Text(
                            text = if (isCorporateAccount) "Örn: Nilüfer Veteriner Kliniği" else "Örn: Yaralı köpek bildirimi",
                            fontSize = 11.sp
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MabisCyanSecondary,
                        unfocusedBorderColor = BorderSubtle,
                        focusedTextColor = TextPure,
                        unfocusedTextColor = TextPure
                    )
                )

                if (isCorporateAccount) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(true to "Bildirim Ekle", false to "Kurum / Tesis Noktası").forEach { (isReportTab, tabLabel) ->
                            val isSelected = isCorporateReportMode == isReportTab
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) MabisGreenPrimary.copy(alpha = 0.22f) else MabisCardSubtle)
                                    .border(
                                        1.dp,
                                        if (isSelected) MabisGreenPrimary else BorderSubtle,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .mabisTactilePress {
                                        isCorporateReportMode = isReportTab
                                        validationError = null
                                    }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tabLabel,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MabisGreenPrimary else TextSecondary
                                )
                            }
                        }
                    }

                    if (!isCorporateReportMode) {
                        Text("Tesis / Kurum Türü:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            facilityTypeChoices.forEach { (typeKey, typeLabel) ->
                                val isSelected = selectedFacilityType == typeKey
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) MabisCyanSecondary.copy(alpha = 0.22f) else MabisCardSubtle)
                                        .border(
                                            1.dp,
                                            if (isSelected) MabisCyanSecondary else BorderSubtle,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .mabisTactilePress { selectedFacilityType = typeKey }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = typeLabel,
                                        fontSize = 10.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) MabisCyanSecondary else TextSecondary
                                    )
                                }
                            }
                        }
                    }

                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = countInput,
                        onValueChange = { filtered -> countInput = filtered.filter { it.isDigit() } },
                        label = { Text("Hayvan Sayısı", fontSize = 11.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MabisCyanSecondary,
                            unfocusedBorderColor = BorderSubtle,
                            focusedTextColor = TextPure,
                            unfocusedTextColor = TextPure
                        )
                    )

                    Row(
                        modifier = Modifier
                            .weight(1.3f)
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("all" to "Tümü", "cattle" to "Sığır", "dog" to "Köpek", "cat" to "Kedi").forEach { (key, label) ->
                            val isSelected = selectedSpecies == key
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) MabisCyanSecondary.copy(alpha = 0.22f) else MabisCardSubtle)
                                    .border(1.dp, if (isSelected) MabisCyanSecondary else BorderSubtle, RoundedCornerShape(8.dp))
                                    .mabisTactilePress { selectedSpecies = key }
                                    .padding(horizontal = 6.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 9.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MabisCyanSecondary else TextSecondary
                                )
                            }
                        }
                    }

                }

                OutlinedTextField(
                    value = detailsInput,
                    onValueChange = { detailsInput = it },
                    label = { Text("Açıklama / Notlar", fontSize = 11.sp) },
                    placeholder = { Text("Durum, yön tarifi veya not...", fontSize = 11.sp) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MabisCyanSecondary,
                        unfocusedBorderColor = BorderSubtle,
                        focusedTextColor = TextPure,
                        unfocusedTextColor = TextPure
                    )
                )

                if (isEphemeralReportType) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Bildirim Kategorileri (Birden Fazla Seçilebilir) *",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextSecondary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MAP_REPORT_TAG_OPTIONS.forEach { tagOption ->
                                val isTagChosen = tagOption.key in selectedReportTags
                                val accentColor = Color(tagOption.colorArgb)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isTagChosen) accentColor.copy(alpha = 0.24f) else MabisCardSubtle
                                        )
                                        .border(
                                            1.dp,
                                            if (isTagChosen) accentColor else BorderSubtle,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .mabisTactilePress {
                                            selectedReportTags = if (isTagChosen) {
                                                selectedReportTags - tagOption.key
                                            } else {
                                                selectedReportTags + tagOption.key
                                            }
                                            validationError = null
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = tagOption.label,
                                        fontSize = 10.5.sp,
                                        fontWeight = if (isTagChosen) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isTagChosen) accentColor else TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    if (userRegisteredAnimals.isNotEmpty()) {
                        val isLostTagSelected = "kayip" in selectedReportTags
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isLostTagSelected) Color(0x1FF59E0B) else MabisCardSubtle)
                                .border(
                                    1.dp,
                                    if (isLostTagSelected) Color(0xFFF59E0B) else BorderSubtle,
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .mabisTactilePress { isAnimalPickerExpanded = !isAnimalPickerExpanded },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isLostTagSelected) {
                                        "Kayıp Hayvanı Seç (3 Fotoğraf & İletişim Paylaşılır)"
                                    } else {
                                        "Kayıtlı Hayvanımı Paylaş (İsteğe Bağlı)"
                                    },
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLostTagSelected) Color(0xFFFBBF24) else MabisCyanSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (isAnimalPickerExpanded) "Gizle ▲" else "Seç ▼",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextSecondary
                                )
                            }

                            selectedLinkedAnimal?.let { chosenAnimal ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF041D21))
                                        .border(1.dp, MabisGreenPrimary.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AnimalThumbnailImage(
                                        species = chosenAnimal.species,
                                        localImagePath = chosenAnimal.localImagePath,
                                        photoPaths = chosenAnimal.photoPaths,
                                        sizeDp = 42.dp,
                                        cornerRadiusDp = 8.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = chosenAnimal.name.ifBlank { chosenAnimal.animalId },
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPure,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${chosenAnimal.animalId} • ${chosenAnimal.species.uppercase()}",
                                            fontSize = 9.5.sp,
                                            color = MabisGreenPrimary
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0x33EF4444))
                                            .mabisTactilePress { selectedLinkedAnimal = null }
                                            .padding(horizontal = 7.dp, vertical = 4.dp)
                                    ) {
                                        Text("Kaldır", fontSize = 9.5.sp, color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            if (isAnimalPickerExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 150.dp)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    userRegisteredAnimals.forEach { animalOption ->
                                        val isChosen = selectedLinkedAnimal?.animalId == animalOption.animalId
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (isChosen) MabisGreenPrimary.copy(alpha = 0.16f) else MabisCardSurface)
                                                .border(
                                                    0.8.dp,
                                                    if (isChosen) MabisGreenPrimary else BorderSubtle,
                                                    RoundedCornerShape(8.dp)
                                                )
                                                .mabisTactilePress {
                                                    selectedLinkedAnimal = animalOption
                                                    selectedSpecies = animalOption.species
                                                    if (titleInput.isBlank()) {
                                                        val labelText = animalOption.name.ifBlank { animalOption.animalId }
                                                        titleInput = if ("kayip" in selectedReportTags) {
                                                            "Kayıp: $labelText"
                                                        } else {
                                                            "$labelText Bildirimi"
                                                        }
                                                    }
                                                    isAnimalPickerExpanded = false
                                                }
                                                .padding(7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            AnimalThumbnailImage(
                                                species = animalOption.species,
                                                localImagePath = animalOption.localImagePath,
                                                photoPaths = animalOption.photoPaths,
                                                sizeDp = 34.dp,
                                                cornerRadiusDp = 6.dp
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = animalOption.name.ifBlank { animalOption.animalId },
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = TextPure,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${animalOption.animalId} • ${animalOption.breed.ifBlank { animalOption.species }}",
                                                    fontSize = 9.sp,
                                                    color = TextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (isChosen) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = MabisGreenPrimary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                ReportPhotoAttachmentSection(
                    selectedPhotoFile = attachedPhotoFile,
                    isBusy = isPreparingPhoto || isSubmitting,
                    onPickFromGallery = {
                        if (isSubmitting || isPreparingPhoto) return@ReportPhotoAttachmentSection
                        com.zooid.app.ExternalActivityTracker.isExpectingExternalResult = true
                        runCatching { galleryPickerLauncher.launch("image/*") }.onFailure {
                            com.zooid.app.ExternalActivityTracker.isExpectingExternalResult = false
                            Toast.makeText(context, "Galeri açılamadı.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onTakeCameraPhoto = {
                        if (isSubmitting || isPreparingPhoto) return@ReportPhotoAttachmentSection
                        val hasCameraPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasCameraPerm) {
                            com.zooid.app.ExternalActivityTracker.isExpectingExternalResult = true
                            runCatching { cameraPreviewLauncher.launch(null) }.onFailure {
                                com.zooid.app.ExternalActivityTracker.isExpectingExternalResult = false
                                Toast.makeText(context, "Kamera başlatılamadı.", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    onRemovePhoto = {
                        if (!isSubmitting) attachedPhotoFile = null
                    }
                )

                // BİLDİRİM YAYIN SÜRESİ SEÇİCİ (12 SAAT - 1 AY)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MabisCardSubtle)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Yayında Kalma Süresi (12 Saat – 1 Ay)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPure
                        )
                        Text(
                            text = if (isPermanentFacility) "Süresiz" else FormatDurationHoursLabel(selectedDurationHours),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MabisCyanSecondary
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!isEphemeralReportType) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isPermanentFacility) MabisGreenPrimary.copy(alpha = 0.22f) else MabisCardSurface)
                                    .border(1.dp, if (isPermanentFacility) MabisGreenPrimary else BorderSubtle, RoundedCornerShape(8.dp))
                                    .mabisTactilePress { isPermanentFacility = true }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "Süresiz",
                                    fontSize = 9.5.sp,
                                    fontWeight = if (isPermanentFacility) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isPermanentFacility) MabisGreenPrimary else TextSecondary
                                )
                            }
                        }
                        durationPresets.forEach { (presetHours, presetLabel) ->
                            val isChosen = !isPermanentFacility && selectedDurationHours == presetHours
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isChosen) MabisCyanSecondary.copy(alpha = 0.22f) else MabisCardSurface)
                                    .border(1.dp, if (isChosen) MabisCyanSecondary else BorderSubtle, RoundedCornerShape(8.dp))
                                    .mabisTactilePress {
                                        isPermanentFacility = false
                                        selectedDurationHours = presetHours
                                    }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = presetLabel,
                                    fontSize = 9.5.sp,
                                    fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isChosen) MabisCyanSecondary else TextSecondary
                                )
                            }
                        }
                    }

                    if (!isPermanentFacility) {
                        Slider(
                            value = selectedDurationHours.toFloat(),
                            onValueChange = { sliderVal ->
                                selectedDurationHours = sliderVal.roundToInt().coerceIn(12, 720)
                            },
                            valueRange = 12f..720f,
                            colors = SliderDefaults.colors(
                                thumbColor = MabisCyanSecondary,
                                activeTrackColor = MabisCyanSecondary,
                                inactiveTrackColor = BorderSubtle
                            )
                        )
                    }
                }

                Text(
                    text = "Paylaşım Kapsamı:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val visibilityOptions = listOf(
                        Pair("public", "Topluluğa Aç"),
                        Pair("private_institution", "Özel Kuruma Gönder")
                    )
                    visibilityOptions.forEach { (visibilityKey, visibilityLabel) ->
                        val isSelected = selectedVisibility == visibilityKey
                        val activeAccent = if (visibilityKey == "private_institution") {
                            Color(0xFFFF9100)
                        } else {
                            MabisGreenPrimary
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) activeAccent.copy(alpha = 0.22f) else MabisCardSubtle)
                                .border(
                                    1.dp,
                                    if (isSelected) activeAccent else BorderSubtle,
                                    RoundedCornerShape(10.dp)
                                )
                                .mabisTactilePress {
                                    selectedVisibility = visibilityKey
                                    validationError = null
                                }
                                .padding(horizontal = 8.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = visibilityLabel,
                                fontSize = 10.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) activeAccent else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                }

                if (selectedVisibility == "private_institution") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "10 km Çevresindeki Kurumlar (${selectedInstitutionIds.size} seçili)",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFFF9100)
                        )
                        if (nearbyInstitutions.size > 1) {
                            val allSelected = selectedInstitutionIds.size == nearbyInstitutions.size
                            Text(
                                text = if (allSelected) "Temizle" else "Tümünü Seç",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MabisCyanSecondary,
                                modifier = Modifier.mabisTactilePress {
                                    selectedInstitutionIds = if (allSelected) {
                                        emptySet()
                                    } else {
                                        nearbyInstitutions.map { it.institutionId }.toSet()
                                    }
                                    validationError = null
                                }
                            )
                        }
                    }
                    Text(
                        text = "Kurum adı elle yazılamaz; yalnızca 10 km içindeki kayıtlı kurumlardan bir veya birkaçını seçebilirsiniz.",
                        fontSize = 9.5.sp,
                        color = TextSecondary,
                        lineHeight = 13.sp
                    )
                    when {
                        isLoadingInstitutions -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(
                                    color = MabisCyanSecondary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "10 km çevresindeki kurumlar yükleniyor...",
                                    fontSize = 10.5.sp,
                                    color = TextSecondary
                                )
                            }
                        }
                        institutionLoadError != null -> {
                            Text(
                                text = institutionLoadError ?: "",
                                fontSize = 10.5.sp,
                                color = Color(0xFFFF4D6D)
                            )
                        }
                        nearbyInstitutions.isEmpty() -> {
                            Text(
                                text = "Konumunuzun 10 km çevresinde sistemde kayıtlı kurumsal hesap bulunamadı. Topluluğa açık paylaşım yapabilirsiniz.",
                                fontSize = 10.5.sp,
                                color = TextSecondary
                            )
                        }
                        else -> {
                            val previewPins = buildList {
                                add(
                                    com.zooid.app.ui.components.OsmPinSpec(
                                        pinId = "report_origin_pin",
                                        latitude = latitude,
                                        longitude = longitude,
                                        title = "Bildirim Konumu",
                                        snippet = resolvedAddress,
                                        colorArgb = android.graphics.Color.parseColor("#FF9100"),
                                        radiusDp = 11f
                                    )
                                )
                                nearbyInstitutions.forEach { instPin ->
                                    val isPinChosen = instPin.institutionId in selectedInstitutionIds
                                    add(
                                        com.zooid.app.ui.components.OsmPinSpec(
                                            pinId = instPin.institutionId,
                                            latitude = instPin.latitude,
                                            longitude = instPin.longitude,
                                            title = instPin.name,
                                            snippet = instPin.address ?: "${instPin.district} / ${instPin.province}",
                                            colorArgb = if (isPinChosen) {
                                                android.graphics.Color.parseColor("#00E676")
                                            } else {
                                                android.graphics.Color.parseColor("#00E5FF")
                                            },
                                            radiusDp = if (isPinChosen) 12f else 9.5f
                                        )
                                    )
                                }
                            }
                            com.zooid.app.ui.components.CompactOsmPinMapCard(
                                pins = previewPins,
                                height = 160.dp,
                                focusLatLon = focusedPreviewInstitution,
                                focusZoom = 15.2
                            )
                            Text(
                                text = "Turuncu: Bildiri konumu • Cyan: 10 km içi kurumlar • Yeşil: Seçili kurumlar",
                                fontSize = 9.sp,
                                color = TextSecondary
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 185.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                nearbyInstitutions.forEach { institutionItem ->
                                    val isChosen = institutionItem.institutionId in selectedInstitutionIds
                                    val isPriorityMunicipality = institutionItem.priorityRank == 1
                                    val cardBorderColor = when {
                                        isChosen -> MabisGreenPrimary
                                        isPriorityMunicipality -> Color(0xFF38BDF8)
                                        else -> BorderSubtle
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isChosen) MabisGreenPrimary.copy(alpha = 0.16f) else MabisCardSubtle)
                                            .border(1.dp, cardBorderColor, RoundedCornerShape(10.dp))
                                            .mabisTactilePress {
                                                selectedInstitutionIds = if (isChosen) {
                                                    selectedInstitutionIds - institutionItem.institutionId
                                                } else {
                                                    selectedInstitutionIds + institutionItem.institutionId
                                                }
                                                validationError = null
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(if (isChosen) MabisGreenPrimary else MabisCardSurface)
                                                    .border(
                                                        1.dp,
                                                        if (isChosen) MabisGreenPrimary else BorderSubtle,
                                                        RoundedCornerShape(5.dp)
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isChosen) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = Color(0xFF031410),
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                            }
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = institutionItem.priorityBadge,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isPriorityMunicipality) Color(0xFF38BDF8) else MabisCyanSecondary
                                                    )
                                                    Text(
                                                        text = NominatimGeocodingService.FormatDistanceLabel(institutionItem.distanceKm),
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MabisGreenPrimary
                                                    )
                                                }
                                                Text(
                                                    text = institutionItem.name,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = TextPure,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${institutionItem.district} / ${institutionItem.province}",
                                                    fontSize = 9.5.sp,
                                                    color = TextSecondary
                                                )
                                                if (!institutionItem.address.isNullOrBlank()) {
                                                    Text(
                                                        text = institutionItem.address,
                                                        fontSize = 9.sp,
                                                        color = TextSecondary,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Text(
                                                    text = "Haritada Gör →",
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MabisCyanSecondary,
                                                    modifier = Modifier
                                                        .padding(top = 2.dp)
                                                        .mabisTactilePress {
                                                            focusedPreviewInstitution = Pair(institutionItem.latitude, institutionItem.longitude)
                                                        }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isSubmitting || isPreparingPhoto) {
                                Brush.horizontalGradient(listOf(Color(0xFF1F5D4E), Color(0xFF1C4F59)))
                            } else {
                                Brush.horizontalGradient(listOf(MabisGreenPrimary, MabisCyanSecondary))
                            }
                        )
                        .mabisTactilePress(enabled = !isSubmitting && !isPreparingPhoto) {
                            val cleanTitle = titleInput.trim()
                            if (cleanTitle.length < 2) {
                                validationError = "Lütfen en az 2 karakterli bir başlık girin."
                                return@mabisTactilePress
                            }
                            val chosenInstitutions = nearbyInstitutions.filter { it.institutionId in selectedInstitutionIds }
                            if (selectedType == "report" && selectedReportTags.isEmpty()) {
                                validationError = "Lütfen en az bir bildirim kategorisi (Saldırgan, Hasta, Aç, Başıboş veya Kayıp) seçin."
                                return@mabisTactilePress
                            }
                            if (selectedVisibility == "private_institution" && chosenInstitutions.isEmpty()) {
                                validationError = "Özel bildiri için 10 km çevresindeki listeden en az bir kurum seçin."
                                return@mabisTactilePress
                            }
                            val parsedCount = countInput.toIntOrNull()?.coerceAtLeast(0) ?: 1
                            val targetIds = if (selectedVisibility == "private_institution") {
                                chosenInstitutions.map { it.institutionId }
                            } else {
                                emptyList()
                            }
                            val joinedNames = if (selectedVisibility == "private_institution") {
                                chosenInstitutions.joinToString(", ") { it.name }.ifBlank { null }
                            } else {
                                null
                            }
                            onSavePoint(
                                cleanTitle,
                                selectedType,
                                selectedSpecies,
                                parsedCount,
                                detailsInput.trim(),
                                selectedVisibility,
                                targetIds.firstOrNull(),
                                targetIds,
                                joinedNames,
                                if (isPermanentFacility) null else selectedDurationHours,
                                if (selectedType == "report") selectedReportTags.toList() else emptyList(),
                                attachedPhotoFile,
                                selectedLinkedAnimal
                            )
                        }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSubmitting || isPreparingPhoto) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                color = TextPure,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isPreparingPhoto) "Fotoğraf hazırlanıyor..." else "Gönderiliyor...",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPure
                            )
                        }
                    } else {
                        Text(
                            text = if (selectedVisibility == "private_institution") {
                                if (selectedInstitutionIds.size > 1) {
                                    "Seçili ${selectedInstitutionIds.size} Kuruma Gönder"
                                } else {
                                    "Kuruma Özel Gönder"
                                }
                            } else {
                                "Topluluk Haritasına Kaydet"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF031410)
                        )
                    }
                }
            }
        }
    }
}

private fun FormatDurationHoursLabel(hours: Int): String {
    return when {
        hours < 24 -> "$hours saat"
        hours % 24 == 0 && hours >= 720 -> "1 ay (30 gün)"
        hours % 24 == 0 -> "${hours / 24} gün"
        else -> {
            val days = hours / 24
            val remHours = hours % 24
            "$days gün $remHours saat"
        }
    }
}

private fun FormatRemainingDurationLabel(expiresAtIso: String?, durationHours: Int?): String? {
    if (!expiresAtIso.isNullOrBlank()) {
        return try {
            val remainingMinutes = Duration.between(Instant.now(), Instant.parse(expiresAtIso)).toMinutes()
            when {
                remainingMinutes <= 0 -> "Süresi doldu"
                remainingMinutes < 60 -> "Kalan süre: $remainingMinutes dk"
                remainingMinutes < 24 * 60 -> "Kalan süre: ${remainingMinutes / 60} saat"
                else -> {
                    val days = remainingMinutes / (24 * 60)
                    val hours = (remainingMinutes % (24 * 60)) / 60
                    if (hours > 0) "Kalan süre: $days gün $hours saat" else "Kalan süre: $days gün"
                }
            }
        } catch (_: Exception) {
            durationHours?.let { "Yayın süresi: ${FormatDurationHoursLabel(it)}" }
        }
    }
    return durationHours?.let { "Yayın süresi: ${FormatDurationHoursLabel(it)}" }
}

private fun MapPointTypeLabel(pointType: String): String {
    return when (pointType) {
        "municipality" -> "BELEDİYE / BAKIM MERKEZİ"
        "vet_clinic" -> "VETERİNER KLİNİĞİ"
        "shelter" -> "BARINAK / BAKIMEVİ"
        "barn" -> "ÇİFTLİK / AHIR"
        "pasture" -> "MERA / OTLAK"
        "report" -> "ACİL İHBAR"
        else -> "BESLEME ODAĞI"
    }
}

private fun OpenExternalDirections(
    context: Context,
    latitude: Double,
    longitude: Double,
    label: String
) {
    com.zooid.app.ExternalActivityTracker.isExpectingExternalResult = true
    val googleMapsDirectionsUrl = "https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude&travelmode=driving"
    val navigationUri = Uri.parse("google.navigation:q=$latitude,$longitude")
    try {
        val googleMapsAppIntent = Intent(Intent.ACTION_VIEW, Uri.parse(googleMapsDirectionsUrl)).apply {
            setPackage("com.google.android.apps.maps")
        }
        try {
            context.startActivity(googleMapsAppIntent)
            return
        } catch (_: Exception) {
            // Doğrudan Google Navigation şeması dene
        }

        val googleNavIntent = Intent(Intent.ACTION_VIEW, navigationUri).apply {
            setPackage("com.google.android.apps.maps")
        }
        try {
            context.startActivity(googleNavIntent)
            return
        } catch (_: Exception) {
            // Cihazda Google Maps uygulaması yoksa Google Maps web yol tarifini aç
        }

        val googleMapsBrowserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(googleMapsDirectionsUrl))
        context.startActivity(googleMapsBrowserIntent)
    } catch (_: Exception) {
        Toast.makeText(context, "Google Maps yol tarifi açılamadı.", Toast.LENGTH_SHORT).show()
    }
}
