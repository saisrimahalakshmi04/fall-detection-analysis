package com.example.simats

import com.example.simats.data.repository.CareContact
import com.example.simats.data.repository.GeocodedAddress
import com.example.simats.data.repository.LiveLocationSnapshot
import com.example.simats.data.repository.LocationRepository
import com.example.simats.data.repository.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationTrackingUnitTest {

    private val repo = LocationRepository()

    @Test
    fun caregiverView_neverClaimsPermissionOffOrAvailableWhenWaitingForPatientGps() {
        val data = repo.buildLiveLocationData(
            profile = UserProfile(fullName = "Ramesh Kumar", email = "ramesh@test.local", phoneNumber = "+919876543210"),
            contacts = emptyList(),
            snapshot = null,
            isSharingEnabled = true,
            hasLocationPermission = false,
            gpsError = null,
            isCaregiverView = true,
            patientNameOverride = "Ramesh Kumar",
            isRemoteOnline = false,
        )

        assertFalse(data.isLocationAvailable)
        assertNull(data.latitude)
        assertNull(data.longitude)
        assertEquals("Unavailable", data.sharedBadgeText)
        assertFalse(data.locationStatus.contains("Permission", ignoreCase = true))
        assertEquals("Call Ramesh", data.callTarget?.label)
    }

    @Test
    fun caregiverView_displaysOnlinePatientLocationAndFullAddress() {
        val snap = LiveLocationSnapshot(
            latitude = 13.0827,
            longitude = 80.2707,
            accuracyMeters = 8f,
            timestampMillis = System.currentTimeMillis(),
            provider = "Patient Live GPS",
            address = GeocodedAddress(
                streetAddress = "12 Anna Salai",
                area = "Teynampet",
                city = "Chennai",
                district = "Chennai District",
                state = "Tamil Nadu",
                postalCode = "600018",
                country = "India",
            ),
        )
        val contacts = listOf(
            CareContact("1", "SK", "Sita Kumar", "Daughter", "+91", "9000011111", "+91 9000011111", "Primary", true, shareLocation = true),
            CareContact("2", "AK", "Arjun Kumar", "Son", "+91", "9000022222", "+91 9000022222", "Backup", false, shareLocation = false),
        )
        val data = repo.buildLiveLocationData(
            profile = UserProfile(fullName = "Ramesh Kumar", email = "ramesh@test.local", phoneNumber = "+919876543210"),
            contacts = contacts,
            snapshot = snap,
            isSharingEnabled = true,
            hasLocationPermission = true,
            gpsError = null,
            isCaregiverView = true,
            patientNameOverride = "Ramesh Kumar",
            isRemoteOnline = true,
            lastSyncAgeSeconds = 5,
        )

        assertTrue(data.isLocationAvailable)
        assertTrue(data.isPatientOnline)
        assertEquals("Online", data.sharedBadgeText)
        assertEquals(13.0827, data.latitude!!, 0.0001)
        assertEquals(80.2707, data.longitude!!, 0.0001)
        assertEquals("12 Anna Salai", data.streetAddress)
        assertEquals("Teynampet, Chennai District", data.areaDistrictLine)
        assertEquals("Chennai, Tamil Nadu - 600018", data.cityStatePostal)
        assertEquals(1, data.approvedContactsCount)
        assertEquals("Sharing with Sita Kumar", data.sharingTitle)
    }

    @Test
    fun patientView_reportsPermissionRequiredHonestState() {
        val data = repo.buildLiveLocationData(
            profile = UserProfile(fullName = "Ramesh Kumar", email = "ramesh@test.local"),
            contacts = emptyList(),
            snapshot = null,
            isSharingEnabled = true,
            hasLocationPermission = false,
            gpsError = null,
            isCaregiverView = false,
        )
        assertFalse(data.isLocationAvailable)
        assertEquals("Location permission required", data.locationStatus)
        assertEquals("Permission needed", data.sharedBadgeText)
    }
}
