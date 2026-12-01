package com.example.simats.data.repository

import com.example.simats.ui.auth.LoggedInUser
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ReportTabType {
    DAILY,
    WEEKLY,
    MONTHLY,
}

data class ReportItem(
    val id: String,
    val title: String,
    val detailsText: String,
)

data class CareReportsData(
    val categoryText: String = "HEALTH & CARE REPORTS",
    val title: String = "Your care reports",
    val latestReportTag: String = "Latest report",
    val syncTimeText: String = "Live sync",
    val reportDateRange: String = "November 2026",
    val reportDescription: String = "Summary of vitals, safety status and medication adherence.",
    val metric1Value: String = "0",
    val metric1Label: String = "Possible falls",
    val metric2Value: String = "72 bpm",
    val metric2Label: String = "Heart rate",
    val metric3Value: String = "98%",
    val metric3Label: String = "Blood oxygen",
    val metric4Value: String = "100%",
    val metric4Label: String = "Medication",
    val downloadButtonText: String = "Export health report",
    val libraryTitle: String = "Report library",
    val reportsList: List<ReportItem> = listOf(
        ReportItem("1", "Current Month Comprehensive Report", "Fall events · Vitals summary · Complete history"),
        ReportItem("2", "Weekly Safety Summary", "7-day continuous monitoring · 0 critical emergencies"),
        ReportItem("3", "Previous Month Health Archive", "Monthly · Full data archive"),
    ),
    val disclaimerText: String = "Reports summarize user data. They are not medical records or diagnostic assessments.",
)

class ReportsRepository(
    private val dashboardRepository: DashboardRepository = DashboardRepository(),
    private val historyRepository: HistoryRepository = HistoryRepository(),
    private val medicationRepository: MedicationRepository = MedicationRepository(),
) {
    fun getCareReportsData(tab: ReportTabType = ReportTabType.WEEKLY): CareReportsData {
        val userName = LoggedInUser.name.ifBlank {
            ProfileRepository.getCurrentProfile().fullName.ifBlank { "User" }
        }
        val summary = DashboardRepository.getCurrentSummary()
        val fallsList = HistoryRepository.eventsFlow.value
        val medsList = MedicationRepository.getCurrentList()

        val fallsCount = fallsList.count { it.tagType == EventTagType.EMERGENCY || it.tagType == EventTagType.RESOLVED }
        val medPercent = if (medsList.isNotEmpty()) {
            val taken = medsList.count { it.isTaken }
            "${(taken * 100) / medsList.size}%"
        } else "100%"

        val range = when (tab) {
            ReportTabType.DAILY -> "Today · Real-time summary"
            ReportTabType.WEEKLY -> "Past 7 days overview"
            ReportTabType.MONTHLY -> "Monthly cumulative overview"
        }

        return CareReportsData(
            categoryText = "HEALTH & CARE REPORTS · ${userName.uppercase()}",
            title = "Your care reports",
            latestReportTag = when (tab) {
                ReportTabType.DAILY -> "Daily Report"
                ReportTabType.WEEKLY -> "Weekly Report"
                ReportTabType.MONTHLY -> "Monthly Report"
            },
            syncTimeText = "Updated just now",
            reportDateRange = range,
            reportDescription = "$userName's care overview, ready to share with family or doctor.",
            metric1Value = "$fallsCount",
            metric1Label = "Possible falls",
            metric2Value = "${summary.heartRate} bpm",
            metric2Label = "Heart rate",
            metric3Value = "${summary.bloodOxygen}%",
            metric3Label = "Blood oxygen",
            metric4Value = medPercent,
            metric4Label = "Medication",
            downloadButtonText = "Export ${tab.name.lowercase()} report",
            reportsList = listOf(
                ReportItem("1", "Comprehensive Vitals & Fall Log", "$range · Vitals & Emergency events"),
                ReportItem("2", "Caregiver Sharing Summary", "Formatted for care team and family review"),
                ReportItem("3", "Medication Adherence Record", "Daily schedule compliance: $medPercent"),
            ),
        )
    }

    fun generateExportText(tab: ReportTabType): String {
        val data = getCareReportsData(tab)
        val userName = LoggedInUser.name.ifBlank {
            ProfileRepository.getCurrentProfile().fullName.ifBlank { "User" }
        }
        return """
            ====================================
            FALL CARE APP - HEALTH REPORT
            ====================================
            User: $userName
            Report Type: ${tab.name}
            Timeframe: ${data.reportDateRange}
            Generated: ${try { val p = "yyyy-MM-dd HH:mm:ss".replace("j", "h").replace("J", "H"); SimpleDateFormat(p, Locale.US).format(
            Date()
        ) } catch (_: Exception) { "Now" }}
            
            VITALS & SAFETY METRICS:
            - Safety Status: ${DashboardRepository.getCurrentSummary().safetyStatus}
            - Possible Falls Detected: ${data.metric1Value}
            - Heart Rate: ${data.metric2Value} (${DashboardRepository.getCurrentSummary().heartRateStatus})
            - Blood Oxygen (SpO2): ${data.metric3Value}
            - Medication Adherence: ${data.metric4Value}
            
            LATEST FALL EVENTS:
            ${HistoryRepository.eventsFlow.value.take(5).joinToString("\n") { "  * [${it.dateString}] ${it.tagText}: ${it.title} - ${it.subtitle}" }}
            
            SCHEDULED MEDICATIONS:
            ${MedicationRepository.getCurrentList().joinToString("\n") { "  * ${it.name} (${it.dosageText}) at ${it.timeText} - ${if (it.isTaken) "TAKEN" else "PENDING"}" }}
            
            DISCLAIMER:
            ${data.disclaimerText}
            ====================================
        """.trimIndent()
    }
}
