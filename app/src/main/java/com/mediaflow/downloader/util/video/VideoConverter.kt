package com.mediaflow.downloader.util.video

import android.content.Context
import android.net.Uri
import android.util.Log
import com.mediaflow.downloader.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object VideoConverter {

    private const val TAG = "VideoConverter"

    /**
     * Converts a video to the specified target format and codec.
     */
    suspend fun convertVideo(
        context: Context,
        sourceUri: Uri,
        targetFormat: SupportedVideoFormat,
        codec: VideoCodec = VideoCodec.H264,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null

        try {
            if (!targetFormat.isSupported) {
                return@withContext Result.failure(
                    UnsupportedOperationException("${targetFormat.displayName} encoding is not supported by the bundled FFmpeg build. Please choose MP4, MKV, MOV, AVI, FLV, or 3GP.")
                )
            }

            val metadata = VideoInfoInspector.inspectVideo(context, sourceUri)
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "video" }

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "conv_in")
            tempOutput = File.createTempFile("conv_out", ".${targetFormat.extension}", context.cacheDir)

            val cmdList = mutableListOf<String>()
            cmdList.add("-y")
            cmdList.add("-i")
            cmdList.add(tempInput.absolutePath)
            cmdList.add("-map")
            cmdList.add("0:v:0")
            cmdList.add("-map")
            cmdList.add("0:a:0?")

            if (codec == VideoCodec.COPY) {
                // Fast lossless stream copy
                cmdList.add("-c")
                cmdList.add("copy")
            } else {
                // Container-aware codec resolution (only use codecs compiled into bundled FFmpeg)
                val requestedCodec = if (codec.isSupported) codec else VideoCodec.H264
                val vCodec = when (targetFormat) {
                    SupportedVideoFormat.THREE_GP,
                    SupportedVideoFormat.FLV -> "libx264"
                    else -> requestedCodec.ffmpegName
                }

                val aCodec = when (targetFormat) {
                    SupportedVideoFormat.AVI -> "libmp3lame"
                    else -> "aac"
                }

                cmdList.add("-c:v")
                cmdList.add(vCodec)

                if (vCodec.contains("x264")) {
                    cmdList.add("-preset")
                    cmdList.add("ultrafast")
                    cmdList.add("-crf")
                    cmdList.add("23")
                    cmdList.add("-pix_fmt")
                    cmdList.add("yuv420p")
                }

                if (metadata.hasAudio) {
                    cmdList.add("-c:a")
                    cmdList.add(aCodec)
                    cmdList.add("-b:a")
                    cmdList.add("192k")
                } else {
                    cmdList.add("-an")
                }
            }

            if (targetFormat == SupportedVideoFormat.MP4 || targetFormat == SupportedVideoFormat.MOV) {
                cmdList.add("-movflags")
                cmdList.add("+faststart")
            }

            cmdList.add(tempOutput.absolutePath)

            Log.i(TAG, "Executing conversion: ${cmdList.joinToString(" ")}")
            val result = FFmpegRunner.execute(
                context = context,
                cmdArray = cmdList.toTypedArray(),
                totalDurationSeconds = totalDurationSec,
                onProgress = onProgress
            )

            if (result.isFailure) {
                return@withContext Result.failure(result.exceptionOrNull() ?: Exception("Conversion failed"))
            }

            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Output video file is empty or missing"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context = context,
                tempFile = tempOutput,
                targetFileName = "${baseName}_converted.${targetFormat.extension}",
                mediaType = MediaType.VIDEO,
                mimeType = targetFormat.mimeType
            )

            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Error in convertVideo: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }
}

