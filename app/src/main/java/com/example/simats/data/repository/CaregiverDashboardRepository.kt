package com.example.simats.data.repository

data class CaregiverSummary(
    val caregiverName: String = "Sarah",
    val categoryText: String = "YOUR FAMILY'S CARE · DEMO",
    val patientInitials: String = "EW",
    val patientName: String = "Eleanor Williams",
    val patientRelation: String = "Mother · Home monitoring",
    val emergencyTagText: String = "Emergency",
    val alertTitle: String = "Eleanor needs a check-in",
    val alertSubtitle: String = "Possible fall · Living room · 10:24 AM",
    val heartRate: String = "72",
    val heartRateUnit: String = "bpm",
    val heartRateSubtitle: String = "Latest wearable reading",
    val spO2: String = "98",
    val spO2Unit: String = "%",
    val spO2Subtitle: String = "Last synced 10:23 AM",
    val locationTitle: String = "At home",
    val locationSubtitle: String = "24 Maple Avenue · Location shared",
    val medicationTitle: String = "Medication on track",
    val medicationSubtitle: String = "Morning dose marked as taken",
    val demoNoticeText: String = "Demo view - Health readings do not rule out injury. Check in directly with Eleanor.",
)

class CaregiverDashboardRepository {
    fun getCaregiverSummary(): CaregiverSummary {
        return CaregiverSummary()
    }
}
