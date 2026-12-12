package com.mediaflow.downloader.util.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.MediaStoreUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object ImageEditorEffects {

    /**
     * Crops bitmap to specified rectangular bounds.
     */
    fun crop(bitmap: Bitmap, left: Int, top: Int, width: Int, height: Int): Bitmap {
        val safeLeft = left.coerceIn(0, bitmap.width - 1)
        val safeTop = top.coerceIn(0, bitmap.height - 1)
        val safeWidth = width.coerceIn(1, bitmap.width - safeLeft)
        val safeHeight = height.coerceIn(1, bitmap.height - safeTop)
        return Bitmap.createBitmap(bitmap, safeLeft, safeTop, safeWidth, safeHeight)
    }

    /**
     * Rotates bitmap by specified degrees.
     */
    fun rotate(bitmap: Bitmap, degrees: Float): Bitmap {
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    /**
     * Flips bitmap horizontally or vertically.
     */
    fun flip(bitmap: Bitmap, horizontal: Boolean, vertical: Boolean): Bitmap {
        val matrix = Matrix().apply {
            postScale(
                if (horizontal) -1f else 1f,
                if (vertical) -1f else 1f
            )
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    /**
     * Converts image to true luminance grayscale.
     */
    fun toGrayscale(bitmap: Bitmap): Bitmap {
        val result = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint()
        val matrix = ColorMatrix().apply { setSaturation(0f) }
        paint.colorFilter = ColorMatrixColorFilter(matrix)
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        return result
    }

    /**
     * Adjusts brightness (-100 to +100) and contrast (-100 to +100).
     */
    fun adjustBrightnessAndContrast(bitmap: Bitmap, brightness: Float, contrast: Float): Bitmap {
        val result = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint()

        // Contrast formula: scale = (contrast + 100) / 100
        val cScale = ((contrast + 100f) / 100f).coerceAtLeast(0f)
        val cOffset = (-0.5f * cScale + 0.5f) * 255f

        // Brightness formula: offset = brightness * 1.5
        val bOffset = brightness * 1.5f

        val cm = ColorMatrix(
            floatArrayOf(
                cScale, 0f, 0f, 0f, cOffset + bOffset,
                0f, cScale, 0f, 0f, cOffset + bOffset,
                0f, 0f, cScale, 0f, cOffset + bOffset,
                0f, 0f, 0f, 1f, 0f
            )
        )
        paint.colorFilter = ColorMatrixColorFilter(cm)
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        return result
    }

    /**
     * Adds rounded corners or circular mask to bitmap.
     */
    fun addRoundedCorners(bitmap: Bitmap, cornerRadiusPx: Float): Bitmap {
        val result = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = RectF(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat())

        canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        return result
    }

    /**
     * Adds an outer border around the image with specified color and width.
     */
    fun addBorder(bitmap: Bitmap, borderWidthPx: Int, borderColor: Int): Bitmap {
        val newW = bitmap.width + (borderWidthPx * 2)
        val newH = bitmap.height + (borderWidthPx * 2)
        val result = Bitmap.createBitmap(newW, newH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawColor(borderColor)
        canvas.drawBitmap(bitmap, borderWidthPx.toFloat(), borderWidthPx.toFloat(), null)
        return result
    }

    /**
     * Applies watermark image at selected anchor position with opacity.
     */
    fun addWatermark(
        bitmap: Bitmap,
        watermark: Bitmap,
        position: WatermarkPosition,
        alpha: Float = 0.7f,
        marginPx: Int = 32
    ): Bitmap {
        val result = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.alpha = (alpha * 255).toInt().coerceIn(0, 255)
        }

        // Scale watermark if it's larger than 25% of image width
        val maxW = (bitmap.width * 0.35f).toInt()
        val scaledWatermark = if (watermark.width > maxW) {
            val scale = maxW.toFloat() / watermark.width
            Bitmap.createScaledBitmap(watermark, maxW, (watermark.height * scale).toInt().coerceAtLeast(1), true)
        } else {
            watermark
        }

        val wW = scaledWatermark.width
        val wH = scaledWatermark.height

        val (x, y) = when (position) {
            WatermarkPosition.TOP_LEFT -> Pair(marginPx, marginPx)
            WatermarkPosition.TOP_RIGHT -> Pair(bitmap.width - wW - marginPx, marginPx)
            WatermarkPosition.CENTER -> Pair((bitmap.width - wW) / 2, (bitmap.height - wH) / 2)
            WatermarkPosition.BOTTOM_LEFT -> Pair(marginPx, bitmap.height - wH - marginPx)
            WatermarkPosition.BOTTOM_RIGHT -> Pair(bitmap.width - wW - marginPx, bitmap.height - wH - marginPx)
        }

        canvas.drawBitmap(scaledWatermark, x.toFloat(), y.toFloat(), paint)
        return result
    }

    /**
     * Overlays custom text onto the image with optional pill background.
     */
    fun addTextOverlay(
        bitmap: Bitmap,
        text: String,
        textSizeSp: Float = 36f,
        textColor: Int = Color.WHITE,
        hasBackgroundPill: Boolean = true,
        pillColor: Int = Color.parseColor("#99000000"),
        position: WatermarkPosition = WatermarkPosition.BOTTOM_RIGHT,
        marginPx: Int = 36,
        alpha: Float = 1.0f
    ): Bitmap {
        val result = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(result)
        val alphaInt = (alpha.coerceIn(0.1f, 1f) * 255).toInt()

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            this.alpha = alphaInt
            textSize = textSizeSp * (bitmap.width / 1000f).coerceAtLeast(1f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val bounds = Rect()
        textPaint.getTextBounds(text, 0, text.length, bounds)
        val textW = bounds.width()
        val textH = bounds.height()

        val padding = 20
        val boxW = textW + padding * 2
        val boxH = textH + padding * 2

        val (bx, by) = when (position) {
            WatermarkPosition.TOP_LEFT -> Pair(marginPx, marginPx)
            WatermarkPosition.TOP_RIGHT -> Pair((bitmap.width - boxW - marginPx).coerceAtLeast(0), marginPx)
            WatermarkPosition.CENTER -> Pair(((bitmap.width - boxW) / 2).coerceAtLeast(0), ((bitmap.height - boxH) / 2).coerceAtLeast(0))
            WatermarkPosition.BOTTOM_LEFT -> Pair(marginPx, (bitmap.height - boxH - marginPx).coerceAtLeast(0))
            WatermarkPosition.BOTTOM_RIGHT -> Pair((bitmap.width - boxW - marginPx).coerceAtLeast(0), (bitmap.height - boxH - marginPx).coerceAtLeast(0))
        }

        if (hasBackgroundPill) {
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = pillColor
                this.alpha = ((Color.alpha(pillColor) / 255f) * alphaInt).toInt().coerceIn(0, 255)
            }
            val pillRect = RectF(bx.toFloat(), by.toFloat(), (bx + boxW).toFloat(), (by + boxH).toFloat())
            canvas.drawRoundRect(pillRect, 16f, 16f, pillPaint)
        }

        canvas.drawText(
            text,
            (bx + padding).toFloat(),
            (by + padding + textH).toFloat(),
            textPaint
        )
        return result
    }

    /**
     * Fast stack blur algorithm (pure Kotlin, works seamlessly on all Android versions).
     */
    fun blur(bitmap: Bitmap, radius: Int): Bitmap {
        if (radius < 1) return bitmap
        val r = radius.coerceIn(1, 50)
        val w = bitmap.width
        val h = bitmap.height

        val pix = IntArray(w * h)
        bitmap.getPixels(pix, 0, w, 0, 0, w, h)

        val wm = w - 1
        val hm = h - 1
        val wh = w * h
        val div = r + r + 1

        val rArr = IntArray(wh)
        val gArr = IntArray(wh)
        val bArr = IntArray(wh)
        var rsum: Int
        var gsum: Int
        var bsum: Int
        var x: Int
        var y: Int
        var i: Int
        var p: Int
        var yp: Int
        var yi: Int
        var yw: Int
        val vmin = IntArray(max(w, h))

        var divsum = (div + 1) shr 1
        divsum *= divsum
        val dv = IntArray(256 * divsum)
        for (idx in 0 until 256 * divsum) {
            dv[idx] = idx / divsum
        }

        yw = 0
        yi = 0

        val stack = Array(div) { IntArray(3) }
        var stackpointer: Int
        var stackstart: Int
        var sir: IntArray
        var rbs: Int
        val r1 = r + 1
        var routsum: Int
        var goutsum: Int
        var boutsum: Int
        var rinsum: Int
        var ginsum: Int
        var binsum: Int

        for (curY in 0 until h) {
            rinsum = 0
            ginsum = 0
            binsum = 0
            routsum = 0
            goutsum = 0
            boutsum = 0
            rsum = 0
            gsum = 0
            bsum = 0
            for (curI in -r..r) {
                p = pix[yi + min(wm, max(curI, 0))]
                sir = stack[curI + r]
                sir[0] = (p and 0xff0000) shr 16
                sir[1] = (p and 0x00ff00) shr 8
                sir[2] = (p and 0x0000ff)
                rbs = r1 - abs(curI)
                rsum += sir[0] * rbs
                gsum += sir[1] * rbs
                bsum += sir[2] * rbs
                if (curI > 0) {
                    rinsum += sir[0]
                    ginsum += sir[1]
                    binsum += sir[2]
                } else {
                    routsum += sir[0]
                    goutsum += sir[1]
                    boutsum += sir[2]
                }
            }
            stackpointer = r

            for (curX in 0 until w) {
                rArr[yi] = dv[rsum]
                gArr[yi] = dv[gsum]
                bArr[yi] = dv[bsum]

                rsum -= routsum
                gsum -= goutsum
                bsum -= boutsum

                stackstart = stackpointer - r + div
                sir = stack[stackstart % div]

                routsum -= sir[0]
                goutsum -= sir[1]
                boutsum -= sir[2]

                if (curY == 0) {
                    vmin[curX] = min(curX + r + 1, wm)
                }
                p = pix[yw + vmin[curX]]

                sir[0] = (p and 0xff0000) shr 16
                sir[1] = (p and 0x00ff00) shr 8
                sir[2] = (p and 0x0000ff)

                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]

                rsum += rinsum
                gsum += ginsum
                bsum += binsum

                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer % div]

                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]

                rinsum -= sir[0]
                ginsum -= sir[1]
                binsum -= sir[2]

                yi++
            }
            yw += w
        }

        for (curX in 0 until w) {
            rinsum = 0
            ginsum = 0
            binsum = 0
            routsum = 0
            goutsum = 0
            boutsum = 0
            rsum = 0
            gsum = 0
            bsum = 0
            yp = -r * w
            for (curI in -r..r) {
                yi = max(0, yp) + curX
                sir = stack[curI + r]
                sir[0] = rArr[yi]
                sir[1] = gArr[yi]
                sir[2] = bArr[yi]
                rbs = r1 - abs(curI)
                rsum += rArr[yi] * rbs
                gsum += gArr[yi] * rbs
                bsum += bArr[yi] * rbs
                if (curI > 0) {
                    rinsum += sir[0]
                    ginsum += sir[1]
                    binsum += sir[2]
                } else {
                    routsum += sir[0]
                    goutsum += sir[1]
                    boutsum += sir[2]
                }
                if (curI < hm) {
                    yp += w
                }
            }
            yi = curX
            stackpointer = r
            for (curY in 0 until h) {
                pix[yi] = (-0x1000000 and pix[yi]) or (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]

                rsum -= routsum
                gsum -= goutsum
                bsum -= boutsum

                stackstart = stackpointer - r + div
                sir = stack[stackstart % div]

                routsum -= sir[0]
                goutsum -= sir[1]
                boutsum -= sir[2]

                if (curX == 0) {
                    vmin[curY] = min(curY + r1, hm) * w
                }
                p = curX + vmin[curY]

                sir[0] = rArr[p]
                sir[1] = gArr[p]
                sir[2] = bArr[p]

                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]

                rsum += rinsum
                gsum += ginsum
                bsum += binsum

                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer]

                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]

                rinsum -= sir[0]
                ginsum -= sir[1]
                binsum -= sir[2]

                yi += w
            }
        }

        val blurred = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        blurred.setPixels(pix, 0, w, 0, 0, w, h)
        return blurred
    }

    /**
     * Sharpening convolution filter.
     */
    fun sharpen(bitmap: Bitmap, weight: Float = 1.0f): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 3 || h < 3) return bitmap.copy(Bitmap.Config.ARGB_8888, false)
        val srcPixels = IntArray(w * h)
        val dstPixels = IntArray(w * h)
        bitmap.getPixels(srcPixels, 0, w, 0, 0, w, h)
        srcPixels.copyInto(dstPixels)

        // 3x3 Sharpen Kernel:
        // [ 0,  -1,  0 ]
        // [ -1,  5, -1 ]
        // [ 0,  -1,  0 ]
        val center = 4f * weight + 1f
        val edge = -1f * weight

        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val idx = y * w + x
                val top = (y - 1) * w + x
                val bottom = (y + 1) * w + x
                val left = idx - 1
                val right = idx + 1

                val r = (Color.red(srcPixels[idx]) * center +
                        (Color.red(srcPixels[top]) + Color.red(srcPixels[bottom]) + Color.red(srcPixels[left]) + Color.red(srcPixels[right])) * edge)
                    .toInt().coerceIn(0, 255)

                val g = (Color.green(srcPixels[idx]) * center +
                        (Color.green(srcPixels[top]) + Color.green(srcPixels[bottom]) + Color.green(srcPixels[left]) + Color.green(srcPixels[right])) * edge)
                    .toInt().coerceIn(0, 255)

                val b = (Color.blue(srcPixels[idx]) * center +
                        (Color.blue(srcPixels[top]) + Color.blue(srcPixels[bottom]) + Color.blue(srcPixels[left]) + Color.blue(srcPixels[right])) * edge)
                    .toInt().coerceIn(0, 255)

                val a = Color.alpha(srcPixels[idx])
                dstPixels[idx] = Color.argb(a, r, g, b)
            }
        }

        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        result.setPixels(dstPixels, 0, w, 0, 0, w, h)
        return result
    }

    /**
     * Saves any processed bitmap into user's media collection.
     */
    suspend fun saveProcessedBitmap(
        context: Context,
        bitmap: Bitmap,
        toolName: String,
        format: SupportedImageFormat = SupportedImageFormat.PNG
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val safeFormat = when (format) {
            SupportedImageFormat.JPG, SupportedImageFormat.PNG, SupportedImageFormat.WEBP -> format
            else -> SupportedImageFormat.PNG
        }
        var destUri: Uri? = null
        var flattened: Bitmap? = null
        try {
            val bitmapToSave = if (safeFormat == SupportedImageFormat.JPG && bitmap.hasAlpha()) {
                Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888).also { bmp ->
                    val canvas = Canvas(bmp)
                    canvas.drawColor(Color.WHITE)
                    canvas.drawBitmap(bitmap, 0f, 0f, null)
                    flattened = bmp
                }
            } else {
                bitmap
            }

            val fileName = "edit_${toolName}_${System.currentTimeMillis()}.${safeFormat.extension}"
            val createdUri = MediaStoreUtils.createMediaUri(
                context = context,
                fileName = fileName,
                mediaType = MediaType.IMAGE,
                mimeType = safeFormat.mimeType
            )
            destUri = createdUri

            val outputStream = MediaStoreUtils.openOutputStream(context, createdUri)
                ?: throw IllegalStateException("Cannot open destination stream")

            outputStream.use { stream: OutputStream ->
                when (safeFormat) {
                    SupportedImageFormat.JPG -> bitmapToSave.compress(Bitmap.CompressFormat.JPEG, 95, stream)
                    SupportedImageFormat.WEBP -> {
                        val webpFmt = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                            Bitmap.CompressFormat.WEBP_LOSSY
                        } else {
                            @Suppress("DEPRECATION")
                            Bitmap.CompressFormat.WEBP
                        }
                        bitmapToSave.compress(webpFmt, 95, stream)
                    }
                    else -> bitmapToSave.compress(Bitmap.CompressFormat.PNG, 100, stream)
                }
                stream.flush()
            }

            MediaStoreUtils.finishMediaDownload(context, createdUri, safeFormat.mimeType)
            Result.success(createdUri)
        } catch (e: Exception) {
            destUri?.let { runCatching { MediaStoreUtils.deleteMedia(context, it) } }
            Result.failure(Exception("Failed to save edited image: ${e.localizedMessage}", e))
        } finally {
            flattened?.recycle()
        }
    }
}

