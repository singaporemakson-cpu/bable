package com.example.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.motion.BableMotion
import com.example.ui.motion.LocalReducedMotion

/**
 * Configurable intensity tiers for Bable's Living Cosmic Glow system.
 * Always keeps glow restrained, tasteful, and contrast-safe in both Light and Dark mode.
 */
enum class GlowIntensity(val label: String, val multiplier: Float) {
    SUBTLE("Subtle", 0.62f),
    BALANCED("Balanced", 1.0f),
    RADIANT("Radiant", 1.32f),
}

@Immutable
data class BableGlowTokens(
    val isDark: Boolean,
    val intensity: GlowIntensity,
    val ambientPrimary: Color,
    val ambientSecondary: Color,
    val ambientWarm: Color,
    val surfaceHighlight: Color,
    val luminousEdge: Color,
    val interactiveGlow: Color,
    val selectedGlow: Color,
    val discoverGlow: Color,
    val createGlow: Color,
    val notificationGlow: Color,
    val heartGlow: Color,
    val onlineGlow: Color,
    val ambientAlpha: Float,
    val selectedAlpha: Float,
    val interactiveAlpha: Float,
    val notificationAlpha: Float,
) {
    val scale: Float get() = intensity.multiplier

    fun scaledAlpha(base: Float, maxAlpha: Float = 0.45f): Float =
        (base * scale).coerceIn(0f, maxAlpha)
}

fun createBableGlowTokens(
    colors: BableColors,
    intensity: GlowIntensity = GlowIntensity.BALANCED,
): BableGlowTokens = if (colors.isDark) {
    BableGlowTokens(
        isDark = true,
        intensity = intensity,
        ambientPrimary = Color(0xFFA996FF),
        ambientSecondary = Color(0xFF7FAEF8),
        ambientWarm = Color(0xFFE89BB8),
        surfaceHighlight = Color(0x2EFFFFFF),
        luminousEdge = Color(0x52B6A6FF),
        interactiveGlow = Color(0xFFA996FF),
        selectedGlow = Color(0xFFA996FF),
        discoverGlow = Color(0xFF82BAFA),
        createGlow = Color(0xFFBBA8FF),
        notificationGlow = Color(0xFFF58FA6),
        heartGlow = Color(0xFFF58FA6),
        onlineGlow = Color(0xFF5CE0AE),
        ambientAlpha = 0.14f,
        selectedAlpha = 0.28f,
        interactiveAlpha = 0.30f,
        notificationAlpha = 0.32f,
    )
} else {
    BableGlowTokens(
        isDark = false,
        intensity = intensity,
        ambientPrimary = Color(0xFF9C84F7),
        ambientSecondary = Color(0xFF8CBCEF),
        ambientWarm = Color(0xFFF1A3B9),
        surfaceHighlight = Color(0xCCFFFFFF),
        luminousEdge = Color(0x55836AF2),
        interactiveGlow = Color(0xFF8C73F5),
        selectedGlow = Color(0xFF836AF2),
        discoverGlow = Color(0xFF66A3E6),
        createGlow = Color(0xFF8D74F6),
        notificationGlow = Color(0xFFEC7A93),
        heartGlow = Color(0xFFEC7A93),
        onlineGlow = Color(0xFF47C496),
        ambientAlpha = 0.09f,
        selectedAlpha = 0.20f,
        interactiveAlpha = 0.22f,
        notificationAlpha = 0.24f,
    )
}

val LocalBableGlow = staticCompositionLocalOf<BableGlowTokens> {
    createBableGlowTokens(LightBableColors, GlowIntensity.BALANCED)
}

/**
 * GPU-cached diffused ambient aura behind an element.
 * Caches its RadialGradient via drawWithCache and reads animated alpha in the draw phase (zero recompositions).
 */
fun Modifier.bableAmbientAura(
    active: Boolean,
    color: Color? = null,
    spread: Dp = 14.dp,
    alphaMultiplier: Float = 1f,
    verticalOffset: Dp = 2.dp,
): Modifier = composed {
    val glow = BableThemeTokens.glow
    val reducedMotion = LocalReducedMotion.current
    val tint = color ?: glow.selectedGlow
    val targetAlpha = if (active) {
        glow.scaledAlpha(glow.selectedAlpha * alphaMultiplier, maxAlpha = 0.42f)
    } else {
        0f
    }
    val alphaState = animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = if (reducedMotion) tween(90) else tween(200, easing = FastOutSlowInEasing),
        label = "ambient_aura_alpha",
    )

    drawWithCache {
        val spreadPx = spread.toPx()
        val radius = (maxOf(size.width, size.height) * 0.56f + spreadPx).coerceAtLeast(1f)
        val center = Offset(size.width * 0.5f, size.height * 0.5f + verticalOffset.toPx())
        // Cache a unit-alpha gradient shader once per size/tint, modulate smoothly via drawCircle(alpha = ...)
        val cachedBrush = Brush.radialGradient(
            colors = listOf(
                tint,
                tint.copy(alpha = 0.42f),
                Color.Transparent,
            ),
            center = center,
            radius = radius,
        )
        onDrawBehind {
            val a = alphaState.value
            if (a > 0.008f) {
                drawCircle(
                    brush = cachedBrush,
                    radius = radius,
                    center = center,
                    alpha = a,
                )
            }
        }
    }
}

/**
 * Crisp specular top-edge highlight and contextual luminous border around rounded surfaces.
 * Uses drawWithCache so gradient brushes are allocated once per size/theme rather than per frame.
 */
fun Modifier.bableLuminousEdge(
    cornerRadius: Dp,
    active: Boolean = false,
    accentColor: Color? = null,
    strokeWidth: Dp = 1.dp,
): Modifier = composed {
    val glow = BableThemeTokens.glow
    val colors = BableThemeTokens.colors
    val tint = accentColor ?: glow.luminousEdge
    val activeAlphaState = animateFloatAsState(
        targetValue = if (active) glow.scaledAlpha(if (glow.isDark) 0.56f else 0.44f, 0.72f) else 0f,
        animationSpec = tween(180),
        label = "luminous_edge_alpha",
    )

    drawWithCache {
        val r = cornerRadius.toPx().coerceAtMost(minOf(size.width, size.height) / 2f)
        val strokePx = strokeWidth.toPx()
        val topLeft = Offset(strokePx / 2f, strokePx / 2f)
        val rectSize = Size((size.width - strokePx).coerceAtLeast(0f), (size.height - strokePx).coerceAtLeast(0f))
        val corner = CornerRadius(r, r)
        val stroke = Stroke(width = strokePx)

        val topSpecAlpha = if (glow.isDark) 0.16f else 0.58f
        val baseBorderAlpha = if (glow.isDark) 0.08f else 0.05f

        val restingBrush = Brush.verticalGradient(
            colors = listOf(
                glow.surfaceHighlight.copy(alpha = topSpecAlpha),
                colors.borderSubtle.copy(alpha = baseBorderAlpha),
                Color.Transparent,
            ),
        )
        val activeBrush = Brush.verticalGradient(
            colors = listOf(
                tint,
                tint.copy(alpha = 0.42f),
                tint.copy(alpha = 0.16f),
            ),
        )

        onDrawWithContent {
            drawContent()
            val activeAlpha = activeAlphaState.value
            if (activeAlpha > 0.01f) {
                drawRoundRect(
                    brush = activeBrush,
                    topLeft = topLeft,
                    size = rectSize,
                    cornerRadius = corner,
                    style = stroke,
                    alpha = activeAlpha.coerceAtMost(0.85f),
                )
            } else {
                drawRoundRect(
                    brush = restingBrush,
                    topLeft = topLeft,
                    size = rectSize,
                    cornerRadius = corner,
                    style = stroke,
                )
            }
        }
    }
}

/**
 * Tactile iOS-smooth press-scale combined with a GPU-cached interactive light bloom.
 * Uses deferred state reads inside drawWithCache and graphicsLayer -> ZERO recompositions on touch!
 */
fun Modifier.bableInteractiveLight(
    glowColor: Color? = null,
    pressedScale: Float = 0.96f,
    enabled: Boolean = true,
    restingGlowAlpha: Float = 0f,
    spread: Dp = 14.dp,
): Modifier = composed {
    val glow = BableThemeTokens.glow
    val reducedMotion = LocalReducedMotion.current
    var pressed by remember { mutableStateOf(false) }

    val scaleState = animateFloatAsState(
        targetValue = if (pressed && enabled && !reducedMotion) pressedScale else 1f,
        animationSpec = BableMotion.iconSpring,
        label = "interactive_light_scale",
    )

    val tint = glowColor ?: glow.interactiveGlow
    val targetGlow = when {
        !enabled -> 0f
        pressed -> glow.scaledAlpha((restingGlowAlpha + glow.interactiveAlpha).coerceAtLeast(glow.interactiveAlpha), 0.44f)
        restingGlowAlpha > 0f -> glow.scaledAlpha(restingGlowAlpha, 0.34f)
        else -> 0f
    }

    val glowAlphaState = animateFloatAsState(
        targetValue = targetGlow,
        animationSpec = if (reducedMotion) tween(80) else spring(dampingRatio = 0.80f, stiffness = 460f),
        label = "interactive_light_glow",
    )

    this
        .drawWithCache {
            val spreadPx = spread.toPx()
            val rx = size.width * 0.56f + spreadPx
            val ry = size.height * 0.65f + spreadPx
            val radius = maxOf(rx, ry).coerceAtLeast(1f)
            val center = Offset(size.width * 0.5f, size.height * 0.54f)
            val cachedBrush = Brush.radialGradient(
                colors = listOf(
                    tint,
                    tint.copy(alpha = 0.36f),
                    Color.Transparent,
                ),
                center = center,
                radius = radius,
            )
            onDrawBehind {
                val a = glowAlphaState.value
                if (a > 0.008f) {
                    drawCircle(
                        brush = cachedBrush,
                        radius = radius,
                        center = center,
                        alpha = a,
                    )
                }
            }
        }
        .graphicsLayer {
            val s = scaleState.value
            scaleX = s
            scaleY = s
        }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitPointerEventScope {
                while (true) {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    waitForUpOrCancellation()
                    pressed = false
                }
            }
        }
}

/**
 * Quiet, stationary GPU-cached atmospheric cosmic wash drawn behind screen headers or hero sections.
 * Allocates shaders once per size/theme via drawWithCache -> zero scroll overhead.
 */
fun Modifier.bableCosmicBackdrop(
    primaryTint: Color? = null,
    secondaryTint: Color? = null,
    alphaScale: Float = 1f,
): Modifier = composed {
    val glow = BableThemeTokens.glow
    val pColor = primaryTint ?: glow.ambientPrimary
    val sColor = secondaryTint ?: glow.ambientSecondary
    val primaryAlpha = glow.scaledAlpha(glow.ambientAlpha * alphaScale, maxAlpha = 0.24f)
    val secondaryAlpha = glow.scaledAlpha(glow.ambientAlpha * 0.72f * alphaScale, maxAlpha = 0.18f)

    drawWithCache {
        val w = size.width
        val h = size.height
        val mainRadius = maxOf(w * 0.72f, 240.dp.toPx()).coerceAtLeast(1f)
        val mainCenter = Offset(w * 0.22f, h * 0.05f)
        val mainBrush = Brush.radialGradient(
            colors = listOf(
                pColor.copy(alpha = primaryAlpha),
                pColor.copy(alpha = primaryAlpha * 0.35f),
                Color.Transparent,
            ),
            center = mainCenter,
            radius = mainRadius,
        )

        val secRadius = maxOf(w * 0.62f, 200.dp.toPx()).coerceAtLeast(1f)
        val secCenter = Offset(w * 0.88f, h * 0.14f)
        val secBrush = Brush.radialGradient(
            colors = listOf(
                sColor.copy(alpha = secondaryAlpha),
                Color.Transparent,
            ),
            center = secCenter,
            radius = secRadius,
        )

        onDrawBehind {
            if (primaryAlpha > 0.004f) {
                drawCircle(brush = mainBrush, radius = mainRadius, center = mainCenter)
                drawCircle(brush = secBrush, radius = secRadius, center = secCenter)
            }
        }
    }
}

/**
 * Calm GPU-cached breathing halo strictly for contextual live indicators.
 * Reads pulse value only inside onDrawBehind (zero recompositions, zero brush allocations per frame).
 */
fun Modifier.bableNotificationPulse(
    active: Boolean,
    color: Color? = null,
    spread: Dp = 10.dp,
): Modifier = composed {
    if (!active) return@composed this
    val glow = BableThemeTokens.glow
    val reducedMotion = LocalReducedMotion.current
    val tint = color ?: glow.notificationGlow
    val baseAlpha = glow.scaledAlpha(glow.notificationAlpha, maxAlpha = 0.38f)

    val pulseState = if (reducedMotion) {
        remember { mutableStateOf(0.75f) }
    } else {
        val infinite = rememberInfiniteTransition(label = "notif_pulse")
        infinite.animateFloat(
            initialValue = 0.45f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "notif_pulse_val",
        )
    }

    drawWithCache {
        val radius = (maxOf(size.width, size.height) * 0.52f + spread.toPx()).coerceAtLeast(1f)
        val centerOffset = Offset(size.width * 0.5f, size.height * 0.5f)
        val cachedBrush = Brush.radialGradient(
            colors = listOf(
                tint,
                tint.copy(alpha = 0.30f),
                Color.Transparent,
            ),
            center = centerOffset,
            radius = radius,
        )
        onDrawBehind {
            val factor = pulseState.value
            drawCircle(
                brush = cachedBrush,
                radius = radius,
                center = centerOffset,
                alpha = (baseAlpha * factor).coerceIn(0f, 1f),
            )
        }
    }
}

/**
 * Subtle GPU-cached luminous hairline divider for top of bottom bars and modal sheets.
 */
fun Modifier.bableLuminousTopHairline(
    accentColor: Color? = null,
): Modifier = composed {
    val glow = BableThemeTokens.glow
    val colors = BableThemeTokens.colors
    val tint = accentColor ?: glow.ambientPrimary
    val edgeAlpha = glow.scaledAlpha(if (glow.isDark) 0.36f else 0.26f, maxAlpha = 0.50f)

    drawWithCache {
        val strokePx = 1.dp.toPx()
        val y = 0.5.dp.toPx()
        val brush = Brush.horizontalGradient(
            colors = listOf(
                colors.borderSubtle.copy(alpha = 0.4f),
                tint.copy(alpha = edgeAlpha),
                glow.ambientSecondary.copy(alpha = edgeAlpha * 0.8f),
                colors.borderSubtle.copy(alpha = 0.4f),
            ),
        )
        onDrawWithContent {
            drawContent()
            drawLine(
                brush = brush,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = strokePx,
            )
        }
    }
}

/**
 * Memoized high-contrast luminous text brush for brand marks and section headings.
 */
@Composable
fun rememberLuminousTextBrush(
    accent: Color = BableThemeTokens.colors.primary,
): Brush {
    val colors = BableThemeTokens.colors
    return remember(colors.isDark, colors.textPrimary, accent) {
        val mix = if (colors.isDark) {
            Color(
                red = (colors.textPrimary.red * 0.58f + accent.red * 0.42f).coerceIn(0f, 1f),
                green = (colors.textPrimary.green * 0.58f + accent.green * 0.42f).coerceIn(0f, 1f),
                blue = (colors.textPrimary.blue * 0.58f + accent.blue * 0.42f).coerceIn(0f, 1f),
            )
        } else {
            Color(
                red = (colors.textPrimary.red * 0.55f + accent.red * 0.45f).coerceIn(0f, 1f),
                green = (colors.textPrimary.green * 0.55f + accent.green * 0.45f).coerceIn(0f, 1f),
                blue = (colors.textPrimary.blue * 0.55f + accent.blue * 0.45f).coerceIn(0f, 1f),
            )
        }
        Brush.linearGradient(
            colors = listOf(colors.textPrimary, colors.textPrimary, mix),
        )
    }
}
