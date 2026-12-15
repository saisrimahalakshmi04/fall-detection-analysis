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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class HealthReadingRecord(
    val id: String = "",
    val heartRate: Int? = null,
    val spO2: Int? = null,
    val bpSystolic: Int? = null,
    val bpDiastolic: Int? = null,
    val temperature: Double? = null,
    val sourceType: String = "MANUAL", // DEVICE or MANUAL
    val deviceName: String = "",
    val notes: String = "",
    val recordedAt: String = "",
    val clientReadingId: String = "",
    val isPendingSync: Boolean = false,
) {
    val bpFormatted: String
        get() = if (bpSystolic != null && bpDiastolic != null) "$bpSystolic/$bpDiastolic" else "Unavailable"

    val isManualSource: Boolean
        get() = !sourceType.equals("DEVICE", ignoreCase = true) && !sourceType.equals("LIVE", ignoreCase = true)

    val hasCriticalSpO2: Boolean
        get() = spO2 != null && spO2 < 90

    val hasAbnormalVitals: Boolean
        get() = (spO2 != null && spO2 < 95) ||
            (bpSystolic != null && (bpSystolic >= 130 || bpSystolic < 90)) ||
            (bpDiastolic != null && (bpDiastolic >= 80 || bpDiastolic < 60)) ||
            (heartRate != null && (heartRate > 100 || heartRate < 60)) ||
            (temperature != null && (temperature >= 37.5 || temperature < 36.1))
}

data class SaveHealthReadingResult(
    val success: Boolean,
    val message: String,
    val alertsTriggered: List<String> = emptyList(),
    val savedOffline: Boolean = false,
)

class HealthReadingsRepository(
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) {
    private val client get() = BackendConfig.uncachedHttpClient

    companion object {
        private const val CACHE_KEY = "health_readings_cache"
        private const val PENDING_KEY = "health_readings_pending"
        private const val PENDING_DELETE_KEY = "health_readings_pending_delete"

        private val _readingsFlow = MutableStateFlow<List<HealthReadingRecord>>(emptyList())
        val readingsFlow: StateFlow<List<HealthReadingRecord>> = _readingsFlow.asStateFlow()

        private val _latestReadingFlow = MutableStateFlow<HealthReadingRecord?>(null)
        val latestReadingFlow: StateFlow<HealthReadingRecord?> = _latestReadingFlow.asStateFlow()

        private val _pendingCountFlow = MutableStateFlow(0)
        val pendingCountFlow: StateFlow<Int> = _pendingCountFlow.asStateFlow()

        @Volatile
        private var activeEmailKey: String = ""

        fun clearInMemoryCache() {
            activeEmailKey = ""
            _readingsFlow.value = emptyList()
            _latestReadingFlow.value = null
            _pendingCountFlow.value = 0
        }
    }

    private fun normalizeEmailKey(email: String): String = email.trim().lowercase()

    private fun switchUserContextIfNeeded(patientEmail: String) {
        val key = normalizeEmailKey(patientEmail)
        if (key != activeEmailKey) {
            activeEmailKey = key
            _readingsFlow.value = emptyList()
            _latestReadingFlow.value = null
            _pendingCountFlow.value = 0
        }
    }

    suspend fun loadCachedForUser(patientEmail: String): List<HealthReadingRecord> = withContext(Dispatchers.IO) {
        if (patientEmail.isBlank()) return@withContext emptyList()
        switchUserContextIfNeeded(patientEmail)
        val cached = deserializeReadings(sessionManager?.loadJsonData(CACHE_KEY, patientEmail))
        val pending = deserializeReadings(sessionManager?.loadJsonData(PENDING_KEY, patientEmail))
            .map { it.copy(isPendingSync = true) }
        val pendingDeletes = deserializeStringSet(sessionManager?.loadJsonData(PENDING_DELETE_KEY, patientEmail))
        val merged = mergeReadings(cached, pending, pendingDeletes)
        _pendingCountFlow.value = pending.size
        if (merged.isNotEmpty() || _readingsFlow.value.isEmpty()) {
            _readingsFlow.value = merged
            _latestReadingFlow.value = merged.firstOrNull()
        }
        merged
    }

    suspend fun loadReadings(
        patientEmail: String,
        actorEmail: String = "",
        limit: Int = 60,
    ): List<HealthReadingRecord> = withContext(Dispatchers.IO) {
        if (patientEmail.isBlank()) return@withContext emptyList()
        switchUserContextIfNeeded(patientEmail)

        // Immediately hydrate from per-user persistent cache so UI stays populated offline
        val localBefore = loadCachedForUser(patientEmail)

        // Flush any queued offline creations or deletions first when server is reachable
        syncPendingOperations(patientEmail, actorEmail)

        val encPatient = URLEncoder.encode(patientEmail.trim(), "UTF-8")
        val encActor = URLEncoder.encode(actorEmail.trim(), "UTF-8")
        val query = buildString {
            append("email=").append(encPatient)
            if (encActor.isNotBlank()) append("&actor_email=").append(encActor)
            append("&limit=").append(limit)
        }

        for (base in BackendConfig.resolveBaseUrls()) {
            try {
                val request = Request.Builder()
                    .url("$base/vitals/readings.php?$query")
                    .addHeader("ngrok-skip-browser-warning", "true")
                    .get()
                    .build()
                client.newCall(request).execute().use { response ->
                    val safe = BackendConfig.parseSafeJsonResponse(response)
                    val obj = safe.json
                    if (obj == null) {
                        BackendConfig.markUrlFailed(base)
                    } else if (safe.isHttpSuccess && obj.optBoolean("success", false)) {
                        BackendConfig.markUrlWorking(base)
                        val remoteList = parseRemoteReadingsArray(obj.optJSONArray("readings"))
                        sessionManager?.saveJsonData(CACHE_KEY, patientEmail, serializeReadings(remoteList))
                        val remainingPending = deserializeReadings(sessionManager?.loadJsonData(PENDING_KEY, patientEmail))
                            .map { it.copy(isPendingSync = true) }
                        val remainingDeletes = deserializeStringSet(sessionManager?.loadJsonData(PENDING_DELETE_KEY, patientEmail))
                        val merged = mergeReadings(remoteList, remainingPending, remainingDeletes)
                        _pendingCountFlow.value = remainingPending.size
                        _readingsFlow.value = merged
                        _latestReadingFlow.value = merged.firstOrNull()
                        return@withContext merged
                    } else {
                        BackendConfig.markUrlWorking(base)
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                BackendConfig.markUrlFailed(base, e)
            }
        }
        localBefore
    }

    suspend fun recordReading(
        patientEmail: String,
        heartRate: Int?,
        spO2: Int?,
        bpSystolic: Int?,
        bpDiastolic: Int?,
        temperature: Double?,
        sourceType: String = "MANUAL",
        deviceName: String = "",
        notes: String = "",
        actorEmail: String = "",
        recordedAt: String = "",
        clientReadingId: String = "",
    ): SaveHealthReadingResult = withContext(Dispatchers.IO) {
        if (patientEmail.isBlank()) {
            return@withContext SaveHealthReadingResult(false, "Patient email is required.")
        }
        switchUserContextIfNeeded(patientEmail)

        val resolvedTimestamp = recordedAt.trim().ifBlank {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH).format(Date())
        }
        val resolvedClientId = clientReadingId.trim().ifBlank { "hr_${UUID.randomUUID()}" }
        val normalizedSource = if (sourceType.equals("DEVICE", ignoreCase = true)) "DEVICE" else "MANUAL"
        val resolvedDevice = deviceName.trim().ifBlank {
            if (normalizedSource == "DEVICE") "Connected Health Sensor" else "Manual Patient Entry"
        }

        // Prevent duplicate submissions for same clientReadingId or identical vital snapshot & timestamp
        val currentList = _readingsFlow.value.ifEmpty { loadCachedForUser(patientEmail) }
        val isDuplicate = currentList.any { existing ->
            (existing.clientReadingId.isNotBlank() && existing.clientReadingId == resolvedClientId) ||
                (existing.recordedAt == resolvedTimestamp &&
                    existing.heartRate == heartRate &&
                    existing.spO2 == spO2 &&
                    existing.bpSystolic == bpSystolic &&
                    existing.bpDiastolic == bpDiastolic &&
                    existing.temperature == temperature)
        }
        if (isDuplicate) {
            return@withContext SaveHealthReadingResult(
                success = true,
                message = "Duplicate reading ignored (already recorded).",
            )
        }

        val remoteAttempt = postReadingRemote(
            patientEmail = patientEmail,
            heartRate = heartRate,
            spO2 = spO2,
            bpSystolic = bpSystolic,
            bpDiastolic = bpDiastolic,
            temperature = temperature,
            sourceType = normalizedSource,
            deviceName = resolvedDevice,
            notes = notes.trim(),
            actorEmail = actorEmail,
            recordedAt = resolvedTimestamp,
            clientReadingId = resolvedClientId,
        )

        if (remoteAttempt.success) {
            loadReadings(patientEmail, actorEmail)
            return@withContext SaveHealthReadingResult(
                success = true,
                message = remoteAttempt.message,
                alertsTriggered = remoteAttempt.alertsTriggered,
            )
        }

        // Only queue offline if network/server is unreachable (not validation rejection HTTP 4xx)
        if (!remoteAttempt.isValidationFailure) {
            val offlineRecord = HealthReadingRecord(
                id = "local_$resolvedClientId",
                heartRate = heartRate,
                spO2 = spO2,
                bpSystolic = bpSystolic,
                bpDiastolic = bpDiastolic,
                temperature = temperature,
                sourceType = normalizedSource,
                deviceName = resolvedDevice,
                notes = notes.trim(),
                recordedAt = resolvedTimestamp,
                clientReadingId = resolvedClientId,
                isPendingSync = true,
            )
            val pending = deserializeReadings(sessionManager?.loadJsonData(PENDING_KEY, patientEmail))
                .toMutableList()
            if (pending.none { it.clientReadingId == resolvedClientId }) {
                pending.add(0, offlineRecord)
                sessionManager?.saveJsonData(PENDING_KEY, patientEmail, serializeReadings(pending))
            }
            val cached = deserializeReadings(sessionManager?.loadJsonData(CACHE_KEY, patientEmail))
            val pendingDeletes = deserializeStringSet(sessionManager?.loadJsonData(PENDING_DELETE_KEY, patientEmail))
            val merged = mergeReadings(cached, pending.map { it.copy(isPendingSync = true) }, pendingDeletes)
            _pendingCountFlow.value = pending.size
            _readingsFlow.value = merged
            _latestReadingFlow.value = merged.firstOrNull()

            return@withContext SaveHealthReadingResult(
                success = true,
                message = "Saved locally on device. It will sync automatically when connected.",
                savedOffline = true,
            )
        }

        SaveHealthReadingResult(false, remoteAttempt.message)
    }

    suspend fun deleteReading(
        patientEmail: String,
        reading: HealthReadingRecord,
        actorEmail: String = "",
    ): SaveHealthReadingResult = withContext(Dispatchers.IO) {
        if (patientEmail.isBlank()) {
            return@withContext SaveHealthReadingResult(false, "Patient email is required.")
        }
        switchUserContextIfNeeded(patientEmail)

        // Remove from offline pending queue if present
        val pending = deserializeReadings(sessionManager?.loadJsonData(PENDING_KEY, patientEmail))
            .filterNot {
                (reading.clientReadingId.isNotBlank() && it.clientReadingId == reading.clientReadingId) ||
                    (reading.id.isNotBlank() && it.id == reading.id)
            }
        sessionManager?.saveJsonData(PENDING_KEY, patientEmail, serializeReadings(pending))
        _pendingCountFlow.value = pending.size

        // If it was only stored locally before ever syncing to server, removal is complete
        if (reading.id.startsWith("local_") || reading.id.toIntOrNull() == null) {
            val cached = deserializeReadings(sessionManager?.loadJsonData(CACHE_KEY, patientEmail))
            val pendingDeletes = deserializeStringSet(sessionManager?.loadJsonData(PENDING_DELETE_KEY, patientEmail))
            val merged = mergeReadings(cached, pending.map { it.copy(isPendingSync = true) }, pendingDeletes)
            _readingsFlow.value = merged
            _latestReadingFlow.value = merged.firstOrNull()
            return@withContext SaveHealthReadingResult(true, "Health reading deleted.")
        }

        val remoteDeleteOk = postDeleteRemote(patientEmail, reading.id, actorEmail)
        val cached = deserializeReadings(sessionManager?.loadJsonData(CACHE_KEY, patientEmail))
            .filterNot { it.id == reading.id }
        sessionManager?.saveJsonData(CACHE_KEY, patientEmail, serializeReadings(cached))

        if (remoteDeleteOk) {
            loadReadings(patientEmail, actorEmail)
            return@withContext SaveHealthReadingResult(true, "Health reading deleted.")
        }

        // Queue delete for next sync
        val delSet = deserializeStringSet(sessionManager?.loadJsonData(PENDING_DELETE_KEY, patientEmail))
            .toMutableSet()
        delSet.add(reading.id)
        sessionManager?.saveJsonData(PENDING_DELETE_KEY, patientEmail, JSONArray(delSet.toList()).toString())
        val merged = mergeReadings(cached, pending.map { it.copy(isPendingSync = true) }, delSet)
        _readingsFlow.value = merged
        _latestReadingFlow.value = merged.firstOrNull()

        SaveHealthReadingResult(true, "Deleted locally. Will sync deletion when connected.", savedOffline = true)
    }

    private suspend fun syncPendingOperations(patientEmail: String, actorEmail: String) {
        val pending = deserializeReadings(sessionManager?.loadJsonData(PENDING_KEY, patientEmail))
        if (pending.isNotEmpty()) {
            val stillPending = mutableListOf<HealthReadingRecord>()
            for (item in pending.asReversed()) {
                val res = postReadingRemote(
                    patientEmail = patientEmail,
                    heartRate = item.heartRate,
                    spO2 = item.spO2,
                    bpSystolic = item.bpSystolic,
                    bpDiastolic = item.bpDiastolic,
                    temperature = item.temperature,
                    sourceType = item.sourceType,
                    deviceName = item.deviceName,
                    notes = item.notes,
                    actorEmail = actorEmail,
                    recordedAt = item.recordedAt,
                    clientReadingId = item.clientReadingId.ifBlank { "hr_${UUID.randomUUID()}" },
                )
                if (!res.success && !res.isValidationFailure) {
                    stillPending.add(0, item)
                }
            }
            sessionManager?.saveJsonData(PENDING_KEY, patientEmail, serializeReadings(stillPending))
            _pendingCountFlow.value = stillPending.size
        }

        val pendingDeletes = deserializeStringSet(sessionManager?.loadJsonData(PENDING_DELETE_KEY, patientEmail))
        if (pendingDeletes.isNotEmpty()) {
            val remainingDeletes = mutableSetOf<String>()
            for (idStr in pendingDeletes) {
                if (!postDeleteRemote(patientEmail, idStr, actorEmail)) {
                    remainingDeletes.add(idStr)
                }
            }
            sessionManager?.saveJsonData(
                PENDING_DELETE_KEY,
                patientEmail,
                JSONArray(remainingDeletes.toList()).toString(),
            )
        }
    }

    private data class RemoteSaveAttempt(
        val success: Boolean,
        val message: String,
        val alertsTriggered: List<String> = emptyList(),
        val isValidationFailure: Boolean = false,
    )

    private suspend fun postReadingRemote(
        patientEmail: String,
        heartRate: Int?,
        spO2: Int?,
        bpSystolic: Int?,
        bpDiastolic: Int?,
        temperature: Double?,
        sourceType: String,
        deviceName: String,
        notes: String,
        actorEmail: String,
        recordedAt: String,
        clientReadingId: String,
    ): RemoteSaveAttempt {
        val json = JSONObject().apply {
            put("email", patientEmail.trim())
            if (actorEmail.isNotBlank()) put("actor_email", actorEmail.trim())
            if (heartRate != null) put("heart_rate", heartRate)
            if (spO2 != null) put("spo2", spO2)
            if (bpSystolic != null) put("bp_systolic", bpSystolic)
            if (bpDiastolic != null) put("bp_diastolic", bpDiastolic)
            if (temperature != null) put("temperature", temperature)
            put("source_type", sourceType)
            put("device_name", deviceName)
            if (notes.isNotBlank()) put("notes", notes)
            if (recordedAt.isNotBlank()) put("recorded_at", recordedAt)
            if (clientReadingId.isNotBlank()) put("client_reading_id", clientReadingId)
        }
        val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())

        var lastError = "Unable to connect to server."
        for (base in BackendConfig.resolveBaseUrls()) {
            try {
                val request = Request.Builder()
                    .url("$base/vitals/readings.php")
                    .addHeader("ngrok-skip-browser-warning", "true")
                    .post(body)
                    .build()
                client.newCall(request).execute().use { response ->
                    val safe = BackendConfig.parseSafeJsonResponse(response)
                    val obj = safe.json
                    if (obj == null) {
                        BackendConfig.markUrlFailed(base)
                        lastError = safe.errorMessage
                    } else {
                        BackendConfig.markUrlWorking(base)
                        val ok = safe.isHttpSuccess && obj.optBoolean("success", false)
                        val alertsArr = obj.optJSONArray("alerts_triggered")
                        val alerts = buildList {
                            if (alertsArr != null) {
                                for (i in 0 until alertsArr.length()) {
                                    add(alertsArr.optString(i))
                                }
                            }
                        }
                        return RemoteSaveAttempt(
                            success = ok,
                            message = obj.optString("message", if (ok) "Health reading saved." else "Save failed."),
                            alertsTriggered = alerts,
                            isValidationFailure = !ok && response.code in 400..499,
                        )
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                BackendConfig.markUrlFailed(base, e)
                lastError = e.message ?: lastError
            }
        }
        return RemoteSaveAttempt(false, lastError, isValidationFailure = false)
    }

    private suspend fun postDeleteRemote(patientEmail: String, id: String, actorEmail: String): Boolean {
        val json = JSONObject().apply {
            put("action", "delete")
            put("email", patientEmail.trim())
            if (actorEmail.isNotBlank()) put("actor_email", actorEmail.trim())
            put("id", id.toIntOrNull() ?: 0)
        }
        val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        for (base in BackendConfig.resolveBaseUrls()) {
            try {
                val request = Request.Builder()
                    .url("$base/vitals/readings.php")
                    .addHeader("ngrok-skip-browser-warning", "true")
                    .post(body)
                    .build()
                client.newCall(request).execute().use { response ->
                    val safe = BackendConfig.parseSafeJsonResponse(response)
                    val obj = safe.json
                    if (obj != null) {
                        BackendConfig.markUrlWorking(base)
                        return safe.isHttpSuccess && obj.optBoolean("success", false)
                    } else {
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

    private fun parseRemoteReadingsArray(arr: JSONArray?): List<HealthReadingRecord> {
        val list = ArrayList<HealthReadingRecord>()
        if (arr == null) return list
        for (i in 0 until arr.length()) {
            val r = arr.optJSONObject(i) ?: continue
            list.add(
                HealthReadingRecord(
                    id = r.optString("id"),
                    heartRate = if (r.has("heart_rate") && !r.isNull("heart_rate")) r.optInt("heart_rate") else null,
                    spO2 = if (r.has("spo2") && !r.isNull("spo2")) r.optInt("spo2") else null,
                    bpSystolic = if (r.has("bp_systolic") && !r.isNull("bp_systolic")) r.optInt("bp_systolic") else null,
                    bpDiastolic = if (r.has("bp_diastolic") && !r.isNull("bp_diastolic")) r.optInt("bp_diastolic") else null,
                    temperature = if (r.has("temperature") && !r.isNull("temperature")) r.optDouble("temperature") else null,
                    sourceType = r.optString("source_type", "MANUAL"),
                    deviceName = r.optString("device_name"),
                    notes = r.optString("notes"),
                    recordedAt = r.optString("recorded_at"),
                    clientReadingId = r.optString("client_reading_id"),
                    isPendingSync = false,
                )
            )
        }
        return list
    }

    private fun mergeReadings(
        cachedRemote: List<HealthReadingRecord>,
        pendingLocal: List<HealthReadingRecord>,
        pendingDeletes: Set<String>,
    ): List<HealthReadingRecord> {
        val remoteIds = cachedRemote.mapNotNull { it.clientReadingId.takeIf { cid -> cid.isNotBlank() } }.toSet()
        val dedupedPending = pendingLocal.filter { p ->
            p.clientReadingId.isBlank() || p.clientReadingId !in remoteIds
        }
        val combined = (dedupedPending + cachedRemote)
            .filterNot { it.id.isNotBlank() && it.id in pendingDeletes }
            .sortedByDescending { it.recordedAt }
        return combined
    }

    private fun serializeReadings(list: List<HealthReadingRecord>): String {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    if (r.heartRate != null) put("heart_rate", r.heartRate)
                    if (r.spO2 != null) put("spo2", r.spO2)
                    if (r.bpSystolic != null) put("bp_systolic", r.bpSystolic)
                    if (r.bpDiastolic != null) put("bp_diastolic", r.bpDiastolic)
                    if (r.temperature != null) put("temperature", r.temperature)
                    put("source_type", r.sourceType)
                    put("device_name", r.deviceName)
                    put("notes", r.notes)
                    put("recorded_at", r.recordedAt)
                    put("client_reading_id", r.clientReadingId)
                    put("is_pending_sync", r.isPendingSync)
                }
            )
        }
        return arr.toString()
    }

    private fun deserializeReadings(raw: String?): List<HealthReadingRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<HealthReadingRecord>(arr.length())
            for (i in 0 until arr.length()) {
                val r = arr.optJSONObject(i) ?: continue
                list.add(
                    HealthReadingRecord(
                        id = r.optString("id"),
                        heartRate = if (r.has("heart_rate") && !r.isNull("heart_rate")) r.optInt("heart_rate") else null,
                        spO2 = if (r.has("spo2") && !r.isNull("spo2")) r.optInt("spo2") else null,
                        bpSystolic = if (r.has("bp_systolic") && !r.isNull("bp_systolic")) r.optInt("bp_systolic") else null,
                        bpDiastolic = if (r.has("bp_diastolic") && !r.isNull("bp_diastolic")) r.optInt("bp_diastolic") else null,
                        temperature = if (r.has("temperature") && !r.isNull("temperature")) r.optDouble("temperature") else null,
                        sourceType = r.optString("source_type", "MANUAL"),
                        deviceName = r.optString("device_name"),
                        notes = r.optString("notes"),
                        recordedAt = r.optString("recorded_at"),
                        clientReadingId = r.optString("client_reading_id"),
                        isPendingSync = r.optBoolean("is_pending_sync", false),
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun deserializeStringSet(raw: String?): Set<String> {
        if (raw.isNullOrBlank()) return emptySet()
        return try {
            val arr = JSONArray(raw)
            val set = LinkedHashSet<String>()
            for (i in 0 until arr.length()) {
                val v = arr.optString(i)
                if (v.isNotBlank()) set.add(v)
            }
            set
        } catch (_: Exception) {
            emptySet()
        }
    }
}
