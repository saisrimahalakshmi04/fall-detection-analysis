package com.example.simats.ui.emergency

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.ContactsRepository
import com.example.simats.data.repository.DashboardRepository
import com.example.simats.data.repository.EmergencyRepository
import com.example.simats.data.repository.FallEvidenceManager
import com.example.simats.data.repository.HistoryRepository
import com.example.simats.data.repository.LocationHelper
import com.example.simats.data.repository.PatientLocationSyncRepository
import com.example.simats.data.repository.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

class EmergencyAlertViewModel(
    private val emergencyRepository: EmergencyRepository = EmergencyRepository(),
    private val contactsRepository: ContactsRepository = ContactsRepository(),
    private val historyRepository: HistoryRepository = HistoryRepository(),
    private val dashboardRepository: DashboardRepository = DashboardRepository(),
) : ViewModel() {

    private val initialData = emergencyRepository.buildEmergencyAlertData()

    private val _uiState = MutableStateFlow(
        EmergencyAlertUiState(
            alertData = initialData,
            countdownSeconds = initialData.initialCountdownSeconds,
        ),
    )
    val uiState: StateFlow<EmergencyAlertUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                EmergencyRepository.activeIncidentFlow,
                ProfileRepository.userProfileFlow,
            ) { incident, profile ->
                emergencyRepository.buildEmergencyAlertData(incident, profile)
            }.collect { updatedData ->
                _uiState.update { it.copy(alertData = updatedData) }
            }
        }
    }

    fun decrementCountdown(): Int {
        var nextVal = _uiState.value.countdownSeconds
        _uiState.update { state ->
            if (state.isSendingSos || state.isSosSent || state.isAlertCancelled) {
                state
            } else {
                nextVal = (state.countdownSeconds - 1).coerceAtLeast(0)
                state.copy(countdownSeconds = nextVal)
            }
        }
        return nextVal
    }

    fun onPostFallVideoRecorded(
        incidentId: String,
        videoFile: File?,
        recordingStartTime: String = "",
        recordingEndTime: String = "",
    ) {
        if (incidentId.isBlank()) return
        val email = ProfileRepository.getCurrentProfile().email.trim()
        val activeIncident = EmergencyRepository.activeIncidentFlow.value
            ?.takeIf { it.incidentId == incidentId }

        val isNewValid = videoFile != null &&
            FallEvidenceManager.verifyVideoBelongsToIncident(incidentId, videoFile.absolutePath).isValid

        // Only fall back to this SAME incident's verified pre-roll clip — never another incident's video
        val verifiedSameIncidentPreRoll = activeIncident?.videoPath?.takeIf { path ->
            FallEvidenceManager.verifyVideoBelongsToIncident(incidentId, path).isValid
        }

        val finalPath = if (isNewValid) videoFile!!.absolutePath else verifiedSameIncidentPreRoll
        val finalStatus = if (finalPath != null) "COMPLETED" else "FAILED"
        val resolvedStart = recordingStartTime.ifBlank { activeIncident?.recordingStartTime.orEmpty() }

        EmergencyRepository.updateIncidentById(incidentId) {
            it.copy(
                videoPath = finalPath,
                isRecordingVideo = false,
                recordingStartTime = resolvedStart.ifBlank { it.recordingStartTime },
                recordingEndTime = recordingEndTime.ifBlank { it.recordingEndTime },
                recordingStatus = finalStatus,
            )
        }

        viewModelScope.launch {
            historyRepository.updateEventByIncidentId(
                email = email,
                incidentId = incidentId,
                videoPath = finalPath,
                clearVideoPath = (finalPath == null),
                recordingStartTime = resolvedStart.ifBlank { null },
                recordingEndTime = recordingEndTime.ifBlank { null },
                recordingStatus = finalStatus,
            )

            if (finalPath != null && !finalPath.startsWith("http", ignoreCase = true)) {
                val uploadFile = File(finalPath)
                if (uploadFile.exists() && FallEvidenceManager.verifyVideoBelongsToIncident(incidentId, finalPath).isValid) {
                    val uploadedUrl = FallEvidenceManager.uploadEvidence(
                        email = email,
                        incidentId = incidentId,
                        mediaType = "video",
                        file = uploadFile,
                    )
                    if (!uploadedUrl.isNullOrBlank()) {
                        EmergencyRepository.updateIncidentById(incidentId) {
                            it.copy(videoUrl = uploadedUrl, recordingStatus = "COMPLETED")
                        }
                        historyRepository.updateEventByIncidentId(
                            email = email,
                            incidentId = incidentId,
                            videoUrl = uploadedUrl,
                            recordingStartTime = resolvedStart.ifBlank { null },
                            recordingEndTime = recordingEndTime.ifBlank { null },
                            recordingStatus = "COMPLETED",
                        )
                    }
                }
            }
        }
    }

    fun onSendSosClicked(context: Context, onComplete: () -> Unit) {
        val state = _uiState.value
        if (state.isSendingSos || state.isSosSent || state.isAlertCancelled) return

        val profile = ProfileRepository.getCurrentProfile()
        val email = profile.email.trim()
        val incident = EmergencyRepository.activeIncidentFlow.value
        val personName = incident?.personName?.ifBlank { null }
            ?: EmergencyRepository.resolveActualPersonName(profile)
        val location = LocationHelper.getBestLastKnownLocation(context)

        val alertMessage = buildString {
            append("Possible fall detected for $personName")
            if (!incident?.roomName.isNullOrBlank()) append(" in ${incident?.roomName}")
            if (!incident?.incidentId.isNullOrBlank()) append(" (Incident ${incident?.incidentId})")
            append(".")
            if (!incident?.photoUrl.isNullOrBlank()) {
                append("\nPhoto evidence: ${incident?.photoUrl}")
            }
            if (!incident?.videoUrl.isNullOrBlank()) {
                append("\nVideo evidence: ${incident?.videoUrl}")
            }
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSendingSos = true) }
            val freshEmergencyLoc = if (email.isNotBlank()) {
                PatientLocationSyncRepository().syncEmergencyLocationNow(context, email) ?: location
            } else {
                location
            }
            contactsRepository.loadContacts(email)
            val result = contactsRepository.sendSosAlert(
                email = email,
                userName = personName,
                message = alertMessage,
                location = freshEmergencyLoc,
            )

            val notifSummary = when {
                result.success && result.deliveryStatus == "DELIVERED" ->
                    "Delivered to ${result.deliveredCount}/${result.totalContacts} contacts"
                result.success && result.deliveryStatus == "PARTIAL" ->
                    "Partially delivered (${result.deliveredCount}/${result.totalContacts})"
                result.deliveryStatus == "NOT_CONFIGURED" ->
                    "Not sent (notification gateway not configured)"
                result.deliveryStatus == "NO_CONTACTS" ->
                    "Not sent (no emergency contacts saved)"
                else -> "Delivery failed (${result.deliveryStatus})"
            }

            if (incident != null) {
                EmergencyRepository.updateIncidentById(incident.incidentId) {
                    it.copy(
                        status = "SOS Triggered",
                        notificationStatus = notifSummary,
                        gpsLocation = location?.displayText ?: it.gpsLocation,
                    )
                }
                historyRepository.updateEventByIncidentId(
                    email = email,
                    incidentId = incident.incidentId,
                    status = "Emergency",
                    notificationStatus = notifSummary,
                    gpsLocation = location?.displayText ?: incident.gpsLocation,
                )
            }

            _uiState.update { it.copy(isSendingSos = false, isSosSent = true) }
            onComplete()
        }
    }

    fun onCancelAlertClicked(onComplete: () -> Unit) {
        val email = ProfileRepository.getCurrentProfile().email.trim()
        val incident = EmergencyRepository.activeIncidentFlow.value
        _uiState.update { it.copy(isAlertCancelled = true) }

        viewModelScope.launch {
            if (incident != null) {
                EmergencyRepository.updateIncidentById(incident.incidentId) {
                    it.copy(
                        status = "Cancelled by User",
                        isRecordingVideo = false,
                        notificationStatus = "Cancelled by user (I'm safe)",
                    )
                }
                historyRepository.updateEventByIncidentId(
                    email = email,
                    incidentId = incident.incidentId,
                    status = "Dismissed",
                    details = "${incident.personName} confirmed safe · Alert cancelled",
                    notificationStatus = "Cancelled by user",
                )
            }
            dashboardRepository.updateSafetyStatus(
                email = email,
                status = "Safe",
                headline = "All is well at home.",
                subtext = "Alert cancelled by ${EmergencyRepository.resolveFirstName()}. Monitoring active.",
                isMonitoringActive = true,
            )
            onComplete()
        }
    }
}
