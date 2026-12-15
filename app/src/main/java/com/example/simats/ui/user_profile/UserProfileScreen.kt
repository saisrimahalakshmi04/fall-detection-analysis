package com.example.simats.ui.user_profile

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextStyle
import com.example.simats.ui.components.ClinicalBottomNavBar
import com.example.simats.ui.components.ClipboardNoteIcon
import com.example.simats.ui.components.ShieldCheckIcon
import com.example.simats.ui.components.WarningTriangleIcon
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simats.ui.components.BarChartIcon
import com.example.simats.ui.components.BellIcon
import com.example.simats.ui.components.CalendarIcon
import com.example.simats.ui.components.ChevronRightIcon
import com.example.simats.ui.components.ClockHistoryIcon
import com.example.simats.ui.components.EditPencilIcon
import com.example.simats.ui.components.ExitLogoutIcon
import com.example.simats.ui.components.HomeIcon
import com.example.simats.ui.components.LocationPinIcon
import com.example.simats.ui.components.MailIcon
import com.example.simats.ui.components.PeopleCareIcon
import com.example.simats.ui.components.PhoneIcon
import com.example.simats.ui.components.SlidersSettingsIcon
import com.example.simats.ui.components.TopBackBar
import com.example.simats.ui.components.UserCircleIcon
import com.example.simats.ui.dashboard.DashboardTab
import com.example.simats.ui.theme.BackgroundEnd
import com.example.simats.ui.theme.BackgroundMiddle
import com.example.simats.ui.theme.BackgroundStart
import com.example.simats.ui.theme.FallTheme
import com.example.simats.ui.theme.OrbitLineColor
import com.example.simats.ui.theme.PrimaryBlue
import com.example.simats.ui.theme.PulseTeal
import com.example.simats.ui.theme.TagBackground
import com.example.simats.ui.theme.TextPrimary
import com.example.simats.ui.theme.TextSecondary
import com.example.simats.ui.theme.TextTeal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ProfileAvatar(
    photoUri: String?,
    initials: String,
    modifier: Modifier = Modifier,
    size: Dp = 60.dp,
    textSize: TextUnit = 20.sp,
) {
    val context = LocalContext.current
    var imageBitmap by remember(photoUri) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(photoUri) {
        if (!photoUri.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                imageBitmap = com.example.simats.data.repository.ProfilePhotoHelper.loadBitmapSafely(context, photoUri)
            }
        } else {
            imageBitmap = null
        }
    }

    Surface(
        shape = CircleShape,
        color = TagBackground,
        modifier = modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            val bitmap = imageBitmap
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Profile Photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                )
            } else {
                Text(
                    text = initials,
                    fontSize = textSize,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryBlue,
                )
            }
        }
    }
}

@Composable
fun UserProfileScreen(
    viewModel: UserProfileViewModel = remember { UserProfileViewModel() },
    onNavigateBack: () -> Unit = {},
    onNavigateEditProfile: () -> Unit = {},
    onNavigateContacts: () -> Unit = {},
    onNavigateSettings: () -> Unit = {},
    onNavigateHome: () -> Unit = {},
    onBottomTabSelected: (DashboardTab) -> Unit = { if (it == DashboardTab.HOME) onNavigateHome() },
    onLogout: () -> Unit = {},
    showBottomBar: Boolean = true,
) {
    val uiState by viewModel.uiState.collectAsState()
    val data = uiState.profileData

    LaunchedEffect(Unit) {
        viewModel.refreshProfile()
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
                .padding(bottom = 70.dp)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header Bar
            Column(modifier = Modifier.fillMaxWidth()) {
                TopBackBar(
                    onNavigateBack = if (onNavigateBack != {}) onNavigateBack else onNavigateHome,
                    showBell = true,
                )

                Text(
                    text = data.categoryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextTeal,
                    letterSpacing = 0.5.sp,
                )

                Text(
                    text = data.title,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            // Profile Header Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ProfileAvatar(
                            photoUri = data.profilePhotoUri,
                            initials = data.initials,
                            size = 60.dp,
                            textSize = 20.sp,
                        )

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = data.name,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = data.ageAndId,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                color = TextSecondary,
                            )
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFDCFCE7),
                            ) {
                                Text(
                                    text = "● ${data.statusBadge}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PulseTeal,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    // Edit Profile Button
                    Surface(
                        onClick = onNavigateEditProfile,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(23.dp),
                        color = Color(0xFFEDF5FF),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            EditPencilIcon(
                                modifier = Modifier.size(18.dp),
                                color = PrimaryBlue,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = data.editButtonText,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryBlue,
                            )
                        }
                    }
                }
            }

            // Contact Details Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Item 1: Email
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = TagBackground,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                MailIcon(
                                    modifier = Modifier.size(20.dp),
                                    color = PrimaryBlue,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = "Email address",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = data.email,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                color = TextSecondary,
                            )
                        }
                    }

                    HorizontalDivider(color = OrbitLineColor, thickness = 1.dp)

                    // Item 2: Phone
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = TagBackground,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                PhoneIcon(
                                    modifier = Modifier.size(20.dp),
                                    color = PrimaryBlue,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = "Phone number",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = data.phone,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                color = TextSecondary,
                            )
                        }
                    }

                    HorizontalDivider(color = OrbitLineColor, thickness = 1.dp)

                    // Item 3: Date of birth
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = TagBackground,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                CalendarIcon(
                                    modifier = Modifier.size(20.dp),
                                    color = PrimaryBlue,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = "Date of birth",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = data.dateOfBirth,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                color = TextSecondary,
                            )
                        }
                    }

                    HorizontalDivider(color = OrbitLineColor, thickness = 1.dp)

                    // Item 4: Gender
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = TagBackground,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                UserCircleIcon(
                                    modifier = Modifier.size(20.dp),
                                    color = PrimaryBlue,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = "Gender",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = data.gender,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                color = TextSecondary,
                            )
                        }
                    }

                    HorizontalDivider(color = OrbitLineColor, thickness = 1.dp)

                    // Item 5: Address
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = TagBackground,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                LocationPinIcon(
                                    modifier = Modifier.size(20.dp),
                                    color = PrimaryBlue,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = "Home address",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = data.address,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }

            // Medical Information (Patient) OR Linked Patient Management (Caregiver)
            if (!data.isCaregiver) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    shadowElevation = 2.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Medical & Emergency Information",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        if (data.patientCode.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFEDF5FF),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Share Patient ID ${data.patientCode} with your caregiver so they can link and monitor you.",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = PrimaryBlue,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.Top) {
                            ClipboardNoteIcon(modifier = Modifier.size(18.dp), color = PrimaryBlue)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Medical conditions", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                                Text(
                                    text = data.medicalConditions.ifBlank { "None listed · Tap Edit Profile to add" },
                                    fontSize = 12.sp,
                                    color = TextSecondary,
                                )
                            }
                        }
                        HorizontalDivider(color = OrbitLineColor, thickness = 1.dp)
                        Row(verticalAlignment = Alignment.Top) {
                            WarningTriangleIcon(modifier = Modifier.size(18.dp), color = Color(0xFFD97706))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Allergies", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                                Text(
                                    text = data.allergies.ifBlank { "No known allergies recorded" },
                                    fontSize = 12.sp,
                                    color = TextSecondary,
                                )
                            }
                        }
                        HorizontalDivider(color = OrbitLineColor, thickness = 1.dp)
                        Row(verticalAlignment = Alignment.Top) {
                            ShieldCheckIcon(modifier = Modifier.size(18.dp), color = PulseTeal)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Blood group & emergency instructions", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                                val bgText = if (data.bloodGroup.isNotBlank()) "Blood Group: ${data.bloodGroup} · " else ""
                                Text(
                                    text = "$bgText${data.emergencyMedicalInfo.ifBlank { "No special emergency instructions added" }}",
                                    fontSize = 12.sp,
                                    color = TextSecondary,
                                )
                            }
                        }
                        if (uiState.linkedCaregivers.isNotEmpty()) {
                            HorizontalDivider(color = OrbitLineColor, thickness = 1.dp)
                            Text("Linked Caregivers", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                            uiState.linkedCaregivers.forEach { cg ->
                                Text(
                                    text = "• ${cg.fullname} (${cg.relationship}) · ${cg.phone.ifBlank { cg.email }}",
                                    fontSize = 12.sp,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                }

                PatientMedicalQrSection(
                    patientName = data.name,
                    patientCode = data.patientCode,
                    bloodGroup = data.bloodGroup,
                    qrStatus = uiState.medicalQrStatus,
                    medicalBundle = uiState.medicalBundle,
                    isQrLoading = uiState.isQrLoading,
                    qrMessage = uiState.qrActionMessage,
                    qrError = uiState.qrActionError,
                    onToggleConsent = viewModel::toggleQrConsent,
                    onRegenerateQr = viewModel::regenerateMedicalQr,
                    onRevokeQr = viewModel::revokeMedicalQr,
                    onAddCondition = viewModel::addCondition,
                    onDeleteCondition = viewModel::deleteCondition,
                    onAddTreatment = viewModel::addTreatment,
                    onDeleteTreatment = viewModel::deleteTreatment,
                    onAddAppointment = viewModel::addAppointment,
                    onDeleteAppointment = viewModel::deleteAppointment,
                )
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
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
                            Text(
                                text = "Assigned Patients (${uiState.linkedPatients.size})",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = "+ Link Patient",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryBlue,
                                modifier = Modifier.clickable { viewModel.openLinkDialog() },
                            )
                        }
                        uiState.linkMessage?.let { msg ->
                            Text(msg, fontSize = 12.sp, color = PulseTeal, fontWeight = FontWeight.Medium)
                        }
                        if (uiState.linkedPatients.isEmpty()) {
                            Text(
                                text = "No patient linked yet. Tap '+ Link Patient' and enter their Patient ID (e.g. SF-1001), email, or phone.",
                                fontSize = 12.sp,
                                color = TextSecondary,
                            )
                        } else {
                            uiState.linkedPatients.forEach { patient ->
                                val isSelected = uiState.selectedPatient?.email.equals(patient.email, ignoreCase = true)
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { viewModel.selectPatient(patient) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) Color(0xFFEDF5FF) else Color(0xFFF8FAFC),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${patient.fullname} (${patient.patientCode})",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = TextPrimary,
                                            )
                                            Text(
                                                text = "${patient.relationship} · ${patient.phone.ifBlank { patient.email }}",
                                                fontSize = 11.sp,
                                                color = TextSecondary,
                                            )
                                            if (patient.medicalConditions.isNotBlank() || patient.allergies.isNotBlank()) {
                                                Text(
                                                    text = listOfNotNull(
                                                        patient.medicalConditions.takeIf { it.isNotBlank() }?.let { "Cond: $it" },
                                                        patient.allergies.takeIf { it.isNotBlank() }?.let { "Allergy: $it" },
                                                    ).joinToString(" · "),
                                                    fontSize = 11.sp,
                                                    color = TextSecondary,
                                                )
                                            }
                                        }
                                        if (isSelected) {
                                            Surface(shape = CircleShape, color = PulseTeal) {
                                                Text(
                                                    text = "Active",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // My Care Connections Section
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = data.sectionTitle,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    shadowElevation = 2.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Care circle / Emergency contacts
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateContacts() },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = TagBackground,
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        PeopleCareIcon(
                                            modifier = Modifier.size(20.dp),
                                            color = PrimaryBlue,
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column {
                                    Text(
                                        text = "Emergency contacts",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                    )
                                    Text(
                                        text = "Manage SOS emergency contacts & history",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Normal,
                                        color = TextSecondary,
                                    )
                                }
                            }

                            ChevronRightIcon(
                                modifier = Modifier.size(18.dp),
                                color = TextSecondary,
                            )
                        }

                        HorizontalDivider(color = OrbitLineColor, thickness = 1.dp)

                        // Settings & preferences
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateSettings() },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = TagBackground,
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        SlidersSettingsIcon(
                                            modifier = Modifier.size(20.dp),
                                            color = PrimaryBlue,
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column {
                                    Text(
                                        text = data.settingsTitle,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                    )
                                    Text(
                                        text = data.settingsSubtitle,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Normal,
                                        color = TextSecondary,
                                    )
                                }
                            }

                            ChevronRightIcon(
                                modifier = Modifier.size(18.dp),
                                color = TextSecondary,
                            )
                        }

                        HorizontalDivider(color = OrbitLineColor, thickness = 1.dp)

                        // Log out
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onLogout() },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFFEE2E2),
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        ExitLogoutIcon(
                                            modifier = Modifier.size(20.dp),
                                            color = Color(0xFFDC2626),
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column {
                                    Text(
                                        text = "Log out",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFDC2626),
                                    )
                                    Text(
                                        text = "Sign out of your account",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Normal,
                                        color = TextSecondary,
                                    )
                                }
                            }

                            ChevronRightIcon(
                                modifier = Modifier.size(18.dp),
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }

            // Footer Note
            Text(
                text = data.footerNote,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            )
        }

        if (showBottomBar) {
            ClinicalBottomNavBar(
                selectedTab = DashboardTab.PROFILE,
                onTabSelected = { tab ->
                    viewModel.onTabSelected(tab)
                    onBottomTabSelected(tab)
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (uiState.showLinkDialog) {
        var identifier by remember { mutableStateOf("") }
        var relationship by remember { mutableStateOf(data.relationshipLabel.ifBlank { "Family Caregiver" }) }
        AlertDialog(
            onDismissRequest = { viewModel.dismissLinkDialog() },
            title = { Text("Link Patient Account", fontWeight = FontWeight.Bold, color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter the patient's Safe Fall ID (e.g. SF-1001), email, or phone number.",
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
                    enabled = !uiState.isLinkingPatient,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                ) {
                    Text(if (uiState.isLinkingPatient) "Linking..." else "Link Patient")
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
private fun DashboardBottomNavBar(
    selectedTab: DashboardTab,
    onTabSelected: (DashboardTab) -> Unit,
    modifier: Modifier = Modifier,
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
            ) { onTabSelected(DashboardTab.HISTORY) }

            NavBarItem(
                title = "Reports",
                icon = { BarChartIcon(modifier = Modifier.size(20.dp), color = if (selectedTab == DashboardTab.REPORTS) PrimaryBlue else TextSecondary) },
                isSelected = selectedTab == DashboardTab.REPORTS,
            ) { onTabSelected(DashboardTab.REPORTS) }

            NavBarItem(
                title = "Alerts",
                icon = { BellIcon(modifier = Modifier.size(20.dp), color = if (selectedTab == DashboardTab.ALERTS) PrimaryBlue else TextSecondary) },
                isSelected = selectedTab == DashboardTab.ALERTS,
            ) { onTabSelected(DashboardTab.ALERTS) }

            NavBarItem(
                title = "Profile",
                icon = { UserCircleIcon(modifier = Modifier.size(20.dp), color = if (selectedTab == DashboardTab.PROFILE) PrimaryBlue else TextSecondary) },
                isSelected = selectedTab == DashboardTab.PROFILE,
            ) { onTabSelected(DashboardTab.PROFILE) }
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

@Preview(showBackground = true)
@Composable
fun UserProfileScreenPreview() {
    FallTheme {
        UserProfileScreen()
    }
}
