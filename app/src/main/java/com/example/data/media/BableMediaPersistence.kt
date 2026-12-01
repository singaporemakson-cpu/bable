package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import android.util.Log
import android.util.LruCache
import androidx.annotation.DrawableRes
import com.example.R
import com.example.data.model.MediaSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Result of preparing a user-picked video for persistent local playback + online poster preview.
 */
data class PreparedVideoMedia(
    val playableUri: String,
    val posterDataUri: String?,
    val durationLabel: String?,
)

/**
 * Handles media persistence so user-uploaded photos & curated drawables stay visible online
 * in Cloud Firestore across restarts/devices/web, and uploaded videos remain playable locally
 * with an online poster thumbnail.
 */
object BableMediaPersistence {
    private const val TAG = "BableMediaPersistence"
    private const val DATA_IMAGE_PREFIX = "data:image/"
    private const val VIDEO_DIR_NAME = "bable_videos"

    // 16 MB bounded in-memory byte cache prevents repeat Base64 decoding during fast feed flings
    private val decodedDataUriCache = object : LruCache<String, ByteArray>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ByteArray): Int = value.size.coerceAtLeast(1)
    }

    private val drawableKeyMap: Map<Int, String> = mapOf(
        R.drawable.img_feed_architecture_1795922968927 to "architecture",
        R.drawable.img_feed_studio_art_1795922972743 to "studio_art",
        R.drawable.img_feed_travel_coast_1795922973030 to "travel_coast",
        R.drawable.img_feed_music_synth_1795922975222 to "music_synth",
    )

    private val keyToDrawableMap: Map<String, Int> =
        drawableKeyMap.entries.associate { (resId, key) -> key to resId }

    fun drawableResToBundledKey(@DrawableRes resId: Int): String? = drawableKeyMap[resId]

    @DrawableRes
    fun bundledKeyToDrawableRes(key: String?): Int? = key?.let { keyToDrawableMap[it.lowercase()] }

    fun isDataImageUri(uriString: String?): Boolean =
        uriString != null && uriString.startsWith(DATA_IMAGE_PREFIX, ignoreCase = true)

    /**
     * Compact, fast-to-hash Coil memory cache key so Coil never hashes 150 KB Base64 strings on every scroll bind.
     */
    fun mediaMemoryCacheKey(uriString: String): String {
        if (!isDataImageUri(uriString) || uriString.length <= 96) return uriString
        val len = uriString.length
        val headHash = uriString.substring(0, 64).hashCode()
        val midStart = (len / 2 - 24).coerceAtLeast(0)
        val midHash = uriString.substring(midStart, (midStart + 48).coerceAtMost(len)).hashCode()
        val tailHash = uriString.substring((len - 64).coerceAtLeast(0)).hashCode()
        return "bable_b64_${len}_${headHash}_${midHash}_$tailHash"
    }

    /**
     * Instant O(1) memory lookup for already-decoded Base64 image bytes (safe to call on main thread).
     */
    fun peekCachedDataImageBytes(uriString: String): ByteArray? {
        if (!isDataImageUri(uriString)) return null
        return decodedDataUriCache.get(mediaMemoryCacheKey(uriString))
    }

    /**
     * Decodes a Base64 data image URI off the main thread and caches it for instant subsequent binds.
     */
    suspend fun decodeDataImageUriAsync(uriString: String): ByteArray? {
        if (!isDataImageUri(uriString)) return null
        val cacheKey = mediaMemoryCacheKey(uriString)
        decodedDataUriCache.get(cacheKey)?.let { return it }
        return withContext(Dispatchers.Default) {
            decodeAndCache(uriString, cacheKey)
        }
    }

    fun decodeDataImageUri(uriString: String): ByteArray? {
        if (!isDataImageUri(uriString)) return null
        val cacheKey = mediaMemoryCacheKey(uriString)
        decodedDataUriCache.get(cacheKey)?.let { return it }
        return decodeAndCache(uriString, cacheKey)
    }

    private fun decodeAndCache(uriString: String, cacheKey: String): ByteArray? {
        val commaIndex = uriString.indexOf(',')
        if (commaIndex <= 0 || commaIndex >= uriString.lastIndex) return null
        val bytes = runCatching {
            Base64.decode(uriString.substring(commaIndex + 1), Base64.DEFAULT)
        }.getOrNull() ?: return null
        decodedDataUriCache.put(cacheKey, bytes)
        return bytes
    }

    /**
     * Converts a picked content:// or file:// image URI into a compact online-portable
     * `data:image/jpeg;base64,...` URI so it persists in Firestore and displays across
     * restarts, other Android phones, and the Bable Web companion app.
     *
     * Automatically sizes down to stay comfortably below Firestore's 1 MB document limit.
     */
    suspend fun preparePhotoForCloud(
        context: Context,
        uriString: String,
        maxDimension: Int = 720,
        maxPayloadBytes: Int = 145_000,
    ): MediaSource.ContentUri = withContext(Dispatchers.IO) {
        if (uriString.startsWith("https://", ignoreCase = true) ||
            uriString.startsWith("http://", ignoreCase = true) ||
            isDataImageUri(uriString)
        ) {
            return@withContext MediaSource.ContentUri(uriString)
        }

        val parsedUri = runCatching { Uri.parse(uriString) }.getOrNull()
            ?: return@withContext MediaSource.ContentUri(uriString)

        val encoded = runCatching {
            val bitmap = decodeScaledBitmap(context, parsedUri, maxDimension) ?: return@runCatching null
            try {
                compressBitmapToDataUri(bitmap, maxPayloadBytes)
            } finally {
                bitmap.recycle()
            }
        }.onFailure { err ->
            Log.w(TAG, "Photo cloud encoding fallback for $uriString: ${err.message}")
        }.getOrNull()

        MediaSource.ContentUri(encoded ?: uriString)
    }

    /**
     * Copies a picked Android Photo Picker video into persistent app files (`filesDir/bable_videos`)
     * so playback keeps working after app restart, AND extracts a compact JPEG poster thumbnail
     * plus real `m:ss` duration label via MediaMetadataRetriever.
     */
    suspend fun prepareVideoForPlayback(
        context: Context,
        uriString: String,
    ): PreparedVideoMedia = withContext(Dispatchers.IO) {
        if (uriString.startsWith("https://", ignoreCase = true) ||
            uriString.startsWith("http://", ignoreCase = true)
        ) {
            return@withContext PreparedVideoMedia(
                playableUri = uriString,
                posterDataUri = null,
                durationLabel = null,
            )
        }

        val parsedUri = runCatching { Uri.parse(uriString) }.getOrNull()
            ?: return@withContext PreparedVideoMedia(uriString, null, null)

        // Already copied to our persistent files directory?
        val persistentUri = if (parsedUri.scheme == "file" && parsedUri.path?.contains(VIDEO_DIR_NAME) == true) {
            uriString
        } else {
            copyVideoToAppStorage(context, parsedUri) ?: uriString
        }

        val metadata = extractVideoPosterAndDuration(context, Uri.parse(persistentUri))
        PreparedVideoMedia(
            playableUri = persistentUri,
            posterDataUri = metadata.first,
            durationLabel = metadata.second,
        )
    }

    /**
     * Extracts a poster thumbnail + duration string from any readable local/content video URI.
     */
    suspend fun extractVideoPosterAndDuration(
        context: Context,
        uri: Uri,
    ): Pair<String?, String?> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            setRetrieverDataSourceSafely(context, retriever, uri)

            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
            val durationLabel = durationMs?.takeIf { it > 0L }?.let { formatDurationMs(it) }

            val frame = extractRepresentativeFrame(retriever)
            val posterUri = if (frame != null) {
                try {
                    val scaled = scaleBitmapDown(frame, maxDimension = 640)
                    try {
                        compressBitmapToDataUri(scaled, maxBytes = 95_000)
                    } finally {
                        if (scaled !== frame) scaled.recycle()
                    }
                } finally {
                    frame.recycle()
                }
            } else {
                null
            }
            posterUri to durationLabel
        } catch (e: Exception) {
            Log.w(TAG, "Video metadata extraction skipped: ${e.message}")
            null to null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Fast local first-frame Bitmap extraction for immediate preview before video playback starts.
     */
    suspend fun extractFirstFrameBitmap(
        context: Context,
        uriString: String,
        maxDimension: Int = 640,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext null
        val retriever = MediaMetadataRetriever()
        try {
            setRetrieverDataSourceSafely(context, retriever, uri)
            val frame = extractRepresentativeFrame(retriever) ?: return@withContext null
            val scaled = scaleBitmapDown(frame, maxDimension = maxDimension)
            if (scaled !== frame) frame.recycle()
            scaled
        } catch (e: Exception) {
            Log.w(TAG, "First-frame bitmap extraction skipped for $uriString: ${e.message}")
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun setRetrieverDataSourceSafely(
        context: Context,
        retriever: MediaMetadataRetriever,
        uri: Uri,
    ) {
        when (uri.scheme) {
            "file" -> {
                val path = uri.path
                if (!path.isNullOrBlank()) {
                    java.io.FileInputStream(File(path)).use { fis ->
                        retriever.setDataSource(fis.fd)
                    }
                } else {
                    retriever.setDataSource(context, uri)
                }
            }
            "content" -> {
                val applied = runCatching {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                        if (afd.declaredLength < 0L) {
                            retriever.setDataSource(afd.fileDescriptor)
                        } else {
                            retriever.setDataSource(afd.fileDescriptor, afd.startOffset, afd.declaredLength)
                        }
                        true
                    } ?: false
                }.getOrDefault(false)
                if (!applied) {
                    retriever.setDataSource(context, uri)
                }
            }
            "http", "https" -> retriever.setDataSource(uri.toString(), emptyMap())
            else -> retriever.setDataSource(context, uri)
        }
    }

    private fun extractRepresentativeFrame(retriever: MediaMetadataRetriever): Bitmap? {
        return retriever.getFrameAtTime(100_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.frameAtTime
    }

    fun formatDurationMs(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(1L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%d:%02d".format(minutes, seconds)
    }

    private fun copyVideoToAppStorage(context: Context, sourceUri: Uri): String? {
        return runCatching {
            val dir = File(context.filesDir, VIDEO_DIR_NAME).apply { mkdirs() }
            val outFile = File(dir, "vid_${UUID.randomUUID().toString().take(12)}.mp4")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                }
            } ?: return@runCatching null
            if (outFile.length() <= 0L) {
                outFile.delete()
                return@runCatching null
            }
            Uri.fromFile(outFile).toString()
        }.onFailure { err ->
            Log.w(TAG, "Video copy to persistent storage failed: ${err.message}")
        }.getOrNull()
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val rawW = bounds.outWidth
        val rawH = bounds.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var sampleSize = 1
        while (max(rawW / sampleSize, rawH / sampleSize) > maxDimension * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val rotated = applyExifOrientation(context, uri, decoded)
        val scaled = scaleBitmapDown(rotated, maxDimension)
        if (scaled !== rotated) rotated.recycle()
        return scaled
    }

    private fun applyExifOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap

        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    private fun scaleBitmapDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / longest.toFloat()
        val targetW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun compressBitmapToDataUri(bitmap: Bitmap, maxBytes: Int): String {
        val qualities = intArrayOf(76, 64, 52, 42, 32)
        var working = bitmap
        var lastBytes = ByteArray(0)
        try {
            repeat(3) { attempt ->
                for (quality in qualities) {
                    val baos = ByteArrayOutputStream()
                    working.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                    val bytes = baos.toByteArray()
                    lastBytes = bytes
                    if (bytes.size <= maxBytes) {
                        val b64 = Base64.encodeToString(lastBytes, Base64.NO_WRAP)
                        return "data:image/jpeg;base64,$b64"
                    }
                }
                if (attempt < 2) {
                    val nextW = (working.width * 0.72f).roundToInt().coerceAtLeast(160)
                    val nextH = (working.height * 0.72f).roundToInt().coerceAtLeast(160)
                    val shrunk = Bitmap.createScaledBitmap(working, nextW, nextH, true)
                    if (working !== bitmap && working !== shrunk) {
                        working.recycle()
                    }
                    working = shrunk
                }
            }
        } finally {
            if (working !== bitmap) {
                working.recycle()
            }
        }
        val b64 = Base64.encodeToString(lastBytes, Base64.NO_WRAP)
        return "data:image/jpeg;base64,$b64"
    }
}
