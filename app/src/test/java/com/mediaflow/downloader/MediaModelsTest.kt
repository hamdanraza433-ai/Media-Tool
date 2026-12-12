package com.mediaflow.downloader

import com.mediaflow.downloader.data.database.DownloadRecord
import com.mediaflow.downloader.data.model.DownloadItem
import com.mediaflow.downloader.data.model.DownloadStatus
import com.mediaflow.downloader.data.model.MediaFormat
import com.mediaflow.downloader.data.model.MediaInfo
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.data.model.Platform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class MediaModelsTest {

    @Test
    fun testMediaInfoAndFormatsCreation() {
        val format1080 = MediaFormat(
            id = "f_1080",
            qualityLabel = "1080p Full HD",
            mediaType = MediaType.VIDEO,
            container = "mp4",
            downloadUrl = "https://example.com/video1080.mp4",
            estimatedSizeBytes = 104857600L,
            resolution = "1920x1080"
        )

        val formatAudio = MediaFormat(
            id = "f_audio",
            qualityLabel = "Audio Only (M4A)",
            mediaType = MediaType.AUDIO,
            container = "m4a",
            downloadUrl = "https://example.com/audio.m4a",
            estimatedSizeBytes = 5242880L,
            isAudioOnly = true
        )

        val mediaInfo = MediaInfo(
            id = "vid_123",
            originalUrl = "https://example.com/video",
            platform = Platform.YOUTUBE,
            title = "Test Video",
            author = "Test Channel",
            thumbnailUrl = "https://example.com/thumb.jpg",
            durationSeconds = 185L,
            formats = listOf(format1080, formatAudio)
        )

        assertEquals("Test Video", mediaInfo.title)
        assertEquals(Platform.YOUTUBE, mediaInfo.platform)
        assertEquals(2, mediaInfo.formats.size)
        assertEquals(185L, mediaInfo.durationSeconds)
    }

    @Test
    fun testDownloadItemRecordConversion() {
        val originalItem = DownloadItem(
            id = 42L,
            originalUrl = "https://www.youtube.com/watch?v=123",
            title = "Sample Video",
            thumbnailUrl = "https://example.com/thumb.jpg",
            platform = Platform.YOUTUBE,
            fileName = "Sample_Video.mp4",
            fileType = MediaType.VIDEO,
            quality = "720p HD",
            localUri = "content://media/external/video/media/100",
            status = DownloadStatus.COMPLETED,
            totalBytes = 20000000L,
            downloadedBytes = 20000000L
        )

        val record: DownloadRecord = originalItem.toRecord()
        assertEquals(42L, record.id)
        assertEquals("Sample Video", record.title)
        assertEquals("YOUTUBE", record.platform)
        assertEquals("COMPLETED", record.status)

        val restoredItem = DownloadItem.fromRecord(record)
        assertEquals(originalItem.id, restoredItem.id)
        assertEquals(originalItem.title, restoredItem.title)
        assertEquals(originalItem.platform, restoredItem.platform)
        assertEquals(originalItem.status, restoredItem.status)
        assertEquals(100, restoredItem.progressPercent)
        assertEquals(1.0f, restoredItem.progressFraction, 0.001f)
    }

    @Test
    fun testProgressCalculations() {
        val halfDownloaded = DownloadItem(
            id = 1L,
            originalUrl = "https://example.com",
            title = "Progress Test",
            thumbnailUrl = null,
            platform = Platform.GENERIC,
            fileName = "test.mp4",
            fileType = MediaType.VIDEO,
            quality = "1080p",
            localUri = null,
            status = DownloadStatus.DOWNLOADING,
            totalBytes = 1000L,
            downloadedBytes = 500L
        )

        assertEquals(0.5f, halfDownloaded.progressFraction, 0.001f)
        assertEquals(50, halfDownloaded.progressPercent)
    }
}
