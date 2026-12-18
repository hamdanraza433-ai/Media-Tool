package com.mediaflow.downloader.ui.news

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mediaflow.downloader.util.MediaStoreUtils
import com.mediaflow.downloader.util.fakegen.ExportAspectRatio
import com.mediaflow.downloader.util.fakegen.FakeExportFormat
import com.mediaflow.downloader.util.news.*

@Composable
fun NewsToolsScreen(
    modifier: Modifier = Modifier,
    viewModel: NewsMockupViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsState()
    val canUndo by viewModel.canUndo.collectAsState()
    val canRedo by viewModel.canRedo.collectAsState()
    val savedPresets by viewModel.savedPresets.collectAsState()
    val exportState by viewModel.exportState.collectAsState()

    var editorTab by remember { mutableIntStateOf(0) } // 0=Copy, 1=Branding, 2=Style, 3=Media, 4=Saved Drafts
    var showFullPreview by remember { mutableStateOf(false) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { viewModel.updateBranding { b -> b.copy(logoUri = it.toString()) } }
    }
    val mainPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { viewModel.updateMedia { m -> m.copy(mainPhotoUri = it.toString()) } }
    }
    val insetPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            viewModel.updateMedia { m -> m.copy(insetPhotoUri = it.toString()) }
            viewModel.updateVisibility { v -> v.copy(showInsetPhoto = true) }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Mode Switcher + Undo/Redo/Randomize/Reset Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NewsMode.entries.forEach { mode ->
                FilterChip(
                    selected = state.mode == mode,
                    onClick = { viewModel.switchMode(mode) },
                    label = { Text(mode.title, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) }
                )
            }
        }

        // Templates Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NewsTemplate.entries.forEach { tmpl ->
                FilterChip(
                    selected = state.template == tmpl,
                    onClick = { viewModel.applyTemplate(tmpl) },
                    label = { Text(tmpl.title, fontSize = 11.sp) }
                )
            }
        }

        // Action strip: Undo, Redo, Random Sample, Reset
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row {
                IconButton(onClick = { viewModel.undo() }, enabled = canUndo) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                }
                IconButton(onClick = { viewModel.redo() }, enabled = canRedo) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { viewModel.randomizeSample() }) {
                    Icon(Icons.Default.Casino, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Sample Fill", fontSize = 11.5.sp)
                }
                IconButton(onClick = {
                    viewModel.resetAll()
                    Toast.makeText(context, "Reset template", Toast.LENGTH_SHORT).show()
                }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset")
                }
            }
        }

        // 2. Live Preview + Export & Aspect Controls
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Live ${state.mode.title}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    TextButton(onClick = { showFullPreview = true }) {
                        Icon(Icons.Default.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Full View", fontSize = 12.sp)
                    }
                }

                NewsLivePreview(
                    state = state,
                    modifier = Modifier.width(if (state.aspectRatio == ExportAspectRatio.LANDSCAPE_16_9) 280.dp else 220.dp),
                    onPreviewClick = { showFullPreview = true }
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Aspect Ratio + Watermark + Scale row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExportAspectRatio.entries.forEach { ratio ->
                        FilterChip(
                            selected = state.aspectRatio == ratio,
                            onClick = { viewModel.updateState { it.copy(aspectRatio = ratio) } },
                            label = { Text(ratio.title, fontSize = 11.sp) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Watermark", fontSize = 12.sp)
                        Spacer(modifier = Modifier.width(4.dp))
                        Switch(
                            checked = state.showWatermark,
                            onCheckedChange = { w -> viewModel.updateState { it.copy(showWatermark = w) } }
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("1.5x Ultra HD", fontSize = 12.sp)
                        Spacer(modifier = Modifier.width(4.dp))
                        Switch(
                            checked = state.highScaleExport,
                            onCheckedChange = { hs -> viewModel.updateState { it.copy(highScaleExport = hs) } }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FakeExportFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = state.exportFormat == fmt,
                            onClick = { viewModel.updateState { it.copy(exportFormat = fmt) } },
                            label = { Text(fmt.name, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        )
                    }

                    Button(
                        onClick = { viewModel.exportMockup(state.exportFormat) },
                        enabled = exportState !is NewsExportState.Exporting,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF991B1B)),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (exportState is NewsExportState.Exporting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Rendering...", fontSize = 12.sp)
                        } else {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save ${state.exportFormat.name}", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                when (val es = exportState) {
                    is NewsExportState.Success -> {
                        Spacer(modifier = Modifier.height(8.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(es.details, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { MediaStoreUtils.openMediaFile(context, es.outputUri.toString(), state.exportFormat.mimeType) }, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("View", fontSize = 12.sp)
                                    }
                                    OutlinedButton(onClick = { MediaStoreUtils.shareMediaFile(context, es.outputUri.toString(), state.exportFormat.mimeType, "Share News Page") }, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Share", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                    is NewsExportState.Error -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(es.message, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                        }
                    }
                    else -> Unit
                }
            }
        }

        // 3. Editor Tabs
        val tabs = listOf("Headlines & Copy", "Branding", "Fonts & Colors", "Media & Sections", "Saved Presets")
        PrimaryScrollableTabRow(selectedTabIndex = editorTab, edgePadding = 0.dp) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = editorTab == idx,
                    onClick = { editorTab = idx },
                    text = { Text(title, fontSize = 12.sp) }
                )
            }
        }

        when (editorTab) {
            0 -> NewsCopyEditorTab(state, viewModel)
            1 -> NewsBrandingEditorTab(state, viewModel) { logoPicker.launch("image/*") }
            2 -> NewsStyleColorsEditorTab(state, viewModel)
            3 -> NewsMediaSectionsEditorTab(state, viewModel, { mainPhotoPicker.launch("image/*") }, { insetPhotoPicker.launch("image/*") })
            4 -> NewsSavedDraftsTab(savedPresets, viewModel)
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showFullPreview) {
        Dialog(onDismissRequest = { showFullPreview = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                NewsLivePreview(state = state, modifier = Modifier.fillMaxWidth(0.95f))
                IconButton(
                    onClick = { showFullPreview = false },
                    modifier = Modifier.align(Alignment.TopEnd).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f))
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun NewsCopyEditorTab(state: NewsMockupState, viewModel: NewsMockupViewModel) {
    var newPara by remember { mutableStateOf("") }
    var newFact by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("BREAKING", "EXCLUSIVE", "OPINION", "TECH", "WORLD").forEach { tag ->
                FilterChip(
                    selected = state.kickerTag == tag,
                    onClick = { viewModel.updateState { it.copy(kickerTag = tag) } },
                    label = { Text(tag, fontSize = 11.sp) }
                )
            }
        }

        OutlinedTextField(
            value = state.kickerTag,
            onValueChange = { k -> viewModel.updateState { it.copy(kickerTag = k) } },
            label = { Text("Kicker / Category Tag") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = state.headline,
            onValueChange = { h -> viewModel.updateState { it.copy(headline = h) } },
            label = { Text("Main Headline") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = state.subheadline,
            onValueChange = { s -> viewModel.updateState { it.copy(subheadline = s) } },
            label = { Text("Deck / Subheadline") },
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = state.dateline,
                onValueChange = { d -> viewModel.updateState { it.copy(dateline = d) } },
                label = { Text("Dateline") },
                singleLine = true,
                modifier = Modifier.weight(0.7f)
            )
            OutlinedTextField(
                value = state.byline,
                onValueChange = { b -> viewModel.updateState { it.copy(byline = b) } },
                label = { Text("Byline / Reporter") },
                singleLine = true,
                modifier = Modifier.weight(1.3f)
            )
        }

        Text("Body Columns: ${state.bodyColumns}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 2, 3).forEach { cols ->
                FilterChip(
                    selected = state.bodyColumns == cols,
                    onClick = { viewModel.updateState { it.copy(bodyColumns = cols) } },
                    label = { Text("$cols Col${if (cols > 1) "s" else ""}", fontSize = 12.sp) }
                )
            }
        }

        Text("Article Paragraphs (${state.bodyParagraphs.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        state.bodyParagraphs.forEachIndexed { idx, para ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                Column(modifier = Modifier.padding(8.dp)) {
                    OutlinedTextField(
                        value = para,
                        onValueChange = { updated -> viewModel.updateParagraph(idx, updated) },
                        label = { Text("Paragraph ${idx + 1}") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        IconButton(onClick = { viewModel.moveParagraph(idx, -1) }, enabled = idx > 0) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { viewModel.moveParagraph(idx, 1) }, enabled = idx < state.bodyParagraphs.lastIndex) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { viewModel.deleteParagraph(idx) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = newPara, onValueChange = { newPara = it }, label = { Text("Add Paragraph") }, modifier = Modifier.weight(1f))
            Button(onClick = { viewModel.addParagraph(newPara); newPara = "" }) { Text("Add") }
        }

        OutlinedTextField(
            value = state.pullQuote,
            onValueChange = { q -> viewModel.updateState { it.copy(pullQuote = q) } },
            label = { Text("Pull Quote Callout") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = state.bottomTickerText,
            onValueChange = { t -> viewModel.updateState { it.copy(bottomTickerText = t) } },
            label = { Text("Bottom News Ticker Text") },
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = state.sidebarTitle,
            onValueChange = { t -> viewModel.updateState { it.copy(sidebarTitle = t) } },
            label = { Text("Sidebar Box Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = newFact, onValueChange = { newFact = it }, label = { Text("Add Quick Fact Point") }, modifier = Modifier.weight(1f))
            Button(onClick = { viewModel.addSidebarPoint(newFact); newFact = "" }) { Text("Add") }
        }
        state.sidebarPoints.forEachIndexed { idx, pt ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("• $pt", modifier = Modifier.weight(1f), fontSize = 12.sp)
                IconButton(onClick = { viewModel.deleteSidebarPoint(idx) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun NewsBrandingEditorTab(state: NewsMockupState, viewModel: NewsMockupViewModel, onPickLogo: () -> Unit) {
    val b = state.branding
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onPickLogo, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (b.logoUri != null) "Change Crest / Logo" else "Upload Crest / Logo")
            }
            if (b.logoUri != null) {
                OutlinedButton(onClick = { viewModel.updateBranding { it.copy(logoUri = null) } }) { Text("Clear") }
            }
        }
        OutlinedTextField(value = b.publicationName, onValueChange = { v -> viewModel.updateBranding { it.copy(publicationName = v) } }, label = { Text("Newspaper / Channel Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = b.tagline, onValueChange = { v -> viewModel.updateBranding { it.copy(tagline = v) } }, label = { Text("Tagline / Motto") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(value = b.editionVolume, onValueChange = { v -> viewModel.updateBranding { it.copy(editionVolume = v) } }, label = { Text("Vol / Issue") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = b.priceLabel, onValueChange = { v -> viewModel.updateBranding { it.copy(priceLabel = v) } }, label = { Text("Price") }, singleLine = true, modifier = Modifier.weight(0.6f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(value = b.dateText, onValueChange = { v -> viewModel.updateBranding { it.copy(dateText = v) } }, label = { Text("Date") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = b.locationText, onValueChange = { v -> viewModel.updateBranding { it.copy(locationText = v) } }, label = { Text("Location") }, singleLine = true, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun NewsStyleColorsEditorTab(state: NewsMockupState, viewModel: NewsMockupViewModel) {
    val t = state.typography
    val c = state.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Preset Color Themes", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NewsColorThemePreset.entries.forEach { preset ->
                FilterChip(
                    selected = c.paperBgArgb == preset.paperBgArgb && c.primaryBrandArgb == preset.primaryBrandArgb,
                    onClick = { viewModel.applyColorTheme(preset) },
                    label = { Text(preset.title, fontSize = 11.5.sp) }
                )
            }
        }

        Text("Custom Brand, Accent & Paper Tint", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        ColorSwatchRow("Primary", listOf(0xFF111827L, 0xFF065F46L, 0xFF1D4ED8L, 0xFF7C2D12L, 0xFF4C1D95L), c.primaryBrandArgb) { clr ->
            viewModel.updateColors { it.copy(primaryBrandArgb = clr) }
        }
        ColorSwatchRow("Breaking Accent", listOf(0xFF991B1BL, 0xFFDC2626L, 0xFFD97706L, 0xFFE11D48L, 0xFF0284C7L), c.breakingAccentArgb) { clr ->
            viewModel.updateColors { it.copy(breakingAccentArgb = clr, badgeColorArgb = clr) }
        }
        ColorSwatchRow("Paper Background", listOf(0xFFF6F1E7L, 0xFFFFFFFFL, 0xFFFFFBF2L, 0xFFF1F5F9L, 0xFF111827L), c.paperBgArgb) { clr ->
            val autoText = if (clr == 0xFF111827L) 0xFFF9FAFBL else 0xFF111827L
            viewModel.updateColors { it.copy(paperBgArgb = clr, textColorArgb = autoText) }
        }

        Text("Headline Font Family", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NewsFontFamily.entries.forEach { f ->
                FilterChip(selected = t.headlineFont == f, onClick = { viewModel.updateTypography { it.copy(headlineFont = f) } }, label = { Text(f.title, fontSize = 11.sp) })
            }
        }

        Text("Body Font Family", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NewsFontFamily.entries.forEach { f ->
                FilterChip(selected = t.bodyFont == f, onClick = { viewModel.updateTypography { it.copy(bodyFont = f) } }, label = { Text(f.title, fontSize = 11.sp) })
            }
        }

        Text("Text Alignment (Supports RTL Urdu)", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NewsTextAlign.entries.forEach { al ->
                FilterChip(selected = t.textAlign == al, onClick = { viewModel.updateTypography { it.copy(textAlign = al) } }, label = { Text(al.title, fontSize = 11.5.sp) })
            }
        }

        Text("Headline Scale: ${(t.headlineSizeScale * 100).toInt()}%", fontSize = 12.sp)
        Slider(value = t.headlineSizeScale, onValueChange = { s -> viewModel.updateTypography { it.copy(headlineSizeScale = s) } }, valueRange = 0.75f..1.4f)

        Text("Body Size Scale: ${(t.bodySizeScale * 100).toInt()}%", fontSize = 12.sp)
        Slider(value = t.bodySizeScale, onValueChange = { s -> viewModel.updateTypography { it.copy(bodySizeScale = s) } }, valueRange = 0.8f..1.35f)
    }
}

@Composable
private fun NewsMediaSectionsEditorTab(
    state: NewsMockupState,
    viewModel: NewsMockupViewModel,
    onPickMain: () -> Unit,
    onPickInset: () -> Unit
) {
    val m = state.media
    val v = state.visibility
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onPickMain, modifier = Modifier.weight(1f)) {
                Text(if (m.mainPhotoUri != null) "Change Main Photo" else "Upload Main Photo")
            }
            OutlinedButton(onClick = onPickInset, modifier = Modifier.weight(1f)) {
                Text(if (m.insetPhotoUri != null) "Change Inset" else "Upload Inset Photo")
            }
        }
        Text("Photo Zoom: ${String.format("%.1f", m.mainPhotoZoom)}x", fontSize = 12.sp)
        Slider(value = m.mainPhotoZoom, onValueChange = { z -> viewModel.updateMedia { it.copy(mainPhotoZoom = z) } }, valueRange = 1f..2.5f)
        Text("Horizontal Pan", fontSize = 12.sp)
        Slider(value = m.mainPhotoPanX, onValueChange = { x -> viewModel.updateMedia { it.copy(mainPhotoPanX = x) } }, valueRange = -1f..1f)
        Text("Vertical Pan", fontSize = 12.sp)
        Slider(value = m.mainPhotoPanY, onValueChange = { y -> viewModel.updateMedia { it.copy(mainPhotoPanY = y) } }, valueRange = -1f..1f)

        OutlinedTextField(value = m.photoCaption, onValueChange = { c -> viewModel.updateMedia { it.copy(photoCaption = c) } }, label = { Text("Photo Caption") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = m.photoCredit, onValueChange = { c -> viewModel.updateMedia { it.copy(photoCredit = c) } }, label = { Text("Photo Credit") }, singleLine = true, modifier = Modifier.fillMaxWidth())

        Text("Toggle Layout Sections", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        SectionToggle("Publication Masthead", v.showMasthead) { c -> viewModel.updateVisibility { it.copy(showMasthead = c) } }
        SectionToggle("Main Photo", v.showMainPhoto) { c -> viewModel.updateVisibility { it.copy(showMainPhoto = c) } }
        SectionToggle("Inset Corner Photo", v.showInsetPhoto) { c -> viewModel.updateVisibility { it.copy(showInsetPhoto = c) } }
        SectionToggle("Sidebar Quick Facts Box", v.showSidebarFacts) { c -> viewModel.updateVisibility { it.copy(showSidebarFacts = c) } }
        SectionToggle("Pull Quote Callout", v.showPullQuote) { c -> viewModel.updateVisibility { it.copy(showPullQuote = c) } }
        SectionToggle("Bottom Ticker Strip", v.showTicker) { c -> viewModel.updateVisibility { it.copy(showTicker = c) } }
    }
}

@Composable
private fun NewsSavedDraftsTab(savedPresets: List<SavedNewsPreset>, viewModel: NewsMockupViewModel) {
    var presetName by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Save Current Branding, Colors & Layout as Reusable Preset", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = presetName, onValueChange = { presetName = it }, label = { Text("Preset Name") }, singleLine = true, modifier = Modifier.weight(1f))
            Button(onClick = { viewModel.saveCurrentAsPreset(presetName); presetName = "" }) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Save")
            }
        }
        if (savedPresets.isEmpty()) {
            Text("No saved presets yet.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        savedPresets.forEach { preset ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(preset.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("${preset.state.template.title} • ${preset.state.branding.publicationName}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(onClick = { viewModel.loadPreset(preset) }) { Text("Load", fontSize = 11.sp) }
                    IconButton(onClick = { viewModel.deleteSavedPreset(preset.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(17.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionToggle(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 13.sp)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ColorSwatchRow(label: String, palette: List<Long>, selected: Long, onSelect: (Long) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            palette.forEach { argb ->
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(if (argb == selected) 2.5.dp else 1.dp, if (argb == selected) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                        .clickable { onSelect(argb) }
                )
            }
        }
    }
}

