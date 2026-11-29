package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Native Android media processing & profile validation helpers for Bable.
 * Handles FileProvider URIs, photo cropping & compression, strict 10-second profile video
 * duration enforcement, lossless video trimming (muted for avatar performance), and cover extraction.
 */
object ProfileMediaProcessor {

    const val MAX_PROFILE_VIDEO_MS: Long = 10_000L
    const val MIN_PROFILE_VIDEO_MS: Long = 1_000L
    const val MAX_DISPLAY_NAME_CHARS: Int = 40
    const val MAX_USERNAME_CHARS: Int = 24
    const val MIN_USERNAME_CHARS: Int = 3
    const val MAX_BIO_CHARS: Int = 160
    const val MAX_PRONOUNS_CHARS: Int = 24
    const val MAX_WEBSITE_CHARS: Int = 100

    private val USERNAME_REGEX = Regex("^[a-z0-9._]{3,24}$")

    data class VideoMetadata(
        val durationMs: Long,
        val width: Int,
        val height: Int,
        val rotationDegrees: Int,
        val isSupported: Boolean,
        val errorMessage: String? = null,
    )

    data class TrimmedProfileVideo(
        val videoUri: String,
        val coverUri: String?,
        val durationMs: Long,
        val trimStartMs: Long,
        val trimEndMs: Long,
    )

    // -------------------------------------------------------------------------
    // Pure Validation Helpers (used by EditBeingScreen & unit tests)
    // -------------------------------------------------------------------------

    fun validateDisplayName(raw: String): String? {
        val trimmed = raw.trim()
        return when {
            trimmed.isEmpty() -> "Display name cannot be empty."
            trimmed.length > MAX_DISPLAY_NAME_CHARS -> "Keep display name under $MAX_DISPLAY_NAME_CHARS characters."
            else -> null
        }
    }

    fun validateUsername(
        raw: String,
        takenUsernames: Set<String>,
        currentUsername: String,
    ): String? {
        val normalized = raw.trim().lowercase()
        return when {
            normalized.isEmpty() -> "Username is required."
            normalized.length < MIN_USERNAME_CHARS -> "Username must be at least $MIN_USERNAME_CHARS characters."
            normalized.length > MAX_USERNAME_CHARS -> "Username must be $MAX_USERNAME_CHARS characters or fewer."
            !USERNAME_REGEX.matches(normalized) -> "Use only lowercase letters, numbers, dots, or underscores."
            normalized.startsWith('.') || normalized.endsWith('.') || normalized.contains("..") ->
                "Dots cannot start, end, or repeat consecutively."
            normalized != currentUsername.lowercase() && takenUsernames.any { it.equals(normalized, ignoreCase = true) } ->
                "@$normalized is already taken on Bable."
            else -> null
        }
    }

    fun validateBio(raw: String): String? {
        return if (raw.length > MAX_BIO_CHARS) {
            "Bio must be $MAX_BIO_CHARS characters or fewer."
        } else {
            null
        }
    }

    fun validatePronouns(raw: String): String? {
        return if (raw.trim().length > MAX_PRONOUNS_CHARS) {
            "Pronouns must be $MAX_PRONOUNS_CHARS characters or fewer."
        } else {
            null
        }
    }

    fun validateWebsite(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.length > MAX_WEBSITE_CHARS) return "Website link is too long."
        if (trimmed.contains(" ")) return "Website link cannot contain spaces."
        val candidate = normalizeWebsiteUrl(trimmed)
        val hasDomain = candidate.removePrefix("https://").removePrefix("http://").contains(".")
        return if (!hasDomain) "Enter a valid website (e.g. aria.design)." else null
    }

    fun normalizeWebsiteUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun displayWebsiteLabel(raw: String): String {
        return raw.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .trimEnd('/')
    }

    fun validateProfileVideoRange(startMs: Long, endMs: Long, totalDurationMs: Long): String? {
        if (totalDurationMs <= 0L) return "Could not read video duration."
        val clipLen = endMs - startMs
        return when {
            startMs < 0L -> "Invalid trim start."
            endMs > totalDurationMs + 200L -> "Trim end exceeds video length."
            clipLen < MIN_PROFILE_VIDEO_MS -> "Profile video must be at least 1 second."
            clipLen > MAX_PROFILE_VIDEO_MS -> "Profile video cannot exceed 10 seconds."
            else -> null
        }
    }

    fun clampTrimWindow(startMs: Long, endMs: Long, totalDurationMs: Long): Pair<Long, Long> {
        if (totalDurationMs <= 0L) return 0L to 0L
        val safeStart = startMs.coerceIn(0L, (totalDurationMs - MIN_PROFILE_VIDEO_MS).coerceAtLeast(0L))
        val maxAllowedEnd = min(totalDurationMs, safeStart + MAX_PROFILE_VIDEO_MS)
        val minAllowedEnd = min(totalDurationMs, safeStart + MIN_PROFILE_VIDEO_MS)
        val safeEnd = endMs.coerceIn(minAllowedEnd, maxAllowedEnd)
        return safeStart to safeEnd
    }

    // -------------------------------------------------------------------------
    // FileProvider Capture URIs
    // -------------------------------------------------------------------------

    fun createTempCaptureUri(context: Context, isVideo: Boolean): Pair<Uri, File> {
        val cacheDir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
        val ext = if (isVideo) "mp4" else "jpg"
        val file = File(cacheDir, "bable_capture_${System.currentTimeMillis()}.$ext")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        return uri to file
    }

    private fun profileMediaDir(context: Context): File =
        File(context.filesDir, "profile_media").apply { mkdirs() }

    // -------------------------------------------------------------------------
    // Photo Cropping & Optimization
    // -------------------------------------------------------------------------

    suspend fun loadPreviewBitmap(
        context: Context,
        sourceUri: Uri,
        maxDimension: Int = 1080,
    ): Bitmap? = withContext(Dispatchers.IO) {
        decodeSampledOrientedBitmap(context, sourceUri, maxDimension)
    }

    suspend fun cropAndSaveProfilePhoto(
        context: Context,
        sourceUri: Uri,
        zoom: Float,
        offsetXFraction: Float,
        offsetYFraction: Float,
        outputSizePx: Int = 640,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decodeSampledOrientedBitmap(context, sourceUri, 1440)
                ?: error("Unable to open selected photo.")
            try {
                val safeZoom = zoom.coerceIn(1f, 3.5f)
                val baseSquare = min(bitmap.width, bitmap.height).toFloat()
                val cropSide = (baseSquare / safeZoom).coerceAtLeast(64f)

                val centerX = bitmap.width / 2f - offsetXFraction * cropSide
                val centerY = bitmap.height / 2f - offsetYFraction * cropSide

                val left = (centerX - cropSide / 2f).roundToInt().coerceIn(0, (bitmap.width - cropSide.roundToInt()).coerceAtLeast(0))
                val top = (centerY - cropSide / 2f).roundToInt().coerceIn(0, (bitmap.height - cropSide.roundToInt()).coerceAtLeast(0))
                val width = cropSide.roundToInt().coerceIn(1, bitmap.width - left)
                val height = cropSide.roundToInt().coerceIn(1, bitmap.height - top)

                val cropped = Bitmap.createBitmap(bitmap, left, top, width, height)
                val scaled = if (cropped.width != outputSizePx || cropped.height != outputSizePx) {
                    Bitmap.createScaledBitmap(cropped, outputSizePx, outputSizePx, true).also {
                        if (cropped != bitmap) cropped.recycle()
                    }
                } else {
                    cropped
                }

                val outFile = File(profileMediaDir(context), "avatar_photo_${System.currentTimeMillis()}.jpg")
                FileOutputStream(outFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                }
                if (scaled != bitmap) scaled.recycle()
                Uri.fromFile(outFile).toString()
            } finally {
                bitmap.recycle()
            }
        }
    }

    // -------------------------------------------------------------------------
    // 10-Second Video Inspection, Cover Frame Extraction & Lossless Trimming
    // -------------------------------------------------------------------------

    suspend fun inspectVideoMetadata(context: Context, uri: Uri): VideoMetadata = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (durationMs <= 0L) {
                VideoMetadata(0L, width, height, rotation, isSupported = false, errorMessage = "Unable to read video duration.")
            } else {
                VideoMetadata(durationMs, width, height, rotation, isSupported = true)
            }
        } catch (t: Throwable) {
            VideoMetadata(
                durationMs = 0L,
                width = 0,
                height = 0,
                rotationDegrees = 0,
                isSupported = false,
                errorMessage = "Unsupported or unreadable video format.",
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun extractVideoThumbnails(
        context: Context,
        uri: Uri,
        count: Int,
        durationMs: Long,
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        if (durationMs <= 0L || count <= 0) return@withContext emptyList()
        val retriever = MediaMetadataRetriever()
        val frames = mutableListOf<Bitmap>()
        try {
            retriever.setDataSource(context, uri)
            val step = durationMs.toDouble() / count.coerceAtLeast(1)
            for (i in 0 until count) {
                val timeUs = ((i * step + step * 0.35).toLong().coerceIn(0L, durationMs)) * 1000L
                val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (frame != null) {
                    val thumb = scaleDownBitmap(frame, 180)
                    if (thumb != frame) frame.recycle()
                    frames.add(thumb)
                }
            }
        } catch (_: Throwable) {
            // Best-effort thumbnail strip
        } finally {
            runCatching { retriever.release() }
        }
        frames
    }

    suspend fun extractVideoFrameAt(
        context: Context,
        uri: Uri,
        timeMs: Long,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val frame = retriever.getFrameAtTime(timeMs.coerceAtLeast(0L) * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: retriever.getFrameAtTime(timeMs.coerceAtLeast(0L) * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            frame?.let {
                val scaled = scaleDownBitmap(it, 640)
                if (scaled != it) it.recycle()
                scaled
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Enforces strict <= 10-second duration, strips audio track (muted lightweight profile video),
     * trims via native MediaExtractor + MediaMuxer, and saves the chosen cover frame JPEG.
     */
    suspend fun trimAndSaveProfileVideo(
        context: Context,
        sourceUri: Uri,
        startMs: Long,
        endMs: Long,
        coverTimeMs: Long,
    ): Result<TrimmedProfileVideo> = withContext(Dispatchers.IO) {
        runCatching {
            val meta = inspectVideoMetadata(context, sourceUri)
            require(meta.isSupported && meta.durationMs > 0L) {
                meta.errorMessage ?: "Could not load video."
            }

            val (clampedStart, clampedEnd) = clampTrimWindow(startMs, endMs, meta.durationMs)
            val validationError = validateProfileVideoRange(clampedStart, clampedEnd, meta.durationMs)
            require(validationError == null) { validationError ?: "Invalid trim range." }

            val outDir = profileMediaDir(context)
            val timestamp = System.currentTimeMillis()
            val outVideoFile = File(outDir, "avatar_video_$timestamp.mp4")

            val trimmedOk = runCatching {
                muxVideoTrackOnly(
                    context = context,
                    sourceUri = sourceUri,
                    outputPath = outVideoFile.absolutePath,
                    startUs = clampedStart * 1000L,
                    endUs = clampedEnd * 1000L,
                    rotationDegrees = meta.rotationDegrees,
                )
            }.getOrDefault(false)

            if (!trimmedOk || !outVideoFile.exists() || outVideoFile.length() < 1024L) {
                // Only allow direct fallback copy if the source video itself is strictly <= 10 seconds
                if (meta.durationMs <= MAX_PROFILE_VIDEO_MS) {
                    context.contentResolver.openInputStream(sourceUri)?.use { input ->
                        FileOutputStream(outVideoFile).use { output ->
                            input.copyTo(output)
                        }
                    } ?: error("Could not read selected video.")
                } else {
                    error("This video format could not be trimmed to 10 seconds. Please choose an MP4 video or record a clip up to 10 seconds.")
                }
            }

            // Extract and save static fallback cover image
            val safeCoverMs = coverTimeMs.coerceIn(clampedStart, clampedEnd)
            val coverBitmap = extractVideoFrameAt(context, sourceUri, safeCoverMs)
            val coverUriString = coverBitmap?.let { bmp ->
                val coverFile = File(outDir, "avatar_video_cover_$timestamp.jpg")
                FileOutputStream(coverFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 86, fos)
                }
                bmp.recycle()
                Uri.fromFile(coverFile).toString()
            }

            val finalDuration = (clampedEnd - clampedStart).coerceIn(MIN_PROFILE_VIDEO_MS, MAX_PROFILE_VIDEO_MS)
            TrimmedProfileVideo(
                videoUri = Uri.fromFile(outVideoFile).toString(),
                coverUri = coverUriString,
                durationMs = finalDuration,
                trimStartMs = clampedStart,
                trimEndMs = clampedEnd,
            )
        }
    }

    private fun muxVideoTrackOnly(
        context: Context,
        sourceUri: Uri,
        outputPath: String,
        startUs: Long,
        endUs: Long,
        rotationDegrees: Int,
    ): Boolean {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        try {
            extractor.setDataSource(context, sourceUri, null)
            var videoTrackIndex = -1
            var videoFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/")) {
                    videoTrackIndex = i
                    videoFormat = format
                    break
                }
            }
            if (videoTrackIndex < 0 || videoFormat == null) return false

            extractor.selectTrack(videoTrackIndex)
            muxer = MediaMuxer(outputPath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            if (rotationDegrees in setOf(0, 90, 180, 270)) {
                muxer.setOrientationHint(rotationDegrees)
            }
            val muxTrackIndex = muxer.addTrack(videoFormat)
            muxer.start()

            val maxInputSize = if (videoFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                videoFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(256 * 1024)
            } else {
                1024 * 1024
            }
            val buffer = ByteBuffer.allocate(maxInputSize)
            val bufferInfo = MediaCodec.BufferInfo()

            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            var basePtsUs = -1L
            var writtenSamples = 0

            while (true) {
                bufferInfo.offset = 0
                bufferInfo.size = extractor.readSampleData(buffer, 0)
                if (bufferInfo.size < 0) break

                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs < 0) break
                if (sampleTimeUs > endUs) break

                if (basePtsUs < 0L) {
                    basePtsUs = sampleTimeUs
                }
                bufferInfo.presentationTimeUs = (sampleTimeUs - basePtsUs).coerceAtLeast(0L)
                bufferInfo.flags = extractor.sampleFlags
                muxer.writeSampleData(muxTrackIndex, buffer, bufferInfo)
                writtenSamples++
                extractor.advance()
            }

            muxer.stop()
            return writtenSamples > 0
        } finally {
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun decodeSampledOrientedBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int,
    ): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var inSampleSize = 1
        val largest = max(bounds.outWidth, bounds.outHeight)
        while (largest / inSampleSize > maxDimension * 2) {
            inSampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return scaleDownBitmap(rawBitmap, maxDimension)
        }
        val rotated = Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
        if (rotated != rawBitmap) rawBitmap.recycle()
        return scaleDownBitmap(rotated, maxDimension)
    }

    private fun scaleDownBitmap(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / largest.toFloat()
        val targetW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
