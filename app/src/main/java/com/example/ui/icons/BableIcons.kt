package com.example.ui.icons

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.motion.rememberReducedMotion
import com.example.ui.theme.BableThemeTokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Coherent cute, futuristic, dimensional icon system for Bable.
 * Every icon shares soft rounded clay-like geometry, specular top-left highlights,
 * subtle bottom-right depth shading, contextual living illumination, and spring selection animations.
 */
enum class BableIconType {
    HOME,
    DISCOVER,
    CREATE,
    MESSAGES,
    MY_BEING,
    NOTIFICATIONS,
    SEARCH,
    LIKE,
    COMMENT,
    SHARE,
    SAVE,
    SETTINGS,
    CAMERA,
    FOLLOW,
    CLOSE,
    BACK,
    MORE_OPTIONS,
    SEND,
    MIC,
    PLAY,
    PAUSE,
    LINK_HEART,
    SPARKLE,
}

@Composable
fun BableDimensionalIcon(
    type: BableIconType,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    selected: Boolean = false,
    accentColor: Color? = null,
    luminousHint: Boolean = false,
    glowMultiplier: Float = 1f,
    animated: Boolean = type in setOf(
        BableIconType.HOME,
        BableIconType.DISCOVER,
        BableIconType.CREATE,
        BableIconType.MESSAGES,
        BableIconType.MY_BEING,
        BableIconType.LIKE,
        BableIconType.SAVE,
        BableIconType.NOTIFICATIONS,
        BableIconType.FOLLOW,
    ),
    contentDescription: String? = null,
) {
    val tokens = BableThemeTokens.colors
    val glow = BableThemeTokens.glow
    val reducedMotion = rememberReducedMotion()
    val activeTint = accentColor ?: when (type) {
        BableIconType.DISCOVER -> tokens.primary
        BableIconType.LIKE -> tokens.accentRose
        else -> tokens.primary
    }
    val inactiveBase = if (tokens.isDark) Color(0xFF47445E) else Color(0xFFDAD5EC)
    val inactiveStroke = tokens.iconInactive

    val targetFill = if (selected) activeTint else inactiveBase
    val targetStroke = if (selected) activeTint else inactiveStroke
    val targetScale = if (selected && !reducedMotion) 1.09f else 1.0f
    val targetTilt = if (selected && !reducedMotion) {
        when (type) {
            BableIconType.LIKE -> -5f
            BableIconType.DISCOVER, BableIconType.SETTINGS -> 8f
            BableIconType.CREATE -> 4f
            BableIconType.SAVE -> -4f
            else -> 0f
        }
    } else {
        0f
    }

    // Contextual glow strength tailored to each icon's role
    val baseGlowTarget = when {
        type == BableIconType.CREATE && selected -> if (tokens.isDark) 0.42f else 0.30f
        type == BableIconType.LIKE && selected -> if (tokens.isDark) 0.38f else 0.28f
        selected -> if (tokens.isDark) 0.30f else 0.21f
        luminousHint -> if (tokens.isDark) 0.24f else 0.16f
        else -> 0f
    }
    val targetGlowAlpha = glow.scaledAlpha(baseGlowTarget * glowMultiplier, maxAlpha = 0.48f)

    val primaryFill: Color
    val detailStroke: Color
    val scale: Float
    val tiltDegrees: Float
    val glowAlpha: Float

    if (animated && !reducedMotion) {
        primaryFill = animateColorAsState(
            targetValue = targetFill,
            label = "icon_fill_${type.name}",
        ).value
        detailStroke = animateColorAsState(
            targetValue = targetStroke,
            label = "icon_stroke_${type.name}",
        ).value
        scale = animateFloatAsState(
            targetValue = targetScale,
            animationSpec = spring(
                dampingRatio = 0.58f,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "icon_scale_${type.name}",
        ).value
        tiltDegrees = animateFloatAsState(
            targetValue = targetTilt,
            animationSpec = spring(
                dampingRatio = 0.60f,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "icon_tilt_${type.name}",
        ).value
        glowAlpha = animateFloatAsState(
            targetValue = targetGlowAlpha,
            animationSpec = spring(stiffness = Spring.StiffnessLow),
            label = "icon_glow_${type.name}",
        ).value
    } else {
        primaryFill = targetFill
        detailStroke = targetStroke
        scale = targetScale
        tiltDegrees = targetTilt
        glowAlpha = targetGlowAlpha
    }

    val contextualGlowTint = when {
        accentColor != null -> accentColor
        type == BableIconType.DISCOVER -> glow.discoverGlow
        type == BableIconType.CREATE -> glow.createGlow
        type == BableIconType.NOTIFICATIONS && luminousHint -> glow.notificationGlow
        type == BableIconType.LIKE -> glow.heartGlow
        else -> glow.selectedGlow
    }

    val highlightColor = Color.White.copy(alpha = if (tokens.isDark) 0.42f else 0.72f)
    val deepShadeColor = Color.Black.copy(alpha = if (tokens.isDark) 0.36f else 0.14f)
    val glowColor = contextualGlowTint.copy(alpha = glowAlpha)
    val innerCutout = if (selected) tokens.onPrimary else tokens.surface

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = tiltDegrees
            }
            .then(
                if (contentDescription != null) {
                    Modifier.semantics {
                        this.contentDescription = contentDescription
                        this.role = Role.Image
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        val w = this.size.width
        val h = this.size.height
        val s = minOf(w, h)

        if (glowAlpha > 0.01f && type in setOf(
                BableIconType.HOME,
                BableIconType.DISCOVER,
                BableIconType.CREATE,
                BableIconType.MESSAGES,
                BableIconType.MY_BEING,
                BableIconType.LIKE,
                BableIconType.SAVE,
                BableIconType.NOTIFICATIONS,
                BableIconType.SEARCH,
                BableIconType.SPARKLE,
                BableIconType.LINK_HEART,
            )
        ) {
            // Soft outer atmospheric bloom + crisp inner light
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowColor,
                        glowColor.copy(alpha = glowAlpha * 0.42f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.5f, h * 0.52f),
                    radius = s * 0.80f,
                ),
                radius = s * 0.80f,
                center = Offset(w * 0.5f, h * 0.52f),
            )
        }

        val dimensionalBrush = Brush.linearGradient(
            colors = listOf(
                blendLight(primaryFill, if (selected) 0.34f else 0.18f),
                primaryFill,
                blendDark(primaryFill, if (selected) 0.16f else 0.12f),
            ),
            start = Offset(w * 0.14f, h * 0.08f),
            end = Offset(w * 0.88f, h * 0.92f),
        )

        when (type) {
            BableIconType.HOME -> drawHomeIcon(s, dimensionalBrush, highlightColor, deepShadeColor, innerCutout, selected, detailStroke)
            BableIconType.DISCOVER -> drawDiscoverIcon(s, dimensionalBrush, highlightColor, deepShadeColor, innerCutout, selected, detailStroke)
            BableIconType.CREATE -> drawCreateIcon(s, dimensionalBrush, highlightColor, deepShadeColor, innerCutout)
            BableIconType.MESSAGES -> drawMessagesIcon(s, dimensionalBrush, highlightColor, deepShadeColor, innerCutout, selected, detailStroke)
            BableIconType.MY_BEING -> drawMyBeingIcon(s, dimensionalBrush, highlightColor, deepShadeColor, innerCutout, selected, detailStroke)
            BableIconType.NOTIFICATIONS -> drawNotificationsIcon(s, dimensionalBrush, highlightColor, deepShadeColor, detailStroke, selected)
            BableIconType.SEARCH -> drawSearchIcon(s, dimensionalBrush, highlightColor, detailStroke, selected)
            BableIconType.LIKE -> drawLikeIcon(s, dimensionalBrush, highlightColor, deepShadeColor, detailStroke, selected)
            BableIconType.COMMENT -> drawCommentIcon(s, dimensionalBrush, highlightColor, deepShadeColor, detailStroke, selected)
            BableIconType.SHARE -> drawShareIcon(s, dimensionalBrush, highlightColor, detailStroke, selected)
            BableIconType.SAVE -> drawSaveIcon(s, dimensionalBrush, highlightColor, deepShadeColor, detailStroke, selected)
            BableIconType.SETTINGS -> drawSettingsIcon(s, dimensionalBrush, highlightColor, innerCutout, detailStroke, selected)
            BableIconType.CAMERA -> drawCameraIcon(s, dimensionalBrush, highlightColor, innerCutout, detailStroke, selected)
            BableIconType.FOLLOW -> drawFollowIcon(s, dimensionalBrush, highlightColor, innerCutout, detailStroke, selected)
            BableIconType.CLOSE -> drawCloseIcon(s, detailStroke)
            BableIconType.BACK -> drawBackIcon(s, detailStroke)
            BableIconType.MORE_OPTIONS -> drawMoreOptionsIcon(s, dimensionalBrush, detailStroke)
            BableIconType.SEND -> drawSendIcon(s, dimensionalBrush, highlightColor)
            BableIconType.MIC -> drawMicIcon(s, dimensionalBrush, highlightColor, detailStroke, selected)
            BableIconType.PLAY -> drawPlayIcon(s, dimensionalBrush, highlightColor)
            BableIconType.PAUSE -> drawPauseIcon(s, dimensionalBrush, highlightColor)
            BableIconType.LINK_HEART -> drawLinkHeartIcon(s, dimensionalBrush, highlightColor, detailStroke)
            BableIconType.SPARKLE -> drawSparkleIcon(s, dimensionalBrush, highlightColor)
        }
    }
}

private fun blendLight(color: Color, fraction: Float): Color = Color(
    red = (color.red + (1f - color.red) * fraction).coerceIn(0f, 1f),
    green = (color.green + (1f - color.green) * fraction).coerceIn(0f, 1f),
    blue = (color.blue + (1f - color.blue) * fraction).coerceIn(0f, 1f),
    alpha = color.alpha,
)

private fun blendDark(color: Color, fraction: Float): Color = Color(
    red = (color.red * (1f - fraction)).coerceIn(0f, 1f),
    green = (color.green * (1f - fraction)).coerceIn(0f, 1f),
    blue = (color.blue * (1f - fraction)).coerceIn(0f, 1f),
    alpha = color.alpha,
)

private fun DrawScope.drawHomeIcon(
    s: Float,
    brush: Brush,
    highlight: Color,
    shadow: Color,
    cutout: Color,
    selected: Boolean,
    strokeColor: Color,
) {
    val house = Path().apply {
        moveTo(s * 0.50f, s * 0.14f)
        cubicTo(s * 0.54f, s * 0.14f, s * 0.84f, s * 0.36f, s * 0.85f, s * 0.45f)
        lineTo(s * 0.85f, s * 0.74f)
        cubicTo(s * 0.85f, s * 0.84f, s * 0.78f, s * 0.87f, s * 0.68f, s * 0.87f)
        lineTo(s * 0.32f, s * 0.87f)
        cubicTo(s * 0.22f, s * 0.87f, s * 0.15f, s * 0.84f, s * 0.15f, s * 0.74f)
        lineTo(s * 0.15f, s * 0.45f)
        cubicTo(s * 0.16f, s * 0.36f, s * 0.46f, s * 0.14f, s * 0.50f, s * 0.14f)
        close()
    }
    // Soft bottom shadow
    drawOval(shadow, Offset(s * 0.24f, s * 0.85f), Size(s * 0.52f, s * 0.10f))
    if (selected) {
        drawPath(house, brush = brush)
        // Specular pill highlight
        drawOval(highlight, Offset(s * 0.34f, s * 0.24f), Size(s * 0.20f, s * 0.10f))
        // Cute arched door
        drawRoundRect(
            color = cutout.copy(alpha = 0.92f),
            topLeft = Offset(s * 0.41f, s * 0.56f),
            size = Size(s * 0.18f, s * 0.25f),
            cornerRadius = CornerRadius(s * 0.09f),
        )
    } else {
        drawPath(house, brush = brush, alpha = 0.55f)
        drawPath(house, color = strokeColor, style = Stroke(width = s * 0.085f, join = StrokeJoin.Round, cap = StrokeCap.Round))
        drawRoundRect(
            color = strokeColor,
            topLeft = Offset(s * 0.43f, s * 0.61f),
            size = Size(s * 0.14f, s * 0.18f),
            cornerRadius = CornerRadius(s * 0.07f),
        )
    }
}

private fun DrawScope.drawDiscoverIcon(
    s: Float,
    brush: Brush,
    highlight: Color,
    shadow: Color,
    cutout: Color,
    selected: Boolean,
    strokeColor: Color,
) {
    val center = Offset(s * 0.50f, s * 0.49f)
    val radius = s * 0.36f
    drawOval(shadow, Offset(s * 0.22f, s * 0.84f), Size(s * 0.56f, s * 0.10f))
    if (selected) {
        drawCircle(brush = brush, radius = radius, center = center)
        drawOval(highlight, Offset(s * 0.26f, s * 0.21f), Size(s * 0.26f, s * 0.13f))
    } else {
        drawCircle(brush = brush, radius = radius, center = center, alpha = 0.55f)
        drawCircle(color = strokeColor, radius = radius, center = center, style = Stroke(width = s * 0.08f))
    }
    // Cute soft compass diamond star
    val diamond = Path().apply {
        moveTo(s * 0.64f, s * 0.35f)
        lineTo(s * 0.56f, s * 0.56f)
        lineTo(s * 0.36f, s * 0.63f)
        lineTo(s * 0.44f, s * 0.42f)
        close()
    }
    drawPath(diamond, color = if (selected) cutout else strokeColor)
    drawCircle(
        color = if (selected) strokeColor.copy(alpha = 0.65f) else highlight,
        radius = s * 0.045f,
        center = center,
    )
}

private fun DrawScope.drawCreateIcon(
    s: Float,
    brush: Brush,
    highlight: Color,
    shadow: Color,
    cutout: Color,
) {
    drawOval(shadow, Offset(s * 0.20f, s * 0.84f), Size(s * 0.60f, s * 0.10f))
    drawRoundRect(
        brush = brush,
        topLeft = Offset(s * 0.13f, s * 0.13f),
        size = Size(s * 0.74f, s * 0.74f),
        cornerRadius = CornerRadius(s * 0.26f),
    )
    // Top gloss curve
    drawOval(highlight, Offset(s * 0.24f, s * 0.19f), Size(s * 0.30f, s * 0.11f))
    // Soft rounded plus
    val strokeW = s * 0.105f
    drawLine(
        color = cutout,
        start = Offset(s * 0.50f, s * 0.33f),
        end = Offset(s * 0.50f, s * 0.67f),
        strokeWidth = strokeW,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = cutout,
        start = Offset(s * 0.33f, s * 0.50f),
        end = Offset(s * 0.67f, s * 0.50f),
        strokeWidth = strokeW,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawMessagesIcon(
    s: Float,
    brush: Brush,
    highlight: Color,
    shadow: Color,
    cutout: Color,
    selected: Boolean,
    strokeColor: Color,
) {
    drawOval(shadow, Offset(s * 0.22f, s * 0.84f), Size(s * 0.56f, s * 0.10f))
    val bubble = Path().apply {
        moveTo(s * 0.50f, s * 0.16f)
        cubicTo(s * 0.76f, s * 0.16f, s * 0.88f, s * 0.30f, s * 0.88f, s * 0.49f)
        cubicTo(s * 0.88f, s * 0.68f, s * 0.75f, s * 0.81f, s * 0.50f, s * 0.81f)
        cubicTo(s * 0.44f, s * 0.81f, s * 0.38f, s * 0.80f, s * 0.33f, s * 0.78f)
        lineTo(s * 0.16f, s * 0.84f)
        lineTo(s * 0.21f, s * 0.68f)
        cubicTo(s * 0.15f, s * 0.62f, s * 0.12f, s * 0.56f, s * 0.12f, s * 0.49f)
        cubicTo(s * 0.12f, s * 0.30f, s * 0.25f, s * 0.16f, s * 0.50f, s * 0.16f)
        close()
    }
    if (selected) {
        drawPath(bubble, brush = brush)
        drawOval(highlight, Offset(s * 0.26f, s * 0.22f), Size(s * 0.26f, s * 0.10f))
    } else {
        drawPath(bubble, brush = brush, alpha = 0.55f)
        drawPath(bubble, color = strokeColor, style = Stroke(width = s * 0.08f, join = StrokeJoin.Round))
    }
    val dotColor = if (selected) cutout else strokeColor
    drawCircle(dotColor, radius = s * 0.052f, center = Offset(s * 0.36f, s * 0.49f))
    drawCircle(dotColor, radius = s * 0.052f, center = Offset(s * 0.50f, s * 0.49f))
    drawCircle(dotColor, radius = s * 0.052f, center = Offset(s * 0.64f, s * 0.49f))
}

private fun DrawScope.drawMyBeingIcon(
    s: Float,
    brush: Brush,
    highlight: Color,
    shadow: Color,
    cutout: Color,
    selected: Boolean,
    strokeColor: Color,
) {
    // Cute floating halo
    drawOval(
        color = if (selected) strokeColor else strokeColor.copy(alpha = 0.7f),
        topLeft = Offset(s * 0.33f, s * 0.10f),
        size = Size(s * 0.34f, s * 0.11f),
        style = Stroke(width = s * 0.065f),
    )
    drawOval(shadow, Offset(s * 0.24f, s * 0.85f), Size(s * 0.52f, s * 0.09f))
    val center = Offset(s * 0.50f, s * 0.55f)
    val radius = s * 0.31f
    if (selected) {
        drawCircle(brush = brush, radius = radius, center = center)
        drawOval(highlight, Offset(s * 0.29f, s * 0.30f), Size(s * 0.22f, s * 0.11f))
    } else {
        drawCircle(brush = brush, radius = radius, center = center, alpha = 0.55f)
        drawCircle(color = strokeColor, radius = radius, center = center, style = Stroke(width = s * 0.08f))
    }
    // Cute friendly eyes
    val eyeColor = if (selected) cutout else strokeColor
    drawCircle(eyeColor, radius = s * 0.048f, center = Offset(s * 0.40f, s * 0.54f))
    drawCircle(eyeColor, radius = s * 0.048f, center = Offset(s * 0.60f, s * 0.54f))
    // Tiny cute smile
    val smile = Path().apply {
        moveTo(s * 0.44f, s * 0.63f)
        quadraticTo(s * 0.50f, s * 0.69f, s * 0.56f, s * 0.63f)
    }
    drawPath(smile, color = eyeColor, style = Stroke(width = s * 0.055f, cap = StrokeCap.Round))
}

private fun DrawScope.drawNotificationsIcon(
    s: Float,
    brush: Brush,
    highlight: Color,
    shadow: Color,
    strokeColor: Color,
    selected: Boolean,
) {
    drawOval(shadow, Offset(s * 0.32f, s * 0.85f), Size(s * 0.36f, s * 0.08f))
    val bell = Path().apply {
        moveTo(s * 0.50f, s * 0.17f)
        cubicTo(s * 0.68f, s * 0.17f, s * 0.76f, s * 0.30f, s * 0.76f, s * 0.50f)
        cubicTo(s * 0.76f, s * 0.62f, s * 0.83f, s * 0.67f, s * 0.83f, s * 0.72f)
        cubicTo(s * 0.83f, s * 0.76f, s * 0.76f, s * 0.77f, s * 0.50f, s * 0.77f)
        cubicTo(s * 0.24f, s * 0.77f, s * 0.17f, s * 0.76f, s * 0.17f, s * 0.72f)
        cubicTo(s * 0.17f, s * 0.67f, s * 0.24f, s * 0.62f, s * 0.24f, s * 0.50f)
        cubicTo(s * 0.24f, s * 0.30f, s * 0.32f, s * 0.17f, s * 0.50f, s * 0.17f)
        close()
    }
    drawCircle(color = strokeColor, radius = s * 0.075f, center = Offset(s * 0.50f, s * 0.81f))
    if (selected) {
        drawPath(bell, brush = brush)
        drawOval(highlight, Offset(s * 0.33f, s * 0.26f), Size(s * 0.18f, s * 0.10f))
    } else {
        drawPath(bell, brush = brush, alpha = 0.55f)
        drawPath(bell, color = strokeColor, style = Stroke(width = s * 0.08f, join = StrokeJoin.Round))
    }
}

private fun DrawScope.drawSearchIcon(
    s: Float,
    brush: Brush,
    highlight: Color,
    strokeColor: Color,
    selected: Boolean,
) {
    val lensCenter = Offset(s * 0.44f, s * 0.44f)
    val lensRadius = s * 0.27f
    drawCircle(brush = brush, radius = lensRadius, center = lensCenter, alpha = if (selected) 0.9f else 0.48f)
    drawCircle(color = strokeColor, radius = lensRadius, center = lensCenter, style = Stroke(width = s * 0.085f))
    drawOval(highlight, Offset(s * 0.28f, s * 0.25f), Size(s * 0.16f, s * 0.09f))
    drawLine(
        color = strokeColor,
        start = Offset(s * 0.65f, s * 0.65f),
        end = Offset(s * 0.83f, s * 0.83f),
        strokeWidth = s * 0.10f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawLikeIcon(
    s: Float,
    brush: Brush,
    highlight: Color,
    shadow: Color,
    strokeColor: Color,
    selected: Boolean,
) {
    val heart = Path().apply {
        moveTo(s * 0.50f, s * 0.83f)
        cubicTo(s * 0.22f, s * 0.65f, s * 0.13f, s * 0.47f, s * 0.14f, s * 0.35f)
        cubicTo(s * 0.15f, s * 0.20f, s * 0.28f, s * 0.14f, s * 0.39f, s * 0.17f)
        cubicTo(s * 0.45f, s * 0.19f, s * 0.48f, s * 0.24f, s * 0.50f, s * 0.27f)
        cubicTo(s * 0.52f, s * 0.24f, s * 0.55f, s * 0.19f, s * 0.61f, s * 0.17f)
        cubicTo(s * 0.72f, s * 0.14f, s * 0.85f, s * 0.20f, s * 0.86f, s * 0.35f)
        cubicTo(s * 0.87f, s * 0.47f, s * 0.78f, s * 0.65f, s * 0.50f, s * 0.83f)
        close()
    }
    if (selected) {
        drawOval(shadow, Offset(s * 0.30f, s * 0.84f), Size(s * 0.40f, s * 0.08f))
        drawPath(heart, brush = brush)
        drawOval(highlight, Offset(s * 0.23f, s * 0.24f), Size(s * 0.18f, s * 0.10f))
    } else {
        drawPath(heart, brush = brush, alpha = 0.42f)
        drawPath(heart, color = strokeColor, style = Stroke(width = s * 0.085f, join = StrokeJoin.Round))
    }
}

private fun DrawScope.drawCommentIcon(
    s: Float,
    brush: Brush,
    highlight: Color,
    shadow: Color,
    strokeColor: Color,
    selected: Boolean,
) {
    val path = Path().apply {
        moveTo(s * 0.50f, s * 0.18f)
        cubicTo(s * 0.75f, s * 0.18f, s * 0.86f, s * 0.31f, s * 0.86f, s * 0.49f)
        cubicTo(s * 0.86f, s * 0.67f, s * 0.73f, s * 0.79f, s * 0.49f, s * 0.79f)
        lineTo(s * 0.32f, s * 0.79f)
        lineTo(s * 0.18f, s * 0.85f)
        lineTo(s * 0.21f, s * 0.69f)
        cubicTo(s * 0.16f, s * 0.63f, s * 0.14f, s * 0.56f, s * 0.14f, s * 0.49f)
        cubicTo(s * 0.14f, s * 0.31f, s * 0.26f, s * 0.18f, s * 0.50f, s * 0.18f)
        close()
    }
    drawPath(path, brush = brush, alpha = if (selected) 0.95f else 0.42f)
    if (!selected) {
        drawPath(path, color = strokeColor, style = Stroke(width = s * 0.082f, join = StrokeJoin.Round))
    } else {
        drawOval(shadow, Offset(s * 0.28f, s * 0.84f), Size(s * 0.44f, s * 0.08f))
        drawOval(highlight, Offset(s * 0.28f, s * 0.24f), Size(s * 0.24f, s * 0.09f))
    }
    drawLine(
        color = if (selected) Color.White else strokeColor,
        start = Offset(s * 0.34f, s * 0.44f),
        end = Offset(s * 0.66f, s * 0.44f),
        strokeWidth = s * 0.07f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = if (selected) Color.White else strokeColor,
        start = Offset(s * 0.34f, s * 0.57f),
        end = Offset(s * 0.55f, s * 0.57f),
        strokeWidth = s * 0.07f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawShareIcon(
    s: Float,
    brush: Brush,
    highlight: Color,
    strokeColor: Color,
    selected: Boolean,
) {
    val plane = Path().apply {
        moveTo(s * 0.84f, s * 0.20f)
        lineTo(s * 0.56f, s * 0.84f)
        lineTo(s * 0.45f, s * 0.56f)
        lineTo(s * 0.16f, s * 0.45f)
        close()
    }
    drawPath(plane, brush = brush, alpha = if (selected) 0.95f else 0.45f)
    if (!selected) {
        drawPath(plane, color = strokeColor, style = Stroke(width = s * 0.08f, join = StrokeJoin.Round))
    } else {
        drawOval(highlight, Offset(s * 0.42f, s * 0.30f), Size(s * 0.22f, s * 0.09f))
    }
    drawLine(
        color = if (selected) Color.White else strokeColor,
        start = Offset(s * 0.45f, s * 0.56f),
        end = Offset(s * 0.76f, s * 0.27f),
        strokeWidth = s * 0.07f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawSaveIcon(
    s: Float,
    brush: Brush,
    highlight: Color,
    shadow: Color,
    strokeColor: Color,
    selected: Boolean,
) {
    val bookmark = Path().apply {
        moveTo(s * 0.25f, s * 0.22f)
        cubicTo(s * 0.25f, s * 0.16f, s * 0.29f, s * 0.14f, s * 0.36f, s * 0.14f)
        lineTo(s * 0.64f, s * 0.14f)
        cubicTo(s * 0.71f, s * 0.14f, s * 0.75f, s * 0.16f, s * 0.75f, s * 0.22f)
        lineTo(s * 0.75f, s * 0.82f)
        cubicTo(s * 0.75f, s * 0.86f, s * 0.71f, s * 0.87f, s * 0.67f, s * 0.84f)
        lineTo(s * 0.50f, s * 0.70f)
        lineTo(s * 0.33f, s * 0.84f)
        cubicTo(s * 0.29f, s * 0.87f, s * 0.25f, s * 0.86f, s * 0.25f, s * 0.82f)
        close()
    }
    if (selected) {
        drawOval(shadow, Offset(s * 0.30f, s * 0.86f), Size(s * 0.40f, s * 0.07f))
        drawPath(bookmark, brush = brush)
        drawOval(highlight, Offset(s * 0.33f, s * 0.21f), Size(s * 0.22f, s * 0.09f))
    } else {
        drawPath(bookmark, brush = brush, alpha = 0.42f)
        drawPath(bookmark, color = strokeColor, style = Stroke(width = s * 0.082f, join = StrokeJoin.Round))
    }
}

private fun DrawScope.drawSettingsIcon(
    s: Float,
    brush: Brush,
    highlight: Color,
    cutout: Color,
    strokeColor: Color,
    selected: Boolean,
) {
    val center = Offset(s * 0.50f, s * 0.50f)
    // Soft rounded gear petals
    for (i in 0 until 6) {
        val angle = (i * 60.0) * PI / 180.0
        val px = center.x + (s * 0.29f * cos(angle)).toFloat()
        val py = center.y + (s * 0.29f * sin(angle)).toFloat()
        drawCircle(
            brush = brush,
            radius = s * 0.12f,
            center = Offset(px, py),
            alpha = if (selected) 0.95f else 0.75f,
        )
    }
    drawCircle(brush = brush, radius = s * 0.29f, center = center)
    if (!selected) {
        drawCircle(color = strokeColor, radius = s * 0.29f, center = center, style = Stroke(width = s * 0.065f))
    }
    drawCircle(color = cutout, radius = s * 0.13f, center = center)
    drawOval(highlight, Offset(s * 0.32f, s * 0.26f), Size(s * 0.18f, s * 0.08f))
}

private fun DrawScope.drawCameraIcon(
    s: Float,
    brush: Brush,
    highlight: Color,
    cutout: Color,
    strokeColor: Color,
    selected: Boolean,
) {
    drawRoundRect(
        brush = brush,
        topLeft = Offset(s * 0.34f, s * 0.18f),
        size = Size(s * 0.32f, s * 0.14f),
        cornerRadius = CornerRadius(s * 0.07f),
    )
    drawRoundRect(
        brush = brush,
        topLeft = Offset(s * 0.12f, s * 0.27f),
        size = Size(s * 0.76f, s * 0.55f),
        cornerRadius = CornerRadius(s * 0.18f),
        alpha = if (selected) 1f else 0.65f,
    )
    if (!selected) {
        drawRoundRect(
            color = strokeColor,
            topLeft = Offset(s * 0.12f, s * 0.27f),
            size = Size(s * 0.76f, s * 0.55f),
            cornerRadius = CornerRadius(s * 0.18f),
            style = Stroke(width = s * 0.075f),
        )
    }
    drawCircle(color = cutout, radius = s * 0.16f, center = Offset(s * 0.50f, s * 0.55f))
    drawCircle(color = strokeColor, radius = s * 0.09f, center = Offset(s * 0.50f, s * 0.55f))
    drawOval(highlight, Offset(s * 0.21f, s * 0.33f), Size(s * 0.18f, s * 0.07f))
}

private fun DrawScope.drawFollowIcon(
    s: Float,
    brush: Brush,
    highlight: Color,
    cutout: Color,
    strokeColor: Color,
    selected: Boolean,
) {
    drawCircle(brush = brush, radius = s * 0.20f, center = Offset(s * 0.42f, s * 0.34f))
    drawRoundRect(
        brush = brush,
        topLeft = Offset(s * 0.16f, s * 0.58f),
        size = Size(s * 0.52f, s * 0.26f),
        cornerRadius = CornerRadius(s * 0.13f),
    )
    drawCircle(color = strokeColor, radius = s * 0.16f, center = Offset(s * 0.74f, s * 0.40f))
    drawLine(cutout, Offset(s * 0.74f, s * 0.31f), Offset(s * 0.74f, s * 0.49f), strokeWidth = s * 0.065f, cap = StrokeCap.Round)
    drawLine(cutout, Offset(s * 0.65f, s * 0.40f), Offset(s * 0.83f, s * 0.40f), strokeWidth = s * 0.065f, cap = StrokeCap.Round)
    if (selected) {
        drawOval(highlight, Offset(s * 0.31f, s * 0.21f), Size(s * 0.14f, s * 0.07f))
    }
}

private fun DrawScope.drawCloseIcon(s: Float, strokeColor: Color) {
    drawLine(strokeColor, Offset(s * 0.25f, s * 0.25f), Offset(s * 0.75f, s * 0.75f), strokeWidth = s * 0.105f, cap = StrokeCap.Round)
    drawLine(strokeColor, Offset(s * 0.75f, s * 0.25f), Offset(s * 0.25f, s * 0.75f), strokeWidth = s * 0.105f, cap = StrokeCap.Round)
}

private fun DrawScope.drawBackIcon(s: Float, strokeColor: Color) {
    val path = Path().apply {
        moveTo(s * 0.62f, s * 0.22f)
        lineTo(s * 0.34f, s * 0.50f)
        lineTo(s * 0.62f, s * 0.78f)
    }
    drawPath(path, color = strokeColor, style = Stroke(width = s * 0.105f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawMoreOptionsIcon(s: Float, brush: Brush, strokeColor: Color) {
    val r = s * 0.095f
    drawCircle(brush = brush, radius = r, center = Offset(s * 0.23f, s * 0.50f))
    drawCircle(brush = brush, radius = r, center = Offset(s * 0.50f, s * 0.50f))
    drawCircle(brush = brush, radius = r, center = Offset(s * 0.77f, s * 0.50f))
    drawCircle(color = strokeColor, radius = r * 0.55f, center = Offset(s * 0.23f, s * 0.50f))
    drawCircle(color = strokeColor, radius = r * 0.55f, center = Offset(s * 0.50f, s * 0.50f))
    drawCircle(color = strokeColor, radius = r * 0.55f, center = Offset(s * 0.77f, s * 0.50f))
}

private fun DrawScope.drawSendIcon(s: Float, brush: Brush, highlight: Color) {
    val arrow = Path().apply {
        moveTo(s * 0.16f, s * 0.26f)
        lineTo(s * 0.86f, s * 0.50f)
        lineTo(s * 0.16f, s * 0.74f)
        lineTo(s * 0.30f, s * 0.50f)
        close()
    }
    drawPath(arrow, brush = brush)
    drawOval(highlight, Offset(s * 0.34f, s * 0.39f), Size(s * 0.20f, s * 0.08f))
}

private fun DrawScope.drawMicIcon(s: Float, brush: Brush, highlight: Color, strokeColor: Color, selected: Boolean) {
    drawRoundRect(
        brush = brush,
        topLeft = Offset(s * 0.35f, s * 0.14f),
        size = Size(s * 0.30f, s * 0.46f),
        cornerRadius = CornerRadius(s * 0.15f),
    )
    if (!selected) {
        drawRoundRect(
            color = strokeColor,
            topLeft = Offset(s * 0.35f, s * 0.14f),
            size = Size(s * 0.30f, s * 0.46f),
            cornerRadius = CornerRadius(s * 0.15f),
            style = Stroke(width = s * 0.075f),
        )
    } else {
        drawOval(highlight, Offset(s * 0.41f, s * 0.20f), Size(s * 0.10f, s * 0.14f))
    }
    drawArc(
        color = strokeColor,
        startAngle = 0f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(s * 0.24f, s * 0.30f),
        size = Size(s * 0.52f, s * 0.42f),
        style = Stroke(width = s * 0.08f, cap = StrokeCap.Round),
    )
    drawLine(strokeColor, Offset(s * 0.50f, s * 0.72f), Offset(s * 0.50f, s * 0.86f), strokeWidth = s * 0.08f, cap = StrokeCap.Round)
}

private fun DrawScope.drawPlayIcon(s: Float, brush: Brush, highlight: Color) {
    val tri = Path().apply {
        moveTo(s * 0.28f, s * 0.20f)
        lineTo(s * 0.80f, s * 0.50f)
        lineTo(s * 0.28f, s * 0.80f)
        close()
    }
    drawPath(tri, brush = brush)
    drawOval(highlight, Offset(s * 0.36f, s * 0.34f), Size(s * 0.16f, s * 0.08f))
}

private fun DrawScope.drawPauseIcon(s: Float, brush: Brush, highlight: Color) {
    drawRoundRect(brush, Offset(s * 0.24f, s * 0.20f), Size(s * 0.20f, s * 0.60f), CornerRadius(s * 0.09f))
    drawRoundRect(brush, Offset(s * 0.56f, s * 0.20f), Size(s * 0.20f, s * 0.60f), CornerRadius(s * 0.09f))
    drawOval(highlight, Offset(s * 0.28f, s * 0.25f), Size(s * 0.10f, s * 0.10f))
}

private fun DrawScope.drawLinkHeartIcon(s: Float, brush: Brush, highlight: Color, strokeColor: Color) {
    drawCircle(brush = brush, radius = s * 0.23f, center = Offset(s * 0.36f, s * 0.50f), alpha = 0.85f)
    drawCircle(brush = brush, radius = s * 0.23f, center = Offset(s * 0.64f, s * 0.50f), alpha = 0.85f)
    drawCircle(color = strokeColor, radius = s * 0.23f, center = Offset(s * 0.36f, s * 0.50f), style = Stroke(width = s * 0.06f))
    drawCircle(color = strokeColor, radius = s * 0.23f, center = Offset(s * 0.64f, s * 0.50f), style = Stroke(width = s * 0.06f))
    drawOval(highlight, Offset(s * 0.25f, s * 0.34f), Size(s * 0.14f, s * 0.08f))
}

private fun DrawScope.drawSparkleIcon(s: Float, brush: Brush, highlight: Color) {
    val star = Path().apply {
        moveTo(s * 0.50f, s * 0.10f)
        quadraticTo(s * 0.55f, s * 0.45f, s * 0.90f, s * 0.50f)
        quadraticTo(s * 0.55f, s * 0.55f, s * 0.50f, s * 0.90f)
        quadraticTo(s * 0.45f, s * 0.55f, s * 0.10f, s * 0.50f)
        quadraticTo(s * 0.45f, s * 0.45f, s * 0.50f, s * 0.10f)
        close()
    }
    drawPath(star, brush = brush)
    drawCircle(highlight, radius = s * 0.09f, center = Offset(s * 0.48f, s * 0.44f))
}
