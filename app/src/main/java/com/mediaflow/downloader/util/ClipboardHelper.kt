package com.mediaflow.downloader.util

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import com.mediaflow.downloader.domain.detector.PlatformDetector

class ClipboardHelper(private val context: Context, private val detector: PlatformDetector) {

    /**
     * Inspects clipboard once when app is focused in foreground.
     * Respects Android 12+ privacy guidelines.
     */
    fun getSupportedUrlFromClipboard(): String? {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        if (!clipboard.hasPrimaryClip()) return null

        val description = clipboard.primaryClipDescription ?: return null
        if (!description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) &&
            !description.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML)) {
            return null
        }

        val item = clipboard.primaryClip?.getItemAt(0) ?: return null
        val text = item.text?.toString()?.trim() ?: return null

        if (text.startsWith("http://") || text.startsWith("https://") ||
            text.contains(".com/") || text.contains(".it/") || text.contains(".be/")) {
            val detection = detector.detect(text)
            if (detection.isValid) {
                return detection.normalizedUrl
            }
        }

        return null
    }
}
