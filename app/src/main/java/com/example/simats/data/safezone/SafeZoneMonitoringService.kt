package com.example.simats.data.safezone

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.simats.MainActivity
import com.example.simats.R
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import java.util.Locale

class SafeZoneMonitoringService : Service() {

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback
    private lateinit var notificationManager: NotificationManager
    private val safeZoneRepository = SafeZoneRepository()

    companion object {
        const val ACTION_START = "ACTION_START_SAFE_ZONE"
        const val ACTION_STOP = "ACTION_STOP_SAFE_ZONE"

        private const val ONGOING_NOTIFICATION_ID = 9101
        private const val ALERT_NOTIFICATION_ID = 9102

        private const val CHANNEL_ONGOING_ID = "safe_zone_channel_ongoing"
        private const val CHANNEL_ALERT_ID = "safe_zone_channel_alerts"

        fun startService(context: Context) {
            val intent = Intent(context, SafeZoneMonitoringService::class.java).apply {
                action = ACTION_START
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Exception) {}
        }

        fun stopService(context: Context) {
            val intent = Intent(context, SafeZoneMonitoringService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {}
        }
    }

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannels()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val location = result.lastLocation ?: return
                safeZoneRepository.onLocationUpdated(
                    context = applicationContext,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    accuracyMeters = location.accuracy,
                )
                updateOngoingNotification(location.latitude, location.longitude)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopLocationMonitoring()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                startLocationMonitoring()
            }
            else -> {
                startLocationMonitoring()
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        stopLocationMonitoring()
        safeZoneRepository.setServiceRunning(false)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Ongoing channel for foreground service (low noise)
            val ongoingChannel = NotificationChannel(
                CHANNEL_ONGOING_ID,
                "Safe Zone Ongoing Tracking",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Shows real-time safe zone monitoring status"
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(ongoingChannel)

            // Alert channel for safe zone exit (high priority, heads-up sound/vibration)
            val alertChannel = NotificationChannel(
                CHANNEL_ALERT_ID,
                "Safe Zone Alerts",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Emergency warnings when leaving your safe zone"
                enableVibration(true)
                enableLights(true)
                lightColor = Color.RED
                setShowBadge(true)
            }
            notificationManager.createNotificationChannel(alertChannel)
        }
    }

    private fun buildPendingIntent(): PendingIntent {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("navigate_to", "safe_zone")
        }
        return PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildOngoingNotification(
        statusText: String = "Safe Zone Active · Monitoring GPS",
        subText: String = "Protecting your safety in real-time",
    ): Notification {
        val pendingIntent = buildPendingIntent()
        return NotificationCompat.Builder(this, CHANNEL_ONGOING_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Safe Zone Monitoring")
            .setContentText(statusText)
            .setSubText(subText)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun updateOngoingNotification(latitude: Double, longitude: Double) {
        val status = SafeZoneRepository.getCurrentStatus()
        val config = SafeZoneRepository.getCurrentConfig()

        val (title, contentText, isOutside) = when (status) {
            SafeZoneStatus.SAFE -> {
                val dist = SafeZoneRepository.getCurrentState().distanceFromCenterMeters.toInt()
                Triple("Safe Zone Active", "Inside ${config?.name ?: "Safe Zone"} (${dist}m from center)", false)
            }
            SafeZoneStatus.OUTSIDE_SAFE_ZONE -> {
                val dist = SafeZoneRepository.getCurrentState().distanceFromBoundaryMeters.toInt()
                Triple("⚠️ Outside Safe Zone!", "Warning! You have moved outside your safe zone (${dist}m outside)", true)
            }
            SafeZoneStatus.DISABLED -> Triple("Safe Zone Paused", "Monitoring currently disabled", false)
            SafeZoneStatus.UNCONFIGURED -> Triple("Safe Zone", "Waiting for configuration...", false)
        }

        val notification = NotificationCompat.Builder(this, CHANNEL_ONGOING_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(contentText)
            .setContentIntent(buildPendingIntent())
            .setOngoing(true)
            .setPriority(if (isOutside) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_LOW)
            .build()

        notificationManager.notify(ONGOING_NOTIFICATION_ID, notification)

        // If outside, also post high-priority alert notification
        if (isOutside) {
            val alertNotification = NotificationCompat.Builder(this, CHANNEL_ALERT_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("⚠️ Safe Zone Exit Alert")
                .setContentText("Warning! You have moved outside your Safe Zone.")
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .bigText("Warning! You have moved outside your Safe Zone.\nCoordinates: %.5f, %.5f".format(Locale.US, latitude, longitude)),
                )
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setContentIntent(buildPendingIntent())
                .setAutoCancel(true)
                .setVibrate(longArrayOf(0, 500, 200, 500))
                .build()

            notificationManager.notify(ALERT_NOTIFICATION_ID, alertNotification)
        } else {
            notificationManager.cancel(ALERT_NOTIFICATION_ID)
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLocationMonitoring() {
        val isCaregiver = com.example.simats.data.repository.SessionManager.getInstance()
            ?.getSession()?.isCaregiver == true
        if (isCaregiver) {
            safeZoneRepository.setServiceRunning(false)
            stopSelf()
            return
        }

        val fineGranted = ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

        if (!fineGranted && !coarseGranted) {
            safeZoneRepository.setLocationPermission(false)
            stopSelf()
            return
        }

        safeZoneRepository.setLocationPermission(true)
        safeZoneRepository.setServiceRunning(true)

        val notification = buildOngoingNotification(
            statusText = "Real-Time GPS & Safe Zone Active",
            subText = "Updating patient location every 6 seconds",
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    ONGOING_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
                )
            } else {
                startForeground(ONGOING_NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            startForeground(ONGOING_NOTIFICATION_ID, notification)
        }

        try {
            fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                com.google.android.gms.tasks.CancellationTokenSource().token,
            ).addOnSuccessListener { loc ->
                if (loc != null) {
                    safeZoneRepository.onLocationUpdated(
                        context = applicationContext,
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        accuracyMeters = loc.accuracy,
                    )
                    updateOngoingNotification(loc.latitude, loc.longitude)
                }
            }
        } catch (_: Exception) {}

        // Update every 5-8s reliably in foreground/background while active
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 6_000L)
            .setMinUpdateIntervalMillis(4_000L)
            .setMinUpdateDistanceMeters(0f)
            .build()

        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper(),
            )
        } catch (_: Exception) {}
    }

    private fun stopLocationMonitoring() {
        try {
            fusedLocationClient.removeLocationUpdates(locationCallback)
        } catch (_: Exception) {}
        safeZoneRepository.setServiceRunning(false)
    }
}
