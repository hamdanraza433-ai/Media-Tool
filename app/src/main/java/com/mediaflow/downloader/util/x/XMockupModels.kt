package com.mediaflow.downloader.util.x

import java.util.UUID

enum class XMode(val title: String) {
    SINGLE_POST("Single Post"),
    THREAD("Thread"),
    PROFILE_FEED("Profile"),
    REPLY_QUOTE("Reply / Quote")
}

enum class XThemeMode(
    val title: String,
    val backgroundArgb: Long,
    val primaryTextArgb: Long,
    val secondaryTextArgb: Long,
    val dividerArgb: Long,
    val cardSurfaceArgb: Long
) {
    LIGHT(
        title = "Light",
        backgroundArgb = 0xFFFFFFFFL,
        primaryTextArgb = 0xFF0F1419L,
        secondaryTextArgb = 0xFF536471L,
        dividerArgb = 0xFFEFF3F4L,
        cardSurfaceArgb = 0xFFF7F9F9L
    ),
    DIM(
        title = "Dim",
        backgroundArgb = 0xFF15202BL,
        primaryTextArgb = 0xFFF7F9F9L,
        secondaryTextArgb = 0xFF8B98A5L,
        dividerArgb = 0xFF38444DL,
        cardSurfaceArgb = 0xFF1E2732L
    ),
    LIGHTS_OUT(
        title = "Lights Out",
        backgroundArgb = 0xFF000000L,
        primaryTextArgb = 0xFFE7E9EAL,
        secondaryTextArgb = 0xFF71767BL,
        dividerArgb = 0xFF2F3336L,
        cardSurfaceArgb = 0xFF16181CL
    )
}

enum class XVerificationType(val title: String, val badgeColorArgb: Long) {
    NONE("None", 0x00000000L),
    BLUE("Blue", 0xFF1D9BF0L),
    GOLD("Gold", 0xFFE2B719L),
    GREY("Grey", 0xFF829AABL)
}

enum class XMediaType(val title: String) {
    NONE("None"),
    SINGLE_IMAGE("Image"),
    IMAGE_GRID("2–4 Grid"),
    VIDEO("Video"),
    POLL("Poll"),
    LINK_CARD("Link Card")
}

enum class XExportFormat(
    val extension: String,
    val mimeType: String,
    val displayName: String
) {
    PNG("png", "image/png", "PNG (Lossless)"),
    JPG("jpg", "image/jpeg", "JPG (High-Res)")
}

object XAccentPalettes {
    val bannerColors = listOf(
        0xFF1D9BF0L,
        0xFF0F172AL,
        0xFF7C3AEDL,
        0xFFBE123CL,
        0xFF047857L,
        0xFFD97706L,
        0xFF334155L
    )

    val entityRegex = Regex("""(@[A-Za-z0-9_]+|#[A-Za-z0-9_]+|https?://\S+|www\.\S+)""")
}

data class XPollOption(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val percentage: Int
)

data class XQuotedPost(
    val authorName: String = "Design Weekly",
    val authorHandle: String = "@designweekly",
    val verification: XVerificationType = XVerificationType.GOLD,
    val timestamp: String = "2h",
    val text: String = "Clean typography and fast live previews make creator tools feel effortless."
)

data class XProfileConfig(
    val displayName: String = "Alex Rivera",
    val handle: String = "@alexrivera",
    val avatarUri: String? = null,
    val verification: XVerificationType = XVerificationType.BLUE,
    val bannerColorArgb: Long = 0xFF1D9BF0L,
    val bannerImageUri: String? = null,
    val bioText: String = "Building mobile apps, creator workflows & fast offline tools. Sharing builds in public.",
    val location: String = "San Francisco, CA",
    val websiteUrl: String = "pocketstudio.app",
    val joinDate: String = "Joined March 2021",
    val followingCount: String = "412",
    val followersCount: String = "128.4K"
)

data class XPostItem(
    val id: String = UUID.randomUUID().toString(),
    val authorName: String = "Alex Rivera",
    val authorHandle: String = "@alexrivera",
    val avatarUri: String? = null,
    val verification: XVerificationType = XVerificationType.BLUE,
    val text: String = "",
    val timestampText: String = "3:14 AM · Nov 29, 2026",
    val shortAgeText: String = "2h",
    val clientLabel: String = "",
    val mediaType: XMediaType = XMediaType.NONE,
    val mediaUris: List<String> = emptyList(),
    val videoDuration: String = "1:24",
    val pollOptions: List<XPollOption> = listOf(
        XPollOption(label = "PNG Lossless", percentage = 68),
        XPollOption(label = "JPG Compact", percentage = 32)
    ),
    val pollTotalVotes: String = "14,820 votes",
    val pollStatusText: String = "Final results",
    val linkDomain: String = "pocketstudio.app",
    val linkTitle: String = "Pocket Studio — Download. Create. Transform.",
    val linkImageUri: String? = null,
    val quotedPost: XQuotedPost? = null,
    val repliesCount: String = "48",
    val repostsCount: String = "312",
    val likesCount: String = "2.4K",
    val bookmarksCount: String = "190",
    val viewsCount: String = "94.2K",
    val isReplied: Boolean = false,
    val isReposted: Boolean = false,
    val isLiked: Boolean = false,
    val isBookmarked: Boolean = false,
    val showDetailMetrics: Boolean = false
)

data class XMockupState(
    val mode: XMode = XMode.SINGLE_POST,
    val themeMode: XThemeMode = XThemeMode.LIGHTS_OUT,
    val profile: XProfileConfig = XProfileConfig(),
    val posts: List<XPostItem> = XPresets.postsFor(XMode.SINGLE_POST),
    val exportFormat: XExportFormat = XExportFormat.PNG,
    val showSinglePostReplies: Boolean = true
)

object XPresets {

    fun postsFor(mode: XMode, profile: XProfileConfig = XProfileConfig()): List<XPostItem> = when (mode) {
        XMode.SINGLE_POST -> listOf(
            XPostItem(
                authorName = profile.displayName,
                authorHandle = profile.handle,
                avatarUri = profile.avatarUri,
                verification = profile.verification,
                text = "Just shipped our new Pocket Studio update with high-res PNG & JPG exports, live previews, and instant editing! Try @pocketstudio #AndroidDev #BuildInPublic https://pocketstudio.app",
                timestampText = "3:14 AM · Nov 29, 2026",
                shortAgeText = "1h",
                clientLabel = "iPhone",
                mediaType = XMediaType.POLL,
                pollOptions = listOf(
                    XPollOption(label = "PNG (Lossless HD)", percentage = 72),
                    XPollOption(label = "JPG (High-Res)", percentage = 28)
                ),
                pollTotalVotes = "18,450 votes",
                pollStatusText = "Final results",
                repliesCount = "124",
                repostsCount = "640",
                likesCount = "5.8K",
                bookmarksCount = "412",
                viewsCount = "214K",
                isLiked = true,
                isBookmarked = true,
                showDetailMetrics = true
            ),
            XPostItem(
                authorName = "Sara Khan",
                authorHandle = "@sarakhan_dev",
                verification = XVerificationType.BLUE,
                text = "@alexrivera Tested the thread & profile renderer — super clean typography even in Lights Out mode!",
                timestampText = "3:18 AM · Nov 29, 2026",
                shortAgeText = "42m",
                repliesCount = "8",
                repostsCount = "14",
                likesCount = "186",
                bookmarksCount = "12",
                viewsCount = "4.1K"
            )
        )

        XMode.THREAD -> listOf(
            XPostItem(
                authorName = profile.displayName,
                authorHandle = profile.handle,
                avatarUri = profile.avatarUri,
                verification = profile.verification,
                text = "1/ How we built an offline high-resolution social mockup studio directly in Kotlin & Android Canvas without heavy browser views. A quick thread #Android #JetpackCompose 🧵",
                timestampText = "3:05 AM · Nov 29, 2026",
                shortAgeText = "2h",
                repliesCount = "42",
                repostsCount = "310",
                likesCount = "2.9K",
                bookmarksCount = "520",
                viewsCount = "118K",
                isReposted = true
            ),
            XPostItem(
                authorName = profile.displayName,
                authorHandle = profile.handle,
                avatarUri = profile.avatarUri,
                verification = profile.verification,
                text = "2/ First rule: decouple live preview state from the 1080px export renderer so Light, Dim, and Lights Out themes stay razor-sharp in both PNG and JPG outputs.",
                timestampText = "3:07 AM · Nov 29, 2026",
                shortAgeText = "2h",
                mediaType = XMediaType.LINK_CARD,
                linkDomain = "pocketstudio.app",
                linkTitle = "Architecture Guide: Crisp Canvas Rendering on Android",
                repliesCount = "19",
                repostsCount = "145",
                likesCount = "1.7K",
                bookmarksCount = "290",
                viewsCount = "64.3K",
                isLiked = true
            ),
            XPostItem(
                authorName = profile.displayName,
                authorHandle = profile.handle,
                avatarUri = profile.avatarUri,
                verification = profile.verification,
                text = "3/ What tool should we add to @pocketstudio next? Drop your suggestions below!",
                timestampText = "3:14 AM · Nov 29, 2026",
                shortAgeText = "1h",
                repliesCount = "96",
                repostsCount = "88",
                likesCount = "1.2K",
                bookmarksCount = "94",
                viewsCount = "49.1K"
            )
        )

        XMode.PROFILE_FEED -> listOf(
            XPostItem(
                authorName = profile.displayName,
                authorHandle = profile.handle,
                avatarUri = profile.avatarUri,
                verification = profile.verification,
                text = "Pinned update: All media suites and mockup generators are running fast on-device. Check out the new release! #CreatorTools",
                timestampText = "2:40 AM · Nov 29, 2026",
                shortAgeText = "3h",
                repliesCount = "64",
                repostsCount = "215",
                likesCount = "3.4K",
                bookmarksCount = "380",
                viewsCount = "142K",
                isLiked = true
            ),
            XPostItem(
                authorName = profile.displayName,
                authorHandle = profile.handle,
                avatarUri = profile.avatarUri,
                verification = profile.verification,
                text = "Dark, Dim, and Lights Out previews looking crisp side by side.",
                timestampText = "11:20 PM · Nov 28, 2026",
                shortAgeText = "8h",
                mediaType = XMediaType.POLL,
                pollOptions = listOf(
                    XPollOption(label = "Lights Out (#000)", percentage = 61),
                    XPollOption(label = "Dim (#15202B)", percentage = 24),
                    XPollOption(label = "Light (#FFF)", percentage = 15)
                ),
                pollTotalVotes = "9,120 votes",
                pollStatusText = "12 hours left",
                repliesCount = "31",
                repostsCount = "74",
                likesCount = "912",
                bookmarksCount = "45",
                viewsCount = "31.8K"
            )
        )

        XMode.REPLY_QUOTE -> listOf(
            XPostItem(
                authorName = "Design Weekly",
                authorHandle = "@designweekly",
                verification = XVerificationType.GOLD,
                text = "What's the cleanest dark palette for reading long threads at night? Drop your favorite below 👇",
                timestampText = "2:50 AM · Nov 29, 2026",
                shortAgeText = "25m",
                repliesCount = "218",
                repostsCount = "94",
                likesCount = "1.9K",
                bookmarksCount = "130",
                viewsCount = "82.4K"
            ),
            XPostItem(
                authorName = profile.displayName,
                authorHandle = profile.handle,
                avatarUri = profile.avatarUri,
                verification = profile.verification,
                text = "Replying to @designweekly — Definitely Dim (#15202B) for readability, plus we added a full Quote Card preview right here!",
                timestampText = "3:14 AM · Nov 29, 2026",
                shortAgeText = "4m",
                quotedPost = XQuotedPost(
                    authorName = "Tech Insider",
                    authorHandle = "@techinsider",
                    verification = XVerificationType.GREY,
                    timestamp = "4h",
                    text = "Offline mobile creator suites are replacing multi-step desktop workflows in 2026."
                ),
                repliesCount = "14",
                repostsCount = "42",
                likesCount = "680",
                bookmarksCount = "77",
                viewsCount = "19.6K",
                isLiked = true,
                isBookmarked = true,
                showDetailMetrics = true
            )
        )
    }

    fun normalizeHandle(raw: String): String {
        val trimmed = raw.trim().replace(" ", "")
        if (trimmed.isEmpty()) return "@user"
        return if (trimmed.startsWith("@")) trimmed else "@$trimmed"
    }
}

