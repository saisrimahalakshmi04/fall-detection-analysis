package com.example.simats.ui.caregiver

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.MedicalQrCodec
import com.example.simats.data.repository.MedicalQrRepository
import com.example.simats.data.repository.PatientMedicalBundle
import com.example.simats.data.repository.SessionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MedicalQrScannerUiState(
    val isCaregiverAllowed: Boolean = true,
    val isVerifying: Boolean = false,
    val errorMessage: String? = null,
    val lastAttemptedPayload: String = "",
    val verifiedBundle: PatientMedicalBundle? = null,
)

class MedicalQrScannerViewModel(
    private val medicalQrRepository: MedicalQrRepository = MedicalQrRepository(),
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MedicalQrScannerUiState(
            isCaregiverAllowed = sessionManager?.getSession()?.isCaregiver != false,
        ),
    )
    val uiState: StateFlow<MedicalQrScannerUiState> = _uiState.asStateFlow()

    @Volatile
    private var lastScanTimestampMs: Long = 0L

    fun syncRoleAccess() {
        val session = sessionManager?.getSession()
        val allowed = session != null && session.isLoggedIn && session.isCaregiver
        _uiState.update { it.copy(isCaregiverAllowed = allowed) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, lastAttemptedPayload = "") }
        lastScanTimestampMs = 0L
    }

    fun onBarcodeDetected(rawPayload: String, onVerifiedSuccess: () -> Unit) {
        val trimmed = rawPayload.trim()
        if (trimmed.isEmpty()) return

        val current = _uiState.value
        if (current.isVerifying) return

        val now = System.currentTimeMillis()
        if (trimmed == current.lastAttemptedPayload && (now - lastScanTimestampMs) < 3_500L) {
            return
        }
        lastScanTimestampMs = now

        val session = sessionManager?.getSession()
        if (session == null || !session.isLoggedIn || !session.isCaregiver) {
            _uiState.update {
                it.copy(
                    isCaregiverAllowed = false,
                    errorMessage = "Access denied: Only Caregiver accounts can scan Patient Medical QR codes.",
                )
            }
            return
        }

        if (MedicalQrCodec.extractTokenFromQrPayload(trimmed) == null) {
            _uiState.update {
                it.copy(
                    lastAttemptedPayload = trimmed,
                    errorMessage = "Unrecognized QR code. Please scan a Safe Fall Patient Medical QR code.",
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isVerifying = true,
                    errorMessage = null,
                    lastAttemptedPayload = trimmed,
                )
            }
            val result = medicalQrRepository.scanPatientMedicalQr(
                caregiverEmail = session.userEmail,
                rawQrPayload = trimmed,
            )
            if (result.success && result.bundle != null) {
                _uiState.update {
                    it.copy(
                        isVerifying = false,
                        errorMessage = null,
                        verifiedBundle = result.bundle,
                    )
                }
                onVerifiedSuccess()
            } else {
                _uiState.update {
                    it.copy(
                        isVerifying = false,
                        errorMessage = result.message,
                    )
                }
            }
        }
    }
}
