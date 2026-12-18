package com.mediaflow.downloader.util.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import androidx.exifinterface.media.ExifInterface
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.FormatUtils
import com.mediaflow.downloader.util.MediaStoreUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import kotlin.math.abs
import kotlin.math.roundToInt

object AdvancedImageTools {

    /**
     * Reads comprehensive file and EXIF metadata from Uri.
     */
    suspend fun readMetadata(context: Context, uri: Uri): Result<ImageMetadataInfo> = withContext(Dispatchers.IO) {
        try {
            val fileName = MediaStoreUtils.getFileNameFromUri(context, uri)
            var statSize = runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            }.getOrDefault(-1L)
            if (statSize <= 0L) {
                statSize = runCatching {
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                        if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else 0L
                    } ?: 0L
                }.getOrDefault(0L)
            }

            var bounds = ImageDecoderHelper.getImageBounds(context, uri)
            if (bounds.first <= 0 || bounds.second <= 0) {
                ImageDecoderHelper.decodeBitmap(context, uri, maxDimension = 1024).getOrNull()?.let { bmp ->
                    bounds = Pair(bmp.width, bmp.height)
                    bmp.recycle()
                }
            }
            val mimeType = context.contentResolver.getType(uri) ?: MediaStoreUtils.getMimeTypeForFileName(fileName)

            var exif: ExifInterface? = null
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    exif = ExifInterface(stream)
                }
            }

            val make = exif?.getAttribute(ExifInterface.TAG_MAKE)
            val model = exif?.getAttribute(ExifInterface.TAG_MODEL)
            val dateTime = exif?.getAttribute(ExifInterface.TAG_DATETIME)
            val focalLength = exif?.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)
            val iso = exif?.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
            val exposureTime = exif?.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)
            val fNumber = exif?.getAttribute(ExifInterface.TAG_F_NUMBER)
            val latLong = exif?.latLong

            val orientation = exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) ?: ExifInterface.ORIENTATION_NORMAL
            val orientationDegrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }

            Result.success(
                ImageMetadataInfo(
                    fileName = fileName,
                    fileSizeFormatted = FormatUtils.formatFileSize(statSize),
                    fileSizeBytes = statSize,
                    width = bounds.first,
                    height = bounds.second,
                    mimeType = mimeType,
                    format = fileName.substringAfterLast(".", "IMG").uppercase(),
                    orientationDegrees = orientationDegrees,
                    hasAlpha = mimeType.contains("png") || mimeType.contains("webp"),
                    cameraMake = make,
                    cameraModel = model,
                    dateTime = dateTime,
                    focalLength = focalLength,
                    iso = iso,
                    exposureTime = exposureTime,
                    fNumber = fNumber,
                    latitude = latLong?.get(0),
                    longitude = latLong?.get(1)
                )
            )
        } catch (e: Exception) {
            Result.failure(Exception("Failed to read image metadata: ${e.localizedMessage}", e))
        }
    }

    /**
     * Strips all EXIF, GPS, and device metadata from image and saves clean copy.
     */
    suspend fun stripMetadata(context: Context, sourceUri: Uri): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val decodeResult = ImageDecoderHelper.decodeBitmap(context, sourceUri)
            if (decodeResult.isFailure) {
                return@withContext Result.failure(decodeResult.exceptionOrNull() ?: Exception("Cannot decode image"))
            }

            val cleanBitmap = decodeResult.getOrThrow()
            val origName = MediaStoreUtils.getFileNameFromUri(context, sourceUri).substringBeforeLast(".")
            val outputFileName = "${origName}_clean_no_exif.jpg"

            val destUri = MediaStoreUtils.createMediaUri(
                context = context,
                fileName = outputFileName,
                mediaType = MediaType.IMAGE,
                mimeType = "image/jpeg"
            )

            val outputStream = MediaStoreUtils.openOutputStream(context, destUri)
                ?: return@withContext Result.failure(Exception("Cannot open destination stream"))

            outputStream.use { stream: OutputStream ->
                // Compressing clean bitmap into fresh stream creates completely stripped file
                cleanBitmap.compress(Bitmap.CompressFormat.JPEG, 96, stream)
                stream.flush()
            }

            MediaStoreUtils.finishMediaDownload(context, destUri, "image/jpeg")
            cleanBitmap.recycle()
            Result.success(destUri)
        } catch (e: Exception) {
            Result.failure(Exception("Failed to strip metadata: ${e.localizedMessage}", e))
        }
    }

    /**
     * 2x or 4x Super-Resolution Upscaler with edge sharpening.
     */
    suspend fun upscaleImage(
        context: Context,
        sourceUri: Uri,
        factor: Int = 2
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val decodeResult = ImageDecoderHelper.decodeBitmap(context, sourceUri)
            if (decodeResult.isFailure) {
                return@withContext Result.failure(decodeResult.exceptionOrNull() ?: Exception("Cannot decode image"))
            }

            val source = decodeResult.getOrThrow()
            val newW = (source.width * factor).coerceAtMost(8192)
            val newH = (source.height * factor).coerceAtMost(8192)

            // Scaled with bilinear filtering
            val scaled = Bitmap.createScaledBitmap(source, newW, newH, true)
            source.recycle()

            // Edge enhancement unsharp mask
            val enhanced = ImageEditorEffects.sharpen(scaled, weight = 0.5f)
            scaled.recycle()

            val origName = MediaStoreUtils.getFileNameFromUri(context, sourceUri).substringBeforeLast(".")
            val outputFileName = "${origName}_upscaled_${factor}x.png"

            val destUri = MediaStoreUtils.createMediaUri(
                context = context,
                fileName = outputFileName,
                mediaType = MediaType.IMAGE,
                mimeType = "image/png"
            )

            val outputStream = MediaStoreUtils.openOutputStream(context, destUri)
                ?: return@withContext Result.failure(Exception("Cannot open destination stream"))

            outputStream.use { stream: OutputStream ->
                enhanced.compress(Bitmap.CompressFormat.PNG, 100, stream)
                stream.flush()
            }

            MediaStoreUtils.finishMediaDownload(context, destUri, "image/png")
            enhanced.recycle()
            Result.success(destUri)
        } catch (e: Exception) {
            Result.failure(Exception("Image upscaling failed: ${e.localizedMessage}", e))
        }
    }

    /**
     * Extracts top dominant colors from bitmap with percentages and hex codes.
     */
    fun extractDominantColors(bitmap: Bitmap, maxColors: Int = 6): List<ColorPaletteItem> {
        val sampleW = 80
        val sampleH = 80
        val scaled = Bitmap.createScaledBitmap(bitmap, sampleW, sampleH, false)
        val pixels = IntArray(sampleW * sampleH)
        scaled.getPixels(pixels, 0, sampleW, 0, 0, sampleW, sampleH)
        scaled.recycle()

        // Cluster colors by quantizing RGB to 4-bit buckets (4096 bins)
        val colorCounts = mutableMapOf<Int, Int>()
        for (color in pixels) {
            val a = Color.alpha(color)
            if (a < 128) continue // ignore transparent
            val r = (Color.red(color) shr 4) shl 4
            val g = (Color.green(color) shr 4) shl 4
            val b = (Color.blue(color) shr 4) shl 4
            val quantized = Color.rgb(r, g, b)
            colorCounts[quantized] = (colorCounts[quantized] ?: 0) + 1
        }

        val totalValid = colorCounts.values.sum().toFloat().coerceAtLeast(1f)
        return colorCounts.entries
            .sortedByDescending { it.value }
            .take(maxColors)
            .map { entry ->
                val hex = String.format("#%06X", 0xFFFFFF and entry.key)
                ColorPaletteItem(
                    colorInt = entry.key,
                    hexCode = hex,
                    percentage = (entry.value / totalValid) * 100f
                )
            }
    }

    /**
     * Converts image to Base64 data URI string.
     */
    suspend fun imageToBase64(context: Context, sourceUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val mimeType = context.contentResolver.getType(sourceUri) ?: "image/jpeg"
            val outputStream = ByteArrayOutputStream()
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                input.copyTo(outputStream)
            } ?: return@withContext Result.failure(Exception("Unable to read image bytes"))

            val bytes = outputStream.toByteArray()
            val base64Str = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val dataUri = "data:$mimeType;base64,$base64Str"
            Result.success(dataUri)
        } catch (e: Exception) {
            Result.failure(Exception("Failed to convert image to Base64: ${e.localizedMessage}", e))
        }
    }

    /**
     * Decodes Base64 data string (or data URI) and saves to device.
     */
    suspend fun base64ToImage(
        context: Context,
        base64String: String,
        format: SupportedImageFormat = SupportedImageFormat.PNG
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val safeFormat = when (format) {
            SupportedImageFormat.JPG, SupportedImageFormat.PNG, SupportedImageFormat.WEBP -> format
            else -> SupportedImageFormat.PNG
        }
        var bitmap: Bitmap? = null
        var destUri: Uri? = null
        try {
            val cleanBase64 = if (base64String.contains(",")) {
                base64String.substringAfter(",")
            } else {
                base64String
            }.trim()

            val bytes = Base64.decode(cleanBase64, Base64.DEFAULT)
            bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: return@withContext Result.failure(Exception("Invalid Base64 image payload"))

            val fileName = "base64_decoded_${System.currentTimeMillis()}.${safeFormat.extension}"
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
                    SupportedImageFormat.JPG -> bitmap.compress(Bitmap.CompressFormat.JPEG, 95, stream)
                    SupportedImageFormat.WEBP -> {
                        val webpFmt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            Bitmap.CompressFormat.WEBP_LOSSY
                        } else {
                            @Suppress("DEPRECATION")
                            Bitmap.CompressFormat.WEBP
                        }
                        bitmap.compress(webpFmt, 95, stream)
                    }
                    else -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                }
                stream.flush()
            }

            MediaStoreUtils.finishMediaDownload(context, createdUri, safeFormat.mimeType)
            Result.success(createdUri)
        } catch (e: Exception) {
            destUri?.let { runCatching { MediaStoreUtils.deleteMedia(context, it) } }
            Result.failure(Exception("Failed to decode Base64 to image: ${e.localizedMessage}", e))
        } finally {
            bitmap?.recycle()
        }
    }

    /**
     * Compiles multiple images into a standard multi-page PDF document in Downloads/PocketStudio.
     */
    suspend fun imagesToPdf(
        context: Context,
        imageUris: List<Uri>,
        outputDocName: String = "PocketStudio_Document"
    ): Result<Uri> = withContext(Dispatchers.IO) {
        if (imageUris.isEmpty()) return@withContext Result.failure(Exception("No images selected for PDF creation"))

        val pdfDocument = PdfDocument()
        var destUri: Uri? = null
        try {
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            var pageCount = 0

            imageUris.forEach { uri ->
                val decodeResult = ImageDecoderHelper.decodeBitmap(context, uri, maxDimension = 2048)
                if (decodeResult.isSuccess) {
                    val bitmap = decodeResult.getOrThrow()
                    try {
                        pageCount++
                        val pageW = 595
                        val pageH = 842
                        val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageCount).create()
                        val page = pdfDocument.startPage(pageInfo)

                        val canvas = page.canvas
                        val margin = 24f
                        val availW = pageW - (margin * 2)
                        val availH = pageH - (margin * 2)

                        val imgAspect = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1).toFloat()
                        val pageAspect = availW / availH

                        val drawW: Float
                        val drawH: Float
                        if (imgAspect > pageAspect) {
                            drawW = availW
                            drawH = availW / imgAspect
                        } else {
                            drawH = availH
                            drawW = availH * imgAspect
                        }

                        val left = margin + (availW - drawW) / 2f
                        val top = margin + (availH - drawH) / 2f

                        val destRect = android.graphics.RectF(left, top, left + drawW, top + drawH)
                        canvas.drawBitmap(bitmap, null, destRect, paint)
                        pdfDocument.finishPage(page)
                    } finally {
                        bitmap.recycle()
                    }
                }
            }

            if (pageCount == 0) {
                return@withContext Result.failure(IllegalStateException("Could not decode any selected images for PDF"))
            }

            val fileName = "${outputDocName}_${System.currentTimeMillis()}.pdf"
            val createdUri = MediaStoreUtils.createDocumentUri(
                context = context,
                fileName = fileName,
                mimeType = "application/pdf"
            )
            destUri = createdUri

            val outputStream = MediaStoreUtils.openOutputStream(context, createdUri)
                ?: throw IllegalStateException("Cannot open PDF destination stream")

            outputStream.use { stream: OutputStream ->
                pdfDocument.writeTo(stream)
                stream.flush()
            }

            MediaStoreUtils.finishMediaDownload(context, createdUri, "application/pdf")
            Result.success(createdUri)
        } catch (e: Exception) {
            destUri?.let { runCatching { MediaStoreUtils.deleteMedia(context, it) } }
            Result.failure(Exception("Image to PDF conversion failed: ${e.localizedMessage}", e))
        } finally {
            runCatching { pdfDocument.close() }
        }
    }

    /**
     * Calculates 64-bit dHash (difference perceptual hash) for visual duplicate detection.
     */
    fun computeDHash(bitmap: Bitmap): Long {
        // Resize to 9x8 grayscale
        val scaled = Bitmap.createScaledBitmap(bitmap, 9, 8, true)
        val pixels = IntArray(72)
        scaled.getPixels(pixels, 0, 9, 0, 0, 9, 8)
        scaled.recycle()

        var hash = 0L
        var bitIndex = 0

        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val left = Color.red(pixels[y * 9 + x])
                val right = Color.red(pixels[y * 9 + (x + 1)])
                if (left > right) {
                    hash = hash or (1L shl bitIndex)
                }
                bitIndex++
            }
        }
        return hash
    }

    /**
     * Scans a list of image Uris and finds visual duplicates using perceptual hashing.
     */
    suspend fun findDuplicates(
        context: Context,
        uris: List<Uri>,
        similarityThresholdPercent: Int = 85
    ): List<DuplicateImageMatch> = withContext(Dispatchers.IO) {
        val matches = mutableListOf<DuplicateImageMatch>()
        val hashes = mutableListOf<Triple<Uri, String, Long>>()

        // Step 1: Compute hashes for all
        for (uri in uris) {
            try {
                val name = MediaStoreUtils.getFileNameFromUri(context, uri)
                val decodeResult = ImageDecoderHelper.decodeBitmap(context, uri, maxDimension = 256)
                if (decodeResult.isSuccess) {
                    val bmp = decodeResult.getOrThrow()
                    val hash = computeDHash(bmp)
                    bmp.recycle()
                    hashes.add(Triple(uri, name, hash))
                }
            } catch (_: Exception) {}
        }

        // Step 2: Compare pairs
        for (i in 0 until hashes.size) {
            for (j in i + 1 until hashes.size) {
                val itemA = hashes[i]
                val itemB = hashes[j]
                val hammingDist = java.lang.Long.bitCount(itemA.third xor itemB.third)
                // 64 bits total: similarity = (64 - distance) / 64 * 100
                val similarity = (((64 - hammingDist).toFloat() / 64f) * 100f).roundToInt()

                if (similarity >= similarityThresholdPercent) {
                    matches.add(
                        DuplicateImageMatch(
                            uriA = itemA.first,
                            nameA = itemA.second,
                            uriB = itemB.first,
                            nameB = itemB.second,
                            similarityPercentage = similarity,
                            hammingDistance = hammingDist
                        )
                    )
                }
            }
        }

        matches.sortedByDescending { it.similarityPercentage }
    }
}

