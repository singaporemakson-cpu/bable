package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.example.ui.motion.LocalReducedMotion
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableCosmicBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Iconic Bable geometric emblem:
 * A sculpted luminous glass squircle housing a refined twin-sync "B" monogram crafted from
 * interlocking violet-periwinkle and rose-orchid curves — crisp at any scale (app bar to splash).
 */
@Composable
fun BableLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    revealProgress: () -> Float = { 1f },
    shimmerPhase: () -> Float = { 0.5f },
) {
    val tokens = BableThemeTokens.colors
    val isDark = tokens.isDark

    Box(
        modifier = modifier
            .size(size)
            .drawWithCache {
                val s = this.size.minDimension.coerceAtLeast(1f)
                val cx = this.size.width * 0.5f
                val cy = this.size.height * 0.5f
                val badgeRadius = s * 0.27f

                // Sculpted squircle base gradient
                val badgeSurface = Brush.linearGradient(
                    colors = if (isDark) {
                        listOf(
                            Color(0xFF221D3A),
                            Color(0xFF17132B),
                            Color(0xFF120F22),
                        )
                    } else {
                        listOf(
                            Color(0xFF251E42),
                            Color(0xFF1B1533),
                            Color(0xFF161129),
                        )
                    },
                    start = Offset(0f, 0f),
                    end = Offset(s, s),
                )

                // Soft internal top-left specular wash inside the glass badge
                val innerGloss = Brush.radialGradient(
                    colors = listOf(
                        Color(0x52B8A6FF),
                        Color(0x18F48FB1),
                        Color.Transparent,
                    ),
                    center = Offset(s * 0.28f, s * 0.22f),
                    radius = s * 0.72f,
                )

                // Outer precision glass rim
                val rimBrush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.42f),
                        Color(0xFFA78BFA).copy(alpha = 0.26f),
                        Color(0xFFF472B6).copy(alpha = 0.28f),
                        Color.White.copy(alpha = 0.14f),
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(s, s),
                )

                // Signature Bable monogram strokes: interlocking upper violet loop + lower rose-violet loop
                val upperLoopBrush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFFFFFFF),
                        Color(0xFFD8CCFF),
                        Color(0xFF9C86FA),
                    ),
                    start = Offset(s * 0.28f, s * 0.20f),
                    end = Offset(s * 0.72f, s * 0.56f),
                )

                val lowerLoopBrush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFB39DFF),
                        Color(0xFFF48FB1),
                        Color(0xFFFFC1D9),
                    ),
                    start = Offset(s * 0.30f, s * 0.46f),
                    end = Offset(s * 0.78f, s * 0.80f),
                )

                val spineBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFFFFFFF),
                        Color(0xFFD3C5FF),
                        Color(0xFFF7A8C8),
                    ),
                    startY = s * 0.22f,
                    endY = s * 0.78f,
                )

                val strokeW = (s * 0.095f).coerceAtLeast(2.2f)
                val spineX = s * 0.33f
                val topY = s * 0.245f
                val midY = s * 0.495f
                val botY = s * 0.755f

                // Sculpted continuous geometric "B" ribbon paths
                val upperPath = Path().apply {
                    moveTo(spineX, topY)
                    lineTo(s * 0.51f, topY)
                    cubicTo(
                        s * 0.67f, topY,
                        s * 0.68f, midY,
                        s * 0.51f, midY,
                    )
                    lineTo(spineX, midY)
                }

                val lowerPath = Path().apply {
                    moveTo(spineX, midY)
                    lineTo(s * 0.54f, midY)
                    cubicTo(
                        s * 0.73f, midY,
                        s * 0.74f, botY,
                        s * 0.54f, botY,
                    )
                    lineTo(spineX, botY)
                }

                val spinePath = Path().apply {
                    moveTo(spineX, topY)
                    lineTo(spineX, botY)
                }

                val badgeRect = Rect(0f, 0f, s, s)
                val badgeClipPath = Path().apply {
                    addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            rect = badgeRect,
                            cornerRadius = CornerRadius(badgeRadius, badgeRadius),
                        ),
                    )
                }

                onDrawBehind {
                    val reveal = revealProgress().coerceIn(0f, 1f)
                    val shimmer = shimmerPhase().coerceIn(0f, 1f)

                    // Base glass squircle
                    drawRoundRect(
                        brush = badgeSurface,
                        topLeft = Offset.Zero,
                        size = Size(s, s),
                        cornerRadius = CornerRadius(badgeRadius, badgeRadius),
                    )
                    drawRoundRect(
                        brush = innerGloss,
                        topLeft = Offset.Zero,
                        size = Size(s, s),
                        cornerRadius = CornerRadius(badgeRadius, badgeRadius),
                    )

                    // Subtle diagonal light sheen gliding smoothly across the badge
                    if (reveal > 0.35f) {
                        val sheenOffset = (-0.5f + shimmer * 2.0f) * s
                        val sheenBrush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.09f * reveal),
                                Color.Transparent,
                            ),
                            start = Offset(sheenOffset, 0f),
                            end = Offset(sheenOffset + s * 0.55f, s),
                        )
                        drawPath(path = badgeClipPath, brush = sheenBrush)
                    }

                    // Soft monogram inner aura
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF9C86FA).copy(alpha = 0.26f * reveal),
                                Color(0xFFF472B6).copy(alpha = 0.10f * reveal),
                                Color.Transparent,
                            ),
                            center = Offset(cx, cy),
                            radius = s * 0.42f,
                        ),
                        radius = s * 0.42f,
                        center = Offset(cx, cy),
                    )

                    // Crisp interlocking "B" monogram with smooth reveal
                    val monogramStroke = Stroke(
                        width = strokeW,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    )
                    val monogramAlpha = reveal.coerceIn(0f, 1f)
                    if (monogramAlpha > 0.01f) {
                        // Subtle glow halo underneath monogram strokes
                        val glowStroke = Stroke(
                            width = strokeW * 1.65f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        )
                        drawPath(
                            path = lowerPath,
                            color = Color(0xFFF472B6).copy(alpha = 0.16f * monogramAlpha),
                            style = glowStroke,
                        )
                        drawPath(
                            path = upperPath,
                            color = Color(0xFF9C86FA).copy(alpha = 0.18f * monogramAlpha),
                            style = glowStroke,
                        )

                        // Primary crisp strokes
                        drawPath(
                            path = lowerPath,
                            brush = lowerLoopBrush,
                            alpha = monogramAlpha,
                            style = monogramStroke,
                        )
                        drawPath(
                            path = upperPath,
                            brush = upperLoopBrush,
                            alpha = monogramAlpha,
                            style = monogramStroke,
                        )
                        drawPath(
                            path = spinePath,
                            brush = spineBrush,
                            alpha = monogramAlpha,
                            style = monogramStroke,
                        )

                        // Luminous sync node at the heart of the interlocking loops
                        val nodeRadius = strokeW * 0.40f
                        drawCircle(
                            color = Color.White.copy(alpha = 0.92f * monogramAlpha),
                            radius = nodeRadius,
                            center = Offset(s * 0.515f, midY),
                        )
                    }

                    // Precision glass rim stroke
                    val rimWidth = (s * 0.022f).coerceAtLeast(1.dp.toPx())
                    drawRoundRect(
                        brush = rimBrush,
                        topLeft = Offset(rimWidth * 0.5f, rimWidth * 0.5f),
                        size = Size(s - rimWidth, s - rimWidth),
                        cornerRadius = CornerRadius(badgeRadius, badgeRadius),
                        style = Stroke(width = rimWidth),
                    )
                }
            },
    )
}

/**
 * Polished, flagship-grade Bable splash overlay for both cold app open and post-login handoff:
 * - Sculpted luminous Bable monogram with smooth continuous shimmer & radial bloom (zero end-freeze)
 * - Waits seamlessly while auth/profile syncs underneath, then guarantees 1 laid-out content frame
 *   before dissolving directly into the live feed with zero pause, zero jump, and zero blank flash.
 */
@Composable
fun BableLaunchSplashOverlay(
    isContentReady: Boolean = true,
    isPostLogin: Boolean = false,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    val reducedMotion = LocalReducedMotion.current
    val latestContentReady by rememberUpdatedState(isContentReady)

    val curtainAlpha = remember(isPostLogin) { Animatable(if (isPostLogin) 0f else 1f) }
    val logoAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val logoScale = remember { Animatable(if (reducedMotion) 1f else 0.86f) }
    val logoReveal = remember { Animatable(if (reducedMotion) 1f else 0.15f) }
    val titleAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val titleOffsetY = remember { Animatable(if (reducedMotion) 0f else 10f) }
    val auraScale = remember { Animatable(if (reducedMotion) 1f else 0.72f) }
    val shimmerPhase = remember { Animatable(0f) }
    val breathPhase = remember { Animatable(0f) }
    val exitProgress = remember { Animatable(0f) }

    LaunchedEffect(reducedMotion, isPostLogin) {
        if (isPostLogin) {
            curtainAlpha.animateTo(1f, tween(durationMillis = 150, easing = LinearOutSlowInEasing))
        }

        if (reducedMotion) {
            delay(220)
            if (!latestContentReady) {
                withTimeoutOrNull(4500L) {
                    snapshotFlow { latestContentReady }.first { it }
                }
            }
            withFrameNanos { }
            curtainAlpha.animateTo(0f, tween(220, easing = LinearOutSlowInEasing))
            onFinished()
            return@LaunchedEffect
        }

        // Continuous shimmer & subtle ambient breath so the logo is NEVER frozen while syncing
        val shimmerJob = launch {
            shimmerPhase.animateTo(
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1900, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
            )
        }
        val breathJob = launch {
            breathPhase.animateTo(
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            )
        }

        // Phase 1: Poised, fluid emblem & ambient halo bloom
        launch { logoAlpha.animateTo(1f, tween(durationMillis = 360, easing = FastOutSlowInEasing)) }
        launch { logoScale.animateTo(1f, tween(durationMillis = 480, easing = FastOutSlowInEasing)) }
        launch { logoReveal.animateTo(1f, tween(durationMillis = 460, easing = FastOutSlowInEasing)) }
        launch { auraScale.animateTo(1f, tween(durationMillis = 560, easing = FastOutSlowInEasing)) }

        // Phase 2: Crisp wordmark glides in seamlessly right behind the emblem
        launch {
            delay(110)
            launch { titleAlpha.animateTo(1f, tween(durationMillis = 320, easing = LinearOutSlowInEasing)) }
            launch { titleOffsetY.animateTo(0f, tween(durationMillis = 380, easing = FastOutSlowInEasing)) }
        }

        // Hold cleanly for minimum aesthetic reveal, then wait seamlessly until content is ready
        val minDisplayMs = if (isPostLogin) 460L else 640L
        delay(minDisplayMs)
        if (!latestContentReady) {
            // Wait for auth/profile readiness (generous 8s ceiling prevents permanent hang on broken network)
            withTimeoutOrNull(8000L) {
                snapshotFlow { latestContentReady }.first { it }
            }
        }

        // Guarantee at least one frame so the feed / screen underneath finishes its initial layout pass
        withFrameNanos { }

        // Phase 3: Single uninterrupted dissolve straight into the live content (no pause, no jump)
        val liftJob = launch {
            exitProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
            )
        }
        curtainAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        )
        liftJob.join()
        shimmerJob.cancel()
        breathJob.cancel()
        onFinished()
    }

    val primaryGlow = tokens.primary
    val roseGlow = tokens.accentRose

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = curtainAlpha.value
            }
            .background(tokens.background)
            .bableCosmicBackdrop(alphaScale = 1.15f),
        contentAlignment = Alignment.Center,
    ) {
        // Soft radial luminous bloom centered behind the sculpted emblem
        Box(
            modifier = Modifier
                .size(280.dp)
                .drawWithCache {
                    val center = Offset(size.width * 0.5f, size.height * 0.5f)
                    val maxR = size.minDimension * 0.5f
                    val haloBrush = Brush.radialGradient(
                        colors = listOf(
                            primaryGlow.copy(alpha = 0.24f),
                            roseGlow.copy(alpha = 0.11f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = maxR,
                    )
                    onDrawBehind {
                        val scale = auraScale.value * (1f + breathPhase.value * 0.045f) *
                            (1f + exitProgress.value * 0.16f)
                        val haloAlpha = (1f - exitProgress.value * 0.85f).coerceIn(0f, 1f)
                        drawCircle(
                            brush = haloBrush,
                            radius = maxR * scale,
                            center = center,
                            alpha = haloAlpha,
                        )
                    }
                },
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.graphicsLayer {
                val exit = exitProgress.value
                val breath = 1f + breathPhase.value * 0.014f
                val s = logoScale.value * breath * (1f + exit * 0.075f)
                scaleX = s
                scaleY = s
                alpha = (logoAlpha.value * (1f - exit * 1.15f)).coerceIn(0f, 1f)
            },
        ) {
            BableLogoMark(
                size = 92.dp,
                revealProgress = { logoReveal.value },
                shimmerPhase = { shimmerPhase.value },
            )

            Spacer(Modifier.height(18.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.graphicsLayer {
                    alpha = titleAlpha.value
                    translationY = titleOffsetY.value * density
                },
            ) {
                Text(
                    text = "Bable",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.03.em,
                    ),
                    color = tokens.textPrimary,
                )
                Text(
                    text = if (isPostLogin) "Syncing your world" else "Sync your life",
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 0.04.em,
                    ),
                    color = tokens.textSecondary,
                )
            }
        }
    }
}
