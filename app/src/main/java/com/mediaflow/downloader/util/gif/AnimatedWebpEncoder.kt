package com.mediaflow.downloader.util.gif

import android.graphics.Bitmap
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.OutputStream

/**
 * Encodes a sequence of Bitmaps into a standard Animated WebP (RIFF VP8X + ANIM + ANMF) stream
 * using Android's native single-frame WebP encoder for each frame payload.
 */
class AnimatedWebpEncoder(
    private val width: Int,
    private val height: Int,
    private val loopCount: Int = 0,
    private val quality: Int = 75
) {
    private data class EncodedFrame(
        val payload: ByteArray,
        val durationMs: Int,
        val hasAlpha: Boolean
    )

    private val frames = mutableListOf<EncodedFrame>()
    private var anyAlpha = false

    fun addFrame(bitmap: Bitmap, durationMs: Int) {
        val scaled = if (bitmap.width == width && bitmap.height == height) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, width, height, true)
        }

        val frameHasAlpha = scaled.hasAlpha()
        if (frameHasAlpha) anyAlpha = true

        val baos = ByteArrayOutputStream()
        @Suppress("DEPRECATION")
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
        scaled.compress(format, quality.coerceIn(10, 100), baos)
        if (scaled != bitmap) scaled.recycle()

        val webpBytes = baos.toByteArray()
        val payload = extractFrameChunks(webpBytes)
        if (payload.isNotEmpty()) {
            frames.add(EncodedFrame(payload, durationMs.coerceAtLeast(20), frameHasAlpha))
        }
    }

    fun writeTo(out: OutputStream) {
        if (frames.isEmpty()) throw IllegalStateException("No frames to encode into Animated WebP")

        val body = ByteArrayOutputStream()

        // 1. VP8X chunk (10 bytes payload)
        // Flags: bit 1 (0x02) = Animation, bit 4 (0x10) = Alpha
        val flags = 0x02 or (if (anyAlpha) 0x10 else 0x00)
        body.write("VP8X".toByteArray(Charsets.US_ASCII))
        writeInt32LE(body, 10)
        body.write(flags)
        body.write(0)
        body.write(0)
        body.write(0)
        writeInt24LE(body, width - 1)
        writeInt24LE(body, height - 1)

        // 2. ANIM chunk (6 bytes payload)
        body.write("ANIM".toByteArray(Charsets.US_ASCII))
        writeInt32LE(body, 6)
        // Background color (BGRA = transparent black)
        body.write(0)
        body.write(0)
        body.write(0)
        body.write(0)
        // Loop count (0 = infinite)
        body.write(loopCount and 0xFF)
        body.write((loopCount shr 8) and 0xFF)

        // 3. ANMF chunks
        for (frame in frames) {
            val anmfHeader = ByteArrayOutputStream()
            writeInt24LE(anmfHeader, 0) // Frame X / 2
            writeInt24LE(anmfHeader, 0) // Frame Y / 2
            writeInt24LE(anmfHeader, width - 1)
            writeInt24LE(anmfHeader, height - 1)
            writeInt24LE(anmfHeader, frame.durationMs)
            // Flags: bit 0 = disposal (1 = dispose to background), bit 1 = blending (1 = do not blend)
            anmfHeader.write(0x03)

            val payloadSize = 16 + frame.payload.size
            body.write("ANMF".toByteArray(Charsets.US_ASCII))
            writeInt32LE(body, payloadSize)
            body.write(anmfHeader.toByteArray())
            body.write(frame.payload)
            if (payloadSize % 2 != 0) {
                body.write(0) // RIFF odd-byte padding
            }
        }

        val bodyBytes = body.toByteArray()
        val riffSize = 4 + bodyBytes.size
        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        writeInt32LE(out, riffSize)
        out.write("WEBP".toByteArray(Charsets.US_ASCII))
        out.write(bodyBytes)
        out.flush()
    }

    /**
     * Strips the 12-byte RIFF....WEBP header and extracts VP8 / VP8L / ALPH chunks,
     * converting VP8X single-frame headers if present so only valid ANMF sub-chunks remain.
     */
    private fun extractFrameChunks(webp: ByteArray): ByteArray {
        if (webp.size < 12) return ByteArray(0)
        val out = ByteArrayOutputStream()
        var offset = 12
        while (offset + 8 <= webp.size) {
            val tag = String(webp, offset, 4, Charsets.US_ASCII)
            val chunkSize = readInt32LE(webp, offset + 4)
            val paddedSize = chunkSize + (chunkSize and 1)
            if (offset + 8 + chunkSize > webp.size) break

            if (tag == "VP8 " || tag == "VP8L" || tag == "ALPH") {
                val writeLen = minOf(8 + paddedSize, webp.size - offset)
                out.write(webp, offset, writeLen)
                if (chunkSize % 2 != 0 && writeLen == 8 + chunkSize) {
                    out.write(0)
                }
            }
            offset += 8 + paddedSize
        }
        return out.toByteArray()
    }

    private fun writeInt32LE(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
        out.write((value shr 16) and 0xFF)
        out.write((value shr 24) and 0xFF)
    }

    private fun writeInt24LE(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
        out.write((value shr 16) and 0xFF)
    }

    private fun readInt32LE(bytes: ByteArray, offset: Int): Int {
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }
}

