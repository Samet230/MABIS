package com.zooid.app.ui.components.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.Manifest
import android.content.pm.PackageManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebSettings
import android.widget.Toast
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import com.zooid.app.data.image.ImageProcessingHelpers
import com.zooid.app.data.image.RememberScaledImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
 * 4. Sekme: Profil & Hesap Yönetimi (Kurumsal & Bireysel)
 */
@Composable
fun ProfileTabContent(
    @Suppress("UNUSED_PARAMETER") selectedModeKey: String,
    isStray: Boolean,
    isGuestMode: Boolean = false,
    isCorporateAccount: Boolean = false,
    savedUserId: String? = null,
    savedEmail: String? = null,
    savedFullName: String? = null,
    savedBarnName: String? = null,
    @Suppress("UNUSED_PARAMETER") displayUserName: String = "Kullanıcı",
    registeredAnimalsCount: Int = 0,
    unreadNotificationCount: Int = 0,
    onOpenNotificationsCenter: () -> Unit = {},
    onSwitchMode: () -> Unit,
    onLogout: () -> Unit,
    onNavigateToRoster: () -> Unit = {},
    onNavigateToReports: () -> Unit = {}
) {
    val effectiveIsCorporate = if (isGuestMode) false else isCorporateAccount
    val coroutineScope = rememberCoroutineScope()
    val apiClient = remember { com.zooid.app.data.api.ZooIdApiClient.GetInstance() }

    val effectiveUserId = when {
        isGuestMode -> "MISAFIR"
        !savedUserId.isNullOrBlank() -> savedUserId
        else -> com.zooid.app.data.api.ZooIdApiClient.GenerateNumericFallbackUserId(savedEmail ?: "local")
    }
    val effectiveInstitutionName = savedBarnName?.takeIf {
        it.isNotBlank() && it != "Yeşil Vadi Damızlık Ahırı - AHIR-1042"
    } ?: if (isStray) "Kurumsal Saha Hesabı" else "Kurumsal Çiftlik Hesabı"

    // Ekip Davetiye Yönetimi Durumları (Temiz başlangıç: sahte davetiye yok)
    var isInviteModalOpen by remember { mutableStateOf(false) }
    var isInboxModalOpen by remember { mutableStateOf(false) }
    var sentInvitations by remember(effectiveUserId) { mutableStateOf<List<ApiInvitationItem>>(emptyList()) }
    var inboxInvitations by remember(effectiveUserId) { mutableStateOf<List<ApiInvitationItem>>(emptyList()) }

    // Backend API'den Yalnızca Gerçek Davetiyeleri Senkronize Et
    androidx.compose.runtime.LaunchedEffect(effectiveUserId, effectiveIsCorporate, isGuestMode) {
        if (isGuestMode) return@LaunchedEffect
        coroutineScope.launch {
            if (effectiveIsCorporate) {
                when (val sentRes = apiClient.GetSentInvitations(effectiveUserId)) {
                    is com.zooid.app.data.api.NetworkResult.Success -> {
                        sentInvitations = sentRes.data
                    }
                    else -> {}
                }
            } else {
                when (val inboxRes = apiClient.GetInboxInvitations(effectiveUserId)) {
                    is com.zooid.app.data.api.NetworkResult.Success -> {
                        inboxInvitations = inboxRes.data
                    }
                    else -> {}
                }
            }
        }
    }

    val handleInvitationSent: (ApiInvitationItem) -> Unit = { newInv ->
        sentInvitations = listOf(newInv) + sentInvitations
        if (newInv.recipientUserId.replace("#", "").equals(effectiveUserId, ignoreCase = true)) {
            inboxInvitations = listOf(newInv) + inboxInvitations
        }
    }

    val handleInvitationStatusChanged: (String, String) -> Unit = { invId, newStatus ->
        inboxInvitations = inboxInvitations.map {
            if (it.id == invId) it.copy(status = newStatus, respondedAt = "Şimdi") else it
        }
        sentInvitations = sentInvitations.map {
            if (it.id == invId) it.copy(status = newStatus, respondedAt = "Şimdi") else it
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MabisDarkBackground)
    ) {
        // Hesap rolüne göre kilitli profil görünümü (kurumsal <-> bireysel geçiş gösterilmez)
        if (effectiveIsCorporate) {
            CorporateProfileView(
                isStray = isStray,
                savedUserId = effectiveUserId,
                savedBarnName = savedBarnName,
                savedEmail = savedEmail,
                registeredAnimalsCount = registeredAnimalsCount,
                sentInvitationsCount = sentInvitations.size,
                onOpenInviteModal = { isInviteModalOpen = true },
                onSwitchMode = onSwitchMode,
                onLogout = onLogout
            )
        } else {
            val pendingCount = inboxInvitations.count { it.status == "pending" }
            IndividualProfileView(
                isGuestMode = isGuestMode,
                savedUserId = effectiveUserId,
                savedEmail = savedEmail,
                savedFullName = savedFullName,
                pendingInboxCount = pendingCount,
                unreadNotificationCount = unreadNotificationCount,
                onOpenInboxModal = { isInboxModalOpen = true },
                onOpenNotificationsCenter = onOpenNotificationsCenter,
                onLogout = onLogout
            )
        }
    }

    // 1. Kurumsal Ekip Davetiye Gönderme Modalı
    InviteUserModal(
        isOpen = isInviteModalOpen,
        onDismissRequest = { isInviteModalOpen = false },
        institutionId = effectiveUserId,
        institutionName = effectiveInstitutionName,
        isStray = isStray,
        sentInvitationsList = sentInvitations,
        onInvitationSent = handleInvitationSent
    )

    // 2. Bireysel Kullanıcı Davet Gelen Kutusu Modalı
    InvitationInboxModal(
        isOpen = isInboxModalOpen,
        onDismissRequest = { isInboxModalOpen = false },
        userId = effectiveUserId,
        inboxInvitations = inboxInvitations,
        onInvitationStatusChanged = handleInvitationStatusChanged
    )
}

/**
 * Üst Sekme: Kurumsal ve Bireysel Profil Geçiş Barı
 */
@Composable
private fun ProfileTypeToggleBar(
    isCorporate: Boolean,
    isGuestMode: Boolean = false,
    onSelectType: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF041E22))
            .border(1.dp, Color(0x3300E676), RoundedCornerShape(24.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Kurumsal Hesap Butonu
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(if (isCorporate) MabisGreenPrimary else Color.Transparent)
                .clickable { onSelectType(true) }
                .padding(vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_ui_building),
                    contentDescription = null,
                    tint = if (isCorporate) Color(0xFF002228) else if (isGuestMode) TextTertiary else TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isGuestMode) "Kurumsal (Kilitli)" else "Kurumsal Hesap",
                    fontSize = 11.5.sp,
                    fontWeight = if (isCorporate) FontWeight.Bold else FontWeight.Medium,
                    color = if (isCorporate) Color(0xFF002228) else if (isGuestMode) TextTertiary else TextSecondary
                )
            }
        }

        // Bireysel Kullanıcı Butonu
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(if (!isCorporate) MabisGreenPrimary else Color.Transparent)
                .clickable { onSelectType(false) }
                .padding(vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_ui_user),
                    contentDescription = null,
                    tint = if (!isCorporate) Color(0xFF002228) else TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Bireysel Kullanıcı",
                    fontSize = 11.5.sp,
                    fontWeight = if (!isCorporate) FontWeight.Bold else FontWeight.Medium,
                    color = if (!isCorporate) Color(0xFF002228) else TextSecondary
                )
            }
        }
    }
}


/**
 * 1. Görünüm: Kurumsal Hesap Profili (Belediye / Çiftlik Yönetimi)
 * - Sokak hayvanları modunda arka plan yatay çevrilmiş köpek-kedi görseli (mabis_profile_stray_hero)
 * - Büyükbaş modunda inek görseli (mabis_profile_cattle_hero)
 */
@Composable
private fun CorporateProfileView(
    isStray: Boolean,
    savedUserId: String = "FAC-LOCAL",
    savedBarnName: String? = null,
    savedEmail: String? = null,
    registeredAnimalsCount: Int = 0,
    sentInvitationsCount: Int = 0,
    onOpenInviteModal: () -> Unit = {},
    onSwitchMode: () -> Unit,
    onLogout: () -> Unit
) {
    var isEditFacilityOpen by remember { mutableStateOf(false) }
    var isFacilityContactOpen by remember { mutableStateOf(false) }
    var isOperationsOpen by remember { mutableStateOf(false) }
    var operationsInitialTab by remember { mutableStateOf(0) }
    var isSecurityOpen by remember { mutableStateOf(false) }
    var isNotificationsOpen by remember { mutableStateOf(false) }
    var isHelpOpen by remember { mutableStateOf(false) }

    val scopedEmblemFileName = remember(savedUserId, savedEmail) {
        BuildScopedAvatarFileName(
            prefix = "corp_avatar",
            savedUserId = savedUserId,
            savedEmail = savedEmail,
            isGuestMode = false
        )
    }
    val emblemController = RememberSavedProfileImageController(
        fileName = scopedEmblemFileName,
        successToastText = "Kurum logosu başarıyla güncellendi.",
        resetToastText = "Kurum logosu varsayılana sıfırlandı.",
        maxDimensionPx = 512,
    )
    var isChangeEmblemModalOpen by remember { mutableStateOf(false) }
    val copyContext = LocalContext.current
    val pureCorporateNumericId = remember(savedUserId, savedEmail) {
        FormatPureNumericUserId(savedUserId, savedEmail ?: "")
    }

    val defaultFacilityName = when {
        !savedBarnName.isNullOrBlank() && savedBarnName != "Yeşil Vadi Damızlık Ahırı - AHIR-1042" -> savedBarnName
        isStray -> "Kurumsal Saha Hesabı"
        else -> "Kurumsal Çiftlik Hesabı"
    }
    val defaultEmail = savedEmail?.takeIf { it.isNotBlank() } ?: "Belirtilmedi"

    var facilityName by remember(savedBarnName, isStray) { mutableStateOf(defaultFacilityName) }
    var province by remember { mutableStateOf("Belirtilmedi") }
    var district by remember { mutableStateOf("Merkez") }
    var taxNumber by remember { mutableStateOf("Belirtilmedi") }
    var description by remember {
        mutableStateOf(
            if (isStray) "Sokak hayvanları biyometrik kimliklendirme ve saha takip hesabı."
            else "Büyükbaş biyometrik burun deseni tescil ve sürü yönetim hesabı."
        )
    }
    var phone by remember { mutableStateOf("Belirtilmedi") }
    var email by remember(savedEmail, isStray) { mutableStateOf(defaultEmail) }
    var address by remember { mutableStateOf("Belirtilmedi") }
    var workingHours by remember { mutableStateOf("Hafta içi 08:30 - 17:30") }
    var facilityLatitude by remember { mutableStateOf<Double?>(null) }
    var facilityLongitude by remember { mutableStateOf<Double?>(null) }
    var pendingLocationRequest by remember { mutableStateOf<com.zooid.app.data.api.ApiFacilityLocationChangeRequest?>(null) }
    var isLocationChangeModalOpen by remember { mutableStateOf(false) }
    var isFacilityMapVisible by remember { mutableStateOf(true) }
    var isUpdatingMapVisibility by remember { mutableStateOf(false) }

    val effectiveFacilityId = remember(savedUserId) {
        if (savedUserId == "usr_default_vet" || savedUserId == "USR-104928") {
            "FAC-1042"
        } else {
            "FAC-${savedUserId.removePrefix("FAC-")}"
        }
    }

    LaunchedEffect(effectiveFacilityId) {
        val facilityClient = com.zooid.app.data.api.ZooIdApiClient.GetInstance()
        if (com.zooid.app.data.api.ZooIdApiClient.GetAuthToken() == null) return@LaunchedEffect
        when (val facilityResult = facilityClient.GetFacilityInfo(effectiveFacilityId)) {
            is com.zooid.app.data.api.NetworkResult.Success -> {
                val info = facilityResult.data
                if (info.facilityName.isNotBlank()) facilityName = info.facilityName
                if (info.province.isNotBlank()) province = info.province
                if (info.district.isNotBlank()) district = info.district
                if (!info.taxOrLicenseNumber.isNullOrBlank()) taxNumber = info.taxOrLicenseNumber
                if (!info.description.isNullOrBlank()) description = info.description
                if (!info.phone.isNullOrBlank()) phone = info.phone
                if (!info.email.isNullOrBlank()) email = info.email
                if (!info.address.isNullOrBlank()) address = info.address
                if (!info.workingHours.isNullOrBlank()) workingHours = info.workingHours
                facilityLatitude = info.latitude
                facilityLongitude = info.longitude
                pendingLocationRequest = info.pendingLocationRequest
                isFacilityMapVisible = info.isMapVisible
            }
            else -> Unit
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MabisDarkBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 20.dp)
        ) {
            // 1. Üst Hero Banner (İnek veya Köpek-Kedi Temalı Kurumsal Banner)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isStray) 170.dp else 160.dp)
                    .clipToBounds()
            ) {
                Image(
                    painter = painterResource(
                        id = if (isStray) R.drawable.mabis_profile_stray_bg else R.drawable.mabis_profile_cattle_bg
                    ),
                    contentDescription = if (isStray) "Sokak Hayvanları Kurumsal Profil" else "Büyükbaş Kurumsal Profil",
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                )

                // Alt Kısım Yumuşak Geçiş Gradyanı
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(35.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0x66001E22), Color(0xDD001E22))
                            )
                        )
                )

                // Sağ üstte çalışma modu değiştirici hızlı etiket
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 12.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xCC002228))
                        .border(1.dp, MabisCyanSecondary.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                        .clickable { onSwitchMode() }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(id = if (isStray) R.drawable.ic_mabis_paw else R.drawable.ic_ui_cattle),
                            contentDescription = null,
                            tint = MabisCyanSecondary,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isStray) "Sokak" else "Büyükbaş",
                            fontSize = 11.sp,
                            color = MabisCyanSecondary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            painter = painterResource(id = R.drawable.ic_ui_refresh),
                            contentDescription = null,
                            tint = MabisCyanSecondary,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }

        // 2. Kurum Bilgi Kartı (Belediye amblemi, onay rozeti, başlık, düzenle butonu)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .offset(y = (-16).dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF012227)),
            border = BorderStroke(1.dp, Color(0x3300E676))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Belediye Amblemi + Onay Rozeti
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clickable { isChangeEmblemModalOpen = true }
                    ) {
                        val currentEmblem = emblemController.imageBitmap
                        if (currentEmblem != null) {
                            Image(
                                bitmap = currentEmblem,
                                contentDescription = "Belediye Amblemi",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, MabisGreenPrimary, CircleShape)
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.ic_default_faceless_avatar),
                                contentDescription = "Varsayılan Kurum Profili",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, MabisGreenPrimary, CircleShape)
                            )
                        }
                        // Kamera İkonu (Sağ alt)
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(MabisGreenPrimary)
                                .border(1.5.dp, Color(0xFF012227), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_ui_camera),
                                contentDescription = "Logoyu Değiştir",
                                tint = Color(0xFF012227),
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    // Kurum Adı ve Detayları
                    Column(modifier = Modifier.weight(1f)) {
                        // "Kurumsal Hesap" Rozeti
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x2200E5FF))
                                .border(1.dp, Color(0x5500E5FF), RoundedCornerShape(12.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Kurumsal Hesap",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MabisCyanSecondary
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = facilityName,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_ui_pin),
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "$district / $province",
                                fontSize = 11.5.sp,
                                color = TextSecondary
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF061B20))
                                .border(0.8.dp, BorderSubtle, RoundedCornerShape(8.dp))
                                .clickable {
                                    val clipboardManager = copyContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboardManager.setPrimaryClip(ClipData.newPlainText("Kullanıcı ID", pureCorporateNumericId))
                                    Toast.makeText(copyContext, "Kullanıcı ID kopyalandı: $pureCorporateNumericId", Toast.LENGTH_SHORT).show()
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "ID: $pureCorporateNumericId",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MabisGreenPrimary,
                                maxLines = 1
                            )
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Kullanıcı ID Kopyala",
                                tint = MabisCyanSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    // "Bilgileri Düzenle" Butonu
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, Color(0x4400E5FF), RoundedCornerShape(16.dp))
                            .background(Color(0x1500E5FF))
                            .clickable {
                                isEditFacilityOpen = true
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_ui_edit),
                                contentDescription = null,
                                tint = MabisCyanSecondary,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Bilgileri Düzenle",
                                fontSize = 10.sp,
                                color = MabisCyanSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = description,
                    fontSize = 11.5.sp,
                    color = TextSecondary
                )
            }
        }

        // 2b. Kurumsal Harita Görünürlüğü & Bildirim Alımı Kartı
        val visibilityContext = LocalContext.current
        val visibilityScope = rememberCoroutineScope()
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .offset(y = (-8).dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF012227)),
            border = BorderStroke(
                1.dp,
                if (isFacilityMapVisible) MabisGreenPrimary.copy(alpha = 0.45f) else BorderSubtle
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isFacilityMapVisible) MabisGreenPrimary.copy(alpha = 0.16f)
                                else Color(0x2294A3B8)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = if (isFacilityMapVisible) MabisGreenPrimary else TextTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Haritada Görünür Ol",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )
                        Text(
                            text = if (isFacilityMapVisible) {
                                "Diğer kullanıcılar konumunuzu görür ve 10 km içinden bildirim gönderebilir."
                            } else {
                                "Konumunuz gizlidir; diğer hesaplar sizi göremez ve bildirim gönderemez."
                            },
                            fontSize = 10.sp,
                            color = TextSecondary,
                            lineHeight = 13.5.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = isFacilityMapVisible,
                    enabled = !isUpdatingMapVisibility,
                    onCheckedChange = { newVisibility ->
                        val previousValue = isFacilityMapVisible
                        isFacilityMapVisible = newVisibility
                        isUpdatingMapVisibility = true
                        visibilityScope.launch {
                            val visibilityClient = com.zooid.app.data.api.ZooIdApiClient.GetInstance()
                            when (val res = visibilityClient.UpdateFacilityMapVisibility(effectiveFacilityId, newVisibility)) {
                                is com.zooid.app.data.api.NetworkResult.Success -> {
                                    isFacilityMapVisible = res.data.isMapVisible
                                    Toast.makeText(visibilityContext, res.data.message, Toast.LENGTH_SHORT).show()
                                }
                                is com.zooid.app.data.api.NetworkResult.Error -> {
                                    isFacilityMapVisible = previousValue
                                    Toast.makeText(visibilityContext, res.errorMessage, Toast.LENGTH_LONG).show()
                                }
                                is com.zooid.app.data.api.NetworkResult.Failure -> {
                                    isFacilityMapVisible = previousValue
                                    Toast.makeText(visibilityContext, "Sunucuya erişilemedi; ayar güncellenemedi.", Toast.LENGTH_SHORT).show()
                                }
                            }
                            isUpdatingMapVisibility = false
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF031410),
                        checkedTrackColor = MabisGreenPrimary,
                        uncheckedThumbColor = TextSecondary,
                        uncheckedTrackColor = Color(0xFF0A2A2E)
                    )
                )
            }
        }

        // 2c. Kurumsal Konum & Adres (Root Onaylı Değişiklik) Kartı
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 10.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF012227)),
            border = BorderStroke(
                1.dp,
                if (pendingLocationRequest?.status == "pending_admin_approval") Color(0x88F59E0B) else BorderSubtle
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Konum & Açık Adres",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure
                    )
                    val reqStatus = pendingLocationRequest?.status
                    if (!reqStatus.isNullOrBlank()) {
                        val (badgeText, badgeColor) = when (reqStatus) {
                            "pending_admin_approval" -> "Root Onayı Bekliyor" to Color(0xFFF59E0B)
                            "approved" -> "Son Talep Onaylandı" to MabisGreenPrimary
                            else -> "Son Talep Reddedildi" to Color(0xFFEF4444)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(badgeColor.copy(alpha = 0.16f))
                                .border(0.8.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = badgeText,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor
                            )
                        }
                    }
                }
                Text(
                    text = address.ifBlank { "$district / $province" },
                    fontSize = 11.sp,
                    color = TextSecondary,
                    lineHeight = 14.5.sp
                )
                Text(
                    text = if (facilityLatitude != null && facilityLongitude != null) {
                        String.format(java.util.Locale.US, "Onaylı Pin: %.5f, %.5f", facilityLatitude, facilityLongitude)
                    } else {
                        "Onaylı harita pini henüz belirlenmedi."
                    },
                    fontSize = 10.sp,
                    color = if (facilityLatitude != null) MabisGreenPrimary else TextTertiary
                )
                if (!pendingLocationRequest?.adminResponseNote.isNullOrBlank()) {
                    Text(
                        text = "Root Notu: ${pendingLocationRequest?.adminResponseNote}",
                        fontSize = 10.sp,
                        color = MabisCyanSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MabisCyanSecondary.copy(alpha = 0.14f))
                        .border(1.dp, MabisCyanSecondary.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .clickable { isLocationChangeModalOpen = true }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Haritadan Konum & Adres Değişikliği Talep Et",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MabisCyanSecondary
                    )
                }
            }
        }

        // 3. Ferah 2x2 Gerçek İstatistik Kartları (Sıkışık 4'lü satır yerine 2x2 ızgara)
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
                CorporateStatPillCard(
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.TaskAlt,
                            contentDescription = null,
                            tint = MabisCyanSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    },
                    title = "Aktif İşlemler",
                    value = "0 İşlem",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        operationsInitialTab = 0
                        isOperationsOpen = true
                    }
                )

                CorporateStatPillCard(
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.HealthAndSafety,
                            contentDescription = null,
                            tint = MabisGreenPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                    },
                    title = "Sağlık Kayıtları",
                    value = "$registeredAnimalsCount Hayvan",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        operationsInitialTab = 1
                        isOperationsOpen = true
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 4. Kurumsal Menü Kartları
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CorporateMenuItemCard(
                iconRes = R.drawable.ic_ui_mail,
                title = "Ekip Davetleri & Yetkililer",
                subtitle = if (sentInvitationsCount > 0) {
                    "$sentInvitationsCount gönderilen davet • Ekip ve yetkili yönetimi"
                } else {
                    "Bireysel hesapların ID'lerini aratarak ekibe davet gönderin."
                },
                onClick = onOpenInviteModal
            )

            CorporateMenuItemCard(
                iconRes = R.drawable.ic_ui_building,
                title = "Kurum Bilgileri",
                subtitle = "Kurum bilgilerinizi görüntüleyin ve düzenleyin.",
                onClick = { isEditFacilityOpen = true }
            )

            CorporateMenuItemCard(
                iconRes = R.drawable.ic_ui_pin,
                title = "Adres & İletişim",
                subtitle = "Adres ve iletişim bilgilerinizi yönetin.",
                onClick = { isFacilityContactOpen = true }
            )

            CorporateMenuItemCard(
                iconRes = R.drawable.ic_mabis_shield_check,
                title = "Güvenlik",
                subtitle = "Şifre ve güvenlik ayarlarınızı düzenleyin.",
                onClick = { isSecurityOpen = true }
            )

            CorporateMenuItemCard(
                iconRes = R.drawable.ic_ui_bell,
                title = "Bildirim Tercihleri",
                subtitle = "Hangi bildirimleri almak istediğinizi belirleyin.",
                onClick = { isNotificationsOpen = true }
            )

            CorporateMenuItemCard(
                iconRes = R.drawable.ic_ui_headset,
                title = "Yardım & Destek",
                subtitle = "Sık sorulan sorular ve destek hizmetleri.",
                onClick = { isHelpOpen = true }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 5. Kırmızı Hatlı "Hesaptan Çıkış Yap" Butonu
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(24.dp))
                .border(1.2.dp, Color(0xFFEF4444).copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                .background(Color(0x1CEF4444))
                .clickable { onLogout() }
                .padding(vertical = 13.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_ui_logout),
                    contentDescription = null,
                    tint = Color(0xFFEF4444),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Hesaptan Çıkış Yap",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFEF4444)
                )
            }
        }
    }
}

    // Modal Pencereleri
    EditFacilityModal(
        isOpen = isEditFacilityOpen,
        onDismiss = { isEditFacilityOpen = false },
        facilityId = effectiveFacilityId,
        initialFacilityName = facilityName,
        initialProvince = province,
        initialDistrict = district,
        initialTaxNumber = taxNumber,
        initialDescription = description,
        initialIsMapVisible = isFacilityMapVisible,
        onSaveSuccess = { newName, newProv, newDist, newTax, newDesc ->
            facilityName = newName
            province = newProv
            district = newDist
            taxNumber = newTax
            description = newDesc
        },
        onMapVisibilityUpdated = { updatedVisible ->
            isFacilityMapVisible = updatedVisible
        }
    )

    FacilityContactModal(
        isOpen = isFacilityContactOpen,
        onDismiss = { isFacilityContactOpen = false },
        facilityId = effectiveFacilityId,
        initialPhone = phone,
        initialEmail = email,
        initialAddress = address,
        initialWorkingHours = workingHours,
        onSaveSuccess = { newPhone, newEmail, newAddress, newHours ->
            phone = newPhone
            email = newEmail
            address = newAddress
            workingHours = newHours
        }
    )

    com.zooid.app.ui.components.FacilityLocationChangeModal(
        isOpen = isLocationChangeModalOpen,
        onDismiss = { isLocationChangeModalOpen = false },
        facilityId = effectiveFacilityId,
        currentProvince = province,
        currentDistrict = district,
        currentAddress = address,
        currentLatitude = facilityLatitude,
        currentLongitude = facilityLongitude,
        onRequestSubmitted = { submittedReq ->
            pendingLocationRequest = submittedReq
        }
    )

    OperationsSummaryModal(
        isOpen = isOperationsOpen,
        onDismiss = { isOperationsOpen = false },
        initialTab = operationsInitialTab
    )

    SecuritySettingsModal(
        isOpen = isSecurityOpen,
        onDismiss = { isSecurityOpen = false },
        userId = savedUserId
    )

    NotificationSettingsModal(
        isOpen = isNotificationsOpen,
        onDismiss = { isNotificationsOpen = false },
        userId = savedUserId
    )

    HelpSupportModal(
        isOpen = isHelpOpen,
        onDismiss = { isHelpOpen = false },
        userId = savedUserId,
        userEmail = email
    )

    ChangeProfilePhotoModal(
        isOpen = isChangeEmblemModalOpen,
        onDismiss = { isChangeEmblemModalOpen = false },
        title = "Kurum Logosunu Değiştir",
        subtitle = "Kurumsal hesabınız için resmi logo belirleyin",
        currentBitmap = emblemController.imageBitmap,
        defaultDrawableRes = R.drawable.ic_default_faceless_avatar,
        onPickFromGallery = {
            com.zooid.app.ExternalActivityTracker.isExpectingExternalResult = true
            emblemController.launchGallery()
        },
        onTakePhoto = {
            com.zooid.app.ExternalActivityTracker.isExpectingExternalResult = true
            emblemController.launchCamera()
        },
        onResetToDefault = {
            emblemController.resetToDefault()
        }
    )
}

/**
 * 2. Görünüm: Bireysel / Normal Kullanıcı Profili (Ahmet Yılmaz)
 * - 4 stat kutusu kullanıcının kesin emri ile KALDIRILDI.
 * - Harita butonu kullanıcının kesin emri ile KALDIRILDI.
 * - "Benim Hayvanlarım" -> Tam genişlikte "Kayıtlı Hayvanlar" yapıldı.
 */
@Composable
private fun IndividualProfileView(
    isGuestMode: Boolean = false,
    savedUserId: String = "10000000",
    savedEmail: String? = null,
    savedFullName: String? = null,
    pendingInboxCount: Int = 0,
    unreadNotificationCount: Int = 0,
    onOpenInboxModal: () -> Unit = {},
    onOpenNotificationsCenter: () -> Unit = {},
    onLogout: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current

    var isEditProfileOpen by remember { mutableStateOf(false) }
    var isNotificationsOpen by remember { mutableStateOf(false) }
    var isSecurityOpen by remember { mutableStateOf(false) }
    var isHelpOpen by remember { mutableStateOf(false) }
    var isAboutOpen by remember { mutableStateOf(false) }

    val scopedUserAvatarFileName = remember(savedUserId, savedEmail, isGuestMode) {
        BuildScopedAvatarFileName(
            prefix = "user_avatar",
            savedUserId = savedUserId,
            savedEmail = savedEmail,
            isGuestMode = isGuestMode
        )
    }
    val avatarController = RememberSavedProfileImageController(
        fileName = scopedUserAvatarFileName,
        successToastText = "Profil resmi başarıyla güncellendi.",
        resetToastText = "Profil resmi varsayılana sıfırlandı.",
        maxDimensionPx = 512,
    )
    var isChangeAvatarModalOpen by remember { mutableStateOf(false) }
    val pureIndividualNumericId = remember(savedUserId, savedEmail, isGuestMode) {
        if (isGuestMode) "MISAFIR" else FormatPureNumericUserId(savedUserId, savedEmail ?: "")
    }

    val defaultFullName = when {
        isGuestMode -> "Misafir Kullanıcı (Bireysel)"
        !savedFullName.isNullOrBlank() -> savedFullName
        !savedEmail.isNullOrBlank() -> savedEmail.substringBefore("@")
            .replace(".", " ")
            .replace("_", " ")
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word -> word.replaceFirstChar { char -> char.uppercase() } }
        else -> "Bireysel Kullanıcı"
    }
    val defaultEmail = when {
        isGuestMode -> "misafir@zooid.local"
        !savedEmail.isNullOrBlank() -> savedEmail
        else -> "Belirtilmedi"
    }

    var fullName by remember(savedFullName, savedEmail, isGuestMode) {
        mutableStateOf(defaultFullName)
    }
    var email by remember(savedEmail, isGuestMode) {
        mutableStateOf(defaultEmail)
    }
    var phone by remember {
        mutableStateOf(if (isGuestMode) "Kayıtlı Değil" else "Belirtilmedi")
    }
    var location by remember {
        mutableStateOf(if (isGuestMode) "Bireysel Vatandaş Modu" else "Belirtilmedi")
    }
    var bio by remember {
        mutableStateOf(
            if (isGuestMode)
                "Bireysel Misafir Modu • Yalnızca biyometrik tarama ve mevcut bilgi kartlarını görüntüleme yetkisi."
            else
                "Bireysel MABIS Hesabı • Biyometrik Hayvan Kimliklendirme"
        )
    }

    LaunchedEffect(savedUserId, isGuestMode) {
        if (isGuestMode || com.zooid.app.data.api.ZooIdApiClient.GetAuthToken() == null) return@LaunchedEffect
        val profileClient = com.zooid.app.data.api.ZooIdApiClient.GetInstance()
        when (val profileResult = profileClient.GetUserProfile(savedUserId)) {
            is com.zooid.app.data.api.NetworkResult.Success -> {
                val info = profileResult.data
                if (info.fullName.isNotBlank()) fullName = info.fullName
                if (info.email.isNotBlank()) email = info.email
                if (!info.phoneNumber.isNullOrBlank()) phone = info.phoneNumber
                if (info.location.isNotBlank()) location = info.location
                if (!info.bio.isNullOrBlank()) bio = info.bio
            }
            else -> Unit
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MabisDarkBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 20.dp)
        ) {
            // 1. Üst Hero Banner (Sunset / Dağ / Göl Manzarası, Köpek & Kedi, MABIS Logosu)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(195.dp)
                    .clipToBounds()
            ) {
                Image(
                    painter = painterResource(id = R.drawable.mabis_bireysel_bg),
                    contentDescription = "Bireysel Kullanıcı Banner",
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                )

                // Alt Yumuşak Geçiş Gradyanı
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0x66001E22), Color(0xFF012227))
                            )
                        )
                )
            }

            // 2. Kullanıcı Profil Kartı
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .offset(y = (-16).dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF012227)),
                border = BorderStroke(1.dp, Color(0x3300E676))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    // Üst Kısım: Avatar + İsim + Düzenle / Giriş Yap
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Avatar + Rozet
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .then(
                                    if (!isGuestMode) {
                                        Modifier.clickable { isChangeAvatarModalOpen = true }
                                    } else {
                                        Modifier.clickable {
                                            Toast.makeText(
                                                context,
                                                "Misafir modunda profil resmi değiştirilemez. Lütfen giriş yapın.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                )
                        ) {
                            val currentAvatar = avatarController.imageBitmap
                            if (currentAvatar != null) {
                                Image(
                                    bitmap = currentAvatar,
                                    contentDescription = "Kullanıcı Avatarı",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .border(2.dp, MabisGreenPrimary, CircleShape)
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_default_faceless_avatar),
                                    contentDescription = "Varsayılan Kullanıcı Avatarı",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .border(2.dp, MabisGreenPrimary, CircleShape)
                                )
                            }

                            // Kamera değiştirme simgesi: SADECE kayıtlı hesap için gösterilir!
                            if (!isGuestMode) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .align(Alignment.BottomEnd)
                                        .clip(CircleShape)
                                        .background(Color(0xFF00BFA5))
                                        .border(1.5.dp, Color(0xFF012227), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_ui_camera),
                                        contentDescription = "Profil Resmini Değiştir",
                                        tint = Color(0xFF012227),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        // İsim ve Rozet
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = fullName,
                                fontSize = 17.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPure
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            // "Bireysel Kullanıcı" / "Misafir Modu" Rozeti
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0x1F00E676))
                                    .border(1.dp, Color(0x4400E676), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_mabis_paw),
                                        contentDescription = null,
                                        tint = MabisGreenPrimary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isGuestMode) "Misafir (Bireysel Erişim)" else "Bireysel Kullanıcı",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MabisGreenPrimary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = bio,
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }

                        if (!isGuestMode) {
                            // "Profili Düzenle >" Butonu
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, Color(0x4400E5FF), RoundedCornerShape(16.dp))
                                    .background(Color(0x1500E5FF))
                                    .clickable { isEditProfileOpen = true }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_ui_edit),
                                        contentDescription = null,
                                        tint = MabisCyanSecondary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Profili Düzenle",
                                        fontSize = 10.sp,
                                        color = MabisCyanSecondary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text("›", fontSize = 12.sp, color = MabisCyanSecondary)
                                }
                            }
                        } else {
                            // Misafir Modunda "Giriş Yap" Butonu
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, Color(0x4400E676), RoundedCornerShape(16.dp))
                                    .background(Color(0x1500E676))
                                    .clickable { onLogout() }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Giriş Yap",
                                    fontSize = 10.sp,
                                    color = MabisGreenPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = BorderSubtle
                    )

                    // Alt Kısım: Ferah 2 Satırlı Metadata (Üstte Tam Genişlik E-posta, Altta ID + Konum)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF061B20))
                                .border(0.8.dp, BorderSubtle, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Email,
                                contentDescription = null,
                                tint = MabisCyanSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("E-posta", fontSize = 10.sp, color = TextTertiary)
                                Text(
                                    text = email,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextPure,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF061B20))
                                    .border(0.8.dp, BorderSubtle, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Badge,
                                    contentDescription = null,
                                    tint = MabisGreenPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Kullanıcı ID", fontSize = 10.sp, color = TextTertiary)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = pureIndividualNumericId,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TextPure,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (!isGuestMode) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = "Kullanıcı ID Kopyala",
                                                tint = MabisCyanSecondary,
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clickable {
                                                        val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                        clipboardManager.setPrimaryClip(ClipData.newPlainText("Kullanıcı ID", pureIndividualNumericId))
                                                        Toast.makeText(context, "Kullanıcı ID kopyalandı: $pureIndividualNumericId", Toast.LENGTH_SHORT).show()
                                                    }
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF061B20))
                                    .border(0.8.dp, BorderSubtle, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Konum", fontSize = 10.sp, color = TextTertiary)
                                    Text(
                                        text = location,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPure,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isGuestMode) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF041E22)),
                    border = BorderStroke(1.2.dp, MabisGreenPrimary)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_mabis_shield_check),
                                contentDescription = null,
                                tint = MabisGreenPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Misafir Modu (Bireysel Erişim)",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MabisGreenPrimary
                                )
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Misafir modunda sadece kamera ile biyometrik tarama yapabilir ve taranan hayvanın kayıtlı bilgi kartını görüntüleyebilirsiniz.\n\nSistemde kayıtlı bilgi kartı bulunmuyorsa, anlık GPS konumunuza bakılarak en yakın kurum ve belediyeye doğrudan ihbar/yardım mesajı gönderebilirsiniz.",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        PrimaryButton(
                            text = "Hesaba Giriş Yap / Kayıt Ol",
                            icon = Icons.Default.Person,
                            onClick = onLogout
                        )
                    }
                }
            }

            // 3. Gruplanmış Ayarlar Menüsü Kartı
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF012227)),
                border = BorderStroke(1.dp, Color(0x3300E676))
            ) {
                Column {
                    if (!isGuestMode) {
                        IndividualMenuRowItem(
                            iconRes = R.drawable.ic_ui_bell,
                            title = "Takip & Sistem Bildirimleri",
                            subtitle = if (unreadNotificationCount > 0) {
                                "$unreadNotificationCount yeni takip veya kurum yanıtı bildiriminiz var."
                            } else {
                                "Takip ettiğiniz hayvan değişimleri ve kurumsal yanıtlar."
                            },
                            onClick = onOpenNotificationsCenter
                        )

                        HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(horizontal = 14.dp))

                        IndividualMenuRowItem(
                            iconRes = R.drawable.ic_ui_inbox,
                            title = "Davet Gelen Kutusu",
                            subtitle = if (pendingInboxCount > 0) "$pendingInboxCount adet yanıt bekleyen davetiniz var." else "Gelen ekip davetlerini inceleyin ve yanıtlayın.",
                            onClick = onOpenInboxModal
                        )

                        HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(horizontal = 14.dp))
                    }

                    IndividualMenuRowItem(
                        iconRes = R.drawable.ic_ui_bell,
                        title = "Bildirim Ayarları",
                        subtitle = "Uygulama bildirim tercihlerinizi yönetin.",
                        onClick = {
                            if (isGuestMode) {
                                Toast.makeText(context, "Bildirim ayarları için lütfen giriş yapınız.", Toast.LENGTH_SHORT).show()
                            } else {
                                isNotificationsOpen = true
                            }
                        }
                    )

                    if (!isGuestMode) {
                        HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(horizontal = 14.dp))

                        IndividualMenuRowItem(
                            iconRes = R.drawable.ic_mabis_shield_check,
                            title = "Gizlilik ve Güvenlik",
                            subtitle = "Hesap güvenliği, şifre ve gizlilik ayarları.",
                            onClick = { isSecurityOpen = true }
                        )
                    }

                    HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(horizontal = 14.dp))

                    IndividualMenuRowItem(
                        iconRes = R.drawable.ic_ui_help,
                        title = "Yardım ve Destek",
                        subtitle = "Sıkça sorulan sorular ve iletişim.",
                        onClick = { isHelpOpen = true }
                    )

                    HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(horizontal = 14.dp))

                    IndividualMenuRowItem(
                        iconRes = R.drawable.ic_ui_document,
                        title = "Hakkında",
                        subtitle = "MABIS uygulaması hakkında bilgiler.",
                        onClick = { isAboutOpen = true }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 4. Bireysel Çıkış Kartı
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onLogout() },
                colors = CardDefaults.cardColors(containerColor = Color(0xFF03262A)),
                border = BorderStroke(1.dp, Color(0x5500E676))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0x2600E676))
                            .border(1.dp, Color(0x6600E676), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_ui_logout),
                            contentDescription = null,
                            tint = MabisGreenPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isGuestMode) "Misafir Modunu Kapat / Giriş Yap" else "Hesaptan Çıkış Yap",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )
                        Text(
                            text = if (isGuestMode) "Oturum açma ve kayıt ekranına geri dönün" else "Güvenli çıkış yap ve oturumu kapat",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Çıkış Yap",
                        tint = MabisGreenPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }

    // Modal Pencereleri
    EditProfileModal(
        isOpen = isEditProfileOpen,
        onDismiss = { isEditProfileOpen = false },
        userId = savedUserId,
        initialFullName = fullName,
        initialEmail = email,
        initialPhone = phone,
        initialLocation = location,
        initialBio = bio,
        onSaveSuccess = { newName, newEmail, newPhone, newLoc, newBio ->
            fullName = newName
            email = newEmail
            phone = newPhone
            location = newLoc
            bio = newBio
        }
    )

    NotificationSettingsModal(
        isOpen = isNotificationsOpen,
        onDismiss = { isNotificationsOpen = false },
        userId = savedUserId
    )

    SecuritySettingsModal(
        isOpen = isSecurityOpen,
        onDismiss = { isSecurityOpen = false },
        userId = savedUserId
    )

    HelpSupportModal(
        isOpen = isHelpOpen,
        onDismiss = { isHelpOpen = false },
        userId = savedUserId,
        userEmail = email
    )

    AboutAppModal(
        isOpen = isAboutOpen,
        onDismiss = { isAboutOpen = false }
    )

    if (!isGuestMode) {
        ChangeProfilePhotoModal(
            isOpen = isChangeAvatarModalOpen,
            onDismiss = { isChangeAvatarModalOpen = false },
            title = "Profil Resmini Değiştir",
            subtitle = "Kayıtlı hesabınız için yeni bir profil fotoğrafı belirleyin",
            currentBitmap = avatarController.imageBitmap,
            defaultDrawableRes = R.drawable.ic_default_faceless_avatar,
            onPickFromGallery = {
                com.zooid.app.ExternalActivityTracker.isExpectingExternalResult = true
                avatarController.launchGallery()
            },
            onTakePhoto = {
                com.zooid.app.ExternalActivityTracker.isExpectingExternalResult = true
                avatarController.launchCamera()
            },
            onResetToDefault = {
                avatarController.resetToDefault()
            }
        )
    }
}

private class SavedProfileImageController(
    val imageBitmap: ImageBitmap?,
    val launchGallery: () -> Unit,
    val launchCamera: () -> Unit,
    val resetToDefault: () -> Unit,
)

@Composable
private fun RememberSavedProfileImageController(
    fileName: String?,
    successToastText: String,
    resetToastText: String,
    maxDimensionPx: Int = 512,
): SavedProfileImageController {
    val context = LocalContext.current
    val controllerScope = rememberCoroutineScope()
    var imageRevision by remember(fileName) { mutableIntStateOf(0) }

    // Eski sürümlerden kalan hesaplar arası paylaşımlı avatar dosyalarını bir kez temizle
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            listOf("user_profile_avatar.jpg", "corporate_emblem.jpg").forEach { legacyFileName ->
                runCatching {
                    val legacyFile = java.io.File(context.filesDir, legacyFileName)
                    if (legacyFile.exists()) legacyFile.delete()
                }
            }
        }
    }

    val targetFile = remember(context, fileName) {
        fileName?.let { scopedName ->
            java.io.File(context.filesDir, scopedName).also { resolvedFile ->
                resolvedFile.parentFile?.mkdirs()
            }
        }
    }
    val loadedImageBitmap = if (targetFile != null) {
        RememberScaledImageBitmap(
            filePath = targetFile.absolutePath,
            maxDimensionPx = maxDimensionPx,
            reloadKey = imageRevision,
        )
    } else {
        null
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { selectedUri: Uri? ->
        val safeTarget = targetFile ?: return@rememberLauncherForActivityResult
        if (selectedUri != null) {
            controllerScope.launch {
                val savedOk = withContext(Dispatchers.IO) {
                    safeTarget.parentFile?.mkdirs()
                    ImageProcessingHelpers.SaveCompressedUriToFile(
                        context = context,
                        sourceUri = selectedUri,
                        destinationFile = safeTarget,
                        maxDimensionPx = maxDimensionPx,
                    )
                }
                if (savedOk) {
                    imageRevision++
                    Toast.makeText(context, successToastText, Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Görsel yüklenirken hata oluştu.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { capturedBitmap: Bitmap? ->
        val safeTarget = targetFile ?: return@rememberLauncherForActivityResult
        if (capturedBitmap != null) {
            controllerScope.launch {
                val savedOk = withContext(Dispatchers.IO) {
                    safeTarget.parentFile?.mkdirs()
                    ImageProcessingHelpers.SaveScaledBitmapToFile(
                        sourceBitmap = capturedBitmap,
                        destinationFile = safeTarget,
                        maxDimensionPx = maxDimensionPx,
                    )
                }
                if (savedOk) {
                    imageRevision++
                    Toast.makeText(context, successToastText, Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Fotoğraf kaydedilirken hata oluştu.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    return SavedProfileImageController(
        imageBitmap = loadedImageBitmap,
        launchGallery = { if (targetFile != null) galleryLauncher.launch("image/*") },
        launchCamera = { if (targetFile != null) cameraLauncher.launch(null) },
        resetToDefault = {
            val safeTarget = targetFile ?: return@SavedProfileImageController
            controllerScope.launch {
                withContext(Dispatchers.IO) {
                    runCatching {
                        if (safeTarget.exists()) {
                            safeTarget.delete()
                        }
                    }
                }
                imageRevision++
                Toast.makeText(context, resetToastText, Toast.LENGTH_SHORT).show()
            }
        },
    )
}

/**
 * Profil ve Kurum Fotoğrafı Değiştirme Modalı
 */
@Composable
private fun ChangeProfilePhotoModal(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    title: String,
    subtitle: String,
    currentBitmap: ImageBitmap?,
    defaultDrawableRes: Int,
    onPickFromGallery: () -> Unit,
    onTakePhoto: () -> Unit,
    onResetToDefault: () -> Unit
) {
    if (!isOpen) return

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        androidx.compose.material3.Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, Color(0x4400E676), RoundedCornerShape(24.dp)),
            color = Color(0xFF012227)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Üst Başlık & Kapat Butonu
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            fontSize = 11.5.sp,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat", tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Mevcut Resim Önizleme
                Box(
                    modifier = Modifier.size(92.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (currentBitmap != null) {
                        Image(
                            bitmap = currentBitmap,
                            contentDescription = "Mevcut Profil Resmi",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(88.dp)
                                .clip(CircleShape)
                                .border(2.5.dp, MabisGreenPrimary, CircleShape)
                        )
                    } else {
                        Image(
                            painter = painterResource(id = defaultDrawableRes),
                            contentDescription = "Varsayılan Profil Resmi",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(88.dp)
                                .clip(CircleShape)
                                .border(2.5.dp, MabisGreenPrimary, CircleShape)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Seçenek 1: Galeriden Seç
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onDismiss()
                            onPickFromGallery()
                        },
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF041E22)),
                    border = BorderStroke(1.dp, Color(0x3300E5FF))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0x1F00E5FF)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_ui_download),
                                contentDescription = null,
                                tint = MabisCyanSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Galeriden Fotoğraf Seç",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPure
                            )
                            Text(
                                text = "Cihazınızdaki fotoğraflardan birini yükleyin",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = MabisCyanSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Seçenek 2: Kamera İle Çek
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onDismiss()
                            onTakePhoto()
                        },
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF041E22)),
                    border = BorderStroke(1.dp, Color(0x3300E676))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0x1F00E676)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_ui_camera),
                                contentDescription = null,
                                tint = MabisGreenPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Kamera ile Yeni Fotoğraf Çek",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPure
                            )
                            Text(
                                text = "Anlık özçekim veya fotoğraf çekerek ayarlayın",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = MabisGreenPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Seçenek 3: Eğer özel resim varsa "Varsayılana Sıfırla"
                if (currentBitmap != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onResetToDefault()
                                onDismiss()
                            },
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF041E22)),
                        border = BorderStroke(1.dp, Color(0x33EF4444))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x1FEF4444)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_ui_close),
                                    contentDescription = null,
                                    tint = Color(0xFFEF4444),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Varsayılan Resmi Geri Yükle",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFEF4444)
                                )
                                Text(
                                    text = "Yüklenen resmi kaldırıp standart resme dönün",
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextSecondary),
                    border = BorderStroke(1.dp, BorderSubtle),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Kapat")
                }
            }
        }
    }
}

/**
 * Kurumsal Profil 2x2 Ferah İstatistik Kartı
 */
@Composable
private fun CorporateStatPillCard(
    icon: @Composable () -> Unit,
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color(0xFF01262B)),
        border = BorderStroke(1.dp, Color(0x3300E676))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x1F00E676)),
                    contentAlignment = Alignment.Center
                ) {
                    icon()
                }
                Text(
                    text = title,
                    fontSize = 11.sp,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = value,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure
                )
                Text(
                    text = "›",
                    fontSize = 16.sp,
                    color = MabisCyanSecondary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Kurumsal Profil Menü Satır Kartı
 */
@Composable
private fun CorporateMenuItemCard(
    @androidx.annotation.DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color(0xFF012227)),
        border = BorderStroke(1.dp, Color(0x2600E676))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(0x1A00E676))
                    .border(1.dp, Color(0x3300E676), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = null,
                    tint = MabisGreenPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 10.5.sp,
                    color = TextSecondary
                )
            }

            Text(
                text = "›",
                fontSize = 18.sp,
                color = MabisCyanSecondary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Bireysel Profil Menü Satır Öğesi
 */
@Composable
private fun IndividualMenuRowItem(
    @androidx.annotation.DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color(0x1A00E676))
                .border(1.dp, Color(0x3300E676), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = MabisGreenPrimary,
                modifier = Modifier.size(17.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = TextPure
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 10.5.sp,
                color = TextSecondary
            )
        }

        Text(
            text = "›",
            fontSize = 18.sp,
            color = MabisCyanSecondary,
            fontWeight = FontWeight.Bold
        )
    }
}

