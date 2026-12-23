package com.zooid.app.ui.components.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zooid.app.data.api.ApiFollowedAnimalItem
import com.zooid.app.data.api.ApiMapFocusPoint
import com.zooid.app.data.api.ApiMyMapPointItem
import com.zooid.app.data.api.ApiNearbyAnimalItem
import com.zooid.app.data.model.AnimalRecord
import com.zooid.app.ui.theme.MabisCyanSecondary
import com.zooid.app.ui.theme.MabisGreenPrimary
import com.zooid.app.ui.theme.TextPure
import com.zooid.app.ui.theme.TextSecondary
import com.zooid.app.ui.theme.TextTertiary
import java.util.Locale

data class HealthDistributionItem(
    val categoryTitle: String,
    val percentageRatio: Float,
    val countText: String,
    val indicatorColor: Color
)

data class DemographicBreakdownItem(
    val demographicTitle: String,
    val percentageRatio: Float,
    val percentageText: String,
    val countText: String,
    val indicatorColor: Color
)

private fun ComputeHealthDistribution(animals: List<AnimalRecord>): List<HealthDistributionItem> {
    val totalCount = animals.size
    if (totalCount == 0) return emptyList()

    val healthyCount = animals.count { it.healthStatus == AnimalRecord.HEALTHY }
    val sickCount = animals.count { it.healthStatus == AnimalRecord.SICK }
    val quarantineCount = animals.count { it.healthStatus == AnimalRecord.QUARANTINE }
    val otherCount = (totalCount - healthyCount - sickCount - quarantineCount).coerceAtLeast(0)

    fun pct(count: Int): Int = ((count * 100.0) / totalCount).toInt()

    return listOf(
        HealthDistributionItem(
            categoryTitle = "Sağlıklı",
            percentageRatio = (healthyCount.toFloat() / totalCount).coerceAtLeast(0f),
            countText = "$healthyCount (%${pct(healthyCount)})",
            indicatorColor = Color(0xFF00E676)
        ),
        HealthDistributionItem(
            categoryTitle = "Tedavide",
            percentageRatio = (sickCount.toFloat() / totalCount).coerceAtLeast(0f),
            countText = "$sickCount (%${pct(sickCount)})",
            indicatorColor = Color(0xFF00E5FF)
        ),
        HealthDistributionItem(
            categoryTitle = "Karantina",
            percentageRatio = (quarantineCount.toFloat() / totalCount).coerceAtLeast(0f),
            countText = "$quarantineCount (%${pct(quarantineCount)})",
            indicatorColor = Color(0xFFEF4444)
        ),
        HealthDistributionItem(
            categoryTitle = "Diğer",
            percentageRatio = (otherCount.toFloat() / totalCount).coerceAtLeast(0f),
            countText = "$otherCount (%${pct(otherCount)})",
            indicatorColor = Color(0xFFB388FF)
        )
    )
}

private fun ComputeDemographicBreakdown(
    isStray: Boolean,
    animals: List<AnimalRecord>
): List<DemographicBreakdownItem> {
    val totalCount = animals.size
    if (totalCount == 0) return emptyList()

    val palette = listOf(
        Color(0xFF00E676),
        Color(0xFF00E5FF),
        Color(0xFF38BDF8),
        Color(0xFFB388FF)
    )

    val grouped = animals.groupBy { record ->
        val rawLabel = if (isStray) {
            when (record.species) {
                AnimalRecord.SPECIES_DOG -> "Köpek"
                AnimalRecord.SPECIES_CAT -> "Kedi"
                else -> record.breed.ifBlank { "Diğer" }
            }
        } else {
            record.breed.ifBlank { "Belirtilmemiş Irk" }
        }
        rawLabel.trim()
    }
        .entries
        .sortedByDescending { it.value.size }
        .take(4)

    return grouped.mapIndexed { index, entry ->
        val count = entry.value.size
        val ratio = (count.toFloat() / totalCount).coerceIn(0.04f, 1f)
        val percent = ((count * 100.0) / totalCount).toInt()
        val unitLabel = if (isStray) "Kayıt" else "Baş"
        DemographicBreakdownItem(
            demographicTitle = entry.key,
            percentageRatio = ratio,
            percentageText = "%$percent",
            countText = "$count $unitLabel",
            indicatorColor = palette[index % palette.size]
        )
    }
}

@Composable
private fun EmptyAnalyticsCard(
    isStray: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
        border = BorderStroke(1.dp, Color(0x2E00E676))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(0x1F00E676))
                    .border(1.dp, Color(0x4400E676), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.BarChart,
                    contentDescription = null,
                    tint = MabisGreenPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (isStray) "Henüz saha analitik verisi yok" else "Henüz sürü analitik verisi yok",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = TextPure,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "İlk biyometrik hayvan kaydınızı oluşturduğunuzda sağlık dağılımı ve ırk/tür analitiği burada gerçek verilerle otomatik hesaplanır.",
                fontSize = 11.5.sp,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 16.sp
            )
        }
    }
}

@Composable
private fun HealthDistributionCard(
    isStray: Boolean,
    animals: List<AnimalRecord>
) {
    val healthItemList = remember(animals) { ComputeHealthDistribution(animals) }
    if (healthItemList.isEmpty()) return

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
        border = BorderStroke(1.dp, Color(0x3300E676))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x2200E5FF)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HealthAndSafety,
                        contentDescription = null,
                        tint = MabisCyanSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column {
                    Text(
                        text = if (isStray) "Sağlık ve Müdahale Durumu" else "Sürü Sağlık & Durum Dağılımı",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure
                    )
                    Text(
                        text = "Toplam ${animals.size} gerçek kayıt üzerinden hesaplandı",
                        fontSize = 10.5.sp,
                        color = TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val visibleSegments = healthItemList.filter { it.percentageRatio > 0f }
            if (visibleSegments.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF04191C))
                ) {
                    visibleSegments.forEachIndexed { itemIndex, healthItem ->
                        Box(
                            modifier = Modifier
                                .weight(healthItem.percentageRatio)
                                .fillMaxSize()
                                .background(healthItem.indicatorColor)
                        )
                        if (itemIndex < visibleSegments.size - 1) {
                            Spacer(modifier = Modifier.width(2.dp))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HealthLegendChip(healthItem = healthItemList[0], modifier = Modifier.weight(1f))
                    HealthLegendChip(healthItem = healthItemList[1], modifier = Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HealthLegendChip(healthItem = healthItemList[2], modifier = Modifier.weight(1f))
                    HealthLegendChip(healthItem = healthItemList[3], modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun HealthLegendChip(
    healthItem: HealthDistributionItem,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF06191D))
            .border(0.8.dp, Color(0x2200E5FF), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(healthItem.indicatorColor)
            )
            Column {
                Text(
                    text = healthItem.categoryTitle,
                    fontSize = 10.5.sp,
                    color = TextSecondary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = healthItem.countText,
                    fontSize = 12.sp,
                    color = TextPure,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun DemographicBreakdownCard(
    isStray: Boolean,
    animals: List<AnimalRecord>
) {
    val demographicItemList = remember(isStray, animals) {
        ComputeDemographicBreakdown(isStray = isStray, animals = animals)
    }
    if (demographicItemList.isEmpty()) return

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
        border = BorderStroke(1.dp, Color(0x3300E676))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x22B388FF)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isStray) Icons.Rounded.Place else Icons.Rounded.LocalOffer,
                        contentDescription = null,
                        tint = Color(0xFFB388FF),
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column {
                    Text(
                        text = if (isStray) "Tür Dağılımı" else "Irk & Grup Dağılımı",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure
                    )
                    Text(
                        text = "Kayıtlı hayvanlarınıza göre gerçek oranlar",
                        fontSize = 10.5.sp,
                        color = TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                demographicItemList.forEach { demographicItem ->
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = demographicItem.demographicTitle,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPure,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${demographicItem.countText} • ${demographicItem.percentageText}",
                                fontSize = 11.sp,
                                color = demographicItem.indicatorColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF04191C))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(demographicItem.percentageRatio)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(demographicItem.indicatorColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BiometricKpiSummaryCard(
    animals: List<AnimalRecord>
) {
    val avgQualityText = remember(animals) {
        if (animals.isEmpty()) "—"
        else {
            val avg = animals.map { it.qualityScore }.average() * 100.0
            "%${"%.1f".format(avg)}"
        }
    }
    val totalTemplates = remember(animals) { animals.sumOf { it.templateCount } }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
            border = BorderStroke(1.dp, Color(0x3300E676))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = avgQualityText,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MabisGreenPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Ort. Kalite",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPure
                )
                Text(
                    text = "Kayıt Skoru",
                    fontSize = 9.5.sp,
                    color = TextTertiary
                )
            }
        }

        Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
            border = BorderStroke(1.dp, Color(0x3300E5FF))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "$totalTemplates",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MabisCyanSecondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Şablon Kare",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPure
                )
                Text(
                    text = "Aktif Galeri",
                    fontSize = 9.5.sp,
                    color = TextTertiary
                )
            }
        }

        Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
            border = BorderStroke(1.dp, Color(0x33B388FF))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Varyant A",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFB388FF)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Algoritma",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPure
                )
                Text(
                    text = "LBP + ORB",
                    fontSize = 9.5.sp,
                    color = TextTertiary
                )
            }
        }
    }
}

/**
 * Kurumsal Raporlar Sekmesi İçin Gerçek Veriye Dayalı Biyometrik Analitik Bileşeni.
 * Sokak Hayvanları ve Büyükbaş Hayvanlar modlarını tam destekler (sahte/mock sayı üretmez).
 */
@Composable
fun CorporateAnalyticsSection(
    isStray: Boolean,
    animals: List<AnimalRecord> = emptyList(),
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Assessment,
                    contentDescription = null,
                    tint = MabisGreenPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (isStray) "Sokak Hayvanları Analitiği" else "Büyükbaş Sürü Analitiği",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x1800E676))
                    .border(0.8.dp, Color(0x4400E676), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (isStray) "Saha & Barınak" else "Damızlık & Çiftlik",
                    fontSize = 10.sp,
                    color = MabisGreenPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (animals.isEmpty()) {
            EmptyAnalyticsCard(isStray = isStray)
        } else {
            HealthDistributionCard(isStray = isStray, animals = animals)
            DemographicBreakdownCard(isStray = isStray, animals = animals)
        }

        BiometricKpiSummaryCard(animals = animals)
    }
}

private const val DONUT_STROKE_DP = 18
private const val BAR_CHART_HEIGHT_DP = 108

/**
 * Bireysel rapor grafikleri için saf sayısal özet veri modeli.
 */
data class IndividualSummaryBarItem(
    val label: String,
    val count: Int,
    val heightRatio: Float,
    val colorHex: Long
)

data class IndividualHealthSlice(
    val label: String,
    val count: Int,
    val percentage: Int,
    val sweepRatio: Float,
    val colorHex: Long
)

data class IndividualHorizontalBarItem(
    val label: String,
    val count: Int,
    val percentage: Int,
    val widthRatio: Float,
    val colorHex: Long
)

data class IndividualChartData(
    val summaryBars: List<IndividualSummaryBarItem>,
    val totalUniqueAnimals: Int,
    val healthSlices: List<IndividualHealthSlice>,
    val totalReports: Int,
    val repliedReports: Int,
    val pendingReports: Int,
    val replyRatePercent: Int,
    val reportStatusBars: List<IndividualHorizontalBarItem>,
    val nearbySpeciesBars: List<IndividualHorizontalBarItem>,
    val totalNearbyAnimals: Int
)

private fun NormalizeIndividualHealthBucket(rawStatus: String): String {
    val normalizedStatus = rawStatus.trim().lowercase(Locale.ROOT)
    return when {
        normalizedStatus in setOf("healthy", "saglikli", "sağlıklı") -> "healthy"
        normalizedStatus in setOf("sick", "treatment", "tedavide", "injured", "yarali", "yaralı", "hasta") -> "treatment"
        normalizedStatus in setOf("quarantine", "karantina") -> "quarantine"
        else -> "other"
    }
}

/**
 * Kullanıcının zaten kendi kayıtlı hayvanları listesinde bulunan ID'leri takip sayısından düşer.
 * Böylece kayıtlı hayvanı takibe almak raporlarda gereksiz "+1" sayısal artışına yol açmaz.
 */
fun FilterExternalFollowedAnimals(
    userAnimals: List<AnimalRecord>,
    followedAnimals: List<ApiFollowedAnimalItem>
): List<ApiFollowedAnimalItem> {
    val registeredKeys = userAnimals
        .map { animalRecord -> animalRecord.animalId.trim().lowercase(Locale.ROOT) }
        .filter { animalKey -> animalKey.isNotEmpty() }
        .toSet()
    return followedAnimals.filter { followedItem ->
        val followedKey = followedItem.animalId.trim().lowercase(Locale.ROOT)
        followedKey.isNotEmpty() && followedKey !in registeredKeys
    }
}

/**
 * Bireysel raporlar sekmesindeki 5 gerçek veri kaynağından grafik verilerini üretir.
 * Sahte veya varsayılan istatistik üretmez; boş veri listeleri sıfır/boş olarak yansır.
 */
fun ComputeIndividualChartData(
    userAnimals: List<AnimalRecord>,
    followedAnimals: List<ApiFollowedAnimalItem>,
    myMapPoints: List<ApiMyMapPointItem>,
    nearbyAnimals: List<ApiNearbyAnimalItem>,
    nearbyPublicPoints: List<ApiMapFocusPoint>
): IndividualChartData {
    val externalFollowedAnimals = FilterExternalFollowedAnimals(
        userAnimals = userAnimals,
        followedAnimals = followedAnimals
    )
    val rawSummaryItems = listOf(
        Triple("Kayıtlı", userAnimals.size, 0xFF00E5FFL),
        Triple("Takip", externalFollowedAnimals.size, 0xFF00E676L),
        Triple("Bildirim", myMapPoints.size, 0xFFFF9100L),
        Triple("Bölge\nHayv.", nearbyAnimals.size, 0xFF38BDF8L),
        Triple("Bölge\nBild.", nearbyPublicPoints.size, 0xFFB388FFL)
    )
    val maxSummaryCount = rawSummaryItems.maxOfOrNull { tripleItem -> tripleItem.second } ?: 0
    val summaryBars = rawSummaryItems.map { (label, count, colorHex) ->
        val ratio = if (maxSummaryCount == 0 || count == 0) {
            0f
        } else {
            (count.toFloat() / maxSummaryCount.toFloat()).coerceIn(0.12f, 1f)
        }
        IndividualSummaryBarItem(
            label = label,
            count = count,
            heightRatio = ratio,
            colorHex = colorHex
        )
    }

    val uniqueAnimalHealth = linkedMapOf<String, String>()
    userAnimals.forEachIndexed { animalIndex, animalRecord ->
        val animalKey = animalRecord.animalId.trim().lowercase(Locale.ROOT).ifBlank { "local_$animalIndex" }
        uniqueAnimalHealth[animalKey] = NormalizeIndividualHealthBucket(animalRecord.healthStatus)
    }
    followedAnimals.forEachIndexed { followIndex, followedItem ->
        val animalKey = followedItem.animalId.trim().lowercase(Locale.ROOT).ifBlank { "follow_$followIndex" }
        uniqueAnimalHealth.putIfAbsent(animalKey, NormalizeIndividualHealthBucket(followedItem.healthStatus))
    }

    val totalUniqueAnimals = uniqueAnimalHealth.size
    val healthyCount = uniqueAnimalHealth.values.count { bucket -> bucket == "healthy" }
    val treatmentCount = uniqueAnimalHealth.values.count { bucket -> bucket == "treatment" }
    val quarantineCount = uniqueAnimalHealth.values.count { bucket -> bucket == "quarantine" }
    val otherHealthCount = uniqueAnimalHealth.values.count { bucket -> bucket == "other" }

    val healthCandidates = buildList {
        add(Triple("Sağlıklı", healthyCount, 0xFF00E676L))
        add(Triple("Tedavide", treatmentCount, 0xFF00E5FFL))
        add(Triple("Karantina", quarantineCount, 0xFFEF4444L))
        if (otherHealthCount > 0) {
            add(Triple("Diğer", otherHealthCount, 0xFFB388FFL))
        }
    }
    val healthSlices = if (totalUniqueAnimals == 0) {
        emptyList()
    } else {
        healthCandidates.map { (label, count, colorHex) ->
            IndividualHealthSlice(
                label = label,
                count = count,
                percentage = ((count * 100.0) / totalUniqueAnimals).toInt(),
                sweepRatio = count.toFloat() / totalUniqueAnimals.toFloat(),
                colorHex = colorHex
            )
        }
    }

    val totalReports = myMapPoints.size
    val repliedReports = myMapPoints.count { pointEntry -> pointEntry.replies.isNotEmpty() }
    val pendingReports = (totalReports - repliedReports).coerceAtLeast(0)
    val replyRatePercent = if (totalReports == 0) 0 else ((repliedReports * 100.0) / totalReports).toInt()
    val pendingRatePercent = if (totalReports == 0) 0 else ((pendingReports * 100.0) / totalReports).toInt()
    val reportStatusBars = if (totalReports == 0) {
        emptyList()
    } else {
        listOf(
            IndividualHorizontalBarItem(
                label = "Yanıtlanan",
                count = repliedReports,
                percentage = replyRatePercent,
                widthRatio = (repliedReports.toFloat() / totalReports.toFloat()).coerceIn(0f, 1f),
                colorHex = 0xFF00E676L
            ),
            IndividualHorizontalBarItem(
                label = "Yanıt Bekleyen",
                count = pendingReports,
                percentage = pendingRatePercent,
                widthRatio = (pendingReports.toFloat() / totalReports.toFloat()).coerceIn(0f, 1f),
                colorHex = 0xFFFF9100L
            )
        )
    }

    val totalNearbyAnimals = nearbyAnimals.size
    val dogCount = nearbyAnimals.count { item -> item.species.trim().lowercase(Locale.ROOT) == "dog" }
    val catCount = nearbyAnimals.count { item -> item.species.trim().lowercase(Locale.ROOT) == "cat" }
    val cattleCount = nearbyAnimals.count { item -> item.species.trim().lowercase(Locale.ROOT) == "cattle" }
    val otherSpeciesCount = (totalNearbyAnimals - dogCount - catCount - cattleCount).coerceAtLeast(0)
    val rawSpeciesList = buildList {
        add(Triple("Köpek", dogCount, 0xFF00E676L))
        add(Triple("Kedi", catCount, 0xFF00E5FFL))
        add(Triple("Sığır", cattleCount, 0xFF38BDF8L))
        if (otherSpeciesCount > 0) {
            add(Triple("Diğer", otherSpeciesCount, 0xFFB388FFL))
        }
    }
    val nearbySpeciesBars = if (totalNearbyAnimals == 0) {
        emptyList()
    } else {
        rawSpeciesList.map { (label, count, colorHex) ->
            IndividualHorizontalBarItem(
                label = label,
                count = count,
                percentage = ((count * 100.0) / totalNearbyAnimals).toInt(),
                widthRatio = (count.toFloat() / totalNearbyAnimals.toFloat()).coerceIn(0f, 1f),
                colorHex = colorHex
            )
        }
    }

    return IndividualChartData(
        summaryBars = summaryBars,
        totalUniqueAnimals = totalUniqueAnimals,
        healthSlices = healthSlices,
        totalReports = totalReports,
        repliedReports = repliedReports,
        pendingReports = pendingReports,
        replyRatePercent = replyRatePercent,
        reportStatusBars = reportStatusBars,
        nearbySpeciesBars = nearbySpeciesBars,
        totalNearbyAnimals = totalNearbyAnimals
    )
}

/**
 * Bireysel Raporlar Sekmesi İçin Gerçek Veriye Dayalı Grafikler (Dikey Sütun, Halka, Yatay Çubuk).
 * Kurumsal analitik bileşeninden bağımsızdır.
 */
@Composable
fun IndividualAnalyticsSection(
    isStray: Boolean,
    userAnimals: List<AnimalRecord>,
    followedAnimals: List<ApiFollowedAnimalItem>,
    myMapPoints: List<ApiMyMapPointItem>,
    nearbyAnimals: List<ApiNearbyAnimalItem>,
    nearbyPublicPoints: List<ApiMapFocusPoint>,
    modifier: Modifier = Modifier
) {
    val chartData = remember(userAnimals, followedAnimals, myMapPoints, nearbyAnimals, nearbyPublicPoints) {
        ComputeIndividualChartData(
            userAnimals = userAnimals,
            followedAnimals = followedAnimals,
            myMapPoints = myMapPoints,
            nearbyAnimals = nearbyAnimals,
            nearbyPublicPoints = nearbyPublicPoints
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.BarChart,
                    contentDescription = null,
                    tint = MabisCyanSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Veri Grafikleri",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x1800E5FF))
                    .border(0.8.dp, Color(0x4400E5FF), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (isStray) "Gerçek Saha Verisi" else "Gerçek Kayıt Verisi",
                    fontSize = 10.sp,
                    color = MabisCyanSecondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        IndividualSummaryBarChartCard(summaryBars = chartData.summaryBars)

        IndividualHealthDonutCard(
            totalUniqueAnimals = chartData.totalUniqueAnimals,
            healthSlices = chartData.healthSlices
        )

        IndividualReportAndSpeciesCard(chartData = chartData)
    }
}

@Composable
private fun IndividualSummaryBarChartCard(summaryBars: List<IndividualSummaryBarItem>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
        border = BorderStroke(1.dp, Color(0x3300E5FF))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Özet Karşılaştırma Grafiği",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = TextPure
            )
            Text(
                text = "Kayıt, takip, bildirim ve 5 km çevre verileriniz",
                fontSize = 10.5.sp,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((BAR_CHART_HEIGHT_DP + 46).dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                summaryBars.forEach { barItem ->
                    val barColor = Color(barItem.colorHex)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(
                            text = "${barItem.count}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = barColor
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.68f)
                                .height(BAR_CHART_HEIGHT_DP.dp)
                                .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                                .background(Color(0xFF04191C)),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            if (barItem.heightRatio > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(barItem.heightRatio)
                                        .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                                        .background(barColor)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .background(barColor.copy(alpha = 0.25f))
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = barItem.label,
                            fontSize = 9.5.sp,
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                            lineHeight = 11.sp,
                            maxLines = 2
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IndividualHealthDonutCard(
    totalUniqueAnimals: Int,
    healthSlices: List<IndividualHealthSlice>
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
        border = BorderStroke(1.dp, Color(0x3300E676))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color(0x2200E676)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HealthAndSafety,
                        contentDescription = null,
                        tint = MabisGreenPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = "Sağlık Durumu Dağılımı",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure
                    )
                    Text(
                        text = "Kayıtlı ve takip edilen benzersiz hayvanlar",
                        fontSize = 10.5.sp,
                        color = TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (totalUniqueAnimals == 0) {
                Text(
                    text = "Henüz kayıtlı veya takip edilen hayvan bulunmadığından sağlık dağılımı hesaplanamadı.",
                    fontSize = 11.5.sp,
                    color = TextSecondary,
                    lineHeight = 16.sp
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Box(
                        modifier = Modifier.size(116.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokePx = DONUT_STROKE_DP.dp.toPx()
                            val inset = strokePx / 2f
                            val arcSize = Size(size.width - strokePx, size.height - strokePx)
                            val arcOffset = Offset(inset, inset)

                            drawArc(
                                color = Color(0xFF04191C),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = arcOffset,
                                size = arcSize,
                                style = Stroke(width = strokePx)
                            )

                            var startAngle = -90f
                            val visibleSlices = healthSlices.filter { slice -> slice.count > 0 }
                            val gapAngle = if (visibleSlices.size > 1) 3f else 0f
                            visibleSlices.forEach { slice ->
                                val sweepAngle = (slice.sweepRatio * 360f - gapAngle).coerceAtLeast(1f)
                                drawArc(
                                    color = Color(slice.colorHex),
                                    startAngle = startAngle,
                                    sweepAngle = sweepAngle,
                                    useCenter = false,
                                    topLeft = arcOffset,
                                    size = arcSize,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                                )
                                startAngle += slice.sweepRatio * 360f
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$totalUniqueAnimals",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TextPure
                            )
                            Text(
                                text = "Hayvan",
                                fontSize = 10.sp,
                                color = TextSecondary
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        healthSlices.forEach { slice ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(Color(slice.colorHex))
                                    )
                                    Text(
                                        text = slice.label,
                                        fontSize = 11.5.sp,
                                        color = TextPure,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Text(
                                    text = "${slice.count} (%${slice.percentage})",
                                    fontSize = 11.sp,
                                    color = Color(slice.colorHex),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IndividualReportAndSpeciesCard(chartData: IndividualChartData) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2024)),
        border = BorderStroke(1.dp, Color(0x33B388FF))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Bildirim Yanıt Oranı",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure
                    )
                    Text(
                        text = if (chartData.totalReports == 0) "—" else "%${chartData.replyRatePercent} Yanıt",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MabisGreenPrimary
                    )
                }

                if (chartData.reportStatusBars.isEmpty()) {
                    Text(
                        text = "Henüz yaptığınız bir harita bildirimi yok.",
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                } else {
                    chartData.reportStatusBars.forEach { barItem ->
                        IndividualHorizontalBarRow(barItem = barItem)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(0x22FFFFFF))
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "5 km Çevredeki Tür Dağılımı",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure
                    )
                    Text(
                        text = "${chartData.totalNearbyAnimals} Kayıt",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF38BDF8)
                    )
                }

                if (chartData.nearbySpeciesBars.isEmpty()) {
                    Text(
                        text = "5 km çevrenizde henüz kayıtlı hayvan verisi bulunmuyor.",
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                } else {
                    chartData.nearbySpeciesBars.forEach { barItem ->
                        IndividualHorizontalBarRow(barItem = barItem)
                    }
                }
            }
        }
    }
}

@Composable
private fun IndividualHorizontalBarRow(barItem: IndividualHorizontalBarItem) {
    val barColor = Color(barItem.colorHex)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = barItem.label,
                fontSize = 11.5.sp,
                color = TextPure,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "${barItem.count} (%${barItem.percentage})",
                fontSize = 11.sp,
                color = barColor,
                fontWeight = FontWeight.Bold
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF04191C))
        ) {
            if (barItem.widthRatio > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(barItem.widthRatio.coerceAtLeast(0.03f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(barColor)
                )
            }
        }
    }
}
