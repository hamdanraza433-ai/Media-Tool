package com.mediaflow.downloader.ui.audio

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mediaflow.downloader.util.FormatUtils
import com.mediaflow.downloader.util.audio.*
import com.mediaflow.downloader.util.video.FFmpegRunner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AudioToolCategory(val title: String) {
    ALL("All"),
    CONVERT_COMPRESS("Convert & Compress"),
    EDITING("Editing & Cut"),
    ENHANCEMENT("Enhance & EQ"),
    RECORD_SPEECH("Record & Speech"),
    TAGS_METADATA("Tags & Art"),
    ADVANCED("Advanced"),
    BATCH("Batch Studio")
}

enum class AudioToolType(
    val title: String,
    val description: String,
    val category: AudioToolCategory,
    val iconName: String,
    val badge: String? = null
) {
    CONVERT(
        title = "Audio Converter",
        description = "Convert between MP3, WAV, AAC, FLAC, OGG, OPUS, M4A, WMA, AIFF & AMR",
        category = AudioToolCategory.CONVERT_COMPRESS,
        iconName = "Transform"
    ),
    COMPRESS(
        title = "Audio Compressor",
        description = "Reduce audio size with custom bitrates and quality presets",
        category = AudioToolCategory.CONVERT_COMPRESS,
        iconName = "Compress"
    ),
    TRIM_CUT(
        title = "Audio Trimmer & Cutter",
        description = "Cut exact millisecond portions or trim audio clips",
        category = AudioToolCategory.EDITING,
        iconName = "ContentCut"
    ),
    MERGE(
        title = "Audio Merger",
        description = "Combine multiple audio tracks into a single continuous file",
        category = AudioToolCategory.EDITING,
        iconName = "CallMerge"
    ),
    SPLIT(
        title = "Audio Splitter",
        description = "Split audio tracks into fixed-duration segments",
        category = AudioToolCategory.EDITING,
        iconName = "CallSplit"
    ),
    REVERSE(
        title = "Audio Reverser",
        description = "Play entire audio track backwards",
        category = AudioToolCategory.EDITING,
        iconName = "FastRewind"
    ),
    SPEED_CONTROL(
        title = "Speed Controller",
        description = "Adjust tempo from 0.5x to 2.0x without pitch distortion",
        category = AudioToolCategory.EDITING,
        iconName = "Speed"
    ),
    VOLUME_CHANGE(
        title = "Volume Booster / Changer",
        description = "Boost volume up to 300% or adjust gain levels",
        category = AudioToolCategory.EDITING,
        iconName = "VolumeUp"
    ),
    NORMALIZE(
        title = "Loudness Normalizer",
        description = "Balance quiet and loud passages with broadcast dynamic normalization",
        category = AudioToolCategory.EDITING,
        iconName = "GraphicEq"
    ),
    SILENCE_REMOVER(
        title = "Silence Remover",
        description = "Strip leading, trailing, and internal silence gaps",
        category = AudioToolCategory.EDITING,
        iconName = "VoiceOverOff"
    ),
    FADE(
        title = "Fade In & Fade Out",
        description = "Apply smooth audio fade in at start and fade out at end",
        category = AudioToolCategory.EDITING,
        iconName = "TrendingUp"
    ),
    CHANNEL_CONVERT(
        title = "Mono / Stereo Converter",
        description = "Convert audio channels between single Mono and full Stereo",
        category = AudioToolCategory.EDITING,
        iconName = "Headphones"
    ),
    NOISE_REDUCTION(
        title = "Noise Reduction",
        description = "Filter background hum, fans, and microphone ambient noise",
        category = AudioToolCategory.ENHANCEMENT,
        iconName = "NoiseAware"
    ),
    VOICE_ENHANCE(
        title = "Voice Enhancer",
        description = "Boost vocal clarity, dialogue presence and reduce room rumble",
        category = AudioToolCategory.ENHANCEMENT,
        iconName = "RecordVoiceOver"
    ),
    EQUALIZER(
        title = "Equalizer & Tone",
        description = "Bass & treble controls with Rock, Pop, Vocal & Bass Boost presets",
        category = AudioToolCategory.ENHANCEMENT,
        iconName = "Tune"
    ),
    HUM_HISS_FILTER(
        title = "Hum & Hiss Filter",
        description = "Eliminate 50/60Hz AC electrical hum and high-frequency tape hiss",
        category = AudioToolCategory.ENHANCEMENT,
        iconName = "FilterVintage"
    ),
    AUDIO_RECORDER(
        title = "Voice & Audio Recorder",
        description = "Record from microphone with live timer and amplitude feedback",
        category = AudioToolCategory.RECORD_SPEECH,
        iconName = "Mic",
        badge = "LIVE"
    ),
    TEXT_TO_SPEECH(
        title = "Text to Speech (TTS)",
        description = "Synthesize typed text directly into an audio speech file",
        category = AudioToolCategory.RECORD_SPEECH,
        iconName = "RecordVoiceOver"
    ),
    SPEECH_TO_TEXT(
        title = "Speech to Text (STT)",
        description = "Transcribe spoken audio into text using speech recognition",
        category = AudioToolCategory.RECORD_SPEECH,
        iconName = "Hearing"
    ),
    ID3_TAG_EDITOR(
        title = "ID3 Tag Editor",
        description = "Edit Title, Artist, Album, Genre, Year and Track number",
        category = AudioToolCategory.TAGS_METADATA,
        iconName = "Edit"
    ),
    ALBUM_ARTWORK(
        title = "Album Cover Art",
        description = "Embed custom image artwork into audio or remove cover art",
        category = AudioToolCategory.TAGS_METADATA,
        iconName = "Image"
    ),
    CLEAN_METADATA(
        title = "Metadata Cleaner",
        description = "Strip all ID3 tags and private tracking metadata",
        category = AudioToolCategory.TAGS_METADATA,
        iconName = "CleaningServices"
    ),
    RINGTONE_MAKER(
        title = "Ringtone Maker",
        description = "Create 30s normalized ringtone clips with smooth fades",
        category = AudioToolCategory.ADVANCED,
        iconName = "NotificationsActive"
    ),
    VOLUME_ANALYZER(
        title = "Volume & Dynamic Inspector",
        description = "Analyze mean volume, peak loudness and dynamic range in dB",
        category = AudioToolCategory.ADVANCED,
        iconName = "Equalizer"
    ),
    BASE64(
        title = "Audio Base64",
        description = "Convert audio to Base64 data string or decode string to audio",
        category = AudioToolCategory.ADVANCED,
        iconName = "Code"
    ),
    AUDIO_COMPARISON(
        title = "Audio Comparison",
        description = "Side-by-side technical comparison of two audio files",
        category = AudioToolCategory.ADVANCED,
        iconName = "Compare"
    ),
    DUPLICATE_FINDER(
        title = "Duplicate Audio Finder",
        description = "Find matching or duplicate audio tracks across storage",
        category = AudioToolCategory.ADVANCED,
        iconName = "FindInPage"
    ),
    BATCH_STUDIO(
        title = "Batch Audio Studio",
        description = "Batch convert, compress, normalize, denoise, or tag tracks",
        category = AudioToolCategory.BATCH,
        iconName = "DynamicFeed",
        badge = "BULK"
    )
}

sealed class AudioExecutionState {
    object Idle : AudioExecutionState()
    data class Processing(val stage: String, val progress: AudioProgressUpdate? = null) : AudioExecutionState()
    data class Success(
        val outputUri: Uri? = null,
        val multiOutputUris: List<Uri> = emptyList(),
        val details: String = ""
    ) : AudioExecutionState()
    data class Error(val message: String) : AudioExecutionState()
}

class AudioToolsViewModel(application: Application) : AndroidViewModel(application) {

    private val context get() = getApplication<Application>()

    private val _selectedCategory = MutableStateFlow(AudioToolCategory.ALL)
    val selectedCategory: StateFlow<AudioToolCategory> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeTool = MutableStateFlow(AudioToolType.CONVERT)
    val activeTool: StateFlow<AudioToolType> = _activeTool.asStateFlow()

    private val _selectedAudioUri = MutableStateFlow<Uri?>(null)
    val selectedAudioUri: StateFlow<Uri?> = _selectedAudioUri.asStateFlow()

    private val _secondAudioUri = MutableStateFlow<Uri?>(null)
    val secondAudioUri: StateFlow<Uri?> = _secondAudioUri.asStateFlow()

    private val _multiAudioUris = MutableStateFlow<List<Uri>>(emptyList())
    val multiAudioUris: StateFlow<List<Uri>> = _multiAudioUris.asStateFlow()

    private val _artworkUri = MutableStateFlow<Uri?>(null)
    val artworkUri: StateFlow<Uri?> = _artworkUri.asStateFlow()

    private val _audioMetadata = MutableStateFlow<AudioMetadataDetails?>(null)
    val audioMetadata: StateFlow<AudioMetadataDetails?> = _audioMetadata.asStateFlow()

    private val _waveformBars = MutableStateFlow<List<Float>>(emptyList())
    val waveformBars: StateFlow<List<Float>> = _waveformBars.asStateFlow()

    private val _volumeStats = MutableStateFlow<AudioVolumeStats?>(null)
    val volumeStats: StateFlow<AudioVolumeStats?> = _volumeStats.asStateFlow()

    private val _comparisonDetails = MutableStateFlow<AudioComparisonDetails?>(null)
    val comparisonDetails: StateFlow<AudioComparisonDetails?> = _comparisonDetails.asStateFlow()

    private val _duplicateGroups = MutableStateFlow<List<AudioDuplicateGroup>>(emptyList())
    val duplicateGroups: StateFlow<List<AudioDuplicateGroup>> = _duplicateGroups.asStateFlow()

    private val _executionState = MutableStateFlow<AudioExecutionState>(AudioExecutionState.Idle)
    val executionState: StateFlow<AudioExecutionState> = _executionState.asStateFlow()

    private val _batchState = MutableStateFlow(BatchAudioState())
    val batchState: StateFlow<BatchAudioState> = _batchState.asStateFlow()

    // Recording State
    val isRecording = MutableStateFlow(false)
    val recordingDurationSec = MutableStateFlow(0)
    val recordingAmplitude = MutableStateFlow(0)
    private var recordTimerJob: Job? = null

    // Configuration parameters
    val targetFormat = MutableStateFlow(SupportedAudioFormat.MP3)
    val bitrateKbps = MutableStateFlow(192)
    val sampleRateHz = MutableStateFlow(44100)
    val channels = MutableStateFlow(2)
    val compressionPreset = MutableStateFlow(AudioCompressionPreset.BALANCED)
    val trimStartMs = MutableStateFlow(0L)
    val trimEndMs = MutableStateFlow(15000L)
    val splitSegmentSeconds = MutableStateFlow(30)
    val speedMultiplier = MutableStateFlow(1.25f)
    val volumeMultiplier = MutableStateFlow(1.5f)
    val silenceThresholdDb = MutableStateFlow(-50)
    val fadeInSec = MutableStateFlow(2.0f)
    val fadeOutSec = MutableStateFlow(3.0f)
    val toMonoChannel = MutableStateFlow(true)
    val noiseFloorDb = MutableStateFlow(-25)
    val equalizerPreset = MutableStateFlow(EqualizerPreset.BASS_BOOST)
    val bassGainDb = MutableStateFlow(4f)
    val trebleGainDb = MutableStateFlow(3f)

    // Speech & Text parameters
    val ttsInputText = MutableStateFlow("")
    val sttTranscribedText = MutableStateFlow("")

    // ID3 Tag parameters
    val tagTitle = MutableStateFlow("")
    val tagArtist = MutableStateFlow("")
    val tagAlbum = MutableStateFlow("")
    val tagGenre = MutableStateFlow("")
    val tagYear = MutableStateFlow("")
    val tagTrack = MutableStateFlow("")

    // Base64 parameters
    val base64Input = MutableStateFlow("")
    val generatedBase64 = MutableStateFlow("")

    // Batch parameters
    val batchOperation = MutableStateFlow(BatchAudioOperation.CONVERT)

    private var activeJob: Job? = null

    val filteredTools: StateFlow<List<AudioToolType>> = combine(
        _selectedCategory,
        _searchQuery
    ) { category, query ->
        AudioToolType.values().filter { tool ->
            val matchesCategory = (category == AudioToolCategory.ALL) || (tool.category == category)
            val matchesQuery = query.isBlank() ||
                    tool.title.contains(query, ignoreCase = true) ||
                    tool.description.contains(query, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, AudioToolType.values().toList())

    fun selectCategory(category: AudioToolCategory) {
        _selectedCategory.value = category
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectTool(tool: AudioToolType) {
        _activeTool.value = tool
        _executionState.value = AudioExecutionState.Idle
    }

    fun setAudioUri(uri: Uri?) {
        _selectedAudioUri.value = uri
        _executionState.value = AudioExecutionState.Idle
        if (uri != null) {
            viewModelScope.launch {
                try {
                    val meta = AudioInfoInspector.inspectAudio(context, uri)
                    _audioMetadata.value = meta
                    tagTitle.value = meta.title ?: meta.fileName.substringBeforeLast(".")
                    tagArtist.value = meta.artist ?: ""
                    tagAlbum.value = meta.album ?: ""
                    tagGenre.value = meta.genre ?: ""
                    tagYear.value = meta.year ?: ""
                    tagTrack.value = meta.trackNumber ?: ""

                    trimStartMs.value = 0L
                    trimEndMs.value = if (meta.durationMs > 0L) minOf(meta.durationMs, 30000L) else 30000L

                    val wf = AudioInfoInspector.generateWaveform(context, uri)
                    _waveformBars.value = wf
                } catch (e: Exception) {
                    _audioMetadata.value = null
                }
            }
        } else {
            _audioMetadata.value = null
            _waveformBars.value = emptyList()
        }
    }

    fun setSecondAudioUri(uri: Uri?) {
        _secondAudioUri.value = uri
    }

    fun setMultiAudioUris(uris: List<Uri>) {
        _multiAudioUris.value = uris
        if (uris.isNotEmpty() && _selectedAudioUri.value == null) {
            setAudioUri(uris.first())
        }
    }

    fun setArtworkUri(uri: Uri?) {
        _artworkUri.value = uri
    }

    fun startRecording() {
        val res = AudioRecorderAndSpeech.startRecording(context)
        if (res.isSuccess) {
            isRecording.value = true
            recordingDurationSec.value = 0
            recordTimerJob?.cancel()
            recordTimerJob = viewModelScope.launch {
                while (isActive && isRecording.value) {
                    delay(1000)
                    recordingDurationSec.value++
                    recordingAmplitude.value = AudioRecorderAndSpeech.getMaxAmplitude()
                }
            }
        } else {
            _executionState.value = AudioExecutionState.Error(res.exceptionOrNull()?.message ?: "Recording failed to start")
        }
    }

    fun stopRecording(customTitle: String? = null) {
        recordTimerJob?.cancel()
        viewModelScope.launch {
            val res = AudioRecorderAndSpeech.stopRecording(context, customTitle)
            isRecording.value = false
            if (res.isSuccess && res.getOrThrow() != null) {
                val uri = res.getOrThrow()!!
                setAudioUri(uri)
                _executionState.value = AudioExecutionState.Success(outputUri = uri, details = "Audio recording saved to library")
            } else {
                _executionState.value = AudioExecutionState.Error(res.exceptionOrNull()?.message ?: "Stop recording error")
            }
        }
    }

    fun cancelExecution() {
        activeJob?.cancel()
        FFmpegRunner.cancel(context)
        _executionState.value = AudioExecutionState.Idle
    }

    fun runActiveTool() {
        val uri = _selectedAudioUri.value
        val tool = _activeTool.value

        if (uri == null && tool != AudioToolType.MERGE && tool != AudioToolType.BATCH_STUDIO &&
            tool != AudioToolType.AUDIO_RECORDER && tool != AudioToolType.TEXT_TO_SPEECH &&
            tool != AudioToolType.SPEECH_TO_TEXT && tool != AudioToolType.BASE64 &&
            tool != AudioToolType.DUPLICATE_FINDER
        ) {
            _executionState.value = AudioExecutionState.Error("Please select an audio file first")
            return
        }

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _executionState.value = AudioExecutionState.Processing("Initializing ${tool.title}...")

            try {
            when (tool) {
                AudioToolType.CONVERT -> {
                    if (uri == null) return@launch
                    val safeFormat = if (targetFormat.value.isSupported) targetFormat.value else SupportedAudioFormat.MP3
                    val res = AudioConverter.convertAudio(
                        context = context,
                        sourceUri = uri,
                        targetFormat = safeFormat,
                        bitrateKbps = bitrateKbps.value,
                        sampleRateHz = sampleRateHz.value,
                        channels = channels.value,
                        onProgress = { p ->
                            _executionState.value = AudioExecutionState.Processing("Converting (${p.percentage}%)", p)
                        }
                    )
                    handleResult(res, "Converted to ${safeFormat.displayName}")
                }

                AudioToolType.COMPRESS -> {
                    if (uri == null) return@launch
                    val res = AudioCompressor.compressAudio(
                        context = context,
                        sourceUri = uri,
                        preset = compressionPreset.value,
                        onProgress = { p ->
                            _executionState.value = AudioExecutionState.Processing("Compressing (${p.percentage}%)", p)
                        }
                    )
                    if (res.isSuccess) {
                        val comp = res.getOrThrow()
                        val details = "Reduced by ${comp.reductionPercentage}% (${FormatUtils.formatFileSize(comp.originalSizeBytes)} -> ${FormatUtils.formatFileSize(comp.compressedSizeBytes)})"
                        _executionState.value = AudioExecutionState.Success(outputUri = comp.outputUri, details = details)
                    } else {
                        _executionState.value = AudioExecutionState.Error(res.exceptionOrNull()?.message ?: "Compression failed")
                    }
                }

                AudioToolType.TRIM_CUT -> {
                    if (uri == null) return@launch
                    val res = AudioEditorOps.trimAudio(
                        context = context,
                        sourceUri = uri,
                        startMs = trimStartMs.value,
                        endMs = trimEndMs.value,
                        onProgress = { p ->
                            _executionState.value = AudioExecutionState.Processing("Trimming (${p.percentage}%)", p)
                        }
                    )
                    handleResult(res, "Trimmed audio (${FormatUtils.formatDurationMs(trimStartMs.value)} - ${FormatUtils.formatDurationMs(trimEndMs.value)})")
                }

                AudioToolType.MERGE -> {
                    val uris = _multiAudioUris.value
                    if (uris.size < 2) {
                        _executionState.value = AudioExecutionState.Error("Please select at least 2 audio tracks to merge")
                        return@launch
                    }
                    val res = AudioEditorOps.mergeAudio(
                        context = context,
                        uris = uris,
                        onProgress = { p ->
                            _executionState.value = AudioExecutionState.Processing("Merging ${uris.size} tracks (${p.percentage}%)", p)
                        }
                    )
                    handleResult(res, "Merged ${uris.size} audio tracks into one")
                }

                AudioToolType.SPLIT -> {
                    if (uri == null) return@launch
                    val res = AudioEditorOps.splitAudio(
                        context = context,
                        sourceUri = uri,
                        segmentDurationSeconds = splitSegmentSeconds.value,
                        onProgress = { p ->
                            _executionState.value = AudioExecutionState.Processing("Splitting (${p.percentage}%)", p)
                        }
                    )
                    if (res.isSuccess) {
                        val list = res.getOrThrow()
                        _executionState.value = AudioExecutionState.Success(
                            outputUri = list.firstOrNull(),
                            multiOutputUris = list,
                            details = "Split into ${list.size} parts (${splitSegmentSeconds.value}s each)"
                        )
                    } else {
                        _executionState.value = AudioExecutionState.Error(res.exceptionOrNull()?.message ?: "Split failed")
                    }
                }

                AudioToolType.REVERSE -> {
                    if (uri == null) return@launch
                    val res = AudioEditorOps.reverseAudio(
                        context = context,
                        sourceUri = uri,
                        onProgress = { p ->
                            _executionState.value = AudioExecutionState.Processing("Reversing audio (${p.percentage}%)", p)
                        }
                    )
                    handleResult(res, "Audio reversed backwards")
                }

                AudioToolType.SPEED_CONTROL -> {
                    if (uri == null) return@launch
                    val res = AudioEditorOps.changeSpeed(
                        context = context,
                        sourceUri = uri,
                        multiplier = speedMultiplier.value,
                        onProgress = { p ->
                            _executionState.value = AudioExecutionState.Processing("Changing tempo (${p.percentage}%)", p)
                        }
                    )
                    handleResult(res, "Playback tempo adjusted to ${speedMultiplier.value}x")
                }

                AudioToolType.VOLUME_CHANGE -> {
                    if (uri == null) return@launch
                    val res = AudioEditorOps.changeVolume(
                        context = context,
                        sourceUri = uri,
                        volumeMultiplier = volumeMultiplier.value,
                        onProgress = { p ->
                            _executionState.value = AudioExecutionState.Processing("Adjusting volume (${p.percentage}%)", p)
                        }
                    )
                    handleResult(res, "Volume adjusted to ${(volumeMultiplier.value * 100).toInt()}%")
                }

                AudioToolType.NORMALIZE -> {
                    if (uri == null) return@launch
                    val res = AudioEditorOps.normalizeAudio(
                        context = context,
                        sourceUri = uri,
                        onProgress = { p ->
                            _executionState.value = AudioExecutionState.Processing("Normalizing volume (${p.percentage}%)", p)
                        }
                    )
                    handleResult(res, "Loudness normalized to standard broadcast dynamic levels")
                }

                AudioToolType.SILENCE_REMOVER -> {
                    if (uri == null) return@launch
                    val res = AudioEditorOps.removeSilence(
                        context = context,
                        sourceUri = uri,
                        silenceThresholdDb = silenceThresholdDb.value,
                        onProgress = { p ->
                            _executionState.value = AudioExecutionState.Processing("Removing silence gaps (${p.percentage}%)", p)
                        }
                    )
                    handleResult(res, "Silence gaps and dead air removed")
                }

                AudioToolType.FADE -> {
                    if (uri == null) return@launch
                    val res = AudioEditorOps.applyFade(
                        context = context,
                        sourceUri = uri,
                        fadeInSeconds = fadeInSec.value,
                        fadeOutSeconds = fadeOutSec.value,
                        onProgress = { p ->
                            _executionState.value = AudioExecutionState.Processing("Applying fades (${p.percentage}%)", p)
                        }
                    )
                    handleResult(res, "Fade in (${fadeInSec.value}s) & fade out (${fadeOutSec.value}s) applied")
                }

                AudioToolType.CHANNEL_CONVERT -> {
                    if (uri == null) return@launch
                    val res = AudioEditorOps.convertChannels(
                        context = context,
                        sourceUri = uri,
                        toMono = toMonoChannel.value,
                        onProgress = { p ->
                            _executionState.value = AudioExecutionState.Processing("Converting channels (${p.percentage}%)", p)
                        }
                    )
                    handleResult(res, if (toMonoChannel.value) "Converted to Mono" else "Converted to Stereo")
                }

                AudioToolType.NOISE_REDUCTION -> {
                    if (uri == null) return@launch
                    val res = AudioEnhancer.reduceNoise(
                        context = context,
                        sourceUri = uri,
                        noiseFloorDb = noiseFloorDb.value,
                        onProgress = { p ->
                            _executionState.value = AudioExecutionState.Processing("Reducing noise (${p.percentage}%)", p)
                        }
                    )
                    handleResult(res, "Background noise and ambient hiss reduced")
                }

                AudioToolType.VOICE_ENHANCE -> {
                    if (uri == null) return@launch
                    val res = AudioEnhancer.enhanceVoice(
                        context = context,
                        sourceUri = uri,
                        onProgress = { p ->
                            _executionState.value = AudioExecutionState.Processing("Enhancing dialogue (${p.percentage}%)", p)
                        }
                    )
                    handleResult(res, "Vocal presence boosted and dialogue enhanced")
                }

                AudioToolType.EQUALIZER -> {
                    if (uri == null) return@launch
                    val res = AudioEnhancer.applyEqualizer(
                        context = context,
                        sourceUri = uri,
                        bassGainDb = bassGainDb.value,
                        trebleGainDb = trebleGainDb.value,
                        preset = equalizerPreset.value,
                        onProgress = { p ->
                            _executionState.value = AudioExecutionState.Processing("Applying EQ (${p.percentage}%)", p)
                        }
                    )
                    handleResult(res, "Equalizer applied (${equalizerPreset.value.displayName})")
                }

                AudioToolType.HUM_HISS_FILTER -> {
                    if (uri == null) return@launch
                    val res = AudioEnhancer.removeHumAndHiss(
                        context = context,
                        sourceUri = uri,
                        onProgress = { p ->
                            _executionState.value = AudioExecutionState.Processing("Filtering hum & hiss (${p.percentage}%)", p)
                        }
                    )
                    handleResult(res, "AC ground loop hum and tape hiss filtered out")
                }

                AudioToolType.AUDIO_RECORDER -> {
                    if (isRecording.value) {
                        stopRecording()
                    } else {
                        startRecording()
                    }
                }

                AudioToolType.TEXT_TO_SPEECH -> {
                    if (ttsInputText.value.isNotBlank()) {
                        val res = AudioRecorderAndSpeech.textToSpeechFile(context, ttsInputText.value)
                        handleResult(res, "Text synthesized into audio file")
                    } else {
                        _executionState.value = AudioExecutionState.Error("Please enter text to synthesize")
                    }
                }

                AudioToolType.SPEECH_TO_TEXT -> {
                    val res = AudioRecorderAndSpeech.transcribeSpeech(context) { partial ->
                        sttTranscribedText.value = partial
                    }
                    if (res.isSuccess) {
                        sttTranscribedText.value = res.getOrThrow()
                        _executionState.value = AudioExecutionState.Success(details = "Speech transcribed successfully")
                    } else {
                        _executionState.value = AudioExecutionState.Error(res.exceptionOrNull()?.message ?: "Transcription failed")
                    }
                }

                AudioToolType.ID3_TAG_EDITOR -> {
                    if (uri == null) return@launch
                    val res = AudioMetadataEditor.updateMetadata(
                        context = context,
                        sourceUri = uri,
                        title = tagTitle.value,
                        artist = tagArtist.value,
                        album = tagAlbum.value,
                        genre = tagGenre.value,
                        year = tagYear.value,
                        trackNumber = tagTrack.value
                    )
                    handleResult(res, "ID3 tags updated successfully")
                }

                AudioToolType.ALBUM_ARTWORK -> {
                    if (uri == null) return@launch
                    val artUri = _artworkUri.value
                    if (artUri != null) {
                        val res = AudioMetadataEditor.embedArtwork(context, uri, artUri)
                        handleResult(res, "Album artwork embedded")
                    } else {
                        val res = AudioMetadataEditor.removeArtwork(context, uri)
                        handleResult(res, "Album artwork removed")
                    }
                }

                AudioToolType.CLEAN_METADATA -> {
                    if (uri == null) return@launch
                    val res = AudioMetadataEditor.cleanMetadata(context, uri)
                    handleResult(res, "All ID3 tags and private metadata stripped")
                }

                AudioToolType.RINGTONE_MAKER -> {
                    if (uri == null) return@launch
                    val res = AudioEditorOps.makeRingtone(
                        context = context,
                        sourceUri = uri,
                        startMs = trimStartMs.value,
                        durationSeconds = 30,
                        onProgress = { p ->
                            _executionState.value = AudioExecutionState.Processing("Creating ringtone (${p.percentage}%)", p)
                        }
                    )
                    handleResult(res, "30s Ringtone created with smooth fades and normalized volume")
                }

                AudioToolType.VOLUME_ANALYZER -> {
                    if (uri == null) return@launch
                    val stats = AudioInfoInspector.analyzeVolume(context, uri)
                    _volumeStats.value = stats
                    _executionState.value = AudioExecutionState.Success(
                        details = "Mean Volume: ${stats.meanVolumeDb} dB | Max Peak: ${stats.maxVolumeDb} dB | Dynamic Range: ${stats.dynamicRangeDb} dB"
                    )
                }

                AudioToolType.BASE64 -> {
                    if (base64Input.value.isNotBlank()) {
                        val res = AdvancedAudioTools.base64ToAudio(context, base64Input.value)
                        handleResult(res, "Decoded Base64 to audio file")
                    } else if (uri != null) {
                        val res = AdvancedAudioTools.audioToBase64(context, uri)
                        if (res.isSuccess) {
                            generatedBase64.value = res.getOrThrow()
                            _executionState.value = AudioExecutionState.Success(details = "Encoded audio to Base64 (${generatedBase64.value.length} chars)")
                        } else {
                            _executionState.value = AudioExecutionState.Error(res.exceptionOrNull()?.message ?: "Encoding failed")
                        }
                    } else {
                        _executionState.value = AudioExecutionState.Error("Please select an audio file or paste a Base64 string")
                    }
                }

                AudioToolType.AUDIO_COMPARISON -> {
                    val uA = _selectedAudioUri.value
                    val uB = _secondAudioUri.value
                    if (uA == null || uB == null) {
                        _executionState.value = AudioExecutionState.Error("Please select two audio files to compare")
                        return@launch
                    }
                    val res = AdvancedAudioTools.compareAudioTracks(context, uA, uB)
                    if (res.isSuccess) {
                        _comparisonDetails.value = res.getOrThrow()
                        _executionState.value = AudioExecutionState.Success(details = "Tracks compared successfully")
                    } else {
                        _executionState.value = AudioExecutionState.Error(res.exceptionOrNull()?.message ?: "Comparison error")
                    }
                }

                AudioToolType.DUPLICATE_FINDER -> {
                    val uris = _multiAudioUris.value
                    if (uris.size < 2) {
                        _executionState.value = AudioExecutionState.Error("Please select at least 2 audio files to find duplicates")
                        return@launch
                    }
                    val dups = AdvancedAudioTools.findDuplicateAudio(context, uris)
                    _duplicateGroups.value = dups
                    _executionState.value = AudioExecutionState.Success(details = "Found ${dups.size} duplicate group(s)")
                }

                AudioToolType.BATCH_STUDIO -> {
                    startBatchProcessing()
                }
            }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _executionState.value = AudioExecutionState.Error(e.message ?: "Operation failed")
            }
        }
    }

    fun startBatchProcessing() {
        val uris = _multiAudioUris.value
        if (uris.isEmpty()) {
            _executionState.value = AudioExecutionState.Error("Please select multiple audio files for batch processing")
            return
        }

        _executionState.value = AudioExecutionState.Idle
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            val safeFormat = if (targetFormat.value.isSupported) targetFormat.value else SupportedAudioFormat.MP3
            BatchAudioProcessor.processBatch(
                context = context,
                uris = uris,
                operation = batchOperation.value,
                targetFormat = safeFormat,
                compressionPreset = compressionPreset.value,
                batchArtist = tagArtist.value.ifBlank { null },
                batchAlbum = tagAlbum.value.ifBlank { null },
                batchGenre = tagGenre.value.ifBlank { null },
                batchYear = tagYear.value.ifBlank { null },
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

    private fun handleResult(res: Result<Uri>, message: String) {
        if (res.isSuccess) {
            _executionState.value = AudioExecutionState.Success(
                outputUri = res.getOrThrow(),
                details = message
            )
        } else {
            _executionState.value = AudioExecutionState.Error(
                res.exceptionOrNull()?.message ?: "Operation failed"
            )
        }
    }
}

