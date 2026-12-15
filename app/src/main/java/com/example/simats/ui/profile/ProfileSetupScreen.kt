package com.example.simats.ui.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simats.ui.components.ArrowLeftIcon
import com.example.simats.ui.components.ArrowRightIcon
import com.example.simats.ui.components.CalendarIcon
import com.example.simats.ui.components.DropdownArrowIcon
import com.example.simats.ui.components.LocationPinIcon
import com.example.simats.ui.components.PhoneIcon
import com.example.simats.ui.components.TopBackBar
import com.example.simats.ui.theme.BackgroundEnd
import com.example.simats.ui.theme.BackgroundMiddle
import com.example.simats.ui.theme.BackgroundStart
import com.example.simats.ui.theme.FallTheme
import com.example.simats.ui.theme.OrbitLineColor
import com.example.simats.ui.theme.PrimaryBlue
import com.example.simats.ui.theme.PulseTeal
import com.example.simats.data.repository.ProfilePhotoHelper
import com.example.simats.ui.theme.TagBackground
import com.example.simats.ui.theme.TextPrimary
import com.example.simats.ui.theme.TextSecondary
import com.example.simats.ui.theme.TextTeal
import com.example.simats.ui.user_profile.ProfileAvatar
import java.io.File

@Composable
fun ProfileSetupScreen(
    viewModel: ProfileSetupViewModel = remember { ProfileSetupViewModel() },
    isEditMode: Boolean = false,
    onNavigateBack: () -> Unit = {},
    onCancel: () -> Unit = onNavigateBack,
    onNavigateNext: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.loadCurrentProfile()
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val savedPath = ProfilePhotoHelper.savePhotoToInternalStorage(
                context = context,
                sourceUri = uri,
                email = uiState.email,
            ) ?: uri.toString()
            viewModel.onProfilePhotoSelected(savedPath)
        }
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
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header Bar
            Column(modifier = Modifier.fillMaxWidth()) {
                TopBackBar(
                    onNavigateBack = onNavigateBack,
                    showBell = false,
                )

                Text(
                    text = if (isEditMode) "PERSONAL CARE SPACE" else "PROFILE SETUP · STEP 1 OF 2",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextTeal,
                    letterSpacing = 0.5.sp,
                )

                Text(
                    text = if (isEditMode) "Edit Profile" else "Make care personal",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    modifier = Modifier.padding(top = 4.dp),
                )

                if (!isEditMode) {
                    Spacer(modifier = Modifier.height(12.dp))

                    // Progress Indicator Bar (50%)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(color = OrbitLineColor, shape = CircleShape),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.5f)
                                .height(4.dp)
                                .background(color = PrimaryBlue, shape = CircleShape),
                        )
                    }
                }
            }

            // Avatar & Add/Change Profile Photo Section
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProfileAvatar(
                    photoUri = uiState.profilePhotoUri,
                    initials = uiState.initials,
                    size = 52.dp,
                    textSize = 18.sp,
                )

                Spacer(modifier = Modifier.width(14.dp))

                Column {
                    Text(
                        text = if (uiState.profilePhotoUri != null) "Change profile photo" else "Add profile photo",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue,
                        modifier = Modifier.clickable {
                            photoPicker.launch("image/*")
                        },
                    )
                    Text(
                        text = "Help your care circle recognize you.",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                        color = TextSecondary,
                    )
                }
            }

            // Profile Input Form Fields
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Full Name Input
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Full name",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                    CustomInputField(
                        value = uiState.fullName,
                        onValueChange = viewModel::onFullNameChanged,
                    )
                }

                // Date of Birth & Gender Side-By-Side Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Date of Birth Field
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Date of birth",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        CustomInputField(
                            value = uiState.dateOfBirth,
                            onValueChange = viewModel::onDateOfBirthChanged,
                            trailingIcon = {
                                CalendarIcon(
                                    modifier = Modifier.size(18.dp),
                                    color = TextSecondary,
                                )
                            },
                        )
                    }

                    // Gender Field
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Gender",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        CustomInputField(
                            value = uiState.gender,
                            onValueChange = viewModel::onGenderChanged,
                            trailingIcon = {
                                DropdownArrowIcon(
                                    modifier = Modifier.size(18.dp),
                                    color = TextSecondary,
                                )
                            },
                        )
                    }
                }

                // Phone Number Input
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Phone number",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                    CustomInputField(
                        value = uiState.phoneNumber,
                        onValueChange = viewModel::onPhoneNumberChanged,
                        trailingIcon = {
                            PhoneIcon(
                                modifier = Modifier.size(18.dp),
                                color = TextSecondary,
                            )
                        },
                    )
                }

                // Home Address Input
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Home address",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                    CustomInputField(
                        value = uiState.homeAddress,
                        onValueChange = viewModel::onHomeAddressChanged,
                        trailingIcon = {
                            LocationPinIcon(
                                modifier = Modifier.size(18.dp),
                                color = TextSecondary,
                            )
                        },
                    )
                }

                if (uiState.role.equals("CAREGIVER", ignoreCase = true)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Relationship to patient",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        CustomInputField(
                            value = uiState.relationshipLabel,
                            onValueChange = viewModel::onRelationshipLabelChanged,
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Blood group (e.g. O+, A-, AB+)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        CustomInputField(
                            value = uiState.bloodGroup,
                            onValueChange = viewModel::onBloodGroupChanged,
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Medical conditions (optional)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        CustomInputField(
                            value = uiState.medicalConditions,
                            onValueChange = viewModel::onMedicalConditionsChanged,
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Allergies (optional)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        CustomInputField(
                            value = uiState.allergies,
                            onValueChange = viewModel::onAllergiesChanged,
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Previous medical history (optional)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        CustomInputField(
                            value = uiState.medicalHistory,
                            onValueChange = viewModel::onMedicalHistoryChanged,
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Special precautions (optional)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        CustomInputField(
                            value = uiState.medicalPrecautions,
                            onValueChange = viewModel::onMedicalPrecautionsChanged,
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Emergency medicines (optional)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        CustomInputField(
                            value = uiState.emergencyMedicines,
                            onValueChange = viewModel::onEmergencyMedicinesChanged,
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Emergency medical instructions (optional)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        CustomInputField(
                            value = uiState.emergencyMedicalInfo,
                            onValueChange = viewModel::onEmergencyMedicalInfoChanged,
                        )
                    }
                }
            }

            // Privacy Assurance Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFEBF7F5),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            LocationPinIcon(
                                modifier = Modifier.size(16.dp),
                                color = PulseTeal,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = uiState.privacyBannerText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                        color = TextSecondary,
                        lineHeight = 16.sp,
                    )
                }
            }

            // Error message if any
            if (uiState.errorMessage != null) {
                Text(
                    text = uiState.errorMessage ?: "",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFDC2626),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Action Buttons
            if (isEditMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Cancel Button
                    Surface(
                        onClick = onCancel,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(26.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, OrbitLineColor),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Cancel",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextSecondary,
                            )
                        }
                    }

                    // Save Changes Button
                    Button(
                        onClick = { viewModel.onSaveChanges(onSuccess = onNavigateNext) },
                        enabled = !uiState.isLoading,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(26.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryBlue,
                        ),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 2.dp,
                        ),
                    ) {
                        Text(
                            text = if (uiState.isLoading) "Saving..." else "Save Changes",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }
            } else {
                // Save & Connect Device Button (for initial registration flow)
                Button(
                    onClick = { viewModel.onSaveAndConnectClicked(onSuccess = onNavigateNext) },
                    enabled = !uiState.isLoading,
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
                        ArrowRightIcon(
                            modifier = Modifier.size(18.dp),
                            color = Color.White,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (uiState.isLoading) "Saving..." else "Save & connect a device",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }
            }

            // Footer Note
            Text(
                text = uiState.footerNoteText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun CustomInputField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .border(width = 1.dp, color = OrbitLineColor, shape = RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 14.sp, color = TextPrimary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (trailingIcon != null) {
                Spacer(modifier = Modifier.width(8.dp))
                trailingIcon()
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ProfileSetupScreenPreview() {
    FallTheme {
        ProfileSetupScreen()
    }
}
