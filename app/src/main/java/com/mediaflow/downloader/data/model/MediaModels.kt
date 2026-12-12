package com.mediaflow.downloader.data.model

import com.mediaflow.downloader.data.database.DownloadRecord

enum class MediaType {
    VIDEO,
    AUDIO,
    IMAGE
}

data class MediaFormat(
    val id: String,
    val qualityLabel: String,
    val mediaType: MediaType,
    val container: String,
    val downloadUrl: String,
    val estimatedSizeBytes: Long = 0L,
    val resolution: String? = null,
    val isAudioOnly: Boolean = false,
    val videoCodec: String? = null,
    val audioCodec: String? = null,
    val audioUrl: String? = null,
    val itemIndex: Int? = null,
    val itemTitle: String? = null,
    val itemThumbnailUrl: String? = null
)

data class MediaItemBreakdown(
    val index: Int,
    val title: String,
    val mediaType: MediaType,
    val thumbnailUrl: String? = null,
    val resolution: String? = null,
    val durationSeconds: Long = 0L,
    val formats: List<MediaFormat> = emptyList()
) {
    val bestFormat: MediaFormat
        get() = formats.firstOrNull { it.mediaType == mediaType } ?: formats.firstOrNull() ?: formats.first()
}

data class MediaBreakdownSummary(
    val totalItems: Int,
    val videoCount: Int,
    val imageCount: Int,
    val audioCount: Int,
    val items: List<MediaItemBreakdown>
) {
    val summaryText: String
        get() {
            val parts = mutableListOf<String>()
            if (videoCount > 0) parts.add("$videoCount ${if (videoCount == 1) "Video" else "Videos"}")
            if (imageCount > 0) parts.add("$imageCount ${if (imageCount == 1) "Picture" else "Pictures"}")
            if (audioCount > 0) parts.add("$audioCount ${if (audioCount == 1) "Audio Track" else "Audio Tracks"}")
            return if (parts.isNotEmpty()) parts.joinToString(" • ") else "$totalItems Items"
        }
}

data class MediaInfo(
    val id: String,
    val originalUrl: String,
    val platform: Platform,
    val title: String,
    val author: String = "",
    val thumbnailUrl: String? = null,
    val durationSeconds: Long = 0L,
    val formats: List<MediaFormat> = emptyList()
) {
    fun getBreakdownSummary(): MediaBreakdownSummary {
        val distinctItems = mutableListOf<MediaItemBreakdown>()

        // Check if formats contain multi-item carousel or numbered item IDs
        val hasMultiItems = formats.any { fmt ->
            fmt.itemIndex != null ||
            fmt.id.contains("carousel_item_") ||
            fmt.id.contains("tiktok_img_") ||
            fmt.id.contains("x_photo_") ||
            fmt.id.contains("reddit_gallery_")
        }

        if (hasMultiItems) {
            // Group carousel/gallery items
            val itemGroups = LinkedHashMap<String, MutableList<MediaFormat>>()

            formats.forEach { fmt ->
                val groupKey = when {
                    fmt.itemIndex != null -> "item_${fmt.itemIndex}"
                    fmt.id.contains("carousel_item_") -> {
                        val num = Regex("""carousel_item_(\d+)""").find(fmt.id)?.groupValues?.get(1) ?: "0"
                        "carousel_$num"
                    }
                    fmt.id.contains("tiktok_img_") -> {
                        val num = Regex("""tiktok_img_(\d+)""").find(fmt.id)?.groupValues?.get(1) ?: "0"
                        "tiktok_img_$num"
                    }
                    fmt.id.contains("x_photo_") -> {
                        val num = Regex("""x_photo_(\d+)""").find(fmt.id)?.groupValues?.get(1) ?: "0"
                        "x_photo_$num"
                    }
                    fmt.id.contains("x_video_") -> {
                        val vidNum = Regex("""x_video_(\d+)""").find(fmt.id)?.groupValues?.get(1) ?: "0"
                        "x_video_$vidNum"
                    }
                    fmt.id.contains("reddit_gallery_") -> {
                        val num = Regex("""reddit_gallery_(\d+)""").find(fmt.id)?.groupValues?.get(1) ?: "0"
                        "reddit_gallery_$num"
                    }
                    fmt.isAudioOnly -> "audio_track"
                    fmt.mediaType == MediaType.VIDEO -> "main_video"
                    else -> "other_${fmt.id}"
                }
                itemGroups.getOrPut(groupKey) { mutableListOf() }.add(fmt)
            }

            var currentIndex = 1
            itemGroups.forEach { (_, groupFormats) ->
                val primary = groupFormats.firstOrNull { it.mediaType == MediaType.VIDEO }
                    ?: groupFormats.firstOrNull { it.container.equals("jpg", true) || it.container.equals("mp4", true) }
                    ?: groupFormats.first()

                val itemType = primary.mediaType
                val typeName = when (itemType) {
                    MediaType.VIDEO -> "Video"
                    MediaType.IMAGE -> "Picture"
                    MediaType.AUDIO -> "Audio Track"
                }

                distinctItems.add(
                    MediaItemBreakdown(
                        index = currentIndex++,
                        title = primary.itemTitle ?: "Item ${currentIndex - 1} • $typeName",
                        mediaType = itemType,
                        thumbnailUrl = primary.itemThumbnailUrl ?: thumbnailUrl,
                        resolution = primary.resolution,
                        durationSeconds = durationSeconds,
                        formats = groupFormats
                    )
                )
            }
        } else {
            // Standard single video or media item breakdown
            val videoFmts = formats.filter { it.mediaType == MediaType.VIDEO }
            val imageFmts = formats.filter { it.mediaType == MediaType.IMAGE }
            val audioFmts = formats.filter { it.mediaType == MediaType.AUDIO }

            var currentIndex = 1
            if (videoFmts.isNotEmpty()) {
                val best = videoFmts.firstOrNull()
                distinctItems.add(
                    MediaItemBreakdown(
                        index = currentIndex++,
                        title = "Main Video",
                        mediaType = MediaType.VIDEO,
                        thumbnailUrl = thumbnailUrl,
                        resolution = best?.resolution,
                        durationSeconds = durationSeconds,
                        formats = videoFmts
                    )
                )
            }

            if (imageFmts.isNotEmpty()) {
                val best = imageFmts.firstOrNull()
                distinctItems.add(
                    MediaItemBreakdown(
                        index = currentIndex++,
                        title = "Picture",
                        mediaType = MediaType.IMAGE,
                        thumbnailUrl = best?.itemThumbnailUrl ?: thumbnailUrl,
                        resolution = best?.resolution,
                        formats = imageFmts
                    )
                )
            }

            if (audioFmts.isNotEmpty()) {
                val best = audioFmts.firstOrNull()
                distinctItems.add(
                    MediaItemBreakdown(
                        index = currentIndex++,
                        title = "Audio Track",
                        mediaType = MediaType.AUDIO,
                        thumbnailUrl = thumbnailUrl,
                        durationSeconds = durationSeconds,
                        formats = audioFmts
                    )
                )
            }
        }

        val videoCount = distinctItems.count { it.mediaType == MediaType.VIDEO }
        val imageCount = distinctItems.count { it.mediaType == MediaType.IMAGE }
        val audioCount = distinctItems.count { it.mediaType == MediaType.AUDIO }

        return MediaBreakdownSummary(
            totalItems = distinctItems.size,
            videoCount = videoCount,
            imageCount = imageCount,
            audioCount = audioCount,
            items = distinctItems
        )
    }
}

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class DownloadItem(
    val id: Long = 0,
    val originalUrl: String,
    val title: String,
    val thumbnailUrl: String?,
    val platform: Platform,
    val fileName: String,
    val fileType: MediaType,
    val quality: String,
    val localUri: String?,
    val status: DownloadStatus,
    val totalBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val errorMessage: String? = null,
    val timestamp: Long = System.currentTimeMillis()
) {
    val progressFraction: Float
        get() = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val progressPercent: Int
        get() = (progressFraction * 100).toInt()

    fun toRecord(): DownloadRecord {
        val record = DownloadRecord()
        record.id = this.id
        record.originalUrl = this.originalUrl
        record.title = this.title
        record.thumbnailUrl = this.thumbnailUrl
        record.platform = this.platform.name
        record.fileName = this.fileName
        record.fileType = this.fileType.name
        record.quality = this.quality
        record.localUri = this.localUri
        record.status = this.status.name
        record.totalBytes = this.totalBytes
        record.downloadedBytes = this.downloadedBytes
        record.errorMessage = this.errorMessage
        record.timestamp = this.timestamp
        return record
    }

    companion object {
        fun fromRecord(record: DownloadRecord): DownloadItem {
            return DownloadItem(
                id = record.id,
                originalUrl = record.originalUrl ?: "",
                title = record.title ?: "Untitled Media",
                thumbnailUrl = record.thumbnailUrl,
                platform = runCatching { Platform.valueOf(record.platform ?: "") }.getOrDefault(Platform.GENERIC),
                fileName = record.fileName ?: "media",
                fileType = runCatching { MediaType.valueOf(record.fileType ?: "") }.getOrDefault(MediaType.VIDEO),
                quality = record.quality ?: "",
                localUri = record.localUri,
                status = runCatching { DownloadStatus.valueOf(record.status ?: "") }.getOrDefault(DownloadStatus.COMPLETED),
                totalBytes = record.totalBytes,
                downloadedBytes = record.downloadedBytes,
                errorMessage = record.errorMessage,
                timestamp = record.timestamp
            )
        }
    }
}
