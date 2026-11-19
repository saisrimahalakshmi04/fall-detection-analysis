package com.example.simats.ui.monitoring

import android.Manifest
import android.content.pm.PackageManager
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview as CameraXPreview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.VideoCapture
import androidx.camera.view.PreviewView
import androidx.compose.runtime.rememberCoroutineScope
import com.example.simats.data.repository.EmergencyRepository
import com.example.simats.data.repository.FallEvidenceManager
import com.example.simats.data.repository.RollingFallVideoController
import java.io.File
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import com.example.simats.ui.theme.FallTheme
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

@Composable
fun LiveMonitoringScreen(
    viewModel: LiveMonitoringViewModel = remember { LiveMonitoringViewModel() },
    onNavigateBack: () -> Unit = {},
    onNavigateAiAnalysis: () -> Unit = {},
    onNavigateDetectionResult: () -> Unit = onNavigateAiAnalysis,
    onNavigateEmergencyAlert: () -> Unit = onNavigateDetectionResult,
    onBottomTabSelected: (DashboardTab) -> Unit = { if (it == DashboardTab.HOME) onNavigateBack() },
) {
    val uiState by viewModel.uiState.collectAsState()
    val feedData = uiState.liveFeedData
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val actualPersonName = remember { EmergencyRepository.resolveActualPersonName() }

    // Keep real clock timestamp live while viewing
    var liveTimestamp by remember {
        mutableStateOf(SimpleDateFormat("dd MMM · HH:mm:ss", Locale.ENGLISH).format(Date()).uppercase(Locale.ENGLISH))
    }
    LaunchedEffect(Unit) {
        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        viewModel.syncCameraPermission(hasPerm)
        while (true) {
            liveTimestamp = SimpleDateFormat("dd MMM · HH:mm:ss", Locale.ENGLISH).format(Date()).uppercase(Locale.ENGLISH)
            delay(1000L)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onCameraPermissionResult(granted)
    }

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

    // Bind & cleanly release CameraX (Preview + ImageAnalysis + VideoCapture pre-roll buffer) + ML Kit Pose Detection
    DisposableEffect(uiState.isMonitoring, uiState.hasCameraPermission, uiState.useFrontCamera, lifecycleOwner) {
        if (!uiState.isMonitoring || !uiState.hasCameraPermission) {
            onDispose { }
        } else {
            val analysisExecutor = Executors.newSingleThreadExecutor()
            val mainExecutor = ContextCompat.getMainExecutor(context)
            var cameraProvider: ProcessCameraProvider? = null
            var rollingVideoController: RollingFallVideoController? = null
            var isFrontActive = uiState.useFrontCamera

            val poseAnalyzer = PoseMovementAnalyzer(
                context = context.applicationContext,
                isFrontCameraProvider = { isFrontActive },
                onResult = { result ->
                    mainExecutor.execute {
                        var fallbackPhoto: String? = null
                        var preRollPath: String? = null
                        var finalResult = result
                        if (result.isFallConfirmed) {
                            val incId = result.incidentId ?: FallEvidenceManager.generateIncidentId()
                            finalResult = result.copy(incidentId = incId)
                            if (result.capturedPhotoPath.isNullOrBlank()) {
                                val bmp = previewView.bitmap
                                if (bmp != null) {
                                    fallbackPhoto = FallEvidenceManager.saveBitmapAsIncidentPhoto(
                                        context = context,
                                        bitmap = bmp,
                                        incidentId = incId,
                                    )?.absolutePath
                                }
                            }
                            // Consume ONLY a fresh, finalized, validated pre-fall MP4 uniquely for this incidentId
                            preRollPath = rollingVideoController
                                ?.copyValidatedPreRollForIncident(incId)
                                ?.absolutePath
                            rollingVideoController?.release()
                            rollingVideoController = null
                        }
                        viewModel.onPoseAnalysisResult(
                            context = context,
                            result = finalResult,
                            fallbackPhotoPath = fallbackPhoto,
                            preRollVideoPath = preRollPath,
                            onRealFallConfirmed = onNavigateEmergencyAlert,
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

                        // Ensure no duplicate camera instances remain bound
                        provider.unbindAll()

                        val preferredSelector = if (uiState.useFrontCamera) {
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        } else {
                            CameraSelector.DEFAULT_BACK_CAMERA
                        }
                        val selector = when {
                            provider.hasCamera(preferredSelector) -> preferredSelector
                            provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> {
                                isFrontActive = false
                                CameraSelector.DEFAULT_BACK_CAMERA
                            }
                            provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> {
                                isFrontActive = true
                                CameraSelector.DEFAULT_FRONT_CAMERA
                            }
                            else -> {
                                viewModel.onCameraConnectionChanged(false, "No camera hardware found on device")
                                return@addListener
                            }
                        }

                        val previewUseCase = CameraXPreview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }

                        val analysisUseCase = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .also {
                                it.setAnalyzer(analysisExecutor, poseAnalyzer)
                            }

                        val recorder = FallEvidenceManager.createCompatibleRecorder()
                        val videoUseCase = VideoCapture.withOutput(recorder)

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
                            // Fallback cleanly to 2 streams on devices that don't support 3 concurrent CameraX streams
                            provider.unbindAll()
                            provider.bindToLifecycle(
                                lifecycleOwner,
                                selector,
                                previewUseCase,
                                analysisUseCase,
                            )
                        }
                        viewModel.onCameraConnectionChanged(true, null)
                    } catch (e: Exception) {
                        viewModel.onCameraConnectionChanged(false, "Camera error: ${e.message ?: "Unable to start"}")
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
                .padding(bottom = 74.dp)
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
                    text = if (uiState.isMonitoring && uiState.cameraConnected) {
                        "LIVE MONITORING · ${actualPersonName.uppercase(Locale.ENGLISH)}"
                    } else {
                        "LIVE MONITORING · ${actualPersonName.uppercase(Locale.ENGLISH)} · READY"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextTeal,
                    letterSpacing = 0.5.sp,
                )

                Text(
                    text = "A quiet watch",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            // Room Segmented Selector (Living room / Hallway)
            RoomSegmentedToggle(
                selectedRoom = uiState.selectedRoom,
                rooms = feedData.availableRooms,
                onRoomSelected = viewModel::onRoomSelected,
            )

            // Live CameraX Preview + Real-Time AI Pose Tracking Overlay Card
            LiveCameraFeedCard(
                previewView = previewView,
                selectedRoom = uiState.selectedRoom,
                timestamp = liveTimestamp,
                isMonitoring = uiState.isMonitoring,
                hasCameraPermission = uiState.hasCameraPermission,
                cameraConnected = uiState.cameraConnected,
                cameraError = uiState.cameraError,
                movement = uiState.movement,
                landmarks = uiState.poseLandmarks,
                boundingBox = uiState.poseBoundingBox,
                isFallWarning = uiState.isFallWarning,
                onFlipCamera = { viewModel.toggleCameraLens() },
            )

            // Red Warning Banner when a real possible fall is detected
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
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "⚠ ${uiState.movement.headline}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFDC2626),
                            )
                            Text(
                                text = "Sudden downward posture change detected. Confirming stability...",
                                fontSize = 11.sp,
                                color = Color(0xFF991B1B),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFDC2626),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onNavigateDetectionResult() },
                        ) {
                            Text(
                                text = "Check in",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            // Dynamic Live Safety / Movement Status Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = uiState.statusHeadline,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (uiState.isFallWarning) Color(0xFFDC2626) else TextPrimary,
                    modifier = Modifier.weight(1f),
                )

                Spacer(modifier = Modifier.width(8.dp))

                val (badgeBg, badgeFg, badgeText) = when {
                    uiState.isFallWarning -> Triple(Color(0xFFFEE2E2), Color(0xFFDC2626), "● Alert")
                    uiState.isMonitoring && uiState.movement == DetectedMovement.NO_PERSON ->
                        Triple(Color(0xFFFEF3C7), Color(0xFFD97706), "● Scanning")
                    uiState.isMonitoring -> Triple(Color(0xFFDCFCE7), PulseTeal, "● Active")
                    else -> Triple(Color(0xFFF1F5F9), TextSecondary, "● Paused")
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

            // Monitoring Details White Card (Dynamic AI Movement Tracking & Camera Connection)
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
                    // Row 1: AI Movement Tracking
                    val aiColor = when (uiState.aiTrackingStatus) {
                        "Alert" -> Color(0xFFDC2626)
                        "Active" -> PulseTeal
                        "No person detected" -> Color(0xFFD97706)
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
                                color = if (uiState.isFallWarning) Color(0xFFFEE2E2) else Color(0xFFDCFCE7),
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    AiFocusFrameIcon(
                                        modifier = Modifier.size(20.dp),
                                        color = if (uiState.isFallWarning) Color(0xFFDC2626) else PulseTeal,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column {
                                Text(
                                    text = feedData.aiTrackingTitle,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = uiState.aiTrackingSubtitle,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Normal,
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

                    // Row 2: Camera Connection
                    val camColor = when (uiState.cameraStatusText) {
                        "Connected" -> PulseTeal
                        "Connecting" -> PrimaryBlue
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
                                    text = feedData.cameraConnTitle,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = uiState.cameraSubtitleText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Normal,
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

            // Privacy Assurance Subtext
            Text(
                text = feedData.privacyNoteText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 12.dp),
            )

            // Start / Pause Monitoring and Simulate Fall Test Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Start / Pause Monitoring Button
                Surface(
                    onClick = {
                        if (uiState.isMonitoring) {
                            viewModel.pauseMonitoring()
                        } else {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                viewModel.syncCameraPermission(true)
                                viewModel.startMonitoring()
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = if (uiState.isMonitoring) Color(0xFFF1F5F9) else Color(0xFFDCFCE7),
                    shadowElevation = 1.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (uiState.isMonitoring) "Pause monitoring" else "Start monitoring",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (uiState.isMonitoring) TextSecondary else PulseTeal,
                        )
                    }
                }

                // Separate Testing Feature: Simulate Fall
                Surface(
                    onClick = {
                        viewModel.triggerFallSimulation(
                            context = context,
                            onFallTriggered = onNavigateEmergencyAlert,
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFFFEE2E2),
                    shadowElevation = 1.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "⚠ Simulate Fall",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFDC2626),
                        )
                    }
                }
            }

            // Primary Action Button: View AI Analysis
            Button(
                onClick = onNavigateAiAnalysis,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryBlue,
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 2.dp,
                ),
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
private fun LiveCameraFeedCard(
    previewView: PreviewView,
    selectedRoom: String,
    timestamp: String,
    isMonitoring: Boolean,
    hasCameraPermission: Boolean,
    cameraConnected: Boolean,
    cameraError: String?,
    movement: DetectedMovement,
    landmarks: Map<Int, NormalizedLandmarkPoint>,
    boundingBox: NormalizedRect?,
    isFallWarning: Boolean,
    onFlipCamera: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val overlayColor = when {
        isFallWarning -> Color(0xFFDC2626)
        movement == DetectedMovement.BENDING -> Color(0xFFF59E0B)
        else -> PulseTeal
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(260.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF0F172A)),
    ) {
        if (isMonitoring && hasCameraPermission) {
            // Real CameraX Live Video Preview
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize(),
            )

            // Real-time AI Pose Skeleton & Dynamic Bounding Box Overlay
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Draw dynamic person bounding box following actual body position
                if (boundingBox != null) {
                    val left = boundingBox.left * w
                    val top = boundingBox.top * h
                    val boxW = ((boundingBox.right - boundingBox.left) * w).coerceAtLeast(16f)
                    val boxH = ((boundingBox.bottom - boundingBox.top) * h).coerceAtLeast(16f)
                    drawRoundRect(
                        color = overlayColor,
                        topLeft = Offset(left, top),
                        size = Size(boxW, boxH),
                        cornerRadius = CornerRadius(18f, 18f),
                        style = Stroke(width = 2.5.dp.toPx()),
                    )
                }

                // Draw real-time body skeleton connections
                for ((startType, endType) in PoseMovementAnalyzer.SKELETON_CONNECTIONS) {
                    val a = landmarks[startType]
                    val b = landmarks[endType]
                    if (a != null && b != null) {
                        drawLine(
                            color = overlayColor.copy(alpha = 0.9f),
                            start = Offset(a.x * w, a.y * h),
                            end = Offset(b.x * w, b.y * h),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }

                // Draw tracked body joint keypoints
                for (pt in landmarks.values) {
                    val center = Offset(pt.x * w, pt.y * h)
                    drawCircle(
                        color = Color.White,
                        radius = 5.dp.toPx(),
                        center = center,
                    )
                    drawCircle(
                        color = overlayColor,
                        radius = 3.dp.toPx(),
                        center = center,
                    )
                }
            }
        } else {
            // Honest Paused / Permission-Needed Placeholder (No Fake Footage)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF1E293B), Color(0xFF0F172A)),
                        ),
                    )
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier.size(56.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        VideoCameraIcon(
                            modifier = Modifier.size(26.dp),
                            color = Color.White,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = cameraError ?: "Camera monitoring paused",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tap \"Start monitoring\" below to activate live camera and real-time AI pose detection.",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                    lineHeight = 16.sp,
                )
            }
        }

        // Top-Left Pill: Live / Fall Warning / Paused Status
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
            shape = CircleShape,
            color = if (isFallWarning) Color(0xFFDC2626) else Color.White.copy(alpha = 0.92f),
        ) {
            Text(
                text = when {
                    isFallWarning -> "● ${movement.shortLabel}"
                    isMonitoring && cameraConnected -> "● Live · $selectedRoom"
                    isMonitoring -> "● Connecting · $selectedRoom"
                    else -> "● Paused · $selectedRoom"
                },
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = when {
                    isFallWarning -> Color.White
                    isMonitoring -> PrimaryBlue
                    else -> Color(0xFFDC2626)
                },
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }

        // Top-Right Button: Flip Front / Rear Camera
        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { onFlipCamera() },
            shape = RoundedCornerShape(10.dp),
            color = Color.White.copy(alpha = 0.92f),
        ) {
            Text(
                text = "↺ Flip",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = PrimaryBlue,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }

        // Bottom-Left Pill: On-device Privacy & Detected Movement Pill
        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp),
            shape = CircleShape,
            color = if (isFallWarning) Color(0xFFFEE2E2).copy(alpha = 0.95f) else Color(0xFFDCFCE7).copy(alpha = 0.95f),
        ) {
            Text(
                text = if (isMonitoring) "● ${movement.shortLabel}" else "● Privacy mode on",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isFallWarning) Color(0xFFDC2626) else PulseTeal,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }

        // Bottom-Right Live Timestamp
        Surface(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp),
            shape = RoundedCornerShape(8.dp),
            color = Color.Black.copy(alpha = 0.45f),
        ) {
            Text(
                text = timestamp,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun RoomSegmentedToggle(
    selectedRoom: String,
    rooms: List<String>,
    onRoomSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFFEAF1F8),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
        ) {
            rooms.forEach { room ->
                val isSelected = room == selectedRoom

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onRoomSelected(room) },
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) Color.White else Color.Transparent,
                    shadowElevation = if (isSelected) 2.dp else 0.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = room,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) PrimaryBlue else TextSecondary,
                        )
                    }
                }
            }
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
fun LiveMonitoringScreenPreview() {
    FallTheme {
        LiveMonitoringScreen()
    }
}
