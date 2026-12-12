package com.mediaflow.downloader.platform.reddit

import com.mediaflow.downloader.data.model.MediaFormat
import com.mediaflow.downloader.data.model.MediaInfo
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.data.model.Platform
import com.mediaflow.downloader.domain.extractor.MediaExtractor
import com.mediaflow.downloader.util.NetworkClient
import org.json.JSONArray
import org.json.JSONObject

class RedditExtractor : MediaExtractor {

    override val supportedPlatform: Platform = Platform.REDDIT

    override fun canHandle(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("reddit.com") || lower.contains("redd.it")
    }

    override suspend fun extract(url: String): Result<MediaInfo> {
        val cleanUrl = url.substringBefore("?").trimEnd('/')
        val jsonUrl = if (!cleanUrl.endsWith(".json")) "$cleanUrl.json" else cleanUrl

        val response = NetworkClient.get(
            url = jsonUrl,
            headers = mapOf("Accept" to "application/json"),
            userAgent = NetworkClient.USER_AGENT_REDDIT
        )

        if (response.isFailure) {
            return Result.failure(response.exceptionOrNull() ?: Exception("Failed to load Reddit post data."))
        }

        val body = response.getOrNull() ?: ""
        return try {
            val rootArray = JSONArray(body)
            if (rootArray.length() == 0) {
                return Result.failure(Exception("Empty Reddit response."))
            }

            val postData = rootArray.getJSONObject(0)
                .getJSONObject("data")
                .getJSONArray("children")
                .getJSONObject(0)
                .getJSONObject("data")

            val title = postData.optString("title", "Reddit Media")
            val author = "u/" + postData.optString("author", "reddit_user")
            val thumbnail = postData.optString("thumbnail").takeIf { it.startsWith("http") }
            val permalink = postData.optString("permalink")
            val postId = postData.optString("id", System.currentTimeMillis().toString())

            val formats = mutableListOf<MediaFormat>()

            // Check for Reddit Video
            val secureMedia = postData.optJSONObject("secure_media") ?: postData.optJSONObject("media")
            val redditVideo = secureMedia?.optJSONObject("reddit_video")

            if (redditVideo != null) {
                val fallbackUrl = redditVideo.optString("fallback_url")
                val height = redditVideo.optInt("height", 720)
                val duration = redditVideo.optLong("duration", 0L)

                if (fallbackUrl.isNotBlank()) {
                    // Audio track on Reddit v.redd.it is commonly DASH_audio.mp4 or DASH_AUDIO_128.mp4 or DASH_audio.mp4
                    val baseUrl = fallbackUrl.substringBeforeLast("/")
                    val audioUrl = "$baseUrl/DASH_AUDIO_128.mp4"

                    formats.add(
                        MediaFormat(
                            id = "reddit_video_${height}p",
                            qualityLabel = "${height}p HD Video (MP4)",
                            mediaType = MediaType.VIDEO,
                            container = "mp4",
                            downloadUrl = fallbackUrl,
                            resolution = "${height}p",
                            audioUrl = audioUrl
                        )
                    )

                    formats.add(
                        MediaFormat(
                            id = "reddit_audio",
                            qualityLabel = "Audio Only (M4A)",
                            mediaType = MediaType.AUDIO,
                            container = "m4a",
                            downloadUrl = audioUrl,
                            isAudioOnly = true
                        )
                    )
                }
            }

            // Check for Reddit Multi-Image Gallery
            val isGallery = postData.optBoolean("is_gallery", false)
            val mediaMetadata = postData.optJSONObject("media_metadata")
            val galleryData = postData.optJSONObject("gallery_data")
            if (isGallery && mediaMetadata != null && galleryData != null) {
                val items = galleryData.optJSONArray("items")
                if (items != null && items.length() > 0) {
                    for (i in 0 until items.length()) {
                        val mediaId = items.getJSONObject(i).optString("media_id")
                        val meta = mediaMetadata.optJSONObject(mediaId)
                        val s = meta?.optJSONObject("s")
                        val rawUrl = s?.optString("u") ?: ""
                        if (rawUrl.isNotBlank()) {
                            val cleanUrl = rawUrl.replace("&amp;", "&")
                            val ext = if (cleanUrl.contains(".png")) "png" else "jpg"
                            formats.add(
                                MediaFormat(
                                    id = "reddit_gallery_$i",
                                    qualityLabel = "Picture ${i + 1} of ${items.length()} (${ext.uppercase()})",
                                    mediaType = MediaType.IMAGE,
                                    container = ext,
                                    downloadUrl = cleanUrl,
                                    itemIndex = i + 1,
                                    itemTitle = "Photo ${i + 1} of ${items.length()}",
                                    itemThumbnailUrl = cleanUrl
                                )
                            )
                        }
                    }
                }
            }

            // Check for direct Image or GIF
            val directUrl = postData.optString("url_overridden_by_dest", postData.optString("url"))
            if (directUrl.isNotBlank() && formats.isEmpty()) {
                val lower = directUrl.lowercase()
                when {
                    lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> {
                        formats.add(
                            MediaFormat(
                                id = "reddit_img_jpg",
                                qualityLabel = "High-Res Image (JPG)",
                                mediaType = MediaType.IMAGE,
                                container = "jpg",
                                downloadUrl = directUrl
                            )
                        )
                    }
                    lower.endsWith(".png") -> {
                        formats.add(
                            MediaFormat(
                                id = "reddit_img_png",
                                qualityLabel = "High-Res Image (PNG)",
                                mediaType = MediaType.IMAGE,
                                container = "png",
                                downloadUrl = directUrl
                            )
                        )
                    }
                    lower.endsWith(".gif") || lower.endsWith(".gifv") -> {
                        val gifUrl = if (lower.endsWith(".gifv")) directUrl.replace(".gifv", ".mp4") else directUrl
                        formats.add(
                            MediaFormat(
                                id = "reddit_gif",
                                qualityLabel = "Animated GIF / MP4",
                                mediaType = MediaType.VIDEO,
                                container = if (gifUrl.endsWith(".mp4")) "mp4" else "gif",
                                downloadUrl = gifUrl
                            )
                        )
                    }
                }
            }

            if (formats.isEmpty()) {
                return Result.failure(Exception("No video, GIF, or image found in this Reddit post."))
            }

            Result.success(
                MediaInfo(
                    id = postId,
                    originalUrl = url,
                    platform = Platform.REDDIT,
                    title = title,
                    author = author,
                    thumbnailUrl = thumbnail,
                    formats = formats
                )
            )
        } catch (e: Exception) {
            Result.failure(Exception("Failed to parse Reddit media: ${e.localizedMessage}", e))
        }
    }
}
