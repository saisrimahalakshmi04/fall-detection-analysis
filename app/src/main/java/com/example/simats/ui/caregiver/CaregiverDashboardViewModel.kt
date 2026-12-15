package com.example.simats.ui.caregiver

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.CareLinkRepository
import com.example.simats.data.repository.CaregiverDashboardRepository
import com.example.simats.data.repository.CaregiverSummary
import com.example.simats.data.repository.CctvRepository
import com.example.simats.data.repository.ContactsRepository
import com.example.simats.data.repository.DashboardRepository
import com.example.simats.data.repository.HealthReadingsRepository
import com.example.simats.data.repository.HistoryRepository
import com.example.simats.data.repository.LinkedPatientSummary
import com.example.simats.data.repository.MedicationRepository
import com.example.simats.data.repository.NotificationsRepository
import com.example.simats.data.repository.PatientLocationSyncRepository
import com.example.simats.data.repository.SessionManager
import com.example.simats.data.safezone.SafeZoneRepository
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CaregiverDashboardViewModel(
    private val repository: CaregiverDashboardRepository = CaregiverDashboardRepository(),
    private val careLinkRepository: CareLinkRepository = CareLinkRepository(),
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CaregiverDashboardUiState(
            caregiverSummary = CaregiverSummary(),
            linkedPatients = CareLinkRepository.linkedPatientsFlow.value,
            selectedPatient = CareLinkRepository.selectedPatientFlow.value,
        ),
    )
    val uiState: StateFlow<CaregiverDashboardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { CareLinkRepository.linkedPatientsFlow.collect { rebuild() } }
        viewModelScope.launch { CareLinkRepository.selectedPatientFlow.collect { rebuild() } }
        viewModelScope.launch { DashboardRepository.healthSummaryFlow.collect { rebuild() } }
        viewModelScope.launch { HealthReadingsRepository.readingsFlow.collect { rebuild() } }
        viewModelScope.launch { PatientLocationSyncRepository.latestRemoteLocationFlow.collect { rebuild() } }
        viewModelScope.launch { SafeZoneRepository.dashboardStateFlow.collect { rebuild() } }
        viewModelScope.launch { HistoryRepository.eventsFlow.collect { rebuild() } }
        viewModelScope.launch { MedicationRepository.medicationsFlow.collect { rebuild() } }
        viewModelScope.launch { MedicationRepository.doseLogsFlow.collect { rebuild() } }
        viewModelScope.launch { NotificationsRepository.notificationsFlow.collect { rebuild() } }
        viewModelScope.launch { CctvRepository.camerasFlow.collect { rebuild() } }
        refreshAll()
    }

    private fun rebuild() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    caregiverSummary = repository.getCaregiverSummary(),
                    linkedPatients = CareLinkRepository.linkedPatientsFlow.value,
                    selectedPatient = CareLinkRepository.selectedPatientFlow.value,
                )
            }
        }
    }

    fun refreshAll() {
        viewModelScope.launch {
            val session = sessionManager?.getSession() ?: return@launch
            val caregiverEmail = session.userEmail
            if (caregiverEmail.isBlank()) return@launch

            _uiState.update { it.copy(isLoading = true) }
            careLinkRepository.loadConnections(caregiverEmail)
            NotificationsRepository(sessionManager).loadNotifications(caregiverEmail, forceRefresh = true)

            val patientEmail = CareLinkRepository.selectedPatientFlow.value?.email
                ?.ifBlank { session.linkedPatientEmail }
                ?: session.linkedPatientEmail

            if (patientEmail.isNotBlank()) {
                DashboardRepository(sessionManager).loadSavedVitals(patientEmail, forceRefresh = true)
                HealthReadingsRepository(sessionManager).loadReadings(patientEmail, caregiverEmail)
                PatientLocationSyncRepository().fetchPatientLocations(patientEmail, caregiverEmail, limit = 10)
                SafeZoneRepository(sessionManager).loadSafeZoneData(patientEmail, forceRefresh = true)
                HistoryRepository(sessionManager).loadHistory(patientEmail, forceRefresh = true)
                MedicationRepository(sessionManager).loadMedications(patientEmail, forceRefresh = true)
                ContactsRepository(sessionManager).loadContacts(patientEmail, forceRefresh = true)
                CctvRepository(sessionManager).loadCameras(patientEmail, forceRefresh = true)
            }
            rebuild()
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    fun selectPatient(patient: LinkedPatientSummary) {
        viewModelScope.launch {
            careLinkRepository.selectActivePatient(patient)
            refreshAll()
        }
    }

    fun openLinkDialog() {
        _uiState.update { it.copy(showLinkDialog = true, linkError = null) }
    }

    fun dismissLinkDialog() {
        _uiState.update { it.copy(showLinkDialog = false, linkError = null) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    fun linkPatient(identifier: String, relationship: String) {
        if (identifier.isBlank()) {
            _uiState.update { it.copy(linkError = "Enter Patient ID (e.g. SF-1001), email, or phone number.") }
            return
        }
        val caregiverEmail = sessionManager?.getSession()?.userEmail.orEmpty()
        if (caregiverEmail.isBlank()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLinking = true, linkError = null) }
            val result = careLinkRepository.linkPatient(caregiverEmail, identifier, relationship)
            if (result.success) {
                _uiState.update {
                    it.copy(
                        isLinking = false,
                        showLinkDialog = false,
                        feedbackMessage = result.message,
                    )
                }
                refreshAll()
            } else {
                _uiState.update {
                    it.copy(
                        isLinking = false,
                        linkError = result.message,
                    )
                }
            }
        }
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
