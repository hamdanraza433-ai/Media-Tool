package com.mediaflow.downloader.platform.pinterest

import com.mediaflow.downloader.data.model.MediaFormat
import com.mediaflow.downloader.data.model.MediaInfo
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.data.model.Platform
import com.mediaflow.downloader.domain.extractor.MediaExtractor
import com.mediaflow.downloader.util.NetworkClient
import org.json.JSONObject

class PinterestExtractor : MediaExtractor {

    override val supportedPlatform: Platform = Platform.PINTEREST

    override fun canHandle(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("pinterest.com") || lower.contains("pin.it")
    }

    override suspend fun extract(url: String): Result<MediaInfo> {
        val resolvedUrl = if (url.contains("pin.it")) {
            NetworkClient.resolveFinalUrl(url)
        } else {
            url
        }

        val htmlResult = NetworkClient.get(resolvedUrl)
        if (htmlResult.isFailure) {
            return Result.failure(htmlResult.exceptionOrNull() ?: Exception("Failed to load Pinterest page."))
        }

        val html = htmlResult.getOrNull() ?: ""
        val pinId = resolvedUrl.substringAfter("/pin/").substringBefore("/").trim()

        val ogVideo = extractMetaTag(html, "og:video")
        val ogImage = extractMetaTag(html, "og:image")
        val title = extractMetaTag(html, "og:title") ?: "Pinterest Media"

        val formats = mutableListOf<MediaFormat>()

        // Check for Video
        if (!ogVideo.isNullOrBlank()) {
            formats.add(
                MediaFormat(
                    id = "pin_video",
                    qualityLabel = "High Quality Video (MP4)",
                    mediaType = MediaType.VIDEO,
                    container = "mp4",
                    downloadUrl = ogVideo.replace("&amp;", "&")
                )
            )
        }

        // Check for ld+json VideoObject or ImageObject
        val ldJsonRegex = Regex("""<script type="application/ld\+json">(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
        ldJsonRegex.findAll(html).forEach { match ->
            runCatching {
                val json = JSONObject(match.groupValues[1])
                val contentUrl = json.optString("contentUrl")
                if (contentUrl.isNotBlank() && formats.none { it.downloadUrl == contentUrl }) {
                    formats.add(
                        MediaFormat(
                            id = "pin_ld_video",
                            qualityLabel = "720p HD Video (MP4)",
                            mediaType = MediaType.VIDEO,
                            container = "mp4",
                            downloadUrl = contentUrl
                        )
                    )
                }
            }
        }

        // Check for Image
        if (!ogImage.isNullOrBlank()) {
            // Convert to highest resolution original image
            val origUrl = ogImage.replace(Regex("""/\d+x/"""), "/originals/").replace("&amp;", "&")
            formats.add(
                MediaFormat(
                    id = "pin_img_orig",
                    qualityLabel = "Original High-Res Photo (JPG/PNG)",
                    mediaType = MediaType.IMAGE,
                    container = "jpg",
                    downloadUrl = origUrl
                )
            )
        }

        if (formats.isEmpty()) {
            return Result.failure(Exception("No video or image found on this Pinterest pin."))
        }

        return Result.success(
            MediaInfo(
                id = pinId.ifBlank { System.currentTimeMillis().toString() },
                originalUrl = url,
                platform = Platform.PINTEREST,
                title = title.take(120),
                author = "Pinterest Creator",
                thumbnailUrl = ogImage?.replace("&amp;", "&"),
                formats = formats
            )
        )
    }

    private fun extractMetaTag(html: String, property: String): String? {
        val regex = Regex("""<meta\s+property=["']$property["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val match = regex.find(html) ?: run {
            val altRegex = Regex("""<meta\s+content=["']([^"']+)["']\s+property=["']$property["']""", RegexOption.IGNORE_CASE)
            altRegex.find(html)
        }
        return match?.groupValues?.get(1)
    }
}
