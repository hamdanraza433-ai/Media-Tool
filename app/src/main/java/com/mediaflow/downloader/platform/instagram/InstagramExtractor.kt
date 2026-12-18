package com.mediaflow.downloader.platform.instagram

import android.util.Log
import com.mediaflow.downloader.data.model.MediaInfo
import com.mediaflow.downloader.data.model.Platform
import com.mediaflow.downloader.domain.extractor.MediaExtractor
import com.mediaflow.downloader.util.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder

class InstagramExtractor : MediaExtractor {

    companion object {
        private const val TAG = "Instagram"
        private const val IG_APP_ID = "936619743392459"
        private const val GRAPHQL_ENDPOINT = "https://www.instagram.com/api/graphql"
        private const val DOC_ID_POLARIS_MEDIA = "27130156389949648"
        private const val FRIENDLY_NAME_POLARIS_MEDIA = "PolarisLoggedOutDesktopWWWPostRootContentQuery"
        private const val DOC_ID_POST_QUERY_V1 = "8845758582119845"
        private const val FRIENDLY_NAME_POST_QUERY = "PolarisPostActionLoadPostQueryQuery"
        const val USER_AGENT_CRAWLER = "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"
        const val USER_AGENT_IPHONE = "Mozilla/5.0 (iPhone; CPU iPhone OS 16_6 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/16.6 Mobile/15E148 Safari/604.1"
    }

    @Volatile
    private var cachedCsrfToken: String = "missing"
    @Volatile
    private var cachedLsdToken: String = "AVqbxe3J_YA"
    @Volatile
    private var cachedCookieHeader: String = ""
    @Volatile
    private var sessionFetchedAtMs: Long = 0L

    override val supportedPlatform: Platform = Platform.INSTAGRAM

    override fun canHandle(url: String): Boolean {
        return InstagramUrlHandler.canHandle(url)
    }

    override suspend fun extract(url: String): Result<MediaInfo> {
        Log.i(TAG, "[Instagram] URL received: $url")

        var normalizedUrl = InstagramUrlHandler.normalizeUrl(url)

        // New Instagram share links (/share/<opaque> or /s/<code>) can carry an opaque token
        // instead of the real media shortcode. Follow HTTP and canonical HTML redirects first.
        if (InstagramUrlHandler.isShareLink(normalizedUrl)) {
            val resolvedUrl = resolveShareUrl(normalizedUrl)
            val resolvedShortcode = InstagramUrlHandler.extractShortcode(resolvedUrl)
            val resolvedStory = InstagramUrlHandler.extractStoryInfo(resolvedUrl)
            if (InstagramUrlHandler.canHandle(resolvedUrl) &&
                (resolvedShortcode != null || resolvedStory != null)
            ) {
                normalizedUrl = InstagramUrlHandler.normalizeUrl(resolvedUrl)
            }
        }

        Log.i(TAG, "[Instagram] URL normalized: $normalizedUrl")

        val contentType = InstagramUrlHandler.detectContentType(normalizedUrl)
        val isReel = contentType == InstagramContentType.REEL
        Log.i(TAG, "[Instagram] Content type detected: $contentType (isReel=$isReel)")

        // Check if this is a Story URL
        if (contentType == InstagramContentType.STORY) {
            val storyInfo = InstagramUrlHandler.extractStoryInfo(normalizedUrl)
                ?: InstagramUrlHandler.extractStoryInfo(url)
            if (storyInfo != null) {
                Log.i(TAG, "[Instagram] Story URL detected for user: ${storyInfo.username}")
                val storyResult = runCatching { extractStory(storyInfo, url) }
                if (storyResult.isSuccess && storyResult.getOrThrow().formats.isNotEmpty()) {
                    return storyResult
                }
                // Stories require authentication or expire after 24h
                return Result.failure(
                    InstagramException.StoryExpired(storyInfo.username)
                )
            }
        }

        val shortcode = InstagramUrlHandler.extractShortcode(normalizedUrl)
            ?: InstagramUrlHandler.extractShortcode(url)
        if (shortcode.isNullOrBlank()) {
            Log.e(TAG, "[Instagram] Extraction failed: Invalid Instagram URL")
            return Result.failure(InstagramException.InvalidUrl(url))
        }

        Log.i(TAG, "[Instagram] Extraction started for shortcode: $shortcode")
        var lastException: Throwable? = null
        var bestCandidate: MediaInfo? = null

        fun hasVideo(info: MediaInfo): Boolean = info.formats.any { it.mediaType == com.mediaflow.downloader.data.model.MediaType.VIDEO }
        fun isCarousel(info: MediaInfo): Boolean = info.formats.any { it.id.contains("carousel_item_") }

        fun evaluateCandidate(info: MediaInfo): Boolean {
            val gotVideo = hasVideo(info)
            val gotCarousel = isCarousel(info)

            if (gotVideo || gotCarousel) {
                return true
            }

            if (bestCandidate == null) {
                bestCandidate = info
            }
            return false
        }

        val targetUrl = if (isReel) {
            InstagramUrlHandler.buildCleanReelUrl(shortcode)
        } else {
            InstagramUrlHandler.buildCleanPostUrl(shortcode)
        }

        // Strategy 1 (Primary): Polaris Logged-Out Web GraphQL (/api/graphql)
        // Returns full Media/Reel/Carousel/Image JSON directly without requiring user login.
        runCatching {
            val mediaId = InstagramUrlHandler.shortcodeToMediaId(shortcode)
            extractViaPolarisGraphQl(mediaId, url, shortcode)
        }.onSuccess { info ->
            if (info.formats.isNotEmpty()) {
                Log.i(TAG, "[Instagram] Extraction completed via Strategy 1 (Polaris GraphQL)")
                return Result.success(info)
            }
        }.onFailure { e ->
            Log.d(TAG, "[Instagram] Strategy 1 (Polaris GraphQL) failed: ${e.message}")
            lastException = e
        }

        // Strategy 2: Crawler SSR Web Page (Facebook External Hit SSR)
        runCatching {
            extractViaWebPage(targetUrl, url, shortcode, userAgent = USER_AGENT_CRAWLER)
        }.onSuccess { info ->
            if (evaluateCandidate(info)) {
                Log.i(TAG, "[Instagram] Extraction completed via Strategy 2 (Crawler Web Page)")
                return Result.success(info)
            }
        }.onFailure { e ->
            Log.d(TAG, "[Instagram] Strategy 2 failed: ${e.message}")
            if (lastException == null) lastException = e
        }

        // Strategy 3: Instagram Embed Page (/embed/captioned/ with Mobile Safari UA)
        runCatching {
            val embedUrl = InstagramUrlHandler.buildEmbedUrl(shortcode)
            extractViaEmbed(embedUrl, url, shortcode)
        }.onSuccess { info ->
            if (evaluateCandidate(info)) {
                Log.i(TAG, "[Instagram] Extraction completed via Strategy 3 (Embed Page)")
                return Result.success(info)
            }
        }.onFailure { e ->
            Log.d(TAG, "[Instagram] Strategy 3 failed: ${e.message}")
            if (lastException == null) lastException = e
        }

        // Strategy 4: Desktop Web Page Fetch (RelayPrefetchedStreamCache / polaris)
        runCatching {
            extractViaWebPage(targetUrl, url, shortcode, userAgent = NetworkClient.USER_AGENT_DESKTOP)
        }.onSuccess { info ->
            if (evaluateCandidate(info)) {
                Log.i(TAG, "[Instagram] Extraction completed via Strategy 4 (Desktop Web Page)")
                return Result.success(info)
            }
        }.onFailure { e ->
            Log.d(TAG, "[Instagram] Strategy 4 failed: ${e.message}")
            if (lastException == null) lastException = e
        }

        // Strategy 5: Instagram Mobile Web API v1 (X-IG-App-ID)
        runCatching {
            val mediaId = InstagramUrlHandler.shortcodeToMediaId(shortcode)
            extractViaApiV1(mediaId, url, shortcode)
        }.onSuccess { info ->
            if (evaluateCandidate(info)) {
                Log.i(TAG, "[Instagram] Extraction completed via Strategy 5 (API v1)")
                return Result.success(info)
            }
        }.onFailure { e ->
            Log.d(TAG, "[Instagram] Strategy 5 failed: ${e.message}")
            if (lastException == null) lastException = e
        }

        // Strategy 6: Legacy GraphQL Shortcode Query (PolarisPostActionLoadPostQueryQuery)
        runCatching {
            extractViaShortcodeGraphQl(shortcode, url)
        }.onSuccess { info ->
            if (evaluateCandidate(info)) {
                Log.i(TAG, "[Instagram] Extraction completed via Strategy 6 (Shortcode GraphQL)")
                return Result.success(info)
            }
        }.onFailure { e ->
            Log.d(TAG, "[Instagram] Strategy 6 failed: ${e.message}")
            if (lastException == null) lastException = e
        }

        // Strategy 7: oEmbed API fallback (for photos/covers when available and no candidate yet)
        if (!isReel && bestCandidate == null) {
            runCatching {
                extractViaOembed(shortcode, url)
            }.onSuccess { info ->
                if (evaluateCandidate(info)) {
                    Log.i(TAG, "[Instagram] Extraction completed via Strategy 7 (oEmbed)")
                    return Result.success(info)
                }
            }.onFailure { e ->
                Log.d(TAG, "[Instagram] Strategy 7 failed: ${e.message}")
                if (lastException == null) lastException = e
            }
        }

        // If a candidate was found (e.g. valid single photo post when no video/carousel exists), return it
        bestCandidate?.let { candidate ->
            if (candidate.formats.isNotEmpty()) {
                Log.i(TAG, "[Instagram] Returning best candidate media (${candidate.formats.size} formats)")
                return Result.success(candidate)
            }
        }

        Log.e(TAG, "[Instagram] Extraction failed after all strategies. Last error: ${lastException?.message}")
        val failureReason = when (val ex = lastException) {
            is InstagramException -> ex
            else -> InstagramException.ExtractionFailed(
                lastException?.message ?: "Unable to retrieve media information from Instagram. The content may be private or requires login."
            )
        }
        return Result.failure(failureReason)
    }

    private suspend fun resolveShareUrl(shareUrl: String): String {
        val redirected = NetworkClient.resolveFinalUrl(shareUrl)
        if (!InstagramUrlHandler.isShareLink(redirected) && InstagramUrlHandler.extractShortcode(redirected) != null) {
            return redirected
        }
        val html = NetworkClient.get(
            url = redirected,
            headers = mapOf("Accept" to "text/html,application/xhtml+xml,*/*;q=0.8"),
            userAgent = NetworkClient.USER_AGENT_DESKTOP,
            maxRetries = 1
        ).getOrNull() ?: return redirected

        val canonicalMatch = Regex("""<link[^>]+rel=["']canonical["'][^>]+href=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
            ?: Regex("""<meta[^>]+property=["']og:url["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
        val candidateUrl = canonicalMatch?.groupValues?.getOrNull(1)
        if (!candidateUrl.isNullOrBlank() && InstagramUrlHandler.canHandle(candidateUrl)) {
            return candidateUrl
        }
        val embeddedCode = Regex(""""(?:shortcode|code)"\s*:\s*"([A-Za-z0-9_-]{5,})"""").find(html)?.groupValues?.getOrNull(1)
        if (!embeddedCode.isNullOrBlank()) {
            return InstagramUrlHandler.buildCleanPostUrl(embeddedCode)
        }
        return redirected
    }

    private suspend fun ensureSessionTokens(forceRefresh: Boolean = false) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!forceRefresh && cachedCookieHeader.isNotBlank() && (now - sessionFetchedAtMs) < 10 * 60 * 1000L) {
            return@withContext
        }
        try {
            val req = Request.Builder()
                .url("https://www.instagram.com/")
                .header("User-Agent", NetworkClient.USER_AGENT_DESKTOP)
                .header("Accept", "text/html,application/xhtml+xml,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .get()
                .build()
            NetworkClient.okHttpClient.newCall(req).execute().use { resp ->
                val setCookies = resp.headers("Set-Cookie")
                val cookiePairs = mutableListOf<String>()
                for (sc in setCookies) {
                    val pair = sc.substringBefore(";").trim()
                    if (pair.contains("=")) cookiePairs.add(pair)
                    if (pair.startsWith("csrftoken=")) {
                        cachedCsrfToken = pair.substringAfter("csrftoken=").trim()
                    }
                }
                if (cookiePairs.isNotEmpty()) {
                    cachedCookieHeader = cookiePairs.joinToString("; ")
                }
                val body = resp.body?.string().orEmpty()
                if (cachedCsrfToken == "missing" || cachedCsrfToken.isBlank()) {
                    Regex(""""csrf_token"\s*:\s*"([^"]+)"""").find(body)?.groupValues?.getOrNull(1)?.let {
                        cachedCsrfToken = it
                    }
                }
                Regex(""""LSD"\s*,\s*\[\]\s*,\s*\{\s*"token"\s*:\s*"([^"]+)"""").find(body)?.groupValues?.getOrNull(1)?.let {
                    cachedLsdToken = it
                }
                sessionFetchedAtMs = System.currentTimeMillis()
            }
        } catch (e: Exception) {
            Log.d(TAG, "[Instagram] Session warmup optional check failed: ${e.message}")
        }
    }

    private suspend fun extractViaPolarisGraphQl(
        mediaId: String,
        originalUrl: String,
        shortcode: String
    ): MediaInfo = withContext(Dispatchers.IO) {
        ensureSessionTokens(forceRefresh = false)
        val variablesJson = """{"media_id":"$mediaId"}"""
        val responseBody = executeGraphQlRequest(
            friendlyName = FRIENDLY_NAME_POLARIS_MEDIA,
            docId = DOC_ID_POLARIS_MEDIA,
            variablesJson = variablesJson,
            referer = "https://www.instagram.com/p/$shortcode/"
        ).let { firstTry ->
            if (firstTry.isFailure) {
                ensureSessionTokens(forceRefresh = true)
                executeGraphQlRequest(
                    friendlyName = FRIENDLY_NAME_POLARIS_MEDIA,
                    docId = DOC_ID_POLARIS_MEDIA,
                    variablesJson = variablesJson,
                    referer = "https://www.instagram.com/p/$shortcode/"
                ).getOrThrow()
            } else {
                firstTry.getOrThrow()
            }
        }

        val rawInfo = InstagramStreamResolver.parsePolarisGraphQlResponse(responseBody, originalUrl, shortcode)
        val formats = DownloadOptionBuilder.buildOptions(rawInfo)
        MediaInfo(
            id = rawInfo.shortcode ?: shortcode,
            originalUrl = originalUrl,
            platform = Platform.INSTAGRAM,
            title = rawInfo.title,
            author = rawInfo.author,
            thumbnailUrl = rawInfo.thumbnailUrl,
            durationSeconds = rawInfo.durationSeconds,
            formats = formats
        )
    }

    private suspend fun extractViaShortcodeGraphQl(
        shortcode: String,
        originalUrl: String
    ): MediaInfo = withContext(Dispatchers.IO) {
        ensureSessionTokens(forceRefresh = false)
        val variablesJson = """{"shortcode":"$shortcode","fetch_tagged_user_count":null,"hoisted_comment_id":null,"hoisted_reply_id":null}"""
        val responseBody = executeGraphQlRequest(
            friendlyName = FRIENDLY_NAME_POST_QUERY,
            docId = DOC_ID_POST_QUERY_V1,
            variablesJson = variablesJson,
            referer = "https://www.instagram.com/p/$shortcode/"
        ).getOrThrow()

        val rawInfo = InstagramStreamResolver.parsePolarisGraphQlResponse(responseBody, originalUrl, shortcode)
        val formats = DownloadOptionBuilder.buildOptions(rawInfo)
        MediaInfo(
            id = rawInfo.shortcode ?: shortcode,
            originalUrl = originalUrl,
            platform = Platform.INSTAGRAM,
            title = rawInfo.title,
            author = rawInfo.author,
            thumbnailUrl = rawInfo.thumbnailUrl,
            durationSeconds = rawInfo.durationSeconds,
            formats = formats
        )
    }

    private fun executeGraphQlRequest(
        friendlyName: String,
        docId: String,
        variablesJson: String,
        referer: String
    ): Result<String> {
        return try {
            val formBody = FormBody.Builder()
                .add("lsd", cachedLsdToken)
                .add("fb_api_caller_class", "RelayModern")
                .add("fb_api_req_friendly_name", friendlyName)
                .add("server_timestamps", "true")
                .add("variables", variablesJson)
                .add("doc_id", docId)
                .build()

            val builder = Request.Builder()
                .url(GRAPHQL_ENDPOINT)
                .post(formBody)
                .header("User-Agent", NetworkClient.USER_AGENT_DESKTOP)
                .header("Accept", "*/*")
                .header("Accept-Language", "en-US,en;q=0.9")
                .header("X-FB-Friendly-Name", friendlyName)
                .header("X-CSRFToken", cachedCsrfToken)
                .header("X-FB-LSD", cachedLsdToken)
                .header("X-IG-App-ID", IG_APP_ID)
                .header("Origin", "https://www.instagram.com")
                .header("Referer", referer)
                .header("Sec-Fetch-Site", "same-origin")
                .header("Sec-Fetch-Mode", "cors")

            if (cachedCookieHeader.isNotBlank()) {
                builder.header("Cookie", cachedCookieHeader)
            }

            NetworkClient.okHttpClient.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Result.failure(IOException("HTTP ${resp.code}"))
                } else {
                    Result.success(resp.body?.string().orEmpty())
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun extractViaWebPage(
        pageUrl: String,
        originalUrl: String,
        shortcode: String,
        userAgent: String = USER_AGENT_CRAWLER
    ): MediaInfo {
        Log.i(TAG, "[Instagram] Fetching web page: $pageUrl with UA: $userAgent")
        val headers = mapOf(
            "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8",
            "Accept-Language" to "en-US,en;q=0.9",
            "Sec-Fetch-Mode" to "navigate",
            "Sec-Fetch-Site" to "none",
            "Sec-Fetch-User" to "?1",
            "Upgrade-Insecure-Requests" to "1",
            "X-IG-App-ID" to IG_APP_ID
        )

        val response = NetworkClient.get(
            url = pageUrl,
            headers = headers,
            userAgent = userAgent
        )

        val html = response.getOrThrow()
        Log.i(TAG, "[Instagram] HTTP response received (size: ${html.length} chars)")

        val rawInfo = InstagramStreamResolver.parseDesktopHtml(html, originalUrl, shortcode)
        val formats = DownloadOptionBuilder.buildOptions(rawInfo)

        return MediaInfo(
            id = shortcode,
            originalUrl = originalUrl,
            platform = Platform.INSTAGRAM,
            title = rawInfo.title,
            author = rawInfo.author,
            thumbnailUrl = rawInfo.thumbnailUrl,
            durationSeconds = rawInfo.durationSeconds,
            formats = formats
        )
    }

    private suspend fun extractViaEmbed(embedUrl: String, originalUrl: String, shortcode: String): MediaInfo {
        Log.i(TAG, "[Instagram] Fetching embed page: $embedUrl")
        val headers = mapOf(
            "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
            "Accept-Language" to "en-US,en;q=0.9",
            "Referer" to "https://www.instagram.com/"
        )

        val response = NetworkClient.get(
            url = embedUrl,
            headers = headers,
            userAgent = USER_AGENT_IPHONE
        )

        val html = response.getOrThrow()
        Log.i(TAG, "[Instagram] Embed HTTP response received (size: ${html.length} chars)")

        val rawInfo = InstagramStreamResolver.parseEmbedHtml(html, originalUrl, shortcode)
        val formats = DownloadOptionBuilder.buildOptions(rawInfo)

        return MediaInfo(
            id = shortcode,
            originalUrl = originalUrl,
            platform = Platform.INSTAGRAM,
            title = rawInfo.title,
            author = rawInfo.author,
            thumbnailUrl = rawInfo.thumbnailUrl,
            formats = formats
        )
    }

    private suspend fun extractViaApiV1(mediaId: String, originalUrl: String, shortcode: String): MediaInfo {
        val apiUrl = InstagramUrlHandler.buildApiV1Url(mediaId)
        Log.i(TAG, "[Instagram] Querying API v1: $apiUrl")

        val headers = mapOf(
            "X-IG-App-ID" to IG_APP_ID,
            "Accept" to "*/*",
            "Sec-Fetch-Site" to "same-origin",
            "Referer" to "https://www.instagram.com/p/$shortcode/"
        )

        val response = NetworkClient.get(
            url = apiUrl,
            headers = headers,
            userAgent = NetworkClient.USER_AGENT_DESKTOP
        )

        val jsonStr = response.getOrThrow()
        val rawInfo = InstagramStreamResolver.parseApiV1Response(jsonStr, originalUrl, shortcode)
        val formats = DownloadOptionBuilder.buildOptions(rawInfo)

        return MediaInfo(
            id = shortcode,
            originalUrl = originalUrl,
            platform = Platform.INSTAGRAM,
            title = rawInfo.title,
            author = rawInfo.author,
            thumbnailUrl = rawInfo.thumbnailUrl,
            formats = formats
        )
    }

    private suspend fun extractViaOembed(shortcode: String, originalUrl: String): MediaInfo {
        val cleanUrl = "https://www.instagram.com/p/$shortcode/"
        val oembedUrl = "https://api.instagram.com/oembed/?url=${URLEncoder.encode(cleanUrl, "UTF-8")}"
        Log.i(TAG, "[Instagram] Fetching oEmbed: $oembedUrl")

        val response = NetworkClient.get(oembedUrl)
        val json = JSONObject(response.getOrThrow())
        val title = json.optString("title", "Instagram Post")
        val author = json.optString("author_name", "Instagram Creator")
        val thumb = json.optString("thumbnail_url", "")

        if (thumb.isBlank()) throw InstagramException.MediaStreamNotFound()

        val rawInfo = InstagramMediaInfo(
            originalUrl = originalUrl,
            normalizedUrl = cleanUrl,
            shortcode = shortcode,
            contentType = InstagramContentType.PHOTO,
            title = title.take(120),
            author = author,
            thumbnailUrl = thumb,
            imageStreams = listOf(
                InstagramImageStream(
                    url = thumb,
                    qualityLabel = "High-Res Photo (JPG)",
                    container = "jpg"
                )
            )
        )

        val formats = DownloadOptionBuilder.buildOptions(rawInfo)

        return MediaInfo(
            id = shortcode,
            originalUrl = originalUrl,
            platform = Platform.INSTAGRAM,
            title = title.take(120),
            author = author,
            thumbnailUrl = thumb,
            formats = formats
        )
    }

    private suspend fun extractStory(storyInfo: InstagramStoryInfo, originalUrl: String): MediaInfo {
        // Public story extraction attempt via profile/story endpoint
        val storyUrl = "https://www.instagram.com/stories/${storyInfo.username}/"
        val response = NetworkClient.get(
            url = storyUrl,
            headers = mapOf(
                "X-IG-App-ID" to IG_APP_ID,
                "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"
            ),
            userAgent = NetworkClient.USER_AGENT_DESKTOP
        )

        val html = response.getOrThrow()
        if (html.contains("Login • Instagram") || html.contains("login_required")) {
            throw InstagramException.LoginRequired()
        }

        val rawInfo = InstagramStreamResolver.parseDesktopHtml(html, originalUrl, storyInfo.storyId)
        val formats = DownloadOptionBuilder.buildOptions(rawInfo)

        return MediaInfo(
            id = storyInfo.storyId ?: storyInfo.username,
            originalUrl = originalUrl,
            platform = Platform.INSTAGRAM,
            title = "Story by @${storyInfo.username}",
            author = storyInfo.username,
            thumbnailUrl = rawInfo.thumbnailUrl,
            formats = formats
        )
    }
}
