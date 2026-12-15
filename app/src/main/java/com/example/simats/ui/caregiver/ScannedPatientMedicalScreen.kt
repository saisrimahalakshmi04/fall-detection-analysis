package com.example.simats.ui.caregiver

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simats.data.repository.MedicalQrRepository
import com.example.simats.data.repository.PatientMedicalEmergencyContact
import com.example.simats.data.repository.SessionManager
import com.example.simats.ui.components.CalendarIcon
import com.example.simats.ui.components.ClipboardNoteIcon
import com.example.simats.ui.components.PhoneIcon
import com.example.simats.ui.components.PillIcon
import com.example.simats.ui.components.QrScannerIcon
import com.example.simats.ui.components.ShieldCheckIcon
import com.example.simats.ui.components.TopBackBar
import com.example.simats.ui.components.WarningTriangleIcon
import com.example.simats.ui.theme.BackgroundEnd
import com.example.simats.ui.theme.BackgroundMiddle
import com.example.simats.ui.theme.BackgroundStart
import com.example.simats.ui.theme.CardBorder
import com.example.simats.ui.theme.OrbitLineColor
import com.example.simats.ui.theme.PrimaryBlue
import com.example.simats.ui.theme.PulseTeal
import com.example.simats.ui.theme.TagBackground
import com.example.simats.ui.theme.TextPrimary
import com.example.simats.ui.theme.TextSecondary
import com.example.simats.ui.theme.TextTeal
import com.example.simats.ui.user_profile.ProfileAvatar

@Composable
fun ScannedPatientMedicalScreen(
    onNavigateBack: () -> Unit = {},
    onRescanQr: () -> Unit = {},
) {
    val bundle by MedicalQrRepository.lastScannedBundleFlow.collectAsState()
    val isCaregiver = SessionManager.getInstance()?.getSession()?.isCaregiver != false
    val context = LocalContext.current

    fun dialPhone(phone: String) {
        val clean = phone.trim()
        if (clean.isEmpty()) return
        runCatching {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
            context.startActivity(intent)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(BackgroundStart, BackgroundMiddle, BackgroundEnd),
                ),
            )
            .systemBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            TopBackBar(
                onNavigateBack = onNavigateBack,
                showBell = false,
            )
            Text(
                text = "Patient Medical Profile",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
            )

            if (!isCaregiver || bundle == null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (!isCaregiver) "Caregiver Access Only" else "No Scanned Patient Data",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        Text(
                            text = if (!isCaregiver) {
                                "Only authorized caregivers can view scanned medical records."
                            } else {
                                "Scan an authorized patient's Medical QR code to view their clinical records."
                            },
                            fontSize = 12.sp,
                            color = TextSecondary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = onNavigateBack, shape = RoundedCornerShape(14.dp)) {
                                Text("Back")
                            }
                            if (isCaregiver) {
                                Button(
                                    onClick = onRescanQr,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                ) {
                                    Text("Scan QR")
                                }
                            }
                        }
                    }
                }
                return@Column
            }

            val data = bundle!!
            val info = data.patientInfo

            // Verification Audit Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFF0FDF4),
                border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        ShieldCheckIcon(modifier = Modifier.size(18.dp), color = PulseTeal)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Verified Caregiver Access · ${data.relationship.ifBlank { "Authorized" }}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = PulseTeal,
                            )
                            if (data.scannedAt.isNotBlank()) {
                                Text(
                                    text = "Audit logged at ${data.scannedAt}",
                                    fontSize = 10.sp,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = PrimaryBlue,
                        onClick = onRescanQr,
                    ) {
                        Text(
                            text = "Rescan",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            // CARD 1: Patient Information
            MedicalDetailCard(
                title = "Patient Information",
                subtitle = "Verified identity & primary care contacts",
                badge = info.patientCode.ifBlank { "Patient" },
                badgeColor = PrimaryBlue,
            ) {
                val initials = info.fullName.split(" ")
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.first().uppercaseChar().toString() }
                    .ifBlank { "P" }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProfileAvatar(
                        photoUri = info.profilePhotoUri,
                        initials = initials,
                        size = 56.dp,
                        textSize = 20.sp,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = info.fullName.ifBlank { "Patient" },
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        val demoParts = buildList {
                            info.age?.let { if (it > 0) add("$it yrs") }
                            if (info.gender.isNotBlank()) add(info.gender)
                            if (info.bloodGroup.isNotBlank()) add("Blood: ${info.bloodGroup}")
                        }
                        if (demoParts.isNotEmpty()) {
                            Text(
                                text = demoParts.joinToString(" · "),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextTeal,
                            )
                        }
                        if (info.phone.isNotBlank()) {
                            Text(
                                text = "Phone: ${info.phone}",
                                fontSize = 12.sp,
                                color = TextSecondary,
                            )
                        }
                    }
                }

                if (info.homeAddress.isNotBlank()) {
                    InfoLine(label = "Home Address", value = info.homeAddress)
                }

                if (info.emergencyContacts.isNotEmpty()) {
                    HorizontalDivider(color = OrbitLineColor)
                    Text(
                        text = "Emergency Contacts (${info.emergencyContacts.size})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                    info.emergencyContacts.forEach { contact ->
                        EmergencyContactCallRow(contact = contact, onCall = ::dialPhone)
                    }
                }
            }

            // CARD 2: Medical Conditions
            val cond = data.conditionsSection
            MedicalDetailCard(
                title = "Medical Conditions",
                subtitle = "Diagnosed conditions, allergies & precautions",
                badge = "${cond.items.size} Listed",
                badgeColor = PrimaryBlue,
                icon = { ClipboardNoteIcon(modifier = Modifier.size(18.dp), color = PrimaryBlue) },
            ) {
                if (cond.items.isNotEmpty()) {
                    cond.items.forEach { entry ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = if (entry.isCritical) Color(0xFFFFF1F2) else Color(0xFFF8FAFC),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = entry.diseaseName,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = if (entry.isCritical) Color(0xFFFEE2E2) else TagBackground,
                                    ) {
                                        Text(
                                            text = entry.severity.ifBlank { "Recorded" },
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (entry.isCritical) Color(0xFFDC2626) else PrimaryBlue,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                if (entry.diagnosisDate.isNotBlank()) {
                                    Text("Diagnosed: ${entry.diagnosisDate}", fontSize = 11.sp, color = TextSecondary)
                                }
                                if (entry.notes.isNotBlank()) {
                                    Text(entry.notes, fontSize = 11.sp, color = TextSecondary)
                                }
                            }
                        }
                    }
                } else if (cond.summaryConditions.isNotBlank()) {
                    InfoLine(label = "Existing Conditions", value = cond.summaryConditions)
                } else {
                    Text("No diagnosed conditions recorded yet.", fontSize = 12.sp, color = TextSecondary)
                }

                InfoLine(
                    label = "Allergies",
                    value = cond.allergies.ifBlank { "No known allergies recorded" },
                    highlightColor = if (cond.allergies.isNotBlank()) Color(0xFFD97706) else TextPrimary,
                )
                if (cond.medicalHistory.isNotBlank()) {
                    InfoLine(label = "Previous Medical History", value = cond.medicalHistory)
                }
                if (cond.precautions.isNotBlank()) {
                    InfoLine(label = "Special Precautions", value = cond.precautions)
                }
            }

            // CARD 3: Regular Medicines (Read-only with Schedule + Adherence)
            MedicalDetailCard(
                title = "Regular Medicines",
                subtitle = "Current prescription schedule & adherence (read-only)",
                badge = "${data.regularMedicines.size} Active",
                badgeColor = PulseTeal,
                icon = { PillIcon(modifier = Modifier.size(18.dp), color = PulseTeal) },
            ) {
                if (data.regularMedicines.isEmpty()) {
                    Text("No active regular medicines scheduled.", fontSize = 12.sp, color = TextSecondary)
                } else {
                    val morningCount = data.regularMedicines.count { it.scheduleSlot.equals("Morning", ignoreCase = true) }
                    val afternoonCount = data.regularMedicines.count { it.scheduleSlot.equals("Afternoon", ignoreCase = true) }
                    val nightCount = data.regularMedicines.count { it.scheduleSlot.equals("Night", ignoreCase = true) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TagChip(text = "Morning: $morningCount")
                        TagChip(text = "Afternoon: $afternoonCount")
                        TagChip(text = "Night: $nightCount")
                    }
                    data.regularMedicines.forEach { med ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFF8FAFC),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = med.name,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary,
                                        )
                                        Text(
                                            text = listOfNotNull(
                                                med.dosage.takeIf { it.isNotBlank() },
                                                med.tabletCount.takeIf { it.isNotBlank() },
                                                med.frequency.takeIf { it.isNotBlank() },
                                            ).joinToString(" · "),
                                            fontSize = 11.sp,
                                            color = TextSecondary,
                                        )
                                    }
                                    val (stBg, stFg) = when (med.todayStatus.uppercase()) {
                                        "TAKEN" -> Color(0xFFDCFCE7) to PulseTeal
                                        "MISSED" -> Color(0xFFFEE2E2) to Color(0xFFDC2626)
                                        else -> Color(0xFFEDF5FF) to PrimaryBlue
                                    }
                                    Surface(shape = CircleShape, color = stBg) {
                                        Text(
                                            text = med.todayStatus,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = stFg,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(top = 2.dp),
                                ) {
                                    TagChip(text = "${med.scheduleSlot} · ${med.scheduledTime}")
                                    TagChip(text = med.foodTiming)
                                }

                                if (med.startDate.isNotBlank() || med.endDate.isNotBlank()) {
                                    Text(
                                        text = "Course: ${med.startDate.ifBlank { "Started" }} -> ${med.endDate.ifBlank { "Ongoing" }}",
                                        fontSize = 11.sp,
                                        color = TextSecondary,
                                    )
                                }
                                if (med.instructions.isNotBlank() || med.notes.isNotBlank()) {
                                    Text(
                                        text = "Doctor note: ${listOf(med.instructions, med.notes).filter { it.isNotBlank() }.joinToString(" · ")}",
                                        fontSize = 11.sp,
                                        color = TextPrimary,
                                    )
                                }
                                if (med.trackedDoses > 0) {
                                    Text(
                                        text = "Adherence: ${med.takenCount}/${med.trackedDoses} taken (${med.adherencePct ?: 0}%)" +
                                            if (med.lastTakenAt.isNotBlank()) " · Last taken: ${med.lastTakenAt}" else "",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = PulseTeal,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // CARD 4: Treatment Details
            MedicalDetailCard(
                title = "Treatment Details",
                subtitle = "Hospital therapy & physician care plan",
                badge = "${data.treatmentDetails.size} Plans",
                badgeColor = PrimaryBlue,
            ) {
                if (data.treatmentDetails.isEmpty()) {
                    Text("No ongoing treatment plans recorded.", fontSize = 12.sp, color = TextSecondary)
                } else {
                    data.treatmentDetails.forEach { tr ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFF8FAFC),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = "${tr.treatmentType} — ${tr.diseaseName}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                )
                                val facility = listOfNotNull(
                                    tr.hospitalName.takeIf { it.isNotBlank() },
                                    tr.doctorName.takeIf { it.isNotBlank() }?.let { "Dr. $it" },
                                ).joinToString(" · ")
                                if (facility.isNotBlank()) {
                                    Text(facility, fontSize = 12.sp, color = PrimaryBlue, fontWeight = FontWeight.Medium)
                                }
                                if (tr.frequency.isNotBlank() || tr.nextTreatmentDate.isNotBlank()) {
                                    Text(
                                        text = listOfNotNull(
                                            tr.frequency.takeIf { it.isNotBlank() }?.let { "Frequency: $it" },
                                            tr.nextTreatmentDate.takeIf { it.isNotBlank() }?.let { "Next Date: $it" },
                                        ).joinToString(" · "),
                                        fontSize = 11.sp,
                                        color = TextSecondary,
                                    )
                                }
                                if (tr.instructions.isNotBlank()) {
                                    Text("Instructions: ${tr.instructions}", fontSize = 11.sp, color = TextPrimary)
                                }
                            }
                        }
                    }
                }
            }

            // CARD 5: Upcoming Appointments
            MedicalDetailCard(
                title = "Upcoming Appointments",
                subtitle = "Scheduled, next upcoming & missed visits",
                badge = "${data.appointments.size} Visits",
                badgeColor = PrimaryBlue,
                icon = { CalendarIcon(modifier = Modifier.size(18.dp), color = PrimaryBlue) },
            ) {
                if (data.appointments.isEmpty()) {
                    Text("No doctor or hospital appointments recorded.", fontSize = 12.sp, color = TextSecondary)
                } else {
                    data.appointments.forEach { appt ->
                        val bg = when {
                            appt.isNextUpcoming -> Color(0xFFEDF5FF)
                            appt.isMissed -> Color(0xFFFFF1F2)
                            else -> Color(0xFFF8FAFC)
                        }
                        val (chipBg, chipFg, chipLabel) = when {
                            appt.isNextUpcoming -> Triple(PrimaryBlue, Color.White, "NEXT UPCOMING")
                            appt.isMissed -> Triple(Color(0xFFFEE2E2), Color(0xFFDC2626), "MISSED")
                            appt.status.equals("COMPLETED", ignoreCase = true) -> Triple(Color(0xFFDCFCE7), PulseTeal, "COMPLETED")
                            else -> Triple(TagBackground, PrimaryBlue, appt.status)
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = bg,
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${appt.appointmentDate} ${appt.appointmentTime}".trim(),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                    )
                                    Surface(shape = CircleShape, color = chipBg) {
                                        Text(
                                            text = chipLabel,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = chipFg,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                                val hospDoc = listOfNotNull(
                                    appt.hospitalName.takeIf { it.isNotBlank() },
                                    appt.doctorName.takeIf { it.isNotBlank() }?.let { "Dr. $it" },
                                ).joinToString(" · ")
                                if (hospDoc.isNotBlank()) {
                                    Text(hospDoc, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                                }
                                if (appt.reason.isNotBlank()) {
                                    Text("Reason: ${appt.reason}", fontSize = 11.sp, color = TextSecondary)
                                }
                                if (appt.notes.isNotBlank()) {
                                    Text(appt.notes, fontSize = 11.sp, color = TextSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // CARD 6: Emergency Medical Profile
            val em = data.emergencyProfile
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFFFFF1F2),
                border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                shadowElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            WarningTriangleIcon(modifier = Modifier.size(20.dp), color = Color(0xFFDC2626))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Emergency Medical Profile",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF991B1B),
                            )
                        }
                        if (em.bloodGroup.isNotBlank()) {
                            Surface(shape = CircleShape, color = Color(0xFFDC2626)) {
                                Text(
                                    text = em.bloodGroup,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    InfoLine(
                        label = "Blood Group",
                        value = em.bloodGroup.ifBlank { "Not specified" },
                    )
                    InfoLine(
                        label = "Serious Allergies",
                        value = em.seriousAllergies.ifBlank { "None listed" },
                        highlightColor = Color(0xFFDC2626),
                    )
                    InfoLine(
                        label = "Critical Diseases",
                        value = em.criticalDiseases.ifBlank { "None marked critical" },
                    )
                    InfoLine(
                        label = "Emergency Medicines",
                        value = em.emergencyMedicines.ifBlank { "None specified" },
                    )
                    InfoLine(
                        label = "Emergency Care Instructions",
                        value = em.emergencyInstructions.ifBlank { "Contact emergency services if unresponsive." },
                    )

                    if (em.emergencyContacts.isNotEmpty()) {
                        HorizontalDivider(color = Color(0xFFFECACA))
                        Text(
                            text = "Quick Emergency Call",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF991B1B),
                        )
                        em.emergencyContacts.forEach { contact ->
                            EmergencyContactCallRow(contact = contact, onCall = ::dialPhone)
                        }
                    }
                }
            }

            // Bottom Actions: Back + Rescan QR
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text("Back to Dashboard", fontWeight = FontWeight.Bold, color = PrimaryBlue)
                }
                Button(
                    onClick = onRescanQr,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                ) {
                    QrScannerIcon(modifier = Modifier.size(16.dp), color = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Rescan QR", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun MedicalDetailCard(
    title: String,
    subtitle: String,
    badge: String,
    badgeColor: Color,
    icon: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardBorder),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    if (icon != null) {
                        Surface(
                            shape = CircleShape,
                            color = TagBackground,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) { icon() }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Column {
                        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Text(subtitle, fontSize = 11.sp, color = TextSecondary)
                    }
                }
                Surface(shape = CircleShape, color = badgeColor.copy(alpha = 0.12f)) {
                    Text(
                        text = badge,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            HorizontalDivider(color = OrbitLineColor)
            content()
        }
    }
}

@Composable
private fun InfoLine(
    label: String,
    value: String,
    highlightColor: Color = TextPrimary,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = highlightColor)
    }
}

@Composable
private fun TagChip(text: String) {
    Surface(shape = CircleShape, color = TagBackground) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = PrimaryBlue,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun EmergencyContactCallRow(
    contact: PatientMedicalEmergencyContact,
    onCall: (String) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, OrbitLineColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = contact.name + if (contact.isPrimary) " (Primary)" else "",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )
                Text(
                    text = "${contact.relation} · ${contact.phone}",
                    fontSize = 11.sp,
                    color = TextSecondary,
                )
            }
            if (contact.phone.isNotBlank()) {
                Surface(
                    shape = CircleShape,
                    color = PrimaryBlue,
                    onClick = { onCall(contact.phone) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PhoneIcon(modifier = Modifier.size(13.dp), color = Color.White)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Call", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}
