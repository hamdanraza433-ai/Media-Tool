package com.mediaflow.downloader.util.video

import android.content.Context
import android.net.Uri
import android.util.Log
import com.mediaflow.downloader.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

object VideoAudioOps {

    private const val TAG = "VideoAudioOps"

    /**
     * Extracts audio from video to MP3, WAV, AAC/M4A, FLAC, or original stream copy.
     * Optionally extracts only a portion between startMs and endMs.
     */
    suspend fun extractAudio(
        context: Context,
        sourceUri: Uri,
        format: AudioExtractionFormat,
        startMs: Long? = null,
        endMs: Long? = null,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null

        try {
            val metadata = VideoInfoInspector.inspectVideo(context, sourceUri)
            if (!metadata.hasAudio) {
                return@withContext Result.failure(IllegalStateException("This video does not contain an audio track"))
            }

            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "audio" }

            val totalDurationSec = if (startMs != null && endMs != null && endMs > startMs) {
                ((endMs - startMs) / 1000.0).coerceAtLeast(1.0)
            } else {
                (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            }

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "audio_in")

            // Determine output extension and MIME type
            val (ext, mime) = when (format) {
                AudioExtractionFormat.MP3 -> "mp3" to "audio/mpeg"
                AudioExtractionFormat.WAV -> "wav" to "audio/wav"
                AudioExtractionFormat.M4A -> "m4a" to "audio/mp4"
                AudioExtractionFormat.FLAC -> "flac" to "audio/flac"
                AudioExtractionFormat.ORIGINAL -> {
                    val codec = metadata.audioCodec.lowercase()
                    when {
                        codec.contains("aac") -> "m4a" to "audio/mp4"
                        codec.contains("mp3") -> "mp3" to "audio/mpeg"
                        codec.contains("opus") -> "ogg" to "audio/ogg"
                        codec.contains("vorbis") -> "ogg" to "audio/ogg"
                        codec.contains("flac") -> "flac" to "audio/flac"
                        else -> "m4a" to "audio/mp4"
                    }
                }
            }

            tempOutput = File.createTempFile("audio_out", ".$ext", context.cacheDir)

            val cmdList = mutableListOf<String>()
            cmdList.add("-y")

            if (startMs != null && startMs > 0) {
                cmdList.add("-ss")
                cmdList.add(String.format(Locale.US, "%.3f", startMs / 1000.0))
            }

            cmdList.add("-i")
            cmdList.add(tempInput.absolutePath)

            if (endMs != null && endMs > (startMs ?: 0L)) {
                val dur = ((endMs - (startMs ?: 0L)) / 1000.0).coerceAtLeast(0.1)
                cmdList.add("-t")
                cmdList.add(String.format(Locale.US, "%.3f", dur))
            }

            cmdList.add("-vn")
            cmdList.add("-map")
            cmdList.add("0:a:0")

            when (format) {
                AudioExtractionFormat.MP3 -> {
                    cmdList.add("-c:a")
                    cmdList.add("libmp3lame")
                    cmdList.add("-q:a")
                    cmdList.add("2")
                }
                AudioExtractionFormat.WAV -> {
                    cmdList.add("-c:a")
                    cmdList.add("pcm_s16le")
                }
                AudioExtractionFormat.M4A -> {
                    cmdList.add("-c:a")
                    cmdList.add("aac")
                    cmdList.add("-b:a")
                    cmdList.add("256k")
                }
                AudioExtractionFormat.FLAC -> {
                    cmdList.add("-c:a")
                    cmdList.add("flac")
                }
                AudioExtractionFormat.ORIGINAL -> {
                    cmdList.add("-c:a")
                    cmdList.add("copy")
                }
            }

            cmdList.add(tempOutput.absolutePath)

            Log.i(TAG, "Executing audio extract: ${cmdList.joinToString(" ")}")
            val res = FFmpegRunner.execute(context, cmdList.toTypedArray(), totalDurationSec, onProgress)
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Audio extraction failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Extracted audio file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context,
                tempOutput,
                "${baseName}_audio.$ext",
                MediaType.AUDIO,
                mime
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Audio extraction error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Removes audio track from video (mute video). Uses lossless stream copy.
     */
    suspend fun removeAudio(
        context: Context,
        sourceUri: Uri,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null

        try {
            val metadata = VideoInfoInspector.inspectVideo(context, sourceUri)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "video" }
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "mute_in")
            tempOutput = File.createTempFile("mute_out", ".mp4", context.cacheDir)

            val cmd = arrayOf(
                "-y",
                "-i", tempInput.absolutePath,
                "-map", "0:v:0",
                "-c:v", "copy",
                "-an",
                "-movflags", "+faststart",
                tempOutput.absolutePath
            )

            val res = FFmpegRunner.execute(context, cmd, totalDurationSec, onProgress)
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Remove audio failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Muted video file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context,
                tempOutput,
                "${baseName}_muted.mp4",
                MediaType.VIDEO,
                "video/mp4"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Remove audio error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }
}
