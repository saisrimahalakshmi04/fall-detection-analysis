package com.example.simats.ui.safezone

import android.Manifest
import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.CallTarget
import com.example.simats.data.repository.CareLinkRepository
import com.example.simats.data.repository.ContactsRepository
import com.example.simats.data.repository.LocationHelper
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.SessionManager
import com.example.simats.data.safezone.DetailedPlaceInfo
import com.example.simats.data.safezone.LocationSearchResult
import com.example.simats.data.safezone.SafeZoneConfig
import com.example.simats.data.safezone.SafeZoneDashboardState
import com.example.simats.data.safezone.SafeZoneEvent
import com.example.simats.data.safezone.SafeZoneMonitoringService
import com.example.simats.data.safezone.SafeZonePlaceService
import com.example.simats.data.safezone.SafeZoneRepository
import com.example.simats.data.safezone.SafeZoneStatus
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MapMoveEvent(
    val latitude: Double,
    val longitude: Double,
    val zoom: Float = 16.5f,
)

class SafeZoneViewModel(
    private val repository: SafeZoneRepository = SafeZoneRepository(),
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) : ViewModel() {

    val dashboardState: StateFlow<SafeZoneDashboardState> = SafeZoneRepository.dashboardStateFlow
    val configState: StateFlow<SafeZoneConfig?> = SafeZoneRepository.configFlow
    val statusState: StateFlow<SafeZoneStatus> = SafeZoneRepository.statusFlow
    val eventsState: StateFlow<List<SafeZoneEvent>> = SafeZoneRepository.eventsFlow

    // Setup / Edit state
    private val _editorZoneName = MutableStateFlow("Home Safe Zone")
    val editorZoneName: StateFlow<String> = _editorZoneName.asStateFlow()

    private val _editorLatitude = MutableStateFlow<Double?>(null)
    val editorLatitude: StateFlow<Double?> = _editorLatitude.asStateFlow()

    private val _editorLongitude = MutableStateFlow<Double?>(null)
    val editorLongitude: StateFlow<Double?> = _editorLongitude.asStateFlow()

    private val _editorRadiusMeters = MutableStateFlow(250f)
    val editorRadiusMeters: StateFlow<Float> = _editorRadiusMeters.asStateFlow()

    private val _editorPlaceDetails = MutableStateFlow(DetailedPlaceInfo())
    val editorPlaceDetails: StateFlow<DetailedPlaceInfo> = _editorPlaceDetails.asStateFlow()

    // Location search
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<LocationSearchResult>>(emptyList())
    val searchResults: StateFlow<List<LocationSearchResult>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private var searchJob: Job? = null

    // Map camera navigation events
    private val _cameraMoveEvents = MutableSharedFlow<MapMoveEvent>(extraBufferCapacity = 2)
    val cameraMoveEvents: SharedFlow<MapMoveEvent> = _cameraMoveEvents.asSharedFlow()

    // Interactive map toggle
    private val _enableInteractiveMap = MutableStateFlow(true)
    val enableInteractiveMap: StateFlow<Boolean> = _enableInteractiveMap.asStateFlow()

    // Map Status
    private val _mapLoadStatus = MutableStateFlow("MAP: CONNECTED")
    val mapLoadStatus: StateFlow<String> = _mapLoadStatus.asStateFlow()

    private val _permissionDeniedOnce = MutableStateFlow(false)
    val permissionDeniedOnce: StateFlow<Boolean> = _permissionDeniedOnce.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var hasCenteredRemoteOnce = false

    fun isCaregiverAccount(): Boolean = sessionManager?.getSession()?.isCaregiver == true

    fun resolvePatientDisplayName(): String {
        val session = sessionManager?.getSession()
        return if (session?.isCaregiver == true) {
            val selected = CareLinkRepository.selectedPatientFlow.value
            selected?.fullname?.ifBlank { session.linkedPatientName }
                ?: session.linkedPatientName.ifBlank { "Linked Patient" }
        } else {
            session?.userName?.ifBlank { ProfileRepository.getCurrentProfile().fullName }
                ?.ifBlank { "Your Account" }
                ?: "Your Account"
        }
    }

    fun resolveCallTarget(): CallTarget? {
        val session = sessionManager?.getSession()
        val contacts = ContactsRepository.getCurrentContacts()
        val primary = contacts.firstOrNull { it.isPrimary } ?: contacts.firstOrNull()
        val patientPhone = CareLinkRepository.selectedPatientFlow.value?.phone
            ?.takeIf { it.isNotBlank() }
            ?: ProfileRepository.getCurrentProfile().phoneNumber.trim()
        val patientName = resolvePatientDisplayName().substringBefore(" ")

        return when {
            isCaregiverAccount() && patientPhone.isNotBlank() -> CallTarget(
                label = "Call $patientName",
                phoneNumber = patientPhone.replace(Regex("[^+0-9]"), ""),
            )
            primary != null && primary.phoneNumber.isNotBlank() -> CallTarget(
                label = "Call ${primary.name}",
                phoneNumber = "${primary.countryCode}${primary.phoneNumber}".replace(Regex("\\s+"), ""),
            )
            patientPhone.isNotBlank() -> CallTarget(
                label = "Call $patientName",
                phoneNumber = patientPhone.replace(Regex("[^+0-9]"), ""),
            )
            else -> null
        }
    }

    private fun resolveTargetEmail(): String {
        val sessionEmail = sessionManager?.getSession()?.effectivePatientEmail.orEmpty().trim()
        return sessionEmail.ifBlank { ProfileRepository.getCurrentProfile().email.trim() }
    }

    init {
        viewModelScope.launch {
            val email = resolveTargetEmail()
            if (email.isNotBlank()) {
                ContactsRepository(sessionManager).loadContacts(email)
            }
            repository.loadSafeZoneData(email)
            syncEditorFromConfig()
        }
    }

    private fun syncEditorFromConfig() {
        val current = SafeZoneRepository.getCurrentConfig() ?: return
        if (_editorLatitude.value == null || _editorLongitude.value == null) {
            _editorZoneName.value = current.name
            _editorLatitude.value = current.latitude
            _editorLongitude.value = current.longitude
            _editorRadiusMeters.value = current.radiusMeters
            _editorPlaceDetails.value = DetailedPlaceInfo(
                placeName = current.placeName,
                street = current.street,
                area = current.area,
                city = current.city,
                district = current.district,
                state = current.state,
                country = current.country,
                pinCode = current.pinCode,
                latitude = current.latitude,
                longitude = current.longitude,
                formattedAddress = current.formattedAddress,
            )
        }
    }

    fun setZoneName(name: String) {
        _editorZoneName.value = name
    }

    fun setRadius(radius: Float) {
        _editorRadiusMeters.value = radius
    }

    fun setCenterCoordinates(context: Context, lat: Double, lng: Double, triggerCameraMove: Boolean = false) {
        _editorLatitude.value = lat
        _editorLongitude.value = lng
        if (triggerCameraMove) {
            _cameraMoveEvents.tryEmit(MapMoveEvent(lat, lng))
        }
        resolvePlaceDetails(context, lat, lng)
    }

    private fun resolvePlaceDetails(context: Context, lat: Double, lng: Double) {
        viewModelScope.launch {
            try {
                val service = SafeZonePlaceService(context)
                val info = service.getDetailedAddress(lat, lng)
                _editorPlaceDetails.value = info
            } catch (_: Exception) {}
        }
    }

    fun onSearchQueryChanged(context: Context, query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _searchResults.value = emptyList()
            _isSearching.value = false
            return
        }

        searchJob = viewModelScope.launch {
            delay(350)
            _isSearching.value = true
            try {
                val service = SafeZonePlaceService(context)
                val results = service.searchLocations(query)
                _searchResults.value = results
            } catch (_: Exception) {
                _searchResults.value = emptyList()
            } finally {
                _isSearching.value = false
            }
        }
    }

    fun selectSearchResult(context: Context, result: LocationSearchResult) {
        _searchQuery.value = ""
        _searchResults.value = emptyList()
        setCenterCoordinates(context, result.latitude, result.longitude, triggerCameraMove = true)
        if (result.placeInfo != null && result.placeInfo.isValid) {
            _editorPlaceDetails.value = result.placeInfo
        } else {
            resolvePlaceDetails(context, result.latitude, result.longitude)
        }
    }

    fun clearSearch() {
        _searchQuery.value = ""
        _searchResults.value = emptyList()
    }

    fun recenterOnLivePatientOrCenter(context: Context) {
        val state = dashboardState.value
        val patLat = state.currentLatitude
        val patLng = state.currentLongitude
        if (patLat != null && patLng != null) {
            _cameraMoveEvents.tryEmit(MapMoveEvent(patLat, patLng, 16.5f))
            if (!isCaregiverAccount()) {
                repository.onLocationUpdated(context, patLat, patLng, state.accuracyMeters)
            }
            return
        }
        val cfgLat = _editorLatitude.value ?: configState.value?.latitude
        val cfgLng = _editorLongitude.value ?: configState.value?.longitude
        if (cfgLat != null && cfgLng != null) {
            _cameraMoveEvents.tryEmit(MapMoveEvent(cfgLat, cfgLng, 16.0f))
            return
        }
        if (!isCaregiverAccount()) {
            useCurrentLocation(context)
        } else {
            _errorMessage.value = "Waiting for patient device to send GPS coordinates."
        }
    }

    fun useCurrentLocation(context: Context) {
        if (isCaregiverAccount()) {
            val state = dashboardState.value
            val patLat = state.currentLatitude
            val patLng = state.currentLongitude
            if (patLat != null && patLng != null) {
                setCenterCoordinates(context, patLat, patLng, triggerCameraMove = true)
                _message.value = "Safe Zone center set to patient's latest GPS position."
            } else {
                _errorMessage.value = "Patient GPS coordinates not received yet. Search an address or tap the map."
            }
            return
        }

        if (!LocationHelper.hasLocationPermission(context)) {
            _errorMessage.value = "Location permission is required. Tap 'Allow Location' to grant."
            return
        }

        val gpsOn = LocationHelper.isGpsEnabled(context)
        repository.setGpsEnabled(gpsOn)

        if (!gpsOn) {
            _errorMessage.value = "GPS is turned off on your phone. Tap 'Turn On GPS' to enable."
            return
        }

        try {
            val fusedClient = LocationServices.getFusedLocationProviderClient(context)
            val cancelToken = CancellationTokenSource()
            fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancelToken.token)
                .addOnSuccessListener { loc ->
                    if (loc != null) {
                        setCenterCoordinates(context, loc.latitude, loc.longitude, triggerCameraMove = true)
                        _message.value = "Safe Zone center set to your current GPS position."
                        repository.onLocationUpdated(context, loc.latitude, loc.longitude, loc.accuracy)
                    } else {
                        val best = LocationHelper.getBestLastKnownLocation(context)
                        if (best != null) {
                            setCenterCoordinates(context, best.latitude, best.longitude, triggerCameraMove = true)
                            _message.value = "Center set to last known GPS position."
                        } else {
                            _errorMessage.value = "Waiting for live GPS fix. Ensure you have a clear GPS signal."
                        }
                    }
                }
                .addOnFailureListener {
                    _errorMessage.value = "GPS location error: ${it.message ?: "Unknown error"}"
                }
        } catch (_: SecurityException) {
            _errorMessage.value = "Location permission denied."
        }
    }

    fun saveSafeZone(context: Context) {
        val lat = _editorLatitude.value
        val lng = _editorLongitude.value
        if (lat == null || lng == null) {
            _errorMessage.value = "Tap on the map, search an address, or use GPS to set a Safe Zone center."
            return
        }

        viewModelScope.launch {
            _isSaving.value = true
            val email = resolveTargetEmail()
            val details = _editorPlaceDetails.value
            val newConfig = SafeZoneConfig(
                id = "primary_safe_zone",
                name = _editorZoneName.value.ifBlank { "Home Safe Zone" },
                latitude = lat,
                longitude = lng,
                radiusMeters = _editorRadiusMeters.value,
                isEnabled = true,
                placeName = details.placeName,
                street = details.street,
                area = details.area,
                city = details.city,
                district = details.district,
                state = details.state,
                country = details.country,
                pinCode = details.pinCode,
                formattedAddress = details.formattedAddress,
                createdAt = System.currentTimeMillis(),
            )
            repository.saveSafeZoneConfig(email, newConfig)

            val isCaregiver = isCaregiverAccount()
            if (!isCaregiver && LocationHelper.hasLocationPermission(context)) {
                SafeZoneMonitoringService.startService(context)
            }

            _isSaving.value = false
            _message.value = if (isCaregiver) {
                "Safe Zone updated and synced to linked patient's monitoring profile."
            } else {
                "Safe Zone saved and continuous boundary monitoring activated."
            }
            _errorMessage.value = null
        }
    }

    fun toggleMonitoring(context: Context, isEnabled: Boolean) {
        viewModelScope.launch {
            val email = resolveTargetEmail()
            val isCaregiver = isCaregiverAccount()
            repository.toggleSafeZoneEnabled(email, isEnabled)
            if (isCaregiver) {
                _message.value = if (isEnabled) "Safe Zone monitoring enabled remotely." else "Safe Zone monitoring paused remotely."
            } else if (isEnabled) {
                if (LocationHelper.hasLocationPermission(context)) {
                    SafeZoneMonitoringService.startService(context)
                    _message.value = "Safe Zone monitoring resumed."
                } else {
                    _errorMessage.value = "Grant location permission to start continuous monitoring."
                }
            } else {
                SafeZoneMonitoringService.stopService(context)
                _message.value = "Safe Zone monitoring paused."
            }
        }
    }

    fun toggleInteractiveMap(isEnabled: Boolean) {
        _enableInteractiveMap.value = isEnabled
    }

    fun toggleLocationUpdates(isEnabled: Boolean) {
        repository.setLocationUpdatesEnabled(isEnabled)
    }

    fun toggleEmergencyNotifications(isEnabled: Boolean) {
        repository.setEmergencyNotificationsEnabled(isEnabled)
    }

    fun toggleFamilyContactAlerts(isEnabled: Boolean) {
        repository.setFamilyAlertEnabled(isEnabled)
    }

    fun openGpsSettings(context: Context) {
        LocationHelper.openLocationSettings(context)
    }

    fun deleteSafeZone(context: Context) {
        viewModelScope.launch {
            val email = resolveTargetEmail()
            repository.deleteSafeZone(email)
            if (!isCaregiverAccount()) {
                SafeZoneMonitoringService.stopService(context)
            }
            _editorLatitude.value = null
            _editorLongitude.value = null
            _editorPlaceDetails.value = DetailedPlaceInfo()
            _message.value = "Safe Zone deleted."
        }
    }

    fun onPermissionDialogResult(context: Context, granted: Boolean) {
        if (!granted) {
            _permissionDeniedOnce.value = true
        } else {
            _permissionDeniedOnce.value = false
        }
        checkDeviceServices(context)
        if (granted && !isCaregiverAccount()) {
            SafeZoneMonitoringService.startService(context)
            useCurrentLocation(context)
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    fun clearErrorMessage() {
        _errorMessage.value = null
    }

    fun checkDeviceServices(context: Context) {
        val gpsOn = LocationHelper.isGpsEnabled(context)
        repository.setGpsEnabled(gpsOn)

        val hasPerm = LocationHelper.hasLocationPermission(context)
        repository.setLocationPermission(hasPerm)

        val bgPerm = LocationHelper.hasBackgroundLocationPermission(context)
        repository.setBackgroundLocationGranted(bgPerm)

        val notifPerm = LocationHelper.hasNotificationPermission(context)
        repository.setHasNotificationPermission(notifPerm)

        if (!isCaregiverAccount() && hasPerm && gpsOn && configState.value?.isEnabled == true) {
            SafeZoneMonitoringService.startService(context)
        }
    }

    fun refresh(context: Context) {
        viewModelScope.launch {
            val email = resolveTargetEmail()
            if (email.isNotBlank()) {
                ContactsRepository(sessionManager).loadContacts(email)
                repository.loadSafeZoneData(email, forceRefresh = true)
                syncEditorFromConfig()
            }
            checkDeviceServices(context)

            val st = dashboardState.value
            val pLat = st.currentLatitude
            val pLng = st.currentLongitude
            if (isCaregiverAccount() && pLat != null && pLng != null) {
                if (st.currentPlace.city == "Not available" || st.currentPlace.pinCode == "Not available") {
                    try {
                        val detailed = SafeZonePlaceService(context).getDetailedAddress(pLat, pLng)
                        if (detailed.isValid) {
                            repository.onRemotePlaceResolved(detailed)
                        }
                    } catch (_: Exception) {}
                }
                if (!hasCenteredRemoteOnce) {
                    hasCenteredRemoteOnce = true
                    _cameraMoveEvents.tryEmit(MapMoveEvent(pLat, pLng, 16.5f))
                }
            }
        }
    }
}
