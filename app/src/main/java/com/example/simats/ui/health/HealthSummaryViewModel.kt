package com.example.simats.ui.health

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.DashboardRepository
import com.example.simats.data.repository.HealthReadingsRepository
import com.example.simats.data.repository.HealthSummaryRepository
import com.example.simats.data.repository.MedicationRepository
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.SessionManager
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HealthSummaryViewModel(
    private val repository: HealthSummaryRepository = HealthSummaryRepository(),
    private val readingsRepository: HealthReadingsRepository = HealthReadingsRepository(),
    private val dashboardRepository: DashboardRepository = DashboardRepository(),
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        HealthSummaryUiState(healthData = repository.getPatientHealthData()),
    )
    val uiState: StateFlow<HealthSummaryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            HealthReadingsRepository.readingsFlow.collect {
                _uiState.update { it.copy(healthData = repository.getPatientHealthData()) }
            }
        }
        viewModelScope.launch {
            DashboardRepository.healthSummaryFlow.collect {
                _uiState.update { it.copy(healthData = repository.getPatientHealthData()) }
            }
        }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val session = sessionManager?.getSession() ?: return@launch
            val target = session.effectivePatientEmail
            if (target.isBlank()) return@launch

            ProfileRepository(sessionManager).loadProfile(target, session.actorEmail)
            dashboardRepository.loadSavedVitals(target, forceRefresh = true)
            readingsRepository.loadReadings(target, session.actorEmail)
            MedicationRepository(sessionManager).loadMedications(target)
            _uiState.update { it.copy(healthData = repository.getPatientHealthData()) }
        }
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
