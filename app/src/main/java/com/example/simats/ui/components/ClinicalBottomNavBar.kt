package com.example.simats.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simats.ui.dashboard.DashboardTab
import com.example.simats.ui.theme.PrimaryBlue
import com.example.simats.ui.theme.TextSecondary

/**
 * Patient Bottom Navigation Bar:
 * Strictly displays the 5 patient sections:
 * Home · Health · Medications · Notifications · Profile
 */
@Composable
fun ClinicalBottomNavBar(
    selectedTab: DashboardTab,
    onTabSelected: (DashboardTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activePatientTab = when (selectedTab) {
        DashboardTab.HEALTH, DashboardTab.REPORTS, DashboardTab.HISTORY -> DashboardTab.HEALTH
        DashboardTab.NOTIFICATIONS, DashboardTab.ALERTS -> DashboardTab.NOTIFICATIONS
        else -> selectedTab
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.White,
        shadowElevation = 10.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(0xFFE2E8F0)),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ClinicalNavItem(
                    label = "Home",
                    isSelected = activePatientTab == DashboardTab.HOME,
                    onClick = { onTabSelected(DashboardTab.HOME) },
                    icon = { color ->
                        HomeIcon(modifier = Modifier.size(20.dp), color = color)
                    },
                )
                ClinicalNavItem(
                    label = "Health",
                    isSelected = activePatientTab == DashboardTab.HEALTH,
                    onClick = { onTabSelected(DashboardTab.HEALTH) },
                    icon = { color ->
                        EcgPulseIcon(modifier = Modifier.size(20.dp), color = color)
                    },
                )
                ClinicalNavItem(
                    label = "Medications",
                    isSelected = activePatientTab == DashboardTab.MEDICATIONS,
                    onClick = { onTabSelected(DashboardTab.MEDICATIONS) },
                    icon = { color ->
                        PillIcon(modifier = Modifier.size(20.dp), color = color)
                    },
                )
                ClinicalNavItem(
                    label = "Alerts",
                    isSelected = activePatientTab == DashboardTab.NOTIFICATIONS,
                    onClick = { onTabSelected(DashboardTab.NOTIFICATIONS) },
                    icon = { color ->
                        BellIcon(modifier = Modifier.size(20.dp), color = color)
                    },
                )
                ClinicalNavItem(
                    label = "Profile",
                    isSelected = activePatientTab == DashboardTab.PROFILE,
                    onClick = { onTabSelected(DashboardTab.PROFILE) },
                    icon = { color ->
                        UserCircleIcon(modifier = Modifier.size(20.dp), color = color)
                    },
                )
            }
        }
    }
}

@Composable
private fun ClinicalNavItem(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val activeColor = if (isSelected) PrimaryBlue else TextSecondary
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (isSelected) PrimaryBlue.copy(alpha = 0.08f) else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        icon(activeColor)
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = activeColor,
            maxLines = 1,
        )
    }
}
