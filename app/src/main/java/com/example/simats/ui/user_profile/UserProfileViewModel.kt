package com.example.simats.ui.user_profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.UserProfileRepository
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class UserProfileViewModel(
    private val repository: UserProfileRepository = UserProfileRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        UserProfileUiState(
            profileData = repository.getUserProfileData(),
        ),
    )
    val uiState: StateFlow<UserProfileUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            ProfileRepository.userProfileFlow.collect { profile ->
                _uiState.update { state ->
                    state.copy(
                        profileData = repository.fromUserProfile(profile),
                    )
                }
            }
        }
    }

    fun refreshProfile() {
        _uiState.update {
            it.copy(profileData = repository.getUserProfileData())
        }
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
