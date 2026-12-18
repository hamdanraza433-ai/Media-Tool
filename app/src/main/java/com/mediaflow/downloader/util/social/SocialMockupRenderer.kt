package com.mediaflow.downloader.util.social

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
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
 * High-resolution Canvas exporter for Instagram Post / Story / DM & TikTok Reel mockups.
 */
object SocialMockupRenderer {

    suspend fun exportToGallery(
        context: Context,
        state: SocialMockupState,
        format: FakeExportFormat = state.exportFormat
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var bmp: Bitmap? = null
        try {
            bmp = renderBitmap(context, state)
            val prefix = when (state.mode) {
                SocialPlatformMode.IG_POST -> "ig_post"
                SocialPlatformMode.IG_STORY -> "ig_story"
                SocialPlatformMode.IG_DM -> "ig_dm"
                SocialPlatformMode.TIKTOK_REEL -> "tiktok_reel"
            }
            FakeGenBitmapUtils.saveBitmapToGallery(context, bmp, prefix, format)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            bmp?.recycle()
        }
    }

    fun renderBitmap(context: Context, state: SocialMockupState): Bitmap {
        val (w, h) = state.aspectRatio.computeExportDimensions(state.highScaleExport)
        val scale = w / 1080f
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val cache = mutableMapOf<String, Bitmap?>()
        fun load(uri: String?, isVid: Boolean = false): Bitmap? {
            if (uri.isNullOrBlank()) return null
            val key = "$uri#$isVid"
            if (cache.containsKey(key)) return cache[key]
            return FakeGenBitmapUtils.decodeMediaBitmap(context, uri, isVid, (1200 * scale).toInt()).also { cache[key] = it }
        }

        try {
            when (state.mode) {
                SocialPlatformMode.IG_POST -> drawIgPost(canvas, w, h, scale, state, ::load)
                SocialPlatformMode.IG_STORY -> drawIgStory(canvas, w, h, scale, state, ::load)
                SocialPlatformMode.IG_DM -> drawIgDm(canvas, w, h, scale, state, ::load)
                SocialPlatformMode.TIKTOK_REEL -> drawTikTokReel(canvas, w, h, scale, state, ::load)
            }
            if (state.showWatermark) {
                FakeGenBitmapUtils.drawWatermarkBadge(canvas, w, h, "MediaFlow Creator", lightText = true)
            }
        } finally {
            cache.values.forEach { it?.recycle() }
        }
        return bmp
    }

    private fun drawIgPost(
        canvas: Canvas, w: Int, h: Int, scale: Float, state: SocialMockupState,
        load: (String?, Boolean) -> Bitmap?
    ) {
        val isDark = state.themeMode == SocialThemeMode.DARK
        val bg = if (isDark) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        val fg = if (isDark) 0xFFFFFFFF.toInt() else 0xFF0F1419.toInt()
        val sub = if (isDark) 0xFFA8A8A8.toInt() else 0xFF737373.toInt()
        canvas.drawColor(bg)

        val headerH = 128f * scale
        drawAvatar(canvas, 68f * scale, headerH / 2f, 36f * scale, load(state.avatarUri, false), state.username)
        val uPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = fg; textSize = 31f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        canvas.drawText(state.username, 124f * scale, headerH * 0.45f, uPaint)
        if (state.isVerified) {
            drawBadge(canvas, 124f * scale + uPaint.measureText(state.username) + 18f * scale, headerH * 0.37f, 13f * scale)
        }
        canvas.drawText(state.locationOrSubtitle, 124f * scale, headerH * 0.72f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = sub; textSize = 23f * scale })

        val mediaTop = headerH
        val mediaH = (h * 0.60f)
        val mediaRect = RectF(0f, mediaTop, w.toFloat(), mediaTop + mediaH)
        val mediaBmp = load(state.mediaUri, state.isVideoMedia)
        if (mediaBmp != null) {
            canvas.save(); canvas.clipRect(mediaRect)
            FakeGenBitmapUtils.drawCenterCropBitmap(canvas, mediaBmp, mediaRect)
            canvas.restore()
        } else {
            canvas.drawRect(mediaRect, Paint().apply { color = if (isDark) 0xFF1F2937.toInt() else 0xFFE2E8F0.toInt() })
            canvas.drawText("POST MEDIA PREVIEW", w / 2f, mediaRect.centerY(), TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = sub; textSize = 32f * scale; textAlign = Paint.Align.CENTER })
        }

        var y = mediaRect.bottom + 36f * scale
        drawVectorHeart(canvas, 50f * scale, y, 18f * scale, state.isLiked, if (state.isLiked) 0xFFFF3040.toInt() else fg)
        drawVectorComment(canvas, 122f * scale, y, 17f * scale, fg)
        drawVectorPaperPlane(canvas, 194f * scale, y, 17f * scale, fg)
        drawVectorBookmark(canvas, w - 52f * scale, y, 17f * scale, state.isBookmarked, fg)

        y += 52f * scale
        canvas.drawText("${state.likesCount} likes  •  ${state.commentsCount} comments", 30f * scale, y, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fg; textSize = 27f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        y += 38f * scale
        drawTextBlock(canvas, "${state.username}  ${state.caption}", 30f * scale, y, (w - 60f * scale).toInt(), 26f * scale, fg)
    }

    private fun drawIgStory(
        canvas: Canvas, w: Int, h: Int, scale: Float, state: SocialMockupState,
        load: (String?, Boolean) -> Bitmap?
    ) {
        canvas.drawColor(0xFF111827.toInt())
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val mediaBmp = load(state.mediaUri, state.isVideoMedia)
        if (mediaBmp != null) {
            FakeGenBitmapUtils.drawCenterCropBitmap(canvas, mediaBmp, rect)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), 190f * scale, Paint().apply { color = Color.argb(120, 0, 0, 0) })
        canvas.drawRoundRect(RectF(24f * scale, 28f * scale, w - 24f * scale, 35f * scale), 4f * scale, 4f * scale, Paint().apply { color = Color.WHITE })

        drawAvatar(canvas, 68f * scale, 98f * scale, 34f * scale, load(state.avatarUri, false), state.username)
        canvas.drawText("${state.username}   ${state.storyAgeText}", 118f * scale, 108f * scale, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 28f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })

        // Bottom caption + Send message bar
        if (state.caption.isNotBlank()) {
            drawTextBlock(canvas, state.caption, 42f * scale, h - 240f * scale, (w - 84f * scale).toInt(), 30f * scale, Color.WHITE, Layout.Alignment.ALIGN_CENTER)
        }
        val barRect = RectF(32f * scale, h - 110f * scale, w - 130f * scale, h - 38f * scale)
        canvas.drawRoundRect(barRect, 36f * scale, 36f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 0, 0, 0)
        })
        canvas.drawRoundRect(barRect, 36f * scale, 36f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(160, 255, 255, 255); style = Paint.Style.STROKE; strokeWidth = 2f * scale
        })
        canvas.drawText("Send message...", barRect.left + 28f * scale, barRect.centerY() + 9f * scale, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 255, 255, 255); textSize = 26f * scale
        })
        drawVectorHeart(canvas, w - 70f * scale, barRect.centerY(), 17f * scale, false, Color.WHITE)
    }

    private fun drawIgDm(
        canvas: Canvas, w: Int, h: Int, scale: Float, state: SocialMockupState,
        load: (String?, Boolean) -> Bitmap?
    ) {
        val isDark = state.themeMode == SocialThemeMode.DARK
        val bg = if (isDark) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        val fg = if (isDark) 0xFFFFFFFF.toInt() else 0xFF111827.toInt()
        val sub = if (isDark) 0xFFA1A1AA.toInt() else 0xFF71717A.toInt()
        val inBg = if (isDark) 0xFF262626.toInt() else 0xFFEFEFEF.toInt()
        val outBg = 0xFF3797F0.toInt()
        canvas.drawColor(bg)

        val headerH = 140f * scale
        drawAvatar(canvas, 82f * scale, headerH * 0.55f, 38f * scale, load(state.avatarUri, false), state.displayName)
        canvas.drawText(state.displayName, 140f * scale, headerH * 0.48f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fg; textSize = 32f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        canvas.drawText(state.username, 140f * scale, headerH * 0.78f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = sub; textSize = 24f * scale })
        canvas.drawLine(0f, headerH, w.toFloat(), headerH, Paint().apply { color = inBg; strokeWidth = 2f * scale })

        var cy = headerH + 40f * scale
        val maxBubbleW = (w * 0.68f).toInt()
        state.dmMessages.forEach { msg ->
            if (cy > h - 180f * scale) return@forEach
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 29f * scale }
            val textW = minOf(maxBubbleW, (tp.measureText(msg.text) + 48f * scale).toInt().coerceAtLeast((180 * scale).toInt()))
            val layout = StaticLayout.Builder.obtain(msg.text, 0, msg.text.length, tp, textW - (40f * scale).toInt()).build()
            val bh = layout.height + 34f * scale
            val left = if (msg.isOutgoing) w - 28f * scale - textW else 28f * scale
            val rect = RectF(left, cy, left + textW, cy + bh)
            canvas.drawRoundRect(rect, 28f * scale, 28f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (msg.isOutgoing) outBg else inBg
            })
            drawTextBlock(canvas, msg.text, left + 20f * scale, cy + 16f * scale, textW - (40f * scale).toInt(), 29f * scale, if (msg.isOutgoing) Color.WHITE else fg)
            cy += bh + 22f * scale
        }

        val inputRect = RectF(28f * scale, h - 118f * scale, w - 28f * scale, h - 42f * scale)
        canvas.drawRoundRect(inputRect, 38f * scale, 38f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = inBg })
        canvas.drawText("Message...", inputRect.left + 32f * scale, inputRect.centerY() + 9f * scale, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = sub; textSize = 27f * scale
        })
    }

    private fun drawTikTokReel(
        canvas: Canvas, w: Int, h: Int, scale: Float, state: SocialMockupState,
        load: (String?, Boolean) -> Bitmap?
    ) {
        canvas.drawColor(0xFF09090B.toInt())
        val mediaBmp = load(state.mediaUri, state.isVideoMedia)
        if (mediaBmp != null) {
            FakeGenBitmapUtils.drawCenterCropBitmap(canvas, mediaBmp, RectF(0f, 0f, w.toFloat(), h.toFloat()))
        }
        // Bottom gradient scrim
        canvas.drawRect(0f, h * 0.65f, w.toFloat(), h.toFloat(), Paint().apply { color = Color.argb(145, 0, 0, 0) })

        // Top tabs: Following | For You
        canvas.drawText("Following   |   For You", w / 2f, 76f * scale, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 30f * scale; textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })

        // Right engagement column (TikTok crisp white/rose vector glyphs)
        val rx = w - 74f * scale
        var ry = h * 0.44f
        drawAvatar(canvas, rx, ry, 42f * scale, load(state.avatarUri, false), state.username)
        canvas.drawCircle(rx, ry + 42f * scale, 13f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFE2C55.toInt() })
        ry += 108f * scale

        drawVectorHeart(canvas, rx, ry - 14f * scale, 22f * scale, state.isLiked, if (state.isLiked) 0xFFFE2C55.toInt() else Color.WHITE, fillAll = true)
        canvas.drawText(state.likesCount, rx, ry + 34f * scale, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 22f * scale; textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) })
        ry += 108f * scale

        drawVectorComment(canvas, rx, ry - 14f * scale, 20f * scale, Color.WHITE)
        canvas.drawText(state.commentsCount, rx, ry + 34f * scale, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 22f * scale; textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) })
        ry += 108f * scale

        drawVectorBookmark(canvas, rx, ry - 14f * scale, 20f * scale, state.isBookmarked, Color.WHITE)
        canvas.drawText(state.savesCount, rx, ry + 34f * scale, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 22f * scale; textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) })
        ry += 108f * scale

        drawVectorPaperPlane(canvas, rx, ry - 14f * scale, 20f * scale, Color.WHITE)
        canvas.drawText(state.sharesCount, rx, ry + 34f * scale, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 22f * scale; textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) })

        // Bottom-left handle, caption, audio marquee
        var by = h - 250f * scale
        canvas.drawText("@${state.username.removePrefix("@")}", 32f * scale, by, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 34f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        by += 22f * scale
        by += drawTextBlock(canvas, state.caption, 32f * scale, by, (w * 0.72f).toInt(), 27f * scale, Color.WHITE) + 22f * scale
        // Music note vector + audio track label
        canvas.drawCircle(44f * scale, by + 10f * scale, 7f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawLine(50f * scale, by + 10f * scale, 50f * scale, by - 12f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeWidth = 3f * scale })
        canvas.drawText(state.audioTrackLabel, 68f * scale, by + 16f * scale, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 25f * scale
        })

        // Vinyl disc bottom right
        val discCx = rx
        val discCy = by + 4f * scale
        canvas.drawCircle(discCx, discCy, 32f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1F2937.toInt() })
        canvas.drawCircle(discCx, discCy, 24f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF374151.toInt(); style = Paint.Style.STROKE; strokeWidth = 3f * scale })
        canvas.drawCircle(discCx, discCy, 11f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFE2C55.toInt() })
    }

    private fun drawAvatar(canvas: Canvas, cx: Float, cy: Float, r: Float, bmp: Bitmap?, name: String) {
        val ringShader = LinearGradient(
            cx - r, cy + r, cx + r, cy - r,
            intArrayOf(0xFFF58529.toInt(), 0xFFDD2A7B.toInt(), 0xFF8134AF.toInt()),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, r + 4.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = ringShader; style = Paint.Style.STROKE; strokeWidth = 4f
        })
        if (bmp != null) {
            val clip = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
            canvas.save(); canvas.clipPath(clip)
            FakeGenBitmapUtils.drawCenterCropBitmap(canvas, bmp, RectF(cx - r, cy - r, cx + r, cy + r))
            canvas.restore()
            return
        }
        canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE11D48.toInt() })
        val init = name.trim().take(2).uppercase().ifBlank { "M" }
        canvas.drawText(init, cx, cy + r * 0.28f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = r * 0.75f; textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
    }

    private fun drawVectorHeart(canvas: Canvas, cx: Float, cy: Float, r: Float, filled: Boolean, color: Int, fillAll: Boolean = false) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = if (filled || fillAll) Paint.Style.FILL else Paint.Style.STROKE
            strokeWidth = 3.6f
            strokeJoin = Paint.Join.ROUND
        }
        val hp = Path().apply {
            moveTo(cx, cy + r * 0.9f)
            cubicTo(cx - r * 1.45f, cy, cx - r * 0.95f, cy - r * 1.05f, cx, cy - r * 0.35f)
            cubicTo(cx + r * 0.95f, cy - r * 1.05f, cx + r * 1.45f, cy, cx, cy + r * 0.9f)
            close()
        }
        canvas.drawPath(hp, p)
    }

    private fun drawVectorComment(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; style = Paint.Style.STROKE; strokeWidth = 3.6f; strokeJoin = Paint.Join.ROUND
        }
        canvas.drawCircle(cx, cy, r * 0.9f, p)
    }

    private fun drawVectorPaperPlane(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; style = Paint.Style.STROKE; strokeWidth = 3.6f; strokeJoin = Paint.Join.ROUND
        }
        val path = Path().apply {
            moveTo(cx - r, cy - r * 0.25f)
            lineTo(cx + r, cy - r * 0.8f)
            lineTo(cx + r * 0.15f, cy + r * 0.9f)
            lineTo(cx - r * 0.15f, cy + r * 0.15f)
            close()
        }
        canvas.drawPath(path, p)
    }

    private fun drawVectorBookmark(canvas: Canvas, cx: Float, cy: Float, r: Float, filled: Boolean, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = if (filled) Paint.Style.FILL else Paint.Style.STROKE
            strokeWidth = 3.6f
            strokeJoin = Paint.Join.ROUND
        }
        val bp = Path().apply {
            moveTo(cx - r * 0.65f, cy - r * 0.9f)
            lineTo(cx + r * 0.65f, cy - r * 0.9f)
            lineTo(cx + r * 0.65f, cy + r * 0.9f)
            lineTo(cx, cy + r * 0.35f)
            lineTo(cx - r * 0.65f, cy + r * 0.9f)
            close()
        }
        canvas.drawPath(bp, p)
    }

    private fun drawBadge(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0095F6.toInt() })
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 3f; strokeCap = Paint.Cap.ROUND }
        canvas.drawPath(Path().apply {
            moveTo(cx - r * 0.4f, cy); lineTo(cx - r * 0.05f, cy + r * 0.35f); lineTo(cx + r * 0.45f, cy - r * 0.3f)
        }, p)
    }

    private fun drawTextBlock(
        canvas: Canvas, text: String, x: Float, y: Float, maxW: Int, size: Float, color: Int,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): Float {
        val safe = text.ifBlank { " " }
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; textSize = size }
        val layout = StaticLayout.Builder.obtain(safe, 0, safe.length, tp, maxW.coerceAtLeast(80))
            .setAlignment(align)
            .build()
        canvas.save(); canvas.translate(x, y); layout.draw(canvas); canvas.restore()
        return layout.height.toFloat()
    }
}

