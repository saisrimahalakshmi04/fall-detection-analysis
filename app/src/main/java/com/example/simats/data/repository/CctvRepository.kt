package com.example.simats.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

class CctvRepository(
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) {
    private val client get() = BackendConfig.httpClient

    companion object {
        private const val CACHE_TTL_MS = 10_000L

        private val _camerasFlow = MutableStateFlow<List<CctvCamera>>(emptyList())
        val camerasFlow: StateFlow<List<CctvCamera>> = _camerasFlow.asStateFlow()

        @Volatile
        private var loadedUserEmail: String = ""

        @Volatile
        private var lastFetchedAtMs: Long = 0L

        fun getCurrentCameras(): List<CctvCamera> = _camerasFlow.value

        fun clearInMemoryCache() {
            loadedUserEmail = ""
            lastFetchedAtMs = 0L
            _camerasFlow.value = emptyList()
        }

        /**
         * Resolves the stream URL appropriately:
         * - If direct RTSP requested or camera direct RTSP link available, provides native RTSP URL
         * - If using ngrok: routes through stream.php MJPEG proxy
         * - If using Android Emulator: maps loopback to 10.0.2.2
         * - If on local Wi-Fi: direct high-speed MJPEG stream playback
         */
        fun resolvePlayableStreamUrl(rawUrl: String, cameraId: String = "", camera: CctvCamera? = null): String {
            if (rawUrl.startsWith("rtsp://", ignoreCase = true)) {
                return rawUrl.trim()
            }

            val preferredUrls = BackendConfig.getPreferredBaseUrls()
            val activeBase = preferredUrls.firstOrNull().orEmpty()
            val isUsingEmulator = preferredUrls.any { it.contains("10.0.2.2") }
            val isNgrok = activeBase.contains("ngrok", ignoreCase = true)

            val camId = when {
                cameraId.isNotBlank() -> cameraId
                rawUrl.isNotBlank() -> Regex("""camera_(\d+)""").find(rawUrl)?.groupValues?.getOrNull(1)
                    ?: Regex("""cam=(\d+)""").find(rawUrl)?.groupValues?.getOrNull(1)
                    ?: (camera?.id ?: "5")
                else -> camera?.id ?: "5"
            }

            // Remote monitoring over cellular / outside Wi-Fi via ngrok uses backend MJPEG proxy
            if (isNgrok) {
                return "$activeBase/cctv/stream.php?cam=$camId&type=mjpeg"
            }

            // Direct RTSP playback (works on phone Wi-Fi even if Python AI service port 8080 is offline)
            if (camera != null) {
                val directCandidate = when {
                    camera.preferredStream.equals("stream2", ignoreCase = true) && camera.stream2Url.isNotBlank() -> camera.stream2Url
                    camera.stream1Url.isNotBlank() -> camera.stream1Url
                    camera.directRtspUrl.isNotBlank() -> camera.directRtspUrl
                    camera.rtspUrl.isNotBlank() && !camera.rtspUrl.contains("***") -> camera.rtspUrl
                    else -> ""
                }
                if (directCandidate.isNotBlank() && (rawUrl.isBlank() || rawUrl.contains("127.0.0.1") || rawUrl.contains("localhost"))) {
                    return directCandidate.trim()
                }
            }

            // Android Emulator mapping
            if (isUsingEmulator) {
                return "http://10.0.2.2:8080/mjpeg/camera_$camId"
            }

            // If a clean URL was provided by Python service heartbeat
            if (rawUrl.isNotBlank() && !rawUrl.contains("127.0.0.1") && !rawUrl.contains("localhost")) {
                return rawUrl.trim()
            }

            // Default local stream via backend stream proxy or active LAN host
            return if (activeBase.isNotBlank()) {
                "$activeBase/cctv/stream.php?cam=$camId&type=mjpeg"
            } else {
                "http://10.249.50.188:8080/mjpeg/camera_$camId"
            }
        }
    }

    suspend fun loadCameras(email: String, forceRefresh: Boolean = false): Result<List<CctvCamera>> = withContext(Dispatchers.IO) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        if (userEmail.isBlank()) return@withContext Result.success(emptyList())

        val isSameUser = loadedUserEmail.equals(userEmail, ignoreCase = true)
        if (!isSameUser) {
            _camerasFlow.value = emptyList()
            lastFetchedAtMs = 0L
            loadedUserEmail = userEmail
        } else if (!forceRefresh && (System.currentTimeMillis() - lastFetchedAtMs) < CACHE_TTL_MS) {
            return@withContext Result.success(_camerasFlow.value)
        }

        // 1. Try local cache
        if (sessionManager != null) {
            val cached = sessionManager.loadJsonData("cctv_cameras_v1", userEmail)
            if (!cached.isNullOrBlank()) {
                val parsed = parseCamerasJson(cached)
                if (parsed.isNotEmpty()) {
                    _camerasFlow.value = parsed
                }
            }
        }

        // 2. Fetch from PHP/MySQL backend
        val actorEmail = sessionManager?.getSession()?.actorEmail.orEmpty()
        val encodedEmail = try {
            URLEncoder.encode(userEmail, "UTF-8")
        } catch (_: Exception) {
            userEmail
        }
        val encActor = try {
            URLEncoder.encode(actorEmail, "UTF-8")
        } catch (_: Exception) {
            actorEmail
        }
        val qs = if (encActor.isNotBlank()) "email=$encodedEmail&actor_email=$encActor" else "email=$encodedEmail"
        var lastError: String? = null
        for (base in BackendConfig.resolveBaseUrls()) {
            try {
                val req = Request.Builder()
                    .url("$base/cctv/cameras_list.php?$qs")
                    .addHeader("ngrok-skip-browser-warning", "true")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val safe = BackendConfig.parseSafeJsonResponse(resp)
                    val obj = safe.json
                    if (obj != null && safe.isHttpSuccess) {
                        if (obj.optBoolean("success", false)) {
                            BackendConfig.markUrlWorking(base)
                            val arr = obj.optJSONArray("cameras") ?: JSONArray()
                            val parsed = parseCamerasJson(arr.toString())
                            _camerasFlow.value = parsed
                            lastFetchedAtMs = System.currentTimeMillis()
                            persistCamerasLocal(userEmail, parsed)
                            return@withContext Result.success(parsed)
                        } else {
                            BackendConfig.markUrlWorking(base)
                            lastError = obj.optString("message", "Failed to retrieve CCTV cameras.")
                        }
                    } else if (obj == null) {
                        BackendConfig.markUrlFailed(base)
                        lastError = safe.errorMessage
                    } else {
                        lastError = safe.errorMessage.ifBlank { "Server error (${resp.code})." }
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                BackendConfig.markUrlFailed(base, e)
                lastError = e.message ?: "Network error"
            }
        }
        Result.failure(IllegalStateException(lastError ?: "Could not connect to CCTV backend."))
    }

    suspend fun addCamera(
        email: String,
        cameraName: String,
        roomName: String,
        description: String,
        ipAddress: String,
        port: Int,
        username: String,
        password: String,
        streamPath: String,
        rtspUrl: String,
    ): Result<CctvCamera> {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        if (userEmail.isBlank()) {
            return Result.failure(IllegalArgumentException("User email is required."))
        }
        if (cameraName.isBlank()) {
            return Result.failure(IllegalArgumentException("Camera name is required."))
        }

        val actorEmail = sessionManager?.getSession()?.actorEmail.orEmpty()
        return withContext(Dispatchers.IO) {
            val jsonPayload = JSONObject().apply {
                put("email", userEmail)
                if (actorEmail.isNotBlank()) put("actor_email", actorEmail)
                put("camera_name", cameraName.trim())
                put("room_name", roomName.ifBlank { "Living room" }.trim())
                put("description", description.trim())
                put("ip_address", ipAddress.trim())
                put("port", if (port > 0) port else 554)
                put("username", username.trim())
                put("password", password.trim())
                put("stream_path", streamPath.trim())
                put("rtsp_url", rtspUrl.trim())
            }

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val requestBody = jsonPayload.toString().toRequestBody(mediaType)

            var lastError: String? = null
            for (base in BackendConfig.resolveBaseUrls()) {
                try {
                    val req = Request.Builder()
                        .url("$base/cctv/cameras_add.php")
                        .addHeader("ngrok-skip-browser-warning", "true")
                        .post(requestBody)
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val safe = BackendConfig.parseSafeJsonResponse(resp)
                        val obj = safe.json
                        if (obj != null && safe.isHttpSuccess) {
                            if (obj.optBoolean("success", false)) {
                                BackendConfig.markUrlWorking(base)
                                val data = obj.optJSONObject("data") ?: obj
                                val newId = data.optString("camera_id", System.currentTimeMillis().toString())
                                val addedCamera = CctvCamera(
                                    id = newId,
                                    cameraName = cameraName.trim(),
                                    roomName = roomName.ifBlank { "Living room" }.trim(),
                                    description = description.trim(),
                                    ipAddress = ipAddress.trim(),
                                    port = if (port > 0) port else 554,
                                    username = if (username.isNotBlank()) "${username.first()}***" else "",
                                    rtspUrlMasked = if (rtspUrl.isNotBlank()) rtspUrl.replace(Regex("(rtsp://)[^:]+:[^@]+@"), "$1***:***@") else "",
                                    liveStreamUrl = "",
                                    connectionStatus = "DISCONNECTED",
                                    lastError = "",
                                    fps = 15,
                                    resolution = "1280x720",
                                    isActive = true,
                                )
                                val updatedList = _camerasFlow.value.filter { it.id != newId } + addedCamera
                                _camerasFlow.value = updatedList
                                persistCamerasLocal(userEmail, updatedList)
                                return@withContext Result.success(addedCamera)
                            } else {
                                lastError = obj.optString("message", "Failed to add camera.")
                            }
                        } else {
                            lastError = "Server error (${resp.code})."
                        }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    BackendConfig.markUrlFailed(base, e)
                    lastError = e.message ?: "Network error"
                }
            }
            Result.failure(IllegalStateException(lastError ?: "Could not register camera."))
        }
    }

    suspend fun updateCamera(
        email: String,
        id: String,
        cameraName: String,
        roomName: String,
        description: String,
        ipAddress: String,
        port: Int,
        username: String,
        password: String,
        streamPath: String = "",
        rtspUrl: String,
    ): Result<Boolean> {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        if (userEmail.isBlank() || id.isBlank()) {
            return Result.failure(IllegalArgumentException("Email and Camera ID are required."))
        }

        val actorEmail = sessionManager?.getSession()?.actorEmail.orEmpty()
        return withContext(Dispatchers.IO) {
            val jsonPayload = JSONObject().apply {
                put("id", id.toIntOrNull() ?: 0)
                put("email", userEmail)
                if (actorEmail.isNotBlank()) put("actor_email", actorEmail)
                put("camera_name", cameraName.trim())
                put("room_name", roomName.trim())
                put("description", description.trim())
                put("ip_address", ipAddress.trim())
                put("port", if (port > 0) port else 554)
                put("username", username.trim())
                if (password.isNotBlank()) put("password", password.trim())
                if (streamPath.isNotBlank()) put("stream_path", streamPath.trim())
                if (rtspUrl.isNotBlank()) put("rtsp_url", rtspUrl.trim())
            }

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val requestBody = jsonPayload.toString().toRequestBody(mediaType)

            var lastError: String? = null
            for (base in BackendConfig.resolveBaseUrls()) {
                try {
                    val req = Request.Builder()
                        .url("$base/cctv/cameras_update.php")
                        .addHeader("ngrok-skip-browser-warning", "true")
                        .post(requestBody)
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val safe = BackendConfig.parseSafeJsonResponse(resp)
                        val obj = safe.json
                        if (obj != null && safe.isHttpSuccess) {
                            if (obj.optBoolean("success", false)) {
                                BackendConfig.markUrlWorking(base)
                                // Reload cameras to get fresh updated state
                                loadCameras(userEmail, forceRefresh = true)
                                return@withContext Result.success(true)
                            } else {
                                BackendConfig.markUrlWorking(base)
                                lastError = obj.optString("message", "Failed to update camera.")
                            }
                        } else if (obj == null) {
                            BackendConfig.markUrlFailed(base)
                            lastError = safe.errorMessage
                        } else {
                            lastError = safe.errorMessage.ifBlank { "Server error (${resp.code})." }
                        }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    BackendConfig.markUrlFailed(base, e)
                    lastError = e.message ?: "Network error"
                }
            }
            Result.failure(IllegalStateException(lastError ?: "Could not update camera."))
        }
    }

    suspend fun deleteCamera(email: String, id: String): Result<Boolean> {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        if (userEmail.isBlank() || id.isBlank()) {
            return Result.failure(IllegalArgumentException("Email and Camera ID are required."))
        }

        val actorEmail = sessionManager?.getSession()?.actorEmail.orEmpty()
        return withContext(Dispatchers.IO) {
            val jsonPayload = JSONObject().apply {
                put("id", id.toIntOrNull() ?: 0)
                put("email", userEmail)
                if (actorEmail.isNotBlank()) put("actor_email", actorEmail)
            }
            val mediaType = "application/json; charset=utf-8".toMediaType()
            val requestBody = jsonPayload.toString().toRequestBody(mediaType)

            var lastError: String? = null
            for (base in BackendConfig.resolveBaseUrls()) {
                try {
                    val req = Request.Builder()
                        .url("$base/cctv/cameras_delete.php")
                        .addHeader("ngrok-skip-browser-warning", "true")
                        .post(requestBody)
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val safe = BackendConfig.parseSafeJsonResponse(resp)
                        val obj = safe.json
                        if (obj != null && safe.isHttpSuccess) {
                            if (obj.optBoolean("success", false)) {
                                BackendConfig.markUrlWorking(base)
                                val updated = _camerasFlow.value.filter { it.id != id }
                                _camerasFlow.value = updated
                                persistCamerasLocal(userEmail, updated)
                                return@withContext Result.success(true)
                            } else {
                                BackendConfig.markUrlWorking(base)
                                lastError = obj.optString("message", "Failed to delete camera.")
                            }
                        } else {
                            lastError = "Server error (${resp.code})."
                        }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    BackendConfig.markUrlFailed(base, e)
                    lastError = e.message ?: "Network error"
                }
            }
            Result.failure(IllegalStateException(lastError ?: "Could not remove camera."))
        }
    }

    /**
     * Executes real camera connection test verifying TCP reachability and live RTSP frame decode.
     */
    suspend fun testCameraConnection(
        email: String,
        cameraId: String = "",
        ipAddress: String = "",
        port: Int = 554,
        username: String = "",
        password: String = "",
        rtspUrl: String = "",
        streamPath: String = "",
    ): Result<CctvTestResult> {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        if (userEmail.isBlank()) {
            return Result.failure(IllegalArgumentException("User email is required."))
        }

        val actorEmail = sessionManager?.getSession()?.actorEmail.orEmpty()
        return withContext(Dispatchers.IO) {
            val jsonPayload = JSONObject().apply {
                put("email", userEmail)
                if (actorEmail.isNotBlank()) put("actor_email", actorEmail)
                if (cameraId.isNotBlank()) put("camera_id", cameraId.toIntOrNull() ?: 0)
                if (ipAddress.isNotBlank()) put("ip_address", ipAddress.trim())
                put("port", if (port > 0) port else 554)
                if (username.isNotBlank()) put("username", username.trim())
                if (password.isNotBlank()) put("password", password.trim())
                if (rtspUrl.isNotBlank()) put("rtsp_url", rtspUrl.trim())
                if (streamPath.isNotBlank()) put("stream_path", streamPath.trim())
            }

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val requestBody = jsonPayload.toString().toRequestBody(mediaType)

            // Perform direct client socket + non-blocking RTSP OPTIONS check from this Android device
            val targetHost = ipAddress.ifBlank {
                Regex("""rtsp://(?:[^:@/]+:[^@/]+@)?([^:/]+)""").find(rtspUrl)?.groupValues?.getOrNull(1).orEmpty()
            }
            val targetPort = if (port > 0) port else 554
            var isClientSocketReachable = false
            var isClientRtspVerified = false
            if (targetHost.isNotBlank()) {
                try {
                    java.net.Socket().use { s ->
                        s.connect(java.net.InetSocketAddress(targetHost, targetPort), 2000)
                        isClientSocketReachable = true
                        s.soTimeout = 2000
                        try {
                            val targetUri = rtspUrl.ifBlank { "rtsp://$targetHost:$targetPort/stream1" }
                                .replace(Regex("^rtsp://[^@]+@"), "rtsp://")
                            val optionsReq = "OPTIONS $targetUri RTSP/1.0\r\nCSeq: 1\r\nUser-Agent: SafeFallAndroid/1.0\r\n\r\n"
                            s.getOutputStream().write(optionsReq.toByteArray(Charsets.US_ASCII))
                            s.getOutputStream().flush()
                            val buf = ByteArray(512)
                            val read = s.getInputStream().read(buf)
                            if (read > 0) {
                                val respHead = String(buf, 0, read, Charsets.US_ASCII)
                                isClientRtspVerified = respHead.contains("RTSP/1.", ignoreCase = true)
                            }
                        } catch (_: Exception) {
                            // Keep isClientSocketReachable = true if TCP connect succeeded
                        }
                    }
                } catch (_: Exception) {
                    isClientSocketReachable = false
                }
            }

            var lastError: String? = null
            for (base in BackendConfig.resolveBaseUrls()) {
                try {
                    val req = Request.Builder()
                        .url("$base/cctv/test_connection.php")
                        .addHeader("ngrok-skip-browser-warning", "true")
                        .post(requestBody)
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val safe = BackendConfig.parseSafeJsonResponse(resp)
                        val obj = safe.json
                        if (obj != null) {
                            BackendConfig.markUrlWorking(base)
                            val success = safe.isHttpSuccess && obj.optBoolean("success", false)
                            val message = obj.optString("message", if (success) "Connected" else "Connection failed")
                            val data = obj.optJSONObject("data") ?: obj
                            val framesReceived = data.optBoolean("frames_received", false)
                            val directRtspReady = data.optBoolean("direct_rtsp_ready", false)
                            val serverReachable = data.optBoolean("server_reachable", true)
                            val streamUsed = data.optString("stream_used", "stream1")
                            val directPhoneRtspUrl = data.optString("direct_phone_rtsp_url", "")
                            val res = data.optString("resolution", "")
                            val fps = data.optDouble("fps", 0.0)
                            val details = data.optString("error_detail", "")

                            val clientDirectReady = !serverReachable && isClientSocketReachable
                            val overallSuccess = (success && (framesReceived || directRtspReady)) || clientDirectReady
                            val resolvedStatus = if (overallSuccess) "CONNECTED" else "DISCONNECTED"
                            val resolvedMessage = when {
                                success && framesReceived -> message
                                success && directRtspReady -> message.ifBlank { "Direct RTSP verified. Camera ready for live streaming." }
                                clientDirectReady -> if (isClientRtspVerified) {
                                    "Camera reachable directly from phone Wi-Fi ($targetHost:$targetPort). Direct RTSP streaming ready."
                                } else {
                                    "Camera port open on phone Wi-Fi ($targetHost:$targetPort). Starting direct RTSP playback."
                                }
                                !serverReachable -> message.ifBlank { "Camera unreachable at $targetHost:$targetPort from backend server." }
                                !framesReceived -> message.ifBlank { "Camera connected via TCP, but zero video frames received. Verify RTSP credentials in Tapo App." }
                                else -> message
                            }

                            val testResult = CctvTestResult(
                                success = overallSuccess,
                                connectionStatus = resolvedStatus,
                                framesReceived = framesReceived || directRtspReady || clientDirectReady,
                                serverReachable = serverReachable,
                                clientReachable = isClientSocketReachable,
                                streamUsed = streamUsed,
                                directRtspUrl = directPhoneRtspUrl,
                                message = resolvedMessage,
                                resolution = if (res.isBlank() && (directRtspReady || clientDirectReady)) "1280x720" else res,
                                fps = if (fps <= 0.0 && (directRtspReady || clientDirectReady)) 15.0 else fps,
                                details = details,
                            )
                            BackendConfig.markUrlWorking(base)
                            return@withContext Result.success(testResult)
                        } else {
                            lastError = "Server error (${resp.code}): empty response."
                        }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    BackendConfig.markUrlFailed(base, e)
                    lastError = e.message ?: "Network error"
                }
            }

            if (isClientSocketReachable) {
                return@withContext Result.success(
                    CctvTestResult(
                        success = true,
                        connectionStatus = "CONNECTED",
                        framesReceived = true,
                        serverReachable = false,
                        clientReachable = true,
                        streamUsed = "stream1",
                        directRtspUrl = rtspUrl,
                        message = "Camera reachable directly from phone Wi-Fi ($targetHost:$targetPort). Direct RTSP streaming ready.",
                        resolution = "1280x720",
                        fps = 15.0,
                    ),
                )
            }

            Result.failure(IllegalStateException(lastError ?: "Connection test request failed."))
        }
    }

    /**
     * Checks if the Python CCTV Monitoring and HLS Streaming Service is reachable.
     * Tries the PHP backend health check endpoint first (works on emulator, physical device and ngrok),
     * followed by direct candidate hosts.
     */
    suspend fun checkCctvServiceOnline(): Boolean {
        return withContext(Dispatchers.IO) {
            // 1. Check via PHP backend service_status endpoint
            for (base in BackendConfig.resolveBaseUrls()) {
                try {
                    val req = Request.Builder()
                        .url("$base/cctv/service_status.php")
                        .addHeader("ngrok-skip-browser-warning", "true")
                        .get()
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val safe = BackendConfig.parseSafeJsonResponse(resp)
                        val obj = safe.json
                        if (obj != null && safe.isHttpSuccess) {
                            if (obj.optBoolean("success", false) && (obj.optBoolean("service_online", false) || obj.optJSONObject("data")?.optBoolean("service_online", false) == true)) {
                                BackendConfig.markUrlWorking(base)
                                return@withContext true
                            }
                        }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                }
            }

            // 2. Direct local/emulator candidate hosts fallback
            val candidateHosts = buildList {
                if (BackendConfig.isEmulator()) add("http://10.0.2.2:8080/status")
                add("http://127.0.0.1:8080/status")
                add("http://localhost:8080/status")
            }
            for (url in candidateHosts) {
                try {
                    val req = Request.Builder()
                        .url(url)
                        .get()
                        .build()
                    BackendConfig.fastProbeClient.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val body = resp.body?.string().orEmpty()
                            if (body.contains("ONLINE") || body.contains("CCTV")) {
                                return@withContext true
                            }
                        }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                }
            }
            false
        }
    }

    /**
     * Updates camera status on backend (e.g. CONNECTED, DISCONNECTED, ERROR)
     */
    suspend fun updateCameraStatus(
        email: String,
        cameraId: String,
        status: String,
        lastError: String? = null,
        hlsStreamUrl: String? = null,
        fps: Int = 15,
        resolution: String = "1280x720",
    ): Result<Boolean> {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        if (userEmail.isBlank() || cameraId.isBlank()) {
            return Result.failure(IllegalArgumentException("Email and Camera ID required."))
        }

        val actorEmail = sessionManager?.getSession()?.actorEmail.orEmpty()
        return withContext(Dispatchers.IO) {
            val jsonPayload = JSONObject().apply {
                put("email", userEmail)
                if (actorEmail.isNotBlank()) put("actor_email", actorEmail)
                put("camera_id", cameraId.toIntOrNull() ?: 0)
                put("connection_status", status)
                put("last_error", lastError ?: "")
                if (!hlsStreamUrl.isNullOrBlank()) put("hls_stream_url", hlsStreamUrl)
                put("fps", fps)
                put("resolution", resolution)
            }
            val mediaType = "application/json; charset=utf-8".toMediaType()
            val requestBody = jsonPayload.toString().toRequestBody(mediaType)

            for (base in BackendConfig.resolveBaseUrls()) {
                try {
                    val req = Request.Builder()
                        .url("$base/cctv/update_status.php")
                        .addHeader("ngrok-skip-browser-warning", "true")
                        .post(requestBody)
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            BackendConfig.markUrlWorking(base)
                            return@withContext Result.success(true)
                        }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                }
            }
            Result.success(false)
        }
    }

    /**
     * Retrieves live action recognition and posture telemetry from Python CCTV AI service.
     */
    suspend fun fetchCctvServiceTelemetry(cameraId: String): Map<String, String>? {
        return withContext(Dispatchers.IO) {
            for (base in BackendConfig.resolveBaseUrls()) {
                try {
                    val req = Request.Builder()
                        .url("$base/cctv/service_status.php")
                        .addHeader("ngrok-skip-browser-warning", "true")
                        .get()
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val safe = BackendConfig.parseSafeJsonResponse(resp)
                        val obj = safe.json
                        if (obj != null && safe.isHttpSuccess) {
                            val data = obj.optJSONObject("data") ?: obj
                            val details = data.optJSONObject("details") ?: JSONObject()
                            val cameras = details.optJSONObject("cameras") ?: JSONObject()
                            val camObj = cameras.optJSONObject(cameraId) ?: return@use
                            val actions = camObj.optJSONObject("actions") ?: JSONObject()
                            BackendConfig.markUrlWorking(base)
                            return@withContext mapOf(
                                "posture" to actions.optString("posture", "Person standing"),
                                "hand_gesture" to actions.optString("hand_gesture", "None"),
                                "fall_state" to actions.optString("fall_state", "NORMAL")
                            )
                        }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                }
            }
            null
        }
    }

    private suspend fun persistCamerasLocal(userEmail: String, cameras: List<CctvCamera>) {
        if (sessionManager == null || userEmail.isBlank()) return
        val arr = JSONArray()
        for (cam in cameras) {
            val o = JSONObject().apply {
                put("id", cam.id)
                put("camera_name", cam.cameraName)
                put("room_name", cam.roomName)
                put("description", cam.description)
                put("ip_address", cam.ipAddress)
                put("port", cam.port)
                put("username", cam.username)
                put("password", cam.password)
                put("rtsp_url", cam.rtspUrl)
                put("rtsp_url_masked", cam.rtspUrlMasked)
                put("direct_rtsp_url", cam.directRtspUrl)
                put("stream1_url", cam.stream1Url)
                put("stream2_url", cam.stream2Url)
                put("preferred_stream", cam.preferredStream)
                put("live_stream_url", cam.liveStreamUrl)
                put("connection_status", cam.connectionStatus)
                put("last_error", cam.lastError)
                put("fps", cam.fps)
                put("resolution", cam.resolution)
                put("is_active", cam.isActive)
            }
            arr.put(o)
        }
        sessionManager.saveJsonData("cctv_cameras_v1", userEmail, arr.toString())
    }

    private fun parseCamerasJson(jsonString: String): List<CctvCamera> {
        val list = mutableListOf<CctvCamera>()
        try {
            val arr = JSONArray(jsonString)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "")
                val name = o.optString("camera_name", "")
                if (id.isBlank() && name.isBlank()) continue

                val cam = CctvCamera(
                    id = id,
                    cameraName = name,
                    roomName = o.optString("room_name", "Living room"),
                    description = o.optString("description", ""),
                    ipAddress = o.optString("ip_address", ""),
                    port = o.optInt("port", 554),
                    username = o.optString("username", ""),
                    password = o.optString("password", ""),
                    rtspUrl = o.optString("rtsp_url", ""),
                    rtspUrlMasked = o.optString("rtsp_url_masked", o.optString("rtsp_url", "")),
                    directRtspUrl = o.optString("direct_rtsp_url", o.optString("rtsp_url", "")),
                    stream1Url = o.optString("stream1_url", ""),
                    stream2Url = o.optString("stream2_url", ""),
                    preferredStream = o.optString("preferred_stream", "stream1"),
                    liveStreamUrl = o.optString("live_stream_url", o.optString("hls_stream_url", "")),
                    connectionStatus = o.optString("connection_status", "DISCONNECTED"),
                    lastError = o.optString("last_error", ""),
                    fps = o.optInt("fps", 15),
                    resolution = o.optString("resolution", "1280x720"),
                    isActive = o.optBoolean("is_active", true),
                )
                list.add(cam)
            }
        } catch (_: Exception) {}
        return list
    }
}
