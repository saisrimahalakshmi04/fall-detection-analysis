package com.example.simats.ui.reports

import com.example.simats.data.repository.CareReportsData
import com.example.simats.data.repository.ReportTabType
import com.example.simats.ui.dashboard.DashboardTab

data class ReportsUiState(
    val reportsData: CareReportsData = CareReportsData(),
    val selectedReportTab: ReportTabType = ReportTabType.WEEKLY,
    val selectedTab: DashboardTab = DashboardTab.REPORTS,
    val isGeneratingPdf: Boolean = false,
    val statusMessage: String? = null,
)
