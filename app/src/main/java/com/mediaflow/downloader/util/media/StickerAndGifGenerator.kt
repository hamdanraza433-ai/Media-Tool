package com.mediaflow.downloader.util.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.MediaStoreUtils
import com.mediaflow.downloader.util.gif.AnimatedGifEncoder
import com.mediaflow.downloader.util.gif.AnimatedWebpEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class GeneratorMode(val displayName: String, val extension: String, val mimeType: String) {
    ANIMATED_GIF("Animated GIF", "gif", "image/gif"),
    WHATSAPP_STICKER("WhatsApp Sticker (512x512)", "webp", "image/webp"),
    TELEGRAM_STICKER("Telegram Sticker (512x512)", "webp", "image/webp"),
    GIF_STICKER("Square GIF Sticker (512x512)", "gif", "image/gif")
}

data class VideoFrameMetadata(
    val title: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val thumbnailBitmap: Bitmap? = null
)

object StickerAndGifGenerator {

    private const val TAG = "StickerAndGifGenerator"

    suspend fun extractVideoMetadata(context: Context, videoUri: Uri): VideoFrameMetadata = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        var title = "Video"
        var durationMs = 0L
        var width = 320
        var height = 240
        var thumb: Bitmap? = null

        try {
            retriever.setDataSource(context, videoUri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 320
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 240
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rotation % 180 != 0) {
                width = rawH
                height = rawW
            } else {
                width = rawW
                height = rawH
            }

            val rawTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            if (!rawTitle.isNullOrBlank()) {
                title = rawTitle
            } else {
                val fileName = MediaStoreUtils.getFileNameFromUri(context, videoUri)
                if (fileName.isNotBlank()) title = fileName.substringBeforeLast(".")
            }

            thumb = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (e: Exception) {
            Log.w(TAG, "Error extracting video metadata: ${e.message}")
        } finally {
            runCatching { retriever.release() }
        }

        VideoFrameMetadata(
            title = title,
            durationMs = durationMs,
            width = width,
            height = height,
            thumbnailBitmap = thumb
        )
    }

    suspend fun generateGifOrSticker(
        context: Context,
        videoUri: Uri,
        mode: GeneratorMode,
        fps: Int = 15,
        startMs: Long = 0L,
        endMs: Long = 0L,
        targetWidth: Int = 360,
        speedMultiplier: Float = 1.0f,
        cropToSquare: Boolean = false,
        customTitle: String? = null,
        onProgress: (percent: Int, status: String) -> Unit = { _, _ -> }
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val meta = extractVideoMetadata(context, videoUri)
        val title = (customTitle?.ifBlank { null } ?: meta.title).trim().ifBlank { "sticker" }

        val totalVideoDuration = meta.durationMs.coerceAtLeast(500L)
        val actualStartMs = startMs.coerceIn(0L, (totalVideoDuration - 500L).coerceAtLeast(0L))
        val maxDurationForMode = when (mode) {
            GeneratorMode.WHATSAPP_STICKER, GeneratorMode.TELEGRAM_STICKER -> 6000L
            else -> 15000L
        }

        val requestedEndMs = if (endMs > actualStartMs) endMs else (actualStartMs + 3000L).coerceAtMost(totalVideoDuration)
        val actualEndMs = if (requestedEndMs - actualStartMs > maxDurationForMode) {
            actualStartMs + maxDurationForMode
        } else {
            requestedEndMs.coerceAtLeast((actualStartMs + 400L).coerceAtMost(totalVideoDuration))
        }

        val durationMs = (actualEndMs - actualStartMs).coerceAtLeast(400L)
        val isStickerMode = mode != GeneratorMode.ANIMATED_GIF
        val isWebpMode = mode == GeneratorMode.WHATSAPP_STICKER || mode == GeneratorMode.TELEGRAM_STICKER

        val outWidth = if (isStickerMode) 512 else targetWidth.coerceIn(160, 720)
        val outHeight = if (isStickerMode) {
            512
        } else {
            if (meta.width > 0 && meta.height > 0) {
                ((outWidth.toFloat() / meta.width.toFloat()) * meta.height).toInt().coerceAtLeast(120)
            } else 240
        }

        val tempOutputFile = File(context.cacheDir, "anim_${System.currentTimeMillis()}.${mode.extension}")
        val outFileName = "$title-${mode.extension.uppercase()}-${System.currentTimeMillis()}.${mode.extension}"

        val destinationUri = MediaStoreUtils.createMediaUri(
            context = context,
            fileName = outFileName,
            mediaType = MediaType.IMAGE,
            mimeType = mode.mimeType
        )

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, videoUri)

            onProgress(5, "Analyzing video timeline...")

            val effectiveFps = fps.coerceIn(8, 24)
            val safeSpeed = speedMultiplier.coerceIn(0.5f, 2.0f)
            val displayFrameDelayMs = (1000f / effectiveFps).toInt().coerceAtLeast(40)
            val sourceStepMs = (displayFrameDelayMs * safeSpeed).toLong().coerceAtLeast(35L)
            val totalFrames = ((durationMs / sourceStepMs).toInt()).coerceIn(1, 90)

            val gifEncoder = if (!isWebpMode) AnimatedGifEncoder() else null
            val gifFos = if (!isWebpMode) FileOutputStream(tempOutputFile) else null
            val webpEncoder = if (isWebpMode) {
                AnimatedWebpEncoder(
                    width = outWidth,
                    height = outHeight,
                    loopCount = 0,
                    quality = 75
                )
            } else null

            if (gifEncoder != null && gifFos != null) {
                gifEncoder.start(gifFos)
                gifEncoder.setFrameRate(effectiveFps.toFloat())
                gifEncoder.setRepeat(0)
                gifEncoder.setQuality(10)
                gifEncoder.setSize(outWidth, outHeight)
            }

            var frameIndex = 0
            var currentTimeMs = actualStartMs

            while (currentTimeMs <= actualEndMs && frameIndex < totalFrames) {
                val timeUs = currentTimeMs * 1000L
                val rawBitmap = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                    ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)

                if (rawBitmap != null) {
                    val processedBitmap = processFrameBitmap(
                        source = rawBitmap,
                        outWidth = outWidth,
                        outHeight = outHeight,
                        isSquareSticker = isStickerMode,
                        cropToSquare = cropToSquare
                    )

                    if (webpEncoder != null) {
                        webpEncoder.addFrame(processedBitmap, displayFrameDelayMs)
                    } else {
                        gifEncoder?.addFrame(processedBitmap)
                    }

                    if (processedBitmap != rawBitmap) {
                        processedBitmap.recycle()
                    }
                    rawBitmap.recycle()

                    frameIndex++
                    val pct = (5 + (frameIndex.toFloat() / totalFrames.toFloat() * 80f)).toInt()
                    onProgress(pct.coerceIn(5, 88), "Encoding frame $frameIndex of $totalFrames...")
                }

                currentTimeMs += sourceStepMs
            }

            if (frameIndex == 0) {
                gifFos?.close()
                throw IllegalStateException("Could not extract any frames from the selected video segment.")
            }

            onProgress(90, "Finalizing ${mode.extension.uppercase()} animation...")
            if (webpEncoder != null) {
                FileOutputStream(tempOutputFile).use { fos ->
                    webpEncoder.writeTo(fos)
                }
            } else if (gifEncoder != null && gifFos != null) {
                gifEncoder.finish()
                gifFos.flush()
                gifFos.close()
            }

            if (!tempOutputFile.exists() || tempOutputFile.length() == 0L) {
                throw IllegalStateException("Failed to generate animation file.")
            }

            onProgress(95, "Saving to media storage...")
            val outStream = MediaStoreUtils.openOutputStream(context, destinationUri)
                ?: throw IllegalStateException("Could not open destination storage for saving animation.")

            outStream.use { out ->
                tempOutputFile.inputStream().use { input ->
                    input.copyTo(out)
                }
                out.flush()
            }

            MediaStoreUtils.finishMediaDownload(context, destinationUri, mode.mimeType)
            onProgress(100, "Done! Ready to share and view.")

            Result.success(destinationUri)
        } catch (e: Exception) {
            Log.e(TAG, "GIF / Sticker generation failed: ${e.message}", e)
            runCatching { MediaStoreUtils.deleteMedia(context, destinationUri) }
            Result.failure(e)
        } finally {
            runCatching { retriever.release() }
            tempOutputFile.delete()
        }
    }

    private fun processFrameBitmap(
        source: Bitmap,
        outWidth: Int,
        outHeight: Int,
        isSquareSticker: Boolean,
        cropToSquare: Boolean
    ): Bitmap {
        if (!isSquareSticker) {
            return if (source.width == outWidth && source.height == outHeight) {
                source
            } else {
                Bitmap.createScaledBitmap(source, outWidth, outHeight, true)
            }
        }

        // WhatsApp / Telegram 512x512 Canvas
        val canvasBitmap = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(canvasBitmap)

        if (cropToSquare) {
            val minDim = minOf(source.width, source.height)
            val srcX = (source.width - minDim) / 2
            val srcY = (source.height - minDim) / 2
            val srcRect = Rect(srcX, srcY, srcX + minDim, srcY + minDim)
            val destRect = Rect(0, 0, 512, 512)
            canvas.drawBitmap(source, srcRect, destRect, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            val srcRatio = source.width.toFloat() / source.height.coerceAtLeast(1).toFloat()
            val fitWidth: Int
            val fitHeight: Int

            if (srcRatio > 1.0f) {
                fitWidth = 512
                fitHeight = (512 / srcRatio).toInt().coerceAtLeast(1)
            } else {
                fitHeight = 512
                fitWidth = (512 * srcRatio).toInt().coerceAtLeast(1)
            }

            val left = (512 - fitWidth) / 2
            val top = (512 - fitHeight) / 2
            val destRect = Rect(left, top, left + fitWidth, top + fitHeight)
            val srcRect = Rect(0, 0, source.width, source.height)
            canvas.drawBitmap(source, srcRect, destRect, Paint(Paint.FILTER_BITMAP_FLAG))
        }

        return canvasBitmap
    }

    /**
     * Shares sticker / GIF directly to WhatsApp or system share sheet safely via MediaStoreUtils.
     */
    fun shareSticker(context: Context, stickerUri: Uri, appPackage: String? = null) {
        val mime = context.contentResolver.getType(stickerUri)
            ?: MediaStoreUtils.getMimeTypeForFileName(MediaStoreUtils.getFileNameFromUri(context, stickerUri))
        if (!appPackage.isNullOrBlank()) {
            try {
                val shareableUri = if (stickerUri.scheme == "file") {
                    androidx.core.content.FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        File(stickerUri.path ?: "")
                    )
                } else stickerUri

                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = mime
                    putExtra(Intent.EXTRA_STREAM, shareableUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    setPackage(appPackage)
                }
                context.startActivity(intent)
                return
            } catch (e: Exception) {
                Log.w(TAG, "Direct share to $appPackage failed, falling back to chooser: ${e.message}")
            }
        }
        MediaStoreUtils.shareMediaFile(context, stickerUri.toString(), mime, "Share Sticker / GIF")
    }
}
