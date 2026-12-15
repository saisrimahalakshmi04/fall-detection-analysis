package com.example.simats.ui.vitals

import com.example.simats.data.repository.HealthReadingRecord
import com.example.simats.data.repository.TemperatureUnit
import com.example.simats.data.repository.VitalSignsData
import com.example.simats.data.repository.VitalsTimeframe
import com.example.simats.ui.dashboard.DashboardTab

data class VitalsUiState(
    val vitalSignsData: VitalSignsData = VitalSignsData(),
    val selectedTimeframe: VitalsTimeframe = VitalsTimeframe.LIVE,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val selectedTab: DashboardTab = DashboardTab.HEALTH,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isDeleting: Boolean = false,
    val showRecordDialog: Boolean = false,
    val selectedReadingForDetail: HealthReadingRecord? = null,
    val readingPendingDelete: HealthReadingRecord? = null,
    val pendingSyncCount: Int = 0,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null,
    val dialogErrorMessage: String? = null,
    val filteredReadings: List<HealthReadingRecord> = emptyList(),
)
