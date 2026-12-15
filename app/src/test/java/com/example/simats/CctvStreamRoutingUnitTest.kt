package com.example.simats

import com.example.simats.data.repository.BackendConfig
import com.example.simats.data.repository.CctvCamera
import com.example.simats.data.repository.CctvRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class CctvStreamRoutingUnitTest {

    @After
    fun tearDown() {
        BackendConfig.customBaseUrl = null
    }

    @Test
    fun localNetworkPrefersDirectRtspOverLoopbackMjpeg() {
        BackendConfig.customBaseUrl = "http://10.249.50.188/fall_backend"
        val cam = CctvCamera(
            id = "5",
            cameraName = "Tapo C200",
            ipAddress = "192.168.1.40",
            port = 554,
            stream1Url = "rtsp://tapouser:tapopass@192.168.1.40:554/stream1",
            liveStreamUrl = "http://127.0.0.1:8080/mjpeg/camera_5",
        )
        val url = CctvRepository.resolvePlayableStreamUrl(cam.liveStreamUrl, cam.id, cam)
        assertEquals("rtsp://tapouser:tapopass@192.168.1.40:554/stream1", url)
    }

    @Test
    fun ngrokRemoteSessionRoutesThroughStreamPhpProxy() {
        BackendConfig.customBaseUrl = "https://demo-tunnel.ngrok-free.dev/fall_backend"
        val cam = CctvCamera(
            id = "5",
            cameraName = "Tapo C200",
            ipAddress = "192.168.1.40",
            port = 554,
            stream1Url = "rtsp://tapouser:tapopass@192.168.1.40:554/stream1",
            liveStreamUrl = "http://127.0.0.1:8080/mjpeg/camera_5",
        )
        val url = CctvRepository.resolvePlayableStreamUrl(cam.liveStreamUrl, cam.id, cam)
        assertEquals("https://demo-tunnel.ngrok-free.dev/fall_backend/cctv/stream.php?cam=5&type=mjpeg", url)
    }
}
