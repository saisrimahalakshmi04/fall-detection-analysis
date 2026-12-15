package com.example.simats.ui.user_profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import com.example.simats.data.repository.QrShareSaveHelper
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simats.data.repository.MedicalQrCodec
import com.example.simats.data.repository.MedicalQrStatus
import com.example.simats.data.repository.PatientMedicalBundle
import com.example.simats.ui.components.QrCodePassIcon
import com.example.simats.ui.theme.CardBorder
import com.example.simats.ui.theme.OrbitLineColor
import com.example.simats.ui.theme.PrimaryBlue
import com.example.simats.ui.theme.PulseTeal
import com.example.simats.ui.theme.TagBackground
import com.example.simats.ui.theme.TextPrimary
import com.example.simats.ui.theme.TextSecondary

@Composable
fun PatientMedicalQrSection(
    patientName: String,
    patientCode: String,
    bloodGroup: String,
    qrStatus: MedicalQrStatus?,
    medicalBundle: PatientMedicalBundle?,
    isQrLoading: Boolean,
    qrMessage: String?,
    qrError: String?,
    onToggleConsent: (Boolean) -> Unit,
    onRegenerateQr: () -> Unit,
    onRevokeQr: () -> Unit,
    onAddCondition: (disease: String, date: String, severity: String, notes: String, isCritical: Boolean) -> Unit,
    onDeleteCondition: (id: String) -> Unit,
    onAddTreatment: (disease: String, type: String, hospital: String, doctor: String, freq: String, nextDate: String, instructions: String) -> Unit,
    onDeleteTreatment: (id: String) -> Unit,
    onAddAppointment: (date: String, time: String, hospital: String, doctor: String, reason: String, notes: String) -> Unit,
    onDeleteAppointment: (id: String) -> Unit,
) {
    var showRevokeConfirm by remember { mutableStateOf(false) }
    var showAddConditionDialog by remember { mutableStateOf(false) }
    var showAddTreatmentDialog by remember { mutableStateOf(false) }
    var showAddAppointmentDialog by remember { mutableStateOf(false) }
    var localShareSaveMsg by remember { mutableStateOf<String?>(null) }
    var localShareSaveErr by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val consentEnabled = qrStatus?.consentEnabled ?: true
    val hasActiveToken = qrStatus?.hasActiveToken == true && !qrStatus.qrPayload.isNullOrBlank()
    val qrBitmap = remember(qrStatus?.qrPayload) {
        qrStatus?.qrPayload?.takeIf { it.isNotBlank() }?.let { MedicalQrCodec.generateQrBitmap(it, 600)?.asImageBitmap() }
    }

    // 1. Unique Patient Medical QR Code Card (Patient Only)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardBorder),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = CircleShape,
                        color = TagBackground,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            QrCodePassIcon(modifier = Modifier.size(22.dp), color = PrimaryBlue)
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Patient Medical QR Code",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        Text(
                            text = if (patientCode.isNotBlank()) "Linked to $patientCode" else "Linked to your verified account",
                            fontSize = 11.sp,
                            color = TextSecondary,
                        )
                    }
                }

                val (badgeBg, badgeFg, badgeText) = when {
                    !consentEnabled -> Triple(Color(0xFFF1F5F9), TextSecondary, "Sharing Off")
                    hasActiveToken -> Triple(Color(0xFFDCFCE7), PulseTeal, "Active")
                    else -> Triple(Color(0xFFFEE2E2), Color(0xFFDC2626), "Revoked")
                }
                Surface(shape = CircleShape, color = badgeBg) {
                    Text(
                        text = badgeText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            // Consent toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF8FAFC), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Allow caregiver QR access",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                    )
                    Text(
                        text = "Only linked caregivers can scan & view your medical profile.",
                        fontSize = 11.sp,
                        color = TextSecondary,
                    )
                }
                Switch(
                    checked = consentEnabled,
                    onCheckedChange = onToggleConsent,
                    enabled = !isQrLoading,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = PrimaryBlue,
                    ),
                )
            }

            if (isQrLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = PrimaryBlue, modifier = Modifier.size(32.dp))
                }
            } else if (consentEnabled && hasActiveToken && qrBitmap != null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .background(Color.White, RoundedCornerShape(18.dp))
                            .border(1.5.dp, Color(0xFFCBD5E1), RoundedCornerShape(18.dp))
                            .padding(14.dp),
                    ) {
                        Image(
                            bitmap = qrBitmap,
                            contentDescription = "Patient Medical QR Code for $patientName",
                            modifier = Modifier.size(196.dp),
                        )
                    }
                    Text(
                        text = "Contains a secure, revocable identifier token only — no raw medical history is embedded in this QR image.",
                        fontSize = 11.sp,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                    )
                    if (qrStatus?.expiresAt?.isNotBlank() == true) {
                        Text(
                            text = "Valid until: ${qrStatus.expiresAt}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = PrimaryBlue,
                        )
                    }
                }
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFF8FAFC),
                ) {
                    Text(
                        text = if (!consentEnabled) {
                            "Medical QR sharing is disabled. Turn on 'Allow caregiver QR access' above or tap 'Generate New QR' when you want a caregiver to scan."
                        } else {
                            "Your previous Medical QR code was revoked. Tap 'Generate New QR' to issue a new unique QR code."
                        },
                        fontSize = 12.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            (qrMessage ?: localShareSaveMsg)?.let { msg ->
                Text(msg, fontSize = 12.sp, color = PulseTeal, fontWeight = FontWeight.Medium)
            }
            (qrError ?: localShareSaveErr)?.let { err ->
                Text(err, fontSize = 12.sp, color = Color(0xFFDC2626), fontWeight = FontWeight.Medium)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onRegenerateQr,
                    enabled = !isQrLoading,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                ) {
                    Text(
                        text = if (hasActiveToken) "Refresh QR Code" else "Generate My QR Code",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (hasActiveToken) {
                    OutlinedButton(
                        onClick = { showRevokeConfirm = true },
                        enabled = !isQrLoading,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                    ) {
                        Text(
                            text = "Revoke Access",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFDC2626),
                        )
                    }
                }
            }

            if (hasActiveToken && qrStatus?.qrPayload?.isNotBlank() == true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                localShareSaveErr = null
                                QrShareSaveHelper.shareQrImage(
                                    context = context,
                                    qrPayload = qrStatus.qrPayload,
                                    patientName = patientName,
                                    patientCode = patientCode,
                                ).onFailure { localShareSaveErr = it.localizedMessage }
                            }
                        },
                        enabled = !isQrLoading,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("Share QR Code", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                localShareSaveMsg = null
                                localShareSaveErr = null
                                QrShareSaveHelper.saveQrToDeviceGallery(
                                    context = context,
                                    qrPayload = qrStatus.qrPayload,
                                    patientName = patientName,
                                    patientCode = patientCode,
                                ).onSuccess { path ->
                                    localShareSaveMsg = path
                                }.onFailure { err ->
                                    localShareSaveErr = err.localizedMessage
                                }
                            }
                        },
                        enabled = !isQrLoading,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("Save as Image", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PulseTeal)
                    }
                }
            }

            // Recent QR access logs
            val logs = qrStatus?.accessLogs.orEmpty()
            if (logs.isNotEmpty()) {
                HorizontalDivider(color = OrbitLineColor)
                Text(
                    text = "Recent QR Access Audit Log",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )
                logs.take(4).forEach { log ->
                    val granted = log.accessStatus.equals("GRANTED", ignoreCase = true)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = log.caregiverName.ifBlank { log.caregiverEmail },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary,
                            )
                            Text(
                                text = "${log.reason} · ${log.accessedAt}",
                                fontSize = 10.sp,
                                color = TextSecondary,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (granted) Color(0xFFDCFCE7) else Color(0xFFFEE2E2),
                        ) {
                            Text(
                                text = if (granted) "GRANTED" else "DENIED",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (granted) PulseTeal else Color(0xFFDC2626),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    // 2. Structured Medical Records Management Card (Conditions, Treatments, Appointments)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardBorder),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Clinical Care Records",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                    Text(
                        text = "Shared securely when an authorized caregiver scans your QR.",
                        fontSize = 11.sp,
                        color = TextSecondary,
                    )
                }
                if (bloodGroup.isNotBlank()) {
                    Surface(shape = CircleShape, color = Color(0xFFFEE2E2)) {
                        Text(
                            text = "Blood: $bloodGroup",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFDC2626),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            HorizontalDivider(color = OrbitLineColor)

            // Conditions subsection
            SectionHeaderWithAdd(
                title = "Medical Conditions (${medicalBundle?.conditionsSection?.items?.size ?: 0})",
                onAdd = { showAddConditionDialog = true },
            )
            val condItems = medicalBundle?.conditionsSection?.items.orEmpty()
            if (condItems.isEmpty()) {
                Text("No structured conditions added yet.", fontSize = 12.sp, color = TextSecondary)
            } else {
                condItems.forEach { item ->
                    RecordEntryRow(
                        title = item.diseaseName,
                        subtitle = listOfNotNull(
                            item.severity.takeIf { it.isNotBlank() },
                            item.diagnosisDate.takeIf { it.isNotBlank() }?.let { "Diagnosed: $it" },
                            if (item.isCritical) "CRITICAL" else null,
                        ).joinToString(" · "),
                        detail = item.notes,
                        onDelete = { onDeleteCondition(item.id) },
                    )
                }
            }

            HorizontalDivider(color = OrbitLineColor)

            // Regular Treatments subsection
            SectionHeaderWithAdd(
                title = "Regular Treatments (${medicalBundle?.treatmentDetails?.size ?: 0})",
                onAdd = { showAddTreatmentDialog = true },
            )
            val treatItems = medicalBundle?.treatmentDetails.orEmpty()
            if (treatItems.isEmpty()) {
                Text("No ongoing treatments added yet.", fontSize = 12.sp, color = TextSecondary)
            } else {
                treatItems.forEach { item ->
                    RecordEntryRow(
                        title = "${item.treatmentType} (${item.diseaseName})",
                        subtitle = listOfNotNull(
                            item.hospitalName.takeIf { it.isNotBlank() },
                            item.doctorName.takeIf { it.isNotBlank() }?.let { "Dr. $it" },
                            item.frequency.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        detail = listOfNotNull(
                            item.nextTreatmentDate.takeIf { it.isNotBlank() }?.let { "Next: $it" },
                            item.instructions.takeIf { it.isNotBlank() },
                        ).joinToString(" — "),
                        onDelete = { onDeleteTreatment(item.id) },
                    )
                }
            }

            HorizontalDivider(color = OrbitLineColor)

            // Appointments subsection
            SectionHeaderWithAdd(
                title = "Doctor Appointments (${medicalBundle?.appointments?.size ?: 0})",
                onAdd = { showAddAppointmentDialog = true },
            )
            val apptItems = medicalBundle?.appointments.orEmpty()
            if (apptItems.isEmpty()) {
                Text("No appointments recorded yet.", fontSize = 12.sp, color = TextSecondary)
            } else {
                apptItems.forEach { item ->
                    RecordEntryRow(
                        title = "${item.appointmentDate} ${item.appointmentTime} · ${item.doctorName.ifBlank { "Doctor" }}",
                        subtitle = listOfNotNull(
                            item.hospitalName.takeIf { it.isNotBlank() },
                            item.status,
                            if (item.isNextUpcoming) "NEXT" else null,
                        ).joinToString(" · "),
                        detail = item.reason,
                        onDelete = { onDeleteAppointment(item.id) },
                    )
                }
            }
        }
    }

    if (showRevokeConfirm) {
        AlertDialog(
            onDismissRequest = { showRevokeConfirm = false },
            title = { Text("Revoke Medical QR Code?", fontWeight = FontWeight.Bold, color = TextPrimary) },
            text = {
                Text(
                    "Any printed or saved copy of your current Medical QR code will stop working immediately until you generate a new one.",
                    fontSize = 13.sp,
                    color = TextSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRevokeConfirm = false
                        onRevokeQr()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                ) {
                    Text("Revoke Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRevokeConfirm = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
        )
    }

    if (showAddConditionDialog) {
        var disease by remember { mutableStateOf("") }
        var diagDate by remember { mutableStateOf("") }
        var severity by remember { mutableStateOf("Moderate") }
        var notes by remember { mutableStateOf("") }
        var isCritical by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAddConditionDialog = false },
            title = { Text("Add Medical Condition", fontWeight = FontWeight.Bold, color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = disease, onValueChange = { disease = it }, label = { Text("Disease / Condition Name*") }, singleLine = true, textStyle = TextStyle(color = TextPrimary), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = diagDate, onValueChange = { diagDate = it }, label = { Text("Diagnosis Date (e.g. 2021-04)") }, singleLine = true, textStyle = TextStyle(color = TextPrimary), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = severity, onValueChange = { severity = it }, label = { Text("Severity (Mild / Moderate / Severe)") }, singleLine = true, textStyle = TextStyle(color = TextPrimary), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Precautions / Notes") }, textStyle = TextStyle(color = TextPrimary), modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { isCritical = !isCritical }) {
                        Checkbox(checked = isCritical, onCheckedChange = { isCritical = it })
                        Text("Highlight in Emergency Medical Profile", fontSize = 12.sp, color = TextPrimary)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (disease.isNotBlank()) {
                            onAddCondition(disease, diagDate, severity, notes, isCritical)
                            showAddConditionDialog = false
                        }
                    },
                    enabled = disease.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                ) { Text("Save Condition") }
            },
            dismissButton = { TextButton(onClick = { showAddConditionDialog = false }) { Text("Cancel") } },
        )
    }

    if (showAddTreatmentDialog) {
        var disease by remember { mutableStateOf("") }
        var treatmentType by remember { mutableStateOf("") }
        var hospital by remember { mutableStateOf("") }
        var doctor by remember { mutableStateOf("") }
        var frequency by remember { mutableStateOf("") }
        var nextDate by remember { mutableStateOf("") }
        var instructions by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddTreatmentDialog = false },
            title = { Text("Add Regular Treatment", fontWeight = FontWeight.Bold, color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = disease, onValueChange = { disease = it }, label = { Text("Condition Treated*") }, singleLine = true, textStyle = TextStyle(color = TextPrimary), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = treatmentType, onValueChange = { treatmentType = it }, label = { Text("Treatment Type* (e.g. Physiotherapy)") }, singleLine = true, textStyle = TextStyle(color = TextPrimary), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = hospital, onValueChange = { hospital = it }, label = { Text("Hospital / Clinic") }, singleLine = true, textStyle = TextStyle(color = TextPrimary), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = doctor, onValueChange = { doctor = it }, label = { Text("Treating Doctor") }, singleLine = true, textStyle = TextStyle(color = TextPrimary), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = frequency, onValueChange = { frequency = it }, label = { Text("Frequency (e.g. Weekly)") }, singleLine = true, textStyle = TextStyle(color = TextPrimary), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = nextDate, onValueChange = { nextDate = it }, label = { Text("Next Treatment Date (YYYY-MM-DD)") }, singleLine = true, textStyle = TextStyle(color = TextPrimary), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = instructions, onValueChange = { instructions = it }, label = { Text("Treatment Instructions") }, textStyle = TextStyle(color = TextPrimary), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (disease.isNotBlank() && treatmentType.isNotBlank()) {
                            onAddTreatment(disease, treatmentType, hospital, doctor, frequency, nextDate, instructions)
                            showAddTreatmentDialog = false
                        }
                    },
                    enabled = disease.isNotBlank() && treatmentType.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                ) { Text("Save Treatment") }
            },
            dismissButton = { TextButton(onClick = { showAddTreatmentDialog = false }) { Text("Cancel") } },
        )
    }

    if (showAddAppointmentDialog) {
        var date by remember { mutableStateOf("") }
        var time by remember { mutableStateOf("") }
        var hospital by remember { mutableStateOf("") }
        var doctor by remember { mutableStateOf("") }
        var reason by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddAppointmentDialog = false },
            title = { Text("Add Doctor Appointment", fontWeight = FontWeight.Bold, color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM-DD)*") }, singleLine = true, textStyle = TextStyle(color = TextPrimary), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("Time (e.g. 10:30 AM)") }, singleLine = true, textStyle = TextStyle(color = TextPrimary), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = hospital, onValueChange = { hospital = it }, label = { Text("Hospital / Clinic") }, singleLine = true, textStyle = TextStyle(color = TextPrimary), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = doctor, onValueChange = { doctor = it }, label = { Text("Doctor Name") }, singleLine = true, textStyle = TextStyle(color = TextPrimary), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason for Visit") }, singleLine = true, textStyle = TextStyle(color = TextPrimary), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, textStyle = TextStyle(color = TextPrimary), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (date.isNotBlank()) {
                            onAddAppointment(date, time, hospital, doctor, reason, notes)
                            showAddAppointmentDialog = false
                        }
                    },
                    enabled = date.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                ) { Text("Save Appointment") }
            },
            dismissButton = { TextButton(onClick = { showAddAppointmentDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SectionHeaderWithAdd(title: String, onAdd: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        Text(
            text = "+ Add",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = PrimaryBlue,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { onAdd() }
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun RecordEntryRow(
    title: String,
    subtitle: String,
    detail: String,
    onDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF8FAFC),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, fontSize = 11.sp, color = PrimaryBlue, fontWeight = FontWeight.Medium)
                }
                if (detail.isNotBlank()) {
                    Text(detail, fontSize = 11.sp, color = TextSecondary)
                }
            }
            Text(
                text = "Remove",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFDC2626),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onDelete() }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}
