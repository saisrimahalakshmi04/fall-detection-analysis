package com.example.simats.ui.risk

import androidx.lifecycle.ViewModel
import com.example.simats.data.repository.RiskPredictionRepository
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class RiskPredictionViewModel(
    repository: RiskPredictionRepository = RiskPredictionRepository(),
) : ViewModel() {

    private val data = repository.getRiskPredictionData()

    private val _uiState = MutableStateFlow(
        RiskPredictionUiState(
            riskData = data,
        ),
    )
    val uiState: StateFlow<RiskPredictionUiState> = _uiState.asStateFlow()

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
