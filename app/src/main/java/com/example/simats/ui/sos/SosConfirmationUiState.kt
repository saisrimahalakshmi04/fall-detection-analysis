package com.example.simats.ui.sos

import com.example.simats.data.repository.SosConfirmationData

data class SosConfirmationUiState(
    val confirmationData: SosConfirmationData = SosConfirmationData(),
    val isLoading: Boolean = false,
    val isSendingSos: Boolean = false,
)
