package com.example.simats.ui.help_support

import com.example.simats.data.repository.HelpSupportData
import com.example.simats.ui.dashboard.DashboardTab

data class HelpSupportUiState(
    val helpData: HelpSupportData = HelpSupportData(),
    val searchQuery: String = "",
    val selectedTab: DashboardTab = DashboardTab.PROFILE,
)
