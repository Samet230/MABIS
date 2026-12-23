package com.zooid.app.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
 * Bireysel Hesap (İşçiler, Veterinerler, Saha Personeli) Davet Gelen Kutusu Modalı.
 * Belediye veya çiftlik sahiplerinden gelen ekip davetiyeleri burada listelenir,
 * kullanıcı tek dokunuşla daveti kabul edebilir veya reddedebilir.
 */
@Composable
fun InvitationInboxModal(
    isOpen: Boolean,
    onDismissRequest: () -> Unit,
    userId: String = "",
    inboxInvitations: List<ApiInvitationItem>,
    onInvitationStatusChanged: (String, String) -> Unit = { _, _ -> }
) {
    if (!isOpen) return

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val apiClient = remember { ZooIdApiClient.GetInstance() }

    var selectedFilterIndex by remember { mutableIntStateOf(0) } // 0: Tümü, 1: Bekleyenler, 2: Kabul Edilenler
    var actionInProgressId by remember { mutableStateOf<String?>(null) }

    val filteredList = remember(inboxInvitations, selectedFilterIndex) {
        when (selectedFilterIndex) {
            1 -> inboxInvitations.filter { it.status == "pending" }
            2 -> inboxInvitations.filter { it.status == "accepted" }
            else -> inboxInvitations
        }
    }

    val pendingCount = inboxInvitations.count { it.status == "pending" }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.85f)
                .clip(RoundedCornerShape(24.dp))
                .background(MabisDarkBackground)
                .border(1.2.dp, MabisGreenPrimary.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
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
                                .background(Color(0x2200E676))
                                .border(1.dp, MabisGreenPrimary.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_ui_inbox),
                                contentDescription = "Davet Kutusu",
                                tint = MabisGreenPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Davet Gelen Kutusu",
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPure
                                )
                                if (pendingCount > 0) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFFFF9100))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "$pendingCount Yeni",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF002228)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Kullanıcı ID: #$userId",
                                fontSize = 10.5.sp,
                                color = MabisCyanSecondary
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
                // FİLTRELEME HAP BUTONLARI (Tümü, Bekleyenler, Onaylananlar)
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
                    val filterLabels = listOf(
                        "Tümü (${inboxInvitations.size})",
                        "Bekleyenler ($pendingCount)",
                        "Onaylananlar (${inboxInvitations.count { it.status == "accepted" }})"
                    )

                    filterLabels.forEachIndexed { index, label ->
                        val isSelected = selectedFilterIndex == index
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) MabisGreenPrimary else Color.Transparent)
                                .clickable { selectedFilterIndex = index }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 10.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color(0xFF002228) else TextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // =============================================================
                // GELEN DAVETİYELER LİSTESİ
                // =============================================================
                if (filteredList.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_ui_inbox),
                                contentDescription = null,
                                tint = TextTertiary,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (selectedFilterIndex == 1) "Bekleyen davetiniz bulunmuyor" else "Henüz bir davet bulunmuyor",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPure
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Kurumlar profil ID'nizi (#$userId) aratarak davet gönderebilir.",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredList) { invItem ->
                            val isPending = invItem.status == "pending"
                            val isAccepted = invItem.status == "accepted"
                            val isRejected = invItem.status == "rejected"
                            val isOperating = actionInProgressId == invItem.id

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isPending) Color(0xFF012C33) else Color(0xFF012025)
                                ),
                                border = BorderStroke(
                                    1.2.dp,
                                    if (isPending) MabisCyanSecondary.copy(alpha = 0.8f) else BorderSubtle
                                )
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    // 1. Gönderen Kurum Başlığı & Durum Rozeti
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                painter = painterResource(if (invItem.senderType == "municipality") R.drawable.ic_ui_building else R.drawable.ic_ui_home),
                                                contentDescription = null,
                                                tint = MabisCyanSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column {
                                                Text(
                                                    text = invItem.senderName,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = TextPure
                                                )
                                                Text(
                                                    text = if (invItem.senderType == "municipality") "Belediye Yönetimi" else "Çiftlik İşletmesi",
                                                    fontSize = 10.sp,
                                                    color = MabisCyanSecondary
                                                )
                                            }
                                        }

                                        // Durum Rozeti
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    if (isAccepted) Color(0x2200E676)
                                                    else if (isRejected) Color(0x22EF4444)
                                                    else Color(0x33FF9100)
                                                )
                                                .border(
                                                    0.8.dp,
                                                    if (isAccepted) MabisGreenPrimary
                                                    else if (isRejected) Color(0xFFEF4444)
                                                    else Color(0xFFFF9100),
                                                    RoundedCornerShape(8.dp)
                                                )
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isAccepted) MabisGreenPrimary
                                                            else if (isRejected) Color(0xFFEF4444)
                                                            else Color(0xFFFF9100)
                                                        )
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = if (isAccepted) "Kabul Edildi"
                                                    else if (isRejected) "Reddedildi"
                                                    else "Beklemede",
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isAccepted) MabisGreenPrimary
                                                    else if (isRejected) Color(0xFFEF4444)
                                                    else Color(0xFFFF9100)
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // 2. Davet Başlığı & Görev
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = invItem.title,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPure
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0x1F00E5FF))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "Rol: ${invItem.role}",
                                                fontSize = 9.5.sp,
                                                color = MabisCyanSecondary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    // 3. Mesaj Kutusu
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF031D22))
                                            .border(0.8.dp, Color(0x2200E5FF), RoundedCornerShape(10.dp))
                                            .padding(10.dp)
                                    ) {
                                        Text(
                                            text = "\"${invItem.message}\"",
                                            fontSize = 11.sp,
                                            color = TextSecondary,
                                            lineHeight = 16.sp
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    // Tarih Satırı
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Gönderildi: ${invItem.createdAt}",
                                            fontSize = 9.5.sp,
                                            color = TextTertiary
                                        )
                                        if (invItem.respondedAt != null) {
                                            Text(
                                                text = "Yanıt: ${invItem.respondedAt}",
                                                fontSize = 9.5.sp,
                                                color = TextTertiary
                                            )
                                        }
                                    }

                                    // 4. Eylem Butonları (Yalnızca beklemedeyse)
                                    if (isPending) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            // Reddet Butonu
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                                    .background(Color(0x15EF4444))
                                                    .clickable(enabled = !isOperating) {
                                                        coroutineScope.launch {
                                                            actionInProgressId = invItem.id
                                                            apiClient.RespondToInvitation(invItem.id, "reject")
                                                            onInvitationStatusChanged(invItem.id, "rejected")
                                                            Toast.makeText(context, "Davetiye reddedildi.", Toast.LENGTH_SHORT).show()
                                                            actionInProgressId = null
                                                        }
                                                    }
                                                    .padding(vertical = 9.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "Reddet",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color(0xFFEF4444)
                                                )
                                            }

                                            // Kabul Et Butonu
                                            Box(
                                                modifier = Modifier
                                                    .weight(1.5f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(MabisGreenPrimary)
                                                    .clickable(enabled = !isOperating) {
                                                        coroutineScope.launch {
                                                            actionInProgressId = invItem.id
                                                            apiClient.RespondToInvitation(invItem.id, "accept")
                                                            onInvitationStatusChanged(invItem.id, "accepted")
                                                            Toast.makeText(
                                                                context,
                                                                "Tebrikler! ${invItem.senderName} ekibine başarıyla dahil oldunuz.",
                                                                Toast.LENGTH_LONG
                                                            ).show()
                                                            actionInProgressId = null
                                                        }
                                                    }
                                                    .padding(vertical = 9.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        painter = painterResource(id = R.drawable.ic_ui_check),
                                                        contentDescription = null,
                                                        tint = Color(0xFF002228),
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = if (isOperating) "İşleniyor..." else "Daveti Kabul Et",
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFF002228)
                                                    )
                                                }
                                            }
                                        }
                                    } else if (isAccepted) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0x1F00E676))
                                                .padding(vertical = 6.dp, horizontal = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${invItem.senderName} resmi ekip üyesisiniz.",
                                                fontSize = 10.5.sp,
                                                color = MabisGreenPrimary,
                                                fontWeight = FontWeight.SemiBold
                                            )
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
