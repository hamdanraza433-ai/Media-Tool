package com.mediaflow.downloader.platform.instagram

data class InstagramVideoStream(
    val url: String,
    val width: Int = 0,
    val height: Int = 0,
    val qualityLabel: String,
    val bitrate: Long = 0L,
    val frameRate: Int = 30,
    val videoCodec: String = "H.264",
    val audioCodec: String = "AAC",
    val container: String = "mp4",
    val isDirectStream: Boolean = true
)

data class InstagramImageStream(
    val url: String,
    val width: Int = 0,
    val height: Int = 0,
    val qualityLabel: String,
    val container: String = "jpg"
)

data class InstagramCarouselItem(
    val index: Int,
    val isVideo: Boolean,
    val url: String,
    val thumbnailUrl: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val qualityLabel: String,
    val durationSeconds: Long = 0L,
    val container: String = if (isVideo) "mp4" else "jpg"
)

data class InstagramAudioStream(
    val url: String,
    val codec: String = "AAC",
    val bitrateKbps: Int = 128,
    val sampleRateHz: Int = 44100,
    val channels: Int = 2,
    val durationSeconds: Long = 0L
)

data class InstagramMediaInfo(
    val originalUrl: String,
    val normalizedUrl: String,
    val shortcode: String?,
    val contentType: InstagramContentType,
    val title: String,
    val author: String,
    val thumbnailUrl: String?,
    val durationSeconds: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val aspectRatio: String? = null,
    val videoStreams: List<InstagramVideoStream> = emptyList(),
    val imageStreams: List<InstagramImageStream> = emptyList(),
    val carouselItems: List<InstagramCarouselItem> = emptyList(),
    val audioStream: InstagramAudioStream? = null
) {
    val isCarousel: Boolean get() = carouselItems.size > 1
    val hasVideo: Boolean get() = videoStreams.isNotEmpty() || carouselItems.any { it.isVideo }
    val hasImages: Boolean get() = imageStreams.isNotEmpty() || carouselItems.any { !it.isVideo }
}
