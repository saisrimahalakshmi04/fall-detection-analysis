package com.example.simats.ui.auth

data class RegisterUiState(
    val selectedRole: UserRole = UserRole.PATIENT,
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val password: String = "",
    val patientIdentifier: String = "",
    val relationship: String = "Family Caregiver",
    val isPasswordVisible: Boolean = false,
    val isTermsAgreed: Boolean = false,
    val privacyBannerText: String = "Your health information stays private and is only shared with people you approve.",
    val isRegistered: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)
