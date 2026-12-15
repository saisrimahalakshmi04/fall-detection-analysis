package com.example.simats.ui.device_connection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.CctvRepository
import com.example.simats.data.repository.DeviceConnectionRepository
import com.example.simats.data.repository.SessionManager
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DeviceConnectionViewModel(
    private val repository: DeviceConnectionRepository = DeviceConnectionRepository(),
    private val cctvRepository: CctvRepository = CctvRepository(),
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        DeviceConnectionUiState(devicesData = repository.getNetworkDevicesData()),
    )
    val uiState: StateFlow<DeviceConnectionUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            CctvRepository.camerasFlow.collect {
                _uiState.update { it.copy(devicesData = repository.getNetworkDevicesData()) }
            }
        }
        val email = sessionManager?.getSession()?.effectivePatientEmail.orEmpty()
        if (email.isNotBlank()) {
            viewModelScope.launch {
                cctvRepository.loadCameras(email)
            }
        }
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
