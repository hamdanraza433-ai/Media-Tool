package com.mediaflow.downloader.util.audio

import android.content.Context
import android.net.Uri
import android.util.Log
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.video.FFmpegRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object AudioConverter {

    private const val TAG = "AudioConverter"

    suspend fun convertAudio(
        context: Context,
        sourceUri: Uri,
        targetFormat: SupportedAudioFormat,
        bitrateKbps: Int? = null,
        sampleRateHz: Int? = null,
        channels: Int? = null,
        onProgress: ((AudioProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null

        try {
            if (!targetFormat.isSupported) {
                return@withContext Result.failure(
                    UnsupportedOperationException("${targetFormat.displayName} is not supported in the bundled FFmpeg build. Please choose MP3, M4A, AAC, WAV, FLAC, WMA, AIFF, or AMR.")
                )
            }

            val metadata = AudioInfoInspector.inspectAudio(context, sourceUri)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "audio" }
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "aud_conv_in")
            tempOutput = File.createTempFile("aud_conv_out", ".${targetFormat.extension}", context.cacheDir)

            val cmdList = mutableListOf<String>()
            cmdList.add("-y")
            cmdList.add("-i")
            cmdList.add(tempInput.absolutePath)
            cmdList.add("-vn")
            cmdList.add("-map")
            cmdList.add("0:a:0")

            // Audio codec
            cmdList.add("-c:a")
            cmdList.add(targetFormat.ffmpegCodec)

            // Special rules for AMR (requires 8000Hz mono)
            if (targetFormat == SupportedAudioFormat.AMR) {
                cmdList.add("-ar")
                cmdList.add("8000")
                cmdList.add("-ac")
                cmdList.add("1")
                cmdList.add("-b:a")
                cmdList.add("12.2k")
            } else {
                // Bitrate
                if (bitrateKbps != null && bitrateKbps > 0 && targetFormat != SupportedAudioFormat.WAV && targetFormat != SupportedAudioFormat.AIFF && targetFormat != SupportedAudioFormat.FLAC) {
                    cmdList.add("-b:a")
                    cmdList.add("${bitrateKbps}k")
                } else if (targetFormat == SupportedAudioFormat.MP3 || targetFormat == SupportedAudioFormat.M4A || targetFormat == SupportedAudioFormat.AAC) {
                    cmdList.add("-b:a")
                    cmdList.add("192k")
                }

                // Sample Rate
                if (sampleRateHz != null && sampleRateHz > 0) {
                    cmdList.add("-ar")
                    cmdList.add(sampleRateHz.toString())
                }

                // Channels (Mono: 1, Stereo: 2)
                if (channels != null && channels in 1..2) {
                    cmdList.add("-ac")
                    cmdList.add(channels.toString())
                }
            }

            cmdList.add(tempOutput.absolutePath)

            Log.i(TAG, "Executing audio conversion: ${cmdList.joinToString(" ")}")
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
                return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Audio conversion failed"))
            }

            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Converted audio output is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context = context,
                tempFile = tempOutput,
                targetFileName = "${baseName}_converted.${targetFormat.extension}",
                mediaType = MediaType.AUDIO,
                mimeType = targetFormat.mimeType
            )

            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Audio conversion error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }
}

