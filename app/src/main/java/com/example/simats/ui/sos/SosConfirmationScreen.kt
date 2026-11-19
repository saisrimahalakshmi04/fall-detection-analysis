package com.example.simats.ui.sos

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simats.data.repository.ContactDeliveryState
import com.example.simats.ui.components.CheckCircleIcon
import com.example.simats.ui.components.DoubleCheckIcon
import com.example.simats.ui.components.InfoCircleIcon
import com.example.simats.ui.components.LocationPinIcon
import com.example.simats.ui.components.PhoneIcon
import com.example.simats.ui.components.TopBackBar
import com.example.simats.ui.components.WarningTriangleIcon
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
fun SosConfirmationScreen(
    viewModel: SosConfirmationViewModel = remember { SosConfirmationViewModel() },
    onNavigateBack: () -> Unit = {},
    onNavigateContacts: () -> Unit = {},
    onNavigateLocation: () -> Unit = {},
    onNavigateHome: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val data = uiState.confirmationData
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.refreshContacts()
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

            if (uiState.isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = PrimaryBlue,
                    trackColor = Color(0xFFE2E8F0),
                )
            }

            // Alert Confirmation Hero Card (Exact existing design)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFFFFF1F2),
                shadowElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFFFE4E6),
                        ) {
                            Text(
                                text = "● ${data.emergencyTagText}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE11D48),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }

                        if (data.hasConfirmedDelivery) {
                            CheckCircleIcon(
                                modifier = Modifier.size(24.dp),
                                color = PulseTeal,
                            )
                        } else {
                            WarningTriangleIcon(
                                modifier = Modifier.size(24.dp),
                                color = Color(0xFFDC2626),
                            )
                        }
                    }

                    Text(
                        text = data.headline,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )

                    Text(
                        text = data.description,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        color = TextSecondary,
                        lineHeight = 18.sp,
                    )
                }
            }

            // Dynamic Saved Emergency Contacts Checklist Card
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
                    if (data.caregivers.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "No emergency contacts added. Please add emergency contacts in your profile.",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary,
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp,
                            )
                        }
                    } else {
                        data.caregivers.forEach { caregiver ->
                            val (iconBg, statusColor) = when (caregiver.deliveryState) {
                                ContactDeliveryState.DELIVERED -> Color(0xFFDCFCE7) to PulseTeal
                                ContactDeliveryState.SENDING -> Color(0xFFEDF5FF) to PrimaryBlue
                                ContactDeliveryState.PENDING -> Color(0xFFF1F5F9) to TextSecondary
                                ContactDeliveryState.FAILED -> Color(0xFFFEE2E2) to Color(0xFFDC2626)
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (caregiver.phoneNumber.isNotBlank()) {
                                            val dialUri = Uri.parse("tel:${caregiver.phoneNumber.replace(" ", "")}")
                                            context.startActivity(Intent(Intent.ACTION_DIAL, dialUri))
                                        }
                                    }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = iconBg,
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            when (caregiver.deliveryState) {
                                                ContactDeliveryState.DELIVERED -> DoubleCheckIcon(
                                                    modifier = Modifier.size(20.dp),
                                                    color = statusColor,
                                                )
                                                ContactDeliveryState.FAILED -> WarningTriangleIcon(
                                                    modifier = Modifier.size(18.dp),
                                                    color = statusColor,
                                                )
                                                else -> PhoneIcon(
                                                    modifier = Modifier.size(18.dp),
                                                    color = statusColor,
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = caregiver.name,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary,
                                        )
                                        Text(
                                            text = caregiver.role,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Normal,
                                            color = TextSecondary,
                                        )
                                        if (caregiver.phoneNumber.isNotBlank()) {
                                            Text(
                                                text = caregiver.phoneNumber,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = PrimaryBlue,
                                            )
                                        }
                                        if (caregiver.statusDetail.isNotBlank()) {
                                            Text(
                                                text = caregiver.statusDetail,
                                                fontSize = 10.sp,
                                                color = if (caregiver.deliveryState == ContactDeliveryState.FAILED) Color(0xFFDC2626) else TextSecondary,
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Text(
                                    text = caregiver.statusText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor,
                                )
                            }

                            HorizontalDivider(color = OrbitLineColor, thickness = 1.dp)
                        }
                    }

                    Text(
                        text = data.eventIdText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                        color = TextSecondary,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }

            // Safety Advice Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFFEF3C7),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InfoCircleIcon(
                        modifier = Modifier.size(18.dp),
                        color = PrimaryBlue,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = data.safetyAdviceText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                        color = TextSecondary,
                        lineHeight = 16.sp,
                    )
                }
            }

            // Primary Button ("View emergency contacts")
            Button(
                onClick = onNavigateContacts,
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
                    PhoneIcon(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (data.caregivers.isEmpty()) "Add emergency contacts" else "View emergency contacts",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }
            }

            // Secondary Button ("View shared location")
            Surface(
                onClick = onNavigateLocation,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFFEDF5FF),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    LocationPinIcon(
                        modifier = Modifier.size(18.dp),
                        color = PrimaryBlue,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "View shared location",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PrimaryBlue,
                    )
                }
            }

            // Honest Delivery Status Notice
            if (data.footerNoticeText.isNotBlank()) {
                Text(
                    text = data.footerNoticeText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Normal,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun SosConfirmationScreenPreview() {
    FallTheme {
        SosConfirmationScreen()
    }
}
