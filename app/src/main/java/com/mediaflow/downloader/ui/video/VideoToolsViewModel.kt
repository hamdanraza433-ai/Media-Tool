package com.mediaflow.downloader.ui.video

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.FormatUtils
import com.mediaflow.downloader.util.video.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class VideoToolCategory(val title: String) {
    ALL("All"),
    CONVERT_COMPRESS("Convert & Compress"),
    EDITING("Editing & Cut"),
    AUDIO("Audio Extract"),
    GIF_IMAGES("GIF & Frames"),
    SUBTITLES("Subtitles"),
    INSPECTOR("Info & Metadata"),
    BATCH("Batch Studio")
}

enum class VideoToolType(
    val title: String,
    val description: String,
    val category: VideoToolCategory,
    val iconName: String,
    val badge: String? = null
) {
    CONVERT(
        title = "Video Converter",
        description = "Convert between MP4, MKV, MOV, AVI, WEBM, FLV & 3GP with custom codecs",
        category = VideoToolCategory.CONVERT_COMPRESS,
        iconName = "Transform"
    ),
    COMPRESS(
        title = "Video Compressor",
        description = "Reduce video size with smart quality presets, custom bitrate & resolution",
        category = VideoToolCategory.CONVERT_COMPRESS,
        iconName = "Compress"
    ),
    TRIM_CUT(
        title = "Video Trimmer & Cutter",
        description = "Trim exact start and end timestamps or clip highlight segments",
        category = VideoToolCategory.EDITING,
        iconName = "ContentCut"
    ),
    MERGE(
        title = "Video Merger",
        description = "Combine multiple video clips into a single continuous video",
        category = VideoToolCategory.EDITING,
        iconName = "CallMerge"
    ),
    SPLIT(
        title = "Video Splitter",
        description = "Split long videos into 30s clips for WhatsApp status, stories & reels",
        category = VideoToolCategory.EDITING,
        iconName = "CallSplit"
    ),
    CROP(
        title = "Video Cropper",
        description = "Crop video frame to 1:1 square, 9:16 portrait, 16:9 or custom bounds",
        category = VideoToolCategory.EDITING,
        iconName = "Crop"
    ),
    ROTATE_FLIP(
        title = "Rotator & Flipper",
        description = "Rotate 90°, 180°, 270° or flip video horizontally and vertically",
        category = VideoToolCategory.EDITING,
        iconName = "RotateRight"
    ),
    REVERSE(
        title = "Video Reverser",
        description = "Play entire video and audio backwards with synced reverse audio",
        category = VideoToolCategory.EDITING,
        iconName = "FastRewind"
    ),
    SPEED_CONTROL(
        title = "Speed Controller",
        description = "Adjust speed from 0.25x slow motion to 4.0x timelapse with pitch sync",
        category = VideoToolCategory.EDITING,
        iconName = "Speed"
    ),
    FPS_ASPECT(
        title = "FPS & Aspect Ratio",
        description = "Change frame rate (24/30/60fps) or pad/fit to 16:9, 9:16, 1:1, 4:3",
        category = VideoToolCategory.EDITING,
        iconName = "AspectRatio"
    ),
    STABILIZE(
        title = "Video Stabilizer",
        description = "Smooth out shaky camera motion using motion deshake filtering",
        category = VideoToolCategory.EDITING,
        iconName = "AutoFixHigh"
    ),
    EXTRACT_AUDIO(
        title = "Extract Audio Track",
        description = "Export audio to MP3, WAV, AAC/M4A, FLAC or lossless copy",
        category = VideoToolCategory.AUDIO,
        iconName = "Audiotrack"
    ),
    MUTE_VIDEO(
        title = "Mute / Remove Audio",
        description = "Remove audio stream completely with instant lossless copy",
        category = VideoToolCategory.AUDIO,
        iconName = "VolumeOff"
    ),
    VIDEO_TO_GIF(
        title = "Video to GIF",
        description = "Create animated GIFs with 2-pass palette optimization",
        category = VideoToolCategory.GIF_IMAGES,
        iconName = "Gif"
    ),
    VIDEO_TO_WEBP(
        title = "Animated WEBP",
        description = "Create high-efficiency animated WEBP stickers from video",
        category = VideoToolCategory.GIF_IMAGES,
        iconName = "Animation"
    ),
    FRAME_EXTRACTOR(
        title = "Frame Extractor",
        description = "Capture high-res still frames at exact timestamp or regular intervals",
        category = VideoToolCategory.GIF_IMAGES,
        iconName = "PhotoCamera"
    ),
    CONTACT_SHEET(
        title = "Contact Sheet Storyboard",
        description = "Generate a grid collage preview sheet with burnt-in timestamps",
        category = VideoToolCategory.GIF_IMAGES,
        iconName = "GridOn"
    ),
    SUBTITLE_EXTRACT(
        title = "Extract Subtitles",
        description = "Extract embedded subtitles to .srt or .vtt file",
        category = VideoToolCategory.SUBTITLES,
        iconName = "Subtitles"
    ),
    SUBTITLE_EMBED(
        title = "Add / Burn Subtitles",
        description = "Hardcode burn subtitles into video pixels or mux soft subtitle track",
        category = VideoToolCategory.SUBTITLES,
        iconName = "ClosedCaption"
    ),
    SUBTITLE_CONVERT_SYNC(
        title = "Subtitles Converter & Sync",
        description = "Convert SRT <-> VTT and shift subtitle timing offset (+/- ms)",
        category = VideoToolCategory.SUBTITLES,
        iconName = "Sync"
    ),
    METADATA_INSPECTOR(
        title = "Video Metadata & Tracks",
        description = "Inspect resolution, bitrate, fps, codecs, audio & subtitle tracks",
        category = VideoToolCategory.INSPECTOR,
        iconName = "Info"
    ),
    BATCH_STUDIO(
        title = "Batch Video Studio",
        description = "Batch convert, compress, extract audio, or extract thumbnails",
        category = VideoToolCategory.BATCH,
        iconName = "DynamicFeed",
        badge = "BULK"
    )
}

sealed class VideoExecutionState {
    object Idle : VideoExecutionState()
    data class Processing(val stage: String, val progress: VideoProgressUpdate? = null) : VideoExecutionState()
    data class Success(
        val outputUri: Uri? = null,
        val multiOutputUris: List<Uri> = emptyList(),
        val previewBitmap: Bitmap? = null,
        val details: String = ""
    ) : VideoExecutionState()
    data class Error(val message: String) : VideoExecutionState()
}

class VideoToolsViewModel(application: Application) : AndroidViewModel(application) {

    private val context get() = getApplication<Application>()

    private val _selectedCategory = MutableStateFlow(VideoToolCategory.ALL)
    val selectedCategory: StateFlow<VideoToolCategory> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeTool = MutableStateFlow(VideoToolType.CONVERT)
    val activeTool: StateFlow<VideoToolType> = _activeTool.asStateFlow()

    private val _selectedVideoUri = MutableStateFlow<Uri?>(null)
    val selectedVideoUri: StateFlow<Uri?> = _selectedVideoUri.asStateFlow()

    private val _multiVideoUris = MutableStateFlow<List<Uri>>(emptyList())
    val multiVideoUris: StateFlow<List<Uri>> = _multiVideoUris.asStateFlow()

    private val _subtitleUri = MutableStateFlow<Uri?>(null)
    val subtitleUri: StateFlow<Uri?> = _subtitleUri.asStateFlow()

    private val _videoMetadata = MutableStateFlow<VideoMetadataDetails?>(null)
    val videoMetadata: StateFlow<VideoMetadataDetails?> = _videoMetadata.asStateFlow()

    private val _executionState = MutableStateFlow<VideoExecutionState>(VideoExecutionState.Idle)
    val executionState: StateFlow<VideoExecutionState> = _executionState.asStateFlow()

    private val _batchState = MutableStateFlow(BatchVideoState())
    val batchState: StateFlow<BatchVideoState> = _batchState.asStateFlow()

    // Configuration parameters
    val targetFormat = MutableStateFlow(SupportedVideoFormat.MP4)
    val videoCodec = MutableStateFlow(VideoCodec.H264)
    val compressionPreset = MutableStateFlow(CompressionPreset.BALANCED)
    val customBitrateKbps = MutableStateFlow<Int?>(null)
    val customResHeight = MutableStateFlow<Int?>(null)
    val trimStartMs = MutableStateFlow(0L)
    val trimEndMs = MutableStateFlow(10000L)
    val splitSegmentSeconds = MutableStateFlow(30)
    val cropPreset = MutableStateFlow(VideoCropPreset.SQUARE_1_1)
    val rotateDegrees = MutableStateFlow(90)
    val flipHorizontal = MutableStateFlow(false)
    val flipVertical = MutableStateFlow(false)
    val speedPreset = MutableStateFlow(VideoSpeedPreset.FAST)
    val selectedFps = MutableStateFlow<Int?>(null)
    val aspectPreset = MutableStateFlow(VideoAspectPreset.LANDSCAPE_16_9)
    val audioFormat = MutableStateFlow(AudioExtractionFormat.MP3)
    val gifStartMs = MutableStateFlow(0L)
    val gifFps = MutableStateFlow(15)
    val gifScaleWidth = MutableStateFlow(480)
    val gifDurationMs = MutableStateFlow(5000L)
    val frameTimestampMs = MutableStateFlow(0L)
    val frameIntervalMode = MutableStateFlow(false)
    val frameIntervalSeconds = MutableStateFlow(5)
    val contactSheetCols = MutableStateFlow(3)
    val contactSheetRows = MutableStateFlow(3)
    val extractSubAsVtt = MutableStateFlow(false)
    val hardcodeSubtitles = MutableStateFlow(false)
    val subtitleOffsetMs = MutableStateFlow(0L)
    val subtitleText = MutableStateFlow("")
    val batchOperation = MutableStateFlow(BatchVideoOperation.CONVERT)

    private var activeJob: Job? = null

    val filteredTools: StateFlow<List<VideoToolType>> = combine(
        _selectedCategory,
        _searchQuery
    ) { category, query ->
        VideoToolType.values().filter { tool ->
            val matchesCategory = (category == VideoToolCategory.ALL) || (tool.category == category)
            val matchesQuery = query.isBlank() ||
                    tool.title.contains(query, ignoreCase = true) ||
                    tool.description.contains(query, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, VideoToolType.values().toList())

    fun selectCategory(category: VideoToolCategory) {
        _selectedCategory.value = category
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectTool(tool: VideoToolType) {
        _activeTool.value = tool
        _executionState.value = VideoExecutionState.Idle
    }

    fun setVideoUri(uri: Uri?) {
        _selectedVideoUri.value = uri
        _executionState.value = VideoExecutionState.Idle
        if (uri != null) {
            viewModelScope.launch {
                try {
                    val meta = VideoInfoInspector.inspectVideo(context, uri)
                    _videoMetadata.value = meta
                    trimStartMs.value = 0L
                    trimEndMs.value = if (meta.durationMs > 0L) minOf(meta.durationMs, 15000L) else 10000L
                    gifStartMs.value = 0L
                    gifDurationMs.value = if (meta.durationMs > 500L) minOf(meta.durationMs, 5000L) else 5000L
                    frameTimestampMs.value = (meta.durationMs / 4L).coerceAtLeast(0L)
                } catch (e: Exception) {
                    _videoMetadata.value = null
                }
            }
        } else {
            _videoMetadata.value = null
        }
    }

    fun setMultiVideoUris(uris: List<Uri>) {
        _multiVideoUris.value = uris
        if (uris.isNotEmpty() && _selectedVideoUri.value == null) {
            setVideoUri(uris.first())
        }
    }

    fun setSubtitleUri(uri: Uri?) {
        _subtitleUri.value = uri
    }

    fun loadSubtitleTextFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!text.isNullOrBlank()) {
                    subtitleText.value = text
                } else {
                    _executionState.value = VideoExecutionState.Error("Selected subtitle file is empty")
                }
            } catch (e: Exception) {
                _executionState.value = VideoExecutionState.Error("Could not read subtitle file: ${e.message}")
            }
        }
    }

    fun cancelExecution() {
        activeJob?.cancel()
        FFmpegRunner.cancel(context)
        _executionState.value = VideoExecutionState.Idle
    }

    fun runActiveTool() {
        val uri = _selectedVideoUri.value
        val tool = _activeTool.value

        if (uri == null && tool != VideoToolType.MERGE && tool != VideoToolType.BATCH_STUDIO && tool != VideoToolType.SUBTITLE_CONVERT_SYNC) {
            _executionState.value = VideoExecutionState.Error("Please select a video first")
            return
        }

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _executionState.value = VideoExecutionState.Processing("Initializing ${tool.title}...")

            try {
                when (tool) {
                    VideoToolType.CONVERT -> {
                        if (uri == null) return@launch
                        val safeFormat = if (targetFormat.value.isSupported) targetFormat.value else SupportedVideoFormat.MP4
                        val safeCodec = if (videoCodec.value.isSupported) videoCodec.value else VideoCodec.H264
                        val res = VideoConverter.convertVideo(
                            context = context,
                            sourceUri = uri,
                            targetFormat = safeFormat,
                            codec = safeCodec,
                            onProgress = { p ->
                                _executionState.value = VideoExecutionState.Processing("Converting (${p.percentage}%)", p)
                            }
                        )
                        handleResult(res, "Converted to ${safeFormat.displayName}")
                    }

                    VideoToolType.COMPRESS -> {
                        if (uri == null) return@launch
                        val res = VideoCompressor.compressVideo(
                            context = context,
                            sourceUri = uri,
                            preset = compressionPreset.value,
                            customResolutionHeight = customResHeight.value,
                            customBitrateKbps = customBitrateKbps.value,
                            codec = VideoCodec.H264,
                            onProgress = { p ->
                                _executionState.value = VideoExecutionState.Processing("Compressing (${p.percentage}%)", p)
                            }
                        )
                        if (res.isSuccess) {
                            val comp = res.getOrThrow()
                            val details = "Reduced by ${comp.reductionPercentage}% (${FormatUtils.formatFileSize(comp.originalSizeBytes)} -> ${FormatUtils.formatFileSize(comp.compressedSizeBytes)})"
                            _executionState.value = VideoExecutionState.Success(
                                outputUri = comp.outputUri,
                                details = details
                            )
                        } else {
                            _executionState.value = VideoExecutionState.Error(res.exceptionOrNull()?.message ?: "Compression failed")
                        }
                    }

                    VideoToolType.TRIM_CUT -> {
                        if (uri == null) return@launch
                        val res = VideoEditorOps.trimVideo(
                            context = context,
                            sourceUri = uri,
                            startMs = trimStartMs.value,
                            endMs = trimEndMs.value,
                            onProgress = { p ->
                                _executionState.value = VideoExecutionState.Processing("Trimming (${p.percentage}%)", p)
                            }
                        )
                        handleResult(res, "Trimmed segment (${FormatUtils.formatDurationMs(trimStartMs.value)} - ${FormatUtils.formatDurationMs(trimEndMs.value)})")
                    }

                    VideoToolType.MERGE -> {
                        val uris = _multiVideoUris.value
                        if (uris.size < 2) {
                            _executionState.value = VideoExecutionState.Error("Please select at least 2 videos to merge")
                            return@launch
                        }
                        val res = VideoEditorOps.mergeVideos(
                            context = context,
                            uris = uris,
                            onProgress = { p ->
                                _executionState.value = VideoExecutionState.Processing("Merging ${uris.size} videos (${p.percentage}%)", p)
                            }
                        )
                        handleResult(res, "Merged ${uris.size} videos together")
                    }

                    VideoToolType.SPLIT -> {
                        if (uri == null) return@launch
                        val res = VideoEditorOps.splitVideo(
                            context = context,
                            sourceUri = uri,
                            segmentDurationSeconds = splitSegmentSeconds.value,
                            onProgress = { p ->
                                _executionState.value = VideoExecutionState.Processing("Splitting (${p.percentage}%)", p)
                            }
                        )
                        if (res.isSuccess) {
                            val list = res.getOrThrow()
                            _executionState.value = VideoExecutionState.Success(
                                outputUri = list.firstOrNull(),
                                multiOutputUris = list,
                                details = "Split into ${list.size} parts (${splitSegmentSeconds.value}s each)"
                            )
                        } else {
                            _executionState.value = VideoExecutionState.Error(res.exceptionOrNull()?.message ?: "Split failed")
                        }
                    }

                    VideoToolType.CROP -> {
                        if (uri == null) return@launch
                        val meta = _videoMetadata.value ?: VideoInfoInspector.inspectVideo(context, uri).also {
                            _videoMetadata.value = it
                        }
                        val dispW = meta.displayWidth
                        val dispH = meta.displayHeight
                        if (dispW <= 0 || dispH <= 0) {
                            _executionState.value = VideoExecutionState.Error("Could not detect video dimensions for cropping")
                            return@launch
                        }
                        val preset = cropPreset.value
                        val targetRatio = preset.aspectX.toFloat() / preset.aspectY.toFloat()
                        val srcRatio = dispW.toFloat() / dispH.toFloat()
                        val cropW: Int
                        val cropH: Int
                        if (srcRatio > targetRatio) {
                            cropH = dispH
                            cropW = (dispH * targetRatio).toInt().coerceAtMost(dispW)
                        } else {
                            cropW = dispW
                            cropH = (dispW / targetRatio).toInt().coerceAtMost(dispH)
                        }
                        val cropX = ((dispW - cropW) / 2).coerceAtLeast(0)
                        val cropY = ((dispH - cropH) / 2).coerceAtLeast(0)

                        val res = VideoEditorOps.cropVideo(
                            context = context,
                            sourceUri = uri,
                            cropW = cropW,
                            cropH = cropH,
                            cropX = cropX,
                            cropY = cropY,
                            onProgress = { p ->
                                _executionState.value = VideoExecutionState.Processing("Cropping (${p.percentage}%)", p)
                            }
                        )
                        handleResult(res, "Cropped to ${preset.label} (${cropW}x${cropH})")
                    }

                    VideoToolType.ROTATE_FLIP -> {
                        if (uri == null) return@launch
                        val res = VideoEditorOps.transformVideo(
                            context = context,
                            sourceUri = uri,
                            rotateDegrees = rotateDegrees.value,
                            flipHorizontal = flipHorizontal.value,
                            flipVertical = flipVertical.value,
                            onProgress = { p ->
                                _executionState.value = VideoExecutionState.Processing("Transforming (${p.percentage}%)", p)
                            }
                        )
                        handleResult(res, "Transformed video (rotate ${rotateDegrees.value}°, flipH=${flipHorizontal.value}, flipV=${flipVertical.value})")
                    }

                    VideoToolType.REVERSE -> {
                        if (uri == null) return@launch
                        val res = VideoEditorOps.reverseVideo(
                            context = context,
                            sourceUri = uri,
                            onProgress = { p ->
                                _executionState.value = VideoExecutionState.Processing("Reversing video (${p.percentage}%)", p)
                            }
                        )
                        handleResult(res, "Video reversed backwards")
                    }

                    VideoToolType.SPEED_CONTROL -> {
                        if (uri == null) return@launch
                        val res = VideoEditorOps.changeSpeed(
                            context = context,
                            sourceUri = uri,
                            speedMultiplier = speedPreset.value.multiplier,
                            onProgress = { p ->
                                _executionState.value = VideoExecutionState.Processing("Changing speed (${p.percentage}%)", p)
                            }
                        )
                        handleResult(res, "Speed adjusted to ${speedPreset.value.label}")
                    }

                    VideoToolType.FPS_ASPECT -> {
                        if (uri == null) return@launch
                        val res = VideoEditorOps.adjustFpsAndAspect(
                            context = context,
                            sourceUri = uri,
                            targetFps = selectedFps.value,
                            aspectPreset = aspectPreset.value,
                            onProgress = { p ->
                                _executionState.value = VideoExecutionState.Processing("Adjusting FPS & aspect (${p.percentage}%)", p)
                            }
                        )
                        val fpsLabel = selectedFps.value?.let { "${it}fps" } ?: "Original FPS"
                        handleResult(res, "Updated to $fpsLabel • ${aspectPreset.value.label}")
                    }

                    VideoToolType.STABILIZE -> {
                        if (uri == null) return@launch
                        val res = VideoEditorOps.stabilizeVideo(
                            context = context,
                            sourceUri = uri,
                            onProgress = { p ->
                                _executionState.value = VideoExecutionState.Processing("Stabilizing motion (${p.percentage}%)", p)
                            }
                        )
                        handleResult(res, "Motion stabilized with deshake filter")
                    }

                    VideoToolType.EXTRACT_AUDIO -> {
                        if (uri == null) return@launch
                        val res = VideoAudioOps.extractAudio(
                            context = context,
                            sourceUri = uri,
                            format = audioFormat.value,
                            startMs = null,
                            endMs = null,
                            onProgress = { p ->
                                _executionState.value = VideoExecutionState.Processing("Extracting audio (${p.percentage}%)", p)
                            }
                        )
                        handleResult(res, "Extracted ${audioFormat.value.displayName}")
                    }

                    VideoToolType.MUTE_VIDEO -> {
                        if (uri == null) return@launch
                        val res = VideoAudioOps.removeAudio(
                            context = context,
                            sourceUri = uri,
                            onProgress = { p ->
                                _executionState.value = VideoExecutionState.Processing("Muting video (${p.percentage}%)", p)
                            }
                        )
                        handleResult(res, "Audio track removed (muted)")
                    }

                    VideoToolType.VIDEO_TO_GIF -> {
                        if (uri == null) return@launch
                        val res = VideoToImageOps.videoToGif(
                            context = context,
                            sourceUri = uri,
                            startMs = gifStartMs.value,
                            durationMs = gifDurationMs.value,
                            fps = gifFps.value,
                            scaleWidth = gifScaleWidth.value,
                            onProgress = { p ->
                                _executionState.value = VideoExecutionState.Processing("Generating GIF (${p.percentage}%)", p)
                            }
                        )
                        handleResult(res, "Animated GIF created (${gifFps.value} fps, ${gifScaleWidth.value}px)")
                    }

                    VideoToolType.VIDEO_TO_WEBP -> {
                        if (uri == null) return@launch
                        val res = VideoToImageOps.videoToAnimatedWebp(
                            context = context,
                            sourceUri = uri,
                            startMs = gifStartMs.value,
                            durationMs = gifDurationMs.value,
                            fps = gifFps.value,
                            scaleWidth = gifScaleWidth.value,
                            onProgress = { p ->
                                _executionState.value = VideoExecutionState.Processing("Generating Animated WEBP (${p.percentage}%)", p)
                            }
                        )
                        handleResult(res, "Animated WEBP created (${gifFps.value} fps, ${gifScaleWidth.value}px)")
                    }

                    VideoToolType.FRAME_EXTRACTOR -> {
                        if (uri == null) return@launch
                        if (frameIntervalMode.value) {
                            val res = VideoToImageOps.extractIntervalFramesToGallery(
                                context = context,
                                sourceUri = uri,
                                intervalSeconds = frameIntervalSeconds.value
                            )
                            if (res.isSuccess) {
                                val list = res.getOrThrow()
                                _executionState.value = VideoExecutionState.Success(
                                    outputUri = list.firstOrNull(),
                                    multiOutputUris = list,
                                    details = "Extracted ${list.size} frames (every ${frameIntervalSeconds.value}s)"
                                )
                            } else {
                                _executionState.value = VideoExecutionState.Error(res.exceptionOrNull()?.message ?: "Frame extraction failed")
                            }
                        } else {
                            val res = VideoToImageOps.extractFrameToGallery(
                                context = context,
                                sourceUri = uri,
                                timestampMs = frameTimestampMs.value
                            )
                            handleResult(res, "High-resolution frame saved at ${FormatUtils.formatDurationMs(frameTimestampMs.value)}")
                        }
                    }

                    VideoToolType.CONTACT_SHEET -> {
                        if (uri == null) return@launch
                        val res = VideoToImageOps.generateContactSheetToGallery(
                            context = context,
                            sourceUri = uri,
                            columns = contactSheetCols.value,
                            rows = contactSheetRows.value
                        )
                        handleResult(res, "Contact sheet collage generated (${contactSheetCols.value}x${contactSheetRows.value})")
                    }

                    VideoToolType.SUBTITLE_EXTRACT -> {
                        if (uri == null) return@launch
                        val asVtt = extractSubAsVtt.value
                        val res = SubtitleTools.extractSubtitles(context, uri, trackIndex = 0, asVtt = asVtt)
                        handleResult(res, "Subtitles extracted to .${if (asVtt) "vtt" else "srt"} file in Downloads")
                    }

                    VideoToolType.SUBTITLE_EMBED -> {
                        if (uri == null) return@launch
                        val subUri = _subtitleUri.value
                        if (subUri == null) {
                            _executionState.value = VideoExecutionState.Error("Please select a .srt or .vtt subtitle file first")
                            return@launch
                        }
                        val res = SubtitleTools.addSubtitles(
                            context = context,
                            videoUri = uri,
                            subtitleUri = subUri,
                            hardcodeBurn = hardcodeSubtitles.value,
                            onProgress = { p ->
                                _executionState.value = VideoExecutionState.Processing("Embedding subtitles (${p.percentage}%)", p)
                            }
                        )
                        handleResult(res, if (hardcodeSubtitles.value) "Burned subtitles into video" else "Embedded soft subtitle track")
                    }

                    VideoToolType.SUBTITLE_CONVERT_SYNC -> {
                        if (subtitleText.value.isNotBlank()) {
                            val isVtt = subtitleText.value.trimStart().startsWith("WEBVTT")
                            val converted = if (isVtt) {
                                SubtitleTools.convertVttToSrt(subtitleText.value)
                            } else {
                                SubtitleTools.convertSrtToVtt(subtitleText.value)
                            }
                            val synced = if (subtitleOffsetMs.value != 0L) {
                                SubtitleTools.synchronizeSubtitles(converted, subtitleOffsetMs.value)
                            } else converted

                            val saveRes = SubtitleTools.saveSubtitleText(
                                context = context,
                                fileName = "processed_subtitles_${System.currentTimeMillis()}",
                                content = synced,
                                asVtt = !isVtt
                            )
                            handleResult(saveRes, "Saved .${if (!isVtt) "vtt" else "srt"} subtitle file to Downloads")
                        } else {
                            _executionState.value = VideoExecutionState.Error("Paste subtitle content or pick an .srt/.vtt file first")
                        }
                    }

                    VideoToolType.METADATA_INSPECTOR -> {
                        if (uri == null) return@launch
                        val meta = VideoInfoInspector.inspectVideo(context, uri)
                        _videoMetadata.value = meta
                        _executionState.value = VideoExecutionState.Success(
                            details = "Video inspected: ${meta.resolutionLabel}, ${meta.durationFormatted}, ${meta.videoCodec}"
                        )
                    }

                    VideoToolType.BATCH_STUDIO -> {
                        startBatchProcessing()
                    }
                }
            } catch (c: kotlinx.coroutines.CancellationException) {
                throw c
            } catch (e: Exception) {
                _executionState.value = VideoExecutionState.Error(e.message ?: "Operation failed unexpectedly")
            }
        }
    }

    fun startBatchProcessing() {
        val uris = _multiVideoUris.value
        if (uris.isEmpty()) {
            _executionState.value = VideoExecutionState.Error("Please select multiple videos for batch processing")
            return
        }

        _executionState.value = VideoExecutionState.Idle
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            BatchVideoProcessor.processBatch(
                context = context,
                uris = uris,
                operation = batchOperation.value,
                targetFormat = if (targetFormat.value.isSupported) targetFormat.value else SupportedVideoFormat.MP4,
                videoCodec = if (videoCodec.value.isSupported) videoCodec.value else VideoCodec.H264,
                compressionPreset = compressionPreset.value,
                audioFormat = audioFormat.value,
                onProgress = { state ->
                    _batchState.value = state
                }
            )
        }
    }

    fun cancelBatch() {
        activeJob?.cancel()
        FFmpegRunner.cancel(context)
        _batchState.value = _batchState.value.copy(
            isRunning = false,
            currentTaskName = "Batch processing cancelled"
        )
    }

    private fun handleResult(res: Result<Uri>, message: String, preview: Bitmap? = null) {
        if (res.isSuccess) {
            _executionState.value = VideoExecutionState.Success(
                outputUri = res.getOrThrow(),
                previewBitmap = preview,
                details = message
            )
        } else {
            _executionState.value = VideoExecutionState.Error(
                res.exceptionOrNull()?.message ?: "Operation failed"
            )
        }
    }
}

