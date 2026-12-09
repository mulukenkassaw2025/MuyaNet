package com.muyanet.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = BrandPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4F2E4),
    onPrimaryContainer = Color(0xFF002300),
    secondary = BrandSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE7F1E8),
    onSecondaryContainer = Color(0xFF172E1C),
    tertiary = BrandAccent,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDDB3),
    onTertiaryContainer = Color(0xFF2C1600),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightBackground,
    onSurface = LightOnBackground,
    surfaceVariant = Color(0xFFF1F5F1),
    onSurfaceVariant = Color(0xFF58635A),
    outline = Color(0xFF778077),
    outlineVariant = Color(0xFFE1E7E1),
    inverseSurface = Color(0xFF2B322F),
    inverseOnSurface = Color(0xFFECF2EE),
    inversePrimary = BrandPrimaryLight
)

@Composable
fun AuthTheme(content: @Composable () -> Unit) {
    MuyaNetTheme(content = content)
}

@Composable
fun MuyaNetTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = Typography,
        shapes = MuyaNetShapes,
        content = content
    )
}