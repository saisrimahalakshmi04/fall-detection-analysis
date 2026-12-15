package com.example.simats.data.repository

import com.example.simats.data.notifications.MedicationReminderScheduler
import com.example.simats.ui.auth.LoggedInUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class DoseStatus(val label: String) {
    PENDING("Pending"),
    TAKEN("Taken"),
    SKIPPED("Skipped"),
    MISSED("Missed"),
}

enum class ReminderFrequency(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    SELECTED_DAYS("Selected Days"),
}

enum class HistoryRangeFilter(val label: String) {
    YESTERDAY("Yesterday"),
    PAST_WEEK("Past Week"),
    PAST_MONTH("Past Month"),
    ALL_TIME("All History"),
    CUSTOM("Custom Range"),
}

enum class HistoryStatusFilter(val label: String) {
    ALL("All"),
    TAKEN("Taken"),
    SKIPPED("Skipped"),
    MISSED("Missed"),
}

data class DayItem(
    val dayOfWeek: String,
    val dateNumber: Int,
    val isoDate: String,
    val isSelected: Boolean = false,
    val isToday: Boolean = false,
    val hasMedications: Boolean = false,
)

data class MedicationItem(
    val id: String,
    val name: String,
    val dosage: String,
    val tabletCount: String = "1 tablet",
    val instructions: String = "",
    val timeText: String = "08:00 AM",
    val startDate: String = "",
    val endDate: String = "",
    val frequency: ReminderFrequency = ReminderFrequency.DAILY,
    val selectedDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7), // 1 = Mon .. 7 = Sun
    val notes: String = "",
    val reminderEnabled: Boolean = true,
    val isActive: Boolean = true,
    val isTaken: Boolean = false, // Today's convenience flag for reports/dashboard compatibility
) {
    val dosageText: String
        get() = buildList {
            if (dosage.isNotBlank()) add(dosage)
            if (tabletCount.isNotBlank()) add(tabletCount)
            if (instructions.isNotBlank()) add(instructions)
        }.joinToString(" · ")
}

data class MedicationDoseLog(
    val id: String,
    val medicationId: String,
    val medicationName: String,
    val dosage: String,
    val tabletCount: String,
    val instructions: String,
    val scheduledTime: String,
    val date: String, // YYYY-MM-DD
    val status: DoseStatus,
    val actualTakenTime: String? = null,
)

data class ScheduledDoseItem(
    val medicationId: String,
    val medication: MedicationItem?, // Null if deleted/discontinued and only present in history
    val name: String,
    val dosage: String,
    val tabletCount: String,
    val instructions: String,
    val scheduledTime: String,
    val date: String,
    val status: DoseStatus,
    val actualTakenTime: String?,
    val reminderEnabled: Boolean,
    val isHistoricalOnly: Boolean = false,
) {
    val subtitleText: String
        get() = buildList {
            if (dosage.isNotBlank()) add(dosage)
            if (tabletCount.isNotBlank()) add(tabletCount)
            if (instructions.isNotBlank()) add(instructions)
        }.joinToString(" · ")
}

data class MedicationRoutineData(
    val categoryText: String = "MEDICATION REMINDERS",
    val title: String = "A little daily routine",
    val selectedDateIso: String = "",
    val scheduleHeaderTitle: String = "Today's schedule",
    val displayedMonthLabel: String = "",
    val daysStrip: List<DayItem> = emptyList(),
    val totalDoses: Int = 0,
    val takenDoses: Int = 0,
    val skippedDoses: Int = 0,
    val missedDoses: Int = 0,
    val remainingDoses: Int = 0,
    val dosesTakenText: String = "0 of 0 doses taken",
    val progressFraction: Float = 0f,
    val nextReminderText: String = "No medications scheduled for this date.",
    val hasUpcomingDose: Boolean = false,
    val upcomingDoseId: String? = null,
    val upcomingTime: String = "--:--",
    val upcomingTitle: String = "No upcoming dose",
    val upcomingSubtitle: String = "Tap '+' to add a medication",
    val upcomingInstructions: String = "",
    val upcomingNote: String = "Add a medication to start tracking your schedule",
    val upcomingReminderEnabled: Boolean = true,
    val scheduledDoses: List<ScheduledDoseItem> = emptyList(),
    val allMedications: List<MedicationItem> = emptyList(),
    val manageButtonText: String = "+ Add new medication",
)

class MedicationRepository(
    private val sessionManager: SessionManager? = SessionManager.getInstance()
) {
    private val client get() = BackendConfig.httpClient

    companion object {
        private const val CACHE_TTL_MS = 10_000L

        private val _medicationsFlow = MutableStateFlow<List<MedicationItem>>(emptyList())
        val medicationsFlow: StateFlow<List<MedicationItem>> = _medicationsFlow.asStateFlow()

        private val _doseLogsFlow = MutableStateFlow<List<MedicationDoseLog>>(emptyList())
        val doseLogsFlow: StateFlow<List<MedicationDoseLog>> = _doseLogsFlow.asStateFlow()

        private val _globalRemindersEnabledFlow = MutableStateFlow(true)
        val globalRemindersEnabledFlow: StateFlow<Boolean> = _globalRemindersEnabledFlow.asStateFlow()

        @Volatile
        private var loadedUserEmail: String = ""

        @Volatile
        private var lastFetchedAtMs: Long = 0L

        fun getCurrentList(): List<MedicationItem> {
            val today = todayIsoDate()
            val todayLogs = _doseLogsFlow.value.filter { it.date == today }.associateBy { it.medicationId }
            return _medicationsFlow.value.map { med ->
                val taken = todayLogs[med.id]?.status == DoseStatus.TAKEN
                med.copy(isTaken = taken)
            }
        }

        fun getCurrentLogs(): List<MedicationDoseLog> = _doseLogsFlow.value

        fun clearInMemoryCache() {
            val prevEmail = loadedUserEmail
            if (prevEmail.isNotBlank()) {
                MedicationReminderScheduler.cancelAllStoredAlarmsForUser(
                    MedicationReminderScheduler.getAppContext(),
                    prevEmail,
                )
            }
            loadedUserEmail = ""
            lastFetchedAtMs = 0L
            _medicationsFlow.value = emptyList()
            _doseLogsFlow.value = emptyList()
            _globalRemindersEnabledFlow.value = true
        }

        fun createSafeSimpleDateFormat(pattern: String, locale: Locale = Locale.US): SimpleDateFormat {
            val cleanPattern = pattern.replace("j", "h").replace("J", "H")
            return try {
                SimpleDateFormat(cleanPattern, locale)
            } catch (_: Exception) {
                SimpleDateFormat("yyyy-MM-dd", locale)
            }
        }

        fun todayIsoDate(): String {
            return createSafeSimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        }

        fun yesterdayIsoDate(): String {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_MONTH, -1)
            return createSafeSimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        }

        fun daysAgoIsoDate(days: Int): String {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_MONTH, -days)
            return createSafeSimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        }

        fun mondayOfWeekFor(isoDate: String): String {
            val cal = parseIsoToCalendar(isoDate)
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            val diffToMonday = when (dow) {
                Calendar.SUNDAY -> -6
                else -> Calendar.MONDAY - dow
            }
            cal.add(Calendar.DAY_OF_MONTH, diffToMonday)
            return createSafeSimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        }

        fun shiftIsoDate(isoDate: String, daysDelta: Int): String {
            val cal = parseIsoToCalendar(isoDate)
            cal.add(Calendar.DAY_OF_MONTH, daysDelta)
            return createSafeSimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        }

        fun shiftIsoMonth(isoDate: String, monthsDelta: Int): String {
            val cal = parseIsoToCalendar(isoDate)
            cal.add(Calendar.MONTH, monthsDelta)
            return createSafeSimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        }

        fun formatMonthYear(isoDate: String): String {
            val cal = parseIsoToCalendar(isoDate)
            return createSafeSimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(cal.time)
        }

        fun formatReadableDate(isoDate: String): String {
            val cal = parseIsoToCalendar(isoDate)
            return createSafeSimpleDateFormat("EEE, d MMM yyyy", Locale.ENGLISH).format(cal.time)
        }

        fun formatShortDayLabel(isoDate: String): String {
            val today = todayIsoDate()
            if (isoDate == today) return "Today's schedule"
            if (isoDate == yesterdayIsoDate()) return "Yesterday's schedule"
            val cal = parseIsoToCalendar(isoDate)
            return createSafeSimpleDateFormat("EEE, d MMM", Locale.ENGLISH).format(cal.time) + " schedule"
        }

        fun currentTimestampDisplay(): String {
            return createSafeSimpleDateFormat("yyyy-MM-dd h:mm a", Locale.US).format(Date())
        }

        fun parseIsoToCalendar(isoDate: String): Calendar {
            val cal = Calendar.getInstance()
            try {
                val sdf = createSafeSimpleDateFormat("yyyy-MM-dd", Locale.US)
                sdf.isLenient = false
                val parsed = sdf.parse(isoDate)
                if (parsed != null) {
                    cal.time = parsed
                }
            } catch (_: Exception) {}
            return cal
        }

        fun parseTimeMinutes(timeText: String): Int {
            val clean = timeText.trim().uppercase(Locale.US)
            val patterns = listOf("h:mm a", "hh:mm a", "H:mm", "HH:mm")
            for (pattern in patterns) {
                try {
                    val sdf = createSafeSimpleDateFormat(pattern, Locale.US)
                    sdf.isLenient = true
                    val parsed = sdf.parse(clean)
                    if (parsed != null) {
                        val cal = Calendar.getInstance().apply { time = parsed }
                        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
                    }
                } catch (_: Exception) {}
            }
            return 24 * 60
        }

        private fun isoDayOfWeek(isoDate: String): Int {
            val cal = parseIsoToCalendar(isoDate)
            return when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> 1
                Calendar.TUESDAY -> 2
                Calendar.WEDNESDAY -> 3
                Calendar.THURSDAY -> 4
                Calendar.FRIDAY -> 5
                Calendar.SATURDAY -> 6
                Calendar.SUNDAY -> 7
                else -> 1
            }
        }

        fun isMedicationScheduledOnDate(med: MedicationItem, isoDate: String): Boolean {
            if (!med.isActive) return false
            if (med.startDate.isNotBlank() && isoDate < med.startDate) return false
            if (med.endDate.isNotBlank() && isoDate > med.endDate) return false
            val dow = isoDayOfWeek(isoDate)
            return when (med.frequency) {
                ReminderFrequency.DAILY -> true
                ReminderFrequency.WEEKLY -> {
                    val allowed = med.selectedDays
                    if (allowed.isNotEmpty()) {
                        allowed.contains(dow)
                    } else if (med.startDate.isNotBlank()) {
                        isoDayOfWeek(med.startDate) == dow
                    } else {
                        true
                    }
                }
                ReminderFrequency.SELECTED_DAYS -> {
                    if (med.selectedDays.isEmpty()) true else med.selectedDays.contains(dow)
                }
            }
        }
    }

    fun generateDaysStrip(weekStartIso: String, selectedDateIso: String): List<DayItem> {
        val today = todayIsoDate()
        val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")
        val cal = parseIsoToCalendar(weekStartIso)
        val isoFmt = createSafeSimpleDateFormat("yyyy-MM-dd", Locale.US)
        val meds = _medicationsFlow.value
        val logsByDate = _doseLogsFlow.value.groupBy { it.date }

        val list = mutableListOf<DayItem>()
        for (i in 0..6) {
            val dateIso = isoFmt.format(cal.time)
            val dNum = cal.get(Calendar.DAY_OF_MONTH)
            val hasMeds = meds.any { isMedicationScheduledOnDate(it, dateIso) } ||
                !logsByDate[dateIso].isNullOrEmpty()
            list.add(
                DayItem(
                    dayOfWeek = dayLetters[i],
                    dateNumber = dNum,
                    isoDate = dateIso,
                    isSelected = dateIso == selectedDateIso,
                    isToday = dateIso == today,
                    hasMedications = hasMeds,
                )
            )
            cal.add(Calendar.DAY_OF_MONTH, 1)
        }
        return list
    }

    fun getScheduledDosesForDate(isoDate: String): List<ScheduledDoseItem> {
        val today = todayIsoDate()
        val isPastDate = isoDate < today
        val activeMeds = _medicationsFlow.value
        val activeMap = activeMeds.associateBy { it.id }
        val logsForDate = _doseLogsFlow.value.filter { it.date == isoDate }
        val logByMedId = logsForDate.associateBy { it.medicationId }

        val result = mutableListOf<ScheduledDoseItem>()
        val handledMedIds = mutableSetOf<String>()

        // 1. Always preserve recorded historical logs for this date FIRST (using immutable snapshots)
        logsForDate.forEach { log ->
            handledMedIds.add(log.medicationId)
            val activeMed = activeMap[log.medicationId]
            result.add(
                ScheduledDoseItem(
                    medicationId = log.medicationId,
                    medication = activeMed,
                    name = log.medicationName,
                    dosage = log.dosage,
                    tabletCount = log.tabletCount,
                    instructions = log.instructions,
                    scheduledTime = log.scheduledTime,
                    date = isoDate,
                    status = log.status,
                    actualTakenTime = log.actualTakenTime,
                    reminderEnabled = activeMed?.reminderEnabled ?: false,
                    isHistoricalOnly = activeMed == null || isPastDate,
                )
            )
        }

        // 2. Add active medications scheduled on this date that do not have a log yet
        activeMeds.filter { isMedicationScheduledOnDate(it, isoDate) && !handledMedIds.contains(it.id) }
            .forEach { med ->
                // On past dates without a taken/skipped record, show as MISSED so adherence is accurate
                val defaultStatus = if (isPastDate) DoseStatus.MISSED else DoseStatus.PENDING
                result.add(
                    ScheduledDoseItem(
                        medicationId = med.id,
                        medication = med,
                        name = med.name,
                        dosage = med.dosage,
                        tabletCount = med.tabletCount,
                        instructions = med.instructions,
                        scheduledTime = med.timeText,
                        date = isoDate,
                        status = defaultStatus,
                        actualTakenTime = null,
                        reminderEnabled = med.reminderEnabled,
                        isHistoricalOnly = false,
                    )
                )
            }

        return result.sortedBy { parseTimeMinutes(it.scheduledTime) }
    }

    fun getMedicationData(
        selectedDateIso: String = todayIsoDate(),
        weekStartIso: String = mondayOfWeekFor(selectedDateIso),
    ): MedicationRoutineData {
        val today = todayIsoDate()
        val dosesForDate = getScheduledDosesForDate(selectedDateIso)
        val totalCount = dosesForDate.size
        val takenCount = dosesForDate.count { it.status == DoseStatus.TAKEN }
        val skippedCount = dosesForDate.count { it.status == DoseStatus.SKIPPED }
        val missedCount = dosesForDate.count { it.status == DoseStatus.MISSED }
        val remainingCount = dosesForDate.count { it.status == DoseStatus.PENDING }
        val fraction = if (totalCount > 0) takenCount.toFloat() / totalCount.toFloat() else 0f

        val nextPending = dosesForDate.firstOrNull { it.status == DoseStatus.PENDING }
        val globalRem = _globalRemindersEnabledFlow.value

        val progressMessage = when {
            totalCount == 0 -> "No medications scheduled for ${if (selectedDateIso == today) "today" else formatReadableDate(selectedDateIso)}."
            takenCount == totalCount -> "All scheduled doses completed! Great job staying on track."
            remainingCount == 0 && (skippedCount > 0 || missedCount > 0) -> {
                val parts = buildList {
                    if (takenCount > 0) add("$takenCount taken")
                    if (skippedCount > 0) add("$skippedCount skipped")
                    if (missedCount > 0) add("$missedCount missed")
                }
                "Schedule closed: ${parts.joinToString(" · ")}."
            }
            nextPending != null -> {
                val remLabel = if (remainingCount == 1) "1 dose remaining" else "$remainingCount doses remaining"
                "$remLabel · Next at ${nextPending.scheduledTime}."
            }
            else -> "$takenCount of $totalCount doses completed."
        }

        val dynamicUser = LoggedInUser.name.ifBlank {
            ProfileRepository.getCurrentProfile().fullName.ifBlank { "USER" }
        }

        val upcomingNoteText = when {
            nextPending == null && totalCount == 0 -> "Tap '+' above to add your prescribed medications."
            nextPending == null -> "All scheduled doses handled for ${if (selectedDateIso == today) "today" else formatReadableDate(selectedDateIso)}."
            !globalRem -> "Reminders paused globally · Tap bell to enable"
            !nextPending.reminderEnabled -> "Reminder off for this medication · Tap to edit"
            else -> "Reminder on · Scheduled for ${nextPending.scheduledTime}"
        }

        return MedicationRoutineData(
            categoryText = "MEDICATION REMINDERS · ${dynamicUser.uppercase(Locale.ENGLISH)}",
            title = "A little daily routine",
            selectedDateIso = selectedDateIso,
            scheduleHeaderTitle = formatShortDayLabel(selectedDateIso),
            displayedMonthLabel = formatMonthYear(selectedDateIso),
            daysStrip = generateDaysStrip(weekStartIso, selectedDateIso),
            totalDoses = totalCount,
            takenDoses = takenCount,
            skippedDoses = skippedCount,
            missedDoses = missedCount,
            remainingDoses = remainingCount,
            dosesTakenText = "$takenCount of $totalCount doses taken",
            progressFraction = fraction,
            nextReminderText = progressMessage,
            hasUpcomingDose = nextPending != null,
            upcomingDoseId = nextPending?.medicationId,
            upcomingTime = nextPending?.scheduledTime ?: if (totalCount > 0) "Done" else "--:--",
            upcomingTitle = nextPending?.name ?: if (totalCount > 0) "All doses complete" else "No medications yet",
            upcomingSubtitle = nextPending?.subtitleText ?: if (totalCount > 0) {
                "$takenCount taken · $skippedCount skipped · $missedCount missed"
            } else {
                "Tap '+' to add your first medication"
            },
            upcomingInstructions = nextPending?.instructions.orEmpty(),
            upcomingNote = upcomingNoteText,
            upcomingReminderEnabled = globalRem && (nextPending?.reminderEnabled ?: true),
            scheduledDoses = dosesForDate,
            allMedications = getCurrentList(),
            manageButtonText = "+ Add new medication",
        )
    }

    fun getFilteredHistory(
        range: HistoryRangeFilter,
        statusFilter: HistoryStatusFilter,
        customStartDate: String,
        customEndDate: String,
    ): List<MedicationDoseLog> {
        val today = todayIsoDate()
        val yesterday = yesterdayIsoDate()
        val (startIso, endIso) = when (range) {
            HistoryRangeFilter.YESTERDAY -> yesterday to yesterday
            HistoryRangeFilter.PAST_WEEK -> daysAgoIsoDate(7) to today
            HistoryRangeFilter.PAST_MONTH -> daysAgoIsoDate(30) to today
            HistoryRangeFilter.ALL_TIME -> "" to ""
            HistoryRangeFilter.CUSTOM -> customStartDate to customEndDate
        }

        // Start with explicit recorded dose logs (preserves edited/deleted medications)
        val combined = mutableMapOf<String, MedicationDoseLog>()
        _doseLogsFlow.value.forEach { log ->
            if ((startIso.isBlank() || log.date >= startIso) &&
                (endIso.isBlank() || log.date <= endIso)
            ) {
                combined["${log.medicationId}_${log.date}"] = log
            }
        }

        // Also synthesize implicit MISSED entries for past dates (within range, up to 30 days back)
        // for active medications whose startDate <= date and had no recorded status
        if (range != HistoryRangeFilter.ALL_TIME) {
            val scanStart = startIso.ifBlank { daysAgoIsoDate(30) }
            val scanEnd = if (endIso.isNotBlank() && endIso < yesterday) endIso else yesterday
            if (scanStart <= scanEnd) {
                var cursor = scanStart
                var guard = 0
                while (cursor <= scanEnd && guard < 90) {
                    _medicationsFlow.value.filter { isMedicationScheduledOnDate(it, cursor) }.forEach { med ->
                        val key = "${med.id}_$cursor"
                        if (!combined.containsKey(key)) {
                            combined[key] = MedicationDoseLog(
                                id = "missed_$key",
                                medicationId = med.id,
                                medicationName = med.name,
                                dosage = med.dosage,
                                tabletCount = med.tabletCount,
                                instructions = med.instructions,
                                scheduledTime = med.timeText,
                                date = cursor,
                                status = DoseStatus.MISSED,
                                actualTakenTime = null,
                            )
                        }
                    }
                    cursor = shiftIsoDate(cursor, 1)
                    guard++
                }
            }
        }

        return combined.values
            .filter { log ->
                when (statusFilter) {
                    HistoryStatusFilter.ALL -> log.status != DoseStatus.PENDING
                    HistoryStatusFilter.TAKEN -> log.status == DoseStatus.TAKEN
                    HistoryStatusFilter.SKIPPED -> log.status == DoseStatus.SKIPPED
                    HistoryStatusFilter.MISSED -> log.status == DoseStatus.MISSED
                }
            }
            .sortedWith(
                compareByDescending<MedicationDoseLog> { it.date }
                    .thenBy { parseTimeMinutes(it.scheduledTime) }
            )
    }

    private fun rescheduleAlarmsIfPatient(userEmail: String, medications: List<MedicationItem>, globalEnabled: Boolean) {
        if (sessionManager?.getSession()?.isCaregiver == true) return
        MedicationReminderScheduler.rescheduleAllForUser(
            context = MedicationReminderScheduler.getAppContext(),
            userEmail = userEmail,
            medications = medications,
            globalRemindersEnabled = globalEnabled,
        )
    }

    suspend fun loadMedications(email: String, forceRefresh: Boolean = false) = withContext(Dispatchers.IO) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        if (userEmail.isBlank()) return@withContext

        // If switching user accounts, reset in-memory state immediately for strict isolation
        val isSameUser = loadedUserEmail.equals(userEmail, ignoreCase = true)
        if (!isSameUser) {
            _medicationsFlow.value = emptyList()
            _doseLogsFlow.value = emptyList()
            _globalRemindersEnabledFlow.value = true
            lastFetchedAtMs = 0L
            loadedUserEmail = userEmail
        } else if (!forceRefresh && (System.currentTimeMillis() - lastFetchedAtMs) < CACHE_TTL_MS) {
            return@withContext
        }

        // 1. Load cached data for this specific user from DataStore immediately
        if (sessionManager != null) {
            val medsJson = sessionManager.loadJsonData("medications_v2", userEmail)
            if (!medsJson.isNullOrBlank()) {
                _medicationsFlow.value = parseMedicationsJson(medsJson)
            }
            val logsJson = sessionManager.loadJsonData("medication_logs_v2", userEmail)
            if (!logsJson.isNullOrBlank()) {
                _doseLogsFlow.value = parseDoseLogsJson(logsJson)
            }
            val prefsJson = sessionManager.loadJsonData("medication_prefs_v2", userEmail)
            if (!prefsJson.isNullOrBlank()) {
                try {
                    val obj = JSONObject(prefsJson)
                    _globalRemindersEnabledFlow.value = obj.optBoolean("reminders_enabled", true)
                } catch (_: Exception) {}
            }
            syncNextMedicationToDashboard(userEmail)
        }

        // 2. Sync authoritative state from PHP/MySQL backend
        fetchFromBackend(userEmail)

        // 3. Schedule local alarms for active reminders (Patient device only)
        rescheduleAlarmsIfPatient(userEmail, _medicationsFlow.value, _globalRemindersEnabledFlow.value)
    }

    suspend fun addMedication(
        email: String,
        name: String,
        dosage: String,
        tabletCount: String,
        instructions: String,
        time: String,
        startDate: String,
        endDate: String,
        frequency: ReminderFrequency,
        selectedDays: Set<Int>,
        notes: String,
        reminderEnabled: Boolean,
    ): Result<MedicationItem> {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        if (userEmail.isBlank()) return Result.failure(IllegalStateException("User not signed in."))

        val cleanStart = startDate.ifBlank { todayIsoDate() }
        val cleanDays = if (frequency == ReminderFrequency.DAILY) {
            setOf(1, 2, 3, 4, 5, 6, 7)
        } else if (selectedDays.isEmpty()) {
            setOf(isoDayOfWeek(cleanStart))
        } else {
            selectedDays
        }

        val tempId = "local_${System.currentTimeMillis()}"
        var newItem = MedicationItem(
            id = tempId,
            name = name.trim(),
            dosage = dosage.trim(),
            tabletCount = tabletCount.trim().ifBlank { "1 tablet" },
            instructions = instructions.trim(),
            timeText = time.trim().ifBlank { "08:00 AM" },
            startDate = cleanStart,
            endDate = endDate.trim(),
            frequency = frequency,
            selectedDays = cleanDays,
            notes = notes.trim(),
            reminderEnabled = reminderEnabled,
            isActive = true,
        )

        // Persist to backend first to get canonical MySQL ID (falls back cleanly to local ID if offline)
        val backendId = postMedicationAddToBackend(userEmail, newItem)
        if (!backendId.isNullOrBlank()) {
            newItem = newItem.copy(id = backendId)
        }

        val updated = _medicationsFlow.value + newItem
        _medicationsFlow.value = updated
        persistLocal(userEmail)
        rescheduleAlarmsIfPatient(userEmail, updated, _globalRemindersEnabledFlow.value)
        return Result.success(newItem)
    }

    suspend fun editMedication(
        email: String,
        id: String,
        name: String,
        dosage: String,
        tabletCount: String,
        instructions: String,
        time: String,
        startDate: String,
        endDate: String,
        frequency: ReminderFrequency,
        selectedDays: Set<Int>,
        notes: String,
        reminderEnabled: Boolean,
    ): Result<Unit> {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        val cleanStart = startDate.ifBlank { todayIsoDate() }
        val cleanDays = if (frequency == ReminderFrequency.DAILY) {
            setOf(1, 2, 3, 4, 5, 6, 7)
        } else if (selectedDays.isEmpty()) {
            setOf(isoDayOfWeek(cleanStart))
        } else {
            selectedDays
        }

        // Edit active medication definition ONLY; do NOT touch historical dose logs!
        val updated = _medicationsFlow.value.map { med ->
            if (med.id == id) {
                med.copy(
                    name = name.trim(),
                    dosage = dosage.trim(),
                    tabletCount = tabletCount.trim().ifBlank { "1 tablet" },
                    instructions = instructions.trim(),
                    timeText = time.trim().ifBlank { "08:00 AM" },
                    startDate = cleanStart,
                    endDate = endDate.trim(),
                    frequency = frequency,
                    selectedDays = cleanDays,
                    notes = notes.trim(),
                    reminderEnabled = reminderEnabled,
                )
            } else {
                med
            }
        }
        _medicationsFlow.value = updated
        persistLocal(userEmail)

        val edited = updated.find { it.id == id }
        if (edited != null) {
            postMedicationEditToBackend(userEmail, edited)
        }
        rescheduleAlarmsIfPatient(userEmail, updated, _globalRemindersEnabledFlow.value)
        return Result.success(Unit)
    }

    suspend fun deleteMedication(email: String, id: String): Result<Unit> {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        // Remove from active schedule list while KEEPING all historical logs in _doseLogsFlow!
        val updated = _medicationsFlow.value.filter { it.id != id }
        _medicationsFlow.value = updated
        persistLocal(userEmail)
        postMedicationDeleteToBackend(userEmail, id)
        rescheduleAlarmsIfPatient(userEmail, updated, _globalRemindersEnabledFlow.value)
        return Result.success(Unit)
    }

    suspend fun setDoseStatus(
        email: String,
        medicationId: String,
        dateIso: String,
        status: DoseStatus,
    ) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        val activeMed = _medicationsFlow.value.find { it.id == medicationId }
        val existingLog = _doseLogsFlow.value.find { it.medicationId == medicationId && it.date == dateIso }

        val snapName = existingLog?.medicationName ?: activeMed?.name ?: return
        val snapDosage = existingLog?.dosage ?: activeMed?.dosage.orEmpty()
        val snapTablets = existingLog?.tabletCount ?: activeMed?.tabletCount ?: "1 tablet"
        val snapInstr = existingLog?.instructions ?: activeMed?.instructions.orEmpty()
        val snapTime = existingLog?.scheduledTime ?: activeMed?.timeText ?: "08:00 AM"
        val actualTaken = if (status == DoseStatus.TAKEN) currentTimestampDisplay() else null

        // Deduplicate strictly on (medicationId, dateIso)
        val filtered = _doseLogsFlow.value.filterNot { it.medicationId == medicationId && it.date == dateIso }
        val newLogs = if (status == DoseStatus.PENDING) {
            filtered
        } else {
            val entry = MedicationDoseLog(
                id = existingLog?.id ?: "log_${medicationId}_$dateIso",
                medicationId = medicationId,
                medicationName = snapName,
                dosage = snapDosage,
                tabletCount = snapTablets,
                instructions = snapInstr,
                scheduledTime = snapTime,
                date = dateIso,
                status = status,
                actualTakenTime = actualTaken,
            )
            listOf(entry) + filtered
        }

        _doseLogsFlow.value = newLogs
        persistLocal(userEmail)

        postDoseStatusToBackend(
            email = userEmail,
            medicationId = medicationId,
            dateIso = dateIso,
            status = status,
            actualTakenTime = actualTaken,
            name = snapName,
            dosage = snapDosage,
            tabletCount = snapTablets,
            instructions = snapInstr,
            scheduledTime = snapTime,
        )
    }

    suspend fun toggleTaken(email: String, id: String, dateIso: String = todayIsoDate()) {
        val existing = _doseLogsFlow.value.find { it.medicationId == id && it.date == dateIso }
        val newStatus = if (existing?.status == DoseStatus.TAKEN) DoseStatus.PENDING else DoseStatus.TAKEN
        setDoseStatus(email, id, dateIso, newStatus)
    }

    suspend fun setGlobalRemindersEnabled(email: String, enabled: Boolean) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }.trim()
        _globalRemindersEnabledFlow.value = enabled
        persistLocal(userEmail)
        rescheduleAlarmsIfPatient(userEmail, _medicationsFlow.value, enabled)
        postReminderPrefsToBackend(userEmail, enabled)
    }

    private suspend fun persistLocal(email: String) {
        if (sessionManager != null && email.isNotBlank()) {
            try {
                val medsArr = JSONArray()
                _medicationsFlow.value.forEach { med ->
                    medsArr.put(
                        JSONObject().apply {
                            put("id", med.id)
                            put("name", med.name)
                            put("dosage", med.dosage)
                            put("tablet_count", med.tabletCount)
                            put("instructions", med.instructions)
                            put("scheduled_time", med.timeText)
                            put("start_date", med.startDate)
                            put("end_date", med.endDate)
                            put("frequency", med.frequency.name)
                            put("selected_days", med.selectedDays.sorted().joinToString(","))
                            put("notes", med.notes)
                            put("reminder_enabled", med.reminderEnabled)
                            put("is_active", med.isActive)
                        }
                    )
                }
                sessionManager.saveJsonData("medications_v2", email, medsArr.toString())

                val logsArr = JSONArray()
                _doseLogsFlow.value.forEach { log ->
                    logsArr.put(
                        JSONObject().apply {
                            put("id", log.id)
                            put("medication_id", log.medicationId)
                            put("medication_name_snapshot", log.medicationName)
                            put("dosage_snapshot", log.dosage)
                            put("tablet_count_snapshot", log.tabletCount)
                            put("instructions_snapshot", log.instructions)
                            put("scheduled_time_snapshot", log.scheduledTime)
                            put("dose_date", log.date)
                            put("status", log.status.name)
                            put("actual_taken_time", log.actualTakenTime ?: JSONObject.NULL)
                        }
                    )
                }
                sessionManager.saveJsonData("medication_logs_v2", email, logsArr.toString())

                val prefsObj = JSONObject().apply {
                    put("reminders_enabled", _globalRemindersEnabledFlow.value)
                }
                sessionManager.saveJsonData("medication_prefs_v2", email, prefsObj.toString())
            } catch (_: Exception) {}
        }
        syncNextMedicationToDashboard(email)
    }

    private suspend fun syncNextMedicationToDashboard(email: String) {
        val todayDoses = getScheduledDosesForDate(todayIsoDate())
        val upcoming = todayDoses.firstOrNull { it.status == DoseStatus.PENDING } ?: todayDoses.firstOrNull()
        val dashRepo = DashboardRepository(sessionManager)
        if (upcoming != null) {
            dashRepo.updateNextMedication(
                email = email,
                title = "Your next medication",
                subtitle = "${upcoming.name} · ${upcoming.dosage}",
                time = upcoming.scheduledTime,
                isTaken = upcoming.status == DoseStatus.TAKEN,
            )
        } else {
            dashRepo.updateNextMedication(
                email = email,
                title = "Your next medication",
                subtitle = "No medications scheduled today",
                time = "--:--",
                isTaken = false,
            )
        }
    }

    private fun parseMedicationsJson(json: String): List<MedicationItem> {
        val list = mutableListOf<MedicationItem>()
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(parseSingleMedication(obj))
            }
        } catch (_: Exception) {}
        return list
    }

    private fun parseSingleMedication(obj: JSONObject): MedicationItem {
        val freqStr = obj.optString("frequency", "DAILY").uppercase(Locale.US)
        val freq = try {
            ReminderFrequency.valueOf(freqStr)
        } catch (_: Exception) {
            ReminderFrequency.DAILY
        }
        val daysCsv = obj.optString("selected_days", "1,2,3,4,5,6,7")
        val days = daysCsv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()
            .ifEmpty { setOf(1, 2, 3, 4, 5, 6, 7) }

        return MedicationItem(
            id = obj.optString("id"),
            name = obj.optString("name"),
            dosage = obj.optString("dosage"),
            tabletCount = obj.optString("tablet_count", "1 tablet").ifBlank { "1 tablet" },
            instructions = obj.optString("instructions", ""),
            timeText = obj.optString("scheduled_time", obj.optString("time", "08:00 AM")).ifBlank { "08:00 AM" },
            startDate = obj.optString("start_date", ""),
            endDate = obj.optString("end_date", ""),
            frequency = freq,
            selectedDays = days,
            notes = obj.optString("notes", ""),
            reminderEnabled = obj.optBoolean("reminder_enabled", true),
            isActive = obj.optBoolean("is_active", true),
        )
    }

    private fun parseDoseLogsJson(json: String): List<MedicationDoseLog> {
        val list = mutableListOf<MedicationDoseLog>()
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val statusStr = obj.optString("status", "PENDING").uppercase(Locale.US)
                val status = try {
                    DoseStatus.valueOf(statusStr)
                } catch (_: Exception) {
                    DoseStatus.PENDING
                }
                val takenRaw = if (obj.isNull("actual_taken_time")) null else obj.optString("actual_taken_time").ifBlank { null }
                list.add(
                    MedicationDoseLog(
                        id = obj.optString("id", "log_$i"),
                        medicationId = obj.optString("medication_id"),
                        medicationName = obj.optString("medication_name_snapshot"),
                        dosage = obj.optString("dosage_snapshot"),
                        tabletCount = obj.optString("tablet_count_snapshot", "1 tablet"),
                        instructions = obj.optString("instructions_snapshot", ""),
                        scheduledTime = obj.optString("scheduled_time_snapshot", "08:00 AM"),
                        date = obj.optString("dose_date"),
                        status = status,
                        actualTakenTime = takenRaw,
                    )
                )
            }
        } catch (_: Exception) {}
        return list
    }

    private suspend fun fetchFromBackend(email: String) {
        val actorEmail = sessionManager?.getSession()?.actorEmail.orEmpty()
        withContext(Dispatchers.IO) {
            val encodedEmail = try {
                URLEncoder.encode(email, "UTF-8")
            } catch (_: Exception) {
                email
            }
            val encActor = try {
                URLEncoder.encode(actorEmail, "UTF-8")
            } catch (_: Exception) {
                actorEmail
            }
            val qs = if (encActor.isNotBlank()) "email=$encodedEmail&actor_email=$encActor" else "email=$encodedEmail"
            for (base in BackendConfig.resolveBaseUrls()) {
                try {
                    val req = Request.Builder()
                        .url("$base/medication/medication_list.php?$qs")
                        .addHeader("ngrok-skip-browser-warning", "true")
                        .get()
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val safe = BackendConfig.parseSafeJsonResponse(resp)
                        val obj = safe.json
                        if (obj != null && safe.isHttpSuccess) {
                            BackendConfig.markUrlWorking(base)
                            if (obj.optBoolean("success", false)) {
                                val medsArr = obj.optJSONArray("medications")
                                val parsedMeds = mutableListOf<MedicationItem>()
                                if (medsArr != null) {
                                    for (i in 0 until medsArr.length()) {
                                        parsedMeds.add(parseSingleMedication(medsArr.getJSONObject(i)))
                                    }
                                }
                                val logsArr = obj.optJSONArray("dose_logs")
                                val parsedLogs = if (logsArr != null) {
                                    parseDoseLogsJson(logsArr.toString())
                                } else {
                                    emptyList()
                                }
                                val prefsObj = obj.optJSONObject("reminder_prefs")
                                val remEnabled = prefsObj?.optBoolean("reminders_enabled", true) ?: true

                                _medicationsFlow.value = parsedMeds
                                _doseLogsFlow.value = parsedLogs
                                _globalRemindersEnabledFlow.value = remEnabled
                                persistLocal(email)
                                lastFetchedAtMs = System.currentTimeMillis()
                                return@withContext
                            }
                            lastFetchedAtMs = System.currentTimeMillis()
                            return@withContext
                        } else {
                            BackendConfig.markUrlFailed(base)
                        }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    BackendConfig.markUrlFailed(base, e)
                }
            }
        }
    }

    private suspend fun postMedicationAddToBackend(email: String, item: MedicationItem): String? {
        val actorEmail = sessionManager?.getSession()?.actorEmail.orEmpty()
        return withContext(Dispatchers.IO) {
            val json = JSONObject().apply {
                put("email", email)
                if (actorEmail.isNotBlank()) put("actor_email", actorEmail)
                put("action", "add")
                put("name", item.name)
                put("dosage", item.dosage)
                put("tablet_count", item.tabletCount)
                put("scheduled_time", item.timeText)
                put("start_date", item.startDate)
                put("end_date", item.endDate)
                put("frequency", item.frequency.name)
                put("selected_days", item.selectedDays.sorted().joinToString(","))
                put("instructions", item.instructions)
                put("notes", item.notes)
                put("reminder_enabled", if (item.reminderEnabled) 1 else 0)
            }
            val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            for (base in BackendConfig.resolveBaseUrls()) {
                try {
                    val req = Request.Builder()
                        .url("$base/medication/medication_save.php")
                        .addHeader("ngrok-skip-browser-warning", "true")
                        .post(body)
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val safe = BackendConfig.parseSafeJsonResponse(resp)
                        val respObj = safe.json
                        if (respObj != null && safe.isHttpSuccess) {
                            BackendConfig.markUrlWorking(base)
                            if (respObj.optBoolean("success", false)) {
                                val newId = respObj.optString("id")
                                if (newId.isNotBlank() && newId != "0") {
                                    return@withContext newId
                                }
                            }
                        } else {
                            BackendConfig.markUrlFailed(base)
                        }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    BackendConfig.markUrlFailed(base, e)
                }
            }
            null
        }
    }

    private suspend fun postMedicationEditToBackend(email: String, item: MedicationItem) {
        withContext(Dispatchers.IO) {
            val json = JSONObject().apply {
                put("email", email)
                put("action", "edit")
                put("id", item.id)
                put("name", item.name)
                put("dosage", item.dosage)
                put("tablet_count", item.tabletCount)
                put("scheduled_time", item.timeText)
                put("start_date", item.startDate)
                put("end_date", item.endDate)
                put("frequency", item.frequency.name)
                put("selected_days", item.selectedDays.sorted().joinToString(","))
                put("instructions", item.instructions)
                put("notes", item.notes)
                put("reminder_enabled", if (item.reminderEnabled) 1 else 0)
            }
            postRawJsonToSave(json)
        }
    }

    private suspend fun postMedicationDeleteToBackend(email: String, id: String) {
        withContext(Dispatchers.IO) {
            val json = JSONObject().apply {
                put("email", email)
                put("action", "delete")
                put("id", id)
            }
            postRawJsonToSave(json)
        }
    }

    private suspend fun postDoseStatusToBackend(
        email: String,
        medicationId: String,
        dateIso: String,
        status: DoseStatus,
        actualTakenTime: String?,
        name: String,
        dosage: String,
        tabletCount: String,
        instructions: String,
        scheduledTime: String,
    ) {
        withContext(Dispatchers.IO) {
            val json = JSONObject().apply {
                put("email", email)
                put("action", "set_dose_status")
                put("id", medicationId)
                put("dose_date", dateIso)
                put("status", status.name)
                put("actual_taken_time", actualTakenTime ?: "")
                put("medication_name", name)
                put("dosage", dosage)
                put("tablet_count", tabletCount)
                put("instructions", instructions)
                put("scheduled_time", scheduledTime)
            }
            postRawJsonToSave(json)
        }
    }

    private suspend fun postReminderPrefsToBackend(email: String, enabled: Boolean) {
        withContext(Dispatchers.IO) {
            val json = JSONObject().apply {
                put("email", email)
                put("action", "save_prefs")
                put("reminders_enabled", if (enabled) 1 else 0)
            }
            postRawJsonToSave(json)
        }
    }

    private fun postRawJsonToSave(json: JSONObject) {
        val actorEmail = sessionManager?.getSession()?.actorEmail.orEmpty()
        if (actorEmail.isNotBlank() && !json.has("actor_email")) {
            json.put("actor_email", actorEmail)
        }
        val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        for (base in BackendConfig.getPreferredBaseUrls()) {
            try {
                val req = Request.Builder()
                    .url("$base/medication/medication_save.php")
                    .addHeader("ngrok-skip-browser-warning", "true")
                    .post(body)
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        BackendConfig.markUrlWorking(base)
                        return
                    } else {
                        BackendConfig.markUrlFailed(base)
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                BackendConfig.markUrlFailed(base, e)
            }
        }
    }
}
