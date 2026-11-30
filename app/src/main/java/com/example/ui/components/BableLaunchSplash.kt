package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BeingAccessory
import com.example.data.model.BeingExpression
import com.example.data.model.DigitalBeingConfig
import com.example.ui.motion.LocalReducedMotion
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableCosmicBackdrop
import com.example.ui.theme.rememberLuminousTextBrush
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Fluid 120fps app-opening splash animation featuring Bable's pearlescent Digital Being:
 * - Elastic entrance pop + expanding cosmic aura ring + twinkling sparkles
 * - Playful mid-launch wink -> starry-eyed smile
 * - Continuous gentle living breath if auth/feed is still syncing (zero end-freeze!)
 * - Soft GPU cross-dissolve + subtle lift straight into the already-rendered content
 */
@Composable
fun BableLaunchSplashOverlay(
    isContentReady: Boolean = true,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    val glow = BableThemeTokens.glow
    val reducedMotion = LocalReducedMotion.current
    val brandBrush = rememberLuminousTextBrush(accent = tokens.primary)
    val latestContentReady by rememberUpdatedState(isContentReady)

    // Pure Animatable state read inside graphicsLayer / drawWithCache -> silky 120fps, zero frame pauses
    val beingScaleX = remember { Animatable(if (reducedMotion) 1f else 0.42f) }
    val beingScaleY = remember { Animatable(if (reducedMotion) 1f else 0.42f) }
    val beingOffsetY = remember { Animatable(if (reducedMotion) 0f else 44f) }
    val beingAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }

    // Continuous subtle breath so the mascot & aura stay gracefully alive until fade-out completes
    val breathPhase = remember { Animatable(0f) }

    val ringProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val sparkleProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val titleAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val titleOffsetY = remember { Animatable(if (reducedMotion) 0f else 22f) }
    val taglineAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }

    val curtainAlpha = remember { Animatable(1f) }
    val curtainScale = remember { Animatable(1f) }

    // Cute expression choreography: HAPPY -> playful WINK -> STARRY!
    var expression by remember { mutableStateOf(BeingExpression.HAPPY) }

    val splashBeing = remember(expression) {
        DigitalBeingConfig(
            bodyColorHex = 0xFF9C86FAL,
            auraColorHex = 0xFFE1D8FFL,
            cheekColorHex = 0xFFFF9FB8L,
            accessory = BeingAccessory.HALO,
            expression = expression,
            moodLabel = "Syncing",
        )
    }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            delay(260)
            if (!latestContentReady) {
                withTimeoutOrNull(900L) {
                    snapshotFlow { latestContentReady }.first { it }
                }
            }
            curtainAlpha.animateTo(0f, tween(220, easing = LinearOutSlowInEasing))
            onFinished()
            return@LaunchedEffect
        }

        // Start a continuous, ultra-soft living breath loop so there is NEVER a frozen frame
        val breathJob = launch {
            delay(360)
            breathPhase.animateTo(
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            )
        }

        // Phase 1: Elastic squash-and-stretch entrance pop
        launch { beingAlpha.animateTo(1f, tween(170, easing = LinearOutSlowInEasing)) }
        launch {
            beingOffsetY.animateTo(
                targetValue = -5f,
                animationSpec = spring(dampingRatio = 0.60f, stiffness = 360f),
            )
            beingOffsetY.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 280f),
            )
        }
        launch {
            beingScaleX.animateTo(0.91f, tween(100, easing = FastOutSlowInEasing))
            beingScaleX.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(dampingRatio = 0.54f, stiffness = 380f),
            )
        }
        launch {
            beingScaleY.animateTo(1.10f, tween(100, easing = FastOutSlowInEasing))
            beingScaleY.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(dampingRatio = 0.54f, stiffness = 380f),
            )
        }

        // Expanding pastel cosmic aura + twinkling 4-point sparkles
        launch {
            delay(60)
            ringProgress.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
        }
        launch {
            delay(150)
            sparkleProgress.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 290f))
        }

        // Phase 2: Playful wink -> starry-eyed smile
        launch {
            delay(300)
            expression = BeingExpression.WINK
            beingScaleX.animateTo(1.05f, tween(85, easing = FastOutSlowInEasing))
            beingScaleX.animateTo(1.0f, spring(dampingRatio = 0.66f, stiffness = 420f))
            delay(210)
            expression = BeingExpression.STARRY
        }

        // Phase 3: Kinetic "Bable" wordmark & tagline reveal
        launch {
            delay(200)
            launch { titleAlpha.animateTo(1f, tween(250, easing = LinearOutSlowInEasing)) }
            launch {
                titleOffsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.84f, stiffness = 360f),
                )
            }
            delay(130)
            taglineAlpha.animateTo(1f, tween(240, easing = LinearOutSlowInEasing))
        }

        // Wait just enough for the entrance choreography to land, then hold gently (breathing)
        // ONLY if the underlying screen is still finishing auth/bootstrap (capped safely at 1.8s extra)
        delay(740)
        if (!latestContentReady) {
            withTimeoutOrNull(1800L) {
                snapshotFlow { latestContentReady }.first { it }
            }
        }

        // Phase 4: Seamless GPU cross-dissolve directly into the rendered content (no pause, no snap)
        val scaleLiftJob = launch {
            curtainScale.animateTo(1.035f, tween(340, easing = LinearOutSlowInEasing))
        }
        curtainAlpha.animateTo(0f, tween(340, easing = LinearOutSlowInEasing))
        scaleLiftJob.join()
        breathJob.cancel()
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = curtainAlpha.value
                scaleX = curtainScale.value
                scaleY = curtainScale.value
            }
            .background(tokens.background)
            .bableCosmicBackdrop(alphaScale = 1.25f),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Hero Digital Being stage with expanding halo ring + twinkling 4-point sparkles
            Box(
                modifier = Modifier.size(188.dp),
                contentAlignment = Alignment.Center,
            ) {
                val primaryRing = tokens.primary
                val roseSparkle = tokens.accentRose
                val skySparkle = tokens.accentSky
                val haloGlow = glow.ambientPrimary

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val cx = size.width * 0.5f
                            val cy = size.height * 0.5f
                            val maxRadius = size.minDimension * 0.48f
                            val radialAura = Brush.radialGradient(
                                colors = listOf(
                                    haloGlow.copy(alpha = 0.28f),
                                    roseSparkle.copy(alpha = 0.10f),
                                    Color.Transparent,
                                ),
                                center = Offset(cx, cy),
                                radius = maxRadius,
                            )
                            val sparkleSpecs = listOf(
                                Triple(-132.0, 0.72f, roseSparkle),
                                Triple(-42.0, 0.78f, primaryRing),
                                Triple(24.0, 0.74f, skySparkle),
                                Triple(148.0, 0.70f, Color(0xFFFFD87D)),
                                Triple(-86.0, 0.84f, Color.White),
                            )
                            val sparklePath = Path()
                            onDrawBehind {
                                val rp = ringProgress.value
                                val sp = sparkleProgress.value
                                val breath = breathPhase.value
                                // Soft living background aura (subtly pulses while waiting/fading)
                                val auraBreathFactor = 1f + breath * 0.055f
                                drawCircle(
                                    brush = radialAura,
                                    radius = maxRadius * (0.45f + 0.55f * rp) * auraBreathFactor,
                                    center = Offset(cx, cy),
                                    alpha = ((0.35f + 0.65f * rp) * (0.90f + 0.10f * breath)).coerceIn(0f, 1f),
                                )
                                // Delicate expanding ripple ring
                                if (rp > 0.02f && rp < 0.99f) {
                                    drawCircle(
                                        color = primaryRing.copy(alpha = ((1f - rp) * 0.42f).coerceIn(0f, 1f)),
                                        radius = maxRadius * (0.42f + 0.56f * rp),
                                        center = Offset(cx, cy),
                                        style = Stroke(width = 2.dp.toPx()),
                                    )
                                }
                                // 5 cute 4-point twinkling sparkles gently drifting while alive
                                if (sp > 0.02f) {
                                    sparkleSpecs.forEachIndexed { idx, (angleDeg, distFactor, color) ->
                                        val driftDeg = if (idx % 2 == 0) breath * 4.5 else -breath * 3.5
                                        val rad = (angleDeg + (1f - sp) * 18.0 + driftDeg) * PI / 180.0
                                        val dist = maxRadius * distFactor * (0.45f + 0.55f * sp)
                                        val sx = cx + (cos(rad) * dist).toFloat()
                                        val sy = cy + (sin(rad) * dist).toFloat()
                                        val twinkle = if (idx % 2 == 0) 0.90f + 0.16f * breath else 1.04f - 0.14f * breath
                                        val starSize = (if (idx % 2 == 0) 8.5.dp.toPx() else 6.dp.toPx()) *
                                            sp.coerceIn(0f, 1.1f) * twinkle
                                        val inner = starSize * 0.28f
                                        sparklePath.reset()
                                        sparklePath.moveTo(sx, sy - starSize)
                                        sparklePath.lineTo(sx + inner, sy - inner)
                                        sparklePath.lineTo(sx + starSize, sy)
                                        sparklePath.lineTo(sx + inner, sy + inner)
                                        sparklePath.lineTo(sx, sy + starSize)
                                        sparklePath.lineTo(sx - inner, sy + inner)
                                        sparklePath.lineTo(sx - starSize, sy)
                                        sparklePath.lineTo(sx - inner, sy - inner)
                                        sparklePath.close()
                                        drawPath(
                                            path = sparklePath,
                                            color = color.copy(alpha = (0.85f * sp).coerceIn(0f, 0.92f)),
                                        )
                                    }
                                }
                            }
                        },
                )

                // Cute 3D Pearlescent Digital Being with elastic entrance + continuous gentle float
                Box(
                    modifier = Modifier.graphicsLayer {
                        val breath = breathPhase.value
                        val breathScale = 1f + breath * 0.018f
                        alpha = beingAlpha.value
                        scaleX = beingScaleX.value * breathScale
                        scaleY = beingScaleY.value * breathScale
                        translationY = (beingOffsetY.value - breath * 3.5f) * density
                    },
                ) {
                    DigitalBeingAvatar(
                        being = splashBeing,
                        size = 104.dp,
                        animateFloat = false,
                        personalAtmosphere = false,
                        contentDescription = "Bable Digital Being launch mascot",
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Kinetic "Bable" wordmark
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.graphicsLayer {
                    alpha = titleAlpha.value
                    translationY = titleOffsetY.value * density
                },
            ) {
                Text(
                    text = "Bable",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.Bold,
                        brush = brandBrush,
                    ),
                )
            }

            Spacer(Modifier.height(4.dp))

            // Soft "Sync your life" tagline with luminous sync dot
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.graphicsLayer {
                    alpha = taglineAlpha.value
                },
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(tokens.accentMint),
                )
                Text(
                    text = "Sync your life",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.textSecondary,
                )
            }
        }
    }
}
