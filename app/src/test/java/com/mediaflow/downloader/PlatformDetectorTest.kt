package com.mediaflow.downloader

import com.mediaflow.downloader.data.model.Platform
import com.mediaflow.downloader.domain.detector.DefaultPlatformDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PlatformDetectorTest {

    private lateinit var detector: DefaultPlatformDetector

    @Before
    fun setUp() {
        detector = DefaultPlatformDetector()
    }

    @Test
    fun testEmptyOrInvalidUrls() {
        val emptyResult = detector.detect("")
        assertFalse(emptyResult.isValid)
        assertNotNull(emptyResult.errorMessage)

        val spacesResult = detector.detect("   ")
        assertFalse(spacesResult.isValid)
    }

    @Test
    fun testYouTubeDetection() {
        val watchUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
        val result1 = detector.detect(watchUrl)
        assertTrue(result1.isValid)
        assertEquals(Platform.YOUTUBE, result1.platform)
        assertEquals("dQw4w9WgXcQ", result1.mediaId)

        val shortUrl = "https://youtu.be/dQw4w9WgXcQ?si=abcdef123"
        val result2 = detector.detect(shortUrl)
        assertTrue(result2.isValid)
        assertEquals(Platform.YOUTUBE, result2.platform)
        assertEquals("dQw4w9WgXcQ", result2.mediaId)

        val shortsUrl = "https://www.youtube.com/shorts/dQw4w9WgXcQ"
        val result3 = detector.detect(shortsUrl)
        assertTrue(result3.isValid)
        assertEquals(Platform.YOUTUBE, result3.platform)
        assertEquals("dQw4w9WgXcQ", result3.mediaId)
    }

    @Test
    fun testTwitterDetection() {
        val twitterUrl = "https://twitter.com/jack/status/20"
        val result1 = detector.detect(twitterUrl)
        assertTrue(result1.isValid)
        assertEquals(Platform.TWITTER, result1.platform)
        assertEquals("20", result1.mediaId)

        val xUrl = "https://x.com/Android/status/18382348234923"
        val result2 = detector.detect(xUrl)
        assertTrue(result2.isValid)
        assertEquals(Platform.TWITTER, result2.platform)
        assertEquals("18382348234923", result2.mediaId)
    }

    @Test
    fun testTikTokDetection() {
        val tikTokUrl = "https://www.tiktok.com/@creator/video/7123456789012345678"
        val result1 = detector.detect(tikTokUrl)
        assertTrue(result1.isValid)
        assertEquals(Platform.TIKTOK, result1.platform)

        val shortTikTok = "https://vm.tiktok.com/ZM8xABCDE/"
        val result2 = detector.detect(shortTikTok)
        assertTrue(result2.isValid)
        assertEquals(Platform.TIKTOK, result2.platform)
    }

    @Test
    fun testInstagramDetection() {
        val reelUrl = "https://www.instagram.com/reel/C1234567890/?igshid=abc"
        val result1 = detector.detect(reelUrl)
        assertTrue(result1.isValid)
        assertEquals(Platform.INSTAGRAM, result1.platform)
        assertEquals("C1234567890", result1.mediaId)

        val postUrl = "https://www.instagram.com/p/B9876543210/"
        val result2 = detector.detect(postUrl)
        assertTrue(result2.isValid)
        assertEquals(Platform.INSTAGRAM, result2.platform)
        assertEquals("B9876543210", result2.mediaId)

        val usernamePrefixed = "https://www.instagram.com/natgeo/p/B9876543210/"
        val result3 = detector.detect(usernamePrefixed)
        assertTrue(result3.isValid)
        assertEquals("B9876543210", result3.mediaId)

        val opaqueShare = "https://www.instagram.com/share/BAHV8xYzAbC/?igsh=tracking"
        val result4 = detector.detect(opaqueShare)
        assertTrue(result4.isValid)
        assertEquals(Platform.INSTAGRAM, result4.platform)
        assertEquals("BAHV8xYzAbC", result4.mediaId)
    }

    @Test
    fun testRedditDetection() {
        val redditUrl = "https://www.reddit.com/r/technology/comments/123456/sample_post/"
        val result = detector.detect(redditUrl)
        assertTrue(result.isValid)
        assertEquals(Platform.REDDIT, result.platform)
    }

    @Test
    fun testPinterestDetection() {
        val pinUrl = "https://www.pinterest.com/pin/123456789012345678/"
        val result1 = detector.detect(pinUrl)
        assertTrue(result1.isValid)
        assertEquals(Platform.PINTEREST, result1.platform)

        val shortPin = "https://pin.it/abc1234"
        val result2 = detector.detect(shortPin)
        assertTrue(result2.isValid)
        assertEquals(Platform.PINTEREST, result2.platform)
    }

    @Test
    fun testFacebookDetection() {
        val fbUrl = "https://www.facebook.com/watch/?v=1234567890"
        val result1 = detector.detect(fbUrl)
        assertTrue(result1.isValid)
        assertEquals(Platform.FACEBOOK, result1.platform)

        val fbWatch = "https://fb.watch/sampleId/"
        val result2 = detector.detect(fbWatch)
        assertTrue(result2.isValid)
        assertEquals(Platform.FACEBOOK, result2.platform)
    }

    @Test
    fun testGenericDirectUrl() {
        val directUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"
        val result = detector.detect(directUrl)
        assertTrue(result.isValid)
        assertEquals(Platform.GENERIC, result.platform)
    }

    @Test
    fun testUrlNormalizationTrackingParamsRemoved() {
        val dirtyUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ&utm_source=share&si=123456"
        val normalized = detector.normalize(dirtyUrl)
        assertFalse(normalized.contains("utm_source"))
        assertFalse(normalized.contains("si="))
        assertTrue(normalized.contains("v=dQw4w9WgXcQ"))
    }
}
