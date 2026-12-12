package com.mediaflow.downloader.data.repository

import android.content.Context
import android.net.Uri
import com.mediaflow.downloader.data.database.AppDatabase
import com.mediaflow.downloader.data.database.DownloadDao
import com.mediaflow.downloader.data.model.DownloadItem
import com.mediaflow.downloader.util.MediaStoreUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class DownloadRepository(
    private val context: Context,
    private val downloadDao: DownloadDao
) {

    private val _downloadsFlow = MutableStateFlow<List<DownloadItem>>(emptyList())
    val downloadsFlow: Flow<List<DownloadItem>> = _downloadsFlow.asStateFlow()

    suspend fun refreshDownloads() = withContext(Dispatchers.IO) {
        val records = downloadDao.all
        _downloadsFlow.value = records.map { DownloadItem.fromRecord(it) }
    }

    suspend fun getAllDownloads(): List<DownloadItem> = withContext(Dispatchers.IO) {
        downloadDao.all.map { DownloadItem.fromRecord(it) }
    }

    suspend fun getRecentDownloads(limit: Int = 5): List<DownloadItem> = withContext(Dispatchers.IO) {
        downloadDao.getRecent(limit).map { DownloadItem.fromRecord(it) }
    }

    suspend fun insertDownload(item: DownloadItem): Long = withContext(Dispatchers.IO) {
        val record = item.toRecord()
        val id = downloadDao.insert(record)
        refreshDownloads()
        id
    }

    suspend fun updateDownload(item: DownloadItem) = withContext(Dispatchers.IO) {
        downloadDao.update(item.toRecord())
        refreshDownloads()
    }

    suspend fun deleteDownload(item: DownloadItem, deleteFile: Boolean = true) = withContext(Dispatchers.IO) {
        if (deleteFile && !item.localUri.isNullOrBlank()) {
            runCatching {
                MediaStoreUtils.deleteMedia(context, Uri.parse(item.localUri))
            }
        }
        downloadDao.deleteById(item.id)
        refreshDownloads()
    }

    suspend fun findExistingDownload(url: String): DownloadItem? = withContext(Dispatchers.IO) {
        val record = downloadDao.getByUrl(url)
        record?.let { DownloadItem.fromRecord(it) }
    }

    suspend fun clearCompleted(deleteFiles: Boolean = false) = withContext(Dispatchers.IO) {
        if (deleteFiles) {
            val completed = downloadDao.getByStatus("COMPLETED")
            completed.forEach { record ->
                if (!record.localUri.isNullOrBlank()) {
                    runCatching {
                        MediaStoreUtils.deleteMedia(context, Uri.parse(record.localUri))
                    }
                }
            }
        }
        downloadDao.deleteByStatus("COMPLETED")
        refreshDownloads()
    }

    suspend fun clearFailed() = withContext(Dispatchers.IO) {
        downloadDao.deleteByStatus("FAILED")
        downloadDao.deleteByStatus("CANCELLED")
        refreshDownloads()
    }

    suspend fun clearHistory(deleteFiles: Boolean = false) = withContext(Dispatchers.IO) {
        if (deleteFiles) {
            val all = downloadDao.all
            all.forEach { record ->
                if (!record.localUri.isNullOrBlank()) {
                    runCatching {
                        MediaStoreUtils.deleteMedia(context, Uri.parse(record.localUri))
                    }
                }
            }
        }
        downloadDao.deleteAll()
        refreshDownloads()
    }
}
