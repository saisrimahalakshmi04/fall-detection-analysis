package com.example.simats.data.repository

data class PatientHealthData(
    val categoryText: String = "HEALTH SUMMARY · DEMO DATA",
    val title: String = "Eleanor’s health",
    val initials: String = "EW",
    val patientName: String = "Eleanor Williams",
    val patientDetails: String = "72 years · Patient ID EW-2048",
    val statusBadge: String = "Safe",
    val heartRate: String = "72",
    val heartRateUnit: String = "bpm",
    val heartRateSubtitle: String = "Usual range 60–90",
    val bloodOxygen: String = "98",
    val bloodOxygenUnit: String = "%",
    val bloodOxygenSubtitle: String = "Last synced 10:23 AM",
    val dailyStepsText: String = "1,840 steps",
    val timelineLabels: List<String> = listOf("08:00", "09:00", "10:00", "Now"),
    val careNotesTitle: String = "Care notes",
    val careNotesSubtitle: String = "Hypertension · Uses a walking cane outdoors",
    val medRoutineTitle: String = "Medication routine",
    val medRoutineSubtitle: String = "2 of 3 doses taken today",
    val medRoutinePercentage: String = "67%",
    val disclaimerText: String = "Illustrative readings, not medical advice. Speak with your care team about changes or symptoms.",
)

class HealthSummaryRepository {
    fun getPatientHealthData(): PatientHealthData {
        return PatientHealthData()
    }
}
