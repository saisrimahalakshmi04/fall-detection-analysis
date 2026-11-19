package com.example.simats.ui.auth

import androidx.lifecycle.ViewModel
import com.example.simats.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class ResetPasswordViewModel(
    private val authRepository: AuthRepository = AuthRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(ResetPasswordUiState())
    val uiState: StateFlow<ResetPasswordUiState> = _uiState.asStateFlow()

    fun onDigitChanged(index: Int, newValue: String) {
        val current = _uiState.value.codeDigits.toMutableList()
        if (index in current.indices) {
            current[index] = newValue.takeLast(1)
            _uiState.update {
                it.copy(
                    codeDigits = current,
                    selectedDigitIndex = if (newValue.isNotEmpty()) (index + 1).coerceAtMost(5) else index,
                )
            }
        }
    }

    fun onNewPasswordChanged(value: String) {
        _uiState.update { it.copy(newPassword = value, errorMessage = null) }
    }

    fun onConfirmPasswordChanged(value: String) {
        _uiState.update { it.copy(confirmPassword = value, errorMessage = null) }
    }

    fun onToggleNewPasswordVisibility() {
        _uiState.update { it.copy(isNewPasswordVisible = !it.isNewPasswordVisible) }
    }

    fun onToggleConfirmPasswordVisibility() {
        _uiState.update { it.copy(isConfirmPasswordVisible = !it.isConfirmPasswordVisible) }
    }

    fun onResendCode() {
        _uiState.update { it.copy(timerText = "Code expires in 05:00") }
    }

    fun onResetPasswordClicked(onSuccess: () -> Unit) {
        val state = _uiState.value
        val fullCode = state.codeDigits.joinToString("")
        if (state.newPassword != state.confirmPassword) {
            _uiState.update { it.copy(errorMessage = "Passwords do not match.") }
            return
        }
        val success = authRepository.resetPassword(fullCode, state.newPassword)
        if (success) {
            _uiState.update { it.copy(isResetSuccessful = true) }
            onSuccess()
        } else {
            _uiState.update { it.copy(errorMessage = "Invalid 6-digit code or password.") }
        }
    }
}
