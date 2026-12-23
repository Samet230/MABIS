package com.zooid.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zooid.app.ui.theme.BorderSubtle
import com.zooid.app.ui.theme.BrandEmerald
import com.zooid.app.ui.theme.SurfaceElevated
import com.zooid.app.ui.theme.TextPure
import com.zooid.app.ui.theme.TextSecondary

/**
 * Kayıt ve Kontrol Alt Modları Arasında Pürüzsüz Kaydırmalı Geçiş Butonu (Sliding Segmented Toggle).
 */
enum class RegistrationSubMode {
    REGISTER,
    CHECK
}

@Composable
fun SlidingModeToggle(
    selectedSubMode: RegistrationSubMode,
    onSubModeChanged: (RegistrationSubMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedIndex = if (selectedSubMode == RegistrationSubMode.REGISTER) 0 else 1

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(SurfaceElevated)
            .border(1.dp, BorderSubtle, RoundedCornerShape(23.dp))
            .padding(3.dp)
    ) {
        val segmentWidth = maxWidth / 2

        val animatedOffset by animateFloatAsState(
            targetValue = if (selectedIndex == 0) 0f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "slidingToggleOffset"
        )

        // Arka plandaki kayan zümrüt gösterge (Slider Indicator)
        Box(
            modifier = Modifier
                .width(segmentWidth)
                .fillMaxHeight()
                .offset(x = segmentWidth * animatedOffset)
                .clip(RoundedCornerShape(20.dp))
                .background(BrandEmerald)
        )

        // İki Tıklanabilir Seçenek
        Row(modifier = Modifier.fillMaxSize()) {
            ToggleOption(
                text = "Biyometrik Kayıt",
                icon = Icons.Default.AddCircle,
                isSelected = selectedIndex == 0,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                onClick = { onSubModeChanged(RegistrationSubMode.REGISTER) }
            )

            ToggleOption(
                text = "Biyometrik Kontrol",
                icon = Icons.Default.CheckCircle,
                isSelected = selectedIndex == 1,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                onClick = { onSubModeChanged(RegistrationSubMode.CHECK) }
            )
        }
    }
}

@Composable
private fun ToggleOption(
    text: String,
    icon: ImageVector,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) Color(0xFF041913) else TextSecondary,
        animationSpec = tween(200),
        label = "slidingToggleContentColor"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                color = contentColor,
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

