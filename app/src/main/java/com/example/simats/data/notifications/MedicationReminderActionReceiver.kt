package com.example.simats.data.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.example.simats.data.repository.DoseStatus
import com.example.simats.data.repository.MedicationRepository
import com.example.simats.data.repository.SessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MedicationReminderActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_MARK_TAKEN = "com.example.simats.ACTION_MED_MARK_TAKEN"
        const val ACTION_SNOOZE = "com.example.simats.ACTION_MED_SNOOZE"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val medId = intent.getStringExtra(MedicationReminderScheduler.EXTRA_MED_ID).orEmpty()
        val userEmail = intent.getStringExtra(MedicationReminderScheduler.EXTRA_USER_EMAIL).orEmpty()
        if (medId.isBlank()) return

        val notifId = MedicationReminderScheduler.requestCodeFor(userEmail, medId)
        try {
            NotificationManagerCompat.from(context).cancel(notifId)
        } catch (_: Exception) {}

        when (intent.action) {
            ACTION_MARK_TAKEN -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val repo = MedicationRepository(SessionManager.getInstance())
                        if (userEmail.isNotBlank()) {
                            repo.setDoseStatus(
                                email = userEmail,
                                medicationId = medId,
                                dateIso = MedicationRepository.todayIsoDate(),
                                status = DoseStatus.TAKEN,
                            )
                        }
                    } catch (_: Exception) {
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            ACTION_SNOOZE -> {
                MedicationReminderScheduler.scheduleSnoozeReminder(
                    context = context,
                    sourceIntent = intent,
                    snoozeMinutes = 10,
                )
            }
        }
    }
}
