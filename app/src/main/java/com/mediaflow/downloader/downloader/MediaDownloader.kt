package com.mediaflow.downloader.downloader

import android.net.Uri
import com.mediaflow.downloader.data.model.MediaFormat
import com.mediaflow.downloader.data.model.MediaInfo
import kotlinx.coroutines.flow.Flow

data class DownloadProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long,
    val isComplete: Boolean = false,
    val error: Throwable? = null
) {
    val fraction: Float
        get() = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val percent: Int
        get() = (fraction * 100).toInt()

    val remainingSeconds: Long
        get() = if (speedBytesPerSec > 0 && totalBytes > downloadedBytes) {
            (totalBytes - downloadedBytes) / speedBytesPerSec
        } else 0L

    val etaString: String
        get() = if (remainingSeconds > 0) {
            val mins = remainingSeconds / 60
            val secs = remainingSeconds % 60
            String.format("%02d:%02d left", mins, secs)
        } else ""
}

interface MediaDownloader {
    suspend fun download(
        downloadId: Long,
        mediaInfo: MediaInfo,
        format: MediaFormat,
        destinationUri: Uri,
        onProgress: (DownloadProgress) -> Unit
    ): Result<Unit>

    fun cleanTempFiles(downloadId: Long) {}
}
