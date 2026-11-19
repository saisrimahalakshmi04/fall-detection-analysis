
package com.example.simats.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.AuthRepository
import com.example.simats.data.repository.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RegisterViewModel(
    private val authRepository: AuthRepository = AuthRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    fun onRoleSelected(role: UserRole) {
        _uiState.update { it.copy(selectedRole = role) }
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

    fun onTogglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun onToggleTermsAgreed() {
        _uiState.update { it.copy(isTermsAgreed = !it.isTermsAgreed) }
    }

    fun onCreateAccountClicked(onSuccess: () -> Unit) {
        val state = _uiState.value

        if (state.fullName.isBlank() || state.email.isBlank() ||
            state.phone.isBlank() || state.password.isBlank()
        ) {
            _uiState.update { it.copy(errorMessage = "Please fill in all fields.") }
            return
        }

        if (!state.isTermsAgreed) {
            _uiState.update { it.copy(errorMessage = "Please agree to the Terms of Service.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            val result = authRepository.register(
                state.fullName.trim(),
                state.email.trim(),
                state.phone.trim(),
                state.password
            )

            _uiState.update {
                it.copy(
                    isLoading = false,
                    isRegistered = result.success,
                    errorMessage = if (result.success) null else result.message
                )
            }

            if (result.success) {
                ProfileRepository.updateInitialName(
                    name = state.fullName.trim(),
                    email = state.email.trim(),
                    phone = state.phone.trim(),
                )
                authRepository.saveSession(
                    isLoggedIn = true,
                    userName = state.fullName.trim(),
                    email = state.email.trim(),
                    phone = state.phone.trim(),
                )
                onSuccess()
            }
        }
    }
}
