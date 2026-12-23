package com.zooid.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zooid.app.ui.theme.BorderFocus
import com.zooid.app.ui.theme.BorderSubtle
import com.zooid.app.ui.theme.BrandEmerald
import com.zooid.app.ui.theme.StatusHealthy
import com.zooid.app.ui.theme.StatusLost
import com.zooid.app.ui.theme.StatusSick
import com.zooid.app.ui.theme.SurfaceCard
import com.zooid.app.ui.theme.TextPrimary
import com.zooid.app.ui.theme.TextPure
import com.zooid.app.ui.theme.TextSecondary
import com.zooid.app.ui.theme.TextTertiary

/**
 * Premium Canlı Arama ve Hızlı Filtreleme Bileşeni (FR-07, FR-15).
 */
@Composable
fun PremiumSearchBar(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedFilter: String?,
    onFilterSelect: (String?) -> Unit,
    placeholderText: String = "Küpe No, isim veya ırk ara...",
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Column(modifier = modifier.fillMaxWidth()) {
        // Arama Giriş Alanı
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = {
                Text(
                    text = placeholderText,
                    fontSize = 13.sp,
                    color = TextTertiary
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Ara",
                    tint = if (searchQuery.isNotEmpty()) BrandEmerald else TextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            },
            trailingIcon = {
                AnimatedVisibility(
                    visible = searchQuery.isNotEmpty(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Temizle",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SurfaceCard,
                unfocusedContainerColor = SurfaceCard,
                focusedBorderColor = BorderFocus,
                unfocusedBorderColor = BorderSubtle,
                focusedTextColor = TextPure,
                unfocusedTextColor = TextPrimary,
                cursorColor = BrandEmerald
            ),
            shape = RoundedCornerShape(14.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Hızlı Durum Filtre Çipleri
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterPill(
                label = "Tümü",
                dotColor = null,
                isSelected = selectedFilter == null || selectedFilter == "all",
                onClick = { onFilterSelect(null) }
            )
            FilterPill(
                label = "Sağlıklı",
                dotColor = StatusHealthy,
                isSelected = selectedFilter == "healthy",
                onClick = { onFilterSelect("healthy") }
            )
            FilterPill(
                label = "Hasta / Gözlem",
                dotColor = StatusSick,
                isSelected = selectedFilter == "sick",
                onClick = { onFilterSelect("sick") }
            )
            FilterPill(
                label = "Karantina",
                dotColor = Color(0xFFF59E0B),
                isSelected = selectedFilter == "quarantine",
                onClick = { onFilterSelect("quarantine") }
            )
            FilterPill(
                label = "Kayıp Alarmı",
                dotColor = StatusLost,
                isSelected = selectedFilter == "lost",
                onClick = { onFilterSelect("lost") }
            )
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    dotColor: Color?,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) (dotColor ?: BrandEmerald) else BorderSubtle,
        animationSpec = tween(durationMillis = 180),
        label = "filterPillBorder"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) (dotColor?.copy(alpha = 0.20f) ?: BrandEmerald.copy(alpha = 0.20f)) else SurfaceCard,
        animationSpec = tween(durationMillis = 180),
        label = "filterPillBg"
    )

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(20.dp))
            .mabisTactilePress(pressedScale = 0.94f, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(dotColor, CircleShape)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            color = if (isSelected) TextPure else TextSecondary,
            fontSize = 11.5.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
