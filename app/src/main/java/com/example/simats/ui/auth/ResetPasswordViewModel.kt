package com.example.simats.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

class ResetPasswordViewModel(
    private val authRepository: AuthRepository = AuthRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(ResetPasswordUiState())
    val uiState: StateFlow<ResetPasswordUiState> = _uiState.asStateFlow()

    fun onEmailChanged(newEmail: String) {
        _uiState.update { it.copy(email = newEmail, errorMessage = null) }
    }

    fun onRequestCode() {
        val email = _uiState.value.email.trim()
        if (email.isBlank() || !email.contains("@")) {
            _uiState.update { it.copy(errorMessage = "Enter a valid registered email address first.") }
            return
        }
        val code = Random.nextInt(100_000, 1_000_000).toString()
        _uiState.update {
            it.copy(
                expectedCode = code,
                codeRequested = true,
                codeDigits = listOf("", "", "", "", "", ""),
                selectedDigitIndex = 0,
                errorMessage = null,
                infoMessage = "Verification code generated for local recovery: $code",
            )
        }
    }

    fun onDigitChanged(index: Int, newValue: String) {
        val digitsOnly = newValue.filter { it.isDigit() }
        val current = _uiState.value.codeDigits.toMutableList()
        if (index in current.indices) {
            current[index] = digitsOnly.takeLast(1)
            _uiState.update {
                it.copy(
                    codeDigits = current,
                    selectedDigitIndex = if (digitsOnly.isNotEmpty()) (index + 1).coerceAtMost(5) else index,
                    errorMessage = null,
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

    fun onResetPasswordClicked(onSuccess: () -> Unit) {
        val state = _uiState.value
        val email = state.email.trim()
        val enteredCode = state.codeDigits.joinToString("")

        if (email.isBlank() || !email.contains("@")) {
            _uiState.update { it.copy(errorMessage = "Enter your registered email address.") }
            return
        }
        if (!state.codeRequested || state.expectedCode.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Tap 'Send verification code' first.") }
            return
        }
        if (enteredCode.length != 6 || enteredCode != state.expectedCode) {
            _uiState.update { it.copy(errorMessage = "Enter the exact 6-digit verification code shown above.") }
            return
        }
        if (state.newPassword.length < 6) {
            _uiState.update { it.copy(errorMessage = "New password must be at least 6 characters.") }
            return
        }
        if (state.newPassword != state.confirmPassword) {
            _uiState.update { it.copy(errorMessage = "Passwords do not match.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = authRepository.resetPasswordWithBackend(email, state.newPassword)
            if (result.success) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isResetSuccessful = true,
                        errorMessage = null,
                    )
                }
                onSuccess()
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = result.message,
                    )
                }
            }
        }
    }
}
