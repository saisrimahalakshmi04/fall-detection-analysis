package com.example.simats.data.repository

data class DeviceItem(
    val id: String,
    val name: String,
    val description: String,
    val isConnected: Boolean,
)

class DeviceRepository {
    fun getDiscoveredDevices(): List<DeviceItem> {
        return listOf(
            DeviceItem(
                id = "1",
                name = "FallGuard Smart Band S1",
                description = "Battery 94% · Bluetooth connected",
                isConnected = true,
            ),
            DeviceItem(
                id = "2",
                name = "FallGuard Home Radar Pod",
                description = "Tap to pair",
                isConnected = false,
            ),
        )
    }
}
