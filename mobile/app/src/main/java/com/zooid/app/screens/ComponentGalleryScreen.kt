package com.zooid.app.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zooid.app.ui.components.BottomNavItem
import com.zooid.app.ui.components.CornerBracketFrame
import com.zooid.app.ui.components.GhostButton
import com.zooid.app.ui.components.LabeledField
import com.zooid.app.ui.components.ModeCard
import com.zooid.app.ui.components.PrimaryButton
import com.zooid.app.ui.components.StatusChip
import com.zooid.app.ui.components.StatusSeverity
import com.zooid.app.ui.components.ZooIdBottomNav
import com.zooid.app.ui.theme.BackgroundLight
import com.zooid.app.ui.theme.BrandPrimary
import com.zooid.app.ui.theme.TextPrimary
import com.zooid.app.ui.theme.TextSecondary

@Composable
fun ComponentGalleryScreen(
    onNavigateBack: () -> Unit = {}
) {
    var isButtonLoading by remember { mutableStateOf(false) }
    var selectedModeKey by remember { mutableStateOf("cattle") }
    var sampleInputText by remember { mutableStateOf("TR-42-0091823") }
    var hasFieldError by remember { mutableStateOf(false) }
    var currentNavRoute by remember { mutableStateOf("home") }

    val bottomNavItems = listOf(
        BottomNavItem(route = "home", label = "Ana Sayfa", icon = Icons.Default.Home),
        BottomNavItem(route = "scan", label = "Tarama", icon = Icons.Default.Search),
        BottomNavItem(route = "profile", label = "Ahır/Kayıt", icon = Icons.Default.AccountBox),
        BottomNavItem(route = "settings", label = "Ayarlar", icon = Icons.Default.Settings)
    )

    Scaffold(
        bottomBar = {
            ZooIdBottomNav(
                items = bottomNavItems,
                currentRoute = currentNavRoute,
                onItemClick = { currentNavRoute = it }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BackgroundLight)
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Text(
                text = "ZooID Tasarım Sistemi Galerisi",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = BrandPrimary
            )
            Text(
                text = "Mobil arayüz temel bileşenleri ve durumları",
                fontSize = 14.sp,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(24.dp))

            // 1. Primary & Ghost Buttons
            SectionHeader(title = "1. Butonlar (Buttons)")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = "Yükleniyor Durumu:", fontSize = 14.sp, color = TextPrimary)
                Switch(
                    checked = isButtonLoading,
                    onCheckedChange = { isButtonLoading = it }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            PrimaryButton(
                text = "Biyometrik Kaydı Başlat",
                onClick = { /* Demo Action */ },
                isLoading = isButtonLoading,
                icon = Icons.Default.Check
            )

            Spacer(modifier = Modifier.height(12.dp))

            GhostButton(
                text = "Geri Dön / İptal Et",
                onClick = onNavigateBack,
                icon = Icons.Default.Info
            )

            Spacer(modifier = Modifier.height(24.dp))

            // 2. Status Chips
            SectionHeader(title = "2. Durum Rozetleri (Status Chips)")
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StatusChip(label = "Doğrulandı", severity = StatusSeverity.Success)
                StatusChip(label = "Düşük Işık", severity = StatusSeverity.Warning)
                StatusChip(label = "Bulanık", severity = StatusSeverity.Error)
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StatusChip(label = "Sığır (Muzzle)", severity = StatusSeverity.Info)
                StatusChip(label = "Taslak Kayıt", severity = StatusSeverity.Neutral)
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 3. Mode Cards
            SectionHeader(title = "3. Mod Kartları (Mode Cards)")
            ModeCard(
                title = "Büyükbaş Sığır Modu",
                description = "Burun deseni ile çiftlik ve sürü biyometrik kaydı ve tanıma",
                selected = selectedModeKey == "cattle",
                onClick = { selectedModeKey = "cattle" },
                badgeText = "Varyant A",
                badgeSeverity = StatusSeverity.Info
            )

            Spacer(modifier = Modifier.height(12.dp))

            ModeCard(
                title = "Sokak Hayvanları Modu",
                description = "Köpek ve kedi yüz/burun biyometrisi, ortak harita ve bölge takibi",
                selected = selectedModeKey == "stray",
                onClick = { selectedModeKey = "stray" },
                badgeText = "Topluluk",
                badgeSeverity = StatusSeverity.Success
            )

            Spacer(modifier = Modifier.height(24.dp))

            // 4. Labeled Text Field
            SectionHeader(title = "4. Metin Giriş Alanı (Labeled Field)")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = "Hata Durumunu Simüle Et:", fontSize = 14.sp, color = TextPrimary)
                Switch(
                    checked = hasFieldError,
                    onCheckedChange = { hasFieldError = it }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LabeledField(
                label = "TÜRKVET / Hayvan Küpe Numarası",
                value = sampleInputText,
                onValueChange = { sampleInputText = it },
                placeholder = "Örn: TR-42-0091823",
                isError = hasFieldError,
                errorMessage = "Geçersiz küpe formatı (TR-XX-XXXXXXX olmalıdır).",
                helperText = "12 haneli resmi bakanlık küpe numarası",
                leadingIcon = Icons.Default.Info
            )

            Spacer(modifier = Modifier.height(24.dp))

            // 5. Corner Bracket Frame (Viewfinder overlay)
            SectionHeader(title = "5. Kamera Vizör Çerçevesi (Corner Bracket Frame)")
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BackgroundLight)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                CornerBracketFrame(
                    modifier = Modifier.fillMaxWidth(),
                    bracketLength = 32.dp,
                    strokeWidth = 3.dp,
                    guideText = "Burun desenini çerçeve içine hizalayın"
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Column {
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = TextSecondary.copy(alpha = 0.2f), thickness = 1.dp)
        Spacer(modifier = Modifier.height(12.dp))
    }
}
