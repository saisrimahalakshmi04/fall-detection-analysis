package com.example.simats.data.repository

import com.example.simats.data.safezone.SafeZoneRepository
import com.example.simats.data.safezone.SafeZoneStatus

import kotlinx.coroutines.runBlocking

enum class CaregiverNavSection(val label: String, val shortDesc: String) {
    DASHBOARD("Dashboard", "Patient overview"),
    MEDICAL_SCANNER("Patient Medical Scanner", "Scan patient QR"),
    LIVE_MONITORING("Live Monitoring", "CCTV camera feed"),
    GPS_TRACKING("GPS Tracking", "Real-time location"),
    FALL_HISTORY("Fall History", "Events & videos"),
    REPORTS("Reports", "PDF & analytics"),
    SAFE_ZONE("Safe Zone", "Geofence alerts"),
    MEDICATIONS("Medications", "Schedule & adherence"),
    SOS_EMERGENCY("SOS Emergency", "Emergency actions"),
    EMERGENCY_CONTACTS("Emergency Contacts", "Care contacts"),
    ALERTS("Alerts", "Priority inbox"),
    PROFILE("Profile", "Caregiver & links"),
}

data class CaregiverSummary(
    val caregiverName: String = "Caregiver",
    val categoryText: String = "CAREGIVER MONITORING",
    val hasLinkedPatient: Boolean = false,
    val patientInitials: String = "?",
    val patientName: String = "No Patient Linked",
    val patientCode: String = "",
    val patientRelation: String = "Link a patient account to start monitoring",
    val patientMedicalNote: String = "",
    val statusBadge: String = "Standby",
    val isCriticalAlert: Boolean = false,
    val alertTitle: String = "All clear",
    val alertSubtitle: String = "No active emergencies detected",
    val heartRate: String = "Unavailable",
    val heartRateUnit: String = "bpm",
    val heartRateSubtitle: String = "Not yet recorded",
    val spO2: String = "Unavailable",
    val spO2Unit: String = "%",
    val spO2Subtitle: String = "Not yet recorded",
    val bpFormatted: String = "Unavailable",
    val temperatureFormatted: String = "Unavailable",
    val locationTitle: String = "Location unavailable",
    val locationSubtitle: String = "Waiting for patient device GPS sync",
    val safeZoneLabel: String = "Unconfigured",
    val safeZoneOutside: Boolean = false,
    val medicationTitle: String = "No medications scheduled",
    val medicationSubtitle: String = "Add a medication schedule for your patient",
    val cctvStatusTitle: String = "No CCTV camera registered",
    val cctvStatusSubtitle: String = "Open Live Monitoring to connect CCTV",
    val unreadAlertsCount: Int = 0,
    val noticeText: String = "Caregiver monitoring reflects real synced data from the patient device and linked cameras.",
)

class CaregiverDashboardRepository(
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) {
    suspend fun getCaregiverSummary(): CaregiverSummary {
        val session = sessionManager?.getSession()
        val profile = ProfileRepository.getCurrentProfile()
        val selectedPatient = CareLinkRepository.selectedPatientFlow.value
        val caregiverName = session?.userName?.ifBlank { profile.fullName } ?: profile.fullName.ifBlank { "Caregiver" }

        if (selectedPatient == null && session?.linkedPatientEmail.isNullOrBlank()) {
            return CaregiverSummary(
                caregiverName = caregiverName,
                hasLinkedPatient = false,
            )
        }

        val pName = selectedPatient?.fullname?.ifBlank { session?.linkedPatientName.orEmpty() }
            ?: session?.linkedPatientName.orEmpty().ifBlank { "Patient" }
        val pCode = selectedPatient?.patientCode?.ifBlank { session?.linkedPatientCode.orEmpty() }
            ?: session?.linkedPatientCode.orEmpty()
        val pRel = selectedPatient?.relationship?.ifBlank { profile.relationshipLabel }
            ?: profile.relationshipLabel.ifBlank { "Family Caregiver" }
        val pInitials = pName.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "P" }

        val medInfoParts = buildList {
            if (!selectedPatient?.medicalConditions.isNullOrBlank()) add("Conditions: ${selectedPatient?.medicalConditions}")
            if (!selectedPatient?.allergies.isNullOrBlank()) add("Allergies: ${selectedPatient?.allergies}")
        }

        val summary = DashboardRepository.getCurrentSummary()
        val latestVital = HealthReadingsRepository.latestReadingFlow.value
        val hrVal = latestVital?.heartRate?.toString() ?: summary.heartRate.takeIf { it.isNotBlank() }
        val spo2Val = latestVital?.spO2?.toString() ?: summary.bloodOxygen.takeIf { it.isNotBlank() }
        val bpVal = latestVital?.bpFormatted ?: summary.bpFormatted
        val tempVal = latestVital?.temperature?.let { "${String.format(java.util.Locale.ENGLISH, "%.1f", it)} °C" }
            ?: summary.temperature.takeIf { it.isNotBlank() }?.let { "$it °C" }
            ?: "Unavailable"

        val remoteLoc = PatientLocationSyncRepository.latestRemoteLocationFlow.value
        val safeZoneState = SafeZoneRepository.getCurrentState()
        val safeZoneStatus = SafeZoneRepository.getCurrentStatus()

        val events = HistoryRepository.eventsFlow.value
        val latestEmergency = events.firstOrNull { it.tagType == EventTagType.EMERGENCY }
        val notifications = NotificationsRepository.notificationsFlow.value
        val unreadCount = notifications.count { !it.isRead }
        val criticalNotif = notifications.firstOrNull { it.priority == NotificationPriority.CRITICAL && !it.isRead }

        val isCritical = latestEmergency != null ||
            safeZoneStatus == SafeZoneStatus.OUTSIDE_SAFE_ZONE ||
            (latestVital?.hasAbnormalVitals == true) ||
            criticalNotif != null

        val alertHeadline = when {
            latestEmergency != null -> "${latestEmergency.title} (${latestEmergency.dateString})"
            safeZoneStatus == SafeZoneStatus.OUTSIDE_SAFE_ZONE -> "$pName is outside the Safe Zone!"
            criticalNotif != null -> criticalNotif.title
            latestVital?.hasAbnormalVitals == true -> "Abnormal vital readings detected"
            else -> "All readings & safety normal"
        }

        val alertSub = when {
            latestEmergency != null -> latestEmergency.subtitle.ifBlank { "Tap Fall History to review event & video" }
            safeZoneStatus == SafeZoneStatus.OUTSIDE_SAFE_ZONE -> "Moved ${safeZoneState.distanceFromBoundaryMeters.toInt()}m outside boundary"
            criticalNotif != null -> criticalNotif.description
            latestVital?.hasAbnormalVitals == true -> "BP: $bpVal · SpO₂: ${spo2Val ?: "—"}% · HR: ${hrVal ?: "—"} bpm"
            else -> if (latestVital != null) "Last synced ${latestVital.recordedAt}" else "Monitoring synced with $pName"
        }

        val meds = MedicationRepository().getScheduledDosesForDate(MedicationRepository.todayIsoDate())
        val takenCount = meds.count { it.status == DoseStatus.TAKEN }
        val pendingCount = meds.count { it.status == DoseStatus.PENDING }
        val missedCount = meds.count { it.status == DoseStatus.MISSED }

        val cameras = CctvRepository.getCurrentCameras()
        val onlineCams = cameras.count { it.connectionStatus.equals("CONNECTED", ignoreCase = true) }

        return CaregiverSummary(
            caregiverName = caregiverName,
            hasLinkedPatient = true,
            patientInitials = pInitials,
            patientName = pName,
            patientCode = pCode,
            patientRelation = listOfNotNull(pRel, pCode.takeIf { it.isNotBlank() }).joinToString(" · "),
            patientMedicalNote = medInfoParts.joinToString(" · "),
            statusBadge = when {
                latestEmergency != null -> "Emergency"
                safeZoneStatus == SafeZoneStatus.OUTSIDE_SAFE_ZONE -> "Outside Zone"
                latestVital?.hasAbnormalVitals == true -> "Warning"
                else -> "Safe"
            },
            isCriticalAlert = isCritical,
            alertTitle = alertHeadline,
            alertSubtitle = alertSub,
            heartRate = hrVal ?: "Unavailable",
            heartRateUnit = if (hrVal != null) "bpm" else "",
            heartRateSubtitle = latestVital?.recordedAt?.ifBlank { summary.heartRateStatus } ?: "No reading recorded",
            spO2 = spo2Val ?: "Unavailable",
            spO2Unit = if (spo2Val != null) "%" else "",
            spO2Subtitle = latestVital?.recordedAt?.ifBlank { summary.bloodOxygenStatus } ?: "No reading recorded",
            bpFormatted = if (bpVal != "Unavailable") "$bpVal mmHg" else "Unavailable",
            temperatureFormatted = tempVal,
            locationTitle = if (remoteLoc != null) {
                remoteLoc.addressText.ifBlank { "${remoteLoc.latitude}, ${remoteLoc.longitude}" }
            } else {
                "Location unavailable"
            },
            locationSubtitle = if (remoteLoc != null) {
                "GPS synced ${remoteLoc.recordedAt}"
            } else {
                "Waiting for patient device GPS sync"
            },
            safeZoneLabel = when (safeZoneStatus) {
                SafeZoneStatus.SAFE -> "Inside Safe Zone"
                SafeZoneStatus.OUTSIDE_SAFE_ZONE -> "Outside Safe Zone"
                SafeZoneStatus.DISABLED -> "Safe Zone Paused"
                SafeZoneStatus.UNCONFIGURED -> "Not Configured"
            },
            safeZoneOutside = safeZoneStatus == SafeZoneStatus.OUTSIDE_SAFE_ZONE,
            medicationTitle = if (meds.isEmpty()) {
                "No medications scheduled today"
            } else {
                "$takenCount/${meds.size} doses taken today"
            },
            medicationSubtitle = if (meds.isEmpty()) {
                "Tap to schedule medications for $pName"
            } else {
                "$pendingCount pending · $missedCount missed"
            },
            cctvStatusTitle = if (cameras.isEmpty()) {
                "No CCTV camera added"
            } else {
                "${cameras.size} CCTV camera(s) · $onlineCams connected"
            },
            cctvStatusSubtitle = if (cameras.isEmpty()) {
                "Open Live Monitoring to register a Tapo/RTSP camera"
            } else {
                cameras.first().cameraName + " (${cameras.first().roomName})"
            },
            unreadAlertsCount = unreadCount,
        )
    }
}
