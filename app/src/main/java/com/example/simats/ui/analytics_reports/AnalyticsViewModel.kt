package com.example.simats.ui.analytics_reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.AnalyticsRepository
import com.example.simats.data.repository.AnalyticsTimeframe
import com.example.simats.data.repository.HistoryRepository
import com.example.simats.data.repository.SessionManager
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AnalyticsViewModel(
    private val repository: AnalyticsRepository = AnalyticsRepository(),
    private val historyRepository: HistoryRepository = HistoryRepository(),
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AnalyticsUiState(analyticsData = repository.getAnalyticsData()),
    )
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            HistoryRepository.eventsFlow.collect { events ->
                _uiState.update {
                    it.copy(analyticsData = repository.getAnalyticsData(events, it.selectedTimeframe))
                }
            }
        }
        val email = sessionManager?.getSession()?.effectivePatientEmail.orEmpty()
        if (email.isNotBlank()) {
            viewModelScope.launch {
                historyRepository.loadHistory(email)
            }
        }
    }

    fun onTimeframeSelected(timeframe: AnalyticsTimeframe) {
        _uiState.update {
            it.copy(
                selectedTimeframe = timeframe,
                analyticsData = repository.getAnalyticsData(HistoryRepository.eventsFlow.value, timeframe),
            )
        }
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
