package com.example.simats.ui.caregiver

import com.example.simats.data.repository.CaregiverSummary
import com.example.simats.ui.dashboard.DashboardTab

data class CaregiverDashboardUiState(
    val caregiverSummary: CaregiverSummary = CaregiverSummary(),
    val selectedTab: DashboardTab = DashboardTab.HOME,
)
