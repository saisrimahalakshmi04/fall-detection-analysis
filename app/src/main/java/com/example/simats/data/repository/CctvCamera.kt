package com.example.simats.data.repository

data class CctvCamera(
    val id: String = "",
    val cameraName: String = "",
    val roomName: String = "Living room",
    val description: String = "",
    val ipAddress: String = "",
    val port: Int = 554,
    val username: String = "",
    val password: String = "",
    val rtspUrl: String = "",
    val rtspUrlMasked: String = "",
    val directRtspUrl: String = "",
    val stream1Url: String = "",
    val stream2Url: String = "",
    val preferredStream: String = "stream1", // "stream1" (1080p) or "stream2" (360p)
    val liveStreamUrl: String = "",
    val connectionStatus: String = "DISCONNECTED", // "CONNECTED", "DISCONNECTED", "ERROR"
    val lastError: String = "",
    val fps: Int = 15,
    val resolution: String = "1280x720",
    val isActive: Boolean = true,
)

data class CctvTestResult(
    val success: Boolean = false,
    val connectionStatus: String = "DISCONNECTED",
    val framesReceived: Boolean = false,
    val serverReachable: Boolean = true,
    val clientReachable: Boolean = false,
    val streamUsed: String = "stream1",
    val directRtspUrl: String = "",
    val message: String = "",
    val resolution: String = "",
    val fps: Double = 0.0,
    val details: String = "",
)
