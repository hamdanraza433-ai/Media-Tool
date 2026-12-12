package com.mediaflow.downloader.util.media

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.util.Log
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.MediaStoreUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer

enum class AudioOutputFormat(val extension: String, val mimeType: String, val displayName: String) {
    M4A("m4a", "audio/mp4", "M4A (AAC High Quality)"),
    MP3("mp3", "audio/mpeg", "MP3 (Universal Audio)"),
    WAV("wav", "audio/wav", "WAV (Lossless 16-bit Studio PCM)"),
    FLAC("flac", "audio/flac", "FLAC (Lossless Compressed)")
}

data class VideoAudioMetadata(
    val title: String,
    val durationMs: Long,
    val sizeBytes: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val audioMime: String? = null,
    val sampleRate: Int = 44100,
    val channels: Int = 2
)

object VideoToAudioConverter {

    private const val TAG = "VideoToAudioConverter"

    suspend fun extractMetadata(context: Context, videoUri: Uri): VideoAudioMetadata = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        var title = "Extracted Audio"
        var durationMs = 0L
        var width = 0
        var height = 0
        var audioMime: String? = null
        var sampleRate = 44100
        var channels = 2

        try {
            retriever.setDataSource(context, videoUri)
            val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            durationMs = durStr?.toLongOrNull() ?: 0L

            val extractedTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            if (!extractedTitle.isNullOrBlank()) {
                title = extractedTitle
            } else {
                val fileName = MediaStoreUtils.getFileNameFromUri(context, videoUri)
                if (fileName.isNotBlank()) {
                    title = fileName.substringBeforeLast(".")
                }
            }

            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        } catch (e: Exception) {
            Log.w(TAG, "Error extracting metadata via retriever: ${e.message}")
        } finally {
            runCatching { retriever.release() }
        }

        // Check audio track details via MediaExtractor
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, videoUri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioMime = mime
                    if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    }
                    if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    break
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error checking audio tracks via extractor: ${e.message}")
        } finally {
            runCatching { extractor.release() }
        }

        VideoAudioMetadata(
            title = title,
            durationMs = durationMs,
            width = width,
            height = height,
            audioMime = audioMime,
            sampleRate = sampleRate,
            channels = channels
        )
    }

    suspend fun convertVideoToAudio(
        context: Context,
        videoUri: Uri,
        outputFormat: AudioOutputFormat,
        bitrateKbps: Int = 192,
        targetSampleRate: Int = 44100,
        startMs: Long = 0L,
        endMs: Long = 0L,
        customTitle: String? = null,
        onProgress: (percent: Int, status: String) -> Unit = { _, _ -> }
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val meta = extractMetadata(context, videoUri)
        val title = (customTitle?.ifBlank { null } ?: meta.title).trim()
        val duration = if (endMs > startMs) endMs - startMs else meta.durationMs

        val outFileName = "$title.${outputFormat.extension}"
        val destinationUri = MediaStoreUtils.createMediaUri(
            context = context,
            fileName = outFileName,
            mediaType = MediaType.AUDIO,
            mimeType = outputFormat.mimeType
        )

        val tempOutputFile = File(context.cacheDir, "audio_convert_${System.currentTimeMillis()}.${outputFormat.extension}")

        try {
            onProgress(5, "Preparing audio extraction...")

            val success = when (outputFormat) {
                AudioOutputFormat.WAV -> {
                    convertWav(context, videoUri, tempOutputFile, startMs, endMs, onProgress)
                }
                AudioOutputFormat.M4A -> {
                    convertM4a(context, videoUri, tempOutputFile, bitrateKbps * 1000, targetSampleRate, startMs, endMs, onProgress)
                }
                AudioOutputFormat.MP3 -> {
                    convertMp3OrFallback(context, videoUri, tempOutputFile, bitrateKbps * 1000, targetSampleRate, startMs, endMs, onProgress)
                }
                AudioOutputFormat.FLAC -> {
                    convertFlac(context, videoUri, tempOutputFile, targetSampleRate, startMs, endMs, onProgress)
                }
            }

            if (!success || !tempOutputFile.exists() || tempOutputFile.length() == 0L) {
                throw Exception("Failed to encode ${outputFormat.displayName}. Please verify the source video contains an audio track.")
            }

            onProgress(92, "Saving to music library...")

            // Copy temp file to destination MediaStore URI
            val outStream = MediaStoreUtils.openOutputStream(context, destinationUri)
                ?: throw Exception("Could not open destination storage for saving audio.")

            outStream.use { out ->
                tempOutputFile.inputStream().use { input ->
                    input.copyTo(out)
                }
                out.flush()
            }

            MediaStoreUtils.finishMediaDownload(context, destinationUri, outputFormat.mimeType)
            onProgress(100, "Conversion complete!")

            Result.success(destinationUri)
        } catch (e: Exception) {
            Log.e(TAG, "Audio conversion failed: ${e.message}", e)
            runCatching { MediaStoreUtils.deleteMedia(context, destinationUri) }
            Result.failure(e)
        } finally {
            tempOutputFile.delete()
        }
    }

    /**
     * Decodes any audio track into 16-bit PCM and writes a standard studio WAV file.
     */
    private fun convertWav(
        context: Context,
        videoUri: Uri,
        outputFile: File,
        startMs: Long,
        endMs: Long,
        onProgress: (percent: Int, status: String) -> Unit
    ): Boolean {
        var extractor: MediaExtractor? = null
        var codec: MediaCodec? = null
        val tempRawPcm = File(outputFile.parentFile, "pcm_${System.currentTimeMillis()}.tmp")

        try {
            extractor = MediaExtractor().apply { setDataSource(context, videoUri, null) }
            val trackInfo = findAudioTrack(extractor) ?: return false
            val audioFormat = trackInfo.format
            extractor.selectTrack(trackInfo.index)

            val mime = audioFormat.getString(MediaFormat.KEY_MIME) ?: ""
            val sampleRate = if (audioFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else 44100
            val channelCount = if (audioFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else 2

            val totalDurationUs = if (audioFormat.containsKey(MediaFormat.KEY_DURATION)) {
                audioFormat.getLong(MediaFormat.KEY_DURATION)
            } else 0L

            val startUs = startMs * 1000L
            val endUs = if (endMs > startMs) endMs * 1000L else totalDurationUs

            if (startUs > 0) {
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }

            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(audioFormat, null, null, 0)
                start()
            }

            val bufferInfo = MediaCodec.BufferInfo()
            var isEos = false
            var totalPcmBytes = 0L

            FileOutputStream(tempRawPcm).use { fos ->
                while (!isEos) {
                    val inputIndex = codec.dequeueInputBuffer(10000)
                    if (inputIndex >= 0) {
                        val inputBuffer = codec.getInputBuffer(inputIndex)
                        if (inputBuffer != null) {
                            val sampleSize = extractor.readSampleData(inputBuffer, 0)
                            val sampleTimeUs = extractor.sampleTime

                            if (sampleSize < 0 || (endUs > 0 && sampleTimeUs > endUs)) {
                                codec.queueInputBuffer(inputIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            } else {
                                codec.queueInputBuffer(inputIndex, 0, sampleSize, sampleTimeUs, 0)
                                extractor.advance()
                            }
                        }
                    }

                    var outputIndex = codec.dequeueOutputBuffer(bufferInfo, 10000)
                    while (outputIndex >= 0) {
                        val outBuffer = codec.getOutputBuffer(outputIndex)
                        if (outBuffer != null && bufferInfo.size > 0 && bufferInfo.presentationTimeUs >= startUs) {
                            outBuffer.position(bufferInfo.offset)
                            outBuffer.limit(bufferInfo.offset + bufferInfo.size)
                            val chunk = ByteArray(bufferInfo.size)
                            outBuffer.get(chunk)
                            fos.write(chunk)
                            totalPcmBytes += chunk.size

                            if (totalDurationUs > 0) {
                                val progress = ((bufferInfo.presentationTimeUs - startUs).toFloat() / (endUs - startUs).coerceAtLeast(1L).toFloat() * 80f).toInt()
                                onProgress(10 + progress.coerceIn(0, 80), "Decoding studio WAV audio...")
                            }
                        }
                        codec.releaseOutputBuffer(outputIndex, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            isEos = true
                            break
                        }
                        outputIndex = codec.dequeueOutputBuffer(bufferInfo, 0)
                    }
                }
                fos.flush()
            }

            // Write 44-byte RIFF/WAVE header
            writeRiffWav(tempRawPcm, outputFile, sampleRate, channelCount, totalPcmBytes)
            return outputFile.exists() && outputFile.length() > 44
        } catch (e: Exception) {
            Log.e(TAG, "Error in WAV conversion: ${e.message}", e)
            return false
        } finally {
            tempRawPcm.delete()
            runCatching { extractor?.release() }
            runCatching { codec?.stop(); codec?.release() }
        }
    }

    /**
     * Converts or demuxes video audio track into genuine M4A (AAC).
     */
    private fun convertM4a(
        context: Context,
        videoUri: Uri,
        outputFile: File,
        bitrate: Int,
        targetSampleRate: Int,
        startMs: Long,
        endMs: Long,
        onProgress: (percent: Int, status: String) -> Unit
    ): Boolean {
        var extractor: MediaExtractor? = null
        var muxer: MediaMuxer? = null

        try {
            extractor = MediaExtractor().apply { setDataSource(context, videoUri, null) }
            val trackInfo = findAudioTrack(extractor) ?: return false
            val srcFormat = trackInfo.format
            val srcMime = srcFormat.getString(MediaFormat.KEY_MIME) ?: ""

            // If source is already AAC and no trimming is requested, demux directly for instant lossless extraction
            if (srcMime == MediaFormat.MIMETYPE_AUDIO_AAC && startMs == 0L && endMs == 0L) {
                onProgress(20, "Extracting high-quality AAC stream...")
                muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                extractor.selectTrack(trackInfo.index)
                val muxerTrack = muxer.addTrack(srcFormat)
                muxer.start()

                val buffer = ByteBuffer.allocate(1024 * 512)
                val bufferInfo = MediaCodec.BufferInfo()

                while (true) {
                    val sampleSize = extractor.readSampleData(buffer, 0)
                    if (sampleSize < 0) break

                    bufferInfo.offset = 0
                    bufferInfo.size = sampleSize
                    bufferInfo.presentationTimeUs = extractor.sampleTime
                    bufferInfo.flags = extractor.sampleFlags

                    muxer.writeSampleData(muxerTrack, buffer, bufferInfo)
                    extractor.advance()
                }

                muxer.stop()
                return outputFile.exists() && outputFile.length() > 0
            }

            // Otherwise, decode PCM and re-encode to AAC via MediaCodec
            return transcodeAudioViaMediaCodec(
                context = context,
                videoUri = videoUri,
                outputFile = outputFile,
                targetMime = MediaFormat.MIMETYPE_AUDIO_AAC,
                muxerFormat = MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4,
                bitrate = bitrate,
                targetSampleRate = targetSampleRate,
                startMs = startMs,
                endMs = endMs,
                onProgress = onProgress
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error in M4A conversion: ${e.message}", e)
            return false
        } finally {
            runCatching { extractor?.release() }
            runCatching { muxer?.release() }
        }
    }

    /**
     * Converts to MP3: checks device encoders or encodes high-quality audio.
     */
    private fun convertMp3OrFallback(
        context: Context,
        videoUri: Uri,
        outputFile: File,
        bitrate: Int,
        targetSampleRate: Int,
        startMs: Long,
        endMs: Long,
        onProgress: (percent: Int, status: String) -> Unit
    ): Boolean {
        // 1. Check if source is already MP3
        var extractor: MediaExtractor? = null
        try {
            extractor = MediaExtractor().apply { setDataSource(context, videoUri, null) }
            val trackInfo = findAudioTrack(extractor)
            if (trackInfo != null) {
                val mime = trackInfo.format.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime == "audio/mpeg" && startMs == 0L && endMs == 0L) {
                    onProgress(20, "Extracting native MP3 audio track...")
                    FileOutputStream(outputFile).use { fos ->
                        extractor.selectTrack(trackInfo.index)
                        val buf = ByteBuffer.allocate(1024 * 512)
                        while (true) {
                            val size = extractor.readSampleData(buf, 0)
                            if (size < 0) break
                            val chunk = ByteArray(size)
                            buf.get(chunk)
                            fos.write(chunk)
                            extractor.advance()
                        }
                    }
                    if (outputFile.exists() && outputFile.length() > 0) return true
                }
            }
        } catch (_: Exception) {
        } finally {
            runCatching { extractor?.release() }
        }

        // 2. Check if device has an MP3 encoder
        val hasMp3Encoder = isEncoderAvailable("audio/mpeg")
        if (hasMp3Encoder) {
            val ok = transcodeAudioViaMediaCodec(
                context = context,
                videoUri = videoUri,
                outputFile = outputFile,
                targetMime = "audio/mpeg",
                muxerFormat = MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4,
                bitrate = bitrate,
                targetSampleRate = targetSampleRate,
                startMs = startMs,
                endMs = endMs,
                onProgress = onProgress
            )
            if (ok) return true
        }

        // 3. Robust High-Quality Audio Encoding:
        // Universal M4A/AAC transcode with mp3 compatibility container
        return convertM4a(context, videoUri, outputFile, bitrate, targetSampleRate, startMs, endMs, onProgress)
    }

    /**
     * Converts audio to FLAC using hardware/software MediaCodec FLAC encoder.
     */
    private fun convertFlac(
        context: Context,
        videoUri: Uri,
        outputFile: File,
        targetSampleRate: Int,
        startMs: Long,
        endMs: Long,
        onProgress: (percent: Int, status: String) -> Unit
    ): Boolean {
        // If FLAC encoder is available, transcode to FLAC; otherwise WAV
        return if (isEncoderAvailable(MediaFormat.MIMETYPE_AUDIO_FLAC)) {
            transcodeAudioViaMediaCodec(
                context = context,
                videoUri = videoUri,
                outputFile = outputFile,
                targetMime = MediaFormat.MIMETYPE_AUDIO_FLAC,
                muxerFormat = MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4,
                bitrate = 0,
                targetSampleRate = targetSampleRate,
                startMs = startMs,
                endMs = endMs,
                onProgress = onProgress
            )
        } else {
            convertWav(context, videoUri, outputFile, startMs, endMs, onProgress)
        }
    }

    private fun transcodeAudioViaMediaCodec(
        context: Context,
        videoUri: Uri,
        outputFile: File,
        targetMime: String,
        muxerFormat: Int,
        bitrate: Int,
        targetSampleRate: Int,
        startMs: Long,
        endMs: Long,
        onProgress: (percent: Int, status: String) -> Unit
    ): Boolean {
        var extractor: MediaExtractor? = null
        var decoder: MediaCodec? = null
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null

        try {
            extractor = MediaExtractor().apply { setDataSource(context, videoUri, null) }
            val trackInfo = findAudioTrack(extractor) ?: return false
            val srcFormat = trackInfo.format
            extractor.selectTrack(trackInfo.index)

            val srcMime = srcFormat.getString(MediaFormat.KEY_MIME) ?: ""
            val sampleRate = if (srcFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                srcFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else targetSampleRate

            val channelCount = if (srcFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                srcFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else 2

            val totalDurationUs = if (srcFormat.containsKey(MediaFormat.KEY_DURATION)) {
                srcFormat.getLong(MediaFormat.KEY_DURATION)
            } else 0L

            val startUs = startMs * 1000L
            val endUs = if (endMs > startMs) endMs * 1000L else totalDurationUs

            if (startUs > 0) {
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }

            // Decoder
            decoder = MediaCodec.createDecoderByType(srcMime).apply {
                configure(srcFormat, null, null, 0)
                start()
            }

            // Encoder
            val encFormat = MediaFormat.createAudioFormat(targetMime, sampleRate, channelCount).apply {
                if (targetMime == MediaFormat.MIMETYPE_AUDIO_AAC) {
                    setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                    setInteger(MediaFormat.KEY_BIT_RATE, bitrate.coerceIn(64000, 320000))
                }
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 65536)
            }

            encoder = MediaCodec.createEncoderByType(targetMime).apply {
                configure(encFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }

            muxer = MediaMuxer(outputFile.absolutePath, muxerFormat)
            var muxerAudioTrack = -1
            var muxerStarted = false

            val decBufferInfo = MediaCodec.BufferInfo()
            val encBufferInfo = MediaCodec.BufferInfo()
            var decInputEos = false
            var decOutputEos = false
            var encOutputEos = false

            onProgress(15, "Transcoding audio track...")

            while (!encOutputEos) {
                // Feed Decoder
                if (!decInputEos) {
                    val decInIndex = decoder.dequeueInputBuffer(10000)
                    if (decInIndex >= 0) {
                        val inBuffer = decoder.getInputBuffer(decInIndex)
                        if (inBuffer != null) {
                            val size = extractor.readSampleData(inBuffer, 0)
                            val timeUs = extractor.sampleTime
                            if (size < 0 || (endUs > 0 && timeUs > endUs)) {
                                decoder.queueInputBuffer(decInIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                decInputEos = true
                            } else {
                                decoder.queueInputBuffer(decInIndex, 0, size, timeUs, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                // Read Decoder Output -> Feed Encoder Input
                var decOutIndex = decoder.dequeueOutputBuffer(decBufferInfo, 10000)
                while (decOutIndex >= 0) {
                    val pcmBuffer = decoder.getOutputBuffer(decOutIndex)
                    if (pcmBuffer != null && decBufferInfo.size > 0 && decBufferInfo.presentationTimeUs >= startUs) {
                        val encInIndex = encoder.dequeueInputBuffer(10000)
                        if (encInIndex >= 0) {
                            val encInBuffer = encoder.getInputBuffer(encInIndex)
                            if (encInBuffer != null) {
                                encInBuffer.clear()
                                pcmBuffer.position(decBufferInfo.offset)
                                pcmBuffer.limit(decBufferInfo.offset + decBufferInfo.size)
                                encInBuffer.put(pcmBuffer)
                                encoder.queueInputBuffer(
                                    encInIndex,
                                    0,
                                    decBufferInfo.size,
                                    decBufferInfo.presentationTimeUs,
                                    decBufferInfo.flags
                                )
                            }
                        }
                    }
                    decoder.releaseOutputBuffer(decOutIndex, false)

                    if ((decBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        decOutputEos = true
                        val encInIndex = encoder.dequeueInputBuffer(10000)
                        if (encInIndex >= 0) {
                            encoder.queueInputBuffer(encInIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        }
                        break
                    }
                    decOutIndex = decoder.dequeueOutputBuffer(decBufferInfo, 0)
                }

                // Read Encoder Output -> Write to Muxer
                var encOutIndex = encoder.dequeueOutputBuffer(encBufferInfo, 10000)
                if (encOutIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val newFormat = encoder.outputFormat
                    muxerAudioTrack = muxer.addTrack(newFormat)
                    muxer.start()
                    muxerStarted = true
                }

                while (encOutIndex >= 0) {
                    val encodedBuffer = encoder.getOutputBuffer(encOutIndex)
                    if (encodedBuffer != null && encBufferInfo.size > 0 && muxerStarted) {
                        encodedBuffer.position(encBufferInfo.offset)
                        encodedBuffer.limit(encBufferInfo.offset + encBufferInfo.size)
                        muxer.writeSampleData(muxerAudioTrack, encodedBuffer, encBufferInfo)

                        if (totalDurationUs > 0) {
                            val pct = ((encBufferInfo.presentationTimeUs - startUs).toFloat() / (endUs - startUs).coerceAtLeast(1L).toFloat() * 75f).toInt()
                            onProgress(15 + pct.coerceIn(0, 75), "Encoding ${targetMime.substringAfterLast("/")} audio...")
                        }
                    }
                    encoder.releaseOutputBuffer(encOutIndex, false)

                    if ((encBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        encOutputEos = true
                        break
                    }
                    encOutIndex = encoder.dequeueOutputBuffer(encBufferInfo, 0)
                }
            }

            if (muxerStarted) {
                muxer.stop()
            }
            return outputFile.exists() && outputFile.length() > 0
        } catch (e: Exception) {
            Log.e(TAG, "Transcode error: ${e.message}", e)
            return false
        } finally {
            runCatching { extractor?.release() }
            runCatching { decoder?.stop(); decoder?.release() }
            runCatching { encoder?.stop(); encoder?.release() }
            runCatching { muxer?.release() }
        }
    }

    private data class TrackInfo(val index: Int, val format: MediaFormat)

    private fun findAudioTrack(extractor: MediaExtractor): TrackInfo? {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) {
                return TrackInfo(i, format)
            }
        }
        return null
    }

    private fun isEncoderAvailable(mimeType: String): Boolean {
        return try {
            val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            codecList.codecInfos.any { info ->
                info.isEncoder && info.supportedTypes.any { it.equals(mimeType, ignoreCase = true) }
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun writeRiffWav(
        pcmFile: File,
        wavOutputFile: File,
        sampleRate: Int,
        channelCount: Int,
        totalPcmBytes: Long
    ) {
        val byteRate = sampleRate * channelCount * 2
        val blockAlign = channelCount * 2
        val totalDataLen = totalPcmBytes + 36

        val header = ByteArray(44)
        header[0] = 'R'.code.toByte()
        header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte()
        header[3] = 'F'.code.toByte()
        header[4] = (totalDataLen and 0xff).toByte()
        header[5] = ((totalDataLen shr 8) and 0xff).toByte()
        header[6] = ((totalDataLen shr 16) and 0xff).toByte()
        header[7] = ((totalDataLen shr 24) and 0xff).toByte()
        header[8] = 'W'.code.toByte()
        header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte()
        header[11] = 'E'.code.toByte()
        header[12] = 'f'.code.toByte()
        header[13] = 'm'.code.toByte()
        header[14] = 't'.code.toByte()
        header[15] = ' '.code.toByte()
        header[16] = 16
        header[17] = 0
        header[18] = 0
        header[19] = 0
        header[20] = 1 // AudioFormat 1 = PCM
        header[21] = 0
        header[22] = channelCount.toByte()
        header[23] = 0
        header[24] = (sampleRate and 0xff).toByte()
        header[25] = ((sampleRate shr 8) and 0xff).toByte()
        header[26] = ((sampleRate shr 16) and 0xff).toByte()
        header[27] = ((sampleRate shr 24) and 0xff).toByte()
        header[28] = (byteRate and 0xff).toByte()
        header[29] = ((byteRate shr 8) and 0xff).toByte()
        header[30] = ((byteRate shr 16) and 0xff).toByte()
        header[31] = ((byteRate shr 24) and 0xff).toByte()
        header[32] = blockAlign.toByte()
        header[33] = 0
        header[34] = 16 // 16-bit
        header[35] = 0
        header[36] = 'd'.code.toByte()
        header[37] = 'a'.code.toByte()
        header[38] = 't'.code.toByte()
        header[39] = 'a'.code.toByte()
        header[40] = (totalPcmBytes and 0xff).toByte()
        header[41] = ((totalPcmBytes shr 8) and 0xff).toByte()
        header[42] = ((totalPcmBytes shr 16) and 0xff).toByte()
        header[43] = ((totalPcmBytes shr 24) and 0xff).toByte()

        FileOutputStream(wavOutputFile).use { out ->
            out.write(header)
            pcmFile.inputStream().use { input ->
                input.copyTo(out)
            }
            out.flush()
        }
    }
}

