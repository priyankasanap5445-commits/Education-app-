package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import com.example.data.Lesson
import com.example.data.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

data class PickedVideoResult(
    val dataUri: String?,
    val thumbnailDataUri: String?,
    val fileSizeBytes: Long,
    val tooLargeForCloudDoc: Boolean
)

object MediaUtils {
    private const val MAX_PHOTO_DATA_URI_LENGTH = 420_000
    private const val MAX_THUMB_DATA_URI_LENGTH = 150_000
    private const val MAX_VIDEO_CLIP_BYTES = 520_000L

    suspend fun compressPhotoToDataUri(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                } ?: return@withContext Result.failure(IllegalStateException("Unable to read selected photo."))

                val maxDim = 1024
                var sampleSize = 1
                val largest = max(boundsOpts.outWidth, boundsOpts.outHeight)
                while (largest / sampleSize > maxDim * 2) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val rawBitmap = resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext Result.failure(IllegalStateException("Unable to decode selected photo."))

                val scaled = scaleDownBitmap(rawBitmap, maxDim)
                if (scaled !== rawBitmap) rawBitmap.recycle()

                val dataUri = encodeBitmapToJpegDataUri(scaled, MAX_PHOTO_DATA_URI_LENGTH)
                scaled.recycle()

                if (dataUri == null) {
                    Result.failure(IllegalArgumentException("Photo is still too large after compression. Please choose a smaller image."))
                } else {
                    Result.success(dataUri)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun processPickedVideo(context: Context, uri: Uri): Result<PickedVideoResult> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                var thumbUri: String? = null
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.frameAtTime
                    if (frame != null) {
                        val scaled = scaleDownBitmap(frame, 640)
                        if (scaled !== frame) frame.recycle()
                        thumbUri = encodeBitmapToJpegDataUri(scaled, MAX_THUMB_DATA_URI_LENGTH)
                        scaled.recycle()
                    }
                } catch (_: Exception) {
                    // Thumbnail extraction is best-effort
                } finally {
                    try {
                        retriever.release()
                    } catch (_: Exception) {
                    }
                }

                val bytes = resolver.openInputStream(uri)?.use { input ->
                    val buffer = ByteArrayOutputStream()
                    val chunk = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = input.read(chunk)
                        if (read == -1) break
                        total += read
                        if (total > MAX_VIDEO_CLIP_BYTES) {
                            return@withContext Result.success(
                                PickedVideoResult(
                                    dataUri = null,
                                    thumbnailDataUri = thumbUri,
                                    fileSizeBytes = total,
                                    tooLargeForCloudDoc = true
                                )
                            )
                        }
                        buffer.write(chunk, 0, read)
                    }
                    buffer.toByteArray()
                } ?: return@withContext Result.failure(IllegalStateException("Unable to open selected video."))

                val encoded = "data:video/mp4;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
                Result.success(
                    PickedVideoResult(
                        dataUri = encoded,
                        thumbnailDataUri = thumbUri,
                        fileSizeBytes = bytes.size.toLong(),
                        tooLargeForCloudDoc = false
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun decodeImageModel(urlOrDataUri: String?): Any? {
        if (urlOrDataUri.isNullOrBlank()) return null
        if (urlOrDataUri.startsWith("data:image/") && urlOrDataUri.contains("base64,")) {
            return try {
                val base64Part = urlOrDataUri.substringAfter("base64,")
                Base64.decode(base64Part, Base64.DEFAULT)
            } catch (_: Exception) {
                null
            }
        }
        return urlOrDataUri
    }

    fun resolveCardThumbnailModel(lesson: Lesson): Any? {
        if (!lesson.thumbnailUrl.isNullOrBlank()) {
            return decodeImageModel(lesson.thumbnailUrl)
        }
        if (lesson.mediaTypeEnum == MediaType.PHOTO) {
            return decodeImageModel(lesson.mediaUrl)
        }
        val ytId = extractYouTubeVideoId(lesson.mediaUrl)
        if (ytId != null) {
            return "https://img.youtube.com/vi/$ytId/hqdefault.jpg"
        }
        return null
    }

    fun extractYouTubeVideoId(url: String): String? {
        val trimmed = url.trim()
        val regexes = listOf(
            Regex("""(?:youtube\.com/watch\?(?:.*&)?v=|youtu\.be/|youtube\.com/shorts/|youtube\.com/embed/)([a-zA-Z0-9_-]{11})""")
        )
        for (regex in regexes) {
            val match = regex.find(trimmed)
            if (match != null) return match.groupValues[1]
        }
        return null
    }

    fun isDirectVideoStream(url: String): Boolean {
        val lower = url.trim().lowercase()
        return lower.startsWith("data:video/") ||
            lower.endsWith(".mp4") ||
            lower.endsWith(".webm") ||
            lower.endsWith(".m3u8") ||
            lower.contains(".mp4?")
    }

    suspend fun writeBase64VideoToTempFile(
        context: Context,
        dataUri: String,
        lessonId: String
    ): File? = withContext(Dispatchers.IO) {
        try {
            if (!dataUri.startsWith("data:video/") || !dataUri.contains("base64,")) return@withContext null
            val bytes = Base64.decode(dataUri.substringAfter("base64,"), Base64.DEFAULT)
            val safeId = lessonId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val file = File(context.cacheDir, "lesson_${safeId}.mp4")
            file.writeBytes(bytes)
            file
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDownBitmap(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxEdge && h <= maxEdge) return bitmap
        val ratio = w.toFloat() / h.toFloat()
        val targetW: Int
        val targetH: Int
        if (w >= h) {
            targetW = maxEdge
            targetH = (maxEdge / ratio).toInt().coerceAtLeast(1)
        } else {
            targetH = maxEdge
            targetW = (maxEdge * ratio).toInt().coerceAtLeast(1)
        }
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun encodeBitmapToJpegDataUri(bitmap: Bitmap, maxLength: Int): String? {
        val qualities = intArrayOf(82, 68, 52, 38)
        for (q in qualities) {
            val baos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, q, baos)
            val encoded = "data:image/jpeg;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            if (encoded.length <= maxLength) return encoded
        }
        return null
    }
}
