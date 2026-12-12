package com.mediaflow.downloader.ui.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mediaflow.downloader.MediaFlowApplication
import com.mediaflow.downloader.data.model.DownloadItem
import com.mediaflow.downloader.downloader.DownloadProgress
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DownloadsViewModel : ViewModel() {

    private val app get() = MediaFlowApplication.instance
    private val repository = app.downloadRepository
    private val downloadManager = app.downloadManager

    val downloads: StateFlow<List<DownloadItem>> = repository.downloadsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeProgress: StateFlow<Map<Long, DownloadProgress>> = downloadManager.activeProgress

    init {
        viewModelScope.launch {
            repository.refreshDownloads()
        }
    }

    fun deleteDownload(item: DownloadItem, deleteFile: Boolean = true) {
        viewModelScope.launch {
            repository.deleteDownload(item, deleteFile)
        }
    }

    fun cancelDownload(downloadId: Long) {
        downloadManager.cancelDownload(downloadId)
    }

    fun pauseDownload(downloadId: Long) {
        downloadManager.pauseDownload(downloadId)
    }

    fun resumeDownload(downloadId: Long) {
        downloadManager.resumeDownload(downloadId)
    }

    fun pauseAll() {
        downloadManager.pauseAll()
    }

    fun resumeAll() {
        downloadManager.resumeAll()
    }

    fun cancelAll() {
        downloadManager.cancelAll()
    }

    fun clearCompleted(deleteFiles: Boolean = false) {
        viewModelScope.launch {
            repository.clearCompleted(deleteFiles)
        }
    }

    fun clearFailed() {
        viewModelScope.launch {
            repository.clearFailed()
        }
    }

    fun retryDownload(item: DownloadItem) {
        viewModelScope.launch {
            try {
                val detection = app.platformDetector.detect(item.originalUrl)
                if (detection.isValid) {
                    val extractResult = app.extractorRegistry.extractMedia(detection.platform, detection.normalizedUrl)
                    if (extractResult.isSuccess) {
                        val mediaInfo = extractResult.getOrThrow()
                        // Find matching format or first available
                        val format = mediaInfo.formats.firstOrNull { it.qualityLabel == item.quality }
                            ?: mediaInfo.formats.firstOrNull()
                        if (format != null) {
                            // Delete old failed record
                            repository.deleteDownload(item, deleteFile = false)
                            downloadManager.enqueueDownload(mediaInfo, format)
                        }
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("DownloadsViewModel", "Retry failed: ${e.message}", e)
            }
        }
    }

    fun clearAll(deleteFiles: Boolean = false) {
        viewModelScope.launch {
            repository.clearHistory(deleteFiles)
        }
    }
}
