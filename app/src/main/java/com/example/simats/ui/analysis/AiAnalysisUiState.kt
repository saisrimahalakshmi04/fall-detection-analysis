package com.example.simats.ui.analysis

import com.example.simats.data.repository.AnalysisData
import com.example.simats.ui.dashboard.DashboardTab

data class AiAnalysisUiState(
    val analysisData: AnalysisData = AnalysisData(),
    val selectedTab: DashboardTab = DashboardTab.HOME,
)
