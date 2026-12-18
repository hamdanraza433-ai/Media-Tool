package com.mediaflow.downloader.ui.video

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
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
import com.mediaflow.downloader.util.video.*

@Composable
fun VideoToolsScreen(
    modifier: Modifier = Modifier,
    launchToolKey: String? = null,
    onLaunchKeyConsumed: () -> Unit = {},
    viewModel: VideoToolsViewModel = viewModel()
) {
    val context = LocalContext.current
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val activeTool by viewModel.activeTool.collectAsState()
    val filteredTools by viewModel.filteredTools.collectAsState()
    val selectedVideoUri by viewModel.selectedVideoUri.collectAsState()
    val multiVideoUris by viewModel.multiVideoUris.collectAsState()
    val videoMetadata by viewModel.videoMetadata.collectAsState()
    val executionState by viewModel.executionState.collectAsState()
    val batchState by viewModel.batchState.collectAsState()

    var showToolWorkspace by remember { mutableStateOf(false) }

    LaunchedEffect(launchToolKey) {
        if (!launchToolKey.isNullOrBlank()) {
            val matched = VideoToolType.values().firstOrNull { it.name == launchToolKey }
            if (matched != null) {
                viewModel.selectTool(matched)
                showToolWorkspace = true
                onLaunchKeyConsumed()
            }
        }
    }

    val singleVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.setVideoUri(uri)
            showToolWorkspace = true
        }
    }

    val multiVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.setMultiVideoUris(uris)
            showToolWorkspace = true
        }
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        viewModel.setSubtitleUri(uri)
    }

    val subtitleTextPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.loadSubtitleTextFromUri(uri)
        }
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
                placeholder = { Text("Filter 22 video tools...", style = MaterialTheme.typography.bodySmall) },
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
                items = VideoToolCategory.values().mapIndexed { idx, cat -> StudioTabItem(idx, cat.title) },
                selectedId = VideoToolCategory.values().indexOf(selectedCategory),
                onSelect = { idx -> viewModel.selectCategory(VideoToolCategory.values()[idx]) }
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "${filteredTools.size} VIDEO UTILITIES",
                style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Compact 2-Column Workstation Index Grid
            val chunked = filteredTools.chunked(2)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                chunked.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { tool ->
                            VideoToolGridCell(
                                tool = tool,
                                onClick = {
                                    viewModel.selectTool(tool)
                                    showToolWorkspace = true
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            // Tool Workspace Top Navigation Bar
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
                        style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.primary)
                    )
                    Text(
                        text = activeTool.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                if (selectedVideoUri != null && activeTool != VideoToolType.MERGE && activeTool != VideoToolType.BATCH_STUDIO) {
                    OutlinedButton(
                        onClick = { singleVideoPicker.launch("video/*") },
                        shape = DesignTokens.radiusSm,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("Replace", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // Video Source / Player Stage
            if (activeTool == VideoToolType.SUBTITLE_CONVERT_SYNC) {
                // Subtitle converter works directly on text/.srt/.vtt
            } else if (activeTool == VideoToolType.MERGE || activeTool == VideoToolType.BATCH_STUDIO) {
                WorkstationPanel(contentPadding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SpecReadoutCell(
                            label = if (activeTool == VideoToolType.MERGE) "Clip Sequence" else "Batch Queue",
                            value = "${multiVideoUris.size} clips loaded"
                        )
                        Button(
                            onClick = { multiVideoPicker.launch("video/*") },
                            shape = DesignTokens.radiusSm,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text(if (multiVideoUris.isEmpty()) "Select Clips" else "Add / Change", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    if (multiVideoUris.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        multiVideoUris.forEachIndexed { idx, uri ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = DesignTokens.radiusXs,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = TabularTelemetryStyle.copy(fontSize = 10.5.sp, color = MaterialTheme.colorScheme.primary),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = uri.lastPathSegment ?: "clip_${idx + 1}",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (idx < multiVideoUris.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            }
                        }
                    }
                }
            } else if (selectedVideoUri == null) {
                WorkstationEmptyState(
                    icon = Icons.Default.VideoFile,
                    title = "No video loaded",
                    description = "Load an MP4, MKV, MOV, AVI, FLV, or 3GP video to configure ${activeTool.title}.",
                    actionLabel = "Select Video from Storage",
                    onAction = { singleVideoPicker.launch("video/*") }
                )
            } else {
                val uri = selectedVideoUri!!
                VideoPreviewPlayer(videoUri = uri)

                videoMetadata?.let { meta ->
                    Spacer(modifier = Modifier.height(8.dp))
                    WorkstationPanel(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        contentPadding = 10.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            SpecReadoutCell(label = "Video", value = "${meta.resolutionLabel} • ${meta.frameRate.toInt()}fps")
                            SpecReadoutCell(label = "Codec", value = meta.videoCodec)
                            SpecReadoutCell(label = "Duration", value = meta.durationFormatted)
                            SpecReadoutCell(label = "Size", value = meta.fileSizeFormatted, accent = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Dedicated Tool-Specific Control Panel
            VideoToolControls(
                tool = activeTool,
                viewModel = viewModel,
                onSubtitlePick = { subtitlePicker.launch("*/*") },
                onSubtitleTextPick = { subtitleTextPicker.launch("*/*") }
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Execute Action Row
            val isRunning = executionState is VideoExecutionState.Processing || batchState.isRunning
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isRunning) {
                    OutlinedButton(
                        onClick = {
                            if (activeTool == VideoToolType.BATCH_STUDIO) viewModel.cancelBatch()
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

                Button(
                    onClick = {
                        if (activeTool == VideoToolType.BATCH_STUDIO) viewModel.startBatchProcessing()
                        else viewModel.runActiveTool()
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

            Spacer(modifier = Modifier.height(12.dp))

            when (val state = executionState) {
                is VideoExecutionState.Processing -> {
                    WorkstationPanel(contentPadding = 12.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(state.stage, style = MaterialTheme.typography.titleSmall)
                            state.progress?.let { p ->
                                Text(
                                    text = "${p.percentage}%",
                                    style = TabularTelemetryStyle.copy(color = MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (state.progress != null) {
                            LinearProgressIndicator(
                                progress = { state.progress.percentage / 100f },
                                modifier = Modifier.fillMaxWidth().height(4.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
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

                is VideoExecutionState.Success -> {
                    WorkstationPanel(borderColor = MaterialTheme.colorScheme.primary, contentPadding = 12.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Export Complete", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary))
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(state.details, style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.height(10.dp))
                        state.outputUri?.let { outUri ->
                            val resolvedMime = context.contentResolver.getType(outUri)
                                ?: MediaStoreUtils.getMimeTypeForFileName(MediaStoreUtils.getFileNameFromUri(context, outUri))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { MediaStoreUtils.openMediaFile(context, outUri.toString(), resolvedMime) },
                                    shape = DesignTokens.radiusSm,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(if (state.multiOutputUris.size > 1) "Open First" else "Open")
                                }
                                OutlinedButton(
                                    onClick = { MediaStoreUtils.shareMediaFile(context, outUri.toString(), resolvedMime, activeTool.title) },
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

                is VideoExecutionState.Error -> {
                    WorkstationErrorBanner(
                        title = "Video Processing Failed",
                        message = state.message
                    )
                }

                VideoExecutionState.Idle -> {}
            }

            if (activeTool == VideoToolType.BATCH_STUDIO && (batchState.isRunning || batchState.tasks.isNotEmpty())) {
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
                                        BatchVideoTaskStatus.COMPLETED -> MaterialTheme.colorScheme.primary
                                        BatchVideoTaskStatus.FAILED -> MaterialTheme.colorScheme.error
                                        BatchVideoTaskStatus.PROCESSING -> MaterialTheme.colorScheme.secondary
                                        BatchVideoTaskStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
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
fun VideoPreviewPlayer(videoUri: Uri) {
    val context = LocalContext.current
    val exoPlayer = remember(videoUri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(videoUri))
            prepare()
            playWhenReady = false
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(DesignTokens.radiusMd)
            .border(DesignTokens.hairline, MaterialTheme.colorScheme.outlineVariant, DesignTokens.radiusMd)
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun VideoToolGridCell(
    tool: VideoToolType,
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
                    imageVector = resolveToolIcon(tool.iconName),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                if (tool.badge != null) {
                    Surface(
                        shape = DesignTokens.radiusXs,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = tool.badge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 8.5.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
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
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun VideoToolControls(
    tool: VideoToolType,
    viewModel: VideoToolsViewModel,
    onSubtitlePick: () -> Unit,
    onSubtitleTextPick: () -> Unit
) {
    val meta by viewModel.videoMetadata.collectAsState()

    when (tool) {
        VideoToolType.CONVERT -> {
            val format by viewModel.targetFormat.collectAsState()
            val codec by viewModel.videoCodec.collectAsState()
            val supportedFormats = remember { SupportedVideoFormat.values().filter { it.isSupported } }
            val supportedCodecs = remember { VideoCodec.values().filter { it.isSupported } }

            WorkstationPanel(contentPadding = 12.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SpecReadoutCell(label = "Source", value = meta?.videoCodec ?: "Not loaded")
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    SpecReadoutCell(label = "Target Container", value = "${format.extension.uppercase()} • ${codec.ffmpegName}", accent = MaterialTheme.colorScheme.primary)
                }
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(10.dp))

                Text("CONTAINER FORMAT", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(supportedFormats) { f ->
                        FilterChip(
                            selected = format == f,
                            onClick = { viewModel.targetFormat.value = f },
                            label = { Text(f.name, fontSize = 12.sp) },
                            shape = DesignTokens.radiusSm
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("ENCODER CODEC", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(supportedCodecs) { c ->
                        FilterChip(
                            selected = codec == c,
                            onClick = { viewModel.videoCodec.value = c },
                            label = { Text(c.displayName.substringBefore(" ("), fontSize = 12.sp) },
                            shape = DesignTokens.radiusSm
                        )
                    }
                }
            }
        }

        VideoToolType.COMPRESS -> {
            val preset by viewModel.compressionPreset.collectAsState()
            val customRes by viewModel.customResHeight.collectAsState()
            val estRatio = when (preset) {
                CompressionPreset.LOW -> 0.72f
                CompressionPreset.BALANCED -> 0.45f
                CompressionPreset.HIGH -> 0.28f
                CompressionPreset.MAXIMUM -> 0.16f
            }
            val origBytes = meta?.fileSizeBytes ?: 0L
            val estBytes = (origBytes * estRatio).toLong()

            WorkstationPanel(contentPadding = 12.dp) {
                // Before / After Comparison Matrix
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(DesignTokens.radiusSm)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SpecReadoutCell(
                        label = "Original Size",
                        value = if (origBytes > 0) FormatUtils.formatFileSize(origBytes) else "—"
                    )
                    SpecReadoutCell(
                        label = "Est. Output",
                        value = if (origBytes > 0) "~${FormatUtils.formatFileSize(estBytes)}" else "~${(estRatio * 100).toInt()}%",
                        accent = MaterialTheme.colorScheme.primary
                    )
                    SpecReadoutCell(
                        label = "Savings",
                        value = "${((1f - estRatio) * 100).toInt()}%",
                        accent = MaterialTheme.colorScheme.secondary
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("COMPRESSION TIER", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                Spacer(modifier = Modifier.height(6.dp))

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompressionPreset.values().forEach { p ->
                        val selected = preset == p
                        Surface(
                            shape = DesignTokens.radiusSm,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.background,
                            border = BorderStroke(
                                DesignTokens.hairline,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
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

                Spacer(modifier = Modifier.height(12.dp))
                Text("MAX OUTPUT RESOLUTION", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val resOptions = listOf(null to "Original", 1280 to "720p", 854 to "480p", 640 to "360p")
                    items(resOptions) { (dim, label) ->
                        FilterChip(
                            selected = customRes == dim,
                            onClick = { viewModel.customResHeight.value = dim },
                            label = { Text(label, fontSize = 12.sp) },
                            shape = DesignTokens.radiusSm
                        )
                    }
                }
            }
        }

        VideoToolType.TRIM_CUT -> {
            val startMs by viewModel.trimStartMs.collectAsState()
            val endMs by viewModel.trimEndMs.collectAsState()
            val rawMax = (meta?.durationMs ?: 60000L).coerceAtLeast(1000L)
            val safeStart = startMs.coerceIn(0L, rawMax - 500L)
            val safeEnd = endMs.coerceIn(safeStart + 500L, rawMax)
            val maxF = rawMax.toFloat()

            WorkstationPanel(contentPadding = 12.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SpecReadoutCell(label = "In Point", value = FormatUtils.formatDurationMs(safeStart), accent = MaterialTheme.colorScheme.primary)
                    SpecReadoutCell(label = "Clip Length", value = FormatUtils.formatDurationMs(safeEnd - safeStart))
                    SpecReadoutCell(label = "Out Point", value = FormatUtils.formatDurationMs(safeEnd), accent = MaterialTheme.colorScheme.secondary)
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Precision Timeline Scrubber Canvas Bar
                val primary = MaterialTheme.colorScheme.primary
                val secondary = MaterialTheme.colorScheme.secondary
                val trackBg = MaterialTheme.colorScheme.surfaceVariant
                val tickColor = MaterialTheme.colorScheme.outlineVariant

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(DesignTokens.radiusSm)
                        .background(trackBg)
                        .border(DesignTokens.hairline, MaterialTheme.colorScheme.outlineVariant, DesignTokens.radiusSm)
                ) {
                    // Time ticks along ruler
                    val ticks = 24
                    for (i in 0..ticks) {
                        val x = (i / ticks.toFloat()) * size.width
                        val tall = i % 4 == 0
                        drawLine(
                            color = tickColor,
                            start = Offset(x, 0f),
                            end = Offset(x, if (tall) 12.dp.toPx() else 6.dp.toPx()),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                    // Highlight selected segment
                    val startFrac = (safeStart / maxF).coerceIn(0f, 1f)
                    val endFrac = (safeEnd / maxF).coerceIn(0f, 1f)
                    val leftX = startFrac * size.width
                    val rightX = endFrac * size.width
                    drawRect(
                        color = primary.copy(alpha = 0.25f),
                        topLeft = Offset(leftX, 10.dp.toPx()),
                        size = Size((rightX - leftX).coerceAtLeast(4f), size.height - 10.dp.toPx())
                    )
                    // Start & End handles
                    drawRect(color = primary, topLeft = Offset(leftX, 0f), size = Size(3.dp.toPx(), size.height))
                    drawRect(color = secondary, topLeft = Offset((rightX - 3.dp.toPx()).coerceAtLeast(0f), 0f), size = Size(3.dp.toPx(), size.height))
                }

                Spacer(modifier = Modifier.height(6.dp))

                RangeSlider(
                    value = safeStart.toFloat()..safeEnd.toFloat(),
                    onValueChange = { r ->
                        val s = r.start.toLong().coerceIn(0L, rawMax - 500L)
                        val e = r.endInclusive.toLong().coerceIn(s + 500L, rawMax)
                        viewModel.trimStartMs.value = s
                        viewModel.trimEndMs.value = e
                    },
                    valueRange = 0f..maxF
                )

                // Precision Nudge Steppers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        NudgeBtn("-0.5s") {
                            viewModel.trimStartMs.value = (safeStart - 500L).coerceAtLeast(0L)
                        }
                        NudgeBtn("+0.5s") {
                            viewModel.trimStartMs.value = (safeStart + 500L).coerceAtMost(safeEnd - 500L)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        NudgeBtn("-0.5s") {
                            viewModel.trimEndMs.value = (safeEnd - 500L).coerceAtLeast(safeStart + 500L)
                        }
                        NudgeBtn("+0.5s") {
                            viewModel.trimEndMs.value = (safeEnd + 500L).coerceAtMost(rawMax)
                        }
                    }
                }
            }
        }

        VideoToolType.SPLIT -> {
            val segSec by viewModel.splitSegmentSeconds.collectAsState()
            val totalSec = ((meta?.durationMs ?: 0L) / 1000L).toInt()
            val estParts = if (totalSec > 0) ((totalSec + segSec - 1) / segSec) else 0
            WorkstationPanel(contentPadding = 12.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SpecReadoutCell(label = "Segment Size", value = "${segSec}s", accent = MaterialTheme.colorScheme.primary)
                    if (estParts > 0) {
                        SpecReadoutCell(label = "Output Parts", value = "$estParts clips")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60, 90).forEach { sec ->
                        FilterChip(
                            selected = segSec == sec,
                            onClick = { viewModel.splitSegmentSeconds.value = sec },
                            label = { Text("${sec}s", fontSize = 12.sp) },
                            shape = DesignTokens.radiusSm
                        )
                    }
                }
            }
        }

        VideoToolType.CROP -> {
            val crop by viewModel.cropPreset.collectAsState()
            WorkstationPanel(contentPadding = 12.dp) {
                Text("CROP FRAME PROPORTION", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .clip(DesignTokens.radiusSm)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .height(78.dp)
                            .aspectRatio(crop.aspectX.toFloat() / crop.aspectY.coerceAtLeast(1).toFloat())
                            .border(2.dp, MaterialTheme.colorScheme.primary, DesignTokens.radiusXs)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${crop.aspectX}:${crop.aspectY}", style = TabularTelemetryStyle.copy(color = MaterialTheme.colorScheme.primary))
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(VideoCropPreset.values()) { cp ->
                        FilterChip(
                            selected = crop == cp,
                            onClick = { viewModel.cropPreset.value = cp },
                            label = { Text(cp.label, fontSize = 12.sp) },
                            shape = DesignTokens.radiusSm
                        )
                    }
                }
            }
        }

        VideoToolType.ROTATE_FLIP -> {
            val rot by viewModel.rotateDegrees.collectAsState()
            val flipH by viewModel.flipHorizontal.collectAsState()
            val flipV by viewModel.flipVertical.collectAsState()
            WorkstationPanel(contentPadding = 12.dp) {
                SpecReadoutCell(
                    label = "Transform Matrix",
                    value = "${if (rot == 0) "0°" else "$rot°"} • Mirror H: ${if (flipH) "ON" else "OFF"} • V: ${if (flipV) "ON" else "OFF"}",
                    accent = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 90, 180, 270).forEach { deg ->
                        FilterChip(
                            selected = rot == deg,
                            onClick = { viewModel.rotateDegrees.value = deg },
                            label = { Text(if (deg == 0) "0°" else "$deg°", fontSize = 12.sp) },
                            shape = DesignTokens.radiusSm
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Flip Horizontally (Mirror)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = flipH, onCheckedChange = { viewModel.flipHorizontal.value = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Flip Vertically (Invert)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = flipV, onCheckedChange = { viewModel.flipVertical.value = it })
                }
            }
        }

        VideoToolType.SPEED_CONTROL -> {
            val speed by viewModel.speedPreset.collectAsState()
            val origMs = meta?.durationMs ?: 0L
            val newDurMs = if (origMs > 0) (origMs / speed.multiplier).toLong() else 0L
            WorkstationPanel(contentPadding = 12.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SpecReadoutCell(label = "Multiplier", value = "${speed.multiplier}x", accent = MaterialTheme.colorScheme.primary)
                    if (newDurMs > 0) {
                        SpecReadoutCell(label = "New Duration", value = FormatUtils.formatDurationMs(newDurMs), accent = MaterialTheme.colorScheme.secondary)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(VideoSpeedPreset.values()) { sp ->
                        FilterChip(
                            selected = speed == sp,
                            onClick = { viewModel.speedPreset.value = sp },
                            label = { Text(sp.label.substringBefore(" ("), fontSize = 12.sp) },
                            shape = DesignTokens.radiusSm
                        )
                    }
                }
            }
        }

        VideoToolType.FPS_ASPECT -> {
            val aspect by viewModel.aspectPreset.collectAsState()
            val fps by viewModel.selectedFps.collectAsState()
            WorkstationPanel(contentPadding = 12.dp) {
                Text("TARGET FRAME RATE (FPS)", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(null to "Original", 24 to "24 fps", 30 to "30 fps", 60 to "60 fps").forEach { (f, lbl) ->
                        FilterChip(
                            selected = fps == f,
                            onClick = { viewModel.selectedFps.value = f },
                            label = { Text(lbl, fontSize = 12.sp) },
                            shape = DesignTokens.radiusSm
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("TARGET ASPECT RATIO", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(VideoAspectPreset.values()) { asp ->
                        FilterChip(
                            selected = aspect == asp,
                            onClick = { viewModel.aspectPreset.value = asp },
                            label = { Text(asp.label, fontSize = 12.sp) },
                            shape = DesignTokens.radiusSm
                        )
                    }
                }
            }
        }

        VideoToolType.EXTRACT_AUDIO -> {
            val aFormat by viewModel.audioFormat.collectAsState()
            WorkstationPanel(contentPadding = 12.dp) {
                SpecReadoutCell(label = "Output Audio Container", value = aFormat.displayName, accent = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AudioExtractionFormat.values()) { af ->
                        FilterChip(
                            selected = aFormat == af,
                            onClick = { viewModel.audioFormat.value = af },
                            label = { Text(af.displayName.substringBefore(" "), fontSize = 12.sp) },
                            shape = DesignTokens.radiusSm
                        )
                    }
                }
            }
        }

        VideoToolType.VIDEO_TO_GIF, VideoToolType.VIDEO_TO_WEBP -> {
            val startMs by viewModel.gifStartMs.collectAsState()
            val fps by viewModel.gifFps.collectAsState()
            val width by viewModel.gifScaleWidth.collectAsState()
            val durMs by viewModel.gifDurationMs.collectAsState()
            val maxStartMs = (meta?.durationMs ?: 30000L).coerceAtLeast(1000L).toFloat()

            WorkstationPanel(contentPadding = 12.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SpecReadoutCell(label = "Start", value = FormatUtils.formatDurationMs(startMs))
                    SpecReadoutCell(label = "Length", value = "${durMs / 1000}s", accent = MaterialTheme.colorScheme.primary)
                    SpecReadoutCell(label = "Canvas", value = "${width}px @ ${fps}fps")
                }
                Spacer(modifier = Modifier.height(8.dp))
                Slider(
                    value = startMs.toFloat().coerceIn(0f, maxStartMs),
                    onValueChange = { viewModel.gifStartMs.value = it.toLong() },
                    valueRange = 0f..maxStartMs
                )
                Slider(
                    value = (durMs / 1000).toFloat().coerceIn(1f, 15f),
                    onValueChange = { viewModel.gifDurationMs.value = (it.toLong() * 1000L).coerceIn(1000L, 15000L) },
                    valueRange = 1f..15f
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(10, 15, 20).forEach { f ->
                        FilterChip(selected = fps == f, onClick = { viewModel.gifFps.value = f }, label = { Text("${f}fps", fontSize = 11.5.sp) }, shape = DesignTokens.radiusSm)
                    }
                    listOf(320, 480, 640).forEach { w ->
                        FilterChip(selected = width == w, onClick = { viewModel.gifScaleWidth.value = w }, label = { Text("${w}px", fontSize = 11.5.sp) }, shape = DesignTokens.radiusSm)
                    }
                }
            }
        }

        VideoToolType.FRAME_EXTRACTOR -> {
            val tsMs by viewModel.frameTimestampMs.collectAsState()
            val intervalMode by viewModel.frameIntervalMode.collectAsState()
            val intervalSec by viewModel.frameIntervalSeconds.collectAsState()
            val maxMs = (meta?.durationMs ?: 60000L).coerceAtLeast(1000L).toFloat()

            WorkstationPanel(contentPadding = 12.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (intervalMode) "Interval Sequence Capture" else "Single Frame Snapshot", style = MaterialTheme.typography.titleSmall)
                    Switch(checked = intervalMode, onCheckedChange = { viewModel.frameIntervalMode.value = it })
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (intervalMode) {
                    SpecReadoutCell(label = "Capture Every", value = "${intervalSec}s", accent = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 5, 10, 15).forEach { sec ->
                            FilterChip(selected = intervalSec == sec, onClick = { viewModel.frameIntervalSeconds.value = sec }, label = { Text("${sec}s") }, shape = DesignTokens.radiusSm)
                        }
                    }
                } else {
                    SpecReadoutCell(label = "Target Timecode", value = FormatUtils.formatDurationMs(tsMs), accent = MaterialTheme.colorScheme.primary)
                    Slider(
                        value = tsMs.toFloat().coerceIn(0f, maxMs),
                        onValueChange = { viewModel.frameTimestampMs.value = it.toLong() },
                        valueRange = 0f..maxMs
                    )
                }
            }
        }

        VideoToolType.CONTACT_SHEET -> {
            val cols by viewModel.contactSheetCols.collectAsState()
            val rows by viewModel.contactSheetRows.collectAsState()
            WorkstationPanel(contentPadding = 12.dp) {
                SpecReadoutCell(label = "Storyboard Matrix", value = "${cols} × ${rows} (${cols * rows} tiles)", accent = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3 to 3, 4 to 3, 4 to 4).forEach { (c, r) ->
                        FilterChip(
                            selected = cols == c && rows == r,
                            onClick = {
                                viewModel.contactSheetCols.value = c
                                viewModel.contactSheetRows.value = r
                            },
                            label = { Text("${c}×${r}", fontSize = 12.sp) },
                            shape = DesignTokens.radiusSm
                        )
                    }
                }
            }
        }

        VideoToolType.SUBTITLE_EXTRACT -> {
            val asVtt by viewModel.extractSubAsVtt.collectAsState()
            WorkstationPanel(contentPadding = 12.dp) {
                Text("SUBTITLE EXPORT FORMAT", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !asVtt, onClick = { viewModel.extractSubAsVtt.value = false }, label = { Text(".SRT (SubRip)") }, shape = DesignTokens.radiusSm)
                    FilterChip(selected = asVtt, onClick = { viewModel.extractSubAsVtt.value = true }, label = { Text(".VTT (WebVTT)") }, shape = DesignTokens.radiusSm)
                }
            }
        }

        VideoToolType.SUBTITLE_EMBED -> {
            val subUri by viewModel.subtitleUri.collectAsState()
            val hardcode by viewModel.hardcodeSubtitles.collectAsState()
            WorkstationPanel(contentPadding = 12.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SpecReadoutCell(label = "Subtitle Track", value = subUri?.lastPathSegment ?: "None selected")
                    OutlinedButton(onClick = onSubtitlePick, shape = DesignTokens.radiusSm) {
                        Text(if (subUri != null) "Change" else "Pick .srt/.vtt", fontSize = 12.sp)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Burn Subtitles into Video", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                        Text(
                            text = if (hardcode) "Hardcoded onto frames" else "Soft muxed toggleable track",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        )
                    }
                    Switch(checked = hardcode, onCheckedChange = { viewModel.hardcodeSubtitles.value = it })
                }
            }
        }

        VideoToolType.SUBTITLE_CONVERT_SYNC -> {
            val subText by viewModel.subtitleText.collectAsState()
            val offset by viewModel.subtitleOffsetMs.collectAsState()
            WorkstationPanel(contentPadding = 12.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SpecReadoutCell(label = "Time Shift Offset", value = "${if (offset > 0) "+" else ""}${offset} ms", accent = MaterialTheme.colorScheme.primary)
                    OutlinedButton(onClick = onSubtitleTextPick, shape = DesignTokens.radiusSm) {
                        Text("Load File", fontSize = 12.sp)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(-1000L, -500L, 0L, 500L, 1000L)) { off ->
                        FilterChip(
                            selected = offset == off,
                            onClick = { viewModel.subtitleOffsetMs.value = off },
                            label = { Text("${if (off > 0) "+" else ""}${off}ms", fontSize = 11.5.sp) },
                            shape = DesignTokens.radiusSm
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = subText,
                    onValueChange = { viewModel.subtitleText.value = it },
                    label = { Text("SRT / VTT Script") },
                    textStyle = MonoCodeStyle,
                    shape = DesignTokens.radiusSm,
                    modifier = Modifier.fillMaxWidth().height(136.dp)
                )
            }
        }

        VideoToolType.BATCH_STUDIO -> {
            val op by viewModel.batchOperation.collectAsState()
            val format by viewModel.targetFormat.collectAsState()
            val preset by viewModel.compressionPreset.collectAsState()
            val aFormat by viewModel.audioFormat.collectAsState()
            WorkstationPanel(contentPadding = 12.dp) {
                Text("BATCH PIPELINE ACTION", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BatchVideoOperation.values()) { bo ->
                        FilterChip(selected = op == bo, onClick = { viewModel.batchOperation.value = bo }, label = { Text(bo.displayName, fontSize = 12.sp) }, shape = DesignTokens.radiusSm)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                when (op) {
                    BatchVideoOperation.CONVERT -> LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SupportedVideoFormat.values().filter { it.isSupported }) { f ->
                            FilterChip(selected = format == f, onClick = { viewModel.targetFormat.value = f }, label = { Text(f.name) }, shape = DesignTokens.radiusSm)
                        }
                    }
                    BatchVideoOperation.COMPRESS -> LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(CompressionPreset.values()) { p ->
                            FilterChip(selected = preset == p, onClick = { viewModel.compressionPreset.value = p }, label = { Text(p.name) }, shape = DesignTokens.radiusSm)
                        }
                    }
                    BatchVideoOperation.EXTRACT_AUDIO -> LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AudioExtractionFormat.values()) { af ->
                            FilterChip(selected = aFormat == af, onClick = { viewModel.audioFormat.value = af }, label = { Text(af.name) }, shape = DesignTokens.radiusSm)
                        }
                    }
                    BatchVideoOperation.GENERATE_THUMBNAILS -> {}
                }
            }
        }

        VideoToolType.METADATA_INSPECTOR -> {
            meta?.let { m ->
                WorkstationPanel(contentPadding = 12.dp) {
                    Text("STREAM TELEMETRY", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.primary))
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SpecReadoutCell(label = "Dimensions", value = "${m.displayWidth}×${m.displayHeight}", modifier = Modifier.weight(1f))
                        SpecReadoutCell(label = "Frame Rate", value = "${m.frameRate} fps", modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SpecReadoutCell(label = "Video Codec", value = m.videoCodec, modifier = Modifier.weight(1f))
                        SpecReadoutCell(label = "Bitrate", value = "${m.videoBitrateBps / 1000} kbps", modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SpecReadoutCell(label = "Audio", value = "${m.audioCodec} • ${m.audioChannels}ch", modifier = Modifier.weight(1f))
                        SpecReadoutCell(label = "Subtitles", value = "${m.subtitleTracksCount} track(s)", modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        else -> {}
    }
}

@Composable
private fun NudgeBtn(label: String, onClick: () -> Unit) {
    Surface(
        shape = DesignTokens.radiusXs,
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(DesignTokens.hairline, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .clip(DesignTokens.radiusXs)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = TabularTelemetryStyle.copy(fontSize = 11.sp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private fun resolveToolIcon(name: String): ImageVector = when (name) {
    "Transform" -> Icons.Default.Transform
    "Compress" -> Icons.Default.Compress
    "ContentCut" -> Icons.Default.ContentCut
    "CallMerge" -> Icons.AutoMirrored.Filled.CallMerge
    "CallSplit" -> Icons.AutoMirrored.Filled.CallSplit
    "Crop" -> Icons.Default.Crop
    "RotateRight" -> Icons.AutoMirrored.Filled.RotateRight
    "FastRewind" -> Icons.Default.FastRewind
    "Speed" -> Icons.Default.Speed
    "AspectRatio" -> Icons.Default.AspectRatio
    "AutoFixHigh" -> Icons.Default.AutoFixHigh
    "Audiotrack" -> Icons.Default.Audiotrack
    "VolumeOff" -> Icons.AutoMirrored.Filled.VolumeOff
    "Gif" -> Icons.Default.Gif
    "Animation" -> Icons.Default.Animation
    "PhotoCamera" -> Icons.Default.PhotoCamera
    "GridOn" -> Icons.Default.GridOn
    "Subtitles" -> Icons.Default.Subtitles
    "ClosedCaption" -> Icons.Default.ClosedCaption
    "Sync" -> Icons.Default.Sync
    "DynamicFeed" -> Icons.Default.DynamicFeed
    else -> Icons.Default.Videocam
}
