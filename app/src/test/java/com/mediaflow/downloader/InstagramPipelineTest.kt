package com.mediaflow.downloader

import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.platform.instagram.DownloadOptionBuilder
import com.mediaflow.downloader.platform.instagram.InstagramContentType
import com.mediaflow.downloader.platform.instagram.InstagramException
import com.mediaflow.downloader.platform.instagram.InstagramMediaInfo
import com.mediaflow.downloader.platform.instagram.InstagramStreamResolver
import com.mediaflow.downloader.platform.instagram.InstagramUrlHandler
import com.mediaflow.downloader.platform.instagram.InstagramVideoStream
import com.mediaflow.downloader.util.MediaValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class InstagramPipelineTest {

    @Test
    fun testUrlNormalizationAndTrackingRemoval() {
        val dirtyReel = "https://www.instagram.com/reel/C9mUjY_sZ6G/?utm_source=ig_web_copy_link&igsh=MzRlODBiNWFlZA=="
        val normalized = InstagramUrlHandler.normalizeUrl(dirtyReel)
        assertFalse(normalized.contains("utm_source"))
        assertFalse(normalized.contains("igsh"))
        assertTrue(normalized.contains("/reel/C9mUjY_sZ6G/"))

        val dirtyPost = "instagram.com/p/aye83DjauH?igshid=12345&fbclid=abcd"
        val normalizedPost = InstagramUrlHandler.normalizeUrl(dirtyPost)
        assertTrue(normalizedPost.startsWith("https://www.instagram.com/p/aye83DjauH/"))
        assertFalse(normalizedPost.contains("igshid"))
        assertFalse(normalizedPost.contains("fbclid"))
    }

    @Test
    fun testShortcodeAndContentTypeDetection() {
        // Reel
        val reelUrl = "https://www.instagram.com/reel/C1234567890/"
        assertEquals("C1234567890", InstagramUrlHandler.extractShortcode(reelUrl))
        assertEquals(InstagramContentType.REEL, InstagramUrlHandler.detectContentType(reelUrl))

        // Share Reel
        val shareReel = "https://www.instagram.com/share/reel/C9mUjY_sZ6G/"
        assertEquals("C9mUjY_sZ6G", InstagramUrlHandler.extractShortcode(shareReel))
        assertEquals(InstagramContentType.REEL, InstagramUrlHandler.detectContentType(shareReel))

        // Post / Photo
        val postUrl = "https://www.instagram.com/p/aye83DjauH/"
        assertEquals("aye83DjauH", InstagramUrlHandler.extractShortcode(postUrl))
        assertEquals(InstagramContentType.POST, InstagramUrlHandler.detectContentType(postUrl))

        // Story
        val storyUrl = "https://www.instagram.com/stories/natgeo/3182736452819203/"
        val storyInfo = InstagramUrlHandler.extractStoryInfo(storyUrl)
        assertNotNull(storyInfo)
        assertEquals("natgeo", storyInfo?.username)
        assertEquals("3182736452819203", storyInfo?.storyId)
        assertEquals(InstagramContentType.STORY, InstagramUrlHandler.detectContentType(storyUrl))
    }

    @Test
    fun testModernInstagramLinkVariants() {
        val reel = "https://www.instagram.com/reels/ABC123_-/?igsh=tracking"
        assertEquals("ABC123_-", InstagramUrlHandler.extractShortcode(reel))
        assertEquals(InstagramContentType.REEL, InstagramUrlHandler.detectContentType(reel))

        val shareReel = "https://www.instagram.com/share/reel/SHARE123/?utm_source=chat"
        assertEquals("SHARE123", InstagramUrlHandler.extractShortcode(shareReel))

        val sharePost = "https://www.instagram.com/share/p/POST123/?igshid=tracking"
        assertEquals("POST123", InstagramUrlHandler.extractShortcode(sharePost))

        val tv = "https://www.instagram.com/tv/TV123/"
        assertEquals("TV123", InstagramUrlHandler.extractShortcode(tv))

        val usernamePrefixed = "https://www.instagram.com/natgeo/p/POST456/?igsh=tracking"
        assertEquals("POST456", InstagramUrlHandler.extractShortcode(usernamePrefixed))

        val opaqueShare = "https://www.instagram.com/share/BAHV8xYzAbC/?igsh=tracking"
        assertEquals("BAHV8xYzAbC", InstagramUrlHandler.extractShortcode(opaqueShare))
        assertTrue(InstagramUrlHandler.isShareLink(opaqueShare))

        val shortShare = "https://www.instagram.com/s/aGlnaGxpZ2h0OjE3/?utm_source=copy"
        assertEquals("aGlnaGxpZ2h0OjE3", InstagramUrlHandler.extractShortcode(shortShare))
        assertTrue(InstagramUrlHandler.isShareLink(shortShare))

        val prose = "Check this reel: https://www.instagram.com/reel/LINK123/?igsh=abc #reel"
        assertEquals("https://www.instagram.com/reel/LINK123/", InstagramUrlHandler.extractUrlFromText(prose))

        assertEquals("XYZ123", InstagramUrlHandler.extractShortcode("instagram.com/reel/XYZ123/?igsh=1"))
        assertFalse(InstagramUrlHandler.isShareLink("https://www.instagram.com/reel/XYZ123/"))
        assertFalse(InstagramUrlHandler.canHandle("https://instagram.com.example.com/reel/FAKE123/"))
    }

    @Test
    fun testShortcodeToMediaId() {
        val sc = "C9mUjY_sZ6G"
        val mediaId = InstagramUrlHandler.shortcodeToMediaId(sc)
        assertEquals("3415507760357416582", mediaId)
    }

    @Test
    fun testDesktopHtmlParsingWithMultipleVideoVersions() {
        // Sample HTML snippet mimicking Instagram's RelayPrefetchedStreamCache payload
        val sampleHtml = """
            <!DOCTYPE html>
            <html>
            <head>
              <meta property="og:title" content="Creator on Instagram: &quot;Awesome view from the peak!&quot;" />
              <meta property="og:description" content="100 likes: &quot;Awesome view from the peak!&quot;" />
            </head>
            <body>
              <script type="application/json">
              {
                "user": {"username": "mountain_climber"},
                "caption": {"text": "Awesome view from the peak!\n#mountains"},
                "video_versions": [
                  {"type": 101, "width": 1080, "height": 1920, "url": "https://instagram.fcdn.net/v/sample_1080p.mp4"},
                  {"type": 102, "width": 720, "height": 1280, "url": "https://instagram.fcdn.net/v/sample_720p.mp4"}
                ],
                "image_versions2": {
                  "candidates": [
                    {"width": 1080, "height": 1920, "url": "https://instagram.fcdn.net/v/sample_cover.jpg"}
                  ]
                }
              }
              </script>
            </body>
            </html>
        """.trimIndent()

        val mediaInfo = InstagramStreamResolver.parseDesktopHtml(sampleHtml, "https://www.instagram.com/reel/sample/", "sample")
        assertEquals("mountain_climber", mediaInfo.author)
        assertEquals("Awesome view from the peak! #mountains", mediaInfo.title)
        assertEquals(2, mediaInfo.videoStreams.size)
        assertEquals(1, mediaInfo.imageStreams.size)

        val firstVid = mediaInfo.videoStreams[0]
        assertEquals(1080, firstVid.width)
        assertEquals(1920, firstVid.height)
        assertTrue(firstVid.qualityLabel.contains("1080p"))

        val secondVid = mediaInfo.videoStreams[1]
        assertEquals(720, secondVid.width)
        assertEquals(1280, secondVid.height)
        assertTrue(secondVid.qualityLabel.contains("720p"))

        // Build Download Options
        val options = DownloadOptionBuilder.buildOptions(mediaInfo)
        assertTrue("Must include MP4 video options", options.any { it.container == "mp4" && it.mediaType == MediaType.VIDEO })
        assertTrue("Must include MKV video option", options.any { it.container == "mkv" && it.mediaType == MediaType.VIDEO })
        assertTrue("Must include M4A audio demux option", options.any { it.container == "m4a" && it.mediaType == MediaType.AUDIO })
        assertTrue("Must include WAV studio PCM audio option", options.any { it.container == "wav" && it.mediaType == MediaType.AUDIO })
    }

    @Test
    fun testCarouselExtraction() {
        val carouselHtml = """
            <!DOCTYPE html>
            <html>
            <body>
              <script type="application/json">
              {
                "user": {"username": "travel_photographer"},
                "caption": {"text": "Travel dump #vacation"},
                "edge_sidecar_to_children": {
                  "edges": [
                    {"node": {"is_video": false, "display_url": "https://instagram.fcdn.net/v/item1.jpg", "dimensions": {"width": 1080, "height": 1350}}},
                    {"node": {"is_video": true, "video_url": "https://instagram.fcdn.net/v/item2.mp4", "display_url": "https://instagram.fcdn.net/v/item2_thumb.jpg", "dimensions": {"width": 1080, "height": 1920}}},
                    {"node": {"is_video": false, "display_url": "https://instagram.fcdn.net/v/item3.jpg", "dimensions": {"width": 1080, "height": 1080}}}
                  ]
                }
              }
              </script>
            </body>
            </html>
        """.trimIndent()

        val info = InstagramStreamResolver.parseDesktopHtml(carouselHtml, "https://www.instagram.com/p/carousel123/", "carousel123")
        assertEquals(InstagramContentType.CAROUSEL, info.contentType)
        assertTrue(info.isCarousel)
        assertEquals(3, info.carouselItems.size)

        assertEquals(1, info.carouselItems[0].index)
        assertFalse(info.carouselItems[0].isVideo)
        assertEquals("jpg", info.carouselItems[0].container)

        assertEquals(2, info.carouselItems[1].index)
        assertTrue(info.carouselItems[1].isVideo)
        assertEquals("mp4", info.carouselItems[1].container)

        assertEquals(3, info.carouselItems[2].index)
        assertFalse(info.carouselItems[2].isVideo)

        val options = DownloadOptionBuilder.buildOptions(info)
        assertTrue("Must have photo and video items", options.size >= 3)
        assertTrue("Must allow PNG conversion for photo items", options.any { it.container == "png" })
    }

    @Test(expected = InstagramException.ContentUnavailable::class)
    fun testContentUnavailableExceptionOnDeletedPost() {
        val errorHtml = """
            <!DOCTYPE html>
            <html>
            <body>
              <div id="pageID">httpErrorPage</div>
              <h2>Sorry, this page isn't available.</h2>
            </body>
            </html>
        """.trimIndent()

        InstagramStreamResolver.parseDesktopHtml(errorHtml, "https://www.instagram.com/p/deleted123/", "deleted123")
    }

    @Test(expected = InstagramException.PrivateContent::class)
    fun testPrivateAccountException() {
        val privateHtml = """
            <!DOCTYPE html>
            <html>
            <body>
              <h2>This Account is Private</h2>
              <p>Already follow this user? Log in to see their photos and videos.</p>
            </body>
            </html>
        """.trimIndent()

        InstagramStreamResolver.parseDesktopHtml(privateHtml, "https://www.instagram.com/p/private123/", "private123")
    }

    @Test
    fun testMediaValidatorForMp4AndWav() {
        val tempMp4 = File.createTempFile("test_valid", ".mp4")
        try {
            // Write 32 bytes with 'ftyp' at offset 4
            val mp4Bytes = ByteArray(1024)
            mp4Bytes[4] = 'f'.code.toByte()
            mp4Bytes[5] = 't'.code.toByte()
            mp4Bytes[6] = 'y'.code.toByte()
            mp4Bytes[7] = 'p'.code.toByte()
            tempMp4.writeBytes(mp4Bytes)

            val result = MediaValidator.validateMediaFile(tempMp4, "mp4")
            assertTrue("Valid MP4 ftyp header must pass validation", result.isSuccess)
        } finally {
            tempMp4.delete()
        }

        val tempWav = File.createTempFile("test_valid", ".wav")
        try {
            val wavBytes = ByteArray(1024)
            wavBytes[0] = 'R'.code.toByte()
            wavBytes[1] = 'I'.code.toByte()
            wavBytes[2] = 'F'.code.toByte()
            wavBytes[3] = 'F'.code.toByte()
            wavBytes[8] = 'W'.code.toByte()
            wavBytes[9] = 'A'.code.toByte()
            wavBytes[10] = 'V'.code.toByte()
            wavBytes[11] = 'E'.code.toByte()
            tempWav.writeBytes(wavBytes)

            val result = MediaValidator.validateMediaFile(tempWav, "wav")
            assertTrue("Valid RIFF WAVE header must pass validation", result.isSuccess)
        } finally {
            tempWav.delete()
        }
    }

    @Test
    fun testPolarisGraphQlParsingIgnoresTimelineLeakAndExtractsDuration() {
        val gqlPayload = """
            {
              "data": {
                "xig_polaris_media": {
                  "__typename": "XIGPolarisVideoMedia",
                  "pk": "3968359196587835303",
                  "code": "DcScan9xb-n",
                  "if_not_gated_logged_out": {
                    "user": {
                      "username": "creator_main",
                      "polaris_ordered_timeline_connection": {
                        "edges": [
                          {
                            "node": {
                              "__typename": "XIGPolarisVideoMedia",
                              "video_versions": [{"type": 101, "url": "https://cdn.example.com/unrelated_post.mp4"}]
                            }
                          }
                        ]
                      }
                    },
                    "product_type": "clips",
                    "original_width": 1080,
                    "original_height": 1920,
                    "caption": {"text": "Main reel caption #test"},
                    "video_dash_manifest": "<MPD mediaPresentationDuration=\"PT10.566667S\"></MPD>",
                    "video_versions": [
                      {"type": 101, "url": "https://cdn.example.com/main_reel_1080.mp4"},
                      {"type": 102, "url": "https://cdn.example.com/main_reel_low.mp4"}
                    ],
                    "image_versions2": {
                      "candidates": [
                        {"width": 1080, "height": 1920, "url": "https://cdn.example.com/main_cover.jpg"}
                      ]
                    }
                  }
                }
              }
            }
        """.trimIndent()

        val parsed = InstagramStreamResolver.parsePolarisGraphQlResponse(
            gqlPayload,
            "https://www.instagram.com/reel/DcScan9xb-n/",
            "DcScan9xb-n"
        )
        assertEquals("creator_main", parsed.author)
        assertEquals(InstagramContentType.REEL, parsed.contentType)
        assertEquals(10L, parsed.durationSeconds)
        assertEquals(2, parsed.videoStreams.size)
        assertFalse(parsed.videoStreams.any { it.url.contains("unrelated_post") })
        assertEquals("https://cdn.example.com/main_reel_1080.mp4", parsed.videoStreams[0].url)
        assertEquals(1080, parsed.videoStreams[0].width)
        assertEquals(1920, parsed.videoStreams[0].height)
    }

    @Test
    fun testPlatformDetectorExtractsUrlFromShareProse() {
        val detector = com.mediaflow.downloader.domain.detector.DefaultPlatformDetector()
        val detection = detector.detect("Watch this awesome reel on Instagram! https://www.instagram.com/reel/DcScan9xb-n/?utm_source=ig_web_copy_link&igsh=xyz123")
        assertTrue(detection.isValid)
        assertEquals(com.mediaflow.downloader.data.model.Platform.INSTAGRAM, detection.platform)
        assertEquals("DcScan9xb-n", detection.mediaId)
    }
}
