package com.example.simats.ui.medication

import com.example.simats.data.repository.HistoryRangeFilter
import com.example.simats.data.repository.HistoryStatusFilter
import com.example.simats.data.repository.MedicationDoseLog
import com.example.simats.data.repository.MedicationItem
import com.example.simats.data.repository.MedicationRepository
import com.example.simats.data.repository.MedicationRoutineData
import com.example.simats.ui.dashboard.DashboardTab

data class MedicationUiState(
    val selectedDateIso: String = MedicationRepository.todayIsoDate(),
    val weekStartIso: String = MedicationRepository.mondayOfWeekFor(MedicationRepository.todayIsoDate()),
    val medicationData: MedicationRoutineData = MedicationRoutineData(),
    val globalRemindersEnabled: Boolean = true,
    val editingMedication: MedicationItem? = null,
    val historyRange: HistoryRangeFilter = HistoryRangeFilter.PAST_WEEK,
    val historyStatusFilter: HistoryStatusFilter = HistoryStatusFilter.ALL,
    val customStartDate: String = MedicationRepository.daysAgoIsoDate(14),
    val customEndDate: String = MedicationRepository.todayIsoDate(),
    val filteredHistory: List<MedicationDoseLog> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val selectedTab: DashboardTab = DashboardTab.HOME,
)
