package com.zooid.app.ui.components.home

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FilterAltOff
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zooid.app.data.api.ApiMapFocusPoint
import com.zooid.app.ui.components.RememberRemoteImageBitmap
import com.zooid.app.ui.components.mabisTactilePress
import com.zooid.app.ui.theme.BorderSubtle
import com.zooid.app.ui.theme.MabisCyanSecondary
import com.zooid.app.ui.theme.MabisGreenPrimary
import com.zooid.app.ui.theme.TextPure
import com.zooid.app.ui.theme.TextSecondary
import com.zooid.app.ui.theme.TextTertiary
import java.io.File
import java.util.Locale

data class ReportTagOption(
    val key: String,
    val label: String,
    val colorArgb: Long,
    val priority: Int
)

val MAP_REPORT_TAG_OPTIONS: List<ReportTagOption> = listOf(
    ReportTagOption(key = "saldirgan", label = "Saldırgan", colorArgb = 0xFFEF4444L, priority = 1),
    ReportTagOption(key = "hasta", label = "Hasta", colorArgb = 0xFFF59E0BL, priority = 2),
    ReportTagOption(key = "kayip", label = "Kayıp", colorArgb = 0xFFA855F7L, priority = 3),
    ReportTagOption(key = "ac", label = "Aç", colorArgb = 0xFFFBBF24L, priority = 4),
    ReportTagOption(key = "basibos", label = "Başıboş", colorArgb = 0xFF00E5FFL, priority = 5)
)

val MAP_CORPORATE_FILTER_OPTIONS: List<Pair<String, String>> = listOf(
    "municipality" to "Belediye",
    "vet_clinic" to "Veteriner Kliniği",
    "shelter" to "Barınak / Bakımevi",
    "barn" to "Çiftlik / Ahır"
)

val MAP_RADIUS_FILTER_OPTIONS: List<Pair<Double?, String>> = listOf(
    1.0 to "1 km",
    3.0 to "3 km",
    5.0 to "5 km",
    10.0 to "10 km",
    25.0 to "25 km",
    null to "Tüm Alan"
)

fun ResolveReportTagOption(rawTagKey: String): ReportTagOption? {
    val cleanKey = rawTagKey.trim().lowercase(Locale.ROOT)
        .replace('ı', 'i')
        .replace('ş', 's')
        .replace('ğ', 'g')
        .replace('ü', 'u')
        .replace('ö', 'o')
        .replace('ç', 'c')
    return MAP_REPORT_TAG_OPTIONS.firstOrNull { option -> option.key == cleanKey }
}

fun ResolvePinColorForPoint(pointType: String, tags: List<String>): Int {
    val normalizedType = pointType.trim().lowercase(Locale.ROOT)
    return when (normalizedType) {
        "municipality" -> 0xFF2563EB.toInt()
        "vet_clinic" -> 0xFF00E5FF.toInt()
        "shelter" -> 0xFF38BDF8.toInt()
        "barn" -> 0xFF00E676.toInt()
        "pasture" -> 0xFFF59E0B.toInt()
        "dropped_pin" -> 0xFFEC4899.toInt()
        "gps_self" -> 0xFF00E5FF.toInt()
        else -> {
            val highestPriorityTag = tags
                .mapNotNull(::ResolveReportTagOption)
                .minByOrNull { option -> option.priority }
            highestPriorityTag?.colorArgb?.toInt() ?: 0xFFEF4444.toInt()
        }
    }
}

fun CountActiveMapFilters(
    selectedCorporateTypes: Set<String>,
    selectedReportTags: Set<String>,
    onlyPrivateForMyInstitution: Boolean,
    selectedRadiusKm: Double?
): Int {
    var count = selectedCorporateTypes.size + selectedReportTags.size
    if (onlyPrivateForMyInstitution) count += 1
    if (selectedRadiusKm != 5.0) count += 1
    return count
}

/**
 * Kurumsal türler, çoklu bildirim etiketleri, özel görünürlük ve yarıçapı birleşik uygular.
 */
fun FilterMapPointsCombined(
    points: List<ApiMapFocusPoint>,
    selectedCorporateTypes: Set<String>,
    selectedReportTags: Set<String>,
    onlyPrivateForMyInstitution: Boolean,
    selectedRadiusKm: Double?
): List<ApiMapFocusPoint> {
    val normalizedCorpTypes = selectedCorporateTypes.map { token -> token.trim().lowercase(Locale.ROOT) }.toSet()
    val normalizedTags = selectedReportTags.mapNotNull { token -> ResolveReportTagOption(token)?.key }.toSet()

    return points.filter { pointItem ->
        val matchesRadius = selectedRadiusKm == null ||
            (pointItem.distanceKm ?: Double.MAX_VALUE) <= selectedRadiusKm
        val matchesVisibility = !onlyPrivateForMyInstitution ||
            pointItem.visibility.equals("private_institution", ignoreCase = true)

        val matchesTypeOrTag = when {
            normalizedCorpTypes.isEmpty() && normalizedTags.isEmpty() -> true
            normalizedCorpTypes.isNotEmpty() && normalizedTags.isEmpty() -> {
                normalizedCorpTypes.contains(pointItem.pointType.trim().lowercase(Locale.ROOT))
            }
            normalizedCorpTypes.isEmpty() && normalizedTags.isNotEmpty() -> {
                pointItem.tags.any { tagItem ->
                    val normalizedPointTag = ResolveReportTagOption(tagItem)?.key
                    normalizedPointTag != null && normalizedPointTag in normalizedTags
                }
            }
            else -> {
                val matchesCorp = normalizedCorpTypes.contains(pointItem.pointType.trim().lowercase(Locale.ROOT))
                val matchesTag = pointItem.tags.any { tagItem ->
                    val normalizedPointTag = ResolveReportTagOption(tagItem)?.key
                    normalizedPointTag != null && normalizedPointTag in normalizedTags
                }
                matchesCorp || matchesTag
            }
        }

        matchesRadius && matchesVisibility && matchesTypeOrTag
    }
}

/**
 * Harita üzerinde aktif filtre rozetlerini renkli etiket hapları halinde gösterir.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportTagBadgesRow(
    tags: List<String>,
    modifier: Modifier = Modifier
) {
    val resolvedTags = remember(tags) { tags.mapNotNull(::ResolveReportTagOption) }
    if (resolvedTags.isEmpty()) return

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        resolvedTags.forEach { tagOption ->
            val accentColor = Color(tagOption.colorArgb)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(accentColor.copy(alpha = 0.18f))
                    .border(0.8.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                    Text(
                        text = tagOption.label,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
            }
        }
    }
}

/**
 * Uzak bildirim fotoğrafı önizleme + tam ekran yakınlaştırma kartı.
 */
@Composable
fun RemoteReportImageThumbnail(
    imageUrl: String?,
    modifier: Modifier = Modifier,
    heightDp: Int = 118
) {
    if (imageUrl.isNullOrBlank()) return
    val imageBitmap = RememberRemoteImageBitmap(imageUrl = imageUrl, maxDimensionPx = 960)
    var isZoomOpen = remember { androidx.compose.runtime.mutableStateOf(false) }

    if (imageBitmap != null) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(heightDp.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                .clickable { isZoomOpen.value = true }
        ) {
            Image(
                bitmap = imageBitmap,
                contentDescription = "Bildirim Fotoğrafı",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xBB031410))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(text = "Büyüt", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = TextPure)
            }
        }
    }

    if (isZoomOpen.value && imageBitmap != null) {
        Dialog(
            onDismissRequest = { isZoomOpen.value = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xE6000000))
                    .clickable { isZoomOpen.value = false }
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "Tam Ekran Bildirim Fotoğrafı",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth()
                )
                IconButton(
                    onClick = { isZoomOpen.value = false },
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
}

/**
 * Bildirim oluşturma penceresi içindeki opsiyonel fotoğraf ekleme ve önizleme bölümü.
 */
@Composable
fun ReportPhotoAttachmentSection(
    selectedPhotoFile: File?,
    isBusy: Boolean = false,
    onPickFromGallery: () -> Unit,
    onTakeCameraPhoto: () -> Unit,
    onRemovePhoto: () -> Unit
) {
    val previewBitmap = remember(selectedPhotoFile?.absolutePath, selectedPhotoFile?.lastModified()) {
        selectedPhotoFile?.takeIf { file -> file.exists() }?.let { file ->
            runCatching {
                val options = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeFile(file.absolutePath, options)?.asImageBitmap()
            }.getOrNull()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF061B20))
            .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = if (isBusy) "Bildirim Fotoğrafı (İşleniyor...)" else "Bildirim Fotoğrafı (Opsiyonel)",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isBusy) MabisCyanSecondary else TextPure
        )

        if (previewBitmap != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, MabisGreenPrimary.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            ) {
                Image(
                    bitmap = previewBitmap,
                    contentDescription = "Seçilen Fotoğraf",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC031410))
                        .clickable(enabled = !isBusy) { onRemovePhoto() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Fotoğrafı Kaldır",
                        tint = TextPure,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MabisCyanSecondary.copy(alpha = if (isBusy) 0.08f else 0.14f))
                        .border(1.dp, MabisCyanSecondary.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .mabisTactilePress(enabled = !isBusy) { onPickFromGallery() }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = MabisCyanSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Galeriden Seç",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MabisCyanSecondary
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MabisGreenPrimary.copy(alpha = if (isBusy) 0.08f else 0.14f))
                        .border(1.dp, MabisGreenPrimary.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .mabisTactilePress(enabled = !isBusy) { onTakeCameraPhoto() }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            tint = MabisGreenPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Fotoğraf Çek",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MabisGreenPrimary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Tek filtre sembolüne tıklandığında açılan modern koyu cam Bottom Sheet.
 * Yarıçap, çoklu bildirim tagları, kurumsal türler ve harita katmanını tek yerde toplar.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MapFilterBottomSheet(
    isOpen: Boolean,
    isCorporateAccount: Boolean,
    isGuestMode: Boolean,
    selectedRadiusKm: Double?,
    selectedCorporateTypes: Set<String>,
    selectedReportTags: Set<String>,
    onlyPrivateForMyInstitution: Boolean,
    selectedLayerStyleLabel: String,
    layerOptions: List<String>,
    resultCount: Int,
    onRadiusSelected: (Double?) -> Unit,
    onToggleCorporateType: (String) -> Unit,
    onToggleReportTag: (String) -> Unit,
    onToggleOnlyPrivate: () -> Unit,
    onLayerSelected: (String) -> Unit,
    onResetAll: () -> Unit,
    onDismiss: () -> Unit
) {
    if (!isOpen) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF071A1E),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MabisCyanSecondary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MabisCyanSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Harita Filtreleri",
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )
                        Text(
                            text = "Yarıçap, etiket, kurumsal tür ve görünüm",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Kapat", tint = TextSecondary)
                }
            }

            // 1. Arama Yarıçapı
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Arama Yarıçapı",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MAP_RADIUS_FILTER_OPTIONS.forEach { (radiusValue, radiusLabel) ->
                        val isSelected = selectedRadiusKm == radiusValue
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) MabisGreenPrimary.copy(alpha = 0.22f) else Color(0xFF0C252B)
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) MabisGreenPrimary else BorderSubtle,
                                    RoundedCornerShape(12.dp)
                                )
                                .mabisTactilePress { onRadiusSelected(radiusValue) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = radiusLabel,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MabisGreenPrimary else TextSecondary
                            )
                        }
                    }
                }
            }

            // 2. Bildirim Tagları (Çoklu Seçim)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Bildirim Etiketleri (Çoklu Seçilebilir)",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MAP_REPORT_TAG_OPTIONS.forEach { tagOption ->
                        val isSelected = tagOption.key in selectedReportTags
                        val accentColor = Color(tagOption.colorArgb)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) accentColor.copy(alpha = 0.22f) else Color(0xFF0C252B)
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) accentColor else BorderSubtle,
                                    RoundedCornerShape(12.dp)
                                )
                                .mabisTactilePress { onToggleReportTag(tagOption.key) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(accentColor)
                                )
                                Text(
                                    text = tagOption.label,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) accentColor else TextPure
                                )
                            }
                        }
                    }
                }
            }

            // 3. Kurumsal Türler
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Kurumsal Türler",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MAP_CORPORATE_FILTER_OPTIONS.forEach { (typeKey, typeLabel) ->
                        val isSelected = typeKey in selectedCorporateTypes
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) MabisCyanSecondary.copy(alpha = 0.22f) else Color(0xFF0C252B)
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) MabisCyanSecondary else BorderSubtle,
                                    RoundedCornerShape(12.dp)
                                )
                                .mabisTactilePress { onToggleCorporateType(typeKey) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = typeLabel,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MabisCyanSecondary else TextSecondary
                            )
                        }
                    }
                    if (isCorporateAccount && !isGuestMode) {
                        val privateAccent = Color(0xFFFF9100)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (onlyPrivateForMyInstitution) privateAccent.copy(alpha = 0.22f) else Color(0xFF0C252B)
                                )
                                .border(
                                    1.dp,
                                    if (onlyPrivateForMyInstitution) privateAccent else BorderSubtle,
                                    RoundedCornerShape(12.dp)
                                )
                                .mabisTactilePress { onToggleOnlyPrivate() }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Kurumuma Özel Bildirimler",
                                fontSize = 11.5.sp,
                                fontWeight = if (onlyPrivateForMyInstitution) FontWeight.Bold else FontWeight.Medium,
                                color = if (onlyPrivateForMyInstitution) privateAccent else TextSecondary
                            )
                        }
                    }
                }
            }

            // 4. Harita Katmanı
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Harita Görünümü",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    layerOptions.forEach { layerLabel ->
                        val isSelected = selectedLayerStyleLabel == layerLabel
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) MabisCyanSecondary.copy(alpha = 0.22f) else Color(0xFF0C252B)
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) MabisCyanSecondary else BorderSubtle,
                                    RoundedCornerShape(12.dp)
                                )
                                .mabisTactilePress { onLayerSelected(layerLabel) }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = layerLabel,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MabisCyanSecondary else TextSecondary
                            )
                        }
                    }
                }
            }

            // Alt Aksiyonlar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onResetAll,
                    modifier = Modifier.weight(0.9f),
                    border = BorderStroke(1.dp, BorderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextSecondary),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.FilterAltOff, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Sıfırla", fontSize = 12.sp)
                }
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1.3f),
                    colors = ButtonDefaults.buttonColors(containerColor = MabisGreenPrimary),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "Uygula ($resultCount Nokta)",
                        color = Color(0xFF031410),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                }
            }
        }
    }
}

/**
 * Kamera Bitmap'ini geçici önbellek JPEG dosyasına kaydeder.
 */
fun SaveBitmapToTempReportFile(cacheDir: File, bitmap: Bitmap): File {
    val targetFile = File(cacheDir, "map_report_cam_${System.currentTimeMillis()}.jpg")
    targetFile.outputStream().use { outStream ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, 88, outStream)
    }
    return targetFile
}
