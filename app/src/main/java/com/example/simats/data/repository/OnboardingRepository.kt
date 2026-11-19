package com.example.simats.data.repository

import com.example.simats.ui.onboarding.OnboardingPageData

class OnboardingRepository {
    fun getOnboardingPages(): List<OnboardingPageData> {
        return listOf(
            OnboardingPageData(
                categoryLabel = "CONNECTED CARE / 01",
                title = "Independent living.\nConnected care.",
                description = "Stay close to the moments that matter with gentle, continuous monitoring at home.",
                badgeTitle = "Your day, quietly protected",
                badgeSubtitle = "24/7 monitoring · Privacy first",
            ),
            OnboardingPageData(
                categoryLabel = "CONNECTED CARE / 02",
                title = "Intelligence that\nlooks out for you.",
                description = "AI helps identify unusual movement and possible falls, so you can check in sooner.",
                badgeTitle = "Movement insights, made clear",
                badgeSubtitle = "AI-assisted detection · Human reassurance",
            ),
            OnboardingPageData(
                categoryLabel = "CONNECTED CARE / 03",
                title = "Never face a\nworrying moment\nalone.",
                description = "Bring family into your circle of care, with timely alerts and a clear plan when help is needed.",
                badgeTitle = "Your circle is always close",
                badgeSubtitle = "Caregiver alerts · Location sharing",
            ),
        )
    }
}
