package com.example.simats.data.repository

import com.example.simats.ui.auth.LoggedInUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FallIncident(
    val incidentId: String,
    val personName: String,
    val detectedAt: String,
    val roomName: String,
    val detectionResult: String,
    val status: String = "Alert Active",
    val photoPath: String? = null,
    val photoUrl: String? = null,
    val videoPath: String? = null,
    val videoUrl: String? = null,
    val recordingStartTime: String = "",
    val recordingEndTime: String = "",
    val recordingStatus: String = "UNAVAILABLE", // RECORDING, COMPLETED, FAILED, UNAVAILABLE
    val isRecordingVideo: Boolean = false,
    val gpsLocation: String = "",
    val notificationStatus: String = "Pending response",
    val isSimulated: Boolean = false,
)

data class EmergencyAlertData(
    val incidentId: String = "",
    val categoryText: String = "LIVE MONITORING · FALL ALERT",
    val pageTitle: String = "Fall alert",
    val emergencyTagText: String = "Emergency",
    val headline: String = "Do you need help?",
    val description: String = "A possible fall was detected. Please respond.",
    val personName: String = "",
    val detectedAt: String = "",
    val roomName: String = "",
    val detectionResult: String = "",
    val incidentStatus: String = "Alert Active",
    val gpsLocation: String = "",
    val photoPath: String? = null,
    val photoUrl: String? = null,
    val videoPath: String? = null,
    val videoUrl: String? = null,
    val recordingStartTime: String = "",
    val recordingEndTime: String = "",
    val recordingStatus: String = "UNAVAILABLE", // RECORDING, COMPLETED, FAILED, UNAVAILABLE
    val isRecordingVideo: Boolean = false,
    val isSimulated: Boolean = false,
    val initialCountdownSeconds: Int = 26,
    val timerSubtext: String = "until SOS alert is sent to your emergency contacts",
    val sosButtonText: String = "Send SOS now",
    val cancelButtonText: String = "I'm safe · Cancel alert",
    val footerNotice: String = "If not cancelled, SOS alerts will be sent to your saved emergency contacts.",
)

class EmergencyRepository {

    companion object {
        private val _activeIncidentFlow = MutableStateFlow<FallIncident?>(null)
        val activeIncidentFlow: StateFlow<FallIncident?> = _activeIncidentFlow.asStateFlow()

        fun resolveActualPersonName(profile: UserProfile = ProfileRepository.getCurrentProfile()): String {
            val isTemplate = profile.email.equals("eleanor.williams@email.com", ignoreCase = true)
            val candidate = LoggedInUser.name.ifBlank {
                if (isTemplate) "" else profile.fullName
            }.trim()
            return candidate.ifBlank { "User" }
        }

        fun resolveFirstName(profile: UserProfile = ProfileRepository.getCurrentProfile()): String {
            val full = resolveActualPersonName(profile)
            return full.substringBefore(" ").ifBlank { full }
        }

        fun setActiveIncident(incident: FallIncident) {
            _activeIncidentFlow.value = incident
        }

        fun updateActiveIncident(transform: (FallIncident) -> FallIncident) {
            val current = _activeIncidentFlow.value ?: return
            _activeIncidentFlow.value = transform(current)
        }

        fun updateIncidentById(incidentId: String, transform: (FallIncident) -> FallIncident) {
            val current = _activeIncidentFlow.value ?: return
            if (incidentId.isBlank() || current.incidentId != incidentId) return
            _activeIncidentFlow.value = transform(current)
        }

        fun clearActiveIncident() {
            _activeIncidentFlow.value = null
        }
    }

    fun buildEmergencyAlertData(
        incident: FallIncident? = _activeIncidentFlow.value,
        profile: UserProfile = ProfileRepository.getCurrentProfile(),
    ): EmergencyAlertData {
        val fullName = incident?.personName?.ifBlank { null } ?: resolveActualPersonName(profile)
        val firstName = fullName.substringBefore(" ").ifBlank { fullName }
        val room = incident?.roomName?.ifBlank { "Camera" } ?: "Living room"
        val detectedAt = incident?.detectedAt?.ifBlank { null }
            ?: try {
                val pattern = "dd MMM yyyy · h:mm:ss a".replace("j", "h").replace("J", "H")
                SimpleDateFormat(pattern, Locale.ENGLISH).format(Date())
            } catch (_: Exception) {
                "Just now"
            }
        val isSim = incident?.isSimulated == true

        return EmergencyAlertData(
            incidentId = incident?.incidentId.orEmpty(),
            categoryText = if (isSim) {
                "${room.uppercase(Locale.ENGLISH)} · SIMULATED TEST"
            } else {
                "${room.uppercase(Locale.ENGLISH)} · FALL ALERT"
            },
            pageTitle = "Fall alert",
            emergencyTagText = if (isSim) "Test Alert" else "Emergency",
            headline = "$firstName, do you need help?",
            description = if (isSim) {
                "Manual test alert triggered in $room at $detectedAt. Press Send SOS to test emergency contact delivery or Cancel."
            } else {
                "A possible fall was detected for $fullName in $room at $detectedAt. Please respond."
            },
            personName = fullName,
            detectedAt = detectedAt,
            roomName = room,
            detectionResult = incident?.detectionResult.orEmpty().ifBlank { "AI Pose Fall Detection" },
            incidentStatus = incident?.status ?: "Alert Active",
            gpsLocation = incident?.gpsLocation.orEmpty(),
            photoPath = incident?.photoPath,
            photoUrl = incident?.photoUrl,
            videoPath = incident?.videoPath,
            videoUrl = incident?.videoUrl,
            recordingStartTime = incident?.recordingStartTime.orEmpty(),
            recordingEndTime = incident?.recordingEndTime.orEmpty(),
            recordingStatus = incident?.recordingStatus ?: "UNAVAILABLE",
            isRecordingVideo = incident?.isRecordingVideo == true,
            isSimulated = isSim,
            initialCountdownSeconds = 26,
            timerSubtext = "until SOS alert is sent to your saved emergency contacts",
            sosButtonText = "Send SOS now",
            cancelButtonText = "I'm safe · Cancel alert",
            footerNotice = if (isSim) {
                "Test alert mode · No fake evidence files were created."
            } else {
                "Captured camera evidence is stored privately for authorized caregivers."
            },
        )
    }

    fun getEmergencyAlertData(): EmergencyAlertData = buildEmergencyAlertData()
}
