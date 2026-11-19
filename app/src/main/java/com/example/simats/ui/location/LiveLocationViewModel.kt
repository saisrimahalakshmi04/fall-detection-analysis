package com.example.simats.ui.location

import android.content.Context
import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.ContactsRepository
import com.example.simats.data.repository.LiveLocationSnapshot
import com.example.simats.data.repository.LocationRepository
import com.example.simats.data.repository.ProfileRepository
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
) : ViewModel() {

    private val _latestSnapshot = MutableStateFlow<LiveLocationSnapshot?>(null)
    private val _isSharingEnabled = MutableStateFlow(true)
    private val _hasPermission = MutableStateFlow(false)
    private val _gpsError = MutableStateFlow<String?>(null)

    private val _uiState = MutableStateFlow(
        LiveLocationUiState(
            locationData = locationRepository.buildLiveLocationData(
                profile = ProfileRepository.getCurrentProfile(),
                contacts = ContactsRepository.getCurrentContacts(),
                snapshot = null,
                isSharingEnabled = true,
                hasLocationPermission = false,
                gpsError = null,
            ),
        ),
    )
    val uiState: StateFlow<LiveLocationUiState> = _uiState.asStateFlow()

    private var lastGeocodedLat: Double = Double.NaN
    private var lastGeocodedLng: Double = Double.NaN

    init {
        viewModelScope.launch {
            combine(
                ProfileRepository.userProfileFlow,
                ContactsRepository.contactsFlow,
                _latestSnapshot,
                _isSharingEnabled,
                _hasPermission,
            ) { profile, contacts, snapshot, sharing, hasPerm ->
                locationRepository.buildLiveLocationData(
                    profile = profile,
                    contacts = contacts,
                    snapshot = snapshot,
                    isSharingEnabled = sharing,
                    hasLocationPermission = hasPerm,
                    gpsError = _gpsError.value,
                )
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
    }

    fun refreshAccountData() {
        val email = ProfileRepository.getCurrentProfile().email.trim()
        if (email.isBlank()) return
        viewModelScope.launch {
            contactsRepository.loadContacts(email)
        }
    }

    fun onPermissionUpdated(granted: Boolean) {
        _hasPermission.value = granted
        if (!granted) {
            _latestSnapshot.value = null
            _gpsError.value = "Location unavailable. Grant location permission to share your real-time location."
        } else {
            _gpsError.value = null
        }
        rebuildNow()
    }

    fun toggleLocationSharing() {
        val next = !_isSharingEnabled.value
        _isSharingEnabled.value = next
        if (!next) {
            // Do not keep stale location active when sharing is turned off
            _latestSnapshot.value = null
            _uiState.update { it.copy(isLocating = false) }
        } else {
            _gpsError.value = null
            _uiState.update { it.copy(isLocating = _hasPermission.value) }
        }
        rebuildNow()
    }

    fun setLocating(locating: Boolean) {
        _uiState.update { it.copy(isLocating = locating) }
    }

    fun onGpsUnavailable(reason: String) {
        _latestSnapshot.value = null
        _gpsError.value = reason
        _uiState.update { it.copy(isLocating = false, gpsError = reason) }
        rebuildNow()
    }

    fun onLiveLocationReceived(context: Context, location: Location) {
        if (!_isSharingEnabled.value || !_hasPermission.value) return

        // Reject stale cached fixes older than 2 minutes so we never present old data as live
        val ageMs = System.currentTimeMillis() - location.time
        if (location.time > 0L && ageMs > 120_000L) return

        val lat = location.latitude
        val lng = location.longitude
        val prevAddress = _latestSnapshot.value?.address

        _gpsError.value = null
        _uiState.update { it.copy(isLocating = false, gpsError = null) }

        val shouldGeocode = prevAddress == null ||
            prevAddress.streetAddress.isBlank() ||
            lastGeocodedLat.isNaN() ||
            distanceMovedMeters(lastGeocodedLat, lastGeocodedLng, lat, lng) >= 15f

        val baseSnapshot = LiveLocationSnapshot(
            latitude = lat,
            longitude = lng,
            accuracyMeters = if (location.hasAccuracy()) location.accuracy else 0f,
            timestampMillis = System.currentTimeMillis(),
            provider = location.provider ?: "GPS",
            address = if (shouldGeocode && prevAddress != null) prevAddress else (prevAddress ?: com.example.simats.data.repository.GeocodedAddress()),
        )
        _latestSnapshot.value = baseSnapshot

        if (shouldGeocode) {
            lastGeocodedLat = lat
            lastGeocodedLng = lng
            viewModelScope.launch {
                val resolved = locationRepository.reverseGeocode(context.applicationContext, lat, lng)
                _latestSnapshot.update { current ->
                    current?.copy(address = resolved)
                }
            }
        }
    }

    private fun distanceMovedMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Float {
        val out = FloatArray(1)
        Location.distanceBetween(lat1, lng1, lat2, lng2, out)
        return out[0]
    }

    private fun rebuildNow() {
        val updated = locationRepository.buildLiveLocationData(
            profile = ProfileRepository.getCurrentProfile(),
            contacts = ContactsRepository.getCurrentContacts(),
            snapshot = _latestSnapshot.value,
            isSharingEnabled = _isSharingEnabled.value,
            hasLocationPermission = _hasPermission.value,
            gpsError = _gpsError.value,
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
