package com.example.simats.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import android.view.ViewGroup
import androidx.annotation.OptIn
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.simats.data.repository.BackendConfig
import com.example.simats.data.repository.FallEvidenceManager
import com.example.simats.ui.theme.PrimaryBlue
import com.example.simats.ui.theme.PulseTeal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private const val PLAYER_TAG = "IncidentVideoPlayer"
private val imageMemoryCache = java.util.concurrent.ConcurrentHashMap<String, androidx.compose.ui.graphics.ImageBitmap>()
private val imageHttpClient get() = BackendConfig.fastProbeClient

@Composable
fun CapturedPhotoImage(
    photoPath: String? = null,
    photoUrl: String? = null,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val fileCacheKey = photoPath?.takeIf { it.isNotBlank() }?.let { "file:$it" }
    var remoteBitmap by remember(photoUrl) {
        mutableStateOf(photoUrl?.let { imageMemoryCache[it] })
    }
    var isLoadingRemote by remember(photoUrl) { mutableStateOf(false) }

    val localBitmap by produceState(
        initialValue = fileCacheKey?.let { imageMemoryCache[it] },
        key1 = photoPath,
    ) {
        if (value == null && !photoPath.isNullOrBlank()) {
            val decoded = withContext(Dispatchers.IO) {
                val file = File(photoPath)
                if (file.exists() && file.canRead()) {
                    try {
                        BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                    } catch (_: Exception) {
                        null
                    }
                } else {
                    null
                }
            }
            if (decoded != null && fileCacheKey != null) {
                imageMemoryCache[fileCacheKey] = decoded
            }
            value = decoded
        }
    }

    LaunchedEffect(photoUrl) {
        if (localBitmap == null && !photoUrl.isNullOrBlank() && remoteBitmap == null) {
            isLoadingRemote = true
            withContext(Dispatchers.IO) {
                try {
                    val req = okhttp3.Request.Builder()
                        .url(photoUrl)
                        .addHeader("ngrok-skip-browser-warning", "true")
                        .get()
                        .build()
                    imageHttpClient.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val bytes = resp.body?.bytes()
                            if (bytes != null && bytes.isNotEmpty()) {
                                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                                if (bmp != null) {
                                    imageMemoryCache[photoUrl] = bmp
                                    remoteBitmap = bmp
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    isLoadingRemote = false
                }
            }
        }
    }

    val finalBitmap = localBitmap ?: remoteBitmap

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (finalBitmap != null) {
            Image(
                bitmap = finalBitmap,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (isLoadingRemote) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = PulseTeal,
                strokeWidth = 2.dp,
            )
        }
    }
}

@Composable
fun FullScreenPhotoDialog(
    photoPath: String? = null,
    photoUrl: String? = null,
    title: String,
    subtitle: String = "",
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .padding(16.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                color = Color.White.copy(alpha = 0.75f),
                                fontSize = 12.sp,
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable { onDismiss() },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = "✕", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CapturedPhotoImage(
                        photoPath = photoPath,
                        photoUrl = photoUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp)),
                    )
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                ) {
                    Text(text = "Close Photo", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun IncidentVideoPlayerDialog(
    incidentId: String,
    videoPathOrUrl: String,
    title: String,
    subtitle: String = "",
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var retryKey by remember(incidentId, videoPathOrUrl) { mutableIntStateOf(0) }
    var isFullscreen by remember(incidentId) { mutableStateOf(false) }
    var isLoading by remember(incidentId, videoPathOrUrl, retryKey) { mutableStateOf(true) }
    var isPlaying by remember(incidentId, videoPathOrUrl, retryKey) { mutableStateOf(false) }
    var isEnded by remember(incidentId, videoPathOrUrl, retryKey) { mutableStateOf(false) }
    var errorMessage by remember(incidentId, videoPathOrUrl, retryKey) { mutableStateOf<String?>(null) }
    var durationMs by remember(incidentId, videoPathOrUrl, retryKey) { mutableLongStateOf(0L) }
    var currentPosMs by remember(incidentId, videoPathOrUrl, retryKey) { mutableLongStateOf(0L) }

    val isRemoteUrl = videoPathOrUrl.startsWith("http://", ignoreCase = true) ||
        videoPathOrUrl.startsWith("https://", ignoreCase = true)

    // Strictly verify the video belongs to THIS incidentId and is valid/playable off the main thread
    var validationResolved by remember(incidentId, videoPathOrUrl, retryKey) { mutableStateOf(false) }
    var preValidationError by remember(incidentId, videoPathOrUrl, retryKey) { mutableStateOf<String?>(null) }

    LaunchedEffect(incidentId, videoPathOrUrl, retryKey) {
        validationResolved = false
        preValidationError = withContext(Dispatchers.IO) {
            if (incidentId.isBlank() || videoPathOrUrl.isBlank()) {
                "Video unavailable for this incident."
            } else {
                val ownershipCheck = FallEvidenceManager.verifyVideoBelongsToIncident(incidentId, videoPathOrUrl)
                if (!ownershipCheck.isValid) {
                    Log.e(PLAYER_TAG, "Video ownership/integrity check failed for incident=$incidentId path=$videoPathOrUrl: ${ownershipCheck.errorReason}")
                    ownershipCheck.errorReason ?: "Video unavailable for this incident."
                } else {
                    null
                }
            }
        }
        validationResolved = true
    }

    val exoPlayer = remember(incidentId, videoPathOrUrl, retryKey, validationResolved, preValidationError) {
        if (!validationResolved || preValidationError != null) {
            null
        } else {
            try {
                // Reuse shared uncached pooled client so remote incident videos are never served stale
                val okHttpFactory = OkHttpDataSource.Factory(BackendConfig.uncachedHttpClient)
                    .setDefaultRequestProperties(
                        mapOf(
                            "ngrok-skip-browser-warning" to "true",
                            "Cache-Control" to "no-cache, no-store, must-revalidate",
                            "Pragma" to "no-cache",
                        ),
                    )
                val dataSourceFactory = DefaultDataSource.Factory(context, okHttpFactory)

                val mediaUri = if (isRemoteUrl) {
                    val sep = if (videoPathOrUrl.contains("?")) "&" else "?"
                    Uri.parse("$videoPathOrUrl${sep}inc=${Uri.encode(incidentId)}&v=$retryKey")
                } else {
                    Uri.fromFile(File(videoPathOrUrl))
                }

                Log.d(PLAYER_TAG, "Preparing fresh ExoPlayer for incident=$incidentId uri=$mediaUri")
                ExoPlayer.Builder(context)
                    .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
                    .build()
                    .apply {
                        setMediaItem(MediaItem.fromUri(mediaUri))
                        playWhenReady = true
                        prepare()
                    }
            } catch (e: Exception) {
                Log.e(PLAYER_TAG, "Failed to initialize ExoPlayer for incident=$incidentId path=$videoPathOrUrl", e)
                errorMessage = "Video unavailable for this incident (${e.message ?: "player init error"})."
                isLoading = false
                null
            }
        }
    }

    // Observe ExoPlayer playback state, duration, and errors + stop/clear/release cleanly on switch or dispose
    DisposableEffect(incidentId, videoPathOrUrl, validationResolved, exoPlayer, lifecycleOwner) {
        if (!validationResolved) {
            isLoading = true
            errorMessage = null
            onDispose { }
        } else if (exoPlayer == null) {
            isLoading = false
            errorMessage = preValidationError ?: errorMessage ?: "Video unavailable for this incident."
            onDispose { }
        } else {
            errorMessage = null
            isLoading = true
            isEnded = false

            val listener = object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        Player.STATE_BUFFERING -> {
                            isLoading = true
                            isEnded = false
                        }
                        Player.STATE_READY -> {
                            isLoading = false
                            errorMessage = null
                            isEnded = false
                            durationMs = exoPlayer.duration.coerceAtLeast(0L)
                        }
                        Player.STATE_ENDED -> {
                            isLoading = false
                            isPlaying = false
                            isEnded = true
                            currentPosMs = exoPlayer.duration.coerceAtLeast(0L)
                        }
                        Player.STATE_IDLE -> {
                            isLoading = false
                        }
                    }
                }

                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onPlayerError(error: PlaybackException) {
                    Log.e(
                        PLAYER_TAG,
                        "ExoPlayer playback error [${error.errorCodeName}] for incident=$incidentId path=$videoPathOrUrl: ${error.message}",
                        error,
                    )
                    isLoading = false
                    isPlaying = false
                    errorMessage = buildString {
                        append("Video unavailable for this incident (${error.errorCodeName}). ")
                        append(
                            when {
                                isRemoteUrl -> "Check your connection to the server or verify the uploaded file."
                                else -> "The recorded file may be incomplete or unsupported on this device."
                            },
                        )
                    }
                }
            }
            exoPlayer.addListener(listener)

            val lifecycleObserver = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                        exoPlayer.pause()
                    }
                    else -> {}
                }
            }
            lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

            onDispose {
                lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
                exoPlayer.removeListener(listener)
                try {
                    exoPlayer.stop()
                    exoPlayer.clearMediaItems()
                } catch (_: Exception) {}
                exoPlayer.release()
            }
        }
    }

    // Smooth playback progress ticker
    LaunchedEffect(exoPlayer) {
        if (exoPlayer == null) return@LaunchedEffect
        while (true) {
            if (exoPlayer.duration > 0L) {
                durationMs = exoPlayer.duration
            }
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            delay(250L)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val outerPadding = if (isFullscreen) 0.dp else 16.dp
        val cardShape = if (isFullscreen) RoundedCornerShape(0.dp) else RoundedCornerShape(22.dp)

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPadding),
            shape = cardShape,
            color = Color(0xFF0F172A),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (isFullscreen) 12.dp else 16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Header: Person Name, Incident ID, Date/Time + Fullscreen & Close buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 12.sp,
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { isFullscreen = !isFullscreen },
                        ) {
                            Text(
                                text = if (isFullscreen) "Exit Full" else "Fullscreen",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable { onDismiss() },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = "✕", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // ExoPlayer Surface Area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(if (isFullscreen) 8.dp else 16.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    if (errorMessage != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            WarningTriangleIcon(
                                modifier = Modifier.size(36.dp),
                                color = Color(0xFFEF4444),
                            )
                            Text(
                                text = "Video Playback Error",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = errorMessage.orEmpty(),
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp,
                            )
                            Button(
                                onClick = {
                                    errorMessage = null
                                    isLoading = true
                                    retryKey++
                                },
                                shape = RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            ) {
                                Text(text = "Retry Playback", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else if (exoPlayer != null) {
                        key(incidentId, videoPathOrUrl, retryKey) {
                            AndroidView(
                                factory = { ctx ->
                                    PlayerView(ctx).apply {
                                        layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                        )
                                        useController = false // Using synchronized Compose controls below
                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                        player = exoPlayer
                                    }
                                },
                                update = { view ->
                                    if (view.player !== exoPlayer) {
                                        view.player = exoPlayer
                                    }
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        if (isLoading) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(36.dp),
                                    color = PrimaryBlue,
                                    strokeWidth = 3.dp,
                                )
                                Text(
                                    text = "Loading recorded video...",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Synchronized Seek Bar, Duration & Play / Pause / Replay Controls
                if (errorMessage == null && exoPlayer != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val sliderMax = durationMs.coerceAtLeast(1L).toFloat()
                        val sliderVal = currentPosMs.coerceIn(0L, durationMs.coerceAtLeast(1L)).toFloat()

                        Slider(
                            value = sliderVal,
                            onValueChange = { newPos ->
                                currentPosMs = newPos.toLong()
                                exoPlayer.seekTo(newPos.toLong())
                            },
                            valueRange = 0f..sliderMax,
                            colors = SliderDefaults.colors(
                                thumbColor = PrimaryBlue,
                                activeTrackColor = PrimaryBlue,
                                inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = formatVideoMillis(currentPosMs),
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = formatVideoMillis(durationMs),
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = {
                                    if (isEnded) {
                                        exoPlayer.seekTo(0L)
                                        exoPlayer.play()
                                    } else if (isPlaying) {
                                        exoPlayer.pause()
                                    } else {
                                        exoPlayer.play()
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                                shape = RoundedCornerShape(22.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            ) {
                                Text(
                                    text = when {
                                        isEnded -> "↺ Replay"
                                        isPlaying -> "⏸ Pause"
                                        else -> "▶ Play"
                                    },
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                )
                            }

                            Button(
                                onClick = {
                                    exoPlayer.seekTo(0L)
                                    exoPlayer.play()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                                shape = RoundedCornerShape(22.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                            ) {
                                Text(
                                    text = "↺ Restart",
                                    color = PulseTeal,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                )
                            }
                        }
                    }
                } else {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                    ) {
                        Text(text = "Close", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private fun formatVideoMillis(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
