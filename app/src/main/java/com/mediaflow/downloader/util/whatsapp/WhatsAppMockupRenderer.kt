package com.mediaflow.downloader.util.whatsapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.MediaStoreUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Renders a high-resolution (1080 x 2160) WhatsApp screen mockup bitmap from [WhatsAppMockupState]
 * and saves it to Pictures/MediaDownloader as PNG or JPG.
 */
object WhatsAppMockupRenderer {

    const val EXPORT_WIDTH = 1080
    const val EXPORT_HEIGHT = 2160

    suspend fun exportToGallery(
        context: Context,
        state: WhatsAppMockupState,
        format: ExportImageFormat = state.exportFormat
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var rendered: Bitmap? = null
        try {
            rendered = renderBitmap(context, state)
            val prefix = when (state.mode) {
                WhatsAppMode.INDIVIDUAL_CHAT -> "wa_chat"
                WhatsAppMode.GROUP_CHAT -> "wa_group"
                WhatsAppMode.CHANNEL -> "wa_channel"
                WhatsAppMode.STATUS -> "wa_status"
            }
            val fileName = "${prefix}_mockup.${format.extension}"
            val outUri = MediaStoreUtils.createMediaUri(
                context = context,
                fileName = fileName,
                mediaType = MediaType.IMAGE,
                mimeType = format.mimeType
            )

            val compressFormat = if (format == ExportImageFormat.PNG) {
                Bitmap.CompressFormat.PNG
            } else {
                Bitmap.CompressFormat.JPEG
            }
            val quality = if (format == ExportImageFormat.PNG) 100 else 95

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

    fun renderBitmap(context: Context, state: WhatsAppMockupState): Bitmap {
        val bitmap = Bitmap.createBitmap(EXPORT_WIDTH, EXPORT_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val decodedCache = mutableMapOf<String, Bitmap?>()
        fun getBitmap(uriStr: String?, isVideo: Boolean = false, maxDim: Int = 1080): Bitmap? {
            if (uriStr.isNullOrBlank()) return null
            val key = "$uriStr#$isVideo#$maxDim"
            if (decodedCache.containsKey(key)) return decodedCache[key]
            val bmp = decodeMediaBitmap(context, uriStr, isVideo, maxDim)
            decodedCache[key] = bmp
            return bmp
        }

        try {
            if (state.mode == WhatsAppMode.STATUS) {
                drawStatusScreen(canvas, state, ::getBitmap)
            } else {
                drawChatOrChannelScreen(canvas, state, ::getBitmap)
            }
        } finally {
            decodedCache.values.forEach { it?.recycle() }
        }

        return bitmap
    }

    private fun drawSystemBar(
        canvas: Canvas,
        bar: SystemBarConfig,
        backgroundColor: Int,
        foregroundColor: Int,
        topY: Float = 0f,
        barHeight: Float = 84f
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = backgroundColor }
        canvas.drawRect(0f, topY, EXPORT_WIDTH.toFloat(), topY + barHeight, bgPaint)

        val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = foregroundColor
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cy = topY + barHeight * 0.56f
        canvas.drawText(bar.timeText.ifBlank { "9:41" }, 44f, cy + 10f, fgPaint)

        // Right cluster: Wi-Fi + Signal + Battery % + Battery icon
        var cursorX = EXPORT_WIDTH - 44f

        // Battery outline (52x26)
        val batW = 54f
        val batH = 28f
        val batLeft = cursorX - batW - 6f
        val batTop = cy - batH / 2f
        val batRect = RectF(batLeft, batTop, batLeft + batW, batTop + batH)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = foregroundColor
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(batRect, 6f, 6f, strokePaint)
        // Battery nub
        val nubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = foregroundColor }
        canvas.drawRoundRect(
            RectF(batLeft + batW + 1f, cy - 7f, batLeft + batW + 6f, cy + 7f),
            2f, 2f, nubPaint
        )
        // Battery fill
        val pct = bar.batteryPercent.coerceIn(0, 100)
        val innerMaxW = batW - 8f
        val fillColor = when {
            bar.isCharging -> 0xFF22C55EL.toInt()
            pct <= 15 -> 0xFFEF4444L.toInt()
            else -> foregroundColor
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor }
        canvas.drawRoundRect(
            RectF(batLeft + 4f, batTop + 4f, batLeft + 4f + (innerMaxW * pct / 100f), batTop + batH - 4f),
            3f, 3f, fillPaint
        )
        cursorX = batLeft - 14f

        // Battery percentage text
        val pctText = "$pct%"
        val pctPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = foregroundColor
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val pctW = pctPaint.measureText(pctText)
        canvas.drawText(pctText, cursorX - pctW, cy + 9f, pctPaint)
        cursorX -= (pctW + 22f)

        // Cellular signal bars (4 bars)
        val bars = bar.signalBars.coerceIn(0, 4)
        val barW = 7f
        val barGap = 5f
        val sigTotalW = 4 * barW + 3 * barGap
        val sigStart = cursorX - sigTotalW
        val barBottom = cy + 12f
        for (i in 0 until 4) {
            val h = 9f + i * 6f
            val left = sigStart + i * (barW + barGap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (i < bars) foregroundColor else (foregroundColor and 0x00FFFFFF) or 0x44000000
            }
            canvas.drawRoundRect(RectF(left, barBottom - h, left + barW, barBottom), 2f, 2f, paint)
        }
        cursorX = sigStart - 22f

        // Wi-Fi arcs
        if (bar.showWifi && bar.wifiBars > 0) {
            val wifiCx = cursorX - 18f
            val wifiCy = cy + 11f
            canvas.drawCircle(wifiCx, wifiCy, 3.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = foregroundColor })
            for (ring in 1..bar.wifiBars.coerceIn(1, 3)) {
                val r = ring * 10f
                val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = foregroundColor
                    style = Paint.Style.STROKE
                    strokeWidth = 3.2f
                    strokeCap = Paint.Cap.ROUND
                }
                canvas.drawArc(
                    RectF(wifiCx - r, wifiCy - r, wifiCx + r, wifiCy + r),
                    -135f, 90f, false, arcPaint
                )
            }
        }
    }

    private fun drawChatOrChannelScreen(
        canvas: Canvas,
        state: WhatsAppMockupState,
        bitmapLoader: (String?, Boolean, Int) -> Bitmap?
    ) {
        val isDark = state.themeMode == WhatsAppThemeMode.DARK
        val useClassic = state.header.useClassicTealHeader
        val headerBg = when {
            isDark -> if (useClassic) 0xFF202C33.toInt() else 0xFF0B141A.toInt()
            useClassic -> 0xFF008069.toInt()
            else -> 0xFFFFFFFF.toInt()
        }
        val statusBarBg = when {
            isDark -> if (useClassic) 0xFF202C33.toInt() else 0xFF0B141A.toInt()
            useClassic -> 0xFF006E5A.toInt()
            else -> 0xFFFFFFFF.toInt()
        }
        val headerFg = if (isDark || useClassic) 0xFFFFFFFF.toInt() else 0xFF111B21.toInt()
        val effectiveSub = WhatsAppPresets.effectiveHeaderSubtitle(state)
        val isLiveStatus = effectiveSub.equals("online", true) || effectiveSub.startsWith("typing", true) || effectiveSub.startsWith("recording", true)
        val headerSubFg = when {
            !useClassic && isLiveStatus -> if (isDark) 0xFF25D366.toInt() else 0xFF008069.toInt()
            isDark -> 0xFF8696A0.toInt()
            useClassic -> 0xFFD9ECE7.toInt()
            else -> 0xFF667781.toInt()
        }

        val systemBarH = 84f
        val headerH = 162f
        val footerH = 152f
        val chatTop = systemBarH + headerH
        val chatBottom = EXPORT_HEIGHT - footerH

        // 1. Wallpaper area
        val chatRect = RectF(0f, chatTop, EXPORT_WIDTH.toFloat(), chatBottom)
        drawWallpaper(canvas, state, chatRect, bitmapLoader)

        // 2. Measure and draw messages cleanly (anchored bottom if overflows)
        drawMessagesFeed(canvas, state, chatTop + 20f, chatBottom - 20f, bitmapLoader)

        // 3. Top status bar & WhatsApp header (drawn after feed so nothing clips over header)
        drawSystemBar(canvas, state.systemBar, statusBarBg, headerFg, 0f, systemBarH)
        drawChatHeader(canvas, state, systemBarH, headerH, headerBg, headerFg, headerSubFg, bitmapLoader)
        if (!useClassic) {
            canvas.drawLine(0f, chatTop - 1f, EXPORT_WIDTH.toFloat(), chatTop - 1f, Paint().apply {
                color = if (isDark) 0xFF202C33.toInt() else 0xFFE9EDEF.toInt()
                strokeWidth = 2f
            })
        }

        // 4. Bottom composer / channel footer bar
        drawBottomFooter(canvas, state, chatBottom, footerH, isDark)
    }

    private fun drawWallpaper(
        canvas: Canvas,
        state: WhatsAppMockupState,
        area: RectF,
        bitmapLoader: (String?, Boolean, Int) -> Bitmap?
    ) {
        val isDark = state.themeMode == WhatsAppThemeMode.DARK
        val baseColor = WhatsAppPresets.resolvedWallpaperColor(state).toInt()
        canvas.drawRect(area, Paint().apply { color = baseColor })

        when (state.wallpaperStyle) {
            WallpaperStyle.CUSTOM_IMAGE -> {
                val bmp = bitmapLoader(state.customWallpaperUri, false, 1080)
                if (bmp != null) {
                    canvas.save()
                    canvas.clipRect(area)
                    drawCenterCropBitmap(canvas, bmp, area)
                    val overlayAlpha = if (isDark) 0x55 else 0x1F
                    canvas.drawColor(Color.argb(overlayAlpha, 0, 0, 0))
                    canvas.restore()
                }
            }
            WallpaperStyle.PATTERN -> {
                canvas.save()
                canvas.clipRect(area)
                val doodlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isDark) Color.argb(20, 209, 215, 219) else Color.argb(26, 102, 88, 70)
                    style = Paint.Style.STROKE
                    strokeWidth = 2.6f
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                val step = 128f
                var row = 0
                var y = area.top - 30f
                while (y < area.bottom + step) {
                    var col = 0
                    var x = if (row % 2 == 0) 14f else -46f
                    while (x < area.right + step) {
                        val cx = x + 36f
                        val cy = y + 36f
                        val tilt = (((row * 3 + col * 5) % 5) - 2) * 14f
                        canvas.save()
                        canvas.rotate(tilt, cx, cy)
                        when ((row * 3 + col) % 8) {
                            0 -> {
                                // Speech bubble doodle
                                canvas.drawRoundRect(RectF(cx - 18f, cy - 13f, cx + 18f, cy + 11f), 7f, 7f, doodlePaint)
                                canvas.drawCircle(cx - 7f, cy - 1f, 1.5f, doodlePaint)
                                canvas.drawCircle(cx, cy - 1f, 1.5f, doodlePaint)
                                canvas.drawCircle(cx + 7f, cy - 1f, 1.5f, doodlePaint)
                            }
                            1 -> {
                                // Camera outline doodle
                                canvas.drawRoundRect(RectF(cx - 17f, cy - 11f, cx + 17f, cy + 13f), 5f, 5f, doodlePaint)
                                canvas.drawCircle(cx, cy + 1f, 6.5f, doodlePaint)
                            }
                            2 -> {
                                // Heart outline doodle
                                val hp = Path().apply {
                                    moveTo(cx, cy + 12f)
                                    cubicTo(cx - 22f, cy - 2f, cx - 14f, cy - 18f, cx, cy - 6f)
                                    cubicTo(cx + 14f, cy - 18f, cx + 22f, cy - 2f, cx, cy + 12f)
                                }
                                canvas.drawPath(hp, doodlePaint)
                            }
                            3 -> {
                                // Music eighth note doodle
                                canvas.drawCircle(cx - 6f, cy + 9f, 5.5f, doodlePaint)
                                canvas.drawCircle(cx + 10f, cy + 6f, 5.5f, doodlePaint)
                                canvas.drawLine(cx - 1f, cy + 9f, cx - 1f, cy - 12f, doodlePaint)
                                canvas.drawLine(cx + 15f, cy + 6f, cx + 15f, cy - 15f, doodlePaint)
                                canvas.drawLine(cx - 1f, cy - 12f, cx + 15f, cy - 15f, doodlePaint)
                            }
                            4 -> {
                                // Crescent moon doodle
                                canvas.drawArc(RectF(cx - 15f, cy - 15f, cx + 15f, cy + 15f), 40f, 250f, false, doodlePaint)
                                canvas.drawArc(RectF(cx - 6f, cy - 13f, cx + 16f, cy + 12f), 70f, 195f, false, doodlePaint)
                            }
                            5 -> {
                                // Smiley doodle
                                canvas.drawCircle(cx, cy, 15f, doodlePaint)
                                canvas.drawCircle(cx - 5f, cy - 4f, 1.5f, doodlePaint)
                                canvas.drawCircle(cx + 5f, cy - 4f, 1.5f, doodlePaint)
                                canvas.drawArc(RectF(cx - 8f, cy - 4f, cx + 8f, cy + 9f), 20f, 140f, false, doodlePaint)
                            }
                            6 -> {
                                // Coffee mug doodle
                                canvas.drawRoundRect(RectF(cx - 12f, cy - 8f, cx + 10f, cy + 14f), 4f, 4f, doodlePaint)
                                canvas.drawArc(RectF(cx + 8f, cy - 4f, cx + 17f, cy + 8f), -90f, 180f, false, doodlePaint)
                            }
                            else -> {
                                // 4-point sparkle / clock doodle
                                canvas.drawCircle(cx, cy, 14f, doodlePaint)
                                canvas.drawLine(cx, cy, cx, cy - 8f, doodlePaint)
                                canvas.drawLine(cx, cy, cx + 6f, cy + 3f, doodlePaint)
                            }
                        }
                        canvas.restore()
                        x += step
                        col++
                    }
                    y += step * 0.88f
                    row++
                }
                canvas.restore()
            }
            WallpaperStyle.SOLID -> Unit
        }
    }

    private fun drawChatHeader(
        canvas: Canvas,
        state: WhatsAppMockupState,
        topY: Float,
        height: Float,
        bgColor: Int,
        fgColor: Int,
        subFgColor: Int,
        bitmapLoader: (String?, Boolean, Int) -> Bitmap?
    ) {
        canvas.drawRect(0f, topY, EXPORT_WIDTH.toFloat(), topY + height, Paint().apply { color = bgColor })
        val cy = topY + height * 0.5f

        // Back arrow
        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgColor
            style = Paint.Style.STROKE
            strokeWidth = 6f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val arrowPath = Path().apply {
            moveTo(64f, cy)
            lineTo(34f, cy)
            moveTo(48f, cy - 15f)
            lineTo(32f, cy)
            lineTo(48f, cy + 15f)
        }
        canvas.drawPath(arrowPath, arrowPaint)

        // Avatar circle
        val avatarCx = 138f
        val avatarR = 46f
        val avatarBmp = bitmapLoader(state.header.avatarUri, false, 256)
        drawAvatarCircle(
            canvas = canvas,
            cx = avatarCx,
            cy = cy,
            radius = avatarR,
            bitmap = avatarBmp,
            initialsSource = state.header.title,
            fallbackBg = if (state.mode == WhatsAppMode.GROUP_CHAT) 0xFF00A884.toInt() else 0xFF475569.toInt()
        )

        // Action icons on right
        val iconColor = fgColor
        var rightX = EXPORT_WIDTH - 46f
        // Overflow 3 dots
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = iconColor }
        canvas.drawCircle(rightX, cy - 16f, 4.5f, dotPaint)
        canvas.drawCircle(rightX, cy, 4.5f, dotPaint)
        canvas.drawCircle(rightX, cy + 16f, 4.5f, dotPaint)
        rightX -= 76f

        if (state.mode == WhatsAppMode.CHANNEL) {
            // Notification bell outline
            val bellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = iconColor
                style = Paint.Style.STROKE
                strokeWidth = 4.5f
            }
            canvas.drawArc(RectF(rightX - 16f, cy - 18f, rightX + 16f, cy + 12f), 180f, 180f, false, bellPaint)
            canvas.drawLine(rightX - 20f, cy + 10f, rightX + 20f, cy + 10f, bellPaint)
            rightX -= 64f
        } else {
            if (state.header.showVoiceCall) {
                val phonePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = iconColor
                    style = Paint.Style.STROKE
                    strokeWidth = 5f
                    strokeCap = Paint.Cap.ROUND
                }
                canvas.drawArc(RectF(rightX - 18f, cy - 18f, rightX + 18f, cy + 18f), 25f, 155f, false, phonePaint)
                rightX -= 76f
            }
            if (state.header.showVideoCall) {
                val vidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = iconColor
                    style = Paint.Style.STROKE
                    strokeWidth = 4.5f
                }
                canvas.drawRoundRect(RectF(rightX - 24f, cy - 14f, rightX + 10f, cy + 14f), 6f, 6f, vidPaint)
                val tri = Path().apply {
                    moveTo(rightX + 12f, cy - 6f)
                    lineTo(rightX + 26f, cy - 14f)
                    lineTo(rightX + 26f, cy + 14f)
                    lineTo(rightX + 12f, cy + 6f)
                    close()
                }
                canvas.drawPath(tri, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = iconColor })
                rightX -= 64f
            }
        }

        // Title + optional verified badge + subtitle
        val textLeft = avatarCx + avatarR + 22f
        val maxTitleW = (rightX - textLeft - 16f).coerceAtLeast(180f)
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgColor
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        var titleStr = state.header.title.ifBlank { "WhatsApp" }
        val badgeSpace = if (state.mode == WhatsAppMode.CHANNEL && state.header.isVerifiedChannel) 46f else 0f
        if (titlePaint.measureText(titleStr) > maxTitleW - badgeSpace) {
            while (titleStr.length > 3 && titlePaint.measureText("$titleStr...") > maxTitleW - badgeSpace) {
                titleStr = titleStr.dropLast(1)
            }
            titleStr += "..."
        }
        canvas.drawText(titleStr, textLeft, cy - 8f, titlePaint)

        if (state.mode == WhatsAppMode.CHANNEL && state.header.isVerifiedChannel) {
            val badgeCx = textLeft + titlePaint.measureText(titleStr) + 22f
            val badgeCy = cy - 22f
            canvas.drawCircle(badgeCx, badgeCy, 15f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF22C55E.toInt() })
            val chk = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 4f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val p = Path().apply {
                moveTo(badgeCx - 6f, badgeCy)
                lineTo(badgeCx - 1f, badgeCy + 5f)
                lineTo(badgeCx + 7f, badgeCy - 5f)
            }
            canvas.drawPath(p, chk)
        }

        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subFgColor
            textSize = 31f
        }
        var subStr = WhatsAppPresets.effectiveHeaderSubtitle(state)
        if (subPaint.measureText(subStr) > maxTitleW) {
            while (subStr.length > 3 && subPaint.measureText("$subStr...") > maxTitleW) {
                subStr = subStr.dropLast(1)
            }
            subStr += "..."
        }
        canvas.drawText(subStr, textLeft, cy + 32f, subPaint)
    }

    private fun drawMessagesFeed(
        canvas: Canvas,
        state: WhatsAppMockupState,
        topY: Float,
        bottomY: Float,
        bitmapLoader: (String?, Boolean, Int) -> Bitmap?
    ) {
        if (state.messages.isEmpty()) return

        canvas.save()
        canvas.clipRect(0f, topY - 12f, EXPORT_WIDTH.toFloat(), bottomY + 12f)

        val isDark = state.themeMode == WhatsAppThemeMode.DARK
        val maxBubbleW = if (state.mode == WhatsAppMode.CHANNEL) 960f else 810f
        val showDatePill = state.dateDividerText.isNotBlank() && state.mode != WhatsAppMode.STATUS
        val dateChipH = if (showDatePill) 64f else 0f

        val measured = state.messages.map { item ->
            val h = measureMessageHeight(item, state.mode, maxBubbleW, bitmapLoader)
            item to h
        }
        val gap = 20f
        val totalHeight = dateChipH + measured.sumOf { it.second.toDouble() }.toFloat() + gap * (measured.size - 1).coerceAtLeast(0)
        val viewportH = bottomY - topY

        var curY = if (totalHeight > viewportH) {
            bottomY - totalHeight
        } else {
            topY + 10f
        }

        if (showDatePill && curY >= topY - 20f) {
            val dpPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) 0xFF8696A0.toInt() else 0xFF54656F.toInt()
                textSize = 26f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val pillW = (dpPaint.measureText(state.dateDividerText) + 56f).coerceAtLeast(140f)
            val pillRect = RectF((EXPORT_WIDTH - pillW) / 2f, curY, (EXPORT_WIDTH + pillW) / 2f, curY + 46f)
            canvas.drawRoundRect(pillRect, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) 0xFF182229.toInt() else 0xFFFFFFFF.toInt()
            })
            canvas.drawText(state.dateDividerText, pillRect.centerX(), pillRect.centerY() + 9f, dpPaint)
            curY += dateChipH
        }

        for ((item, h) in measured) {
            if (curY + h >= topY - 40f && curY <= bottomY + 40f) {
                drawSingleMessageBubble(canvas, state, item, curY, h, maxBubbleW, isDark, bitmapLoader)
            }
            curY += h + gap
        }

        canvas.restore()
    }

    private fun measureMessageHeight(
        item: WhatsAppMessageItem,
        mode: WhatsAppMode,
        maxBubbleW: Float,
        bitmapLoader: (String?, Boolean, Int) -> Bitmap?
    ): Float {
        val innerPadH = 26f
        val textMaxW = (maxBubbleW - innerPadH * 2).toInt().coerceAtLeast(240)
        var h = 22f // top padding

        if (item.isPinned) h += 38f
        if ((mode == WhatsAppMode.GROUP_CHAT && item.role == MessageRole.INCOMING) || mode == WhatsAppMode.CHANNEL) {
            if (item.senderName.isNotBlank()) h += 40f
        }
        if (item.replyToText.isNotBlank()) {
            h += 108f
        }

        when (item.contentType) {
            MessageContentType.IMAGE -> {
                val bmp = bitmapLoader(item.attachmentUri, item.isVideoAttachment, 800)
                val imgW = maxBubbleW - 24f
                val imgH = if (bmp != null && bmp.width > 0) {
                    (imgW * (bmp.height.toFloat() / bmp.width.toFloat())).coerceIn(280f, 620f)
                } else {
                    380f
                }
                h += imgH + 16f
                if (item.text.isNotBlank()) {
                    h += measureStaticTextHeight(item.text, 35f, textMaxW) + 12f
                }
            }
            MessageContentType.VOICE_NOTE -> {
                h += 116f
            }
            MessageContentType.DOCUMENT -> {
                h += 136f
                if (item.text.isNotBlank()) {
                    h += measureStaticTextHeight(item.text, 35f, textMaxW) + 12f
                }
            }
            MessageContentType.TEXT -> {
                val body = item.text.ifBlank { " " }
                h += measureStaticTextHeight(body, 36f, textMaxW) + 8f
            }
        }

        h += 42f // timestamp + ticks row
        if (mode == WhatsAppMode.CHANNEL && item.channelReactions.isNotBlank()) {
            h += 54f
        }
        return h + 14f
    }

    private fun drawSingleMessageBubble(
        canvas: Canvas,
        state: WhatsAppMockupState,
        item: WhatsAppMessageItem,
        topY: Float,
        measuredHeight: Float,
        maxBubbleW: Float,
        isDark: Boolean,
        bitmapLoader: (String?, Boolean, Int) -> Bitmap?
    ) {
        val isChannel = state.mode == WhatsAppMode.CHANNEL
        val isOutgoing = !isChannel && item.role == MessageRole.OUTGOING

        val bubbleBg = when {
            isOutgoing && isDark -> 0xFF005C4B.toInt()
            isOutgoing -> 0xFFD9FDD3.toInt()
            isDark -> 0xFF202C33.toInt()
            else -> 0xFFFFFFFF.toInt()
        }
        val textColor = if (isDark) 0xFFE9EDEF.toInt() else 0xFF111B21.toInt()
        val metaColor = if (isDark) 0xFF8696A0.toInt() else 0xFF667781.toInt()
        val innerPadH = 26f

        val reactionH = if (isChannel && item.channelReactions.isNotBlank()) 54f else 0f
        val bubbleHeight = measuredHeight - reactionH

        // Compute horizontal width tightly for short text bubbles, full width for media/channel/docs
        val desiredWidth: Float = if (isChannel) {
            maxBubbleW
        } else if (item.contentType == MessageContentType.IMAGE ||
            item.contentType == MessageContentType.DOCUMENT ||
            item.contentType == MessageContentType.VOICE_NOTE ||
            item.replyToText.isNotBlank()
        ) {
            maxBubbleW
        } else {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 36f }
            val lineW = tp.measureText(item.text) + innerPadH * 2 + 120f
            val senderW = if (state.mode == WhatsAppMode.GROUP_CHAT && !isOutgoing) tp.measureText(item.senderName) + 60f else 0f
            maxOf(290f, lineW, senderW).coerceAtMost(maxBubbleW)
        }

        val leftX = when {
            isChannel -> (EXPORT_WIDTH - desiredWidth) / 2f
            isOutgoing -> EXPORT_WIDTH - 28f - desiredWidth
            else -> 28f
        }
        val bubbleRect = RectF(leftX, topY, leftX + desiredWidth, topY + bubbleHeight)

        // Subtle drop shadow
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.argb(40, 0, 0, 0) else Color.argb(26, 0, 0, 0)
        }
        canvas.drawRoundRect(
            RectF(bubbleRect.left, bubbleRect.top + 3f, bubbleRect.right, bubbleRect.bottom + 3f),
            24f, 24f, shadowPaint
        )

        val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bubbleBg }
        canvas.drawRoundRect(bubbleRect, 24f, 24f, bubblePaint)

        // Smooth curved Bezier speech-bubble tail on top corner (real WhatsApp shape)
        if (!isChannel) {
            val tail = Path().apply {
                if (isOutgoing) {
                    moveTo(bubbleRect.right - 22f, bubbleRect.top)
                    lineTo(bubbleRect.right + 16f, bubbleRect.top)
                    quadTo(bubbleRect.right + 20f, bubbleRect.top + 3f, bubbleRect.right + 12f, bubbleRect.top + 12f)
                    lineTo(bubbleRect.right - 2f, bubbleRect.top + 30f)
                } else {
                    moveTo(bubbleRect.left + 22f, bubbleRect.top)
                    lineTo(bubbleRect.left - 16f, bubbleRect.top)
                    quadTo(bubbleRect.left - 20f, bubbleRect.top + 3f, bubbleRect.left - 12f, bubbleRect.top + 12f)
                    lineTo(bubbleRect.left + 2f, bubbleRect.top + 30f)
                }
                close()
            }
            canvas.drawPath(tail, bubblePaint)
        }

        var cursorY = bubbleRect.top + 22f
        val contentLeft = bubbleRect.left + innerPadH
        val contentW = (desiredWidth - innerPadH * 2).toInt().coerceAtLeast(180)

        if (item.isPinned) {
            val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF00A884.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 3f
                strokeCap = Paint.Cap.ROUND
            }
            val px = contentLeft + 10f
            val py = cursorY + 12f
            canvas.drawCircle(px, py - 4f, 6f, pinPaint)
            canvas.drawLine(px, py + 2f, px, py + 11f, pinPaint)
            canvas.drawText("Pinned", contentLeft + 26f, cursorY + 20f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF00A884.toInt()
                textSize = 25f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            })
            cursorY += 38f
        }

        if ((state.mode == WhatsAppMode.GROUP_CHAT && !isOutgoing) || isChannel) {
            if (item.senderName.isNotBlank()) {
                val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isChannel) 0xFF00A884.toInt() else item.senderColorArgb.toInt()
                    textSize = 31f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                canvas.drawText(item.senderName, contentLeft, cursorY + 26f, namePaint)
                cursorY += 40f
            }
        }

        if (item.replyToText.isNotBlank()) {
            val quoteBg = if (isDark) Color.argb(55, 0, 0, 0) else Color.argb(18, 0, 0, 0)
            val quoteRect = RectF(contentLeft, cursorY, bubbleRect.right - innerPadH, cursorY + 94f)
            canvas.drawRoundRect(quoteRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = quoteBg })
            canvas.drawRoundRect(
                RectF(quoteRect.left, quoteRect.top, quoteRect.left + 9f, quoteRect.bottom),
                4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF00A884.toInt() }
            )
            val qSender = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF00A884.toInt()
                textSize = 27f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(item.replyToSender.ifBlank { "Reply" }, quoteRect.left + 20f, quoteRect.top + 34f, qSender)

            val qText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = metaColor
                textSize = 27f
            }
            var preview = item.replyToText.replace('\n', ' ')
            val maxQ = (quoteRect.width() - 32f).coerceAtLeast(100f)
            if (qText.measureText(preview) > maxQ) {
                while (preview.length > 3 && qText.measureText("$preview...") > maxQ) {
                    preview = preview.dropLast(1)
                }
                preview += "..."
            }
            canvas.drawText(preview, quoteRect.left + 20f, quoteRect.top + 72f, qText)
            cursorY += 108f
        }

        when (item.contentType) {
            MessageContentType.IMAGE -> {
                val bmp = bitmapLoader(item.attachmentUri, item.isVideoAttachment, 800)
                val imgLeft = bubbleRect.left + 12f
                val imgRight = bubbleRect.right - 12f
                val imgW = imgRight - imgLeft
                val imgH = if (bmp != null && bmp.width > 0) {
                    (imgW * (bmp.height.toFloat() / bmp.width.toFloat())).coerceIn(280f, 620f)
                } else {
                    380f
                }
                val imgRect = RectF(imgLeft, cursorY, imgRight, cursorY + imgH)
                val clipPath = Path().apply { addRoundRect(imgRect, 18f, 18f, Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(clipPath)
                if (bmp != null) {
                    drawCenterCropBitmap(canvas, bmp, imgRect)
                } else {
                    canvas.drawRect(imgRect, Paint().apply { color = if (isDark) 0xFF2A3942.toInt() else 0xFFD9E2EC.toInt() })
                    val ph = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = metaColor
                        textSize = 32f
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText("Photo Attachment", imgRect.centerX(), imgRect.centerY() + 10f, ph)
                }
                if (item.isVideoAttachment) {
                    canvas.drawCircle(imgRect.centerX(), imgRect.centerY(), 46f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(150, 0, 0, 0)
                    })
                    val playPath = Path().apply {
                        moveTo(imgRect.centerX() - 12f, imgRect.centerY() - 18f)
                        lineTo(imgRect.centerX() + 20f, imgRect.centerY())
                        lineTo(imgRect.centerX() - 12f, imgRect.centerY() + 18f)
                        close()
                    }
                    canvas.drawPath(playPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                }
                canvas.restore()
                cursorY += imgH + 16f

                if (item.text.isNotBlank()) {
                    cursorY += drawStaticText(canvas, item.text, contentLeft, cursorY, 35f, textColor, contentW) + 12f
                }
            }

            MessageContentType.VOICE_NOTE -> {
                val playCx = contentLeft + 34f
                val playCy = cursorY + 42f
                val tri = Path().apply {
                    moveTo(playCx - 10f, playCy - 16f)
                    lineTo(playCx + 18f, playCy)
                    lineTo(playCx - 10f, playCy + 16f)
                    close()
                }
                canvas.drawPath(tri, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = metaColor })

                // Sender avatar + green/blue mic badge on right side (real WhatsApp voice note layout)
                val vAvatarR = 34f
                val vAvatarCx = bubbleRect.right - innerPadH - vAvatarR
                val vAvatarCy = playCy + 4f
                val senderBmp = if (!isOutgoing) bitmapLoader(state.header.avatarUri, false, 160) else null
                drawAvatarCircle(
                    canvas, vAvatarCx, vAvatarCy, vAvatarR, senderBmp,
                    if (isOutgoing) "Me" else item.senderName.ifBlank { state.header.title },
                    if (isOutgoing) 0xFF00A884.toInt() else item.senderColorArgb.toInt()
                )
                // Mic badge overlay
                val micBadgeCx = vAvatarCx - vAvatarR + 6f
                val micBadgeCy = vAvatarCy + vAvatarR - 8f
                canvas.drawCircle(micBadgeCx, micBadgeCy, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bubbleBg })
                val micTint = if (item.deliveryStatus == DeliveryStatus.DOUBLE_BLUE_TICK && isOutgoing) 0xFF53BDEB.toInt() else 0xFF1DAB61.toInt()
                canvas.drawRoundRect(RectF(micBadgeCx - 4f, micBadgeCy - 8f, micBadgeCx + 4f, micBadgeCy + 3f), 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = micTint })
                canvas.drawLine(micBadgeCx, micBadgeCy + 3f, micBadgeCx, micBadgeCy + 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = micTint; strokeWidth = 2.5f })

                // Waveform bars + blue scrubber playhead dot
                val waveStart = playCx + 38f
                val waveEnd = vAvatarCx - vAvatarR - 26f
                val bars = item.voiceWaveform.ifEmpty { WhatsAppPalettes.defaultWaveform }
                val step = ((waveEnd - waveStart) / bars.size.coerceAtLeast(1)).coerceAtLeast(9f)
                val playedSplit = bars.size / 3
                var scrubberX = waveStart + playedSplit * step
                bars.forEachIndexed { idx, amp ->
                    val bx = waveStart + idx * step
                    if (bx < waveEnd) {
                        val bh = (12f + amp.coerceIn(0.15f, 1f) * 42f)
                        val barColor = if (idx < playedSplit) 0xFF53BDEB.toInt() else metaColor
                        canvas.drawRoundRect(
                            RectF(bx, playCy - bh / 2f, bx + (step * 0.50f).coerceAtMost(7f), playCy + bh / 2f),
                            4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = barColor }
                        )
                    }
                }
                canvas.drawCircle(scrubberX.coerceAtMost(waveEnd - 6f), playCy, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF53BDEB.toInt()
                })

                val durPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = metaColor
                    textSize = 25f
                }
                canvas.drawText(item.voiceDuration.ifBlank { "0:24" }, waveStart, playCy + 46f, durPaint)
                cursorY += 112f
            }

            MessageContentType.DOCUMENT -> {
                val docBg = if (isDark) Color.argb(60, 0, 0, 0) else Color.argb(18, 0, 0, 0)
                val docRect = RectF(contentLeft, cursorY, bubbleRect.right - innerPadH, cursorY + 120f)
                canvas.drawRoundRect(docRect, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = docBg })

                val badgeRect = RectF(docRect.left + 16f, docRect.top + 20f, docRect.left + 80f, docRect.bottom - 20f)
                canvas.drawRoundRect(badgeRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFDC2626.toInt() })
                canvas.drawText("PDF", badgeRect.left + 11f, badgeRect.centerY() + 9f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 23f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                })

                val docTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textColor
                    textSize = 31f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                var dName = item.documentName.ifBlank { "Document.pdf" }
                val maxDocW = (docRect.width() - 116f).coerceAtLeast(100f)
                if (docTitlePaint.measureText(dName) > maxDocW) {
                    while (dName.length > 3 && docTitlePaint.measureText("$dName...") > maxDocW) dName = dName.dropLast(1)
                    dName += "..."
                }
                canvas.drawText(dName, badgeRect.right + 18f, docRect.top + 52f, docTitlePaint)
                canvas.drawText(item.documentMeta.ifBlank { "PDF Document" }, badgeRect.right + 18f, docRect.top + 92f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = metaColor
                    textSize = 25f
                })
                cursorY += 136f

                if (item.text.isNotBlank()) {
                    cursorY += drawStaticText(canvas, item.text, contentLeft, cursorY, 35f, textColor, contentW) + 12f
                }
            }

            MessageContentType.TEXT -> {
                cursorY += drawStaticText(canvas, item.text.ifBlank { " " }, contentLeft, cursorY, 36f, textColor, contentW)
            }
        }

        // Bottom timestamp + Edited + Delivery ticks
        val metaY = bubbleRect.bottom - 20f
        var rightCursor = bubbleRect.right - 22f
        if (!isChannel && isOutgoing && item.deliveryStatus != DeliveryStatus.NONE) {
            val tickColor = if (item.deliveryStatus == DeliveryStatus.DOUBLE_BLUE_TICK) 0xFF53BDEB.toInt() else metaColor
            val isDouble = item.deliveryStatus != DeliveryStatus.SINGLE_TICK
            drawTicks(canvas, rightCursor - (if (isDouble) 38f else 22f), metaY - 12f, tickColor, isDouble)
            rightCursor -= if (isDouble) 48f else 30f
        }

        val timePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = metaColor
            textSize = 25f
        }
        val metaStr = buildString {
            if (item.isEdited) append("Edited  ")
            append(item.timestamp.ifBlank { "9:41 AM" })
        }
        val timeW = timePaint.measureText(metaStr)
        canvas.drawText(metaStr, rightCursor - timeW, metaY, timePaint)

        // Optional Channel Reaction Pills
        if (isChannel && item.channelReactions.isNotBlank()) {
            val pillRect = RectF(bubbleRect.left + 14f, bubbleRect.bottom - 6f, bubbleRect.left + 440f, bubbleRect.bottom + 42f)
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) 0xFF1F2C34.toInt() else 0xFFFFFFFF.toInt()
            }
            canvas.drawRoundRect(pillRect, 24f, 24f, pillPaint)
            canvas.drawText(item.channelReactions, pillRect.left + 20f, pillRect.centerY() + 9f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = 26f
            })
        }
    }

    private fun drawTicks(canvas: Canvas, x: Float, y: Float, color: Int, isDouble: Boolean) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = 3.6f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val path1 = Path().apply {
            moveTo(x, y + 6f)
            lineTo(x + 7f, y + 13f)
            lineTo(x + 20f, y - 2f)
        }
        canvas.drawPath(path1, p)
        if (isDouble) {
            val path2 = Path().apply {
                moveTo(x + 11f, y + 8f)
                lineTo(x + 17f, y + 13f)
                lineTo(x + 30f, y - 2f)
            }
            canvas.drawPath(path2, p)
        }
    }

    private fun drawBottomFooter(
        canvas: Canvas,
        state: WhatsAppMockupState,
        topY: Float,
        height: Float,
        isDark: Boolean
    ) {
        val footerBg = if (isDark) 0xFF0B141A.toInt() else 0x00000000
        if (footerBg != 0) {
            canvas.drawRect(0f, topY, EXPORT_WIDTH.toFloat(), topY + height, Paint().apply { color = footerBg })
        }

        if (state.mode == WhatsAppMode.CHANNEL) {
            val barRect = RectF(28f, topY + 24f, EXPORT_WIDTH - 28f, topY + 118f)
            canvas.drawRoundRect(barRect, 50f, 50f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) 0xFF202C33.toInt() else 0xFFFFFFFF.toInt()
            })
            val label = "Only channel admins can send updates"
            canvas.drawText(label, barRect.centerX(), barRect.centerY() + 10f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) 0xFF8696A0.toInt() else 0xFF667781.toInt()
                textSize = 30f
                textAlign = Paint.Align.CENTER
            })
            return
        }

        val micR = 54f
        val micCx = EXPORT_WIDTH - 22f - micR
        val micCy = topY + height * 0.48f
        val inputRect = RectF(22f, micCy - 52f, micCx - micR - 18f, micCy + 52f)

        canvas.drawRoundRect(inputRect, 52f, 52f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) 0xFF2A3942.toInt() else 0xFFFFFFFF.toInt()
        })

        val hintPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) 0xFF8696A0.toInt() else 0xFF667781.toInt()
            textSize = 36f
        }
        canvas.drawCircle(inputRect.left + 48f, micCy, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = hintPaint.color
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
        })
        canvas.drawText("Message", inputRect.left + 90f, micCy + 12f, hintPaint)

        // Green circular Mic button
        canvas.drawCircle(micCx, micCy, micR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF00A884.toInt() })
        val micIconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(micCx - 11f, micCy - 24f, micCx + 11f, micCy + 6f), 11f, 11f, micIconPaint)
        canvas.drawArc(
            RectF(micCx - 20f, micCy - 10f, micCx + 20f, micCy + 18f),
            0f, 180f, false,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 4.5f
            }
        )
        canvas.drawLine(micCx, micCy + 18f, micCx, micCy + 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeWidth = 4.5f
        })
    }

    private fun drawStatusScreen(
        canvas: Canvas,
        state: WhatsAppMockupState,
        bitmapLoader: (String?, Boolean, Int) -> Bitmap?
    ) {
        val status = state.status
        val isText = status.statusType == StatusType.TEXT
        val bgInt = if (isText) status.backgroundColorArgb.toInt() else 0xFF000000.toInt()
        canvas.drawRect(0f, 0f, EXPORT_WIDTH.toFloat(), EXPORT_HEIGHT.toFloat(), Paint().apply { color = bgInt })

        // Top system bar over translucent scrim
        drawSystemBar(canvas, state.systemBar, Color.argb(60, 0, 0, 0), Color.WHITE, 0f, 84f)

        // Media background if media status
        if (!isText) {
            val mediaBmp = bitmapLoader(status.mediaUri, status.isVideoMedia, 1080)
            val mediaRect = RectF(0f, 84f, EXPORT_WIDTH.toFloat(), EXPORT_HEIGHT - 120f)
            if (mediaBmp != null) {
                drawFitCenterBitmap(canvas, mediaBmp, mediaRect)
            } else {
                canvas.drawRect(mediaRect, Paint().apply { color = 0xFF1F2937.toInt() })
                canvas.drawText("Select Image or Video for Status", EXPORT_WIDTH / 2f, mediaRect.centerY(), TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF94A3B8.toInt()
                    textSize = 40f
                    textAlign = Paint.Align.CENTER
                })
            }
            if (status.isVideoMedia) {
                canvas.drawCircle(EXPORT_WIDTH / 2f, mediaRect.centerY(), 68f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(145, 0, 0, 0)
                })
                val tri = Path().apply {
                    moveTo(EXPORT_WIDTH / 2f - 18f, mediaRect.centerY() - 28f)
                    lineTo(EXPORT_WIDTH / 2f + 30f, mediaRect.centerY())
                    lineTo(EXPORT_WIDTH / 2f - 18f, mediaRect.centerY() + 28f)
                    close()
                }
                canvas.drawPath(tri, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            }
        }

        // Story progress bar segments
        val barTop = 102f
        val barPad = 24f
        val seg1W = (EXPORT_WIDTH - barPad * 2 - 14f) * 0.5f
        canvas.drawRoundRect(RectF(barPad, barTop, barPad + seg1W, barTop + 8f), 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
        })
        canvas.drawRoundRect(RectF(barPad + seg1W + 14f, barTop, EXPORT_WIDTH - barPad, barTop + 8f), 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(100, 255, 255, 255)
        })

        // Status Header (Avatar + Name + Timestamp)
        val headerCy = 180f
        val avatarBmp = bitmapLoader(status.avatarUri ?: state.header.avatarUri, false, 256)
        drawAvatarCircle(canvas, 94f, headerCy, 44f, avatarBmp, status.userName, 0xFF00A884.toInt())

        canvas.drawText(status.userName.ifBlank { "My Status" }, 158f, headerCy - 6f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 38f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        canvas.drawText(status.timestamp.ifBlank { "Today, 9:30 AM" }, 158f, headerCy + 32f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 255, 255, 255)
            textSize = 29f
        })

        // Centered Text Status content
        if (isText) {
            val tf = when (status.fontStyle) {
                StatusFontStyle.SANS -> Typeface.DEFAULT
                StatusFontStyle.SERIF -> Typeface.SERIF
                StatusFontStyle.BOLD_DISPLAY -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                StatusFontStyle.MONOSPACE -> Typeface.MONOSPACE
            }
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 68f
                typeface = tf
            }
            val layout = StaticLayout.Builder
                .obtain(status.textContent.ifBlank { " " }, 0, status.textContent.ifBlank { " " }.length, tp, 880)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(12f, 1.15f)
                .build()
            val maxAreaCenterY = if (status.showViewerSheet && status.viewers.isNotEmpty()) 960f else EXPORT_HEIGHT * 0.5f
            canvas.save()
            canvas.translate((EXPORT_WIDTH - 880f) / 2f, maxAreaCenterY - layout.height / 2f)
            layout.draw(canvas)
            canvas.restore()
        } else if (status.mediaCaption.isNotBlank()) {
            val capY = if (status.showViewerSheet) 1420f else EXPORT_HEIGHT - 260f
            val capRect = RectF(0f, capY - 24f, EXPORT_WIDTH.toFloat(), capY + 110f)
            canvas.drawRect(capRect, Paint().apply { color = Color.argb(145, 0, 0, 0) })
            drawStaticText(canvas, status.mediaCaption, 64f, capY, 38f, Color.WHITE, EXPORT_WIDTH - 128, Layout.Alignment.ALIGN_CENTER)
        }

        // Bottom viewer sheet OR eye counter pill
        if (status.showViewerSheet) {
            val sheetTop = 1520f
            val sheetRect = RectF(0f, sheetTop, EXPORT_WIDTH.toFloat(), EXPORT_HEIGHT.toFloat())
            val isDark = state.themeMode == WhatsAppThemeMode.DARK
            val sheetBg = if (isDark) 0xFF111B21.toInt() else 0xFFFFFFFF.toInt()
            val sheetFg = if (isDark) 0xFFE9EDEF.toInt() else 0xFF111B21.toInt()
            val sheetSub = if (isDark) 0xFF8696A0.toInt() else 0xFF667781.toInt()

            val sheetPath = Path().apply {
                addRoundRect(sheetRect, floatArrayOf(42f, 42f, 42f, 42f, 0f, 0f, 0f, 0f), Path.Direction.CW)
            }
            canvas.drawPath(sheetPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = sheetBg })

            // Sheet green top bar
            val topHeaderRect = RectF(0f, sheetTop, EXPORT_WIDTH.toFloat(), sheetTop + 116f)
            val topBarPath = Path().apply {
                addRoundRect(topHeaderRect, floatArrayOf(42f, 42f, 42f, 42f, 0f, 0f, 0f, 0f), Path.Direction.CW)
            }
            canvas.drawPath(topBarPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF008069.toInt() })
            drawVectorEyeIcon(canvas, 62f, sheetTop + 60f, 17f, Color.WHITE)
            canvas.drawText(
                "Viewed by ${status.viewerCount}",
                96f,
                sheetTop + 72f,
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 35f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
            )

            var vy = sheetTop + 146f
            status.viewers.take(5).forEach { v ->
                drawAvatarCircle(canvas, 86f, vy + 34f, 32f, null, v.name, 0xFF00A884.toInt())
                canvas.drawText(v.name, 140f, vy + 28f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = sheetFg
                    textSize = 33f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                })
                canvas.drawText(v.viewedAt, 140f, vy + 64f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = sheetSub
                    textSize = 27f
                })
                vy += 102f
            }
        } else {
            val pillW = 220f
            val pillRect = RectF((EXPORT_WIDTH - pillW) / 2f, EXPORT_HEIGHT - 130f, (EXPORT_WIDTH + pillW) / 2f, EXPORT_HEIGHT - 60f)
            canvas.drawRoundRect(pillRect, 35f, 35f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(120, 0, 0, 0)
            })
            drawVectorEyeIcon(canvas, pillRect.left + 58f, pillRect.centerY(), 16f, Color.WHITE)
            canvas.drawText("${status.viewerCount}", pillRect.left + 94f, pillRect.centerY() + 11f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 34f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            })
        }
    }

    private fun drawVectorEyeIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val eyePath = Path().apply {
            moveTo(cx - r * 1.25f, cy)
            quadTo(cx, cy - r * 1.05f, cx + r * 1.25f, cy)
            quadTo(cx, cy + r * 1.05f, cx - r * 1.25f, cy)
            close()
        }
        canvas.drawPath(eyePath, p)
        canvas.drawCircle(cx, cy, r * 0.42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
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
        val initials = initialsSource.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "W" }

        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = radius * 0.78f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(initials, cx, cy + radius * 0.28f, tp)
    }

    private fun measureStaticTextHeight(text: String, textSizePx: Float, maxWidthPx: Int): Float {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = textSizePx }
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, tp, maxWidthPx.coerceAtLeast(100))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1.1f)
            .build()
        return layout.height.toFloat()
    }

    private fun drawStaticText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        textSizePx: Float,
        color: Int,
        maxWidthPx: Int,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): Float {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = textSizePx
        }
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, tp, maxWidthPx.coerceAtLeast(100))
            .setAlignment(alignment)
            .setLineSpacing(4f, 1.1f)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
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

    private fun drawFitCenterBitmap(canvas: Canvas, bmp: Bitmap, dest: RectF) {
        val srcW = bmp.width.toFloat()
        val srcH = bmp.height.toFloat()
        if (srcW <= 0f || srcH <= 0f) return
        val scale = min(dest.width() / srcW, dest.height() / srcH)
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
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                var sampleSize = 1
                while ((bounds.outWidth / sampleSize) > maxDim * 2 || (bounds.outHeight / sampleSize) > maxDim * 2) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)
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
        val nw = (w * scale).toInt().coerceAtLeast(1)
        val nh = (h * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bmp, nw, nh, true)
        if (scaled !== bmp) bmp.recycle()
        return scaled
    }
}

