package com.mediaflow.downloader.platform.instagram

import java.net.URI

enum class InstagramContentType {
    POST,
    REEL,
    PHOTO,
    CAROUSEL,
    STORY,
    UNKNOWN
}

data class InstagramStoryInfo(
    val username: String,
    val storyId: String?,
    val isHighlight: Boolean = false
)

object InstagramUrlHandler {

    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    private val SHORTCODE_REGEX = Regex(
        """/(?:p|reel|reels|tv|share/reel|share/p)/([a-zA-Z0-9_-]+)""",
        RegexOption.IGNORE_CASE
    )

    private val STORY_REGEX = Regex(
        """/stories/(?:highlights/)?([a-zA-Z0-9_.]+)(?:/([0-9]+))?""",
        RegexOption.IGNORE_CASE
    )

    fun canHandle(url: String): Boolean {
        val lower = url.lowercase().trim()
        return lower.contains("instagram.com") || lower.contains("instagr.am") || lower.contains("ddinstagram.com")
    }

    /**
     * Normalizes an Instagram URL:
     * - Fixes missing scheme (defaults to https)
     * - Standardizes host to www.instagram.com
     * - Strips analytics and tracking parameters (utm_*, igsh, igshid, fbclid, etc.)
     * - Preserves valid media identifiers and path structure
     */
    fun normalizeUrl(rawUrl: String): String {
        var url = rawUrl.trim()
        if (url.isBlank()) return ""

        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            url = "https://$url"
        }

        return try {
            val uri = URI(url)
            val path = uri.path ?: ""
            val query = uri.query ?: ""

            // Strip tracking query parameters
            val cleanQuery = if (query.isNotBlank()) {
                query.split("&")
                    .filterNot { param ->
                        val key = param.substringBefore("=").lowercase()
                        key.startsWith("utm_") || key == "igsh" || key == "igshid" ||
                            key == "fbclid" || key == "ref" || key == "mibextid" ||
                            key == "rdid" || key == "t" || key == "__coig_restricted" ||
                            key == "img_index"
                    }.joinToString("&")
            } else ""

            val cleanHost = "www.instagram.com"
            val trimmedPath = if (path.endsWith("/")) path else "$path/"

            if (cleanQuery.isEmpty()) {
                "https://$cleanHost$trimmedPath"
            } else {
                "https://$cleanHost$trimmedPath?$cleanQuery"
            }
        } catch (_: Exception) {
            url
        }
    }

    fun extractShortcode(url: String): String? {
        val normalized = normalizeUrl(url)
        return SHORTCODE_REGEX.find(normalized)?.groupValues?.get(1)
            ?: SHORTCODE_REGEX.find(url)?.groupValues?.get(1)
    }

    fun extractStoryInfo(url: String): InstagramStoryInfo? {
        val normalized = normalizeUrl(url)
        val match = STORY_REGEX.find(normalized) ?: STORY_REGEX.find(url) ?: return null
        val isHighlight = url.contains("/stories/highlights/", ignoreCase = true)
        val username = match.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return null
        val storyId = match.groupValues.getOrNull(2)?.takeIf { it.isNotBlank() }
        return InstagramStoryInfo(
            username = username,
            storyId = storyId,
            isHighlight = isHighlight
        )
    }

    fun detectContentType(url: String): InstagramContentType {
        val lower = url.lowercase()
        return when {
            lower.contains("/reel/") || lower.contains("/reels/") || lower.contains("/share/reel/") -> InstagramContentType.REEL
            lower.contains("/stories/") -> InstagramContentType.STORY
            lower.contains("/p/") || lower.contains("/share/p/") -> InstagramContentType.POST
            lower.contains("/tv/") -> InstagramContentType.POST
            else -> InstagramContentType.UNKNOWN
        }
    }

    fun buildCleanPostUrl(shortcode: String): String = "https://www.instagram.com/p/$shortcode/"

    fun buildCleanReelUrl(shortcode: String): String = "https://www.instagram.com/reel/$shortcode/"

    fun buildEmbedUrl(shortcode: String): String = "https://www.instagram.com/p/$shortcode/embed/captioned/"

    fun buildApiV1Url(mediaId: String): String = "https://www.instagram.com/api/v1/media/$mediaId/info/"

    /**
     * Converts a base64 Instagram shortcode (e.g., C9mUjY_sZ6G) to its numeric 64-bit media ID.
     */
    fun shortcodeToMediaId(shortcode: String): String {
        var mediaId = 0L
        for (char in shortcode) {
            val index = ALPHABET.indexOf(char)
            if (index >= 0) {
                mediaId = (mediaId * 64) + index
            }
        }
        return mediaId.toString()
    }
}
