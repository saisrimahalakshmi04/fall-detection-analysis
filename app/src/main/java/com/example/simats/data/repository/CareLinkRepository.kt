package com.example.simats.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder

data class CareLinkResult(
    val success: Boolean,
    val message: String,
    val patientCode: String = "",
    val linkedPatients: List<LinkedPatientSummary> = emptyList(),
    val linkedCaregivers: List<LinkedCaregiverSummary> = emptyList(),
)

class CareLinkRepository(
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) {
    private val client get() = BackendConfig.httpClient

    companion object {
        private val _linkedPatientsFlow = MutableStateFlow<List<LinkedPatientSummary>>(emptyList())
        val linkedPatientsFlow: StateFlow<List<LinkedPatientSummary>> = _linkedPatientsFlow.asStateFlow()

        private val _selectedPatientFlow = MutableStateFlow<LinkedPatientSummary?>(null)
        val selectedPatientFlow: StateFlow<LinkedPatientSummary?> = _selectedPatientFlow.asStateFlow()

        private val _linkedCaregiversFlow = MutableStateFlow<List<LinkedCaregiverSummary>>(emptyList())
        val linkedCaregiversFlow: StateFlow<List<LinkedCaregiverSummary>> = _linkedCaregiversFlow.asStateFlow()

        fun clearInMemoryCache() {
            _linkedPatientsFlow.value = emptyList()
            _selectedPatientFlow.value = null
            _linkedCaregiversFlow.value = emptyList()
        }

        fun setLinkedPatients(list: List<LinkedPatientSummary>, preferredPatientEmail: String = "") {
            _linkedPatientsFlow.value = list
            val chosen = if (preferredPatientEmail.isNotBlank()) {
                list.firstOrNull { it.email.equals(preferredPatientEmail, ignoreCase = true) } ?: list.firstOrNull()
            } else {
                _selectedPatientFlow.value?.let { cur ->
                    list.firstOrNull { it.email.equals(cur.email, ignoreCase = true) }
                } ?: list.firstOrNull()
            }
            _selectedPatientFlow.value = chosen
        }
    }

    suspend fun loadConnections(userEmail: String): CareLinkResult = withContext(Dispatchers.IO) {
        if (userEmail.isBlank()) return@withContext CareLinkResult(false, "Email is required.")
        val encoded = URLEncoder.encode(userEmail.trim(), "UTF-8")
        var lastError = "Unable to load care connections."
        for (base in BackendConfig.resolveBaseUrls()) {
            try {
                val request = Request.Builder()
                    .url("$base/care/link_patient.php?action=list&email=$encoded")
                    .addHeader("ngrok-skip-browser-warning", "true")
                    .get()
                    .build()
                client.newCall(request).execute().use { response ->
                    val safe = BackendConfig.parseSafeJsonResponse(response)
                    val obj = safe.json
                    if (obj == null) {
                        BackendConfig.markUrlFailed(base)
                        lastError = safe.errorMessage
                    } else if (safe.isHttpSuccess && obj.optBoolean("success", false)) {
                        BackendConfig.markUrlWorking(base)
                        val patients = AuthRepository.parseLinkedPatients(obj.optJSONArray("linked_patients"))
                        val caregivers = AuthRepository.parseLinkedCaregivers(obj.optJSONArray("linked_caregivers"))
                        val session = sessionManager?.getSession()
                        setLinkedPatients(patients, session?.linkedPatientEmail.orEmpty())
                        _linkedCaregiversFlow.value = caregivers
                        val selected = _selectedPatientFlow.value
                        if (session?.isCaregiver == true && selected != null) {
                            sessionManager.saveLinkedPatient(
                                patientEmail = selected.email,
                                patientName = selected.fullname,
                                patientId = selected.patientId,
                                patientCode = selected.patientCode,
                            )
                        }
                        return@withContext CareLinkResult(
                            success = true,
                            message = obj.optString("message"),
                            patientCode = obj.optString("patient_code"),
                            linkedPatients = patients,
                            linkedCaregivers = caregivers,
                        )
                    } else {
                        BackendConfig.markUrlWorking(base)
                        lastError = obj.optString("message").ifBlank { safe.errorMessage.ifBlank { lastError } }
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                BackendConfig.markUrlFailed(base, e)
                lastError = e.message ?: lastError
            }
        }
        CareLinkResult(false, lastError)
    }

    suspend fun linkPatient(
        caregiverEmail: String,
        patientIdentifier: String,
        relationship: String = "Family Caregiver",
    ): CareLinkResult = withContext(Dispatchers.IO) {
        val json = JSONObject().apply {
            put("action", "link")
            put("email", caregiverEmail.trim())
            put("caregiver_email", caregiverEmail.trim())
            put("patient_identifier", patientIdentifier.trim())
            put("relationship", relationship.trim().ifBlank { "Family Caregiver" })
        }
        val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())

        var lastError = "Unable to connect to server."
        for (base in BackendConfig.resolveBaseUrls()) {
            try {
                val request = Request.Builder()
                    .url("$base/care/link_patient.php")
                    .addHeader("ngrok-skip-browser-warning", "true")
                    .post(body)
                    .build()
                client.newCall(request).execute().use { response ->
                    val safe = BackendConfig.parseSafeJsonResponse(response)
                    val obj = safe.json
                    if (obj == null) {
                        BackendConfig.markUrlFailed(base)
                        lastError = safe.errorMessage
                    } else {
                        BackendConfig.markUrlWorking(base)
                        val ok = safe.isHttpSuccess && obj.optBoolean("success", false)
                        val patients = AuthRepository.parseLinkedPatients(obj.optJSONArray("linked_patients"))
                        if (ok) {
                            setLinkedPatients(patients, patients.lastOrNull()?.email.orEmpty())
                            _selectedPatientFlow.value?.let { selected ->
                                sessionManager?.saveLinkedPatient(
                                    patientEmail = selected.email,
                                    patientName = selected.fullname,
                                    patientId = selected.patientId,
                                    patientCode = selected.patientCode,
                                )
                            }
                        }
                        return@withContext CareLinkResult(
                            success = ok,
                            message = obj.optString("message").ifBlank {
                                safe.errorMessage.ifBlank { if (ok) "Patient linked." else "Link failed." }
                            },
                            linkedPatients = patients,
                        )
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                BackendConfig.markUrlFailed(base, e)
                lastError = e.message ?: lastError
            }
        }
        CareLinkResult(false, lastError)
    }

    suspend fun selectActivePatient(patient: LinkedPatientSummary) {
        _selectedPatientFlow.value = patient
        sessionManager?.saveLinkedPatient(
            patientEmail = patient.email,
            patientName = patient.fullname,
            patientId = patient.patientId,
            patientCode = patient.patientCode,
        )
    }
}
