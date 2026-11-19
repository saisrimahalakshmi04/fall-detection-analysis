package com.example.simats.ui.vitals

import com.example.simats.data.repository.VitalSignsData
import com.example.simats.data.repository.VitalsTimeframe
import com.example.simats.ui.dashboard.DashboardTab

data class VitalsUiState(
    val vitalSignsData: VitalSignsData = VitalSignsData(),
    val selectedTimeframe: VitalsTimeframe = VitalsTimeframe.LIVE,
    val selectedTab: DashboardTab = DashboardTab.HOME,
)
