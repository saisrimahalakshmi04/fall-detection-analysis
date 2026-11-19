package com.example.simats.ui.onboarding

data class OnboardingPageData(
    val categoryLabel: String,
    val title: String,
    val description: String,
    val badgeTitle: String,
    val badgeSubtitle: String,
)

data class OnboardingUiState(
    val currentPageIndex: Int = 0,
    val totalPages: Int = 3,
    val pageData: List<OnboardingPageData> = emptyList(),
) {
    val currentData: OnboardingPageData
        get() = if ((pageData.isNotEmpty()) && (currentPageIndex in pageData.indices)) {
            pageData[currentPageIndex]
        } else {
            OnboardingPageData(
                categoryLabel = "CONNECTED CARE / 01",
                title = "Independent living.\nConnected care.",
                description = "Stay close to the moments that matter with gentle, continuous monitoring at home.",
                badgeTitle = "Your day, quietly protected",
                badgeSubtitle = "24/7 monitoring · Privacy first",
            )
        }
}
