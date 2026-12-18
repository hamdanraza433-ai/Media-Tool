package com.mediaflow.downloader.util.video

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.mediaflow.downloader.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt

object VideoInfoInspector {

    private const val TAG = "VideoInfoInspector"

    /**
     * Inspects a video and extracts complete metadata, stream tracks, codecs and properties.
     */
    suspend fun inspectVideo(context: Context, videoUri: Uri): VideoMetadataDetails = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        var fileName = "video"
        var fileSizeBytes = 0L

        // Resolve filename and size from ContentResolver / File
        if (videoUri.scheme == "file") {
            val f = videoUri.path?.let { File(it) }
            if (f != null && f.exists()) {
                fileName = f.name
                fileSizeBytes = f.length()
            }
        } else {
            try {
                context.contentResolver.query(videoUri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIndex != -1) fileName = cursor.getString(nameIndex) ?: fileName
                        if (sizeIndex != -1 && !cursor.isNull(sizeIndex)) {
                            fileSizeBytes = cursor.getLong(sizeIndex)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error querying file cursor: ${e.message}")
            }
            if (fileSizeBytes <= 0L) {
                runCatching {
                    context.contentResolver.openAssetFileDescriptor(videoUri, "r")?.use { afd ->
                        if (afd.length > 0L) fileSizeBytes = afd.length
                    }
                }
            }
        }

        try {
            retriever.setDataSource(context, videoUri)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to setDataSource on retriever: ${e.message}")
        }

        val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
        val durationMs = durationStr?.toLongOrNull() ?: 0L
        val widthStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
        val width = widthStr?.toIntOrNull() ?: 0
        val heightStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
        val height = heightStr?.toIntOrNull() ?: 0
        val rotationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
        val rotation = rotationStr?.toIntOrNull() ?: 0
        val bitrateStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
        val totalBitrate = bitrateStr?.toLongOrNull() ?: 0L
        val mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE) ?: "video/mp4"

        // Track inspection via MediaExtractor
        var videoCodec = "Unknown"
        var audioCodec = "Unknown"
        var frameRate = 0f
        var audioChannels = 0
        var audioSampleRate = 0
        var audioBitrate = 0L
        var subtitleTrackCount = 0
        val subtitleLanguages = mutableListOf<String>()

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, videoUri, null)
            val trackCount = extractor.trackCount
            for (i in 0 until trackCount) {
                val format = extractor.getTrackFormat(i)
                val trackMime = format.getString(MediaFormat.KEY_MIME) ?: ""

                if (trackMime.startsWith("video/")) {
                    videoCodec = formatCodecName(trackMime)
                    if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        frameRate = try {
                            format.getFloat(MediaFormat.KEY_FRAME_RATE)
                        } catch (e: Exception) {
                            format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat()
                        }
                    }
                } else if (trackMime.startsWith("audio/")) {
                    audioCodec = formatCodecName(trackMime)
                    if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        audioChannels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        audioSampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    }
                    if (format.containsKey(MediaFormat.KEY_BIT_RATE)) {
                        audioBitrate = format.getInteger(MediaFormat.KEY_BIT_RATE).toLong()
                    }
                } else if (trackMime.startsWith("text/") || trackMime.contains("subtitle") || trackMime.contains("sub")) {
                    subtitleTrackCount++
                    val lang = if (format.containsKey(MediaFormat.KEY_LANGUAGE)) {
                        format.getString(MediaFormat.KEY_LANGUAGE) ?: "Undetermined"
                    } else "Undetermined"
                    subtitleLanguages.add(lang)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "MediaExtractor inspection failed: ${e.message}")
        } finally {
            try {
                extractor.release()
            } catch (ignored: Exception) {}
        }

        try {
            retriever.release()
        } catch (ignored: Exception) {}

        // Fallback for frame rate if 0
        if (frameRate <= 0f) {
            frameRate = 30f
        }

        // Resolution label formatting
        val maxDim = maxOf(width, height)
        val minDim = minOf(width, height)
        val resLabel = when {
            minDim >= 2160 || maxDim >= 3840 -> "4K UHD (${width}x${height})"
            minDim >= 1440 || maxDim >= 2560 -> "2K QHD (${width}x${height})"
            minDim >= 1080 || maxDim >= 1920 -> "1080p Full HD (${width}x${height})"
            minDim >= 720 || maxDim >= 1280 -> "720p HD (${width}x${height})"
            minDim >= 480 -> "480p SD (${width}x${height})"
            minDim > 0 -> "${minDim}p (${width}x${height})"
            else -> "Unknown (${width}x${height})"
        }

        VideoMetadataDetails(
            fileName = fileName,
            filePath = videoUri.toString(),
            fileSizeBytes = fileSizeBytes,
            fileSizeFormatted = FormatUtils.formatFileSize(fileSizeBytes),
            durationMs = durationMs,
            durationFormatted = FormatUtils.formatDurationMs(durationMs),
            width = width,
            height = height,
            resolutionLabel = resLabel,
            rotationDegrees = rotation,
            frameRate = frameRate,
            videoBitrateBps = totalBitrate,
            videoCodec = videoCodec,
            audioCodec = audioCodec,
            audioChannels = audioChannels,
            audioSampleRateHz = audioSampleRate,
            audioBitrateBps = audioBitrate,
            subtitleTracksCount = subtitleTrackCount,
            subtitleLanguages = subtitleLanguages,
            mimeType = mimeType
        )
    }

    private fun formatCodecName(mime: String): String = when {
        mime.contains("avc") || mime.contains("h264") -> "H.264 (AVC)"
        mime.contains("hevc") || mime.contains("h265") -> "H.265 (HEVC)"
        mime.contains("vp9") -> "VP9"
        mime.contains("vp8") -> "VP8"
        mime.contains("av01") || mime.contains("av1") -> "AV1"
        mime.contains("mp4v") -> "MPEG-4"
        mime.contains("mp4a-latm") || mime.contains("aac") -> "AAC"
        mime.contains("mp3") || mime.contains("mpeg") -> "MP3"
        mime.contains("opus") -> "Opus"
        mime.contains("flac") -> "FLAC"
        mime.contains("vorbis") -> "Vorbis"
        mime.contains("pcm") -> "PCM"
        else -> mime.substringAfter("/")
    }

    /**
     * Extracts a frame bitmap at a specific millisecond timestamp.
     */
    suspend fun extractFrame(context: Context, videoUri: Uri, timeMs: Long): Bitmap? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, videoUri)
            val timeUs = timeMs.coerceAtLeast(0L) * 1000L
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to extract frame at $timeMs ms: ${e.message}")
            null
        } finally {
            try { retriever.release() } catch (ignored: Exception) {}
        }
    }

    /**
     * Extracts multiple frames at regular intervals throughout the video.
     */
    suspend fun extractFrameIntervals(
        context: Context,
        videoUri: Uri,
        intervalSeconds: Int,
        maxFrames: Int = 30
    ): List<Pair<Long, Bitmap>> = withContext(Dispatchers.IO) {
        val details = inspectVideo(context, videoUri)
        val totalMs = details.durationMs
        if (totalMs <= 0) return@withContext emptyList()

        val intervalMs = (intervalSeconds * 1000L).coerceAtLeast(1000L)
        val frameTimes = mutableListOf<Long>()
        var current = 0L
        while (current < totalMs && frameTimes.size < maxFrames) {
            frameTimes.add(current)
            current += intervalMs
        }

        val retriever = MediaMetadataRetriever()
        val results = mutableListOf<Pair<Long, Bitmap>>()
        try {
            retriever.setDataSource(context, videoUri)
            for (time in frameTimes) {
                val bmp = retriever.getFrameAtTime(time * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (bmp != null) {
                    results.add(Pair(time, bmp))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Frame interval extraction failed: ${e.message}")
        } finally {
            try { retriever.release() } catch (ignored: Exception) {}
        }
        results
    }

    /**
     * Generates a Contact Sheet / Storyboard collage (e.g. 3x3 or 4x4 grid) with timestamps on each tile.
     */
    suspend fun generateContactSheet(
        context: Context,
        videoUri: Uri,
        columns: Int = 3,
        rows: Int = 3
    ): Bitmap? = withContext(Dispatchers.IO) {
        val totalTiles = columns * rows
        val details = inspectVideo(context, videoUri)
        val totalMs = details.durationMs
        if (totalMs <= 0) return@withContext null

        val stepMs = totalMs / (totalTiles + 1)
        val timestamps = (1..totalTiles).map { it * stepMs }

        val retriever = MediaMetadataRetriever()
        val frames = mutableListOf<Pair<Long, Bitmap>>()
        try {
            retriever.setDataSource(context, videoUri)
            for (ts in timestamps) {
                val bmp = retriever.getFrameAtTime(ts * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (bmp != null) {
                    frames.add(Pair(ts, bmp))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error capturing contact sheet frames: ${e.message}")
        } finally {
            try { retriever.release() } catch (ignored: Exception) {}
        }

        if (frames.isEmpty()) return@withContext null

        val tileWidth = 320
        val displayW = if (details.rotationDegrees % 180 != 0 && details.height > 0) details.height else details.width
        val displayH = if (details.rotationDegrees % 180 != 0 && details.width > 0) details.width else details.height
        val aspect = displayW.toFloat() / maxOf(1, displayH).toFloat()
        val tileHeight = (tileWidth / if (aspect > 0.2f && aspect < 4f) aspect else 1.777f).roundToInt().coerceAtLeast(120)

        val padding = 12
        val headerHeight = 70
        val collageWidth = columns * tileWidth + (columns + 1) * padding
        val collageHeight = headerHeight + rows * tileHeight + (rows + 1) * padding

        val collage = Bitmap.createBitmap(collageWidth, collageHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(collage)
        canvas.drawColor(Color.rgb(20, 24, 30))

        // Header text paint
        val headerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 24f
            isFakeBoldText = true
        }
        val headerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(180, 190, 205)
            textSize = 16f
        }
        canvas.drawText("Pocket Studio Contact Sheet: ${details.fileName}", padding.toFloat(), 32f, headerTitlePaint)
        canvas.drawText("Resolution: ${displayW}x${displayH} | Duration: ${details.durationFormatted} | Codec: ${details.videoCodec} / ${details.audioCodec}", padding.toFloat(), 58f, headerSubPaint)

        // Tile timestamp badge paint
        val badgeBgPaint = Paint().apply {
            color = Color.argb(190, 0, 0, 0)
        }
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            isFakeBoldText = true
        }

        for (index in 0 until totalTiles) {
            val col = index % columns
            val row = index / columns
            val left = padding + col * (tileWidth + padding)
            val top = headerHeight + padding + row * (tileHeight + padding)

            if (index < frames.size) {
                val (timeMs, rawBmp) = frames[index]
                val scaledTile = Bitmap.createScaledBitmap(rawBmp, tileWidth, tileHeight, true)
                canvas.drawBitmap(scaledTile, left.toFloat(), top.toFloat(), null)
                if (scaledTile != rawBmp) scaledTile.recycle()
                rawBmp.recycle()

                // Timestamp badge in bottom right of tile
                val timeLabel = FormatUtils.formatDurationMs(timeMs)
                val textBounds = Rect()
                badgeTextPaint.getTextBounds(timeLabel, 0, timeLabel.length, textBounds)
                val badgePad = 6
                val badgeLeft = (left + tileWidth - textBounds.width() - badgePad * 2 - 8).toFloat()
                val badgeTop = (top + tileHeight - textBounds.height() - badgePad * 2 - 8).toFloat()
                val badgeRight = (left + tileWidth - 8).toFloat()
                val badgeBottom = (top + tileHeight - 8).toFloat()

                canvas.drawRect(badgeLeft, badgeTop, badgeRight, badgeBottom, badgeBgPaint)
                canvas.drawText(timeLabel, badgeLeft + badgePad, badgeBottom - badgePad, badgeTextPaint)
            }
        }

        collage
    }
}

