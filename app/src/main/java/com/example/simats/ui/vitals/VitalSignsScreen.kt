package com.example.simats.ui.vitals

import android.app.DatePickerDialog
import android.app.TimePickerDialog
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simats.data.repository.HealthReadingRecord
import com.example.simats.data.repository.TemperatureUnit
import com.example.simats.data.repository.VitalStatusTone
import com.example.simats.data.repository.VitalsTimeframe
import com.example.simats.ui.components.ClinicalBottomNavBar
import com.example.simats.ui.components.EcgPulseIcon
import com.example.simats.ui.components.InfoCircleIcon
import com.example.simats.ui.components.TopBackBar
import com.example.simats.ui.components.WarningTriangleIcon
import com.example.simats.ui.dashboard.DashboardTab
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val PurpleBp = Color(0xFF7C3AED)
private val GreenNormal = Color(0xFF16A34A)
private val RedCritical = Color(0xFFDC2626)
private val AmberWarn = Color(0xFFD97706)

@Composable
fun VitalSignsScreen(
    viewModel: VitalsViewModel = remember { VitalsViewModel() },
    onNavigateBack: () -> Unit = {},
    onBottomTabSelected: (DashboardTab) -> Unit = { if (it == DashboardTab.HOME) onNavigateBack() },
    showBottomBar: Boolean = true,
    isCaregiverMode: Boolean = false,
    onOpenNotifications: () -> Unit = { onBottomTabSelected(DashboardTab.NOTIFICATIONS) },
) {
    val uiState by viewModel.uiState.collectAsState()
    val data = uiState.vitalSignsData

    LaunchedEffect(Unit) {
        viewModel.refresh()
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
                .padding(bottom = if (showBottomBar) 88.dp else 24.dp)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            TopBackBar(
                onNavigateBack = onNavigateBack,
                showBell = true,
                onBellClick = onOpenNotifications,
            )

            // Header Title, Patient Label & Source Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isCaregiverMode) "CAREGIVER · HEALTH MONITORING" else data.categoryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextTeal,
                        letterSpacing = 0.5.sp,
                    )
                    Text(
                        text = data.title,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    if (data.patientLabel.isNotBlank()) {
                        Text(
                            text = data.patientLabel,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextSecondary,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = when {
                            !data.hasAnyReading -> Color(0xFFF1F5F9)
                            data.isLiveSource -> Color(0xFFDCFCE7)
                            else -> Color(0xFFE0F2FE)
                        },
                    ) {
                        Text(
                            text = "● ${data.sourceLabel}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                !data.hasAnyReading -> TextSecondary
                                data.isLiveSource -> GreenNormal
                                else -> PrimaryBlue
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (uiState.pendingSyncCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFFEF3C7),
                        ) {
                            Text(
                                text = "${uiState.pendingSyncCount} pending sync",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AmberWarn,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }

            // Primary Action: + Record Health Reading
            Button(
                onClick = { viewModel.openRecordDialog() },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
            ) {
                Text(
                    text = "+ Record Health Reading",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }

            // Emergency Health Alert Banner (Critical Low SpO2 < 90% or Abnormal Vitals)
            if (data.isSpO2Critical) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFFEF2F2),
                    border = androidx.compose.foundation.BorderStroke(1.dp, RedCritical),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        WarningTriangleIcon(modifier = Modifier.size(20.dp), color = RedCritical)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "URGENT: Critically Low Oxygen (${data.spO2Value}%)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = RedCritical,
                            )
                            Text(
                                text = "Seek immediate medical attention. Verify pulse oximeter placement and contact emergency services or your doctor if breathing difficulty or chest discomfort is present.",
                                fontSize = 12.sp,
                                color = Color(0xFF7F1D1D),
                                lineHeight = 16.sp,
                            )
                        }
                    }
                }
            } else if (data.heartRateAbnormal || data.spO2Abnormal || data.bpAbnormal || data.temperatureAbnormal) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFFFBEB),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFCD34D)),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WarningTriangleIcon(modifier = Modifier.size(18.dp), color = AmberWarn)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Concerning vital sign reading detected. Re-measure cleanly and consult a clinician if abnormal values persist.",
                            fontSize = 11.sp,
                            color = Color(0xFF92400E),
                            lineHeight = 15.sp,
                        )
                    }
                }
            }

            // Feedback & Error Banners
            uiState.feedbackMessage?.let { msg ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFECFDF5),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = msg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF065F46),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "Dismiss",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryBlue,
                            modifier = Modifier
                                .clickable { viewModel.clearFeedback() }
                                .padding(start = 8.dp),
                        )
                    }
                }
            }

            uiState.errorMessage?.let { err ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFEF2F2),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            WarningTriangleIcon(modifier = Modifier.size(16.dp), color = RedCritical)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = err,
                                fontSize = 12.sp,
                                color = Color(0xFF991B1B),
                            )
                        }
                        Text(
                            text = "Dismiss",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryBlue,
                            modifier = Modifier
                                .clickable { viewModel.clearFeedback() }
                                .padding(start = 8.dp),
                        )
                    }
                }
            }

            // 4 Health Overview Cards (2x2 Grid)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                VitalMetricCard(
                    modifier = Modifier.weight(1f),
                    title = data.heartRateTitle,
                    value = data.heartRateValue,
                    unit = data.heartRateUnit,
                    status = data.heartRateStatus,
                    tone = data.heartRateTone,
                    footer = data.heartRateFooter,
                    icon = { EcgPulseIcon(modifier = Modifier.size(18.dp), color = PrimaryBlue) },
                )

                VitalMetricCard(
                    modifier = Modifier.weight(1f),
                    title = data.spO2Title,
                    value = data.spO2Value,
                    unit = data.spO2Unit,
                    status = data.spO2Status,
                    tone = data.spO2Tone,
                    footer = data.spO2Footer,
                    icon = { OxygenSensorIcon(modifier = Modifier.size(18.dp), color = PulseTeal) },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                VitalMetricCard(
                    modifier = Modifier.weight(1f),
                    title = data.bpTitle,
                    value = data.bpValue,
                    unit = data.bpUnit,
                    status = data.bpStatus,
                    tone = data.bpTone,
                    footer = data.bpFooter,
                    icon = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            QuickAddPill(
                                color = PurpleBp,
                                onClick = { viewModel.openRecordDialog() },
                            )
                            BpCuffIcon(modifier = Modifier.size(18.dp), color = PurpleBp)
                        }
                    },
                )

                VitalMetricCard(
                    modifier = Modifier.weight(1f),
                    title = data.temperatureTitle,
                    value = data.temperatureValue,
                    unit = data.temperatureUnit,
                    status = data.temperatureStatus,
                    tone = data.temperatureTone,
                    footer = data.temperatureFooter,
                    icon = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = PrimaryBlue.copy(alpha = 0.1f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { viewModel.toggleTemperatureUnit() },
                            ) {
                                Text(
                                    text = uiState.temperatureUnit.symbol,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryBlue,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                            ThermometerIcon(modifier = Modifier.size(16.dp), color = AmberWarn)
                        }
                    },
                )
            }

            // History Filters: Latest (12) | Recent (24) | All (60)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFFE2E8F0),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                ) {
                    VitalsTimeframe.entries.forEach { timeframe ->
                        val isSelected = timeframe == uiState.selectedTimeframe
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { viewModel.onTimeframeSelected(timeframe) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (isSelected) Color.White else Color.Transparent,
                            shadowElevation = if (isSelected) 2.dp else 0.dp,
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = when (timeframe) {
                                        VitalsTimeframe.LIVE -> "Latest (12)"
                                        VitalsTimeframe.DAY -> "Recent (24)"
                                        VitalsTimeframe.WEEK -> "All (60)"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) PrimaryBlue else TextSecondary,
                                )
                            }
                        }
                    }
                }
            }

            // Measurement History directly after filters
            MeasurementHistoryCard(
                readings = uiState.filteredReadings,
                totalRecorded = data.readings.size,
                temperatureUnit = uiState.temperatureUnit,
                onSelectReading = viewModel::openReadingDetail,
                onRequestDelete = viewModel::requestDeleteReading,
            )

            // Non-diagnostic Medical Safety Footer
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFEDF5FF),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InfoCircleIcon(modifier = Modifier.size(18.dp), color = PrimaryBlue)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = data.disclaimerText,
                        fontSize = 11.sp,
                        color = TextSecondary,
                        lineHeight = 16.sp,
                    )
                }
            }
        }

        if (showBottomBar) {
            ClinicalBottomNavBar(
                selectedTab = DashboardTab.HEALTH,
                onTabSelected = { tab ->
                    viewModel.onTabSelected(tab)
                    onBottomTabSelected(tab)
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (uiState.showRecordDialog) {
        RecordHealthReadingDialog(
            isSaving = uiState.isSaving,
            temperatureUnit = uiState.temperatureUnit,
            errorMessage = uiState.dialogErrorMessage,
            onDismiss = { viewModel.closeRecordDialog() },
            onSave = viewModel::saveReading,
        )
    }

    uiState.selectedReadingForDetail?.let { detailRec ->
        ReadingDetailDialog(
            record = detailRec,
            temperatureUnit = uiState.temperatureUnit,
            onDismiss = { viewModel.closeReadingDetail() },
            onDelete = { viewModel.requestDeleteReading(detailRec) },
        )
    }

    uiState.readingPendingDelete?.let { pendingDel ->
        AlertDialog(
            onDismissRequest = { if (!uiState.isDeleting) viewModel.cancelDeleteReading() },
            title = { Text("Delete Health Reading?", fontWeight = FontWeight.Bold, color = TextPrimary) },
            text = {
                Text(
                    text = "Remove measurement recorded at ${pendingDel.recordedAt.ifBlank { "recently" }}? Overview cards and measurement history will update immediately.",
                    fontSize = 13.sp,
                    color = TextSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmDeleteReading() },
                    enabled = !uiState.isDeleting,
                    colors = ButtonDefaults.buttonColors(containerColor = RedCritical),
                ) {
                    Text(if (uiState.isDeleting) "Deleting..." else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.cancelDeleteReading() }, enabled = !uiState.isDeleting) {
                    Text("Cancel", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun QuickAddPill(color: Color, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = color.copy(alpha = 0.12f),
        modifier = Modifier
            .clip(CircleShape)
            .clickable { onClick() },
    ) {
        Text(
            text = "+ Log",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun VitalMetricCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    unit: String,
    status: String,
    tone: VitalStatusTone,
    footer: String,
    icon: @Composable () -> Unit,
) {
    val isUnavailable = value == "Unavailable"
    val (badgeBg, badgeFg) = when (tone) {
        VitalStatusTone.UNAVAILABLE -> Color(0xFFF1F5F9) to TextSecondary
        VitalStatusTone.NORMAL -> Color(0xFFDCFCE7) to GreenNormal
        VitalStatusTone.WARNING -> Color(0xFFFEF3C7) to AmberWarn
        VitalStatusTone.CRITICAL -> Color(0xFFFEE2E2) to RedCritical
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(4.dp))
                icon()
            }

            if (isUnavailable) {
                Text(
                    text = "Unavailable",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextSecondary,
                )
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = value,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (tone == VitalStatusTone.CRITICAL) RedCritical else TextPrimary,
                        maxLines = 1,
                    )
                    Text(
                        text = " $unit",
                        fontSize = 12.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = badgeBg,
            ) {
                Text(
                    text = status,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }

            Text(
                text = footer,
                fontSize = 10.sp,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MeasurementHistoryCard(
    readings: List<HealthReadingRecord>,
    totalRecorded: Int,
    temperatureUnit: TemperatureUnit,
    onSelectReading: (HealthReadingRecord) -> Unit,
    onRequestDelete: (HealthReadingRecord) -> Unit,
) {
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
                Column {
                    Text(
                        text = "Measurement History",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                    Text(
                        text = "Tap a reading to view details",
                        fontSize = 11.sp,
                        color = TextSecondary,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFEFF6FF),
                ) {
                    Text(
                        text = if (totalRecorded > readings.size) {
                            "${readings.size} of $totalRecorded"
                        } else {
                            "${readings.size} records"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            if (readings.isEmpty()) {
                Text(
                    text = "No measurements recorded yet. Tap '+ Record Health Reading' above to log vital signs.",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    lineHeight = 18.sp,
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF8FAFC), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Date / Time", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TextSecondary, modifier = Modifier.weight(1.45f))
                    Text("HR", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TextSecondary, modifier = Modifier.weight(0.6f))
                    Text("SpO₂", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TextSecondary, modifier = Modifier.weight(0.65f))
                    Text("BP", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TextSecondary, modifier = Modifier.weight(0.95f))
                    Text("Temp", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TextSecondary, modifier = Modifier.weight(0.75f))
                    Spacer(modifier = Modifier.width(26.dp))
                }

                readings.forEachIndexed { idx, rec ->
                    val tempStr = rec.temperature?.let { c ->
                        val v = if (temperatureUnit == TemperatureUnit.FAHRENHEIT) (c * 9.0 / 5.0) + 32.0 else c
                        String.format(Locale.ENGLISH, "%.1f°", v)
                    } ?: "—"

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectReading(rec) }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1.45f)) {
                            Text(
                                text = rec.recordedAt.ifBlank { "Recent" },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = buildString {
                                    append(if (rec.isManualSource) "Manual" else "Sensor")
                                    if (rec.isPendingSync) append(" · Pending")
                                },
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = when {
                                    rec.hasCriticalSpO2 -> RedCritical
                                    rec.isPendingSync -> AmberWarn
                                    rec.isManualSource -> PrimaryBlue
                                    else -> GreenNormal
                                },
                            )
                        }
                        Text(
                            text = rec.heartRate?.toString() ?: "—",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                            modifier = Modifier.weight(0.6f),
                        )
                        Text(
                            text = rec.spO2?.let { "$it%" } ?: "—",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = when {
                                rec.spO2 == null -> TextSecondary
                                rec.spO2 < 90 -> RedCritical
                                rec.spO2 < 95 -> AmberWarn
                                else -> TextPrimary
                            },
                            modifier = Modifier.weight(0.65f),
                        )
                        Text(
                            text = if (rec.bpSystolic != null && rec.bpDiastolic != null) rec.bpFormatted else "—",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                            modifier = Modifier.weight(0.95f),
                        )
                        Text(
                            text = tempStr,
                            fontSize = 11.sp,
                            color = TextPrimary,
                            modifier = Modifier.weight(0.75f),
                        )
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .clickable { onRequestDelete(rec) },
                            contentAlignment = Alignment.Center,
                        ) {
                            TrashDeleteIcon(modifier = Modifier.size(14.dp), color = RedCritical.copy(alpha = 0.78f))
                        }
                    }
                    if (idx < readings.size - 1) {
                        HorizontalDivider(color = OrbitLineColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordHealthReadingDialog(
    isSaving: Boolean,
    temperatureUnit: TemperatureUnit,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String) -> Unit,
) {
    val context = LocalContext.current
    val cal = remember { Calendar.getInstance() }
    var dateTimeStr by remember {
        mutableStateOf(SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH).format(cal.time))
    }
    var hr by remember { mutableStateOf("") }
    var spo2 by remember { mutableStateOf("") }
    var sys by remember { mutableStateOf("") }
    var dia by remember { mutableStateOf("") }
    var temp by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Record Health Reading", fontWeight = FontWeight.Bold, color = TextPrimary)
                Text(
                    text = "Saved as Manual Entry",
                    fontSize = 11.sp,
                    color = PrimaryBlue,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hr,
                        onValueChange = { hr = it.filter(Char::isDigit).take(3) },
                        label = { Text("Heart Rate (BPM)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        textStyle = TextStyle(color = TextPrimary),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = spo2,
                        onValueChange = { spo2 = it.filter(Char::isDigit).take(3) },
                        label = { Text("SpO₂ (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        textStyle = TextStyle(color = TextPrimary),
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sys,
                        onValueChange = { sys = it.filter(Char::isDigit).take(3) },
                        label = { Text("Systolic BP") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        textStyle = TextStyle(color = TextPrimary),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = dia,
                        onValueChange = { dia = it.filter(Char::isDigit).take(3) },
                        label = { Text("Diastolic BP") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        textStyle = TextStyle(color = TextPrimary),
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = temp,
                    onValueChange = { temp = it },
                    label = { Text("Body Temperature (${temperatureUnit.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    textStyle = TextStyle(color = TextPrimary),
                    modifier = Modifier.fillMaxWidth(),
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Date and Time",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextSecondary,
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, OrbitLineColor, RoundedCornerShape(10.dp))
                            .clickable {
                                DatePickerDialog(
                                    context,
                                    { _, year, month, day ->
                                        cal.set(Calendar.YEAR, year)
                                        cal.set(Calendar.MONTH, month)
                                        cal.set(Calendar.DAY_OF_MONTH, day)
                                        TimePickerDialog(
                                            context,
                                            { _, hour, minute ->
                                                cal.set(Calendar.HOUR_OF_DAY, hour)
                                                cal.set(Calendar.MINUTE, minute)
                                                cal.set(Calendar.SECOND, 0)
                                                dateTimeStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH)
                                                    .format(cal.time)
                                            },
                                            cal.get(Calendar.HOUR_OF_DAY),
                                            cal.get(Calendar.MINUTE),
                                            false,
                                        ).show()
                                    },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH),
                                ).apply {
                                    datePicker.maxDate = System.currentTimeMillis()
                                }.show()
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF8FAFC),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = dateTimeStr,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary,
                            )
                            Text(
                                text = "Change",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryBlue,
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    textStyle = TextStyle(color = TextPrimary),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        fontSize = 12.sp,
                        color = RedCritical,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(hr, spo2, sys, dia, temp, dateTimeStr, notes) },
                enabled = !isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
            ) {
                Text(if (isSaving) "Saving..." else "Save Reading")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancel", color = TextSecondary)
            }
        },
    )
}

@Composable
private fun ReadingDetailDialog(
    record: HealthReadingRecord,
    temperatureUnit: TemperatureUnit,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
) {
    val tempDisplay = record.temperature?.let { c ->
        val v = if (temperatureUnit == TemperatureUnit.FAHRENHEIT) (c * 9.0 / 5.0) + 32.0 else c
        String.format(Locale.ENGLISH, "%.1f %s", v, temperatureUnit.symbol)
    } ?: "Not recorded"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Measurement Details", fontWeight = FontWeight.Bold, color = TextPrimary)
                Text(
                    text = record.recordedAt.ifBlank { "Recorded" },
                    fontSize = 12.sp,
                    color = TextSecondary,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailRow("Source", if (record.isManualSource) "Manual Entry" else "Sensor · ${record.deviceName.ifBlank { "Connected Device" }}")
                DetailRow("Heart Rate", record.heartRate?.let { "$it bpm" } ?: "Not recorded")
                DetailRow("Blood Oxygen (SpO₂)", record.spO2?.let { "$it%" } ?: "Not recorded")
                DetailRow("Blood Pressure", if (record.bpSystolic != null && record.bpDiastolic != null) "${record.bpFormatted} mmHg" else "Not recorded")
                DetailRow("Body Temperature", tempDisplay)
                if (record.notes.isNotBlank()) {
                    DetailRow("Notes", record.notes)
                }
                if (record.hasCriticalSpO2) {
                    Text(
                        text = "Urgent: SpO₂ below 90%. Seek immediate medical care if patient shows symptoms.",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RedCritical,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", fontWeight = FontWeight.Bold, color = PrimaryBlue)
            }
        },
        dismissButton = {
            TextButton(onClick = onDelete) {
                Text("Delete Reading", fontWeight = FontWeight.Bold, color = RedCritical)
            }
        },
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, fontSize = 12.sp, color = TextSecondary)
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
    }
}

@Composable
private fun OxygenSensorIcon(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val dropPath = Path().apply {
            moveTo(w * 0.5f, h * 0.1f)
            cubicTo(w * 0.85f, h * 0.48f, w * 0.85f, h * 0.9f, w * 0.5f, h * 0.9f)
            cubicTo(w * 0.15f, h * 0.9f, w * 0.15f, h * 0.48f, w * 0.5f, h * 0.1f)
            close()
        }
        drawPath(
            path = dropPath,
            color = color,
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawCircle(
            color = color.copy(alpha = 0.25f),
            radius = w * 0.16f,
            center = Offset(w * 0.5f, h * 0.62f),
        )
    }
}

@Composable
private fun BpCuffIcon(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawCircle(
            color = color,
            radius = w * 0.36f,
            center = Offset(w * 0.5f, h * 0.5f),
            style = Stroke(width = 1.8.dp.toPx()),
        )
        drawLine(
            color = color,
            start = Offset(w * 0.5f, h * 0.5f),
            end = Offset(w * 0.72f, h * 0.34f),
            strokeWidth = 1.8.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun ThermometerIcon(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawLine(
            color = color,
            start = Offset(w * 0.5f, h * 0.14f),
            end = Offset(w * 0.5f, h * 0.68f),
            strokeWidth = 2.6.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = color,
            radius = w * 0.19f,
            center = Offset(w * 0.5f, h * 0.76f),
        )
    }
}

@Composable
private fun TrashDeleteIcon(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.6.dp.toPx()
        drawLine(color, Offset(w * 0.18f, h * 0.25f), Offset(w * 0.82f, h * 0.25f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w * 0.36f, h * 0.14f), Offset(w * 0.64f, h * 0.14f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w * 0.28f, h * 0.25f), Offset(w * 0.33f, h * 0.86f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w * 0.72f, h * 0.25f), Offset(w * 0.67f, h * 0.86f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w * 0.33f, h * 0.86f), Offset(w * 0.67f, h * 0.86f), stroke, StrokeCap.Round)
    }
}

@Preview(showBackground = true)
@Composable
fun VitalSignsScreenPreview() {
    FallTheme {
        VitalSignsScreen()
    }
}
