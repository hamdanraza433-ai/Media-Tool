package com.mediaflow.downloader.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mediaflow.downloader.MediaFlowApplication
import com.mediaflow.downloader.data.model.DownloadItem
import com.mediaflow.downloader.data.model.MediaType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HistoryFilter(val label: String) {
    ALL("All"),
    VIDEO("Videos"),
    AUDIO("Audio"),
    IMAGE("Images")
}

class HistoryViewModel : ViewModel() {

    private val repository = MediaFlowApplication.instance.downloadRepository
    private val app = MediaFlowApplication.instance

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(HistoryFilter.ALL)
    val selectedFilter: StateFlow<HistoryFilter> = _selectedFilter.asStateFlow()

    val filteredHistory: StateFlow<List<DownloadItem>> = combine(
        repository.downloadsFlow,
        _searchQuery,
        _selectedFilter
    ) { allItems, query, filter ->
        allItems.filter { item ->
            val matchesQuery = query.isBlank() ||
                    item.title.contains(query, ignoreCase = true) ||
                    item.fileName.contains(query, ignoreCase = true) ||
                    item.platform.displayName.contains(query, ignoreCase = true)

            val matchesFilter = when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.VIDEO -> item.fileType == MediaType.VIDEO
                HistoryFilter.AUDIO -> item.fileType == MediaType.AUDIO
                HistoryFilter.IMAGE -> item.fileType == MediaType.IMAGE
            }

            matchesQuery && matchesFilter
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repository.refreshDownloads()
        }
    }

    fun onSearchQueryChanged(newQuery: String) {
        _searchQuery.value = newQuery
    }

    fun onFilterSelected(filter: HistoryFilter) {
        _selectedFilter.value = filter
    }

    fun deleteItem(item: DownloadItem, deleteFile: Boolean = true) {
        viewModelScope.launch {
            repository.deleteDownload(item, deleteFile)
        }
    }

    fun clearAll(deleteFiles: Boolean = false) {
        viewModelScope.launch {
            repository.clearHistory(deleteFiles)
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
                        val format = mediaInfo.formats.firstOrNull { it.qualityLabel == item.quality }
                            ?: mediaInfo.formats.firstOrNull()
                        if (format != null) {
                            app.downloadManager.enqueueDownload(mediaInfo, format)
                        }
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("HistoryViewModel", "Retry failed: ${e.message}", e)
            }
        }
    }
}
