package com.example.simats.data.repository

data class AiDiagnosticStep(
    val title: String,
    val subtitle: String,
    val statusText: String,
    val statusColorType: String,
)

data class AnalysisData(
    val eventIdText: String = "AI ANALYSIS · EVENT FD-1021",
    val title: String = "Reading movement",
    val analysisStatus: String = "In progress",
    val analysisDescription: String = "Comparing posture, movement speed and sensor signals.",
    val progressPercent: Int = 82,
    val progressText: String = "82% complete",
    val timeRemainingText: String = "About 2 seconds left",
    val timestampText: String = "21 OCT · 10:24:08",
    val disclaimerText: String = "AI supports a check-in; it cannot confirm an injury or replace a clinical assessment.",
    val steps: List<AiDiagnosticStep> = listOf(
        AiDiagnosticStep("Body position mapped", "17 keypoints identified", "Done", "GREEN"),
        AiDiagnosticStep("Motion change detected", "Sudden downward movement", "Review", "AMBER"),
        AiDiagnosticStep("Sensor cross-check", "Confirming wearable signal", "82%", "BLUE"),
    ),
)

class AnalysisRepository {
    fun getAnalysisData(): AnalysisData {
        return AnalysisData()
    }
}
