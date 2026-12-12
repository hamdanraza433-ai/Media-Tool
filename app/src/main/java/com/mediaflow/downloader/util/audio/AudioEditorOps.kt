package com.mediaflow.downloader.util.audio

import android.content.Context
import android.net.Uri
import android.util.Log
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.video.FFmpegRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

object AudioEditorOps {

    private const val TAG = "AudioEditorOps"

    /**
     * Trims audio between startMs and endMs.
     */
    suspend fun trimAudio(
        context: Context,
        sourceUri: Uri,
        startMs: Long,
        endMs: Long,
        onProgress: ((AudioProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        if (endMs <= startMs) {
            return@withContext Result.failure(IllegalArgumentException("End time must be greater than start time"))
        }

        var tempInput: File? = null
        var tempOutput: File? = null

        try {
            val metadata = AudioInfoInspector.inspectAudio(context, sourceUri)
            val durationSec = ((endMs - startMs) / 1000.0).coerceAtLeast(0.5)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "audio" }

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "aud_trim_in")
            tempOutput = File.createTempFile("aud_trim_out", ".mp3", context.cacheDir)

            val cmd = arrayOf(
                "-y",
                "-ss", String.format(Locale.US, "%.3f", startMs.coerceAtLeast(0L) / 1000.0),
                "-i", tempInput.absolutePath,
                "-t", String.format(Locale.US, "%.3f", durationSec),
                "-vn",
                "-c:a", "libmp3lame",
                "-b:a", "192k",
                tempOutput.absolutePath
            )

            val res = FFmpegRunner.execute(context, cmd, durationSec, onProgress = { p ->
                onProgress?.invoke(
                    AudioProgressUpdate(p.percentage, p.currentTimeSeconds, p.totalTimeSeconds, p.speedRatio, p.estimatedRemainingSeconds, p.logOutput)
                )
            })

            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Trim failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Trimmed audio file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_trimmed.mp3", MediaType.AUDIO, "audio/mpeg"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Trim error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Merges multiple audio tracks together into a single continuous audio file, normalizing sample rate and channels.
     */
    suspend fun mergeAudio(
        context: Context,
        uris: List<Uri>,
        onProgress: ((AudioProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        if (uris.size < 2) {
            return@withContext Result.failure(IllegalArgumentException("At least 2 audio files are required to merge"))
        }

        val tempFiles = mutableListOf<File>()
        var tempOutput: File? = null

        try {
            var totalDuration = 0.0
            for (uri in uris) {
                val meta = AudioInfoInspector.inspectAudio(context, uri)
                totalDuration += (meta.durationMs / 1000.0).coerceAtLeast(0.5)
                tempFiles.add(FFmpegRunner.createTempFileFromUri(context, uri, "aud_part"))
            }

            tempOutput = File.createTempFile("aud_merged", ".mp3", context.cacheDir)

            val cmdList = mutableListOf("-y")
            val filterBuilder = StringBuilder()
            val concatInputs = StringBuilder()

            for (i in tempFiles.indices) {
                cmdList.add("-i")
                cmdList.add(tempFiles[i].absolutePath)
                filterBuilder.append("[$i:a]aresample=44100,aformat=sample_fmts=fltp:channel_layouts=stereo[a$i];")
                concatInputs.append("[a$i]")
            }
            filterBuilder.append("${concatInputs}concat=n=${tempFiles.size}:v=0:a=1[outa]")

            cmdList.addAll(
                listOf(
                    "-filter_complex", filterBuilder.toString(),
                    "-map", "[outa]",
                    "-c:a", "libmp3lame",
                    "-b:a", "192k",
                    tempOutput.absolutePath
                )
            )

            val res = FFmpegRunner.execute(context, cmdList.toTypedArray(), totalDuration, onProgress = { p ->
                onProgress?.invoke(
                    AudioProgressUpdate(p.percentage, p.currentTimeSeconds, p.totalTimeSeconds, p.speedRatio, p.estimatedRemainingSeconds, p.logOutput)
                )
            })

            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Merge failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Merged audio file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "merged_audio_${System.currentTimeMillis()}.mp3", MediaType.AUDIO, "audio/mpeg"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Merge error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempFiles.forEach { it.delete() }
            tempOutput?.delete()
        }
    }

    /**
     * Splits an audio file into multiple chunks of specified seconds.
     */
    suspend fun splitAudio(
        context: Context,
        sourceUri: Uri,
        segmentDurationSeconds: Int = 30,
        onProgress: ((AudioProgressUpdate) -> Unit)? = null
    ): Result<List<Uri>> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var outDir: File? = null
        try {
            val metadata = AudioInfoInspector.inspectAudio(context, sourceUri)
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "audio" }

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "aud_split_in")

            outDir = File(context.cacheDir, "aud_split_${System.currentTimeMillis()}").apply { mkdirs() }
            val templatePath = File(outDir, "part_%03d.mp3").absolutePath

            val cmd = arrayOf(
                "-y",
                "-i", tempInput.absolutePath,
                "-vn",
                "-c:a", "libmp3lame",
                "-b:a", "192k",
                "-segment_time", segmentDurationSeconds.coerceAtLeast(2).toString(),
                "-f", "segment",
                "-reset_timestamps", "1",
                templatePath
            )

            val res = FFmpegRunner.execute(context, cmd, totalDurationSec, onProgress = { p ->
                onProgress?.invoke(
                    AudioProgressUpdate(p.percentage, p.currentTimeSeconds, p.totalTimeSeconds, p.speedRatio, p.estimatedRemainingSeconds, p.logOutput)
                )
            })

            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Split failed"))

            val files = outDir.listFiles { f -> f.extension == "mp3" && f.length() > 0L }?.sortedBy { it.name } ?: emptyList()
            if (files.isEmpty()) return@withContext Result.failure(IllegalStateException("No audio segment files generated"))

            val savedUris = mutableListOf<Uri>()
            for ((index, file) in files.withIndex()) {
                val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                    context, file, "${baseName}_part_${index + 1}.mp3", MediaType.AUDIO, "audio/mpeg"
                )
                savedUris.add(savedUri)
                file.delete()
            }

            Result.success(savedUris)
        } catch (e: Exception) {
            Log.e(TAG, "Split error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            outDir?.deleteRecursively()
        }
    }

    /**
     * Reverses the audio track completely.
     */
    suspend fun reverseAudio(
        context: Context,
        sourceUri: Uri,
        onProgress: ((AudioProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null
        try {
            val metadata = AudioInfoInspector.inspectAudio(context, sourceUri)
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "audio" }

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "aud_rev_in")
            tempOutput = File.createTempFile("aud_rev_out", ".mp3", context.cacheDir)

            val cmd = arrayOf(
                "-y",
                "-i", tempInput.absolutePath,
                "-vn",
                "-af", "areverse",
                "-c:a", "libmp3lame",
                "-b:a", "192k",
                tempOutput.absolutePath
            )

            val res = FFmpegRunner.execute(context, cmd, totalDurationSec, onProgress = { p ->
                onProgress?.invoke(AudioProgressUpdate(p.percentage, p.currentTimeSeconds, p.totalTimeSeconds, p.speedRatio, p.estimatedRemainingSeconds, p.logOutput))
            })

            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Reverse failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Reversed audio file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_reversed.mp3", MediaType.AUDIO, "audio/mpeg"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Reverse error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Adjusts playback speed (0.5x to 2.0x) without altering pitch.
     */
    suspend fun changeSpeed(
        context: Context,
        sourceUri: Uri,
        multiplier: Float,
        onProgress: ((AudioProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        if (multiplier == 1.0f) {
            return@withContext Result.failure(IllegalArgumentException("Select a tempo different from 1.0x"))
        }

        var tempInput: File? = null
        var tempOutput: File? = null
        try {
            val metadata = AudioInfoInspector.inspectAudio(context, sourceUri)
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val expectedDuration = (totalDurationSec / multiplier).coerceAtLeast(0.5)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "audio" }

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "aud_spd_in")
            tempOutput = File.createTempFile("aud_spd_out", ".mp3", context.cacheDir)

            val filter = when {
                multiplier in 0.5f..2.0f -> "atempo=${String.format(Locale.US, "%.2f", multiplier)}"
                multiplier > 2.0f -> "atempo=2.0,atempo=${String.format(Locale.US, "%.2f", multiplier / 2.0f)}"
                else -> "atempo=0.5,atempo=${String.format(Locale.US, "%.2f", multiplier / 0.5f)}"
            }

            val cmd = arrayOf(
                "-y",
                "-i", tempInput.absolutePath,
                "-vn",
                "-af", filter,
                "-c:a", "libmp3lame",
                "-b:a", "192k",
                tempOutput.absolutePath
            )

            val res = FFmpegRunner.execute(context, cmd, expectedDuration, onProgress = { p ->
                onProgress?.invoke(AudioProgressUpdate(p.percentage, p.currentTimeSeconds, p.totalTimeSeconds, p.speedRatio, p.estimatedRemainingSeconds, p.logOutput))
            })

            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Speed change failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Speed-adjusted audio file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_speed_${multiplier}x.mp3", MediaType.AUDIO, "audio/mpeg"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Speed change error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Changes volume level (e.g. 0.5 for 50%, 1.5 for 150%, 2.0 for 200%).
     */
    suspend fun changeVolume(
        context: Context,
        sourceUri: Uri,
        volumeMultiplier: Float,
        onProgress: ((AudioProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null
        try {
            val metadata = AudioInfoInspector.inspectAudio(context, sourceUri)
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "audio" }

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "aud_vol_in")
            tempOutput = File.createTempFile("aud_vol_out", ".mp3", context.cacheDir)

            val cmd = arrayOf(
                "-y",
                "-i", tempInput.absolutePath,
                "-vn",
                "-af", "volume=${String.format(Locale.US, "%.2f", volumeMultiplier)}",
                "-c:a", "libmp3lame",
                "-b:a", "192k",
                tempOutput.absolutePath
            )

            val res = FFmpegRunner.execute(context, cmd, totalDurationSec, onProgress = { p ->
                onProgress?.invoke(AudioProgressUpdate(p.percentage, p.currentTimeSeconds, p.totalTimeSeconds, p.speedRatio, p.estimatedRemainingSeconds, p.logOutput))
            })

            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Volume change failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Volume-adjusted audio file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_volume_${(volumeMultiplier * 100).toInt()}pct.mp3", MediaType.AUDIO, "audio/mpeg"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Volume error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Normalizes audio volume to standard broadcast levels using dynamic audio normalizer (dynaudnorm).
     */
    suspend fun normalizeAudio(
        context: Context,
        sourceUri: Uri,
        onProgress: ((AudioProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null
        try {
            val metadata = AudioInfoInspector.inspectAudio(context, sourceUri)
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "audio" }

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "aud_norm_in")
            tempOutput = File.createTempFile("aud_norm_out", ".mp3", context.cacheDir)

            val cmd = arrayOf(
                "-y",
                "-i", tempInput.absolutePath,
                "-vn",
                "-af", "dynaudnorm=p=0.9:m=100:s=12:g=15",
                "-c:a", "libmp3lame",
                "-b:a", "192k",
                tempOutput.absolutePath
            )

            val res = FFmpegRunner.execute(context, cmd, totalDurationSec, onProgress = { p ->
                onProgress?.invoke(AudioProgressUpdate(p.percentage, p.currentTimeSeconds, p.totalTimeSeconds, p.speedRatio, p.estimatedRemainingSeconds, p.logOutput))
            })

            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Normalize failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Normalized audio file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_normalized.mp3", MediaType.AUDIO, "audio/mpeg"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Normalize error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Strips leading and trailing silence from audio tracks.
     */
    suspend fun removeSilence(
        context: Context,
        sourceUri: Uri,
        silenceThresholdDb: Int = -50,
        onProgress: ((AudioProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null
        try {
            val metadata = AudioInfoInspector.inspectAudio(context, sourceUri)
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "audio" }

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "aud_sil_in")
            tempOutput = File.createTempFile("aud_sil_out", ".mp3", context.cacheDir)

            val filter = "silenceremove=start_periods=1:start_duration=0.1:start_threshold=${silenceThresholdDb}dB:detection=peak,areverse,silenceremove=start_periods=1:start_duration=0.1:start_threshold=${silenceThresholdDb}dB:detection=peak,areverse"
            val cmd = arrayOf(
                "-y",
                "-i", tempInput.absolutePath,
                "-vn",
                "-af", filter,
                "-c:a", "libmp3lame",
                "-b:a", "192k",
                tempOutput.absolutePath
            )

            val res = FFmpegRunner.execute(context, cmd, totalDurationSec, onProgress = { p ->
                onProgress?.invoke(AudioProgressUpdate(p.percentage, p.currentTimeSeconds, p.totalTimeSeconds, p.speedRatio, p.estimatedRemainingSeconds, p.logOutput))
            })

            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Silence removal failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Silence-removed audio file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_no_silence.mp3", MediaType.AUDIO, "audio/mpeg"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Silence removal error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Applies smooth Fade In and Fade Out effects.
     */
    suspend fun applyFade(
        context: Context,
        sourceUri: Uri,
        fadeInSeconds: Float = 2.0f,
        fadeOutSeconds: Float = 3.0f,
        onProgress: ((AudioProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null
        try {
            val metadata = AudioInfoInspector.inspectAudio(context, sourceUri)
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "audio" }

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "aud_fade_in")
            tempOutput = File.createTempFile("aud_fade_out", ".mp3", context.cacheDir)

            val safeFadeIn = fadeInSeconds.toDouble().coerceIn(0.2, totalDurationSec * 0.45)
            val safeFadeOut = fadeOutSeconds.toDouble().coerceIn(0.2, totalDurationSec * 0.45)
            val fadeOutStart = (totalDurationSec - safeFadeOut).coerceAtLeast(safeFadeIn)
            val filter = "afade=t=in:ss=0:d=${String.format(Locale.US, "%.2f", safeFadeIn)},afade=t=out:st=${String.format(Locale.US, "%.2f", fadeOutStart)}:d=${String.format(Locale.US, "%.2f", safeFadeOut)}"

            val cmd = arrayOf(
                "-y",
                "-i", tempInput.absolutePath,
                "-vn",
                "-af", filter,
                "-c:a", "libmp3lame",
                "-b:a", "192k",
                tempOutput.absolutePath
            )

            val res = FFmpegRunner.execute(context, cmd, totalDurationSec, onProgress = { p ->
                onProgress?.invoke(AudioProgressUpdate(p.percentage, p.currentTimeSeconds, p.totalTimeSeconds, p.speedRatio, p.estimatedRemainingSeconds, p.logOutput))
            })

            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Fade failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Faded audio file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_faded.mp3", MediaType.AUDIO, "audio/mpeg"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Fade error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Converts channel configuration: Mono (1) to Stereo (2) or Stereo to Mono.
     */
    suspend fun convertChannels(
        context: Context,
        sourceUri: Uri,
        toMono: Boolean,
        onProgress: ((AudioProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null
        try {
            val metadata = AudioInfoInspector.inspectAudio(context, sourceUri)
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "audio" }

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "aud_ch_in")
            tempOutput = File.createTempFile("aud_ch_out", ".mp3", context.cacheDir)

            val targetChannels = if (toMono) 1 else 2
            val cmd = arrayOf(
                "-y",
                "-i", tempInput.absolutePath,
                "-vn",
                "-ac", targetChannels.toString(),
                "-c:a", "libmp3lame",
                "-b:a", "192k",
                tempOutput.absolutePath
            )

            val res = FFmpegRunner.execute(context, cmd, totalDurationSec, onProgress = { p ->
                onProgress?.invoke(AudioProgressUpdate(p.percentage, p.currentTimeSeconds, p.totalTimeSeconds, p.speedRatio, p.estimatedRemainingSeconds, p.logOutput))
            })

            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Channel conversion failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Channel-converted audio file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_${if (toMono) "mono" else "stereo"}.mp3", MediaType.AUDIO, "audio/mpeg"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Channel conversion error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Professional Ringtone Maker: trims clip to max 30s, applies smooth fade-in and fade-out,
     * normalizes volume, and exports as high-quality ringtone.
     */
    suspend fun makeRingtone(
        context: Context,
        sourceUri: Uri,
        startMs: Long,
        durationSeconds: Int = 30,
        onProgress: ((AudioProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null
        try {
            val metadata = AudioInfoInspector.inspectAudio(context, sourceUri)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "audio" }
            val maxAvailSec = ((metadata.durationMs - startMs).coerceAtLeast(1000L) / 1000.0)
            val durSec = minOf(durationSeconds.coerceIn(5, 40).toDouble(), maxAvailSec).coerceAtLeast(1.0)

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "ring_in")
            tempOutput = File.createTempFile("ring_out", ".mp3", context.cacheDir)

            val fadeInDur = minOf(1.5, durSec * 0.3)
            val fadeOutDur = minOf(2.5, durSec * 0.35)
            val fadeOutStart = (durSec - fadeOutDur).coerceAtLeast(fadeInDur)
            val filter = "dynaudnorm=p=0.9,afade=t=in:ss=0:d=${String.format(Locale.US, "%.2f", fadeInDur)},afade=t=out:st=${String.format(Locale.US, "%.2f", fadeOutStart)}:d=${String.format(Locale.US, "%.2f", fadeOutDur)}"

            val cmd = arrayOf(
                "-y",
                "-ss", String.format(Locale.US, "%.3f", startMs.coerceAtLeast(0L) / 1000.0),
                "-i", tempInput.absolutePath,
                "-t", String.format(Locale.US, "%.3f", durSec),
                "-vn",
                "-af", filter,
                "-c:a", "libmp3lame",
                "-b:a", "256k",
                tempOutput.absolutePath
            )

            val res = FFmpegRunner.execute(context, cmd, durSec, onProgress = { p ->
                onProgress?.invoke(AudioProgressUpdate(p.percentage, p.currentTimeSeconds, p.totalTimeSeconds, p.speedRatio, p.estimatedRemainingSeconds, p.logOutput))
            })

            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Ringtone creation failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Ringtone output file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_ringtone.mp3", MediaType.AUDIO, "audio/mpeg"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Ringtone error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }
}
