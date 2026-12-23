package com.zooid.app.screens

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
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import com.zooid.app.data.api.ApiUserNotificationItem
import com.zooid.app.data.api.NetworkResult
import com.zooid.app.data.api.ZooIdApiClient
import com.zooid.app.ui.components.NotificationCardItem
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


import com.zooid.app.ui.components.home.DashboardMainContent
import com.zooid.app.ui.components.home.GuestRosterRestrictedContent
import com.zooid.app.ui.components.home.MabisDashboardBottomNav
import com.zooid.app.ui.components.home.MapTabContent
import com.zooid.app.ui.components.home.ProfileTabContent
import com.zooid.app.ui.components.home.RecentActivityItem
import com.zooid.app.ui.components.home.ReportsTabContent
import com.zooid.app.ui.components.home.RosterTabContent
import com.zooid.app.ui.components.home.StrayDashboardMainContent

/**
 * ZooID (MABIS) - Resmi İşletme & Veteriner Ana Yönetim Ekranı (Enterprise Dashboard).
 *
 * Referans tasarım spesifikasyonuna %100 sadık:
 * - Üst hero görseli: Çiftlik, gölet, inekler illüstrasyonu ve karşılama.
 *   Arka plandaki yazıların ve logonun üzerine ek çizim yapılmaz;
 *   profil ve bildirim ziline dokunulabilmesi için şeffaf dokunma alanları yerleştirilmiştir.
 * - Glassmorphic arama çubuğu ve filtre butonu.
 * - 4'lü Hızlı İşlemler Grubu: Yeni Kayıt, Hayvan Sorgula, Sürü Haritası, Sağlık & Aşılar.
 * - Genel Durum Paneli: Toplam Büyükbaş, Sağlıklı, Tedavide, Karantina ve trend göstergeleri.
 * - Son Kayıtlar Listesi: Hayvan fotoğrafları, küpe no, durum rozetleri, tarih ve saat.
 * - Glassmorphic alt navigasyon çubuğu (Ana, Kayıtlar, Harita, Profil).
 */
@Composable
fun HomeScreen(
    selectedModeKey: String = "cattle",
    @Suppress("UNUSED_PARAMETER") species: String = AnimalRecord.SPECIES_CATTLE,
    isGuestMode: Boolean = false,
    onNavigateToScan: (mode: String, targetAnimalId: String?) -> Unit,
    onSwitchMode: () -> Unit,
    onLogout: () -> Unit = {}
) {
    val context = LocalContext.current
    val isStray = selectedModeKey == "stray"
    val animalRepository = remember { AnimalRepository.GetInstance(context) }
    val allAnimalsState by animalRepository.animalsFlow.collectAsState()

    val preferencesRepository = remember {
        (context.applicationContext as? ZooIdApplication)?.userPreferencesRepository
            ?: UserPreferencesRepository(context.userPreferencesDataStore)
    }
    val savedEmailState by preferencesRepository.userEmailFlow.collectAsState(initial = null)
    val savedUserIdState by preferencesRepository.userIdFlow.collectAsState(initial = null)
    val savedFullNameState by preferencesRepository.userFullNameFlow.collectAsState(initial = null)
    val savedBarnState by preferencesRepository.userBarnFlow.collectAsState(initial = "")
    val savedRoleState by preferencesRepository.userRoleFlow.collectAsState(initial = null)
    val isCorporateAccount = !isGuestMode && UserPreferencesRepository.IsCorporateRole(savedRoleState)

    // Aktif hesaba göre izole hayvan deposunu bağla (yeni hesaplar 0 kayıtla başlar)
    LaunchedEffect(savedEmailState, isGuestMode) {
        animalRepository.SetActiveAccountScope(if (isGuestMode) "guest_session" else savedEmailState)
    }

    val displayUserName = when {
        isGuestMode -> "Misafir Kullanıcı"
        !savedFullNameState.isNullOrBlank() -> savedFullNameState!!
        !savedEmailState.isNullOrBlank() -> savedEmailState!!.substringBefore("@")
            .replace(".", " ")
            .replace("_", " ")
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word -> word.replaceFirstChar { char -> char.uppercase() } }
        else -> "Kullanıcı"
    }

    val modeAnimals = remember(allAnimalsState, isStray) {
        if (isStray) {
            allAnimalsState.filter { it.species != AnimalRecord.SPECIES_CATTLE }
        } else {
            allAnimalsState.filter { it.species == AnimalRecord.SPECIES_CATTLE }
        }
    }

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedAnimalForDetail by remember { mutableStateOf<AnimalRecord?>(null) }
    var reportsRefreshNonce by remember { mutableIntStateOf(0) }

    // Modal Durumları
    var isLocationModalOpen by remember { mutableStateOf(false) }
    var isMunicipalReportModalOpen by remember { mutableStateOf(false) }
    var isNotificationCenterOpen by remember { mutableStateOf(false) }
    val notificationScope = rememberCoroutineScope()
    val apiClient = remember { ZooIdApiClient.GetInstance() }
    var serverNotifications by remember { mutableStateOf<List<ApiUserNotificationItem>>(emptyList()) }
    var unreadNotificationsCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(savedUserIdState, isGuestMode, selectedTabIndex) {
        if (isGuestMode || ZooIdApiClient.GetAuthToken() == null) {
            serverNotifications = emptyList()
            unreadNotificationsCount = 0
            return@LaunchedEffect
        }
        when (val notifRes = apiClient.GetUserNotifications()) {
            is NetworkResult.Success -> {
                serverNotifications = notifRes.data.notifications
                unreadNotificationsCount = notifRes.data.unreadCount
            }
            else -> {}
        }
    }

    var currentLocation by remember {
        mutableStateOf(
            GeoLocation(
                province = "Ankara",
                district = "Çankaya",
                neighborhood = "Merkez"
            )
        )
    }

    // Yalnızca gerçek kayıtlı hayvanlardan üretilen Son İşlemler listesi (sahte/mock kayıt yok)
    val recentActivities = remember(modeAnimals, isStray) {
        modeAnimals.take(5).map { record ->
            val statusColor = when (record.healthStatus) {
                AnimalRecord.SICK -> Color(0xFFF59E0B)
                AnimalRecord.QUARANTINE -> Color(0xFFEF4444)
                else -> MabisGreenPrimary
            }
            val statusLabel = when (record.healthStatus) {
                AnimalRecord.SICK -> "Tedavide"
                AnimalRecord.QUARANTINE -> "Karantina"
                else -> "Sağlıklı"
            }
            val subtitleParts = buildList {
                if (record.breed.isNotBlank()) add(record.breed)
                if (record.barnName.isNotBlank()) add(record.barnName)
            }.joinToString(" • ").ifBlank {
                if (isStray) "Sokak Hayvanı Kaydı" else "Büyükbaş Biyometrik Kaydı"
            }
            RecentActivityItem(
                id = record.animalId,
                title = if (record.name.isNotBlank()) "${record.name} (${record.animalId})" else record.animalId,
                identifier = record.animalId,
                subtitle = subtitleParts,
                statusText = statusLabel,
                statusColor = statusColor,
                time = record.registrationDate,
                thumbnailResId = 0,
                earTagSubtitle = if (isStray) "Künye: ${record.animalId}" else "Küpe No: ${record.animalId}",
                dateTime = record.registrationDate,
                animalRecord = record
            )
        }
    }

    // =========================================================================
    // DİYALOGLAR (Pasaport Modalı, Konum Modalı, İhbar Modalı, Bildirim Modalı)
    // =========================================================================

    // 1. Hayvan Pasaportu Detay Modalı
    selectedAnimalForDetail?.let { animal ->
        AnimalPassportDetailModal(
            animal = animal,
            isReadOnly = isGuestMode,
            onDismiss = { selectedAnimalForDetail = null },
            onVerifyClick = { animalId ->
                selectedAnimalForDetail = null
                onNavigateToScan("verify", animalId)
            },
            onUpdateStatus = { newStatus ->
                animalRepository.UpdateHealthStatus(animal.animalId, newStatus)
                val updatedWithStatus = (selectedAnimalForDetail ?: animal).copy(healthStatus = newStatus)
                selectedAnimalForDetail = updatedWithStatus
                if (!isGuestMode && ZooIdApiClient.GetAuthToken() != null) {
                    notificationScope.launch {
                        apiClient.UpdateAnimalMetadata(
                            animalId = updatedWithStatus.animalId,
                            species = updatedWithStatus.species,
                            metadataUpdates = updatedWithStatus.ToBackendMetadataUpdates(),
                            operatorId = savedUserIdState ?: "system"
                        )
                    }
                }
                Toast.makeText(context, "${animal.animalId} sağlık durumu güncellendi.", Toast.LENGTH_SHORT).show()
            },
            onAnimalUpdated = { updatedAnimal ->
                animalRepository.RegisterAnimal(updatedAnimal)
                selectedAnimalForDetail = updatedAnimal
                if (!isGuestMode && ZooIdApiClient.GetAuthToken() != null) {
                    notificationScope.launch {
                        apiClient.UpdateAnimalMetadata(
                            animalId = animal.animalId,
                            newAnimalId = updatedAnimal.animalId,
                            species = updatedAnimal.species,
                            metadataUpdates = updatedAnimal.ToBackendMetadataUpdates(),
                            operatorId = savedUserIdState ?: "system"
                        )
                    }
                }
            },
            onDeleteAnimal = { deletedId ->
                animalRepository.DeleteAnimal(deletedId)
                selectedAnimalForDetail = null
                Toast.makeText(context, "$deletedId kaydı sistemden silindi.", Toast.LENGTH_SHORT).show()
            },
            onFollowChanged = { reportsRefreshNonce += 1 }
        )
    }

    // 2. Konum Seçici Modalı
    if (isLocationModalOpen) {
        LocationSelectorModal(
            currentLocation = currentLocation,
            onLocationSelected = { newLocation ->
                currentLocation = newLocation
                isLocationModalOpen = false
                Toast.makeText(context, "Konum güncellendi: ${newLocation.toDisplayName()}", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { isLocationModalOpen = false }
        )
    }

    // 3. Belediyeye İhbar Modalı
    if (isMunicipalReportModalOpen) {
        MunicipalReportModal(
            initialSpecies = if (isStray) "dog" else "cattle",
            initialLocation = currentLocation,
            onDismiss = { isMunicipalReportModalOpen = false },
            onReportSubmitted = {
                isMunicipalReportModalOpen = false
                Toast.makeText(context, "İhbar bildirimi başarıyla iletildi.", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 4. Bildirim Merkezi Modalı (Hayvan Takip & Kurum Yanıtı Bildirimleri)
    val mappedNotificationCards = remember(serverNotifications) {
        serverNotifications.map { ntf ->
            val iconRes = when (ntf.category) {
                "animal_update" -> R.drawable.ic_mabis_paw
                "report_reply" -> R.drawable.ic_ui_mail
                else -> R.drawable.ic_ui_bell
            }
            NotificationCardItem(
                id = ntf.notificationId,
                category = ntf.category,
                iconRes = iconRes,
                title = ntf.title,
                description = ntf.message,
                time = ntf.createdAt.take(16),
                isUnread = !ntf.isRead,
                actionLabel = "Görüntüle"
            )
        }
    }
    NotificationCenterModal(
        isOpen = isNotificationCenterOpen,
        notifications = mappedNotificationCards,
        onDismiss = { isNotificationCenterOpen = false },
        onOpenInbox = {
            isNotificationCenterOpen = false
            selectedTabIndex = 4
        },
        onOpenSettings = {
            isNotificationCenterOpen = false
            selectedTabIndex = 4
        },
        onMarkAllRead = {
            notificationScope.launch {
                apiClient.MarkAllNotificationsRead()
                serverNotifications = serverNotifications.map { ntf -> ntf.copy(isRead = true) }
                unreadNotificationsCount = 0
            }
        }
    )

    // =========================================================================
    // ANA EKRAN GÖVDESİ (Scaffold + Glassmorphic BottomNav + Floating Scan FAB)
    // =========================================================================
    Scaffold(
        containerColor = MabisDarkBackground,
        floatingActionButton = {
            if (selectedTabIndex != 2) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MabisGreenPrimary,
                                    Color(0xFF00B0FF)
                                )
                            )
                        )
                        .border(1.5.dp, Color(0x66FFFFFF), RoundedCornerShape(24.dp))
                        .clickable {
                            onNavigateToScan("identify", null)
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_ui_camera),
                            contentDescription = "Biyometrik Tara",
                            tint = Color(0xFF031410),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Tara",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF031410)
                        )
                    }
                }
            }
        },
        floatingActionButtonPosition = androidx.compose.material3.FabPosition.End,
        bottomBar = {
            MabisDashboardBottomNav(
                selectedIndex = selectedTabIndex,
                isStray = isStray,
                isGuestMode = isGuestMode,
                onItemSelected = { index ->
                    selectedTabIndex = index
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MabisDarkBackground)
                .padding(innerPadding)
        ) {
            Crossfade(
                targetState = selectedTabIndex,
                animationSpec = tween(durationMillis = 220),
                label = "homeTabCrossfade"
            ) { currentTab ->
                when (currentTab) {
                0 -> {
                    // TAB 0: ANA DASHBOARD EKRANI
                    DashboardMainContent(
                        selectedModeKey = selectedModeKey,
                        isStray = isStray,
                        isGuestMode = isGuestMode,
                        userName = displayUserName,
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        animals = modeAnimals,
                        totalAnimalsCount = modeAnimals.size,
                        recentActivities = recentActivities,
                        currentLocation = currentLocation,
                        onNavigateToScan = { mode ->
                            if (isGuestMode && mode == "register") {
                                Toast.makeText(
                                    context,
                                    "Misafir modunda sadece tarama ve bilgi görüntüleme yapılabilir. Yeni kayıt için lütfen giriş yapınız.",
                                    Toast.LENGTH_LONG
                                ).show()
                            } else {
                                onNavigateToScan(mode, null)
                            }
                        },
                        onOpenLocationModal = { isLocationModalOpen = true },
                        onOpenReportModal = { isMunicipalReportModalOpen = true },
                        onSelectAnimal = { activityItem ->
                            val record = activityItem.animalRecord
                                ?: modeAnimals.firstOrNull { it.animalId == activityItem.identifier }
                            if (record != null) {
                                selectedAnimalForDetail = record
                            }
                        },
                        onSwitchMode = onSwitchMode,
                        onNavigateToTab = { selectedTabIndex = it },
                        onSelectAnimalRecord = { record ->
                            selectedAnimalForDetail = record
                        },
                        onOpenNotificationModal = { isNotificationCenterOpen = true }
                    )
                }
                1 -> {
                    // TAB 1: KAYITLAR & PASAPORTLAR LİSTESİ (Misafir modunda kilitli)
                    if (isGuestMode) {
                        GuestRosterRestrictedContent(
                            onNavigateToLogin = onLogout,
                            onNewScan = { onNavigateToScan("identify", null) }
                        )
                    } else {
                        RosterTabContent(
                            allAnimals = allAnimalsState,
                            isStray = isStray,
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it },
                            onAnimalClick = { selectedAnimalForDetail = it },
                            onNewScan = { onNavigateToScan("identify", null) },
                            onNavigateToTab = { selectedTabIndex = it },
                            onOpenNotificationModal = { isNotificationCenterOpen = true },
                            followRefreshNonce = reportsRefreshNonce,
                            onFollowChanged = { reportsRefreshNonce += 1 }
                        )
                    }
                }
                2 -> {
                    // TAB 2: HARİTA & KONUM GÖRÜNÜMÜ
                    MapTabContent(
                        currentLocation = currentLocation,
                        isStray = isStray,
                        isCorporateAccount = isCorporateAccount,
                        isGuestMode = isGuestMode,
                        userRegisteredAnimals = allAnimalsState,
                        currentUserId = savedUserIdState,
                        onOpenLocationModal = { isLocationModalOpen = true },
                        onOpenReportModal = { isMunicipalReportModalOpen = true },
                        onLocationUpdated = { newLoc -> currentLocation = newLoc },
                        onMapPointCreated = { reportsRefreshNonce += 1 }
                    )
                }
                3 -> {
                    // TAB 3: RAPORLAR (Hem Büyükbaş Hem Sokak İçin Bağımsız Sekme)
                    ReportsTabContent(
                        isStray = isStray,
                        isCorporateAccount = isCorporateAccount,
                        userAnimals = modeAnimals,
                        facilityName = savedBarnState,
                        currentLocation = currentLocation,
                        refreshNonce = reportsRefreshNonce,
                        onOpenReportModal = { isMunicipalReportModalOpen = true },
                        onStartScan = { onNavigateToScan("register", null) },
                        onSelectAnimalRecord = { record -> selectedAnimalForDetail = record },
                        onFollowChanged = { reportsRefreshNonce += 1 }
                    )
                }
                4 -> {
                    // TAB 4: PROFİL & HESAP YÖNETİMİ
                    ProfileTabContent(
                        selectedModeKey = selectedModeKey,
                        isStray = isStray,
                        isGuestMode = isGuestMode,
                        isCorporateAccount = isCorporateAccount,
                        savedUserId = savedUserIdState,
                        savedEmail = savedEmailState,
                        savedFullName = savedFullNameState,
                        savedBarnName = savedBarnState,
                        displayUserName = displayUserName,
                        registeredAnimalsCount = modeAnimals.size,
                        unreadNotificationCount = unreadNotificationsCount,
                        onOpenNotificationsCenter = { isNotificationCenterOpen = true },
                        onSwitchMode = onSwitchMode,
                        onLogout = onLogout,
                        onNavigateToRoster = { selectedTabIndex = 1 },
                        onNavigateToReports = { selectedTabIndex = 3 }
                    )
                }
            }
            }
        }
    }
}

