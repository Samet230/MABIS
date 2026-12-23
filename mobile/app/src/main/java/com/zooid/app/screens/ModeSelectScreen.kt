package com.zooid.app.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zooid.app.R
import com.zooid.app.ZooIdApplication
import com.zooid.app.data.preferences.UserPreferencesRepository
import com.zooid.app.data.preferences.userPreferencesDataStore
import com.zooid.app.ui.components.MabisHtmlModeSelectionRow
import com.zooid.app.ui.components.MabisModeActionButton
import com.zooid.app.ui.components.mabisTactilePress
import com.zooid.app.ui.theme.BorderSubtle
import com.zooid.app.ui.theme.MabisCyanSecondary
import com.zooid.app.ui.theme.MabisDarkBackground
import com.zooid.app.ui.theme.MabisGreenPrimary
import com.zooid.app.ui.theme.TextPure
import com.zooid.app.ui.theme.TextSecondary
import kotlinx.coroutines.launch

/**
 * ZooID (MABIS) - Yeni Kullanım Seçim Ekranı.
 *
 * Kullanıcının sağladığı çiftlik, inek ve kedi/köpek temalı dikey arka plan
 * görseli ile yeni cam efektli Büyükbaş ve Sokak Hayvanları seçim butonlarını barındırır.
 */
@Composable
fun ModeSelectScreen(
    onModeSelected: (String) -> Unit,
    onNavigateBack: () -> Unit = {},
    preferencesRepository: UserPreferencesRepository? = null
) {
    val context = LocalContext.current
    val effectiveRepository = remember(preferencesRepository) {
        preferencesRepository
            ?: (context.applicationContext as? ZooIdApplication)?.userPreferencesRepository
            ?: UserPreferencesRepository(context.userPreferencesDataStore)
    }

    val coroutineScope = rememberCoroutineScope()
    var isSelecting by remember { mutableStateOf(false) }

    fun selectMode(modeKey: String) {
        if (isSelecting) return
        isSelecting = true
        coroutineScope.launch {
            try {
                effectiveRepository.saveSelectedMode(modeKey)
            } finally {
                isSelecting = false
                onModeSelected(modeKey)
            }
        }
    }

    Scaffold(
        containerColor = MabisDarkBackground
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MabisDarkBackground)
                .padding(innerPadding)
        ) {
            // =========================================================================
            // 1. ARKA PLAN GÖRSELİ (Ekran genişliğine göre tam ölçeklendirilmiş, sıfır kırpma)
            // =========================================================================
            Image(
                painter = painterResource(id = R.drawable.mabis_modeselect_bg),
                contentDescription = "MABIS Kullanım Seçim Arka Planı",
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                contentScale = ContentScale.FillWidth
            )

            // Alt Yumuşak Gradyan (Arka planın altıyla kesintisiz uyum)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, MabisDarkBackground)
                        )
                    )
            )

            // =========================================================================
            // 2. İÇERİK KATMANI (Hero Alanı + Yeni Mod Seçim Butonları)
            // =========================================================================
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                // Üst Bar: Geri Dönüş Butonu
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0xAA001F24))
                        .border(1.dp, Color(0x5500E676), CircleShape)
                        .mabisTactilePress { onNavigateBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Geri",
                        tint = TextPure,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Hayvanların ve çiftlik manzarasının rahatça görünmesi için üst boşluk
                Spacer(modifier = Modifier.height(115.dp))

                // Başlık & Açıklama (Arka planın koyu zemin alanında pırıl pırıl parlar)
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Kullanım Amacını Seçin",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPure,
                        letterSpacing = (-0.4).sp
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "İşlemlerinize uygun yönetim modunu belirleyin.",
                        fontSize = 12.5.sp,
                        color = TextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // =====================================================================
                // MOD SEÇİM BUTONLARI (MABIS Mod Butonları.html Spesifikasyonu)
                // =====================================================================
                MabisHtmlModeSelectionRow(
                    onCattleSelected = { selectMode(UserPreferencesRepository.MODE_CATTLE) },
                    onStraySelected = { selectMode(UserPreferencesRepository.MODE_STRAY) },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(20.dp))

                // =====================================================================
                // HUD BİLGİLENDİRME KUTUSU
                // =====================================================================
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xCC001D22))
                        .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MabisCyanSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Seçtiğiniz modu dilediğiniz zaman uygulama içerisindeki profil veya menü üzerinden değiştirebilirsiniz.",
                            fontSize = 11.5.sp,
                            color = TextSecondary,
                            lineHeight = 16.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

