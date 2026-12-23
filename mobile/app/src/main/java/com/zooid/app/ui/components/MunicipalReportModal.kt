package com.zooid.app.ui.components

import android.widget.Toast
import com.zooid.app.data.image.RememberScaledImageBitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zooid.app.data.api.ApiMunicipalReportRequest
import com.zooid.app.data.api.ApiNearbyInstitutionItem
import com.zooid.app.data.api.NetworkResult
import com.zooid.app.data.api.ZooIdApiClient
import com.zooid.app.data.location.NominatimGeocodingService
import com.zooid.app.data.model.GeoLocation
import com.zooid.app.ui.theme.BorderMedium
import com.zooid.app.ui.theme.BorderSubtle
import com.zooid.app.ui.theme.BrandCyan
import com.zooid.app.ui.theme.BrandEmerald
import com.zooid.app.ui.theme.SurfaceCard
import com.zooid.app.ui.theme.SurfaceElevated
import com.zooid.app.ui.theme.TextPrimary
import com.zooid.app.ui.theme.TextPure
import com.zooid.app.ui.theme.TextSecondary
import com.zooid.app.ui.theme.TextTertiary
import kotlinx.coroutines.launch
import java.io.File

/**
 * Belediyeye Biyometrik Sokak Hayvanı Kayıt / İhbar Formu Modalı.
 *
 * Veritabanında (Mahalle, İlçe, İl, Ülke) kaydı bulunamayan sokak hayvanları için
 * vatandaşın belediye veteriner işlerine fotoğraflı ve konumlu resmi bildirim açmasını sağlar.
 */
@Composable
fun MunicipalReportModal(
    initialSpecies: String = "dog",
    initialLocation: GeoLocation,
    attachedImageFile: File? = null,
    onDismiss: () -> Unit,
    onReportSubmitted: (trackingNumber: String) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var selectedSpecies by remember { mutableStateOf(initialSpecies) }
    var selectedProvince by remember { mutableStateOf(initialLocation.province) }
    var selectedDistrict by remember { mutableStateOf(initialLocation.district) }
    var selectedNeighborhood by remember { mutableStateOf(initialLocation.neighborhood) }
    var selectedCondition by remember { mutableStateOf("needs_neutering") }
    var citizenNotes by remember { mutableStateOf("") }
    var reporterNameInput by remember { mutableStateOf("") }
    var reporterPhoneInput by remember { mutableStateOf("") }

    var isSubmitting by remember { mutableStateOf(false) }
    var submittedTrackingCode by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val apiClient = remember { ZooIdApiClient.GetInstance() }
    val targetLat = initialLocation.latitude ?: 40.991
    val targetLon = initialLocation.longitude ?: 29.027
    var nearbyInstitutions by remember { mutableStateOf<List<ApiNearbyInstitutionItem>>(emptyList()) }
    var isLoadingInstitutions by remember { mutableStateOf(true) }
    var selectedInstitutionIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var focusedPreviewInstitution by remember { mutableStateOf<Pair<Double, Double>?>(null) }

    LaunchedEffect(targetLat, targetLon) {
        isLoadingInstitutions = true
        when (val result = apiClient.GetNearbyInstitutions(targetLat, targetLon, maxDistanceKm = 10.0)) {
            is NetworkResult.Success -> {
                nearbyInstitutions = result.data
                if (selectedInstitutionIds.isEmpty() && result.data.isNotEmpty()) {
                    selectedInstitutionIds = setOf(result.data.first().institutionId)
                }
            }
            else -> {
                nearbyInstitutions = emptyList()
            }
        }
        isLoadingInstitutions = false
    }

    val conditionOptions = listOf(
        "needs_neutering" to "Kısırlaştırma Gerekli",
        "healthy" to "Genel Sağlık & Kayıt",
        "injured" to "Yaralı / Acil Müdahale",
        "lost" to "Kayıp Hayvan Bildirimi",
        "aggressive" to "Saldırganlık Gözlemi"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .clip(RoundedCornerShape(22.dp))
                .border(1.dp, BorderMedium, RoundedCornerShape(22.dp)),
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // BAŞARILI BİLDİRİM GÖSTERİMİ
                if (submittedTrackingCode != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .background(BrandEmerald.copy(alpha = 0.15f), CircleShape)
                                .border(1.dp, BrandEmerald, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = BrandEmerald,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "Belediye Kayıt Bildirimi Alındı",
                            color = TextPure,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "İlgili belediye veteriner ekipleri bölgeyi incelemek üzere görevlendirildi.",
                            color = TextSecondary,
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        // Takip Numarası Kartı
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SurfaceElevated, RoundedCornerShape(14.dp))
                                .border(1.dp, BrandCyan.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                                .padding(14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "RESMİ TAKİP KODUNUZ",
                                    color = TextTertiary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = submittedTrackingCode!!,
                                    color = BrandCyan,
                                    fontSize = 18.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "$selectedNeighborhood, $selectedDistrict / $selectedProvince",
                                    color = TextSecondary,
                                    fontSize = 11.5.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        PrimaryButton(
                            text = "Tamam & Ana Menüye Dön",
                            onClick = {
                                onReportSubmitted(submittedTrackingCode!!)
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    // FORM İÇERİĞİ
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(BrandCyan.copy(alpha = 0.15f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = BrandCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Belediyeye Kayıt / İhbar Formu",
                                    color = TextPure,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Sahipsiz hayvan resmi kayıt ve aşı/bakım talebi",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(SurfaceElevated)
                                .clickable { onDismiss() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Kapat",
                                tint = TextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Ön Bilgilendirme Kutusu
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0x1AEAB308), RoundedCornerShape(12.dp))
                            .border(1.dp, Color(0x4DEAB308), RoundedCornerShape(12.dp))
                            .padding(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Taranan sokak hayvanı hiçbir kademede (Mahalle, İlçe, İl, Ülke) bulunamadı. Belediyeye kayıt talebi açabilirsiniz.",
                                color = Color(0xFFFDE68A),
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Fotoğraf Önizleme (Varsa)
                    if (attachedImageFile != null && attachedImageFile.exists()) {
                        val attachedPreviewBitmap = RememberScaledImageBitmap(
                            filePath = attachedImageFile.absolutePath,
                            maxDimensionPx = 640,
                        )
                        if (attachedPreviewBitmap != null) {
                            Image(
                                bitmap = attachedPreviewBitmap,
                                contentDescription = "Biyometrik Görsel",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, BrandEmerald, RoundedCornerShape(12.dp))
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }

                    // Tür Seçimi (Köpek / Kedi)
                    Text(text = "Hayvan Türü", color = TextSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selectedSpecies == "dog") BrandEmerald else SurfaceElevated)
                                .border(1.dp, if (selectedSpecies == "dog") BrandEmerald else BorderSubtle, RoundedCornerShape(12.dp))
                                .clickable { selectedSpecies = "dog" }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Sokak Köpeği",
                                color = if (selectedSpecies == "dog") Color.Black else TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selectedSpecies == "cat") BrandEmerald else SurfaceElevated)
                                .border(1.dp, if (selectedSpecies == "cat") BrandEmerald else BorderSubtle, RoundedCornerShape(12.dp))
                                .clickable { selectedSpecies = "cat" }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Sokak Kedisi",
                                color = if (selectedSpecies == "cat") Color.Black else TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Konum Alanı
                    Text(text = "Bildirim Konumu (İl / İlçe / Mahalle)", color = TextSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceElevated, RoundedCornerShape(12.dp))
                            .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = BrandEmerald, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$selectedNeighborhood, $selectedDistrict / $selectedProvince",
                                color = TextPure,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Durum & Talep Tipi
                    Text(text = "Talep ve Sağlık Durumu", color = TextSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        conditionOptions.forEach { (condKey, condLabel) ->
                            val isSelected = selectedCondition == condKey
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) BrandCyan.copy(alpha = 0.15f) else SurfaceElevated)
                                    .border(1.dp, if (isSelected) BrandCyan else BorderSubtle, RoundedCornerShape(10.dp))
                                    .clickable { selectedCondition = condKey }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = condLabel,
                                        color = if (isSelected) BrandCyan else TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                    if (isSelected) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = BrandCyan, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Vatandaş Açıklama Notları
                    Text(text = "Vatandaş Açıklaması / Gözlem", color = TextSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = citizenNotes,
                        onValueChange = { citizenNotes = it },
                        placeholder = { Text("Örn: Park civarında besleniyor, kulak küpesi yok.", fontSize = 12.sp, color = TextTertiary) },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = SurfaceElevated,
                            unfocusedContainerColor = SurfaceElevated,
                            focusedBorderColor = BrandEmerald,
                            unfocusedBorderColor = BorderSubtle,
                            focusedTextColor = TextPure,
                            unfocusedTextColor = TextPrimary
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // İletişim Bilgileri (Opsiyonel)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = reporterNameInput,
                            onValueChange = { reporterNameInput = it },
                            label = { Text("Ad Soyad (Opsiyonel)", fontSize = 11.sp, color = TextSecondary) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = SurfaceElevated,
                                unfocusedContainerColor = SurfaceElevated,
                                focusedBorderColor = BrandEmerald,
                                unfocusedBorderColor = BorderSubtle,
                                focusedTextColor = TextPure,
                                unfocusedTextColor = TextPrimary
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = reporterPhoneInput,
                            onValueChange = { reporterPhoneInput = it },
                            label = { Text("Telefon (Opsiyonel)", fontSize = 11.sp, color = TextSecondary) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = SurfaceElevated,
                                unfocusedContainerColor = SurfaceElevated,
                                focusedBorderColor = BrandEmerald,
                                unfocusedBorderColor = BorderSubtle,
                                focusedTextColor = TextPure,
                                unfocusedTextColor = TextPrimary
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // 10 km Çevresindeki Kayıtlı Kurumsal Alıcılar (Serbest yazılamaz, çoklu seçilebilir)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "10 km Çevresindeki Kurumlar (${selectedInstitutionIds.size} seçili)",
                            color = BrandCyan,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (nearbyInstitutions.size > 1) {
                            val allSelected = selectedInstitutionIds.size == nearbyInstitutions.size
                            Text(
                                text = if (allSelected) "Temizle" else "Tümünü Seç",
                                color = BrandEmerald,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable {
                                    selectedInstitutionIds = if (allSelected) {
                                        emptySet()
                                    } else {
                                        nearbyInstitutions.map { it.institutionId }.toSet()
                                    }
                                    errorMessage = null
                                }
                            )
                        }
                    }
                    Text(
                        text = "Kurum adı elle girilemez; yalnızca 10 km içindeki kayıtlı kurumlardan bir veya birkaçını seçebilirsiniz.",
                        color = TextTertiary,
                        fontSize = 10.sp,
                        lineHeight = 13.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    when {
                        isLoadingInstitutions -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(color = BrandCyan, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("10 km çevresindeki kurumlar yükleniyor...", color = TextSecondary, fontSize = 11.sp)
                            }
                        }
                        nearbyInstitutions.isEmpty() -> {
                            Text(
                                text = "Konumunuzun 10 km çevresinde sistemde kayıtlı kurumsal hesap bulunamadı.",
                                color = Color(0xFFFF9100),
                                fontSize = 11.sp
                            )
                        }
                        else -> {
                            val previewPins = buildList {
                                add(
                                    OsmPinSpec(
                                        pinId = "municipal_report_origin",
                                        latitude = targetLat,
                                        longitude = targetLon,
                                        title = "İhbar Konumu",
                                        snippet = "$selectedDistrict / $selectedProvince",
                                        colorArgb = android.graphics.Color.parseColor("#FF9100"),
                                        radiusDp = 11f
                                    )
                                )
                                nearbyInstitutions.forEach { instPin ->
                                    val isPinChosen = instPin.institutionId in selectedInstitutionIds
                                    add(
                                        OsmPinSpec(
                                            pinId = instPin.institutionId,
                                            latitude = instPin.latitude,
                                            longitude = instPin.longitude,
                                            title = instPin.name,
                                            snippet = instPin.address ?: "${instPin.district} / ${instPin.province}",
                                            colorArgb = if (isPinChosen) {
                                                android.graphics.Color.parseColor("#00E676")
                                            } else {
                                                android.graphics.Color.parseColor("#00E5FF")
                                            },
                                            radiusDp = if (isPinChosen) 12f else 9.5f
                                        )
                                    )
                                }
                            }
                            CompactOsmPinMapCard(
                                pins = previewPins,
                                height = 155.dp,
                                focusLatLon = focusedPreviewInstitution,
                                focusZoom = 15.2
                            )
                            Text(
                                text = "Turuncu: İhbar yeri • Cyan: 10 km içi kurumlar • Yeşil: Seçili kurumlar",
                                color = TextTertiary,
                                fontSize = 9.5.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 160.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                nearbyInstitutions.forEach { instItem ->
                                    val isChosen = instItem.institutionId in selectedInstitutionIds
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isChosen) BrandEmerald.copy(alpha = 0.14f) else SurfaceElevated)
                                            .border(1.dp, if (isChosen) BrandEmerald else BorderSubtle, RoundedCornerShape(10.dp))
                                            .clickable {
                                                selectedInstitutionIds = if (isChosen) {
                                                    selectedInstitutionIds - instItem.institutionId
                                                } else {
                                                    selectedInstitutionIds + instItem.institutionId
                                                }
                                                errorMessage = null
                                            }
                                            .padding(horizontal = 10.dp, vertical = 7.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(if (isChosen) BrandEmerald else SurfaceCard)
                                                    .border(1.dp, if (isChosen) BrandEmerald else BorderSubtle, RoundedCornerShape(5.dp)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isChosen) {
                                                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(12.dp))
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(instItem.priorityBadge, color = BrandCyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                                    Text(
                                                        text = NominatimGeocodingService.FormatDistanceLabel(instItem.distanceKm),
                                                        color = BrandEmerald,
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                Text(
                                                    text = instItem.name,
                                                    color = TextPure,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = instItem.address?.takeIf { addr -> addr.isNotBlank() }
                                                        ?: "${instItem.district} / ${instItem.province}",
                                                    color = TextSecondary,
                                                    fontSize = 9.5.sp,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "Haritada Gör →",
                                                    color = BrandCyan,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .padding(top = 2.dp)
                                                        .clickable {
                                                            focusedPreviewInstitution = Pair(instItem.latitude, instItem.longitude)
                                                        }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = errorMessage ?: "", color = Color(0xFFFF4D6D), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Gönder Butonu
                    PrimaryButton(
                        text = if (selectedInstitutionIds.size > 1) {
                            "Seçili ${selectedInstitutionIds.size} Kuruma Bildirim Gönder"
                        } else {
                            "Seçili Kuruma Bildirim Gönder"
                        },
                        isLoading = isSubmitting,
                        onClick = {
                            if (nearbyInstitutions.isNotEmpty() && selectedInstitutionIds.isEmpty()) {
                                errorMessage = "Lütfen 10 km çevresindeki listeden en az bir kurum seçin."
                                return@PrimaryButton
                            }
                            if (nearbyInstitutions.isEmpty()) {
                                errorMessage = "10 km çevresinde kayıtlı kurum bulunamadığı için kurumsal mesaj gönderilemiyor."
                                return@PrimaryButton
                            }
                            isSubmitting = true
                            errorMessage = null
                            coroutineScope.launch {
                                try {
                                    val chosenIds = nearbyInstitutions
                                        .filter { it.institutionId in selectedInstitutionIds }
                                        .map { it.institutionId }
                                    val req = ApiMunicipalReportRequest(
                                        species = selectedSpecies,
                                        province = selectedProvince,
                                        district = selectedDistrict,
                                        neighborhood = selectedNeighborhood,
                                        latitude = targetLat,
                                        longitude = targetLon,
                                        healthStatus = selectedCondition,
                                        notes = citizenNotes.trim().ifEmpty { "Kullanıcı sokak hayvanı biyometrik taramasından resmi bildirim açtı." },
                                        reporterName = reporterNameInput.trim(),
                                        reporterPhone = reporterPhoneInput.trim(),
                                        localImagePath = attachedImageFile?.absolutePath,
                                        targetFacilityIds = chosenIds
                                    )
                                    val result = apiClient.SubmitMunicipalReport(req)
                                    when (result) {
                                        is NetworkResult.Success -> {
                                            submittedTrackingCode = result.data.trackingNumber
                                            Toast.makeText(context, "Kurumsal bildirim seçili alıcılara iletildi!", Toast.LENGTH_SHORT).show()
                                        }
                                        is NetworkResult.Error -> {
                                            errorMessage = result.errorMessage
                                        }
                                        else -> {
                                            errorMessage = "Sunucuya erişilemediği için kurumsal mesaj iletilemedi."
                                        }
                                    }
                                } finally {
                                    isSubmitting = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
