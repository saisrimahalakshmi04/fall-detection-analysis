
package com.example.simats.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.AuthRepository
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
    private val authRepository: AuthRepository = AuthRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onRoleSelected(role: UserRole) {
        _uiState.update { it.copy(selectedRole = role) }
    }

    fun onEmailChanged(newEmail: String) {
        _uiState.update {
            it.copy(email = newEmail, errorMessage = null)
        }
    }

    fun onPasswordChanged(newPassword: String) {
        _uiState.update {
            it.copy(password = newPassword, errorMessage = null)
        }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update {
            it.copy(isPasswordVisible = !it.isPasswordVisible)
        }
    }

    fun onSignInClicked(onSuccess: () -> Unit) {
        val state = _uiState.value

        if (state.email.isBlank() || state.password.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Please enter email and password.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = true, errorMessage = null)
            }

            val result = authRepository.authenticate(
                state.email.trim(),
                state.password
            )

            _uiState.update {
                it.copy(
                    isLoading = false,
                    isLoggedIn = result.success,
                    userName = result.userName,
                    errorMessage = if (result.success) null else result.message
                )
            }

            if (result.success) {
                val email = state.email.trim()
                LoggedInUser.name = result.userName

                val sessionManager = SessionManager.getInstance()
                val savedProfile = sessionManager?.loadUserProfileForUser(email)
                if (savedProfile != null && savedProfile.fullName.isNotBlank()) {
                    val finalProfile = if (result.userName.isNotBlank() && savedProfile.fullName == "Eleanor Williams") {
                        savedProfile.copy(fullName = result.userName, email = email)
                    } else {
                        savedProfile.copy(email = email)
                    }
                    ProfileRepository.setCurrentProfile(finalProfile)
                } else if (result.userName.isNotBlank()) {
                    ProfileRepository.updateInitialName(result.userName, email)
                } else {
                    ProfileRepository.updateInitialName("", email)
                }

                authRepository.saveSession(
                    isLoggedIn = true,
                    userName = ProfileRepository.getCurrentProfile().fullName.ifBlank { result.userName },
                    email = email,
                )

                try {
                    val backendProfile = ProfileRepository().fetchProfileFromBackend(email)
                    if (backendProfile != null) {
                        ProfileRepository.setCurrentProfile(backendProfile)
                        sessionManager?.saveUserProfile(backendProfile)
                    }
                } catch (_: Exception) {}

                try {
                    val ctx = com.example.simats.data.notifications.MedicationReminderScheduler.getAppContext()
                    if (ctx != null) {
                        com.example.simats.data.notifications.FcmTokenManager.syncTokenIfLoggedIn(ctx, email)
                    }
                } catch (_: Exception) {}

                onSuccess()
            }
        }
    }
}
