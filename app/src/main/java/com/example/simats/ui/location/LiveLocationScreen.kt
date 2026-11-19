package com.example.simats.ui.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.net.Uri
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
import com.example.simats.ui.components.BarChartIcon
import com.example.simats.ui.components.BellIcon
import com.example.simats.ui.components.ClockHistoryIcon
import com.example.simats.ui.components.HomeIcon
import com.example.simats.ui.components.LocationPinIcon
import com.example.simats.ui.components.NavigationArrowIcon
import com.example.simats.ui.components.PhoneIcon
import com.example.simats.ui.components.ShieldCheckIcon
import com.example.simats.ui.components.TopBackBar
import com.example.simats.ui.components.UserCircleIcon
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
) {
    val uiState by viewModel.uiState.collectAsState()
    val data = uiState.locationData
    val context = LocalContext.current

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            (grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
        viewModel.onPermissionUpdated(granted)
    }

    LaunchedEffect(Unit) {
        viewModel.refreshAccountData()
        val hasPerm = LocationHelper.hasLocationPermission(context)
        viewModel.onPermissionUpdated(hasPerm)
        if (!hasPerm) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    // Continuous real-time GPS updates via Google FusedLocationProviderClient
    DisposableEffect(uiState.hasLocationPermission, uiState.isSharingEnabled) {
        if (!uiState.hasLocationPermission || !uiState.isSharingEnabled) {
            onDispose { }
        } else {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val gpsEnabled = try {
                lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true ||
                    lm?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true
            } catch (_: Exception) {
                true
            }

            if (!gpsEnabled) {
                viewModel.onGpsUnavailable("Location unavailable · Please turn on GPS / Location services on your phone.")
                onDispose { }
            } else {
                viewModel.setLocating(true)
                val fusedClient = LocationServices.getFusedLocationProviderClient(context)
                val cancelToken = CancellationTokenSource()

                // Request a fresh live fix immediately (never reuses stale cached locations)
                fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancelToken.token)
                    .addOnSuccessListener { freshLoc ->
                        if (freshLoc != null) {
                            viewModel.onLiveLocationReceived(context, freshLoc)
                        }
                    }
                    .addOnFailureListener { err ->
                        viewModel.onGpsUnavailable("Location unavailable (${err.message ?: "GPS error"})")
                    }

                val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5_000L)
                    .setMinUpdateIntervalMillis(2_500L)
                    .setMinUpdateDistanceMeters(3f)
                    .build()

                val callback = object : LocationCallback() {
                    override fun onLocationResult(result: LocationResult) {
                        val live = result.lastLocation ?: return
                        viewModel.onLiveLocationReceived(context, live)
                    }
                }

                try {
                    fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
                } catch (e: SecurityException) {
                    viewModel.onPermissionUpdated(false)
                } catch (e: Exception) {
                    viewModel.onGpsUnavailable("Location unavailable: ${e.message ?: "Unable to start GPS"}")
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
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
            } catch (_: Exception) {}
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
                .padding(bottom = 76.dp)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header Bar
            Column(modifier = Modifier.fillMaxWidth()) {
                TopBackBar(
                    onNavigateBack = onNavigateBack,
                    showBell = true,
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
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            // Real Interactive Map Card (OpenStreetMap via osmdroid + Live GPS Marker + Zoom Controls)
            RealInteractiveMapCard(
                latitude = data.latitude,
                longitude = data.longitude,
                markerTitle = data.userName.ifBlank { "Current Location" },
                statusText = data.updatedStatusText,
                isLocating = uiState.isLocating,
                hasPermission = uiState.hasLocationPermission,
                isSharingEnabled = uiState.isSharingEnabled,
                gpsError = uiState.gpsError,
                onRequestPermission = {
                    locationPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                        ),
                    )
                },
                onResumeSharing = {
                    if (!uiState.isSharingEnabled) viewModel.toggleLocationSharing()
                },
            )

            // Real Location Details White Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = data.locationStatus,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (data.isLocationAvailable) TextPrimary else Color(0xFFDC2626),
                            modifier = Modifier.weight(1f),
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        val badgeBg = when {
                            data.isLocationAvailable && uiState.isSharingEnabled -> Color(0xFFDCFCE7)
                            !uiState.hasLocationPermission -> Color(0xFFFEE2E2)
                            else -> Color(0xFFF1F5F9)
                        }
                        val badgeFg = when {
                            data.isLocationAvailable && uiState.isSharingEnabled -> PulseTeal
                            !uiState.hasLocationPermission -> Color(0xFFDC2626)
                            else -> TextSecondary
                        }

                        Surface(
                            shape = CircleShape,
                            color = badgeBg,
                        ) {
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
                            if (data.cityStatePostal.isNotBlank()) {
                                Text(
                                    text = data.cityStatePostal,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextPrimary,
                                )
                            }
                            if (data.country.isNotBlank()) {
                                Text(
                                    text = data.country,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = TextSecondary,
                                )
                            }
                            if (data.coordinatesText.isNotBlank()) {
                                Text(
                                    text = data.coordinatesText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = PrimaryBlue,
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Location unavailable",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextSecondary,
                        )
                    }

                    Text(
                        text = data.lastSyncText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                        color = TextSecondary,
                    )
                }
            }

            // Dynamic Sharing & Privacy Banner (Actual Saved Emergency Contacts + Privacy Toggle)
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
                                fontWeight = FontWeight.Normal,
                                color = TextSecondary,
                                lineHeight = 15.sp,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Switch(
                        checked = uiState.isSharingEnabled,
                        onCheckedChange = { viewModel.toggleLocationSharing() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PulseTeal,
                        ),
                    )
                }
            }

            // Secondary Button: Dynamic Real Call Button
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
                    PhoneIcon(
                        modifier = Modifier.size(18.dp),
                        color = PrimaryBlue,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = callTarget?.label ?: "Add Emergency Contact to Call",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue,
                    )
                }
            }

            // Primary Button: Get Directions (Opens Google Maps with Actual Coordinates)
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
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 2.dp,
                ),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    NavigationArrowIcon(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (lat != null && lng != null) "Get directions" else "Directions unavailable (no GPS)",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }

            // Map Disclaimer
            Text(
                text = data.mapDisclaimerText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            )
        }

        // Bottom Navigation Bar
        DashboardBottomNavBar(
            selectedTab = DashboardTab.HOME,
            onTabSelected = { tab ->
                viewModel.onTabSelected(tab)
                onBottomTabSelected(tab)
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun RealInteractiveMapCard(
    latitude: Double?,
    longitude: Double?,
    markerTitle: String,
    statusText: String,
    isLocating: Boolean,
    hasPermission: Boolean,
    isSharingEnabled: Boolean,
    gpsError: String?,
    onRequestPermission: () -> Unit,
    onResumeSharing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var markerRef by remember { mutableStateOf<Marker?>(null) }
    var hasCenteredOnce by remember { mutableStateOf(false) }

    // Configure osmdroid user agent & tile cache directory cleanly
    LaunchedEffect(Unit) {
        val cfg = Configuration.getInstance()
        cfg.userAgentValue = context.packageName
        val cacheBase = File(context.cacheDir, "osmdroid")
        cacheBase.mkdirs()
        cfg.osmdroidBasePath = cacheBase
        cfg.osmdroidTileCache = File(cacheBase, "tiles").apply { mkdirs() }
    }

    // Properly pause/resume osmdroid MapView with composition lifecycle
    DisposableEffect(mapViewRef) {
        val mv = mapViewRef
        mv?.onResume()
        onDispose {
            mv?.onPause()
        }
    }

    // Update map marker whenever actual live GPS coordinates change
    LaunchedEffect(latitude, longitude, mapViewRef) {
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

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(260.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFFE8F1F5)),
    ) {
        if (latitude != null && longitude != null && isSharingEnabled && hasPermission) {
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
                        // Allow smooth pan/zoom inside vertically scrollable screen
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

            // Interactive Zoom In / Zoom Out / Re-Center Overlay Controls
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
            // Honest Waiting / Unavailable / Permission Required State (Zero Fake Map Markers)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFEAF2F8))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (isLocating && hasPermission && isSharingEnabled) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(32.dp),
                        color = PrimaryBlue,
                        strokeWidth = 3.dp,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Acquiring live GPS location...",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "Make sure GPS is turned on for an accurate fix.",
                        fontSize = 12.sp,
                        color = TextSecondary,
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
                                color = if (!hasPermission) Color(0xFFDC2626) else PrimaryBlue,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = when {
                            !hasPermission -> "Location permission required"
                            !isSharingEnabled -> "Location sharing paused"
                            else -> "Location unavailable"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = gpsError ?: if (!isSharingEnabled) {
                            "Turn on location sharing to view your live GPS position on the map."
                        } else {
                            "Grant GPS location access to show your real-time position."
                        },
                        fontSize = 12.sp,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 16.sp,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (!hasPermission) {
                        Button(
                            onClick = onRequestPermission,
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        ) {
                            Text(text = "Allow Location", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    } else if (!isSharingEnabled) {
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

        // Bottom-Left Live Status & Accuracy Pill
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
                color = if (latitude != null && longitude != null) PulseTeal else Color(0xFFDC2626),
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

@Composable
private fun DashboardBottomNavBar(
    selectedTab: DashboardTab,
    onTabSelected: (DashboardTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.White,
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavBarItem(
                title = "Home",
                icon = { HomeIcon(modifier = Modifier.size(20.dp), color = if (selectedTab == DashboardTab.HOME) PrimaryBlue else TextSecondary) },
                isSelected = selectedTab == DashboardTab.HOME,
            ) { onTabSelected(DashboardTab.HOME) }

            NavBarItem(
                title = "History",
                icon = { ClockHistoryIcon(modifier = Modifier.size(20.dp), color = if (selectedTab == DashboardTab.HISTORY) PrimaryBlue else TextSecondary) },
                isSelected = selectedTab == DashboardTab.HISTORY,
            ) { onTabSelected(DashboardTab.HISTORY) }

            NavBarItem(
                title = "Reports",
                icon = { BarChartIcon(modifier = Modifier.size(20.dp), color = if (selectedTab == DashboardTab.REPORTS) PrimaryBlue else TextSecondary) },
                isSelected = selectedTab == DashboardTab.REPORTS,
            ) { onTabSelected(DashboardTab.REPORTS) }

            NavBarItem(
                title = "Alerts",
                icon = { BellIcon(modifier = Modifier.size(20.dp), color = if (selectedTab == DashboardTab.ALERTS) PrimaryBlue else TextSecondary) },
                isSelected = selectedTab == DashboardTab.ALERTS,
            ) { onTabSelected(DashboardTab.ALERTS) }

            NavBarItem(
                title = "Profile",
                icon = { UserCircleIcon(modifier = Modifier.size(20.dp), color = if (selectedTab == DashboardTab.PROFILE) PrimaryBlue else TextSecondary) },
                isSelected = selectedTab == DashboardTab.PROFILE,
            ) { onTabSelected(DashboardTab.PROFILE) }
        }
    }
}

@Composable
private fun NavBarItem(
    title: String,
    icon: @Composable () -> Unit,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(CircleShape)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        icon()
        Text(
            text = title,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = if (isSelected) PrimaryBlue else TextSecondary,
        )
    }
}

@Preview(showBackground = true)
@Composable
fun LiveLocationScreenPreview() {
    FallTheme {
        LiveLocationScreen()
    }
}
