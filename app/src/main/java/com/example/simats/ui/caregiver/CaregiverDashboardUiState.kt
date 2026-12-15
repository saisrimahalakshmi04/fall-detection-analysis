package com.example.simats.ui.caregiver

import com.example.simats.data.repository.CaregiverSummary
import com.example.simats.data.repository.LinkedPatientSummary
import com.example.simats.ui.dashboard.DashboardTab

data class CaregiverDashboardUiState(
    val caregiverSummary: CaregiverSummary = CaregiverSummary(),
    val linkedPatients: List<LinkedPatientSummary> = emptyList(),
    val selectedPatient: LinkedPatientSummary? = null,
    val selectedTab: DashboardTab = DashboardTab.HOME,
    val isLoading: Boolean = false,
    val isLinking: Boolean = false,
    val showLinkDialog: Boolean = false,
    val linkError: String? = null,
    val feedbackMessage: String? = null,
)
