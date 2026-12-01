package com.example.simats.data.safezone

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class DetailedPlaceInfo(
    val placeName: String = "Not available",
    val buildingNumber: String = "Not available",
    val street: String = "Not available",
    val locality: String = "Not available",
    val subLocality: String = "Not available",
    val area: String = "Not available",
    val city: String = "Not available",
    val district: String = "Not available",
    val state: String = "Not available",
    val country: String = "Not available",
    val pinCode: String = "Not available",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val formattedAddress: String = "Not available",
) {
    val isValid: Boolean
        get() = latitude != 0.0 || longitude != 0.0

    fun toSummaryString(): String {
        val parts = listOf(placeName, street, locality, city, state, pinCode)
            .filter { it.isNotBlank() && it != "Not available" }
        return if (parts.isNotEmpty()) parts.joinToString(", ") else formattedAddress
    }
}

data class LocationSearchResult(
    val title: String,
    val subtitle: String,
    val latitude: Double,
    val longitude: Double,
    val placeInfo: DetailedPlaceInfo? = null,
)

class SafeZonePlaceService(private val context: Context) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun getDetailedAddress(
        latitude: Double,
        longitude: Double,
        apiKey: String? = null,
    ): DetailedPlaceInfo = withContext(Dispatchers.IO) {
        // 1. Try Android Native Geocoder
        var result = getFromNativeGeocoder(latitude, longitude)
        if (result.isValid && result.formattedAddress != "Not available") {
            return@withContext result
        }

        // 2. Fallback to Google Geocoding API if API key is provided
        if (!apiKey.isNullOrBlank()) {
            val apiResult = getFromGoogleGeocodingApi(latitude, longitude, apiKey)
            if (apiResult.isValid) {
                return@withContext apiResult
            }
        }

        return@withContext result
    }

    private suspend fun getFromNativeGeocoder(
        latitude: Double,
        longitude: Double,
    ): DetailedPlaceInfo = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) {
            return@withContext DetailedPlaceInfo(latitude = latitude, longitude = longitude)
        }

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

            if (addr != null) {
                return@withContext parseAddressObject(addr, latitude, longitude)
            }
        } catch (_: Exception) {}

        DetailedPlaceInfo(
            latitude = latitude,
            longitude = longitude,
            formattedAddress = String.format(Locale.US, "Coordinates: %.5f, %.5f", latitude, longitude),
        )
    }

    private fun parseAddressObject(
        addr: Address,
        lat: Double,
        lng: Double,
    ): DetailedPlaceInfo {
        val place = when {
            !addr.featureName.isNullOrBlank() && addr.featureName != addr.postalCode && addr.featureName != addr.subThoroughfare -> addr.featureName.trim()
            !addr.premises.isNullOrBlank() -> addr.premises.trim()
            else -> "Not available"
        }

        val bNum = addr.subThoroughfare?.trim().takeIf { !it.isNullOrBlank() } ?: "Not available"
        val streetName = addr.thoroughfare?.trim().takeIf { !it.isNullOrBlank() } ?: "Not available"
        val subLoc = addr.subLocality?.trim().takeIf { !it.isNullOrBlank() } ?: "Not available"
        val loc = addr.locality?.trim().takeIf { !it.isNullOrBlank() } ?: "Not available"
        val areaName = if (subLoc != "Not available") subLoc else loc
        val cityName = loc.takeIf { it != "Not available" } ?: addr.subAdminArea?.trim().takeIf { !it.isNullOrBlank() } ?: "Not available"
        val districtName = addr.subAdminArea?.trim().takeIf { !it.isNullOrBlank() } ?: "Not available"
        val stateName = addr.adminArea?.trim().takeIf { !it.isNullOrBlank() } ?: "Not available"
        val countryName = addr.countryName?.trim().takeIf { !it.isNullOrBlank() } ?: "Not available"
        val postal = addr.postalCode?.trim().takeIf { !it.isNullOrBlank() } ?: "Not available"

        val fullAddressLine = if (addr.maxAddressLineIndex >= 0) {
            addr.getAddressLine(0)?.trim()
        } else null

        val formatted = fullAddressLine.takeIf { !it.isNullOrBlank() } ?: buildString {
            val parts = listOf(place, streetName, subLoc, loc, stateName, postal, countryName)
                .filter { it.isNotBlank() && it != "Not available" }
            append(if (parts.isNotEmpty()) parts.joinToString(", ") else String.format(Locale.US, "%.5f, %.5f", lat, lng))
        }

        return DetailedPlaceInfo(
            placeName = place,
            buildingNumber = bNum,
            street = streetName,
            locality = loc,
            subLocality = subLoc,
            area = areaName,
            city = cityName,
            district = districtName,
            state = stateName,
            country = countryName,
            pinCode = postal,
            latitude = lat,
            longitude = lng,
            formattedAddress = formatted,
        )
    }

    private suspend fun getFromGoogleGeocodingApi(
        latitude: Double,
        longitude: Double,
        apiKey: String,
    ): DetailedPlaceInfo = withContext(Dispatchers.IO) {
        try {
            val url = "https://maps.googleapis.com/maps/api/geocode/json?latlng=$latitude,$longitude&key=$apiKey"
            val request = Request.Builder().url(url).build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext DetailedPlaceInfo(latitude = latitude, longitude = longitude)
                val body = response.body?.string().orEmpty()
                val json = JSONObject(body)
                val results = json.optJSONArray("results") ?: return@withContext DetailedPlaceInfo(latitude = latitude, longitude = longitude)
                if (results.length() == 0) return@withContext DetailedPlaceInfo(latitude = latitude, longitude = longitude)

                val first = results.getJSONObject(0)
                val formatted = first.optString("formatted_address", "Not available")
                val components = first.optJSONArray("address_components")

                var streetNumber = "Not available"
                var route = "Not available"
                var sublocality = "Not available"
                var locality = "Not available"
                var district = "Not available"
                var state = "Not available"
                var country = "Not available"
                var postalCode = "Not available"

                if (components != null) {
                    for (i in 0 until components.length()) {
                        val comp = components.getJSONObject(i)
                        val types = comp.optJSONArray("types") ?: continue
                        val longName = comp.optString("long_name", "Not available")
                        for (j in 0 until types.length()) {
                            when (types.getString(j)) {
                                "street_number" -> streetNumber = longName
                                "route" -> route = longName
                                "sublocality", "sublocality_level_1" -> sublocality = longName
                                "locality" -> locality = longName
                                "administrative_area_level_2" -> district = longName
                                "administrative_area_level_1" -> state = longName
                                "country" -> country = longName
                                "postal_code" -> postalCode = longName
                            }
                        }
                    }
                }

                DetailedPlaceInfo(
                    placeName = if (streetNumber != "Not available" && route != "Not available") "$streetNumber $route" else route,
                    buildingNumber = streetNumber,
                    street = route,
                    locality = locality,
                    subLocality = sublocality,
                    area = if (sublocality != "Not available") sublocality else locality,
                    city = locality,
                    district = district,
                    state = state,
                    country = country,
                    pinCode = postalCode,
                    latitude = latitude,
                    longitude = longitude,
                    formattedAddress = formatted,
                )
            }
        } catch (_: Exception) {
            DetailedPlaceInfo(latitude = latitude, longitude = longitude)
        }
    }

    suspend fun searchLocations(
        query: String,
        apiKey: String? = null,
    ): List<LocationSearchResult> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.length < 2) return@withContext emptyList()

        val results = mutableListOf<LocationSearchResult>()

        // 1. Search via Geocoder
        if (Geocoder.isPresent()) {
            val geocoder = Geocoder(context, Locale.getDefault())
            try {
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocationName(cleanQuery, 6)
                if (!addresses.isNullOrEmpty()) {
                    for (addr in addresses) {
                        val placeInfo = parseAddressObject(addr, addr.latitude, addr.longitude)
                        results.add(
                            LocationSearchResult(
                                title = placeInfo.toSummaryString().take(40),
                                subtitle = placeInfo.formattedAddress,
                                latitude = addr.latitude,
                                longitude = addr.longitude,
                                placeInfo = placeInfo,
                            ),
                        )
                    }
                }
            } catch (_: Exception) {}
        }

        // 2. Fallback to Google Geocoding API if native search returned nothing
        if (results.isEmpty() && !apiKey.isNullOrBlank()) {
            try {
                val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
                val url = "https://maps.googleapis.com/maps/api/geocode/json?address=$encoded&key=$apiKey"
                val request = Request.Builder().url(url).build()
                httpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val json = JSONObject(response.body?.string().orEmpty())
                        val arr = json.optJSONArray("results")
                        if (arr != null) {
                            for (i in 0 until arr.length().coerceAtMost(5)) {
                                val item = arr.getJSONObject(i)
                                val formatted = item.optString("formatted_address", "")
                                val geom = item.optJSONObject("geometry")
                                val loc = geom?.optJSONObject("location")
                                if (loc != null) {
                                    val lat = loc.optDouble("lat", 0.0)
                                    val lng = loc.optDouble("lng", 0.0)
                                    if (lat != 0.0 && lng != 0.0) {
                                        results.add(
                                            LocationSearchResult(
                                                title = formatted.substringBefore(",").take(40),
                                                subtitle = formatted,
                                                latitude = lat,
                                                longitude = lng,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        results.distinctBy { String.format(Locale.US, "%.4f,%.4f", it.latitude, it.longitude) }
    }

    suspend fun checkGoogleMapsApiActivation(apiKey: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        try {
            val url = "https://maps.googleapis.com/maps/api/geocode/json?latlng=13.0827,80.2707&key=$apiKey"
            val request = Request.Builder().url(url).build()
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                val json = JSONObject(body)
                val status = json.optString("status", "UNKNOWN")
                val errorMsg = json.optString("error_message", "")
                if (status == "OK" || status == "ZERO_RESULTS") {
                    Pair(true, "Google Maps & Geocoding API is active!")
                } else if (status == "REQUEST_DENIED") {
                    Pair(false, errorMsg.ifBlank { "API is not activated on your Google Cloud project." })
                } else {
                    Pair(false, if (errorMsg.isNotBlank()) "$status: $errorMsg" else "API Status: $status")
                }
            }
        } catch (e: Exception) {
            Pair(false, "Network test failed: ${e.message ?: "Unable to reach Google servers"}")
        }
    }
}
