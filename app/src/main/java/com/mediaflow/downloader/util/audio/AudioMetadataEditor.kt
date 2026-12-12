package com.mediaflow.downloader.util.audio

import android.content.Context
import android.net.Uri
import android.util.Log
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.video.FFmpegRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object AudioMetadataEditor {

    private const val TAG = "AudioMetadataEditor"

    private val copyCompatibleExtensions = mapOf(
        "mp3" to "audio/mpeg",
        "m4a" to "audio/mp4",
        "flac" to "audio/flac",
        "wav" to "audio/wav",
        "wma" to "audio/x-ms-wma",
        "aiff" to "audio/aiff"
    )

    private fun resolveOutputContainer(fileName: String): Pair<String, String> {
        val rawExt = fileName.substringAfterLast(".", "").lowercase()
        val mime = copyCompatibleExtensions[rawExt]
        return if (mime != null) rawExt to mime else "mp3" to "audio/mpeg"
    }

    /**
     * Updates ID3 tags (title, artist, album, genre, year, track number) without re-encoding audio when container supports it.
     */
    suspend fun updateMetadata(
        context: Context,
        sourceUri: Uri,
        title: String? = null,
        artist: String? = null,
        album: String? = null,
        genre: String? = null,
        year: String? = null,
        trackNumber: String? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null

        try {
            val metadata = AudioInfoInspector.inspectAudio(context, sourceUri)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "audio_${System.currentTimeMillis()}" }
            val rawExt = metadata.fileName.substringAfterLast(".", "").lowercase()
            val canCopy = copyCompatibleExtensions.containsKey(rawExt)
            val (ext, mime) = resolveOutputContainer(metadata.fileName)

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "meta_in")
            tempOutput = File.createTempFile("meta_out", ".$ext", context.cacheDir)

            val cmdList = mutableListOf<String>()
            cmdList.add("-y")
            cmdList.add("-i")
            cmdList.add(tempInput.absolutePath)
            if (canCopy) {
                cmdList.add("-codec")
                cmdList.add("copy")
            } else {
                cmdList.addAll(listOf("-c:a", "libmp3lame", "-b:a", "192k"))
            }

            if (!title.isNullOrBlank()) {
                cmdList.add("-metadata")
                cmdList.add("title=$title")
            }
            if (!artist.isNullOrBlank()) {
                cmdList.add("-metadata")
                cmdList.add("artist=$artist")
            }
            if (!album.isNullOrBlank()) {
                cmdList.add("-metadata")
                cmdList.add("album=$album")
            }
            if (!genre.isNullOrBlank()) {
                cmdList.add("-metadata")
                cmdList.add("genre=$genre")
            }
            if (!year.isNullOrBlank()) {
                cmdList.add("-metadata")
                cmdList.add("date=$year")
            }
            if (!trackNumber.isNullOrBlank()) {
                cmdList.add("-metadata")
                cmdList.add("track=$trackNumber")
            }

            cmdList.add(tempOutput.absolutePath)

            val res = FFmpegRunner.execute(context, cmdList.toTypedArray())
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Metadata update failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(Exception("Metadata output file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_tagged.$ext", MediaType.AUDIO, mime
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Update metadata error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Embeds an image (JPG or PNG) as the album cover art into the audio file.
     */
    suspend fun embedArtwork(
        context: Context,
        audioUri: Uri,
        imageUri: Uri
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempAudio: File? = null
        var tempImage: File? = null
        var tempOutput: File? = null

        try {
            val metadata = AudioInfoInspector.inspectAudio(context, audioUri)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "audio_${System.currentTimeMillis()}" }
            val isMp3 = metadata.fileName.substringAfterLast(".", "").equals("mp3", ignoreCase = true)

            tempAudio = FFmpegRunner.createTempFileFromUri(context, audioUri, "art_aud_in")
            tempImage = FFmpegRunner.createTempFileFromUri(context, imageUri, "art_img_in")
            tempOutput = File.createTempFile("art_out", ".mp3", context.cacheDir)

            val cmdList = mutableListOf(
                "-y",
                "-i", tempAudio.absolutePath,
                "-i", tempImage.absolutePath,
                "-map", "0:a:0",
                "-map", "1:v:0"
            )
            if (isMp3) {
                cmdList.addAll(listOf("-c:a", "copy"))
            } else {
                cmdList.addAll(listOf("-c:a", "libmp3lame", "-b:a", "192k"))
            }
            cmdList.addAll(
                listOf(
                    "-c:v", "mjpeg",
                    "-id3v2_version", "3",
                    "-metadata:s:v", "title=Album cover",
                    "-metadata:s:v", "comment=Cover (front)",
                    tempOutput.absolutePath
                )
            )

            val res = FFmpegRunner.execute(context, cmdList.toTypedArray())
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Embed artwork failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(Exception("Embed artwork produced empty output"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_art.mp3", MediaType.AUDIO, "audio/mpeg"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Embed artwork error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempAudio?.delete()
            tempImage?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Removes album artwork from audio file.
     */
    suspend fun removeArtwork(
        context: Context,
        audioUri: Uri
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempAudio: File? = null
        var tempOutput: File? = null

        try {
            val metadata = AudioInfoInspector.inspectAudio(context, audioUri)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "audio_${System.currentTimeMillis()}" }
            val rawExt = metadata.fileName.substringAfterLast(".", "").lowercase()
            val canCopy = copyCompatibleExtensions.containsKey(rawExt)
            val (ext, mime) = resolveOutputContainer(metadata.fileName)

            tempAudio = FFmpegRunner.createTempFileFromUri(context, audioUri, "noart_in")
            tempOutput = File.createTempFile("noart_out", ".$ext", context.cacheDir)

            val cmd = if (canCopy) {
                arrayOf("-y", "-i", tempAudio.absolutePath, "-vn", "-codec:a", "copy", tempOutput.absolutePath)
            } else {
                arrayOf("-y", "-i", tempAudio.absolutePath, "-vn", "-c:a", "libmp3lame", "-b:a", "192k", tempOutput.absolutePath)
            }

            val res = FFmpegRunner.execute(context, cmd)
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Remove artwork failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(Exception("Remove artwork produced empty output"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_no_art.$ext", MediaType.AUDIO, mime
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Remove artwork error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempAudio?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Strips all ID3 tags and private metadata from an audio file.
     */
    suspend fun cleanMetadata(
        context: Context,
        audioUri: Uri
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempAudio: File? = null
        var tempOutput: File? = null

        try {
            val metadata = AudioInfoInspector.inspectAudio(context, audioUri)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "audio_${System.currentTimeMillis()}" }
            val rawExt = metadata.fileName.substringAfterLast(".", "").lowercase()
            val canCopy = copyCompatibleExtensions.containsKey(rawExt)
            val (ext, mime) = resolveOutputContainer(metadata.fileName)

            tempAudio = FFmpegRunner.createTempFileFromUri(context, audioUri, "clean_in")
            tempOutput = File.createTempFile("clean_out", ".$ext", context.cacheDir)

            val cmd = if (canCopy) {
                arrayOf("-y", "-i", tempAudio.absolutePath, "-map_metadata", "-1", "-codec", "copy", tempOutput.absolutePath)
            } else {
                arrayOf("-y", "-i", tempAudio.absolutePath, "-map_metadata", "-1", "-c:a", "libmp3lame", "-b:a", "192k", tempOutput.absolutePath)
            }

            val res = FFmpegRunner.execute(context, cmd)
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Clean metadata failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(Exception("Clean metadata produced empty output"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_cleaned.$ext", MediaType.AUDIO, mime
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Clean metadata error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempAudio?.delete()
            tempOutput?.delete()
        }
    }
}

