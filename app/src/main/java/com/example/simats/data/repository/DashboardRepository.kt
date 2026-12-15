package com.example.simats.data.repository

import com.example.simats.ui.auth.LoggedInUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class HealthSummary(
    val userName: String = LoggedInUser.name.ifBlank { "User" },
    val dateText: String = "",
    val safetyStatus: String = "Safe",
    val safetyHeadline: String = "All is well at home.",
    val safetySubtext: String = "No vital readings recorded yet.",
    val onlineDevicesText: String = "Monitoring ready",
    val isMonitoringActive: Boolean = true,
    val connectedDevice: String = "Not connected",
    val heartRate: String = "",
    val heartRateUnit: String = "bpm",
    val heartRateStatus: String = "Unavailable",
    val heartRateTime: String = "",
    val bloodOxygen: String = "",
    val bloodOxygenUnit: String = "%",
    val bloodOxygenStatus: String = "Unavailable",
    val bpSystolic: String = "",
    val bpDiastolic: String = "",
    val temperature: String = "",
    val vitalsSource: String = "NONE",
    val hasRealVitals: Boolean = false,
    val medicationTitle: String = "Your next medication",
    val medicationSubtitle: String = "No medications scheduled",
    val medicationTime: String = "",
    val medicationIsTaken: Boolean = false,
    val unreadNotificationsCount: Int = 0,
) {
    val bpFormatted: String
        get() = if (bpSystolic.isNotBlank() && bpDiastolic.isNotBlank()) "$bpSystolic/$bpDiastolic" else "Unavailable"
}

class DashboardRepository(
    private val sessionManager: SessionManager? = SessionManager.getInstance()
) {
    private val client get() = BackendConfig.httpClient

    companion object {
        private const val CACHE_TTL_MS = 10_000L

        @Volatile
        private var loadedUserEmail: String = ""

        @Volatile
        private var lastFetchedAtMs: Long = 0L

        private fun getCurrentDateFormatted(): String {
            return try {
                val pattern = "EEEE, d MMMM".replace("j", "h").replace("J", "H")
                val sdf = SimpleDateFormat(pattern, Locale.ENGLISH)
                sdf.format(Date()).uppercase()
            } catch (_: Exception) {
                "TODAY"
            }
        }

        private var currentSummary = HealthSummary(
            dateText = getCurrentDateFormatted()
        )
        private val _healthSummaryFlow = MutableStateFlow(currentSummary)
        val healthSummaryFlow: StateFlow<HealthSummary> = _healthSummaryFlow.asStateFlow()

        fun getCurrentSummary(): HealthSummary = currentSummary

        fun updateSummary(summary: HealthSummary) {
            currentSummary = summary
            _healthSummaryFlow.value = summary
        }

        fun clearInMemoryCache() {
            loadedUserEmail = ""
            lastFetchedAtMs = 0L
        }
    }

    fun getHealthSummary(): HealthSummary {
        val dynamicName = LoggedInUser.name.ifBlank {
            ProfileRepository.getCurrentProfile().fullName.ifBlank { "User" }
        }
        val updated = currentSummary.copy(
            userName = dynamicName,
            dateText = if (currentSummary.dateText.isBlank()) getCurrentDateFormatted() else currentSummary.dateText,
        )
        updateSummary(updated)
        return updated
    }

    suspend fun loadSavedVitals(email: String, forceRefresh: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }
        val isSameUser = loadedUserEmail.equals(userEmail, ignoreCase = true)
        if (!forceRefresh && isSameUser && userEmail.isNotBlank() && (System.currentTimeMillis() - lastFetchedAtMs) < CACHE_TTL_MS) {
            return@withContext true
        }
        loadedUserEmail = userEmail
        val dynamicName = LoggedInUser.name.ifBlank {
            ProfileRepository.getCurrentProfile().fullName.ifBlank { "User" }
        }

        // 1. Load from local DataStore
        if (sessionManager != null && userEmail.isNotBlank()) {
            val data = sessionManager.loadDashboardData(userEmail)
            val unread = sessionManager.loadUnreadCount(userEmail)
            if (data.isNotEmpty() && data["safety_status"] != null) {
                val loaded = currentSummary.copy(
                    userName = dynamicName,
                    dateText = getCurrentDateFormatted(),
                    safetyStatus = data["safety_status"] as? String ?: currentSummary.safetyStatus,
                    safetyHeadline = data["safety_headline"] as? String ?: currentSummary.safetyHeadline,
                    safetySubtext = data["safety_subtext"] as? String ?: currentSummary.safetySubtext,
                    isMonitoringActive = data["monitoring_active"] as? Boolean ?: currentSummary.isMonitoringActive,
                    connectedDevice = data["connected_device"] as? String ?: currentSummary.connectedDevice,
                    heartRate = data["heart_rate"] as? String ?: currentSummary.heartRate,
                    heartRateStatus = data["heart_rate_status"] as? String ?: currentSummary.heartRateStatus,
                    heartRateTime = data["heart_rate_time"] as? String ?: currentSummary.heartRateTime,
                    bloodOxygen = data["blood_oxygen"] as? String ?: currentSummary.bloodOxygen,
                    bloodOxygenStatus = data["blood_oxygen_status"] as? String ?: currentSummary.bloodOxygenStatus,
                    medicationTitle = data["med_title"] as? String ?: currentSummary.medicationTitle,
                    medicationSubtitle = data["med_sub"] as? String ?: currentSummary.medicationSubtitle,
                    medicationTime = data["med_time"] as? String ?: currentSummary.medicationTime,
                    medicationIsTaken = data["med_taken"] as? Boolean ?: currentSummary.medicationIsTaken,
                    unreadNotificationsCount = unread,
                )
                updateSummary(loaded)
            } else {
                updateSummary(currentSummary.copy(userName = dynamicName, dateText = getCurrentDateFormatted(), unreadNotificationsCount = unread))
            }
        }

        // 2. Fetch from backend asynchronously
        if (userEmail.isNotBlank()) {
            fetchVitalsFromBackend(userEmail)
        } else {
            true
        }
    }

    suspend fun updateSafetyStatus(
        email: String,
        status: String,
        headline: String,
        subtext: String,
        isMonitoringActive: Boolean = true,
    ) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }
        val updated = currentSummary.copy(
            safetyStatus = status,
            safetyHeadline = headline,
            safetySubtext = subtext,
            isMonitoringActive = isMonitoringActive,
            onlineDevicesText = if (isMonitoringActive) "3 devices online · Live" else "Monitoring paused · Standby",
        )
        updateSummary(updated)
        persistLocalAndBackend(userEmail, updated)
    }

    suspend fun updateHeartRate(
        email: String,
        bpm: String,
        status: String,
        time: String = "Just now",
    ) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }
        val updated = currentSummary.copy(
            heartRate = bpm,
            heartRateStatus = status,
            heartRateTime = time,
        )
        updateSummary(updated)
        persistLocalAndBackend(userEmail, updated)
    }

    suspend fun updateBloodOxygen(
        email: String,
        percentage: String,
        status: String = "Updated just now",
    ) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }
        val updated = currentSummary.copy(
            bloodOxygen = percentage,
            bloodOxygenStatus = status,
        )
        updateSummary(updated)
        persistLocalAndBackend(userEmail, updated)
    }

    suspend fun toggleMonitoring(email: String, isActive: Boolean) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }
        val updated = currentSummary.copy(
            isMonitoringActive = isActive,
            safetyHeadline = if (isActive) "All is well at home." else "Monitoring is paused.",
            safetySubtext = if (isActive) "Monitoring is active. Your care circle is connected and ready." else "Live detection paused. Tap to restart monitoring.",
            onlineDevicesText = if (isActive) "3 devices online · Live" else "Monitoring paused · Standby",
        )
        updateSummary(updated)
        persistLocalAndBackend(userEmail, updated)
    }

    suspend fun toggleMedicationTaken(email: String) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }
        val medRepo = MedicationRepository(sessionManager)
        val todayIso = MedicationRepository.todayIsoDate()
        val todayDoses = medRepo.getScheduledDosesForDate(todayIso)
        val target = todayDoses.firstOrNull { it.status == DoseStatus.PENDING } ?: todayDoses.firstOrNull()
        if (target != null) {
            medRepo.toggleTaken(userEmail, target.medicationId, todayIso)
        } else {
            val newTaken = !currentSummary.medicationIsTaken
            val updated = currentSummary.copy(
                medicationIsTaken = newTaken,
                medicationSubtitle = if (newTaken) "${currentSummary.medicationSubtitle} · Taken" else currentSummary.medicationSubtitle.replace(" · Taken", ""),
            )
            updateSummary(updated)
            persistLocalAndBackend(userEmail, updated)
        }
    }

    suspend fun updateNextMedication(email: String, title: String, subtitle: String, time: String, isTaken: Boolean = false) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }
        val updated = currentSummary.copy(
            medicationTitle = title,
            medicationSubtitle = subtitle,
            medicationTime = time,
            medicationIsTaken = isTaken,
        )
        updateSummary(updated)
        persistLocalAndBackend(userEmail, updated)
    }

    fun updateUnreadCount(count: Int) {
        val updated = currentSummary.copy(unreadNotificationsCount = count)
        updateSummary(updated)
    }

    private suspend fun persistLocalAndBackend(email: String, summary: HealthSummary) {
        if (sessionManager != null && email.isNotBlank()) {
            try {
                sessionManager.saveDashboardData(
                    email = email,
                    safetyStatus = summary.safetyStatus,
                    safetyHeadline = summary.safetyHeadline,
                    safetySubtext = summary.safetySubtext,
                    isMonitoringActive = summary.isMonitoringActive,
                    connectedDevice = summary.connectedDevice,
                    heartRate = summary.heartRate,
                    heartRateStatus = summary.heartRateStatus,
                    heartRateTime = summary.heartRateTime,
                    bloodOxygen = summary.bloodOxygen,
                    bloodOxygenStatus = summary.bloodOxygenStatus,
                    medicationTitle = summary.medicationTitle,
                    medicationSubtitle = summary.medicationSubtitle,
                    medicationTime = summary.medicationTime,
                    medicationIsTaken = summary.medicationIsTaken,
                )
            } catch (_: Exception) {}
        }

        if (email.isNotBlank()) {
            val actorEmail = sessionManager?.getSession()?.actorEmail.orEmpty()
            withContext(Dispatchers.IO) {
                try {
                    val json = JSONObject().apply {
                        put("email", email)
                        if (actorEmail.isNotBlank()) put("actor_email", actorEmail)
                        put("safety_status", summary.safetyStatus)
                        put("safety_headline", summary.safetyHeadline)
                        put("safety_subtext", summary.safetySubtext)
                        put("monitoring_active", if (summary.isMonitoringActive) 1 else 0)
                        put("connected_device", summary.connectedDevice)
                        put("heart_rate", summary.heartRate)
                        put("heart_rate_status", summary.heartRateStatus)
                        put("heart_rate_time", summary.heartRateTime)
                        put("blood_oxygen", summary.bloodOxygen)
                        put("blood_oxygen_status", summary.bloodOxygenStatus)
                        if (summary.bpSystolic.isNotBlank()) put("bp_systolic", summary.bpSystolic)
                        if (summary.bpDiastolic.isNotBlank()) put("bp_diastolic", summary.bpDiastolic)
                        if (summary.temperature.isNotBlank()) put("temperature", summary.temperature)
                        if (summary.vitalsSource.isNotBlank()) put("vitals_source", summary.vitalsSource)
                    }
                    val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())

                    for (base in BackendConfig.resolveBaseUrls()) {
                        try {
                            val req = Request.Builder()
                                .url("$base/dashboard/dashboard_update.php")
                                .addHeader("ngrok-skip-browser-warning", "true")
                                .post(body)
                                .build()
                            client.newCall(req).execute().use { resp ->
                                if (resp.isSuccessful) {
                                    BackendConfig.markUrlWorking(base)
                                    return@withContext
                                } else {
                                    BackendConfig.markUrlFailed(base)
                                }
                            }
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            BackendConfig.markUrlFailed(base, e)
                        }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                }
            }
        }
    }

    private suspend fun fetchVitalsFromBackend(email: String): Boolean {
        val actorEmail = sessionManager?.getSession()?.actorEmail.orEmpty()
        return withContext(Dispatchers.IO) {
            val encoded = try { java.net.URLEncoder.encode(email, "UTF-8") } catch (_: Exception) { email }
            val encActor = try { java.net.URLEncoder.encode(actorEmail, "UTF-8") } catch (_: Exception) { actorEmail }
            val query = if (encActor.isNotBlank()) "email=$encoded&actor_email=$encActor" else "email=$encoded"
            for (base in BackendConfig.resolveBaseUrls()) {
                try {
                    val req = Request.Builder()
                        .url("$base/dashboard/dashboard_fetch.php?$query")
                        .addHeader("ngrok-skip-browser-warning", "true")
                        .get()
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val safe = BackendConfig.parseSafeJsonResponse(resp)
                        val obj = safe.json
                        if (obj != null && safe.isHttpSuccess) {
                            BackendConfig.markUrlWorking(base)
                            if (obj.optBoolean("success", false)) {
                                val vitals = obj.optJSONObject("vitals")
                                if (vitals != null) {
                                    val status = vitals.optString("safety_status", currentSummary.safetyStatus)
                                    val headline = vitals.optString("safety_headline", currentSummary.safetyHeadline)
                                    val subtext = vitals.optString("safety_subtext", currentSummary.safetySubtext)
                                    val monActive = vitals.optInt("monitoring_active", 1) == 1
                                    val device = vitals.optString("connected_device", "Not connected")
                                    val hr = vitals.optString("heart_rate", "")
                                    val hrStatus = vitals.optString("heart_rate_status", if (hr.isBlank()) "Unavailable" else "Recorded")
                                    val hrTime = vitals.optString("heart_rate_time", "")
                                    val ox = vitals.optString("blood_oxygen", "")
                                    val oxStatus = vitals.optString("blood_oxygen_status", if (ox.isBlank()) "Unavailable" else "Recorded")
                                    val bpSys = vitals.optString("bp_systolic", "")
                                    val bpDia = vitals.optString("bp_diastolic", "")
                                    val temp = vitals.optString("temperature", "")
                                    val source = vitals.optString("vitals_source", "NONE")
                                    val hasReal = vitals.optBoolean("has_real_vitals", hr.isNotBlank() || ox.isNotBlank() || bpSys.isNotBlank())

                                    val updated = currentSummary.copy(
                                        safetyStatus = status,
                                        safetyHeadline = headline,
                                        safetySubtext = subtext,
                                        isMonitoringActive = monActive,
                                        connectedDevice = device,
                                        heartRate = hr,
                                        heartRateStatus = hrStatus,
                                        heartRateTime = hrTime,
                                        bloodOxygen = ox,
                                        bloodOxygenStatus = oxStatus,
                                        bpSystolic = bpSys,
                                        bpDiastolic = bpDia,
                                        temperature = temp,
                                        vitalsSource = source,
                                        hasRealVitals = hasReal,
                                    )
                                    updateSummary(updated)
                                    lastFetchedAtMs = System.currentTimeMillis()
                                    return@withContext true
                                }
                            }
                            lastFetchedAtMs = System.currentTimeMillis()
                            return@withContext true
                        } else {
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
    }
}
