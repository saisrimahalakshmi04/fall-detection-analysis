package com.example.simats.ui.vitals

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.CareLinkRepository
import com.example.simats.data.repository.DashboardRepository
import com.example.simats.data.repository.HealthReadingRecord
import com.example.simats.data.repository.HealthReadingsRepository
import com.example.simats.data.repository.SessionManager
import com.example.simats.data.repository.TemperatureUnit
import com.example.simats.data.repository.VitalsRepository
import com.example.simats.data.repository.VitalsTimeframe
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

class VitalsViewModel(
    private val repository: VitalsRepository = VitalsRepository(),
    private val dashboardRepository: DashboardRepository = DashboardRepository(),
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(VitalsUiState(isLoading = true))
    val uiState: StateFlow<VitalsUiState> = _uiState.asStateFlow()

    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    init {
        viewModelScope.launch {
            HealthReadingsRepository.readingsFlow.collect { readings ->
                refreshDerivedState(readings)
            }
        }
        viewModelScope.launch {
            DashboardRepository.healthSummaryFlow.collect {
                refreshDerivedState(HealthReadingsRepository.readingsFlow.value)
            }
        }
        viewModelScope.launch {
            repository.pendingCountFlow.collect { count ->
                _uiState.update { it.copy(pendingSyncCount = count) }
            }
        }
        registerConnectivityAutoSync()
        refresh()
    }

    private fun registerConnectivityAutoSync() {
        val ctx = sessionManager?.getAppContext() ?: return
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (_uiState.value.pendingSyncCount > 0) {
                    refresh()
                }
            }
        }
        try {
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(req, cb)
            networkCallback = cb
        } catch (_: Exception) {}
    }

    override fun onCleared() {
        super.onCleared()
        val ctx = sessionManager?.getAppContext()
        val cb = networkCallback
        if (ctx != null && cb != null) {
            try {
                ctx.getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(cb)
            } catch (_: Exception) {}
        }
    }

    fun refresh() {
        val session = sessionManager?.getSession()
        val targetPatientEmail = session?.effectivePatientEmail.orEmpty()
        val actorEmail = session?.actorEmail.orEmpty()

        if (targetPatientEmail.isBlank()) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = if (session?.isCaregiver == true) {
                        "Link a patient account in Profile or Dashboard to view their health readings."
                    } else {
                        "Sign in to load health readings."
                    },
                )
            }
            return
        }

        viewModelScope.launch {
            val cached = repository.loadCachedForPatient(targetPatientEmail)
            if (cached.isNotEmpty()) {
                refreshDerivedState(cached, loading = true)
            } else {
                _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            }

            dashboardRepository.loadSavedVitals(targetPatientEmail, forceRefresh = true)
            val readings = repository.loadForPatient(targetPatientEmail, actorEmail, limit = 60)
            refreshDerivedState(readings, loading = false)
        }
    }

    private fun refreshDerivedState(
        readings: List<HealthReadingRecord>,
        loading: Boolean = _uiState.value.isLoading,
    ) {
        val session = sessionManager?.getSession()
        val selectedPatient = CareLinkRepository.selectedPatientFlow.value
        val patientLabel = if (session?.isCaregiver == true) {
            val name = selectedPatient?.fullname?.ifBlank { session.linkedPatientName }
                ?: session.linkedPatientName
            val code = selectedPatient?.patientCode?.ifBlank { session.linkedPatientCode }
                ?: session.linkedPatientCode
            when {
                name.isNotBlank() && code.isNotBlank() -> "$name · $code"
                name.isNotBlank() -> name
                else -> "Assigned Patient"
            }
        } else {
            val name = session?.userName?.ifBlank { "Your Account" } ?: "Your Account"
            val code = session?.patientCode.orEmpty()
            if (code.isNotBlank()) "$name · $code" else name
        }

        val summary = DashboardRepository.getCurrentSummary()
        val unit = _uiState.value.temperatureUnit
        val built = repository.buildVitalSignsData(readings, summary, patientLabel, unit)
        val tf = _uiState.value.selectedTimeframe
        _uiState.update {
            it.copy(
                vitalSignsData = built,
                filteredReadings = filterByTimeframe(readings, tf),
                isLoading = loading,
                errorMessage = if (readings.isNotEmpty()) null else it.errorMessage,
            )
        }
    }

    private fun filterByTimeframe(
        readings: List<HealthReadingRecord>,
        timeframe: VitalsTimeframe,
    ): List<HealthReadingRecord> {
        return when (timeframe) {
            VitalsTimeframe.LIVE -> readings.take(12)
            VitalsTimeframe.DAY -> readings.take(24)
            VitalsTimeframe.WEEK -> readings.take(60)
        }
    }

    fun onTimeframeSelected(timeframe: VitalsTimeframe) {
        val readings = _uiState.value.vitalSignsData.readings
        _uiState.update {
            it.copy(
                selectedTimeframe = timeframe,
                filteredReadings = filterByTimeframe(readings, timeframe),
            )
        }
    }

    fun setTemperatureUnit(unit: TemperatureUnit) {
        _uiState.update { it.copy(temperatureUnit = unit) }
        refreshDerivedState(_uiState.value.vitalSignsData.readings)
    }

    fun toggleTemperatureUnit() {
        val next = if (_uiState.value.temperatureUnit == TemperatureUnit.CELSIUS) {
            TemperatureUnit.FAHRENHEIT
        } else {
            TemperatureUnit.CELSIUS
        }
        setTemperatureUnit(next)
    }

    fun openRecordDialog() {
        _uiState.update {
            it.copy(
                showRecordDialog = true,
                dialogErrorMessage = null,
                feedbackMessage = null,
            )
        }
    }

    fun closeRecordDialog() {
        _uiState.update { it.copy(showRecordDialog = false, dialogErrorMessage = null) }
    }

    fun openReadingDetail(record: HealthReadingRecord) {
        _uiState.update { it.copy(selectedReadingForDetail = record) }
    }

    fun closeReadingDetail() {
        _uiState.update { it.copy(selectedReadingForDetail = null) }
    }

    fun requestDeleteReading(record: HealthReadingRecord) {
        _uiState.update { it.copy(readingPendingDelete = record) }
    }

    fun cancelDeleteReading() {
        _uiState.update { it.copy(readingPendingDelete = null) }
    }

    fun confirmDeleteReading() {
        val targetRec = _uiState.value.readingPendingDelete ?: return
        val session = sessionManager?.getSession()
        val patientEmail = session?.effectivePatientEmail.orEmpty()
        val actorEmail = session?.actorEmail.orEmpty()
        if (patientEmail.isBlank()) {
            _uiState.update { it.copy(readingPendingDelete = null, errorMessage = "No active patient profile.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true) }
            val result = repository.deleteReading(patientEmail, targetRec, actorEmail)
            if (result.success) {
                dashboardRepository.loadSavedVitals(patientEmail, forceRefresh = true)
                _uiState.update {
                    it.copy(
                        isDeleting = false,
                        readingPendingDelete = null,
                        selectedReadingForDetail = null,
                        feedbackMessage = result.message,
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isDeleting = false,
                        readingPendingDelete = null,
                        errorMessage = result.message,
                    )
                }
            }
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null, errorMessage = null) }
    }

    fun saveReading(
        heartRateText: String,
        spO2Text: String,
        bpSystolicText: String,
        bpDiastolicText: String,
        temperatureText: String,
        recordedAtText: String,
        notes: String,
    ) {
        val hrRaw = heartRateText.trim()
        val spo2Raw = spO2Text.trim()
        val sysRaw = bpSystolicText.trim()
        val diaRaw = bpDiastolicText.trim()
        val tempRaw = temperatureText.trim()

        val hr = if (hrRaw.isEmpty()) null else hrRaw.toIntOrNull()
        val spo2 = if (spo2Raw.isEmpty()) null else spo2Raw.toIntOrNull()
        val sys = if (sysRaw.isEmpty()) null else sysRaw.toIntOrNull()
        val dia = if (diaRaw.isEmpty()) null else diaRaw.toIntOrNull()
        val tempInput = if (tempRaw.isEmpty()) null else tempRaw.toDoubleOrNull()

        if (hrRaw.isNotEmpty() && hr == null) {
            _uiState.update { it.copy(dialogErrorMessage = "Enter a valid whole number for Heart Rate.") }
            return
        }
        if (spo2Raw.isNotEmpty() && spo2 == null) {
            _uiState.update { it.copy(dialogErrorMessage = "Enter a valid whole number for SpO₂.") }
            return
        }
        if ((sysRaw.isNotEmpty() && sys == null) || (diaRaw.isNotEmpty() && dia == null)) {
            _uiState.update { it.copy(dialogErrorMessage = "Enter valid numbers for Blood Pressure.") }
            return
        }
        if (tempRaw.isNotEmpty() && tempInput == null) {
            _uiState.update { it.copy(dialogErrorMessage = "Enter a valid number for Temperature.") }
            return
        }

        if (hr == null && spo2 == null && sys == null && dia == null && tempInput == null) {
            _uiState.update { it.copy(dialogErrorMessage = "Enter at least one valid vital sign measurement.") }
            return
        }
        if (hr != null && (hr < 25 || hr > 240)) {
            _uiState.update { it.copy(dialogErrorMessage = "Heart rate must be between 25 and 240 bpm.") }
            return
        }
        if (spo2 != null && (spo2 < 50 || spo2 > 100)) {
            _uiState.update { it.copy(dialogErrorMessage = "SpO₂ must be between 50% and 100%.") }
            return
        }
        if ((sys != null && dia == null) || (sys == null && dia != null)) {
            _uiState.update { it.copy(dialogErrorMessage = "Enter both systolic and diastolic blood pressure values.") }
            return
        }
        if (sys != null && dia != null) {
            if (sys < 50 || sys > 260 || dia < 30 || dia > 160) {
                _uiState.update { it.copy(dialogErrorMessage = "Blood pressure must be within 50–260 / 30–160 mmHg.") }
                return
            }
            if (sys <= dia) {
                _uiState.update { it.copy(dialogErrorMessage = "Systolic BP must be higher than diastolic BP.") }
                return
            }
        }

        val unit = _uiState.value.temperatureUnit
        val tempCelsius: Double? = tempInput?.let { value ->
            val c = if (unit == TemperatureUnit.FAHRENHEIT) (value - 32.0) * 5.0 / 9.0 else value
            (c * 10.0).roundToInt() / 10.0
        }
        if (tempCelsius != null && (tempCelsius < 30.0 || tempCelsius > 44.0)) {
            val bounds = if (unit == TemperatureUnit.FAHRENHEIT) "86.0°F and 111.2°F" else "30.0°C and 44.0°C"
            _uiState.update { it.copy(dialogErrorMessage = "Temperature must be between $bounds.") }
            return
        }

        val formattedTimestamp = validateAndNormalizeTimestamp(recordedAtText)
        if (recordedAtText.isNotBlank() && formattedTimestamp == null) {
            _uiState.update { it.copy(dialogErrorMessage = "Select a valid Date and Time (not in the future).") }
            return
        }

        val session = sessionManager?.getSession()
        val patientEmail = session?.effectivePatientEmail.orEmpty()
        val actorEmail = session?.actorEmail.orEmpty()
        if (patientEmail.isBlank()) {
            _uiState.update { it.copy(dialogErrorMessage = "No active patient profile selected.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, dialogErrorMessage = null) }
            val result = repository.recordReading(
                patientEmail = patientEmail,
                heartRate = hr,
                spO2 = spo2,
                bpSystolic = sys,
                bpDiastolic = dia,
                temperature = tempCelsius,
                sourceType = "MANUAL",
                deviceName = "Manual Entry",
                notes = notes.trim(),
                actorEmail = actorEmail,
                recordedAt = formattedTimestamp.orEmpty(),
            )
            if (result.success) {
                if (!result.savedOffline) {
                    dashboardRepository.loadSavedVitals(patientEmail, forceRefresh = true)
                }
                val alertNote = when {
                    result.savedOffline -> result.message
                    result.alertsTriggered.isNotEmpty() ->
                        "Manual reading saved. Alert triggered: ${result.alertsTriggered.joinToString(", ")}."
                    else -> "Manual reading saved and synced."
                }
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        showRecordDialog = false,
                        dialogErrorMessage = null,
                        feedbackMessage = alertNote,
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        dialogErrorMessage = result.message,
                    )
                }
            }
        }
    }

    private fun validateAndNormalizeTimestamp(raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        val patterns = listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd'T'HH:mm")
        for (pat in patterns) {
            try {
                val parser = SimpleDateFormat(pat, Locale.ENGLISH).apply { isLenient = false }
                val date = parser.parse(clean) ?: continue
                if (date.time > System.currentTimeMillis() + 5 * 60_000L) {
                    return null
                }
                return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH).format(date)
            } catch (_: Exception) {}
        }
        return null
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
