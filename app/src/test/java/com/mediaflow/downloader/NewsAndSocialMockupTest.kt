package com.mediaflow.downloader

import com.mediaflow.downloader.util.fakegen.ExportAspectRatio
import com.mediaflow.downloader.util.fakegen.FakeExportFormat
import com.mediaflow.downloader.util.fakegen.UndoRedoHistory
import com.mediaflow.downloader.util.news.*
import com.mediaflow.downloader.util.social.*
import org.junit.Assert.*
import org.junit.Test

class NewsAndSocialMockupTest {

    @Test
    fun testNewsTemplatesAndUrduRtlSupport() {
        val broadsheet = NewsPresets.forTemplate(NewsTemplate.CLASSIC_BROADSHEET)
        assertEquals(NewsMode.NEWSPAPER_FRONT_PAGE, broadsheet.mode)
        assertEquals(2, broadsheet.bodyColumns)

        val tv = NewsPresets.forTemplate(NewsTemplate.BREAKING_TV_ALERT)
        assertEquals(NewsMode.BREAKING_NEWS_CARD, tv.mode)
        assertEquals(ExportAspectRatio.LANDSCAPE_16_9, tv.aspectRatio)

        val urdu = NewsPresets.forTemplate(NewsTemplate.URDU_BILINGUAL)
        assertEquals(NewsFontFamily.RTL_URDU, urdu.typography.headlineFont)
        assertEquals(NewsTextAlign.RIGHT, urdu.typography.textAlign)
        assertTrue(urdu.template.isRtlByDefault)

        val socialCard = NewsPresets.forTemplate(NewsTemplate.SOCIAL_NEWS_CARD)
        assertEquals(NewsMode.EDITORIAL_CUTOUT, socialCard.mode)
        assertEquals(ExportAspectRatio.SQUARE_1_1, socialCard.aspectRatio)
    }

    @Test
    fun testNewsJsonDraftSerializationRoundTrip() {
        val original = NewsPresets.forTemplate(NewsTemplate.MODERN_TABLOID).copy(
            headline = "CUSTOM TEST HEADLINE",
            bodyColumns = 3,
            showWatermark = false,
            highScaleExport = true,
            exportFormat = FakeExportFormat.JPG
        )
        val json = NewsDraftSerializer.toJson(original)
        val restored = NewsDraftSerializer.fromJson(json)
        assertEquals("CUSTOM TEST HEADLINE", restored.headline)
        assertEquals(3, restored.bodyColumns)
        assertFalse(restored.showWatermark)
        assertTrue(restored.highScaleExport)
        assertEquals(FakeExportFormat.JPG, restored.exportFormat)
        assertEquals(original.branding.publicationName, restored.branding.publicationName)
        assertEquals(original.colors.primaryBrandArgb, restored.colors.primaryBrandArgb)
    }

    @Test
    fun testUndoRedoHistoryAndAspectDimensions() {
        val history = UndoRedoHistory<String>()
        assertFalse(history.canUndo)
        assertFalse(history.canRedo)

        history.recordBeforeMutation("v1")
        history.recordBeforeMutation("v2")
        assertTrue(history.canUndo)

        val backToV2 = history.undo("v3")
        assertEquals("v2", backToV2)
        assertTrue(history.canRedo)

        val forwardToV3 = history.redo(backToV2!!)
        assertEquals("v3", forwardToV3)

        assertEquals(1080 to 1080, ExportAspectRatio.SQUARE_1_1.computeExportDimensions(false))
        assertEquals(1620 to 1620, ExportAspectRatio.SQUARE_1_1.computeExportDimensions(true))
        assertEquals(1920 to 1080, ExportAspectRatio.LANDSCAPE_16_9.computeExportDimensions(false))
    }

    @Test
    fun testSocialPresetsAndRandomizer() {
        assertEquals(ExportAspectRatio.PORTRAIT_4_5, SocialPresets.defaultAspectFor(SocialPlatformMode.IG_POST))
        assertEquals(ExportAspectRatio.STORY_9_16, SocialPresets.defaultAspectFor(SocialPlatformMode.TIKTOK_REEL))
        assertEquals(ExportAspectRatio.STORY_9_16, SocialPresets.defaultAspectFor(SocialPlatformMode.IG_DM))

        val base = SocialMockupState()
        val randomized = SocialPresets.randomizeSample(base, seed = 1)
        assertNotEquals(base.username, randomized.username)
        assertNotEquals(base.caption, randomized.caption)
    }
}

