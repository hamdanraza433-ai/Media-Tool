package com.mediaflow.downloader.platform.generic

import com.mediaflow.downloader.data.model.MediaFormat
import com.mediaflow.downloader.data.model.MediaInfo
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.data.model.Platform
import com.mediaflow.downloader.domain.extractor.MediaExtractor
import com.mediaflow.downloader.util.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import okhttp3.Response

class GenericExtractor : MediaExtractor {

    override val supportedPlatform: Platform = Platform.GENERIC

    override fun canHandle(url: String): Boolean = true

    override suspend fun extract(url: String): Result<MediaInfo> = withContext(Dispatchers.IO) {
        try {
            val normalizedUrl = preprocessUrl(url)

            // Try HEAD first; fallback to GET (with small range or streaming) if HEAD fails
            var headResponse: Response? = null
            try {
                val headReq = Request.Builder()
                    .url(normalizedUrl)
                    .head()
                    .header("User-Agent", NetworkClient.USER_AGENT_DESKTOP)
                    .build()
                val resp = NetworkClient.okHttpClient.newCall(headReq).execute()
                if (resp.isSuccessful) {
                    headResponse = resp
                } else {
                    resp.close()
                }
            } catch (_: Exception) {
                // HEAD failed or not permitted, will try GET
            }

            var finalUrl = headResponse?.request?.url?.toString() ?: normalizedUrl
            var contentType = headResponse?.header("Content-Type")?.lowercase() ?: ""
            var contentLength = headResponse?.header("Content-Length")?.toLongOrNull() ?: 0L
            val contentDisposition = headResponse?.header("Content-Disposition") ?: ""

            // If HEAD wasn't successful or returned HTML, inspect with GET
            if (headResponse == null || contentType.contains("text/html") || contentType.isBlank()) {
                headResponse?.close()

                val getReq = Request.Builder()
                    .url(normalizedUrl)
                    .header("User-Agent", NetworkClient.USER_AGENT_DESKTOP)
                    .header("Range", "bytes=0-8192") // Probe first chunk
                    .build()

                try {
                    val getResp = NetworkClient.okHttpClient.newCall(getReq).execute()
                    finalUrl = getResp.request.url.toString()
                    val newContentType = getResp.header("Content-Type")?.lowercase() ?: ""
                    val newContentLength = getResp.header("Content-Length")?.toLongOrNull() ?: 0L
                    val newContentDisposition = getResp.header("Content-Disposition") ?: ""

                    if (!newContentType.contains("text/html") && newContentType.isNotBlank()) {
                        contentType = newContentType
                        contentLength = newContentLength
                    }
                    getResp.close()
                } catch (_: Exception) {}
            } else {
                headResponse.close()
            }

            val extractedFileName = parseFilename(finalUrl, contentDisposition)
            val extension = extractedFileName.substringAfterLast(".", "").lowercase()

            val mediaType = when {
                contentType.startsWith("video/") || listOf("mp4", "mkv", "webm", "mov", "avi", "m4v").contains(extension) -> MediaType.VIDEO
                contentType.startsWith("audio/") || listOf("mp3", "m4a", "wav", "aac", "ogg", "flac", "opus").contains(extension) -> MediaType.AUDIO
                contentType.startsWith("image/") || listOf("jpg", "jpeg", "png", "webp", "gif", "bmp").contains(extension) -> MediaType.IMAGE
                else -> null
            }

            // Direct binary media stream detected
            if (mediaType != null) {
                val format = MediaFormat(
                    id = "generic_direct",
                    qualityLabel = when (mediaType) {
                        MediaType.VIDEO -> "Direct Video (${extension.uppercase().ifBlank { "MP4" }})"
                        MediaType.AUDIO -> "Direct Audio (${extension.uppercase().ifBlank { "MP3" }})"
                        MediaType.IMAGE -> "Direct Image (${extension.uppercase().ifBlank { "JPG" }})"
                    },
                    mediaType = mediaType,
                    container = extension.ifBlank {
                        when (mediaType) {
                            MediaType.VIDEO -> "mp4"
                            MediaType.AUDIO -> "mp3"
                            MediaType.IMAGE -> "jpg"
                        }
                    },
                    downloadUrl = finalUrl,
                    estimatedSizeBytes = contentLength,
                    isAudioOnly = (mediaType == MediaType.AUDIO)
                )

                val cleanTitle = if (extractedFileName.contains(".")) {
                    extractedFileName.substringBeforeLast(".")
                } else {
                    extractedFileName
                }

                return@withContext Result.success(
                    MediaInfo(
                        id = System.currentTimeMillis().toString(),
                        originalUrl = url,
                        platform = Platform.GENERIC,
                        title = cleanTitle.ifBlank { "Direct Media Download" },
                        author = determineHost(finalUrl),
                        thumbnailUrl = if (mediaType == MediaType.IMAGE) finalUrl else null,
                        formats = listOf(format)
                    )
                )
            }

            // Otherwise, fetch HTML to look for embedded media (OpenGraph, HTML5 video/audio, etc.)
            val htmlResp = NetworkClient.get(finalUrl)
            if (htmlResp.isSuccess) {
                val html = htmlResp.getOrNull() ?: ""
                val ogTitle = extractMetaTag(html, "og:title")
                    ?: extractMetaTag(html, "twitter:title")
                    ?: extractTag(html, "title")
                    ?: extractedFileName

                val ogVideo = extractMetaTag(html, "og:video")
                    ?: extractMetaTag(html, "og:video:secure_url")
                    ?: extractMetaTag(html, "twitter:player:stream")
                    ?: extractVideoTag(html)

                val ogAudio = extractMetaTag(html, "og:audio")
                    ?: extractAudioTag(html)

                val ogImage = extractMetaTag(html, "og:image")
                    ?: extractMetaTag(html, "twitter:image")

                val formats = mutableListOf<MediaFormat>()
                var itemCounter = 0

                if (!ogVideo.isNullOrBlank()) {
                    val resolvedVideo = resolveRelativeUrl(finalUrl, ogVideo)
                    itemCounter++
                    formats.add(
                        MediaFormat(
                            id = "generic_video_1",
                            qualityLabel = "Web Video (MP4)",
                            mediaType = MediaType.VIDEO,
                            container = "mp4",
                            downloadUrl = resolvedVideo,
                            itemIndex = itemCounter,
                            itemTitle = "Video 1",
                            itemThumbnailUrl = ogImage
                        )
                    )
                }

                if (!ogAudio.isNullOrBlank()) {
                    val resolvedAudio = resolveRelativeUrl(finalUrl, ogAudio)
                    itemCounter++
                    formats.add(
                        MediaFormat(
                            id = "generic_audio_1",
                            qualityLabel = "Web Audio (MP3/M4A)",
                            mediaType = MediaType.AUDIO,
                            container = "mp3",
                            downloadUrl = resolvedAudio,
                            isAudioOnly = true,
                            itemIndex = itemCounter,
                            itemTitle = "Audio Track 1",
                            itemThumbnailUrl = ogImage
                        )
                    )
                }

                if (!ogImage.isNullOrBlank()) {
                    val resolvedImage = resolveRelativeUrl(finalUrl, ogImage)
                    itemCounter++
                    formats.add(
                        MediaFormat(
                            id = "generic_image_1",
                            qualityLabel = "Web Image (JPG/PNG)",
                            mediaType = MediaType.IMAGE,
                            container = "jpg",
                            downloadUrl = resolvedImage,
                            itemIndex = itemCounter,
                            itemTitle = "Image 1",
                            itemThumbnailUrl = resolvedImage
                        )
                    )
                }

                if (formats.isNotEmpty()) {
                    val cleanTitle = ogTitle.replace(Regex("""\s+"""), " ").trim().take(120)
                    return@withContext Result.success(
                        MediaInfo(
                            id = System.currentTimeMillis().toString(),
                            originalUrl = url,
                            platform = Platform.GENERIC,
                            title = cleanTitle.ifBlank { "Web Media" },
                            author = determineHost(finalUrl),
                            thumbnailUrl = ogImage,
                            formats = formats
                        )
                    )
                }
            }

            Result.failure(Exception("Could not detect downloadable video, audio, or image from URL."))
        } catch (e: Exception) {
            Result.failure(Exception("Failed to analyze media URL: ${e.localizedMessage}", e))
        }
    }

    private fun preprocessUrl(url: String): String {
        var clean = url.trim()

        // Google Drive link resolution
        if (clean.contains("drive.google.com")) {
            val fileIdMatch = Regex("""/file/d/([a-zA-Z0-9_-]+)""").find(clean)
                ?: Regex("""id=([a-zA-Z0-9_-]+)""").find(clean)
            if (fileIdMatch != null) {
                val fileId = fileIdMatch.groupValues[1]
                return "https://drive.google.com/uc?export=download&id=$fileId"
            }
        }

        // Dropbox link resolution (?dl=1 forces direct download)
        if (clean.contains("dropbox.com")) {
            return if (clean.contains("dl=0")) {
                clean.replace("dl=0", "dl=1")
            } else if (!clean.contains("dl=1")) {
                if (clean.contains("?")) "$clean&dl=1" else "$clean?dl=1"
            } else {
                clean
            }
        }

        return clean
    }

    private fun parseFilename(finalUrl: String, contentDisposition: String): String {
        // Try content disposition first
        if (contentDisposition.isNotBlank()) {
            val cdMatch = Regex("""filename\*?=['"]?(?:UTF-\d['"]*)?([^"';]+)['"]?""", RegexOption.IGNORE_CASE)
                .find(contentDisposition)
            if (cdMatch != null) {
                val name = cdMatch.groupValues[1].trim()
                if (name.isNotBlank()) return name
            }
        }

        val urlClean = finalUrl.substringBefore("?").substringBefore("#")
        val lastSegment = urlClean.substringAfterLast("/")
        return if (lastSegment.isNotBlank()) lastSegment else "media_file"
    }

    private fun determineHost(url: String): String {
        return runCatching {
            java.net.URI(url).host?.replace("www.", "") ?: "Web Source"
        }.getOrDefault("Web Source")
    }

    private fun resolveRelativeUrl(baseUrl: String, relativeUrl: String): String {
        if (relativeUrl.startsWith("http://") || relativeUrl.startsWith("https://")) {
            return relativeUrl
        }
        return try {
            val base = java.net.URI(baseUrl)
            base.resolve(relativeUrl).toString()
        } catch (_: Exception) {
            relativeUrl
        }
    }

    private fun extractMetaTag(html: String, property: String): String? {
        val regex = Regex("""<meta\s+[^>]*?(?:property|name)=["']$property["'][^>]*?content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val match = regex.find(html) ?: run {
            val altRegex = Regex("""<meta\s+[^>]*?content=["']([^"']+)["'][^>]*?(?:property|name)=["']$property["']""", RegexOption.IGNORE_CASE)
            altRegex.find(html)
        }
        return match?.groupValues?.get(1)?.trim()
    }

    private fun extractTag(html: String, tagName: String): String? {
        val regex = Regex("""<$tagName[^>]*>([^<]+)</$tagName>""", RegexOption.IGNORE_CASE)
        return regex.find(html)?.groupValues?.get(1)?.trim()
    }

    private fun extractVideoTag(html: String): String? {
        val videoSrc = Regex("""<video[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
        if (videoSrc != null) return videoSrc.groupValues[1]

        val sourceSrc = Regex("""<video[^>]*>.*?<source[^>]+src=["']([^"']+)["']""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)).find(html)
        return sourceSrc?.groupValues?.get(1)
    }

    private fun extractAudioTag(html: String): String? {
        val audioSrc = Regex("""<audio[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
        if (audioSrc != null) return audioSrc.groupValues[1]

        val sourceSrc = Regex("""<audio[^>]*>.*?<source[^>]+src=["']([^"']+)["']""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)).find(html)
        return sourceSrc?.groupValues?.get(1)
    }
}
