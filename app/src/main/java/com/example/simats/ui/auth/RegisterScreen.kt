package com.example.simats.ui.auth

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simats.ui.components.ArrowRightIcon
import com.example.simats.ui.components.CheckMarkIcon
import com.example.simats.ui.components.EyeOffIcon
import com.example.simats.ui.components.MailIcon
import com.example.simats.ui.components.PhoneIcon
import com.example.simats.ui.components.SafeFallLogo
import com.example.simats.ui.components.ShieldCheckIcon
import com.example.simats.ui.components.TopBackBar
import com.example.simats.ui.components.UserCircleIcon
import com.example.simats.ui.theme.BackgroundEnd
import com.example.simats.ui.theme.BackgroundMiddle
import com.example.simats.ui.theme.BackgroundStart
import com.example.simats.ui.theme.OrbitLineColor
import com.example.simats.ui.theme.PrimaryBlue
import com.example.simats.ui.theme.PulseTeal
import com.example.simats.ui.theme.TextPrimary
import com.example.simats.ui.theme.TextSecondary
import com.example.simats.ui.theme.TextTeal

@Composable
fun RegisterScreen(
    initialRole: UserRole = UserRole.PATIENT,
    viewModel: RegisterViewModel = remember(initialRole) { RegisterViewModel(initialRole = initialRole) },
    onNavigateBack: () -> Unit = {},
    onNavigateLogin: (UserRole) -> Unit = {},
    onNavigateAfterRegister: (UserRole) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val isCaregiver = uiState.selectedRole == UserRole.CAREGIVER
    val accent = if (isCaregiver) PulseTeal else PrimaryBlue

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
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                TopBackBar(onNavigateBack = onNavigateBack, showBell = false)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = if (isCaregiver) "CAREGIVER REGISTRATION" else "PATIENT REGISTRATION",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextTeal,
                            letterSpacing = 0.5.sp,
                        )

                        Text(
                            text = "Create your account",
                            fontSize = 27.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }

                    SafeFallLogo(
                        size = 54.dp,
                        cornerRadius = 14.dp,
                        elevation = 4.dp,
                        innerPadding = 2.dp,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isCaregiver) {
                        "Register as an authorized caregiver to monitor your assigned patient remotely."
                    } else {
                        "Register as a patient to receive your unique Patient ID and connected monitoring."
                    },
                    fontSize = 14.sp,
                    color = TextSecondary,
                    lineHeight = 20.sp,
                )
            }

            // Role Selector Toggle
            RegisterRoleToggle(
                selectedRole = uiState.selectedRole,
                onRoleSelected = viewModel::onRoleSelected,
            )

            // Form Fields
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Full name", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    RoleInputField(
                        value = uiState.fullName,
                        onValueChange = viewModel::onFullNameChanged,
                        placeholder = "Enter full name",
                        trailingIcon = { UserCircleIcon(modifier = Modifier.size(18.dp), color = TextSecondary) },
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Email address", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    RoleInputField(
                        value = uiState.email,
                        onValueChange = viewModel::onEmailChanged,
                        placeholder = "name@example.com",
                        keyboardType = KeyboardType.Email,
                        trailingIcon = { MailIcon(modifier = Modifier.size(18.dp), color = TextSecondary) },
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Phone number", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    RoleInputField(
                        value = uiState.phone,
                        onValueChange = viewModel::onPhoneChanged,
                        placeholder = "+91 9876543210",
                        keyboardType = KeyboardType.Phone,
                        trailingIcon = { PhoneIcon(modifier = Modifier.size(18.dp), color = TextSecondary) },
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Password", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    RoleInputField(
                        value = uiState.password,
                        onValueChange = viewModel::onPasswordChanged,
                        placeholder = "At least 6 characters",
                        isPassword = !uiState.isPasswordVisible,
                        keyboardType = KeyboardType.Password,
                        trailingIcon = {
                            EyeOffIcon(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { viewModel.onTogglePasswordVisibility() },
                                color = TextSecondary,
                            )
                        },
                    )
                    Text(
                        text = if (uiState.password.length >= 6) {
                            "Password length meets minimum requirement"
                        } else {
                            "Minimum 6 characters required"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (uiState.password.length >= 6) TextTeal else TextSecondary,
                    )
                }

                if (isCaregiver) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFF0FDFA),
                        border = BorderStroke(1.dp, Color(0xFF99F6E4)),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "PATIENT CONNECTION (OPTIONAL AT SIGNUP)",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextTeal,
                                letterSpacing = 0.6.sp,
                            )
                            Text(
                                text = "Enter the patient's unique Patient ID (e.g. SF-1003), email, or phone to link immediately.",
                                fontSize = 12.sp,
                                color = TextSecondary,
                                lineHeight = 16.sp,
                            )
                            RoleInputField(
                                value = uiState.patientIdentifier,
                                onValueChange = viewModel::onPatientIdentifierChanged,
                                placeholder = "Patient ID (SF-1003), email or phone",
                            )
                            RoleInputField(
                                value = uiState.relationship,
                                onValueChange = viewModel::onRelationshipChanged,
                                placeholder = "Relationship (e.g. Son, Daughter, Nurse)",
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.onToggleTermsAgreed() }
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RegisterCheckbox(checked = uiState.isTermsAgreed)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "I agree to the Terms of Service and Privacy Policy.",
                        fontSize = 12.sp,
                        color = TextPrimary,
                    )
                }
            }

            if (uiState.errorMessage != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, Color(0xFFFECACA)),
                ) {
                    Text(
                        text = uiState.errorMessage.orEmpty(),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFB91C1C),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
            }

            Button(
                onClick = { viewModel.onCreateAccountClicked(onSuccess = onNavigateAfterRegister) },
                enabled = !uiState.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = if (isCaregiver) "Create caregiver account" else "Create patient account",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        ArrowRightIcon(modifier = Modifier.size(18.dp), color = Color.White)
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFEBF7F5),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(shape = CircleShape, color = Color.White, modifier = Modifier.size(32.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            ShieldCheckIcon(modifier = Modifier.size(16.dp), color = PulseTeal)
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = uiState.privacyBannerText,
                        fontSize = 12.sp,
                        color = TextSecondary,
                        lineHeight = 17.sp,
                    )
                }
            }

            Text(
                text = "Already have an account? Sign in",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clickable { onNavigateLogin(uiState.selectedRole) }
                    .padding(vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun RegisterRoleToggle(
    selectedRole: UserRole,
    onRoleSelected: (UserRole) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFFEAF1F8),
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
            UserRole.entries.forEach { role ->
                val isSelected = role == selectedRole
                val title = if (role == UserRole.PATIENT) "I'm a Patient" else "I'm a Caregiver"
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onRoleSelected(role) },
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) Color.White else Color.Transparent,
                    shadowElevation = if (isSelected) 2.dp else 0.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = title,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) TextPrimary else TextSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RegisterCheckbox(checked: Boolean) {
    Surface(
        modifier = Modifier
            .size(22.dp)
            .border(
                width = 1.5.dp,
                color = if (checked) PrimaryBlue else OrbitLineColor,
                shape = RoundedCornerShape(6.dp),
            ),
        shape = RoundedCornerShape(6.dp),
        color = if (checked) PrimaryBlue else Color.White,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (checked) {
                CheckMarkIcon(modifier = Modifier.size(13.dp), color = Color.White)
            }
        }
    }
}
