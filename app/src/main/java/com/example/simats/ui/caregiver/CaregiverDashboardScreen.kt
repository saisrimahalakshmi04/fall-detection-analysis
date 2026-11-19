package com.example.simats.ui.caregiver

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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simats.ui.components.ArrowRightIcon
import com.example.simats.ui.components.BarChartIcon
import com.example.simats.ui.components.BellIcon
import com.example.simats.ui.components.ChevronRightIcon
import com.example.simats.ui.components.ClockHistoryIcon
import com.example.simats.ui.components.DiamondHeartIcon
import com.example.simats.ui.components.EcgPulseIcon
import com.example.simats.ui.components.HomeIcon
import com.example.simats.ui.components.LocationPinIcon
import com.example.simats.ui.components.PillIcon
import com.example.simats.ui.components.TopBackBar
import com.example.simats.ui.components.UserCircleIcon
import com.example.simats.ui.components.WarningTriangleIcon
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

@Composable
fun CaregiverDashboardScreen(
    viewModel: CaregiverDashboardViewModel = remember { CaregiverDashboardViewModel() },
    onNavigateBack: () -> Unit = {},
    onNavigateReviewAlert: () -> Unit = {},
    onNavigateLocation: () -> Unit = {},
    onNavigateLiveLocation: () -> Unit = onNavigateLocation,
    onNavigateHealthSummary: () -> Unit = {},
    onBottomTabSelected: (DashboardTab) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val summary = uiState.caregiverSummary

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
                    onNavigateBack = onNavigateBack,
                    showBell = true,
                )

                Text(
                    text = summary.categoryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextTeal,
                    letterSpacing = 0.5.sp,
                )

                Text(
                    text = "Hello, ${summary.caregiverName}",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            // Patient Info Header Card
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = TagBackground,
                        modifier = Modifier.size(46.dp),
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
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        Text(
                            text = summary.patientRelation,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Normal,
                            color = TextSecondary,
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color(0xFFFFE4E6),
                ) {
                    Text(
                        text = "● ${summary.emergencyTagText}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFE11D48),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            // Soft Pink Emergency Alert Check-In Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFFFFF1F2),
                shadowElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WarningTriangleIcon(
                            modifier = Modifier.size(24.dp),
                            color = Color(0xFFDC2626),
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = summary.alertTitle,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = summary.alertSubtitle,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                color = TextSecondary,
                            )
                        }
                    }

                    Button(
                        onClick = onNavigateReviewAlert,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFDC2626),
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
                                text = "Review alert & check in",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                }
            }

            // Vitals Stats Row (Heart rate & SpO2)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Heart Rate Card
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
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
                                fontWeight = FontWeight.Normal,
                                color = TextSecondary,
                            )
                            EcgPulseIcon(
                                modifier = Modifier.size(16.dp),
                                color = PulseTeal,
                            )
                        }

                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = summary.heartRate,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = " ${summary.heartRateUnit}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                color = TextSecondary,
                                modifier = Modifier.padding(bottom = 3.dp),
                            )
                        }

                        Text(
                            text = summary.heartRateSubtitle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = PulseTeal,
                        )
                    }
                }

                // SpO2 Card
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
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
                                text = "SpO₂",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                color = TextSecondary,
                            )
                            DiamondHeartIcon(
                                modifier = Modifier.size(16.dp),
                                color = PulseTeal,
                            )
                        }

                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = summary.spO2,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = " ${summary.spO2Unit}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                color = TextSecondary,
                                modifier = Modifier.padding(bottom = 3.dp),
                            )
                        }

                        Text(
                            text = summary.spO2Subtitle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = PulseTeal,
                        )
                    }
                }
            }

            // Care Overview Section
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Care overview",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )

                    Text(
                        text = "Health summary",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue,
                        modifier = Modifier.clickable { /* Handle summary */ },
                    )
                }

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
                        // At Home Location Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateLocation() },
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
                                        LocationPinIcon(
                                            modifier = Modifier.size(20.dp),
                                            color = PrimaryBlue,
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column {
                                    Text(
                                        text = summary.locationTitle,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                    )
                                    Text(
                                        text = summary.locationSubtitle,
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

                        // Medication Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFDCFCE7),
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        PillIcon(
                                            modifier = Modifier.size(20.dp),
                                            color = PulseTeal,
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column {
                                    Text(
                                        text = summary.medicationTitle,
                                        fontSize = 14.sp,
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

                            ChevronRightIcon(
                                modifier = Modifier.size(18.dp),
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }

            // Demo Disclaimer Subtext
            Text(
                text = summary.demoNoticeText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 16.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
            )
        }

        // Bottom Navigation Bar
        DashboardBottomNavBar(
            selectedTab = DashboardTab.HOME,
            onTabSelected = { tab ->
                viewModel.onTabSelected(tab)
                onBottomTabSelected(tab)
            },
            modifier = Modifier.align(Alignment.BottomCenter),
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
fun CaregiverDashboardScreenPreview() {
    FallTheme {
        CaregiverDashboardScreen()
    }
}
