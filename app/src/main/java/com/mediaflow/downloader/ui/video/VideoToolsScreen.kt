package com.mediaflow.downloader.ui.video

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.mediaflow.downloader.util.FormatUtils
import com.mediaflow.downloader.util.MediaStoreUtils
import com.mediaflow.downloader.util.video.*

@Composable
fun VideoToolsScreen(
    modifier: Modifier = Modifier,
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

    // Video Pickers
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
                        imageVector = Icons.Default.Videocam,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column {
                    Text(
                        text = "Video Tools Suite",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    )
                    Text(
                        text = "Professional conversion, compression, editing & extraction",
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
                placeholder = { Text("Search 22+ video tools (crop, compress, gif...)") },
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

            // Categories horizontal scroll
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(VideoToolCategory.values()) { category ->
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

            // Tools Grid List
            Text(
                text = "${filteredTools.size} Tools Available",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            )

            Spacer(modifier = Modifier.height(10.dp))

            filteredTools.forEach { tool ->
                VideoToolDirectoryCard(
                    tool = tool,
                    onClick = {
                        viewModel.selectTool(tool)
                        showToolWorkspace = true
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
        } else {
            // Workspace view for active tool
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

                if (selectedVideoUri != null) {
                    TextButton(onClick = { viewModel.setVideoUri(null) }) {
                        Text("Change Video", fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Video Selector Card / ExoPlayer Preview
            if (activeTool == VideoToolType.SUBTITLE_CONVERT_SYNC) {
                // Standalone subtitle converter/sync does not require a video file
            } else if (selectedVideoUri == null && activeTool != VideoToolType.BATCH_STUDIO && activeTool != VideoToolType.MERGE) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { singleVideoPicker.launch("video/*") },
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
                                imageVector = Icons.Default.VideoFile,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Select a Video to Begin",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Supports MP4, MKV, MOV, WEBM, AVI, 3GP, FLV",
                            style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(onClick = { singleVideoPicker.launch("video/*") }) {
                            Text("Browse Storage")
                        }
                    }
                }
            } else if (activeTool == VideoToolType.MERGE || activeTool == VideoToolType.BATCH_STUDIO) {
                // Multi video selector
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
                                text = "Selected Videos (${multiVideoUris.size})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )

                            Button(
                                onClick = { multiVideoPicker.launch("video/*") },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(if (multiVideoUris.isEmpty()) "Select Videos" else "Add / Change")
                            }
                        }

                        if (multiVideoUris.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            multiVideoUris.forEachIndexed { idx, u ->
                                Text(
                                    text = "${idx + 1}. ${u.lastPathSegment ?: "video_$idx"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else {
                // Embedded Video Player Preview
                val uri = selectedVideoUri!!
                VideoPreviewPlayer(videoUri = uri)

                Spacer(modifier = Modifier.height(10.dp))

                // Metadata details pill
                videoMetadata?.let { meta ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(meta.resolutionLabel, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("${meta.frameRate.toInt()} fps • ${meta.videoCodec}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(meta.durationFormatted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(meta.fileSizeFormatted, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Tool Parameters and Actions
            VideoToolControls(
                tool = activeTool,
                viewModel = viewModel,
                onSubtitlePick = { subtitlePicker.launch("*/*") },
                onSubtitleTextPick = { subtitleTextPicker.launch("*/*") }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Run Tool Button
            val isRunning = executionState is VideoExecutionState.Processing || batchState.isRunning
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isRunning) {
                    OutlinedButton(
                        onClick = {
                            if (activeTool == VideoToolType.BATCH_STUDIO) viewModel.cancelBatch()
                            else viewModel.cancelExecution()
                        },
                        modifier = Modifier.weight(1f),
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
                    modifier = Modifier.weight(2f),
                    enabled = !isRunning
                ) {
                    Text(if (isRunning) "Processing..." else "Execute ${activeTool.title}")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Execution Feedback Card
            when (val state = executionState) {
                is VideoExecutionState.Processing -> {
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

                is VideoExecutionState.Success -> {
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

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.outputUri?.let { outUri ->
                                    val resolvedMime = context.contentResolver.getType(outUri)
                                        ?: MediaStoreUtils.getMimeTypeForFileName(
                                            MediaStoreUtils.getFileNameFromUri(context, outUri)
                                        )
                                    Button(
                                        onClick = {
                                            MediaStoreUtils.openMediaFile(
                                                context = context,
                                                uriString = outUri.toString(),
                                                mimeType = resolvedMime
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (state.multiOutputUris.size > 1) "Open First" else "Open")
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            MediaStoreUtils.shareMediaFile(
                                                context = context,
                                                uriString = outUri.toString(),
                                                mimeType = resolvedMime,
                                                title = activeTool.title
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Share")
                                    }
                                }
                            }
                            if (state.multiOutputUris.size > 1) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "${state.multiOutputUris.size} files saved to ${MediaStoreUtils.getStorageDisplayPath(context)}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is VideoExecutionState.Error -> {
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

                VideoExecutionState.Idle -> {}
            }

            // Batch State if active
            if (activeTool == VideoToolType.BATCH_STUDIO && (batchState.isRunning || batchState.tasks.isNotEmpty())) {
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
                                    BatchVideoTaskStatus.COMPLETED -> MaterialTheme.colorScheme.primary
                                    BatchVideoTaskStatus.FAILED -> MaterialTheme.colorScheme.error
                                    BatchVideoTaskStatus.PROCESSING -> MaterialTheme.colorScheme.tertiary
                                    BatchVideoTaskStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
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
        onDispose {
            exoPlayer.release()
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = Color.Black)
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
fun VideoToolDirectoryCard(
    tool: VideoToolType,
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
                    imageVector = resolveToolIcon(tool.iconName),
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
            Column {
                Text("Target Format", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(supportedFormats) { f ->
                        FilterChip(
                            selected = format == f,
                            onClick = { viewModel.targetFormat.value = f },
                            label = { Text(f.name, fontSize = 12.sp) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("Video Codec", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(supportedCodecs) { c ->
                        FilterChip(
                            selected = codec == c,
                            onClick = { viewModel.videoCodec.value = c },
                            label = { Text(c.displayName.substringBefore(" ("), fontSize = 12.sp) }
                        )
                    }
                }
            }
        }

        VideoToolType.COMPRESS -> {
            val preset by viewModel.compressionPreset.collectAsState()
            val customRes by viewModel.customResHeight.collectAsState()
            Column {
                Text("Compression Level", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                CompressionPreset.values().forEach { p ->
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
                Spacer(modifier = Modifier.height(8.dp))
                Text("Max Resolution (Optional)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val resOptions = listOf(null to "Auto", 1280 to "720p", 854 to "480p", 640 to "360p")
                    items(resOptions) { (dim, label) ->
                        FilterChip(
                            selected = customRes == dim,
                            onClick = { viewModel.customResHeight.value = dim },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }
            }
        }

        VideoToolType.TRIM_CUT -> {
            val startMs by viewModel.trimStartMs.collectAsState()
            val endMs by viewModel.trimEndMs.collectAsState()
            val maxMs = (meta?.durationMs ?: 60000L).coerceAtLeast(1000L).toFloat()
            val safeStart = startMs.coerceIn(0L, maxMs.toLong() - 500L).toFloat()
            val safeEnd = endMs.coerceIn(safeStart.toLong() + 500L, maxMs.toLong()).toFloat()

            Column {
                Text("Trim Boundaries", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Start: ${FormatUtils.formatDurationMs(safeStart.toLong())}", fontSize = 12.sp)
                    Text("End: ${FormatUtils.formatDurationMs(safeEnd.toLong())}", fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Slider(
                    value = safeStart,
                    onValueChange = { viewModel.trimStartMs.value = it.toLong().coerceAtMost(safeEnd.toLong() - 500L).coerceAtLeast(0L) },
                    valueRange = 0f..maxMs
                )
                Slider(
                    value = safeEnd,
                    onValueChange = { viewModel.trimEndMs.value = it.toLong().coerceAtLeast(safeStart.toLong() + 500L) },
                    valueRange = 0f..maxMs
                )
            }
        }

        VideoToolType.SPLIT -> {
            val segSec by viewModel.splitSegmentSeconds.collectAsState()
            Column {
                Text("Split Clip Length: ${segSec}s", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60, 90).forEach { sec ->
                        FilterChip(
                            selected = segSec == sec,
                            onClick = { viewModel.splitSegmentSeconds.value = sec },
                            label = { Text("${sec}s", fontSize = 12.sp) }
                        )
                    }
                }
            }
        }

        VideoToolType.CROP -> {
            val crop by viewModel.cropPreset.collectAsState()
            Column {
                Text("Crop Aspect Ratio (Centered)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(VideoCropPreset.values()) { cp ->
                        FilterChip(
                            selected = crop == cp,
                            onClick = { viewModel.cropPreset.value = cp },
                            label = { Text(cp.label, fontSize = 12.sp) }
                        )
                    }
                }
            }
        }

        VideoToolType.ROTATE_FLIP -> {
            val rot by viewModel.rotateDegrees.collectAsState()
            val flipH by viewModel.flipHorizontal.collectAsState()
            val flipV by viewModel.flipVertical.collectAsState()
            Column {
                Text("Rotation Angle", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 90, 180, 270).forEach { deg ->
                        FilterChip(
                            selected = rot == deg,
                            onClick = { viewModel.rotateDegrees.value = deg },
                            label = { Text(if (deg == 0) "None" else "$deg°", fontSize = 12.sp) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = flipH, onCheckedChange = { viewModel.flipHorizontal.value = it })
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Flip Horizontally (Mirror)", fontSize = 13.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = flipV, onCheckedChange = { viewModel.flipVertical.value = it })
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Flip Vertically (Upside Down)", fontSize = 13.sp)
                }
            }
        }

        VideoToolType.SPEED_CONTROL -> {
            val speed by viewModel.speedPreset.collectAsState()
            Column {
                Text("Playback Speed", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(VideoSpeedPreset.values()) { sp ->
                        FilterChip(
                            selected = speed == sp,
                            onClick = { viewModel.speedPreset.value = sp },
                            label = { Text(sp.label.substringBefore(" ("), fontSize = 12.sp) }
                        )
                    }
                }
            }
        }

        VideoToolType.FPS_ASPECT -> {
            val aspect by viewModel.aspectPreset.collectAsState()
            val fps by viewModel.selectedFps.collectAsState()
            Column {
                Text("Target Frame Rate (FPS)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(null to "Original", 24 to "24 fps", 30 to "30 fps", 60 to "60 fps").forEach { (f, lbl) ->
                        FilterChip(
                            selected = fps == f,
                            onClick = { viewModel.selectedFps.value = f },
                            label = { Text(lbl, fontSize = 12.sp) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("Target Aspect Ratio", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(VideoAspectPreset.values()) { asp ->
                        FilterChip(
                            selected = aspect == asp,
                            onClick = { viewModel.aspectPreset.value = asp },
                            label = { Text(asp.label, fontSize = 12.sp) }
                        )
                    }
                }
            }
        }

        VideoToolType.EXTRACT_AUDIO -> {
            val aFormat by viewModel.audioFormat.collectAsState()
            Column {
                Text("Audio Format", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AudioExtractionFormat.values()) { af ->
                        FilterChip(
                            selected = aFormat == af,
                            onClick = { viewModel.audioFormat.value = af },
                            label = { Text(af.displayName.substringBefore(" "), fontSize = 12.sp) }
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

            Column {
                Text("Animation Settings", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Start Time: ${FormatUtils.formatDurationMs(startMs)}", fontSize = 12.sp)
                Slider(
                    value = startMs.toFloat().coerceIn(0f, maxStartMs),
                    onValueChange = { viewModel.gifStartMs.value = it.toLong() },
                    valueRange = 0f..maxStartMs
                )
                Text("Clip Duration: ${durMs / 1000}s", fontSize = 12.sp)
                Slider(
                    value = (durMs / 1000).toFloat().coerceIn(1f, 15f),
                    onValueChange = { viewModel.gifDurationMs.value = (it.toLong() * 1000L).coerceIn(1000L, 15000L) },
                    valueRange = 1f..15f
                )
                Text("Frame Rate", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(10, 15, 20).forEach { f ->
                        FilterChip(
                            selected = fps == f,
                            onClick = { viewModel.gifFps.value = f },
                            label = { Text("${f} fps", fontSize = 12.sp) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text("Output Width", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(320, 480, 640).forEach { w ->
                        FilterChip(
                            selected = width == w,
                            onClick = { viewModel.gifScaleWidth.value = w },
                            label = { Text("${w}px", fontSize = 12.sp) }
                        )
                    }
                }
            }
        }

        VideoToolType.FRAME_EXTRACTOR -> {
            val tsMs by viewModel.frameTimestampMs.collectAsState()
            val intervalMode by viewModel.frameIntervalMode.collectAsState()
            val intervalSec by viewModel.frameIntervalSeconds.collectAsState()
            val maxMs = (meta?.durationMs ?: 60000L).coerceAtLeast(1000L).toFloat()

            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = intervalMode, onCheckedChange = { viewModel.frameIntervalMode.value = it })
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(if (intervalMode) "Extract Multiple Interval Frames" else "Extract Single Frame at Timestamp", fontSize = 13.sp)
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (intervalMode) {
                    Text("Capture Every: ${intervalSec}s", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 5, 10, 15).forEach { sec ->
                            FilterChip(
                                selected = intervalSec == sec,
                                onClick = { viewModel.frameIntervalSeconds.value = sec },
                                label = { Text("${sec}s", fontSize = 12.sp) }
                            )
                        }
                    }
                } else {
                    Text("Timestamp: ${FormatUtils.formatDurationMs(tsMs)}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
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
            Column {
                Text("Storyboard Grid Layout", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3 to 3, 4 to 3, 4 to 4).forEach { (c, r) ->
                        FilterChip(
                            selected = cols == c && rows == r,
                            onClick = {
                                viewModel.contactSheetCols.value = c
                                viewModel.contactSheetRows.value = r
                            },
                            label = { Text("${c}x${r} (${c * r} frames)", fontSize = 12.sp) }
                        )
                    }
                }
            }
        }

        VideoToolType.SUBTITLE_EXTRACT -> {
            val asVtt by viewModel.extractSubAsVtt.collectAsState()
            Column {
                Text("Output Subtitle Format", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !asVtt,
                        onClick = { viewModel.extractSubAsVtt.value = false },
                        label = { Text(".SRT (SubRip)", fontSize = 12.sp) }
                    )
                    FilterChip(
                        selected = asVtt,
                        onClick = { viewModel.extractSubAsVtt.value = true },
                        label = { Text(".VTT (WebVTT)", fontSize = 12.sp) }
                    )
                }
            }
        }

        VideoToolType.SUBTITLE_EMBED -> {
            val subUri by viewModel.subtitleUri.collectAsState()
            val hardcode by viewModel.hardcodeSubtitles.collectAsState()
            Column {
                Text("Subtitle Track", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Button(onClick = onSubtitlePick) {
                    Text(if (subUri != null) "Change Subtitle File" else "Pick Subtitle (.srt/.vtt)")
                }
                subUri?.let {
                    Text("Selected: ${it.lastPathSegment ?: "subtitle.srt"}", fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = hardcode, onCheckedChange = { viewModel.hardcodeSubtitles.value = it })
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(if (hardcode) "Hardcode Burn (Permanent on video)" else "Soft Mux (Toggleable Track)", fontSize = 13.sp)
                }
            }
        }

        VideoToolType.SUBTITLE_CONVERT_SYNC -> {
            val subText by viewModel.subtitleText.collectAsState()
            val offset by viewModel.subtitleOffsetMs.collectAsState()
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Subtitle Sync Offset: ${offset}ms", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    TextButton(onClick = onSubtitleTextPick) {
                        Text("Load .srt/.vtt", fontSize = 12.sp)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(-1000L, -500L, 0L, 500L, 1000L)) { off ->
                        FilterChip(
                            selected = offset == off,
                            onClick = { viewModel.subtitleOffsetMs.value = off },
                            label = { Text("${if (off > 0) "+" else ""}${off}ms", fontSize = 12.sp) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = subText,
                    onValueChange = { viewModel.subtitleText.value = it },
                    label = { Text("SRT or VTT Content") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                )
            }
        }

        VideoToolType.BATCH_STUDIO -> {
            val op by viewModel.batchOperation.collectAsState()
            val format by viewModel.targetFormat.collectAsState()
            val preset by viewModel.compressionPreset.collectAsState()
            val aFormat by viewModel.audioFormat.collectAsState()
            Column {
                Text("Batch Task Type", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BatchVideoOperation.values()) { bo ->
                        FilterChip(
                            selected = op == bo,
                            onClick = { viewModel.batchOperation.value = bo },
                            label = { Text(bo.displayName, fontSize = 12.sp) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                when (op) {
                    BatchVideoOperation.CONVERT -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(SupportedVideoFormat.values().filter { it.isSupported }) { f ->
                                FilterChip(
                                    selected = format == f,
                                    onClick = { viewModel.targetFormat.value = f },
                                    label = { Text(f.name, fontSize = 12.sp) }
                                )
                            }
                        }
                    }
                    BatchVideoOperation.COMPRESS -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(CompressionPreset.values()) { p ->
                                FilterChip(
                                    selected = preset == p,
                                    onClick = { viewModel.compressionPreset.value = p },
                                    label = { Text(p.name, fontSize = 12.sp) }
                                )
                            }
                        }
                    }
                    BatchVideoOperation.EXTRACT_AUDIO -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(AudioExtractionFormat.values()) { af ->
                                FilterChip(
                                    selected = aFormat == af,
                                    onClick = { viewModel.audioFormat.value = af },
                                    label = { Text(af.name, fontSize = 12.sp) }
                                )
                            }
                        }
                    }
                    BatchVideoOperation.GENERATE_THUMBNAILS -> {}
                }
            }
        }

        VideoToolType.METADATA_INSPECTOR -> {
            meta?.let { m ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Detailed Video Stream Specs", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("• Resolution: ${m.displayWidth}x${m.displayHeight} (${m.resolutionLabel})", fontSize = 12.sp)
                        Text("• Frame Rate: ${m.frameRate} fps", fontSize = 12.sp)
                        Text("• Video Codec: ${m.videoCodec}", fontSize = 12.sp)
                        Text("• Audio Codec: ${m.audioCodec} (${m.audioChannels} ch, ${m.audioSampleRateHz} Hz)", fontSize = 12.sp)
                        Text("• Total Bitrate: ${m.videoBitrateBps / 1000} kbps", fontSize = 12.sp)
                        Text("• Subtitle Tracks: ${m.subtitleTracksCount} ${if (m.subtitleLanguages.isNotEmpty()) "(${m.subtitleLanguages.joinToString()})" else ""}", fontSize = 12.sp)
                    }
                }
            }
        }

        else -> {}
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

