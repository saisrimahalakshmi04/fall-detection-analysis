package com.example.simats.ui.emergency

import android.Manifest
import android.content.pm.PackageManager
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.simats.data.repository.FallEvidenceManager
import com.example.simats.ui.components.CapturedPhotoImage
import com.example.simats.ui.components.CheckMarkIcon
import com.example.simats.ui.components.FullScreenPhotoDialog
import com.example.simats.ui.components.IncidentVideoPlayerDialog
import com.example.simats.ui.components.SirenAlertIcon
import com.example.simats.ui.components.TopBackBar
import com.example.simats.ui.components.VideoCameraIcon
import com.example.simats.ui.components.WarningTriangleIcon
import com.example.simats.ui.theme.BackgroundEnd
import com.example.simats.ui.theme.BackgroundMiddle
import com.example.simats.ui.theme.BackgroundStart
import com.example.simats.ui.theme.FallTheme
import com.example.simats.ui.theme.OrbitLineColor
import com.example.simats.ui.theme.PrimaryBlue
import com.example.simats.ui.theme.PulseTeal
import com.example.simats.ui.theme.TextPrimary
import com.example.simats.ui.theme.TextSecondary
import com.example.simats.ui.theme.TextTeal
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EmergencyAlertScreen(
    viewModel: EmergencyAlertViewModel = remember { EmergencyAlertViewModel() },
    onNavigateBack: () -> Unit = {},
    onNavigateSosConfirmation: () -> Unit = {},
    onNavigateHome: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val alertData = uiState.alertData
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showFullPhoto by remember { mutableStateOf(false) }
    var showVideoPlayer by remember { mutableStateOf(false) }

    // Live 1-second emergency countdown; auto-triggers existing SOS workflow if not cancelled
    LaunchedEffect(alertData.incidentId) {
        while (!uiState.isAlertCancelled && !uiState.isSosSent && !uiState.isSendingSos) {
            delay(1000L)
            val remaining = viewModel.decrementCountdown()
            if (remaining <= 0) {
                viewModel.onSendSosClicked(
                    context = context,
                    onComplete = onNavigateSosConfirmation,
                )
                break
            }
        }
    }

    // Record a separate, unique 20-second post-fall incident video for THIS incidentId
    DisposableEffect(alertData.incidentId, alertData.isRecordingVideo, alertData.isSimulated, lifecycleOwner) {
        val targetIncidentId = alertData.incidentId
        val hasCameraPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (!alertData.isRecordingVideo || alertData.isSimulated || !hasCameraPerm || targetIncidentId.isBlank()) {
            onDispose { }
        } else {
            fun safeNow(): String {
                return try {
                    val pattern = "dd MMM yyyy · h:mm:ss a".replace("j", "h").replace("J", "H")
                    SimpleDateFormat(pattern, Locale.ENGLISH).format(Date())
                } catch (_: Exception) {
                    "Just now"
                }
            }
            val mainExecutor = ContextCompat.getMainExecutor(context)
            var cameraProvider: ProcessCameraProvider? = null
            var activeRecording: Recording? = null
            var recordingStartTime = safeNow()
            val outFile = FallEvidenceManager.uniqueVideoFileForIncident(context, targetIncidentId)
            val stopHandler = android.os.Handler(android.os.Looper.getMainLooper())
            val stopRunnable = Runnable {
                try {
                    activeRecording?.stop()
                } catch (_: Exception) {}
            }

            val future = ProcessCameraProvider.getInstance(context)
            future.addListener(
                {
                    try {
                        val provider = future.get()
                        cameraProvider = provider
                        provider.unbindAll()

                        val selector = when {
                            provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                            provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                            else -> {
                                val failTime = safeNow()
                                viewModel.onPostFallVideoRecorded(targetIncidentId, null, recordingStartTime, failTime)
                                return@addListener
                            }
                        }

                        val recorder = FallEvidenceManager.createCompatibleRecorder()
                        val videoCapture = VideoCapture.withOutput(recorder)
                        provider.bindToLifecycle(lifecycleOwner, selector, videoCapture)

                        val outputOptions = FileOutputOptions.Builder(outFile).build()
                        activeRecording = videoCapture.output
                            .prepareRecording(context, outputOptions)
                            .start(mainExecutor) { event ->
                                when (event) {
                                    is VideoRecordEvent.Start -> {
                                        recordingStartTime = safeNow()
                                    }
                                    is VideoRecordEvent.Finalize -> {
                                        val endTime = safeNow()
                                        if (!event.hasError() &&
                                            FallEvidenceManager.verifyVideoBelongsToIncident(targetIncidentId, outFile.absolutePath).isValid
                                        ) {
                                            viewModel.onPostFallVideoRecorded(targetIncidentId, outFile, recordingStartTime, endTime)
                                        } else {
                                            if (outFile.exists()) outFile.delete()
                                            viewModel.onPostFallVideoRecorded(targetIncidentId, null, recordingStartTime, endTime)
                                        }
                                    }
                                }
                            }
                        // Stop after 20 seconds post-fall detection
                        stopHandler.postDelayed(stopRunnable, 20_000L)
                    } catch (_: Exception) {
                        val failTime = safeNow()
                        viewModel.onPostFallVideoRecorded(targetIncidentId, null, recordingStartTime, failTime)
                    }
                },
                mainExecutor,
            )

            onDispose {
                stopHandler.removeCallbacks(stopRunnable)
                try {
                    activeRecording?.stop()
                } catch (_: Exception) {}
                try {
                    cameraProvider?.unbindAll()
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
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header Bar
            Column(modifier = Modifier.fillMaxWidth()) {
                TopBackBar(
                    onNavigateBack = onNavigateBack,
                    showBell = false,
                )

                Text(
                    text = alertData.categoryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextTeal,
                    letterSpacing = 0.5.sp,
                )

                Text(
                    text = alertData.pageTitle,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            val verifiedVideo = remember(alertData.incidentId, alertData.videoPath, alertData.videoUrl, alertData.isRecordingVideo) {
                when {
                    !alertData.videoPath.isNullOrBlank() &&
                        FallEvidenceManager.verifyVideoBelongsToIncident(alertData.incidentId, alertData.videoPath).isValid ->
                        alertData.videoPath
                    !alertData.videoUrl.isNullOrBlank() &&
                        FallEvidenceManager.verifyVideoBelongsToIncident(alertData.incidentId, alertData.videoUrl).isValid ->
                        alertData.videoUrl
                    else -> null
                }
            }

            // Real Captured Fall Photo & Recorded Video Card (No Illustrations or Stock Photos)
            RealIncidentEvidenceCard(
                incidentId = alertData.incidentId,
                photoPath = alertData.photoPath,
                videoPath = verifiedVideo,
                isRecordingVideo = alertData.isRecordingVideo,
                timestamp = alertData.detectedAt,
                roomName = alertData.roomName,
                onOpenPhoto = {
                    if (!alertData.photoPath.isNullOrBlank()) showFullPhoto = true
                },
                onPlayVideo = {
                    if (!verifiedVideo.isNullOrBlank()) {
                        showVideoPlayer = true
                    }
                },
            )

            // Emergency Alert Card Container
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                shadowElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Top Row: Emergency Pill & Warning Icon
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFFFE4E6),
                        ) {
                            Text(
                                text = "● ${alertData.emergencyTagText}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE11D48),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }

                        WarningTriangleIcon(
                            modifier = Modifier.size(24.dp),
                            color = Color(0xFFDC2626),
                        )
                    }

                    // Dynamic Person Name Headline & Description
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = alertData.headline,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )

                        Text(
                            text = alertData.description,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Normal,
                            color = TextSecondary,
                            lineHeight = 18.sp,
                        )
                    }

                    // Structured Incident Details Block
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFF8FAFC),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (alertData.incidentId.isNotBlank()) {
                                DetailRow(label = "Incident ID", value = alertData.incidentId)
                            }
                            DetailRow(label = "Person", value = alertData.personName)
                            DetailRow(label = "Detected", value = alertData.detectedAt)
                            DetailRow(label = "Room / Camera", value = alertData.roomName)
                            DetailRow(label = "AI Result", value = alertData.detectionResult)
                            DetailRow(label = "Status", value = alertData.incidentStatus)
                            DetailRow(label = "Video Status", value = alertData.recordingStatus)
                            if (alertData.gpsLocation.isNotBlank()) {
                                DetailRow(label = "Location", value = alertData.gpsLocation)
                            }
                        }
                    }

                    // Live Emergency Countdown Box
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFFFF1F2),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "00:${uiState.countdownSeconds.toString().padStart(2, '0')}",
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE11D48),
                            )

                            Text(
                                text = alertData.timerSubtext,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                color = Color(0xFF9F1239),
                            )
                        }
                    }

                    // Primary Button: Send SOS Now
                    Button(
                        onClick = {
                            viewModel.onSendSosClicked(
                                context = context,
                                onComplete = onNavigateSosConfirmation,
                            )
                        },
                        enabled = !uiState.isSendingSos,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(26.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFDC2626),
                        ),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 2.dp,
                        ),
                    ) {
                        if (uiState.isSendingSos) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Sending SOS...",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                SirenAlertIcon(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = alertData.sosButtonText,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                        }
                    }

                    // Secondary Button: I'm safe · Cancel alert
                    Surface(
                        onClick = { viewModel.onCancelAlertClicked(onComplete = onNavigateHome) },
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
                            CheckMarkIcon(
                                modifier = Modifier.size(18.dp),
                                color = PrimaryBlue,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = alertData.cancelButtonText,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryBlue,
                            )
                        }
                    }

                    // Footer Notice
                    Text(
                        text = alertData.footerNotice,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (showFullPhoto && !alertData.photoPath.isNullOrBlank()) {
        FullScreenPhotoDialog(
            photoPath = alertData.photoPath,
            title = "Fall Evidence Photo · ${alertData.personName}",
            subtitle = "${alertData.incidentId} · ${alertData.roomName} · ${alertData.detectedAt}",
            onDismiss = { showFullPhoto = false },
        )
    }

    val playableVideo = remember(alertData.incidentId, alertData.videoPath, alertData.videoUrl, alertData.isRecordingVideo) {
        when {
            !alertData.videoPath.isNullOrBlank() &&
                FallEvidenceManager.verifyVideoBelongsToIncident(alertData.incidentId, alertData.videoPath).isValid ->
                alertData.videoPath
            !alertData.videoUrl.isNullOrBlank() &&
                FallEvidenceManager.verifyVideoBelongsToIncident(alertData.incidentId, alertData.videoUrl).isValid ->
                alertData.videoUrl
            else -> null
        }
    }
    if (showVideoPlayer && !playableVideo.isNullOrBlank()) {
        IncidentVideoPlayerDialog(
            incidentId = alertData.incidentId,
            videoPathOrUrl = playableVideo,
            title = "Recorded Incident Video · ${alertData.personName}",
            subtitle = "${alertData.incidentId} · ${alertData.roomName} · ${alertData.detectedAt}",
            onDismiss = { showVideoPlayer = false },
        )
    }
}

@Composable
private fun RealIncidentEvidenceCard(
    incidentId: String,
    photoPath: String?,
    videoPath: String?,
    isRecordingVideo: Boolean,
    timestamp: String,
    roomName: String,
    onOpenPhoto: () -> Unit,
    onPlayVideo: () -> Unit,
) {
    val hasPhoto = !photoPath.isNullOrBlank() && File(photoPath).exists()
    val hasPlayableVideo = !isRecordingVideo && !videoPath.isNullOrBlank() &&
        FallEvidenceManager.verifyVideoBelongsToIncident(incidentId, videoPath).isValid

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFF0F172A),
        shadowElevation = 2.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clickable(enabled = hasPhoto) { onOpenPhoto() },
            ) {
                if (hasPhoto) {
                    CapturedPhotoImage(
                        photoPath = photoPath,
                        contentDescription = "Captured fall photograph",
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        VideoCameraIcon(
                            modifier = Modifier.size(30.dp),
                            color = Color.White.copy(alpha = 0.7f),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (isRecordingVideo) "Capturing camera evidence..." else "No camera photo captured",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Real camera photos are captured automatically when AI detects a fall during active monitoring.",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 15.sp,
                        )
                    }
                }

                // Top-Left Alert Badge
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    shape = CircleShape,
                    color = Color(0xFFDC2626),
                ) {
                    Text(
                        text = if (isRecordingVideo) "● REC · $roomName" else "● Evidence · $roomName",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }

                // Top-Right View Photo Chip
                if (hasPhoto) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenPhoto() },
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.92f),
                    ) {
                        Text(
                            text = "View Photo",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryBlue,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }

                // Bottom-Right Timestamp
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.55f),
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

            // Video Evidence Action Strip
            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1E293B))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            isRecordingVideo -> "Recording incident video..."
                            hasPlayableVideo -> "Incident video ready"
                            else -> "Video unavailable for this incident"
                        },
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = when {
                            isRecordingVideo -> "Recording unique MP4 for $incidentId..."
                            hasPlayableVideo -> "Verified recording for $incidentId"
                            else -> "No valid camera video was recorded for this incident"
                        },
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                    )
                }

                if (hasPlayableVideo) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PrimaryBlue,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPlayVideo() },
                    ) {
                        Text(
                            text = "▶ Play Video",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                } else if (isRecordingVideo) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color(0xFFEF4444),
                        strokeWidth = 2.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondary,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Preview(showBackground = true)
@Composable
fun EmergencyAlertScreenPreview() {
    FallTheme {
        EmergencyAlertScreen()
    }
}
