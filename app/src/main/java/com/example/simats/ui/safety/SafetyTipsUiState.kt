package com.example.simats.ui.safety

import com.example.simats.data.repository.SafetyGuideData
import com.example.simats.ui.dashboard.DashboardTab

data class SafetyTipsUiState(
    val safetyData: SafetyGuideData = SafetyGuideData(),
    val selectedTab: DashboardTab = DashboardTab.HOME,
)
