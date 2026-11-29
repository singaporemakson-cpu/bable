package com.example.ui.components

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.model.DigitalBeingConfig
import com.example.data.model.ProfileAvatarMedia
import com.example.ui.icons.BableDimensionalIcon
import com.example.ui.icons.BableIconType
import com.example.ui.motion.rememberReducedMotion
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableAmbientAura

/**
 * Circular Bable Profile Avatar supporting:
 * 1) Lightweight, strictly muted, lifecycle-aware 10s Profile Video playback (ONLY when [enableVideoPlayback] is true)
 * 2) Cropped custom profile photo (Coil + shimmer loading)
 * 3) Fallback to Bable's dimensional 3D [DigitalBeingAvatar]
 *
 * Video never plays with sound, respects reduced-motion and user privacy settings,
 * and is never enabled in feeds or grids.
 */
@Composable
fun ProfileAvatarMediaView(
    being: DigitalBeingConfig,
    avatarMedia: ProfileAvatarMedia,
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    accentColor: Color? = null,
    ringState: PulseRingState = PulseRingState.NONE,
    showOnlineDot: Boolean = false,
    personalAtmosphere: Boolean = true,
    enableVideoPlayback: Boolean = false,
    allowVideoAutoplay: Boolean = true,
    showVideoBadge: Boolean = true,
    contentDescription: String = "Profile avatar",
    onClick: (() -> Unit)? = null,
) {
    val tokens = BableThemeTokens.colors
    val glow = BableThemeTokens.glow
    val context = LocalContext.current
    val reducedMotion = rememberReducedMotion()
    val effectiveAccent = accentColor ?: being.bodyColor

    val shouldPlayVideo = enableVideoPlayback &&
        allowVideoAutoplay &&
        !reducedMotion &&
        avatarMedia.activeVideoEnabled &&
        !avatarMedia.videoUri.isNullOrBlank()

    val staticImageUri = avatarMedia.fallbackImageUri
    val showDigitalBeingFallback = !shouldPlayVideo && staticImageUri.isNullOrBlank()

    if (showDigitalBeingFallback) {
        DigitalBeingAvatar(
            being = being,
            size = size,
            ringState = ringState,
            showOnlineDot = showOnlineDot,
            animateFloat = enableVideoPlayback,
            interactiveBounce = onClick != null,
            personalAtmosphere = personalAtmosphere,
            contentDescription = contentDescription,
            onClick = onClick,
            modifier = modifier,
        )
        return
    }

    val outerSize = if (ringState != PulseRingState.NONE) size + 10.dp else size
    var videoFirstFrameRendered by remember(avatarMedia.videoUri, shouldPlayVideo) { mutableStateOf(false) }
    val videoAlpha by animateFloatAsState(
        targetValue = if (shouldPlayVideo && videoFirstFrameRendered) 1f else 0f,
        animationSpec = tween(260),
        label = "profile_video_fade",
    )

    Box(
        modifier = modifier
            .bableAmbientAura(
                active = personalAtmosphere,
                color = effectiveAccent,
                spread = if (personalAtmosphere) 22.dp else 10.dp,
                alphaMultiplier = if (tokens.isDark) 0.92f else 0.96f,
            )
            .size(outerSize)
            .semantics { this.contentDescription = contentDescription }
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        // Subtle dimensional rim around custom circular photo/video
        val rimBrush = when (ringState) {
            PulseRingState.UNSEEN -> Brush.sweepGradient(
                listOf(effectiveAccent, tokens.accentRose, tokens.accentSky, effectiveAccent),
            )
            PulseRingState.SEEN -> Brush.linearGradient(listOf(tokens.border, tokens.borderSubtle))
            PulseRingState.NONE -> Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = if (tokens.isDark) 0.30f else 0.85f),
                    effectiveAccent.copy(alpha = if (tokens.isDark) 0.55f else 0.48f),
                ),
            )
        }

        Box(
            modifier = Modifier
                .size(outerSize)
                .clip(CircleShape)
                .border(
                    width = if (ringState == PulseRingState.UNSEEN) 2.6.dp else 1.8.dp,
                    brush = rimBrush,
                    shape = CircleShape,
                )
                .padding(if (ringState != PulseRingState.NONE) 4.dp else 2.dp)
                .clip(CircleShape)
                .background(tokens.surfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            // Static fallback layer (cover frame, profile photo, or 3D Being underneath)
            if (!staticImageUri.isNullOrBlank()) {
                val avatarDataBytes = remember(staticImageUri) {
                    com.example.data.media.BableMediaPersistence.decodeDataImageUri(staticImageUri)
                }
                val request = remember(staticImageUri, context) {
                    ImageRequest.Builder(context)
                        .data(avatarDataBytes ?: staticImageUri)
                        .crossfade(160)
                        .build()
                }
                SubcomposeAsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    loading = {
                        val shimmerBrush = rememberBableShimmerBrush()
                        Box(modifier = Modifier.fillMaxSize().background(shimmerBrush))
                    },
                    error = {
                        DigitalBeingAvatar(
                            being = being,
                            size = size,
                            personalAtmosphere = false,
                            contentDescription = null,
                        )
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                DigitalBeingAvatar(
                    being = being,
                    size = size,
                    personalAtmosphere = false,
                    contentDescription = null,
                )
            }

            // Lightweight muted 10-second profile video overlay (fades in once first frame renders)
            if (shouldPlayVideo && !avatarMedia.videoUri.isNullOrBlank()) {
                MutedLoopingVideoTexture(
                    videoUri = avatarMedia.videoUri,
                    onFirstFrame = { videoFirstFrameRendered = true },
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(videoAlpha),
                )
            }

            // Subtle dimensional glass highlight arc at top-left
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (tokens.isDark) 0.12f else 0.18f),
                                Color.Transparent,
                            ),
                            radius = 120f,
                        ),
                    ),
            )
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
                    .size((size * 0.22f).coerceIn(12.dp, 16.dp))
                    .clip(CircleShape)
                    .background(tokens.surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(tokens.onlineDot),
            )
        }

        if (showVideoBadge && avatarMedia.activeVideoEnabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = 1.dp, y = (-1).dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(tokens.surfaceElevated)
                    .border(1.dp, effectiveAccent.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                BableDimensionalIcon(
                    type = BableIconType.PLAY,
                    size = 11.dp,
                    selected = true,
                    accentColor = effectiveAccent,
                    contentDescription = "Profile video active",
                )
            }
        }
    }
}

/**
 * Lightweight, strictly muted, center-cropped looping TextureView + MediaPlayer for circular avatar
 * and video trim preview. Pauses automatically when the lifecycle leaves RESUMED and releases cleanly.
 */
@Composable
fun MutedLoopingVideoTexture(
    videoUri: String,
    modifier: Modifier = Modifier,
    trimStartMs: Long = 0L,
    trimEndMs: Long = 0L,
    isPlaying: Boolean = true,
    onFirstFrame: () -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val playerHolder = remember(videoUri) { mutableStateOf<MediaPlayer?>(null) }
    val surfaceHolder = remember(videoUri) { mutableStateOf<Surface?>(null) }

    // Poll loop bounds when trimming a sub-range
    androidx.compose.runtime.LaunchedEffect(videoUri, trimStartMs, trimEndMs, isPlaying) {
        if (trimEndMs > trimStartMs && isPlaying) {
            while (true) {
                val mp = playerHolder.value
                if (mp != null) {
                    runCatching {
                        if (mp.isPlaying) {
                            val pos = mp.currentPosition.toLong()
                            if (pos >= trimEndMs || pos < trimStartMs - 150L) {
                                mp.seekTo(trimStartMs.toInt())
                            }
                        }
                    }
                }
                kotlinx.coroutines.delay(90)
            }
        }
    }

    DisposableEffect(lifecycleOwner, videoUri) {
        val observer = LifecycleEventObserver { _, event ->
            val mp = playerHolder.value ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> runCatching {
                    if (mp.isPlaying) mp.pause()
                }
                Lifecycle.Event.ON_RESUME -> runCatching {
                    if (isPlaying && !mp.isPlaying) mp.start()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching {
                playerHolder.value?.stop()
                playerHolder.value?.release()
            }
            playerHolder.value = null
            runCatching { surfaceHolder.value?.release() }
            surfaceHolder.value = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                        val surface = Surface(st)
                        surfaceHolder.value = surface
                        val mp = MediaPlayer()
                        playerHolder.value = mp
                        runCatching {
                            mp.setDataSource(ctx, Uri.parse(videoUri))
                            mp.setSurface(surface)
                            mp.setVolume(0f, 0f) // Strictly muted!
                            mp.isLooping = true
                            mp.setOnVideoSizeChangedListener { _, vw, vh ->
                                applyCenterCropTransform(this@apply, vw, vh, width, height)
                            }
                            mp.setOnInfoListener { _, what, _ ->
                                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                                    onFirstFrame()
                                }
                                false
                            }
                            mp.setOnPreparedListener { ready ->
                                ready.setVolume(0f, 0f)
                                if (trimStartMs > 0L) {
                                    ready.seekTo(trimStartMs.toInt())
                                }
                                if (isPlaying) {
                                    ready.start()
                                }
                            }
                            mp.prepareAsync()
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
                        val mp = playerHolder.value ?: return
                        runCatching {
                            applyCenterCropTransform(this@apply, mp.videoWidth, mp.videoHeight, width, height)
                        }
                    }

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        runCatching {
                            playerHolder.value?.stop()
                            playerHolder.value?.release()
                        }
                        playerHolder.value = null
                        runCatching { surfaceHolder.value?.release() }
                        surfaceHolder.value = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
            }
        },
        update = {
            val mp = playerHolder.value
            if (mp != null) {
                runCatching {
                    mp.setVolume(0f, 0f)
                    if (isPlaying && !mp.isPlaying) {
                        mp.start()
                    } else if (!isPlaying && mp.isPlaying) {
                        mp.pause()
                    }
                }
            }
        },
    )
}

private fun applyCenterCropTransform(
    textureView: TextureView,
    videoWidth: Int,
    videoHeight: Int,
    viewWidth: Int,
    viewHeight: Int,
) {
    if (videoWidth <= 0 || videoHeight <= 0 || viewWidth <= 0 || viewHeight <= 0) return
    val videoRatio = videoWidth.toFloat() / videoHeight.toFloat()
    val viewRatio = viewWidth.toFloat() / viewHeight.toFloat()
    val scaleX: Float
    val scaleY: Float
    if (videoRatio > viewRatio) {
        scaleX = videoRatio / viewRatio
        scaleY = 1f
    } else {
        scaleX = 1f
        scaleY = viewRatio / videoRatio
    }
    val matrix = Matrix().apply {
        setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
    }
    textureView.setTransform(matrix)
}
