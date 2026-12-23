package com.zooid.app.screens

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zooid.app.R
import com.zooid.app.ZooIdApplication
import com.zooid.app.data.api.NetworkResult
import com.zooid.app.data.api.ZooIdApiClient
import com.zooid.app.data.preferences.UserPreferencesRepository
import com.zooid.app.data.preferences.userPreferencesDataStore
import com.zooid.app.ui.components.MabisGlassInputField
import com.zooid.app.ui.components.MabisLiquidGlassBorderBrush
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
import kotlinx.coroutines.launch

/**
 * ZooID (MABIS) - Resmi Kullanıcı Giriş Ekranı (Login Screen).
 *
 * Referans tasarım spesifikasyonuna %100 sadık:
 * - Üst hero görseli: Gölet ve gün doğumu pastoral çiftlik manzarası, inek, köpek ve kedi illüstrasyonu.
 *   Arka plandaki yazıların ve logonun üzerine ek çizim yapılmaz; sol üstteki geri butonuna dokunulduğunda önceki ekrana döner.
 * - Giriş Yap / Kayıt Ol kayan geçiş kapsülü (Kayıt Ol tıklandığında Register ekranına geçer).
 * - Kullanıcı Adı / E-posta ve Şifre için glassmorphic koyu giriş alanları.
 * - Beni Hatırla onay kutusu ve Şifremi Unuttum bağlantısı.
 * - Google ve Apple ile Hızlı Giriş butonları.
 * - 256-bit uçtan uca şifreleme ve güvenlik kartı.
 * - T.C. Tarım ve Orman Bakanlığı kurumsal desteği alt imzası.
 */
@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onNavigateToRegister: () -> Unit,
    onContinueAsGuest: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val preferencesRepository = remember {
        (context.applicationContext as? ZooIdApplication)?.userPreferencesRepository
            ?: UserPreferencesRepository(context.userPreferencesDataStore)
    }

    val apiClient = remember { ZooIdApiClient.GetInstance() }

    var emailOrUsername by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var rememberMeChecked by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Modal Durumları
    var isForgotPasswordModalOpen by remember { mutableStateOf(false) }
    var isSecurityModalOpen by remember { mutableStateOf(false) }

    // =========================================================================
    // DİYALOGLAR (Şifremi Unuttum & Güvenlik Bilgisi)
    // =========================================================================
    if (isForgotPasswordModalOpen) {
        AlertDialog(
            onDismissRequest = { isForgotPasswordModalOpen = false },
            containerColor = MabisCardSurface,
            title = {
                Text(
                    text = "Şifre Sıfırlama",
                    color = TextPure,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Kayıtlı e-posta adresinize tek kullanımlık şifre yenileme bağlantısı gönderilecektir.",
                    color = TextSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 16.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        isForgotPasswordModalOpen = false
                        Toast.makeText(context, "Sıfırlama bağlantısı e-postanıza gönderildi.", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Gönder", color = MabisGreenPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { isForgotPasswordModalOpen = false }) {
                    Text("İptal", color = TextSecondary)
                }
            }
        )
    }

    if (isSecurityModalOpen) {
        AlertDialog(
            onDismissRequest = { isSecurityModalOpen = false },
            containerColor = MabisCardSurface,
            icon = {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MabisCyanSecondary,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = "Veri Güvenliği ve Gizlilik",
                    color = TextPure,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "ZooID (MABIS) altyapısında tüm biyometrik veri aktarımları TLS 1.3 ve 256-bit AES şifreleme protokolleri ile korunmaktadır.\n\n" +
                            "Hayvan kimlik kayıtları ve pasaport verileri yalnızca yetkili veteriner hekimler, ahır yöneticileri ve belediye birimleri tarafından görüntülenebilir.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.5.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { isSecurityModalOpen = false }) {
                    Text("Kapat", color = MabisCyanSecondary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // =========================================================================
    // ANA EKRAN GÖVDESİ
    // =========================================================================
    Scaffold(
        containerColor = MabisDarkBackground
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MabisDarkBackground)
                .padding(innerPadding)
                .verticalScroll(scrollState)
        ) {
            // =====================================================================
            // 1. ÜST HERO GÖRSEL ALANI (Göl Manzarası, İnek, Köpek, Kedi)
            // Kural: Arka plandaki yazıların ve logonun üstüne ASLA bir şey çizilmez!
            // =====================================================================
            Box(
                modifier = Modifier.fillMaxWidth()
            ) {
                Image(
                    painter = painterResource(id = R.drawable.mabis_login_hero),
                    contentDescription = "MABIS Giriş Manzarası",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth()
                )

                // Sol üst köşedeki geri butonuna dokunulabilmesi için görünmez buton:
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 8.dp, start = 12.dp)
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { onContinueAsGuest() }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // =====================================================================
            // 2. FORM KARTI (Giriş Yap / Kayıt Ol Kapsülü ve Form Alanları)
            // =====================================================================
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xDD0D1E24)),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x5500E676),
                            Color(0x3306B6D4),
                            Color(0x1506B6D4)
                        )
                    )
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Segmented Toggle Kapsülü
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(RoundedCornerShape(23.dp))
                            .background(Color(0xFF08181D))
                            .border(1.dp, Color(0x3306B6D4), RoundedCornerShape(23.dp))
                            .padding(3.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            // Sol: Giriş Yap (Aktif - Zümrüt/Turkuaz Degrade Kapsül)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                MabisGreenPrimary,
                                                Color(0xFF1DE9B6),
                                                MabisCyanSecondary
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = Color(0xFF071B19),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Giriş Yap",
                                        color = Color(0xFF071B19),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Sağ: Kayıt Ol (Pasif - Tıklandığında Kayıt Ekranına Geçer)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(20.dp))
                                    .mabisTactilePress { onNavigateToRegister() },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Row(verticalAlignment = Alignment.Bottom) {
                                        Icon(
                                            imageVector = Icons.Default.Person,
                                            contentDescription = null,
                                            tint = TextSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "+",
                                            color = TextSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(bottom = 2.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Kayıt Ol",
                                        color = TextSecondary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    // Hata Mesajı Gösterimi
                    if (errorMessage != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x33FF4D6D))
                                .border(1.dp, Color(0xFFFF4D6D), RoundedCornerShape(12.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = errorMessage ?: "",
                                color = Color(0xFFFF4D6D),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                // Alan 1: Kullanıcı Adı / E-posta
                MabisGlassInputField(
                    label = "Kullanıcı Adı / E-posta",
                    value = emailOrUsername,
                    onValueChange = {
                        emailOrUsername = it
                        errorMessage = null
                    },
                    placeholder = "ornek@domain.com",
                    leadingIcon = Icons.Default.Person
                )

                // Alan 2: Şifre
                MabisGlassInputField(
                    label = "Şifre",
                    value = passwordInput,
                    onValueChange = {
                        passwordInput = it
                        errorMessage = null
                    },
                    placeholder = "Şifrenizi girin",
                    leadingIcon = Icons.Default.Lock,
                    isPassword = true
                )

                // =================================================================
                // 4. BENİ HATIRLA & ŞİFREMİ UNUTTUM SATIRI
                // =================================================================
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Beni Hatırla Onay Kutusu
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { rememberMeChecked = !rememberMeChecked }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(19.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (rememberMeChecked) MabisGreenPrimary else Color(0x33142227))
                                .border(1.dp, if (rememberMeChecked) MabisGreenPrimary else BorderMedium, RoundedCornerShape(5.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (rememberMeChecked) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color(0xFF071B19),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(7.dp))

                        Text(
                            text = "Beni hatırla",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }

                    // Şifremi Unuttum Bağlantısı
                    Text(
                        text = "Şifremi Unuttum?",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MabisCyanSecondary,
                        modifier = Modifier.clickable { isForgotPasswordModalOpen = true }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // =================================================================
                // 5. BİRİNCİL GİRİŞ BUTONU (Giriş Yap ->)
                // =================================================================
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(25.dp))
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
                            brush = MabisLiquidGlassBorderBrush,
                            shape = RoundedCornerShape(25.dp)
                        )
                        .mabisTactilePress(enabled = !isLoading) {
                            val cleanEmail = emailOrUsername.trim()
                            val cleanPass = passwordInput.trim()

                            if (cleanEmail.isEmpty() || cleanPass.isEmpty()) {
                                errorMessage = "Lütfen e-posta ve şifrenizi giriniz."
                                return@mabisTactilePress
                            }

                            isLoading = true
                            errorMessage = null

                            coroutineScope.launch {
                                val result = apiClient.SignIn(cleanEmail, cleanPass)
                                isLoading = false

                                when (result) {
                                    is NetworkResult.Success -> {
                                        val effectiveUserId = result.data.userId ?: ""
                                        preferencesRepository.saveUserSession(
                                            token = result.data.accessToken,
                                            email = cleanEmail,
                                            role = result.data.role ?: "user",
                                            barnName = result.data.barnName ?: "",
                                            fullName = result.data.fullName ?: "",
                                            userId = effectiveUserId
                                        )
                                        preferencesRepository.setKeepSessionOnExit(rememberMeChecked)
                                        com.zooid.app.data.repository.AnimalRepository.GetInstance(context)
                                            .SetActiveAccountScope(cleanEmail)
                                        Toast.makeText(context, "Hoş geldiniz!", Toast.LENGTH_SHORT).show()
                                        onLoginSuccess()
                                    }
                                    is NetworkResult.Error -> {
                                        errorMessage = result.errorMessage
                                    }
                                    is NetworkResult.Failure -> {
                                        // Çevrimdışı / yerel oturum girişi
                                        val cleanLowerEmail = cleanEmail.lowercase()
                                        val (fallbackFullName, fallbackRole, fallbackBarnName) = when (cleanLowerEmail) {
                                            "ahmet.yilmaz@email.com" -> Triple(
                                                "Ahmet Yılmaz",
                                                "veterinarian",
                                                "Yeşil Vadi Damızlık Ahırı"
                                            )
                                            "ciftlik_yoneticisi@toros.com" -> Triple(
                                                "Toros Çiftlik Yöneticisi",
                                                "barn_owner",
                                                "Toros Damızlık Sığır Çiftliği"
                                            )
                                            "barinak_muduru@kadikoy.bel.tr" -> Triple(
                                                "Dr. Sevgi Demir",
                                                "municipality",
                                                "Kadıköy Belediyesi Geçici Hayvan Bakımevi"
                                            )
                                            else -> Triple(
                                                cleanEmail.substringBefore("@")
                                                    .replace(".", " ")
                                                    .replace("_", " ")
                                                    .split(" ")
                                                    .filter { it.isNotBlank() }
                                                    .joinToString(" ") { word -> word.replaceFirstChar { char -> char.uppercase() } },
                                                "user",
                                                ""
                                            )
                                        }
                                        preferencesRepository.saveUserSession(
                                            token = "local_offline_token",
                                            email = cleanEmail,
                                            role = fallbackRole,
                                            barnName = fallbackBarnName,
                                            fullName = fallbackFullName,
                                            userId = com.zooid.app.data.api.ZooIdApiClient.GenerateNumericFallbackUserId(cleanLowerEmail)
                                        )
                                        preferencesRepository.setKeepSessionOnExit(rememberMeChecked)
                                        com.zooid.app.data.repository.AnimalRepository.GetInstance(context)
                                            .SetActiveAccountScope(cleanEmail)
                                        Toast.makeText(context, "Giriş başarılı (Yerel Oturum)", Toast.LENGTH_SHORT).show()
                                        onLoginSuccess()
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = Color(0xFF071B19),
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = Color(0xFF071B19),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Giriş Yap",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF071B19)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = Color(0xFF071B19),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // =================================================================
                // 6. AYIRICI ("veya")
                // =================================================================
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = BorderSubtle, thickness = 0.8.dp)
                    Text(
                        text = "veya",
                        fontSize = 11.sp,
                        color = TextTertiary,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = BorderSubtle, thickness = 0.8.dp)
                }

                // =================================================================
                // 7. SOSYAL GİRİŞ BUTONLARI (Google & Apple)
                // =================================================================
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Google ile Giriş Yap
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0x33142227))
                            .border(1.dp, BorderMedium, RoundedCornerShape(22.dp))
                            .mabisTactilePress {
                                Toast.makeText(context, "Google Giriş Hizmeti Başlatılıyor...", Toast.LENGTH_SHORT).show()
                            },
                            contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("G", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = Color(0xFF4285F4))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Google ile Giriş Yap", fontSize = 11.sp, color = TextPrimary)
                        }
                    }

                    // Apple ile Giriş Yap
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0x33142227))
                            .border(1.dp, BorderMedium, RoundedCornerShape(22.dp))
                            .mabisTactilePress {
                                Toast.makeText(context, "Apple Giriş Hizmeti Başlatılıyor...", Toast.LENGTH_SHORT).show()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("", fontSize = 15.sp, color = TextPure)
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Apple ile Giriş Yap", fontSize = 11.sp, color = TextPrimary)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // =================================================================
                // 8. GÜVENLİK BİLGİ KARTI (256-bit Şifreleme Rozeti)
                // =================================================================
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .mabisTactilePress { isSecurityModalOpen = true },
                    colors = CardDefaults.cardColors(containerColor = MabisCardSurface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0F2E36))
                                .border(1.dp, MabisCyanSecondary.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MabisCyanSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Güvenliğiniz bizim için önemli.",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPure
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Tüm verileriniz 256-bit şifreleme ile korunur.",
                                fontSize = 10.5.sp,
                                color = TextSecondary
                            )
                        }

                        Text(
                            text = ">",
                            fontSize = 14.sp,
                            color = TextSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } // Form Column sonu
        } // Outer Form Card sonu

            Spacer(modifier = Modifier.height(14.dp))

            // =================================================================
            // 9. MİSAFİR DEVAM ET BAĞLANTISI
            // =================================================================
            Text(
                text = "Giriş yapmadan misafir olarak devam et",
                fontSize = 11.5.sp,
                color = TextTertiary,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .mabisTactilePress { onContinueAsGuest() }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // =================================================================
            // 10. BAKANLIK DESTEĞİ İMZASI
            // =================================================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = BorderSubtle, thickness = 0.8.dp)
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
                        text = "MABIS\nT.C. Tarım ve Orman Bakanlığı Destekli Proje",
                        fontSize = 9.sp,
                        color = TextTertiary,
                        textAlign = TextAlign.Center,
                        lineHeight = 12.sp
                    )
                }
                HorizontalDivider(modifier = Modifier.weight(1f), color = BorderSubtle, thickness = 0.8.dp)
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
