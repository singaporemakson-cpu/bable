package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Complete token-based design system for Bable.
 * All visual colors, elevation surfaces, spacing, and radii flow from these tokens.
 */
@Immutable
data class BableColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceSubtle: Color,
    val border: Color,
    val borderSubtle: Color,
    val primary: Color,
    val primarySoft: Color,
    val primaryGlow: Color,
    val onPrimary: Color,
    val accentMint: Color,
    val accentMintSoft: Color,
    val accentRose: Color,
    val accentRoseSoft: Color,
    val accentSky: Color,
    val accentSkySoft: Color,
    val accentAmber: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val iconInactive: Color,
    val iconHighlight: Color,
    val iconShadow: Color,
    val scrim: Color,
    val onlineDot: Color,
)

object BableSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
}

object BableRadii {
    val xs = 10.dp
    val sm = 14.dp
    val md = 20.dp
    val lg = 26.dp
    val xl = 32.dp
    val pill = 999.dp
}

val LocalBableColors = staticCompositionLocalOf<BableColors> {
    LightBableColors
}
