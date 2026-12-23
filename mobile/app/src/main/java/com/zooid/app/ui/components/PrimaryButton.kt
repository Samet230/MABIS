package com.zooid.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zooid.app.ui.theme.BrandCyan
import com.zooid.app.ui.theme.BrandEmerald

private val DEFAULT_BUTTON_HEIGHT: Dp = 50.dp
private val DEFAULT_CORNER_RADIUS: Dp = 16.dp

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    icon: ImageVector? = null,
    containerColor: Color = BrandEmerald,
    contentColor: Color = Color(0xFF041913)
) {
    val isInteractive = enabled && !isLoading
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scaleFactor by animateFloatAsState(
        targetValue = if (isPressed && isInteractive) 0.97f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "primaryButtonScale"
    )

    val buttonShape = RoundedCornerShape(DEFAULT_CORNER_RADIUS)
    val buttonBrush = if (containerColor == BrandEmerald) {
        Brush.horizontalGradient(
            colors = listOf(
                BrandEmerald.copy(alpha = if (isInteractive) 1f else 0.35f),
                Color(0xFF1BD4A3).copy(alpha = if (isInteractive) 1f else 0.35f),
                BrandCyan.copy(alpha = if (isInteractive) 0.92f else 0.35f)
            )
        )
    } else {
        Brush.horizontalGradient(
            colors = listOf(
                containerColor.copy(alpha = if (isInteractive) 1f else 0.35f),
                containerColor.copy(alpha = if (isInteractive) 0.9f else 0.35f)
            )
        )
    }

    val effectiveContentColor = if (isInteractive) contentColor else contentColor.copy(alpha = 0.6f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(DEFAULT_BUTTON_HEIGHT)
            .graphicsLayer {
                scaleX = scaleFactor
                scaleY = scaleFactor
            }
            .clip(buttonShape)
            .background(buttonBrush)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isInteractive) 0.35f else 0.08f),
                        Color.Transparent
                    )
                ),
                shape = buttonShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = isInteractive,
                onClick = onClick
            )
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = effectiveContentColor,
                strokeWidth = 2.2.dp
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = effectiveContentColor
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = effectiveContentColor,
                    letterSpacing = 0.2.sp
                )
            }
        }
    }
}
