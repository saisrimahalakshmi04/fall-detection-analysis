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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simats.ui.components.EyeOffIcon
import com.example.simats.ui.components.MailIcon
import com.example.simats.ui.components.ShieldCheckIcon
import com.example.simats.ui.components.TopBackBar
import com.example.simats.ui.theme.BackgroundEnd
import com.example.simats.ui.theme.BackgroundMiddle
import com.example.simats.ui.theme.BackgroundStart
import com.example.simats.ui.theme.OrbitLineColor
import com.example.simats.ui.theme.PrimaryBlue
import com.example.simats.ui.theme.TextPrimary
import com.example.simats.ui.theme.TextSecondary
import com.example.simats.ui.theme.TextTeal

@Composable
fun ResetPasswordScreen(
    viewModel: ResetPasswordViewModel = remember { ResetPasswordViewModel() },
    onNavigateBack: () -> Unit = {},
    onNavigateLogin: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()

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
            TopBackBar(onNavigateBack = onNavigateBack, showBell = false)

            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "SECURE ACCOUNT RECOVERY",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextTeal,
                    letterSpacing = 0.5.sp,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Reset your password",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Enter your registered email address, generate a verification code, and choose a new password.",
                    fontSize = 14.sp,
                    color = TextSecondary,
                    lineHeight = 20.sp,
                )
            }

            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Registered email address", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                RoleInputField(
                    value = uiState.email,
                    onValueChange = viewModel::onEmailChanged,
                    placeholder = "name@example.com",
                    keyboardType = KeyboardType.Email,
                    trailingIcon = { MailIcon(modifier = Modifier.size(18.dp), color = TextSecondary) },
                )
            }

            OutlinedButton(
                onClick = viewModel::onRequestCode,
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, PrimaryBlue),
            ) {
                Text(
                    text = if (uiState.codeRequested) "Resend verification code" else "Send verification code",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PrimaryBlue,
                )
            }

            if (uiState.infoMessage != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFEBF7F5),
                    border = BorderStroke(1.dp, Color(0xFF99F6E4)),
                ) {
                    Text(
                        text = uiState.infoMessage.orEmpty(),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextTeal,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            if (uiState.codeRequested) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Enter 6-digit verification code",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        uiState.codeDigits.forEachIndexed { index, digit ->
                            Surface(
                                modifier = Modifier
                                    .size(width = 46.dp, height = 52.dp)
                                    .border(
                                        width = if (index == uiState.selectedDigitIndex) 2.dp else 1.dp,
                                        color = if (index == uiState.selectedDigitIndex) PrimaryBlue else OrbitLineColor,
                                        shape = RoundedCornerShape(12.dp),
                                    ),
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    BasicTextField(
                                        value = digit,
                                        onValueChange = { viewModel.onDigitChanged(index, it) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        textStyle = TextStyle(
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary,
                                            textAlign = TextAlign.Center,
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("New password", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    RoleInputField(
                        value = uiState.newPassword,
                        onValueChange = viewModel::onNewPasswordChanged,
                        placeholder = "Minimum 6 characters",
                        isPassword = !uiState.isNewPasswordVisible,
                        keyboardType = KeyboardType.Password,
                        trailingIcon = {
                            EyeOffIcon(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { viewModel.onToggleNewPasswordVisibility() },
                                color = TextSecondary,
                            )
                        },
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Confirm new password", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    RoleInputField(
                        value = uiState.confirmPassword,
                        onValueChange = viewModel::onConfirmPasswordChanged,
                        placeholder = "Re-enter password",
                        isPassword = !uiState.isConfirmPasswordVisible,
                        keyboardType = KeyboardType.Password,
                        trailingIcon = {
                            EyeOffIcon(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { viewModel.onToggleConfirmPasswordVisibility() },
                                color = TextSecondary,
                            )
                        },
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
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            Button(
                onClick = { viewModel.onResetPasswordClicked(onSuccess = onNavigateLogin) },
                enabled = !uiState.isLoading,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ShieldCheckIcon(modifier = Modifier.size(18.dp), color = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Verify & reset password",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}
