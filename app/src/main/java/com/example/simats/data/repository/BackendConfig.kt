package com.example.simats.data.repository

object BackendConfig {
    /**
     * Optional custom/overridden base URL (e.g. physical device connected to Wi-Fi IP).
     */
    @Volatile
    var customBaseUrl: String? = null

    const val NGROK_URL = "https://purchase-blurt-circling.ngrok-free.dev/fall_backend"
    const val LAN_HOST_URL = "http://172.23.176.86/fall_backend"
    const val EMULATOR_URL = "http://10.0.2.2/fall_backend"
    const val LOCALHOST_URL = "http://localhost/fall_backend"
    const val LOOPBACK_IP_URL = "http://127.0.0.1/fall_backend"

    /**
     * Candidate base URLs tried in order of priority:
     * 1. Custom URL (if configured)
     * 2. Host PC LAN IP (172.23.176.86)
     * 3. Android emulator host alias (10.0.2.2)
     * 4. Localhost loopback (127.0.0.1 / localhost)
     * 5. Public ngrok tunnel (for remote physical device testing)
     */
    val BASE_URLS: List<String>
        get() = buildList {
            customBaseUrl?.takeIf { it.isNotBlank() }?.let { add(it.trim().trimEnd('/')) }
            add(LAN_HOST_URL)
            add(EMULATOR_URL)
            add(LOCALHOST_URL)
            add(LOOPBACK_IP_URL)
            add(NGROK_URL)
        }.distinct()

    @Volatile
    private var lastKnownWorkingBaseUrl: String? = null

    fun getPreferredBaseUrls(): List<String> {
        val working = lastKnownWorkingBaseUrl
        return if (working != null) {
            listOf(working) + (BASE_URLS - working)
        } else {
            BASE_URLS
        }
    }

    fun markUrlWorking(url: String) {
        val clean = url.trim().trimEnd('/')
        lastKnownWorkingBaseUrl = clean
    }

    fun markUrlFailed(url: String) {
        val clean = url.trim().trimEnd('/')
        if (lastKnownWorkingBaseUrl == clean) {
            lastKnownWorkingBaseUrl = null
        }
    }
}
