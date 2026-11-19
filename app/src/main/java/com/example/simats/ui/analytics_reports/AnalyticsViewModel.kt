package com.example.simats.ui.analytics_reports

import androidx.lifecycle.ViewModel
import com.example.simats.data.repository.AnalyticsRepository
import com.example.simats.data.repository.AnalyticsTimeframe
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class AnalyticsViewModel(
    repository: AnalyticsRepository = AnalyticsRepository(),
) : ViewModel() {

    private val data = repository.getAnalyticsData()

    private val _uiState = MutableStateFlow(
        AnalyticsUiState(
            analyticsData = data,
        ),
    )
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()

    fun onTimeframeSelected(timeframe: AnalyticsTimeframe) {
        _uiState.update { it.copy(selectedTimeframe = timeframe) }
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
