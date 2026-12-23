package com.zooid.app.ui.components

import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.zooid.app.data.location.CurrentLocationProvider
import com.zooid.app.data.location.LocationDetectionResult
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zooid.app.R
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zooid.app.data.model.GeoLocation
import com.zooid.app.data.model.LocationHierarchy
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

/**
 * 5 İl, 12 İlçe ve Mahalle Seçici Şık Dialog Penceresi.
 */
@Composable
fun LocationSelectorModal(
    currentLocation: GeoLocation,
    onLocationSelected: (GeoLocation) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedProvince by remember { mutableStateOf(currentLocation.province) }
    var selectedDistrict by remember { mutableStateOf(currentLocation.district) }
    var selectedNeighborhood by remember { mutableStateOf(currentLocation.neighborhood) }
    var customNeighborhoodInput by remember { mutableStateOf("") }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val locationProvider = remember { CurrentLocationProvider() }
    var isDetectingGps by remember { mutableStateOf(false) }
    var detectedGpsStatus by remember { mutableStateOf<String?>(null) }

    val provincesList = remember { LocationHierarchy.GetProvinces() }
    val districtsList = remember(selectedProvince) {
        LocationHierarchy.GetDistricts(selectedProvince).ifEmpty {
            listOf("Kadıköy", "Beşiktaş", "Üsküdar", "Şişli", "Fatih", "Beyoğlu", "Bakırköy", "Maltepe", "Ataşehir", "Sarıyer", "Kartal", "Pendik")
        }
    }
    val sampleNeighborhoods = remember(selectedProvince, selectedDistrict) {
        LocationHierarchy.GetNeighborhoods(selectedProvince, selectedDistrict).ifEmpty {
            listOf("Merkez", "Cumhuriyet", "Atatürk", "Yenimahalle", "Göztepe", "Sahil", "Park")
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.94f)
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
                // Başlık & Kapat Butonu
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(BrandEmerald.copy(alpha = 0.12f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = BrandEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Bölge & Konum Seçimi",
                                color = TextPure,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Kademeli arama için mahalle belirleyin",
                                color = TextSecondary,
                                fontSize = 11.5.sp
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(SurfaceElevated)
                            .clickable { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Kapat",
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Canlı GPS ile Otomatik Konum Bul Butonu
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            coroutineScope.launch {
                                isDetectingGps = true
                                when (val result = locationProvider.DetectCurrentLocation(context)) {
                                    is LocationDetectionResult.Success -> {
                                        selectedProvince = result.location.province
                                        selectedDistrict = result.location.district
                                        selectedNeighborhood = result.location.neighborhood
                                        detectedGpsStatus = "${result.location.toDisplayName()} (±${result.accuracyMeters.toInt()}m)"
                                        Toast.makeText(context, "Mevcut konum tespit edildi!", Toast.LENGTH_SHORT).show()
                                    }
                                    is LocationDetectionResult.PermissionNeeded -> {
                                        Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                                    }
                                    is LocationDetectionResult.ProviderDisabled -> {
                                        Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                                    }
                                    is LocationDetectionResult.Error -> {
                                        Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                                    }
                                }
                                isDetectingGps = false
                            }
                        },
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDetectingGps) BrandEmerald.copy(alpha = 0.2f) else SurfaceElevated
                    ),
                    border = BorderStroke(1.2.dp, BrandEmerald.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(BrandEmerald.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_ui_gps),
                                    contentDescription = "GPS",
                                    tint = BrandEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (isDetectingGps) "Canlı Konum Aranıyor..." else "Mevcut Konumumu Bul (GPS)",
                                    color = BrandEmerald,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = detectedGpsStatus ?: "GPS ile il, ilçe ve mahalleyi otomatik doldur",
                                    color = TextSecondary,
                                    fontSize = 10.sp,
                                    maxLines = 1
                                )
                            }
                        }
                        if (isDetectingGps) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_ui_refresh),
                                contentDescription = "Aranıyor",
                                tint = BrandEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_ui_check),
                                contentDescription = "Hazır",
                                tint = BrandEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 1. İL SEÇİMİ (5 İL)
                Text(
                    text = "1. İL SEÇİN (5 ŞEHİR)",
                    color = BrandEmerald,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(provincesList) { province ->
                        val isSelected = selectedProvince == province
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) BrandEmerald else SurfaceElevated)
                                .border(1.dp, if (isSelected) BrandEmerald else BorderSubtle, RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedProvince = province
                                    val newDistricts = LocationHierarchy.GetDistricts(province)
                                    if (newDistricts.isNotEmpty()) {
                                        selectedDistrict = newDistricts.first()
                                        val newHoods = LocationHierarchy.GetNeighborhoods(province, selectedDistrict)
                                        selectedNeighborhood = newHoods.firstOrNull() ?: "Merkez"
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = province,
                                color = if (isSelected) Color.Black else TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 2. İLÇE SEÇİMİ (12 İLÇE)
                Text(
                    text = "2. İLÇE SEÇİN (${districtsList.size} İLÇE)",
                    color = BrandCyan,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(districtsList) { district ->
                        val isSelected = selectedDistrict == district
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) BrandCyan else SurfaceElevated)
                                .border(1.dp, if (isSelected) BrandCyan else BorderSubtle, RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedDistrict = district
                                    val newHoods = LocationHierarchy.GetNeighborhoods(selectedProvince, district)
                                    selectedNeighborhood = newHoods.firstOrNull() ?: "Merkez"
                                }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = district,
                                color = if (isSelected) Color.Black else TextPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 3. MAHALLE SEÇİMİ VEYA GİRİŞİ
                Text(
                    text = "3. MAHALLE SEÇİN VEYA YAZIN",
                    color = TextSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(sampleNeighborhoods) { neighborhood ->
                        val isSelected = selectedNeighborhood == neighborhood
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) BrandEmerald.copy(alpha = 0.2f) else SurfaceElevated)
                                .border(1.dp, if (isSelected) BrandEmerald else BorderSubtle, RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedNeighborhood = neighborhood
                                    customNeighborhoodInput = ""
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = neighborhood,
                                color = if (isSelected) BrandEmerald else TextSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Manuel Mahalle Girişi
                OutlinedTextField(
                    value = customNeighborhoodInput,
                    onValueChange = {
                        customNeighborhoodInput = it
                        if (it.isNotBlank()) selectedNeighborhood = it.trim()
                    },
                    placeholder = { Text("Farklı bir mahalle adı girin...", fontSize = 12.sp, color = TextTertiary) },
                    modifier = Modifier.fillMaxWidth(),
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

                Spacer(modifier = Modifier.height(18.dp))

                // Seçilen Konum Özeti
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BrandEmerald.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                        .border(1.dp, BrandEmerald.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = BrandEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Aktif Bölge: $selectedNeighborhood, $selectedDistrict / $selectedProvince",
                            color = TextPure,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Kaydet Butonu
                PrimaryButton(
                    text = "Konumu Uygula",
                    onClick = {
                        val finalNeighborhood = customNeighborhoodInput.trim().ifEmpty { selectedNeighborhood }
                        val newLoc = GeoLocation(
                            province = selectedProvince,
                            district = selectedDistrict,
                            neighborhood = finalNeighborhood
                        )
                        onLocationSelected(newLoc)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
