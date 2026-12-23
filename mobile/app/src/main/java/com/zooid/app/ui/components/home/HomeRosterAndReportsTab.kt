package com.zooid.app.ui.components.home

import android.Manifest
import android.content.pm.PackageManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebSettings
import android.widget.Toast
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.zooid.app.ZooIdApplication
import com.zooid.app.data.preferences.UserPreferencesRepository
import com.zooid.app.data.preferences.userPreferencesDataStore
import com.zooid.app.ui.components.PrimaryButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.zooid.app.data.api.ApiBulkFollowAnimalItem
import com.zooid.app.data.api.ApiFollowedAnimalItem
import com.zooid.app.data.api.ApiInvitationItem
import com.zooid.app.data.api.ApiMapFocusPoint
import com.zooid.app.data.api.ApiMyMapPointItem
import com.zooid.app.data.api.ApiNearbyAnimalItem
import com.zooid.app.data.api.NetworkResult
import com.zooid.app.data.api.ZooIdApiClient
import com.zooid.app.data.location.NominatimGeocodingService
import com.zooid.app.data.location.RawLocationResult
import com.zooid.app.ui.components.InviteUserModal
import com.zooid.app.ui.components.InvitationInboxModal
import com.zooid.app.ui.components.EditProfileModal
import com.zooid.app.ui.components.EditFacilityModal
import com.zooid.app.ui.components.FacilityContactModal
import com.zooid.app.ui.components.SecuritySettingsModal
import com.zooid.app.ui.components.NotificationSettingsModal
import com.zooid.app.ui.components.HelpSupportModal
import com.zooid.app.ui.components.AboutAppModal
import com.zooid.app.ui.components.OperationsSummaryModal
import com.zooid.app.ui.components.NotificationCenterModal
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.zooid.app.data.location.CurrentLocationProvider
import com.zooid.app.data.location.LocationDetectionResult
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zooid.app.R
import com.zooid.app.data.model.AnimalRecord
import com.zooid.app.data.model.GeoLocation
import com.zooid.app.data.model.LocationHierarchy
import com.zooid.app.data.repository.AnimalRepository
import com.zooid.app.ui.components.AnimalPassportDetailModal
import com.zooid.app.ui.components.AnimalThumbnailImage
import com.zooid.app.ui.components.LocationSelectorModal
import com.zooid.app.ui.components.MunicipalReportModal
import com.zooid.app.ui.theme.BorderMedium
import com.zooid.app.ui.theme.BorderSubtle
import com.zooid.app.ui.theme.MabisCardSubtle
import com.zooid.app.ui.theme.MabisCardSurface
import com.zooid.app.ui.theme.MabisCyanSecondary
import com.zooid.app.ui.theme.MabisDarkBackground
import com.zooid.app.ui.theme.MabisGreenPrimary
import com.zooid.app.ui.theme.MabisLimeAccent
import com.zooid.app.ui.theme.TextPrimary
import com.zooid.app.ui.theme.TextPure
import com.zooid.app.ui.theme.TextSecondary
import com.zooid.app.ui.theme.TextTertiary
import java.util.Locale


/**
 * Parmağı sürükleyerek yapılan toplu seçimde başlangıç ve güncel kart indeksleri arasındaki
 * tüm hayvan kimliklerini başlangıç seçim anlık görüntüsüne ekleyerek döner.
 */
fun ComputeDragRangeSelection(
    startIndex: Int,
    currentIndex: Int,
    orderedAnimalIds: List<String>,
    initialSelectionSnapshot: Set<String>
): Set<String> {
    if (orderedAnimalIds.isEmpty()) return initialSelectionSnapshot
    val safeStartIndex = startIndex.coerceIn(0, orderedAnimalIds.lastIndex)
    val safeCurrentIndex = currentIndex.coerceIn(0, orderedAnimalIds.lastIndex)
    val rangeStart = minOf(safeStartIndex, safeCurrentIndex)
    val rangeEnd = maxOf(safeStartIndex, safeCurrentIndex)
    val updatedSelection = initialSelectionSnapshot.toMutableSet()
    for (itemIndex in rangeStart..rangeEnd) {
        updatedSelection.add(orderedAnimalIds[itemIndex])
    }
    return updatedSelection
}


@Composable
fun ReportsTabContent(
    isStray: Boolean,
    isCorporateAccount: Boolean = true,
    userAnimals: List<AnimalRecord> = emptyList(),
    facilityName: String = "",
    currentLocation: GeoLocation = GeoLocation(province = "İstanbul", district = "Kadıköy", neighborhood = "Moda"),
    refreshNonce: Int = 0,
    onOpenReportModal: () -> Unit,
    onStartScan: () -> Unit = {},
    onSelectAnimalRecord: (AnimalRecord) -> Unit = {},
    onFollowChanged: () -> Unit = {}
) {
    if (!isCorporateAccount) {
        IndividualReportsView(
            isStray = isStray,
            userAnimals = userAnimals,
            currentLocation = currentLocation,
            refreshNonce = refreshNonce,
            onStartScan = onStartScan,
            onSelectAnimalRecord = onSelectAnimalRecord,
            onFollowChanged = onFollowChanged
        )
        return
    }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val apiClient = remember { ZooIdApiClient.GetInstance() }
    var corporateRecentMapReports by remember { mutableStateOf<List<ApiMapFocusPoint>>(emptyList()) }

    LaunchedEffect(refreshNonce, currentLocation.latitude, currentLocation.longitude) {
        val activeLat = currentLocation.latitude ?: 38.6923
        val activeLon = currentLocation.longitude ?: 39.1718
        when (
            val mapRes = apiClient.GetMapFocusPoints(
                latitude = activeLat,
                longitude = activeLon,
                radiusKm = 25.0
            )
        ) {
            is NetworkResult.Success -> {
                corporateRecentMapReports = mapRes.data
                    .filter { point -> point.pointType.equals("report", ignoreCase = true) }
                    .take(8)
            }
            else -> {}
        }
    }

    val totalCount = userAnimals.size
    val healthyCount = userAnimals.count { it.healthStatus == AnimalRecord.HEALTHY }
    val treatmentCount = userAnimals.count { it.healthStatus == AnimalRecord.SICK }
    val quarantineCount = userAnimals.count { it.healthStatus == AnimalRecord.QUARANTINE }
    val activeFacilitySubtitle = facilityName.ifBlank {
        if (isStray) "Kurumsal Saha & Barınak İstatistikleri" else "Kurumsal Sürü & Çiftlik İstatistikleri"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isStray) "Kurumsal Saha Raporları" else "Kurumsal Büyükbaş Raporları",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = activeFacilitySubtitle,
                    fontSize = 11.5.sp,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x2200E5FF))
                    .border(1.dp, Color(0x5500E5FF), RoundedCornerShape(12.dp))
                    .clickable {
                        Toast.makeText(context, "Rapor dışa aktarılıyor...", Toast.LENGTH_SHORT).show()
                        coroutineScope.launch {
                            val apiClient = com.zooid.app.data.api.ZooIdApiClient.GetInstance()
                            val regionQuery = activeFacilitySubtitle
                            val result = apiClient.ExportReport(region = regionQuery)
                            when (result) {
                                is com.zooid.app.data.api.NetworkResult.Success -> {
                                    val reportData = result.data
                                    try {
                                        com.zooid.app.ExternalActivityTracker.isExpectingExternalResult = true
                                        val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(android.content.Intent.EXTRA_SUBJECT, reportData.reportTitle)
                                            putExtra(android.content.Intent.EXTRA_TEXT, "${reportData.summaryText}\n\n[Resmi Veri Tablosu]:\n${reportData.csvContent ?: ""}")
                                        }
                                        context.startActivity(android.content.Intent.createChooser(shareIntent, "Raporu Paylaş / İndir"))
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Rapor hazırlandı: ${reportData.reportTitle}", Toast.LENGTH_LONG).show()
                                    }
                                }
                                else -> {
                                    val localSummary = "MABIS Biyometrik Raporu\nKurum: $regionQuery\nToplam Kayıt: $totalCount\nSağlıklı: $healthyCount\nTedavide: $treatmentCount\nKarantina: $quarantineCount"
                                    com.zooid.app.ExternalActivityTracker.isExpectingExternalResult = true
                                    val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(android.content.Intent.EXTRA_SUBJECT, "MABIS Hayvan Sağlık Raporu")
                                        putExtra(android.content.Intent.EXTRA_TEXT, localSummary)
                                    }
                                    context.startActivity(android.content.Intent.createChooser(shareIntent, "Raporu Paylaş / İndir"))
                                }
                            }
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = MabisCyanSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text("Dışa Aktar", fontSize = 11.5.sp, color = MabisCyanSecondary, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 2x2 Ferah Gerçek KPI Izgarası
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ReportMetricGridCard(
                icon = {
                    Icon(
                        painter = painterResource(if (isStray) R.drawable.ic_mabis_paw else R.drawable.ic_ui_cattle),
                        contentDescription = null,
                        tint = MabisGreenPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                accentColor = MabisGreenPrimary,
                title = if (isStray) "Toplam Kayıt" else "Toplam Sürü",
                value = "$totalCount",
                subtitle = if (totalCount == 0) "Kayıt bekleniyor" else "Aktif biyometrik kayıt",
                modifier = Modifier.weight(1f)
            )
            ReportMetricGridCard(
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = Color(0xFF00E676),
                        modifier = Modifier.size(18.dp)
                    )
                },
                accentColor = Color(0xFF00E676),
                title = "Sağlıklı",
                value = "$healthyCount",
                subtitle = "Stabil durumda",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ReportMetricGridCard(
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.LocalHospital,
                        contentDescription = null,
                        tint = Color(0xFF00E5FF),
                        modifier = Modifier.size(18.dp)
                    )
                },
                accentColor = Color(0xFF00E5FF),
                title = "Tedavi / Aşı",
                value = "$treatmentCount",
                subtitle = "Klinik takipte",
                modifier = Modifier.weight(1f)
            )
            ReportMetricGridCard(
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = Color(0xFFF59E0B),
                        modifier = Modifier.size(18.dp)
                    )
                },
                accentColor = Color(0xFFF59E0B),
                title = "Karantina",
                value = "$quarantineCount",
                subtitle = "İzole takip",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Gerçek Verilere Dayalı Biyometrik & Sürü / Popülasyon Analitiği
        CorporateAnalyticsSection(
            isStray = isStray,
            animals = userAnimals
        )

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable { onOpenReportModal() },
            colors = CardDefaults.cardColors(containerColor = MabisGreenPrimary)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddAlert,
                    contentDescription = null,
                    tint = Color(0xFF031410),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isStray) "Yeni Saha / Belediye İhbarı Bildir" else "Yeni Sürü / Veteriner Raporu Bildir",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF031410)
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = if (isStray) "Son İhbar & Saha Bildirimleri" else "Son Sürü & Veteriner Bildirimleri",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = TextPure
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (corporateRecentMapReports.isNotEmpty()) {
            corporateRecentMapReports.forEach { mapReport ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
                    border = BorderStroke(
                        1.dp,
                        if (mapReport.visibility == "private_institution") Color(0x88FF9100) else BorderSubtle
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = mapReport.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPure,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (mapReport.visibility == "private_institution") "Kuruma Özel" else "Topluluk",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (mapReport.visibility == "private_institution") Color(0xFFFF9100) else MabisCyanSecondary
                            )
                        }
                        if (mapReport.tags.isNotEmpty()) {
                            ReportTagBadgesRow(tags = mapReport.tags)
                        }
                        if (!mapReport.imageUrl.isNullOrBlank()) {
                            RemoteReportImageThumbnail(imageUrl = mapReport.imageUrl, heightDp = 112)
                        }
                        Text(
                            text = "${mapReport.neighborhood}, ${mapReport.district} / ${mapReport.province}",
                            fontSize = 10.sp,
                            color = TextTertiary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (userAnimals.isEmpty() && corporateRecentMapReports.isEmpty()) {
            EmptyReportNoticeCard(
                title = "Henüz rapor kaydı bulunmuyor",
                subtitle = "Yeni bir biyometrik kayıt oluşturduğunuzda veya saha/veteriner bildirimi gönderdiğinizde kayıtlar burada listelenir.",
                actionLabel = "İlk Kaydı Başlat",
                onActionClick = onStartScan
            )
        } else {
            userAnimals.take(4).forEach { record ->
                val statusColor = when (record.healthStatus) {
                    AnimalRecord.SICK -> Color(0xFFF59E0B)
                    AnimalRecord.QUARANTINE -> Color(0xFFEF4444)
                    else -> MabisGreenPrimary
                }
                val statusText = when (record.healthStatus) {
                    AnimalRecord.SICK -> "Tedavide"
                    AnimalRecord.QUARANTINE -> "Karantina"
                    else -> "Sağlıklı"
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
                    border = BorderStroke(1.dp, BorderSubtle),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (record.name.isNotBlank()) "${record.name} (${record.animalId})" else record.animalId,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPure
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "$statusText • ${record.registrationDate}",
                                fontSize = 10.5.sp,
                                color = TextTertiary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun ReportMetricGridCard(
    icon: @Composable () -> Unit,
    accentColor: Color,
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    icon()
                }
                Text(
                    text = title,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = TextPure
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 10.sp,
                color = TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptyReportNoticeCard(
    title: String,
    subtitle: String,
    actionLabel: String,
    onActionClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
        border = BorderStroke(1.dp, BorderSubtle),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsNone,
                contentDescription = null,
                tint = MabisCyanSecondary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = TextPure)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                fontSize = 11.5.sp,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 16.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onActionClick,
                border = BorderStroke(1.dp, MabisGreenPrimary.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MabisGreenPrimary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(actionLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * Bireysel Hesaplar İçin 5 Odaklı Rapor Görünümü:
 * 1. Kayıtlı Hayvanlarım
 * 2. Takip Edilen Hayvanlar
 * 3. Yapılan Bildirimler & Kurumsal Cevaplar
 * 4. Bölgedeki Kayıtlı Hayvanlar (5 km)
 * 5. Bölgedeki Herkese Açık Bildirimler (5 km)
 */
@Composable
private fun IndividualReportsView(
    isStray: Boolean,
    userAnimals: List<AnimalRecord>,
    currentLocation: GeoLocation,
    refreshNonce: Int = 0,
    onStartScan: () -> Unit = {},
    onSelectAnimalRecord: (AnimalRecord) -> Unit = {},
    onFollowChanged: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val apiClient = remember { ZooIdApiClient.GetInstance() }
    val locationProvider = remember { CurrentLocationProvider() }

    var selectedSectionIndex by remember { mutableIntStateOf(0) }
    var isRefreshing by remember { mutableStateOf(false) }
    var networkErrorBanner by remember { mutableStateOf<String?>(null) }

    var refLat by remember(currentLocation) { mutableStateOf(currentLocation.latitude ?: 38.6923) }
    var refLon by remember(currentLocation) { mutableStateOf(currentLocation.longitude ?: 39.1718) }

    var followedAnimals by remember { mutableStateOf<List<ApiFollowedAnimalItem>>(emptyList()) }
    var myMapPoints by remember { mutableStateOf<List<ApiMyMapPointItem>>(emptyList()) }
    var nearbyAnimals by remember { mutableStateOf<List<ApiNearbyAnimalItem>>(emptyList()) }
    var nearbyPublicPoints by remember { mutableStateOf<List<ApiMapFocusPoint>>(emptyList()) }
    var selectedNearbyAnimal by remember { mutableStateOf<ApiNearbyAnimalItem?>(null) }

    val loadAllIndividualReportData: () -> Unit = {
        coroutineScope.launch {
            isRefreshing = true
            var activeLat = currentLocation.latitude ?: refLat
            var activeLon = currentLocation.longitude ?: refLon
            if (locationProvider.HasLocationPermission(context)) {
                val rawGps = runCatching { locationProvider.DetectRawCoordinates(context) }.getOrNull()
                if (rawGps is RawLocationResult.Success) {
                    activeLat = rawGps.latitude
                    activeLon = rawGps.longitude
                }
            }
            refLat = activeLat
            refLon = activeLon

            var hadNetworkFailure = false
            val isAuthenticated = ZooIdApiClient.GetAuthToken() != null
            if (isAuthenticated) {
                when (val followedRes = apiClient.GetFollowedAnimals()) {
                    is NetworkResult.Success -> {
                        followedAnimals = followedRes.data.filter { followedItem ->
                            val itemIsCattle = followedItem.species.trim().equals("cattle", ignoreCase = true)
                            if (isStray) !itemIsCattle else itemIsCattle
                        }
                    }
                    else -> hadNetworkFailure = true
                }
                when (val myPointsRes = apiClient.GetMyMapPoints()) {
                    is NetworkResult.Success -> myMapPoints = myPointsRes.data
                    else -> hadNetworkFailure = true
                }
            } else {
                followedAnimals = emptyList()
                myMapPoints = emptyList()
            }

            when (val nearbyAnimalsRes = apiClient.GetNearbyAnimals(activeLat, activeLon, 5.0, null)) {
                is NetworkResult.Success -> nearbyAnimals = nearbyAnimalsRes.data
                else -> hadNetworkFailure = true
            }

            when (
                val publicPointsRes = apiClient.GetMapFocusPoints(
                    latitude = activeLat,
                    longitude = activeLon,
                    radiusKm = 5.0,
                    visibilityFilter = "public"
                )
            ) {
                is NetworkResult.Success -> nearbyPublicPoints = publicPointsRes.data
                else -> hadNetworkFailure = true
            }
            networkErrorBanner = if (hadNetworkFailure) {
                "Sunucu bağlantısı kurulamadı. Güncel bildirimler alınamadı."
            } else {
                null
            }
            isRefreshing = false
        }
    }

    LaunchedEffect(refreshNonce, currentLocation.latitude, currentLocation.longitude, isStray) {
        loadAllIndividualReportData()
    }

    val registeredAnimalIdKeys = remember(userAnimals) {
        userAnimals.map { record -> record.animalId.trim().lowercase(Locale.ROOT) }.toSet()
    }
    val followedAnimalIdKeys = remember(followedAnimals) {
        followedAnimals.map { item -> item.animalId.trim().lowercase(Locale.ROOT) }.toSet()
    }
    val externalFollowedAnimals = remember(userAnimals, followedAnimals) {
        FilterExternalFollowedAnimals(userAnimals = userAnimals, followedAnimals = followedAnimals)
    }
    val alreadyRegisteredFollowedCount = (followedAnimals.size - externalFollowedAnimals.size).coerceAtLeast(0)

    val reportSections = listOf(
        Triple("Kayıtlı Hayvanlar", "${userAnimals.size}", MabisCyanSecondary),
        Triple("Takip Edilen", "${externalFollowedAnimals.size}", MabisGreenPrimary),
        Triple("Yapılan Bildirimler", "${myMapPoints.size}", Color(0xFFFF9100)),
        Triple("Bölge Hayvan (5 km)", "${nearbyAnimals.size}", Color(0xFF38BDF8)),
        Triple("Bölge Bildirimi (5 km)", "${nearbyPublicPoints.size}", Color(0xFFB388FF))
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Bireysel Raporlarım",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = if (isStray) {
                        "Kayıtlarınız, takip edilen can dostlar, bildirim yanıtları ve 5 km çevreniz"
                    } else {
                        "Kayıtlarınız, takip listesi, bildirim yanıtları ve 5 km çevreniz"
                    },
                    fontSize = 11.sp,
                    color = TextSecondary
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0C2024))
                    .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                    .clickable { if (!isRefreshing) loadAllIndividualReportData() }
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Text(
                    text = if (isRefreshing) "Yenileniyor..." else "Yenile",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MabisCyanSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (networkErrorBanner != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x442E1400))
                    .border(1.dp, Color(0xAAFF9100), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = networkErrorBanner ?: "",
                    fontSize = 10.5.sp,
                    color = Color(0xFFFFD180),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Tekrar Dene",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF9100),
                    modifier = Modifier.clickable { if (!isRefreshing) loadAllIndividualReportData() }
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Sadece 5 Odaklı Özet ve Seçim Kartı
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            reportSections.forEachIndexed { sectionIndex, (sectionTitle, countText, accentColor) ->
                val isSelected = selectedSectionIndex == sectionIndex
                Card(
                    modifier = Modifier
                        .width(142.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { selectedSectionIndex = sectionIndex },
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) accentColor.copy(alpha = 0.16f) else Color(0xFF0C2024)
                    ),
                    border = BorderStroke(
                        width = if (isSelected) 1.4.dp else 1.dp,
                        color = if (isSelected) accentColor else BorderSubtle
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = countText,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentColor
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = sectionTitle,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = TextPure,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        IndividualAnalyticsSection(
            isStray = isStray,
            userAnimals = userAnimals,
            followedAnimals = followedAnimals,
            myMapPoints = myMapPoints,
            nearbyAnimals = nearbyAnimals,
            nearbyPublicPoints = nearbyPublicPoints
        )

        Spacer(modifier = Modifier.height(16.dp))

        when (selectedSectionIndex) {
            0 -> {
                // 1. Kayıtlı Hayvanlar
                Text(
                    text = "Kayıtlı Hayvanlarım (${userAnimals.size})",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (userAnimals.isEmpty()) {
                    EmptyReportNoticeCard(
                        title = "Henüz kayıtlı hayvanınız yok",
                        subtitle = "Kameradan ilk biyometrik kaydı yaptığınızda burada listelenir.",
                        actionLabel = "Yeni Kayıt Başlat",
                        onActionClick = onStartScan
                    )
                } else {
                    userAnimals.forEach { record ->
                        val statusColor = when (record.healthStatus) {
                            AnimalRecord.SICK -> Color(0xFFF59E0B)
                            AnimalRecord.QUARANTINE -> Color(0xFFEF4444)
                            else -> MabisGreenPrimary
                        }
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectAnimalRecord(record) },
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
                            border = BorderStroke(1.dp, BorderSubtle),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AnimalThumbnailImage(
                                    species = record.species,
                                    localImagePath = record.localImagePath,
                                    photoPaths = record.photoPaths,
                                    contentDescription = record.animalId,
                                    sizeDp = 46.dp,
                                    cornerRadiusDp = 10.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = if (record.name.isNotBlank()) "${record.name} (${record.animalId})" else record.animalId,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TextPure,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (record.animalId.trim().lowercase(Locale.ROOT) in followedAnimalIdKeys) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(MabisGreenPrimary.copy(alpha = 0.16f))
                                                    .border(0.8.dp, MabisGreenPrimary.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 5.dp, vertical = 1.5.dp)
                                            ) {
                                                Text(
                                                    text = "Takipte",
                                                    fontSize = 8.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MabisGreenPrimary
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${record.breed.ifBlank { "Irk belirtilmedi" }} • ${record.registrationDate}",
                                        fontSize = 10.5.sp,
                                        color = TextTertiary
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(statusColor)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "Detay",
                                        tint = MabisCyanSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                // 2. Takip Edilen Hayvanlar
                Text(
                    text = if (alreadyRegisteredFollowedCount > 0) {
                        "Takip Edilen Hayvanlar (${externalFollowedAnimals.size} harici • $alreadyRegisteredFollowedCount kayıtlarınızda)"
                    } else {
                        "Takip Edilen Hayvanlar (${externalFollowedAnimals.size})"
                    },
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Kayıtlı hayvanlarınızı takip ettiğinizde sayı +1 artmaz; yalnızca durum değişim bildirimleri aktif olur.",
                    fontSize = 10.5.sp,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (followedAnimals.isEmpty()) {
                    EmptyReportNoticeCard(
                        title = "Takip edilen hayvan bulunmuyor",
                        subtitle = "Tarama sonrası pasaport kartından veya 'Kayıtlar' sekmesinde toplu takip ile hayvanları takip edebilirsiniz.",
                        actionLabel = "5 km Bölgedeki Hayvanları Gör",
                        onActionClick = { selectedSectionIndex = 3 }
                    )
                } else {
                    followedAnimals.forEach { followedItem ->
                        val isAlsoRegistered = followedItem.animalId.trim().lowercase(Locale.ROOT) in registeredAnimalIdKeys
                        val statusColor = when (followedItem.healthStatus.lowercase()) {
                            "sick" -> Color(0xFFF59E0B)
                            "quarantine" -> Color(0xFFEF4444)
                            else -> MabisGreenPrimary
                        }
                        val statusLabel = when (followedItem.healthStatus.lowercase()) {
                            "sick" -> "Tedavide"
                            "quarantine" -> "Karantina"
                            else -> "Sağlıklı"
                        }
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
                            border = BorderStroke(
                                1.dp,
                                if (followedItem.hasRecentChange) Color(0xFFFF9100) else BorderSubtle
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (followedItem.animalName.isNotBlank()) {
                                                "${followedItem.animalName} (${followedItem.animalId})"
                                            } else {
                                                followedItem.animalId
                                            },
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPure
                                        )
                                        Text(
                                            text = "Durum: $statusLabel • ${followedItem.district.ifBlank { "Kayıtlı" }}",
                                            fontSize = 10.5.sp,
                                            color = statusColor,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (isAlsoRegistered) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "Kayıtlarınızda • Bildirim Aktif (sayıya eklenmez)",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MabisCyanSecondary
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .border(1.dp, Color(0x88EF4444), RoundedCornerShape(8.dp))
                                            .clickable {
                                                coroutineScope.launch {
                                                    when (val unfollowRes = apiClient.UnfollowAnimal(followedItem.animalId)) {
                                                        is NetworkResult.Success -> {
                                                            followedAnimals = followedAnimals.filterNot { item ->
                                                                item.animalId == followedItem.animalId
                                                            }
                                                            onFollowChanged()
                                                            Toast.makeText(context, unfollowRes.data.message, Toast.LENGTH_SHORT).show()
                                                        }
                                                        else -> {
                                                            Toast.makeText(context, "Takip güncellenemedi.", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 8.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = "Takipten Çık",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFEF4444)
                                        )
                                    }
                                }
                                if (followedItem.notes.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = followedItem.notes,
                                        fontSize = 10.5.sp,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                // 3. Yapılan Bildirimler & Kurumsal Cevaplar
                Text(
                    text = "Haritada Yaptığım Bildirimler (${myMapPoints.size})",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (myMapPoints.isEmpty()) {
                    EmptyReportNoticeCard(
                        title = "Henüz harita bildiriminiz bulunmuyor",
                        subtitle = "Harita sekmesinden topluluğa açık veya belediyeye özel bildiri oluşturduğunuzda tüm kurumsal yanıtları burada takip edebilirsiniz.",
                        actionLabel = "Yenile",
                        onActionClick = loadAllIndividualReportData
                    )
                } else {
                    myMapPoints.forEach { entry ->
                        val point = entry.point
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
                            border = BorderStroke(
                                1.dp,
                                if (entry.replies.isNotEmpty()) MabisGreenPrimary.copy(alpha = 0.6f) else BorderSubtle
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = point.title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPure,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = if (point.visibility == "private_institution") "Kuruma Özel" else "Topluluk",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (point.visibility == "private_institution") Color(0xFFFF9100) else MabisCyanSecondary
                                    )
                                }
                                Text(
                                    text = "${point.neighborhood}, ${point.district} / ${point.province}",
                                    fontSize = 10.sp,
                                    color = TextTertiary
                                )
                                if (point.tags.isNotEmpty()) {
                                    ReportTagBadgesRow(tags = point.tags)
                                }
                                if (!point.imageUrl.isNullOrBlank()) {
                                    RemoteReportImageThumbnail(imageUrl = point.imageUrl, heightDp = 124)
                                }
                                if (point.details.isNotBlank()) {
                                    Text(
                                        text = point.details,
                                        fontSize = 11.sp,
                                        color = TextSecondary
                                    )
                                }

                                if (entry.replies.isEmpty()) {
                                    Text(
                                        text = "Kurumsal yanıt bekleniyor...",
                                        fontSize = 10.sp,
                                        color = TextTertiary
                                    )
                                } else {
                                    HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(vertical = 4.dp))
                                    Text(
                                        text = "Kurumsal Yanıtlar (${entry.replies.size}):",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MabisGreenPrimary
                                    )
                                    entry.replies.forEach { replyItem ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFF041D21))
                                                .padding(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = replyItem.responderName,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MabisCyanSecondary
                                                )
                                                if (replyItem.statusUpdate.isNotBlank()) {
                                                    Text(
                                                        text = replyItem.statusUpdate,
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MabisGreenPrimary
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = replyItem.replyMessage,
                                                fontSize = 11.sp,
                                                color = TextPure
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                // 4. Bölgenizdeki Kayıtlı Hayvan Sayısı & Detayları (5 km)
                Text(
                    text = "Bölgenizdeki Kayıtlı Hayvanlar — 5 km (${nearbyAnimals.size})",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Detaylı pasaport bilgilerini görmek ve takibe almak için bir hayvana dokunun.",
                    fontSize = 10.5.sp,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (nearbyAnimals.isEmpty()) {
                    EmptyReportNoticeCard(
                        title = "5 km çevrenizde kayıtlı hayvan bulunamadı",
                        subtitle = "Konumunuz güncellendiğinde 5 km yarıçaptaki sisteme kayıtlı hayvanlar burada görüntülenir.",
                        actionLabel = "Yenile",
                        onActionClick = loadAllIndividualReportData
                    )
                } else {
                    nearbyAnimals.forEach { animalItem ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedNearbyAnimal = animalItem },
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
                            border = BorderStroke(1.dp, BorderSubtle),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (animalItem.name.isNotBlank()) {
                                            "${animalItem.name} (${animalItem.animalId})"
                                        } else {
                                            animalItem.animalId
                                        },
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPure
                                    )
                                    Text(
                                        text = "${animalItem.species.uppercase()} • ${animalItem.breed.ifBlank { "Kayıtlı" }} • ${animalItem.district.ifBlank { animalItem.province }}",
                                        fontSize = 10.5.sp,
                                        color = TextSecondary
                                    )
                                }
                                Text(
                                    text = NominatimGeocodingService.FormatDistanceLabel(animalItem.distanceKm),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MabisCyanSecondary
                                )
                            }
                        }
                    }
                }
            }

            else -> {
                // 5. Bölgenizdeki Herkese Açık Bildirimler (5 km)
                Text(
                    text = "Bölgenizdeki Topluluk Bildirimleri — 5 km (${nearbyPublicPoints.size})",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (nearbyPublicPoints.isEmpty()) {
                    EmptyReportNoticeCard(
                        title = "5 km çevrenizde açık bildirim yok",
                        subtitle = "Çevrenizde herkese açık yeni harita bildirimi eklendiğinde burada görünür.",
                        actionLabel = "Yenile",
                        onActionClick = loadAllIndividualReportData
                    )
                } else {
                    nearbyPublicPoints.forEach { publicPoint ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
                            border = BorderStroke(1.dp, BorderSubtle),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = publicPoint.title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPure,
                                        modifier = Modifier.weight(1f)
                                    )
                                    publicPoint.distanceKm?.let { km ->
                                        Text(
                                            text = NominatimGeocodingService.FormatDistanceLabel(km),
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MabisGreenPrimary
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "${publicPoint.neighborhood}, ${publicPoint.district} / ${publicPoint.province}",
                                    fontSize = 10.sp,
                                    color = TextTertiary
                                )
                                if (publicPoint.details.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = publicPoint.details,
                                        fontSize = 11.sp,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    selectedNearbyAnimal?.let { detailItem ->
        var openFullPassport by remember(detailItem.animalId) { mutableStateOf(false) }
        if (openFullPassport) {
            val remoteRecord = AnimalRecord(
                animalId = detailItem.animalId,
                name = detailItem.name.ifBlank { detailItem.animalId },
                species = detailItem.species,
                breed = detailItem.breed,
                healthStatus = detailItem.healthStatus,
                registrationDate = "",
                barnName = detailItem.barnName,
                templateCount = detailItem.shotCount,
                notes = detailItem.notes,
                localImagePath = detailItem.photoUrls.firstOrNull(),
                gender = detailItem.gender,
                age = detailItem.age,
                coatColor = detailItem.coatColor,
                neuteredStatus = detailItem.neuteredStatus,
                ownershipType = detailItem.ownershipType,
                microchipOrTag = detailItem.microchipOrTag,
                lastSeenLocation = listOf(detailItem.district, detailItem.province).filter { it.isNotBlank() }.joinToString(" / "),
                contactName = detailItem.contactName,
                contactPhone = detailItem.contactPhone,
                contactEmail = detailItem.contactEmail,
                photoPaths = detailItem.photoUrls
            )
            AnimalPassportDetailModal(
                animal = remoteRecord,
                isReadOnly = true,
                onDismiss = {
                    openFullPassport = false
                    selectedNearbyAnimal = null
                },
                onVerifyClick = {
                    openFullPassport = false
                    selectedNearbyAnimal = null
                },
                onFollowChanged = onFollowChanged
            )
        } else {
            Dialog(onDismissRequest = { selectedNearbyAnimal = null }) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MabisCardSurface),
                    border = BorderStroke(1.dp, MabisCyanSecondary.copy(alpha = 0.65f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (detailItem.name.isNotBlank()) "${detailItem.name} (${detailItem.animalId})" else detailItem.animalId,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )
                        if (detailItem.photoUrls.isNotEmpty()) {
                            com.zooid.app.ui.components.AnimalPhotoStrip(
                                photoPaths = detailItem.photoUrls,
                                species = detailItem.species,
                                cellHeightDp = 68.dp,
                                borderColor = MabisCyanSecondary.copy(alpha = 0.45f)
                            )
                        }
                        Text(
                            text = "Tür: ${detailItem.species.uppercase()} • Irk: ${detailItem.breed.ifBlank { "Belirtilmedi" }}",
                            fontSize = 11.5.sp,
                            color = MabisCyanSecondary
                        )
                        Text(
                            text = "Sağlık Durumu: ${detailItem.healthStatus} • Şablon: ${detailItem.shotCount}",
                            fontSize = 11.5.sp,
                            color = TextPrimary
                        )
                        if (detailItem.vaccinationStatus.isNotBlank()) {
                            Text(
                                text = "Aşı Durumu: ${detailItem.vaccinationStatus}",
                                fontSize = 11.5.sp,
                                color = MabisGreenPrimary
                            )
                        }
                        if (detailItem.contactName.isNotBlank() || detailItem.contactPhone.isNotBlank() || detailItem.contactEmail.isNotBlank()) {
                            Text(
                                text = "İletişim: ${listOf(detailItem.contactName, detailItem.contactPhone, detailItem.contactEmail).filter { it.isNotBlank() }.joinToString(" • ")}",
                                fontSize = 11.sp,
                                color = MabisGreenPrimary
                            )
                        }
                        Text(
                            text = "Konum: ${detailItem.district.ifBlank { "-" }} / ${detailItem.province.ifBlank { "-" }} (${NominatimGeocodingService.FormatDistanceLabel(detailItem.distanceKm)})",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                        if (detailItem.notes.isNotBlank()) {
                            Text(
                                text = "Notlar: ${detailItem.notes}",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MabisCyanSecondary.copy(alpha = 0.16f))
                                .border(1.dp, MabisCyanSecondary, RoundedCornerShape(10.dp))
                                .clickable { openFullPassport = true }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Tüm Bilgi Kartını Aç (Fotoğraflar & İletişim)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MabisCyanSecondary
                            )
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF0C2024))
                                    .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                                    .clickable { selectedNearbyAnimal = null }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Kapat", fontSize = 11.5.sp, color = TextSecondary)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1.4f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (detailItem.isFollowed) Color(0x33EF4444) else MabisGreenPrimary)
                                    .clickable {
                                        if (ZooIdApiClient.GetAuthToken() == null) {
                                            Toast.makeText(context, "Takip için giriş yapmanız gerekir.", Toast.LENGTH_SHORT).show()
                                            return@clickable
                                        }
                                        coroutineScope.launch {
                                            if (detailItem.isFollowed) {
                                                when (val unfollowRes = apiClient.UnfollowAnimal(detailItem.animalId)) {
                                                    is NetworkResult.Success -> {
                                                        selectedNearbyAnimal = detailItem.copy(isFollowed = false)
                                                        onFollowChanged()
                                                        Toast.makeText(context, unfollowRes.data.message, Toast.LENGTH_SHORT).show()
                                                        loadAllIndividualReportData()
                                                    }
                                                    else -> Toast.makeText(context, "İşlem başarısız.", Toast.LENGTH_SHORT).show()
                                                }
                                            } else {
                                                when (val followRes = apiClient.FollowAnimal(detailItem.animalId, detailItem.species, detailItem.name)) {
                                                    is NetworkResult.Success -> {
                                                        selectedNearbyAnimal = detailItem.copy(isFollowed = true)
                                                        onFollowChanged()
                                                        Toast.makeText(context, followRes.data.message, Toast.LENGTH_SHORT).show()
                                                        loadAllIndividualReportData()
                                                    }
                                                    else -> Toast.makeText(context, "İşlem başarısız.", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (detailItem.isFollowed) "Takipten Çık" else "Hayvanı Takip Et",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (detailItem.isFollowed) Color(0xFFEF4444) else Color(0xFF031410)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


/**
 * Misafir Modu: Kayıtlar Bölümü Kilit Ekranı
 */
@Composable
fun GuestRosterRestrictedContent(
    onNavigateToLogin: () -> Unit,
    onNewScan: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(Color(0xFF0C2B30))
                .border(1.5.dp, MabisGreenPrimary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_mabis_shield_check),
                contentDescription = null,
                tint = MabisGreenPrimary,
                modifier = Modifier.size(38.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Kayıtlar Bölümü Kilitlidir",
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = TextPure,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Misafir modunda yalnızca biyometrik tarama ve bilgi sorgulama yapılabilir. Sürü veya sokak hayvanı kayıtlarını görüntülemek ve yönetmek için lütfen hesabınıza giriş yapın.",
            fontSize = 13.5.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        Spacer(modifier = Modifier.height(28.dp))

        PrimaryButton(
            text = "Giriş Yap / Hesap Aç",
            onClick = onNavigateToLogin,
            modifier = Modifier.fillMaxWidth(0.85f)
        )

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedButton(
            onClick = onNewScan,
            modifier = Modifier.fillMaxWidth(0.85f),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MabisCyanSecondary),
            border = BorderStroke(1.dp, MabisCyanSecondary.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Biyometrik Tarama Yap", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * 2. Sekme: Kayıtlar & Pasaport Listesi (Image 1 Birebir Tasarımı)
 */
@Composable
fun RosterTabContent(
    allAnimals: List<AnimalRecord>,
    isStray: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onAnimalClick: (AnimalRecord) -> Unit,
    onNewScan: () -> Unit,
    onNavigateToTab: (Int) -> Unit = {},
    onOpenNotificationModal: () -> Unit = {},
    followRefreshNonce: Int = 0,
    onFollowChanged: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val hapticFeedback = LocalHapticFeedback.current
    val density = LocalDensity.current
    val apiClient = remember { ZooIdApiClient.GetInstance() }
    val rosterListState = rememberLazyListState()
    val autoScrollEdgeThresholdPx = remember(density) { with(density) { 56.dp.toPx() } }

    var selectedCategory by remember { mutableStateOf("all") }
    var sortOrder by remember { mutableStateOf("newest") }
    var filterMenuExpanded by remember { mutableStateOf(false) }

    var followedAnimalIdKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isBulkFollowMode by remember { mutableStateOf(false) }
    var selectedBulkIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isBulkFollowSubmitting by remember { mutableStateOf(false) }

    var activeDragStartIndex by remember { mutableIntStateOf(-1) }
    var activeDragLastIndex by remember { mutableIntStateOf(-1) }
    var activeDragInitialSnapshot by remember { mutableStateOf<Set<String>>(emptySet()) }

    val refreshFollowedIds: () -> Unit = {
        if (ZooIdApiClient.GetAuthToken() == null) {
            followedAnimalIdKeys = emptySet()
        } else {
            coroutineScope.launch {
                when (val followedRes = apiClient.GetFollowedAnimals()) {
                    is NetworkResult.Success -> {
                        followedAnimalIdKeys = followedRes.data
                            .map { item -> item.animalId.trim().lowercase(Locale.ROOT) }
                            .filter { key -> key.isNotEmpty() }
                            .toSet()
                    }
                    else -> {}
                }
            }
        }
    }

    LaunchedEffect(followRefreshNonce, isStray) {
        refreshFollowedIds()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MabisDarkBackground)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // =========================================================================
            // 1. ÜST HERO GÖRSEL ALANI (Logo, Başlık, Hayvan Manzarası)
            // Kural: Arka plandaki yazıların ve logonun üstüne ASLA ek çizim/yazı yapılmaz!
            // =========================================================================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isStray) 150.dp else 125.dp)
                    .clipToBounds()
            ) {
                Image(
                    painter = painterResource(
                        id = if (isStray) R.drawable.mabis_stray_roster_bg else R.drawable.mabis_roster_hero
                    ),
                    contentDescription = if (isStray) "Sokak Hayvanları Kayıtları" else "Büyükbaş Kayıtları",
                    contentScale = ContentScale.FillWidth,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxWidth()
                )

                // Alt Kısım Yumuşak Geçiş Gradyanı
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isStray) 35.dp else 22.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0x66001A20), Color(0xDD001A20))
                            )
                        )
                )

                // Geri Dönüş Tıklanabilir Buton Alanı
                if (!isStray) {
                    // Büyükbaş görselinde sol üstteki dairesel ok alanına denk gelen şeffaf dokunma alanı
                    Box(
                        modifier = Modifier
                            .padding(start = 6.dp, top = 8.dp)
                            .size(46.dp)
                            .clickable { onNavigateToTab(0) }
                    )
                } else {
                    // Sokak hayvanları modunda görselin sol üstündeki logo ve başlığa dokununca ana sekmeye döner
                    Box(
                        modifier = Modifier
                            .padding(start = 12.dp, top = 16.dp)
                            .size(width = 140.dp, height = 48.dp)
                            .clickable { onNavigateToTab(0) }
                    )
                }

                // Bildirim Zili Tıklanabilir Buton Alanı (Sağ üst daire)
                if (isStray) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 12.dp, top = 16.dp)
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color(0x66002026))
                            .clickable { onOpenNotificationModal() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_ui_bell),
                            contentDescription = "Bildirimler",
                            tint = MabisGreenPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // =========================================================================
            // 2. ARAMA ÇUBUĞU
            // =========================================================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier.weight(1f),
                    placeholder = {
                        Text(
                            text = if (isStray) "Hayvan ID, küpe no, tür veya konum ile ara..." else "Hayvan no, küpe no veya ırk ara...",
                            color = TextTertiary,
                            fontSize = 12.5.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Ara",
                            tint = MabisCyanSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    },
                    trailingIcon = {
                        Box {
                            Box(
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sortOrder != "newest") Color(0x3300E676) else Color(0x1F00E5FF))
                                    .border(
                                        0.8.dp,
                                        if (sortOrder != "newest") MabisGreenPrimary else Color(0x3300E5FF),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { filterMenuExpanded = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_ui_filter),
                                    contentDescription = "Filtrele ve Sırala",
                                    tint = if (sortOrder != "newest") MabisGreenPrimary else MabisCyanSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = filterMenuExpanded,
                                onDismissRequest = { filterMenuExpanded = false },
                                modifier = Modifier.background(Color(0xFF092025))
                            ) {
                                // Bölüm 1: Alfabeye Göre
                                DropdownMenuItem(
                                    enabled = false,
                                    text = {
                                        Text(
                                            text = "ALFABEYE GÖRE",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MabisCyanSecondary
                                        )
                                    },
                                    onClick = {}
                                )
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_ui_edit),
                                            contentDescription = null,
                                            tint = if (sortOrder == "name_asc") MabisGreenPrimary else TextSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        if (sortOrder == "name_asc") {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MabisGreenPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    },
                                    text = {
                                        Text(
                                            text = "Baştan Sona (A - Z)",
                                            fontSize = 12.5.sp,
                                            fontWeight = if (sortOrder == "name_asc") FontWeight.Bold else FontWeight.Normal,
                                            color = if (sortOrder == "name_asc") MabisGreenPrimary else TextPure
                                        )
                                    },
                                    onClick = {
                                        sortOrder = "name_asc"
                                        filterMenuExpanded = false
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_ui_edit),
                                            contentDescription = null,
                                            tint = if (sortOrder == "name_desc") MabisGreenPrimary else TextSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        if (sortOrder == "name_desc") {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MabisGreenPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    },
                                    text = {
                                        Text(
                                            text = "Sondan Başa (Z - A)",
                                            fontSize = 12.5.sp,
                                            fontWeight = if (sortOrder == "name_desc") FontWeight.Bold else FontWeight.Normal,
                                            color = if (sortOrder == "name_desc") MabisGreenPrimary else TextPure
                                        )
                                    },
                                    onClick = {
                                        sortOrder = "name_desc"
                                        filterMenuExpanded = false
                                    }
                                )

                                HorizontalDivider(
                                    color = Color(0xFF144852),
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )

                                // Bölüm 2: Ekleme Tarihi
                                DropdownMenuItem(
                                    enabled = false,
                                    text = {
                                        Text(
                                            text = "EKLEME TARİHİ",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MabisCyanSecondary
                                        )
                                    },
                                    onClick = {}
                                )
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_ui_calendar),
                                            contentDescription = null,
                                            tint = if (sortOrder == "newest") MabisGreenPrimary else TextSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        if (sortOrder == "newest") {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MabisGreenPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    },
                                    text = {
                                        Text(
                                            text = "Son Eklenen (En Yeni)",
                                            fontSize = 12.5.sp,
                                            fontWeight = if (sortOrder == "newest") FontWeight.Bold else FontWeight.Normal,
                                            color = if (sortOrder == "newest") MabisGreenPrimary else TextPure
                                        )
                                    },
                                    onClick = {
                                        sortOrder = "newest"
                                        filterMenuExpanded = false
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_ui_calendar),
                                            contentDescription = null,
                                            tint = if (sortOrder == "oldest") MabisGreenPrimary else TextSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        if (sortOrder == "oldest") {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MabisGreenPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    },
                                    text = {
                                        Text(
                                            text = "İlk Eklenen (En Eski)",
                                            fontSize = 12.5.sp,
                                            fontWeight = if (sortOrder == "oldest") FontWeight.Bold else FontWeight.Normal,
                                            color = if (sortOrder == "oldest") MabisGreenPrimary else TextPure
                                        )
                                    },
                                    onClick = {
                                        sortOrder = "oldest"
                                        filterMenuExpanded = false
                                    }
                                )

                                HorizontalDivider(
                                    color = Color(0xFF144852),
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )

                                // Bölüm 3: Yaş Sıralaması
                                DropdownMenuItem(
                                    enabled = false,
                                    text = {
                                        Text(
                                            text = "YAŞ SIRALAMASI",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MabisCyanSecondary
                                        )
                                    },
                                    onClick = {}
                                )
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_ui_cake),
                                            contentDescription = null,
                                            tint = if (sortOrder == "age_asc") MabisGreenPrimary else TextSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        if (sortOrder == "age_asc") {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MabisGreenPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    },
                                    text = {
                                        Text(
                                            text = "En Genç (Küçükten Büyüğe)",
                                            fontSize = 12.5.sp,
                                            fontWeight = if (sortOrder == "age_asc") FontWeight.Bold else FontWeight.Normal,
                                            color = if (sortOrder == "age_asc") MabisGreenPrimary else TextPure
                                        )
                                    },
                                    onClick = {
                                        sortOrder = "age_asc"
                                        filterMenuExpanded = false
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_ui_cake),
                                            contentDescription = null,
                                            tint = if (sortOrder == "age_desc") MabisGreenPrimary else TextSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        if (sortOrder == "age_desc") {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MabisGreenPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    },
                                    text = {
                                        Text(
                                            text = "En Yaşlı (Büyükten Küçüğe)",
                                            fontSize = 12.5.sp,
                                            fontWeight = if (sortOrder == "age_desc") FontWeight.Bold else FontWeight.Normal,
                                            color = if (sortOrder == "age_desc") MabisGreenPrimary else TextPure
                                        )
                                    },
                                    onClick = {
                                        sortOrder = "age_desc"
                                        filterMenuExpanded = false
                                    }
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF092229),
                        unfocusedContainerColor = Color(0xFF092229),
                        focusedBorderColor = MabisGreenPrimary,
                        unfocusedBorderColor = Color(0xFF144852),
                        focusedTextColor = TextPure,
                        unfocusedTextColor = TextPure
                    ),
                    singleLine = true
                )
            }

            // =========================================================================
            // 3. FİLTRELEME HAPLARI
            // =========================================================================
            val relevantAnimals = remember(allAnimals, isStray) {
                if (isStray) allAnimals.filter { it.species != AnimalRecord.SPECIES_CATTLE }
                else allAnimals.filter { it.species == AnimalRecord.SPECIES_CATTLE }
            }

            val allCount = relevantAnimals.size
            val healthyCount = relevantAnimals.count { it.healthStatus == AnimalRecord.HEALTHY }
            val sickCount = relevantAnimals.count { it.healthStatus == AnimalRecord.SICK }
            val quarantineCount = relevantAnimals.count { it.healthStatus == AnimalRecord.QUARANTINE }
            val dogCount = relevantAnimals.count { it.species == AnimalRecord.SPECIES_DOG }
            val catCount = relevantAnimals.count { it.species == AnimalRecord.SPECIES_CAT }
            val neuteredCount = relevantAnimals.count { it.notes.contains("Kısırlaştırıldı: Evet") }

            val filterItems = remember(allCount, healthyCount, sickCount, quarantineCount, dogCount, catCount, neuteredCount, isStray) {
                if (isStray) {
                    listOf(
                        RosterFilterItem(key = "all", label = "Tümü", iconRes = R.drawable.ic_mabis_paw, count = allCount, dotColor = MabisGreenPrimary),
                        RosterFilterItem(key = "dog", label = "Köpek", iconRes = R.drawable.ic_ui_dog, count = dogCount, dotColor = MabisCyanSecondary),
                        RosterFilterItem(key = "cat", label = "Kedi", iconRes = R.drawable.ic_ui_cat, count = catCount, dotColor = MabisCyanSecondary),
                        RosterFilterItem(key = "healthy", label = "Sağlıklı", iconRes = R.drawable.ic_mabis_shield_check, count = healthyCount, dotColor = Color(0xFF00E676)),
                        RosterFilterItem(key = "sick", label = "Tedavi Sürecinde", iconRes = R.drawable.ic_ui_alert, count = sickCount, dotColor = Color(0xFFF59E0B)),
                        RosterFilterItem(key = "neutered", label = "Kısırlaştırıldı", iconRes = R.drawable.ic_ui_scissors, count = neuteredCount, dotColor = Color(0xFFB388FF))
                    )
                } else {
                    listOf(
                        RosterFilterItem(key = "all", label = "Tümü", iconRes = R.drawable.ic_ui_cattle, count = allCount, dotColor = MabisGreenPrimary),
                        RosterFilterItem(key = "healthy", label = "Sağlıklı", iconRes = null, count = healthyCount, dotColor = Color(0xFF00E676)),
                        RosterFilterItem(key = "sick", label = "Tedavide", iconRes = null, count = sickCount, dotColor = Color(0xFFF59E0B)),
                        RosterFilterItem(key = "quarantine", label = "Karantina", iconRes = null, count = quarantineCount, dotColor = Color(0xFFEF4444))
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filterItems.forEach { item ->
                    val isSelected = selectedCategory == item.key
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (isSelected) MabisGreenPrimary else Color(0xFF081E24)
                            )
                            .border(
                                1.dp,
                                if (isSelected) MabisGreenPrimary else item.dotColor.copy(alpha = 0.4f),
                                RoundedCornerShape(20.dp)
                            )
                            .clickable { selectedCategory = item.key }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (item.iconRes != null) {
                                Icon(
                                    painter = painterResource(id = item.iconRes),
                                    contentDescription = null,
                                    tint = if (isSelected) Color(0xFF031410) else item.dotColor,
                                    modifier = Modifier.size(13.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) Color(0xFF031410) else item.dotColor)
                                )
                            }

                            Text(
                                text = item.label,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color(0xFF031410) else TextPure
                            )

                            // Sayı Rozeti
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) Color(0x33000000) else Color(0x1F00E5FF)
                                    )
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = item.count.toString(),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color(0xFF031410) else MabisCyanSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Büyükbaş ve Sokak Hayvanları Listesi İçin Toplam ve Sıralama Bilgi Çubuğu
            val sortLabel = when (sortOrder) {
                "name_asc" -> "⇅ Alfabe: A-Z ⌄"
                "name_desc" -> "⇅ Alfabe: Z-A ⌄"
                "newest" -> "⇅ Ekleme: En Yeni ⌄"
                "oldest" -> "⇅ Ekleme: En Eski ⌄"
                "age_asc" -> "⇅ Yaş: En Genç ⌄"
                "age_desc" -> "⇅ Yaş: En Yaşlı ⌄"
                else -> "⇅ Ekleme: En Yeni ⌄"
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isStray) "Toplam Kayıt: ${relevantAnimals.size}" else "Toplam Sürü: ${relevantAnimals.size} Baş",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF00E5FF)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (relevantAnimals.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isBulkFollowMode) MabisGreenPrimary.copy(alpha = 0.22f) else Color(0xFF0A2226)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isBulkFollowMode) MabisGreenPrimary else Color(0x4400E5FF),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    isBulkFollowMode = !isBulkFollowMode
                                    if (!isBulkFollowMode) {
                                        selectedBulkIds = emptySet()
                                    }
                                }
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (isBulkFollowMode) "Seçimden Çık" else "Toplu Takip",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isBulkFollowMode) MabisGreenPrimary else MabisCyanSecondary
                            )
                        }
                    }
                    Box {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { filterMenuExpanded = true }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = sortLabel,
                                fontSize = 11.5.sp,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // =========================================================================
            // 4. HAYVAN LİSTESİ KARTLARI (Mockup Birebir Görünüm)
            // =========================================================================
            val filteredAnimals = relevantAnimals.filter { animal ->
                val matchesQuery = animal.animalId.contains(searchQuery, ignoreCase = true) ||
                        animal.name.contains(searchQuery, ignoreCase = true) ||
                        animal.breed.contains(searchQuery, ignoreCase = true) ||
                        animal.barnName.contains(searchQuery, ignoreCase = true)

                val matchesCategory = when (selectedCategory) {
                    "dog" -> animal.species == AnimalRecord.SPECIES_DOG
                    "cat" -> animal.species == AnimalRecord.SPECIES_CAT
                    "healthy" -> animal.healthStatus == AnimalRecord.HEALTHY
                    "sick" -> animal.healthStatus == AnimalRecord.SICK
                    "quarantine" -> animal.healthStatus == AnimalRecord.QUARANTINE
                    "neutered" -> animal.neuteredStatus == "yes" || animal.notes.contains("Kısırlaştırıldı: Evet")
                    else -> true
                }

                matchesQuery && matchesCategory
            }

            val sortedAndFilteredAnimals = remember(filteredAnimals, sortOrder) {
                when (sortOrder) {
                    "name_asc" -> filteredAnimals.sortedWith { firstAnimal, secondAnimal ->
                        val firstName = firstAnimal.name.ifBlank { firstAnimal.animalId }
                        val secondName = secondAnimal.name.ifBlank { secondAnimal.animalId }
                        firstName.compareTo(secondName, ignoreCase = true)
                    }
                    "name_desc" -> filteredAnimals.sortedWith { firstAnimal, secondAnimal ->
                        val firstName = firstAnimal.name.ifBlank { firstAnimal.animalId }
                        val secondName = secondAnimal.name.ifBlank { secondAnimal.animalId }
                        secondName.compareTo(firstName, ignoreCase = true)
                    }
                    "newest" -> filteredAnimals.sortedByDescending { animalRecord ->
                        ParseRegistrationDateKey(animalRecord.registrationDate)
                    }
                    "oldest" -> filteredAnimals.sortedBy { animalRecord ->
                        ParseRegistrationDateKey(animalRecord.registrationDate)
                    }
                    "age_asc" -> filteredAnimals.sortedBy { animalRecord ->
                        ParseAnimalAgeInMonths(animalRecord.notes)
                    }
                    "age_desc" -> filteredAnimals.sortedByDescending { animalRecord ->
                        ParseAnimalAgeInMonths(animalRecord.notes)
                    }
                    else -> filteredAnimals.sortedByDescending { animalRecord ->
                        ParseRegistrationDateKey(animalRecord.registrationDate)
                    }
                }
            }

            val latestOrderedAnimals by rememberUpdatedState(sortedAndFilteredAnimals)
            val latestOrderedIds = remember(sortedAndFilteredAnimals) {
                sortedAndFilteredAnimals.map { animal -> animal.animalId }
            }
            val latestOrderedIdsState by rememberUpdatedState(latestOrderedIds)
            val latestBulkMode by rememberUpdatedState(isBulkFollowMode)
            val latestSelectedIds by rememberUpdatedState(selectedBulkIds)

            if (isBulkFollowMode && sortedAndFilteredAnimals.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0A2429))
                        .border(1.dp, MabisGreenPrimary.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Parmağınızı kaydırarak birden fazla hayvan seçin",
                        fontSize = 10.5.sp,
                        color = TextSecondary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val allVisibleSelected = latestOrderedIds.isNotEmpty() &&
                        latestOrderedIds.all { idItem -> idItem in selectedBulkIds }
                    Text(
                        text = if (allVisibleSelected) "Temizle" else "Tümünü Seç",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MabisGreenPrimary,
                        modifier = Modifier
                            .clickable {
                                selectedBulkIds = if (allVisibleSelected) {
                                    emptySet()
                                } else {
                                    latestOrderedIds.toSet()
                                }
                            }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }

            if (sortedAndFilteredAnimals.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_ui_search),
                            contentDescription = null,
                            tint = TextTertiary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Aramanızla eşleşen kayıt bulunamadı.",
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                val findAnimalIndexAtY: (Float) -> Int = { pointerY ->
                    val visibleItems = rosterListState.layoutInfo.visibleItemsInfo
                    val hitItem = visibleItems.firstOrNull { itemInfo ->
                        pointerY >= itemInfo.offset.toFloat() &&
                            pointerY <= (itemInfo.offset + itemInfo.size).toFloat()
                    }
                    val hitKey = hitItem?.key as? String
                    if (hitKey != null) {
                        latestOrderedIdsState.indexOf(hitKey)
                    } else {
                        -1
                    }
                }

                val handleDragMoveAtY: (Float) -> Unit = { pointerY ->
                    val hoveredIndex = findAnimalIndexAtY(pointerY)
                    if (hoveredIndex >= 0 && activeDragStartIndex >= 0 && hoveredIndex != activeDragLastIndex) {
                        activeDragLastIndex = hoveredIndex
                        selectedBulkIds = ComputeDragRangeSelection(
                            startIndex = activeDragStartIndex,
                            currentIndex = hoveredIndex,
                            orderedAnimalIds = latestOrderedIdsState,
                            initialSelectionSnapshot = activeDragInitialSnapshot
                        )
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    val viewportEnd = rosterListState.layoutInfo.viewportEndOffset.toFloat()
                    val viewportStart = rosterListState.layoutInfo.viewportStartOffset.toFloat()
                    if (viewportEnd > viewportStart) {
                        when {
                            pointerY > viewportEnd - autoScrollEdgeThresholdPx -> {
                                coroutineScope.launch { rosterListState.scrollBy(28f) }
                            }
                            pointerY < viewportStart + autoScrollEdgeThresholdPx -> {
                                coroutineScope.launch { rosterListState.scrollBy(-28f) }
                            }
                        }
                    }
                }

                LazyColumn(
                    state = rosterListState,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 14.dp)
                        .pointerInput(Unit) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { startOffset ->
                                    val hitIndex = findAnimalIndexAtY(startOffset.y)
                                    if (hitIndex >= 0 && hitIndex < latestOrderedAnimals.size) {
                                        val startedId = latestOrderedAnimals[hitIndex].animalId
                                        if (!latestBulkMode) {
                                            isBulkFollowMode = true
                                        }
                                        activeDragStartIndex = hitIndex
                                        activeDragLastIndex = hitIndex
                                        activeDragInitialSnapshot = latestSelectedIds + startedId
                                        selectedBulkIds = activeDragInitialSnapshot
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                },
                                onDrag = { change, _ ->
                                    if (activeDragStartIndex >= 0) {
                                        change.consume()
                                        handleDragMoveAtY(change.position.y)
                                    }
                                },
                                onDragEnd = {
                                    activeDragStartIndex = -1
                                    activeDragLastIndex = -1
                                },
                                onDragCancel = {
                                    activeDragStartIndex = -1
                                    activeDragLastIndex = -1
                                }
                            )
                        }
                        .pointerInput(isBulkFollowMode) {
                            if (!isBulkFollowMode) return@pointerInput
                            detectDragGestures(
                                onDragStart = { startOffset ->
                                    val hitIndex = findAnimalIndexAtY(startOffset.y)
                                    if (hitIndex >= 0 && hitIndex < latestOrderedAnimals.size) {
                                        val startedId = latestOrderedAnimals[hitIndex].animalId
                                        activeDragStartIndex = hitIndex
                                        activeDragLastIndex = hitIndex
                                        activeDragInitialSnapshot = latestSelectedIds + startedId
                                        selectedBulkIds = activeDragInitialSnapshot
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                                onDrag = { change, _ ->
                                    if (activeDragStartIndex >= 0) {
                                        change.consume()
                                        handleDragMoveAtY(change.position.y)
                                    }
                                },
                                onDragEnd = {
                                    activeDragStartIndex = -1
                                    activeDragLastIndex = -1
                                },
                                onDragCancel = {
                                    activeDragStartIndex = -1
                                    activeDragLastIndex = -1
                                }
                            )
                        },
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(
                        items = sortedAndFilteredAnimals,
                        key = { _, animal -> animal.animalId }
                    ) { _, animal ->
                        val isAlreadyFollowed = animal.animalId.trim().lowercase(Locale.ROOT) in followedAnimalIdKeys
                        val isSelectedInBulk = animal.animalId in selectedBulkIds
                        val cardClickHandler: () -> Unit = {
                            if (isBulkFollowMode) {
                                selectedBulkIds = if (isSelectedInBulk) {
                                    selectedBulkIds - animal.animalId
                                } else {
                                    selectedBulkIds + animal.animalId
                                }
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            } else {
                                onAnimalClick(animal)
                            }
                        }
                        if (isStray) {
                            StrayRosterAnimalCard(
                                animal = animal,
                                isFollowed = isAlreadyFollowed,
                                isBulkSelectionMode = isBulkFollowMode,
                                isSelected = isSelectedInBulk,
                                onClick = cardClickHandler
                            )
                        } else {
                            RosterAnimalCard(
                                animal = animal,
                                isFollowed = isAlreadyFollowed,
                                isBulkSelectionMode = isBulkFollowMode,
                                isSelected = isSelectedInBulk,
                                onClick = cardClickHandler
                            )
                        }
                    }

                    if (isStray) {
                        item {
                            // Sokak Hayvanları Görselindeki Geniş "Yeni Kayıt Oluştur" Butonu
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .clickable { onNewScan() },
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF092024)),
                                border = BorderStroke(1.dp, MabisGreenPrimary.copy(alpha = 0.7f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(Color(0x1F00E676), Color(0x1F00E5FF))
                                            )
                                        )
                                        .padding(vertical = 11.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(MabisGreenPrimary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = null,
                                                tint = Color(0xFF031410),
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Yeni Kayıt Oluştur",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPure
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        // Alt menü veya toplu takip çubuğu için boşluk bırak
                        Spacer(modifier = Modifier.height(if (isBulkFollowMode) 118.dp else 70.dp))
                    }
                }
            }
        }

        // =========================================================================
        // 5. TOPLU TAKİP ALT ÇUBUĞU veya YENİ KAYIT FAB DÜĞMESİ
        // =========================================================================
        if (isBulkFollowMode) {
            val selectedAnimalRecords = allAnimals.filter { animal ->
                val matchesActiveMode = if (isStray) {
                    animal.species != AnimalRecord.SPECIES_CATTLE
                } else {
                    animal.species == AnimalRecord.SPECIES_CATTLE
                }
                matchesActiveMode && animal.animalId in selectedBulkIds
            }
            val anySelectedAlreadyFollowed = selectedAnimalRecords.any { animal ->
                animal.animalId.trim().lowercase(Locale.ROOT) in followedAnimalIdKeys
            }
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xF2061D22)),
                border = BorderStroke(1.2.dp, MabisGreenPrimary.copy(alpha = 0.7f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedBulkIds.size} hayvan seçildi",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )
                        Text(
                            text = "İptal",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextSecondary,
                            modifier = Modifier
                                .clickable(enabled = !isBulkFollowSubmitting) {
                                    isBulkFollowMode = false
                                    selectedBulkIds = emptySet()
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1.2f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selectedBulkIds.isNotEmpty() && !isBulkFollowSubmitting) {
                                        MabisGreenPrimary
                                    } else {
                                        Color(0xFF1A3A3A)
                                    }
                                )
                                .clickable(enabled = selectedBulkIds.isNotEmpty() && !isBulkFollowSubmitting) {
                                    if (ZooIdApiClient.GetAuthToken() == null) {
                                        Toast.makeText(context, "Toplu takip için giriş yapmalısınız.", Toast.LENGTH_SHORT).show()
                                        return@clickable
                                    }
                                    val bulkItems = selectedAnimalRecords.map { animal ->
                                        ApiBulkFollowAnimalItem(
                                            animalId = animal.animalId,
                                            species = animal.species,
                                            animalName = animal.name
                                        )
                                    }
                                    isBulkFollowSubmitting = true
                                    coroutineScope.launch {
                                        when (val bulkRes = apiClient.BulkFollowAnimals(bulkItems, action = "follow")) {
                                            is NetworkResult.Success -> {
                                                followedAnimalIdKeys = followedAnimalIdKeys +
                                                    bulkRes.data.animalIds.map { idItem -> idItem.trim().lowercase(Locale.ROOT) }
                                                onFollowChanged()
                                                Toast.makeText(context, bulkRes.data.message, Toast.LENGTH_SHORT).show()
                                                isBulkFollowMode = false
                                                selectedBulkIds = emptySet()
                                            }
                                            is NetworkResult.Error -> {
                                                Toast.makeText(context, bulkRes.errorMessage, Toast.LENGTH_SHORT).show()
                                            }
                                            else -> {
                                                Toast.makeText(context, "Sunucuya erişilemedi.", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        isBulkFollowSubmitting = false
                                    }
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isBulkFollowSubmitting) "İşleniyor..." else "Seçilenleri Takip Et",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedBulkIds.isNotEmpty() && !isBulkFollowSubmitting) {
                                    Color(0xFF031410)
                                } else {
                                    TextTertiary
                                }
                            )
                        }
                        if (anySelectedAlreadyFollowed) {
                            Box(
                                modifier = Modifier
                                    .weight(0.9f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x33EF4444))
                                    .border(1.dp, Color(0x88EF4444), RoundedCornerShape(10.dp))
                                    .clickable(enabled = !isBulkFollowSubmitting) {
                                        if (ZooIdApiClient.GetAuthToken() == null) {
                                            Toast.makeText(context, "İşlem için giriş yapmalısınız.", Toast.LENGTH_SHORT).show()
                                            return@clickable
                                        }
                                        val bulkItems = selectedAnimalRecords.map { animal ->
                                            ApiBulkFollowAnimalItem(
                                                animalId = animal.animalId,
                                                species = animal.species,
                                                animalName = animal.name
                                            )
                                        }
                                        isBulkFollowSubmitting = true
                                        coroutineScope.launch {
                                            when (val bulkRes = apiClient.BulkFollowAnimals(bulkItems, action = "unfollow")) {
                                                is NetworkResult.Success -> {
                                                    val removedKeys = bulkRes.data.animalIds
                                                        .map { idItem -> idItem.trim().lowercase(Locale.ROOT) }
                                                        .toSet()
                                                    followedAnimalIdKeys = followedAnimalIdKeys - removedKeys
                                                    onFollowChanged()
                                                    Toast.makeText(context, bulkRes.data.message, Toast.LENGTH_SHORT).show()
                                                    isBulkFollowMode = false
                                                    selectedBulkIds = emptySet()
                                                }
                                                is NetworkResult.Error -> {
                                                    Toast.makeText(context, bulkRes.errorMessage, Toast.LENGTH_SHORT).show()
                                                }
                                                else -> {
                                                    Toast.makeText(context, "Sunucuya erişilemedi.", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                            isBulkFollowSubmitting = false
                                        }
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Takibi Bırak",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFEF4444)
                                )
                            }
                        }
                    }
                }
            }
        } else if (!isStray) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 18.dp, bottom = 24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF52F5A6))
                        .border(1.5.dp, Color(0xFF80FFC0), CircleShape)
                        .clickable { onNewScan() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Yeni Kayıt Ekle",
                        tint = Color(0xFF031410),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

/**
 * Kayıtlar Sekmesi Hayvan Kartı (Image 1 Birebir Tasarım)
 */
@Composable
private fun RosterAnimalCard(
    animal: AnimalRecord,
    isFollowed: Boolean = false,
    isBulkSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) Color(0xFF0B2C2A) else Color(0xFF081C22)
        ),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MabisGreenPrimary else Color(0xFF0D3A42)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isBulkSelectionMode) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) MabisGreenPrimary else Color(0xFF0A2429))
                        .border(1.4.dp, if (isSelected) MabisGreenPrimary else Color(0xFF3E6C73), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Seçildi",
                            tint = Color(0xFF031410),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            // Gerçek Hayvan Fotoğrafı (yoksa türüne uygun sade ikon)
            AnimalThumbnailImage(
                species = animal.species,
                localImagePath = animal.localImagePath,
                photoPaths = animal.photoPaths,
                contentDescription = animal.animalId,
                sizeDp = 62.dp,
                cornerRadiusDp = 12.dp,
                borderColor = Color(0x3300E676)
            )

            Spacer(modifier = Modifier.width(12.dp))

            // Orta Sütun (İsim, Küpe No / Irk / Cinsiyet, Yaş & Ağırlık)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = animal.name.ifBlank { animal.animalId },
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isFollowed) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(MabisGreenPrimary.copy(alpha = 0.16f))
                                .border(0.8.dp, MabisGreenPrimary.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "Takipte",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MabisGreenPrimary
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF0C2B30))
                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                    ) {
                        Text(
                            text = animal.animalId,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MabisCyanSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    val breedGenderText = listOfNotNull(
                        animal.breed.takeIf { it.isNotBlank() },
                        animal.gender.takeIf { it.isNotBlank() }
                    ).joinToString(" • ").ifBlank { "Detay belirtilmedi" }
                    Text(
                        text = breedGenderText,
                        fontSize = 11.sp,
                        color = Color(0xFF7A9EA5),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val ageAndWeightText = ExtractAgeAndWeight(animal)
                if (ageAndWeightText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = ageAndWeightText,
                        fontSize = 10.5.sp,
                        color = Color(0xFF7A9EA5),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Sağ Sütun: Sağlık Durumu Rozeti + Son Kayıt Tarihi + Detay Oku
            Column(horizontalAlignment = Alignment.End) {
                val badgeInfo = GetStatusBadgeInfo(animal.healthStatus)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(badgeInfo.backgroundColor)
                        .border(0.8.dp, badgeInfo.borderColor, RoundedCornerShape(12.dp))
                        .padding(horizontal = 7.dp, vertical = 2.5.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(badgeInfo.dotColor)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = badgeInfo.label,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = badgeInfo.textColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(5.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_ui_calendar),
                        contentDescription = null,
                        tint = Color(0xFF7A9EA5),
                        modifier = Modifier.size(10.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Son Kayıt", fontSize = 8.sp, color = Color(0xFF7A9EA5))
                        Text(
                            text = animal.registrationDate,
                            fontSize = 9.5.sp,
                            color = Color(0xFFB0D0D6),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Detay",
                tint = Color(0xFF00E5FF),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

/**
 * Sokak Hayvanları Kayıt Kartı (Image 1 Birebir Tasarım)
 */
@Composable
private fun StrayRosterAnimalCard(
    animal: AnimalRecord,
    isFollowed: Boolean = false,
    isBulkSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) Color(0xFF0B2C2A) else Color(0xFF081C22)
        ),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MabisGreenPrimary else Color(0xFF0D3A42)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isBulkSelectionMode) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) MabisGreenPrimary else Color(0xFF0A2429))
                        .border(1.4.dp, if (isSelected) MabisGreenPrimary else Color(0xFF3E6C73), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Seçildi",
                            tint = Color(0xFF031410),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            // Gerçek Hayvan Fotoğrafı (yoksa türüne uygun sade ikon)
            AnimalThumbnailImage(
                species = animal.species,
                localImagePath = animal.localImagePath,
                photoPaths = animal.photoPaths,
                contentDescription = animal.animalId,
                sizeDp = 62.dp,
                cornerRadiusDp = 12.dp,
                borderColor = Color(0x3300E676)
            )

            Spacer(modifier = Modifier.width(10.dp))

            // Orta Sütun (İsim + Durum Rozeti, Çip ID / Tür / Cinsiyet / Yaş, Konum)
            Column(modifier = Modifier.weight(1f)) {
                val (strayStatusBg, strayStatusBorder, strayStatusText, strayDotColor, strayStatusLabel) = when (animal.healthStatus) {
                    AnimalRecord.HEALTHY -> QuintupleStatus(
                        Color(0x1F00E676), Color(0x6600E676), MabisGreenPrimary, Color(0xFF00E676), "Sağlıklı"
                    )
                    AnimalRecord.QUARANTINE -> QuintupleStatus(
                        Color(0x1FEF4444), Color(0x66EF4444), Color(0xFFEF4444), Color(0xFFEF4444), "Yaralı"
                    )
                    else -> QuintupleStatus(
                        Color(0x1FF59E0B), Color(0x66F59E0B), Color(0xFFF59E0B), Color(0xFFF59E0B), "Tedavi Sürecinde"
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = animal.name.ifBlank { animal.animalId },
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    if (isFollowed) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(MabisGreenPrimary.copy(alpha = 0.16f))
                                .border(0.8.dp, MabisGreenPrimary.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "Takipte",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MabisGreenPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(strayStatusBg)
                            .border(0.8.dp, strayStatusBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(strayDotColor)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = strayStatusLabel,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Medium,
                                color = strayStatusText,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF0C2B30))
                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_mabis_paw),
                                contentDescription = null,
                                tint = MabisGreenPrimary,
                                modifier = Modifier.size(10.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = animal.animalId,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MabisCyanSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(5.dp))

                    val speciesLabel = when (animal.species.lowercase()) {
                        AnimalRecord.SPECIES_DOG -> "Köpek"
                        AnimalRecord.SPECIES_CAT -> "Kedi"
                        else -> animal.species
                    }
                    val detailLine = listOfNotNull(
                        speciesLabel,
                        animal.gender.takeIf { it.isNotBlank() },
                        animal.age.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")

                    Text(
                        text = detailLine,
                        fontSize = 10.5.sp,
                        color = Color(0xFF88AFB5),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_ui_pin),
                        contentDescription = null,
                        tint = Color(0xFF88AFB5),
                        modifier = Modifier.size(10.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = animal.barnName.ifBlank { animal.lastSeenLocation.ifBlank { "Konum belirtilmedi" } },
                        fontSize = 10.sp,
                        color = Color(0xFF88AFB5),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Sağ Sütun: Son Görülme + Kısırlaştırıldı + Detay Oku
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_ui_calendar),
                        contentDescription = null,
                        tint = Color(0xFF7A9EA5),
                        modifier = Modifier.size(10.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Son Görülme", fontSize = 8.sp, color = Color(0xFF7A9EA5))
                        Text(
                            text = animal.registrationDate,
                            fontSize = 9.sp,
                            color = Color(0xFFB0D0D6),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                val neuteredLabel = when (animal.neuteredStatus.lowercase()) {
                    "yes" -> "Evet"
                    "no" -> "Hayır"
                    else -> if (animal.notes.contains("Kısırlaştırıldı: Evet")) "Evet" else "Belirtilmedi"
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_ui_scissors),
                        contentDescription = null,
                        tint = Color(0xFF7A9EA5),
                        modifier = Modifier.size(10.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Kısırlaştırıldı", fontSize = 8.sp, color = Color(0xFF7A9EA5))
                        Text(
                            text = neuteredLabel,
                            fontSize = 9.sp,
                            color = if (neuteredLabel == "Evet") MabisGreenPrimary else TextSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Detay",
                tint = Color(0xFF00E5FF),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

private data class QuintupleStatus(
    val bg: Color,
    val border: Color,
    val text: Color,
    val dot: Color,
    val label: String
)

private data class RosterFilterItem(
    val key: String,
    val label: String,
    val iconRes: Int? = null,
    val count: Int,
    val dotColor: Color
)

private data class StatusBadgeInfo(
    val backgroundColor: Color,
    val borderColor: Color,
    val textColor: Color,
    val dotColor: Color,
    val label: String
)

private fun GetStatusBadgeInfo(healthStatus: String): StatusBadgeInfo {
    return when (healthStatus.lowercase()) {
        AnimalRecord.HEALTHY -> StatusBadgeInfo(
            backgroundColor = Color(0x1F00E676),
            borderColor = Color(0x6600E676),
            textColor = MabisGreenPrimary,
            dotColor = Color(0xFF00E676),
            label = "Sağlıklı"
        )
        AnimalRecord.QUARANTINE -> StatusBadgeInfo(
            backgroundColor = Color(0x1FEF4444),
            borderColor = Color(0x66EF4444),
            textColor = Color(0xFFEF4444),
            dotColor = Color(0xFFEF4444),
            label = "Karantina"
        )
        else -> StatusBadgeInfo(
            backgroundColor = Color(0x1FF59E0B),
            borderColor = Color(0x66F59E0B),
            textColor = Color(0xFFF59E0B),
            dotColor = Color(0xFFF59E0B),
            label = "Tedavide"
        )
    }
}

private fun ExtractAgeAndWeight(animal: AnimalRecord): String {
    val agePart = animal.age.ifBlank {
        animal.notes.substringAfter("Yaş: ", "").substringBefore(" •", "").trim()
    }
    val weightPart = animal.weight.ifBlank {
        animal.notes.substringAfter("Ağırlık: ", "").substringBefore(" •", "").trim()
    }
    return listOf(agePart, weightPart)
        .filter { part -> part.isNotBlank() }
        .joinToString(" • ")
}

private fun ParseRegistrationDateKey(dateString: String): Long {
    val cleanDate = dateString.trim()
    val dateParts = cleanDate.split(".")
    if (dateParts.size == 3) {
        val parsedDay = dateParts[0].toIntOrNull() ?: 1
        val parsedMonth = dateParts[1].toIntOrNull() ?: 1
        val parsedYear = dateParts[2].toIntOrNull() ?: 2025
        return (parsedYear * 10000L) + (parsedMonth * 100L) + parsedDay
    }
    return 0L
}

private fun ParseAnimalAgeInMonths(animalNotes: String): Int {
    if (animalNotes.isBlank()) {
        return 24
    }
    val lowerNotes = animalNotes.lowercase()
    val ageSection = if (lowerNotes.contains("yaş:")) {
        lowerNotes.substringAfter("yaş:").substringBefore("  ").substringBefore("•").substringBefore("ağırlık")
    } else if (lowerNotes.contains("yas:")) {
        lowerNotes.substringAfter("yas:").substringBefore("  ").substringBefore("•").substringBefore("ağırlık")
    } else {
        lowerNotes
    }

    var totalAgeInMonths = 0
    val yearRegexPattern = Regex("""(\d+)\s*(?:yaş|yas|yıl|yil)""")
    val yearRegexMatch = yearRegexPattern.find(ageSection)
    if (yearRegexMatch != null) {
        val extractedYears = yearRegexMatch.groupValues[1].toIntOrNull() ?: 0
        totalAgeInMonths += extractedYears * 12
    }

    val monthRegexPattern = Regex("""(\d+)\s*(?:ay|aylık|aylik)""")
    val monthRegexMatch = monthRegexPattern.find(ageSection)
    if (monthRegexMatch != null) {
        val extractedMonths = monthRegexMatch.groupValues[1].toIntOrNull() ?: 0
        totalAgeInMonths += extractedMonths
    }

    if (totalAgeInMonths == 0) {
        val fallbackYearMatch = Regex("""(\d+)\s*(?:yaş|yas)""").find(lowerNotes)
        if (fallbackYearMatch != null) {
            totalAgeInMonths = (fallbackYearMatch.groupValues[1].toIntOrNull() ?: 2) * 12
        }
    }

    return if (totalAgeInMonths > 0) totalAgeInMonths else 24
}

