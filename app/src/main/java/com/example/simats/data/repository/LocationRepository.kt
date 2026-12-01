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
    val city: String = "",
    val state: String = "",
    val postalCode: String = "",
    val country: String = "",
)

data class LiveLocationSnapshot(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val timestampMillis: Long,
    val provider: String,
    val address: GeocodedAddress = GeocodedAddress(),
)

data class CallTarget(
    val label: String,
    val phoneNumber: String,
)

data class LiveLocationData(
    val categoryText: String = "LIVE LOCATION",
    val title: String = "Close, even from afar",
    val userName: String = "",
    val updatedStatusText: String = "Location unavailable",
    val locationStatus: String = "Location unavailable",
    val sharedBadgeText: String = "Paused",
    val isLocationAvailable: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val coordinatesText: String = "",
    val streetAddress: String = "",
    val cityStatePostal: String = "",
    val country: String = "",
    val lastSyncText: String = "Waiting for live GPS signal...",
    val sharingTitle: String = "No emergency contacts saved",
    val sharingSubtitle: String = "Add emergency contacts in your profile to share your live location.",
    val approvedContactsCount: Int = 0,
    val callTarget: CallTarget? = null,
    val mapDisclaimerText: String = "Live OpenStreetMap & Android Fused GPS · Accuracy depends on signal strength.",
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
                !addr.subLocality.isNullOrBlank() -> addr.subLocality.trim()
                !addr.featureName.isNullOrBlank() && addr.featureName != addr.postalCode -> addr.featureName.trim()
                addr.maxAddressLineIndex >= 0 -> addr.getAddressLine(0)?.substringBefore(",")?.trim().orEmpty()
                else -> ""
            }

            GeocodedAddress(
                streetAddress = street,
                city = (addr.locality ?: addr.subAdminArea).orEmpty().trim(),
                state = addr.adminArea.orEmpty().trim(),
                postalCode = addr.postalCode.orEmpty().trim(),
                country = addr.countryName.orEmpty().trim(),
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
    ): LiveLocationData {
        val isTemplateProfile = profile.email.equals("eleanor.williams@email.com", ignoreCase = true)
        val rawFullName = LoggedInUser.name.ifBlank {
            if (isTemplateProfile) "" else profile.fullName
        }.trim()
        val displayName = rawFullName.ifBlank { "User" }
        val firstName = displayName.substringBefore(" ").ifBlank { displayName }

        val hasFix = snapshot != null
        val accuracyStr = if (snapshot != null && snapshot.accuracyMeters > 0f) {
            "±${snapshot.accuracyMeters.roundToInt()} m"
        } else {
            ""
        }
        val timeFormatted = if (snapshot != null) {
            try {
                val pattern = "h:mm:ss a".replace("j", "h").replace("J", "H")
                SimpleDateFormat(pattern, Locale.ENGLISH).format(Date(snapshot.timestampMillis))
            } catch (_: Exception) {
                "Just now"
            }
        } else {
            ""
        }

        val updatedPill = when {
            !hasLocationPermission -> "Location permission needed"
            !isSharingEnabled -> "Location sharing paused"
            snapshot != null && accuracyStr.isNotBlank() -> "Live · $accuracyStr"
            snapshot != null -> "Live GPS active"
            !gpsError.isNullOrBlank() -> "Location unavailable"
            else -> "Locating via GPS..."
        }

        val street = snapshot?.address?.streetAddress.orEmpty()
        val city = snapshot?.address?.city.orEmpty()
        val state = snapshot?.address?.state.orEmpty()
        val postal = snapshot?.address?.postalCode.orEmpty()
        val country = snapshot?.address?.country.orEmpty()

        val cityStatePostal = buildList {
            if (city.isNotBlank()) add(city)
            val stateZip = listOf(state, postal).filter { it.isNotBlank() }.joinToString(" ")
            if (stateZip.isNotBlank()) add(stateZip)
        }.joinToString(", ")

        val savedHome = if (isTemplateProfile) "" else profile.homeAddress.trim()
        val isAtSavedHome = hasFix && savedHome.isNotBlank() && (
            (street.isNotBlank() && savedHome.contains(street, ignoreCase = true)) ||
                (postal.isNotBlank() && savedHome.contains(postal, ignoreCase = true))
            )

        val statusHeadline = when {
            !hasLocationPermission -> "Location unavailable"
            !isSharingEnabled -> "Location sharing is off"
            !hasFix -> "Location unavailable"
            isAtSavedHome -> "$firstName is at home"
            city.isNotBlank() -> "$firstName is in $city"
            else -> "$firstName's current location"
        }

        val coordsText = if (snapshot != null) {
            String.format(Locale.US, "Lat: %.6f · Lng: %.6f", snapshot.latitude, snapshot.longitude)
        } else {
            ""
        }

        val lastSync = when {
            !hasLocationPermission -> "Grant location permission to retrieve live GPS coordinates."
            !isSharingEnabled -> "Enable location sharing to resume live GPS updates."
            snapshot != null -> buildString {
                append("Updated $timeFormatted")
                if (accuracyStr.isNotBlank()) append(" · Accuracy $accuracyStr")
                if (snapshot.provider.isNotBlank()) append(" · ${snapshot.provider.uppercase(Locale.ENGLISH)}")
            }
            !gpsError.isNullOrBlank() -> gpsError
            else -> "Acquiring live GPS fix..."
        }

        // Dynamic sharing text from actual saved emergency contacts
        val sharingTitle = when {
            contacts.isEmpty() -> "No emergency contacts saved"
            !isSharingEnabled -> "Location sharing paused"
            contacts.size == 1 -> "Sharing with ${contacts[0].name}"
            contacts.size == 2 -> "Sharing with ${contacts[0].name} and ${contacts[1].name}"
            else -> "Sharing with ${contacts[0].name}, ${contacts[1].name} and ${contacts.size - 2} other(s)"
        }

        val sharingSubtitle = when {
            contacts.isEmpty() -> "Add emergency contacts in your profile to share your live location."
            !isSharingEnabled -> "Tap to resume sharing with your ${contacts.size} approved contact(s)."
            else -> "Only your ${contacts.size} saved emergency contact(s) can view this live location."
        }

        val badgeText = when {
            !hasLocationPermission -> "Permission off"
            !isSharingEnabled -> "Paused"
            contacts.isEmpty() -> "Private"
            hasFix -> "Shared"
            else -> "Locating"
        }

        // Call target: actual registered user phone number, or primary saved emergency contact phone
        val primaryContact = contacts.firstOrNull { it.isPrimary } ?: contacts.firstOrNull()
        val registeredPhone = if (isTemplateProfile) "" else profile.phoneNumber.trim()
        val callTarget = when {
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
            categoryText = "${firstName.uppercase(Locale.ENGLISH)}'S LIVE LOCATION",
            title = "Close, even from afar",
            userName = displayName,
            updatedStatusText = updatedPill,
            locationStatus = statusHeadline,
            sharedBadgeText = badgeText,
            isLocationAvailable = hasFix,
            latitude = snapshot?.latitude,
            longitude = snapshot?.longitude,
            coordinatesText = coordsText,
            streetAddress = street,
            cityStatePostal = cityStatePostal,
            country = country,
            lastSyncText = lastSync,
            sharingTitle = sharingTitle,
            sharingSubtitle = sharingSubtitle,
            approvedContactsCount = contacts.size,
            callTarget = callTarget,
        )
    }
}
