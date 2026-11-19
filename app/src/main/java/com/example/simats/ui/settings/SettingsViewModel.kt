package com.example.simats.ui.settings

import androidx.lifecycle.ViewModel
import com.example.simats.data.repository.SettingsRepository
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class SettingsViewModel(
    repository: SettingsRepository = SettingsRepository(),
) : ViewModel() {

    private val data = repository.getSettingsData()

    private val _uiState = MutableStateFlow(
        SettingsUiState(
            settingsData = data,
            isFallAlertsEnabled = data.isFallAlertsEnabled,
            isLocationSharingEnabled = data.isLocationSharingEnabled,
        ),
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    fun onFallAlertsToggled(enabled: Boolean) {
        _uiState.update { it.copy(isFallAlertsEnabled = enabled) }
    }

    fun onLocationSharingToggled(enabled: Boolean) {
        _uiState.update { it.copy(isLocationSharingEnabled = enabled) }
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
