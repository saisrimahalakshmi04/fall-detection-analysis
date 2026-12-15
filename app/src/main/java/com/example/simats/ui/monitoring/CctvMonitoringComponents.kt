package com.example.simats.ui.monitoring

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Typeface
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import com.example.simats.ui.theme.CardBorder
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.simats.data.repository.CctvCamera
import com.example.simats.data.repository.CctvRepository
import com.example.simats.data.repository.CctvTestResult
import com.example.simats.ui.components.AiFocusFrameIcon
import com.example.simats.ui.components.PhoneIcon
import com.example.simats.ui.components.ShieldCheckIcon
import com.example.simats.ui.components.VideoCameraIcon
import com.example.simats.ui.theme.OrbitLineColor
import com.example.simats.ui.theme.PrimaryBlue
import com.example.simats.ui.theme.PulseTeal
import com.example.simats.ui.theme.TagBackground
import com.example.simats.ui.theme.TextPrimary
import com.example.simats.ui.theme.TextSecondary
import com.example.simats.ui.theme.TextTeal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.min

/**
 * Top Segmented Switcher to choose between Real CCTV Camera and Mobile Phone Camera.
 */
@Composable
fun CameraSourceSegmentedSwitcher(
    selectedSource: MonitoringCameraSource,
    onSelectSource: (MonitoringCameraSource) -> Unit,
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
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MonitoringCameraSource.values().forEach { source ->
                val isSelected = source == selectedSource
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onSelectSource(source) },
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) Color.White else Color.Transparent,
                    shadowElevation = if (isSelected) 2.dp else 0.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (source == MonitoringCameraSource.CCTV) {
                            VideoCameraIcon(
                                modifier = Modifier.size(16.dp),
                                color = if (isSelected) PrimaryBlue else TextSecondary,
                            )
                        } else {
                            PhoneIcon(
                                modifier = Modifier.size(16.dp),
                                color = if (isSelected) PrimaryBlue else TextSecondary,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = source.label,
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

/**
 * Real-Time Phone CameraX Video Feed Card with On-Device AI Object & Fall Detection Overlay.
 * Renders live camera video, green bounding boxes with labels for detected objects (chairs, tables, beds, etc.),
 * and red bounding box with tracking ID and alert label for a detected fallen person.
 */
@Composable
fun LivePhoneCameraFeedCard(
    previewView: PreviewView,
    timestamp: String,
    isPhoneCameraActive: Boolean,
    hasCameraPermission: Boolean,
    isFrontCamera: Boolean,
    movement: DetectedMovement,
    landmarks: Map<Int, NormalizedLandmarkPoint>,
    boundingBox: NormalizedRect?,
    detectedObjects: List<DetectedObjectBox>,
    isFallWarning: Boolean,
    cameraError: String?,
    onRequestPermission: () -> Unit,
    onStartCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    handGesture: HandGesture = HandGesture.NONE,
    recentNotifications: List<LiveActionNotification> = emptyList(),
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
            .height(300.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF0F172A)),
    ) {
        if (isPhoneCameraActive && hasCameraPermission) {
            // Real CameraX Live Video Preview
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize(),
            )

            // Real-time AI Object Detection Bounding Boxes & Pose Skeleton Overlay
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // 1. Draw Real-time Bounding Boxes around all detected objects
                for (obj in detectedObjects) {
                    val boxLeft = obj.boundingBox.left * w
                    val boxTop = obj.boundingBox.top * h
                    val boxW = ((obj.boundingBox.right - obj.boundingBox.left) * w).coerceAtLeast(18f)
                    val boxH = ((obj.boundingBox.bottom - obj.boundingBox.top) * h).coerceAtLeast(18f)

                    val isFallBox = obj.isFallenPerson || (isFallWarning && obj.label.contains("Person", ignoreCase = true))
                    val boxStrokeColor = if (isFallBox) Color(0xFFDC2626) else Color(0xFF10B981)
                    val badgeBgColor = if (isFallBox) Color(0xFFDC2626) else Color(0xFF065F46)

                    // Draw rectangular bounding box with rounded corners
                    drawRoundRect(
                        color = boxStrokeColor,
                        topLeft = Offset(boxLeft, boxTop),
                        size = Size(boxW, boxH),
                        cornerRadius = CornerRadius(10f, 10f),
                        style = Stroke(width = if (isFallBox) 3.5.dp.toPx() else 2.5.dp.toPx()),
                    )

                    // Target Corner Brackets for crisp high-tech visual cues
                    val bracketLen = min(boxW, boxH) * 0.22f
                    // Top-Left
                    drawLine(boxStrokeColor, Offset(boxLeft, boxTop), Offset(boxLeft + bracketLen, boxTop), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Square)
                    drawLine(boxStrokeColor, Offset(boxLeft, boxTop), Offset(boxLeft, boxTop + bracketLen), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Square)
                    // Top-Right
                    drawLine(boxStrokeColor, Offset(boxLeft + boxW, boxTop), Offset(boxLeft + boxW - bracketLen, boxTop), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Square)
                    drawLine(boxStrokeColor, Offset(boxLeft + boxW, boxTop), Offset(boxLeft + boxW, boxTop + bracketLen), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Square)
                    // Bottom-Left
                    drawLine(boxStrokeColor, Offset(boxLeft, boxTop + boxH), Offset(boxLeft + bracketLen, boxTop + boxH), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Square)
                    drawLine(boxStrokeColor, Offset(boxLeft, boxTop + boxH), Offset(boxLeft, boxTop + boxH - bracketLen), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Square)
                    // Bottom-Right
                    drawLine(boxStrokeColor, Offset(boxLeft + boxW, boxTop + boxH), Offset(boxLeft + boxW - bracketLen, boxTop + boxH), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Square)
                    drawLine(boxStrokeColor, Offset(boxLeft + boxW, boxTop + boxH), Offset(boxLeft + boxW, boxTop + boxH - bracketLen), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Square)

                    // Draw Object Label + Tracking ID + Confidence % Pill
                    val idSuffix = if (obj.trackingId != null) " #${obj.trackingId}" else ""
                    val confPercent = (obj.confidence * 100).toInt().coerceIn(50, 99)
                    val labelText = if (isFallBox) {
                        "⚠️ FALL DETECTED$idSuffix - $confPercent%"
                    } else {
                        "${obj.label}$idSuffix - $confPercent%"
                    }

                    val paint = Paint().apply {
                        color = android.graphics.Color.WHITE
                        textSize = 11.sp.toPx()
                        typeface = Typeface.DEFAULT_BOLD
                        isAntiAlias = true
                    }
                    val textWidth = paint.measureText(labelText)
                    val badgeHeight = 22.dp.toPx()
                    val badgeTop = (boxTop - badgeHeight - 4f).coerceAtLeast(4f)

                    drawRoundRect(
                        color = badgeBgColor,
                        topLeft = Offset(boxLeft, badgeTop),
                        size = Size(textWidth + 14.dp.toPx(), badgeHeight),
                        cornerRadius = CornerRadius(6f, 6f),
                    )

                    drawContext.canvas.nativeCanvas.drawText(
                        labelText,
                        boxLeft + 7.dp.toPx(),
                        badgeTop + badgeHeight - 6.dp.toPx(),
                        paint,
                    )
                }

                // 2. Draw real-time body skeleton connections for detected person
                val skeletonColor = if (isFallWarning) Color(0xFFDC2626) else PulseTeal
                for ((startType, endType) in PoseMovementAnalyzer.SKELETON_CONNECTIONS) {
                    val a = landmarks[startType]
                    val b = landmarks[endType]
                    if (a != null && b != null) {
                        drawLine(
                            color = skeletonColor.copy(alpha = 0.9f),
                            start = Offset(a.x * w, a.y * h),
                            end = Offset(b.x * w, b.y * h),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }

                // 3. Draw tracked body joint keypoints
                for (pt in landmarks.values) {
                    val center = Offset(pt.x * w, pt.y * h)
                    drawCircle(
                        color = Color.White,
                        radius = 4.5.dp.toPx(),
                        center = center,
                    )
                    drawCircle(
                        color = skeletonColor,
                        radius = 2.5.dp.toPx(),
                        center = center,
                    )
                }
            }

            // Top-Left Badges: Live indicator + Lens name + Tracked Objects Count + Posture & Gesture Indicators
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isFallWarning) Color(0xFFDC2626) else Color.White.copy(alpha = 0.92f),
                    ) {
                        Text(
                            text = if (isFallWarning) "● Warning" else "● LIVE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isFallWarning) Color.White else Color(0xFF0F172A),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.6f),
                    ) {
                        Text(
                            text = if (isFrontCamera) "Front Camera (Facing You)" else "Rear Camera (Facing Room)",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                }

                // Real-time Action Indicators: Posture (Green/Blue/Red) and Hand Gesture (Orange)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (movement != DetectedMovement.IDLE && movement != DetectedMovement.NO_PERSON) {
                        val (pillBg, pillFg, pillDot) = when {
                            isFallWarning || movement == DetectedMovement.CONFIRMED_FALL -> Triple(Color(0xFFDC2626), Color.White, "⚠️")
                            movement == DetectedMovement.STANDING || movement == DetectedMovement.WALKING -> Triple(Color(0xFF059669), Color.White, "🟢")
                            else -> Triple(Color(0xFF2563EB), Color.White, "🔵")
                        }
                        Surface(
                            shape = CircleShape,
                            color = pillBg,
                        ) {
                            Text(
                                text = "$pillDot ${movement.notificationText}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = pillFg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }

                    if (handGesture != HandGesture.NONE) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFEA580C),
                        ) {
                            Text(
                                text = "✋ ${handGesture.notificationText}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                if (detectedObjects.isNotEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF065F46).copy(alpha = 0.85f),
                    ) {
                        Text(
                            text = "🎯 ${detectedObjects.size} Object${if (detectedObjects.size > 1) "s" else ""} Tracked",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFA7F3D0),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            // Top-Right Quick Camera Switch Button
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clickable { onSwitchCamera() },
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.6f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isFrontCamera) "🔄 Switch to Back" else "🔄 Switch to Front",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }

            // Bottom-Left Movement & Gesture Badge
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp),
                shape = RoundedCornerShape(8.dp),
                color = if (isFallWarning) Color(0xFFDC2626) else Color.Black.copy(alpha = 0.70f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val statusColor = when {
                        isFallWarning -> Color.White
                        movement == DetectedMovement.STANDING || movement == DetectedMovement.WALKING -> Color(0xFF34D399)
                        movement == DetectedMovement.SITTING || movement == DetectedMovement.KNEELING || movement == DetectedMovement.LYING_DOWN -> Color(0xFF60A5FA)
                        else -> Color.White
                    }
                    Text(
                        text = movement.headline,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = statusColor,
                    )
                    if (handGesture != HandGesture.NONE) {
                        Text(
                            text = "•",
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.6f),
                        )
                        Text(
                            text = handGesture.headline,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFDBA74),
                        )
                    }
                }
            }

            // Bottom-Right Timestamp Badge
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp),
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.65f),
            ) {
                Text(
                    text = timestamp,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        } else if (!hasCameraPermission) {
            // Permission Required Prompt Card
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
                    text = "Camera Permission Required",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Camera access is needed to capture live video frames, track objects and detect falls in real-time.",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                    lineHeight = 16.sp,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onRequestPermission,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Text(
                        text = "Grant Camera Permission",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
        } else {
            // Paused / Inactive State Card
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
                    text = cameraError ?: "Phone Camera Paused",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Select Front or Back camera and tap \"Start Phone Monitoring\" below to begin live object detection and fall watch.",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                    lineHeight = 16.sp,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onStartCamera,
                    colors = ButtonDefaults.buttonColors(containerColor = PulseTeal),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Text(
                        text = "Start Phone Monitoring",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

/**
 * Phone Camera Monitoring Controls Section.
 * Includes three explicit controls:
 * 1. Front Camera
 * 2. Back Camera
 * 3. Switch Camera
 * Plus the primary Start/Stop Phone Monitoring action button.
 */
@Composable
fun PhoneMonitoringControlsSection(
    isPhoneCameraActive: Boolean,
    isFrontCamera: Boolean,
    onStartCamera: () -> Unit,
    onStopCamera: () -> Unit,
    onSelectFrontCamera: () -> Unit,
    onSelectBackCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Control Row: Front Camera | Back Camera | Switch Camera
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Front Camera Button
            Surface(
                onClick = onSelectFrontCamera,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp)),
                shape = RoundedCornerShape(22.dp),
                color = if (isFrontCamera) PrimaryBlue else Color.White,
                shadowElevation = if (isFrontCamera) 2.dp else 1.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "👤 Front Camera",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isFrontCamera) Color.White else TextPrimary,
                    )
                }
            }

            // Back Camera Button
            Surface(
                onClick = onSelectBackCamera,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp)),
                shape = RoundedCornerShape(22.dp),
                color = if (!isFrontCamera) PrimaryBlue else Color.White,
                shadowElevation = if (!isFrontCamera) 2.dp else 1.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "📷 Back Camera",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (!isFrontCamera) Color.White else TextPrimary,
                    )
                }
            }

            // Switch Camera Toggle Button
            Surface(
                onClick = onSwitchCamera,
                modifier = Modifier
                    .weight(0.9f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp)),
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFFEAF1F8),
                shadowElevation = 0.5.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "🔄 Switch",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue,
                    )
                }
            }
        }

        // Primary Action: Start / Stop Phone Monitoring
        Button(
            onClick = {
                if (isPhoneCameraActive) onStopCamera() else onStartCamera()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isPhoneCameraActive) Color(0xFFEF4444) else PulseTeal,
            ),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                VideoCameraIcon(
                    modifier = Modifier.size(18.dp),
                    color = Color.White,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isPhoneCameraActive) "Stop Phone Monitoring" else "Start Phone Monitoring",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        }
    }
}

/**
 * Real-Time Human Pose, Body Position & Action Recognition Stream Card.
 * Displays real-time status chips for:
 * - Standing (Green)
 * - Walking (Green)
 * - Kneeling (Blue)
 * - Sitting (Blue)
 * - Lying Down (Blue)
 * - Right Hand Raised (Orange)
 * - Left Hand Raised (Orange)
 * - Both Hands Raised (Orange)
 * - Hands Lowered (Blue)
 * - Fall Detected (Red)
 * Plus live timeline of recent action notifications with camera lens attribution.
 */
@Composable
fun ActionRecognitionStreamCard(
    movement: DetectedMovement,
    handGesture: HandGesture,
    isPhoneCameraActive: Boolean,
    isFrontCamera: Boolean,
    personTrackingId: Int,
    confidence: Float,
    detectedObjects: List<DetectedObjectBox>,
    recentNotifications: List<LiveActionNotification>,
    fallDetectionState: FallDetectionState = FallDetectionState.NORMAL,
    torsoAngleDeg: Float = 0f,
    downwardVelocity: Float = 0f,
    hipVelocity: Float = 0f,
    shoulderVelocity: Float = 0f,
    hipCenter: Pair<Float, Float>? = null,
    visibleLandmarksCount: Int = 0,
    processedFramesCount: Long = 0L,
    estimatedFps: Float = 0f,
    fallConfidenceScore: Float = 0f,
    isDebugPanelExpanded: Boolean = true,
    onToggleDebugPanel: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardBorder),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header: Icon + Title + Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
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
                            AiFocusFrameIcon(
                                modifier = Modifier.size(20.dp),
                                color = PrimaryBlue,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Pose & Action Recognition",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        Text(
                            text = "33 Keypoints · Body Posture & Hand Gestures",
                            fontSize = 12.sp,
                            color = TextSecondary,
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = if (isPhoneCameraActive) Color(0xFFDCFCE7) else Color(0xFFF1F5F9),
                ) {
                    Text(
                        text = if (isPhoneCameraActive) "● Active AI" else "● Stopped",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isPhoneCameraActive) PulseTeal else TextSecondary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }

            // Real-Time AI Fall Debugging Telemetry Panel (Requirement 8)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF0F172A),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "🛠️ AI FALL DEBUGGING TELEMETRY",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF38BDF8),
                            letterSpacing = 0.5.sp,
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = when (fallDetectionState) {
                                FallDetectionState.FALL_CONFIRMED -> Color(0xFFDC2626)
                                FallDetectionState.FALL_IN_PROGRESS -> Color(0xFFEA580C)
                                FallDetectionState.FALL_SUSPECTED -> Color(0xFFD97706)
                                FallDetectionState.RECOVERY -> Color(0xFF2563EB)
                                FallDetectionState.NORMAL -> Color(0xFF059669)
                            },
                        ) {
                            Text(
                                text = "STATE: ${fallDetectionState.shortBadge}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.15f), thickness = 0.5.dp)

                    // Row 1: Posture, Torso Angle, Drop Velocity
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Body Posture", fontSize = 9.sp, color = Color.White.copy(alpha = 0.6f))
                            Text(movement.shortLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Torso Angle", fontSize = 9.sp, color = Color.White.copy(alpha = 0.6f))
                            Text(
                                "${torsoAngleDeg.toInt()}°",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (torsoAngleDeg >= 48f) Color(0xFFF87171) else Color(0xFF34D399),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Drop Velocity", fontSize = 9.sp, color = Color.White.copy(alpha = 0.6f))
                            Text(
                                "${String.format(Locale.ENGLISH, "%.2f", downwardVelocity)} /s",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (downwardVelocity >= 0.20f) Color(0xFFF87171) else Color.White,
                            )
                        }
                    }

                    // Row 2: Hip Center, Landmark Count, FPS
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Hip Center (X, Y)", fontSize = 9.sp, color = Color.White.copy(alpha = 0.6f))
                            val hipStr = hipCenter?.let {
                                "(${String.format(Locale.ENGLISH, "%.2f", it.first)}, ${String.format(Locale.ENGLISH, "%.2f", it.second)})"
                            } ?: "N/A"
                            Text(hipStr, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Landmarks Visible", fontSize = 9.sp, color = Color.White.copy(alpha = 0.6f))
                            Text(
                                "$visibleLandmarksCount / 13 (${(confidence * 100).toInt()}%)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (visibleLandmarksCount >= 5) Color(0xFF34D399) else Color(0xFFFBBF24),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Frames & FPS", fontSize = 9.sp, color = Color.White.copy(alpha = 0.6f))
                            Text(
                                "$processedFramesCount (${String.format(Locale.ENGLISH, "%.1f", estimatedFps)} FPS)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF38BDF8),
                            )
                        }
                    }

                    // Row 3: Tracking ID & Fall Confidence
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Person Tracking ID", fontSize = 9.sp, color = Color.White.copy(alpha = 0.6f))
                            Text("Person #$personTrackingId", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        Column(modifier = Modifier.weight(2f)) {
                            Text("Fall Confidence", fontSize = 9.sp, color = Color.White.copy(alpha = 0.6f))
                            val confDisplay = if (fallConfidenceScore > 0f) "${(fallConfidenceScore * 100).toInt()}%" else "0% (Standby)"
                            Text(
                                confDisplay,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (fallDetectionState == FallDetectionState.FALL_CONFIRMED) Color(0xFFF87171) else Color.White,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = OrbitLineColor, thickness = 1.dp)

            // Current Active Posture and Gesture Chips
            Text(
                text = "CURRENT RECOGNIZED ACTION",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = TextSecondary,
                letterSpacing = 0.5.sp,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Posture Chip
                val (postureBg, postureFg, postureBorder, postureLabel) = when (movement) {
                    DetectedMovement.CONFIRMED_FALL -> Quad(Color(0xFFFEE2E2), Color(0xFFDC2626), Color(0xFFDC2626), "⚠️ FALL DETECTED!")
                    DetectedMovement.POSSIBLE_FALL -> Quad(Color(0xFFFEF3C7), Color(0xFFD97706), Color(0xFFD97706), "⚠️ POSSIBLE FALL")
                    DetectedMovement.STANDING -> Quad(Color(0xFFECFDF5), Color(0xFF059669), Color(0xFF10B981), "🟢 PERSON STANDING")
                    DetectedMovement.WALKING -> Quad(Color(0xFFECFDF5), Color(0xFF059669), Color(0xFF10B981), "🟢 PERSON WALKING")
                    DetectedMovement.SITTING -> Quad(Color(0xFFEFF6FF), Color(0xFF2563EB), Color(0xFF3B82F6), "🔵 PERSON SITTING")
                    DetectedMovement.KNEELING -> Quad(Color(0xFFEFF6FF), Color(0xFF2563EB), Color(0xFF3B82F6), "🔵 PERSON KNEELING")
                    DetectedMovement.LYING_DOWN -> Quad(Color(0xFFEFF6FF), Color(0xFF2563EB), Color(0xFF3B82F6), "🔵 PERSON LYING DOWN")
                    DetectedMovement.BENDING -> Quad(Color(0xFFFFFBEB), Color(0xFFD97706), Color(0xFFF59E0B), "🟠 PERSON BENDING")
                    DetectedMovement.NO_PERSON -> Quad(Color(0xFFF8FAFC), TextSecondary, Color(0xFFCBD5E1), "⚪ NO PERSON")
                    DetectedMovement.IDLE -> Quad(Color(0xFFF8FAFC), TextSecondary, Color(0xFFCBD5E1), "⚪ IDLE")
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = postureBg,
                    border = BorderStroke(1.dp, postureBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "Body Posture",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = postureFg.copy(alpha = 0.8f),
                        )
                        Text(
                            text = postureLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = postureFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Gesture Chip
                val (gestureBg, gestureFg, gestureBorder, gestureLabel) = when (handGesture) {
                    HandGesture.RIGHT_RAISED -> Quad(Color(0xFFFFF7ED), Color(0xFFEA580C), Color(0xFFF97316), "✋ RIGHT HAND RAISED")
                    HandGesture.LEFT_RAISED -> Quad(Color(0xFFFFF7ED), Color(0xFFEA580C), Color(0xFFF97316), "✋ LEFT HAND RAISED")
                    HandGesture.BOTH_RAISED -> Quad(Color(0xFFFFF7ED), Color(0xFFEA580C), Color(0xFFF97316), "🙌 BOTH HANDS RAISED")
                    HandGesture.NONE -> Quad(Color(0xFFF8FAFC), TextSecondary, Color(0xFFCBD5E1), "👇 HANDS LOWERED")
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = gestureBg,
                    border = BorderStroke(1.dp, gestureBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "Hand Gesture",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = gestureFg.copy(alpha = 0.8f),
                        )
                        Text(
                            text = gestureLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = gestureFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Real-Time Notification Stream Log
            if (recentNotifications.isNotEmpty()) {
                HorizontalDivider(color = OrbitLineColor, thickness = 1.dp)

                Text(
                    text = "REAL-TIME ACTION NOTIFICATIONS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextSecondary,
                    letterSpacing = 0.5.sp,
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    recentNotifications.take(4).forEach { notif ->
                        val (chipBg, chipFg, chipDot) = when (notif.visualType) {
                            ActionVisualType.GREEN -> Triple(Color(0xFFECFDF5), Color(0xFF065F46), "🟢")
                            ActionVisualType.BLUE -> Triple(Color(0xFFEFF6FF), Color(0xFF1E40AF), "🔵")
                            ActionVisualType.ORANGE -> Triple(Color(0xFFFFF7ED), Color(0xFF9A3412), "🟠")
                            ActionVisualType.RED -> Triple(Color(0xFFFEE2E2), Color(0xFF991B1B), "🔴")
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = chipBg,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(text = chipDot, fontSize = 11.sp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = notif.actionText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = chipFg,
                                    )
                                }
                                Text(
                                    text = notif.timestamp,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = chipFg.copy(alpha = 0.75f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

/**
 * Camera Source Selector: Real CCTV IP Cameras only (Phone camera completely removed).
 * Replaced Phone Camera button with a prominent "+ Connect CCTV Camera" button and "Manage Cameras".
 */
@Composable
fun CctvCameraSelectorRow(
    cameras: List<CctvCamera>,
    selectedCameraId: String?,
    onSelectCctvCamera: (String) -> Unit,
    onAddCameraClick: () -> Unit,
    onManageCamerasClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "CAMERA SOURCE",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = TextTeal,
                letterSpacing = 0.5.sp,
            )

            Text(
                text = "Manage Cameras",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = PrimaryBlue,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onManageCamerasClick() }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }

        // Primary "+ Connect CCTV Camera" Action Button
        Surface(
            onClick = onAddCameraClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
            shape = RoundedCornerShape(23.dp),
            color = Color(0xFFEBF7F5),
            border = BorderStroke(1.dp, Color(0xFF99F6E4)),
            shadowElevation = 0.5.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VideoCameraIcon(
                    modifier = Modifier.size(18.dp),
                    color = PulseTeal,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "+ Connect CCTV Camera",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = PulseTeal,
                )
            }
        }

        // Dynamic Registered Camera Selection Chips
        if (cameras.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(cameras, key = { it.id }) { cam ->
                    val isSelected = (selectedCameraId == cam.id) || (selectedCameraId == null && cameras.first().id == cam.id)
                    val statusDotColor = when (cam.connectionStatus.uppercase()) {
                        "CONNECTED" -> PulseTeal
                        "ERROR" -> Color(0xFFDC2626)
                        else -> Color(0xFF94A3B8)
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isSelected) PrimaryBlue else Color.White,
                        shadowElevation = if (isSelected) 3.dp else 1.dp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onSelectCctvCamera(cam.id) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) Color.White else statusDotColor),
                            )
                            Text(
                                text = cam.cameraName.ifBlank { "CCTV ${cam.id}" },
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else TextPrimary,
                            )
                            Text(
                                text = "(${cam.roomName})",
                                fontSize = 11.sp,
                                color = if (isSelected) Color.White.copy(alpha = 0.8f) else TextSecondary,
                            )
                        }
                    }
                }
            }
        } else {
            // Honest Empty State
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFF8FAFC),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("ℹ", fontSize = 16.sp)
                    Text(
                        text = "No CCTV camera connected. Please connect your CCTV camera first.",
                        fontSize = 12.sp,
                        color = TextSecondary,
                        lineHeight = 16.sp,
                    )
                }
            }
        }
    }
}

/**
 * Live CCTV Stream Card:
 * - Plays actual live HLS stream from Python service via ExoPlayer when active and frames received.
 * - Displays actual camera name, room name, CONNECTED / DISCONNECTED, and LIVE badge only when active.
 * - Displays PRIVACY MODE ON placeholder when privacy mode is enabled.
 * - Fullscreen toggle button.
 * - Honest offline card with exact error message and test button.
 */
/**
 * Real-Time CCTV Live Video Stream Player:
 * - High-speed zero-latency MJPEG live frame streaming
 * - ExoPlayer fallback with correctly bound PlayerView
 * - Play / Pause and auto-reconnection controls
 * - Correct 16:9 aspect ratio scaling without distortion
 */
@OptIn(UnstableApi::class)
@Composable
fun CctvLiveVideoPlayer(
    playableUrl: String,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    onBufferingChange: (Boolean) -> Unit = {},
    onError: (String?) -> Unit = {},
) {
    val context = LocalContext.current
    var activeStreamUrl by remember(playableUrl) { mutableStateOf(playableUrl) }
    var triedFallbackStream2 by remember(playableUrl) { mutableStateOf(false) }

    val isRtsp = remember(activeStreamUrl) {
        activeStreamUrl.startsWith("rtsp://", ignoreCase = true)
    }
    val isMjpeg = remember(activeStreamUrl) {
        !isRtsp && (
            activeStreamUrl.contains("/mjpeg/", ignoreCase = true) ||
            activeStreamUrl.contains("type=mjpeg", ignoreCase = true) ||
            activeStreamUrl.contains(".mjpg", ignoreCase = true) ||
            activeStreamUrl.contains("stream.php", ignoreCase = true)
        )
    }

    if (isMjpeg) {
        var currentBitmap by remember { mutableStateOf<Bitmap?>(null) }

        LaunchedEffect(activeStreamUrl, isPlaying) {
            if (!isPlaying || activeStreamUrl.isBlank()) {
                onBufferingChange(false)
                return@LaunchedEffect
            }

            onBufferingChange(true)
            onError(null)

            withContext(Dispatchers.IO) {
                val client = OkHttpClient.Builder()
                    .connectTimeout(8, TimeUnit.SECONDS)
                    .readTimeout(0, TimeUnit.SECONDS)
                    .build()

                var retryCount = 0
                while (isActive && isPlaying && retryCount < 10) {
                    try {
                        val request = Request.Builder()
                            .url(activeStreamUrl)
                            .addHeader("ngrok-skip-browser-warning", "true")
                            .addHeader("User-Agent", "SafeFallAndroid/1.0")
                            .build()

                        client.newCall(request).execute().use { response ->
                            if (!response.isSuccessful) {
                                withContext(Dispatchers.Main) {
                                    onError("Stream error (HTTP ${response.code})")
                                    onBufferingChange(false)
                                }
                                return@use
                            }

                            val stream: InputStream = response.body?.byteStream() ?: return@use
                            val buffer = ByteArray(16384)
                            val frameBuffer = ByteArrayOutputStream()
                            var inFrame = false
                            var prevByte = 0

                            withContext(Dispatchers.Main) {
                                onBufferingChange(false)
                                onError(null)
                            }

                            while (isActive && isPlaying) {
                                val bytesRead = stream.read(buffer)
                                if (bytesRead == -1) break

                                for (i in 0 until bytesRead) {
                                    val b = buffer[i].toInt() and 0xFF

                                    // JPEG Start Of Image: 0xFF 0xD8
                                    if (!inFrame) {
                                        if (prevByte == 0xFF && b == 0xD8) {
                                            inFrame = true
                                            frameBuffer.reset()
                                            frameBuffer.write(0xFF)
                                            frameBuffer.write(0xD8)
                                        }
                                    } else {
                                        frameBuffer.write(b)
                                        // JPEG End Of Image: 0xFF 0xD9
                                        if (prevByte == 0xFF && b == 0xD9) {
                                            inFrame = false
                                            val jpegBytes = frameBuffer.toByteArray()
                                            val bmp = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
                                            if (bmp != null) {
                                                withContext(Dispatchers.Main) {
                                                    currentBitmap = bmp
                                                    retryCount = 0
                                                }
                                            }
                                        }
                                    }
                                    prevByte = b
                                }
                            }
                        }
                    } catch (e: Exception) {
                        if (isActive && isPlaying) {
                            retryCount++
                            kotlinx.coroutines.delay(1000L)
                        }
                    }
                }
            }
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            val bmp = currentBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Live CCTV Footage",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    } else {
        val exoPlayer = remember(context, activeStreamUrl) {
            val builder = ExoPlayer.Builder(context)

            if (isRtsp) {
                // Real-Time RTSP direct camera streaming (Tapo C200 / ONVIF IP camera)
                val rtspMediaSource = RtspMediaSource.Factory()
                    .setForceUseRtpTcp(true)
                    .setTimeoutMs(10000)
                    .createMediaSource(MediaItem.fromUri(activeStreamUrl))

                builder.build().apply {
                    setMediaSource(rtspMediaSource)
                    playWhenReady = isPlaying
                    addListener(object : Player.Listener {
                        override fun onPlaybackStateChanged(playbackState: Int) {
                            onBufferingChange(playbackState == Player.STATE_BUFFERING)
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            if (!triedFallbackStream2 && activeStreamUrl.contains("/stream1", ignoreCase = true)) {
                                triedFallbackStream2 = true
                                activeStreamUrl = activeStreamUrl.replace("/stream1", "/stream2", ignoreCase = true)
                                return
                            }
                            onBufferingChange(false)
                            onError("RTSP stream error: ${error.localizedMessage ?: "Connection dropped"}")
                        }
                    })
                    prepare()
                }
            } else {
                val okHttpClient = OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .addInterceptor { chain ->
                        val newReq = chain.request().newBuilder()
                            .addHeader("ngrok-skip-browser-warning", "true")
                            .build()
                        chain.proceed(newReq)
                    }
                    .build()

                val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
                val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

                builder.setMediaSourceFactory(mediaSourceFactory)
                    .build()
                    .apply {
                        setMediaItem(MediaItem.fromUri(activeStreamUrl))
                        playWhenReady = isPlaying
                        addListener(object : Player.Listener {
                            override fun onPlaybackStateChanged(playbackState: Int) {
                                onBufferingChange(playbackState == Player.STATE_BUFFERING)
                            }

                            override fun onPlayerError(error: PlaybackException) {
                                onBufferingChange(false)
                                onError("Stream error: ${error.localizedMessage ?: "Connection dropped"}")
                            }
                        })
                        prepare()
                    }
            }
        }

        DisposableEffect(exoPlayer) {
            onDispose {
                exoPlayer.release()
            }
        }

        LaunchedEffect(isPlaying) {
            exoPlayer.playWhenReady = isPlaying
        }

        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    this.player = exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            update = { view ->
                if (view.player != exoPlayer) {
                    view.player = exoPlayer
                }
            },
            modifier = modifier.fillMaxSize(),
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
fun LiveCctvStreamCard(
    camera: CctvCamera?,
    timestamp: String,
    monitoringStatus: CctvMonitoringStatus,
    isFramesReceived: Boolean,
    isPrivacyModeOn: Boolean,
    cameraError: String?,
    fps: Int,
    resolution: String,
    isTestingConnection: Boolean,
    onTestConnection: () -> Unit,
    onEditCamera: () -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val playableUrl = remember(camera?.liveStreamUrl, camera?.id, camera?.directRtspUrl, camera?.stream1Url, camera?.stream2Url, camera?.preferredStream) {
        camera?.liveStreamUrl?.let { CctvRepository.resolvePlayableStreamUrl(it, camera.id, camera) }
            ?: CctvRepository.resolvePlayableStreamUrl("", camera?.id ?: "", camera)
    }

    var isStreamPlaying by remember { mutableStateOf(true) }
    var isPlayerBuffering by remember { mutableStateOf(false) }
    var playerError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(monitoringStatus, playableUrl) {
        playerError = null
    }
    val effectiveError = cameraError ?: playerError

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(256.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF0F172A)),
    ) {
        val isLiveFeedActive = camera != null &&
                monitoringStatus == CctvMonitoringStatus.ACTIVE &&
                isFramesReceived &&
                !isPrivacyModeOn &&
                playableUrl.isNotBlank() &&
                playerError == null

        when {
            // Case 1: Privacy Mode is ON
            isPrivacyModeOn -> {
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
                        modifier = Modifier.size(52.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            ShieldCheckIcon(modifier = Modifier.size(28.dp), color = PulseTeal)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "PRIVACY MODE ON",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        letterSpacing = 0.5.sp,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "CCTV video processing and recording paused for privacy.",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // Case 2: Active CCTV Live Video Feed with MJPEG / ExoPlayer
            isLiveFeedActive -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    CctvLiveVideoPlayer(
                        playableUrl = playableUrl,
                        isPlaying = isStreamPlaying,
                        modifier = Modifier.fillMaxSize(),
                        onBufferingChange = { isPlayerBuffering = it },
                        onError = { playerError = it },
                    )

                    if (isPlayerBuffering) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                color = PulseTeal,
                                modifier = Modifier.size(36.dp),
                                strokeWidth = 3.dp,
                            )
                        }
                    }

                    if (!isStreamPlaying) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.60f))
                                .clickable { isStreamPlaying = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.2f),
                                    modifier = Modifier.size(54.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("▶", fontSize = 24.sp, color = Color.White)
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "LIVE STREAM PAUSED",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                                Text(
                                    text = "Tap anywhere to resume",
                                    fontSize = 10.sp,
                                    color = Color.White.copy(alpha = 0.7f),
                                )
                            }
                        }
                    }
                }
            }

            // Case 3: Offline / Paused / Unregistered State (No Fake Video)
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFF1E293B), Color(0xFF0F172A)),
                            ),
                        )
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            VideoCameraIcon(
                                modifier = Modifier.size(24.dp),
                                color = if (effectiveError != null) Color(0xFFF87171) else Color.White,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = when {
                            camera == null -> "No CCTV Camera Connected"
                            monitoringStatus == CctvMonitoringStatus.CONNECTING -> "Connecting to CCTV Stream..."
                            effectiveError != null -> "${camera.cameraName} Disconnected"
                            monitoringStatus == CctvMonitoringStatus.PAUSED -> "${camera.cameraName} Paused"
                            monitoringStatus == CctvMonitoringStatus.STOPPED -> "${camera.cameraName} Ready"
                            else -> "${camera.cameraName} Ready"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = when {
                            effectiveError != null -> effectiveError
                            camera == null -> "Please connect your CCTV camera first to view live footage."
                            monitoringStatus == CctvMonitoringStatus.CONNECTING -> "Verifying RTSP stream & live frames..."
                            monitoringStatus == CctvMonitoringStatus.PAUSED -> "Monitoring paused. Tap RESUME MONITORING below."
                            else -> "RTSP: ${camera.rtspUrlMasked.ifBlank { "${camera.ipAddress}:${camera.port}" }} · Tap ENABLE CCTV MONITORING"
                        },
                        fontSize = 11.sp,
                        color = if (effectiveError != null) Color(0xFFFCA5A5) else Color.White.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (camera != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onTestConnection,
                                enabled = !isTestingConnection,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PrimaryBlue,
                                ),
                                modifier = Modifier.height(34.dp),
                            ) {
                                if (isTestingConnection) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Testing...", fontSize = 11.sp)
                                } else {
                                    Text("Test Connection", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            Button(
                                onClick = onEditCamera,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White.copy(alpha = 0.15f),
                                ),
                                modifier = Modifier.height(34.dp),
                            ) {
                                Text("Edit Camera", fontSize = 11.sp, color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Top-Left Status Pill (Shows LIVE only when actual frames received & active, else CONNECTED or DISCONNECTED)
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .widthIn(max = 170.dp),
            shape = CircleShape,
            color = when {
                isPrivacyModeOn -> Color(0xFF475569)
                isLiveFeedActive -> PulseTeal
                cameraError != null -> Color(0xFFDC2626)
                monitoringStatus == CctvMonitoringStatus.PAUSED -> Color(0xFFD97706)
                camera?.connectionStatus.equals("CONNECTED", ignoreCase = true) -> Color(0xFF0284C7)
                else -> Color(0xFFDC2626)
            },
        ) {
            val badgeLabel = when {
                isPrivacyModeOn -> "● PRIVACY ON"
                isLiveFeedActive -> "● LIVE · ${camera?.roomName ?: "Living room"}"
                cameraError != null -> "● DISCONNECTED · ${camera?.roomName ?: "CCTV"}"
                monitoringStatus == CctvMonitoringStatus.PAUSED -> "● PAUSED · ${camera?.roomName ?: "Living room"}"
                camera?.connectionStatus.equals("CONNECTED", ignoreCase = true) -> "● CONNECTED · ${camera?.roomName}"
                camera != null -> "● DISCONNECTED · ${camera.roomName}"
                else -> "● NO CAMERA"
            }
            Text(
                text = badgeLabel,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }

        // Top-Right Live Controls: Play/Pause, Reconnect & Fullscreen Action Buttons
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (isLiveFeedActive) {
                // Play / Pause Button
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { isStreamPlaying = !isStreamPlaying },
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                ) {
                    Text(
                        text = if (isStreamPlaying) "⏸ Pause" else "▶ Play",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }

                // Reconnect Button
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            playerError = null
                            isStreamPlaying = false
                            isStreamPlaying = true
                            onTestConnection()
                        },
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                ) {
                    Text(
                        text = "⟳ Reconnect",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }
            }

            // Fullscreen Button
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onToggleFullscreen() },
                shape = RoundedCornerShape(10.dp),
                color = Color.White.copy(alpha = 0.92f),
            ) {
                Text(
                    text = "⛶ Fullscreen",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryBlue,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                )
            }
        }

        // Bottom-Left Info Pill (Resolution & FPS or IP Address)
        if (camera != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
                    .widthIn(max = 210.dp),
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.65f),
            ) {
                Text(
                    text = "${camera.cameraName} · ${if (isLiveFeedActive) "$resolution @ $fps fps" else "${camera.ipAddress}:${camera.port}"}",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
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

/**
 * Functional Monitoring Controls Card:
 * - ENABLE CCTV MONITORING
 * - PAUSE MONITORING
 * - RESUME MONITORING
 * - STOP MONITORING
 * - PRIVACY MODE TOGGLE
 */
@Composable
fun CctvMonitoringControlsSection(
    monitoringStatus: CctvMonitoringStatus,
    isPrivacyModeOn: Boolean,
    isVerifyingStream: Boolean,
    onEnableMonitoring: () -> Unit,
    onPauseMonitoring: () -> Unit,
    onResumeMonitoring: () -> Unit,
    onStopMonitoring: () -> Unit,
    onTogglePrivacyMode: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Main Monitoring Action Buttons
        when (monitoringStatus) {
            CctvMonitoringStatus.STOPPED -> {
                Button(
                    onClick = onEnableMonitoring,
                    enabled = !isVerifyingStream,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(26.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryBlue,
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                ) {
                    if (isVerifyingStream) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "CONNECTING & VERIFYING STREAM...",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    } else {
                        VideoCameraIcon(modifier = Modifier.size(20.dp), color = Color.White)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "ENABLE CCTV MONITORING",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            letterSpacing = 0.5.sp,
                        )
                    }
                }
            }

            CctvMonitoringStatus.CONNECTING -> {
                Button(
                    onClick = { },
                    enabled = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(26.dp),
                    colors = ButtonDefaults.buttonColors(
                        disabledContainerColor = PrimaryBlue.copy(alpha = 0.85f),
                    ),
                ) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.5.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "VERIFYING CCTV STREAM...",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }

            CctvMonitoringStatus.ACTIVE -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // PAUSE MONITORING
                    Button(
                        onClick = onPauseMonitoring,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFF1F5F9),
                        ),
                    ) {
                        Text(
                            text = "PAUSE",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    // STOP MONITORING
                    Button(
                        onClick = onStopMonitoring,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFEE2E2),
                        ),
                    ) {
                        Text(
                            text = "STOP",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFDC2626),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            CctvMonitoringStatus.PAUSED -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // RESUME MONITORING
                    Button(
                        onClick = onResumeMonitoring,
                        enabled = !isVerifyingStream,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFDCFCE7),
                        ),
                    ) {
                        if (isVerifyingStream) {
                            CircularProgressIndicator(color = PulseTeal, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = "RESUME",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = PulseTeal,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    // STOP MONITORING
                    Button(
                        onClick = onStopMonitoring,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFEE2E2),
                        ),
                    ) {
                        Text(
                            text = "STOP",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFDC2626),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        // Privacy Mode Control Banner
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            border = BorderStroke(1.dp, CardBorder),
            shadowElevation = 2.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isPrivacyModeOn) Color(0xFFDCFCE7) else TagBackground,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            ShieldCheckIcon(
                                modifier = Modifier.size(18.dp),
                                color = if (isPrivacyModeOn) PulseTeal else PrimaryBlue,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (isPrivacyModeOn) "PRIVACY MODE ON" else "Privacy Mode",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isPrivacyModeOn) PulseTeal else TextPrimary,
                        )
                        Text(
                            text = if (isPrivacyModeOn) "Video processing and recording paused" else "Pauses CCTV video processing when enabled",
                            fontSize = 11.sp,
                            color = TextSecondary,
                        )
                    }
                }

                Switch(
                    checked = isPrivacyModeOn,
                    onCheckedChange = onTogglePrivacyMode,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = PulseTeal,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = Color(0xFFCBD5E1),
                    ),
                )
            }
        }
    }
}

/**
 * Fullscreen CCTV Live Video Dialog
 */
@OptIn(UnstableApi::class)
@Composable
fun FullscreenCctvDialog(
    camera: CctvCamera?,
    playableUrl: String,
    onDismiss: () -> Unit,
) {
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(false) }
    var streamError by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            if (playableUrl.isNotBlank()) {
                CctvLiveVideoPlayer(
                    playableUrl = playableUrl,
                    isPlaying = isPlaying,
                    modifier = Modifier.fillMaxSize(),
                    onBufferingChange = { isBuffering = it },
                    onError = { streamError = it },
                )

                if (isBuffering) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = PulseTeal)
                    }
                }
            }

            // Top Bar Overlay with Camera Info, Play/Pause, Reconnect & Exit
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "● LIVE · ${camera?.cameraName ?: "tapo"} (${camera?.roomName ?: "Living room"})",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Play / Pause
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { isPlaying = !isPlaying },
                    ) {
                        Text(
                            text = if (isPlaying) "⏸ Pause" else "▶ Play",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }

                    // Exit
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onDismiss() },
                    ) {
                        Text(
                            text = "✕ Exit",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Add / Edit CCTV Camera Dialog with exact requested fields:
 * - Camera Name
 * - Room Name
 * - Camera IP Address
 * - RTSP Port (default 554)
 * - Username
 * - Password
 * - RTSP Stream URL
 * Example: rtsp://username:password@192.168.1.100:554/stream1
 */
@Composable
fun AddEditCctvCameraDialog(
    camera: CctvCamera? = null,
    isTesting: Boolean = false,
    testResult: CctvTestResult? = null,
    onTestConnection: (ip: String, port: Int, user: String, pass: String, rtsp: String, path: String) -> Unit,
    onSaveCamera: (name: String, room: String, desc: String, ip: String, port: Int, user: String, pass: String, path: String, rtsp: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var cameraName by remember { mutableStateOf(camera?.cameraName.orEmpty()) }
    var roomName by remember { mutableStateOf(camera?.roomName.orEmpty().ifBlank { "Living room" }) }
    var description by remember { mutableStateOf(camera?.description.orEmpty()) }
    var ipAddress by remember { mutableStateOf(camera?.ipAddress.orEmpty()) }
    var portText by remember { mutableStateOf(camera?.port?.takeIf { it > 0 }?.toString() ?: "554") }
    var username by remember { mutableStateOf(camera?.username.orEmpty()) }
    var password by remember { mutableStateOf(camera?.password.orEmpty()) }
    var showPassword by remember { mutableStateOf(false) }
    var streamPath by remember {
        mutableStateOf(
            when {
                camera?.preferredStream?.equals("stream2", ignoreCase = true) == true -> "stream2"
                camera?.rtspUrl?.contains("/stream2", ignoreCase = true) == true -> "stream2"
                else -> "stream1"
            },
        )
    }
    var rtspUrl by remember { mutableStateOf(camera?.directRtspUrl?.ifBlank { camera.rtspUrlMasked }.orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val inputTextColor = Color(0xFF000000)
    val labelAndPlaceholderColor = Color(0xFF424242)

    val cctvTextFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = inputTextColor,
        unfocusedTextColor = inputTextColor,
        disabledTextColor = inputTextColor.copy(alpha = 0.6f),
        errorTextColor = inputTextColor,
        focusedContainerColor = Color.White,
        unfocusedContainerColor = Color.White,
        disabledContainerColor = Color.White,
        errorContainerColor = Color.White,
        cursorColor = inputTextColor,
        errorCursorColor = Color(0xFFDC2626),
        focusedBorderColor = PrimaryBlue,
        unfocusedBorderColor = Color(0xFFCBD5E1),
        disabledBorderColor = Color(0xFFE2E8F0),
        errorBorderColor = Color(0xFFDC2626),
        focusedLabelColor = labelAndPlaceholderColor,
        unfocusedLabelColor = labelAndPlaceholderColor,
        disabledLabelColor = labelAndPlaceholderColor.copy(alpha = 0.6f),
        errorLabelColor = Color(0xFFDC2626),
        focusedPlaceholderColor = labelAndPlaceholderColor,
        unfocusedPlaceholderColor = labelAndPlaceholderColor,
        disabledPlaceholderColor = labelAndPlaceholderColor.copy(alpha = 0.6f),
        errorPlaceholderColor = labelAndPlaceholderColor,
    )

    val cctvInputTextStyle = TextStyle(
        color = inputTextColor,
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = Color.White,
            contentColor = inputTextColor,
            shadowElevation = 8.dp,
        ) {
            CompositionLocalProvider(LocalContentColor provides inputTextColor) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = if (camera == null) "CONNECT CCTV CAMERA" else "EDIT CCTV CAMERA",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextTeal,
                                letterSpacing = 0.5.sp,
                            )
                            Text(
                                text = if (camera == null) "Add Real IP/RTSP Camera" else "Update Camera Settings",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = inputTextColor,
                            )
                        }

                        Text(
                            text = "✕",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = labelAndPlaceholderColor,
                            modifier = Modifier
                                .clickable { onDismiss() }
                                .padding(4.dp),
                        )
                    }

                    HorizontalDivider(color = OrbitLineColor, thickness = 1.dp)

                    // Input: Camera Name
                    OutlinedTextField(
                        value = cameraName,
                        onValueChange = { cameraName = it; validationError = null },
                        label = { Text("Camera Name *", color = labelAndPlaceholderColor) },
                        placeholder = { Text("e.g. Living Room Cam 1", color = labelAndPlaceholderColor) },
                        singleLine = true,
                        textStyle = cctvInputTextStyle,
                        colors = cctvTextFieldColors,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )

                    // Input: Room Name
                    OutlinedTextField(
                        value = roomName,
                        onValueChange = { roomName = it; validationError = null },
                        label = { Text("Room Name *", color = labelAndPlaceholderColor) },
                        placeholder = { Text("e.g. Living room, Hallway, Bedroom", color = labelAndPlaceholderColor) },
                        singleLine = true,
                        textStyle = cctvInputTextStyle,
                        colors = cctvTextFieldColors,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )

                    // Row: Camera IP Address & RTSP Port
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = ipAddress,
                            onValueChange = { ipAddress = it; validationError = null },
                            label = { Text("Camera IP Address *", color = labelAndPlaceholderColor) },
                            placeholder = { Text("192.168.1.100", color = labelAndPlaceholderColor) },
                            singleLine = true,
                            textStyle = cctvInputTextStyle,
                            colors = cctvTextFieldColors,
                            modifier = Modifier.weight(2f),
                            shape = RoundedCornerShape(12.dp),
                        )

                        OutlinedTextField(
                            value = portText,
                            onValueChange = { portText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("RTSP Port", color = labelAndPlaceholderColor) },
                            placeholder = { Text("554", color = labelAndPlaceholderColor) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            textStyle = cctvInputTextStyle,
                            colors = cctvTextFieldColors,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                        )
                    }

                    // Row: Username & Password
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text("Username", color = labelAndPlaceholderColor) },
                            placeholder = { Text("admin", color = labelAndPlaceholderColor) },
                            singleLine = true,
                            textStyle = cctvInputTextStyle,
                            colors = cctvTextFieldColors,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Camera Password *", color = labelAndPlaceholderColor) },
                            placeholder = { Text("••••••••", color = labelAndPlaceholderColor) },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                Text(
                                    text = if (showPassword) "Hide" else "Show",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryBlue,
                                    modifier = Modifier
                                        .clickable { showPassword = !showPassword }
                                        .padding(end = 8.dp),
                                )
                            },
                            singleLine = true,
                            textStyle = cctvInputTextStyle,
                            colors = cctvTextFieldColors,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                        )
                    }

                    // Tapo Dual Stream Selector (stream1 vs stream2)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "RTSP Stream Path (TP-Link Tapo C200)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = labelAndPlaceholderColor,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        streamPath = "stream1"
                                        if (rtspUrl.contains("/stream2")) {
                                            rtspUrl = rtspUrl.replace("/stream2", "/stream1")
                                        }
                                    },
                                shape = RoundedCornerShape(10.dp),
                                color = if (streamPath == "stream1") PrimaryBlue else Color(0xFFF1F5F9),
                                border = BorderStroke(1.dp, if (streamPath == "stream1") PrimaryBlue else Color(0xFFCBD5E1)),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "stream1 (1080p Main)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (streamPath == "stream1") Color.White else inputTextColor,
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        streamPath = "stream2"
                                        if (rtspUrl.contains("/stream1")) {
                                            rtspUrl = rtspUrl.replace("/stream1", "/stream2")
                                        }
                                    },
                                shape = RoundedCornerShape(10.dp),
                                color = if (streamPath == "stream2") PrimaryBlue else Color(0xFFF1F5F9),
                                border = BorderStroke(1.dp, if (streamPath == "stream2") PrimaryBlue else Color(0xFFCBD5E1)),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "stream2 (360p Sub/Fast)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (streamPath == "stream2") Color.White else inputTextColor,
                                    )
                                }
                            }
                        }
                    }

                    // Input: RTSP Stream URL
                    OutlinedTextField(
                        value = rtspUrl,
                        onValueChange = { rtspUrl = it },
                        label = { Text("RTSP Stream URL (Auto-generated or custom)", color = labelAndPlaceholderColor) },
                        placeholder = { Text("rtsp://admin:pass@192.168.1.100:554/stream1", color = labelAndPlaceholderColor) },
                        singleLine = true,
                        textStyle = cctvInputTextStyle,
                        colors = cctvTextFieldColors,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )

                    Text(
                        text = "Example: rtsp://username:password@192.168.1.39:554/stream1",
                        fontSize = 11.sp,
                        color = labelAndPlaceholderColor,
                        modifier = Modifier.padding(start = 4.dp),
                    )

                    // Input: Description
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Camera Description (Optional)", color = labelAndPlaceholderColor) },
                        placeholder = { Text("e.g. Living room Tapo C200 CCTV", color = labelAndPlaceholderColor) },
                        maxLines = 2,
                        textStyle = cctvInputTextStyle,
                        colors = cctvTextFieldColors,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )

                    // Validation Error display
                    if (validationError != null) {
                        Text(
                            text = "⚠ $validationError",
                            color = Color(0xFFDC2626),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                // Connection Test Banner / Result
                if (testResult != null) {
                    val isSuccess = testResult.success && (testResult.framesReceived || testResult.clientReachable)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSuccess) Color(0xFFDCFCE7) else Color(0xFFFEE2E2),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (isSuccess) {
                                    if (testResult.framesReceived) "✓ Connection & Real Video Frames Verified!"
                                    else "✓ Tapo Camera Reachable on Home Wi-Fi!"
                                } else "✕ Connection Failed",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSuccess) PulseTeal else Color(0xFFDC2626),
                            )
                            Text(
                                text = testResult.message,
                                fontSize = 11.sp,
                                color = if (isSuccess) Color(0xFF166534) else Color(0xFF991B1B),
                            )
                            if (testResult.resolution.isNotBlank()) {
                                Text(
                                    text = "Video: ${testResult.resolution} · ${testResult.fps} FPS · ${testResult.streamUsed.uppercase()}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PulseTeal,
                                )
                            }
                        }
                    }
                }

                // Action Buttons Row: Test Connection & Save
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Test Button
                    Button(
                        onClick = {
                            if (ipAddress.isBlank() && rtspUrl.isBlank()) {
                                validationError = "IP Address or RTSP URL is required to test."
                                return@Button
                            }
                            val p = portText.toIntOrNull() ?: 554
                            onTestConnection(ipAddress.trim(), p, username.trim(), password.trim(), rtspUrl.trim(), streamPath.trim())
                        },
                        enabled = !isTesting,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(23.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TagBackground,
                        ),
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(
                                color = PrimaryBlue,
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Testing...", color = PrimaryBlue, fontSize = 12.sp)
                        } else {
                            Text("Test Connection", color = PrimaryBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Save Button
                    Button(
                        onClick = {
                            if (cameraName.isBlank()) {
                                validationError = "Camera name is required."
                                return@Button
                            }
                            if (ipAddress.isBlank() && rtspUrl.isBlank()) {
                                validationError = "Camera IP address or RTSP URL is required."
                                return@Button
                            }
                            val port = portText.toIntOrNull() ?: 554
                            onSaveCamera(
                                cameraName.trim(),
                                roomName.trim(),
                                description.trim(),
                                ipAddress.trim(),
                                port,
                                username.trim(),
                                password.trim(),
                                streamPath.trim(),
                                rtspUrl.trim(),
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(23.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryBlue,
                        ),
                    ) {
                        Text("Save Camera", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            }
        }
    }
}

/**
 * Manage CCTV Cameras Dialog
 */
@Composable
fun ManageCctvCamerasDialog(
    cameras: List<CctvCamera>,
    onAddCamera: () -> Unit,
    onEditCamera: (CctvCamera) -> Unit,
    onDeleteCamera: (String) -> Unit,
    onTestCamera: (CctvCamera) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = Color.White,
            contentColor = Color(0xFF000000),
            shadowElevation = 8.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "REGISTERED CCTV CAMERAS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextTeal,
                            letterSpacing = 0.5.sp,
                        )
                        Text(
                            text = "Manage Cameras (${cameras.size})",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF000000),
                        )
                    }

                    Text(
                        text = "✕",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF424242),
                        modifier = Modifier
                            .clickable { onDismiss() }
                            .padding(4.dp),
                    )
                }

                HorizontalDivider(color = OrbitLineColor, thickness = 1.dp)

                if (cameras.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "No CCTV camera connected. Please connect your CCTV camera first.",
                            fontSize = 13.sp,
                            color = Color(0xFF424242),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onAddCamera,
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        ) {
                            Text("+ Connect CCTV Camera", fontSize = 12.sp, color = Color.White)
                        }
                    }
                } else {
                    cameras.forEach { cam ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFFF8FAFC),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cam.cameraName,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF000000),
                                        )
                                        Text(
                                            text = "${cam.roomName} · ${cam.ipAddress}:${cam.port}",
                                            fontSize = 12.sp,
                                            color = Color(0xFF424242),
                                        )
                                    }

                                    val badgeColor = when (cam.connectionStatus.uppercase()) {
                                        "CONNECTED" -> PulseTeal
                                        "ERROR" -> Color(0xFFDC2626)
                                        else -> Color(0xFF94A3B8)
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = badgeColor.copy(alpha = 0.15f),
                                    ) {
                                        Text(
                                            text = "● ${cam.connectionStatus}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = badgeColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }

                                if (cam.lastError.isNotBlank()) {
                                    Text(
                                        text = "Status: ${cam.lastError}",
                                        fontSize = 11.sp,
                                        color = Color(0xFFDC2626),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextButton(onClick = { onTestCamera(cam) }) {
                                        Text("Test", fontSize = 12.sp, color = PrimaryBlue)
                                    }
                                    TextButton(onClick = { onEditCamera(cam) }) {
                                        Text("Edit", fontSize = 12.sp, color = Color(0xFF000000))
                                    }
                                    TextButton(onClick = { onDeleteCamera(cam.id) }) {
                                        Text("Delete", fontSize = 12.sp, color = Color(0xFFDC2626))
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onAddCamera,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    ) {
                        Text("+ Connect Another Camera", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}
