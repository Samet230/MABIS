package com.zooid.app.ui.components

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.zooid.app.ExternalActivityTracker
import com.zooid.app.R
import com.zooid.app.data.api.NetworkResult
import com.zooid.app.data.api.ZooIdApiClient
import com.zooid.app.data.image.ImageProcessingHelpers
import com.zooid.app.data.image.RememberScaledImageBitmap
import com.zooid.app.data.model.AnimalDocumentEntry
import com.zooid.app.data.model.AnimalHistoryEntry
import com.zooid.app.data.model.AnimalRecord
import com.zooid.app.data.model.AnimalTreatmentEntry
import com.zooid.app.data.model.AnimalVaccineEntry
import com.zooid.app.ui.theme.BorderMedium
import com.zooid.app.ui.theme.BorderSubtle
import com.zooid.app.ui.theme.MabisCyanSecondary
import com.zooid.app.ui.theme.MabisGreenPrimary
import com.zooid.app.ui.theme.ScreenBase
import com.zooid.app.ui.theme.SurfaceElevated
import com.zooid.app.ui.theme.TextPure
import com.zooid.app.ui.theme.TextSecondary
import com.zooid.app.ui.theme.TextTertiary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val NOT_SPECIFIED_LABEL = "Belirtilmedi"
private const val PASSPORT_DATE_PATTERN = "dd.MM.yyyy HH:mm"
private const val SHORT_DATE_PATTERN = "dd.MM.yyyy"
private const val MAX_PHOTO_DIMENSION_PX = 1280
private const val PHOTO_JPEG_QUALITY = 86

private fun FormatNowDateTime(): String =
    SimpleDateFormat(PASSPORT_DATE_PATTERN, Locale.getDefault()).format(Date())

private fun FormatTodayShort(): String =
    SimpleDateFormat(SHORT_DATE_PATTERN, Locale.getDefault()).format(Date())

private fun BuildAnimalHistoryWithEntry(
    existingEvents: List<AnimalHistoryEntry>,
    description: String,
    category: String
): List<AnimalHistoryEntry> {
    val newEntry = AnimalHistoryEntry(
        date = FormatNowDateTime(),
        description = description,
        category = category
    )
    return listOf(newEntry) + existingEvents
}

private fun ResolveDialablePhone(rawPhone: String): String {
    return rawPhone.trim().filter { ch -> ch.isDigit() || ch == '+' }
}

private fun ResolveSpeciesDisplayName(species: String): String {
    return when (species.trim().lowercase(Locale.ROOT)) {
        AnimalRecord.SPECIES_CAT -> "Kedi"
        AnimalRecord.SPECIES_DOG -> "Köpek"
        AnimalRecord.SPECIES_CATTLE -> "Büyükbaş / Sığır"
        else -> species.ifBlank { NOT_SPECIFIED_LABEL }
    }
}

private fun ResolveHealthStatusMeta(healthStatus: String, isStray: Boolean): Pair<String, Color> {
    return when (healthStatus.trim().lowercase(Locale.ROOT)) {
        AnimalRecord.HEALTHY -> "Sağlıklı" to MabisGreenPrimary
        AnimalRecord.SICK -> "Tedavi Sürecinde" to Color(0xFFF59E0B)
        AnimalRecord.QUARANTINE -> (if (isStray) "Yaralı / Müdahale" else "Karantina") to Color(0xFFEF4444)
        AnimalRecord.LOST -> "Kayıp" to Color(0xFFA855F7)
        else -> "Sağlıklı" to MabisGreenPrimary
    }
}

private fun ResolveOwnershipBool(animal: AnimalRecord): Boolean {
    return when (animal.ownershipType.trim().lowercase(Locale.ROOT)) {
        "owned" -> true
        "stray" -> false
        else -> animal.notes.contains("Sahipli Hayvan", ignoreCase = true)
    }
}

private fun ResolveNeuteredLabel(animal: AnimalRecord): String {
    return when (animal.neuteredStatus.trim().lowercase(Locale.ROOT)) {
        "yes" -> "Yapıldı"
        "no" -> "Yapılmadı"
        else -> when {
            animal.notes.contains("Kısırlaştırıldı: Evet", ignoreCase = true) -> "Yapıldı"
            animal.notes.contains("Kısırlaştırıldı: Hayır", ignoreCase = true) -> "Yapılmadı"
            else -> NOT_SPECIFIED_LABEL
        }
    }
}

private fun SavePassportBitmapToFilesDir(context: Context, animalId: String, bitmap: Bitmap): String? {
    return try {
        val safeId = animalId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "animal" }
        val photoDir = File(context.filesDir, "animal_photos").apply { mkdirs() }
        val targetFile = File(photoDir, "${safeId}_${System.currentTimeMillis()}.jpg")
        val saved = ImageProcessingHelpers.SaveScaledBitmapToFile(
            sourceBitmap = bitmap,
            destinationFile = targetFile,
            maxDimensionPx = MAX_PHOTO_DIMENSION_PX,
            jpegQuality = PHOTO_JPEG_QUALITY
        )
        targetFile.takeIf { saved && it.exists() && it.length() > 0L }?.absolutePath
    } catch (_: Exception) {
        null
    }
}

private fun SavePassportUriToFilesDir(context: Context, animalId: String, sourceUri: Uri): String? {
    return try {
        val safeId = animalId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "animal" }
        val photoDir = File(context.filesDir, "animal_photos").apply { mkdirs() }
        val targetFile = File(photoDir, "${safeId}_${System.currentTimeMillis()}.jpg")
        val saved = ImageProcessingHelpers.SaveCompressedUriToFile(
            context = context,
            sourceUri = sourceUri,
            destinationFile = targetFile,
            maxDimensionPx = MAX_PHOTO_DIMENSION_PX,
            jpegQuality = PHOTO_JPEG_QUALITY
        )
        if (saved && targetFile.exists() && targetFile.length() > 0L) {
            targetFile.absolutePath
        } else {
            context.contentResolver.openInputStream(sourceUri)?.use { inputStream ->
                targetFile.outputStream().use { outputStream -> inputStream.copyTo(outputStream) }
            }
            targetFile.takeIf { it.exists() && it.length() > 0L }?.absolutePath
        }
    } catch (_: Exception) {
        null
    }
}

/**
 * Büyükbaş ve Sokak Hayvanı Detay Bilgi Penceresi (Tamamen gerçek ve kalıcı verilerle).
 */
@Composable
fun AnimalPassportDetailModal(
    animal: AnimalRecord,
    onDismiss: () -> Unit,
    onVerifyClick: (animalId: String) -> Unit = {},
    onUpdateStatus: (newStatus: String) -> Unit = {},
    onAnimalUpdated: (updatedAnimal: AnimalRecord) -> Unit = {},
    onDeleteAnimal: (animalId: String) -> Unit = {},
    onFollowChanged: () -> Unit = {},
    isReadOnly: Boolean = false
) {
    val context = LocalContext.current
    val modalCoroutineScope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf("general") }
    var currentAnimal by remember(animal) { mutableStateOf(animal) }

    var isMoreMenuExpanded by remember { mutableStateOf(false) }
    var isAssignVetModalOpen by remember { mutableStateOf(false) }
    var isEditAnimalModalOpen by remember { mutableStateOf(false) }
    var isDeleteConfirmOpen by remember { mutableStateOf(false) }
    var isAdoptionModalOpen by remember { mutableStateOf(false) }
    var isAddTreatmentModalOpen by remember { mutableStateOf(false) }
    var isAddVaccineModalOpen by remember { mutableStateOf(false) }
    var isAddDocumentModalOpen by remember { mutableStateOf(false) }
    var isAddPhotoModalOpen by remember { mutableStateOf(false) }

    var selectedFullscreenPhotoPath by remember { mutableStateOf<String?>(null) }
    var detailListModalTitle by remember { mutableStateOf<String?>(null) }
    var detailListModalItems by remember { mutableStateOf<List<Triple<String, String, String>>>(emptyList()) }
    var isFollowedByUser by remember(animal.animalId) { mutableStateOf(false) }
    var isFollowBusy by remember(animal.animalId) { mutableStateOf(false) }

    val persistUpdatedAnimal: (AnimalRecord, String?) -> Unit = { updatedRecord, toastText ->
        currentAnimal = updatedRecord
        onAnimalUpdated(updatedRecord)
        if (!toastText.isNullOrBlank()) {
            Toast.makeText(context, toastText, Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(animal.animalId) {
        if (ZooIdApiClient.GetAuthToken() == null) return@LaunchedEffect
        val apiClient = ZooIdApiClient.GetInstance()
        when (val listResult = apiClient.GetFollowedAnimals()) {
            is NetworkResult.Success -> {
                isFollowedByUser = listResult.data.any { followedItem ->
                    followedItem.animalId == currentAnimal.animalId
                }
            }
            else -> {}
        }
    }

    val isStray = currentAnimal.species != AnimalRecord.SPECIES_CATTLE || currentAnimal.animalId.startsWith("SK-")
    val isOwned = ResolveOwnershipBool(currentAnimal)
    val (statusLabel, statusColor) = ResolveHealthStatusMeta(currentAnimal.healthStatus, isStray)

    val allPhotoPaths = remember(currentAnimal.localImagePath, currentAnimal.photoPaths) {
        buildList {
            if (!currentAnimal.localImagePath.isNullOrBlank()) add(currentAnimal.localImagePath!!.trim())
            currentAnimal.photoPaths.forEach { entry ->
                val cleanPath = entry.trim()
                if (cleanPath.isNotBlank() && cleanPath !in this) add(cleanPath)
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { capturedBitmap: Bitmap? ->
        ExternalActivityTracker.isExpectingExternalResult = false
        if (capturedBitmap != null) {
            modalCoroutineScope.launch {
                val savedPath = withContext(Dispatchers.IO) {
                    SavePassportBitmapToFilesDir(context, currentAnimal.animalId, capturedBitmap)
                }
                if (savedPath != null) {
                    val mergedPhotos = listOf(savedPath) + allPhotoPaths.filterNot { it == savedPath }
                    val updated = currentAnimal.copy(
                        localImagePath = currentAnimal.localImagePath?.takeIf { File(it).exists() } ?: savedPath,
                        photoPaths = mergedPhotos,
                        historyEvents = BuildAnimalHistoryWithEntry(
                            currentAnimal.historyEvents,
                            "Albüme yeni kamera fotoğrafı eklendi.",
                            "Fotoğraf"
                        )
                    )
                    isAddPhotoModalOpen = false
                    persistUpdatedAnimal(updated, "Fotoğraf kaydedildi.")
                } else {
                    Toast.makeText(context, "Fotoğraf kaydedilemedi.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            ExternalActivityTracker.isExpectingExternalResult = true
            runCatching { cameraLauncher.launch(null) }.onFailure {
                ExternalActivityTracker.isExpectingExternalResult = false
                Toast.makeText(context, "Kamera başlatılamadı.", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Fotoğraf çekmek için kamera izni gerekiyor.", Toast.LENGTH_LONG).show()
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { selectedUri: Uri? ->
        ExternalActivityTracker.isExpectingExternalResult = false
        if (selectedUri != null) {
            modalCoroutineScope.launch {
                val savedPath = withContext(Dispatchers.IO) {
                    SavePassportUriToFilesDir(context, currentAnimal.animalId, selectedUri)
                }
                if (savedPath != null) {
                    val mergedPhotos = listOf(savedPath) + allPhotoPaths.filterNot { it == savedPath }
                    val updated = currentAnimal.copy(
                        localImagePath = currentAnimal.localImagePath?.takeIf { File(it).exists() } ?: savedPath,
                        photoPaths = mergedPhotos,
                        historyEvents = BuildAnimalHistoryWithEntry(
                            currentAnimal.historyEvents,
                            "Albüme galeriden yeni fotoğraf eklendi.",
                            "Fotoğraf"
                        )
                    )
                    isAddPhotoModalOpen = false
                    persistUpdatedAnimal(updated, "Görsel albüme eklendi.")
                } else {
                    Toast.makeText(context, "Görsel okunamadı.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val handleCallContact: () -> Unit = {
        val dialablePhone = ResolveDialablePhone(currentAnimal.contactPhone)
        if (dialablePhone.isBlank()) {
            Toast.makeText(
                context,
                "Kayıtlı iletişim numarası yok. Düzenle ekranından telefon numarası ekleyebilirsiniz.",
                Toast.LENGTH_LONG
            ).show()
            if (!isReadOnly) {
                isEditAnimalModalOpen = true
            }
        } else {
            try {
                ExternalActivityTracker.isExpectingExternalResult = true
                val callIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$dialablePhone"))
                context.startActivity(callIntent)
            } catch (_: Exception) {
                ExternalActivityTracker.isExpectingExternalResult = false
                Toast.makeText(context, "Arama uygulaması açılamadı: ${currentAnimal.contactPhone}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val handleSmsContact: () -> Unit = {
        val dialablePhone = ResolveDialablePhone(currentAnimal.contactPhone)
        if (dialablePhone.isBlank()) {
            Toast.makeText(
                context,
                "Kayıtlı iletişim numarası yok. Düzenle ekranından telefon numarası ekleyebilirsiniz.",
                Toast.LENGTH_LONG
            ).show()
            if (!isReadOnly) {
                isEditAnimalModalOpen = true
            }
        } else {
            try {
                ExternalActivityTracker.isExpectingExternalResult = true
                val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$dialablePhone")).apply {
                    putExtra("sms_body", "${currentAnimal.animalId} hakkında bilgi almak istiyorum.")
                }
                context.startActivity(smsIntent)
            } catch (_: Exception) {
                ExternalActivityTracker.isExpectingExternalResult = false
                Toast.makeText(context, "Mesaj uygulaması açılamadı.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val handleToggleOwnership: (Boolean) -> Unit = { makeOwned ->
        if (!isReadOnly) {
            val updated = currentAnimal.copy(
                ownershipType = if (makeOwned) "owned" else "stray",
                historyEvents = BuildAnimalHistoryWithEntry(
                    currentAnimal.historyEvents,
                    if (makeOwned) "Statü 'Sahipli Hayvan' olarak güncellendi." else "Statü 'Sokak Hayvanı' olarak güncellendi.",
                    "Durum"
                )
            )
            persistUpdatedAnimal(
                updated,
                if (makeOwned) "Statü güncellendi: Sahipli Hayvan" else "Statü güncellendi: Sokak Hayvanı"
            )
        }
    }

    val handleShare = {
        try {
            val shareText = buildString {
                appendLine("MABIS Hayvan Pasaportu")
                appendLine("---------------------------")
                appendLine("Küpe/Çip ID: ${currentAnimal.animalId}")
                appendLine("İsim: ${currentAnimal.name.ifBlank { NOT_SPECIFIED_LABEL }}")
                appendLine("Tür: ${ResolveSpeciesDisplayName(currentAnimal.species)}")
                appendLine("Irk: ${currentAnimal.breed.ifBlank { NOT_SPECIFIED_LABEL }}")
                appendLine("Sağlık Durumu: $statusLabel")
                appendLine("Konum: ${currentAnimal.barnName.ifBlank { NOT_SPECIFIED_LABEL }}")
                appendLine("Sahip / Sorumlu: ${currentAnimal.contactName.ifBlank { NOT_SPECIFIED_LABEL }}")
                appendLine("Telefon: ${currentAnimal.contactPhone.ifBlank { NOT_SPECIFIED_LABEL }}")
                appendLine("Kayıt Tarihi: ${currentAnimal.registrationDate.ifBlank { NOT_SPECIFIED_LABEL }}")
            }.trim()

            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("MABIS Pasaport", shareText))

            ExternalActivityTracker.isExpectingExternalResult = true
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                putExtra(Intent.EXTRA_TEXT, shareText)
                putExtra(Intent.EXTRA_SUBJECT, "MABIS Hayvan Pasaportu - ${currentAnimal.animalId}")
                type = "text/plain"
            }
            context.startActivity(Intent.createChooser(shareIntent, "Hayvan Pasaportunu Paylaş"))
        } catch (_: Exception) {
            Toast.makeText(context, "${currentAnimal.animalId} panoya kopyalandı.", Toast.LENGTH_SHORT).show()
        }
    }

    val handleDocShare: (AnimalDocumentEntry) -> Unit = { documentEntry ->
        try {
            ExternalActivityTracker.isExpectingExternalResult = true
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                putExtra(Intent.EXTRA_TITLE, documentEntry.title)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "MABIS Hayvan Belgesi: ${documentEntry.title}\nKimlik No: ${currentAnimal.animalId}\nDetay: ${documentEntry.info}"
                )
                type = "text/plain"
            }
            context.startActivity(Intent.createChooser(shareIntent, "${documentEntry.title} Belgesini Paylaş"))
        } catch (_: Exception) {
            Toast.makeText(context, "${documentEntry.title} paylaşılamadı.", Toast.LENGTH_SHORT).show()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF061413))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 1. ÜST BAR
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0x33000000))
                            .border(0.5.dp, BorderSubtle, CircleShape)
                            .clickable { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Geri",
                            tint = TextPure,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0x33000000))
                                .border(0.5.dp, BorderSubtle, CircleShape)
                                .clickable { handleShare() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Paylaş", tint = TextPure, modifier = Modifier.size(18.dp))
                        }

                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0x33000000))
                                .border(0.5.dp, BorderSubtle, CircleShape)
                                .clickable { isMoreMenuExpanded = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Seçenekler", tint = TextPure, modifier = Modifier.size(18.dp))

                            DropdownMenu(
                                expanded = isMoreMenuExpanded,
                                onDismissRequest = { isMoreMenuExpanded = false },
                                modifier = Modifier.background(Color(0xFF0C2426))
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Kimlik No Kopyala", color = TextPure, fontSize = 12.sp) },
                                    onClick = {
                                        isMoreMenuExpanded = false
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("Kimlik No", currentAnimal.animalId))
                                        Toast.makeText(context, "${currentAnimal.animalId} panoya kopyalandı.", Toast.LENGTH_SHORT).show()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Biyometrik Doğrula", color = MabisCyanSecondary, fontSize = 12.sp) },
                                    onClick = {
                                        isMoreMenuExpanded = false
                                        onVerifyClick(currentAnimal.animalId)
                                    }
                                )
                                if (!isReadOnly) {
                                    DropdownMenuItem(
                                        text = { Text("Bilgileri Düzenle", color = TextPure, fontSize = 12.sp) },
                                        onClick = {
                                            isMoreMenuExpanded = false
                                            isEditAnimalModalOpen = true
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Pasaportu Paylaş", color = TextPure, fontSize = 12.sp) },
                                    onClick = {
                                        isMoreMenuExpanded = false
                                        handleShare()
                                    }
                                )
                                if (!isReadOnly) {
                                    DropdownMenuItem(
                                        text = { Text("Kaydı Sil / Arşivle", color = Color(0xFFEF4444), fontSize = 12.sp) },
                                        onClick = {
                                            isMoreMenuExpanded = false
                                            isDeleteConfirmOpen = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. ÖZET BAŞLIK KARTI (Gerçek fotoğraf + gerçek veriler)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2224)),
                    border = BorderStroke(1.dp, Color(0x3300E676))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AnimalThumbnailImage(
                            species = currentAnimal.species,
                            localImagePath = currentAnimal.localImagePath,
                            photoPaths = allPhotoPaths,
                            contentDescription = currentAnimal.animalId,
                            sizeDp = 82.dp,
                            cornerRadiusDp = 14.dp,
                            borderColor = MabisGreenPrimary,
                            borderWidth = 1.5.dp,
                            maxDimensionPx = 640,
                            modifier = Modifier.clickable {
                                val firstPhoto = allPhotoPaths.firstOrNull { pathCandidate ->
                                    IsRemoteAnimalImagePath(pathCandidate) || File(pathCandidate).exists()
                                }
                                if (firstPhoto != null) {
                                    selectedFullscreenPhotoPath = firstPhoto
                                }
                            }
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (currentAnimal.name.isNotBlank()) "${currentAnimal.name} (${currentAnimal.animalId})" else currentAnimal.animalId,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPure,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(statusColor.copy(alpha = 0.15f))
                                        .border(0.8.dp, statusColor, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = statusLabel,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = statusColor,
                                        maxLines = 1
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isStray && isOwned) Color(0x26F59E0B) else Color(0xFF0C2B30))
                                        .border(
                                            0.8.dp,
                                            if (isStray && isOwned) Color(0xFFF59E0B) else Color(0xFF134E4A),
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable(enabled = isStray && !isReadOnly) {
                                            handleToggleOwnership(!isOwned)
                                        }
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = when {
                                            !isStray -> "Büyükbaş"
                                            isOwned -> "Sahipli Hayvan"
                                            else -> "Sokak Hayvanı"
                                        },
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = when {
                                            !isStray -> MabisGreenPrimary
                                            isOwned -> Color(0xFFF59E0B)
                                            else -> MabisCyanSecondary
                                        },
                                        maxLines = 1
                                    )
                                }
                                if (isReadOnly) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0x2238BDF8))
                                            .border(0.8.dp, Color(0xFF38BDF8), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "Salt Okunur Bilgi Kartı",
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF38BDF8),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(5.dp))
                            val headerSummaryParts = listOfNotNull(
                                ResolveSpeciesDisplayName(currentAnimal.species),
                                currentAnimal.breed.takeIf { it.isNotBlank() },
                                currentAnimal.gender.takeIf { it.isNotBlank() },
                                currentAnimal.age.takeIf { it.isNotBlank() },
                                currentAnimal.weight.takeIf { it.isNotBlank() }
                            ).joinToString(" • ")
                            Text(
                                text = headerSummaryParts,
                                fontSize = 10.5.sp,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "Konum: ${currentAnimal.barnName.ifBlank { currentAnimal.lastSeenLocation.ifBlank { NOT_SPECIFIED_LABEL } }}",
                                fontSize = 9.5.sp,
                                color = TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "İletişim: ${currentAnimal.contactPhone.ifBlank { NOT_SPECIFIED_LABEL }}",
                                fontSize = 9.5.sp,
                                color = if (currentAnimal.contactPhone.isNotBlank()) MabisGreenPrimary else TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 3. TAKİP DÜĞMESİ
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isFollowedByUser) MabisGreenPrimary.copy(alpha = 0.2f) else Color(0xFF0A2226))
                        .border(
                            1.dp,
                            if (isFollowedByUser) MabisGreenPrimary else MabisCyanSecondary.copy(alpha = 0.55f),
                            RoundedCornerShape(12.dp)
                        )
                        .clickable {
                            if (isFollowBusy) return@clickable
                            if (ZooIdApiClient.GetAuthToken() == null) {
                                Toast.makeText(context, "Hayvan takibi için hesabınıza giriş yapın.", Toast.LENGTH_SHORT).show()
                                return@clickable
                            }
                            isFollowBusy = true
                            val apiClient = ZooIdApiClient.GetInstance()
                            modalCoroutineScope.launch {
                                val followCallResult = if (isFollowedByUser) {
                                    apiClient.UnfollowAnimal(currentAnimal.animalId)
                                } else {
                                    apiClient.FollowAnimal(currentAnimal.animalId, currentAnimal.species, currentAnimal.name)
                                }
                                when (followCallResult) {
                                    is NetworkResult.Success -> {
                                        isFollowedByUser = !isFollowedByUser
                                        onFollowChanged()
                                        Toast.makeText(context, followCallResult.data.message, Toast.LENGTH_SHORT).show()
                                    }
                                    is NetworkResult.Error -> Toast.makeText(context, followCallResult.errorMessage, Toast.LENGTH_SHORT).show()
                                    else -> Toast.makeText(context, "Sunucuya erişilemedi.", Toast.LENGTH_SHORT).show()
                                }
                                isFollowBusy = false
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(if (isFollowedByUser) R.drawable.ic_ui_check else R.drawable.ic_ui_bell),
                            contentDescription = null,
                            tint = if (isFollowedByUser) MabisGreenPrimary else MabisCyanSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                isFollowBusy -> "Güncelleniyor..."
                                isFollowedByUser -> "Takip Ediliyor (Bırak)"
                                else -> "Hayvanı Takip Et (Durum Değişiminde Bildirim Al)"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isFollowedByUser) MabisGreenPrimary else MabisCyanSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 4. SEKMELER
                val detailTabs = listOf(
                    Triple("general", "Genel Bilgiler", if (isStray) R.drawable.ic_ui_user else R.drawable.ic_ui_tag),
                    Triple("health", "Sağlık", R.drawable.ic_mabis_shield_check),
                    Triple("vaccine", "Aşılar", R.drawable.ic_mabis_syringe),
                    Triple("history", "Geçmiş", R.drawable.ic_ui_clock),
                    Triple("documents", "Belgeler", R.drawable.ic_ui_document),
                    Triple("photos", "Fotoğraflar", R.drawable.ic_ui_image)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    detailTabs.forEach { (tabKey, label, iconRes) ->
                        val isSelected = selectedTab == tabKey
                        val itemColor = if (isSelected) MabisGreenPrimary else TextSecondary
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clickable { selectedTab = tabKey }
                                .padding(vertical = 4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(painter = painterResource(iconRes), contentDescription = null, modifier = Modifier.size(13.dp), tint = itemColor)
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(label, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal, color = itemColor, maxLines = 1)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            if (isSelected) {
                                Box(modifier = Modifier.width(38.dp).height(2.5.dp).clip(RoundedCornerShape(2.dp)).background(MabisGreenPrimary))
                            } else {
                                Spacer(modifier = Modifier.height(2.5.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 5. SEKME İÇERİKLERİ (Sıfır mock veri)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    when (selectedTab) {
                        "general" -> PassportGeneralTabContent(
                            animal = currentAnimal,
                            isStray = isStray,
                            isOwned = isOwned,
                            isReadOnly = isReadOnly,
                            onEditClick = { isEditAnimalModalOpen = true },
                            onCallContact = handleCallContact,
                            onToggleOwnership = handleToggleOwnership,
                            onAdoptClick = { isAdoptionModalOpen = true }
                        )
                        "health" -> PassportHealthTabContent(
                            animal = currentAnimal,
                            statusLabel = statusLabel,
                            statusColor = statusColor,
                            isReadOnly = isReadOnly,
                            onAddTreatmentClick = { isAddTreatmentModalOpen = true },
                            onDeleteTreatmentClick = { entry ->
                                val updated = currentAnimal.copy(
                                    treatments = currentAnimal.treatments.filterNot { it.id == entry.id },
                                    historyEvents = BuildAnimalHistoryWithEntry(
                                        currentAnimal.historyEvents,
                                        "Tedavi kaydı silindi: ${entry.title}",
                                        "Sağlık"
                                    )
                                )
                                persistUpdatedAnimal(updated, "${entry.title} kaydı silindi.")
                            },
                            onViewAllClick = { title, rows ->
                                detailListModalTitle = title
                                detailListModalItems = rows
                            }
                        )
                        "vaccine" -> PassportVaccinesTabContent(
                            vaccines = currentAnimal.vaccines,
                            isReadOnly = isReadOnly,
                            onAddVaccineClick = { isAddVaccineModalOpen = true },
                            onDeleteVaccineClick = { entry ->
                                val updated = currentAnimal.copy(
                                    vaccines = currentAnimal.vaccines.filterNot { it.id == entry.id },
                                    historyEvents = BuildAnimalHistoryWithEntry(
                                        currentAnimal.historyEvents,
                                        "Aşı kaydı silindi: ${entry.name}",
                                        "Aşı"
                                    )
                                )
                                persistUpdatedAnimal(updated, "${entry.name} kaydı silindi.")
                            },
                            onViewAllClick = { title, rows ->
                                detailListModalTitle = title
                                detailListModalItems = rows
                            }
                        )
                        "history" -> PassportHistoryTabContent(
                            historyEvents = currentAnimal.historyEvents,
                            onViewAllClick = { title, rows ->
                                detailListModalTitle = title
                                detailListModalItems = rows
                            }
                        )
                        "documents" -> PassportDocumentsTabContent(
                            documents = currentAnimal.documents,
                            isReadOnly = isReadOnly,
                            onAddDocumentClick = { isAddDocumentModalOpen = true },
                            onDeleteDocumentClick = { entry ->
                                val updated = currentAnimal.copy(
                                    documents = currentAnimal.documents.filterNot { it.id == entry.id },
                                    historyEvents = BuildAnimalHistoryWithEntry(
                                        currentAnimal.historyEvents,
                                        "Belge kaldırıldı: ${entry.title}",
                                        "Belge"
                                    )
                                )
                                persistUpdatedAnimal(updated, "${entry.title} kaldırıldı.")
                            },
                            onShareDocument = handleDocShare,
                            onViewAllClick = { title, rows ->
                                detailListModalTitle = title
                                detailListModalItems = rows
                            }
                        )
                        "photos" -> PassportPhotosTabContent(
                            photoPaths = allPhotoPaths,
                            isReadOnly = isReadOnly,
                            onPhotoClick = { pathItem -> selectedFullscreenPhotoPath = pathItem },
                            onAddPhotoClick = { isAddPhotoModalOpen = true },
                            onDeletePhotoClick = { pathToRemove ->
                                val remaining = allPhotoPaths.filterNot { it == pathToRemove }
                                val updated = currentAnimal.copy(
                                    localImagePath = remaining.firstOrNull(),
                                    photoPaths = remaining,
                                    historyEvents = BuildAnimalHistoryWithEntry(
                                        currentAnimal.historyEvents,
                                        "Albümden bir fotoğraf kaldırıldı.",
                                        "Fotoğraf"
                                    )
                                )
                                persistUpdatedAnimal(updated, "Fotoğraf kaldırıldı.")
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                // 6. SABİT ALT EYLEM BARI (Gerçek iletişim numarası arar!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0A1918))
                        .border(1.dp, BorderSubtle)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Sol alt: İletişim / Ara (Kayıtlı telefon numarası)
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { handleCallContact() },
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2224)),
                        border = BorderStroke(
                            1.dp,
                            if (currentAnimal.contactPhone.isNotBlank()) MabisGreenPrimary.copy(alpha = 0.6f) else BorderSubtle
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Phone,
                                contentDescription = null,
                                tint = if (currentAnimal.contactPhone.isNotBlank()) MabisGreenPrimary else TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isStray) "İletişim" else "Ara",
                                fontSize = 11.5.sp,
                                color = if (currentAnimal.contactPhone.isNotBlank()) MabisGreenPrimary else TextSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (isStray) {
                        Card(
                            modifier = Modifier
                                .weight(1.7f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (isReadOnly) {
                                        Toast.makeText(context, "Misafir modunda veteriner atanamaz.", Toast.LENGTH_SHORT).show()
                                    } else {
                                        isAssignVetModalOpen = true
                                    }
                                },
                            colors = CardDefaults.cardColors(containerColor = MabisGreenPrimary)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_ui_user),
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = Color(0xFF031410)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Veteriner / Kurum",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF031410),
                                    maxLines = 1
                                )
                            }
                        }
                    } else {
                        Card(
                            modifier = Modifier
                                .weight(1.1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { handleSmsContact() },
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2224)),
                            border = BorderStroke(1.dp, BorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_ui_mail),
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = TextSecondary
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Mesaj", fontSize = 11.5.sp, color = TextSecondary)
                            }
                        }
                    }

                    if (!isReadOnly) {
                        Card(
                            modifier = Modifier
                                .weight(1.1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { isEditAnimalModalOpen = true },
                            colors = CardDefaults.cardColors(containerColor = if (isStray) Color(0xFF0F2224) else MabisGreenPrimary),
                            border = if (isStray) BorderStroke(1.dp, MabisCyanSecondary.copy(alpha = 0.5f)) else null
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = if (isStray) MabisCyanSecondary else Color(0xFF031410),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Düzenle",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isStray) MabisCyanSecondary else Color(0xFF031410)
                                )
                            }
                        }
                    }
                }
            }

            // =================================================================
            // MODALLAR
            // =================================================================

            // A. Veteriner / Kurum Ata Modalı (Sabit Bursa listesi yok, serbest kayıt)
            if (isAssignVetModalOpen) {
                var vetInput by remember { mutableStateOf(currentAnimal.assignedVet) }
                Dialog(onDismissRequest = { isAssignVetModalOpen = false }) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.dp, BorderMedium, RoundedCornerShape(20.dp)),
                        color = ScreenBase
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Sorumlu Veteriner / Kurum", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPure)
                            Text(
                                "${currentAnimal.animalId} için sorumlu veteriner hekim veya kurum adını girin:",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                            PassportOutlinedField(
                                value = vetInput,
                                onValueChange = { vetInput = it },
                                label = "Veteriner / Kurum Adı",
                                placeholder = "Örn: Harput Patiler Veteriner Kliniği"
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GhostButton(text = "Vazgeç", onClick = { isAssignVetModalOpen = false }, modifier = Modifier.weight(1f))
                                PrimaryButton(
                                    text = "Kaydet",
                                    onClick = {
                                        val cleanVet = vetInput.trim()
                                        val updated = currentAnimal.copy(
                                            assignedVet = cleanVet,
                                            historyEvents = BuildAnimalHistoryWithEntry(
                                                currentAnimal.historyEvents,
                                                if (cleanVet.isNotBlank()) "Sorumlu veteriner/kurum güncellendi: $cleanVet" else "Sorumlu veteriner/kurum bilgisi temizlendi.",
                                                "Atama"
                                            )
                                        )
                                        isAssignVetModalOpen = false
                                        persistUpdatedAnimal(updated, "Sorumlu veteriner güncellendi.")
                                    },
                                    modifier = Modifier.weight(1.1f)
                                )
                            }
                        }
                    }
                }
            }

            // B. Kapsamlı 5 Bölümlü "Bilgileri Düzenle" Modalı
            if (isEditAnimalModalOpen) {
                ComprehensiveAnimalEditDialog(
                    animal = currentAnimal,
                    isStray = isStray,
                    onDismiss = { isEditAnimalModalOpen = false },
                    onSave = { updatedAnimal ->
                        isEditAnimalModalOpen = false
                        val previousStatus = currentAnimal.healthStatus
                        val withHistory = updatedAnimal.copy(
                            historyEvents = BuildAnimalHistoryWithEntry(
                                currentAnimal.historyEvents,
                                "Hayvan genel, fiziksel ve iletişim bilgileri güncellendi.",
                                "Güncelleme"
                            )
                        )
                        persistUpdatedAnimal(withHistory, "${withHistory.animalId} bilgileri güncellendi.")
                        if (previousStatus != withHistory.healthStatus) {
                            onUpdateStatus(withHistory.healthStatus)
                        }
                    }
                )
            }

            // C. Yeni Tedavi / Durum Ekleme Modalı
            if (isAddTreatmentModalOpen) {
                var treatmentTitle by remember { mutableStateOf("") }
                var treatmentStatus by remember { mutableStateOf("Tedavi") }
                var treatmentDate by remember { mutableStateOf(FormatTodayShort()) }
                var treatmentNote by remember { mutableStateOf("") }

                Dialog(onDismissRequest = { isAddTreatmentModalOpen = false }) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth(0.94f)
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.dp, BorderMedium, RoundedCornerShape(20.dp)),
                        color = ScreenBase
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(20.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Yeni Tedavi / Hastalık Ekle", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPure)
                            PassportOutlinedField(value = treatmentTitle, onValueChange = { treatmentTitle = it }, label = "Hastalık / Durum Başlığı *", placeholder = "Örn: Yara bakımı, Enfeksiyon")
                            SelectionChipsRow(
                                options = listOf("Tedavi" to "Tedavi", "İyileşti" to "İyileşti", "Kritik" to "Kritik"),
                                selectedValue = treatmentStatus,
                                onSelected = { treatmentStatus = it }
                            )
                            PassportOutlinedField(value = treatmentDate, onValueChange = { treatmentDate = it }, label = "Tarih / Süreç")
                            PassportOutlinedField(value = treatmentNote, onValueChange = { treatmentNote = it }, label = "Açıklama / İlaç Notu", maxLines = 3)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GhostButton(text = "Vazgeç", onClick = { isAddTreatmentModalOpen = false }, modifier = Modifier.weight(1f))
                                PrimaryButton(
                                    text = "Kaydet",
                                    onClick = {
                                        if (treatmentTitle.isBlank()) {
                                            Toast.makeText(context, "Lütfen başlık girin.", Toast.LENGTH_SHORT).show()
                                            return@PrimaryButton
                                        }
                                        val newEntry = AnimalTreatmentEntry(
                                            title = treatmentTitle.trim(),
                                            status = treatmentStatus,
                                            date = treatmentDate.trim().ifBlank { FormatTodayShort() },
                                            note = treatmentNote.trim()
                                        )
                                        val updated = currentAnimal.copy(
                                            treatments = listOf(newEntry) + currentAnimal.treatments,
                                            historyEvents = BuildAnimalHistoryWithEntry(
                                                currentAnimal.historyEvents,
                                                "Tedavi eklendi: ${newEntry.title} (${newEntry.status})",
                                                "Sağlık"
                                            )
                                        )
                                        isAddTreatmentModalOpen = false
                                        persistUpdatedAnimal(updated, "Tedavi kaydı eklendi.")
                                    },
                                    modifier = Modifier.weight(1.2f)
                                )
                            }
                        }
                    }
                }
            }

            // D. Yeni Aşı Ekleme Modalı
            if (isAddVaccineModalOpen) {
                var vaccineName by remember { mutableStateOf("") }
                var vaccineDate by remember { mutableStateOf(FormatTodayShort()) }
                var vaccineDose by remember { mutableStateOf("Tek Doz") }
                var vaccineVet by remember { mutableStateOf(currentAnimal.assignedVet) }

                Dialog(onDismissRequest = { isAddVaccineModalOpen = false }) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth(0.94f)
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.dp, BorderMedium, RoundedCornerShape(20.dp)),
                        color = ScreenBase
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(20.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Yeni Aşı Ekle", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPure)
                            PassportOutlinedField(
                                value = vaccineName,
                                onValueChange = { vaccineName = it },
                                label = "Aşı Adı *",
                                placeholder = if (isStray) "Örn: Kuduz, Karma" else "Örn: Şap, Bruselloz"
                            )
                            PassportOutlinedField(value = vaccineDate, onValueChange = { vaccineDate = it }, label = "Uygulama Tarihi")
                            PassportOutlinedField(value = vaccineDose, onValueChange = { vaccineDose = it }, label = "Doz / Durum")
                            PassportOutlinedField(value = vaccineVet, onValueChange = { vaccineVet = it }, label = "Uygulayan Veteriner")
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GhostButton(text = "Vazgeç", onClick = { isAddVaccineModalOpen = false }, modifier = Modifier.weight(1f))
                                PrimaryButton(
                                    text = "Kaydet",
                                    onClick = {
                                        if (vaccineName.isBlank()) {
                                            Toast.makeText(context, "Lütfen aşı adını girin.", Toast.LENGTH_SHORT).show()
                                            return@PrimaryButton
                                        }
                                        val newEntry = AnimalVaccineEntry(
                                            name = vaccineName.trim(),
                                            date = vaccineDate.trim().ifBlank { FormatTodayShort() },
                                            doseOrStatus = vaccineDose.trim().ifBlank { "Tamamlandı" },
                                            vet = vaccineVet.trim()
                                        )
                                        val updated = currentAnimal.copy(
                                            vaccines = listOf(newEntry) + currentAnimal.vaccines,
                                            historyEvents = BuildAnimalHistoryWithEntry(
                                                currentAnimal.historyEvents,
                                                "Aşı eklendi: ${newEntry.name}",
                                                "Aşı"
                                            )
                                        )
                                        isAddVaccineModalOpen = false
                                        persistUpdatedAnimal(updated, "Aşı kaydı eklendi.")
                                    },
                                    modifier = Modifier.weight(1.2f)
                                )
                            }
                        }
                    }
                }
            }

            // E. Yeni Belge Ekleme Modalı
            if (isAddDocumentModalOpen) {
                var documentTitle by remember { mutableStateOf("") }
                var documentInfo by remember { mutableStateOf("") }

                Dialog(onDismissRequest = { isAddDocumentModalOpen = false }) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth(0.94f)
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.dp, BorderMedium, RoundedCornerShape(20.dp)),
                        color = ScreenBase
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Yeni Belge Kaydı Ekle", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPure)
                            PassportOutlinedField(
                                value = documentTitle,
                                onValueChange = { documentTitle = it },
                                label = "Belge Adı *",
                                placeholder = "Örn: Aşı Karnesi, Sağlık Raporu"
                            )
                            PassportOutlinedField(
                                value = documentInfo,
                                onValueChange = { documentInfo = it },
                                label = "Açıklama / Belge No / Tarih",
                                placeholder = "Opsiyonel not"
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GhostButton(text = "Vazgeç", onClick = { isAddDocumentModalOpen = false }, modifier = Modifier.weight(1f))
                                PrimaryButton(
                                    text = "Kaydet",
                                    onClick = {
                                        if (documentTitle.isBlank()) {
                                            Toast.makeText(context, "Lütfen belge adını girin.", Toast.LENGTH_SHORT).show()
                                            return@PrimaryButton
                                        }
                                        val infoLine = listOf(FormatTodayShort(), documentInfo.trim())
                                            .filter { part -> part.isNotBlank() }
                                            .joinToString(" • ")
                                        val newEntry = AnimalDocumentEntry(
                                            title = documentTitle.trim(),
                                            info = infoLine,
                                            action = "Paylaş"
                                        )
                                        val updated = currentAnimal.copy(
                                            documents = listOf(newEntry) + currentAnimal.documents,
                                            historyEvents = BuildAnimalHistoryWithEntry(
                                                currentAnimal.historyEvents,
                                                "Belge eklendi: ${newEntry.title}",
                                                "Belge"
                                            )
                                        )
                                        isAddDocumentModalOpen = false
                                        persistUpdatedAnimal(updated, "Belge eklendi.")
                                    },
                                    modifier = Modifier.weight(1.2f)
                                )
                            }
                        }
                    }
                }
            }

            // F. Fotoğraf Ekleme Modalı (Kamera + Galeri)
            if (isAddPhotoModalOpen) {
                Dialog(onDismissRequest = { isAddPhotoModalOpen = false }) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .wrapContentHeight()
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.dp, BorderMedium, RoundedCornerShape(20.dp)),
                        color = ScreenBase
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Fotoğraf Ekle", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPure)
                            Text("Hayvan albümüne eklenecek görsel yöntemini seçin:", fontSize = 11.sp, color = TextSecondary)
                            PrimaryButton(
                                text = "Kamera ile Çek",
                                onClick = {
                                    val hasCamPerm = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasCamPerm) {
                                        ExternalActivityTracker.isExpectingExternalResult = true
                                        runCatching { cameraLauncher.launch(null) }.onFailure {
                                            ExternalActivityTracker.isExpectingExternalResult = false
                                            Toast.makeText(context, "Kamera başlatılamadı.", Toast.LENGTH_SHORT).show()
                                        }
                                    } else {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            GhostButton(
                                text = "Galeriden Seç",
                                onClick = {
                                    ExternalActivityTracker.isExpectingExternalResult = true
                                    runCatching { galleryLauncher.launch("image/*") }.onFailure {
                                        ExternalActivityTracker.isExpectingExternalResult = false
                                        Toast.makeText(context, "Galeri açılamadı.", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            GhostButton(text = "Vazgeç", onClick = { isAddPhotoModalOpen = false }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            // G. Silme Onayı
            if (isDeleteConfirmOpen) {
                Dialog(onDismissRequest = { isDeleteConfirmOpen = false }) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth(0.90f)
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.dp, Color(0x44EF4444), RoundedCornerShape(20.dp)),
                        color = ScreenBase
                    ) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Kaydı Arşivle / Sil", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEF4444))
                            Text(
                                "${currentAnimal.animalId} numaralı hayvan kaydını silmek istediğinizden emin misiniz?",
                                fontSize = 12.sp,
                                color = TextSecondary
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GhostButton(text = "Vazgeç", onClick = { isDeleteConfirmOpen = false }, modifier = Modifier.weight(1f))
                                PrimaryButton(
                                    text = "Sil",
                                    onClick = {
                                        isDeleteConfirmOpen = false
                                        onDeleteAnimal(currentAnimal.animalId)
                                        onDismiss()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // H. Sahiplendirme Başvuru Modalı
            if (isAdoptionModalOpen) {
                var adopterName by remember { mutableStateOf("") }
                var adopterPhone by remember { mutableStateOf("") }
                var adopterAddress by remember { mutableStateOf("") }
                Dialog(onDismissRequest = { isAdoptionModalOpen = false }) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.dp, BorderMedium, RoundedCornerShape(20.dp)),
                        color = ScreenBase
                    ) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Sahiplendirme Bilgisi Kaydet", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPure)
                            PassportOutlinedField(value = adopterName, onValueChange = { adopterName = it }, label = "Sahiplenen Ad Soyad *")
                            PassportOutlinedField(
                                value = adopterPhone,
                                onValueChange = { adopterPhone = it },
                                label = "İletişim Telefonu *",
                                keyboardType = KeyboardType.Phone
                            )
                            PassportOutlinedField(value = adopterAddress, onValueChange = { adopterAddress = it }, label = "Adres / Yaşam Alanı")
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GhostButton(text = "Vazgeç", onClick = { isAdoptionModalOpen = false }, modifier = Modifier.weight(1f))
                                PrimaryButton(
                                    text = "Kaydet",
                                    onClick = {
                                        if (adopterName.isBlank() || adopterPhone.isBlank()) {
                                            Toast.makeText(context, "Lütfen ad ve telefon girin.", Toast.LENGTH_SHORT).show()
                                            return@PrimaryButton
                                        }
                                        val updated = currentAnimal.copy(
                                            ownershipType = "owned",
                                            contactName = adopterName.trim(),
                                            contactPhone = adopterPhone.trim(),
                                            barnName = adopterAddress.trim().ifBlank { currentAnimal.barnName },
                                            historyEvents = BuildAnimalHistoryWithEntry(
                                                currentAnimal.historyEvents,
                                                "Sahiplendirildi: ${adopterName.trim()} (${adopterPhone.trim()})",
                                                "Sahiplenme"
                                            )
                                        )
                                        isAdoptionModalOpen = false
                                        persistUpdatedAnimal(updated, "Sahiplendirme bilgisi kaydedildi.")
                                    },
                                    modifier = Modifier.weight(1.2f)
                                )
                            }
                        }
                    }
                }
            }

            // I. Tam Ekran Gerçek Fotoğraf Görüntüleyici (Yerel + Uzak URL)
            selectedFullscreenPhotoPath?.let { pathValue ->
                val isRemotePhoto = IsRemoteAnimalImagePath(pathValue)
                val fullLocalBitmap = if (!isRemotePhoto) {
                    RememberScaledImageBitmap(filePath = pathValue, maxDimensionPx = 1280)
                } else {
                    null
                }
                val fullRemoteBitmap = if (isRemotePhoto) {
                    RememberRemoteImageBitmap(imageUrl = pathValue, maxDimensionPx = 1280)
                } else {
                    null
                }
                val fullBitmap = fullLocalBitmap ?: fullRemoteBitmap
                Dialog(
                    onDismissRequest = { selectedFullscreenPhotoPath = null },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xE6000000))
                            .clickable { selectedFullscreenPhotoPath = null }
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (fullBitmap != null) {
                            Image(
                                bitmap = fullBitmap,
                                contentDescription = "Tam Ekran Fotoğraf",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Fit
                            )
                        }
                        IconButton(
                            onClick = { selectedFullscreenPhotoPath = null },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .clip(CircleShape)
                                .background(Color(0x99000000))
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Kapat", tint = TextPure)
                        }
                    }
                }
            }

            // J. Tümünü Gör Liste Modalı
            detailListModalTitle?.let { title ->
                Dialog(onDismissRequest = { detailListModalTitle = null }) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth(0.94f)
                            .fillMaxHeight(0.70f)
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.dp, BorderMedium, RoundedCornerShape(20.dp)),
                        color = ScreenBase
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPure)
                                IconButton(onClick = { detailListModalTitle = null }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = "Kapat", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(detailListModalItems) { (colTitle, colSub, colBadge) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(SurfaceElevated)
                                            .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(colTitle, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextPure)
                                            if (colSub.isNotBlank()) Text(colSub, fontSize = 10.sp, color = TextTertiary)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0x2200E676))
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(colBadge, fontSize = 10.sp, color = MabisGreenPrimary, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PassportGeneralTabContent(
    animal: AnimalRecord,
    isStray: Boolean,
    isOwned: Boolean,
    isReadOnly: Boolean,
    onEditClick: () -> Unit,
    onCallContact: () -> Unit,
    onToggleOwnership: (Boolean) -> Unit,
    onAdoptClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Kart 1: Genel Bilgiler
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2224)),
            border = BorderStroke(1.dp, BorderSubtle)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Genel Bilgiler", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = TextPure)
                    if (!isReadOnly) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onEditClick() }) {
                            Icon(Icons.Default.Edit, contentDescription = null, tint = MabisCyanSecondary, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Düzenle", fontSize = 11.sp, color = MabisCyanSecondary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                val rowsList = buildList {
                    add("Hayvan Adı" to animal.name.ifBlank { NOT_SPECIFIED_LABEL })
                    add("Biyometrik ID" to animal.animalId)
                    add("Çip / Küpe No" to animal.microchipOrTag.ifBlank { NOT_SPECIFIED_LABEL })
                    add("Tür" to ResolveSpeciesDisplayName(animal.species))
                    add("Irk" to animal.breed.ifBlank { NOT_SPECIFIED_LABEL })
                    add("Cinsiyet" to animal.gender.ifBlank { NOT_SPECIFIED_LABEL })
                    add("Doğum Tarihi" to animal.birthDate.ifBlank { NOT_SPECIFIED_LABEL })
                    add("Yaş" to animal.age.ifBlank { NOT_SPECIFIED_LABEL })
                    add("Kilo / Ağırlık" to animal.weight.ifBlank { NOT_SPECIFIED_LABEL })
                    add("Tüy / Post Rengi" to animal.coatColor.ifBlank { NOT_SPECIFIED_LABEL })
                    if (isStray) {
                        add("Sahiplik Durumu" to if (isOwned) "Sahipli Hayvan" else "Sokak Hayvanı")
                        add("Kısırlaştırma" to ResolveNeuteredLabel(animal))
                    }
                    add("Bulunduğu Yer / Ahır" to animal.barnName.ifBlank { NOT_SPECIFIED_LABEL })
                    add("Son Görüldüğü Yer" to animal.lastSeenLocation.ifBlank { NOT_SPECIFIED_LABEL })
                    add("Kayıt Tarihi" to animal.registrationDate.ifBlank { NOT_SPECIFIED_LABEL })
                    add("Ek Notlar" to animal.notes.ifBlank { NOT_SPECIFIED_LABEL })
                }

                rowsList.forEach { (fieldLabel, fieldValue) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(fieldLabel, fontSize = 11.sp, color = TextTertiary, modifier = Modifier.weight(0.45f))
                        Text(
                            text = fieldValue,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (fieldValue == NOT_SPECIFIED_LABEL) TextTertiary else TextPure,
                            modifier = Modifier.weight(0.55f)
                        )
                    }
                }
            }
        }

        // Kart 2: Gerçek İletişim Bilgileri (Hem Büyükbaş hem Sokak)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2224)),
            border = BorderStroke(1.dp, MabisGreenPrimary.copy(alpha = 0.25f))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("İletişim Bilgileri", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = TextPure)
                    if (!isReadOnly) {
                        Text(
                            text = "Düzenle",
                            fontSize = 11.sp,
                            color = MabisCyanSecondary,
                            modifier = Modifier.clickable { onEditClick() }
                        )
                    }
                }

                PassportInfoLine("Sahip / Sorumlu", animal.contactName.ifBlank { NOT_SPECIFIED_LABEL })
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Telefon", fontSize = 11.sp, color = TextTertiary)
                    if (animal.contactPhone.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { onCallContact() }
                        ) {
                            Icon(Icons.Default.Phone, contentDescription = null, tint = MabisGreenPrimary, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(animal.contactPhone, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = MabisGreenPrimary)
                        }
                    } else {
                        Text(NOT_SPECIFIED_LABEL, fontSize = 11.5.sp, color = TextTertiary)
                    }
                }
                PassportInfoLine("E-posta", animal.contactEmail.ifBlank { NOT_SPECIFIED_LABEL })
                PassportInfoLine("Sorumlu Veteriner / Kurum", animal.assignedVet.ifBlank { NOT_SPECIFIED_LABEL })
            }
        }

        // Kart 3: Sahiplik Durumu (Sokak modu)
        if (isStray && !isReadOnly) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2224)),
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isOwned) "Sahiplik Durumu" else "Sahiplendirme Durumu",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GhostButton(
                            text = if (isOwned) "Sokak Hayvanı Yap" else "Sahipli Yap",
                            onClick = { onToggleOwnership(!isOwned) },
                            modifier = Modifier.weight(1f)
                        )
                        if (!isOwned) {
                            PrimaryButton(
                                text = "Sahiplendir",
                                onClick = onAdoptClick,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PassportInfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 11.sp, color = TextTertiary)
        Text(
            text = value,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = if (value == NOT_SPECIFIED_LABEL) TextTertiary else TextPure
        )
    }
}

@Composable
private fun PassportHealthTabContent(
    animal: AnimalRecord,
    statusLabel: String,
    statusColor: Color,
    isReadOnly: Boolean,
    onAddTreatmentClick: () -> Unit,
    onDeleteTreatmentClick: (AnimalTreatmentEntry) -> Unit,
    onViewAllClick: (String, List<Triple<String, String, String>>) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2224)),
            border = BorderStroke(1.dp, BorderSubtle)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sağlık Durumu", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = TextPure)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(statusColor.copy(alpha = 0.14f))
                        .border(1.dp, statusColor.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Column {
                        Text(statusLabel, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = statusColor)
                        Text("Kayıtlı Ağırlık: ${animal.weight.ifBlank { NOT_SPECIFIED_LABEL }}", fontSize = 11.sp, color = TextSecondary)
                        Text("Son Kayıt / Kontrol: ${animal.registrationDate.ifBlank { NOT_SPECIFIED_LABEL }}", fontSize = 10.5.sp, color = TextTertiary)
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2224)),
            border = BorderStroke(1.dp, BorderSubtle)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeaderRow(
                    title = "Son Hastalıklar / Tedaviler",
                    showAdd = !isReadOnly,
                    addLabel = "Yeni Ekle",
                    onAddClick = onAddTreatmentClick,
                    showViewAll = animal.treatments.isNotEmpty(),
                    onViewAllClick = {
                        onViewAllClick(
                            "Tedavi ve Hastalık Geçmişi",
                            animal.treatments.map { Triple(it.title, "${it.date} • ${it.note}", it.status) }
                        )
                    }
                )
                if (animal.treatments.isEmpty()) {
                    Text(
                        text = "Kayıtlı hastalık veya tedavi bulunmuyor.",
                        fontSize = 11.5.sp,
                        color = TextTertiary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    animal.treatments.forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextPure)
                                Text("${entry.date} • ${entry.status}", fontSize = 10.sp, color = TextTertiary)
                                if (entry.note.isNotBlank()) Text(entry.note, fontSize = 10.sp, color = TextSecondary)
                            }
                            if (!isReadOnly) {
                                IconButton(onClick = { onDeleteTreatmentClick(entry) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Sil", tint = Color(0xFFEF4444), modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PassportVaccinesTabContent(
    vaccines: List<AnimalVaccineEntry>,
    isReadOnly: Boolean,
    onAddVaccineClick: () -> Unit,
    onDeleteVaccineClick: (AnimalVaccineEntry) -> Unit,
    onViewAllClick: (String, List<Triple<String, String, String>>) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2224)),
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeaderRow(
                title = "Aşı Kayıtları",
                showAdd = !isReadOnly,
                addLabel = "Aşı Ekle",
                onAddClick = onAddVaccineClick,
                showViewAll = vaccines.isNotEmpty(),
                onViewAllClick = {
                    onViewAllClick(
                        "Tüm Aşı Kayıtları",
                        vaccines.map { Triple(it.name, "${it.date} • ${it.vet.ifBlank { NOT_SPECIFIED_LABEL }}", it.doseOrStatus) }
                    )
                }
            )
            if (vaccines.isEmpty()) {
                Text("Kayıtlı aşı bulunmuyor.", fontSize = 11.5.sp, color = TextTertiary, modifier = Modifier.padding(vertical = 8.dp))
            } else {
                vaccines.forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextPure)
                            Text("${entry.date} • ${entry.vet.ifBlank { NOT_SPECIFIED_LABEL }} • ${entry.doseOrStatus}", fontSize = 10.sp, color = TextTertiary)
                        }
                        if (!isReadOnly) {
                            IconButton(onClick = { onDeleteVaccineClick(entry) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Sil", tint = Color(0xFFEF4444), modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PassportHistoryTabContent(
    historyEvents: List<AnimalHistoryEntry>,
    onViewAllClick: (String, List<Triple<String, String, String>>) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2224)),
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeaderRow(
                title = "Geçmiş Durumlar & Kronoloji",
                showAdd = false,
                addLabel = "",
                onAddClick = {},
                showViewAll = historyEvents.isNotEmpty(),
                onViewAllClick = {
                    onViewAllClick(
                        "Kronolojik Geçmiş",
                        historyEvents.map { Triple(it.description, it.date, it.category) }
                    )
                }
            )
            if (historyEvents.isEmpty()) {
                Text("Henüz geçmiş olay kaydı bulunmuyor.", fontSize = 11.5.sp, color = TextTertiary, modifier = Modifier.padding(vertical = 8.dp))
            } else {
                historyEvents.forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.date, fontSize = 9.5.sp, color = TextTertiary)
                            Text(entry.description, fontSize = 11.5.sp, color = TextPure)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0x2200E676))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(entry.category, fontSize = 9.5.sp, color = MabisGreenPrimary, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PassportDocumentsTabContent(
    documents: List<AnimalDocumentEntry>,
    isReadOnly: Boolean,
    onAddDocumentClick: () -> Unit,
    onDeleteDocumentClick: (AnimalDocumentEntry) -> Unit,
    onShareDocument: (AnimalDocumentEntry) -> Unit,
    onViewAllClick: (String, List<Triple<String, String, String>>) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2224)),
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeaderRow(
                title = "Belgeler",
                showAdd = !isReadOnly,
                addLabel = "Belge Ekle",
                onAddClick = onAddDocumentClick,
                showViewAll = documents.isNotEmpty(),
                onViewAllClick = {
                    onViewAllClick(
                        "Kayıtlı Belgeler",
                        documents.map { Triple(it.title, it.info, it.action) }
                    )
                }
            )
            if (documents.isEmpty()) {
                Text("Kayıtlı belge bulunmuyor.", fontSize = 11.5.sp, color = TextTertiary, modifier = Modifier.padding(vertical = 8.dp))
            } else {
                documents.forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextPure)
                            Text(entry.info, fontSize = 10.sp, color = TextTertiary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0x2200E5FF))
                                    .clickable { onShareDocument(entry) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(entry.action, fontSize = 9.5.sp, color = MabisCyanSecondary, fontWeight = FontWeight.Bold)
                            }
                            if (!isReadOnly) {
                                IconButton(onClick = { onDeleteDocumentClick(entry) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Sil", tint = Color(0xFFEF4444), modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PassportPhotosTabContent(
    photoPaths: List<String>,
    isReadOnly: Boolean,
    onPhotoClick: (String) -> Unit,
    onAddPhotoClick: () -> Unit,
    onDeletePhotoClick: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2224)),
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeaderRow(
                title = "Fotoğraflar (${photoPaths.size})",
                showAdd = !isReadOnly,
                addLabel = "Fotoğraf Ekle",
                onAddClick = onAddPhotoClick,
                showViewAll = false,
                onViewAllClick = {}
            )
            if (photoPaths.isEmpty()) {
                Text(
                    text = "Henüz fotoğraf eklenmemiş. 'Fotoğraf Ekle' butonuyla gerçek fotoğraf yükleyebilirsiniz.",
                    fontSize = 11.5.sp,
                    color = TextTertiary,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                val chunkedRows = photoPaths.chunked(3)
                chunkedRows.forEach { rowPaths ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowPaths.forEach { pathItem ->
                            val isRemoteThumb = IsRemoteAnimalImagePath(pathItem)
                            val localThumbBitmap = if (!isRemoteThumb) {
                                RememberScaledImageBitmap(filePath = pathItem, maxDimensionPx = 420)
                            } else {
                                null
                            }
                            val remoteThumbBitmap = if (isRemoteThumb) {
                                RememberRemoteImageBitmap(imageUrl = pathItem, maxDimensionPx = 420)
                            } else {
                                null
                            }
                            val thumbBitmap = localThumbBitmap ?: remoteThumbBitmap
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(86.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF071B1E))
                                    .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                                    .clickable { onPhotoClick(pathItem) }
                            ) {
                                if (thumbBitmap != null) {
                                    Image(
                                        bitmap = thumbBitmap,
                                        contentDescription = "Hayvan Fotoğrafı",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                if (!isReadOnly) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xDDEF4444))
                                            .clickable { onDeletePhotoClick(pathItem) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Kaldır", tint = Color.White, modifier = Modifier.size(12.dp))
                                    }
                                }
                            }
                        }
                        repeat(3 - rowPaths.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    showAdd: Boolean,
    addLabel: String,
    onAddClick: () -> Unit,
    showViewAll: Boolean,
    onViewAllClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = TextPure, modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (showAdd) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x2200E676))
                        .clickable { onAddClick() }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = MabisGreenPrimary, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(addLabel, fontSize = 10.sp, color = MabisGreenPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (showViewAll) {
                Text(
                    text = "Tümü >",
                    fontSize = 11.sp,
                    color = MabisCyanSecondary,
                    modifier = Modifier.clickable { onViewAllClick() }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComprehensiveAnimalEditDialog(
    animal: AnimalRecord,
    isStray: Boolean,
    onDismiss: () -> Unit,
    onSave: (AnimalRecord) -> Unit
) {
    var editName by remember { mutableStateOf(animal.name) }
    var editSpecies by remember { mutableStateOf(animal.species) }
    var editBreed by remember { mutableStateOf(animal.breed) }
    var editMicrochip by remember { mutableStateOf(animal.microchipOrTag) }
    var editGender by remember { mutableStateOf(animal.gender) }
    var editBirthDate by remember { mutableStateOf(animal.birthDate) }
    var editAge by remember { mutableStateOf(animal.age) }
    var editWeight by remember { mutableStateOf(animal.weight) }
    var editCoatColor by remember { mutableStateOf(animal.coatColor) }
    var editNeutered by remember { mutableStateOf(animal.neuteredStatus) }
    var editStatus by remember { mutableStateOf(animal.healthStatus) }
    var editOwnership by remember { mutableStateOf(if (ResolveOwnershipBool(animal)) "owned" else "stray") }
    var editBarn by remember { mutableStateOf(animal.barnName) }
    var editLastSeen by remember { mutableStateOf(animal.lastSeenLocation) }
    var editDate by remember { mutableStateOf(animal.registrationDate) }
    var editContactName by remember { mutableStateOf(animal.contactName) }
    var editContactPhone by remember { mutableStateOf(animal.contactPhone) }
    var editContactEmail by remember { mutableStateOf(animal.contactEmail) }
    var editAssignedVet by remember { mutableStateOf(animal.assignedVet) }
    var editNotes by remember { mutableStateOf(animal.notes) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f)
                .clip(RoundedCornerShape(20.dp))
                .border(1.dp, BorderMedium, RoundedCornerShape(20.dp)),
            color = ScreenBase
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Hayvan Bilgilerini Düzenle", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPure)
                        Text("Kimlik: ${animal.animalId}", fontSize = 11.sp, color = MabisCyanSecondary)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat", tint = TextSecondary)
                    }
                }
                HorizontalDivider(color = BorderSubtle)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Temel Kimlik
                    EditSectionHeader("1. Temel Kimlik")
                    PassportOutlinedField(editName, { editName = it }, "Hayvan Adı")
                    if (isStray) {
                        Text("Tür", fontSize = 11.sp, color = TextSecondary)
                        SelectionChipsRow(
                            options = listOf(AnimalRecord.SPECIES_CAT to "Kedi", AnimalRecord.SPECIES_DOG to "Köpek"),
                            selectedValue = editSpecies,
                            onSelected = { editSpecies = it }
                        )
                    }
                    PassportOutlinedField(editBreed, { editBreed = it }, "Irkı", placeholder = if (isStray) "Örn: Tekir, Golden, Melez" else "Örn: Holstein, Simental")
                    PassportOutlinedField(editMicrochip, { editMicrochip = it }, "Çip / Küpe / Belediye Künye No")

                    // 2. Fiziksel Özellikler
                    EditSectionHeader("2. Fiziksel Özellikler")
                    Text("Cinsiyet", fontSize = 11.sp, color = TextSecondary)
                    SelectionChipsRow(
                        options = listOf("Erkek" to "Erkek", "Dişi" to "Dişi", "" to "Belirtilmedi"),
                        selectedValue = editGender,
                        onSelected = { editGender = it }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PassportOutlinedField(editBirthDate, { editBirthDate = it }, "Doğum Tarihi", placeholder = "GG.AA.YYYY", modifier = Modifier.weight(1f))
                        PassportOutlinedField(editAge, { editAge = it }, "Yaş", placeholder = "Örn: 2 yaş", modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PassportOutlinedField(editWeight, { editWeight = it }, "Kilo / Ağırlık", placeholder = "Örn: 4.5 kg", modifier = Modifier.weight(1f))
                        PassportOutlinedField(editCoatColor, { editCoatColor = it }, "Tüy / Post Rengi", placeholder = "Örn: Sarman", modifier = Modifier.weight(1f))
                    }
                    if (isStray) {
                        Text("Kısırlaştırma Durumu", fontSize = 11.sp, color = TextSecondary)
                        SelectionChipsRow(
                            options = listOf("yes" to "Yapıldı", "no" to "Yapılmadı", "" to "Belirtilmedi"),
                            selectedValue = editNeutered,
                            onSelected = { editNeutered = it }
                        )
                    }

                    // 3. Sağlık & Konum
                    EditSectionHeader("3. Sağlık & Konum")
                    Text("Sağlık Durumu", fontSize = 11.sp, color = TextSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            AnimalRecord.HEALTHY to "Sağlıklı",
                            AnimalRecord.SICK to "Tedavide",
                            AnimalRecord.QUARANTINE to (if (isStray) "Yaralı" else "Karantina"),
                            AnimalRecord.LOST to "Kayıp"
                        ).forEach { (statusKey, statusText) ->
                            val isSelected = editStatus == statusKey
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) MabisGreenPrimary else SurfaceElevated)
                                    .border(1.dp, if (isSelected) MabisGreenPrimary else BorderSubtle, RoundedCornerShape(10.dp))
                                    .clickable { editStatus = statusKey }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = statusText,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Color(0xFF031410) else TextSecondary
                                )
                            }
                        }
                    }
                    if (isStray) {
                        Text("Sahiplik Durumu", fontSize = 11.sp, color = TextSecondary)
                        SelectionChipsRow(
                            options = listOf("stray" to "Sokak Hayvanı", "owned" to "Sahipli Hayvan"),
                            selectedValue = editOwnership,
                            onSelected = { editOwnership = it }
                        )
                    }
                    PassportOutlinedField(editBarn, { editBarn = it }, if (isStray) "Bulunduğu Yer / Barınak / Mahalle" else "Ahır / İşletme / Konum")
                    PassportOutlinedField(editLastSeen, { editLastSeen = it }, "Son Görüldüğü Yer")
                    PassportOutlinedField(editDate, { editDate = it }, "Kayıt / Tespit Tarihi")

                    // 4. İletişim Bilgileri
                    EditSectionHeader("4. İletişim Bilgileri")
                    PassportOutlinedField(editContactName, { editContactName = it }, "Sahip / Sorumlu Ad Soyad")
                    PassportOutlinedField(
                        editContactPhone,
                        { editContactPhone = it },
                        "Telefon Numarası (Ara Butonunda Kullanılır)",
                        placeholder = "05XX XXX XX XX",
                        keyboardType = KeyboardType.Phone
                    )
                    PassportOutlinedField(
                        editContactEmail,
                        { editContactEmail = it },
                        "E-posta Adresi",
                        keyboardType = KeyboardType.Email
                    )
                    PassportOutlinedField(editAssignedVet, { editAssignedVet = it }, "Sorumlu Veteriner / Kurum")

                    // 5. Ek Notlar
                    EditSectionHeader("5. Ek Notlar")
                    PassportOutlinedField(editNotes, { editNotes = it }, "Gözlem ve Bakım Notları", maxLines = 4)
                    Spacer(modifier = Modifier.height(6.dp))
                }

                HorizontalDivider(color = BorderSubtle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GhostButton(text = "Vazgeç", onClick = onDismiss, modifier = Modifier.weight(1f))
                    PrimaryButton(
                        text = "Değişiklikleri Kaydet",
                        onClick = {
                            onSave(
                                animal.copy(
                                    name = editName.trim(),
                                    species = editSpecies,
                                    breed = editBreed.trim(),
                                    microchipOrTag = editMicrochip.trim(),
                                    gender = editGender.trim(),
                                    birthDate = editBirthDate.trim(),
                                    age = editAge.trim(),
                                    weight = editWeight.trim(),
                                    coatColor = editCoatColor.trim(),
                                    neuteredStatus = editNeutered.trim(),
                                    healthStatus = editStatus,
                                    ownershipType = if (isStray) editOwnership else animal.ownershipType,
                                    barnName = editBarn.trim(),
                                    lastSeenLocation = editLastSeen.trim(),
                                    registrationDate = editDate.trim(),
                                    contactName = editContactName.trim(),
                                    contactPhone = editContactPhone.trim(),
                                    contactEmail = editContactEmail.trim(),
                                    assignedVet = editAssignedVet.trim(),
                                    notes = editNotes.trim()
                                )
                            )
                        },
                        modifier = Modifier.weight(1.3f)
                    )
                }
            }
        }
    }
}

@Composable
private fun EditSectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Bold,
        color = MabisGreenPrimary,
        modifier = Modifier.padding(top = 6.dp)
    )
}

@Composable
private fun PassportOutlinedField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    maxLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 11.sp) },
        placeholder = if (placeholder.isNotBlank()) ({ Text(placeholder, fontSize = 11.sp, color = TextTertiary) }) else null,
        maxLines = maxLines,
        singleLine = maxLines == 1,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = SurfaceElevated,
            unfocusedContainerColor = SurfaceElevated,
            focusedBorderColor = MabisGreenPrimary,
            unfocusedBorderColor = BorderSubtle,
            focusedTextColor = TextPure,
            unfocusedTextColor = TextPure
        )
    )
}

@Composable
private fun SelectionChipsRow(
    options: List<Pair<String, String>>,
    selectedValue: String,
    onSelected: (String) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (optionKey, optionLabel) ->
            val isSelected = selectedValue == optionKey
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) MabisGreenPrimary else SurfaceElevated)
                    .border(1.dp, if (isSelected) MabisGreenPrimary else BorderSubtle, RoundedCornerShape(10.dp))
                    .clickable { onSelected(optionKey) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = optionLabel,
                    fontSize = 11.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) Color(0xFF031410) else TextSecondary,
                    maxLines = 1
                )
            }
        }
    }
}
