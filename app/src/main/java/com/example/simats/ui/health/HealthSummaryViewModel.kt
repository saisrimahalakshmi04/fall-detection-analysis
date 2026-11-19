package com.example.simats.ui.health

import androidx.lifecycle.ViewModel
import com.example.simats.data.repository.HealthSummaryRepository
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class HealthSummaryViewModel(
    repository: HealthSummaryRepository = HealthSummaryRepository(),
) : ViewModel() {

    private val data = repository.getPatientHealthData()

    private val _uiState = MutableStateFlow(
        HealthSummaryUiState(
            healthData = data,
        ),
    )
    val uiState: StateFlow<HealthSummaryUiState> = _uiState.asStateFlow()

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
