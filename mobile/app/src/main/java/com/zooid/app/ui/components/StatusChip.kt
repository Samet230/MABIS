package com.zooid.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zooid.app.ui.theme.BrandSecondary
import com.zooid.app.ui.theme.ErrorRed
import com.zooid.app.ui.theme.MabisGreenPrimary
import com.zooid.app.ui.theme.TextPrimary
import com.zooid.app.ui.theme.WarningAmber

enum class StatusSeverity {
    Success,
    Warning,
    Error,
    Info,
    Neutral
}

@Composable
fun StatusChip(
    label: String,
    modifier: Modifier = Modifier,
    severity: StatusSeverity = StatusSeverity.Neutral,
    showIndicatorDot: Boolean = true
) {
    val (foregroundColor, backgroundColor, borderColor) = when (severity) {
        StatusSeverity.Success -> Triple(
            MabisGreenPrimary,
            MabisGreenPrimary.copy(alpha = 0.14f),
            MabisGreenPrimary.copy(alpha = 0.45f)
        )
        StatusSeverity.Warning -> Triple(
            WarningAmber,
            WarningAmber.copy(alpha = 0.14f),
            WarningAmber.copy(alpha = 0.45f)
        )
        StatusSeverity.Error -> Triple(
            ErrorRed,
            ErrorRed.copy(alpha = 0.15f),
            ErrorRed.copy(alpha = 0.45f)
        )
        StatusSeverity.Info -> Triple(
            BrandSecondary,
            BrandSecondary.copy(alpha = 0.15f),
            BrandSecondary.copy(alpha = 0.45f)
        )
        StatusSeverity.Neutral -> Triple(
            TextPrimary,
            Color.White.copy(alpha = 0.08f),
            Color.White.copy(alpha = 0.22f)
        )
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(backgroundColor)
            .border(width = 1.dp, color = borderColor, shape = RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showIndicatorDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(foregroundColor)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = foregroundColor,
                letterSpacing = 0.2.sp
            )
        }
    }
}
