package com.example.simats.ui.result

import com.example.simats.data.repository.DetectionResultData
import com.example.simats.ui.dashboard.DashboardTab

data class DetectionResultUiState(
    val resultData: DetectionResultData = DetectionResultData(),
    val isAlertDismissed: Boolean = false,
    val isHelpRequested: Boolean = false,
    val selectedTab: DashboardTab = DashboardTab.HOME,
)
