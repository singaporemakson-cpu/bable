package com.example.ui.motion

import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext

/**
 * Centralized high-refresh-rate (60/90/120Hz) motion specs for Bable.
 * Prefers GPU transform and opacity animations, respects system reduced-motion settings.
 */
object BableMotion {
    const val FAST_MS = 160
    const val STANDARD_MS = 260
    const val EMPHASIZED_MS = 320

    val iconSpring = spring<Float>(
        dampingRatio = 0.62f,
        stiffness = Spring.StiffnessMedium,
    )

    val subtleSpring = spring<Float>(
        dampingRatio = 0.82f,
        stiffness = Spring.StiffnessMediumLow,
    )

    fun screenPushEnter(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) {
            fadeIn(tween(120))
        } else {
            slideInHorizontally(
                animationSpec = tween(STANDARD_MS, easing = FastOutSlowInEasing),
                initialOffsetX = { (it * 0.28f).toInt() },
            ) + fadeIn(tween(200, easing = LinearOutSlowInEasing))
        }

    fun screenPushExit(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) {
            fadeOut(tween(120))
        } else {
            slideOutHorizontally(
                animationSpec = tween(220, easing = FastOutSlowInEasing),
                targetOffsetX = { (it * 0.25f).toInt() },
            ) + fadeOut(tween(180))
        }

    fun modalExpandEnter(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) {
            fadeIn(tween(120))
        } else {
            scaleIn(
                initialScale = 0.92f,
                animationSpec = tween(STANDARD_MS, easing = FastOutSlowInEasing),
            ) + fadeIn(tween(200))
        }

    fun modalExpandExit(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) {
            fadeOut(tween(120))
        } else {
            scaleOut(
                targetScale = 0.94f,
                animationSpec = tween(200, easing = FastOutSlowInEasing),
            ) + fadeOut(tween(170))
        }

    fun pulseEnter(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) {
            fadeIn(tween(120))
        } else {
            scaleIn(
                initialScale = 0.86f,
                animationSpec = tween(EMPHASIZED_MS, easing = FastOutSlowInEasing),
            ) + fadeIn(tween(220))
        }

    fun pulseExit(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) {
            fadeOut(tween(120))
        } else {
            scaleOut(
                targetScale = 0.90f,
                animationSpec = tween(200, easing = FastOutSlowInEasing),
            ) + fadeOut(tween(180))
        }

    fun sheetSlideEnter(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) fadeIn(tween(120))
        else slideInVertically(tween(STANDARD_MS, easing = FastOutSlowInEasing)) { it / 4 } + fadeIn(tween(200))

    fun sheetSlideExit(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) fadeOut(tween(120))
        else slideOutVertically(tween(200)) { it / 4 } + fadeOut(tween(160))
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
            scale == 0f
        }.getOrDefault(false)
    }
}

/**
 * Tactile spring-scale feedback on press without consuming click gestures.
 */
fun Modifier.bablePressScale(
    pressedScale: Float = 0.96f,
    enabled: Boolean = true,
): Modifier = composed {
    val reducedMotion = rememberReducedMotion()
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reducedMotion) pressedScale else 1f,
        animationSpec = BableMotion.iconSpring,
        label = "press_scale",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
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
