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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset

/**
 * Root-level reduced motion token provided once by BableTheme.
 * Eliminates repeated Binder IPC calls to Settings.Global during scrolling.
 */
val LocalReducedMotion = staticCompositionLocalOf { false }

/**
 * Computes system reduced-motion preference once at the theme root.
 */
@Composable
fun rememberSystemReducedMotion(): Boolean {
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
 * Centralized iOS-grade 60/90/120Hz spring motion specs for Bable.
 * Prefers critically-damped springs and GPU-only transform/opacity animations for zero jitter.
 */
object BableMotion {
    const val FAST_MS = 140
    const val STANDARD_MS = 240
    const val EMPHASIZED_MS = 300

    /** Crisp iOS-like navigation push spring (silky deceleration, zero wobble). */
    val iosPushOffsetSpec = spring<IntOffset>(
        dampingRatio = 0.94f,
        stiffness = 420f,
    )

    val iosScaleSpring = spring<Float>(
        dampingRatio = 0.88f,
        stiffness = 440f,
    )

    val iconSpring = spring<Float>(
        dampingRatio = 0.72f,
        stiffness = 520f,
    )

    val subtleSpring = spring<Float>(
        dampingRatio = 0.86f,
        stiffness = 360f,
    )

    val cutePopSpring = spring<Float>(
        dampingRatio = 0.56f,
        stiffness = 380f,
    )

    fun screenPushEnter(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) {
            fadeIn(tween(100))
        } else {
            slideInHorizontally(
                animationSpec = iosPushOffsetSpec,
                initialOffsetX = { (it * 0.24f).toInt() },
            ) + fadeIn(tween(160, easing = LinearOutSlowInEasing))
        }

    fun screenPushExit(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) {
            fadeOut(tween(100))
        } else {
            slideOutHorizontally(
                animationSpec = spring(dampingRatio = 0.96f, stiffness = 480f),
                targetOffsetX = { (it * 0.24f).toInt() },
            ) + fadeOut(tween(150, easing = FastOutSlowInEasing))
        }

    fun modalExpandEnter(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) {
            fadeIn(tween(100))
        } else {
            scaleIn(
                initialScale = 0.94f,
                animationSpec = iosScaleSpring,
            ) + fadeIn(tween(160))
        }

    fun modalExpandExit(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) {
            fadeOut(tween(100))
        } else {
            scaleOut(
                targetScale = 0.95f,
                animationSpec = spring(dampingRatio = 0.94f, stiffness = 480f),
            ) + fadeOut(tween(140))
        }

    fun pulseEnter(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) {
            fadeIn(tween(100))
        } else {
            scaleIn(
                initialScale = 0.88f,
                animationSpec = iosScaleSpring,
            ) + fadeIn(tween(180))
        }

    fun pulseExit(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) {
            fadeOut(tween(100))
        } else {
            scaleOut(
                targetScale = 0.91f,
                animationSpec = spring(dampingRatio = 0.94f, stiffness = 480f),
            ) + fadeOut(tween(150))
        }

    fun sheetSlideEnter(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) fadeIn(tween(100))
        else slideInVertically(iosPushOffsetSpec) { it / 5 } + fadeIn(tween(170))

    fun sheetSlideExit(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) fadeOut(tween(100))
        else slideOutVertically(spring(dampingRatio = 0.95f, stiffness = 460f)) { it / 5 } + fadeOut(tween(140))
}

@Composable
fun rememberReducedMotion(): Boolean = LocalReducedMotion.current

/**
 * Tactile iOS-like spring-scale feedback on press using deferred graphicsLayer reads (zero recompositions).
 */
fun Modifier.bablePressScale(
    pressedScale: Float = 0.96f,
    enabled: Boolean = true,
): Modifier = composed {
    val reducedMotion = LocalReducedMotion.current
    if (!enabled || reducedMotion) return@composed this

    var pressed by remember { mutableStateOf(false) }
    val scaleState = animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = BableMotion.iconSpring,
        label = "press_scale",
    )
    this
        .graphicsLayer {
            val s = scaleState.value
            scaleX = s
            scaleY = s
        }
        .pointerInput(Unit) {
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
