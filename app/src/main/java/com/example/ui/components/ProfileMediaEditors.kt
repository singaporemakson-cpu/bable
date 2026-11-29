package com.example.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.media.ProfileMediaProcessor
import com.example.ui.icons.BableIconType
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableAmbientAura
import com.example.ui.theme.bableLuminousEdge
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * Interactive circular photo crop & position editor with pinch/pan gestures + zoom slider.
 * Exports a crisp 640x640 optimized JPEG stored inside app internal profile_media storage.
 */
@Composable
fun PhotoCropEditorDialog(
    sourceUri: Uri,
    onDismiss: () -> Unit,
    onCropped: (savedPhotoUri: String) -> Unit,
) {
    val tokens = BableThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var previewBitmap by remember(sourceUri) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(sourceUri) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var zoom by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(sourceUri) {
        isLoading = true
        errorMessage = null
        val bmp = ProfileMediaProcessor.loadPreviewBitmap(context, sourceUri)
        previewBitmap = bmp
        if (bmp == null) {
            errorMessage = "Could not load selected photo. Please try another image."
        }
        isLoading = false
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .testTag("photo_crop_editor"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BableIconCircleButton(
                    icon = BableIconType.CLOSE,
                    contentDescription = "Cancel photo crop",
                    onClick = { if (!isSaving) onDismiss() },
                )
                Text(
                    text = "Position & Crop",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.textPrimary,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(BableRadii.pill))
                        .clickable(enabled = !isSaving) {
                            zoom = 1f
                            offsetX = 0f
                            offsetY = 0f
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.primary,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "Pinch or drag to frame your circular profile avatar.",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
            )
            Spacer(Modifier.height(18.dp))

            // Interactive circular crop frame
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(BableRadii.xl))
                    .background(tokens.surfaceElevated)
                    .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.xl))
                    .onSizeChanged { viewportSize = it }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, gestureZoom, _ ->
                            val nextZoom = (zoom * gestureZoom).coerceIn(1f, 3.2f)
                            val maxPan = (viewportSize.width * 0.45f) * (nextZoom - 0.85f).coerceAtLeast(0.15f)
                            zoom = nextZoom
                            offsetX = (offsetX + pan.x).coerceIn(-maxPan, maxPan)
                            offsetY = (offsetY + pan.y).coerceIn(-maxPan, maxPan)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                when {
                    isLoading -> CircularProgressIndicator(color = tokens.primary)
                    previewBitmap != null -> {
                        Image(
                            bitmap = previewBitmap!!.asImageBitmap(),
                            contentDescription = "Profile photo preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = zoom
                                    scaleY = zoom
                                    translationX = offsetX
                                    translationY = offsetY
                                },
                        )
                        // Circular aperture mask with subtle luminous ring
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
                        ) {
                            val radius = min(size.width, size.height) * 0.43f
                            drawRect(Color.Black.copy(alpha = 0.56f))
                            drawCircle(
                                color = Color.Transparent,
                                radius = radius,
                                center = Offset(size.width / 2f, size.height / 2f),
                                blendMode = BlendMode.Clear,
                            )
                            drawCircle(
                                color = tokens.primary.copy(alpha = 0.85f),
                                radius = radius,
                                center = Offset(size.width / 2f, size.height / 2f),
                                style = Stroke(width = 2.4.dp.toPx()),
                            )
                        }
                    }
                    else -> {
                        Text(
                            text = errorMessage ?: "Unable to preview image",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.accentRose,
                            modifier = Modifier.padding(24.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Accessible zoom slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Zoom",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.textSecondary,
                )
                Slider(
                    value = zoom,
                    onValueChange = { zoom = it },
                    valueRange = 1f..3.2f,
                    colors = SliderDefaults.colors(
                        thumbColor = tokens.primary,
                        activeTrackColor = tokens.primary,
                        inactiveTrackColor = tokens.surfaceSubtle,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${String.format("%.1f", zoom)}x",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.textPrimary,
                )
            }

            if (errorMessage != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.accentRose,
                )
            }

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BablePillButton(
                    text = "Cancel",
                    filled = false,
                    enabled = !isSaving,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                BablePillButton(
                    text = if (isSaving) "Saving…" else "Save Photo",
                    filled = true,
                    enabled = !isLoading && !isSaving && previewBitmap != null,
                    onClick = {
                        scope.launch {
                            isSaving = true
                            errorMessage = null
                            val sidePx = min(viewportSize.width, viewportSize.height).coerceAtLeast(1).toFloat()
                            val res = ProfileMediaProcessor.cropAndSaveProfilePhoto(
                                context = context,
                                sourceUri = sourceUri,
                                zoom = zoom,
                                offsetXFraction = offsetX / sidePx,
                                offsetYFraction = offsetY / sidePx,
                            )
                            isSaving = false
                            res.onSuccess { savedUri ->
                                onCropped(savedUri)
                            }.onFailure { err ->
                                errorMessage = err.message ?: "Failed to save cropped photo."
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("apply_photo_crop_button"),
                )
            }
        }
    }
}

/**
 * 10-Second Profile Video Trimmer & Cover Frame Picker.
 * Strictly enforces <= 10.0s clip duration, previews muted inside a circular avatar mask,
 * lets the user choose a static cover frame, and exports an optimized silent MP4 + JPEG cover.
 */
@Composable
fun ProfileVideoTrimmerDialog(
    sourceUri: Uri,
    onDismiss: () -> Unit,
    onTrimmed: (ProfileMediaProcessor.TrimmedProfileVideo) -> Unit,
) {
    val tokens = BableThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var metadata by remember(sourceUri) { mutableStateOf<ProfileMediaProcessor.VideoMetadata?>(null) }
    var thumbnails by remember(sourceUri) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var coverPreview by remember(sourceUri) { mutableStateOf<Bitmap?>(null) }
    var isAnalyzing by remember(sourceUri) { mutableStateOf(true) }
    var isExporting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var startMs by remember(sourceUri) { mutableLongStateOf(0L) }
    var endMs by remember(sourceUri) { mutableLongStateOf(0L) }
    var coverTimeMs by remember(sourceUri) { mutableLongStateOf(0L) }
    var isPreviewPlaying by remember { mutableStateOf(true) }

    LaunchedEffect(sourceUri) {
        isAnalyzing = true
        errorMessage = null
        val meta = ProfileMediaProcessor.inspectVideoMetadata(context, sourceUri)
        metadata = meta
        if (!meta.isSupported || meta.durationMs < ProfileMediaProcessor.MIN_PROFILE_VIDEO_MS) {
            errorMessage = meta.errorMessage ?: "Video must be at least 1 second long."
            isAnalyzing = false
            return@LaunchedEffect
        }
        startMs = 0L
        endMs = min(meta.durationMs, ProfileMediaProcessor.MAX_PROFILE_VIDEO_MS)
        coverTimeMs = startMs
        thumbnails = ProfileMediaProcessor.extractVideoThumbnails(context, sourceUri, 8, meta.durationMs)
        coverPreview = ProfileMediaProcessor.extractVideoFrameAt(context, sourceUri, coverTimeMs)
        isAnalyzing = false
    }

    LaunchedEffect(coverTimeMs, sourceUri, isAnalyzing) {
        if (!isAnalyzing && metadata?.isSupported == true) {
            coverPreview = ProfileMediaProcessor.extractVideoFrameAt(context, sourceUri, coverTimeMs)
        }
    }

    val totalMs = metadata?.durationMs ?: 0L
    val clipDurationMs = (endMs - startMs).coerceAtLeast(0L)
    val exceededMaxSource = totalMs > ProfileMediaProcessor.MAX_PROFILE_VIDEO_MS
    val rangeError = if (totalMs > 0L) ProfileMediaProcessor.validateProfileVideoRange(startMs, endMs, totalMs) else null

    Dialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .testTag("video_trimmer_dialog"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BableIconCircleButton(
                    icon = BableIconType.CLOSE,
                    contentDescription = "Cancel video trim",
                    onClick = { if (!isExporting) onDismiss() },
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "10-Second Profile Video",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary,
                    )
                    Text(
                        text = "Muted loop · Max 10.0s",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary,
                    )
                }
                BableIconCircleButton(
                    icon = if (isPreviewPlaying) BableIconType.PAUSE else BableIconType.PLAY,
                    contentDescription = if (isPreviewPlaying) "Pause preview" else "Play preview",
                    selected = isPreviewPlaying,
                    onClick = { isPreviewPlaying = !isPreviewPlaying },
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when {
                    isAnalyzing -> {
                        Spacer(Modifier.height(48.dp))
                        CircularProgressIndicator(color = tokens.primary)
                        Text(
                            text = "Analyzing video duration & frames…",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                        )
                    }
                    metadata == null || !metadata!!.isSupported -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(BableRadii.lg))
                                .background(tokens.accentRoseSoft)
                                .padding(18.dp),
                        ) {
                            Text(
                                text = errorMessage ?: "Unable to open this video.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.accentRose,
                            )
                        }
                    }
                    else -> {
                        if (exceededMaxSource) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(BableRadii.md))
                                    .background(tokens.primarySoft)
                                    .border(1.dp, tokens.primary.copy(alpha = 0.4f), RoundedCornerShape(BableRadii.md))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = "Original video is ${formatSeconds(totalMs)}. Trim a highlight up to 10.0s below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textPrimary,
                                )
                            }
                        }

                        // Circular Live Muted Avatar Video Preview
                        Box(
                            modifier = Modifier
                                .bableAmbientAura(
                                    active = true,
                                    color = tokens.primary,
                                    spread = 20.dp,
                                    alphaMultiplier = 0.85f,
                                )
                                .size(152.dp)
                                .clip(CircleShape)
                                .border(2.2.dp, tokens.primary.copy(alpha = 0.75f), CircleShape)
                                .background(tokens.surfaceElevated),
                            contentAlignment = Alignment.Center,
                        ) {
                            MutedLoopingVideoTexture(
                                videoUri = sourceUri.toString(),
                                trimStartMs = startMs,
                                trimEndMs = endMs,
                                isPlaying = isPreviewPlaying,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        // Clip duration pill
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(BableRadii.pill))
                                    .background(tokens.surfaceElevated)
                                    .bableLuminousEdge(BableRadii.pill, active = true)
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = "Selected: ${formatSeconds(clipDurationMs)} / 10.0s",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (rangeError == null) tokens.primary else tokens.accentRose,
                                )
                            }
                            Text(
                                text = "${formatSeconds(startMs)} – ${formatSeconds(endMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary,
                            )
                        }

                        // Visual Filmstrip + Strict <=10s Range Trimmer
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(BableRadii.lg))
                                .background(tokens.surface)
                                .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.lg))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Trim Segment (Max 10s)",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.textPrimary,
                            )
                            if (thumbnails.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(BableRadii.sm))
                                        .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.sm)),
                                ) {
                                    thumbnails.forEach { thumb ->
                                        Image(
                                            bitmap = thumb.asImageBitmap(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxSize(),
                                        )
                                    }
                                }
                            }
                            val maxSlider = totalMs.coerceAtLeast(ProfileMediaProcessor.MIN_PROFILE_VIDEO_MS).toFloat()
                            RangeSlider(
                                value = startMs.toFloat()..endMs.toFloat().coerceAtLeast(startMs.toFloat()),
                                onValueChange = { range ->
                                    val requestedStart = range.start.roundToLong().coerceIn(0L, totalMs)
                                    val requestedEnd = range.endInclusive.roundToLong().coerceIn(0L, totalMs)
                                    val span = requestedEnd - requestedStart
                                    if (span > ProfileMediaProcessor.MAX_PROFILE_VIDEO_MS) {
                                        // Slide window cleanly keeping strict 10-second cap
                                        if (requestedStart != startMs) {
                                            val newEnd = (requestedStart + ProfileMediaProcessor.MAX_PROFILE_VIDEO_MS).coerceAtMost(totalMs)
                                            startMs = (newEnd - ProfileMediaProcessor.MAX_PROFILE_VIDEO_MS).coerceAtLeast(0L)
                                            endMs = newEnd
                                        } else {
                                            val newStart = (requestedEnd - ProfileMediaProcessor.MAX_PROFILE_VIDEO_MS).coerceAtLeast(0L)
                                            startMs = newStart
                                            endMs = requestedEnd
                                        }
                                    } else {
                                        val (s, e) = ProfileMediaProcessor.clampTrimWindow(requestedStart, requestedEnd, totalMs)
                                        startMs = s
                                        endMs = e
                                    }
                                    coverTimeMs = coverTimeMs.coerceIn(startMs, endMs)
                                },
                                valueRange = 0f..maxSlider,
                                colors = SliderDefaults.colors(
                                    thumbColor = tokens.primary,
                                    activeTrackColor = tokens.primary,
                                    inactiveTrackColor = tokens.surfaceSubtle,
                                ),
                            )
                        }

                        // Cover Frame / Static Fallback Thumbnail Selector
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(BableRadii.lg))
                                .background(tokens.surface)
                                .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.lg))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Cover Frame Thumbnail",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = tokens.textPrimary,
                                    )
                                    Text(
                                        text = "Shown as static fallback when video is paused or in feeds",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textSecondary,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, tokens.primary, CircleShape)
                                        .background(tokens.surfaceElevated),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    coverPreview?.let { bmp ->
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Selected cover frame",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            }

                            if (thumbnails.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    itemsIndexed(thumbnails) { idx, thumb ->
                                        val sampleMs = if (thumbnails.size > 1) {
                                            startMs + ((endMs - startMs) * idx) / (thumbnails.size - 1)
                                        } else {
                                            startMs
                                        }
                                        val selected = kotlin.math.abs(coverTimeMs - sampleMs) <= ((endMs - startMs) / thumbnails.size.coerceAtLeast(1) + 200L)
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(BableRadii.sm))
                                                .border(
                                                    width = if (selected) 2.2.dp else 1.dp,
                                                    color = if (selected) tokens.primary else tokens.borderSubtle,
                                                    shape = RoundedCornerShape(BableRadii.sm),
                                                )
                                                .clickable { coverTimeMs = sampleMs },
                                        ) {
                                            Image(
                                                bitmap = thumb.asImageBitmap(),
                                                contentDescription = "Cover option ${idx + 1}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                }
                            }

                            if (endMs > startMs) {
                                Slider(
                                    value = coverTimeMs.coerceIn(startMs, endMs).toFloat(),
                                    onValueChange = { coverTimeMs = it.roundToLong().coerceIn(startMs, endMs) },
                                    valueRange = startMs.toFloat()..endMs.toFloat(),
                                    colors = SliderDefaults.colors(
                                        thumbColor = tokens.primary,
                                        activeTrackColor = tokens.primary,
                                        inactiveTrackColor = tokens.surfaceSubtle,
                                    ),
                                )
                            }
                        }

                        if (errorMessage != null || rangeError != null) {
                            Text(
                                text = errorMessage ?: rangeError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.accentRose,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BablePillButton(
                    text = "Cancel",
                    filled = false,
                    enabled = !isExporting,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                BablePillButton(
                    text = if (isExporting) "Optimizing…" else "Use Profile Video",
                    filled = true,
                    enabled = !isAnalyzing && !isExporting && metadata?.isSupported == true && rangeError == null,
                    onClick = {
                        scope.launch {
                            isExporting = true
                            errorMessage = null
                            val result = ProfileMediaProcessor.trimAndSaveProfileVideo(
                                context = context,
                                sourceUri = sourceUri,
                                startMs = startMs,
                                endMs = endMs,
                                coverTimeMs = coverTimeMs,
                            )
                            isExporting = false
                            result.onSuccess { trimmed ->
                                onTrimmed(trimmed)
                            }.onFailure { err ->
                                errorMessage = err.message ?: "Could not process profile video."
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_trimmed_video_button"),
                )
            }
        }
    }
}

private fun formatSeconds(ms: Long): String {
    val sec = ms.coerceAtLeast(0L) / 1000f
    return String.format("%.1fs", sec)
}
