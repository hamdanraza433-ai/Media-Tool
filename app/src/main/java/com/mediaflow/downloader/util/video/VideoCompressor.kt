package com.mediaflow.downloader.util.video

import android.content.Context
import android.net.Uri
import android.util.Log
import com.mediaflow.downloader.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class CompressionPreset(val displayName: String, val crf: Int, val maxDimension: Int?) {
    LOW("Low Compression (Best Visual Quality)", 20, null),
    BALANCED("Balanced (Recommended 50% Reduction)", 26, 1280),
    HIGH("High Compression (Small File Size)", 30, 854),
    MAXIMUM("Maximum Compression (Smallest Size)", 35, 640)
}

data class VideoCompressionResult(
    val outputUri: Uri,
    val originalSizeBytes: Long,
    val compressedSizeBytes: Long,
    val reductionPercentage: Int
)

object VideoCompressor {

    private const val TAG = "VideoCompressor"

    suspend fun compressVideo(
        context: Context,
        sourceUri: Uri,
        preset: CompressionPreset = CompressionPreset.BALANCED,
        customResolutionHeight: Int? = null,
        customBitrateKbps: Int? = null,
        codec: VideoCodec = VideoCodec.H264,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null
    ): Result<VideoCompressionResult> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null

        try {
            val metadata = VideoInfoInspector.inspectVideo(context, sourceUri)
            val originalSize = metadata.fileSizeBytes
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "video" }

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "comp_in")
            tempOutput = File.createTempFile("comp_out", ".mp4", context.cacheDir)

            val cmdList = mutableListOf<String>()
            cmdList.add("-y")
            cmdList.add("-i")
            cmdList.add(tempInput.absolutePath)
            cmdList.add("-map")
            cmdList.add("0:v:0")
            cmdList.add("-map")
            cmdList.add("0:a:0?")

            // Bundled FFmpeg supports libx264 (and mpeg4); always use libx264 for reliable MP4 compression
            val vCodec = if (codec == VideoCodec.MPEG4) "mpeg4" else "libx264"
            cmdList.add("-c:v")
            cmdList.add(vCodec)
            if (vCodec == "libx264") {
                cmdList.add("-preset")
                cmdList.add("ultrafast")
                cmdList.add("-pix_fmt")
                cmdList.add("yuv420p")
            }

            // Orientation-aware scaling with guaranteed even dimensions
            val maxDim = customResolutionHeight ?: preset.maxDimension
            if (maxDim != null && maxDim > 0) {
                cmdList.add("-vf")
                cmdList.add("scale='if(gte(iw,ih),min($maxDim,iw),-2)':'if(gte(iw,ih),-2,min($maxDim,ih))'")
            } else {
                cmdList.add("-vf")
                cmdList.add("scale=trunc(iw/2)*2:trunc(ih/2)*2")
            }

            // Bitrate or CRF control
            if (customBitrateKbps != null && customBitrateKbps > 0) {
                cmdList.add("-b:v")
                cmdList.add("${customBitrateKbps}k")
                cmdList.add("-maxrate")
                cmdList.add("${(customBitrateKbps * 1.3).toInt()}k")
                cmdList.add("-bufsize")
                cmdList.add("${customBitrateKbps * 2}k")
            } else if (vCodec == "libx264") {
                cmdList.add("-crf")
                cmdList.add(preset.crf.toString())
            } else {
                cmdList.add("-q:v")
                cmdList.add("6")
            }

            // Efficient AAC audio compression if audio stream exists
            if (metadata.hasAudio) {
                cmdList.add("-c:a")
                cmdList.add("aac")
                cmdList.add("-b:a")
                cmdList.add(if (preset == CompressionPreset.MAXIMUM) "96k" else "128k")
            } else {
                cmdList.add("-an")
            }

            cmdList.add("-movflags")
            cmdList.add("+faststart")
            cmdList.add(tempOutput.absolutePath)

            Log.i(TAG, "Executing compression: ${cmdList.joinToString(" ")}")
            val result = FFmpegRunner.execute(
                context = context,
                cmdArray = cmdList.toTypedArray(),
                totalDurationSeconds = totalDurationSec,
                onProgress = onProgress
            )

            if (result.isFailure) {
                return@withContext Result.failure(result.exceptionOrNull() ?: Exception("Compression failed"))
            }

            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Compressed file is empty"))
            }

            val compressedSize = tempOutput.length()
            val reductionPct = if (originalSize > 0) {
                (((originalSize - compressedSize).toDouble() / originalSize.toDouble()) * 100.0).toInt().coerceIn(0, 99)
            } else 0

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context = context,
                tempFile = tempOutput,
                targetFileName = "${baseName}_compressed.mp4",
                mediaType = MediaType.VIDEO,
                mimeType = "video/mp4"
            )

            Result.success(
                VideoCompressionResult(
                    outputUri = savedUri,
                    originalSizeBytes = originalSize,
                    compressedSizeBytes = compressedSize,
                    reductionPercentage = reductionPct
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Compression error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }
}

