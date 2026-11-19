package com.example.simats.ui.history

import com.example.simats.data.repository.FallHistoryData
import com.example.simats.data.repository.HistoryFilter
import com.example.simats.ui.dashboard.DashboardTab

data class HistoryUiState(
    val historyData: FallHistoryData = FallHistoryData(),
    val selectedFilter: HistoryFilter = HistoryFilter.ALL_EVENTS,
    val selectedTab: DashboardTab = DashboardTab.HISTORY,
)
