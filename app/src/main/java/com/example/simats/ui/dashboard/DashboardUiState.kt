package com.example.simats.ui.dashboard

import com.example.simats.data.repository.HealthSummary
import com.example.simats.data.repository.SosDispatchResult

enum class DashboardTab {
    HOME,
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
)
