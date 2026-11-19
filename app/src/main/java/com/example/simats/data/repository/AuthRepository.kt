package com.example.simats.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

data class AuthResult(
    val success: Boolean,
    val message: String,
    val userName: String = ""
)

class AuthRepository(
    private val sessionManager: SessionManager? = SessionManager.getInstance()
) {

    private val client = OkHttpClient()

    suspend fun authenticate(email: String, pass: String): AuthResult {
        return withContext(Dispatchers.IO) {
            try {
                val json = JSONObject().apply {
                    put("email", email)
                    put("password", pass)
                }

                val body = json.toString().toRequestBody(
                    "application/json; charset=utf-8".toMediaType()
                )

                val request = Request.Builder()
                    .url("https://purchase-blurt-circling.ngrok-free.dev/fall_backend/auth/login.php")
                    .addHeader("ngrok-skip-browser-warning", "true")
                    .post(body)
                    .build()

                client.newCall(request).execute().use { response ->
                    val responseBody = response.body?.string().orEmpty()

                    if (!response.isSuccessful) {
                        AuthResult(false, "Server error: ${response.code}")
                    } else {
                        val result = JSONObject(responseBody)
                        val user = result.optJSONObject("user")

                        AuthResult(
                            result.optBoolean("success"),
                            result.optString("message", "Login failed"),
                            user?.optString("fullname").orEmpty()
                        )
                    }
                }
            } catch (e: Exception) {
                AuthResult(false, "Error: ${e.message}")
            }
        }
    }

    suspend fun register(
        fullName: String,
        email: String,
        phone: String,
        pass: String
    ): AuthResult {
        return withContext(Dispatchers.IO) {
            try {
                val json = JSONObject().apply {
                    put("fullname", fullName)
                    put("email", email)
                    put("phone", phone)
                    put("password", pass)
                }

                val body = json.toString().toRequestBody(
                    "application/json; charset=utf-8".toMediaType()
                )

                val request = Request.Builder()
                    .url("https://purchase-blurt-circling.ngrok-free.dev/fall_backend/auth/signup.php")
                    .addHeader("ngrok-skip-browser-warning", "true")
                    .post(body)
                    .build()

                client.newCall(request).execute().use { response ->
                    val responseBody = response.body?.string().orEmpty()

                    if (!response.isSuccessful) {
                        AuthResult(false, "Server error: ${response.code}")
                    } else {
                        val result = JSONObject(responseBody)
                        AuthResult(
                            result.optBoolean("success"),
                            result.optString("message", "Registration failed")
                        )
                    }
                }
            } catch (e: Exception) {
                AuthResult(false, "Error: ${e.message}")
            }
        }
    }

    fun resetPassword(code: String, newPass: String): Boolean {
        return code.length == 6 && newPass.isNotBlank()
    }

    suspend fun saveSession(
        isLoggedIn: Boolean,
        userName: String,
        email: String,
        phone: String = ""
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
