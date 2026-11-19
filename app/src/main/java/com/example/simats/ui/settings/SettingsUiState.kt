package com.example.simats.ui.settings

import com.example.simats.data.repository.SettingsData
import com.example.simats.ui.dashboard.DashboardTab

data class SettingsUiState(
    val settingsData: SettingsData = SettingsData(),
    val isFallAlertsEnabled: Boolean = true,
    val isLocationSharingEnabled: Boolean = true,
    val selectedTab: DashboardTab = DashboardTab.PROFILE,
)
