package com.example.simats.data.repository

data class SettingsData(
    val categoryText: String = "SETTINGS · ELEANOR",
    val title: String = "Your preferences",
    val fallAlertsTitle: String = "Fall detection alerts",
    val fallAlertsSubtitle: String = "Notify your approved care circle",
    val isFallAlertsEnabled: Boolean = true,
    val locationSharingTitle: String = "Location sharing",
    val locationSharingSubtitle: String = "Share only with Sarah and James",
    val isLocationSharingEnabled: Boolean = true,
    val logoutTitle: String = "Log out of this device?",
    val logoutDescription: String = "You won't receive alerts on this phone until you sign in again. Your care-circle settings will be saved.",
    val footerNote: String = "You're in control of what you share.",
)

class SettingsRepository {
    fun getSettingsData(): SettingsData {
        return SettingsData()
    }
}
