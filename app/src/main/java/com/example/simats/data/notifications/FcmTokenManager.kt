package com.example.simats.data.notifications

import android.content.Context
import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging

object FcmTokenManager {
    private const val TAG = "FcmTokenManager"

    fun syncTokenIfLoggedIn(context: Context, email: String) {
        val userEmail = email.trim()
        if (userEmail.isBlank()) return

        AppFirebaseMessagingService.ensureEmergencyChannel(context)

        try {
            FirebaseMessaging.getInstance().token
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        val token = task.result
                        if (!token.isNullOrBlank()) {
                            Log.d(TAG, "Retrieved FCM Token for $userEmail: $token")
                            AppFirebaseMessagingService.sendTokenToBackend(userEmail, token)
                        }
                    } else {
                        Log.w(TAG, "Fetching FCM registration token failed", task.exception)
                    }
                }
        } catch (e: Exception) {
            Log.e(TAG, "Error initializing FCM token retrieval: ${e.message}")
        }
    }
}
