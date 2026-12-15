package com.example.simats.data.repository

import com.example.simats.ui.auth.LoggedInUser

data class SettingsData(
    val categoryText: String = "SETTINGS",
    val title: String = "Your preferences",
    val fallAlertsTitle: String = "Fall detection alerts",
    val fallAlertsSubtitle: String = "Notify your linked caregivers & emergency contacts",
    val isFallAlertsEnabled: Boolean = true,
    val locationSharingTitle: String = "Location sharing",
    val locationSharingSubtitle: String = "Share GPS location with authorized caregivers",
    val isLocationSharingEnabled: Boolean = true,
    val logoutTitle: String = "Log out of this device?",
    val logoutDescription: String = "You won't receive alerts on this phone until you sign in again. Your settings are saved to your account.",
    val footerNote: String = "You're in control of what you share.",
)

class SettingsRepository {
    fun getSettingsData(): SettingsData {
        val name = LoggedInUser.name.ifBlank {
            ProfileRepository.getCurrentProfile().fullName
        }.trim().uppercase()
        return SettingsData(
            categoryText = if (name.isNotBlank()) "SETTINGS · $name" else "SETTINGS",
        )
    }
}
