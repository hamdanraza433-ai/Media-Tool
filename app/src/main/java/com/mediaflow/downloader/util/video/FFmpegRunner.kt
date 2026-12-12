package com.mediaflow.downloader.util.video

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.MediaStoreUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.util.concurrent.atomic.AtomicReference
import java.util.regex.Pattern

object FFmpegRunner {

    private const val TAG = "FFmpegRunner"
    private val initMutex = Mutex()
    private val execMutex = Mutex()

    @Volatile
    private var verifiedBinaryPath: String? = null

    @Volatile
    private var lastLoadError: String? = null

    private val activeProcess = AtomicReference<Process?>(null)

    private val timePattern = Pattern.compile("time=(\\d+):(\\d+):(\\d+\\.?\\d*)")
    private val speedPattern = Pattern.compile("speed=\\s*([0-9.]+)x")

    /**
     * Resolves and verifies the bundled FFmpeg binary in nativeLibraryDir.
     */
    suspend fun init(context: Context): Boolean = withContext(Dispatchers.IO) {
        initMutex.withLock {
            verifiedBinaryPath?.let { path ->
                if (File(path).exists()) return@withContext true
            }

            val nativeDir = context.applicationInfo.nativeLibraryDir
            val ffmpegFile = File(nativeDir, "libffmpeg.so")

            if (!ffmpegFile.exists()) {
                lastLoadError = "Bundled FFmpeg binary not found in native library directory ($nativeDir)"
                Log.e(TAG, lastLoadError!!)
                return@withContext false
            }

            if (!ffmpegFile.canExecute()) {
                runCatching { ffmpegFile.setExecutable(true, false) }
            }

            return@withContext try {
                val probe = ProcessBuilder(ffmpegFile.absolutePath, "-version")
                    .redirectErrorStream(true)
                    .start()
                val output = probe.inputStream.bufferedReader().use { it.readText() }
                val exitCode = probe.waitFor()
                if (exitCode == 0 || output.contains("ffmpeg version", ignoreCase = true)) {
                    verifiedBinaryPath = ffmpegFile.absolutePath
                    lastLoadError = null
                    Log.i(TAG, "FFmpeg binary verified at ${ffmpegFile.absolutePath}")
                    true
                } else {
                    lastLoadError = "FFmpeg binary returned error ($exitCode): ${output.take(200)}"
                    Log.e(TAG, lastLoadError!!)
                    false
                }
            } catch (e: Exception) {
                lastLoadError = "FFmpeg binary cannot run on this device (${e.message ?: "incompatible CPU/ABI"})"
                Log.e(TAG, lastLoadError!!, e)
                false
            }
        }
    }

    fun isCommandRunning(@Suppress("UNUSED_PARAMETER") context: Context): Boolean {
        val p = activeProcess.get() ?: return false
        return try {
            p.exitValue()
            false
        } catch (_: IllegalThreadStateException) {
            true
        }
    }

    fun cancel(@Suppress("UNUSED_PARAMETER") context: Context) {
        val process = activeProcess.getAndSet(null) ?: return
        try {
            process.destroy()
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                if (process.isAlive) {
                    process.destroyForcibly()
                }
            }
            Log.i(TAG, "FFmpeg running process cancelled")
        } catch (e: Exception) {
            Log.w(TAG, "Error cancelling FFmpeg process: ${e.message}")
        }
    }

    /**
     * Executes an FFmpeg command cleanly via ProcessBuilder with merged stdout/stderr and progress tracking.
     */
    suspend fun execute(
        context: Context,
        cmdArray: Array<String>,
        totalDurationSeconds: Double = 0.0,
        onProgress: ((VideoProgressUpdate) -> Unit)? = null,
        onLogLine: ((String) -> Unit)? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val loaded = init(context)
        val binaryPath = verifiedBinaryPath
        if (!loaded || binaryPath == null) {
            return@withContext Result.failure(
                IllegalStateException(lastLoadError ?: "FFmpeg binary not supported on this device")
            )
        }

        // Cancel any lingering process before acquiring execution lock
        cancel(context)

        execMutex.withLock {
            coroutineContext.ensureActive()

            var process: Process? = null
            val tailLines = ArrayDeque<String>(60)

            try {
                val fullCmd = ArrayList<String>(cmdArray.size + 1).apply {
                    add(binaryPath)
                    addAll(cmdArray)
                }
                Log.d(TAG, "Executing FFmpeg: ${fullCmd.joinToString(" ")}")

                process = ProcessBuilder(fullCmd)
                    .redirectErrorStream(true)
                    .start()
                activeProcess.set(process)

                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val line = reader.readLine() ?: break
                        if (tailLines.size >= 60) tailLines.removeFirst()
                        tailLines.addLast(line)
                        onLogLine?.invoke(line)

                        if (onProgress != null && totalDurationSeconds > 0.0) {
                            parseProgress(line, totalDurationSeconds)?.let { onProgress(it) }
                        }
                    }
                }

                val exitCode = process.waitFor()
                if (exitCode == 0) {
                    Log.i(TAG, "FFmpeg command succeeded")
                    Result.success(Unit)
                } else {
                    val errorSummary = tailLines
                        .filter { it.isNotBlank() }
                        .takeLast(12)
                        .joinToString("\n")
                        .ifBlank { "FFmpeg exited with code $exitCode" }
                    Log.e(TAG, "FFmpeg failed (code=$exitCode): $errorSummary")
                    Result.failure(RuntimeException("FFmpeg error ($exitCode): $errorSummary"))
                }
            } catch (c: kotlinx.coroutines.CancellationException) {
                destroyProcessSafe(process)
                throw c
            } catch (e: Exception) {
                destroyProcessSafe(process)
                Log.e(TAG, "FFmpeg execution exception: ${e.message}", e)
                Result.failure(e)
            } finally {
                activeProcess.compareAndSet(process, null)
                destroyProcessSafe(process)
            }
        }
    }

    private fun destroyProcessSafe(process: Process?) {
        if (process == null) return
        try {
            process.destroy()
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && process.isAlive) {
                process.destroyForcibly()
            }
        } catch (_: Exception) {}
    }

    private fun parseProgress(line: String, totalDurationSeconds: Double): VideoProgressUpdate? {
        val timeMatcher = timePattern.matcher(line)
        if (!timeMatcher.find()) return null

        val hours = timeMatcher.group(1)?.toDoubleOrNull() ?: 0.0
        val minutes = timeMatcher.group(2)?.toDoubleOrNull() ?: 0.0
        val seconds = timeMatcher.group(3)?.toDoubleOrNull() ?: 0.0
        val currentTime = hours * 3600.0 + minutes * 60.0 + seconds

        var speedRatio = 1.0
        val speedMatcher = speedPattern.matcher(line)
        if (speedMatcher.find()) {
            speedRatio = speedMatcher.group(1)?.toDoubleOrNull() ?: 1.0
        }

        val percentage = if (totalDurationSeconds > 0.0) {
            ((currentTime / totalDurationSeconds) * 100.0).toInt().coerceIn(0, 100)
        } else {
            0
        }

        val remainingSec = if (speedRatio > 0.01 && totalDurationSeconds > currentTime) {
            ((totalDurationSeconds - currentTime) / speedRatio).toLong().coerceAtLeast(0L)
        } else {
            0L
        }

        return VideoProgressUpdate(
            percentage = percentage,
            currentTimeSeconds = currentTime,
            totalTimeSeconds = totalDurationSeconds,
            speedRatio = speedRatio,
            estimatedRemainingSeconds = remainingSec,
            logOutput = line
        )
    }

    /**
     * Resolves a Content/File Uri to a temporary working file in cacheDir.
     */
    fun createTempFileFromUri(context: Context, uri: Uri, prefix: String = "input_vid"): File {
        val displayExt = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0)?.substringAfterLast('.', "")?.lowercase() else null
            }
        }.getOrNull()?.takeIf {
            it in setOf(
                "mp4", "mkv", "webm", "mov", "3gp", "flv", "avi", "m4v", "ts",
                "mp3", "wav", "aac", "flac", "ogg", "opus", "m4a", "wma", "aiff", "amr",
                "jpg", "jpeg", "png", "webp"
            )
        }

        val mimeExt = context.contentResolver.getType(uri)?.let { mime ->
            when {
                mime.contains("mp4") -> "mp4"
                mime.contains("mkv") || mime.contains("matroska") -> "mkv"
                mime.contains("webm") -> "webm"
                mime.contains("quicktime") || mime.contains("mov") -> "mov"
                mime.contains("3gpp") -> "3gp"
                mime.contains("x-flv") -> "flv"
                mime.contains("avi") || mime.contains("msvideo") -> "avi"
                mime.contains("mpeg") || mime.contains("mp3") -> "mp3"
                mime.contains("wav") -> "wav"
                mime.contains("aac") -> "aac"
                mime.contains("flac") -> "flac"
                mime.contains("ogg") -> "ogg"
                mime.contains("opus") -> "opus"
                mime.contains("amr") -> "amr"
                mime.contains("png") -> "png"
                mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
                else -> null
            }
        }

        val extension = displayExt ?: mimeExt ?: "mp4"
        val tempFile = File.createTempFile(prefix, ".$extension", context.cacheDir)
        tempFile.deleteOnExit()

        val inputStream: InputStream? = if (uri.scheme == "file") {
            FileInputStream(File(uri.path ?: throw IllegalArgumentException("Invalid file uri: $uri")))
        } else {
            context.contentResolver.openInputStream(uri)
        }

        inputStream?.use { input ->
            FileOutputStream(tempFile).use { output ->
                input.copyTo(output)
            }
        } ?: throw IllegalArgumentException("Could not open stream for uri: $uri")

        return tempFile
    }

    /**
     * Saves a completed file into MediaStore / SAF / fallback storage and finalizes IS_PENDING.
     */
    fun saveTempFileToMediaStore(
        context: Context,
        tempFile: File,
        targetFileName: String,
        mediaType: MediaType,
        mimeType: String
    ): Uri {
        val destUri = MediaStoreUtils.createMediaUri(
            context = context,
            fileName = targetFileName,
            mediaType = mediaType,
            mimeType = mimeType
        )

        try {
            val out = MediaStoreUtils.openOutputStream(context, destUri)
                ?: throw IllegalStateException("Could not open output stream for $destUri")
            out.use { output ->
                FileInputStream(tempFile).use { input ->
                    input.copyTo(output)
                }
                output.flush()
            }
            MediaStoreUtils.finishMediaDownload(context, destUri, mimeType)
            return destUri
        } catch (e: Exception) {
            runCatching { MediaStoreUtils.deleteMedia(context, destUri) }
            throw e
        }
    }
}
