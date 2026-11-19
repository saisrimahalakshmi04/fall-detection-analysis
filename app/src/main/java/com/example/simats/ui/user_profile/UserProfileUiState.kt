package com.example.simats.ui.user_profile

import com.example.simats.data.repository.UserProfileData
import com.example.simats.ui.dashboard.DashboardTab

data class UserProfileUiState(
    val profileData: UserProfileData = UserProfileData(),
    val selectedTab: DashboardTab = DashboardTab.PROFILE,
)
