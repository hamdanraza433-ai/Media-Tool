package com.mediaflow.downloader

import com.mediaflow.downloader.util.FormatUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatUtilsTest {

    @Test
    fun testFormatFileSize() {
        assertEquals("Unknown size", FormatUtils.formatFileSize(0L))
        assertEquals("500.0 B", FormatUtils.formatFileSize(500L))
        assertEquals("1.0 KB", FormatUtils.formatFileSize(1024L))
        assertEquals("1.5 MB", FormatUtils.formatFileSize(1572864L))
        assertEquals("1.0 GB", FormatUtils.formatFileSize(1073741824L))
    }

    @Test
    fun testFormatDuration() {
        assertEquals("", FormatUtils.formatDuration(0L))
        assertEquals("00:45", FormatUtils.formatDuration(45L))
        assertEquals("03:25", FormatUtils.formatDuration(205L))
        assertEquals("1:15:30", FormatUtils.formatDuration(4530L))
    }

    @Test
    fun testFormatSpeed() {
        assertEquals("", FormatSpeedWrapper(0L))
        assertTrue(FormatUtils.formatSpeed(1048576L).contains("MB/s") || FormatUtils.formatSpeed(1048576L).contains("1.0"))
    }

    private fun FormatSpeedWrapper(speed: Long): String {
        return FormatUtils.formatSpeed(speed)
    }
}
