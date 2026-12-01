package com.example.simats.ui.monitoring

import android.content.Context
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.simats.data.repository.FallEvidenceManager
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.DetectedObject
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.ObjectDetector
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseDetector
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

enum class FallDetectionState(val label: String, val shortBadge: String) {
    NORMAL("Normal", "NORMAL"),
    FALL_SUSPECTED("Fall Suspected", "SUSPECTED"),
    FALL_IN_PROGRESS("Fall In Progress", "IN PROGRESS"),
    FALL_CONFIRMED("Fall Confirmed", "CONFIRMED"),
    RECOVERY("Recovery", "RECOVERY"),
}

enum class DetectedMovement(
    val headline: String,
    val shortLabel: String,
    val notificationText: String,
    val visualType: ActionVisualType,
) {
    IDLE("Monitoring paused", "Paused", "MONITORING PAUSED", ActionVisualType.BLUE),
    NO_PERSON("No person detected", "No Person", "NO PERSON DETECTED", ActionVisualType.BLUE),
    STANDING("Person detected · Standing", "Standing", "PERSON STANDING", ActionVisualType.GREEN),
    WALKING("Person detected · Walking", "Walking", "PERSON WALKING", ActionVisualType.GREEN),
    SITTING("Person detected · Sitting", "Sitting", "PERSON SITTING", ActionVisualType.BLUE),
    KNEELING("Person detected · Kneeling", "Kneeling", "PERSON KNEELING", ActionVisualType.BLUE),
    LYING_DOWN("Person detected · Lying down", "Lying down", "PERSON LYING DOWN", ActionVisualType.BLUE),
    BENDING("Person detected · Bending", "Bending", "PERSON BENDING", ActionVisualType.BLUE),
    POSSIBLE_FALL("Warning · Possible fall detected", "Possible Fall", "PERSON FALLING", ActionVisualType.RED),
    CONFIRMED_FALL("Warning · Fall confirmed", "Fall Detected", "FALL DETECTED!", ActionVisualType.RED),
}

enum class HandGesture(
    val headline: String,
    val shortLabel: String,
    val notificationText: String,
    val visualType: ActionVisualType,
) {
    NONE("Hands lowered", "Hands Lowered", "HAND LOWERED", ActionVisualType.BLUE),
    RIGHT_RAISED("Right hand raised", "Right Raised", "RIGHT HAND RAISED", ActionVisualType.ORANGE),
    LEFT_RAISED("Left hand raised", "Left Raised", "LEFT HAND RAISED", ActionVisualType.ORANGE),
    BOTH_RAISED("Both hands raised", "Both Raised", "BOTH HANDS RAISED", ActionVisualType.ORANGE),
}

enum class ActionVisualType {
    GREEN,   // Standing, Walking
    BLUE,    // Sitting, Kneeling, Lying down, Paused
    ORANGE,  // Hand gestures
    RED,     // Fall detected
}

data class LiveActionNotification(
    val id: String = UUID.randomUUID().toString(),
    val actionText: String,
    val visualType: ActionVisualType,
    val timestamp: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

data class NormalizedLandmarkPoint(
    val type: Int,
    val x: Float, // 0f..1f
    val y: Float, // 0f..1f
    val likelihood: Float,
)

data class NormalizedRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

data class DetectedObjectBox(
    val trackingId: Int? = null,
    val label: String,
    val confidence: Float,
    val boundingBox: NormalizedRect,
    val isFallenPerson: Boolean = false,
)

data class PoseAnalysisResult(
    val movement: DetectedMovement,
    val handGesture: HandGesture = HandGesture.NONE,
    val confidence: Float,
    val landmarks: Map<Int, NormalizedLandmarkPoint>,
    val boundingBox: NormalizedRect?,
    val isFallWarning: Boolean,
    val isFallConfirmed: Boolean,
    val torsoAngleDeg: Float = 0f,
    val downwardVelocity: Float = 0f,
    val hipVelocity: Float = 0f,
    val shoulderVelocity: Float = 0f,
    val hipCenter: Pair<Float, Float>? = null,
    val shoulderCenter: Pair<Float, Float>? = null,
    val fallState: FallDetectionState = FallDetectionState.NORMAL,
    val visibleLandmarksCount: Int = 0,
    val processedFramesCount: Long = 0L,
    val estimatedFps: Float = 0f,
    val fallConfidence: Float = 0f,
    val fallDebugSummary: String = "",
    val incidentId: String? = null,
    val capturedPhotoPath: String? = null,
    val timestampMs: Long = System.currentTimeMillis(),
    val personTrackingId: Int = 1,
    val detectedObjects: List<DetectedObjectBox> = emptyList(),
)

/**
 * On-Device Real-Time Vision Analyzer for CameraX frames.
 * Implements:
 * 1. Google ML Kit Pose Landmarker (33 body keypoints with accurate skeletal connectivity).
 * 2. Biomechanical Multi-Stage Fall Detection State Machine:
 *    NORMAL -> FALL_SUSPECTED -> FALL_IN_PROGRESS -> FALL_CONFIRMED -> RECOVERY
 * 3. 4-Stage Temporal Fall Movement Detection:
 *    - STAGE 1: NORMAL STANDING / WALKING (baseline height & torso calibration)
 *    - STAGE 2: FALLING MOVEMENT (sudden downward acceleration on hips/shoulders/head)
 *    - STAGE 3: BODY DESCENDING & RAPID COLLAPSE (torso/height compression, angular tilt)
 *    - STAGE 4: FALL CONFIRMATION (ground/horizontal contact across multi-frame sequence, fast confirmation)
 * 4. Forward, Backward, Sideways, and Chair-Collapse Fall Support.
 * 5. Single-Side Occlusion Tolerance (robust landmark resolution).
 * 6. Decoupled Object Detection Cadence (maintains 18-24 FPS for real-time tracking).
 * 7. Real-Time Telemetry & Debugging Metrics.
 */
class PoseMovementAnalyzer(
    private val context: Context? = null,
    private val isFrontCameraProvider: () -> Boolean,
    private val onResult: (PoseAnalysisResult) -> Unit,
) : ImageAnalysis.Analyzer {

    companion object {
        // Lowered threshold to ensure fast movements & impact frames are not discarded
        private const val MIN_LIKELIHOOD = 0.30f

        val SKELETON_CONNECTIONS: List<Pair<Int, Int>> = listOf(
            PoseLandmark.NOSE to PoseLandmark.LEFT_SHOULDER,
            PoseLandmark.NOSE to PoseLandmark.RIGHT_SHOULDER,
            PoseLandmark.LEFT_SHOULDER to PoseLandmark.RIGHT_SHOULDER,
            PoseLandmark.LEFT_SHOULDER to PoseLandmark.LEFT_ELBOW,
            PoseLandmark.LEFT_ELBOW to PoseLandmark.LEFT_WRIST,
            PoseLandmark.RIGHT_SHOULDER to PoseLandmark.RIGHT_ELBOW,
            PoseLandmark.RIGHT_ELBOW to PoseLandmark.RIGHT_WRIST,
            PoseLandmark.LEFT_SHOULDER to PoseLandmark.LEFT_HIP,
            PoseLandmark.RIGHT_SHOULDER to PoseLandmark.RIGHT_HIP,
            PoseLandmark.LEFT_HIP to PoseLandmark.RIGHT_HIP,
            PoseLandmark.LEFT_HIP to PoseLandmark.LEFT_KNEE,
            PoseLandmark.LEFT_KNEE to PoseLandmark.LEFT_ANKLE,
            PoseLandmark.RIGHT_HIP to PoseLandmark.RIGHT_KNEE,
            PoseLandmark.RIGHT_KNEE to PoseLandmark.RIGHT_ANKLE,
        )

        private val CORE_LANDMARKS = listOf(
            PoseLandmark.NOSE,
            PoseLandmark.LEFT_SHOULDER,
            PoseLandmark.RIGHT_SHOULDER,
            PoseLandmark.LEFT_ELBOW,
            PoseLandmark.RIGHT_ELBOW,
            PoseLandmark.LEFT_WRIST,
            PoseLandmark.RIGHT_WRIST,
            PoseLandmark.LEFT_HIP,
            PoseLandmark.RIGHT_HIP,
            PoseLandmark.LEFT_KNEE,
            PoseLandmark.RIGHT_KNEE,
            PoseLandmark.LEFT_ANKLE,
            PoseLandmark.RIGHT_ANKLE,
        )
    }

    private data class FrameSample(
        val timeMs: Long,
        val centerX: Float,
        val centerY: Float,
        val noseY: Float,
        val shoulderY: Float,
        val hipY: Float,
        val torsoLength: Float,
        val torsoAngleDeg: Float,
        val bboxH: Float,
        val aspectRatio: Float,
        val isUpright: Boolean,
    )

    // ML Kit Pose Detector (STREAM_MODE for continuous real-time video frames)
    private val poseDetector: PoseDetector = PoseDetection.getClient(
        PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
            .build(),
    )

    // ML Kit Object Detector & Tracker (STREAM_MODE with classification and multi-object tracking)
    private val objectDetector: ObjectDetector = ObjectDetection.getClient(
        ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
            .enableClassification()
            .enableMultipleObjects()
            .build(),
    )

    private val isProcessing = AtomicBoolean(false)
    private val isClosed = AtomicBoolean(false)

    // Decoupled object detection cache & counters
    private val frameCount = AtomicLong(0L)
    private val lastFpsTimestamp = AtomicLong(System.currentTimeMillis())
    private val fpsWindowFrames = AtomicInteger(0)
    @Volatile private var currentFps: Float = 15f
    @Volatile private var cachedDetectedObjects: List<DetectedObjectBox> = emptyList()
    private val isObjectDetectionRunning = AtomicBoolean(false)

    // Temporal analysis buffers & state machine
    private val frameHistory = ArrayDeque<FrameSample>(32)
    private var currentState: FallDetectionState = FallDetectionState.NORMAL
    private var baselineStandingHeight: Float = 0f
    private var baselineTorsoLength: Float = 0f
    private var lastUprightTimestampMs: Long = 0L
    private var fallSuspectedTimestampMs: Long = 0L
    private var fallInProgressTimestampMs: Long = 0L
    private var recoveryTimestampMs: Long = 0L
    private var consecutiveFallenGeometryFrames: Int = 0
    private var lastConfirmedFallTimestampMs: Long = 0L

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        if (isClosed.get()) {
            imageProxy.close()
            return
        }
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }
        if (!isProcessing.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }

        val totalFrames = frameCount.incrementAndGet()
        val rotation = imageProxy.imageInfo.rotationDegrees
        val uprightWidth = if (rotation == 90 || rotation == 270) imageProxy.height else imageProxy.width
        val uprightHeight = if (rotation == 90 || rotation == 270) imageProxy.width else imageProxy.height
        val inputImage = InputImage.fromMediaImage(mediaImage, rotation)

        // Update real-time FPS estimation
        val now = System.currentTimeMillis()
        val framesSinceWindow = fpsWindowFrames.incrementAndGet()
        val elapsedFpsWindow = now - lastFpsTimestamp.get()
        if (elapsedFpsWindow >= 1000L) {
            currentFps = (framesSinceWindow * 1000f) / elapsedFpsWindow
            fpsWindowFrames.set(0)
            lastFpsTimestamp.set(now)
        }

        // Run Object Detection every 12 frames in background without blocking pose stream
        if (totalFrames % 12L == 0L && isObjectDetectionRunning.compareAndSet(false, true)) {
            val mirrorX = isFrontCameraProvider()
            val fw = uprightWidth.toFloat().coerceAtLeast(1f)
            val fh = uprightHeight.toFloat().coerceAtLeast(1f)
            objectDetector.process(inputImage)
                .addOnSuccessListener { rawObjects ->
                    cachedDetectedObjects = parseDetectedObjects(rawObjects, fw, fh, mirrorX)
                }
                .addOnCompleteListener {
                    isObjectDetectionRunning.set(false)
                }
        }

        // Run Pose Detection on EVERY frame for full responsive frame rate (18-24 FPS)
        poseDetector.process(inputImage)
            .addOnSuccessListener { pose ->
                if (isClosed.get()) return@addOnSuccessListener

                var result = evaluatePoseAndObjects(
                    pose = pose,
                    objectsList = cachedDetectedObjects,
                    frameWidth = uprightWidth.toFloat().coerceAtLeast(1f),
                    frameHeight = uprightHeight.toFloat().coerceAtLeast(1f),
                    mirrorX = isFrontCameraProvider(),
                )

                if (result.isFallConfirmed) {
                    val incId = FallEvidenceManager.generateIncidentId()
                    val photoFile = if (context != null) {
                        FallEvidenceManager.saveImageProxyAsIncidentPhoto(
                            context = context,
                            imageProxy = imageProxy,
                            isFrontCamera = isFrontCameraProvider(),
                            incidentId = incId,
                        )
                    } else {
                        null
                    }
                    result = result.copy(
                        incidentId = incId,
                        capturedPhotoPath = photoFile?.absolutePath,
                    )
                }

                onResult(result)
            }
            .addOnFailureListener {
                // If pose detector encounters a transient frame failure, pass empty result
                if (!isClosed.get()) {
                    onResult(
                        PoseAnalysisResult(
                            movement = DetectedMovement.NO_PERSON,
                            confidence = 0f,
                            landmarks = emptyMap(),
                            boundingBox = null,
                            isFallWarning = false,
                            isFallConfirmed = false,
                            fallState = currentState,
                            processedFramesCount = totalFrames,
                            estimatedFps = currentFps,
                        )
                    )
                }
            }
            .addOnCompleteListener {
                isProcessing.set(false)
                imageProxy.close()
            }
    }

    private fun evaluatePoseAndObjects(
        pose: Pose?,
        objectsList: List<DetectedObjectBox>,
        frameWidth: Float,
        frameHeight: Float,
        mirrorX: Boolean,
    ): PoseAnalysisResult {
        val now = System.currentTimeMillis()
        val points = mutableMapOf<Int, NormalizedLandmarkPoint>()

        var sumLikelihood = 0f
        var minX = 1f
        var minY = 1f
        var maxX = 0f
        var maxY = 0f

        if (pose != null) {
            for (type in CORE_LANDMARKS) {
                val lm = pose.getPoseLandmark(type) ?: continue
                if (lm.inFrameLikelihood < MIN_LIKELIHOOD) continue
                val rawNx = (lm.position.x / frameWidth).coerceIn(0f, 1f)
                val nx = if (mirrorX) 1f - rawNx else rawNx
                val ny = (lm.position.y / frameHeight).coerceIn(0f, 1f)
                points[type] = NormalizedLandmarkPoint(type, nx, ny, lm.inFrameLikelihood)
                sumLikelihood += lm.inFrameLikelihood
                minX = min(minX, nx)
                minY = min(minY, ny)
                maxX = max(maxX, nx)
                maxY = max(maxY, ny)
            }
        }

        // Even with 3 keypoints (e.g. head + shoulder + hip), person presence is confirmed
        val hasPerson = points.size >= 3
        val avgConfidence = if (hasPerson) (sumLikelihood / points.size).coerceIn(0f, 1f) else 0f

        val personBbox = if (hasPerson) {
            val padX = ((maxX - minX) * 0.12f).coerceAtLeast(0.03f)
            val padY = ((maxY - minY) * 0.08f).coerceAtLeast(0.03f)
            NormalizedRect(
                left = (minX - padX).coerceIn(0f, 1f),
                top = (minY - padY).coerceIn(0f, 1f),
                right = (maxX + padX).coerceIn(0f, 1f),
                bottom = (maxY + padY).coerceIn(0f, 1f),
            )
        } else null

        // 1. Posture, Biomechanics & Fall State Machine Evaluation
        var movement = DetectedMovement.NO_PERSON
        var handGesture = HandGesture.NONE
        var isFallWarning = false
        var isFallConfirmed = false
        var torsoAngleDeg = 0f
        var downwardVelocity = 0f
        var hipVelocity = 0f
        var shoulderVelocity = 0f
        var fallConfidence = 0f

        var shoulderMid: Pair<Float, Float>? = null
        var hipMid: Pair<Float, Float>? = null

        if (hasPerson && personBbox != null) {
            val leftShoulder = points[PoseLandmark.LEFT_SHOULDER]
            val rightShoulder = points[PoseLandmark.RIGHT_SHOULDER]
            val leftElbow = points[PoseLandmark.LEFT_ELBOW]
            val rightElbow = points[PoseLandmark.RIGHT_ELBOW]
            val leftWrist = points[PoseLandmark.LEFT_WRIST]
            val rightWrist = points[PoseLandmark.RIGHT_WRIST]
            val leftHip = points[PoseLandmark.LEFT_HIP]
            val rightHip = points[PoseLandmark.RIGHT_HIP]
            val leftKnee = points[PoseLandmark.LEFT_KNEE]
            val rightKnee = points[PoseLandmark.RIGHT_KNEE]
            val leftAnkle = points[PoseLandmark.LEFT_ANKLE]
            val rightAnkle = points[PoseLandmark.RIGHT_ANKLE]
            val nose = points[PoseLandmark.NOSE]

            // Robust single-side fallback: handles side views and partial body turns
            shoulderMid = averagePoints(leftShoulder, rightShoulder)
            hipMid = averagePoints(leftHip, rightHip)
            val kneeMid = averagePoints(leftKnee, rightKnee)
            val ankleMid = averagePoints(leftAnkle, rightAnkle)

            val bboxW = (personBbox.right - personBbox.left).coerceAtLeast(0.04f)
            val bboxH = (personBbox.bottom - personBbox.top).coerceAtLeast(0.04f)
            val aspectRatio = bboxW / bboxH

            // Torso length and inclination angle relative to gravity vertical (0° = upright, 90° = horizontal)
            val currentTorsoLength = if (shoulderMid != null && hipMid != null) {
                abs(hipMid.second - shoulderMid.second)
            } else {
                bboxH * 0.40f
            }

            if (shoulderMid != null && hipMid != null) {
                val dx = abs(shoulderMid.first - hipMid.first)
                val dy = abs(shoulderMid.second - hipMid.second).coerceAtLeast(0.001f)
                torsoAngleDeg = Math.toDegrees(atan2(dx.toDouble(), dy.toDouble())).toFloat()
            }

            // STAGE 1: Dynamic baseline calibration during normal upright posture
            val isUprightNow = torsoAngleDeg < 30f && (kneeMid == null || (hipMid != null && hipMid.second < kneeMid.second))
            if (isUprightNow) {
                if (baselineStandingHeight == 0f) {
                    baselineStandingHeight = bboxH
                } else {
                    baselineStandingHeight = 0.96f * baselineStandingHeight + 0.04f * bboxH
                }
                if (baselineTorsoLength == 0f) {
                    baselineTorsoLength = currentTorsoLength
                } else {
                    baselineTorsoLength = 0.96f * baselineTorsoLength + 0.04f * currentTorsoLength
                }
                lastUprightTimestampMs = now
            }

            // Sample current frame metrics
            val curSample = FrameSample(
                timeMs = now,
                centerX = (personBbox.left + personBbox.right) / 2f,
                centerY = hipMid?.second ?: ((personBbox.top + personBbox.bottom) / 2f),
                noseY = nose?.y ?: (shoulderMid?.second ?: personBbox.top),
                shoulderY = shoulderMid?.second ?: personBbox.top,
                hipY = hipMid?.second ?: ((personBbox.top + personBbox.bottom) / 2f),
                torsoLength = currentTorsoLength,
                torsoAngleDeg = torsoAngleDeg,
                bboxH = bboxH,
                aspectRatio = aspectRatio,
                isUpright = isUprightNow,
            )

            frameHistory.addLast(curSample)
            while (frameHistory.size > 28) {
                frameHistory.removeFirst()
            }

            // STAGE 2: Multi-point downward velocity calculation over sliding window (120ms to 450ms)
            val oldSample = frameHistory.firstOrNull { (now - it.timeMs) in 120..450 } ?: frameHistory.firstOrNull()
            if (oldSample != null && oldSample != curSample) {
                val dt = ((now - oldSample.timeMs) / 1000f).coerceAtLeast(0.04f)
                hipVelocity = ((curSample.hipY - oldSample.hipY) / dt).coerceAtLeast(0f)
                shoulderVelocity = ((curSample.shoulderY - oldSample.shoulderY) / dt).coerceAtLeast(0f)
                val noseVelocity = ((curSample.noseY - oldSample.noseY) / dt).coerceAtLeast(0f)
                val centerVelocity = ((curSample.centerY - oldSample.centerY) / dt).coerceAtLeast(0f)

                // Downward speed takes peak vector of body center, hips, shoulders, and head
                downwardVelocity = maxOf(hipVelocity, shoulderVelocity, noseVelocity, centerVelocity)
            }

            // A. HAND GESTURE RECOGNITION
            val isRightRaised = rightWrist != null && rightShoulder != null && (rightWrist.y < rightShoulder.y - 0.035f)
            val isLeftRaised = leftWrist != null && leftShoulder != null && (leftWrist.y < leftShoulder.y - 0.035f)

            handGesture = when {
                isRightRaised && isLeftRaised -> HandGesture.BOTH_RAISED
                isRightRaised -> HandGesture.RIGHT_RAISED
                isLeftRaised -> HandGesture.LEFT_RAISED
                else -> HandGesture.NONE
            }

            // B. COMPREHENSIVE FALLEN GEOMETRY DETECTION (Sideways, Forward & Backward Falls)
            // 1) Sideways/diagonal fall: Torso tilted heavily or bounding box aspect ratio is horizontal
            val isSidewaysHorizontal = torsoAngleDeg >= 48f || aspectRatio >= 1.08f
            // 2) Forward/backward fall: Vertical torso length collapses by >48% and bounding box height drops by >38%
            val isForwardBackwardCollapsed = (baselineTorsoLength > 0.04f && currentTorsoLength < baselineTorsoLength * 0.52f) &&
                    (baselineStandingHeight > 0.05f && bboxH < baselineStandingHeight * 0.62f)
            // 3) Floor-level contact: Hips situated in the lower region with heavily reduced height
            val isFloorLevel = curSample.hipY > 0.52f && (baselineStandingHeight > 0.05f && bboxH < baselineStandingHeight * 0.60f)

            val isFallenGeometry = isSidewaysHorizontal || isForwardBackwardCollapsed || isFloorLevel

            // Normal activity discrimination
            val isSitting = checkSittingPosture(hipMid, kneeMid, ankleMid, torsoAngleDeg, bboxH)
            val isKneeling = !isSitting && checkKneelingPosture(hipMid, kneeMid, ankleMid, personBbox, torsoAngleDeg)
            val isWalking = !isFallenGeometry && !isKneeling && !isSitting && checkWalkingMotion(frameHistory, leftAnkle, rightAnkle)
            val isBending = torsoAngleDeg in 32f..55f && downwardVelocity < 0.16f && (kneeMid != null && hipMid != null && (kneeMid.second - hipMid.second) > 0.10f)
            val isSlowLyingDown = isFallenGeometry && downwardVelocity < 0.16f && currentState == FallDetectionState.NORMAL

            val wasRecentlyUpright = (now - lastUprightTimestampMs) <= 3000L

            // C. 5-STAGE FALL DETECTION STATE MACHINE:
            // NORMAL -> FALL_SUSPECTED -> FALL_IN_PROGRESS -> FALL_CONFIRMED -> RECOVERY
            when (currentState) {
                FallDetectionState.NORMAL -> {
                    // STAGE 2: Sudden ballistic downward velocity spike while recently upright
                    val isDescentSpike = downwardVelocity >= 0.20f || (hipVelocity >= 0.18f && shoulderVelocity >= 0.20f)
                    if (isDescentSpike && wasRecentlyUpright && !isSitting && !isKneeling && !isBending && (now - lastConfirmedFallTimestampMs > 10_000L)) {
                        currentState = FallDetectionState.FALL_SUSPECTED
                        fallSuspectedTimestampMs = now
                        consecutiveFallenGeometryFrames = 0
                    }
                }

                FallDetectionState.FALL_SUSPECTED -> {
                    // STAGE 3: Loss of balance & continued descending trajectory
                    val elapsed = now - fallSuspectedTimestampMs
                    if (elapsed <= 1600L) {
                        val isContinuingDescent = downwardVelocity >= 0.12f || isFallenGeometry ||
                                (oldSample != null && (curSample.centerY - oldSample.centerY > 0.04f))
                        if (isContinuingDescent) {
                            currentState = FallDetectionState.FALL_IN_PROGRESS
                            fallInProgressTimestampMs = now
                        } else if (isUprightNow && elapsed > 500L) {
                            // Regained upright balance without falling -> Recovery
                            currentState = FallDetectionState.RECOVERY
                            recoveryTimestampMs = now
                        }
                    } else {
                        // Timeout without further descent
                        currentState = if (isUprightNow) FallDetectionState.NORMAL else FallDetectionState.RECOVERY
                    }
                }

                FallDetectionState.FALL_IN_PROGRESS -> {
                    // STAGE 4: Arrival at floor / horizontal orientation
                    val elapsed = now - fallInProgressTimestampMs
                    if (elapsed <= 2200L) {
                        if (isFallenGeometry) {
                            consecutiveFallenGeometryFrames++
                            // 2 consecutive frames (~80-120ms at 20 FPS) confirms the fall sequence
                            if (consecutiveFallenGeometryFrames >= 2) {
                                currentState = FallDetectionState.FALL_CONFIRMED
                                lastConfirmedFallTimestampMs = now
                                isFallConfirmed = true
                                isFallWarning = true
                                fallConfidence = min(0.98f, 0.85f + (downwardVelocity * 0.25f))
                            }
                        } else if (isUprightNow && elapsed > 400L) {
                            // Person stumbled but recovered upright
                            currentState = FallDetectionState.RECOVERY
                            recoveryTimestampMs = now
                        }
                    } else {
                        currentState = if (isFallenGeometry) FallDetectionState.FALL_CONFIRMED else FallDetectionState.NORMAL
                    }
                }

                FallDetectionState.FALL_CONFIRMED -> {
                    isFallConfirmed = true
                    isFallWarning = true
                    fallConfidence = 0.95f
                    // Person stands back up after fall -> Recovery
                    if (isUprightNow && (now - lastConfirmedFallTimestampMs > 5000L)) {
                        currentState = FallDetectionState.RECOVERY
                        recoveryTimestampMs = now
                    }
                }

                FallDetectionState.RECOVERY -> {
                    if (now - recoveryTimestampMs > 700L) {
                        currentState = FallDetectionState.NORMAL
                        consecutiveFallenGeometryFrames = 0
                    }
                }
            }

            // Posture Classification Output
            movement = when {
                isFallConfirmed || currentState == FallDetectionState.FALL_CONFIRMED -> DetectedMovement.CONFIRMED_FALL
                currentState == FallDetectionState.FALL_IN_PROGRESS || currentState == FallDetectionState.FALL_SUSPECTED -> DetectedMovement.POSSIBLE_FALL
                isSlowLyingDown -> DetectedMovement.LYING_DOWN
                isKneeling -> DetectedMovement.KNEELING
                isSitting -> DetectedMovement.SITTING
                isWalking -> DetectedMovement.WALKING
                isBending -> DetectedMovement.BENDING
                else -> DetectedMovement.STANDING
            }

        } else {
            // Temporary frame drop tolerance: do NOT wipe history immediately
            if (frameHistory.isNotEmpty() && (now - frameHistory.last().timeMs) > 1500L) {
                frameHistory.clear()
                consecutiveFallenGeometryFrames = 0
                currentState = FallDetectionState.NORMAL
            }
        }

        // Bounding boxes for rendering
        val detectedBoxList = mutableListOf<DetectedObjectBox>()
        if (hasPerson && personBbox != null) {
            val personLabel = if (isFallConfirmed) "FALL DETECTED" else "Person"
            detectedBoxList.add(
                DetectedObjectBox(
                    trackingId = 1,
                    label = personLabel,
                    confidence = avgConfidence,
                    boundingBox = personBbox,
                    isFallenPerson = isFallConfirmed,
                ),
            )
        }
        detectedBoxList.addAll(objectsList)

        val debugSummary = buildString {
            append("State: ${currentState.shortBadge} | ")
            append("V: ${String.format(Locale.ENGLISH, "%.2f", downwardVelocity)}/s | ")
            append("Ang: ${torsoAngleDeg.toInt()}° | ")
            append("BaseH: ${String.format(Locale.ENGLISH, "%.2f", baselineStandingHeight)}")
        }

        return PoseAnalysisResult(
            movement = movement,
            handGesture = handGesture,
            confidence = avgConfidence,
            landmarks = points,
            boundingBox = personBbox,
            isFallWarning = isFallWarning,
            isFallConfirmed = isFallConfirmed,
            torsoAngleDeg = torsoAngleDeg,
            downwardVelocity = downwardVelocity,
            hipVelocity = hipVelocity,
            shoulderVelocity = shoulderVelocity,
            hipCenter = hipMid,
            shoulderCenter = shoulderMid,
            fallState = currentState,
            visibleLandmarksCount = points.size,
            processedFramesCount = frameCount.get(),
            estimatedFps = currentFps,
            fallConfidence = fallConfidence,
            fallDebugSummary = debugSummary,
            timestampMs = now,
            personTrackingId = 1,
            detectedObjects = detectedBoxList,
        )
    }

    private fun parseDetectedObjects(
        rawObjects: List<DetectedObject>,
        frameWidth: Float,
        frameHeight: Float,
        mirrorX: Boolean,
    ): List<DetectedObjectBox> {
        val list = mutableListOf<DetectedObjectBox>()
        var nextObjId = 2

        for (raw in rawObjects) {
            val r = raw.boundingBox
            val rawLeft = (r.left.toFloat() / frameWidth).coerceIn(0f, 1f)
            val rawRight = (r.right.toFloat() / frameWidth).coerceIn(0f, 1f)
            val top = (r.top.toFloat() / frameHeight).coerceIn(0f, 1f)
            val bottom = (r.bottom.toFloat() / frameHeight).coerceIn(0f, 1f)

            val left = if (mirrorX) 1f - rawRight else rawLeft
            val right = if (mirrorX) 1f - rawLeft else rawRight

            val objW = (right - left).coerceAtLeast(0.01f)
            val objH = (bottom - top).coerceAtLeast(0.01f)
            if (objW < 0.04f || objH < 0.04f) continue

            val normBox = NormalizedRect(left, top, right, bottom)
            val primaryLabel = raw.labels.firstOrNull()
            val rawText = primaryLabel?.text?.trim().orEmpty()
            val conf = primaryLabel?.confidence?.coerceIn(0.5f, 0.99f) ?: 0.88f

            val label = when {
                rawText.contains("Home", ignoreCase = true) || rawText.isBlank() -> {
                    val ratio = objW / objH
                    when {
                        ratio > 1.35f && top > 0.45f -> "Bed"
                        ratio > 1.25f -> "Table"
                        ratio < 0.85f -> "Chair"
                        else -> "Furniture"
                    }
                }
                rawText.contains("Fashion", ignoreCase = true) -> "Wardrobe / Gear"
                rawText.contains("Food", ignoreCase = true) -> "Food item"
                rawText.contains("Plant", ignoreCase = true) -> "Plant"
                rawText.contains("Place", ignoreCase = true) -> "Room Area"
                else -> rawText
            }

            val trackId = raw.trackingId ?: (nextObjId++)
            list.add(
                DetectedObjectBox(
                    trackingId = trackId,
                    label = label,
                    confidence = conf,
                    boundingBox = normBox,
                    isFallenPerson = false,
                )
            )
        }
        return list
    }

    /**
     * KNEELING:
     * - Knees are low in the bounding box (near the floor).
     * - Hips are elevated above knees.
     * - Shins are resting along the ground so vertical distance between knees and ankles is very small.
     * - Torso is upright (< 38 deg).
     */
    private fun checkKneelingPosture(
        hipMid: Pair<Float, Float>?,
        kneeMid: Pair<Float, Float>?,
        ankleMid: Pair<Float, Float>?,
        personBbox: NormalizedRect,
        torsoAngleDeg: Float,
    ): Boolean {
        if (torsoAngleDeg >= 40f || hipMid == null || kneeMid == null) return false
        val hipToKneeVert = kneeMid.second - hipMid.second
        if (hipToKneeVert < 0.08f) return false // Hips must be above knees

        // Knees are near the bottom of the bounding box
        val kneeToBottom = personBbox.bottom - kneeMid.second
        val bboxH = personBbox.bottom - personBbox.top

        if (ankleMid != null) {
            val kneeToAnkleVert = abs(ankleMid.second - kneeMid.second)
            // When kneeling, knees and ankles have minimal vertical separation (shins on ground)
            if (kneeToAnkleVert < 0.09f && kneeToBottom < bboxH * 0.35f) {
                return true
            }
        } else if (kneeToBottom < bboxH * 0.28f && bboxH < 0.65f) {
            return true
        }

        return false
    }

    /**
     * SITTING:
     * - Hips and knees are at roughly the same vertical height (thighs horizontal).
     * - Shins are vertical (knees well above ankles).
     * - Torso is upright (< 38 deg).
     */
    private fun checkSittingPosture(
        hipMid: Pair<Float, Float>?,
        kneeMid: Pair<Float, Float>?,
        ankleMid: Pair<Float, Float>?,
        torsoAngleDeg: Float,
        bboxH: Float,
    ): Boolean {
        if (torsoAngleDeg >= 38f || hipMid == null || kneeMid == null) return false
        val hipKneeVertical = abs(kneeMid.second - hipMid.second)

        // When seated on a chair, thighs are horizontal, so vertical distance between hips and knees is small
        if (hipKneeVertical < 0.10f) {
            if (ankleMid != null) {
                val kneeAnkleVertical = ankleMid.second - kneeMid.second
                // Shins are vertical
                if (kneeAnkleVertical > 0.12f) {
                    return true
                }
            } else if (bboxH < 0.70f) {
                return true
            }
        }
        return false
    }

    /**
     * WALKING:
     * - Person is upright.
     * - Significant alternating foot distance or continuous horizontal motion across consecutive frames.
     */
    private fun checkWalkingMotion(
        history: ArrayDeque<FrameSample>,
        leftAnkle: NormalizedLandmarkPoint?,
        rightAnkle: NormalizedLandmarkPoint?,
    ): Boolean {
        if (history.size < 4) return false
        val oldest = history.first()
        val latest = history.last()
        val horizontalDisplacement = abs(latest.centerX - oldest.centerX)
        if (horizontalDisplacement > 0.035f) return true

        if (leftAnkle != null && rightAnkle != null) {
            val footSpread = abs(leftAnkle.x - rightAnkle.x)
            val footVerticalSpread = abs(leftAnkle.y - rightAnkle.y)
            if (footSpread > 0.08f || footVerticalSpread > 0.05f) {
                return true
            }
        }
        return false
    }

    private fun computeIoU(a: NormalizedRect, b: NormalizedRect): Float {
        val interLeft = max(a.left, b.left)
        val interTop = max(a.top, b.top)
        val interRight = min(a.right, b.right)
        val interBottom = min(a.bottom, b.bottom)

        val interArea = max(0f, interRight - interLeft) * max(0f, interBottom - interTop)
        val aArea = (a.right - a.left) * (a.bottom - a.top)
        val bArea = (b.right - b.left) * (b.bottom - b.top)
        val unionArea = aArea + bArea - interArea

        return if (unionArea > 0f) interArea / unionArea else 0f
    }

    private fun averagePoints(
        a: NormalizedLandmarkPoint?,
        b: NormalizedLandmarkPoint?,
    ): Pair<Float, Float>? {
        return when {
            a != null && b != null -> ((a.x + b.x) / 2f) to ((a.y + b.y) / 2f)
            a != null -> a.x to a.y
            b != null -> b.x to b.y
            else -> null
        }
    }

    fun close() {
        if (isClosed.compareAndSet(false, true)) {
            try {
                poseDetector.close()
            } catch (_: Exception) {}
            try {
                objectDetector.close()
            } catch (_: Exception) {}
        }
    }
}
