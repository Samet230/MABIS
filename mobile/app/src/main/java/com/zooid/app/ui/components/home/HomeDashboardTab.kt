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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import com.zooid.app.ui.components.MabisLiquidGlassBorderBrush
import com.zooid.app.ui.components.mabisTactilePress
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
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.runtime.setValue
import com.zooid.app.data.api.ApiInvitationItem
import com.zooid.app.data.api.ApiMapFocusPoint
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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


/**
 * Son işlem etkinliği veri modeli
 */
data class RecentActivityItem(
    val id: String,
    val title: String,
    val identifier: String,
    val subtitle: String,
    val statusText: String,
    val statusColor: Color,
    val time: String,
    val thumbnailResId: Int,
    val animalRecord: AnimalRecord? = null,
    val earTagSubtitle: String = "",
    val dateTime: String = ""
)


/**
 * Ana Dashboard Sekmesi İçeriği (Yeni Büyükbaş Tasarımı İle Birebir)
 */
@Composable
fun DashboardMainContent(
    @Suppress("UNUSED_PARAMETER") selectedModeKey: String,
    isStray: Boolean,
    isGuestMode: Boolean = false,
    userName: String = "Kullanıcı",
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    animals: List<AnimalRecord> = emptyList(),
    totalAnimalsCount: Int,
    recentActivities: List<RecentActivityItem>,
    @Suppress("UNUSED_PARAMETER") currentLocation: GeoLocation,
    onNavigateToScan: (String) -> Unit,
    onOpenLocationModal: () -> Unit,
    onOpenReportModal: () -> Unit,
    onSelectAnimal: (RecentActivityItem) -> Unit,
    onSwitchMode: () -> Unit,
    onNavigateToTab: (Int) -> Unit,
    onSelectAnimalRecord: (AnimalRecord) -> Unit = {},
    onOpenNotificationModal: () -> Unit = {}
) {
    if (isStray) {
        StrayDashboardMainContent(
            isGuestMode = isGuestMode,
            animals = animals,
            onNavigateToScan = onNavigateToScan,
            onOpenLocationModal = onOpenLocationModal,
            onOpenReportModal = onOpenReportModal,
            onNavigateToTab = onNavigateToTab,
            onSelectAnimalRecord = onSelectAnimalRecord,
            onOpenNotificationModal = onOpenNotificationModal
        )
        return
    }

    val healthyCount = animals.count { it.healthStatus == AnimalRecord.HEALTHY }
    val treatmentCount = animals.count { it.healthStatus == AnimalRecord.SICK }
    val quarantineCount = animals.count { it.healthStatus == AnimalRecord.QUARANTINE }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MabisDarkBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // =========================================================================
            // 1. ÜST HERO GÖRSEL ALANI (İnekler, Çiftlik Manzarası, Logo ve Karşılama)
            // Kural: Arka plandaki yazıların ve logonun üstüne ASLA ek çizim/yazı yapılmaz!
            // =========================================================================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(225.dp)
                    .clipToBounds()
            ) {
                Image(
                    painter = painterResource(id = R.drawable.mabis_dashboard_bg),
                    contentDescription = "MABIS Büyükbaş Yönetim Paneli",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter
                )

                // Alt Kısım Yumuşak Geçiş Gradyanı
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(35.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0x66001B1F), Color(0xDD001B1F))
                            )
                        )
                )

                // Sağ Üst Bildirim Zili Dokunma Alanı
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 12.dp, end = 14.dp)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0x66002026))
                        .clickable { onOpenNotificationModal() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = "Bildirimler",
                        tint = TextPure,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Sol Karşılama / Mod Değiştirme Rozeti
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 14.dp, bottom = 10.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x88002228))
                        .border(0.8.dp, Color(0x5500E676), RoundedCornerShape(12.dp))
                        .clickable { onSwitchMode() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painter = painterResource(R.drawable.ic_ui_cattle), contentDescription = null, tint = MabisGreenPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(userName, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPure)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("Büyükbaş Yönetimi", fontSize = 9.5.sp, color = MabisGreenPrimary)
                                Icon(imageVector = Icons.Rounded.SwapHoriz, contentDescription = null, tint = MabisGreenPrimary, modifier = Modifier.size(11.dp))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

        // =========================================================================
        // 2. ARAMA ÇUBUĞU (SearchBar)
        // =========================================================================
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                placeholder = {
                    Text(
                        text = "Küpe no, hayvan adı veya ırk ara...",
                        fontSize = 12.5.sp,
                        color = TextTertiary
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Ara",
                        tint = TextTertiary,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0x33000000))
                            .border(0.5.dp, BorderSubtle, CircleShape)
                            .clickable { onOpenLocationModal() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Konum Filtresi",
                            tint = TextTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                },
                shape = RoundedCornerShape(26.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color(0xFF0F2224),
                    unfocusedContainerColor = Color(0xFF0F2224),
                    focusedBorderColor = MabisGreenPrimary,
                    unfocusedBorderColor = Color(0x3300E676),
                    focusedTextColor = TextPure,
                    unfocusedTextColor = TextPure
                ),
                singleLine = true
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // =========================================================================
        // 3. FERAH 2x2 HIZLI İŞLEM KARTLARI (Sıkışıklık giderildi, keskin Rounded ikonlar)
        // =========================================================================
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DashboardActionTile(
                    icon = Icons.Rounded.AddAPhoto,
                    accentColor = MabisGreenPrimary,
                    title = "Yeni Kayıt",
                    subtitle = "Burun iziyle kaydet",
                    onClick = { onNavigateToScan("register") },
                    modifier = Modifier.weight(1f)
                )
                DashboardActionTile(
                    icon = Icons.Rounded.QrCodeScanner,
                    accentColor = MabisCyanSecondary,
                    title = "Hayvan Sorgula",
                    subtitle = "Biyometrik kimlik ara",
                    onClick = { onNavigateToScan("identify") },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DashboardActionTile(
                    icon = Icons.Rounded.Map,
                    accentColor = Color(0xFF38BDF8),
                    title = "Sürü Haritası",
                    subtitle = "Konum & noktalar",
                    onClick = { onNavigateToTab(2) },
                    modifier = Modifier.weight(1f)
                )
                DashboardActionTile(
                    icon = if (!isGuestMode) Icons.Rounded.Assessment else Icons.Rounded.HealthAndSafety,
                    accentColor = Color(0xFFB388FF),
                    title = if (!isGuestMode) "Raporlar" else "Biyometrik Tara",
                    subtitle = if (!isGuestMode) "Sürü istatistikleri" else "Anlık kimlik tespiti",
                    onClick = { if (!isGuestMode) onNavigateToTab(3) else onNavigateToScan("identify") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // =========================================================================
        // 4. GENEL DURUM KARTI (Ferah 2x2 Gerçek Metrik Izgarası — Sıfır Mock Veri)
        // =========================================================================
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
            border = BorderStroke(1.dp, Color(0x3300E676))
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0x2600E676))
                                .border(1.dp, Color(0x5500E676), RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_ui_cattle),
                                contentDescription = null,
                                tint = MabisGreenPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Genel Durum",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )
                    }

                    if (!isGuestMode) {
                        Text(
                            text = "Tümünü Gör ›",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MabisGreenPrimary,
                            modifier = Modifier.clickable { onNavigateToTab(1) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DashboardStatTile(
                            icon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_ui_cattle),
                                    contentDescription = null,
                                    tint = MabisGreenPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            accentColor = MabisGreenPrimary,
                            label = "Toplam Büyükbaş",
                            value = "$totalAnimalsCount",
                            modifier = Modifier.weight(1f)
                        )
                        DashboardStatTile(
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = null,
                                    tint = Color(0xFF00E676),
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            accentColor = Color(0xFF00E676),
                            label = "Sağlıklı",
                            value = "$healthyCount",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DashboardStatTile(
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.LocalHospital,
                                    contentDescription = null,
                                    tint = Color(0xFFF59E0B),
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            accentColor = Color(0xFFF59E0B),
                            label = "Tedavide",
                            value = "$treatmentCount",
                            modifier = Modifier.weight(1f)
                        )
                        DashboardStatTile(
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = Color(0xFFEF4444),
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            accentColor = Color(0xFFEF4444),
                            label = "Karantina",
                            value = "$quarantineCount",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // =========================================================================
        // 5. SON KAYITLAR KARTI (Yalnızca Gerçek Kayıtlar veya Temiz Boş Durum)
        // =========================================================================
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
            border = BorderStroke(1.dp, Color(0x3300E676))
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0x2600E676))
                                .border(1.dp, Color(0x5500E676), RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_ui_cattle),
                                contentDescription = null,
                                tint = MabisGreenPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Son Kayıtlar",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )
                    }

                    if (!isGuestMode && recentActivities.isNotEmpty()) {
                        Text(
                            text = "Tümünü Gör ›",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MabisGreenPrimary,
                            modifier = Modifier.clickable { onNavigateToTab(1) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (recentActivities.isEmpty()) {
                    DashboardEmptyRecordsCard(
                        title = "Henüz kayıtlı büyükbaş yok",
                        subtitle = "Biyometrik burun deseni taraması yaparak ilk hayvanınızı sisteme kaydedebilirsiniz.",
                        actionText = if (isGuestMode) "Biyometrik Tarama Yap" else "İlk Kaydı Oluştur",
                        onActionClick = { onNavigateToScan(if (isGuestMode) "identify" else "register") }
                    )
                } else {
                    recentActivities.take(3).forEachIndexed { index, item ->
                        if (index > 0) Spacer(modifier = Modifier.height(8.dp))
                        RecentActivityCard(
                            item = item,
                            onClick = { onSelectAnimal(item) }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
}

/**
 * Ferah 2x2 Hızlı İşlem Kartı (Keskin Rounded vektör simgeli, okunaklı yatay düzen)
 */
@Composable
private fun DashboardActionTile(
    icon: ImageVector,
    accentColor: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .height(82.dp)
            .mabisTactilePress(pressedScale = 0.96f, onClick = onClick)
            .clip(RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.30f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accentColor.copy(alpha = 0.16f))
                    .border(1.dp, accentColor.copy(alpha = 0.38f), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 10.sp,
                    color = TextTertiary,
                    lineHeight = 12.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Ferah 2x2 Genel Durum Metrik Kutucuğu (Gerçek Veri)
 */
@Composable
private fun DashboardStatTile(
    icon: @Composable () -> Unit,
    accentColor: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF07191C))
            .border(0.8.dp, accentColor.copy(alpha = 0.24f), RoundedCornerShape(12.dp))
            .padding(horizontal = 11.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(accentColor.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = value,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPure
            )
            Text(
                text = label,
                fontSize = 10.5.sp,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Temiz Boş Durum Kartı (Yeni Hesaplar İçin)
 */
@Composable
private fun DashboardEmptyRecordsCard(
    title: String,
    subtitle: String,
    actionText: String,
    onActionClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF07191C))
            .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color(0x1E00E676))
                .border(1.dp, Color(0x4400E676), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.AddAPhoto,
                contentDescription = null,
                tint = MabisGreenPrimary,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = TextPure,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            fontSize = 11.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 15.5.sp
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = onActionClick,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MabisGreenPrimary.copy(alpha = 0.65f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MabisGreenPrimary)
        ) {
            Text(actionText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * 4'lü Hızlı İşlem Hap Butonu (Yeni Kayıt, Hayvan Sorgula, Sürü Haritası, Sağlık)
 */
@Composable
private fun ActionPillCard(
    iconResId: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .height(98.dp)
            .mabisTactilePress(pressedScale = 0.95f, onClick = onClick)
            .clip(RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2224)),
        border = BorderStroke(1.dp, Color(0x3D00E676))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Image(
                painter = painterResource(id = iconResId),
                contentDescription = title,
                modifier = Modifier.size(28.dp)
            )

            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = ">",
                        fontSize = 9.sp,
                        color = MabisGreenPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = subtitle,
                    fontSize = 8.5.sp,
                    color = TextTertiary,
                    lineHeight = 10.sp,
                    maxLines = 2
                )
            }
        }
    }
}

/**
 * Genel Durum Panelindeki 4 Sütundan Biri (Değişim İndikatörlü)
 */
@Composable
private fun GeneralStatusColumn(
    icon: @Composable () -> Unit,
    label: String,
    value: String,
    changeText: String,
    isPositiveChange: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(24.dp),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = value,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = TextPure
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = changeText,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (isPositiveChange) MabisGreenPrimary else Color(0xFFEF4444)
            )
        }
    }
}

/**
 * Son Kayıtlar Liste Kartı (Görselle Birebir: Fotoğraf, Küpe No, Durum Rozeti ve Tarih)
 */
@Composable
private fun RecentActivityCard(
    item: RecentActivityItem,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0D1E22)),
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Gerçek Hayvan Fotoğrafı (yoksa türüne uygun sade ikon)
            AnimalThumbnailImage(
                species = item.animalRecord?.species ?: AnimalRecord.SPECIES_CATTLE,
                localImagePath = item.animalRecord?.localImagePath,
                photoPaths = item.animalRecord?.photoPaths ?: emptyList(),
                contentDescription = item.title,
                sizeDp = 52.dp,
                cornerRadiusDp = 10.dp,
                borderColor = Color(0x3300E676)
            )

            Spacer(modifier = Modifier.width(10.dp))

            // Başlık, Irk & Küpe Bilgileri
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.subtitle,
                    fontSize = 10.5.sp,
                    color = TextSecondary,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Place,
                        contentDescription = null,
                        tint = MabisCyanSecondary,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = item.earTagSubtitle.ifEmpty { "Küpe No: ${item.identifier}" },
                        fontSize = 9.5.sp,
                        color = TextTertiary,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Sağ Taraf: Durum Rozeti, Tarih ve Ok İkonu
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.End) {
                    // Durum Rozeti (Sağlıklı, Tedavi Sürecinde, Karantina)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(item.statusColor.copy(alpha = 0.15f))
                            .border(1.dp, item.statusColor.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 7.dp, vertical = 2.5.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            val iconRes = when (item.statusText) {
                                "Sağlıklı" -> R.drawable.ic_ui_check
                                "Tedavi Sürecinde", "Tedavide" -> R.drawable.ic_ui_close
                                "Karantina" -> R.drawable.ic_ui_alert
                                else -> null
                            }
                            if (iconRes != null) {
                                Icon(painter = painterResource(iconRes), contentDescription = null, tint = item.statusColor, modifier = Modifier.size(10.dp))
                            } else {
                                Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(item.statusColor))
                            }
                            Text(
                                text = item.statusText,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = item.statusColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Tarih & Saat
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = null,
                            tint = TextTertiary,
                            modifier = Modifier.size(10.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = item.dateTime.ifEmpty { item.time },
                            fontSize = 9.sp,
                            color = TextTertiary,
                            textAlign = TextAlign.End,
                            lineHeight = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = TextTertiary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

private data class DashboardNavItem(
    val label: String,
    val vectorIcon: ImageVector? = null,
    val iconRes: Int? = null,
    val index: Int
)

/**
 * Tasarım Sistemindeki Glassmorphic 5 Sekmeli Alt Navigasyon Çubuğu (Hem Büyükbaş Hem Sokak)
 */
@Composable
fun MabisDashboardBottomNav(
    selectedIndex: Int,
    isStray: Boolean = false,
    isGuestMode: Boolean = false,
    onItemSelected: (Int) -> Unit
) {
    val allItems = listOf(
        DashboardNavItem("Ana", vectorIcon = Icons.Rounded.Home, index = 0),
        DashboardNavItem(
            label = "Kayıtlar",
            iconRes = if (isStray) R.drawable.ic_mabis_paw else R.drawable.ic_ui_cattle,
            index = 1
        ),
        DashboardNavItem("Harita", vectorIcon = Icons.Rounded.Map, index = 2),
        DashboardNavItem("Raporlar", vectorIcon = Icons.Rounded.Assessment, index = 3),
        DashboardNavItem("Profil", vectorIcon = Icons.Rounded.Person, index = 4)
    )

    val items = if (isGuestMode) {
        allItems.filter { it.index != 1 }
    } else {
        allItems
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xF5071618))
            .border(width = 1.dp, brush = MabisLiquidGlassBorderBrush, shape = RoundedCornerShape(0.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { navItem ->
                val isSelected = selectedIndex == navItem.index
                val itemColor by animateColorAsState(
                    targetValue = if (isSelected) MabisGreenPrimary else TextSecondary,
                    animationSpec = tween(durationMillis = 200),
                    label = "navItemColor"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.10f else 1.0f,
                    animationSpec = tween(durationMillis = 200),
                    label = "navIconScale"
                )
                val indicatorWidth by animateDpAsState(
                    targetValue = if (isSelected) 26.dp else 0.dp,
                    animationSpec = tween(durationMillis = 220),
                    label = "navIndicatorWidth"
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onItemSelected(navItem.index) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    if (navItem.vectorIcon != null) {
                        Icon(
                            imageVector = navItem.vectorIcon,
                            contentDescription = navItem.label,
                            tint = itemColor,
                            modifier = Modifier
                                .size(21.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                    } else if (navItem.iconRes != null) {
                        Icon(
                            painter = painterResource(navItem.iconRes),
                            contentDescription = navItem.label,
                            tint = itemColor,
                            modifier = Modifier
                                .size(21.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = navItem.label,
                        fontSize = 10.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = itemColor,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    if (indicatorWidth > 0.dp) {
                        Box(
                            modifier = Modifier
                                .width(indicatorWidth)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            MabisGreenPrimary.copy(alpha = 0.2f),
                                            MabisGreenPrimary,
                                            MabisGreenPrimary.copy(alpha = 0.2f)
                                        )
                                    )
                                )
                        )
                    } else {
                        Spacer(modifier = Modifier.height(2.5.dp))
                    }
                }
            }
        }
    }
}

// =========================================================================
// SOKAK HAYVANLARI ANA SAYFA BİLEŞENLERİ (Ferah 2x2 Düzen + Gerçek Veri)
// =========================================================================

@Composable
fun StrayDashboardMainContent(
    isGuestMode: Boolean = false,
    animals: List<AnimalRecord> = emptyList(),
    onNavigateToScan: (String) -> Unit,
    onOpenLocationModal: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenReportModal: () -> Unit,
    onNavigateToTab: (Int) -> Unit,
    onSelectAnimalRecord: (AnimalRecord) -> Unit,
    onOpenNotificationModal: () -> Unit = {}
) {
    val totalCount = animals.size
    val healthyCount = animals.count { it.healthStatus == AnimalRecord.HEALTHY }
    val treatmentCount = animals.count { it.healthStatus == AnimalRecord.SICK }
    val quarantineCount = animals.count { it.healthStatus == AnimalRecord.QUARANTINE }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MabisDarkBackground)
    ) {
        // Arka Plan Görseli Korunur
        Image(
            painter = painterResource(id = R.drawable.mabis_bireysel_bg),
            contentDescription = "MABIS Sokak Hayvanları Arka Planı",
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            contentScale = ContentScale.FillWidth
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(235.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 16.dp)
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { onOpenNotificationModal() }
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 10.dp, end = 14.dp)
                        .width(170.dp)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenLocationModal() }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 2. FERAH 2x2 HIZLI EYLEM KARTLARI (Keskin Rounded ikonlar)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DashboardActionTile(
                        icon = if (isGuestMode) Icons.Rounded.QrCodeScanner else Icons.Rounded.AddAPhoto,
                        accentColor = MabisGreenPrimary,
                        title = if (isGuestMode) "Hayvanı Tara" else "Yeni Kayıt",
                        subtitle = if (isGuestMode) "Biyometrik tarama" else "Sokak kaydı aç",
                        onClick = { onNavigateToScan(if (isGuestMode) "identify" else "register") },
                        modifier = Modifier.weight(1f)
                    )
                    DashboardActionTile(
                        icon = if (isGuestMode) Icons.Rounded.QrCodeScanner else Icons.Rounded.Search,
                        accentColor = MabisCyanSecondary,
                        title = if (isGuestMode) "Biyometrik Tara" else "Hayvan Ara",
                        subtitle = if (isGuestMode) "Anlık tespit yap" else "Kayıtlı dostları bul",
                        onClick = { if (isGuestMode) onNavigateToScan("identify") else onNavigateToTab(1) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DashboardActionTile(
                        icon = Icons.Rounded.Map,
                        accentColor = Color(0xFF38BDF8),
                        title = "Harita",
                        subtitle = "Sahadaki noktalar",
                        onClick = { onNavigateToTab(2) },
                        modifier = Modifier.weight(1f)
                    )
                    DashboardActionTile(
                        icon = Icons.Rounded.Assessment,
                        accentColor = Color(0xFFB388FF),
                        title = "Raporlar",
                        subtitle = "İstatistik & bildirim",
                        onClick = { onNavigateToTab(3) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3. GENEL DURUM KARTI (Ferah 2x2 Gerçek Metrikler — Sıfır Mock Veri)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
                border = BorderStroke(1.dp, Color(0xFF134E4A))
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0x2600E5FF)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Pets,
                                    contentDescription = null,
                                    tint = MabisCyanSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Genel Durum",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPure
                            )
                        }
                        if (!isGuestMode) {
                            Text(
                                text = "Tümünü Gör ›",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MabisCyanSecondary,
                                modifier = Modifier.clickable { onNavigateToTab(1) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DashboardStatTile(
                                icon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mabis_paw),
                                        contentDescription = null,
                                        tint = MabisGreenPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                accentColor = MabisGreenPrimary,
                                label = "Toplam Kayıt",
                                value = "$totalCount",
                                modifier = Modifier.weight(1f)
                            )
                            DashboardStatTile(
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Verified,
                                        contentDescription = null,
                                        tint = Color(0xFF00E676),
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                accentColor = Color(0xFF00E676),
                                label = "Sağlıklı",
                                value = "$healthyCount",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DashboardStatTile(
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalHospital,
                                        contentDescription = null,
                                        tint = Color(0xFF00E5FF),
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                accentColor = Color(0xFF00E5FF),
                                label = "Tedavide",
                                value = "$treatmentCount",
                                modifier = Modifier.weight(1f)
                            )
                            DashboardStatTile(
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                accentColor = Color(0xFFEF4444),
                                label = "Karantina",
                                value = "$quarantineCount",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 4. SON KAYITLAR KARTI (Yalnızca Gerçek Kayıtlar veya Boş Durum)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
                border = BorderStroke(1.dp, Color(0xFF134E4A))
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Pets,
                                contentDescription = null,
                                tint = MabisGreenPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Son Kayıtlar",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPure
                            )
                        }

                        if (!isGuestMode && animals.isNotEmpty()) {
                            Text(
                                text = "Tümünü Gör ›",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MabisCyanSecondary,
                                modifier = Modifier.clickable { onNavigateToTab(1) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (animals.isEmpty()) {
                        DashboardEmptyRecordsCard(
                            title = "Henüz sokak hayvanı kaydı yok",
                            subtitle = "Kedi yüzü veya köpek burun deseni tarayarak ilk kaydınızı oluşturabilirsiniz.",
                            actionText = if (isGuestMode) "Biyometrik Tarama Yap" else "İlk Kaydı Oluştur",
                            onActionClick = { onNavigateToScan(if (isGuestMode) "identify" else "register") }
                        )
                    } else {
                        animals.take(3).forEachIndexed { index, record ->
                            if (index > 0) Spacer(modifier = Modifier.height(8.dp))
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
                            val displaySpecies = when (record.species.lowercase()) {
                                AnimalRecord.SPECIES_CAT -> "Kedi"
                                AnimalRecord.SPECIES_DOG -> "Köpek"
                                else -> record.species
                            }
                            val displayName = record.name.ifBlank { record.animalId }
                            val displayDetails = listOfNotNull(
                                displaySpecies,
                                record.breed.takeIf { it.isNotBlank() },
                                record.age.takeIf { it.isNotBlank() }
                            ).joinToString("  •  ")
                            StrayRecentRecordRow(
                                item = StrayRecentRecordItem(
                                    id = displayName,
                                    species = displayDetails,
                                    gender = record.gender,
                                    age = record.age,
                                    location = record.barnName.ifBlank { record.lastSeenLocation.ifBlank { "Konum belirtilmedi" } },
                                    status = statusText,
                                    statusColor = statusColor,
                                    date = record.registrationDate,
                                    avatarRes = 0,
                                    animalRecord = record
                                ),
                                onClick = { onSelectAnimalRecord(record) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StrayActionCard(
    iconRes: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .height(118.dp)
            .mabisTactilePress(pressedScale = 0.95f, onClick = onClick)
            .clip(RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2426)),
        border = BorderStroke(1.dp, Color(0xFF134E4A))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Image(
                painter = painterResource(id = iconRes),
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .height(44.dp)
                    .fillMaxWidth()
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = title,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = ">",
                        fontSize = 9.5.sp,
                        color = MabisCyanSecondary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 8.sp,
                    color = TextTertiary,
                    textAlign = TextAlign.Center,
                    lineHeight = 10.sp,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun StrayOverviewColumn(
    @androidx.annotation.DrawableRes iconRes: Int,
    iconTint: Color = MabisGreenPrimary,
    label: String,
    value: String,
    trend: String,
    isPositive: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(painter = painterResource(iconRes), contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 9.sp,
            color = TextTertiary,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = value,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = TextPure
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = trend,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (isPositive) MabisGreenPrimary else Color(0xFFEF4444)
            )
        }
    }
}

@Composable
private fun StrayRecentRecordRow(
    item: StrayRecentRecordItem,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF091C1E))
            .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnimalThumbnailImage(
            species = item.animalRecord?.species ?: AnimalRecord.SPECIES_DOG,
            localImagePath = item.animalRecord?.localImagePath,
            photoPaths = item.animalRecord?.photoPaths ?: emptyList(),
            contentDescription = item.id,
            sizeDp = 48.dp,
            cornerRadiusDp = 10.dp,
            borderColor = BorderSubtle
        )

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.id,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = TextPure,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.species,
                fontSize = 10.sp,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painter = painterResource(R.drawable.ic_ui_pin), contentDescription = null, tint = TextTertiary, modifier = Modifier.size(10.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = item.location,
                    fontSize = 9.5.sp,
                    color = TextTertiary,
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(horizontalAlignment = Alignment.End) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(item.statusColor.copy(alpha = 0.15f))
                    .border(0.8.dp, item.statusColor.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 7.dp, vertical = 2.5.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(item.statusColor)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = item.status,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = item.statusColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painter = painterResource(R.drawable.ic_ui_calendar), contentDescription = null, tint = TextTertiary, modifier = Modifier.size(9.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = item.date,
                    fontSize = 9.5.sp,
                    color = TextTertiary
                )
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        Text(
            text = ">",
            fontSize = 13.sp,
            color = TextTertiary
        )
    }
}

private data class StrayRecentRecordItem(
    val id: String,
    val species: String,
    val gender: String,
    val age: String,
    val location: String,
    val status: String,
    val statusColor: Color,
    val date: String,
    val avatarRes: Int,
    val animalRecord: AnimalRecord? = null
)

/**
 * Raporlar & İstatistikler Sekmesi İçeriği
 */
