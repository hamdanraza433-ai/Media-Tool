package com.mediaflow.downloader.ui.image

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mediaflow.downloader.MediaFlowApplication
import com.mediaflow.downloader.data.model.DownloadItem
import com.mediaflow.downloader.data.model.DownloadStatus
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.FormatUtils
import com.mediaflow.downloader.util.MediaStoreUtils
import com.mediaflow.downloader.util.image.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ImageToolCategory(val title: String) {
    ALL("All"),
    CONVERT_COMPRESS("Convert & Compress"),
    RESIZE_CROP("Resize & Crop"),
    BACKGROUND("Background (AI)"),
    EFFECTS("Editing & Effects"),
    ADVANCED("Advanced & EXIF"),
    BATCH("Batch Studio")
}

enum class ImageToolType(
    val title: String,
    val description: String,
    val category: ImageToolCategory,
    val iconName: String,
    val badge: String? = null
) {
    CONVERT_FORMAT(
        title = "Format Converter",
        description = "Convert between JPG, PNG, WEBP, BMP, SVG & HEIC",
        category = ImageToolCategory.CONVERT_COMPRESS,
        iconName = "Transform"
    ),
    COMPRESS(
        title = "Image Compressor",
        description = "Reduce file size with live quality & size comparison",
        category = ImageToolCategory.CONVERT_COMPRESS,
        iconName = "Compress"
    ),
    RESIZE(
        title = "Image Resizer",
        description = "Scale by custom dimensions, aspect ratio, percentage or target KB",
        category = ImageToolCategory.RESIZE_CROP,
        iconName = "Aspect_Ratio"
    ),
    CROP(
        title = "Image Cropper",
        description = "Crop to 1:1, 4:3, 16:9, 9:16 or custom rectangular bounds",
        category = ImageToolCategory.RESIZE_CROP,
        iconName = "Crop"
    ),
    AI_REMOVE_BG(
        title = "AI Background Remover",
        description = "Extract people & subjects to transparent PNG using on-device AI",
        category = ImageToolCategory.BACKGROUND,
        iconName = "Auto_Fix_High",
        badge = "ON-DEVICE AI"
    ),
    COLOR_KEY_TRANSPARENT(
        title = "Chroma / Transparent Generator",
        description = "Remove solid white, green or custom color background with tolerance",
        category = ImageToolCategory.BACKGROUND,
        iconName = "Invert_Colors"
    ),
    BG_COLOR_CHANGE(
        title = "Change Background Color",
        description = "Replace transparent or keyed background with solid color",
        category = ImageToolCategory.BACKGROUND,
        iconName = "Palette"
    ),
    BG_IMAGE_REPLACE(
        title = "Replace Background Image",
        description = "Composite your cutout subject onto a new background photo",
        category = ImageToolCategory.BACKGROUND,
        iconName = "Wallpaper"
    ),
    ROTATE_FLIP(
        title = "Rotate & Flip",
        description = "Rotate 90°, 180°, 270° or flip horizontally / vertically",
        category = ImageToolCategory.EFFECTS,
        iconName = "Rotate_Right"
    ),
    BLUR_SHARPEN(
        title = "Blur & Sharpen",
        description = "Adjustable Gaussian blur and convolution edge sharpening",
        category = ImageToolCategory.EFFECTS,
        iconName = "Blur_On"
    ),
    WATERMARK_TEXT(
        title = "Watermark & Text Overlay",
        description = "Overlay image logo or custom text with styling and pill background",
        category = ImageToolCategory.EFFECTS,
        iconName = "Branding_Watermark"
    ),
    BORDER_CORNERS(
        title = "Borders & Rounded Corners",
        description = "Add solid borders, margins, and round corner radius",
        category = ImageToolCategory.EFFECTS,
        iconName = "Rounded_Corner"
    ),
    ADJUST_COLORS(
        title = "Brightness, Contrast & Grayscale",
        description = "Fine-tune light levels or convert to monochrome grayscale",
        category = ImageToolCategory.EFFECTS,
        iconName = "Tune"
    ),
    UPSCALER(
        title = "Image Upscaler",
        description = "2x / 4x super-resolution scaling with edge enhancement",
        category = ImageToolCategory.ADVANCED,
        iconName = "Zoom_In"
    ),
    EXIF_VIEWER(
        title = "EXIF & Metadata Viewer",
        description = "Inspect camera settings, ISO, shutter, GPS coordinates, and file specs",
        category = ImageToolCategory.ADVANCED,
        iconName = "Info"
    ),
    STRIP_METADATA(
        title = "Remove EXIF & Privacy Data",
        description = "Strip camera serials, location GPS, and personal device tags",
        category = ImageToolCategory.ADVANCED,
        iconName = "Security"
    ),
    COLOR_PICKER(
        title = "Color Picker & Dominant Colors",
        description = "Pick exact pixel HEX/RGB codes and extract dominant palette colors",
        category = ImageToolCategory.ADVANCED,
        iconName = "Colorize"
    ),
    BASE64(
        title = "Image <-> Base64",
        description = "Encode image to data URI string or decode Base64 into image",
        category = ImageToolCategory.ADVANCED,
        iconName = "Code"
    ),
    IMAGE_TO_PDF(
        title = "Images to PDF Document",
        description = "Combine single or multiple images into a multi-page PDF document",
        category = ImageToolCategory.ADVANCED,
        iconName = "Picture_As_Pdf"
    ),
    DUPLICATE_DETECTOR(
        title = "Duplicate Image Detector",
        description = "Find visually identical or similar photos using perceptual hashing",
        category = ImageToolCategory.ADVANCED,
        iconName = "Find_Replace"
    ),
    IMAGE_COMPARISON(
        title = "Image Comparison Tool",
        description = "Split-slider and side-by-side comparison between two images",
        category = ImageToolCategory.ADVANCED,
        iconName = "Compare"
    ),
    BATCH_STUDIO(
        title = "Batch Image Studio",
        description = "Process multiple images at once (Convert, Compress, Resize, etc.)",
        category = ImageToolCategory.BATCH,
        iconName = "Dynamic_Feed"
    )
}

sealed interface ToolExecutionState {
    data object Idle : ToolExecutionState
    data class Processing(val progressMessage: String) : ToolExecutionState
    data class Success(val outputUri: Uri, val previewBitmap: Bitmap? = null, val details: String = "") : ToolExecutionState
    data class Error(val message: String) : ToolExecutionState
}

class ImageToolsViewModel(application: Application) : AndroidViewModel(application) {

    private val context get() = getApplication<Application>().applicationContext
    private val repository get() = MediaFlowApplication.instance.downloadRepository

    // Search & Category Filters
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow(ImageToolCategory.ALL)
    val selectedCategory: StateFlow<ImageToolCategory> = _selectedCategory.asStateFlow()

    // Active Tool selection
    private val _activeTool = MutableStateFlow<ImageToolType?>(null)
    val activeTool: StateFlow<ImageToolType?> = _activeTool.asStateFlow()

    // Selected Image(s)
    private val _selectedImageUri = MutableStateFlow<Uri?>(null)
    val selectedImageUri: StateFlow<Uri?> = _selectedImageUri.asStateFlow()

    private val _selectedImageBitmap = MutableStateFlow<Bitmap?>(null)
    val selectedImageBitmap: StateFlow<Bitmap?> = _selectedImageBitmap.asStateFlow()

    private val _secondaryImageUri = MutableStateFlow<Uri?>(null)
    val secondaryImageUri: StateFlow<Uri?> = _secondaryImageUri.asStateFlow()

    private val _secondaryImageBitmap = MutableStateFlow<Bitmap?>(null)
    val secondaryImageBitmap: StateFlow<Bitmap?> = _secondaryImageBitmap.asStateFlow()

    private val _multiImageUris = MutableStateFlow<List<Uri>>(emptyList())
    val multiImageUris: StateFlow<List<Uri>> = _multiImageUris.asStateFlow()

    // Tool Execution State
    private val _executionState = MutableStateFlow<ToolExecutionState>(ToolExecutionState.Idle)
    val executionState: StateFlow<ToolExecutionState> = _executionState.asStateFlow()

    // Parameters
    val targetFormat = MutableStateFlow(SupportedImageFormat.PNG)
    val compressFormat = MutableStateFlow(SupportedImageFormat.JPG)
    val qualityPercent = MutableStateFlow(75)
    val resizeMode = MutableStateFlow(0) // 0 = Dimensions, 1 = Percentage, 2 = Target KB
    val resizeWidth = MutableStateFlow(1080)
    val resizeHeight = MutableStateFlow(1080)
    val maintainAspect = MutableStateFlow(true)
    val resizePercent = MutableStateFlow(50)
    val targetSizeKb = MutableStateFlow(500)
    val cropPreset = MutableStateFlow(ImageCropPreset.SQUARE_1_1)
    val blurSharpenMode = MutableStateFlow(0) // 0 = Blur, 1 = Sharpen
    val blurRadius = MutableStateFlow(15)
    val sharpenIntensity = MutableStateFlow(1.0f)
    val rotateAngle = MutableStateFlow(90f)
    val flipHorizontal = MutableStateFlow(false)
    val flipVertical = MutableStateFlow(false)
    val watermarkText = MutableStateFlow("Pocket Studio")
    val watermarkPosition = MutableStateFlow(WatermarkPosition.BOTTOM_RIGHT)
    val watermarkPill = MutableStateFlow(true)
    val watermarkAlpha = MutableStateFlow(0.85f)
    val borderWidth = MutableStateFlow(16)
    val borderColor = MutableStateFlow(Color.WHITE)
    val cornerRadius = MutableStateFlow(32f)
    val brightnessValue = MutableStateFlow(0f)
    val contrastValue = MutableStateFlow(0f)
    val applyGrayscale = MutableStateFlow(false)
    val chromaTolerance = MutableStateFlow(0.15f)
    val chromaColor = MutableStateFlow(Color.WHITE)
    val newBgColor = MutableStateFlow(Color.WHITE)
    val upscaleFactor = MutableStateFlow(2)
    val base64Input = MutableStateFlow("")

    // Inspection Results
    val metadataInfo = MutableStateFlow<ImageMetadataInfo?>(null)
    val dominantColors = MutableStateFlow<List<ColorPaletteItem>>(emptyList())
    val duplicateMatches = MutableStateFlow<List<DuplicateImageMatch>>(emptyList())
    val hasScannedDuplicates = MutableStateFlow(false)
    val generatedBase64 = MutableStateFlow<String?>(null)

    // Batch Processing State
    val batchOperation = MutableStateFlow(BatchOperationType.CONVERT)
    private val _batchState = MutableStateFlow(BatchProgressState())
    val batchState: StateFlow<BatchProgressState> = _batchState.asStateFlow()
    private var batchJob: Job? = null

    // Recent downloaded images for quick picking
    val recentDownloadedImages: StateFlow<List<DownloadItem>> = repository.downloadsFlow
        .map { list ->
            list.filter {
                it.fileType == MediaType.IMAGE &&
                it.status == DownloadStatus.COMPLETED &&
                !it.localUri.isNullOrBlank()
            }.take(8)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun onCategorySelected(category: ImageToolCategory) {
        _selectedCategory.value = category
    }

    fun selectTool(tool: ImageToolType?) {
        _activeTool.value = tool
        _executionState.value = ToolExecutionState.Idle
        hasScannedDuplicates.value = false
        if (tool == null) {
            metadataInfo.value = null
            dominantColors.value = emptyList()
            duplicateMatches.value = emptyList()
            generatedBase64.value = null
            _batchState.value = BatchProgressState()
        }
    }

    fun onImageSelected(uri: Uri) {
        _selectedImageUri.value = uri
        _executionState.value = ToolExecutionState.Idle
        viewModelScope.launch {
            val decodeRes = ImageDecoderHelper.decodeBitmap(context, uri, maxDimension = 1920)
            if (decodeRes.isSuccess) {
                val bmp = decodeRes.getOrThrow()
                _selectedImageBitmap.value = bmp
                resizeWidth.value = bmp.width
                resizeHeight.value = bmp.height

                // Auto-read metadata if tool is EXIF
                if (_activeTool.value == ImageToolType.EXIF_VIEWER) {
                    readMetadataForSelectedImage()
                } else if (_activeTool.value == ImageToolType.COLOR_PICKER) {
                    dominantColors.value = AdvancedImageTools.extractDominantColors(bmp)
                }
            } else {
                _selectedImageBitmap.value = null
                _executionState.value = ToolExecutionState.Error(
                    decodeRes.exceptionOrNull()?.message ?: "Could not decode selected image"
                )
            }
        }
    }

    fun onSecondaryImageSelected(uri: Uri) {
        _secondaryImageUri.value = uri
        viewModelScope.launch {
            val decodeRes = ImageDecoderHelper.decodeBitmap(context, uri, maxDimension = 1920)
            if (decodeRes.isSuccess) {
                _secondaryImageBitmap.value = decodeRes.getOrThrow()
            }
        }
    }

    fun onMultiImagesSelected(uris: List<Uri>) {
        _multiImageUris.value = uris
        if (uris.isNotEmpty() && _selectedImageUri.value == null) {
            onImageSelected(uris.first())
        }
    }

    fun readMetadataForSelectedImage() {
        val uri = _selectedImageUri.value ?: return
        viewModelScope.launch {
            _executionState.value = ToolExecutionState.Processing("Reading metadata...")
            val res = AdvancedImageTools.readMetadata(context, uri)
            if (res.isSuccess) {
                metadataInfo.value = res.getOrThrow()
                _executionState.value = ToolExecutionState.Idle
            } else {
                _executionState.value = ToolExecutionState.Error(res.exceptionOrNull()?.message ?: "Failed to read metadata")
            }
        }
    }

    // ================= EXECUTE ACTIONS =================

    private suspend fun ensureBitmap(uri: Uri?): Bitmap? {
        _selectedImageBitmap.value?.let { return it }
        if (uri == null) return null
        val res = ImageDecoderHelper.decodeBitmap(context, uri, maxDimension = 1920)
        return if (res.isSuccess) {
            val bmp = res.getOrThrow()
            _selectedImageBitmap.value = bmp
            bmp
        } else {
            _executionState.value = ToolExecutionState.Error(res.exceptionOrNull()?.message ?: "Unable to decode image")
            null
        }
    }

    fun executeCurrentTool() {
        val tool = _activeTool.value ?: return
        val uri = _selectedImageUri.value

        viewModelScope.launch {
            try {
                when (tool) {
                    ImageToolType.CONVERT_FORMAT -> {
                        if (uri == null) {
                            _executionState.value = ToolExecutionState.Error("Please select an image first")
                            return@launch
                        }
                        _executionState.value = ToolExecutionState.Processing("Converting image to ${targetFormat.value.displayName}...")
                        val res = ImageConverter.convertImage(context, uri, targetFormat.value, qualityPercent.value)
                        handleResult(res, "Converted successfully to ${targetFormat.value.displayName}")
                    }

                    ImageToolType.COMPRESS -> {
                        if (uri == null) {
                            _executionState.value = ToolExecutionState.Error("Please select an image first")
                            return@launch
                        }
                        val fmt = compressFormat.value
                        _executionState.value = ToolExecutionState.Processing("Compressing image (${qualityPercent.value}% ${fmt.displayName})...")
                        val previewRes = ImageCompressor.compressPreview(context, uri, qualityPercent.value, fmt)
                        if (previewRes.isSuccess) {
                            val comp = previewRes.getOrThrow()
                            val saveRes = ImageCompressor.saveCompressedImage(context, uri, comp.compressedBytes, fmt)
                            if (saveRes.isSuccess) {
                                val origFmt = FormatUtils.formatFileSize(comp.originalSizeBytes)
                                val compFmt = FormatUtils.formatFileSize(comp.compressedSizeBytes)
                                val details = "Size: $origFmt -> $compFmt (${String.format("%.1f", comp.savedPercentage)}% saved)"
                                _executionState.value = ToolExecutionState.Success(saveRes.getOrThrow(), comp.compressedBitmap, details)
                            } else {
                                _executionState.value = ToolExecutionState.Error(saveRes.exceptionOrNull()?.message ?: "Save failed")
                            }
                        } else {
                            _executionState.value = ToolExecutionState.Error(previewRes.exceptionOrNull()?.message ?: "Compression failed")
                        }
                    }

                    ImageToolType.RESIZE -> {
                        if (uri == null) {
                            _executionState.value = ToolExecutionState.Error("Please select an image first")
                            return@launch
                        }
                        when (resizeMode.value) {
                            1 -> {
                                _executionState.value = ToolExecutionState.Processing("Scaling image to ${resizePercent.value}%...")
                                val res = ImageResizer.resizeByPercentage(context, uri, resizePercent.value, targetFormat.value, qualityPercent.value)
                                handleResult(res, "Scaled to ${resizePercent.value}%")
                            }
                            2 -> {
                                _executionState.value = ToolExecutionState.Processing("Resizing to <= ${targetSizeKb.value} KB...")
                                val res = ImageResizer.resizeToTargetFileSize(context, uri, targetSizeKb.value, compressFormat.value)
                                handleResult(res, "Resized to target <= ${targetSizeKb.value} KB")
                            }
                            else -> {
                                val w = resizeWidth.value.coerceIn(1, 8192)
                                val h = resizeHeight.value.coerceIn(1, 8192)
                                _executionState.value = ToolExecutionState.Processing("Resizing image to ${w}x${h}...")
                                val res = ImageResizer.resizeImage(context, uri, w, h, targetFormat.value, qualityPercent.value)
                                handleResult(res, "Resized to $w x $h px")
                            }
                        }
                    }

                    ImageToolType.CROP -> {
                        val bmp = ensureBitmap(uri) ?: return@launch
                        _executionState.value = ToolExecutionState.Processing("Cropping image...")
                        val preset = cropPreset.value
                        val cropW: Int
                        val cropH: Int
                        if (preset == ImageCropPreset.CENTER_80) {
                            cropW = (bmp.width * 0.8f).toInt().coerceAtLeast(1)
                            cropH = (bmp.height * 0.8f).toInt().coerceAtLeast(1)
                        } else {
                            val targetRatio = preset.aspectX.toFloat() / preset.aspectY.toFloat()
                            val srcRatio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                            if (srcRatio > targetRatio) {
                                cropH = bmp.height
                                cropW = (bmp.height * targetRatio).toInt().coerceIn(1, bmp.width)
                            } else {
                                cropW = bmp.width
                                cropH = (bmp.width / targetRatio).toInt().coerceIn(1, bmp.height)
                            }
                        }
                        val left = ((bmp.width - cropW) / 2).coerceAtLeast(0)
                        val top = ((bmp.height - cropH) / 2).coerceAtLeast(0)
                        val cropped = ImageEditorEffects.crop(bmp, left, top, cropW, cropH)
                        val saveRes = ImageEditorEffects.saveProcessedBitmap(context, cropped, "cropped", targetFormat.value)
                        handleResult(saveRes, "Cropped (${preset.label}: ${cropW}x${cropH})", cropped)
                    }

                    ImageToolType.AI_REMOVE_BG -> {
                        if (uri == null) return@launch
                        _executionState.value = ToolExecutionState.Processing("AI neural model segmenting subject...")
                        val aiRes = BackgroundTools.removeBackgroundAi(context, uri)
                        if (aiRes.isSuccess) {
                            val cutout = aiRes.getOrThrow()
                            val saveRes = BackgroundTools.saveResultBitmap(context, cutout, "ai_cutout", SupportedImageFormat.PNG)
                            handleResult(saveRes, "Background removed with on-device AI", cutout)
                        } else {
                            _executionState.value = ToolExecutionState.Error(aiRes.exceptionOrNull()?.message ?: "AI Segmentation failed")
                        }
                    }

                    ImageToolType.COLOR_KEY_TRANSPARENT -> {
                        if (uri == null) return@launch
                        _executionState.value = ToolExecutionState.Processing("Keying out background color...")
                        val keyRes = BackgroundTools.removeColorBackground(context, uri, chromaColor.value, chromaTolerance.value)
                        if (keyRes.isSuccess) {
                            val transparentBmp = keyRes.getOrThrow()
                            val saveRes = BackgroundTools.saveResultBitmap(context, transparentBmp, "chroma_keyed", SupportedImageFormat.PNG)
                            handleResult(saveRes, "Color keyed to transparent PNG", transparentBmp)
                        } else {
                            _executionState.value = ToolExecutionState.Error(keyRes.exceptionOrNull()?.message ?: "Color key failed")
                        }
                    }

                    ImageToolType.BG_COLOR_CHANGE -> {
                        val bmp = ensureBitmap(uri) ?: return@launch
                        _executionState.value = ToolExecutionState.Processing("Applying solid background...")
                        val withBg = BackgroundTools.replaceBackgroundColor(bmp, newBgColor.value)
                        val saveRes = ImageEditorEffects.saveProcessedBitmap(context, withBg, "new_bg_color", targetFormat.value)
                        handleResult(saveRes, "Background color replaced", withBg)
                    }

                    ImageToolType.BG_IMAGE_REPLACE -> {
                        val bmp = ensureBitmap(uri)
                        val bgBmp = _secondaryImageBitmap.value
                        if (bmp == null || bgBmp == null) {
                            _executionState.value = ToolExecutionState.Error("Please select both a foreground cutout and a background image")
                            return@launch
                        }
                        _executionState.value = ToolExecutionState.Processing("Compositing background image...")
                        val replaced = BackgroundTools.replaceBackgroundImage(bmp, bgBmp)
                        val saveRes = ImageEditorEffects.saveProcessedBitmap(context, replaced, "bg_replaced", targetFormat.value)
                        handleResult(saveRes, "Background replaced with custom photo", replaced)
                    }

                    ImageToolType.ROTATE_FLIP -> {
                        val bmp = ensureBitmap(uri) ?: return@launch
                        if (rotateAngle.value == 0f && !flipHorizontal.value && !flipVertical.value) {
                            _executionState.value = ToolExecutionState.Error("Select a rotation angle or flip option first")
                            return@launch
                        }
                        _executionState.value = ToolExecutionState.Processing("Transforming image...")
                        var current = if (rotateAngle.value != 0f) ImageEditorEffects.rotate(bmp, rotateAngle.value) else bmp
                        if (flipHorizontal.value || flipVertical.value) {
                            val flipped = ImageEditorEffects.flip(current, flipHorizontal.value, flipVertical.value)
                            if (current != bmp) current.recycle()
                            current = flipped
                        }
                        val saveRes = ImageEditorEffects.saveProcessedBitmap(context, current, "rotated_flipped", targetFormat.value)
                        handleResult(saveRes, "Transformed (${rotateAngle.value.toInt()}°, H=${flipHorizontal.value}, V=${flipVertical.value})", current)
                    }

                    ImageToolType.BLUR_SHARPEN -> {
                        val bmp = ensureBitmap(uri) ?: return@launch
                        if (blurSharpenMode.value == 1) {
                            _executionState.value = ToolExecutionState.Processing("Sharpening edges...")
                            val sharpened = ImageEditorEffects.sharpen(bmp, sharpenIntensity.value)
                            val saveRes = ImageEditorEffects.saveProcessedBitmap(context, sharpened, "sharpen", targetFormat.value)
                            handleResult(saveRes, "Sharpened (intensity ${String.format("%.1f", sharpenIntensity.value)})", sharpened)
                        } else {
                            _executionState.value = ToolExecutionState.Processing("Applying blur effect...")
                            val blurred = ImageEditorEffects.blur(bmp, blurRadius.value)
                            val saveRes = ImageEditorEffects.saveProcessedBitmap(context, blurred, "blur", targetFormat.value)
                            handleResult(saveRes, "Blur applied (radius ${blurRadius.value})", blurred)
                        }
                    }

                    ImageToolType.WATERMARK_TEXT -> {
                        val bmp = ensureBitmap(uri) ?: return@launch
                        val text = watermarkText.value.trim()
                        if (text.isEmpty()) {
                            _executionState.value = ToolExecutionState.Error("Watermark text cannot be empty")
                            return@launch
                        }
                        _executionState.value = ToolExecutionState.Processing("Overlaying text watermark...")
                        val watermarked = ImageEditorEffects.addTextOverlay(
                            bitmap = bmp,
                            text = text,
                            hasBackgroundPill = watermarkPill.value,
                            position = watermarkPosition.value,
                            alpha = watermarkAlpha.value
                        )
                        val saveRes = ImageEditorEffects.saveProcessedBitmap(context, watermarked, "watermarked", targetFormat.value)
                        handleResult(saveRes, "Text watermark added", watermarked)
                    }

                    ImageToolType.BORDER_CORNERS -> {
                        val bmp = ensureBitmap(uri) ?: return@launch
                        _executionState.value = ToolExecutionState.Processing("Adding border and rounding corners...")
                        val bordered = ImageEditorEffects.addBorder(bmp, borderWidth.value, borderColor.value)
                        val rounded = ImageEditorEffects.addRoundedCorners(bordered, cornerRadius.value)
                        bordered.recycle()
                        val outFmt = if (cornerRadius.value > 0f) SupportedImageFormat.PNG else targetFormat.value
                        val saveRes = ImageEditorEffects.saveProcessedBitmap(context, rounded, "border", outFmt)
                        handleResult(saveRes, "Border & corners added", rounded)
                    }

                    ImageToolType.ADJUST_COLORS -> {
                        val bmp = ensureBitmap(uri) ?: return@launch
                        _executionState.value = ToolExecutionState.Processing("Adjusting colors...")
                        var adjusted = ImageEditorEffects.adjustBrightnessAndContrast(bmp, brightnessValue.value, contrastValue.value)
                        if (applyGrayscale.value) {
                            val gray = ImageEditorEffects.toGrayscale(adjusted)
                            adjusted.recycle()
                            adjusted = gray
                        }
                        val saveRes = ImageEditorEffects.saveProcessedBitmap(context, adjusted, "adjusted", targetFormat.value)
                        handleResult(
                            saveRes,
                            if (applyGrayscale.value) "Converted to grayscale & adjusted" else "Brightness & contrast adjusted",
                            adjusted
                        )
                    }

                    ImageToolType.UPSCALER -> {
                        if (uri == null) return@launch
                        _executionState.value = ToolExecutionState.Processing("Upscaling image with edge enhancement (${upscaleFactor.value}x)...")
                        val res = AdvancedImageTools.upscaleImage(context, uri, upscaleFactor.value)
                        handleResult(res, "Upscaled ${upscaleFactor.value}x with enhanced sharpness")
                    }

                    ImageToolType.EXIF_VIEWER -> {
                        readMetadataForSelectedImage()
                    }

                    ImageToolType.STRIP_METADATA -> {
                        if (uri == null) return@launch
                        _executionState.value = ToolExecutionState.Processing("Stripping all EXIF & location metadata...")
                        val res = AdvancedImageTools.stripMetadata(context, uri)
                        handleResult(res, "All EXIF metadata & GPS location removed")
                    }

                    ImageToolType.COLOR_PICKER -> {
                        val bmp = ensureBitmap(uri) ?: return@launch
                        dominantColors.value = AdvancedImageTools.extractDominantColors(bmp)
                        _executionState.value = ToolExecutionState.Idle
                    }

                    ImageToolType.BASE64 -> {
                        if (base64Input.value.isNotBlank()) {
                            _executionState.value = ToolExecutionState.Processing("Decoding Base64 string...")
                            val res = AdvancedImageTools.base64ToImage(context, base64Input.value)
                            handleResult(res, "Decoded Base64 to image")
                        } else if (uri != null) {
                            _executionState.value = ToolExecutionState.Processing("Encoding image to Base64...")
                            val res = AdvancedImageTools.imageToBase64(context, uri)
                            if (res.isSuccess) {
                                generatedBase64.value = res.getOrThrow()
                                _executionState.value = ToolExecutionState.Idle
                            } else {
                                _executionState.value = ToolExecutionState.Error(res.exceptionOrNull()?.message ?: "Encoding failed")
                            }
                        }
                    }

                    ImageToolType.IMAGE_TO_PDF -> {
                        val uris = if (_multiImageUris.value.isNotEmpty()) _multiImageUris.value else listOfNotNull(uri)
                        if (uris.isEmpty()) return@launch
                        _executionState.value = ToolExecutionState.Processing("Compiling ${uris.size} page(s) into PDF...")
                        val res = AdvancedImageTools.imagesToPdf(context, uris)
                        handleResult(res, "PDF document created (${uris.size} pages) in Downloads")
                    }

                    ImageToolType.DUPLICATE_DETECTOR -> {
                        val uris = _multiImageUris.value
                        if (uris.size < 2) {
                            _executionState.value = ToolExecutionState.Error("Please select at least 2 images to detect duplicates")
                            return@launch
                        }
                        _executionState.value = ToolExecutionState.Processing("Comparing perceptual hashes across ${uris.size} images...")
                        val matches = AdvancedImageTools.findDuplicates(context, uris)
                        duplicateMatches.value = matches
                        hasScannedDuplicates.value = true
                        _executionState.value = ToolExecutionState.Idle
                    }

                    ImageToolType.IMAGE_COMPARISON -> {
                        // Comparison view is interactive in the UI
                    }

                    ImageToolType.BATCH_STUDIO -> {
                        startBatchProcessing()
                    }
                }
            } catch (c: kotlinx.coroutines.CancellationException) {
                throw c
            } catch (e: Exception) {
                _executionState.value = ToolExecutionState.Error(e.message ?: "Operation failed unexpectedly")
            }
        }
    }

    fun startBatchProcessing() {
        val uris = _multiImageUris.value
        if (uris.isEmpty()) {
            _executionState.value = ToolExecutionState.Error("Please select multiple images to batch process")
            return
        }

        _executionState.value = ToolExecutionState.Idle
        val batchFmt = if (batchOperation.value == BatchOperationType.COMPRESS) {
            compressFormat.value
        } else {
            targetFormat.value
        }

        batchJob?.cancel()
        batchJob = viewModelScope.launch {
            BatchImageProcessor.processBatch(
                context = context,
                uris = uris,
                operation = batchOperation.value,
                targetFormat = batchFmt,
                quality = qualityPercent.value,
                resizePercentage = resizePercent.value,
                onProgress = { state ->
                    _batchState.value = state
                }
            )
        }
    }

    fun cancelBatchProcessing() {
        batchJob?.cancel()
        _batchState.value = _batchState.value.copy(
            isRunning = false,
            currentItemName = "Batch processing cancelled"
        )
    }

    private fun handleResult(res: Result<Uri>, successMessage: String, preview: Bitmap? = null) {
        if (res.isSuccess) {
            _executionState.value = ToolExecutionState.Success(
                outputUri = res.getOrThrow(),
                previewBitmap = preview,
                details = successMessage
            )
        } else {
            _executionState.value = ToolExecutionState.Error(
                res.exceptionOrNull()?.message ?: "Operation failed"
            )
        }
    }
}

