package com.mediaflow.downloader.util.social

import com.mediaflow.downloader.util.fakegen.ExportAspectRatio
import com.mediaflow.downloader.util.fakegen.FakeExportFormat
import java.util.UUID

enum class SocialPlatformMode(val title: String) {
    IG_POST("IG Post"),
    IG_STORY("IG Story"),
    IG_DM("IG DM"),
    TIKTOK_REEL("TikTok / Reel")
}

enum class SocialThemeMode(val title: String) {
    DARK("Dark"),
    LIGHT("Light")
}

data class SocialDMMessage(
    val id: String = UUID.randomUUID().toString(),
    val isOutgoing: Boolean,
    val text: String,
    val timestamp: String = "3:14 AM"
)

data class SocialMockupState(
    val mode: SocialPlatformMode = SocialPlatformMode.IG_POST,
    val themeMode: SocialThemeMode = SocialThemeMode.DARK,
    val username: String = "mediaflow.studio",
    val displayName: String = "MediaFlow Studio",
    val isVerified: Boolean = true,
    val avatarUri: String? = null,
    val locationOrSubtitle: String = "San Francisco, CA",
    val mediaUri: String? = null,
    val isVideoMedia: Boolean = false,
    val caption: String = "Creating pro mockups, high-res reels & offline edits right from your phone #MediaFlow #CreatorLife",
    val audioTrackLabel: String = "Original Audio • MediaFlow Beats",
    val likesCount: String = "48.2K",
    val commentsCount: String = "1,290",
    val sharesCount: String = "3.4K",
    val savesCount: String = "5,110",
    val isLiked: Boolean = true,
    val isBookmarked: Boolean = false,
    val storyAgeText: String = "2h",
    val dmMessages: List<SocialDMMessage> = listOf(
        SocialDMMessage(isOutgoing = false, text = "Yo! Saw your latest reel — looks super crisp 🔥", timestamp = "3:10 AM"),
        SocialDMMessage(isOutgoing = true, text = "Thanks! Exported it directly in HD PNG/JPG mode.", timestamp = "3:12 AM"),
        SocialDMMessage(isOutgoing = false, text = "Send me the preset file too!", timestamp = "3:14 AM")
    ),
    val aspectRatio: ExportAspectRatio = ExportAspectRatio.PORTRAIT_4_5,
    val exportFormat: FakeExportFormat = FakeExportFormat.PNG,
    val highScaleExport: Boolean = false,
    val showWatermark: Boolean = true
)

object SocialPresets {
    fun defaultAspectFor(mode: SocialPlatformMode): ExportAspectRatio = when (mode) {
        SocialPlatformMode.IG_POST -> ExportAspectRatio.PORTRAIT_4_5
        SocialPlatformMode.IG_STORY, SocialPlatformMode.IG_DM, SocialPlatformMode.TIKTOK_REEL -> ExportAspectRatio.STORY_9_16
    }

    fun randomizeSample(current: SocialMockupState, seed: Int = (System.currentTimeMillis() % 1000).toInt()): SocialMockupState {
        val usernames = listOf("alex.creates", "pixel.craft", "studio.pulse", "urban.frames")
        val captions = listOf(
            "Golden hour captures + offline LUT grading #Photography #Reels",
            "Behind the scenes building mobile-first creator tools 🚀 #DevLife",
            "Minimal setup, maximum output. Drop a ❤️ if you agree!"
        )
        val audio = listOf(
            "Midnight Lo-Fi • Studio Mix",
            "Trending Beat (Sped Up) • Creator Audio",
            "Original Sound • alex.creates"
        )
        val likes = listOf("12.4K", "89.1K", "245K", "4,820")
        val idx = kotlin.math.abs(seed)
        return current.copy(
            username = usernames[idx % usernames.size],
            displayName = usernames[idx % usernames.size].replace(".", " ").replaceFirstChar { it.uppercase() },
            caption = captions[idx % captions.size],
            audioTrackLabel = audio[idx % audio.size],
            likesCount = likes[idx % likes.size]
        )
    }
}

