package com.example.simats.data.safezone

import android.content.Context
import android.location.Location
import com.example.simats.data.repository.ContactsRepository
import com.example.simats.data.repository.DeviceLocation
import com.example.simats.data.repository.NotificationTagType
import com.example.simats.data.repository.NotificationsRepository
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.SessionManager
import com.example.simats.ui.auth.LoggedInUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SafeZoneRepository(
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        private val _configFlow = MutableStateFlow<SafeZoneConfig?>(null)
        val configFlow: StateFlow<SafeZoneConfig?> = _configFlow.asStateFlow()

        private val _statusFlow = MutableStateFlow(SafeZoneStatus.UNCONFIGURED)
        val statusFlow: StateFlow<SafeZoneStatus> = _statusFlow.asStateFlow()

        private val _dashboardStateFlow = MutableStateFlow(SafeZoneDashboardState())
        val dashboardStateFlow: StateFlow<SafeZoneDashboardState> = _dashboardStateFlow.asStateFlow()

        private val _eventsFlow = MutableStateFlow<List<SafeZoneEvent>>(emptyList())
        val eventsFlow: StateFlow<List<SafeZoneEvent>> = _eventsFlow.asStateFlow()

        @Volatile
        private var isOutsideZoneAlertSent = false

        @Volatile
        private var lastExitAlertEpochMs = 0L

        private const val EXIT_ALERT_COOLDOWN_MS = 60_000L // 1 minute cooldown to prevent duplicate alerts

        @Volatile
        private var isLoaded = false

        fun getCurrentConfig(): SafeZoneConfig? = _configFlow.value
        fun getCurrentStatus(): SafeZoneStatus = _statusFlow.value
        fun getCurrentState(): SafeZoneDashboardState = _dashboardStateFlow.value
    }

    suspend fun loadSafeZoneData(email: String) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }
        if (sessionManager != null && userEmail.isNotBlank()) {
            val configJson = sessionManager.loadJsonData("safe_zone_config", userEmail)
            val savedConfig = SafeZoneConfig.fromJson(configJson)
            if (savedConfig != null) {
                _configFlow.value = savedConfig
            }

            val eventsJson = sessionManager.loadJsonData("safe_zone_events", userEmail)
            val savedEvents = SafeZoneEvent.listFromJson(eventsJson)
            if (savedEvents.isNotEmpty()) {
                _eventsFlow.value = savedEvents
            }

            updateDashboardState()
            isLoaded = true
        }
    }

    suspend fun saveSafeZoneConfig(email: String, config: SafeZoneConfig) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }
        _configFlow.value = config
        if (sessionManager != null && userEmail.isNotBlank()) {
            sessionManager.saveJsonData("safe_zone_config", userEmail, config.toJson())
        }
        // Reset exit state when config is saved/changed
        isOutsideZoneAlertSent = false
        updateDashboardState()
    }

    suspend fun toggleSafeZoneEnabled(email: String, isEnabled: Boolean) {
        val current = _configFlow.value ?: return
        val updated = current.copy(isEnabled = isEnabled)
        saveSafeZoneConfig(email, updated)
    }

    suspend fun deleteSafeZone(email: String) {
        val userEmail = email.ifBlank { ProfileRepository.getCurrentProfile().email }
        _configFlow.value = null
        _statusFlow.value = SafeZoneStatus.UNCONFIGURED
        isOutsideZoneAlertSent = false
        if (sessionManager != null && userEmail.isNotBlank()) {
            sessionManager.saveJsonData("safe_zone_config", userEmail, "")
        }
        updateDashboardState()
    }

    fun onLocationUpdated(
        context: Context,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Float = 0f,
    ) {
        val config = _configFlow.value

        if (config == null || !config.isConfigured) {
            _statusFlow.value = SafeZoneStatus.UNCONFIGURED
            _dashboardStateFlow.value = _dashboardStateFlow.value.copy(
                currentLatitude = latitude,
                currentLongitude = longitude,
                lastUpdateEpochMillis = System.currentTimeMillis(),
                status = SafeZoneStatus.UNCONFIGURED,
            )
            resolveCurrentAddress(context, latitude, longitude)
            return
        }

        if (!config.isEnabled) {
            _statusFlow.value = SafeZoneStatus.DISABLED
            _dashboardStateFlow.value = _dashboardStateFlow.value.copy(
                currentLatitude = latitude,
                currentLongitude = longitude,
                lastUpdateEpochMillis = System.currentTimeMillis(),
                status = SafeZoneStatus.DISABLED,
            )
            resolveCurrentAddress(context, latitude, longitude)
            return
        }

        val results = FloatArray(1)
        Location.distanceBetween(
            config.latitude,
            config.longitude,
            latitude,
            longitude,
            results,
        )
        val distanceFromCenter = results[0]
        val isInside = distanceFromCenter <= config.radiusMeters
        val distanceFromBoundary = if (isInside) {
            config.radiusMeters - distanceFromCenter
        } else {
            distanceFromCenter - config.radiusMeters
        }

        val newStatus = if (isInside) SafeZoneStatus.SAFE else SafeZoneStatus.OUTSIDE_SAFE_ZONE
        _statusFlow.value = newStatus

        _dashboardStateFlow.value = _dashboardStateFlow.value.copy(
            config = config,
            status = newStatus,
            currentLatitude = latitude,
            currentLongitude = longitude,
            distanceFromCenterMeters = distanceFromCenter,
            distanceFromBoundaryMeters = distanceFromBoundary,
            lastUpdateEpochMillis = System.currentTimeMillis(),
            events = _eventsFlow.value,
        )

        resolveCurrentAddress(context, latitude, longitude)

        // Handle State Transitions
        if (!isInside) {
            val now = System.currentTimeMillis()
            if (!isOutsideZoneAlertSent || (now - lastExitAlertEpochMs > EXIT_ALERT_COOLDOWN_MS)) {
                isOutsideZoneAlertSent = true
                lastExitAlertEpochMs = now
                triggerExitAlert(context, latitude, longitude, distanceFromCenter, distanceFromBoundary)
            }
        } else {
            // User is back inside
            if (isOutsideZoneAlertSent) {
                isOutsideZoneAlertSent = false
                triggerReturnAlert(context, latitude, longitude, distanceFromCenter)
            }
        }
    }

    private fun resolveCurrentAddress(context: Context, latitude: Double, longitude: Double) {
        scope.launch {
            try {
                val placeService = SafeZonePlaceService(context)
                val detailed = placeService.getDetailedAddress(latitude, longitude)
                if (detailed.isValid) {
                    _dashboardStateFlow.value = _dashboardStateFlow.value.copy(
                        currentPlace = detailed,
                        currentAddress = detailed.formattedAddress,
                    )
                }
            } catch (_: Exception) {}
        }
    }

    fun resolveSafeZoneAddress(context: Context, latitude: Double, longitude: Double) {
        scope.launch {
            try {
                val placeService = SafeZonePlaceService(context)
                val detailed = placeService.getDetailedAddress(latitude, longitude)
                if (detailed.isValid) {
                    _dashboardStateFlow.value = _dashboardStateFlow.value.copy(
                        safeZonePlace = detailed,
                    )
                }
            } catch (_: Exception) {}
        }
    }

    private fun triggerExitAlert(
        context: Context,
        latitude: Double,
        longitude: Double,
        distanceFromCenter: Float,
        distanceOutside: Float,
    ) {
        val now = System.currentTimeMillis()
        val mapsUrl = String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", latitude, longitude)
        val timeStr = SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date(now))
        val dateStr = SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.ENGLISH).format(Date(now))

        val userName = LoggedInUser.name.ifBlank {
            ProfileRepository.getCurrentProfile().fullName.ifBlank { "User" }
        }

        val curPlace = _dashboardStateFlow.value.currentPlace
        val addressSummary = if (curPlace.isValid && curPlace.formattedAddress != "Not available") {
            curPlace.formattedAddress
        } else {
            _dashboardStateFlow.value.currentAddress
        }

        val exitEvent = SafeZoneEvent(
            id = now.toString(),
            timestamp = now,
            eventType = "EXIT",
            latitude = latitude,
            longitude = longitude,
            distanceMeters = distanceOutside,
            address = addressSummary,
            mapsUrl = mapsUrl,
        )

        val updatedEvents = listOf(exitEvent) + _eventsFlow.value
        _eventsFlow.value = updatedEvents.take(50)

        // Persist events
        scope.launch {
            val email = ProfileRepository.getCurrentProfile().email
            if (sessionManager != null && email.isNotBlank()) {
                sessionManager.saveJsonData("safe_zone_events", email, SafeZoneEvent.listToJson(updatedEvents))
            }

            // Add notification to NotificationsRepository if emergency notifications are enabled
            if (_dashboardStateFlow.value.isEmergencyNotificationEnabled) {
                try {
                    val notifRepo = NotificationsRepository(sessionManager)
                    notifRepo.addNotification(
                        email = email,
                        title = "Safe Zone Exit Alert",
                        description = "Warning! $userName moved outside the safe zone (${distanceOutside.toInt()}m outside boundary). $addressSummary",
                        timeText = timeStr,
                        tagText = "Alert",
                        tagType = NotificationTagType.EMERGENCY,
                    )
                } catch (_: Exception) {}
            }

            // Send notification message to care circle / emergency contacts if enabled
            if (_dashboardStateFlow.value.isFamilyAlertEnabled) {
                dispatchContactAlert(userName, latitude, longitude, dateStr, mapsUrl, distanceOutside, addressSummary)
            }
        }
    }

    private fun triggerReturnAlert(
        context: Context,
        latitude: Double,
        longitude: Double,
        distanceFromCenter: Float,
    ) {
        val now = System.currentTimeMillis()
        val mapsUrl = String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", latitude, longitude)
        val timeStr = SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date(now))

        val userName = LoggedInUser.name.ifBlank {
            ProfileRepository.getCurrentProfile().fullName.ifBlank { "User" }
        }

        val curPlace = _dashboardStateFlow.value.currentPlace
        val addressSummary = if (curPlace.isValid && curPlace.formattedAddress != "Not available") {
            curPlace.formattedAddress
        } else {
            _dashboardStateFlow.value.currentAddress
        }

        val enterEvent = SafeZoneEvent(
            id = now.toString(),
            timestamp = now,
            eventType = "ENTER",
            latitude = latitude,
            longitude = longitude,
            distanceMeters = distanceFromCenter,
            address = addressSummary,
            mapsUrl = mapsUrl,
        )

        val updatedEvents = listOf(enterEvent) + _eventsFlow.value
        _eventsFlow.value = updatedEvents.take(50)

        scope.launch {
            val email = ProfileRepository.getCurrentProfile().email
            if (sessionManager != null && email.isNotBlank()) {
                sessionManager.saveJsonData("safe_zone_events", email, SafeZoneEvent.listToJson(updatedEvents))
            }

            if (_dashboardStateFlow.value.isEmergencyNotificationEnabled) {
                try {
                    val notifRepo = NotificationsRepository(sessionManager)
                    notifRepo.addNotification(
                        email = email,
                        title = "Safe Return Confirmed",
                        description = "$userName has safely returned inside the designated Safe Zone.",
                        timeText = timeStr,
                        tagText = "Safe",
                        tagType = NotificationTagType.SAFE,
                    )
                } catch (_: Exception) {}
            }
        }
    }

    private fun dispatchContactAlert(
        userName: String,
        latitude: Double,
        longitude: Double,
        dateTimeStr: String,
        mapsUrl: String,
        distanceOutside: Float,
        addressText: String,
    ) {
        val contacts = ContactsRepository.getCurrentContacts()
        if (contacts.isEmpty()) return

        val alertMessage = buildString {
            append("⚠️ SAFE ZONE WARNING: ")
            append(userName)
            append(" has moved outside the designated safe zone by ")
            append(distanceOutside.toInt())
            append(" meters on ")
            append(dateTimeStr)
            append(".\nLocation: ")
            append(addressText)
            append("\nGPS: ")
            append(mapsUrl)
        }

        scope.launch {
            try {
                val session = sessionManager?.getSession() ?: return@launch
                val contactsRepo = ContactsRepository(sessionManager)
                contactsRepo.sendSosAlert(
                    email = session.userEmail,
                    userName = userName,
                    message = alertMessage,
                    location = DeviceLocation(
                        latitude = latitude,
                        longitude = longitude,
                        displayText = mapsUrl,
                    ),
                )
            } catch (_: Exception) {}
        }
    }

    private fun updateDashboardState() {
        val config = _configFlow.value
        val status = when {
            config == null || !config.isConfigured -> SafeZoneStatus.UNCONFIGURED
            !config.isEnabled -> SafeZoneStatus.DISABLED
            _statusFlow.value != SafeZoneStatus.UNCONFIGURED -> _statusFlow.value
            else -> SafeZoneStatus.SAFE
        }
        _statusFlow.value = status
        _dashboardStateFlow.value = _dashboardStateFlow.value.copy(
            config = config,
            status = status,
            events = _eventsFlow.value,
        )
    }

    fun setServiceRunning(isRunning: Boolean) {
        _dashboardStateFlow.value = _dashboardStateFlow.value.copy(isServiceRunning = isRunning)
    }

    fun setLocationPermission(hasPermission: Boolean) {
        _dashboardStateFlow.value = _dashboardStateFlow.value.copy(hasLocationPermission = hasPermission)
    }

    fun setBackgroundLocationGranted(isGranted: Boolean) {
        _dashboardStateFlow.value = _dashboardStateFlow.value.copy(isBackgroundLocationGranted = isGranted)
    }

    fun setGpsEnabled(isEnabled: Boolean) {
        _dashboardStateFlow.value = _dashboardStateFlow.value.copy(isGpsEnabled = isEnabled)
    }

    fun setMapStatus(isConnected: Boolean, errorMsg: String? = null) {
        _dashboardStateFlow.value = _dashboardStateFlow.value.copy(
            isMapConnected = isConnected,
            mapStatusText = if (isConnected) "CONNECTED" else (errorMsg ?: "ERROR"),
        )
    }

    fun setLocationUpdatesEnabled(isEnabled: Boolean) {
        _dashboardStateFlow.value = _dashboardStateFlow.value.copy(isLocationUpdatesEnabled = isEnabled)
    }

    fun setEmergencyNotificationsEnabled(isEnabled: Boolean) {
        _dashboardStateFlow.value = _dashboardStateFlow.value.copy(isEmergencyNotificationEnabled = isEnabled)
    }

    fun setFamilyAlertEnabled(isEnabled: Boolean) {
        _dashboardStateFlow.value = _dashboardStateFlow.value.copy(isFamilyAlertEnabled = isEnabled)
    }
}
