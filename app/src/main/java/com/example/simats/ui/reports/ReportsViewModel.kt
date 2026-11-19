package com.example.simats.ui.reports

import androidx.lifecycle.ViewModel
import com.example.simats.data.repository.ReportTabType
import com.example.simats.data.repository.ReportsRepository
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class ReportsViewModel(
    private val repository: ReportsRepository = ReportsRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ReportsUiState(
            reportsData = repository.getCareReportsData(ReportTabType.WEEKLY),
            selectedReportTab = ReportTabType.WEEKLY,
        ),
    )
    val uiState: StateFlow<ReportsUiState> = _uiState.asStateFlow()

    fun onReportTabSelected(tab: ReportTabType) {
        _uiState.update {
            it.copy(
                selectedReportTab = tab,
                reportsData = repository.getCareReportsData(tab),
            )
        }
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun getExportText(): String {
        return repository.generateExportText(_uiState.value.selectedReportTab)
    }
}
