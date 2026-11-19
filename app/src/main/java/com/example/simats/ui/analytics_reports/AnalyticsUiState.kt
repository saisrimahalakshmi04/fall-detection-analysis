package com.example.simats.ui.analytics_reports

import com.example.simats.data.repository.AnalyticsTimeframe
import com.example.simats.data.repository.DetectionAnalyticsData
import com.example.simats.ui.dashboard.DashboardTab

data class AnalyticsUiState(
    val analyticsData: DetectionAnalyticsData = DetectionAnalyticsData(),
    val selectedTimeframe: AnalyticsTimeframe = AnalyticsTimeframe.WEEK,
    val selectedTab: DashboardTab = DashboardTab.REPORTS,
)
