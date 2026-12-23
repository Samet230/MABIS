package com.zooid.app.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.zooid.app.data.api.ApiAdminCitizenReportItem
import com.zooid.app.data.api.ApiAdminStatsResponse
import com.zooid.app.data.api.ApiAuditLogItem
import com.zooid.app.data.api.ApiFacilityLocationChangeRequest
import com.zooid.app.data.api.ApiManagerApplicationItem
import com.zooid.app.data.api.NetworkResult
import com.zooid.app.data.api.ZooIdApiClient
import com.zooid.app.ui.components.CompactOsmPinMapCard
import com.zooid.app.ui.components.GhostButton
import com.zooid.app.ui.components.OsmPinSpec
import com.zooid.app.ui.components.PrimaryButton
import com.zooid.app.ui.components.StatusChip
import com.zooid.app.ui.components.StatusSeverity
import com.zooid.app.ui.components.mabisTactilePress
import com.zooid.app.ui.theme.BorderMedium
import com.zooid.app.ui.theme.BorderSubtle
import com.zooid.app.ui.theme.BrandCyan
import com.zooid.app.ui.theme.BrandCyanSoft
import com.zooid.app.ui.theme.BrandEmerald
import com.zooid.app.ui.theme.BrandEmeraldSoft
import com.zooid.app.ui.theme.ScreenBase
import com.zooid.app.ui.theme.StatusHealthy
import com.zooid.app.ui.theme.StatusLost
import com.zooid.app.ui.theme.StatusQuarantine
import com.zooid.app.ui.theme.StatusSick
import com.zooid.app.ui.theme.SurfaceCard
import com.zooid.app.ui.theme.SurfaceElevated
import com.zooid.app.ui.theme.SurfaceSubtle
import com.zooid.app.ui.theme.TextPrimary
import com.zooid.app.ui.theme.TextPure
import com.zooid.app.ui.theme.TextSecondary
import com.zooid.app.ui.theme.TextTertiary
import kotlinx.coroutines.launch

/**
 * ZooID Güvenli Yönetici Paneli (Admin Dashboard Screen).
 *
 * Yöneticilerin gelen şikayet/ihbarları incelemesini, resmi geri cevap yazmasını,
 * ahır ve belediye yöneticilik izinlerini onaylamasını/reddetmesini ve denetim izlerini
 * RBAC koruması altında denetlemesini sağlar.
 */
@Composable
fun AdminDashboardScreen(
    onNavigateBack: () -> Unit,
    apiClient: ZooIdApiClient = remember { ZooIdApiClient.GetInstance() }
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var selectedTabIndex by remember { mutableIntStateOf(0) } // 0: Başvurular, 1: Şikayetler, 2: Güvenlik/Log
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var needsAdminAuth by remember { mutableStateOf(!ZooIdApiClient.HasAdminCredentials()) }
    var adminKeyInput by remember { mutableStateOf("") }
    var authErrorMessage by remember { mutableStateOf<String?>(null) }

    var adminStats by remember { mutableStateOf<ApiAdminStatsResponse?>(null) }
    var managerApplications by remember { mutableStateOf<List<ApiManagerApplicationItem>>(emptyList()) }
    var locationChangeRequests by remember { mutableStateOf<List<ApiFacilityLocationChangeRequest>>(emptyList()) }
    var citizenReports by remember { mutableStateOf<List<ApiAdminCitizenReportItem>>(emptyList()) }
    var auditLogs by remember { mutableStateOf<List<ApiAuditLogItem>>(emptyList()) }

    // Dialog Modalları
    var selectedApplicationForReview by remember { mutableStateOf<ApiManagerApplicationItem?>(null) }
    var selectedLocationRequestForReview by remember { mutableStateOf<ApiFacilityLocationChangeRequest?>(null) }
    var selectedLocationRequestForMap by remember { mutableStateOf<ApiFacilityLocationChangeRequest?>(null) }
    var selectedReportForReply by remember { mutableStateOf<ApiAdminCitizenReportItem?>(null) }

    fun LoadAllAdminData() {
        isLoading = true
        errorMessage = null
        authErrorMessage = null
        coroutineScope.launch {
            // 1. İstatistikleri yükle
            when (val statsResult = apiClient.GetAdminStats()) {
                is NetworkResult.Success -> {
                    needsAdminAuth = false
                    adminStats = statsResult.data
                }
                is NetworkResult.Error -> {
                    if (statsResult.statusCode == 401 || statsResult.statusCode == 403) {
                        needsAdminAuth = true
                        authErrorMessage = statsResult.errorMessage
                        ZooIdApiClient.SetAdminKey(null)
                    } else {
                        errorMessage = "İstatistik hatası: ${statsResult.errorMessage}"
                    }
                }
                is NetworkResult.Failure -> errorMessage = "Bağlantı hatası: ${statsResult.exception.message}"
            }

            if (needsAdminAuth) {
                isLoading = false
                return@launch
            }

            // 2. Başvuruları yükle
            when (val appsResult = apiClient.GetManagerApplications()) {
                is NetworkResult.Success -> managerApplications = appsResult.data
                else -> {}
            }

            // 2b. Kurum konum değişiklik taleplerini yükle
            when (val locReqResult = apiClient.GetAdminLocationChangeRequests()) {
                is NetworkResult.Success -> locationChangeRequests = locReqResult.data.requests
                else -> {}
            }

            // 3. İhbarları yükle
            when (val reportsResult = apiClient.GetAdminCitizenReports()) {
                is NetworkResult.Success -> citizenReports = reportsResult.data
                else -> {}
            }

            // 4. Denetim loglarını yükle
            when (val logsResult = apiClient.GetAdminAuditLogs(limit = 60)) {
                is NetworkResult.Success -> auditLogs = logsResult.data
                else -> {}
            }

            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        if (ZooIdApiClient.HasAdminCredentials()) {
            LoadAllAdminData()
        }
    }

    Scaffold(
        containerColor = ScreenBase,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceElevated)
                    .border(1.dp, BorderSubtle)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Geri Dön",
                                tint = TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Yönetici Paneli",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPure
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(BrandEmeraldSoft)
                                        .border(1.dp, BrandEmerald.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "SUPER_ADMIN",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandEmerald
                                    )
                                }
                            }
                            Text(
                                text = "MABIS RBAC Güvenlik & İşletme Denetim Merkezi",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                    }

                    IconButton(
                        onClick = { LoadAllAdminData() },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(SurfaceSubtle)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Yenile",
                            tint = BrandCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Güvenlik & Hızlı İstatistik Şeridi
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdminQuickStatBadge(
                        label = "Bekleyen Başvuru",
                        value = "${adminStats?.managerApplicationsPending ?: managerApplications.count { it.status == "pending_admin_approval" }}",
                        accentColor = BrandCyan,
                        modifier = Modifier.weight(1f)
                    )
                    AdminQuickStatBadge(
                        label = "Konum Talebi",
                        value = "${adminStats?.locationChangeRequestsPending ?: locationChangeRequests.count { it.status == "pending_admin_approval" }}",
                        accentColor = StatusSick,
                        modifier = Modifier.weight(1f)
                    )
                    AdminQuickStatBadge(
                        label = "Aktif İhbar",
                        value = "${adminStats?.citizenReportsPending ?: citizenReports.count { it.status in listOf("in_review", "pending_inspection") }}",
                        accentColor = StatusLost,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Segmented 3'lü Tab Çubuğu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderMedium, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AdminTabButton(
                    title = "Başvuru",
                    count = managerApplications.count { it.status == "pending_admin_approval" },
                    isSelected = selectedTabIndex == 0,
                    onClick = { selectedTabIndex = 0 },
                    modifier = Modifier.weight(1f)
                )
                AdminTabButton(
                    title = "Konum",
                    count = locationChangeRequests.count { it.status == "pending_admin_approval" },
                    isSelected = selectedTabIndex == 1,
                    onClick = { selectedTabIndex = 1 },
                    modifier = Modifier.weight(1f)
                )
                AdminTabButton(
                    title = "İhbar",
                    count = citizenReports.count { it.status in listOf("in_review", "pending_inspection") },
                    isSelected = selectedTabIndex == 2,
                    onClick = { selectedTabIndex = 2 },
                    modifier = Modifier.weight(1f)
                )
                AdminTabButton(
                    title = "Denetim",
                    count = auditLogs.size,
                    isSelected = selectedTabIndex == 3,
                    onClick = { selectedTabIndex = 3 },
                    modifier = Modifier.weight(1f)
                )
            }

            if (needsAdminAuth) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, BorderMedium, RoundedCornerShape(18.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = BrandCyan,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Yönetici Yetkilendirmesi",
                                fontWeight = FontWeight.Bold,
                                color = TextPure,
                                fontSize = 17.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Yönetici paneline erişmek için sunucu yönetici anahtarını (X-Admin-Key) girin veya admin hesabıyla oturum açın.",
                                color = TextSecondary,
                                fontSize = 12.5.sp
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedTextField(
                                value = adminKeyInput,
                                onValueChange = { adminKeyInput = it },
                                label = { Text("Yönetici Anahtarı") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = TextPure,
                                    unfocusedTextColor = TextPure,
                                    focusedBorderColor = BrandCyan,
                                    unfocusedBorderColor = BorderMedium
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (!authErrorMessage.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = authErrorMessage ?: "",
                                    color = StatusQuarantine,
                                    fontSize = 12.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            PrimaryButton(
                                text = "Paneli Aç",
                                onClick = {
                                    val cleanKey = adminKeyInput.trim()
                                    if (cleanKey.isBlank()) {
                                        authErrorMessage = "Lütfen geçerli bir yönetici anahtarı girin."
                                        return@PrimaryButton
                                    }
                                    ZooIdApiClient.SetAdminKey(cleanKey)
                                    needsAdminAuth = false
                                    LoadAllAdminData()
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            } else if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = BrandCyan, modifier = Modifier.size(36.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Admin verileri ve güvenlik kayıtları yükleniyor...",
                            fontSize = 13.sp,
                            color = TextSecondary
                        )
                    }
                }
            } else if (errorMessage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(imageVector = Icons.Default.Warning, contentDescription = null, tint = StatusSick, modifier = Modifier.size(40.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = "Veri Yükleme Hatası", fontWeight = FontWeight.Bold, color = TextPure, fontSize = 16.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = errorMessage ?: "", color = TextSecondary, fontSize = 13.sp)
                            Spacer(modifier = Modifier.height(16.dp))
                            PrimaryButton(text = "Tekrar Dene", onClick = { LoadAllAdminData() })
                        }
                    }
                }
            } else {
                // Tab İçerikleri
                Crossfade(
                    targetState = selectedTabIndex,
                    animationSpec = tween(durationMillis = 220),
                    label = "AdminTabCrossfade"
                ) { tabIndex ->
                    when (tabIndex) {
                        0 -> ManagerApplicationsTab(
                            applications = managerApplications,
                            onReviewClicked = { applicationItem ->
                                selectedApplicationForReview = applicationItem
                            }
                        )
                        1 -> LocationChangeRequestsTab(
                            requests = locationChangeRequests,
                            onCompareClicked = { reqItem ->
                                selectedLocationRequestForMap = reqItem
                            },
                            onReviewClicked = { reqItem ->
                                selectedLocationRequestForReview = reqItem
                            }
                        )
                        2 -> CitizenReportsTab(
                            reports = citizenReports,
                            onReplyClicked = { reportItem ->
                                selectedReportForReply = reportItem
                            }
                        )
                        3 -> AuditLogsAndSecurityTab(
                            stats = adminStats,
                            logs = auditLogs
                        )
                    }
                }
            }
        }
    }

    // Başvuru Değerlendirme Modalı (Approve / Reject Dialog)
    selectedApplicationForReview?.let { appToReview ->
        ReviewManagerApplicationModal(
            application = appToReview,
            onDismiss = { selectedApplicationForReview = null },
            onSubmitReview = { action, note ->
                coroutineScope.launch {
                    val result = apiClient.ReviewManagerApplication(
                        applicantId = appToReview.applicantId,
                        action = action,
                        adminResponseNote = note
                    )
                    when (result) {
                        is NetworkResult.Success -> {
                            Toast.makeText(context, result.data.statusMessage, Toast.LENGTH_LONG).show()
                            selectedApplicationForReview = null
                            LoadAllAdminData()
                        }
                        is NetworkResult.Error -> {
                            Toast.makeText(context, "Hata: ${result.errorMessage}", Toast.LENGTH_LONG).show()
                        }
                        is NetworkResult.Failure -> {
                            Toast.makeText(context, "Bağlantı hatası: ${result.exception.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        )
    }

    // Kurum Konum Karşılaştırma Harita Modalı (Eski -> Yeni)
    selectedLocationRequestForMap?.let { reqToMap ->
        LocationComparisonDialog(
            requestItem = reqToMap,
            onDismiss = { selectedLocationRequestForMap = null }
        )
    }

    // Kurum Konum Değişikliği Onay/Ret Modalı
    selectedLocationRequestForReview?.let { reqToReview ->
        ReviewLocationChangeModal(
            requestItem = reqToReview,
            onDismiss = { selectedLocationRequestForReview = null },
            onSubmitReview = { action, note ->
                coroutineScope.launch {
                    val result = apiClient.ReviewAdminLocationChangeRequest(
                        requestId = reqToReview.requestId,
                        action = action,
                        adminResponseNote = note
                    )
                    when (result) {
                        is NetworkResult.Success -> {
                            Toast.makeText(context, result.data.statusMessage, Toast.LENGTH_LONG).show()
                            selectedLocationRequestForReview = null
                            LoadAllAdminData()
                        }
                        is NetworkResult.Error -> {
                            Toast.makeText(context, "Hata: ${result.errorMessage}", Toast.LENGTH_LONG).show()
                        }
                        is NetworkResult.Failure -> {
                            Toast.makeText(context, "Bağlantı hatası: ${result.exception.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        )
    }

    // Şikayet & İhbar Cevaplama Modalı (Reply & Dispatch Dialog)
    selectedReportForReply?.let { reportToReply ->
        ReplyCitizenReportModal(
            report = reportToReply,
            onDismiss = { selectedReportForReply = null },
            onSubmitReply = { newStatus, message, unit ->
                coroutineScope.launch {
                    val result = apiClient.ReplyCitizenReport(
                        reportId = reportToReply.reportId,
                        newStatus = newStatus,
                        replyMessage = message,
                        dispatchedUnit = unit
                    )
                    when (result) {
                        is NetworkResult.Success -> {
                            Toast.makeText(context, result.data.statusMessage, Toast.LENGTH_LONG).show()
                            selectedReportForReply = null
                            LoadAllAdminData()
                        }
                        is NetworkResult.Error -> {
                            Toast.makeText(context, "Hata: ${result.errorMessage}", Toast.LENGTH_LONG).show()
                        }
                        is NetworkResult.Failure -> {
                            Toast.makeText(context, "Bağlantı hatası: ${result.exception.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        )
    }
}

// -----------------------------------------------------------------------------------------
// TAB 1: YÖNETİCİ BAŞVURULARI LİSTESİ
// -----------------------------------------------------------------------------------------
@Composable
private fun ManagerApplicationsTab(
    applications: List<ApiManagerApplicationItem>,
    onReviewClicked: (ApiManagerApplicationItem) -> Unit
) {
    if (applications.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = BrandEmerald, modifier = Modifier.size(48.dp))
                Spacer(modifier = Modifier.height(12.dp))
                Text(text = "Bekleyen Başvuru Yok", fontWeight = FontWeight.Bold, color = TextPure, fontSize = 16.sp)
                Text(text = "Tüm ahır ve belediye yöneticilik talepleri incelendi.", color = TextSecondary, fontSize = 13.sp)
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(applications) { appItem ->
                ManagerApplicationCard(
                    application = appItem,
                    onReviewClicked = { onReviewClicked(appItem) }
                )
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ManagerApplicationCard(
    application: ApiManagerApplicationItem,
    onReviewClicked: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, if (application.status == "pending_admin_approval") BrandCyan.copy(alpha = 0.4f) else BorderMedium, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = SurfaceCard)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (application.managerType == "barn_owner") BrandEmeraldSoft else BrandCyanSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = if (application.managerType == "barn_owner") BrandEmerald else BrandCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = application.fullName,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )
                        Text(
                            text = application.email,
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                }

                // Durum Rozeti
                when (application.status) {
                    "approved" -> StatusChip(label = "ONAYLANDI", severity = StatusSeverity.Success)
                    "rejected" -> StatusChip(label = "REDDEDİLDİ", severity = StatusSeverity.Error)
                    else -> StatusChip(label = "ONAY BEKLİYOR", severity = StatusSeverity.Info)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = BorderSubtle, thickness = 0.8.dp)
            Spacer(modifier = Modifier.height(12.dp))

            // Detay Bilgileri
            AdminDetailRow(label = "Yetki Türü", value = application.managerTypeLabel)
            AdminDetailRow(label = "Tesis / İşletme", value = application.facilityName)
            AdminDetailRow(label = "Vergi / Sicil No", value = application.taxOrLicenseNumber)
            AdminDetailRow(label = "Başvuru Notu", value = application.applicationNotes)
            AdminDetailRow(label = "Tarih", value = application.submittedAt)

            if (application.adminResponseNote.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(SurfaceSubtle)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(8.dp))
                        .padding(10.dp)
                ) {
                    Column {
                        Text(
                            text = "Admin Yanıtı / Gerekçe:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrandCyan
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = application.adminResponseNote,
                            fontSize = 12.sp,
                            color = TextPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            PrimaryButton(
                text = if (application.status == "pending_admin_approval") "Başvuruyu Değerlendir & Karar Ver" else "Kararı / Notu Güncelle",
                onClick = onReviewClicked,
                icon = Icons.Default.CheckCircle,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

// -----------------------------------------------------------------------------------------
// TAB 2: VATANDAŞ ŞİKAYET VE İHBARLARI
// -----------------------------------------------------------------------------------------
@Composable
private fun CitizenReportsTab(
    reports: List<ApiAdminCitizenReportItem>,
    onReplyClicked: (ApiAdminCitizenReportItem) -> Unit
) {
    if (reports.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = BrandEmerald, modifier = Modifier.size(48.dp))
                Spacer(modifier = Modifier.height(12.dp))
                Text(text = "Aktif İhbar / Şikayet Yok", fontWeight = FontWeight.Bold, color = TextPure, fontSize = 16.sp)
                Text(text = "Vatandaşlar ve ekipler tarafından iletilen yeni bildirim bulunmuyor.", color = TextSecondary, fontSize = 13.sp)
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(reports) { reportItem ->
                CitizenReportCard(
                    report = reportItem,
                    onReplyClicked = { onReplyClicked(reportItem) }
                )
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun CitizenReportCard(
    report: ApiAdminCitizenReportItem,
    onReplyClicked: () -> Unit
) {
    val statusColor = when (report.status) {
        "resolved" -> BrandEmerald
        "dispatched" -> BrandCyan
        "rejected" -> StatusSick
        else -> StatusLost
    }

    val statusText = when (report.status) {
        "resolved" -> "ÇÖZÜLDÜ"
        "dispatched" -> "EKİP SEVK EDİLDİ"
        "rejected" -> "REDDEDİLDİ"
        else -> "İNCELEMEDE"
    }

    val statusSeverity = when (report.status) {
        "resolved" -> StatusSeverity.Success
        "dispatched" -> StatusSeverity.Info
        "rejected" -> StatusSeverity.Error
        else -> StatusSeverity.Warning
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = SurfaceCard)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = report.trackingNumber,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = BrandCyan
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (report.species == "dog") "Köpek" else "Kedi",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                    Text(
                        text = "${report.neighborhood}, ${report.district} / ${report.province}",
                        fontSize = 12.sp,
                        color = TextPrimary
                    )
                }

                StatusChip(label = statusText, severity = statusSeverity)
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = BorderSubtle, thickness = 0.8.dp)
            Spacer(modifier = Modifier.height(10.dp))

            AdminDetailRow(label = "Sağlık Durumu", value = report.healthStatus)
            AdminDetailRow(label = "Vatandaş Notu", value = report.notes)
            AdminDetailRow(label = "Bildiren", value = "${report.reporterName} (${report.reporterPhone.ifBlank { "Gizli" }})")
            AdminDetailRow(label = "Tarih", value = report.submittedAt)

            // Varsa Önceki Admin Cevapları
            if (report.adminReplies.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(SurfaceSubtle)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(8.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = "Resmi Belediye & Admin Cevapları (${report.adminReplies.size}):",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandCyan
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    report.adminReplies.forEach { reply ->
                        Text(
                            text = "• [${reply.dispatchedUnit}] ${reply.message} (${reply.timestamp})",
                            fontSize = 11.5.sp,
                            color = TextPrimary,
                            lineHeight = 16.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            PrimaryButton(
                text = "Geri Cevap Yaz & Ekip Görevlendir",
                onClick = onReplyClicked,
                icon = Icons.AutoMirrored.Filled.Send,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

// -----------------------------------------------------------------------------------------
// TAB 3: GÜVENLİK VE DENETİM İZİ (AUDIT LOGS & SECURITY HUD)
// -----------------------------------------------------------------------------------------
@Composable
private fun AuditLogsAndSecurityTab(
    stats: ApiAdminStatsResponse?,
    logs: List<ApiAuditLogItem>
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            // Güvenlik Durum Kartı
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, BrandEmerald.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = BrandEmerald, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sistem Güvenlik & RBAC Katmanı",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SecurityHealthPill(title = "RBAC Yetkilendirme", status = "Zorunlu (Aktif)", color = BrandEmerald)
                        SecurityHealthPill(title = "XSS Temizleyici", status = "Aktif (HTML Stripped)", color = BrandCyan)
                        SecurityHealthPill(title = "Denetim İzi (Audit)", status = "Aktif (Değiştirilemez)", color = BrandEmerald)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sistem Hareket & Denetim Günlüğü (${logs.size})",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "Değiştirilemez Log",
                    fontSize = 11.sp,
                    color = TextSecondary
                )
            }
        }

        items(logs) { logItem ->
            AuditLogCard(log = logItem)
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun AuditLogCard(log: ApiAuditLogItem) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp)),
        colors = CardDefaults.cardColors(containerColor = SurfaceCard)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                when (log.actionType) {
                                    "REGISTER" -> BrandEmeraldSoft
                                    "UPDATE" -> BrandCyanSoft
                                    else -> StatusSick.copy(alpha = 0.15f)
                                }
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = log.actionType,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = when (log.actionType) {
                                "REGISTER" -> BrandEmerald
                                "UPDATE" -> BrandCyan
                                else -> StatusSick
                            }
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = log.animalId,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        color = TextPrimary
                    )
                }

                Text(
                    text = log.timestamp,
                    fontSize = 10.5.sp,
                    color = TextSecondary
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Operatör: ${log.operatorId} | Tür: ${log.species}",
                fontSize = 11.sp,
                color = TextSecondary
            )

            if (log.detailsJson.isNotBlank() && log.detailsJson != "{}") {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = log.detailsJson,
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = TextTertiary,
                    maxLines = 2
                )
            }
        }
    }
}

// -----------------------------------------------------------------------------------------
// DIALOG MODALS (Review Application & Reply Report)
// -----------------------------------------------------------------------------------------

@Composable
private fun ReviewManagerApplicationModal(
    application: ApiManagerApplicationItem,
    onDismiss: () -> Unit,
    onSubmitReview: (action: String, note: String) -> Unit
) {
    var selectedAction by remember { mutableStateOf("approve") }
    var responseNote by remember { mutableStateOf(application.adminResponseNote) }
    var isSubmitting by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .border(1.dp, BorderMedium, RoundedCornerShape(20.dp)),
            colors = CardDefaults.cardColors(containerColor = SurfaceElevated)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Yöneticilik Başvurusu Kararı",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Kapat", tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = BorderSubtle)
                Spacer(modifier = Modifier.height(10.dp))

                Text(text = "Başvuran: ${application.fullName}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                Text(text = "Tesis: ${application.facilityName}", fontSize = 12.sp, color = TextSecondary)
                Text(text = "Ruhsat No: ${application.taxOrLicenseNumber}", fontSize = 12.sp, color = TextSecondary)

                Spacer(modifier = Modifier.height(14.dp))

                Text(text = "Yönetici Kararı:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val approveBgColor by animateColorAsState(
                        targetValue = if (selectedAction == "approve") BrandEmeraldSoft else SurfaceSubtle,
                        animationSpec = tween(180),
                        label = "approveBg"
                    )
                    val approveBorderColor by animateColorAsState(
                        targetValue = if (selectedAction == "approve") BrandEmerald else BorderSubtle,
                        animationSpec = tween(180),
                        label = "approveBorder"
                    )
                    val rejectBgColor by animateColorAsState(
                        targetValue = if (selectedAction == "reject") StatusSick.copy(alpha = 0.15f) else SurfaceSubtle,
                        animationSpec = tween(180),
                        label = "rejectBg"
                    )
                    val rejectBorderColor by animateColorAsState(
                        targetValue = if (selectedAction == "reject") StatusSick else BorderSubtle,
                        animationSpec = tween(180),
                        label = "rejectBorder"
                    )

                    // Onayla Butonu
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(approveBgColor)
                            .border(1.dp, approveBorderColor, RoundedCornerShape(10.dp))
                            .mabisTactilePress { selectedAction = "approve" }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = if (selectedAction == "approve") BrandEmerald else TextSecondary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "ONAYLA", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (selectedAction == "approve") BrandEmerald else TextSecondary)
                        }
                    }

                    // Reddet Butonu
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(rejectBgColor)
                            .border(1.dp, rejectBorderColor, RoundedCornerShape(10.dp))
                            .mabisTactilePress { selectedAction = "reject" }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = null, tint = if (selectedAction == "reject") StatusSick else TextSecondary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "REDDET", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (selectedAction == "reject") StatusSick else TextSecondary)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(text = "Resmi Açıklama & Gerekçe Notu *", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = responseNote,
                    onValueChange = { responseNote = it },
                    placeholder = { Text(text = "Örn: Ruhsat belgesi doğrulandı. Ahır yöneticisi yetkileri verildi.", fontSize = 12.sp, color = TextSecondary) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = BrandCyan,
                        unfocusedBorderColor = BorderMedium,
                        focusedContainerColor = SurfaceSubtle,
                        unfocusedContainerColor = SurfaceSubtle
                    ),
                    shape = RoundedCornerShape(10.dp)
                )

                Spacer(modifier = Modifier.height(18.dp))

                PrimaryButton(
                    text = if (isSubmitting) "Kaydediliyor..." else "Kararı Uygula & Bildir",
                    onClick = {
                        if (responseNote.isBlank()) {
                            responseNote = if (selectedAction == "approve") "Başvuru onaylandı." else "Belgeler yetersiz bulundu."
                        }
                        isSubmitting = true
                        onSubmitReview(selectedAction, responseNote)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ReplyCitizenReportModal(
    report: ApiAdminCitizenReportItem,
    onDismiss: () -> Unit,
    onSubmitReply: (newStatus: String, message: String, dispatchedUnit: String) -> Unit
) {
    var newStatus by remember { mutableStateOf(if (report.status == "in_review" || report.status == "pending_inspection") "dispatched" else report.status) }
    var dispatchedUnit by remember { mutableStateOf("Kadıköy Mobil Veteriner Müdahale Ekibi") }
    var replyMessage by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .border(1.dp, BorderMedium, RoundedCornerShape(20.dp)),
            colors = CardDefaults.cardColors(containerColor = SurfaceElevated)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "İhbara Cevap & Ekip Atama",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Kapat", tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = BorderSubtle)
                Spacer(modifier = Modifier.height(8.dp))

                Text(text = "Takip No: ${report.trackingNumber}", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = BrandCyan)
                Text(text = "Konum: ${report.neighborhood}, ${report.district} / ${report.province}", fontSize = 12.sp, color = TextPrimary)
                Text(text = "Vatandaş Notu: ${report.notes}", fontSize = 11.5.sp, color = TextSecondary, maxLines = 2)

                Spacer(modifier = Modifier.height(12.dp))

                Text(text = "Güncel Durum Seçimi:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusOptionButton(title = "Sevk Edildi", isSelected = newStatus == "dispatched", onClick = { newStatus = "dispatched" }, modifier = Modifier.weight(1f))
                    StatusOptionButton(title = "Çözüldü", isSelected = newStatus == "resolved", onClick = { newStatus = "resolved" }, modifier = Modifier.weight(1f))
                    StatusOptionButton(title = "İncelemede", isSelected = newStatus == "in_review", onClick = { newStatus = "in_review" }, modifier = Modifier.weight(1f))
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(text = "Görevli Ekip / Birim:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = dispatchedUnit,
                    onValueChange = { dispatchedUnit = it },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = BrandCyan,
                        unfocusedBorderColor = BorderMedium,
                        focusedContainerColor = SurfaceSubtle,
                        unfocusedContainerColor = SurfaceSubtle
                    ),
                    shape = RoundedCornerShape(10.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(text = "Vatandaşa İletilecek Resmi Geri Bildirim *", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = replyMessage,
                    onValueChange = { replyMessage = it },
                    placeholder = { Text(text = "Örn: Mobil veteriner ekibimiz adrese ulaştı. Aşı ve sağlık bakımı yapıldı.", fontSize = 12.sp, color = TextSecondary) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(90.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = BrandCyan,
                        unfocusedBorderColor = BorderMedium,
                        focusedContainerColor = SurfaceSubtle,
                        unfocusedContainerColor = SurfaceSubtle
                    ),
                    shape = RoundedCornerShape(10.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                PrimaryButton(
                    text = if (isSubmitting) "Gönderiliyor..." else "Geri Cevabı Gönder & Kaydet",
                    onClick = {
                        if (replyMessage.isBlank()) {
                            replyMessage = "İhbarınız doğrultusunda ilgili veteriner ekibimiz sahaya yönlendirilmiştir."
                        }
                        isSubmitting = true
                        onSubmitReply(newStatus, replyMessage, dispatchedUnit)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

// -----------------------------------------------------------------------------------------
// YARDIMCI BİLEŞENLER (Helper UI Components)
// -----------------------------------------------------------------------------------------

@Composable
private fun AdminQuickStatBadge(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(SurfaceSubtle)
            .border(1.dp, BorderSubtle, RoundedCornerShape(8.dp))
            .padding(vertical = 6.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = accentColor)
            Text(text = label, fontSize = 9.5.sp, color = TextSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun AdminTabButton(
    title: String,
    count: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tabBgColor by animateColorAsState(
        targetValue = if (isSelected) BrandEmeraldSoft else Color.Transparent,
        animationSpec = tween(200),
        label = "adminTabBg"
    )
    val tabTextColor by animateColorAsState(
        targetValue = if (isSelected) BrandEmerald else TextSecondary,
        animationSpec = tween(200),
        label = "adminTabText"
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(tabBgColor)
            .mabisTactilePress { onClick() }
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = tabTextColor
            )
            if (count > 0) {
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isSelected) BrandEmerald else SurfaceSubtle)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "$count",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) ScreenBase else TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, fontSize = 12.sp, color = TextSecondary)
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = TextPrimary,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}

@Composable
private fun SecurityHealthPill(title: String, status: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = title, fontSize = 10.sp, color = TextSecondary)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = status, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun StatusOptionButton(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val optionBgColor by animateColorAsState(
        targetValue = if (isSelected) BrandCyanSoft else SurfaceSubtle,
        animationSpec = tween(180),
        label = "statusOptionBg"
    )
    val optionBorderColor by animateColorAsState(
        targetValue = if (isSelected) BrandCyan else BorderSubtle,
        animationSpec = tween(180),
        label = "statusOptionBorder"
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(optionBgColor)
            .border(1.dp, optionBorderColor, RoundedCornerShape(8.dp))
            .mabisTactilePress { onClick() }
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) BrandCyan else TextSecondary
        )
    }
}

// -----------------------------------------------------------------------------------------
// TAB 1b: KURUM KONUM & ADRES DEĞİŞİKLİK TALEPLERİ (ROOT ONAYI)
// -----------------------------------------------------------------------------------------
@Composable
private fun LocationChangeRequestsTab(
    requests: List<ApiFacilityLocationChangeRequest>,
    onCompareClicked: (ApiFacilityLocationChangeRequest) -> Unit,
    onReviewClicked: (ApiFacilityLocationChangeRequest) -> Unit
) {
    if (requests.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = BrandEmerald, modifier = Modifier.size(48.dp))
                Spacer(modifier = Modifier.height(12.dp))
                Text(text = "Bekleyen konum değişiklik talebi yok", color = TextPure, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(text = "Kurumsal hesaplardan gelen adres/pin talepleri burada listelenir.", color = TextSecondary, fontSize = 12.sp)
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(requests, key = { item -> item.requestId }) { reqItem ->
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (reqItem.status == "pending_admin_approval") StatusSick.copy(alpha = 0.5f) else BorderMedium,
                        RoundedCornerShape(16.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = reqItem.facilityName, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = TextPure)
                            Text(text = "${reqItem.facilityId} • ${reqItem.submittedAt}", fontSize = 10.5.sp, color = TextTertiary)
                        }
                        when (reqItem.status) {
                            "approved" -> StatusChip(label = "ONAYLANDI", severity = StatusSeverity.Success)
                            "rejected" -> StatusChip(label = "REDDEDİLDİ", severity = StatusSeverity.Error)
                            else -> StatusChip(label = "BEKLİYOR", severity = StatusSeverity.Warning)
                        }
                    }

                    AdminDetailRow(
                        label = "Eski Konum",
                        value = "${reqItem.currentDistrict} / ${reqItem.currentProvince}".trim(' ', '/')
                            .ifBlank { "Tanımsız" }
                    )
                    if (reqItem.currentAddress.isNotBlank()) {
                        Text(text = "Eski Adres: ${reqItem.currentAddress}", fontSize = 11.sp, color = TextSecondary)
                    }
                    AdminDetailRow(
                        label = "Yeni Konum",
                        value = "${reqItem.requestedDistrict} / ${reqItem.requestedProvince}"
                    )
                    Text(text = "Yeni Adres: ${reqItem.requestedAddress}", fontSize = 11.sp, color = BrandEmerald)
                    Text(
                        text = String.format(
                            java.util.Locale.US,
                            "Yeni Pin: %.5f, %.5f",
                            reqItem.requestedLatitude,
                            reqItem.requestedLongitude
                        ),
                        fontSize = 10.5.sp,
                        color = BrandCyan
                    )
                    if (reqItem.changeReason.isNotBlank()) {
                        Text(text = "Gerekçe: ${reqItem.changeReason}", fontSize = 11.sp, color = TextSecondary)
                    }
                    if (reqItem.adminResponseNote.isNotBlank()) {
                        Text(text = "Root Notu: ${reqItem.adminResponseNote}", fontSize = 11.sp, color = BrandCyan)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GhostButton(
                            text = "Haritada Karşılaştır",
                            onClick = { onCompareClicked(reqItem) },
                            modifier = Modifier.weight(1f)
                        )
                        PrimaryButton(
                            text = if (reqItem.status == "pending_admin_approval") "Değerlendir" else "Güncelle",
                            onClick = { onReviewClicked(reqItem) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun LocationComparisonDialog(
    requestItem: ApiFacilityLocationChangeRequest,
    onDismiss: () -> Unit
) {
    val pins = buildList {
        if (requestItem.currentLatitude != null && requestItem.currentLongitude != null) {
            add(
                OsmPinSpec(
                    pinId = "old_loc",
                    latitude = requestItem.currentLatitude,
                    longitude = requestItem.currentLongitude,
                    title = "Mevcut Onaylı Konum",
                    snippet = requestItem.currentAddress,
                    colorArgb = android.graphics.Color.parseColor("#F59E0B"),
                    radiusDp = 11f
                )
            )
        }
        add(
            OsmPinSpec(
                pinId = "new_loc",
                latitude = requestItem.requestedLatitude,
                longitude = requestItem.requestedLongitude,
                title = "Talep Edilen Yeni Konum",
                snippet = requestItem.requestedAddress,
                colorArgb = android.graphics.Color.parseColor("#00E676"),
                radiusDp = 12f
            )
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCard,
        title = {
            Text(text = "${requestItem.facilityName}", color = TextPure, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "Turuncu pin: Mevcut onaylı konum • Yeşil pin: Talep edilen yeni konum", fontSize = 11.sp, color = TextSecondary)
                CompactOsmPinMapCard(
                    pins = pins,
                    height = 240.dp
                )
                Text(text = "Yeni Adres: ${requestItem.requestedAddress}", fontSize = 11.sp, color = BrandEmerald)
            }
        },
        confirmButton = {
            PrimaryButton(text = "Kapat", onClick = onDismiss)
        }
    )
}

@Composable
private fun ReviewLocationChangeModal(
    requestItem: ApiFacilityLocationChangeRequest,
    onDismiss: () -> Unit,
    onSubmitReview: (action: String, note: String) -> Unit
) {
    var selectedAction by remember { mutableStateOf("approve") }
    var responseNote by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCard,
        title = {
            Text(text = "Konum Değişikliği Kararı", color = TextPure, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text = "${requestItem.facilityName} (${requestItem.requestedDistrict} / ${requestItem.requestedProvince})", fontSize = 12.sp, color = TextSecondary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusOptionButton(
                        title = "ONAYLA",
                        isSelected = selectedAction == "approve",
                        onClick = { selectedAction = "approve" },
                        modifier = Modifier.weight(1f)
                    )
                    StatusOptionButton(
                        title = "REDDET",
                        isSelected = selectedAction == "reject",
                        onClick = { selectedAction = "reject" },
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = responseNote,
                    onValueChange = { responseNote = it },
                    label = { Text("Root Karar Notu / Gerekçe", fontSize = 11.sp, color = TextSecondary) },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            PrimaryButton(
                text = if (selectedAction == "approve") "Onayla & Konumu Güncelle" else "Reddet",
                onClick = {
                    val finalNote = responseNote.trim().ifBlank {
                        if (selectedAction == "approve") "Konum ve adres doğrulandı, onaylandı." else "Konum veya adres bilgileri yetersiz bulundu."
                    }
                    onSubmitReview(selectedAction, finalNote)
                }
            )
        },
        dismissButton = {
            GhostButton(text = "Vazgeç", onClick = onDismiss)
        }
    )
}
