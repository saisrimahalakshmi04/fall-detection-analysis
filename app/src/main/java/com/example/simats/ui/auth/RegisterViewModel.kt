package com.example.simats.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.notifications.FcmTokenManager
import com.example.simats.data.notifications.MedicationReminderScheduler
import com.example.simats.data.repository.AuthRepository
import com.example.simats.data.repository.CareLinkRepository
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RegisterViewModel(
    initialRole: UserRole = UserRole.PATIENT,
    private val authRepository: AuthRepository = AuthRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState(selectedRole = initialRole))
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    fun onRoleSelected(role: UserRole) {
        _uiState.update { it.copy(selectedRole = role, errorMessage = null) }
    }

    fun onFullNameChanged(newName: String) {
        _uiState.update { it.copy(fullName = newName, errorMessage = null) }
    }

    fun onEmailChanged(newEmail: String) {
        _uiState.update { it.copy(email = newEmail, errorMessage = null) }
    }

    fun onPhoneChanged(newPhone: String) {
        _uiState.update { it.copy(phone = newPhone, errorMessage = null) }
    }

    fun onPasswordChanged(newPassword: String) {
        _uiState.update { it.copy(password = newPassword, errorMessage = null) }
    }

    fun onPatientIdentifierChanged(value: String) {
        _uiState.update { it.copy(patientIdentifier = value, errorMessage = null) }
    }

    fun onRelationshipChanged(value: String) {
        _uiState.update { it.copy(relationship = value, errorMessage = null) }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun onToggleTermsAgreed() {
        _uiState.update { it.copy(isTermsAgreed = !it.isTermsAgreed, errorMessage = null) }
    }

    fun onCreateAccountClicked(onSuccess: (UserRole) -> Unit) {
        val state = _uiState.value

        if (state.fullName.isBlank() || state.email.isBlank() ||
            state.phone.isBlank() || state.password.isBlank()
        ) {
            _uiState.update { it.copy(errorMessage = "Please fill in your name, email, phone, and password.") }
            return
        }

        if (state.password.length < 6) {
            _uiState.update { it.copy(errorMessage = "Password must be at least 6 characters long.") }
            return
        }

        if (!state.isTermsAgreed) {
            _uiState.update { it.copy(errorMessage = "Please agree to the Terms of Service and Privacy Policy.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            val result = authRepository.register(
                fullName = state.fullName.trim(),
                email = state.email.trim(),
                phone = state.phone.trim(),
                pass = state.password,
                role = state.selectedRole.name,
                patientIdentifier = if (state.selectedRole == UserRole.CAREGIVER) state.patientIdentifier.trim() else "",
                relationship = state.relationship.trim().ifBlank { "Family Caregiver" },
            )

            if (!result.success) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRegistered = false,
                        errorMessage = result.message,
                    )
                }
                return@launch
            }

            val resolvedEmail = result.email.ifBlank { state.email.trim() }
            val resolvedName = result.userName.ifBlank { state.fullName.trim() }
            val resolvedRole = if (result.role.equals("CAREGIVER", ignoreCase = true)) {
                UserRole.CAREGIVER
            } else {
                UserRole.PATIENT
            }
            LoggedInUser.name = resolvedName

            val firstPatient = result.linkedPatients.firstOrNull()
            CareLinkRepository.setLinkedPatients(result.linkedPatients, firstPatient?.email.orEmpty())

            ProfileRepository.setCurrentProfile(
                UserProfile(
                    fullName = resolvedName,
                    email = resolvedEmail,
                    phoneNumber = state.phone.trim(),
                    role = resolvedRole.name,
                    patientCode = result.patientCode,
                    relationshipLabel = if (resolvedRole == UserRole.CAREGIVER) state.relationship.trim() else "",
                )
            )

            authRepository.saveSession(
                isLoggedIn = true,
                userName = resolvedName,
                email = resolvedEmail,
                phone = state.phone.trim(),
                role = resolvedRole.name,
                userId = result.userId,
                patientCode = result.patientCode,
                linkedPatientEmail = firstPatient?.email.orEmpty(),
                linkedPatientName = firstPatient?.fullname.orEmpty(),
                linkedPatientId = firstPatient?.patientId.orEmpty(),
                linkedPatientCode = firstPatient?.patientCode.orEmpty(),
            )

            try {
                val ctx = MedicationReminderScheduler.getAppContext()
                if (ctx != null) {
                    FcmTokenManager.syncTokenIfLoggedIn(ctx, resolvedEmail)
                }
            } catch (_: Exception) {}

            _uiState.update {
                it.copy(
                    isLoading = false,
                    isRegistered = true,
                    errorMessage = null,
                )
            }

            onSuccess(resolvedRole)
        }
    }
}
