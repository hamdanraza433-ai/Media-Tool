package com.mediaflow.downloader.util.audio

import android.content.Context
import android.net.Uri
import android.util.Log
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.video.FFmpegRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class AudioCompressionResult(
    val outputUri: Uri,
    val originalSizeBytes: Long,
    val compressedSizeBytes: Long,
    val reductionPercentage: Int
)

object AudioCompressor {

    private const val TAG = "AudioCompressor"

    suspend fun compressAudio(
        context: Context,
        sourceUri: Uri,
        preset: AudioCompressionPreset = AudioCompressionPreset.BALANCED,
        customBitrateKbps: Int? = null,
        onProgress: ((AudioProgressUpdate) -> Unit)? = null
    ): Result<AudioCompressionResult> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null

        try {
            val metadata = AudioInfoInspector.inspectAudio(context, sourceUri)
            val originalSize = metadata.fileSizeBytes
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "audio" }

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "aud_comp_in")

            val targetFormat = if (preset.format.isSupported) preset.format else SupportedAudioFormat.MP3
            val targetBitrate = customBitrateKbps ?: preset.targetBitrateKbps
            tempOutput = File.createTempFile("aud_comp_out", ".${targetFormat.extension}", context.cacheDir)

            val cmdList = mutableListOf<String>()
            cmdList.add("-y")
            cmdList.add("-i")
            cmdList.add(tempInput.absolutePath)
            cmdList.add("-vn")
            cmdList.add("-map")
            cmdList.add("0:a:0")
            cmdList.add("-c:a")
            cmdList.add(targetFormat.ffmpegCodec)
            cmdList.add("-b:a")
            cmdList.add("${targetBitrate}k")

            if (preset == AudioCompressionPreset.VOICE) {
                cmdList.add("-ac")
                cmdList.add("1")
                cmdList.add("-ar")
                cmdList.add("16000")
            }

            cmdList.add(tempOutput.absolutePath)

            Log.i(TAG, "Executing audio compression: ${cmdList.joinToString(" ")}")
            val res = FFmpegRunner.execute(
                context = context,
                cmdArray = cmdList.toTypedArray(),
                totalDurationSeconds = totalDurationSec,
                onProgress = { p ->
                    onProgress?.invoke(
                        AudioProgressUpdate(
                            percentage = p.percentage,
                            currentTimeSeconds = p.currentTimeSeconds,
                            totalTimeSeconds = p.totalTimeSeconds,
                            speedRatio = p.speedRatio,
                            estimatedRemainingSeconds = p.estimatedRemainingSeconds,
                            logOutput = p.logOutput
                        )
                    )
                }
            )

            if (res.isFailure) {
                return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Audio compression failed"))
            }

            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Compressed audio output is empty"))
            }

            val compressedSize = tempOutput.length()
            val reductionPct = if (originalSize > 0) {
                (((originalSize - compressedSize).toDouble() / originalSize.toDouble()) * 100.0).toInt().coerceIn(0, 99)
            } else 0

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context = context,
                tempFile = tempOutput,
                targetFileName = "${baseName}_compressed.${targetFormat.extension}",
                mediaType = MediaType.AUDIO,
                mimeType = targetFormat.mimeType
            )

            Result.success(
                AudioCompressionResult(
                    outputUri = savedUri,
                    originalSizeBytes = originalSize,
                    compressedSizeBytes = compressedSize,
                    reductionPercentage = reductionPct
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Audio compression error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }
}

