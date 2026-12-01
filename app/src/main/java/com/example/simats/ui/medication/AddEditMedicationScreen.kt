package com.example.simats.ui.medication

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simats.data.notifications.MedicationReminderScheduler
import com.example.simats.data.repository.MedicationItem
import com.example.simats.data.repository.MedicationRepository
import com.example.simats.data.repository.ReminderFrequency
import com.example.simats.ui.components.TopBackBar
import com.example.simats.ui.theme.BackgroundEnd
import com.example.simats.ui.theme.BackgroundMiddle
import com.example.simats.ui.theme.BackgroundStart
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
fun AddEditMedicationScreen(
    viewModel: MedicationViewModel,
    isEditMode: Boolean,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()
    val existing: MedicationItem? = if (isEditMode) uiState.editingMedication else null
    val context = LocalContext.current

    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var dosage by remember(existing?.id) { mutableStateOf(existing?.dosage.orEmpty()) }
    var tabletCount by remember(existing?.id) { mutableStateOf(existing?.tabletCount ?: "1 tablet") }
    var instructions by remember(existing?.id) { mutableStateOf(existing?.instructions.orEmpty()) }
    var timeText by remember(existing?.id) { mutableStateOf(existing?.timeText ?: "08:00 AM") }
    var startDate by remember(existing?.id) {
        mutableStateOf(existing?.startDate?.ifBlank { uiState.selectedDateIso } ?: uiState.selectedDateIso)
    }
    var endDate by remember(existing?.id) { mutableStateOf(existing?.endDate.orEmpty()) }
    var frequency by remember(existing?.id) { mutableStateOf(existing?.frequency ?: ReminderFrequency.DAILY) }
    var selectedDays by remember(existing?.id) {
        mutableStateOf(existing?.selectedDays ?: setOf(1, 2, 3, 4, 5, 6, 7))
    }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes.orEmpty()) }
    var reminderEnabled by remember(existing?.id) { mutableStateOf(existing?.reminderEnabled ?: true) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    fun openTimePicker() {
        val totalMinutes = MedicationRepository.parseTimeMinutes(timeText)
        val initHour = if (totalMinutes < 24 * 60) totalMinutes / 60 else 8
        val initMinute = if (totalMinutes < 24 * 60) totalMinutes % 60 else 0
        try {
            TimePickerDialog(
                context,
                { _, hourOfDay, minute ->
                    val cal = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, hourOfDay)
                        set(Calendar.MINUTE, minute)
                    }
                    timeText = try {
                        val pattern = "hh:mm a".replace("j", "h").replace("J", "H")
                        SimpleDateFormat(pattern, Locale.US).format(cal.time)
                    } catch (_: Exception) {
                        val amPm = if (hourOfDay >= 12) "PM" else "AM"
                        val h12 = when (val h = hourOfDay % 12) { 0 -> 12 else -> h }
                        String.format(Locale.US, "%02d:%02d %s", h12, minute, amPm)
                    }
                },
                initHour,
                initMinute,
                false,
            ).show()
        } catch (_: Exception) {
            val amPm = if (initHour >= 12) "PM" else "AM"
            val h12 = when (val h = initHour % 12) { 0 -> 12 else -> h }
            timeText = String.format(Locale.US, "%02d:%02d %s", h12, initMinute, amPm)
        }
    }

    fun openDatePicker(initialIso: String, onPicked: (String) -> Unit) {
        val cal = if (initialIso.isNotBlank()) {
            MedicationRepository.parseIsoToCalendar(initialIso)
        } else {
            Calendar.getInstance()
        }
        try {
            DatePickerDialog(
                context,
                { _, year, month, dayOfMonth ->
                    val pickedCal = Calendar.getInstance().apply {
                        set(Calendar.YEAR, year)
                        set(Calendar.MONTH, month)
                        set(Calendar.DAY_OF_MONTH, dayOfMonth)
                    }
                    val formatted = try {
                        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(pickedCal.time)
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

    val instructionPresets = listOf("Before food", "After food", "With lunch", "With water", "At bedtime")
    val tabletPresets = listOf("1/2 tablet", "1 tablet", "2 tablets", "3 tablets")
    val dayItems = listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 7 to "S")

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
                onNavigateBack = {
                    viewModel.clearMessages()
                    onNavigateBack()
                },
                showBell = false,
            )

            Column {
                Text(
                    text = if (isEditMode) "EDIT MEDICATION" else "ADD MEDICATION",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextTeal,
                    letterSpacing = 0.5.sp,
                )
                Text(
                    text = if (isEditMode) "Update medication details" else "New medication plan",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            if (!uiState.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFEE2E2),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = uiState.errorMessage.orEmpty(),
                        color = Color(0xFFB91C1C),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            // Card 1: Medication Identity & Dosage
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
                    Text(
                        text = "Medication details",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )

                    FormInputField(
                        label = "Medication Name *",
                        placeholder = "e.g. Amlodipine, Vitamin D",
                        value = name,
                        onValueChange = {
                            name = it
                            viewModel.clearMessages()
                        },
                    )

                    FormInputField(
                        label = "Dosage *",
                        placeholder = "e.g. 5 mg, 1000 IU",
                        value = dosage,
                        onValueChange = {
                            dosage = it
                            viewModel.clearMessages()
                        },
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FormInputField(
                            label = "Number of Tablets *",
                            placeholder = "e.g. 1 tablet",
                            value = tabletCount,
                            onValueChange = {
                                tabletCount = it
                                viewModel.clearMessages()
                            },
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            tabletPresets.forEach { preset ->
                                val selected = tabletCount.equals(preset, ignoreCase = true)
                                SelectableChip(
                                    label = preset,
                                    selected = selected,
                                    onClick = { tabletCount = preset },
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FormInputField(
                            label = "Instructions",
                            placeholder = "Before food, after food, with lunch...",
                            value = instructions,
                            onValueChange = { instructions = it },
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            instructionPresets.forEach { preset ->
                                val selected = instructions.equals(preset, ignoreCase = true)
                                SelectableChip(
                                    label = preset,
                                    selected = selected,
                                    onClick = { instructions = preset },
                                )
                            }
                        }
                    }
                }
            }

            // Card 2: Schedule, Dates & Reminder Frequency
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
                    Text(
                        text = "Schedule & reminders",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )

                    // Time picker row
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(text = "Medication Time *", fontSize = 12.sp, color = TextSecondary)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFF8FAFC),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(12.dp))
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { openTimePicker() },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = timeText,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryBlue,
                                )
                                Text(
                                    text = "Tap to change",
                                    fontSize = 12.sp,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }

                    // Start & End Date Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(text = "Start Date *", fontSize = 12.sp, color = TextSecondary)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFF8FAFC),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(12.dp))
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { openDatePicker(startDate) { startDate = it } },
                            ) {
                                Text(
                                    text = startDate,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(text = "End Date", fontSize = 12.sp, color = TextSecondary)
                                if (endDate.isNotBlank()) {
                                    Text(
                                        text = "Clear",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PrimaryBlue,
                                        modifier = Modifier.clickable { endDate = "" },
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFF8FAFC),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(12.dp))
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        openDatePicker(endDate.ifBlank { startDate }) { endDate = it }
                                    },
                            ) {
                                Text(
                                    text = endDate.ifBlank { "Ongoing" },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (endDate.isBlank()) TextSecondary else TextPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }

                    // Frequency Selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(text = "Reminder Frequency", fontSize = 12.sp, color = TextSecondary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ReminderFrequency.values().forEach { freqOption ->
                                val isSel = frequency == freqOption
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSel) PrimaryBlue else Color(0xFFF1F5F9),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            frequency = freqOption
                                            if (freqOption == ReminderFrequency.DAILY) {
                                                selectedDays = setOf(1, 2, 3, 4, 5, 6, 7)
                                            } else if (freqOption == ReminderFrequency.WEEKLY && selectedDays.size > 1) {
                                                selectedDays = setOf(selectedDays.min())
                                            }
                                        },
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = freqOption.label,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSel) Color.White else TextSecondary,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Day selector for Weekly / Selected Days
                    if (frequency != ReminderFrequency.DAILY) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (frequency == ReminderFrequency.WEEKLY) "Select day of week" else "Select reminder days",
                                fontSize = 12.sp,
                                color = TextSecondary,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                dayItems.forEach { (dayNum, label) ->
                                    val isChosen = selectedDays.contains(dayNum)
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isChosen) PrimaryBlue else Color(0xFFF1F5F9),
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                selectedDays = if (frequency == ReminderFrequency.WEEKLY) {
                                                    setOf(dayNum)
                                                } else {
                                                    if (isChosen) selectedDays - dayNum else selectedDays + dayNum
                                                }
                                            },
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = label,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isChosen) Color.White else TextPrimary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Reminder switch
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Reminder notifications",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = "Notify at scheduled time even when app is closed",
                                fontSize = 11.sp,
                                color = TextSecondary,
                            )
                        }
                        Switch(
                            checked = reminderEnabled,
                            onCheckedChange = { enabled ->
                                reminderEnabled = enabled
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !MedicationReminderScheduler.hasNotificationPermission(context)
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PulseTeal,
                            ),
                        )
                    }
                }
            }

            // Card 3: Additional Notes
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FormInputField(
                        label = "Additional Notes",
                        placeholder = "Doctor advice, side effects to watch, refill note...",
                        value = notes,
                        onValueChange = { notes = it },
                        singleLine = false,
                        minHeight = 76,
                    )
                    if (isEditMode) {
                        Text(
                            text = "Note: Editing details updates future schedules only. Past medication records are preserved.",
                            fontSize = 11.sp,
                            color = TextSecondary,
                        )
                    }
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = {
                        viewModel.clearMessages()
                        onNavigateBack()
                    },
                    enabled = !uiState.isSaving,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                ) {
                    Text(
                        text = "Cancel",
                        color = TextSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Button(
                    onClick = {
                        if (isEditMode && existing != null) {
                            viewModel.updateExistingMedication(
                                id = existing.id,
                                name = name,
                                dosage = dosage,
                                tabletCount = tabletCount,
                                instructions = instructions,
                                time = timeText,
                                startDate = startDate,
                                endDate = endDate,
                                frequency = frequency,
                                selectedDays = selectedDays,
                                notes = notes,
                                reminderEnabled = reminderEnabled,
                                onSuccess = onNavigateBack,
                            )
                        } else {
                            viewModel.saveNewMedication(
                                name = name,
                                dosage = dosage,
                                tabletCount = tabletCount,
                                instructions = instructions,
                                time = timeText,
                                startDate = startDate,
                                endDate = endDate,
                                frequency = frequency,
                                selectedDays = selectedDays,
                                notes = notes,
                                reminderEnabled = reminderEnabled,
                                onSuccess = onNavigateBack,
                            )
                        }
                    },
                    enabled = !uiState.isSaving,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                ) {
                    if (uiState.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(
                            text = if (isEditMode) "Save Changes" else "Save",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Delete Medication (Edit Mode Only)
            if (isEditMode && existing != null) {
                Button(
                    onClick = { showDeleteConfirm = true },
                    enabled = !uiState.isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(23.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFEE2E2)),
                ) {
                    Text(
                        text = "Delete Medication",
                        color = Color(0xFFDC2626),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showDeleteConfirm && existing != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = Color.White,
            title = {
                Text(
                    text = "Delete Medication?",
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )
            },
            text = {
                Text(
                    text = "Remove \"${existing.name}\" from upcoming schedules? All past dose records will remain preserved in Medication History.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteMedication(existing.id, onSuccess = onNavigateBack)
                    },
                ) {
                    Text(text = "Delete", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(text = "Cancel", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun FormInputField(
    label: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    singleLine: Boolean = true,
    minHeight: Int = 46,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, fontSize = 12.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(minHeight.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFF8FAFC))
                .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 12.dp),
            contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 13.sp,
                    color = TextSecondary.copy(alpha = 0.65f),
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                textStyle = TextStyle(fontSize = 14.sp, color = TextPrimary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) TagBackground else Color(0xFFF1F5F9),
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() },
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) PrimaryBlue else TextSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

