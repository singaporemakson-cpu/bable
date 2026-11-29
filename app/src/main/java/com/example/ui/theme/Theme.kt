package com.example.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

private val BableShapes = Shapes(
    extraSmall = RoundedCornerShape(BableRadii.xs),
    small = RoundedCornerShape(BableRadii.sm),
    medium = RoundedCornerShape(BableRadii.md),
    large = RoundedCornerShape(BableRadii.lg),
    extraLarge = RoundedCornerShape(BableRadii.xl),
)

@Composable
fun BableTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    glowIntensity: GlowIntensity = GlowIntensity.BALANCED,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val target = if (useDark) DarkBableColors else LightBableColors
    val animSpec = tween<androidx.compose.ui.graphics.Color>(durationMillis = 260)

    val bg by animateColorAsState(target.background, animSpec, label = "bg")
    val surface by animateColorAsState(target.surface, animSpec, label = "surface")
    val surfaceElevated by animateColorAsState(target.surfaceElevated, animSpec, label = "surfaceElevated")
    val surfaceSubtle by animateColorAsState(target.surfaceSubtle, animSpec, label = "surfaceSubtle")
    val border by animateColorAsState(target.border, animSpec, label = "border")
    val primary by animateColorAsState(target.primary, animSpec, label = "primary")
    val primarySoft by animateColorAsState(target.primarySoft, animSpec, label = "primarySoft")
    val textPrimary by animateColorAsState(target.textPrimary, animSpec, label = "textPrimary")
    val textSecondary by animateColorAsState(target.textSecondary, animSpec, label = "textSecondary")

    val animatedTokens = target.copy(
        background = bg,
        surface = surface,
        surfaceElevated = surfaceElevated,
        surfaceSubtle = surfaceSubtle,
        border = border,
        primary = primary,
        primarySoft = primarySoft,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
    )

    val glowTokens = createBableGlowTokens(
        colors = animatedTokens,
        intensity = glowIntensity,
    )

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = animatedTokens.primary,
            onPrimary = animatedTokens.onPrimary,
            primaryContainer = animatedTokens.primarySoft,
            onPrimaryContainer = animatedTokens.textPrimary,
            secondary = animatedTokens.accentMint,
            onSecondary = animatedTokens.onPrimary,
            secondaryContainer = animatedTokens.accentMintSoft,
            tertiary = animatedTokens.accentRose,
            background = animatedTokens.background,
            onBackground = animatedTokens.textPrimary,
            surface = animatedTokens.surface,
            onSurface = animatedTokens.textPrimary,
            surfaceVariant = animatedTokens.surfaceElevated,
            onSurfaceVariant = animatedTokens.textSecondary,
            outline = animatedTokens.border,
            outlineVariant = animatedTokens.borderSubtle,
        )
    } else {
        lightColorScheme(
            primary = animatedTokens.primary,
            onPrimary = animatedTokens.onPrimary,
            primaryContainer = animatedTokens.primarySoft,
            onPrimaryContainer = animatedTokens.textPrimary,
            secondary = animatedTokens.accentMint,
            onSecondary = animatedTokens.onPrimary,
            secondaryContainer = animatedTokens.accentMintSoft,
            tertiary = animatedTokens.accentRose,
            background = animatedTokens.background,
            onBackground = animatedTokens.textPrimary,
            surface = animatedTokens.surface,
            onSurface = animatedTokens.textPrimary,
            surfaceVariant = animatedTokens.surfaceElevated,
            onSurfaceVariant = animatedTokens.textSecondary,
            outline = animatedTokens.border,
            outlineVariant = animatedTokens.borderSubtle,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    CompositionLocalProvider(
        LocalBableColors provides animatedTokens,
        LocalBableGlow provides glowTokens,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BableTypography,
            shapes = BableShapes,
            content = content,
        )
    }
}

object BableThemeTokens {
    val colors: BableColors
        @Composable get() = LocalBableColors.current

    val glow: BableGlowTokens
        @Composable get() = LocalBableGlow.current
}
