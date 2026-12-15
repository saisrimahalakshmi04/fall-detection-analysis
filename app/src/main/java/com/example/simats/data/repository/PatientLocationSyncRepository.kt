package com.example.simats.data.repository

import android.content.Context
import com.example.simats.data.safezone.SafeZoneConfig
import com.example.simats.data.safezone.SafeZoneEvent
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RemotePatientLocation(
    val id: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Float = 0f,
    val addressText: String = "",
    val streetAddress: String = "",
    val area: String = "",
    val city: String = "",
    val district: String = "",
    val state: String = "",
    val pinCode: String = "",
    val country: String = "",
    val recordedEpochMs: Long = 0L,
    val isEmergency: Boolean = false,
    val isSharingEnabled: Boolean = true,
    val recordedAt: String = "",
    val isPendingSync: Boolean = false,
)

data class RemoteLocationStateResult(
    val latest: RemotePatientLocation? = null,
    val history: List<RemotePatientLocation> = emptyList(),
    val isOnline: Boolean = false,
    val isSharingEnabled: Boolean = true,
    val lastAgeSeconds: Int? = null,
)

class PatientLocationSyncRepository(
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) {
    private val client get() = BackendConfig.uncachedHttpClient

    companion object {
        private const val CACHE_KEY_LATEST = "cached_patient_location"
        private const val CACHE_KEY_PENDING = "pending_patient_locations"
        private const val PREF_KEY_SHARING = "location_sharing_enabled"

        private val _latestRemoteLocationFlow = MutableStateFlow<RemotePatientLocation?>(null)
        val latestRemoteLocationFlow: StateFlow<RemotePatientLocation?> = _latestRemoteLocationFlow.asStateFlow()

        private val _remoteLocationHistoryFlow = MutableStateFlow<List<RemotePatientLocation>>(emptyList())
        val remoteLocationHistoryFlow: StateFlow<List<RemotePatientLocation>> = _remoteLocationHistoryFlow.asStateFlow()

        private val _remoteIsOnlineFlow = MutableStateFlow(false)
        val remoteIsOnlineFlow: StateFlow<Boolean> = _remoteIsOnlineFlow.asStateFlow()

        private val _remoteIsSharingFlow = MutableStateFlow(true)
        val remoteIsSharingFlow: StateFlow<Boolean> = _remoteIsSharingFlow.asStateFlow()

        private val _remoteLastAgeSecFlow = MutableStateFlow<Int?>(null)
        val remoteLastAgeSecFlow: StateFlow<Int?> = _remoteLastAgeSecFlow.asStateFlow()

        @Volatile
        private var activePatientEmailKey: String = ""

        fun clearInMemoryCache() {
            activePatientEmailKey = ""
            _latestRemoteLocationFlow.value = null
            _remoteLocationHistoryFlow.value = emptyList()
            _remoteIsOnlineFlow.value = false
            _remoteIsSharingFlow.value = true
            _remoteLastAgeSecFlow.value = null
        }

        fun updateLocalPatientLiveSnapshot(loc: RemotePatientLocation) {
            _latestRemoteLocationFlow.value = loc
            _remoteIsOnlineFlow.value = true
            val updatedHist = (listOf(loc) + _remoteLocationHistoryFlow.value).take(30)
            _remoteLocationHistoryFlow.value = updatedHist
        }

        private fun parseTimestampMillis(ts: String): Long {
            if (ts.isBlank()) return 0L
            return try {
                SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(ts)?.time ?: 0L
            } catch (_: Exception) {
                0L
            }
        }
    }

    private fun switchPatientContextIfNeeded(patientEmail: String) {
        val norm = patientEmail.trim().lowercase()
        if (norm != activePatientEmailKey) {
            activePatientEmailKey = norm
            _latestRemoteLocationFlow.value = null
            _remoteLocationHistoryFlow.value = emptyList()
            _remoteIsOnlineFlow.value = false
            _remoteLastAgeSecFlow.value = null
        }
    }

    suspend fun saveSharingPreference(patientEmail: String, enabled: Boolean) {
        if (patientEmail.isBlank()) return
        sessionManager?.saveJsonData(PREF_KEY_SHARING, patientEmail, if (enabled) "true" else "false")
    }

    suspend fun loadSharingPreference(patientEmail: String): Boolean {
        if (patientEmail.isBlank()) return true
        val raw = sessionManager?.loadJsonData(PREF_KEY_SHARING, patientEmail)
        return raw != "false"
    }

    suspend fun updateRemoteSharingStatus(patientEmail: String, enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (patientEmail.isBlank()) return@withContext false
        saveSharingPreference(patientEmail, enabled)
        _remoteIsSharingFlow.value = enabled
        val json = JSONObject().apply {
            put("action", "sharing_status")
            put("email", patientEmail.trim())
            put("is_sharing_enabled", if (enabled) 1 else 0)
        }
        val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        for (base in BackendConfig.resolveBaseUrls()) {
            try {
                val req = Request.Builder()
                    .url("$base/location/location_sync.php")
                    .addHeader("ngrok-skip-browser-warning", "true")
                    .post(body)
                    .build()
                client.newCall(req).execute().use { resp ->
                    val safe = BackendConfig.parseSafeJsonResponse(resp)
                    val obj = safe.json
                    if (obj != null && safe.isHttpSuccess && obj.optBoolean("success", false)) {
                        BackendConfig.markUrlWorking(base)
                        return@withContext true
                    } else if (obj == null) {
                        BackendConfig.markUrlFailed(base)
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                BackendConfig.markUrlFailed(base, e)
            }
        }
        false
    }

    suspend fun loadCachedLocation(patientEmail: String): RemotePatientLocation? = withContext(Dispatchers.IO) {
        if (patientEmail.isBlank()) return@withContext null
        switchPatientContextIfNeeded(patientEmail)
        val raw = sessionManager?.loadJsonData(CACHE_KEY_LATEST, patientEmail)
        val parsed = deserializeLocation(raw)
        if (parsed != null && _latestRemoteLocationFlow.value == null) {
            _latestRemoteLocationFlow.value = parsed
        }
        parsed ?: _latestRemoteLocationFlow.value
    }

    suspend fun uploadPatientLocation(
        patientEmail: String,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Float,
        addressText: String,
        geocoded: GeocodedAddress = GeocodedAddress(),
        isEmergency: Boolean = false,
        isSharingEnabled: Boolean = true,
        recordedEpochMs: Long = System.currentTimeMillis(),
    ): Boolean = withContext(Dispatchers.IO) {
        if (patientEmail.isBlank() || (latitude == 0.0 && longitude == 0.0)) return@withContext false
        switchPatientContextIfNeeded(patientEmail)

        val formattedTs = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(recordedEpochMs))
        val locObj = RemotePatientLocation(
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = accuracyMeters,
            addressText = addressText.ifBlank { geocoded.fullLine }.trim(),
            streetAddress = geocoded.streetAddress,
            area = geocoded.area,
            city = geocoded.city,
            district = geocoded.district,
            state = geocoded.state,
            pinCode = geocoded.postalCode,
            country = geocoded.country,
            recordedEpochMs = recordedEpochMs,
            isEmergency = isEmergency,
            isSharingEnabled = isSharingEnabled,
            recordedAt = formattedTs,
        )

        // Always persist latest valid fix locally per user
        sessionManager?.saveJsonData(CACHE_KEY_LATEST, patientEmail, serializeLocation(locObj))
        updateLocalPatientLiveSnapshot(locObj)

        // Flush any queued offline fixes first
        flushPendingLocations(patientEmail)

        val uploaded = postLocationPayload(patientEmail, locObj)
        if (!uploaded) {
            enqueuePendingLocation(patientEmail, locObj)
        }
        uploaded
    }

    suspend fun syncPendingLocations(patientEmail: String) = withContext(Dispatchers.IO) {
        if (patientEmail.isBlank()) return@withContext
        flushPendingLocations(patientEmail)
    }

    private suspend fun flushPendingLocations(patientEmail: String) {
        val rawQueue = sessionManager?.loadJsonData(CACHE_KEY_PENDING, patientEmail) ?: return
        if (rawQueue.isBlank()) return
        val queued = try {
            val arr = JSONArray(rawQueue)
            (0 until arr.length()).mapNotNull { deserializeLocation(arr.optJSONObject(it)?.toString()) }
        } catch (_: Exception) {
            emptyList()
        }
        if (queued.isEmpty()) return

        val remaining = mutableListOf<RemotePatientLocation>()
        for (item in queued) {
            if (!postLocationPayload(patientEmail, item)) {
                remaining.add(item)
            }
        }
        val outArr = JSONArray()
        remaining.forEach { r -> outArr.put(JSONObject(serializeLocation(r))) }
        sessionManager?.saveJsonData(CACHE_KEY_PENDING, patientEmail, outArr.toString())
    }

    private suspend fun enqueuePendingLocation(patientEmail: String, loc: RemotePatientLocation) {
        try {
            val raw = sessionManager?.loadJsonData(CACHE_KEY_PENDING, patientEmail)
            val arr = if (!raw.isNullOrBlank()) JSONArray(raw) else JSONArray()
            val list = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.toMutableList()
            list.add(JSONObject(serializeLocation(loc.copy(isPendingSync = true))))
            val capped = list.takeLast(50)
            val outArr = JSONArray()
            capped.forEach { outArr.put(it) }
            sessionManager?.saveJsonData(CACHE_KEY_PENDING, patientEmail, outArr.toString())
        } catch (_: Exception) {}
    }

    private suspend fun postLocationPayload(patientEmail: String, loc: RemotePatientLocation): Boolean {
        val json = JSONObject().apply {
            put("email", patientEmail.trim())
            put("latitude", loc.latitude)
            put("longitude", loc.longitude)
            put("accuracy_meters", loc.accuracyMeters.toDouble())
            put("address_text", loc.addressText.trim())
            put("street_address", loc.streetAddress)
            put("area", loc.area)
            put("city", loc.city)
            put("district", loc.district)
            put("state", loc.state)
            put("pin_code", loc.pinCode)
            put("country", loc.country)
            put("recorded_epoch_ms", loc.recordedEpochMs)
            put("is_emergency", if (loc.isEmergency) 1 else 0)
            put("is_sharing_enabled", if (loc.isSharingEnabled) 1 else 0)
        }
        val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())

        for (base in BackendConfig.resolveBaseUrls()) {
            try {
                val req = Request.Builder()
                    .url("$base/location/location_sync.php")
                    .addHeader("ngrok-skip-browser-warning", "true")
                    .post(body)
                    .build()
                client.newCall(req).execute().use { resp ->
                    val safe = BackendConfig.parseSafeJsonResponse(resp)
                    val obj = safe.json
                    if (obj != null && safe.isHttpSuccess && obj.optBoolean("success", false)) {
                        BackendConfig.markUrlWorking(base)
                        return true
                    } else if (obj == null) {
                        BackendConfig.markUrlFailed(base)
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                BackendConfig.markUrlFailed(base, e)
            }
        }
        return false
    }

    suspend fun fetchPatientLocations(
        patientEmail: String,
        actorEmail: String = "",
        limit: Int = 30,
    ): Pair<RemotePatientLocation?, List<RemotePatientLocation>> {
        val state = fetchPatientLocationState(patientEmail, actorEmail, limit)
        return state.latest to state.history
    }

    suspend fun fetchPatientLocationState(
        patientEmail: String,
        actorEmail: String = "",
        limit: Int = 30,
    ): RemoteLocationStateResult = withContext(Dispatchers.IO) {
        if (patientEmail.isBlank()) return@withContext RemoteLocationStateResult()
        switchPatientContextIfNeeded(patientEmail)

        val encP = URLEncoder.encode(patientEmail.trim(), "UTF-8")
        val encA = URLEncoder.encode(actorEmail.trim(), "UTF-8")
        val qs = buildString {
            append("email=").append(encP)
            if (encA.isNotBlank()) append("&actor_email=").append(encA)
            append("&limit=").append(limit)
        }

        for (base in BackendConfig.resolveBaseUrls()) {
            try {
                val req = Request.Builder()
                    .url("$base/location/location_sync.php?$qs")
                    .addHeader("ngrok-skip-browser-warning", "true")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val safe = BackendConfig.parseSafeJsonResponse(resp)
                    val obj = safe.json
                    if (obj != null && safe.isHttpSuccess) {
                        BackendConfig.markUrlWorking(base)
                        if (obj.optBoolean("success", false)) {
                            val arr = obj.optJSONArray("history")
                            val history = ArrayList<RemotePatientLocation>()
                            if (arr != null) {
                                for (i in 0 until arr.length()) {
                                    val r = arr.optJSONObject(i) ?: continue
                                    val recAt = r.optString("recorded_at")
                                    val epoch = r.optLong("recorded_epoch_ms", 0L)
                                        .takeIf { it > 0L } ?: parseTimestampMillis(recAt)
                                    history.add(
                                        RemotePatientLocation(
                                            id = r.optString("id"),
                                            latitude = r.optDouble("latitude", 0.0),
                                            longitude = r.optDouble("longitude", 0.0),
                                            accuracyMeters = r.optDouble("accuracy_meters", 0.0).toFloat(),
                                            addressText = r.optString("address_text"),
                                            streetAddress = r.optString("street_address"),
                                            area = r.optString("area"),
                                            city = r.optString("city"),
                                            district = r.optString("district"),
                                            state = r.optString("state"),
                                            pinCode = r.optString("pin_code"),
                                            country = r.optString("country"),
                                            recordedEpochMs = epoch,
                                            isEmergency = r.optBoolean("is_emergency", false),
                                            isSharingEnabled = r.optBoolean("is_sharing_enabled", true),
                                            recordedAt = recAt,
                                        )
                                    )
                                }
                            }
                            val latest = history.firstOrNull()
                            val isOnline = obj.optBoolean("is_online", false)
                            val isSharing = obj.optBoolean("is_sharing_enabled", true)
                            val ageSec = if (obj.has("last_age_seconds") && !obj.isNull("last_age_seconds")) {
                                obj.optInt("last_age_seconds")
                            } else {
                                null
                            }

                            _latestRemoteLocationFlow.value = latest
                            _remoteLocationHistoryFlow.value = history
                            _remoteIsOnlineFlow.value = isOnline
                            _remoteIsSharingFlow.value = isSharing
                            _remoteLastAgeSecFlow.value = ageSec
                            if (latest != null) {
                                sessionManager?.saveJsonData(CACHE_KEY_LATEST, patientEmail, serializeLocation(latest))
                            }
                            return@withContext RemoteLocationStateResult(
                                latest = latest,
                                history = history,
                                isOnline = isOnline,
                                isSharingEnabled = isSharing,
                                lastAgeSeconds = ageSec,
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                BackendConfig.markUrlFailed(base, e)
            }
        }
        val cached = loadCachedLocation(patientEmail)
        RemoteLocationStateResult(
            latest = cached,
            history = _remoteLocationHistoryFlow.value,
            isOnline = false,
            isSharingEnabled = _remoteIsSharingFlow.value,
            lastAgeSeconds = _remoteLastAgeSecFlow.value,
        )
    }

    suspend fun syncEmergencyLocationNow(
        context: Context,
        patientEmail: String,
    ): DeviceLocation? = withContext(Dispatchers.IO) {
        if (patientEmail.isBlank()) return@withContext null
        val captured = kotlin.coroutines.suspendCoroutine<DeviceLocation?> { cont ->
            LocationHelper.captureFreshOrLastKnownLocation(context) { loc ->
                cont.resumeWith(Result.success(loc))
            }
        } ?: return@withContext null

        val geocoded = try {
            LocationRepository().reverseGeocode(context, captured.latitude, captured.longitude)
        } catch (_: Exception) {
            GeocodedAddress()
        }
        val readableAddr = geocoded.fullLine.ifBlank { captured.displayText }
        uploadPatientLocation(
            patientEmail = patientEmail,
            latitude = captured.latitude,
            longitude = captured.longitude,
            accuracyMeters = captured.accuracyMeters,
            addressText = readableAddr,
            geocoded = geocoded,
            isEmergency = true,
            isSharingEnabled = true,
        )
        captured.copy(displayText = if (geocoded.fullLine.isNotBlank()) "${geocoded.fullLine} (${captured.displayText})" else captured.displayText)
    }

    suspend fun saveSafeZoneRemote(
        patientEmail: String,
        caregiverEmail: String,
        config: SafeZoneConfig,
    ): Boolean = withContext(Dispatchers.IO) {
        if (patientEmail.isBlank() || !config.isConfigured) return@withContext false
        val json = JSONObject().apply {
            put("action", "save")
            put("email", patientEmail.trim())
            if (caregiverEmail.isNotBlank()) put("actor_email", caregiverEmail.trim())
            put("caregiver_email", caregiverEmail.trim())
            put("zone_name", config.name)
            put("latitude", config.latitude)
            put("longitude", config.longitude)
            put("radius_meters", config.radiusMeters.toDouble())
            put("is_enabled", if (config.isEnabled) 1 else 0)
            put("place_name", config.placeName)
            put("formatted_address", config.formattedAddress)
        }
        val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())

        for (base in BackendConfig.resolveBaseUrls()) {
            try {
                val req = Request.Builder()
                    .url("$base/location/safe_zone_sync.php")
                    .addHeader("ngrok-skip-browser-warning", "true")
                    .post(body)
                    .build()
                client.newCall(req).execute().use { resp ->
                    val safe = BackendConfig.parseSafeJsonResponse(resp)
                    val obj = safe.json
                    if (obj != null && safe.isHttpSuccess && obj.optBoolean("success", false)) {
                        BackendConfig.markUrlWorking(base)
                        return@withContext true
                    } else if (obj == null) {
                        BackendConfig.markUrlFailed(base)
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                BackendConfig.markUrlFailed(base, e)
            }
        }
        false
    }

    suspend fun logSafeZoneEventRemote(
        patientEmail: String,
        event: SafeZoneEvent,
    ): Boolean = withContext(Dispatchers.IO) {
        if (patientEmail.isBlank()) return@withContext false
        val json = JSONObject().apply {
            put("action", "log_event")
            put("email", patientEmail.trim())
            put("event_type", event.eventType)
            put("latitude", event.latitude)
            put("longitude", event.longitude)
            put("distance_meters", event.distanceMeters.toDouble())
            put("address_text", event.address)
        }
        val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())

        for (base in BackendConfig.resolveBaseUrls()) {
            try {
                val req = Request.Builder()
                    .url("$base/location/safe_zone_sync.php")
                    .addHeader("ngrok-skip-browser-warning", "true")
                    .post(body)
                    .build()
                client.newCall(req).execute().use { resp ->
                    val safe = BackendConfig.parseSafeJsonResponse(resp)
                    val obj = safe.json
                    if (obj != null && safe.isHttpSuccess && obj.optBoolean("success", false)) {
                        BackendConfig.markUrlWorking(base)
                        return@withContext true
                    } else if (obj == null) {
                        BackendConfig.markUrlFailed(base)
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                BackendConfig.markUrlFailed(base, e)
            }
        }
        false
    }

    suspend fun fetchSafeZoneRemote(
        patientEmail: String,
        actorEmail: String = "",
    ): Pair<SafeZoneConfig?, List<SafeZoneEvent>> = withContext(Dispatchers.IO) {
        if (patientEmail.isBlank()) return@withContext null to emptyList()
        val encP = URLEncoder.encode(patientEmail.trim(), "UTF-8")
        val encA = URLEncoder.encode(actorEmail.trim(), "UTF-8")
        val qs = buildString {
            append("action=fetch&email=").append(encP)
            if (encA.isNotBlank()) append("&actor_email=").append(encA)
        }

        for (base in BackendConfig.resolveBaseUrls()) {
            try {
                val req = Request.Builder()
                    .url("$base/location/safe_zone_sync.php?$qs")
                    .addHeader("ngrok-skip-browser-warning", "true")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val safe = BackendConfig.parseSafeJsonResponse(resp)
                    val obj = safe.json
                    if (obj != null && safe.isHttpSuccess) {
                        BackendConfig.markUrlWorking(base)
                        if (obj.optBoolean("success", false)) {
                            val szObj = obj.optJSONObject("safe_zone")
                            val cfg = if (szObj != null) {
                                SafeZoneConfig(
                                    id = szObj.optString("id", "primary_safe_zone"),
                                    name = szObj.optString("zone_name", "Home Safe Zone"),
                                    latitude = szObj.optDouble("latitude", 0.0),
                                    longitude = szObj.optDouble("longitude", 0.0),
                                    radiusMeters = szObj.optDouble("radius_meters", 250.0).toFloat(),
                                    isEnabled = szObj.optBoolean("is_enabled", true),
                                    placeName = szObj.optString("place_name", "Not available"),
                                    formattedAddress = szObj.optString("formatted_address", "Not available"),
                                )
                            } else {
                                null
                            }

                            val evArr = obj.optJSONArray("events")
                            val events = ArrayList<SafeZoneEvent>()
                            if (evArr != null) {
                                for (i in 0 until evArr.length()) {
                                    val eo = evArr.optJSONObject(i) ?: continue
                                    val recAt = eo.optString("recorded_at")
                                    val lat = eo.optDouble("latitude", 0.0)
                                    val lng = eo.optDouble("longitude", 0.0)
                                    events.add(
                                        SafeZoneEvent(
                                            id = eo.optString("id", i.toString()),
                                            timestamp = parseTimestampMillis(recAt),
                                            eventType = eo.optString("event_type", "EXIT"),
                                            latitude = lat,
                                            longitude = lng,
                                            distanceMeters = eo.optDouble("distance_meters", 0.0).toFloat(),
                                            address = eo.optString("address_text"),
                                            mapsUrl = String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", lat, lng),
                                        )
                                    )
                                }
                            }
                            return@withContext cfg to events
                        }
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                BackendConfig.markUrlFailed(base, e)
            }
        }
        null to emptyList()
    }

    private fun serializeLocation(loc: RemotePatientLocation): String {
        return JSONObject().apply {
            put("id", loc.id)
            put("latitude", loc.latitude)
            put("longitude", loc.longitude)
            put("accuracy_meters", loc.accuracyMeters.toDouble())
            put("address_text", loc.addressText)
            put("street_address", loc.streetAddress)
            put("area", loc.area)
            put("city", loc.city)
            put("district", loc.district)
            put("state", loc.state)
            put("pin_code", loc.pinCode)
            put("country", loc.country)
            put("recorded_epoch_ms", loc.recordedEpochMs)
            put("is_emergency", loc.isEmergency)
            put("is_sharing_enabled", loc.isSharingEnabled)
            put("recorded_at", loc.recordedAt)
        }.toString()
    }

    private fun deserializeLocation(raw: String?): RemotePatientLocation? {
        if (raw.isNullOrBlank()) return null
        return try {
            val r = JSONObject(raw)
            val lat = r.optDouble("latitude", 0.0)
            val lng = r.optDouble("longitude", 0.0)
            if (lat == 0.0 && lng == 0.0) return null
            RemotePatientLocation(
                id = r.optString("id"),
                latitude = lat,
                longitude = lng,
                accuracyMeters = r.optDouble("accuracy_meters", 0.0).toFloat(),
                addressText = r.optString("address_text"),
                streetAddress = r.optString("street_address"),
                area = r.optString("area"),
                city = r.optString("city"),
                district = r.optString("district"),
                state = r.optString("state"),
                pinCode = r.optString("pin_code"),
                country = r.optString("country"),
                recordedEpochMs = r.optLong("recorded_epoch_ms", 0L),
                isEmergency = r.optBoolean("is_emergency", false),
                isSharingEnabled = r.optBoolean("is_sharing_enabled", true),
                recordedAt = r.optString("recorded_at"),
            )
        } catch (_: Exception) {
            null
        }
    }
}
