package com.example.simats.data.repository

enum class VitalsTimeframe {
    LIVE,
    DAY,
    WEEK,
}

data class VitalSignsData(
    val categoryText: String = "WEARABLE INSIGHTS · DEMO DATA",
    val title: String = "Your vital signs",
    val heartRateTitle: String = "Heart rate",
    val heartRateLiveTag: String = "Live",
    val heartRateValue: String = "72",
    val heartRateUnit: String = "bpm",
    val heartRateStatus: String = "Usual range",
    val heartRateFooter: String = "Resting average 70 bpm · Today 64–86 bpm",
    val spO2Title: String = "Blood oxygen · SpO₂",
    val spO2Value: String = "98",
    val spO2Unit: String = "%",
    val spO2Status: String = "Stable trend",
    val spO2Footer: String = "Today 97–99% · Last synced 10:23 AM",
    val timelineLabels: List<String> = listOf("08:00", "09:00", "10:00", "Now"),
    val disclaimerText: String = "Wearable readings can vary. If you feel unwell, seek medical advice regardless of these values.",
)

class VitalsRepository {
    fun getVitalSignsData(): VitalSignsData {
        return VitalSignsData()
    }
}
