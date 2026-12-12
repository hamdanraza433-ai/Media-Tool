package com.mediaflow.downloader.ui.downloads

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mediaflow.downloader.data.model.DownloadStatus
import com.mediaflow.downloader.ui.components.DownloadItemCard
import com.mediaflow.downloader.ui.components.MediaPreviewCard
import com.mediaflow.downloader.ui.components.PlatformBadge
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

    // Categorize downloads
    val activeItems = downloads.filter { item ->
        item.status == DownloadStatus.DOWNLOADING ||
        item.status == DownloadStatus.QUEUED ||
        item.status == DownloadStatus.PAUSED ||
        activeProgress.containsKey(item.id)
    }
    val completedItems = downloads.filter { item ->
        item.status == DownloadStatus.COMPLETED && !activeProgress.containsKey(item.id)
    }
    val failedItems = downloads.filter { item ->
        (item.status == DownloadStatus.FAILED || item.status == DownloadStatus.CANCELLED) && !activeProgress.containsKey(item.id)
    }

    // Storage destination label
    val storageDest = remember { MediaStoreUtils.getStorageDisplayPath(context) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Screen Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Downloader",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "${activeItems.size} active in queue • ${completedItems.size} completed",
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                // Toggle New Download URL Box
                if (homeViewModel != null) {
                    FilledTonalButton(
                        onClick = { showUrlBar = !showUrlBar },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = if (showUrlBar) Icons.Default.Close else Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (showUrlBar) "Close" else "New URL", fontSize = 12.sp)
                    }
                }

                if (completedItems.isNotEmpty() || failedItems.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(onClick = { showClearDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Clear History",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }

        // Destination Folder Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Destination: $storageDest",
                style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            )
        }

        // Collapsible URL Input Card inside Downloader
        if (homeViewModel != null) {
            val urlInput by homeViewModel.urlInput.collectAsState()
            val detectionResult by homeViewModel.detectionResult.collectAsState()
            val analyzeState by homeViewModel.analyzeState.collectAsState()

            AnimatedVisibility(
                visible = showUrlBar,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { homeViewModel.onUrlChanged(it) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Paste link to download...") },
                            leadingIcon = { Icon(Icons.Default.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (urlInput.isNotEmpty()) {
                                        IconButton(onClick = { homeViewModel.onUrlChanged("") }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.Clear, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            val clip = clipboardManager.getText()?.text
                                            if (!clip.isNullOrBlank()) {
                                                homeViewModel.pasteFromClipboard(clip)
                                            } else {
                                                Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Paste", fontSize = 11.sp)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )

                        detectionResult?.let { det ->
                            Spacer(modifier = Modifier.height(6.dp))
                            PlatformBadge(platform = det.platform)
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Button(
                            onClick = { homeViewModel.analyzeUrl() },
                            enabled = urlInput.isNotBlank() && analyzeState !is AnalyzeUiState.Loading,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (analyzeState is AnalyzeUiState.Loading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Analyzing...")
                            } else {
                                Text("Download / Extract Media")
                            }
                        }

                        // Preview inside Downloader
                        if (analyzeState is AnalyzeUiState.Success) {
                            val state = analyzeState as AnalyzeUiState.Success
                            Spacer(modifier = Modifier.height(10.dp))
                            MediaPreviewCard(
                                mediaInfo = state.mediaInfo,
                                existingDownload = state.existingDownload,
                                onDownloadClick = { format ->
                                    homeViewModel.downloadFormat(state.mediaInfo, format)
                                    showUrlBar = false
                                    selectedTab = 0 // Switch to active queue
                                    Toast.makeText(context, "Added to download queue", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
            }
        }

        // 3-Tab Segmented Switcher: ACTIVE | COMPLETED | FAILED
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val tabs = listOf(
                "Active Queue" to activeItems.size,
                "Completed" to completedItems.size,
                "Failed" to failedItems.size
            )

            tabs.forEachIndexed { index, (label, count) ->
                val isSelected = selectedTab == index
                val bg = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                val textColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bg)
                        .clickable { selectedTab = index }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = textColor,
                                fontSize = 12.sp
                            )
                        )
                        if (count > 0) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Surface(
                                shape = CircleShape,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f)
                                else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.size(18.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = count.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textColor
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Tab Content
        when (selectedTab) {
            0 -> { // ACTIVE QUEUE
                if (activeItems.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Default.CloudDownload,
                        title = "No active downloads in queue",
                        subtitle = "When you paste and start a download, real-time speed, size, and ETA will appear here."
                    )
                } else {
                    Column {
                        // Quick Queue Controls Header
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
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Icon(Icons.Default.Pause, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Pause All", style = MaterialTheme.typography.labelSmall)
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                            }

                            if (hasPaused) {
                                FilledTonalButton(
                                    onClick = { viewModel.resumeAll() },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Resume All", style = MaterialTheme.typography.labelSmall)
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                            }

                            OutlinedButton(
                                onClick = { viewModel.cancelAll() },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Cancel All", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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

            1 -> { // COMPLETED
                if (completedItems.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Default.DownloadDone,
                        title = "No completed downloads yet",
                        subtitle = "Successfully downloaded media files will be listed here for quick playback and sharing."
                    )
                } else {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { viewModel.clearCompleted(deleteFiles = false) }) {
                                Text("Clear Completed History", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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

            2 -> { // FAILED
                if (failedItems.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Default.CheckCircle,
                        title = "No failed downloads",
                        subtitle = "All your previous downloads completed smoothly without errors."
                    )
                } else {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { viewModel.clearFailed() }) {
                                Text("Clear Failed Tasks", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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

    // Clear History Dialog
    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear Downloads History") },
            text = { Text("Remove finished and failed download records? Your downloaded files on storage will remain safe.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearCompleted(deleteFiles = false)
                        viewModel.clearFailed()
                        showClearDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Clear All", fontWeight = FontWeight.Bold)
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

@Composable
private fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 40.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(36.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.padding(horizontal = 28.dp)
            )
        }
    }
}
