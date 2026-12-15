package com.example.simats.ui.dashboard

import com.example.simats.data.repository.HealthSummary
import com.example.simats.data.repository.MedicalQrStatus
import com.example.simats.data.repository.SosDispatchResult

enum class DashboardTab {
    HOME,
    HEALTH,
    MEDICATIONS,
    NOTIFICATIONS,
    HISTORY,
    REPORTS,
    ALERTS,
    PROFILE,
}

data class DashboardUiState(
    val healthSummary: HealthSummary = HealthSummary(),
    val selectedTab: DashboardTab = DashboardTab.HOME,
    val emergencyContactsCount: Int = 0,
    val primaryContactPhone: String? = null,
    val isSendingSos: Boolean = false,
    val sosCooldownSeconds: Int = 0,
    val lastSosResult: SosDispatchResult? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val medicalQrStatus: MedicalQrStatus? = null,
    val isQrLoading: Boolean = false,
    val qrFeedbackMessage: String? = null,
    val qrErrorMessage: String? = null,
)
