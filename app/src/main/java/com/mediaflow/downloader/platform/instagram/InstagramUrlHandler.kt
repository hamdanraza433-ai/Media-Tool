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

    private val INSTAGRAM_HOSTS = setOf(
        "instagram.com", "www.instagram.com", "m.instagram.com", "l.instagram.com",
        "instagr.am", "www.instagr.am"
    )

    private val SHORTCODE_REGEX = Regex(
        """/(?:[A-Za-z0-9_.]+/)?(?:share/)?(?:p|reel|reels|tv)/([A-Za-z0-9_-]+)""",
        RegexOption.IGNORE_CASE
    )

    private val SHARE_CODE_REGEX = Regex(
        """^/(?:share|s)/([A-Za-z0-9_-]+)/?$""",
        RegexOption.IGNORE_CASE
    )

    private val STORY_REGEX = Regex(
        """/stories/(?:highlights/)?([A-Za-z0-9_.]+)(?:/([0-9]+))?""",
        RegexOption.IGNORE_CASE
    )

    private val TRACKED_QUERY_KEYS = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "igsh", "igshid", "fbclid", "ref", "mibextid", "rdid", "t",
        "__coig_restricted", "img_index"
    )

    fun extractUrlFromText(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return null

        val httpMatch = Regex("https?://[^\\s<>\\\"{}|\\\\^`]+", RegexOption.IGNORE_CASE).find(trimmed)
        if (httpMatch != null) {
            val candidate = httpMatch.value.trimEnd('.', ',', ';', ')', ']', '}', '!')
            if (canHandle(candidate)) return normalizeUrlDirect(candidate)
        }

        val bareMatch = Regex("(?:www\\.)?(?:instagram\\.com|instagr\\.am)/[^\\s<>\\\"{}|\\\\^`]+", RegexOption.IGNORE_CASE).find(trimmed)
        if (bareMatch != null) {
            val candidate = bareMatch.value.trimEnd('.', ',', ';', ')', ']', '}', '!')
            if (canHandle(candidate)) return normalizeUrlDirect(candidate)
        }

        return null
    }

    fun canHandle(url: String): Boolean {
        val uri = parseUri(url.trim()) ?: return false
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
        return host in INSTAGRAM_HOSTS || host.endsWith(".instagram.com") ||
            host == "ddinstagram.com" || host.endsWith(".ddinstagram.com")
    }

    fun normalizeUrl(rawUrl: String): String {
        val extracted = extractUrlFromText(rawUrl) ?: rawUrl.trim()
        if (extracted.isBlank()) return ""
        return normalizeUrlDirect(extracted)
    }

    fun extractShortcode(url: String): String? {
        val candidates = listOf(normalizeUrl(url), url)
        for (candidate in candidates) {
            SHORTCODE_REGEX.find(candidate)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }?.let { return it }
            val path = parseUri(candidate)?.path ?: continue
            SHARE_CODE_REGEX.find(path)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return null
    }

    fun isShareLink(url: String): Boolean {
        val path = parseUri(url)?.path?.lowercase() ?: return false
        return path.startsWith("/share/") || path.startsWith("/s/")
    }

    fun extractStoryInfo(url: String): InstagramStoryInfo? {
        val candidates = listOf(normalizeUrl(url), url)
        for (candidate in candidates) {
            val match = STORY_REGEX.find(candidate) ?: continue
            val username = match.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() } ?: continue
            val storyId = match.groupValues.getOrNull(2)?.takeIf { it.isNotBlank() }
            val isHighlight = candidate.contains("/stories/highlights/", ignoreCase = true)
            return InstagramStoryInfo(username, storyId, isHighlight)
        }
        return null
    }

    fun detectContentType(url: String): InstagramContentType {
        val lower = extractUrlFromText(url)?.lowercase() ?: url.lowercase()
        return when {
            lower.contains("/reel/") || lower.contains("/reels/") || lower.contains("/share/reel/") -> InstagramContentType.REEL
            lower.contains("/stories/") -> InstagramContentType.STORY
            lower.contains("/p/") || lower.contains("/share/p/") || lower.contains("/tv/") -> InstagramContentType.POST
            else -> InstagramContentType.UNKNOWN
        }
    }

    fun buildCleanPostUrl(shortcode: String): String = "https://www.instagram.com/p/$shortcode/"

    fun buildCleanReelUrl(shortcode: String): String = "https://www.instagram.com/reel/$shortcode/"

    fun buildEmbedUrl(shortcode: String): String = "https://www.instagram.com/p/$shortcode/embed/captioned/"

    fun buildApiV1Url(mediaId: String): String = "https://www.instagram.com/api/v1/media/$mediaId/info/"

    fun shortcodeToMediaId(shortcode: String): String {
        val base = java.math.BigInteger.valueOf(64L)
        var mediaId = java.math.BigInteger.ZERO
        for (char in shortcode) {
            val index = ALPHABET.indexOf(char)
            if (index >= 0) {
                mediaId = mediaId.multiply(base).add(java.math.BigInteger.valueOf(index.toLong()))
            }
        }
        return mediaId.toString()
    }

    private fun normalizeUrlDirect(rawUrl: String): String {
        var url = rawUrl.trim()
        if (url.isBlank()) return ""
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            url = "https://$url"
        }

        return try {
            val uri = URI(url)
            val path = (uri.path ?: "").trim().ifBlank { "/" }
            val cleanQuery = (uri.query ?: "")
                .split("&")
                .filter { param ->
                    val key = param.substringBefore("=").lowercase()
                    key.isNotBlank() && key !in TRACKED_QUERY_KEYS && !key.startsWith("utm_")
                }.joinToString("&")

            val trimmedPath = if (path == "/" || path.endsWith("/")) path else "$path/"
            if (cleanQuery.isBlank()) {
                "https://www.instagram.com$trimmedPath"
            } else {
                "https://www.instagram.com$trimmedPath?$cleanQuery"
            }
        } catch (_: Exception) {
            url
        }
    }

    private fun parseUri(url: String): URI? {
        var candidate = url.trim()
        if (!candidate.startsWith("http://", ignoreCase = true) && !candidate.startsWith("https://", ignoreCase = true)) {
            candidate = "https://$candidate"
        }
        return try {
            URI(candidate)
        } catch (_: Exception) {
            null
        }
    }
}
