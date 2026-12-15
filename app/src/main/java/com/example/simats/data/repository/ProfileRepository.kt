package com.example.simats.data.repository

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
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
import java.io.File

data class UserProfile(
    val fullName: String = "",
    val dateOfBirth: String = "",
    val gender: String = "",
    val phoneNumber: String = "",
    val homeAddress: String = "",
    val profilePhotoUri: String? = null,
    val email: String = "",
    val role: String = "PATIENT",
    val patientCode: String = "",
    val age: Int? = null,
    val bloodGroup: String = "",
    val medicalConditions: String = "",
    val allergies: String = "",
    val emergencyMedicalInfo: String = "",
    val medicalHistory: String = "",
    val medicalPrecautions: String = "",
    val emergencyMedicines: String = "",
    val medicalQrConsent: Boolean = true,
    val relationshipLabel: String = "",
)

object ProfilePhotoHelper {
    fun savePhotoToInternalStorage(context: Context, sourceUri: Uri, email: String = ""): String? {
        return try {
            val safeEmail = if (email.isNotBlank()) {
                email.trim().lowercase().replace("[^a-zA-Z0-9]".toRegex(), "_")
            } else {
                "user"
            }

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

    private val client get() = BackendConfig.httpClient

    companion object {
        private const val CACHE_TTL_MS = 15_000L

        @Volatile
        private var lastFetchedEmail: String = ""

        @Volatile
        private var lastFetchedAtMs: Long = 0L

        private var currentProfile = UserProfile()
        private val _userProfileFlow = MutableStateFlow(currentProfile)
        val userProfileFlow: StateFlow<UserProfile> = _userProfileFlow.asStateFlow()

        fun getCurrentProfile(): UserProfile = currentProfile

        fun setCurrentProfile(profile: UserProfile) {
            if (!lastFetchedEmail.equals(profile.email, ignoreCase = true)) {
                lastFetchedAtMs = 0L
            }
            currentProfile = profile
            _userProfileFlow.value = profile
        }

        fun updateInitialName(
            name: String,
            email: String = "",
            phone: String = "",
            role: String = "",
            patientCode: String = "",
        ) {
            val newName = if (name.isNotBlank()) name else currentProfile.fullName
            val newEmail = if (email.isNotBlank()) email else currentProfile.email
            val newPhone = if (phone.isNotBlank()) phone else currentProfile.phoneNumber
            val newRole = if (role.isNotBlank()) role else currentProfile.role
            val newCode = if (patientCode.isNotBlank()) patientCode else currentProfile.patientCode
            currentProfile = currentProfile.copy(
                fullName = newName,
                email = newEmail,
                phoneNumber = newPhone,
                role = newRole,
                patientCode = newCode,
            )
            _userProfileFlow.value = currentProfile
        }
    }

    fun getUserProfile(): UserProfile = currentProfile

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

        try {
            sessionManager?.saveUserProfile(profile)
        } catch (_: Exception) {}

        val actorEmail = sessionManager?.getSession()?.actorEmail.orEmpty()

        return withContext(Dispatchers.IO) {
            try {
                val json = JSONObject().apply {
                    put("email", profile.email)
                    if (actorEmail.isNotBlank()) put("actor_email", actorEmail)
                    put("fullname", profile.fullName)
                    put("phone", profile.phoneNumber)
                    put("dob", profile.dateOfBirth)
                    put("gender", profile.gender)
                    put("home_address", profile.homeAddress)
                    put("profile_photo", profile.profilePhotoUri.orEmpty())
                    put("blood_group", profile.bloodGroup)
                    put("medical_conditions", profile.medicalConditions)
                    put("allergies", profile.allergies)
                    put("emergency_medical_info", profile.emergencyMedicalInfo)
                    put("medical_history", profile.medicalHistory)
                    put("medical_precautions", profile.medicalPrecautions)
                    put("emergency_medicines", profile.emergencyMedicines)
                    put("medical_qr_consent", profile.medicalQrConsent)
                    put("relationship_label", profile.relationshipLabel)
                    if (profile.age != null) put("age", profile.age)
                }

                val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())

                var backendSuccess = false
                for (base in BackendConfig.resolveBaseUrls()) {
                    try {
                        val request = Request.Builder()
                            .url("$base/profile/profile_edit.php")
                            .addHeader("ngrok-skip-browser-warning", "true")
                            .post(body)
                            .build()

                        client.newCall(request).execute().use { response ->
                            val safe = BackendConfig.parseSafeJsonResponse(response)
                            val obj = safe.json
                            if (obj != null && safe.isHttpSuccess) {
                                if (obj.optBoolean("success", false)) {
                                    BackendConfig.markUrlWorking(base)
                                    lastFetchedAtMs = 0L
                                    backendSuccess = true
                                }
                            } else if (obj == null) {
                                BackendConfig.markUrlFailed(base)
                            }
                        }
                        if (backendSuccess) break
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        BackendConfig.markUrlFailed(base, e)
                    }
                }
                true
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                true
            }
        }
    }

    suspend fun fetchProfileFromBackend(
        email: String,
        forceRefresh: Boolean = false,
        actorEmail: String = "",
    ): UserProfile? {
        if (email.isBlank()) return null
        if (!forceRefresh && lastFetchedEmail.equals(email, ignoreCase = true) &&
            (System.currentTimeMillis() - lastFetchedAtMs) < CACHE_TTL_MS &&
            currentProfile.email.equals(email, ignoreCase = true)
        ) {
            return currentProfile
        }
        return withContext(Dispatchers.IO) {
            try {
                val json = JSONObject().apply {
                    put("email", email)
                    if (actorEmail.isNotBlank()) put("actor_email", actorEmail)
                }
                val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())

                for (base in BackendConfig.resolveBaseUrls()) {
                    try {
                        val request = Request.Builder()
                            .url("$base/profile/profile_fetch.php")
                            .addHeader("ngrok-skip-browser-warning", "true")
                            .post(body)
                            .build()

                        client.newCall(request).execute().use { response ->
                            val safe = BackendConfig.parseSafeJsonResponse(response)
                            val obj = safe.json
                            if (obj != null && safe.isHttpSuccess) {
                                if (obj.optBoolean("success", false)) {
                                    val userObj = obj.optJSONObject("profile")
                                    if (userObj != null) {
                                        BackendConfig.markUrlWorking(base)
                                        val ageVal = if (userObj.has("age") && !userObj.isNull("age")) {
                                            userObj.optInt("age")
                                        } else {
                                            null
                                        }
                                        val backendProfile = UserProfile(
                                            fullName = userObj.optString("fullname", ""),
                                            phoneNumber = userObj.optString("phone", ""),
                                            dateOfBirth = userObj.optString("dob", ""),
                                            gender = userObj.optString("gender", ""),
                                            homeAddress = userObj.optString("home_address", ""),
                                            profilePhotoUri = userObj.optString("profile_photo", "").takeIf { it.isNotBlank() },
                                            email = userObj.optString("email", email).ifBlank { email },
                                            role = userObj.optString("role", "PATIENT").ifBlank { "PATIENT" },
                                            patientCode = userObj.optString("patient_code", ""),
                                            age = ageVal,
                                            bloodGroup = userObj.optString("blood_group", ""),
                                            medicalConditions = userObj.optString("medical_conditions", ""),
                                            allergies = userObj.optString("allergies", ""),
                                            emergencyMedicalInfo = userObj.optString("emergency_medical_info", ""),
                                            medicalHistory = userObj.optString("medical_history", ""),
                                            medicalPrecautions = userObj.optString("medical_precautions", ""),
                                            emergencyMedicines = userObj.optString("emergency_medicines", ""),
                                            medicalQrConsent = userObj.optBoolean("medical_qr_consent", true),
                                            relationshipLabel = userObj.optString("relationship_label", ""),
                                        )
                                        lastFetchedEmail = email
                                        lastFetchedAtMs = System.currentTimeMillis()
                                        return@withContext backendProfile
                                    }
                                }
                            }
                        }
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        BackendConfig.markUrlFailed(base, e)
                    }
                }
                null
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                null
            }
        }
    }

    suspend fun loadProfile(
        email: String,
        actorEmail: String = "",
        forceRefresh: Boolean = false,
    ): UserProfile? {
        val fetched = fetchProfileFromBackend(
            email = email,
            forceRefresh = forceRefresh,
            actorEmail = actorEmail,
        )
        if (fetched != null) {
            setCurrentProfile(fetched)
            try {
                sessionManager?.saveUserProfile(fetched)
            } catch (_: Exception) {}
        }
        return fetched
    }
}
