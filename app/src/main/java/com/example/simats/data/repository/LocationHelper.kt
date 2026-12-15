package com.example.simats.data.repository

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.Locale

data class DeviceLocation(
    val latitude: Double,
    val longitude: Double,
    val displayText: String,
    val accuracyMeters: Float = 0f,
    val isLastKnownFallback: Boolean = false,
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

    fun hasFineLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasBackgroundLocationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return hasLocationPermission(context)
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_BACKGROUND_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isGpsEnabled(context: Context): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return try {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        } catch (_: Exception) {
            false
        }
    }

    fun openAppSettings(context: Context) {
        try {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    fun openLocationSettings(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    fun formatLocationDisplay(lat: Double, lng: Double, prefix: String = "GPS"): String {
        val mapsUrl = String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", lat, lng)
        return String.format(Locale.US, "%s: %.5f, %.5f (%s)", prefix, lat, lng, mapsUrl)
    }

    @SuppressLint("MissingPermission")
    fun getBestLastKnownLocation(context: Context): DeviceLocation? {
        if (hasLocationPermission(context)) {
            val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            if (manager != null) {
                try {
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
                    if (best != null && (best.latitude != 0.0 || best.longitude != 0.0)) {
                        return DeviceLocation(
                            latitude = best.latitude,
                            longitude = best.longitude,
                            displayText = formatLocationDisplay(best.latitude, best.longitude),
                            accuracyMeters = if (best.hasAccuracy()) best.accuracy else 0f,
                            isLastKnownFallback = true,
                        )
                    }
                } catch (_: Exception) {}
            }
        }

        // Fall back to last synced patient coordinates if hardware GPS is temporarily unavailable
        val remoteCached = PatientLocationSyncRepository.latestRemoteLocationFlow.value
        if (remoteCached != null && (remoteCached.latitude != 0.0 || remoteCached.longitude != 0.0)) {
            return DeviceLocation(
                latitude = remoteCached.latitude,
                longitude = remoteCached.longitude,
                displayText = formatLocationDisplay(remoteCached.latitude, remoteCached.longitude, "Last Known GPS"),
                accuracyMeters = remoteCached.accuracyMeters,
                isLastKnownFallback = true,
            )
        }
        return null
    }

    @SuppressLint("MissingPermission")
    fun captureFreshOrLastKnownLocation(
        context: Context,
        onResult: (DeviceLocation?) -> Unit,
    ) {
        if (!hasLocationPermission(context) || !isGpsEnabled(context)) {
            onResult(getBestLastKnownLocation(context))
            return
        }
        try {
            val fused = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                .addOnSuccessListener { fresh ->
                    if (fresh != null && (fresh.latitude != 0.0 || fresh.longitude != 0.0)) {
                        onResult(
                            DeviceLocation(
                                latitude = fresh.latitude,
                                longitude = fresh.longitude,
                                displayText = formatLocationDisplay(fresh.latitude, fresh.longitude),
                                accuracyMeters = if (fresh.hasAccuracy()) fresh.accuracy else 0f,
                                isLastKnownFallback = false,
                            )
                        )
                    } else {
                        fused.lastLocation.addOnSuccessListener { last ->
                            if (last != null && (last.latitude != 0.0 || last.longitude != 0.0)) {
                                onResult(
                                    DeviceLocation(
                                        latitude = last.latitude,
                                        longitude = last.longitude,
                                        displayText = formatLocationDisplay(last.latitude, last.longitude, "Last Known GPS"),
                                        accuracyMeters = if (last.hasAccuracy()) last.accuracy else 0f,
                                        isLastKnownFallback = true,
                                    )
                                )
                            } else {
                                onResult(getBestLastKnownLocation(context))
                            }
                        }.addOnFailureListener {
                            onResult(getBestLastKnownLocation(context))
                        }
                    }
                }
                .addOnFailureListener {
                    onResult(getBestLastKnownLocation(context))
                }
        } catch (_: Exception) {
            onResult(getBestLastKnownLocation(context))
        }
    }
}
