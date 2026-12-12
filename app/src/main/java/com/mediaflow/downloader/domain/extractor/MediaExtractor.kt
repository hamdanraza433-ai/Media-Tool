package com.mediaflow.downloader.domain.extractor

import com.mediaflow.downloader.data.model.MediaInfo
import com.mediaflow.downloader.data.model.Platform

interface MediaExtractor {
    val supportedPlatform: Platform

    fun canHandle(url: String): Boolean

    suspend fun extract(url: String): Result<MediaInfo>
}

class ExtractorRegistry(private val extractors: List<MediaExtractor>) {

    fun findExtractor(platform: Platform, url: String): MediaExtractor? {
        return extractors.firstOrNull { it.supportedPlatform == platform && it.canHandle(url) }
            ?: extractors.firstOrNull { it.canHandle(url) }
    }

    suspend fun extractMedia(platform: Platform, url: String): Result<MediaInfo> {
        val extractor = findExtractor(platform, url)
            ?: return Result.failure(
                IllegalArgumentException("No compatible extractor found for platform: ${platform.displayName}")
            )

        return extractor.extract(url)
    }
}
