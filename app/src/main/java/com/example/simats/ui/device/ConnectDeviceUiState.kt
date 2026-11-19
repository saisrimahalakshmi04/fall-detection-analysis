package com.example.simats.ui.device

import com.example.simats.data.repository.DeviceItem

data class ConnectDeviceUiState(
    val statusText: String = "Searching for nearby devices...",
    val isScanning: Boolean = true,
    val devices: List<DeviceItem> = emptyList(),
    val selectedDeviceId: String? = "1",
)
