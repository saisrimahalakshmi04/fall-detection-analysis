package com.example.simats.ui.monitoring

import com.example.simats.data.repository.CctvCamera
import com.example.simats.data.repository.CctvTestResult
import com.example.simats.data.repository.LiveFeedData
import com.example.simats.ui.dashboard.DashboardTab

enum class MonitoringCameraSource(val label: String) {
    CCTV("CCTV Camera"),
    PHONE("Phone Camera"),
}

enum class CctvMonitoringStatus {
    STOPPED,
    ACTIVE,
    PAUSED,
    CONNECTING,
}

data class LiveMonitoringUiState(
    val liveFeedData: LiveFeedData = LiveFeedData(),
    val selectedCameraSource: MonitoringCameraSource = MonitoringCameraSource.CCTV,

    // CCTV Fields
    val selectedCameraId: String? = null,
    val registeredCameras: List<CctvCamera> = emptyList(),
    val monitoringStatus: CctvMonitoringStatus = CctvMonitoringStatus.STOPPED,
    val isPrivacyModeOn: Boolean = false,
    val isFullscreen: Boolean = false,
    val isLoadingCameras: Boolean = false,
    val isVerifyingStream: Boolean = false,
    val isFramesReceived: Boolean = false,
    val currentFps: Int = 15,
    val currentResolution: String = "1280x720",
    val cameraError: String? = null,
    val testConnectionResult: CctvTestResult? = null,
    val isTestingConnection: Boolean = false,
    val showAddEditCameraDialog: Boolean = false,
    val editingCamera: CctvCamera? = null,
    val showManageCamerasDialog: Boolean = false,

    // Phone Camera Fields
    val isPhoneCameraActive: Boolean = false,
    val hasCameraPermission: Boolean = false,
    val isFrontCamera: Boolean = false,
    val movement: DetectedMovement = DetectedMovement.IDLE,
    val handGesture: HandGesture = HandGesture.NONE,
    val poseLandmarks: Map<Int, NormalizedLandmarkPoint> = emptyMap(),
    val poseBoundingBox: NormalizedRect? = null,
    val poseConfidence: Float = 0f,
    val personTrackingId: Int = 1,
    val detectedObjects: List<DetectedObjectBox> = emptyList(),
    val recentActionNotifications: List<LiveActionNotification> = emptyList(),

    // Real-Time AI Telemetry & Debugging Metrics
    val fallDetectionState: FallDetectionState = FallDetectionState.NORMAL,
    val torsoAngleDeg: Float = 0f,
    val downwardVelocity: Float = 0f,
    val hipVelocity: Float = 0f,
    val shoulderVelocity: Float = 0f,
    val hipCenter: Pair<Float, Float>? = null,
    val visibleLandmarksCount: Int = 0,
    val processedFramesCount: Long = 0L,
    val estimatedFps: Float = 0f,
    val fallConfidenceScore: Float = 0f,
    val isDebugPanelExpanded: Boolean = true,

    // Common Status and Headlines
    val statusHeadline: String = "Monitoring stopped",
    val statusBadge: String = "Stopped",
    val aiTrackingStatus: String = "Inactive",
    val aiTrackingSubtitle: String = "Tap \"ENABLE CCTV MONITORING\" to connect stream",
    val cameraStatusText: String = "Disconnected",
    val cameraSubtitleText: String = "No CCTV camera connected",
    val isFallWarning: Boolean = false,
    val fallWarningMessage: String? = null,
    val selectedTab: DashboardTab = DashboardTab.HOME,
) {
    val selectedCctvCamera: CctvCamera?
        get() = registeredCameras.firstOrNull { it.id == selectedCameraId } ?: registeredCameras.firstOrNull()

    val isCctvActive: Boolean
        get() = selectedCameraSource == MonitoringCameraSource.CCTV &&
                monitoringStatus == CctvMonitoringStatus.ACTIVE &&
                isFramesReceived &&
                !isPrivacyModeOn

    val isPhoneActive: Boolean
        get() = selectedCameraSource == MonitoringCameraSource.PHONE &&
                isPhoneCameraActive &&
                hasCameraPermission

    val isMonitoringActive: Boolean
        get() = if (selectedCameraSource == MonitoringCameraSource.CCTV) isCctvActive else isPhoneActive

    val isCameraConnected: Boolean
        get() = if (selectedCameraSource == MonitoringCameraSource.CCTV) {
            (selectedCctvCamera?.connectionStatus?.equals("CONNECTED", ignoreCase = true) == true) ||
                    (isFramesReceived && monitoringStatus == CctvMonitoringStatus.ACTIVE)
        } else {
            isPhoneCameraActive && hasCameraPermission
        }

    val selectedRoom: String
        get() = if (selectedCameraSource == MonitoringCameraSource.CCTV) {
            selectedCctvCamera?.roomName ?: "Living room"
        } else {
            liveFeedData.selectedRoom.ifBlank { "Living room" }
        }

    val currentCameraDisplayName: String
        get() = if (selectedCameraSource == MonitoringCameraSource.CCTV) {
            selectedCctvCamera?.cameraName ?: "CCTV Camera"
        } else {
            if (isFrontCamera) "Phone Camera (Front)" else "Phone Camera (Back)"
        }
}
