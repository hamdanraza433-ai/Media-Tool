package com.mediaflow.downloader.util.video

import android.content.Context
import android.net.Uri
import android.util.Log
import com.mediaflow.downloader.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

object VideoEditorOps {

    private const val TAG = "VideoEditorOps"

    /**
     * Trims a video between startMs and endMs.
     */
    suspend fun trimVideo(
        context: Context,
        sourceUri: Uri,
        startMs: Long,
        endMs: Long,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        if (endMs <= startMs) {
            return@withContext Result.failure(IllegalArgumentException("End time must be greater than start time"))
        }

        var tempInput: File? = null
        var tempOutput: File? = null
        try {
            val metadata = VideoInfoInspector.inspectVideo(context, sourceUri)
            val durationSec = ((endMs - startMs) / 1000.0).coerceAtLeast(0.5)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "video" }

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "trim_in")
            tempOutput = File.createTempFile("trim_out", ".mp4", context.cacheDir)

            val startSec = String.format(Locale.US, "%.3f", startMs.coerceAtLeast(0L) / 1000.0)
            val durationParam = String.format(Locale.US, "%.3f", durationSec)

            val cmdList = mutableListOf(
                "-y",
                "-ss", startSec,
                "-i", tempInput.absolutePath,
                "-t", durationParam,
                "-map", "0:v:0",
                "-map", "0:a:0?",
                "-c:v", "libx264",
                "-preset", "ultrafast",
                "-pix_fmt", "yuv420p"
            )
            if (metadata.hasAudio) {
                cmdList.addAll(listOf("-c:a", "aac", "-b:a", "128k"))
            } else {
                cmdList.add("-an")
            }
            cmdList.addAll(listOf("-movflags", "+faststart", tempOutput.absolutePath))

            val res = FFmpegRunner.execute(context, cmdList.toTypedArray(), durationSec, onProgress)
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Trim failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Trimmed video file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_trimmed.mp4", MediaType.VIDEO, "video/mp4"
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
     * Merges multiple videos together into a single file, normalizing resolution, FPS, and audio tracks.
     */
    suspend fun mergeVideos(
        context: Context,
        uris: List<Uri>,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        if (uris.size < 2) {
            return@withContext Result.failure(IllegalArgumentException("At least 2 videos are required to merge"))
        }

        val tempFiles = mutableListOf<File>()
        var tempOutput: File? = null

        try {
            val metas = mutableListOf<VideoMetadataDetails>()
            var totalDuration = 0.0
            for (uri in uris) {
                val meta = VideoInfoInspector.inspectVideo(context, uri)
                metas.add(meta)
                totalDuration += (meta.durationMs / 1000.0).coerceAtLeast(0.5)
                tempFiles.add(FFmpegRunner.createTempFileFromUri(context, uri, "merge_part"))
            }

            val firstMeta = metas.first()
            val rawW = firstMeta.displayWidth.let { if (it > 0) it else 1280 }
            val rawH = firstMeta.displayHeight.let { if (it > 0) it else 720 }
            val scaleFactor = if (maxOf(rawW, rawH) > 1280) 1280f / maxOf(rawW, rawH).toFloat() else 1f
            val targetW = ((rawW * scaleFactor).toInt().coerceAtLeast(320)).let { if (it % 2 != 0) it - 1 else it }
            val targetH = ((rawH * scaleFactor).toInt().coerceAtLeast(240)).let { if (it % 2 != 0) it - 1 else it }
            val anyHasAudio = metas.any { it.hasAudio }

            tempOutput = File.createTempFile("merged_out", ".mp4", context.cacheDir)

            val cmdList = mutableListOf("-y")
            for (file in tempFiles) {
                cmdList.add("-i")
                cmdList.add(file.absolutePath)
            }

            val filterBuilder = StringBuilder()
            val concatInputs = StringBuilder()

            for (i in tempFiles.indices) {
                filterBuilder.append(
                    "[$i:v]scale=$targetW:$targetH:force_original_aspect_ratio=decrease," +
                        "pad=$targetW:$targetH:(ow-iw)/2:(oh-ih)/2:black,setsar=1,fps=30,format=yuv420p[v$i];"
                )
                if (anyHasAudio) {
                    if (metas[i].hasAudio) {
                        filterBuilder.append("[$i:a]aresample=44100,aformat=sample_fmts=fltp:channel_layouts=stereo[a$i];")
                    } else {
                        val durSec = String.format(Locale.US, "%.3f", (metas[i].durationMs / 1000.0).coerceAtLeast(0.5))
                        filterBuilder.append("anullsrc=channel_layout=stereo:sample_rate=44100:d=$durSec[a$i];")
                    }
                    concatInputs.append("[v$i][a$i]")
                } else {
                    concatInputs.append("[v$i]")
                }
            }

            if (anyHasAudio) {
                filterBuilder.append("${concatInputs}concat=n=${tempFiles.size}:v=1:a=1[outv][outa]")
            } else {
                filterBuilder.append("${concatInputs}concat=n=${tempFiles.size}:v=1:a=0[outv]")
            }

            cmdList.add("-filter_complex")
            cmdList.add(filterBuilder.toString())
            cmdList.add("-map")
            cmdList.add("[outv]")
            if (anyHasAudio) {
                cmdList.add("-map")
                cmdList.add("[outa]")
            }
            cmdList.addAll(listOf("-c:v", "libx264", "-preset", "ultrafast", "-pix_fmt", "yuv420p"))
            if (anyHasAudio) {
                cmdList.addAll(listOf("-c:a", "aac", "-b:a", "128k"))
            } else {
                cmdList.add("-an")
            }
            cmdList.addAll(listOf("-movflags", "+faststart", tempOutput.absolutePath))

            val res = FFmpegRunner.execute(context, cmdList.toTypedArray(), totalDuration, onProgress)
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Merge failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Merged video file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "merged_video_${System.currentTimeMillis()}.mp4", MediaType.VIDEO, "video/mp4"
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
     * Splits a video into equal-length segments (e.g. 30 seconds for WhatsApp Status / Stories).
     */
    suspend fun splitVideo(
        context: Context,
        sourceUri: Uri,
        segmentDurationSeconds: Int = 30,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null
    ): Result<List<Uri>> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var outDir: File? = null
        try {
            val metadata = VideoInfoInspector.inspectVideo(context, sourceUri)
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "video" }

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "split_in")

            outDir = File(context.cacheDir, "split_${System.currentTimeMillis()}").apply { mkdirs() }
            val templatePath = File(outDir, "part_%03d.mp4").absolutePath

            val cmd = arrayOf(
                "-y",
                "-i", tempInput.absolutePath,
                "-map", "0:v:0",
                "-map", "0:a:0?",
                "-c", "copy",
                "-segment_time", segmentDurationSeconds.coerceAtLeast(2).toString(),
                "-f", "segment",
                "-reset_timestamps", "1",
                templatePath
            )

            val res = FFmpegRunner.execute(context, cmd, totalDurationSec, onProgress)
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Split failed"))

            val producedFiles = outDir.listFiles { file -> file.extension == "mp4" && file.length() > 0L }
                ?.sortedBy { it.name } ?: emptyList()
            if (producedFiles.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("No segment files produced"))
            }

            val savedUris = mutableListOf<Uri>()
            for ((index, file) in producedFiles.withIndex()) {
                val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                    context,
                    file,
                    "${baseName}_part_${index + 1}.mp4",
                    MediaType.VIDEO,
                    "video/mp4"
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
     * Crops video to specified dimensions (x, y, width, height) or aspect preset.
     */
    suspend fun cropVideo(
        context: Context,
        sourceUri: Uri,
        cropW: Int,
        cropH: Int,
        cropX: Int,
        cropY: Int,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null
        try {
            val metadata = VideoInfoInspector.inspectVideo(context, sourceUri)
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "video" }

            val dispW = metadata.displayWidth.coerceAtLeast(2)
            val dispH = metadata.displayHeight.coerceAtLeast(2)

            val safeX = cropX.coerceIn(0, (dispW - 2).coerceAtLeast(0))
            val safeY = cropY.coerceIn(0, (dispH - 2).coerceAtLeast(0))
            val maxW = (dispW - safeX).coerceAtLeast(2)
            val maxH = (dispH - safeY).coerceAtLeast(2)
            val evenW = cropW.coerceIn(2, maxW).let { if (it % 2 != 0) it - 1 else it }.coerceAtLeast(2)
            val evenH = cropH.coerceIn(2, maxH).let { if (it % 2 != 0) it - 1 else it }.coerceAtLeast(2)

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "crop_in")
            tempOutput = File.createTempFile("crop_out", ".mp4", context.cacheDir)

            val filter = "crop=$evenW:$evenH:$safeX:$safeY"
            val cmd = arrayOf(
                "-y",
                "-i", tempInput.absolutePath,
                "-map", "0:v:0",
                "-map", "0:a:0?",
                "-vf", filter,
                "-c:v", "libx264",
                "-preset", "ultrafast",
                "-pix_fmt", "yuv420p",
                "-c:a", "copy",
                "-movflags", "+faststart",
                tempOutput.absolutePath
            )

            val res = FFmpegRunner.execute(context, cmd, totalDurationSec, onProgress)
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Crop failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Cropped video file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_cropped.mp4", MediaType.VIDEO, "video/mp4"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Crop error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Rotates and/or flips a video in a single pass.
     */
    suspend fun transformVideo(
        context: Context,
        sourceUri: Uri,
        rotateDegrees: Int = 0,
        flipHorizontal: Boolean = false,
        flipVertical: Boolean = false,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val filters = mutableListOf<String>()
        when ((rotateDegrees % 360 + 360) % 360) {
            90 -> filters.add("transpose=1")
            180 -> filters.add("transpose=1,transpose=1")
            270 -> filters.add("transpose=2")
        }
        if (flipHorizontal) filters.add("hflip")
        if (flipVertical) filters.add("vflip")

        if (filters.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Select a rotation angle or flip option first"))
        }

        var tempInput: File? = null
        var tempOutput: File? = null
        try {
            val metadata = VideoInfoInspector.inspectVideo(context, sourceUri)
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "video" }

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "trans_in")
            tempOutput = File.createTempFile("trans_out", ".mp4", context.cacheDir)

            val cmd = arrayOf(
                "-y",
                "-i", tempInput.absolutePath,
                "-map", "0:v:0",
                "-map", "0:a:0?",
                "-vf", filters.joinToString(","),
                "-c:v", "libx264",
                "-preset", "ultrafast",
                "-pix_fmt", "yuv420p",
                "-c:a", "copy",
                "-movflags", "+faststart",
                tempOutput.absolutePath
            )

            val res = FFmpegRunner.execute(context, cmd, totalDurationSec, onProgress)
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Transform failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Transformed video file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_transformed.mp4", MediaType.VIDEO, "video/mp4"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Transform error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Rotates video by degrees (90, 180, 270).
     */
    suspend fun rotateVideo(
        context: Context,
        sourceUri: Uri,
        degrees: Int,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null
    ): Result<Uri> = transformVideo(
        context = context,
        sourceUri = sourceUri,
        rotateDegrees = degrees,
        onProgress = onProgress
    )

    /**
     * Flips video horizontally or vertically.
     */
    suspend fun flipVideo(
        context: Context,
        sourceUri: Uri,
        horizontal: Boolean,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null
    ): Result<Uri> = transformVideo(
        context = context,
        sourceUri = sourceUri,
        flipHorizontal = horizontal,
        flipVertical = !horizontal,
        onProgress = onProgress
    )

    /**
     * Reverses video frames and audio (if present) backwards.
     */
    suspend fun reverseVideo(
        context: Context,
        sourceUri: Uri,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null
        try {
            val metadata = VideoInfoInspector.inspectVideo(context, sourceUri)
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "video" }

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "rev_in")
            tempOutput = File.createTempFile("rev_out", ".mp4", context.cacheDir)

            val cmdList = mutableListOf(
                "-y",
                "-i", tempInput.absolutePath,
                "-map", "0:v:0",
                "-vf", "reverse",
                "-c:v", "libx264",
                "-preset", "ultrafast",
                "-pix_fmt", "yuv420p"
            )
            if (metadata.hasAudio) {
                cmdList.addAll(listOf("-map", "0:a:0", "-af", "areverse", "-c:a", "aac", "-b:a", "128k"))
            } else {
                cmdList.add("-an")
            }
            cmdList.addAll(listOf("-movflags", "+faststart", tempOutput.absolutePath))

            val res = FFmpegRunner.execute(context, cmdList.toTypedArray(), totalDurationSec, onProgress)
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Reverse failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Reversed video file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_reversed.mp4", MediaType.VIDEO, "video/mp4"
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
     * Changes video playback speed (0.25x to 4.0x) with optional audio tempo synchronization.
     */
    suspend fun changeSpeed(
        context: Context,
        sourceUri: Uri,
        speedMultiplier: Float,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        if (speedMultiplier == 1.0f) {
            return@withContext Result.failure(IllegalArgumentException("Select a speed different from 1.0x"))
        }

        var tempInput: File? = null
        var tempOutput: File? = null
        try {
            val metadata = VideoInfoInspector.inspectVideo(context, sourceUri)
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val expectedDuration = (totalDurationSec / speedMultiplier).coerceAtLeast(0.5)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "video" }

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "speed_in")
            tempOutput = File.createTempFile("speed_out", ".mp4", context.cacheDir)

            val videoPtsFilter = "setpts=${String.format(Locale.US, "%.4f", 1.0f / speedMultiplier)}*PTS"
            val cmdList = mutableListOf(
                "-y",
                "-i", tempInput.absolutePath
            )

            if (metadata.hasAudio) {
                val audioFilter = when {
                    speedMultiplier == 4.0f -> "atempo=2.0,atempo=2.0"
                    speedMultiplier == 0.25f -> "atempo=0.5,atempo=0.5"
                    speedMultiplier in 0.5f..2.0f -> "atempo=${String.format(Locale.US, "%.2f", speedMultiplier)}"
                    speedMultiplier > 2.0f -> "atempo=2.0,atempo=${String.format(Locale.US, "%.2f", speedMultiplier / 2.0f)}"
                    else -> "atempo=0.5,atempo=${String.format(Locale.US, "%.2f", speedMultiplier / 0.5f)}"
                }
                cmdList.addAll(
                    listOf(
                        "-filter_complex", "[0:v:0]$videoPtsFilter[v];[0:a:0]$audioFilter[a]",
                        "-map", "[v]",
                        "-map", "[a]",
                        "-c:a", "aac",
                        "-b:a", "128k"
                    )
                )
            } else {
                cmdList.addAll(
                    listOf(
                        "-map", "0:v:0",
                        "-vf", videoPtsFilter,
                        "-an"
                    )
                )
            }

            cmdList.addAll(
                listOf(
                    "-c:v", "libx264",
                    "-preset", "ultrafast",
                    "-pix_fmt", "yuv420p",
                    "-movflags", "+faststart",
                    tempOutput.absolutePath
                )
            )

            val res = FFmpegRunner.execute(context, cmdList.toTypedArray(), expectedDuration, onProgress)
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Speed change failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Speed-adjusted video file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_speed_${speedMultiplier}x.mp4", MediaType.VIDEO, "video/mp4"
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
     * Changes frame rate and/or aspect ratio in a single pass.
     */
    suspend fun adjustFpsAndAspect(
        context: Context,
        sourceUri: Uri,
        targetFps: Int? = null,
        aspectPreset: VideoAspectPreset = VideoAspectPreset.ORIGINAL,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        if (targetFps == null && aspectPreset == VideoAspectPreset.ORIGINAL) {
            return@withContext Result.failure(IllegalArgumentException("Select a target frame rate or aspect ratio"))
        }

        var tempInput: File? = null
        var tempOutput: File? = null
        try {
            val metadata = VideoInfoInspector.inspectVideo(context, sourceUri)
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "video" }

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "fps_asp_in")
            tempOutput = File.createTempFile("fps_asp_out", ".mp4", context.cacheDir)

            val filters = mutableListOf<String>()
            if (aspectPreset != VideoAspectPreset.ORIGINAL) {
                val (targetW, targetH) = when (aspectPreset) {
                    VideoAspectPreset.LANDSCAPE_16_9 -> 1280 to 720
                    VideoAspectPreset.PORTRAIT_9_16 -> 720 to 1280
                    VideoAspectPreset.SQUARE_1_1 -> 1080 to 1080
                    VideoAspectPreset.STANDARD_4_3 -> 1280 to 960
                    VideoAspectPreset.CINEMA_21_9 -> 1680 to 720
                    VideoAspectPreset.ORIGINAL -> 1280 to 720
                }
                filters.add("scale=$targetW:$targetH:force_original_aspect_ratio=decrease,pad=$targetW:$targetH:(ow-iw)/2:(oh-ih)/2:black")
            } else {
                filters.add("scale=trunc(iw/2)*2:trunc(ih/2)*2")
            }
            if (targetFps != null && targetFps > 0) {
                filters.add("fps=$targetFps")
            }

            val cmdList = mutableListOf(
                "-y",
                "-i", tempInput.absolutePath,
                "-map", "0:v:0",
                "-map", "0:a:0?",
                "-vf", filters.joinToString(","),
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

            val res = FFmpegRunner.execute(context, cmdList.toTypedArray(), totalDurationSec, onProgress)
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("FPS/Aspect adjustment failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Output video file is empty"))
            }

            val suffix = buildString {
                if (targetFps != null) append("_${targetFps}fps")
                if (aspectPreset != VideoAspectPreset.ORIGINAL) append("_${aspectPreset.name.lowercase()}")
            }.ifBlank { "_adjusted" }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}${suffix}.mp4", MediaType.VIDEO, "video/mp4"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "FPS/Aspect error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }

    /**
     * Changes frame rate (e.g. 24, 30, 60 fps).
     */
    suspend fun changeFrameRate(
        context: Context,
        sourceUri: Uri,
        targetFps: Int,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null
    ): Result<Uri> = adjustFpsAndAspect(
        context = context,
        sourceUri = sourceUri,
        targetFps = targetFps,
        aspectPreset = VideoAspectPreset.ORIGINAL,
        onProgress = onProgress
    )

    /**
     * Converts aspect ratio (e.g. 16:9, 9:16, 1:1, 4:3) with smart padding to preserve content.
     */
    suspend fun convertAspectRatio(
        context: Context,
        sourceUri: Uri,
        aspectPreset: VideoAspectPreset,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null
    ): Result<Uri> = adjustFpsAndAspect(
        context = context,
        sourceUri = sourceUri,
        targetFps = null,
        aspectPreset = aspectPreset,
        onProgress = onProgress
    )

    /**
     * Stabilizes shaky video using FFmpeg deshake filter.
     */
    suspend fun stabilizeVideo(
        context: Context,
        sourceUri: Uri,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var tempInput: File? = null
        var tempOutput: File? = null
        try {
            val metadata = VideoInfoInspector.inspectVideo(context, sourceUri)
            val totalDurationSec = (metadata.durationMs / 1000.0).coerceAtLeast(1.0)
            val baseName = metadata.fileName.substringBeforeLast(".").ifBlank { "video" }

            tempInput = FFmpegRunner.createTempFileFromUri(context, sourceUri, "stab_in")
            tempOutput = File.createTempFile("stab_out", ".mp4", context.cacheDir)

            val cmd = arrayOf(
                "-y",
                "-i", tempInput.absolutePath,
                "-map", "0:v:0",
                "-map", "0:a:0?",
                "-vf", "deshake,scale=trunc(iw/2)*2:trunc(ih/2)*2",
                "-c:v", "libx264",
                "-preset", "ultrafast",
                "-pix_fmt", "yuv420p",
                "-c:a", "copy",
                "-movflags", "+faststart",
                tempOutput.absolutePath
            )

            val res = FFmpegRunner.execute(context, cmd, totalDurationSec, onProgress)
            if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull() ?: Exception("Stabilization failed"))
            if (!tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Stabilized video file is empty"))
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context, tempOutput, "${baseName}_stabilized.mp4", MediaType.VIDEO, "video/mp4"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Stabilize error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }
}
