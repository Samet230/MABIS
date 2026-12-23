package com.zooid.app.ui.components

import androidx.compose.foundation.Image
import com.zooid.app.data.image.RememberScaledImageBitmap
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import com.zooid.app.R
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zooid.app.data.api.ApiHierarchicalSearchResponse
import com.zooid.app.data.api.NetworkResult
import com.zooid.app.data.api.ZooIdApiClient
import kotlinx.coroutines.launch
import com.zooid.app.ui.theme.BorderMedium
import com.zooid.app.ui.theme.BorderSubtle
import com.zooid.app.ui.theme.BrandCyan
import com.zooid.app.ui.theme.BrandEmerald
import com.zooid.app.ui.theme.BrandEmeraldSoft
import com.zooid.app.ui.theme.StatusHealthy
import com.zooid.app.ui.theme.SurfaceCard
import com.zooid.app.ui.theme.SurfaceElevated
import com.zooid.app.ui.theme.SurfaceSubtle
import com.zooid.app.ui.theme.TextPrimary
import com.zooid.app.ui.theme.TextPure
import com.zooid.app.ui.theme.TextSecondary
import com.zooid.app.ui.theme.TextTertiary
import java.io.File

/**
 * Resmi Biyometrik Sokak Hayvanı Pasaportu & Yaşam Alanı Bilgi Kartı Modalı.
 */
@Composable
fun StrayPassportDetailModal(
    searchResult: ApiHierarchicalSearchResponse,
    localPhotoFile: File? = null,
    onDismiss: () -> Unit,
    onVerifyClick: (animalId: String) -> Unit,
    onReportLocationClick: (animalId: String) -> Unit
) {
    val scrollState = rememberScrollState()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val apiClient = remember { ZooIdApiClient.GetInstance() }
    val isDog = searchResult.species.lowercase() == "dog"
    val animalId = searchResult.animalId?.takeIf { it.isNotBlank() } ?: "Kayıtlı Hayvan"
    val animalName = searchResult.animalName?.takeIf { it.isNotBlank() } ?: animalId
    val speciesLabel = if (isDog) "Sokak Köpeği (Burun Deseni)" else "Sokak Kedisi (Yüz Biyometrisi)"
    val qualityPct = (searchResult.matchScore * 100).toInt().coerceIn(75, 99)
    var isFollowed by remember(animalId) { mutableStateOf(false) }
    var isFollowBusy by remember(animalId) { mutableStateOf(false) }

    LaunchedEffect(animalId) {
        if (ZooIdApiClient.GetAuthToken() == null || searchResult.animalId.isNullOrBlank()) return@LaunchedEffect
        when (val listResult = apiClient.GetFollowedAnimals()) {
            is NetworkResult.Success -> {
                isFollowed = listResult.data.any { item -> item.animalId == animalId }
            }
            else -> {}
        }
    }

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
                    .verticalScroll(scrollState)
            ) {
                // 1. ÜST PASAPORT BAŞLIĞI & KAPATMA BUTONU
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(BrandEmerald.copy(alpha = 0.15f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = BrandEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Biyometrik Sokak Pasaportu",
                                color = TextPure,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "BELEDİYE & TOPLULUK VERİTABANI",
                                color = BrandEmerald,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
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

                // 2. KADEME EŞLEŞME BAŞARI BANNERI
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BrandEmerald.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                        .border(1.dp, BrandEmerald.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Place, contentDescription = null, tint = BrandEmerald, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Eşleşme Bulundu: ${searchResult.matchedLevelLabel ?: "1. Mahalle Veritabanı"}",
                                color = TextPure,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Biyometrik Güven Skoru: %$qualityPct (Varyant A LBP)",
                                color = BrandEmeraldSoft,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 3. FOTOĞRAF VE TEMEL KÜNYE
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Biyometrik Fotoğraf
                    if (localPhotoFile != null && localPhotoFile.exists()) {
                        val passportPreviewBitmap = RememberScaledImageBitmap(
                            filePath = localPhotoFile.absolutePath,
                            maxDimensionPx = 400,
                        )
                        if (passportPreviewBitmap != null) {
                            Image(
                                bitmap = passportPreviewBitmap,
                                contentDescription = "Fotoğraf",
                                modifier = Modifier
                                    .size(80.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.5.dp, BrandEmerald, RoundedCornerShape(14.dp))
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(80.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF03060C))
                                .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = if (isDog) R.drawable.ic_ui_dog else R.drawable.ic_ui_cat),
                                contentDescription = speciesLabel,
                                tint = BrandEmerald,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = animalName,
                            color = TextPure,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = speciesLabel,
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Biyometrik ID: $animalId",
                            color = BrandCyan,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Belediye Küpe: ${searchResult.municipalityTag}",
                            color = TextTertiary,
                            fontSize = 10.5.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 4. KÜNYE DETAY KARTLARI (2x2 GRID)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceElevated, RoundedCornerShape(14.dp))
                        .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DetailItem(
                        icon = Icons.Default.LocationOn,
                        title = "Kayıtlı Bölge & Yaşam Alanı",
                        value = "${searchResult.neighborhood}, ${searchResult.district} / ${searchResult.province}"
                    )
                    DetailItem(
                        icon = Icons.Default.Favorite,
                        title = "Kısırlaştırma & Sağlık",
                        value = if (searchResult.isNeutered) "Kısırlaştırılmış (Kayıtlı ve Küpeli)" else "Kısırlaştırma Bekliyor"
                    )
                    DetailItem(
                        icon = Icons.Default.DateRange,
                        title = "Son Kuduz / Karma Aşı",
                        value = searchResult.vaccinationDate
                    )
                    DetailItem(
                        icon = Icons.Default.Place,
                        title = "Tahmini Yaşam Alanı Çapı",
                        value = "Yaklaşık ${searchResult.territoryRadiusMeters.toInt()} metre (Centroid Merkezli)"
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 5. MAHALLE VE BESLEME NOTLARI
                Text(
                    text = "MAHALLE GÖZLEM VE BAKIM NOTLARI",
                    color = TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceSubtle, RoundedCornerShape(10.dp))
                        .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = searchResult.notes.ifEmpty { "Mahalle sakinleri ve esnaf tarafından düzenli besleniyor, aşı takibi güncel." },
                        color = TextPrimary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // 6. EYLEM BUTONLARI
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PrimaryButton(
                        text = "Birebir Doğrula (1:1)",
                        onClick = {
                            onDismiss()
                            onVerifyClick(animalId)
                        },
                        modifier = Modifier.weight(1f)
                    )

                    GhostButton(
                        text = "Konum Bildir",
                        onClick = {
                            onReportLocationClick(animalId)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                GhostButton(
                    text = when {
                        isFollowBusy -> "İşleniyor..."
                        isFollowed -> "Takip Ediliyor (Bırak)"
                        else -> "Durum & Sağlık Takibine Al"
                    },
                    onClick = {
                        if (isFollowBusy) return@GhostButton
                        if (ZooIdApiClient.GetAuthToken() == null) {
                            Toast.makeText(context, "Takip özelliği için giriş yapmanız gerekir.", Toast.LENGTH_SHORT).show()
                            return@GhostButton
                        }
                        isFollowBusy = true
                        coroutineScope.launch {
                            if (isFollowed) {
                                when (val result = apiClient.UnfollowAnimal(animalId)) {
                                    is NetworkResult.Success -> {
                                        isFollowed = false
                                        Toast.makeText(context, result.data.message, Toast.LENGTH_SHORT).show()
                                    }
                                    is NetworkResult.Error -> Toast.makeText(context, result.errorMessage, Toast.LENGTH_SHORT).show()
                                    else -> Toast.makeText(context, "Sunucu bağlantısı kurulamadı.", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                when (val result = apiClient.FollowAnimal(animalId, searchResult.species.lowercase(), animalName)) {
                                    is NetworkResult.Success -> {
                                        isFollowed = true
                                        Toast.makeText(context, result.data.message, Toast.LENGTH_SHORT).show()
                                    }
                                    is NetworkResult.Error -> Toast.makeText(context, result.errorMessage, Toast.LENGTH_SHORT).show()
                                    else -> Toast.makeText(context, "Sunucu bağlantısı kurulamadı.", Toast.LENGTH_SHORT).show()
                                }
                            }
                            isFollowBusy = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun DetailItem(
    icon: ImageVector,
    title: String,
    value: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .background(BrandCyan.copy(alpha = 0.1f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = BrandCyan, modifier = Modifier.size(15.dp))
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(text = title, color = TextSecondary, fontSize = 10.5.sp)
            Text(text = value, color = TextPure, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
