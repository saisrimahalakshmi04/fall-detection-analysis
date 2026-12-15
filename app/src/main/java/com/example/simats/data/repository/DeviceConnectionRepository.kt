package com.example.simats.data.repository

data class ConnectedDeviceItem(
    val id: String,
    val name: String,
    val detailsText: String,
    val statusText: String = "Online",
)

data class NetworkDevicesData(
    val categoryText: String = "DEVICES & CAMERAS",
    val title: String = "Connected network",
    val networkTitle: String = "Monitoring endpoints",
    val lastSyncText: String = "Synced with server",
    val onlineStatusText: String = "0 online",
    val devicesTitle: String = "Configured cameras & endpoints",
    val devicesList: List<ConnectedDeviceItem> = emptyList(),
    val connectButtonText: String = "Add CCTV / Monitoring Device",
    val guidanceText: String = "Connect a supported RTSP/Tapo CCTV camera in Live Monitoring for continuous fall monitoring.",
    val helpLinkText: String = "Setup & troubleshooting guide ->",
)

class DeviceConnectionRepository {
    fun getNetworkDevicesData(): NetworkDevicesData {
        val cameras = CctvRepository.camerasFlow.value
        val items = cameras.map { cam ->
            val online = cam.connectionStatus.equals("CONNECTED", ignoreCase = true)
            ConnectedDeviceItem(
                id = cam.id,
                name = cam.cameraName,
                detailsText = "${cam.roomName.ifBlank { "Home" }} · RTSP Camera",
                statusText = if (online) "Online" else cam.connectionStatus.ifBlank { "Disconnected" },
            )
        }
        val onlineCount = cameras.count { it.connectionStatus.equals("CONNECTED", ignoreCase = true) }
        return NetworkDevicesData(
            onlineStatusText = "$onlineCount online",
            devicesList = items,
        )
    }
}
