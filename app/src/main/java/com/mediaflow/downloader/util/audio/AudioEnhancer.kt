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
import kotlin.math.pow

object AudioEnhancer {

    private const val TAG = "AudioEnhancer"

    /**
     * Reduces background noise using highpass/lowpass conditioning and dynamic noise gate (agate).
     */
    suspend fun reduceNoise(
        context: Context,
        sourceUri: Uri,
        noiseFloorDb: Int = -25,
        onProgress: ((AudioProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null
        try {
            val metadata = AudioInfoInspector.inspectAudio(context, sourceUri)
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "audio" }

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "aud_denoise_in")
            tempOutput = File.createTempFile("aud_denoise_out", ".mp3", context.cacheDir)

            val thresholdLinear = 10.0.pow(noiseFloorDb.coerceIn(-60, -5) / 20.0).coerceIn(0.0005, 0.5)
            val filter = "highpass=f=85,lowpass=f=12000,agate=threshold=${String.format(Locale.US, "%.4f", thresholdLinear)}:range=0.06:attack=10:release=150,acompressor=threshold=-20dB:ratio=3"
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

            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Noise reduction failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Noise-reduced audio file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_noise_reduced.mp3", MediaType.AUDIO, "audio/mpeg"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Denoise error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Enhances speech clarity and voice presence with vocal EQ boosting and dynamic compression.
     */
    suspend fun enhanceVoice(
        context: Context,
        sourceUri: Uri,
        onProgress: ((AudioProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null
        try {
            val metadata = AudioInfoInspector.inspectAudio(context, sourceUri)
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val baseName = metadata.fileName.substringBeforeLast(".")

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "aud_voice_in")
            tempOutput = File.createTempFile("aud_voice_out", ".mp3", context.cacheDir)

            // Highpass to eliminate mic rumble + vocal presence EQ boost at 3kHz + dynamic compression
            val filter = "highpass=f=100,equalizer=f=3000:t=q:w=1.5:g=4.5,compand=attacks=0.05:decays=0.2:points=-80/-80|-45/-35|-24/-18|0/-3:gain=3"
            val cmd = arrayOf(
                "-y",
                "-i", tempInput.absolutePath,
                "-af", filter,
                "-c:a", "libmp3lame",
                "-b:a", "192k",
                tempOutput.absolutePath
            )

            val res = FFmpegRunner.execute(context, cmd, totalDurationSec, onProgress = { p ->
                onProgress?.invoke(AudioProgressUpdate(p.percentage, p.currentTimeSeconds, p.totalTimeSeconds, p.speedRatio, p.estimatedRemainingSeconds, p.logOutput))
            })

            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Voice enhancement failed"))

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_voice_enhanced.mp3", MediaType.AUDIO, "audio/mpeg"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Voice enhancement error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Applies Equalizer presets and custom Bass / Treble adjustments.
     */
    suspend fun applyEqualizer(
        context: Context,
        sourceUri: Uri,
        bassGainDb: Float = 0f,
        trebleGainDb: Float = 0f,
        preset: EqualizerPreset = EqualizerPreset.FLAT,
        onProgress: ((AudioProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null
        try {
            val metadata = AudioInfoInspector.inspectAudio(context, sourceUri)
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val baseName = metadata.fileName.substringBeforeLast(".")

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "aud_eq_in")
            tempOutput = File.createTempFile("aud_eq_out", ".mp3", context.cacheDir)

            val totalBass = bassGainDb + preset.bassGain
            val totalTreble = trebleGainDb + preset.trebleGain

            val filter = "bass=g=${String.format(Locale.US, "%.1f", totalBass)}:f=100,treble=g=${String.format(Locale.US, "%.1f", totalTreble)}:f=6000"
            val cmd = arrayOf(
                "-y",
                "-i", tempInput.absolutePath,
                "-af", filter,
                "-c:a", "libmp3lame",
                "-b:a", "192k",
                tempOutput.absolutePath
            )

            val res = FFmpegRunner.execute(context, cmd, totalDurationSec, onProgress = { p ->
                onProgress?.invoke(AudioProgressUpdate(p.percentage, p.currentTimeSeconds, p.totalTimeSeconds, p.speedRatio, p.estimatedRemainingSeconds, p.logOutput))
            })

            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Equalizer failed"))

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_eq.mp3", MediaType.AUDIO, "audio/mpeg"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Equalizer error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Removes 50Hz/60Hz AC electrical hum and high-frequency tape/cable hiss.
     */
    suspend fun removeHumAndHiss(
        context: Context,
        sourceUri: Uri,
        onProgress: ((AudioProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null
        try {
            val metadata = AudioInfoInspector.inspectAudio(context, sourceUri)
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val baseName = metadata.fileName.substringBeforeLast(".")

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "aud_hum_in")
            tempOutput = File.createTempFile("aud_hum_out", ".mp3", context.cacheDir)

            // Ground loop hum notch filters at 50Hz, 60Hz and 120Hz harmonic + lowpass for hiss
            val filter = "bandreject=f=50:w=4,bandreject=f=60:w=4,bandreject=f=120:w=6,lowpass=f=11000"
            val cmd = arrayOf(
                "-y",
                "-i", tempInput.absolutePath,
                "-af", filter,
                "-c:a", "libmp3lame",
                "-b:a", "192k",
                tempOutput.absolutePath
            )

            val res = FFmpegRunner.execute(context, cmd, totalDurationSec, onProgress = { p ->
                onProgress?.invoke(AudioProgressUpdate(p.percentage, p.currentTimeSeconds, p.totalTimeSeconds, p.speedRatio, p.estimatedRemainingSeconds, p.logOutput))
            })

            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Hum & Hiss removal failed"))

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_hum_removed.mp3", MediaType.AUDIO, "audio/mpeg"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Hum removal error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }
}

