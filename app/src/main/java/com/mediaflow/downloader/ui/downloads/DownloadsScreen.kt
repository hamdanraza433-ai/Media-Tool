package com.mediaflow.downloader.ui.downloads

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mediaflow.downloader.data.model.DownloadStatus
import com.mediaflow.downloader.theme.DesignTokens
import com.mediaflow.downloader.theme.TabularTelemetryStyle
import com.mediaflow.downloader.ui.components.DownloadItemCard
import com.mediaflow.downloader.ui.components.MediaPreviewCard
import com.mediaflow.downloader.ui.components.PlatformBadge
import com.mediaflow.downloader.ui.components.StudioTabItem
import com.mediaflow.downloader.ui.components.StudioTabStrip
import com.mediaflow.downloader.ui.components.WorkstationEmptyState
import com.mediaflow.downloader.ui.components.WorkstationErrorBanner
import com.mediaflow.downloader.ui.components.WorkstationPanel
import com.mediaflow.downloader.ui.components.WorkstationSectionHeader
import com.mediaflow.downloader.ui.home.AnalyzeUiState
import com.mediaflow.downloader.ui.home.HomeViewModel
import com.mediaflow.downloader.util.MediaStoreUtils

@Composable
fun DownloadsScreen(
    modifier: Modifier = Modifier,
    viewModel: DownloadsViewModel = viewModel(),
    homeViewModel: HomeViewModel? = null
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val downloads by viewModel.downloads.collectAsState()
    val activeProgress by viewModel.activeProgress.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showUrlBar by remember { mutableStateOf(false) }

    val activeItems = downloads.filter { item ->
        item.status == DownloadStatus.DOWNLOADING ||
            item.status == DownloadStatus.QUEUED ||
            item.status == DownloadStatus.PAUSED ||
            activeProgress.containsKey(item.id)
    }
    val pausedCount = activeItems.count { it.status == DownloadStatus.PAUSED }
    val completedItems = downloads.filter { item ->
        item.status == DownloadStatus.COMPLETED && !activeProgress.containsKey(item.id)
    }
    val failedItems = downloads.filter { item ->
        (item.status == DownloadStatus.FAILED || item.status == DownloadStatus.CANCELLED) && !activeProgress.containsKey(item.id)
    }

    val storageDest = remember { MediaStoreUtils.getStorageDisplayPath(context) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Workstation Header
        WorkstationSectionHeader(
            eyebrow = "Transfer Queue",
            title = "Download Manager",
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (homeViewModel != null) {
                        OutlinedButton(
                            onClick = { showUrlBar = !showUrlBar },
                            shape = DesignTokens.radiusSm,
                            border = BorderStroke(DesignTokens.hairline, MaterialTheme.colorScheme.outline),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(
                                imageVector = if (showUrlBar) Icons.Default.Close else Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (showUrlBar) "Close" else "New URL", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    if (completedItems.isNotEmpty() || failedItems.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(DesignTokens.radiusSm)
                                .border(DesignTokens.hairline, MaterialTheme.colorScheme.outlineVariant, DesignTokens.radiusSm)
                                .clickable { showClearDialog = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = "Clear History",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Compact Status & Destination Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${activeItems.size} queued • $pausedCount paused • ${completedItems.size} done",
                style = TabularTelemetryStyle.copy(
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = storageDest,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Collapsible New URL Panel
        if (homeViewModel != null) {
            val urlInput by homeViewModel.urlInput.collectAsState()
            val detectionResult by homeViewModel.detectionResult.collectAsState()
            val analyzeState by homeViewModel.analyzeState.collectAsState()

            AnimatedVisibility(
                visible = showUrlBar,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                WorkstationPanel(
                    modifier = Modifier.padding(bottom = 12.dp),
                    contentPadding = 12.dp
                ) {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { homeViewModel.onUrlChanged(it) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Paste link to queue...", style = MaterialTheme.typography.bodySmall) },
                        leadingIcon = { Icon(Icons.Default.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 4.dp)) {
                                if (urlInput.isNotEmpty()) {
                                    IconButton(onClick = { homeViewModel.onUrlChanged("") }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear", modifier = Modifier.size(15.dp))
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        val clip = clipboardManager.getText()?.text
                                        if (!clip.isNullOrBlank()) {
                                            homeViewModel.pasteFromClipboard(clip)
                                        } else {
                                            Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    shape = DesignTokens.radiusSm,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(12.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Paste", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        },
                        singleLine = true,
                        shape = DesignTokens.radiusSm,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    )

                    detectionResult?.let { det ->
                        Spacer(modifier = Modifier.height(6.dp))
                        PlatformBadge(platform = det.platform)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = { homeViewModel.analyzeUrl() },
                        enabled = urlInput.isNotBlank() && analyzeState !is AnalyzeUiState.Loading,
                        shape = DesignTokens.radiusSm,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(DesignTokens.compactControlHeight)
                    ) {
                        if (analyzeState is AnalyzeUiState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Analyzing...", style = MaterialTheme.typography.labelLarge)
                        } else {
                            Text("Analyze & Add to Queue", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    when (val st = analyzeState) {
                        is AnalyzeUiState.Success -> {
                            Spacer(modifier = Modifier.height(10.dp))
                            MediaPreviewCard(
                                mediaInfo = st.mediaInfo,
                                existingDownload = st.existingDownload,
                                onDownloadClick = { format ->
                                    homeViewModel.downloadFormat(st.mediaInfo, format)
                                    showUrlBar = false
                                    selectedTab = 0
                                    Toast.makeText(context, "Added to queue", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                        is AnalyzeUiState.Error -> {
                            Spacer(modifier = Modifier.height(10.dp))
                            WorkstationErrorBanner(
                                title = "Unable to extract link",
                                message = st.message,
                                actionLabel = "Retry",
                                onRetry = { homeViewModel.analyzeUrl() }
                            )
                        }
                        else -> {}
                    }
                }
            }
        }

        // Queue Filter Strip
        StudioTabStrip(
            items = listOf(
                StudioTabItem(0, "Active", badge = activeItems.size.toString()),
                StudioTabItem(1, "Completed", badge = completedItems.size.toString()),
                StudioTabItem(2, "Failed", badge = failedItems.size.toString())
            ),
            selectedId = selectedTab,
            onSelect = { selectedTab = it }
        )

        Spacer(modifier = Modifier.height(12.dp))

        when (selectedTab) {
            0 -> {
                if (activeItems.isEmpty()) {
                    WorkstationEmptyState(
                        icon = Icons.Default.CloudDownload,
                        title = "Queue is clear",
                        description = "Paste a URL on Home or tap + New URL above to track active speed, size, and pause/resume transfers.",
                        actionLabel = if (homeViewModel != null) "Add Download URL" else null,
                        onAction = if (homeViewModel != null) { { showUrlBar = true } } else null
                    )
                } else {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val hasDownloading = activeItems.any { it.status == DownloadStatus.DOWNLOADING || activeProgress.containsKey(it.id) }
                            val hasPaused = activeItems.any { it.status == DownloadStatus.PAUSED }

                            if (hasDownloading) {
                                OutlinedButton(
                                    onClick = { viewModel.pauseAll() },
                                    shape = DesignTokens.radiusSm,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Icon(Icons.Default.Pause, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Pause All", style = MaterialTheme.typography.labelSmall)
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                            }

                            if (hasPaused) {
                                OutlinedButton(
                                    onClick = { viewModel.resumeAll() },
                                    shape = DesignTokens.radiusSm,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Resume All", style = MaterialTheme.typography.labelSmall)
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                            }

                            OutlinedButton(
                                onClick = { viewModel.cancelAll() },
                                shape = DesignTokens.radiusSm,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Cancel All", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(activeItems, key = { it.id }) { item ->
                                val live = activeProgress[item.id]
                                DownloadItemCard(
                                    item = item,
                                    liveProgress = live,
                                    onOpenClick = {
                                        item.localUri?.let { uri ->
                                            MediaStoreUtils.openMediaFile(
                                                context,
                                                uri,
                                                MediaStoreUtils.getMimeTypeForFileName(item.fileName)
                                            )
                                        }
                                    },
                                    onShareClick = {
                                        item.localUri?.let { uri ->
                                            MediaStoreUtils.shareMediaFile(
                                                context,
                                                uri,
                                                MediaStoreUtils.getMimeTypeForFileName(item.fileName),
                                                item.title
                                            )
                                        }
                                    },
                                    onDeleteClick = { viewModel.deleteDownload(item) },
                                    onCancelClick = { viewModel.cancelDownload(item.id) },
                                    onRetryClick = { viewModel.retryDownload(item) },
                                    onPauseClick = { viewModel.pauseDownload(item.id) },
                                    onResumeClick = { viewModel.resumeDownload(item.id) },
                                    onOpenFolderClick = {
                                        item.localUri?.let { uri ->
                                            MediaStoreUtils.openFolderForMedia(context, uri)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            1 -> {
                if (completedItems.isEmpty()) {
                    WorkstationEmptyState(
                        icon = Icons.Default.DownloadDone,
                        title = "No completed transfers",
                        description = "Finished media downloads appear here with quick Play, Share, and Folder shortcuts."
                    )
                } else {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { viewModel.clearCompleted(deleteFiles = false) }) {
                                Text("Clear History Records", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(completedItems, key = { it.id }) { item ->
                                DownloadItemCard(
                                    item = item,
                                    liveProgress = null,
                                    onOpenClick = {
                                        item.localUri?.let { uri ->
                                            MediaStoreUtils.openMediaFile(
                                                context,
                                                uri,
                                                MediaStoreUtils.getMimeTypeForFileName(item.fileName)
                                            )
                                        }
                                    },
                                    onShareClick = {
                                        item.localUri?.let { uri ->
                                            MediaStoreUtils.shareMediaFile(
                                                context,
                                                uri,
                                                MediaStoreUtils.getMimeTypeForFileName(item.fileName),
                                                item.title
                                            )
                                        }
                                    },
                                    onDeleteClick = { viewModel.deleteDownload(item) },
                                    onCancelClick = { viewModel.cancelDownload(item.id) },
                                    onRetryClick = { viewModel.retryDownload(item) },
                                    onOpenFolderClick = {
                                        item.localUri?.let { uri ->
                                            MediaStoreUtils.openFolderForMedia(context, uri)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            2 -> {
                if (failedItems.isEmpty()) {
                    WorkstationEmptyState(
                        icon = Icons.Default.CheckCircle,
                        title = "No failed transfers",
                        description = "All previous transfers finished cleanly or have been cleared."
                    )
                } else {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { viewModel.clearFailed() }) {
                                Text("Clear Failed List", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(failedItems, key = { it.id }) { item ->
                                DownloadItemCard(
                                    item = item,
                                    liveProgress = null,
                                    onOpenClick = {},
                                    onShareClick = {},
                                    onDeleteClick = { viewModel.deleteDownload(item) },
                                    onCancelClick = { viewModel.cancelDownload(item.id) },
                                    onRetryClick = { viewModel.retryDownload(item) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            shape = DesignTokens.radiusMd,
            title = { Text("Clear Queue Records", fontWeight = FontWeight.Bold) },
            text = { Text("Remove finished and failed download records? Files saved on your device remain untouched.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearCompleted(deleteFiles = false)
                        viewModel.clearFailed()
                        showClearDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Clear Records", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
