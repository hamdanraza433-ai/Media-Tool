package com.mediaflow.downloader.data.model

import androidx.compose.ui.graphics.Color

enum class Platform(
    val displayName: String,
    val brandColor: Color,
    val domainKeywords: List<String>
) {
    YOUTUBE(
        displayName = "YouTube",
        brandColor = Color(0xFFFF0000),
        domainKeywords = listOf("youtube.com", "youtu.be", "m.youtube.com")
    ),
    INSTAGRAM(
        displayName = "Instagram",
        brandColor = Color(0xFFE1306C),
        domainKeywords = listOf("instagram.com", "instagr.am")
    ),
    TIKTOK(
        displayName = "TikTok",
        brandColor = Color(0xFF00F2FE),
        domainKeywords = listOf("tiktok.com", "vm.tiktok.com", "vt.tiktok.com")
    ),
    FACEBOOK(
        displayName = "Facebook",
        brandColor = Color(0xFF1877F2),
        domainKeywords = listOf("facebook.com", "fb.watch", "fb.com", "m.facebook.com")
    ),
    TWITTER(
        displayName = "X / Twitter",
        brandColor = Color(0xFF1DA1F2),
        domainKeywords = listOf("twitter.com", "x.com", "t.co")
    ),
    PINTEREST(
        displayName = "Pinterest",
        brandColor = Color(0xFFBD081C),
        domainKeywords = listOf("pinterest.com", "pin.it")
    ),
    REDDIT(
        displayName = "Reddit",
        brandColor = Color(0xFFFF4500),
        domainKeywords = listOf("reddit.com", "redd.it", "v.redd.it")
    ),
    GENERIC(
        displayName = "Web Media",
        brandColor = Color(0xFF6750A4),
        domainKeywords = emptyList()
    );

    companion object {
        fun fromUrl(url: String): Platform {
            val lowercase = url.lowercase()
            return entries.firstOrNull { platform ->
                platform.domainKeywords.any { lowercase.contains(it) }
            } ?: GENERIC
        }
    }
}
