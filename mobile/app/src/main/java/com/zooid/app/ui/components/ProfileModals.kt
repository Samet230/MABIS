package com.zooid.app.ui.components

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zooid.app.R
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zooid.app.ZooIdApplication
import com.zooid.app.data.api.ApiFacilityLocationChangeRequest
import com.zooid.app.data.api.ApiFacilityOperationItem
import com.zooid.app.data.api.ApiFaqItem
import com.zooid.app.data.api.NetworkResult
import com.zooid.app.data.api.ZooIdApiClient
import com.zooid.app.data.preferences.UserPreferencesRepository
import com.zooid.app.data.preferences.userPreferencesDataStore
import com.zooid.app.ui.theme.*
import kotlinx.coroutines.launch

/**
 * 1. Bireysel Profil Düzenleme Modalı.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileModal(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    userId: String = "",
    initialFullName: String,
    initialEmail: String,
    initialPhone: String,
    initialLocation: String,
    initialBio: String,
    onSaveSuccess: (fullName: String, email: String, phone: String, location: String, bio: String) -> Unit
) {
    if (!isOpen) return

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val apiClient = remember { ZooIdApiClient.GetInstance() }

    var fullName by remember(initialFullName, isOpen) { mutableStateOf(initialFullName) }
    var email by remember(initialEmail, isOpen) { mutableStateOf(initialEmail) }
    var phone by remember(initialPhone, isOpen) { mutableStateOf(initialPhone) }
    var location by remember(initialLocation, isOpen) { mutableStateOf(initialLocation) }
    var bio by remember(initialBio, isOpen) { mutableStateOf(initialBio) }
    var isSaving by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.85f)
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, BorderMedium, RoundedCornerShape(24.dp)),
            color = ScreenBase
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // Başlık
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Profili Düzenle",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )
                        Text(
                            text = "Kişisel bilgilerinizi ve unvanınızı güncelleyin",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat", tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Form Alanları
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProfileInputField(label = "Ad Soyad", value = fullName, onValueChange = { fullName = it })
                    ProfileInputField(label = "E-posta", value = email, onValueChange = { email = it })
                    ProfileInputField(label = "Telefon", value = phone, onValueChange = { phone = it })
                    ProfileInputField(label = "Konum / İl", value = location, onValueChange = { location = it })
                    ProfileInputField(label = "Unvan / Uzmanlık Notu", value = bio, onValueChange = { bio = it }, singleLine = false, maxLines = 3)
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Aksiyon Butonları
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextSecondary),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Vazgeç")
                    }

                    Button(
                        onClick = {
                            if (fullName.isBlank() || email.isBlank()) {
                                Toast.makeText(context, "Ad ve e-posta zorunludur.", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            isSaving = true
                            coroutineScope.launch {
                                val result = apiClient.UpdateUserProfile(
                                    userId = userId,
                                    fullName = fullName,
                                    email = email,
                                    phoneNumber = phone,
                                    location = location,
                                    bio = bio
                                )
                                isSaving = false
                                when (result) {
                                    is NetworkResult.Success -> {
                                        Toast.makeText(context, "Profil başarıyla güncellendi.", Toast.LENGTH_SHORT).show()
                                        onSaveSuccess(fullName, email, phone, location, bio)
                                        onDismiss()
                                    }
                                    is NetworkResult.Error -> {
                                        Toast.makeText(context, "Hata: ${result.errorMessage}", Toast.LENGTH_LONG).show()
                                    }
                                    is NetworkResult.Failure -> {
                                        Toast.makeText(context, "Bağlantı hatası: ${result.exception.message}", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MabisGreenPrimary),
                        shape = RoundedCornerShape(12.dp),
                        enabled = !isSaving
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.Black, strokeWidth = 2.dp)
                        } else {
                            Text("Kaydet", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * 2. Kurumsal Bilgileri Düzenleme Modalı.
 */
@Composable
fun EditFacilityModal(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    facilityId: String = "",
    initialFacilityName: String,
    initialProvince: String,
    initialDistrict: String,
    initialTaxNumber: String,
    initialDescription: String,
    initialIsMapVisible: Boolean = true,
    onSaveSuccess: (facilityName: String, province: String, district: String, taxNumber: String, description: String) -> Unit,
    onMapVisibilityUpdated: (Boolean) -> Unit = {}
) {
    if (!isOpen) return

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val apiClient = remember { ZooIdApiClient.GetInstance() }

    var facilityName by remember(initialFacilityName, isOpen) { mutableStateOf(initialFacilityName) }
    var province by remember(initialProvince, isOpen) { mutableStateOf(initialProvince) }
    var district by remember(initialDistrict, isOpen) { mutableStateOf(initialDistrict) }
    var taxNumber by remember(initialTaxNumber, isOpen) { mutableStateOf(initialTaxNumber) }
    var description by remember(initialDescription, isOpen) { mutableStateOf(initialDescription) }
    var isMapVisible by remember(initialIsMapVisible, isOpen) { mutableStateOf(initialIsMapVisible) }
    var isSaving by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.85f)
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, BorderMedium, RoundedCornerShape(24.dp)),
            color = ScreenBase
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Kurum Bilgilerini Düzenle",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )
                        Text(
                            text = "İşletme adı, resmi ruhsat ve açıklama bilgilerini güncelleyin",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat", tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProfileInputField(label = "Kurum / İşletme Resmi Adı", value = facilityName, onValueChange = { facilityName = it })
                    ProfileInputField(label = "Bulunduğu İl", value = province, onValueChange = { province = it })
                    ProfileInputField(label = "Bulunduğu İlçe", value = district, onValueChange = { district = it })
                    ProfileInputField(label = "Vergi / İşletme Sicil No", value = taxNumber, onValueChange = { taxNumber = it })
                    ProfileInputField(label = "Kurum Faaliyet Açıklaması", value = description, onValueChange = { description = it }, singleLine = false, maxLines = 3)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0A2428))
                            .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Haritada Görünür Ol", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPure)
                            Text(
                                text = if (isMapVisible) "Kurumunuz haritada görünür ve bildirim alabilir" else "Haritada gizli ve bildirimlere kapalı",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = isMapVisible,
                            onCheckedChange = { isMapVisible = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = MabisGreenPrimary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextSecondary),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Vazgeç")
                    }

                    Button(
                        onClick = {
                            if (facilityName.isBlank()) {
                                Toast.makeText(context, "Kurum adı zorunludur.", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            isSaving = true
                            coroutineScope.launch {
                                val result = apiClient.UpdateFacilityInfo(
                                    facilityId = facilityId,
                                    facilityName = facilityName,
                                    province = province,
                                    district = district,
                                    taxOrLicenseNumber = taxNumber,
                                    description = description,
                                    isMapVisible = isMapVisible
                                )
                                isSaving = false
                                when (result) {
                                    is NetworkResult.Success -> {
                                        Toast.makeText(context, "Kurum bilgileri güncellendi.", Toast.LENGTH_SHORT).show()
                                        onSaveSuccess(facilityName, province, district, taxNumber, description)
                                        onMapVisibilityUpdated(result.data.isMapVisible)
                                        onDismiss()
                                    }
                                    is NetworkResult.Error -> {
                                        Toast.makeText(context, "Hata: ${result.errorMessage}", Toast.LENGTH_LONG).show()
                                    }
                                    is NetworkResult.Failure -> {
                                        Toast.makeText(context, "Bağlantı hatası: ${result.exception.message}", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MabisCyanSecondary),
                        shape = RoundedCornerShape(12.dp),
                        enabled = !isSaving
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.Black, strokeWidth = 2.dp)
                        } else {
                            Text("Kaydet", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * 3b. İlk Kayıt Sonrası Kurum Konum ve Adres Değişikliği Talep Modalı (Root Onaylı).
 */
@Composable
fun FacilityLocationChangeModal(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    facilityId: String,
    currentProvince: String,
    currentDistrict: String,
    currentAddress: String,
    currentLatitude: Double?,
    currentLongitude: Double?,
    onRequestSubmitted: (ApiFacilityLocationChangeRequest) -> Unit
) {
    if (!isOpen) return

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val apiClient = remember { ZooIdApiClient.GetInstance() }

    var isPickerOpen by remember(isOpen) { mutableStateOf(false) }
    var pickedLat by remember(isOpen, currentLatitude) { mutableStateOf(currentLatitude) }
    var pickedLon by remember(isOpen, currentLongitude) { mutableStateOf(currentLongitude) }
    var province by remember(isOpen, currentProvince) {
        mutableStateOf(currentProvince.takeUnless { value -> value == "Belirtilmedi" }.orEmpty())
    }
    var district by remember(isOpen, currentDistrict) {
        mutableStateOf(currentDistrict.takeUnless { value -> value == "Merkez" }.orEmpty())
    }
    var address by remember(isOpen, currentAddress) {
        mutableStateOf(currentAddress.takeUnless { value -> value == "Belirtilmedi" }.orEmpty())
    }
    var changeReason by remember(isOpen) { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .fillMaxHeight(0.84f)
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, BorderMedium, RoundedCornerShape(24.dp)),
            color = ScreenBase
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Konum & Adres Değişiklik Talebi",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )
                        Text(
                            text = "İlk kayıt sonrası değişiklikler Root hesabının onayına iletilir.",
                            fontSize = 11.5.sp,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat", tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0A2428))
                            .border(
                                1.dp,
                                if (pickedLat != null) MabisGreenPrimary.copy(alpha = 0.6f) else MabisCyanSecondary.copy(alpha = 0.5f),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { isPickerOpen = true }
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (pickedLat != null) "Yeni Harita Konumu Seçildi" else "Haritadan Yeni Konum Seç",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPure
                                )
                                Text(
                                    text = if (pickedLat != null && pickedLon != null) {
                                        String.format(java.util.Locale.US, "%.5f, %.5f", pickedLat, pickedLon)
                                    } else {
                                        "Kurumun yeni yerini haritada işaretlemek için dokunun"
                                    },
                                    fontSize = 11.sp,
                                    color = if (pickedLat != null) MabisGreenPrimary else TextSecondary
                                )
                            }
                            Text(
                                text = "Haritayı Aç",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MabisCyanSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProfileInputField(
                            label = "Talep Edilen İl",
                            value = province,
                            onValueChange = { province = it },
                            modifier = Modifier.weight(1f)
                        )
                        ProfileInputField(
                            label = "Talep Edilen İlçe",
                            value = district,
                            onValueChange = { district = it },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    ProfileInputField(
                        label = "Yeni Açık Adres (Haritada & bildiride görünür)",
                        value = address,
                        onValueChange = { address = it },
                        singleLine = false,
                        maxLines = 3
                    )

                    ProfileInputField(
                        label = "Değişiklik Gerekçesi (Opsiyonel)",
                        value = changeReason,
                        onValueChange = { changeReason = it },
                        singleLine = false,
                        maxLines = 2
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextSecondary),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Vazgeç")
                    }

                    Button(
                        onClick = {
                            val validLat = pickedLat
                            val validLon = pickedLon
                            if (validLat == null || validLon == null) {
                                Toast.makeText(context, "Lütfen haritadan yeni konumu seçin.", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            if (province.trim().length < 2 || district.trim().length < 2 || address.trim().length < 5) {
                                Toast.makeText(context, "İl, ilçe ve açık adres alanlarını doldurun.", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            isSubmitting = true
                            coroutineScope.launch {
                                val submitResult = apiClient.RequestFacilityLocationChange(
                                    facilityId = facilityId,
                                    province = province.trim(),
                                    district = district.trim(),
                                    address = address.trim(),
                                    latitude = validLat,
                                    longitude = validLon,
                                    changeReason = changeReason.trim()
                                )
                                isSubmitting = false
                                when (submitResult) {
                                    is NetworkResult.Success -> {
                                        Toast.makeText(context, submitResult.data.message, Toast.LENGTH_LONG).show()
                                        submitResult.data.request?.let(onRequestSubmitted)
                                        onDismiss()
                                    }
                                    is NetworkResult.Error -> {
                                        Toast.makeText(context, "Hata: ${submitResult.errorMessage}", Toast.LENGTH_LONG).show()
                                    }
                                    is NetworkResult.Failure -> {
                                        Toast.makeText(context, "Bağlantı hatası: ${submitResult.exception.message}", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MabisGreenPrimary),
                        shape = RoundedCornerShape(12.dp),
                        enabled = !isSubmitting
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.Black, strokeWidth = 2.dp)
                        } else {
                            Text("Root Onayına Gönder", color = Color(0xFF031410), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    LocationPickerMapDialog(
        isOpen = isPickerOpen,
        title = "Yeni Kurum Konumunu Seç",
        initialLatitude = pickedLat,
        initialLongitude = pickedLon,
        initialProvince = province,
        initialDistrict = district,
        initialAddress = address,
        onDismiss = { isPickerOpen = false },
        onLocationConfirmed = { picked ->
            pickedLat = picked.latitude
            pickedLon = picked.longitude
            province = picked.province
            district = picked.district
            address = picked.address
            isPickerOpen = false
        }
    )
}

/**
 * 3. Kurumsal Adres ve İletişim Düzenleme Modalı.
 */
@Composable
fun FacilityContactModal(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    facilityId: String = "",
    initialPhone: String,
    initialEmail: String,
    initialAddress: String,
    initialWorkingHours: String,
    onSaveSuccess: (phone: String, email: String, address: String, workingHours: String) -> Unit
) {
    if (!isOpen) return

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val apiClient = remember { ZooIdApiClient.GetInstance() }

    var phone by remember(initialPhone, isOpen) { mutableStateOf(initialPhone) }
    var email by remember(initialEmail, isOpen) { mutableStateOf(initialEmail) }
    var address by remember(initialAddress, isOpen) { mutableStateOf(initialAddress) }
    var workingHours by remember(initialWorkingHours, isOpen) { mutableStateOf(initialWorkingHours) }
    var isSaving by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.80f)
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, BorderMedium, RoundedCornerShape(24.dp)),
            color = ScreenBase
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Adres & İletişim Bilgileri",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )
                        Text(
                            text = "Resmi iletişim kanalları ve çalışma saatleri",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat", tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProfileInputField(label = "Resmi Telefon", value = phone, onValueChange = { phone = it })
                    ProfileInputField(label = "Resmi E-posta", value = email, onValueChange = { email = it })
                    ProfileInputField(label = "Açık Tesis Adresi", value = address, onValueChange = { address = it }, singleLine = false, maxLines = 3)
                    Text(
                        text = "Not: İlk kayıt sonrasında adres, il ve ilçe değişiklikleri Root onayına yönlendirilir. Haritadan pin seçerek talep açmak için profildeki 'Konum & Adres Değişikliği' kartını kullanabilirsiniz.",
                        fontSize = 10.5.sp,
                        color = MabisCyanSecondary,
                        lineHeight = 14.sp
                    )
                    ProfileInputField(label = "Çalışma Saatleri", value = workingHours, onValueChange = { workingHours = it })
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextSecondary),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Vazgeç")
                    }

                    Button(
                        onClick = {
                            isSaving = true
                            coroutineScope.launch {
                                val result = apiClient.UpdateFacilityContact(
                                    facilityId = facilityId,
                                    phone = phone,
                                    email = email,
                                    address = address,
                                    workingHours = workingHours
                                )
                                isSaving = false
                                when (result) {
                                    is NetworkResult.Success -> {
                                        Toast.makeText(context, result.data.message.ifBlank { "İletişim bilgileri güncellendi." }, Toast.LENGTH_LONG).show()
                                        onSaveSuccess(
                                            result.data.phone ?: phone,
                                            result.data.email ?: email,
                                            result.data.address ?: address,
                                            result.data.workingHours ?: workingHours
                                        )
                                        onDismiss()
                                    }
                                    is NetworkResult.Error -> {
                                        Toast.makeText(context, "Hata: ${result.errorMessage}", Toast.LENGTH_LONG).show()
                                    }
                                    is NetworkResult.Failure -> {
                                        Toast.makeText(context, "Bağlantı hatası: ${result.exception.message}", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MabisCyanSecondary),
                        shape = RoundedCornerShape(12.dp),
                        enabled = !isSaving
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.Black, strokeWidth = 2.dp)
                        } else {
                            Text("Kaydet", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * 4. Güvenlik ve Şifre Ayarları Modalı.
 */
@Composable
fun SecuritySettingsModal(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    userId: String = ""
) {
    if (!isOpen) return

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val apiClient = remember { ZooIdApiClient.GetInstance() }
    val preferencesRepository = remember {
        (context.applicationContext as? ZooIdApplication)?.userPreferencesRepository
            ?: UserPreferencesRepository(context.userPreferencesDataStore)
    }
    val keepSessionOnExit by preferencesRepository.keepSessionOnExitFlow.collectAsState(initial = true)

    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var biometricEnabled by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, BorderMedium, RoundedCornerShape(24.dp)),
            color = ScreenBase
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Güvenlik & Şifre Ayarları",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )
                        Text(
                            text = "Hesap güvenliği ve biyometrik giriş tercihleriniz",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat", tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Biyometrik Giriş Toggle Kartı
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceElevated)
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Biyometrik Hızlı Giriş", color = TextPure, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text("Parmak izi veya yüz tanıma ile oturum aç", color = TextSecondary, fontSize = 11.sp)
                    }
                    Switch(
                        checked = biometricEnabled,
                        onCheckedChange = { biometricEnabled = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = MabisGreenPrimary,
                            uncheckedThumbColor = TextTertiary,
                            uncheckedTrackColor = SurfaceCard
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Oturum Kalıcılığı (Çıkışta Oturumu Açık Tut / Çıkar Çıkmaz Kapat)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceElevated)
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Çıkışta Oturumu Açık Tut",
                            color = TextPure,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = if (keepSessionOnExit) {
                                "Açık: Uygulamadan çıkılsa bile eski oturum korunur."
                            } else {
                                "Kapalı: Uygulamadan çıkıldığında oturum otomatik kapatılır."
                            },
                            color = TextSecondary,
                            fontSize = 11.sp,
                            lineHeight = 14.sp
                        )
                    }
                    Switch(
                        checked = keepSessionOnExit,
                        onCheckedChange = { newKeepSession ->
                            coroutineScope.launch {
                                preferencesRepository.setKeepSessionOnExit(newKeepSession)
                                Toast.makeText(
                                    context,
                                    if (newKeepSession) "Oturum çıkışta açık kalacak."
                                    else "Uygulamadan çıktığınızda oturum otomatik kapatılacak.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = MabisGreenPrimary,
                            uncheckedThumbColor = TextTertiary,
                            uncheckedTrackColor = SurfaceCard
                        )
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text("Şifre Değiştir", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))

                ProfileInputField(label = "Mevcut Şifre", value = currentPassword, onValueChange = { currentPassword = it }, isPassword = true)
                Spacer(modifier = Modifier.height(8.dp))
                ProfileInputField(label = "Yeni Şifre (En az 6 karakter)", value = newPassword, onValueChange = { newPassword = it }, isPassword = true)
                Spacer(modifier = Modifier.height(8.dp))
                ProfileInputField(label = "Yeni Şifre Tekrar", value = confirmPassword, onValueChange = { confirmPassword = it }, isPassword = true)

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = {
                        if (currentPassword.isBlank()) {
                            Toast.makeText(context, "Mevcut şifrenizi giriniz.", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (newPassword.length < 6) {
                            Toast.makeText(context, "Yeni şifre en az 6 karakter olmalıdır.", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (newPassword != confirmPassword) {
                            Toast.makeText(context, "Yeni şifreler birbiriyle eşleşmiyor.", Toast.LENGTH_SHORT).show()
                            return@Button
                        }

                        isSaving = true
                        coroutineScope.launch {
                            val result = apiClient.ChangePassword(
                                userId = userId,
                                currentPassword = currentPassword,
                                newPassword = newPassword
                            )
                            isSaving = false
                            when (result) {
                                is NetworkResult.Success -> {
                                    Toast.makeText(context, "Şifreniz başarıyla güncellendi.", Toast.LENGTH_LONG).show()
                                    onDismiss()
                                }
                                is NetworkResult.Error -> {
                                    Toast.makeText(context, "Hata: ${result.errorMessage}", Toast.LENGTH_LONG).show()
                                }
                                is NetworkResult.Failure -> {
                                    Toast.makeText(context, "Bağlantı hatası: ${result.exception.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MabisGreenPrimary),
                    shape = RoundedCornerShape(12.dp),
                    enabled = !isSaving
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.Black, strokeWidth = 2.dp)
                    } else {
                        Text("Şifreyi Güncelle", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * 5. Bildirim Ayarları Modalı.
 */
@Composable
fun NotificationSettingsModal(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    userId: String = ""
) {
    if (!isOpen) return

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val apiClient = remember { ZooIdApiClient.GetInstance() }

    var smsEnabled by remember { mutableStateOf(true) }
    var emailEnabled by remember { mutableStateOf(true) }
    var pushEnabled by remember { mutableStateOf(true) }
    var strayAlertsEnabled by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        coroutineScope.launch {
            when (val result = apiClient.GetNotificationPreferences(userId)) {
                is NetworkResult.Success -> {
                    smsEnabled = result.data.smsEnabled
                    emailEnabled = result.data.emailEnabled
                    pushEnabled = result.data.pushEnabled
                    strayAlertsEnabled = result.data.strayAlertsEnabled
                }
                else -> Unit
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, BorderMedium, RoundedCornerShape(24.dp)),
            color = ScreenBase
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Bildirim Tercihleri",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )
                        Text(
                            text = "Hangi bildirimleri almak istediğinizi belirleyin",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat", tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                NotificationToggleCard(
                    title = "Anlık Bildirimler (Push)",
                    subtitle = "Sistem ve acil durum uyarılarını telefona ilet",
                    checked = pushEnabled,
                    onCheckedChange = { pushEnabled = it }
                )

                Spacer(modifier = Modifier.height(10.dp))

                NotificationToggleCard(
                    title = "Sokak Hayvanı İhbarları",
                    subtitle = "Bölgenizdeki kayıp ve sahipsiz hayvan bildirimleri",
                    checked = strayAlertsEnabled,
                    onCheckedChange = { strayAlertsEnabled = it }
                )

                Spacer(modifier = Modifier.height(10.dp))

                NotificationToggleCard(
                    title = "SMS Bildirimleri",
                    subtitle = "Kritik aşı takvimi ve sağlık güncellemeleri",
                    checked = smsEnabled,
                    onCheckedChange = { smsEnabled = it }
                )

                Spacer(modifier = Modifier.height(10.dp))

                NotificationToggleCard(
                    title = "E-posta Bülteni",
                    subtitle = "Aylık işletme özeti ve denetim raporları",
                    checked = emailEnabled,
                    onCheckedChange = { emailEnabled = it }
                )

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = {
                        isSaving = true
                        coroutineScope.launch {
                            val result = apiClient.UpdateNotificationPreferences(
                                userId = userId,
                                smsEnabled = smsEnabled,
                                emailEnabled = emailEnabled,
                                pushEnabled = pushEnabled,
                                strayAlertsEnabled = strayAlertsEnabled
                            )
                            isSaving = false
                            when (result) {
                                is NetworkResult.Success -> {
                                    Toast.makeText(context, "Bildirim tercihleri kaydedildi.", Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                }
                                is NetworkResult.Error -> {
                                    Toast.makeText(context, "Hata: ${result.errorMessage}", Toast.LENGTH_LONG).show()
                                }
                                is NetworkResult.Failure -> {
                                    Toast.makeText(context, "Bağlantı hatası: ${result.exception.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MabisCyanSecondary),
                    shape = RoundedCornerShape(12.dp),
                    enabled = !isSaving
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.Black, strokeWidth = 2.dp)
                    } else {
                        Text("Tercihleri Kaydet", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * 6. Yardım & Destek Modalı (SSS ve Yeni Destek Talebi).
 */
@Composable
fun HelpSupportModal(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    userId: String = "",
    userEmail: String = ""
) {
    if (!isOpen) return

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val apiClient = remember { ZooIdApiClient.GetInstance() }

    var selectedTab by remember { mutableStateOf(0) } // 0: SSS, 1: Talep Oluştur
    var faqsList by remember { mutableStateOf<List<ApiFaqItem>>(emptyList()) }
    var expandedFaqId by remember { mutableStateOf<Int?>(1) }

    // Form alanları
    var ticketCategory by remember { mutableStateOf("Biyometrik Tanıma") }
    var ticketSubject by remember { mutableStateOf("") }
    var ticketMessage by remember { mutableStateOf("") }
    var isSendingTicket by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        coroutineScope.launch {
            when (val result = apiClient.GetFaqs()) {
                is NetworkResult.Success -> {
                    faqsList = result.data
                }
                else -> Unit
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.85f)
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, BorderMedium, RoundedCornerShape(24.dp)),
            color = ScreenBase
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Yardım & Destek Merkezi",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )
                        Text(
                            text = "Sıkça sorulan sorular ve teknik destek ekibi",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat", tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Tab Değiştirici
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceCard)
                        .padding(4.dp)
                ) {
                    TabButton(
                        title = "Sıkça Sorulanlar (SSS)",
                        isSelected = selectedTab == 0,
                        modifier = Modifier.weight(1f),
                        onClick = { selectedTab = 0 }
                    )
                    TabButton(
                        title = "Yeni Talep Gönder",
                        isSelected = selectedTab == 1,
                        modifier = Modifier.weight(1f),
                        onClick = { selectedTab = 1 }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (selectedTab == 0) {
                    // SSS Listesi
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (faqsList.isEmpty()) {
                            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = MabisCyanSecondary)
                            }
                        } else {
                            faqsList.forEach { faq ->
                                val isExpanded = expandedFaqId == faq.id
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(SurfaceElevated)
                                        .border(1.dp, if (isExpanded) BorderHighlight else BorderSubtle, RoundedCornerShape(14.dp))
                                        .clickable {
                                            expandedFaqId = if (isExpanded) null else faq.id
                                        }
                                        .padding(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = faq.question,
                                            color = TextPure,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = if (isExpanded) MabisCyanSecondary else TextSecondary
                                        )
                                    }

                                    AnimatedVisibility(visible = isExpanded) {
                                        Column {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            HorizontalDivider(color = BorderSubtle)
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = faq.answer,
                                                color = TextSecondary,
                                                fontSize = 12.sp,
                                                lineHeight = 18.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Yeni Destek Talebi Formu
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Kategori Seçin", color = TextSecondary, fontSize = 12.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Biyometrik", "Teknik", "Hesap").forEach { cat ->
                                val isSelected = ticketCategory.startsWith(cat)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSelected) MabisCyanSecondary else SurfaceCard)
                                        .clickable { ticketCategory = cat }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(cat, color = if (isSelected) Color.Black else TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        ProfileInputField(label = "Konu", value = ticketSubject, onValueChange = { ticketSubject = it })
                        ProfileInputField(label = "Mesaj / Açıklama", value = ticketMessage, onValueChange = { ticketMessage = it }, singleLine = false, maxLines = 5)

                        Spacer(modifier = Modifier.height(8.dp))

                        Button(
                            onClick = {
                                if (ticketSubject.isBlank() || ticketMessage.isBlank()) {
                                    Toast.makeText(context, "Konu ve açıklama zorunludur.", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                isSendingTicket = true
                                coroutineScope.launch {
                                    val result = apiClient.CreateSupportTicket(
                                        userId = userId,
                                        userEmail = userEmail,
                                        category = ticketCategory,
                                        subject = ticketSubject,
                                        message = ticketMessage
                                    )
                                    isSendingTicket = false
                                    when (result) {
                                        is NetworkResult.Success -> {
                                            Toast.makeText(context, result.data.message, Toast.LENGTH_LONG).show()
                                            ticketSubject = ""
                                            ticketMessage = ""
                                            selectedTab = 0
                                        }
                                        is NetworkResult.Error -> {
                                            Toast.makeText(context, "Hata: ${result.errorMessage}", Toast.LENGTH_LONG).show()
                                        }
                                        is NetworkResult.Failure -> {
                                            Toast.makeText(context, "Bağlantı hatası: ${result.exception.message}", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = MabisGreenPrimary),
                            shape = RoundedCornerShape(12.dp),
                            enabled = !isSendingTicket
                        ) {
                            if (isSendingTicket) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.Black, strokeWidth = 2.dp)
                            } else {
                                Text("Talebi Gönder", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 7. Uygulama Hakkında Modalı.
 */
@Composable
fun AboutAppModal(
    isOpen: Boolean,
    onDismiss: () -> Unit
) {
    if (!isOpen) return

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, BorderMedium, RoundedCornerShape(24.dp)),
            color = ScreenBase
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Logo & Sürüm
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(Color(0x2200E676))
                        .border(1.5.dp, MabisGreenPrimary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_ui_cattle),
                        contentDescription = "MABIS",
                        tint = MabisGreenPrimary,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text("ZooID (MABIS)", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextPure)
                Text("Biyometrik Hayvan Tanıma & Tescil Sistemi", fontSize = 12.sp, color = MabisCyanSecondary)

                Spacer(modifier = Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(SurfaceElevated)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Sürüm: v1.4.0 (Enterprise Core)", fontSize = 11.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Detay Bilgileri
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceElevated)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AboutRow("Birincil Biyometri", "Sığır Burun Deseni (Bovine Muzzle)")
                    AboutRow("İkincil Biyometri", "Köpek Burun Deseni & Kedi Yüzü")
                    AboutRow("Görüntü İşleme", "Varyant A (Klasik CV: CLAHE, Bilateral, LBP, GLCM, ORB)")
                    AboutRow("Çekirdek Altyapı", "Python Çekirdek + FastAPI + Supabase")
                    AboutRow("Lisans & Koruma", "KVKK & Tarım Bakanlığı Standartları")
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = SurfaceElevated),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Kapat", color = TextPure)
                }
            }
        }
    }
}

/**
 * 8. Aktif İşlemler ve Sağlık Kontrolleri Modalı.
 */
@Composable
fun OperationsSummaryModal(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    initialTab: Int = 0 // 0: Aktif İşlemler, 1: Sağlık Kontrolleri
) {
    if (!isOpen) return

    val coroutineScope = rememberCoroutineScope()
    val apiClient = remember { ZooIdApiClient.GetInstance() }

    var selectedTab by remember { mutableStateOf(initialTab) }
    var activeOps by remember { mutableStateOf<List<ApiFacilityOperationItem>>(emptyList()) }
    var healthChecks by remember { mutableStateOf<List<ApiFacilityOperationItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        coroutineScope.launch {
            when (val result = apiClient.GetFacilityOperations()) {
                is NetworkResult.Success -> {
                    activeOps = result.data.activeOperations
                    healthChecks = result.data.healthChecks
                    isLoading = false
                }
                else -> {
                    isLoading = false
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.85f)
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, BorderMedium, RoundedCornerShape(24.dp)),
            color = ScreenBase
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (selectedTab == 0) "Aktif Operasyonlar" else "Sağlık Takvimi",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPure
                        )
                        Text(
                            text = "İşletmenin devam eden ve planlanan süreçleri",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat", tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceCard)
                        .padding(4.dp)
                ) {
                    TabButton(
                        title = "Aktif İşlemler (${activeOps.size})",
                        isSelected = selectedTab == 0,
                        modifier = Modifier.weight(1f),
                        onClick = { selectedTab = 0 }
                    )
                    TabButton(
                        title = "Sağlık Takvimi (${healthChecks.size})",
                        isSelected = selectedTab == 1,
                        modifier = Modifier.weight(1f),
                        onClick = { selectedTab = 1 }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (isLoading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MabisGreenPrimary)
                    }
                } else {
                    val currentList = if (selectedTab == 0) activeOps else healthChecks
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        currentList.forEach { item ->
                            OperationCardItem(item)
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// YARDIMCI BİLEŞENLER
// =============================================================================

@Composable
internal fun ProfileInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
    singleLine: Boolean = true,
    maxLines: Int = 1
) {
    Column(modifier = modifier) {
        Text(text = label, color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(4.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = singleLine,
            maxLines = maxLines,
            visualTransformation = if (isPassword) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SurfaceCard,
                unfocusedContainerColor = SurfaceCard,
                focusedBorderColor = MabisGreenPrimary,
                unfocusedBorderColor = BorderSubtle,
                focusedTextColor = TextPure,
                unfocusedTextColor = TextPrimary
            )
        )
    }
}

@Composable
private fun NotificationToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceElevated)
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TextPure, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(subtitle, color = TextSecondary, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = MabisCyanSecondary,
                uncheckedThumbColor = TextTertiary,
                uncheckedTrackColor = SurfaceCard
            )
        )
    }
}

@Composable
private fun TabButton(
    title: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) MabisCyanSecondary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) Color.Black else TextSecondary
        )
    }
}

@Composable
private fun AboutRow(title: String, value: String) {
    Column {
        Text(title, color = TextSecondary, fontSize = 11.sp)
        Text(value, color = TextPure, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun OperationCardItem(item: ApiFacilityOperationItem) {
    val isInProgress = item.status == "in_progress"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceElevated)
            .border(1.dp, if (isInProgress) BorderHighlight else BorderSubtle, RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(item.title, color = TextPure, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isInProgress) Color(0x3300E676) else Color(0x3306B6D4))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (isInProgress) "Devam Ediyor" else "Planlandı",
                    color = if (isInProgress) MabisGreenPrimary else MabisCyanSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Sorumlu: ${item.responsibleStaff}", color = TextSecondary, fontSize = 11.sp)
            Text("${item.animalCount} Hayvan", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text("Tarih: ${item.scheduledDate}", color = MabisLimeAccent, fontSize = 11.sp)
    }
}

/**
 * 9. Bildirim Merkezi Modalı (Header Bell Icon & Realtime Alerts)
 */
data class NotificationCardItem(
    val id: String,
    val category: String,
    val iconRes: Int,
    val title: String,
    val description: String,
    val time: String,
    val isUnread: Boolean,
    val actionLabel: String
)

@Composable
fun NotificationCenterModal(
    isOpen: Boolean,
    notifications: List<NotificationCardItem> = emptyList(),
    onDismiss: () -> Unit,
    onOpenInbox: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onMarkAllRead: () -> Unit = {}
) {
    if (!isOpen) return

    val context = LocalContext.current
    var selectedFilterIndex by remember { mutableIntStateOf(0) }

    val followUpdateCount = notifications.count { it.category == "animal_update" || it.category == "health" }
    val replyCount = notifications.count { it.category == "report_reply" || it.category == "emergency" }
    val inviteCount = notifications.count { it.category == "invitation" }
    val unreadCount = notifications.count { it.isUnread }

    val filters = listOf(
        "Tümü (${notifications.size})",
        "Hayvan Takip ($followUpdateCount)",
        "Kurum Yanıtı ($replyCount)",
        "Davetler ($inviteCount)"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.85f)
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, BorderMedium, RoundedCornerShape(24.dp)),
            color = ScreenBase
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // Header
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
                                .background(Color(0x2200E676)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_ui_bell),
                                contentDescription = "Bildirim",
                                tint = MabisGreenPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Bildirim Merkezi", color = TextPure, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                if (unreadCount > 0) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0x33EF4444))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text("$unreadCount Yeni", color = Color(0xFFEF4444), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Text("Sistem ve saha bildirimleri", color = TextSecondary, fontSize = 11.sp)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat", tint = TextSecondary, modifier = Modifier.size(20.dp))
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Filter chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    filters.forEachIndexed { index, filterTitle ->
                        val isSelected = selectedFilterIndex == index
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) MabisGreenPrimary else SurfaceElevated)
                                .border(1.dp, if (isSelected) MabisGreenPrimary else BorderSubtle, RoundedCornerShape(12.dp))
                                .clickable { selectedFilterIndex = index }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = filterTitle,
                                color = if (isSelected) Color(0xFF031410) else TextSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                val filtered = when (selectedFilterIndex) {
                    1 -> notifications.filter { it.category == "animal_update" || it.category == "health" }
                    2 -> notifications.filter { it.category == "report_reply" || it.category == "emergency" }
                    3 -> notifications.filter { it.category == "invitation" }
                    else -> notifications
                }

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x1A00E676))
                                    .border(1.dp, Color(0x3300E676), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_ui_bell),
                                    contentDescription = null,
                                    tint = MabisGreenPrimary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Henüz bildiriminiz yok",
                                color = TextPure,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tarama sonuçlarınız, ekip davetleriniz ve saha ihbar güncellemeleriniz burada listelenir.",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                lineHeight = 17.sp
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered) { notif ->
                            NotificationItemRow(
                                item = notif,
                                onActionClick = {
                                    when (notif.category) {
                                        "invitation" -> {
                                            onDismiss()
                                            onOpenInbox()
                                        }
                                        else -> {
                                            Toast.makeText(context, "${notif.title} seçildi.", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                // Alt aksiyon: Yalnızca okunmamış bildirim varsa gösterilir (Tercihler ve Davet Kutusu Profil sekmesinde yer alır)
                if (unreadCount > 0) {
                    Spacer(modifier = Modifier.height(14.dp))
                    GhostButton(
                        text = "Tümünü Okundu Yap",
                        onClick = onMarkAllRead,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationItemRow(
    item: NotificationCardItem,
    onActionClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceElevated)
            .border(1.dp, if (item.isUnread) BorderHighlight else BorderSubtle, RoundedCornerShape(14.dp))
            .clickable { onActionClick() }
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.Top) {
                Icon(
                    painter = painterResource(id = item.iconRes),
                    contentDescription = null,
                    tint = when (item.category) {
                        "emergency" -> Color(0xFFEF4444)
                        "health" -> MabisCyanSecondary
                        "invitation" -> MabisGreenPrimary
                        else -> MabisGreenPrimary
                    },
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(item.title, color = TextPure, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        if (item.isUnread) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(MabisGreenPrimary)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(item.description, color = TextSecondary, fontSize = 11.sp, lineHeight = 15.sp)
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(item.time, color = TextTertiary, fontSize = 10.sp)
            Text(
                text = "${item.actionLabel} →",
                color = MabisCyanSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

