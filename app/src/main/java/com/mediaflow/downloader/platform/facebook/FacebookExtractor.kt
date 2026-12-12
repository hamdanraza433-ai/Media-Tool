package com.mediaflow.downloader.platform.facebook

import com.mediaflow.downloader.data.model.MediaFormat
import com.mediaflow.downloader.data.model.MediaInfo
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.data.model.Platform
import com.mediaflow.downloader.domain.extractor.MediaExtractor
import com.mediaflow.downloader.util.NetworkClient

class FacebookExtractor : MediaExtractor {

    override val supportedPlatform: Platform = Platform.FACEBOOK

    override fun canHandle(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("facebook.com") || lower.contains("fb.watch") || lower.contains("fb.com")
    }

    override suspend fun extract(url: String): Result<MediaInfo> {
        val resolvedUrl = if (url.contains("fb.watch") || url.contains("fb.com")) {
            NetworkClient.resolveFinalUrl(url)
        } else {
            url
        }

        // Always use desktop User-Agent: mobile causes Facebook to redirect to login
        val htmlResult = NetworkClient.get(
            url = resolvedUrl,
            headers = mapOf(
                "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8",
                "Accept-Language" to "en-US,en;q=0.9",
                "Sec-Fetch-Mode" to "navigate"
            ),
            userAgent = NetworkClient.USER_AGENT_DESKTOP
        )

        if (htmlResult.isFailure) {
            return Result.failure(htmlResult.exceptionOrNull() ?: Exception("Failed to load Facebook page."))
        }

        val html = htmlResult.getOrNull() ?: ""
        val title = extractMetaTag(html, "og:title")?.replace("&quot;", "\"") ?: "Facebook Video"
        val thumb = extractMetaTag(html, "og:image")?.replace("&amp;", "&")
        val ogVideo = extractMetaTag(html, "og:video") ?: extractMetaTag(html, "og:video:secure_url")

        val formats = mutableListOf<MediaFormat>()

        // HD URL — Facebook uses several key names depending on page version
        val hdPatterns = listOf(
            Regex(""""browser_native_hd_url"\s*:\s*"([^"]+)""""),
            Regex(""""playable_url_quality_hd"\s*:\s*"([^"]+)""""),
            Regex(""""hd_src"\s*:\s*"([^"]+)""""),
            Regex(""""video_hd_url"\s*:\s*"([^"]+)"""")
        )
        for (pattern in hdPatterns) {
            val match = pattern.find(html)
            if (match != null) {
                val hdUrl = unescapeJsonUrl(match.groupValues[1])
                if (hdUrl.isNotBlank() && hdUrl.startsWith("http")) {
                    formats.add(
                        MediaFormat(
                            id = "fb_hd",
                            qualityLabel = "720p HD Video",
                            mediaType = MediaType.VIDEO,
                            container = "mp4",
                            downloadUrl = hdUrl,
                            resolution = "720p"
                        )
                    )
                    break
                }
            }
        }

        // SD URL — several key names
        val sdPatterns = listOf(
            Regex(""""browser_native_sd_url"\s*:\s*"([^"]+)""""),
            Regex(""""playable_url"\s*:\s*"([^"]+)""""),
            Regex(""""sd_src"\s*:\s*"([^"]+)""""),
            Regex(""""video_sd_url"\s*:\s*"([^"]+)"""")
        )
        for (pattern in sdPatterns) {
            val match = pattern.find(html)
            if (match != null) {
                val sdUrl = unescapeJsonUrl(match.groupValues[1])
                if (sdUrl.isNotBlank() && sdUrl.startsWith("http") && formats.none { it.downloadUrl == sdUrl }) {
                    formats.add(
                        MediaFormat(
                            id = "fb_sd",
                            qualityLabel = "480p SD Video",
                            mediaType = MediaType.VIDEO,
                            container = "mp4",
                            downloadUrl = sdUrl,
                            resolution = "480p"
                        )
                    )
                    break
                }
            }
        }

        // Fallback to og:video
        if (formats.isEmpty() && !ogVideo.isNullOrBlank()) {
            formats.add(
                MediaFormat(
                    id = "fb_og_video",
                    qualityLabel = "Standard Video (MP4)",
                    mediaType = MediaType.VIDEO,
                    container = "mp4",
                    downloadUrl = ogVideo.replace("&amp;", "&")
                )
            )
        }

        // Photo / Image support if no video was found
        if (formats.isEmpty() && !thumb.isNullOrBlank()) {
            formats.add(
                MediaFormat(
                    id = "fb_image",
                    qualityLabel = "High-Res Photo (JPG)",
                    mediaType = MediaType.IMAGE,
                    container = "jpg",
                    downloadUrl = thumb
                )
            )
        }

        // Add Audio Only options if video exists
        val firstVid = formats.firstOrNull { it.mediaType == MediaType.VIDEO }
        if (firstVid != null) {
            formats.add(
                MediaFormat(
                    id = "fb_audio_m4a_${System.currentTimeMillis()}",
                    qualityLabel = "High-Quality Audio (M4A)",
                    mediaType = MediaType.AUDIO,
                    container = "m4a",
                    downloadUrl = firstVid.downloadUrl,
                    isAudioOnly = true
                )
            )
            formats.add(
                MediaFormat(
                    id = "fb_audio_wav_${System.currentTimeMillis()}",
                    qualityLabel = "Uncompressed Audio (WAV)",
                    mediaType = MediaType.AUDIO,
                    container = "wav",
                    downloadUrl = firstVid.downloadUrl,
                    isAudioOnly = true
                )
            )
        }

        if (formats.isEmpty()) {
            return Result.failure(
                Exception("Facebook media could not be extracted: This content may be private, restricted, or requires user login.")
            )
        }

        val videoId = resolvedUrl.substringAfter("v=").substringBefore("&").ifBlank {
            resolvedUrl.substringAfter("/reel/").substringBefore("/").ifBlank {
                resolvedUrl.substringAfter("/videos/").substringBefore("/").ifBlank {
                    System.currentTimeMillis().toString()
                }
            }
        }

        return Result.success(
            MediaInfo(
                id = videoId,
                originalUrl = url,
                platform = Platform.FACEBOOK,
                title = title.take(120),
                author = "Facebook Creator",
                thumbnailUrl = thumb,
                formats = formats
            )
        )
    }

    private fun unescapeJsonUrl(url: String): String {
        return url.replace("""\/""", "/")
            .replace("""\u0025""", "%")
            .replace("""\u0026""", "&")
            .replace("""\u003D""", "=")
            .replace("""\u003d""", "=")
            .replace("&amp;", "&")
            .trim()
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
