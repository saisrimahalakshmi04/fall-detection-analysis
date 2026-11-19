package com.example.simats.data.repository

data class ConnectedDeviceItem(
    val id: String,
    val name: String,
    val detailsText: String,
    val statusText: String = "Online",
)

data class NetworkDevicesData(
    val categoryText: String = "DEVICES & SENSORS · DEMO",
    val title: String = "Connected, protected",
    val networkTitle: String = "Your safety network",
    val lastSyncText: String = "Last synced today at 10:23 AM",
    val onlineStatusText: String = "3 online",
    val devicesTitle: String = "My devices",
    val devicesList: List<ConnectedDeviceItem> = listOf(
        ConnectedDeviceItem("1", "Eleanor’s watch", "Connected · Battery 86%"),
        ConnectedDeviceItem("2", "Living room camera", "Wi-Fi · HD · Privacy mode on"),
        ConnectedDeviceItem("3", "Hallway motion sensor", "Connected · Battery 62%"),
    ),
    val connectButtonText: String = "Connect a new device",
    val guidanceText: String = "Keep Bluetooth and Wi-Fi on for continuous monitoring. Check device batteries regularly.",
    val helpLinkText: String = "Compatible devices & setup help ->",
)

class DeviceConnectionRepository {
    fun getNetworkDevicesData(): NetworkDevicesData {
        return NetworkDevicesData()
    }
}
