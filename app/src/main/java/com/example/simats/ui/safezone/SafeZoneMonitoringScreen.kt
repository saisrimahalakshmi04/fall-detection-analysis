package com.example.simats.ui.safezone

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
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
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.simats.data.repository.LocationHelper
import com.example.simats.data.safezone.DetailedPlaceInfo
import com.example.simats.data.safezone.LocationSearchResult
import com.example.simats.data.safezone.SafeZoneEvent
import com.example.simats.data.safezone.SafeZoneStatus
import com.example.simats.ui.components.LocationPinIcon
import com.example.simats.ui.components.NavigationArrowIcon
import com.example.simats.ui.components.ShieldCheckIcon
import com.example.simats.ui.components.SirenAlertIcon
import com.example.simats.ui.components.TopBackBar
import com.example.simats.ui.theme.BackgroundEnd
import com.example.simats.ui.theme.BackgroundMiddle
import com.example.simats.ui.theme.BackgroundStart
import com.example.simats.ui.theme.PrimaryBlue
import com.example.simats.ui.theme.PulseTeal
import com.example.simats.ui.theme.TextPrimary
import com.example.simats.ui.theme.TextSecondary
import com.example.simats.ui.theme.TextTeal
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.Circle
import com.google.android.gms.maps.model.CircleOptions
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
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

    val enableGoogleMaps by viewModel.enableGoogleMaps.collectAsState()
    val mapType by viewModel.mapType.collectAsState()
    val mapLoadStatus by viewModel.mapLoadStatus.collectAsState()
    val mapLoadError by viewModel.mapLoadError.collectAsState()
    val retryMapCount by viewModel.retryMapCount.collectAsState()

    val apiDiagnosticMsg by viewModel.apiDiagnosticMessage.collectAsState()
    val isTestingApi by viewModel.isTestingApi.collectAsState()

    val isSaving by viewModel.isSaving.collectAsState()
    val message by viewModel.message.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    var showManualCoordDialog by remember { mutableStateOf(false) }
    var showApiHelpDialog by remember { mutableStateOf(false) }
    var manualLatInput by remember { mutableStateOf("") }
    var manualLngInput by remember { mutableStateOf("") }

    val playServicesCode = remember {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
    }
    val isPlayServicesAvailable = playServicesCode == ConnectionResult.SUCCESS

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            (grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
        viewModel.checkDeviceServices(context)
        if (granted) {
            viewModel.useCurrentLocation(context)
        }
    }

    val backgroundPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        viewModel.checkDeviceServices(context)
    }

    LaunchedEffect(Unit) {
        viewModel.refresh(context)
        if (!LocationHelper.hasLocationPermission(context)) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    // Active live GPS updates to maintain accurate position
    DisposableEffect(dashboardState.hasLocationPermission, dashboardState.isLocationUpdatesEnabled) {
        if (!LocationHelper.hasLocationPermission(context) || !dashboardState.isLocationUpdatesEnabled) {
            onDispose {}
        } else {
            val fusedClient = LocationServices.getFusedLocationProviderClient(context)
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5_000L)
                .setMinUpdateIntervalMillis(2_500L)
                .setMinUpdateDistanceMeters(3f)
                .build()

            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val loc = result.lastLocation ?: return
                    val safeRepo = com.example.simats.data.safezone.SafeZoneRepository()
                    safeRepo.onLocationUpdated(context, loc.latitude, loc.longitude, loc.accuracy)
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        BackgroundStart,
                        BackgroundMiddle,
                        BackgroundEnd,
                    ),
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
            // Header Bar
            Column(modifier = Modifier.fillMaxWidth()) {
                TopBackBar(
                    onNavigateBack = onNavigateBack,
                    showBell = false,
                )

                Text(
                    text = "GEOFENCING & SAFETY",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextTeal,
                    letterSpacing = 0.5.sp,
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "Safe Zone Monitoring",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )

                Text(
                    text = "Google Maps SDK · Real GPS · Boundary alerts",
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

            // System Readiness Notice (If GPS is off or permission missing)
            if (!dashboardState.hasLocationPermission) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFFFBEB),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFDE68A)),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Location Permission Required",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF92400E),
                            )
                            Text(
                                text = "Allow location access to enable live GPS tracking.",
                                fontSize = 11.sp,
                                color = Color(0xFFB45309),
                            )
                        }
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
                        ) {
                            Text("Enable", fontSize = 12.sp, color = Color.White)
                        }
                    }
                }
            } else if (!dashboardState.isGpsEnabled) {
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
                                text = "Turn on device location in Android settings for accurate GPS.",
                                fontSize = 11.sp,
                                color = Color(0xFF991B1B),
                            )
                        }
                        Button(
                            onClick = { viewModel.openGpsSettings(context) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text("Turn On", fontSize = 12.sp, color = Color.White)
                        }
                    }
                }
            }

            // Real-Time Status Hero Dashboard Card
            SafeZoneStatusDashboardCard(
                dashboardState = dashboardState,
                config = config,
                status = status,
                mapLoadStatus = mapLoadStatus,
                onToggleMonitoring = { enabled ->
                    viewModel.toggleMonitoring(context, enabled)
                },
                onOpenApiHelp = { showApiHelpDialog = true },
            )

            // Location Search Bar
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

            // Official Google Maps Card with full Lifecycle & Controls
            RealGoogleMapsContainer(
                isMapsEnabled = enableGoogleMaps,
                isPlayServicesAvailable = isPlayServicesAvailable,
                mapType = mapType,
                mapLoadStatus = mapLoadStatus,
                retryCount = retryMapCount,
                userLat = dashboardState.currentLatitude,
                userLng = dashboardState.currentLongitude,
                centerLat = editorLat ?: config?.latitude,
                centerLng = editorLng ?: config?.longitude,
                radiusMeters = editorRadius,
                zoneName = editorZoneName,
                isInside = status == SafeZoneStatus.SAFE,
                hasLocationPermission = dashboardState.hasLocationPermission,
                cameraMoveEvents = viewModel.cameraMoveEvents,
                onMapLoaded = { viewModel.onMapLoaded() },
                onMapLoadError = { viewModel.onMapLoadFailed(it) },
                onRetryMap = { viewModel.retryMap() },
                onMapTypeChanged = { viewModel.setMapType(it) },
                onMapClick = { latLng ->
                    viewModel.setCenterCoordinates(context, latLng.latitude, latLng.longitude)
                },
                onMarkerDragEnd = { latLng ->
                    viewModel.setCenterCoordinates(context, latLng.latitude, latLng.longitude)
                },
                onRecenterCurrentLocation = {
                    viewModel.useCurrentLocation(context)
                },
                onOpenCloudConsole = {
                    try {
                        val url = "https://console.cloud.google.com/apis/library/maps-android-backend.googleapis.com?project=fall-b2b64"
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    } catch (_: Exception) {}
                },
                onOpenApiHelp = { showApiHelpDialog = true },
            )

            // Exact Place Details Card
            ExactPlaceDetailsCard(
                placeInfo = editorPlace,
                title = "Selected Safe Zone Address",
            )

            // Safe Zone Setup & Customization Card
            SafeZoneSetupCard(
                zoneName = editorZoneName,
                onZoneNameChange = { viewModel.setZoneName(it) },
                radiusMeters = editorRadius,
                onRadiusSelected = { viewModel.setRadius(it) },
                centerLat = editorLat,
                centerLng = editorLng,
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

            // All Enable Options Section
            AllEnableOptionsCard(
                enableGoogleMaps = enableGoogleMaps,
                onToggleGoogleMaps = { viewModel.toggleGoogleMaps(it) },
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
                isEmergencyNotificationEnabled = dashboardState.isEmergencyNotificationEnabled,
                onToggleEmergencyNotification = { viewModel.toggleEmergencyNotifications(it) },
                isFamilyAlertEnabled = dashboardState.isFamilyAlertEnabled,
                onToggleFamilyAlert = { viewModel.toggleFamilyContactAlerts(it) },
                isLocationUpdatesEnabled = dashboardState.isLocationUpdatesEnabled,
                onToggleLocationUpdates = { viewModel.toggleLocationUpdates(it) },
            )

            // Entry & Exit History Timeline
            SafeZoneHistoryCard(
                events = events,
                onOpenMaps = { url ->
                    try {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        context.startActivity(intent)
                    } catch (_: Exception) {}
                },
            )

            Spacer(modifier = Modifier.height(16.dp))
        }

        // Manual Coordinates Dialog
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
                            text = "Enter exact latitude and longitude decimal values:",
                            fontSize = 12.sp,
                            color = TextSecondary,
                        )
                        Column {
                            Text(
                                text = "Latitude (e.g. 13.0827)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextSecondary,
                            )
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
                            Text(
                                text = "Longitude (e.g. 80.2707)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextSecondary,
                            )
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
                            if (lat != null && lng != null) {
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

        // Google Maps API Key & Cloud Console Guidance Dialog
        if (showApiHelpDialog) {
            AlertDialog(
                onDismissRequest = {
                    showApiHelpDialog = false
                    viewModel.clearApiDiagnostic()
                },
                title = {
                    Text(
                        text = "Google Maps API Configuration",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "To render real roads and satellite tiles, Google Cloud project requires 'Maps SDK for Android' to be enabled.",
                            fontSize = 12.sp,
                            color = TextSecondary,
                        )

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFF8FAFC),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Project ID: fall-b2b64", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                                Text("Package: com.example.simats", fontSize = 11.sp, color = TextSecondary)
                                Text("Debug SHA-1: FD:D7:D6:1F:93:4D:7C:A6:44:F4:A9:D3:0E:FE:EE:84:2B:B6:E7:55", fontSize = 10.sp, color = TextSecondary)
                            }
                        }

                        // Copy Button
                        Button(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("Google Maps Config", "Package: com.example.simats\nSHA-1: FD:D7:D6:1F:93:4D:7C:A6:44:F4:A9:D3:0E:FE:EE:84:2B:B6:E7:55")
                                cm.setPrimaryClip(clip)
                                Toast.makeText(context, "Copied Package Name & SHA-1 to clipboard!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Copy Package & SHA-1", fontSize = 12.sp, color = TextPrimary)
                        }

                        // Open Cloud Console
                        Button(
                            onClick = {
                                val url = "https://console.cloud.google.com/apis/library/maps-android-backend.googleapis.com?project=fall-b2b64"
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Enable Maps SDK in Google Cloud", fontSize = 12.sp, color = Color.White)
                        }

                        // Live probe test
                        Button(
                            onClick = {
                                viewModel.testGoogleMapsApi(context, "AIzaSyAnDOMqYz8YhCtTSy8-6GxeIZu94vv4jyk")
                            },
                            enabled = !isTestingApi,
                            colors = ButtonDefaults.buttonColors(containerColor = PulseTeal),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (isTestingApi) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text("Test API Key Live Status", fontSize = 12.sp, color = Color.White)
                        }

                        if (!apiDiagnosticMsg.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (apiDiagnosticMsg?.contains("active", ignoreCase = true) == true) Color(0xFFDCFCE7) else Color(0xFFFEE2E2),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = apiDiagnosticMsg ?: "",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (apiDiagnosticMsg?.contains("active", ignoreCase = true) == true) Color(0xFF16A34A) else Color(0xFFDC2626),
                                    modifier = Modifier.padding(8.dp),
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        showApiHelpDialog = false
                        viewModel.clearApiDiagnostic()
                    }) {
                        Text("Close", color = PrimaryBlue, fontWeight = FontWeight.Bold)
                    }
                },
            )
        }
    }
}

@Composable
fun rememberMapViewWithLifecycle(): MapView {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val mapView = remember {
        MapView(context).apply {
            id = View.generateViewId()
            onCreate(Bundle())
        }
    }

    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> {}
            }
        }
        lifecycle.addObserver(observer)

        // If activity/fragment is already started or resumed, invoke immediately!
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            mapView.onStart()
        }
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            mapView.onResume()
        }

        onDispose {
            lifecycle.removeObserver(observer)
        }
    }

    return mapView
}

@SuppressLint("MissingPermission")
@Composable
private fun RealGoogleMapsContainer(
    isMapsEnabled: Boolean,
    isPlayServicesAvailable: Boolean,
    mapType: Int,
    mapLoadStatus: String,
    retryCount: Int,
    userLat: Double?,
    userLng: Double?,
    centerLat: Double?,
    centerLng: Double?,
    radiusMeters: Float,
    zoneName: String,
    isInside: Boolean,
    hasLocationPermission: Boolean,
    cameraMoveEvents: kotlinx.coroutines.flow.SharedFlow<MapMoveEvent>,
    onMapLoaded: () -> Unit,
    onMapLoadError: (String) -> Unit,
    onRetryMap: () -> Unit,
    onMapTypeChanged: (Int) -> Unit,
    onMapClick: (LatLng) -> Unit,
    onMarkerDragEnd: (LatLng) -> Unit,
    onRecenterCurrentLocation: () -> Unit,
    onOpenCloudConsole: () -> Unit,
    onOpenApiHelp: () -> Unit,
) {
    val context = LocalContext.current
    val mapView = rememberMapViewWithLifecycle()
    var googleMapRef by remember { mutableStateOf<GoogleMap?>(null) }
    var centerMarkerRef by remember { mutableStateOf<Marker?>(null) }
    var circleOverlayRef by remember { mutableStateOf<Circle?>(null) }
    var isMapLoaded by remember { mutableStateOf(false) }
    var mapLoadTimeoutTriggered by remember { mutableStateOf(false) }

    // Map Load Timeout Watchdog (8 seconds timeout to detect rejected tiles)
    LaunchedEffect(googleMapRef, retryCount) {
        isMapLoaded = false
        mapLoadTimeoutTriggered = false
        delay(8_000L)
        if (!isMapLoaded) {
            mapLoadTimeoutTriggered = true
            onMapLoadError("Tiles rejected: Google Cloud Maps SDK for Android is not activated.")
        }
    }

    // Camera Navigation Event Listener
    LaunchedEffect(googleMapRef) {
        val map = googleMapRef ?: return@LaunchedEffect
        cameraMoveEvents.collectLatest { event ->
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(event.latitude, event.longitude), event.zoom))
        }
    }

    // Map Type Listener
    LaunchedEffect(mapType, googleMapRef) {
        googleMapRef?.mapType = mapType
    }

    // Circle & Marker Updater
    LaunchedEffect(centerLat, centerLng, radiusMeters, isInside, googleMapRef) {
        val map = googleMapRef ?: return@LaunchedEffect
        if (centerLat != null && centerLng != null) {
            val centerLatLng = LatLng(centerLat, centerLng)

            val centerMarker = centerMarkerRef ?: map.addMarker(
                MarkerOptions()
                    .position(centerLatLng)
                    .title(zoneName.ifBlank { "Safe Zone Center" })
                    .snippet(String.format(Locale.US, "Radius: %.0f m (Drag to move)", radiusMeters))
                    .draggable(true)
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)),
            ).also { centerMarkerRef = it }

            centerMarker?.position = centerLatLng
            centerMarker?.snippet = String.format(Locale.US, "Radius: %.0f m (Drag to move)", radiusMeters)

            val circle = circleOverlayRef ?: map.addCircle(
                CircleOptions()
                    .center(centerLatLng)
                    .radius(radiusMeters.toDouble())
                    .fillColor(if (isInside) 0x3310B981 else 0x33EF4444)
                    .strokeColor(if (isInside) 0xFF10B981.toInt() else 0xFFEF4444.toInt())
                    .strokeWidth(6f),
            ).also { circleOverlayRef = it }

            circle?.center = centerLatLng
            circle?.radius = radiusMeters.toDouble()
            circle?.fillColor = if (isInside) 0x3310B981 else 0x33EF4444
            circle?.strokeColor = if (isInside) 0xFF10B981.toInt() else 0xFFEF4444.toInt()
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Map Type Controls Bar (Requirement 6: Normal, Satellite, Hybrid, Terrain)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val types = listOf(
                "Normal" to GoogleMap.MAP_TYPE_NORMAL,
                "Satellite" to GoogleMap.MAP_TYPE_SATELLITE,
                "Hybrid" to GoogleMap.MAP_TYPE_HYBRID,
                "Terrain" to GoogleMap.MAP_TYPE_TERRAIN,
            )
            types.forEach { (name, type) ->
                val isSelected = (mapType == type)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) PrimaryBlue else Color(0xFFF1F5F9),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) PrimaryBlue else Color(0xFFCBD5E1)),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onMapTypeChanged(type) },
                ) {
                    Text(
                        text = name,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) Color.White else TextPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 5.dp),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(310.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFFE2E8F0)),
        ) {
            if (!isMapsEnabled) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFF1F5F9)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Google Maps rendering is paused.\nToggle 'Enable Google Maps' below to resume.",
                        fontSize = 12.sp,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            } else if (!isPlayServicesAvailable) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFFFFBEB))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Google Play Services is required for Google Maps.\nPlease update Google Play Services.",
                        fontSize = 12.sp,
                        color = Color(0xFF92400E),
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                AndroidView(
                    factory = {
                        mapView.apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            getMapAsync { map ->
                                googleMapRef = map
                                map.mapType = mapType
                                map.isBuildingsEnabled = true
                                map.isIndoorEnabled = true
                                map.uiSettings.isZoomControlsEnabled = false
                                map.uiSettings.isCompassEnabled = true
                                map.uiSettings.isMyLocationButtonEnabled = false
                                map.uiSettings.isScrollGesturesEnabled = true
                                map.uiSettings.isZoomGesturesEnabled = true
                                map.uiSettings.isTiltGesturesEnabled = true
                                map.uiSettings.isRotateGesturesEnabled = true

                                if (hasLocationPermission) {
                                    try {
                                        map.isMyLocationEnabled = true
                                    } catch (_: SecurityException) {}
                                }

                                map.setOnMapLoadedCallback {
                                    isMapLoaded = true
                                    mapLoadTimeoutTriggered = false
                                    onMapLoaded()
                                }

                                map.setOnMapClickListener { clickedLatLng ->
                                    onMapClick(clickedLatLng)
                                }

                                map.setOnMarkerDragListener(object : GoogleMap.OnMarkerDragListener {
                                    override fun onMarkerDragStart(marker: Marker) {}
                                    override fun onMarkerDrag(marker: Marker) {
                                        circleOverlayRef?.center = marker.position
                                    }
                                    override fun onMarkerDragEnd(marker: Marker) {
                                        onMarkerDragEnd(marker.position)
                                    }
                                })

                                val targetLat = centerLat ?: userLat ?: 13.0827
                                val targetLng = centerLng ?: userLng ?: 80.2707
                                map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(targetLat, targetLng), 16.0f))
                            }

                            setOnTouchListener { v, event ->
                                when (event.actionMasked) {
                                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                                        v.parent?.requestDisallowInterceptTouchEvent(true)
                                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                                        v.parent?.requestDisallowInterceptTouchEvent(false)
                                }
                                false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                // Top Badge: Status & Instructions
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
                            text = "Tap map or drag marker to set center",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                        )
                    }
                }

                // Top-Right Floating Controls (Zoom In, Zoom Out, Current Location)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Zoom In
                    Surface(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable { googleMapRef?.animateCamera(CameraUpdateFactory.zoomIn()) },
                        shape = CircleShape,
                        color = Color.White,
                        shadowElevation = 3.dp,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("+", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        }
                    }

                    // Zoom Out
                    Surface(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable { googleMapRef?.animateCamera(CameraUpdateFactory.zoomOut()) },
                        shape = CircleShape,
                        color = Color.White,
                        shadowElevation = 3.dp,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("−", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        }
                    }

                    // Re-center on Current GPS Location
                    Surface(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .clickable { onRecenterCurrentLocation() },
                        shape = CircleShape,
                        color = Color.White,
                        shadowElevation = 4.dp,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            NavigationArrowIcon(modifier = Modifier.size(18.dp), color = PrimaryBlue)
                        }
                    }
                }

                // If Tiles Rejected (Blank Beige Screen / Google Cloud API disabled watchdog)
                if (mapLoadTimeoutTriggered && !isMapLoaded) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.96f),
                        shadowElevation = 6.dp,
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFFFCA5A5)),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "⚠️ Google Maps Tiles Not Loading",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFDC2626),
                            )
                            Text(
                                text = "The map canvas initialized, but tile requests were rejected because 'Maps SDK for Android' is not activated on Google Cloud project (fall-b2b64).",
                                fontSize = 11.sp,
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = onOpenCloudConsole,
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Activate in Cloud", fontSize = 11.sp, color = Color.White)
                                }
                                Button(
                                    onClick = onOpenApiHelp,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9)),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("View Key & SHA-1", fontSize = 11.sp, color = TextPrimary)
                                }
                            }
                            TextButton(onClick = onRetryMap) {
                                Text("Retry Map", fontSize = 12.sp, color = PulseTeal, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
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
                                text = "Search place, street, area, city or PIN...",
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

        // Suggestions Dropdown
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
    dashboardState: com.example.simats.data.safezone.SafeZoneDashboardState,
    config: com.example.simats.data.safezone.SafeZoneConfig?,
    status: SafeZoneStatus,
    mapLoadStatus: String,
    onToggleMonitoring: (Boolean) -> Unit,
    onOpenApiHelp: () -> Unit,
) {
    val isEnabled = config?.isEnabled == true
    val isOutside = status == SafeZoneStatus.OUTSIDE_SAFE_ZONE
    val isSafe = status == SafeZoneStatus.SAFE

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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header Row: Status badge & Toggle switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Status Pill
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

                // Monitoring ON/OFF toggle switch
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

            // Headline description
            Column {
                Text(
                    text = when (status) {
                        SafeZoneStatus.SAFE -> "Protected inside ${config?.name ?: "Safe Zone"}"
                        SafeZoneStatus.OUTSIDE_SAFE_ZONE -> "⚠️ Warning! You have moved outside your Safe Zone"
                        SafeZoneStatus.DISABLED -> "Safe Zone monitoring is currently paused"
                        SafeZoneStatus.UNCONFIGURED -> "Set up your Safe Zone to enable boundary alerts"
                    },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isOutside) Color(0xFFDC2626) else TextPrimary,
                )

                if (dashboardState.currentAddress.isNotBlank()) {
                    Text(
                        text = "Current: ${dashboardState.currentAddress}",
                        fontSize = 12.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }

            // System Status Badges Row (Requirement 9)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // GPS Status Chip
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    color = if (dashboardState.isGpsEnabled) Color(0xFFDCFCE7) else Color(0xFFFEE2E2),
                ) {
                    Text(
                        text = if (dashboardState.isGpsEnabled) "GPS: ENABLED" else "GPS: DISABLED",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (dashboardState.isGpsEnabled) Color(0xFF16A34A) else Color(0xFFDC2626),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }

                // Map Status Chip (Requirement 7: MAP: LOADING / MAP: CONNECTED / MAP: ERROR)
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenApiHelp() },
                    shape = RoundedCornerShape(8.dp),
                    color = when {
                        mapLoadStatus.contains("CONNECTED") -> Color(0xFFDCFCE7)
                        mapLoadStatus.contains("LOADING") -> Color(0xFFE0F2FE)
                        else -> Color(0xFFFEE2E2)
                    },
                ) {
                    Text(
                        text = mapLoadStatus,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            mapLoadStatus.contains("CONNECTED") -> Color(0xFF16A34A)
                            mapLoadStatus.contains("LOADING") -> PrimaryBlue
                            else -> Color(0xFFDC2626)
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }

                // Boundary Status Chip
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    color = if (isOutside) Color(0xFFFEE2E2) else Color(0xFFDCFCE7),
                ) {
                    Text(
                        text = if (isOutside) "OUTSIDE" else "SAFE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isOutside) Color(0xFFDC2626) else Color(0xFF16A34A),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            }

            // Distance Metrics Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Distance from Center
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Distance from Center",
                            fontSize = 10.sp,
                            color = TextSecondary,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = if (config?.isConfigured == true) {
                                "${dashboardState.distanceFromCenterMeters.toInt()} m"
                            } else {
                                "--"
                            },
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                    }
                }

                // Boundary Clearance
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = if (isOutside) "Outside Boundary" else "Inside Boundary",
                            fontSize = 10.sp,
                            color = if (isOutside) Color(0xFFDC2626) else TextSecondary,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = if (config?.isConfigured == true) {
                                "${dashboardState.distanceFromBoundaryMeters.toInt()} m"
                            } else {
                                "--"
                            },
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isOutside) Color(0xFFDC2626) else PulseTeal,
                        )
                    }
                }
            }

            // Footer: Real GPS coordinates & timestamp
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val coordsText = if (dashboardState.currentLatitude != null && dashboardState.currentLongitude != null) {
                    String.format(Locale.US, "GPS: %.5f, %.5f", dashboardState.currentLatitude, dashboardState.currentLongitude)
                } else {
                    "Acquiring GPS fix..."
                }

                val timeFormatted = if (dashboardState.lastUpdateEpochMillis > 0) {
                    SimpleDateFormat("h:mm:ss a", Locale.ENGLISH).format(Date(dashboardState.lastUpdateEpochMillis))
                } else {
                    "Just now"
                }

                Text(
                    text = coordsText,
                    fontSize = 11.sp,
                    color = TextSecondary,
                )
                Text(
                    text = "Updated $timeFormatted",
                    fontSize = 11.sp,
                    color = TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun ExactPlaceDetailsCard(
    placeInfo: DetailedPlaceInfo,
    title: String,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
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
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFFF1F5F9),
                ) {
                    Text(
                        text = "Reverse Geocoded",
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

            Spacer(modifier = Modifier.height(4.dp))

            // Detailed Breakdown Grid (Requirement 3)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PlaceDetailRow(label = "Place Name", value = placeInfo.placeName)
                PlaceDetailRow(label = "Building No", value = placeInfo.buildingNumber)
                PlaceDetailRow(label = "Street", value = placeInfo.street)
                PlaceDetailRow(label = "Area / Locality", value = placeInfo.area)
                PlaceDetailRow(label = "City", value = placeInfo.city)
                PlaceDetailRow(label = "District", value = placeInfo.district)
                PlaceDetailRow(label = "State", value = placeInfo.state)
                PlaceDetailRow(label = "Country", value = placeInfo.country)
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
        Text(
            text = label,
            fontSize = 11.sp,
            color = TextSecondary,
            fontWeight = FontWeight.Medium,
        )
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

            // Safe Zone Name
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Safe Zone Name",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondary,
                )
                BasicTextField(
                    value = zoneName,
                    onValueChange = onZoneNameChange,
                    textStyle = TextStyle(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF8FAFC), RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }

            // Radius Selection (Requirement 6: 100m, 250m, 500m, 1000m)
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

            // Center Actions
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
                        text = "Current GPS Position",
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

            // Save / Activate Button (Requirement 8)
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
    enableGoogleMaps: Boolean,
    onToggleGoogleMaps: (Boolean) -> Unit,
    isGpsEnabled: Boolean,
    onEnableGps: () -> Unit,
    isMonitoringEnabled: Boolean,
    onToggleMonitoring: (Boolean) -> Unit,
    hasLocationPermission: Boolean,
    onRequestLocationPermission: () -> Unit,
    isBackgroundLocationGranted: Boolean,
    onRequestBackgroundPermission: () -> Unit,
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

            // 1. Enable Google Maps
            EnableOptionSwitch(
                title = "Enable Google Maps",
                subtitle = "Google Maps SDK live rendering",
                isChecked = enableGoogleMaps,
                onCheckedChange = onToggleGoogleMaps,
            )

            // 2. Enable GPS / Location Services
            EnableOptionActionRow(
                title = "Enable GPS / Location Services",
                subtitle = if (isGpsEnabled) "Hardware GPS is active" else "Device GPS is currently off",
                actionLabel = if (isGpsEnabled) "✓ Active" else "Turn On",
                isPositive = isGpsEnabled,
                onClick = onEnableGps,
            )

            // 3. Enable Safe Zone Monitoring
            EnableOptionSwitch(
                title = "Enable Safe Zone Monitoring",
                subtitle = "Continuous boundary geofencing",
                isChecked = isMonitoringEnabled,
                onCheckedChange = onToggleMonitoring,
            )

            // 4. Enable Location Permission
            EnableOptionActionRow(
                title = "Enable Location Permission",
                subtitle = if (hasLocationPermission) "FINE and COARSE granted" else "Permission required for GPS",
                actionLabel = if (hasLocationPermission) "✓ Granted" else "Grant",
                isPositive = hasLocationPermission,
                onClick = onRequestLocationPermission,
            )

            // 5. Enable Background Location Monitoring
            EnableOptionActionRow(
                title = "Background Location Permission",
                subtitle = if (isBackgroundLocationGranted) "Background tracking enabled" else "Allow in Android Settings",
                actionLabel = if (isBackgroundLocationGranted) "✓ Granted" else "Request",
                isPositive = isBackgroundLocationGranted,
                onClick = onRequestBackgroundPermission,
            )

            // 6. Enable Emergency Notifications
            EnableOptionSwitch(
                title = "Enable Emergency Notifications",
                subtitle = "Warning alerts when exiting zone",
                isChecked = isEmergencyNotificationEnabled,
                onCheckedChange = onToggleEmergencyNotification,
            )

            // 7. Enable Family Contact Alerts
            EnableOptionSwitch(
                title = "Enable Family Contact Alerts",
                subtitle = "Dispatch GPS location to emergency contacts",
                isChecked = isFamilyAlertEnabled,
                onCheckedChange = onToggleFamilyAlert,
            )

            // 8. Enable Location Updates
            EnableOptionSwitch(
                title = "Enable Location Updates",
                subtitle = "Continuous FusedLocation tracking",
                isChecked = isLocationUpdatesEnabled,
                onCheckedChange = onToggleLocationUpdates,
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
                        text = "No boundary transitions recorded yet.\nAlerts will appear here when you enter or leave your safe zone.",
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
