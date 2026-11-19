package com.example.simats.ui.emergency

import com.example.simats.data.repository.EmergencyAlertData

data class EmergencyAlertUiState(
    val alertData: EmergencyAlertData = EmergencyAlertData(),
    val countdownSeconds: Int = 26,
    val isSendingSos: Boolean = false,
    val isSosSent: Boolean = false,
    val isAlertCancelled: Boolean = false,
)
