package com.example.simats.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import java.io.IOException

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_session")

data class UserSession(
    val isLoggedIn: Boolean = false,
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val userPhone: String = "",
    val role: String = "PATIENT",
    val patientCode: String = "",
    val linkedPatientEmail: String = "",
    val linkedPatientName: String = "",
    val linkedPatientId: String = "",
    val linkedPatientCode: String = "",
) {
    val isCaregiver: Boolean get() = role.equals("CAREGIVER", ignoreCase = true)
    val actorEmail: String get() = userEmail
    val effectivePatientEmail: String
        get() = if (isCaregiver) linkedPatientEmail else userEmail
}

class SessionManager private constructor(private val context: Context) {

    companion object {
        private val KEY_IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        private val KEY_USER_ID = stringPreferencesKey("user_id")
        private val KEY_USER_NAME = stringPreferencesKey("user_name")
        private val KEY_USER_EMAIL = stringPreferencesKey("user_email")
        private val KEY_USER_PHONE = stringPreferencesKey("user_phone")
        private val KEY_USER_ROLE = stringPreferencesKey("user_role")
        private val KEY_PATIENT_CODE = stringPreferencesKey("user_patient_code")
        private val KEY_LINKED_PATIENT_EMAIL = stringPreferencesKey("linked_patient_email")
        private val KEY_LINKED_PATIENT_NAME = stringPreferencesKey("linked_patient_name")
        private val KEY_LINKED_PATIENT_ID = stringPreferencesKey("linked_patient_id")
        private val KEY_LINKED_PATIENT_CODE = stringPreferencesKey("linked_patient_code")

        private val KEY_PROFILE_FULL_NAME = stringPreferencesKey("profile_full_name")
        private val KEY_PROFILE_DOB = stringPreferencesKey("profile_dob")
        private val KEY_PROFILE_GENDER = stringPreferencesKey("profile_gender")
        private val KEY_PROFILE_PHONE = stringPreferencesKey("profile_phone")
        private val KEY_PROFILE_ADDRESS = stringPreferencesKey("profile_address")
        private val KEY_PROFILE_PHOTO_PATH = stringPreferencesKey("profile_photo_path")
        private val KEY_PROFILE_EMAIL = stringPreferencesKey("profile_email")

        @Volatile
        private var instance: SessionManager? = null

        fun initialize(context: Context): SessionManager {
            return instance ?: synchronized(this) {
                instance ?: SessionManager(context.applicationContext).also { instance = it }
            }
        }

        fun getInstance(): SessionManager? = instance

        fun getInstance(context: Context): SessionManager {
            return instance ?: initialize(context)
        }
    }

    val userSessionFlow: Flow<UserSession> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            UserSession(
                isLoggedIn = preferences[KEY_IS_LOGGED_IN] ?: false,
                userId = preferences[KEY_USER_ID].orEmpty(),
                userName = preferences[KEY_USER_NAME].orEmpty(),
                userEmail = preferences[KEY_USER_EMAIL].orEmpty(),
                userPhone = preferences[KEY_USER_PHONE].orEmpty(),
                role = preferences[KEY_USER_ROLE].orEmpty().ifBlank { "PATIENT" },
                patientCode = preferences[KEY_PATIENT_CODE].orEmpty(),
                linkedPatientEmail = preferences[KEY_LINKED_PATIENT_EMAIL].orEmpty(),
                linkedPatientName = preferences[KEY_LINKED_PATIENT_NAME].orEmpty(),
                linkedPatientId = preferences[KEY_LINKED_PATIENT_ID].orEmpty(),
                linkedPatientCode = preferences[KEY_LINKED_PATIENT_CODE].orEmpty(),
            )
        }

    fun getAppContext(): Context = context

    suspend fun saveSession(
        isLoggedIn: Boolean,
        userName: String,
        userEmail: String,
        userPhone: String = "",
        role: String = "PATIENT",
        userId: String = "",
        patientCode: String = "",
        linkedPatientEmail: String = "",
        linkedPatientName: String = "",
        linkedPatientId: String = "",
        linkedPatientCode: String = "",
    ) {
        context.dataStore.edit { preferences ->
            preferences[KEY_IS_LOGGED_IN] = isLoggedIn
            preferences[KEY_USER_ID] = userId
            preferences[KEY_USER_NAME] = userName
            preferences[KEY_USER_EMAIL] = userEmail
            preferences[KEY_USER_PHONE] = userPhone
            preferences[KEY_USER_ROLE] = if (role.equals("CAREGIVER", ignoreCase = true)) "CAREGIVER" else "PATIENT"
            preferences[KEY_PATIENT_CODE] = patientCode
            preferences[KEY_LINKED_PATIENT_EMAIL] = linkedPatientEmail
            preferences[KEY_LINKED_PATIENT_NAME] = linkedPatientName
            preferences[KEY_LINKED_PATIENT_ID] = linkedPatientId
            preferences[KEY_LINKED_PATIENT_CODE] = linkedPatientCode
        }
    }

    suspend fun saveLinkedPatient(
        patientEmail: String,
        patientName: String,
        patientId: String,
        patientCode: String,
    ) {
        context.dataStore.edit { preferences ->
            preferences[KEY_LINKED_PATIENT_EMAIL] = patientEmail
            preferences[KEY_LINKED_PATIENT_NAME] = patientName
            preferences[KEY_LINKED_PATIENT_ID] = patientId
            preferences[KEY_LINKED_PATIENT_CODE] = patientCode
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { preferences ->
            preferences[KEY_IS_LOGGED_IN] = false
            preferences[KEY_USER_ID] = ""
            preferences[KEY_USER_NAME] = ""
            preferences[KEY_USER_EMAIL] = ""
            preferences[KEY_USER_PHONE] = ""
            preferences[KEY_USER_ROLE] = "PATIENT"
            preferences[KEY_PATIENT_CODE] = ""
            preferences[KEY_LINKED_PATIENT_EMAIL] = ""
            preferences[KEY_LINKED_PATIENT_NAME] = ""
            preferences[KEY_LINKED_PATIENT_ID] = ""
            preferences[KEY_LINKED_PATIENT_CODE] = ""
        }
    }

    suspend fun isLoggedIn(): Boolean {
        return try {
            userSessionFlow.first().isLoggedIn
        } catch (_: Exception) {
            false
        }
    }

    fun getSession(): UserSession {
        return try {
            runBlocking { userSessionFlow.first() }
        } catch (_: Exception) {
            UserSession()
        }
    }

    suspend fun saveUserProfile(profile: UserProfile) {
        val emailKey = profile.email.trim().lowercase().replace("[^a-zA-Z0-9]".toRegex(), "_")
        context.dataStore.edit { preferences ->
            preferences[KEY_PROFILE_FULL_NAME] = profile.fullName
            preferences[KEY_PROFILE_DOB] = profile.dateOfBirth
            preferences[KEY_PROFILE_GENDER] = profile.gender
            preferences[KEY_PROFILE_PHONE] = profile.phoneNumber
            preferences[KEY_PROFILE_ADDRESS] = profile.homeAddress
            preferences[KEY_PROFILE_PHOTO_PATH] = profile.profilePhotoUri.orEmpty()
            preferences[KEY_PROFILE_EMAIL] = profile.email

            if (preferences[KEY_USER_EMAIL].orEmpty().equals(profile.email, ignoreCase = true) && profile.fullName.isNotBlank()) {
                preferences[KEY_USER_NAME] = profile.fullName
            }

            if (emailKey.isNotBlank()) {
                preferences[stringPreferencesKey("user_${emailKey}_fullname")] = profile.fullName
                preferences[stringPreferencesKey("user_${emailKey}_dob")] = profile.dateOfBirth
                preferences[stringPreferencesKey("user_${emailKey}_gender")] = profile.gender
                preferences[stringPreferencesKey("user_${emailKey}_phone")] = profile.phoneNumber
                preferences[stringPreferencesKey("user_${emailKey}_address")] = profile.homeAddress
                preferences[stringPreferencesKey("user_${emailKey}_photo")] = profile.profilePhotoUri.orEmpty()
                preferences[stringPreferencesKey("user_${emailKey}_email")] = profile.email
                preferences[stringPreferencesKey("user_${emailKey}_role")] = profile.role
                preferences[stringPreferencesKey("user_${emailKey}_code")] = profile.patientCode
                preferences[stringPreferencesKey("user_${emailKey}_med_cond")] = profile.medicalConditions
                preferences[stringPreferencesKey("user_${emailKey}_allergies")] = profile.allergies
                preferences[stringPreferencesKey("user_${emailKey}_emerg_med")] = profile.emergencyMedicalInfo
                preferences[stringPreferencesKey("user_${emailKey}_rel")] = profile.relationshipLabel
                if (profile.age != null) {
                    preferences[intPreferencesKey("user_${emailKey}_age")] = profile.age
                }
            }
        }
    }

    suspend fun loadUserProfileForUser(email: String): UserProfile {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank()) return UserProfile()
        val emailKey = cleanEmail.lowercase().replace("[^a-zA-Z0-9]".toRegex(), "_")
        return try {
            val preferences = context.dataStore.data.first()
            val accountName = preferences[stringPreferencesKey("user_${emailKey}_fullname")].orEmpty()
            val savedEmail = preferences[stringPreferencesKey("user_${emailKey}_email")].orEmpty()
                .ifBlank { cleanEmail }

            UserProfile(
                fullName = accountName,
                dateOfBirth = preferences[stringPreferencesKey("user_${emailKey}_dob")].orEmpty(),
                gender = preferences[stringPreferencesKey("user_${emailKey}_gender")].orEmpty(),
                phoneNumber = preferences[stringPreferencesKey("user_${emailKey}_phone")].orEmpty(),
                homeAddress = preferences[stringPreferencesKey("user_${emailKey}_address")].orEmpty(),
                profilePhotoUri = preferences[stringPreferencesKey("user_${emailKey}_photo")].takeIf { !it.isNullOrBlank() },
                email = savedEmail,
                role = preferences[stringPreferencesKey("user_${emailKey}_role")].orEmpty().ifBlank { "PATIENT" },
                patientCode = preferences[stringPreferencesKey("user_${emailKey}_code")].orEmpty(),
                age = preferences[intPreferencesKey("user_${emailKey}_age")],
                medicalConditions = preferences[stringPreferencesKey("user_${emailKey}_med_cond")].orEmpty(),
                allergies = preferences[stringPreferencesKey("user_${emailKey}_allergies")].orEmpty(),
                emergencyMedicalInfo = preferences[stringPreferencesKey("user_${emailKey}_emerg_med")].orEmpty(),
                relationshipLabel = preferences[stringPreferencesKey("user_${emailKey}_rel")].orEmpty(),
            )
        } catch (_: Exception) {
            UserProfile(email = cleanEmail)
        }
    }

    suspend fun saveDashboardData(
        email: String,
        safetyStatus: String,
        safetyHeadline: String,
        safetySubtext: String,
        isMonitoringActive: Boolean,
        connectedDevice: String,
        heartRate: String,
        heartRateStatus: String,
        heartRateTime: String,
        bloodOxygen: String,
        bloodOxygenStatus: String,
        medicationTitle: String,
        medicationSubtitle: String,
        medicationTime: String,
        medicationIsTaken: Boolean,
    ) {
        val emailKey = email.trim().lowercase().replace("[^a-zA-Z0-9]".toRegex(), "_")
        context.dataStore.edit { preferences ->
            preferences[stringPreferencesKey("dash_${emailKey}_safety_status")] = safetyStatus
            preferences[stringPreferencesKey("dash_${emailKey}_safety_headline")] = safetyHeadline
            preferences[stringPreferencesKey("dash_${emailKey}_safety_subtext")] = safetySubtext
            preferences[booleanPreferencesKey("dash_${emailKey}_monitoring_active")] = isMonitoringActive
            preferences[stringPreferencesKey("dash_${emailKey}_connected_device")] = connectedDevice
            preferences[stringPreferencesKey("dash_${emailKey}_heart_rate")] = heartRate
            preferences[stringPreferencesKey("dash_${emailKey}_heart_rate_status")] = heartRateStatus
            preferences[stringPreferencesKey("dash_${emailKey}_heart_rate_time")] = heartRateTime
            preferences[stringPreferencesKey("dash_${emailKey}_blood_oxygen")] = bloodOxygen
            preferences[stringPreferencesKey("dash_${emailKey}_blood_oxygen_status")] = bloodOxygenStatus
            preferences[stringPreferencesKey("dash_${emailKey}_med_title")] = medicationTitle
            preferences[stringPreferencesKey("dash_${emailKey}_med_sub")] = medicationSubtitle
            preferences[stringPreferencesKey("dash_${emailKey}_med_time")] = medicationTime
            preferences[booleanPreferencesKey("dash_${emailKey}_med_taken")] = medicationIsTaken
        }
    }

    suspend fun loadDashboardData(email: String): Map<String, Any?> {
        val emailKey = email.trim().lowercase().replace("[^a-zA-Z0-9]".toRegex(), "_")
        return try {
            val p = context.dataStore.data.first()
            mapOf(
                "safety_status" to p[stringPreferencesKey("dash_${emailKey}_safety_status")],
                "safety_headline" to p[stringPreferencesKey("dash_${emailKey}_safety_headline")],
                "safety_subtext" to p[stringPreferencesKey("dash_${emailKey}_safety_subtext")],
                "monitoring_active" to p[booleanPreferencesKey("dash_${emailKey}_monitoring_active")],
                "connected_device" to p[stringPreferencesKey("dash_${emailKey}_connected_device")],
                "heart_rate" to p[stringPreferencesKey("dash_${emailKey}_heart_rate")],
                "heart_rate_status" to p[stringPreferencesKey("dash_${emailKey}_heart_rate_status")],
                "heart_rate_time" to p[stringPreferencesKey("dash_${emailKey}_heart_rate_time")],
                "blood_oxygen" to p[stringPreferencesKey("dash_${emailKey}_blood_oxygen")],
                "blood_oxygen_status" to p[stringPreferencesKey("dash_${emailKey}_blood_oxygen_status")],
                "med_title" to p[stringPreferencesKey("dash_${emailKey}_med_title")],
                "med_sub" to p[stringPreferencesKey("dash_${emailKey}_med_sub")],
                "med_time" to p[stringPreferencesKey("dash_${emailKey}_med_time")],
                "med_taken" to p[booleanPreferencesKey("dash_${emailKey}_med_taken")],
            )
        } catch (_: Exception) {
            emptyMap()
        }
    }

    suspend fun saveJsonData(key: String, email: String, json: String) {
        val emailKey = email.trim().lowercase().replace("[^a-zA-Z0-9]".toRegex(), "_")
        context.dataStore.edit { preferences ->
            preferences[stringPreferencesKey("data_${key}_${emailKey}")] = json
        }
    }

    suspend fun loadJsonData(key: String, email: String): String? {
        val emailKey = email.trim().lowercase().replace("[^a-zA-Z0-9]".toRegex(), "_")
        return try {
            context.dataStore.data.first()[stringPreferencesKey("data_${key}_${emailKey}")]
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveUnreadCount(email: String, count: Int) {
        val emailKey = email.trim().lowercase().replace("[^a-zA-Z0-9]".toRegex(), "_")
        context.dataStore.edit { preferences ->
            preferences[intPreferencesKey("unread_count_${emailKey}")] = count
        }
    }

    suspend fun loadUnreadCount(email: String): Int {
        val emailKey = email.trim().lowercase().replace("[^a-zA-Z0-9]".toRegex(), "_")
        return try {
            context.dataStore.data.first()[intPreferencesKey("unread_count_${emailKey}")] ?: 0
        } catch (_: Exception) {
            0
        }
    }
}
