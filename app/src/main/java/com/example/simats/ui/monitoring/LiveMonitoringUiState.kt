package com.example.simats.ui.monitoring

import com.example.simats.data.repository.LiveFeedData
import com.example.simats.ui.dashboard.DashboardTab

data class LiveMonitoringUiState(
    val liveFeedData: LiveFeedData = LiveFeedData(),
    val selectedRoom: String = "Living room",
    val isPrivacyModeOn: Boolean = true,
    val isMonitoring: Boolean = false,
    val hasCameraPermission: Boolean = false,
    val cameraConnected: Boolean = false,
    val cameraError: String? = null,
    val useFrontCamera: Boolean = false,
    val movement: DetectedMovement = DetectedMovement.IDLE,
    val statusHeadline: String = "Monitoring paused",
    val aiTrackingStatus: String = "Paused",
    val aiTrackingSubtitle: String = "Tap Start monitoring to analyze movement",
    val cameraStatusText: String = "Disconnected",
    val cameraSubtitleText: String = "Camera inactive",
    val poseLandmarks: Map<Int, NormalizedLandmarkPoint> = emptyMap(),
    val poseBoundingBox: NormalizedRect? = null,
    val poseConfidence: Float = 0f,
    val isFallWarning: Boolean = false,
    val selectedTab: DashboardTab = DashboardTab.HOME,
)
