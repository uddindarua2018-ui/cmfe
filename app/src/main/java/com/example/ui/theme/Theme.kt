package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val AttendDeskLightColorScheme = lightColorScheme(
    primary = ChristmasRed,
    onPrimary = Color.White,
    primaryContainer = ChristmasRedSoft,
    onPrimaryContainer = ChristmasRedDark,
    secondary = PineGreen,
    onSecondary = Color.White,
    secondaryContainer = PineGreenSoft,
    onSecondaryContainer = PineGreenDark,
    tertiary = ChristmasGold,
    onTertiary = Color.White,
    tertiaryContainer = ChristmasGoldSoft,
    onTertiaryContainer = Amber700,
    background = SnowCanvas,
    onBackground = Slate900,
    surface = Color.White,
    onSurface = Slate900,
    surfaceVariant = FrostTint,
    onSurfaceVariant = Slate600,
    outline = Slate300,
    outlineVariant = FrostBorder,
    error = Red600,
    onError = Color.White,
    errorContainer = Red50,
    onErrorContainer = Red700
)

val AttendDeskShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun AttendDeskTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AttendDeskLightColorScheme,
        typography = AttendDeskTypography,
        shapes = AttendDeskShapes,
        content = content
    )
}
