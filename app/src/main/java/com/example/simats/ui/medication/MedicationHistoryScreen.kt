package com.example.simats.ui.medication

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simats.data.repository.DoseStatus
import com.example.simats.data.repository.HistoryRangeFilter
import com.example.simats.data.repository.HistoryStatusFilter
import com.example.simats.data.repository.MedicationDoseLog
import com.example.simats.data.repository.MedicationRepository
import com.example.simats.ui.components.CheckCircleIcon
import com.example.simats.ui.components.PillIcon
import com.example.simats.ui.components.TopBackBar
import com.example.simats.ui.theme.BackgroundEnd
import com.example.simats.ui.theme.BackgroundMiddle
import com.example.simats.ui.theme.BackgroundStart
import com.example.simats.ui.theme.OrbitLineColor
import com.example.simats.ui.theme.PrimaryBlue
import com.example.simats.ui.theme.PulseTeal
import com.example.simats.ui.theme.TextPrimary
import com.example.simats.ui.theme.TextSecondary
import com.example.simats.ui.theme.TextTeal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun MedicationHistoryScreen(
    viewModel: MedicationViewModel,
    onNavigateBack: () -> Unit,
    onJumpToDateOnCalendar: (String) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()
    val records = uiState.filteredHistory
    val context = LocalContext.current

    var selectedLogForAction by remember { mutableStateOf<MedicationDoseLog?>(null) }

    fun openDatePicker(initialIso: String, onPicked: (String) -> Unit) {
        val cal = MedicationRepository.parseIsoToCalendar(initialIso)
        try {
            DatePickerDialog(
                context,
                { _, year, month, dayOfMonth ->
                    val picked = Calendar.getInstance().apply {
                        set(Calendar.YEAR, year)
                        set(Calendar.MONTH, month)
                        set(Calendar.DAY_OF_MONTH, dayOfMonth)
                    }
                    val formatted = try {
                        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(picked.time)
                    } catch (_: Exception) {
                        String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                    }
                    onPicked(formatted)
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH),
            ).show()
        } catch (_: Exception) {
            onPicked(MedicationRepository.todayIsoDate())
        }
    }

    val takenCount = records.count { it.status == DoseStatus.TAKEN }
    val skippedCount = records.count { it.status == DoseStatus.SKIPPED }
    val missedCount = records.count { it.status == DoseStatus.MISSED }
    val adherencePct = if (records.isNotEmpty()) (takenCount * 100) / records.size else 0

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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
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
                    Text(
                        text = "MEDICATION HISTORY",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextTeal,
                        letterSpacing = 0.5.sp,
                    )
                    Text(
                        text = "Past dose records",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFEDF5FF),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            openDatePicker(uiState.selectedDateIso) { pickedIso ->
                                viewModel.selectDate(pickedIso)
                                onJumpToDateOnCalendar(pickedIso)
                            }
                        },
                ) {
                    Text(
                        text = "Pick Date",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            // Date Range Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HistoryRangeFilter.values().forEach { range ->
                    val isSelected = uiState.historyRange == range
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) PrimaryBlue else Color.White,
                        shadowElevation = 1.dp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { viewModel.setHistoryRange(range) },
                    ) {
                        Text(
                            text = range.label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color.White else TextSecondary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            // Custom Date Range Pickers
            if (uiState.historyRange == HistoryRangeFilter.CUSTOM) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    shadowElevation = 1.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "From Date", fontSize = 11.sp, color = TextSecondary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFF8FAFC),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        openDatePicker(uiState.customStartDate) { picked ->
                                            viewModel.setCustomDateRange(picked, uiState.customEndDate)
                                        }
                                    },
                            ) {
                                Text(
                                    text = uiState.customStartDate,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryBlue,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "To Date", fontSize = 11.sp, color = TextSecondary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFF8FAFC),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        openDatePicker(uiState.customEndDate) { picked ->
                                            viewModel.setCustomDateRange(uiState.customStartDate, picked)
                                        }
                                    },
                            ) {
                                Text(
                                    text = uiState.customEndDate,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryBlue,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Status Filter Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HistoryStatusFilter.values().forEach { statusFilter ->
                    val selected = uiState.historyStatusFilter == statusFilter
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) Color(0xFFEDF5FF) else Color.White,
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                width = 1.dp,
                                color = if (selected) PrimaryBlue else Color(0xFFE2E8F0),
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { viewModel.setHistoryStatusFilter(statusFilter) },
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = statusFilter.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) PrimaryBlue else TextSecondary,
                            )
                        }
                    }
                }
            }

            // Summary Stats Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                ) {
                    HistoryStatBadge(value = "$takenCount", label = "Taken", color = PulseTeal)
                    HistoryStatBadge(value = "$skippedCount", label = "Skipped", color = Color(0xFFD97706))
                    HistoryStatBadge(value = "$missedCount", label = "Missed", color = Color(0xFFDC2626))
                    HistoryStatBadge(value = "$adherencePct%", label = "Adherence", color = PrimaryBlue)
                }
            }

            // Records List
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
                    if (records.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "No medication records found",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = "Try choosing a different date range or status filter.",
                                fontSize = 12.sp,
                                color = TextSecondary,
                            )
                        }
                    } else {
                        records.forEachIndexed { index, log ->
                            val statusBg = when (log.status) {
                                DoseStatus.TAKEN -> Color(0xFFDCFCE7)
                                DoseStatus.SKIPPED -> Color(0xFFFEF3C7)
                                DoseStatus.MISSED -> Color(0xFFFEE2E2)
                                DoseStatus.PENDING -> Color(0xFFF1F5F9)
                            }
                            val statusFg = when (log.status) {
                                DoseStatus.TAKEN -> PulseTeal
                                DoseStatus.SKIPPED -> Color(0xFFD97706)
                                DoseStatus.MISSED -> Color(0xFFDC2626)
                                DoseStatus.PENDING -> TextSecondary
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { selectedLogForAction = log }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = statusBg,
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (log.status == DoseStatus.TAKEN) {
                                                CheckCircleIcon(
                                                    modifier = Modifier.size(18.dp),
                                                    color = statusFg,
                                                )
                                            } else {
                                                PillIcon(
                                                    modifier = Modifier.size(18.dp),
                                                    color = statusFg,
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = log.medicationName,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary,
                                        )
                                        Text(
                                            text = buildList {
                                                if (log.dosage.isNotBlank()) add(log.dosage)
                                                if (log.tabletCount.isNotBlank()) add(log.tabletCount)
                                                add("Scheduled ${log.scheduledTime}")
                                            }.joinToString(" · "),
                                            fontSize = 12.sp,
                                            color = TextSecondary,
                                        )
                                        Text(
                                            text = buildString {
                                                append(MedicationRepository.formatReadableDate(log.date))
                                                if (!log.actualTakenTime.isNullOrBlank() && log.status == DoseStatus.TAKEN) {
                                                    append(" · Taken ${log.actualTakenTime}")
                                                }
                                            },
                                            fontSize = 11.sp,
                                            color = if (log.status == DoseStatus.TAKEN) PulseTeal else TextSecondary,
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = statusBg,
                                ) {
                                    Text(
                                        text = log.status.label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = statusFg,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            if (index < records.lastIndex) {
                                HorizontalDivider(color = OrbitLineColor, thickness = 1.dp)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // Allow updating/undoing status for a historical entry
    val activeLog = selectedLogForAction
    if (activeLog != null) {
        DoseStatusActionDialog(
            medicationName = activeLog.medicationName,
            scheduledTime = "${MedicationRepository.formatReadableDate(activeLog.date)} · ${activeLog.scheduledTime}",
            currentStatus = activeLog.status,
            actualTakenTime = activeLog.actualTakenTime,
            onDismiss = { selectedLogForAction = null },
            onSelectStatus = { newStatus ->
                viewModel.updateDoseStatus(activeLog.medicationId, activeLog.date, newStatus)
                selectedLogForAction = null
            },
        )
    }
}

@Composable
private fun HistoryStatBadge(
    value: String,
    label: String,
    color: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = color,
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = TextSecondary,
        )
    }
}

