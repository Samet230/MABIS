package com.zooid.app.screens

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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zooid.app.R
import com.zooid.app.ui.components.MabisAnimalModeCard
import com.zooid.app.ui.components.MabisHtmlModeSelectionRow
import com.zooid.app.ui.components.MabisLiquidGlassBorderBrush
import com.zooid.app.ui.components.MabisModeActionButton
import com.zooid.app.ui.components.ModeFeatureItem
import com.zooid.app.ui.components.mabisTactilePress
import com.zooid.app.ui.theme.BorderMedium
import com.zooid.app.ui.theme.BorderSubtle
import com.zooid.app.ui.theme.MabisCardSurface
import com.zooid.app.ui.theme.MabisCyanSecondary
import com.zooid.app.ui.theme.MabisDarkBackground
import com.zooid.app.ui.theme.MabisGreenPrimary
import com.zooid.app.ui.theme.TextPrimary
import com.zooid.app.ui.theme.TextPure
import com.zooid.app.ui.theme.TextSecondary
import com.zooid.app.ui.theme.TextTertiary

/**
 * ZooID (MABIS) - Resmi Açılış ve Biyometrik Ana Ekranı (Welcome Screen).
 *
 * Kullanıcı direkt bu ilk sayfayı görür:
 * 1. Üst hero alanı: Pastoral arka plan illüstrasyonu temiz şekilde gösterilir;
 *    arka plandaki logo ve yazıların üstüne hiçbir şey çizilmez veya yazılmaz.
 *    Yalnızca sağ üstteki bildirim zili alanına dokunulduğunda yönetici/bildirim açılır.
 * 2. Kartlar alanı: Referans görseldeki gibi iki kart gösterilir fakat bu ekranda
 *    tıklanabilir değildir (kullanıcı yönergeleri gereği önizlemedir).
 * 3. Hızlı işlem ve aksiyon butonları: Kullanıcı "Hemen Başla" veya "Misafir Olarak Devam Et"
 *    butonuyla kartların dikey (alt alta) ve tıklanabilir olduğu yeni Kullanım Amacı ekranına geçer.
 */
@Composable
fun WelcomeScreen(
    onNavigateToModeSelect: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onContinueAsGuest: () -> Unit = onNavigateToModeSelect,
    onNavigateToGallery: () -> Unit = {},
    onNavigateToAdmin: () -> Unit = {},
    onModeSelected: (String) -> Unit = {}
) {
    Scaffold(
        containerColor = MabisDarkBackground
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MabisDarkBackground)
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            // =========================================================================
            // 1. ÜST HERO ALANI (Pastoral Manzara, Logo ve Slogan Arka Planda Hazırdır)
            // Kural: Arka plandaki yazıların ve logonun üstüne ASLA bir şey çizilmez/yazılmaz!
            // =========================================================================
            Box(
                modifier = Modifier.fillMaxWidth()
            ) {
                // Saf arka plan görseli (Logo, başlık, bildirim zili ve slogan dahildir)
                Image(
                    painter = painterResource(id = R.drawable.mabis_hero_landscape),
                    contentDescription = "MABIS Pastoral Hero",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth()
                )

                // Görselin üstüne hiçbir şey ÇİZİLMEZ veya YAZILMAZ.
                // Sadece sağ üst köşedeki bildirim ziline dokunabilmek için görünmez dokunma alanı:
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 16.dp)
                        .size(46.dp)
                        .clip(CircleShape)
                        .clickable { onNavigateToAdmin() }
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // =========================================================================
            // 2. MOD SEÇİM BUTONLARI (MABIS Mod Butonları.html Spesifikasyonu)
            // =========================================================================
            MabisHtmlModeSelectionRow(
                onCattleSelected = { onModeSelected("cattle") },
                onStraySelected = { onModeSelected("stray") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(18.dp))

            // =========================================================================
            // 3. AKSİYON BUTONLARI (Hemen Başla / Misafir Devam Et)
            // =========================================================================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // HEMEN BAŞLA (Gradient Pill Buton -> Giriş Yap Ekranına Geçer)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .mabisTactilePress(pressedScale = 0.97f, onClick = onNavigateToLogin)
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    MabisGreenPrimary,
                                    Color(0xFF26E2B3),
                                    MabisCyanSecondary
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.White.copy(alpha = 0.35f), Color.Transparent)
                            ),
                            shape = RoundedCornerShape(26.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(0x33000000)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = Color(0xFF0B1F1E),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Hemen Başla",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF071B19)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = Color(0xFF071B19),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // MİSAFİR OLARAK DEVAM ET (Ghost Button)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .mabisTactilePress(pressedScale = 0.97f, onClick = onContinueAsGuest)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0x55142227))
                        .border(1.dp, MabisLiquidGlassBorderBrush, RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Misafir Olarak Devam Et",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // =========================================================================
            // 5. RESMİ DESTEK ALT BİLGİSİ
            // =========================================================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = BorderSubtle,
                    thickness = 0.8.dp
                )
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.mabis_paw_logo),
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "T.C. Tarım ve Orman Bakanlığı\nDesteğiyle",
                        fontSize = 9.5.sp,
                        color = TextTertiary,
                        textAlign = TextAlign.Center,
                        lineHeight = 12.sp
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = BorderSubtle,
                    thickness = 0.8.dp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
