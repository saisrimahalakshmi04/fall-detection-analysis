package com.example.simats.data.repository

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File

data class UserProfile(
    val fullName: String = "Eleanor Williams",
    val dateOfBirth: String = "14 Aug 1954",
    val gender: String = "Woman",
    val phoneNumber: String = "+1 (415) 555-0124",
    val homeAddress: String = "24 Maple Avenue, San Francisco",
    val profilePhotoUri: String? = null,
    val email: String = "eleanor.williams@email.com",
)

object ProfilePhotoHelper {
    fun savePhotoToInternalStorage(context: Context, sourceUri: Uri, email: String = ""): String? {
        return try {
            val safeEmail = if (email.isNotBlank()) {
                email.trim().lowercase().replace("[^a-zA-Z0-9]".toRegex(), "_")
            } else {
                "user"
            }

            // Remove any older photo files for this user
            try {
                context.filesDir.listFiles()?.forEach { file ->
                    if (file.name.startsWith("profile_photo_${safeEmail}_") && file.name.endsWith(".jpg")) {
                        file.delete()
                    }
                }
            } catch (_: Exception) {}

            val fileName = "profile_photo_${safeEmail}_${System.currentTimeMillis()}.jpg"
            val destFile = File(context.filesDir, fileName)

            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            destFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun loadBitmapSafely(context: Context, pathOrUri: String?): ImageBitmap? {
        if (pathOrUri.isNullOrBlank()) return null
        return try {
            val uri = Uri.parse(pathOrUri)
            val scheme = uri.scheme
            val isFile = scheme == "file" || scheme == null || pathOrUri.startsWith("/")
            val filePath = if (scheme == "file") uri.path.orEmpty() else if (isFile) pathOrUri else null

            var file = if (filePath != null) File(filePath) else null
            if (file != null && !file.exists()) {
                val localFile = File(context.filesDir, file.name)
                if (localFile.exists()) {
                    file = localFile
                }
            }

            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (file != null && file.exists() && file.canRead()) {
                BitmapFactory.decodeFile(file.absolutePath, boundsOptions)
            } else if (uri.scheme == "content") {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOptions)
                }
            } else {
                return null
            }

            if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) return null

            var inSampleSize = 1
            val reqSize = 512
            while ((boundsOptions.outHeight / inSampleSize) >= reqSize && (boundsOptions.outWidth / inSampleSize) >= reqSize) {
                inSampleSize *= 2
            }
            val decodeOptions = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }

            val bitmap = if (file != null && file.exists() && file.canRead()) {
                BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
            } else if (uri.scheme == "content") {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOptions)
                }
            } else {
                null
            }
            bitmap?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }
}

class ProfileRepository(
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) {

    private val client = OkHttpClient()

    companion object {
        private var currentProfile = UserProfile()
        private val _userProfileFlow = MutableStateFlow(currentProfile)
        val userProfileFlow: StateFlow<UserProfile> = _userProfileFlow.asStateFlow()

        fun getCurrentProfile(): UserProfile {
            return currentProfile
        }

        fun setCurrentProfile(profile: UserProfile) {
            currentProfile = profile
            _userProfileFlow.value = profile
        }

        fun updateInitialName(name: String, email: String = "", phone: String = "") {
            val newName = if (name.isNotBlank()) name else currentProfile.fullName
            val newEmail = if (email.isNotBlank()) email else currentProfile.email
            val newPhone = if (phone.isNotBlank()) phone else currentProfile.phoneNumber
            currentProfile = currentProfile.copy(
                fullName = newName,
                email = newEmail,
                phoneNumber = newPhone,
            )
            _userProfileFlow.value = currentProfile
        }
    }

    fun getUserProfile(): UserProfile {
        return currentProfile
    }

    fun saveUserProfile(profile: UserProfile): Boolean {
        if (profile.fullName.isBlank() || profile.phoneNumber.isBlank()) {
            return false
        }
        currentProfile = profile
        _userProfileFlow.value = profile
        return true
    }

    suspend fun saveUserProfileToBackend(profile: UserProfile): Boolean {
        val localSuccess = saveUserProfile(profile)
        if (!localSuccess) return false

        // Persist to DataStore Preferences
        try {
            sessionManager?.saveUserProfile(profile)
        } catch (_: Exception) {
            // Safe fallback
        }

        return withContext(Dispatchers.IO) {
            try {
                val json = JSONObject().apply {
                    put("email", profile.email)
                    put("fullname", profile.fullName)
                    put("phone", profile.phoneNumber)
                    put("dob", profile.dateOfBirth)
                    put("gender", profile.gender)
                    put("home_address", profile.homeAddress)
                    put("profile_photo", profile.profilePhotoUri.orEmpty())
                }

                val body = json.toString().toRequestBody(
                    "application/json; charset=utf-8".toMediaType()
                )

                val endpoints = listOf(
                    "https://purchase-blurt-circling.ngrok-free.dev/fall_backend/profile/profile_edit.php",
                    "http://10.0.2.2/fall_backend/profile/profile_edit.php",
                )

                var backendSuccess = false
                for (url in endpoints) {
                    try {
                        val request = Request.Builder()
                            .url(url)
                            .addHeader("ngrok-skip-browser-warning", "true")
                            .post(body)
                            .build()

                        client.newCall(request).execute().use { response ->
                            if (response.isSuccessful) {
                                val respBody = response.body?.string().orEmpty()
                                val obj = JSONObject(respBody)
                                if (obj.optBoolean("success", false)) {
                                    backendSuccess = true
                                }
                            }
                        }
                        if (backendSuccess) break
                    } catch (_: Exception) {
                        // try next endpoint or fallback gracefully
                    }
                }
                true
            } catch (e: Exception) {
                true // Local save succeeded even if backend is offline
            }
        }
    }

    suspend fun fetchProfileFromBackend(email: String): UserProfile? {
        if (email.isBlank()) return null
        return withContext(Dispatchers.IO) {
            try {
                val json = JSONObject().apply {
                    put("email", email)
                }
                val body = json.toString().toRequestBody(
                    "application/json; charset=utf-8".toMediaType()
                )

                val endpoints = listOf(
                    "https://purchase-blurt-circling.ngrok-free.dev/fall_backend/profile/profile_fetch.php",
                    "http://10.0.2.2/fall_backend/profile/profile_fetch.php",
                )

                for (url in endpoints) {
                    try {
                        val request = Request.Builder()
                            .url(url)
                            .addHeader("ngrok-skip-browser-warning", "true")
                            .post(body)
                            .build()

                        client.newCall(request).execute().use { response ->
                            if (response.isSuccessful) {
                                val respBody = response.body?.string().orEmpty()
                                val obj = JSONObject(respBody)
                                if (obj.optBoolean("success", false)) {
                                    val userObj = obj.optJSONObject("profile")
                                    if (userObj != null) {
                                        val backendProfile = UserProfile(
                                            fullName = userObj.optString("fullname", currentProfile.fullName).ifBlank { currentProfile.fullName },
                                            phoneNumber = userObj.optString("phone", currentProfile.phoneNumber).ifBlank { currentProfile.phoneNumber },
                                            dateOfBirth = userObj.optString("dob", currentProfile.dateOfBirth).ifBlank { currentProfile.dateOfBirth },
                                            gender = userObj.optString("gender", currentProfile.gender).ifBlank { currentProfile.gender },
                                            homeAddress = userObj.optString("home_address", currentProfile.homeAddress).ifBlank { currentProfile.homeAddress },
                                            profilePhotoUri = userObj.optString("profile_photo", "").takeIf { it.isNotBlank() } ?: currentProfile.profilePhotoUri,
                                            email = email,
                                        )
                                        return@withContext backendProfile
                                    }
                                }
                            }
                        }
                    } catch (_: Exception) {
                        // try next endpoint
                    }
                }
                null
            } catch (_: Exception) {
                null
            }
        }
    }
}
