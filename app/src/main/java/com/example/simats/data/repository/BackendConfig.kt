package com.example.simats.data.repository

import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object BackendConfig {
    /**
     * Optional custom/overridden base URL (e.g. physical device connected to Wi-Fi IP).
     */
    @Volatile
    var customBaseUrl: String? = null

    const val NGROK_URL = "https://purchase-blurt-circling.ngrok-free.dev/fall_backend"
    const val LAN_HOST_URL = "http://10.249.50.188/fall_backend"
    const val LEGACY_LAN_HOST_URL = "http://172.23.176.86/fall_backend"
    const val EMULATOR_URL = "http://10.0.2.2/fall_backend"
    const val LOCALHOST_URL = "http://localhost/fall_backend"
    const val LOOPBACK_IP_URL = "http://127.0.0.1/fall_backend"

    private const val FAILED_URL_COOLDOWN_MS = 30_000L

    private val connectionPool = ConnectionPool(8, 2, TimeUnit.MINUTES)

    /**
     * Shared OkHttpClient with fast connect timeout (2.5s) and pooled connections
     * so unreachable local/LAN IPs fail quickly instead of stalling navigation for 10-15s.
     */
    val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(connectionPool)
            .connectTimeout(2_500, TimeUnit.MILLISECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    /**
     * Dedicated ultra-fast client for base-URL reachability probes and small image fetches.
     */
    val fastProbeClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(connectionPool)
            .connectTimeout(1_500, TimeUnit.MILLISECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .writeTimeout(3, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    /**
     * Separate uncached client sharing the same connection pool and fast timeouts for history/sync.
     */
    val uncachedHttpClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .cache(null)
            .build()
    }

    /**
     * Separate client with longer read/write timeouts for media downloads/uploads.
     */
    val mediaHttpClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    fun isEmulator(): Boolean {
        val fingerprint = Build.FINGERPRINT
        val model = Build.MODEL
        val hardware = Build.HARDWARE
        val product = Build.PRODUCT
        return fingerprint.startsWith("generic") ||
            fingerprint.startsWith("unknown") ||
            model.contains("google_sdk") ||
            model.contains("Emulator") ||
            model.contains("Android SDK built for x86") ||
            Build.MANUFACTURER.contains("Genymotion") ||
            hardware.contains("goldfish") ||
            hardware.contains("ranchu") ||
            product.contains("sdk") ||
            product.contains("emulator") ||
            (Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic"))
    }

    /**
     * Candidate base URLs tried in order of priority:
     * 1. Custom URL (if configured)
     * 2. Android emulator host alias (10.0.2.2, skipped on physical devices)
     * 3. Localhost / adb reverse loopback (127.0.0.1 / localhost)
     * 4. Public ngrok tunnel (for remote physical device testing)
     * 5. Host PC LAN IP (172.23.176.86)
     */
    val BASE_URLS: List<String>
        get() = buildList {
            customBaseUrl?.takeIf { it.isNotBlank() }?.let { add(it.trim().trimEnd('/')) }
            if (isEmulator()) {
                add(EMULATOR_URL)
            }
            add(LOCALHOST_URL)
            add(LOOPBACK_IP_URL)
            add(NGROK_URL)
            add(LAN_HOST_URL)
            add(LEGACY_LAN_HOST_URL)
        }.distinct()

    @Volatile
    private var lastKnownWorkingBaseUrl: String? = null

    @Volatile
    private var lastDiscoveryAtMs: Long = 0L

    private val discoveryMutex = Mutex()
    private val failedUrlTimestamps = ConcurrentHashMap<String, Long>()

    fun getPreferredBaseUrls(): List<String> {
        val now = System.currentTimeMillis()
        val working = lastKnownWorkingBaseUrl
        val candidates = BASE_URLS
        val healthy = candidates.filter { url ->
            url == working || (now - (failedUrlTimestamps[url] ?: 0L)) > FAILED_URL_COOLDOWN_MS
        }
        val ordered = if (healthy.isNotEmpty()) healthy else candidates
        return if (working != null && working in ordered) {
            listOf(working) + (ordered - working)
        } else {
            ordered
        }
    }

    /**
     * Returns preferred base URLs, running a one-time parallel fast probe (<=1.5s) if no
     * working URL is known yet so sequential loops never stall on dead IPs.
     */
    suspend fun resolveBaseUrls(): List<String> {
        if (lastKnownWorkingBaseUrl != null) {
            return getPreferredBaseUrls()
        }
        discoverWorkingBaseUrl()
        return getPreferredBaseUrls()
    }

    suspend fun discoverWorkingBaseUrl(force: Boolean = false): String? {
        val currentWorking = lastKnownWorkingBaseUrl
        if (!force && currentWorking != null) return currentWorking

        return discoveryMutex.withLock {
            val rechecked = lastKnownWorkingBaseUrl
            if (!force && rechecked != null) return@withLock rechecked

            val now = System.currentTimeMillis()
            if (!force && (now - lastDiscoveryAtMs) < 5_000L) {
                return@withLock lastKnownWorkingBaseUrl
            }
            lastDiscoveryAtMs = now

            withContext(Dispatchers.IO) {
                val urls = BASE_URLS
                var winner: String? = null
                try {
                    coroutineScope {
                        val deferreds = urls.map { base ->
                            async {
                                if (probeBaseUrl(base)) base else null
                            }
                        }
                        val remaining = deferreds.toMutableList()
                        while (remaining.isNotEmpty() && winner == null) {
                            val result = select<Pair<kotlinx.coroutines.Deferred<String?>, String?>> {
                                remaining.forEach { d ->
                                    d.onAwait { value -> d to value }
                                }
                            }
                            remaining.remove(result.first)
                            if (result.second != null) {
                                winner = result.second
                            }
                        }
                        remaining.forEach { it.cancel() }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }

                if (winner != null) {
                    markUrlWorking(winner!!)
                }
                winner
            }
        }
    }

    data class SafeJsonResponse(
        val json: JSONObject?,
        val isHttpSuccess: Boolean,
        val httpCode: Int,
        val errorMessage: String,
        val isValidJsonEndpoint: Boolean,
    )

    fun parseSafeJsonResponse(response: Response): SafeJsonResponse {
        val rawBody = try {
            response.body?.string().orEmpty()
        } catch (_: Exception) {
            ""
        }
        return parseSafeJsonObject(
            httpCode = response.code,
            contentType = response.header("Content-Type"),
            rawBody = rawBody,
        )
    }

    fun parseSafeJsonObject(
        httpCode: Int,
        contentType: String?,
        rawBody: String,
    ): SafeJsonResponse {
        val isHttpSuccess = httpCode in 200..299
        val trimmed = rawBody.trim()
        if (trimmed.isEmpty()) {
            return SafeJsonResponse(
                json = null,
                isHttpSuccess = isHttpSuccess,
                httpCode = httpCode,
                errorMessage = "Server returned an empty response (HTTP $httpCode).",
                isValidJsonEndpoint = false,
            )
        }

        val lowerTrimmed = trimmed.lowercase()
        val lowerCt = (contentType ?: "").lowercase()
        val looksLikeHtml = lowerTrimmed.startsWith("<br") ||
            lowerTrimmed.startsWith("<!doctype") ||
            lowerTrimmed.startsWith("<html") ||
            lowerTrimmed.startsWith("<head") ||
            lowerTrimmed.startsWith("<body") ||
            lowerTrimmed.startsWith("<") ||
            lowerCt.contains("text/html")

        if (looksLikeHtml) {
            val message = when {
                httpCode == 404 || lowerTrimmed.contains("ngrok") || lowerTrimmed.contains("not found") ->
                    "Backend service endpoint unreachable (HTTP $httpCode). Check XAMPP Apache or server URL."
                else ->
                    "Server returned an unexpected HTML response (HTTP $httpCode). Check XAMPP PHP logs."
            }
            return SafeJsonResponse(
                json = null,
                isHttpSuccess = isHttpSuccess,
                httpCode = httpCode,
                errorMessage = message,
                isValidJsonEndpoint = false,
            )
        }

        return try {
            val json = JSONObject(trimmed)
            val serverMessage = json.optString("message").ifBlank { json.optString("error") }
            val fallbackMessage = when {
                httpCode == 503 -> "Database service unavailable. Please ensure MySQL is running in XAMPP."
                !isHttpSuccess -> "Server returned HTTP $httpCode."
                else -> ""
            }
            SafeJsonResponse(
                json = json,
                isHttpSuccess = isHttpSuccess,
                httpCode = httpCode,
                errorMessage = serverMessage.ifBlank { fallbackMessage },
                isValidJsonEndpoint = true,
            )
        } catch (_: Exception) {
            SafeJsonResponse(
                json = null,
                isHttpSuccess = isHttpSuccess,
                httpCode = httpCode,
                errorMessage = "Invalid JSON response from server (HTTP $httpCode).",
                isValidJsonEndpoint = false,
            )
        }
    }

    private fun probeBaseUrl(base: String): Boolean {
        return try {
            val req = Request.Builder()
                .url("$base/index.php")
                .addHeader("ngrok-skip-browser-warning", "true")
                .get()
                .build()
            fastProbeClient.newCall(req).execute().use { resp ->
                if (resp.code !in 200..299 && resp.code != 503) return false
                val safe = parseSafeJsonResponse(resp)
                val obj = safe.json ?: return false
                safe.isValidJsonEndpoint && obj.optString("service") == "fall_backend"
            }
        } catch (_: Exception) {
            false
        }
    }

    fun isCancellationError(error: Throwable?): Boolean {
        if (error == null) return false
        if (error is CancellationException) return true
        val msg = error.message ?: ""
        return (error is IOException && msg.contains("Canceled", ignoreCase = true)) ||
            isCancellationError(error.cause)
    }

    fun markUrlWorking(url: String) {
        val clean = url.trim().trimEnd('/')
        failedUrlTimestamps.remove(clean)
        lastKnownWorkingBaseUrl = clean
    }

    fun markUrlFailed(url: String, error: Throwable? = null) {
        if (isCancellationError(error)) return
        val clean = url.trim().trimEnd('/')
        failedUrlTimestamps[clean] = System.currentTimeMillis()
        if (lastKnownWorkingBaseUrl == clean) {
            lastKnownWorkingBaseUrl = null
        }
    }
}
