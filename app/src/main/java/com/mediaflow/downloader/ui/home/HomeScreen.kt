package com.mediaflow.downloader.ui.home

import android.content.ClipboardManager
import android.content.Context
import android.os.Environment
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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.mediaflow.downloader.data.model.DownloadItem
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.theme.DesignTokens
import com.mediaflow.downloader.theme.TabularTelemetryStyle
import com.mediaflow.downloader.ui.audio.AudioToolType
import com.mediaflow.downloader.ui.components.MediaPreviewCard
import com.mediaflow.downloader.ui.components.PlatformBadge
import com.mediaflow.downloader.ui.components.PocketStudioLogoMark
import com.mediaflow.downloader.ui.components.SpecReadoutCell
import com.mediaflow.downloader.ui.components.SupportedPlatformsBar
import com.mediaflow.downloader.ui.components.WorkstationErrorBanner
import com.mediaflow.downloader.ui.components.WorkstationPanel
import com.mediaflow.downloader.ui.components.WorkstationSectionHeader
import com.mediaflow.downloader.ui.image.ImageToolType
import com.mediaflow.downloader.ui.video.VideoToolType
import com.mediaflow.downloader.util.FormatUtils
import com.mediaflow.downloader.util.MediaStoreUtils

private data class HomeSearchHit(
    val title: String,
    val category: String,
    val tabIndex: Int,
    val toolKey: String?
)

@Composable
fun HomeScreen(
    onNavigateToDownloader: () -> Unit,
    onNavigateToTools: (Int) -> Unit = {},
    onLaunchSpecificTool: (Int, String?) -> Unit = { tab, _ -> onNavigateToTools(tab) },
    onNavigateToLibrary: () -> Unit,
    onNavigateToSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel()
) {
    val context = LocalContext.current

    val urlInput by viewModel.urlInput.collectAsState()
    val detectionResult by viewModel.detectionResult.collectAsState()
    val analyzeState by viewModel.analyzeState.collectAsState()
    val clipboardUrl by viewModel.clipboardDetectedUrl.collectAsState()
    val recentDownloads by viewModel.recentDownloads.collectAsState()
    val activeProgress by viewModel.activeProgress.collectAsState()
    val activeCount = activeProgress.size

    var workstationSearch by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.checkClipboard()
    }

    val searchHits = remember(workstationSearch) {
        val q = workstationSearch.trim()
        if (q.isEmpty()) {
            emptyList()
        } else {
            buildList {
                VideoToolType.entries
                    .filter { it.title.contains(q, ignoreCase = true) || it.description.contains(q, ignoreCase = true) }
                    .take(4)
                    .forEach { add(HomeSearchHit(it.title, "Video Suite", 0, it.name)) }
                ImageToolType.entries
                    .filter { it.title.contains(q, ignoreCase = true) || it.description.contains(q, ignoreCase = true) }
                    .take(4)
                    .forEach { add(HomeSearchHit(it.title, "Image Studio", 1, it.name)) }
                AudioToolType.entries
                    .filter { it.title.contains(q, ignoreCase = true) || it.description.contains(q, ignoreCase = true) }
                    .take(4)
                    .forEach { add(HomeSearchHit(it.title, "Audio Lab", 2, it.name)) }
                val studios = listOf(
                    Triple("Sticker & GIF Studio", "Stickers", 3 to null),
                    Triple("WhatsApp Chat & Status Mockup", "Mockup Studio", 4 to "WA"),
                    Triple("X / Twitter Post & Thread Mockup", "Mockup Studio", 4 to "X"),
                    Triple("Breaking News & Newspaper Front Page", "Mockup Studio", 4 to "NEWS"),
                    Triple("Instagram & TikTok Reel Mockup", "Mockup Studio", 4 to "SOCIAL")
                )
                studios.filter { it.first.contains(q, ignoreCase = true) || it.second.contains(q, ignoreCase = true) }
                    .forEach { add(HomeSearchHit(it.first, it.second, it.third.first, it.third.second)) }
            }.take(8)
        }
    }

    val matchingFiles = remember(workstationSearch, recentDownloads) {
        val q = workstationSearch.trim()
        if (q.isEmpty()) emptyList()
        else recentDownloads.filter {
            it.title.contains(q, ignoreCase = true) || it.fileName.contains(q, ignoreCase = true)
        }.take(4)
    }

    val storageInfo = remember {
        try {
            val stat = Environment.getDataDirectory()
            val total = stat.totalSpace
            val free = stat.freeSpace
            val used = total - free
            Triple(used, free, total)
        } catch (_: Exception) {
            Triple(0L, 0L, 0L)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // 1. POCKET STUDIO Masthead Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PocketStudioLogoMark(size = 34.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "POCKET STUDIO",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    )
                    Text(
                        text = "Download. Create. Transform.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (activeCount > 0) {
                    Surface(
                        shape = DesignTokens.radiusSm,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(DesignTokens.hairline, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .clip(DesignTokens.radiusSm)
                            .clickable(onClick = onNavigateToDownloader)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(11.dp),
                                strokeWidth = 1.8.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "$activeCount active",
                                style = TabularTelemetryStyle.copy(
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }
                }

                if (onNavigateToSettings != null) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(DesignTokens.radiusSm)
                            .border(DesignTokens.hairline, MaterialTheme.colorScheme.outlineVariant, DesignTokens.radiusSm)
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable(onClick = onNavigateToSettings),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // 2. Global Workstation Search
        OutlinedTextField(
            value = workstationSearch,
            onValueChange = { workstationSearch = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(
                    text = "Search 72 tools, mockup studios, or saved media...",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            },
            trailingIcon = {
                if (workstationSearch.isNotEmpty()) {
                    IconButton(onClick = { workstationSearch = "" }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
                    }
                }
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium,
            shape = DesignTokens.radiusMd,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
        )

        // Search Results Panel
        AnimatedVisibility(visible = workstationSearch.isNotBlank()) {
            WorkstationPanel(
                modifier = Modifier.padding(top = 8.dp),
                contentPadding = 10.dp
            ) {
                if (searchHits.isEmpty() && matchingFiles.isEmpty()) {
                    Text(
                        text = "No matching tools or files for \"$workstationSearch\"",
                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                } else {
                    if (searchHits.isNotEmpty()) {
                        Text(
                            text = "TOOLS & STUDIOS",
                            style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.primary)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        searchHits.forEachIndexed { idx, hit ->
                            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        workstationSearch = ""
                                        onLaunchSpecificTool(hit.tabIndex, hit.toolKey)
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = hit.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = hit.category,
                                    style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                                )
                            }
                        }
                    }

                    if (matchingFiles.isNotEmpty()) {
                        if (searchHits.isNotEmpty()) Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "SAVED MEDIA",
                            style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.secondary)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        matchingFiles.forEachIndexed { idx, item ->
                            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        item.localUri?.let {
                                            MediaStoreUtils.openMediaFile(
                                                context,
                                                it,
                                                MediaStoreUtils.getMimeTypeForFileName(item.fileName)
                                            )
                                        }
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = FormatUtils.formatFileSize(item.totalBytes),
                                    style = TabularTelemetryStyle.copy(
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 3. Clipboard Banner (if URL detected)
        AnimatedVisibility(
            visible = clipboardUrl != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            clipboardUrl?.let { detected ->
                Surface(
                    shape = DesignTokens.radiusMd,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    border = BorderStroke(DesignTokens.hairline, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CLIPBOARD URL",
                                style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.primary)
                            )
                            Text(
                                text = detected,
                                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onPrimaryContainer),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = { viewModel.useClipboardUrl() },
                            shape = DesignTokens.radiusSm,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("Load", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { viewModel.dismissClipboardBanner() }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Clear, contentDescription = "Dismiss", modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }

        // 4. Media Intake & Downloader Workbench
        WorkstationPanel(
            borderColor = if (urlInput.isNotBlank()) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
            else MaterialTheme.colorScheme.outlineVariant,
            contentPadding = 12.dp
        ) {
            WorkstationSectionHeader(
                eyebrow = "Media Intake",
                title = "Downloader",
                trailing = {
                    detectionResult?.let { PlatformBadge(platform = it.platform) }
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = urlInput,
                onValueChange = { viewModel.onUrlChanged(it) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        text = "Paste YouTube, Instagram, TikTok, X, Reddit, or direct URL",
                        style = MaterialTheme.typography.bodySmall
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Link,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 4.dp)) {
                        if (urlInput.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onUrlChanged("") }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
                                if (!clip.isNullOrBlank()) {
                                    viewModel.pasteFromClipboard(clip)
                                } else {
                                    Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = DesignTokens.radiusSm,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            border = BorderStroke(DesignTokens.hairline, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Paste", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium,
                shape = DesignTokens.radiusSm,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                )
            )

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = { viewModel.analyzeUrl() },
                enabled = urlInput.isNotBlank() && analyzeState !is AnalyzeUiState.Loading,
                shape = DesignTokens.radiusSm,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(DesignTokens.controlHeight),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                if (analyzeState is AnalyzeUiState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Extracting streams...", style = MaterialTheme.typography.labelLarge)
                } else {
                    Icon(imageVector = Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Analyze & Download", style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            SupportedPlatformsBar()
        }

        // Analysis State Feedback
        when (val state = analyzeState) {
            is AnalyzeUiState.Idle -> {}
            is AnalyzeUiState.Loading -> {
                Spacer(modifier = Modifier.height(10.dp))
                WorkstationPanel(contentPadding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Resolving media streams and quality formats...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            is AnalyzeUiState.Success -> {
                Spacer(modifier = Modifier.height(10.dp))
                MediaPreviewCard(
                    mediaInfo = state.mediaInfo,
                    existingDownload = state.existingDownload,
                    onDownloadClick = { format ->
                        viewModel.downloadFormat(state.mediaInfo, format)
                        Toast.makeText(context, "Queued: ${format.qualityLabel}", Toast.LENGTH_SHORT).show()
                    }
                )
            }
            is AnalyzeUiState.Error -> {
                Spacer(modifier = Modifier.height(10.dp))
                WorkstationErrorBanner(
                    title = "Extraction Failed",
                    message = state.message,
                    actionLabel = "Retry Extraction",
                    onRetry = { viewModel.analyzeUrl() }
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // 5. Creative Workspaces (Structured 3-Column Split Workstation Index — not repetitive cards)
        WorkstationSectionHeader(
            eyebrow = "72 Offline Utilities",
            title = "Processing Workspaces",
            trailing = {
                TextButton(
                    onClick = { onNavigateToTools(0) },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("All Suites", style = MaterialTheme.typography.labelMedium)
                }
            }
        )

        Spacer(modifier = Modifier.height(8.dp))

        Surface(
            shape = DesignTokens.radiusMd,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(DesignTokens.hairline, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                WorkspaceColumnCell(
                    icon = Icons.Default.Videocam,
                    title = "Video",
                    count = "22",
                    tags = "Trim · Compress",
                    accent = MaterialTheme.colorScheme.primary,
                    onClick = { onNavigateToTools(0) },
                    modifier = Modifier.weight(1f)
                )
                VerticalDivider(
                    modifier = Modifier.height(92.dp),
                    thickness = DesignTokens.hairline,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                WorkspaceColumnCell(
                    icon = Icons.Default.Audiotrack,
                    title = "Audio",
                    count = "28",
                    tags = "EQ · Denoise",
                    accent = MaterialTheme.colorScheme.secondary,
                    onClick = { onNavigateToTools(2) },
                    modifier = Modifier.weight(1f)
                )
                VerticalDivider(
                    modifier = Modifier.height(92.dp),
                    thickness = DesignTokens.hairline,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                WorkspaceColumnCell(
                    icon = Icons.Default.Image,
                    title = "Image",
                    count = "22",
                    tags = "AI BG · Resize",
                    accent = MaterialTheme.colorScheme.tertiary,
                    onClick = { onNavigateToTools(1) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 6. Sticker & Mockup Studios Horizontal Deck
        WorkstationSectionHeader(
            eyebrow = "Generators",
            title = "Sticker & Mockup Studios"
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StudioDeckChip(
                title = "Sticker Studio",
                detail = "GIF · WA · TG",
                icon = Icons.Default.Gif,
                accent = MaterialTheme.colorScheme.secondary,
                onClick = { onLaunchSpecificTool(3, null) }
            )
            StudioDeckChip(
                title = "WhatsApp",
                detail = "Chat · Status",
                icon = Icons.AutoMirrored.Filled.Chat,
                accent = Color(0xFF008069),
                onClick = { onLaunchSpecificTool(4, "WA") }
            )
            StudioDeckChip(
                title = "X / Twitter",
                detail = "Post · Thread",
                icon = Icons.Default.AlternateEmail,
                accent = MaterialTheme.colorScheme.onBackground,
                onClick = { onLaunchSpecificTool(4, "X") }
            )
            StudioDeckChip(
                title = "Press & News",
                detail = "Front Page · TV",
                icon = Icons.Default.Newspaper,
                accent = Color(0xFFB91C1C),
                onClick = { onLaunchSpecificTool(4, "NEWS") }
            )
            StudioDeckChip(
                title = "IG & TikTok",
                detail = "Post · Reel · DM",
                icon = Icons.Default.CameraAlt,
                accent = Color(0xFFD97745),
                onClick = { onLaunchSpecificTool(4, "SOCIAL") }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 7. Queue, Library & Storage Telemetry Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WorkstationPanel(
                modifier = Modifier.weight(1f),
                onClick = onNavigateToDownloader,
                contentPadding = 12.dp
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("Download Manager", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Text(
                    text = if (activeCount > 0) "$activeCount active in queue" else "Queue idle",
                    style = TabularTelemetryStyle.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                )
            }

            WorkstationPanel(
                modifier = Modifier.weight(1f),
                onClick = onNavigateToLibrary,
                contentPadding = 12.dp
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.FolderCopy, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("Media Library", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Text(
                    text = "${recentDownloads.size} saved items",
                    style = TabularTelemetryStyle.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val (used, free, total) = storageInfo
        if (total > 0L) {
            val usedPct = (used.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            WorkstationPanel(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                contentPadding = 12.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("STORAGE", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        SpecReadoutCell(label = "Free", value = FormatUtils.formatFileSize(free), accent = MaterialTheme.colorScheme.primary)
                        SpecReadoutCell(label = "Used", value = FormatUtils.formatFileSize(used))
                        SpecReadoutCell(label = "Total", value = FormatUtils.formatFileSize(total))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { usedPct },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(DesignTokens.radiusXs),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant
                )
            }
        }

        // 8. Recent Download Activity
        if (recentDownloads.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            WorkstationSectionHeader(
                eyebrow = "Recent Activity",
                title = "Latest Downloads",
                trailing = {
                    TextButton(
                        onClick = onNavigateToLibrary,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("Open Library", style = MaterialTheme.typography.labelMedium)
                    }
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(recentDownloads.take(8)) { item ->
                    HomeRecentItemTile(
                        item = item,
                        onClick = {
                            item.localUri?.let {
                                MediaStoreUtils.openMediaFile(
                                    context,
                                    it,
                                    MediaStoreUtils.getMimeTypeForFileName(item.fileName)
                                )
                            }
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun WorkspaceColumnCell(
    icon: ImageVector,
    title: String,
    count: String,
    tags: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text(
                text = count,
                style = TabularTelemetryStyle.copy(
                    fontSize = 11.sp,
                    color = accent
                )
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = tags,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StudioDeckChip(
    title: String,
    detail: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = DesignTokens.radiusMd,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(DesignTokens.hairline, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .width(142.dp)
            .clip(DesignTokens.radiusMd)
            .clickable(onClick = onClick)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(54.dp)
                    .background(accent)
            )
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun HomeRecentItemTile(
    item: DownloadItem,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(126.dp)
            .clip(DesignTokens.radiusSm)
            .clickable(onClick = onClick),
        shape = DesignTokens.radiusSm,
        border = BorderStroke(DesignTokens.hairline, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.3f)
                    .background(Color(0xFF141615))
            ) {
                if (!item.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when (item.fileType) {
                                MediaType.VIDEO -> Icons.Default.Videocam
                                MediaType.AUDIO -> Icons.Default.Audiotrack
                                MediaType.IMAGE -> Icons.Default.Image
                            },
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Surface(
                    shape = DesignTokens.radiusXs,
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                ) {
                    Text(
                        text = FormatUtils.formatFileSize(item.totalBytes),
                        style = TabularTelemetryStyle.copy(fontSize = 9.sp, color = Color.White),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }

            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 11.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
