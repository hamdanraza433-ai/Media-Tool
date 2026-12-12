package com.mediaflow.downloader.ui.tools

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mediaflow.downloader.MediaFlowApplication
import com.mediaflow.downloader.data.model.DownloadItem
import com.mediaflow.downloader.data.model.DownloadStatus
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.MediaStoreUtils
import com.mediaflow.downloader.util.media.AudioOutputFormat
import com.mediaflow.downloader.util.media.GeneratorMode
import com.mediaflow.downloader.util.media.StickerAndGifGenerator
import com.mediaflow.downloader.util.media.VideoToAudioConverter
import com.mediaflow.downloader.util.media.VideoAudioMetadata
import com.mediaflow.downloader.util.media.VideoFrameMetadata
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ConversionState {
    data object Idle : ConversionState
    data class Processing(val percent: Int, val status: String) : ConversionState
    data class Success(val outputUri: Uri, val fileName: String, val message: String) : ConversionState
    data class Error(val error: String) : ConversionState
}

class MediaToolsViewModel(application: Application) : AndroidViewModel(application) {

    private val context get() = getApplication<Application>().applicationContext
    private val repository get() = MediaFlowApplication.instance.downloadRepository

    // ==================== RECENT DOWNLOADED VIDEOS ====================
    val recentDownloadedVideos: StateFlow<List<DownloadItem>> = repository.downloadsFlow
        .map { list ->
            list.filter {
                it.fileType == MediaType.VIDEO &&
                it.status == DownloadStatus.COMPLETED &&
                !it.localUri.isNullOrBlank()
            }.take(6)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ==================== VIDEO TO AUDIO STATE ====================
    private val _audioVideoUri = MutableStateFlow<Uri?>(null)
    val audioVideoUri: StateFlow<Uri?> = _audioVideoUri.asStateFlow()

    private val _audioVideoMeta = MutableStateFlow<VideoAudioMetadata?>(null)
    val audioVideoMeta: StateFlow<VideoAudioMetadata?> = _audioVideoMeta.asStateFlow()

    private val _selectedAudioFormat = MutableStateFlow(AudioOutputFormat.M4A)
    val selectedAudioFormat: StateFlow<AudioOutputFormat> = _selectedAudioFormat.asStateFlow()

    private val _selectedBitrate = MutableStateFlow(192)
    val selectedBitrate: StateFlow<Int> = _selectedBitrate.asStateFlow()

    private val _audioTrimEnabled = MutableStateFlow(false)
    val audioTrimEnabled: StateFlow<Boolean> = _audioTrimEnabled.asStateFlow()

    private val _audioStartMs = MutableStateFlow(0L)
    val audioStartMs: StateFlow<Long> = _audioStartMs.asStateFlow()

    private val _audioEndMs = MutableStateFlow(0L)
    val audioEndMs: StateFlow<Long> = _audioEndMs.asStateFlow()

    private val _audioConversionState = MutableStateFlow<ConversionState>(ConversionState.Idle)
    val audioConversionState: StateFlow<ConversionState> = _audioConversionState.asStateFlow()

    // ==================== VIDEO TO GIF & STICKER STATE ====================
    private val _animVideoUri = MutableStateFlow<Uri?>(null)
    val animVideoUri: StateFlow<Uri?> = _animVideoUri.asStateFlow()

    private val _animVideoMeta = MutableStateFlow<VideoFrameMetadata?>(null)
    val animVideoMeta: StateFlow<VideoFrameMetadata?> = _animVideoMeta.asStateFlow()

    private val _selectedAnimMode = MutableStateFlow(GeneratorMode.WHATSAPP_STICKER)
    val selectedAnimMode: StateFlow<GeneratorMode> = _selectedAnimMode.asStateFlow()

    private val _selectedFps = MutableStateFlow(15)
    val selectedFps: StateFlow<Int> = _selectedFps.asStateFlow()

    private val _selectedTargetWidth = MutableStateFlow(360)
    val selectedTargetWidth: StateFlow<Int> = _selectedTargetWidth.asStateFlow()

    private val _selectedSpeed = MutableStateFlow(1.0f)
    val selectedSpeed: StateFlow<Float> = _selectedSpeed.asStateFlow()

    private val _cropToSquare = MutableStateFlow(false)
    val cropToSquare: StateFlow<Boolean> = _cropToSquare.asStateFlow()

    private val _animStartMs = MutableStateFlow(0L)
    val animStartMs: StateFlow<Long> = _animStartMs.asStateFlow()

    private val _animEndMs = MutableStateFlow(3000L)
    val animEndMs: StateFlow<Long> = _animEndMs.asStateFlow()

    private val _animConversionState = MutableStateFlow<ConversionState>(ConversionState.Idle)
    val animConversionState: StateFlow<ConversionState> = _animConversionState.asStateFlow()

    // ==================== VIDEO TO AUDIO ACTIONS ====================
    fun onAudioVideoSelected(uri: Uri) {
        _audioVideoUri.value = uri
        _audioConversionState.value = ConversionState.Idle
        viewModelScope.launch {
            val meta = VideoToAudioConverter.extractMetadata(context, uri)
            _audioVideoMeta.value = meta
            _audioStartMs.value = 0L
            _audioEndMs.value = meta.durationMs
        }
    }

    fun onAudioFormatChanged(format: AudioOutputFormat) {
        _selectedAudioFormat.value = format
    }

    fun onAudioBitrateChanged(bitrateKbps: Int) {
        _selectedBitrate.value = bitrateKbps
    }

    fun onAudioTrimToggled(enabled: Boolean) {
        _audioTrimEnabled.value = enabled
    }

    fun onAudioTrimRangeChanged(startMs: Long, endMs: Long) {
        _audioStartMs.value = startMs
        _audioEndMs.value = endMs
    }

    fun convertVideoToAudio() {
        val uri = _audioVideoUri.value ?: return
        if (_audioConversionState.value is ConversionState.Processing) return

        viewModelScope.launch {
            _audioConversionState.value = ConversionState.Processing(0, "Starting audio conversion...")
            val result = VideoToAudioConverter.convertVideoToAudio(
                context = context,
                videoUri = uri,
                outputFormat = _selectedAudioFormat.value,
                bitrateKbps = _selectedBitrate.value,
                startMs = if (_audioTrimEnabled.value) _audioStartMs.value else 0L,
                endMs = if (_audioTrimEnabled.value) _audioEndMs.value else 0L,
                onProgress = { pct: Int, status: String ->
                    _audioConversionState.value = ConversionState.Processing(pct, status)
                }
            )

            if (result.isSuccess) {
                val outUri = result.getOrThrow()
                val fileName = MediaStoreUtils.getFileNameFromUri(context, outUri)
                _audioConversionState.value = ConversionState.Success(
                    outputUri = outUri,
                    fileName = fileName,
                    message = "Audio converted successfully to ${_selectedAudioFormat.value.displayName}!"
                )
            } else {
                _audioConversionState.value = ConversionState.Error(
                    result.exceptionOrNull()?.localizedMessage ?: "Failed to convert video to audio."
                )
            }
        }
    }

    // ==================== VIDEO TO GIF & STICKER ACTIONS ====================
    fun onAnimVideoSelected(uri: Uri) {
        _animVideoUri.value = uri
        _animConversionState.value = ConversionState.Idle
        viewModelScope.launch {
            val meta = StickerAndGifGenerator.extractVideoMetadata(context, uri)
            _animVideoMeta.value = meta
            _animStartMs.value = 0L
            val maxDur = when (_selectedAnimMode.value) {
                GeneratorMode.WHATSAPP_STICKER, GeneratorMode.TELEGRAM_STICKER -> 6000L
                else -> 15000L
            }
            _animEndMs.value = minOf(3000L, maxDur).coerceAtMost(meta.durationMs.coerceAtLeast(1000L))
        }
    }

    fun onAnimModeChanged(mode: GeneratorMode) {
        _selectedAnimMode.value = mode
        val meta = _animVideoMeta.value
        if (meta != null) {
            val maxDur = when (mode) {
                GeneratorMode.WHATSAPP_STICKER, GeneratorMode.TELEGRAM_STICKER -> 6000L
                else -> 15000L
            }
            if (_animEndMs.value - _animStartMs.value > maxDur) {
                _animEndMs.value = (_animStartMs.value + maxDur).coerceAtMost(meta.durationMs)
            }
        }
    }

    fun onAnimFpsChanged(fps: Int) {
        _selectedFps.value = fps
    }

    fun onAnimTargetWidthChanged(width: Int) {
        _selectedTargetWidth.value = width
    }

    fun onAnimSpeedChanged(speed: Float) {
        _selectedSpeed.value = speed
    }

    fun onCropToSquareToggled(crop: Boolean) {
        _cropToSquare.value = crop
    }

    fun onAnimTrimRangeChanged(startMs: Long, endMs: Long) {
        _animStartMs.value = startMs
        _animEndMs.value = endMs
    }

    fun generateGifOrSticker() {
        val uri = _animVideoUri.value ?: return
        if (_animConversionState.value is ConversionState.Processing) return

        viewModelScope.launch {
            _animConversionState.value = ConversionState.Processing(0, "Preparing video animation...")
            val result = StickerAndGifGenerator.generateGifOrSticker(
                context = context,
                videoUri = uri,
                mode = _selectedAnimMode.value,
                fps = _selectedFps.value,
                startMs = _animStartMs.value,
                endMs = _animEndMs.value,
                targetWidth = _selectedTargetWidth.value,
                speedMultiplier = _selectedSpeed.value,
                cropToSquare = _cropToSquare.value,
                onProgress = { pct: Int, status: String ->
                    _animConversionState.value = ConversionState.Processing(pct, status)
                }
            )

            if (result.isSuccess) {
                val outUri = result.getOrThrow()
                val fileName = MediaStoreUtils.getFileNameFromUri(context, outUri)
                _animConversionState.value = ConversionState.Success(
                    outputUri = outUri,
                    fileName = fileName,
                    message = "${_selectedAnimMode.value.displayName} created successfully!"
                )
            } else {
                _animConversionState.value = ConversionState.Error(
                    result.exceptionOrNull()?.localizedMessage ?: "Failed to generate GIF / Sticker."
                )
            }
        }
    }
}
