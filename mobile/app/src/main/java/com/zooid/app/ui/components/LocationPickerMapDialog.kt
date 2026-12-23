package com.zooid.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.zooid.app.data.location.CurrentLocationProvider
import com.zooid.app.data.location.NominatimGeocodingService
import com.zooid.app.data.location.RawLocationResult
import com.zooid.app.ui.theme.BorderMedium
import com.zooid.app.ui.theme.BorderSubtle
import com.zooid.app.ui.theme.MabisCyanSecondary
import com.zooid.app.ui.theme.MabisGreenPrimary
import com.zooid.app.ui.theme.ScreenBase
import com.zooid.app.ui.theme.TextPure
import com.zooid.app.ui.theme.TextSecondary
import com.zooid.app.ui.theme.TextTertiary
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.io.File
import java.util.Locale

private const val DEFAULT_TURKEY_LAT = 40.9910
private const val DEFAULT_TURKEY_LON = 29.0270
private const val DEFAULT_PICKER_ZOOM = 14.5
private const val MAX_PREVIEW_ZOOM = 16.5

data class LocationPickerResult(
    val latitude: Double,
    val longitude: Double,
    val province: String,
    val district: String,
    val address: String
)

data class OsmPinSpec(
    val pinId: String,
    val latitude: Double,
    val longitude: Double,
    val title: String,
    val snippet: String = "",
    val colorArgb: Int,
    val radiusDp: Float = 11f
)

private fun EnsureOsmPickerConfig(context: Context) {
    val appContext = context.applicationContext
    val osmPrefs = appContext.getSharedPreferences("mabis_osmdroid_prefs", Context.MODE_PRIVATE)
    val osmConfig = Configuration.getInstance()
    osmConfig.load(appContext, osmPrefs)
    osmConfig.userAgentValue = "ZooID-MABIS-Android/1.0 (${appContext.packageName})"
    val baseDir = File(appContext.filesDir, "osmdroid")
    val tileCacheDir = File(appContext.cacheDir, "osmdroid_tiles")
    if (!baseDir.exists()) baseDir.mkdirs()
    if (!tileCacheDir.exists()) tileCacheDir.mkdirs()
    osmConfig.osmdroidBasePath = baseDir
    osmConfig.osmdroidTileCache = tileCacheDir
}

private fun CreateColoredPinDrawable(
    context: Context,
    colorArgb: Int,
    radiusDp: Float
): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val radiusPx = (radiusDp * density).coerceAtLeast(10f)
    val sizePx = (radiusPx * 2.5f).toInt().coerceAtLeast(24)
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val centerPx = sizePx / 2f

    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(
            85,
            android.graphics.Color.red(colorArgb),
            android.graphics.Color.green(colorArgb),
            android.graphics.Color.blue(colorArgb)
        )
        style = Paint.Style.FILL
    }
    canvas.drawCircle(centerPx, centerPx, radiusPx * 1.18f, haloPaint)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorArgb
        style = Paint.Style.FILL
    }
    canvas.drawCircle(centerPx, centerPx, radiusPx * 0.78f, fillPaint)

    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 2.2f * density
    }
    canvas.drawCircle(centerPx, centerPx, radiusPx * 0.78f, strokePaint)

    return BitmapDrawable(context.resources, bitmap)
}

/**
 * Kurum karşılaştırma (Root) ve bildiri önizleme (Bireysel) için tekrar kullanılabilir osmdroid pin haritası.
 */
@Composable
fun CompactOsmPinMapCard(
    pins: List<OsmPinSpec>,
    modifier: Modifier = Modifier,
    height: Dp = 185.dp,
    focusLatLon: Pair<Double, Double>? = null,
    focusZoom: Double = 15.0,
    onMapTap: ((Double, Double) -> Unit)? = null,
    onPinTap: ((OsmPinSpec) -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var mapViewInstance by remember { mutableStateOf<MapView?>(null) }
    var isDetached by remember { mutableStateOf(false) }

    val latestOnMapTap by rememberUpdatedState(onMapTap)
    val latestOnPinTap by rememberUpdatedState(onPinTap)

    remember {
        EnsureOsmPickerConfig(context)
        true
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val currentMap = mapViewInstance ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_RESUME -> runCatching { currentMap.onResume() }
                Lifecycle.Event.ON_PAUSE -> runCatching { currentMap.onPause() }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            isDetached = true
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { mapViewInstance?.onPause() }
            runCatching { mapViewInstance?.onDetach() }
            mapViewInstance = null
        }
    }

    LaunchedEffect(focusLatLon, focusZoom, mapViewInstance) {
        if (isDetached) return@LaunchedEffect
        val target = focusLatLon ?: return@LaunchedEffect
        val currentMap = mapViewInstance ?: return@LaunchedEffect
        runCatching {
            currentMap.controller.animateTo(GeoPoint(target.first, target.second), focusZoom, 450L)
        }
    }

    LaunchedEffect(pins, mapViewInstance) {
        if (isDetached) return@LaunchedEffect
        val currentMap = mapViewInstance ?: return@LaunchedEffect
        if (currentMap.repository == null) return@LaunchedEffect

        val eventOverlays = currentMap.overlays.filterIsInstance<MapEventsOverlay>()
        currentMap.overlays.clear()
        currentMap.overlays.addAll(eventOverlays)

        pins.forEach { pinSpec ->
            val marker = Marker(currentMap).apply {
                id = pinSpec.pinId
                position = GeoPoint(pinSpec.latitude, pinSpec.longitude)
                title = pinSpec.title
                snippet = pinSpec.snippet
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = CreateColoredPinDrawable(context, pinSpec.colorArgb, pinSpec.radiusDp)
                setOnMarkerClickListener { clickedMarker, _ ->
                    latestOnPinTap?.invoke(pinSpec)
                    runCatching { clickedMarker.showInfoWindow() }
                    true
                }
            }
            currentMap.overlays.add(marker)
        }

        if (focusLatLon == null && pins.size >= 2) {
            val minLat = pins.minOf { item -> item.latitude }
            val maxLat = pins.maxOf { item -> item.latitude }
            val minLon = pins.minOf { item -> item.longitude }
            val maxLon = pins.maxOf { item -> item.longitude }
            val latPadding = ((maxLat - minLat) * 0.25).coerceAtLeast(0.004)
            val lonPadding = ((maxLon - minLon) * 0.25).coerceAtLeast(0.004)
            runCatching {
                val bounds = BoundingBox(
                    maxLat + latPadding,
                    maxLon + lonPadding,
                    minLat - latPadding,
                    minLon - lonPadding
                )
                currentMap.post {
                    runCatching {
                        currentMap.zoomToBoundingBox(bounds, true, 64)
                        if (currentMap.zoomLevelDouble > MAX_PREVIEW_ZOOM) {
                            currentMap.controller.setZoom(MAX_PREVIEW_ZOOM)
                        }
                    }
                }
            }
        } else if (focusLatLon == null && pins.size == 1) {
            runCatching {
                currentMap.controller.setCenter(GeoPoint(pins.first().latitude, pins.first().longitude))
                currentMap.controller.setZoom(focusZoom)
            }
        }
        runCatching { currentMap.invalidate() }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
            .background(Color(0xFF061B1F))
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { viewContext ->
                EnsureOsmPickerConfig(viewContext)
                MapView(viewContext).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                    controller.setZoom(focusZoom)
                    val initialCenter = focusLatLon
                        ?: pins.firstOrNull()?.let { firstPin -> Pair(firstPin.latitude, firstPin.longitude) }
                        ?: Pair(DEFAULT_TURKEY_LAT, DEFAULT_TURKEY_LON)
                    controller.setCenter(GeoPoint(initialCenter.first, initialCenter.second))

                    val tapOverlay = MapEventsOverlay(
                        object : MapEventsReceiver {
                            override fun singleTapConfirmedHelper(geoPoint: GeoPoint?): Boolean {
                                if (geoPoint != null && latestOnMapTap != null) {
                                    latestOnMapTap?.invoke(geoPoint.latitude, geoPoint.longitude)
                                    return true
                                }
                                return false
                            }

                            override fun longPressHelper(geoPoint: GeoPoint?): Boolean = false
                        }
                    )
                    overlays.add(tapOverlay)
                    onResume()
                    mapViewInstance = this
                }
            }
        )
    }
}

/**
 * Kurumsal ilk kayıt ve konum değişiklik talepleri için haritadan pin + açık adres seçici pencere.
 */
@Composable
fun LocationPickerMapDialog(
    isOpen: Boolean,
    title: String = "Haritadan Kurum Konumu Seç",
    initialLatitude: Double? = null,
    initialLongitude: Double? = null,
    initialProvince: String = "",
    initialDistrict: String = "",
    initialAddress: String = "",
    onDismiss: () -> Unit,
    onLocationConfirmed: (LocationPickerResult) -> Unit
) {
    if (!isOpen) return

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val locationProvider = remember { CurrentLocationProvider() }

    var selectedLat by remember(isOpen, initialLatitude) {
        mutableStateOf(initialLatitude ?: DEFAULT_TURKEY_LAT)
    }
    var selectedLon by remember(isOpen, initialLongitude) {
        mutableStateOf(initialLongitude ?: DEFAULT_TURKEY_LON)
    }
    var hasSelectedPin by remember(isOpen, initialLatitude, initialLongitude) {
        mutableStateOf(initialLatitude != null && initialLongitude != null)
    }
    var focusTarget by remember(isOpen, initialLatitude, initialLongitude) {
        mutableStateOf(
            if (initialLatitude != null && initialLongitude != null) Pair(initialLatitude, initialLongitude)
            else Pair(DEFAULT_TURKEY_LAT, DEFAULT_TURKEY_LON)
        )
    }

    var searchQuery by remember(isOpen) { mutableStateOf("") }
    var isSearching by remember(isOpen) { mutableStateOf(false) }
    var isGeocoding by remember(isOpen) { mutableStateOf(false) }
    var provinceInput by remember(isOpen, initialProvince) { mutableStateOf(initialProvince) }
    var districtInput by remember(isOpen, initialDistrict) { mutableStateOf(initialDistrict) }
    var addressInput by remember(isOpen, initialAddress) { mutableStateOf(initialAddress) }
    var validationError by remember(isOpen) { mutableStateOf<String?>(null) }

    val resolvePinAddress: (Double, Double) -> Unit = { latValue, lonValue ->
        selectedLat = latValue
        selectedLon = lonValue
        hasSelectedPin = true
        validationError = null
        coroutineScope.launch {
            isGeocoding = true
            val resolved = runCatching {
                NominatimGeocodingService.ReverseGeocode(latValue, lonValue)
            }.getOrNull()
            if (resolved != null) {
                if (resolved.city.isNotBlank()) provinceInput = resolved.city
                if (resolved.district.isNotBlank()) districtInput = resolved.district
                if (resolved.displayName.isNotBlank()) {
                    addressInput = resolved.displayName
                } else if (resolved.primaryTitle.isNotBlank()) {
                    addressInput = listOf(resolved.primaryTitle, resolved.district, resolved.city)
                        .filter { token -> token.isNotBlank() }
                        .joinToString(", ")
                }
            }
            isGeocoding = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f)
                .clip(RoundedCornerShape(22.dp))
                .border(1.dp, BorderMedium, RoundedCornerShape(22.dp)),
            color = ScreenBase
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )
                        Text(
                            text = "Haritaya dokunarak pini yerleştirin ve açık adresi doğrulayın.",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat", tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text("Adres, ilçe veya koordinat ara", fontSize = 11.5.sp, color = TextTertiary)
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MabisCyanSecondary,
                            unfocusedBorderColor = BorderSubtle,
                            focusedTextColor = TextPure,
                            unfocusedTextColor = TextPure,
                            focusedContainerColor = Color(0xFF061E22),
                            unfocusedContainerColor = Color(0xFF061E22)
                        )
                    )
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MabisCyanSecondary.copy(alpha = 0.2f))
                            .border(1.dp, MabisCyanSecondary.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .clickable {
                                val trimmedQuery = searchQuery.trim()
                                if (trimmedQuery.isBlank() || isSearching) return@clickable
                                coroutineScope.launch {
                                    isSearching = true
                                    val results = runCatching {
                                        NominatimGeocodingService.SearchPlaces(trimmedQuery)
                                    }.getOrDefault(emptyList())
                                    isSearching = false
                                    val firstResult = results.firstOrNull()
                                    if (firstResult != null) {
                                        focusTarget = Pair(firstResult.latitude, firstResult.longitude)
                                        selectedLat = firstResult.latitude
                                        selectedLon = firstResult.longitude
                                        hasSelectedPin = true
                                        if (firstResult.city.isNotBlank()) provinceInput = firstResult.city
                                        if (firstResult.district.isNotBlank()) districtInput = firstResult.district
                                        if (firstResult.displayName.isNotBlank()) addressInput = firstResult.displayName
                                        validationError = null
                                    } else {
                                        validationError = "Aranan adres bulunamadı; haritaya dokunarak pin bırakabilirsiniz."
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSearching) {
                            CircularProgressIndicator(
                                color = MabisCyanSecondary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(Icons.Default.Search, contentDescription = "Ara", tint = MabisCyanSecondary)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MabisGreenPrimary.copy(alpha = 0.16f))
                            .border(1.dp, MabisGreenPrimary.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .clickable {
                                if (!locationProvider.HasLocationPermission(context)) {
                                    validationError = "GPS kullanmak için uygulama konum izni gereklidir."
                                    return@clickable
                                }
                                coroutineScope.launch {
                                    val rawGps = runCatching {
                                        locationProvider.DetectRawCoordinates(context)
                                    }.getOrNull()
                                    if (rawGps is RawLocationResult.Success) {
                                        focusTarget = Pair(rawGps.latitude, rawGps.longitude)
                                        resolvePinAddress(rawGps.latitude, rawGps.longitude)
                                    } else {
                                        validationError = "Konum alınamadı. Haritaya dokunarak pini seçebilirsiniz."
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = "Konumum", tint = MabisGreenPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                val pickerPins = if (hasSelectedPin) {
                    listOf(
                        OsmPinSpec(
                            pinId = "selected_facility_pin",
                            latitude = selectedLat,
                            longitude = selectedLon,
                            title = "Seçilen Kurum Konumu",
                            snippet = addressInput.take(80),
                            colorArgb = android.graphics.Color.parseColor("#00E676"),
                            radiusDp = 12f
                        )
                    )
                } else {
                    emptyList()
                }

                CompactOsmPinMapCard(
                    pins = pickerPins,
                    height = 240.dp,
                    focusLatLon = focusTarget,
                    focusZoom = DEFAULT_PICKER_ZOOM,
                    onMapTap = { tappedLat, tappedLon ->
                        focusTarget = Pair(tappedLat, tappedLon)
                        resolvePinAddress(tappedLat, tappedLon)
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = if (hasSelectedPin) MabisGreenPrimary else TextTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (hasSelectedPin) {
                                String.format(Locale.US, "Seçili Pin: %.5f, %.5f", selectedLat, selectedLon)
                            } else {
                                "Henüz pin seçilmedi (haritaya dokunun)"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasSelectedPin) MabisGreenPrimary else TextSecondary
                        )
                    }
                    if (isGeocoding) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            CircularProgressIndicator(
                                color = MabisCyanSecondary,
                                strokeWidth = 1.6.dp,
                                modifier = Modifier.size(12.dp)
                            )
                            Text("Adres çözümleniyor...", fontSize = 10.sp, color = MabisCyanSecondary)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProfileInputField(
                            label = "İl",
                            value = provinceInput,
                            onValueChange = { provinceInput = it },
                            modifier = Modifier.weight(1f)
                        )
                        ProfileInputField(
                            label = "İlçe",
                            value = districtInput,
                            onValueChange = { districtInput = it },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    ProfileInputField(
                        label = "Açık Adres (Vatandaşlara da gösterilir)",
                        value = addressInput,
                        onValueChange = { addressInput = it },
                        singleLine = false,
                        maxLines = 3
                    )

                    if (!validationError.isNullOrBlank()) {
                        Text(
                            text = validationError ?: "",
                            fontSize = 11.sp,
                            color = Color(0xFFFF6B6B)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextSecondary),
                        border = BorderStroke(1.dp, BorderSubtle),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Vazgeç")
                    }
                    Button(
                        onClick = {
                            if (!hasSelectedPin) {
                                validationError = "Lütfen haritadan kurum konumunu işaretleyin."
                                return@Button
                            }
                            if (provinceInput.trim().length < 2 || districtInput.trim().length < 2) {
                                validationError = "Lütfen il ve ilçe bilgisini doldurun."
                                return@Button
                            }
                            if (addressInput.trim().length < 5) {
                                validationError = "Lütfen en az 5 karakterli açık adres yazın."
                                return@Button
                            }
                            onLocationConfirmed(
                                LocationPickerResult(
                                    latitude = selectedLat,
                                    longitude = selectedLon,
                                    province = provinceInput.trim(),
                                    district = districtInput.trim(),
                                    address = addressInput.trim()
                                )
                            )
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MabisGreenPrimary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Konumu Onayla", color = Color(0xFF031410), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
