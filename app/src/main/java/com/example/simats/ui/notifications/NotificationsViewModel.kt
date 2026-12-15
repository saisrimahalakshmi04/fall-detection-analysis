package com.example.simats.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.NotificationFilter
import com.example.simats.data.repository.NotificationsRepository
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.SessionManager
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NotificationsViewModel(
    private val repository: NotificationsRepository = NotificationsRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        NotificationsUiState(
            notificationsData = repository.getNotificationsData(),
        ),
    )
    val uiState: StateFlow<NotificationsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            NotificationsRepository.notificationsFlow.collect {
                _uiState.update { it.copy(notificationsData = repository.getNotificationsData()) }
            }
        }
        refreshData()
    }

    private fun resolveOwnEmail(): String {
        val own = SessionManager.getInstance()?.getSession()?.actorEmail.orEmpty().trim()
        return own.ifBlank { ProfileRepository.getCurrentProfile().email.trim() }
    }

    fun refreshData() {
        val email = resolveOwnEmail()
        if (email.isBlank()) return
        viewModelScope.launch {
            repository.loadNotifications(email, forceRefresh = true)
        }
    }

    fun onFilterSelected(filter: NotificationFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun markAsRead(id: String) {
        val email = resolveOwnEmail()
        if (email.isBlank()) return
        viewModelScope.launch {
            repository.markAsRead(email, id)
        }
    }

    fun markAllAsRead() {
        val email = resolveOwnEmail()
        if (email.isBlank()) return
        viewModelScope.launch {
            repository.markAllAsRead(email)
        }
    }
}
