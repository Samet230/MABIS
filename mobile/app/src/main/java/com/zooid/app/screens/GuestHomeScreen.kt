package com.zooid.app.screens

import com.zooid.app.data.image.RememberScaledImageBitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.ui.graphics.graphicsLayer
import com.zooid.app.ui.components.mabisTactilePress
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.zooid.app.R
import com.zooid.app.data.model.AnimalRecord
import com.zooid.app.data.repository.GuestSessionRepository
import com.zooid.app.ui.theme.BorderHighlight
import com.zooid.app.ui.theme.BorderSubtle
import com.zooid.app.ui.theme.MabisAmberWarning
import com.zooid.app.ui.theme.MabisCyanSecondary
import com.zooid.app.ui.theme.MabisDarkBackground
import com.zooid.app.ui.theme.MabisElevatedSurface
import com.zooid.app.ui.theme.MabisGreenPrimary
import com.zooid.app.ui.theme.MabisLimeAccent
import com.zooid.app.ui.theme.MabisRedError
import com.zooid.app.ui.theme.TextDisabled
import com.zooid.app.ui.theme.TextPrimary
import com.zooid.app.ui.theme.TextPure
import com.zooid.app.ui.theme.TextSecondary
import com.zooid.app.ui.theme.TextTertiary
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Yarı-şeffaf Modern Glassmorphism Kart Renkleri (Arka plan görselini örtmez veya soldurmaz)
private val GUEST_GLASS_CARD_BG = Color(0xD90A1A1F) // ~85% saydam koyu zümrüt cam
private val GUEST_GLASS_CARD_SUBTLE = Color(0xB8091418) // ~72% saydam ikincil cam
private val GUEST_GLASS_BORDER_EMERALD = Color(0x4000E676) // Işıltılı zümrüt kenarlık
private val GUEST_GLASS_BORDER_CYAN = Color(0x3806B6D4) // Işıltılı camgöbeği kenarlık
private val GUEST_STATUS_BAR_SCRIM_HEIGHT = 44.dp

/**
 * Misafir Kullanıcıya Özel Arayüz (GuestHomeScreen).
 *
 * Yalnızca biyometrik tarama ve oturum sürecinde geçerli olan kısa kayıt sistemini barındırır.
 * Kurumsal/Bireysel veri tabanı, harita ve diğer yönetimsel fonksiyonlara erişim kapalıdır.
 * Arka plan görseli soldurulmadan, net ve canlı olarak sergilenir.
 */
@Composable
fun GuestHomeScreen(
    onNavigateToScan: (mode: String, targetId: String?, species: String) -> Unit,
    onExitGuestMode: () -> Unit
) {
    val sessionAnimals by GuestSessionRepository.sessionAnimalsFlow.collectAsState()
    var selectedSpecies by remember { mutableStateOf(AnimalRecord.SPECIES_CATTLE) }
    var searchQuery by remember { mutableStateOf("") }
    var showQuickRegisterDialog by remember { mutableStateOf(false) }
    var selectedSessionAnimalForDetail by remember { mutableStateOf<AnimalRecord?>(null) }

    val filteredSessionAnimals = remember(sessionAnimals, searchQuery) {
        if (searchQuery.isBlank()) {
            sessionAnimals
        } else {
            val queryClean = searchQuery.trim().lowercase(Locale.ROOT)
            sessionAnimals.filter { animal ->
                animal.name.lowercase(Locale.ROOT).contains(queryClean) ||
                        animal.animalId.lowercase(Locale.ROOT).contains(queryClean) ||
                        animal.notes.lowercase(Locale.ROOT).contains(queryClean)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MabisDarkBackground)
    ) {
        // 1. Arka Plan Görseli: Orijinal mabis_dashboard_bg solgunlaştırılmadan, canlı ve net şekilde gösterilir
        Image(
            painter = painterResource(id = R.drawable.mabis_dashboard_bg),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter
        )

        // 2. Yalnızca Durum Çubuğu için Hafif Üst Gradyan (Görseli karartmaz, simgeleri okunur kılar)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(GUEST_STATUS_BAR_SCRIM_HEIGHT)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x66000000),
                            Color.Transparent
                        )
                    )
                )
        )

        // 3. Ana İçerik Kaydırma Listesi
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(38.dp))
                GuestTopHeader(onExitGuestMode = onExitGuestMode)
            }

            item {
                GuestSessionInfoBanner()
            }

            item {
                GuestSpeciesSelector(
                    selectedSpecies = selectedSpecies,
                    onSpeciesSelected = { selectedSpecies = it }
                )
            }

            item {
                GuestScanHeroCard(
                    species = selectedSpecies,
                    onStartScan = {
                        onNavigateToScan("identify", null, selectedSpecies)
                    }
                )
            }

            item {
                GuestQuickRegistryHeader(
                    recordCount = sessionAnimals.size,
                    onAddNewRecordClick = { showQuickRegisterDialog = true }
                )
            }

            if (sessionAnimals.isNotEmpty()) {
                item {
                    GuestSearchBar(
                        searchQuery = searchQuery,
                        onSearchQueryChanged = { searchQuery = it }
                    )
                }
            }

            if (filteredSessionAnimals.isEmpty()) {
                item {
                    GuestEmptyRegistryCard(
                        isFiltered = sessionAnimals.isNotEmpty() && searchQuery.isNotBlank(),
                        onAddNewClick = { showQuickRegisterDialog = true },
                        onClearSearch = { searchQuery = "" }
                    )
                }
            } else {
                items(filteredSessionAnimals, key = { it.animalId }) { animal ->
                    GuestSessionAnimalCard(
                        animal = animal,
                        onVerifyClick = {
                            onNavigateToScan("verify", animal.animalId, animal.species)
                        },
                        onDeleteClick = {
                            GuestSessionRepository.RemoveSessionAnimal(animal.animalId)
                        },
                        onCardClick = {
                            selectedSessionAnimalForDetail = animal
                        }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }

    if (showQuickRegisterDialog) {
        GuestQuickRegisterDialog(
            defaultSpecies = selectedSpecies,
            onDismiss = { showQuickRegisterDialog = false },
            onSaveManual = { record ->
                GuestSessionRepository.RegisterSessionAnimal(record)
                showQuickRegisterDialog = false
            },
            onSaveWithCamera = { targetId, species ->
                showQuickRegisterDialog = false
                onNavigateToScan("register", targetId, species)
            }
        )
    }

    if (selectedSessionAnimalForDetail != null) {
        GuestSessionAnimalDetailDialog(
            animal = selectedSessionAnimalForDetail!!,
            onDismiss = { selectedSessionAnimalForDetail = null },
            onVerify = {
                val target = selectedSessionAnimalForDetail!!
                selectedSessionAnimalForDetail = null
                onNavigateToScan("verify", target.animalId, target.species)
            },
            onDelete = {
                val target = selectedSessionAnimalForDetail!!
                GuestSessionRepository.RemoveSessionAnimal(target.animalId)
                selectedSessionAnimalForDetail = null
            }
        )
    }
}

/**
 * Gelişmiş Üst Başlık ve Misafir Çıkış Alanı.
 */
@Composable
private fun GuestTopHeader(onExitGuestMode: () -> Unit) {
    val pulseTransition = rememberInfiniteTransition(label = "guestBadgePulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "guestDotAlpha"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(GUEST_GLASS_CARD_BG)
            .border(BorderStroke(1.dp, GUEST_GLASS_BORDER_CYAN), RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "MABIS",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Black,
                    color = TextPure,
                    letterSpacing = 1.2.sp
                )
                Spacer(modifier = Modifier.width(8.dp))
                // Yanıp Sönen / Parlayan Misafir Rozeti
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MabisAmberWarning.copy(alpha = 0.22f))
                        .border(1.dp, MabisAmberWarning.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .graphicsLayer { alpha = dotAlpha }
                                .clip(CircleShape)
                                .background(MabisAmberWarning)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "MİSAFİR MODU",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MabisAmberWarning,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Canlı Biyometrik Tarama & Oturum Kaydı",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondary
            )
        }

        // Çıkış Butonu
        Row(
            modifier = Modifier
                .mabisTactilePress(pressedScale = 0.94f, onClick = onExitGuestMode)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0x33EF4444))
                .border(1.dp, Color(0x66EF4444), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_ui_logout),
                contentDescription = "Çıkış Yap",
                tint = MabisRedError,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Çıkış",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = TextPure
            )
        }
    }
}

/**
 * Oturum Süresi ve Bellek Kapsamı Bilgilendirme Kartı.
 */
@Composable
private fun GuestSessionInfoBanner() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = GUEST_GLASS_CARD_BG),
        border = BorderStroke(1.dp, GUEST_GLASS_BORDER_CYAN)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MabisCyanSecondary.copy(alpha = 0.18f))
                    .border(1.dp, MabisCyanSecondary.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MabisCyanSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Geçici Oturum Kapsamı",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Taramalar ve oluşturulan kayıtlar yalnızca bu oturum boyunca bellekte tutulur. Uygulamadan çıkıldığında tüm veriler otomatik silinir.",
                    fontSize = 11.sp,
                    color = TextSecondary,
                    lineHeight = 15.sp
                )
            }
        }
    }
}

/**
 * Tür Seçimi (Büyükbaş vs. Sokak Hayvanı).
 */
@Composable
private fun GuestSpeciesSelector(
    selectedSpecies: String,
    onSpeciesSelected: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(GUEST_GLASS_CARD_BG)
            .border(BorderStroke(1.dp, BorderSubtle), RoundedCornerShape(14.dp))
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val isCattle = selectedSpecies == AnimalRecord.SPECIES_CATTLE
        val isStray = selectedSpecies == AnimalRecord.SPECIES_DOG || selectedSpecies == AnimalRecord.SPECIES_CAT

        val cattleTabBg by animateColorAsState(
            targetValue = if (isCattle) MabisGreenPrimary.copy(alpha = 0.22f) else Color.Transparent,
            animationSpec = tween(durationMillis = 200),
            label = "cattleTabBg"
        )
        val cattleTabBorder by animateColorAsState(
            targetValue = if (isCattle) MabisGreenPrimary else Color.Transparent,
            animationSpec = tween(durationMillis = 200),
            label = "cattleTabBorder"
        )
        val strayTabBg by animateColorAsState(
            targetValue = if (isStray) MabisCyanSecondary.copy(alpha = 0.22f) else Color.Transparent,
            animationSpec = tween(durationMillis = 200),
            label = "strayTabBg"
        )
        val strayTabBorder by animateColorAsState(
            targetValue = if (isStray) MabisCyanSecondary else Color.Transparent,
            animationSpec = tween(durationMillis = 200),
            label = "strayTabBorder"
        )

        // Büyükbaş Tab
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(cattleTabBg)
                .border(
                    width = 1.dp,
                    color = cattleTabBorder,
                    shape = RoundedCornerShape(10.dp)
                )
                .clickable { onSpeciesSelected(AnimalRecord.SPECIES_CATTLE) }
                .padding(vertical = 11.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_ui_cattle),
                    contentDescription = null,
                    tint = if (isCattle) MabisGreenPrimary else TextTertiary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Büyükbaş (Sığır)",
                    fontSize = 13.sp,
                    fontWeight = if (isCattle) FontWeight.Bold else FontWeight.Medium,
                    color = if (isCattle) TextPure else TextSecondary
                )
            }
        }

        // Sokak Hayvanı Tab
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(strayTabBg)
                .border(
                    width = 1.dp,
                    color = strayTabBorder,
                    shape = RoundedCornerShape(10.dp)
                )
                .clickable { onSpeciesSelected(AnimalRecord.SPECIES_DOG) }
                .padding(vertical = 11.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_mabis_paw),
                    contentDescription = null,
                    tint = if (isStray) MabisCyanSecondary else TextTertiary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Sokak Hayvanı",
                    fontSize = 13.sp,
                    fontWeight = if (isStray) FontWeight.Bold else FontWeight.Medium,
                    color = if (isStray) TextPure else TextSecondary
                )
            }
        }
    }
}

/**
 * Ana Biyometrik Tarama Kartı (Hero Card).
 */
@Composable
private fun GuestScanHeroCard(
    species: String,
    onStartScan: () -> Unit
) {
    val isCattle = species == AnimalRecord.SPECIES_CATTLE
    val title = if (isCattle) "Büyükbaş Burun İzi Tara" else "Sokak Hayvanı Tara"
    val subtitle = if (isCattle) {
        "Kamerayı sığırın burnuna odaklayarak anlık deseni tarayın; yapay zeka biyometrik deseni çıkarıp oturum kayıtlarıyla eşleştirir."
    } else {
        "Kamerayı köpeğin veya kedinin burun ve yüz bölgesine odaklayarak biyometrik eşleştirme yapın."
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .mabisTactilePress(pressedScale = 0.975f, onClick = onStartScan),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = GUEST_GLASS_CARD_BG),
        border = BorderStroke(1.5.dp, GUEST_GLASS_BORDER_EMERALD)
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Fütüristik Retikül İkonu
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MabisGreenPrimary.copy(alpha = 0.16f))
                    .border(2.dp, MabisGreenPrimary.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_ui_camera),
                    contentDescription = "Tara",
                    tint = MabisGreenPrimary,
                    modifier = Modifier.size(36.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Model Durum Rozeti
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(MabisGreenPrimary.copy(alpha = 0.15f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (isCattle) "CANLI BİYOMETRİK MODEL: SIĞIR BURUN İZİ" else "CANLI MODEL: KÖPEK / KEDİ",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MabisGreenPrimary,
                    letterSpacing = 0.5.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = title,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = TextPure,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 10.dp)
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Güvenlik & Doğruluk Özellik Rozetleri
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                GuestFeatureBadge(text = "Açık-Küme Ret")
                GuestFeatureBadge(text = "Papilla Analizi")
                GuestFeatureBadge(text = "Doku Doğrulama")
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Deklanşör Butonu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(MabisGreenPrimary, MabisLimeAccent)
                        )
                    )
                    .padding(vertical = 13.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_ui_camera),
                    contentDescription = null,
                    tint = MabisDarkBackground,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Biyometrik Taramayı Başlat",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MabisDarkBackground
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = MabisDarkBackground,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Hero kartı altındaki özellik rozetleri.
 */
@Composable
private fun GuestFeatureBadge(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(GUEST_GLASS_CARD_SUBTLE)
            .border(1.dp, BorderSubtle, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = MabisCyanSecondary
        )
    }
}

/**
 * Kısa Oturum Kayıt Sistemi Başlığı.
 */
@Composable
private fun GuestQuickRegistryHeader(
    recordCount: Int,
    onAddNewRecordClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Oturum Kayıtları",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MabisCyanSecondary.copy(alpha = 0.22f))
                        .border(1.dp, MabisCyanSecondary.copy(alpha = 0.5f), CircleShape)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "$recordCount",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MabisCyanSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Yalnızca bu oturumda bellekte tutulur",
                fontSize = 11.sp,
                color = TextTertiary
            )
        }

        // Hızlı Kayıt Ekle Butonu
        Row(
            modifier = Modifier
                .mabisTactilePress(pressedScale = 0.94f, onClick = onAddNewRecordClick)
                .clip(RoundedCornerShape(10.dp))
                .background(GUEST_GLASS_CARD_BG)
                .border(1.dp, GUEST_GLASS_BORDER_CYAN, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Ekle",
                tint = MabisCyanSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "Geçici Kayıt",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MabisCyanSecondary
            )
        }
    }
}

/**
 * Oturum Kayıtları İçin Arama Çubuğu.
 */
@Composable
private fun GuestSearchBar(
    searchQuery: String,
    onSearchQueryChanged: (String) -> Unit
) {
    OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchQueryChanged,
        placeholder = {
            Text(
                text = "Oturum kayıtlarında ara (İsim, ID)...",
                fontSize = 12.sp,
                color = TextTertiary
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Ara",
                tint = MabisCyanSecondary,
                modifier = Modifier.size(18.dp)
            )
        },
        trailingIcon = {
            if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchQueryChanged("") }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Temizle",
                        tint = TextTertiary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = GUEST_GLASS_CARD_BG,
            unfocusedContainerColor = GUEST_GLASS_CARD_BG,
            focusedTextColor = TextPure,
            unfocusedTextColor = TextPrimary,
            focusedBorderColor = MabisCyanSecondary,
            unfocusedBorderColor = BorderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
    )
}

/**
 * Boş Kayıt Durumu Kartı.
 */
@Composable
private fun GuestEmptyRegistryCard(
    isFiltered: Boolean,
    onAddNewClick: () -> Unit,
    onClearSearch: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = GUEST_GLASS_CARD_BG),
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(MabisElevatedSurface.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_ui_cattle),
                    contentDescription = null,
                    tint = TextTertiary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (isFiltered) "Aramayla Eşleşen Kayıt Bulunamadı" else "Henüz Oturum Kaydı Yok",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isFiltered) {
                    "Arama kriterini değiştirin veya temizleyerek tüm oturum kayıtlarını görüntüleyin."
                } else {
                    "Taradığınız veya manuel eklediğiniz geçici kayıtlar burada listelenir. Oturumu kapattığınızda otomatik silinir."
                },
                fontSize = 12.sp,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 14.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))

            if (isFiltered) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(GUEST_GLASS_CARD_SUBTLE)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                        .clickable { onClearSearch() }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Aramayı Temizle",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextSecondary
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MabisCyanSecondary.copy(alpha = 0.18f))
                        .border(1.dp, GUEST_GLASS_BORDER_CYAN, RoundedCornerShape(10.dp))
                        .clickable { onAddNewClick() }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = MabisCyanSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Yeni Geçici Kayıt Ekle",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MabisCyanSecondary
                    )
                }
            }
        }
    }
}

/**
 * Oturum Hayvan Kayıt Kartı.
 */
@Composable
private fun GuestSessionAnimalCard(
    animal: AnimalRecord,
    onVerifyClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onCardClick: () -> Unit
) {
    val isCattle = animal.species == AnimalRecord.SPECIES_CATTLE
    val speciesLabel = when (animal.species) {
        AnimalRecord.SPECIES_CATTLE -> "Büyükbaş"
        AnimalRecord.SPECIES_DOG -> "Köpek"
        AnimalRecord.SPECIES_CAT -> "Kedi"
        else -> "Hayvan"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCardClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = GUEST_GLASS_CARD_BG),
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Görsel Önizleme veya Tür İkonu
            val imageFile = animal.localImagePath?.let { File(it) }
            val thumbnailBitmap = RememberScaledImageBitmap(
                filePath = imageFile?.takeIf { it.exists() }?.absolutePath,
                maxDimensionPx = 256,
            )

            if (thumbnailBitmap != null) {
                Image(
                    bitmap = thumbnailBitmap,
                    contentDescription = animal.name,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, MabisCyanSecondary.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MabisElevatedSurface.copy(alpha = 0.7f))
                        .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(
                            id = if (isCattle) R.drawable.ic_ui_cattle else R.drawable.ic_mabis_paw
                        ),
                        contentDescription = null,
                        tint = if (isCattle) MabisGreenPrimary else MabisCyanSecondary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = animal.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(MabisElevatedSurface)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = speciesLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "ID: ${animal.animalId}",
                    fontSize = 11.sp,
                    color = TextTertiary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Kayıt: ${animal.registrationDate}",
                    fontSize = 10.sp,
                    color = TextDisabled
                )
            }

            // Aksiyonlar: Doğrula (Verify 1:1) & Sil
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Hızlı Doğrula Butonu
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MabisGreenPrimary.copy(alpha = 0.16f))
                        .border(1.dp, MabisGreenPrimary.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .clickable { onVerifyClick() }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_ui_camera),
                            contentDescription = "Doğrula",
                            tint = MabisGreenPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Doğrula",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MabisGreenPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Sil",
                        tint = MabisRedError.copy(alpha = 0.75f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Hızlı Geçici Kayıt Ekleme İletişim Kutusu (Dialog).
 */
@Composable
private fun GuestQuickRegisterDialog(
    defaultSpecies: String,
    onDismiss: () -> Unit,
    onSaveManual: (AnimalRecord) -> Unit,
    onSaveWithCamera: (targetId: String, species: String) -> Unit
) {
    var animalName by remember { mutableStateOf("") }
    var selectedSpecies by remember { mutableStateOf(defaultSpecies) }
    var temporaryNote by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = GUEST_GLASS_CARD_BG),
            border = BorderStroke(1.dp, GUEST_GLASS_BORDER_CYAN)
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
                    Text(
                        text = "Geçici Kayıt Ekle",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Kapat", tint = TextTertiary)
                    }
                }

                Text(
                    text = "Bu kayıt yalnızca geçerli oturum boyunca bellekte saklanacaktır.",
                    fontSize = 11.sp,
                    color = TextSecondary
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Tür Seçimi
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val speciesOptions = listOf(
                        AnimalRecord.SPECIES_CATTLE to "Büyükbaş",
                        AnimalRecord.SPECIES_DOG to "Köpek",
                        AnimalRecord.SPECIES_CAT to "Kedi"
                    )
                    speciesOptions.forEach { (specKey, label) ->
                        val isSelected = selectedSpecies == specKey
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) MabisCyanSecondary.copy(alpha = 0.22f) else MabisElevatedSurface)
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) MabisCyanSecondary else BorderSubtle,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { selectedSpecies = specKey }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) TextPure else TextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Hayvan Adı / Geçici Küpe
                OutlinedTextField(
                    value = animalName,
                    onValueChange = {
                        animalName = it
                        validationError = null
                    },
                    label = { Text("Hayvan Adı veya Geçici Küpe No", fontSize = 12.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPure,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = MabisCyanSecondary,
                        unfocusedBorderColor = BorderSubtle,
                        focusedLabelColor = MabisCyanSecondary,
                        unfocusedLabelColor = TextTertiary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Not
                OutlinedTextField(
                    value = temporaryNote,
                    onValueChange = { temporaryNote = it },
                    label = { Text("Not / Tanım (İsteğe bağlı)", fontSize = 12.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPure,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = MabisCyanSecondary,
                        unfocusedBorderColor = BorderSubtle,
                        focusedLabelColor = MabisCyanSecondary,
                        unfocusedLabelColor = TextTertiary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (validationError != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = validationError!!,
                        color = MabisRedError,
                        fontSize = 11.sp
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 2 Seçenek: Kamera ile Tara ve Kaydet / Hızlı Oturuma Ekle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(MabisGreenPrimary, MabisLimeAccent)
                            )
                        )
                        .clickable {
                            val trimmedName = animalName.trim()
                            if (trimmedName.isBlank()) {
                                validationError = "Lütfen bir isim veya geçici numara girin."
                                return@clickable
                            }
                            val generatedId = "GUEST_${System.currentTimeMillis() % 100000}"
                            onSaveWithCamera(generatedId, selectedSpecies)
                        }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_ui_camera),
                        contentDescription = null,
                        tint = MabisDarkBackground,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Kamera ile Çek ve Kaydet",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MabisDarkBackground
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(GUEST_GLASS_CARD_SUBTLE)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                        .clickable {
                            val trimmedName = animalName.trim()
                            if (trimmedName.isBlank()) {
                                validationError = "Lütfen bir isim veya geçici numara girin."
                                return@clickable
                            }
                            val generatedId = "GUEST_${System.currentTimeMillis() % 100000}"
                            val currentTime = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date())
                            val record = AnimalRecord(
                                animalId = generatedId,
                                name = trimmedName,
                                species = selectedSpecies,
                                breed = "Misafir Kaydı",
                                healthStatus = AnimalRecord.HEALTHY,
                                qualityScore = 0.95,
                                registrationDate = currentTime,
                                barnName = "Misafir Oturumu (Geçici)",
                                templateCount = 1,
                                notes = temporaryNote.ifBlank { "Oturum sürecinde kaydedildi." }
                            )
                            onSaveManual(record)
                        }
                        .padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Hızlı Kaydet (Fotoğrafsız)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

/**
 * Oturum Hayvan Detay İletişim Kutusu (Dialog).
 */
@Composable
private fun GuestSessionAnimalDetailDialog(
    animal: AnimalRecord,
    onDismiss: () -> Unit,
    onVerify: () -> Unit,
    onDelete: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = GUEST_GLASS_CARD_BG),
            border = BorderStroke(1.dp, BorderSubtle)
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
                    Text(
                        text = "Geçici Kayıt Detayı",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPure
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Kapat", tint = TextTertiary)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Fotoğraf Önizlemesi
                val imageFile = animal.localImagePath?.let { File(it) }
                val detailBitmap = RememberScaledImageBitmap(
                    filePath = imageFile?.takeIf { it.exists() }?.absolutePath,
                    maxDimensionPx = 720,
                )

                if (detailBitmap != null) {
                    Image(
                        bitmap = detailBitmap,
                        contentDescription = animal.name,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, GUEST_GLASS_BORDER_CYAN, RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                Text(
                    text = animal.name,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPure
                )
                Text(
                    text = "ID: ${animal.animalId} • Tür: ${animal.species.uppercase(Locale.ROOT)}",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Kayıt Zamanı: ${animal.registrationDate}",
                    fontSize = 11.sp,
                    color = TextTertiary
                )
                if (animal.notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = animal.notes,
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = BorderSubtle, thickness = 1.dp)
                Spacer(modifier = Modifier.height(16.dp))

                // Bu Hayvanı Doğrula Butonu
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(MabisGreenPrimary, MabisLimeAccent)
                            )
                        )
                        .clickable { onVerify() }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_ui_camera),
                        contentDescription = null,
                        tint = MabisDarkBackground,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Bu Hayvanı Doğrula (Verify 1:1)",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MabisDarkBackground
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Oturumdan Sil Butonu
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MabisRedError.copy(alpha = 0.16f))
                        .border(1.dp, MabisRedError.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .clickable { onDelete() }
                        .padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = null,
                        tint = MabisRedError,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Oturumdan Sil",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MabisRedError
                    )
                }
            }
        }
    }
}
