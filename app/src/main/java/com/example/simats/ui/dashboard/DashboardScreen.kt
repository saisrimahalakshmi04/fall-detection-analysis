package com.example.simats.ui.dashboard

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.style.TextOverflow
import com.example.simats.ui.components.ClinicalBottomNavBar
import com.example.simats.ui.components.SafeFallLogo
import com.example.simats.ui.theme.CardBorder
import com.example.simats.ui.theme.HeroNavyEnd
import com.example.simats.ui.theme.HeroNavyStart
import com.example.simats.ui.theme.SuccessBg
import com.example.simats.ui.theme.TagBackground
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.simats.data.repository.HealthSummary
import com.example.simats.data.repository.LocationHelper
import com.example.simats.data.repository.MedicalQrCodec
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.SessionManager
import com.example.simats.ui.components.QrCodePassIcon
import com.example.simats.ui.components.BarChartIcon
import com.example.simats.ui.components.BellIcon
import com.example.simats.ui.components.ClockHistoryIcon
import com.example.simats.ui.components.DiamondHeartIcon
import com.example.simats.ui.components.EcgPulseIcon
import com.example.simats.ui.components.HomeIcon
import com.example.simats.ui.components.LocationPinIcon
import com.example.simats.ui.components.PeopleCareIcon
import com.example.simats.ui.components.PillIcon
import com.example.simats.ui.components.SirenAlertIcon
import com.example.simats.ui.components.UserCircleIcon
import com.example.simats.ui.components.VideoCameraIcon
import com.example.simats.ui.theme.BackgroundEnd
import com.example.simats.ui.theme.BackgroundMiddle
import com.example.simats.ui.theme.BackgroundStart
import com.example.simats.ui.theme.FallTheme
import com.example.simats.ui.theme.PrimaryBlue
import com.example.simats.ui.theme.PulseTeal
import com.example.simats.ui.theme.TextPrimary
import com.example.simats.ui.theme.TextSecondary
import com.example.simats.ui.theme.TextTeal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel = remember { DashboardViewModel() },
    onNavigateLiveMonitor: () -> Unit = {},
    onNavigateProfile: () -> Unit = {},
    onNavigateHistory: () -> Unit = {},
    onNavigateReports: () -> Unit = {},
    onNavigateAlerts: () -> Unit = {},
    onNavigateMedication: () -> Unit = {},
    onNavigateContacts: () -> Unit = {},
    onNavigateSosConfirmation: () -> Unit = {},
    onNavigateSafeZone: () -> Unit = {},
    onNavigateHealth: () -> Unit = onNavigateReports,
    onNavigateFallVideos: () -> Unit = onNavigateHistory,
    onNavigateMedicalQr: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val summary = uiState.healthSummary
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.refreshData()
    }

    val dynamicDate = remember {
        try {
            val pattern = "EEEE, d MMMM".replace("j", "h").replace("J", "H")
            SimpleDateFormat(pattern, Locale.ENGLISH).format(Date()).uppercase()
        } catch (_: Exception) {
            "TODAY"
        }
    }

    // Dialog state
    var showSafetyDialog by remember { mutableStateOf(false) }
    var showHeartRateDialog by remember { mutableStateOf(false) }
    var showBloodOxygenDialog by remember { mutableStateOf(false) }
    var showSosConfirmDialog by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { _ ->
        showSosConfirmDialog = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        BackgroundStart,
                        BackgroundMiddle,
                        BackgroundEnd,
                    ),
                ),
            )
            .systemBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 82.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header Bar with Official Safe Fall Logo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                ) {
                    SafeFallLogo(
                        size = 44.dp,
                        cornerRadius = 12.dp,
                        elevation = 3.dp,
                        innerPadding = 2.dp,
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = dynamicDate,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextTeal,
                            letterSpacing = 0.6.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Hello, ${summary.userName.ifBlank { "User" }}",
                            fontSize = 25.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }

                // Quick Medical QR & Notification Bell
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        border = BorderStroke(1.dp, CardBorder),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { onNavigateMedicalQr() },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            QrCodePassIcon(
                                modifier = Modifier.size(19.dp),
                                color = PrimaryBlue,
                            )
                        }
                    }

                    // Notification Bell with dynamic unread count badge
                    Box {
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            border = BorderStroke(1.dp, CardBorder),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable { onNavigateAlerts() },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                BellIcon(
                                    modifier = Modifier.size(18.dp),
                                    color = PrimaryBlue,
                                )
                            }
                        }

                        if (summary.unreadNotificationsCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(16.dp)
                                    .background(Color(0xFFDC2626), CircleShape)
                                    .border(1.5.dp, Color.White, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${summary.unreadNotificationsCount}",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.errorMessage != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.clearErrorMessage() },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEF3C7),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = uiState.errorMessage ?: "",
                            fontSize = 11.sp,
                            color = Color(0xFF92400E),
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "✕",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFB45309),
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }

            // Dark Navy Safety Hero Card (Editable on tap or badge click)
            SafetyHeroCard(
                summary = summary,
                onEditClick = { showSafetyDialog = true },
            )

            // My Medical QR Code Section (Patient Only — Immediately visible above the fold)
            val qrStatus = uiState.medicalQrStatus
            val currentProfile by ProfileRepository.userProfileFlow.collectAsState()
            val session = remember { SessionManager.getInstance(context).getSession() }
            val qrPatientName = currentProfile.fullName.ifBlank { session.userName }.ifBlank { "Patient" }
            val qrPatientCode = currentProfile.patientCode.ifBlank { session.patientCode }.ifBlank {
                session.userId.toIntOrNull()?.let { "SF-${1000 + it}" } ?: "Patient Account"
            }
            val qrConsentEnabled = qrStatus?.consentEnabled ?: true
            val qrActive = qrStatus?.hasActiveToken == true && !qrStatus.qrPayload.isNullOrBlank()
            val qrBitmap = remember(qrStatus?.qrPayload) {
                qrStatus?.qrPayload?.takeIf { it.isNotBlank() }?.let {
                    MedicalQrCodec.generateQrBitmap(it, 600)?.asImageBitmap()
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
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
                                    text = "My Medical QR Code",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = "Show to your caregiver to scan",
                                    fontSize = 11.sp,
                                    color = TextSecondary,
                                )
                            }
                        }

                        val (qBg, qFg, qLabel) = when {
                            !qrConsentEnabled -> Triple(Color(0xFFF1F5F9), TextSecondary, "Sharing Off")
                            qrActive -> Triple(Color(0xFFDCFCE7), PulseTeal, "Active")
                            else -> Triple(Color(0xFFEDF5FF), PrimaryBlue, "Not Generated")
                        }
                        Surface(shape = CircleShape, color = qBg) {
                            Text(
                                text = qLabel,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = qFg,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    if (uiState.isQrLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = PrimaryBlue, modifier = Modifier.size(30.dp))
                        }
                    } else if (qrConsentEnabled && qrActive && qrBitmap != null) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onNavigateMedicalQr() }
                                    .background(Color.White, RoundedCornerShape(16.dp))
                                    .border(1.5.dp, Color(0xFFCBD5E1), RoundedCornerShape(16.dp))
                                    .padding(12.dp),
                            ) {
                                Image(
                                    bitmap = qrBitmap,
                                    contentDescription = "Medical QR Code for $qrPatientName",
                                    modifier = Modifier.size(180.dp),
                                )
                            }
                            Text(
                                text = qrPatientName,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = "Patient ID: $qrPatientCode · Status: Active",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PrimaryBlue,
                            )
                            Text(
                                text = "Show this QR code to your authorized caregiver to access your medical profile.",
                                fontSize = 11.sp,
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }

                        uiState.qrFeedbackMessage?.let { msg ->
                            Text(msg, fontSize = 11.sp, color = PulseTeal, fontWeight = FontWeight.Medium)
                        }
                        uiState.qrErrorMessage?.let { err ->
                            Text(err, fontSize = 11.sp, color = Color(0xFFDC2626), fontWeight = FontWeight.Medium)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.refreshPatientQrCode() },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("Refresh QR Code", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                            }
                            OutlinedButton(
                                onClick = { viewModel.sharePatientQrCode(context) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("Share QR Code", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.savePatientQrImage(context) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("Save QR Image", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PulseTeal)
                            }
                            Button(
                                onClick = onNavigateMedicalQr,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            ) {
                                Text("Open QR Screen", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Text(
                            text = "Generate your unique medical QR code so linked caregivers can instantly view your conditions, medications, treatments, appointments, and emergency profile.",
                            fontSize = 12.sp,
                            color = TextSecondary,
                            lineHeight = 17.sp,
                        )
                        uiState.qrErrorMessage?.let { err ->
                            Text(err, fontSize = 11.sp, color = Color(0xFFDC2626), fontWeight = FontWeight.Medium)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { viewModel.generatePatientQrCode() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            ) {
                                QrCodePassIcon(modifier = Modifier.size(16.dp), color = Color.White)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Generate My QR Code", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onNavigateMedicalQr,
                                modifier = Modifier.height(46.dp),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text("Open", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                            }
                        }
                    }
                }
            }

            // Vitals Stats Row (Heart Rate & Blood Oxygen)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Heart Rate Card (Clickable to Edit)
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { showHeartRateDialog = true },
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardBorder),
                    shadowElevation = 2.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Heart rate",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextSecondary,
                            )
                            Surface(
                                shape = CircleShape,
                                color = SuccessBg,
                                modifier = Modifier.size(28.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    EcgPulseIcon(
                                        modifier = Modifier.size(15.dp),
                                        color = PulseTeal,
                                    )
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.Bottom) {
                            val hrBlank = summary.heartRate.isBlank()
                            Text(
                                text = if (hrBlank) "Unavailable" else summary.heartRate,
                                fontSize = if (hrBlank) 18.sp else 26.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (hrBlank) TextSecondary else TextPrimary,
                            )
                            if (!hrBlank) {
                                Text(
                                    text = " ${summary.heartRateUnit}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(bottom = 3.dp),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = summary.heartRateStatus,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextTeal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Text(
                                text = "✎",
                                fontSize = 11.sp,
                                color = TextSecondary,
                            )
                        }
                    }
                }

                // Blood Oxygen Card (Clickable to Edit)
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { showBloodOxygenDialog = true },
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardBorder),
                    shadowElevation = 2.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Blood oxygen",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextSecondary,
                            )
                            Surface(
                                shape = CircleShape,
                                color = TagBackground,
                                modifier = Modifier.size(28.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    DiamondHeartIcon(
                                        modifier = Modifier.size(15.dp),
                                        color = PrimaryBlue,
                                    )
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.Bottom) {
                            val spo2Blank = summary.bloodOxygen.isBlank()
                            Text(
                                text = if (spo2Blank) "Unavailable" else summary.bloodOxygen,
                                fontSize = if (spo2Blank) 18.sp else 26.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (spo2Blank) TextSecondary else TextPrimary,
                            )
                            if (!spo2Blank) {
                                Text(
                                    text = " ${summary.bloodOxygenUnit}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(bottom = 3.dp),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = summary.bloodOxygenStatus,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Text(
                                text = "✎",
                                fontSize = 11.sp,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }

            // Your Care Hub Section
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Your care hub",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Care Hub Item 1: Health Readings
                    CareHubCard(
                        title = "Health",
                        subtitle = if (summary.bpFormatted != "Unavailable") summary.bpFormatted else "SpO₂ · BP · HR",
                        icon = { EcgPulseIcon(modifier = Modifier.size(20.dp), color = PrimaryBlue) },
                        onClick = onNavigateHealth,
                        modifier = Modifier.weight(1f),
                    )

                    // Care Hub Item 2: Fall Videos
                    CareHubCard(
                        title = "Fall videos",
                        subtitle = "Recordings",
                        icon = { VideoCameraIcon(modifier = Modifier.size(20.dp), color = PrimaryBlue) },
                        onClick = onNavigateFallVideos,
                        modifier = Modifier.weight(1f),
                    )

                    // Care Hub Item 3: Reports
                    CareHubCard(
                        title = "Reports",
                        subtitle = "PDF Export",
                        icon = { BarChartIcon(modifier = Modifier.size(20.dp), color = PrimaryBlue) },
                        onClick = onNavigateReports,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Safe Zone Monitoring Feature Card
            val safeZoneState by com.example.simats.data.safezone.SafeZoneRepository.dashboardStateFlow.collectAsState()
            val safeZoneStatus by com.example.simats.data.safezone.SafeZoneRepository.statusFlow.collectAsState()
            val safeZoneConfig by com.example.simats.data.safezone.SafeZoneRepository.configFlow.collectAsState()

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onNavigateSafeZone() },
                shape = RoundedCornerShape(16.dp),
                color = when (safeZoneStatus) {
                    com.example.simats.data.safezone.SafeZoneStatus.OUTSIDE_SAFE_ZONE -> Color(0xFFFEF2F2)
                    com.example.simats.data.safezone.SafeZoneStatus.SAFE -> Color(0xFFF0FDF4)
                    else -> Color.White
                },
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    when (safeZoneStatus) {
                        com.example.simats.data.safezone.SafeZoneStatus.OUTSIDE_SAFE_ZONE -> Color(0xFFFECACA)
                        com.example.simats.data.safezone.SafeZoneStatus.SAFE -> Color(0xFFBBF7D0)
                        else -> Color(0xFFE2E8F0)
                    },
                ),
                shadowElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = when (safeZoneStatus) {
                                com.example.simats.data.safezone.SafeZoneStatus.OUTSIDE_SAFE_ZONE -> Color(0xFFDC2626)
                                com.example.simats.data.safezone.SafeZoneStatus.SAFE -> Color(0xFF16A34A)
                                else -> Color(0xFFE0F2FE)
                            },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (safeZoneStatus == com.example.simats.data.safezone.SafeZoneStatus.OUTSIDE_SAFE_ZONE) {
                                    SirenAlertIcon(modifier = Modifier.size(20.dp), color = Color.White)
                                } else {
                                    LocationPinIcon(
                                        modifier = Modifier.size(20.dp),
                                        color = if (safeZoneStatus == com.example.simats.data.safezone.SafeZoneStatus.SAFE) Color.White else PrimaryBlue,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Safe Zone Monitoring",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = when (safeZoneStatus) {
                                        com.example.simats.data.safezone.SafeZoneStatus.SAFE -> Color(0xFFDCFCE7)
                                        com.example.simats.data.safezone.SafeZoneStatus.OUTSIDE_SAFE_ZONE -> Color(0xFFFEE2E2)
                                        else -> Color(0xFFF1F5F9)
                                    },
                                ) {
                                    Text(
                                        text = when (safeZoneStatus) {
                                            com.example.simats.data.safezone.SafeZoneStatus.SAFE -> "SAFE"
                                            com.example.simats.data.safezone.SafeZoneStatus.OUTSIDE_SAFE_ZONE -> "OUTSIDE"
                                            com.example.simats.data.safezone.SafeZoneStatus.DISABLED -> "OFF"
                                            com.example.simats.data.safezone.SafeZoneStatus.UNCONFIGURED -> "SET UP"
                                        },
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = when (safeZoneStatus) {
                                            com.example.simats.data.safezone.SafeZoneStatus.SAFE -> Color(0xFF16A34A)
                                            com.example.simats.data.safezone.SafeZoneStatus.OUTSIDE_SAFE_ZONE -> Color(0xFFDC2626)
                                            else -> TextSecondary
                                        },
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(
                                text = when (safeZoneStatus) {
                                    com.example.simats.data.safezone.SafeZoneStatus.SAFE ->
                                        "Inside ${safeZoneConfig?.name ?: "Safe Zone"} (${safeZoneState.distanceFromCenterMeters.toInt()}m from center)"
                                    com.example.simats.data.safezone.SafeZoneStatus.OUTSIDE_SAFE_ZONE ->
                                        "Warning! Outside zone (${safeZoneState.distanceFromBoundaryMeters.toInt()}m outside)"
                                    com.example.simats.data.safezone.SafeZoneStatus.DISABLED ->
                                        "Monitoring paused · Tap to manage"
                                    com.example.simats.data.safezone.SafeZoneStatus.UNCONFIGURED ->
                                        "Define your safe boundary & alerts"
                                },
                                fontSize = 12.sp,
                                color = if (safeZoneStatus == com.example.simats.data.safezone.SafeZoneStatus.OUTSIDE_SAFE_ZONE) Color(0xFFDC2626) else TextSecondary,
                            )
                        }
                    }

                    Text(
                        text = "Open ›",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue,
                    )
                }
            }

            // Next Medication Alert Card (Clickable to manage + Quick Toggle Taken)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onNavigateMedication() },
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                border = BorderStroke(1.dp, CardBorder),
                shadowElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (summary.medicationIsTaken) Color(0xFFE0E7FF) else Color(0xFFDCFCE7),
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                PillIcon(
                                    modifier = Modifier.size(20.dp),
                                    color = if (summary.medicationIsTaken) PrimaryBlue else PulseTeal,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = summary.medicationTitle,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = summary.medicationSubtitle,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                color = TextSecondary,
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = summary.medicationTime,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (summary.medicationIsTaken) TextSecondary else PulseTeal,
                        )

                        // Quick action: Mark as taken
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (summary.medicationIsTaken) Color(0xFFDCFCE7) else Color(0xFFF1F5F9),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.toggleMedicationTaken() },
                        ) {
                            Text(
                                text = if (summary.medicationIsTaken) "✓ Taken" else "Take",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (summary.medicationIsTaken) PulseTeal else PrimaryBlue,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }

            // SOS Emergency Action Button & Emergency Contacts Shortcut
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val sosDisabled = uiState.isSendingSos || uiState.sosCooldownSeconds > 0
                Button(
                    onClick = {
                        if (!LocationHelper.hasLocationPermission(context)) {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        } else {
                            showSosConfirmDialog = true
                        }
                    },
                    enabled = !sosDisabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    shape = RoundedCornerShape(29.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFDC2626),
                        disabledContainerColor = Color(0xFFFCA5A5),
                    ),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 4.dp,
                    ),
                ) {
                    if (uiState.isSendingSos) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Sending SOS Alert...",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            SirenAlertIcon(
                                modifier = Modifier.size(22.dp),
                                color = Color.White,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (uiState.sosCooldownSeconds > 0) {
                                    "SOS Cooldown (${uiState.sosCooldownSeconds}s)"
                                } else {
                                    "SOS EMERGENCY"
                                },
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp,
                                color = Color.White,
                            )
                        }
                    }
                }

                // Emergency Contacts Shortcut Card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onNavigateContacts() },
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardBorder),
                    shadowElevation = 2.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFFEE2E2),
                                modifier = Modifier.size(36.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    PeopleCareIcon(
                                        modifier = Modifier.size(18.dp),
                                        color = Color(0xFFDC2626),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Emergency Contacts",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = if (uiState.emergencyContactsCount == 0) {
                                        "No contacts saved · Tap to add"
                                    } else if (uiState.emergencyContactsCount == 1) {
                                        "1 emergency contact saved"
                                    } else {
                                        "${uiState.emergencyContactsCount} emergency contacts saved"
                                    },
                                    fontSize = 11.sp,
                                    color = if (uiState.emergencyContactsCount == 0) Color(0xFFDC2626) else TextSecondary,
                                )
                            }
                        }

                        Text(
                            text = "Manage ›",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryBlue,
                        )
                    }
                }
            }

            // Primary Button: Open Live Monitoring
            Button(
                onClick = onNavigateLiveMonitor,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryBlue,
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 2.dp,
                ),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    VideoCameraIcon(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Open live monitoring",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }
            }
        }

        // Bottom Navigation Bar (Patient 5 tabs: Home, Health, Medications, Notifications, Profile)
        ClinicalBottomNavBar(
            selectedTab = DashboardTab.HOME,
            onTabSelected = { tab ->
                viewModel.onTabSelected(tab)
                when (tab) {
                    DashboardTab.HOME -> Unit
                    DashboardTab.HEALTH, DashboardTab.REPORTS, DashboardTab.HISTORY -> onNavigateHealth()
                    DashboardTab.MEDICATIONS -> onNavigateMedication()
                    DashboardTab.NOTIFICATIONS, DashboardTab.ALERTS -> onNavigateAlerts()
                    DashboardTab.PROFILE -> onNavigateProfile()
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    // --- DIALOGS FOR DASHBOARD EDITING ---

    if (showSafetyDialog) {
        EditSafetyStatusDialog(
            currentStatus = summary.safetyStatus,
            currentHeadline = summary.safetyHeadline,
            currentSubtext = summary.safetySubtext,
            isMonitoringActive = summary.isMonitoringActive,
            onDismiss = { showSafetyDialog = false },
            onSave = { status, headline, subtext, active ->
                viewModel.updateSafetyStatus(status, headline, subtext, active)
                showSafetyDialog = false
            },
        )
    }

    if (showHeartRateDialog) {
        EditHeartRateDialog(
            currentBpm = summary.heartRate,
            currentStatus = summary.heartRateStatus,
            onDismiss = { showHeartRateDialog = false },
            onSave = { bpm, status ->
                viewModel.updateHeartRate(bpm, status)
                showHeartRateDialog = false
            },
        )
    }

    if (showBloodOxygenDialog) {
        EditBloodOxygenDialog(
            currentSpO2 = summary.bloodOxygen,
            currentStatus = summary.bloodOxygenStatus,
            onDismiss = { showBloodOxygenDialog = false },
            onSave = { spO2, status ->
                viewModel.updateBloodOxygen(spO2, status)
                showBloodOxygenDialog = false
            },
        )
    }

    // SOS Confirmation Dialog
    if (showSosConfirmDialog) {
        val hasLoc = LocationHelper.hasLocationPermission(context)
        AlertDialog(
            onDismissRequest = { showSosConfirmDialog = false },
            containerColor = Color.White,
            title = {
                Text(
                    text = "SOS Emergency Alert",
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFDC2626),
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Are you sure you want to send an emergency alert?",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                    )
                    Text(
                        text = if (uiState.emergencyContactsCount > 0) {
                            "This will alert ${uiState.emergencyContactsCount} saved emergency contact(s) with your name, current time${if (hasLoc) ", and GPS location" else " (location permission not granted)"}."
                        } else {
                            "You currently have no emergency contacts saved. Add a contact first to send an alert."
                        },
                        fontSize = 12.sp,
                        color = TextSecondary,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSosConfirmDialog = false
                        viewModel.sendSosEmergency(context)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Text(text = "Send SOS", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSosConfirmDialog = false }) {
                    Text(text = "Cancel", color = TextSecondary, fontWeight = FontWeight.Medium)
                }
            },
        )
    }

    // Honest SOS Delivery Result Dialog (Never Fakes Success!)
    val sosResult = uiState.lastSosResult
    if (sosResult != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissSosResult() },
            containerColor = Color.White,
            title = {
                Text(
                    text = when {
                        sosResult.success && sosResult.deliveryStatus == "DELIVERED" -> "Emergency Alert Sent"
                        sosResult.success && sosResult.deliveryStatus == "PARTIAL" -> "Alert Partially Sent"
                        else -> "Alert Could Not Be Sent"
                    },
                    fontWeight = FontWeight.Bold,
                    color = if (sosResult.success) PulseTeal else Color(0xFFDC2626),
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = sosResult.message,
                        fontSize = 13.sp,
                        color = TextPrimary,
                    )
                    if (sosResult.timestamp.isNotBlank()) {
                        Text(
                            text = "Time: ${sosResult.timestamp}",
                            fontSize = 11.sp,
                            color = TextSecondary,
                        )
                    }
                    if (sosResult.locationText.isNotBlank()) {
                        Text(
                            text = sosResult.locationText,
                            fontSize = 11.sp,
                            color = PrimaryBlue,
                        )
                    }
                }
            },
            confirmButton = {
                if (sosResult.deliveryStatus == "NO_CONTACTS") {
                    Button(
                        onClick = {
                            viewModel.dismissSosResult()
                            onNavigateContacts()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    ) {
                        Text(text = "Add Contacts", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                } else if (!sosResult.success && !uiState.primaryContactPhone.isNullOrBlank()) {
                    Button(
                        onClick = {
                            val phone = uiState.primaryContactPhone
                            viewModel.dismissSosResult()
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    ) {
                        Text(text = "Call Contact", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                } else {
                    TextButton(
                        onClick = {
                            viewModel.dismissSosResult()
                            onNavigateSosConfirmation()
                        },
                    ) {
                        Text(text = "View SOS Status", color = PrimaryBlue, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                if (!sosResult.success && sosResult.deliveryStatus != "NO_CONTACTS") {
                    TextButton(
                        onClick = {
                            viewModel.dismissSosResult()
                            onNavigateSosConfirmation()
                        },
                    ) {
                        Text(text = "View SOS Status", color = PrimaryBlue, fontWeight = FontWeight.Bold)
                    }
                } else {
                    TextButton(onClick = { viewModel.dismissSosResult() }) {
                        Text(text = "Close", color = TextSecondary)
                    }
                }
            },
        )
    }
}

@Composable
private fun SafetyHeroCard(
    summary: HealthSummary,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillBg = when (summary.safetyStatus.lowercase()) {
        "warning" -> Color(0xFFFEF3C7)
        "emergency" -> Color(0xFFFEE2E2)
        else -> Color(0xFFDCFCE7)
    }
    val pillText = when (summary.safetyStatus.lowercase()) {
        "warning" -> Color(0xFFD97706)
        "emergency" -> Color(0xFFDC2626)
        else -> PulseTeal
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable { onEditClick() },
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        shadowElevation = 5.dp,
    ) {
        Column(
            modifier = Modifier
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(HeroNavyStart, HeroNavyEnd),
                    ),
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "YOUR SAFETY AT A GLANCE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF94A3B8),
                    letterSpacing = 0.5.sp,
                )

                Surface(
                    shape = CircleShape,
                    color = pillBg,
                ) {
                    Text(
                        text = "● ${summary.safetyStatus}  ✎",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = pillText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Text(
                text = summary.safetyHeadline,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )

            Text(
                text = summary.safetySubtext,
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal,
                color = Color(0xFFCBD5E1),
                lineHeight = 18.sp,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp),
            ) {
                EcgPulseIcon(
                    modifier = Modifier.size(14.dp),
                    color = Color(0xFF38BDF8),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = summary.onlineDevicesText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Normal,
                    color = Color(0xFF94A3B8),
                )
            }
        }
    }
}

@Composable
private fun CareHubCard(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardBorder),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = TagBackground,
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    icon()
                }
            }
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Surface(
                shape = CircleShape,
                color = if (subtitle == "Active") SuccessBg else Color(0xFFF1F5F9),
            ) {
                Text(
                    text = subtitle,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (subtitle == "Active") PulseTeal else TextSecondary,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Suppress("unused")
@Composable
private fun DashboardBottomNavBar(
    selectedTab: DashboardTab,
    onTabSelected: (DashboardTab) -> Unit,
    modifier: Modifier = Modifier,
    onNavigateProfile: () -> Unit = {},
    onNavigateHistory: () -> Unit = {},
    onNavigateReports: () -> Unit = {},
    onNavigateAlerts: () -> Unit = {},
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.White,
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavBarItem(
                title = "Home",
                icon = { HomeIcon(modifier = Modifier.size(20.dp), color = if (selectedTab == DashboardTab.HOME) PrimaryBlue else TextSecondary) },
                isSelected = selectedTab == DashboardTab.HOME,
            ) { onTabSelected(DashboardTab.HOME) }

            NavBarItem(
                title = "History",
                icon = { ClockHistoryIcon(modifier = Modifier.size(20.dp), color = if (selectedTab == DashboardTab.HISTORY) PrimaryBlue else TextSecondary) },
                isSelected = selectedTab == DashboardTab.HISTORY,
            ) {
                onTabSelected(DashboardTab.HISTORY)
                onNavigateHistory()
            }

            NavBarItem(
                title = "Reports",
                icon = { BarChartIcon(modifier = Modifier.size(20.dp), color = if (selectedTab == DashboardTab.REPORTS) PrimaryBlue else TextSecondary) },
                isSelected = selectedTab == DashboardTab.REPORTS,
            ) {
                onTabSelected(DashboardTab.REPORTS)
                onNavigateReports()
            }

            NavBarItem(
                title = "Alerts",
                icon = { BellIcon(modifier = Modifier.size(20.dp), color = if (selectedTab == DashboardTab.ALERTS) PrimaryBlue else TextSecondary) },
                isSelected = selectedTab == DashboardTab.ALERTS,
            ) {
                onTabSelected(DashboardTab.ALERTS)
                onNavigateAlerts()
            }

            NavBarItem(
                title = "Profile",
                icon = { UserCircleIcon(modifier = Modifier.size(20.dp), color = if (selectedTab == DashboardTab.PROFILE) PrimaryBlue else TextSecondary) },
                isSelected = selectedTab == DashboardTab.PROFILE,
            ) { onNavigateProfile() }
        }
    }
}

@Composable
private fun NavBarItem(
    title: String,
    icon: @Composable () -> Unit,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(CircleShape)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        icon()
        Text(
            text = title,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = if (isSelected) PrimaryBlue else TextSecondary,
        )
    }
}

// --- EDIT DIALOG IMPLEMENTATIONS ---

@Composable
private fun EditSafetyStatusDialog(
    currentStatus: String,
    currentHeadline: String,
    currentSubtext: String,
    isMonitoringActive: Boolean,
    onDismiss: () -> Unit,
    onSave: (status: String, headline: String, subtext: String, isMonitoringActive: Boolean) -> Unit,
) {
    var status by remember { mutableStateOf(currentStatus) }
    var headline by remember { mutableStateOf(currentHeadline) }
    var subtext by remember { mutableStateOf(currentSubtext) }
    var monitoringActive by remember { mutableStateOf(isMonitoringActive) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Update Safety Status",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )

                Text(
                    text = "Select Safety Mode",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("Safe", "Warning", "Emergency").forEach { opt ->
                        val isSelected = opt.equals(status, ignoreCase = true)
                        val btnBg = when (opt) {
                            "Safe" -> if (isSelected) PulseTeal else Color(0xFFDCFCE7)
                            "Warning" -> if (isSelected) Color(0xFFD97706) else Color(0xFFFEF3C7)
                            else -> if (isSelected) Color(0xFFDC2626) else Color(0xFFFEE2E2)
                        }
                        val btnText = if (isSelected) Color.White else when (opt) {
                            "Safe" -> PulseTeal
                            "Warning" -> Color(0xFFD97706)
                            else -> Color(0xFFDC2626)
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    status = opt
                                    when (opt) {
                                        "Safe" -> {
                                            headline = "All is well at home."
                                            subtext = "Monitoring is active. Your care circle is connected and ready."
                                        }
                                        "Warning" -> {
                                            headline = "Attention needed."
                                            subtext = "Caution advised. Unusual movement or delay in response noted."
                                        }
                                        "Emergency" -> {
                                            headline = "Emergency alert active!"
                                            subtext = "Possible fall or SOS alert triggered. Care circle notified."
                                        }
                                    }
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = btnBg,
                        ) {
                            Text(
                                text = opt,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = btnText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 10.dp),
                            )
                        }
                    }
                }

                // Monitoring Active Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFF8FAFC))
                        .clickable { monitoringActive = !monitoringActive }
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Live Monitoring",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        Text(
                            text = if (monitoringActive) "Active and detecting" else "Paused",
                            fontSize = 11.sp,
                            color = if (monitoringActive) PulseTeal else Color(0xFFDC2626),
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (monitoringActive) Color(0xFFDCFCE7) else Color(0xFFE2E8F0),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = if (monitoringActive) "ON" else "OFF",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (monitoringActive) PulseTeal else TextSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }

                // Headline input
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Headline",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondary,
                    )
                    BasicTextField(
                        value = headline,
                        onValueChange = { headline = it },
                        textStyle = TextStyle(fontSize = 14.sp, color = TextPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                            .padding(12.dp),
                    )
                }

                // Subtext input
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Subtext",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondary,
                    )
                    BasicTextField(
                        value = subtext,
                        onValueChange = { subtext = it },
                        textStyle = TextStyle(fontSize = 13.sp, color = TextPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                            .padding(12.dp),
                    )
                }

                // Buttons: Save Changes and Cancel
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9)),
                    ) {
                        Text(text = "Cancel", color = TextSecondary, fontSize = 14.sp)
                    }

                    Button(
                        onClick = { onSave(status, headline, subtext, monitoringActive) },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    ) {
                        Text(text = "Save Changes", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditHeartRateDialog(
    currentBpm: String,
    currentStatus: String,
    onDismiss: () -> Unit,
    onSave: (bpm: String, status: String) -> Unit,
) {
    var bpm by remember { mutableStateOf(currentBpm) }
    var status by remember { mutableStateOf(currentStatus) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Update Heart Rate",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Heart Rate (BPM)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondary,
                    )
                    BasicTextField(
                        value = bpm,
                        onValueChange = { if (it.all { char -> char.isDigit() } && it.length <= 3) bpm = it },
                        textStyle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextPrimary),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                            .padding(12.dp),
                    )
                }

                Text(
                    text = "Range Status",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary,
                )

                listOf("Within your usual range", "Elevated (Rest required)", "Resting low").forEach { opt ->
                    val isSelected = opt == status
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { status = opt },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) Color(0xFFEDF5FF) else Color(0xFFF8FAFC),
                        border = if (isSelected) androidx.compose.foundation.BorderStroke(1.5.dp, PrimaryBlue) else null,
                    ) {
                        Text(
                            text = opt,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) PrimaryBlue else TextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9)),
                    ) {
                        Text(text = "Cancel", color = TextSecondary, fontSize = 14.sp)
                    }

                    Button(
                        onClick = { onSave(bpm.ifBlank { "72" }, status) },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    ) {
                        Text(text = "Save Changes", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditBloodOxygenDialog(
    currentSpO2: String,
    currentStatus: String,
    onDismiss: () -> Unit,
    onSave: (spO2: String, status: String) -> Unit,
) {
    var spO2 by remember { mutableStateOf(currentSpO2) }
    var status by remember { mutableStateOf(currentStatus) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Update Blood Oxygen (SpO2)",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Blood Oxygen Percentage (%)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondary,
                    )
                    BasicTextField(
                        value = spO2,
                        onValueChange = { if (it.all { char -> char.isDigit() } && it.length <= 3) spO2 = it },
                        textStyle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextPrimary),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                            .padding(12.dp),
                    )
                }

                Text(
                    text = "Reading Status",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary,
                )

                listOf("Updated just now", "Normal saturation (95-100%)", "Mild hypoxia (<95%)").forEach { opt ->
                    val isSelected = opt == status
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { status = opt },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) Color(0xFFEDF5FF) else Color(0xFFF8FAFC),
                        border = if (isSelected) androidx.compose.foundation.BorderStroke(1.5.dp, PrimaryBlue) else null,
                    ) {
                        Text(
                            text = opt,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) PrimaryBlue else TextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9)),
                    ) {
                        Text(text = "Cancel", color = TextSecondary, fontSize = 14.sp)
                    }

                    Button(
                        onClick = { onSave(spO2.ifBlank { "98" }, status) },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    ) {
                        Text(text = "Save Changes", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun DashboardScreenPreview() {
    FallTheme {
        DashboardScreen()
    }
}
