package com.example.simats.data.repository

data class DeviceItem(
    val id: String,
    val name: String,
    val description: String,
    val isConnected: Boolean,
)

class DeviceRepository {
    fun getDiscoveredDevices(): List<DeviceItem> {
        return CctvRepository.camerasFlow.value.map { cam ->
            val online = cam.connectionStatus.equals("CONNECTED", ignoreCase = true)
            DeviceItem(
                id = cam.id,
                name = cam.cameraName,
                description = "${cam.roomName.ifBlank { "Home" }} · ${if (online) "Online" else "Disconnected"}",
                isConnected = online,
            )
        }
    }
}
