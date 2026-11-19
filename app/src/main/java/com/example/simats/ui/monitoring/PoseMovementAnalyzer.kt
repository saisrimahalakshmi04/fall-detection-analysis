package com.example.simats.ui.monitoring

import android.content.Context
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.simats.data.repository.FallEvidenceManager
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseDetector
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

enum class DetectedMovement(val headline: String, val shortLabel: String) {
    IDLE("Monitoring paused", "Paused"),
    NO_PERSON("No person detected", "No person detected"),
    STANDING("Person detected · Standing", "Standing"),
    WALKING("Person detected · Walking", "Walking"),
    SITTING("Person detected · Sitting", "Sitting"),
    LYING_DOWN("Person detected · Lying down", "Lying down"),
    BENDING("Person detected · Bending", "Bending"),
    POSSIBLE_FALL("Warning · Possible fall detected", "Possible fall"),
    CONFIRMED_FALL("Warning · Fall confirmed", "Fall detected"),
}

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

data class PoseAnalysisResult(
    val movement: DetectedMovement,
    val confidence: Float,
    val landmarks: Map<Int, NormalizedLandmarkPoint>,
    val boundingBox: NormalizedRect?,
    val isFallWarning: Boolean,
    val isFallConfirmed: Boolean,
    val torsoAngleDeg: Float = 0f,
    val downwardVelocity: Float = 0f,
    val incidentId: String? = null,
    val capturedPhotoPath: String? = null,
    val timestampMs: Long = System.currentTimeMillis(),
)

class PoseMovementAnalyzer(
    private val context: Context? = null,
    private val isFrontCameraProvider: () -> Boolean,
    private val onResult: (PoseAnalysisResult) -> Unit,
) : ImageAnalysis.Analyzer {

    companion object {
        private const val MIN_LIKELIHOOD = 0.45f

        val SKELETON_CONNECTIONS: List<Pair<Int, Int>> = listOf(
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
        val shoulderY: Float,
        val hipY: Float,
        val ankleDistX: Float,
        val torsoAngleDeg: Float,
        val aspectRatio: Float,
    )

    private val detector: PoseDetector = PoseDetection.getClient(
        PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
            .build(),
    )

    private val isProcessing = AtomicBoolean(false)
    private val isClosed = AtomicBoolean(false)

    private val history = ArrayDeque<FrameSample>(24)
    private val recentPostures = ArrayDeque<DetectedMovement>(5)
    private var suddenDropDetectedAtMs: Long = 0L
    private var consecutivePostFallFrames: Int = 0
    private var lastFallConfirmedAtMs: Long = 0L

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

        val rotation = imageProxy.imageInfo.rotationDegrees
        val uprightWidth = if (rotation == 90 || rotation == 270) imageProxy.height else imageProxy.width
        val uprightHeight = if (rotation == 90 || rotation == 270) imageProxy.width else imageProxy.height
        val inputImage = InputImage.fromMediaImage(mediaImage, rotation)

        detector.process(inputImage)
            .addOnSuccessListener { pose ->
                if (!isClosed.get()) {
                    var result = evaluatePose(
                        pose = pose,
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
            }
            .addOnFailureListener {
                // Keep UI responsive without faking a detection result
            }
            .addOnCompleteListener {
                isProcessing.set(false)
                imageProxy.close()
            }
    }

    private fun evaluatePose(
        pose: Pose,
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

        // Require at least 4 confident landmarks (e.g. shoulders + hips/head) to confirm a person is present
        if (points.size < 4) {
            history.clear()
            recentPostures.clear()
            consecutivePostFallFrames = 0
            return PoseAnalysisResult(
                movement = DetectedMovement.NO_PERSON,
                confidence = 0f,
                landmarks = emptyMap(),
                boundingBox = null,
                isFallWarning = false,
                isFallConfirmed = false,
                timestampMs = now,
            )
        }

        val avgConfidence = (sumLikelihood / points.size).coerceIn(0f, 1f)
        val padX = ((maxX - minX) * 0.12f).coerceAtLeast(0.03f)
        val padY = ((maxY - minY) * 0.08f).coerceAtLeast(0.03f)
        val bbox = NormalizedRect(
            left = (minX - padX).coerceIn(0f, 1f),
            top = (minY - padY).coerceIn(0f, 1f),
            right = (maxX + padX).coerceIn(0f, 1f),
            bottom = (maxY + padY).coerceIn(0f, 1f),
        )
        val bboxW = (maxX - minX).coerceAtLeast(0.05f)
        val bboxH = (maxY - minY).coerceAtLeast(0.05f)
        val aspectRatio = bboxW / bboxH

        // Key body anchors
        val shoulderMid = averagePoints(points[PoseLandmark.LEFT_SHOULDER], points[PoseLandmark.RIGHT_SHOULDER])
        val hipMid = averagePoints(points[PoseLandmark.LEFT_HIP], points[PoseLandmark.RIGHT_HIP])
        val kneeMid = averagePoints(points[PoseLandmark.LEFT_KNEE], points[PoseLandmark.RIGHT_KNEE])
        val ankleMid = averagePoints(points[PoseLandmark.LEFT_ANKLE], points[PoseLandmark.RIGHT_ANKLE])

        val centerX = (minX + maxX) / 2f
        val centerY = (minY + maxY) / 2f
        val shoulderY = shoulderMid?.second ?: minY
        val hipY = hipMid?.second ?: centerY

        val torsoAngleDeg = if (shoulderMid != null && hipMid != null) {
            val dx = abs(shoulderMid.first - hipMid.first)
            val dy = abs(hipMid.second - shoulderMid.second).coerceAtLeast(0.001f)
            Math.toDegrees(atan2(dx.toDouble(), dy.toDouble())).toFloat()
        } else {
            if (aspectRatio > 1.25f) 75f else 10f
        }

        val torsoLen = if (shoulderMid != null && hipMid != null) {
            hypot((shoulderMid.first - hipMid.first).toDouble(), (shoulderMid.second - hipMid.second).toDouble()).toFloat()
                .coerceAtLeast(0.05f)
        } else {
            bboxH * 0.45f
        }

        val leftAnkle = points[PoseLandmark.LEFT_ANKLE]
        val rightAnkle = points[PoseLandmark.RIGHT_ANKLE]
        val ankleSpreadX = if (leftAnkle != null && rightAnkle != null) {
            abs(leftAnkle.x - rightAnkle.x)
        } else {
            0f
        }

        val sample = FrameSample(
            timeMs = now,
            centerX = centerX,
            centerY = centerY,
            shoulderY = shoulderY,
            hipY = hipY,
            ankleDistX = ankleSpreadX,
            torsoAngleDeg = torsoAngleDeg,
            aspectRatio = aspectRatio,
        )
        history.addLast(sample)
        while (history.size > 24 || (history.isNotEmpty() && now - history.first().timeMs > 2200L)) {
            history.removeFirst()
        }

        // Compute multi-frame vertical drop velocity and stride/motion speed
        val refDrop = history.firstOrNull { now - it.timeMs in 220L..750L } ?: history.firstOrNull()
        val dtSec = if (refDrop != null) ((now - refDrop.timeMs).coerceAtLeast(100L) / 1000f) else 0.5f
        val verticalDrop = if (refDrop != null) (shoulderY - refDrop.shoulderY) else 0f
        val downwardVelocity = verticalDrop / dtSec // positive means moving downward rapidly
        val angleShift = if (refDrop != null) (torsoAngleDeg - refDrop.torsoAngleDeg) else 0f

        // Measure walking motion across recent 500ms window
        val refWalk = history.firstOrNull { now - it.timeMs in 250L..850L } ?: history.firstOrNull()
        val walkDt = if (refWalk != null) ((now - refWalk.timeMs).coerceAtLeast(150L) / 1000f) else 0.5f
        val horizontalSpeed = if (refWalk != null) abs(centerX - refWalk.centerX) / walkDt else 0f
        val ankleStrideChange = if (refWalk != null) abs(ankleSpreadX - refWalk.ankleDistX) / walkDt else 0f
        val verticalBob = if (refWalk != null) abs(centerY - refWalk.centerY) / walkDt else 0f
        val isHorizontalPosture = torsoAngleDeg >= 56f || aspectRatio >= 1.25f

        // 1. Sudden downward movement + posture collapse check (avoids normal slow sitting or lying down)
        val hasRapidDropShock = (downwardVelocity >= 0.55f && verticalDrop >= 0.14f) &&
            (isHorizontalPosture || angleShift >= 25f || shoulderY > 0.68f)

        if (hasRapidDropShock) {
            suddenDropDetectedAtMs = now
        }

        val withinPostDropWindow = (now - suddenDropDetectedAtMs) <= 4500L && suddenDropDetectedAtMs > 0L
        var isFallWarning = false
        var isFallConfirmed = false

        val rawMovement: DetectedMovement = when {
            // Active fall event: sudden downward drop followed by horizontal / low floor posture
            withinPostDropWindow && (isHorizontalPosture || shoulderY > 0.65f) -> {
                consecutivePostFallFrames++
                isFallWarning = true
                if (consecutivePostFallFrames >= 6 && (now - lastFallConfirmedAtMs) > 20_000L) {
                    isFallConfirmed = true
                    lastFallConfirmedAtMs = now
                    DetectedMovement.CONFIRMED_FALL
                } else {
                    DetectedMovement.POSSIBLE_FALL
                }
            }

            // Controlled lying down (horizontal without sudden drop shock) — does NOT trigger fall alert
            isHorizontalPosture -> {
                consecutivePostFallFrames = 0
                DetectedMovement.LYING_DOWN
            }

            // Bending forward (30° to 56° torso pitch)
            torsoAngleDeg in 30f..56f -> {
                consecutivePostFallFrames = 0
                DetectedMovement.BENDING
            }

            // Sitting (upright torso + compressed hip-to-knee vertical height)
            isSittingPosture(hipMid, kneeMid, ankleMid, torsoLen, torsoAngleDeg, bboxH) -> {
                consecutivePostFallFrames = 0
                DetectedMovement.SITTING
            }

            // Walking (upright with rhythmic horizontal translation or leg stride)
            (horizontalSpeed >= 0.08f || ankleStrideChange >= 0.11f || (verticalBob >= 0.06f && horizontalSpeed >= 0.045f)) -> {
                consecutivePostFallFrames = 0
                DetectedMovement.WALKING
            }

            // Standing upright and steady
            else -> {
                consecutivePostFallFrames = 0
                DetectedMovement.STANDING
            }
        }

        // Smooth non-emergency postures across last 4 frames for clean, jitter-free status updates
        val finalMovement = if (rawMovement == DetectedMovement.POSSIBLE_FALL || rawMovement == DetectedMovement.CONFIRMED_FALL) {
            recentPostures.clear()
            rawMovement
        } else {
            recentPostures.addLast(rawMovement)
            if (recentPostures.size > 4) recentPostures.removeFirst()
            recentPostures.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: rawMovement
        }

        return PoseAnalysisResult(
            movement = finalMovement,
            confidence = avgConfidence,
            landmarks = points,
            boundingBox = bbox,
            isFallWarning = isFallWarning,
            isFallConfirmed = isFallConfirmed,
            torsoAngleDeg = torsoAngleDeg,
            downwardVelocity = downwardVelocity,
            timestampMs = now,
        )
    }

    private fun isSittingPosture(
        hipMid: Pair<Float, Float>?,
        kneeMid: Pair<Float, Float>?,
        ankleMid: Pair<Float, Float>?,
        torsoLen: Float,
        torsoAngleDeg: Float,
        bboxH: Float,
    ): Boolean {
        if (torsoAngleDeg >= 36f) return false
        if (hipMid != null && kneeMid != null) {
            val hipKneeVertical = abs(kneeMid.second - hipMid.second)
            // When seated, thighs are nearly horizontal so vertical gap between hips and knees shrinks
            if (hipKneeVertical < torsoLen * 0.58f) {
                return true
            }
            if (ankleMid != null) {
                val kneeAnkleVertical = abs(ankleMid.second - kneeMid.second)
                if (hipKneeVertical < kneeAnkleVertical * 0.55f && bboxH < 0.72f) {
                    return true
                }
            }
        }
        return false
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
                detector.close()
            } catch (_: Exception) {}
        }
    }
}

