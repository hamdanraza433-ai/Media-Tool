package com.mediaflow.downloader.util.video

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class BatchVideoOperation(val displayName: String) {
    CONVERT("Batch Convert Format"),
    COMPRESS("Batch Compress"),
    EXTRACT_AUDIO("Batch Audio Extraction"),
    GENERATE_THUMBNAILS("Batch Thumbnail Generation")
}

data class BatchVideoState(
    val isRunning: Boolean = false,
    val currentIndex: Int = 0,
    val totalCount: Int = 0,
    val overallPercentage: Int = 0,
    val currentTaskName: String = "",
    val tasks: List<BatchVideoTask> = emptyList()
)

object BatchVideoProcessor {

    private const val TAG = "BatchVideoProcessor"

    suspend fun processBatch(
        context: Context,
        uris: List<Uri>,
        operation: BatchVideoOperation,
        targetFormat: SupportedVideoFormat = SupportedVideoFormat.MP4,
        videoCodec: VideoCodec = VideoCodec.H264,
        compressionPreset: CompressionPreset = CompressionPreset.BALANCED,
        audioFormat: AudioExtractionFormat = AudioExtractionFormat.MP3,
        onProgress: (BatchVideoState) -> Unit
    ) = withContext(Dispatchers.IO) {
        val tasks = uris.map { uri ->
            var name = "video_${System.currentTimeMillis()}"
            var size = 0L
            try {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nIdx != -1) name = cursor.getString(nIdx) ?: name
                        if (sIdx != -1) size = cursor.getLong(sIdx)
                    }
                }
            } catch (ignored: Exception) {}

            BatchVideoTask(
                sourceUri = uri,
                sourceName = name,
                sourceSizeBytes = size,
                status = BatchVideoTaskStatus.PENDING
            )
        }.toMutableList()

        var currentState = BatchVideoState(
            isRunning = true,
            currentIndex = 0,
            totalCount = tasks.size,
            overallPercentage = 0,
            currentTaskName = "Starting batch...",
            tasks = tasks.toList()
        )
        onProgress(currentState)

        for (i in tasks.indices) {
            val task = tasks[i]
            tasks[i] = task.copy(status = BatchVideoTaskStatus.PROCESSING)
            currentState = currentState.copy(
                currentIndex = i + 1,
                currentTaskName = "Processing ${task.sourceName} (${i + 1}/${tasks.size})",
                tasks = tasks.toList(),
                overallPercentage = ((i.toDouble() / tasks.size.toDouble()) * 100.0).toInt()
            )
            onProgress(currentState)

            try {
                val resultUri: Result<Uri> = when (operation) {
                    BatchVideoOperation.CONVERT -> {
                        val safeFormat = if (targetFormat.isSupported) targetFormat else SupportedVideoFormat.MP4
                        val safeCodec = if (videoCodec.isSupported) videoCodec else VideoCodec.H264
                        VideoConverter.convertVideo(
                            context = context,
                            sourceUri = task.sourceUri,
                            targetFormat = safeFormat,
                            codec = safeCodec,
                            onProgress = { pUpdate ->
                                tasks[i] = tasks[i].copy(progressPercentage = pUpdate.percentage)
                                val currentOverall = (((i.toDouble() + (pUpdate.percentage / 100.0)) / tasks.size.toDouble()) * 100.0).toInt()
                                onProgress(currentState.copy(overallPercentage = currentOverall, tasks = tasks.toList()))
                            }
                        )
                    }
                    BatchVideoOperation.COMPRESS -> {
                        val compRes = VideoCompressor.compressVideo(
                            context = context,
                            sourceUri = task.sourceUri,
                            preset = compressionPreset,
                            codec = videoCodec,
                            onProgress = { pUpdate ->
                                tasks[i] = tasks[i].copy(progressPercentage = pUpdate.percentage)
                                val currentOverall = (((i.toDouble() + (pUpdate.percentage / 100.0)) / tasks.size.toDouble()) * 100.0).toInt()
                                onProgress(currentState.copy(overallPercentage = currentOverall, tasks = tasks.toList()))
                            }
                        )
                        if (compRes.isSuccess) Result.success(compRes.getOrThrow().outputUri)
                        else Result.failure(compRes.exceptionOrNull() ?: Exception("Compression failed"))
                    }
                    BatchVideoOperation.EXTRACT_AUDIO -> {
                        VideoAudioOps.extractAudio(
                            context = context,
                            sourceUri = task.sourceUri,
                            format = audioFormat,
                            onProgress = { pUpdate ->
                                tasks[i] = tasks[i].copy(progressPercentage = pUpdate.percentage)
                                val currentOverall = (((i.toDouble() + (pUpdate.percentage / 100.0)) / tasks.size.toDouble()) * 100.0).toInt()
                                onProgress(currentState.copy(overallPercentage = currentOverall, tasks = tasks.toList()))
                            }
                        )
                    }
                    BatchVideoOperation.GENERATE_THUMBNAILS -> {
                        VideoToImageOps.extractFrameToGallery(
                            context = context,
                            sourceUri = task.sourceUri,
                            timestampMs = 1500L
                        )
                    }
                }

                if (resultUri.isSuccess) {
                    tasks[i] = tasks[i].copy(
                        status = BatchVideoTaskStatus.COMPLETED,
                        outputUri = resultUri.getOrThrow(),
                        progressPercentage = 100
                    )
                } else {
                    tasks[i] = tasks[i].copy(
                        status = BatchVideoTaskStatus.FAILED,
                        errorMessage = resultUri.exceptionOrNull()?.message ?: "Task failed",
                        progressPercentage = 0
                    )
                }
            } catch (c: CancellationException) {
                tasks[i] = tasks[i].copy(
                    status = BatchVideoTaskStatus.FAILED,
                    errorMessage = "Cancelled by user"
                )
                throw c
            } catch (e: Exception) {
                Log.e(TAG, "Batch task failed for ${task.sourceName}: ${e.message}")
                tasks[i] = tasks[i].copy(
                    status = BatchVideoTaskStatus.FAILED,
                    errorMessage = e.message ?: "Task error"
                )
            }

            currentState = currentState.copy(
                overallPercentage = (((i + 1).toDouble() / tasks.size.toDouble()) * 100.0).toInt(),
                tasks = tasks.toList()
            )
            onProgress(currentState)
        }

        onProgress(
            currentState.copy(
                isRunning = false,
                currentTaskName = "Batch complete! (${tasks.count { it.status == BatchVideoTaskStatus.COMPLETED }} succeeded, ${tasks.count { it.status == BatchVideoTaskStatus.FAILED }} failed)",
                overallPercentage = 100,
                tasks = tasks.toList()
            )
        )
    }
}

