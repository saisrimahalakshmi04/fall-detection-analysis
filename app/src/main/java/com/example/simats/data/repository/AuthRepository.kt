package com.example.simats.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AuthResult(
    val success: Boolean,
    val message: String,
    val userName: String = "",
    val role: String = "PATIENT",
)

class AuthRepository(
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun authenticate(email: String, pass: String): AuthResult {
        return withContext(Dispatchers.IO) {
            val json = JSONObject().apply {
                put("email", email)
                put("password", pass)
            }
            val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())

            var lastError = "Unable to connect to server."
            for (base in BackendConfig.getPreferredBaseUrls()) {
                try {
                    val request = Request.Builder()
                        .url("$base/auth/login.php")
                        .addHeader("ngrok-skip-browser-warning", "true")
                        .post(body)
                        .build()

                    client.newCall(request).execute().use { response ->
                        val responseBody = response.body?.string().orEmpty()
                        if (response.isSuccessful && responseBody.isNotBlank()) {
                            BackendConfig.markUrlWorking(base)
                            val result = JSONObject(responseBody)
                            val isSuccess = result.optBoolean("success", false)
                            val user = result.optJSONObject("user")
                            return@withContext AuthResult(
                                success = isSuccess,
                                message = result.optString("message", if (isSuccess) "Login Successful" else "Login failed"),
                                userName = user?.optString("fullname").orEmpty(),
                                role = user?.optString("role", "PATIENT").orEmpty(),
                            )
                        } else {
                            lastError = "Server error (${response.code})"
                        }
                    }
                } catch (e: Exception) {
                    BackendConfig.markUrlFailed(base)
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
    ): AuthResult {
        return withContext(Dispatchers.IO) {
            val json = JSONObject().apply {
                put("fullname", fullName)
                put("email", email)
                put("phone", phone)
                put("password", pass)
                put("role", role)
            }
            val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())

            var lastError = "Unable to connect to server."
            for (base in BackendConfig.getPreferredBaseUrls()) {
                try {
                    val request = Request.Builder()
                        .url("$base/auth/signup.php")
                        .addHeader("ngrok-skip-browser-warning", "true")
                        .post(body)
                        .build()

                    client.newCall(request).execute().use { response ->
                        val responseBody = response.body?.string().orEmpty()
                        if (response.isSuccessful && responseBody.isNotBlank()) {
                            BackendConfig.markUrlWorking(base)
                            val result = JSONObject(responseBody)
                            return@withContext AuthResult(
                                success = result.optBoolean("success", false),
                                message = result.optString("message", "Registration response received"),
                                userName = fullName,
                                role = role,
                            )
                        } else {
                            lastError = "Server error (${response.code})"
                        }
                    }
                } catch (e: Exception) {
                    BackendConfig.markUrlFailed(base)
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
    ) {
        sessionManager?.saveSession(isLoggedIn, userName, email, phone)
    }

    suspend fun clearSession() {
        sessionManager?.clearSession()
    }

    suspend fun isUserLoggedIn(): Boolean {
        return sessionManager?.isLoggedIn() ?: false
    }

    suspend fun getUserSession(): UserSession {
        return sessionManager?.getSession() ?: UserSession()
    }
}
