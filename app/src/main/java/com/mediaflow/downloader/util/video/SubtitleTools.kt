package com.mediaflow.downloader.util.video

import android.content.Context
import android.net.Uri
import android.util.Log
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.MediaStoreUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.regex.Pattern

object SubtitleTools {

    private const val TAG = "SubtitleTools"

    private val srtTimePattern = Pattern.compile("(\\d{2}):(\\d{2}):(\\d{2})[,.](\\d{3})\\s*-->\\s*(\\d{2}):(\\d{2}):(\\d{2})[,.](\\d{3})")

    /**
     * Extracts an embedded subtitle track to an .srt or .vtt file.
     */
    suspend fun extractSubtitles(
        context: Context,
        sourceUri: Uri,
        trackIndex: Int = 0,
        asVtt: Boolean = false
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null

        try {
            val metadata = VideoInfoInspector.inspectVideo(context, sourceUri)
            if (metadata.subtitleTracksCount <= 0) {
                return@withContext Result.failure(IllegalStateException("No embedded subtitle tracks found in this video"))
            }

            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "video" }
            val ext = if (asVtt) "vtt" else "srt"
            val mime = if (asVtt) "text/vtt" else "application/x-subrip"

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "sub_in")
            tempOutput = File.createTempFile("sub_out", ".$ext", context.cacheDir)

            val cmd = arrayOf(
                "-y",
                "-i", tempInput.absolutePath,
                "-map", "0:s:$trackIndex",
                tempOutput.absolutePath
            )

            val res = FFmpegRunner.execute(context, cmd)
            if (res.isFailure || !tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(res.exceptionOrNull() ?: Exception("No embedded subtitles found or track $trackIndex extraction failed"))
            }

            val savedUri = MediaStoreUtils.createDocumentUri(
                context = context,
                fileName = "${baseName}_subtitles.$ext",
                mimeType = mime
            )

            val out = MediaStoreUtils.openOutputStream(context, savedUri)
                ?: return@withContext Result.failure(IllegalStateException("Could not open destination output stream"))
            out.use { output ->
                FileInputStream(tempOutput).use { it.copyTo(output) }
                output.flush()
            }
            MediaStoreUtils.finishMediaDownload(context, savedUri, mime)

            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Extract subtitles error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Adds an external subtitle file to a video.
     * @param hardcodeBurn If true, burns subtitles directly into video pixels. If false, embeds as a soft selectable track.
     */
    suspend fun addSubtitles(
        context: Context,
        videoUri: Uri,
        subtitleUri: Uri,
        hardcodeBurn: Boolean = false,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempVideo: File? = null
        var tempSub: File? = null
        var tempOutput: File? = null

        try {
            val metadata = VideoInfoInspector.inspectVideo(context, videoUri)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "video" }
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)

            tempVideo = FFmpegRunner.createTempFileFromUri(context, videoUri, "vid_sub")
            tempSub = File.createTempFile("sub_in", ".srt", context.cacheDir)

            val rawSubText = context.contentResolver.openInputStream(subtitleUri)?.bufferedReader()?.use { it.readText() }
                ?: return@withContext Result.failure(IllegalArgumentException("Could not read selected subtitle file"))
            if (rawSubText.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Selected subtitle file is empty"))
            }
            val normalizedSrt = if (rawSubText.trimStart().startsWith("WEBVTT")) {
                convertVttToSrt(rawSubText)
            } else {
                rawSubText
            }
            tempSub.writeText(normalizedSrt, Charsets.UTF_8)

            tempOutput = File.createTempFile("vid_sub_out", ".mp4", context.cacheDir)

            val cmd = if (hardcodeBurn) {
                // Escape path characters for FFmpeg subtitles filter
                val escapedSubPath = tempSub.absolutePath
                    .replace("\\", "/")
                    .replace(":", "\\:")
                    .replace("'", "\\'")
                val cmdList = mutableListOf(
                    "-y",
                    "-i", tempVideo.absolutePath,
                    "-map", "0:v:0",
                    "-map", "0:a:0?",
                    "-vf", "subtitles='$escapedSubPath'",
                    "-c:v", "libx264",
                    "-preset", "ultrafast",
                    "-pix_fmt", "yuv420p"
                )
                if (metadata.hasAudio) {
                    cmdList.addAll(listOf("-c:a", "copy"))
                } else {
                    cmdList.add("-an")
                }
                cmdList.addAll(listOf("-movflags", "+faststart", tempOutput.absolutePath))
                cmdList.toTypedArray()
            } else {
                // Soft embedding into MP4 container using mov_text subtitle codec
                val cmdList = mutableListOf(
                    "-y",
                    "-i", tempVideo.absolutePath,
                    "-i", tempSub.absolutePath,
                    "-map", "0:v:0",
                    "-map", "0:a:0?",
                    "-map", "1:0",
                    "-c:v", "copy"
                )
                if (metadata.hasAudio) {
                    cmdList.addAll(listOf("-c:a", "copy"))
                }
                cmdList.addAll(
                    listOf(
                        "-c:s", "mov_text",
                        "-metadata:s:s:0", "language=eng",
                        "-movflags", "+faststart",
                        tempOutput.absolutePath
                    )
                )
                cmdList.toTypedArray()
            }

            val res = FFmpegRunner.execute(context, cmd, totalDurationSec, onProgress)
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Embed subtitles failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Subtitled video file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context,
                tempOutput,
                "${baseName}_subtitled.mp4",
                MediaType.VIDEO,
                "video/mp4"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Add subtitles error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempVideo?.delete()
            tempSub?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Removes all subtitle tracks from a video without re-encoding video or audio.
     */
    suspend fun removeSubtitles(
        context: Context,
        sourceUri: Uri,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null

        try {
            val metadata = VideoInfoInspector.inspectVideo(context, sourceUri)
            val baseName = metadata.fileName.substringBeforeLast(".")
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "nosub_in")
            tempOutput = File.createTempFile("nosub_out", ".mp4", context.cacheDir)

            val cmd = arrayOf(
                "-y",
                "-i", tempInput.absolutePath,
                "-c", "copy",
                "-sn",
                tempOutput.absolutePath
            )

            val res = FFmpegRunner.execute(context, cmd, totalDurationSec, onProgress)
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Remove subtitles failed"))

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context,
                tempOutput,
                "${baseName}_no_subtitles.mp4",
                MediaType.VIDEO,
                "video/mp4"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Remove subtitles error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Converts SubRip (.srt) text content to WebVTT (.vtt) format.
     */
    fun convertSrtToVtt(srtContent: String): String {
        val lines = srtContent.lines()
        val out = StringBuilder()
        out.appendLine("WEBVTT")
        out.appendLine()

        for (line in lines) {
            val matcher = srtTimePattern.matcher(line)
            if (matcher.find()) {
                val startH = matcher.group(1)
                val startM = matcher.group(2)
                val startS = matcher.group(3)
                val startMs = matcher.group(4)

                val endH = matcher.group(5)
                val endM = matcher.group(6)
                val endS = matcher.group(7)
                val endMs = matcher.group(8)

                out.appendLine("$startH:$startM:$startS.$startMs --> $endH:$endM:$endS.$endMs")
            } else {
                out.appendLine(line)
            }
        }
        return out.toString().trimEnd()
    }

    /**
     * Converts WebVTT (.vtt) text content to SubRip (.srt) format.
     */
    fun convertVttToSrt(vttContent: String): String {
        val lines = vttContent.lines()
        val out = StringBuilder()
        var index = 1
        var seenTiming = false

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed == "WEBVTT" || trimmed.startsWith("NOTE") || trimmed.startsWith("STYLE")) {
                continue
            }

            val matcher = srtTimePattern.matcher(line)
            if (matcher.find()) {
                if (!seenTiming) {
                    out.appendLine(index.toString())
                    index++
                }
                val startH = matcher.group(1)
                val startM = matcher.group(2)
                val startS = matcher.group(3)
                val startMs = matcher.group(4)

                val endH = matcher.group(5)
                val endM = matcher.group(6)
                val endS = matcher.group(7)
                val endMs = matcher.group(8)

                out.appendLine("$startH:$startM:$startS,$startMs --> $endH:$endM:$endS,$endMs")
                seenTiming = true
            } else {
                if (trimmed.isEmpty()) {
                    seenTiming = false
                }
                out.appendLine(line)
            }
        }
        return out.toString().trimEnd()
    }

    /**
     * Shifts subtitle timestamps by a positive (delay) or negative (speed up) millisecond offset.
     */
    fun synchronizeSubtitles(content: String, offsetMs: Long): String {
        val lines = content.lines()
        val out = StringBuilder()

        for (line in lines) {
            val matcher = srtTimePattern.matcher(line)
            if (matcher.find()) {
                val isComma = line.contains(",")
                val sep = if (isComma) "," else "."

                val startH = matcher.group(1)?.toLongOrNull() ?: 0L
                val startM = matcher.group(2)?.toLongOrNull() ?: 0L
                val startS = matcher.group(3)?.toLongOrNull() ?: 0L
                val startMil = matcher.group(4)?.toLongOrNull() ?: 0L
                val startTotalMs = (startH * 3600000L + startM * 60000L + startS * 1000L + startMil + offsetMs).coerceAtLeast(0L)

                val endH = matcher.group(5)?.toLongOrNull() ?: 0L
                val endM = matcher.group(6)?.toLongOrNull() ?: 0L
                val endS = matcher.group(7)?.toLongOrNull() ?: 0L
                val endMil = matcher.group(8)?.toLongOrNull() ?: 0L
                val endTotalMs = (endH * 3600000L + endM * 60000L + endS * 1000L + endMil + offsetMs).coerceAtLeast(startTotalMs + 100L)

                val newStart = formatMsToTimestamp(startTotalMs, sep)
                val newEnd = formatMsToTimestamp(endTotalMs, sep)

                out.appendLine("$newStart --> $newEnd")
            } else {
                out.appendLine(line)
            }
        }
        return out.toString()
    }

    private fun formatMsToTimestamp(ms: Long, sep: String): String {
        val hours = ms / 3600000L
        val rem1 = ms % 3600000L
        val minutes = rem1 / 60000L
        val rem2 = rem1 % 60000L
        val seconds = rem2 / 1000L
        val millis = rem2 % 1000L
        return String.format(Locale.US, "%02d:%02d:%02d%s%03d", hours, minutes, seconds, sep, millis)
    }

    /**
     * Saves subtitle text to MediaStore / storage.
     */
    suspend fun saveSubtitleText(
        context: Context,
        fileName: String,
        content: String,
        asVtt: Boolean
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val ext = if (asVtt) "vtt" else "srt"
            val mime = if (asVtt) "text/vtt" else "application/x-subrip"
            val uri = MediaStoreUtils.createDocumentUri(context, "$fileName.$ext", mime)
            val out = MediaStoreUtils.openOutputStream(context, uri)
                ?: return@withContext Result.failure(IllegalStateException("Failed to open output stream"))
            out.use { stream ->
                stream.write(content.toByteArray(Charsets.UTF_8))
                stream.flush()
            }
            MediaStoreUtils.finishMediaDownload(context, uri, mime)
            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

