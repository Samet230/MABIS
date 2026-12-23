package com.zooid.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zooid.app.R
import com.zooid.app.ui.theme.MabisCyanSecondary
import com.zooid.app.ui.theme.MabisGreenPrimary
import com.zooid.app.ui.theme.TextPrimary
import com.zooid.app.ui.theme.TextPure
import com.zooid.app.ui.theme.TextSecondary

/**
 * Alt çubuktaki 3 özellik maddesi için veri modeli.
 */
data class ModeFeatureItem(
    val iconEmoji: String,
    val label: String
)

/**
 * ZooID (MABIS) - Biyometrik Kullanıcı Amacı & Mod Kartı.
 *
 * Referans tasarım spesifikasyonundaki yeşil ve turkuaz kartların birebir
 * Jetpack Compose uygulamasıdır. Köşe HUD vizörü, pati rozeti, ok yönlendirme butonu
 * ve dikey bölücülü 3 alt rozeti içerir.
 */
@Composable
fun MabisAnimalModeCard(
    title: String,
    subtitle: String,
    artDrawableId: Int,
    accentColor: Color,
    containerBgColor: Color,
    features: List<ModeFeatureItem>,
    isPawTopRight: Boolean,
    modifier: Modifier = Modifier,
    isClickable: Boolean = true,
    isStackedLayout: Boolean = false,
    onClick: () -> Unit = {}
) {
    val cardShape = RoundedCornerShape(22.dp)
    val cardBorderBrush = Brush.linearGradient(
        colors = listOf(
            accentColor.copy(alpha = 0.65f),
            accentColor.copy(alpha = 0.20f),
            accentColor.copy(alpha = 0.45f)
        )
    )

    Card(
        modifier = modifier
            .clip(cardShape)
            .then(
                if (isClickable) {
                    Modifier.clickable { onClick() }
                } else {
                    Modifier
                }
            ),
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = containerBgColor),
        border = BorderStroke(width = 1.4.dp, brush = cardBorderBrush)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (isStackedLayout) 14.dp else 10.dp)
        ) {
            // =====================================================================
            // 1. İLLÜSTRASYON ALANI (Görsel + HUD Vizör + Pati Rozeti)
            // =====================================================================
            val illustrationHeight = if (isStackedLayout) 130.dp else 98.dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(illustrationHeight)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF041214))
                    .border(
                        width = 1.dp,
                        color = accentColor.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(14.dp)
                    )
            ) {
                // Hayvan Görseli (İnek veya Kedi/Köpek)
                Image(
                    painter = painterResource(id = artDrawableId),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Sol Üst Kamera HUD Köşe Çizgisi (Vizör Efekti)
                HudCornerBracket(
                    bracketColor = accentColor.copy(alpha = 0.85f),
                    bracketLength = if (isStackedLayout) 18.dp else 14.dp,
                    strokeWidth = 2.dp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                )

                // Yuvarlak Pati Rozeti (Cattle: Sağ Orta / Stray: Sağ Üst)
                val pawAlignment = if (isPawTopRight) Alignment.TopEnd else Alignment.CenterEnd
                Box(
                    modifier = Modifier
                        .align(pawAlignment)
                        .padding(8.dp)
                        .size(if (isStackedLayout) 30.dp else 24.dp)
                        .clip(CircleShape)
                        .background(Color(0x77071A1B))
                        .border(1.dp, accentColor.copy(alpha = 0.75f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.mabis_paw_logo),
                        contentDescription = "Pati",
                        modifier = Modifier.size(if (isStackedLayout) 16.dp else 13.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isStackedLayout) 12.dp else 8.dp))

            // =====================================================================
            // 2. ORTA BÖLÜM (Başlık, Açıklama ve Dairesel Ok Butonu)
            // =====================================================================
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = if (isStackedLayout) 16.5.sp else 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure,
                        letterSpacing = (-0.3).sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        fontSize = if (isStackedLayout) 11.5.sp else 9.5.sp,
                        color = TextSecondary,
                        lineHeight = if (isStackedLayout) 15.sp else 12.5.sp,
                        minLines = 2,
                        maxLines = 2
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Dairesel Ok Butonu
                val arrowSize = if (isStackedLayout) 36.dp else 26.dp
                Box(
                    modifier = Modifier
                        .size(arrowSize)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f))
                        .border(1.2.dp, accentColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Moda Git",
                        tint = accentColor,
                        modifier = Modifier.size(if (isStackedLayout) 18.dp else 14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isStackedLayout) 12.dp else 8.dp))

            // İnce Ayırıcı Çizgi
            HorizontalDivider(
                color = accentColor.copy(alpha = 0.15f),
                thickness = 0.8.dp
            )

            Spacer(modifier = Modifier.height(if (isStackedLayout) 10.dp else 6.dp))

            // =====================================================================
            // 3. ALT BÖLÜM (Dikey Bölücülerle 3 Özellik Rozeti)
            // =====================================================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                features.forEachIndexed { index, featureItem ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = featureItem.iconEmoji,
                            fontSize = if (isStackedLayout) 14.sp else 11.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = featureItem.label,
                            fontSize = if (isStackedLayout) 10.5.sp else 8.sp,
                            fontWeight = FontWeight.Medium,
                            color = accentColor.copy(alpha = 0.95f),
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }

                    // Maddeler Arası Dikey Bölücü Çizgi
                    if (index < features.lastIndex) {
                        Box(
                            modifier = Modifier
                                .width(0.8.dp)
                                .height(if (isStackedLayout) 22.dp else 16.dp)
                                .background(accentColor.copy(alpha = 0.28f))
                        )
                    }
                }
            }
        }
    }
}

/**
 * Kamera / HUD köşe vizör çizgisi bileşeni
 */
@Composable
private fun HudCornerBracket(
    bracketColor: Color,
    bracketLength: Dp,
    strokeWidth: Dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(bracketLength)) {
        val strokePx = strokeWidth.toPx()
        val lengthPx = size.width

        // Üst yatay çizgi
        drawLine(
            color = bracketColor,
            start = Offset(0f, 0f),
            end = Offset(lengthPx, 0f),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )
        // Sol dikey çizgi
        drawLine(
            color = bracketColor,
            start = Offset(0f, 0f),
            end = Offset(0f, lengthPx),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )
    }
}
