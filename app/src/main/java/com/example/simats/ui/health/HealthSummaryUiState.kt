package com.example.simats.ui.health

import com.example.simats.data.repository.PatientHealthData
import com.example.simats.ui.dashboard.DashboardTab

data class HealthSummaryUiState(
    val healthData: PatientHealthData = PatientHealthData(),
    val selectedTab: DashboardTab = DashboardTab.HOME,
)
