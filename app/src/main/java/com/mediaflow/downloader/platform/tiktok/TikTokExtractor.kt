package com.mediaflow.downloader.platform.tiktok

import com.mediaflow.downloader.data.model.MediaFormat
import com.mediaflow.downloader.data.model.MediaInfo
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.data.model.Platform
import com.mediaflow.downloader.domain.extractor.MediaExtractor
import com.mediaflow.downloader.util.NetworkClient
import org.json.JSONObject
import java.net.URLEncoder

class TikTokExtractor : MediaExtractor {

    override val supportedPlatform: Platform = Platform.TIKTOK

    override fun canHandle(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("tiktok.com")
    }

    override suspend fun extract(url: String): Result<MediaInfo> {
        // Step 1: Resolve short links to full URL
        val resolvedUrl = resolveUrl(url)

        // Strategy 1: TikWM API (most reliable, watermark-free)
        runCatching { extractViaTikWm(resolvedUrl, url) }
            .onSuccess { info -> if (info.formats.isNotEmpty()) return Result.success(info) }

        // Strategy 2: SnapTik-style API
        runCatching { extractViaSnapTik(resolvedUrl, url) }
            .onSuccess { info -> if (info.formats.isNotEmpty()) return Result.success(info) }

        // Strategy 3: oEmbed metadata only
        runCatching { extractViaOembed(resolvedUrl, url) }
            .onSuccess { info -> if (info.formats.isNotEmpty()) return Result.success(info) }

        return Result.failure(
            Exception("Could not extract TikTok video. Please ensure the video is from a public account and try again. TikTok frequently changes their API.")
        )
    }

    private suspend fun resolveUrl(url: String): String {
        val lower = url.lowercase()
        if (lower.contains("vm.tiktok.com") || lower.contains("vt.tiktok.com") || !url.contains("/video/")) {
            return runCatching { NetworkClient.resolveFinalUrl(url) }.getOrDefault(url)
        }
        return url
    }

    private suspend fun extractViaTikWm(resolvedUrl: String, originalUrl: String): MediaInfo {
        android.util.Log.i("MediaFlow-Audit", "[STAGE 2: TikTok Extraction] Attempting TikWM for url: $resolvedUrl")
        val headers = mapOf(
            "Origin" to "https://www.tikwm.com",
            "Referer" to "https://www.tikwm.com/"
        )

        // Try GET first (most stable for TikWM)
        val encodedUrl = URLEncoder.encode(resolvedUrl, "UTF-8")
        var response = NetworkClient.get(
            url = "https://www.tikwm.com/api/?url=$encodedUrl&hd=1",
            headers = headers,
            userAgent = NetworkClient.USER_AGENT_DESKTOP
        )

        var root: JSONObject? = null
        if (response.isSuccess) {
            val json = JSONObject(response.getOrThrow())
            if (json.optInt("code", -1) == 0) {
                root = json
            }
        }

        // Fallback to POST if GET didn't succeed
        if (root == null) {
            val formParams = mapOf(
                "url" to resolvedUrl,
                "count" to "12",
                "cursor" to "0",
                "web" to "1",
                "hd" to "1"
            )
            val postResponse = NetworkClient.postForm(
                url = "https://www.tikwm.com/api/",
                formParams = formParams,
                headers = headers,
                userAgent = NetworkClient.USER_AGENT_DESKTOP
            )
            val jsonStr = postResponse.getOrThrow()
            root = JSONObject(jsonStr)
        }

        val code = root.optInt("code", -1)
        val msg = root.optString("msg", "")
        if (code != 0) {
            android.util.Log.w("MediaFlow-Audit", "[STAGE 2: TikTok TikWM error] code=$code, msg=$msg")
            throw Exception("TikWM API returned error: $msg (code $code)")
        }

        val data = root.getJSONObject("data")
        val title = data.optString("title", "TikTok Video").take(120)
        val author = data.optJSONObject("author")?.optString("nickname", "TikTok Creator") ?: "TikTok Creator"
        val cover = data.optString("cover").ifBlank { data.optString("origin_cover") }
        val duration = data.optLong("duration", 0L)
        val videoId = data.optString("id", System.currentTimeMillis().toString())

        val formats = mutableListOf<MediaFormat>()

        val hdVideo = data.optString("hdplay").ifBlank { null }
        if (hdVideo != null) {
            formats.add(
                MediaFormat(
                    id = "tiktok_hd",
                    qualityLabel = "1080p HD Video (MP4)",
                    mediaType = MediaType.VIDEO,
                    container = "mp4",
                    downloadUrl = if (hdVideo.startsWith("http")) hdVideo else "https://www.tikwm.com$hdVideo"
                )
            )
        }

        val normalVideo = data.optString("play").ifBlank { null }
        if (normalVideo != null && normalVideo != hdVideo) {
            formats.add(
                MediaFormat(
                    id = "tiktok_sd",
                    qualityLabel = "720p Standard Video (MP4)",
                    mediaType = MediaType.VIDEO,
                    container = "mp4",
                    downloadUrl = if (normalVideo.startsWith("http")) normalVideo else "https://www.tikwm.com$normalVideo"
                )
            )
        }

        // Image Slides / Carousel support
        val images = data.optJSONArray("images")
        if (images != null && images.length() > 0) {
            for (i in 0 until images.length()) {
                val imgUrl = images.optString(i, "")
                if (imgUrl.isNotBlank()) {
                    val fullImgUrl = if (imgUrl.startsWith("http")) imgUrl else "https://www.tikwm.com$imgUrl"
                    formats.add(
                        MediaFormat(
                            id = "tiktok_img_$i",
                            qualityLabel = "Image ${i + 1} of ${images.length()} (JPG)",
                            mediaType = MediaType.IMAGE,
                            container = "jpg",
                            downloadUrl = fullImgUrl,
                            itemIndex = i + 1,
                            itemTitle = "Photo ${i + 1} of ${images.length()}",
                            itemThumbnailUrl = fullImgUrl
                        )
                    )
                }
            }
        }

        val music = data.optString("music").ifBlank { null }
        if (music != null) {
            formats.add(
                MediaFormat(
                    id = "tiktok_audio",
                    qualityLabel = "Audio Only (MP3)",
                    mediaType = MediaType.AUDIO,
                    container = "mp3",
                    downloadUrl = if (music.startsWith("http")) music else "https://www.tikwm.com$music",
                    isAudioOnly = true
                )
            )
        }

        if (formats.isEmpty()) throw Exception("TikWM returned no media URLs")

        return MediaInfo(
            id = videoId,
            originalUrl = originalUrl,
            platform = Platform.TIKTOK,
            title = title,
            author = author,
            thumbnailUrl = cover.ifBlank { null },
            durationSeconds = duration,
            formats = formats
        )
    }

    private suspend fun extractViaSnapTik(resolvedUrl: String, originalUrl: String): MediaInfo {
        // Use ssstik.io API as alternative
        val encodedUrl = URLEncoder.encode(resolvedUrl, "UTF-8")
        val apiUrl = "https://api.tikmate.app/api/lookup?url=$encodedUrl"
        val response = NetworkClient.get(
            url = apiUrl,
            headers = mapOf(
                "Origin" to "https://tikmate.app",
                "Referer" to "https://tikmate.app/"
            ),
            userAgent = NetworkClient.USER_AGENT_MOBILE
        )

        val jsonStr = response.getOrThrow()
        val root = JSONObject(jsonStr)
        val token = root.optString("token", "")
        val videoId = root.optString("id", "")
        val title = root.optString("desc", "TikTok Video").take(120)
        val author = root.optString("author_name", "TikTok Creator")
        val cover = root.optString("cover", "")

        if (token.isBlank() || videoId.isBlank()) throw Exception("SnapTik response invalid")

        val downloadUrl = "https://tikmate.app/download/$token/$videoId.mp4"
        val formats = listOf(
            MediaFormat(
                id = "tiktok_tikmate",
                qualityLabel = "HD Video (No Watermark)",
                mediaType = MediaType.VIDEO,
                container = "mp4",
                downloadUrl = downloadUrl
            )
        )

        return MediaInfo(
            id = videoId,
            originalUrl = originalUrl,
            platform = Platform.TIKTOK,
            title = title,
            author = author,
            thumbnailUrl = cover.ifBlank { null },
            formats = formats
        )
    }

    private suspend fun extractViaOembed(resolvedUrl: String, originalUrl: String): MediaInfo {
        val encodedUrl = URLEncoder.encode(resolvedUrl, "UTF-8")
        val oembedUrl = "https://www.tiktok.com/oembed?url=$encodedUrl"
        val response = NetworkClient.get(oembedUrl)
        val root = JSONObject(response.getOrThrow())
        val title = root.optString("title", "TikTok Video")
        val author = root.optString("author_name", "TikTok Creator")
        val thumb = root.optString("thumbnail_url", "")

        if (thumb.isBlank()) throw Exception("No thumbnail from oEmbed")

        return MediaInfo(
            id = System.currentTimeMillis().toString(),
            originalUrl = originalUrl,
            platform = Platform.TIKTOK,
            title = title.take(120),
            author = author,
            thumbnailUrl = thumb,
            formats = listOf(
                MediaFormat(
                    id = "tiktok_thumb",
                    qualityLabel = "Thumbnail Image (JPG)",
                    mediaType = MediaType.IMAGE,
                    container = "jpg",
                    downloadUrl = thumb
                )
            )
        )
    }
}
