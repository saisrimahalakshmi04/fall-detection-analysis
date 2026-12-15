package com.example.simats.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.notifications.FcmTokenManager
import com.example.simats.data.notifications.MedicationReminderScheduler
import com.example.simats.data.repository.AuthRepository
import com.example.simats.data.repository.CareLinkRepository
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.SessionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

object LoggedInUser {
    var name: String = ""
}

class LoginViewModel(
    private val expectedRole: UserRole = UserRole.PATIENT,
    private val authRepository: AuthRepository = AuthRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState(selectedRole = expectedRole))
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChanged(newIdentifier: String) {
        _uiState.update { it.copy(email = newIdentifier, errorMessage = null) }
    }

    fun onPasswordChanged(newPassword: String) {
        _uiState.update { it.copy(password = newPassword, errorMessage = null) }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun onSignInClicked(onSuccess: (UserRole) -> Unit) {
        val state = _uiState.value
        val identifier = state.email.trim()

        if (identifier.isBlank() || state.password.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Please enter your email or phone number and password.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            val result = authRepository.authenticate(
                identifier = identifier,
                pass = state.password,
                expectedRole = expectedRole.name,
            )

            if (!result.success) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoggedIn = false,
                        errorMessage = result.message,
                    )
                }
                return@launch
            }

            val actualRole = if (result.role.equals("CAREGIVER", ignoreCase = true)) {
                UserRole.CAREGIVER
            } else {
                UserRole.PATIENT
            }

            if (actualRole != expectedRole) {
                val label = if (actualRole == UserRole.CAREGIVER) "Caregiver" else "Patient"
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoggedIn = false,
                        errorMessage = "This account belongs to a $label. Please use the $label Login screen.",
                    )
                }
                return@launch
            }

            val resolvedEmail = result.email.ifBlank { identifier }
            val resolvedName = result.userName.ifBlank { resolvedEmail }
            LoggedInUser.name = resolvedName

            val firstPatient = result.linkedPatients.firstOrNull()
            CareLinkRepository.setLinkedPatients(result.linkedPatients, firstPatient?.email.orEmpty())

            val sessionManager = SessionManager.getInstance()
            val savedProfile = sessionManager?.loadUserProfileForUser(resolvedEmail)
            if (savedProfile != null && savedProfile.fullName.isNotBlank()) {
                ProfileRepository.setCurrentProfile(
                    savedProfile.copy(
                        fullName = resolvedName,
                        email = resolvedEmail,
                        phoneNumber = result.phone.ifBlank { savedProfile.phoneNumber },
                        role = actualRole.name,
                        patientCode = result.patientCode.ifBlank { savedProfile.patientCode },
                    )
                )
            } else {
                ProfileRepository.setCurrentProfile(
                    com.example.simats.data.repository.UserProfile(
                        fullName = resolvedName,
                        email = resolvedEmail,
                        phoneNumber = result.phone,
                        role = actualRole.name,
                        patientCode = result.patientCode,
                    )
                )
            }

            authRepository.saveSession(
                isLoggedIn = true,
                userName = resolvedName,
                email = resolvedEmail,
                phone = result.phone,
                role = actualRole.name,
                userId = result.userId,
                patientCode = result.patientCode,
                linkedPatientEmail = firstPatient?.email.orEmpty(),
                linkedPatientName = firstPatient?.fullname.orEmpty(),
                linkedPatientId = firstPatient?.patientId.orEmpty(),
                linkedPatientCode = firstPatient?.patientCode.orEmpty(),
            )

            try {
                val backendProfile = ProfileRepository().fetchProfileFromBackend(resolvedEmail, forceRefresh = true)
                if (backendProfile != null) {
                    ProfileRepository.setCurrentProfile(backendProfile)
                    sessionManager?.saveUserProfile(backendProfile)
                }
            } catch (_: Exception) {}

            try {
                val ctx = MedicationReminderScheduler.getAppContext()
                if (ctx != null) {
                    FcmTokenManager.syncTokenIfLoggedIn(ctx, resolvedEmail)
                }
            } catch (_: Exception) {}

            _uiState.update {
                it.copy(
                    isLoading = false,
                    isLoggedIn = true,
                    userName = resolvedName,
                    errorMessage = null,
                )
            }

            onSuccess(actualRole)
        }
    }
}
