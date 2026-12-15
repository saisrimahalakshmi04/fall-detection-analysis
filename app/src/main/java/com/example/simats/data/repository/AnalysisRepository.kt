package com.example.simats.data.repository

data class AiDiagnosticStep(
    val title: String,
    val subtitle: String,
    val statusText: String,
    val statusColorType: String,
)

data class AnalysisData(
    val eventIdText: String = "DETECTION PIPELINE",
    val title: String = "Movement evaluation",
    val analysisStatus: String = "Standby",
    val analysisDescription: String = "Analyzing pose posture and recorded sensor context.",
    val progressPercent: Int = 100,
    val progressText: String = "Ready",
    val timeRemainingText: String = "Live monitoring",
    val timestampText: String = "Now",
    val disclaimerText: String = "Automated detection alerts require human verification and do not replace clinical assessment.",
    val steps: List<AiDiagnosticStep> = emptyList(),
)

class AnalysisRepository {
    fun getAnalysisData(): AnalysisData {
        val incident = EmergencyRepository.activeIncidentFlow.value
        val latest = HistoryRepository.eventsFlow.value.firstOrNull()
        val label = incident?.let { "EVENT ${it.incidentId.ifBlank { "ACTIVE" }}" }
            ?: latest?.let { "EVENT ${it.id}" }
            ?: "DETECTION PIPELINE"
        val ts = incident?.detectedAt ?: latest?.dateString ?: "No active event"
        val desc = incident?.let { "${it.detectionResult} detected in ${it.roomName}" }
            ?: latest?.let { "${it.title} · ${it.subtitle}" }
            ?: "Waiting for camera or wearable event signals."

        return AnalysisData(
            eventIdText = label,
            analysisStatus = if (incident != null) "Active Alert" else "Ready",
            analysisDescription = desc,
            progressPercent = 100,
            progressText = if (incident != null) "Event captured" else "Monitoring active",
            timeRemainingText = if (incident != null) "Immediate review" else "Real-time",
            timestampText = ts,
            steps = listOf(
                AiDiagnosticStep("Pose keypoint tracking", "ML Kit skeletal posture check", "Active", "GREEN"),
                AiDiagnosticStep("Velocity & posture drop", "Checks sudden vertical drop", if (incident != null) "Triggered" else "Standby", if (incident != null) "AMBER" else "GREEN"),
                AiDiagnosticStep("Backend & evidence sync", "Logs event & video recording", "Ready", "BLUE"),
            ),
        )
    }
}
