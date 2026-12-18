package com.mediaflow.downloader.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

object NetworkClient {

    const val USER_AGENT_DESKTOP =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
    const val USER_AGENT_MOBILE =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"
    const val USER_AGENT_REDDIT = "android:com.mediaflow.downloader:v1.1 (by /u/PocketStudioApp)"

    /** Shared client — used for all metadata/extraction requests. */
    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .dns(FallbackDns)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
        .build()

    /**
     * HTTP GET with automatic retry (up to [maxRetries] attempts, exponential backoff).
     */
    suspend fun get(
        url: String,
        headers: Map<String, String> = emptyMap(),
        userAgent: String = USER_AGENT_DESKTOP,
        maxRetries: Int = 2
    ): Result<String> = withContext(Dispatchers.IO) {
        var lastError: Exception = IOException("Unknown error")
        repeat(maxRetries + 1) { attempt ->
            try {
                val builder = Request.Builder()
                    .url(url)
                    .header("User-Agent", userAgent)
                    .header("Accept", "text/html,application/json,*/*;q=0.9")
                    .header("Accept-Language", "en-US,en;q=0.9")

                headers.forEach { (k, v) -> builder.header(k, v) }

                val response: Response = okHttpClient.newCall(builder.build()).execute()
                if (!response.isSuccessful) {
                    val code = response.code
                    response.close()
                    // Don't retry on client errors (4xx) except 429 (rate limit)
                    if (code in 400..499 && code != 429) {
                        return@withContext Result.failure(IOException("HTTP $code"))
                    }
                    lastError = IOException("HTTP $code")
                } else {
                    val body = response.body?.string() ?: ""
                    return@withContext Result.success(body)
                }
            } catch (e: Exception) {
                lastError = e
            }
            if (attempt < maxRetries) delay(500L * (attempt + 1)) // 500ms, 1000ms backoff
        }
        Result.failure(lastError)
    }

    /**
     * HTTP POST with JSON body and automatic retry.
     */
    suspend fun postJson(
        url: String,
        jsonBody: String,
        headers: Map<String, String> = emptyMap(),
        userAgent: String = USER_AGENT_DESKTOP,
        maxRetries: Int = 2
    ): Result<String> = withContext(Dispatchers.IO) {
        var lastError: Exception = IOException("Unknown error")
        repeat(maxRetries + 1) { attempt ->
            try {
                val mediaType = "application/json; charset=utf-8".toMediaType()
                val body = jsonBody.toRequestBody(mediaType)

                val builder = Request.Builder()
                    .url(url)
                    .post(body)
                    .header("User-Agent", userAgent)
                    .header("Content-Type", "application/json")
                    .header("Accept-Language", "en-US,en;q=0.9")

                headers.forEach { (k, v) -> builder.header(k, v) }

                val response: Response = okHttpClient.newCall(builder.build()).execute()
                if (!response.isSuccessful) {
                    val code = response.code
                    response.close()
                    if (code in 400..499 && code != 429) {
                        return@withContext Result.failure(IOException("HTTP $code"))
                    }
                    lastError = IOException("HTTP $code")
                } else {
                    val responseText = response.body?.string() ?: ""
                    return@withContext Result.success(responseText)
                }
            } catch (e: Exception) {
                lastError = e
            }
            if (attempt < maxRetries) delay(500L * (attempt + 1))
        }
        Result.failure(lastError)
    }

    /**
     * HTTP POST with form URL encoded parameters.
     */
    suspend fun postForm(
        url: String,
        formParams: Map<String, String>,
        headers: Map<String, String> = emptyMap(),
        userAgent: String = USER_AGENT_DESKTOP,
        maxRetries: Int = 2
    ): Result<String> = withContext(Dispatchers.IO) {
        var lastError: Exception = IOException("Unknown error")
        repeat(maxRetries + 1) { attempt ->
            try {
                val formBuilder = okhttp3.FormBody.Builder()
                formParams.forEach { (k, v) -> formBuilder.add(k, v) }

                val builder = Request.Builder()
                    .url(url)
                    .post(formBuilder.build())
                    .header("User-Agent", userAgent)
                    .header("Accept-Language", "en-US,en;q=0.9")

                headers.forEach { (k, v) -> builder.header(k, v) }

                val response: Response = okHttpClient.newCall(builder.build()).execute()
                if (!response.isSuccessful) {
                    val code = response.code
                    response.close()
                    if (code in 400..499 && code != 429) {
                        return@withContext Result.failure(IOException("HTTP $code"))
                    }
                    lastError = IOException("HTTP $code")
                } else {
                    val responseText = response.body?.string() ?: ""
                    return@withContext Result.success(responseText)
                }
            } catch (e: Exception) {
                lastError = e
            }
            if (attempt < maxRetries) delay(500L * (attempt + 1))
        }
        Result.failure(lastError)
    }

    suspend fun resolveFinalUrl(
        initialUrl: String,
        userAgent: String = USER_AGENT_DESKTOP
    ): String = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(initialUrl)
                .header("User-Agent", userAgent)
                .get()
                .build()
            okHttpClient.newCall(request).execute().use { response ->
                response.request.url.toString()
            }
        } catch (e: Exception) {
            initialUrl
        }
    }
}
