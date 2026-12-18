package com.mediaflow.downloader.domain.detector

import com.mediaflow.downloader.data.model.Platform
import java.net.URI

data class DetectionResult(
    val platform: Platform,
    val normalizedUrl: String,
    val isValid: Boolean,
    val mediaId: String? = null,
    val errorMessage: String? = null
)

interface PlatformDetector {
    fun detect(rawUrl: String): DetectionResult
    fun normalize(rawUrl: String): String
}

class DefaultPlatformDetector : PlatformDetector {

    override fun detect(rawUrl: String): DetectionResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            return DetectionResult(
                platform = Platform.GENERIC,
                normalizedUrl = "",
                isValid = false,
                errorMessage = "Please enter or paste a URL."
            )
        }

        // Extract URL cleanly if user pasted share-sheet prose containing a link
        val extractedFromText = com.mediaflow.downloader.platform.instagram.InstagramUrlHandler.extractUrlFromText(trimmed)
            ?: Regex("""https?://[^\s<>"{}|\\^`]+""", RegexOption.IGNORE_CASE).find(trimmed)
                ?.value
                ?.trimEnd('.', ',', ';', ')', ']', '}', '!')
            ?: trimmed

        // Validate basic URL structure
        val uri = try {
            val formatted = if (!extractedFromText.startsWith("http://", ignoreCase = true) &&
                !extractedFromText.startsWith("https://", ignoreCase = true)
            ) {
                "https://$extractedFromText"
            } else {
                extractedFromText
            }
            URI(formatted)
        } catch (e: Exception) {
            return DetectionResult(
                platform = Platform.GENERIC,
                normalizedUrl = trimmed,
                isValid = false,
                errorMessage = "Invalid URL format. Please check the link."
            )
        }

        val host = uri.host?.lowercase() ?: ""
        if (host.isBlank()) {
            return DetectionResult(
                platform = Platform.GENERIC,
                normalizedUrl = trimmed,
                isValid = false,
                errorMessage = "Could not identify host domain in URL."
            )
        }

        val normalized = normalize(uri.toString())

        return when {
            host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be" || host.endsWith(".youtu.be") || host == "youtube-nocookie.com" || host.endsWith(".youtube-nocookie.com") -> {
                val mediaId = extractYouTubeId(normalized)
                if (mediaId.isNullOrBlank()) {
                    DetectionResult(
                        platform = Platform.YOUTUBE,
                        normalizedUrl = normalized,
                        isValid = false,
                        errorMessage = "Could not extract video ID from YouTube link."
                    )
                } else {
                    DetectionResult(
                        platform = Platform.YOUTUBE,
                        normalizedUrl = normalized,
                        isValid = true,
                        mediaId = mediaId
                    )
                }
            }

            host == "tiktok.com" || host.endsWith(".tiktok.com") -> {
                DetectionResult(
                    platform = Platform.TIKTOK,
                    normalizedUrl = normalized,
                    isValid = true
                )
            }

            host == "instagram.com" || host.endsWith(".instagram.com") ||
                host == "instagr.am" || host.endsWith(".instagr.am") ||
                host == "ddinstagram.com" || host.endsWith(".ddinstagram.com") -> {
                val instagramUrl = com.mediaflow.downloader.platform.instagram.InstagramUrlHandler.normalizeUrl(normalized)
                val shortcode = com.mediaflow.downloader.platform.instagram.InstagramUrlHandler.extractShortcode(instagramUrl)
                val story = com.mediaflow.downloader.platform.instagram.InstagramUrlHandler.extractStoryInfo(instagramUrl)
                val mediaId = shortcode ?: story?.username
                DetectionResult(
                    platform = Platform.INSTAGRAM,
                    normalizedUrl = instagramUrl,
                    isValid = mediaId != null,
                    mediaId = mediaId,
                    errorMessage = if (mediaId == null) "This is not a direct Instagram post, reel, photo, or story link." else null
                )
            }

            host == "twitter.com" || host.endsWith(".twitter.com") || host == "x.com" || host.endsWith(".x.com") -> {
                val tweetId = extractTwitterStatusId(normalized)
                if (tweetId.isNullOrBlank()) {
                    DetectionResult(
                        platform = Platform.TWITTER,
                        normalizedUrl = normalized,
                        isValid = false,
                        errorMessage = "Could not extract tweet ID from X/Twitter URL."
                    )
                } else {
                    DetectionResult(
                        platform = Platform.TWITTER,
                        normalizedUrl = normalized,
                        isValid = true,
                        mediaId = tweetId
                    )
                }
            }

            host == "reddit.com" || host.endsWith(".reddit.com") || host == "redd.it" || host.endsWith(".redd.it") -> {
                DetectionResult(
                    platform = Platform.REDDIT,
                    normalizedUrl = normalized,
                    isValid = true
                )
            }

            host == "pinterest.com" || host.endsWith(".pinterest.com") || host == "pin.it" || host.endsWith(".pin.it") -> {
                DetectionResult(
                    platform = Platform.PINTEREST,
                    normalizedUrl = normalized,
                    isValid = true
                )
            }

            host == "facebook.com" || host.endsWith(".facebook.com") || host == "fb.watch" || host.endsWith(".fb.watch") || host == "fb.com" || host.endsWith(".fb.com") -> {
                DetectionResult(
                    platform = Platform.FACEBOOK,
                    normalizedUrl = normalized,
                    isValid = true
                )
            }

            else -> {
                // Generic direct media or other websites
                DetectionResult(
                    platform = Platform.GENERIC,
                    normalizedUrl = normalized,
                    isValid = true
                )
            }
        }
    }

    override fun normalize(rawUrl: String): String {
        var url = rawUrl.trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "https://$url"
        }

        return try {
            val uri = URI(url)
            val host = uri.host?.lowercase() ?: ""
            val path = uri.path ?: ""
            val query = uri.query ?: ""

            when {
                // Normalize YouTube
                host.contains("youtu.be") -> {
                    val id = path.trimStart('/')
                    "https://www.youtube.com/watch?v=$id"
                }
                host.contains("youtube.com") && path.startsWith("/shorts/") -> {
                    val id = path.substringAfter("/shorts/").substringBefore("/")
                    "https://www.youtube.com/watch?v=$id"
                }
                host.contains("m.youtube.com") -> {
                    "https://www.youtube.com$path${if (query.isNotEmpty()) "?$query" else ""}"
                }

                // Normalize Twitter / X
                host == "x.com" || host == "www.x.com" -> {
                    "https://twitter.com$path"
                }

                // Normalize Facebook mobile
                host.contains("m.facebook.com") -> {
                    "https://www.facebook.com$path${if (query.isNotEmpty()) "?$query" else ""}"
                }

                // Strip tracking query params
                query.isNotEmpty() -> {
                    val cleanQuery = query.split("&")
                        .filterNot { param ->
                            val key = param.substringBefore("=").lowercase()
                            key.startsWith("utm_") || key == "si" || key == "igsh" ||
                                key == "igshid" || key == "fbclid" || key == "ref" ||
                                key == "mibextid" || key == "rdid" || key == "t"
                        }.joinToString("&")
                    if (cleanQuery.isEmpty()) {
                        "${uri.scheme}://$host$path"
                    } else {
                        "${uri.scheme}://$host$path?$cleanQuery"
                    }
                }

                else -> url
            }
        } catch (e: Exception) {
            url
        }
    }

    private fun extractYouTubeId(url: String): String? {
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

    private fun extractTwitterStatusId(url: String): String? {
        val regex = Regex("""/(?:status|statuses)/(\d+)""")
        return regex.find(url)?.groupValues?.get(1)
    }

    private fun extractInstagramCode(url: String): String? {
        val regex = Regex("""/(?:p|reel|reels|tv|share/reel|share/p)/([a-zA-Z0-9_-]+)""")
        return regex.find(url)?.groupValues?.get(1)
    }
}
