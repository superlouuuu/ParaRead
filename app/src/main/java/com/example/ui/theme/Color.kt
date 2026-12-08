package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Warm Editorial Paper & Ink Palette
val ParchmentCream = Color(0xFFFAF6EE)
val ParchmentSurface = Color(0xFFF3EDE0)
val ParchmentElevated = Color(0xFFEBE2D0)
val WarmWhite = Color(0xFFFFFDF9)
val EspressoInk = Color(0xFF1F1B16)
val CharcoalMuted = Color(0xFF5D544A)
val WarmOutline = Color(0xFFD9CEBC)
val WarmOutlineVariant = Color(0xFFE7DEC9)

val TerracottaPrimary = Color(0xFFB35318)
val TerracottaLight = Color(0xFFD9783B)
val TerracottaContainer = Color(0xFFFBE2CE)
val OnTerracottaContainer = Color(0xFF3E1802)

val SageSecondary = Color(0xFF476355)
val SageContainer = Color(0xFFD4E6DC)
val OnSageContainer = Color(0xFF10281C)

val OchreTertiary = Color(0xFF8C6422)
val OchreContainer = Color(0xFFF5E3BF)

// Night / Dark Reading Palette
val ObsidianBg = Color(0xFF141210)
val ObsidianSurface = Color(0xFF1D1A17)
val ObsidianElevated = Color(0xFF28241F)
val IvoryText = Color(0xFFEDE6D9)
val IvoryMuted = Color(0xFFA79C8E)
val AmberGlow = Color(0xFFE59852)
val AmberContainerDark = Color(0xFF47270D)
val ObsidianOutline = Color(0xFF3A342D)

// Reader Theme Specific Tokens
data class ReaderPalette(
    val background: Color,
    val surface: Color,
    val textActive: Color,
    val textSecondary: Color,
    val spotlightFill: Color,
    val spotlightAccent: Color,
    val hudBackground: Color,
    val divider: Color,
    val isDark: Boolean
)

val PaperReaderPalette = ReaderPalette(
    background = Color(0xFFFAF6EE),
    surface = Color(0xFFF2EAD9),
    textActive = Color(0xFF1C1814),
    textSecondary = Color(0xFF6B6156),
    spotlightFill = Color(0xFFFFFBF3),
    spotlightAccent = Color(0xFFC25E1D),
    hudBackground = Color(0xF5F6EFE2),
    divider = Color(0xFFE2D7C3),
    isDark = false
)

val DayReaderPalette = ReaderPalette(
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFF5F5F4),
    textActive = Color(0xFF141414),
    textSecondary = Color(0xFF666666),
    spotlightFill = Color(0xFFFAF8F5),
    spotlightAccent = Color(0xFFB35318),
    hudBackground = Color(0xF5FFFFFF),
    divider = Color(0xFFE6E6E4),
    isDark = false
)

val NightReaderPalette = ReaderPalette(
    background = Color(0xFF13110F),
    surface = Color(0xFF1D1A16),
    textActive = Color(0xFFF0E9DC),
    textSecondary = Color(0xFF9C9182),
    spotlightFill = Color(0xFF211C17),
    spotlightAccent = Color(0xFFE59852),
    hudBackground = Color(0xF51A1714),
    divider = Color(0xFF2E2923),
    isDark = true
)
