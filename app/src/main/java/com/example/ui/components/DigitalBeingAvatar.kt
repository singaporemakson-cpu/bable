package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BeingAccessory
import com.example.data.model.BeingExpression
import com.example.data.model.DigitalBeingConfig
import com.example.ui.motion.rememberReducedMotion
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableAmbientAura
import kotlinx.coroutines.delay

enum class PulseRingState {
    NONE,
    UNSEEN,
    SEEN,
}

/**
 * Bable's signature cute 3D-shaded Digital Being avatar renderer.
 * Features pearlescent clay shading, customizable accessories, expressive faces,
 * gentle floating breath animation, restrained personal cosmic atmosphere, and luminous Pulse rings.
 */
@Composable
fun DigitalBeingAvatar(
    being: DigitalBeingConfig,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    ringState: PulseRingState = PulseRingState.NONE,
    showOnlineDot: Boolean = false,
    showAddBadge: Boolean = false,
    animateFloat: Boolean = false,
    interactiveBounce: Boolean = false,
    personalAtmosphere: Boolean = false,
    contentDescription: String? = "Digital being avatar",
    onClick: (() -> Unit)? = null,
) {
    val tokens = BableThemeTokens.colors
    val glow = BableThemeTokens.glow
    val reducedMotion = rememberReducedMotion()
    var bounceTrigger by remember { mutableStateOf(false) }

    LaunchedEffect(bounceTrigger) {
        if (bounceTrigger) {
            delay(180)
            bounceTrigger = false
        }
    }

    val bounceScale by animateFloatAsState(
        targetValue = if (bounceTrigger && !reducedMotion) 1.12f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "being_bounce",
    )

    val floatOffset = if (animateFloat && !reducedMotion) {
        val infiniteTransition = rememberInfiniteTransition(label = "being_idle")
        val offset by infiniteTransition.animateFloat(
            initialValue = -3.2f,
            targetValue = 3.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2300, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "float_y",
        )
        offset
    } else {
        0f
    }

    val ringRotation = if (ringState == PulseRingState.UNSEEN && !reducedMotion) {
        val infiniteTransition = rememberInfiniteTransition(label = "being_ring")
        val rot by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "pulse_ring_rot",
        )
        rot
    } else {
        0f
    }

    val outerSize = if (ringState != PulseRingState.NONE) size + 10.dp else size

    Box(
        modifier = modifier
            .bableAmbientAura(
                active = personalAtmosphere || bounceTrigger,
                color = if (tokens.isDark) being.bodyColor else being.auraColor,
                spread = if (personalAtmosphere) 24.dp else 12.dp,
                alphaMultiplier = if (personalAtmosphere) (if (tokens.isDark) 0.95f else 1.05f) else 0.7f,
            )
            .bableAmbientAura(
                active = ringState == PulseRingState.UNSEEN,
                color = tokens.primary,
                spread = 9.dp,
                alphaMultiplier = 0.65f,
            )
            .size(outerSize)
            .graphicsLayer {
                scaleX = bounceScale
                scaleY = bounceScale
            }
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            )
            .then(
                if (onClick != null || interactiveBounce) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        if (interactiveBounce) bounceTrigger = true
                        onClick?.invoke()
                    }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Animated Luminous Pulse Ring
        if (ringState != PulseRingState.NONE) {
            val ringColors = if (ringState == PulseRingState.UNSEEN) {
                listOf(tokens.primary, tokens.accentRose, tokens.accentSky, tokens.primary)
            } else {
                listOf(tokens.border, tokens.border)
            }
            Canvas(modifier = Modifier.size(outerSize)) {
                val strokeWidth = if (ringState == PulseRingState.UNSEEN) 2.6.dp.toPx() else 1.4.dp.toPx()
                val ringRadius = (this.size.minDimension - strokeWidth) / 2f
                rotate(if (ringState == PulseRingState.UNSEEN) ringRotation else 0f) {
                    if (ringState == PulseRingState.UNSEEN) {
                        // Soft inner luminous bloom around the unseen ring without overpowering the avatar
                        drawCircle(
                            brush = Brush.sweepGradient(
                                ringColors.map { it.copy(alpha = glow.scaledAlpha(0.28f, 0.36f)) },
                            ),
                            radius = ringRadius,
                            style = Stroke(width = strokeWidth * 2.1f, cap = StrokeCap.Round),
                        )
                    }
                    drawCircle(
                        brush = Brush.sweepGradient(ringColors),
                        radius = ringRadius,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                }
            }
        }

        // Soft aura backdrop circle with subtle top-left specular atmosphere
        val backdropColor = if (tokens.isDark) {
            being.bodyColor.copy(alpha = 0.24f)
        } else {
            being.auraColor.copy(alpha = 0.74f)
        }

        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (tokens.isDark) 0.10f else 0.42f),
                            backdropColor,
                            backdropColor.copy(alpha = 0.38f),
                        ),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .size(size)
                    .graphicsLayer { translationY = floatOffset },
            ) {
                drawCuteDigitalBeing(being)
            }
        }

        if (showOnlineDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-1).dp, y = (-1).dp)
                    .bableAmbientAura(
                        active = true,
                        color = glow.onlineGlow,
                        spread = 5.dp,
                        alphaMultiplier = 0.85f,
                    )
                    .size((size * 0.24f).coerceIn(11.dp, 16.dp))
                    .clip(CircleShape)
                    .background(tokens.surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(tokens.onlineDot),
            )
        }

        if (showAddBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 1.dp, y = 1.dp)
                    .bableAmbientAura(
                        active = true,
                        color = glow.createGlow,
                        spread = 6.dp,
                        alphaMultiplier = 0.7f,
                    )
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(tokens.primary)
                    .border(2.dp, tokens.background, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+",
                    color = tokens.onPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

private fun DrawScope.drawCuteDigitalBeing(being: DigitalBeingConfig) {
    val s = minOf(size.width, size.height)
    val cx = size.width * 0.50f
    val cy = size.height * 0.56f
    val bodyRadius = s * 0.34f

    // Soft floating floor shadow
    drawOval(
        color = Color(0x241B1433),
        topLeft = Offset(cx - bodyRadius * 0.68f, cy + bodyRadius * 0.88f),
        size = Size(bodyRadius * 1.36f, bodyRadius * 0.26f),
    )

    // Accessory behind or above body
    when (being.accessory) {
        BeingAccessory.CAT_EARS -> {
            val leftEar = Path().apply {
                moveTo(cx - bodyRadius * 0.78f, cy - bodyRadius * 0.36f)
                quadraticTo(cx - bodyRadius * 0.82f, cy - bodyRadius * 1.12f, cx - bodyRadius * 0.20f, cy - bodyRadius * 0.84f)
                close()
            }
            val rightEar = Path().apply {
                moveTo(cx + bodyRadius * 0.78f, cy - bodyRadius * 0.36f)
                quadraticTo(cx + bodyRadius * 0.82f, cy - bodyRadius * 1.12f, cx + bodyRadius * 0.20f, cy - bodyRadius * 0.84f)
                close()
            }
            drawPath(leftEar, color = being.bodyColor)
            drawPath(rightEar, color = being.bodyColor)
            drawCircle(being.cheekColor.copy(alpha = 0.65f), radius = bodyRadius * 0.16f, center = Offset(cx - bodyRadius * 0.52f, cy - bodyRadius * 0.68f))
            drawCircle(being.cheekColor.copy(alpha = 0.65f), radius = bodyRadius * 0.16f, center = Offset(cx + bodyRadius * 0.52f, cy - bodyRadius * 0.68f))
        }
        BeingAccessory.SPROUT -> {
            val stem = Path().apply {
                moveTo(cx, cy - bodyRadius * 0.90f)
                quadraticTo(cx - bodyRadius * 0.06f, cy - bodyRadius * 1.24f, cx + bodyRadius * 0.04f, cy - bodyRadius * 1.36f)
            }
            drawPath(stem, color = Color(0xFF56B88D), style = Stroke(width = s * 0.042f, cap = StrokeCap.Round))
            drawOval(
                color = Color(0xFF72D4A6),
                topLeft = Offset(cx + bodyRadius * 0.02f, cy - bodyRadius * 1.44f),
                size = Size(bodyRadius * 0.44f, bodyRadius * 0.24f),
            )
            drawOval(
                color = Color(0xFF56B88D),
                topLeft = Offset(cx - bodyRadius * 0.40f, cy - bodyRadius * 1.34f),
                size = Size(bodyRadius * 0.36f, bodyRadius * 0.20f),
            )
        }
        BeingAccessory.ANTENNA -> {
            drawLine(
                color = Color.White.copy(alpha = 0.85f),
                start = Offset(cx, cy - bodyRadius * 0.90f),
                end = Offset(cx, cy - bodyRadius * 1.30f),
                strokeWidth = s * 0.042f,
                cap = StrokeCap.Round,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, being.auraColor, being.bodyColor),
                    center = Offset(cx - bodyRadius * 0.06f, cy - bodyRadius * 1.38f),
                    radius = bodyRadius * 0.26f,
                ),
                radius = bodyRadius * 0.19f,
                center = Offset(cx, cy - bodyRadius * 1.35f),
            )
        }
        BeingAccessory.CROWN -> {
            val crown = Path().apply {
                moveTo(cx - bodyRadius * 0.42f, cy - bodyRadius * 0.86f)
                lineTo(cx - bodyRadius * 0.36f, cy - bodyRadius * 1.26f)
                lineTo(cx - bodyRadius * 0.12f, cy - bodyRadius * 1.06f)
                lineTo(cx, cy - bodyRadius * 1.34f)
                lineTo(cx + bodyRadius * 0.12f, cy - bodyRadius * 1.06f)
                lineTo(cx + bodyRadius * 0.36f, cy - bodyRadius * 1.26f)
                lineTo(cx + bodyRadius * 0.42f, cy - bodyRadius * 0.86f)
                close()
            }
            drawPath(
                crown,
                brush = Brush.linearGradient(listOf(Color(0xFFFFE599), Color(0xFFF3B75E))),
            )
        }
        BeingAccessory.HALO -> {
            drawOval(
                brush = Brush.linearGradient(listOf(Color(0xFFFFF8E1), Color(0xFFE7D8FF))),
                topLeft = Offset(cx - bodyRadius * 0.56f, cy - bodyRadius * 1.32f),
                size = Size(bodyRadius * 1.12f, bodyRadius * 0.28f),
                style = Stroke(width = s * 0.048f),
            )
        }
        BeingAccessory.NONE -> Unit
    }

    // Main 3D-lit rounded orb body
    val lightTint = Color(
        red = (being.bodyColor.red + (1f - being.bodyColor.red) * 0.46f).coerceIn(0f, 1f),
        green = (being.bodyColor.green + (1f - being.bodyColor.green) * 0.46f).coerceIn(0f, 1f),
        blue = (being.bodyColor.blue + (1f - being.bodyColor.blue) * 0.46f).coerceIn(0f, 1f),
    )
    val deepTint = Color(
        red = (being.bodyColor.red * 0.74f).coerceIn(0f, 1f),
        green = (being.bodyColor.green * 0.72f).coerceIn(0f, 1f),
        blue = (being.bodyColor.blue * 0.80f).coerceIn(0f, 1f),
    )

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(lightTint, being.bodyColor, deepTint),
            center = Offset(cx - bodyRadius * 0.32f, cy - bodyRadius * 0.34f),
            radius = bodyRadius * 1.38f,
        ),
        radius = bodyRadius,
        center = Offset(cx, cy),
    )

    // Soft clay specular sheen
    drawOval(
        color = Color.White.copy(alpha = 0.44f),
        topLeft = Offset(cx - bodyRadius * 0.54f, cy - bodyRadius * 0.72f),
        size = Size(bodyRadius * 0.54f, bodyRadius * 0.26f),
    )

    // Soft warm rosy cheeks
    val cheekY = cy + bodyRadius * 0.14f
    drawOval(
        color = being.cheekColor.copy(alpha = 0.55f),
        topLeft = Offset(cx - bodyRadius * 0.62f, cheekY),
        size = Size(bodyRadius * 0.28f, bodyRadius * 0.16f),
    )
    drawOval(
        color = being.cheekColor.copy(alpha = 0.55f),
        topLeft = Offset(cx + bodyRadius * 0.34f, cheekY),
        size = Size(bodyRadius * 0.28f, bodyRadius * 0.16f),
    )

    // Expressive eyes & mouth
    val ink = Color(0xFF1E1A30)
    val eyeY = cy - bodyRadius * 0.04f
    val leftEyeX = cx - bodyRadius * 0.30f
    val rightEyeX = cx + bodyRadius * 0.30f
    val eyeR = bodyRadius * 0.125f

    when (being.expression) {
        BeingExpression.HAPPY -> {
            drawCircle(ink, radius = eyeR, center = Offset(leftEyeX, eyeY))
            drawCircle(ink, radius = eyeR, center = Offset(rightEyeX, eyeY))
            drawCircle(Color.White, radius = eyeR * 0.38f, center = Offset(leftEyeX - eyeR * 0.28f, eyeY - eyeR * 0.28f))
            drawCircle(Color.White, radius = eyeR * 0.38f, center = Offset(rightEyeX - eyeR * 0.28f, eyeY - eyeR * 0.28f))
        }
        BeingExpression.WINK -> {
            drawCircle(ink, radius = eyeR, center = Offset(leftEyeX, eyeY))
            drawCircle(Color.White, radius = eyeR * 0.38f, center = Offset(leftEyeX - eyeR * 0.28f, eyeY - eyeR * 0.28f))
            val winkArc = Path().apply {
                moveTo(rightEyeX - eyeR * 1.0f, eyeY)
                quadraticTo(rightEyeX, eyeY - eyeR * 1.15f, rightEyeX + eyeR * 1.0f, eyeY)
            }
            drawPath(winkArc, color = ink, style = Stroke(width = s * 0.036f, cap = StrokeCap.Round))
        }
        BeingExpression.COZY -> {
            val leftArc = Path().apply {
                moveTo(leftEyeX - eyeR * 1.0f, eyeY + eyeR * 0.2f)
                quadraticTo(leftEyeX, eyeY - eyeR * 0.9f, leftEyeX + eyeR * 1.0f, eyeY + eyeR * 0.2f)
            }
            val rightArc = Path().apply {
                moveTo(rightEyeX - eyeR * 1.0f, eyeY + eyeR * 0.2f)
                quadraticTo(rightEyeX, eyeY - eyeR * 0.9f, rightEyeX + eyeR * 1.0f, eyeY + eyeR * 0.2f)
            }
            drawPath(leftArc, color = ink, style = Stroke(width = s * 0.038f, cap = StrokeCap.Round))
            drawPath(rightArc, color = ink, style = Stroke(width = s * 0.038f, cap = StrokeCap.Round))
        }
        BeingExpression.DREAMY -> {
            drawOval(ink, Offset(leftEyeX - eyeR, eyeY - eyeR * 0.7f), Size(eyeR * 2f, eyeR * 1.5f))
            drawOval(ink, Offset(rightEyeX - eyeR, eyeY - eyeR * 0.7f), Size(eyeR * 2f, eyeR * 1.5f))
            drawCircle(Color(0xFFE7DEFF), radius = eyeR * 0.42f, center = Offset(leftEyeX - eyeR * 0.2f, eyeY - eyeR * 0.18f))
            drawCircle(Color(0xFFE7DEFF), radius = eyeR * 0.42f, center = Offset(rightEyeX - eyeR * 0.2f, eyeY - eyeR * 0.18f))
        }
        BeingExpression.STARRY -> {
            drawCircle(ink, radius = eyeR * 1.12f, center = Offset(leftEyeX, eyeY))
            drawCircle(ink, radius = eyeR * 1.12f, center = Offset(rightEyeX, eyeY))
            drawCircle(Color(0xFFFFF3B0), radius = eyeR * 0.50f, center = Offset(leftEyeX - eyeR * 0.18f, eyeY - eyeR * 0.22f))
            drawCircle(Color(0xFFFFF3B0), radius = eyeR * 0.50f, center = Offset(rightEyeX - eyeR * 0.18f, eyeY - eyeR * 0.22f))
            drawCircle(Color.White, radius = eyeR * 0.22f, center = Offset(leftEyeX + eyeR * 0.30f, eyeY + eyeR * 0.28f))
            drawCircle(Color.White, radius = eyeR * 0.22f, center = Offset(rightEyeX + eyeR * 0.30f, eyeY + eyeR * 0.28f))
        }
    }

    // Sweet subtle smile
    val smile = Path().apply {
        moveTo(cx - bodyRadius * 0.13f, cy + bodyRadius * 0.16f)
        quadraticTo(cx, cy + bodyRadius * 0.29f, cx + bodyRadius * 0.13f, cy + bodyRadius * 0.16f)
    }
    drawPath(
        smile,
        color = ink,
        style = Stroke(width = s * 0.032f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}
