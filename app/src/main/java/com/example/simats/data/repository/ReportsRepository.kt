package com.example.simats.data.repository

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.simats.ui.auth.LoggedInUser
import java.io.File
import java.io.FileOutputStream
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
    val title: String = "Care reports & analytics",
    val latestReportTag: String = "Latest report",
    val syncTimeText: String = "Live sync",
    val reportDateRange: String = "Past 7 days overview",
    val reportDescription: String = "Summary of vitals, safety status, falls, and medication adherence.",
    val metric1Value: String = "0",
    val metric1Label: String = "Possible falls",
    val metric2Value: String = "Unavailable",
    val metric2Label: String = "Heart rate",
    val metric3Value: String = "Unavailable",
    val metric3Label: String = "Blood oxygen",
    val metric4Value: String = "—",
    val metric4Label: String = "Medication",
    val bpValue: String = "Unavailable",
    val tempValue: String = "Unavailable",
    val downloadButtonText: String = "Export PDF Report",
    val libraryTitle: String = "Report summaries",
    val reportsList: List<ReportItem> = emptyList(),
    val disclaimerText: String = "Reports summarize recorded system measurements and are not clinical diagnostic records.",
)

class ReportsRepository(
    private val dashboardRepository: DashboardRepository = DashboardRepository(),
    private val historyRepository: HistoryRepository = HistoryRepository(),
    private val medicationRepository: MedicationRepository = MedicationRepository(),
) {
    private fun resolvePatientName(): String {
        val session = SessionManager.getInstance()?.getSession()
        if (session?.isCaregiver == true && session.linkedPatientName.isNotBlank()) {
            return session.linkedPatientName
        }
        return LoggedInUser.name.ifBlank {
            ProfileRepository.getCurrentProfile().fullName.ifBlank { "Patient" }
        }
    }

    fun getCareReportsData(tab: ReportTabType = ReportTabType.WEEKLY): CareReportsData {
        val userName = resolvePatientName()
        val summary = DashboardRepository.getCurrentSummary()
        val latest = HealthReadingsRepository.latestReadingFlow.value
        val readings = HealthReadingsRepository.readingsFlow.value
        val fallsList = HistoryRepository.eventsFlow.value
        val doses = medicationRepository.getScheduledDosesForDate(MedicationRepository.todayIsoDate())
        val medsList = MedicationRepository.getCurrentList()

        val fallsCount = fallsList.count { it.tagType == EventTagType.EMERGENCY || it.tagType == EventTagType.RESOLVED }
        val medPercent = when {
            doses.isNotEmpty() -> {
                val taken = doses.count { it.status == DoseStatus.TAKEN }
                "${(taken * 100) / doses.size}%"
            }
            medsList.isNotEmpty() -> {
                val taken = medsList.count { it.isTaken }
                "${(taken * 100) / medsList.size}%"
            }
            else -> "—"
        }

        val hrVal = latest?.heartRate?.toString() ?: summary.heartRate.takeIf { it.isNotBlank() }
        val spo2Val = latest?.spO2?.toString() ?: summary.bloodOxygen.takeIf { it.isNotBlank() }
        val bpVal = latest?.bpFormatted ?: summary.bpFormatted
        val tempVal = latest?.temperature?.let { "${String.format(Locale.ENGLISH, "%.1f", it)} °C" }
            ?: summary.temperature.takeIf { it.isNotBlank() }?.let { "$it °C" }
            ?: "Unavailable"

        val range = when (tab) {
            ReportTabType.DAILY -> "Today · Daily report"
            ReportTabType.WEEKLY -> "Past 7 days overview"
            ReportTabType.MONTHLY -> "Monthly cumulative overview"
        }

        return CareReportsData(
            categoryText = "HEALTH & CARE REPORTS · ${userName.uppercase(Locale.ENGLISH)}",
            title = "Care Reports & PDF",
            latestReportTag = when (tab) {
                ReportTabType.DAILY -> "Daily Report"
                ReportTabType.WEEKLY -> "Weekly Report"
                ReportTabType.MONTHLY -> "Monthly Report"
            },
            syncTimeText = if (latest != null) "Updated ${latest.recordedAt}" else "Live sync",
            reportDateRange = range,
            reportDescription = "$userName's vitals (${readings.size} logs), fall frequency ($fallsCount), BP & medication adherence.",
            metric1Value = "$fallsCount",
            metric1Label = "Fall events",
            metric2Value = if (hrVal != null) "$hrVal bpm" else "Unavailable",
            metric2Label = "Heart rate",
            metric3Value = if (spo2Val != null) "$spo2Val%" else "Unavailable",
            metric3Label = "SpO₂",
            metric4Value = medPercent,
            metric4Label = "Medication",
            bpValue = if (bpVal != "Unavailable") "$bpVal mmHg" else "Unavailable",
            tempValue = tempVal,
            downloadButtonText = "Export ${tab.name.lowercase(Locale.ENGLISH)} PDF",
            reportsList = listOf(
                ReportItem("1", "Blood Pressure & Vitals Trend", "BP: $bpVal · HR: ${hrVal ?: "—"} bpm · SpO₂: ${spo2Val ?: "—"}%"),
                ReportItem("2", "Fall Frequency & Incident Log", "$fallsCount recorded fall event(s) · ${fallsList.size} total events"),
                ReportItem("3", "Medication Adherence Summary", "Compliance today: $medPercent (${doses.size} scheduled doses)"),
            ),
        )
    }

    fun generateExportText(tab: ReportTabType): String {
        val data = getCareReportsData(tab)
        val userName = resolvePatientName()
        return """
            ====================================
            SAFE FALL - HEALTH & CARE REPORT
            ====================================
            Patient: $userName
            Report Type: ${tab.name}
            Timeframe: ${data.reportDateRange}
            Generated: ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())}

            VITALS & SAFETY METRICS:
            - Safety Status: ${DashboardRepository.getCurrentSummary().safetyStatus}
            - Fall Events: ${data.metric1Value}
            - Heart Rate: ${data.metric2Value}
            - Oxygen Saturation (SpO2): ${data.metric3Value}
            - Blood Pressure: ${data.bpValue}
            - Temperature: ${data.tempValue}
            - Medication Adherence: ${data.metric4Value}

            LATEST FALL EVENTS:
            ${HistoryRepository.eventsFlow.value.take(8).joinToString("\n") { "  * [${it.dateString}] ${it.tagText}: ${it.title} - ${it.subtitle}" }.ifBlank { "  None recorded." }}

            RECENT HEALTH READINGS:
            ${HealthReadingsRepository.readingsFlow.value.take(8).joinToString("\n") { "  * [${it.recordedAt}] HR:${it.heartRate ?: "—"} SpO2:${it.spO2 ?: "—"} BP:${it.bpFormatted} Temp:${it.temperature ?: "—"}" }.ifBlank { "  None recorded." }}

            MEDICATION SCHEDULE:
            ${MedicationRepository.getCurrentList().joinToString("\n") { "  * ${it.name} (${it.dosageText}) at ${it.timeText}" }.ifBlank { "  None scheduled." }}
            ====================================
        """.trimIndent()
    }

    fun generatePdfReport(
        context: Context,
        tab: ReportTabType,
        saveToDownloads: Boolean = false,
    ): Result<File> {
        return try {
            val data = getCareReportsData(tab)
            val userName = resolvePatientName()
            val session = SessionManager.getInstance()?.getSession()
            val patientCode = if (session?.isCaregiver == true) session.linkedPatientCode else session?.patientCode.orEmpty()
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val prettyTime = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.ENGLISH).format(Date())

            val pdf = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            var page = pdf.startPage(pageInfo)
            var canvas: Canvas = page.canvas

            val headerPaint = Paint().apply { color = Color.parseColor("#1E40AF") }
            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subHeaderPaint = Paint().apply {
                color = Color.parseColor("#DBEAFE")
                textSize = 11f
            }
            val sectionPaint = Paint().apply {
                color = Color.parseColor("#0F172A")
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint().apply {
                color = Color.parseColor("#334155")
                textSize = 10.5f
            }
            val mutedPaint = Paint().apply {
                color = Color.parseColor("#64748B")
                textSize = 9.5f
            }
            val linePaint = Paint().apply {
                color = Color.parseColor("#CBD5E1")
                strokeWidth = 1f
            }

            // Header Banner
            canvas.drawRect(0f, 0f, 595f, 86f, headerPaint)
            canvas.drawText("SAFE FALL · ${data.latestReportTag.uppercase(Locale.ENGLISH)}", 32f, 36f, titlePaint)
            canvas.drawText("Patient: $userName ${if (patientCode.isNotBlank()) "($patientCode)" else ""} · Generated: $prettyTime", 32f, 58f, subHeaderPaint)
            canvas.drawText("Period: ${data.reportDateRange}", 32f, 74f, subHeaderPaint)

            var y = 112f

            fun ensureSpace(needed: Float) {
                if (y + needed > 800f) {
                    pdf.finishPage(page)
                    page = pdf.startPage(pageInfo)
                    canvas = page.canvas
                    y = 44f
                }
            }

            fun drawLineSection(heading: String) {
                ensureSpace(32f)
                y += 8f
                canvas.drawText(heading, 32f, y, sectionPaint)
                y += 6f
                canvas.drawLine(32f, y, 563f, y, linePaint)
                y += 16f
            }

            // 1. Summary Metrics
            drawLineSection("1. Health & Safety Summary")
            val summaryLines = listOf(
                "Safety Status: ${DashboardRepository.getCurrentSummary().safetyStatus} · Sync: ${data.syncTimeText}",
                "Heart Rate: ${data.metric2Value}    |    Oxygen Saturation (SpO2): ${data.metric3Value}",
                "Blood Pressure: ${data.bpValue}    |    Body Temperature: ${data.tempValue}",
                "Fall Events: ${data.metric1Value}    |    Medication Adherence: ${data.metric4Value}",
            )
            summaryLines.forEach { line ->
                ensureSpace(18f)
                canvas.drawText(line, 32f, y, bodyPaint)
                y += 16f
            }

            // 2. Recent Vitals History
            drawLineSection("2. Recent Health Measurements")
            val readings = HealthReadingsRepository.readingsFlow.value.take(10)
            if (readings.isEmpty()) {
                canvas.drawText("No recorded health measurements available.", 32f, y, mutedPaint)
                y += 16f
            } else {
                readings.forEach { rec ->
                    ensureSpace(16f)
                    val line = "${rec.recordedAt}  ·  HR: ${rec.heartRate ?: "—"} bpm  ·  SpO2: ${rec.spO2 ?: "—"}%  ·  BP: ${rec.bpFormatted}  ·  Temp: ${rec.temperature ?: "—"}°C"
                    canvas.drawText(line.take(92), 32f, y, bodyPaint)
                    y += 15f
                }
            }

            // 3. Fall History
            drawLineSection("3. Fall Detection & Incident History")
            val falls = HistoryRepository.eventsFlow.value.take(10)
            if (falls.isEmpty()) {
                canvas.drawText("No fall events recorded.", 32f, y, mutedPaint)
                y += 16f
            } else {
                falls.forEach { ev ->
                    ensureSpace(16f)
                    val line = "[${ev.dateString}] ${ev.tagText} · ${ev.title} (${ev.roomName.ifBlank { "Home" }})"
                    canvas.drawText(line.take(92), 32f, y, bodyPaint)
                    y += 15f
                }
            }

            // 4. Medications
            drawLineSection("4. Medication Schedule & Adherence")
            val meds = MedicationRepository.getCurrentList()
            if (meds.isEmpty()) {
                canvas.drawText("No medications currently scheduled.", 32f, y, mutedPaint)
                y += 16f
            } else {
                meds.take(12).forEach { med ->
                    ensureSpace(16f)
                    val statusLabel = if (med.isTaken) "Taken" else "Pending"
                    val line = "${med.name} (${med.dosageText}) at ${med.timeText} · Status: $statusLabel"
                    canvas.drawText(line.take(92), 32f, y, bodyPaint)
                    y += 15f
                }
            }

            ensureSpace(30f)
            y += 12f
            canvas.drawLine(32f, y, 563f, y, linePaint)
            y += 14f
            canvas.drawText(data.disclaimerText, 32f, y, mutedPaint)

            pdf.finishPage(page)

            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val safeName = "SafeFall_${tab.name}_Report_$timestamp.pdf"
            val pdfFile = File(reportsDir, safeName)
            FileOutputStream(pdfFile).use { out ->
                pdf.writeTo(out)
            }
            pdf.close()

            if (saveToDownloads) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                        put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    if (uri != null) {
                        resolver.openOutputStream(uri)?.use { out ->
                            pdfFile.inputStream().use { inp -> inp.copyTo(out) }
                        }
                        values.clear()
                        values.put(MediaStore.Downloads.IS_PENDING, 0)
                        resolver.update(uri, values, null, null)
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val dlDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    dlDir.mkdirs()
                    pdfFile.copyTo(File(dlDir, safeName), overwrite = true)
                }
            }

            Result.success(pdfFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
