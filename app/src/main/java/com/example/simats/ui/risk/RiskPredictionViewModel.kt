package com.example.simats.ui.risk

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.DashboardRepository
import com.example.simats.data.repository.HealthReadingsRepository
import com.example.simats.data.repository.HistoryRepository
import com.example.simats.data.repository.RiskPredictionRepository
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RiskPredictionViewModel(
    private val repository: RiskPredictionRepository = RiskPredictionRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        RiskPredictionUiState(riskData = repository.getRiskPredictionData()),
    )
    val uiState: StateFlow<RiskPredictionUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            HistoryRepository.eventsFlow.collect {
                _uiState.update { it.copy(riskData = repository.getRiskPredictionData()) }
            }
        }
        viewModelScope.launch {
            HealthReadingsRepository.latestReadingFlow.collect {
                _uiState.update { it.copy(riskData = repository.getRiskPredictionData()) }
            }
        }
        viewModelScope.launch {
            DashboardRepository.healthSummaryFlow.collect {
                _uiState.update { it.copy(riskData = repository.getRiskPredictionData()) }
            }
        }
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
