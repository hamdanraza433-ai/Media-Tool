package com.mediaflow.downloader.util.image

import android.graphics.Bitmap
import android.net.Uri

enum class SupportedImageFormat(val extension: String, val displayName: String, val mimeType: String) {
    JPG("jpg", "JPEG", "image/jpeg"),
    PNG("png", "PNG", "image/png"),
    WEBP("webp", "WEBP", "image/webp"),
    BMP("bmp", "BMP", "image/bmp"),
    SVG("svg", "SVG", "image/svg+xml"),
    PDF("pdf", "PDF Document", "application/pdf")
}

data class ImageMetadataInfo(
    val fileName: String,
    val fileSizeFormatted: String,
    val fileSizeBytes: Long,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val format: String,
    val orientationDegrees: Int = 0,
    val hasAlpha: Boolean = false,
    val cameraMake: String? = null,
    val cameraModel: String? = null,
    val dateTime: String? = null,
    val focalLength: String? = null,
    val iso: String? = null,
    val exposureTime: String? = null,
    val fNumber: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null
)

data class ColorPaletteItem(
    val colorInt: Int,
    val hexCode: String,
    val percentage: Float
)

data class DuplicateImageMatch(
    val uriA: Uri,
    val nameA: String,
    val uriB: Uri,
    val nameB: String,
    val similarityPercentage: Int,
    val hammingDistance: Int
)

data class BatchImageTask(
    val id: String = java.util.UUID.randomUUID().toString(),
    val sourceUri: Uri,
    val sourceName: String,
    val sourceSizeBytes: Long = 0L,
    val status: BatchTaskStatus = BatchTaskStatus.PENDING,
    val outputUri: Uri? = null,
    val outputSizeBytes: Long = 0L,
    val errorMessage: String? = null
)

enum class BatchTaskStatus {
    PENDING,
    PROCESSING,
    COMPLETED,
    FAILED
}

enum class WatermarkPosition {
    TOP_LEFT,
    TOP_RIGHT,
    CENTER,
    BOTTOM_LEFT,
    BOTTOM_RIGHT
}

enum class ResizePreset(val label: String, val width: Int, val height: Int) {
    HD_720P("HD 720p", 1280, 720),
    FHD_1080P("Full HD 1080p", 1920, 1080),
    UHD_4K("4K UHD", 3840, 2160),
    AVATAR_512("Profile / Avatar", 512, 512),
    INSTA_SQUARE("Square Post", 1080, 1080),
    INSTA_STORY("Story / Reel", 1080, 1920),
    CUSTOM("Custom", 0, 0)
}

enum class ImageCropPreset(val label: String, val aspectX: Int, val aspectY: Int) {
    SQUARE_1_1("1:1 Square", 1, 1),
    CLASSIC_4_3("4:3 Classic", 4, 3),
    LANDSCAPE_16_9("16:9 Wide", 16, 9),
    PORTRAIT_9_16("9:16 Story", 9, 16),
    CENTER_80("Center 80%", 0, 0)
}

