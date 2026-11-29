package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.launch

/**
 * Cute, iOS-smooth 120fps app-opening splash animation featuring Bable's pearlescent Digital Being:
 * - Elastic squash-and-stretch entrance pop
 * - Soft expanding cosmic aura ring + 5 twinkling pastel sparkles
 * - Playful mid-launch wink -> starry-eyed smile
 * - Silky kinetic "Bable" + "Sync your life" reveal
 * - Seamless GPU scale-and-fade curtain lift straight into Auth or Home
 */
@Composable
fun BableLaunchSplashOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    val glow = BableThemeTokens.glow
    val reducedMotion = LocalReducedMotion.current
    val brandBrush = rememberLuminousTextBrush(accent = tokens.primary)

    // Pure Animatable state read inside graphicsLayer / drawWithCache -> silky 120fps, minimal recompositions
    val beingScaleX = remember { Animatable(if (reducedMotion) 1f else 0.35f) }
    val beingScaleY = remember { Animatable(if (reducedMotion) 1f else 0.35f) }
    val beingOffsetY = remember { Animatable(if (reducedMotion) 0f else 56f) }
    val beingAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }

    val ringProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val sparkleProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val titleAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val titleOffsetY = remember { Animatable(if (reducedMotion) 0f else 26f) }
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
            delay(420)
            curtainAlpha.animateTo(0f, tween(180))
            onFinished()
            return@LaunchedEffect
        }

        // Phase 1: Adorable elastic squash-and-stretch pop-in
        launch { beingAlpha.animateTo(1f, tween(180, easing = LinearOutSlowInEasing)) }
        launch {
            beingOffsetY.animateTo(
                targetValue = -6f,
                animationSpec = spring(dampingRatio = 0.56f, stiffness = 340f),
            )
            beingOffsetY.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
            )
        }
        launch {
            // Brief cute vertical stretch on jump, then settle with soft bounce
            beingScaleX.animateTo(0.90f, tween(110, easing = FastOutSlowInEasing))
            beingScaleX.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(dampingRatio = 0.48f, stiffness = 360f),
            )
        }
        launch {
            beingScaleY.animateTo(1.12f, tween(110, easing = FastOutSlowInEasing))
            beingScaleY.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(dampingRatio = 0.48f, stiffness = 360f),
            )
        }

        // Expanding luminous pastel cosmic halo + cute twinkling sparkles
        launch {
            delay(80)
            ringProgress.animateTo(1f, tween(680, easing = FastOutSlowInEasing))
        }
        launch {
            delay(180)
            sparkleProgress.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 280f))
        }

        // Phase 2: Playful cute wink -> starry-eyed sparkle
        launch {
            delay(360)
            expression = BeingExpression.WINK
            // Tiny happy hop on wink
            beingScaleX.animateTo(1.06f, tween(90))
            beingScaleX.animateTo(1.0f, spring(dampingRatio = 0.6f, stiffness = 420f))
            delay(260)
            expression = BeingExpression.STARRY
        }

        // Phase 3: Silky kinetic Bable wordmark & tagline glide-in
        launch {
            delay(260)
            launch { titleAlpha.animateTo(1f, tween(280, easing = LinearOutSlowInEasing)) }
            launch {
                titleOffsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f),
                )
            }
            delay(160)
            taglineAlpha.animateTo(1f, tween(280, easing = LinearOutSlowInEasing))
        }

        // Phase 4: Seamless iOS-style curtain scale-lift reveal
        delay(1180)
        launch {
            curtainScale.animateTo(1.055f, tween(280, easing = FastOutSlowInEasing))
        }
        curtainAlpha.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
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
                // Soft expanding pastel cosmic aura ring (cached colors, pure draw-phase animation)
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
                                // Breathing background aura
                                drawCircle(
                                    brush = radialAura,
                                    radius = maxRadius * (0.45f + 0.55f * rp),
                                    center = Offset(cx, cy),
                                    alpha = (0.35f + 0.65f * rp).coerceIn(0f, 1f),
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
                                // 5 cute 4-point twinkling sparkles orbiting outward
                                if (sp > 0.02f) {
                                    sparkleSpecs.forEachIndexed { idx, (angleDeg, distFactor, color) ->
                                        val rad = (angleDeg + (1f - sp) * 18.0) * PI / 180.0
                                        val dist = maxRadius * distFactor * (0.45f + 0.55f * sp)
                                        val sx = cx + (cos(rad) * dist).toFloat()
                                        val sy = cy + (sin(rad) * dist).toFloat()
                                        val starSize = (if (idx % 2 == 0) 8.5.dp.toPx() else 6.dp.toPx()) * sp.coerceIn(0f, 1.1f)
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

                // Cute 3D Pearlescent Digital Being with elastic GPU squash-and-stretch
                Box(
                    modifier = Modifier.graphicsLayer {
                        alpha = beingAlpha.value
                        scaleX = beingScaleX.value
                        scaleY = beingScaleY.value
                        translationY = beingOffsetY.value * density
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

            // Soft "Sync your life" tagline with cute luminous sync dot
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
