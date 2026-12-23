package com.zooid.app.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraControl
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.zooid.app.R
import com.zooid.app.data.api.NetworkResult
import com.zooid.app.data.api.ZooIdApiClient
import com.zooid.app.data.image.ImageDuplicateDetector
import com.zooid.app.data.image.ImageFingerprint
import com.zooid.app.data.quality.LocalImageQualityEvaluator
import com.zooid.app.ui.components.PrimaryButton
import com.zooid.app.ui.components.mabisTactilePress
import com.zooid.app.ui.theme.BorderHighlight
import com.zooid.app.ui.theme.BorderSubtle
import com.zooid.app.ui.theme.MabisAmberWarning
import com.zooid.app.ui.theme.MabisCardSurface
import com.zooid.app.ui.theme.MabisCyanSecondary
import com.zooid.app.ui.theme.MabisDarkBackground
import com.zooid.app.ui.theme.MabisElevatedSurface
import com.zooid.app.ui.theme.MabisGreenPrimary
import com.zooid.app.ui.theme.MabisRedError
import com.zooid.app.ui.theme.TextPrimary
import com.zooid.app.ui.theme.TextPure
import com.zooid.app.ui.theme.TextSecondary
import com.zooid.app.ui.theme.TextTertiary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

private const val FEEDBACK_AUTO_DISMISS_MS = 4500L
private const val DEFAULT_ENROLLMENT_SHOTS = 3
private const val ZOOM_RATIO_STANDARD = 1.0f
private const val ZOOM_RATIO_CLOSEUP = 2.0f

/**
 * CameraX Canlı Biyometrik Tarama, Lazer HUD Kılavuz Çerçevesi ve Kalite Değerlendirme Ekranı.
 *
 * Sığır burun deseni ve sokak hayvanı biyometrik kaydı / tanıması için
 * lazer animasyonlu HUD, 1x/2x hızlı zum, flaş ve galeri aktarımı sunar.
 */
@Composable
fun CameraCaptureScreen(
    onNavigateBack: () -> Unit,
    onImageCaptured: (File) -> Unit = {},
    onMultiFramesCaptured: (List<File>) -> Unit = {},
    initialMode: String = "register",
    species: String = "cattle",
    onSpeciesChanged: (String) -> Unit = {},
    targetAnimalId: String? = null,
    requiredFrameCount: Int = DEFAULT_ENROLLMENT_SHOTS,
    hasCameraPermissionOverride: Boolean? = null,
    previewContent: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var activeSpecies by remember(species) { mutableStateOf(species) }

    var hasCameraPermission by remember {
        mutableStateOf(
            hasCameraPermissionOverride ?: (
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
            )
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasCameraPermission = isGranted
    }

    var isTorchEnabled by remember { mutableStateOf(false) }
    var currentLensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var activeZoomRatio by remember { mutableFloatStateOf(ZOOM_RATIO_STANDARD) }
    var isCapturing by remember { mutableStateOf(false) }
    var imageCaptureInstance by remember { mutableStateOf<ImageCapture?>(null) }
    var cameraControlInstance by remember { mutableStateOf<CameraControl?>(null) }

    // Biyometrik kayıt çoklu kare havuzu (FR-04) + tekrarlı kare parmak izleri
    val acceptedFrames = remember { mutableStateListOf<File>() }
    val acceptedFingerprints = remember { mutableStateListOf<ImageFingerprint>() }
    val qualityEvaluator = remember { LocalImageQualityEvaluator() }
    val apiClient = remember { ZooIdApiClient.GetInstance() }

    // Kalite geri bildirimi ve HUD mesajları
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isFeedbackSuccess by remember { mutableStateOf(true) }

    val isRegistrationMode = remember(initialMode) {
        initialMode.lowercase() == "register"
    }

    // Galeriden toplu fotoğraf aktarma mekanizması (Boş yuva sayısı kadar, en fazla 3 adet)
    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = MAX_BATCH_GALLERY_SELECTION)
    ) { selectedUris: List<Uri> ->
        if (selectedUris.isNotEmpty()) {
            val remainingSlots = if (isRegistrationMode) {
                ComputeRemainingGallerySlots(requiredFrameCount, acceptedFrames.size)
            } else {
                ComputeRemainingGallerySlots(MAX_BATCH_GALLERY_SELECTION, 0)
            }
            if (remainingSlots <= 0) {
                isFeedbackSuccess = false
                feedbackMessage = "Tüm kare yuvaları dolu. Yeni fotoğraf eklemek için bir kareyi kaldırın."
                return@rememberLauncherForActivityResult
            }

            val urisToProcess = selectedUris.take(remainingSlots)
            val truncatedNotice = if (selectedUris.size > remainingSlots) {
                " (Kalan $remainingSlots boş yuva için ilk $remainingSlots görsel işlendi.)"
            } else {
                ""
            }

            coroutineScope.launch {
                isCapturing = true
                var acceptedCount = 0
                var rejectedCount = 0
                var firstRejectReason: String? = null
                val validScanFiles = mutableListOf<File>()

                try {
                    val existingBatchFingerprints = acceptedFingerprints.toMutableList()
                    for ((itemIndex, importedUri) in urisToProcess.withIndex()) {
                        val copiedFile = withContext(Dispatchers.IO) {
                            CopyUriToDestinationFile(context, importedUri, itemIndex)
                        }
                        val candidateFingerprint = if (isRegistrationMode) {
                            withContext(Dispatchers.IO) {
                                ImageDuplicateDetector.ComputeFingerprintFromFile(copiedFile)
                            }
                        } else {
                            null
                        }
                        if (isRegistrationMode &&
                            candidateFingerprint != null &&
                            ImageDuplicateDetector.IsDuplicateOfAny(candidateFingerprint, existingBatchFingerprints)
                        ) {
                            rejectedCount++
                            if (firstRejectReason == null) {
                                firstRejectReason = ImageDuplicateDetector.DUPLICATE_MESSAGE
                            }
                            try {
                                copiedFile.delete()
                            } catch (_: Exception) {
                                // Dosya temizliği hatası güvenle yutulur
                            }
                            continue
                        }

                        val validationOutcome = withContext(Dispatchers.IO) {
                            ValidateCapturedFrameWithSpecies(
                                imageFile = copiedFile,
                                activeSpecies = activeSpecies,
                                qualityEvaluator = qualityEvaluator,
                                apiClient = apiClient
                            )
                        }

                        if (validationOutcome.first) {
                            acceptedCount++
                            if (isRegistrationMode) {
                                acceptedFrames.add(copiedFile)
                                if (candidateFingerprint != null) {
                                    acceptedFingerprints.add(candidateFingerprint)
                                    existingBatchFingerprints.add(candidateFingerprint)
                                }
                            } else {
                                validScanFiles.add(copiedFile)
                            }
                        } else {
                            rejectedCount++
                            if (firstRejectReason == null) {
                                firstRejectReason = validationOutcome.second
                            }
                            try {
                                copiedFile.delete()
                            } catch (_: Exception) {
                                // Dosya temizliği hatası güvenle yutulur
                            }
                        }
                    }

                    isCapturing = false
                    if (isRegistrationMode) {
                        if (acceptedCount > 0 && rejectedCount == 0) {
                            isFeedbackSuccess = true
                            feedbackMessage = "Galeriden $acceptedCount kare onaylandı (${acceptedFrames.size}/$requiredFrameCount)!$truncatedNotice"
                        } else if (acceptedCount > 0) {
                            isFeedbackSuccess = true
                            feedbackMessage = "$acceptedCount kare onaylandı, $rejectedCount reddedildi (${firstRejectReason ?: "Kalite/tür uyumsuz"}).$truncatedNotice"
                        } else {
                            isFeedbackSuccess = false
                            feedbackMessage = firstRejectReason ?: "Seçilen görseller kalite veya tür kontrolünden geçemedi."
                        }
                    } else {
                        when {
                            validScanFiles.isEmpty() -> {
                                isFeedbackSuccess = false
                                feedbackMessage = firstRejectReason ?: "Seçilen görseller kalite veya tür kontrolünden geçemedi."
                            }
                            validScanFiles.size == 1 -> {
                                isFeedbackSuccess = true
                                feedbackMessage = if (rejectedCount > 0) {
                                    "1 geçerli kare onaylandı ($rejectedCount reddedildi), analiz ediliyor..."
                                } else {
                                    "Fotoğraf onaylandı, biyometrik model analiz ediyor..."
                                }
                                onImageCaptured(validScanFiles.first())
                            }
                            else -> {
                                isFeedbackSuccess = true
                                feedbackMessage = "${validScanFiles.size} kare toplu analiz ediliyor..."
                                onMultiFramesCaptured(validScanFiles)
                            }
                        }
                    }
                } catch (ioException: Exception) {
                    isCapturing = false
                    isFeedbackSuccess = false
                    feedbackMessage = "Dosya içe aktarılırken hata oluştu: ${ioException.message}"
                }
            }
        }
    }

    LaunchedEffect(feedbackMessage) {
        if (feedbackMessage != null) {
            delay(FEEDBACK_AUTO_DISMISS_MS)
            feedbackMessage = null
        }
    }

    val guideText = remember(species) {
        when (species.lowercase()) {
            "dog" -> "Köpek burun bölgesini çerçeve içine hizalayın"
            "cat" -> "Kedi yüzünü çerçeve içine hizalayın"
            else -> "Sığır burun desenini çerçeve içine hizalayın"
        }
    }

    val speciesLabel = remember(activeSpecies) {
        when (activeSpecies.lowercase()) {
            "dog" -> "KÖPEK BURUN DESENİ"
            "cat" -> "KEDİ YÜZÜ"
            else -> "SIĞIR BURUN DESENİ"
        }
    }

    val speciesIconRes = remember(activeSpecies) {
        when (activeSpecies.lowercase()) {
            "dog" -> R.drawable.ic_ui_dog
            "cat" -> R.drawable.ic_ui_cat
            else -> R.drawable.ic_ui_cattle
        }
    }

    val modeTitle = remember(initialMode, acceptedFrames.size) {
        when (initialMode.lowercase()) {
            "identify" -> "1:N Tanıma"
            "verify" -> "1:1 Doğrulama"
            else -> "Kayıt: ${acceptedFrames.size}/$requiredFrameCount Kare"
        }
    }

    if (!hasCameraPermission) {
        CameraPermissionRationaleView(
            onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            onNavigateBack = onNavigateBack
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MabisDarkBackground)
    ) {
        // 1. Canlı Kamera Önizleme Katmanı (CameraX)
        if (previewContent != null) {
            previewContent()
        } else {
            CameraXLivePreview(
                modifier = Modifier.fillMaxSize(),
                isTorchEnabled = isTorchEnabled,
                lensFacing = currentLensFacing,
                zoomRatio = activeZoomRatio,
                onCameraControlReady = { controlInstance ->
                    cameraControlInstance = controlInstance
                },
                onImageCaptureReady = { captureInstance ->
                    imageCaptureInstance = captureInstance
                }
            )
        }

        // 2. Siber Biyometrik Reticle & Kılavuz Çerçevesi HUD Katmanı
        BiometricViewfinderHud(
            modifier = Modifier.fillMaxSize(),
            speciesLabel = speciesLabel,
            speciesIconRes = speciesIconRes,
            guideText = guideText
        )

        // 3. Anlık Kalite Geri Bildirim Banner'ı (FR-16)
        AnimatedVisibility(
            visible = feedbackMessage != null,
            enter = fadeIn() + slideInVertically(initialOffsetY = { -it }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { -it }),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 92.dp, start = 16.dp, end = 16.dp)
        ) {
            feedbackMessage?.let { alertMessage ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isFeedbackSuccess) Color(0xEB02281D) else Color(0xEB2E0E14)
                        )
                        .border(
                            width = 1.dp,
                            color = if (isFeedbackSuccess) MabisGreenPrimary else MabisRedError,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start
                    ) {
                        Icon(
                            painter = painterResource(
                                if (isFeedbackSuccess) R.drawable.ic_ui_check else R.drawable.ic_ui_alert
                            ),
                            contentDescription = if (isFeedbackSuccess) "Kalite Onaylandı" else "Kalite Reddedildi",
                            tint = if (isFeedbackSuccess) MabisGreenPrimary else MabisRedError,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = alertMessage,
                            color = TextPure,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 16.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 5. Üst Bilgi ve Donanım Kontrol Çubuğu
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 40.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Geri Dön Butonu
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier
                    .size(42.dp)
                    .background(Color(0x99031410), CircleShape)
                    .border(1.dp, BorderSubtle, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Geri Dön",
                    tint = TextPure,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Biyometrik Mod Rozeti
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xCC011E1B))
                    .border(1.dp, BorderHighlight, RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(
                                color = if (isRegistrationMode && acceptedFrames.size >= requiredFrameCount)
                                    MabisGreenPrimary else MabisCyanSecondary,
                                shape = CircleShape
                            )
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = modeTitle,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // Sağ Donanım Kontrolleri (Fener & Kamera Çevirme)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Flaş / Fener Butonu
                TorchToggleButton(
                    isTorchEnabled = isTorchEnabled,
                    onToggleTorch = { isTorchEnabled = !isTorchEnabled }
                )

                // Kamera Lens Değiştirme Butonu
                CameraFlipButton(
                    onFlipCamera = {
                        currentLensFacing = if (currentLensFacing == CameraSelector.LENS_FACING_BACK) {
                            CameraSelector.LENS_FACING_FRONT
                        } else {
                            CameraSelector.LENS_FACING_BACK
                        }
                    }
                )
            }
        }

        // 6. Hızlı Zum Kontrolü (1.0x - 2.0x Kaydırmalı Slider)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 205.dp)
        ) {
            HudZoomContinuousSlider(
                currentZoom = activeZoomRatio,
                onZoomChange = { selectedZoom ->
                    activeZoomRatio = selectedZoom
                    try {
                        cameraControlInstance?.setZoomRatio(selectedZoom)
                    } catch (_: Exception) {
                        // Zum desteklenmeyen cihazlarda hata yutulur
                    }
                }
            )
        }

        // 7. Alt Siber Kontrol Paneli (Deklanşör, Çoklu Kare Yuvaları ve Galeri Aktarımı)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color(0xDF011411))
                .border(width = 1.dp, color = BorderSubtle, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .padding(vertical = 16.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (activeSpecies.equals("dog", ignoreCase = true) || activeSpecies.equals("cat", ignoreCase = true)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF03211E))
                        .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("dog" to "Köpek Burnu", "cat" to "Kedi Yüzü").forEach { (speciesKey, speciesTitle) ->
                        val isSelectedSpecies = activeSpecies.equals(speciesKey, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelectedSpecies) MabisGreenPrimary.copy(alpha = 0.22f) else Color.Transparent
                                )
                                .border(
                                    width = if (isSelectedSpecies) 1.dp else 0.dp,
                                    color = if (isSelectedSpecies) MabisGreenPrimary else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    if (!activeSpecies.equals(speciesKey, ignoreCase = true)) {
                                        activeSpecies = speciesKey
                                        acceptedFrames.clear()
                                        acceptedFingerprints.clear()
                                        onSpeciesChanged(speciesKey)
                                    }
                                }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = speciesTitle,
                                color = if (isSelectedSpecies) MabisGreenPrimary else TextSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelectedSpecies) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            if (targetAnimalId != null) {
                Text(
                    text = "Hedef Biyometrik Kimlik: $targetAnimalId",
                    color = MabisCyanSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            // Çoklu Kare İlerleme Yuvaları (Kayıt Modu)
            if (isRegistrationMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (frameSlotIndex in 0 until requiredFrameCount) {
                        val isSlotFilled = frameSlotIndex < acceptedFrames.size
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 6.dp)
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSlotFilled) MabisGreenPrimary.copy(alpha = 0.25f)
                                    else Color(0x330E2623)
                                )
                                .border(
                                    width = 1.5.dp,
                                    color = if (isSlotFilled) MabisGreenPrimary else BorderSubtle,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .mabisTactilePress(enabled = isSlotFilled) {
                                    if (isSlotFilled && frameSlotIndex < acceptedFrames.size) {
                                        val discardedFile = acceptedFrames.removeAt(frameSlotIndex)
                                        if (frameSlotIndex < acceptedFingerprints.size) {
                                            acceptedFingerprints.removeAt(frameSlotIndex)
                                        }
                                        try {
                                            discardedFile.delete()
                                        } catch (_: Exception) {
                                            // Silme hatası yutulur
                                        }
                                        feedbackMessage = "Kare ${frameSlotIndex + 1} kaldırıldı. Yeniden çekebilirsiniz."
                                        isFeedbackSuccess = false
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSlotFilled) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_ui_check),
                                        contentDescription = "Kare Onaylandı",
                                        tint = MabisGreenPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Icon(
                                        painter = painterResource(R.drawable.ic_ui_close),
                                        contentDescription = "Kaldır",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            } else {
                                Text(
                                    text = "${frameSlotIndex + 1}",
                                    color = TextSecondary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }

            // Kayıt Tamamlandığında "Kaydı Tamamla" Butonu
            if (isRegistrationMode && acceptedFrames.size >= requiredFrameCount) {
                PrimaryButton(
                    text = "Kaydı Tamamla (${acceptedFrames.size}/$requiredFrameCount Kare)",
                    onClick = {
                        onMultiFramesCaptured(acceptedFrames.toList())
                    },
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .padding(bottom = 10.dp)
                )
            } else {
                // Deklanşör & Eylem Çubuğu (Galeri + Shutter + İpucu)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Sol: Toplu Galeri / Dosya Aktarma Butonu (Boş yuva sayısı kadar, en fazla 3)
                    val remainingGallerySlots = if (isRegistrationMode) {
                        ComputeRemainingGallerySlots(requiredFrameCount, acceptedFrames.size)
                    } else {
                        MAX_BATCH_GALLERY_SELECTION
                    }
                    GalleryImportButton(
                        remainingSlots = remainingGallerySlots,
                        onClick = {
                            if (remainingGallerySlots <= 0) {
                                isFeedbackSuccess = false
                                feedbackMessage = "Tüm kare yuvaları dolu. Yeni fotoğraf eklemek için bir kareyi kaldırın."
                            } else {
                                com.zooid.app.ExternalActivityTracker.isExpectingExternalResult = true
                                galleryPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        }
                    )

                    // Merkez: Siber Deklanşör Butonu
                    BiometricShutterButton(
                        isCapturing = isCapturing,
                        onClick = {
                            val activeCapture = imageCaptureInstance
                            if (activeCapture != null && !isCapturing) {
                                isCapturing = true
                                TriggerPhotoCapture(
                                    imageCapture = activeCapture,
                                    context = context,
                                    onSuccess = { savedCaptureFile ->
                                        coroutineScope.launch {
                                            val candidateFingerprint = if (isRegistrationMode) {
                                                withContext(Dispatchers.IO) {
                                                    ImageDuplicateDetector.ComputeFingerprintFromFile(savedCaptureFile)
                                                }
                                            } else {
                                                null
                                            }
                                            if (isRegistrationMode &&
                                                candidateFingerprint != null &&
                                                ImageDuplicateDetector.IsDuplicateOfAny(candidateFingerprint, acceptedFingerprints)
                                            ) {
                                                try {
                                                    savedCaptureFile.delete()
                                                } catch (_: Exception) {
                                                    // Temizlik hatası yutulur
                                                }
                                                isCapturing = false
                                                isFeedbackSuccess = false
                                                feedbackMessage = ImageDuplicateDetector.DUPLICATE_MESSAGE
                                                return@launch
                                            }

                                            val validationOutcome = ValidateCapturedFrameWithSpecies(
                                                imageFile = savedCaptureFile,
                                                activeSpecies = activeSpecies,
                                                qualityEvaluator = qualityEvaluator,
                                                apiClient = apiClient
                                            )
                                            isCapturing = false

                                            if (validationOutcome.first) {
                                                if (isRegistrationMode) {
                                                    acceptedFrames.add(savedCaptureFile)
                                                    if (candidateFingerprint != null) {
                                                        acceptedFingerprints.add(candidateFingerprint)
                                                    }
                                                    isFeedbackSuccess = true
                                                    feedbackMessage = "Kare ${acceptedFrames.size}/$requiredFrameCount onaylandı! Kalite yüksek."
                                                } else {
                                                    isFeedbackSuccess = true
                                                    feedbackMessage = "Fotoğraf onaylandı, biyometrik model analiz ediyor..."
                                                    onImageCaptured(savedCaptureFile)
                                                }
                                            } else {
                                                try {
                                                    savedCaptureFile.delete()
                                                } catch (_: Exception) {
                                                    // Temizlik hatası yutulur
                                                }
                                                isFeedbackSuccess = false
                                                feedbackMessage = validationOutcome.second
                                            }
                                        }
                                    },
                                    onError = {
                                        isCapturing = false
                                        isFeedbackSuccess = false
                                        feedbackMessage = "Çekim başarısız oldu. Lütfen tekrar deneyin."
                                    }
                                )
                            }
                        }
                    )

                    // Sağ: Simetri Dengeleyici Boşluk / Sayaç
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .background(Color(0x3300E676), CircleShape)
                            .border(1.dp, BorderSubtle, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when {
                                isRegistrationMode -> "${acceptedFrames.size}/$requiredFrameCount"
                                initialMode.equals("identify", ignoreCase = true) -> "1:N"
                                else -> "1:1"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MabisGreenPrimary,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (isRegistrationMode && acceptedFrames.size < requiredFrameCount)
                    "Kayıt için en az $requiredFrameCount kaliteli kare çekin (${acceptedFrames.size}/$requiredFrameCount)"
                else if (isRegistrationMode)
                    "Gereken tüm kareler toplandı. Kaydı tamamlayabilirsiniz."
                else
                    "Fotoğrafı net çekmek için telefonu sabit tutun • Çift dokunarak odaklayın",
                color = TextSecondary,
                fontSize = 11.5.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Siber Biyometrik Reticle & Kılavuz Çerçevesi HUD Katmanı.
 * (Kullanıcı isteği: Hareketli lazer ve merkez nişangah kaldırıldı, sade net çerçeve tutuldu).
 */
@Composable
private fun BiometricViewfinderHud(
    modifier: Modifier = Modifier,
    speciesLabel: String,
    speciesIconRes: Int,
    guideText: String
) {
    Column(
        modifier = modifier.padding(bottom = 120.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Hedef Tür Bilgi Rozeti
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xD9021F1B))
                .border(1.dp, BorderHighlight, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(speciesIconRes),
                    contentDescription = null,
                    tint = MabisGreenPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = speciesLabel,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(MabisGreenPrimary, CircleShape)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Reticle Çerçevesi (Canvas ile Siber Köşebentler ve Kılavuz Izgarası)
        Box(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .aspectRatio(1.0f),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val canvasWidth = size.width
                val canvasHeight = size.height
                val cornerBracketLength = (canvasWidth * 0.16f).coerceAtMost(56.dp.toPx())
                val cornerStrokeWidth = 3.5.dp.toPx()

                // 1. İnce Kılavuz Izgarası (Rule of thirds guide)
                val gridStrokeWidth = 0.75.dp.toPx()
                val gridColor = Color(0x1A00E676)
                drawLine(
                    color = gridColor,
                    start = Offset(canvasWidth / 3f, 0f),
                    end = Offset(canvasWidth / 3f, canvasHeight),
                    strokeWidth = gridStrokeWidth
                )
                drawLine(
                    color = gridColor,
                    start = Offset(canvasWidth * 2f / 3f, 0f),
                    end = Offset(canvasWidth * 2f / 3f, canvasHeight),
                    strokeWidth = gridStrokeWidth
                )
                drawLine(
                    color = gridColor,
                    start = Offset(0f, canvasHeight / 3f),
                    end = Offset(canvasWidth, canvasHeight / 3f),
                    strokeWidth = gridStrokeWidth
                )
                drawLine(
                    color = gridColor,
                    start = Offset(0f, canvasHeight * 2f / 3f),
                    end = Offset(canvasWidth, canvasHeight * 2f / 3f),
                    strokeWidth = gridStrokeWidth
                )

                // 2. Siber Köşebentler (4 Köşe)
                val bracketColor = MabisGreenPrimary.copy(alpha = 0.9f)

                // Sol Üst
                drawLine(
                    color = bracketColor,
                    start = Offset(0f, 0f),
                    end = Offset(cornerBracketLength, 0f),
                    strokeWidth = cornerStrokeWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = bracketColor,
                    start = Offset(0f, 0f),
                    end = Offset(0f, cornerBracketLength),
                    strokeWidth = cornerStrokeWidth,
                    cap = StrokeCap.Round
                )

                // Sağ Üst
                drawLine(
                    color = bracketColor,
                    start = Offset(canvasWidth, 0f),
                    end = Offset(canvasWidth - cornerBracketLength, 0f),
                    strokeWidth = cornerStrokeWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = bracketColor,
                    start = Offset(canvasWidth, 0f),
                    end = Offset(canvasWidth, cornerBracketLength),
                    strokeWidth = cornerStrokeWidth,
                    cap = StrokeCap.Round
                )

                // Sol Alt
                drawLine(
                    color = bracketColor,
                    start = Offset(0f, canvasHeight),
                    end = Offset(cornerBracketLength, canvasHeight),
                    strokeWidth = cornerStrokeWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = bracketColor,
                    start = Offset(0f, canvasHeight),
                    end = Offset(0f, canvasHeight - cornerBracketLength),
                    strokeWidth = cornerStrokeWidth,
                    cap = StrokeCap.Round
                )

                // Sağ Alt
                drawLine(
                    color = bracketColor,
                    start = Offset(canvasWidth, canvasHeight),
                    end = Offset(canvasWidth - cornerBracketLength, canvasHeight),
                    strokeWidth = cornerStrokeWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = bracketColor,
                    start = Offset(canvasWidth, canvasHeight),
                    end = Offset(canvasWidth, canvasHeight - cornerBracketLength),
                    strokeWidth = cornerStrokeWidth,
                    cap = StrokeCap.Round
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Hizalama İpucu Metni
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xCC031410))
                .border(1.dp, BorderSubtle, RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp, vertical = 7.dp)
        ) {
            Text(
                text = guideText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = TextPure,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Kaydırmalı Kesintisiz Zum Seçici (1.0x - 2.0x).
 * Kullanıcının normal kamera uygulamasındaki gibi 1.0 ile 2.0 arasındaki tüm ara değerleri
 * akıcı biçimde kaydırarak ayarlamasını sağlar.
 */
@Composable
private fun HudZoomContinuousSlider(
    currentZoom: Float,
    onZoomChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xD9011E1B))
            .border(1.dp, BorderHighlight, RoundedCornerShape(22.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Üst Anlık Değer Rozeti
        Text(
            text = String.format(java.util.Locale.US, "%.1fx", currentZoom),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = MabisGreenPrimary,
            fontFamily = FontFamily.Monospace
        )

        Spacer(modifier = Modifier.height(2.dp))

        // Kaydırma Çubuğu (1.0x - 2.0x)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.width(180.dp)
        ) {
            Text(
                text = "1x",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (currentZoom <= 1.05f) MabisGreenPrimary else TextTertiary,
                modifier = Modifier
                    .mabisTactilePress { onZoomChange(1.0f) }
                    .padding(end = 6.dp)
            )

            androidx.compose.material3.Slider(
                value = currentZoom,
                onValueChange = { newZoomValue ->
                    onZoomChange(newZoomValue)
                },
                valueRange = 1.0f..2.0f,
                colors = androidx.compose.material3.SliderDefaults.colors(
                    thumbColor = MabisGreenPrimary,
                    activeTrackColor = MabisGreenPrimary,
                    inactiveTrackColor = Color(0x3300E676)
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(26.dp)
            )

            Text(
                text = "2x",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (currentZoom >= 1.95f) MabisGreenPrimary else TextTertiary,
                modifier = Modifier
                    .mabisTactilePress { onZoomChange(2.0f) }
                    .padding(start = 6.dp)
            )
        }
    }
}

/**
 * Biyometrik Fütüristik Deklanşör Düğmesi.
 */
@Composable
private fun BiometricShutterButton(
    isCapturing: Boolean,
    onClick: () -> Unit
) {
    val shutterPulseTransition = rememberInfiniteTransition(label = "ShutterPulse")
    val pulseScale by shutterPulseTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "PulseScale"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(86.dp)
    ) {
        // Dış Işıltı Halkası
        Box(
            modifier = Modifier
                .size((78 * pulseScale).dp)
                .border(
                    width = 2.dp,
                    brush = Brush.sweepGradient(listOf(MabisCyanSecondary, MabisGreenPrimary, MabisCyanSecondary)),
                    shape = CircleShape
                )
        )

        // İç Deklanşör Düğmesi
        Box(
            modifier = Modifier
                .size(66.dp)
                .clip(CircleShape)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            if (isCapturing) Color(0xFF37474F) else MabisGreenPrimary,
                            if (isCapturing) Color(0xFF263238) else Color(0xFF00B0FF)
                        )
                    )
                )
                .mabisTactilePress(
                    enabled = !isCapturing,
                    pressedScale = 0.92f,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isCapturing) {
                CircularProgressIndicator(
                    color = TextPure,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(28.dp)
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_ui_camera),
                    contentDescription = "Fotoğraf Çek",
                    tint = Color(0xFF031410),
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

/**
 * Galeriden İçe Aktarma Düğmesi.
 */
@Composable
private fun GalleryImportButton(
    remainingSlots: Int = MAX_BATCH_GALLERY_SELECTION,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(46.dp)
                .background(Color(0x99031410), CircleShape)
                .border(1.dp, BorderSubtle, CircleShape)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_ui_image),
                contentDescription = "Galeriden Seç",
                tint = MabisCyanSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = if (remainingSlots > 0) "Galeri (1-$remainingSlots)" else "Galeri",
            fontSize = 9.sp,
            color = TextTertiary,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * Flaş / fener ikonlu geçiş butonu.
 */
@Composable
private fun TorchToggleButton(
    isTorchEnabled: Boolean,
    onToggleTorch: () -> Unit
) {
    IconButton(
        onClick = onToggleTorch,
        modifier = Modifier
            .size(42.dp)
            .background(
                color = if (isTorchEnabled) MabisGreenPrimary else Color(0x99031410),
                shape = CircleShape
            )
            .border(
                width = 1.dp,
                color = if (isTorchEnabled) MabisGreenPrimary else BorderSubtle,
                shape = CircleShape
            )
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_ui_bolt),
            contentDescription = "Flaş",
            tint = if (isTorchEnabled) Color(0xFF031410) else TextPure,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Ön / Arka Kamera Çevirme Butonu.
 */
@Composable
private fun CameraFlipButton(
    onFlipCamera: () -> Unit
) {
    IconButton(
        onClick = onFlipCamera,
        modifier = Modifier
            .size(42.dp)
            .background(Color(0x99031410), CircleShape)
            .border(1.dp, BorderSubtle, CircleShape)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_ui_refresh),
            contentDescription = "Kamerayı Çevir",
            tint = TextPure,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * CameraX Canlı Önizleme ve Dokunmatik Odaklama Bağlayıcı Bileşeni.
 */
@Composable
private fun CameraXLivePreview(
    modifier: Modifier = Modifier,
    isTorchEnabled: Boolean = false,
    lensFacing: Int = CameraSelector.LENS_FACING_BACK,
    zoomRatio: Float = ZOOM_RATIO_STANDARD,
    onCameraControlReady: (CameraControl) -> Unit,
    onImageCaptureReady: (ImageCapture) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var activeCameraControl by remember { mutableStateOf<CameraControl?>(null) }

    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    LaunchedEffect(isTorchEnabled, activeCameraControl) {
        try {
            activeCameraControl?.enableTorch(isTorchEnabled)
        } catch (_: Exception) {
            // Flaş desteklenmeyen cihazlarda güvenle yutulur
        }
    }

    LaunchedEffect(zoomRatio, activeCameraControl) {
        try {
            activeCameraControl?.setZoomRatio(zoomRatio)
        } catch (_: Exception) {
            // Zum ayarı hatası yutulur
        }
    }

    LaunchedEffect(lifecycleOwner, lensFacing) {
        try {
            val cameraProvider = ProcessCameraProvider.getInstance(context).get()
            val previewUseCase = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            val imageCaptureUseCase = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()

            onImageCaptureReady(imageCaptureUseCase)

            val cameraSelector = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }

            cameraProvider.unbindAll()
            val boundCamera: Camera = cameraProvider.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                previewUseCase,
                imageCaptureUseCase
            )
            activeCameraControl = boundCamera.cameraControl
            onCameraControlReady(boundCamera.cameraControl)
        } catch (_: Exception) {
            // Emülatör veya kamera yoksa hata güvenle yakalanır
        }
    }

    AndroidView(
        factory = {
            previewView.apply {
                setOnTouchListener { _, motionEvent ->
                    if (motionEvent.action == MotionEvent.ACTION_DOWN) {
                        try {
                            val meteringPoint = meteringPointFactory.createPoint(
                                motionEvent.x,
                                motionEvent.y
                            )
                            val focusAction = FocusMeteringAction.Builder(
                                meteringPoint,
                                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                            )
                                .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                .build()
                            activeCameraControl?.startFocusAndMetering(focusAction)
                        } catch (_: Exception) {
                            // Odaklama desteği olmayan cihaz
                        }
                    }
                    true
                }
            }
        },
        modifier = modifier
    )
}

/**
 * Fotoğraf yakalama işlemini tetikler ve önbellek dosyasına yazar.
 */
private fun TriggerPhotoCapture(
    imageCapture: ImageCapture,
    context: Context,
    onSuccess: (File) -> Unit,
    onError: (Exception) -> Unit
) {
    try {
        val storageDirectory = context.cacheDir
        val destinationFile = File(
            storageDirectory,
            "zooid_capture_${System.currentTimeMillis()}.jpg"
        )
        val outputOptions = ImageCapture.OutputFileOptions.Builder(destinationFile).build()

        imageCapture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    onSuccess(destinationFile)
                }

                override fun onError(captureException: ImageCaptureException) {
                    onError(captureException)
                }
            }
        )
    } catch (captureException: Exception) {
        onError(captureException)
    }
}

/**
 * Galeriden seçilen URI içeriğini önbellek dosyasına kopyalar.
 */
const val MAX_BATCH_GALLERY_SELECTION = 3

/**
 * Boş yuva sayısına göre galeriden tek seferde seçilebilecek en fazla fotoğraf sayısını hesaplar.
 */
fun ComputeRemainingGallerySlots(
    requiredSlots: Int,
    filledSlots: Int,
    maxBatchLimit: Int = MAX_BATCH_GALLERY_SELECTION
): Int {
    val openSlots = (requiredSlots - filledSlots).coerceAtLeast(0)
    return openSlots.coerceAtMost(maxBatchLimit.coerceAtLeast(1))
}

private fun CopyUriToDestinationFile(
    context: Context,
    sourceUri: Uri,
    batchIndex: Int = 0
): File {
    val destinationFile = File(
        context.cacheDir,
        "zooid_gallery_${System.currentTimeMillis()}_${batchIndex}_${System.nanoTime() % 10000}.jpg"
    )
    context.contentResolver.openInputStream(sourceUri)?.use { inputStream ->
        destinationFile.outputStream().use { outputStream ->
            inputStream.copyTo(outputStream)
        }
    }
    return destinationFile
}

/**
 * Kamera izni verilmediğinde kullanıcıyı bilgilendiren siber koyu ekran.
 */
@Composable
private fun CameraPermissionRationaleView(
    onRequestPermission: () -> Unit,
    onNavigateBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MabisDarkBackground)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .background(Color(0x3300E676), CircleShape)
                .border(1.5.dp, BorderHighlight, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_ui_camera),
                contentDescription = "Kamera İzni Gerekli",
                tint = MabisGreenPrimary,
                modifier = Modifier.size(38.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Kamera İzni Gerekli",
            style = MaterialTheme.typography.titleLarge,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = TextPure,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Sığır burun desenini canlı siber kılavuz çerçevesiyle taramak ve biyometrik kimlik tespiti yapmak için kamera erişimine izin vermeniz gerekmektedir.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp),
            lineHeight = 20.sp
        )

        Spacer(modifier = Modifier.height(32.dp))

        PrimaryButton(
            text = "Kamera İznini Etkinleştir",
            onClick = onRequestPermission
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "Ana Menüye Dön",
            color = MabisGreenPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .mabisTactilePress { onNavigateBack() }
                .padding(8.dp)
        )
    }
}

/**
 * Yerel kalite kontrolünü ve ardından sunucu tarafı çapraz-tür doğrulamasını (/quality) çalıştırır.
 */
private suspend fun ValidateCapturedFrameWithSpecies(
    imageFile: File,
    activeSpecies: String,
    qualityEvaluator: LocalImageQualityEvaluator,
    apiClient: ZooIdApiClient
): Pair<Boolean, String> {
    val localAssessment = withContext(Dispatchers.IO) {
        qualityEvaluator.AssessFile(imageFile)
    }
    if (!localAssessment.isPassed) {
        val mainReason = localAssessment.rejectionReasons.firstOrNull() ?: "Görüntü kalitesi yetersiz."
        val actionAdvice = localAssessment.recommendedAction ?: "Daha net ve odaklanmış bir kare çekin."
        return false to "$mainReason $actionAdvice"
    }

    return when (val serverResult = apiClient.CheckQuality(imageFile = imageFile, species = activeSpecies)) {
        is NetworkResult.Success -> {
            if (serverResult.data.isOk) {
                true to ""
            } else {
                val rejectionReason = serverResult.data.reasons.firstOrNull()
                    ?: "Görsel seçilen hayvan türüyle uyuşmuyor veya kalite eşiğinin altında."
                false to rejectionReason
            }
        }
        is NetworkResult.Error -> {
            false to serverResult.errorMessage
        }
        is NetworkResult.Failure -> {
            // Çevrimdışı durumda yerel kalite değerlendirmesi yeterli kabul edilir
            true to ""
        }
    }
}
