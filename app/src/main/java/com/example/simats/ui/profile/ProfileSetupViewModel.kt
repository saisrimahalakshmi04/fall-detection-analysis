package com.example.simats.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.SessionManager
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
            role = profile.role.ifBlank { SessionManager.getInstance()?.getSession()?.role ?: "PATIENT" },
            patientCode = profile.patientCode.ifBlank { SessionManager.getInstance()?.getSession()?.patientCode.orEmpty() },
            bloodGroup = profile.bloodGroup,
            medicalConditions = profile.medicalConditions,
            allergies = profile.allergies,
            emergencyMedicalInfo = profile.emergencyMedicalInfo,
            medicalHistory = profile.medicalHistory,
            medicalPrecautions = profile.medicalPrecautions,
            emergencyMedicines = profile.emergencyMedicines,
            relationshipLabel = profile.relationshipLabel.ifBlank { "Family Caregiver" },
        ),
    )
    val uiState: StateFlow<ProfileSetupUiState> = _uiState.asStateFlow()

    fun onFullNameChanged(value: String) {
        _uiState.update { it.copy(fullName = value, initials = calculateInitials(value), errorMessage = null) }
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

    fun onBloodGroupChanged(value: String) {
        _uiState.update { it.copy(bloodGroup = value, errorMessage = null) }
    }

    fun onMedicalConditionsChanged(value: String) {
        _uiState.update { it.copy(medicalConditions = value, errorMessage = null) }
    }

    fun onAllergiesChanged(value: String) {
        _uiState.update { it.copy(allergies = value, errorMessage = null) }
    }

    fun onEmergencyMedicalInfoChanged(value: String) {
        _uiState.update { it.copy(emergencyMedicalInfo = value, errorMessage = null) }
    }

    fun onMedicalHistoryChanged(value: String) {
        _uiState.update { it.copy(medicalHistory = value, errorMessage = null) }
    }

    fun onMedicalPrecautionsChanged(value: String) {
        _uiState.update { it.copy(medicalPrecautions = value, errorMessage = null) }
    }

    fun onEmergencyMedicinesChanged(value: String) {
        _uiState.update { it.copy(emergencyMedicines = value, errorMessage = null) }
    }

    fun onRelationshipLabelChanged(value: String) {
        _uiState.update { it.copy(relationshipLabel = value, errorMessage = null) }
    }

    fun loadCurrentProfile() {
        val current = profileRepository.getUserProfile()
        val session = SessionManager.getInstance()?.getSession()
        _uiState.update {
            it.copy(
                initials = calculateInitials(current.fullName.ifBlank { session?.userName.orEmpty() }),
                profilePhotoUri = current.profilePhotoUri,
                fullName = current.fullName.ifBlank { session?.userName.orEmpty() },
                dateOfBirth = current.dateOfBirth,
                gender = current.gender,
                phoneNumber = current.phoneNumber.ifBlank { session?.userPhone.orEmpty() },
                homeAddress = current.homeAddress,
                email = current.email.ifBlank { session?.userEmail.orEmpty() },
                role = current.role.ifBlank { session?.role ?: "PATIENT" },
                patientCode = current.patientCode.ifBlank { session?.patientCode.orEmpty() },
                bloodGroup = current.bloodGroup,
                medicalConditions = current.medicalConditions,
                allergies = current.allergies,
                emergencyMedicalInfo = current.emergencyMedicalInfo,
                medicalHistory = current.medicalHistory,
                medicalPrecautions = current.medicalPrecautions,
                emergencyMedicines = current.emergencyMedicines,
                relationshipLabel = current.relationshipLabel.ifBlank { "Family Caregiver" },
                errorMessage = null,
                isLoading = false,
                isSaved = false,
            )
        }
    }

    fun onProfilePhotoSelected(uri: String) {
        _uiState.update { it.copy(profilePhotoUri = uri, errorMessage = null) }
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

        val existing = profileRepository.getUserProfile()
        val updatedProfile = existing.copy(
            fullName = state.fullName.trim(),
            dateOfBirth = state.dateOfBirth.trim(),
            gender = state.gender.trim(),
            phoneNumber = state.phoneNumber.trim(),
            homeAddress = state.homeAddress.trim(),
            profilePhotoUri = state.profilePhotoUri,
            email = state.email,
            role = state.role,
            patientCode = state.patientCode,
            bloodGroup = state.bloodGroup.trim(),
            medicalConditions = state.medicalConditions.trim(),
            allergies = state.allergies.trim(),
            emergencyMedicalInfo = state.emergencyMedicalInfo.trim(),
            medicalHistory = state.medicalHistory.trim(),
            medicalPrecautions = state.medicalPrecautions.trim(),
            emergencyMedicines = state.emergencyMedicines.trim(),
            relationshipLabel = state.relationshipLabel.trim(),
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
