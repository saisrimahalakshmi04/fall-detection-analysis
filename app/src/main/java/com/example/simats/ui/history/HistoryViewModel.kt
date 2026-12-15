package com.example.simats.ui.history

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.BackendConfig
import com.example.simats.data.repository.EmergencyRepository
import com.example.simats.data.repository.EventTagType
import com.example.simats.data.repository.FallEvidenceManager
import com.example.simats.data.repository.HistoryFilter
import com.example.simats.data.repository.HistoryRepository
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.SessionManager
import com.example.simats.data.repository.TimelineEvent
import com.example.simats.ui.auth.LoggedInUser
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistoryViewModel(
    private val repository: HistoryRepository = HistoryRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        HistoryUiState(
            historyData = repository.getFallHistoryData(),
        ),
    )
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            HistoryRepository.eventsFlow.collect {
                _uiState.update { it.copy(historyData = repository.getFallHistoryData()) }
            }
        }
        refreshData()
    }

    private fun resolveTargetEmail(): String {
        val sessionEmail = SessionManager.getInstance()?.getSession()?.effectivePatientEmail.orEmpty().trim()
        return sessionEmail.ifBlank { ProfileRepository.getCurrentProfile().email.trim() }
    }

    fun refreshData() {
        val email = resolveTargetEmail()
        if (email.isBlank()) return
        viewModelScope.launch {
            repository.loadHistory(email, forceRefresh = true)
        }
    }

    fun onFilterSelected(filter: HistoryFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun onDateFilterSelected(dateFilter: HistoryDateFilter) {
        _uiState.update { it.copy(selectedDateFilter = dateFilter) }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun clearDownloadStatus() {
        _uiState.update { it.copy(downloadStatusMessage = null) }
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun logNewEvent(location: String, status: String, details: String) {
        val email = resolveTargetEmail()
        val timeStr = try {
            val pattern = "d MMM · h:mm a".replace("j", "h").replace("J", "H")
            SimpleDateFormat(pattern, Locale.ENGLISH).format(Date())
        } catch (_: Exception) {
            "Just now"
        }
        val incidentId = FallEvidenceManager.generateIncidentId()
        val tagType = when (status.lowercase()) {
            "emergency" -> EventTagType.EMERGENCY
            "dismissed" -> EventTagType.DISMISSED
            else -> EventTagType.RESOLVED
        }
        viewModelScope.launch {
            repository.addEvent(
                email = email,
                event = TimelineEvent(
                    id = incidentId,
                    dateString = "Today · $timeStr",
                    tagText = status,
                    tagType = tagType,
                    title = "Possible fall · $location",
                    subtitle = details,
                    isRedDot = (tagType == EventTagType.EMERGENCY),
                    incidentId = incidentId,
                    personName = EmergencyRepository.resolveActualPersonName(),
                    roomName = location,
                    recordingStatus = "UNAVAILABLE",
                ),
            )
        }
    }

    fun editEvent(id: String, status: String, details: String, location: String) {
        val email = resolveTargetEmail()
        viewModelScope.launch {
            repository.editEvent(email, id, status, details, location)
        }
    }

    fun acknowledgeEvent(id: String, incidentId: String, ackBy: String = "") {
        val email = resolveTargetEmail()
        val caregiverName = ackBy.ifBlank {
            LoggedInUser.name.ifBlank { ProfileRepository.getCurrentProfile().fullName.ifBlank { "Caregiver" } }
        }
        viewModelScope.launch {
            repository.acknowledgeIncident(email, id, incidentId, caregiverName)
        }
    }

    fun resolveEvent(id: String, incidentId: String, notes: String = "Incident confirmed resolved.") {
        val email = resolveTargetEmail()
        val caregiverName = LoggedInUser.name.ifBlank {
            ProfileRepository.getCurrentProfile().fullName.ifBlank { "Caregiver" }
        }
        viewModelScope.launch {
            repository.resolveIncident(email, id, incidentId, caregiverName, notes)
        }
    }

    fun dismissEvent(id: String, incidentId: String, notes: String = "Dismissed by caregiver.") {
        val email = resolveTargetEmail()
        viewModelScope.launch {
            repository.dismissIncident(email, id, incidentId, notes)
        }
    }

    fun deleteEvent(id: String) {
        val email = resolveTargetEmail()
        viewModelScope.launch {
            repository.deleteEvent(email, id)
        }
    }

    fun downloadVideoToDownloads(context: Context, videoPathOrUrl: String, incidentId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isDownloadingVideo = true, downloadStatusMessage = null) }
            val resultMsg = withContext(Dispatchers.IO) {
                try {
                    val fileName = "SafeFall_${incidentId.ifBlank { System.currentTimeMillis().toString() }}.mp4"
                    val isRemote = videoPathOrUrl.startsWith("http", ignoreCase = true)

                    val tempBytesOrFile: File? = if (isRemote) {
                        val req = Request.Builder()
                            .url(videoPathOrUrl)
                            .addHeader("ngrok-skip-browser-warning", "true")
                            .get()
                            .build()
                        val cacheOut = File(context.cacheDir, fileName)
                        BackendConfig.uncachedHttpClient.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) {
                                return@withContext "Download failed (${resp.code})."
                            }
                            resp.body?.byteStream()?.use { input ->
                                FileOutputStream(cacheOut).use { output ->
                                    input.copyTo(output)
                                }
                            } ?: return@withContext "Empty video response."
                        }
                        cacheOut
                    } else {
                        val f = File(videoPathOrUrl)
                        if (f.exists()) f else return@withContext "Video file no longer exists on device."
                    }

                    if (tempBytesOrFile == null || !tempBytesOrFile.exists()) {
                        return@withContext "Video unavailable."
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val values = ContentValues().apply {
                            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                            put(MediaStore.Downloads.MIME_TYPE, "video/mp4")
                            put(MediaStore.Downloads.IS_PENDING, 1)
                        }
                        val resolver = context.contentResolver
                        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                            ?: return@withContext "Could not create download entry."
                        resolver.openOutputStream(uri)?.use { out ->
                            tempBytesOrFile.inputStream().use { inp -> inp.copyTo(out) }
                        }
                        values.clear()
                        values.put(MediaStore.Downloads.IS_PENDING, 0)
                        resolver.update(uri, values, null, null)
                    } else {
                        @Suppress("DEPRECATION")
                        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                        dir.mkdirs()
                        val dest = File(dir, fileName)
                        tempBytesOrFile.copyTo(dest, overwrite = true)
                    }
                    "Saved $fileName to Downloads"
                } catch (e: Exception) {
                    "Download failed: ${e.message ?: "error"}"
                }
            }
            _uiState.update { it.copy(isDownloadingVideo = false, downloadStatusMessage = resultMsg) }
        }
    }
}
