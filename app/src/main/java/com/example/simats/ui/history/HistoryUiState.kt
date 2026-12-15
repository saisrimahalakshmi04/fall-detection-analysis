package com.example.simats.ui.history

import com.example.simats.data.repository.FallHistoryData
import com.example.simats.data.repository.HistoryFilter
import com.example.simats.ui.dashboard.DashboardTab

enum class HistoryDateFilter(val label: String) {
    ALL("All dates"),
    TODAY("Today"),
    WITH_VIDEO("With video"),
}

data class HistoryUiState(
    val historyData: FallHistoryData = FallHistoryData(),
    val selectedFilter: HistoryFilter = HistoryFilter.ALL_EVENTS,
    val selectedDateFilter: HistoryDateFilter = HistoryDateFilter.ALL,
    val searchQuery: String = "",
    val selectedTab: DashboardTab = DashboardTab.HISTORY,
    val downloadStatusMessage: String? = null,
    val isDownloadingVideo: Boolean = false,
)
