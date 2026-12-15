package com.example.simats.data.safezone

import org.json.JSONArray
import org.json.JSONObject

enum class SafeZoneStatus {
    SAFE,
    OUTSIDE_SAFE_ZONE,
    DISABLED,
    UNCONFIGURED,
}

data class SafeZoneConfig(
    val id: String = "primary_safe_zone",
    val name: String = "Home Safe Zone",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val radiusMeters: Float = 250f,
    val isEnabled: Boolean = true,
    val placeName: String = "Not available",
    val street: String = "Not available",
    val area: String = "Not available",
    val city: String = "Not available",
    val district: String = "Not available",
    val state: String = "Not available",
    val country: String = "India",
    val pinCode: String = "Not available",
    val formattedAddress: String = "Not available",
    val createdAt: Long = System.currentTimeMillis(),
) {
    val isConfigured: Boolean
        get() = latitude != 0.0 || longitude != 0.0

    fun toJson(): String {
        val obj = JSONObject()
        obj.put("id", id)
        obj.put("name", name)
        obj.put("latitude", latitude)
        obj.put("longitude", longitude)
        obj.put("radiusMeters", radiusMeters.toDouble())
        obj.put("isEnabled", isEnabled)
        obj.put("placeName", placeName)
        obj.put("street", street)
        obj.put("area", area)
        obj.put("city", city)
        obj.put("district", district)
        obj.put("state", state)
        obj.put("country", country)
        obj.put("pinCode", pinCode)
        obj.put("formattedAddress", formattedAddress)
        obj.put("createdAt", createdAt)
        return obj.toString()
    }

    companion object {
        fun fromJson(jsonStr: String?): SafeZoneConfig? {
            if (jsonStr.isNullOrBlank()) return null
            return try {
                val obj = JSONObject(jsonStr)
                SafeZoneConfig(
                    id = obj.optString("id", "primary_safe_zone"),
                    name = obj.optString("name", "Home Safe Zone"),
                    latitude = obj.optDouble("latitude", 0.0),
                    longitude = obj.optDouble("longitude", 0.0),
                    radiusMeters = obj.optDouble("radiusMeters", 250.0).toFloat(),
                    isEnabled = obj.optBoolean("isEnabled", true),
                    placeName = obj.optString("placeName", "Not available"),
                    street = obj.optString("street", "Not available"),
                    area = obj.optString("area", "Not available"),
                    city = obj.optString("city", "Not available"),
                    district = obj.optString("district", "Not available"),
                    state = obj.optString("state", "Not available"),
                    country = obj.optString("country", "India"),
                    pinCode = obj.optString("pinCode", "Not available"),
                    formattedAddress = obj.optString("formattedAddress", "Not available"),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

data class SafeZoneEvent(
    val id: String = System.currentTimeMillis().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val eventType: String = "EXIT", // "EXIT" or "ENTER"
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val distanceMeters: Float = 0f,
    val address: String = "",
    val mapsUrl: String = "",
) {
    fun toJson(): JSONObject {
        val obj = JSONObject()
        obj.put("id", id)
        obj.put("timestamp", timestamp)
        obj.put("eventType", eventType)
        obj.put("latitude", latitude)
        obj.put("longitude", longitude)
        obj.put("distanceMeters", distanceMeters.toDouble())
        obj.put("address", address)
        obj.put("mapsUrl", mapsUrl)
        return obj
    }

    companion object {
        fun fromJson(obj: JSONObject): SafeZoneEvent {
            return SafeZoneEvent(
                id = obj.optString("id", System.currentTimeMillis().toString()),
                timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                eventType = obj.optString("eventType", "EXIT"),
                latitude = obj.optDouble("latitude", 0.0),
                longitude = obj.optDouble("longitude", 0.0),
                distanceMeters = obj.optDouble("distanceMeters", 0.0).toFloat(),
                address = obj.optString("address", ""),
                mapsUrl = obj.optString("mapsUrl", ""),
            )
        }

        fun listToJson(events: List<SafeZoneEvent>): String {
            val array = JSONArray()
            events.take(50).forEach { array.put(it.toJson()) }
            return array.toString()
        }

        fun listFromJson(jsonStr: String?): List<SafeZoneEvent> {
            if (jsonStr.isNullOrBlank()) return emptyList()
            return try {
                val array = JSONArray(jsonStr)
                val list = mutableListOf<SafeZoneEvent>()
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    list.add(fromJson(obj))
                }
                list
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

data class SafeZoneDashboardState(
    val config: SafeZoneConfig? = null,
    val status: SafeZoneStatus = SafeZoneStatus.UNCONFIGURED,
    val currentLatitude: Double? = null,
    val currentLongitude: Double? = null,
    val accuracyMeters: Float = 0f,
    val distanceFromCenterMeters: Float = 0f,
    val distanceFromBoundaryMeters: Float = 0f,
    val lastUpdateEpochMillis: Long = 0L,
    val lastSyncedAtText: String = "",
    val isPatientOnline: Boolean = false,
    val isPatientSharingEnabled: Boolean = true,
    val currentAddress: String = "Waiting for GPS coordinates...",
    val currentPlace: DetailedPlaceInfo = DetailedPlaceInfo(),
    val safeZonePlace: DetailedPlaceInfo = DetailedPlaceInfo(),
    val isServiceRunning: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val isBackgroundLocationGranted: Boolean = false,
    val hasNotificationPermission: Boolean = true,
    val isGpsEnabled: Boolean = true,
    val isMapConnected: Boolean = true,
    val mapStatusText: String = "CONNECTED",
    val isLocationUpdatesEnabled: Boolean = true,
    val isEmergencyNotificationEnabled: Boolean = true,
    val isFamilyAlertEnabled: Boolean = true,
    val events: List<SafeZoneEvent> = emptyList(),
)
