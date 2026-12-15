package com.example.simats.ui.reports

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.DashboardRepository
import com.example.simats.data.repository.HealthReadingsRepository
import com.example.simats.data.repository.HistoryRepository
import com.example.simats.data.repository.MedicationRepository
import com.example.simats.data.repository.ReportTabType
import com.example.simats.data.repository.ReportsRepository
import com.example.simats.data.repository.SessionManager
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    init {
        viewModelScope.launch {
            DashboardRepository.healthSummaryFlow.collect { refreshUi() }
        }
        viewModelScope.launch {
            HealthReadingsRepository.readingsFlow.collect { refreshUi() }
        }
        viewModelScope.launch {
            HistoryRepository.eventsFlow.collect { refreshUi() }
        }
        viewModelScope.launch {
            MedicationRepository.medicationsFlow.collect { refreshUi() }
        }
        refreshRemote()
    }

    fun refreshRemote() {
        val session = SessionManager.getInstance()?.getSession() ?: return
        val target = session.effectivePatientEmail
        if (target.isBlank()) return
        viewModelScope.launch {
            DashboardRepository(SessionManager.getInstance()).loadSavedVitals(target, forceRefresh = true)
            HealthReadingsRepository(SessionManager.getInstance()).loadReadings(target, session.actorEmail)
            HistoryRepository(SessionManager.getInstance()).loadHistory(target)
            MedicationRepository(SessionManager.getInstance()).loadMedications(target)
            refreshUi()
        }
    }

    private fun refreshUi() {
        val tab = _uiState.value.selectedReportTab
        _uiState.update { it.copy(reportsData = repository.getCareReportsData(tab)) }
    }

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

    fun getExportText(): String = repository.generateExportText(_uiState.value.selectedReportTab)

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun exportAndSharePdf(context: Context, saveToDownloads: Boolean = false) {
        val tab = _uiState.value.selectedReportTab
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingPdf = true, statusMessage = null) }
            val result = withContext(Dispatchers.IO) {
                repository.generatePdfReport(context, tab, saveToDownloads)
            }
            result.onSuccess { pdfFile ->
                _uiState.update {
                    it.copy(
                        isGeneratingPdf = false,
                        statusMessage = if (saveToDownloads) {
                            "Saved ${pdfFile.name} to Downloads."
                        } else {
                            "PDF generated: ${pdfFile.name}"
                        },
                    )
                }
                if (!saveToDownloads) {
                    try {
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            pdfFile,
                        )
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, "Safe Fall - ${tab.name} Care Report")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share PDF Health Report"))
                    } catch (e: Exception) {
                        _uiState.update { it.copy(statusMessage = "PDF saved (${pdfFile.name}), unable to open share sheet: ${e.message}") }
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isGeneratingPdf = false,
                        statusMessage = "PDF generation failed: ${err.message ?: "error"}",
                    )
                }
            }
        }
    }
}
