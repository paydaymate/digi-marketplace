package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DigiLightColorScheme = lightColorScheme(
    primary = EmeraldGloss,
    onPrimary = Color.White,
    primaryContainer = EmeraldSoftContainer,
    onPrimaryContainer = EmeraldDeep,
    secondary = CobaltGloss,
    onSecondary = Color.White,
    secondaryContainer = CobaltContainer,
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = AmberGoldGloss,
    onTertiary = Color(0xFF2B1900),
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = Color(0xFF78350F),
    error = CoralRedGloss,
    onError = Color.White,
    errorContainer = CoralContainer,
    onErrorContainer = Color(0xFF7F1D1D),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = Color(0xFFE2E8F0)
)

private val DigiDarkColorScheme = darkColorScheme(
    primary = EmeraldBright,
    onPrimary = Color(0xFF022C16),
    primaryContainer = EmeraldDarkContainer,
    onPrimaryContainer = Color(0xFF86EFAC),
    secondary = CobaltBright,
    onSecondary = Color(0xFF0A1D42),
    secondaryContainer = CobaltDarkContainer,
    onSecondaryContainer = Color(0xFFBFDBFE),
    tertiary = AmberBright,
    onTertiary = Color(0xFF2B1900),
    tertiaryContainer = AmberDarkContainer,
    onTertiaryContainer = Color(0xFFFDE68A),
    error = CoralBright,
    onError = Color(0xFF3F0B0D),
    errorContainer = CoralDarkContainer,
    onErrorContainer = Color(0xFFFECACA),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = Color(0xFF232E45)
)

val DigiShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DigiMarketplaceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DigiDarkColorScheme else DigiLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DigiTypography,
        shapes = DigiShapes,
        content = content
    )
}
