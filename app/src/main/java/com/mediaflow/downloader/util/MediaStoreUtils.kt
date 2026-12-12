package com.mediaflow.downloader.util

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.mediaflow.downloader.data.model.MediaType
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

object MediaStoreUtils {

    const val SUB_FOLDER = "MediaDownloader"
    private const val TAG = "MediaStoreUtils"
    private const val PREFS_STORAGE = "mediaflow_storage"
    private const val KEY_CUSTOM_TREE_URI = "custom_tree_uri"

    fun getCustomStorageUri(context: Context): Uri? {
        val prefs = context.getSharedPreferences(PREFS_STORAGE, Context.MODE_PRIVATE)
        val uriString = prefs.getString(KEY_CUSTOM_TREE_URI, null) ?: return null
        return runCatching { Uri.parse(uriString) }.getOrNull()
    }

    fun setCustomStorageUri(context: Context, uri: Uri?) {
        val prefs = context.getSharedPreferences(PREFS_STORAGE, Context.MODE_PRIVATE)
        if (uri == null) {
            prefs.edit().remove(KEY_CUSTOM_TREE_URI).apply()
        } else {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (e: Exception) {
                Log.w(TAG, "Failed to take persistable URI permission: ${e.message}")
            }
            prefs.edit().putString(KEY_CUSTOM_TREE_URI, uri.toString()).apply()
        }
    }

    fun getStorageDisplayPath(context: Context, mediaType: MediaType = MediaType.VIDEO): String {
        val customUri = getCustomStorageUri(context)
        if (customUri != null) {
            try {
                val doc = DocumentFile.fromTreeUri(context, customUri)
                if (doc != null && doc.name != null) {
                    return "Custom: ${doc.name}"
                }
                val path = customUri.path
                if (path != null) {
                    return "Custom: ${path.substringAfterLast(":")}"
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error resolving custom storage name: ${e.message}")
            }
        }
        return when (mediaType) {
            MediaType.VIDEO -> "Movies/$SUB_FOLDER"
            MediaType.AUDIO -> "Music/$SUB_FOLDER"
            MediaType.IMAGE -> "Pictures/$SUB_FOLDER"
        }
    }

    fun createMediaUri(
        context: Context,
        fileName: String,
        mediaType: MediaType,
        mimeType: String
    ): Uri {
        val ext = fileName.substringAfterLast(".", "")
        val rawName = fileName.substringBeforeLast(".")
        val uniqueFileName = "${rawName}_${System.currentTimeMillis()}${if (ext.isNotEmpty()) ".$ext" else ""}"

        // Check if user set a custom SAF folder
        val customUri = getCustomStorageUri(context)
        if (customUri != null) {
            try {
                val pickedDir = DocumentFile.fromTreeUri(context, customUri)
                if (pickedDir != null && pickedDir.canWrite()) {
                    val docFile = pickedDir.createFile(mimeType, uniqueFileName)
                    if (docFile != null) {
                        Log.i(TAG, "Successfully created SAF custom document: ${docFile.uri}")
                        return docFile.uri
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Custom SAF folder creation failed: ${e.message}. Falling back to MediaStore.")
            }
        }

        val resolver = context.contentResolver

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, uniqueFileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)

                    val relativePath = when (mediaType) {
                        MediaType.VIDEO -> "${Environment.DIRECTORY_MOVIES}/$SUB_FOLDER"
                        MediaType.AUDIO -> "${Environment.DIRECTORY_MUSIC}/$SUB_FOLDER"
                        MediaType.IMAGE -> "${Environment.DIRECTORY_PICTURES}/$SUB_FOLDER"
                    }
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                }

                val tableUri = when (mediaType) {
                    MediaType.VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    MediaType.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                    MediaType.IMAGE -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                }

                val insertedUri = resolver.insert(tableUri, contentValues)
                if (insertedUri != null) {
                    Log.i(TAG, "Successfully created MediaStore URI: $insertedUri")
                    return insertedUri
                }
            } catch (e: Exception) {
                Log.w(TAG, "MediaStore insert failed: ${e.message}. Using app storage fallback.")
            }
        } else {
            try {
                val baseDir = when (mediaType) {
                    MediaType.VIDEO -> Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
                    MediaType.AUDIO -> Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
                    MediaType.IMAGE -> Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                }
                val targetDir = File(baseDir, SUB_FOLDER)
                if (!targetDir.exists()) targetDir.mkdirs()
                val targetFile = File(targetDir, uniqueFileName)
                return Uri.fromFile(targetFile)
            } catch (e: Exception) {
                Log.w(TAG, "Legacy storage directory failed: ${e.message}")
            }
        }

        // Guaranteed fallback: External Files Directory (writable without storage permissions)
        val fallbackDir = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
            SUB_FOLDER
        )
        if (!fallbackDir.exists()) fallbackDir.mkdirs()
        val fallbackFile = File(fallbackDir, uniqueFileName)
        Log.i(TAG, "Using external storage fallback file: ${fallbackFile.absolutePath}")
        return Uri.fromFile(fallbackFile)
    }

    /**
     * Creates a URI for non-media documents (e.g. .srt, .vtt subtitles) in Downloads/MediaDownloader.
     */
    fun createDocumentUri(
        context: Context,
        fileName: String,
        mimeType: String
    ): Uri {
        val ext = fileName.substringAfterLast(".", "")
        val rawName = fileName.substringBeforeLast(".")
        val uniqueFileName = "${rawName}_${System.currentTimeMillis()}${if (ext.isNotEmpty()) ".$ext" else ""}"

        val customUri = getCustomStorageUri(context)
        if (customUri != null) {
            try {
                val pickedDir = DocumentFile.fromTreeUri(context, customUri)
                if (pickedDir != null && pickedDir.canWrite()) {
                    val docFile = pickedDir.createFile(mimeType, uniqueFileName)
                    if (docFile != null) return docFile.uri
                }
            } catch (e: Exception) {
                Log.w(TAG, "Custom SAF document creation failed: ${e.message}")
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, uniqueFileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$SUB_FOLDER")
                }
                val insertedUri = context.contentResolver.insert(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    contentValues
                )
                if (insertedUri != null) return insertedUri
            } catch (e: Exception) {
                Log.w(TAG, "MediaStore.Downloads insert failed: ${e.message}")
            }
        } else {
            try {
                val baseDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val targetDir = File(baseDir, SUB_FOLDER)
                if (!targetDir.exists()) targetDir.mkdirs()
                return Uri.fromFile(File(targetDir, uniqueFileName))
            } catch (e: Exception) {
                Log.w(TAG, "Legacy Downloads directory failed: ${e.message}")
            }
        }

        val fallbackDir = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
            SUB_FOLDER
        )
        if (!fallbackDir.exists()) fallbackDir.mkdirs()
        return Uri.fromFile(File(fallbackDir, uniqueFileName))
    }

    fun openOutputStream(context: Context, uri: Uri): OutputStream? {
        return try {
            if (uri.scheme == "file") {
                val file = File(uri.path ?: return null)
                file.parentFile?.mkdirs()
                FileOutputStream(file)
            } else {
                context.contentResolver.openOutputStream(uri)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error opening output stream for $uri: ${e.message}", e)
            null
        }
    }

    fun finishMediaDownload(context: Context, uri: Uri, mimeType: String = "") {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri.scheme == ContentResolver.SCHEME_CONTENT) {
                if (uri.authority == MediaStore.AUTHORITY) {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    context.contentResolver.update(uri, values, null, null)
                }
            } else if (uri.scheme == "file") {
                val filePath = uri.path ?: return
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(filePath),
                    if (mimeType.isNotBlank()) arrayOf(mimeType) else null
                ) { path, scannedUri ->
                    Log.i(TAG, "MediaScanner scanned $path -> $scannedUri")
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to finalize media download: ${e.message}")
        }
    }

    fun deleteMedia(context: Context, uri: Uri): Boolean {
        return try {
            if (uri.scheme == "file") {
                val file = File(uri.path ?: return false)
                file.delete()
            } else {
                context.contentResolver.delete(uri, null, null) > 0
            }
        } catch (e: Exception) {
            false
        }
    }

    private fun getShareableUri(context: Context, uri: Uri): Uri {
        return if (uri.scheme == "file") {
            try {
                val file = File(uri.path ?: return uri)
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            } catch (e: Exception) {
                Log.w(TAG, "FileProvider conversion failed: ${e.message}")
                uri
            }
        } else {
            uri
        }
    }

    fun openMediaFile(context: Context, uriString: String, mimeType: String) {
        try {
            val rawUri = Uri.parse(uriString)
            val shareableUri = getShareableUri(context, rawUri)
            val resolvedMime = mimeType.ifBlank {
                try { context.contentResolver.getType(shareableUri) } catch (_: Exception) { null } ?: "video/mp4"
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(shareableUri, resolvedMime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            try {
                val rawUri = Uri.parse(uriString)
                val shareableUri = getShareableUri(context, rawUri)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(shareableUri, "*/*")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (e2: Exception) {
                android.widget.Toast.makeText(context, "No app available to open this media file", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun shareMediaFile(context: Context, uriString: String, mimeType: String, title: String) {
        try {
            val rawUri = Uri.parse(uriString)
            val shareableUri = getShareableUri(context, rawUri)
            val resolvedMime = mimeType.ifBlank {
                try { context.contentResolver.getType(shareableUri) } catch (_: Exception) { null } ?: "video/mp4"
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = resolvedMime
                putExtra(Intent.EXTRA_STREAM, shareableUri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share Media").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            android.widget.Toast.makeText(context, "Unable to share media file", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Attempts to open the containing folder or file manager for a downloaded media file.
     */
    fun openFolderForMedia(context: Context, uriString: String) {
        try {
            val uri = Uri.parse(uriString)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "resource/folder")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                return
            }
        } catch (_: Exception) {}

        // Fallback: Open system file manager or downloads
        try {
            val intent = Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "*/*"
                    addCategory(Intent.CATEGORY_OPENABLE)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Exception) {
                android.widget.Toast.makeText(context, "Storage folder: ${getStorageDisplayPath(context)}", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    fun sanitizeFileName(name: String): String {
        return name.replace(Regex("""[\\/:*?"<>|]"""), "_")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(100)
    }

    fun getFileNameFromUri(context: Context, uri: Uri): String {
        var name = ""
        try {
            if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                    if (nameIndex != -1 && cursor.moveToFirst()) {
                        name = cursor.getString(nameIndex) ?: ""
                    }
                }
            } else if (uri.scheme == "file") {
                name = uri.lastPathSegment ?: ""
            }
        } catch (_: Exception) {}
        if (name.isBlank()) {
            name = uri.lastPathSegment ?: "media"
        }
        return name
    }

    /**
     * Derive a proper MIME type string from a filename extension.
     * Always use this instead of passing MediaType.name directly.
     */
    fun getMimeTypeForFileName(fileName: String): String {
        val ext = fileName.substringAfterLast(".", "").lowercase()
        return when (ext) {
            "mp4", "m4v" -> "video/mp4"
            "webm" -> "video/webm"
            "mkv" -> "video/x-matroska"
            "mov" -> "video/quicktime"
            "avi" -> "video/x-msvideo"
            "3gp" -> "video/3gpp"
            "flv" -> "video/x-flv"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "aac" -> "audio/aac"
            "ogg", "opus" -> "audio/ogg"
            "wav" -> "audio/wav"
            "flac" -> "audio/flac"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "srt" -> "application/x-subrip"
            "vtt" -> "text/vtt"
            "pdf" -> "application/pdf"
            "bmp" -> "image/bmp"
            "svg" -> "image/svg+xml"
            else -> "*/*" // generic fallback — Android will still offer app chooser
        }
    }
}
