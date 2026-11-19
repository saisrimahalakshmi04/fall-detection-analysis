package com.example.simats.ui.auth

data class ResetPasswordUiState(
    val email: String = "eleanor.williams@email.com",
    val codeDigits: List<String> = listOf("4", "8", "2", "6", "1", "9"),
    val selectedDigitIndex: Int = 5,
    val timerText: String = "Code expires in 04:32",
    val newPassword: String = "password123456",
    val confirmPassword: String = "password123456",
    val isNewPasswordVisible: Boolean = false,
    val isConfirmPasswordVisible: Boolean = false,
    val validationMessage: String = "✓ Passwords match · Strong password",
    val securityNoticeText: String = "Didn't request this? Return to sign in. Never share this code with anyone.",
    val isResetSuccessful: Boolean = false,
    val errorMessage: String? = null,
)
