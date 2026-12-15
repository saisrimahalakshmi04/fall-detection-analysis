package com.example.simats.ui.location

import com.example.simats.data.repository.LiveLocationData
import com.example.simats.ui.dashboard.DashboardTab

data class LiveLocationUiState(
    val locationData: LiveLocationData = LiveLocationData(),
    val isSharingEnabled: Boolean = true,
    val hasLocationPermission: Boolean = false,
    val hasBackgroundPermission: Boolean = false,
    val hasNotificationPermission: Boolean = true,
    val isGpsServiceEnabled: Boolean = true,
    val permissionDeniedOnce: Boolean = false,
    val isLocating: Boolean = false,
    val gpsError: String? = null,
    val selectedTab: DashboardTab = DashboardTab.HOME,
)
