package com.mediaflow.downloader.util.video

import android.net.Uri

enum class SupportedVideoFormat(
    val extension: String,
    val displayName: String,
    val mimeType: String,
    val isSupported: Boolean = true
) {
    MP4("mp4", "MP4 (H.264 / AAC)", "video/mp4"),
    MKV("mkv", "MKV (Matroska)", "video/x-matroska"),
    MOV("mov", "MOV (QuickTime)", "video/quicktime"),
    AVI("avi", "AVI (Audio Video Interleave)", "video/x-msvideo"),
    WEBM("webm", "WEBM (VP9 / Opus)", "video/webm", isSupported = false),
    FLV("flv", "FLV (Flash Video)", "video/x-flv"),
    THREE_GP("3gp", "3GP (Mobile)", "video/3gpp")
}

enum class VideoCodec(
    val ffmpegName: String,
    val displayName: String,
    val isSupported: Boolean = true
) {
    H264("libx264", "H.264 / AVC (Most Compatible)"),
    H265("libx265", "H.265 / HEVC (Unsupported in bundled FFmpeg)", isSupported = false),
    VP9("libvpx-vp9", "VP9 (Unsupported in bundled FFmpeg)", isSupported = false),
    VP8("libvpx", "VP8 (Unsupported in bundled FFmpeg)", isSupported = false),
    MPEG4("mpeg4", "MPEG-4"),
    COPY("copy", "Stream Copy (Fastest / Lossless)")
}

enum class AudioExtractionFormat(val extension: String, val displayName: String, val mimeType: String) {
    MP3("mp3", "MP3 Audio", "audio/mpeg"),
    WAV("wav", "WAV (Uncompressed PCM)", "audio/wav"),
    M4A("m4a", "AAC / M4A Audio", "audio/mp4"),
    FLAC("flac", "FLAC (Lossless)", "audio/flac"),
    ORIGINAL("copy", "Original Audio Stream (Lossless Copy)", "audio/*")
}

data class VideoMetadataDetails(
    val fileName: String,
    val filePath: String,
    val fileSizeBytes: Long,
    val fileSizeFormatted: String,
    val durationMs: Long,
    val durationFormatted: String,
    val width: Int,
    val height: Int,
    val resolutionLabel: String,
    val rotationDegrees: Int,
    val frameRate: Float,
    val videoBitrateBps: Long,
    val videoCodec: String,
    val audioCodec: String,
    val audioChannels: Int,
    val audioSampleRateHz: Int,
    val audioBitrateBps: Long,
    val subtitleTracksCount: Int,
    val subtitleLanguages: List<String> = emptyList(),
    val mimeType: String
) {
    val hasAudio: Boolean
        get() = audioChannels > 0 || (audioCodec.isNotBlank() && audioCodec != "Unknown")

    val displayWidth: Int
        get() = if (rotationDegrees % 180 != 0 && height > 0) height else width

    val displayHeight: Int
        get() = if (rotationDegrees % 180 != 0 && width > 0) width else height
}

enum class VideoCropPreset(val label: String, val aspectX: Int, val aspectY: Int) {
    SQUARE_1_1("1:1 Square", 1, 1),
    PORTRAIT_9_16("9:16 Vertical", 9, 16),
    LANDSCAPE_16_9("16:9 Wide", 16, 9),
    CLASSIC_4_3("4:3 Classic", 4, 3)
}

data class VideoProgressUpdate(
    val percentage: Int,
    val currentTimeSeconds: Double,
    val totalTimeSeconds: Double,
    val speedRatio: Double,
    val estimatedRemainingSeconds: Long,
    val logOutput: String = ""
)

data class SubtitleItem(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String
)

data class BatchVideoTask(
    val id: String = java.util.UUID.randomUUID().toString(),
    val sourceUri: Uri,
    val sourceName: String,
    val sourceSizeBytes: Long = 0L,
    val status: BatchVideoTaskStatus = BatchVideoTaskStatus.PENDING,
    val outputUri: Uri? = null,
    val outputSizeBytes: Long = 0L,
    val progressPercentage: Int = 0,
    val errorMessage: String? = null
)

enum class BatchVideoTaskStatus {
    PENDING,
    PROCESSING,
    COMPLETED,
    FAILED
}

enum class VideoSpeedPreset(val multiplier: Float, val label: String) {
    VERY_SLOW(0.25f, "0.25x (Super Slow)"),
    SLOW(0.5f, "0.5x (Slow Motion)"),
    SLIGHTLY_SLOW(0.75f, "0.75x"),
    NORMAL(1.0f, "1.0x (Normal)"),
    SLIGHTLY_FAST(1.25f, "1.25x"),
    FAST(1.5f, "1.5x (Fast)"),
    DOUBLE(2.0f, "2.0x (Double Speed)"),
    QUAD(4.0f, "4.0x (Timelapse)")
}

enum class VideoAspectPreset(val label: String, val aspectX: Int, val aspectY: Int) {
    ORIGINAL("Original", 0, 0),
    SQUARE_1_1("1:1 (Square)", 1, 1),
    LANDSCAPE_16_9("16:9 (Widescreen)", 16, 9),
    PORTRAIT_9_16("9:16 (Story / Reel / Shorts)", 9, 16),
    STANDARD_4_3("4:3 (Classic TV)", 4, 3),
    CINEMA_21_9("21:9 (Ultrawide Cinema)", 21, 9)
}

