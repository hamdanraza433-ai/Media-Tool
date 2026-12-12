package com.mediaflow.downloader.ui.audio

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.material.icons.filled.ErrorOutline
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
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VoiceOverOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.mediaflow.downloader.util.FormatUtils
import com.mediaflow.downloader.util.MediaStoreUtils
import com.mediaflow.downloader.util.audio.*
import kotlinx.coroutines.delay

@Composable
fun AudioToolsScreen(
    modifier: Modifier = Modifier,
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
    val secondAudioUri by viewModel.secondAudioUri.collectAsState()
    val multiAudioUris by viewModel.multiAudioUris.collectAsState()
    val audioMetadata by viewModel.audioMetadata.collectAsState()
    val waveformBars by viewModel.waveformBars.collectAsState()
    val executionState by viewModel.executionState.collectAsState()
    val batchState by viewModel.batchState.collectAsState()

    var showToolWorkspace by remember { mutableStateOf(false) }

    // Audio Pickers
    val singleAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.setAudioUri(uri)
            showToolWorkspace = true
        }
    }

    val secondAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        viewModel.setSecondAudioUri(uri)
    }

    val multiAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.setMultiAudioUris(uris)
            showToolWorkspace = true
        }
    }

    val artworkPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        viewModel.setArtworkUri(uri)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        if (!showToolWorkspace) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Audiotrack,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column {
                    Text(
                        text = "Audio Tools Suite",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    )
                    Text(
                        text = "Converter, editor, compressor, enhancement & voice studio",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search 28+ audio tools (compress, eq, tts...)") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(Icons.Default.Clear, contentDescription = null)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Category filter chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(AudioToolCategory.values()) { category ->
                    val isSelected = category == selectedCategory
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.selectCategory(category) },
                        label = { Text(category.title, fontSize = 13.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "${filteredTools.size} Tools Available",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            )

            Spacer(modifier = Modifier.height(10.dp))

            filteredTools.forEach { tool ->
                AudioToolDirectoryCard(
                    tool = tool,
                    onClick = {
                        viewModel.selectTool(tool)
                        showToolWorkspace = true
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
        } else {
            // Workspace view
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    showToolWorkspace = false
                    viewModel.cancelExecution()
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }

                Spacer(modifier = Modifier.width(6.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeTool.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = activeTool.description,
                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (selectedAudioUri != null) {
                    TextButton(onClick = { viewModel.setAudioUri(null) }) {
                        Text("Change Audio", fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Audio Selector / Player Card
            val requiresDirectFile = activeTool != AudioToolType.AUDIO_RECORDER &&
                    activeTool != AudioToolType.TEXT_TO_SPEECH &&
                    activeTool != AudioToolType.SPEECH_TO_TEXT &&
                    activeTool != AudioToolType.MERGE &&
                    activeTool != AudioToolType.DUPLICATE_FINDER &&
                    activeTool != AudioToolType.BATCH_STUDIO

            if (selectedAudioUri == null && requiresDirectFile) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { singleAudioPicker.launch("audio/*") },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Audiotrack,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Select Audio File",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Supports MP3, WAV, AAC, FLAC, OGG, OPUS, M4A, AMR, WMA",
                            style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(onClick = { singleAudioPicker.launch("audio/*") }) {
                            Text("Browse Audio")
                        }
                    }
                }
            } else if (activeTool == AudioToolType.MERGE || activeTool == AudioToolType.BATCH_STUDIO || activeTool == AudioToolType.DUPLICATE_FINDER) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Selected Tracks (${multiAudioUris.size})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Button(
                                onClick = { multiAudioPicker.launch("audio/*") },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(if (multiAudioUris.isEmpty()) "Select Files" else "Add / Change")
                            }
                        }

                        if (multiAudioUris.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            multiAudioUris.forEachIndexed { idx, u ->
                                Text(
                                    text = "${idx + 1}. ${u.lastPathSegment ?: "audio_$idx"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else if (selectedAudioUri != null) {
                // Interactive Audio Player with Waveform Preview
                AudioWaveformPlayer(
                    audioUri = selectedAudioUri!!,
                    metadata = audioMetadata,
                    waveformBars = waveformBars
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Tool Interactive Controls
            AudioToolControls(
                tool = activeTool,
                viewModel = viewModel,
                onPickSecondAudio = { secondAudioPicker.launch("audio/*") },
                onPickArtwork = { artworkPicker.launch("image/*") }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Action Execute Button
            val isRunning = executionState is AudioExecutionState.Processing || batchState.isRunning
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isRunning) {
                    OutlinedButton(
                        onClick = {
                            if (activeTool == AudioToolType.BATCH_STUDIO) viewModel.cancelBatch()
                            else viewModel.cancelExecution()
                        },
                        modifier = Modifier.weight(1f),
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
                                AudioToolType.AUDIO_RECORDER -> {
                                    if (viewModel.isRecording.value) {
                                        viewModel.runActiveTool()
                                    } else {
                                        runWithMicPermissionIfNeeded(AudioToolType.AUDIO_RECORDER) {
                                            viewModel.runActiveTool()
                                        }
                                    }
                                }
                                else -> viewModel.runActiveTool()
                            }
                        },
                        modifier = Modifier.weight(2f),
                        enabled = !isRunning
                    ) {
                        Text(if (isRunning) "Processing..." else "Execute ${activeTool.title}")
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Execution Feedback Card
            when (val state = executionState) {
                is AudioExecutionState.Processing -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(state.stage, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                state.progress?.let { p ->
                                    Text("${p.percentage}%", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            if (state.progress != null) {
                                LinearProgressIndicator(
                                    progress = { state.progress.percentage / 100f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Speed: ${state.progress.speedRatio}x", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (state.progress.estimatedRemainingSeconds > 0) {
                                        Text("ETA: ${state.progress.estimatedRemainingSeconds}s", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }

                is AudioExecutionState.Success -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Success!", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(state.details, fontSize = 13.sp)
                            if (state.multiOutputUris.size > 1) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    "${state.multiOutputUris.size} files saved in Music/MediaFlow",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.outputUri?.let { outUri ->
                                    Button(
                                        onClick = {
                                            val mime = context.contentResolver.getType(outUri) ?: "audio/*"
                                            MediaStoreUtils.openMediaFile(context, outUri.toString(), mime)
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Play")
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            val mime = context.contentResolver.getType(outUri) ?: "audio/*"
                                            MediaStoreUtils.shareMediaFile(context, outUri.toString(), mime, "Share Audio")
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Share")
                                    }
                                }
                            }
                        }
                    }
                }

                is AudioExecutionState.Error -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(state.message, color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 13.sp)
                        }
                    }
                }

                AudioExecutionState.Idle -> {}
            }

            // Batch State if active
            if (activeTool == AudioToolType.BATCH_STUDIO && (batchState.isRunning || batchState.tasks.isNotEmpty())) {
                Spacer(modifier = Modifier.height(14.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(batchState.currentTaskName, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("${batchState.overallPercentage}%", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { batchState.overallPercentage / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        batchState.tasks.forEach { t ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(t.sourceName, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(t.status.name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = when (t.status) {
                                    BatchAudioTaskStatus.COMPLETED -> MaterialTheme.colorScheme.primary
                                    BatchAudioTaskStatus.FAILED -> MaterialTheme.colorScheme.error
                                    BatchAudioTaskStatus.PROCESSING -> MaterialTheme.colorScheme.tertiary
                                    BatchAudioTaskStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
                                })
                            }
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
    waveformBars: List<Float>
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

    // Position poller while playing
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            currentPositionMs = exoPlayer.currentPosition
            delay(100)
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Track Info Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    if (metadata?.artworkBitmap != null) {
                        androidx.compose.foundation.Image(
                            bitmap = metadata.artworkBitmap.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Audiotrack,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = metadata?.title ?: metadata?.fileName ?: "Audio Track",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = metadata?.artist ?: metadata?.formatName ?: "Unknown Artist",
                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = {
                        if (isPlaying) exoPlayer.pause() else exoPlayer.play()
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Waveform Graphic
            val primaryColor = MaterialTheme.colorScheme.primary
            val unplayedColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
            val progressRatio = if (totalDurationMs > 0) (currentPositionMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f) else 0f

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        // Waveform seek
                    }
            ) {
                val barCount = waveformBars.size.coerceAtLeast(1)
                val barWidth = (size.width / (barCount * 1.5f)).coerceAtLeast(2f)
                val spacing = barWidth * 0.5f

                for (i in 0 until barCount) {
                    val x = i * (barWidth + spacing)
                    val barHeightRatio = waveformBars[i]
                    val barHeight = (size.height * barHeightRatio).coerceAtLeast(4f)
                    val y = (size.height - barHeight) / 2f
                    val isPlayed = (i.toFloat() / barCount.toFloat()) <= progressRatio

                    drawRoundRect(
                        color = if (isPlayed) primaryColor else unplayedColor,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Seek slider and time indicators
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
                Text(FormatUtils.formatDurationMs(currentPositionMs), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                metadata?.let { m ->
                    Text("${m.sampleRateHz / 1000}kHz • ${m.channels}ch • ${m.bitrateBps / 1000}kbps", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(FormatUtils.formatDurationMs(totalDurationMs), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun AudioToolDirectoryCard(
    tool: AudioToolType,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = resolveAudioToolIcon(tool.iconName),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = tool.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    )
                    if (tool.badge != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = tool.badge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    fontSize = 9.sp
                                ),
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = tool.description,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
            val rate by viewModel.sampleRateHz.collectAsState()
            val ch by viewModel.channels.collectAsState()

            Column {
                Text("Target Audio Format", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(SupportedAudioFormat.values().filter { it.isSupported }) { f ->
                        FilterChip(
                            selected = format == f,
                            onClick = { viewModel.targetFormat.value = f },
                            label = { Text(f.name, fontSize = 12.sp) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text("Bitrate", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(64, 96, 128, 192, 256, 320)) { br ->
                        FilterChip(
                            selected = bitrate == br,
                            onClick = { viewModel.bitrateKbps.value = br },
                            label = { Text("${br}k", fontSize = 12.sp) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text("Channels", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = ch == 2,
                        onClick = { viewModel.channels.value = 2 },
                        label = { Text("Stereo (2ch)", fontSize = 12.sp) }
                    )
                    FilterChip(
                        selected = ch == 1,
                        onClick = { viewModel.channels.value = 1 },
                        label = { Text("Mono (1ch)", fontSize = 12.sp) }
                    )
                }
            }
        }

        AudioToolType.COMPRESS -> {
            val preset by viewModel.compressionPreset.collectAsState()
            Column {
                Text("Compression Preset", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                AudioCompressionPreset.values().forEach { p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { viewModel.compressionPreset.value = p }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Switch(
                            checked = preset == p,
                            onCheckedChange = { if (it) viewModel.compressionPreset.value = p }
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(p.displayName, fontSize = 13.sp)
                    }
                }
            }
        }

        AudioToolType.TRIM_CUT -> {
            val startMs by viewModel.trimStartMs.collectAsState()
            val endMs by viewModel.trimEndMs.collectAsState()
            val rawDurMs = (meta?.durationMs ?: 60000L).coerceAtLeast(1000L)
            val maxMs = rawDurMs.toFloat()
            val safeStart = startMs.coerceIn(0L, (rawDurMs - 500L).coerceAtLeast(0L))
            val safeEnd = endMs.coerceIn((safeStart + 500L).coerceAtMost(rawDurMs), rawDurMs)

            Column {
                Text("Trim Boundaries", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Start: ${FormatUtils.formatDurationMs(safeStart)}", fontSize = 12.sp)
                    Text("End: ${FormatUtils.formatDurationMs(safeEnd)}", fontSize = 12.sp)
                }
                Slider(
                    value = safeStart.toFloat(),
                    onValueChange = { viewModel.trimStartMs.value = it.toLong().coerceAtMost((safeEnd - 500L).coerceAtLeast(0L)) },
                    valueRange = 0f..maxMs
                )
                Slider(
                    value = safeEnd.toFloat(),
                    onValueChange = { viewModel.trimEndMs.value = it.toLong().coerceAtLeast((safeStart + 500L).coerceAtMost(rawDurMs)) },
                    valueRange = 0f..maxMs
                )
            }
        }

        AudioToolType.SPLIT -> {
            val segSec by viewModel.splitSegmentSeconds.collectAsState()
            Column {
                Text("Split Segment Duration: ${segSec}s", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60, 120).forEach { sec ->
                        FilterChip(
                            selected = segSec == sec,
                            onClick = { viewModel.splitSegmentSeconds.value = sec },
                            label = { Text("${sec}s", fontSize = 12.sp) }
                        )
                    }
                }
            }
        }

        AudioToolType.SPEED_CONTROL -> {
            val spd by viewModel.speedMultiplier.collectAsState()
            Column {
                Text("Playback Tempo: ${spd}x", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { s ->
                        FilterChip(
                            selected = spd == s,
                            onClick = { viewModel.speedMultiplier.value = s },
                            label = { Text("${s}x", fontSize = 12.sp) }
                        )
                    }
                }
            }
        }

        AudioToolType.VOLUME_CHANGE -> {
            val vol by viewModel.volumeMultiplier.collectAsState()
            Column {
                Text("Volume Boost: ${(vol * 100).toInt()}%", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Slider(
                    value = vol,
                    onValueChange = { viewModel.volumeMultiplier.value = it },
                    valueRange = 0.2f..3.0f
                )
            }
        }

        AudioToolType.FADE -> {
            val fIn by viewModel.fadeInSec.collectAsState()
            val fOut by viewModel.fadeOutSec.collectAsState()
            Column {
                Text("Fade In: ${fIn}s | Fade Out: ${fOut}s", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Slider(value = fIn, onValueChange = { viewModel.fadeInSec.value = it }, valueRange = 0.5f..5.0f)
                Slider(value = fOut, onValueChange = { viewModel.fadeOutSec.value = it }, valueRange = 0.5f..5.0f)
            }
        }

        AudioToolType.EQUALIZER -> {
            val preset by viewModel.equalizerPreset.collectAsState()
            val bass by viewModel.bassGainDb.collectAsState()
            val treble by viewModel.trebleGainDb.collectAsState()

            Column {
                Text("EQ Presets", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(EqualizerPreset.values()) { ep ->
                        FilterChip(
                            selected = preset == ep,
                            onClick = { viewModel.equalizerPreset.value = ep },
                            label = { Text(ep.displayName.substringBefore(" ("), fontSize = 12.sp) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Bass Boost: +${bass.toInt()} dB", fontSize = 12.sp)
                Slider(value = bass, onValueChange = { viewModel.bassGainDb.value = it }, valueRange = 0f..12f)

                Text("Treble Boost: +${treble.toInt()} dB", fontSize = 12.sp)
                Slider(value = treble, onValueChange = { viewModel.trebleGainDb.value = it }, valueRange = 0f..12f)
            }
        }

        AudioToolType.NOISE_REDUCTION -> {
            val nf by viewModel.noiseFloorDb.collectAsState()
            Column {
                Text("Noise Sensitivity Floor: ${nf} dB", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Slider(
                    value = nf.toFloat(),
                    onValueChange = { viewModel.noiseFloorDb.value = it.toInt() },
                    valueRange = -45f..-15f
                )
            }
        }

        AudioToolType.SILENCE_REMOVER -> {
            val thresh by viewModel.silenceThresholdDb.collectAsState()
            Column {
                Text("Silence Detection Threshold: $thresh dB", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Slider(
                    value = thresh.toFloat().coerceIn(-65f, -20f),
                    onValueChange = { viewModel.silenceThresholdDb.value = it.toInt() },
                    valueRange = -65f..-20f
                )
            }
        }

        AudioToolType.CHANNEL_CONVERT -> {
            val toMono by viewModel.toMonoChannel.collectAsState()
            Column {
                Text("Target Channel Layout", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = toMono,
                        onClick = { viewModel.toMonoChannel.value = true },
                        label = { Text("Mono (1ch)", fontSize = 12.sp) }
                    )
                    FilterChip(
                        selected = !toMono,
                        onClick = { viewModel.toMonoChannel.value = false },
                        label = { Text("Stereo (2ch)", fontSize = 12.sp) }
                    )
                }
            }
        }

        AudioToolType.AUDIO_RECORDER -> {
            val isRec by viewModel.isRecording.collectAsState()
            val durSec by viewModel.recordingDurationSec.collectAsState()
            val ctx = LocalContext.current
            val recPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) {
                    viewModel.startRecording()
                } else {
                    Toast.makeText(ctx, "Microphone permission is required to record audio", Toast.LENGTH_SHORT).show()
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (isRec) "Recording: ${FormatUtils.formatDurationMs(durSec * 1000L)}" else "Microphone Ready",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(if (isRec) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                        .clickable {
                            if (isRec) {
                                viewModel.stopRecording()
                            } else {
                                val hasMic = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                if (hasMic) {
                                    viewModel.startRecording()
                                } else {
                                    recPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isRec) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(if (isRec) "Tap to Stop & Save" else "Tap to Record", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        AudioToolType.TEXT_TO_SPEECH -> {
            val text by viewModel.ttsInputText.collectAsState()
            Column {
                Text("Enter Text to Synthesize into Speech", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { viewModel.ttsInputText.value = it },
                    placeholder = { Text("Type any text or sentence...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                )
            }
        }

        AudioToolType.SPEECH_TO_TEXT -> {
            val text by viewModel.sttTranscribedText.collectAsState()
            val ctx = LocalContext.current
            Column {
                Text("Transcribed Speech", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = {},
                    readOnly = true,
                    placeholder = { Text("Spoken words will appear here...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                )
                if (text.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(onClick = {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Transcribed Speech", text))
                        Toast.makeText(ctx, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                    }) {
                        Text("Copy Transcribed Text")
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

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ID3 Metadata Tags", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                OutlinedTextField(value = t, onValueChange = { viewModel.tagTitle.value = it }, label = { Text("Track Title") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = ar, onValueChange = { viewModel.tagArtist.value = it }, label = { Text("Artist") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = al, onValueChange = { viewModel.tagAlbum.value = it }, label = { Text("Album") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = g, onValueChange = { viewModel.tagGenre.value = it }, label = { Text("Genre") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = y, onValueChange = { viewModel.tagYear.value = it }, label = { Text("Year") }, modifier = Modifier.weight(1f))
                }
            }
        }

        AudioToolType.ALBUM_ARTWORK -> {
            val artUri by viewModel.artworkUri.collectAsState()
            Column {
                Text("Album Artwork Image", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Button(onClick = onPickArtwork) {
                    Text(if (artUri != null) "Change Image" else "Choose Cover Image (JPG/PNG)")
                }
                artUri?.let {
                    Text("Selected: ${it.lastPathSegment ?: "artwork.jpg"}", fontSize = 12.sp)
                }
            }
        }

        AudioToolType.RINGTONE_MAKER -> {
            val startMs by viewModel.trimStartMs.collectAsState()
            val maxStartMs = ((meta?.durationMs ?: 60000L) - 30000L).coerceAtLeast(1000L).toFloat()
            val clampedStart = startMs.toFloat().coerceIn(0f, maxStartMs)
            Column {
                Text("Ringtone 30s Window (Starts at ${FormatUtils.formatDurationMs(clampedStart.toLong())})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Slider(
                    value = clampedStart,
                    onValueChange = { viewModel.trimStartMs.value = it.toLong() },
                    valueRange = 0f..maxStartMs
                )
            }
        }

        AudioToolType.VOLUME_ANALYZER -> {
            val stats by viewModel.volumeStats.collectAsState()
            stats?.let { s ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Audio Dynamic Loudness Statistics", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("• Mean Volume: ${s.meanVolumeDb} dB", fontSize = 13.sp)
                        Text("• Maximum Peak: ${s.maxVolumeDb} dB", fontSize = 13.sp)
                        Text("• Dynamic Range: ${s.dynamicRangeDb} dB", fontSize = 13.sp)
                    }
                }
            }
        }

        AudioToolType.AUDIO_COMPARISON -> {
            val uB by viewModel.secondAudioUri.collectAsState()
            val comp by viewModel.comparisonDetails.collectAsState()

            Column {
                Text("Compare Second Audio Track", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Button(onClick = onPickSecondAudio) {
                    Text(if (uB != null) "Change Second File" else "Pick Second Audio File")
                }
                uB?.let {
                    Text("Selected: ${it.lastPathSegment ?: "audio_2"}", fontSize = 12.sp)
                }

                comp?.let { c ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Comparison Findings", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("• Format match: ${c.isSameFormat} (${c.audioA.formatName} vs ${c.audioB.formatName})", fontSize = 12.sp)
                            Text("• Duration delta: ${c.durationDifferenceMs} ms", fontSize = 12.sp)
                            Text("• Size delta: ${FormatUtils.formatFileSize(c.sizeDifferenceBytes)}", fontSize = 12.sp)
                            Text("• Bitrate delta: ${c.bitrateDifferenceBps / 1000} kbps", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        AudioToolType.BASE64 -> {
            val b64In by viewModel.base64Input.collectAsState()
            val b64Out by viewModel.generatedBase64.collectAsState()
            val ctx = LocalContext.current
            Column {
                Text("Base64 Input (Decode to Audio) or leave blank to Encode selected file", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = b64In,
                    onValueChange = { viewModel.base64Input.value = it },
                    placeholder = { Text("Paste Base64 audio string to decode...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                )
                if (b64Out.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Encoded Base64 Output (${b64Out.length} chars)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = b64Out.take(300) + if (b64Out.length > 300) "..." else "",
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(onClick = {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Audio Base64", b64Out))
                        Toast.makeText(ctx, "Base64 copied to clipboard", Toast.LENGTH_SHORT).show()
                    }) {
                        Text("Copy Full Base64")
                    }
                }
            }
        }

        AudioToolType.DUPLICATE_FINDER -> {
            val groups by viewModel.duplicateGroups.collectAsState()
            if (groups.isNotEmpty()) {
                Column {
                    Text("Duplicate Groups (${groups.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    groups.forEachIndexed { idx, g ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Group ${idx + 1}: ${g.duplicateUris.size + 1} matching files", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                if (g.similarityReason.isNotBlank()) {
                                    Text(g.similarityReason, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("• ${g.primaryUri.lastPathSegment ?: g.primaryUri.toString()}", fontSize = 12.sp)
                                g.duplicateUris.forEach { dupUri ->
                                    Text("• ${dupUri.lastPathSegment ?: dupUri.toString()}", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            } else {
                Text("Select 2 or more audio files above, then tap Execute to scan for duplicates.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        AudioToolType.BATCH_STUDIO -> {
            val op by viewModel.batchOperation.collectAsState()
            val fmt by viewModel.targetFormat.collectAsState()
            val preset by viewModel.compressionPreset.collectAsState()
            val artist by viewModel.tagArtist.collectAsState()
            val album by viewModel.tagAlbum.collectAsState()

            Column {
                Text("Batch Audio Task Type", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BatchAudioOperation.values()) { bo ->
                        FilterChip(
                            selected = op == bo,
                            onClick = { viewModel.batchOperation.value = bo },
                            label = { Text(bo.displayName, fontSize = 12.sp) }
                        )
                    }
                }
                if (op == BatchAudioOperation.CONVERT) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Target Format", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SupportedAudioFormat.values().filter { it.isSupported }) { f ->
                            FilterChip(
                                selected = fmt == f,
                                onClick = { viewModel.targetFormat.value = f },
                                label = { Text(f.name, fontSize = 12.sp) }
                            )
                        }
                    }
                } else if (op == BatchAudioOperation.COMPRESS) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Compression Preset", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AudioCompressionPreset.values()) { p ->
                            FilterChip(
                                selected = preset == p,
                                onClick = { viewModel.compressionPreset.value = p },
                                label = { Text(p.name, fontSize = 12.sp) }
                            )
                        }
                    }
                } else if (op == BatchAudioOperation.EDIT_METADATA) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = artist,
                        onValueChange = { viewModel.tagArtist.value = it },
                        label = { Text("Batch Artist (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = album,
                        onValueChange = { viewModel.tagAlbum.value = it },
                        label = { Text("Batch Album (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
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

