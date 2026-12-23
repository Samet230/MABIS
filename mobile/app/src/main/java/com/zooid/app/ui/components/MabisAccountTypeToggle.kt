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
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zooid.app.ui.theme.BorderSubtle
import com.zooid.app.ui.theme.MabisCardSurface
import com.zooid.app.ui.theme.MabisCyanSecondary
import com.zooid.app.ui.theme.MabisGreenPrimary
import com.zooid.app.ui.theme.TextSecondary

/**
 * Hesap Türü Seçim Modeli
 */
enum class MabisAccountType {
    BIREYSEL,
    KURUMSAL
}

/**
 * Bireysel & Kurumsal Hesap Türü Kayan Geçiş Kapsülü (SlidingModeToggle).
 */
@Composable
fun MabisAccountTypeToggle(
    selectedType: MabisAccountType,
    onTypeSelected: (MabisAccountType) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedIndex = if (selectedType == MabisAccountType.BIREYSEL) 0 else 1

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(MabisCardSurface)
            .border(1.dp, BorderSubtle, RoundedCornerShape(24.dp))
            .padding(3.5.dp)
    ) {
        val segmentWidth = maxWidth / 2

        val animatedOffset by animateFloatAsState(
            targetValue = if (selectedIndex == 0) 0f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "accountToggleOffset"
        )

        // Arka plandaki parlak zümrüt/turkuaz gösterge (Indicator)
        Box(
            modifier = Modifier
                .width(segmentWidth)
                .fillMaxHeight()
                .offset(x = segmentWidth * animatedOffset)
                .clip(RoundedCornerShape(21.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            MabisGreenPrimary,
                            Color(0xFF26E2B3),
                            MabisCyanSecondary
                        )
                    )
                )
        )

        // Seçenek Metin ve İkonları
        Row(modifier = Modifier.fillMaxSize()) {
            AccountTypeOption(
                text = "Bireysel",
                icon = Icons.Default.Person,
                isSelected = selectedIndex == 0,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                onClick = { onTypeSelected(MabisAccountType.BIREYSEL) }
            )

            AccountTypeOption(
                text = "Kurumsal",
                icon = Icons.Default.Home,
                isSelected = selectedIndex == 1,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                onClick = { onTypeSelected(MabisAccountType.KURUMSAL) }
            )
        }
    }
}

@Composable
private fun AccountTypeOption(
    text: String,
    icon: ImageVector,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) Color(0xFF071B19) else TextSecondary,
        animationSpec = tween(200),
        label = "accountTypeContentColor"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(21.dp))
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
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = text,
                color = contentColor,
                fontSize = 13.5.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}
