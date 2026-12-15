package com.example.simats.ui.medication

import android.Manifest
import android.app.DatePickerDialog
import android.content.Intent
import android.os.Build
import com.example.simats.data.repository.SessionManager
import com.example.simats.ui.components.ClinicalBottomNavBar
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.simats.data.notifications.MedicationReminderScheduler
import com.example.simats.data.repository.DayItem
import com.example.simats.data.repository.DoseStatus
import com.example.simats.data.repository.MedicationItem
import com.example.simats.data.repository.MedicationRepository
import com.example.simats.data.repository.ScheduledDoseItem
import com.example.simats.ui.components.ArrowLeftIcon
import com.example.simats.ui.components.BarChartIcon
import com.example.simats.ui.components.BellIcon
import com.example.simats.ui.components.CheckCircleIcon
import com.example.simats.ui.components.ClockHistoryIcon
import com.example.simats.ui.components.HomeIcon
import com.example.simats.ui.components.PillIcon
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun MedicationReminderScreen(
    viewModel: MedicationViewModel = remember { MedicationViewModel() },
    onNavigateBack: () -> Unit = {},
    onNavigateHome: () -> Unit = {},
    onNavigateHistory: () -> Unit = {},
    onNavigateReports: () -> Unit = {},
    onNavigateAlerts: () -> Unit = {},
    onNavigateProfile: () -> Unit = {},
    onNavigateAddMedication: () -> Unit = {},
    onNavigateEditMedication: (MedicationItem) -> Unit = {},
    onNavigateMedicationHistory: () -> Unit = {},
    onNavigateHealth: () -> Unit = onNavigateReports,
    showBottomBar: Boolean = true,
    isCaregiverMode: Boolean = false,
) {
    val uiState by viewModel.uiState.collectAsState()
    val data = uiState.medicationData
    val context = LocalContext.current

    var selectedDoseForStatus by remember { mutableStateOf<ScheduledDoseItem?>(null) }
    var showReminderPrefsDialog by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    LaunchedEffect(Unit) {
        viewModel.refreshData()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            uiState.globalRemindersEnabled &&
            !MedicationReminderScheduler.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun openCalendarDatePicker() {
        val cal = MedicationRepository.parseIsoToCalendar(uiState.selectedDateIso)
        try {
            DatePickerDialog(
                context,
                { _, year, month, dayOfMonth ->
                    val picked = Calendar.getInstance().apply {
                        set(Calendar.YEAR, year)
                        set(Calendar.MONTH, month)
                        set(Calendar.DAY_OF_MONTH, dayOfMonth)
                    }
                    val iso = try {
                        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(picked.time)
                    } catch (_: Exception) {
                        String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                    }
                    viewModel.selectDate(iso)
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH),
            ).show()
        } catch (_: Exception) {
            viewModel.selectDate(MedicationRepository.todayIsoDate())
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
                .padding(bottom = 74.dp)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header Bar (Back Arrow + Interactive Reminder Bell)
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable { onNavigateBack() },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            ArrowLeftIcon(
                                modifier = Modifier.size(16.dp),
                                color = PrimaryBlue,
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = if (uiState.globalRemindersEnabled) Color.White else Color(0xFFF1F5F9),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable { showReminderPrefsDialog = true },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            BellIcon(
                                modifier = Modifier.size(18.dp),
                                color = if (uiState.globalRemindersEnabled) PrimaryBlue else TextSecondary,
                            )
                        }
                    }
                }

                Text(
                    text = data.categoryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextTeal,
                    letterSpacing = 0.5.sp,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = data.title,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.padding(top = 4.dp),
                    )

                    Surface(
                        shape = CircleShape,
                        color = PrimaryBlue,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable {
                                viewModel.startAddMedication()
                                onNavigateAddMedication()
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = "+", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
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

            if (!uiState.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEE2E2),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = uiState.errorMessage.orEmpty(),
                        fontSize = 12.sp,
                        color = Color(0xFFB91C1C),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            // Interactive Weekly & Monthly Calendar Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Week & Month navigation bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CalendarNavChip(label = "«", onClick = { viewModel.goToPreviousMonth() })
                            CalendarNavChip(label = "‹", onClick = { viewModel.goToPreviousWeek() })
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = data.displayedMonthLabel,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { openCalendarDatePicker() }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                            if (uiState.selectedDateIso != MedicationRepository.todayIsoDate()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = TagBackground,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { viewModel.goToToday() },
                                ) {
                                    Text(
                                        text = "Today",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PrimaryBlue,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CalendarNavChip(label = "›", onClick = { viewModel.goToNextWeek() })
                            CalendarNavChip(label = "»", onClick = { viewModel.goToNextMonth() })
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        data.daysStrip.forEach { dayItem ->
                            DayCalendarPill(
                                day = dayItem,
                                onClick = { viewModel.selectDate(dayItem.isoDate) },
                            )
                        }
                    }
                }
            }

            // Dynamic Today's Schedule / Adherence Progress Card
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
                            text = data.scheduleHeaderTitle,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        Text(
                            text = data.dosesTakenText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = PrimaryBlue,
                        )
                    }

                    LinearProgressIndicator(
                        progress = { data.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = PulseTeal,
                        trackColor = Color(0xFFE2E8F0),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = data.nextReminderText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Normal,
                            color = TextSecondary,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (data.totalDoses > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MiniCountTag(
                                text = "Total: ${data.totalDoses}",
                                bg = Color(0xFFF1F5F9),
                                fg = TextPrimary,
                            )
                            MiniCountTag(
                                text = "Taken: ${data.takenDoses}",
                                bg = Color(0xFFDCFCE7),
                                fg = PulseTeal,
                            )
                            MiniCountTag(
                                text = "Left: ${data.remainingDoses}",
                                bg = Color(0xFFEDF5FF),
                                fg = PrimaryBlue,
                            )
                            if (data.skippedDoses > 0) {
                                MiniCountTag(
                                    text = "Skipped: ${data.skippedDoses}",
                                    bg = Color(0xFFFEF3C7),
                                    fg = Color(0xFFD97706),
                                )
                            }
                            if (data.missedDoses > 0) {
                                MiniCountTag(
                                    text = "Missed: ${data.missedDoses}",
                                    bg = Color(0xFFFEE2E2),
                                    fg = Color(0xFFDC2626),
                                )
                            }
                        }
                    }
                }
            }

            // Dynamic Next Dose Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(enabled = data.hasUpcomingDose) {
                        val upcoming = data.scheduledDoses.firstOrNull { it.medicationId == data.upcomingDoseId }
                        if (upcoming != null) {
                            selectedDoseForStatus = upcoming
                        }
                    },
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (data.hasUpcomingDose) Color(0xFFEDF5FF) else Color(0xFFDCFCE7),
                        ) {
                            Text(
                                text = if (data.hasUpcomingDose) "● Next Dose" else "● Schedule Status",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (data.hasUpcomingDose) PrimaryBlue else PulseTeal,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }

                        Text(
                            text = data.upcomingTime,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryBlue,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = TagBackground,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                PillIcon(
                                    modifier = Modifier.size(20.dp),
                                    color = PrimaryBlue,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = data.upcomingTitle,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = data.upcomingSubtitle,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                color = TextSecondary,
                            )
                        }
                    }

                    Text(
                        text = data.upcomingNote,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                        color = TextSecondary,
                    )
                }
            }

            // Scheduled Medications List for Selected Date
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
                        text = "Medications (${data.scheduledDoses.size})",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFEDF5FF),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onNavigateMedicationHistory() },
                        ) {
                            Text(
                                text = "History",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryBlue,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }

                        Text(
                            text = "Tap to edit",
                            fontSize = 12.sp,
                            color = TextSecondary,
                            modifier = Modifier.clickable {
                                val firstEditable = data.scheduledDoses.firstOrNull { it.medication != null }?.medication
                                    ?: data.allMedications.firstOrNull()
                                if (firstEditable != null) {
                                    viewModel.startEditMedication(firstEditable)
                                    onNavigateEditMedication(firstEditable)
                                }
                            },
                        )
                    }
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
                        if (data.scheduledDoses.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "No medications scheduled for ${MedicationRepository.formatReadableDate(uiState.selectedDateIso)}.",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = "Tap '+' to add a medication or select another date above.",
                                    fontSize = 12.sp,
                                    color = TextSecondary,
                                )
                            }
                        } else {
                            data.scheduledDoses.forEachIndexed { index, dose ->
                                val statusColors = when (dose.status) {
                                    DoseStatus.TAKEN -> Color(0xFFDCFCE7) to PulseTeal
                                    DoseStatus.SKIPPED -> Color(0xFFFEF3C7) to Color(0xFFD97706)
                                    DoseStatus.MISSED -> Color(0xFFFEE2E2) to Color(0xFFDC2626)
                                    DoseStatus.PENDING -> Color(0xFFEDF5FF) to PrimaryBlue
                                }
                                val pillLabel = when (dose.status) {
                                    DoseStatus.TAKEN -> "✓ Taken"
                                    DoseStatus.SKIPPED -> "Skipped"
                                    DoseStatus.MISSED -> "Missed"
                                    DoseStatus.PENDING -> "Take"
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            if (dose.medication != null && !dose.isHistoricalOnly) {
                                                viewModel.startEditMedication(dose.medication)
                                                onNavigateEditMedication(dose.medication)
                                            } else {
                                                selectedDoseForStatus = dose
                                            }
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (dose.status == DoseStatus.PENDING) Color(0xFFF1F5F9) else statusColors.first,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .clickable { selectedDoseForStatus = dose },
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                if (dose.status == DoseStatus.TAKEN) {
                                                    CheckCircleIcon(
                                                        modifier = Modifier.size(20.dp),
                                                        color = PulseTeal,
                                                    )
                                                } else {
                                                    PillIcon(
                                                        modifier = Modifier.size(18.dp),
                                                        color = if (dose.status == DoseStatus.PENDING) TextSecondary else statusColors.second,
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = dose.name,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = TextPrimary,
                                            )
                                            Text(
                                                text = "${dose.subtitleText} · ${dose.scheduledTime}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Normal,
                                                color = TextSecondary,
                                            )
                                            if (dose.status == DoseStatus.TAKEN && !dose.actualTakenTime.isNullOrBlank()) {
                                                Text(
                                                    text = "Taken at ${dose.actualTakenTime}",
                                                    fontSize = 11.sp,
                                                    color = PulseTeal,
                                                    fontWeight = FontWeight.Medium,
                                                )
                                            } else if (dose.medication == null) {
                                                Text(
                                                    text = "Historical record (discontinued)",
                                                    fontSize = 11.sp,
                                                    color = TextSecondary,
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = statusColors.first,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { selectedDoseForStatus = dose },
                                    ) {
                                        Text(
                                            text = pillLabel,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = statusColors.second,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        )
                                    }
                                }

                                if (index < data.scheduledDoses.lastIndex) {
                                    HorizontalDivider(color = OrbitLineColor, thickness = 1.dp)
                                }
                            }
                        }
                    }
                }
            }

            // Add Medication Plan Button
            Surface(
                onClick = {
                    viewModel.startAddMedication()
                    onNavigateAddMedication()
                },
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
                    Text(
                        text = "+ Add new medication",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue,
                    )
                }
            }

            // Medication History Button
            Surface(
                onClick = { onNavigateMedicationHistory() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(23.dp),
                color = Color.White,
                shadowElevation = 1.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "View Medication History",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                }
            }
        }

        if (showBottomBar) {
            ClinicalBottomNavBar(
                selectedTab = DashboardTab.MEDICATIONS,
                onTabSelected = { tab ->
                    viewModel.onTabSelected(tab)
                    when (tab) {
                        DashboardTab.HOME -> onNavigateHome()
                        DashboardTab.HEALTH, DashboardTab.REPORTS -> onNavigateHealth()
                        DashboardTab.HISTORY -> onNavigateHistory()
                        DashboardTab.MEDICATIONS -> Unit
                        DashboardTab.NOTIFICATIONS, DashboardTab.ALERTS -> onNavigateAlerts()
                        DashboardTab.PROFILE -> onNavigateProfile()
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    // Dose Status Action Dialog (Taken, Remind Me Later, Skipped, Missed, Undo)
    val doseTarget = selectedDoseForStatus
    if (doseTarget != null) {
        DoseStatusActionDialog(
            medicationName = doseTarget.name,
            scheduledTime = "${MedicationRepository.formatReadableDate(doseTarget.date)} · ${doseTarget.scheduledTime}",
            currentStatus = doseTarget.status,
            actualTakenTime = doseTarget.actualTakenTime,
            onDismiss = { selectedDoseForStatus = null },
            onSelectStatus = { newStatus ->
                viewModel.updateDoseStatus(doseTarget.medicationId, doseTarget.date, newStatus)
                selectedDoseForStatus = null
            },
            onSnoozeLater = {
                val userEmail = SessionManager.getInstance()?.getSession()?.effectivePatientEmail.orEmpty()
                val snoozeSrc = Intent().apply {
                    putExtra(MedicationReminderScheduler.EXTRA_MED_ID, doseTarget.medicationId)
                    putExtra(MedicationReminderScheduler.EXTRA_USER_EMAIL, userEmail)
                    putExtra(MedicationReminderScheduler.EXTRA_MED_NAME, doseTarget.name)
                    putExtra(MedicationReminderScheduler.EXTRA_MED_DOSAGE, doseTarget.subtitleText)
                    putExtra(MedicationReminderScheduler.EXTRA_MED_TIME, doseTarget.scheduledTime)
                }
                MedicationReminderScheduler.scheduleSnoozeReminder(context, snoozeSrc, snoozeMinutes = 10)
                selectedDoseForStatus = null
            },
        )
    }

    // Reminder Preferences Dialog
    if (showReminderPrefsDialog) {
        Dialog(onDismissRequest = { showReminderPrefsDialog = false }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "Medication Reminders",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enable all reminders",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = "Receive alerts at scheduled medication times even when the app is closed.",
                                fontSize = 12.sp,
                                color = TextSecondary,
                            )
                        }
                        Switch(
                            checked = uiState.globalRemindersEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !MedicationReminderScheduler.hasNotificationPermission(context)
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                viewModel.setGlobalRemindersEnabled(enabled)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PulseTeal,
                            ),
                        )
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !MedicationReminderScheduler.hasNotificationPermission(context)
                    ) {
                        Button(
                            onClick = {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEDF5FF)),
                        ) {
                            Text(
                                text = "Allow Notification Permission",
                                color = PrimaryBlue,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                            )
                        }
                    }

                    Button(
                        onClick = { showReminderPrefsDialog = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    ) {
                        Text(text = "Done", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun DoseStatusActionDialog(
    medicationName: String,
    scheduledTime: String,
    currentStatus: DoseStatus,
    actualTakenTime: String?,
    onDismiss: () -> Unit,
    onSelectStatus: (DoseStatus) -> Unit,
    onSnoozeLater: () -> Unit = {},
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = medicationName,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )
                Text(
                    text = scheduledTime,
                    fontSize = 12.sp,
                    color = TextSecondary,
                )
                if (currentStatus == DoseStatus.TAKEN && !actualTakenTime.isNullOrBlank()) {
                    Text(
                        text = "Recorded taken at: $actualTakenTime",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = PulseTeal,
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = { onSelectStatus(DoseStatus.TAKEN) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PulseTeal),
                ) {
                    Text(text = "✓ Mark as Taken", color = Color.White, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onSnoozeLater,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEDF5FF)),
                ) {
                    Text(text = "⏰ Remind Me Later (10 min)", color = PrimaryBlue, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { onSelectStatus(DoseStatus.SKIPPED) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFEF3C7)),
                ) {
                    Text(text = "Mark as Skipped", color = Color(0xFFD97706), fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { onSelectStatus(DoseStatus.MISSED) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFEE2E2)),
                ) {
                    Text(text = "Mark as Missed", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold)
                }

                if (currentStatus != DoseStatus.PENDING) {
                    Button(
                        onClick = { onSelectStatus(DoseStatus.PENDING) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                        shape = RoundedCornerShape(21.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEDF5FF)),
                    ) {
                        Text(text = "Undo Status (Reset to Pending)", color = PrimaryBlue, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                    shape = RoundedCornerShape(21.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9)),
                ) {
                    Text(text = "Cancel", color = TextSecondary, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun CalendarNavChip(label: String, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = Color(0xFFF1F5F9),
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .clickable { onClick() },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = PrimaryBlue,
            )
        }
    }
}

@Composable
private fun MiniCountTag(text: String, bg: Color, fg: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun DayCalendarPill(
    day: DayItem,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (day.isSelected) PrimaryBlue else if (day.isToday) Color(0xFFEDF5FF) else Color.Transparent,
        modifier = Modifier
            .size(width = 40.dp, height = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() },
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = day.dayOfWeek,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal,
                color = if (day.isSelected) Color.White.copy(alpha = 0.85f) else TextSecondary,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = day.dateNumber.toString(),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = if (day.isSelected) Color.White else if (day.isToday) PrimaryBlue else TextPrimary,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            !day.hasMedications -> Color.Transparent
                            day.isSelected -> Color.White
                            else -> PulseTeal
                        }
                    ),
            )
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
fun MedicationReminderScreenPreview() {
    FallTheme {
        MedicationReminderScreen()
    }
}
