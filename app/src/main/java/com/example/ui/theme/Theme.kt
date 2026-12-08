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

private val LightColorScheme = lightColorScheme(
    primary = TerracottaPrimary,
    onPrimary = Color.White,
    primaryContainer = TerracottaContainer,
    onPrimaryContainer = OnTerracottaContainer,
    secondary = SageSecondary,
    onSecondary = Color.White,
    secondaryContainer = SageContainer,
    onSecondaryContainer = OnSageContainer,
    tertiary = OchreTertiary,
    onTertiary = Color.White,
    tertiaryContainer = OchreContainer,
    background = ParchmentCream,
    onBackground = EspressoInk,
    surface = WarmWhite,
    onSurface = EspressoInk,
    surfaceVariant = ParchmentSurface,
    onSurfaceVariant = CharcoalMuted,
    surfaceContainerLowest = WarmWhite,
    surfaceContainerLow = ParchmentCream,
    surfaceContainer = ParchmentSurface,
    surfaceContainerHigh = ParchmentElevated,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant
)

private val DarkColorScheme = darkColorScheme(
    primary = AmberGlow,
    onPrimary = Color(0xFF2B1404),
    primaryContainer = AmberContainerDark,
    onPrimaryContainer = Color(0xFFFFDCC0),
    secondary = Color(0xFF9AC2AE),
    onSecondary = Color(0xFF10281C),
    secondaryContainer = Color(0xFF284236),
    onSecondaryContainer = Color(0xFFD4E6DC),
    tertiary = Color(0xFFD9B46A),
    onTertiary = Color(0xFF2D1E03),
    background = ObsidianBg,
    onBackground = IvoryText,
    surface = ObsidianSurface,
    onSurface = IvoryText,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = IvoryMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianElevated,
    surfaceContainerHigh = Color(0xFF332E28),
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF2A2520)
)

val LumenShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LumenReadTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = LumenTypography,
        shapes = LumenShapes,
        content = content
    )
}
