package com.example.simats.ui.help_support

import androidx.lifecycle.ViewModel
import com.example.simats.data.repository.HelpSupportRepository
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class HelpSupportViewModel(
    repository: HelpSupportRepository = HelpSupportRepository(),
) : ViewModel() {

    private val data = repository.getHelpSupportData()

    private val _uiState = MutableStateFlow(
        HelpSupportUiState(
            helpData = data,
        ),
    )
    val uiState: StateFlow<HelpSupportUiState> = _uiState.asStateFlow()

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
