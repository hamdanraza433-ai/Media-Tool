package com.mediaflow.downloader.util.x

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.MediaStoreUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * High-resolution (1080px wide) Canvas renderer for X (formerly Twitter) mockups,
 * supporting Single Post (detail/standalone), Thread, Profile Header + Feed, and Reply/Quote screens.
 */
object XMockupRenderer {

    const val EXPORT_WIDTH = 1080
    const val MIN_EXPORT_HEIGHT = 1920
    const val MAX_EXPORT_HEIGHT = 3600

    suspend fun exportToGallery(
        context: Context,
        state: XMockupState,
        format: XExportFormat = state.exportFormat
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var rendered: Bitmap? = null
        try {
            rendered = renderBitmap(context, state)
            val prefix = when (state.mode) {
                XMode.SINGLE_POST -> "x_post"
                XMode.THREAD -> "x_thread"
                XMode.PROFILE_FEED -> "x_profile"
                XMode.REPLY_QUOTE -> "x_reply"
            }
            val outUri = MediaStoreUtils.createMediaUri(
                context = context,
                fileName = "${prefix}_mockup.${format.extension}",
                mediaType = MediaType.IMAGE,
                mimeType = format.mimeType
            )

            val compressFormat = if (format == XExportFormat.PNG) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
            val quality = if (format == XExportFormat.PNG) 100 else 95

            if (outUri.scheme == "file") {
                val path = outUri.path ?: return@withContext Result.failure(IllegalStateException("Invalid output file path"))
                FileOutputStream(File(path)).use { out ->
                    if (!rendered.compress(compressFormat, quality, out)) {
                        return@withContext Result.failure(IllegalStateException("Bitmap compression failed"))
                    }
                    out.flush()
                }
            } else {
                val stream = context.contentResolver.openOutputStream(outUri)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to open gallery output stream"))
                stream.use { out ->
                    if (!rendered.compress(compressFormat, quality, out)) {
                        return@withContext Result.failure(IllegalStateException("Bitmap compression failed"))
                    }
                    out.flush()
                }
            }

            MediaStoreUtils.finishMediaDownload(context, outUri, format.mimeType)
            Result.success(outUri)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            rendered?.recycle()
        }
    }

    fun renderBitmap(context: Context, state: XMockupState): Bitmap {
        val decodedCache = mutableMapOf<String, Bitmap?>()
        fun getBitmap(uriStr: String?, isVideo: Boolean = false, maxDim: Int = 1080): Bitmap? {
            if (uriStr.isNullOrBlank()) return null
            val key = "$uriStr#$isVideo#$maxDim"
            if (decodedCache.containsKey(key)) return decodedCache[key]
            val bmp = decodeMediaBitmap(context, uriStr, isVideo, maxDim)
            decodedCache[key] = bmp
            return bmp
        }

        val theme = state.themeMode
        val topHeaderH = if (state.mode == XMode.PROFILE_FEED) measureProfileHeaderHeight(state.profile) else 128f
        val postLayouts = measurePosts(state, ::getBitmap)
        val totalContentH = (topHeaderH + postLayouts.sumOf { it.second.toDouble() }.toFloat() + 60f)
        val canvasHeight = totalContentH.toInt().coerceIn(MIN_EXPORT_HEIGHT, MAX_EXPORT_HEIGHT)

        val bitmap = Bitmap.createBitmap(EXPORT_WIDTH, canvasHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        try {
            canvas.drawColor(theme.backgroundArgb.toInt())

            var curY = if (state.mode == XMode.PROFILE_FEED) {
                drawProfileHeader(canvas, state.profile, theme, ::getBitmap)
            } else {
                drawXTopBar(canvas, state.mode, theme)
            }

            val connectThread = state.mode == XMode.THREAD || state.mode == XMode.REPLY_QUOTE
            postLayouts.forEachIndexed { idx, (post, measuredH) ->
                if (curY > canvasHeight) return@forEachIndexed
                val hasNextConnected = connectThread && idx < postLayouts.lastIndex &&
                    !(state.mode == XMode.SINGLE_POST)
                val isSingleFocalDetail = state.mode == XMode.SINGLE_POST && idx == 0 && post.showDetailMetrics
                drawPostCard(
                    canvas = canvas,
                    post = post,
                    topY = curY,
                    measuredHeight = measuredH,
                    theme = theme,
                    drawThreadLineBelow = hasNextConnected,
                    isFocalDetail = isSingleFocalDetail,
                    bitmapLoader = ::getBitmap
                )
                curY += measuredH
            }
        } finally {
            decodedCache.values.forEach { it?.recycle() }
        }

        return bitmap
    }

    private fun drawXTopBar(canvas: Canvas, mode: XMode, theme: XThemeMode): Float {
        val barH = 128f
        val fg = theme.primaryTextArgb.toInt()
        val cy = barH * 0.54f

        // Back arrow
        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fg
            style = Paint.Style.STROKE
            strokeWidth = 5.5f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val arrow = Path().apply {
            moveTo(64f, cy)
            lineTo(34f, cy)
            moveTo(48f, cy - 14f)
            lineTo(32f, cy)
            lineTo(48f, cy + 14f)
        }
        canvas.drawPath(arrow, arrowPaint)

        val label = when (mode) {
            XMode.THREAD -> "Thread"
            XMode.REPLY_QUOTE -> "Post"
            else -> "Post"
        }
        canvas.drawText(label, 114f, cy + 12f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fg
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })

        // Bottom hairline divider
        canvas.drawLine(0f, barH - 1f, EXPORT_WIDTH.toFloat(), barH - 1f, Paint().apply {
            color = theme.dividerArgb.toInt()
            strokeWidth = 2f
        })
        return barH
    }

    private fun measureProfileHeaderHeight(profile: XProfileConfig): Float {
        var h = 340f // Banner
        h += 116f // Overlapping avatar + Follow button row
        h += 108f // Display name + @handle
        if (profile.bioText.isNotBlank()) {
            h += measureHighlightedTextHeight(profile.bioText, 34f, EXPORT_WIDTH - 64) + 20f
        }
        if (profile.location.isNotBlank() || profile.websiteUrl.isNotBlank() || profile.joinDate.isNotBlank()) {
            h += 76f
        }
        h += 56f // Following / Followers counts
        h += 96f // Tabs strip (Posts | Replies | Highlights | Media)
        return h
    }

    private fun drawProfileHeader(
        canvas: Canvas,
        profile: XProfileConfig,
        theme: XThemeMode,
        bitmapLoader: (String?, Boolean, Int) -> Bitmap?
    ): Float {
        val fg = theme.primaryTextArgb.toInt()
        val sub = theme.secondaryTextArgb.toInt()
        val div = theme.dividerArgb.toInt()

        // 1. Banner (340px)
        val bannerRect = RectF(0f, 0f, EXPORT_WIDTH.toFloat(), 340f)
        val bannerBmp = bitmapLoader(profile.bannerImageUri, false, 1080)
        if (bannerBmp != null) {
            drawCenterCropBitmap(canvas, bannerBmp, bannerRect)
        } else {
            canvas.drawRect(bannerRect, Paint().apply { color = profile.bannerColorArgb.toInt() })
        }

        // Floating back circle on top-left of banner
        canvas.drawCircle(66f, 68f, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(135, 0, 0, 0) })
        val backPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawPath(Path().apply {
            moveTo(80f, 68f); lineTo(54f, 68f)
            moveTo(64f, 56f); lineTo(52f, 68f); lineTo(64f, 80f)
        }, backPaint)

        // 2. Overlapping Avatar
        val avatarCx = 112f
        val avatarCy = 340f
        val avatarR = 82f
        canvas.drawCircle(avatarCx, avatarCy, avatarR + 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.backgroundArgb.toInt() })
        val avatarBmp = bitmapLoader(profile.avatarUri, false, 300)
        drawAvatarCircle(canvas, avatarCx, avatarCy, avatarR, avatarBmp, profile.displayName, 0xFF1D9BF0.toInt())

        // "Edit profile" / "Follow" pill button on right
        val pillRect = RectF(EXPORT_WIDTH - 246f, 364f, EXPORT_WIDTH - 32f, 434f)
        val isDark = theme != XThemeMode.LIGHT
        canvas.drawRoundRect(pillRect, 35f, 35f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.WHITE else 0xFF0F1419.toInt()
        })
        canvas.drawText("Follow", pillRect.centerX(), pillRect.centerY() + 10f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) 0xFF0F1419.toInt() else Color.WHITE
            textSize = 31f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })

        // 3. Name + badge + handle
        var curY = 468f
        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fg
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val dName = profile.displayName.ifBlank { "User" }
        canvas.drawText(dName, 32f, curY, namePaint)
        if (profile.verification != XVerificationType.NONE) {
            drawVerifiedBadge(canvas, 32f + namePaint.measureText(dName) + 24f, curY - 14f, profile.verification, 17f)
        }

        curY += 42f
        canvas.drawText(XPresets.normalizeHandle(profile.handle), 32f, curY, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = sub
            textSize = 31f
        })
        curY += 32f

        // 4. Bio
        if (profile.bioText.isNotBlank()) {
            curY += drawHighlightedText(canvas, profile.bioText, 32f, curY, 34f, fg, EXPORT_WIDTH - 64) + 18f
        }

        // 5. Location / Link / Join date
        val metaParts = buildList {
            if (profile.location.isNotBlank()) add("📍 ${profile.location}")
            if (profile.websiteUrl.isNotBlank()) add("🔗 ${profile.websiteUrl}")
            if (profile.joinDate.isNotBlank()) add("📅 ${profile.joinDate}")
        }
        if (metaParts.isNotEmpty()) {
            val metaLine = metaParts.joinToString("   ")
            curY += drawHighlightedText(canvas, metaLine, 32f, curY, 29f, sub, EXPORT_WIDTH - 64) + 22f
        }

        // 6. Following & Followers counts
        val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fg
            textSize = 31f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = sub
            textSize = 31f
        }
        var fx = 32f
        val f1 = profile.followingCount.ifBlank { "0" }
        canvas.drawText(f1, fx, curY + 24f, boldPaint); fx += boldPaint.measureText(f1) + 8f
        canvas.drawText("Following", fx, curY + 24f, labelPaint); fx += labelPaint.measureText("Following") + 32f
        val f2 = profile.followersCount.ifBlank { "0" }
        canvas.drawText(f2, fx, curY + 24f, boldPaint); fx += boldPaint.measureText(f2) + 8f
        canvas.drawText("Followers", fx, curY + 24f, labelPaint)
        curY += 62f

        // 7. Profile Tabs Row
        val tabs = listOf("Posts", "Replies", "Highlights", "Media")
        val tabW = EXPORT_WIDTH / tabs.size.toFloat()
        tabs.forEachIndexed { idx, tab ->
            val tPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (idx == 0) fg else sub
                textSize = 31f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, if (idx == 0) Typeface.BOLD else Typeface.NORMAL)
            }
            val cx = idx * tabW + tabW / 2f
            canvas.drawText(tab, cx, curY + 46f, tPaint)
            if (idx == 0) {
                canvas.drawRoundRect(
                    RectF(cx - 54f, curY + 72f, cx + 54f, curY + 80f),
                    4f, 4f, Paint().apply { color = 0xFF1D9BF0.toInt() }
                )
            }
        }
        curY += 82f
        canvas.drawLine(0f, curY, EXPORT_WIDTH.toFloat(), curY, Paint().apply { color = div; strokeWidth = 2f })
        return curY + 2f
    }

    private fun measurePosts(
        state: XMockupState,
        bitmapLoader: (String?, Boolean, Int) -> Bitmap?
    ): List<Pair<XPostItem, Float>> {
        val list = if (state.mode == XMode.SINGLE_POST && !state.showSinglePostReplies && state.posts.isNotEmpty()) {
            listOf(state.posts.first())
        } else {
            state.posts
        }
        return list.mapIndexed { idx, item ->
            val isFocalDetail = state.mode == XMode.SINGLE_POST && idx == 0 && item.showDetailMetrics
            item to measureSinglePostHeight(item, isFocalDetail, bitmapLoader)
        }
    }

    private fun measureSinglePostHeight(
        post: XPostItem,
        isFocalDetail: Boolean,
        bitmapLoader: (String?, Boolean, Int) -> Bitmap?
    ): Float {
        val textLeft = if (isFocalDetail) 32f else 156f
        val textMaxW = (EXPORT_WIDTH - textLeft - 32f).toInt().coerceAtLeast(300)

        var h = if (isFocalDetail) 128f else 72f // Header row
        if (post.text.isNotBlank()) {
            val tSize = if (isFocalDetail) 41f else 34f
            h += measureHighlightedTextHeight(post.text, tSize, textMaxW) + 20f
        }
        h += measureMediaHeight(post, textMaxW.toFloat(), bitmapLoader)
        if (post.quotedPost != null) {
            h += 176f
        }
        if (isFocalDetail) {
            h += 70f // Timestamp & source line
            h += 66f // Focal counts summary
            h += 76f // Action bar
        } else {
            h += 68f // Inline action metrics row
        }
        return h + 20f
    }

    private fun measureMediaHeight(
        post: XPostItem,
        availW: Float,
        bitmapLoader: (String?, Boolean, Int) -> Bitmap?
    ): Float {
        return when (post.mediaType) {
            XMediaType.NONE -> 0f
            XMediaType.SINGLE_IMAGE, XMediaType.VIDEO -> {
                val bmp = bitmapLoader(post.mediaUris.firstOrNull(), post.mediaType == XMediaType.VIDEO, 900)
                val imgH = if (bmp != null && bmp.width > 0) {
                    (availW * (bmp.height.toFloat() / bmp.width.toFloat())).coerceIn(320f, 640f)
                } else {
                    420f
                }
                imgH + 22f
            }
            XMediaType.IMAGE_GRID -> 480f + 22f
            XMediaType.POLL -> (post.pollOptions.size.coerceIn(2, 4) * 76f) + 64f
            XMediaType.LINK_CARD -> (if (!post.linkImageUri.isNullOrBlank()) 280f else 0f) + 132f + 20f
        }
    }

    private fun drawPostCard(
        canvas: Canvas,
        post: XPostItem,
        topY: Float,
        measuredHeight: Float,
        theme: XThemeMode,
        drawThreadLineBelow: Boolean,
        isFocalDetail: Boolean,
        bitmapLoader: (String?, Boolean, Int) -> Bitmap?
    ) {
        val fg = theme.primaryTextArgb.toInt()
        val sub = theme.secondaryTextArgb.toInt()
        val div = theme.dividerArgb.toInt()

        val avatarCx = 82f
        val avatarCy = topY + 68f
        val avatarR = 46f

        if (drawThreadLineBelow && !isFocalDetail) {
            canvas.drawLine(
                avatarCx,
                avatarCy + avatarR + 8f,
                avatarCx,
                topY + measuredHeight + 16f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = div
                    strokeWidth = 5f
                }
            )
        }

        val avatarBmp = bitmapLoader(post.avatarUri, false, 256)
        drawAvatarCircle(canvas, avatarCx, avatarCy, avatarR, avatarBmp, post.authorName, 0xFF1D9BF0.toInt())

        val contentLeft = if (isFocalDetail) 32f else 156f
        val contentRight = EXPORT_WIDTH - 32f
        val contentW = (contentRight - contentLeft).toInt()

        if (isFocalDetail) {
            // Two-line header next to avatar
            val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fg
                textSize = 35f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(post.authorName, 148f, topY + 58f, namePaint)
            if (post.verification != XVerificationType.NONE) {
                drawVerifiedBadge(canvas, 148f + namePaint.measureText(post.authorName) + 20f, topY + 46f, post.verification, 15f)
            }
            canvas.drawText(XPresets.normalizeHandle(post.authorHandle), 148f, topY + 98f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = sub
                textSize = 30f
            })
        } else {
            // Single-line compact header: Display Name [badge] @handle · 2h
            val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fg
                textSize = 33f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(post.authorName, contentLeft, topY + 52f, namePaint)
            var hx = contentLeft + namePaint.measureText(post.authorName) + 10f
            if (post.verification != XVerificationType.NONE) {
                drawVerifiedBadge(canvas, hx + 10f, topY + 41f, post.verification, 14f)
                hx += 34f
            }
            val handleStr = "${XPresets.normalizeHandle(post.authorHandle)} · ${post.shortAgeText.ifBlank { "1h" }}"
            canvas.drawText(handleStr, hx, topY + 52f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = sub
                textSize = 31f
            })
        }

        var cursorY = if (isFocalDetail) topY + 136f else topY + 72f

        // Post body with @mention / #hashtag / URL highlighting
        if (post.text.isNotBlank()) {
            val tSize = if (isFocalDetail) 41f else 34f
            cursorY += drawHighlightedText(canvas, post.text, contentLeft, cursorY, tSize, fg, contentW) + 20f
        }

        // Media Attachment
        if (post.mediaType != XMediaType.NONE) {
            cursorY += drawPostMedia(canvas, post, contentLeft, cursorY, contentRight - contentLeft, theme, bitmapLoader)
        }

        // Embedded Quoted Post Card
        post.quotedPost?.let { qp ->
            val qRect = RectF(contentLeft, cursorY, contentRight, cursorY + 158f)
            canvas.drawRoundRect(qRect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.cardSurfaceArgb.toInt()
            })
            canvas.drawRoundRect(qRect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = div
                style = Paint.Style.STROKE
                strokeWidth = 2f
            })
            drawAvatarCircle(canvas, qRect.left + 34f, qRect.top + 36f, 18f, null, qp.authorName, 0xFF1D9BF0.toInt())
            val qName = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fg
                textSize = 27f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(qp.authorName, qRect.left + 64f, qRect.top + 44f, qName)
            var qhx = qRect.left + 64f + qName.measureText(qp.authorName) + 10f
            if (qp.verification != XVerificationType.NONE) {
                drawVerifiedBadge(canvas, qhx + 8f, qRect.top + 34f, qp.verification, 12f)
                qhx += 28f
            }
            canvas.drawText("${XPresets.normalizeHandle(qp.authorHandle)} · ${qp.timestamp}", qhx, qRect.top + 44f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = sub
                textSize = 25f
            })
            drawHighlightedText(canvas, qp.text, qRect.left + 20f, qRect.top + 66f, 28f, fg, (qRect.width() - 40f).toInt())
            cursorY += 176f
        }

        if (isFocalDetail) {
            // Timestamp · Views · Client source
            val detailMeta = buildString {
                append(post.timestampText.ifBlank { "3:14 AM · Nov 29, 2026" })
                if (post.viewsCount.isNotBlank()) append(" · ${post.viewsCount} Views")
                if (post.clientLabel.isNotBlank()) append(" · ${post.clientLabel}")
            }
            canvas.drawText(detailMeta, contentLeft, cursorY + 34f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = sub
                textSize = 29f
            })
            cursorY += 56f
            canvas.drawLine(contentLeft, cursorY, contentRight, cursorY, Paint().apply { color = div; strokeWidth = 2f })
            cursorY += 44f

            // Metrics summary bar (Reposts · Quotes · Likes · Bookmarks)
            var mx = contentLeft
            val bPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fg; textSize = 30f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val sPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = sub; textSize = 30f }
            listOf(
                post.repostsCount to "Reposts",
                post.likesCount to "Likes",
                post.bookmarksCount to "Bookmarks"
            ).forEach { (count, word) ->
                if (count.isNotBlank()) {
                    canvas.drawText(count, mx, cursorY, bPaint); mx += bPaint.measureText(count) + 8f
                    canvas.drawText(word, mx, cursorY, sPaint); mx += sPaint.measureText(word) + 28f
                }
            }
            cursorY += 24f
            canvas.drawLine(contentLeft, cursorY, contentRight, cursorY, Paint().apply { color = div; strokeWidth = 2f })
            cursorY += 46f

            drawActionMetricsRow(canvas, post, contentLeft, contentRight, cursorY, sub, showCounts = false)
        } else {
            drawActionMetricsRow(canvas, post, contentLeft, contentRight, cursorY + 32f, sub, showCounts = true)
        }

        if (!drawThreadLineBelow) {
            canvas.drawLine(0f, topY + measuredHeight - 2f, EXPORT_WIDTH.toFloat(), topY + measuredHeight - 2f, Paint().apply {
                color = div
                strokeWidth = 2f
            })
        }
    }

    private enum class MetricKind { REPLY, REPOST, LIKE, VIEWS, BOOKMARK }
    private data class MetricSlot(val kind: MetricKind, val active: Boolean, val count: String, val color: Int)

    private fun drawActionMetricsRow(
        canvas: Canvas,
        post: XPostItem,
        left: Float,
        right: Float,
        baselineY: Float,
        defaultColor: Int,
        showCounts: Boolean
    ) {
        val slots = listOf(
            MetricSlot(MetricKind.REPLY, post.isReplied, post.repliesCount, if (post.isReplied) 0xFF1D9BF0.toInt() else defaultColor),
            MetricSlot(MetricKind.REPOST, post.isReposted, post.repostsCount, if (post.isReposted) 0xFF00BA7C.toInt() else defaultColor),
            MetricSlot(MetricKind.LIKE, post.isLiked, post.likesCount, if (post.isLiked) 0xFFF91880.toInt() else defaultColor),
            MetricSlot(MetricKind.VIEWS, false, post.viewsCount, defaultColor),
            MetricSlot(MetricKind.BOOKMARK, post.isBookmarked, post.bookmarksCount, if (post.isBookmarked) 0xFF1D9BF0.toInt() else defaultColor)
        )
        val step = (right - left) / slots.size.toFloat()
        val cy = baselineY - 10f
        slots.forEachIndexed { idx, slot ->
            val x = left + idx * step
            drawVectorMetricIcon(canvas, slot.kind, slot.active, x + 13f, cy, 13f, slot.color)
            if (showCounts && slot.count.isNotBlank()) {
                val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = slot.color
                    textSize = 26f
                }
                canvas.drawText(slot.count, x + 36f, baselineY, tp)
            }
        }
    }

    private fun drawVectorMetricIcon(canvas: Canvas, kind: MetricKind, active: Boolean, cx: Float, cy: Float, r: Float, color: Int) {
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = 3f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        when (kind) {
            MetricKind.REPLY -> {
                val p = Path().apply {
                    addRoundRect(RectF(cx - r, cy - r * 0.85f, cx + r, cy + r * 0.65f), r * 0.45f, r * 0.45f, Path.Direction.CW)
                    moveTo(cx - r * 0.35f, cy + r * 0.65f)
                    lineTo(cx - r * 0.55f, cy + r * 1.1f)
                    lineTo(cx + r * 0.05f, cy + r * 0.65f)
                }
                canvas.drawPath(p, stroke)
            }
            MetricKind.REPOST -> {
                val p = Path().apply {
                    moveTo(cx - r * 0.9f, cy - r * 0.35f); lineTo(cx + r * 0.45f, cy - r * 0.35f)
                    moveTo(cx - r * 0.9f, cy - r * 0.35f); lineTo(cx - r * 0.9f, cy + r * 0.45f)
                    moveTo(cx + r * 0.15f, cy - r * 0.65f); lineTo(cx + r * 0.5f, cy - r * 0.35f); lineTo(cx + r * 0.15f, cy - r * 0.05f)
                    moveTo(cx + r * 0.9f, cy + r * 0.35f); lineTo(cx - r * 0.45f, cy + r * 0.35f)
                    moveTo(cx + r * 0.9f, cy + r * 0.35f); lineTo(cx + r * 0.9f, cy - r * 0.45f)
                    moveTo(cx - r * 0.15f, cy + r * 0.65f); lineTo(cx - r * 0.5f, cy + r * 0.35f); lineTo(cx - r * 0.15f, cy + r * 0.05f)
                }
                canvas.drawPath(p, stroke)
            }
            MetricKind.LIKE -> {
                val hp = Path().apply {
                    moveTo(cx, cy + r * 0.9f)
                    cubicTo(cx - r * 1.45f, cy, cx - r * 0.95f, cy - r * 1.05f, cx, cy - r * 0.35f)
                    cubicTo(cx + r * 0.95f, cy - r * 1.05f, cx + r * 1.45f, cy, cx, cy + r * 0.9f)
                    close()
                }
                canvas.drawPath(hp, if (active) fill else stroke)
            }
            MetricKind.VIEWS -> {
                canvas.drawLine(cx - r * 0.7f, cy + r * 0.8f, cx - r * 0.7f, cy - r * 0.1f, stroke)
                canvas.drawLine(cx - r * 0.15f, cy + r * 0.8f, cx - r * 0.15f, cy - r * 0.85f, stroke)
                canvas.drawLine(cx + r * 0.4f, cy + r * 0.8f, cx + r * 0.4f, cy + r * 0.15f, stroke)
                canvas.drawLine(cx + r * 0.95f, cy + r * 0.8f, cx + r * 0.95f, cy - r * 0.5f, stroke)
            }
            MetricKind.BOOKMARK -> {
                val bp = Path().apply {
                    moveTo(cx - r * 0.65f, cy - r * 0.9f)
                    lineTo(cx + r * 0.65f, cy - r * 0.9f)
                    lineTo(cx + r * 0.65f, cy + r * 0.9f)
                    lineTo(cx, cy + r * 0.38f)
                    lineTo(cx - r * 0.65f, cy + r * 0.9f)
                    close()
                }
                canvas.drawPath(bp, if (active) fill else stroke)
            }
        }
    }

    private fun drawPostMedia(
        canvas: Canvas,
        post: XPostItem,
        left: Float,
        topY: Float,
        availW: Float,
        theme: XThemeMode,
        bitmapLoader: (String?, Boolean, Int) -> Bitmap?
    ): Float {
        val div = theme.dividerArgb.toInt()
        val fg = theme.primaryTextArgb.toInt()
        val sub = theme.secondaryTextArgb.toInt()

        return when (post.mediaType) {
            XMediaType.NONE -> 0f
            XMediaType.SINGLE_IMAGE, XMediaType.VIDEO -> {
                val isVid = post.mediaType == XMediaType.VIDEO
                val bmp = bitmapLoader(post.mediaUris.firstOrNull(), isVid, 900)
                val imgH = if (bmp != null && bmp.width > 0) {
                    (availW * (bmp.height.toFloat() / bmp.width.toFloat())).coerceIn(320f, 640f)
                } else {
                    420f
                }
                val rect = RectF(left, topY, left + availW, topY + imgH)
                val clip = Path().apply { addRoundRect(rect, 24f, 24f, Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(clip)
                if (bmp != null) {
                    drawCenterCropBitmap(canvas, bmp, rect)
                } else {
                    canvas.drawRect(rect, Paint().apply { color = theme.cardSurfaceArgb.toInt() })
                    canvas.drawText(if (isVid) "Video Media" else "Image Attachment", rect.centerX(), rect.centerY(), TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = sub; textSize = 32f; textAlign = Paint.Align.CENTER
                    })
                }
                if (isVid) {
                    canvas.drawCircle(rect.centerX(), rect.centerY(), 52f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1D9BF0.toInt() })
                    val tri = Path().apply {
                        moveTo(rect.centerX() - 14f, rect.centerY() - 20f)
                        lineTo(rect.centerX() + 24f, rect.centerY())
                        lineTo(rect.centerX() - 14f, rect.centerY() + 20f)
                        close()
                    }
                    canvas.drawPath(tri, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                    val durBadge = RectF(rect.left + 16f, rect.bottom - 56f, rect.left + 110f, rect.bottom - 16f)
                    canvas.drawRoundRect(durBadge, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(180, 0, 0, 0) })
                    canvas.drawText(post.videoDuration.ifBlank { "1:24" }, durBadge.centerX(), durBadge.centerY() + 9f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE; textSize = 24f; textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    })
                }
                canvas.restore()
                canvas.drawRoundRect(rect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = div; style = Paint.Style.STROKE; strokeWidth = 2f })
                imgH + 22f
            }

            XMediaType.IMAGE_GRID -> {
                val gridH = 480f
                val outer = RectF(left, topY, left + availW, topY + gridH)
                val count = post.mediaUris.size.coerceIn(2, 4)
                val gap = 6f
                val clip = Path().apply { addRoundRect(outer, 24f, 24f, Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(clip)
                val cells = when (count) {
                    2 -> listOf(
                        RectF(outer.left, outer.top, outer.centerX() - gap / 2f, outer.bottom),
                        RectF(outer.centerX() + gap / 2f, outer.top, outer.right, outer.bottom)
                    )
                    3 -> listOf(
                        RectF(outer.left, outer.top, outer.centerX() - gap / 2f, outer.bottom),
                        RectF(outer.centerX() + gap / 2f, outer.top, outer.right, outer.centerY() - gap / 2f),
                        RectF(outer.centerX() + gap / 2f, outer.centerY() + gap / 2f, outer.right, outer.bottom)
                    )
                    else -> listOf(
                        RectF(outer.left, outer.top, outer.centerX() - gap / 2f, outer.centerY() - gap / 2f),
                        RectF(outer.centerX() + gap / 2f, outer.top, outer.right, outer.centerY() - gap / 2f),
                        RectF(outer.left, outer.centerY() + gap / 2f, outer.centerX() - gap / 2f, outer.bottom),
                        RectF(outer.centerX() + gap / 2f, outer.centerY() + gap / 2f, outer.right, outer.bottom)
                    )
                }
                cells.forEachIndexed { idx, cell ->
                    val bmp = bitmapLoader(post.mediaUris.getOrNull(idx), false, 600)
                    if (bmp != null) {
                        drawCenterCropBitmap(canvas, bmp, cell)
                    } else {
                        canvas.drawRect(cell, Paint().apply { color = theme.cardSurfaceArgb.toInt() })
                        canvas.drawText("Photo ${idx + 1}", cell.centerX(), cell.centerY() + 10f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = sub; textSize = 28f; textAlign = Paint.Align.CENTER
                        })
                    }
                }
                canvas.restore()
                canvas.drawRoundRect(outer, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = div; style = Paint.Style.STROKE; strokeWidth = 2f })
                gridH + 22f
            }

            XMediaType.POLL -> {
                val options = post.pollOptions.take(4)
                val maxPct = options.maxOfOrNull { it.percentage } ?: 0
                var py = topY
                options.forEach { opt ->
                    val barRect = RectF(left, py, left + availW, py + 64f)
                    val isWinner = opt.percentage == maxPct && maxPct > 0
                    val fillW = (availW * (opt.percentage.coerceIn(0, 100) / 100f)).coerceAtLeast(18f)
                    canvas.drawRoundRect(barRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = div; style = Paint.Style.STROKE; strokeWidth = 2f
                    })
                    canvas.drawRoundRect(
                        RectF(left, py, left + fillW, py + 64f),
                        14f, 14f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = if (isWinner) Color.argb(65, 29, 155, 240) else theme.cardSurfaceArgb.toInt()
                        }
                    )
                    canvas.drawText(opt.label, left + 22f, py + 42f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = fg; textSize = 29f
                        typeface = Typeface.create(Typeface.DEFAULT, if (isWinner) Typeface.BOLD else Typeface.NORMAL)
                    })
                    canvas.drawText("${opt.percentage}%", left + availW - 22f, py + 42f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = fg; textSize = 29f; textAlign = Paint.Align.RIGHT
                        typeface = Typeface.create(Typeface.DEFAULT, if (isWinner) Typeface.BOLD else Typeface.NORMAL)
                    })
                    py += 76f
                }
                val footer = "${post.pollTotalVotes} · ${post.pollStatusText}"
                canvas.drawText(footer, left, py + 26f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = sub; textSize = 27f })
                (options.size * 76f) + 64f
            }

            XMediaType.LINK_CARD -> {
                val thumbBmp = bitmapLoader(post.linkImageUri, false, 900)
                val imgH = if (thumbBmp != null) 280f else 0f
                val cardH = imgH + 132f
                val cardRect = RectF(left, topY, left + availW, topY + cardH)
                val clip = Path().apply { addRoundRect(cardRect, 24f, 24f, Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(clip)
                canvas.drawRect(cardRect, Paint().apply { color = theme.cardSurfaceArgb.toInt() })
                if (thumbBmp != null) {
                    drawCenterCropBitmap(canvas, thumbBmp, RectF(left, topY, left + availW, topY + imgH))
                }
                canvas.drawText(post.linkDomain.ifBlank { "example.com" }, left + 22f, topY + imgH + 44f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = sub; textSize = 26f
                })
                drawHighlightedText(canvas, post.linkTitle.ifBlank { "Shared Link Preview" }, left + 22f, topY + imgH + 56f, 30f, fg, (availW - 44f).toInt())
                canvas.restore()
                canvas.drawRoundRect(cardRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = div; style = Paint.Style.STROKE; strokeWidth = 2f })
                cardH + 20f
            }
        }
    }

    private fun drawVerifiedBadge(canvas: Canvas, cx: Float, cy: Float, type: XVerificationType, radius: Float) {
        if (type == XVerificationType.NONE) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = type.badgeColorArgb.toInt() }
        if (type == XVerificationType.GOLD) {
            canvas.drawRoundRect(RectF(cx - radius, cy - radius, cx + radius, cy + radius), radius * 0.35f, radius * 0.35f, paint)
        } else {
            // Authentic 8-point scalloped X checkmark burst badge
            val points = 16
            val burst = Path()
            for (i in 0 until points) {
                val angle = (i * 2.0 * Math.PI / points)
                val r = if (i % 2 == 0) radius * 1.12f else radius * 0.86f
                val px = cx + (r * cos(angle)).toFloat()
                val py = cy + (r * sin(angle)).toFloat()
                if (i == 0) burst.moveTo(px, py) else burst.lineTo(px, py)
            }
            burst.close()
            canvas.drawPath(burst, paint)
        }
        val chk = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = radius * 0.25f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(Path().apply {
            moveTo(cx - radius * 0.42f, cy)
            lineTo(cx - radius * 0.08f, cy + radius * 0.35f)
            lineTo(cx + radius * 0.48f, cy - radius * 0.35f)
        }, chk)
    }

    private fun measureHighlightedTextHeight(text: String, textSizePx: Float, maxWidthPx: Int): Float {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = textSizePx }
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, tp, maxWidthPx.coerceAtLeast(100))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1.15f)
            .build()
        return layout.height.toFloat()
    }

    private fun drawHighlightedText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        textSizePx: Float,
        baseColor: Int,
        maxWidthPx: Int
    ): Float {
        val ssb = SpannableStringBuilder(text)
        XAccentPalettes.entityRegex.findAll(text).forEach { m ->
            ssb.setSpan(ForegroundColorSpan(0xFF1D9BF0.toInt()), m.range.first, m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = baseColor
            textSize = textSizePx
        }
        val layout = StaticLayout.Builder
            .obtain(ssb, 0, ssb.length, tp, maxWidthPx.coerceAtLeast(100))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1.15f)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    private fun drawAvatarCircle(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        bitmap: Bitmap?,
        initialsSource: String,
        fallbackBg: Int
    ) {
        if (bitmap != null) {
            val dest = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
            val path = Path().apply { addCircle(cx, cy, radius, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(path)
            drawCenterCropBitmap(canvas, bitmap, dest)
            canvas.restore()
            return
        }
        canvas.drawCircle(cx, cy, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fallbackBg })
        val initials = initialsSource.trim().split(" ").filter { it.isNotBlank() }.take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }.ifBlank { "X" }
        canvas.drawText(initials, cx, cy + radius * 0.28f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = radius * 0.78f; textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
    }

    private fun drawCenterCropBitmap(canvas: Canvas, bmp: Bitmap, dest: RectF) {
        val srcW = bmp.width.toFloat()
        val srcH = bmp.height.toFloat()
        if (srcW <= 0f || srcH <= 0f) return
        val scale = max(dest.width() / srcW, dest.height() / srcH)
        val drawW = srcW * scale
        val drawH = srcH * scale
        val left = dest.centerX() - drawW / 2f
        val top = dest.centerY() - drawH / 2f
        canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
    }

    private fun decodeMediaBitmap(context: Context, uriString: String, isVideo: Boolean, maxDim: Int): Bitmap? {
        return try {
            val uri = Uri.parse(uriString)
            val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
            if (isVideo || mime.startsWith("video/")) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    val frame = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.frameAtTime
                    frame?.let { scaleDownIfNeeded(it, maxDim) }
                } finally {
                    runCatching { retriever.release() }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sampleSize = 1
                while ((bounds.outWidth / sampleSize) > maxDim * 2 || (bounds.outHeight / sampleSize) > maxDim * 2) {
                    sampleSize *= 2
                }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sampleSize })
                }?.let { scaleDownIfNeeded(it, maxDim) }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDownIfNeeded(bmp: Bitmap, maxDim: Int): Bitmap {
        val w = bmp.width
        val h = bmp.height
        if (w <= maxDim && h <= maxDim) return bmp
        val scale = min(maxDim.toFloat() / w, maxDim.toFloat() / h)
        val scaled = Bitmap.createScaledBitmap(bmp, (w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1), true)
        if (scaled !== bmp) bmp.recycle()
        return scaled
    }
}

