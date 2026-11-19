package com.example.simats.ui.vitals

import androidx.lifecycle.ViewModel
import com.example.simats.data.repository.VitalsRepository
import com.example.simats.data.repository.VitalsTimeframe
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class VitalsViewModel(
    repository: VitalsRepository = VitalsRepository(),
) : ViewModel() {

    private val data = repository.getVitalSignsData()

    private val _uiState = MutableStateFlow(
        VitalsUiState(
            vitalSignsData = data,
        ),
    )
    val uiState: StateFlow<VitalsUiState> = _uiState.asStateFlow()

    fun onTimeframeSelected(timeframe: VitalsTimeframe) {
        _uiState.update { it.copy(selectedTimeframe = timeframe) }
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
