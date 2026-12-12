package com.mediaflow.downloader.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mediaflow.downloader.MediaFlowApplication
import com.mediaflow.downloader.data.model.DownloadItem
import com.mediaflow.downloader.data.model.MediaFormat
import com.mediaflow.downloader.data.model.MediaInfo
import com.mediaflow.downloader.domain.detector.DetectionResult
import com.mediaflow.downloader.downloader.DownloadProgress
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

sealed interface AnalyzeUiState {
    data object Idle : AnalyzeUiState
    data object Loading : AnalyzeUiState
    data class Success(
        val mediaInfo: MediaInfo,
        val existingDownload: DownloadItem? = null
    ) : AnalyzeUiState
    data class Error(val message: String, val possibleReasons: List<String>) : AnalyzeUiState
}

class HomeViewModel : ViewModel() {

    private val app get() = MediaFlowApplication.instance
    private val detector get() = app.platformDetector
    private val extractorRegistry get() = app.extractorRegistry
    private val downloadManager get() = app.downloadManager
    private val repository get() = app.downloadRepository
    private val clipboardHelper get() = app.clipboardHelper

    private val _urlInput = MutableStateFlow("")
    val urlInput: StateFlow<String> = _urlInput.asStateFlow()

    private val _detectionResult = MutableStateFlow<DetectionResult?>(null)
    val detectionResult: StateFlow<DetectionResult?> = _detectionResult.asStateFlow()

    private val _analyzeState = MutableStateFlow<AnalyzeUiState>(AnalyzeUiState.Idle)
    val analyzeState: StateFlow<AnalyzeUiState> = _analyzeState.asStateFlow()

    private val _clipboardDetectedUrl = MutableStateFlow<String?>(null)
    val clipboardDetectedUrl: StateFlow<String?> = _clipboardDetectedUrl.asStateFlow()

    val recentDownloads: StateFlow<List<DownloadItem>> = repository.downloadsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeProgress: StateFlow<Map<Long, DownloadProgress>> = downloadManager.activeProgress

    init {
        viewModelScope.launch {
            runCatching { repository.refreshDownloads() }
        }
    }

    fun onUrlChanged(newUrl: String) {
        _urlInput.value = newUrl
        // Update detection immediately as user types (lightweight, no network)
        if (newUrl.isNotBlank()) {
            runCatching { _detectionResult.value = detector.detect(newUrl) }
        } else {
            _detectionResult.value = null
        }
        // Reset result card when URL changes
        if (_analyzeState.value !is AnalyzeUiState.Idle) {
            _analyzeState.value = AnalyzeUiState.Idle
        }
    }

    fun checkClipboard() {
        viewModelScope.launch {
            runCatching {
                val detected = clipboardHelper.getSupportedUrlFromClipboard()
                if (!detected.isNullOrBlank() && detected != _urlInput.value) {
                    _clipboardDetectedUrl.value = detected
                }
            }
        }
    }

    fun dismissClipboardBanner() {
        _clipboardDetectedUrl.value = null
    }

    fun useClipboardUrl() {
        val url = _clipboardDetectedUrl.value ?: return
        onUrlChanged(url)
        _clipboardDetectedUrl.value = null
        analyzeUrl()
    }

    /** Paste URL and immediately start analyzing — no extra button tap needed. */
    fun pasteFromClipboard(clipboardText: String) {
        val trimmed = clipboardText.trim()
        onUrlChanged(trimmed)
        // Auto-analyze if it looks like a supported URL
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            analyzeUrl()
        }
    }

    fun analyzeUrl() {
        val raw = _urlInput.value.trim()
        if (raw.isBlank()) {
            _analyzeState.value = AnalyzeUiState.Error(
                message = "Please paste a media URL first.",
                possibleReasons = listOf("The URL field is empty.")
            )
            return
        }

        // Detect platform fresh for the current raw URL
        val detection = try {
            detector.detect(raw).also { _detectionResult.value = it }
        } catch (e: Exception) {
            android.util.Log.e("MediaFlow-Audit", "[STAGE 1: URL Detection Failed] raw=$raw, error=${e.message}")
            _analyzeState.value = AnalyzeUiState.Error(
                message = "Invalid URL: ${e.message}",
                possibleReasons = listOf("The link does not appear to be a valid URL.")
            )
            return
        }

        android.util.Log.i("MediaFlow-Audit", "[STAGE 1: URL Validated] platform=${detection.platform.displayName}, normalizedUrl=${detection.normalizedUrl}")

        if (!detection.isValid) {
            android.util.Log.w("MediaFlow-Audit", "[STAGE 1: URL Not Recognized] raw=$raw")
            _analyzeState.value = AnalyzeUiState.Error(
                message = detection.errorMessage ?: "URL not recognized.",
                possibleReasons = listOf(
                    "Make sure you copied the full URL (starting with https://)",
                    "Supported: YouTube, TikTok, Instagram, Twitter/X, Reddit, Facebook, Pinterest"
                )
            )
            return
        }

        // Don't re-run if already loading or already showing result for same URL
        if (_analyzeState.value is AnalyzeUiState.Loading) return

        _analyzeState.value = AnalyzeUiState.Loading
        android.util.Log.i("MediaFlow-Audit", "[STAGE 2: Extraction Start] platform=${detection.platform}, url=${detection.normalizedUrl}")

        viewModelScope.launch {
            try {
                // Hard 30-second timeout per extraction attempt
                val result = withTimeout(30_000L) {
                    extractorRegistry.extractMedia(detection.platform, detection.normalizedUrl)
                }
                if (result.isSuccess) {
                    val mediaInfo = result.getOrThrow()
                    android.util.Log.i("MediaFlow-Audit", "[STAGE 2: Extraction Success] title=${mediaInfo.title}, formats=${mediaInfo.formats.size}")
                    if (mediaInfo.formats.isEmpty()) {
                        android.util.Log.w("MediaFlow-Audit", "[STAGE 2: No Formats] extracted MediaInfo had 0 formats")
                        _analyzeState.value = AnalyzeUiState.Error(
                            message = "No downloadable streams found for this media.",
                            possibleReasons = listOf(
                                "The video may be private or age-restricted",
                                "Try a different quality or format",
                                "Check that the URL is a direct media link"
                            )
                        )
                    } else {
                        val existing = repository.findExistingDownload(detection.normalizedUrl)
                            ?: repository.findExistingDownload(raw)
                        _analyzeState.value = AnalyzeUiState.Success(mediaInfo, existing)
                    }
                } else {
                    val ex = result.exceptionOrNull()
                    val message = ex?.message ?: "Unable to retrieve media information."
                    android.util.Log.e("MediaFlow-Audit", "[STAGE 2: Extraction Failed] platform=${detection.platform}, error=$message", ex)
                    _analyzeState.value = AnalyzeUiState.Error(
                        message = message,
                        possibleReasons = buildReasonsList(detection.platform.displayName, message)
                    )
                }
            } catch (e: TimeoutCancellationException) {
                android.util.Log.e("MediaFlow-Audit", "[STAGE 2: Extraction Timeout] 30s timeout exceeded for ${detection.normalizedUrl}")
                _analyzeState.value = AnalyzeUiState.Error(
                    message = "Request timed out. The platform may be slow or unreachable.",
                    possibleReasons = listOf(
                        "Check your internet connection",
                        "The platform server may be temporarily down",
                        "Try again in a few seconds"
                    )
                )
            } catch (e: Exception) {
                android.util.Log.e("MediaFlow-Audit", "[STAGE 2: Extraction Error] ${e.message}", e)
                _analyzeState.value = AnalyzeUiState.Error(
                    message = e.message ?: "An unexpected error occurred.",
                    possibleReasons = listOf(
                        "Check your internet connection",
                        "The content may be private or deleted",
                        "Try again in a few seconds"
                    )
                )
            }
        }
    }

    fun downloadFormat(mediaInfo: MediaInfo, format: MediaFormat) {
        android.util.Log.i("MediaFlow-Audit", "[STAGE 3: Format Selected] title=${mediaInfo.title}, quality=${format.qualityLabel}, container=${format.container}, url=${format.downloadUrl}")
        viewModelScope.launch {
            runCatching { downloadManager.enqueueDownload(mediaInfo, format) }
        }
    }

    fun cancelDownload(downloadId: Long) {
        runCatching { downloadManager.cancelDownload(downloadId) }
    }

    fun deleteDownload(item: DownloadItem) {
        viewModelScope.launch {
            runCatching { repository.deleteDownload(item, deleteFile = true) }
        }
    }

    private fun buildReasonsList(platform: String, message: String): List<String> {
        val reasons = mutableListOf<String>()
        if (message.contains("private", ignoreCase = true) || message.contains("login", ignoreCase = true)) {
            reasons.add("This content requires login — only public content can be downloaded")
        }
        if (message.contains("deleted", ignoreCase = true) || message.contains("unavailable", ignoreCase = true)) {
            reasons.add("This content may have been deleted or removed")
        }
        if (message.contains("expired", ignoreCase = true)) {
            reasons.add("Instagram stories expire after 24 hours")
        }
        if (message.contains("rate", ignoreCase = true) || message.contains("429", ignoreCase = true)) {
            reasons.add("$platform is temporarily rate limiting — try again in a moment")
        }
        if (message.contains("network", ignoreCase = true) ||
            message.contains("timeout", ignoreCase = true) ||
            message.contains("connect", ignoreCase = true) ||
            message.contains("Unable to resolve host", ignoreCase = true)) {
            reasons.add("Check your internet connection and try again")
        }
        if (message.contains("HTTP 4", ignoreCase = true)) {
            reasons.add("The URL may be incorrect or the content is not publicly accessible")
        }
        if (reasons.isEmpty()) {
            reasons.add("The $platform API may be temporarily unavailable")
            reasons.add("Ensure the content is from a public account")
            reasons.add("Try pasting the full URL again")
        }
        return reasons
    }
}
