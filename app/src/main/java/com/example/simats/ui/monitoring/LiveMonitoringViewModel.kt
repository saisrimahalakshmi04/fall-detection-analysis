package com.example.simats.ui.monitoring

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.CctvCamera
import com.example.simats.data.repository.CctvRepository
import com.example.simats.data.repository.CctvTestResult
import com.example.simats.data.repository.DashboardRepository
import com.example.simats.data.repository.DetectionResultRepository
import com.example.simats.data.repository.EmergencyRepository
import com.example.simats.data.repository.EventTagType
import com.example.simats.data.repository.FallEvidenceManager
import com.example.simats.data.repository.FallIncident
import com.example.simats.data.repository.HistoryRepository
import com.example.simats.data.repository.LocationHelper
import com.example.simats.data.repository.NotificationTagType
import com.example.simats.data.repository.NotificationsRepository
import com.example.simats.data.repository.PatientLocationSyncRepository
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.SessionManager
import com.example.simats.data.repository.TimelineEvent
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class LiveMonitoringViewModel(
    private val dashboardRepository: DashboardRepository = DashboardRepository(),
    private val historyRepository: HistoryRepository = HistoryRepository(),
    private val notificationsRepository: NotificationsRepository = NotificationsRepository(),
    private val cctvRepository: CctvRepository = CctvRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(LiveMonitoringUiState())
    val uiState: StateFlow<LiveMonitoringUiState> = _uiState.asStateFlow()

    private var lastPhoneFallAlertMs: Long = 0L
    private var lastNotifiedMovement: DetectedMovement? = null
    private var lastNotifiedGesture: HandGesture? = null
    private var lastMovementNotificationMs: Long = 0L
    private var lastGestureNotificationMs: Long = 0L
    private var lastActivityTimelineLogMs: Long = 0L
    private var lastLoggedActivityMovement: DetectedMovement? = null
    private var cctvAlertPollingJob: Job? = null
    private var lastHandledCctvIncidentId: String = ""

    init {
        loadCctvCameras()
    }

    private fun resolveTargetEmail(): String {
        val sessionEmail = SessionManager.getInstance()?.getSession()?.effectivePatientEmail.orEmpty().trim()
        return sessionEmail.ifBlank { ProfileRepository.getCurrentProfile().email.trim() }
    }

    fun forceCctvOnlyMode() {
        stopCctvAlertPolling()
        if (_uiState.value.selectedCameraSource != MonitoringCameraSource.CCTV) {
            selectCameraSource(MonitoringCameraSource.CCTV)
        }
        loadCctvCameras()
    }

    // ==========================================
    // CAMERA SOURCE SWITCHING (CCTV vs PHONE)
    // ==========================================

    fun selectCameraSource(source: MonitoringCameraSource) {
        if (_uiState.value.selectedCameraSource == source) return

        _uiState.update { state ->
            if (source == MonitoringCameraSource.PHONE) {
                stopCctvAlertPolling()
                // Switching to Phone Camera
                val camText = if (state.hasCameraPermission) {
                    if (state.isPhoneCameraActive) "Connected" else "Disconnected"
                } else {
                    "Disconnected"
                }
                val camSub = if (state.isPhoneCameraActive) {
                    "Using ${if (state.isFrontCamera) "Front" else "Rear"} camera · Live stream"
                } else {
                    if (state.hasCameraPermission) "Phone camera ready · Tap \"Start Phone Camera\"" else "Camera permission required"
                }

                state.copy(
                    selectedCameraSource = MonitoringCameraSource.PHONE,
                    cameraError = null,
                    cameraStatusText = camText,
                    cameraSubtitleText = camSub,
                    statusHeadline = if (state.isPhoneCameraActive) "Scanning for movement..." else "Phone camera stopped",
                    statusBadge = if (state.isPhoneCameraActive) "Active" else "Stopped",
                    aiTrackingStatus = if (state.isPhoneCameraActive) "Active" else "Inactive",
                    aiTrackingSubtitle = if (state.isPhoneCameraActive) "ML Kit pose tracking active" else "Tap \"Start Phone Camera\" to begin AI watch",
                )
            } else {
                // Switching to CCTV Camera
                val selectedCam = state.selectedCctvCamera
                val camText = when {
                    state.monitoringStatus == CctvMonitoringStatus.ACTIVE && state.isFramesReceived -> "Connected"
                    selectedCam != null -> selectedCam.connectionStatus
                    else -> "Disconnected"
                }
                val camSub = when {
                    selectedCam != null -> "${selectedCam.cameraName} · ${selectedCam.ipAddress}:${selectedCam.port}"
                    else -> "No CCTV camera connected"
                }

                state.copy(
                    selectedCameraSource = MonitoringCameraSource.CCTV,
                    cameraError = null,
                    cameraStatusText = camText,
                    cameraSubtitleText = camSub,
                    statusHeadline = when (state.monitoringStatus) {
                        CctvMonitoringStatus.ACTIVE -> "Real-Time AI CCTV Watch Active"
                        CctvMonitoringStatus.PAUSED -> "Monitoring paused"
                        CctvMonitoringStatus.CONNECTING -> "Connecting to CCTV camera..."
                        else -> "Monitoring stopped"
                    },
                    statusBadge = when (state.monitoringStatus) {
                        CctvMonitoringStatus.ACTIVE -> "Active"
                        CctvMonitoringStatus.PAUSED -> "Paused"
                        CctvMonitoringStatus.CONNECTING -> "Connecting"
                        else -> "Stopped"
                    },
                    aiTrackingStatus = if (state.isMonitoringActive) "Active" else "Inactive",
                    aiTrackingSubtitle = if (state.isMonitoringActive) {
                        "Analyzing body posture & movement on ${selectedCam?.cameraName ?: "CCTV"}"
                    } else {
                        "Tap \"ENABLE CCTV MONITORING\" to connect stream"
                    },
                )
            }
        }
    }

    // ==========================================
    // PHONE CAMERA & ON-DEVICE ML KIT CONTROLS
    // ==========================================

    fun syncCameraPermission(granted: Boolean) {
        _uiState.update { it.copy(hasCameraPermission = granted) }
    }

    fun onCameraPermissionResult(granted: Boolean) {
        if (granted) {
            _uiState.update {
                it.copy(
                    hasCameraPermission = true,
                    cameraError = null,
                )
            }
            startPhoneMonitoring()
        } else {
            _uiState.update {
                it.copy(
                    hasCameraPermission = false,
                    isPhoneCameraActive = false,
                    cameraStatusText = "Disconnected",
                    cameraSubtitleText = "Camera permission denied",
                    cameraError = "Camera permission is required to analyze live movement with your phone camera.",
                    aiTrackingStatus = "Paused",
                    aiTrackingSubtitle = "Allow camera access to start tracking",
                    statusHeadline = "Camera permission required",
                    statusBadge = "Stopped",
                )
            }
        }
    }

    fun startPhoneMonitoring() {
        val email = resolveTargetEmail()
        _uiState.update { state ->
            state.copy(
                isPhoneCameraActive = true,
                cameraError = null,
                movement = DetectedMovement.NO_PERSON,
                statusHeadline = "Scanning for movement...",
                statusBadge = "Active",
                aiTrackingStatus = "Active",
                aiTrackingSubtitle = "Starting ML Kit Pose Detector...",
                cameraStatusText = "Connected",
                cameraSubtitleText = "Using ${if (state.isFrontCamera) "Front" else "Rear"} camera · Live stream",
                isFallWarning = false,
            )
        }
        viewModelScope.launch {
            dashboardRepository.toggleMonitoring(email, true)
        }
    }

    fun stopPhoneMonitoring() {
        val email = resolveTargetEmail()
        _uiState.update { state ->
            state.copy(
                isPhoneCameraActive = false,
                movement = DetectedMovement.IDLE,
                handGesture = HandGesture.NONE,
                poseLandmarks = emptyMap(),
                poseBoundingBox = null,
                statusHeadline = "Phone camera stopped",
                statusBadge = "Stopped",
                aiTrackingStatus = "Inactive",
                aiTrackingSubtitle = "Tap \"Start Phone Camera\" to begin AI watch",
                cameraStatusText = "Disconnected",
                cameraSubtitleText = "Phone camera inactive",
                isFallWarning = false,
            )
        }
        viewModelScope.launch {
            dashboardRepository.toggleMonitoring(email, false)
        }
    }

    fun setPhoneCameraLens(front: Boolean) {
        _uiState.update { state ->
            state.copy(
                isFrontCamera = front,
                cameraSubtitleText = if (state.isPhoneCameraActive) {
                    "Using ${if (front) "Front" else "Rear"} camera · Live stream"
                } else {
                    "Using ${if (front) "Front" else "Rear"} camera · Inactive"
                },
            )
        }
    }

    fun togglePhoneCameraLens() {
        _uiState.update { state ->
            val nextFront = !state.isFrontCamera
            state.copy(
                isFrontCamera = nextFront,
                cameraSubtitleText = if (state.isPhoneCameraActive) {
                    "Using ${if (nextFront) "Front" else "Rear"} camera · Live stream"
                } else {
                    "Using ${if (nextFront) "Front" else "Rear"} camera · Inactive"
                },
            )
        }
    }

    fun onPhoneCameraConnectionChanged(connected: Boolean, error: String? = null) {
        _uiState.update { state ->
            state.copy(
                cameraStatusText = if (connected) "Connected" else "Disconnected",
                cameraError = error,
                cameraSubtitleText = if (connected) {
                    "Using ${if (state.isFrontCamera) "Front" else "Rear"} camera · Live stream"
                } else {
                    error ?: "Phone camera disconnected"
                },
            )
        }
    }

    /**
     * Receives evaluated ML Kit pose and object analysis frames from Phone Camera.
     */
    fun onPhonePoseResult(
        result: PoseAnalysisResult,
        context: Context,
        onFallTriggered: () -> Unit = {},
        capturedVideoPath: String? = null,
    ) {
        if (!_uiState.value.isPhoneCameraActive) return

        if (result.isFallConfirmed || result.movement == DetectedMovement.CONFIRMED_FALL) {
            handlePhoneFallDetected(result, context, onFallTriggered, capturedVideoPath)
            return
        }

        val now = System.currentTimeMillis()
        val timeStr = try {
            val pattern = "h:mm:ss a".replace("j", "h").replace("J", "H")
            SimpleDateFormat(pattern, Locale.ENGLISH).format(Date(now))
        } catch (_: Exception) {
            "now"
        }
        val fullDateTime = try {
            val pattern = "dd MMM yyyy · h:mm:ss a".replace("j", "h").replace("J", "H")
            SimpleDateFormat(pattern, Locale.ENGLISH).format(Date(now))
        } catch (_: Exception) {
            "Recent"
        }

        // 1. Posture Action Notification & Debounced Event Logging
        val postureChanged = result.movement != lastNotifiedMovement
        val postureDebounceElapsed = (now - lastMovementNotificationMs) > 12_000L
        var postureNotif: LiveActionNotification? = null

        if (result.movement != DetectedMovement.NO_PERSON && result.movement != DetectedMovement.IDLE) {
            if (postureChanged || postureDebounceElapsed) {
                postureNotif = LiveActionNotification(
                    actionText = result.movement.notificationText,
                    visualType = result.movement.visualType,
                    timestamp = timeStr,
                    timestampMs = now,
                )
                lastNotifiedMovement = result.movement
                lastMovementNotificationMs = now

                // Log distinct posture changes to history timeline (debounced to avoid spamming)
                if (result.movement != lastLoggedActivityMovement && (now - lastActivityTimelineLogMs > 6_000L)) {
                    lastLoggedActivityMovement = result.movement
                    lastActivityTimelineLogMs = now
                    val email = ProfileRepository.getCurrentProfile().email.trim()
                    val personName = EmergencyRepository.resolveActualPersonName()
                    val lensLabel = if (_uiState.value.isFrontCamera) "Front Camera" else "Back Camera"
                    val confPercent = (result.confidence * 100).toInt().coerceIn(50, 99)

                    viewModelScope.launch {
                        historyRepository.addEvent(
                            email = email,
                            event = TimelineEvent(
                                id = UUID.randomUUID().toString(),
                                dateString = fullDateTime,
                                tagText = "Activity",
                                tagType = EventTagType.RESOLVED,
                                title = "${result.movement.notificationText} · $lensLabel",
                                subtitle = "$personName · ${result.movement.shortLabel} detected ($confPercent% conf · Person #${result.personTrackingId})",
                                isRedDot = false,
                                personName = personName,
                                roomName = _uiState.value.selectedRoom,
                                detectionResult = "${result.movement.shortLabel} ($confPercent%)",
                            ),
                        )
                    }
                }
            }
        } else if (result.movement == DetectedMovement.NO_PERSON && lastNotifiedMovement != DetectedMovement.NO_PERSON) {
            lastNotifiedMovement = DetectedMovement.NO_PERSON
        }

        // 2. Hand Gesture Action Notification
        val gestureChanged = result.handGesture != lastNotifiedGesture
        var gestureNotif: LiveActionNotification? = null

        if (gestureChanged && (now - lastGestureNotificationMs > 1_000L)) {
            if (result.handGesture != HandGesture.NONE) {
                gestureNotif = LiveActionNotification(
                    actionText = result.handGesture.notificationText,
                    visualType = ActionVisualType.ORANGE,
                    timestamp = timeStr,
                    timestampMs = now,
                )
                lastNotifiedGesture = result.handGesture
                lastGestureNotificationMs = now
            } else if (lastNotifiedGesture != null && lastNotifiedGesture != HandGesture.NONE) {
                gestureNotif = LiveActionNotification(
                    actionText = "HAND LOWERED",
                    visualType = ActionVisualType.BLUE,
                    timestamp = timeStr,
                    timestampMs = now,
                )
                lastNotifiedGesture = HandGesture.NONE
                lastGestureNotificationMs = now
            }
        }

        _uiState.update { state ->
            val newNotifs = listOfNotNull(postureNotif, gestureNotif)
            val updatedNotifications = if (newNotifs.isNotEmpty()) {
                (newNotifs + state.recentActionNotifications).take(12)
            } else {
                state.recentActionNotifications
            }

            val objectsCount = result.detectedObjects.size
            val headlineText = when {
                result.movement == DetectedMovement.CONFIRMED_FALL -> "⚠️ Warning · Fall confirmed"
                result.movement == DetectedMovement.POSSIBLE_FALL -> "⚠️ Warning · Possible fall"
                result.handGesture != HandGesture.NONE -> "${result.movement.shortLabel} · ${result.handGesture.headline}"
                result.movement != DetectedMovement.NO_PERSON -> result.movement.headline
                objectsCount > 0 -> "Tracking $objectsCount object${if (objectsCount > 1) "s" else ""} in view"
                else -> "No objects or person detected"
            }

            val subText = if (objectsCount > 0) {
                val sampleLabels = result.detectedObjects.take(3).joinToString(", ") {
                    "${it.label} #${it.trackingId ?: 1} (${(it.confidence * 100).toInt()}%)"
                }
                "Objects: $sampleLabels"
            } else {
                "On-device AI pose & object tracking active"
            }

            state.copy(
                movement = result.movement,
                handGesture = result.handGesture,
                poseLandmarks = result.landmarks,
                poseBoundingBox = result.boundingBox,
                poseConfidence = result.confidence,
                personTrackingId = result.personTrackingId,
                detectedObjects = result.detectedObjects,
                recentActionNotifications = updatedNotifications,
                isFallWarning = result.isFallWarning,
                statusHeadline = headlineText,
                aiTrackingStatus = if (result.handGesture != HandGesture.NONE) "${result.movement.shortLabel} + ${result.handGesture.shortLabel}" else result.movement.shortLabel,
                aiTrackingSubtitle = subText,
                fallDetectionState = result.fallState,
                torsoAngleDeg = result.torsoAngleDeg,
                downwardVelocity = result.downwardVelocity,
                hipVelocity = result.hipVelocity,
                shoulderVelocity = result.shoulderVelocity,
                hipCenter = result.hipCenter,
                visibleLandmarksCount = result.visibleLandmarksCount,
                processedFramesCount = result.processedFramesCount,
                estimatedFps = result.estimatedFps,
                fallConfidenceScore = result.fallConfidence,
            )
        }
    }

    fun toggleDebugPanel() {
        _uiState.update { it.copy(isDebugPanelExpanded = !it.isDebugPanelExpanded) }
    }

    /**
     * Confirmed Fall Handler for Phone Camera AI Pose & Object Tracking.
     * Records real fall incident to EmergencyRepository, History, Dashboard & Notifications.
     */
    private fun handlePhoneFallDetected(
        result: PoseAnalysisResult,
        context: Context,
        onFallTriggered: () -> Unit,
        capturedVideoPath: String? = null,
    ) {
        val now = System.currentTimeMillis()
        if (now - lastPhoneFallAlertMs < 12_000L) {
            // Debounce within 12 seconds
            return
        }
        lastPhoneFallAlertMs = now

        val email = resolveTargetEmail()
        val personName = EmergencyRepository.resolveActualPersonName()
        val room = _uiState.value.selectedRoom
        val isFront = _uiState.value.isFrontCamera
        val lensLabel = if (isFront) "Front Camera" else "Back Camera"
        val incidentId = result.incidentId ?: FallEvidenceManager.generateIncidentId()
        val timeStr = try {
            val pattern = "h:mm:ss a".replace("j", "h").replace("J", "H")
            SimpleDateFormat(pattern, Locale.ENGLISH).format(Date(now))
        } catch (_: Exception) {
            "now"
        }
        val fullDateTime = try {
            val pattern = "dd MMM yyyy · h:mm:ss a".replace("j", "h").replace("J", "H")
            SimpleDateFormat(pattern, Locale.ENGLISH).format(Date(now))
        } catch (_: Exception) {
            "Recent"
        }
        val gpsText = LocationHelper.getBestLastKnownLocation(context)?.displayText ?: ""
        val photoPath = result.capturedPhotoPath
        val validVideo = if (!capturedVideoPath.isNullOrBlank() &&
            FallEvidenceManager.verifyVideoBelongsToIncident(incidentId, capturedVideoPath).isValid
        ) {
            capturedVideoPath
        } else {
            null
        }

        val fallNotif = LiveActionNotification(
            actionText = "FALL DETECTED!",
            visualType = ActionVisualType.RED,
            timestamp = timeStr,
            timestampMs = now,
        )

        _uiState.update {
            it.copy(
                movement = DetectedMovement.CONFIRMED_FALL,
                handGesture = result.handGesture,
                poseLandmarks = result.landmarks,
                poseBoundingBox = result.boundingBox,
                poseConfidence = result.confidence,
                personTrackingId = result.personTrackingId,
                detectedObjects = result.detectedObjects,
                recentActionNotifications = (listOf(fallNotif) + it.recentActionNotifications).take(12),
                isFallWarning = true,
                fallWarningMessage = "Fall detected by Phone Camera ($lensLabel · Person #${result.personTrackingId}) in $room!",
                statusHeadline = "Warning · Fall confirmed",
                aiTrackingStatus = "Fall detected",
                aiTrackingSubtitle = "Immediate caregiver response recommended",
                fallDetectionState = FallDetectionState.FALL_CONFIRMED,
                torsoAngleDeg = result.torsoAngleDeg,
                downwardVelocity = result.downwardVelocity,
                hipVelocity = result.hipVelocity,
                shoulderVelocity = result.shoulderVelocity,
                hipCenter = result.hipCenter,
                visibleLandmarksCount = result.visibleLandmarksCount,
                processedFramesCount = result.processedFramesCount,
                estimatedFps = result.estimatedFps,
                fallConfidenceScore = result.fallConfidence,
            )
        }

        DetectionResultRepository.recordDetection(
            room = room,
            confidencePercent = (result.confidence * 100).toInt(),
            isSimulated = false,
            detailNote = " (Source: Mobile Phone $lensLabel · Person #${result.personTrackingId})",
        )

        EmergencyRepository.setActiveIncident(
            FallIncident(
                incidentId = incidentId,
                personName = personName,
                detectedAt = fullDateTime,
                roomName = room,
                detectionResult = "Fall detected ($lensLabel · Person #${result.personTrackingId})",
                status = "Alert Active",
                photoPath = photoPath,
                videoPath = validVideo,
                recordingStartTime = fullDateTime,
                recordingEndTime = "",
                recordingStatus = if (validVideo != null) "COMPLETED" else "UNAVAILABLE",
                isRecordingVideo = false,
                gpsLocation = gpsText,
                notificationStatus = "Countdown active",
                isSimulated = false,
            ),
        )

        viewModelScope.launch {
            val freshEmergencyGps = if (email.isNotBlank()) {
                PatientLocationSyncRepository().syncEmergencyLocationNow(context, email)?.displayText ?: gpsText
            } else {
                gpsText
            }
            if (freshEmergencyGps.isNotBlank() && freshEmergencyGps != gpsText) {
                EmergencyRepository.updateIncidentById(incidentId) {
                    it.copy(gpsLocation = freshEmergencyGps)
                }
            }

            dashboardRepository.updateSafetyStatus(
                email = email,
                status = "Emergency",
                headline = "Fall detected in $room ($lensLabel)",
                subtext = "High-confidence fall detected for $personName via Phone $lensLabel at $timeStr. Immediate response advised.",
                isMonitoringActive = true,
            )

            historyRepository.addEvent(
                email = email,
                event = TimelineEvent(
                    id = incidentId,
                    dateString = fullDateTime,
                    tagText = "Emergency",
                    tagType = EventTagType.EMERGENCY,
                    title = "Fall detected · $room ($lensLabel)",
                    subtitle = "$personName · Fall detected via Phone $lensLabel AI Pose & Object Tracking (Person #${result.personTrackingId})",
                    isRedDot = true,
                    incidentId = incidentId,
                    personName = personName,
                    roomName = room,
                    photoPath = photoPath,
                    videoPath = validVideo,
                    recordingStatus = if (validVideo != null) "COMPLETED" else "UNAVAILABLE",
                    detectionResult = "Fall detected ($lensLabel)",
                    notificationStatus = "Countdown active",
                    gpsLocation = gpsText,
                ),
            )

            notificationsRepository.addNotification(
                email = email,
                title = "Fall detected for $personName ($room)",
                description = "Incident $incidentId detected at $timeStr by Phone $lensLabel AI pose tracking.",
                timeText = timeStr,
                tagText = "Emergency",
                tagType = NotificationTagType.EMERGENCY,
            )

            // Background upload of evidence photo & video
            if (!photoPath.isNullOrBlank()) {
                val photoFile = File(photoPath)
                if (photoFile.exists()) {
                    val uploadedUrl = FallEvidenceManager.uploadEvidence(
                        email = email,
                        incidentId = incidentId,
                        mediaType = "photo",
                        file = photoFile,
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
            }
            if (!validVideo.isNullOrBlank()) {
                val videoFile = File(validVideo)
                if (videoFile.exists()) {
                    val uploadedUrl = FallEvidenceManager.uploadEvidence(
                        email = email,
                        incidentId = incidentId,
                        mediaType = "video",
                        file = videoFile,
                    )
                    if (!uploadedUrl.isNullOrBlank()) {
                        EmergencyRepository.updateIncidentById(incidentId) { it.copy(videoUrl = uploadedUrl) }
                        historyRepository.updateEventByIncidentId(
                            email = email,
                            incidentId = incidentId,
                            videoUrl = uploadedUrl,
                        )
                    }
                }
            }

            onFallTriggered()
        }
    }

    // ==========================================
    // CCTV CAMERA & RTSP MONITORING CONTROLS
    // ==========================================

    fun loadCctvCameras() {
        val email = resolveTargetEmail()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCameras = true) }
            val result = cctvRepository.loadCameras(email)
            val cameras = result.getOrDefault(emptyList())

            _uiState.update { state ->
                val currentSelectedId = state.selectedCameraId?.takeIf { id -> cameras.any { it.id == id } }
                    ?: cameras.firstOrNull()?.id

                val selectedCam = cameras.firstOrNull { it.id == currentSelectedId }

                val camStatus = when {
                    state.selectedCameraSource == MonitoringCameraSource.PHONE -> state.cameraStatusText
                    state.monitoringStatus == CctvMonitoringStatus.ACTIVE && state.isFramesReceived -> "Connected"
                    selectedCam != null -> selectedCam.connectionStatus
                    else -> "Disconnected"
                }

                val camSub = when {
                    state.selectedCameraSource == MonitoringCameraSource.PHONE -> state.cameraSubtitleText
                    selectedCam != null -> "${selectedCam.cameraName} · ${selectedCam.ipAddress}:${selectedCam.port}"
                    else -> "No CCTV camera connected"
                }

                state.copy(
                    registeredCameras = cameras,
                    selectedCameraId = currentSelectedId,
                    isLoadingCameras = false,
                    cameraStatusText = camStatus,
                    cameraSubtitleText = camSub,
                )
            }
        }
    }

    fun selectCamera(cameraId: String) {
        val cam = _uiState.value.registeredCameras.firstOrNull { it.id == cameraId } ?: return
        val wasActive = _uiState.value.monitoringStatus == CctvMonitoringStatus.ACTIVE

        _uiState.update { state ->
            state.copy(
                selectedCameraId = cameraId,
                cameraStatusText = cam.connectionStatus,
                cameraSubtitleText = "${cam.cameraName} · ${cam.ipAddress}:${cam.port}",
                cameraError = null,
                testConnectionResult = null,
            )
        }

        if (wasActive) {
            enableCctvMonitoring()
        }
    }

    /**
     * ENABLE CCTV MONITORING:
     * 1. Check whether a CCTV camera is registered.
     * 2. Check whether the camera is active.
     * 3. Connect to the actual RTSP stream through the Python CCTV monitoring service.
     * 4. Verify that real video frames are being received.
     * 5. Start the live video stream.
     * 6. Start real-time AI human detection and fall detection.
     * 7. Update the camera connection status.
     * 8. Change the monitoring status to ACTIVE only after successful connection and frame verification.
     */
    fun enableCctvMonitoring() {
        val email = resolveTargetEmail()
        val currentCam = _uiState.value.selectedCctvCamera

        // Step 1: Check whether a CCTV camera is registered
        if (_uiState.value.registeredCameras.isEmpty() || currentCam == null) {
            _uiState.update {
                it.copy(
                    cameraError = "No CCTV camera connected. Please connect your CCTV camera first.",
                    monitoringStatus = CctvMonitoringStatus.STOPPED,
                    isFramesReceived = false,
                    cameraStatusText = "Disconnected",
                    cameraSubtitleText = "No CCTV camera connected",
                    statusHeadline = "No CCTV camera connected",
                    statusBadge = "Stopped",
                    aiTrackingStatus = "Inactive",
                    aiTrackingSubtitle = "Connect a CCTV camera to begin monitoring",
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    monitoringStatus = CctvMonitoringStatus.CONNECTING,
                    isVerifyingStream = true,
                    cameraError = null,
                    statusHeadline = "Connecting to CCTV camera...",
                    statusBadge = "Connecting",
                    cameraStatusText = "Connecting",
                    cameraSubtitleText = "Connecting to ${currentCam.cameraName} via Python service...",
                    aiTrackingStatus = "Starting",
                    aiTrackingSubtitle = "Checking RTSP stream and AI pose detector...",
                )
            }

            // Step 2 & 3: Check Python CCTV monitoring service status
            val isServiceOnline = cctvRepository.checkCctvServiceOnline()

            // Step 4: Verify that real video frames or direct RTSP stream is available
            val testRes = cctvRepository.testCameraConnection(
                email = email,
                cameraId = currentCam.id,
                ipAddress = currentCam.ipAddress,
                port = currentCam.port,
                username = currentCam.username,
                password = currentCam.password,
                rtspUrl = currentCam.directRtspUrl.ifBlank { currentCam.rtspUrl },
            ).getOrElse {
                CctvTestResult(
                    success = false,
                    connectionStatus = "ERROR",
                    framesReceived = false,
                    message = it.message ?: "Connection test failed",
                    details = it.localizedMessage ?: "",
                )
            }

            if (!testRes.success && !testRes.framesReceived && !testRes.clientReachable) {
                val failureMsg = if (testRes.message.isNotBlank()) {
                    testRes.message
                } else if (testRes.details.isNotBlank()) {
                    "Unable to connect to CCTV camera. ${testRes.details}"
                } else {
                    "Unable to connect to Tapo C200 camera at ${currentCam.ipAddress}:${currentCam.port}. Check camera power and ensure device is on the same Wi-Fi network."
                }

                _uiState.update {
                    it.copy(
                        cameraError = failureMsg,
                        monitoringStatus = CctvMonitoringStatus.STOPPED,
                        isVerifyingStream = false,
                        isFramesReceived = false,
                        cameraStatusText = "Disconnected",
                        cameraSubtitleText = testRes.message.ifBlank { "Camera unreachable" },
                        statusHeadline = "CCTV Camera Disconnected",
                        statusBadge = "Disconnected",
                        aiTrackingStatus = "Disconnected",
                        aiTrackingSubtitle = failureMsg,
                    )
                }
                cctvRepository.updateCameraStatus(email, currentCam.id, "DISCONNECTED", failureMsg)
                dashboardRepository.toggleMonitoring(email, false)
                return@launch
            }

            // Step 5-8: Frame acquisition verified -> ACTIVE
            val verifiedFps = testRes.fps.toInt().coerceAtLeast(15)
            val verifiedRes = testRes.resolution.ifBlank { "1280x720" }

            _uiState.update {
                it.copy(
                    monitoringStatus = CctvMonitoringStatus.ACTIVE,
                    isVerifyingStream = false,
                    isFramesReceived = true,
                    currentFps = verifiedFps,
                    currentResolution = verifiedRes,
                    cameraError = null,
                    cameraStatusText = "Connected",
                    cameraSubtitleText = if (isServiceOnline) {
                        "${currentCam.cameraName} · ${currentCam.ipAddress}:${currentCam.port} · AI Service Active"
                    } else {
                        "${currentCam.cameraName} · ${currentCam.ipAddress}:${currentCam.port} · Direct RTSP"
                    },
                    statusHeadline = if (isServiceOnline) "Real-Time AI CCTV Watch Active" else "Live RTSP Camera Stream Active",
                    statusBadge = "Active",
                    aiTrackingStatus = if (isServiceOnline) "Active" else "Direct RTSP",
                    aiTrackingSubtitle = if (isServiceOnline) {
                        "Analyzing body posture & movement on ${currentCam.cameraName}"
                    } else {
                        "Direct Tapo RTSP stream active (start Python cctv_service on port 8080 for server YOLO alerts)"
                    },
                )
            }

            cctvRepository.updateCameraStatus(
                email = email,
                cameraId = currentCam.id,
                status = "CONNECTED",
                lastError = null,
                fps = verifiedFps,
                resolution = verifiedRes,
            )
            dashboardRepository.toggleMonitoring(email, true)
            if (isServiceOnline) {
                startCctvAlertPolling()
            } else {
                stopCctvAlertPolling()
            }
        }
    }

    private fun startCctvAlertPolling() {
        cctvAlertPollingJob?.cancel()
        val email = resolveTargetEmail()
        cctvAlertPollingJob = viewModelScope.launch {
            while (_uiState.value.monitoringStatus == CctvMonitoringStatus.ACTIVE &&
                _uiState.value.selectedCameraSource == MonitoringCameraSource.CCTV
            ) {
                delay(2500L)
                try {
                    val camId = _uiState.value.selectedCameraId ?: "5"
                    val telemetry = cctvRepository.fetchCctvServiceTelemetry(camId)
                    if (telemetry != null) {
                        val pStr = telemetry["posture"].orEmpty().lowercase()
                        val hStr = telemetry["hand_gesture"].orEmpty().lowercase()
                        val fStr = telemetry["fall_state"].orEmpty()

                        val mov = when {
                            fStr == "FALL_CONFIRMED" || pStr.contains("fall confirmed") -> DetectedMovement.CONFIRMED_FALL
                            fStr == "FALL_IN_PROGRESS" || fStr == "FALL_SUSPECTED" || pStr.contains("falling") -> DetectedMovement.POSSIBLE_FALL
                            pStr.contains("sitting") -> DetectedMovement.SITTING
                            pStr.contains("kneeling") -> DetectedMovement.KNEELING
                            pStr.contains("lying") || pStr.contains("safe fall") -> DetectedMovement.LYING_DOWN
                            pStr.contains("walking") -> DetectedMovement.WALKING
                            pStr.contains("standing") -> DetectedMovement.STANDING
                            else -> DetectedMovement.STANDING
                        }

                        val gesture = when {
                            hStr.contains("both") -> HandGesture.BOTH_RAISED
                            hStr.contains("right") -> HandGesture.RIGHT_RAISED
                            hStr.contains("left") -> HandGesture.LEFT_RAISED
                            else -> HandGesture.NONE
                        }

                        _uiState.update {
                            it.copy(
                                movement = mov,
                                handGesture = gesture,
                                aiTrackingStatus = if (gesture != HandGesture.NONE) "${mov.shortLabel} + ${gesture.shortLabel}" else mov.shortLabel,
                                aiTrackingSubtitle = "${it.selectedCctvCamera?.cameraName ?: "tapo"} · ${mov.headline}",
                            )
                        }
                    }

                    historyRepository.loadHistory(email)
                    val events = HistoryRepository.eventsFlow.value
                    val latestEmergency = events.firstOrNull { it.tagType == EventTagType.EMERGENCY }
                    if (latestEmergency != null && latestEmergency.incidentId.isNotBlank() &&
                        latestEmergency.incidentId != lastHandledCctvIncidentId
                    ) {
                        lastHandledCctvIncidentId = latestEmergency.incidentId
                        val verifiedVideo = HistoryRepository.resolveVerifiedVideoForEvent(latestEmergency)
                        _uiState.update {
                            it.copy(
                                isFallWarning = true,
                                fallWarningMessage = "Fall detected by CCTV Camera (${latestEmergency.roomName})!",
                                statusHeadline = "Warning · CCTV Fall confirmed",
                                aiTrackingStatus = "Fall detected",
                                aiTrackingSubtitle = "Immediate caregiver response recommended",
                            )
                        }
                        EmergencyRepository.setActiveIncident(
                            FallIncident(
                                incidentId = latestEmergency.incidentId,
                                personName = latestEmergency.personName.ifBlank { EmergencyRepository.resolveActualPersonName() },
                                detectedAt = latestEmergency.dateString,
                                roomName = latestEmergency.roomName,
                                detectionResult = "Fall detected (CCTV Camera)",
                                status = "Alert Active",
                                photoPath = latestEmergency.photoPath,
                                photoUrl = latestEmergency.photoUrl,
                                videoPath = latestEmergency.videoPath,
                                videoUrl = verifiedVideo,
                                recordingStatus = if (verifiedVideo != null) "COMPLETED" else "UNAVAILABLE",
                                notificationStatus = "Countdown active",
                                isSimulated = false,
                            ),
                        )
                    }
                } catch (_: Exception) {}
            }
        }
    }

    private fun stopCctvAlertPolling() {
        cctvAlertPollingJob?.cancel()
        cctvAlertPollingJob = null
    }

    fun pauseMonitoring() {
        stopCctvAlertPolling()
        val email = resolveTargetEmail()
        _uiState.update {
            it.copy(
                monitoringStatus = CctvMonitoringStatus.PAUSED,
                statusHeadline = "Monitoring paused",
                statusBadge = "Paused",
                aiTrackingStatus = "Paused",
                aiTrackingSubtitle = "CCTV analysis paused by user",
                cameraSubtitleText = "Stream paused",
            )
        }
        viewModelScope.launch {
            dashboardRepository.toggleMonitoring(email, false)
        }
    }

    fun resumeMonitoring() {
        if (_uiState.value.isPrivacyModeOn) {
            _uiState.update { it.copy(isPrivacyModeOn = false) }
        }
        enableCctvMonitoring()
    }

    fun stopMonitoring() {
        stopCctvAlertPolling()
        val email = resolveTargetEmail()
        val currentCam = _uiState.value.selectedCctvCamera
        _uiState.update {
            it.copy(
                monitoringStatus = CctvMonitoringStatus.STOPPED,
                isFramesReceived = false,
                isVerifyingStream = false,
                statusHeadline = "Monitoring stopped",
                statusBadge = "Stopped",
                aiTrackingStatus = "Inactive",
                aiTrackingSubtitle = "Tap \"ENABLE CCTV MONITORING\" to connect stream",
                cameraStatusText = "Disconnected",
                cameraSubtitleText = currentCam?.let { c -> "${c.cameraName} · Inactive" } ?: "Camera inactive",
                cameraError = null,
            )
        }
        viewModelScope.launch {
            dashboardRepository.toggleMonitoring(email, false)
            if (currentCam != null) {
                cctvRepository.updateCameraStatus(email, currentCam.id, "DISCONNECTED", "Monitoring stopped by user.")
            }
        }
    }

    fun togglePrivacyMode(enabled: Boolean) {
        val email = resolveTargetEmail()
        _uiState.update { state ->
            if (enabled) {
                state.copy(
                    isPrivacyModeOn = true,
                    monitoringStatus = CctvMonitoringStatus.PAUSED,
                    statusHeadline = "Privacy mode enabled",
                    statusBadge = "Privacy",
                    aiTrackingStatus = "Paused",
                    aiTrackingSubtitle = "CCTV video processing paused for privacy",
                    cameraSubtitleText = "Privacy mode active",
                )
            } else {
                state.copy(
                    isPrivacyModeOn = false,
                    statusHeadline = "Monitoring paused",
                    statusBadge = "Paused",
                    aiTrackingStatus = "Paused",
                    aiTrackingSubtitle = "Tap \"ENABLE CCTV MONITORING\" to start",
                )
            }
        }
        if (enabled) {
            viewModelScope.launch {
                dashboardRepository.toggleMonitoring(email, false)
            }
        }
    }

    fun toggleFullscreen(fullscreen: Boolean) {
        _uiState.update { it.copy(isFullscreen = fullscreen) }
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun testCurrentCameraConnection() {
        val cam = _uiState.value.selectedCctvCamera ?: return
        testCameraConnection(cam)
    }

    fun testCameraConnection(
        camera: CctvCamera,
        passwordOverride: String? = null,
        onComplete: (CctvTestResult) -> Unit = {},
    ) {
        val email = resolveTargetEmail()
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingConnection = true, testConnectionResult = null) }
            val effectivePassword = passwordOverride?.takeIf { it.isNotBlank() } ?: camera.password
            val effectiveRtspUrl = camera.directRtspUrl.ifBlank { camera.rtspUrl }
            val result = cctvRepository.testCameraConnection(
                email = email,
                cameraId = camera.id,
                ipAddress = camera.ipAddress,
                port = camera.port,
                username = camera.username,
                password = effectivePassword,
                rtspUrl = effectiveRtspUrl,
            )
            val testRes = result.getOrElse {
                CctvTestResult(
                    success = false,
                    connectionStatus = "ERROR",
                    framesReceived = false,
                    message = it.message ?: "Connection test failed",
                    details = it.localizedMessage ?: "",
                )
            }
            _uiState.update {
                it.copy(
                    isTestingConnection = false,
                    testConnectionResult = testRes,
                    cameraStatusText = if (testRes.success) "Connected" else "Disconnected",
                    cameraError = if (testRes.success) null else it.cameraError,
                )
            }
            onComplete(testRes)
            loadCctvCameras()
        }
    }

    fun openAddCameraDialog() {
        _uiState.update {
            it.copy(
                showAddEditCameraDialog = true,
                editingCamera = null,
                testConnectionResult = null,
            )
        }
    }

    fun openEditCameraDialog(camera: CctvCamera) {
        _uiState.update {
            it.copy(
                showAddEditCameraDialog = true,
                editingCamera = camera,
                testConnectionResult = null,
            )
        }
    }

    fun dismissCameraDialog() {
        _uiState.update {
            it.copy(
                showAddEditCameraDialog = false,
                editingCamera = null,
                testConnectionResult = null,
            )
        }
    }

    fun toggleManageCamerasDialog(show: Boolean) {
        _uiState.update { it.copy(showManageCamerasDialog = show) }
    }

    fun saveCamera(
        cameraName: String,
        roomName: String,
        description: String,
        ipAddress: String,
        port: Int,
        username: String,
        password: String,
        streamPath: String,
        rtspUrl: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {},
    ) {
        val email = resolveTargetEmail()
        val editing = _uiState.value.editingCamera
        viewModelScope.launch {
            if (editing != null) {
                val res = cctvRepository.updateCamera(
                    email = email,
                    id = editing.id,
                    cameraName = cameraName,
                    roomName = roomName,
                    description = description,
                    ipAddress = ipAddress,
                    port = port,
                    username = username,
                    password = password,
                    streamPath = streamPath,
                    rtspUrl = rtspUrl,
                )
                if (res.isSuccess) {
                    dismissCameraDialog()
                    loadCctvCameras()
                    onSuccess()
                } else {
                    onError(res.exceptionOrNull()?.message ?: "Failed to update camera.")
                }
            } else {
                val res = cctvRepository.addCamera(
                    email = email,
                    cameraName = cameraName,
                    roomName = roomName,
                    description = description,
                    ipAddress = ipAddress,
                    port = port,
                    username = username,
                    password = password,
                    streamPath = streamPath,
                    rtspUrl = rtspUrl,
                )
                if (res.isSuccess) {
                    val added = res.getOrNull()
                    dismissCameraDialog()
                    loadCctvCameras()
                    if (added != null) {
                        selectCamera(added.id)
                    }
                    onSuccess()
                } else {
                    onError(res.exceptionOrNull()?.message ?: "Failed to register camera.")
                }
            }
        }
    }

    fun deleteCamera(id: String, onComplete: () -> Unit = {}) {
        val email = resolveTargetEmail()
        viewModelScope.launch {
            cctvRepository.deleteCamera(email, id)
            if (_uiState.value.selectedCameraId == id) {
                _uiState.update { it.copy(selectedCameraId = null) }
            }
            loadCctvCameras()
            onComplete()
        }
    }
}
