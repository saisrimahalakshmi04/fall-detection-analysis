package com.example.simats.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class LinkedPatientSummary(
    val linkId: String = "",
    val patientId: String = "",
    val patientCode: String = "",
    val fullname: String = "",
    val email: String = "",
    val phone: String = "",
    val relationship: String = "Family Caregiver",
    val dob: String = "",
    val age: Int? = null,
    val gender: String = "",
    val homeAddress: String = "",
    val profilePhoto: String = "",
    val medicalConditions: String = "",
    val allergies: String = "",
    val emergencyMedicalInfo: String = "",
)

data class LinkedCaregiverSummary(
    val linkId: String = "",
    val caregiverId: String = "",
    val fullname: String = "",
    val email: String = "",
    val phone: String = "",
    val relationship: String = "Family Caregiver",
)

data class AuthResult(
    val success: Boolean,
    val message: String,
    val userId: String = "",
    val userName: String = "",
    val email: String = "",
    val phone: String = "",
    val role: String = "PATIENT",
    val patientCode: String = "",
    val linkedPatients: List<LinkedPatientSummary> = emptyList(),
)

class AuthRepository(
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) {

    private val client get() = BackendConfig.httpClient

    suspend fun authenticate(
        identifier: String,
        pass: String,
        expectedRole: String = "",
    ): AuthResult {
        return withContext(Dispatchers.IO) {
            val json = JSONObject().apply {
                put("identifier", identifier.trim())
                put("email", identifier.trim())
                put("password", pass)
                if (expectedRole.isNotBlank()) {
                    put("expected_role", expectedRole.uppercase())
                }
            }
            val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())

            var lastError = "Unable to connect to server."
            for (base in BackendConfig.resolveBaseUrls()) {
                try {
                    val request = Request.Builder()
                        .url("$base/auth/login.php")
                        .addHeader("ngrok-skip-browser-warning", "true")
                        .post(body)
                        .build()

                    client.newCall(request).execute().use { response ->
                        val safe = BackendConfig.parseSafeJsonResponse(response)
                        val result = safe.json
                        if (result == null) {
                            BackendConfig.markUrlFailed(base)
                            lastError = safe.errorMessage
                        } else {
                            BackendConfig.markUrlWorking(base)
                            val isSuccess = safe.isHttpSuccess && result.optBoolean("success", false)
                            val user = result.optJSONObject("user")
                            val role = user?.optString("role")
                                ?.takeIf { it.isNotBlank() }
                                ?: result.optString("actual_role").ifBlank { "PATIENT" }
                            val linkedPatients = parseLinkedPatients(result.optJSONArray("linked_patients"))

                            if (isSuccess && expectedRole.isNotBlank() && !role.equals(expectedRole, ignoreCase = true)) {
                                val actualLabel = if (role.equals("CAREGIVER", ignoreCase = true)) "Caregiver" else "Patient"
                                return@withContext AuthResult(
                                    success = false,
                                    message = "Access denied: This account is registered as a $actualLabel.",
                                    role = role,
                                )
                            }

                            return@withContext AuthResult(
                                success = isSuccess,
                                message = result.optString("message").ifBlank {
                                    safe.errorMessage.ifBlank { if (isSuccess) "Login Successful" else "Login failed" }
                                },
                                userId = user?.optString("id").orEmpty(),
                                userName = user?.optString("fullname").orEmpty(),
                                email = user?.optString("email", identifier.trim()).orEmpty(),
                                phone = user?.optString("phone").orEmpty(),
                                role = role,
                                patientCode = user?.optString("patient_code").orEmpty(),
                                linkedPatients = linkedPatients,
                            )
                        }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    BackendConfig.markUrlFailed(base, e)
                    lastError = e.message ?: "Connection failed"
                }
            }
            AuthResult(false, lastError)
        }
    }

    suspend fun register(
        fullName: String,
        email: String,
        phone: String,
        pass: String,
        role: String = "PATIENT",
        patientIdentifier: String = "",
        relationship: String = "Family Caregiver",
    ): AuthResult {
        return withContext(Dispatchers.IO) {
            val json = JSONObject().apply {
                put("fullname", fullName)
                put("email", email)
                put("phone", phone)
                put("password", pass)
                put("role", role.uppercase())
                if (patientIdentifier.isNotBlank()) {
                    put("patient_identifier", patientIdentifier.trim())
                    put("relationship", relationship.trim())
                }
            }
            val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())

            var lastError = "Unable to connect to server."
            for (base in BackendConfig.resolveBaseUrls()) {
                try {
                    val request = Request.Builder()
                        .url("$base/auth/signup.php")
                        .addHeader("ngrok-skip-browser-warning", "true")
                        .post(body)
                        .build()

                    client.newCall(request).execute().use { response ->
                        val safe = BackendConfig.parseSafeJsonResponse(response)
                        val result = safe.json
                        if (result == null) {
                            BackendConfig.markUrlFailed(base)
                            lastError = safe.errorMessage
                        } else {
                            BackendConfig.markUrlWorking(base)
                            val ok = safe.isHttpSuccess && result.optBoolean("success", false)
                            val userObj = result.optJSONObject("user")
                            val linkedPatients = parseLinkedPatients(result.optJSONArray("linked_patients"))
                            return@withContext AuthResult(
                                success = ok,
                                message = result.optString("message").ifBlank {
                                    safe.errorMessage.ifBlank { if (ok) "Registration Successful" else "Registration failed" }
                                },
                                userId = userObj?.optString("id").orEmpty(),
                                userName = userObj?.optString("fullname", fullName).orEmpty().ifBlank { fullName },
                                email = userObj?.optString("email", email).orEmpty().ifBlank { email },
                                phone = userObj?.optString("phone", phone).orEmpty().ifBlank { phone },
                                role = userObj?.optString("role", role.uppercase()).orEmpty().ifBlank { role.uppercase() },
                                patientCode = userObj?.optString("patient_code").orEmpty(),
                                linkedPatients = linkedPatients,
                            )
                        }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    BackendConfig.markUrlFailed(base, e)
                    lastError = e.message ?: "Connection failed"
                }
            }
            AuthResult(false, lastError)
        }
    }

    suspend fun resetPasswordWithBackend(email: String, newPass: String): AuthResult {
        return withContext(Dispatchers.IO) {
            val json = JSONObject().apply {
                put("email", email.trim())
                put("password", newPass)
            }
            val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())

            var lastError = "Unable to connect to server."
            for (base in BackendConfig.resolveBaseUrls()) {
                try {
                    val request = Request.Builder()
                        .url("$base/auth/forgotpassword.php")
                        .addHeader("ngrok-skip-browser-warning", "true")
                        .post(body)
                        .build()
                    client.newCall(request).execute().use { response ->
                        val safe = BackendConfig.parseSafeJsonResponse(response)
                        val result = safe.json
                        if (result == null) {
                            BackendConfig.markUrlFailed(base)
                            lastError = safe.errorMessage
                        } else {
                            BackendConfig.markUrlWorking(base)
                            val ok = safe.isHttpSuccess && result.optBoolean("success", false)
                            return@withContext AuthResult(
                                success = ok,
                                message = result.optString("message").ifBlank {
                                    safe.errorMessage.ifBlank { "Unable to reset password." }
                                },
                            )
                        }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    BackendConfig.markUrlFailed(base, e)
                    lastError = e.message ?: "Connection failed"
                }
            }
            AuthResult(false, lastError)
        }
    }

    fun resetPassword(code: String, newPass: String): Boolean {
        return code.length == 6 && newPass.isNotBlank()
    }

    suspend fun saveSession(
        isLoggedIn: Boolean,
        userName: String,
        email: String,
        phone: String = "",
        role: String = "PATIENT",
        userId: String = "",
        patientCode: String = "",
        linkedPatientEmail: String = "",
        linkedPatientName: String = "",
        linkedPatientId: String = "",
        linkedPatientCode: String = "",
    ) {
        sessionManager?.saveSession(
            isLoggedIn = isLoggedIn,
            userName = userName,
            userEmail = email,
            userPhone = phone,
            role = role,
            userId = userId,
            patientCode = patientCode,
            linkedPatientEmail = linkedPatientEmail,
            linkedPatientName = linkedPatientName,
            linkedPatientId = linkedPatientId,
            linkedPatientCode = linkedPatientCode,
        )
    }

    suspend fun clearSession() {
        sessionManager?.clearSession()
    }

    suspend fun isUserLoggedIn(): Boolean = sessionManager?.isLoggedIn() ?: false

    suspend fun getUserSession(): UserSession = sessionManager?.getSession() ?: UserSession()

    companion object {
        fun parseLinkedPatients(arr: JSONArray?): List<LinkedPatientSummary> {
            if (arr == null) return emptyList()
            val list = ArrayList<LinkedPatientSummary>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val ageVal = if (obj.has("age") && !obj.isNull("age")) obj.optInt("age") else null
                list.add(
                    LinkedPatientSummary(
                        linkId = obj.optString("link_id"),
                        patientId = obj.optString("patient_id"),
                        patientCode = obj.optString("patient_code"),
                        fullname = obj.optString("fullname"),
                        email = obj.optString("email"),
                        phone = obj.optString("phone"),
                        relationship = obj.optString("relationship", "Family Caregiver"),
                        dob = obj.optString("dob"),
                        age = ageVal,
                        gender = obj.optString("gender"),
                        homeAddress = obj.optString("home_address"),
                        profilePhoto = obj.optString("profile_photo"),
                        medicalConditions = obj.optString("medical_conditions"),
                        allergies = obj.optString("allergies"),
                        emergencyMedicalInfo = obj.optString("emergency_medical_info"),
                    )
                )
            }
            return list
        }

        fun parseLinkedCaregivers(arr: JSONArray?): List<LinkedCaregiverSummary> {
            if (arr == null) return emptyList()
            val list = ArrayList<LinkedCaregiverSummary>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(
                    LinkedCaregiverSummary(
                        linkId = obj.optString("link_id"),
                        caregiverId = obj.optString("caregiver_id"),
                        fullname = obj.optString("fullname"),
                        email = obj.optString("email"),
                        phone = obj.optString("phone"),
                        relationship = obj.optString("relationship", "Family Caregiver"),
                    )
                )
            }
            return list
        }
    }
}
