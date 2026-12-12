package com.mediaflow.downloader

import com.mediaflow.downloader.util.x.*
import org.junit.Assert.*
import org.junit.Test

class XMockupTest {

    @Test
    fun testXModesAndDefaultPosts() {
        assertTrue(XPresets.postsFor(XMode.SINGLE_POST).any { it.showDetailMetrics })
        assertTrue(XPresets.postsFor(XMode.THREAD).size >= 3)
        assertTrue(XPresets.postsFor(XMode.PROFILE_FEED).size >= 2)
        assertTrue(XPresets.postsFor(XMode.REPLY_QUOTE).any { it.quotedPost != null })
    }

    @Test
    fun testXThemesBadgesAndEntityHighlighting() {
        assertEquals(0xFFFFFFFFL, XThemeMode.LIGHT.backgroundArgb)
        assertEquals(0xFF15202BL, XThemeMode.DIM.backgroundArgb)
        assertEquals(0xFF000000L, XThemeMode.LIGHTS_OUT.backgroundArgb)

        assertEquals(0xFF1D9BF0L, XVerificationType.BLUE.badgeColorArgb)
        assertEquals(0xFFE2B719L, XVerificationType.GOLD.badgeColorArgb)
        assertEquals(0xFF829AABL, XVerificationType.GREY.badgeColorArgb)

        assertEquals("@user", XPresets.normalizeHandle(""))
        assertEquals("@alex", XPresets.normalizeHandle("alex"))
        assertEquals("@alex", XPresets.normalizeHandle("@alex"))

        val matches = XAccentPalettes.entityRegex
            .findAll("Hello @mediaflow check #AndroidDev at https://mediaflow.app")
            .map { it.value }
            .toList()
        assertEquals(listOf("@mediaflow", "#AndroidDev", "https://mediaflow.app"), matches)
    }

    @Test
    fun testXExportFormatsAndBounds() {
        assertEquals("png", XExportFormat.PNG.extension)
        assertEquals("image/png", XExportFormat.PNG.mimeType)
        assertEquals("jpg", XExportFormat.JPG.extension)
        assertEquals("image/jpeg", XExportFormat.JPG.mimeType)
        assertEquals(1080, XMockupRenderer.EXPORT_WIDTH)
        assertTrue(XMockupRenderer.MAX_EXPORT_HEIGHT >= XMockupRenderer.MIN_EXPORT_HEIGHT)
    }
}

