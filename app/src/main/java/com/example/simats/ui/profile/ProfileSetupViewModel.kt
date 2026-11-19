package com.example.simats.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ProfileSetupViewModel(
    private val profileRepository: ProfileRepository = ProfileRepository(),
) : ViewModel() {

    private val profile = profileRepository.getUserProfile()

    private val _uiState = MutableStateFlow(
        ProfileSetupUiState(
            initials = calculateInitials(profile.fullName),
            profilePhotoUri = profile.profilePhotoUri,
            fullName = profile.fullName,
            dateOfBirth = profile.dateOfBirth,
            gender = profile.gender,
            phoneNumber = profile.phoneNumber,
            homeAddress = profile.homeAddress,
            email = profile.email,
        ),
    )
    val uiState: StateFlow<ProfileSetupUiState> = _uiState.asStateFlow()

    fun onFullNameChanged(value: String) {
        _uiState.update {
            it.copy(
                fullName = value,
                initials = calculateInitials(value),
                errorMessage = null,
            )
        }
    }

    fun onDateOfBirthChanged(value: String) {
        _uiState.update { it.copy(dateOfBirth = value, errorMessage = null) }
    }

    fun onGenderChanged(value: String) {
        _uiState.update { it.copy(gender = value, errorMessage = null) }
    }

    fun onPhoneNumberChanged(value: String) {
        _uiState.update { it.copy(phoneNumber = value, errorMessage = null) }
    }

    fun onHomeAddressChanged(value: String) {
        _uiState.update { it.copy(homeAddress = value, errorMessage = null) }
    }

    fun loadCurrentProfile() {
        val current = profileRepository.getUserProfile()
        _uiState.update {
            it.copy(
                initials = calculateInitials(current.fullName),
                profilePhotoUri = current.profilePhotoUri,
                fullName = current.fullName,
                dateOfBirth = current.dateOfBirth,
                gender = current.gender,
                phoneNumber = current.phoneNumber,
                homeAddress = current.homeAddress,
                email = current.email,
                errorMessage = null,
                isLoading = false,
                isSaved = false,
            )
        }
    }

    fun onProfilePhotoSelected(uri: String) {
        _uiState.update {
            it.copy(profilePhotoUri = uri, errorMessage = null)
        }
    }

    fun onSaveChanges(onSuccess: () -> Unit) {
        val state = _uiState.value
        if (state.fullName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter your full name.") }
            return
        }
        if (state.phoneNumber.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter your phone number.") }
            return
        }

        val updatedProfile = UserProfile(
            fullName = state.fullName.trim(),
            dateOfBirth = state.dateOfBirth.trim(),
            gender = state.gender.trim(),
            phoneNumber = state.phoneNumber.trim(),
            homeAddress = state.homeAddress.trim(),
            profilePhotoUri = state.profilePhotoUri,
            email = state.email,
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val success = profileRepository.saveUserProfileToBackend(updatedProfile)
            _uiState.update { it.copy(isLoading = false, isSaved = success) }
            if (success) {
                onSuccess()
            } else {
                _uiState.update { it.copy(errorMessage = "Failed to save profile.") }
            }
        }
    }

    fun onSaveAndConnectClicked(onSuccess: () -> Unit) {
        onSaveChanges(onSuccess)
    }

    private fun calculateInitials(name: String): String {
        val parts = name.trim().split("\\s+".toRegex()).filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> "U"
            parts.size == 1 -> parts[0].take(1).uppercase()
            else -> (parts[0].take(1) + parts.last().take(1)).uppercase()
        }
    }
}
