package com.example.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CmfeColorScheme = lightColorScheme(
    primary = MarineTealPrimary,
    onPrimary = SlateSurface,
    primaryContainer = MarineTealSoft,
    onPrimaryContainer = MarineTealDeep,
    secondary = MarineTealDark,
    onSecondary = SlateSurface,
    secondaryContainer = MarineTealLight,
    onSecondaryContainer = MarineTealDeep,
    tertiary = SkyInfo,
    onTertiary = SlateSurface,
    background = SlateBackground,
    onBackground = SlateTextPrimary,
    surface = SlateSurface,
    onSurface = SlateTextPrimary,
    surfaceVariant = SlateSurfaceAlt,
    onSurfaceVariant = SlateTextSecondary,
    outline = SlateBorder,
    error = RedDanger,
    onError = SlateSurface,
    errorContainer = RedContainer,
    onErrorContainer = RedDanger
)

val CmfeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun CmfeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CmfeColorScheme,
        typography = CmfeTypography,
        shapes = CmfeShapes,
        content = content
    )
}
