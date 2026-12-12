package com.mediaflow.downloader.util.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.MediaStoreUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.OutputStream

data class CompressionResult(
    val compressedBitmap: Bitmap,
    val compressedBytes: ByteArray,
    val originalSizeBytes: Long,
    val compressedSizeBytes: Long,
    val savedPercentage: Float,
    val mimeType: String
)

object ImageCompressor {

    /**
     * Compresses the image in-memory for instant preview & comparison before saving.
     */
    suspend fun compressPreview(
        context: Context,
        sourceUri: Uri,
        qualityPercent: Int = 75,
        targetFormat: SupportedImageFormat? = null,
        maxDimension: Int = 0 // 0 = keep original resolution
    ): Result<CompressionResult> = withContext(Dispatchers.IO) {
        try {
            var originalSize = runCatching {
                context.contentResolver.openAssetFileDescriptor(sourceUri, "r")?.use { it.length } ?: -1L
            }.getOrDefault(-1L)
            if (originalSize <= 0L) {
                originalSize = runCatching {
                    context.contentResolver.query(sourceUri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                        if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else 0L
                    } ?: 0L
                }.getOrDefault(0L)
            }

            val decodeResult = ImageDecoderHelper.decodeBitmap(context, sourceUri)
            if (decodeResult.isFailure) {
                return@withContext Result.failure(decodeResult.exceptionOrNull() ?: Exception("Cannot decode image"))
            }

            var bitmap = decodeResult.getOrThrow()

            // Optional resolution downscale
            if (maxDimension > 0 && (bitmap.width > maxDimension || bitmap.height > maxDimension)) {
                val ratio = bitmap.width.toFloat() / bitmap.height.toFloat()
                val newW: Int
                val newH: Int
                if (ratio > 1f) {
                    newW = maxDimension
                    newH = (maxDimension / ratio).toInt().coerceAtLeast(1)
                } else {
                    newH = maxDimension
                    newW = (maxDimension * ratio).toInt().coerceAtLeast(1)
                }
                val scaled = Bitmap.createScaledBitmap(bitmap, newW, newH, true)
                if (scaled != bitmap) {
                    bitmap.recycle()
                    bitmap = scaled
                }
            }

            // Lossy compression works with JPG or WEBP; fall back from non-lossy formats to JPG
            val format = when (targetFormat) {
                SupportedImageFormat.JPG, SupportedImageFormat.WEBP -> targetFormat
                else -> SupportedImageFormat.JPG
            }

            if (format == SupportedImageFormat.JPG && bitmap.hasAlpha()) {
                val opaque = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(opaque)
                canvas.drawColor(Color.WHITE)
                canvas.drawBitmap(bitmap, 0f, 0f, null)
                bitmap.recycle()
                bitmap = opaque
            }

            val outputStream = ByteArrayOutputStream()
            when (format) {
                SupportedImageFormat.JPG -> {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, qualityPercent.coerceIn(1, 100), outputStream)
                }
                SupportedImageFormat.WEBP -> {
                    val webpFormat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        if (qualityPercent >= 100) Bitmap.CompressFormat.WEBP_LOSSLESS else Bitmap.CompressFormat.WEBP_LOSSY
                    } else {
                        @Suppress("DEPRECATION")
                        Bitmap.CompressFormat.WEBP
                    }
                    bitmap.compress(webpFormat, qualityPercent.coerceIn(1, 100), outputStream)
                }
                else -> {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, qualityPercent.coerceIn(1, 100), outputStream)
                }
            }

            val bytes = outputStream.toByteArray()
            val decodedPreview = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            val compressedBitmap = if (decodedPreview != null) {
                bitmap.recycle()
                decodedPreview
            } else {
                bitmap
            }

            val saved = if (originalSize > 0) {
                ((originalSize - bytes.size).toFloat() / originalSize.toFloat()) * 100f
            } else 0f

            Result.success(
                CompressionResult(
                    compressedBitmap = compressedBitmap,
                    compressedBytes = bytes,
                    originalSizeBytes = if (originalSize > 0) originalSize else bytes.size.toLong(),
                    compressedSizeBytes = bytes.size.toLong(),
                    savedPercentage = saved,
                    mimeType = format.mimeType
                )
            )
        } catch (e: Exception) {
            Result.failure(Exception("Image compression failed: ${e.localizedMessage}", e))
        }
    }

    /**
     * Saves compressed bytes to device storage without modifying the original.
     */
    suspend fun saveCompressedImage(
        context: Context,
        sourceUri: Uri,
        compressedBytes: ByteArray,
        format: SupportedImageFormat
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val safeFormat = when (format) {
            SupportedImageFormat.JPG, SupportedImageFormat.WEBP -> format
            else -> SupportedImageFormat.JPG
        }
        var destUri: Uri? = null
        try {
            val origName = MediaStoreUtils.getFileNameFromUri(context, sourceUri).substringBeforeLast(".").ifBlank { "image" }
            val outputFileName = "${origName}_compressed.${safeFormat.extension}"

            val createdUri = MediaStoreUtils.createMediaUri(
                context = context,
                fileName = outputFileName,
                mediaType = MediaType.IMAGE,
                mimeType = safeFormat.mimeType
            )
            destUri = createdUri

            val outputStream = MediaStoreUtils.openOutputStream(context, createdUri)
                ?: throw IllegalStateException("Could not open destination stream")

            outputStream.use { stream: OutputStream ->
                stream.write(compressedBytes)
                stream.flush()
            }

            MediaStoreUtils.finishMediaDownload(context, createdUri, safeFormat.mimeType)
            Result.success(createdUri)
        } catch (e: Exception) {
            destUri?.let { runCatching { MediaStoreUtils.deleteMedia(context, it) } }
            Result.failure(Exception("Failed to save compressed image: ${e.localizedMessage}", e))
        }
    }
}

