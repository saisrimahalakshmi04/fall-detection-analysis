package com.example.simats.data.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.simats.MainActivity
import com.example.simats.R
import com.example.simats.data.repository.MedicationItem
import com.example.simats.data.repository.ReminderFrequency
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object MedicationReminderScheduler {
    const val CHANNEL_ID = "fall_medication_alarm_v2"
    private const val CHANNEL_NAME = "Medication Alarm Reminders"
    private const val CHANNEL_DESC = "Ringing alarms at scheduled medication times"
    private const val PREFS_NAME = "med_reminders_alarms"
    private const val KEY_STORED_ALARMS = "stored_alarms_json"
    private const val KEY_NOTIFIED_PREFIX = "notified_"

    const val EXTRA_MED_ID = "extra_med_id"
    const val EXTRA_USER_EMAIL = "extra_user_email"
    const val EXTRA_MED_NAME = "extra_med_name"
    const val EXTRA_MED_DOSAGE = "extra_med_dosage"
    const val EXTRA_MED_TABLETS = "extra_med_tablets"
    const val EXTRA_MED_TIME = "extra_med_time"
    const val EXTRA_MED_INSTRUCTIONS = "extra_med_instructions"
    const val EXTRA_MED_FREQ = "extra_med_freq"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    const val EXTRA_MED_DAYS = "extra_med_days"
    const val EXTRA_MED_START = "extra_med_start"
    const val EXTRA_MED_END = "extra_med_end"

    @Volatile
    private var appContext: Context? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
        ensureNotificationChannel(context.applicationContext)
    }

    fun getAppContext(): Context? = appContext

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = CHANNEL_DESC
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0L, 700L, 300L, 700L, 300L, 700L)
                    setBypassDnd(true)
                    val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    val attrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    setSound(alarmUri, attrs)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun requestCodeFor(userEmail: String, medId: String): Int {
        return ("med_alarm_${userEmail.lowercase(Locale.ROOT)}_$medId").hashCode() and 0x7FFFFFFF
    }

    fun rescheduleAllForUser(
        context: Context?,
        userEmail: String,
        medications: List<MedicationItem>,
        globalRemindersEnabled: Boolean,
    ) {
        val ctx = context ?: appContext ?: return
        if (userEmail.isBlank()) return
        ensureNotificationChannel(ctx)

        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val storedArr = JSONArray()

        // Cancel previously stored alarms for this user before scheduling current ones
        val prevJson = prefs.getString(KEY_STORED_ALARMS, null)
        if (!prevJson.isNullOrBlank()) {
            try {
                val prevArr = JSONArray(prevJson)
                for (i in 0 until prevArr.length()) {
                    val obj = prevArr.getJSONObject(i)
                    val prevEmail = obj.optString("email")
                    val prevId = obj.optString("id")
                    if (prevEmail.equals(userEmail, ignoreCase = true) && prevId.isNotBlank()) {
                        cancelAlarmInternal(ctx, prevEmail, prevId)
                    } else if (prevEmail.isNotBlank()) {
                        storedArr.put(obj)
                    }
                }
            } catch (_: Exception) {}
        }

        medications.forEach { med ->
            if (globalRemindersEnabled && med.isActive && med.reminderEnabled) {
                scheduleSingleAlarm(
                    context = ctx,
                    userEmail = userEmail,
                    medId = med.id,
                    name = med.name,
                    dosage = med.dosage,
                    tablets = med.tabletCount,
                    timeText = med.timeText,
                    instructions = med.instructions,
                    frequency = med.frequency.name,
                    selectedDaysCsv = med.selectedDays.sorted().joinToString(","),
                    startDate = med.startDate,
                    endDate = med.endDate,
                )
                storedArr.put(
                    JSONObject().apply {
                        put("email", userEmail)
                        put("id", med.id)
                        put("name", med.name)
                        put("dosage", med.dosage)
                        put("tablets", med.tabletCount)
                        put("time", med.timeText)
                        put("instructions", med.instructions)
                        put("frequency", med.frequency.name)
                        put("selected_days", med.selectedDays.sorted().joinToString(","))
                        put("start_date", med.startDate)
                        put("end_date", med.endDate)
                    }
                )
            } else {
                cancelAlarmInternal(ctx, userEmail, med.id)
            }
        }

        prefs.edit().putString(KEY_STORED_ALARMS, storedArr.toString()).apply()
    }

    fun cancelAllStoredAlarmsForUser(context: Context?, userEmail: String) {
        val ctx = context ?: appContext ?: return
        if (userEmail.isBlank()) return
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prevJson = prefs.getString(KEY_STORED_ALARMS, null) ?: return
        val remaining = JSONArray()
        try {
            val prevArr = JSONArray(prevJson)
            for (i in 0 until prevArr.length()) {
                val obj = prevArr.getJSONObject(i)
                val email = obj.optString("email")
                val id = obj.optString("id")
                if (email.equals(userEmail, ignoreCase = true) && id.isNotBlank()) {
                    cancelAlarmInternal(ctx, email, id)
                } else {
                    remaining.put(obj)
                }
            }
            prefs.edit().putString(KEY_STORED_ALARMS, remaining.toString()).apply()
        } catch (_: Exception) {}
    }

    fun rescheduleFromStoredAlarms(context: Context) {
        ensureNotificationChannel(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_STORED_ALARMS, null) ?: return
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                scheduleSingleAlarm(
                    context = context,
                    userEmail = obj.optString("email"),
                    medId = obj.optString("id"),
                    name = obj.optString("name"),
                    dosage = obj.optString("dosage"),
                    tablets = obj.optString("tablets", "1 tablet"),
                    timeText = obj.optString("time", "08:00 AM"),
                    instructions = obj.optString("instructions", ""),
                    frequency = obj.optString("frequency", ReminderFrequency.DAILY.name),
                    selectedDaysCsv = obj.optString("selected_days", "1,2,3,4,5,6,7"),
                    startDate = obj.optString("start_date", ""),
                    endDate = obj.optString("end_date", ""),
                )
            }
        } catch (_: Exception) {}
    }

    fun scheduleSingleAlarm(
        context: Context,
        userEmail: String,
        medId: String,
        name: String,
        dosage: String,
        tablets: String,
        timeText: String,
        instructions: String,
        frequency: String,
        selectedDaysCsv: String,
        startDate: String,
        endDate: String,
        forceFutureDay: Boolean = false,
    ) {
        val triggerMillis = computeNextTriggerMillis(
            timeText = timeText,
            frequency = frequency,
            selectedDaysCsv = selectedDaysCsv,
            startDate = startDate,
            endDate = endDate,
            forceFutureDay = forceFutureDay,
        ) ?: return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, MedicationReminderReceiver::class.java).apply {
            putExtra(EXTRA_USER_EMAIL, userEmail)
            putExtra(EXTRA_MED_ID, medId)
            putExtra(EXTRA_MED_NAME, name)
            putExtra(EXTRA_MED_DOSAGE, dosage)
            putExtra(EXTRA_MED_TABLETS, tablets)
            putExtra(EXTRA_MED_TIME, timeText)
            putExtra(EXTRA_MED_INSTRUCTIONS, instructions)
            putExtra(EXTRA_MED_FREQ, frequency)
            putExtra(EXTRA_MED_DAYS, selectedDaysCsv)
            putExtra(EXTRA_MED_START, startDate)
            putExtra(EXTRA_MED_END, endDate)
        }

        val reqCode = requestCodeFor(userEmail, medId)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            }
        } catch (_: SecurityException) {
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            } catch (_: Exception) {}
        } catch (_: Exception) {}
    }

    private fun cancelAlarmInternal(context: Context, userEmail: String, medId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, MedicationReminderReceiver::class.java)
        val reqCode = requestCodeFor(userEmail, medId)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun scheduleSnoozeReminder(context: Context, sourceIntent: Intent, snoozeMinutes: Int = 10) {
        val medId = sourceIntent.getStringExtra(EXTRA_MED_ID).orEmpty()
        val userEmail = sourceIntent.getStringExtra(EXTRA_USER_EMAIL).orEmpty()
        if (medId.isBlank()) return
        val snoozeIntent = Intent(context, MedicationReminderReceiver::class.java).apply {
            putExtra(EXTRA_MED_ID, medId)
            putExtra(EXTRA_USER_EMAIL, userEmail)
            putExtra(EXTRA_MED_NAME, sourceIntent.getStringExtra(EXTRA_MED_NAME).orEmpty())
            putExtra(EXTRA_MED_DOSAGE, sourceIntent.getStringExtra(EXTRA_MED_DOSAGE).orEmpty())
            putExtra(EXTRA_MED_TABLETS, sourceIntent.getStringExtra(EXTRA_MED_TABLETS).orEmpty())
            putExtra(EXTRA_MED_TIME, sourceIntent.getStringExtra(EXTRA_MED_TIME).orEmpty())
            putExtra(EXTRA_MED_INSTRUCTIONS, sourceIntent.getStringExtra(EXTRA_MED_INSTRUCTIONS).orEmpty())
            putExtra(EXTRA_MED_FREQ, sourceIntent.getStringExtra(EXTRA_MED_FREQ).orEmpty())
            putExtra(EXTRA_IS_SNOOZE, true)
        }
        val reqCode = requestCodeFor(userEmail, "${medId}_snooze")
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val triggerAtMs = System.currentTimeMillis() + (snoozeMinutes * 60_000L)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            }
        } catch (_: SecurityException) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
        }
    }

    fun wasAlreadyNotifiedToday(context: Context, userEmail: String, medId: String): Boolean {
        val today = try {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        } catch (_: Exception) {
            String.format(Locale.US, "%04d-%02d-%02d", Calendar.getInstance().get(Calendar.YEAR), Calendar.getInstance().get(Calendar.MONTH) + 1, Calendar.getInstance().get(Calendar.DAY_OF_MONTH))
        }
        val key = "${KEY_NOTIFIED_PREFIX}${userEmail.lowercase(Locale.ROOT)}_${medId}_$today"
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(key, false)
    }

    fun markNotifiedToday(context: Context, userEmail: String, medId: String) {
        val today = try {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        } catch (_: Exception) {
            String.format(Locale.US, "%04d-%02d-%02d", Calendar.getInstance().get(Calendar.YEAR), Calendar.getInstance().get(Calendar.MONTH) + 1, Calendar.getInstance().get(Calendar.DAY_OF_MONTH))
        }
        val key = "${KEY_NOTIFIED_PREFIX}${userEmail.lowercase(Locale.ROOT)}_${medId}_$today"
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(key, true).apply()
    }

    private fun computeNextTriggerMillis(
        timeText: String,
        frequency: String,
        selectedDaysCsv: String,
        startDate: String,
        endDate: String,
        forceFutureDay: Boolean,
    ): Long? {
        val (hour24, minute) = parseHourMinute(timeText)
        val allowedDays = parseDaysSet(frequency, selectedDaysCsv)
        val isoFormat = try {
            SimpleDateFormat("yyyy-MM-dd", Locale.US)
        } catch (_: Exception) {
            SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH)
        }

        val now = Calendar.getInstance()
        val candidate = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour24)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (forceFutureDay || candidate.timeInMillis <= now.timeInMillis + 15_000L) {
            candidate.add(Calendar.DAY_OF_MONTH, 1)
        }

        // Search up to 365 days ahead for the next valid matching schedule day
        for (i in 0 until 365) {
            val candIso = isoFormat.format(candidate.time)
            if (endDate.isNotBlank() && candIso > endDate) {
                return null
            }
            val afterStart = startDate.isBlank() || candIso >= startDate
            val isoDayOfWeek = calendarDayToIso(candidate.get(Calendar.DAY_OF_WEEK))
            if (afterStart && allowedDays.contains(isoDayOfWeek)) {
                return candidate.timeInMillis
            }
            candidate.add(Calendar.DAY_OF_MONTH, 1)
        }
        return null
    }

    private fun parseDaysSet(frequency: String, csv: String): Set<Int> {
        if (frequency.equals(ReminderFrequency.DAILY.name, ignoreCase = true)) {
            return setOf(1, 2, 3, 4, 5, 6, 7)
        }
        val parsed = csv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()
        return if (parsed.isEmpty()) setOf(1, 2, 3, 4, 5, 6, 7) else parsed
    }

    private fun calendarDayToIso(calDay: Int): Int {
        return when (calDay) {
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

    private fun parseHourMinute(timeText: String): Pair<Int, Int> {
        val clean = timeText.trim().uppercase(Locale.US)
        val patterns = listOf("h:mm a", "hh:mm a", "H:mm", "HH:mm")
        for (pattern in patterns) {
            try {
                val cleanPattern = pattern.replace("j", "h").replace("J", "H")
                val sdf = SimpleDateFormat(cleanPattern, Locale.US)
                sdf.isLenient = true
                val date = sdf.parse(clean)
                if (date != null) {
                    val cal = Calendar.getInstance().apply { time = date }
                    return cal.get(Calendar.HOUR_OF_DAY) to cal.get(Calendar.MINUTE)
                }
            } catch (_: Exception) {}
        }
        return 8 to 0
    }
}

class MedicationReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val userEmail = intent.getStringExtra(MedicationReminderScheduler.EXTRA_USER_EMAIL).orEmpty()
        val medId = intent.getStringExtra(MedicationReminderScheduler.EXTRA_MED_ID).orEmpty()
        val medName = intent.getStringExtra(MedicationReminderScheduler.EXTRA_MED_NAME).orEmpty()
        val dosage = intent.getStringExtra(MedicationReminderScheduler.EXTRA_MED_DOSAGE).orEmpty()
        val tablets = intent.getStringExtra(MedicationReminderScheduler.EXTRA_MED_TABLETS).orEmpty()
        val timeText = intent.getStringExtra(MedicationReminderScheduler.EXTRA_MED_TIME).orEmpty()
        val instructions = intent.getStringExtra(MedicationReminderScheduler.EXTRA_MED_INSTRUCTIONS).orEmpty()
        val freq = intent.getStringExtra(MedicationReminderScheduler.EXTRA_MED_FREQ).orEmpty()
        val days = intent.getStringExtra(MedicationReminderScheduler.EXTRA_MED_DAYS).orEmpty()
        val startDate = intent.getStringExtra(MedicationReminderScheduler.EXTRA_MED_START).orEmpty()
        val endDate = intent.getStringExtra(MedicationReminderScheduler.EXTRA_MED_END).orEmpty()

        if (medId.isBlank() || medName.isBlank()) return

        MedicationReminderScheduler.ensureNotificationChannel(context)

        val isSnooze = intent.getBooleanExtra(MedicationReminderScheduler.EXTRA_IS_SNOOZE, false)
        // Prevent duplicate notifications on the same day unless this is an explicit snooze reminder
        if (isSnooze || !MedicationReminderScheduler.wasAlreadyNotifiedToday(context, userEmail, medId)) {
            if (MedicationReminderScheduler.hasNotificationPermission(context)) {
                val notifId = MedicationReminderScheduler.requestCodeFor(userEmail, medId)
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("navigate_to", "medications")
                }
                val contentPendingIntent = PendingIntent.getActivity(
                    context,
                    notifId,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )

                val takenIntent = Intent(context, MedicationReminderActionReceiver::class.java).apply {
                    action = MedicationReminderActionReceiver.ACTION_MARK_TAKEN
                    putExtra(MedicationReminderScheduler.EXTRA_MED_ID, medId)
                    putExtra(MedicationReminderScheduler.EXTRA_USER_EMAIL, userEmail)
                    putExtra(MedicationReminderScheduler.EXTRA_MED_NAME, medName)
                }
                val takenPendingIntent = PendingIntent.getBroadcast(
                    context,
                    notifId + 1,
                    takenIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )

                val snoozeIntent = Intent(context, MedicationReminderActionReceiver::class.java).apply {
                    action = MedicationReminderActionReceiver.ACTION_SNOOZE
                    putExtra(MedicationReminderScheduler.EXTRA_MED_ID, medId)
                    putExtra(MedicationReminderScheduler.EXTRA_USER_EMAIL, userEmail)
                    putExtra(MedicationReminderScheduler.EXTRA_MED_NAME, medName)
                    putExtra(MedicationReminderScheduler.EXTRA_MED_DOSAGE, dosage)
                    putExtra(MedicationReminderScheduler.EXTRA_MED_TABLETS, tablets)
                    putExtra(MedicationReminderScheduler.EXTRA_MED_TIME, timeText)
                    putExtra(MedicationReminderScheduler.EXTRA_MED_INSTRUCTIONS, instructions)
                    putExtra(MedicationReminderScheduler.EXTRA_MED_FREQ, freq)
                }
                val snoozePendingIntent = PendingIntent.getBroadcast(
                    context,
                    notifId + 2,
                    snoozeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )

                val bodyParts = buildList {
                    if (dosage.isNotBlank()) add(dosage)
                    if (tablets.isNotBlank()) add(tablets)
                    if (instructions.isNotBlank()) add(instructions)
                }
                val contentText = if (bodyParts.isNotEmpty()) {
                    "${bodyParts.joinToString(" · ")} ($timeText)"
                } else {
                    "Scheduled for $timeText"
                }

                val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

                val notification = NotificationCompat.Builder(context, MedicationReminderScheduler.CHANNEL_ID)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(if (isSnooze) "Snoozed Medicine: $medName" else "Medication Alarm: $medName")
                    .setContentText(contentText)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setCategory(NotificationCompat.CATEGORY_ALARM)
                    .setSound(alarmSound)
                    .setVibrate(longArrayOf(0L, 700L, 300L, 700L))
                    .setAutoCancel(true)
                    .setContentIntent(contentPendingIntent)
                    .addAction(R.mipmap.ic_launcher, "Mark as Taken", takenPendingIntent)
                    .addAction(R.mipmap.ic_launcher, "Remind Me Later", snoozePendingIntent)
                    .build()

                try {
                    NotificationManagerCompat.from(context).notify(
                        notifId,
                        notification,
                    )
                    MedicationReminderScheduler.markNotifiedToday(context, userEmail, medId)
                } catch (_: SecurityException) {}
            }
        }

        // Reschedule the next recurring occurrence automatically so reminders keep firing when app is closed
        MedicationReminderScheduler.scheduleSingleAlarm(
            context = context,
            userEmail = userEmail,
            medId = medId,
            name = medName,
            dosage = dosage,
            tablets = tablets,
            timeText = timeText,
            instructions = instructions,
            frequency = freq,
            selectedDaysCsv = days,
            startDate = startDate,
            endDate = endDate,
            forceFutureDay = true,
        )
    }
}

class MedicationBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            MedicationReminderScheduler.rescheduleFromStoredAlarms(context)
        }
    }
}

