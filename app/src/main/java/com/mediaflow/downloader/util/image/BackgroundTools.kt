package com.mediaflow.downloader.util.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.MediaStoreUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.sqrt

object BackgroundTools {

    /**
     * AI-Powered Background Remover using Google ML Kit on-device neural segmentation.
     * Extracts person/subject and produces a transparent PNG.
     */
    suspend fun removeBackgroundAi(
        context: Context,
        sourceUri: Uri
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        var sourceBitmap: Bitmap? = null
        val segmenter = Segmentation.getClient(
            SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                .build()
        )
        try {
            val decodeResult = ImageDecoderHelper.decodeBitmap(context, sourceUri, maxDimension = 2048)
            if (decodeResult.isFailure) {
                return@withContext Result.failure(decodeResult.exceptionOrNull() ?: Exception("Cannot decode image"))
            }

            sourceBitmap = decodeResult.getOrThrow()
            val inputImage = InputImage.fromBitmap(sourceBitmap, 0)
            val mask = Tasks.await(segmenter.process(inputImage))

            val maskWidth = mask.width.coerceAtLeast(1)
            val maskHeight = mask.height.coerceAtLeast(1)
            val maskBuffer = mask.buffer
            maskBuffer.rewind()

            val imgW = sourceBitmap.width
            val imgH = sourceBitmap.height
            val resultBitmap = Bitmap.createBitmap(imgW, imgH, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(imgW * imgH)
            sourceBitmap.getPixels(pixels, 0, imgW, 0, 0, imgW, imgH)

            val totalMaskValues = maskWidth * maskHeight
            val isFloatBuffer = maskBuffer.remaining() >= totalMaskValues * 4
            val confidences = FloatArray(totalMaskValues)
            if (isFloatBuffer) {
                val floatBuffer = maskBuffer.asFloatBuffer()
                for (i in 0 until minOf(totalMaskValues, floatBuffer.remaining())) {
                    confidences[i] = floatBuffer.get(i)
                }
            } else {
                for (i in 0 until minOf(totalMaskValues, maskBuffer.remaining())) {
                    confidences[i] = (maskBuffer.get().toInt() and 0xFF) / 255f
                }
            }

            for (y in 0 until imgH) {
                val maskY = if (maskHeight == imgH) y else ((y.toLong() * maskHeight) / imgH).toInt().coerceIn(0, maskHeight - 1)
                for (x in 0 until imgW) {
                    val maskX = if (maskWidth == imgW) x else ((x.toLong() * maskWidth) / imgW).toInt().coerceIn(0, maskWidth - 1)
                    val index = y * imgW + x
                    val origColor = pixels[index]
                    val confidence = confidences[maskY * maskWidth + maskX]

                    // Soft alpha thresholding
                    val alpha = when {
                        confidence >= 0.65f -> 255
                        confidence <= 0.25f -> 0
                        else -> (((confidence - 0.25f) / 0.40f) * 255f).toInt().coerceIn(0, 255)
                    }

                    val r = Color.red(origColor)
                    val g = Color.green(origColor)
                    val b = Color.blue(origColor)
                    pixels[index] = Color.argb(alpha, r, g, b)
                }
            }

            resultBitmap.setPixels(pixels, 0, imgW, 0, 0, imgW, imgH)
            Result.success(resultBitmap)
        } catch (e: Exception) {
            Result.failure(Exception("AI Background Removal failed: ${e.localizedMessage}", e))
        } finally {
            sourceBitmap?.recycle()
            runCatching { segmenter.close() }
        }
    }

    /**
     * Smart Chroma / Color Difference Transparent Background Generator.
     * Converts pixels matching the target color (within tolerance) to fully transparent.
     */
    suspend fun removeColorBackground(
        context: Context,
        sourceUri: Uri,
        targetColor: Int = Color.WHITE,
        tolerance: Float = 0.15f
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        try {
            val decodeResult = ImageDecoderHelper.decodeBitmap(context, sourceUri)
            if (decodeResult.isFailure) {
                return@withContext Result.failure(decodeResult.exceptionOrNull() ?: Exception("Cannot decode image"))
            }

            val sourceBitmap = decodeResult.getOrThrow()
            val width = sourceBitmap.width
            val height = sourceBitmap.height

            val resultBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(width * height)
            sourceBitmap.getPixels(pixels, 0, width, 0, 0, width, height)

            val targetR = Color.red(targetColor)
            val targetG = Color.green(targetColor)
            val targetB = Color.blue(targetColor)
            val maxDist = sqrt(255f * 255f * 3)

            for (i in pixels.indices) {
                val color = pixels[i]
                val r = Color.red(color)
                val g = Color.green(color)
                val b = Color.blue(color)

                val dist = sqrt(((r - targetR) * (r - targetR) + (g - targetG) * (g - targetG) + (b - targetB) * (b - targetB)).toFloat())
                val diffRatio = dist / maxDist

                if (diffRatio <= tolerance) {
                    pixels[i] = Color.TRANSPARENT
                } else if (diffRatio <= tolerance + 0.05f) {
                    val alpha = (((diffRatio - tolerance) / 0.05f) * 255).toInt().coerceIn(0, 255)
                    pixels[i] = Color.argb(alpha, r, g, b)
                }
            }

            resultBitmap.setPixels(pixels, 0, width, 0, 0, width, height)
            sourceBitmap.recycle()
            Result.success(resultBitmap)
        } catch (e: Exception) {
            Result.failure(Exception("Color Key Background Removal failed: ${e.localizedMessage}", e))
        }
    }

    /**
     * Changes background of a transparent image to a solid color.
     */
    fun replaceBackgroundColor(
        foregroundBitmap: Bitmap,
        newBgColor: Int
    ): Bitmap {
        val result = Bitmap.createBitmap(foregroundBitmap.width, foregroundBitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawColor(newBgColor)
        canvas.drawBitmap(foregroundBitmap, 0f, 0f, null)
        return result
    }

    /**
     * Replaces background with another image, scaling with center-crop to avoid distortion.
     */
    fun replaceBackgroundImage(
        foregroundBitmap: Bitmap,
        backgroundBitmap: Bitmap
    ): Bitmap {
        val targetW = foregroundBitmap.width
        val targetH = foregroundBitmap.height
        val result = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)

        val bgRatio = backgroundBitmap.width.toFloat() / backgroundBitmap.height.coerceAtLeast(1).toFloat()
        val fgRatio = targetW.toFloat() / targetH.coerceAtLeast(1).toFloat()
        val srcRect = if (bgRatio > fgRatio) {
            val cropW = (backgroundBitmap.height * fgRatio).toInt().coerceIn(1, backgroundBitmap.width)
            val left = (backgroundBitmap.width - cropW) / 2
            Rect(left, 0, left + cropW, backgroundBitmap.height)
        } else {
            val cropH = (backgroundBitmap.width / fgRatio).toInt().coerceIn(1, backgroundBitmap.height)
            val top = (backgroundBitmap.height - cropH) / 2
            Rect(0, top, backgroundBitmap.width, top + cropH)
        }
        val destRect = Rect(0, 0, targetW, targetH)
        canvas.drawBitmap(backgroundBitmap, srcRect, destRect, Paint(Paint.FILTER_BITMAP_FLAG))
        canvas.drawBitmap(foregroundBitmap, 0f, 0f, null)
        return result
    }

    /**
     * Saves resulting bitmap as a transparent PNG or format of choice to MediaStore.
     */
    suspend fun saveResultBitmap(
        context: Context,
        bitmap: Bitmap,
        prefix: String = "bg_processed",
        format: SupportedImageFormat = SupportedImageFormat.PNG
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var destUri: Uri? = null
        try {
            val fileName = "${prefix}_${System.currentTimeMillis()}.${format.extension}"
            val createdUri = MediaStoreUtils.createMediaUri(
                context = context,
                fileName = fileName,
                mediaType = MediaType.IMAGE,
                mimeType = format.mimeType
            )
            destUri = createdUri

            val outputStream = MediaStoreUtils.openOutputStream(context, createdUri)
                ?: throw IllegalStateException("Cannot open destination stream")

            outputStream.use { stream: OutputStream ->
                when (format) {
                    SupportedImageFormat.JPG -> bitmap.compress(Bitmap.CompressFormat.JPEG, 95, stream)
                    SupportedImageFormat.WEBP -> {
                        val webpFmt = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                            Bitmap.CompressFormat.WEBP_LOSSY
                        } else {
                            @Suppress("DEPRECATION")
                            Bitmap.CompressFormat.WEBP
                        }
                        bitmap.compress(webpFmt, 95, stream)
                    }
                    else -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                }
                stream.flush()
            }

            MediaStoreUtils.finishMediaDownload(context, createdUri, format.mimeType)
            Result.success(createdUri)
        } catch (e: Exception) {
            destUri?.let { runCatching { MediaStoreUtils.deleteMedia(context, it) } }
            Result.failure(Exception("Failed to save background result: ${e.localizedMessage}", e))
        }
    }
}

