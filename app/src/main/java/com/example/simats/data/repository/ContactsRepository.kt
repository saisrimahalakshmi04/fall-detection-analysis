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
import java.util.Locale

data class CareContact(
    val id: String,
    val initials: String,
    val name: String,
    val relation: String,
    val countryCode: String = "+91",
    val phoneNumber: String = "",
    val fullPhone: String = "",
    val tagText: String = "Backup",
    val isPrimary: Boolean = false,
    val shareLocation: Boolean = true,
)

data class SosAlertRecord(
    val id: String,
    val userName: String,
    val message: String,
    val locationText: String,
    val totalContacts: Int,
    val deliveredCount: Int,
    val failedCount: Int,
    val deliveryStatus: String, // DELIVERED, PARTIAL, NOT_CONFIGURED, FAILED
    val providerSummary: String,
    val createdAt: String,
)

data class ContactDeliveryStatus(
    val contactId: String,
    val contactName: String,
    val contactPhone: String,
    val channel: String, // SMS, FCM, NONE
    val status: String,  // DELIVERED, FAILED, NOT_CONFIGURED, NETWORK_ERROR
    val providerResponse: String = "",
)

data class SosDispatchResult(
    val success: Boolean,
    val deliveryStatus: String, // DELIVERED, PARTIAL, NOT_CONFIGURED, FAILED, COOLDOWN, NO_CONTACTS, NETWORK_ERROR
    val message: String,
    val sosAlertId: String = "",
    val deliveredCount: Int = 0,
    val totalContacts: Int = 0,
    val cooldownRemainingSeconds: Int = 0,
    val timestamp: String = "",
    val locationText: String = "",
    val deliveries: List<ContactDeliveryStatus> = emptyList(),
)

data class ContactsData(
    val categoryText: String = "EMERGENCY CONTACTS",
    val title: String = "Your care circle",
    val description: String = "People notified when you press SOS. Saved securely to your account.",
    val contacts: List<CareContact> = emptyList(),
    val sosHistory: List<SosAlertRecord> = emptyList(),
    val disclaimerText: String = "SOS alerts depend on network availability and configured backend SMS/FCM providers. In a life-threatening emergency, always call local emergency services directly.",
)

class ContactsRepository(
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) {
    private val client get() = BackendConfig.httpClient

    companion object {
        const val SOS_COOLDOWN_MS = 30_000L
        private const val CACHE_TTL_MS = 10_000L

        private val _contactsFlow = MutableStateFlow<List<CareContact>>(emptyList())
        val contactsFlow: StateFlow<List<CareContact>> = _contactsFlow.asStateFlow()

        private val _sosHistoryFlow = MutableStateFlow<List<SosAlertRecord>>(emptyList())
        val sosHistoryFlow: StateFlow<List<SosAlertRecord>> = _sosHistoryFlow.asStateFlow()

        private val _latestSosDispatchFlow = MutableStateFlow<SosDispatchResult?>(null)
        val latestSosDispatchFlow: StateFlow<SosDispatchResult?> = _latestSosDispatchFlow.asStateFlow()

        @Volatile
        private var lastSosTriggerEpochMs: Long = 0L

        @Volatile
        private var loadedUserEmail: String = ""

        @Volatile
        private var lastContactsFetchMs: Long = 0L

        @Volatile
        private var lastHistoryFetchMs: Long = 0L

        fun getCurrentContacts(): List<CareContact> = _contactsFlow.value

        fun getRemainingCooldownSeconds(): Int {
            val elapsed = System.currentTimeMillis() - lastSosTriggerEpochMs
            if (elapsed < 0 || elapsed >= SOS_COOLDOWN_MS) return 0
            return ((SOS_COOLDOWN_MS - elapsed + 999L) / 1000L).toInt()
        }

        fun clearInMemoryCache() {
            loadedUserEmail = ""
            lastContactsFetchMs = 0L
            lastHistoryFetchMs = 0L
            lastSosTriggerEpochMs = 0L
            _contactsFlow.value = emptyList()
            _sosHistoryFlow.value = emptyList()
            _latestSosDispatchFlow.value = null
        }

        fun buildInitials(name: String): String {
            val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            return when {
                parts.isEmpty() -> "?"
                parts.size == 1 -> parts[0].take(2).uppercase(Locale.ENGLISH)
                else -> (parts.first().take(1) + parts.last().take(1)).uppercase(Locale.ENGLISH)
            }
        }
    }

    fun getContactsData(): ContactsData {
        return ContactsData(
            contacts = _contactsFlow.value,
            sosHistory = _sosHistoryFlow.value,
        )
    }

    suspend fun loadContacts(email: String, forceRefresh: Boolean = false): Result<List<CareContact>> = withContext(Dispatchers.IO) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        if (userEmail.isBlank()) return@withContext Result.success(emptyList())

        val isSameUser = loadedUserEmail.equals(userEmail, ignoreCase = true)
        if (!isSameUser) {
            _contactsFlow.value = emptyList()
            _sosHistoryFlow.value = emptyList()
            lastContactsFetchMs = 0L
            lastHistoryFetchMs = 0L
            loadedUserEmail = userEmail
        } else if (!forceRefresh && (System.currentTimeMillis() - lastContactsFetchMs) < CACHE_TTL_MS) {
            return@withContext Result.success(_contactsFlow.value)
        }

        // 1. Load local DataStore cache immediately for this account
        if (sessionManager != null) {
            val cachedContacts = sessionManager.loadJsonData("emergency_contacts_v1", userEmail)
            if (!cachedContacts.isNullOrBlank()) {
                _contactsFlow.value = parseContactsJson(cachedContacts)
            }
            val cachedHistory = sessionManager.loadJsonData("sos_history_v1", userEmail)
            if (!cachedHistory.isNullOrBlank()) {
                _sosHistoryFlow.value = parseSosHistoryJson(cachedHistory)
            }
        }

        // 2. Fetch authoritative list from PHP/MySQL backend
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
                    .url("$base/sos/contacts_fetch.php?$qs")
                    .addHeader("ngrok-skip-browser-warning", "true")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val safe = BackendConfig.parseSafeJsonResponse(resp)
                    val obj = safe.json
                    if (obj != null && safe.isHttpSuccess) {
                        if (obj.optBoolean("success", false)) {
                            BackendConfig.markUrlWorking(base)
                            val arr = obj.optJSONArray("contacts") ?: JSONArray()
                            val parsed = parseContactsJson(arr.toString())
                            _contactsFlow.value = parsed
                            lastContactsFetchMs = System.currentTimeMillis()
                            persistContactsLocal(userEmail, parsed)
                            return@withContext Result.success(parsed)
                        } else {
                            BackendConfig.markUrlWorking(base)
                            lastError = obj.optString("message", "Failed to load contacts.")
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
        Result.failure(IllegalStateException(lastError ?: "Could not connect to server."))
    }

    suspend fun loadSosHistory(email: String, forceRefresh: Boolean = false): Result<List<SosAlertRecord>> = withContext(Dispatchers.IO) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        if (userEmail.isBlank()) return@withContext Result.success(emptyList())

        if (!forceRefresh && loadedUserEmail.equals(userEmail, ignoreCase = true) &&
            (System.currentTimeMillis() - lastHistoryFetchMs) < CACHE_TTL_MS
        ) {
            return@withContext Result.success(_sosHistoryFlow.value)
        }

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
                    .url("$base/sos/sos_history.php?$qs")
                    .addHeader("ngrok-skip-browser-warning", "true")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val safe = BackendConfig.parseSafeJsonResponse(resp)
                    val obj = safe.json
                    if (obj != null && safe.isHttpSuccess) {
                        if (obj.optBoolean("success", false)) {
                            BackendConfig.markUrlWorking(base)
                            val arr = obj.optJSONArray("sos_history") ?: JSONArray()
                            val parsed = parseSosHistoryJson(arr.toString())
                            _sosHistoryFlow.value = parsed
                            lastHistoryFetchMs = System.currentTimeMillis()
                            persistHistoryLocal(userEmail, parsed)
                            return@withContext Result.success(parsed)
                        } else {
                            BackendConfig.markUrlWorking(base)
                            lastError = obj.optString("message", "Failed to load SOS history.")
                        }
                    } else if (obj == null) {
                        BackendConfig.markUrlFailed(base)
                        lastError = safe.errorMessage
                    } else {
                        lastError = safe.errorMessage
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                BackendConfig.markUrlFailed(base, e)
                lastError = e.message ?: "Network error"
            }
        }
        Result.failure(IllegalStateException(lastError ?: "Could not load SOS history."))
    }

    suspend fun addContact(
        email: String,
        contactName: String,
        countryCode: String,
        phoneNumber: String,
        relationship: String,
        isPrimary: Boolean,
        shareLocation: Boolean = true,
    ): Result<String> {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        if (userEmail.isBlank()) return Result.failure(IllegalStateException("Please sign in first."))

        val payload = JSONObject().apply {
            put("email", userEmail)
            put("contact_name", contactName.trim())
            put("country_code", countryCode.trim())
            put("phone_number", phoneNumber.trim())
            put("relationship", relationship.trim())
            put("is_primary", if (isPrimary) 1 else 0)
            put("share_location", if (shareLocation) 1 else 0)
        }

        val respResult = postJsonToEndpoint("/sos/contacts_add.php", payload)
        return respResult.fold(
            onSuccess = { obj ->
                if (obj.optBoolean("success", false)) {
                    loadContacts(userEmail, forceRefresh = true)
                    Result.success(obj.optString("message", "Emergency contact saved."))
                } else {
                    Result.failure(IllegalStateException(obj.optString("message", "Could not save contact.")))
                }
            },
            onFailure = { err -> Result.failure(err) },
        )
    }

    suspend fun updateContact(
        email: String,
        id: String,
        contactName: String,
        countryCode: String,
        phoneNumber: String,
        relationship: String,
        isPrimary: Boolean,
        shareLocation: Boolean = true,
    ): Result<String> {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        if (userEmail.isBlank()) return Result.failure(IllegalStateException("Please sign in first."))

        val payload = JSONObject().apply {
            put("id", id.toIntOrNull() ?: 0)
            put("email", userEmail)
            put("contact_name", contactName.trim())
            put("country_code", countryCode.trim())
            put("phone_number", phoneNumber.trim())
            put("relationship", relationship.trim())
            put("is_primary", if (isPrimary) 1 else 0)
            put("share_location", if (shareLocation) 1 else 0)
        }

        val respResult = postJsonToEndpoint("/sos/contacts_update.php", payload)
        return respResult.fold(
            onSuccess = { obj ->
                if (obj.optBoolean("success", false)) {
                    loadContacts(userEmail, forceRefresh = true)
                    Result.success(obj.optString("message", "Emergency contact updated."))
                } else {
                    Result.failure(IllegalStateException(obj.optString("message", "Could not update contact.")))
                }
            },
            onFailure = { err -> Result.failure(err) },
        )
    }

    suspend fun deleteContact(email: String, id: String): Result<String> {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        if (userEmail.isBlank()) return Result.failure(IllegalStateException("Please sign in first."))

        val payload = JSONObject().apply {
            put("id", id.toIntOrNull() ?: 0)
            put("email", userEmail)
        }

        val respResult = postJsonToEndpoint("/sos/contacts_delete.php", payload)
        return respResult.fold(
            onSuccess = { obj ->
                if (obj.optBoolean("success", false)) {
                    loadContacts(userEmail, forceRefresh = true)
                    Result.success(obj.optString("message", "Emergency contact deleted."))
                } else {
                    Result.failure(IllegalStateException(obj.optString("message", "Could not delete contact.")))
                }
            },
            onFailure = { err -> Result.failure(err) },
        )
    }

    suspend fun sendSosAlert(
        email: String,
        userName: String,
        message: String = "Emergency SOS triggered! I need immediate assistance.",
        location: DeviceLocation? = null,
    ): SosDispatchResult {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        if (userEmail.isBlank()) {
            return SosDispatchResult(
                success = false,
                deliveryStatus = "INVALID_REQUEST",
                message = "Unable to send SOS: No logged-in user found.",
            )
        }

        // Client-side cooldown guard to prevent accidental rapid duplicate presses
        val remaining = getRemainingCooldownSeconds()
        if (remaining > 0) {
            return SosDispatchResult(
                success = false,
                deliveryStatus = "COOLDOWN",
                cooldownRemainingSeconds = remaining,
                message = "Please wait $remaining seconds before sending another SOS alert.",
            )
        }

        val actorEmail = sessionManager?.getSession()?.actorEmail.orEmpty()
        val payload = JSONObject().apply {
            put("email", userEmail)
            if (actorEmail.isNotBlank()) put("actor_email", actorEmail)
            put("user_name", userName.ifBlank { userEmail })
            put("message", message)
            if (location != null) {
                put("latitude", location.latitude)
                put("longitude", location.longitude)
                put("location_text", location.displayText)
            } else {
                put("location_text", "Location unavailable (permission denied or GPS off)")
            }
        }

        val respResult = postJsonToEndpoint("/sos/send_sos.php", payload)
        return respResult.fold(
            onSuccess = { obj ->
                val status = obj.optString("delivery_status", "FAILED")
                val success = obj.optBoolean("success", false)
                val delivered = obj.optInt("delivered_count", 0)
                val total = obj.optInt("total_contacts", 0)
                val msg = obj.optString("message", "SOS request completed.")
                val cd = obj.optInt("cooldown_remaining", 0)
                val ts = obj.optString("timestamp", "")
                val loc = obj.optString("location_text", "")
                val alertId = obj.optString("sos_alert_id", "")

                val deliveriesList = mutableListOf<ContactDeliveryStatus>()
                val delArr = obj.optJSONArray("deliveries")
                if (delArr != null) {
                    for (i in 0 until delArr.length()) {
                        val d = delArr.getJSONObject(i)
                        deliveriesList.add(
                            ContactDeliveryStatus(
                                contactId = d.optString("contact_id"),
                                contactName = d.optString("contact_name"),
                                contactPhone = d.optString("contact_phone"),
                                channel = d.optString("channel", "NONE"),
                                status = d.optString("status", "FAILED"),
                                providerResponse = d.optString("provider_response", ""),
                            )
                        )
                    }
                }

                if (status != "NO_CONTACTS" && status != "INVALID_REQUEST" && status != "COOLDOWN") {
                    lastSosTriggerEpochMs = System.currentTimeMillis()
                    loadSosHistory(userEmail, forceRefresh = true)
                }

                val dispatchResult = SosDispatchResult(
                    success = success,
                    deliveryStatus = status,
                    message = msg,
                    sosAlertId = alertId,
                    deliveredCount = delivered,
                    totalContacts = total,
                    cooldownRemainingSeconds = cd,
                    timestamp = ts,
                    locationText = loc,
                    deliveries = deliveriesList,
                )
                if (status != "COOLDOWN") {
                    _latestSosDispatchFlow.value = dispatchResult
                }
                dispatchResult
            },
            onFailure = { err ->
                val failResult = SosDispatchResult(
                    success = false,
                    deliveryStatus = "NETWORK_ERROR",
                    message = "Alert could not be sent: Unable to reach the server (${err.message ?: "network error"}). Please check your connection or call emergency services directly.",
                )
                _latestSosDispatchFlow.value = failResult
                failResult
            },
        )
    }

    private suspend fun postJsonToEndpoint(path: String, payload: JSONObject): Result<JSONObject> {
        return withContext(Dispatchers.IO) {
            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            var lastError: String? = null
            for (base in BackendConfig.resolveBaseUrls()) {
                try {
                    val req = Request.Builder()
                        .url("$base$path")
                        .addHeader("ngrok-skip-browser-warning", "true")
                        .post(body)
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val safe = BackendConfig.parseSafeJsonResponse(resp)
                        val obj = safe.json
                        if (obj != null && safe.isHttpSuccess) {
                            BackendConfig.markUrlWorking(base)
                            return@withContext Result.success(obj)
                        } else if (obj == null) {
                            BackendConfig.markUrlFailed(base)
                            lastError = safe.errorMessage
                        } else {
                            BackendConfig.markUrlWorking(base)
                            lastError = safe.errorMessage.ifBlank { "Server returned HTTP ${resp.code}" }
                        }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    BackendConfig.markUrlFailed(base, e)
                    lastError = e.message ?: "Connection failed"
                }
            }
            Result.failure(IllegalStateException(lastError ?: "Could not reach backend server."))
        }
    }

    private suspend fun persistContactsLocal(email: String, contacts: List<CareContact>) {
        if (sessionManager == null || email.isBlank()) return
        try {
            val arr = JSONArray()
            contacts.forEach { c ->
                arr.put(
                    JSONObject().apply {
                        put("id", c.id)
                        put("contact_name", c.name)
                        put("country_code", c.countryCode)
                        put("phone_number", c.phoneNumber)
                        put("full_phone", c.fullPhone)
                        put("relationship", c.relation)
                        put("is_primary", c.isPrimary)
                        put("share_location", c.shareLocation)
                    }
                )
            }
            sessionManager.saveJsonData("emergency_contacts_v1", email, arr.toString())
        } catch (_: Exception) {}
    }

    private suspend fun persistHistoryLocal(email: String, history: List<SosAlertRecord>) {
        if (sessionManager == null || email.isBlank()) return
        try {
            val arr = JSONArray()
            history.forEach { h ->
                arr.put(
                    JSONObject().apply {
                        put("id", h.id)
                        put("user_name", h.userName)
                        put("message", h.message)
                        put("location_text", h.locationText)
                        put("total_contacts", h.totalContacts)
                        put("delivered_count", h.deliveredCount)
                        put("failed_count", h.failedCount)
                        put("delivery_status", h.deliveryStatus)
                        put("provider_summary", h.providerSummary)
                        put("created_at", h.createdAt)
                    }
                )
            }
            sessionManager.saveJsonData("sos_history_v1", email, arr.toString())
        } catch (_: Exception) {}
    }

    private fun parseContactsJson(json: String): List<CareContact> {
        val list = mutableListOf<CareContact>()
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val name = obj.optString("contact_name")
                val cc = obj.optString("country_code", "+91")
                val num = obj.optString("phone_number")
                val full = obj.optString("full_phone", "$cc $num").trim()
                val isPrim = obj.optBoolean("is_primary", false)
                val shareLoc = obj.optBoolean("share_location", true)
                list.add(
                    CareContact(
                        id = obj.optString("id"),
                        initials = buildInitials(name),
                        name = name,
                        relation = obj.optString("relationship", "Family"),
                        countryCode = cc,
                        phoneNumber = num,
                        fullPhone = full,
                        tagText = if (isPrim) "Primary" else "Backup",
                        isPrimary = isPrim,
                        shareLocation = shareLoc,
                    )
                )
            }
        } catch (_: Exception) {}
        return list
    }

    private fun parseSosHistoryJson(json: String): List<SosAlertRecord> {
        val list = mutableListOf<SosAlertRecord>()
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    SosAlertRecord(
                        id = obj.optString("id"),
                        userName = obj.optString("user_name"),
                        message = obj.optString("message"),
                        locationText = obj.optString("location_text", "Location unavailable"),
                        totalContacts = obj.optInt("total_contacts", 0),
                        deliveredCount = obj.optInt("delivered_count", 0),
                        failedCount = obj.optInt("failed_count", 0),
                        deliveryStatus = obj.optString("delivery_status", "FAILED"),
                        providerSummary = obj.optString("provider_summary", ""),
                        createdAt = obj.optString("created_at", ""),
                    )
                )
            }
        } catch (_: Exception) {}
        return list
    }
}
