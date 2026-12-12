package com.mediaflow.downloader.util.audio

import android.graphics.Bitmap
import android.net.Uri

enum class SupportedAudioFormat(
    val extension: String,
    val displayName: String,
    val mimeType: String,
    val ffmpegCodec: String,
    val isSupported: Boolean = true
) {
    MP3("mp3", "MP3 (Universal Audio)", "audio/mpeg", "libmp3lame"),
    WAV("wav", "WAV (Uncompressed Studio PCM)", "audio/wav", "pcm_s16le"),
    AAC("aac", "AAC (Advanced Audio Coding)", "audio/aac", "aac"),
    FLAC("flac", "FLAC (Lossless Audio)", "audio/flac", "flac"),
    OGG("ogg", "OGG (Vorbis - Unsupported in bundled FFmpeg)", "audio/ogg", "libvorbis", isSupported = false),
    OPUS("opus", "Opus (Unsupported in bundled FFmpeg)", "audio/opus", "libopus", isSupported = false),
    M4A("m4a", "M4A (Apple Audio)", "audio/mp4", "aac"),
    WMA("wma", "WMA (Windows Media)", "audio/x-ms-wma", "wmav2"),
    AIFF("aiff", "AIFF (Audio Interchange)", "audio/x-aiff", "pcm_s16be"),
    AMR("amr", "AMR (Mobile Voice)", "audio/amr", "libopencore_amrnb")
}

enum class AudioCompressionPreset(
    val displayName: String,
    val targetBitrateKbps: Int,
    val format: SupportedAudioFormat
) {
    LOW("Low Compression (192 kbps MP3 High Quality)", 192, SupportedAudioFormat.MP3),
    BALANCED("Balanced (~60% Smaller - 128 kbps MP3)", 128, SupportedAudioFormat.MP3),
    HIGH("High Compression (~80% Smaller - 64 kbps AAC)", 64, SupportedAudioFormat.M4A),
    VOICE("Voice / Speech Optimized (32 kbps Mono AAC)", 32, SupportedAudioFormat.M4A)
}

data class AudioMetadataDetails(
    val fileName: String,
    val filePath: String,
    val fileSizeBytes: Long,
    val fileSizeFormatted: String,
    val durationMs: Long,
    val durationFormatted: String,
    val title: String?,
    val artist: String?,
    val album: String?,
    val genre: String?,
    val year: String?,
    val trackNumber: String?,
    val sampleRateHz: Int,
    val channels: Int,
    val bitrateBps: Long,
    val mimeType: String,
    val formatName: String,
    val artworkBitmap: Bitmap? = null
)

data class AudioProgressUpdate(
    val percentage: Int,
    val currentTimeSeconds: Double,
    val totalTimeSeconds: Double,
    val speedRatio: Double,
    val estimatedRemainingSeconds: Long,
    val logOutput: String = ""
)

data class BatchAudioTask(
    val id: String = java.util.UUID.randomUUID().toString(),
    val sourceUri: Uri,
    val sourceName: String,
    val sourceSizeBytes: Long = 0L,
    val status: BatchAudioTaskStatus = BatchAudioTaskStatus.PENDING,
    val outputUri: Uri? = null,
    val outputSizeBytes: Long = 0L,
    val progressPercentage: Int = 0,
    val errorMessage: String? = null
)

enum class BatchAudioTaskStatus {
    PENDING,
    PROCESSING,
    COMPLETED,
    FAILED
}

enum class BatchAudioOperation(val displayName: String) {
    CONVERT("Batch Convert Format"),
    COMPRESS("Batch Compress"),
    NORMALIZE("Batch Normalize Loudness"),
    NOISE_REDUCE("Batch Noise Reduction"),
    EDIT_METADATA("Batch Edit ID3 Tags")
}

enum class EqualizerPreset(val displayName: String, val bassGain: Float, val trebleGain: Float) {
    FLAT("Flat (Normal)", 0f, 0f),
    BASS_BOOST("Bass Boost (+6dB Lows)", 6f, 0f),
    TREBLE_BOOST("Treble Boost (+5dB Highs)", 0f, 5f),
    VOCAL_BOOST("Vocal Clarity (+4dB Mids/Highs)", -1f, 4f),
    ROCK("Rock (+4dB Bass, +4dB Treble)", 4f, 4f),
    POP("Pop (+2dB Bass, +3dB Treble)", 2f, 3f),
    ELECTRONIC("Electronic (+7dB Sub-Bass)", 7f, 2f)
}

data class AudioVolumeStats(
    val meanVolumeDb: Float,
    val maxVolumeDb: Float,
    val dynamicRangeDb: Float
)

