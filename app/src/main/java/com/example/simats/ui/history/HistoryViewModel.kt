package com.example.simats.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.EmergencyRepository
import com.example.simats.data.repository.EventTagType
import com.example.simats.data.repository.FallEvidenceManager
import com.example.simats.data.repository.HistoryFilter
import com.example.simats.data.repository.HistoryRepository
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.TimelineEvent
import com.example.simats.ui.auth.LoggedInUser
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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

    fun refreshData() {
        val email = ProfileRepository.getCurrentProfile().email
        viewModelScope.launch {
            repository.loadHistory(email)
        }
    }

    fun onFilterSelected(filter: HistoryFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun logNewEvent(location: String, status: String, details: String) {
        val email = ProfileRepository.getCurrentProfile().email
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
                )
            )
        }
    }

    fun editEvent(id: String, status: String, details: String, location: String) {
        val email = ProfileRepository.getCurrentProfile().email
        viewModelScope.launch {
            repository.editEvent(email, id, status, details, location)
        }
    }

    fun acknowledgeEvent(id: String, incidentId: String, ackBy: String = "") {
        val email = ProfileRepository.getCurrentProfile().email
        val caregiverName = ackBy.ifBlank { LoggedInUser.name.ifBlank { ProfileRepository.getCurrentProfile().fullName.ifBlank { "Caregiver" } } }
        viewModelScope.launch {
            repository.acknowledgeIncident(email, id, incidentId, caregiverName)
        }
    }

    fun resolveEvent(id: String, incidentId: String, notes: String = "Incident confirmed resolved.") {
        val email = ProfileRepository.getCurrentProfile().email
        val caregiverName = LoggedInUser.name.ifBlank { ProfileRepository.getCurrentProfile().fullName.ifBlank { "Caregiver" } }
        viewModelScope.launch {
            repository.resolveIncident(email, id, incidentId, caregiverName, notes)
        }
    }

    fun dismissEvent(id: String, incidentId: String, notes: String = "Dismissed by caregiver.") {
        val email = ProfileRepository.getCurrentProfile().email
        viewModelScope.launch {
            repository.dismissIncident(email, id, incidentId, notes)
        }
    }

    fun deleteEvent(id: String) {
        val email = ProfileRepository.getCurrentProfile().email
        viewModelScope.launch {
            repository.deleteEvent(email, id)
        }
    }
}
