package com.example.simats.data.repository

import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

enum class VitalsTimeframe {
    LIVE,
    DAY,
    WEEK,
}

enum class VitalsChartMetric(val label: String, val unit: String) {
    HEART_RATE("Heart Rate", "bpm"),
    SPO2("SpO₂", "%"),
    BLOOD_PRESSURE("Blood Pressure", "mmHg"),
    TEMPERATURE("Temperature", "°C"),
}

enum class TemperatureUnit(val symbol: String) {
    CELSIUS("°C"),
    FAHRENHEIT("°F"),
}

enum class VitalStatusTone {
    UNAVAILABLE,
    NORMAL,
    WARNING,
    CRITICAL,
}

data class VitalSignsData(
    val categoryText: String = "HEALTH MONITORING",
    val title: String = "Health Monitoring",
    val patientLabel: String = "",
    val sourceLabel: String = "No readings yet",
    val isLiveSource: Boolean = false,
    val hasAnyReading: Boolean = false,

    val heartRateTitle: String = "Heart Rate",
    val heartRateValue: String = "Unavailable",
    val heartRateUnit: String = "bpm",
    val heartRateStatus: String = "Unavailable",
    val heartRateTone: VitalStatusTone = VitalStatusTone.UNAVAILABLE,
    val heartRateAbnormal: Boolean = false,
    val heartRateFooter: String = "No heart rate history",
    val heartRateHistoryCount: Int = 0,

    val spO2Title: String = "Blood Oxygen (SpO₂)",
    val spO2Value: String = "Unavailable",
    val spO2Unit: String = "%",
    val spO2Status: String = "Unavailable",
    val spO2Tone: VitalStatusTone = VitalStatusTone.UNAVAILABLE,
    val spO2Abnormal: Boolean = false,
    val isSpO2Critical: Boolean = false,
    val spO2Footer: String = "No SpO₂ history",
    val spO2HistoryCount: Int = 0,

    val bpTitle: String = "Blood Pressure",
    val bpValue: String = "Unavailable",
    val bpUnit: String = "mmHg",
    val bpStatus: String = "Unavailable",
    val bpTone: VitalStatusTone = VitalStatusTone.UNAVAILABLE,
    val bpAbnormal: Boolean = false,
    val bpFooter: String = "No BP history",
    val bpHistoryCount: Int = 0,

    val temperatureTitle: String = "Body Temperature",
    val temperatureValue: String = "Unavailable",
    val temperatureUnit: String = "°C",
    val temperatureStatus: String = "Unavailable",
    val temperatureTone: VitalStatusTone = VitalStatusTone.UNAVAILABLE,
    val temperatureAbnormal: Boolean = false,
    val temperatureFooter: String = "No temperature history",
    val temperatureHistoryCount: Int = 0,

    val lastRecordedAt: String = "",
    val readings: List<HealthReadingRecord> = emptyList(),
    val disclaimerText: String = "Safe Fall displays sensor or manually logged readings for tracking only and does not diagnose medical conditions. Always verify concerning values with a healthcare professional.",
)

class VitalsRepository(
    private val readingsRepo: HealthReadingsRepository = HealthReadingsRepository(),
) {
    val readingsFlow: StateFlow<List<HealthReadingRecord>> = HealthReadingsRepository.readingsFlow
    val pendingCountFlow: StateFlow<Int> = HealthReadingsRepository.pendingCountFlow

    suspend fun loadCachedForPatient(patientEmail: String): List<HealthReadingRecord> =
        readingsRepo.loadCachedForUser(patientEmail)

    suspend fun loadForPatient(
        patientEmail: String,
        actorEmail: String,
        limit: Int = 60,
    ): List<HealthReadingRecord> = readingsRepo.loadReadings(patientEmail, actorEmail, limit)

    suspend fun recordReading(
        patientEmail: String,
        heartRate: Int?,
        spO2: Int?,
        bpSystolic: Int?,
        bpDiastolic: Int?,
        temperature: Double?,
        sourceType: String = "MANUAL",
        deviceName: String = "",
        notes: String = "",
        actorEmail: String = "",
        recordedAt: String = "",
        clientReadingId: String = "",
    ): SaveHealthReadingResult = readingsRepo.recordReading(
        patientEmail = patientEmail,
        heartRate = heartRate,
        spO2 = spO2,
        bpSystolic = bpSystolic,
        bpDiastolic = bpDiastolic,
        temperature = temperature,
        sourceType = sourceType,
        deviceName = deviceName,
        notes = notes,
        actorEmail = actorEmail,
        recordedAt = recordedAt,
        clientReadingId = clientReadingId,
    )

    suspend fun deleteReading(
        patientEmail: String,
        reading: HealthReadingRecord,
        actorEmail: String = "",
    ): SaveHealthReadingResult = readingsRepo.deleteReading(patientEmail, reading, actorEmail)

    fun buildVitalSignsData(
        readings: List<HealthReadingRecord>,
        summary: HealthSummary,
        patientLabel: String,
        tempUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    ): VitalSignsData {
        val latest = readings.firstOrNull()
        val hrLatestRec = readings.firstOrNull { it.heartRate != null }
        val spo2LatestRec = readings.firstOrNull { it.spO2 != null }
        val bpLatestRec = readings.firstOrNull { it.bpSystolic != null && it.bpDiastolic != null }
        val tempLatestRec = readings.firstOrNull { it.temperature != null }

        val hrVal = hrLatestRec?.heartRate ?: summary.heartRate.toIntOrNull()
        val spo2Val = spo2LatestRec?.spO2 ?: summary.bloodOxygen.toIntOrNull()
        val sysVal = bpLatestRec?.bpSystolic ?: summary.bpSystolic.toIntOrNull()
        val diaVal = bpLatestRec?.bpDiastolic ?: summary.bpDiastolic.toIntOrNull()
        val tempCelsius = tempLatestRec?.temperature ?: summary.temperature.toDoubleOrNull()

        val hasAny = latest != null || hrVal != null || spo2Val != null || sysVal != null || tempCelsius != null
        val sourceRaw = latest?.sourceType ?: summary.vitalsSource
        val isLive = sourceRaw.equals("DEVICE", ignoreCase = true) || sourceRaw.equals("LIVE", ignoreCase = true)
        val sourceText = when {
            !hasAny -> "No readings yet"
            isLive -> latest?.deviceName?.takeIf { it.isNotBlank() }?.let { "Sensor · $it" } ?: "Sensor Reading"
            else -> "Manual Entry"
        }

        val (hrStatus, hrTone) = when {
            hrVal == null -> "Unavailable" to VitalStatusTone.UNAVAILABLE
            hrVal < 60 -> "Low" to VitalStatusTone.WARNING
            hrVal > 100 -> "High" to (if (hrVal > 120) VitalStatusTone.CRITICAL else VitalStatusTone.WARNING)
            else -> "Normal" to VitalStatusTone.NORMAL
        }
        val hrAbnormal = hrTone == VitalStatusTone.WARNING || hrTone == VitalStatusTone.CRITICAL

        val (spo2Status, spo2Tone) = when {
            spo2Val == null -> "Unavailable" to VitalStatusTone.UNAVAILABLE
            spo2Val < 90 -> "Critical" to VitalStatusTone.CRITICAL
            spo2Val < 95 -> "Low" to VitalStatusTone.WARNING
            else -> "Normal" to VitalStatusTone.NORMAL
        }
        val spo2Abnormal = spo2Tone == VitalStatusTone.WARNING || spo2Tone == VitalStatusTone.CRITICAL
        val isSpO2Critical = spo2Val != null && spo2Val < 90

        val (bpStatus, bpTone) = when {
            sysVal == null || diaVal == null -> "Unavailable" to VitalStatusTone.UNAVAILABLE
            sysVal >= 140 || diaVal >= 90 -> "High" to VitalStatusTone.CRITICAL
            sysVal >= 130 || diaVal >= 80 -> "High" to VitalStatusTone.WARNING
            sysVal in 120..129 && diaVal < 80 -> "Elevated" to VitalStatusTone.WARNING
            sysVal < 90 || diaVal < 60 -> "Low" to VitalStatusTone.WARNING
            else -> "Normal" to VitalStatusTone.NORMAL
        }
        val bpAbnormal = bpTone == VitalStatusTone.WARNING || bpTone == VitalStatusTone.CRITICAL

        val (tempStatus, tempTone) = when {
            tempCelsius == null -> "Unavailable" to VitalStatusTone.UNAVAILABLE
            tempCelsius >= 38.0 -> "High (Fever)" to VitalStatusTone.CRITICAL
            tempCelsius >= 37.5 -> "High" to VitalStatusTone.WARNING
            tempCelsius < 35.5 -> "Low" to VitalStatusTone.CRITICAL
            tempCelsius < 36.1 -> "Low" to VitalStatusTone.WARNING
            else -> "Normal" to VitalStatusTone.NORMAL
        }
        val tempAbnormal = tempTone == VitalStatusTone.WARNING || tempTone == VitalStatusTone.CRITICAL

        val hrHistory = readings.mapNotNull { it.heartRate }
        val spo2History = readings.mapNotNull { it.spO2 }
        val bpHistoryCount = readings.count { it.bpSystolic != null && it.bpDiastolic != null }
        val tempHistoryCount = readings.count { it.temperature != null }

        val tempDisplayValue = tempCelsius?.let { c ->
            val v = if (tempUnit == TemperatureUnit.FAHRENHEIT) (c * 9.0 / 5.0) + 32.0 else c
            String.format(Locale.ENGLISH, "%.1f", v)
        } ?: "Unavailable"

        return VitalSignsData(
            patientLabel = patientLabel,
            sourceLabel = sourceText,
            isLiveSource = isLive,
            hasAnyReading = hasAny,
            heartRateValue = hrVal?.toString() ?: "Unavailable",
            heartRateStatus = hrStatus,
            heartRateTone = hrTone,
            heartRateAbnormal = hrAbnormal,
            heartRateHistoryCount = hrHistory.size,
            heartRateFooter = if (hrHistory.isNotEmpty()) {
                val timePart = hrLatestRec?.recordedAt?.let { shortTimestamp(it) }?.takeIf { it.isNotBlank() }
                "${hrHistory.size} logs · Avg ${hrHistory.average().toInt()} bpm" +
                    (timePart?.let { " · $it" } ?: "")
            } else {
                hrLatestRec?.recordedAt?.takeIf { it.isNotBlank() }?.let { "Latest $it" } ?: "No heart rate history"
            },
            spO2Value = spo2Val?.toString() ?: "Unavailable",
            spO2Status = spo2Status,
            spO2Tone = spo2Tone,
            spO2Abnormal = spo2Abnormal,
            isSpO2Critical = isSpO2Critical,
            spO2HistoryCount = spo2History.size,
            spO2Footer = if (spo2History.isNotEmpty()) {
                val timePart = spo2LatestRec?.recordedAt?.let { shortTimestamp(it) }?.takeIf { it.isNotBlank() }
                "${spo2History.size} logs · Min ${spo2History.min()}%" +
                    (timePart?.let { " · $it" } ?: "")
            } else {
                spo2LatestRec?.recordedAt?.takeIf { it.isNotBlank() }?.let { "Latest $it" } ?: "No SpO₂ history"
            },
            bpValue = if (sysVal != null && diaVal != null) "$sysVal/$diaVal" else "Unavailable",
            bpStatus = bpStatus,
            bpTone = bpTone,
            bpAbnormal = bpAbnormal,
            bpHistoryCount = bpHistoryCount,
            bpFooter = if (bpHistoryCount > 0) {
                val timePart = bpLatestRec?.recordedAt?.let { shortTimestamp(it) }?.takeIf { it.isNotBlank() }
                "$bpHistoryCount logs" + (timePart?.let { " · $it" } ?: "")
            } else {
                "Tap + to record manually"
            },
            temperatureValue = tempDisplayValue,
            temperatureUnit = tempUnit.symbol,
            temperatureStatus = tempStatus,
            temperatureTone = tempTone,
            temperatureAbnormal = tempAbnormal,
            temperatureHistoryCount = tempHistoryCount,
            temperatureFooter = if (tempHistoryCount > 0) {
                val timePart = tempLatestRec?.recordedAt?.let { shortTimestamp(it) }?.takeIf { it.isNotBlank() }
                "$tempHistoryCount logs" + (timePart?.let { " · $it" } ?: "")
            } else {
                "Tap + to record manually"
            },
            lastRecordedAt = latest?.recordedAt?.ifBlank { summary.heartRateTime } ?: "",
            readings = readings,
        )
    }

    private fun shortTimestamp(recordedAt: String): String {
        val parts = recordedAt.trim().split(" ")
        return if (parts.size >= 2) "${parts[0].takeLast(5)} ${parts[1].take(5)}" else recordedAt.take(10)
    }
}
