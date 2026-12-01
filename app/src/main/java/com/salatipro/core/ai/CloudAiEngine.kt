package com.salatipro.core.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.coroutineContext

@Serializable
data class CloudChatTurn(
    val role: String, // "user" or "assistant"
    val content: String
)

@Serializable
data class CloudAiRequest(
    val model: String,
    val systemPrompt: String,
    val messages: List<CloudChatTurn>,
    val stream: Boolean = true
)

@Serializable
private data class CloudSseChunk(
    val delta: String = "",
    val done: Boolean = false,
    val error: String? = null
)

/**
 * Primary Cloud AI Engine communicating with the SALATI PRO secure server-side proxy.
 * - Never embeds provider API keys in the APK.
 * - Streams real tokens via Server-Sent Events (text/event-stream).
 * - Supports immediate cancellation via HttpURLConnection.disconnect().
 * - Retries once on transient 5xx/timeout errors.
 * - Never logs private user conversations.
 */
class CloudAiEngine(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val activeConnection = AtomicReference<HttpURLConnection?>(null)

    fun isOnline(): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }.getOrDefault(false)
    }

    fun isConfigured(proxyUrl: String): Boolean {
        val u = proxyUrl.trim()
        return u.startsWith("https://") && u.length > 12
    }

    fun cancelActiveRequest() {
        runCatching { activeConnection.getAndSet(null)?.disconnect() }
    }

    suspend fun streamCompletion(
        proxyUrl: String,
        appToken: String,
        modelId: String,
        systemPrompt: String,
        history: List<CloudChatTurn>,
        onPartialText: (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!isOnline()) {
            return@withContext Result.failure(IllegalStateException("لا يوجد اتصال بالإنترنت حالياً."))
        }
        if (!isConfigured(proxyUrl)) {
            return@withContext Result.failure(IllegalStateException("لم يتم ضبط رابط الخادم الوسيط (Backend Proxy HTTPS) في إعدادات المساعد."))
        }

        val endpoint = proxyUrl.trim().trimEnd('/') + "/v1/chat/stream"
        val payload = json.encodeToString(
            CloudAiRequest(
                model = modelId.ifBlank { "gemini-3.5-flash-lite" },
                systemPrompt = systemPrompt,
                messages = history.takeLast(12),
                stream = true
            )
        )

        var lastException: Exception? = null
        for (attempt in 1..2) {
            try {
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 45000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Accept", "text/event-stream")
                    setRequestProperty("X-Client-App", "salati-pro-android")
                    if (appToken.isNotBlank()) {
                        setRequestProperty("Authorization", "Bearer ${appToken.trim()}")
                    }
                }
                activeConnection.set(conn)

                conn.outputStream.use { os -> os.write(payload.toByteArray(Charsets.UTF_8)) }

                val code = conn.responseCode
                if (code in 500..599 && attempt == 1) {
                    conn.disconnect()
                    continue
                }
                if (code !in 200..299) {
                    val errBody = runCatching { conn.errorStream?.bufferedReader()?.readText() }.getOrNull().orEmpty()
                    conn.disconnect()
                    return@withContext Result.failure(
                        IllegalStateException("فشل الخادم السحابي (HTTP $code)${if (errBody.isNotBlank()) ": ${errBody.take(120)}" else ""}")
                    )
                }

                val accumulated = StringBuilder()
                BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        coroutineContext.ensureActive()
                        val raw = line?.trim().orEmpty()
                        if (!raw.startsWith("data:")) continue
                        val dataStr = raw.removePrefix("data:").trim()
                        if (dataStr == "[DONE]" || dataStr.isEmpty()) break
                        val chunk = runCatching { json.decodeFromString<CloudSseChunk>(dataStr) }.getOrNull() ?: continue
                        if (!chunk.error.isNullOrBlank()) {
                            return@withContext Result.failure(IllegalStateException(chunk.error))
                        }
                        if (chunk.delta.isNotEmpty()) {
                            accumulated.append(chunk.delta)
                            onPartialText(accumulated.toString())
                        }
                        if (chunk.done) break
                    }
                }
                activeConnection.compareAndSet(conn, null)
                conn.disconnect()

                val finalStr = accumulated.toString().trim()
                if (finalStr.isEmpty()) {
                    return@withContext Result.failure(IllegalStateException("عاد الخادم السحابي برد فارغ."))
                }
                return@withContext Result.success(finalStr)
            } catch (ce: CancellationException) {
                cancelActiveRequest()
                throw ce
            } catch (e: Exception) {
                activeConnection.getAndSet(null)?.disconnect()
                lastException = e
                if (attempt == 2) break
            }
        }
        Result.failure(lastException ?: IllegalStateException("تعذر الاتصال بالذكاء السحابي."))
    }
}
