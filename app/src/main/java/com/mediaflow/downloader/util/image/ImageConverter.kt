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

object ImageConverter {

    /**
     * Converts an image to the target format.
     * If converting transparent PNG/WEBP to JPEG, composites onto a solid background (default white).
     */
    suspend fun convertImage(
        context: Context,
        sourceUri: Uri,
        targetFormat: SupportedImageFormat,
        qualityPercent: Int = 95,
        fillBackgroundColor: Int = Color.WHITE
    ): Result<Uri> = withContext(Dispatchers.IO) {
        if (targetFormat == SupportedImageFormat.PDF) {
            return@withContext AdvancedImageTools.imagesToPdf(context, listOf(sourceUri))
        }
        if (targetFormat == SupportedImageFormat.SVG) {
            return@withContext Result.failure(
                UnsupportedOperationException("Converting raster photos to vector SVG is not supported. Please choose JPG, PNG, WEBP, BMP, or PDF.")
            )
        }

        var bitmap: Bitmap? = null
        var destUri: Uri? = null
        try {
            val decodeResult = ImageDecoderHelper.decodeBitmap(context, sourceUri)
            if (decodeResult.isFailure) {
                return@withContext Result.failure(decodeResult.exceptionOrNull() ?: Exception("Failed to load source image"))
            }

            bitmap = decodeResult.getOrThrow()

            // When converting from a format with alpha to JPG or BMP (which do not support alpha),
            // composite onto a solid background to avoid black artifacts.
            if ((targetFormat == SupportedImageFormat.JPG || targetFormat == SupportedImageFormat.BMP) && bitmap.hasAlpha()) {
                val nonAlphaBitmap = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(nonAlphaBitmap)
                canvas.drawColor(fillBackgroundColor)
                canvas.drawBitmap(bitmap, 0f, 0f, null)
                bitmap.recycle()
                bitmap = nonAlphaBitmap
            }

            val origName = MediaStoreUtils.getFileNameFromUri(context, sourceUri).substringBeforeLast(".").ifBlank { "image" }
            val outputFileName = "${origName}_converted.${targetFormat.extension}"

            val createdUri = MediaStoreUtils.createMediaUri(
                context = context,
                fileName = outputFileName,
                mediaType = MediaType.IMAGE,
                mimeType = targetFormat.mimeType
            )
            destUri = createdUri

            val outputStream: OutputStream = MediaStoreUtils.openOutputStream(context, createdUri)
                ?: throw IllegalStateException("Failed to open destination stream")

            outputStream.use { stream: OutputStream ->
                when (targetFormat) {
                    SupportedImageFormat.JPG -> {
                        bitmap.compress(Bitmap.CompressFormat.JPEG, qualityPercent.coerceIn(1, 100), stream)
                    }
                    SupportedImageFormat.PNG -> {
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                    }
                    SupportedImageFormat.WEBP -> {
                        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            if (qualityPercent >= 100) Bitmap.CompressFormat.WEBP_LOSSLESS else Bitmap.CompressFormat.WEBP_LOSSY
                        } else {
                            @Suppress("DEPRECATION")
                            Bitmap.CompressFormat.WEBP
                        }
                        bitmap.compress(format, qualityPercent.coerceIn(1, 100), stream)
                    }
                    SupportedImageFormat.BMP -> {
                        writeBmp(bitmap, stream)
                    }
                    else -> {
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                    }
                }
                stream.flush()
            }

            MediaStoreUtils.finishMediaDownload(context, createdUri, targetFormat.mimeType)
            Result.success(createdUri)
        } catch (e: Exception) {
            destUri?.let { runCatching { MediaStoreUtils.deleteMedia(context, it) } }
            Result.failure(Exception("Image conversion failed: ${e.localizedMessage}", e))
        } finally {
            bitmap?.recycle()
        }
    }

    /**
     * Encodes a Bitmap as a standard 24-bit or 32-bit BMP file.
     */
    private fun writeBmp(bitmap: Bitmap, output: OutputStream) {
        val width = bitmap.width
        val height = bitmap.height
        val rowPadding = (4 - (width * 3) % 4) % 4
        val imageSize = (width * 3 + rowPadding) * height
        val fileSize = 54 + imageSize

        val header = ByteArray(54)
        // 'BM' header
        header[0] = 'B'.code.toByte()
        header[1] = 'M'.code.toByte()
        // File size
        header[2] = (fileSize and 0xFF).toByte()
        header[3] = ((fileSize shr 8) and 0xFF).toByte()
        header[4] = ((fileSize shr 16) and 0xFF).toByte()
        header[5] = ((fileSize shr 24) and 0xFF).toByte()
        // Offset to image data
        header[10] = 54
        // DIB Header size (40)
        header[14] = 40
        // Width
        header[18] = (width and 0xFF).toByte()
        header[19] = ((width shr 8) and 0xFF).toByte()
        header[20] = ((width shr 16) and 0xFF).toByte()
        header[21] = ((width shr 24) and 0xFF).toByte()
        // Height (positive = bottom-up)
        header[22] = (height and 0xFF).toByte()
        header[23] = ((height shr 8) and 0xFF).toByte()
        header[24] = ((height shr 16) and 0xFF).toByte()
        header[25] = ((height shr 24) and 0xFF).toByte()
        // Planes = 1
        header[26] = 1
        // Bits per pixel = 24
        header[28] = 24
        // Image size
        header[34] = (imageSize and 0xFF).toByte()
        header[35] = ((imageSize shr 8) and 0xFF).toByte()
        header[36] = ((imageSize shr 16) and 0xFF).toByte()
        header[37] = ((imageSize shr 24) and 0xFF).toByte()

        output.write(header)

        val pixels = IntArray(width)
        val pad = ByteArray(rowPadding)

        // BMP is stored bottom-to-top
        for (y in height - 1 downTo 0) {
            bitmap.getPixels(pixels, 0, width, 0, y, width, 1)
            for (x in 0 until width) {
                val color = pixels[x]
                // BGR format
                output.write(color and 0xFF)
                output.write((color shr 8) and 0xFF)
                output.write((color shr 16) and 0xFF)
            }
            if (rowPadding > 0) {
                output.write(pad)
            }
        }
    }
}

