package com.mediaflow.downloader.util.audio

import android.content.Context
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.video.FFmpegRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import kotlin.math.abs

data class AudioDuplicateGroup(
    val primaryUri: Uri,
    val duplicateUris: List<Uri>,
    val similarityReason: String
)

data class AudioComparisonDetails(
    val audioA: AudioMetadataDetails,
    val audioB: AudioMetadataDetails,
    val sizeDifferenceBytes: Long,
    val durationDifferenceMs: Long,
    val bitrateDifferenceBps: Long,
    val isSameFormat: Boolean
)

object AdvancedAudioTools {

    private const val TAG = "AdvancedAudioTools"

    /**
     * Encodes an audio file to a Base64 data string.
     */
    suspend fun audioToBase64(context: Context, audioUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val mime = context.contentResolver.getType(audioUri) ?: "audio/mpeg"
            val outputStream = ByteArrayOutputStream()

            context.contentResolver.openInputStream(audioUri)?.use { input: InputStream ->
                input.copyTo(outputStream)
            } ?: return@withContext Result.failure(IllegalStateException("Could not read audio stream"))

            val encoded = Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
            Result.success("data:$mime;base64,$encoded")
        } catch (e: Exception) {
            Log.e(TAG, "Audio to Base64 error: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Decodes a Base64 string into an audio file and saves it to the device library.
     */
    suspend fun base64ToAudio(
        context: Context,
        base64String: String,
        targetFormat: SupportedAudioFormat = SupportedAudioFormat.MP3
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempFile: File? = null
        try {
            val cleaned = if (base64String.contains(",")) {
                base64String.substringAfter(",").trim()
            } else {
                base64String.trim()
            }
            if (cleaned.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Base64 string cannot be empty"))
            }

            val bytes = Base64.decode(cleaned, Base64.DEFAULT)
            if (bytes.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Decoded Base64 audio is empty"))
            }

            val safeFormat = if (targetFormat.isSupported) targetFormat else SupportedAudioFormat.MP3
            tempFile = File.createTempFile("decoded_aud_", ".${safeFormat.extension}", context.cacheDir)

            FileOutputStream(tempFile).use { out ->
                out.write(bytes)
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context = context,
                tempFile = tempFile,
                targetFileName = "decoded_audio_${System.currentTimeMillis()}.${safeFormat.extension}",
                mediaType = MediaType.AUDIO,
                mimeType = safeFormat.mimeType
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Base64 to Audio error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempFile?.delete()
        }
    }

    /**
     * Compares two audio tracks side-by-side.
     */
    suspend fun compareAudioTracks(
        context: Context,
        uriA: Uri,
        uriB: Uri
    ): Result<AudioComparisonDetails> = withContext(Dispatchers.IO) {
        try {
            val metaA = AudioInfoInspector.inspectAudio(context, uriA)
            val metaB = AudioInfoInspector.inspectAudio(context, uriB)

            val sizeDiff = abs(metaA.fileSizeBytes - metaB.fileSizeBytes)
            val durDiff = abs(metaA.durationMs - metaB.durationMs)
            val bitDiff = abs(metaA.bitrateBps - metaB.bitrateBps)
            val sameFormat = metaA.formatName.equals(metaB.formatName, ignoreCase = true)

            Result.success(
                AudioComparisonDetails(
                    audioA = metaA,
                    audioB = metaB,
                    sizeDifferenceBytes = sizeDiff,
                    durationDifferenceMs = durDiff,
                    bitrateDifferenceBps = bitDiff,
                    isSameFormat = sameFormat
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Audio comparison error: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Finds duplicate audio files across a selected list by duration and size tolerances.
     */
    suspend fun findDuplicateAudio(
        context: Context,
        uris: List<Uri>
    ): List<AudioDuplicateGroup> = withContext(Dispatchers.IO) {
        val metadataList = uris.map { uri -> AudioInfoInspector.inspectAudio(context, uri) }
        val duplicates = mutableListOf<AudioDuplicateGroup>()
        val processed = mutableSetOf<String>()

        for (i in metadataList.indices) {
            val a = metadataList[i]
            if (processed.contains(a.filePath)) continue

            val groupMatches = mutableListOf<Uri>()
            for (j in (i + 1) until metadataList.size) {
                val b = metadataList[j]
                if (processed.contains(b.filePath)) continue

                // Duplicate criteria: exact file size OR duration within 1000ms and matching sample rate
                val isExactSize = a.fileSizeBytes > 0 && a.fileSizeBytes == b.fileSizeBytes
                val isNearDuration = a.durationMs > 0 && abs(a.durationMs - b.durationMs) <= 1000L && a.sampleRateHz == b.sampleRateHz

                if (isExactSize || isNearDuration) {
                    groupMatches.add(Uri.parse(b.filePath))
                    processed.add(b.filePath)
                }
            }

            if (groupMatches.isNotEmpty()) {
                processed.add(a.filePath)
                duplicates.add(
                    AudioDuplicateGroup(
                        primaryUri = Uri.parse(a.filePath),
                        duplicateUris = groupMatches,
                        similarityReason = "Identical duration (${a.durationFormatted}) & audio properties"
                    )
                )
            }
        }

        duplicates
    }
}

