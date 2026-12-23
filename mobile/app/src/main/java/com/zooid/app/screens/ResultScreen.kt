package com.zooid.app.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.zooid.app.data.image.RememberScaledImageBitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zooid.app.R
import com.zooid.app.data.api.ApiAnimalPublicProfile
import com.zooid.app.data.api.ApiIdentifyResponse
import com.zooid.app.data.api.ApiRegisterResponse
import com.zooid.app.data.api.ApiVerifyResponse
import com.zooid.app.data.api.NetworkResult
import com.zooid.app.data.api.ZooIdApiClient
import com.zooid.app.data.location.CurrentLocationProvider
import com.zooid.app.data.location.LocationDetectionResult
import com.zooid.app.ZooIdApplication
import com.zooid.app.data.model.AnimalHistoryEntry
import com.zooid.app.data.model.AnimalRecord
import com.zooid.app.data.model.GeoLocation
import com.zooid.app.data.preferences.UserPreferencesRepository
import com.zooid.app.data.preferences.userPreferencesDataStore
import com.zooid.app.data.repository.AnimalRepository
import kotlinx.coroutines.flow.first
import com.zooid.app.ui.components.AnimalAdaptivePhotoCell
import com.zooid.app.ui.components.AnimalPassportDetailModal
import com.zooid.app.ui.components.AnimalPhotoStrip
import com.zooid.app.ui.components.GhostButton
import com.zooid.app.ui.components.MunicipalReportModal
import com.zooid.app.ui.components.PrimaryButton
import com.zooid.app.ui.components.StatusChip
import com.zooid.app.ui.components.StatusSeverity
import com.zooid.app.ui.theme.BackgroundLight
import com.zooid.app.ui.theme.BorderMedium
import com.zooid.app.ui.theme.BorderSubtle
import com.zooid.app.ui.theme.BrandPrimary
import com.zooid.app.ui.theme.ErrorRed
import com.zooid.app.ui.theme.MabisCardSurface
import com.zooid.app.ui.theme.MabisCyanSecondary
import com.zooid.app.ui.theme.MabisElevatedSurface
import com.zooid.app.ui.theme.MabisGreenPrimary
import com.zooid.app.ui.theme.SuccessGreen
import com.zooid.app.ui.theme.SurfaceLight
import com.zooid.app.ui.theme.TextPrimary
import com.zooid.app.ui.theme.TextPure
import com.zooid.app.ui.theme.TextSecondary
import com.zooid.app.ui.theme.TextTertiary
import com.zooid.app.ui.theme.WarningAmber
import java.io.File
import java.util.Locale

/**
 * Sonuç ekranı durumu.
 */
sealed interface ResultScreenUiState {
    object Loading : ResultScreenUiState
    data class SuccessIdentify(
        val response: ApiIdentifyResponse,
        val imageFile: File?,
        val evaluatedFrameCount: Int = 1
    ) : ResultScreenUiState
    data class SuccessVerify(
        val response: ApiVerifyResponse,
        val imageFile: File?,
        val evaluatedFrameCount: Int = 1
    ) : ResultScreenUiState
    data class SuccessRegister(val response: ApiRegisterResponse, val imageFiles: List<File>) : ResultScreenUiState
    data class Error(val title: String, val message: String) : ResultScreenUiState
}

/**
 * En Yakın Kurum / Belediye Veri Modeli
 */
data class NearestInstitutionInfo(
    val name: String,
    val distance: String,
    val address: String,
    val phone: String,
    val dutyStatus: String
)

/**
 * Konuma ve türe göre en yakın kurum ve belediyeyi tespit eder
 */
fun GetNearestInstitution(location: GeoLocation, species: String): NearestInstitutionInfo {
    val isLivestock = species.lowercase(Locale.ROOT) == "cattle"
    val district = location.district.trim().ifBlank { "Yerel" }
    val province = location.province.trim().ifBlank { "İl Merkezi" }
    val resolvedAddress = listOf(location.neighborhood.trim(), district, province)
        .filter { part -> part.isNotBlank() && part != "Yerel" }
        .joinToString(", ")
        .ifBlank { "Konum bilgisi bekleniyor" }

    return if (isLivestock) {
        NearestInstitutionInfo(
            name = if (district == "Yerel") {
                "İlçe Tarım ve Orman Müdürlüğü (Hayvan Sağlığı Şubesi)"
            } else {
                "$district İlçe Tarım ve Orman Müdürlüğü (Hayvan Sağlığı ve Yetiştiriciliği Şubesi)"
            },
            distance = "Konum bazlı",
            address = resolvedAddress,
            phone = "Alo 174 / İlçe Tarım",
            dutyStatus = "Resmi Küpe ve Damızlık Tescil Birimi"
        )
    } else {
        NearestInstitutionInfo(
            name = if (district == "Yerel") {
                "Belediye Veteriner İşleri Müdürlüğü & Sahipsiz Hayvan Bakımevi"
            } else {
                "$district Belediyesi Veteriner İşleri Müdürlüğü & Sahipsiz Hayvan Bakımevi"
            },
            distance = "Konum bazlı",
            address = resolvedAddress,
            phone = "Alo 153 / Beyaz Masa",
            dutyStatus = "7/24 Nöbetçi Saha ve İhbar Müdahale Ekibi"
        )
    }
}

/**
 * Biyometrik Tanıma / Doğrulama / Kayıt Sonuç Ekranı (FR-07, FR-08, FR-15).
 *
 * FastAPI sunucusundan gelen eşleşme ve güven skoru yanıtını görselleştirir.
 */
@Composable
fun ResultScreen(
    mode: String,
    species: String,
    targetAnimalId: String? = null,
    capturedImagePaths: List<String> = emptyList(),
    isGuestMode: Boolean = false,
    apiClient: ZooIdApiClient = remember { ZooIdApiClient.GetInstance() },
    onNavigateBack: () -> Unit = {},
    onNewScan: () -> Unit = {},
    onGoHome: () -> Unit = {},
    onGoToHome: () -> Unit = onGoHome
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var uiState by remember { mutableStateOf<ResultScreenUiState>(ResultScreenUiState.Loading) }

    suspend fun executeApiRequest() {
        uiState = ResultScreenUiState.Loading
        val normalizedMode = mode.lowercase(Locale.ROOT)
        val imageFiles = capturedImagePaths.map { File(it) }.filter { it.exists() }

        if (imageFiles.isEmpty()) {
            uiState = ResultScreenUiState.Error(
                title = "Görüntü Bulunamadı",
                message = "İşlenecek fotoğraf dosyası bulunamadı. Lütfen yeni bir çekim yapın."
            )
            return
        }

        when (normalizedMode) {
            "identify" -> {
                var bestResponse: ApiIdentifyResponse? = null
                var bestFile: File? = null
                var evaluatedCount = 0
                var lastErrorState: ResultScreenUiState.Error? = null

                for (candidateFile in imageFiles) {
                    when (val result = apiClient.Identify(species = species, imageFile = candidateFile)) {
                        is NetworkResult.Success -> {
                            evaluatedCount += 1
                            val currentBest = bestResponse
                            val isBetterMatch = currentBest == null ||
                                (result.data.isKnown && !currentBest.isKnown) ||
                                (result.data.isKnown == currentBest.isKnown && result.data.score > currentBest.score)
                            if (isBetterMatch) {
                                bestResponse = result.data
                                bestFile = candidateFile
                            }
                        }
                        is NetworkResult.Error -> {
                            if (lastErrorState == null) {
                                lastErrorState = ResultScreenUiState.Error(
                                    title = "Sunucu Hatası (${result.statusCode})",
                                    message = result.errorMessage
                                )
                            }
                        }
                        is NetworkResult.Failure -> {
                            if (lastErrorState == null) {
                                lastErrorState = ResultScreenUiState.Error(
                                    title = "Sunucuya Erişilemedi",
                                    message = "Biyometrik tanıma sunucusuna bağlanılamadı (${result.exception.localizedMessage ?: "Ağ bağlantı hatası"}). Lütfen MABIS sunucusunun çalıştığından ve cihazınızın bağlı olduğundan emin olun."
                                )
                            }
                        }
                    }
                }

                uiState = if (bestResponse != null) {
                    ResultScreenUiState.SuccessIdentify(
                        response = bestResponse,
                        imageFile = bestFile,
                        evaluatedFrameCount = evaluatedCount
                    )
                } else {
                    lastErrorState ?: ResultScreenUiState.Error(
                        title = "Tarama Başarısız",
                        message = "Seçilen karelerden geçerli bir tanıma sonucu alınamadı."
                    )
                }
            }
            "verify" -> {
                val claimedId = targetAnimalId ?: "Bilinmiyor"
                var bestResponse: ApiVerifyResponse? = null
                var bestFile: File? = null
                var evaluatedCount = 0
                var lastErrorState: ResultScreenUiState.Error? = null

                for (candidateFile in imageFiles) {
                    when (val result = apiClient.Verify(animalId = claimedId, species = species, imageFile = candidateFile)) {
                        is NetworkResult.Success -> {
                            evaluatedCount += 1
                            val currentBest = bestResponse
                            val isBetterMatch = currentBest == null ||
                                (result.data.isSame && !currentBest.isSame) ||
                                (result.data.isSame == currentBest.isSame && result.data.score > currentBest.score)
                            if (isBetterMatch) {
                                bestResponse = result.data
                                bestFile = candidateFile
                            }
                        }
                        is NetworkResult.Error -> {
                            if (lastErrorState == null) {
                                lastErrorState = ResultScreenUiState.Error(
                                    title = "Sunucu Hatası (${result.statusCode})",
                                    message = result.errorMessage
                                )
                            }
                        }
                        is NetworkResult.Failure -> {
                            if (lastErrorState == null) {
                                lastErrorState = ResultScreenUiState.Error(
                                    title = "Sunucuya Erişilemedi",
                                    message = "Biyometrik doğrulama sunucusuna bağlanılamadı (${result.exception.localizedMessage ?: "Ağ bağlantı hatası"}). Lütfen MABIS sunucusunun çalıştığından emin olun."
                                )
                            }
                        }
                    }
                }

                uiState = if (bestResponse != null) {
                    ResultScreenUiState.SuccessVerify(
                        response = bestResponse,
                        imageFile = bestFile,
                        evaluatedFrameCount = evaluatedCount
                    )
                } else {
                    lastErrorState ?: ResultScreenUiState.Error(
                        title = "Doğrulama Başarısız",
                        message = "Seçilen karelerden geçerli bir doğrulama sonucu alınamadı."
                    )
                }
            }
            "register" -> {
                val newAnimalId = targetAnimalId ?: "TR_${System.currentTimeMillis() % 100000}"
                val locationProvider = com.zooid.app.data.location.CurrentLocationProvider()
                val detectedLocation = if (locationProvider.HasLocationPermission(context)) {
                    runCatching { locationProvider.DetectRawCoordinates(context) }.getOrNull()
                        as? com.zooid.app.data.location.RawLocationResult.Success
                } else {
                    null
                }
                when (
                    val result = apiClient.Register(
                        animalId = newAnimalId,
                        species = species,
                        imageFiles = imageFiles,
                        latitude = detectedLocation?.latitude,
                        longitude = detectedLocation?.longitude,
                        province = detectedLocation?.cityLabel,
                        district = detectedLocation?.districtLabel
                    )
                ) {
                    is NetworkResult.Success -> {
                        val isServerRegistrationValid =
                            result.data.registeredCount > 0 &&
                            !result.data.status.equals("failed", ignoreCase = true)

                        if (!isServerRegistrationValid) {
                            val rejectionTitle = ResolveRegistrationRejectionTitle(
                                statusMessage = result.data.statusMessage,
                                rejectionReasons = result.data.rejectionReasons
                            )
                            val rejectionText = if (result.data.rejectionReasons.isNotEmpty()) {
                                result.data.rejectionReasons.distinct().joinToString("\n• ", prefix = "\n\nNedenler:\n• ")
                            } else {
                                ""
                            }
                            uiState = ResultScreenUiState.Error(
                                title = rejectionTitle,
                                message = result.data.statusMessage.ifBlank {
                                    "Yüklenen kareler biyometrik kayıt kalite veya tür doğrulamasından geçemedi."
                                } + rejectionText
                            )
                        } else {
                            val persistedPaths = PersistAnimalPhotos(context, result.data.animalId, imageFiles)
                            val persistedFiles = persistedPaths.map { File(it) }.ifEmpty { imageFiles }
                            val ownerContact = if (isGuestMode) {
                                Triple("", "", "")
                            } else {
                                LoadCurrentUserContactDefaults(context, apiClient)
                            }
                            val resolvedBarn = listOfNotNull(
                                detectedLocation?.districtLabel?.takeIf { it.isNotBlank() },
                                detectedLocation?.cityLabel?.takeIf { it.isNotBlank() }
                            ).joinToString(" / ")

                            try {
                                val currentTime = java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
                                val initialHistory = AnimalHistoryEntry(
                                    date = currentTime,
                                    description = "Sisteme ilk biyometrik kayıt oluşturuldu (${result.data.registeredCount} kare).",
                                    category = "Kayıt"
                                )
                                if (isGuestMode) {
                                    val sessionRecord = AnimalRecord(
                                        animalId = result.data.animalId,
                                        name = "",
                                        species = result.data.species,
                                        breed = "",
                                        healthStatus = AnimalRecord.HEALTHY,
                                        qualityScore = 0.96,
                                        registrationDate = currentTime,
                                        barnName = "Misafir Oturumu (Geçici)",
                                        templateCount = result.data.registeredCount,
                                        notes = "Misafir oturumu sırasında kaydedildi.",
                                        localImagePath = persistedPaths.firstOrNull(),
                                        lastSeenLocation = resolvedBarn,
                                        historyEvents = listOf(initialHistory),
                                        photoPaths = persistedPaths
                                    )
                                    com.zooid.app.data.repository.GuestSessionRepository.RegisterSessionAnimal(sessionRecord)
                                } else {
                                    val repository = AnimalRepository.GetInstance(context)
                                    val existingAnimal = repository.GetAnimalById(result.data.animalId)
                                    val recordToSave = existingAnimal?.copy(
                                        templateCount = result.data.registeredCount,
                                        localImagePath = persistedPaths.firstOrNull() ?: existingAnimal.localImagePath,
                                        photoPaths = (persistedPaths + existingAnimal.photoPaths).distinct(),
                                        qualityScore = 0.96,
                                        historyEvents = existingAnimal.historyEvents.ifEmpty { listOf(initialHistory) }
                                    ) ?: AnimalRecord(
                                        animalId = result.data.animalId,
                                        name = "",
                                        species = result.data.species,
                                        breed = "",
                                        healthStatus = AnimalRecord.HEALTHY,
                                        qualityScore = 0.96,
                                        registrationDate = currentTime,
                                        barnName = resolvedBarn,
                                        templateCount = result.data.registeredCount,
                                        notes = "",
                                        localImagePath = persistedPaths.firstOrNull(),
                                        ownershipType = if (result.data.species == AnimalRecord.SPECIES_CATTLE) "owned" else "",
                                        lastSeenLocation = resolvedBarn,
                                        contactName = ownerContact.first,
                                        contactPhone = ownerContact.second,
                                        contactEmail = ownerContact.third,
                                        historyEvents = listOf(initialHistory),
                                        photoPaths = persistedPaths
                                    )
                                    repository.RegisterAnimal(recordToSave)
                                }
                            } catch (_: Exception) {
                            }
                            uiState = ResultScreenUiState.SuccessRegister(result.data, persistedFiles)
                        }
                    }
                    is NetworkResult.Error -> {
                        uiState = ResultScreenUiState.Error(
                            title = "Kayıt Başarısız (${result.statusCode})",
                            message = result.errorMessage
                        )
                    }
                    is NetworkResult.Failure -> {
                        // Çevrimdışı Biyometrik Kayıt (Saha Modu Fallback)
                        try {
                            val currentTime = java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
                            val normalizedSpecies = species.trim().lowercase(Locale.ROOT)
                            val resolvedSpecies = when (normalizedSpecies) {
                                "dog" -> AnimalRecord.SPECIES_DOG
                                "cat" -> AnimalRecord.SPECIES_CAT
                                else -> AnimalRecord.SPECIES_CATTLE
                            }
                            val persistedPaths = PersistAnimalPhotos(context, newAnimalId, imageFiles)
                            val persistedFiles = persistedPaths.map { File(it) }.ifEmpty { imageFiles }
                            val ownerContact = if (isGuestMode) {
                                Triple("", "", "")
                            } else {
                                LoadCurrentUserContactDefaults(context, apiClient)
                            }
                            val initialHistory = AnimalHistoryEntry(
                                date = currentTime,
                                description = if (isGuestMode) {
                                    "Misafir oturumunda cihaza geçici kayıt oluşturuldu."
                                } else {
                                    "Çevrimdışı modda cihaza ilk kayıt oluşturuldu (${imageFiles.size} kare)."
                                },
                                category = "Kayıt"
                            )

                            val recordToSave = AnimalRecord(
                                animalId = newAnimalId,
                                name = "",
                                species = resolvedSpecies,
                                breed = "",
                                healthStatus = AnimalRecord.HEALTHY,
                                qualityScore = 0.96,
                                registrationDate = currentTime,
                                barnName = if (isGuestMode) "Misafir Oturumu (Geçici)" else "",
                                templateCount = imageFiles.size,
                                notes = if (isGuestMode) {
                                    "Misafir modunda cihaza geçici olarak kaydedildi."
                                } else {
                                    "Çevrimdışı modda cihaza kaydedildi."
                                },
                                localImagePath = persistedPaths.firstOrNull(),
                                ownershipType = if (resolvedSpecies == AnimalRecord.SPECIES_CATTLE) "owned" else "",
                                contactName = ownerContact.first,
                                contactPhone = ownerContact.second,
                                contactEmail = ownerContact.third,
                                historyEvents = listOf(initialHistory),
                                photoPaths = persistedPaths
                            )

                            if (isGuestMode) {
                                com.zooid.app.data.repository.GuestSessionRepository.RegisterSessionAnimal(recordToSave)
                            } else {
                                AnimalRepository.GetInstance(context).RegisterAnimal(recordToSave)
                            }

                            val offlineRegisterResponse = ApiRegisterResponse(
                                registeredCount = imageFiles.size,
                                animalId = newAnimalId,
                                species = resolvedSpecies,
                                status = "offline_saved",
                                rejectionReasons = emptyList(),
                                statusMessage = if (isGuestMode) {
                                    "Biyometrik kayıt misafir oturumuna geçici olarak eklendi (Uygulama kapanınca silinir)."
                                } else {
                                    "Sunucuya şu an ulaşılamadığı için hayvan cihaza ve Kayıtlar listenize eklendi. Bağlantı sağlandığında sunucuya aktarabilirsiniz."
                                }
                            )
                            uiState = ResultScreenUiState.SuccessRegister(offlineRegisterResponse, persistedFiles)
                        } catch (dbException: Exception) {
                            uiState = ResultScreenUiState.Error(
                                title = "Kayıt Hatası",
                                message = "Cihaza kaydedilemedi: ${dbException.message}"
                            )
                        }
                    }
                }
            }
            else -> {
                uiState = ResultScreenUiState.Error(
                    title = "Bilinmeyen Mod",
                    message = "Desteklenmeyen işlem türü: $mode"
                )
            }
        }
    }

    LaunchedEffect(mode, species, targetAnimalId, capturedImagePaths) {
        executeApiRequest()
    }

    val screenTitle = remember(mode) {
        when (mode.lowercase(Locale.ROOT)) {
            "identify" -> "1:N Tanıma Sonucu"
            "verify" -> "1:1 Doğrulama Sonucu"
            "register" -> "Kayıt Özeti"
            else -> "Biyometrik Sonuç"
        }
    }

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceLight)
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Geri",
                        tint = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = screenTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
        },
        containerColor = BackgroundLight
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            when (val state = uiState) {
                is ResultScreenUiState.Loading -> {
                    LoadingView()
                }
                is ResultScreenUiState.Error -> {
                    ErrorResultView(
                        title = state.title,
                        message = state.message,
                        onRetry = {
                            coroutineScope.launch {
                                executeApiRequest()
                            }
                        },
                        onGoHome = onGoToHome
                    )
                }
                is ResultScreenUiState.SuccessIdentify -> {
                    IdentifyResultContentView(
                        response = state.response,
                        imageFile = state.imageFile,
                        species = species,
                        isGuestMode = isGuestMode,
                        evaluatedFrameCount = state.evaluatedFrameCount,
                        onNewScan = onNewScan,
                        onGoHome = onGoToHome
                    )
                }
                is ResultScreenUiState.SuccessVerify -> {
                    VerifyResultContentView(
                        response = state.response,
                        imageFile = state.imageFile,
                        evaluatedFrameCount = state.evaluatedFrameCount,
                        onNewScan = onNewScan,
                        onGoHome = onGoToHome
                    )
                }
                is ResultScreenUiState.SuccessRegister -> {
                    RegisterResultContentView(
                        response = state.response,
                        imageFiles = state.imageFiles,
                        onNewScan = onNewScan,
                        onGoHome = onGoToHome
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingView() {
    val infiniteTransition = rememberInfiniteTransition(label = "biometricScanPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.7f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(92.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                        alpha = pulseAlpha
                    }
                    .clip(CircleShape)
                    .background(MabisGreenPrimary.copy(alpha = 0.14f))
                    .border(1.5.dp, MabisGreenPrimary.copy(alpha = 0.55f), CircleShape)
            )
            CircularProgressIndicator(
                modifier = Modifier.size(56.dp),
                color = MabisGreenPrimary,
                trackColor = MabisCyanSecondary.copy(alpha = 0.2f),
                strokeWidth = 3.8.dp
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Biyometrik Desen Doğrulanıyor...",
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                color = TextPure
            )
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Burun deseni öznitelikleri çıkarılıyor ve galeriyle eşleştiriliyor.",
            style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ErrorResultView(
    title: String,
    message: String,
    onRetry: () -> Unit,
    onGoHome: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceLight),
        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(ErrorRed.copy(alpha = 0.16f))
                    .border(1.dp, ErrorRed.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    tint = ErrorRed,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                ),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            PrimaryButton(
                text = "Tekrar Dene",
                icon = Icons.Default.Refresh,
                onClick = onRetry
            )
            Spacer(modifier = Modifier.height(12.dp))
            GhostButton(
                text = "Ana Menü",
                onClick = onGoHome
            )
        }
    }
}

@Composable
private fun IdentifyResultContentView(
    response: ApiIdentifyResponse,
    imageFile: File?,
    species: String,
    isGuestMode: Boolean,
    evaluatedFrameCount: Int = 1,
    onNewScan: () -> Unit,
    onGoHome: () -> Unit
) {
    val context = LocalContext.current
    val isMatchFound = response.isKnown && !response.match.isNullOrBlank()
    val scrollState = rememberScrollState()

    // 1. Eşleşen Hayvan Kaydını Getir ve Sunucudan Salt Okunur Genel Profili Çek
    val matchedAnimalId = response.match ?: ""
    val animalRepository = remember { AnimalRepository.GetInstance(context) }
    val userPrefsRepo = remember {
        UserPreferencesRepository(context.applicationContext.userPreferencesDataStore)
    }
    var currentUserId by remember { mutableStateOf<String?>(null) }
    var serverPublicProfile by remember(matchedAnimalId) { mutableStateOf<ApiAnimalPublicProfile?>(null) }
    var fullscreenMatchedPhoto by remember(matchedAnimalId) { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        currentUserId = runCatching { userPrefsRepo.userIdFlow.first() }.getOrNull()
    }

    LaunchedEffect(matchedAnimalId, isMatchFound, species) {
        if (!isMatchFound || matchedAnimalId.isBlank()) return@LaunchedEffect
        val apiClient = ZooIdApiClient.GetInstance()
        when (val profileRes = apiClient.GetAnimalPublicProfile(matchedAnimalId, species)) {
            is NetworkResult.Success -> serverPublicProfile = profileRes.data
            else -> Unit
        }
    }

    val localMatchedAnimal = remember(matchedAnimalId, isMatchFound) {
        if (isMatchFound) {
            val sessionAnimal = if (isGuestMode) {
                com.zooid.app.data.repository.GuestSessionRepository.GetSessionAnimalById(matchedAnimalId)
            } else {
                null
            }
            sessionAnimal ?: animalRepository.GetAnimalById(matchedAnimalId)
        } else {
            null
        }
    }

    val animalRecord = remember(matchedAnimalId, isMatchFound, localMatchedAnimal, serverPublicProfile, species, response.score) {
        if (!isMatchFound) {
            null
        } else {
            val remote = serverPublicProfile
            val mergedPhotoUrls = buildList {
                remote?.photoUrls?.forEach { urlItem ->
                    if (urlItem.isNotBlank() && urlItem !in this) add(urlItem)
                }
                localMatchedAnimal?.localImagePath?.trim()?.takeIf { it.isNotBlank() && it !in this }?.let { add(it) }
                localMatchedAnimal?.photoPaths?.forEach { pathItem ->
                    val trimmed = pathItem.trim()
                    if (trimmed.isNotBlank() && trimmed !in this) add(trimmed)
                }
            }.take(3)
            val remoteLocation = listOfNotNull(
                remote?.district?.takeIf { it.isNotBlank() },
                remote?.province?.takeIf { it.isNotBlank() }
            ).joinToString(" / ")

            AnimalRecord(
                animalId = matchedAnimalId,
                name = remote?.name?.takeIf { it.isNotBlank() }
                    ?: localMatchedAnimal?.name?.takeIf { it.isNotBlank() }
                    ?: matchedAnimalId,
                species = remote?.species?.takeIf { it.isNotBlank() }
                    ?: localMatchedAnimal?.species
                    ?: species,
                breed = remote?.breed?.takeIf { it.isNotBlank() }
                    ?: localMatchedAnimal?.breed
                    ?: "",
                healthStatus = remote?.healthStatus?.takeIf { it.isNotBlank() }
                    ?: localMatchedAnimal?.healthStatus
                    ?: AnimalRecord.HEALTHY,
                qualityScore = localMatchedAnimal?.qualityScore ?: response.score,
                registrationDate = localMatchedAnimal?.registrationDate?.takeIf { it.isNotBlank() }
                    ?: remote?.createdAt?.take(10)
                    ?: "",
                barnName = remote?.barnName?.takeIf { it.isNotBlank() }
                    ?: localMatchedAnimal?.barnName
                    ?: "",
                templateCount = (remote?.shotCount ?: 0).takeIf { it > 0 }
                    ?: localMatchedAnimal?.templateCount
                    ?: 0,
                notes = remote?.notes?.takeIf { it.isNotBlank() }
                    ?: localMatchedAnimal?.notes
                    ?: "",
                localImagePath = localMatchedAnimal?.localImagePath?.takeIf { it.isNotBlank() }
                    ?: mergedPhotoUrls.firstOrNull(),
                gender = remote?.gender?.takeIf { it.isNotBlank() } ?: localMatchedAnimal?.gender.orEmpty(),
                age = remote?.age?.takeIf { it.isNotBlank() } ?: localMatchedAnimal?.age.orEmpty(),
                birthDate = localMatchedAnimal?.birthDate.orEmpty(),
                weight = localMatchedAnimal?.weight.orEmpty(),
                coatColor = remote?.coatColor?.takeIf { it.isNotBlank() } ?: localMatchedAnimal?.coatColor.orEmpty(),
                neuteredStatus = remote?.neuteredStatus?.takeIf { it.isNotBlank() } ?: localMatchedAnimal?.neuteredStatus.orEmpty(),
                ownershipType = remote?.ownershipType?.takeIf { it.isNotBlank() } ?: localMatchedAnimal?.ownershipType.orEmpty(),
                microchipOrTag = remote?.microchipOrTag?.takeIf { it.isNotBlank() } ?: localMatchedAnimal?.microchipOrTag.orEmpty(),
                lastSeenLocation = remoteLocation.ifBlank { localMatchedAnimal?.lastSeenLocation.orEmpty() },
                contactName = remote?.contactName?.takeIf { it.isNotBlank() } ?: localMatchedAnimal?.contactName.orEmpty(),
                contactPhone = remote?.contactPhone?.takeIf { it.isNotBlank() } ?: localMatchedAnimal?.contactPhone.orEmpty(),
                contactEmail = remote?.contactEmail?.takeIf { it.isNotBlank() } ?: localMatchedAnimal?.contactEmail.orEmpty(),
                assignedVet = localMatchedAnimal?.assignedVet.orEmpty(),
                treatments = localMatchedAnimal?.treatments ?: emptyList(),
                vaccines = localMatchedAnimal?.vaccines ?: emptyList(),
                documents = localMatchedAnimal?.documents ?: emptyList(),
                historyEvents = localMatchedAnimal?.historyEvents ?: emptyList(),
                photoPaths = mergedPhotoUrls
            )
        }
    }

    val isCurrentUserOwner = remember(isGuestMode, currentUserId, serverPublicProfile, localMatchedAnimal) {
        if (isGuestMode) {
            false
        } else {
            val remoteOwnerId = serverPublicProfile?.ownerUserId?.trim()
            val cleanLocalId = currentUserId?.trim()
            when {
                !remoteOwnerId.isNullOrBlank() && !cleanLocalId.isNullOrBlank() -> remoteOwnerId == cleanLocalId
                serverPublicProfile == null && localMatchedAnimal != null -> true
                else -> localMatchedAnimal != null && remoteOwnerId.isNullOrBlank()
            }
        }
    }
    val shouldOpenReadOnlyPassport = isGuestMode || !isCurrentUserOwner

    // 2. Modallar (Pasaport Detay Modalı ve Belediye İhbar Modalı)
    var showPassportModal by remember { mutableStateOf(false) }
    var showReportModal by remember { mutableStateOf(false) }

    // 3. Konum ve En Yakın Kurum / Belediye Tespiti
    val locationProvider = remember { CurrentLocationProvider() }
    var currentLocation by remember {
        mutableStateOf(GeoLocation(province = "İstanbul", district = "Kadıköy", neighborhood = "Moda Mah."))
    }
    LaunchedEffect(Unit) {
        val detectionResult = locationProvider.DetectCurrentLocation(context)
        if (detectionResult is LocationDetectionResult.Success) {
            currentLocation = detectionResult.location
        }
    }

    val nearestInstitution = remember(currentLocation, species) {
        GetNearestInstitution(currentLocation, species)
    }

    AnimatedVisibility(
        visible = true,
        enter = fadeIn() + slideInVertically { it / 4 }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isMatchFound && animalRecord != null) {
                // =============================================================
                // SENARYO 1: BİYOMETRİK EŞLEŞME BULUNDU -> BİLGİ KARTINI GÖSTER
                // =============================================================
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceLight),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Durum Çipi
                        StatusChip(
                            label = "Biyometrik Eşleşme Doğrulandı",
                            severity = StatusSeverity.Success
                        )

                        if (isGuestMode) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Bireysel Vatandaş Modu • Salt Okunur Kart",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary),
                                textAlign = TextAlign.Center
                            )
                        }

                        if (evaluatedFrameCount > 1) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "$evaluatedFrameCount kare değerlendirildi • En iyi eşleşme seçildi",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = BrandPrimary,
                                    fontWeight = FontWeight.Medium
                                ),
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Fotoğraf Önizlemesi
                        if (imageFile != null && imageFile.exists()) {
                            val previewBitmap = RememberScaledImageBitmap(
                                filePath = imageFile.absolutePath,
                                maxDimensionPx = 400,
                            )
                            if (previewBitmap != null) {
                                Image(
                                    bitmap = previewBitmap,
                                    contentDescription = "Sorgu Fotoğrafı",
                                    modifier = Modifier
                                        .size(130.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(2.dp, BrandPrimary.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                            }
                        }

                        // Kimlik / İsim
                        Text(
                            text = animalRecord.name,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            ),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Küpe / Çip No: ${animalRecord.animalId}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = BrandPrimary
                            )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tür: ${TranslateSpecies(animalRecord.species)} • Irk: ${animalRecord.breed.ifBlank { "Belirtilmemiş" }}",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                        )

                        if (animalRecord.photoPaths.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Kayıtlı Hayvan Fotoğrafları (${animalRecord.photoPaths.size})",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TextSecondary,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            AnimalPhotoStrip(
                                photoPaths = animalRecord.photoPaths,
                                species = animalRecord.species,
                                cellHeightDp = 76.dp,
                                borderColor = BrandPrimary.copy(alpha = 0.45f),
                                onPhotoClick = { clickedPath -> fullscreenMatchedPhoto = clickedPath }
                            )
                        }

                        if (
                            animalRecord.contactName.isNotBlank() ||
                            animalRecord.contactPhone.isNotBlank() ||
                            animalRecord.contactEmail.isNotBlank() ||
                            animalRecord.barnName.isNotBlank()
                        ) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(BackgroundLight)
                                    .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "Sahip / Kurum İletişim Bilgileri",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = BrandPrimary
                                    )
                                )
                                if (animalRecord.barnName.isNotBlank()) {
                                    Text(
                                        text = "Kurum / İşletme: ${animalRecord.barnName}",
                                        style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary)
                                    )
                                }
                                if (animalRecord.contactName.isNotBlank()) {
                                    Text(
                                        text = "Sorumlu / Sahip: ${animalRecord.contactName}",
                                        style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary)
                                    )
                                }
                                if (animalRecord.contactEmail.isNotBlank()) {
                                    Text(
                                        text = "E-posta: ${animalRecord.contactEmail}",
                                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                                    )
                                }
                                if (animalRecord.lastSeenLocation.isNotBlank()) {
                                    Text(
                                        text = "Konum: ${animalRecord.lastSeenLocation}",
                                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                                    )
                                }
                                if (animalRecord.contactPhone.isNotBlank()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Tel: ${animalRecord.contactPhone}",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = BrandPrimary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(BrandPrimary)
                                                    .clickable {
                                                        val dialNumber = animalRecord.contactPhone.replace(Regex("[^+0-9]"), "")
                                                        runCatching {
                                                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$dialNumber")))
                                                        }.onFailure {
                                                            Toast.makeText(context, "Arama uygulaması açılamadı.", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                                            ) {
                                                Text(
                                                    text = "Ara",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .border(1.dp, BorderSubtle, RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                        clipboard.setPrimaryClip(ClipData.newPlainText("Telefon", animalRecord.contactPhone))
                                                        Toast.makeText(context, "Telefon panoya kopyalandı.", Toast.LENGTH_SHORT).show()
                                                    }
                                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                                            ) {
                                                Text(
                                                    text = "Kopyala",
                                                    fontSize = 11.sp,
                                                    color = TextPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = BorderSubtle, thickness = 1.dp)
                        Spacer(modifier = Modifier.height(14.dp))

                        // Güven Skoru
                        ConfidenceScoreMeter(score = response.score, threshold = response.threshold)

                        Spacer(modifier = Modifier.height(18.dp))

                        // Pasaport / Bilgi Kartını Açma Butonu
                        PrimaryButton(
                            text = "Tüm Pasaport / Bilgi Kartını Görüntüle",
                            icon = Icons.Default.Info,
                            onClick = { showPassportModal = true }
                        )
                    }
                }
            } else {
                // =============================================================
                // SENARYO 2: EŞLEŞME YOK / BİLGİ KARTI BULUNAMADI
                // Kural: Mevcut konuma bakarak en yakın kurum ve belediyeye mesaj atma seçeneği
                // =============================================================
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceLight),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val isNoAnimalDetected = response.score <= 0.001
                        StatusChip(
                            label = if (isNoAnimalDetected) "Biyometrik Desen Tespit Edilemedi" else "Kayıtlı Bilgi Kartı Bulunamadı",
                            severity = if (isNoAnimalDetected) StatusSeverity.Error else StatusSeverity.Warning
                        )

                        if (evaluatedFrameCount > 1) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "$evaluatedFrameCount kare değerlendirildi • En yüksek skorlu kare gösteriliyor",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary),
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        if (imageFile != null && imageFile.exists()) {
                            val previewBitmap = RememberScaledImageBitmap(
                                filePath = imageFile.absolutePath,
                                maxDimensionPx = 400,
                            )
                            if (previewBitmap != null) {
                                Image(
                                    bitmap = previewBitmap,
                                    contentDescription = "Taranan Fotoğraf",
                                    modifier = Modifier
                                        .size(110.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            2.dp,
                                            if (isNoAnimalDetected) ErrorRed.copy(alpha = 0.6f) else WarningAmber.copy(alpha = 0.4f),
                                            RoundedCornerShape(12.dp)
                                        )
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                            }
                        }

                        Text(
                            text = if (isNoAnimalDetected) "HAYVAN VEYA BURUN DESENİ BULUNAMADI" else "EŞLEŞME BULUNAMADI",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = ErrorRed
                            ),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isNoAnimalDetected) {
                                "Çekilen fotoğrafta geçerli bir hayvan burun deseni veya yüzü tespit edilemedi. Lütfen cansız nesneler yerine doğrudan canlı bir hayvanın burnunu kadraja alın."
                            } else {
                                "Taranan burun desenine ait sistemde kayıtlı herhangi bir bilgi kartı veya pasaport bulunamadı."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary),
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Biyometrik Benzerlik ve Karar Eşiği Göstergesi (Eşleşme olmasa da sonucu şeffaf gösterir)
                        ConfidenceScoreMeter(score = response.score, threshold = response.threshold)

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = BorderSubtle, thickness = 1.dp)
                        Spacer(modifier = Modifier.height(16.dp))

                        // Mevcut Konum & En Yakın Kurum/Belediye Bilgi Alanı
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(BackgroundLight)
                                .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
                                .padding(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Place,
                                    contentDescription = "Konum",
                                    tint = BrandPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Mevcut Konumunuz",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = TextTertiary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    )
                                    Text(
                                        text = "${currentLocation.neighborhood}, ${currentLocation.district} / ${currentLocation.province}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = BorderSubtle, thickness = 0.5.dp)
                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "En Yakın Yetkili Kurum & Belediye",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MabisCyanSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = nearestInstitution.name,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Mesafe: ${nearestInstitution.distance}",
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                                )
                                Text(
                                    text = "Tel: ${nearestInstitution.phone}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = BrandPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = nearestInstitution.dutyStatus,
                                style = MaterialTheme.typography.labelSmall.copy(color = TextTertiary)
                            )
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // TEK ANA AKSİYON: En Yakın Kurum ve Belediyeye Mesaj / İhbar Gönder
                        PrimaryButton(
                            text = "En Yakın Kurum ve Belediyeye Mesaj At",
                            icon = Icons.AutoMirrored.Filled.Send,
                            onClick = { showReportModal = true }
                        )

                        if (isGuestMode && !isNoAnimalDetected) {
                            Spacer(modifier = Modifier.height(10.dp))
                            GhostButton(
                                text = "Bu Taramayı Geçici Oturuma Kaydet",
                                onClick = {
                                    val generatedId = "GUEST_${System.currentTimeMillis() % 100000}"
                                    val currentTime = java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
                                    val temporaryRecord = AnimalRecord(
                                        animalId = generatedId,
                                        name = if (species == "cattle") "Misafir Sığır" else "Misafir Sokak Hayvanı",
                                        species = species,
                                        breed = "Misafir Taraması",
                                        healthStatus = AnimalRecord.HEALTHY,
                                        qualityScore = 0.95,
                                        registrationDate = currentTime,
                                        barnName = "Misafir Oturumu (Geçici)",
                                        templateCount = 1,
                                        notes = "Oturum taramasından doğrudan eklendi.",
                                        localImagePath = imageFile?.absolutePath
                                    )
                                    com.zooid.app.data.repository.GuestSessionRepository.RegisterSessionAnimal(temporaryRecord)
                                    Toast.makeText(context, "Hayvan geçici oturuma kaydedildi! Uygulama kapanınca silinir.", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // İkincil Butonlar: Yeni Tarama & Ana Menü
            GhostButton(
                text = "Yeni Tarama Yap",
                onClick = onNewScan
            )
            Spacer(modifier = Modifier.height(8.dp))
            GhostButton(
                text = "Ana Menüye Dön",
                onClick = onGoHome
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // Modal 1: Pasaport Detay Modalı (Misafir veya sahip dışı taramada salt okunur)
    fullscreenMatchedPhoto?.let { photoPath ->
        androidx.compose.ui.window.Dialog(onDismissRequest = { fullscreenMatchedPhoto = null }) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xF0021417))
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimalAdaptivePhotoCell(
                    photoPath = photoPath,
                    species = animalRecord?.species ?: species,
                    maxDimensionPx = 1280,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp),
                    onClick = { fullscreenMatchedPhoto = null }
                )
            }
        }
    }

    if (showPassportModal && animalRecord != null) {
        AnimalPassportDetailModal(
            animal = animalRecord,
            onDismiss = { showPassportModal = false },
            isReadOnly = shouldOpenReadOnlyPassport,
            onVerifyClick = {
                showPassportModal = false
                onNewScan()
            },
            onUpdateStatus = { newStatus ->
                if (!shouldOpenReadOnlyPassport) {
                    animalRepository.UpdateHealthStatus(animalRecord.animalId, newStatus)
                }
            },
            onAnimalUpdated = { updatedAnimal ->
                if (!shouldOpenReadOnlyPassport) {
                    animalRepository.RegisterAnimal(updatedAnimal)
                }
            },
            onDeleteAnimal = { deletedId ->
                if (!shouldOpenReadOnlyPassport) {
                    animalRepository.DeleteAnimal(deletedId)
                    showPassportModal = false
                }
            }
        )
    }

    // Modal 2: Belediyeye Mesaj / İhbar Modalı (Konum ve fotoğraf otomatik ekli)
    if (showReportModal) {
        MunicipalReportModal(
            initialSpecies = species,
            initialLocation = currentLocation,
            attachedImageFile = imageFile,
            onDismiss = { showReportModal = false },
            onReportSubmitted = { trackingNumber ->
                showReportModal = false
                Toast.makeText(
                    context,
                    "Mesajınız en yakın yetkili birime iletildi! Takip No: $trackingNumber",
                    Toast.LENGTH_LONG
                ).show()
            }
        )
    }
}

@Composable
private fun VerifyResultContentView(
    response: ApiVerifyResponse,
    imageFile: File?,
    evaluatedFrameCount: Int = 1,
    onNewScan: () -> Unit,
    onGoHome: () -> Unit
) {
    val scrollState = rememberScrollState()

    AnimatedVisibility(
        visible = true,
        enter = fadeIn() + slideInVertically { it / 4 }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceLight),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    StatusChip(
                        label = if (response.isSame) "Kimlik Doğrulandı" else "Kimlik Eşleşmedi",
                        severity = if (response.isSame) StatusSeverity.Success else StatusSeverity.Error
                    )

                    if (evaluatedFrameCount > 1) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "$evaluatedFrameCount kare değerlendirildi • En yüksek skorlu sonuç seçildi",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary),
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (imageFile != null && imageFile.exists()) {
                        val previewBitmap = RememberScaledImageBitmap(
                            filePath = imageFile.absolutePath,
                            maxDimensionPx = 400,
                        )
                        if (previewBitmap != null) {
                            Image(
                                bitmap = previewBitmap,
                                contentDescription = "Doğrulanan Fotoğraf",
                                modifier = Modifier
                                    .size(140.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(2.dp, BrandPrimary.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }

                    Text(
                        text = response.animalId,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = if (response.isSame) BrandPrimary else ErrorRed
                        )
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tür: ${TranslateSpecies(response.species)}",
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    ConfidenceScoreMeter(score = response.score, threshold = response.threshold)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            PrimaryButton(
                text = "Yeni Tarama Yap",
                onClick = onNewScan
            )
            Spacer(modifier = Modifier.height(12.dp))
            GhostButton(
                text = "Ana Menüye Dön",
                onClick = onGoHome
            )
        }
    }
}

@Composable
private fun RegisterResultContentView(
    response: ApiRegisterResponse,
    imageFiles: List<File>,
    onNewScan: () -> Unit,
    onGoHome: () -> Unit
) {
    val normalizedStatus = response.status.trim().lowercase(Locale.ROOT)
    val isOfflineSaved = normalizedStatus == "offline_saved"
    val isSuccess = IsRegisterStatusSuccessful(response.status, response.registeredCount)
    val scrollState = rememberScrollState()

    AnimatedVisibility(
        visible = true,
        enter = fadeIn() + slideInVertically { it / 4 }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceLight),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    StatusChip(
                        label = when {
                            isOfflineSaved -> "Cihaza Kaydedildi (Çevrimdışı Mod)"
                            isSuccess -> "Kayıt Başarıyla Tamamlandı"
                            else -> "Kayıt Başarısız"
                        },
                        severity = when {
                            isOfflineSaved -> StatusSeverity.Warning
                            isSuccess -> StatusSeverity.Success
                            else -> StatusSeverity.Error
                        }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    val badgeColor = when {
                        isOfflineSaved -> WarningAmber
                        isSuccess -> SuccessGreen
                        else -> ErrorRed
                    }
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(badgeColor.copy(alpha = 0.16f))
                            .border(1.dp, badgeColor.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isSuccess) Icons.Default.Check else Icons.Default.Warning,
                            contentDescription = null,
                            tint = badgeColor,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    val firstImage = imageFiles.firstOrNull { it.exists() }
                    if (firstImage != null) {
                        val previewBitmap = RememberScaledImageBitmap(
                            filePath = firstImage.absolutePath,
                            maxDimensionPx = 400,
                        )
                        if (previewBitmap != null) {
                            Image(
                                bitmap = previewBitmap,
                                contentDescription = "Kayıt Fotoğrafı",
                                modifier = Modifier
                                    .size(110.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(2.dp, BrandPrimary.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }

                    Text(
                        text = response.animalId,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = BrandPrimary
                        )
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tür: ${TranslateSpecies(response.species)}",
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = response.statusMessage,
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Kaydedilen Kare Sayısı: ${response.registeredCount}",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = SuccessGreen
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            PrimaryButton(
                text = "Yeni Kayıt Ekle",
                onClick = onNewScan
            )
            Spacer(modifier = Modifier.height(12.dp))
            GhostButton(
                text = "Ana Menüye Dön",
                onClick = onGoHome
            )
        }
    }
}

@Composable
private fun ConfidenceScoreMeter(score: Double, threshold: Double) {
    val normalizedScore = (score * 100.0).coerceIn(0.0, 100.0)
    val normalizedThreshold = (threshold * 100.0).coerceIn(0.0, 100.0)
    val isAboveThreshold = score >= threshold
    val isZeroScore = score <= 0.001

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MabisElevatedSurface.copy(alpha = 0.55f)),
        border = BorderStroke(
            1.dp,
            if (isAboveThreshold) SuccessGreen.copy(alpha = 0.5f)
            else if (isZeroScore) ErrorRed.copy(alpha = 0.4f)
            else WarningAmber.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Biyometrik Benzerlik Oranı",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = TextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (isAboveThreshold) "Eşleşme Eşik Üzerinde"
                        else if (isZeroScore) "Biyometrik Doku Tespit Edilemedi"
                        else "Eşik Değerinin Altında Kaldı",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = if (isAboveThreshold) SuccessGreen
                            else if (isZeroScore) ErrorRed
                            else WarningAmber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }

                // Büyük Belirgin Yüzdelik Değer Rozeti
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isAboveThreshold) SuccessGreen.copy(alpha = 0.18f)
                            else if (isZeroScore) ErrorRed.copy(alpha = 0.18f)
                            else WarningAmber.copy(alpha = 0.18f)
                        )
                        .border(
                            1.dp,
                            if (isAboveThreshold) SuccessGreen.copy(alpha = 0.4f)
                            else if (isZeroScore) ErrorRed.copy(alpha = 0.4f)
                            else WarningAmber.copy(alpha = 0.4f),
                            RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "%%%d".format(Locale.ROOT, normalizedScore.toInt()),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Black,
                            color = if (isAboveThreshold) SuccessGreen
                            else if (isZeroScore) ErrorRed
                            else WarningAmber,
                            letterSpacing = 0.5.sp
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val animatedProgress by animateFloatAsState(
                targetValue = (normalizedScore / 100f).toFloat(),
                animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                label = "confidenceScoreProgress"
            )

            // İlerleme Çubuğu
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = if (isAboveThreshold) SuccessGreen
                else if (isZeroScore) ErrorRed
                else WarningAmber,
                trackColor = Color(0x33FFFFFF)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Karar Eşiği: %%%.1f".format(Locale.ROOT, normalizedThreshold),
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = TextTertiary,
                        fontSize = 11.sp
                    )
                )
                Text(
                    text = if (isAboveThreshold) "Onaylandı" else "Açık-Küme Ret",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = if (isAboveThreshold) SuccessGreen else TextTertiary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                )
            }
        }
    }
}

internal fun IsRegisterStatusSuccessful(statusText: String, registeredCount: Int): Boolean {
    if (registeredCount <= 0) return false
    return when (statusText.trim().lowercase(Locale.ROOT)) {
        "success", "registered", "offline_saved" -> true
        else -> false
    }
}

private fun PersistAnimalPhotos(
    context: android.content.Context,
    animalId: String,
    sourceFiles: List<File>
): List<String> {
    val safeAnimalId = animalId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "animal" }
    val photosDir = File(context.filesDir, "animal_photos").apply { mkdirs() }
    val savedPaths = mutableListOf<String>()
    val timestampSuffix = System.currentTimeMillis()
    sourceFiles.forEachIndexed { index, sourceFile ->
        if (sourceFile.exists() && sourceFile.isFile) {
            runCatching {
                val destFile = File(photosDir, "${safeAnimalId}_${timestampSuffix}_$index.jpg")
                sourceFile.copyTo(destFile, overwrite = true)
                if (destFile.exists() && destFile.length() > 0L) {
                    savedPaths.add(destFile.absolutePath)
                }
            }
        }
    }
    return savedPaths
}

private suspend fun LoadCurrentUserContactDefaults(
    context: android.content.Context,
    apiClient: ZooIdApiClient
): Triple<String, String, String> {
    val prefs = (context.applicationContext as? ZooIdApplication)?.userPreferencesRepository
        ?: UserPreferencesRepository(context.userPreferencesDataStore)
    val savedName = runCatching { prefs.userFullNameFlow.first().orEmpty() }.getOrDefault("")
    val savedEmail = runCatching { prefs.userEmailFlow.first().orEmpty() }.getOrDefault("")
    val savedUserId = runCatching { prefs.userIdFlow.first().orEmpty() }.getOrDefault("")
    var phoneFromServer = ""
    var nameFromServer = savedName
    var emailFromServer = savedEmail
    if (ZooIdApiClient.GetAuthToken() != null) {
        when (val profileResult = apiClient.GetUserProfile(savedUserId)) {
            is NetworkResult.Success -> {
                val profileData = profileResult.data
                if (!profileData.phoneNumber.isNullOrBlank()) phoneFromServer = profileData.phoneNumber
                if (profileData.fullName.isNotBlank()) nameFromServer = profileData.fullName
                if (profileData.email.isNotBlank()) emailFromServer = profileData.email
            }
            else -> {}
        }
    }
    return Triple(nameFromServer, phoneFromServer, emailFromServer)
}

private fun TranslateSpecies(species: String): String {
    return when (species.lowercase(Locale.ROOT)) {
        "cattle" -> "Sığır"
        "dog" -> "Köpek"
        "cat" -> "Kedi"
        else -> species
    }
}

internal fun ResolveRegistrationRejectionTitle(
    statusMessage: String,
    rejectionReasons: List<String>
): String {
    val combinedLower = (listOf(statusMessage) + rejectionReasons)
        .joinToString(" ")
        .lowercase(Locale("tr", "TR"))
    val indicatesDifferentAnimals =
        combinedLower.contains("farklı hayvan") ||
            combinedLower.contains("aynı hayvana ait görünmüyor") ||
            combinedLower.contains("aynı bireye ait")
    return if (indicatesDifferentAnimals) {
        "Farklı Hayvan Fotoğrafları Tespit Edildi"
    } else {
        "Biyometrik Kayıt Başarısız"
    }
}
