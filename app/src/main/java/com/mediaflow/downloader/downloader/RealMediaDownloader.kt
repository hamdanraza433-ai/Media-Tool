package com.mediaflow.downloader.downloader

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.util.Log
import com.mediaflow.downloader.data.model.MediaFormat
import com.mediaflow.downloader.data.model.MediaInfo
import com.mediaflow.downloader.util.FallbackDns
import com.mediaflow.downloader.util.MediaMuxerHelper
import com.mediaflow.downloader.util.MediaStoreUtils
import com.mediaflow.downloader.util.MediaValidator
import com.mediaflow.downloader.util.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

class RealMediaDownloader(private val context: Context) : MediaDownloader {

    companion object {
        private const val TAG = "MediaFlow-Audit"
    }

    private val downloadClient: OkHttpClient = OkHttpClient.Builder()
        .dns(FallbackDns)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    override suspend fun download(
        downloadId: Long,
        mediaInfo: MediaInfo,
        format: MediaFormat,
        destinationUri: Uri,
        onProgress: (DownloadProgress) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        Log.i(TAG, "[STAGE 4: Storage Ready] destinationUri=$destinationUri, title=${mediaInfo.title}")
        Log.i(TAG, "[STAGE 5: HTTP Download Start] url=${format.downloadUrl}, quality=${format.qualityLabel}, container=${format.container}")

        val tempPrimaryFile = File(context.cacheDir, "temp_dl_${downloadId}_main.tmp")
        val tempAudioFile = if (format.audioUrl != null) File(context.cacheDir, "temp_dl_${downloadId}_audio.tmp") else null
        val tempMuxedFile = if (format.audioUrl != null) File(context.cacheDir, "temp_dl_${downloadId}_muxed.mp4") else null

        try {
            // Step 1: Download primary stream (video or image or audio) to temporary file
            downloadToFile(
                url = format.downloadUrl,
                targetFile = tempPrimaryFile,
                onProgress = { progress ->
                    // If we need to download audio as well, scale video progress to 80%
                    if (format.audioUrl != null) {
                        val scaledDownloaded = (progress.downloadedBytes * 0.8f).toLong()
                        val scaledTotal = if (progress.totalBytes > 0) (progress.totalBytes * 1.2f).toLong() else -1L
                        onProgress(progress.copy(downloadedBytes = scaledDownloaded, totalBytes = scaledTotal))
                    } else {
                        onProgress(progress)
                    }
                }
            )

            var verifiedFile = tempPrimaryFile

            // Step 2: If separate audio track is specified, download it and native-mux
            if (format.audioUrl != null && tempAudioFile != null && tempMuxedFile != null) {
                Log.i(TAG, "[STAGE 5: Downloading Separate Audio Track] url=${format.audioUrl}")
                downloadToFile(
                    url = format.audioUrl,
                    targetFile = tempAudioFile,
                    onProgress = { audioProg ->
                        val baseDownloaded = (tempPrimaryFile.length() * 0.8f).toLong()
                        val total = tempPrimaryFile.length() + audioProg.totalBytes
                        onProgress(
                            DownloadProgress(
                                downloadedBytes = baseDownloaded + audioProg.downloadedBytes,
                                totalBytes = total,
                                speedBytesPerSec = audioProg.speedBytesPerSec,
                                isComplete = false
                            )
                        )
                    }
                )

                Log.i(TAG, "[STAGE 5: Muxing Video + Audio] native MediaMuxer starting...")
                val muxSuccess = MediaMuxerHelper.muxVideoAndAudio(
                    videoFile = tempPrimaryFile,
                    audioFile = tempAudioFile,
                    outputFile = tempMuxedFile
                )

                if (muxSuccess && tempMuxedFile.exists() && tempMuxedFile.length() > 0) {
                    verifiedFile = tempMuxedFile
                    Log.i(TAG, "[STAGE 5: Muxing Complete] output size=${verifiedFile.length()} bytes")
                } else {
                    Log.w(TAG, "[STAGE 5: Muxing Failed] falling back to primary stream")
                }
            }

            // Step 2b: Audio Demuxing / Transcoding (if audio-only requested)
            if (format.isAudioOnly) {
                val targetContainer = format.container.lowercase()
                if (targetContainer == "wav") {
                    val tempWavFile = File(context.cacheDir, "temp_dl_${downloadId}_decoded.wav")
                    val decoded = MediaMuxerHelper.decodeAudioToWav(tempPrimaryFile, tempWavFile)
                    if (decoded && tempWavFile.exists() && tempWavFile.length() > 0) {
                        verifiedFile = tempWavFile
                        Log.i(TAG, "[STAGE 5: Audio Decoded to WAV] PCM WAV size=${verifiedFile.length()} bytes")
                    } else {
                        Log.w(TAG, "[STAGE 5: WAV Decoding Failed] falling back to primary stream")
                    }
                } else {
                    val tempExtractedAudio = File(context.cacheDir, "temp_dl_${downloadId}_extracted.m4a")
                    val extracted = MediaMuxerHelper.extractAudioTrack(tempPrimaryFile, tempExtractedAudio)
                    if (extracted && tempExtractedAudio.exists() && tempExtractedAudio.length() > 0) {
                        verifiedFile = tempExtractedAudio
                        Log.i(TAG, "[STAGE 5: Audio Demuxed] Extracted audio size=${verifiedFile.length()} bytes")
                    }
                }
            }

            // Step 2c: Image Format Conversion (if image format conversion is requested)
            if (format.mediaType == com.mediaflow.downloader.data.model.MediaType.IMAGE) {
                val targetExt = format.container.lowercase()
                val isJpeg = targetExt == "jpg" || targetExt == "jpeg"
                val isPng = targetExt == "png"
                val isWebp = targetExt == "webp"
                if (isJpeg || isPng || isWebp) {
                    val bmp = android.graphics.BitmapFactory.decodeFile(tempPrimaryFile.absolutePath)
                    if (bmp != null) {
                        val tempConvertedImage = File(context.cacheDir, "temp_dl_${downloadId}_converted.$targetExt")
                        FileOutputStream(tempConvertedImage).use { fos ->
                            val compressFormat = when {
                                isJpeg -> android.graphics.Bitmap.CompressFormat.JPEG
                                isPng -> android.graphics.Bitmap.CompressFormat.PNG
                                android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R -> android.graphics.Bitmap.CompressFormat.WEBP_LOSSY
                                else -> @Suppress("DEPRECATION") android.graphics.Bitmap.CompressFormat.WEBP
                            }
                            bmp.compress(compressFormat, 95, fos)
                            fos.flush()
                        }
                        bmp.recycle()
                        if (tempConvertedImage.exists() && tempConvertedImage.length() > 0) {
                            verifiedFile = tempConvertedImage
                            Log.i(TAG, "[STAGE 5: Image Converted] Converted image to $targetExt (${verifiedFile.length()} bytes)")
                        }
                    }
                }
            }

            // Step 3: Strictly validate the downloaded media bytes
            Log.i(TAG, "[STAGE 5: Validating Media Bytes] size=${verifiedFile.length()} bytes, expected container=${format.container}")
            val validationResult = MediaValidator.validateMediaFile(verifiedFile, format.container)
            if (validationResult.isFailure) {
                val valError = validationResult.exceptionOrNull()?.message
                    ?: "Downloaded data failed media validation: server returned invalid or non-playable media."
                Log.e(TAG, "[STAGE 5: Media Validation Failed] $valError")
                runCatching { MediaStoreUtils.deleteMedia(context, destinationUri) }
                return@withContext Result.failure(IOException(valError))
            }

            // Step 4: Stream verified media bytes into destinationUri (MediaStore or App Storage)
            val outputStream = MediaStoreUtils.openOutputStream(context, destinationUri)
                ?: return@withContext Result.failure(IOException("Failed to open output stream for destination: $destinationUri"))

            val totalBytesToWrite = verifiedFile.length()
            verifiedFile.inputStream().use { input ->
                outputStream.use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var bytesCopied = 0L
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        currentCoroutineContext().ensureActive()
                        out.write(buffer, 0, read)
                        bytesCopied += read
                    }
                    out.flush()
                }
            }

            // Step 5: Finalize MediaStore entry and trigger media scanner
            val mimeType = MediaStoreUtils.getMimeTypeForFileName("${mediaInfo.title}.${format.container}")
            MediaStoreUtils.finishMediaDownload(context, destinationUri, mimeType)

            // Trigger MediaScanner for file paths
            if (destinationUri.scheme == "file") {
                destinationUri.path?.let { p ->
                    MediaScannerConnection.scanFile(context, arrayOf(p), arrayOf(mimeType), null)
                }
            }

            Log.i(TAG, "[STAGE 6: File Finalized] Successfully wrote $totalBytesToWrite bytes to $destinationUri (MIME: $mimeType)")

            // Clean up primary temp file upon successful completion
            runCatching { tempPrimaryFile.delete() }

            onProgress(
                DownloadProgress(
                    downloadedBytes = totalBytesToWrite,
                    totalBytes = totalBytesToWrite,
                    speedBytesPerSec = 0L,
                    isComplete = true
                )
            )

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "[STAGE 5/6: Exception during byte stream download] ${e.message}", e)
            runCatching { MediaStoreUtils.deleteMedia(context, destinationUri) }
            Result.failure(e)
        } finally {
            // Clean up auxiliary temporary files
            runCatching { tempAudioFile?.delete() }
            runCatching { tempMuxedFile?.delete() }
        }
    }

    override fun cleanTempFiles(downloadId: Long) {
        runCatching { File(context.cacheDir, "temp_dl_${downloadId}_main.tmp").delete() }
        runCatching { File(context.cacheDir, "temp_dl_${downloadId}_audio.tmp").delete() }
        runCatching { File(context.cacheDir, "temp_dl_${downloadId}_muxed.mp4").delete() }
        runCatching { File(context.cacheDir, "temp_dl_${downloadId}_decoded.wav").delete() }
        runCatching { File(context.cacheDir, "temp_dl_${downloadId}_extracted.m4a").delete() }
    }

    private suspend fun downloadToFile(
        url: String,
        targetFile: File,
        onProgress: (DownloadProgress) -> Unit
    ) = withContext(Dispatchers.IO) {
        val existingBytes = if (targetFile.exists()) targetFile.length() else 0L

        val requestBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", NetworkClient.USER_AGENT_MOBILE)
            .header("Accept", "*/*")
            .header("Accept-Encoding", "identity")

        if (existingBytes > 0L) {
            requestBuilder.header("Range", "bytes=$existingBytes-")
            Log.i(TAG, "[HTTP GET Resuming Range] url=$url, existingBytes=$existingBytes")
        }

        val referer = getPlatformReferer(url)
        if (referer != null) requestBuilder.header("Referer", referer)

        val response: Response = downloadClient.newCall(requestBuilder.build()).execute()
        Log.i(TAG, "[HTTP Response] code=${response.code}, url=$url")

        val isPartial = response.code == 206
        if (!response.isSuccessful && !isPartial) {
            throw IOException("Server returned error HTTP ${response.code}: ${response.message}")
        }

        val body = response.body ?: throw IOException("Empty response received from download server.")

        val contentType = body.contentType()?.toString()?.lowercase() ?: ""
        if (contentType.startsWith("text/html") || contentType.startsWith("text/plain") || contentType.startsWith("application/json")) {
            throw IOException("Server returned an invalid media response ($contentType) instead of playable media data.")
        }

        val append = isPartial && existingBytes > 0L
        if (existingBytes > 0L && !append) {
            Log.w(TAG, "[HTTP GET Range Ignored] Server returned ${response.code}; restarting temp file")
            runCatching { targetFile.delete() }
        }
        val startingBytes = if (append) existingBytes else 0L
        val contentLength = body.contentLength()
        val totalBytes = if (append && contentLength > 0L) {
            startingBytes + contentLength
        } else if (contentLength > 0L) {
            contentLength
        } else -1L

        var downloadedBytes = startingBytes
        val buffer = ByteArray(32 * 1024)

        var lastProgressTime = System.currentTimeMillis()
        var bytesSinceLastCalc = 0L
        var currentSpeed = 0L

        val inputStream = body.byteStream()
        FileOutputStream(targetFile, append).use { out ->
            inputStream.use { input ->
                var bytesRead: Int
                while (input.read(buffer).also { bytesRead = it } != -1) {
                    currentCoroutineContext().ensureActive()
                    out.write(buffer, 0, bytesRead)
                    downloadedBytes += bytesRead
                    bytesSinceLastCalc += bytesRead

                    val now = System.currentTimeMillis()
                    val elapsed = now - lastProgressTime
                    if (elapsed >= 300) {
                        currentSpeed = if (elapsed > 0) (bytesSinceLastCalc * 1000L) / elapsed else 0L
                        bytesSinceLastCalc = 0L
                        lastProgressTime = now

                        onProgress(
                            DownloadProgress(
                                downloadedBytes = downloadedBytes,
                                totalBytes = totalBytes,
                                speedBytesPerSec = currentSpeed,
                                isComplete = false
                            )
                        )
                    }
                }
                out.flush()
            }
        }
    }

    private fun getPlatformReferer(url: String): String? {
        val lower = url.lowercase()
        return when {
            lower.contains("instagram.com") || lower.contains("cdninstagram.com") || lower.contains("fbcdn.net") -> "https://www.instagram.com/"
            lower.contains("facebook.com") || lower.contains("fb.com") -> "https://www.facebook.com/"
            lower.contains("googlevideo.com") || lower.contains("tiktokcdn") || lower.contains("tikwm.com") || lower.contains("twimg.com") -> null
            lower.contains("redd.it") || lower.contains("reddit.com") -> "https://www.reddit.com/"
            lower.contains("pinterest.com") || lower.contains("pinimg.com") -> "https://www.pinterest.com/"
            else -> null
        }
    }
}
