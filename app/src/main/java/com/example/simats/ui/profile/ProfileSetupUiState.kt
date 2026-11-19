package com.example.simats.ui.profile

data class ProfileSetupUiState(
    val initials: String = "EW",
    val profilePhotoUri: String? = null,
    val fullName: String = "Eleanor Williams",
    val dateOfBirth: String = "14 Aug 1954",
    val gender: String = "Woman",
    val phoneNumber: String = "+1 (415) 555-0124",
    val homeAddress: String = "24 Maple Avenue, San Francisco",
    val email: String = "eleanor.williams@email.com",
    val privacyBannerText: String = "Your address helps your approved caregivers find you when you need support.",
    val footerNoteText: String = "You can update these details at any time.",
    val isLoading: Boolean = false,
    val isSaved: Boolean = false,
    val errorMessage: String? = null,
)
