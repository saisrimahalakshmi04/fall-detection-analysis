package com.example.simats.data.repository

data class LiveFeedData(
    val selectedRoom: String = "Living room",
    val availableRooms: List<String> = listOf("Living room", "Hallway"),
    val statusHeadline: String = "Ready to monitor",
    val statusBadge: String = "Paused",
    val timestampText: String = "",
    val aiTrackingTitle: String = "AI movement tracking",
    val aiTrackingSubtitle: String = "Tap Start monitoring to analyze posture",
    val aiTrackingStatus: String = "Paused",
    val cameraConnTitle: String = "Camera connection",
    val cameraConnSubtitle: String = "Camera inactive",
    val cameraConnStatus: String = "Disconnected",
    val privacyNoteText: String = "On-device AI processing. Video stays private on your phone and is never uploaded.",
)

class LiveMonitoringRepository {
    fun getLiveFeedData(): LiveFeedData {
        return LiveFeedData()
    }
}
