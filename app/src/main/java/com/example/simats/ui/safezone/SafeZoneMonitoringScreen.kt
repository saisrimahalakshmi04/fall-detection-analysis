package com.example.simats.ui.safezone

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Looper
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.simats.data.repository.CallTarget
import com.example.simats.data.repository.LocationHelper
import com.example.simats.data.safezone.DetailedPlaceInfo
import com.example.simats.data.safezone.LocationSearchResult
import com.example.simats.data.safezone.SafeZoneConfig
import com.example.simats.data.safezone.SafeZoneDashboardState
import com.example.simats.data.safezone.SafeZoneEvent
import com.example.simats.data.safezone.SafeZoneRepository
import com.example.simats.data.safezone.SafeZoneStatus
import com.example.simats.ui.components.LocationPinIcon
import com.example.simats.ui.components.NavigationArrowIcon
import com.example.simats.ui.components.PhoneIcon
import com.example.simats.ui.components.ShieldCheckIcon
import com.example.simats.ui.components.SirenAlertIcon
import com.example.simats.ui.components.TopBackBar
import com.example.simats.ui.theme.BackgroundEnd
import com.example.simats.ui.theme.BackgroundMiddle
import com.example.simats.ui.theme.BackgroundStart
import com.example.simats.ui.theme.CardBorder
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@SuppressLint("MissingPermission")
@Composable
fun SafeZoneMonitoringScreen(
    viewModel: SafeZoneViewModel = remember { SafeZoneViewModel() },
    onNavigateBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val isCaregiver = viewModel.isCaregiverAccount()
    val patientName = viewModel.resolvePatientDisplayName()

    val dashboardState by viewModel.dashboardState.collectAsState()
    val config by viewModel.configState.collectAsState()
    val status by viewModel.statusState.collectAsState()
    val events by viewModel.eventsState.collectAsState()

    val editorZoneName by viewModel.editorZoneName.collectAsState()
    val editorLat by viewModel.editorLatitude.collectAsState()
    val editorLng by viewModel.editorLongitude.collectAsState()
    val editorRadius by viewModel.editorRadiusMeters.collectAsState()
    val editorPlace by viewModel.editorPlaceDetails.collectAsState()

    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()

    val enableInteractiveMap by viewModel.enableInteractiveMap.collectAsState()
    val mapLoadStatus by viewModel.mapLoadStatus.collectAsState()
    val permissionDeniedOnce by viewModel.permissionDeniedOnce.collectAsState()

    val isSaving by viewModel.isSaving.collectAsState()
    val message by viewModel.message.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    var showManualCoordDialog by remember { mutableStateOf(false) }
    var manualLatInput by remember { mutableStateOf("") }
    var manualLngInput by remember { mutableStateOf("") }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            (grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
        viewModel.onPermissionDialogResult(context, granted)
    }

    val backgroundPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        viewModel.checkDeviceServices(context)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        viewModel.checkDeviceServices(context)
    }

    LaunchedEffect(isCaregiver) {
        viewModel.refresh(context)
        if (isCaregiver) {
            // Caregiver continuously polls linked patient's synced GPS every 5 seconds
            while (true) {
                delay(5_000L)
                viewModel.refresh(context)
            }
        } else if (!LocationHelper.hasLocationPermission(context)) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    // Active FusedLocationProvider GPS updates on PATIENT device ONLY (never on Caregiver device)
    DisposableEffect(isCaregiver, dashboardState.hasLocationPermission, dashboardState.isLocationUpdatesEnabled) {
        if (isCaregiver || !LocationHelper.hasLocationPermission(context) || !dashboardState.isLocationUpdatesEnabled) {
            onDispose {}
        } else {
            val fusedClient = LocationServices.getFusedLocationProviderClient(context)
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 6_000L)
                .setMinUpdateIntervalMillis(4_000L)
                .setMinUpdateDistanceMeters(0f)
                .build()

            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val loc = result.lastLocation ?: return
                    SafeZoneRepository().onLocationUpdated(context, loc.latitude, loc.longitude, loc.accuracy)
                }
            }

            try {
                fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
            } catch (_: Exception) {}

            onDispose {
                try {
                    fusedClient.removeLocationUpdates(callback)
                } catch (_: Exception) {}
            }
        }
    }

    fun openMapsDirections(lat: Double, lng: Double) {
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
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Column(modifier = Modifier.fillMaxWidth()) {
                TopBackBar(
                    onNavigateBack = onNavigateBack,
                    showBell = false,
                )

                Text(
                    text = if (isCaregiver) "CAREGIVER · REAL-TIME TRACKING & GEOFENCE" else "GEOFENCING & REAL-TIME GPS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextTeal,
                    letterSpacing = 0.5.sp,
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "Safe Zone Monitoring",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )

                Text(
                    text = if (isCaregiver) {
                        "Monitoring $patientName · Live GPS & Geofence Alerts"
                    } else {
                        "OpenStreetMap · Fused GPS · Safe Zone Boundary Alerts"
                    },
                    fontSize = 13.sp,
                    color = TextSecondary,
                )
            }

            // Message Banner
            AnimatedVisibility(visible = message != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.clearMessage() },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFEFF6FF),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFBFDBFE)),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = message ?: "",
                            fontSize = 12.sp,
                            color = PrimaryBlue,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "✕",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryBlue,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }

            // Error Banner
            AnimatedVisibility(visible = errorMessage != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.clearErrorMessage() },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEF2F2),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFECACA)),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            fontSize = 12.sp,
                            color = Color(0xFFDC2626),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "✕",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFDC2626),
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }

            // Patient-Only Permission & GPS Hardware Banners (Caregiver NEVER sees local permission prompts)
            if (!isCaregiver && !dashboardState.hasLocationPermission) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFFFBEB),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFDE68A)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Location Permission Required",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF92400E),
                        )
                        Text(
                            text = "Grant location access so Safe Fall can monitor your GPS coordinates and alert caregivers if you leave the Safe Zone.",
                            fontSize = 11.sp,
                            color = Color(0xFFB45309),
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
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Allow Location", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            if (permissionDeniedOnce) {
                                OutlinedButton(
                                    onClick = { LocationHelper.openAppSettings(context) },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Open Settings", fontSize = 12.sp, color = PrimaryBlue, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            } else if (!isCaregiver && !dashboardState.isGpsEnabled) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEF2F2),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFECACA)),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Device GPS is Disabled",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFDC2626),
                            )
                            Text(
                                text = "Turn on Android Location / GPS for accurate real-time coordinates.",
                                fontSize = 11.sp,
                                color = Color(0xFF991B1B),
                            )
                        }
                        Button(
                            onClick = { viewModel.openGpsSettings(context) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text("Turn On GPS", fontSize = 12.sp, color = Color.White)
                        }
                    }
                }
            }

            // Real-Time Status Hero Card
            SafeZoneStatusDashboardCard(
                dashboardState = dashboardState,
                config = config,
                status = status,
                isCaregiver = isCaregiver,
                patientName = patientName,
                onToggleMonitoring = { enabled ->
                    viewModel.toggleMonitoring(context, enabled)
                },
            )

            // Quick Emergency Action Row: Call Contact / Patient & Get Directions to Patient
            val callTarget: CallTarget? = viewModel.resolveCallTarget()
            val patLat = dashboardState.currentLatitude
            val patLng = dashboardState.currentLongitude
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        if (callTarget != null) {
                            val dialUri = Uri.parse("tel:${callTarget.phoneNumber}")
                            context.startActivity(Intent(Intent.ACTION_DIAL, dialUri))
                        } else {
                            viewModel.setCenterCoordinates(
                                context,
                                patLat ?: config?.latitude ?: 0.0,
                                patLng ?: config?.longitude ?: 0.0,
                            )
                        }
                    },
                    enabled = callTarget != null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    PhoneIcon(modifier = Modifier.size(16.dp), color = PrimaryBlue)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = callTarget?.label ?: "No Contact Phone",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (callTarget != null) PrimaryBlue else TextSecondary,
                        maxLines = 1,
                    )
                }

                Button(
                    onClick = {
                        val destLat = patLat ?: config?.latitude
                        val destLng = patLng ?: config?.longitude
                        if (destLat != null && destLng != null) {
                            openMapsDirections(destLat, destLng)
                        }
                    },
                    enabled = patLat != null && patLng != null,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryBlue,
                        disabledContainerColor = Color(0xFFCBD5E1),
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    NavigationArrowIcon(modifier = Modifier.size(16.dp), color = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (patLat != null && patLng != null) "Get Directions" else "Waiting for GPS",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }

            // Location Search Bar for setting Safe Zone center
            LocationSearchBar(
                query = searchQuery,
                onQueryChange = { viewModel.onSearchQueryChanged(context, it) },
                isSearching = isSearching,
                results = searchResults,
                onSelectResult = { res ->
                    viewModel.selectSearchResult(context, res)
                    focusManager.clearFocus()
                },
                onClear = { viewModel.clearSearch() },
            )

            // Interactive OpenStreetMap with Live Moving Patient Marker + Safe Zone Geofence Circle
            RealOpenStreetMapSafeZoneContainer(
                isMapEnabled = enableInteractiveMap,
                patientName = patientName,
                patientLat = dashboardState.currentLatitude,
                patientLng = dashboardState.currentLongitude,
                isPatientOnline = dashboardState.isPatientOnline,
                centerLat = editorLat ?: config?.latitude,
                centerLng = editorLng ?: config?.longitude,
                radiusMeters = editorRadius,
                zoneName = editorZoneName,
                isInside = status != SafeZoneStatus.OUTSIDE_SAFE_ZONE,
                cameraMoveEvents = viewModel.cameraMoveEvents,
                onMapTap = { lat, lng ->
                    viewModel.setCenterCoordinates(context, lat, lng)
                },
                onZoneCenterDragged = { lat, lng ->
                    viewModel.setCenterCoordinates(context, lat, lng)
                },
                onRecenter = {
                    viewModel.recenterOnLivePatientOrCenter(context)
                },
            )

            // Patient Live GPS Reverse-Geocoded Address Breakdown
            if (dashboardState.currentLatitude != null && dashboardState.currentLongitude != null) {
                ExactPlaceDetailsCard(
                    placeInfo = dashboardState.currentPlace.copy(
                        latitude = dashboardState.currentLatitude ?: 0.0,
                        longitude = dashboardState.currentLongitude ?: 0.0,
                        formattedAddress = dashboardState.currentAddress,
                    ),
                    title = if (isCaregiver) "$patientName's Live Address & Coordinates" else "Your Current Address & Coordinates",
                    badgeText = if (dashboardState.isPatientOnline) "Online · Live" else "Last Known",
                )
            }

            // Selected Safe Zone Center Address Breakdown
            ExactPlaceDetailsCard(
                placeInfo = editorPlace,
                title = "Selected Safe Zone Center Address",
                badgeText = "Geofence Center",
            )

            // Safe Zone Setup & Boundary Customization Card
            SafeZoneSetupCard(
                zoneName = editorZoneName,
                onZoneNameChange = { viewModel.setZoneName(it) },
                radiusMeters = editorRadius,
                onRadiusSelected = { viewModel.setRadius(it) },
                centerLat = editorLat,
                centerLng = editorLng,
                isCaregiver = isCaregiver,
                isConfigured = config?.isConfigured == true,
                isSaving = isSaving,
                onUseCurrentGps = { viewModel.useCurrentLocation(context) },
                onEnterManually = {
                    manualLatInput = editorLat?.toString() ?: ""
                    manualLngInput = editorLng?.toString() ?: ""
                    showManualCoordDialog = true
                },
                onSave = { viewModel.saveSafeZone(context) },
                onDelete = { viewModel.deleteSafeZone(context) },
            )

            // Services & Controls Section
            AllEnableOptionsCard(
                isCaregiver = isCaregiver,
                enableMap = enableInteractiveMap,
                onToggleMap = { viewModel.toggleInteractiveMap(it) },
                isGpsEnabled = dashboardState.isGpsEnabled,
                onEnableGps = { viewModel.openGpsSettings(context) },
                isMonitoringEnabled = config?.isEnabled == true,
                onToggleMonitoring = { viewModel.toggleMonitoring(context, it) },
                hasLocationPermission = dashboardState.hasLocationPermission,
                onRequestLocationPermission = {
                    locationPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                        ),
                    )
                },
                isBackgroundLocationGranted = dashboardState.isBackgroundLocationGranted,
                onRequestBackgroundPermission = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        backgroundPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    }
                },
                hasNotificationPermission = dashboardState.hasNotificationPermission,
                onRequestNotificationPermission = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                isEmergencyNotificationEnabled = dashboardState.isEmergencyNotificationEnabled,
                onToggleEmergencyNotification = { viewModel.toggleEmergencyNotifications(it) },
                isFamilyAlertEnabled = dashboardState.isFamilyAlertEnabled,
                onToggleFamilyAlert = { viewModel.toggleFamilyContactAlerts(it) },
                isLocationUpdatesEnabled = dashboardState.isLocationUpdatesEnabled,
                onToggleLocationUpdates = { viewModel.toggleLocationUpdates(it) },
            )

            // Boundary Enter / Exit History Timeline
            SafeZoneHistoryCard(
                events = events,
                onOpenMaps = { url ->
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                },
            )

            Spacer(modifier = Modifier.height(16.dp))
        }

        if (showManualCoordDialog) {
            AlertDialog(
                onDismissRequest = { showManualCoordDialog = false },
                title = {
                    Text(
                        text = "Enter Safe Zone Coordinates",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Enter exact latitude and longitude decimal coordinates:",
                            fontSize = 12.sp,
                            color = TextSecondary,
                        )
                        Column {
                            Text("Latitude", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                            BasicTextField(
                                value = manualLatInput,
                                onValueChange = { manualLatInput = it },
                                textStyle = TextStyle(fontSize = 14.sp, color = TextPrimary),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .background(Color(0xFFF1F5F9), RoundedCornerShape(8.dp))
                                    .padding(10.dp),
                            )
                        }
                        Column {
                            Text("Longitude", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                            BasicTextField(
                                value = manualLngInput,
                                onValueChange = { manualLngInput = it },
                                textStyle = TextStyle(fontSize = 14.sp, color = TextPrimary),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .background(Color(0xFFF1F5F9), RoundedCornerShape(8.dp))
                                    .padding(10.dp),
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val lat = manualLatInput.trim().toDoubleOrNull()
                            val lng = manualLngInput.trim().toDoubleOrNull()
                            if (lat != null && lng != null && lat in -90.0..90.0 && lng in -180.0..180.0) {
                                viewModel.setCenterCoordinates(context, lat, lng, triggerCameraMove = true)
                                showManualCoordDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    ) {
                        Text("Apply", color = Color.White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showManualCoordDialog = false }) {
                        Text("Cancel", color = TextSecondary)
                    }
                },
            )
        }
    }
}

@Composable
private fun RealOpenStreetMapSafeZoneContainer(
    isMapEnabled: Boolean,
    patientName: String,
    patientLat: Double?,
    patientLng: Double?,
    isPatientOnline: Boolean,
    centerLat: Double?,
    centerLng: Double?,
    radiusMeters: Float,
    zoneName: String,
    isInside: Boolean,
    cameraMoveEvents: kotlinx.coroutines.flow.SharedFlow<MapMoveEvent>,
    onMapTap: (Double, Double) -> Unit,
    onZoneCenterDragged: (Double, Double) -> Unit,
    onRecenter: () -> Unit,
) {
    val context = LocalContext.current
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var patientMarkerRef by remember { mutableStateOf<Marker?>(null) }
    var zoneCenterMarkerRef by remember { mutableStateOf<Marker?>(null) }
    var zoneCircleRef by remember { mutableStateOf<Polygon?>(null) }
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

    LaunchedEffect(mapViewRef) {
        val mv = mapViewRef ?: return@LaunchedEffect
        cameraMoveEvents.collectLatest { event ->
            mv.controller.setZoom(event.zoom.toDouble())
            mv.controller.animateTo(GeoPoint(event.latitude, event.longitude))
        }
    }

    // Update Moving Patient Marker + Safe Zone Geofence Circle dynamically
    LaunchedEffect(patientLat, patientLng, centerLat, centerLng, radiusMeters, isInside, isPatientOnline, mapViewRef) {
        val mv = mapViewRef ?: return@LaunchedEffect

        // 1. Safe Zone Circle & Draggable Center Marker
        if (centerLat != null && centerLng != null) {
            val zPoint = GeoPoint(centerLat, centerLng)
            val circle = zoneCircleRef ?: Polygon(mv).also { p ->
                mv.overlays.add(0, p)
                zoneCircleRef = p
            }
            circle.points = Polygon.pointsAsCircle(zPoint, radiusMeters.toDouble())
            circle.fillPaint.color = if (isInside) AndroidColor.argb(48, 16, 185, 129) else AndroidColor.argb(48, 239, 68, 68)
            circle.outlinePaint.color = if (isInside) AndroidColor.rgb(16, 185, 129) else AndroidColor.rgb(220, 38, 38)
            circle.outlinePaint.strokeWidth = 4f

            val zMarker = zoneCenterMarkerRef ?: Marker(mv).also { m ->
                m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                m.isDraggable = true
                m.setOnMarkerDragListener(object : Marker.OnMarkerDragListener {
                    override fun onMarkerDrag(marker: Marker) {}
                    override fun onMarkerDragStart(marker: Marker) {}
                    override fun onMarkerDragEnd(marker: Marker) {
                        onZoneCenterDragged(marker.position.latitude, marker.position.longitude)
                    }
                })
                mv.overlays.add(m)
                zoneCenterMarkerRef = m
            }
            zMarker.position = zPoint
            zMarker.title = zoneName.ifBlank { "Safe Zone Center" }
            zMarker.snippet = "Radius: ${radiusMeters.toInt()}m (Drag to move)"
        }

        // 2. Moving Patient GPS Marker
        if (patientLat != null && patientLng != null) {
            val pPoint = GeoPoint(patientLat, patientLng)
            val pMarker = patientMarkerRef ?: Marker(mv).also { m ->
                m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                mv.overlays.add(m)
                patientMarkerRef = m
            }
            pMarker.position = pPoint
            pMarker.title = "$patientName (${if (isPatientOnline) "Live" else "Last Known"})"
            pMarker.snippet = String.format(Locale.US, "Lat: %.5f, Lng: %.5f", patientLat, patientLng)
            pMarker.showInfoWindow()

            if (!hasCenteredOnce) {
                mv.controller.setZoom(16.5)
                mv.controller.setCenter(pPoint)
                hasCenteredOnce = true
            } else {
                mv.controller.animateTo(pPoint)
            }
        } else if (!hasCenteredOnce && centerLat != null && centerLng != null) {
            mv.controller.setZoom(16.0)
            mv.controller.setCenter(GeoPoint(centerLat, centerLng))
            hasCenteredOnce = true
        }

        mv.invalidate()
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(315.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFFE8F1F5)),
    ) {
        if (!isMapEnabled) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Interactive map rendering paused.\nEnable Interactive Map below to view live map.",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            val initLat = patientLat ?: centerLat ?: 13.0827
            val initLng = patientLng ?: centerLng ?: 80.2707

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

                        val tapOverlay = MapEventsOverlay(object : MapEventsReceiver {
                            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                                onMapTap(p.latitude, p.longitude)
                                return true
                            }

                            override fun longPressHelper(p: GeoPoint): Boolean {
                                onMapTap(p.latitude, p.longitude)
                                return true
                            }
                        })
                        overlays.add(tapOverlay)

                        controller.setZoom(if (patientLat != null || centerLat != null) 16.5 else 5.0)
                        controller.setCenter(GeoPoint(initLat, initLng))
                        mapViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )

            // Top-Left Hint Badge
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                shape = RoundedCornerShape(10.dp),
                color = Color.White.copy(alpha = 0.94f),
                shadowElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LocationPinIcon(modifier = Modifier.size(13.dp), color = PrimaryBlue)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (patientLat == null && centerLat == null) {
                            "Waiting for GPS or tap map to set Safe Zone"
                        } else {
                            "Tap map to place Safe Zone · Drag marker to adjust"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                    )
                }
            }

            // Bottom-Right Interactive Map Controls (+ Zoom In, - Zoom Out, ◎ Center on Patient)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable { mapViewRef?.controller?.zoomIn() },
                    shape = CircleShape,
                    color = Color.White,
                    shadowElevation = 3.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("+", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    }
                }
                Surface(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable { mapViewRef?.controller?.zoomOut() },
                    shape = CircleShape,
                    color = Color.White,
                    shadowElevation = 3.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("−", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    }
                }
                Surface(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable { onRecenter() },
                    shape = CircleShape,
                    color = Color.White,
                    shadowElevation = 4.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        NavigationArrowIcon(modifier = Modifier.size(17.dp), color = PrimaryBlue)
                    }
                }
            }

            // Bottom-Left Live Patient Indicator Pill
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp),
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.94f),
                shadowElevation = 2.dp,
            ) {
                Text(
                    text = when {
                        patientLat != null && isPatientOnline -> "● Patient Online"
                        patientLat != null -> "● Last Known Position"
                        else -> "● Waiting for Patient GPS"
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        patientLat != null && isPatientOnline -> PulseTeal
                        patientLat != null -> Color(0xFFB45309)
                        else -> Color(0xFFDC2626)
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun LocationSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    isSearching: Boolean,
    results: List<LocationSearchResult>,
    onSelectResult: (LocationSearchResult) -> Unit,
    onClear: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            shadowElevation = 2.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LocationPinIcon(modifier = Modifier.size(18.dp), color = PrimaryBlue)
                Spacer(modifier = Modifier.width(10.dp))
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    textStyle = TextStyle(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextPrimary,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.weight(1f),
                    decorationBox = { innerTextField ->
                        if (query.isEmpty()) {
                            Text(
                                text = "Search address, area, city or PIN code...",
                                fontSize = 13.sp,
                                color = Color(0xFF94A3B8),
                            )
                        }
                        innerTextField()
                    },
                )
                if (isSearching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = PrimaryBlue,
                        strokeWidth = 2.dp,
                    )
                } else if (query.isNotEmpty()) {
                    Text(
                        text = "✕",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextSecondary,
                        modifier = Modifier
                            .clickable { onClear() }
                            .padding(4.dp),
                    )
                }
            }
        }

        AnimatedVisibility(visible = results.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                shadowElevation = 4.dp,
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)),
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    results.forEach { res ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectResult(res) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LocationPinIcon(modifier = Modifier.size(16.dp), color = PulseTeal)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = res.title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = res.subtitle,
                                    fontSize = 11.sp,
                                    color = TextSecondary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SafeZoneStatusDashboardCard(
    dashboardState: SafeZoneDashboardState,
    config: SafeZoneConfig?,
    status: SafeZoneStatus,
    isCaregiver: Boolean,
    patientName: String,
    onToggleMonitoring: (Boolean) -> Unit,
) {
    val isEnabled = config?.isEnabled == true
    val isOutside = status == SafeZoneStatus.OUTSIDE_SAFE_ZONE
    val isSafe = status == SafeZoneStatus.SAFE
    val hasPatientGps = dashboardState.currentLatitude != null && dashboardState.currentLongitude != null

    val cardBg = when {
        isOutside -> Color(0xFFFEF2F2)
        isSafe -> Color(0xFFF0FDF4)
        else -> Color.White
    }

    val borderColor = when {
        isOutside -> Color(0xFFFCA5A5)
        isSafe -> Color(0xFFBBF7D0)
        else -> Color(0xFFE2E8F0)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = androidx.compose.foundation.BorderStroke(1.5.dp, borderColor),
        shadowElevation = 3.dp,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            when {
                                isOutside -> Color(0xFFDC2626)
                                isSafe -> Color(0xFF16A34A)
                                else -> Color(0xFF64748B)
                            },
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    if (isOutside) {
                        SirenAlertIcon(modifier = Modifier.size(16.dp), color = Color.White)
                    } else if (isSafe) {
                        ShieldCheckIcon(modifier = Modifier.size(16.dp), color = Color.White)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when (status) {
                            SafeZoneStatus.SAFE -> "SAFE · INSIDE ZONE"
                            SafeZoneStatus.OUTSIDE_SAFE_ZONE -> "OUTSIDE SAFE ZONE"
                            SafeZoneStatus.DISABLED -> "MONITORING OFF"
                            SafeZoneStatus.UNCONFIGURED -> "NOT CONFIGURED"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        letterSpacing = 0.5.sp,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isEnabled) "Active" else "Off",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isEnabled) PulseTeal else TextSecondary,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                    Switch(
                        checked = isEnabled,
                        onCheckedChange = onToggleMonitoring,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PulseTeal,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Color(0xFFCBD5E1),
                        ),
                    )
                }
            }

            Column {
                val subject = if (isCaregiver) patientName else "You"
                Text(
                    text = when (status) {
                        SafeZoneStatus.SAFE -> "$subject inside ${config?.name ?: "Safe Zone"}"
                        SafeZoneStatus.OUTSIDE_SAFE_ZONE -> "Warning: $subject moved outside Safe Zone"
                        SafeZoneStatus.DISABLED -> "Safe Zone boundary alerts are paused"
                        SafeZoneStatus.UNCONFIGURED -> "Set a Safe Zone center & radius below"
                    },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isOutside) Color(0xFFDC2626) else TextPrimary,
                )

                Text(
                    text = if (hasPatientGps) {
                        dashboardState.currentAddress
                    } else if (isCaregiver && !dashboardState.isPatientSharingEnabled) {
                        "Patient has paused GPS sharing on their phone."
                    } else {
                        "Waiting for live GPS coordinates from patient's device..."
                    },
                    fontSize = 12.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }

            // Status Badges Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    color = when {
                        hasPatientGps && dashboardState.isPatientOnline -> Color(0xFFDCFCE7)
                        hasPatientGps -> Color(0xFFFEF3C7)
                        else -> Color(0xFFFEE2E2)
                    },
                ) {
                    Text(
                        text = when {
                            hasPatientGps && dashboardState.isPatientOnline -> "PATIENT: ONLINE"
                            hasPatientGps -> "LAST KNOWN"
                            else -> "GPS: WAITING"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            hasPatientGps && dashboardState.isPatientOnline -> Color(0xFF16A34A)
                            hasPatientGps -> Color(0xFFB45309)
                            else -> Color(0xFFDC2626)
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 5.dp),
                    )
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    color = if (isOutside) Color(0xFFFEE2E2) else Color(0xFFE0F2FE),
                ) {
                    Text(
                        text = if (isOutside) "BOUNDARY EXIT" else if (isSafe) "WITHIN RADIUS" else "NO GEOFENCE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isOutside) Color(0xFFDC2626) else PrimaryBlue,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 5.dp),
                    )
                }
            }

            if (config?.isConfigured == true && hasPatientGps) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Distance from Center", fontSize = 10.sp, color = TextSecondary)
                            Text(
                                text = "${dashboardState.distanceFromCenterMeters.toInt()} m",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = if (isOutside) "Outside Boundary" else "Remaining Inside",
                                fontSize = 10.sp,
                                color = if (isOutside) Color(0xFFDC2626) else TextSecondary,
                            )
                            Text(
                                text = "${dashboardState.distanceFromBoundaryMeters.toInt()} m",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isOutside) Color(0xFFDC2626) else PulseTeal,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val coordsText = if (dashboardState.currentLatitude != null && dashboardState.currentLongitude != null) {
                    String.format(Locale.US, "Lat: %.5f, Lng: %.5f", dashboardState.currentLatitude, dashboardState.currentLongitude)
                } else {
                    "Coordinates unavailable"
                }

                val timeFormatted = if (dashboardState.lastSyncedAtText.isNotBlank()) {
                    dashboardState.lastSyncedAtText
                } else if (dashboardState.lastUpdateEpochMillis > 0L) {
                    SimpleDateFormat("h:mm:ss a", Locale.ENGLISH).format(Date(dashboardState.lastUpdateEpochMillis))
                } else {
                    "Not synced yet"
                }

                Text(text = coordsText, fontSize = 11.sp, color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
                Text(text = "Updated $timeFormatted", fontSize = 11.sp, color = TextSecondary)
            }
        }
    }
}

@Composable
private fun ExactPlaceDetailsCard(
    placeInfo: DetailedPlaceInfo,
    title: String,
    badgeText: String,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder),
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
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFFF1F5F9),
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PrimaryBlue,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            Text(
                text = placeInfo.formattedAddress,
                fontSize = 13.sp,
                color = TextPrimary,
                fontWeight = FontWeight.Medium,
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PlaceDetailRow(label = "Street", value = placeInfo.street)
                PlaceDetailRow(label = "Area / Locality", value = placeInfo.area)
                PlaceDetailRow(label = "City", value = placeInfo.city)
                PlaceDetailRow(label = "District", value = placeInfo.district)
                PlaceDetailRow(label = "State", value = placeInfo.state)
                PlaceDetailRow(label = "PIN Code", value = placeInfo.pinCode)
                PlaceDetailRow(
                    label = "Latitude",
                    value = if (placeInfo.latitude != 0.0) String.format(Locale.US, "%.6f", placeInfo.latitude) else "Not available",
                )
                PlaceDetailRow(
                    label = "Longitude",
                    value = if (placeInfo.longitude != 0.0) String.format(Locale.US, "%.6f", placeInfo.longitude) else "Not available",
                )
            }
        }
    }
}

@Composable
private fun PlaceDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, fontSize = 11.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
        Text(
            text = value,
            fontSize = 11.sp,
            color = if (value == "Not available") Color(0xFF94A3B8) else TextPrimary,
            fontWeight = if (value == "Not available") FontWeight.Normal else FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun SafeZoneSetupCard(
    zoneName: String,
    onZoneNameChange: (String) -> Unit,
    radiusMeters: Float,
    onRadiusSelected: (Float) -> Unit,
    centerLat: Double?,
    centerLng: Double?,
    isCaregiver: Boolean,
    isConfigured: Boolean,
    isSaving: Boolean,
    onUseCurrentGps: () -> Unit,
    onEnterManually: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Safe Zone Boundary Settings",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Safe Zone Name", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
                BasicTextField(
                    value = zoneName,
                    onValueChange = onZoneNameChange,
                    textStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF8FAFC), RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Safe Zone Radius (Selected: ${radiusMeters.toInt()}m)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val radiusOptions = listOf(100f, 250f, 500f, 1000f)
                    val radiusLabels = listOf("100 m", "250 m", "500 m", "1000 m")

                    radiusOptions.forEachIndexed { index, r ->
                        val isSelected = (radiusMeters == r)
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onRadiusSelected(r) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) PrimaryBlue else Color(0xFFF1F5F9),
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = radiusLabels[index],
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else TextPrimary,
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onUseCurrentGps,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE0F2FE)),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                ) {
                    Text(
                        text = if (isCaregiver) "Use Patient GPS" else "Current GPS Position",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue,
                    )
                }

                Button(
                    onClick = onEnterManually,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9)),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                ) {
                    Text(
                        text = "Coordinates Input",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                }
            }

            Button(
                onClick = onSave,
                enabled = !isSaving && centerLat != null && centerLng != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryBlue,
                    disabledContainerColor = Color(0xFFCBD5E1),
                ),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = "Save & Activate Safe Zone",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }

            if (isConfigured) {
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Delete Safe Zone",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFDC2626),
                    )
                }
            }
        }
    }
}

@Composable
private fun AllEnableOptionsCard(
    isCaregiver: Boolean,
    enableMap: Boolean,
    onToggleMap: (Boolean) -> Unit,
    isGpsEnabled: Boolean,
    onEnableGps: () -> Unit,
    isMonitoringEnabled: Boolean,
    onToggleMonitoring: (Boolean) -> Unit,
    hasLocationPermission: Boolean,
    onRequestLocationPermission: () -> Unit,
    isBackgroundLocationGranted: Boolean,
    onRequestBackgroundPermission: () -> Unit,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    isEmergencyNotificationEnabled: Boolean,
    onToggleEmergencyNotification: (Boolean) -> Unit,
    isFamilyAlertEnabled: Boolean,
    onToggleFamilyAlert: (Boolean) -> Unit,
    isLocationUpdatesEnabled: Boolean,
    onToggleLocationUpdates: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Services & Controls",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
            )

            EnableOptionSwitch(
                title = "Interactive OpenStreetMap",
                subtitle = "Live map with streets, Safe Zone circle & patient pin",
                isChecked = enableMap,
                onCheckedChange = onToggleMap,
            )

            EnableOptionSwitch(
                title = "Safe Zone Monitoring",
                subtitle = "Boundary enter & exit alerts",
                isChecked = isMonitoringEnabled,
                onCheckedChange = onToggleMonitoring,
            )

            if (!isCaregiver) {
                EnableOptionActionRow(
                    title = "Device GPS Services",
                    subtitle = if (isGpsEnabled) "Hardware GPS is active" else "GPS is currently off",
                    actionLabel = if (isGpsEnabled) "Active" else "Turn On",
                    isPositive = isGpsEnabled,
                    onClick = onEnableGps,
                )

                EnableOptionActionRow(
                    title = "Location Permission",
                    subtitle = if (hasLocationPermission) "FINE / COARSE granted" else "Permission required for GPS",
                    actionLabel = if (hasLocationPermission) "Granted" else "Allow",
                    isPositive = hasLocationPermission,
                    onClick = onRequestLocationPermission,
                )

                EnableOptionActionRow(
                    title = "Background Location Permission",
                    subtitle = if (isBackgroundLocationGranted) "Background GPS active" else "Allow all the time in Android",
                    actionLabel = if (isBackgroundLocationGranted) "Granted" else "Allow",
                    isPositive = isBackgroundLocationGranted,
                    onClick = onRequestBackgroundPermission,
                )

                EnableOptionActionRow(
                    title = "Notification Permission",
                    subtitle = if (hasNotificationPermission) "Notifications allowed" else "Needed for background tracking",
                    actionLabel = if (hasNotificationPermission) "Allowed" else "Allow",
                    isPositive = hasNotificationPermission,
                    onClick = onRequestNotificationPermission,
                )

                EnableOptionSwitch(
                    title = "Real-Time Fused GPS Updates",
                    subtitle = "Continuous 5–10s location sync",
                    isChecked = isLocationUpdatesEnabled,
                    onCheckedChange = onToggleLocationUpdates,
                )
            }

            EnableOptionSwitch(
                title = "Boundary Exit Notifications",
                subtitle = "Alert when patient leaves Safe Zone",
                isChecked = isEmergencyNotificationEnabled,
                onCheckedChange = onToggleEmergencyNotification,
            )

            EnableOptionSwitch(
                title = "Emergency Contact Location Alerts",
                subtitle = "Share GPS with permitted emergency contacts",
                isChecked = isFamilyAlertEnabled,
                onCheckedChange = onToggleFamilyAlert,
            )
        }
    }
}

@Composable
private fun EnableOptionSwitch(
    title: String,
    subtitle: String,
    isChecked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Text(text = subtitle, fontSize = 11.sp, color = TextSecondary)
        }
        Switch(
            checked = isChecked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = PulseTeal,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0xFFCBD5E1),
            ),
        )
    }
}

@Composable
private fun EnableOptionActionRow(
    title: String,
    subtitle: String,
    actionLabel: String,
    isPositive: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Text(text = subtitle, fontSize = 11.sp, color = TextSecondary)
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (isPositive) Color(0xFFDCFCE7) else Color(0xFFE0F2FE),
            modifier = Modifier.clickable { onClick() },
        ) {
            Text(
                text = actionLabel,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isPositive) Color(0xFF16A34A) else PrimaryBlue,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun SafeZoneHistoryCard(
    events: List<SafeZoneEvent>,
    onOpenMaps: (String) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Boundary Event History",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )
                Text(
                    text = "${events.size} event(s)",
                    fontSize = 11.sp,
                    color = TextSecondary,
                )
            }

            if (events.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFF8FAFC),
                ) {
                    Text(
                        text = "No boundary transitions recorded yet.\nEnter and exit events appear here when Safe Zone alerts trigger.",
                        fontSize = 12.sp,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    events.take(10).forEach { event ->
                        val isExit = event.eventType.equals("EXIT", ignoreCase = true)
                        val formattedTime = SimpleDateFormat("dd MMM, h:mm a", Locale.ENGLISH).format(Date(event.timestamp))

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isExit) Color(0xFFFEF2F2) else Color(0xFFF0FDF4),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isExit) Color(0xFFFECACA) else Color(0xFFDCFCE7),
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isExit) Color(0xFFDC2626) else Color(0xFF16A34A),
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = if (isExit) "!" else "✓",
                                                color = Color.White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    Column {
                                        Text(
                                            text = if (isExit) "Moved Outside Safe Zone" else "Safe Return to Zone",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isExit) Color(0xFFDC2626) else Color(0xFF16A34A),
                                        )
                                        Text(
                                            text = if (isExit) {
                                                "${event.distanceMeters.toInt()}m outside boundary · $formattedTime"
                                            } else {
                                                "Inside safe zone · $formattedTime"
                                            },
                                            fontSize = 11.sp,
                                            color = TextSecondary,
                                        )
                                        if (event.address.isNotBlank() && event.address != "Not available") {
                                            Text(
                                                text = event.address,
                                                fontSize = 11.sp,
                                                color = TextSecondary,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }

                                if (event.mapsUrl.isNotBlank()) {
                                    TextButton(onClick = { onOpenMaps(event.mapsUrl) }) {
                                        Text(
                                            text = "Map ›",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PrimaryBlue,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
