package com.zooid.app.screens

import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Place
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.zooid.app.R
import com.zooid.app.ZooIdApplication
import com.zooid.app.data.api.NetworkResult
import com.zooid.app.data.api.ZooIdApiClient
import com.zooid.app.data.model.LocationHierarchy
import com.zooid.app.data.preferences.UserPreferencesRepository
import com.zooid.app.data.preferences.userPreferencesDataStore
import com.zooid.app.ui.components.MabisAccountType
import com.zooid.app.ui.components.MabisAccountTypeToggle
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
 * ZooID (MABIS) - Resmi Hesap Oluşturma Ekranı (Register Screen).
 *
 * Referans tasarım spesifikasyonuna %100 sadık kalınarak yeniden dizayn edilmiştir:
 * - Bireysel ve Kurumsal modlar arasında pürüzsüz kayan geçiş (SlidingModeToggle).
 * - Bireysel modda pastoral manzara ve evcil hayvanlar görseli;
 *   Kurumsal modda gün doğumu çiftlik ve damızlık sığır görseli.
 * - Arka plandaki yazıların ve logonun üzerine ek çizim yapılmaz;
 *   sol üstteki geri butonu alanına dokunulduğunda giriş ekranına döner.
 * - Kurumsal modda 5 İl, 12 İlçe hiyerarşisi, kurum türü ve yetkili bilgileri toplanır.
 */
@Composable
fun RegisterScreen(
    onRegisterSuccess: () -> Unit,
    onNavigateToLogin: () -> Unit,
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

    var accountType by remember { mutableStateOf(MabisAccountType.BIREYSEL) }

    // Bireysel Form Alanları
    var individualFullName by remember { mutableStateOf("") }
    var individualEmail by remember { mutableStateOf("") }
    var individualPhone by remember { mutableStateOf("") }
    var individualPassword by remember { mutableStateOf("") }
    var individualConfirmPassword by remember { mutableStateOf("") }

    // Kurumsal Form Alanları (Kurum Bilgileri)
    var institutionName by remember { mutableStateOf("") }
    var taxNumber by remember { mutableStateOf("") }
    var institutionType by remember { mutableStateOf("Çiftlik / Ahır Sahibi") }
    var tradeRegistryNumber by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var selectedProvince by remember { mutableStateOf("İstanbul") }
    var selectedDistrict by remember { mutableStateOf("Kadıköy") }
    var selectedFacilityLatitude by remember { mutableStateOf<Double?>(null) }
    var selectedFacilityLongitude by remember { mutableStateOf<Double?>(null) }
    var isLocationPickerOpen by remember { mutableStateOf(false) }

    // Kurumsal Form Alanları (Yetkili Kişi Bilgileri)
    var authorizedPersonName by remember { mutableStateOf("") }
    var authorizedPhone by remember { mutableStateOf("") }
    var authorizedEmail by remember { mutableStateOf("") }
    var authorizedPassword by remember { mutableStateOf("") }

    // Sözleşme Onayı ve Yükleme Durumu
    var agreedToTerms by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showPendingApprovalDialog by remember { mutableStateOf(false) }

    // Seçim Modal Pencereleri
    var isProvinceModalOpen by remember { mutableStateOf(false) }
    var isDistrictModalOpen by remember { mutableStateOf(false) }
    var isInstitutionTypeModalOpen by remember { mutableStateOf(false) }
    var isTermsModalOpen by remember { mutableStateOf(false) }

    val institutionTypeOptions = listOf(
        "Çiftlik / Ahır Sahibi",
        "Belediye Hayvan İşleri Birimi",
        "Veteriner Kliniği",
        "Hayvan Bakımevi / Barınak"
    )

    val availableProvinces = remember { LocationHierarchy.PROVINCES_MAP.keys.toList() }
    val availableDistricts = remember(selectedProvince) {
        LocationHierarchy.PROVINCES_MAP[selectedProvince]?.keys?.toList() ?: emptyList()
    }

    // =========================================================================
    // DİYALOGLAR (Modallar)
    // =========================================================================

    // 1. İl Seçim Modalı
    if (isProvinceModalOpen) {
        SelectionListDialog(
            title = "İl Seçiniz",
            items = availableProvinces,
            selectedItem = selectedProvince,
            onItemSelected = { province ->
                selectedProvince = province
                selectedDistrict = LocationHierarchy.PROVINCES_MAP[province]?.keys?.firstOrNull() ?: ""
                isProvinceModalOpen = false
            },
            onDismiss = { isProvinceModalOpen = false }
        )
    }

    // 2. İlçe Seçim Modalı
    if (isDistrictModalOpen) {
        SelectionListDialog(
            title = "$selectedProvince - İlçe Seçiniz",
            items = availableDistricts,
            selectedItem = selectedDistrict,
            onItemSelected = { district ->
                selectedDistrict = district
                isDistrictModalOpen = false
            },
            onDismiss = { isDistrictModalOpen = false }
        )
    }

    // 3. Kurum Türü Seçim Modalı
    if (isInstitutionTypeModalOpen) {
        SelectionListDialog(
            title = "Kurum Türü Seçiniz",
            items = institutionTypeOptions,
            selectedItem = institutionType,
            onItemSelected = { type ->
                institutionType = type
                isInstitutionTypeModalOpen = false
            },
            onDismiss = { isInstitutionTypeModalOpen = false }
        )
    }

    // 4. Kullanıcı Sözleşmesi ve Gizlilik Politikası Modalı
    if (isTermsModalOpen) {
        AlertDialog(
            onDismissRequest = { isTermsModalOpen = false },
            containerColor = MabisCardSurface,
            title = {
                Text(
                    text = "MABIS Kullanıcı Sözleşmesi",
                    color = TextPure,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "MABIS Hayvan Kimliklendirme ve Biyometrik Yönetim Sistemi'ne hoş geldiniz.\n\n" +
                            "1. Biyometrik veriler (burun deseni, yüz öznitelikleri) 6698 sayılı KVKK kapsamında yalnızca hayvan takip ve kayıt amacıyla işlenir.\n" +
                            "2. Kurumsal hesap başvuruları ahır sahipleri ve belediyeler için sistem yöneticisi onayına tabidir.\n" +
                            "3. Kayıtlı verilerin doğruluğu beyan sahibine aittir.",
                    color = TextSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { isTermsModalOpen = false }) {
                    Text("Anladım", color = MabisGreenPrimary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // 5. Kurumsal Yönetici Başvurusu Admin Onayı Bilgilendirme Modalı
    com.zooid.app.ui.components.LocationPickerMapDialog(
        isOpen = isLocationPickerOpen,
        title = "Kurum Konumunu Haritadan Seç",
        initialLatitude = selectedFacilityLatitude,
        initialLongitude = selectedFacilityLongitude,
        initialProvince = selectedProvince,
        initialDistrict = selectedDistrict,
        initialAddress = address,
        onDismiss = { isLocationPickerOpen = false },
        onLocationConfirmed = { picked ->
            selectedFacilityLatitude = picked.latitude
            selectedFacilityLongitude = picked.longitude
            selectedProvince = picked.province
            selectedDistrict = picked.district
            address = picked.address
            isLocationPickerOpen = false
        }
    )

    if (showPendingApprovalDialog) {
        AlertDialog(
            onDismissRequest = {
                showPendingApprovalDialog = false
                onRegisterSuccess()
            },
            containerColor = MabisCardSurface,
            icon = {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MabisCyanSecondary,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = "Kurumsal Başvurunuz Alındı",
                    color = TextPure,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Text(
                    text = "Kurumsal işletme/belediye yönetici başvurunuz sistem yöneticisinin (Admin) onayına iletildi.\n\n" +
                            "Onay sürecinde sisteme standart yetkilerle erişebilirsiniz. Yönetici yetkiniz onaylandığında tüm yetkili modülleri otomatik olarak açılacaktır.",
                    color = TextSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    textAlign = TextAlign.Center
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPendingApprovalDialog = false
                        onRegisterSuccess()
                    }
                ) {
                    Text("Sisteme Başla", color = MabisGreenPrimary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // =========================================================================
    // ANA EKRAN DÜZENİ
    // =========================================================================
    Scaffold(
        containerColor = MabisDarkBackground
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MabisDarkBackground)
                .padding(innerPadding)
        ) {
            // Kurumsal modda tam ekran dikey arka plan görseli (formun ve alt yaprakların arkasında sabit)
            if (accountType == MabisAccountType.KURUMSAL) {
                Image(
                    painter = painterResource(id = R.drawable.mabis_register_kurumsal_hero),
                    contentDescription = "MABIS Kurumsal Arka Plan",
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.35f to Color.Transparent,
                                0.45f to Color(0x66031614),
                                1.0f to Color(0x88031614)
                            )
                        )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
            ) {
                // =====================================================================
                // 1. ÜST HERO GÖRSEL ALANI (Bireysel veya Kurumsal Manzara)
                // Kural: Arka plandaki yazıların ve logonun üstüne ek çizim yapılmaz!
                // =====================================================================
                Box(
                    modifier = if (accountType == MabisAccountType.BIREYSEL) {
                        Modifier.fillMaxWidth()
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(682f / 395f)
                    }
                ) {
                    if (accountType == MabisAccountType.BIREYSEL) {
                        Image(
                            painter = painterResource(id = R.drawable.mabis_register_bireysel_hero),
                            contentDescription = "MABIS Register Hero",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Sol üst köşedeki geri butonuna dokunulabilmesi için görünmez buton:
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(top = 8.dp, start = 12.dp)
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable { onNavigateToLogin() }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

            // =====================================================================
            // 2. HESAP TÜRÜ GEÇİŞ KAPSÜLÜ (Bireysel / Kurumsal Sliding Toggle)
            // =====================================================================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                MabisAccountTypeToggle(
                    selectedType = accountType,
                    onTypeSelected = { newType ->
                        accountType = newType
                        errorMessage = null
                    }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Hata Mesajı Gösterimi
            if (errorMessage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x33FF4D6D))
                        .border(1.dp, Color(0xFFFF4D6D), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = errorMessage ?: "",
                        color = Color(0xFFFF4D6D),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // =====================================================================
            // 3. FORM GİRİŞ ALANLARI
            // =====================================================================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (accountType == MabisAccountType.BIREYSEL) {
                    // -------------------------------------------------------------
                    // BİREYSEL KAYIT FORMU
                    // -------------------------------------------------------------
                    MabisGlassInputField(
                        label = "Ad Soyad",
                        value = individualFullName,
                        onValueChange = { individualFullName = it },
                        placeholder = "Adınızı ve soyadınızı girin",
                        leadingIcon = Icons.Default.Person
                    )

                    MabisGlassInputField(
                        label = "E-posta Adresi",
                        value = individualEmail,
                        onValueChange = { individualEmail = it },
                        placeholder = "E-posta adresinizi girin",
                        leadingIcon = Icons.Default.Email,
                        keyboardType = KeyboardType.Email
                    )

                    MabisGlassInputField(
                        label = "Telefon Numarası",
                        value = individualPhone,
                        onValueChange = { individualPhone = it },
                        placeholder = "05XX XXX XX XX",
                        leadingIcon = Icons.Default.Phone,
                        keyboardType = KeyboardType.Phone
                    )

                    MabisGlassInputField(
                        label = "Şifre",
                        value = individualPassword,
                        onValueChange = { individualPassword = it },
                        placeholder = "En az 8 karakter olmalı",
                        leadingIcon = Icons.Default.Lock,
                        isPassword = true
                    )

                    MabisGlassInputField(
                        label = "Şifre Tekrarı",
                        value = individualConfirmPassword,
                        onValueChange = { individualConfirmPassword = it },
                        placeholder = "Şifrenizi tekrar girin",
                        leadingIcon = Icons.Default.Lock,
                        isPassword = true
                    )
                } else {
                    // -------------------------------------------------------------
                    // KURUMSAL KAYIT FORMU
                    // -------------------------------------------------------------
                    // Bölüm 1: Kurum Bilgileri
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(14.dp)
                                .background(MabisGreenPrimary, RoundedCornerShape(1.5.dp))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.Home,
                            contentDescription = null,
                            tint = MabisGreenPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Kurum Bilgileri",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )
                    }

                    MabisGlassInputField(
                        label = "Kurum Adı",
                        value = institutionName,
                        onValueChange = { institutionName = it },
                        placeholder = "Kurum adınızı girin",
                        leadingIcon = Icons.Default.Home
                    )

                    MabisGlassInputField(
                        label = "Vergi Numarası",
                        value = taxNumber,
                        onValueChange = { taxNumber = it },
                        placeholder = "Vergi numaranızı girin",
                        leadingIcon = Icons.Default.Info,
                        keyboardType = KeyboardType.Number
                    )

                    MabisGlassInputField(
                        label = "Kurum Türü",
                        value = institutionType,
                        onValueChange = {},
                        placeholder = "Seçiniz",
                        leadingIcon = Icons.Default.AccountBox,
                        isReadOnly = true,
                        onClick = { isInstitutionTypeModalOpen = true },
                        trailingIcon = {
                            Text("▼", fontSize = 11.sp, color = TextSecondary)
                        }
                    )

                    MabisGlassInputField(
                        label = "Ticaret Sicil No",
                        value = tradeRegistryNumber,
                        onValueChange = { tradeRegistryNumber = it },
                        placeholder = "Ticaret sicil numaranızı girin",
                        leadingIcon = Icons.Default.Check
                    )

                    MabisGlassInputField(
                        label = "Adres",
                        value = address,
                        onValueChange = { address = it },
                        placeholder = "Kurumsal adresinizi girin",
                        leadingIcon = Icons.Default.Place
                    )

                    // Haritadan Kurum Konumu Seçimi
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selectedFacilityLatitude != null) MabisGreenPrimary.copy(alpha = 0.14f)
                                else Color(0xFF0A2428)
                            )
                            .border(
                                1.dp,
                                if (selectedFacilityLatitude != null) MabisGreenPrimary.copy(alpha = 0.65f)
                                else MabisCyanSecondary.copy(alpha = 0.45f),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { isLocationPickerOpen = true }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Place,
                                    contentDescription = null,
                                    tint = if (selectedFacilityLatitude != null) MabisGreenPrimary else MabisCyanSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = if (selectedFacilityLatitude != null) "Harita Konumu Seçildi" else "Haritadan Kurum Konumu Seç",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPure
                                    )
                                    Text(
                                        text = if (selectedFacilityLatitude != null && selectedFacilityLongitude != null) {
                                            String.format(
                                                java.util.Locale.US,
                                                "%.5f, %.5f • Değiştirmek için dokunun",
                                                selectedFacilityLatitude,
                                                selectedFacilityLongitude
                                            )
                                        } else {
                                            "Bildiri atan kullanıcıların kurumunuzu haritada görmesi için işaretleyin"
                                        },
                                        fontSize = 10.sp,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Text(
                                text = if (selectedFacilityLatitude != null) "Düzenle" else "Seç",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedFacilityLatitude != null) MabisGreenPrimary else MabisCyanSecondary
                            )
                        }
                    }

                    // İl ve İlçe Yan Yana
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MabisGlassInputField(
                            label = "İl",
                            value = selectedProvince,
                            onValueChange = {},
                            placeholder = "Seçiniz",
                            leadingIcon = Icons.Default.Place,
                            isReadOnly = true,
                            onClick = { isProvinceModalOpen = true },
                            trailingIcon = {
                                Text("▼", fontSize = 11.sp, color = TextSecondary)
                            },
                            modifier = Modifier.weight(1f)
                        )

                        MabisGlassInputField(
                            label = "İlçe",
                            value = selectedDistrict,
                            onValueChange = {},
                            placeholder = "Seçiniz",
                            leadingIcon = Icons.Default.Place,
                            isReadOnly = true,
                            onClick = { isDistrictModalOpen = true },
                            trailingIcon = {
                                Text("▼", fontSize = 11.sp, color = TextSecondary)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Bölüm 2: Yetkili Kişi Bilgileri
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(14.dp)
                                .background(MabisCyanSecondary, RoundedCornerShape(1.5.dp))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = MabisCyanSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Yetkili Kişi Bilgileri",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )
                    }

                    MabisGlassInputField(
                        label = "Ad Soyad",
                        value = authorizedPersonName,
                        onValueChange = { authorizedPersonName = it },
                        placeholder = "Yetkili kişinin adını girin",
                        leadingIcon = Icons.Default.Person
                    )

                    // Telefon ve E-posta Yan Yana
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MabisGlassInputField(
                            label = "Telefon Numarası",
                            value = authorizedPhone,
                            onValueChange = { authorizedPhone = it },
                            placeholder = "05XX XXX XX XX",
                            leadingIcon = Icons.Default.Phone,
                            keyboardType = KeyboardType.Phone,
                            modifier = Modifier.weight(1f)
                        )

                        MabisGlassInputField(
                            label = "E-posta Adresi",
                            value = authorizedEmail,
                            onValueChange = { authorizedEmail = it },
                            placeholder = "kurum@ornek.com",
                            leadingIcon = Icons.Default.Email,
                            keyboardType = KeyboardType.Email,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    MabisGlassInputField(
                        label = "Şifre",
                        value = authorizedPassword,
                        onValueChange = { authorizedPassword = it },
                        placeholder = "En az 8 karakter olmalı",
                        leadingIcon = Icons.Default.Lock,
                        isPassword = true
                    )
                }

                // =================================================================
                // 4. SÖZLEŞME ONAY KUTUSU (Checkbox)
                // =================================================================
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .mabisTactilePress(pressedScale = 0.985f) { agreedToTerms = !agreedToTerms },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (agreedToTerms) MabisGreenPrimary else Color(0x33142227))
                            .border(1.dp, if (agreedToTerms) MabisGreenPrimary else BorderMedium, RoundedCornerShape(5.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (agreedToTerms) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = Color(0xFF071B19),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = "Kullanıcı Sözleşmesi ve Gizlilik Politikası'nı okudum, kabul ediyorum.",
                        fontSize = 11.sp,
                        color = TextSecondary,
                        lineHeight = 14.sp,
                        modifier = Modifier.weight(1f)
                    )

                    Text(
                        text = ">",
                        fontSize = 14.sp,
                        color = MabisGreenPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .mabisTactilePress { isTermsModalOpen = true }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // =================================================================
                // 5. BİRİNCİL AKSİYON BUTONU (Hesap Oluştur ->)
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
                            if (!agreedToTerms) {
                                errorMessage = "Lütfen Kullanıcı Sözleşmesi'ni kabul ediniz."
                                return@mabisTactilePress
                            }

                            if (accountType == MabisAccountType.BIREYSEL) {
                                if (individualFullName.isBlank() || individualEmail.isBlank() || individualPassword.isBlank()) {
                                    errorMessage = "Lütfen ad, e-posta ve şifre alanlarını eksiksiz doldurun."
                                    return@mabisTactilePress
                                }
                                if (individualPassword != individualConfirmPassword) {
                                    errorMessage = "Girdiğiniz şifreler eşleşmiyor."
                                    return@mabisTactilePress
                                }
                                if (individualPassword.length < 8) {
                                    errorMessage = "Şifre en az 8 karakter olmalıdır."
                                    return@mabisTactilePress
                                }

                                isLoading = true
                                errorMessage = null

                                coroutineScope.launch {
                                    val result = apiClient.SignUp(
                                        email = individualEmail.trim(),
                                        password = individualPassword,
                                        fullName = individualFullName.trim(),
                                        role = "user",
                                        barnName = "",
                                        isManagerApplicant = false
                                    )

                                    isLoading = false
                                    when (result) {
                                        is NetworkResult.Success -> {
                                            val cleanEmail = individualEmail.trim()
                                            preferencesRepository.saveUserSession(
                                                token = result.data.accessToken,
                                                email = cleanEmail,
                                                role = result.data.role ?: "user",
                                                barnName = result.data.barnName ?: "",
                                                fullName = individualFullName.trim(),
                                                userId = result.data.userId ?: ""
                                            )
                                            com.zooid.app.data.repository.AnimalRepository.GetInstance(context)
                                                .SetActiveAccountScope(cleanEmail)
                                            Toast.makeText(context, "Hesabınız başarıyla oluşturuldu!", Toast.LENGTH_SHORT).show()
                                            onRegisterSuccess()
                                        }
                                        is NetworkResult.Error -> {
                                            errorMessage = result.errorMessage
                                        }
                                        is NetworkResult.Failure -> {
                                            val cleanEmail = individualEmail.trim()
                                            preferencesRepository.saveUserSession(
                                                token = "local_offline_token",
                                                email = cleanEmail,
                                                role = "user",
                                                barnName = "",
                                                fullName = individualFullName.trim(),
                                                userId = com.zooid.app.data.api.ZooIdApiClient.GenerateNumericFallbackUserId(cleanEmail)
                                            )
                                            com.zooid.app.data.repository.AnimalRepository.GetInstance(context)
                                                .SetActiveAccountScope(cleanEmail)
                                            Toast.makeText(context, "Kayıt başarıyla tamamlandı (Yerel Oturum)", Toast.LENGTH_SHORT).show()
                                            onRegisterSuccess()
                                        }
                                    }
                                }
                            } else {
                                // Kurumsal Kayıt
                                if (institutionName.isBlank() || taxNumber.isBlank() || authorizedPersonName.isBlank() || authorizedEmail.isBlank() || authorizedPassword.isBlank()) {
                                    errorMessage = "Lütfen kurum ve yetkili kişi bilgilerini eksiksiz doldurun."
                                    return@mabisTactilePress
                                }
                                if (authorizedPassword.length < 8) {
                                    errorMessage = "Şifre en az 8 karakter olmalıdır."
                                    return@mabisTactilePress
                                }

                                isLoading = true
                                errorMessage = null

                                coroutineScope.launch {
                                    val result = apiClient.SignUp(
                                        email = authorizedEmail.trim(),
                                        password = authorizedPassword,
                                        fullName = authorizedPersonName.trim(),
                                        role = "manager_applicant",
                                        barnName = institutionName.trim(),
                                        isManagerApplicant = true,
                                        managerType = institutionType,
                                        facilityName = institutionName.trim(),
                                        taxOrLicenseNumber = taxNumber.trim(),
                                        applicationNotes = "İl: $selectedProvince, İlçe: $selectedDistrict, Adres: $address, Sicil: $tradeRegistryNumber, Tel: $authorizedPhone",
                                        province = selectedProvince,
                                        district = selectedDistrict,
                                        address = address.trim(),
                                        latitude = selectedFacilityLatitude,
                                        longitude = selectedFacilityLongitude
                                    )

                                    isLoading = false
                                    when (result) {
                                        is NetworkResult.Success -> {
                                            val cleanEmail = authorizedEmail.trim()
                                            preferencesRepository.saveUserSession(
                                                token = result.data.accessToken,
                                                email = cleanEmail,
                                                role = result.data.role ?: "manager_applicant",
                                                barnName = institutionName.trim(),
                                                fullName = authorizedPersonName.trim(),
                                                userId = result.data.userId ?: ""
                                            )
                                            com.zooid.app.data.repository.AnimalRepository.GetInstance(context)
                                                .SetActiveAccountScope(cleanEmail)
                                            showPendingApprovalDialog = true
                                        }
                                        is NetworkResult.Error -> {
                                            errorMessage = result.errorMessage
                                        }
                                        is NetworkResult.Failure -> {
                                            val cleanEmail = authorizedEmail.trim()
                                            preferencesRepository.saveUserSession(
                                                token = "local_offline_token",
                                                email = cleanEmail,
                                                role = "manager_applicant",
                                                barnName = institutionName.trim(),
                                                fullName = authorizedPersonName.trim(),
                                                userId = com.zooid.app.data.api.ZooIdApiClient.GenerateNumericFallbackUserId(cleanEmail)
                                            )
                                            com.zooid.app.data.repository.AnimalRepository.GetInstance(context)
                                                .SetActiveAccountScope(cleanEmail)
                                            showPendingApprovalDialog = true
                                        }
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
                                imageVector = if (accountType == MabisAccountType.BIREYSEL) Icons.Default.Person else Icons.Default.Home,
                                contentDescription = null,
                                tint = Color(0xFF071B19),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Hesap Oluştur",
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
                // 7. SOSYAL BUTONLAR (Bireysel) VEYA GİRİŞ YAP BUTONU (Kurumsal)
                // =================================================================
                if (accountType == MabisAccountType.BIREYSEL) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Google ile Kayıt Ol
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color(0x33142227))
                                .border(1.dp, BorderMedium, RoundedCornerShape(22.dp))
                                .mabisTactilePress {
                                    Toast.makeText(context, "Google Kimlik Doğrulama Servisi Açılıyor...", Toast.LENGTH_SHORT).show()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("G", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = Color(0xFF4285F4))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Google ile Kayıt Ol", fontSize = 11.5.sp, color = TextPrimary)
                            }
                        }

                        // Apple ile Kayıt Ol
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color(0x33142227))
                                .border(1.dp, BorderMedium, RoundedCornerShape(22.dp))
                                .mabisTactilePress {
                                    Toast.makeText(context, "Apple Kimlik Doğrulama Servisi Açılıyor...", Toast.LENGTH_SHORT).show()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("", fontSize = 15.sp, color = TextPure)
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Apple ile Kayıt Ol", fontSize = 11.5.sp, color = TextPrimary)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Zaten bir hesabın var mı? Giriş Yap >
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Zaten bir hesabın var mı? ",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                        Text(
                            text = "Giriş Yap >",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MabisCyanSecondary,
                            modifier = Modifier.mabisTactilePress { onNavigateToLogin() }
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Misafir Olarak Devam Et",
                        fontSize = 11.5.sp,
                        color = TextTertiary,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .mabisTactilePress { onContinueAsGuest() }
                    )
                } else {
                    // Kurumsal: Giriş Yap Ghost Button
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(RoundedCornerShape(23.dp))
                            .background(Color(0x33142227))
                            .border(1.dp, BorderMedium, RoundedCornerShape(23.dp))
                            .mabisTactilePress { onNavigateToLogin() },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Giriş Yap",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // =================================================================
                // 8. BAKANLIK DESTEĞİ İMZASI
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

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
        }
    }
}

/**
 * Şık seçim listesi dialog penceresi (İl, İlçe, Kurum Türü Seçimi)
 */
@Composable
private fun SelectionListDialog(
    title: String,
    items: List<String>,
    selectedItem: String,
    onItemSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MabisCardSurface),
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure
                )

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier.height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(items) { item ->
                        val isSelected = item == selectedItem
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) MabisGreenPrimary.copy(alpha = 0.15f) else Color(0x330A181C))
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) MabisGreenPrimary else BorderSubtle,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .mabisTactilePress { onItemSelected(item) }
                                .padding(horizontal = 14.dp, vertical = 11.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MabisGreenPrimary else TextPrimary
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MabisGreenPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Kapat", color = TextSecondary)
                }
            }
        }
    }
}
