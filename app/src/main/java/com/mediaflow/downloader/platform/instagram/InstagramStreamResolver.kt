package com.mediaflow.downloader.platform.instagram

import android.util.Base64
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

object InstagramStreamResolver {

    private const val TAG = "InstagramStreamResolver"

    /**
     * Parses Instagram's PolarisLoggedOutDesktopWWWPostRootContentQuery (/api/graphql) JSON payload.
     * Strictly navigates data.xig_polaris_media (never leaking unrelated user.polaris_ordered_timeline_connection items).
     */
    fun parsePolarisGraphQlResponse(
        jsonStr: String,
        originalUrl: String,
        shortcode: String?
    ): InstagramMediaInfo {
        Log.i("Instagram", "[Instagram] Parsing Polaris GraphQL JSON (length: ${jsonStr.length})")
        val root = JSONObject(jsonStr)

        val errors = root.optJSONArray("errors")
        if (errors != null && errors.length() > 0) {
            val firstErr = errors.optJSONObject(0)
            val errMsg = firstErr?.optString("message", "GraphQL request failed") ?: "GraphQL request failed"
            if (root.optJSONObject("data")?.optJSONObject("xig_polaris_media") == null) {
                throw InstagramException.ExtractionFailed(errMsg)
            }
        }

        val dataObj = root.optJSONObject("data") ?: throw InstagramException.MediaStreamNotFound()
        val polarisMedia = dataObj.optJSONObject("xig_polaris_media")
            ?: dataObj.optJSONObject("xdt_shortcode_media")
            ?: throw InstagramException.ContentUnavailable()

        val node = polarisMedia.optJSONObject("if_not_gated_logged_out") ?: run {
            if (!polarisMedia.isNull("gating_ruling") && polarisMedia.optJSONObject("gating_ruling") != null) {
                throw InstagramException.PrivateContent()
            }
            polarisMedia
        }

        val userObj = node.optJSONObject("user") ?: node.optJSONObject("owner")
        val author = userObj?.optString("username", "")?.takeIf { it.isNotBlank() }
            ?: userObj?.optString("full_name", "")?.takeIf { it.isNotBlank() }
            ?: "Instagram Creator"

        val captionObj = node.optJSONObject("caption")
        val captionText = captionObj?.optString("text", "")?.takeIf { it.isNotBlank() }
            ?: node.optJSONObject("edge_media_to_caption")?.optJSONArray("edges")
                ?.optJSONObject(0)?.optJSONObject("node")?.optString("text", "")
            ?: node.optString("accessibility_caption", "")

        val title = captionText.replace("\n", " ").trim().take(120).ifBlank { "Instagram Media" }
        val resolvedShortcode = node.optString("code", "").ifBlank {
            node.optString("shortcode", "").ifBlank { shortcode }
        }

        val origW = node.optInt("original_width", 0)
        val origH = node.optInt("original_height", 0)

        var durationSeconds = node.optDouble("video_duration", 0.0).toLong()
        val dashManifest = node.optString("video_dash_manifest", "")
        if (durationSeconds <= 0L && dashManifest.isNotBlank()) {
            val durMatch = Regex("""mediaPresentationDuration=["']PT(?:(\d+)H)?(?:(\d+)M)?([\d.]+)S["']""").find(dashManifest)
            if (durMatch != null) {
                val hrs = durMatch.groupValues[1].toLongOrNull() ?: 0L
                val mins = durMatch.groupValues[2].toLongOrNull() ?: 0L
                val secs = durMatch.groupValues[3].toDoubleOrNull()?.toLong() ?: 0L
                durationSeconds = hrs * 3600L + mins * 60L + secs
            }
        }

        val videoStreams = mutableListOf<InstagramVideoStream>()
        val imageStreams = mutableListOf<InstagramImageStream>()
        val carouselItems = mutableListOf<InstagramCarouselItem>()
        val seenVideoUrls = mutableSetOf<String>()
        val seenImageUrls = mutableSetOf<String>()
        var primaryThumbnail: String? = null

        // 1. Carousel items (carousel_media or edge_sidecar_to_children)
        val carouselArr = node.optJSONArray("carousel_media")
            ?: node.optJSONObject("edge_sidecar_to_children")?.optJSONArray("edges")

        if (carouselArr != null && carouselArr.length() > 0) {
            for (i in 0 until carouselArr.length()) {
                val rawSub = carouselArr.optJSONObject(i) ?: continue
                val sub = rawSub.optJSONObject("node") ?: rawSub
                val mediaType = sub.optInt("media_type", 1)
                val isVid = mediaType == 2 || sub.optBoolean("is_video", false) ||
                    (sub.optJSONArray("video_versions")?.length() ?: 0) > 0 ||
                    sub.optString("__typename", "").contains("Video", ignoreCase = true)

                val thumbCands = sub.optJSONObject("image_versions2")?.optJSONArray("candidates")
                val rawThumb = thumbCands?.optJSONObject(0)?.optString("url", "")
                    ?.takeIf { it.isNotBlank() }
                    ?: sub.optString("display_uri", "").takeIf { it.isNotBlank() }
                    ?: sub.optString("display_url", "").takeIf { it.isNotBlank() }
                val cleanThumb = rawThumb?.let { cleanMediaUrl(it) }?.takeIf { it.startsWith("http") }

                if (isVid) {
                    val subVids = sub.optJSONArray("video_versions")
                    val vObj = subVids?.optJSONObject(0)
                    val rawVUrl = vObj?.optString("url", "")?.takeIf { it.isNotBlank() }
                        ?: sub.optString("video_url", "")
                    val cleanVUrl = cleanMediaUrl(rawVUrl)
                    val subW = vObj?.optInt("width", 0)?.takeIf { it > 0 } ?: sub.optInt("original_width", 0)
                    val subH = vObj?.optInt("height", 0)?.takeIf { it > 0 } ?: sub.optInt("original_height", 0)
                    if (cleanVUrl.startsWith("http")) {
                        if (primaryThumbnail == null) primaryThumbnail = cleanThumb
                        carouselItems.add(
                            InstagramCarouselItem(
                                index = carouselItems.size + 1,
                                isVideo = true,
                                url = cleanVUrl,
                                thumbnailUrl = cleanThumb,
                                width = subW,
                                height = subH,
                                qualityLabel = "Item ${carouselItems.size + 1}: ${if (subH > 0) "${subH}p " else ""}Video (MP4)"
                            )
                        )
                    }
                } else if (cleanThumb != null) {
                    if (primaryThumbnail == null) primaryThumbnail = cleanThumb
                    val cw = thumbCands?.optJSONObject(0)?.optInt("width", 0)?.takeIf { it > 0 }
                        ?: sub.optInt("original_width", 0)
                    val ch = thumbCands?.optJSONObject(0)?.optInt("height", 0)?.takeIf { it > 0 }
                        ?: sub.optInt("original_height", 0)
                    carouselItems.add(
                        InstagramCarouselItem(
                            index = carouselItems.size + 1,
                            isVideo = false,
                            url = cleanThumb,
                            thumbnailUrl = cleanThumb,
                            width = cw,
                            height = ch,
                            qualityLabel = "Item ${carouselItems.size + 1}: ${if (cw > 0 && ch > 0) "${cw}x$ch " else ""}Photo (JPG)"
                        )
                    )
                }
            }
        }

        // 2. Single / primary Video streams
        val vidArr = node.optJSONArray("video_versions")
        if (vidArr != null && vidArr.length() > 0) {
            for (i in 0 until vidArr.length()) {
                val vObj = vidArr.optJSONObject(i) ?: continue
                val cleanUrl = cleanMediaUrl(vObj.optString("url", ""))
                if (cleanUrl.startsWith("http") && seenVideoUrls.add(cleanUrl)) {
                    val vw = vObj.optInt("width", 0).takeIf { it > 0 } ?: if (i == 0 && origW > 0) origW else 0
                    val vh = vObj.optInt("height", 0).takeIf { it > 0 } ?: if (i == 0 && origH > 0) origH else 0
                    val label = if (vw > 0 || vh > 0) {
                        buildQualityLabel(vh, vw, i)
                    } else if (i == 0) {
                        "Highest Available Quality (MP4)"
                    } else {
                        "Alternative Stream #${i + 1} (MP4)"
                    }
                    videoStreams.add(
                        InstagramVideoStream(
                            url = cleanUrl,
                            width = vw,
                            height = vh,
                            qualityLabel = label,
                            videoCodec = "H.264",
                            audioCodec = "AAC",
                            container = "mp4"
                        )
                    )
                }
            }
        } else {
            val directVidUrl = cleanMediaUrl(node.optString("video_url", ""))
            if (directVidUrl.startsWith("http") && seenVideoUrls.add(directVidUrl)) {
                videoStreams.add(
                    InstagramVideoStream(
                        url = directVidUrl,
                        width = origW,
                        height = origH,
                        qualityLabel = buildQualityLabel(origH, origW, 0),
                        videoCodec = "H.264",
                        audioCodec = "AAC",
                        container = "mp4"
                    )
                )
            }
        }

        // 3. Cover / Image streams
        val imgCands = node.optJSONObject("image_versions2")?.optJSONArray("candidates")
        if (imgCands != null && imgCands.length() > 0) {
            for (i in 0 until imgCands.length()) {
                val cObj = imgCands.optJSONObject(i) ?: continue
                val cleanUrl = cleanMediaUrl(cObj.optString("url", ""))
                if (cleanUrl.startsWith("http") && seenImageUrls.add(cleanUrl)) {
                    if (primaryThumbnail == null) primaryThumbnail = cleanUrl
                    val cw = cObj.optInt("width", 0).takeIf { it > 0 } ?: if (i == 0) origW else 0
                    val ch = cObj.optInt("height", 0).takeIf { it > 0 } ?: if (i == 0) origH else 0
                    imageStreams.add(
                        InstagramImageStream(
                            url = cleanUrl,
                            width = cw,
                            height = ch,
                            qualityLabel = if (cw > 0 && ch > 0) "${cw}x${ch} Photo (JPG)" else "High-Res Photo (JPG)",
                            container = "jpg"
                        )
                    )
                }
            }
        }
        if (imageStreams.isEmpty()) {
            val disp = cleanMediaUrl(node.optString("display_uri", "").ifBlank { node.optString("display_url", "") })
            if (disp.startsWith("http") && seenImageUrls.add(disp)) {
                if (primaryThumbnail == null) primaryThumbnail = disp
                imageStreams.add(
                    InstagramImageStream(
                        url = disp,
                        width = origW,
                        height = origH,
                        qualityLabel = if (origW > 0 && origH > 0) "${origW}x${origH} Photo (JPG)" else "High-Res Photo (JPG)",
                        container = "jpg"
                    )
                )
            }
        }

        if (primaryThumbnail == null && carouselItems.isNotEmpty()) {
            primaryThumbnail = carouselItems.first().thumbnailUrl ?: carouselItems.first().url
        }

        if (videoStreams.isEmpty() && imageStreams.isEmpty() && carouselItems.isEmpty()) {
            throw InstagramException.MediaStreamNotFound()
        }

        val initialContentType = InstagramUrlHandler.detectContentType(originalUrl)
        val productType = node.optString("product_type", "")
        val effectiveContentType = when {
            carouselItems.size > 1 -> InstagramContentType.CAROUSEL
            videoStreams.isNotEmpty() && (initialContentType == InstagramContentType.REEL || productType == "clips") -> InstagramContentType.REEL
            videoStreams.isNotEmpty() -> InstagramContentType.POST
            imageStreams.isNotEmpty() -> InstagramContentType.PHOTO
            else -> initialContentType
        }

        val primaryVideo = videoStreams.firstOrNull()
        return InstagramMediaInfo(
            originalUrl = originalUrl,
            normalizedUrl = InstagramUrlHandler.normalizeUrl(originalUrl),
            shortcode = resolvedShortcode,
            contentType = effectiveContentType,
            title = title,
            author = author,
            thumbnailUrl = primaryThumbnail ?: imageStreams.firstOrNull()?.url,
            durationSeconds = durationSeconds,
            width = primaryVideo?.width?.takeIf { it > 0 } ?: origW,
            height = primaryVideo?.height?.takeIf { it > 0 } ?: origH,
            videoStreams = videoStreams,
            imageStreams = imageStreams,
            carouselItems = carouselItems,
            audioStream = primaryVideo?.let {
                InstagramAudioStream(url = it.url, codec = "AAC", bitrateKbps = 128, durationSeconds = durationSeconds)
            }
        )
    }

    fun parseDesktopHtml(html: String, originalUrl: String, shortcode: String?): InstagramMediaInfo {
        Log.i("Instagram", "[Instagram] Metadata detected in HTML (length: ${html.length})")

        // 1. Check for explicit error states
        if (html.contains("\"pageID\":\"httpErrorPage\"") ||
            html.contains("Sorry, this page isn't available.") ||
            html.contains("Page Not Found")
        ) {
            Log.e("Instagram", "[Instagram] Content is unavailable / deleted")
            throw InstagramException.ContentUnavailable()
        }

        if (html.contains("This Account is Private") || html.contains("This account is private")) {
            Log.w("Instagram", "[Instagram] Account is private")
            throw InstagramException.PrivateContent()
        }

        // 2. Author extraction
        var author = "Instagram Creator"
        val userMatch = Regex(""""(?:user|owner)"\s*:\s*\{[^}]*"username"\s*:\s*"([^"]+)"""").find(html)
        if (userMatch != null) {
            author = userMatch.groupValues[1]
        } else {
            val ogTitle = extractMetaTag(html, "og:title")
            if (!ogTitle.isNullOrBlank() && ogTitle.contains("(@")) {
                author = ogTitle.substringAfter("(@").substringBefore(")").trim()
            }
        }

        // 3. Caption / Title extraction
        var title = "Instagram Media"
        val captionMatch = Regex(""""caption"\s*:\s*\{[^}]*"text"\s*:\s*"([^"]+)"""").find(html)
        if (captionMatch != null) {
            title = unescapeUnicode(captionMatch.groupValues[1]).replace("\\n", " ").trim().take(120)
        } else {
            val ogDesc = extractMetaTag(html, "og:description") ?: extractMetaTag(html, "description")
            if (!ogDesc.isNullOrBlank()) {
                val cleanDesc = unescapeHtml(ogDesc)
                    .substringAfter(": \"")
                    .substringBeforeLast("\"")
                    .take(120)
                if (cleanDesc.isNotBlank()) title = cleanDesc
            }
        }

        // 4. Video Streams extraction
        val videoStreams = mutableListOf<InstagramVideoStream>()
        val seenVideoUrls = mutableSetOf<String>()

        // 4a. Parse video_versions arrays
        val videoArrays = extractJsonArraysForKey(html, "video_versions")
        for (arr in videoArrays) {
            for (i in 0 until arr.length()) {
                val vObj = arr.optJSONObject(i) ?: continue
                val rawUrl = vObj.optString("url", "")
                val cleanUrl = cleanMediaUrl(rawUrl)
                if (cleanUrl.isNotBlank() && cleanUrl.startsWith("http") && !seenVideoUrls.contains(cleanUrl)) {
                    seenVideoUrls.add(cleanUrl)
                    var width = vObj.optInt("width", 0)
                    var height = vObj.optInt("height", 0)

                    // Fallback to decode efg token in URL if width/height missing
                    if (width == 0 && height == 0) {
                        val inferredRes = inferResolutionFromUrl(cleanUrl)
                        width = inferredRes.first
                        height = inferredRes.second
                    }

                    val qualityLabel = buildQualityLabel(height, width, videoStreams.size)
                    videoStreams.add(
                        InstagramVideoStream(
                            url = cleanUrl,
                            width = width,
                            height = height,
                            qualityLabel = qualityLabel,
                            videoCodec = "H.264",
                            audioCodec = "AAC",
                            container = "mp4"
                        )
                    )
                }
            }
        }

        // 4b. Parse direct video_url / playable_url matches
        if (videoStreams.isEmpty()) {
            val directVideoRegex = Regex("""(?:video_url|playable_url|browser_native_hd_url)\s*[:=]\s*\\*["']([^\\"'}\s]+)""")
            for (m in directVideoRegex.findAll(html)) {
                val cleanUrl = cleanMediaUrl(m.groupValues[1])
                if (cleanUrl.isNotBlank() && cleanUrl.startsWith("http") && !seenVideoUrls.contains(cleanUrl)) {
                    seenVideoUrls.add(cleanUrl)
                    val inferred = inferResolutionFromUrl(cleanUrl)
                    videoStreams.add(
                        InstagramVideoStream(
                            url = cleanUrl,
                            width = inferred.first,
                            height = inferred.second,
                            qualityLabel = buildQualityLabel(inferred.second, inferred.first, videoStreams.size),
                            videoCodec = "H.264",
                            audioCodec = "AAC",
                            container = "mp4"
                        )
                    )
                }
            }

            val keyUrl = extractUrlAfterKey(html, "video_url") ?: extractUrlAfterKey(html, "playable_url")
            if (keyUrl != null && !seenVideoUrls.contains(keyUrl)) {
                seenVideoUrls.add(keyUrl)
                val inferred = inferResolutionFromUrl(keyUrl)
                videoStreams.add(
                    InstagramVideoStream(
                        url = keyUrl,
                        width = inferred.first,
                        height = inferred.second,
                        qualityLabel = buildQualityLabel(inferred.second, inferred.first, videoStreams.size),
                        videoCodec = "H.264",
                        audioCodec = "AAC",
                        container = "mp4"
                    )
                )
            }
        }

        // 4c. OpenGraph og:video tags fallback
        if (videoStreams.isEmpty()) {
            val ogVideo = extractMetaTag(html, "og:video") ?: extractMetaTag(html, "og:video:secure_url")
            if (!ogVideo.isNullOrBlank()) {
                val cleanUrl = cleanMediaUrl(ogVideo)
                if (cleanUrl.startsWith("http") && !seenVideoUrls.contains(cleanUrl)) {
                    seenVideoUrls.add(cleanUrl)
                    videoStreams.add(
                        InstagramVideoStream(
                            url = cleanUrl,
                            qualityLabel = "High Quality Video (MP4)",
                            videoCodec = "H.264",
                            audioCodec = "AAC",
                            container = "mp4"
                        )
                    )
                }
            }
        }

        // 5. Image Streams extraction
        val imageStreams = mutableListOf<InstagramImageStream>()
        val seenImageUrls = mutableSetOf<String>()
        var primaryThumbnail: String? = null

        // 5a. Parse image_versions2 candidates
        val imageArrays = extractJsonArraysForKey(html, "candidates")
        for (arr in imageArrays) {
            for (i in 0 until arr.length()) {
                val cObj = arr.optJSONObject(i) ?: continue
                val rawUrl = cObj.optString("url", "")
                val cleanUrl = cleanMediaUrl(rawUrl)
                if (cleanUrl.isNotBlank() && cleanUrl.startsWith("http") && !seenImageUrls.contains(cleanUrl)) {
                    seenImageUrls.add(cleanUrl)
                    val width = cObj.optInt("width", 0)
                    val height = cObj.optInt("height", 0)
                    if (primaryThumbnail == null) primaryThumbnail = cleanUrl

                    val qualityLabel = if (width > 0 && height > 0) {
                        "${width}x${height} Image (JPG)"
                    } else {
                        "High-Res Photo (JPG)"
                    }

                    imageStreams.add(
                        InstagramImageStream(
                            url = cleanUrl,
                            width = width,
                            height = height,
                            qualityLabel = qualityLabel,
                            container = "jpg"
                        )
                    )
                }
            }
        }

        // 5b. Parse display_resources or display_url
        val displayUrlRegex = Regex(""""display_url"\s*:\s*"([^"]+)"""")
        for (m in displayUrlRegex.findAll(html)) {
            val cleanUrl = cleanMediaUrl(m.groupValues[1])
            if (cleanUrl.isNotBlank() && cleanUrl.startsWith("http") && !seenImageUrls.contains(cleanUrl)) {
                seenImageUrls.add(cleanUrl)
                if (primaryThumbnail == null) primaryThumbnail = cleanUrl
                imageStreams.add(
                    InstagramImageStream(
                        url = cleanUrl,
                        qualityLabel = "Full Resolution Photo (JPG)",
                        container = "jpg"
                    )
                )
            }
        }

        // 5c. OpenGraph og:image fallback
        if (imageStreams.isEmpty()) {
            val ogImage = extractMetaTag(html, "og:image") ?: extractMetaTag(html, "og:image:secure_url")
            if (!ogImage.isNullOrBlank()) {
                val cleanUrl = cleanMediaUrl(ogImage)
                if (cleanUrl.startsWith("http") && !seenImageUrls.contains(cleanUrl)) {
                    seenImageUrls.add(cleanUrl)
                    if (primaryThumbnail == null) primaryThumbnail = cleanUrl
                    imageStreams.add(
                        InstagramImageStream(
                            url = cleanUrl,
                            qualityLabel = "Cover Image (JPG)",
                            container = "jpg"
                        )
                    )
                }
            }
        }

        // 6. Carousel Items extraction (multi-item posts)
        val carouselItems = extractCarouselItems(html)

        // Merge carousel streams into videoStreams and imageStreams
        for (item in carouselItems) {
            if (item.isVideo && item.url.isNotBlank() && !seenVideoUrls.contains(item.url)) {
                seenVideoUrls.add(item.url)
                val inferred = inferResolutionFromUrl(item.url)
                val w = if (item.width > 0) item.width else inferred.first
                val h = if (item.height > 0) item.height else inferred.second
                videoStreams.add(
                    InstagramVideoStream(
                        url = item.url,
                        width = w,
                        height = h,
                        qualityLabel = "Item ${item.index} Video (MP4)",
                        videoCodec = "H.264",
                        audioCodec = "AAC",
                        container = "mp4"
                    )
                )
            } else if (!item.isVideo && item.url.isNotBlank() && !seenImageUrls.contains(item.url)) {
                seenImageUrls.add(item.url)
                imageStreams.add(
                    InstagramImageStream(
                        url = item.url,
                        width = item.width,
                        height = item.height,
                        qualityLabel = "Item ${item.index} Photo (JPG)",
                        container = "jpg"
                    )
                )
            }
        }

        // If carousel items exist, set primary thumbnail from first item if needed
        if (primaryThumbnail == null && carouselItems.isNotEmpty()) {
            primaryThumbnail = carouselItems.first().thumbnailUrl ?: carouselItems.first().url
        }

        Log.i("Instagram", "[Instagram] Media streams found: ${videoStreams.size} videos, ${imageStreams.size} images, ${carouselItems.size} carousel items")

        if (videoStreams.isEmpty() && imageStreams.isEmpty() && carouselItems.isEmpty()) {
            throw InstagramException.MediaStreamNotFound()
        }

        val initialContentType = InstagramUrlHandler.detectContentType(originalUrl)
        val effectiveContentType = when {
            carouselItems.size > 1 -> InstagramContentType.CAROUSEL
            videoStreams.isNotEmpty() && initialContentType == InstagramContentType.REEL -> InstagramContentType.REEL
            videoStreams.isNotEmpty() -> InstagramContentType.POST
            imageStreams.isNotEmpty() -> InstagramContentType.PHOTO
            else -> initialContentType
        }

        val primaryVideo = videoStreams.firstOrNull()
        val audioStream = if (primaryVideo != null) {
            InstagramAudioStream(
                url = primaryVideo.url,
                codec = "AAC",
                bitrateKbps = 128
            )
        } else null

        return InstagramMediaInfo(
            originalUrl = originalUrl,
            normalizedUrl = InstagramUrlHandler.normalizeUrl(originalUrl),
            shortcode = shortcode,
            contentType = effectiveContentType,
            title = title,
            author = author,
            thumbnailUrl = primaryThumbnail ?: imageStreams.firstOrNull()?.url,
            durationSeconds = 0L,
            width = primaryVideo?.width ?: imageStreams.firstOrNull()?.width ?: 0,
            height = primaryVideo?.height ?: imageStreams.firstOrNull()?.height ?: 0,
            videoStreams = videoStreams,
            imageStreams = imageStreams,
            carouselItems = carouselItems,
            audioStream = audioStream
        )
    }

    fun parseEmbedHtml(html: String, originalUrl: String, shortcode: String?): InstagramMediaInfo {
        Log.i("Instagram", "[Instagram] Parsing embed HTML (length: ${html.length})")

        // 1. Extract Author
        var author = "Instagram Creator"
        val authorMatch = Regex("""class=["']CaptionUsername["'][^>]*>([^<]+)</a>""").find(html)
            ?: Regex("""\\?"username\\?"\s*:\s*\\?"([^\\"]+)\\?""").find(html)
        if (authorMatch != null) {
            author = authorMatch.groupValues[1].trim()
        }

        // 2. Extract Title / Caption
        var title = "Instagram Post"
        val captionMatch = Regex("""class=["']Caption["'][^>]*>(.*?)</div>""", RegexOption.DOT_MATCHES_ALL).find(html)
        if (captionMatch != null) {
            title = unescapeHtml(captionMatch.groupValues[1].replace(Regex("<[^>]+>"), " ")).trim().take(120)
        } else {
            val ogTitle = extractMetaTag(html, "og:title")
            if (!ogTitle.isNullOrBlank()) title = ogTitle.take(120)
        }

        val videoStreams = mutableListOf<InstagramVideoStream>()
        val imageStreams = mutableListOf<InstagramImageStream>()
        val seenVideoUrls = mutableSetOf<String>()
        val seenImageUrls = mutableSetOf<String>()
        var primaryThumbnail: String? = null

        // 3. Extract Carousel Items first (embeds often have sidecars)
        val carouselItems = extractCarouselItems(html)
        for (item in carouselItems) {
            if (item.isVideo && item.url.isNotBlank() && !seenVideoUrls.contains(item.url)) {
                seenVideoUrls.add(item.url)
                videoStreams.add(
                    InstagramVideoStream(
                        url = item.url,
                        width = item.width,
                        height = item.height,
                        qualityLabel = "Item ${item.index} Video (MP4)",
                        videoCodec = "H.264",
                        audioCodec = "AAC",
                        container = "mp4"
                    )
                )
            } else if (!item.isVideo && item.url.isNotBlank() && !seenImageUrls.contains(item.url)) {
                seenImageUrls.add(item.url)
                if (primaryThumbnail == null) primaryThumbnail = item.url
                imageStreams.add(
                    InstagramImageStream(
                        url = item.url,
                        width = item.width,
                        height = item.height,
                        qualityLabel = "Item ${item.index} Photo (JPG)",
                        container = "jpg"
                    )
                )
            }
        }

        // 4. Extract Video from embed (direct video_url)
        val directVideo = extractUrlAfterKey(html, "video_url")
            ?: Regex("""video_url["']?\s*[:=]\s*["']([^"']+)["']""").find(html)?.groupValues?.get(1)?.let { cleanMediaUrl(it) }
        if (directVideo != null && directVideo.startsWith("http") && !seenVideoUrls.contains(directVideo)) {
            seenVideoUrls.add(directVideo)
            videoStreams.add(
                InstagramVideoStream(
                    url = directVideo,
                    qualityLabel = "High Quality Video (MP4)",
                    videoCodec = "H.264",
                    audioCodec = "AAC",
                    container = "mp4"
                )
            )
        }

        // 5. Extract Images from embed (direct display_url)
        val directImage = extractUrlAfterKey(html, "display_url")
            ?: Regex("""class=["']EmbeddedMediaImage["'][^>]*src=["']([^"']+)["']""").find(html)?.groupValues?.get(1)?.let { cleanMediaUrl(it) }
        if (directImage != null && directImage.startsWith("http") && !seenImageUrls.contains(directImage)) {
            seenImageUrls.add(directImage)
            if (primaryThumbnail == null) primaryThumbnail = directImage
            imageStreams.add(
                InstagramImageStream(
                    url = directImage,
                    qualityLabel = if (videoStreams.isEmpty()) "High-Res Photo (JPG)" else "Cover Image (JPG)",
                    container = "jpg"
                )
            )
        }

        if (videoStreams.isEmpty() && imageStreams.isEmpty() && carouselItems.isEmpty()) {
            throw InstagramException.MediaStreamNotFound()
        }

        if (primaryThumbnail == null && carouselItems.isNotEmpty()) {
            primaryThumbnail = carouselItems.first().thumbnailUrl ?: carouselItems.first().url
        }

        val initialContentType = InstagramUrlHandler.detectContentType(originalUrl)
        val effectiveContentType = when {
            carouselItems.size > 1 -> InstagramContentType.CAROUSEL
            videoStreams.isNotEmpty() && initialContentType == InstagramContentType.REEL -> InstagramContentType.REEL
            videoStreams.isNotEmpty() -> InstagramContentType.POST
            imageStreams.isNotEmpty() -> InstagramContentType.PHOTO
            else -> initialContentType
        }

        val primaryVideo = videoStreams.firstOrNull()
        val audioStream = if (primaryVideo != null) {
            InstagramAudioStream(url = primaryVideo.url, codec = "AAC", bitrateKbps = 128)
        } else null

        return InstagramMediaInfo(
            originalUrl = originalUrl,
            normalizedUrl = InstagramUrlHandler.normalizeUrl(originalUrl),
            shortcode = shortcode,
            contentType = effectiveContentType,
            title = title,
            author = author,
            thumbnailUrl = primaryThumbnail ?: imageStreams.firstOrNull()?.url,
            videoStreams = videoStreams,
            imageStreams = imageStreams,
            carouselItems = carouselItems,
            audioStream = audioStream
        )
    }

    fun parseApiV1Response(jsonStr: String, originalUrl: String, shortcode: String?): InstagramMediaInfo {
        Log.i("Instagram", "[Instagram] Parsing API v1 JSON response")
        val root = JSONObject(jsonStr)
        val items = root.optJSONArray("items") ?: throw InstagramException.MediaStreamNotFound()
        if (items.length() == 0) throw InstagramException.MediaStreamNotFound()

        val item = items.getJSONObject(0)
        val user = item.optJSONObject("user")
        val author = user?.optString("username", "Instagram Creator") ?: "Instagram Creator"
        val caption = item.optJSONObject("caption")?.optString("text", "Instagram Media") ?: "Instagram Media"
        val title = caption.take(120)

        val videoStreams = mutableListOf<InstagramVideoStream>()
        val imageStreams = mutableListOf<InstagramImageStream>()
        val carouselItems = mutableListOf<InstagramCarouselItem>()
        var primaryThumbnail: String? = null

        // Check for carousel_media
        val carouselMedia = item.optJSONArray("carousel_media")
        if (carouselMedia != null && carouselMedia.length() > 0) {
            for (i in 0 until carouselMedia.length()) {
                val subItem = carouselMedia.getJSONObject(i)
                val mediaType = subItem.optInt("media_type", 1) // 1=photo, 2=video
                val isVideo = mediaType == 2

                if (isVideo) {
                    val vids = subItem.optJSONArray("video_versions")
                    val vUrl = vids?.optJSONObject(0)?.optString("url", "") ?: ""
                    val w = vids?.optJSONObject(0)?.optInt("width", 0) ?: 0
                    val h = vids?.optJSONObject(0)?.optInt("height", 0) ?: 0
                    val thumbUrl = subItem.optJSONObject("image_versions2")?.optJSONArray("candidates")?.optJSONObject(0)?.optString("url")

                    if (vUrl.isNotBlank()) {
                        carouselItems.add(
                            InstagramCarouselItem(
                                index = i + 1,
                                isVideo = true,
                                url = cleanMediaUrl(vUrl),
                                thumbnailUrl = thumbUrl?.let { cleanMediaUrl(it) },
                                width = w,
                                height = h,
                                qualityLabel = "Item ${i + 1}: ${if (h > 0) "${h}p " else ""}Video (MP4)"
                            )
                        )
                    }
                } else {
                    val cands = subItem.optJSONObject("image_versions2")?.optJSONArray("candidates")
                    val imgUrl = cands?.optJSONObject(0)?.optString("url", "") ?: ""
                    val w = cands?.optJSONObject(0)?.optInt("width", 0) ?: 0
                    val h = cands?.optJSONObject(0)?.optInt("height", 0) ?: 0
                    if (imgUrl.isNotBlank()) {
                        val clean = cleanMediaUrl(imgUrl)
                        if (primaryThumbnail == null) primaryThumbnail = clean
                        carouselItems.add(
                            InstagramCarouselItem(
                                index = i + 1,
                                isVideo = false,
                                url = clean,
                                thumbnailUrl = clean,
                                width = w,
                                height = h,
                                qualityLabel = "Item ${i + 1}: ${if (w > 0) "${w}x$h " else ""}Photo (JPG)"
                            )
                        )
                    }
                }
            }
        }

        // Single video
        val vids = item.optJSONArray("video_versions")
        if (vids != null && vids.length() > 0) {
            for (i in 0 until vids.length()) {
                val v = vids.getJSONObject(i)
                val rawUrl = v.optString("url", "")
                val cleanUrl = cleanMediaUrl(rawUrl)
                if (cleanUrl.isNotBlank()) {
                    val w = v.optInt("width", 0)
                    val h = v.optInt("height", 0)
                    videoStreams.add(
                        InstagramVideoStream(
                            url = cleanUrl,
                            width = w,
                            height = h,
                            qualityLabel = buildQualityLabel(h, w, i),
                            videoCodec = "H.264",
                            audioCodec = "AAC",
                            container = "mp4"
                        )
                    )
                }
            }
        }

        // Single images
        val cands = item.optJSONObject("image_versions2")?.optJSONArray("candidates")
        if (cands != null && cands.length() > 0) {
            for (i in 0 until cands.length()) {
                val cand = cands.getJSONObject(i)
                val rawUrl = cand.optString("url", "")
                val cleanUrl = cleanMediaUrl(rawUrl)
                if (cleanUrl.isNotBlank()) {
                    if (primaryThumbnail == null) primaryThumbnail = cleanUrl
                    val w = cand.optInt("width", 0)
                    val h = cand.optInt("height", 0)
                    imageStreams.add(
                        InstagramImageStream(
                            url = cleanUrl,
                            width = w,
                            height = h,
                            qualityLabel = if (w > 0) "${w}x${h} Photo (JPG)" else "High-Res Photo (JPG)",
                            container = "jpg"
                        )
                    )
                }
            }
        }

        if (videoStreams.isEmpty() && imageStreams.isEmpty() && carouselItems.isEmpty()) {
            throw InstagramException.MediaStreamNotFound()
        }

        return InstagramMediaInfo(
            originalUrl = originalUrl,
            normalizedUrl = InstagramUrlHandler.normalizeUrl(originalUrl),
            shortcode = shortcode,
            contentType = when {
                carouselItems.size > 1 -> InstagramContentType.CAROUSEL
                videoStreams.isNotEmpty() -> InstagramContentType.POST
                else -> InstagramContentType.PHOTO
            },
            title = title,
            author = author,
            thumbnailUrl = primaryThumbnail ?: imageStreams.firstOrNull()?.url,
            videoStreams = videoStreams,
            imageStreams = imageStreams,
            carouselItems = carouselItems,
            audioStream = videoStreams.firstOrNull()?.let {
                InstagramAudioStream(url = it.url, codec = "AAC", bitrateKbps = 128)
            }
        )
    }

    /**
     * Extracts multi-item carousel edges from GraphQL / Polaris / Embed HTML payloads.
     */
    private fun extractCarouselItems(html: String): List<InstagramCarouselItem> {
        val items = mutableListOf<InstagramCarouselItem>()
        val seenUrls = mutableSetOf<String>()

        // 1. Check for edge_sidecar_to_children (Embed & GraphQL)
        val edgeSidecarPatterns = listOf("\"edge_sidecar_to_children\"", "\\\"edge_sidecar_to_children\\\"")
        for (pattern in edgeSidecarPatterns) {
            val edgeSidecarPos = html.indexOf(pattern)
            if (edgeSidecarPos != -1) {
                val edgesPos = html.indexOf("edges", edgeSidecarPos)
                if (edgesPos != -1) {
                    val bracketOpen = html.indexOf('[', edgesPos)
                    if (bracketOpen != -1 && bracketOpen - edgesPos < 40) {
                        val arrayJson = extractBalancedJsonArray(html, bracketOpen)
                        if (arrayJson != null) {
                            try {
                                val normalizedJson = arrayJson.replace("\\\"", "\"").replace("\\/", "/")
                                val edges = JSONArray(normalizedJson)
                                for (i in 0 until edges.length()) {
                                    val node = edges.getJSONObject(i).optJSONObject("node") ?: continue
                                    val isVideo = node.optBoolean("is_video", false)
                                    val displayUrl = cleanMediaUrl(node.optString("display_url", ""))
                                    val videoUrl = cleanMediaUrl(node.optString("video_url", ""))
                                    val dim = node.optJSONObject("dimensions")
                                    val w = dim?.optInt("width", 0) ?: 0
                                    val h = dim?.optInt("height", 0) ?: 0

                                    if (isVideo && videoUrl.isNotBlank() && !seenUrls.contains(videoUrl)) {
                                        seenUrls.add(videoUrl)
                                        items.add(
                                            InstagramCarouselItem(
                                                index = items.size + 1,
                                                isVideo = true,
                                                url = videoUrl,
                                                thumbnailUrl = displayUrl.takeIf { it.isNotBlank() },
                                                width = w,
                                                height = h,
                                                qualityLabel = "Item ${items.size + 1}: Video (MP4)"
                                            )
                                        )
                                    } else if (displayUrl.isNotBlank() && !seenUrls.contains(displayUrl)) {
                                        seenUrls.add(displayUrl)
                                        items.add(
                                            InstagramCarouselItem(
                                                index = items.size + 1,
                                                isVideo = false,
                                                url = displayUrl,
                                                thumbnailUrl = displayUrl,
                                                width = w,
                                                height = h,
                                                qualityLabel = "Item ${items.size + 1}: Photo (JPG)"
                                            )
                                        )
                                    }
                                }
                                if (items.isNotEmpty()) return items
                            } catch (e: Exception) {
                                Log.d(TAG, "Failed to parse edge_sidecar_to_children array: ${e.message}")
                            }
                        }
                    }
                }
            }
        }

        // 2. Check for carousel_media (Polaris SSR & API responses)
        val carouselMediaPatterns = listOf("\"carousel_media\"", "\\\"carousel_media\\\"")
        for (pattern in carouselMediaPatterns) {
            var startPos = 0
            while (startPos < html.length) {
                val cmPos = html.indexOf(pattern, startPos)
                if (cmPos == -1) break
                val bracketOpen = html.indexOf('[', cmPos)
                if (bracketOpen != -1 && bracketOpen - cmPos < 60) {
                    val arrayJson = extractBalancedJsonArray(html, bracketOpen)
                    if (arrayJson != null) {
                        try {
                            val normalizedJson = arrayJson.replace("\\\"", "\"").replace("\\/", "/")
                            val arr = JSONArray(normalizedJson)
                            if (arr.length() > 0 && arr.optJSONObject(0) != null) {
                                for (i in 0 until arr.length()) {
                                    val it = arr.optJSONObject(i) ?: continue
                                    val mType = it.optInt("media_type", 1)
                                    val isVideo = it.optBoolean("is_video", false) || mType == 2 || it.has("video_versions")
                                    val vids = it.optJSONArray("video_versions")
                                    val cands = it.optJSONObject("image_versions2")?.optJSONArray("candidates")

                                    if (isVideo && vids != null && vids.length() > 0) {
                                        val vObj = vids.getJSONObject(0)
                                        val vUrl = cleanMediaUrl(vObj.optString("url", ""))
                                        val thumbUrl = cands?.optJSONObject(0)?.optString("url")?.let { cleanMediaUrl(it) }
                                        val w = vObj.optInt("width", 0)
                                        val h = vObj.optInt("height", 0)
                                        if (vUrl.isNotBlank() && !seenUrls.contains(vUrl)) {
                                            seenUrls.add(vUrl)
                                            items.add(
                                                InstagramCarouselItem(
                                                    index = items.size + 1,
                                                    isVideo = true,
                                                    url = vUrl,
                                                    thumbnailUrl = thumbUrl,
                                                    width = w,
                                                    height = h,
                                                    qualityLabel = "Item ${items.size + 1}: Video (MP4)"
                                                )
                                            )
                                        }
                                    } else if (cands != null && cands.length() > 0) {
                                        val cObj = cands.getJSONObject(0)
                                        val imgUrl = cleanMediaUrl(cObj.optString("url", ""))
                                        val w = cObj.optInt("width", 0)
                                        val h = cObj.optInt("height", 0)
                                        if (imgUrl.isNotBlank() && !seenUrls.contains(imgUrl)) {
                                            seenUrls.add(imgUrl)
                                            items.add(
                                                InstagramCarouselItem(
                                                    index = items.size + 1,
                                                    isVideo = false,
                                                    url = imgUrl,
                                                    thumbnailUrl = imgUrl,
                                                    width = w,
                                                    height = h,
                                                    qualityLabel = "Item ${items.size + 1}: Photo (JPG)"
                                                )
                                            )
                                        }
                                    }
                                }
                                if (items.isNotEmpty()) return items
                            }
                        } catch (_: Exception) {}
                    }
                }
                startPos = cmPos + pattern.length
            }
        }

        return items
    }

    fun extractUrlAfterKey(text: String, key: String): String? {
        var pos = 0
        while (pos < text.length) {
            val keyIdx = text.indexOf(key, pos)
            if (keyIdx == -1) break
            val httpsIdx = text.indexOf("https:", keyIdx)
            if (httpsIdx != -1 && httpsIdx - keyIdx < 70) {
                var end = httpsIdx
                while (end < text.length && text[end] != '"' && text[end] != '\'' && text[end] != ' ' && text[end] != '\r' && text[end] != '\n') {
                    if (text[end] == '\\' && end + 1 < text.length && (text[end + 1] == '"' || text[end + 1] == '\'')) {
                        break
                    }
                    end++
                }
                val raw = text.substring(httpsIdx, end)
                val clean = cleanMediaUrl(raw)
                if (clean.startsWith("http")) return clean
            }
            pos = keyIdx + key.length
        }
        return null
    }

    /**
     * Extracts JSON arrays associated with a key by balancing brackets,
     * ensuring we do not truncate when multiple objects are present.
     */
    private fun extractJsonArraysForKey(text: String, key: String): List<JSONArray> {
        val results = mutableListOf<JSONArray>()
        val searchPatterns = listOf("\"$key\"", "\\\"$key\\\"")

        for (searchPattern in searchPatterns) {
            var startIndex = 0
            while (startIndex < text.length) {
                val keyIndex = text.indexOf(searchPattern, startIndex)
                if (keyIndex == -1) break

                val colonIndex = text.indexOf(':', keyIndex + searchPattern.length)
                if (colonIndex == -1) break

                // Find next non-whitespace char after colon
                var openBracket = -1
                for (i in colonIndex + 1 until (colonIndex + 50).coerceAtMost(text.length)) {
                    if (text[i] == '[') {
                        openBracket = i
                        break
                    } else if (!text[i].isWhitespace() && text[i] != '\\') {
                        break
                    }
                }

                if (openBracket != -1) {
                    val arrayStr = extractBalancedJsonArray(text, openBracket)
                    if (arrayStr != null) {
                        try {
                            val normalized = arrayStr.replace("\\\"", "\"").replace("\\/", "/")
                            results.add(JSONArray(normalized))
                        } catch (_: Exception) {}
                    }
                }

                startIndex = keyIndex + searchPattern.length
            }
        }

        return results
    }

    private fun extractBalancedJsonArray(text: String, openBracketIndex: Int): String? {
        var depth = 0
        var inString = false
        var escape = false

        for (i in openBracketIndex until text.length) {
            val c = text[i]
            if (escape) {
                escape = false
                continue
            }
            if (c == '\\') {
                escape = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == '[') depth++
                else if (c == ']') {
                    depth--
                    if (depth == 0) {
                        return text.substring(openBracketIndex, i + 1)
                    }
                }
            }
        }
        return null
    }

    fun cleanMediaUrl(raw: String): String {
        var u = raw.replace("\\/", "/").replace("\\\\/", "/")
        try {
            val unicodeRegex = Regex("""\\u([0-9a-fA-F]{4})""")
            u = unicodeRegex.replace(u) { match ->
                val code = match.groupValues[1].toInt(16)
                code.toChar().toString()
            }
        } catch (_: Exception) {}
        return u.replace("&amp;", "&")
            .replace("\"", "")
            .replace("\\", "")
            .trim()
    }

    private fun unescapeUnicode(str: String): String {
        return try {
            val regex = Regex("""\\u([0-9a-fA-F]{4})""")
            regex.replace(str) { match ->
                val code = match.groupValues[1].toInt(16)
                code.toChar().toString()
            }
        } catch (_: Exception) {
            str
        }
    }

    private fun unescapeHtml(str: String): String {
        return str.replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
    }

    private fun extractMetaTag(html: String, property: String): String? {
        val regex = Regex("""<meta\s+property=["']$property["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val match = regex.find(html) ?: run {
            val altRegex = Regex("""<meta\s+content=["']([^"']+)["']\s+property=["']$property["']""", RegexOption.IGNORE_CASE)
            altRegex.find(html)
        } ?: run {
            val nameRegex = Regex("""<meta\s+name=["']$property["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            nameRegex.find(html)
        }
        return match?.groupValues?.get(1)
    }

    /**
     * Decodes resolution hint from Instagram CDN URL's base64 "efg" parameter
     * or URL path hints (e.g. 1080, 720, 640, 480).
     */
    private fun inferResolutionFromUrl(url: String): Pair<Int, Int> {
        // 1. Try base64 efg param
        val efgMatch = Regex("""[?&]efg=([a-zA-Z0-9%_-]+)""").find(url)
        if (efgMatch != null) {
            try {
                val rawB64 = java.net.URLDecoder.decode(efgMatch.groupValues[1], "UTF-8")
                val decoded = try {
                    String(java.util.Base64.getDecoder().decode(rawB64))
                } catch (_: Exception) {
                    try {
                        String(Base64.decode(rawB64, Base64.DEFAULT))
                    } catch (_: Exception) { "" }
                }
                if (decoded.contains(".1080.")) return Pair(1080, 1920)
                if (decoded.contains(".720.")) return Pair(720, 1280)
                if (decoded.contains(".640.")) return Pair(640, 640)
                if (decoded.contains(".480.")) return Pair(480, 480)
            } catch (_: Exception) {}
        }

        // 2. Direct string matching in URL
        return when {
            url.contains("1080x1080") || url.contains("1080p") -> Pair(1080, 1080)
            url.contains("720x720") || url.contains("720p") -> Pair(720, 720)
            url.contains("640x640") || url.contains("640p") -> Pair(640, 640)
            else -> Pair(1080, 1920) // Standard Reels aspect ratio
        }
    }

    private fun buildQualityLabel(height: Int, width: Int, index: Int): String {
        val shortDim = if (width > 0 && height > 0) minOf(width, height) else maxOf(width, height)
        return when {
            shortDim >= 1080 -> "1080p Full HD Video (MP4)"
            shortDim >= 720 -> "720p HD Video (MP4)"
            shortDim >= 480 -> "480p SD Video (MP4)"
            shortDim >= 360 -> "360p Video (MP4)"
            shortDim > 0 -> "${shortDim}p Video (MP4)"
            index == 0 -> "Highest Available Quality (MP4)"
            else -> "Standard Quality (MP4)"
        }
    }
}
