package com.example.simats.ui.location

import android.content.Context
import android.location.Location
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.CareLinkRepository
import com.example.simats.data.repository.ContactsRepository
import com.example.simats.data.repository.GeocodedAddress
import com.example.simats.data.repository.LiveLocationSnapshot
import com.example.simats.data.repository.LocationHelper
import com.example.simats.data.repository.LocationRepository
import com.example.simats.data.repository.PatientLocationSyncRepository
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.RemotePatientLocation
import com.example.simats.data.repository.SessionManager
import com.example.simats.data.safezone.SafeZoneMonitoringService
import com.example.simats.data.safezone.SafeZoneRepository
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LiveLocationViewModel(
    private val locationRepository: LocationRepository = LocationRepository(),
    private val contactsRepository: ContactsRepository = ContactsRepository(),
    private val syncRepository: PatientLocationSyncRepository = PatientLocationSyncRepository(),
) : ViewModel() {

    private val _latestSnapshot = MutableStateFlow<LiveLocationSnapshot?>(null)
    private val _isSharingEnabled = MutableStateFlow(true)
    private val _hasPermission = MutableStateFlow(false)
    private val _isRemoteOnline = MutableStateFlow(false)
    private val _lastSyncAgeSeconds = MutableStateFlow<Int?>(null)
    private val _gpsError = MutableStateFlow<String?>(null)

    private val _remoteHistory = MutableStateFlow<List<RemotePatientLocation>>(emptyList())
    val remoteHistory: StateFlow<List<RemotePatientLocation>> = _remoteHistory.asStateFlow()

    private val _uiState = MutableStateFlow(
        LiveLocationUiState(
            locationData = locationRepository.buildLiveLocationData(
                profile = ProfileRepository.getCurrentProfile(),
                contacts = ContactsRepository.getCurrentContacts(),
                snapshot = null,
                isSharingEnabled = true,
                hasLocationPermission = false,
                gpsError = null,
                isCaregiverView = isCaregiverAccount(),
            ),
        ),
    )
    val uiState: StateFlow<LiveLocationUiState> = _uiState.asStateFlow()

    private var lastGeocodedLat: Double = Double.NaN
    private var lastGeocodedLng: Double = Double.NaN
    private var lastUploadedMs: Long = 0L
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    init {
        viewModelScope.launch {
            combine(
                ProfileRepository.userProfileFlow,
                ContactsRepository.contactsFlow,
                _latestSnapshot,
                _isSharingEnabled,
                _hasPermission,
            ) { profile, contacts, snapshot, sharing, hasPerm ->
                buildData(profile, contacts, snapshot, sharing, hasPerm)
            }.collect { data ->
                _uiState.update {
                    it.copy(
                        locationData = data,
                        isSharingEnabled = _isSharingEnabled.value,
                        hasLocationPermission = _hasPermission.value,
                        gpsError = _gpsError.value,
                    )
                }
            }
        }
        registerConnectivitySync()
    }

    private fun registerConnectivitySync() {
        val ctx = SessionManager.getInstance()?.getAppContext() ?: return
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val session = SessionManager.getInstance()?.getSession() ?: return
                val email = session.effectivePatientEmail
                if (email.isBlank()) return
                viewModelScope.launch {
                    if (session.isCaregiver) {
                        refreshRemotePatientLocation(email, session.actorEmail)
                    } else {
                        syncRepository.syncPendingLocations(email)
                    }
                }
            }
        }
        try {
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(req, cb)
            networkCallback = cb
        } catch (_: Exception) {}
    }

    override fun onCleared() {
        super.onCleared()
        val ctx = SessionManager.getInstance()?.getAppContext()
        val cb = networkCallback
        if (ctx != null && cb != null) {
            try {
                ctx.getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(cb)
            } catch (_: Exception) {}
        }
    }

    fun isCaregiverAccount(): Boolean = SessionManager.getInstance()?.getSession()?.isCaregiver == true

    private fun resolvePatientDisplayName(): String {
        val session = SessionManager.getInstance()?.getSession()
        if (session?.isCaregiver == true) {
            val selected = CareLinkRepository.selectedPatientFlow.value
            return selected?.fullname?.ifBlank { session.linkedPatientName }
                ?: session.linkedPatientName.ifBlank { "Patient" }
        }
        return ProfileRepository.getCurrentProfile().fullName
    }

    private fun buildData(
        profile: com.example.simats.data.repository.UserProfile,
        contacts: List<com.example.simats.data.repository.CareContact>,
        snapshot: LiveLocationSnapshot?,
        sharing: Boolean,
        hasPerm: Boolean,
    ) = locationRepository.buildLiveLocationData(
        profile = profile,
        contacts = contacts,
        snapshot = snapshot,
        isSharingEnabled = sharing,
        hasLocationPermission = hasPerm,
        gpsError = _gpsError.value,
        isCaregiverView = isCaregiverAccount(),
        patientNameOverride = resolvePatientDisplayName(),
        isRemoteOnline = _isRemoteOnline.value,
        lastSyncAgeSeconds = _lastSyncAgeSeconds.value,
    )

    fun refreshAccountData(context: Context? = null) {
        val session = SessionManager.getInstance()?.getSession()
        val targetEmail = session?.effectivePatientEmail?.takeIf { it.isNotBlank() }
            ?: ProfileRepository.getCurrentProfile().email.trim()
        val actorEmail = session?.actorEmail.orEmpty()

        if (context != null && session?.isCaregiver != true) {
            updateDeviceStates(context)
        }

        if (targetEmail.isBlank()) return

        viewModelScope.launch {
            contactsRepository.loadContacts(targetEmail)
            if (session?.isCaregiver == true) {
                val cached = syncRepository.loadCachedLocation(targetEmail)
                if (cached != null && _latestSnapshot.value == null) {
                    applyRemoteLocation(cached, isOnline = false, isSharing = true, ageSec = null)
                }
                refreshRemotePatientLocation(targetEmail, actorEmail, context)
            } else {
                val sharingPref = syncRepository.loadSharingPreference(targetEmail)
                _isSharingEnabled.value = sharingPref
                val cached = syncRepository.loadCachedLocation(targetEmail)
                if (cached != null && _latestSnapshot.value == null) {
                    _latestSnapshot.value = LiveLocationSnapshot(
                        latitude = cached.latitude,
                        longitude = cached.longitude,
                        accuracyMeters = cached.accuracyMeters,
                        timestampMillis = cached.recordedEpochMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
                        provider = "Last Known GPS",
                        address = GeocodedAddress(
                            streetAddress = cached.streetAddress.ifBlank { cached.addressText },
                            area = cached.area,
                            city = cached.city,
                            district = cached.district,
                            state = cached.state,
                            postalCode = cached.pinCode,
                            country = cached.country,
                            fullLine = cached.addressText,
                        ),
                    )
                    rebuildNow()
                }
            }
        }
    }

    fun updateDeviceStates(context: Context) {
        val hasLoc = LocationHelper.hasLocationPermission(context)
        val hasBg = LocationHelper.hasBackgroundLocationPermission(context)
        val hasNotif = LocationHelper.hasNotificationPermission(context)
        val gpsOn = LocationHelper.isGpsEnabled(context)
        _hasPermission.value = hasLoc
        _uiState.update {
            it.copy(
                hasLocationPermission = hasLoc,
                hasBackgroundPermission = hasBg,
                hasNotificationPermission = hasNotif,
                isGpsServiceEnabled = gpsOn,
            )
        }
    }

    private fun applyRemoteLocation(
        latest: RemotePatientLocation,
        isOnline: Boolean,
        isSharing: Boolean,
        ageSec: Int?,
        context: Context? = null,
    ) {
        _gpsError.value = null
        _hasPermission.value = true
        _isSharingEnabled.value = isSharing
        _isRemoteOnline.value = isOnline
        _lastSyncAgeSeconds.value = ageSec
        val existing = _latestSnapshot.value
        val addressObj = GeocodedAddress(
            streetAddress = latest.streetAddress.ifBlank { latest.addressText },
            area = latest.area,
            city = latest.city,
            district = latest.district,
            state = latest.state,
            postalCode = latest.pinCode,
            country = latest.country,
            fullLine = latest.addressText,
        )
        _latestSnapshot.value = LiveLocationSnapshot(
            latitude = latest.latitude,
            longitude = latest.longitude,
            accuracyMeters = latest.accuracyMeters,
            timestampMillis = latest.recordedEpochMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
            provider = if (isOnline) "Patient Live GPS" else "Patient Last Known GPS",
            address = addressObj,
            isEmergency = latest.isEmergency,
        )

        // Reverse-geocode on caregiver side if remote entry only had raw coordinates
        if (context != null && latest.city.isBlank() && latest.pinCode.isBlank()) {
            val shouldGeo = existing == null ||
                lastGeocodedLat.isNaN() ||
                distanceMovedMeters(lastGeocodedLat, lastGeocodedLng, latest.latitude, latest.longitude) >= 20f
            if (shouldGeo) {
                lastGeocodedLat = latest.latitude
                lastGeocodedLng = latest.longitude
                viewModelScope.launch {
                    val resolved = locationRepository.reverseGeocode(context.applicationContext, latest.latitude, latest.longitude)
                    if (resolved.fullLine.isNotBlank()) {
                        _latestSnapshot.update { snap ->
                            if (snap != null && snap.latitude == latest.latitude && snap.longitude == latest.longitude) {
                                snap.copy(address = resolved)
                            } else {
                                snap
                            }
                        }
                        rebuildNow()
                    }
                }
            }
        }
    }

    suspend fun refreshRemotePatientLocation(
        patientEmail: String? = null,
        actorEmail: String? = null,
        context: Context? = null,
    ) {
        val session = SessionManager.getInstance()?.getSession()
        val pEmail = patientEmail?.takeIf { it.isNotBlank() }
            ?: session?.effectivePatientEmail.orEmpty()
        val aEmail = actorEmail ?: session?.actorEmail.orEmpty()
        if (pEmail.isBlank()) {
            _latestSnapshot.value = null
            _gpsError.value = "Link a patient account in Profile to monitor their real-time GPS location."
            rebuildNow()
            return
        }

        _uiState.update { it.copy(isLocating = _latestSnapshot.value == null) }
        val state = syncRepository.fetchPatientLocationState(pEmail, aEmail, limit = 25)
        _remoteHistory.value = state.history
        val latest = state.latest
        if (latest != null) {
            applyRemoteLocation(
                latest = latest,
                isOnline = state.isOnline,
                isSharing = state.isSharingEnabled,
                ageSec = state.lastAgeSeconds,
                context = context,
            )
        } else {
            _latestSnapshot.value = null
            _isRemoteOnline.value = false
            _isSharingEnabled.value = state.isSharingEnabled
            _gpsError.value = if (!state.isSharingEnabled) {
                "Patient has paused live location sharing on their device."
            } else {
                "Waiting for patient device to send its first GPS coordinates."
            }
        }
        _uiState.update { it.copy(isLocating = false) }
        rebuildNow()
    }

    fun onPermissionUpdated(granted: Boolean, fromUserClick: Boolean = false, context: Context? = null) {
        if (isCaregiverAccount()) return
        _hasPermission.value = granted
        if (!granted) {
            _uiState.update {
                it.copy(
                    hasLocationPermission = false,
                    permissionDeniedOnce = it.permissionDeniedOnce || fromUserClick,
                )
            }
            if (_latestSnapshot.value == null) {
                _gpsError.value = "Location permission denied. Tap 'Open App Settings' to grant location access."
            }
        } else {
            _gpsError.value = null
            _uiState.update { it.copy(hasLocationPermission = true, permissionDeniedOnce = false) }
            if (context != null) {
                updateDeviceStates(context)
                if (_isSharingEnabled.value) {
                    SafeZoneMonitoringService.startService(context)
                }
            }
        }
        rebuildNow()
    }

    fun toggleLocationSharing(context: Context? = null) {
        if (isCaregiverAccount()) return
        val next = !_isSharingEnabled.value
        _isSharingEnabled.value = next
        val session = SessionManager.getInstance()?.getSession()
        val patientEmail = session?.userEmail?.ifBlank { ProfileRepository.getCurrentProfile().email }
            ?: ProfileRepository.getCurrentProfile().email

        if (!next) {
            _uiState.update { it.copy(isLocating = false) }
            if (context != null) {
                SafeZoneMonitoringService.stopService(context)
            }
        } else {
            _gpsError.value = null
            _uiState.update { it.copy(isLocating = _hasPermission.value && _latestSnapshot.value == null) }
            if (context != null && _hasPermission.value) {
                SafeZoneMonitoringService.startService(context)
            }
        }
        viewModelScope.launch {
            syncRepository.updateRemoteSharingStatus(patientEmail, next)
        }
        rebuildNow()
    }

    fun setLocating(locating: Boolean) {
        _uiState.update { it.copy(isLocating = locating) }
    }

    fun onGpsUnavailable(reason: String) {
        // Keep last known coordinates if already acquired so emergency navigation remains usable!
        _gpsError.value = reason
        _uiState.update { it.copy(isLocating = false, gpsError = reason) }
        rebuildNow()
    }

    fun onLiveLocationReceived(context: Context, location: Location) {
        if (isCaregiverAccount()) return
        if (!_isSharingEnabled.value || !_hasPermission.value) return
        if (location.latitude == 0.0 && location.longitude == 0.0) return

        val lat = location.latitude
        val lng = location.longitude
        val prevAddress = _latestSnapshot.value?.address
        val acc = if (location.hasAccuracy()) location.accuracy else 0f
        val now = System.currentTimeMillis()

        _gpsError.value = null
        _isRemoteOnline.value = true
        _uiState.update { it.copy(isLocating = false, gpsError = null, isGpsServiceEnabled = true) }

        val shouldGeocode = prevAddress == null ||
            prevAddress.streetAddress.isBlank() ||
            prevAddress.city.isBlank() ||
            lastGeocodedLat.isNaN() ||
            distanceMovedMeters(lastGeocodedLat, lastGeocodedLng, lat, lng) >= 15f

        val baseSnapshot = LiveLocationSnapshot(
            latitude = lat,
            longitude = lng,
            accuracyMeters = acc,
            timestampMillis = now,
            provider = location.provider ?: "GPS",
            address = prevAddress ?: GeocodedAddress(),
        )
        _latestSnapshot.value = baseSnapshot

        // Keep SafeZoneRepository synchronized with live coordinates
        SafeZoneRepository().onLocationUpdated(context.applicationContext, lat, lng, acc)

        val patientEmail = SessionManager.getInstance()?.getSession()?.userEmail
            ?.ifBlank { ProfileRepository.getCurrentProfile().email }
            ?: ProfileRepository.getCurrentProfile().email

        if (shouldGeocode) {
            lastGeocodedLat = lat
            lastGeocodedLng = lng
            viewModelScope.launch {
                val resolved = locationRepository.reverseGeocode(context.applicationContext, lat, lng)
                _latestSnapshot.update { current -> current?.copy(address = resolved) }
                val addr = resolved.fullLine.ifBlank { resolved.streetAddress }.ifBlank { "$lat, $lng" }
                syncGpsToBackend(patientEmail, lat, lng, acc, addr, resolved, now)
            }
        } else {
            val addr = prevAddress?.fullLine?.ifBlank { prevAddress.streetAddress }.orEmpty()
            syncGpsToBackend(patientEmail, lat, lng, acc, addr, prevAddress ?: GeocodedAddress(), now)
        }
    }

    private fun syncGpsToBackend(
        patientEmail: String,
        lat: Double,
        lng: Double,
        accuracy: Float,
        addressText: String,
        geocoded: GeocodedAddress,
        recordedEpochMs: Long,
    ) {
        val now = System.currentTimeMillis()
        if (patientEmail.isBlank() || now - lastUploadedMs < 6_000L) return
        lastUploadedMs = now
        viewModelScope.launch {
            syncRepository.uploadPatientLocation(
                patientEmail = patientEmail,
                latitude = lat,
                longitude = lng,
                accuracyMeters = accuracy,
                addressText = addressText,
                geocoded = geocoded,
                isSharingEnabled = _isSharingEnabled.value,
                recordedEpochMs = recordedEpochMs,
            )
        }
    }

    private fun distanceMovedMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Float {
        val out = FloatArray(1)
        Location.distanceBetween(lat1, lng1, lat2, lng2, out)
        return out[0]
    }

    private fun rebuildNow() {
        val updated = buildData(
            profile = ProfileRepository.getCurrentProfile(),
            contacts = ContactsRepository.getCurrentContacts(),
            snapshot = _latestSnapshot.value,
            sharing = _isSharingEnabled.value,
            hasPerm = _hasPermission.value,
        )
        _uiState.update {
            it.copy(
                locationData = updated,
                isSharingEnabled = _isSharingEnabled.value,
                hasLocationPermission = _hasPermission.value,
                gpsError = _gpsError.value,
            )
        }
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
