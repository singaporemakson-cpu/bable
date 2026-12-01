package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.util.Log
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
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
import java.io.FileInputStream
import kotlinx.coroutines.delay

/**
 * Reliable, hardware-accelerated video player for Bable feed posts and Create Post previews.
 * - Uses TextureView (isOpaque = true) + MediaPlayer with FileDescriptor / AssetFileDescriptor binding
 * - Always displays the real first frame while loading (from posterUri or local MediaMetadataRetriever fallback)
 * - Detects true decoded frame arrival via MEDIA_INFO_VIDEO_RENDERING_START + onSurfaceTextureUpdated + playback tick
 *   so videos NEVER flash black and NEVER stay frozen underneath a stuck poster
 * - Applies center-crop transform strictly on the UI thread across prepare, resize, and video-size callbacks
 * - Clean single-layer tap-to-play/pause + 48dp mute toggle + lifecycle pause/resume & scroll-off release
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

    // Explicit poster if present in Firestore/CreatePost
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

    // Automatic first-frame bitmap fallback whenever posterMedia is absent so loading NEVER shows a black box
    val extractedFirstFrame by produceState<Bitmap?>(initialValue = null, playableVideoUri, posterMedia) {
        value = if (posterMedia == null && playableVideoUri != null) {
            BableMediaPersistence.extractFirstFrameBitmap(context, playableVideoUri)
        } else {
            null
        }
    }

    var retryNonce by remember(playableVideoUri) { mutableIntStateOf(0) }
    var isPlaying by remember(playableVideoUri) { mutableStateOf(autoPlay && playableVideoUri != null) }
    var wasPlayingBeforePause by remember(playableVideoUri) { mutableStateOf(false) }
    var isBuffering by remember(playableVideoUri) { mutableStateOf(playableVideoUri != null) }
    var isMuted by remember(playableVideoUri) { mutableStateOf(initiallyMuted) }
    var isPrepared by remember(playableVideoUri) { mutableStateOf(false) }
    var hasRenderedFirstFrame by remember(playableVideoUri) { mutableStateOf(false) }
    var hasPlaybackError by remember(playableVideoUri) { mutableStateOf(false) }
    var progressFraction by remember(playableVideoUri) { mutableFloatStateOf(0f) }
    var currentPosMs by remember(playableVideoUri) { mutableIntStateOf(0) }
    var totalDurationMs by remember(playableVideoUri) { mutableIntStateOf(0) }

    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestIsMuted by rememberUpdatedState(isMuted)

    val playerHolder = remember(playableVideoUri, retryNonce) { arrayOfNulls<MediaPlayer>(1) }
    val surfaceHolder = remember(playableVideoUri, retryNonce) { arrayOfNulls<Surface>(1) }

    // Pause cleanly on backgrounding, resume cleanly on foregrounding, release on dispose
    DisposableEffect(lifecycleOwner, playableVideoUri, retryNonce) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    wasPlayingBeforePause = latestIsPlaying
                    isPlaying = false
                    runCatching {
                        val mp = playerHolder[0]
                        if (mp != null && mp.isPlaying) mp.pause()
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (wasPlayingBeforePause && playableVideoUri != null && !hasPlaybackError) {
                        wasPlayingBeforePause = false
                        isPlaying = true
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            releasePlayer(playerHolder, surfaceHolder)
        }
    }

    // Apply play/pause cleanly to prepared MediaPlayer
    LaunchedEffect(isPlaying, isPrepared, playableVideoUri, retryNonce) {
        val mp = playerHolder[0] ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        runCatching {
            if (isPlaying) {
                val vol = if (latestIsMuted) 0f else 1f
                mp.setVolume(vol, vol)
                if (!mp.isPlaying) mp.start()
            } else {
                if (mp.isPlaying) mp.pause()
            }
        }.onFailure { err ->
            Log.w("BableVideoPlayer", "Play/pause transition error: ${err.message}")
        }
    }

    // Apply mute state cleanly
    LaunchedEffect(isMuted, isPrepared, playableVideoUri, retryNonce) {
        val mp = playerHolder[0] ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        val vol = if (isMuted) 0f else 1f
        runCatching { mp.setVolume(vol, vol) }
    }

    // Poll progress ONLY while actively playing (zero CPU overhead when paused/scrolling)
    LaunchedEffect(isPlaying, isPrepared, playableVideoUri, retryNonce) {
        while (isPlaying && isPrepared) {
            val mp = playerHolder[0] ?: break
            runCatching {
                val dur = mp.duration.coerceAtLeast(1)
                val pos = mp.currentPosition.coerceIn(0, dur)
                totalDurationMs = dur
                currentPosMs = pos
                progressFraction = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                if (mp.isPlaying && pos > 0 && !hasRenderedFirstFrame) {
                    hasRenderedFirstFrame = true
                    isBuffering = false
                }
            }
            delay(180)
        }
    }

    // Smooth cross-dissolve of the first-frame poster once real video frames are actively rendering
    val showPosterOverlay = !hasRenderedFirstFrame || !isPrepared || hasPlaybackError
    val posterAlpha by animateFloatAsState(
        targetValue = if (showPosterOverlay) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "video_poster_alpha",
    )

    val tapInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .background(Color(0xFF13111E))
            .clickable(
                enabled = onDoubleTap == null && playableVideoUri != null,
                interactionSource = tapInteraction,
                indication = null,
            ) {
                if (hasPlaybackError) {
                    hasPlaybackError = false
                    hasRenderedFirstFrame = false
                    isPrepared = false
                    isBuffering = true
                    isPlaying = true
                    retryNonce += 1
                } else {
                    isPlaying = !isPlaying
                }
            }
            .testTag("bable_video_player"),
    ) {
        // 1. Always-mounted hardware TextureView whenever video is playable (zero delayed attach lag)
        if (playableVideoUri != null && !hasPlaybackError) {
            key(playableVideoUri, retryNonce) {
                AndroidView(
                    factory = { viewCtx ->
                        TextureView(viewCtx).apply {
                            val textureView = this
                            // Opaque fast-path prevents HWUI black-compositing bugs on Mali/Adreno GPUs
                            isOpaque = true
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                override fun onSurfaceTextureAvailable(
                                    surfaceTexture: SurfaceTexture,
                                    width: Int,
                                    height: Int,
                                ) {
                                    isBuffering = true
                                    isPrepared = false
                                    hasRenderedFirstFrame = false
                                    releasePlayer(playerHolder, surfaceHolder)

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
                                            bindDataSourceSafely(context, this, playableVideoUri)
                                            setSurface(surface)
                                            isLooping = true
                                            val vol = if (latestIsMuted) 0f else 1f
                                            setVolume(vol, vol)

                                            setOnVideoSizeChangedListener { _, vidW, vidH ->
                                                if (vidW > 0 && vidH > 0) {
                                                    textureView.post {
                                                        applyCenterCropMatrix(
                                                            textureView = textureView,
                                                            viewWidth = textureView.width.takeIf { it > 0 } ?: width,
                                                            viewHeight = textureView.height.takeIf { it > 0 } ?: height,
                                                            videoWidth = vidW,
                                                            videoHeight = vidH,
                                                        )
                                                    }
                                                }
                                            }

                                            setOnInfoListener { _, what, _ ->
                                                when (what) {
                                                    MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START -> {
                                                        hasRenderedFirstFrame = true
                                                        isBuffering = false
                                                    }
                                                    MediaPlayer.MEDIA_INFO_BUFFERING_START -> {
                                                        isBuffering = true
                                                    }
                                                    MediaPlayer.MEDIA_INFO_BUFFERING_END -> {
                                                        isBuffering = false
                                                    }
                                                }
                                                false
                                            }

                                            setOnPreparedListener { readyPlayer ->
                                                isPrepared = true
                                                totalDurationMs = readyPlayer.duration.coerceAtLeast(0)
                                                val v = if (latestIsMuted) 0f else 1f
                                                readyPlayer.setVolume(v, v)
                                                textureView.post {
                                                    applyCenterCropMatrix(
                                                        textureView = textureView,
                                                        viewWidth = textureView.width.takeIf { it > 0 } ?: width,
                                                        viewHeight = textureView.height.takeIf { it > 0 } ?: height,
                                                        videoWidth = readyPlayer.videoWidth,
                                                        videoHeight = readyPlayer.videoHeight,
                                                    )
                                                }
                                                if (latestIsPlaying) {
                                                    readyPlayer.start()
                                                } else {
                                                    // Pre-warm frame 0 onto the surface so first-frame display is instant
                                                    runCatching { readyPlayer.seekTo(1) }
                                                    isBuffering = false
                                                }
                                            }

                                            setOnErrorListener { _, what, extra ->
                                                Log.w("BableVideoPlayer", "MediaPlayer error ($what/$extra) for $playableVideoUri")
                                                isBuffering = false
                                                isPlaying = false
                                                isPrepared = false
                                                hasPlaybackError = true
                                                true
                                            }

                                            prepareAsync()
                                        }
                                        playerHolder[0] = mp
                                    }.onFailure { err ->
                                        Log.w("BableVideoPlayer", "Video init failed for $playableVideoUri: ${err.message}")
                                        isBuffering = false
                                        isPlaying = false
                                        isPrepared = false
                                        hasPlaybackError = true
                                    }
                                }

                                override fun onSurfaceTextureSizeChanged(
                                    surfaceTexture: SurfaceTexture,
                                    width: Int,
                                    height: Int,
                                ) {
                                    val mp = playerHolder[0] ?: return
                                    if (isPrepared && mp.videoWidth > 0 && mp.videoHeight > 0) {
                                        textureView.post {
                                            applyCenterCropMatrix(textureView, width, height, mp.videoWidth, mp.videoHeight)
                                        }
                                    }
                                }

                                override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                                    releasePlayer(playerHolder, surfaceHolder)
                                    isPrepared = false
                                    hasRenderedFirstFrame = false
                                    return true
                                }

                                override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) {
                                    // Fires on EVERY real decoded frame across all OEMs (Samsung/OnePlus/Realme/Pixel)
                                    if (isPrepared && !hasRenderedFirstFrame) {
                                        hasRenderedFirstFrame = true
                                        isBuffering = false
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // 2. First-Frame Poster Layer (dissolves cleanly once real decoded video frames are live)
        if (posterAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = posterAlpha },
            ) {
                when {
                    posterMedia != null -> {
                        BableMediaView(
                            media = posterMedia,
                            contentDescription = "Video first frame preview",
                            filterTag = filterTag,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    extractedFirstFrame != null -> {
                        Image(
                            bitmap = extractedFirstFrame!!.asImageBitmap(),
                            contentDescription = "Video first frame preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    else -> {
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

        // 4. Center Play / Buffering / Retry Control (visible when paused, loading, or error)
        AnimatedVisibility(
            visible = !isPlaying || (isBuffering && !hasRenderedFirstFrame) || hasPlaybackError || playableVideoUri == null,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(140)),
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
                            hasRenderedFirstFrame = false
                            isPrepared = false
                            isBuffering = true
                            isPlaying = true
                            retryNonce += 1
                        } else {
                            isPlaying = !isPlaying
                        }
                    }
                    .testTag("video_play_toggle"),
                contentAlignment = Alignment.Center,
            ) {
                if (isBuffering && isPlaying && !hasPlaybackError) {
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

        // 5. Top-Right Mute / Unmute Audio Toggle (48dp accessibility touch target)
        if (playableVideoUri != null && !hasPlaybackError) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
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
                isBuffering && !hasRenderedFirstFrame -> durationLabel ?: "Loading…"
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

private fun bindDataSourceSafely(
    context: Context,
    mediaPlayer: MediaPlayer,
    uriString: String,
) {
    val parsed = Uri.parse(uriString)
    when (parsed.scheme) {
        "file" -> {
            val path = parsed.path
            if (!path.isNullOrBlank()) {
                FileInputStream(File(path)).use { fis ->
                    mediaPlayer.setDataSource(fis.fd)
                }
            } else {
                mediaPlayer.setDataSource(context, parsed)
            }
        }
        "content" -> {
            val boundWithAfd = runCatching {
                context.contentResolver.openAssetFileDescriptor(parsed, "r")?.use { afd ->
                    if (afd.declaredLength < 0L) {
                        mediaPlayer.setDataSource(afd.fileDescriptor)
                    } else {
                        mediaPlayer.setDataSource(afd.fileDescriptor, afd.startOffset, afd.declaredLength)
                    }
                    true
                } ?: false
            }.getOrDefault(false)
            if (!boundWithAfd) {
                mediaPlayer.setDataSource(context, parsed)
            }
        }
        else -> mediaPlayer.setDataSource(context, parsed)
    }
}

private fun releasePlayer(
    playerHolder: Array<MediaPlayer?>,
    surfaceHolder: Array<Surface?>,
) {
    val mp = playerHolder[0]
    playerHolder[0] = null
    if (mp != null) {
        runCatching { if (mp.isPlaying) mp.stop() }
        runCatching { mp.setSurface(null) }
        runCatching { mp.release() }
    }
    val surface = surfaceHolder[0]
    surfaceHolder[0] = null
    if (surface != null) {
        runCatching { surface.release() }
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
