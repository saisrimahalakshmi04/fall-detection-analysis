package com.example.simats.ui.user_profile

import com.example.simats.data.repository.LinkedCaregiverSummary
import com.example.simats.data.repository.LinkedPatientSummary
import com.example.simats.data.repository.MedicalQrStatus
import com.example.simats.data.repository.PatientMedicalBundle
import com.example.simats.data.repository.UserProfileData
import com.example.simats.ui.dashboard.DashboardTab

data class UserProfileUiState(
    val profileData: UserProfileData = UserProfileData(),
    val linkedPatients: List<LinkedPatientSummary> = emptyList(),
    val selectedPatient: LinkedPatientSummary? = null,
    val linkedCaregivers: List<LinkedCaregiverSummary> = emptyList(),
    val medicalQrStatus: MedicalQrStatus? = null,
    val medicalBundle: PatientMedicalBundle? = null,
    val isQrLoading: Boolean = false,
    val qrActionMessage: String? = null,
    val qrActionError: String? = null,
    val isLinkingPatient: Boolean = false,
    val showLinkDialog: Boolean = false,
    val linkMessage: String? = null,
    val linkError: String? = null,
    val selectedTab: DashboardTab = DashboardTab.PROFILE,
)
