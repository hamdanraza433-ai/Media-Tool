package com.mediaflow.downloader

import com.mediaflow.downloader.util.whatsapp.*
import org.junit.Assert.*
import org.junit.Test

class WhatsAppMockupTest {

    @Test
    fun testModePresetsAndHeaders() {
        val chatHeader = WhatsAppPresets.headerFor(WhatsAppMode.INDIVIDUAL_CHAT)
        assertEquals("online", chatHeader.subtitle)
        assertTrue(chatHeader.showVideoCall)
        assertTrue(WhatsAppPresets.messagesFor(WhatsAppMode.INDIVIDUAL_CHAT).isNotEmpty())

        val groupHeader = WhatsAppPresets.headerFor(WhatsAppMode.GROUP_CHAT)
        assertTrue(groupHeader.memberListSummary.contains("You"))
        val groupMessages = WhatsAppPresets.messagesFor(WhatsAppMode.GROUP_CHAT)
        val distinctColors = groupMessages.filter { it.role == MessageRole.INCOMING }.map { it.senderColorArgb }.distinct()
        assertTrue(distinctColors.size >= 2)

        val channelHeader = WhatsAppPresets.headerFor(WhatsAppMode.CHANNEL)
        assertTrue(channelHeader.isVerifiedChannel)
        assertFalse(channelHeader.showVideoCall)
        assertTrue(channelHeader.followerCountText.contains("followers"))

        assertTrue(WhatsAppPresets.messagesFor(WhatsAppMode.STATUS).isEmpty())
    }

    @Test
    fun testWallpaperAndSubtitleResolution() {
        val lightState = WhatsAppMockupState(themeMode = WhatsAppThemeMode.LIGHT, wallpaperStyle = WallpaperStyle.PATTERN)
        val darkState = WhatsAppMockupState(themeMode = WhatsAppThemeMode.DARK, wallpaperStyle = WallpaperStyle.PATTERN)
        assertEquals(0xFFEFEAE2L, WhatsAppPresets.resolvedWallpaperColor(lightState))
        assertEquals(0xFF0B141AL, WhatsAppPresets.resolvedWallpaperColor(darkState))

        val solidState = lightState.copy(wallpaperStyle = WallpaperStyle.SOLID, solidWallpaperColorArgb = 0xFFD9FDD3L)
        assertEquals(0xFFD9FDD3L, WhatsAppPresets.resolvedWallpaperColor(solidState))

        val channelState = WhatsAppMockupState(
            mode = WhatsAppMode.CHANNEL,
            header = WhatsAppPresets.headerFor(WhatsAppMode.CHANNEL).copy(followerCountText = "2.5M followers")
        )
        assertEquals("2.5M followers", WhatsAppPresets.effectiveHeaderSubtitle(channelState))
    }

    @Test
    fun testExportFormatsAndRendererConstants() {
        assertEquals("png", ExportImageFormat.PNG.extension)
        assertEquals("image/png", ExportImageFormat.PNG.mimeType)
        assertEquals("jpg", ExportImageFormat.JPG.extension)
        assertEquals("image/jpeg", ExportImageFormat.JPG.mimeType)

        assertEquals(1080, WhatsAppMockupRenderer.EXPORT_WIDTH)
        assertEquals(2160, WhatsAppMockupRenderer.EXPORT_HEIGHT)
        assertTrue(WhatsAppPalettes.senderColors.size >= 5)
        assertTrue(WhatsAppPalettes.statusBackgrounds.size >= 5)
        assertTrue(WhatsAppPalettes.defaultWaveform.all { it in 0f..1f })
    }
}

