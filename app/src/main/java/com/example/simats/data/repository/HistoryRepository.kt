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

enum class HistoryFilter {
    ALL_EVENTS,
    POSSIBLE_FALLS,
    DISMISSED,
}

enum class EventTagType {
    EMERGENCY,
    RESOLVED,
    DISMISSED,
}

data class TimelineEvent(
    val id: String,
    val dateString: String,
    val tagText: String,
    val tagType: EventTagType,
    val title: String,
    val subtitle: String,
    val isRedDot: Boolean = false,
    val incidentId: String = "",
    val personName: String = "",
    val roomName: String = "",
    val photoPath: String? = null,
    val photoUrl: String? = null,
    val videoPath: String? = null,
    val videoUrl: String? = null,
    val recordingStartTime: String = "",
    val recordingEndTime: String = "",
    val recordingStatus: String = "UNAVAILABLE",
    val detectionResult: String = "",
    val notificationStatus: String = "",
    val gpsLocation: String = "",
)

data class FallHistoryData(
    val categoryText: String = "FALL HISTORY",
    val title: String = "Every moment, noted",
    val summaryTitle: String = "0 possible falls",
    val summarySubtitle: String = "0 dismissed events",
    val sectionTitle: String = "Event timeline",
    val events: List<TimelineEvent> = emptyList(),
    val disclaimerText: String = "Event log · Recorded incidents and captured evidence are preserved for authorized caregivers.",
)

class HistoryRepository(
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) {
    private val client get() = BackendConfig.uncachedHttpClient

    companion object {
        private const val CACHE_TTL_MS = 10_000L

        private val _eventsFlow = MutableStateFlow<List<TimelineEvent>>(emptyList())
        val eventsFlow: StateFlow<List<TimelineEvent>> = _eventsFlow.asStateFlow()

        @Volatile
        private var loadedUserEmail: String = ""

        @Volatile
        private var lastFetchedAtMs: Long = 0L

        fun clearInMemoryCache() {
            loadedUserEmail = ""
            lastFetchedAtMs = 0L
            _eventsFlow.value = emptyList()
        }

        /**
         * Returns a playable video path or remote URL ONLY if it strictly belongs
         * to this event's incidentId and passes validation (never reuses another incident's video).
         */
        fun resolveVerifiedVideoForEvent(event: TimelineEvent): String? {
            if (event.incidentId.isBlank()) return null
            if (!event.videoPath.isNullOrBlank() &&
                FallEvidenceManager.verifyVideoBelongsToIncident(event.incidentId, event.videoPath).isValid
            ) {
                return event.videoPath
            }
            if (!event.videoUrl.isNullOrBlank() &&
                FallEvidenceManager.verifyVideoBelongsToIncident(event.incidentId, event.videoUrl).isValid
            ) {
                return event.videoUrl
            }
            return null
        }
    }

    fun getFallHistoryData(): FallHistoryData {
        val list = _eventsFlow.value
        val possibleFallsCount = list.count { it.tagType == EventTagType.EMERGENCY || it.tagType == EventTagType.RESOLVED }
        val dismissedCount = list.count { it.tagType == EventTagType.DISMISSED }
        val userName = EmergencyRepository.resolveActualPersonName()

        return FallHistoryData(
            categoryText = "FALL HISTORY · ${userName.uppercase()}",
            title = "Every moment, noted",
            summaryTitle = "$possibleFallsCount possible fall${if (possibleFallsCount != 1) "s" else ""}",
            summarySubtitle = "$dismissedCount dismissed event${if (dismissedCount != 1) "s" else ""}",
            sectionTitle = "Event timeline",
            events = list,
            disclaimerText = "Event log · Recorded incidents and captured evidence are preserved for authorized caregivers.",
        )
    }

    suspend fun loadHistory(email: String, forceRefresh: Boolean = false) = withContext(Dispatchers.IO) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        if (userEmail.isBlank()) return@withContext

        val isSameUser = loadedUserEmail.equals(userEmail, ignoreCase = true)
        if (!isSameUser) {
            _eventsFlow.value = emptyList()
            lastFetchedAtMs = 0L
            loadedUserEmail = userEmail
        } else if (!forceRefresh && (System.currentTimeMillis() - lastFetchedAtMs) < CACHE_TTL_MS) {
            return@withContext
        }

        if (sessionManager != null) {
            val json = sessionManager.loadJsonData("fall_history_v2", userEmail)
            if (!json.isNullOrBlank()) {
                _eventsFlow.value = parseEventsJson(json)
            }
        }

        fetchFromBackend(userEmail)
    }

    suspend fun addEvent(email: String, event: TimelineEvent) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        val updated = listOf(event) + _eventsFlow.value
        _eventsFlow.value = updated
        persist(userEmail, updated)
        postActionToBackend(userEmail, "add", event)
    }

    suspend fun updateEventByIncidentId(
        email: String,
        incidentId: String,
        status: String? = null,
        details: String? = null,
        photoPath: String? = null,
        photoUrl: String? = null,
        videoPath: String? = null,
        videoUrl: String? = null,
        clearVideoPath: Boolean = false,
        recordingStartTime: String? = null,
        recordingEndTime: String? = null,
        recordingStatus: String? = null,
        notificationStatus: String? = null,
        gpsLocation: String? = null,
    ) {
        if (incidentId.isBlank()) return
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        val updated = _eventsFlow.value.map { item ->
            if (item.incidentId.isNotBlank() && item.incidentId == incidentId) {
                val nextTagText = status ?: item.tagText
                val nextTagType = when (nextTagText.lowercase()) {
                    "emergency" -> EventTagType.EMERGENCY
                    "dismissed" -> EventTagType.DISMISSED
                    else -> EventTagType.RESOLVED
                }
                item.copy(
                    tagText = nextTagText,
                    tagType = nextTagType,
                    isRedDot = nextTagType == EventTagType.EMERGENCY,
                    subtitle = details ?: item.subtitle,
                    photoPath = photoPath ?: item.photoPath,
                    photoUrl = photoUrl ?: item.photoUrl,
                    videoPath = if (clearVideoPath) null else (videoPath ?: item.videoPath),
                    videoUrl = videoUrl ?: item.videoUrl,
                    recordingStartTime = recordingStartTime ?: item.recordingStartTime,
                    recordingEndTime = recordingEndTime ?: item.recordingEndTime,
                    recordingStatus = recordingStatus ?: item.recordingStatus,
                    notificationStatus = notificationStatus ?: item.notificationStatus,
                    gpsLocation = gpsLocation ?: item.gpsLocation,
                )
            } else {
                item
            }
        }
        _eventsFlow.value = updated
        persist(userEmail, updated)

        if (userEmail.isNotBlank()) {
            withContext(Dispatchers.IO) {
                try {
                    val json = JSONObject().apply {
                        put("email", userEmail)
                        put("action", "update_by_incident")
                        put("incident_id", incidentId)
                        if (!status.isNullOrBlank()) put("status", status)
                        if (!details.isNullOrBlank()) put("details", details)
                        if (!photoUrl.isNullOrBlank()) put("photo_url", photoUrl)
                        if (!videoUrl.isNullOrBlank()) put("video_url", videoUrl)
                        if (!recordingStartTime.isNullOrBlank()) put("recording_start_time", recordingStartTime)
                        if (!recordingEndTime.isNullOrBlank()) put("recording_end_time", recordingEndTime)
                        if (!recordingStatus.isNullOrBlank()) put("recording_status", recordingStatus)
                        if (!notificationStatus.isNullOrBlank()) put("notification_status", notificationStatus)
                        if (!gpsLocation.isNullOrBlank()) put("gps_location", gpsLocation)
                    }
                    postRawJson(json)
                } catch (_: Exception) {}
            }
        }
    }

    suspend fun editEvent(email: String, id: String, status: String, details: String, location: String = "Living room") {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        val tagType = when (status.lowercase()) {
            "emergency" -> EventTagType.EMERGENCY
            "dismissed" -> EventTagType.DISMISSED
            else -> EventTagType.RESOLVED
        }
        val isRed = (tagType == EventTagType.EMERGENCY)

        val updated = _eventsFlow.value.map {
            if (it.id == id) {
                it.copy(
                    tagText = status,
                    tagType = tagType,
                    subtitle = details,
                    title = "Event · $location",
                    roomName = location,
                    isRedDot = isRed,
                )
            } else it
        }
        _eventsFlow.value = updated
        persist(userEmail, updated)

        val edited = updated.find { it.id == id }
        if (edited != null) {
            postActionToBackend(userEmail, "edit", edited)
        }
    }

    suspend fun deleteEvent(email: String, id: String) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        val updated = _eventsFlow.value.filter { it.id != id }
        _eventsFlow.value = updated
        persist(userEmail, updated)
        postActionToBackend(userEmail, "delete", TimelineEvent(id, "", "", EventTagType.RESOLVED, "", ""))
    }

    suspend fun acknowledgeIncident(
        email: String,
        id: String,
        incidentId: String,
        acknowledgedBy: String = "Caregiver",
    ) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        val updated = _eventsFlow.value.map {
            if ((incidentId.isNotBlank() && it.incidentId == incidentId) || it.id == id) {
                it.copy(tagText = "Acknowledged", isRedDot = true)
            } else it
        }
        _eventsFlow.value = updated
        persist(userEmail, updated)

        if (userEmail.isNotBlank()) {
            withContext(Dispatchers.IO) {
                try {
                    val json = JSONObject().apply {
                        put("email", userEmail)
                        put("action", "acknowledge")
                        put("id", id)
                        put("incident_id", incidentId)
                        put("acknowledged_by", acknowledgedBy.ifBlank { "Caregiver" })
                    }
                    postRawJson(json)
                } catch (_: Exception) {}
            }
        }
    }

    suspend fun resolveIncident(
        email: String,
        id: String,
        incidentId: String,
        resolvedBy: String = "Caregiver",
        notes: String = "Incident confirmed resolved.",
    ) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        val updated = _eventsFlow.value.map {
            if ((incidentId.isNotBlank() && it.incidentId == incidentId) || it.id == id) {
                it.copy(
                    tagText = "Resolved",
                    tagType = EventTagType.RESOLVED,
                    isRedDot = false,
                    subtitle = if (notes.isNotBlank() && !it.subtitle.contains(notes)) "${it.subtitle} · $notes" else it.subtitle,
                )
            } else it
        }
        _eventsFlow.value = updated
        persist(userEmail, updated)

        if (userEmail.isNotBlank()) {
            withContext(Dispatchers.IO) {
                try {
                    val json = JSONObject().apply {
                        put("email", userEmail)
                        put("action", "resolve")
                        put("id", id)
                        put("incident_id", incidentId)
                        put("resolved_by", resolvedBy.ifBlank { "Caregiver" })
                        put("resolution_notes", notes)
                    }
                    postRawJson(json)
                } catch (_: Exception) {}
            }
        }
    }

    suspend fun dismissIncident(
        email: String,
        id: String,
        incidentId: String,
        notes: String = "Event dismissed by caregiver.",
    ) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        val updated = _eventsFlow.value.map {
            if ((incidentId.isNotBlank() && it.incidentId == incidentId) || it.id == id) {
                it.copy(tagText = "Dismissed", tagType = EventTagType.DISMISSED, isRedDot = false)
            } else it
        }
        _eventsFlow.value = updated
        persist(userEmail, updated)

        if (userEmail.isNotBlank()) {
            withContext(Dispatchers.IO) {
                try {
                    val json = JSONObject().apply {
                        put("email", userEmail)
                        put("action", "dismiss")
                        put("id", id)
                        put("incident_id", incidentId)
                        put("resolution_notes", notes)
                    }
                    postRawJson(json)
                } catch (_: Exception) {}
            }
        }
    }

    private suspend fun persist(email: String, list: List<TimelineEvent>) {
        if (sessionManager != null && email.isNotBlank()) {
            val jsonArray = JSONArray()
            list.forEach { item ->
                val obj = JSONObject().apply {
                    put("id", item.id)
                    put("incidentId", item.incidentId)
                    put("personName", item.personName)
                    put("roomName", item.roomName)
                    put("dateString", item.dateString)
                    put("tagText", item.tagText)
                    put("tagType", item.tagType.name)
                    put("title", item.title)
                    put("subtitle", item.subtitle)
                    put("isRedDot", item.isRedDot)
                    put("photoPath", item.photoPath ?: "")
                    put("photoUrl", item.photoUrl ?: "")
                    put("videoPath", item.videoPath ?: "")
                    put("videoUrl", item.videoUrl ?: "")
                    put("recordingStartTime", item.recordingStartTime)
                    put("recordingEndTime", item.recordingEndTime)
                    put("recordingStatus", item.recordingStatus)
                    put("detectionResult", item.detectionResult)
                    put("notificationStatus", item.notificationStatus)
                    put("gpsLocation", item.gpsLocation)
                }
                jsonArray.put(obj)
            }
            try {
                sessionManager.saveJsonData("fall_history_v2", email, jsonArray.toString())
            } catch (_: Exception) {}
        }
    }

    private fun parseEventsJson(json: String): List<TimelineEvent> {
        val list = mutableListOf<TimelineEvent>()
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val typeName = obj.optString("tagType", "RESOLVED")
                val type = try { EventTagType.valueOf(typeName) } catch (_: Exception) { EventTagType.RESOLVED }
                list.add(
                    TimelineEvent(
                        id = obj.optString("id", i.toString()),
                        dateString = obj.optString("dateString"),
                        tagText = obj.optString("tagText", "Resolved"),
                        tagType = type,
                        title = obj.optString("title"),
                        subtitle = obj.optString("subtitle"),
                        isRedDot = obj.optBoolean("isRedDot", false),
                        incidentId = obj.optString("incidentId", ""),
                        personName = obj.optString("personName", ""),
                        roomName = obj.optString("roomName", ""),
                        photoPath = obj.optString("photoPath", "").ifBlank { null },
                        photoUrl = obj.optString("photoUrl", "").ifBlank { null },
                        videoPath = obj.optString("videoPath", "").ifBlank { null },
                        videoUrl = obj.optString("videoUrl", "").ifBlank { null },
                        recordingStartTime = obj.optString("recordingStartTime", ""),
                        recordingEndTime = obj.optString("recordingEndTime", ""),
                        recordingStatus = obj.optString("recordingStatus", "UNAVAILABLE"),
                        detectionResult = obj.optString("detectionResult", ""),
                        notificationStatus = obj.optString("notificationStatus", ""),
                        gpsLocation = obj.optString("gpsLocation", ""),
                    )
                )
            }
        } catch (_: Exception) {}
        return list
    }

    private fun resolveMediaUrl(base: String, raw: String): String? {
        if (raw.isBlank()) return null
        val trimmed = raw.trim()
        val cleanBase = base.trimEnd('/')
        return when {
            trimmed.contains("/uploads/") -> {
                val rel = trimmed.substring(trimmed.indexOf("/uploads/"))
                "$cleanBase$rel"
            }
            trimmed.startsWith("/") -> "$cleanBase$trimmed"
            trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            else -> "$cleanBase/$trimmed"
        }
    }

    private suspend fun fetchFromBackend(email: String) {
        val actorEmail = sessionManager?.getSession()?.actorEmail.orEmpty()
        withContext(Dispatchers.IO) {
            val encoded = try { URLEncoder.encode(email, "UTF-8") } catch (_: Exception) { email }
            val encActor = try { URLEncoder.encode(actorEmail, "UTF-8") } catch (_: Exception) { actorEmail }
            val qs = if (encActor.isNotBlank()) "email=$encoded&actor_email=$encActor" else "email=$encoded"
            val localByIncident = _eventsFlow.value
                .filter { it.incidentId.isNotBlank() }
                .associateBy { it.incidentId }

            for (base in BackendConfig.resolveBaseUrls()) {
                try {
                    val req = Request.Builder()
                        .url("$base/fall/fall_history.php?$qs")
                        .addHeader("ngrok-skip-browser-warning", "true")
                        .addHeader("Cache-Control", "no-cache")
                        .get()
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val safe = BackendConfig.parseSafeJsonResponse(resp)
                        val obj = safe.json
                        if (obj != null && safe.isHttpSuccess) {
                            BackendConfig.markUrlWorking(base)
                            if (obj.optBoolean("success", false)) {
                                val records = obj.optJSONArray("records") ?: JSONArray()
                                val list = mutableListOf<TimelineEvent>()
                                for (i in 0 until records.length()) {
                                    val r = records.getJSONObject(i)
                                    val status = r.optString("status", "Resolved")
                                    val tagType = when (status.lowercase()) {
                                        "emergency" -> EventTagType.EMERGENCY
                                        "dismissed" -> EventTagType.DISMISSED
                                        else -> EventTagType.RESOLVED
                                    }
                                    val incId = r.optString("incident_id", "")
                                    val localMatch = if (incId.isNotBlank()) localByIncident[incId] else null
                                    val locName = r.optString("location", "Home")
                                    val relPhoto = r.optString("photo_url", "")
                                    val relVideo = r.optString("video_url", "")
                                    val fullPhotoUrl = resolveMediaUrl(base, relPhoto)
                                    val rawVideoUrl = resolveMediaUrl(base, relVideo)
                                    val verifiedRemoteVideo = rawVideoUrl?.takeIf {
                                        incId.isNotBlank() && FallEvidenceManager.verifyVideoBelongsToIncident(incId, it).isValid
                                    }
                                    val verifiedLocalVideo = localMatch?.videoPath?.takeIf {
                                        incId.isNotBlank() && FallEvidenceManager.verifyVideoBelongsToIncident(incId, it).isValid
                                    }
                                    val verifiedLocalRemoteUrl = localMatch?.videoUrl?.takeIf {
                                        incId.isNotBlank() && FallEvidenceManager.verifyVideoBelongsToIncident(incId, it).isValid
                                    }

                                    list.add(
                                        TimelineEvent(
                                            id = r.optString("id", i.toString()),
                                            dateString = r.optString("event_time"),
                                            tagText = status,
                                            tagType = tagType,
                                            title = "Possible fall · $locName",
                                            subtitle = r.optString("details"),
                                            isRedDot = r.optBoolean("is_red_dot", false),
                                            incidentId = incId,
                                            personName = r.optString("person_name", ""),
                                            roomName = locName,
                                            photoPath = localMatch?.photoPath,
                                            photoUrl = fullPhotoUrl ?: localMatch?.photoUrl,
                                            videoPath = verifiedLocalVideo,
                                            videoUrl = verifiedRemoteVideo ?: verifiedLocalRemoteUrl,
                                            recordingStartTime = r.optString("recording_start_time", "").ifBlank { localMatch?.recordingStartTime.orEmpty() },
                                            recordingEndTime = r.optString("recording_end_time", "").ifBlank { localMatch?.recordingEndTime.orEmpty() },
                                            recordingStatus = r.optString("recording_status", "").ifBlank {
                                                localMatch?.recordingStatus ?: if (verifiedLocalVideo != null || verifiedRemoteVideo != null) "COMPLETED" else "UNAVAILABLE"
                                            },
                                            detectionResult = r.optString("detection_result", ""),
                                            notificationStatus = r.optString("notification_status", ""),
                                            gpsLocation = r.optString("gps_location", ""),
                                        )
                                    )
                                }
                                _eventsFlow.value = list
                                lastFetchedAtMs = System.currentTimeMillis()
                                persist(email, list)
                                return@withContext
                            }
                            lastFetchedAtMs = System.currentTimeMillis()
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
        }
    }

    private suspend fun postActionToBackend(email: String, action: String, event: TimelineEvent) {
        val actorEmail = sessionManager?.getSession()?.actorEmail.orEmpty()
        withContext(Dispatchers.IO) {
            try {
                val json = JSONObject().apply {
                    put("email", email)
                    if (actorEmail.isNotBlank()) put("actor_email", actorEmail)
                    put("action", action)
                    put("id", event.id)
                    put("incident_id", event.incidentId)
                    put("person_name", event.personName)
                    put("event_time", event.dateString)
                    put("location", event.roomName.ifBlank { event.title.replace("Possible fall · ", "").replace("Event · ", "") })
                    put("status", event.tagText)
                    put("details", event.subtitle)
                    put("photo_url", event.photoUrl ?: "")
                    put("video_url", event.videoUrl ?: "")
                    put("recording_start_time", event.recordingStartTime)
                    put("recording_end_time", event.recordingEndTime)
                    put("recording_status", event.recordingStatus)
                    put("detection_result", event.detectionResult)
                    put("notification_status", event.notificationStatus)
                    put("gps_location", event.gpsLocation)
                    put("is_red_dot", if (event.isRedDot) 1 else 0)
                }
                postRawJson(json)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
        }
    }

    private fun postRawJson(json: JSONObject) {
        val actorEmail = sessionManager?.getSession()?.actorEmail.orEmpty()
        if (actorEmail.isNotBlank() && !json.has("actor_email")) {
            try { json.put("actor_email", actorEmail) } catch (_: Exception) {}
        }
        val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        for (base in BackendConfig.getPreferredBaseUrls()) {
            try {
                val req = Request.Builder()
                    .url("$base/fall/fall_action.php")
                    .addHeader("ngrok-skip-browser-warning", "true")
                    .post(body)
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        BackendConfig.markUrlWorking(base)
                        return
                    } else {
                        BackendConfig.markUrlFailed(base)
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                BackendConfig.markUrlFailed(base, e)
            }
        }
    }
}
