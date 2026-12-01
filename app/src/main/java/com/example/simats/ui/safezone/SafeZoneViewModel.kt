package com.example.simats.ui.safezone

import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.provider.Settings
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
    private val _cameraMoveEvents = MutableSharedFlow<MapMoveEvent>(extraBufferCapacity = 1)
    val cameraMoveEvents: SharedFlow<MapMoveEvent> = _cameraMoveEvents.asSharedFlow()

    // Toggles for "All Enable Options"
    private val _enableGoogleMaps = MutableStateFlow(true)
    val enableGoogleMaps: StateFlow<Boolean> = _enableGoogleMaps.asStateFlow()

    // Map Controls: Map Type (Normal, Satellite, Hybrid, Terrain)
    private val _mapType = MutableStateFlow(com.google.android.gms.maps.GoogleMap.MAP_TYPE_NORMAL)
    val mapType: StateFlow<Int> = _mapType.asStateFlow()

    // Map Load Status (Requirement 7)
    private val _mapLoadStatus = MutableStateFlow("MAP: LOADING")
    val mapLoadStatus: StateFlow<String> = _mapLoadStatus.asStateFlow()

    private val _mapLoadError = MutableStateFlow<String?>(null)
    val mapLoadError: StateFlow<String?> = _mapLoadError.asStateFlow()

    private val _retryMapCount = MutableStateFlow(0)
    val retryMapCount: StateFlow<Int> = _retryMapCount.asStateFlow()

    // API Diagnostics
    private val _apiDiagnosticMessage = MutableStateFlow<String?>(null)
    val apiDiagnosticMessage: StateFlow<String?> = _apiDiagnosticMessage.asStateFlow()

    private val _isTestingApi = MutableStateFlow(false)
    val isTestingApi: StateFlow<Boolean> = _isTestingApi.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    init {
        viewModelScope.launch {
            val email = ProfileRepository.getCurrentProfile().email
            repository.loadSafeZoneData(email)
            val current = SafeZoneRepository.getCurrentConfig()
            if (current != null) {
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
            delay(350) // debounce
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

    fun useCurrentLocation(context: Context) {
        if (!LocationHelper.hasLocationPermission(context)) {
            _errorMessage.value = "Location permission is required. Tap 'Enable Location Permission' to grant."
            return
        }

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val gpsOn = lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true ||
            lm?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true
        repository.setGpsEnabled(gpsOn)

        if (!gpsOn) {
            _errorMessage.value = "GPS is turned off on your device. Tap 'Enable GPS' to turn it on."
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
                            _errorMessage.value = "Waiting for live GPS fix. Please ensure you are in an open area."
                        }
                    }
                }
                .addOnFailureListener {
                    _errorMessage.value = "GPS location error: ${it.message ?: "Unknown error"}"
                }
        } catch (e: SecurityException) {
            _errorMessage.value = "Location permission denied."
        }
    }

    fun saveSafeZone(context: Context) {
        val lat = _editorLatitude.value
        val lng = _editorLongitude.value
        if (lat == null || lng == null) {
            _errorMessage.value = "Please select or set a center location for your Safe Zone on the map."
            return
        }

        viewModelScope.launch {
            _isSaving.value = true
            val email = ProfileRepository.getCurrentProfile().email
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

            // Auto-start monitoring service if location permission is granted
            if (LocationHelper.hasLocationPermission(context)) {
                SafeZoneMonitoringService.startService(context)
            }

            _isSaving.value = false
            _message.value = "✓ Safe Zone saved and boundary monitoring activated!"
            _errorMessage.value = null
        }
    }

    fun toggleMonitoring(context: Context, isEnabled: Boolean) {
        viewModelScope.launch {
            val email = ProfileRepository.getCurrentProfile().email
            repository.toggleSafeZoneEnabled(email, isEnabled)
            if (isEnabled) {
                if (LocationHelper.hasLocationPermission(context)) {
                    SafeZoneMonitoringService.startService(context)
                    _message.value = "Safe Zone monitoring resumed."
                } else {
                    _errorMessage.value = "Please grant location permission to start monitoring."
                }
            } else {
                SafeZoneMonitoringService.stopService(context)
                _message.value = "Safe Zone monitoring paused."
            }
        }
    }

    fun toggleGoogleMaps(isEnabled: Boolean) {
        _enableGoogleMaps.value = isEnabled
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
        try {
            val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    fun deleteSafeZone(context: Context) {
        viewModelScope.launch {
            val email = ProfileRepository.getCurrentProfile().email
            repository.deleteSafeZone(email)
            SafeZoneMonitoringService.stopService(context)
            _editorLatitude.value = null
            _editorLongitude.value = null
            _editorPlaceDetails.value = DetailedPlaceInfo()
            _message.value = "Safe Zone deleted."
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    fun clearErrorMessage() {
        _errorMessage.value = null
    }

    fun setMapType(type: Int) {
        _mapType.value = type
    }

    fun onMapLoaded() {
        _mapLoadStatus.value = "MAP: CONNECTED"
        _mapLoadError.value = null
        repository.setMapStatus(true, "CONNECTED")
    }

    fun onMapLoadFailed(error: String) {
        _mapLoadStatus.value = "MAP: ERROR"
        _mapLoadError.value = error
        repository.setMapStatus(false, error)
    }

    fun retryMap() {
        _mapLoadStatus.value = "MAP: LOADING"
        _mapLoadError.value = null
        _retryMapCount.value += 1
    }

    fun testGoogleMapsApi(context: Context, key: String) {
        viewModelScope.launch {
            _isTestingApi.value = true
            val service = SafeZonePlaceService(context)
            val (isActive, msg) = service.checkGoogleMapsApiActivation(key)
            _apiDiagnosticMessage.value = msg
            _isTestingApi.value = false
        }
    }

    fun clearApiDiagnostic() {
        _apiDiagnosticMessage.value = null
    }

    fun checkDeviceServices(context: Context) {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val gpsOn = lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true ||
            lm?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true
        repository.setGpsEnabled(gpsOn)

        val hasPerm = LocationHelper.hasLocationPermission(context)
        repository.setLocationPermission(hasPerm)

        val bgPerm = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.ACCESS_BACKGROUND_LOCATION,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        } else {
            hasPerm
        }
        repository.setBackgroundLocationGranted(bgPerm)
    }

    fun refresh(context: Context) {
        viewModelScope.launch {
            val email = ProfileRepository.getCurrentProfile().email
            repository.loadSafeZoneData(email)
            checkDeviceServices(context)
        }
    }
}
