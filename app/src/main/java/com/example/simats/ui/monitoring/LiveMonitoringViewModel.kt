package com.example.simats.ui.monitoring

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.DashboardRepository
import com.example.simats.data.repository.DetectionResultRepository
import com.example.simats.data.repository.EmergencyRepository
import com.example.simats.data.repository.EventTagType
import com.example.simats.data.repository.FallEvidenceManager
import com.example.simats.data.repository.FallIncident
import com.example.simats.data.repository.HistoryRepository
import com.example.simats.data.repository.LiveMonitoringRepository
import com.example.simats.data.repository.LocationHelper
import com.example.simats.data.repository.NotificationTagType
import com.example.simats.data.repository.NotificationsRepository
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.TimelineEvent
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LiveMonitoringViewModel(
    repository: LiveMonitoringRepository = LiveMonitoringRepository(),
    private val dashboardRepository: DashboardRepository = DashboardRepository(),
    private val historyRepository: HistoryRepository = HistoryRepository(),
    private val notificationsRepository: NotificationsRepository = NotificationsRepository(),
) : ViewModel() {

    private val feedData = repository.getLiveFeedData()
    private var lastRealFallAlertMs: Long = 0L

    private val _uiState = MutableStateFlow(
        LiveMonitoringUiState(
            liveFeedData = feedData,
            selectedRoom = feedData.selectedRoom,
            isMonitoring = false,
        ),
    )
    val uiState: StateFlow<LiveMonitoringUiState> = _uiState.asStateFlow()

    fun onRoomSelected(room: String) {
        _uiState.update { state ->
            state.copy(
                selectedRoom = room,
                cameraSubtitleText = if (state.cameraConnected) {
                    "$room · ${if (state.useFrontCamera) "Front" else "Rear"} camera active"
                } else {
                    "Camera inactive"
                },
            )
        }
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun syncCameraPermission(granted: Boolean) {
        _uiState.update { it.copy(hasCameraPermission = granted) }
    }

    fun onCameraPermissionResult(granted: Boolean) {
        if (granted) {
            _uiState.update { it.copy(hasCameraPermission = true, cameraError = null) }
            startMonitoring()
        } else {
            _uiState.update {
                it.copy(
                    hasCameraPermission = false,
                    isMonitoring = false,
                    cameraConnected = false,
                    cameraStatusText = "Disconnected",
                    cameraSubtitleText = "Camera permission denied",
                    cameraError = "Camera permission is required for live AI movement monitoring.",
                    aiTrackingStatus = "Paused",
                    aiTrackingSubtitle = "Allow camera access to start tracking",
                    statusHeadline = "Camera permission required",
                )
            }
        }
    }

    fun startMonitoring() {
        val email = ProfileRepository.getCurrentProfile().email
        _uiState.update { state ->
            state.copy(
                isMonitoring = true,
                cameraError = null,
                movement = DetectedMovement.NO_PERSON,
                statusHeadline = "Scanning for movement...",
                aiTrackingStatus = "Active",
                aiTrackingSubtitle = "Starting on-device AI pose detector...",
                cameraStatusText = "Connecting",
                cameraSubtitleText = "Opening ${if (state.useFrontCamera) "front" else "rear"} camera...",
                isFallWarning = false,
            )
        }
        viewModelScope.launch {
            dashboardRepository.toggleMonitoring(email, true)
        }
    }

    fun pauseMonitoring() {
        val email = ProfileRepository.getCurrentProfile().email
        _uiState.update { state ->
            state.copy(
                isMonitoring = false,
                cameraConnected = false,
                movement = DetectedMovement.IDLE,
                statusHeadline = "Monitoring paused",
                aiTrackingStatus = "Paused",
                aiTrackingSubtitle = "Tap Start monitoring to analyze movement",
                cameraStatusText = "Disconnected",
                cameraSubtitleText = "Camera paused",
                poseLandmarks = emptyMap(),
                poseBoundingBox = null,
                poseConfidence = 0f,
                isFallWarning = false,
            )
        }
        viewModelScope.launch {
            dashboardRepository.toggleMonitoring(email, false)
        }
    }

    fun toggleCameraLens() {
        _uiState.update { state ->
            val nextFront = !state.useFrontCamera
            state.copy(
                useFrontCamera = nextFront,
                poseLandmarks = emptyMap(),
                poseBoundingBox = null,
                cameraSubtitleText = if (state.isMonitoring) {
                    "${state.selectedRoom} · Switching to ${if (nextFront) "Front" else "Rear"} camera..."
                } else {
                    "Camera inactive"
                },
            )
        }
    }

    fun onCameraConnectionChanged(connected: Boolean, error: String? = null) {
        _uiState.update { state ->
            if (!state.isMonitoring && !connected) {
                state.copy(
                    cameraConnected = false,
                    cameraStatusText = "Disconnected",
                    cameraSubtitleText = "Camera paused",
                    cameraError = error,
                )
            } else {
                val lensLabel = if (state.useFrontCamera) "Front" else "Rear"
                state.copy(
                    cameraConnected = connected,
                    cameraError = error,
                    cameraStatusText = if (connected) "Connected" else "Disconnected",
                    cameraSubtitleText = when {
                        error != null -> error
                        connected -> "${state.selectedRoom} · $lensLabel camera (On-device AI)"
                        else -> "Camera unavailable"
                    },
                )
            }
        }
    }

    fun onPoseAnalysisResult(
        context: Context,
        result: PoseAnalysisResult,
        fallbackPhotoPath: String? = null,
        preRollVideoPath: String? = null,
        onRealFallConfirmed: () -> Unit = {},
    ) {
        if (!_uiState.value.isMonitoring) return

        val trackingStatus = when (result.movement) {
            DetectedMovement.NO_PERSON -> "No person detected"
            DetectedMovement.POSSIBLE_FALL,
            DetectedMovement.CONFIRMED_FALL -> "Alert"
            DetectedMovement.IDLE -> "Paused"
            else -> "Active"
        }

        val confidencePct = (result.confidence * 100f).toInt().coerceIn(0, 100)
        val subtitle = when (result.movement) {
            DetectedMovement.NO_PERSON -> "No person detected in frame"
            DetectedMovement.POSSIBLE_FALL -> "Warning · Sudden downward movement detected"
            DetectedMovement.CONFIRMED_FALL -> "Warning · Confirmed fall pattern ($confidencePct%)"
            else -> "${result.movement.headline} · $confidencePct% confidence"
        }

        _uiState.update { state ->
            state.copy(
                movement = result.movement,
                statusHeadline = result.movement.headline,
                aiTrackingStatus = trackingStatus,
                aiTrackingSubtitle = subtitle,
                poseLandmarks = result.landmarks,
                poseBoundingBox = result.boundingBox,
                poseConfidence = result.confidence,
                isFallWarning = result.isFallWarning,
            )
        }

        if (result.isFallConfirmed) {
            val now = System.currentTimeMillis()
            if (now - lastRealFallAlertMs >= 20_000L) {
                lastRealFallAlertMs = now
                val incidentId = result.incidentId ?: FallEvidenceManager.generateIncidentId()
                val photoPath = result.capturedPhotoPath ?: fallbackPhotoPath
                dispatchRealFallAlert(
                    context = context,
                    incidentId = incidentId,
                    confidencePct = confidencePct,
                    torsoAngleDeg = result.torsoAngleDeg,
                    photoPath = photoPath,
                    preRollVideoPath = preRollVideoPath,
                    onComplete = onRealFallConfirmed,
                )
            }
        }
    }

    private fun dispatchRealFallAlert(
        context: Context,
        incidentId: String,
        confidencePct: Int,
        torsoAngleDeg: Float,
        photoPath: String?,
        preRollVideoPath: String?,
        onComplete: () -> Unit,
    ) {
        val email = ProfileRepository.getCurrentProfile().email.trim()
        val personName = EmergencyRepository.resolveActualPersonName()
        val room = _uiState.value.selectedRoom
        val timeStr = SimpleDateFormat("h:mm:ss a", Locale.ENGLISH).format(Date())
        val fullDateTime = SimpleDateFormat("dd MMM yyyy · h:mm:ss a", Locale.ENGLISH).format(Date())
        val gpsText = LocationHelper.getBestLastKnownLocation(context)?.displayText ?: ""
        val detectionLabel = "Possible Fall (AI Pose · $confidencePct% confidence · ${torsoAngleDeg.toInt()}° tilt)"

        DetectionResultRepository.recordDetection(
            room = room,
            confidencePercent = confidencePct,
            isSimulated = false,
            detailNote = " (Posture angle ${torsoAngleDeg.toInt()}°)",
        )

        val verifiedPreRoll = preRollVideoPath?.takeIf {
            FallEvidenceManager.verifyVideoBelongsToIncident(incidentId, it).isValid
        }

        val incident = FallIncident(
            incidentId = incidentId,
            personName = personName,
            detectedAt = fullDateTime,
            roomName = room,
            detectionResult = detectionLabel,
            status = "Alert Active",
            photoPath = photoPath,
            videoPath = verifiedPreRoll,
            isRecordingVideo = true,
            recordingStartTime = fullDateTime,
            recordingEndTime = "",
            recordingStatus = "RECORDING",
            gpsLocation = gpsText,
            notificationStatus = "Countdown active",
            isSimulated = false,
        )
        EmergencyRepository.setActiveIncident(incident)

        viewModelScope.launch {
            dashboardRepository.updateSafetyStatus(
                email = email,
                status = "Emergency",
                headline = "$personName: Possible fall in $room!",
                subtext = "Real-time AI pose detection captured incident $incidentId at $timeStr.",
                isMonitoringActive = true,
            )

            historyRepository.addEvent(
                email = email,
                event = TimelineEvent(
                    id = incidentId,
                    dateString = fullDateTime,
                    tagText = "Emergency",
                    tagType = EventTagType.EMERGENCY,
                    title = "Possible fall · $room",
                    subtitle = "$personName · $detectionLabel",
                    isRedDot = true,
                    incidentId = incidentId,
                    personName = personName,
                    roomName = room,
                    photoPath = photoPath,
                    videoPath = verifiedPreRoll,
                    recordingStartTime = fullDateTime,
                    recordingEndTime = "",
                    recordingStatus = "RECORDING",
                    detectionResult = detectionLabel,
                    notificationStatus = "Countdown active",
                    gpsLocation = gpsText,
                ),
            )

            notificationsRepository.addNotification(
                email = email,
                title = "Possible fall detected for $personName ($room)",
                description = "Incident $incidentId detected at $timeStr by on-device AI pose tracking.",
                timeText = timeStr,
                tagText = "Emergency",
                tagType = NotificationTagType.EMERGENCY,
            )

            // Upload real captured photo to backend in background
            if (!photoPath.isNullOrBlank()) {
                val uploadedUrl = FallEvidenceManager.uploadEvidence(
                    email = email,
                    incidentId = incidentId,
                    mediaType = "photo",
                    file = File(photoPath),
                )
                if (!uploadedUrl.isNullOrBlank()) {
                    EmergencyRepository.updateIncidentById(incidentId) { it.copy(photoUrl = uploadedUrl) }
                    historyRepository.updateEventByIncidentId(
                        email = email,
                        incidentId = incidentId,
                        photoUrl = uploadedUrl,
                    )
                }
            }

            onComplete()
        }
    }

    /**
     * Separate testing feature: clearly marked as Simulated Test so it never pretends
     * a real camera fall occurred or creates fake photo/video evidence.
     */
    fun triggerFallSimulation(context: Context, onFallTriggered: () -> Unit = {}) {
        val email = ProfileRepository.getCurrentProfile().email.trim()
        val personName = EmergencyRepository.resolveActualPersonName()
        val room = _uiState.value.selectedRoom
        val incidentId = "TEST-${FallEvidenceManager.generateIncidentId().removePrefix("INC-")}"
        val timeStr = SimpleDateFormat("h:mm:ss a", Locale.ENGLISH).format(Date())
        val fullDateTime = SimpleDateFormat("dd MMM yyyy · h:mm:ss a", Locale.ENGLISH).format(Date())
        val gpsText = LocationHelper.getBestLastKnownLocation(context)?.displayText ?: ""

        DetectionResultRepository.recordDetection(
            room = room,
            confidencePercent = 0,
            isSimulated = true,
        )

        EmergencyRepository.setActiveIncident(
            FallIncident(
                incidentId = incidentId,
                personName = personName,
                detectedAt = fullDateTime,
                roomName = room,
                detectionResult = "Simulated Fall Test (Manual trigger)",
                status = "Test Alert Active",
                photoPath = null,
                videoPath = null,
                isRecordingVideo = false,
                recordingStatus = "UNAVAILABLE",
                gpsLocation = gpsText,
                notificationStatus = "Test countdown active",
                isSimulated = true,
            ),
        )

        viewModelScope.launch {
            dashboardRepository.updateSafetyStatus(
                email = email,
                status = "Warning",
                headline = "Simulated fall test ($room)",
                subtext = "Test simulation triggered for $personName at $timeStr (not a real camera fall).",
                isMonitoringActive = _uiState.value.isMonitoring,
            )

            historyRepository.addEvent(
                email = email,
                event = TimelineEvent(
                    id = incidentId,
                    dateString = fullDateTime,
                    tagText = "Simulated",
                    tagType = EventTagType.DISMISSED,
                    title = "Simulated fall test · $room",
                    subtitle = "$personName · Manual simulation test triggered by user (not a real fall)",
                    isRedDot = false,
                    incidentId = incidentId,
                    personName = personName,
                    roomName = room,
                    detectionResult = "Simulated Fall Test",
                    notificationStatus = "Test mode",
                    gpsLocation = gpsText,
                ),
            )

            notificationsRepository.addNotification(
                email = email,
                title = "Simulated fall test ($room)",
                description = "Test alert triggered manually at $timeStr to verify alert workflow.",
                timeText = timeStr,
                tagText = "Test",
                tagType = NotificationTagType.SAFE,
            )

            onFallTriggered()
        }
    }
}
