package com.mediaflow.downloader.util.audio

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class BatchAudioState(
    val isRunning: Boolean = false,
    val currentIndex: Int = 0,
    val totalCount: Int = 0,
    val overallPercentage: Int = 0,
    val currentTaskName: String = "",
    val tasks: List<BatchAudioTask> = emptyList()
)

object BatchAudioProcessor {

    private const val TAG = "BatchAudioProcessor"

    suspend fun processBatch(
        context: Context,
        uris: List<Uri>,
        operation: BatchAudioOperation,
        targetFormat: SupportedAudioFormat = SupportedAudioFormat.MP3,
        compressionPreset: AudioCompressionPreset = AudioCompressionPreset.BALANCED,
        batchArtist: String? = null,
        batchAlbum: String? = null,
        batchGenre: String? = null,
        batchYear: String? = null,
        onProgress: (BatchAudioState) -> Unit
    ) = withContext(Dispatchers.IO) {
        val tasks = uris.map { uri ->
            var name = "audio_${System.currentTimeMillis()}"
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
            if (size <= 0L) {
                try {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                        if (afd.length > 0L) size = afd.length
                    }
                } catch (_: Exception) {}
            }

            BatchAudioTask(
                sourceUri = uri,
                sourceName = name,
                sourceSizeBytes = size,
                status = BatchAudioTaskStatus.PENDING
            )
        }.toMutableList()

        var currentState = BatchAudioState(
            isRunning = true,
            currentIndex = 0,
            totalCount = tasks.size,
            overallPercentage = 0,
            currentTaskName = "Starting audio batch...",
            tasks = tasks.toList()
        )
        onProgress(currentState)

        for (i in tasks.indices) {
            val task = tasks[i]
            tasks[i] = task.copy(status = BatchAudioTaskStatus.PROCESSING)
            currentState = currentState.copy(
                currentIndex = i + 1,
                currentTaskName = "Processing ${task.sourceName} (${i + 1}/${tasks.size})",
                tasks = tasks.toList(),
                overallPercentage = ((i.toDouble() / tasks.size.toDouble()) * 100.0).toInt()
            )
            onProgress(currentState)

            try {
                val resultUri: Result<Uri> = when (operation) {
                    BatchAudioOperation.CONVERT -> {
                        val safeFormat = if (targetFormat.isSupported) targetFormat else SupportedAudioFormat.MP3
                        AudioConverter.convertAudio(
                            context = context,
                            sourceUri = task.sourceUri,
                            targetFormat = safeFormat,
                            onProgress = { p ->
                                tasks[i] = tasks[i].copy(progressPercentage = p.percentage)
                                val currentOverall = (((i.toDouble() + (p.percentage / 100.0)) / tasks.size.toDouble()) * 100.0).toInt()
                                onProgress(currentState.copy(overallPercentage = currentOverall, tasks = tasks.toList()))
                            }
                        )
                    }
                    BatchAudioOperation.COMPRESS -> {
                        val compRes = AudioCompressor.compressAudio(
                            context = context,
                            sourceUri = task.sourceUri,
                            preset = compressionPreset,
                            onProgress = { p ->
                                tasks[i] = tasks[i].copy(progressPercentage = p.percentage)
                                val currentOverall = (((i.toDouble() + (p.percentage / 100.0)) / tasks.size.toDouble()) * 100.0).toInt()
                                onProgress(currentState.copy(overallPercentage = currentOverall, tasks = tasks.toList()))
                            }
                        )
                        if (compRes.isSuccess) Result.success(compRes.getOrThrow().outputUri)
                        else Result.failure(compRes.exceptionOrNull() ?: Exception("Compression failed"))
                    }
                    BatchAudioOperation.NORMALIZE -> {
                        AudioEditorOps.normalizeAudio(
                            context = context,
                            sourceUri = task.sourceUri,
                            onProgress = { p ->
                                tasks[i] = tasks[i].copy(progressPercentage = p.percentage)
                                val currentOverall = (((i.toDouble() + (p.percentage / 100.0)) / tasks.size.toDouble()) * 100.0).toInt()
                                onProgress(currentState.copy(overallPercentage = currentOverall, tasks = tasks.toList()))
                            }
                        )
                    }
                    BatchAudioOperation.NOISE_REDUCE -> {
                        AudioEnhancer.reduceNoise(
                            context = context,
                            sourceUri = task.sourceUri,
                            onProgress = { p ->
                                tasks[i] = tasks[i].copy(progressPercentage = p.percentage)
                                val currentOverall = (((i.toDouble() + (p.percentage / 100.0)) / tasks.size.toDouble()) * 100.0).toInt()
                                onProgress(currentState.copy(overallPercentage = currentOverall, tasks = tasks.toList()))
                            }
                        )
                    }
                    BatchAudioOperation.EDIT_METADATA -> {
                        AudioMetadataEditor.updateMetadata(
                            context = context,
                            sourceUri = task.sourceUri,
                            artist = batchArtist,
                            album = batchAlbum,
                            genre = batchGenre,
                            year = batchYear
                        )
                    }
                }

                if (resultUri.isSuccess) {
                    tasks[i] = tasks[i].copy(
                        status = BatchAudioTaskStatus.COMPLETED,
                        outputUri = resultUri.getOrThrow(),
                        progressPercentage = 100
                    )
                } else {
                    tasks[i] = tasks[i].copy(
                        status = BatchAudioTaskStatus.FAILED,
                        errorMessage = resultUri.exceptionOrNull()?.message ?: "Task failed",
                        progressPercentage = 0
                    )
                }
            } catch (c: CancellationException) {
                tasks[i] = tasks[i].copy(
                    status = BatchAudioTaskStatus.FAILED,
                    errorMessage = "Cancelled by user"
                )
                throw c
            } catch (e: Exception) {
                Log.e(TAG, "Batch audio error for ${task.sourceName}: ${e.message}")
                tasks[i] = tasks[i].copy(
                    status = BatchAudioTaskStatus.FAILED,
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
                currentTaskName = "Batch complete! (${tasks.count { it.status == BatchAudioTaskStatus.COMPLETED }} succeeded, ${tasks.count { it.status == BatchAudioTaskStatus.FAILED }} failed)",
                overallPercentage = 100,
                tasks = tasks.toList()
            )
        )
    }
}

