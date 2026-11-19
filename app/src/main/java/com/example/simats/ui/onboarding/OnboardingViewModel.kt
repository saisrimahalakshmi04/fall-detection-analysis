package com.example.simats.ui.onboarding

import androidx.lifecycle.ViewModel
import com.example.simats.data.repository.OnboardingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class OnboardingViewModel(
    onboardingRepository: OnboardingRepository = OnboardingRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OnboardingUiState(
            pageData = onboardingRepository.getOnboardingPages(),
            totalPages = onboardingRepository.getOnboardingPages().size,
        ),
    )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun onNextPage(onComplete: () -> Unit) {
        val currentState = _uiState.value
        if (currentState.currentPageIndex < (currentState.totalPages - 1)) {
            _uiState.update { it.copy(currentPageIndex = it.currentPageIndex + 1) }
        } else {
            onComplete()
        }
    }

    fun onSkip(onComplete: () -> Unit) {
        onComplete()
    }
}
