package com.example.simats.ui.dashboard

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.ContactsRepository
import com.example.simats.data.repository.DashboardRepository
import com.example.simats.data.repository.LocationHelper
import com.example.simats.data.repository.MedicalQrRepository
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.QrShareSaveHelper
import com.example.simats.data.repository.SessionManager
import com.example.simats.ui.auth.LoggedInUser
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DashboardViewModel(
    private val dashboardRepository: DashboardRepository = DashboardRepository(),
    private val contactsRepository: ContactsRepository = ContactsRepository(),
    private val medicalQrRepository: MedicalQrRepository = MedicalQrRepository(),
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        DashboardUiState(
            healthSummary = dashboardRepository.getHealthSummary(),
            emergencyContactsCount = ContactsRepository.getCurrentContacts().size,
            primaryContactPhone = ContactsRepository.getCurrentContacts().firstOrNull()?.let {
                "${it.countryCode}${it.phoneNumber}"
            },
            sosCooldownSeconds = ContactsRepository.getRemainingCooldownSeconds(),
            medicalQrStatus = MedicalQrRepository.patientQrStatusFlow.value,
        ),
    )
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            DashboardRepository.healthSummaryFlow.collect { summary ->
                _uiState.update { it.copy(healthSummary = summary) }
            }
        }
        viewModelScope.launch {
            MedicalQrRepository.patientQrStatusFlow.collect { qrStatus ->
                _uiState.update { it.copy(medicalQrStatus = qrStatus) }
            }
        }
        viewModelScope.launch {
            ContactsRepository.contactsFlow.collect { contacts ->
                val primary = contacts.firstOrNull { it.isPrimary } ?: contacts.firstOrNull()
                _uiState.update {
                    it.copy(
                        emergencyContactsCount = contacts.size,
                        primaryContactPhone = primary?.let { c -> "${c.countryCode}${c.phoneNumber}" },
                    )
                }
            }
        }
        refreshData()
    }

    private fun resolvePatientEmail(): String {
        return sessionManager?.getSession()?.userEmail
            ?.ifBlank { ProfileRepository.getCurrentProfile().email }
            ?.trim()
            ?: ProfileRepository.getCurrentProfile().email.trim()
    }

    fun refreshData() {
        val email = resolvePatientEmail()
        val isCaregiver = sessionManager?.getSession()?.isCaregiver == true
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val vitalsOk = dashboardRepository.loadSavedVitals(email)
            contactsRepository.loadContacts(email)
            if (!isCaregiver && email.isNotBlank()) {
                val qrRes = medicalQrRepository.fetchPatientQrStatus(email, autoCreate = false)
                _uiState.update { state ->
                    state.copy(
                        medicalQrStatus = qrRes.getOrNull() ?: state.medicalQrStatus,
                    )
                }
            }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = if (!vitalsOk && email.isNotBlank()) "Unable to reach server. Showing latest cached status." else null,
                )
            }
        }
        syncCooldownTicker()
    }

    fun generatePatientQrCode() {
        val email = resolvePatientEmail()
        if (email.isBlank() || sessionManager?.getSession()?.isCaregiver == true) return
        viewModelScope.launch {
            _uiState.update { it.copy(isQrLoading = true, qrFeedbackMessage = null, qrErrorMessage = null) }
            val res = medicalQrRepository.generatePatientQrToken(email)
            _uiState.update { state ->
                state.copy(
                    isQrLoading = false,
                    medicalQrStatus = res.getOrNull() ?: state.medicalQrStatus,
                    qrFeedbackMessage = if (res.isSuccess) "Unique Medical QR code ready." else null,
                    qrErrorMessage = res.exceptionOrNull()?.localizedMessage,
                )
            }
        }
    }

    fun refreshPatientQrCode() {
        val email = resolvePatientEmail()
        if (email.isBlank() || sessionManager?.getSession()?.isCaregiver == true) return
        viewModelScope.launch {
            _uiState.update { it.copy(isQrLoading = true, qrFeedbackMessage = null, qrErrorMessage = null) }
            val res = medicalQrRepository.regeneratePatientQrToken(email)
            _uiState.update { state ->
                state.copy(
                    isQrLoading = false,
                    medicalQrStatus = res.getOrNull() ?: state.medicalQrStatus,
                    qrFeedbackMessage = if (res.isSuccess) "QR code refreshed. Old QR codes are now invalid." else null,
                    qrErrorMessage = res.exceptionOrNull()?.localizedMessage,
                )
            }
        }
    }

    fun savePatientQrImage(context: Context) {
        val status = _uiState.value.medicalQrStatus ?: return
        if (!status.hasActiveToken || status.qrPayload.isBlank()) return
        val session = sessionManager?.getSession()
        val profile = ProfileRepository.getCurrentProfile()
        val name = profile.fullName.ifBlank { session?.userName.orEmpty() }.ifBlank { "Patient" }
        val code = profile.patientCode.ifBlank { session?.patientCode.orEmpty() }
        viewModelScope.launch {
            _uiState.update { it.copy(qrFeedbackMessage = null, qrErrorMessage = null) }
            val res = QrShareSaveHelper.saveQrToDeviceGallery(context, status.qrPayload, name, code)
            _uiState.update { state ->
                state.copy(
                    qrFeedbackMessage = res.getOrNull(),
                    qrErrorMessage = res.exceptionOrNull()?.localizedMessage,
                )
            }
        }
    }

    fun sharePatientQrCode(context: Context) {
        val status = _uiState.value.medicalQrStatus ?: return
        if (!status.hasActiveToken || status.qrPayload.isBlank()) return
        val session = sessionManager?.getSession()
        val profile = ProfileRepository.getCurrentProfile()
        val name = profile.fullName.ifBlank { session?.userName.orEmpty() }.ifBlank { "Patient" }
        val code = profile.patientCode.ifBlank { session?.patientCode.orEmpty() }
        viewModelScope.launch {
            _uiState.update { it.copy(qrErrorMessage = null) }
            val res = QrShareSaveHelper.shareQrImage(context, status.qrPayload, name, code)
            res.onFailure { err ->
                _uiState.update { it.copy(qrErrorMessage = err.localizedMessage) }
            }
        }
    }

    fun clearErrorMessage() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun updateSafetyStatus(
        status: String,
        headline: String,
        subtext: String,
        isMonitoringActive: Boolean,
    ) {
        val email = ProfileRepository.getCurrentProfile().email
        viewModelScope.launch {
            dashboardRepository.updateSafetyStatus(
                email = email,
                status = status,
                headline = headline,
                subtext = subtext,
                isMonitoringActive = isMonitoringActive,
            )
        }
    }

    fun updateHeartRate(bpm: String, status: String) {
        val email = ProfileRepository.getCurrentProfile().email
        viewModelScope.launch {
            dashboardRepository.updateHeartRate(
                email = email,
                bpm = bpm,
                status = status,
            )
        }
    }

    fun updateBloodOxygen(percentage: String, status: String) {
        val email = ProfileRepository.getCurrentProfile().email
        viewModelScope.launch {
            dashboardRepository.updateBloodOxygen(
                email = email,
                percentage = percentage,
                status = status,
            )
        }
    }

    fun toggleMonitoring() {
        val email = ProfileRepository.getCurrentProfile().email
        val newActive = !_uiState.value.healthSummary.isMonitoringActive
        viewModelScope.launch {
            dashboardRepository.toggleMonitoring(email, newActive)
        }
    }

    fun toggleMedicationTaken() {
        val email = ProfileRepository.getCurrentProfile().email
        viewModelScope.launch {
            dashboardRepository.toggleMedicationTaken(email)
        }
    }

    fun sendSosEmergency(context: Context) {
        if (_uiState.value.isSendingSos) return
        val profile = ProfileRepository.getCurrentProfile()
        val email = profile.email.trim()
        val userName = LoggedInUser.name.ifBlank { profile.fullName.ifBlank { email } }
        val location = LocationHelper.getBestLastKnownLocation(context)

        viewModelScope.launch {
            _uiState.update { it.copy(isSendingSos = true, lastSosResult = null) }
            val result = contactsRepository.sendSosAlert(
                email = email,
                userName = userName,
                location = location,
            )
            _uiState.update {
                it.copy(
                    isSendingSos = false,
                    lastSosResult = result,
                    sosCooldownSeconds = if (result.cooldownRemainingSeconds > 0) {
                        result.cooldownRemainingSeconds
                    } else {
                        ContactsRepository.getRemainingCooldownSeconds()
                    },
                )
            }
            syncCooldownTicker()
        }
    }

    fun dismissSosResult() {
        _uiState.update { it.copy(lastSosResult = null) }
    }

    private fun syncCooldownTicker() {
        val current = ContactsRepository.getRemainingCooldownSeconds()
        if (current <= 0) {
            _uiState.update { it.copy(sosCooldownSeconds = 0) }
            return
        }
        viewModelScope.launch {
            while (true) {
                val rem = ContactsRepository.getRemainingCooldownSeconds()
                _uiState.update { it.copy(sosCooldownSeconds = rem) }
                if (rem <= 0) break
                delay(1000L)
            }
        }
    }
}
