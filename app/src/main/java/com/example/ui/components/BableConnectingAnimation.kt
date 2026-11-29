package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.motion.rememberReducedMotion
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableCosmicBackdrop
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Minimal, precision-engineered "Connecting..." orbital animation inspired by GitHub / SpaceX.
 * 100% GPU-friendly drawWithCache: crisp orbital track, sweeping telemetry arc, and orbiting node.
 */
@Composable
fun BableConnectingOrbitalIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    accentColor: Color = BableThemeTokens.colors.primary,
) {
    val tokens = BableThemeTokens.colors
    val reducedMotion = rememberReducedMotion()
    val infinite = rememberInfiniteTransition(label = "bable_connecting_orbit")

    val orbitAngleState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1550, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbit_angle",
    )
    val signalPulseState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1550, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "signal_pulse",
    )

    val trackColor = tokens.border.copy(alpha = if (tokens.isDark) 0.55f else 0.72f)
    val coreColor = accentColor

    Box(
        modifier = modifier
            .size(size)
            .drawWithCache {
                val strokeWidth = (this.size.minDimension * 0.055f).coerceAtLeast(1.8f)
                val sweepStroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                val trackStroke = Stroke(width = strokeWidth * 0.72f)
                val radius = this.size.minDimension * 0.40f
                val center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
                val arcTopLeft = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(radius * 2f, radius * 2f)

                val sweepBrush = Brush.sweepGradient(
                    0.0f to Color.Transparent,
                    0.55f to coreColor.copy(alpha = 0.18f),
                    0.85f to coreColor.copy(alpha = 0.85f),
                    1.0f to coreColor,
                    center = center,
                )

                onDrawBehind {
                    val angle = if (reducedMotion) 45f else orbitAngleState.value
                    val pulse = if (reducedMotion) 0.35f else signalPulseState.value

                    // Subtle expanding radar ping from center node
                    val pingRadius = radius * (0.26f + pulse * 0.70f)
                    val pingAlpha = (1f - pulse) * 0.24f
                    if (pingAlpha > 0.01f) {
                        drawCircle(
                            color = coreColor.copy(alpha = pingAlpha),
                            radius = pingRadius,
                            center = center,
                            style = Stroke(width = strokeWidth * 0.65f),
                        )
                    }

                    // Crisp thin orbital ring
                    drawCircle(
                        color = trackColor,
                        radius = radius,
                        center = center,
                        style = trackStroke,
                    )

                    // Sweeping telemetry arc
                    drawArc(
                        brush = sweepBrush,
                        startAngle = angle - 115f,
                        sweepAngle = 115f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = sweepStroke,
                    )

                    // Orbiting satellite dot
                    val rad = (angle * PI / 180.0).toFloat()
                    val nodeCenter = Offset(
                        x = center.x + cos(rad) * radius,
                        y = center.y + sin(rad) * radius,
                    )
                    drawCircle(
                        color = coreColor.copy(alpha = 0.28f),
                        radius = strokeWidth * 2.4f,
                        center = nodeCenter,
                    )
                    drawCircle(
                        color = coreColor,
                        radius = strokeWidth * 1.15f,
                        center = nodeCenter,
                    )

                    // Calm central core dot
                    drawCircle(
                        color = coreColor.copy(alpha = 0.18f),
                        radius = radius * 0.28f,
                        center = center,
                    )
                    drawCircle(
                        color = coreColor,
                        radius = radius * 0.13f,
                        center = center,
                    )
                }
            },
    )
}

/**
 * Full-screen sleek minimal "Connecting" state used during session bootstrap and cloud sync.
 */
@Composable
fun BableConnectingScreen(
    title: String = "Connecting to Bable",
    subtitle: String = "Establishing secure session",
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.background)
            .bableCosmicBackdrop(alphaScale = 0.85f)
            .testTag("bable_connecting_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(horizontal = 32.dp),
        ) {
            BableConnectingOrbitalIndicator(
                size = 64.dp,
                accentColor = tokens.primary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = tokens.textPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
            )
        }
    }
}

/**
 * Compact, non-intrusive "Connecting..." pill shown cleanly during silent auto-sign-in or
 * active Google authentication on the Auth screen.
 */
@Composable
fun BableConnectingStatusPill(
    visible: Boolean,
    label: String,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + expandVertically(tween(180)),
        exit = fadeOut(tween(150)) + shrinkVertically(tween(150)),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(BableRadii.pill))
                .background(tokens.surfaceElevated)
                .border(1.dp, tokens.primary.copy(alpha = 0.30f), RoundedCornerShape(BableRadii.pill))
                .padding(horizontal = 14.dp, vertical = 9.dp)
                .testTag("silent_connecting_pill"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BableConnectingOrbitalIndicator(
                size = 24.dp,
                accentColor = tokens.primary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = tokens.textPrimary,
            )
        }
    }
}
