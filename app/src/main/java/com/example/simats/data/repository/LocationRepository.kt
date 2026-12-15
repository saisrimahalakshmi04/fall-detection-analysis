package com.example.simats.data.repository

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import com.example.simats.ui.auth.LoggedInUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

data class GeocodedAddress(
    val streetAddress: String = "",
    val area: String = "",
    val city: String = "",
    val district: String = "",
    val state: String = "",
    val postalCode: String = "",
    val country: String = "",
    val fullLine: String = "",
)

data class LiveLocationSnapshot(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val timestampMillis: Long,
    val provider: String,
    val address: GeocodedAddress = GeocodedAddress(),
    val isEmergency: Boolean = false,
)

data class CallTarget(
    val label: String,
    val phoneNumber: String,
)

data class LiveLocationData(
    val categoryText: String = "LIVE LOCATION",
    val title: String = "Real-Time Patient Location",
    val userName: String = "",
    val updatedStatusText: String = "Location unavailable",
    val locationStatus: String = "Location unavailable",
    val sharedBadgeText: String = "Waiting",
    val isLocationAvailable: Boolean = false,
    val isPatientOnline: Boolean = false,
    val isCaregiverView: Boolean = false,
    val isLastKnownFallback: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val coordinatesText: String = "",
    val streetAddress: String = "",
    val areaDistrictLine: String = "",
    val cityStatePostal: String = "",
    val pinCode: String = "",
    val country: String = "",
    val lastSyncText: String = "Waiting for GPS coordinates...",
    val sharingTitle: String = "No emergency contacts saved",
    val sharingSubtitle: String = "Add emergency contacts in your profile to share your live location.",
    val approvedContactsCount: Int = 0,
    val callTarget: CallTarget? = null,
    val mapDisclaimerText: String = "OpenStreetMap & Android Fused GPS · Accuracy depends on satellite/network signal.",
)

class LocationRepository {

    suspend fun reverseGeocode(
        context: Context,
        latitude: Double,
        longitude: Double,
    ): GeocodedAddress = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext GeocodedAddress()
        val geocoder = Geocoder(context, Locale.getDefault())
        try {
            val addr: Address? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    try {
                        geocoder.getFromLocation(
                            latitude,
                            longitude,
                            1,
                            object : Geocoder.GeocodeListener {
                                override fun onGeocode(addresses: MutableList<Address>) {
                                    if (cont.isActive) cont.resume(addresses.firstOrNull())
                                }

                                override fun onError(errorMessage: String?) {
                                    if (cont.isActive) cont.resume(null)
                                }
                            },
                        )
                    } catch (_: Exception) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
            }

            if (addr == null) return@withContext GeocodedAddress()

            val streetParts = buildList {
                if (!addr.subThoroughfare.isNullOrBlank()) add(addr.subThoroughfare.trim())
                if (!addr.thoroughfare.isNullOrBlank()) add(addr.thoroughfare.trim())
            }
            val street = when {
                streetParts.isNotEmpty() -> streetParts.joinToString(" ")
                !addr.featureName.isNullOrBlank() && addr.featureName != addr.postalCode -> addr.featureName.trim()
                addr.maxAddressLineIndex >= 0 -> addr.getAddressLine(0)?.substringBefore(",")?.trim().orEmpty()
                else -> ""
            }
            val area = addr.subLocality.orEmpty().trim()
            val city = addr.locality.orEmpty().trim()
            val district = addr.subAdminArea.orEmpty().trim()
            val state = addr.adminArea.orEmpty().trim()
            val postal = addr.postalCode.orEmpty().trim()
            val country = addr.countryName.orEmpty().trim()
            val fullLine = (0..addr.maxAddressLineIndex)
                .mapNotNull { addr.getAddressLine(it)?.trim()?.takeIf { s -> s.isNotEmpty() } }
                .firstOrNull()
                ?: listOf(street, area, city, district, state, postal, country)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(", ")

            GeocodedAddress(
                streetAddress = street,
                area = area,
                city = city.ifBlank { district },
                district = district,
                state = state,
                postalCode = postal,
                country = country,
                fullLine = fullLine,
            )
        } catch (_: Exception) {
            GeocodedAddress()
        }
    }

    fun buildLiveLocationData(
        profile: UserProfile,
        contacts: List<CareContact>,
        snapshot: LiveLocationSnapshot?,
        isSharingEnabled: Boolean,
        hasLocationPermission: Boolean,
        gpsError: String?,
        isCaregiverView: Boolean = false,
        patientNameOverride: String = "",
        isRemoteOnline: Boolean = false,
        lastSyncAgeSeconds: Int? = null,
    ): LiveLocationData {
        val rawFullName = patientNameOverride.ifBlank {
            if (!isCaregiverView) LoggedInUser.name.ifBlank { profile.fullName } else profile.fullName
        }.trim()
        val displayName = rawFullName.ifBlank { "Patient" }
        val firstName = displayName.substringBefore(" ").ifBlank { displayName }

        val hasFix = snapshot != null && (snapshot.latitude != 0.0 || snapshot.longitude != 0.0)
        val accuracyStr = if (snapshot != null && snapshot.accuracyMeters > 0f) {
            "±${snapshot.accuracyMeters.roundToInt()} m"
        } else {
            ""
        }

        val timeFormatted = if (snapshot != null && snapshot.timestampMillis > 0L) {
            try {
                SimpleDateFormat("dd MMM · h:mm:ss a", Locale.ENGLISH).format(Date(snapshot.timestampMillis))
            } catch (_: Exception) {
                "Just now"
            }
        } else {
            ""
        }

        val isFresh = if (isCaregiverView) {
            hasFix && isRemoteOnline
        } else {
            hasFix && snapshot != null && (System.currentTimeMillis() - snapshot.timestampMillis) <= 45_000L
        }

        val updatedPill = if (isCaregiverView) {
            when {
                hasFix && isFresh && accuracyStr.isNotBlank() -> "Online · $accuracyStr"
                hasFix && isFresh -> "Online · Live"
                hasFix && !isSharingEnabled -> "Sharing paused · Last known"
                hasFix -> "Offline · Last known"
                !isSharingEnabled -> "Patient sharing paused"
                else -> "Waiting for patient GPS"
            }
        } else {
            when {
                !hasLocationPermission -> "Location permission required"
                !isSharingEnabled -> "Location sharing paused"
                hasFix && isFresh && accuracyStr.isNotBlank() -> "Live · $accuracyStr"
                hasFix -> "Live GPS active"
                !gpsError.isNullOrBlank() -> "GPS unavailable"
                else -> "Acquiring GPS fix..."
            }
        }

        val street = snapshot?.address?.streetAddress.orEmpty()
        val area = snapshot?.address?.area.orEmpty()
        val city = snapshot?.address?.city.orEmpty()
        val district = snapshot?.address?.district.orEmpty()
        val state = snapshot?.address?.state.orEmpty()
        val postal = snapshot?.address?.postalCode.orEmpty()
        val country = snapshot?.address?.country.orEmpty()

        val areaDistrictLine = listOf(area, district)
            .filter { it.isNotBlank() && !it.equals(street, ignoreCase = true) }
            .distinct()
            .joinToString(", ")

        val cityStatePostal = buildList {
            if (city.isNotBlank()) add(city)
            val statePin = listOf(state, postal).filter { it.isNotBlank() }.joinToString(" - ")
            if (statePin.isNotBlank()) add(statePin)
        }.joinToString(", ")

        val savedHome = profile.homeAddress.trim()
        val isAtSavedHome = hasFix && savedHome.isNotBlank() && (
            (street.isNotBlank() && savedHome.contains(street, ignoreCase = true)) ||
                (postal.isNotBlank() && savedHome.contains(postal, ignoreCase = true))
            )

        val statusHeadline = if (isCaregiverView) {
            when {
                !hasFix && !isSharingEnabled -> "$firstName paused location sharing"
                !hasFix -> "Waiting for $firstName's device GPS"
                snapshot?.isEmergency == true -> "🚨 Emergency Location for $firstName"
                !isFresh -> "$firstName is Offline (Last Known Location)"
                isAtSavedHome -> "$firstName is at Home (Online)"
                city.isNotBlank() -> "$firstName is in $city (Online)"
                else -> "$firstName's Live Location (Online)"
            }
        } else {
            when {
                !hasLocationPermission -> "Location permission required"
                !isSharingEnabled -> "Location sharing is paused"
                !hasFix -> "GPS signal unavailable"
                isAtSavedHome -> "$firstName is at home"
                city.isNotBlank() -> "$firstName is in $city"
                else -> "$firstName's live location"
            }
        }

        val coordsText = if (snapshot != null && hasFix) {
            String.format(Locale.US, "Lat: %.6f · Lng: %.6f", snapshot.latitude, snapshot.longitude)
        } else {
            ""
        }

        val ageText = if (isCaregiverView && lastSyncAgeSeconds != null && lastSyncAgeSeconds > 45) {
            val mins = lastSyncAgeSeconds / 60
            if (mins > 0) " (${mins}m ago)" else " (${lastSyncAgeSeconds}s ago)"
        } else {
            ""
        }

        val lastSync = if (isCaregiverView) {
            when {
                hasFix -> buildString {
                    append(if (isFresh) "Synced $timeFormatted" else "Last seen $timeFormatted$ageText")
                    if (accuracyStr.isNotBlank()) append(" · Accuracy $accuracyStr")
                }
                !gpsError.isNullOrBlank() -> gpsError
                else -> "Waiting for $firstName's phone to upload GPS coordinates."
            }
        } else {
            when {
                !hasLocationPermission -> "Tap 'Allow Location' to grant GPS permission for real-time tracking."
                !isSharingEnabled -> "Turn on location sharing below to resume live GPS updates."
                hasFix -> buildString {
                    append("Updated $timeFormatted")
                    if (accuracyStr.isNotBlank()) append(" · Accuracy $accuracyStr")
                    if (snapshot?.provider?.isNotBlank() == true) append(" · ${snapshot.provider.uppercase(Locale.ENGLISH)}")
                }
                !gpsError.isNullOrBlank() -> gpsError
                else -> "Acquiring live GPS coordinates..."
            }
        }

        val permittedContacts = contacts.filter { it.shareLocation }
        val sharingTitle = when {
            contacts.isEmpty() -> "No emergency contacts saved"
            !isSharingEnabled -> "Location sharing paused"
            permittedContacts.isEmpty() -> "Sharing restricted for all contacts"
            permittedContacts.size == 1 -> "Sharing with ${permittedContacts[0].name}"
            permittedContacts.size == 2 -> "Sharing with ${permittedContacts[0].name} and ${permittedContacts[1].name}"
            else -> "Sharing with ${permittedContacts[0].name}, ${permittedContacts[1].name} and ${permittedContacts.size - 2} other(s)"
        }

        val sharingSubtitle = when {
            contacts.isEmpty() -> "Add emergency contacts in Contacts to share your emergency & live location."
            !isSharingEnabled -> "Enable sharing to stream real-time GPS to your linked caregivers and contacts."
            permittedContacts.isEmpty() -> "Enable 'Share Location' on emergency contacts to include GPS in SOS alerts."
            else -> "${permittedContacts.size} of ${contacts.size} emergency contact(s) permitted to receive live/emergency GPS."
        }

        val badgeText = if (isCaregiverView) {
            when {
                hasFix && isFresh -> "Online"
                hasFix -> "Offline"
                !isSharingEnabled -> "Paused"
                else -> "Unavailable"
            }
        } else {
            when {
                !hasLocationPermission -> "Permission needed"
                !isSharingEnabled -> "Paused"
                hasFix && isFresh -> "Online"
                hasFix -> "Last Known"
                else -> "Locating"
            }
        }

        val primaryContact = contacts.firstOrNull { it.isPrimary } ?: contacts.firstOrNull()
        val registeredPhone = profile.phoneNumber.trim()
        val callTarget = when {
            isCaregiverView && registeredPhone.isNotBlank() -> CallTarget(
                label = "Call $firstName",
                phoneNumber = registeredPhone.replace(Regex("[^+0-9]"), ""),
            )
            primaryContact != null && primaryContact.phoneNumber.isNotBlank() -> CallTarget(
                label = "Call ${primaryContact.name}",
                phoneNumber = "${primaryContact.countryCode}${primaryContact.phoneNumber}".replace(Regex("\\s+"), ""),
            )
            registeredPhone.isNotBlank() -> CallTarget(
                label = "Call $firstName",
                phoneNumber = registeredPhone.replace(Regex("[^+0-9]"), ""),
            )
            else -> null
        }

        return LiveLocationData(
            categoryText = if (isCaregiverView) {
                "CAREGIVER · ${firstName.uppercase(Locale.ENGLISH)}'S GPS"
            } else {
                "${firstName.uppercase(Locale.ENGLISH)}'S LIVE LOCATION"
            },
            title = if (isCaregiverView) "$firstName's Live Location" else "Live GPS Tracking",
            userName = displayName,
            updatedStatusText = updatedPill,
            locationStatus = statusHeadline,
            sharedBadgeText = badgeText,
            isLocationAvailable = hasFix,
            isPatientOnline = isFresh,
            isCaregiverView = isCaregiverView,
            isLastKnownFallback = hasFix && !isFresh,
            latitude = snapshot?.latitude,
            longitude = snapshot?.longitude,
            coordinatesText = coordsText,
            streetAddress = street,
            areaDistrictLine = areaDistrictLine,
            cityStatePostal = cityStatePostal,
            pinCode = postal,
            country = country,
            lastSyncText = lastSync,
            sharingTitle = sharingTitle,
            sharingSubtitle = sharingSubtitle,
            approvedContactsCount = permittedContacts.size,
            callTarget = callTarget,
        )
    }
}
