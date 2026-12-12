package com.mediaflow.downloader

import com.mediaflow.downloader.util.image.ColorPaletteItem
import com.mediaflow.downloader.util.image.ImageCropPreset
import com.mediaflow.downloader.util.image.ResizePreset
import com.mediaflow.downloader.util.image.SupportedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageToolsTest {

    @Test
    fun testSupportedImageFormats() {
        assertEquals("image/jpeg", SupportedImageFormat.JPG.mimeType)
        assertEquals("image/png", SupportedImageFormat.PNG.mimeType)
        assertEquals("image/webp", SupportedImageFormat.WEBP.mimeType)
        assertEquals("image/bmp", SupportedImageFormat.BMP.mimeType)
        assertEquals("image/svg+xml", SupportedImageFormat.SVG.mimeType)
        assertEquals("application/pdf", SupportedImageFormat.PDF.mimeType)
    }

    @Test
    fun testResizePresets() {
        assertEquals(1280, ResizePreset.HD_720P.width)
        assertEquals(720, ResizePreset.HD_720P.height)
        assertEquals(1920, ResizePreset.FHD_1080P.width)
        assertEquals(1080, ResizePreset.FHD_1080P.height)
        assertEquals(3840, ResizePreset.UHD_4K.width)
        assertEquals(2160, ResizePreset.UHD_4K.height)
        assertEquals(512, ResizePreset.AVATAR_512.width)
        assertEquals(1080, ResizePreset.INSTA_SQUARE.width)
        assertEquals(1080, ResizePreset.INSTA_STORY.width)
        assertEquals(1920, ResizePreset.INSTA_STORY.height)
    }

    @Test
    fun testColorPaletteItemFormatting() {
        val color = ColorPaletteItem(
            colorInt = -16777216, // Black
            hexCode = "#000000",
            percentage = 45.5f
        )
        assertEquals("#000000", color.hexCode)
        assertEquals(45.5f, color.percentage, 0.01f)
    }

    @Test
    fun testDHashHammingDistance() {
        val hash1 = 0b1010101010101010L
        val hash2 = 0b1010101010101011L // 1 bit difference
        val distance = java.lang.Long.bitCount(hash1 xor hash2)
        assertEquals(1, distance)

        val similarity = (((64 - distance).toFloat() / 64f) * 100f).toInt()
        assertTrue(similarity >= 98)
    }

    @Test
    fun testAspectRatioPreservationCalculation() {
        val origW = 4000
        val origH = 3000
        val ratio = origW.toFloat() / origH.toFloat() // 1.3333

        val targetW = 1920
        val computedH = (targetW / ratio).toInt()
        assertEquals(1440, computedH)
    }

    @Test
    fun testImageCropPresets() {
        assertEquals(1, ImageCropPreset.SQUARE_1_1.aspectX)
        assertEquals(1, ImageCropPreset.SQUARE_1_1.aspectY)
        assertEquals(16, ImageCropPreset.LANDSCAPE_16_9.aspectX)
        assertEquals(9, ImageCropPreset.LANDSCAPE_16_9.aspectY)
        assertEquals(0, ImageCropPreset.CENTER_80.aspectX)
    }
}

