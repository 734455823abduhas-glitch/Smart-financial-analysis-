package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = BmNavy,
    onPrimary = Color.White,
    primaryContainer = BmNavyContainer,
    onPrimaryContainer = BmOnNavyContainer,
    secondary = BmEmerald,
    onSecondary = Color.White,
    secondaryContainer = BmEmeraldContainer,
    onSecondaryContainer = BmOnEmeraldContainer,
    tertiary = BmAmber,
    onTertiary = Color.White,
    tertiaryContainer = BmAmberContainer,
    onTertiaryContainer = BmOnAmberContainer,
    error = BmDanger,
    onError = Color.White,
    errorContainer = BmDangerContainer,
    onErrorContainer = BmOnDangerContainer,
    background = BmCanvasLight,
    onBackground = BmInkLight,
    surface = BmSurfaceLight,
    onSurface = BmInkLight,
    surfaceVariant = BmSurfaceVariantLight,
    onSurfaceVariant = BmInkMutedLight,
    outline = BmOutlineLight,
    outlineVariant = BmOutlineLight.copy(alpha = 0.65f)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF7CB8E8),
    onPrimary = BmNavyDark,
    primaryContainer = BmNavy,
    onPrimaryContainer = Color(0xFFE1EFFA),
    secondary = BmEmeraldBright,
    onSecondary = Color(0xFF06290A),
    secondaryContainer = Color(0xFF1A4B1F),
    onSecondaryContainer = Color(0xFFC8F5CB),
    tertiary = Color(0xFFF5B864),
    onTertiary = Color(0xFF422300),
    tertiaryContainer = Color(0xFF5D3400),
    onTertiaryContainer = BmAmberContainer,
    error = Color(0xFFF28B82),
    onError = Color(0xFF5A0F0A),
    errorContainer = Color(0xFF731E18),
    onErrorContainer = BmDangerContainer,
    background = BmCanvasDark,
    onBackground = BmInkDark,
    surface = BmSurfaceDark,
    onSurface = BmInkDark,
    surfaceVariant = BmSurfaceVariantDark,
    onSurfaceVariant = BmInkMutedDark,
    outline = BmOutlineDark,
    outlineVariant = BmOutlineDark.copy(alpha = 0.65f)
)

private val BmShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun BmFinancialTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) DarkColorScheme else LightColorScheme
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = scheme,
            typography = BmTypography,
            shapes = BmShapes,
            content = content
        )
    }
}
