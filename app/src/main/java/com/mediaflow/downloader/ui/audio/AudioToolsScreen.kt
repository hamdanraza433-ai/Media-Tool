package com.mediaflow.downloader.ui.audio

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NoiseAware
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VoiceOverOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.mediaflow.downloader.theme.DesignTokens
import com.mediaflow.downloader.theme.MonoCodeStyle
import com.mediaflow.downloader.theme.TabularTelemetryStyle
import com.mediaflow.downloader.ui.components.SpecReadoutCell
import com.mediaflow.downloader.ui.components.StudioTabItem
import com.mediaflow.downloader.ui.components.StudioTabStrip
import com.mediaflow.downloader.ui.components.WorkstationEmptyState
import com.mediaflow.downloader.ui.components.WorkstationErrorBanner
import com.mediaflow.downloader.ui.components.WorkstationPanel
import com.mediaflow.downloader.util.FormatUtils
import com.mediaflow.downloader.util.MediaStoreUtils
import com.mediaflow.downloader.util.audio.*
import kotlinx.coroutines.delay

@Composable
fun AudioToolsScreen(
    modifier: Modifier = Modifier,
    launchToolKey: String? = null,
    onLaunchKeyConsumed: () -> Unit = {},
    viewModel: AudioToolsViewModel = viewModel()
) {
    val context = LocalContext.current
    var pendingMicToolAfterPermission by remember { mutableStateOf<AudioToolType?>(null) }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingMicToolAfterPermission
        pendingMicToolAfterPermission = null
        if (granted) {
            when (pending) {
                AudioToolType.AUDIO_RECORDER -> viewModel.startRecording()
                AudioToolType.SPEECH_TO_TEXT -> viewModel.runActiveTool()
                else -> Unit
            }
        } else {
            Toast.makeText(context, "Microphone permission is required for this tool", Toast.LENGTH_SHORT).show()
        }
    }
    val runWithMicPermissionIfNeeded: (AudioToolType, () -> Unit) -> Unit = { toolType, action ->
        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            action()
        } else {
            pendingMicToolAfterPermission = toolType
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val activeTool by viewModel.activeTool.collectAsState()
    val filteredTools by viewModel.filteredTools.collectAsState()
    val selectedAudioUri by viewModel.selectedAudioUri.collectAsState()
    val multiAudioUris by viewModel.multiAudioUris.collectAsState()
    val audioMetadata by viewModel.audioMetadata.collectAsState()
    val waveformBars by viewModel.waveformBars.collectAsState()
    val executionState by viewModel.executionState.collectAsState()
    val batchState by viewModel.batchState.collectAsState()

    var showToolWorkspace by remember { mutableStateOf(false) }

    LaunchedEffect(launchToolKey) {
        if (!launchToolKey.isNullOrBlank()) {
            val matched = AudioToolType.values().firstOrNull { it.name == launchToolKey }
            if (matched != null) {
                viewModel.selectTool(matched)
                showToolWorkspace = true
                onLaunchKeyConsumed()
            }
        }
    }

    val singleAudioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            viewModel.setAudioUri(uri)
            showToolWorkspace = true
        }
    }

    val secondAudioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        viewModel.setSecondAudioUri(uri)
    }

    val multiAudioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.setMultiAudioUris(uris)
            showToolWorkspace = true
        }
    }

    val artworkPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        viewModel.setArtworkUri(uri)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 20.dp)
    ) {
        if (!showToolWorkspace) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Filter 28 audio tools (trim, eq, denoise, tts...)", style = MaterialTheme.typography.bodySmall) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(15.dp))
                        }
                    }
                },
                singleLine = true,
                shape = DesignTokens.radiusMd,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                )
            )

            Spacer(modifier = Modifier.height(10.dp))

            StudioTabStrip(
                items = AudioToolCategory.values().mapIndexed { idx, cat -> StudioTabItem(idx, cat.title) },
                selectedId = AudioToolCategory.values().indexOf(selectedCategory),
                onSelect = { idx -> viewModel.selectCategory(AudioToolCategory.values()[idx]) }
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "${filteredTools.size} AUDIO UTILITIES",
                style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
            )

            Spacer(modifier = Modifier.height(8.dp))

            val chunked = filteredTools.chunked(2)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                chunked.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { tool ->
                            AudioToolGridCell(
                                tool = tool,
                                onClick = {
                                    viewModel.selectTool(tool)
                                    showToolWorkspace = true
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        } else {
            // Audio Tool Workspace Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(DesignTokens.radiusSm)
                        .border(DesignTokens.hairline, MaterialTheme.colorScheme.outlineVariant, DesignTokens.radiusSm)
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable {
                            showToolWorkspace = false
                            viewModel.cancelExecution()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(18.dp))
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeTool.category.title.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.secondary)
                    )
                    Text(
                        text = activeTool.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                if (selectedAudioUri != null &&
                    activeTool != AudioToolType.MERGE &&
                    activeTool != AudioToolType.BATCH_STUDIO &&
                    activeTool != AudioToolType.DUPLICATE_FINDER
                ) {
                    OutlinedButton(
                        onClick = { singleAudioPicker.launch("audio/*") },
                        shape = DesignTokens.radiusSm,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("Replace", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            val requiresDirectFile = activeTool != AudioToolType.AUDIO_RECORDER &&
                activeTool != AudioToolType.TEXT_TO_SPEECH &&
                activeTool != AudioToolType.SPEECH_TO_TEXT &&
                activeTool != AudioToolType.MERGE &&
                activeTool != AudioToolType.DUPLICATE_FINDER &&
                activeTool != AudioToolType.BATCH_STUDIO

            if (activeTool == AudioToolType.MERGE || activeTool == AudioToolType.BATCH_STUDIO || activeTool == AudioToolType.DUPLICATE_FINDER) {
                WorkstationPanel(contentPadding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SpecReadoutCell(label = "Selected Tracks", value = "${multiAudioUris.size} files")
                        Button(
                            onClick = { multiAudioPicker.launch("audio/*") },
                            shape = DesignTokens.radiusSm,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text(if (multiAudioUris.isEmpty()) "Select Tracks" else "Add / Change", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    if (multiAudioUris.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        multiAudioUris.forEachIndexed { idx, uri ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(shape = DesignTokens.radiusXs, color = MaterialTheme.colorScheme.secondaryContainer) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = TabularTelemetryStyle.copy(fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSecondaryContainer),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = uri.lastPathSegment ?: "track_${idx + 1}",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (idx < multiAudioUris.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            }
                        }
                    }
                }
            } else if (selectedAudioUri == null && requiresDirectFile) {
                WorkstationEmptyState(
                    icon = Icons.Default.Audiotrack,
                    title = "No audio track loaded",
                    description = "Select MP3, WAV, AAC, FLAC, M4A, AMR, AIFF, or WMA audio to work in ${activeTool.title}.",
                    actionLabel = "Select Audio File",
                    onAction = { singleAudioPicker.launch("audio/*") }
                )
            } else if (selectedAudioUri != null) {
                val trimStart by viewModel.trimStartMs.collectAsState()
                val trimEnd by viewModel.trimEndMs.collectAsState()
                val highlightSpan = if (activeTool == AudioToolType.TRIM_CUT) {
                    trimStart to trimEnd
                } else if (activeTool == AudioToolType.RINGTONE_MAKER) {
                    trimStart to (trimStart + 30000L)
                } else null

                AudioWaveformPlayer(
                    audioUri = selectedAudioUri!!,
                    metadata = audioMetadata,
                    waveformBars = waveformBars,
                    highlightRangeMs = highlightSpan
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            AudioToolControls(
                tool = activeTool,
                viewModel = viewModel,
                onPickSecondAudio = { secondAudioPicker.launch("audio/*") },
                onPickArtwork = { artworkPicker.launch("image/*") }
            )

            Spacer(modifier = Modifier.height(14.dp))

            val isRunning = executionState is AudioExecutionState.Processing || batchState.isRunning
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isRunning) {
                    OutlinedButton(
                        onClick = {
                            if (activeTool == AudioToolType.BATCH_STUDIO) viewModel.cancelBatch()
                            else viewModel.cancelExecution()
                        },
                        shape = DesignTokens.radiusSm,
                        modifier = Modifier
                            .weight(1f)
                            .height(DesignTokens.controlHeight),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Cancel")
                    }
                }

                if (activeTool != AudioToolType.AUDIO_RECORDER) {
                    Button(
                        onClick = {
                            when (activeTool) {
                                AudioToolType.BATCH_STUDIO -> viewModel.startBatchProcessing()
                                AudioToolType.SPEECH_TO_TEXT -> runWithMicPermissionIfNeeded(AudioToolType.SPEECH_TO_TEXT) {
                                    viewModel.runActiveTool()
                                }
                                else -> viewModel.runActiveTool()
                            }
                        },
                        shape = DesignTokens.radiusSm,
                        modifier = Modifier
                            .weight(2f)
                            .height(DesignTokens.controlHeight),
                        enabled = !isRunning
                    ) {
                        Text(
                            text = if (isRunning) "Processing..." else "Run ${activeTool.title}",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when (val state = executionState) {
                is AudioExecutionState.Processing -> {
                    WorkstationPanel(contentPadding = 12.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(state.stage, style = MaterialTheme.typography.titleSmall)
                            state.progress?.let { p ->
                                Text("${p.percentage}%", style = TabularTelemetryStyle.copy(color = MaterialTheme.colorScheme.primary))
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (state.progress != null) {
                            LinearProgressIndicator(progress = { state.progress.percentage / 100f }, modifier = Modifier.fillMaxWidth().height(4.dp))
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Speed ${state.progress.speedRatio}x", style = TabularTelemetryStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal, color = MaterialTheme.colorScheme.onSurfaceVariant))
                                if (state.progress.estimatedRemainingSeconds > 0) {
                                    Text("ETA ${state.progress.estimatedRemainingSeconds}s", style = TabularTelemetryStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal, color = MaterialTheme.colorScheme.onSurfaceVariant))
                                }
                            }
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(4.dp))
                        }
                    }
                }

                is AudioExecutionState.Success -> {
                    WorkstationPanel(borderColor = MaterialTheme.colorScheme.primary, contentPadding = 12.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Audio Export Ready", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary))
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(state.details, style = MaterialTheme.typography.bodySmall)
                        if (state.multiOutputUris.size > 1) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${state.multiOutputUris.size} files saved to Music/${MediaStoreUtils.SUB_FOLDER}",
                                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        state.outputUri?.let { outUri ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        val mime = context.contentResolver.getType(outUri) ?: "audio/*"
                                        MediaStoreUtils.openMediaFile(context, outUri.toString(), mime)
                                    },
                                    shape = DesignTokens.radiusSm,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Play")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val mime = context.contentResolver.getType(outUri) ?: "audio/*"
                                        MediaStoreUtils.shareMediaFile(context, outUri.toString(), mime, "Share Audio")
                                    },
                                    shape = DesignTokens.radiusSm,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Share")
                                }
                            }
                        }
                    }
                }

                is AudioExecutionState.Error -> {
                    WorkstationErrorBanner(
                        title = "Audio Processing Failed",
                        message = state.message
                    )
                }

                AudioExecutionState.Idle -> {}
            }

            if (activeTool == AudioToolType.BATCH_STUDIO && (batchState.isRunning || batchState.tasks.isNotEmpty())) {
                Spacer(modifier = Modifier.height(12.dp))
                WorkstationPanel(contentPadding = 12.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(batchState.currentTaskName, style = MaterialTheme.typography.titleSmall)
                        Text("${batchState.overallPercentage}%", style = TabularTelemetryStyle.copy(color = MaterialTheme.colorScheme.primary))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { batchState.overallPercentage / 100f }, modifier = Modifier.fillMaxWidth().height(4.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    batchState.tasks.forEach { t ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(t.sourceName, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(
                                text = t.status.name,
                                style = TabularTelemetryStyle.copy(
                                    fontSize = 11.sp,
                                    color = when (t.status) {
                                        BatchAudioTaskStatus.COMPLETED -> MaterialTheme.colorScheme.primary
                                        BatchAudioTaskStatus.FAILED -> MaterialTheme.colorScheme.error
                                        BatchAudioTaskStatus.PROCESSING -> MaterialTheme.colorScheme.secondary
                                        BatchAudioTaskStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AudioWaveformPlayer(
    audioUri: Uri,
    metadata: AudioMetadataDetails?,
    waveformBars: List<Float>,
    highlightRangeMs: Pair<Long, Long>? = null
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(false) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var totalDurationMs by remember { mutableLongStateOf(metadata?.durationMs ?: 0L) }

    val exoPlayer = remember(audioUri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(audioUri))
            prepare()
            playWhenReady = false
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    totalDurationMs = exoPlayer.duration.coerceAtLeast(1L)
                } else if (state == Player.STATE_ENDED) {
                    isPlaying = false
                    currentPositionMs = 0L
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            currentPositionMs = exoPlayer.currentPosition
            delay(100)
        }
    }

    WorkstationPanel(contentPadding = 12.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(DesignTokens.radiusSm)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(DesignTokens.hairline, MaterialTheme.colorScheme.outlineVariant, DesignTokens.radiusSm),
                contentAlignment = Alignment.Center
            ) {
                if (metadata?.artworkBitmap != null) {
                    Image(
                        bitmap = metadata.artworkBitmap.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Default.Audiotrack, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = metadata?.title ?: metadata?.fileName ?: "Audio Track",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = metadata?.artist ?: metadata?.formatName ?: "Loaded Track",
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(DesignTokens.radiusSm)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable { if (isPlaying) exoPlayer.pause() else exoPlayer.play() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val primaryColor = MaterialTheme.colorScheme.primary
        val secondaryColor = MaterialTheme.colorScheme.secondary
        val unplayedColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
        val progressRatio = if (totalDurationMs > 0) (currentPositionMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f) else 0f

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(DesignTokens.radiusSm)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                .border(DesignTokens.hairline, MaterialTheme.colorScheme.outlineVariant, DesignTokens.radiusSm)
        ) {
            if (highlightRangeMs != null && totalDurationMs > 0) {
                val startFrac = (highlightRangeMs.first.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
                val endFrac = (highlightRangeMs.second.toFloat() / totalDurationMs.toFloat()).coerceIn(startFrac, 1f)
                drawRect(
                    color = secondaryColor.copy(alpha = 0.16f),
                    topLeft = Offset(startFrac * size.width, 0f),
                    size = Size((endFrac - startFrac) * size.width, size.height)
                )
            }

            val barCount = waveformBars.size.coerceAtLeast(1)
            val barWidth = (size.width / (barCount * 1.5f)).coerceAtLeast(2f)
            val spacing = barWidth * 0.5f

            for (i in 0 until barCount) {
                val x = i * (barWidth + spacing) + 4f
                val barHeightRatio = waveformBars[i]
                val barHeight = ((size.height - 10f) * barHeightRatio).coerceAtLeast(4f)
                val y = (size.height - barHeight) / 2f
                val ratio = i.toFloat() / barCount.toFloat()
                val inSelection = highlightRangeMs != null && totalDurationMs > 0 &&
                    ratio in (highlightRangeMs.first.toFloat() / totalDurationMs)..(highlightRangeMs.second.toFloat() / totalDurationMs)
                val isPlayed = ratio <= progressRatio
                val barColor = when {
                    isPlayed -> primaryColor
                    inSelection -> secondaryColor.copy(alpha = 0.75f)
                    else -> unplayedColor
                }

                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(1.5f, 1.5f)
                )
            }
        }

        Slider(
            value = currentPositionMs.toFloat(),
            onValueChange = {
                currentPositionMs = it.toLong()
                exoPlayer.seekTo(it.toLong())
            },
            valueRange = 0f..(totalDurationMs.toFloat().coerceAtLeast(1f)),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(FormatUtils.formatDurationMs(currentPositionMs), style = TabularTelemetryStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal, color = MaterialTheme.colorScheme.onSurfaceVariant))
            metadata?.let { m ->
                Text("${m.sampleRateHz / 1000}kHz • ${m.channels}ch • ${m.bitrateBps / 1000}kbps", style = TabularTelemetryStyle.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant))
            }
            Text(FormatUtils.formatDurationMs(totalDurationMs), style = TabularTelemetryStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal, color = MaterialTheme.colorScheme.onSurfaceVariant))
        }
    }
}

@Composable
private fun AudioToolGridCell(
    tool: AudioToolType,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(DesignTokens.radiusMd)
            .clickable(onClick = onClick),
        shape = DesignTokens.radiusMd,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(DesignTokens.hairline, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(11.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = resolveAudioToolIcon(tool.iconName),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                if (tool.badge != null) {
                    Surface(shape = DesignTokens.radiusXs, color = MaterialTheme.colorScheme.primaryContainer) {
                        Text(
                            text = tool.badge,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, color = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = tool.title,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = tool.description,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AudioToolControls(
    tool: AudioToolType,
    viewModel: AudioToolsViewModel,
    onPickSecondAudio: () -> Unit,
    onPickArtwork: () -> Unit
) {
    val meta by viewModel.audioMetadata.collectAsState()

    when (tool) {
        AudioToolType.CONVERT -> {
            val format by viewModel.targetFormat.collectAsState()
            val bitrate by viewModel.bitrateKbps.collectAsState()
            val ch by viewModel.channels.collectAsState()

            WorkstationPanel(contentPadding = 12.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SpecReadoutCell(label = "Source", value = meta?.formatName ?: "Not loaded")
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    SpecReadoutCell(label = "Output", value = "${format.name} • ${bitrate}kbps • ${ch}ch", accent = MaterialTheme.colorScheme.primary)
                }
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(10.dp))

                Text("AUDIO FORMAT", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(SupportedAudioFormat.values().filter { it.isSupported }) { f ->
                        FilterChip(selected = format == f, onClick = { viewModel.targetFormat.value = f }, label = { Text(f.name, fontSize = 12.sp) }, shape = DesignTokens.radiusSm)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("TARGET BITRATE", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(64, 96, 128, 192, 256, 320)) { br ->
                        FilterChip(selected = bitrate == br, onClick = { viewModel.bitrateKbps.value = br }, label = { Text("${br}k", fontSize = 12.sp) }, shape = DesignTokens.radiusSm)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("CHANNEL ROUTING", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = ch == 2, onClick = { viewModel.channels.value = 2 }, label = { Text("Stereo (2ch)") }, shape = DesignTokens.radiusSm)
                    FilterChip(selected = ch == 1, onClick = { viewModel.channels.value = 1 }, label = { Text("Mono (1ch)") }, shape = DesignTokens.radiusSm)
                }
            }
        }

        AudioToolType.COMPRESS -> {
            val preset by viewModel.compressionPreset.collectAsState()
            WorkstationPanel(contentPadding = 12.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SpecReadoutCell(label = "Source Bitrate", value = meta?.let { "${it.bitrateBps / 1000} kbps" } ?: "—")
                    SpecReadoutCell(label = "Target Bitrate", value = "${preset.targetBitrateKbps} kbps (${preset.format.name})", accent = MaterialTheme.colorScheme.primary)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AudioCompressionPreset.values().forEach { p ->
                        val selected = preset == p
                        Surface(
                            shape = DesignTokens.radiusSm,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.background,
                            border = BorderStroke(DesignTokens.hairline, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(DesignTokens.radiusSm)
                                .clickable { viewModel.compressionPreset.value = p }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = p.displayName,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                )
                                if (selected) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        AudioToolType.TRIM_CUT -> {
            val startMs by viewModel.trimStartMs.collectAsState()
            val endMs by viewModel.trimEndMs.collectAsState()
            val rawDurMs = (meta?.durationMs ?: 60000L).coerceAtLeast(1000L)
            val safeStart = startMs.coerceIn(0L, (rawDurMs - 500L).coerceAtLeast(0L))
            val safeEnd = endMs.coerceIn((safeStart + 500L).coerceAtMost(rawDurMs), rawDurMs)

            WorkstationPanel(contentPadding = 12.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SpecReadoutCell(label = "In Point", value = FormatUtils.formatDurationMs(safeStart), accent = MaterialTheme.colorScheme.primary)
                    SpecReadoutCell(label = "Selection", value = FormatUtils.formatDurationMs(safeEnd - safeStart))
                    SpecReadoutCell(label = "Out Point", value = FormatUtils.formatDurationMs(safeEnd), accent = MaterialTheme.colorScheme.secondary)
                }
                Spacer(modifier = Modifier.height(6.dp))
                RangeSlider(
                    value = safeStart.toFloat()..safeEnd.toFloat(),
                    onValueChange = { r ->
                        val s = r.start.toLong().coerceIn(0L, (rawDurMs - 500L).coerceAtLeast(0L))
                        val e = r.endInclusive.toLong().coerceIn((s + 500L).coerceAtMost(rawDurMs), rawDurMs)
                        viewModel.trimStartMs.value = s
                        viewModel.trimEndMs.value = e
                    },
                    valueRange = 0f..rawDurMs.toFloat()
                )
            }
        }

        AudioToolType.SPLIT -> {
            val segSec by viewModel.splitSegmentSeconds.collectAsState()
            WorkstationPanel(contentPadding = 12.dp) {
                SpecReadoutCell(label = "Segment Duration", value = "${segSec}s chunks", accent = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60, 120).forEach { sec ->
                        FilterChip(selected = segSec == sec, onClick = { viewModel.splitSegmentSeconds.value = sec }, label = { Text("${sec}s") }, shape = DesignTokens.radiusSm)
                    }
                }
            }
        }

        AudioToolType.SPEED_CONTROL -> {
            val spd by viewModel.speedMultiplier.collectAsState()
            WorkstationPanel(contentPadding = 12.dp) {
                SpecReadoutCell(label = "Tempo Multiplier", value = "${spd}x", accent = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)) { s ->
                        FilterChip(selected = spd == s, onClick = { viewModel.speedMultiplier.value = s }, label = { Text("${s}x") }, shape = DesignTokens.radiusSm)
                    }
                }
            }
        }

        AudioToolType.VOLUME_CHANGE -> {
            val vol by viewModel.volumeMultiplier.collectAsState()
            WorkstationPanel(contentPadding = 12.dp) {
                SpecReadoutCell(label = "Output Gain", value = "${(vol * 100).toInt()}%", accent = MaterialTheme.colorScheme.primary)
                Slider(value = vol, onValueChange = { viewModel.volumeMultiplier.value = it }, valueRange = 0.2f..3.0f)
            }
        }

        AudioToolType.FADE -> {
            val fIn by viewModel.fadeInSec.collectAsState()
            val fOut by viewModel.fadeOutSec.collectAsState()
            WorkstationPanel(contentPadding = 12.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SpecReadoutCell(label = "Fade In", value = "${"%.1f".format(fIn)}s", accent = MaterialTheme.colorScheme.primary)
                    SpecReadoutCell(label = "Fade Out", value = "${"%.1f".format(fOut)}s", accent = MaterialTheme.colorScheme.secondary)
                }
                Slider(value = fIn, onValueChange = { viewModel.fadeInSec.value = it }, valueRange = 0.5f..5.0f)
                Slider(value = fOut, onValueChange = { viewModel.fadeOutSec.value = it }, valueRange = 0.5f..5.0f)
            }
        }

        AudioToolType.EQUALIZER -> {
            val preset by viewModel.equalizerPreset.collectAsState()
            val bass by viewModel.bassGainDb.collectAsState()
            val treble by viewModel.trebleGainDb.collectAsState()

            WorkstationPanel(contentPadding = 12.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SpecReadoutCell(label = "EQ Curve", value = preset.displayName.substringBefore(" ("))
                    SpecReadoutCell(label = "Bass", value = "+${bass.toInt()} dB", accent = MaterialTheme.colorScheme.primary)
                    SpecReadoutCell(label = "Treble", value = "+${treble.toInt()} dB", accent = MaterialTheme.colorScheme.secondary)
                }
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(EqualizerPreset.values()) { ep ->
                        FilterChip(
                            selected = preset == ep,
                            onClick = { viewModel.equalizerPreset.value = ep },
                            label = { Text(ep.displayName.substringBefore(" ("), fontSize = 12.sp) },
                            shape = DesignTokens.radiusSm
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("Bass (+${bass.toInt()} dB)", style = TabularTelemetryStyle.copy(fontSize = 11.5.sp))
                Slider(value = bass, onValueChange = { viewModel.bassGainDb.value = it }, valueRange = 0f..12f)
                Text("Treble (+${treble.toInt()} dB)", style = TabularTelemetryStyle.copy(fontSize = 11.5.sp))
                Slider(value = treble, onValueChange = { viewModel.trebleGainDb.value = it }, valueRange = 0f..12f)
            }
        }

        AudioToolType.NOISE_REDUCTION -> {
            val nf by viewModel.noiseFloorDb.collectAsState()
            WorkstationPanel(contentPadding = 12.dp) {
                SpecReadoutCell(label = "Noise Gate Floor", value = "$nf dB", accent = MaterialTheme.colorScheme.primary)
                Slider(value = nf.toFloat(), onValueChange = { viewModel.noiseFloorDb.value = it.toInt() }, valueRange = -45f..-15f)
            }
        }

        AudioToolType.SILENCE_REMOVER -> {
            val thresh by viewModel.silenceThresholdDb.collectAsState()
            WorkstationPanel(contentPadding = 12.dp) {
                SpecReadoutCell(label = "Silence Threshold", value = "$thresh dB", accent = MaterialTheme.colorScheme.primary)
                Slider(value = thresh.toFloat().coerceIn(-65f, -20f), onValueChange = { viewModel.silenceThresholdDb.value = it.toInt() }, valueRange = -65f..-20f)
            }
        }

        AudioToolType.CHANNEL_CONVERT -> {
            val toMono by viewModel.toMonoChannel.collectAsState()
            WorkstationPanel(contentPadding = 12.dp) {
                Text("TARGET CHANNEL MATRIX", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = toMono, onClick = { viewModel.toMonoChannel.value = true }, label = { Text("Mono (1ch)") }, shape = DesignTokens.radiusSm)
                    FilterChip(selected = !toMono, onClick = { viewModel.toMonoChannel.value = false }, label = { Text("Stereo (2ch)") }, shape = DesignTokens.radiusSm)
                }
            }
        }

        AudioToolType.AUDIO_RECORDER -> {
            val isRec by viewModel.isRecording.collectAsState()
            val durSec by viewModel.recordingDurationSec.collectAsState()
            val ctx = LocalContext.current
            val recPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                if (granted) viewModel.startRecording()
                else Toast.makeText(ctx, "Microphone permission required", Toast.LENGTH_SHORT).show()
            }

            WorkstationPanel(contentPadding = 16.dp) {
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (isRec) "RECORDING LIVE" else "STUDIO MIC STANDBY",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (isRec) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = FormatUtils.formatDurationMs(durSec * 1000L),
                        style = TabularTelemetryStyle.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(if (isRec) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                            .clickable {
                                if (isRec) {
                                    viewModel.stopRecording()
                                } else {
                                    val hasMic = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (hasMic) viewModel.startRecording()
                                    else recPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isRec) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isRec) "Tap to stop and save recording" else "Tap to start recording",
                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                }
            }
        }

        AudioToolType.TEXT_TO_SPEECH -> {
            val text by viewModel.ttsInputText.collectAsState()
            WorkstationPanel(contentPadding = 12.dp) {
                Text("SPEECH SYNTHESIS SCRIPT", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { viewModel.ttsInputText.value = it },
                    placeholder = { Text("Enter text to synthesize...") },
                    shape = DesignTokens.radiusSm,
                    modifier = Modifier.fillMaxWidth().height(120.dp)
                )
            }
        }

        AudioToolType.SPEECH_TO_TEXT -> {
            val text by viewModel.sttTranscribedText.collectAsState()
            val ctx = LocalContext.current
            WorkstationPanel(contentPadding = 12.dp) {
                Text("TRANSCRIBED OUTPUT", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = {},
                    readOnly = true,
                    placeholder = { Text("Recognized speech will appear here...") },
                    shape = DesignTokens.radiusSm,
                    modifier = Modifier.fillMaxWidth().height(120.dp)
                )
                if (text.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(onClick = {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Transcribed Speech", text))
                        Toast.makeText(ctx, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                    }) {
                        Text("Copy Transcript")
                    }
                }
            }
        }

        AudioToolType.ID3_TAG_EDITOR -> {
            val t by viewModel.tagTitle.collectAsState()
            val ar by viewModel.tagArtist.collectAsState()
            val al by viewModel.tagAlbum.collectAsState()
            val g by viewModel.tagGenre.collectAsState()
            val y by viewModel.tagYear.collectAsState()

            WorkstationPanel(contentPadding = 12.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ID3 TAG METADATA", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                    OutlinedTextField(value = t, onValueChange = { viewModel.tagTitle.value = it }, label = { Text("Track Title") }, shape = DesignTokens.radiusSm, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = ar, onValueChange = { viewModel.tagArtist.value = it }, label = { Text("Artist") }, shape = DesignTokens.radiusSm, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = al, onValueChange = { viewModel.tagAlbum.value = it }, label = { Text("Album") }, shape = DesignTokens.radiusSm, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = g, onValueChange = { viewModel.tagGenre.value = it }, label = { Text("Genre") }, shape = DesignTokens.radiusSm, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = y, onValueChange = { viewModel.tagYear.value = it }, label = { Text("Year") }, shape = DesignTokens.radiusSm, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        AudioToolType.ALBUM_ARTWORK -> {
            val artUri by viewModel.artworkUri.collectAsState()
            WorkstationPanel(contentPadding = 12.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SpecReadoutCell(label = "Cover Artwork", value = artUri?.lastPathSegment ?: "None selected")
                    OutlinedButton(onClick = onPickArtwork, shape = DesignTokens.radiusSm) {
                        Text(if (artUri != null) "Change Cover" else "Pick Image")
                    }
                }
            }
        }

        AudioToolType.RINGTONE_MAKER -> {
            val startMs by viewModel.trimStartMs.collectAsState()
            val maxStartMs = ((meta?.durationMs ?: 60000L) - 30000L).coerceAtLeast(1000L).toFloat()
            val clampedStart = startMs.toFloat().coerceIn(0f, maxStartMs)
            WorkstationPanel(contentPadding = 12.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SpecReadoutCell(label = "Start", value = FormatUtils.formatDurationMs(clampedStart.toLong()), accent = MaterialTheme.colorScheme.primary)
                    SpecReadoutCell(label = "Window", value = "30.0s Ringtone")
                }
                Slider(value = clampedStart, onValueChange = { viewModel.trimStartMs.value = it.toLong() }, valueRange = 0f..maxStartMs)
            }
        }

        AudioToolType.VOLUME_ANALYZER -> {
            val stats by viewModel.volumeStats.collectAsState()
            stats?.let { s ->
                WorkstationPanel(contentPadding = 12.dp) {
                    Text("LOUDNESS TELEMETRY", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.primary))
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SpecReadoutCell(label = "Mean", value = "${s.meanVolumeDb} dB")
                        SpecReadoutCell(label = "Peak", value = "${s.maxVolumeDb} dB", accent = MaterialTheme.colorScheme.secondary)
                        SpecReadoutCell(label = "Dynamic Range", value = "${s.dynamicRangeDb} dB")
                    }
                }
            }
        }

        AudioToolType.AUDIO_COMPARISON -> {
            val uB by viewModel.secondAudioUri.collectAsState()
            val comp by viewModel.comparisonDetails.collectAsState()
            WorkstationPanel(contentPadding = 12.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SpecReadoutCell(label = "Track B", value = uB?.lastPathSegment ?: "Not selected", modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = onPickSecondAudio, shape = DesignTokens.radiusSm) {
                        Text(if (uB != null) "Change" else "Pick 2nd Track")
                    }
                }
                comp?.let { c ->
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SpecReadoutCell(label = "Format Match", value = "${c.isSameFormat}")
                        SpecReadoutCell(label = "Duration Δ", value = "${c.durationDifferenceMs} ms")
                        SpecReadoutCell(label = "Size Δ", value = FormatUtils.formatFileSize(c.sizeDifferenceBytes))
                    }
                }
            }
        }

        AudioToolType.BASE64 -> {
            val b64In by viewModel.base64Input.collectAsState()
            val b64Out by viewModel.generatedBase64.collectAsState()
            val ctx = LocalContext.current
            WorkstationPanel(contentPadding = 12.dp) {
                Text("BASE64 CODEC", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = b64In,
                    onValueChange = { viewModel.base64Input.value = it },
                    placeholder = { Text("Paste Base64 string to decode (or leave empty to encode)...") },
                    textStyle = MonoCodeStyle,
                    shape = DesignTokens.radiusSm,
                    modifier = Modifier.fillMaxWidth().height(96.dp)
                )
                if (b64Out.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("ENCODED (${b64Out.length} chars)", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.primary))
                        TextButton(onClick = {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Audio Base64", b64Out))
                            Toast.makeText(ctx, "Base64 copied", Toast.LENGTH_SHORT).show()
                        }) { Text("Copy") }
                    }
                    Text(b64Out.take(240) + if (b64Out.length > 240) "..." else "", style = MonoCodeStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        AudioToolType.DUPLICATE_FINDER -> {
            val groups by viewModel.duplicateGroups.collectAsState()
            WorkstationPanel(contentPadding = 12.dp) {
                if (groups.isNotEmpty()) {
                    Text("DUPLICATE GROUPS (${groups.size})", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.primary))
                    Spacer(modifier = Modifier.height(8.dp))
                    groups.forEachIndexed { idx, g ->
                        Text("Group ${idx + 1}: ${g.duplicateUris.size + 1} files (${g.similarityReason})", style = MaterialTheme.typography.titleSmall)
                        Text("• ${g.primaryUri.lastPathSegment ?: g.primaryUri}", style = MaterialTheme.typography.bodySmall)
                        g.duplicateUris.forEach { dupUri ->
                            Text("• ${dupUri.lastPathSegment ?: dupUri}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (idx < groups.lastIndex) HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    }
                } else {
                    Text("Select 2 or more audio files above and tap Run to scan for duplicates.", style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                }
            }
        }

        AudioToolType.BATCH_STUDIO -> {
            val op by viewModel.batchOperation.collectAsState()
            val fmt by viewModel.targetFormat.collectAsState()
            val preset by viewModel.compressionPreset.collectAsState()
            val artist by viewModel.tagArtist.collectAsState()
            val album by viewModel.tagAlbum.collectAsState()

            WorkstationPanel(contentPadding = 12.dp) {
                Text("BATCH OPERATION", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BatchAudioOperation.values()) { bo ->
                        FilterChip(selected = op == bo, onClick = { viewModel.batchOperation.value = bo }, label = { Text(bo.displayName, fontSize = 12.sp) }, shape = DesignTokens.radiusSm)
                    }
                }
                if (op == BatchAudioOperation.CONVERT) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SupportedAudioFormat.values().filter { it.isSupported }) { f ->
                            FilterChip(selected = fmt == f, onClick = { viewModel.targetFormat.value = f }, label = { Text(f.name) }, shape = DesignTokens.radiusSm)
                        }
                    }
                } else if (op == BatchAudioOperation.COMPRESS) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AudioCompressionPreset.values()) { p ->
                            FilterChip(selected = preset == p, onClick = { viewModel.compressionPreset.value = p }, label = { Text(p.name) }, shape = DesignTokens.radiusSm)
                        }
                    }
                } else if (op == BatchAudioOperation.EDIT_METADATA) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = artist, onValueChange = { viewModel.tagArtist.value = it }, label = { Text("Batch Artist (optional)") }, singleLine = true, shape = DesignTokens.radiusSm, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(value = album, onValueChange = { viewModel.tagAlbum.value = it }, label = { Text("Batch Album (optional)") }, singleLine = true, shape = DesignTokens.radiusSm, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        else -> {}
    }
}

private fun resolveAudioToolIcon(name: String): ImageVector = when (name) {
    "Transform" -> Icons.Default.Transform
    "Compress" -> Icons.Default.Compress
    "ContentCut" -> Icons.Default.ContentCut
    "CallMerge" -> Icons.AutoMirrored.Filled.CallMerge
    "CallSplit" -> Icons.AutoMirrored.Filled.CallSplit
    "FastRewind" -> Icons.Default.FastRewind
    "Speed" -> Icons.Default.Speed
    "VolumeUp" -> Icons.AutoMirrored.Filled.VolumeUp
    "GraphicEq" -> Icons.Default.GraphicEq
    "VoiceOverOff" -> Icons.Default.VoiceOverOff
    "TrendingUp" -> Icons.AutoMirrored.Filled.TrendingUp
    "Headphones" -> Icons.Default.Headphones
    "NoiseAware" -> Icons.Default.NoiseAware
    "RecordVoiceOver" -> Icons.Default.RecordVoiceOver
    "Tune" -> Icons.Default.Tune
    "FilterVintage" -> Icons.Default.FilterVintage
    "Mic" -> Icons.Default.Mic
    "Hearing" -> Icons.Default.Hearing
    "Edit" -> Icons.Default.Edit
    "Image" -> Icons.Default.Image
    "CleaningServices" -> Icons.Default.CleaningServices
    "NotificationsActive" -> Icons.Default.NotificationsActive
    "Equalizer" -> Icons.Default.Equalizer
    "Code" -> Icons.Default.Code
    "Compare" -> Icons.Default.Compare
    "FindInPage" -> Icons.Default.FindInPage
    "DynamicFeed" -> Icons.Default.DynamicFeed
    else -> Icons.Default.Audiotrack
}
