package com.example.simats.ui.risk

import com.example.simats.data.repository.RiskPredictionData
import com.example.simats.ui.dashboard.DashboardTab

data class RiskPredictionUiState(
    val riskData: RiskPredictionData = RiskPredictionData(),
    val selectedTab: DashboardTab = DashboardTab.HOME,
)
