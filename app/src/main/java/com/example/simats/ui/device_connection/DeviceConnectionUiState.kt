package com.example.simats.ui.device_connection

import com.example.simats.data.repository.NetworkDevicesData
import com.example.simats.ui.dashboard.DashboardTab

data class DeviceConnectionUiState(
    val devicesData: NetworkDevicesData = NetworkDevicesData(),
    val selectedTab: DashboardTab = DashboardTab.PROFILE,
)
