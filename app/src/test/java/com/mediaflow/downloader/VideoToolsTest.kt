package com.mediaflow.downloader

import com.mediaflow.downloader.util.FormatUtils
import com.mediaflow.downloader.util.video.*
import org.junit.Assert.*
import org.junit.Test

class VideoToolsTest {

    @Test
    fun testSrtToVttConversion() {
        val srt = """
            1
            00:00:01,234 --> 00:00:04,567
            Hello World!
            
            2
            00:00:05,000 --> 00:00:08,000
            Testing video tools.
        """.trimIndent()

        val vtt = SubtitleTools.convertSrtToVtt(srt)
        assertTrue(vtt.startsWith("WEBVTT"))
        assertTrue(vtt.contains("00:00:01.234 --> 00:00:04.567"))
        assertTrue(vtt.contains("00:00:05.000 --> 00:00:08.000"))
        assertTrue(vtt.contains("Hello World!"))
    }

    @Test
    fun testVttToSrtConversion() {
        val vtt = """
            WEBVTT

            00:00:02.100 --> 00:00:05.400
            First subtitle line.

            00:00:06.000 --> 00:00:09.500
            Second subtitle line.
        """.trimIndent()

        val srt = SubtitleTools.convertVttToSrt(vtt)
        assertFalse(srt.contains("WEBVTT"))
        assertTrue(srt.contains("00:00:02,100 --> 00:00:05,400"))
        assertTrue(srt.contains("00:00:06,000 --> 00:00:09,500"))
        assertTrue(srt.contains("First subtitle line."))
    }

    @Test
    fun testSubtitleSynchronization() {
        val srt = """
            1
            00:00:02,000 --> 00:00:04,000
            Delayed subtitle
        """.trimIndent()

        // Shift by +1500 ms (1.5 seconds)
        val shiftedForward = SubtitleTools.synchronizeSubtitles(srt, 1500L)
        assertTrue(shiftedForward.contains("00:00:03,500 --> 00:00:05,500"))

        // Shift by -1000 ms (1 second earlier)
        val shiftedBack = SubtitleTools.synchronizeSubtitles(srt, -1000L)
        assertTrue(shiftedBack.contains("00:00:01,000 --> 00:00:03,000"))
    }

    @Test
    fun testCompressionPresets() {
        assertTrue(CompressionPreset.LOW.crf < CompressionPreset.BALANCED.crf)
        assertTrue(CompressionPreset.BALANCED.crf < CompressionPreset.HIGH.crf)
        assertTrue(CompressionPreset.HIGH.crf < CompressionPreset.MAXIMUM.crf)
    }

    @Test
    fun testSupportedVideoFormats() {
        assertEquals("mp4", SupportedVideoFormat.MP4.extension)
        assertEquals("video/mp4", SupportedVideoFormat.MP4.mimeType)

        assertEquals("mkv", SupportedVideoFormat.MKV.extension)
        assertEquals("video/x-matroska", SupportedVideoFormat.MKV.mimeType)

        assertEquals("webm", SupportedVideoFormat.WEBM.extension)
        assertEquals("video/webm", SupportedVideoFormat.WEBM.mimeType)
    }

    @Test
    fun testVideoSpeedPresets() {
        assertEquals(0.25f, VideoSpeedPreset.VERY_SLOW.multiplier, 0.001f)
        assertEquals(0.5f, VideoSpeedPreset.SLOW.multiplier, 0.001f)
        assertEquals(1.0f, VideoSpeedPreset.NORMAL.multiplier, 0.001f)
        assertEquals(2.0f, VideoSpeedPreset.DOUBLE.multiplier, 0.001f)
        assertEquals(4.0f, VideoSpeedPreset.QUAD.multiplier, 0.001f)
    }

    @Test
    fun testFormatDurationMs() {
        assertEquals("00:00", FormatUtils.formatDurationMs(0L))
        assertEquals("00:45", FormatUtils.formatDurationMs(45_000L))
        assertEquals("03:25", FormatUtils.formatDurationMs(205_000L))
        assertEquals("1:15:30", FormatUtils.formatDurationMs(4_530_000L))
    }

    @Test
    fun testSupportedCodecsAndFormats() {
        assertTrue(VideoCodec.H264.isSupported)
        assertTrue(VideoCodec.MPEG4.isSupported)
        assertTrue(VideoCodec.COPY.isSupported)
        assertFalse(VideoCodec.H265.isSupported)
        assertFalse(VideoCodec.VP9.isSupported)
        assertFalse(VideoCodec.VP8.isSupported)

        assertTrue(SupportedVideoFormat.MP4.isSupported)
        assertTrue(SupportedVideoFormat.MKV.isSupported)
        assertFalse(SupportedVideoFormat.WEBM.isSupported)
    }

    @Test
    fun testVideoMetadataDisplayDimensionsAndAudio() {
        val portraitRotated = VideoMetadataDetails(
            fileName = "clip.mp4",
            filePath = "content://media/1",
            fileSizeBytes = 1024L,
            fileSizeFormatted = "1.0 KB",
            durationMs = 10_000L,
            durationFormatted = "00:10",
            width = 1920,
            height = 1080,
            resolutionLabel = "1080p",
            rotationDegrees = 90,
            frameRate = 30f,
            videoBitrateBps = 2_000_000L,
            videoCodec = "H.264 (AVC)",
            audioCodec = "Unknown",
            audioChannels = 0,
            audioSampleRateHz = 0,
            audioBitrateBps = 0L,
            subtitleTracksCount = 0,
            mimeType = "video/mp4"
        )
        assertEquals(1080, portraitRotated.displayWidth)
        assertEquals(1920, portraitRotated.displayHeight)
        assertFalse(portraitRotated.hasAudio)
    }
}

