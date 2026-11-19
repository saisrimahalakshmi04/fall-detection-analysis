package com.example.simats.ui.analysis

import androidx.lifecycle.ViewModel
import com.example.simats.data.repository.AnalysisRepository
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class AiAnalysisViewModel(
    repository: AnalysisRepository = AnalysisRepository(),
) : ViewModel() {

    private val data = repository.getAnalysisData()

    private val _uiState = MutableStateFlow(
        AiAnalysisUiState(
            analysisData = data,
        ),
    )
    val uiState: StateFlow<AiAnalysisUiState> = _uiState.asStateFlow()

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
