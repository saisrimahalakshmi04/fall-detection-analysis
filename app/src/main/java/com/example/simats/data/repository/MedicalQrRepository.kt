package com.example.simats.data.repository

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.util.Locale

data class PatientMedicalEmergencyContact(
    val id: String,
    val name: String,
    val relation: String,
    val phone: String,
    val isPrimary: Boolean = false,
)

data class MedicalConditionEntry(
    val id: String,
    val diseaseName: String,
    val diagnosisDate: String = "",
    val severity: String = "Moderate",
    val notes: String = "",
    val isCritical: Boolean = false,
)

data class ScannedMedicationEntry(
    val id: String,
    val name: String,
    val dosage: String,
    val tabletCount: String,
    val scheduledTime: String,
    val scheduleSlot: String,
    val foodTiming: String,
    val startDate: String,
    val endDate: String,
    val frequency: String,
    val instructions: String,
    val notes: String,
    val todayStatus: String,
    val takenCount: Int,
    val missedCount: Int,
    val trackedDoses: Int,
    val adherencePct: Int?,
    val lastTakenAt: String,
    val reminderEnabled: Boolean,
)

data class RegularTreatmentEntry(
    val id: String,
    val diseaseName: String,
    val treatmentType: String,
    val hospitalName: String,
    val doctorName: String,
    val frequency: String,
    val nextTreatmentDate: String,
    val instructions: String,
)

data class MedicalAppointmentEntry(
    val id: String,
    val appointmentDate: String,
    val appointmentTime: String,
    val hospitalName: String,
    val doctorName: String,
    val reason: String,
    val status: String,
    val isNextUpcoming: Boolean = false,
    val isMissed: Boolean = false,
    val notes: String = "",
)

data class ScannedPatientInfo(
    val id: String = "",
    val patientCode: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val dateOfBirth: String = "",
    val age: Int? = null,
    val gender: String = "",
    val bloodGroup: String = "",
    val homeAddress: String = "",
    val profilePhotoUri: String? = null,
    val emergencyContacts: List<PatientMedicalEmergencyContact> = emptyList(),
)

data class ScannedConditionsSection(
    val summaryConditions: String = "",
    val allergies: String = "",
    val medicalHistory: String = "",
    val precautions: String = "",
    val items: List<MedicalConditionEntry> = emptyList(),
)

data class ScannedEmergencyMedicalProfile(
    val bloodGroup: String = "",
    val seriousAllergies: String = "",
    val criticalDiseases: String = "",
    val emergencyMedicines: String = "",
    val emergencyInstructions: String = "",
    val emergencyContacts: List<PatientMedicalEmergencyContact> = emptyList(),
)

data class PatientMedicalBundle(
    val patientInfo: ScannedPatientInfo = ScannedPatientInfo(),
    val conditionsSection: ScannedConditionsSection = ScannedConditionsSection(),
    val regularMedicines: List<ScannedMedicationEntry> = emptyList(),
    val treatmentDetails: List<RegularTreatmentEntry> = emptyList(),
    val appointments: List<MedicalAppointmentEntry> = emptyList(),
    val emergencyProfile: ScannedEmergencyMedicalProfile = ScannedEmergencyMedicalProfile(),
    val scannedAt: String = "",
    val relationship: String = "",
    val tokenExpiresAt: String = "",
)

data class MedicalQrAccessLog(
    val id: String,
    val caregiverEmail: String,
    val caregiverName: String,
    val accessStatus: String,
    val reason: String,
    val accessedAt: String,
)

data class MedicalQrStatus(
    val consentEnabled: Boolean = true,
    val hasActiveToken: Boolean = false,
    val tokenId: String = "",
    val qrToken: String = "",
    val qrPayload: String = "",
    val expiresAt: String = "",
    val createdAt: String = "",
    val accessLogs: List<MedicalQrAccessLog> = emptyList(),
)

data class MedicalQrScanResult(
    val success: Boolean,
    val message: String,
    val httpCode: Int = 0,
    val bundle: PatientMedicalBundle? = null,
)

data class MedicalRecordActionResult(
    val success: Boolean,
    val message: String,
    val bundle: PatientMedicalBundle? = null,
)

object MedicalQrCodec {
    private val HEX_TOKEN_REGEX = Regex("^[a-fA-F0-9]{32,128}$")
    private val EMBEDDED_TOKEN_REGEX = Regex("[?&]token=([a-fA-F0-9]{32,128})(?:&|$)")

    fun buildQrPayload(token: String): String {
        return "safefall://medical?token=${token.trim().lowercase(Locale.ENGLISH)}"
    }

    fun isValidQrToken(token: String): Boolean = HEX_TOKEN_REGEX.matches(token.trim())

    fun extractTokenFromQrPayload(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        if (HEX_TOKEN_REGEX.matches(trimmed)) {
            return trimmed.lowercase(Locale.ENGLISH)
        }
        val queryIdx = trimmed.indexOf('?')
        if (queryIdx >= 0 && queryIdx + 1 < trimmed.length) {
            val queryPart = trimmed.substring(queryIdx + 1)
            for (pair in queryPart.split('&')) {
                val eqIdx = pair.indexOf('=')
                if (eqIdx > 0) {
                    val key = pair.substring(0, eqIdx).trim()
                    if (key.equals("token", ignoreCase = true)) {
                        val decoded = runCatching {
                            URLDecoder.decode(pair.substring(eqIdx + 1), "UTF-8")
                        }.getOrElse { pair.substring(eqIdx + 1) }.trim()
                        if (HEX_TOKEN_REGEX.matches(decoded)) {
                            return decoded.lowercase(Locale.ENGLISH)
                        }
                    }
                }
            }
        }
        val match = EMBEDDED_TOKEN_REGEX.find(trimmed)
        if (match != null) {
            return match.groupValues[1].lowercase(Locale.ENGLISH)
        }
        return null
    }

    fun classifyAppointmentStatus(
        appointmentDate: String,
        storedStatus: String,
        todayIso: String,
    ): String {
        val normStatus = storedStatus.trim().uppercase(Locale.ENGLISH).ifBlank { "UPCOMING" }
        val cleanDate = appointmentDate.trim()
        return if (normStatus == "UPCOMING" && cleanDate.isNotBlank() && cleanDate < todayIso) {
            "MISSED"
        } else {
            normStatus
        }
    }

    fun generateQrBitmap(payload: String, sizePx: Int = 640): Bitmap? {
        if (payload.isBlank() || sizePx <= 0) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.MARGIN to 2,
                EncodeHintType.CHARACTER_SET to "UTF-8",
            )
            val bitMatrix = QRCodeWriter().encode(
                payload,
                BarcodeFormat.QR_CODE,
                sizePx,
                sizePx,
                hints,
            )
            val width = bitMatrix.width
            val height = bitMatrix.height
            val pixels = IntArray(width * height)
            val fg = Color.rgb(15, 23, 42)
            val bg = Color.WHITE
            for (y in 0 until height) {
                val rowOffset = y * width
                for (x in 0 until width) {
                    pixels[rowOffset + x] = if (bitMatrix.get(x, y)) fg else bg
                }
            }
            Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
        }.getOrNull()
    }
}

class MedicalQrRepository(
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) {
    private val client get() = BackendConfig.httpClient

    companion object {
        private val _lastScannedBundleFlow = MutableStateFlow<PatientMedicalBundle?>(null)
        val lastScannedBundleFlow: StateFlow<PatientMedicalBundle?> = _lastScannedBundleFlow.asStateFlow()

        private val _patientMedicalBundleFlow = MutableStateFlow<PatientMedicalBundle?>(null)
        val patientMedicalBundleFlow: StateFlow<PatientMedicalBundle?> = _patientMedicalBundleFlow.asStateFlow()

        private val _patientQrStatusFlow = MutableStateFlow<MedicalQrStatus?>(null)
        val patientQrStatusFlow: StateFlow<MedicalQrStatus?> = _patientQrStatusFlow.asStateFlow()

        fun setLastScannedBundle(bundle: PatientMedicalBundle?) {
            _lastScannedBundleFlow.value = bundle
        }

        fun clearAll() {
            _lastScannedBundleFlow.value = null
            _patientMedicalBundleFlow.value = null
            _patientQrStatusFlow.value = null
        }
    }

    private data class HttpJsonOutcome(
        val json: JSONObject? = null,
        val httpCode: Int = 0,
        val errorMessage: String? = null,
    )

    private suspend fun postJson(endpointPath: String, payload: JSONObject): HttpJsonOutcome {
        return withContext(Dispatchers.IO) {
            val requestBody = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            var lastError: String? = null
            var lastCode = 0
            for (base in BackendConfig.resolveBaseUrls()) {
                try {
                    val req = Request.Builder()
                        .url("$base/$endpointPath")
                        .addHeader("ngrok-skip-browser-warning", "true")
                        .post(requestBody)
                        .build()
                    client.newCall(req).execute().use { response ->
                        val parsed = BackendConfig.parseSafeJsonResponse(response)
                        lastCode = response.code
                        val obj = parsed.json
                        if (obj != null) {
                            BackendConfig.markUrlWorking(base)
                            return@withContext HttpJsonOutcome(json = obj, httpCode = response.code)
                        }
                        BackendConfig.markUrlFailed(base)
                        lastError = parsed.errorMessage ?: "Invalid response from server"
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    BackendConfig.markUrlFailed(base, e)
                    lastError = e.localizedMessage ?: "Network error"
                }
            }
            HttpJsonOutcome(
                json = null,
                httpCode = lastCode,
                errorMessage = lastError ?: "Unable to connect to Safe Fall backend server.",
            )
        }
    }

    suspend fun fetchPatientQrStatus(email: String, autoCreate: Boolean = false): Result<MedicalQrStatus> =
        managePatientQrToken(email = email, action = "fetch", autoCreate = autoCreate)

    suspend fun generatePatientQrToken(email: String): Result<MedicalQrStatus> =
        managePatientQrToken(email = email, action = "generate")

    suspend fun regeneratePatientQrToken(email: String): Result<MedicalQrStatus> =
        managePatientQrToken(email = email, action = "refresh")

    suspend fun revokePatientQrToken(email: String): Result<MedicalQrStatus> =
        managePatientQrToken(email = email, action = "revoke")

    suspend fun setPatientQrConsent(email: String, enabled: Boolean): Result<MedicalQrStatus> =
        managePatientQrToken(email = email, action = "set_consent", consentEnabled = enabled)

    private suspend fun managePatientQrToken(
        email: String,
        action: String,
        consentEnabled: Boolean? = null,
        autoCreate: Boolean? = null,
    ): Result<MedicalQrStatus> {
        val session = sessionManager?.getSession()
        if (session?.isCaregiver == true) {
            return Result.failure(SecurityException("Caregivers cannot manage Patient Medical QR tokens."))
        }
        val cleanEmail = email.ifBlank { session?.userEmail.orEmpty() }.trim()
        if (cleanEmail.isBlank()) {
            return Result.failure(IllegalArgumentException("Patient email is required."))
        }
        val payload = JSONObject().apply {
            put("action", action)
            put("email", cleanEmail)
            put("actor_email", session?.actorEmail?.ifBlank { cleanEmail } ?: cleanEmail)
            if (consentEnabled != null) put("consent_enabled", consentEnabled)
            if (autoCreate != null) put("auto_create", autoCreate)
        }
        val outcome = postJson("medical/medical_qr_token.php", payload)
        val obj = outcome.json
            ?: return Result.failure(IllegalStateException(outcome.errorMessage ?: "Server unreachable"))
        if (!obj.optBoolean("success", false)) {
            return Result.failure(IllegalStateException(obj.optString("message", "Request failed")))
        }
        val status = parseQrStatus(obj)
        _patientQrStatusFlow.value = status
        return Result.success(status)
    }

    suspend fun scanPatientMedicalQr(
        caregiverEmail: String,
        rawQrPayload: String,
    ): MedicalQrScanResult {
        val session = sessionManager?.getSession()
        if (session != null && session.isLoggedIn && !session.isCaregiver) {
            return MedicalQrScanResult(
                success = false,
                message = "Access denied: Only Caregiver accounts can scan Patient Medical QR codes.",
                httpCode = 403,
            )
        }
        val token = MedicalQrCodec.extractTokenFromQrPayload(rawQrPayload)
            ?: return MedicalQrScanResult(
                success = false,
                message = "Unrecognized QR code. Please scan a valid Safe Fall Patient Medical QR code.",
                httpCode = 400,
            )

        val actor = caregiverEmail.ifBlank { session?.userEmail.orEmpty() }.trim()
        if (actor.isBlank()) {
            return MedicalQrScanResult(
                success = false,
                message = "Please sign in with a Caregiver account to scan medical QR codes.",
                httpCode = 401,
            )
        }

        val payload = JSONObject().apply {
            put("caregiver_email", actor)
            put("actor_email", actor)
            put("qr_payload", MedicalQrCodec.buildQrPayload(token))
            put("qr_token", token)
        }
        val outcome = postJson("medical/scan_medical_qr.php", payload)
        val obj = outcome.json ?: return MedicalQrScanResult(
            success = false,
            message = outcome.errorMessage ?: "Unable to verify QR code with server.",
            httpCode = outcome.httpCode,
        )

        val ok = obj.optBoolean("success", false)
        val msg = obj.optString("message", if (ok) "Verified" else "Verification failed")
        if (!ok || !obj.optBoolean("access_verified", false)) {
            return MedicalQrScanResult(success = false, message = msg, httpCode = outcome.httpCode)
        }

        val medObj = obj.optJSONObject("medical_profile")
            ?: return MedicalQrScanResult(
                success = false,
                message = "Medical profile payload was missing from server response.",
                httpCode = outcome.httpCode,
            )

        val bundle = parseMedicalBundle(
            obj = medObj,
            scannedAt = obj.optString("scanned_at", ""),
            relationship = obj.optString("relationship", "Caregiver"),
            tokenExpiresAt = obj.optString("token_expires_at", ""),
        )
        _lastScannedBundleFlow.value = bundle
        return MedicalQrScanResult(
            success = true,
            message = msg,
            httpCode = outcome.httpCode,
            bundle = bundle,
        )
    }

    suspend fun fetchPatientMedicalProfile(
        patientEmail: String,
        actorEmail: String = "",
    ): MedicalRecordActionResult {
        if (patientEmail.isBlank()) {
            return MedicalRecordActionResult(false, "Patient email is required.")
        }
        val payload = JSONObject().apply {
            put("action", "fetch")
            put("email", patientEmail)
            if (actorEmail.isNotBlank()) put("actor_email", actorEmail)
        }
        return executeMedicalRecordAction(payload)
    }

    suspend fun updateMedicalSummary(
        patientEmail: String,
        bloodGroup: String,
        conditionsSummary: String,
        allergies: String,
        medicalHistory: String,
        precautions: String,
        emergencyMedicines: String,
        emergencyInstructions: String,
    ): MedicalRecordActionResult {
        val payload = JSONObject().apply {
            put("action", "update_medical_summary")
            put("email", patientEmail)
            put("actor_email", sessionManager?.getSession()?.actorEmail?.ifBlank { patientEmail } ?: patientEmail)
            put("blood_group", bloodGroup.trim())
            put("medical_conditions", conditionsSummary.trim())
            put("allergies", allergies.trim())
            put("medical_history", medicalHistory.trim())
            put("medical_precautions", precautions.trim())
            put("emergency_medicines", emergencyMedicines.trim())
            put("emergency_medical_info", emergencyInstructions.trim())
        }
        return executeMedicalRecordAction(payload)
    }

    suspend fun addCondition(
        patientEmail: String,
        diseaseName: String,
        diagnosisDate: String,
        severity: String,
        notes: String,
        isCritical: Boolean,
    ): MedicalRecordActionResult {
        val payload = JSONObject().apply {
            put("action", "add_condition")
            put("email", patientEmail)
            put("actor_email", patientEmail)
            put("disease_name", diseaseName.trim())
            put("diagnosis_date", diagnosisDate.trim())
            put("severity", severity.trim())
            put("notes", notes.trim())
            put("is_critical", isCritical)
        }
        return executeMedicalRecordAction(payload)
    }

    suspend fun deleteCondition(patientEmail: String, id: String): MedicalRecordActionResult {
        val payload = JSONObject().apply {
            put("action", "delete_condition")
            put("email", patientEmail)
            put("actor_email", patientEmail)
            put("id", id)
        }
        return executeMedicalRecordAction(payload)
    }

    suspend fun addTreatment(
        patientEmail: String,
        diseaseName: String,
        treatmentType: String,
        hospitalName: String,
        doctorName: String,
        frequency: String,
        nextTreatmentDate: String,
        instructions: String,
    ): MedicalRecordActionResult {
        val payload = JSONObject().apply {
            put("action", "add_treatment")
            put("email", patientEmail)
            put("actor_email", patientEmail)
            put("disease_name", diseaseName.trim())
            put("treatment_type", treatmentType.trim())
            put("hospital_name", hospitalName.trim())
            put("doctor_name", doctorName.trim())
            put("frequency", frequency.trim())
            put("next_treatment_date", nextTreatmentDate.trim())
            put("instructions", instructions.trim())
        }
        return executeMedicalRecordAction(payload)
    }

    suspend fun deleteTreatment(patientEmail: String, id: String): MedicalRecordActionResult {
        val payload = JSONObject().apply {
            put("action", "delete_treatment")
            put("email", patientEmail)
            put("actor_email", patientEmail)
            put("id", id)
        }
        return executeMedicalRecordAction(payload)
    }

    suspend fun addAppointment(
        patientEmail: String,
        appointmentDate: String,
        appointmentTime: String,
        hospitalName: String,
        doctorName: String,
        reason: String,
        status: String = "UPCOMING",
        notes: String = "",
    ): MedicalRecordActionResult {
        val payload = JSONObject().apply {
            put("action", "add_appointment")
            put("email", patientEmail)
            put("actor_email", patientEmail)
            put("appointment_date", appointmentDate.trim())
            put("appointment_time", appointmentTime.trim())
            put("hospital_name", hospitalName.trim())
            put("doctor_name", doctorName.trim())
            put("reason", reason.trim())
            put("status", status.trim())
            put("notes", notes.trim())
        }
        return executeMedicalRecordAction(payload)
    }

    suspend fun deleteAppointment(patientEmail: String, id: String): MedicalRecordActionResult {
        val payload = JSONObject().apply {
            put("action", "delete_appointment")
            put("email", patientEmail)
            put("actor_email", patientEmail)
            put("id", id)
        }
        return executeMedicalRecordAction(payload)
    }

    private suspend fun executeMedicalRecordAction(payload: JSONObject): MedicalRecordActionResult {
        val outcome = postJson("medical/patient_medical_records.php", payload)
        val obj = outcome.json ?: return MedicalRecordActionResult(
            success = false,
            message = outcome.errorMessage ?: "Server unreachable",
        )
        val ok = obj.optBoolean("success", false)
        val msg = obj.optString("message", if (ok) "Updated" else "Operation failed")
        val medObj = obj.optJSONObject("medical_profile")
        val bundle = medObj?.let { parseMedicalBundle(it) }
        if (bundle != null) {
            _patientMedicalBundleFlow.value = bundle
        }
        return MedicalRecordActionResult(success = ok, message = msg, bundle = bundle)
    }

    private fun parseQrStatus(obj: JSONObject): MedicalQrStatus {
        val tokenObj = obj.optJSONObject("token")
        val logsArr = obj.optJSONArray("access_logs") ?: JSONArray()
        val logs = buildList {
            for (i in 0 until logsArr.length()) {
                val item = logsArr.optJSONObject(i) ?: continue
                add(
                    MedicalQrAccessLog(
                        id = item.optString("id", ""),
                        caregiverEmail = item.optString("caregiver_email", ""),
                        caregiverName = item.optString("caregiver_name", ""),
                        accessStatus = item.optString("access_status", ""),
                        reason = item.optString("reason", ""),
                        accessedAt = item.optString("accessed_at", ""),
                    ),
                )
            }
        }
        return MedicalQrStatus(
            consentEnabled = obj.optBoolean("consent_enabled", true),
            hasActiveToken = obj.optBoolean("has_active_token", tokenObj != null),
            tokenId = tokenObj?.optString("id", "").orEmpty(),
            qrToken = tokenObj?.optString("qr_token", "").orEmpty(),
            qrPayload = tokenObj?.optString("qr_payload", "").orEmpty(),
            expiresAt = tokenObj?.optString("expires_at", "").orEmpty(),
            createdAt = tokenObj?.optString("created_at", "").orEmpty(),
            accessLogs = logs,
        )
    }

    private fun parseContactsList(arr: JSONArray?): List<PatientMedicalEmergencyContact> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    PatientMedicalEmergencyContact(
                        id = o.optString("id", ""),
                        name = o.optString("name", ""),
                        relation = o.optString("relation", ""),
                        phone = o.optString("phone", ""),
                        isPrimary = o.optBoolean("is_primary", false),
                    ),
                )
            }
        }
    }

    private fun parseMedicalBundle(
        obj: JSONObject,
        scannedAt: String = "",
        relationship: String = "",
        tokenExpiresAt: String = "",
    ): PatientMedicalBundle {
        val infoObj = obj.optJSONObject("patient_info") ?: JSONObject()
        val condSecObj = obj.optJSONObject("medical_conditions_section") ?: JSONObject()
        val emergObj = obj.optJSONObject("emergency_profile") ?: JSONObject()

        val patientInfo = ScannedPatientInfo(
            id = infoObj.optString("id", ""),
            patientCode = infoObj.optString("patient_code", ""),
            fullName = infoObj.optString("fullname", ""),
            email = infoObj.optString("email", ""),
            phone = infoObj.optString("phone", ""),
            dateOfBirth = infoObj.optString("dob", ""),
            age = if (infoObj.has("age") && !infoObj.isNull("age")) infoObj.optInt("age") else null,
            gender = infoObj.optString("gender", ""),
            bloodGroup = infoObj.optString("blood_group", ""),
            homeAddress = infoObj.optString("home_address", ""),
            profilePhotoUri = infoObj.optString("profile_photo", "").takeIf { it.isNotBlank() },
            emergencyContacts = parseContactsList(infoObj.optJSONArray("emergency_contacts")),
        )

        val condArr = condSecObj.optJSONArray("items") ?: JSONArray()
        val conditionItems = buildList {
            for (i in 0 until condArr.length()) {
                val c = condArr.optJSONObject(i) ?: continue
                add(
                    MedicalConditionEntry(
                        id = c.optString("id", ""),
                        diseaseName = c.optString("disease_name", ""),
                        diagnosisDate = c.optString("diagnosis_date", ""),
                        severity = c.optString("severity", "Moderate"),
                        notes = c.optString("notes", ""),
                        isCritical = c.optBoolean("is_critical", false),
                    ),
                )
            }
        }
        val conditionsSection = ScannedConditionsSection(
            summaryConditions = condSecObj.optString("summary_conditions", ""),
            allergies = condSecObj.optString("allergies", ""),
            medicalHistory = condSecObj.optString("medical_history", ""),
            precautions = condSecObj.optString("precautions", ""),
            items = conditionItems,
        )

        val medsArr = obj.optJSONArray("regular_medicines") ?: JSONArray()
        val meds = buildList {
            for (i in 0 until medsArr.length()) {
                val m = medsArr.optJSONObject(i) ?: continue
                add(
                    ScannedMedicationEntry(
                        id = m.optString("id", ""),
                        name = m.optString("name", ""),
                        dosage = m.optString("dosage", ""),
                        tabletCount = m.optString("tablet_count", "1 tablet"),
                        scheduledTime = m.optString("scheduled_time", ""),
                        scheduleSlot = m.optString("schedule_slot", ""),
                        foodTiming = m.optString("food_timing", ""),
                        startDate = m.optString("start_date", ""),
                        endDate = m.optString("end_date", ""),
                        frequency = m.optString("frequency", "DAILY"),
                        instructions = m.optString("instructions", ""),
                        notes = m.optString("notes", ""),
                        todayStatus = m.optString("today_status", "PENDING"),
                        takenCount = m.optInt("taken_count", 0),
                        missedCount = m.optInt("missed_count", 0),
                        trackedDoses = m.optInt("tracked_doses", 0),
                        adherencePct = if (m.has("adherence_pct") && !m.isNull("adherence_pct")) m.optInt("adherence_pct") else null,
                        lastTakenAt = m.optString("last_taken_at", ""),
                        reminderEnabled = m.optBoolean("reminder_enabled", true),
                    ),
                )
            }
        }

        val treatArr = obj.optJSONArray("treatment_details") ?: JSONArray()
        val treatments = buildList {
            for (i in 0 until treatArr.length()) {
                val t = treatArr.optJSONObject(i) ?: continue
                add(
                    RegularTreatmentEntry(
                        id = t.optString("id", ""),
                        diseaseName = t.optString("disease_name", ""),
                        treatmentType = t.optString("treatment_type", ""),
                        hospitalName = t.optString("hospital_name", ""),
                        doctorName = t.optString("doctor_name", ""),
                        frequency = t.optString("frequency", ""),
                        nextTreatmentDate = t.optString("next_treatment_date", ""),
                        instructions = t.optString("instructions", ""),
                    ),
                )
            }
        }

        val apptArr = obj.optJSONArray("appointments") ?: JSONArray()
        val appointments = buildList {
            for (i in 0 until apptArr.length()) {
                val a = apptArr.optJSONObject(i) ?: continue
                add(
                    MedicalAppointmentEntry(
                        id = a.optString("id", ""),
                        appointmentDate = a.optString("appointment_date", ""),
                        appointmentTime = a.optString("appointment_time", ""),
                        hospitalName = a.optString("hospital_name", ""),
                        doctorName = a.optString("doctor_name", ""),
                        reason = a.optString("reason", ""),
                        status = a.optString("status", "UPCOMING"),
                        isNextUpcoming = a.optBoolean("is_next_upcoming", false),
                        isMissed = a.optBoolean("is_missed", false),
                        notes = a.optString("notes", ""),
                    ),
                )
            }
        }

        val emergencyProfile = ScannedEmergencyMedicalProfile(
            bloodGroup = emergObj.optString("blood_group", ""),
            seriousAllergies = emergObj.optString("serious_allergies", ""),
            criticalDiseases = emergObj.optString("critical_diseases", ""),
            emergencyMedicines = emergObj.optString("emergency_medicines", ""),
            emergencyInstructions = emergObj.optString("emergency_instructions", ""),
            emergencyContacts = parseContactsList(emergObj.optJSONArray("emergency_contacts")),
        )

        return PatientMedicalBundle(
            patientInfo = patientInfo,
            conditionsSection = conditionsSection,
            regularMedicines = meds,
            treatmentDetails = treatments,
            appointments = appointments,
            emergencyProfile = emergencyProfile,
            scannedAt = scannedAt,
            relationship = relationship,
            tokenExpiresAt = tokenExpiresAt,
        )
    }
}
