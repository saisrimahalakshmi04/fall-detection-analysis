package com.example.simats.ui.caregiver

import androidx.lifecycle.ViewModel
import com.example.simats.data.repository.CaregiverDashboardRepository
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class CaregiverDashboardViewModel(
    repository: CaregiverDashboardRepository = CaregiverDashboardRepository(),
) : ViewModel() {

    private val summary = repository.getCaregiverSummary()

    private val _uiState = MutableStateFlow(
        CaregiverDashboardUiState(
            caregiverSummary = summary,
        ),
    )
    val uiState: StateFlow<CaregiverDashboardUiState> = _uiState.asStateFlow()

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
