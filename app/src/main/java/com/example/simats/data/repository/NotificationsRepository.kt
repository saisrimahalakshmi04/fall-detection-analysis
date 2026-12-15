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
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class NotificationFilter {
    ALL,
    ALERTS,
    CARE_UPDATES,
}

enum class NotificationTagType {
    EMERGENCY,
    DELIVERED,
    NEW_REPORT,
    SAFE,
}

enum class NotificationPriority {
    CRITICAL,
    WARNING,
    NORMAL,
}

data class NotificationItem(
    val id: String,
    val title: String,
    val description: String,
    val timeText: String,
    val tagText: String,
    val tagType: NotificationTagType,
    val priority: NotificationPriority = when (tagType) {
        NotificationTagType.EMERGENCY -> NotificationPriority.CRITICAL
        NotificationTagType.NEW_REPORT -> NotificationPriority.WARNING
        else -> NotificationPriority.NORMAL
    },
    val category: String = "GENERAL",
    val isRead: Boolean = false,
)

data class NotificationsData(
    val categoryText: String = "NOTIFICATIONS",
    val title: String = "Your latest updates",
    val dateHeader: String = "Today",
    val unreadCount: Int = 0,
    val notificationsList: List<NotificationItem> = emptyList(),
    val disclaimerText: String = "Notification preferences can be managed in Settings",
)

class NotificationsRepository(
    private val sessionManager: SessionManager? = SessionManager.getInstance()
) {
    private val client get() = BackendConfig.httpClient

    companion object {
        private const val CACHE_TTL_MS = 10_000L

        @Volatile
        private var loadedUserEmail: String = ""

        @Volatile
        private var lastFetchedAtMs: Long = 0L

        private val _notificationsFlow = MutableStateFlow<List<NotificationItem>>(emptyList())
        val notificationsFlow: StateFlow<List<NotificationItem>> = _notificationsFlow.asStateFlow()

        fun clearInMemoryCache() {
            loadedUserEmail = ""
            lastFetchedAtMs = 0L
            _notificationsFlow.value = emptyList()
        }
    }

    fun getNotificationsData(): NotificationsData {
        val list = _notificationsFlow.value
        val unread = list.count { !it.isRead }
        val dateH = try {
            val pattern = "EEEE, d MMMM".replace("j", "h").replace("J", "H")
            SimpleDateFormat(pattern, Locale.ENGLISH).format(Date())
        } catch (_: Exception) {
            "Today"
        }
        val userName = LoggedInUser.name.ifBlank {
            ProfileRepository.getCurrentProfile().fullName.ifBlank { "User" }
        }

        return NotificationsData(
            categoryText = "NOTIFICATIONS · ${userName.uppercase()}",
            title = "Your latest updates",
            dateHeader = dateH,
            unreadCount = unread,
            notificationsList = list,
            disclaimerText = "Notification preferences can be managed in Settings",
        )
    }

    suspend fun loadNotifications(email: String, forceRefresh: Boolean = false) = withContext(Dispatchers.IO) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }
        val isSameUser = loadedUserEmail.equals(userEmail, ignoreCase = true)
        if (!forceRefresh && isSameUser && userEmail.isNotBlank() && (System.currentTimeMillis() - lastFetchedAtMs) < CACHE_TTL_MS) {
            return@withContext
        }
        loadedUserEmail = userEmail
        if (sessionManager != null && userEmail.isNotBlank()) {
            val json = sessionManager.loadJsonData("notifications", userEmail)
            if (!json.isNullOrBlank()) {
                val parsed = parseNotificationsJson(json)
                if (parsed.isNotEmpty()) {
                    _notificationsFlow.value = parsed
                    val count = parsed.count { !it.isRead }
                    DashboardRepository(sessionManager).updateUnreadCount(count)
                }
            }
        }

        if (userEmail.isNotBlank()) {
            fetchFromBackend(userEmail)
        }
    }

    suspend fun markAsRead(email: String, id: String) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }
        val updated = _notificationsFlow.value.map {
            if (it.id == id) it.copy(isRead = true) else it
        }
        _notificationsFlow.value = updated
        persist(userEmail, updated)
        postActionToBackend(userEmail, "mark_read", id)
    }

    suspend fun markAllAsRead(email: String) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }
        val updated = _notificationsFlow.value.map { it.copy(isRead = true) }
        _notificationsFlow.value = updated
        persist(userEmail, updated)
        postActionToBackend(userEmail, "mark_all_read", "")
    }

    suspend fun addNotification(
        email: String,
        title: String,
        description: String,
        timeText: String,
        tagText: String,
        tagType: NotificationTagType,
    ) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }
        val newItem = NotificationItem(
            id = System.currentTimeMillis().toString(),
            title = title,
            description = description,
            timeText = timeText,
            tagText = tagText,
            tagType = tagType,
            isRead = false,
        )
        val updated = listOf(newItem) + _notificationsFlow.value
        _notificationsFlow.value = updated
        persist(userEmail, updated)
        postActionToBackend(userEmail, "add", newItem.id, title, description, timeText, tagText, tagType.name)
    }

    private suspend fun persist(email: String, list: List<NotificationItem>) {
        val unread = list.count { !it.isRead }
        if (sessionManager != null && email.isNotBlank()) {
            val jsonArray = JSONArray()
            list.forEach { item ->
                val obj = JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("description", item.description)
                    put("timeText", item.timeText)
                    put("tagText", item.tagText)
                    put("tagType", item.tagType.name)
                    put("isRead", item.isRead)
                }
                jsonArray.put(obj)
            }
            try {
                sessionManager.saveJsonData("notifications", email, jsonArray.toString())
                sessionManager.saveUnreadCount(email, unread)
            } catch (_: Exception) {}
        }
        DashboardRepository(sessionManager).updateUnreadCount(unread)
    }

    private fun parseNotificationsJson(json: String): List<NotificationItem> {
        val list = mutableListOf<NotificationItem>()
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val typeStr = obj.optString("tagType", "EMERGENCY")
                val type = try { NotificationTagType.valueOf(typeStr) } catch (_: Exception) { NotificationTagType.EMERGENCY }
                list.add(
                    NotificationItem(
                        id = obj.optString("id", i.toString()),
                        title = obj.optString("title"),
                        description = obj.optString("description"),
                        timeText = obj.optString("timeText"),
                        tagText = obj.optString("tagText"),
                        tagType = type,
                        isRead = obj.optBoolean("isRead", false),
                    )
                )
            }
        } catch (_: Exception) {}
        return list
    }

    private suspend fun fetchFromBackend(email: String) {
        val actorEmail = sessionManager?.getSession()?.actorEmail.orEmpty()
        withContext(Dispatchers.IO) {
            val encoded = try { java.net.URLEncoder.encode(email, "UTF-8") } catch (_: Exception) { email }
            val encActor = try { java.net.URLEncoder.encode(actorEmail, "UTF-8") } catch (_: Exception) { actorEmail }
            val qs = if (encActor.isNotBlank()) "email=$encoded&actor_email=$encActor" else "email=$encoded"
            for (base in BackendConfig.resolveBaseUrls()) {
                try {
                    val req = Request.Builder()
                        .url("$base/notifications/notifications_list.php?$qs")
                        .addHeader("ngrok-skip-browser-warning", "true")
                        .get()
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val safe = BackendConfig.parseSafeJsonResponse(resp)
                        val obj = safe.json
                        if (obj != null && safe.isHttpSuccess) {
                            BackendConfig.markUrlWorking(base)
                            if (obj.optBoolean("success", false)) {
                                val notifs = obj.optJSONArray("notifications")
                                val list = mutableListOf<NotificationItem>()
                                if (notifs != null) {
                                    for (i in 0 until notifs.length()) {
                                        val n = notifs.getJSONObject(i)
                                        val typeStr = n.optString("tag_type", "EMERGENCY")
                                        val type = try { NotificationTagType.valueOf(typeStr) } catch (_: Exception) { NotificationTagType.EMERGENCY }
                                        val prioStr = n.optString("priority", "")
                                        val priority = when (prioStr.uppercase()) {
                                            "CRITICAL" -> NotificationPriority.CRITICAL
                                            "WARNING" -> NotificationPriority.WARNING
                                            "NORMAL" -> NotificationPriority.NORMAL
                                            else -> if (type == NotificationTagType.EMERGENCY) NotificationPriority.CRITICAL else NotificationPriority.NORMAL
                                        }
                                        list.add(
                                            NotificationItem(
                                                id = n.optString("id", i.toString()),
                                                title = n.optString("title"),
                                                description = n.optString("description"),
                                                timeText = n.optString("time_text"),
                                                tagText = n.optString("tag_text"),
                                                tagType = type,
                                                priority = priority,
                                                category = n.optString("category", "GENERAL"),
                                                isRead = n.optBoolean("is_read", false),
                                            )
                                        )
                                    }
                                }
                                _notificationsFlow.value = list
                                persist(email, list)
                                lastFetchedAtMs = System.currentTimeMillis()
                                return@withContext
                            }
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

    private suspend fun postActionToBackend(
        email: String,
        action: String,
        id: String,
        title: String = "",
        description: String = "",
        timeText: String = "",
        tagText: String = "",
        tagType: String = "",
        priority: String = "",
        category: String = "",
    ) {
        val actorEmail = sessionManager?.getSession()?.actorEmail.orEmpty()
        withContext(Dispatchers.IO) {
            try {
                val json = JSONObject().apply {
                    put("email", email)
                    if (actorEmail.isNotBlank()) put("actor_email", actorEmail)
                    put("action", action)
                    put("id", id)
                    if (title.isNotBlank()) put("title", title)
                    if (description.isNotBlank()) put("description", description)
                    if (timeText.isNotBlank()) put("time_text", timeText)
                    if (tagText.isNotBlank()) put("tag_text", tagText)
                    if (tagType.isNotBlank()) put("tag_type", tagType)
                    if (priority.isNotBlank()) put("priority", priority)
                    if (category.isNotBlank()) put("category", category)
                }
                val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())

                for (base in BackendConfig.resolveBaseUrls()) {
                    try {
                        val req = Request.Builder()
                            .url("$base/notifications/notifications_action.php")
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
