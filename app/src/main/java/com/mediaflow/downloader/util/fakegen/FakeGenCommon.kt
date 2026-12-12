package com.mediaflow.downloader.util.fakegen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.text.TextPaint
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.MediaStoreUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class FakeExportFormat(
    val extension: String,
    val mimeType: String,
    val displayName: String
) {
    PNG("png", "image/png", "PNG (Lossless)"),
    JPG("jpg", "image/jpeg", "JPG (High-Res)")
}

enum class ExportAspectRatio(
    val title: String,
    val ratioW: Int,
    val ratioH: Int
) {
    PORTRAIT_3_4("3:4 Paper", 3, 4),
    SQUARE_1_1("1:1 Square", 1, 1),
    PORTRAIT_4_5("4:5 Portrait", 4, 5),
    STORY_9_16("9:16 Full", 9, 16),
    LANDSCAPE_16_9("16:9 TV", 16, 9);

    val aspectFloat: Float
        get() = ratioW.toFloat() / ratioH.toFloat()

    fun computeExportDimensions(highScale: Boolean = false): Pair<Int, Int> {
        val baseWidth = when (this) {
            LANDSCAPE_16_9 -> 1920
            else -> 1080
        }
        val mult = if (highScale) 1.5f else 1f
        val w = (baseWidth * mult).roundToInt()
        val h = (w * (ratioH.toFloat() / ratioW.toFloat())).roundToInt()
        return w to h
    }
}

/**
 * Pure immutable undo/redo stack helper for generator state editing.
 */
class UndoRedoHistory<T>(
    private val maxDepth: Int = 30
) {
    private val undoStack = ArrayDeque<T>()
    private val redoStack = ArrayDeque<T>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun recordBeforeMutation(currentState: T) {
        if (undoStack.lastOrNull() == currentState) return
        if (undoStack.size >= maxDepth) {
            undoStack.removeFirst()
        }
        undoStack.addLast(currentState)
        redoStack.clear()
    }

    fun undo(currentState: T): T? {
        if (undoStack.isEmpty()) return null
        val prev = undoStack.removeLast()
        redoStack.addLast(currentState)
        return prev
    }

    fun redo(currentState: T): T? {
        if (redoStack.isEmpty()) return null
        val next = redoStack.removeLast()
        undoStack.addLast(currentState)
        return next
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}

object FakeGenBitmapUtils {

    suspend fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        fileNamePrefix: String,
        format: FakeExportFormat
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val outUri = MediaStoreUtils.createMediaUri(
                context = context,
                fileName = "${fileNamePrefix}_${System.currentTimeMillis()}.${format.extension}",
                mediaType = MediaType.IMAGE,
                mimeType = format.mimeType
            )
            val compressFormat = if (format == FakeExportFormat.PNG) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
            val quality = if (format == FakeExportFormat.PNG) 100 else 95

            if (outUri.scheme == "file") {
                val path = outUri.path ?: return@withContext Result.failure(IllegalStateException("Invalid output file path"))
                FileOutputStream(File(path)).use { out ->
                    if (!bitmap.compress(compressFormat, quality, out)) {
                        return@withContext Result.failure(IllegalStateException("Bitmap compression failed"))
                    }
                    out.flush()
                }
            } else {
                val stream = context.contentResolver.openOutputStream(outUri)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to open gallery output stream"))
                stream.use { out ->
                    if (!bitmap.compress(compressFormat, quality, out)) {
                        return@withContext Result.failure(IllegalStateException("Bitmap compression failed"))
                    }
                    out.flush()
                }
            }

            MediaStoreUtils.finishMediaDownload(context, outUri, format.mimeType)
            Result.success(outUri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun decodeMediaBitmap(context: Context, uriString: String?, isVideo: Boolean = false, maxDim: Int = 1080): Bitmap? {
        if (uriString.isNullOrBlank()) return null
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

    fun scaleDownIfNeeded(bmp: Bitmap, maxDim: Int): Bitmap {
        val w = bmp.width
        val h = bmp.height
        if (w <= maxDim && h <= maxDim) return bmp
        val scale = min(maxDim.toFloat() / w, maxDim.toFloat() / h)
        val scaled = Bitmap.createScaledBitmap(bmp, (w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1), true)
        if (scaled !== bmp) bmp.recycle()
        return scaled
    }

    fun drawCenterCropBitmap(
        canvas: Canvas,
        bmp: Bitmap,
        dest: RectF,
        zoom: Float = 1f,
        panX: Float = 0f,
        panY: Float = 0f
    ) {
        val srcW = bmp.width.toFloat()
        val srcH = bmp.height.toFloat()
        if (srcW <= 0f || srcH <= 0f) return
        val baseScale = max(dest.width() / srcW, dest.height() / srcH)
        val scale = baseScale * zoom.coerceIn(1f, 3f)
        val drawW = srcW * scale
        val drawH = srcH * scale
        val maxOffsetX = ((drawW - dest.width()) / 2f).coerceAtLeast(0f)
        val maxOffsetY = ((drawH - dest.height()) / 2f).coerceAtLeast(0f)
        val left = dest.centerX() - drawW / 2f + (panX.coerceIn(-1f, 1f) * maxOffsetX)
        val top = dest.centerY() - drawH / 2f + (panY.coerceIn(-1f, 1f) * maxOffsetY)
        canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
    }

    fun drawWatermarkBadge(canvas: Canvas, width: Int, height: Int, text: String = "MediaFlow Studio", lightText: Boolean = true) {
        val scale = width / 1080f
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (lightText) Color.argb(145, 255, 255, 255) else Color.argb(135, 17, 24, 39)
            textSize = 22f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (lightText) Color.argb(80, 0, 0, 0) else Color.argb(40, 255, 255, 255)
        }
        val tw = tp.measureText(text)
        val padH = 14f * scale
        val padV = 8f * scale
        val right = width - 22f * scale
        val bottom = height - 18f * scale
        val rect = RectF(right - tw - padH * 2f, bottom - 28f * scale - padV, right, bottom + padV)
        canvas.drawRoundRect(rect, 12f * scale, 12f * scale, bg)
        canvas.drawText(text, right - padH, bottom - 4f * scale, tp)
    }
}

