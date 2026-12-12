package com.mediaflow.downloader.ui.image

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.BrandingWatermark
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.mediaflow.downloader.util.FormatUtils
import com.mediaflow.downloader.util.MediaStoreUtils
import com.mediaflow.downloader.util.image.*

@Composable
fun ImageToolsScreen(
    modifier: Modifier = Modifier,
    viewModel: ImageToolsViewModel = viewModel()
) {
    val activeTool by viewModel.activeTool.collectAsState()

    if (activeTool == null) {
        ToolDirectoryView(
            viewModel = viewModel,
            modifier = modifier
        )
    } else {
        ToolWorkspaceView(
            tool = activeTool!!,
            viewModel = viewModel,
            onBack = { viewModel.selectTool(null) },
            modifier = modifier
        )
    }
}

@Composable
private fun ToolDirectoryView(
    viewModel: ImageToolsViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val recentImages by viewModel.recentDownloadedImages.collectAsState()

    val filteredTools = remember(searchQuery, selectedCategory) {
        ImageToolType.entries.filter { tool ->
            val matchesCategory = selectedCategory == ImageToolCategory.ALL || tool.category == selectedCategory
            val matchesSearch = searchQuery.isBlank() ||
                    tool.title.contains(searchQuery, ignoreCase = true) ||
                    tool.description.contains(searchQuery, ignoreCase = true)
            matchesCategory && matchesSearch
        }
    }

    val singlePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { viewModel.onImageSelected(it) }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Image Processing Studio",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                    )
                    Text(
                        text = "22 Professional offline & AI utilities",
                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                }

                FilledTonalButton(
                    onClick = { singlePicker.launch("image/*") },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open Photo", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.onSearchQueryChanged(it) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search image tools (e.g. compress, AI bg, PDF, crop)") },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchQueryChanged("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                )
            )
        }

        // Category Filter Chips
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(ImageToolCategory.entries) { category ->
                    val isSelected = category == selectedCategory
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.onCategorySelected(category) },
                        label = { Text(category.title, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            }
        }

        // Recent Downloaded Media Photos Quick Strip
        if (recentImages.isNotEmpty() && searchQuery.isBlank()) {
            item {
                Column {
                    Text(
                        text = "Recent Downloaded Images",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(recentImages) { item ->
                            val localUri = item.localUri?.let { Uri.parse(it) }
                            Box(
                                modifier = Modifier
                                    .size(width = 96.dp, height = 72.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable {
                                        localUri?.let {
                                            viewModel.onImageSelected(it)
                                            Toast.makeText(context, "Selected: ${item.fileName}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                            ) {
                                AsyncImage(
                                    model = item.localUri ?: item.thumbnailUrl,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .background(Color.Black.copy(alpha = 0.6f))
                                        .padding(2.dp)
                                ) {
                                    Text(
                                        text = item.fileName,
                                        style = MaterialTheme.typography.labelSmall.copy(color = Color.White, fontSize = 9.sp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Tool Cards
        item {
            Text(
                text = "${filteredTools.size} Tools Available",
                style = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
            )
        }

        items(filteredTools) { tool ->
            ToolDirectoryCard(tool = tool, onClick = { viewModel.selectTool(tool) })
        }
    }
}

@Composable
private fun ToolDirectoryCard(
    tool: ImageToolType,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = getToolIcon(tool.iconName),
                    contentDescription = tool.title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = tool.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    if (tool.badge != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.tertiary
                        ) {
                            Text(
                                text = tool.badge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.onTertiary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = tool.description,
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ToolWorkspaceView(
    tool: ImageToolType,
    viewModel: ImageToolsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    val selectedUri by viewModel.selectedImageUri.collectAsState()
    val selectedBitmap by viewModel.selectedImageBitmap.collectAsState()
    val secondaryUri by viewModel.secondaryImageUri.collectAsState()
    val multiUris by viewModel.multiImageUris.collectAsState()
    val executionState by viewModel.executionState.collectAsState()

    // File pickers
    val singleImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { viewModel.onImageSelected(it) }
    }
    val secondaryImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { viewModel.onSecondaryImageSelected(it) }
    }
    val multiImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) viewModel.onMultiImagesSelected(uris)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(bottom = 24.dp)
    ) {
        // Workspace Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(
                    text = tool.title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = tool.category.title,
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.primary)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Tool Mode Image Picker Zone
        if (tool == ImageToolType.BATCH_STUDIO || tool == ImageToolType.IMAGE_TO_PDF || tool == ImageToolType.DUPLICATE_DETECTOR) {
            MultiImageSelectionCard(
                multiUris = multiUris,
                onPickMultiple = { multiImagePicker.launch("image/*") }
            )
        } else {
            SingleImageSelectionCard(
                selectedUri = selectedUri,
                selectedBitmap = selectedBitmap,
                onPickImage = { singleImagePicker.launch("image/*") }
            )
        }

        // Secondary image picker for Background Replacement & Image Comparison
        if (tool == ImageToolType.BG_IMAGE_REPLACE || tool == ImageToolType.IMAGE_COMPARISON) {
            Spacer(modifier = Modifier.height(10.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (tool == ImageToolType.IMAGE_COMPARISON) "Second Image (After)" else "Background Image",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (secondaryUri != null) "Selected: ${secondaryUri!!.lastPathSegment}" else "Select second image",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilledTonalButton(onClick = { secondaryImagePicker.launch("image/*") }) {
                        Text(if (tool == ImageToolType.IMAGE_COMPARISON) "Pick 2nd" else "Pick BG")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Tool Parameters Card
        ToolParametersSection(tool = tool, viewModel = viewModel)

        Spacer(modifier = Modifier.height(18.dp))

        // Action Button (hidden for purely interactive Image Comparison)
        if (tool != ImageToolType.IMAGE_COMPARISON) {
            val canExecute = when (tool) {
                ImageToolType.BATCH_STUDIO -> multiUris.isNotEmpty()
                ImageToolType.IMAGE_TO_PDF -> multiUris.isNotEmpty() || selectedUri != null
                ImageToolType.DUPLICATE_DETECTOR -> multiUris.size >= 2
                ImageToolType.BASE64 -> selectedUri != null || viewModel.base64Input.collectAsState().value.isNotBlank()
                else -> selectedUri != null
            }

            Button(
                onClick = { viewModel.executeCurrentTool() },
                enabled = canExecute && executionState !is ToolExecutionState.Processing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (executionState is ToolExecutionState.Processing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text((executionState as ToolExecutionState.Processing).progressMessage)
                } else {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when (tool) {
                            ImageToolType.EXIF_VIEWER -> "READ METADATA"
                            ImageToolType.COLOR_PICKER -> "EXTRACT PALETTE"
                            ImageToolType.DUPLICATE_DETECTOR -> "SCAN DUPLICATES"
                            ImageToolType.BATCH_STUDIO -> "START BATCH PROCESSING"
                            else -> "APPLY & PROCESS"
                        },
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Execution Results View
        ExecutionResultSection(
            state = executionState,
            viewModel = viewModel
        )
    }
}

@Composable
private fun SingleImageSelectionCard(
    selectedUri: Uri?,
    selectedBitmap: Bitmap?,
    onPickImage: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        if (selectedUri != null) {
            Column(modifier = Modifier.padding(12.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = selectedUri,
                        contentDescription = "Selected Image",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedUri.lastPathSegment ?: "Selected Image",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (selectedBitmap != null) {
                            Text(
                                text = "${selectedBitmap.width} × ${selectedBitmap.height} px",
                                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                            )
                        }
                    }

                    OutlinedButton(onClick = onPickImage, shape = RoundedCornerShape(8.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Change", fontSize = 12.sp)
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPickImage() }
                    .padding(vertical = 36.dp, horizontal = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.AddPhotoAlternate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Choose an image to get started",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Supports JPG, PNG, WEBP, BMP, SVG, TIFF & HEIC",
                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                }
            }
        }
    }
}

@Composable
private fun MultiImageSelectionCard(
    multiUris: List<Uri>,
    onPickMultiple: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${multiUris.size} Images Selected",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = if (multiUris.isEmpty()) "Select multiple images to batch process" else "Ready to process batch",
                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                }

                FilledTonalButton(onClick = onPickMultiple, shape = RoundedCornerShape(10.dp)) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (multiUris.isEmpty()) "Select Images" else "Add More")
                }
            }

            if (multiUris.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(multiUris) { uri ->
                        Box(
                            modifier = Modifier
                                .size(70.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            AsyncImage(
                                model = uri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolParametersSection(
    tool: ImageToolType,
    viewModel: ImageToolsViewModel
) {
    val targetFormat by viewModel.targetFormat.collectAsState()
    val compressFormat by viewModel.compressFormat.collectAsState()
    val qualityPercent by viewModel.qualityPercent.collectAsState()
    val resizeMode by viewModel.resizeMode.collectAsState()
    val resizeW by viewModel.resizeWidth.collectAsState()
    val resizeH by viewModel.resizeHeight.collectAsState()
    val resizePct by viewModel.resizePercent.collectAsState()
    val targetKb by viewModel.targetSizeKb.collectAsState()
    val maintainAspect by viewModel.maintainAspect.collectAsState()
    val cropPreset by viewModel.cropPreset.collectAsState()
    val blurSharpenMode by viewModel.blurSharpenMode.collectAsState()
    val blurRadius by viewModel.blurRadius.collectAsState()
    val sharpenIntensity by viewModel.sharpenIntensity.collectAsState()
    val rotateAngle by viewModel.rotateAngle.collectAsState()
    val flipH by viewModel.flipHorizontal.collectAsState()
    val flipV by viewModel.flipVertical.collectAsState()
    val watermarkText by viewModel.watermarkText.collectAsState()
    val watermarkPos by viewModel.watermarkPosition.collectAsState()
    val watermarkPill by viewModel.watermarkPill.collectAsState()
    val watermarkAlpha by viewModel.watermarkAlpha.collectAsState()
    val borderWidth by viewModel.borderWidth.collectAsState()
    val borderColor by viewModel.borderColor.collectAsState()
    val cornerRadius by viewModel.cornerRadius.collectAsState()
    val brightness by viewModel.brightnessValue.collectAsState()
    val contrast by viewModel.contrastValue.collectAsState()
    val applyGrayscale by viewModel.applyGrayscale.collectAsState()
    val chromaTolerance by viewModel.chromaTolerance.collectAsState()
    val chromaColor by viewModel.chromaColor.collectAsState()
    val newBgColor by viewModel.newBgColor.collectAsState()
    val upscaleFactor by viewModel.upscaleFactor.collectAsState()
    val base64Input by viewModel.base64Input.collectAsState()
    val batchOp by viewModel.batchOperation.collectAsState()

    val colorSwatches = remember {
        listOf(
            android.graphics.Color.WHITE to "White",
            android.graphics.Color.BLACK to "Black",
            android.graphics.Color.GREEN to "Green",
            android.graphics.Color.BLUE to "Blue",
            android.graphics.Color.RED to "Red",
            android.graphics.Color.YELLOW to "Yellow",
            android.graphics.Color.GRAY to "Gray"
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Tool Options & Settings",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )

            Spacer(modifier = Modifier.height(10.dp))

            when (tool) {
                ImageToolType.CONVERT_FORMAT -> {
                    Text("Select Target Format:", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(
                            listOf(
                                SupportedImageFormat.JPG,
                                SupportedImageFormat.PNG,
                                SupportedImageFormat.WEBP,
                                SupportedImageFormat.BMP,
                                SupportedImageFormat.PDF
                            )
                        ) { fmt ->
                            FilterChip(
                                selected = targetFormat == fmt,
                                onClick = { viewModel.targetFormat.value = fmt },
                                label = { Text(fmt.displayName) }
                            )
                        }
                    }
                    if (targetFormat == SupportedImageFormat.JPG || targetFormat == SupportedImageFormat.WEBP) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Quality: $qualityPercent%", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = qualityPercent.toFloat(),
                            onValueChange = { viewModel.qualityPercent.value = it.toInt() },
                            valueRange = 10f..100f
                        )
                    }
                }

                ImageToolType.COMPRESS -> {
                    Text("Output Format:", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(SupportedImageFormat.JPG, SupportedImageFormat.WEBP).forEach { fmt ->
                            FilterChip(
                                selected = compressFormat == fmt,
                                onClick = { viewModel.compressFormat.value = fmt },
                                label = { Text(fmt.displayName) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Compression Quality: $qualityPercent%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = qualityPercent.toFloat(),
                        onValueChange = { viewModel.qualityPercent.value = it.toInt() },
                        valueRange = 10f..100f
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = qualityPercent == 40, onClick = { viewModel.qualityPercent.value = 40 }, label = { Text("Small (40%)") })
                        FilterChip(selected = qualityPercent == 70, onClick = { viewModel.qualityPercent.value = 70 }, label = { Text("Balanced (70%)") })
                        FilterChip(selected = qualityPercent == 90, onClick = { viewModel.qualityPercent.value = 90 }, label = { Text("High (90%)") })
                    }
                }

                ImageToolType.RESIZE -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "Dimensions", 1 to "Percentage", 2 to "Target KB").forEach { (m, label) ->
                            FilterChip(
                                selected = resizeMode == m,
                                onClick = { viewModel.resizeMode.value = m },
                                label = { Text(label, fontSize = 12.sp) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    when (resizeMode) {
                        1 -> {
                            Text("Scale Percentage: $resizePct%", style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = resizePct.toFloat(),
                                onValueChange = { viewModel.resizePercent.value = it.toInt() },
                                valueRange = 10f..200f
                            )
                        }
                        2 -> {
                            Text("Max Target File Size: $targetKb KB", style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = targetKb.toFloat().coerceIn(20f, 2000f),
                                onValueChange = { viewModel.targetSizeKb.value = it.toInt() },
                                valueRange = 20f..2000f
                            )
                        }
                        else -> {
                            var widthText by remember(resizeW) { mutableStateOf(resizeW.toString()) }
                            var heightText by remember(resizeH) { mutableStateOf(resizeH.toString()) }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = widthText,
                                    onValueChange = { input ->
                                        widthText = input.filter { it.isDigit() }
                                        val w = widthText.toIntOrNull()
                                        if (w != null && w > 0) {
                                            viewModel.resizeWidth.value = w
                                            if (maintainAspect && viewModel.selectedImageBitmap.value != null) {
                                                val bmp = viewModel.selectedImageBitmap.value!!
                                                val ratio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                                                val newH = (w / ratio).toInt().coerceAtLeast(1)
                                                viewModel.resizeHeight.value = newH
                                                heightText = newH.toString()
                                            }
                                        }
                                    },
                                    label = { Text("Width (px)") },
                                    modifier = Modifier.weight(1f),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                                OutlinedTextField(
                                    value = heightText,
                                    onValueChange = { input ->
                                        heightText = input.filter { it.isDigit() }
                                        val h = heightText.toIntOrNull()
                                        if (h != null && h > 0) {
                                            viewModel.resizeHeight.value = h
                                            if (maintainAspect && viewModel.selectedImageBitmap.value != null) {
                                                val bmp = viewModel.selectedImageBitmap.value!!
                                                val ratio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                                                val newW = (h * ratio).toInt().coerceAtLeast(1)
                                                viewModel.resizeWidth.value = newW
                                                widthText = newW.toString()
                                            }
                                        }
                                    },
                                    label = { Text("Height (px)") },
                                    modifier = Modifier.weight(1f),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = maintainAspect, onCheckedChange = { viewModel.maintainAspect.value = it })
                                Text("Maintain Aspect Ratio", style = MaterialTheme.typography.bodyMedium)
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Text("Presets:", style = MaterialTheme.typography.labelMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(ResizePreset.entries.filter { it != ResizePreset.CUSTOM }) { preset ->
                                    FilterChip(
                                        selected = resizeW == preset.width && resizeH == preset.height,
                                        onClick = {
                                            viewModel.resizeWidth.value = preset.width
                                            viewModel.resizeHeight.value = preset.height
                                        },
                                        label = { Text(preset.label, fontSize = 11.sp) }
                                    )
                                }
                            }
                        }
                    }
                }

                ImageToolType.CROP -> {
                    Text("Crop Aspect Ratio (Centered):", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ImageCropPreset.entries) { cp ->
                            FilterChip(
                                selected = cropPreset == cp,
                                onClick = { viewModel.cropPreset.value = cp },
                                label = { Text(cp.label, fontSize = 12.sp) }
                            )
                        }
                    }
                }

                ImageToolType.AI_REMOVE_BG -> {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Runs completely on-device using Google ML Kit neural segmentation. Strips the background cleanly to a transparent PNG.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                ImageToolType.COLOR_KEY_TRANSPARENT -> {
                    Text("Target Background Color to Remove:", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(colorSwatches) { (colorVal, label) ->
                            FilterChip(
                                selected = chromaColor == colorVal,
                                onClick = { viewModel.chromaColor.value = colorVal },
                                label = { Text(label, fontSize = 12.sp) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Color Tolerance: ${(chromaTolerance * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = chromaTolerance,
                        onValueChange = { viewModel.chromaTolerance.value = it },
                        valueRange = 0.05f..0.45f
                    )
                }

                ImageToolType.BG_COLOR_CHANGE -> {
                    Text("Solid Background Color:", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(colorSwatches) { (colorVal, label) ->
                            FilterChip(
                                selected = newBgColor == colorVal,
                                onClick = { viewModel.newBgColor.value = colorVal },
                                label = { Text(label, fontSize = 12.sp) }
                            )
                        }
                    }
                }

                ImageToolType.ROTATE_FLIP -> {
                    Text("Rotation Angle: ${rotateAngle.toInt()}°", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0f to "None", 90f to "90°", 180f to "180°", 270f to "270°").forEach { (deg, lbl) ->
                            FilterChip(
                                selected = rotateAngle == deg,
                                onClick = { viewModel.rotateAngle.value = deg },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = flipH, onCheckedChange = { viewModel.flipHorizontal.value = it })
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Flip Horizontally", style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = flipV, onCheckedChange = { viewModel.flipVertical.value = it })
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Flip Vertically", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                ImageToolType.BLUR_SHARPEN -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = blurSharpenMode == 0, onClick = { viewModel.blurSharpenMode.value = 0 }, label = { Text("Gaussian Blur") })
                        FilterChip(selected = blurSharpenMode == 1, onClick = { viewModel.blurSharpenMode.value = 1 }, label = { Text("Edge Sharpen") })
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (blurSharpenMode == 0) {
                        Text("Gaussian Blur Radius: $blurRadius px", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = blurRadius.toFloat(),
                            onValueChange = { viewModel.blurRadius.value = it.toInt() },
                            valueRange = 1f..40f
                        )
                    } else {
                        Text("Sharpen Intensity: ${String.format("%.1f", sharpenIntensity)}x", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = sharpenIntensity,
                            onValueChange = { viewModel.sharpenIntensity.value = it },
                            valueRange = 0.2f..2.5f
                        )
                    }
                }

                ImageToolType.WATERMARK_TEXT -> {
                    OutlinedTextField(
                        value = watermarkText,
                        onValueChange = { viewModel.watermarkText.value = it },
                        label = { Text("Watermark Text") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Position:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(WatermarkPosition.entries) { pos ->
                            FilterChip(
                                selected = watermarkPos == pos,
                                onClick = { viewModel.watermarkPosition.value = pos },
                                label = { Text(pos.name.replace("_", " "), fontSize = 11.sp) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Opacity: ${(watermarkAlpha * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = watermarkAlpha,
                        onValueChange = { viewModel.watermarkAlpha.value = it },
                        valueRange = 0.2f..1.0f
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = watermarkPill, onCheckedChange = { viewModel.watermarkPill.value = it })
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Background Pill Badge", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                ImageToolType.BORDER_CORNERS -> {
                    Text("Border Width: $borderWidth px", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = borderWidth.toFloat(),
                        onValueChange = { viewModel.borderWidth.value = it.toInt() },
                        valueRange = 0f..60f
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Corner Radius: ${cornerRadius.toInt()} px", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = cornerRadius,
                        onValueChange = { viewModel.cornerRadius.value = it },
                        valueRange = 0f..120f
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Border Color:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(colorSwatches) { (colorVal, label) ->
                            FilterChip(
                                selected = borderColor == colorVal,
                                onClick = { viewModel.borderColor.value = colorVal },
                                label = { Text(label, fontSize = 12.sp) }
                            )
                        }
                    }
                }

                ImageToolType.ADJUST_COLORS -> {
                    Text("Brightness: ${brightness.toInt()}", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = brightness,
                        onValueChange = { viewModel.brightnessValue.value = it },
                        valueRange = -80f..80f
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Contrast: ${contrast.toInt()}", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = contrast,
                        onValueChange = { viewModel.contrastValue.value = it },
                        valueRange = -80f..80f
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = applyGrayscale, onCheckedChange = { viewModel.applyGrayscale.value = it })
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Convert to Grayscale (B&W)", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                ImageToolType.UPSCALER -> {
                    Text("Upscale Factor:", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = upscaleFactor == 2, onClick = { viewModel.upscaleFactor.value = 2 }, label = { Text("2x Super-Resolution") })
                        FilterChip(selected = upscaleFactor == 4, onClick = { viewModel.upscaleFactor.value = 4 }, label = { Text("4x Super-Resolution") })
                    }
                }

                ImageToolType.BASE64 -> {
                    OutlinedTextField(
                        value = base64Input,
                        onValueChange = { viewModel.base64Input.value = it },
                        label = { Text("Paste Base64 String to Decode (or leave blank to Encode)") },
                        placeholder = { Text("data:image/png;base64,iVBORw0KGgo...") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 4
                    )
                }

                ImageToolType.IMAGE_COMPARISON -> {
                    val primaryUri by viewModel.selectedImageUri.collectAsState()
                    val secUri by viewModel.secondaryImageUri.collectAsState()
                    var splitRatio by remember { mutableFloatStateOf(0.5f) }
                    if (primaryUri != null && secUri != null) {
                        Text("Drag slider to compare Before / After (${(splitRatio * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Box(modifier = Modifier.weight(splitRatio.coerceIn(0.05f, 0.95f)).fillMaxHeight()) {
                                AsyncImage(
                                    model = primaryUri,
                                    contentDescription = "Before",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(modifier = Modifier.width(2.dp).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
                            Box(modifier = Modifier.weight((1f - splitRatio).coerceIn(0.05f, 0.95f)).fillMaxHeight()) {
                                AsyncImage(
                                    model = secUri,
                                    contentDescription = "After",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Slider(
                            value = splitRatio,
                            onValueChange = { splitRatio = it },
                            valueRange = 0.05f..0.95f
                        )
                    } else {
                        Text("Pick both a first image and a second image above to compare side-by-side.")
                    }
                }

                ImageToolType.BATCH_STUDIO -> {
                    Text("Select Batch Operation:", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BatchOperationType.entries) { op ->
                            FilterChip(
                                selected = batchOp == op,
                                onClick = { viewModel.batchOperation.value = op },
                                label = { Text(op.title, fontSize = 12.sp) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    when (batchOp) {
                        BatchOperationType.CONVERT -> {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf(SupportedImageFormat.JPG, SupportedImageFormat.PNG, SupportedImageFormat.WEBP, SupportedImageFormat.BMP)) { fmt ->
                                    FilterChip(
                                        selected = targetFormat == fmt,
                                        onClick = { viewModel.targetFormat.value = fmt },
                                        label = { Text(fmt.displayName, fontSize = 12.sp) }
                                    )
                                }
                            }
                        }
                        BatchOperationType.COMPRESS -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(SupportedImageFormat.JPG, SupportedImageFormat.WEBP).forEach { fmt ->
                                    FilterChip(
                                        selected = compressFormat == fmt,
                                        onClick = { viewModel.compressFormat.value = fmt },
                                        label = { Text(fmt.displayName, fontSize = 12.sp) }
                                    )
                                }
                            }
                            Text("Quality: $qualityPercent%", style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = qualityPercent.toFloat(),
                                onValueChange = { viewModel.qualityPercent.value = it.toInt() },
                                valueRange = 10f..100f
                            )
                        }
                        BatchOperationType.RESIZE -> {
                            Text("Scale: $resizePct%", style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = resizePct.toFloat(),
                                onValueChange = { viewModel.resizePercent.value = it.toInt() },
                                valueRange = 10f..200f
                            )
                        }
                        else -> {}
                    }
                }

                else -> {
                    Text("Ready to process selected image with high quality settings.")
                }
            }
        }
    }
}

@Composable
private fun ExecutionResultSection(
    state: ToolExecutionState,
    viewModel: ImageToolsViewModel
) {
    val context = LocalContext.current
    val metadata by viewModel.metadataInfo.collectAsState()
    val dominantColors by viewModel.dominantColors.collectAsState()
    val duplicates by viewModel.duplicateMatches.collectAsState()
    val hasScannedDuplicates by viewModel.hasScannedDuplicates.collectAsState()
    val generatedBase64 by viewModel.generatedBase64.collectAsState()
    val batchState by viewModel.batchState.collectAsState()

    // 1. Success Card
    if (state is ToolExecutionState.Success) {
        val resolvedMime = context.contentResolver.getType(state.outputUri)
            ?: MediaStoreUtils.getMimeTypeForFileName(MediaStoreUtils.getFileNameFromUri(context, state.outputUri))
        val isPdfOutput = resolvedMime == "application/pdf" || state.outputUri.toString().endsWith(".pdf", ignoreCase = true)

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Processing Complete!", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(state.details, style = MaterialTheme.typography.bodySmall)

                Spacer(modifier = Modifier.height(10.dp))

                // Result Preview if available
                if (isPdfOutput) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = MediaStoreUtils.getFileNameFromUri(context, state.outputUri),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = state.outputUri,
                            contentDescription = "Processed Image",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    FilledTonalButton(
                        onClick = {
                            MediaStoreUtils.openMediaFile(context, state.outputUri.toString(), resolvedMime)
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open")
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        onClick = {
                            MediaStoreUtils.shareMediaFile(context, state.outputUri.toString(), resolvedMime, "MediaFlow Output")
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }
        }
    }

    // 2. Error Card
    if (state is ToolExecutionState.Error) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f))
        ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.width(10.dp))
                Text(state.message, color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
    }

    // 3. EXIF Info Table
    if (metadata != null) {
        Spacer(modifier = Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Image Metadata & EXIF", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))

                MetaRow("File Name", metadata!!.fileName)
                MetaRow("File Size", metadata!!.fileSizeFormatted)
                MetaRow("Dimensions", "${metadata!!.width} × ${metadata!!.height} px")
                MetaRow("Format / MIME", "${metadata!!.format} (${metadata!!.mimeType})")
                metadata!!.cameraMake?.let { MetaRow("Camera Make", it) }
                metadata!!.cameraModel?.let { MetaRow("Camera Model", it) }
                metadata!!.iso?.let { MetaRow("ISO Speed", it) }
                metadata!!.exposureTime?.let { MetaRow("Exposure Time", it) }
                metadata!!.fNumber?.let { MetaRow("Aperture", "f/$it") }
                metadata!!.dateTime?.let { MetaRow("Date Taken", it) }
                if (metadata!!.latitude != null && metadata!!.longitude != null) {
                    MetaRow("GPS Location", "${metadata!!.latitude}, ${metadata!!.longitude}")
                }
            }
        }
    }

    // 4. Dominant Colors Palette
    if (dominantColors.isNotEmpty()) {
        Spacer(modifier = Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Dominant Color Palette", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))

                dominantColors.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(item.colorInt))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(item.hexCode, fontWeight = FontWeight.Bold)
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${String.format("%.1f", item.percentage)}%", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            IconButton(onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Hex Color", item.hexCode))
                                Toast.makeText(context, "Copied ${item.hexCode}", Toast.LENGTH_SHORT).show()
                            }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    // 5. Base64 Generated Output
    if (!generatedBase64.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Base64 Data URI", fontWeight = FontWeight.Bold)
                    IconButton(onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Base64", generatedBase64!!))
                        Toast.makeText(context, "Base64 URI copied to clipboard!", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy")
                    }
                }
                Text(
                    text = generatedBase64!!.take(300) + "...",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    // 6. Duplicate Detection Results
    if (hasScannedDuplicates && duplicates.isEmpty()) {
        Spacer(modifier = Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(10.dp))
                Text("No duplicate or near-identical images found.", style = MaterialTheme.typography.bodyMedium)
            }
        }
    } else if (duplicates.isNotEmpty()) {
        Spacer(modifier = Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Detected Duplicate Pairs (${duplicates.size})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))

                duplicates.forEach { match ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(46.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                                AsyncImage(model = match.uriA, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(modifier = Modifier.size(46.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                                AsyncImage(model = match.uriB, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${match.similarityPercentage}% Match",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // 7. Batch Progress View
    if (batchState.isRunning || batchState.tasks.isNotEmpty()) {
        Spacer(modifier = Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Batch Progress (${batchState.completedCount + batchState.failedCount} / ${batchState.totalCount})",
                        fontWeight = FontWeight.Bold
                    )
                    if (batchState.isRunning) {
                        TextButton(onClick = { viewModel.cancelBatchProcessing() }) {
                            Text("Cancel", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (batchState.totalCount > 0) {
                    val progress = (batchState.completedCount + batchState.failedCount).toFloat() / batchState.totalCount.toFloat()
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)))
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(batchState.currentItemName, style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))

                Spacer(modifier = Modifier.height(10.dp))

                batchState.tasks.take(6).forEach { task ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = task.sourceName,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = task.status.name,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = when (task.status) {
                                    BatchTaskStatus.COMPLETED -> Color(0xFF10B981)
                                    BatchTaskStatus.FAILED -> MaterialTheme.colorScheme.error
                                    BatchTaskStatus.PROCESSING -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.outline
                                }
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold))
    }
}

private fun getToolIcon(name: String): androidx.compose.ui.graphics.vector.ImageVector {
    return when (name) {
        "Transform" -> Icons.Default.Transform
        "Compress" -> Icons.Default.Compress
        "Aspect_Ratio" -> Icons.Default.AspectRatio
        "Crop" -> Icons.Default.Crop
        "Auto_Fix_High" -> Icons.Default.AutoFixHigh
        "Invert_Colors" -> Icons.Default.InvertColors
        "Palette" -> Icons.Default.Palette
        "Wallpaper" -> Icons.Default.Wallpaper
        "Rotate_Right" -> Icons.AutoMirrored.Filled.RotateRight
        "Blur_On" -> Icons.Default.BlurOn
        "Branding_Watermark" -> Icons.AutoMirrored.Filled.BrandingWatermark
        "Rounded_Corner" -> Icons.Default.RoundedCorner
        "Tune" -> Icons.Default.Tune
        "Zoom_In" -> Icons.Default.ZoomIn
        "Info" -> Icons.Default.Info
        "Security" -> Icons.Default.Security
        "Colorize" -> Icons.Default.Colorize
        "Code" -> Icons.Default.Code
        "Picture_As_Pdf" -> Icons.Default.PictureAsPdf
        "Find_Replace" -> Icons.Default.FindReplace
        "Compare" -> Icons.Default.Compare
        "Dynamic_Feed" -> Icons.Default.DynamicFeed
        else -> Icons.Default.Image
    }
}
