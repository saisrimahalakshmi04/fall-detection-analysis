package com.example.simats.ui.splash

import androidx.lifecycle.ViewModel
import com.example.simats.data.repository.SplashRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SplashViewModel(
    splashRepository: SplashRepository = SplashRepository(),
) : ViewModel() {

    private val info = splashRepository.getSplashInfo()

    private val _uiState = MutableStateFlow(
        SplashUiState(
            tagText = info.tagText,
            title = info.title,
            subtitle = info.subtitle,
            tagline = info.tagline,
            buttonText = info.buttonText,
            footerText = info.footerText,
        ),
    )
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    fun onGetStartedClicked(onNavigateNext: () -> Unit) {
        onNavigateNext()
    }
}
