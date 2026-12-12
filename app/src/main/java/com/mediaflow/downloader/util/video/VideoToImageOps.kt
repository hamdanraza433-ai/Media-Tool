package com.mediaflow.downloader.util.video

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.gif.AnimatedWebpEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

object VideoToImageOps {

    private const val TAG = "VideoToImageOps"

    /**
     * Converts a video segment into a high-quality GIF using 2-pass palette generation.
     */
    suspend fun videoToGif(
        context: Context,
        sourceUri: Uri,
        startMs: Long = 0L,
        durationMs: Long = 5000L,
        fps: Int = 15,
        scaleWidth: Int = 480,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null

        try {
            val metadata = VideoInfoInspector.inspectVideo(context, sourceUri)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "video" }
            val safeStartMs = startMs.coerceIn(0L, (metadata.durationMs - 500L).coerceAtLeast(0L))
            val durSec = (durationMs / 1000.0).coerceAtLeast(0.5)

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "gif_in")
            tempOutput = File.createTempFile("gif_out", ".gif", context.cacheDir)

            val evenScaleW = if (scaleWidth % 2 != 0) scaleWidth - 1 else scaleWidth
            val filter = "fps=$fps,scale=$evenScaleW:-2:flags=lanczos,split[s0][s1];[s0]palettegen[p];[s1][p]paletteuse"
            val cmd = arrayOf(
                "-y",
                "-ss", String.format(Locale.US, "%.3f", safeStartMs / 1000.0),
                "-i", tempInput.absolutePath,
                "-t", String.format(Locale.US, "%.3f", durSec),
                "-vf", filter,
                tempOutput.absolutePath
            )

            val res = FFmpegRunner.execute(context, cmd, durSec, onProgress)
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("GIF generation failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Generated GIF file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context,
                tempOutput,
                "${baseName}_animated.gif",
                MediaType.IMAGE,
                "image/gif"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Video to GIF error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Converts a video segment into a genuine Animated WEBP using native Android frame extraction + RIFF WebP muxing.
     */
    suspend fun videoToAnimatedWebp(
        context: Context,
        sourceUri: Uri,
        startMs: Long = 0L,
        durationMs: Long = 5000L,
        fps: Int = 15,
        scaleWidth: Int = 480,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempOutput: File? = null
        val retriever = MediaMetadataRetriever()

        try {
            val metadata = VideoInfoInspector.inspectVideo(context, sourceUri)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "video" }
            val safeTotalMs = metadata.durationMs.coerceAtLeast(500L)
            val safeStartMs = startMs.coerceIn(0L, (safeTotalMs - 500L).coerceAtLeast(0L))
            val actualDurMs = durationMs.coerceIn(500L, (safeTotalMs - safeStartMs).coerceAtLeast(500L))
            val durSec = actualDurMs / 1000.0

            val srcW = metadata.displayWidth.coerceAtLeast(1)
            val srcH = metadata.displayHeight.coerceAtLeast(1)
            val targetW = scaleWidth.coerceIn(120, 720).let { if (it % 2 != 0) it - 1 else it }
            val targetH = ((targetW.toFloat() / srcW.toFloat()) * srcH).toInt().coerceAtLeast(120).let { if (it % 2 != 0) it + 1 else it }

            val safeFps = fps.coerceIn(6, 20)
            val frameDelayMs = (1000 / safeFps).coerceAtLeast(50)
            val totalFrames = ((actualDurMs / frameDelayMs).toInt()).coerceIn(1, 90)

            retriever.setDataSource(context, sourceUri)
            val encoder = AnimatedWebpEncoder(
                width = targetW,
                height = targetH,
                loopCount = 0,
                quality = 75
            )

            var addedFrames = 0
            for (i in 0 until totalFrames) {
                val frameTimeMs = safeStartMs + i.toLong() * frameDelayMs
                val bmp = retriever.getFrameAtTime(frameTimeMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                    ?: retriever.getFrameAtTime(frameTimeMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (bmp != null) {
                    encoder.addFrame(bmp, frameDelayMs)
                    bmp.recycle()
                    addedFrames++
                }
                val pct = (((i + 1).toFloat() / totalFrames.toFloat()) * 100f).toInt().coerceIn(0, 99)
                onProgress?.invoke(
                    VideoProgressUpdate(
                        percentage = pct,
                        currentTimeSeconds = (i * frameDelayMs) / 1000.0,
                        totalTimeSeconds = durSec,
                        speedRatio = 1.0,
                        estimatedRemainingSeconds = 0L
                    )
                )
            }

            if (addedFrames == 0) {
                return@withContext Result.failure(IllegalStateException("Could not extract any frames for Animated WEBP"))
            }

            tempOutput = File.createTempFile("anim_out", ".webp", context.cacheDir)
            FileOutputStream(tempOutput).use { fos ->
                encoder.writeTo(fos)
            }

            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Generated Animated WEBP file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context,
                tempOutput,
                "${baseName}_animated.webp",
                MediaType.IMAGE,
                "image/webp"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Animated WEBP error: ${e.message}", e)
            Result.failure(e)
        } finally {
            runCatching { retriever.release() }
            tempOutput?.delete()
        }
    }

    /**
     * Extracts a single frame bitmap at given millisecond and saves it as high-res PNG to gallery.
     */
    suspend fun extractFrameToGallery(
        context: Context,
        sourceUri: Uri,
        timestampMs: Long
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val bitmap = VideoInfoInspector.extractFrame(context, sourceUri, timestampMs)
                ?: return@withContext Result.failure(IllegalStateException("Could not extract frame at $timestampMs ms"))

            val metadata = VideoInfoInspector.inspectVideo(context, sourceUri)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "video" }

            val tempFile = File.createTempFile("frame_", ".png", context.cacheDir)
            FileOutputStream(tempFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context,
                tempFile,
                "${baseName}_frame_${timestampMs}ms.png",
                MediaType.IMAGE,
                "image/png"
            )
            tempFile.delete()
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Extract frame error: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Extracts frames across regular intervals and saves them as images to the gallery.
     */
    suspend fun extractIntervalFramesToGallery(
        context: Context,
        sourceUri: Uri,
        intervalSeconds: Int,
        maxFrames: Int = 20
    ): Result<List<Uri>> = withContext(Dispatchers.IO) {
        try {
            val frameList = VideoInfoInspector.extractFrameIntervals(context, sourceUri, intervalSeconds, maxFrames)
            if (frameList.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("No frames extracted"))
            }

            val metadata = VideoInfoInspector.inspectVideo(context, sourceUri)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "video" }

            val savedUris = mutableListOf<Uri>()
            for ((index, pair) in frameList.withIndex()) {
                val (timeMs, bmp) = pair
                val tempFile = File.createTempFile("frame_int_", ".jpg", context.cacheDir)
                FileOutputStream(tempFile).use { out ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
                bmp.recycle()

                val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                    context,
                    tempFile,
                    "${baseName}_frame_${index + 1}_${timeMs / 1000}s.jpg",
                    MediaType.IMAGE,
                    "image/jpeg"
                )
                savedUris.add(savedUri)
                tempFile.delete()
            }

            Result.success(savedUris)
        } catch (e: Exception) {
            Log.e(TAG, "Interval frames extraction error: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Generates a Contact Sheet / Storyboard image collage and saves to gallery.
     */
    suspend fun generateContactSheetToGallery(
        context: Context,
        sourceUri: Uri,
        columns: Int = 3,
        rows: Int = 3
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val collage = VideoInfoInspector.generateContactSheet(context, sourceUri, columns, rows)
                ?: return@withContext Result.failure(IllegalStateException("Could not generate contact sheet"))

            val metadata = VideoInfoInspector.inspectVideo(context, sourceUri)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "video" }

            val tempFile = File.createTempFile("contact_sheet_", ".jpg", context.cacheDir)
            FileOutputStream(tempFile).use { out ->
                collage.compress(Bitmap.CompressFormat.JPEG, 95, out)
            }
            collage.recycle()

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context,
                tempFile,
                "${baseName}_contact_sheet.jpg",
                MediaType.IMAGE,
                "image/jpeg"
            )
            tempFile.delete()
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Contact sheet error: ${e.message}", e)
            Result.failure(e)
        }
    }
}

