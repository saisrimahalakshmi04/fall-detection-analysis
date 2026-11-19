package com.example.simats.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simats.ui.components.ArrowLeftIcon
import com.example.simats.ui.components.ArrowRightIcon
import com.example.simats.ui.components.EyeOffIcon
import com.example.simats.ui.components.LocationPinIcon
import com.example.simats.ui.components.MailIcon
import com.example.simats.ui.components.TopBackBar
import com.example.simats.ui.theme.BackgroundEnd
import com.example.simats.ui.theme.BackgroundMiddle
import com.example.simats.ui.theme.BackgroundStart
import com.example.simats.ui.theme.FallTheme
import com.example.simats.ui.theme.OrbitLineColor
import com.example.simats.ui.theme.PrimaryBlue
import com.example.simats.ui.theme.PulseTeal
import com.example.simats.ui.theme.TextPrimary
import com.example.simats.ui.theme.TextSecondary
import com.example.simats.ui.theme.TextTeal

@Composable
fun RegisterScreen(
    viewModel: RegisterViewModel = remember { RegisterViewModel() },
    onNavigateBack: () -> Unit = {},
    onNavigateLogin: () -> Unit = {},
    onNavigateHome: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()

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
                    text = "A SAFER EVERYDAY STARTS HERE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextTeal,
                    letterSpacing = 0.5.sp,
                )

                Text(
                    text = "Create your account",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    modifier = Modifier.padding(top = 4.dp),
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "A secure space for you and the people who care about you.",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    color = TextSecondary,
                    lineHeight = 20.sp,
                )
            }

            // Segmented Role Toggle ("I'm a patient" / "I'm a caregiver")
            RegisterRoleToggle(
                selectedRole = uiState.selectedRole,
                onRoleSelected = viewModel::onRoleSelected,
            )

            // Registration Form Fields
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

                // Email Input
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Email address",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                    CustomInputField(
                        value = uiState.email,
                        onValueChange = viewModel::onEmailChanged,
                        trailingIcon = {
                            MailIcon(
                                modifier = Modifier.size(18.dp),
                                color = TextSecondary,
                            )
                        },
                    )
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
                        value = uiState.phone,
                        onValueChange = viewModel::onPhoneChanged,
                    )
                }

                // Password Input
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Password",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                    CustomInputField(
                        value = uiState.password,
                        onValueChange = viewModel::onPasswordChanged,
                        isPassword = !uiState.isPasswordVisible,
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
                        text = uiState.passwordValidationText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextTeal,
                    )
                }

                // Terms and Conditions Checkbox Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CustomCheckbox(
                        checked = uiState.isTermsAgreed,
                        onCheckedChange = { viewModel.onToggleTermsAgreed() },
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "I agree to the Terms of Service and Privacy Policy.",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                        color = TextPrimary,
                    )
                }
            }

            // Create Account Button
            Button(
                onClick = { viewModel.onCreateAccountClicked(onSuccess = onNavigateHome) },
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
                        text = "Create account",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }
            }
            if (uiState.errorMessage != null) {
                Text(
                    text = uiState.errorMessage!!,
                    color = Color.Red,
                    fontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth()
                )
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

            // Footer Link ("Already have an account? Sign in")
            Text(
                text = "Already have an account? Sign in",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = PrimaryBlue,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clickable { onNavigateLogin() }
                    .padding(vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun RegisterRoleToggle(
    selectedRole: UserRole,
    onRoleSelected: (UserRole) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFFEAF1F8),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
        ) {
            UserRole.entries.forEach { role ->
                val isSelected = role == selectedRole
                val title = if (role == UserRole.PATIENT) "I'm a patient" else "I'm a caregiver"

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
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
                            color = if (isSelected) PrimaryBlue else TextSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .size(20.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable { onCheckedChange(!checked) },
        shape = RoundedCornerShape(6.dp),
        color = if (checked) PrimaryBlue else Color.White,
        border = BorderStroke(1.5.dp, if (checked) PrimaryBlue else OrbitLineColor),
    ) {
        if (checked) {
            Box(contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size(12.dp)) {
                    val w = size.width
                    val h = size.height
                    val checkPath = Path().apply {
                        moveTo(w * 0.2f, h * 0.5f)
                        lineTo(w * 0.45f, h * 0.75f)
                        lineTo(w * 0.85f, h * 0.25f)
                    }
                    drawPath(
                        path = checkPath,
                        color = Color.White,
                        style = Stroke(width = w * 0.18f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomInputField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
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

@Preview(showBackground = true)
@Composable
fun RegisterScreenPreview() {
    FallTheme {
        RegisterScreen()
    }
}
