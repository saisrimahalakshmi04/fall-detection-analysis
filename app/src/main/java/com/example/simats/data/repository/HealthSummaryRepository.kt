package com.example.simats.data.repository

import com.example.simats.ui.auth.LoggedInUser

data class PatientHealthData(
    val categoryText: String = "HEALTH SUMMARY",
    val title: String = "Health summary",
    val initials: String = "U",
    val patientName: String = "User",
    val patientDetails: String = "Profile loading",
    val statusBadge: String = "Safe",
    val heartRate: String = "Unavailable",
    val heartRateUnit: String = "bpm",
    val heartRateSubtitle: String = "No reading recorded",
    val bloodOxygen: String = "Unavailable",
    val bloodOxygenUnit: String = "%",
    val bloodOxygenSubtitle: String = "No reading recorded",
    val bpFormatted: String = "Unavailable",
    val temperatureFormatted: String = "Unavailable",
    val dailyStepsText: String = "Readings logged",
    val timelineLabels: List<String> = listOf("Earlier", "Recent", "Latest"),
    val careNotesTitle: String = "Medical conditions & allergies",
    val careNotesSubtitle: String = "No medical notes added yet",
    val medRoutineTitle: String = "Medication routine",
    val medRoutineSubtitle: String = "No medications scheduled",
    val medRoutinePercentage: String = "0%",
    val disclaimerText: String = "Health readings are informational only and do not replace clinical diagnosis.",
)

class HealthSummaryRepository {
    fun getPatientHealthData(): PatientHealthData {
        val profile = ProfileRepository.getCurrentProfile()
        val summary = DashboardRepository.getCurrentSummary()
        val latest = HealthReadingsRepository.latestReadingFlow.value
        val readings = HealthReadingsRepository.readingsFlow.value
        val doses = MedicationRepository().getScheduledDosesForDate(MedicationRepository.todayIsoDate())

        val name = LoggedInUser.name.ifBlank { profile.fullName }.trim().ifBlank { "Patient" }
        val firstName = name.substringBefore(" ").ifBlank { name }
        val initials = name.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "U" }

        val agePart = if (profile.age != null && profile.age > 0) "${profile.age} years" else ""
        val codePart = profile.patientCode.ifBlank { "Safe Fall Patient" }
        val details = listOf(agePart, codePart).filter { it.isNotBlank() }.joinToString(" · ")

        val hr = latest?.heartRate?.toString() ?: summary.heartRate.takeIf { it.isNotBlank() } ?: "Unavailable"
        val spo2 = latest?.spO2?.toString() ?: summary.bloodOxygen.takeIf { it.isNotBlank() } ?: "Unavailable"
        val bp = latest?.bpFormatted ?: summary.bpFormatted
        val temp = latest?.temperature?.let { "${String.format(java.util.Locale.ENGLISH, "%.1f", it)} °C" }
            ?: summary.temperature.takeIf { it.isNotBlank() }?.let { "$it °C" }
            ?: "Unavailable"

        val takenCount = doses.count { it.status == DoseStatus.TAKEN }
        val totalDoses = doses.size
        val medPct = if (totalDoses > 0) "${(takenCount * 100) / totalDoses}%" else "—"
        val medSub = if (totalDoses > 0) "$takenCount of $totalDoses doses taken today" else "No doses scheduled today"

        val careNotes = listOf(
            profile.medicalConditions.takeIf { it.isNotBlank() }?.let { "Conditions: $it" },
            profile.allergies.takeIf { it.isNotBlank() }?.let { "Allergies: $it" },
        ).filterNotNull().joinToString(" · ").ifBlank { "No medical conditions or allergies listed" }

        val labels = if (readings.isNotEmpty()) {
            readings.take(4).reversed().map { it.recordedAt.substringAfter(" ").take(5).ifBlank { "Recent" } }
        } else {
            listOf("No logs", "—", "Now")
        }

        return PatientHealthData(
            title = "$firstName’s health",
            initials = initials,
            patientName = name,
            patientDetails = details,
            statusBadge = summary.safetyStatus.ifBlank { "Safe" },
            heartRate = hr,
            heartRateUnit = if (hr == "Unavailable") "" else "bpm",
            heartRateSubtitle = summary.heartRateStatus.ifBlank { "Latest reading" },
            bloodOxygen = spo2,
            bloodOxygenUnit = if (spo2 == "Unavailable") "" else "%",
            bloodOxygenSubtitle = latest?.recordedAt?.ifBlank { summary.heartRateTime } ?: "Not yet synced",
            bpFormatted = bp,
            temperatureFormatted = temp,
            dailyStepsText = "${readings.size} logged readings",
            timelineLabels = labels,
            careNotesSubtitle = careNotes,
            medRoutineSubtitle = medSub,
            medRoutinePercentage = medPct,
        )
    }
}
