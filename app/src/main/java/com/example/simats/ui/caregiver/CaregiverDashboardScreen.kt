package com.example.simats.ui.caregiver

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simats.data.repository.CaregiverNavSection
import com.example.simats.ui.components.ArrowRightIcon
import com.example.simats.ui.components.BarChartIcon
import com.example.simats.ui.components.BellIcon
import com.example.simats.ui.components.CheckCircleIcon
import com.example.simats.ui.components.ClockHistoryIcon
import com.example.simats.ui.components.DiamondHeartIcon
import com.example.simats.ui.components.EcgPulseIcon
import com.example.simats.ui.components.HomeIcon
import com.example.simats.ui.components.LocationPinIcon
import com.example.simats.ui.components.PeopleCareIcon
import com.example.simats.ui.components.PillIcon
import com.example.simats.ui.components.QrScannerIcon
import com.example.simats.ui.components.ShieldCheckIcon
import com.example.simats.ui.components.SirenAlertIcon
import com.example.simats.ui.components.UserCircleIcon
import com.example.simats.ui.components.VideoCameraIcon
import com.example.simats.ui.components.WarningTriangleIcon
import com.example.simats.ui.dashboard.DashboardTab
import com.example.simats.ui.theme.BackgroundEnd
import com.example.simats.ui.theme.BackgroundMiddle
import com.example.simats.ui.theme.BackgroundStart
import com.example.simats.ui.theme.CardBorder
import com.example.simats.ui.theme.FallTheme
import com.example.simats.ui.theme.OrbitLineColor
import com.example.simats.ui.theme.PrimaryBlue
import com.example.simats.ui.theme.PulseTeal
import com.example.simats.ui.theme.TagBackground
import com.example.simats.ui.theme.TextPrimary
import com.example.simats.ui.theme.TextSecondary
import com.example.simats.ui.theme.TextTeal
import kotlinx.coroutines.launch

@Composable
fun CaregiverDashboardScreen(
    viewModel: CaregiverDashboardViewModel = remember { CaregiverDashboardViewModel() },
    onNavigateBack: () -> Unit = {},
    onNavigateReviewAlert: () -> Unit = {},
    onNavigateVitals: () -> Unit = {},
    onNavigateLocation: () -> Unit = {},
    onNavigateMedication: () -> Unit = {},
    onNavigateLiveMonitor: () -> Unit = {},
    onNavigateSafeZone: () -> Unit = {},
    onNavigateHistory: () -> Unit = onNavigateReviewAlert,
    onNavigateReports: () -> Unit = {},
    onNavigateSos: () -> Unit = {},
    onNavigateContacts: () -> Unit = {},
    onNavigateAlerts: () -> Unit = {},
    onNavigateProfile: () -> Unit = {},
    onNavigateMedicalScanner: () -> Unit = {},
    onBottomTabSelected: (DashboardTab) -> Unit = { if (it == DashboardTab.HOME) onNavigateBack() },
) {
    val uiState by viewModel.uiState.collectAsState()
    val summary = uiState.caregiverSummary
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.refreshAll()
    }

    fun navigateSection(section: CaregiverNavSection) {
        scope.launch { drawerState.close() }
        when (section) {
            CaregiverNavSection.DASHBOARD -> Unit
            CaregiverNavSection.MEDICAL_SCANNER -> onNavigateMedicalScanner()
            CaregiverNavSection.LIVE_MONITORING -> onNavigateLiveMonitor()
            CaregiverNavSection.GPS_TRACKING -> onNavigateLocation()
            CaregiverNavSection.FALL_HISTORY -> onNavigateHistory()
            CaregiverNavSection.REPORTS -> onNavigateReports()
            CaregiverNavSection.SAFE_ZONE -> onNavigateSafeZone()
            CaregiverNavSection.MEDICATIONS -> onNavigateMedication()
            CaregiverNavSection.SOS_EMERGENCY -> onNavigateSos()
            CaregiverNavSection.EMERGENCY_CONTACTS -> onNavigateContacts()
            CaregiverNavSection.ALERTS -> onNavigateAlerts()
            CaregiverNavSection.PROFILE -> onNavigateProfile()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Color.White,
                modifier = Modifier.width(300.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 16.dp, horizontal = 12.dp),
                ) {
                    Text(
                        text = "SAFE FALL · CAREGIVER",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextTeal,
                        letterSpacing = 0.7.sp,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                    Text(
                        text = summary.caregiverName,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                    if (summary.hasLinkedPatient) {
                        Text(
                            text = "Monitoring: ${summary.patientName} (${summary.patientCode})",
                            fontSize = 12.sp,
                            color = PrimaryBlue,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = OrbitLineColor)
                    Spacer(modifier = Modifier.height(8.dp))

                    CaregiverNavSection.entries.forEach { section ->
                        NavigationDrawerItem(
                            label = {
                                Column {
                                    Text(
                                        text = section.label,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = section.shortDesc,
                                        fontSize = 11.sp,
                                        color = TextSecondary,
                                    )
                                }
                            },
                            selected = section == CaregiverNavSection.DASHBOARD,
                            onClick = { navigateSection(section) },
                            icon = {
                                CaregiverSectionIcon(section = section, tint = PrimaryBlue)
                            },
                        )
                    }
                }
            }
        },
    ) {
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
                    .padding(bottom = 86.dp)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Top Header Bar with 11-Section Menu Drawer Trigger, Refresh & Alerts Bell
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .clickable { scope.launch { drawerState.open() } },
                            shape = CircleShape,
                            color = Color.White,
                            shadowElevation = 2.dp,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("☰", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = summary.categoryText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextTeal,
                                letterSpacing = 0.6.sp,
                            )
                            Text(
                                text = "Hi, ${summary.caregiverName}",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable { viewModel.refreshAll() },
                            shape = CircleShape,
                            color = Color.White,
                            shadowElevation = 2.dp,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (uiState.isLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Text("↻", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable { onNavigateAlerts() },
                            shape = CircleShape,
                            color = Color.White,
                            shadowElevation = 2.dp,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                BellIcon(modifier = Modifier.size(18.dp), color = PrimaryBlue)
                                if (summary.unreadAlertsCount > 0) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFFDC2626),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(14.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = summary.unreadAlertsCount.coerceAtMost(9).toString(),
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                uiState.feedbackMessage?.let { msg ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFECFDF5),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(msg, fontSize = 12.sp, color = Color(0xFF065F46), modifier = Modifier.weight(1f))
                            Text(
                                text = "OK",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryBlue,
                                modifier = Modifier.clickable { viewModel.clearFeedback() },
                            )
                        }
                    }
                }

                // Patient Medical Scanner Card (Caregiver Only)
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
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = TagBackground,
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    QrScannerIcon(modifier = Modifier.size(24.dp), color = PrimaryBlue)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Patient Medical Scanner",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = "Scan your patient's Medical QR to view conditions, medicines, treatments, appointments & emergency profile.",
                                    fontSize = 12.sp,
                                    color = TextSecondary,
                                    lineHeight = 16.sp,
                                )
                            }
                        }
                        Button(
                            onClick = onNavigateMedicalScanner,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        ) {
                            QrScannerIcon(modifier = Modifier.size(18.dp), color = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Scan Patient QR", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Linked Patient Banner OR Link Patient CTA
                if (!summary.hasLinkedPatient) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardBorder),
                        shadowElevation = 2.dp,
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Link a Patient Account",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = "Enter your patient's Safe Fall ID (e.g. SF-1001), email, or phone number to start monitoring their vitals, CCTV, GPS, medications, and fall alerts.",
                                fontSize = 13.sp,
                                color = TextSecondary,
                                lineHeight = 18.sp,
                            )
                            Button(
                                onClick = { viewModel.openLinkDialog() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            ) {
                                Text("+ Link Patient Now", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    // Assigned Patient Header Card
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
                                    Surface(
                                        shape = CircleShape,
                                        color = TagBackground,
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = summary.patientInitials,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = PrimaryBlue,
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = summary.patientName,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary,
                                        )
                                        Text(
                                            text = summary.patientRelation,
                                            fontSize = 12.sp,
                                            color = TextSecondary,
                                        )
                                    }
                                }

                                val (badgeBg, badgeFg) = if (summary.isCriticalAlert) {
                                    Color(0xFFFEE2E2) to Color(0xFFDC2626)
                                } else {
                                    Color(0xFFDCFCE7) to PulseTeal
                                }
                                Surface(shape = CircleShape, color = badgeBg) {
                                    Text(
                                        text = "● ${summary.statusBadge}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeFg,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            if (summary.patientMedicalNote.isNotBlank()) {
                                Text(
                                    text = summary.patientMedicalNote,
                                    fontSize = 11.sp,
                                    color = TextSecondary,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (uiState.linkedPatients.size > 1) {
                                    uiState.linkedPatients.forEach { pt ->
                                        val active = pt.email.equals(uiState.selectedPatient?.email, ignoreCase = true)
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (active) PrimaryBlue else Color(0xFFF1F5F9),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { viewModel.selectPatient(pt) },
                                        ) {
                                            Text(
                                                text = pt.fullname.substringBefore(" "),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (active) Color.White else TextPrimary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "+ Link another patient",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryBlue,
                                    modifier = Modifier
                                        .clickable { viewModel.openLinkDialog() }
                                        .padding(vertical = 4.dp),
                                )
                            }
                        }
                    }

                    // Priority Alert / Status Card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = if (summary.isCriticalAlert) Color(0xFFFFF1F2) else Color(0xFFF0FDF4),
                        shadowElevation = 2.dp,
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (summary.isCriticalAlert) {
                                    WarningTriangleIcon(modifier = Modifier.size(22.dp), color = Color(0xFFDC2626))
                                } else {
                                    CheckCircleIcon(modifier = Modifier.size(22.dp), color = PulseTeal)
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = summary.alertTitle,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                    )
                                    Text(
                                        text = summary.alertSubtitle,
                                        fontSize = 12.sp,
                                        color = TextSecondary,
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onNavigateHistory,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (summary.isCriticalAlert) Color(0xFFDC2626) else PrimaryBlue,
                                    ),
                                ) {
                                    Text(
                                        text = if (summary.isCriticalAlert) "Review Fall / Alert" else "Fall History",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                OutlinedButton(
                                    onClick = onNavigateSos,
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    SirenAlertIcon(modifier = Modifier.size(15.dp), color = Color(0xFFDC2626))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("SOS", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDC2626))
                                }
                            }
                        }
                    }

                    // Vitals Grid (Heart Rate, SpO2, Blood Pressure, Temperature)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CaregiverVitalTile(
                            modifier = Modifier.weight(1f),
                            title = "Heart rate",
                            value = summary.heartRate,
                            unit = summary.heartRateUnit,
                            subtitle = summary.heartRateSubtitle,
                            onClick = onNavigateVitals,
                        )
                        CaregiverVitalTile(
                            modifier = Modifier.weight(1f),
                            title = "Blood oxygen · SpO₂",
                            value = summary.spO2,
                            unit = summary.spO2Unit,
                            subtitle = summary.spO2Subtitle,
                            onClick = onNavigateVitals,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CaregiverVitalTile(
                            modifier = Modifier.weight(1f),
                            title = "Blood pressure",
                            value = summary.bpFormatted,
                            unit = "",
                            subtitle = "Tap for full history & chart",
                            onClick = onNavigateVitals,
                        )
                        CaregiverVitalTile(
                            modifier = Modifier.weight(1f),
                            title = "Temperature",
                            value = summary.temperatureFormatted,
                            unit = "",
                            subtitle = "Recorded sensor / log",
                            onClick = onNavigateVitals,
                        )
                    }

                    // Live CCTV Status Card
                    CaregiverFeatureCard(
                        title = "Live CCTV Monitoring",
                        headline = summary.cctvStatusTitle,
                        subtitle = summary.cctvStatusSubtitle,
                        badge = "CCTV Only",
                        badgeColor = PrimaryBlue,
                        icon = { VideoCameraIcon(modifier = Modifier.size(20.dp), color = PrimaryBlue) },
                        onClick = onNavigateLiveMonitor,
                    )

                    // Remote GPS & Safe Zone Card
                    CaregiverFeatureCard(
                        title = "Patient GPS & Safe Zone",
                        headline = summary.locationTitle,
                        subtitle = "${summary.locationSubtitle} · ${summary.safeZoneLabel}",
                        badge = summary.safeZoneLabel,
                        badgeColor = if (summary.safeZoneOutside) Color(0xFFDC2626) else PulseTeal,
                        icon = { LocationPinIcon(modifier = Modifier.size(20.dp), color = PrimaryBlue) },
                        onClick = onNavigateLocation,
                    )

                    // Medications Status Card
                    CaregiverFeatureCard(
                        title = "Patient Medications",
                        headline = summary.medicationTitle,
                        subtitle = summary.medicationSubtitle,
                        badge = "Manage",
                        badgeColor = PrimaryBlue,
                        icon = { PillIcon(modifier = Modifier.size(20.dp), color = PulseTeal) },
                        onClick = onNavigateMedication,
                    )

                    // Caregiver Sections Quick Directory
                    Text(
                        text = "All Caregiver Modules (${CaregiverNavSection.entries.size} Sections)",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CaregiverNavSection.entries.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                pair.forEach { section ->
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { navigateSection(section) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, CardBorder),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            CaregiverSectionIcon(section = section, tint = PrimaryBlue)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = section.label,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = section.shortDesc,
                                                    fontSize = 10.sp,
                                                    color = TextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                Text(
                    text = summary.noticeText,
                    fontSize = 11.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }

            // Adaptive Caregiver Bottom Bar (Dashboard, CCTV, GPS, Alerts, All 11 Menu)
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                color = Color.White,
                shadowElevation = 10.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CaregiverBottomItem("Dashboard", true, { HomeIcon(Modifier.size(20.dp), PrimaryBlue) }) { }
                    CaregiverBottomItem("CCTV", false, { VideoCameraIcon(Modifier.size(20.dp), TextSecondary) }) { onNavigateLiveMonitor() }
                    CaregiverBottomItem("GPS", false, { LocationPinIcon(Modifier.size(20.dp), TextSecondary) }) { onNavigateLocation() }
                    CaregiverBottomItem("Alerts", false, { BellIcon(Modifier.size(20.dp), TextSecondary) }) { onNavigateAlerts() }
                    CaregiverBottomItem("Menu", false, { UserCircleIcon(Modifier.size(20.dp), TextSecondary) }) {
                        scope.launch { drawerState.open() }
                    }
                }
            }
        }
    }

    if (uiState.showLinkDialog) {
        var identifier by remember { mutableStateOf("") }
        var relationship by remember { mutableStateOf("Family Caregiver") }
        AlertDialog(
            onDismissRequest = { viewModel.dismissLinkDialog() },
            title = { Text("Link Patient Account", fontWeight = FontWeight.Bold, color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter the patient's Safe Fall ID (e.g. SF-1001), registered email, or phone number.",
                        fontSize = 12.sp,
                        color = TextSecondary,
                    )
                    OutlinedTextField(
                        value = identifier,
                        onValueChange = { identifier = it },
                        label = { Text("Patient ID / Email / Phone") },
                        singleLine = true,
                        textStyle = TextStyle(color = TextPrimary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = relationship,
                        onValueChange = { relationship = it },
                        label = { Text("Relationship (e.g. Son, Daughter, Nurse)") },
                        singleLine = true,
                        textStyle = TextStyle(color = TextPrimary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    uiState.linkError?.let { err ->
                        Text(err, fontSize = 12.sp, color = Color(0xFFDC2626))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.linkPatient(identifier, relationship) },
                    enabled = !uiState.isLinking,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                ) {
                    Text(if (uiState.isLinking) "Linking..." else "Link Patient")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissLinkDialog() }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun CaregiverVitalTile(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    unit: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val isUnavailable = value == "Unavailable"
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
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (isUnavailable) {
                Text("Unavailable", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = value,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (unit.isNotBlank()) {
                        Text(
                            text = " $unit",
                            fontSize = 12.sp,
                            color = TextSecondary,
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }
                }
            }
            Text(
                text = subtitle,
                fontSize = 10.sp,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CaregiverFeatureCard(
    title: String,
    headline: String,
    subtitle: String,
    badge: String,
    badgeColor: Color,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardBorder),
        shadowElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(
                    shape = CircleShape,
                    color = TagBackground,
                    modifier = Modifier.size(42.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) { icon() }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                    Text(headline, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Text(subtitle, fontSize = 12.sp, color = TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = badgeColor.copy(alpha = 0.12f)) {
                    Text(
                        text = badge,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                ArrowRightIcon(modifier = Modifier.size(16.dp), color = TextSecondary)
            }
        }
    }
}

@Composable
private fun CaregiverBottomItem(
    label: String,
    selected: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon()
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) PrimaryBlue else TextSecondary,
        )
    }
}

@Composable
private fun CaregiverSectionIcon(section: CaregiverNavSection, tint: Color) {
    when (section) {
        CaregiverNavSection.DASHBOARD -> HomeIcon(Modifier.size(18.dp), tint)
        CaregiverNavSection.MEDICAL_SCANNER -> QrScannerIcon(Modifier.size(18.dp), tint)
        CaregiverNavSection.LIVE_MONITORING -> VideoCameraIcon(Modifier.size(18.dp), tint)
        CaregiverNavSection.GPS_TRACKING -> LocationPinIcon(Modifier.size(18.dp), tint)
        CaregiverNavSection.FALL_HISTORY -> ClockHistoryIcon(Modifier.size(18.dp), tint)
        CaregiverNavSection.REPORTS -> BarChartIcon(Modifier.size(18.dp), tint)
        CaregiverNavSection.SAFE_ZONE -> ShieldCheckIcon(Modifier.size(18.dp), tint)
        CaregiverNavSection.MEDICATIONS -> PillIcon(Modifier.size(18.dp), tint)
        CaregiverNavSection.SOS_EMERGENCY -> SirenAlertIcon(Modifier.size(18.dp), Color(0xFFDC2626))
        CaregiverNavSection.EMERGENCY_CONTACTS -> PeopleCareIcon(Modifier.size(18.dp), tint)
        CaregiverNavSection.ALERTS -> BellIcon(Modifier.size(18.dp), tint)
        CaregiverNavSection.PROFILE -> UserCircleIcon(Modifier.size(18.dp), tint)
    }
}

@Preview(showBackground = true)
@Composable
fun CaregiverDashboardScreenPreview() {
    FallTheme {
        CaregiverDashboardScreen()
    }
}
