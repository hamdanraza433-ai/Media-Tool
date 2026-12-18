package com.mediaflow.downloader.util.news

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.mediaflow.downloader.util.fakegen.FakeExportFormat
import com.mediaflow.downloader.util.fakegen.FakeGenBitmapUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * High-resolution Android Canvas renderer for Breaking News & Newspaper Front-Page layouts.
 */
object NewsMockupRenderer {

    suspend fun exportToGallery(
        context: Context,
        state: NewsMockupState,
        format: FakeExportFormat = state.exportFormat
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var bmp: Bitmap? = null
        try {
            bmp = renderBitmap(context, state)
            val prefix = when (state.mode) {
                NewsMode.NEWSPAPER_FRONT_PAGE -> "newspaper_front"
                NewsMode.BREAKING_NEWS_CARD -> "breaking_news"
                NewsMode.EDITORIAL_CUTOUT -> "editorial_cutout"
            }
            FakeGenBitmapUtils.saveBitmapToGallery(context, bmp, prefix, format)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            bmp?.recycle()
        }
    }

    fun renderBitmap(context: Context, state: NewsMockupState): Bitmap {
        val (width, height) = state.aspectRatio.computeExportDimensions(state.highScaleExport)
        val scale = width / 1080f
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val decoded = mutableMapOf<String, Bitmap?>()
        fun loadBmp(uri: String?, maxDim: Int = (1200 * scale).toInt()): Bitmap? {
            if (uri.isNullOrBlank()) return null
            val key = "$uri#$maxDim"
            if (decoded.containsKey(key)) return decoded[key]
            return FakeGenBitmapUtils.decodeMediaBitmap(context, uri, false, maxDim).also { decoded[key] = it }
        }

        try {
            when (state.mode) {
                NewsMode.NEWSPAPER_FRONT_PAGE -> drawNewspaperFrontPage(canvas, width, height, scale, state, ::loadBmp)
                NewsMode.BREAKING_NEWS_CARD -> drawBreakingNewsCard(canvas, width, height, scale, state, ::loadBmp)
                NewsMode.EDITORIAL_CUTOUT -> drawEditorialCutout(canvas, width, height, scale, state, ::loadBmp)
            }
            if (state.showWatermark) {
                val isDarkBg = Color.luminance(state.colors.paperBgArgb.toInt()) < 0.45f
                FakeGenBitmapUtils.drawWatermarkBadge(canvas, width, height, "MediaFlow Press Studio", lightText = isDarkBg || state.mode == NewsMode.BREAKING_NEWS_CARD)
            }
        } finally {
            decoded.values.forEach { it?.recycle() }
        }

        return bitmap
    }

    private fun drawNewspaperFrontPage(
        canvas: Canvas,
        width: Int,
        height: Int,
        scale: Float,
        state: NewsMockupState,
        loadBmp: (String?, Int) -> Bitmap?
    ) {
        val paper = state.colors.paperBgArgb.toInt()
        val ink = state.colors.textColorArgb.toInt()
        val primary = state.colors.primaryBrandArgb.toInt()
        val accent = state.colors.breakingAccentArgb.toInt()
        val border = state.colors.borderColorArgb.toInt()
        val badgeBg = state.colors.badgeColorArgb.toInt()

        canvas.drawColor(paper)
        drawNewsprintTexture(canvas, width, height, scale, ink)
        val margin = 38f * scale
        val contentW = width - margin * 2f
        var y = margin

        // Outer print rule frame
        canvas.drawRect(
            margin * 0.5f,
            margin * 0.5f,
            width - margin * 0.5f,
            height - margin * 0.5f,
            Paint().apply { color = border; style = Paint.Style.STROKE; strokeWidth = 2f * scale }
        )

        // 1. Masthead
        if (state.visibility.showMasthead) {
            val logoBmp = loadBmp(state.branding.logoUri, (160 * scale).toInt())
            val titleSize = (if (state.template == NewsTemplate.MODERN_TABLOID) 66f else 56f) * scale
            val mastTf = resolveTypeface(state.typography.headlineFont, true)
            if (logoBmp != null) {
                val logoR = 38f * scale
                val cx = margin + logoR
                val cy = y + logoR + 4f * scale
                val clip = Path().apply { addCircle(cx, cy, logoR, Path.Direction.CW) }
                canvas.save(); canvas.clipPath(clip)
                FakeGenBitmapUtils.drawCenterCropBitmap(canvas, logoBmp, RectF(cx - logoR, cy - logoR, cx + logoR, cy + logoR))
                canvas.restore()
            }
            val pubH = drawStaticLayoutText(
                canvas = canvas,
                text = state.branding.publicationName.ifBlank { "THE DAILY CHRONICLE" },
                x = margin + (if (logoBmp != null) 88f * scale else 0f),
                y = y,
                maxWidth = (contentW - (if (logoBmp != null) 88f * scale else 0f)).toInt(),
                textSize = titleSize,
                color = primary,
                typeface = mastTf,
                alignment = Layout.Alignment.ALIGN_CENTER,
                lineMult = 1.05f
            )
            y += pubH + 4f * scale

            if (state.branding.tagline.isNotBlank()) {
                val tagH = drawStaticLayoutText(
                    canvas, state.branding.tagline, margin, y, contentW.toInt(),
                    18f * scale, ink, resolveTypeface(NewsFontFamily.SANS_SERIF, false), Layout.Alignment.ALIGN_CENTER, 1.1f
                )
                y += tagH + 10f * scale
            }

            // Double rule + Edition / Date / Price Strip
            canvas.drawLine(margin, y, width - margin, y, Paint().apply { color = border; strokeWidth = 3f * scale })
            y += 6f * scale
            canvas.drawLine(margin, y, width - margin, y, Paint().apply { color = border; strokeWidth = 1.2f * scale })
            y += 10f * scale

            val stripPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink; textSize = 18f * scale; typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            canvas.drawText(state.branding.editionVolume, margin, y + 18f * scale, stripPaint)
            val centerStrip = "${state.branding.dateText} • ${state.branding.locationText}"
            canvas.drawText(centerStrip, width / 2f, y + 18f * scale, TextPaint(stripPaint).apply { textAlign = Paint.Align.CENTER })
            canvas.drawText(state.branding.priceLabel, width - margin, y + 18f * scale, TextPaint(stripPaint).apply { textAlign = Paint.Align.RIGHT })
            y += 30f * scale
            canvas.drawLine(margin, y, width - margin, y, Paint().apply { color = border; strokeWidth = 2.5f * scale })
            y += 18f * scale
        }

        // 2. Kicker badge + Lead Headline + Subheadline + Byline
        if (state.kickerTag.isNotBlank()) {
            val kPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = 20f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val kw = kPaint.measureText(state.kickerTag) + 28f * scale
            val kh = 34f * scale
            val kLeft = if (state.typography.textAlign == NewsTextAlign.RIGHT) width - margin - kw else margin
            canvas.drawRoundRect(RectF(kLeft, y, kLeft + kw, y + kh), 5f * scale, 5f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = badgeBg })
            canvas.drawText(state.kickerTag, kLeft + 14f * scale, y + 24f * scale, kPaint)
            y += kh + 12f * scale
        }

        val hAlign = resolveLayoutAlign(state.typography.textAlign)
        val headSize = 54f * scale * state.typography.headlineSizeScale
        val headH = drawStaticLayoutText(
            canvas, state.headline.ifBlank { "BREAKING HEADLINE" }, margin, y, contentW.toInt(),
            headSize, ink, resolveTypeface(state.typography.headlineFont, state.typography.isBoldHeadline),
            hAlign, state.typography.lineHeightMultiplier
        )
        y += headH + 10f * scale

        if (state.subheadline.isNotBlank()) {
            val subH = drawStaticLayoutText(
                canvas, state.subheadline, margin, y, contentW.toInt(),
                26f * scale * state.typography.bodySizeScale, ink, resolveTypeface(state.typography.bodyFont, false),
                hAlign, 1.15f
            )
            y += subH + 10f * scale
        }

        if (state.byline.isNotBlank()) {
            val byH = drawStaticLayoutText(
                canvas, state.byline, margin, y, contentW.toInt(),
                20f * scale, accent, resolveTypeface(NewsFontFamily.SANS_SERIF, true), hAlign, 1.1f
            )
            y += byH + 14f * scale
        }

        canvas.drawLine(margin, y, width - margin, y, Paint().apply { color = border; strokeWidth = 1.5f * scale })
        y += 16f * scale

        // 3. Main Story Grid: Photo/Body on Left + Optional Sidebar Facts on Right
        val tickerReserve = if (state.visibility.showTicker && state.bottomTickerText.isNotBlank()) 64f * scale else 26f * scale
        val availBottom = height - margin - tickerReserve
        val hasSidebar = state.visibility.showSidebarFacts && state.sidebarPoints.isNotEmpty()
        val sidebarW = if (hasSidebar) contentW * 0.28f else 0f
        val mainAreaW = if (hasSidebar) contentW - sidebarW - 22f * scale else contentW

        var leftY = y
        if (state.visibility.showMainPhoto) {
            val mainBmp = loadBmp(state.media.mainPhotoUri, (1200 * scale).toInt())
            val photoH = (availBottom - leftY) * 0.38f
            val photoRect = RectF(margin, leftY, margin + mainAreaW, leftY + photoH.coerceAtLeast(180f * scale))
            val clip = Path().apply { addRect(photoRect, Path.Direction.CW) }
            canvas.save(); canvas.clipPath(clip)
            if (mainBmp != null) {
                FakeGenBitmapUtils.drawCenterCropBitmap(canvas, mainBmp, photoRect, state.media.mainPhotoZoom, state.media.mainPhotoPanX, state.media.mainPhotoPanY)
            } else {
                canvas.drawRect(photoRect, Paint().apply { color = Color.argb(28, Color.red(ink), Color.green(ink), Color.blue(ink)) })
                canvas.drawText("MAIN PHOTOGRAPH", photoRect.centerX(), photoRect.centerY(), TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ink; textSize = 24f * scale; textAlign = Paint.Align.CENTER; alpha = 120
                })
            }
            if (state.visibility.showInsetPhoto && !state.media.insetPhotoUri.isNullOrBlank()) {
                val insetBmp = loadBmp(state.media.insetPhotoUri, (350 * scale).toInt())
                if (insetBmp != null) {
                    val iw = photoRect.width() * 0.28f
                    val ih = iw * 0.75f
                    val insetRect = RectF(photoRect.right - iw - 12f * scale, photoRect.bottom - ih - 12f * scale, photoRect.right - 12f * scale, photoRect.bottom - 12f * scale)
                    canvas.drawRect(RectF(insetRect.left - 3f, insetRect.top - 3f, insetRect.right + 3f, insetRect.bottom + 3f), Paint().apply { color = Color.WHITE })
                    FakeGenBitmapUtils.drawCenterCropBitmap(canvas, insetBmp, insetRect)
                }
            }
            canvas.restore()
            canvas.drawRect(photoRect, Paint().apply { color = border; style = Paint.Style.STROKE; strokeWidth = 1.5f * scale })
            leftY = photoRect.bottom + 6f * scale

            val capLine = listOf(state.media.photoCaption, state.media.photoCredit).filter { it.isNotBlank() }.joinToString("  •  ")
            if (capLine.isNotBlank()) {
                leftY += drawStaticLayoutText(canvas, capLine, margin, leftY, mainAreaW.toInt(), 17f * scale, ink, resolveTypeface(NewsFontFamily.SANS_SERIF, false), hAlign, 1.1f) + 12f * scale
            }
        }

        // Body Copy Columns + Optional Pull Quote
        val combinedBody = buildString {
            append(state.dateline)
            append(state.bodyParagraphs.joinToString("\n\n"))
        }
        val cols = state.bodyColumns.coerceIn(1, 3)
        val colGap = 18f * scale
        val colW = (mainAreaW - colGap * (cols - 1)) / cols
        val bodyTextSize = 21f * scale * state.typography.bodySizeScale
        val bodyTf = resolveTypeface(state.typography.bodyFont, false)
        val words = combinedBody.split(" ")
        val chunkSize = (words.size + cols - 1) / cols.coerceAtLeast(1)

        var maxColBottom = leftY
        for (c in 0 until cols) {
            val slice = words.drop(c * chunkSize).take(chunkSize).joinToString(" ")
            if (slice.isNotBlank() && leftY < availBottom) {
                val cx = margin + c * (colW + colGap)
                val usedH = drawStaticLayoutTextClipped(canvas, slice, cx, leftY, colW.toInt(), (availBottom - leftY).coerceAtLeast(40f), bodyTextSize, ink, bodyTf, hAlign, state.typography.lineHeightMultiplier)
                maxColBottom = maxOf(maxColBottom, leftY + usedH)
            }
            if (c < cols - 1) {
                val ruleX = margin + (c + 1) * colW + colGap * (c + 0.5f)
                canvas.drawLine(ruleX, leftY, ruleX, availBottom, Paint().apply { color = border; alpha = 90; strokeWidth = 1f * scale })
            }
        }

        if (state.visibility.showPullQuote && state.pullQuote.isNotBlank() && maxColBottom + 56f * scale < availBottom) {
            val pqY = maxColBottom + 14f * scale
            canvas.drawLine(margin, pqY, margin + mainAreaW, pqY, Paint().apply { color = accent; strokeWidth = 2.5f * scale })
            val pqH = drawStaticLayoutText(
                canvas, state.pullQuote, margin, pqY + 8f * scale, mainAreaW.toInt(),
                24f * scale, primary, resolveTypeface(NewsFontFamily.SERIF, true), Layout.Alignment.ALIGN_CENTER, 1.15f
            )
            canvas.drawLine(margin, pqY + pqH + 14f * scale, margin + mainAreaW, pqY + pqH + 14f * scale, Paint().apply { color = accent; strokeWidth = 2.5f * scale })
        }

        // Sidebar Quick Facts box
        if (hasSidebar) {
            val sx = margin + mainAreaW + 22f * scale
            val sbRect = RectF(sx, y, width - margin, availBottom)
            canvas.drawRect(sbRect, Paint().apply { color = Color.argb(18, Color.red(primary), Color.green(primary), Color.blue(primary)) })
            canvas.drawRect(sbRect, Paint().apply { color = border; style = Paint.Style.STROKE; strokeWidth = 1.5f * scale })
            var sy = y + 14f * scale
            canvas.drawRect(RectF(sx, y, width - margin, y + 40f * scale), Paint().apply { color = primary })
            canvas.drawText(state.sidebarTitle, sx + 12f * scale, y + 27f * scale, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = 20f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            })
            sy = y + 54f * scale
            state.sidebarPoints.forEach { pt ->
                if (sy < availBottom - 26f * scale) {
                    val h = drawStaticLayoutText(canvas, "• $pt", sx + 12f * scale, sy, (sidebarW - 24f * scale).toInt(), 19f * scale, ink, bodyTf, hAlign, 1.15f)
                    sy += h + 10f * scale
                }
            }
        }

        // 4. Bottom Ticker Strip
        if (state.visibility.showTicker && state.bottomTickerText.isNotBlank()) {
            drawTickerStrip(canvas, width, height, margin, scale, state.bottomTickerText, accent, primary)
        }
    }

    private fun drawBreakingNewsCard(
        canvas: Canvas,
        width: Int,
        height: Int,
        scale: Float,
        state: NewsMockupState,
        loadBmp: (String?, Int) -> Bitmap?
    ) {
        val bg = state.colors.paperBgArgb.toInt()
        val accent = state.colors.breakingAccentArgb.toInt()
        val primary = state.colors.primaryBrandArgb.toInt()
        val badgeBg = state.colors.badgeColorArgb.toInt()
        canvas.drawColor(bg)

        // Full-bleed background scene / anchor photo
        val bgRect = RectF(0f, 0f, width.toFloat(), height.toFloat())
        val mainBmp = loadBmp(state.media.mainPhotoUri, (1600 * scale).toInt())
        if (mainBmp != null) {
            FakeGenBitmapUtils.drawCenterCropBitmap(canvas, mainBmp, bgRect, state.media.mainPhotoZoom, state.media.mainPhotoPanX, state.media.mainPhotoPanY)
        } else {
            canvas.drawRect(bgRect, Paint().apply { color = primary })
            canvas.drawText("BROADCAST SCENE / PHOTO", width / 2f, height * 0.36f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(110, 255, 255, 255); textSize = 34f * scale; textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            })
        }

        // Top Network Badge + LIVE indicator
        val pad = 34f * scale
        val topBadgeRect = RectF(pad, pad, pad + 260f * scale, pad + 56f * scale)
        canvas.drawRoundRect(topBadgeRect, 8f * scale, 8f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 15, 23, 42) })
        canvas.drawText(state.branding.publicationName.take(22), topBadgeRect.left + 16f * scale, topBadgeRect.centerY() + 9f * scale, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 22f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })

        val liveRect = RectF(width - pad - 150f * scale, pad, width - pad, pad + 56f * scale)
        canvas.drawRoundRect(liveRect, 8f * scale, 8f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = badgeBg })
        canvas.drawCircle(liveRect.left + 28f * scale, liveRect.centerY(), 8f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawText("LIVE", liveRect.left + 48f * scale, liveRect.centerY() + 9f * scale, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 24f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })

        // Bottom Lower-Third Scrim + Breaking Alert Box
        val tickerH = if (state.visibility.showTicker && state.bottomTickerText.isNotBlank()) 56f * scale else 0f
        val boxBottom = height - tickerH - 18f * scale
        val boxTop = boxBottom - (height * 0.38f).coerceAtLeast(240f * scale)
        val scrimPaint = Paint().apply { color = Color.argb(225, 12, 16, 26) }
        canvas.drawRect(0f, boxTop - 24f * scale, width.toFloat(), height.toFloat(), scrimPaint)

        // Breaking banner ribbon (Broadcast TV angled lower-third style)
        val ribbonH = 54f * scale
        val ribbonPath = Path().apply {
            moveTo(pad, boxTop)
            lineTo(width - pad, boxTop)
            lineTo(width - pad - 18f * scale, boxTop + ribbonH)
            lineTo(pad, boxTop + ribbonH)
            close()
        }
        canvas.drawPath(ribbonPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
        canvas.drawText(state.kickerTag.ifBlank { "BREAKING NEWS" }, pad + 20f * scale, boxTop + 37f * scale, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 28f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        canvas.drawText(state.branding.dateText, width - pad - 18f * scale, boxTop + 36f * scale, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 255, 255, 255); textSize = 22f * scale; textAlign = Paint.Align.RIGHT; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })

        val textY = boxTop + ribbonH + 18f * scale
        val hAlign = resolveLayoutAlign(state.typography.textAlign)
        val headH = drawStaticLayoutText(
            canvas, state.headline, pad, textY, (width - pad * 2f).toInt(),
            44f * scale * state.typography.headlineSizeScale, Color.WHITE,
            resolveTypeface(state.typography.headlineFont, true), hAlign, state.typography.lineHeightMultiplier
        )

        if (state.subheadline.isNotBlank()) {
            drawStaticLayoutText(
                canvas, state.subheadline, pad, textY + headH + 10f * scale, (width - pad * 2f).toInt(),
                24f * scale * state.typography.bodySizeScale, Color.argb(220, 226, 232, 240),
                resolveTypeface(state.typography.bodyFont, false), hAlign, 1.15f
            )
        }

        if (tickerH > 0f) {
            drawTickerStrip(canvas, width, height, 0f, scale, state.bottomTickerText, accent, primary)
        }
    }

    private fun drawEditorialCutout(
        canvas: Canvas,
        width: Int,
        height: Int,
        scale: Float,
        state: NewsMockupState,
        loadBmp: (String?, Int) -> Bitmap?
    ) {
        val bg = state.colors.paperBgArgb.toInt()
        val ink = state.colors.textColorArgb.toInt()
        val primary = state.colors.primaryBrandArgb.toInt()
        val accent = state.colors.breakingAccentArgb.toInt()
        val border = state.colors.borderColorArgb.toInt()

        // Desk backing + clipped paper card
        canvas.drawColor(Color.argb(255, 226, 232, 240))
        val pad = 48f * scale
        val cardRect = RectF(pad, pad, width - pad, height - pad)
        canvas.drawRoundRect(RectF(cardRect.left + 8f * scale, cardRect.top + 10f * scale, cardRect.right + 8f * scale, cardRect.bottom + 10f * scale), 10f * scale, 10f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(60, 0, 0, 0)
        })
        canvas.drawRoundRect(cardRect, 8f * scale, 8f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg })
        canvas.drawRoundRect(cardRect, 8f * scale, 8f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = border; style = Paint.Style.STROKE; strokeWidth = 2f * scale })

        val innerPad = pad + 34f * scale
        val innerW = (width - innerPad * 2f).toInt()
        var y = pad + 34f * scale

        canvas.drawText("${state.branding.publicationName}  •  ${state.kickerTag}", innerPad, y + 22f * scale, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent; textSize = 22f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        y += 38f * scale
        canvas.drawLine(innerPad, y, width - innerPad, y, Paint().apply { color = primary; strokeWidth = 3f * scale })
        y += 20f * scale

        val hAlign = resolveLayoutAlign(state.typography.textAlign)
        y += drawStaticLayoutText(
            canvas, state.headline, innerPad, y, innerW,
            46f * scale * state.typography.headlineSizeScale, ink,
            resolveTypeface(state.typography.headlineFont, true), hAlign, state.typography.lineHeightMultiplier
        ) + 12f * scale

        if (state.byline.isNotBlank()) {
            y += drawStaticLayoutText(canvas, "${state.byline}  •  ${state.branding.dateText}", innerPad, y, innerW, 20f * scale, primary, resolveTypeface(NewsFontFamily.SANS_SERIF, true), hAlign, 1.1f) + 18f * scale
        }

        if (state.visibility.showPullQuote && state.pullQuote.isNotBlank()) {
            val pqRect = RectF(innerPad, y, width - innerPad, y + 124f * scale)
            canvas.drawRect(pqRect, Paint().apply { color = Color.argb(18, Color.red(accent), Color.green(accent), Color.blue(accent)) })
            canvas.drawRect(RectF(pqRect.left, pqRect.top, pqRect.left + 8f * scale, pqRect.bottom), Paint().apply { color = accent })
            drawStaticLayoutText(canvas, state.pullQuote, innerPad + 20f * scale, y + 18f * scale, (innerW - 36f * scale).toInt(), 26f * scale, primary, resolveTypeface(NewsFontFamily.SERIF, true), hAlign, 1.15f)
            y += 142f * scale
        }

        if (state.visibility.showMainPhoto && !state.media.mainPhotoUri.isNullOrBlank()) {
            val bmp = loadBmp(state.media.mainPhotoUri, (1000 * scale).toInt())
            if (bmp != null) {
                val pRect = RectF(innerPad, y, width - innerPad, y + 260f * scale)
                canvas.save(); canvas.clipRect(pRect)
                FakeGenBitmapUtils.drawCenterCropBitmap(canvas, bmp, pRect, state.media.mainPhotoZoom, state.media.mainPhotoPanX, state.media.mainPhotoPanY)
                canvas.restore()
                y += 276f * scale
            }
        }

        val availH = (height - pad - 44f * scale - y).coerceAtLeast(60f)
        val body = state.bodyParagraphs.joinToString("\n\n")
        drawStaticLayoutTextClipped(canvas, body, innerPad, y, innerW, availH, 24f * scale * state.typography.bodySizeScale, ink, resolveTypeface(state.typography.bodyFont, false), hAlign, state.typography.lineHeightMultiplier)
    }

    private fun drawTickerStrip(
        canvas: Canvas,
        width: Int,
        height: Int,
        sideMargin: Float,
        scale: Float,
        tickerText: String,
        accentColor: Int,
        primaryColor: Int
    ) {
        val barH = 48f * scale
        val top = height - sideMargin - barH
        canvas.drawRect(sideMargin, top, width - sideMargin, top + barH, Paint().apply { color = primaryColor })
        val tagW = 110f * scale
        canvas.drawRect(sideMargin, top, sideMargin + tagW, top + barH, Paint().apply { color = accentColor })
        canvas.drawText("TICKER", sideMargin + tagW / 2f, top + 31f * scale, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 18f * scale; textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        canvas.save()
        canvas.clipRect(sideMargin + tagW + 12f * scale, top, width - sideMargin - 12f * scale, top + barH)
        canvas.drawText(tickerText, sideMargin + tagW + 18f * scale, top + 31f * scale, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 20f * scale; typeface = Typeface.MONOSPACE
        })
        canvas.restore()
    }

    private fun drawNewsprintTexture(canvas: Canvas, width: Int, height: Int, scale: Float, inkColor: Int) {
        val grainPaint = Paint().apply {
            color = Color.argb(10, Color.red(inkColor), Color.green(inkColor), Color.blue(inkColor))
            strokeWidth = 1.6f * scale
        }
        val step = (28f * scale).toInt().coerceAtLeast(14)
        var y = 0
        while (y < height) {
            var x = (y % 2) * (step / 2)
            while (x < width) {
                if (((x * 31 + y * 17) % 11) == 0) {
                    canvas.drawPoint(x.toFloat(), y.toFloat(), grainPaint)
                }
                x += step
            }
            y += step
        }
    }

    private fun resolveTypeface(family: NewsFontFamily, bold: Boolean): Typeface {
        val style = if (bold) Typeface.BOLD else Typeface.NORMAL
        return when (family) {
            NewsFontFamily.SERIF -> Typeface.create(Typeface.SERIF, style)
            NewsFontFamily.SANS_SERIF -> Typeface.create(Typeface.SANS_SERIF, style)
            NewsFontFamily.CONDENSED -> Typeface.create("sans-serif-condensed", style)
            NewsFontFamily.MONOSPACE -> Typeface.create(Typeface.MONOSPACE, style)
            NewsFontFamily.RTL_URDU -> Typeface.create(Typeface.DEFAULT, style)
        }
    }

    private fun resolveLayoutAlign(align: NewsTextAlign): Layout.Alignment = when (align) {
        NewsTextAlign.LEFT -> Layout.Alignment.ALIGN_NORMAL
        NewsTextAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
        NewsTextAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
    }

    private fun drawStaticLayoutText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        maxWidth: Int,
        textSize: Float,
        color: Int,
        typeface: Typeface,
        alignment: Layout.Alignment,
        lineMult: Float
    ): Float {
        val safeText = text.ifBlank { " " }
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.textSize = textSize
            this.typeface = typeface
        }
        val layout = StaticLayout.Builder
            .obtain(safeText, 0, safeText.length, tp, maxWidth.coerceAtLeast(60))
            .setAlignment(alignment)
            .setLineSpacing(2f, lineMult)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    private fun drawStaticLayoutTextClipped(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        maxWidth: Int,
        maxHeight: Float,
        textSize: Float,
        color: Int,
        typeface: Typeface,
        alignment: Layout.Alignment,
        lineMult: Float
    ): Float {
        val safeText = text.ifBlank { " " }
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.textSize = textSize
            this.typeface = typeface
        }
        val layout = StaticLayout.Builder
            .obtain(safeText, 0, safeText.length, tp, maxWidth.coerceAtLeast(60))
            .setAlignment(alignment)
            .setLineSpacing(2f, lineMult)
            .build()
        canvas.save()
        canvas.clipRect(x, y, x + maxWidth, y + maxHeight)
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return minOf(layout.height.toFloat(), maxHeight)
    }
}

