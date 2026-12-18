package com.mediaflow.downloader.util.whatsapp

import java.util.UUID

enum class WhatsAppMode(val title: String) {
    INDIVIDUAL_CHAT("Chat"),
    GROUP_CHAT("Group"),
    CHANNEL("Channel"),
    STATUS("Status")
}

enum class WhatsAppThemeMode(val title: String) {
    LIGHT("Light"),
    DARK("Dark")
}

enum class WallpaperStyle(val title: String) {
    PATTERN("Pattern"),
    SOLID("Solid"),
    CUSTOM_IMAGE("Image")
}

enum class MessageRole(val title: String) {
    OUTGOING("Sent (Me)"),
    INCOMING("Received")
}

enum class MessageContentType(val title: String) {
    TEXT("Text"),
    IMAGE("Image"),
    VOICE_NOTE("Voice Note"),
    DOCUMENT("Document")
}

enum class DeliveryStatus(val title: String) {
    NONE("None"),
    SINGLE_TICK("Single Tick"),
    DOUBLE_GREY_TICK("Double Grey"),
    DOUBLE_BLUE_TICK("Double Blue")
}

enum class StatusType(val title: String) {
    TEXT("Text Status"),
    MEDIA("Media Status")
}

enum class StatusFontStyle(val title: String) {
    SANS("Sans"),
    SERIF("Serif"),
    BOLD_DISPLAY("Bold"),
    MONOSPACE("Mono")
}

enum class ExportImageFormat(
    val extension: String,
    val mimeType: String,
    val displayName: String
) {
    PNG("png", "image/png", "PNG (Lossless)"),
    JPG("jpg", "image/jpeg", "JPG (High-Res)")
}

object WhatsAppPalettes {
    val senderColors = listOf(
        0xFF00A884L,
        0xFF2563EBL,
        0xFFE11D48L,
        0xFFD97706L,
        0xFF7C3AEDL,
        0xFF0891B2L,
        0xFFDB2777L
    )

    val statusBackgrounds = listOf(
        0xFF00A884L,
        0xFF7C3AEDL,
        0xFF1D4ED8L,
        0xFFBE123CL,
        0xFFD97706L,
        0xFF0F172AL,
        0xFF065F46L
    )

    val lightSolidWallpapers = listOf(
        0xFFEFEAE2L,
        0xFFD9FDD3L,
        0xFFE0F2FEL,
        0xFFFCE7F3L,
        0xFFEDE9FEL,
        0xFFFEF3C7L
    )

    val darkSolidWallpapers = listOf(
        0xFF0B141AL,
        0xFF111B21L,
        0xFF132433L,
        0xFF23162BL,
        0xFF2B171CL,
        0xFF10241CL
    )

    val defaultWaveform = listOf(
        0.25f, 0.55f, 0.80f, 0.40f, 0.90f, 0.65f, 0.30f, 0.75f,
        0.95f, 0.50f, 0.60f, 0.85f, 0.45f, 0.70f, 0.35f, 0.60f,
        0.82f, 0.48f, 0.65f, 0.28f
    )
}

data class SystemBarConfig(
    val timeText: String = "9:41",
    val batteryPercent: Int = 88,
    val isCharging: Boolean = false,
    val signalBars: Int = 4,
    val wifiBars: Int = 3,
    val showWifi: Boolean = true
)

data class GroupMember(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val colorArgb: Long
)

data class StatusViewer(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val viewedAt: String = "Just now"
)

data class WhatsAppHeaderConfig(
    val title: String = "Alex Morgan",
    val subtitle: String = "online",
    val avatarUri: String? = null,
    val isVerifiedChannel: Boolean = false,
    val followerCountText: String = "1.4M followers",
    val memberListSummary: String = "You, Alex, Sara, Zain",
    val showVideoCall: Boolean = true,
    val showVoiceCall: Boolean = true,
    val useClassicTealHeader: Boolean = false
)

data class WhatsAppMessageItem(
    val id: String = UUID.randomUUID().toString(),
    val role: MessageRole = MessageRole.OUTGOING,
    val contentType: MessageContentType = MessageContentType.TEXT,
    val senderName: String = "Alex Morgan",
    val senderColorArgb: Long = 0xFF00A884L,
    val text: String = "",
    val timestamp: String = "9:40 AM",
    val replyToSender: String = "",
    val replyToText: String = "",
    val attachmentUri: String? = null,
    val isVideoAttachment: Boolean = false,
    val voiceDuration: String = "0:24",
    val voiceWaveform: List<Float> = WhatsAppPalettes.defaultWaveform,
    val documentName: String = "Project_Brief.pdf",
    val documentMeta: String = "4 pages • 1.8 MB • PDF",
    val deliveryStatus: DeliveryStatus = DeliveryStatus.DOUBLE_BLUE_TICK,
    val isPinned: Boolean = false,
    val isEdited: Boolean = false,
    val channelReactions: String = ""
)

data class WhatsAppStatusConfig(
    val statusType: StatusType = StatusType.TEXT,
    val userName: String = "My Status",
    val timestamp: String = "Today, 9:30 AM",
    val avatarUri: String? = null,
    val backgroundColorArgb: Long = 0xFF7C3AEDL,
    val fontStyle: StatusFontStyle = StatusFontStyle.BOLD_DISPLAY,
    val textContent: String = "Launching the new update today 🚀\nLet us know what you think!",
    val mediaUri: String? = null,
    val isVideoMedia: Boolean = false,
    val mediaCaption: String = "Behind the scenes ✨",
    val viewerCount: Int = 42,
    val showViewerSheet: Boolean = true,
    val viewers: List<StatusViewer> = listOf(
        StatusViewer(name = "Alex Morgan", viewedAt = "2 minutes ago"),
        StatusViewer(name = "Sara Khan", viewedAt = "8 minutes ago"),
        StatusViewer(name = "Zain Ali", viewedAt = "15 minutes ago")
    )
)

data class WhatsAppMockupState(
    val mode: WhatsAppMode = WhatsAppMode.INDIVIDUAL_CHAT,
    val themeMode: WhatsAppThemeMode = WhatsAppThemeMode.LIGHT,
    val wallpaperStyle: WallpaperStyle = WallpaperStyle.PATTERN,
    val solidWallpaperColorArgb: Long = 0xFFEFEAE2L,
    val customWallpaperUri: String? = null,
    val dateDividerText: String = "Today",
    val showEncryptionBanner: Boolean = false,
    val systemBar: SystemBarConfig = SystemBarConfig(),
    val header: WhatsAppHeaderConfig = WhatsAppPresets.headerFor(WhatsAppMode.INDIVIDUAL_CHAT),
    val groupMembers: List<GroupMember> = WhatsAppPresets.defaultGroupMembers(),
    val messages: List<WhatsAppMessageItem> = WhatsAppPresets.messagesFor(WhatsAppMode.INDIVIDUAL_CHAT),
    val status: WhatsAppStatusConfig = WhatsAppStatusConfig(),
    val exportFormat: ExportImageFormat = ExportImageFormat.PNG
)

object WhatsAppPresets {

    fun defaultGroupMembers(): List<GroupMember> = listOf(
        GroupMember(name = "Alex Morgan", colorArgb = 0xFF2563EBL),
        GroupMember(name = "Sara Khan", colorArgb = 0xFFE11D48L),
        GroupMember(name = "Zain Ali", colorArgb = 0xFF7C3AEDL)
    )

    fun headerFor(mode: WhatsAppMode): WhatsAppHeaderConfig = when (mode) {
        WhatsAppMode.INDIVIDUAL_CHAT -> WhatsAppHeaderConfig(
            title = "Alex Morgan",
            subtitle = "online",
            showVideoCall = true,
            showVoiceCall = true
        )
        WhatsAppMode.GROUP_CHAT -> WhatsAppHeaderConfig(
            title = "Design & Dev Squad",
            subtitle = "You, Alex, Sara, Zain",
            memberListSummary = "You, Alex, Sara, Zain",
            showVideoCall = true,
            showVoiceCall = true
        )
        WhatsAppMode.CHANNEL -> WhatsAppHeaderConfig(
            title = "Pocket Studio Official",
            subtitle = "1.4M followers",
            isVerifiedChannel = true,
            followerCountText = "1.4M followers",
            showVideoCall = false,
            showVoiceCall = false
        )
        WhatsAppMode.STATUS -> WhatsAppHeaderConfig(
            title = "My Status",
            subtitle = "Today, 9:30 AM",
            showVideoCall = false,
            showVoiceCall = false
        )
    }

    fun messagesFor(mode: WhatsAppMode): List<WhatsAppMessageItem> = when (mode) {
        WhatsAppMode.INDIVIDUAL_CHAT -> listOf(
            WhatsAppMessageItem(
                role = MessageRole.INCOMING,
                contentType = MessageContentType.TEXT,
                senderName = "Alex Morgan",
                text = "Hey! Did you finalize the new release build?",
                timestamp = "9:36 AM",
                isPinned = true
            ),
            WhatsAppMessageItem(
                role = MessageRole.OUTGOING,
                contentType = MessageContentType.TEXT,
                text = "Almost done! Adding the final UI polish right now.",
                timestamp = "9:37 AM",
                replyToSender = "Alex Morgan",
                replyToText = "Did you finalize the new release build?",
                deliveryStatus = DeliveryStatus.DOUBLE_BLUE_TICK,
                isEdited = true
            ),
            WhatsAppMessageItem(
                role = MessageRole.INCOMING,
                contentType = MessageContentType.VOICE_NOTE,
                senderName = "Alex Morgan",
                voiceDuration = "0:18",
                timestamp = "9:39 AM"
            ),
            WhatsAppMessageItem(
                role = MessageRole.OUTGOING,
                contentType = MessageContentType.DOCUMENT,
                documentName = "Release_Notes_v2.pdf",
                documentMeta = "3 pages • 1.2 MB • PDF",
                timestamp = "9:40 AM",
                deliveryStatus = DeliveryStatus.DOUBLE_GREY_TICK
            )
        )

        WhatsAppMode.GROUP_CHAT -> listOf(
            WhatsAppMessageItem(
                role = MessageRole.INCOMING,
                contentType = MessageContentType.TEXT,
                senderName = "Alex Morgan",
                senderColorArgb = 0xFF2563EBL,
                text = "Morning team! Drop your ETA for today's sprint.",
                timestamp = "9:30 AM",
                isPinned = true
            ),
            WhatsAppMessageItem(
                role = MessageRole.INCOMING,
                contentType = MessageContentType.TEXT,
                senderName = "Sara Khan",
                senderColorArgb = 0xFFE11D48L,
                text = "UI icons and dark mode palette are ready to review.",
                timestamp = "9:33 AM",
                replyToSender = "Alex Morgan",
                replyToText = "Drop your ETA for today's sprint."
            ),
            WhatsAppMessageItem(
                role = MessageRole.OUTGOING,
                contentType = MessageContentType.TEXT,
                text = "Awesome! Uploading APK build shortly.",
                timestamp = "9:35 AM",
                deliveryStatus = DeliveryStatus.DOUBLE_BLUE_TICK
            ),
            WhatsAppMessageItem(
                role = MessageRole.INCOMING,
                contentType = MessageContentType.VOICE_NOTE,
                senderName = "Zain Ali",
                senderColorArgb = 0xFF7C3AEDL,
                voiceDuration = "0:27",
                timestamp = "9:38 AM"
            )
        )

        WhatsAppMode.CHANNEL -> listOf(
            WhatsAppMessageItem(
                role = MessageRole.INCOMING,
                contentType = MessageContentType.TEXT,
                senderName = "Pocket Studio Official",
                text = "Big Update: Video, Image, Audio & Sticker Studios are now smoother and faster than ever! Tap to explore the latest toolkit.",
                timestamp = "9:15 AM",
                isPinned = true,
                channelReactions = "🔥 4.2K   ❤️ 1.8K   👍 950"
            ),
            WhatsAppMessageItem(
                role = MessageRole.INCOMING,
                contentType = MessageContentType.DOCUMENT,
                senderName = "Pocket Studio Official",
                documentName = "PocketStudio_Release_2026.pdf",
                documentMeta = "6 pages • 2.4 MB • PDF",
                text = "Full changelog and creator shortcuts attached below:",
                timestamp = "9:38 AM",
                channelReactions = "👍 1.1K   🚀 640"
            )
        )

        WhatsAppMode.STATUS -> emptyList()
    }

    fun resolvedWallpaperColor(state: WhatsAppMockupState): Long {
        return when (state.wallpaperStyle) {
            WallpaperStyle.PATTERN -> if (state.themeMode == WhatsAppThemeMode.DARK) 0xFF0B141AL else 0xFFEFEAE2L
            WallpaperStyle.SOLID -> state.solidWallpaperColorArgb
            WallpaperStyle.CUSTOM_IMAGE -> if (state.themeMode == WhatsAppThemeMode.DARK) 0xFF0B141AL else 0xFFEFEAE2L
        }
    }

    fun effectiveHeaderSubtitle(state: WhatsAppMockupState): String {
        return when (state.mode) {
            WhatsAppMode.CHANNEL -> state.header.followerCountText.ifBlank { state.header.subtitle }
            WhatsAppMode.GROUP_CHAT -> {
                if (state.header.subtitle.isNotBlank() && state.header.subtitle != "online") {
                    state.header.subtitle
                } else {
                    val memberNames = state.groupMembers.joinToString(", ") { it.name }
                    if (memberNames.isNotBlank()) "You, $memberNames" else state.header.memberListSummary
                }
            }
            else -> state.header.subtitle
        }
    }
}

