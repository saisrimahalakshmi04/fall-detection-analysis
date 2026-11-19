package com.example.simats.data.repository

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import java.util.Locale

data class DeviceLocation(
    val latitude: Double,
    val longitude: Double,
    val displayText: String,
)

object LocationHelper {
    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun getBestLastKnownLocation(context: Context): DeviceLocation? {
        if (!hasLocationPermission(context)) return null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        return try {
            val providers = manager.getProviders(true)
            var best: Location? = null
            for (provider in providers) {
                val loc = try {
                    manager.getLastKnownLocation(provider)
                } catch (_: SecurityException) {
                    null
                } catch (_: Exception) {
                    null
                }
                if (loc != null) {
                    if (best == null || loc.accuracy < best.accuracy || loc.time > best.time) {
                        best = loc
                    }
                }
            }
            best?.let {
                val mapsUrl = String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", it.latitude, it.longitude)
                val text = String.format(Locale.US, "GPS: %.5f, %.5f (%s)", it.latitude, it.longitude, mapsUrl)
                DeviceLocation(
                    latitude = it.latitude,
                    longitude = it.longitude,
                    displayText = text,
                )
            }
        } catch (_: Exception) {
            null
        }
    }
}

