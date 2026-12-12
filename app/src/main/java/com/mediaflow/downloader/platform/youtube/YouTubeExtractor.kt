package com.mediaflow.downloader.platform.youtube

import com.mediaflow.downloader.data.model.MediaFormat
import com.mediaflow.downloader.data.model.MediaInfo
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.data.model.Platform
import com.mediaflow.downloader.domain.extractor.MediaExtractor
import com.mediaflow.downloader.util.NetworkClient
import org.json.JSONObject

class YouTubeExtractor : MediaExtractor {

    override val supportedPlatform: Platform = Platform.YOUTUBE

    override fun canHandle(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("youtube.com") || lower.contains("youtu.be")
    }

    override suspend fun extract(url: String): Result<MediaInfo> {
        val videoId = extractVideoId(url)
            ?: return Result.failure(
                IllegalArgumentException("Could not extract video ID from YouTube URL. Please make sure you are using a valid YouTube video link.")
            )

        // Strategy 1: Android Innertube Client (Updated 21.x API - delivers direct unciphered MP4 streams)
        runCatching { extractViaInnertubeAndroid(videoId, url) }
            .onSuccess { info -> if (info.formats.isNotEmpty()) return Result.success(info) }

        // Strategy 2: iOS Innertube Client (Updated 21.x API)
        runCatching { extractViaInnertubeIos(videoId, url) }
            .onSuccess { info -> if (info.formats.isNotEmpty()) return Result.success(info) }

        // Strategy 3: Piped Stream API
        runCatching { extractViaPiped(videoId, url) }
            .onSuccess { info -> if (info.formats.isNotEmpty()) return Result.success(info) }

        // Strategy 4: Invidious Stream API
        runCatching { extractViaInvidious(videoId, url) }
            .onSuccess { info -> if (info.formats.isNotEmpty()) return Result.success(info) }

        return Result.failure(
            Exception("Unable to extract YouTube media: YouTube has restricted direct access or requires bot verification for this video.")
        )
    }

    private suspend fun extractViaInnertubeAndroid(videoId: String, originalUrl: String): MediaInfo {
        val apiUrl = "https://www.youtube.com/youtubei/v1/player"
        val jsonPayload = """
            {
                "videoId": "$videoId",
                "context": {
                    "client": {
                        "clientName": "ANDROID",
                        "clientVersion": "21.26.364",
                        "androidSdkVersion": 30,
                        "userAgent": "com.google.android.youtube/21.26.364 (Linux; U; Android 11) gzip",
                        "osName": "Android",
                        "osVersion": "11",
                        "hl": "en",
                        "gl": "US"
                    }
                },
                "params": "2AMB"
            }
        """.trimIndent()

        val headers = mapOf(
            "X-YouTube-Client-Name" to "3",
            "X-YouTube-Client-Version" to "21.26.364",
            "User-Agent" to "com.google.android.youtube/21.26.364 (Linux; U; Android 11) gzip",
            "Origin" to "https://www.youtube.com"
        )

        val response = NetworkClient.postJson(url = apiUrl, jsonBody = jsonPayload, headers = headers)
        return parseInnertubeResponse(response.getOrThrow(), videoId, originalUrl, "android")
    }

    private suspend fun extractViaInnertubeIos(videoId: String, originalUrl: String): MediaInfo {
        val apiUrl = "https://www.youtube.com/youtubei/v1/player"
        val jsonPayload = """
            {
                "videoId": "$videoId",
                "context": {
                    "client": {
                        "clientName": "IOS",
                        "clientVersion": "21.26.4",
                        "deviceMake": "Apple",
                        "deviceModel": "iPhone16,2",
                        "userAgent": "com.google.ios.youtube/21.26.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
                        "osName": "iPhone",
                        "osVersion": "18.3.2.22D82",
                        "hl": "en",
                        "gl": "US"
                    }
                }
            }
        """.trimIndent()

        val headers = mapOf(
            "User-Agent" to "com.google.ios.youtube/21.26.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
            "X-YouTube-Client-Name" to "5",
            "X-YouTube-Client-Version" to "21.26.4",
            "Origin" to "https://www.youtube.com"
        )

        val response = NetworkClient.postJson(url = apiUrl, jsonBody = jsonPayload, headers = headers)
        return parseInnertubeResponse(response.getOrThrow(), videoId, originalUrl, "ios")
    }

    private suspend fun extractViaPiped(videoId: String, originalUrl: String): MediaInfo {
        val instances = listOf(
            "https://pipedapi.tokhmi.xyz",
            "https://api.piped.private.coffee",
            "https://piped-api.lunar.icu"
        )

        for (instance in instances) {
            try {
                val apiUrl = "$instance/streams/$videoId"
                val response = NetworkClient.get(
                    url = apiUrl,
                    headers = mapOf("Accept" to "application/json"),
                    userAgent = NetworkClient.USER_AGENT_DESKTOP
                )
                val jsonStr = response.getOrThrow()
                val root = JSONObject(jsonStr)

                val title = root.optString("title", "YouTube Video")
                val author = root.optString("uploader", "YouTube Channel")
                val thumb = root.optString("thumbnailUrl", "https://img.youtube.com/vi/$videoId/hqdefault.jpg")
                val duration = root.optLong("duration", 0L)

                val videoStreams = root.optJSONArray("videoStreams")
                val audioStreams = root.optJSONArray("audioStreams")

                val formats = mutableListOf<MediaFormat>()
                var bestAudioUrl: String? = null

                if (audioStreams != null && audioStreams.length() > 0) {
                    for (i in 0 until audioStreams.length()) {
                        val a = audioStreams.getJSONObject(i)
                        val aUrl = a.optString("url")
                        if (aUrl.isNotBlank() && bestAudioUrl == null) {
                            bestAudioUrl = aUrl
                        }
                    }
                }

                if (videoStreams != null && videoStreams.length() > 0) {
                    val seenQualities = mutableSetOf<String>()
                    for (i in 0 until videoStreams.length()) {
                        val v = videoStreams.getJSONObject(i)
                        val vUrl = v.optString("url")
                        val quality = v.optString("quality", "720p")
                        val mimeType = v.optString("mimeType", "video/mp4")
                        val isVideoOnly = v.optBoolean("videoOnly", false)

                        if (vUrl.isNotBlank() && !seenQualities.contains(quality) && mimeType.contains("mp4")) {
                            seenQualities.add(quality)
                            formats.add(
                                MediaFormat(
                                    id = "piped_${quality}_$i",
                                    qualityLabel = "$quality HD Video (MP4)",
                                    mediaType = MediaType.VIDEO,
                                    container = "mp4",
                                    downloadUrl = vUrl,
                                    resolution = quality,
                                    audioUrl = if (isVideoOnly) bestAudioUrl else null
                                )
                            )
                        }
                    }
                }

                if (!bestAudioUrl.isNullOrBlank()) {
                    formats.add(
                        MediaFormat(
                            id = "piped_audio_best",
                            qualityLabel = "Audio Only (M4A)",
                            mediaType = MediaType.AUDIO,
                            container = "m4a",
                            downloadUrl = bestAudioUrl,
                            isAudioOnly = true
                        )
                    )
                }

                if (formats.isNotEmpty()) {
                    return MediaInfo(
                        id = videoId,
                        originalUrl = originalUrl,
                        platform = Platform.YOUTUBE,
                        title = title,
                        author = author,
                        thumbnailUrl = thumb,
                        durationSeconds = duration,
                        formats = formats
                    )
                }
            } catch (_: Exception) {}
        }
        throw Exception("Piped instances unavailable")
    }

    private suspend fun extractViaInvidious(videoId: String, originalUrl: String): MediaInfo {
        val instances = listOf(
            "https://inv.nadeko.net",
            "https://invidious.nerdvpn.de",
            "https://invidious.tiekoetter.com"
        )

        for (instance in instances) {
            try {
                val apiUrl = "$instance/api/v1/videos/$videoId"
                val response = NetworkClient.get(apiUrl)
                val jsonStr = response.getOrThrow()
                val root = JSONObject(jsonStr)

                val title = root.optString("title", "YouTube Video")
                val author = root.optString("author", "YouTube Channel")
                val duration = root.optLong("lengthSeconds", 0L)
                val thumb = "https://img.youtube.com/vi/$videoId/hqdefault.jpg"

                val formats = mutableListOf<MediaFormat>()
                val formatStreams = root.optJSONArray("formatStreams")
                if (formatStreams != null) {
                    for (i in 0 until formatStreams.length()) {
                        val fs = formatStreams.getJSONObject(i)
                        val fsUrl = fs.optString("url")
                        val resolution = fs.optString("resolution", "720p")
                        val container = fs.optString("container", "mp4").lowercase()
                        if (fsUrl.isNotBlank() && container == "mp4") {
                            formats.add(
                                MediaFormat(
                                    id = "inv_video_${resolution}_$i",
                                    qualityLabel = "$resolution Video (MP4)",
                                    mediaType = MediaType.VIDEO,
                                    container = "mp4",
                                    downloadUrl = fsUrl,
                                    resolution = resolution
                                )
                            )
                        }
                    }
                }

                if (formats.isNotEmpty()) {
                    val firstVid = formats.first()
                    formats.add(
                        MediaFormat(
                            id = "inv_audio",
                            qualityLabel = "Audio Only (M4A)",
                            mediaType = MediaType.AUDIO,
                            container = "m4a",
                            downloadUrl = firstVid.downloadUrl,
                            isAudioOnly = true
                        )
                    )

                    return MediaInfo(
                        id = videoId,
                        originalUrl = originalUrl,
                        platform = Platform.YOUTUBE,
                        title = title,
                        author = author,
                        thumbnailUrl = thumb,
                        durationSeconds = duration,
                        formats = formats
                    )
                }
            } catch (_: Exception) {}
        }
        throw Exception("Invidious instances unavailable")
    }

    private fun parseInnertubeResponse(
        jsonStr: String,
        videoId: String,
        originalUrl: String,
        prefix: String
    ): MediaInfo {
        val root = JSONObject(jsonStr)

        val playabilityStatus = root.optJSONObject("playabilityStatus")
        val status = playabilityStatus?.optString("status") ?: ""
        if (status == "ERROR" || status == "UNPLAYABLE" || status == "LOGIN_REQUIRED") {
            val reason = playabilityStatus?.optString("reason", "Video unavailable") ?: "Video unavailable"
            throw Exception(reason)
        }

        val videoDetails = root.optJSONObject("videoDetails")
        val title = videoDetails?.optString("title") ?: "YouTube Video"
        val author = videoDetails?.optString("author") ?: "YouTube Channel"
        val duration = videoDetails?.optLong("lengthSeconds") ?: 0L

        val thumb = "https://img.youtube.com/vi/$videoId/hqdefault.jpg"

        val streamingData = root.optJSONObject("streamingData")
            ?: throw Exception("No streaming data found for this video")

        val combinedFormats = streamingData.optJSONArray("formats")
        val adaptiveFormats = streamingData.optJSONArray("adaptiveFormats")

        val formats = mutableListOf<MediaFormat>()
        var bestAudioUrl: String? = null

        // 1. Check adaptive audio stream
        if (adaptiveFormats != null) {
            for (i in 0 until adaptiveFormats.length()) {
                val f = adaptiveFormats.getJSONObject(i)
                val url = f.optString("url")
                val mimeType = f.optString("mimeType", "")
                if (url.isNotBlank() && mimeType.startsWith("audio/")) {
                    bestAudioUrl = url
                    break
                }
            }
        }

        // 2. Add combined streams (video + audio)
        if (combinedFormats != null) {
            for (i in 0 until combinedFormats.length()) {
                val f = combinedFormats.getJSONObject(i)
                val url = f.optString("url")
                val qualityLabel = f.optString("qualityLabel", "Standard MP4")
                val itag = f.optInt("itag", 0)
                val contentLength = f.optLong("contentLength", 0L)

                if (url.isNotBlank()) {
                    formats.add(
                        MediaFormat(
                            id = "${prefix}_combined_${itag}_$i",
                            qualityLabel = "$qualityLabel Video (MP4)",
                            mediaType = MediaType.VIDEO,
                            container = "mp4",
                            downloadUrl = url,
                            resolution = qualityLabel,
                            estimatedSizeBytes = contentLength,
                            videoCodec = "H.264"
                        )
                    )
                }
            }
        }

        // 3. Add adaptive video streams with audioUrl if available
        if (adaptiveFormats != null && bestAudioUrl != null) {
            val seenQualities = formats.map { it.resolution }.toSet()
            for (i in 0 until adaptiveFormats.length()) {
                val f = adaptiveFormats.getJSONObject(i)
                val url = f.optString("url")
                val qualityLabel = f.optString("qualityLabel", "")
                val itag = f.optInt("itag", 0)
                val mimeType = f.optString("mimeType", "")

                if (url.isNotBlank() && qualityLabel.isNotBlank() && !seenQualities.contains(qualityLabel) && mimeType.contains("video/mp4")) {
                    formats.add(
                        MediaFormat(
                            id = "${prefix}_adaptive_${itag}_$i",
                            qualityLabel = "$qualityLabel HD Video (MP4)",
                            mediaType = MediaType.VIDEO,
                            container = "mp4",
                            downloadUrl = url,
                            resolution = qualityLabel,
                            audioUrl = bestAudioUrl,
                            videoCodec = "H.264"
                        )
                    )
                }
            }
        }

        // 4. Standalone Audio (M4A and studio-grade uncompressed WAV)
        val audioStreamUrl = bestAudioUrl ?: formats.firstOrNull { it.mediaType == MediaType.VIDEO }?.downloadUrl
        if (!audioStreamUrl.isNullOrBlank()) {
            formats.add(
                MediaFormat(
                    id = "${prefix}_audio_m4a_$videoId",
                    qualityLabel = "High-Quality Audio (M4A)",
                    mediaType = MediaType.AUDIO,
                    container = "m4a",
                    downloadUrl = audioStreamUrl,
                    isAudioOnly = true
                )
            )
            formats.add(
                MediaFormat(
                    id = "${prefix}_audio_wav_$videoId",
                    qualityLabel = "Uncompressed Audio (WAV)",
                    mediaType = MediaType.AUDIO,
                    container = "wav",
                    downloadUrl = audioStreamUrl,
                    isAudioOnly = true
                )
            )
        }

        if (formats.isEmpty()) {
            throw Exception("No direct playable streams could be found for this video.")
        }

        return MediaInfo(
            id = videoId,
            originalUrl = originalUrl,
            platform = Platform.YOUTUBE,
            title = title,
            author = author,
            thumbnailUrl = thumb,
            durationSeconds = duration,
            formats = formats
        )
    }

    private fun extractVideoId(url: String): String? {
        val watchRegex = Regex("""[?&]v=([a-zA-Z0-9_-]{11})""")
        watchRegex.find(url)?.groupValues?.get(1)?.let { return it }

        val shortRegex = Regex("""youtu\.be/([a-zA-Z0-9_-]{11})""")
        shortRegex.find(url)?.groupValues?.get(1)?.let { return it }

        val shortsRegex = Regex("""/shorts/([a-zA-Z0-9_-]{11})""")
        shortsRegex.find(url)?.groupValues?.get(1)?.let { return it }

        val embedRegex = Regex("""/embed/([a-zA-Z0-9_-]{11})""")
        embedRegex.find(url)?.groupValues?.get(1)?.let { return it }

        return null
    }
}
