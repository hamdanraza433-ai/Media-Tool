package com.mediaflow.downloader.util.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Build
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.MediaStoreUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import kotlin.math.roundToInt

object ImageResizer {

    /**
     * Resizes an image bitmap with bilinear filtering.
     */
    suspend fun resizeImage(
        context: Context,
        sourceUri: Uri,
        targetWidth: Int,
        targetHeight: Int,
        format: SupportedImageFormat = SupportedImageFormat.JPG,
        quality: Int = 95
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val safeFormat = when (format) {
            SupportedImageFormat.JPG, SupportedImageFormat.PNG, SupportedImageFormat.WEBP -> format
            else -> SupportedImageFormat.JPG
        }
        var resized: Bitmap? = null
        var destUri: Uri? = null
        try {
            val decodeResult = ImageDecoderHelper.decodeBitmap(context, sourceUri)
            if (decodeResult.isFailure) {
                return@withContext Result.failure(decodeResult.exceptionOrNull() ?: Exception("Cannot decode image"))
            }

            val sourceBitmap = decodeResult.getOrThrow()
            val finalWidth = targetWidth.coerceIn(1, 8192)
            val finalHeight = targetHeight.coerceIn(1, 8192)

            resized = Bitmap.createScaledBitmap(sourceBitmap, finalWidth, finalHeight, true)
            if (resized != sourceBitmap) {
                sourceBitmap.recycle()
            }

            if (safeFormat == SupportedImageFormat.JPG && resized.hasAlpha()) {
                val opaque = Bitmap.createBitmap(resized.width, resized.height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(opaque)
                canvas.drawColor(Color.WHITE)
                canvas.drawBitmap(resized, 0f, 0f, null)
                resized.recycle()
                resized = opaque
            }

            val origName = MediaStoreUtils.getFileNameFromUri(context, sourceUri).substringBeforeLast(".").ifBlank { "image" }
            val outputFileName = "${origName}_resized_${finalWidth}x${finalHeight}.${safeFormat.extension}"

            val createdUri = MediaStoreUtils.createMediaUri(
                context = context,
                fileName = outputFileName,
                mediaType = MediaType.IMAGE,
                mimeType = safeFormat.mimeType
            )
            destUri = createdUri

            val outputStream = MediaStoreUtils.openOutputStream(context, createdUri)
                ?: throw IllegalStateException("Cannot open destination stream")

            outputStream.use { stream: OutputStream ->
                compressBitmap(resized, safeFormat, quality, stream)
                stream.flush()
            }

            MediaStoreUtils.finishMediaDownload(context, createdUri, safeFormat.mimeType)
            Result.success(createdUri)
        } catch (e: Exception) {
            destUri?.let { runCatching { MediaStoreUtils.deleteMedia(context, it) } }
            Result.failure(Exception("Image resize failed: ${e.localizedMessage}", e))
        } finally {
            resized?.recycle()
        }
    }

    /**
     * Resizes by target percentage (e.g. 50 = 50% of current resolution).
     */
    suspend fun resizeByPercentage(
        context: Context,
        sourceUri: Uri,
        percentage: Int,
        format: SupportedImageFormat = SupportedImageFormat.JPG,
        quality: Int = 95
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val decoded = ImageDecoderHelper.decodeBitmap(context, sourceUri).getOrNull()
            ?: return@withContext Result.failure(Exception("Could not read image dimensions"))
        val safePct = percentage.coerceIn(5, 400)
        val targetW = (decoded.width * (safePct / 100f)).roundToInt().coerceAtLeast(1)
        val targetH = (decoded.height * (safePct / 100f)).roundToInt().coerceAtLeast(1)
        decoded.recycle()
        resizeImage(context, sourceUri, targetW, targetH, format, quality)
    }

    /**
     * Resizes to reach a maximum target file size (in KB).
     * Automatically adjusts scale and quality iteratively.
     */
    suspend fun resizeToTargetFileSize(
        context: Context,
        sourceUri: Uri,
        targetSizeKb: Int,
        format: SupportedImageFormat = SupportedImageFormat.JPG
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val safeFormat = if (format == SupportedImageFormat.WEBP) SupportedImageFormat.WEBP else SupportedImageFormat.JPG
        var currentBitmap: Bitmap? = null
        var destUri: Uri? = null
        try {
            val decodeResult = ImageDecoderHelper.decodeBitmap(context, sourceUri)
            if (decodeResult.isFailure) {
                return@withContext Result.failure(decodeResult.exceptionOrNull() ?: Exception("Cannot decode image"))
            }

            var working = decodeResult.getOrThrow()
            currentBitmap = working
            if (safeFormat == SupportedImageFormat.JPG && working.hasAlpha()) {
                val opaque = Bitmap.createBitmap(working.width, working.height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(opaque)
                canvas.drawColor(Color.WHITE)
                canvas.drawBitmap(working, 0f, 0f, null)
                working.recycle()
                working = opaque
                currentBitmap = working
            }

            val maxBytes = targetSizeKb.coerceAtLeast(10) * 1024L
            var quality = 90
            val stream = ByteArrayOutputStream()

            compressBitmap(working, safeFormat, quality, stream)

            var iterations = 0
            while (stream.size() > maxBytes && iterations < 10) {
                iterations++
                if (quality > 35) {
                    quality -= 15
                } else {
                    val newW = (working.width * 0.8f).roundToInt().coerceAtLeast(50)
                    val newH = (working.height * 0.8f).roundToInt().coerceAtLeast(50)
                    val scaled = Bitmap.createScaledBitmap(working, newW, newH, true)
                    if (scaled != working) {
                        working.recycle()
                        working = scaled
                        currentBitmap = working
                    }
                    quality = 80
                }
                stream.reset()
                compressBitmap(working, safeFormat, quality, stream)
            }

            val finalBytes = stream.toByteArray()
            val origName = MediaStoreUtils.getFileNameFromUri(context, sourceUri).substringBeforeLast(".").ifBlank { "image" }
            val outputFileName = "${origName}_target_${targetSizeKb}kb.${safeFormat.extension}"

            val createdUri = MediaStoreUtils.createMediaUri(
                context = context,
                fileName = outputFileName,
                mediaType = MediaType.IMAGE,
                mimeType = safeFormat.mimeType
            )
            destUri = createdUri

            val outputStream = MediaStoreUtils.openOutputStream(context, createdUri)
                ?: throw IllegalStateException("Cannot open destination stream")

            outputStream.use { out ->
                out.write(finalBytes)
                out.flush()
            }
            MediaStoreUtils.finishMediaDownload(context, createdUri, safeFormat.mimeType)
            Result.success(createdUri)
        } catch (e: Exception) {
            destUri?.let { runCatching { MediaStoreUtils.deleteMedia(context, it) } }
            Result.failure(Exception("Resize to target file size failed: ${e.localizedMessage}", e))
        } finally {
            currentBitmap?.recycle()
        }
    }

    private fun compressBitmap(
        bitmap: Bitmap,
        format: SupportedImageFormat,
        quality: Int,
        stream: OutputStream
    ) {
        val q = quality.coerceIn(1, 100)
        when (format) {
            SupportedImageFormat.PNG -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            SupportedImageFormat.WEBP -> {
                val webpFmt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    if (q >= 100) Bitmap.CompressFormat.WEBP_LOSSLESS else Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                bitmap.compress(webpFmt, q, stream)
            }
            else -> bitmap.compress(Bitmap.CompressFormat.JPEG, q, stream)
        }
    }
}

