package com.mediaflow.downloader.ui.history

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
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mediaflow.downloader.ui.components.DownloadItemCard
import com.mediaflow.downloader.util.MediaStoreUtils

@Composable
fun HistoryScreen(
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = viewModel()
) {
    val context = LocalContext.current
    val historyItems by viewModel.filteredHistory.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedFilter by viewModel.selectedFilter.collectAsState()

    var showClearDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Screen Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "History",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "${historyItems.size} items recorded",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }

            if (historyItems.isNotEmpty()) {
                IconButton(onClick = { showClearDialog = true }) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = "Clear History",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                    )
                }
            }
        }

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { viewModel.onSearchQueryChanged(it) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search title, filename, or platform...") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.onSearchQueryChanged("") }) {
                        Icon(imageVector = Icons.Default.Clear, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Filter Chips Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HistoryFilter.entries.forEach { filter ->
                val isSelected = selectedFilter == filter
                FilterChip(
                    selected = isSelected,
                    onClick = { viewModel.onFilterSelected(filter) },
                    label = { Text(filter.label) },
                    shape = RoundedCornerShape(8.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // History Content
        if (historyItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 60.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = if (searchQuery.isNotBlank()) "No matching results" else "No download history",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (searchQuery.isNotBlank()) "Try searching for a different keyword"
                        else "Completed downloads will appear here for easy playback.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        } else {
            // Group by Date
            val now = System.currentTimeMillis()
            val oneDay = 24 * 60 * 60 * 1000L

            val today = historyItems.filter { now - it.timestamp < oneDay }
            val yesterday = historyItems.filter { (now - it.timestamp) in oneDay until (2 * oneDay) }
            val earlier = historyItems.filter { now - it.timestamp >= 2 * oneDay }

            LazyColumn(
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (today.isNotEmpty()) {
                    item {
                        Text(
                            text = "TODAY",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }
                    items(today, key = { it.id }) { item ->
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
                            onDeleteClick = { viewModel.deleteItem(item) },
                            onCancelClick = {},
                            onRetryClick = { viewModel.retryDownload(item) }
                        )
                    }
                }

                if (yesterday.isNotEmpty()) {
                    item {
                        Text(
                            text = "YESTERDAY",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                        )
                    }
                    items(yesterday, key = { it.id }) { item ->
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
                            onDeleteClick = { viewModel.deleteItem(item) },
                            onCancelClick = {},
                            onRetryClick = { viewModel.retryDownload(item) }
                        )
                    }
                }

                if (earlier.isNotEmpty()) {
                    item {
                        Text(
                            text = "EARLIER",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                        )
                    }
                    items(earlier, key = { it.id }) { item ->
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
                            onDeleteClick = { viewModel.deleteItem(item) },
                            onCancelClick = {},
                            onRetryClick = { viewModel.retryDownload(item) }
                        )
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear All History") },
            text = { Text("Would you also like to delete downloaded files from device storage?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAll(deleteFiles = true)
                        showClearDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete Files & History")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAll(deleteFiles = false)
                        showClearDialog = false
                    }
                ) {
                    Text("History Only")
                }
            }
        )
    }
}
