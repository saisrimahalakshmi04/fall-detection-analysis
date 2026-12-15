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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simats.ui.components.ArrowRightIcon
import com.example.simats.ui.components.EyeOffIcon
import com.example.simats.ui.components.MailIcon
import com.example.simats.ui.components.PeopleCareIcon
import com.example.simats.ui.components.SafeFallLogo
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
fun PatientLoginScreen(
    viewModel: LoginViewModel = remember { LoginViewModel(expectedRole = UserRole.PATIENT) },
    onNavigateBack: () -> Unit = {},
    onNavigateRegister: () -> Unit = {},
    onNavigateResetPassword: () -> Unit = {},
    onNavigatePatientDashboard: () -> Unit = {},
) {
    RoleLoginScreenContent(
        role = UserRole.PATIENT,
        viewModel = viewModel,
        onNavigateBack = onNavigateBack,
        onNavigateRegister = onNavigateRegister,
        onNavigateResetPassword = onNavigateResetPassword,
        onNavigateHome = { _ -> onNavigatePatientDashboard() },
    )
}

@Composable
fun CaregiverLoginScreen(
    viewModel: LoginViewModel = remember { LoginViewModel(expectedRole = UserRole.CAREGIVER) },
    onNavigateBack: () -> Unit = {},
    onNavigateRegister: () -> Unit = {},
    onNavigateResetPassword: () -> Unit = {},
    onNavigateCaregiverDashboard: () -> Unit = {},
) {
    RoleLoginScreenContent(
        role = UserRole.CAREGIVER,
        viewModel = viewModel,
        onNavigateBack = onNavigateBack,
        onNavigateRegister = onNavigateRegister,
        onNavigateResetPassword = onNavigateResetPassword,
        onNavigateHome = { _ -> onNavigateCaregiverDashboard() },
    )
}

@Composable
fun LoginScreen(
    viewModel: LoginViewModel = remember { LoginViewModel(expectedRole = UserRole.PATIENT) },
    onNavigateBack: () -> Unit = {},
    onNavigateRegister: () -> Unit = {},
    onNavigateResetPassword: () -> Unit = {},
    onNavigateHome: () -> Unit = {},
) {
    RoleLoginScreenContent(
        role = UserRole.PATIENT,
        viewModel = viewModel,
        onNavigateBack = onNavigateBack,
        onNavigateRegister = onNavigateRegister,
        onNavigateResetPassword = onNavigateResetPassword,
        onNavigateHome = { _ -> onNavigateHome() },
    )
}

@Composable
private fun RoleLoginScreenContent(
    role: UserRole,
    viewModel: LoginViewModel,
    onNavigateBack: () -> Unit,
    onNavigateRegister: () -> Unit,
    onNavigateResetPassword: () -> Unit,
    onNavigateHome: (UserRole) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()
    val isCaregiver = role == UserRole.CAREGIVER
    val accent = if (isCaregiver) PulseTeal else PrimaryBlue
    val badgeBg = if (isCaregiver) Color(0xFFE6FAF7) else Color(0xFFEBF3FE)
    val eyebrowText = if (isCaregiver) "CAREGIVER PORTAL" else "PATIENT PORTAL"
    val headingText = if (isCaregiver) "Caregiver Login" else "Patient Login"
    val subtitleText = if (isCaregiver) {
        "Sign in with your caregiver credentials to monitor linked patient health, GPS, and fall alerts."
    } else {
        "Sign in with your patient credentials to access your health readings, reminders, and fall recordings."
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
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                TopBackBar(
                    onNavigateBack = onNavigateBack,
                    showBell = false,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = badgeBg,
                        ) {
                            Text(
                                text = eyebrowText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isCaregiver) TextTeal else PrimaryBlue,
                                letterSpacing = 0.6.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = headingText,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                    }

                    SafeFallLogo(
                        size = 56.dp,
                        cornerRadius = 15.dp,
                        elevation = 4.dp,
                        innerPadding = 2.dp,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = subtitleText,
                    fontSize = 14.sp,
                    color = TextSecondary,
                    lineHeight = 20.sp,
                )
            }

            // Role Identity Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(1.dp, OrbitLineColor),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = badgeBg,
                        modifier = Modifier.size(42.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isCaregiver) {
                                PeopleCareIcon(modifier = Modifier.size(22.dp), color = accent)
                            } else {
                                UserCircleIcon(modifier = Modifier.size(22.dp), color = accent)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isCaregiver) "Caregiver Account Verification" else "Patient Account Verification",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        Text(
                            text = if (isCaregiver) {
                                "Only accounts registered as Caregiver can enter."
                            } else {
                                "Only accounts registered as Patient can enter."
                            },
                            fontSize = 12.sp,
                            color = TextSecondary,
                        )
                    }
                }
            }

            // Input Fields Form
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Email address or phone number",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                    RoleInputField(
                        value = uiState.email,
                        onValueChange = viewModel::onEmailChanged,
                        placeholder = "name@example.com or phone number",
                        keyboardType = KeyboardType.Email,
                        trailingIcon = {
                            MailIcon(modifier = Modifier.size(18.dp), color = TextSecondary)
                        },
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Password",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                    RoleInputField(
                        value = uiState.password,
                        onValueChange = viewModel::onPasswordChanged,
                        placeholder = "Enter your password",
                        isPassword = !uiState.isPasswordVisible,
                        keyboardType = KeyboardType.Password,
                        trailingIcon = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clickable { viewModel.onTogglePasswordVisibility() }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = if (uiState.isPasswordVisible) "Hide" else "Show",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accent,
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                EyeOffIcon(
                                    modifier = Modifier.size(16.dp),
                                    color = TextSecondary,
                                )
                            }
                        },
                    )
                }

                Text(
                    text = "Forgot password?",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    modifier = Modifier
                        .align(Alignment.End)
                        .clickable { onNavigateResetPassword() }
                        .padding(vertical = 2.dp),
                )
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
                onClick = { viewModel.onSignInClicked(onSuccess = onNavigateHome) },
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
                            text = if (isCaregiver) "Sign in as Caregiver" else "Sign in as Patient",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        ArrowRightIcon(modifier = Modifier.size(18.dp), color = Color.White)
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (isCaregiver) {
                        "Need a caregiver account? Register here"
                    } else {
                        "New patient? Create your account"
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clickable { onNavigateRegister() }
                        .padding(vertical = 6.dp),
                )

                Text(
                    text = "Switch role (Patient / Caregiver)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary,
                    modifier = Modifier
                        .clickable { onNavigateBack() }
                        .padding(vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
internal fun RoleInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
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
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 14.sp,
                        color = Color(0xFF94A3B8),
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    cursorBrush = SolidColor(PrimaryBlue),
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                    visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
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
