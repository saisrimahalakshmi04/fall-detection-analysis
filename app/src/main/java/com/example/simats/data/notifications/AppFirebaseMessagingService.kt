package com.example.simats.data.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.simats.MainActivity
import com.example.simats.R
import com.example.simats.data.repository.BackendConfig
import com.example.simats.data.repository.NotificationTagType
import com.example.simats.data.repository.NotificationsRepository
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.SessionManager
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AppFirebaseMessagingService : FirebaseMessagingService() {

    companion object {
        private const val TAG = "AppFirebaseMsgService"
        const val EMERGENCY_CHANNEL_ID = "fall_emergency_channel"
        const val EMERGENCY_CHANNEL_NAME = "Fall & Emergency Alerts"

        fun ensureEmergencyChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                if (manager.getNotificationChannel(EMERGENCY_CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        EMERGENCY_CHANNEL_ID,
                        EMERGENCY_CHANNEL_NAME,
                        NotificationManager.IMPORTANCE_HIGH,
                    ).apply {
                        description = "Immediate real-time fall detection and SOS alerts"
                        enableVibration(true)
                        vibrationPattern = longArrayOf(0, 500, 200, 500)
                    }
                    manager.createNotificationChannel(channel)
                }
            }
        }

        fun sendTokenToBackend(email: String, token: String) {
            if (email.isBlank() || token.isBlank()) return
            CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                val client = BackendConfig.httpClient
                val payload = JSONObject().apply {
                    put("email", email)
                    put("fcm_token", token)
                    put("device_id", "android_" + Build.MODEL.replace(" ", "_"))
                    put("device_name", "${Build.MANUFACTURER} ${Build.MODEL}")
                    put("device_type", "Android")
                }
                val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())

                for (base in BackendConfig.resolveBaseUrls()) {
                    try {
                        val req = Request.Builder()
                            .url("$base/device/register_token.php")
                            .addHeader("ngrok-skip-browser-warning", "true")
                            .post(body)
                            .build()
                        client.newCall(req).execute().use { resp ->
                            if (resp.isSuccessful) {
                                BackendConfig.markUrlWorking(base)
                                Log.d(TAG, "Successfully registered FCM token with backend: $base")
                                return@launch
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
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "Refreshed FCM Token: $token")
        val sessionManager = SessionManager.getInstance(applicationContext)
        val email = runBlocking { sessionManager.getSession() }.userEmail.ifBlank {
            ProfileRepository.getCurrentProfile().email
        }
        if (email.isNotBlank()) {
            sendTokenToBackend(email, token)
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        Log.d(TAG, "FCM Message received from: ${remoteMessage.from}")

        ensureEmergencyChannel(applicationContext)

        val data = remoteMessage.data
        val title = remoteMessage.notification?.title
            ?: data["title"]
            ?: "Emergency Alert"
        val body = remoteMessage.notification?.body
            ?: data["body"]
            ?: data["details"]
            ?: "New alert received from Fall Detection System."
        val incidentId = data["incident_id"].orEmpty()
        val tagTypeStr = data["tag_type"].orEmpty()

        // Display High Priority Heads-up notification
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("navigate_to", "fall_history")
            putExtra("incident_id", incidentId)
        }

        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            (System.currentTimeMillis() and 0x7FFFFFFF).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(applicationContext, EMERGENCY_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val manager = getSystemService(NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify((System.currentTimeMillis() and 0x7FFFFFFF).toInt(), notification)

        // Also record to in-app Notifications list
        val sessionManager = SessionManager.getInstance(applicationContext)
        val userEmail = runBlocking { sessionManager.getSession() }.userEmail.ifBlank { ProfileRepository.getCurrentProfile().email }
        if (userEmail.isNotBlank()) {
            val timeText = try {
                val pattern = "h:mm a".replace("j", "h").replace("J", "H")
                SimpleDateFormat(pattern, Locale.ENGLISH).format(Date())
            } catch (_: Exception) {
                "Just now"
            }
            val tagType = when (tagTypeStr.uppercase(Locale.US)) {
                "SAFE" -> NotificationTagType.SAFE
                "NEW_REPORT" -> NotificationTagType.NEW_REPORT
                "DELIVERED" -> NotificationTagType.DELIVERED
                else -> NotificationTagType.EMERGENCY
            }
            CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                NotificationsRepository(sessionManager).addNotification(
                    email = userEmail,
                    title = title,
                    description = body,
                    timeText = timeText,
                    tagText = if (tagType == NotificationTagType.SAFE) "Safe" else "Emergency",
                    tagType = tagType,
                )
            }
        }
    }
}
