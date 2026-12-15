package com.example.simats.ui.user_profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simats.data.repository.MedicalQrCodec
import com.example.simats.data.repository.MedicalQrRepository
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.QrShareSaveHelper
import com.example.simats.data.repository.SessionManager
import com.example.simats.ui.components.QrCodePassIcon
import com.example.simats.ui.components.ShieldCheckIcon
import com.example.simats.ui.components.TopBackBar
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
import kotlinx.coroutines.launch

@Composable
fun PatientMedicalQrScreen(
    onNavigateBack: () -> Unit = {},
    onNavigateProfileMedicalRecords: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { MedicalQrRepository() }

    val session = remember { SessionManager.getInstance(context).getSession() }
    val profile by ProfileRepository.userProfileFlow.collectAsState()
    val qrStatus by MedicalQrRepository.patientQrStatusFlow.collectAsState()

    val isCaregiver = session.isCaregiver
    val patientEmail = session.userEmail.ifBlank { profile.email }
    val patientName = profile.fullName.ifBlank { session.userName }.ifBlank { "Registered Patient" }
    val patientCode = profile.patientCode.ifBlank { session.patientCode }.ifBlank {
        session.userId.toIntOrNull()?.let { "SF-${1000 + it}" } ?: "Patient Account"
    }

    var isLoading by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(patientEmail, isCaregiver) {
        if (!isCaregiver && patientEmail.isNotBlank()) {
            isLoading = true
            val res = repo.fetchPatientQrStatus(patientEmail, autoCreate = false)
            isLoading = false
            res.onFailure { errorMessage = it.localizedMessage }
        }
    }

    val consentEnabled = qrStatus?.consentEnabled ?: true
    val hasActiveToken = qrStatus?.hasActiveToken == true && !qrStatus?.qrPayload.isNullOrBlank()
    val qrPayload = qrStatus?.qrPayload.orEmpty()
    val qrBitmap = remember(qrPayload) {
        qrPayload.takeIf { it.isNotBlank() }?.let { MedicalQrCodec.generateQrBitmap(it, 700)?.asImageBitmap() }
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
            TopBackBar(onNavigateBack = onNavigateBack, showBell = false)

            Text(
                text = "MY MEDICAL QR CODE",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = TextTeal,
                letterSpacing = 0.7.sp,
            )
            Text(
                text = "My Medical QR Code",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
            )

            if (isCaregiver) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Patient Account Only",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFDC2626),
                        )
                        Text(
                            text = "Caregiver accounts cannot generate Medical QR codes. Use Patient Medical Scanner on your Caregiver Dashboard to scan an authorized patient's QR code.",
                            fontSize = 13.sp,
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = onNavigateBack,
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("Go Back")
                        }
                    }
                }
                return@Column
            }

            // Main Centered Medical QR Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                border = BorderStroke(1.dp, CardBorder),
                shadowElevation = 3.dp,
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val (badgeBg, badgeFg, badgeLabel) = when {
                        !consentEnabled -> Triple(Color(0xFFF1F5F9), TextSecondary, "Sharing Disabled")
                        hasActiveToken -> Triple(Color(0xFFDCFCE7), PulseTeal, "Active & Protected")
                        else -> Triple(Color(0xFFEDF5FF), PrimaryBlue, "Not Generated Yet")
                    }
                    Surface(shape = CircleShape, color = badgeBg) {
                        Text(
                            text = "QR Status: $badgeLabel",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }

                    if (isLoading) {
                        Box(
                            modifier = Modifier
                                .size(240.dp)
                                .background(Color(0xFFF8FAFC), RoundedCornerShape(20.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = PrimaryBlue)
                        }
                    } else if (consentEnabled && hasActiveToken && qrBitmap != null) {
                        Box(
                            modifier = Modifier
                                .background(Color.White, RoundedCornerShape(20.dp))
                                .border(2.dp, Color(0xFFCBD5E1), RoundedCornerShape(20.dp))
                                .padding(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                bitmap = qrBitmap,
                                contentDescription = "My Medical QR Code for $patientName",
                                modifier = Modifier.size(228.dp),
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFF8FAFC), RoundedCornerShape(20.dp))
                                .border(1.dp, OrbitLineColor, RoundedCornerShape(20.dp))
                                .padding(vertical = 36.dp, horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = TagBackground,
                                modifier = Modifier.size(64.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    QrCodePassIcon(modifier = Modifier.size(32.dp), color = PrimaryBlue)
                                }
                            }
                            Text(
                                text = "No Active QR Code",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = "Tap 'Generate My QR Code' below to create your secure medical access QR.",
                                fontSize = 12.sp,
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    // Patient Name & Patient ID
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = patientName,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Patient ID: $patientCode",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PrimaryBlue,
                        )
                        if (qrStatus?.expiresAt?.isNotBlank() == true && hasActiveToken) {
                            Text(
                                text = "Expires: ${qrStatus?.expiresAt}",
                                fontSize = 11.sp,
                                color = TextSecondary,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }

                    // Clear instructions matching specification
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFEDF5FF),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ShieldCheckIcon(modifier = Modifier.size(18.dp), color = PrimaryBlue)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Show this QR code to your authorized caregiver to access your medical profile.",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary,
                            )
                        }
                    }

                    statusMessage?.let { msg ->
                        Text(msg, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = PulseTeal, textAlign = TextAlign.Center)
                    }
                    errorMessage?.let { err ->
                        Text(err, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Color(0xFFDC2626), textAlign = TextAlign.Center)
                    }

                    // Primary Actions: Generate / Refresh QR Code
                    Button(
                        onClick = {
                            scope.launch {
                                isLoading = true
                                statusMessage = null
                                errorMessage = null
                                val res = repo.generatePatientQrToken(patientEmail)
                                isLoading = false
                                res.onSuccess {
                                    statusMessage = "Your unique Medical QR code is ready."
                                }.onFailure {
                                    errorMessage = it.localizedMessage
                                }
                            }
                        },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    ) {
                        QrCodePassIcon(modifier = Modifier.size(18.dp), color = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Generate My QR Code",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isLoading = true
                                    statusMessage = null
                                    errorMessage = null
                                    val res = repo.regeneratePatientQrToken(patientEmail)
                                    isLoading = false
                                    res.onSuccess {
                                        statusMessage = "QR code refreshed. Old QR codes are now invalid."
                                    }.onFailure {
                                        errorMessage = it.localizedMessage
                                    }
                                }
                            },
                            enabled = !isLoading,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("Refresh QR Code", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                        }

                        OutlinedButton(
                            onClick = {
                                if (!hasActiveToken) return@OutlinedButton
                                scope.launch {
                                    statusMessage = null
                                    errorMessage = null
                                    QrShareSaveHelper.shareQrImage(
                                        context = context,
                                        qrPayload = qrPayload,
                                        patientName = patientName,
                                        patientCode = patientCode,
                                    ).onFailure {
                                        errorMessage = it.localizedMessage
                                    }
                                }
                            },
                            enabled = !isLoading && hasActiveToken,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("Share QR Code", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (!hasActiveToken) return@OutlinedButton
                                scope.launch {
                                    statusMessage = null
                                    errorMessage = null
                                    QrShareSaveHelper.saveQrToDeviceGallery(
                                        context = context,
                                        qrPayload = qrPayload,
                                        patientName = patientName,
                                        patientCode = patientCode,
                                    ).onSuccess { path ->
                                        statusMessage = path
                                    }.onFailure {
                                        errorMessage = it.localizedMessage
                                    }
                                }
                            },
                            enabled = !isLoading && hasActiveToken,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("Save as Image", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PulseTeal)
                        }

                        OutlinedButton(
                            onClick = onNavigateProfileMedicalRecords,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("Medical Profile", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        }
                    }
                }
            }

            // Consent & Security Details Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                border = BorderStroke(1.dp, CardBorder),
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
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Allow Caregiver QR Access", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                            Text(
                                text = "Disable anytime to temporarily block all caregiver QR scans.",
                                fontSize = 11.sp,
                                color = TextSecondary,
                            )
                        }
                        Switch(
                            checked = consentEnabled,
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    isLoading = true
                                    statusMessage = null
                                    errorMessage = null
                                    val res = repo.setPatientQrConsent(patientEmail, enabled)
                                    isLoading = false
                                    res.onSuccess {
                                        statusMessage = if (enabled) "Caregiver QR sharing enabled." else "Caregiver QR sharing disabled."
                                    }.onFailure {
                                        errorMessage = it.localizedMessage
                                    }
                                }
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = PrimaryBlue),
                        )
                    }
                    HorizontalDivider(color = OrbitLineColor)
                    Text(
                        text = "Privacy guarantee: This QR encodes only a secure revocable access token linked to your Safe Fall ID ($patientCode). Medical history, medications, and emergency contacts remain encrypted on your account and are never embedded inside the QR image.",
                        fontSize = 11.sp,
                        color = TextSecondary,
                        lineHeight = 16.sp,
                    )
                }
            }
        }
    }
}
