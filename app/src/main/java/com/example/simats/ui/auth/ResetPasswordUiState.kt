package com.example.simats.ui.auth

data class ResetPasswordUiState(
    val email: String = "",
    val codeDigits: List<String> = listOf("", "", "", "", "", ""),
    val expectedCode: String = "",
    val codeRequested: Boolean = false,
    val selectedDigitIndex: Int = 0,
    val newPassword: String = "",
    val confirmPassword: String = "",
    val isNewPasswordVisible: Boolean = false,
    val isConfirmPasswordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val isResetSuccessful: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
)
