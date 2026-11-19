package com.example.simats.ui.auth

enum class UserRole {
    PATIENT,
    CAREGIVER,
}

data class LoginUiState(
    val selectedRole: UserRole = UserRole.PATIENT,
    val email: String = "eleanor.williams@email.com",
    val password: String = "password123",
    val isPasswordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isLoggedIn: Boolean = false,
    val userName: String = "",
)
