package com.example.simats.ui.user_profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.CareLinkRepository
import com.example.simats.data.repository.LinkedPatientSummary
import com.example.simats.data.repository.MedicalQrRepository
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.SessionManager
import com.example.simats.data.repository.UserProfileRepository
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class UserProfileViewModel(
    private val repository: UserProfileRepository = UserProfileRepository(),
    private val careLinkRepository: CareLinkRepository = CareLinkRepository(),
    private val medicalQrRepository: MedicalQrRepository = MedicalQrRepository(),
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        UserProfileUiState(
            profileData = repository.getUserProfileData(),
            linkedPatients = CareLinkRepository.linkedPatientsFlow.value,
            selectedPatient = CareLinkRepository.selectedPatientFlow.value,
            linkedCaregivers = CareLinkRepository.linkedCaregiversFlow.value,
            medicalQrStatus = MedicalQrRepository.patientQrStatusFlow.value,
            medicalBundle = MedicalQrRepository.patientMedicalBundleFlow.value,
        ),
    )
    val uiState: StateFlow<UserProfileUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            ProfileRepository.userProfileFlow.collect { profile ->
                _uiState.update { it.copy(profileData = repository.fromUserProfile(profile)) }
            }
        }
        viewModelScope.launch {
            CareLinkRepository.linkedPatientsFlow.collect { patients ->
                _uiState.update { it.copy(linkedPatients = patients) }
            }
        }
        viewModelScope.launch {
            CareLinkRepository.selectedPatientFlow.collect { chosen ->
                _uiState.update { it.copy(selectedPatient = chosen) }
            }
        }
        viewModelScope.launch {
            CareLinkRepository.linkedCaregiversFlow.collect { cgs ->
                _uiState.update { it.copy(linkedCaregivers = cgs) }
            }
        }
        viewModelScope.launch {
            MedicalQrRepository.patientQrStatusFlow.collect { qrStatus ->
                _uiState.update { it.copy(medicalQrStatus = qrStatus) }
            }
        }
        viewModelScope.launch {
            MedicalQrRepository.patientMedicalBundleFlow.collect { bundle ->
                _uiState.update { it.copy(medicalBundle = bundle) }
            }
        }
    }

    fun refreshProfile() {
        val session = sessionManager?.getSession()
        val ownEmail = session?.userEmail?.ifBlank { ProfileRepository.getCurrentProfile().email }
            ?: ProfileRepository.getCurrentProfile().email
        val isCaregiver = session?.isCaregiver == true
        _uiState.update { it.copy(profileData = repository.getUserProfileData()) }
        if (ownEmail.isNotBlank()) {
            viewModelScope.launch {
                ProfileRepository(sessionManager).loadProfile(ownEmail, ownEmail, forceRefresh = true)
                careLinkRepository.loadConnections(ownEmail)
                if (!isCaregiver) {
                    loadPatientMedicalAndQr(ownEmail)
                }
            }
        }
    }

    private suspend fun loadPatientMedicalAndQr(patientEmail: String) {
        _uiState.update { it.copy(isQrLoading = true) }
        val qrResult = medicalQrRepository.fetchPatientQrStatus(patientEmail)
        val medResult = medicalQrRepository.fetchPatientMedicalProfile(patientEmail, patientEmail)
        _uiState.update { state ->
            state.copy(
                isQrLoading = false,
                medicalQrStatus = qrResult.getOrNull() ?: state.medicalQrStatus,
                medicalBundle = medResult.bundle ?: state.medicalBundle,
                qrActionError = qrResult.exceptionOrNull()?.localizedMessage,
            )
        }
    }

    fun toggleQrConsent(enabled: Boolean) {
        val email = _uiState.value.profileData.email
        if (email.isBlank() || _uiState.value.profileData.isCaregiver) return
        viewModelScope.launch {
            _uiState.update { it.copy(isQrLoading = true, qrActionError = null, qrActionMessage = null) }
            val result = medicalQrRepository.setPatientQrConsent(email, enabled)
            _uiState.update { state ->
                state.copy(
                    isQrLoading = false,
                    medicalQrStatus = result.getOrNull() ?: state.medicalQrStatus,
                    qrActionMessage = if (result.isSuccess) {
                        if (enabled) "Medical QR sharing enabled." else "Medical QR sharing disabled and previous codes revoked."
                    } else null,
                    qrActionError = result.exceptionOrNull()?.localizedMessage,
                )
            }
        }
    }

    fun regenerateMedicalQr() {
        val email = _uiState.value.profileData.email
        if (email.isBlank() || _uiState.value.profileData.isCaregiver) return
        viewModelScope.launch {
            _uiState.update { it.copy(isQrLoading = true, qrActionError = null, qrActionMessage = null) }
            val result = medicalQrRepository.regeneratePatientQrToken(email)
            _uiState.update { state ->
                state.copy(
                    isQrLoading = false,
                    medicalQrStatus = result.getOrNull() ?: state.medicalQrStatus,
                    qrActionMessage = if (result.isSuccess) "New Medical QR code generated. Previous QR codes are now invalid." else null,
                    qrActionError = result.exceptionOrNull()?.localizedMessage,
                )
            }
        }
    }

    fun revokeMedicalQr() {
        val email = _uiState.value.profileData.email
        if (email.isBlank() || _uiState.value.profileData.isCaregiver) return
        viewModelScope.launch {
            _uiState.update { it.copy(isQrLoading = true, qrActionError = null, qrActionMessage = null) }
            val result = medicalQrRepository.revokePatientQrToken(email)
            _uiState.update { state ->
                state.copy(
                    isQrLoading = false,
                    medicalQrStatus = result.getOrNull() ?: state.medicalQrStatus,
                    qrActionMessage = if (result.isSuccess) "Active Medical QR code revoked." else null,
                    qrActionError = result.exceptionOrNull()?.localizedMessage,
                )
            }
        }
    }

    fun addCondition(diseaseName: String, diagnosisDate: String, severity: String, notes: String, isCritical: Boolean) {
        val email = _uiState.value.profileData.email
        if (email.isBlank() || _uiState.value.profileData.isCaregiver) return
        viewModelScope.launch {
            val res = medicalQrRepository.addCondition(email, diseaseName, diagnosisDate, severity, notes, isCritical)
            _uiState.update {
                it.copy(
                    medicalBundle = res.bundle ?: it.medicalBundle,
                    qrActionMessage = if (res.success) res.message else null,
                    qrActionError = if (!res.success) res.message else null,
                )
            }
        }
    }

    fun deleteCondition(id: String) {
        val email = _uiState.value.profileData.email
        if (email.isBlank() || _uiState.value.profileData.isCaregiver) return
        viewModelScope.launch {
            val res = medicalQrRepository.deleteCondition(email, id)
            _uiState.update { it.copy(medicalBundle = res.bundle ?: it.medicalBundle) }
        }
    }

    fun addTreatment(
        diseaseName: String,
        treatmentType: String,
        hospitalName: String,
        doctorName: String,
        frequency: String,
        nextTreatmentDate: String,
        instructions: String,
    ) {
        val email = _uiState.value.profileData.email
        if (email.isBlank() || _uiState.value.profileData.isCaregiver) return
        viewModelScope.launch {
            val res = medicalQrRepository.addTreatment(
                email, diseaseName, treatmentType, hospitalName, doctorName, frequency, nextTreatmentDate, instructions,
            )
            _uiState.update {
                it.copy(
                    medicalBundle = res.bundle ?: it.medicalBundle,
                    qrActionMessage = if (res.success) res.message else null,
                    qrActionError = if (!res.success) res.message else null,
                )
            }
        }
    }

    fun deleteTreatment(id: String) {
        val email = _uiState.value.profileData.email
        if (email.isBlank() || _uiState.value.profileData.isCaregiver) return
        viewModelScope.launch {
            val res = medicalQrRepository.deleteTreatment(email, id)
            _uiState.update { it.copy(medicalBundle = res.bundle ?: it.medicalBundle) }
        }
    }

    fun addAppointment(
        appointmentDate: String,
        appointmentTime: String,
        hospitalName: String,
        doctorName: String,
        reason: String,
        notes: String,
    ) {
        val email = _uiState.value.profileData.email
        if (email.isBlank() || _uiState.value.profileData.isCaregiver) return
        viewModelScope.launch {
            val res = medicalQrRepository.addAppointment(email, appointmentDate, appointmentTime, hospitalName, doctorName, reason, "UPCOMING", notes)
            _uiState.update {
                it.copy(
                    medicalBundle = res.bundle ?: it.medicalBundle,
                    qrActionMessage = if (res.success) res.message else null,
                    qrActionError = if (!res.success) res.message else null,
                )
            }
        }
    }

    fun deleteAppointment(id: String) {
        val email = _uiState.value.profileData.email
        if (email.isBlank() || _uiState.value.profileData.isCaregiver) return
        viewModelScope.launch {
            val res = medicalQrRepository.deleteAppointment(email, id)
            _uiState.update { it.copy(medicalBundle = res.bundle ?: it.medicalBundle) }
        }
    }

    fun openLinkDialog() {
        _uiState.update { it.copy(showLinkDialog = true, linkError = null, linkMessage = null) }
    }

    fun dismissLinkDialog() {
        _uiState.update { it.copy(showLinkDialog = false, linkError = null) }
    }

    fun clearLinkMessage() {
        _uiState.update { it.copy(linkMessage = null, linkError = null) }
    }

    fun linkPatient(patientIdentifier: String, relationship: String) {
        if (patientIdentifier.isBlank()) {
            _uiState.update { it.copy(linkError = "Enter the Patient ID (e.g. SF-1001), email, or phone number.") }
            return
        }
        val caregiverEmail = sessionManager?.getSession()?.userEmail
            ?.ifBlank { ProfileRepository.getCurrentProfile().email }
            ?: ProfileRepository.getCurrentProfile().email
        if (caregiverEmail.isBlank()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLinkingPatient = true, linkError = null) }
            val result = careLinkRepository.linkPatient(caregiverEmail, patientIdentifier, relationship)
            if (result.success) {
                _uiState.update {
                    it.copy(
                        isLinkingPatient = false,
                        showLinkDialog = false,
                        linkMessage = result.message,
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLinkingPatient = false,
                        linkError = result.message,
                    )
                }
            }
        }
    }

    fun selectPatient(patient: LinkedPatientSummary) {
        viewModelScope.launch {
            careLinkRepository.selectActivePatient(patient)
        }
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
