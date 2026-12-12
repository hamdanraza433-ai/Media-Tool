package com.mediaflow.downloader.util.news

import com.mediaflow.downloader.util.fakegen.ExportAspectRatio
import com.mediaflow.downloader.util.fakegen.FakeExportFormat
import org.json.JSONArray
import org.json.JSONObject

enum class NewsMode(val title: String) {
    NEWSPAPER_FRONT_PAGE("Newspaper Page"),
    BREAKING_NEWS_CARD("Breaking TV Card"),
    EDITORIAL_CUTOUT("Editorial Cutout")
}

enum class NewsTemplate(val title: String, val isRtlByDefault: Boolean = false) {
    CLASSIC_BROADSHEET("Classic Broadsheet"),
    MODERN_TABLOID("Modern Tabloid"),
    URDU_BILINGUAL("Urdu / Bilingual RTL", isRtlByDefault = true),
    BREAKING_TV_ALERT("Breaking TV Alert"),
    SOCIAL_NEWS_CARD("Social News Card")
}

enum class NewsFontFamily(val title: String) {
    SERIF("Serif Headline"),
    SANS_SERIF("Clean Sans"),
    CONDENSED("Condensed Display"),
    MONOSPACE("Ticker Mono"),
    RTL_URDU("Urdu / RTL Editorial")
}

enum class NewsTextAlign(val title: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right / RTL")
}

enum class NewsColorThemePreset(
    val title: String,
    val primaryBrandArgb: Long,
    val breakingAccentArgb: Long,
    val paperBgArgb: Long,
    val textColorArgb: Long,
    val borderColorArgb: Long,
    val badgeColorArgb: Long
) {
    CLASSIC_NEWSPRINT(
        title = "Newsprint",
        primaryBrandArgb = 0xFF111827L,
        breakingAccentArgb = 0xFF991B1BL,
        paperBgArgb = 0xFFF6F1E7L,
        textColorArgb = 0xFF18181BL,
        borderColorArgb = 0xFF3F3F46L,
        badgeColorArgb = 0xFF991B1BL
    ),
    BROADCAST_RED(
        title = "TV Alert Red",
        primaryBrandArgb = 0xFF0F172AL,
        breakingAccentArgb = 0xFFDC2626L,
        paperBgArgb = 0xFF111827L,
        textColorArgb = 0xFFF9FAFBL,
        borderColorArgb = 0xFF334155L,
        badgeColorArgb = 0xFFEF4444L
    ),
    TABLOID_GOLD(
        title = "Tabloid Bold",
        primaryBrandArgb = 0xFF1E293BL,
        breakingAccentArgb = 0xFFD97706L,
        paperBgArgb = 0xFFFFFFFFL,
        textColorArgb = 0xFF0F172AL,
        borderColorArgb = 0xFFCBD5E1L,
        badgeColorArgb = 0xFFB91C1CL
    ),
    URDU_GREEN(
        title = "Urdu Green",
        primaryBrandArgb = 0xFF065F46L,
        breakingAccentArgb = 0xFFDC2626L,
        paperBgArgb = 0xFFFFFBF2L,
        textColorArgb = 0xFF111827L,
        borderColorArgb = 0xFF065F46L,
        badgeColorArgb = 0xFFB91C1CL
    ),
    TECH_SLATE(
        title = "Clean Social",
        primaryBrandArgb = 0xFF1D4ED8L,
        breakingAccentArgb = 0xFFE11D48L,
        paperBgArgb = 0xFFF8FAFCL,
        textColorArgb = 0xFF0F172AL,
        borderColorArgb = 0xFF94A3B8L,
        badgeColorArgb = 0xFF1D4ED8L
    )
}

data class NewsBrandingConfig(
    val publicationName: String = "THE DAILY CHRONICLE",
    val logoUri: String? = null,
    val tagline: String = "INDEPENDENT JOURNALISM • TRUTH IN PRINT",
    val editionVolume: String = "VOL. CLIV • NO. 42",
    val dateText: String = "Sunday, November 29, 2026",
    val locationText: String = "LONDON • KARACHI • NEW YORK",
    val priceLabel: String = "$2.50"
)

data class NewsTypographyConfig(
    val headlineFont: NewsFontFamily = NewsFontFamily.SERIF,
    val bodyFont: NewsFontFamily = NewsFontFamily.SERIF,
    val headlineSizeScale: Float = 1.0f, // 0.75..1.45
    val bodySizeScale: Float = 1.0f,     // 0.8..1.3
    val lineHeightMultiplier: Float = 1.15f,
    val isBoldHeadline: Boolean = true,
    val textAlign: NewsTextAlign = NewsTextAlign.LEFT
)

data class NewsColorsConfig(
    val primaryBrandArgb: Long = NewsColorThemePreset.CLASSIC_NEWSPRINT.primaryBrandArgb,
    val breakingAccentArgb: Long = NewsColorThemePreset.CLASSIC_NEWSPRINT.breakingAccentArgb,
    val paperBgArgb: Long = NewsColorThemePreset.CLASSIC_NEWSPRINT.paperBgArgb,
    val textColorArgb: Long = NewsColorThemePreset.CLASSIC_NEWSPRINT.textColorArgb,
    val borderColorArgb: Long = NewsColorThemePreset.CLASSIC_NEWSPRINT.borderColorArgb,
    val badgeColorArgb: Long = NewsColorThemePreset.CLASSIC_NEWSPRINT.badgeColorArgb
)

data class NewsMediaConfig(
    val mainPhotoUri: String? = null,
    val mainPhotoZoom: Float = 1.0f,
    val mainPhotoPanX: Float = 0f,
    val mainPhotoPanY: Float = 0f,
    val photoCredit: String = "Photo: Global Press Wire",
    val photoCaption: String = "Crowds gathered outside the summit hall earlier this morning ahead of the historic announcement.",
    val insetPhotoUri: String? = null,
    val insetCaption: String = "Live briefing"
)

data class NewsVisibilityConfig(
    val showMasthead: Boolean = true,
    val showMainPhoto: Boolean = true,
    val showInsetPhoto: Boolean = false,
    val showSidebarFacts: Boolean = true,
    val showPullQuote: Boolean = true,
    val showTicker: Boolean = true
)

data class NewsMockupState(
    val mode: NewsMode = NewsMode.NEWSPAPER_FRONT_PAGE,
    val template: NewsTemplate = NewsTemplate.CLASSIC_BROADSHEET,
    val branding: NewsBrandingConfig = NewsBrandingConfig(),
    val typography: NewsTypographyConfig = NewsTypographyConfig(),
    val colors: NewsColorsConfig = NewsColorsConfig(),
    val kickerTag: String = "EXCLUSIVE",
    val headline: String = "GLOBAL TECH SUMMIT UNVEILS NEXT-GENERATION OFFLINE AI SUITE",
    val subheadline: String = "Engineers demonstrate zero-latency mobile rendering tools running directly on handheld devices across 40 countries.",
    val dateline: String = "SAN FRANCISCO — ",
    val byline: String = "By Elena Vance & Bilal Siddiqui • Chief Technology Correspondents",
    val bodyParagraphs: List<String> = listOf(
        "Delegates applauded on Sunday morning as developers unveiled a portable media toolkit capable of processing high-resolution video, audio, and print layouts offline.",
        "Industry analysts noted that shifting computation from remote servers back onto local processors significantly lowers energy footprint while giving creators instant control.",
        "Meanwhile, regional newsrooms and independent creators confirmed plans to adopt lightweight mobile publishing pipelines early next quarter."
    ),
    val bodyColumns: Int = 2,
    val pullQuote: String = "\"Every creator now carries an entire newsroom studio right inside their pocket.\"",
    val sidebarTitle: String = "KEY HIGHLIGHTS",
    val sidebarPoints: List<String> = listOf(
        "100% offline processing on mobile hardware",
        "High-resolution PNG & JPG lossless exports",
        "Bilingual & RTL typography ready"
    ),
    val bottomTickerText: String = "LIVE: Tech Summit Keynote Underway  •  Mobile Studio Downloads Cross 2M Milestone  •  Weather: Clear Skies Across Major Capitals",
    val media: NewsMediaConfig = NewsMediaConfig(),
    val visibility: NewsVisibilityConfig = NewsVisibilityConfig(),
    val aspectRatio: ExportAspectRatio = ExportAspectRatio.PORTRAIT_3_4,
    val exportFormat: FakeExportFormat = FakeExportFormat.PNG,
    val highScaleExport: Boolean = false,
    val showWatermark: Boolean = true
)

data class SavedNewsPreset(
    val id: String,
    val name: String,
    val savedAtMs: Long,
    val state: NewsMockupState
)

object NewsPresets {

    fun forTemplate(template: NewsTemplate): NewsMockupState = when (template) {
        NewsTemplate.CLASSIC_BROADSHEET -> NewsMockupState(
            mode = NewsMode.NEWSPAPER_FRONT_PAGE,
            template = NewsTemplate.CLASSIC_BROADSHEET,
            aspectRatio = ExportAspectRatio.PORTRAIT_3_4
        )

        NewsTemplate.MODERN_TABLOID -> NewsMockupState(
            mode = NewsMode.NEWSPAPER_FRONT_PAGE,
            template = NewsTemplate.MODERN_TABLOID,
            branding = NewsBrandingConfig(
                publicationName = "METRO PULSE",
                tagline = "FAST STORIES • SHARP PERSPECTIVES",
                editionVolume = "ISSUE 208",
                dateText = "Nov 29, 2026",
                locationText = "CITY EDITION",
                priceLabel = "FREE"
            ),
            typography = NewsTypographyConfig(
                headlineFont = NewsFontFamily.CONDENSED,
                bodyFont = NewsFontFamily.SANS_SERIF,
                textAlign = NewsTextAlign.LEFT
            ),
            colors = NewsColorsConfig(
                primaryBrandArgb = NewsColorThemePreset.TABLOID_GOLD.primaryBrandArgb,
                breakingAccentArgb = NewsColorThemePreset.TABLOID_GOLD.breakingAccentArgb,
                paperBgArgb = NewsColorThemePreset.TABLOID_GOLD.paperBgArgb,
                textColorArgb = NewsColorThemePreset.TABLOID_GOLD.textColorArgb,
                borderColorArgb = NewsColorThemePreset.TABLOID_GOLD.borderColorArgb,
                badgeColorArgb = NewsColorThemePreset.TABLOID_GOLD.badgeColorArgb
            ),
            kickerTag = "SPECIAL REPORT",
            headline = "CITY TRANSIT ADOPTS SMART ELECTRIC FLEET AHEAD OF SCHEDULE",
            subheadline = "Commuters celebrate quieter rides, zero emissions, and live arrival trackers on every route.",
            bodyColumns = 2,
            aspectRatio = ExportAspectRatio.PORTRAIT_4_5
        )

        NewsTemplate.URDU_BILINGUAL -> NewsMockupState(
            mode = NewsMode.NEWSPAPER_FRONT_PAGE,
            template = NewsTemplate.URDU_BILINGUAL,
            branding = NewsBrandingConfig(
                publicationName = "روزنامہ میڈیا فلو • DAILY URDU",
                tagline = "تازہ ترین خبریں اور تجزیے",
                editionVolume = "شمارہ 42 • جلد 12",
                dateText = "29 نومبر 2026",
                locationText = "لاہور • کراچی • اسلام آباد",
                priceLabel = "Rs. 50"
            ),
            typography = NewsTypographyConfig(
                headlineFont = NewsFontFamily.RTL_URDU,
                bodyFont = NewsFontFamily.RTL_URDU,
                textAlign = NewsTextAlign.RIGHT
            ),
            colors = NewsColorsConfig(
                primaryBrandArgb = NewsColorThemePreset.URDU_GREEN.primaryBrandArgb,
                breakingAccentArgb = NewsColorThemePreset.URDU_GREEN.breakingAccentArgb,
                paperBgArgb = NewsColorThemePreset.URDU_GREEN.paperBgArgb,
                textColorArgb = NewsColorThemePreset.URDU_GREEN.textColorArgb,
                borderColorArgb = NewsColorThemePreset.URDU_GREEN.borderColorArgb,
                badgeColorArgb = NewsColorThemePreset.URDU_GREEN.badgeColorArgb
            ),
            kickerTag = "بریکنگ نیوز • EXCLUSIVE",
            headline = "نئی موبائل اسٹوڈیو ٹیکنالوجی نے ڈیجیٹل صحافت میں انقلاب برپا کر دیا",
            subheadline = "مقامی ماہرین نے انٹرنیٹ کے بغیر ہائی ریزولوشن گرافکس اور رپورٹس تیار کرنے والا جدید نظام متعارف کرا دیا۔",
            dateline = "کراچی — ",
            byline = "نمائندہ خصوصی • اردو ٹیک ڈیسک",
            bodyParagraphs = listOf(
                "اتوار کے روز منعقدہ تقریب میں ڈیولپرز نے نیا آل ان ون میڈیا ٹول کٹ پیش کیا جس کی مدد سے صارفین لمحوں میں معیاری خبریں اور پوسٹس تیار کر سکتے ہیں۔",
                "ماہرین کا کہنا ہے کہ تیز رفتار مقامی پراسیسنگ اور اردو سپورٹ سے تخلیقی کام پہلے سے کہیں زیادہ آسان ہو گیا ہے۔"
            ),
            bodyColumns = 1,
            pullQuote = "\"جدید موبائل ٹولز اب ہر تخلیق کار کے ہاتھ میں مکمل اسٹوڈیو فراہم کرتے ہیں۔\"",
            sidebarTitle = "اہم نکات",
            sidebarPoints = listOf(
                "مکمل آف لائن اور تیز رفتار پراسیسنگ",
                "ہائی ریزولوشن PNG اور JPG ایکسپورٹ",
                "اردو اور انگریزی دو لسانی سپورٹ"
            ),
            bottomTickerText = "اہم خبر: میڈیا فلو نیو ایڈیشن جاری  •  ہائی ریزولوشن نیوز پیپر اور بریکنگ کارڈ ٹولز فعال",
            aspectRatio = ExportAspectRatio.PORTRAIT_3_4
        )

        NewsTemplate.BREAKING_TV_ALERT -> NewsMockupState(
            mode = NewsMode.BREAKING_NEWS_CARD,
            template = NewsTemplate.BREAKING_TV_ALERT,
            branding = NewsBrandingConfig(
                publicationName = "MFN WORLD NEWS",
                tagline = "24/7 LIVE GLOBAL COVERAGE",
                editionVolume = "LIVE DESK",
                dateText = "03:14 AM PKT",
                locationText = "LIVE FROM HEADQUARTERS",
                priceLabel = "HD"
            ),
            typography = NewsTypographyConfig(
                headlineFont = NewsFontFamily.SANS_SERIF,
                bodyFont = NewsFontFamily.MONOSPACE,
                textAlign = NewsTextAlign.LEFT
            ),
            colors = NewsColorsConfig(
                primaryBrandArgb = NewsColorThemePreset.BROADCAST_RED.primaryBrandArgb,
                breakingAccentArgb = NewsColorThemePreset.BROADCAST_RED.breakingAccentArgb,
                paperBgArgb = NewsColorThemePreset.BROADCAST_RED.paperBgArgb,
                textColorArgb = NewsColorThemePreset.BROADCAST_RED.textColorArgb,
                borderColorArgb = NewsColorThemePreset.BROADCAST_RED.borderColorArgb,
                badgeColorArgb = NewsColorThemePreset.BROADCAST_RED.badgeColorArgb
            ),
            kickerTag = "BREAKING NEWS",
            headline = "MAJOR SOFTWARE MILESTONE REACHES 2 MILLION CREATORS WORLDWIDE",
            subheadline = "Live broadcast coverage with instant reaction from lead engineers and industry analysts.",
            bottomTickerText = "URGENT: Record adoption reported across mobile creators  •  Stay tuned for full press conference at the top of the hour",
            aspectRatio = ExportAspectRatio.LANDSCAPE_16_9
        )

        NewsTemplate.SOCIAL_NEWS_CARD -> NewsMockupState(
            mode = NewsMode.EDITORIAL_CUTOUT,
            template = NewsTemplate.SOCIAL_NEWS_CARD,
            branding = NewsBrandingConfig(
                publicationName = "TECH INSIDER",
                tagline = "OPINION & ANALYSIS",
                editionVolume = "COLUMN",
                dateText = "Nov 29, 2026",
                locationText = "EDITORIAL DESK",
                priceLabel = "WEB"
            ),
            typography = NewsTypographyConfig(
                headlineFont = NewsFontFamily.SERIF,
                bodyFont = NewsFontFamily.SANS_SERIF,
                textAlign = NewsTextAlign.LEFT
            ),
            colors = NewsColorsConfig(
                primaryBrandArgb = NewsColorThemePreset.TECH_SLATE.primaryBrandArgb,
                breakingAccentArgb = NewsColorThemePreset.TECH_SLATE.breakingAccentArgb,
                paperBgArgb = NewsColorThemePreset.TECH_SLATE.paperBgArgb,
                textColorArgb = NewsColorThemePreset.TECH_SLATE.textColorArgb,
                borderColorArgb = NewsColorThemePreset.TECH_SLATE.borderColorArgb,
                badgeColorArgb = NewsColorThemePreset.TECH_SLATE.badgeColorArgb
            ),
            kickerTag = "OPINION",
            headline = "Why Offline-First Mobile Studios Are Winning Back Creators in 2026",
            subheadline = "Instant previews, zero cloud queues, and print-grade exports mark a turning point for mobile productivity.",
            bodyColumns = 1,
            aspectRatio = ExportAspectRatio.SQUARE_1_1
        )
    }

    fun randomizeSample(current: NewsMockupState, seed: Int = (System.currentTimeMillis() % 1000).toInt()): NewsMockupState {
        val sampleHeadlines = listOf(
            "SOLAR MICROGRIDS POWER RECORD NUMBER OF RURAL SCHOOLS THIS WINTER",
            "OPEN-SOURCE CODEC BREAKTHROUGH CUTS VIDEO FILE SIZES BY 55%",
            "CHAMPIONSHIP FINAL DRAWS HISTORIC NIGHT STADIUM CROWD",
            "NEXT-GEN BATTERY LAB ANNOUNCES 10-MINUTE FULL CHARGE PROTOTYPE"
        )
        val sampleSubs = listOf(
            "Independent researchers confirmed sustained field results across three continents earlier today.",
            "Industry leaders praised the milestone as a major leap forward for everyday reliability.",
            "Full technical report and reaction columns featured inside today's special edition."
        )
        val sampleKickers = listOf("BREAKING", "EXCLUSIVE", "TECH", "OPINION", "WORLD")
        val pick = kotlin.math.abs(seed)
        return current.copy(
            kickerTag = sampleKickers[pick % sampleKickers.size],
            headline = sampleHeadlines[pick % sampleHeadlines.size],
            subheadline = sampleSubs[pick % sampleSubs.size]
        )
    }
}

object NewsDraftSerializer {
    fun toJson(state: NewsMockupState): JSONObject {
        return JSONObject().apply {
            put("mode", state.mode.name)
            put("template", state.template.name)
            put("kickerTag", state.kickerTag)
            put("headline", state.headline)
            put("subheadline", state.subheadline)
            put("dateline", state.dateline)
            put("byline", state.byline)
            put("bodyColumns", state.bodyColumns)
            put("pullQuote", state.pullQuote)
            put("sidebarTitle", state.sidebarTitle)
            put("bottomTickerText", state.bottomTickerText)
            put("aspectRatio", state.aspectRatio.name)
            put("exportFormat", state.exportFormat.name)
            put("highScaleExport", state.highScaleExport)
            put("showWatermark", state.showWatermark)

            put("bodyParagraphs", JSONArray(state.bodyParagraphs))
            put("sidebarPoints", JSONArray(state.sidebarPoints))

            put("branding", JSONObject().apply {
                put("publicationName", state.branding.publicationName)
                put("logoUri", state.branding.logoUri ?: "")
                put("tagline", state.branding.tagline)
                put("editionVolume", state.branding.editionVolume)
                put("dateText", state.branding.dateText)
                put("locationText", state.branding.locationText)
                put("priceLabel", state.branding.priceLabel)
            })

            put("typography", JSONObject().apply {
                put("headlineFont", state.typography.headlineFont.name)
                put("bodyFont", state.typography.bodyFont.name)
                put("headlineSizeScale", state.typography.headlineSizeScale.toDouble())
                put("bodySizeScale", state.typography.bodySizeScale.toDouble())
                put("lineHeightMultiplier", state.typography.lineHeightMultiplier.toDouble())
                put("isBoldHeadline", state.typography.isBoldHeadline)
                put("textAlign", state.typography.textAlign.name)
            })

            put("colors", JSONObject().apply {
                put("primaryBrandArgb", state.colors.primaryBrandArgb)
                put("breakingAccentArgb", state.colors.breakingAccentArgb)
                put("paperBgArgb", state.colors.paperBgArgb)
                put("textColorArgb", state.colors.textColorArgb)
                put("borderColorArgb", state.colors.borderColorArgb)
                put("badgeColorArgb", state.colors.badgeColorArgb)
            })

            put("visibility", JSONObject().apply {
                put("showMasthead", state.visibility.showMasthead)
                put("showMainPhoto", state.visibility.showMainPhoto)
                put("showInsetPhoto", state.visibility.showInsetPhoto)
                put("showSidebarFacts", state.visibility.showSidebarFacts)
                put("showPullQuote", state.visibility.showPullQuote)
                put("showTicker", state.visibility.showTicker)
            })
        }
    }

    fun fromJson(obj: JSONObject): NewsMockupState {
        val default = NewsMockupState()
        val bObj = obj.optJSONObject("branding")
        val tObj = obj.optJSONObject("typography")
        val cObj = obj.optJSONObject("colors")
        val vObj = obj.optJSONObject("visibility")

        val paragraphs = obj.optJSONArray("bodyParagraphs")?.let { arr ->
            List(arr.length()) { arr.optString(it) }
        } ?: default.bodyParagraphs

        val points = obj.optJSONArray("sidebarPoints")?.let { arr ->
            List(arr.length()) { arr.optString(it) }
        } ?: default.sidebarPoints

        return default.copy(
            mode = enumValueOrDefault(obj.optString("mode"), default.mode),
            template = enumValueOrDefault(obj.optString("template"), default.template),
            kickerTag = obj.optString("kickerTag", default.kickerTag),
            headline = obj.optString("headline", default.headline),
            subheadline = obj.optString("subheadline", default.subheadline),
            dateline = obj.optString("dateline", default.dateline),
            byline = obj.optString("byline", default.byline),
            bodyParagraphs = paragraphs,
            bodyColumns = obj.optInt("bodyColumns", default.bodyColumns).coerceIn(1, 3),
            pullQuote = obj.optString("pullQuote", default.pullQuote),
            sidebarTitle = obj.optString("sidebarTitle", default.sidebarTitle),
            sidebarPoints = points,
            bottomTickerText = obj.optString("bottomTickerText", default.bottomTickerText),
            aspectRatio = enumValueOrDefault(obj.optString("aspectRatio"), default.aspectRatio),
            exportFormat = enumValueOrDefault(obj.optString("exportFormat"), default.exportFormat),
            highScaleExport = obj.optBoolean("highScaleExport", default.highScaleExport),
            showWatermark = obj.optBoolean("showWatermark", default.showWatermark),
            branding = if (bObj != null) NewsBrandingConfig(
                publicationName = bObj.optString("publicationName", default.branding.publicationName),
                logoUri = bObj.optString("logoUri").ifBlank { null },
                tagline = bObj.optString("tagline", default.branding.tagline),
                editionVolume = bObj.optString("editionVolume", default.branding.editionVolume),
                dateText = bObj.optString("dateText", default.branding.dateText),
                locationText = bObj.optString("locationText", default.branding.locationText),
                priceLabel = bObj.optString("priceLabel", default.branding.priceLabel)
            ) else default.branding,
            typography = if (tObj != null) NewsTypographyConfig(
                headlineFont = enumValueOrDefault(tObj.optString("headlineFont"), default.typography.headlineFont),
                bodyFont = enumValueOrDefault(tObj.optString("bodyFont"), default.typography.bodyFont),
                headlineSizeScale = tObj.optDouble("headlineSizeScale", 1.0).toFloat(),
                bodySizeScale = tObj.optDouble("bodySizeScale", 1.0).toFloat(),
                lineHeightMultiplier = tObj.optDouble("lineHeightMultiplier", 1.15).toFloat(),
                isBoldHeadline = tObj.optBoolean("isBoldHeadline", true),
                textAlign = enumValueOrDefault(tObj.optString("textAlign"), default.typography.textAlign)
            ) else default.typography,
            colors = if (cObj != null) NewsColorsConfig(
                primaryBrandArgb = cObj.optLong("primaryBrandArgb", default.colors.primaryBrandArgb),
                breakingAccentArgb = cObj.optLong("breakingAccentArgb", default.colors.breakingAccentArgb),
                paperBgArgb = cObj.optLong("paperBgArgb", default.colors.paperBgArgb),
                textColorArgb = cObj.optLong("textColorArgb", default.colors.textColorArgb),
                borderColorArgb = cObj.optLong("borderColorArgb", default.colors.borderColorArgb),
                badgeColorArgb = cObj.optLong("badgeColorArgb", default.colors.badgeColorArgb)
            ) else default.colors,
            visibility = if (vObj != null) NewsVisibilityConfig(
                showMasthead = vObj.optBoolean("showMasthead", true),
                showMainPhoto = vObj.optBoolean("showMainPhoto", true),
                showInsetPhoto = vObj.optBoolean("showInsetPhoto", false),
                showSidebarFacts = vObj.optBoolean("showSidebarFacts", true),
                showPullQuote = vObj.optBoolean("showPullQuote", true),
                showTicker = vObj.optBoolean("showTicker", true)
            ) else default.visibility
        )
    }

    private inline fun <reified E : Enum<E>> enumValueOrDefault(raw: String?, fallback: E): E {
        return if (raw.isNullOrBlank()) fallback else runCatching { enumValueOf<E>(raw) }.getOrDefault(fallback)
    }
}

