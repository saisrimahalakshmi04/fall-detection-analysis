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
import java.io.IOException

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_session")

data class UserSession(
    val isLoggedIn: Boolean = false,
    val userName: String = "",
    val userEmail: String = "",
    val userPhone: String = "",
)

class SessionManager private constructor(private val context: Context) {

    companion object {
        private val KEY_IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        private val KEY_USER_NAME = stringPreferencesKey("user_name")
        private val KEY_USER_EMAIL = stringPreferencesKey("user_email")
        private val KEY_USER_PHONE = stringPreferencesKey("user_phone")

        // Active profile keys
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

        fun getInstance(): SessionManager? {
            return instance
        }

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
                userName = preferences[KEY_USER_NAME].orEmpty(),
                userEmail = preferences[KEY_USER_EMAIL].orEmpty(),
                userPhone = preferences[KEY_USER_PHONE].orEmpty(),
            )
        }

    suspend fun saveSession(
        isLoggedIn: Boolean,
        userName: String,
        userEmail: String,
        userPhone: String = "",
    ) {
        context.dataStore.edit { preferences ->
            preferences[KEY_IS_LOGGED_IN] = isLoggedIn
            preferences[KEY_USER_NAME] = userName
            preferences[KEY_USER_EMAIL] = userEmail
            preferences[KEY_USER_PHONE] = userPhone
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { preferences ->
            preferences[KEY_IS_LOGGED_IN] = false
            preferences[KEY_USER_NAME] = ""
            // We retain user profiles so logging back in restores profile details and photo!
        }
    }

    suspend fun isLoggedIn(): Boolean {
        return try {
            userSessionFlow.first().isLoggedIn
        } catch (_: Exception) {
            false
        }
    }

    suspend fun getSession(): UserSession {
        return try {
            userSessionFlow.first()
        } catch (_: Exception) {
            UserSession()
        }
    }

    suspend fun saveUserProfile(profile: UserProfile) {
        val emailKey = profile.email.trim().lowercase().replace("[^a-zA-Z0-9]".toRegex(), "_")
        context.dataStore.edit { preferences ->
            // Save active profile keys
            preferences[KEY_PROFILE_FULL_NAME] = profile.fullName
            preferences[KEY_PROFILE_DOB] = profile.dateOfBirth
            preferences[KEY_PROFILE_GENDER] = profile.gender
            preferences[KEY_PROFILE_PHONE] = profile.phoneNumber
            preferences[KEY_PROFILE_ADDRESS] = profile.homeAddress
            preferences[KEY_PROFILE_PHOTO_PATH] = profile.profilePhotoUri.orEmpty()
            preferences[KEY_PROFILE_EMAIL] = profile.email

            // Update session user name
            preferences[KEY_USER_NAME] = profile.fullName

            // Save under user-specific account keys
            if (emailKey.isNotBlank()) {
                preferences[stringPreferencesKey("user_${emailKey}_fullname")] = profile.fullName
                preferences[stringPreferencesKey("user_${emailKey}_dob")] = profile.dateOfBirth
                preferences[stringPreferencesKey("user_${emailKey}_gender")] = profile.gender
                preferences[stringPreferencesKey("user_${emailKey}_phone")] = profile.phoneNumber
                preferences[stringPreferencesKey("user_${emailKey}_address")] = profile.homeAddress
                preferences[stringPreferencesKey("user_${emailKey}_photo")] = profile.profilePhotoUri.orEmpty()
                preferences[stringPreferencesKey("user_${emailKey}_email")] = profile.email
            }
        }
    }

    suspend fun loadUserProfileForUser(email: String): UserProfile {
        val emailKey = email.trim().lowercase().replace("[^a-zA-Z0-9]".toRegex(), "_")
        return try {
            val preferences = context.dataStore.data.first()

            val accountName = if (emailKey.isNotBlank()) {
                preferences[stringPreferencesKey("user_${emailKey}_fullname")]
            } else null

            val sessionName = preferences[KEY_USER_NAME].takeIf { !it.isNullOrBlank() }
            val sessionPhone = preferences[KEY_USER_PHONE].takeIf { !it.isNullOrBlank() }

            if (!accountName.isNullOrBlank()) {
                val phone = preferences[stringPreferencesKey("user_${emailKey}_phone")].takeIf { !it.isNullOrBlank() }
                    ?: sessionPhone ?: "+1 (415) 555-0124"
                val address = preferences[stringPreferencesKey("user_${emailKey}_address")].takeIf { !it.isNullOrBlank() }
                    ?: "24 Maple Avenue, San Francisco"
                val dob = preferences[stringPreferencesKey("user_${emailKey}_dob")].takeIf { !it.isNullOrBlank() }
                    ?: "14 Aug 1954"
                val gender = preferences[stringPreferencesKey("user_${emailKey}_gender")].takeIf { !it.isNullOrBlank() }
                    ?: "Woman"
                val photo = preferences[stringPreferencesKey("user_${emailKey}_photo")].takeIf { !it.isNullOrBlank() }
                val savedEmail = preferences[stringPreferencesKey("user_${emailKey}_email")].takeIf { !it.isNullOrBlank() }
                    ?: email.ifBlank { "eleanor.williams@email.com" }

                UserProfile(
                    fullName = accountName,
                    dateOfBirth = dob,
                    gender = gender,
                    phoneNumber = phone,
                    homeAddress = address,
                    profilePhotoUri = photo,
                    email = savedEmail,
                )
            } else {
                val activeName = preferences[KEY_PROFILE_FULL_NAME].takeIf { !it.isNullOrBlank() } ?: sessionName
                if (!activeName.isNullOrBlank()) {
                    UserProfile(
                        fullName = activeName,
                        dateOfBirth = preferences[KEY_PROFILE_DOB].takeIf { !it.isNullOrBlank() } ?: "14 Aug 1954",
                        gender = preferences[KEY_PROFILE_GENDER].takeIf { !it.isNullOrBlank() } ?: "Woman",
                        phoneNumber = preferences[KEY_PROFILE_PHONE].takeIf { !it.isNullOrBlank() } ?: sessionPhone ?: "+1 (415) 555-0124",
                        homeAddress = preferences[KEY_PROFILE_ADDRESS].takeIf { !it.isNullOrBlank() } ?: "24 Maple Avenue, San Francisco",
                        profilePhotoUri = preferences[KEY_PROFILE_PHOTO_PATH].takeIf { !it.isNullOrBlank() },
                        email = preferences[KEY_PROFILE_EMAIL].takeIf { !it.isNullOrBlank() } ?: email.ifBlank { "eleanor.williams@email.com" },
                    )
                } else {
                    UserProfile(
                        fullName = if (sessionName.isNullOrBlank()) "Eleanor Williams" else sessionName,
                        phoneNumber = sessionPhone ?: "+1 (415) 555-0124",
                        email = if (email.isNotBlank()) email else "eleanor.williams@email.com",
                    )
                }
            }
        } catch (_: Exception) {
            UserProfile(email = email)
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
            context.dataStore.data.first()[intPreferencesKey("unread_count_${emailKey}")] ?: 3
        } catch (_: Exception) {
            3
        }
    }
}
