package com.example.simats.ui.result

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.DashboardRepository
import com.example.simats.data.repository.DetectionResultRepository
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DetectionResultViewModel(
    private val repository: DetectionResultRepository = DetectionResultRepository(),
    private val dashboardRepository: DashboardRepository = DashboardRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        DetectionResultUiState(
            resultData = repository.getDetectionResultData(),
        ),
    )
    val uiState: StateFlow<DetectionResultUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            DetectionResultRepository.latestResultFlow.collect { latest ->
                _uiState.update { it.copy(resultData = latest) }
            }
        }
    }

    fun onNeedHelpClicked(onComplete: () -> Unit) {
        _uiState.update { it.copy(isHelpRequested = true) }
        onComplete()
    }

    fun onDismissAlertClicked(onComplete: () -> Unit) {
        val email = ProfileRepository.getCurrentProfile().email
        viewModelScope.launch {
            dashboardRepository.updateSafetyStatus(
                email = email,
                status = "Safe",
                headline = "All is well at home.",
                subtext = "Alert dismissed by user. Monitoring remains active.",
                isMonitoringActive = true,
            )
        }
        _uiState.update { it.copy(isAlertDismissed = true) }
        onComplete()
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
