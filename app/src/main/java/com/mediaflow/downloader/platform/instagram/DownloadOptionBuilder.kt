package com.mediaflow.downloader.platform.instagram

import com.mediaflow.downloader.data.model.MediaFormat
import com.mediaflow.downloader.data.model.MediaType

object DownloadOptionBuilder {

    /**
     * Builds real downloadable [MediaFormat] options from an [InstagramMediaInfo] model.
     * Ensures only genuine streams and real processing options are offered.
     */
    fun buildOptions(info: InstagramMediaInfo): List<MediaFormat> {
        val formats = mutableListOf<MediaFormat>()
        val shortcode = info.shortcode ?: "media"

        // 1. Video Options (if video streams exist)
        if (info.videoStreams.isNotEmpty()) {
            info.videoStreams.forEachIndexed { index, stream ->
                val res = if (stream.width > 0 && stream.height > 0) "${stream.width}x${stream.height}" else "1080p"

                // A. MP4 (Direct / Native Mux)
                formats.add(
                    MediaFormat(
                        id = "ig_video_mp4_${index}_$shortcode",
                        qualityLabel = stream.qualityLabel,
                        mediaType = MediaType.VIDEO,
                        container = "mp4",
                        downloadUrl = stream.url,
                        resolution = res,
                        videoCodec = stream.videoCodec,
                        audioCodec = stream.audioCodec
                    )
                )

                // B. MKV (Native Repackaged) for primary stream
                if (index == 0) {
                    formats.add(
                        MediaFormat(
                            id = "ig_video_mkv_${index}_$shortcode",
                            qualityLabel = "${stream.qualityLabel.substringBefore(" (")} (MKV)",
                            mediaType = MediaType.VIDEO,
                            container = "mkv",
                            downloadUrl = stream.url,
                            resolution = res,
                            videoCodec = stream.videoCodec,
                            audioCodec = stream.audioCodec
                        )
                    )

                    // C. MOV
                    formats.add(
                        MediaFormat(
                            id = "ig_video_mov_${index}_$shortcode",
                            qualityLabel = "${stream.qualityLabel.substringBefore(" (")} (MOV)",
                            mediaType = MediaType.VIDEO,
                            container = "mov",
                            downloadUrl = stream.url,
                            resolution = res,
                            videoCodec = stream.videoCodec,
                            audioCodec = stream.audioCodec
                        )
                    )
                }
            }
        }

        // 2. Carousel Items (if multi-item post)
        if (info.isCarousel) {
            info.carouselItems.forEach { item ->
                val itemRes = if (item.width > 0 && item.height > 0) "${item.width}x${item.height}" else null
                val itemTitle = "Item ${item.index}: ${if (item.isVideo) "Video" else "Picture"}"
                val itemThumb = item.thumbnailUrl ?: item.url

                if (item.isVideo) {
                    formats.add(
                        MediaFormat(
                            id = "ig_carousel_item_${item.index}_vid",
                            qualityLabel = item.qualityLabel,
                            mediaType = MediaType.VIDEO,
                            container = "mp4",
                            downloadUrl = item.url,
                            resolution = itemRes,
                            videoCodec = "H.264",
                            audioCodec = "AAC",
                            itemIndex = item.index,
                            itemTitle = itemTitle,
                            itemThumbnailUrl = itemThumb
                        )
                    )
                } else {
                    // Original Photo
                    formats.add(
                        MediaFormat(
                            id = "ig_carousel_item_${item.index}_img_jpg",
                            qualityLabel = item.qualityLabel,
                            mediaType = MediaType.IMAGE,
                            container = "jpg",
                            downloadUrl = item.url,
                            resolution = itemRes,
                            itemIndex = item.index,
                            itemTitle = itemTitle,
                            itemThumbnailUrl = itemThumb
                        )
                    )
                    // Real PNG conversion
                    formats.add(
                        MediaFormat(
                            id = "ig_carousel_item_${item.index}_img_png",
                            qualityLabel = "Item ${item.index}: Convert to PNG",
                            mediaType = MediaType.IMAGE,
                            container = "png",
                            downloadUrl = item.url,
                            resolution = itemRes,
                            itemIndex = item.index,
                            itemTitle = itemTitle,
                            itemThumbnailUrl = itemThumb
                        )
                    )
                }
            }
        }

        // 3. Single Image Options (if image streams exist and not a carousel)
        if (!info.isCarousel && info.imageStreams.isNotEmpty()) {
            val primaryImage = info.imageStreams.first()
            val imgRes = if (primaryImage.width > 0 && primaryImage.height > 0) {
                "${primaryImage.width}x${primaryImage.height}"
            } else null

            // A. Original JPG
            formats.add(
                MediaFormat(
                    id = "ig_image_orig_jpg_$shortcode",
                    qualityLabel = primaryImage.qualityLabel,
                    mediaType = MediaType.IMAGE,
                    container = "jpg",
                    downloadUrl = primaryImage.url,
                    resolution = imgRes
                )
            )

            // B. Convert to PNG
            formats.add(
                MediaFormat(
                    id = "ig_image_convert_png_$shortcode",
                    qualityLabel = "Convert to Lossless PNG",
                    mediaType = MediaType.IMAGE,
                    container = "png",
                    downloadUrl = primaryImage.url,
                    resolution = imgRes
                )
            )

            // C. Convert to WEBP
            formats.add(
                MediaFormat(
                    id = "ig_image_convert_webp_$shortcode",
                    qualityLabel = "Convert to Modern WEBP",
                    mediaType = MediaType.IMAGE,
                    container = "webp",
                    downloadUrl = primaryImage.url,
                    resolution = imgRes
                )
            )
        }

        // 4. Audio-Only Options (if video stream exists)
        val audioSource = info.videoStreams.firstOrNull()?.url
            ?: info.carouselItems.firstOrNull { it.isVideo }?.url

        if (audioSource != null) {
            // A. M4A (Pure AAC audio stream extraction / demux)
            formats.add(
                MediaFormat(
                    id = "ig_audio_m4a_$shortcode",
                    qualityLabel = "High-Quality Audio (M4A 128 kbps)",
                    mediaType = MediaType.AUDIO,
                    container = "m4a",
                    downloadUrl = audioSource,
                    isAudioOnly = true,
                    audioCodec = "AAC"
                )
            )

            // B. Studio WAV (Genuine 16-bit PCM RIFF/WAVE decoded via MediaCodec)
            formats.add(
                MediaFormat(
                    id = "ig_audio_wav_$shortcode",
                    qualityLabel = "Uncompressed Studio Audio (WAV PCM 44.1kHz)",
                    mediaType = MediaType.AUDIO,
                    container = "wav",
                    downloadUrl = audioSource,
                    isAudioOnly = true,
                    audioCodec = "PCM 16-bit"
                )
            )
        }

        return formats
    }
}
