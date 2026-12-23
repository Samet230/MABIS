package com.zooid.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zooid.app.ui.theme.BrandSecondary
import com.zooid.app.ui.theme.SurfaceLight

@Composable
fun CornerBracketFrame(
    modifier: Modifier = Modifier,
    bracketLength: Dp = 36.dp,
    strokeWidth: Dp = 4.dp,
    bracketColor: Color = BrandSecondary,
    guideText: String? = "Burun desenini çerçeve içine hizalayın",
    aspectRatio: Float = 1.0f
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .aspectRatio(aspectRatio),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .matchParentSize()
            ) {
                val canvasWidth = size.width
                val canvasHeight = size.height
                val bracketLengthPx = bracketLength.toPx().coerceAtMost(minOf(canvasWidth, canvasHeight) / 3f)
                val strokeWidthPx = strokeWidth.toPx()

                // 1. Sol Üst Köşe (Top-Left)
                drawLine(
                    color = bracketColor,
                    start = Offset(0f, 0f),
                    end = Offset(bracketLengthPx, 0f),
                    strokeWidth = strokeWidthPx,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = bracketColor,
                    start = Offset(0f, 0f),
                    end = Offset(0f, bracketLengthPx),
                    strokeWidth = strokeWidthPx,
                    cap = StrokeCap.Round
                )

                // 2. Sağ Üst Köşe (Top-Right)
                drawLine(
                    color = bracketColor,
                    start = Offset(canvasWidth, 0f),
                    end = Offset(canvasWidth - bracketLengthPx, 0f),
                    strokeWidth = strokeWidthPx,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = bracketColor,
                    start = Offset(canvasWidth, 0f),
                    end = Offset(canvasWidth, bracketLengthPx),
                    strokeWidth = strokeWidthPx,
                    cap = StrokeCap.Round
                )

                // 3. Sol Alt Köşe (Bottom-Left)
                drawLine(
                    color = bracketColor,
                    start = Offset(0f, canvasHeight),
                    end = Offset(bracketLengthPx, canvasHeight),
                    strokeWidth = strokeWidthPx,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = bracketColor,
                    start = Offset(0f, canvasHeight),
                    end = Offset(0f, canvasHeight - bracketLengthPx),
                    strokeWidth = strokeWidthPx,
                    cap = StrokeCap.Round
                )

                // 4. Sağ Alt Köşe (Bottom-Right)
                drawLine(
                    color = bracketColor,
                    start = Offset(canvasWidth, canvasHeight),
                    end = Offset(canvasWidth - bracketLengthPx, canvasHeight),
                    strokeWidth = strokeWidthPx,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = bracketColor,
                    start = Offset(canvasWidth, canvasHeight),
                    end = Offset(canvasWidth, canvasHeight - bracketLengthPx),
                    strokeWidth = strokeWidthPx,
                    cap = StrokeCap.Round
                )

                // Merkez Kılavuz Noktası (Center guide dot)
                val centerOffset = Offset(canvasWidth / 2f, canvasHeight / 2f)
                drawCircle(
                    color = bracketColor.copy(alpha = 0.5f),
                    radius = 3.dp.toPx(),
                    center = centerOffset
                )
            }
        }

        if (!guideText.isNullOrEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = guideText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = SurfaceLight,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
