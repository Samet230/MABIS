package com.zooid.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = BrandEmerald,
    secondary = BrandCyan,
    tertiary = BrandTertiary,
    background = ScreenBase,
    surface = SurfaceCard,
    onPrimary = TextPure,
    onSecondary = TextPure,
    onBackground = TextPrimary,
    onSurface = TextPrimary
)

@Composable
fun ZooIdTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}
