package com.mediaflow.downloader.util.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import com.caverock.androidsvg.SVG
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import kotlin.math.max

object ImageDecoderHelper {

    private const val MAX_BITMAP_DIMENSION = 4096

    /**
     * Decodes a Bitmap safely from a Uri, respecting max dimensions to avoid OOM
     * and automatically applying EXIF orientation.
     */
    suspend fun decodeBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = MAX_BITMAP_DIMENSION
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        try {
            val contentResolver = context.contentResolver
            val mimeType = contentResolver.getType(uri)?.lowercase() ?: ""
            val fileName = uri.lastPathSegment?.lowercase() ?: ""

            // Handle SVG
            if (mimeType.contains("svg") || fileName.endsWith(".svg")) {
                contentResolver.openInputStream(uri)?.use { stream ->
                    val svg = SVG.getFromInputStream(stream)
                    val width = if (svg.documentWidth > 0) svg.documentWidth.toInt() else 1080
                    val height = if (svg.documentHeight > 0) svg.documentHeight.toInt() else 1080
                    val bmp = Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    svg.renderToCanvas(canvas)
                    return@withContext Result.success(bmp)
                } ?: return@withContext Result.failure(Exception("Cannot open SVG stream"))
            }

            // Read dimensions first (inJustDecodeBounds)
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }

            var origW = boundsOptions.outWidth
            var origH = boundsOptions.outHeight

            // Check if ImageDecoder handles it (e.g. HEIC / WebP / animated)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && (origW <= 0 || origH <= 0)) {
                try {
                    val source = android.graphics.ImageDecoder.createSource(contentResolver, uri)
                    val bmp = android.graphics.ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                        val w = info.size.width
                        val h = info.size.height
                        if (w > maxDimension || h > maxDimension) {
                            val scale = maxDimension.toFloat() / max(w, h).toFloat()
                            decoder.setTargetSize(
                                (w * scale).toInt().coerceAtLeast(1),
                                (h * scale).toInt().coerceAtLeast(1)
                            )
                        }
                    }
                    val mutableCopy = bmp.copy(Bitmap.Config.ARGB_8888, true)
                    if (mutableCopy != bmp) bmp.recycle()
                    return@withContext Result.success(mutableCopy)
                } catch (_: Exception) {}
            }

            if (origW <= 0 || origH <= 0) {
                // Try direct decode as fallback
                contentResolver.openInputStream(uri)?.use { stream ->
                    val directBmp = BitmapFactory.decodeStream(stream)
                    if (directBmp != null) {
                        val rotated = fixExifOrientation(context, uri, directBmp)
                        return@withContext Result.success(rotated)
                    }
                }
                return@withContext Result.failure(Exception("Could not read image dimensions or format unsupported."))
            }

            // Calculate sample size
            var sampleSize = 1
            while ((origW / sampleSize) > maxDimension || (origH / sampleSize) > maxDimension) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inMutable = true
            }

            val decodedBitmap = contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@withContext Result.failure(Exception("Unable to decode image from uri."))

            val rotated = fixExifOrientation(context, uri, decodedBitmap)
            Result.success(rotated)
        } catch (e: Exception) {
            Result.failure(Exception("Failed to decode image: ${e.localizedMessage}", e))
        }
    }

    /**
     * Reads image dimensions without allocating bitmap pixel memory.
     */
    suspend fun getImageBounds(context: Context, uri: Uri): Pair<Int, Int> = withContext(Dispatchers.IO) {
        try {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            }
            Pair(options.outWidth.coerceAtLeast(0), options.outHeight.coerceAtLeast(0))
        } catch (_: Exception) {
            Pair(0, 0)
        }
    }

    /**
     * Rotates bitmap according to EXIF metadata if necessary.
     */
    private fun fixExifOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        var inputStream: InputStream? = null
        try {
            inputStream = context.contentResolver.openInputStream(uri)
            if (inputStream == null) return bitmap
            val exif = ExifInterface(inputStream)
            val orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )

            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                else -> return bitmap
            }

            val transformed = Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
            )
            if (transformed != bitmap) {
                bitmap.recycle()
            }
            return transformed
        } catch (_: Exception) {
            return bitmap
        } finally {
            runCatching { inputStream?.close() }
        }
    }
}

