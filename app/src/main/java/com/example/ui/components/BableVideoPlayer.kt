package com.example.ui.components

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.util.Log
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.media.BableMediaPersistence
import com.example.data.model.MediaSource
import com.example.ui.icons.BableDimensionalIcon
import com.example.ui.icons.BableIconType
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
import java.io.File
import kotlinx.coroutines.delay

/**
 * Hardware-accelerated video player for Bable feed posts and Create Post previews.
 * Uses Android TextureView + MediaPlayer with:
 * - Keyed AndroidView per video URI so switching videos or recycling LazyColumn rows always plays the right clip
 * - Instant crisp poster thumbnail until the first real video frame renders (zero black flash)
 * - Real play/pause toggle and mute/unmute audio toggle synced via rememberUpdatedState
 * - Real playback progress bar & duration label (ONLY polls while actively playing -> 0 idle overhead)
 * - Center-crop aspect-ratio matrix so portrait & landscape videos fill cleanly without stretching
 * - Lifecycle-safe auto-pause & MediaPlayer release on backgrounding or LazyColumn scroll-off
 */
@Composable
fun BableFeedVideoPlayer(
    media: MediaSource?,
    durationLabel: String?,
    modifier: Modifier = Modifier,
    filterTag: String = "Natural",
    autoPlay: Boolean = false,
    initiallyMuted: Boolean = false,
    onDoubleTap: (() -> Unit)? = null,
) {
    val tokens = BableThemeTokens.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val contentUriMedia = media as? MediaSource.ContentUri
    val rawVideoUri = contentUriMedia?.uriString
        ?.takeIf { it.isNotBlank() && !BableMediaPersistence.isDataImageUri(it) }

    val localFileMissing = remember(rawVideoUri) {
        if (rawVideoUri == null) {
            false
        } else {
            val parsed = runCatching { Uri.parse(rawVideoUri) }.getOrNull()
            parsed?.scheme == "file" && !parsed.path.isNullOrBlank() && !File(parsed.path!!).exists()
        }
    }
    val playableVideoUri = if (localFileMissing) null else rawVideoUri

    // Poster fallback (either explicit extracted thumbnail, curated drawable, or ambient)
    val posterMedia: MediaSource? = remember(media) {
        when (media) {
            is MediaSource.ContentUri -> when {
                !media.posterUri.isNullOrBlank() -> MediaSource.ContentUri(media.posterUri)
                BableMediaPersistence.isDataImageUri(media.uriString) -> media
                else -> null
            }
            else -> media
        }
    }

    var isPlaying by remember(playableVideoUri) { mutableStateOf(autoPlay && playableVideoUri != null) }
    var isBuffering by remember(playableVideoUri) { mutableStateOf(false) }
    var isMuted by remember(playableVideoUri) { mutableStateOf(initiallyMuted) }
    var isPrepared by remember(playableVideoUri) { mutableStateOf(false) }
    var hasRenderedFirstFrame by remember(playableVideoUri) { mutableStateOf(false) }
    var hasPlaybackError by remember(playableVideoUri) { mutableStateOf(false) }
    var progressFraction by remember(playableVideoUri) { mutableFloatStateOf(0f) }
    var currentPosMs by remember(playableVideoUri) { mutableIntStateOf(0) }
    var totalDurationMs by remember(playableVideoUri) { mutableIntStateOf(0) }

    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestIsMuted by rememberUpdatedState(isMuted)

    val playerHolder = remember(playableVideoUri) { arrayOfNulls<MediaPlayer>(1) }
    val surfaceHolder = remember(playableVideoUri) { arrayOfNulls<Surface>(1) }

    // Pause cleanly when activity goes to background and release on scroll-off / URI swap
    DisposableEffect(lifecycleOwner, playableVideoUri) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                isPlaying = false
                runCatching {
                    val mp = playerHolder[0]
                    if (mp != null && mp.isPlaying) mp.pause()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { playerHolder[0]?.stop() }
            runCatching { playerHolder[0]?.release() }
            playerHolder[0] = null
            runCatching { surfaceHolder[0]?.release() }
            surfaceHolder[0] = null
        }
    }

    // Apply play/pause & mute state cleanly to active MediaPlayer
    LaunchedEffect(isPlaying, isPrepared, playableVideoUri) {
        val mp = playerHolder[0] ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        runCatching {
            if (isPlaying && !mp.isPlaying) {
                mp.start()
            } else if (!isPlaying && mp.isPlaying) {
                mp.pause()
            }
        }
    }

    LaunchedEffect(isMuted, isPrepared, playableVideoUri) {
        val mp = playerHolder[0] ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        val vol = if (isMuted) 0f else 1f
        runCatching { mp.setVolume(vol, vol) }
    }

    // Poll progress ONLY while actively playing (zero CPU cost when paused/scrolling!)
    LaunchedEffect(isPlaying, isPrepared, playableVideoUri) {
        while (isPlaying && isPrepared) {
            val mp = playerHolder[0] ?: break
            runCatching {
                val dur = mp.duration.coerceAtLeast(1)
                val pos = mp.currentPosition.coerceIn(0, dur)
                totalDurationMs = dur
                currentPosMs = pos
                progressFraction = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            }
            delay(220)
        }
    }

    Box(
        modifier = modifier
            .background(Color(0xFF13111E))
            .clickable(enabled = onDoubleTap == null && playableVideoUri != null) {
                if (!hasPlaybackError) {
                    isPlaying = !isPlaying
                }
            }
            .testTag("bable_video_player"),
    ) {
        // 1. Hardware TextureView keyed strictly by video URI (re-binds cleanly when switching videos or recycling cards)
        if (playableVideoUri != null && !hasPlaybackError && (isPlaying || isPrepared)) {
            key(playableVideoUri) {
                AndroidView(
                    factory = { viewCtx ->
                        TextureView(viewCtx).apply {
                            val textureView = this
                            isOpaque = false
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                override fun onSurfaceTextureAvailable(
                                    surfaceTexture: SurfaceTexture,
                                    width: Int,
                                    height: Int,
                                ) {
                                    isBuffering = true
                                    val surface = Surface(surfaceTexture)
                                    surfaceHolder[0] = surface
                                    runCatching {
                                        val mp = MediaPlayer().apply {
                                            setAudioAttributes(
                                                AudioAttributes.Builder()
                                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                                                    .build(),
                                            )
                                            val parsed = Uri.parse(playableVideoUri)
                                            if (parsed.scheme == "file" && !parsed.path.isNullOrBlank()) {
                                                setDataSource(parsed.path)
                                            } else {
                                                setDataSource(context, parsed)
                                            }
                                            setSurface(surface)
                                            isLooping = true
                                            val vol = if (latestIsMuted) 0f else 1f
                                            setVolume(vol, vol)
                                            setOnVideoSizeChangedListener { _, vidW, vidH ->
                                                applyCenterCropMatrix(textureView, textureView.width, textureView.height, vidW, vidH)
                                            }
                                            setOnInfoListener { _, what, _ ->
                                                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                                                    hasRenderedFirstFrame = true
                                                    isBuffering = false
                                                }
                                                false
                                            }
                                            setOnPreparedListener { readyPlayer ->
                                                isBuffering = false
                                                isPrepared = true
                                                totalDurationMs = readyPlayer.duration.coerceAtLeast(0)
                                                val v = if (latestIsMuted) 0f else 1f
                                                readyPlayer.setVolume(v, v)
                                                applyCenterCropMatrix(
                                                    textureView,
                                                    textureView.width.takeIf { it > 0 } ?: width,
                                                    textureView.height.takeIf { it > 0 } ?: height,
                                                    readyPlayer.videoWidth,
                                                    readyPlayer.videoHeight,
                                                )
                                                if (latestIsPlaying) {
                                                    readyPlayer.start()
                                                    hasRenderedFirstFrame = true
                                                }
                                            }
                                            setOnErrorListener { _, what, extra ->
                                                Log.w("BableVideoPlayer", "MediaPlayer error ($what/$extra) for $playableVideoUri")
                                                isBuffering = false
                                                isPlaying = false
                                                hasPlaybackError = true
                                                true
                                            }
                                            prepareAsync()
                                        }
                                        playerHolder[0] = mp
                                    }.onFailure { err ->
                                        Log.w("BableVideoPlayer", "Video init failed: ${err.message}")
                                        isBuffering = false
                                        isPlaying = false
                                        hasPlaybackError = true
                                    }
                                }

                                override fun onSurfaceTextureSizeChanged(
                                    surfaceTexture: SurfaceTexture,
                                    width: Int,
                                    height: Int,
                                ) {
                                    val mp = playerHolder[0] ?: return
                                    if (isPrepared) {
                                        applyCenterCropMatrix(this@apply, width, height, mp.videoWidth, mp.videoHeight)
                                    }
                                }

                                override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                                    runCatching { playerHolder[0]?.stop() }
                                    runCatching { playerHolder[0]?.release() }
                                    playerHolder[0] = null
                                    runCatching { surfaceHolder[0]?.release() }
                                    surfaceHolder[0] = null
                                    isPrepared = false
                                    hasRenderedFirstFrame = false
                                    return true
                                }

                                override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // 2. Crisp Poster Thumbnail (shown before first frame renders or if local file unavailable on another device)
        if (!hasRenderedFirstFrame || !isPrepared || hasPlaybackError) {
            if (posterMedia != null) {
                BableMediaView(
                    media = posterMedia,
                    contentDescription = "Video preview",
                    filterTag = filterTag,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF1F1B33), Color(0xFF2B2246)),
                            ),
                        ),
                )
            }
        }

        // 3. Subtle Bottom Readability Gradient
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Transparent, Color(0x8814121F)),
                    ),
                ),
        )

        // 4. Center Play / Pause / Buffering Control
        AnimatedVisibility(
            visible = !isPlaying || isBuffering || hasPlaybackError || playableVideoUri == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color(0xAA1B1829))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                    .clickable(enabled = playableVideoUri != null) {
                        if (hasPlaybackError) {
                            hasPlaybackError = false
                        }
                        isPlaying = !isPlaying
                    }
                    .testTag("video_play_toggle"),
                contentAlignment = Alignment.Center,
            ) {
                if (isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.White,
                        strokeWidth = 2.2.dp,
                    )
                } else {
                    BableDimensionalIcon(
                        type = if (isPlaying) BableIconType.PAUSE else BableIconType.PLAY,
                        size = 24.dp,
                        selected = true,
                        accentColor = Color.White,
                        contentDescription = if (isPlaying) "Pause video" else "Play video",
                    )
                }
            }
        }

        // Invisible tap overlay when playing so tapping anywhere pauses cleanly
        if (isPlaying && !isBuffering) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { isPlaying = false },
            )
        }

        // 5. Top-Right Mute / Unmute Audio Toggle (when video is playable)
        if (playableVideoUri != null && !hasPlaybackError) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { isMuted = !isMuted }
                    .testTag("video_mute_toggle"),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0x99161422))
                        .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = if (isMuted) "Unmute video" else "Mute video",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // 6. Bottom Progress Bar & Real Duration / Status Label
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(3.5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.30f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                        .height(3.5.dp)
                        .clip(CircleShape)
                        .background(tokens.primary),
                )
            }
            val timeText = when {
                localFileMissing -> durationLabel ?: "Clip on uploader's device"
                hasPlaybackError -> "Tap to retry"
                isBuffering -> "Loading…"
                isPrepared && totalDurationMs > 0 -> {
                    val remainingMs = (totalDurationMs - currentPosMs).coerceAtLeast(0).toLong()
                    if (isPlaying) BableMediaPersistence.formatDurationMs(remainingMs)
                    else BableMediaPersistence.formatDurationMs(totalDurationMs.toLong())
                }
                else -> durationLabel ?: "Video"
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(BableRadii.pill))
                    .background(Color(0x8814121F))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
            }
        }
    }
}

private fun applyCenterCropMatrix(
    textureView: TextureView,
    viewWidth: Int,
    viewHeight: Int,
    videoWidth: Int,
    videoHeight: Int,
) {
    if (viewWidth <= 0 || viewHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) return
    val viewRatio = viewWidth.toFloat() / viewHeight.toFloat()
    val videoRatio = videoWidth.toFloat() / videoHeight.toFloat()
    var scaleX = 1f
    var scaleY = 1f
    if (videoRatio > viewRatio) {
        scaleX = videoRatio / viewRatio
    } else {
        scaleY = viewRatio / videoRatio
    }
    val matrix = Matrix().apply {
        setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
    }
    textureView.setTransform(matrix)
}
