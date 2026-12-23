package com.zooid.app.ui.components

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zooid.app.R
import com.zooid.app.ui.theme.MabisCyanSecondary
import com.zooid.app.ui.theme.MabisGreenPrimary
import com.zooid.app.ui.theme.TextPure

/**
 * MABIS Mod Butonları.html dosyasındaki özellik yuvası modeli.
 */
data class MabisModeFeature(
    val iconResId: Int,
    val label: String
)

/**
 * MABIS Mod Butonları.html spesifikasyonunun birebir Jetpack Compose uygulaması.
 *
 * Referans HTML Özellikleri:
 * - .card: border-radius 26px, padding 12px, border 1.5px (accent 70%), gradient background
 * - .art: aspect-ratio ~1.48, border-radius 16px, border 1.5px (accent 80%)
 * - .paw: sağ alt köşe 26px rozet, paw SVG ikonu
 * - h2: 15px bold başlık
 * - .row: açıklama metni + 34px yuvarlak ok butonu (.go)
 * - .feats: 3 sütunlu alt panel (background #00000066, border 1px accent 35%),
 *   aralarda 1px dikey bölücü çizgi, 16px SVG ikonu + 8.5px metin
 */
@Composable
fun MabisHtmlModeCard(
    title: String,
    subtitle: String,
    artDrawableId: Int,
    accentColor: Color,
    features: List<MabisModeFeature>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(26.dp)
    val cardGradient = Brush.linearGradient(
        colors = listOf(
            accentColor.copy(alpha = 0.24f),
            Color(0xFF0B1F1E),
            Color(0xFF0B1F1E)
        )
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .mabisTactilePress(pressedScale = 0.97f, onClick = onClick)
            .clip(cardShape),
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0B1F1E)),
        border = BorderStroke(width = 1.5.dp, color = accentColor.copy(alpha = 0.72f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardGradient)
                .padding(12.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // 1. Üst Görsel Alanı (.art) + Sağ Alt Köşe Pati Rozeti (.paw)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.48f)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.5.dp, accentColor.copy(alpha = 0.80f), RoundedCornerShape(16.dp))
                ) {
                    Image(
                        painter = painterResource(id = artDrawableId),
                        contentDescription = title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )

                    // .paw rozeti
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(0xCC0B1F1E))
                            .border(1.dp, accentColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_mabis_paw),
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 2. Başlık (h2)
                Text(
                    text = title,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure,
                    lineHeight = 18.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(5.dp))

                // 3. Açıklama ve Yönlendirme Oku (.row & .go)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = subtitle,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        color = Color(0xFFD6E4DC),
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    // .go Yuvarlak Ok Butonu
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.14f))
                            .border(1.5.dp, accentColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Seç",
                            tint = accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 4. Alt Özellikler Paneli (.feats)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0x66000000))
                        .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                        .padding(vertical = 8.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    features.forEachIndexed { index, feat ->
                        if (index > 0) {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(26.dp)
                                    .background(accentColor.copy(alpha = 0.35f))
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = feat.iconResId),
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = feat.label,
                                fontSize = 8.sp,
                                color = Color(0xFFE8F1EE),
                                textAlign = TextAlign.Center,
                                lineHeight = 10.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * MABIS Mod Butonları.html'deki .wrap ızgarasını (yan yana 2 kart) çizer.
 */
@Composable
fun MabisHtmlModeSelectionRow(
    onCattleSelected: () -> Unit,
    onStraySelected: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cattleFeatures = listOf(
        MabisModeFeature(R.drawable.ic_mabis_herd, "Sürü Yönetimi"),
        MabisModeFeature(R.drawable.ic_mabis_syringe, "Aşı Takibi"),
        MabisModeFeature(R.drawable.ic_mabis_shield_check, "Sağlık Geçmişi")
    )

    val strayFeatures = listOf(
        MabisModeFeature(R.drawable.ic_mabis_id_badge, "Künye"),
        MabisModeFeature(R.drawable.ic_mabis_location_pin, "Lokasyon"),
        MabisModeFeature(R.drawable.ic_mabis_municipality, "Belediyeye İhbar")
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        // KART 1: BÜYÜKBAŞ HAYVANLAR (Yeşil)
        MabisHtmlModeCard(
            title = "Büyükbaş Hayvanlar",
            subtitle = "Küpe, pasaport ve kimlik bilgileri ile tam takip.",
            artDrawableId = R.drawable.mabis_card_cattle_art,
            accentColor = MabisGreenPrimary,
            features = cattleFeatures,
            onClick = onCattleSelected,
            modifier = Modifier.weight(1f)
        )

        // KART 2: SOKAK HAYVANLARI (Camgöbeği/Cyan)
        MabisHtmlModeCard(
            title = "Sokak Hayvanları",
            subtitle = "Yaşam alanı, sağlık ve rehber takibi.",
            artDrawableId = R.drawable.mabis_card_stray_art,
            accentColor = MabisCyanSecondary,
            features = strayFeatures,
            onClick = onStraySelected,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Geriye dönük uyumluluk için alias fonksiyon.
 */
@Composable
fun MabisModeActionButton(
    title: String,
    subtitle: String,
    iconEmoji: String,
    tags: List<String>,
    accentColor: Color,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isClickable: Boolean = true
) {
    val isCattle = title.contains("Büyükbaş", ignoreCase = true)
    val artRes = if (isCattle) R.drawable.mabis_card_cattle_art else R.drawable.mabis_card_stray_art
    val features = if (isCattle) {
        listOf(
            MabisModeFeature(R.drawable.ic_mabis_herd, "Sürü Yönetimi"),
            MabisModeFeature(R.drawable.ic_mabis_syringe, "Aşı Takibi"),
            MabisModeFeature(R.drawable.ic_mabis_shield_check, "Sağlık Geçmişi")
        )
    } else {
        listOf(
            MabisModeFeature(R.drawable.ic_mabis_id_badge, "Künye"),
            MabisModeFeature(R.drawable.ic_mabis_location_pin, "Lokasyon"),
            MabisModeFeature(R.drawable.ic_mabis_municipality, "Belediyeye İhbar")
        )
    }
    val effectiveOnClick: () -> Unit = if (isClickable) onClick else ({})

    MabisHtmlModeCard(
        title = title,
        subtitle = subtitle,
        artDrawableId = artRes,
        accentColor = accentColor,
        features = features,
        onClick = effectiveOnClick,
        modifier = modifier
    )
}
