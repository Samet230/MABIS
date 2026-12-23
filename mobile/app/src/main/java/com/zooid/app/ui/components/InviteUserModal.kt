package com.zooid.app.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zooid.app.R
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zooid.app.data.api.ApiInvitationItem
import com.zooid.app.data.api.ApiUserSearchResult
import com.zooid.app.data.api.NetworkResult
import com.zooid.app.data.api.ZooIdApiClient
import com.zooid.app.ui.theme.BorderSubtle
import com.zooid.app.ui.theme.MabisCyanSecondary
import com.zooid.app.ui.theme.MabisDarkBackground
import com.zooid.app.ui.theme.MabisGreenPrimary
import com.zooid.app.ui.theme.TextPure
import com.zooid.app.ui.theme.TextSecondary
import com.zooid.app.ui.theme.TextTertiary
import kotlinx.coroutines.launch

/**
 * Kurumsal Hesap (Belediye veya Çiftlik Sahibi) Ekip Davet Etme Modalı.
 * Kayıtlı hesapların ID'leri aratılarak bireysel hesaplara (işçiler, veterinerler vb.) davet gönderilir.
 */
@Composable
fun InviteUserModal(
    isOpen: Boolean,
    onDismissRequest: () -> Unit,
    institutionId: String = "",
    institutionName: String = "",
    isStray: Boolean = true,
    sentInvitationsList: List<ApiInvitationItem> = emptyList(),
    onInvitationSent: (ApiInvitationItem) -> Unit = {}
) {
    if (!isOpen) return

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val apiClient = remember { ZooIdApiClient.GetInstance() }

    var selectedTabIndex by remember { mutableIntStateOf(0) } // 0: Kullanıcı Ara & Davet Et, 1: Gönderilen Davetler
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<ApiUserSearchResult>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    // Seçilen Davet Edilecek Kullanıcı
    var selectedTargetUser by remember { mutableStateOf<ApiUserSearchResult?>(null) }
    var selectedRole by remember { mutableStateOf(if (isStray) "Saha Ekibi" else "Çiftlik Bakım Personeli") }
    var invitationTitle by remember {
        mutableStateOf(if (isStray) "Biyometrik Kayıt Saha Ekibi Daveti" else "Damızlık Sürü Yönetim Daveti")
    }
    var invitationMessage by remember {
        mutableStateOf(
            if (isStray) {
                "$institutionName sokak hayvanları biyometrik kimliklendirme ve sağlık takip ekibimize davetlisiniz."
            } else {
                "$institutionName damızlık sürümüzün periyodik burun deseni tescili ve bakım ekibine davetlisiniz."
            }
        )
    }
    var isSendingInvitation by remember { mutableStateOf(false) }

    // Varsayılan Kullanıcıları İlk Açılışta Listele
    val triggerSearch = remember {
        { query: String ->
            coroutineScope.launch {
                isSearching = true
                when (val result = apiClient.SearchUsers(query.ifBlank { "*" })) {
                    is NetworkResult.Success -> {
                        searchResults = result.data
                    }
                    else -> {
                        searchResults = emptyList()
                        Toast.makeText(
                            context,
                            "Kullanıcı listesi alınamadı. Sunucu bağlantısını kontrol edin.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                isSearching = false
            }
        }
    }

    LaunchedEffect(Unit) {
        triggerSearch("*")
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f)
                .clip(RoundedCornerShape(24.dp))
                .background(MabisDarkBackground)
                .border(1.2.dp, MabisCyanSecondary.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                // =============================================================
                // ÜST BAŞLIK VE KAPAT BUTONU
                // =============================================================
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x2200E5FF))
                                .border(1.dp, MabisCyanSecondary.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_ui_users),
                                contentDescription = null,
                                tint = MabisCyanSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Ekip Davet Yönetimi",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPure
                            )
                            Text(
                                text = institutionName,
                                fontSize = 11.sp,
                                color = MabisCyanSecondary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0x22FFFFFF))
                            .clickable { onDismissRequest() }
                            .padding(8.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_ui_close),
                            contentDescription = "Kapat",
                            tint = TextPure,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // =============================================================
                // SEKMELER: Davet Et <-> Gönderilen Davetler
                // =============================================================
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF041E22))
                        .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selectedTabIndex == 0) MabisCyanSecondary else Color.Transparent)
                            .clickable { selectedTabIndex = 0 }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_ui_search),
                                contentDescription = null,
                                tint = if (selectedTabIndex == 0) Color(0xFF002228) else TextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Kullanıcı Ara & Davet Et",
                                fontSize = 11.5.sp,
                                fontWeight = if (selectedTabIndex == 0) FontWeight.Bold else FontWeight.Medium,
                                color = if (selectedTabIndex == 0) Color(0xFF002228) else TextSecondary
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selectedTabIndex == 1) MabisCyanSecondary else Color.Transparent)
                            .clickable { selectedTabIndex = 1 }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_ui_clipboard),
                                contentDescription = null,
                                tint = if (selectedTabIndex == 1) Color(0xFF002228) else TextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Gönderilen Davetler (${sentInvitationsList.size})",
                                fontSize = 11.5.sp,
                                fontWeight = if (selectedTabIndex == 1) FontWeight.Bold else FontWeight.Medium,
                                color = if (selectedTabIndex == 1) Color(0xFF002228) else TextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // =============================================================
                // SEKME 1: KULLANICI ARAMA VE DAVETİYE OLUŞTURMA
                // =============================================================
                if (selectedTabIndex == 0) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                    ) {
                        // 1. Arama Çubuğu
                        Text(
                            text = "Kullanıcı ID veya İsim ile Arayın:",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPure
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = {
                                    searchQuery = it
                                    triggerSearch(it)
                                },
                                placeholder = { Text("Örn: Ad soyad, e-posta veya kullanıcı ID", fontSize = 12.sp, color = TextTertiary) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MabisCyanSecondary,
                                    unfocusedBorderColor = BorderSubtle,
                                    focusedTextColor = TextPure,
                                    unfocusedTextColor = TextPure
                                )
                            )

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MabisCyanSecondary)
                                    .clickable { triggerSearch(searchQuery) }
                                    .padding(horizontal = 14.dp, vertical = 14.dp)
                            ) {
                                Text("Ara", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF002228))
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Bulunan Kullanıcılar Listesi
                        Text(
                            text = if (isSearching) "Kullanıcılar aranıyor..." else "Bulunan Hesaplar (${searchResults.size}):",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPure
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        searchResults.forEach { userItem ->
                            val isSelected = selectedTargetUser?.userId == userItem.userId
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { selectedTargetUser = userItem },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) Color(0xFF033136) else Color(0xFF012227)
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MabisCyanSecondary else BorderSubtle
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x2200E676))
                                            .border(1.dp, MabisGreenPrimary, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_ui_user),
                                            contentDescription = null,
                                            tint = MabisGreenPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = userItem.fullName,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = TextPure
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "#${userItem.userId}",
                                                fontSize = 10.sp,
                                                color = MabisCyanSecondary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Text(
                                            text = "${userItem.email} • ${userItem.location}",
                                            fontSize = 10.sp,
                                            color = TextSecondary
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isSelected) MabisGreenPrimary else Color(0x2200E5FF))
                                            .padding(horizontal = 8.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = if (isSelected) "Seçildi" else "Seç",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) Color(0xFF002228) else MabisCyanSecondary
                                        )
                                    }
                                }
                            }
                        }

                        // 2. Davetiye Ayrıntıları Formu (Eğer kullanıcı seçildiyse)
                        val targetUser = selectedTargetUser
                        if (targetUser != null) {
                            Spacer(modifier = Modifier.height(16.dp))
                            HorizontalDivider(color = BorderSubtle)
                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = "Davetiye Detayları (${targetUser.fullName}):",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MabisCyanSecondary
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            // Rol Seçimi
                            Text("Görev / Rol:", fontSize = 10.5.sp, color = TextTertiary)
                            Spacer(modifier = Modifier.height(4.dp))
                            val roles = listOf("Saha Ekibi", "Veteriner Sağlık", "İşletme Bakım", "Denetim & Tescil")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                roles.forEach { roleTitle ->
                                    val isRoleSelected = selectedRole == roleTitle
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isRoleSelected) MabisCyanSecondary else Color(0xFF021B1E))
                                            .border(1.dp, if (isRoleSelected) MabisCyanSecondary else BorderSubtle, RoundedCornerShape(8.dp))
                                            .clickable { selectedRole = roleTitle }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = roleTitle,
                                            fontSize = 10.5.sp,
                                            fontWeight = if (isRoleSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isRoleSelected) Color(0xFF002228) else TextSecondary
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Davetiye Başlığı
                            Text("Davet Başlığı:", fontSize = 10.5.sp, color = TextTertiary)
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = invitationTitle,
                                onValueChange = { invitationTitle = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MabisCyanSecondary,
                                    unfocusedBorderColor = BorderSubtle,
                                    focusedTextColor = TextPure,
                                    unfocusedTextColor = TextPure
                                )
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            // Davetiye Mesajı
                            Text("Davet Notu / Mesaj:", fontSize = 10.5.sp, color = TextTertiary)
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = invitationMessage,
                                onValueChange = { invitationMessage = it },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MabisCyanSecondary,
                                    unfocusedBorderColor = BorderSubtle,
                                    focusedTextColor = TextPure,
                                    unfocusedTextColor = TextPure
                                )
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            // "Davet Gönder" Aksiyon Butonu
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSendingInvitation) Color.Gray else MabisGreenPrimary)
                                    .clickable(enabled = !isSendingInvitation) {
                                        coroutineScope.launch {
                                            isSendingInvitation = true
                                            when (val sendResult = apiClient.SendInvitation(
                                                senderId = institutionId,
                                                senderName = institutionName,
                                                senderType = if (isStray) "municipality" else "farm_owner",
                                                recipientUserId = targetUser.userId,
                                                title = invitationTitle.trim(),
                                                message = invitationMessage.trim(),
                                                role = selectedRole
                                            )) {
                                                is NetworkResult.Success -> {
                                                    onInvitationSent(sendResult.data)
                                                    Toast.makeText(
                                                        context,
                                                        "${targetUser.fullName} kullanıcısına davetiye gönderildi!",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                    selectedTargetUser = null
                                                    selectedTabIndex = 1
                                                }
                                                else -> {
                                                    val errorMessage = if (sendResult is NetworkResult.Error) {
                                                        sendResult.errorMessage
                                                    } else {
                                                        "Sunucuya bağlanılamadığı için davetiye gönderilemedi."
                                                    }
                                                    Toast.makeText(
                                                        context,
                                                        errorMessage,
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                            isSendingInvitation = false
                                        }
                                    }
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_ui_mail),
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = Color(0xFF002228)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isSendingInvitation) "Gönderiliyor..." else "Davetiyeyi Gönder",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF002228)
                                    )
                                }
                            }
                        }
                    }
                }

                // =============================================================
                // SEKME 2: GÖNDERİLEN DAVETLER LİSTESİ
                // =============================================================
                if (selectedTabIndex == 1) {
                    if (sentInvitationsList.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_ui_inbox),
                                    contentDescription = null,
                                    modifier = Modifier.size(34.dp),
                                    tint = TextSecondary.copy(alpha = 0.6f)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Henüz gönderilen bir davetiye yok", fontSize = 13.sp, color = TextSecondary)
                                Text("Yukarıdaki 'Kullanıcı Ara' sekmesinden davet gönderebilirsiniz.", fontSize = 10.5.sp, color = TextTertiary)
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(sentInvitationsList) { invItem ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF012227)),
                                    border = BorderStroke(1.dp, BorderSubtle)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_ui_user),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp),
                                                    tint = MabisCyanSecondary
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = invItem.recipientName,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = TextPure
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "#${invItem.recipientUserId}",
                                                    fontSize = 10.sp,
                                                    color = MabisCyanSecondary
                                                )
                                            }

                                            // Durum Rozeti
                                            val statusBadgeColor = when (invItem.status) {
                                                "accepted" -> Color(0xFF00E676)
                                                "rejected" -> Color(0xFFEF4444)
                                                "cancelled" -> Color.Gray
                                                else -> Color(0xFFFF9100)
                                            }
                                            val statusBadgeText = when (invItem.status) {
                                                "accepted" -> "Kabul Edildi"
                                                "rejected" -> "Reddedildi"
                                                "cancelled" -> "İptal"
                                                else -> "Beklemede"
                                            }

                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(statusBadgeColor.copy(alpha = 0.18f))
                                                    .border(0.8.dp, statusBadgeColor.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(statusBadgeColor)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(statusBadgeText, fontSize = 9.5.sp, color = statusBadgeColor, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(text = invItem.title, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = MabisCyanSecondary)
                                        Text(text = invItem.message, fontSize = 10.5.sp, color = TextSecondary)

                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(text = "Görev: ${invItem.role}", fontSize = 10.sp, color = MabisGreenPrimary, fontWeight = FontWeight.Medium)
                                            Text(text = invItem.createdAt, fontSize = 9.sp, color = TextTertiary)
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
