package com.mediaflow.downloader.platform.twitter

import com.mediaflow.downloader.data.model.MediaFormat
import com.mediaflow.downloader.data.model.MediaInfo
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.data.model.Platform
import com.mediaflow.downloader.domain.extractor.MediaExtractor
import com.mediaflow.downloader.util.NetworkClient
import org.json.JSONObject

class TwitterExtractor : MediaExtractor {

    override val supportedPlatform: Platform = Platform.TWITTER

    override fun canHandle(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("twitter.com") || lower.contains("x.com")
    }

    override suspend fun extract(url: String): Result<MediaInfo> {
        val tweetId = extractTweetId(url)
            ?: return Result.failure(IllegalArgumentException("Could not extract tweet ID from URL. Please use a direct tweet link (e.g. twitter.com/user/status/12345)."))

        // Strategy 1: Twitter syndication API (computed token)
        runCatching { extractViaSyndication(tweetId, url) }
            .onSuccess { info -> if (info.formats.isNotEmpty()) return Result.success(info) }

        // Strategy 2: fxtwitter API
        runCatching { extractViaFxTwitter(tweetId, url) }
            .onSuccess { info -> if (info.formats.isNotEmpty()) return Result.success(info) }

        // Strategy 3: vxtwitter API (same format, separate host)
        runCatching { extractViaVxTwitter(tweetId, url) }
            .onSuccess { info -> if (info.formats.isNotEmpty()) return Result.success(info) }

        return Result.failure(
            Exception("Could not extract media from this tweet. Only tweets with videos or images from public accounts can be downloaded.")
        )
    }

    private suspend fun extractViaSyndication(tweetId: String, originalUrl: String): MediaInfo {
        val idLong = tweetId.toLongOrNull() ?: 0L
        val computedToken = if (idLong > 0L) computeSyndicationToken(idLong) else ""

        val tokens = listOfNotNull(
            computedToken.takeIf { it.isNotBlank() },
            "46897184285",
            "104857600",
            "2116482660"
        ).distinct()

        var lastException: Exception = Exception("Syndication failed")
        for (tok in tokens) {
            runCatching {
                val apiUrl = "https://cdn.syndication.twimg.com/tweet-result?id=$tweetId&lang=en&token=$tok"
                val response = NetworkClient.get(
                    url = apiUrl,
                    headers = mapOf(
                        "Origin" to "https://platform.twitter.com",
                        "Referer" to "https://platform.twitter.com/"
                    )
                )
                val jsonStr = response.getOrThrow()
                parseSyndicationResponse(jsonStr, tweetId, originalUrl)
            }.onSuccess { info ->
                if (info.formats.isNotEmpty()) return info
            }.onFailure { e ->
                lastException = Exception(e.message)
            }
        }
        throw lastException
    }

    private fun computeSyndicationToken(tweetId: Long): String {
        val d = (tweetId.toDouble() / 1e15) * Math.PI
        val intPart = d.toLong()
        var fracPart = d - intPart
        val digits = "0123456789abcdefghijklmnopqrstuvwxyz"
        val sb = StringBuilder()
        if (intPart == 0L) {
            sb.append('0')
        } else {
            var n = intPart
            val temp = StringBuilder()
            while (n > 0L) {
                temp.append(digits[(n % 36).toInt()])
                n /= 36
            }
            sb.append(temp.reverse())
        }
        for (i in 0 until 16) {
            fracPart *= 36.0
            val digit = fracPart.toInt()
            fracPart -= digit
            if (digit in 0..35) {
                sb.append(digits[digit])
            }
        }
        return sb.toString().replace(Regex("0+|\\."), "")
    }

    private fun parseSyndicationResponse(jsonStr: String, tweetId: String, originalUrl: String): MediaInfo {
        val root = JSONObject(jsonStr)
        val title = root.optString("text", "X / Twitter Media").take(120)
        val author = root.optJSONObject("user")?.optString("name", "X User") ?: "X User"

        val mediaDetails = root.optJSONArray("mediaDetails")
        if (mediaDetails == null || mediaDetails.length() == 0) {
            throw Exception("No media found in this tweet")
        }

        val formats = mutableListOf<MediaFormat>()
        var primaryThumbnail: String? = null

        for (i in 0 until mediaDetails.length()) {
            val mediaObj = mediaDetails.getJSONObject(i)
            val type = mediaObj.optString("type")
            val thumb = mediaObj.optString("media_url_https", "")
            if (primaryThumbnail == null && thumb.isNotBlank()) {
                primaryThumbnail = thumb
            }

            when (type) {
                "video", "animated_gif" -> {
                    val videoInfo = mediaObj.optJSONObject("video_info")
                    val variants = videoInfo?.optJSONArray("variants") ?: continue

                    val videoVariants = (0 until variants.length())
                        .map { variants.getJSONObject(it) }
                        .filter { it.optString("content_type") == "video/mp4" }
                        .sortedByDescending { it.optLong("bitrate", 0L) }

                    videoVariants.forEachIndexed { index, variant ->
                        val downloadUrl = variant.getString("url").substringBefore("?")
                        val bitrate = variant.optLong("bitrate", 0L)
                        val qualityLabel = when {
                            bitrate >= 2_000_000 -> "1080p Full HD"
                            bitrate >= 800_000 -> "720p HD"
                            bitrate >= 400_000 -> "480p SD"
                            bitrate > 0 -> "360p (${bitrate / 1000} kbps)"
                            else -> "Standard MP4"
                        }
                        formats.add(
                            MediaFormat(
                                id = "x_video_${i}_$index",
                                qualityLabel = qualityLabel,
                                mediaType = MediaType.VIDEO,
                                container = "mp4",
                                downloadUrl = downloadUrl,
                                videoCodec = "H.264"
                            )
                        )
                    }
                }
                "photo" -> {
                    val photoUrl = mediaObj.optString("media_url_https", "")
                    if (photoUrl.isNotBlank()) {
                        val highResUrl = "$photoUrl?name=orig"
                        formats.add(
                            MediaFormat(
                                id = "x_photo_$i",
                                qualityLabel = "Original Image ${if (mediaDetails.length() > 1) "#${i + 1}" else ""}".trim(),
                                mediaType = MediaType.IMAGE,
                                container = "jpg",
                                downloadUrl = highResUrl,
                                itemIndex = i + 1,
                                itemTitle = "Photo ${i + 1}",
                                itemThumbnailUrl = photoUrl
                            )
                        )
                    }
                }
            }
        }

        if (formats.isEmpty()) throw Exception("No video or image streams found")

        // Add Audio Only option if video exists
        val firstVideo = formats.firstOrNull { it.mediaType == MediaType.VIDEO }
        if (firstVideo != null) {
            formats.add(
                MediaFormat(
                    id = "x_audio_$tweetId",
                    qualityLabel = "Audio Only (M4A)",
                    mediaType = MediaType.AUDIO,
                    container = "m4a",
                    downloadUrl = firstVideo.downloadUrl,
                    isAudioOnly = true
                )
            )
        }

        return MediaInfo(
            id = tweetId,
            originalUrl = originalUrl,
            platform = Platform.TWITTER,
            title = title,
            author = author,
            thumbnailUrl = primaryThumbnail,
            formats = formats
        )
    }

    private suspend fun extractViaFxTwitter(tweetId: String, originalUrl: String): MediaInfo {
        // api.fxtwitter.com/i/status/{id}
        val apiUrl = "https://api.fxtwitter.com/i/status/$tweetId"
        val response = NetworkClient.get(
            url = apiUrl,
            headers = mapOf("Accept" to "application/json")
        )
        val root = JSONObject(response.getOrThrow())
        val code = root.optInt("code", -1)
        if (code != 200) throw Exception("fxtwitter returned code $code")

        val tweet = root.optJSONObject("tweet") ?: throw Exception("No tweet object")
        val title = tweet.optString("text", "X / Twitter Media").take(120)
        val author = tweet.optJSONObject("author")?.optString("name", "X User") ?: "X User"

        val formats = mutableListOf<MediaFormat>()
        var thumbnail: String? = null

        val media = tweet.optJSONObject("media")
        val videos = media?.optJSONArray("videos")
        val photos = media?.optJSONArray("photos")

        if (videos != null) {
            for (i in 0 until videos.length()) {
                val video = videos.getJSONObject(i)
                val videoUrl = video.optString("url", "")
                thumbnail = video.optString("thumbnail_url", "")
                val width = video.optInt("width", 0)
                val height = video.optInt("height", 0)
                val quality = when {
                    width >= 1920 || height >= 1080 -> "1080p Full HD"
                    width >= 1280 || height >= 720 -> "720p HD"
                    width >= 640 || height >= 480 -> "480p SD"
                    else -> "Video MP4"
                }
                if (videoUrl.isNotBlank()) {
                    formats.add(
                        MediaFormat(
                            id = "fxt_video_$i",
                            qualityLabel = quality,
                            mediaType = MediaType.VIDEO,
                            container = "mp4",
                            downloadUrl = videoUrl
                        )
                    )
                }
            }
        }

        if (photos != null) {
            for (i in 0 until photos.length()) {
                val photo = photos.getJSONObject(i)
                val photoUrl = photo.optString("url", "")
                if (thumbnail == null) thumbnail = photoUrl
                if (photoUrl.isNotBlank()) {
                    formats.add(
                        MediaFormat(
                            id = "fxt_photo_$i",
                            qualityLabel = "Original Image ${if (photos.length() > 1) "#${i + 1}" else ""}".trim(),
                            mediaType = MediaType.IMAGE,
                            container = "jpg",
                            downloadUrl = photoUrl
                        )
                    )
                }
            }
        }

        if (formats.isEmpty()) throw Exception("fxtwitter: no media in tweet")

        // Add Audio Only option if video exists
        val firstVid = formats.firstOrNull { it.mediaType == MediaType.VIDEO }
        if (firstVid != null) {
            formats.add(
                MediaFormat(
                    id = "fxt_audio_$tweetId",
                    qualityLabel = "Audio Only (M4A)",
                    mediaType = MediaType.AUDIO,
                    container = "m4a",
                    downloadUrl = firstVid.downloadUrl,
                    isAudioOnly = true
                )
            )
        }

        return MediaInfo(
            id = tweetId,
            originalUrl = originalUrl,
            platform = Platform.TWITTER,
            title = title,
            author = author,
            thumbnailUrl = thumbnail,
            formats = formats
        )
    }

    private suspend fun extractViaVxTwitter(tweetId: String, originalUrl: String): MediaInfo {
        // Try both vxtwitter and fixupx mirrors
        val mirrorUrls = listOf(
            "https://api.vxtwitter.com/i/status/$tweetId",
            "https://api.fixupx.com/i/status/$tweetId"
        )

        var lastError: Exception = Exception("vxtwitter failed")
        for (apiUrl in mirrorUrls) {
            try {
                val response = NetworkClient.get(
                    url = apiUrl,
                    headers = mapOf("Accept" to "application/json")
                )
                val jsonStr = response.getOrThrow()
                val root = JSONObject(jsonStr)

                // vxtwitter may put fields at root or under "tweet"
                val tweet = root.optJSONObject("tweet") ?: root
                val title = tweet.optString("text", "X / Twitter Media").take(120)
                val author = tweet.optJSONObject("author")?.optString("name")
                    ?: tweet.optString("user_name", "X User")

                val formats = mutableListOf<MediaFormat>()
                var thumbnail: String? = null

                // Format A: media object with videos/photos arrays (fxtwitter style)
                val media = tweet.optJSONObject("media")
                val videos = media?.optJSONArray("videos")
                val photos = media?.optJSONArray("photos")

                if (videos != null) {
                    for (i in 0 until videos.length()) {
                        val video = videos.getJSONObject(i)
                        val videoUrl = video.optString("url", "")
                        thumbnail = video.optString("thumbnail_url", "")
                        if (videoUrl.isNotBlank()) {
                            formats.add(
                                MediaFormat(
                                    id = "vxt_video_$i",
                                    qualityLabel = "Video (MP4)",
                                    mediaType = MediaType.VIDEO,
                                    container = "mp4",
                                    downloadUrl = videoUrl
                                )
                            )
                        }
                    }
                }

                if (photos != null) {
                    for (i in 0 until photos.length()) {
                        val photo = photos.getJSONObject(i)
                        val photoUrl = photo.optString("url", "")
                        if (thumbnail == null) thumbnail = photoUrl
                        if (photoUrl.isNotBlank()) {
                            formats.add(
                                MediaFormat(
                                    id = "vxt_photo_$i",
                                    qualityLabel = "Original Image ${if (photos.length() > 1) "#${i + 1}" else ""}".trim(),
                                    mediaType = MediaType.IMAGE,
                                    container = "jpg",
                                    downloadUrl = photoUrl
                                )
                            )
                        }
                    }
                }

                // Format B: root-level media_extended or mediaURLs (classic vxTwitter)
                val mediaExtended = root.optJSONArray("media_extended")
                if (formats.isEmpty() && mediaExtended != null) {
                    for (i in 0 until mediaExtended.length()) {
                        val item = mediaExtended.getJSONObject(i)
                        val type = item.optString("type")
                        val mediaUrl = item.optString("url", "")
                        val thumb = item.optString("thumbnail_url", "")
                        if (thumbnail == null && thumb.isNotBlank()) thumbnail = thumb

                        if (mediaUrl.isNotBlank()) {
                            val isVid = type == "video" || type == "gif" || mediaUrl.contains(".mp4")
                            formats.add(
                                MediaFormat(
                                    id = "vxt_ext_$i",
                                    qualityLabel = if (isVid) "Video (MP4)" else "Image (JPG)",
                                    mediaType = if (isVid) MediaType.VIDEO else MediaType.IMAGE,
                                    container = if (isVid) "mp4" else "jpg",
                                    downloadUrl = mediaUrl
                                )
                            )
                        }
                    }
                }

                // Format C: mediaURLs array of direct strings
                val mediaUrls = root.optJSONArray("mediaURLs")
                if (formats.isEmpty() && mediaUrls != null) {
                    for (i in 0 until mediaUrls.length()) {
                        val mUrl = mediaUrls.optString(i, "")
                        if (mUrl.isNotBlank()) {
                            val isVid = mUrl.contains(".mp4") || mUrl.contains("video.twimg.com")
                            formats.add(
                                MediaFormat(
                                    id = "vxt_url_$i",
                                    qualityLabel = if (isVid) "Video (MP4)" else "Image (JPG)",
                                    mediaType = if (isVid) MediaType.VIDEO else MediaType.IMAGE,
                                    container = if (isVid) "mp4" else "jpg",
                                    downloadUrl = mUrl
                                )
                            )
                        }
                    }
                }

                if (formats.isNotEmpty()) {
                    return MediaInfo(
                        id = tweetId,
                        originalUrl = originalUrl,
                        platform = Platform.TWITTER,
                        title = title,
                        author = author,
                        thumbnailUrl = thumbnail,
                        formats = formats
                    )
                }
            } catch (e: Exception) {
                lastError = e
            }
        }

        throw lastError
    }

    private fun extractTweetId(url: String): String? {
        val regex = Regex("""/(?:status|statuses)/(\d+)""")
        return regex.find(url)?.groupValues?.get(1)
    }
}
