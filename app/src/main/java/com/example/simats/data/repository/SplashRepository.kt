package com.example.simats.data.repository

data class SplashInfo(
    val tagText: String = "FALL DETECTION",
    val title: String = "Fall Detection\nAnalysis",
    val subtitle: String = "A little more confidence.\nA lot more peace of mind.",
    val tagline: String = "+ Thoughtful care. Connected safety.",
    val buttonText: String = "Get started",
    val footerText: String = "Designed for patients. Connected to caregivers.",
)

class SplashRepository {
    fun getSplashInfo(): SplashInfo {
        return SplashInfo()
    }
}
