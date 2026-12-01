package com.example.simats.data.repository

import com.example.simats.ui.auth.LoggedInUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DetectionResultData(
    val resultIdText: String = "DETECTION RESULT · LIVE AI",
    val title: String = "Please check in",
    val warningTag: String = "Warning",
    val headline: String = "Possible fall detected",
    val description: String = "An unusual downward movement was detected. Please confirm whether assistance is needed.",
    val locationName: String = "Living room",
    val locationAddress: String = "Home monitoring camera",
    val aiConfidenceTitle: String = "AI pose confidence: --",
    val aiConfidenceSubtitle: String = "On-device ML Kit Pose analysis · Not a medical diagnosis",
    val questionPrompt: String = "Are you okay? Confirm if you need help or dismiss if this was a false alarm.",
    val isSimulated: Boolean = false,
)

class DetectionResultRepository {
    companion object {
        private val _latestResultFlow = MutableStateFlow(DetectionResultData())
        val latestResultFlow: StateFlow<DetectionResultData> = _latestResultFlow.asStateFlow()

        fun recordDetection(
            room: String,
            confidencePercent: Int,
            isSimulated: Boolean,
            detailNote: String = "",
        ) {
            val userName = LoggedInUser.name.ifBlank {
                ProfileRepository.getCurrentProfile().fullName.ifBlank { "User" }
            }
            val address = ProfileRepository.getCurrentProfile().homeAddress.ifBlank { "Home monitoring camera" }
            val timeStr = try {
                val pattern = "h:mm:ss a".replace("j", "h").replace("J", "H")
                SimpleDateFormat(pattern, Locale.ENGLISH).format(Date())
            } catch (_: Exception) {
                "just now"
            }
            val eventCode = "FD-${(System.currentTimeMillis() % 10000).toString().padStart(4, '0')}"

            _latestResultFlow.value = DetectionResultData(
                resultIdText = if (isSimulated) {
                    "SIMULATED TEST · $eventCode"
                } else {
                    "AI DETECTION RESULT · $eventCode"
                },
                title = if (isSimulated) "Simulated fall test" else "Please check in",
                warningTag = if (isSimulated) "Test Simulation" else "Possible Fall",
                headline = if (isSimulated) "Simulated fall alert" else "Possible fall detected",
                description = if (isSimulated) {
                    "This is a simulated test alert triggered manually at $timeStr in $room (not a real camera fall)."
                } else {
                    "$userName may need a check-in. Real-time pose tracking detected a sudden fall pattern at $timeStr.$detailNote"
                },
                locationName = room,
                locationAddress = address,
                aiConfidenceTitle = if (isSimulated) {
                    "Mode: Simulated test alert"
                } else {
                    "AI pose confidence: ${confidencePercent.coerceIn(0, 100)}%"
                },
                aiConfidenceSubtitle = if (isSimulated) {
                    "Manual simulation · No real fall detected"
                } else {
                    "On-device ML Kit Pose model · Not an injury assessment"
                },
                questionPrompt = "Are you okay? Let your care circle know, or ask for help now.",
                isSimulated = isSimulated,
            )
        }
    }

    fun getDetectionResultData(): DetectionResultData = _latestResultFlow.value
}
