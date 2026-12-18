package com.mediaflow.downloader.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mediaflow.downloader.data.model.DownloadItem
import com.mediaflow.downloader.data.model.DownloadStatus
import com.mediaflow.downloader.downloader.DownloadProgress
import com.mediaflow.downloader.theme.DesignTokens
import com.mediaflow.downloader.theme.TabularTelemetryStyle
import com.mediaflow.downloader.util.FormatUtils

@Composable
fun DownloadItemCard(
    item: DownloadItem,
    liveProgress: DownloadProgress?,
    onOpenClick: () -> Unit,
    onShareClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onCancelClick: () -> Unit,
    onRetryClick: (() -> Unit)? = null,
    onPauseClick: (() -> Unit)? = null,
    onResumeClick: (() -> Unit)? = null,
    onOpenFolderClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isActivelyDownloading = liveProgress != null && !liveProgress.isComplete
    val currentProgress = if (isActivelyDownloading) liveProgress.fraction else item.progressFraction
    val downloadedBytes = if (isActivelyDownloading) liveProgress.downloadedBytes else item.downloadedBytes
    val totalBytes = if (isActivelyDownloading) liveProgress.totalBytes else item.totalBytes
    val speed = if (isActivelyDownloading) liveProgress.speedBytesPerSec else item.speedBytesPerSec

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = DesignTokens.radiusMd,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(DesignTokens.hairline, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 84.dp, height = 62.dp)
                        .clip(DesignTokens.radiusSm)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(DesignTokens.hairline, MaterialTheme.colorScheme.outlineVariant, DesignTokens.radiusSm)
                ) {
                    if (!item.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = item.thumbnailUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier.matchParentSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    PlatformBadge(
                        platform = item.platform,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(3.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title.ifBlank { item.fileName },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(3.dp))

                    val ext = if (item.fileName.contains(".")) {
                        item.fileName.substringAfterLast(".").uppercase()
                    } else {
                        item.fileType.name
                    }

                    val sizeLabel = if (item.totalBytes > 0L) " • ${FormatUtils.formatFileSize(item.totalBytes)}" else ""
                    Text(
                        text = "${item.quality} • $ext$sizeLabel",
                        style = TabularTelemetryStyle.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Normal
                        )
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        when (if (isActivelyDownloading) DownloadStatus.DOWNLOADING else item.status) {
                            DownloadStatus.COMPLETED -> {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Completed",
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            DownloadStatus.DOWNLOADING -> {
                                Text(
                                    text = "Downloading ${(currentProgress * 100).toInt()}%",
                                    color = MaterialTheme.colorScheme.primary,
                                    style = TabularTelemetryStyle.copy(fontSize = 11.sp)
                                )
                                if (speed > 0) {
                                    val eta = liveProgress?.etaString
                                    val speedText = FormatUtils.formatSpeed(speed)
                                    val etaText = if (!eta.isNullOrBlank()) " • ETA $eta" else ""
                                    Text(
                                        text = " • $speedText$etaText",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = TabularTelemetryStyle.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Normal)
                                    )
                                }
                            }
                            DownloadStatus.PAUSED -> {
                                Icon(
                                    imageVector = Icons.Default.PauseCircleOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Paused ${(currentProgress * 100).toInt()}%",
                                    color = MaterialTheme.colorScheme.secondary,
                                    style = TabularTelemetryStyle.copy(fontSize = 11.sp)
                                )
                            }
                            DownloadStatus.QUEUED -> {
                                Text(
                                    text = "Queued",
                                    color = MaterialTheme.colorScheme.tertiary,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            DownloadStatus.FAILED -> {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Failed",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            DownloadStatus.CANCELLED -> {
                                Text(
                                    text = "Cancelled",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }

            if (isActivelyDownloading || item.status == DownloadStatus.DOWNLOADING) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { currentProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(DesignTokens.radiusXs),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${FormatUtils.formatFileSize(downloadedBytes)} / ${FormatUtils.formatFileSize(totalBytes)}",
                        style = TabularTelemetryStyle.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    Text(
                        text = "${(currentProgress * 100).toInt()}%",
                        style = TabularTelemetryStyle.copy(
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.status == DownloadStatus.COMPLETED && !item.localUri.isNullOrBlank()) {
                    Button(
                        onClick = onOpenClick,
                        shape = DesignTokens.radiusSm,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "Open", style = MaterialTheme.typography.labelMedium)
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    IconButton(onClick = onShareClick, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    if (onOpenFolderClick != null) {
                        IconButton(onClick = onOpenFolderClick, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = "Open Folder",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                if (isActivelyDownloading || item.status == DownloadStatus.DOWNLOADING) {
                    if (onPauseClick != null) {
                        OutlinedButton(
                            onClick = onPauseClick,
                            shape = DesignTokens.radiusSm,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(Icons.Default.Pause, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "Pause", style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }

                    OutlinedButton(
                        onClick = onCancelClick,
                        shape = DesignTokens.radiusSm,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "Cancel", style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }

                if (item.status == DownloadStatus.PAUSED) {
                    if (onResumeClick != null) {
                        Button(
                            onClick = onResumeClick,
                            shape = DesignTokens.radiusSm,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "Resume", style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }

                    OutlinedButton(
                        onClick = onCancelClick,
                        shape = DesignTokens.radiusSm,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "Cancel", style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }

                if (item.status == DownloadStatus.QUEUED && !isActivelyDownloading) {
                    OutlinedButton(
                        onClick = onCancelClick,
                        shape = DesignTokens.radiusSm,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "Cancel", style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }

                if ((item.status == DownloadStatus.FAILED || item.status == DownloadStatus.CANCELLED) && onRetryClick != null) {
                    Button(
                        onClick = onRetryClick,
                        shape = DesignTokens.radiusSm,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "Retry", style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }

                IconButton(onClick = onDeleteClick, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
