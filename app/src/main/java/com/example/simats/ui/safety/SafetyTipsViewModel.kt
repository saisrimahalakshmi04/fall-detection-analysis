package com.example.simats.ui.safety

import androidx.lifecycle.ViewModel
import com.example.simats.data.repository.SafetyRepository
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class SafetyTipsViewModel(
    repository: SafetyRepository = SafetyRepository(),
) : ViewModel() {

    private val data = repository.getSafetyGuideData()

    private val _uiState = MutableStateFlow(
        SafetyTipsUiState(
            safetyData = data,
        ),
    )
    val uiState: StateFlow<SafetyTipsUiState> = _uiState.asStateFlow()

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
