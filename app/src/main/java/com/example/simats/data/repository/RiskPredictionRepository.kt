package com.example.simats.data.repository

data class RiskPredictionData(
    val categoryText: String = "FALL RISK OVERVIEW",
    val title: String = "Movement & safety trend",
    val trendTitle: String = "Safety score",
    val warningBadge: String = "Normal",
    val scoreValue: String = "0",
    val scoreMax: String = "/100",
    val scoreLabel: String = "Computed from recent records",
    val trendNote: String = "Lower score indicates fewer recorded falls, normal vitals, and consistent medication adherence.",
    val sectionTitle: String = "Contributing factors",
    val factor1Title: String = "Vital signs status",
    val factor1Subtitle: String = "No vital abnormalities detected",
    val factor2Title: String = "Recent fall events",
    val factor2Subtitle: String = "0 events recorded",
    val factor3Title: String = "Monitoring status",
    val factor3Subtitle: String = "Active monitoring",
    val actionButtonText: String = "View safety recommendations",
    val disclaimerText: String = "Risk score reflects recorded system activity only and does not replace clinical evaluation.",
)

class RiskPredictionRepository {
    fun getRiskPredictionData(): RiskPredictionData {
        val events = HistoryRepository.eventsFlow.value
        val latestReading = HealthReadingsRepository.latestReadingFlow.value
        val summary = DashboardRepository.getCurrentSummary()

        val recentEventsCount = events.count { it.tagType != EventTagType.DISMISSED }
        val abnormalVitals = latestReading?.hasAbnormalVitals == true
        val monitoringPaused = !summary.isMonitoringActive

        var score = 10
        score += (recentEventsCount * 20).coerceAtMost(50)
        if (abnormalVitals) score += 25
        if (monitoringPaused) score += 15
        score = score.coerceIn(0, 100)

        val badge = when {
            score >= 60 -> "High"
            score >= 35 -> "Warning"
            else -> "Low"
        }

        val vitalSub = when {
            latestReading == null -> "No recent vital readings available"
            abnormalVitals -> "Abnormal vitals recorded (${latestReading.recordedAt})"
            else -> "Latest vitals within standard range"
        }

        return RiskPredictionData(
            warningBadge = badge,
            scoreValue = score.toString(),
            scoreLabel = "$badge · Based on recorded history",
            factor1Subtitle = vitalSub,
            factor2Subtitle = "$recentEventsCount unresolved fall event${if (recentEventsCount == 1) "" else "s"}",
            factor3Subtitle = if (summary.isMonitoringActive) "Monitoring is active" else "Monitoring currently paused",
        )
    }
}
