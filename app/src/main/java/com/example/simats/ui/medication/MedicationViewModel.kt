package com.example.simats.ui.medication

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.DoseStatus
import com.example.simats.data.repository.HistoryRangeFilter
import com.example.simats.data.repository.HistoryStatusFilter
import com.example.simats.data.repository.MedicationItem
import com.example.simats.data.repository.MedicationRepository
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.ReminderFrequency
import com.example.simats.data.repository.SessionManager
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MedicationViewModel(
    private val repository: MedicationRepository = MedicationRepository(),
) : ViewModel() {

    private val initialDate = MedicationRepository.todayIsoDate()
    private val initialWeekStart = MedicationRepository.mondayOfWeekFor(initialDate)

    private val _uiState = MutableStateFlow(
        MedicationUiState(
            selectedDateIso = initialDate,
            weekStartIso = initialWeekStart,
            medicationData = repository.getMedicationData(initialDate, initialWeekStart),
            globalRemindersEnabled = MedicationRepository.globalRemindersEnabledFlow.value,
            filteredHistory = repository.getFilteredHistory(
                HistoryRangeFilter.PAST_WEEK,
                HistoryStatusFilter.ALL,
                MedicationRepository.daysAgoIsoDate(14),
                initialDate,
            ),
        ),
    )
    val uiState: StateFlow<MedicationUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                MedicationRepository.medicationsFlow,
                MedicationRepository.doseLogsFlow,
                MedicationRepository.globalRemindersEnabledFlow,
            ) { _, _, remindersOn -> remindersOn }
                .collect { remindersOn ->
                    recomputeDerivedState(remindersEnabled = remindersOn)
                }
        }
        refreshData()
    }

    private fun currentEmail(): String {
        val sessionEmail = SessionManager.getInstance()?.getSession()?.effectivePatientEmail.orEmpty().trim()
        return sessionEmail.ifBlank { ProfileRepository.getCurrentProfile().email.trim() }
    }

    private fun recomputeDerivedState(
        selectedDateIso: String = _uiState.value.selectedDateIso,
        weekStartIso: String = _uiState.value.weekStartIso,
        remindersEnabled: Boolean = _uiState.value.globalRemindersEnabled,
        historyRange: HistoryRangeFilter = _uiState.value.historyRange,
        historyStatusFilter: HistoryStatusFilter = _uiState.value.historyStatusFilter,
        customStart: String = _uiState.value.customStartDate,
        customEnd: String = _uiState.value.customEndDate,
    ) {
        val data = repository.getMedicationData(selectedDateIso, weekStartIso)
        val history = repository.getFilteredHistory(
            range = historyRange,
            statusFilter = historyStatusFilter,
            customStartDate = customStart,
            customEndDate = customEnd,
        )
        _uiState.update {
            it.copy(
                selectedDateIso = selectedDateIso,
                weekStartIso = weekStartIso,
                medicationData = data,
                globalRemindersEnabled = remindersEnabled,
                historyRange = historyRange,
                historyStatusFilter = historyStatusFilter,
                customStartDate = customStart,
                customEndDate = customEnd,
                filteredHistory = history,
            )
        }
    }

    fun refreshData() {
        val email = currentEmail()
        if (email.isBlank()) {
            recomputeDerivedState()
            return
        }
        viewModelScope.launch {
            val hasCached = _uiState.value.medicationData.allMedications.isNotEmpty() ||
                _uiState.value.medicationData.scheduledDoses.isNotEmpty()
            _uiState.update { it.copy(isLoading = !hasCached, errorMessage = null) }
            try {
                repository.loadMedications(email)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _uiState.update { it.copy(errorMessage = "Could not sync medications: ${e.message}") }
            } finally {
                recomputeDerivedState()
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    // --- Calendar Navigation ---

    fun selectDate(isoDate: String) {
        val weekStart = MedicationRepository.mondayOfWeekFor(isoDate)
        recomputeDerivedState(selectedDateIso = isoDate, weekStartIso = weekStart)
    }

    fun goToPreviousWeek() {
        val newSelected = MedicationRepository.shiftIsoDate(_uiState.value.selectedDateIso, -7)
        val newWeekStart = MedicationRepository.mondayOfWeekFor(newSelected)
        recomputeDerivedState(selectedDateIso = newSelected, weekStartIso = newWeekStart)
    }

    fun goToNextWeek() {
        val newSelected = MedicationRepository.shiftIsoDate(_uiState.value.selectedDateIso, 7)
        val newWeekStart = MedicationRepository.mondayOfWeekFor(newSelected)
        recomputeDerivedState(selectedDateIso = newSelected, weekStartIso = newWeekStart)
    }

    fun goToPreviousMonth() {
        val newSelected = MedicationRepository.shiftIsoMonth(_uiState.value.selectedDateIso, -1)
        val newWeekStart = MedicationRepository.mondayOfWeekFor(newSelected)
        recomputeDerivedState(selectedDateIso = newSelected, weekStartIso = newWeekStart)
    }

    fun goToNextMonth() {
        val newSelected = MedicationRepository.shiftIsoMonth(_uiState.value.selectedDateIso, 1)
        val newWeekStart = MedicationRepository.mondayOfWeekFor(newSelected)
        recomputeDerivedState(selectedDateIso = newSelected, weekStartIso = newWeekStart)
    }

    fun goToToday() {
        val today = MedicationRepository.todayIsoDate()
        val weekStart = MedicationRepository.mondayOfWeekFor(today)
        recomputeDerivedState(selectedDateIso = today, weekStartIso = weekStart)
    }

    // --- Add / Edit / Delete Medication ---

    fun startAddMedication() {
        _uiState.update { it.copy(editingMedication = null, errorMessage = null, successMessage = null) }
    }

    fun startEditMedication(medication: MedicationItem) {
        _uiState.update { it.copy(editingMedication = medication, errorMessage = null, successMessage = null) }
    }

    fun saveNewMedication(
        name: String,
        dosage: String,
        tabletCount: String,
        instructions: String,
        time: String,
        startDate: String,
        endDate: String,
        frequency: ReminderFrequency,
        selectedDays: Set<Int>,
        notes: String,
        reminderEnabled: Boolean,
        onSuccess: () -> Unit,
    ) {
        val validationError = validateMedicationForm(name, dosage, tabletCount, time, startDate, endDate, frequency, selectedDays)
        if (validationError != null) {
            _uiState.update { it.copy(errorMessage = validationError) }
            return
        }

        val email = currentEmail()
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            val result = repository.addMedication(
                email = email,
                name = name,
                dosage = dosage,
                tabletCount = tabletCount,
                instructions = instructions,
                time = time,
                startDate = startDate,
                endDate = endDate,
                frequency = frequency,
                selectedDays = selectedDays,
                notes = notes,
                reminderEnabled = reminderEnabled,
            )
            _uiState.update {
                it.copy(
                    isSaving = false,
                    successMessage = if (result.isSuccess) "Medication added successfully." else null,
                    errorMessage = result.exceptionOrNull()?.message,
                )
            }
            if (result.isSuccess) {
                recomputeDerivedState()
                onSuccess()
            }
        }
    }

    fun updateExistingMedication(
        id: String,
        name: String,
        dosage: String,
        tabletCount: String,
        instructions: String,
        time: String,
        startDate: String,
        endDate: String,
        frequency: ReminderFrequency,
        selectedDays: Set<Int>,
        notes: String,
        reminderEnabled: Boolean,
        onSuccess: () -> Unit,
    ) {
        val validationError = validateMedicationForm(name, dosage, tabletCount, time, startDate, endDate, frequency, selectedDays)
        if (validationError != null) {
            _uiState.update { it.copy(errorMessage = validationError) }
            return
        }

        val email = currentEmail()
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            val result = repository.editMedication(
                email = email,
                id = id,
                name = name,
                dosage = dosage,
                tabletCount = tabletCount,
                instructions = instructions,
                time = time,
                startDate = startDate,
                endDate = endDate,
                frequency = frequency,
                selectedDays = selectedDays,
                notes = notes,
                reminderEnabled = reminderEnabled,
            )
            _uiState.update {
                it.copy(
                    isSaving = false,
                    editingMedication = null,
                    successMessage = if (result.isSuccess) "Medication updated. Past records preserved." else null,
                    errorMessage = result.exceptionOrNull()?.message,
                )
            }
            if (result.isSuccess) {
                recomputeDerivedState()
                onSuccess()
            }
        }
    }

    fun deleteMedication(id: String, onSuccess: () -> Unit) {
        val email = currentEmail()
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            repository.deleteMedication(email, id)
            _uiState.update {
                it.copy(
                    isSaving = false,
                    editingMedication = null,
                    successMessage = "Medication deleted. Past history preserved.",
                )
            }
            recomputeDerivedState()
            onSuccess()
        }
    }

    private fun validateMedicationForm(
        name: String,
        dosage: String,
        tabletCount: String,
        time: String,
        startDate: String,
        endDate: String,
        frequency: ReminderFrequency,
        selectedDays: Set<Int>,
    ): String? {
        if (name.trim().isEmpty()) return "Please enter the medication name."
        if (dosage.trim().isEmpty()) return "Please enter the dosage (e.g. 5 mg or 1000 IU)."
        if (tabletCount.trim().isEmpty()) return "Please specify the number of tablets."
        if (time.trim().isEmpty()) return "Please select a medication time."
        if (startDate.trim().isEmpty()) return "Please select a start date."
        if (endDate.isNotBlank() && endDate < startDate) {
            return "End date cannot be earlier than start date."
        }
        if (frequency != ReminderFrequency.DAILY && selectedDays.isEmpty()) {
            return "Please select at least one day for reminders."
        }
        return null
    }

    // --- Dose Status Management ---

    fun updateDoseStatus(medicationId: String, dateIso: String, status: DoseStatus) {
        val email = currentEmail()
        viewModelScope.launch {
            repository.setDoseStatus(email, medicationId, dateIso, status)
            val msg = when (status) {
                DoseStatus.TAKEN -> "Marked as taken."
                DoseStatus.SKIPPED -> "Marked as skipped."
                DoseStatus.MISSED -> "Marked as missed."
                DoseStatus.PENDING -> "Status undone."
            }
            _uiState.update { it.copy(successMessage = msg) }
            recomputeDerivedState()
        }
    }

    fun toggleTaken(medicationId: String) {
        val email = currentEmail()
        val dateIso = _uiState.value.selectedDateIso
        viewModelScope.launch {
            repository.toggleTaken(email, medicationId, dateIso)
            recomputeDerivedState()
        }
    }

    // --- Reminders Preferences ---

    fun setGlobalRemindersEnabled(enabled: Boolean) {
        val email = currentEmail()
        viewModelScope.launch {
            repository.setGlobalRemindersEnabled(email, enabled)
            _uiState.update {
                it.copy(
                    globalRemindersEnabled = enabled,
                    successMessage = if (enabled) "Medication reminders enabled." else "Medication reminders paused.",
                )
            }
            recomputeDerivedState(remindersEnabled = enabled)
        }
    }

    // --- History Filters ---

    fun setHistoryRange(range: HistoryRangeFilter) {
        recomputeDerivedState(historyRange = range)
    }

    fun setHistoryStatusFilter(filter: HistoryStatusFilter) {
        recomputeDerivedState(historyStatusFilter = filter)
    }

    fun setCustomDateRange(startIso: String, endIso: String) {
        val cleanStart = if (startIso <= endIso) startIso else endIso
        val cleanEnd = if (endIso >= startIso) endIso else startIso
        recomputeDerivedState(
            historyRange = HistoryRangeFilter.CUSTOM,
            customStart = cleanStart,
            customEnd = cleanEnd,
        )
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
