package com.example.simats.ui.result

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simats.data.repository.DetectionResultData
import com.example.simats.ui.components.AiSparkleIcon
import com.example.simats.ui.components.BarChartIcon
import com.example.simats.ui.components.BellIcon
import com.example.simats.ui.components.CheckMarkIcon
import com.example.simats.ui.components.ClockHistoryIcon
import com.example.simats.ui.components.DiamondHeartIcon
import com.example.simats.ui.components.EcgPulseIcon
import com.example.simats.ui.components.HomeIcon
import com.example.simats.ui.components.LocationPinIcon
import com.example.simats.ui.components.SirenAlertIcon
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
fun DetectionResultScreen(
    viewModel: DetectionResultViewModel = remember { DetectionResultViewModel() },
    onNavigateBack: () -> Unit = {},
    onNavigateEmergency: () -> Unit = {},
    onNavigateHome: () -> Unit = {},
    onBottomTabSelected: (DashboardTab) -> Unit = { if (it == DashboardTab.HOME) onNavigateHome() },
) {
    val uiState by viewModel.uiState.collectAsState()
    val data = uiState.resultData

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
                    text = data.resultIdText,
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

            // Warm Cream Alert Hero Card
            AlertHeroCard(data = data)

            // Detection Details Card (Location & AI Confidence)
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
                    // Location Row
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
                                text = data.locationName,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = data.locationAddress,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                color = TextSecondary,
                            )
                        }
                    }

                    HorizontalDivider(color = OrbitLineColor, thickness = 1.dp)

                    // AI Confidence Row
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
                                AiSparkleIcon(
                                    modifier = Modifier.size(20.dp),
                                    color = PrimaryBlue,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = data.aiConfidenceTitle,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = data.aiConfidenceSubtitle,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }

            // Question Prompt Text
            Text(
                text = data.questionPrompt,
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 8.dp),
            )

            // Primary Red Button ("I need help")
            Button(
                onClick = { viewModel.onNeedHelpClicked(onComplete = onNavigateEmergency) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFDC2626),
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 2.dp,
                ),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    SirenAlertIcon(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "I need help",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }

            // Secondary Button ("I'm okay · Dismiss alert")
            Surface(
                onClick = { viewModel.onDismissAlertClicked(onComplete = onNavigateHome) },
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
                    CheckMarkIcon(
                        modifier = Modifier.size(18.dp),
                        color = PrimaryBlue,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "I'm okay · Dismiss alert",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue,
                    )
                }
            }
        }

        // Bottom Navigation Bar
        DashboardBottomNavBar(
            selectedTab = DashboardTab.ALERTS,
            onTabSelected = { tab ->
                viewModel.onTabSelected(tab)
                onBottomTabSelected(tab)
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun AlertHeroCard(
    data: DetectionResultData,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFFFFF7ED),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top Warning Tag
            Surface(
                shape = CircleShape,
                color = Color(0xFFFEF3C7),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(
                    text = "● ${data.warningTag}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFD97706),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }

            // Central Orbital Warning Graphic
            Box(
                modifier = Modifier.size(150.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val radius = size.minDimension / 2.3f
                    drawCircle(
                        color = Color(0xFFFDE68A),
                        radius = radius,
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }

                Surface(
                    modifier = Modifier.size(76.dp),
                    shape = CircleShape,
                    color = Color.White,
                    shadowElevation = 6.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        WarningTriangleIcon(
                            modifier = Modifier.size(38.dp),
                            color = Color(0xFFDC2626),
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-10).dp, y = 14.dp)
                        .size(34.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White,
                    shadowElevation = 4.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        EcgPulseIcon(
                            modifier = Modifier.size(18.dp),
                            color = PulseTeal,
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = 10.dp, y = (-14).dp)
                        .size(30.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White,
                    shadowElevation = 4.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        DiamondHeartIcon(
                            modifier = Modifier.size(16.dp),
                            color = PrimaryBlue,
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = data.headline,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = data.description,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp,
                )
            }
        }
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
fun DetectionResultScreenPreview() {
    FallTheme {
        DetectionResultScreen()
    }
}
