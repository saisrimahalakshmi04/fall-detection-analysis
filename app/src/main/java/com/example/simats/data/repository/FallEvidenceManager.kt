package com.example.simats.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.YuvImage
import android.media.MediaMetadataRetriever
import android.util.Log
import androidx.camera.core.ImageProxy
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

data class VideoValidationResult(
    val isValid: Boolean,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val errorReason: String? = null,
)

object FallEvidenceManager {

    private const val TAG = "FallEvidenceManager"
    private const val MIN_VALID_MP4_BYTES = 4096L

    private val uploadClient get() = BackendConfig.mediaHttpClient
    private val videoValidationCache = ConcurrentHashMap<String, VideoValidationResult>()

    fun generateIncidentId(): String {
        val stamp = try {
            val pattern = "yyyyMMdd-HHmmss-SSS".replace("j", "h").replace("J", "H")
            SimpleDateFormat(pattern, Locale.US).format(Date())
        } catch (_: Exception) {
            System.currentTimeMillis().toString()
        }
        val suffix = ((System.nanoTime() xor (Math.random() * 65535).toLong()) and 0xFFF)
            .toString(16)
            .uppercase(Locale.US)
            .padStart(3, '0')
        return "INC-$stamp-$suffix"
    }

    fun sanitizeIncidentId(incidentId: String): String {
        return incidentId.replace(Regex("[^A-Za-z0-9_-]"), "")
    }

    fun uniqueVideoFileForIncident(context: Context, incidentId: String): File {
        val safeId = sanitizeIncidentId(incidentId).ifBlank { generateIncidentId() }
        return File(evidenceDir(context), "fall_${safeId}.mp4")
    }

    fun uniquePreRollFileForIncident(context: Context, incidentId: String): File {
        val safeId = sanitizeIncidentId(incidentId).ifBlank { generateIncidentId() }
        return File(evidenceDir(context), "fall_${safeId}_pre.mp4")
    }

    /**
     * Strictly verifies that a video path/URL belongs to the requested incidentId
     * and (for local files) exists, has valid size, and contains a playable video track.
     */
    fun verifyVideoBelongsToIncident(
        incidentId: String,
        videoPathOrUrl: String?,
    ): VideoValidationResult {
        val safeId = sanitizeIncidentId(incidentId)
        if (safeId.isBlank() || videoPathOrUrl.isNullOrBlank()) {
            return VideoValidationResult(false, errorReason = "Video unavailable for this incident.")
        }

        val isRemote = videoPathOrUrl.startsWith("http://", ignoreCase = true) ||
            videoPathOrUrl.startsWith("https://", ignoreCase = true)

        val fileName = if (isRemote) {
            videoPathOrUrl.substringAfterLast('/').substringBefore('?')
        } else {
            File(videoPathOrUrl).name
        }

        if (!fileName.contains(safeId, ignoreCase = true)) {
            Log.w(TAG, "Rejected mismatched video '$fileName' for incident '$safeId'")
            return VideoValidationResult(
                isValid = false,
                errorReason = "Video unavailable for this incident (recording does not match $safeId).",
            )
        }

        return if (isRemote) {
            VideoValidationResult(isValid = true)
        } else {
            validatePlayableVideoFile(File(videoPathOrUrl))
        }
    }

    fun evidenceDir(context: Context): File {
        return File(context.filesDir, "fall_evidence").apply { mkdirs() }
    }

    fun bufferDir(context: Context): File {
        return File(context.cacheDir, "fall_buffer").apply { mkdirs() }
    }

    fun createCompatibleRecorder(): Recorder {
        val selector = QualitySelector.fromOrderedList(
            listOf(Quality.SD, Quality.HD, Quality.LOWEST),
            FallbackStrategy.lowerQualityOrHigherThan(Quality.SD),
        )
        return Recorder.Builder()
            .setQualitySelector(selector)
            .build()
    }

    /**
     * Validates that a recorded local MP4 file exists, is finalized (valid moov atom),
     * has a real video track, and has a non-zero duration before saving or playing it.
     */
    fun validatePlayableVideoFile(file: File?): VideoValidationResult {
        if (file == null) {
            return VideoValidationResult(false, errorReason = "No video file recorded for this incident.")
        }
        if (!file.exists()) {
            return VideoValidationResult(false, errorReason = "Video file does not exist on device storage.")
        }
        if (!file.canRead()) {
            return VideoValidationResult(false, errorReason = "App does not have permission to read this video file.")
        }
        val size = file.length()
        if (size < MIN_VALID_MP4_BYTES) {
            return VideoValidationResult(
                isValid = false,
                sizeBytes = size,
                errorReason = "Video recording is incomplete or empty ($size bytes).",
            )
        }

        val cacheKey = "${file.absolutePath}|$size|${file.lastModified()}"
        videoValidationCache[cacheKey]?.let { return it }

        val retriever = MediaMetadataRetriever()
        val validation = try {
            retriever.setDataSource(file.absolutePath)
            val hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            if (hasVideo != "yes" || durationMs <= 0L) {
                Log.w(TAG, "Invalid MP4 metadata for ${file.name}: hasVideo=$hasVideo duration=$durationMs size=$size")
                VideoValidationResult(
                    isValid = false,
                    durationMs = durationMs,
                    sizeBytes = size,
                    errorReason = "Recorded video file is corrupted or unfinished (no valid video track).",
                )
            } else {
                VideoValidationResult(
                    isValid = true,
                    durationMs = durationMs,
                    sizeBytes = size,
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to inspect MP4 file ${file.absolutePath}", e)
            VideoValidationResult(
                isValid = false,
                sizeBytes = size,
                errorReason = "Video container could not be decoded (${e.message ?: "corrupted MP4"}).",
            )
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {}
        }
        videoValidationCache[cacheKey] = validation
        return validation
    }

    fun saveBitmapAsIncidentPhoto(
        context: Context,
        bitmap: Bitmap,
        incidentId: String,
    ): File? {
        return try {
            val outFile = File(evidenceDir(context), "IMG_${incidentId}.jpg")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            if (outFile.exists() && outFile.length() > 0L) outFile else null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save incident photo bitmap", e)
            null
        }
    }

    fun saveImageProxyAsIncidentPhoto(
        context: Context,
        imageProxy: ImageProxy,
        isFrontCamera: Boolean,
        incidentId: String,
    ): File? {
        return try {
            val nv21 = yuv420888ToNv21(imageProxy) ?: return null
            val yuvImage = YuvImage(nv21, ImageFormat.NV21, imageProxy.width, imageProxy.height, null)
            val jpegStream = ByteArrayOutputStream()
            yuvImage.compressToJpeg(Rect(0, 0, imageProxy.width, imageProxy.height), 90, jpegStream)
            val rawBytes = jpegStream.toByteArray()
            val rawBitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return null

            val matrix = Matrix().apply {
                postRotate(imageProxy.imageInfo.rotationDegrees.toFloat())
                if (isFrontCamera) {
                    postScale(-1f, 1f)
                }
            }
            val uprightBitmap = Bitmap.createBitmap(
                rawBitmap,
                0,
                0,
                rawBitmap.width,
                rawBitmap.height,
                matrix,
                true,
            )
            if (uprightBitmap != rawBitmap) {
                rawBitmap.recycle()
            }

            val saved = saveBitmapAsIncidentPhoto(context, uprightBitmap, incidentId)
            uprightBitmap.recycle()
            saved
        } catch (e: Exception) {
            Log.e(TAG, "Failed to convert ImageProxy to JPEG", e)
            null
        }
    }

    private fun yuv420888ToNv21(image: ImageProxy): ByteArray? {
        if (image.planes.size < 3) return null
        val yBuffer = image.planes[0].buffer
        val uBuffer = image.planes[1].buffer
        val vBuffer = image.planes[2].buffer

        val ySize = yBuffer.remaining()
        val uSize = uBuffer.remaining()
        val vSize = vBuffer.remaining()

        val nv21 = ByteArray(ySize + uSize + vSize)
        yBuffer.get(nv21, 0, ySize)
        vBuffer.get(nv21, ySize, vSize)
        uBuffer.get(nv21, ySize + vSize, uSize)
        return nv21
    }

    suspend fun uploadEvidence(
        email: String,
        incidentId: String,
        mediaType: String, // "photo" or "video"
        file: File,
    ): String? = withContext(Dispatchers.IO) {
        if (email.isBlank() || incidentId.isBlank() || !file.exists() || file.length() == 0L) {
            return@withContext null
        }
        val mime = if (mediaType == "video") "video/mp4" else "image/jpeg"
        for (base in BackendConfig.resolveBaseUrls()) {
            try {
                val multipart = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("email", email)
                    .addFormDataPart("incident_id", incidentId)
                    .addFormDataPart("media_type", mediaType)
                    .addFormDataPart("file", file.name, file.asRequestBody(mime.toMediaType()))
                    .build()

                val req = Request.Builder()
                    .url("$base/fall/upload_evidence.php")
                    .addHeader("ngrok-skip-browser-warning", "true")
                    .post(multipart)
                    .build()

                uploadClient.newCall(req).execute().use { resp ->
                    val safe = BackendConfig.parseSafeJsonResponse(resp)
                    val obj = safe.json
                    if (obj != null && safe.isHttpSuccess) {
                        if (obj.optBoolean("success", false)) {
                            BackendConfig.markUrlWorking(base)
                            val rel = obj.optString("relative_url")
                            if (rel.isNotBlank()) {
                                return@withContext "$base$rel"
                            }
                        }
                    } else if (obj == null) {
                        BackendConfig.markUrlFailed(base)
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                BackendConfig.markUrlFailed(base, e)
            }
        }
        null
    }
}

/**
 * Maintains a rolling ~10-second pre-fall video buffer using CameraX VideoCapture.
 * Uses 3 rotating buffer slots and ONLY exposes a finalized, moov-complete MP4 file
 * after VideoRecordEvent.Finalize confirms success + MediaMetadataRetriever validates it.
 */
class RollingFallVideoController(
    private val context: Context,
    private val videoCapture: VideoCapture<Recorder>,
    private val scope: CoroutineScope,
) {
    companion object {
        private const val TAG = "RollingFallVideo"
        private const val PRE_ROLL_SEGMENT_MS = 10_000L
    }

    private val mainExecutor = ContextCompat.getMainExecutor(context)
    private var activeRecording: Recording? = null
    private var cycleJob: Job? = null
    private val isStopped = AtomicBoolean(false)
    private var segmentCounter = 0

    @Volatile
    private var lastFinalizedPreRollFile: File? = null

    @Volatile
    private var lastFinalizedPreRollCompletedAtMs: Long = 0L

    fun startRollingBuffer() {
        isStopped.set(false)
        lastFinalizedPreRollFile = null
        lastFinalizedPreRollCompletedAtMs = 0L
        // Clear any leftover buffer files from previous sessions so old video is NEVER reused
        try {
            FallEvidenceManager.bufferDir(context).listFiles()?.forEach { it.delete() }
        } catch (_: Exception) {}
        startNextRollingSegment()
    }

    private fun startNextRollingSegment() {
        if (isStopped.get()) return
        cycleJob?.cancel()

        val prev = activeRecording
        activeRecording = null
        try {
            prev?.stop()
        } catch (_: Exception) {}

        // Use 3 distinct slots so the previously finalized slot is never overwritten while consumed
        val slot = segmentCounter++ % 3
        val bufFile = File(FallEvidenceManager.bufferDir(context), "pre_buf_${System.currentTimeMillis()}_$slot.mp4")

        try {
            val outputOptions = FileOutputOptions.Builder(bufFile).build()
            activeRecording = videoCapture.output
                .prepareRecording(context, outputOptions)
                .start(mainExecutor) { event ->
                    if (event is VideoRecordEvent.Finalize) {
                        if (!event.hasError()) {
                            val check = FallEvidenceManager.validatePlayableVideoFile(bufFile)
                            if (check.isValid) {
                                val old = lastFinalizedPreRollFile
                                lastFinalizedPreRollFile = bufFile
                                lastFinalizedPreRollCompletedAtMs = System.currentTimeMillis()
                                if (old != null && old != bufFile && old.exists()) {
                                    old.delete()
                                }
                                Log.d(TAG, "Finalized fresh pre-roll buffer: ${bufFile.name} (${check.durationMs} ms)")
                            } else {
                                bufFile.delete()
                                Log.w(TAG, "Discarding invalid pre-roll buffer: ${check.errorReason}")
                            }
                        } else {
                            bufFile.delete()
                            Log.w(TAG, "Pre-roll finalize error code=${event.error}")
                        }
                    }
                }

            cycleJob = scope.launch {
                delay(PRE_ROLL_SEGMENT_MS)
                if (!isStopped.get()) {
                    startNextRollingSegment()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Unable to start pre-roll recording", e)
            activeRecording = null
        }
    }

    /**
     * Atomically consumes the latest finalized pre-fall clip ONLY if it was recorded
     * within the last 20 seconds, then deletes the buffer copy so it can NEVER be reused
     * for another incident.
     */
    fun copyValidatedPreRollForIncident(incidentId: String): File? {
        val ready = lastFinalizedPreRollFile ?: return null
        val ageMs = System.currentTimeMillis() - lastFinalizedPreRollCompletedAtMs
        // Consume immediately so no subsequent incident can ever reuse this clip
        lastFinalizedPreRollFile = null
        lastFinalizedPreRollCompletedAtMs = 0L

        if (ageMs > 20_000L || !ready.exists()) {
            if (ready.exists()) ready.delete()
            return null
        }

        val check = FallEvidenceManager.validatePlayableVideoFile(ready)
        if (!check.isValid) {
            ready.delete()
            return null
        }

        val dest = FallEvidenceManager.uniquePreRollFileForIncident(context, incidentId)
        return try {
            ready.copyTo(dest, overwrite = true)
            ready.delete()
            if (FallEvidenceManager.validatePlayableVideoFile(dest).isValid) dest else {
                dest.delete()
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to consume finalized pre-roll clip", e)
            null
        }
    }

    fun release() {
        isStopped.set(true)
        cycleJob?.cancel()
        try {
            activeRecording?.stop()
        } catch (_: Exception) {}
        activeRecording = null
    }
}
