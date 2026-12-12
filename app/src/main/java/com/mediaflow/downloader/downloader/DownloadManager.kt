package com.mediaflow.downloader.downloader

import android.content.Context
import android.net.Uri
import com.mediaflow.downloader.data.model.DownloadItem
import com.mediaflow.downloader.data.model.DownloadStatus
import com.mediaflow.downloader.data.model.MediaFormat
import com.mediaflow.downloader.data.model.MediaInfo
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.data.repository.DownloadRepository
import com.mediaflow.downloader.util.MediaStoreUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

data class QueuedDownloadTask(
    val dbId: Long,
    val mediaInfo: MediaInfo,
    val format: MediaFormat,
    val destinationUri: Uri
)

class DownloadManager(
    private val context: Context,
    private val repository: DownloadRepository,
    private val downloader: MediaDownloader
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queueMutex = Mutex()

    private val activeJobs = ConcurrentHashMap<Long, Job>()
    private val queuedTasks = ConcurrentHashMap<Long, QueuedDownloadTask>()

    var maxConcurrentDownloads: Int = 3

    private val _activeProgress = MutableStateFlow<Map<Long, DownloadProgress>>(emptyMap())
    val activeProgress: StateFlow<Map<Long, DownloadProgress>> = _activeProgress.asStateFlow()

    fun enqueueDownload(
        mediaInfo: MediaInfo,
        format: MediaFormat,
        customFileName: String? = null
    ): Long {
        val extension = format.container.lowercase()
        val fileName = if (!customFileName.isNullOrBlank()) {
            val sanitized = MediaStoreUtils.sanitizeFileName(customFileName)
            if (sanitized.endsWith(".$extension", ignoreCase = true)) sanitized else "$sanitized.$extension"
        } else {
            val sanitizedTitle = MediaStoreUtils.sanitizeFileName(mediaInfo.title)
            val itemSuffix = when {
                format.itemIndex != null -> " - Item ${format.itemIndex}"
                format.id.contains("carousel_item_") -> {
                    val itemNum = Regex("""carousel_item_(\d+)""").find(format.id)?.groupValues?.get(1)
                    if (itemNum != null) " - Item $itemNum" else ""
                }
                format.id.contains("tiktok_img_") -> {
                    val num = Regex("""tiktok_img_(\d+)""").find(format.id)?.groupValues?.get(1)
                    if (num != null) " - Photo ${num.toInt() + 1}" else ""
                }
                format.id.contains("x_photo_") -> {
                    val num = Regex("""x_photo_(\d+)""").find(format.id)?.groupValues?.get(1)
                    if (num != null) " - Photo ${num.toInt() + 1}" else ""
                }
                format.id.contains("reddit_gallery_") -> {
                    val num = Regex("""reddit_gallery_(\d+)""").find(format.id)?.groupValues?.get(1)
                    if (num != null) " - Photo ${num.toInt() + 1}" else ""
                }
                format.isAudioOnly -> " - Audio"
                else -> ""
            }
            "$sanitizedTitle$itemSuffix.$extension"
        }

        val mimeType = when (extension) {
            "mp4" -> "video/mp4"
            "m4a" -> "audio/mp4"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "flac" -> "audio/flac"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "webm" -> "video/webm"
            else -> "*/*"
        }

        // 1. Create MediaStore URI
        val destinationUri = MediaStoreUtils.createMediaUri(
            context = context,
            fileName = fileName,
            mediaType = format.mediaType,
            mimeType = mimeType
        )

        android.util.Log.i("MediaFlow-Audit", "[STAGE 4: Storage Allocated] uri=$destinationUri, fileName=$fileName, mimeType=$mimeType")

        // 2. Insert item into database as QUEUED
        val item = DownloadItem(
            originalUrl = mediaInfo.originalUrl,
            title = fileName.substringBeforeLast("."),
            thumbnailUrl = format.itemThumbnailUrl ?: mediaInfo.thumbnailUrl,
            platform = mediaInfo.platform,
            fileName = fileName,
            fileType = format.mediaType,
            quality = format.qualityLabel,
            localUri = destinationUri.toString(),
            status = DownloadStatus.QUEUED,
            totalBytes = format.estimatedSizeBytes,
            downloadedBytes = 0L,
            errorMessage = null
        )

        val downloadId = System.currentTimeMillis()

        scope.launch {
            val dbId = repository.insertDownload(item)
            val task = QueuedDownloadTask(dbId, mediaInfo, format, destinationUri)
            queuedTasks[dbId] = task
            processQueue()
        }

        return downloadId
    }

    private fun processQueue() {
        scope.launch {
            queueMutex.withLock {
                val availableSlots = maxConcurrentDownloads - activeJobs.size
                if (availableSlots <= 0) return@withLock

                // Find pending queued tasks
                val pending = queuedTasks.values.filter { !activeJobs.containsKey(it.dbId) }.take(availableSlots)
                for (task in pending) {
                    startDownloadJob(task)
                }
            }
        }
    }

    private fun startDownloadJob(task: QueuedDownloadTask) {
        val dbId = task.dbId
        val job = scope.launch {
            val initialItem = repository.getAllDownloads().firstOrNull { it.id == dbId } ?: return@launch
            repository.updateDownload(initialItem.copy(status = DownloadStatus.DOWNLOADING))
            android.util.Log.i("MediaFlow-Audit", "[STAGE 5: Job Started] dbId=$dbId, title=${task.mediaInfo.title}")

            var lastProgress: DownloadProgress? = null

            val result = downloader.download(
                downloadId = dbId,
                mediaInfo = task.mediaInfo,
                format = task.format,
                destinationUri = task.destinationUri,
                onProgress = { progress ->
                    lastProgress = progress
                    _activeProgress.update { current -> current + (dbId to progress) }
                }
            )

            _activeProgress.update { current -> current - dbId }
            activeJobs.remove(dbId)
            queuedTasks.remove(dbId)

            val finalItem = repository.getAllDownloads().firstOrNull { it.id == dbId } ?: initialItem

            if (result.isSuccess) {
                android.util.Log.i("MediaFlow-Audit", "[STAGE 6: Job Complete] dbId=$dbId, downloadedBytes=${lastProgress?.downloadedBytes}")
                repository.updateDownload(
                    finalItem.copy(
                        status = DownloadStatus.COMPLETED,
                        downloadedBytes = lastProgress?.downloadedBytes ?: finalItem.totalBytes,
                        totalBytes = lastProgress?.totalBytes ?: finalItem.totalBytes
                    )
                )
            } else {
                val errorMsg = result.exceptionOrNull()?.localizedMessage ?: "Download failed."
                android.util.Log.e("MediaFlow-Audit", "[STAGE 5/6: Job Failed] dbId=$dbId, error=$errorMsg")
                repository.updateDownload(
                    finalItem.copy(
                        status = DownloadStatus.FAILED,
                        errorMessage = errorMsg
                    )
                )
            }

            // Trigger next item in queue
            processQueue()
        }

        activeJobs[dbId] = job
    }

    fun pauseDownload(dbId: Long) {
        val job = activeJobs.remove(dbId)
        job?.cancel()

        _activeProgress.update { it - dbId }

        scope.launch {
            val item = repository.getAllDownloads().firstOrNull { it.id == dbId }
            if (item != null) {
                repository.updateDownload(
                    item.copy(status = DownloadStatus.PAUSED)
                )
            }
            processQueue()
        }
    }

    fun resumeDownload(dbId: Long) {
        scope.launch {
            val item = repository.getAllDownloads().firstOrNull { it.id == dbId } ?: return@launch
            repository.updateDownload(item.copy(status = DownloadStatus.QUEUED))

            val existingTask = queuedTasks[dbId]
            if (existingTask == null && !item.localUri.isNullOrBlank()) {
                // Reconstruct task from DB item
                val destinationUri = Uri.parse(item.localUri)
                val format = MediaFormat(
                    id = "resume_$dbId",
                    qualityLabel = item.quality,
                    mediaType = item.fileType,
                    container = item.fileName.substringAfterLast("."),
                    downloadUrl = item.originalUrl,
                    estimatedSizeBytes = item.totalBytes
                )
                val mediaInfo = MediaInfo(
                    id = dbId.toString(),
                    originalUrl = item.originalUrl,
                    platform = item.platform,
                    title = item.title,
                    formats = listOf(format)
                )
                queuedTasks[dbId] = QueuedDownloadTask(dbId, mediaInfo, format, destinationUri)
            }

            processQueue()
        }
    }

    fun pauseAll() {
        val activeIds = activeJobs.keys.toList()
        for (id in activeIds) {
            pauseDownload(id)
        }
    }

    fun resumeAll() {
        scope.launch {
            val paused = repository.getAllDownloads().filter { it.status == DownloadStatus.PAUSED }
            for (item in paused) {
                resumeDownload(item.id)
            }
        }
    }

    fun cancelAll() {
        val activeIds = activeJobs.keys.toList()
        for (id in activeIds) {
            cancelDownload(id)
        }
        queuedTasks.clear()
        scope.launch {
            val pending = repository.getAllDownloads().filter {
                it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.PAUSED
            }
            for (item in pending) {
                if (!item.localUri.isNullOrBlank()) {
                    runCatching { MediaStoreUtils.deleteMedia(context, Uri.parse(item.localUri)) }
                }
                repository.updateDownload(item.copy(status = DownloadStatus.CANCELLED))
            }
        }
    }

    fun cancelDownload(dbId: Long) {
        val job = activeJobs.remove(dbId)
        job?.cancel()
        queuedTasks.remove(dbId)
        downloader.cleanTempFiles(dbId)

        _activeProgress.update { it - dbId }

        scope.launch {
            val item = repository.getAllDownloads().firstOrNull { it.id == dbId }
            if (item != null) {
                if (!item.localUri.isNullOrBlank()) {
                    runCatching { MediaStoreUtils.deleteMedia(context, Uri.parse(item.localUri)) }
                }
                repository.updateDownload(
                    item.copy(
                        status = DownloadStatus.CANCELLED,
                        errorMessage = "Download was cancelled."
                    )
                )
            }
            processQueue()
        }
    }

    fun isDownloading(dbId: Long): Boolean {
        return activeJobs.containsKey(dbId)
    }

    fun isPaused(dbId: Long): Boolean {
        return !activeJobs.containsKey(dbId) && queuedTasks.containsKey(dbId)
    }
}
