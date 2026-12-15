package com.example.simats.ui.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Looper
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.simats.data.repository.LocationHelper
import com.example.simats.ui.components.ClinicalBottomNavBar
import com.example.simats.ui.components.LocationPinIcon
import com.example.simats.ui.components.NavigationArrowIcon
import com.example.simats.ui.components.PhoneIcon
import com.example.simats.ui.components.ShieldCheckIcon
import com.example.simats.ui.components.TopBackBar
import com.example.simats.ui.dashboard.DashboardTab
import com.example.simats.ui.theme.BackgroundEnd
import com.example.simats.ui.theme.BackgroundMiddle
import com.example.simats.ui.theme.BackgroundStart
import com.example.simats.ui.theme.FallTheme
import com.example.simats.ui.theme.PrimaryBlue
import com.example.simats.ui.theme.PulseTeal
import com.example.simats.ui.theme.TextPrimary
import com.example.simats.ui.theme.TextSecondary
import com.example.simats.ui.theme.TextTeal
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.delay
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.io.File
import java.util.Locale

@SuppressLint("MissingPermission")
@Composable
fun LiveLocationScreen(
    viewModel: LiveLocationViewModel = remember { LiveLocationViewModel() },
    onNavigateBack: () -> Unit = {},
    onNavigateContacts: () -> Unit = {},
    onBottomTabSelected: (DashboardTab) -> Unit = { if (it == DashboardTab.HOME) onNavigateBack() },
    isCaregiverMode: Boolean = false,
    showBottomBar: Boolean = true,
) {
    val uiState by viewModel.uiState.collectAsState()
    val remoteHistory by viewModel.remoteHistory.collectAsState()
    val data = uiState.locationData
    val context = LocalContext.current

    val effectiveCaregiver = isCaregiverMode || viewModel.isCaregiverAccount()

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            (grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
        viewModel.onPermissionUpdated(granted = granted, fromUserClick = true, context = context)
    }

    val backgroundPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        viewModel.updateDeviceStates(context)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        viewModel.updateDeviceStates(context)
    }

    LaunchedEffect(effectiveCaregiver) {
        viewModel.refreshAccountData(context)
        if (effectiveCaregiver) {
            while (true) {
                viewModel.refreshRemotePatientLocation(context = context)
                delay(5_000L)
            }
        } else {
            val hasPerm = LocationHelper.hasLocationPermission(context)
            viewModel.onPermissionUpdated(granted = hasPerm, fromUserClick = false, context = context)
            if (!hasPerm) {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            }
        }
    }

    // Continuous FusedLocationProvider GPS updates on Patient device ONLY (5–8s cadence)
    DisposableEffect(effectiveCaregiver, uiState.hasLocationPermission, uiState.isSharingEnabled, uiState.isGpsServiceEnabled) {
        if (effectiveCaregiver || !uiState.hasLocationPermission || !uiState.isSharingEnabled) {
            onDispose { }
        } else {
            val gpsEnabled = LocationHelper.isGpsEnabled(context)
            viewModel.updateDeviceStates(context)
            if (!gpsEnabled) {
                viewModel.onGpsUnavailable("Device GPS / Location Services is turned off. Tap 'Turn On GPS' to resume.")
                onDispose { }
            } else {
                viewModel.setLocating(data.latitude == null)
                val fusedClient = LocationServices.getFusedLocationProviderClient(context)
                val cancelToken = CancellationTokenSource()

                fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancelToken.token)
                    .addOnSuccessListener { freshLoc ->
                        if (freshLoc != null) {
                            viewModel.onLiveLocationReceived(context, freshLoc)
                        }
                    }
                    .addOnFailureListener { err ->
                        viewModel.onGpsUnavailable("Unable to read GPS (${err.message ?: "signal unavailable"}). Showing last known position if available.")
                    }

                val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 6_000L)
                    .setMinUpdateIntervalMillis(4_000L)
                    .setMinUpdateDistanceMeters(0f)
                    .build()

                val callback = object : LocationCallback() {
                    override fun onLocationResult(result: LocationResult) {
                        val live = result.lastLocation ?: return
                        viewModel.onLiveLocationReceived(context, live)
                    }
                }

                try {
                    fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
                } catch (_: SecurityException) {
                    viewModel.onPermissionUpdated(false, context = context)
                } catch (e: Exception) {
                    viewModel.onGpsUnavailable("Location update error: ${e.message ?: "Unable to start GPS"}")
                }

                onDispose {
                    cancelToken.cancel()
                    try {
                        fusedClient.removeLocationUpdates(callback)
                    } catch (_: Exception) {}
                }
            }
        }
    }

    fun openGoogleMapsDirections(lat: Double, lng: Double) {
        val navUri = Uri.parse(String.format(Locale.US, "google.navigation:q=%.6f,%.6f", lat, lng))
        val mapsIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
            setPackage("com.google.android.apps.maps")
        }
        try {
            if (mapsIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(mapsIntent)
            } else {
                val webUri = Uri.parse(
                    String.format(Locale.US, "https://www.google.com/maps/dir/?api=1&destination=%.6f,%.6f", lat, lng),
                )
                context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
            }
        } catch (_: Exception) {
            val webUri = Uri.parse(
                String.format(Locale.US, "https://www.google.com/maps/dir/?api=1&destination=%.6f,%.6f", lat, lng),
            )
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, webUri)) }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(BackgroundStart, BackgroundMiddle, BackgroundEnd),
                ),
            )
            .systemBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = if (showBottomBar) 80.dp else 24.dp)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                TopBackBar(
                    onNavigateBack = onNavigateBack,
                    showBell = !effectiveCaregiver,
                )

                Text(
                    text = data.categoryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextTeal,
                    letterSpacing = 0.5.sp,
                )

                Text(
                    text = data.title,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            // Patient Device Permission / GPS Readiness Prompts
            if (!effectiveCaregiver && !uiState.hasLocationPermission) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFFFBEB),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFCD34D)),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Location Permission Required",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF92400E),
                        )
                        Text(
                            text = "Safe Fall needs location permission to track your live GPS coordinates and share emergencies with caregivers.",
                            fontSize = 12.sp,
                            color = Color(0xFF78350F),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                        ),
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Allow Location", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            if (uiState.permissionDeniedOnce) {
                                OutlinedButton(
                                    onClick = { LocationHelper.openAppSettings(context) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Open Settings", fontSize = 12.sp, color = PrimaryBlue, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            } else if (!effectiveCaregiver && !uiState.isGpsServiceEnabled) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFEF2F2),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFCA5A5)),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "GPS Services Disabled",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFDC2626),
                            )
                            Text(
                                text = "Turn on Android Location / GPS to detect your coordinates.",
                                fontSize = 11.sp,
                                color = Color(0xFF991B1B),
                            )
                        }
                        Button(
                            onClick = { LocationHelper.openLocationSettings(context) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Turn On GPS", fontSize = 12.sp, color = Color.White)
                        }
                    }
                }
            }

            // Optional Background Location & Notification prompt on Patient phone when foreground location already granted
            if (!effectiveCaregiver && uiState.hasLocationPermission && uiState.isSharingEnabled &&
                (!uiState.hasBackgroundPermission || !uiState.hasNotificationPermission)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFEFF6FF),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFBFDBFE)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Keep Tracking Active in Background",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryBlue,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!uiState.hasBackgroundPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                Button(
                                    onClick = {
                                        backgroundPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Allow Background GPS", fontSize = 11.sp)
                                }
                            }
                            if (!uiState.hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                OutlinedButton(
                                    onClick = {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Allow Notifications", fontSize = 11.sp, color = PrimaryBlue)
                                }
                            }
                        }
                    }
                }
            }

            // Interactive OpenStreetMap with Live Moving Patient Marker
            RealInteractiveMapCard(
                latitude = data.latitude,
                longitude = data.longitude,
                markerTitle = data.userName.ifBlank { "Patient Location" },
                statusText = data.updatedStatusText,
                isOnline = data.isPatientOnline,
                isCaregiverView = effectiveCaregiver,
                isLocating = uiState.isLocating,
                hasPermission = effectiveCaregiver || uiState.hasLocationPermission,
                isSharingEnabled = uiState.isSharingEnabled,
                gpsError = uiState.gpsError,
                permissionDeniedOnce = uiState.permissionDeniedOnce,
                onRequestPermission = {
                    locationPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                        ),
                    )
                },
                onOpenSettings = { LocationHelper.openAppSettings(context) },
                onResumeSharing = {
                    if (!effectiveCaregiver && !uiState.isSharingEnabled) {
                        viewModel.toggleLocationSharing(context)
                    }
                },
            )

            // Real Location & Address Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = data.locationStatus,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                data.isPatientOnline -> TextPrimary
                                data.isLocationAvailable -> Color(0xFFB45309)
                                else -> Color(0xFFDC2626)
                            },
                            modifier = Modifier.weight(1f),
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        val badgeBg = when {
                            data.isPatientOnline -> Color(0xFFDCFCE7)
                            data.isLocationAvailable -> Color(0xFFFEF3C7)
                            !effectiveCaregiver && !uiState.hasLocationPermission -> Color(0xFFFEE2E2)
                            else -> Color(0xFFF1F5F9)
                        }
                        val badgeFg = when {
                            data.isPatientOnline -> PulseTeal
                            data.isLocationAvailable -> Color(0xFFB45309)
                            !effectiveCaregiver && !uiState.hasLocationPermission -> Color(0xFFDC2626)
                            else -> TextSecondary
                        }

                        Surface(shape = CircleShape, color = badgeBg) {
                            Text(
                                text = "● ${data.sharedBadgeText}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = badgeFg,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    if (data.isLocationAvailable) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            if (data.streetAddress.isNotBlank()) {
                                Text(
                                    text = data.streetAddress,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary,
                                )
                            }
                            if (data.areaDistrictLine.isNotBlank()) {
                                Text(
                                    text = data.areaDistrictLine,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextPrimary,
                                )
                            }
                            if (data.cityStatePostal.isNotBlank()) {
                                Text(
                                    text = data.cityStatePostal,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextPrimary,
                                )
                            }
                            if (data.country.isNotBlank()) {
                                Text(
                                    text = data.country,
                                    fontSize = 12.sp,
                                    color = TextSecondary,
                                )
                            }
                            if (data.coordinatesText.isNotBlank()) {
                                Text(
                                    text = data.coordinatesText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PrimaryBlue,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Coordinates unavailable",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextSecondary,
                        )
                    }

                    Text(
                        text = data.lastSyncText,
                        fontSize = 12.sp,
                        color = TextSecondary,
                    )
                }
            }

            // Sharing & Privacy Banner (Switch enabled for Patient, read-only status for Caregiver)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        if (data.approvedContactsCount == 0) {
                            onNavigateContacts()
                        }
                    },
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFEBF7F5),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFDCFCE7),
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                ShieldCheckIcon(
                                    modifier = Modifier.size(20.dp),
                                    color = PulseTeal,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = data.sharingTitle,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = data.sharingSubtitle,
                                fontSize = 11.sp,
                                color = TextSecondary,
                                lineHeight = 15.sp,
                            )
                        }
                    }

                    if (!effectiveCaregiver) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = uiState.isSharingEnabled,
                            onCheckedChange = { viewModel.toggleLocationSharing(context) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PulseTeal,
                            ),
                        )
                    }
                }
            }

            // Call Saved Emergency Contact / Patient Button
            val callTarget = data.callTarget
            Surface(
                onClick = {
                    if (callTarget != null) {
                        val dialUri = Uri.parse("tel:${callTarget.phoneNumber}")
                        context.startActivity(Intent(Intent.ACTION_DIAL, dialUri))
                    } else {
                        onNavigateContacts()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFFEDF5FF),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    PhoneIcon(modifier = Modifier.size(18.dp), color = PrimaryBlue)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = callTarget?.label ?: "Add Emergency Contact to Call",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue,
                    )
                }
            }

            // Get Directions Button (Active whenever Patient GPS or Last Known coordinates exist)
            val lat = data.latitude
            val lng = data.longitude
            Button(
                onClick = {
                    if (lat != null && lng != null) {
                        openGoogleMapsDirections(lat, lng)
                    }
                },
                enabled = lat != null && lng != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryBlue,
                    disabledContainerColor = Color(0xFFCBD5E1),
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    NavigationArrowIcon(modifier = Modifier.size(18.dp), color = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            lat != null && lng != null && data.isLastKnownFallback -> "Get Directions (Last Known)"
                            lat != null && lng != null -> "Get Directions"
                            else -> "Waiting for Patient Coordinates"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }

            // Remote Patient Trail for Caregiver
            if (effectiveCaregiver && remoteHistory.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    shadowElevation = 2.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Recent Patient Location Trail",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        remoteHistory.take(8).forEach { loc ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = loc.addressText.ifBlank { String.format(Locale.US, "%.5f, %.5f", loc.latitude, loc.longitude) },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = "Synced ${loc.recordedAt} · ±${loc.accuracyMeters.toInt()} m",
                                    fontSize = 11.sp,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = data.mapDisclaimerText,
                fontSize = 11.sp,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            )
        }

        if (showBottomBar) {
            ClinicalBottomNavBar(
                selectedTab = DashboardTab.HOME,
                onTabSelected = { tab ->
                    viewModel.onTabSelected(tab)
                    onBottomTabSelected(tab)
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun RealInteractiveMapCard(
    latitude: Double?,
    longitude: Double?,
    markerTitle: String,
    statusText: String,
    isOnline: Boolean,
    isCaregiverView: Boolean,
    isLocating: Boolean,
    hasPermission: Boolean,
    isSharingEnabled: Boolean,
    gpsError: String?,
    permissionDeniedOnce: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onResumeSharing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var markerRef by remember { mutableStateOf<Marker?>(null) }
    var hasCenteredOnce by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val cfg = Configuration.getInstance()
        cfg.userAgentValue = context.packageName
        val cacheBase = File(context.cacheDir, "osmdroid")
        cacheBase.mkdirs()
        cfg.osmdroidBasePath = cacheBase
        cfg.osmdroidTileCache = File(cacheBase, "tiles").apply { mkdirs() }
    }

    DisposableEffect(mapViewRef) {
        val mv = mapViewRef
        mv?.onResume()
        onDispose {
            mv?.onPause()
        }
    }

    LaunchedEffect(latitude, longitude, markerTitle, mapViewRef) {
        val mv = mapViewRef ?: return@LaunchedEffect
        if (latitude != null && longitude != null) {
            val point = GeoPoint(latitude, longitude)
            val marker = markerRef ?: Marker(mv).also { m ->
                m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                mv.overlays.add(m)
                markerRef = m
            }
            marker.position = point
            marker.title = markerTitle
            marker.snippet = String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
            if (!hasCenteredOnce) {
                mv.controller.setZoom(16.5)
                mv.controller.setCenter(point)
                hasCenteredOnce = true
            } else {
                mv.controller.animateTo(point)
            }
            mv.invalidate()
        }
    }

    val canShowMap = latitude != null && longitude != null &&
        (isCaregiverView || (hasPermission && isSharingEnabled))

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(270.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFFE8F1F5)),
    ) {
        if (canShowMap && latitude != null && longitude != null) {
            AndroidView(
                factory = { ctx ->
                    MapView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        setTileSource(TileSourceFactory.MAPNIK)
                        setMultiTouchControls(true)
                        zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                        minZoomLevel = 4.0
                        maxZoomLevel = 20.0
                        setOnTouchListener { v, event ->
                            when (event.actionMasked) {
                                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                                    v.parent?.requestDisallowInterceptTouchEvent(true)
                                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                                    v.parent?.requestDisallowInterceptTouchEvent(false)
                            }
                            false
                        }
                        val initialPoint = GeoPoint(latitude, longitude)
                        controller.setZoom(16.5)
                        controller.setCenter(initialPoint)
                        val m = Marker(this).apply {
                            position = initialPoint
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            title = markerTitle
                        }
                        overlays.add(m)
                        markerRef = m
                        mapViewRef = this
                        hasCenteredOnce = true
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )

            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MapControlButton(label = "+") {
                    mapViewRef?.controller?.zoomIn()
                }
                MapControlButton(label = "−") {
                    mapViewRef?.controller?.zoomOut()
                }
                MapControlButton(label = "◎") {
                    mapViewRef?.controller?.animateTo(GeoPoint(latitude, longitude))
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFEAF2F8))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (isLocating && (isCaregiverView || (hasPermission && isSharingEnabled))) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(32.dp),
                        color = PrimaryBlue,
                        strokeWidth = 3.dp,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (isCaregiverView) "Loading patient GPS coordinates..." else "Acquiring live GPS fix...",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        modifier = Modifier.size(52.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            LocationPinIcon(
                                modifier = Modifier.size(24.dp),
                                color = if (!hasPermission && !isCaregiverView) Color(0xFFDC2626) else PrimaryBlue,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = when {
                            isCaregiverView && !isSharingEnabled -> "Patient Sharing Paused"
                            isCaregiverView -> "Waiting for Patient GPS"
                            !hasPermission -> "Location Permission Required"
                            !isSharingEnabled -> "Location Sharing Paused"
                            else -> "GPS Signal Unavailable"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = gpsError ?: when {
                            isCaregiverView -> "Map will appear automatically once the patient device uploads its live GPS location."
                            !isSharingEnabled -> "Enable sharing below to broadcast live GPS to linked caregivers."
                            else -> "Allow GPS location access to view your live position."
                        },
                        fontSize = 12.sp,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 16.sp,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (!isCaregiverView && !hasPermission) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onRequestPermission,
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            ) {
                                Text(text = "Allow Location", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            if (permissionDeniedOnce) {
                                OutlinedButton(
                                    onClick = onOpenSettings,
                                    shape = RoundedCornerShape(18.dp),
                                ) {
                                    Text(text = "Open Settings", color = PrimaryBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else if (!isCaregiverView && !isSharingEnabled) {
                        Button(
                            onClick = onResumeSharing,
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PulseTeal),
                        ) {
                            Text(text = "Enable Sharing", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(14.dp),
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.95f),
            shadowElevation = 2.dp,
        ) {
            Text(
                text = "● $statusText",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = when {
                    latitude != null && longitude != null && isOnline -> PulseTeal
                    latitude != null && longitude != null -> Color(0xFFB45309)
                    else -> Color(0xFFDC2626)
                },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun MapControlButton(
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.95f),
        shadowElevation = 3.dp,
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable { onClick() },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = PrimaryBlue,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun LiveLocationScreenPreview() {
    FallTheme {
        LiveLocationScreen()
    }
}
