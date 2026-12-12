package com.mediaflow.downloader.util

import android.util.Log
import java.io.File
import java.io.FileInputStream

/**
 * Validates downloaded media bytes to ensure the file is an actual valid media container
 * and not an HTML error page, JSON error, or corrupt byte stream.
 */
object MediaValidator {

    private const val TAG = "MediaValidator"

    fun validateMediaFile(file: File, expectedContainer: String): Result<Unit> {
        if (!file.exists() || file.length() <= 0) {
            return Result.failure(Exception("Downloaded file is empty (0 bytes)."))
        }

        val fileSize = file.length()
        if (fileSize < 512) {
            // Check if it's text/html error
            val preview = runCatching { file.readText().take(200) }.getOrDefault("")
            if (preview.contains("<html", ignoreCase = true) ||
                preview.contains("<!DOCTYPE", ignoreCase = true) ||
                preview.contains("error", ignoreCase = true)
            ) {
                return Result.failure(Exception("Server returned an invalid media response instead of playable media data."))
            }
        }

        val header = ByteArray(32)
        val bytesRead = try {
            FileInputStream(file).use { it.read(header) }
        } catch (e: Exception) {
            return Result.failure(Exception("Cannot read media header: ${e.message}"))
        }

        if (bytesRead < 8) {
            return Result.failure(Exception("Downloaded file is too small to be valid media."))
        }

        // Check for HTML text in header
        val headerString = String(header, 0, bytesRead)
        if (headerString.contains("<html", ignoreCase = true) ||
            headerString.contains("<!doc", ignoreCase = true) ||
            headerString.startsWith("{\"", ignoreCase = true)
        ) {
            return Result.failure(Exception("Server returned an invalid media response (HTML/JSON) instead of video data."))
        }

        val ext = expectedContainer.lowercase()
        val isValid = when (ext) {
            "mp4", "m4v", "m4a", "mov" -> {
                // MP4/MOV contains 'ftyp' at bytes 4..7 or moov/mdat/free/wide
                val isFtyp = (header[4] == 'f'.code.toByte() &&
                        header[5] == 't'.code.toByte() &&
                        header[6] == 'y'.code.toByte() &&
                        header[7] == 'p'.code.toByte())
                isFtyp || headerString.contains("moov") || headerString.contains("mdat") ||
                        headerString.contains("wide") || headerString.contains("free")
            }
            "webm", "mkv" -> {
                // EBML header 0x1A 0x45 0xDF 0xA3
                (header[0] == 0x1A.toByte() && header[1] == 0x45.toByte() &&
                        header[2] == 0xDF.toByte() && header[3] == 0xA3.toByte())
            }
            "avi" -> {
                headerString.startsWith("RIFF") && headerString.contains("AVI")
            }
            "mp3" -> {
                // ID3 tag or MPEG sync word (0xFF 0xFB, 0xFF 0xF3, 0xFF 0xF2)
                (header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte()) ||
                        (header[0] == 0xFF.toByte() && (header[1].toInt() and 0xE0) == 0xE0)
            }
            "wav" -> {
                // RIFF....WAVE header
                (header[0] == 'R'.code.toByte() && header[1] == 'I'.code.toByte() &&
                        header[2] == 'F'.code.toByte() && header[3] == 'F'.code.toByte()) &&
                        headerString.contains("WAVE")
            }
            "flac" -> {
                // fLaC
                header[0] == 'f'.code.toByte() && header[1] == 'L'.code.toByte() &&
                        header[2] == 'a'.code.toByte() && header[3] == 'C'.code.toByte()
            }
            "ogg", "opus" -> {
                // OggS
                header[0] == 'O'.code.toByte() && header[1] == 'g'.code.toByte() &&
                        header[2] == 'g'.code.toByte() && header[3] == 'S'.code.toByte()
            }
            "jpg", "jpeg" -> {
                // JPEG starts with 0xFF 0xD8 0xFF
                header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte() && header[2] == 0xFF.toByte()
            }
            "png" -> {
                // PNG starts with 0x89 'P' 'N' 'G'
                header[0] == 0x89.toByte() && header[1] == 'P'.code.toByte() &&
                        header[2] == 'N'.code.toByte() && header[3] == 'G'.code.toByte()
            }
            "webp" -> {
                // RIFF....WEBP
                headerString.startsWith("RIFF") && headerString.contains("WEBP")
            }
            "gif" -> {
                // GIF87a or GIF89a
                headerString.startsWith("GIF87a") || headerString.startsWith("GIF89a")
            }
            else -> {
                // Generic media: ensure not HTML/text/json
                !headerString.startsWith("<") && !headerString.startsWith("{")
            }
        }

        return if (isValid) {
            Log.i(TAG, "Media validation SUCCESS for $ext (${file.length()} bytes)")
            Result.success(Unit)
        } else {
            Log.w(TAG, "Media validation warning for $ext (size=${file.length()} bytes)")
            // If file size is substantial (> 100 KB) and not HTML/JSON, allow it
            if (fileSize > 100 * 1024 && !headerString.contains("<html", ignoreCase = true)) {
                Result.success(Unit)
            } else {
                Result.failure(Exception("Downloaded data failed media validation: incompatible or corrupted $ext format."))
            }
        }
    }
}
