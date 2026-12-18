package com.mediaflow.downloader.ui.tools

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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
import com.mediaflow.downloader.ui.audio.AudioToolsScreen
import com.mediaflow.downloader.ui.components.SpecReadoutCell
import com.mediaflow.downloader.ui.components.StudioTabItem
import com.mediaflow.downloader.ui.components.StudioTabStrip
import com.mediaflow.downloader.ui.components.WorkstationErrorBanner
import com.mediaflow.downloader.ui.components.WorkstationPanel
import com.mediaflow.downloader.ui.components.WorkstationSectionHeader
import com.mediaflow.downloader.ui.image.ImageToolsScreen
import com.mediaflow.downloader.ui.video.VideoToolsScreen
import com.mediaflow.downloader.util.FormatUtils
import com.mediaflow.downloader.util.MediaStoreUtils
import com.mediaflow.downloader.util.media.GeneratorMode
import com.mediaflow.downloader.util.media.StickerAndGifGenerator

@Composable
fun MediaToolsScreen(
    modifier: Modifier = Modifier,
    initialTab: Int = 0,
    launchToolKey: String? = null,
    onLaunchKeyConsumed: () -> Unit = {},
    viewModel: MediaToolsViewModel = viewModel()
) {
    var selectedToolTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    val recentVideos by viewModel.recentDownloadedVideos.collectAsState()

    LaunchedEffect(initialTab) {
        selectedToolTab = initialTab
    }

    val animVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { viewModel.onAnimVideoSelected(it) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        WorkstationSectionHeader(
            eyebrow = "Pocket Studio Suites",
            title = when (selectedToolTab) {
                0 -> "Video Workstation"
                1 -> "Image Studio"
                2 -> "Audio Lab"
                3 -> "Sticker Studio"
                else -> "Mockup Studios"
            }
        )

        Spacer(modifier = Modifier.height(10.dp))

        StudioTabStrip(
            items = listOf(
                StudioTabItem(0, "Video", Icons.Default.Videocam, "22"),
                StudioTabItem(1, "Image", Icons.Default.Image, "22"),
                StudioTabItem(2, "Audio", Icons.Default.Audiotrack, "28"),
                StudioTabItem(3, "Stickers", Icons.Default.Gif),
                StudioTabItem(4, "Mockups", Icons.Default.AutoAwesome, "4")
            ),
            selectedId = selectedToolTab,
            onSelect = { selectedToolTab = it }
        )

        Spacer(modifier = Modifier.height(12.dp))

        when (selectedToolTab) {
            0 -> VideoToolsScreen(
                modifier = Modifier.fillMaxSize(),
                launchToolKey = launchToolKey,
                onLaunchKeyConsumed = onLaunchKeyConsumed
            )
            1 -> ImageToolsScreen(
                modifier = Modifier.fillMaxSize(),
                launchToolKey = launchToolKey,
                onLaunchKeyConsumed = onLaunchKeyConsumed
            )
            2 -> AudioToolsScreen(
                modifier = Modifier.fillMaxSize(),
                launchToolKey = launchToolKey,
                onLaunchKeyConsumed = onLaunchKeyConsumed
            )
            3 -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    StickerStudioWorkspace(
                        viewModel = viewModel,
                        recentVideos = recentVideos,
                        onPickVideo = { animVideoPicker.launch("video/*") }
                    )
                }
            }
            4 -> FakeImageGenScreen(
                modifier = Modifier.fillMaxSize(),
                initialPlatformKey = launchToolKey,
                onKeyConsumed = onLaunchKeyConsumed
            )
        }
    }
}

@Composable
private fun StickerStudioWorkspace(
    viewModel: MediaToolsViewModel,
    recentVideos: List<DownloadItem>,
    onPickVideo: () -> Unit
) {
    val context = LocalContext.current
    val videoUri by viewModel.animVideoUri.collectAsState()
    val videoMeta by viewModel.animVideoMeta.collectAsState()
    val selectedMode by viewModel.selectedAnimMode.collectAsState()
    val selectedFps by viewModel.selectedFps.collectAsState()
    val selectedSpeed by viewModel.selectedSpeed.collectAsState()
    val cropToSquare by viewModel.cropToSquare.collectAsState()
    val startMs by viewModel.animStartMs.collectAsState()
    val endMs by viewModel.animEndMs.collectAsState()
    val conversionState by viewModel.animConversionState.collectAsState()

    val isSticker = selectedMode != GeneratorMode.ANIMATED_GIF
    val maxAllowedSec = if (isSticker) 6 else 15

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Dedicated Sticker Canvas & Output Preview Viewport
        WorkstationPanel(contentPadding = 12.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "STICKER CANVAS",
                        style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                    Text(
                        text = if (isSticker) "512 × 512 px • ${selectedMode.extension.uppercase()}" else "Animated GIF • ${selectedFps} fps",
                        style = TabularTelemetryStyle.copy(color = MaterialTheme.colorScheme.primary)
                    )
                }

                OutlinedButton(
                    onClick = onPickVideo,
                    shape = DesignTokens.radiusSm,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(if (videoUri == null) "Select Clip" else "Change Clip", style = MaterialTheme.typography.labelSmall)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Checkerboard Canvas Viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(DesignTokens.radiusSm)
                    .border(DesignTokens.hairline, MaterialTheme.colorScheme.outlineVariant, DesignTokens.radiusSm),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cell = 14.dp.toPx()
                    val cols = (size.width / cell).toInt() + 1
                    val rows = (size.height / cell).toInt() + 1
                    for (r in 0..rows) {
                        for (c in 0..cols) {
                            val isAlt = (r + c) % 2 == 0
                            drawRect(
                                color = if (isAlt) Color(0xFFEAE7DF) else Color(0xFFF7F5F0),
                                topLeft = Offset(c * cell, r * cell),
                                size = Size(cell, cell)
                            )
                        }
                    }
                }

                if (conversionState is ConversionState.Success) {
                    val success = conversionState as ConversionState.Success
                    AsyncImage(
                        model = success.outputUri,
                        contentDescription = "Generated Sticker",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(164.dp)
                            .clip(DesignTokens.radiusSm)
                            .border(DesignTokens.hairline, MaterialTheme.colorScheme.primary, DesignTokens.radiusSm)
                    )
                } else if (videoMeta != null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(DesignTokens.radiusSm)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
                            .border(DesignTokens.hairline, MaterialTheme.colorScheme.outline, DesignTokens.radiusSm)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Movie,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = videoMeta!!.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${videoMeta!!.width}×${videoMeta!!.height} • ${FormatUtils.formatDurationMs(videoMeta!!.durationMs)}",
                            style = TabularTelemetryStyle.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        )
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Gif,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Select a video clip to load sticker canvas",
                            style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                        )
                    }
                }
            }

            if (videoMeta == null && recentVideos.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "RECENT VIDEO DOWNLOADS",
                    style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(recentVideos) { item ->
                        Surface(
                            shape = DesignTokens.radiusXs,
                            color = MaterialTheme.colorScheme.background,
                            border = BorderStroke(DesignTokens.hairline, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .clip(DesignTokens.radiusXs)
                                .clickable {
                                    item.localUri?.let { viewModel.onAnimVideoSelected(Uri.parse(it)) }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Movie, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(item.title.take(18), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // 2. Frame & Clip Timeline Controls
        WorkstationPanel(contentPadding = 12.dp) {
            Text(
                text = "OUTPUT FORMAT PRESET",
                style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GeneratorMode.values().forEach { mode ->
                    val isSelected = selectedMode == mode
                    Surface(
                        shape = DesignTokens.radiusSm,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background,
                        border = BorderStroke(
                            DesignTokens.hairline,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(DesignTokens.radiusSm)
                            .clickable { viewModel.onAnimModeChanged(mode) }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = when (mode) {
                                    GeneratorMode.WHATSAPP_STICKER -> "WhatsApp"
                                    GeneratorMode.TELEGRAM_STICKER -> "Telegram"
                                    GeneratorMode.ANIMATED_GIF -> "GIF"
                                    GeneratorMode.GIF_STICKER -> "Square"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            )
                            Text(
                                text = mode.extension.uppercase(),
                                style = TabularTelemetryStyle.copy(
                                    fontSize = 9.5.sp,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SpecReadoutCell(label = "Start", value = "%.1fs".format(startMs / 1000f))
                SpecReadoutCell(
                    label = "Selected Span",
                    value = "%.1fs / %ds max".format((endMs - startMs) / 1000f, maxAllowedSec),
                    accent = MaterialTheme.colorScheme.primary
                )
                SpecReadoutCell(label = "End", value = "%.1fs".format(endMs / 1000f))
            }

            if (videoMeta != null && videoMeta!!.durationMs > 0) {
                val maxDur = videoMeta!!.durationMs.coerceAtLeast(1000L).toFloat()
                val maxAllowedMs = maxAllowedSec * 1000f
                var sliderRange by remember(startMs, endMs, maxDur) {
                    val s = startMs.toFloat().coerceIn(0f, (maxDur - 400f).coerceAtLeast(0f))
                    val e = endMs.toFloat().coerceIn((s + 400f).coerceAtMost(maxDur), maxDur)
                    mutableStateOf(s..e)
                }

                RangeSlider(
                    value = sliderRange,
                    onValueChange = { range ->
                        val clampedStart = range.start
                        val clampedEnd = if (range.endInclusive - clampedStart > maxAllowedMs) {
                            (clampedStart + maxAllowedMs).coerceAtMost(maxDur)
                        } else {
                            range.endInclusive.coerceAtLeast((clampedStart + 400f).coerceAtMost(maxDur))
                        }
                        sliderRange = clampedStart..clampedEnd
                        viewModel.onAnimTrimRangeChanged(clampedStart.toLong(), clampedEnd.toLong())
                    },
                    valueRange = 0f..maxDur,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Load a clip to unlock timeline trim points.",
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(10.dp))

            // Frame Rate & Speed Export Matrix
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("FRAME RATE", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(10, 15, 20).forEach { fps ->
                            val isSelected = selectedFps == fps
                            Surface(
                                shape = DesignTokens.radiusXs,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background,
                                border = BorderStroke(
                                    DesignTokens.hairline,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .clip(DesignTokens.radiusXs)
                                    .clickable { viewModel.onAnimFpsChanged(fps) }
                            ) {
                                Text(
                                    text = "${fps}fps",
                                    style = TabularTelemetryStyle.copy(
                                        fontSize = 11.sp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text("PLAYBACK SPEED", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(0.75f, 1.0f, 1.5f).forEach { spd ->
                            val isSelected = selectedSpeed == spd
                            Surface(
                                shape = DesignTokens.radiusXs,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background,
                                border = BorderStroke(
                                    DesignTokens.hairline,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .clip(DesignTokens.radiusXs)
                                    .clickable { viewModel.onAnimSpeedChanged(spd) }
                            ) {
                                Text(
                                    text = "${spd}x",
                                    style = TabularTelemetryStyle.copy(
                                        fontSize = 11.sp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (isSticker) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Center-Crop Square Fill (512×512)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (cropToSquare) "Crops clip to fill the full 512×512 square" else "Letterboxed with transparent margins",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        )
                    }
                    Switch(
                        checked = cropToSquare,
                        onCheckedChange = { viewModel.onCropToSquareToggled(it) }
                    )
                }
            }
        }

        val isProcessing = conversionState is ConversionState.Processing
        Button(
            onClick = { viewModel.generateGifOrSticker() },
            enabled = videoUri != null && !isProcessing,
            modifier = Modifier
                .fillMaxWidth()
                .height(DesignTokens.controlHeight),
            shape = DesignTokens.radiusSm
        ) {
            if (isProcessing) {
                val proc = conversionState as ConversionState.Processing
                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Encoding (${proc.percent}%)...", style = TabularTelemetryStyle.copy(color = MaterialTheme.colorScheme.onPrimary))
            } else {
                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Export ${selectedMode.displayName}", style = MaterialTheme.typography.labelLarge)
            }
        }

        if (isProcessing) {
            val proc = conversionState as ConversionState.Processing
            WorkstationPanel(contentPadding = 12.dp) {
                Text(proc.status, style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { proc.percent / 100f },
                    modifier = Modifier.fillMaxWidth().height(4.dp)
                )
            }
        }

        if (conversionState is ConversionState.Success) {
            val success = conversionState as ConversionState.Success
            WorkstationPanel(
                borderColor = MaterialTheme.colorScheme.primary,
                contentPadding = 12.dp
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${selectedMode.displayName} Ready", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary))
                        Text(
                            text = "${success.fileName} • ${MediaStoreUtils.getStorageDisplayPath(context, MediaType.IMAGE)}",
                            style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { StickerAndGifGenerator.shareSticker(context, success.outputUri, "com.whatsapp") },
                        shape = DesignTokens.radiusSm,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Send to WhatsApp", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { StickerAndGifGenerator.shareSticker(context, success.outputUri) },
                        shape = DesignTokens.radiusSm,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Share", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        if (conversionState is ConversionState.Error) {
            WorkstationErrorBanner(
                title = "Sticker Encoding Failed",
                message = (conversionState as ConversionState.Error).error
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
