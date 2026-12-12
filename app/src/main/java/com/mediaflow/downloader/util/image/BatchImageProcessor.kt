package com.mediaflow.downloader.util.image

import android.content.Context
import android.net.Uri
import com.mediaflow.downloader.util.MediaStoreUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

enum class BatchOperationType(val title: String) {
    CONVERT("Batch Convert"),
    COMPRESS("Batch Compress"),
    RESIZE("Batch Resize"),
    GRAYSCALE("Batch Grayscale"),
    STRIP_EXIF("Batch Strip EXIF")
}

data class BatchProgressState(
    val isRunning: Boolean = false,
    val totalCount: Int = 0,
    val completedCount: Int = 0,
    val failedCount: Int = 0,
    val currentItemName: String = "",
    val tasks: List<BatchImageTask> = emptyList()
)

object BatchImageProcessor {

    suspend fun processBatch(
        context: Context,
        uris: List<Uri>,
        operation: BatchOperationType,
        targetFormat: SupportedImageFormat = SupportedImageFormat.JPG,
        quality: Int = 85,
        resizePercentage: Int = 50,
        onProgress: (BatchProgressState) -> Unit
    ): List<BatchImageTask> = withContext(Dispatchers.IO) {
        val taskList = uris.map { uri ->
            val name = MediaStoreUtils.getFileNameFromUri(context, uri)
            val size = runCatching {
                context.contentResolver.openFileDescriptor(uri, "r")?.statSize ?: 0L
            }.getOrDefault(0L)
            BatchImageTask(
                sourceUri = uri,
                sourceName = name,
                sourceSizeBytes = size,
                status = BatchTaskStatus.PENDING
            )
        }.toMutableList()

        var completed = 0
        var failed = 0

        onProgress(
            BatchProgressState(
                isRunning = true,
                totalCount = taskList.size,
                completedCount = 0,
                failedCount = 0,
                currentItemName = taskList.firstOrNull()?.sourceName ?: "",
                tasks = taskList.toList()
            )
        )

        for (i in taskList.indices) {
            currentCoroutineContext().ensureActive()
            val task = taskList[i]
            taskList[i] = task.copy(status = BatchTaskStatus.PROCESSING)

            onProgress(
                BatchProgressState(
                    isRunning = true,
                    totalCount = taskList.size,
                    completedCount = completed,
                    failedCount = failed,
                    currentItemName = task.sourceName,
                    tasks = taskList.toList()
                )
            )

            try {
                val outputUriResult: Result<Uri> = when (operation) {
                    BatchOperationType.CONVERT -> {
                        ImageConverter.convertImage(context, task.sourceUri, targetFormat, quality)
                    }
                    BatchOperationType.COMPRESS -> {
                        val comp = ImageCompressor.compressPreview(context, task.sourceUri, quality, targetFormat)
                        if (comp.isSuccess) {
                            val res = comp.getOrThrow()
                            ImageCompressor.saveCompressedImage(context, task.sourceUri, res.compressedBytes, targetFormat)
                        } else {
                            Result.failure(comp.exceptionOrNull() ?: Exception("Compression failed"))
                        }
                    }
                    BatchOperationType.RESIZE -> {
                        ImageResizer.resizeByPercentage(context, task.sourceUri, resizePercentage, targetFormat, quality)
                    }
                    BatchOperationType.GRAYSCALE -> {
                        val dec = ImageDecoderHelper.decodeBitmap(context, task.sourceUri)
                        if (dec.isSuccess) {
                            val src = dec.getOrThrow()
                            val gray = ImageEditorEffects.toGrayscale(src)
                            src.recycle()
                            val res = ImageEditorEffects.saveProcessedBitmap(context, gray, "grayscale", targetFormat)
                            gray.recycle()
                            res
                        } else {
                            Result.failure(dec.exceptionOrNull() ?: Exception("Failed to decode"))
                        }
                    }
                    BatchOperationType.STRIP_EXIF -> {
                        AdvancedImageTools.stripMetadata(context, task.sourceUri)
                    }
                }

                if (outputUriResult.isSuccess) {
                    val outUri = outputUriResult.getOrThrow()
                    val outSize = runCatching {
                        context.contentResolver.openFileDescriptor(outUri, "r")?.statSize ?: 0L
                    }.getOrDefault(0L)
                    completed++
                    taskList[i] = task.copy(
                        status = BatchTaskStatus.COMPLETED,
                        outputUri = outUri,
                        outputSizeBytes = outSize
                    )
                } else {
                    failed++
                    taskList[i] = task.copy(
                        status = BatchTaskStatus.FAILED,
                        errorMessage = outputUriResult.exceptionOrNull()?.message ?: "Unknown error"
                    )
                }
            } catch (ce: CancellationException) {
                taskList[i] = task.copy(
                    status = BatchTaskStatus.FAILED,
                    errorMessage = "Operation cancelled"
                )
                throw ce
            } catch (e: Exception) {
                failed++
                taskList[i] = task.copy(
                    status = BatchTaskStatus.FAILED,
                    errorMessage = e.message ?: "Failed"
                )
            }

            onProgress(
                BatchProgressState(
                    isRunning = true,
                    totalCount = taskList.size,
                    completedCount = completed,
                    failedCount = failed,
                    currentItemName = task.sourceName,
                    tasks = taskList.toList()
                )
            )
        }

        onProgress(
            BatchProgressState(
                isRunning = false,
                totalCount = taskList.size,
                completedCount = completed,
                failedCount = failed,
                currentItemName = "Batch processing finished",
                tasks = taskList.toList()
            )
        )

        taskList.toList()
    }
}

