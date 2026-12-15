package com.example.simats.ui.monitoring

import android.Manifest
import android.content.pm.PackageManager
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.style.TextOverflow
import com.example.simats.ui.components.ClinicalBottomNavBar
import com.example.simats.ui.theme.CardBorder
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.simats.data.repository.CctvCamera
import com.example.simats.data.repository.CctvRepository
import com.example.simats.data.repository.EmergencyRepository
import com.example.simats.data.repository.FallEvidenceManager
import com.example.simats.data.repository.RollingFallVideoController
import com.example.simats.ui.components.AiFocusFrameIcon
import com.example.simats.ui.components.AiSparkleIcon
import com.example.simats.ui.components.BarChartIcon
import com.example.simats.ui.components.BellIcon
import com.example.simats.ui.components.ClockHistoryIcon
import com.example.simats.ui.components.HomeIcon
import com.example.simats.ui.components.TopBackBar
import com.example.simats.ui.components.UserCircleIcon
import com.example.simats.ui.components.VideoCameraIcon
import com.example.simats.ui.components.WifiSignalIcon
import com.example.simats.ui.dashboard.DashboardTab
import com.example.simats.ui.theme.BackgroundEnd
import com.example.simats.ui.theme.BackgroundMiddle
import com.example.simats.ui.theme.BackgroundStart
import com.example.simats.ui.theme.OrbitLineColor
import com.example.simats.ui.theme.PrimaryBlue
import com.example.simats.ui.theme.PulseTeal
import com.example.simats.ui.theme.TagBackground
import com.example.simats.ui.theme.TextPrimary
import com.example.simats.ui.theme.TextSecondary
import com.example.simats.ui.theme.TextTeal
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Real-Time Fall Detection & Live Monitoring Screen
 * Supports BOTH:
 * 1. Real CCTV / IP Cameras (RTSP Streams, TP-Link Tapo, Python YOLOv8 Service)
 * 2. Mobile Phone Camera (CameraX, Front/Back lens flip, ML Kit On-Device Pose Tracking)
 */
@Composable
fun LiveMonitoringScreen(
    viewModel: LiveMonitoringViewModel = remember { LiveMonitoringViewModel() },
    onNavigateBack: () -> Unit = {},
    onNavigateAiAnalysis: () -> Unit = {},
    onNavigateDetectionResult: () -> Unit = onNavigateAiAnalysis,
    onNavigateEmergencyAlert: () -> Unit = onNavigateDetectionResult,
    onBottomTabSelected: (DashboardTab) -> Unit = { if (it == DashboardTab.HOME) onNavigateBack() },
    isCaregiverMode: Boolean = false,
    showBottomBar: Boolean = true,
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val actualPersonName = remember { EmergencyRepository.resolveActualPersonName() }

    fun safeLiveTimestamp(): String {
        return try {
            val pattern = "dd MMM · HH:mm:ss".replace("j", "h").replace("J", "H")
            SimpleDateFormat(pattern, Locale.ENGLISH).format(Date()).uppercase(Locale.ENGLISH)
        } catch (_: Exception) {
            "LIVE"
        }
    }

    var liveTimestamp by remember {
        mutableStateOf(safeLiveTimestamp())
    }

    // Permission launcher for mobile camera
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onCameraPermissionResult(granted)
    }

    // Check camera permission & keep live clock ticking
    LaunchedEffect(isCaregiverMode) {
        if (isCaregiverMode) {
            viewModel.forceCctvOnlyMode()
        } else {
            val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            viewModel.syncCameraPermission(hasPerm)
            viewModel.loadCctvCameras()
        }
        while (true) {
            liveTimestamp = safeLiveTimestamp()
            delay(1000L)
        }
    }

    // PreviewView for CameraX mobile feed
    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    // Clean lifecycle binding for CameraX & ML Kit Vision Analyzer (Pose + Object Detection + Video Buffer)
    // Runs when Phone Camera is selected and active; unbinds completely when switching lenses or pausing
    DisposableEffect(
        isCaregiverMode,
        uiState.selectedCameraSource,
        uiState.isPhoneCameraActive,
        uiState.hasCameraPermission,
        uiState.isFrontCamera,
        lifecycleOwner,
    ) {
        if (isCaregiverMode ||
            uiState.selectedCameraSource != MonitoringCameraSource.PHONE ||
            !uiState.isPhoneCameraActive ||
            !uiState.hasCameraPermission
        ) {
            onDispose { }
        } else {
            val analysisExecutor = Executors.newSingleThreadExecutor()
            val mainExecutor = ContextCompat.getMainExecutor(context)
            var cameraProvider: ProcessCameraProvider? = null
            var rollingVideoController: RollingFallVideoController? = null
            val isFront = uiState.isFrontCamera

            val poseAnalyzer = PoseMovementAnalyzer(
                context = context.applicationContext,
                isFrontCameraProvider = { isFront },
                onResult = { result ->
                    mainExecutor.execute {
                        val recordedVideo = if (result.isFallConfirmed) {
                            rollingVideoController?.copyValidatedPreRollForIncident(
                                result.incidentId ?: FallEvidenceManager.generateIncidentId(),
                            )
                        } else {
                            null
                        }
                        viewModel.onPhonePoseResult(
                            result = result,
                            context = context,
                            onFallTriggered = onNavigateDetectionResult,
                            capturedVideoPath = recordedVideo?.absolutePath,
                        )
                    }
                },
            )

            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            cameraProviderFuture.addListener(
                {
                    try {
                        val provider = cameraProviderFuture.get()
                        cameraProvider = provider
                        provider.unbindAll()

                        val selector = if (isFront) {
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        } else {
                            CameraSelector.DEFAULT_BACK_CAMERA
                        }

                        val previewUseCase = Preview.Builder()
                            .build()
                            .also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }

                        val analysisUseCase = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .also {
                                it.setAnalyzer(analysisExecutor, poseAnalyzer)
                            }

                        val recorder = androidx.camera.video.Recorder.Builder()
                            .setQualitySelector(
                                androidx.camera.video.QualitySelector.from(
                                    androidx.camera.video.Quality.SD,
                                    androidx.camera.video.FallbackStrategy.lowerQualityOrHigherThan(androidx.camera.video.Quality.SD),
                                ),
                            )
                            .build()
                        val videoUseCase = androidx.camera.video.VideoCapture.withOutput(recorder)

                        try {
                            provider.bindToLifecycle(
                                lifecycleOwner,
                                selector,
                                previewUseCase,
                                analysisUseCase,
                                videoUseCase,
                            )
                            rollingVideoController = RollingFallVideoController(
                                context = context.applicationContext,
                                videoCapture = videoUseCase,
                                scope = coroutineScope,
                            ).also { it.startRollingBuffer() }
                        } catch (_: Exception) {
                            provider.unbindAll()
                            provider.bindToLifecycle(
                                lifecycleOwner,
                                selector,
                                previewUseCase,
                                analysisUseCase,
                            )
                        }

                        viewModel.onPhoneCameraConnectionChanged(true, null)
                    } catch (e: Exception) {
                        viewModel.onPhoneCameraConnectionChanged(false, "Camera error: ${e.message ?: "Unable to start"}")
                    }
                },
                mainExecutor,
            )

            onDispose {
                rollingVideoController?.release()
                try {
                    cameraProvider?.unbindAll()
                } catch (_: Exception) {}
                poseAnalyzer.close()
                analysisExecutor.shutdown()
            }
        }
    }

    val selectedCam = uiState.selectedCctvCamera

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
                .padding(bottom = 84.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header Bar
            Column(modifier = Modifier.fillMaxWidth()) {
                TopBackBar(
                    onNavigateBack = onNavigateBack,
                    showBell = true,
                )

                val modeHeader = if (uiState.selectedCameraSource == MonitoringCameraSource.CCTV) {
                    "LIVE CCTV MONITORING · ${actualPersonName.uppercase(Locale.ENGLISH)}"
                } else {
                    "LIVE PHONE MONITORING · ${actualPersonName.uppercase(Locale.ENGLISH)}"
                }

                Text(
                    text = modeHeader,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextTeal,
                    letterSpacing = 0.5.sp,
                )

                Text(
                    text = if (uiState.selectedCameraSource == MonitoringCameraSource.CCTV) {
                        "Real-Time CCTV Monitoring"
                    } else {
                        "Mobile Phone Monitoring"
                    },
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            if (!isCaregiverMode) {
                // Two Camera Source Options: Connect CCTV Camera vs Connect Phone Camera
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "SELECT CAMERA SOURCE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextTeal,
                        letterSpacing = 0.5.sp,
                    )

                    CameraSourceSegmentedSwitcher(
                        selectedSource = uiState.selectedCameraSource,
                        onSelectSource = { source -> viewModel.selectCameraSource(source) },
                    )
                }
            } else {
                // Caregiver explicit CCTV Connect / Disconnect quick control
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val isConnected = uiState.monitoringStatus == CctvMonitoringStatus.ACTIVE
                    Button(
                        onClick = {
                            if (isConnected) viewModel.stopMonitoring() else viewModel.enableCctvMonitoring()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isConnected) Color(0xFFDC2626) else PrimaryBlue,
                        ),
                    ) {
                        Text(
                            text = if (isConnected) "Disconnect Camera" else "Connect Camera",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Button(
                        onClick = { viewModel.openAddCameraDialog() },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PulseTeal),
                    ) {
                        Text("+ Add CCTV", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // ==========================================
            // CONDITIONAL CONTENT: CCTV vs PHONE CAMERA
            // ==========================================
            if (isCaregiverMode || uiState.selectedCameraSource == MonitoringCameraSource.CCTV) {
                // CCTV Mode: Camera Selector Row (+ Connect CCTV Camera & Manage Cameras)
                CctvCameraSelectorRow(
                    cameras = uiState.registeredCameras,
                    selectedCameraId = uiState.selectedCameraId,
                    onSelectCctvCamera = { id -> viewModel.selectCamera(id) },
                    onAddCameraClick = { viewModel.openAddCameraDialog() },
                    onManageCamerasClick = { viewModel.toggleManageCamerasDialog(true) },
                )

                // Live CCTV Video Card (ExoPlayer HLS / Fullscreen toggle / Offline Card)
                LiveCctvStreamCard(
                    camera = selectedCam,
                    timestamp = liveTimestamp,
                    monitoringStatus = uiState.monitoringStatus,
                    isFramesReceived = uiState.isFramesReceived,
                    isPrivacyModeOn = uiState.isPrivacyModeOn,
                    cameraError = uiState.cameraError,
                    fps = uiState.currentFps,
                    resolution = uiState.currentResolution,
                    isTestingConnection = uiState.isTestingConnection,
                    onTestConnection = { viewModel.testCurrentCameraConnection() },
                    onEditCamera = { selectedCam?.let { viewModel.openEditCameraDialog(it) } },
                    onToggleFullscreen = { viewModel.toggleFullscreen(true) },
                )

                // CCTV Status Headline Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = uiState.statusHeadline,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            uiState.cameraError != null -> Color(0xFFDC2626)
                            uiState.isMonitoringActive -> PulseTeal
                            uiState.isPrivacyModeOn -> Color(0xFF64748B)
                            else -> TextPrimary
                        },
                        modifier = Modifier.weight(1f),
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    val (badgeBg, badgeFg, badgeText) = when {
                        uiState.isPrivacyModeOn -> Triple(Color(0xFFF1F5F9), Color(0xFF64748B), "● Privacy")
                        uiState.isMonitoringActive -> Triple(Color(0xFFDCFCE7), PulseTeal, "● Active")
                        uiState.monitoringStatus == CctvMonitoringStatus.CONNECTING -> Triple(Color(0xFFFEF3C7), Color(0xFFD97706), "● Connecting")
                        uiState.monitoringStatus == CctvMonitoringStatus.PAUSED -> Triple(Color(0xFFFEF3C7), Color(0xFFD97706), "● Paused")
                        else -> Triple(Color(0xFFF1F5F9), TextSecondary, "● Stopped")
                    }

                    Surface(
                        shape = CircleShape,
                        color = badgeBg,
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                // CCTV Controls: ENABLE CCTV MONITORING / PAUSE / RESUME / STOP / PRIVACY MODE
                CctvMonitoringControlsSection(
                    monitoringStatus = uiState.monitoringStatus,
                    isPrivacyModeOn = uiState.isPrivacyModeOn,
                    isVerifyingStream = uiState.isVerifyingStream,
                    onEnableMonitoring = { viewModel.enableCctvMonitoring() },
                    onPauseMonitoring = { viewModel.pauseMonitoring() },
                    onResumeMonitoring = { viewModel.resumeMonitoring() },
                    onStopMonitoring = { viewModel.stopMonitoring() },
                    onTogglePrivacyMode = { enabled -> viewModel.togglePrivacyMode(enabled) },
                )

                // CCTV Details Card (AI CCTV Movement Tracking & Connection Status)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardBorder),
                    shadowElevation = 2.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val aiColor = when {
                            uiState.isMonitoringActive -> PulseTeal
                            uiState.isPrivacyModeOn -> Color(0xFF64748B)
                            uiState.monitoringStatus == CctvMonitoringStatus.PAUSED -> Color(0xFFD97706)
                            else -> TextSecondary
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (uiState.isMonitoringActive) Color(0xFFDCFCE7) else TagBackground,
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        AiFocusFrameIcon(
                                            modifier = Modifier.size(20.dp),
                                            color = if (uiState.isMonitoringActive) PulseTeal else PrimaryBlue,
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column {
                                    Text(
                                        text = "AI CCTV Movement Tracking",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                    )
                                    Text(
                                        text = uiState.aiTrackingSubtitle,
                                        fontSize = 12.sp,
                                        color = TextSecondary,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Text(
                                text = uiState.aiTrackingStatus,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = aiColor,
                            )
                        }

                        HorizontalDivider(color = OrbitLineColor, thickness = 1.dp)

                        val camColor = when {
                            uiState.isCameraConnected -> PulseTeal
                            uiState.monitoringStatus == CctvMonitoringStatus.CONNECTING -> PrimaryBlue
                            else -> Color(0xFFDC2626)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = TagBackground,
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        WifiSignalIcon(
                                            modifier = Modifier.size(20.dp),
                                            color = PrimaryBlue,
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column {
                                    Text(
                                        text = "CCTV Camera Connection",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                    )
                                    Text(
                                        text = uiState.cameraSubtitleText,
                                        fontSize = 12.sp,
                                        color = if (uiState.cameraError != null) Color(0xFFDC2626) else TextSecondary,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Text(
                                text = uiState.cameraStatusText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = camColor,
                            )
                        }
                    }
                }
            } else {
                // Phone Camera Mode: Live CameraX View + AI Object & Fall Detection Overlay
                LivePhoneCameraFeedCard(
                    previewView = previewView,
                    timestamp = liveTimestamp,
                    isPhoneCameraActive = uiState.isPhoneCameraActive,
                    hasCameraPermission = uiState.hasCameraPermission,
                    isFrontCamera = uiState.isFrontCamera,
                    movement = uiState.movement,
                    landmarks = uiState.poseLandmarks,
                    boundingBox = uiState.poseBoundingBox,
                    detectedObjects = uiState.detectedObjects,
                    isFallWarning = uiState.isFallWarning,
                    cameraError = uiState.cameraError,
                    onRequestPermission = {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    onStartCamera = {
                        if (!uiState.hasCameraPermission) {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        } else {
                            viewModel.startPhoneMonitoring()
                        }
                    },
                    onSwitchCamera = { viewModel.togglePhoneCameraLens() },
                    handGesture = uiState.handGesture,
                    recentNotifications = uiState.recentActionNotifications,
                )

                // Phone Camera Status Headline Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = uiState.statusHeadline,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            uiState.cameraError != null -> Color(0xFFDC2626)
                            uiState.isPhoneActive -> PulseTeal
                            else -> TextPrimary
                        },
                        modifier = Modifier.weight(1f),
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    val (badgeBg, badgeFg, badgeText) = when {
                        uiState.isPhoneActive -> Triple(Color(0xFFDCFCE7), PulseTeal, "● Active")
                        else -> Triple(Color(0xFFF1F5F9), TextSecondary, "● Stopped")
                    }

                    Surface(
                        shape = CircleShape,
                        color = badgeBg,
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                // Phone Camera Controls: Front Camera, Back Camera, Switch Camera & Start/Stop Monitoring
                PhoneMonitoringControlsSection(
                    isPhoneCameraActive = uiState.isPhoneCameraActive,
                    isFrontCamera = uiState.isFrontCamera,
                    onStartCamera = {
                        if (!uiState.hasCameraPermission) {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        } else {
                            viewModel.startPhoneMonitoring()
                        }
                    },
                    onStopCamera = { viewModel.stopPhoneMonitoring() },
                    onSelectFrontCamera = { viewModel.setPhoneCameraLens(true) },
                    onSelectBackCamera = { viewModel.setPhoneCameraLens(false) },
                    onSwitchCamera = { viewModel.togglePhoneCameraLens() },
                )

                // Real-Time Action & Posture Recognition Card with Live Event Stream & AI Debugging Telemetry
                ActionRecognitionStreamCard(
                    movement = uiState.movement,
                    handGesture = uiState.handGesture,
                    isPhoneCameraActive = uiState.isPhoneCameraActive,
                    isFrontCamera = uiState.isFrontCamera,
                    personTrackingId = uiState.personTrackingId,
                    confidence = uiState.poseConfidence,
                    detectedObjects = uiState.detectedObjects,
                    recentNotifications = uiState.recentActionNotifications,
                    fallDetectionState = uiState.fallDetectionState,
                    torsoAngleDeg = uiState.torsoAngleDeg,
                    downwardVelocity = uiState.downwardVelocity,
                    hipVelocity = uiState.hipVelocity,
                    shoulderVelocity = uiState.shoulderVelocity,
                    hipCenter = uiState.hipCenter,
                    visibleLandmarksCount = uiState.visibleLandmarksCount,
                    processedFramesCount = uiState.processedFramesCount,
                    estimatedFps = uiState.estimatedFps,
                    fallConfidenceScore = uiState.fallConfidenceScore,
                    isDebugPanelExpanded = uiState.isDebugPanelExpanded,
                    onToggleDebugPanel = { viewModel.toggleDebugPanel() },
                )

                // Phone Camera Details Card (Movement Posture + Lens Status)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    shadowElevation = 2.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val aiColor = if (uiState.isPhoneActive) PulseTeal else TextSecondary
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (uiState.isPhoneActive) Color(0xFFDCFCE7) else TagBackground,
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        AiFocusFrameIcon(
                                            modifier = Modifier.size(20.dp),
                                            color = if (uiState.isPhoneActive) PulseTeal else PrimaryBlue,
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column {
                                    Text(
                                        text = "On-Device AI Pose Tracking",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                    )
                                    Text(
                                        text = uiState.aiTrackingSubtitle,
                                        fontSize = 12.sp,
                                        color = TextSecondary,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Text(
                                text = uiState.aiTrackingStatus,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = aiColor,
                            )
                        }

                        HorizontalDivider(color = OrbitLineColor, thickness = 1.dp)

                        val camColor = if (uiState.isCameraConnected) PulseTeal else Color(0xFFDC2626)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = TagBackground,
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        VideoCameraIcon(
                                            modifier = Modifier.size(20.dp),
                                            color = PrimaryBlue,
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column {
                                    Text(
                                        text = "Phone Camera Connection",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                    )
                                    Text(
                                        text = uiState.cameraSubtitleText,
                                        fontSize = 12.sp,
                                        color = if (uiState.cameraError != null) Color(0xFFDC2626) else TextSecondary,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Text(
                                text = uiState.cameraStatusText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = camColor,
                            )
                        }
                    }
                }
            }

            // Fall Warning Alert Banner (if fall is detected)
            if (uiState.isFallWarning) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFFEE2E2),
                    shadowElevation = 2.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "⚠️ Fall Alert Triggered",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFDC2626),
                            )
                            Text(
                                text = uiState.fallWarningMessage ?: "Possible fall detected! Tap to view incident details.",
                                fontSize = 12.sp,
                                color = Color(0xFF991B1B),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onNavigateDetectionResult,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(
                                text = "View",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                }
            }

            // Privacy Assurance Subtext
            Text(
                text = if (uiState.selectedCameraSource == MonitoringCameraSource.CCTV) {
                    "Secure local RTSP streaming. Video is processed locally by the CCTV Python service. Credentials are encrypted and never exposed in public responses."
                } else {
                    "On-device AI pose processing. Live phone camera frames are analyzed directly on your device via ML Kit and are not uploaded to external servers."
                },
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 15.sp,
                modifier = Modifier.padding(horizontal = 12.dp),
            )

            // Primary Navigation: View AI Analysis
            Button(
                onClick = onNavigateAiAnalysis,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryBlue,
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    AiSparkleIcon(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "View AI analysis",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }
            }
        }

        // Fullscreen Modal Dialog (for CCTV)
        if (uiState.isFullscreen && selectedCam != null) {
            FullscreenCctvDialog(
                camera = selectedCam,
                playableUrl = CctvRepository.resolvePlayableStreamUrl(selectedCam.liveStreamUrl, selectedCam.id, selectedCam),
                onDismiss = { viewModel.toggleFullscreen(false) },
            )
        }

        // Dialog: Connect / Edit CCTV IP Camera
        if (uiState.showAddEditCameraDialog) {
            AddEditCctvCameraDialog(
                camera = uiState.editingCamera,
                isTesting = uiState.isTestingConnection,
                testResult = uiState.testConnectionResult,
                onTestConnection = { ip, port, user, pass, rtsp, path ->
                    val cam = uiState.editingCamera ?: CctvCamera(
                        ipAddress = ip,
                        port = port,
                        username = user,
                        rtspUrlMasked = rtsp,
                    )
                    viewModel.testCameraConnection(cam, passwordOverride = pass)
                },
                onSaveCamera = { name, room, desc, ip, port, user, pass, path, rtsp ->
                    viewModel.saveCamera(name, room, desc, ip, port, user, pass, path, rtsp)
                },
                onDismiss = { viewModel.dismissCameraDialog() },
            )
        }

        // Dialog: Manage Registered CCTV Cameras
        if (uiState.showManageCamerasDialog) {
            ManageCctvCamerasDialog(
                cameras = uiState.registeredCameras,
                onAddCamera = {
                    viewModel.toggleManageCamerasDialog(false)
                    viewModel.openAddCameraDialog()
                },
                onEditCamera = { cam ->
                    viewModel.toggleManageCamerasDialog(false)
                    viewModel.openEditCameraDialog(cam)
                },
                onDeleteCamera = { id ->
                    viewModel.deleteCamera(id)
                },
                onTestCamera = { cam ->
                    viewModel.testCameraConnection(cam)
                },
                onDismiss = { viewModel.toggleManageCamerasDialog(false) },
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
