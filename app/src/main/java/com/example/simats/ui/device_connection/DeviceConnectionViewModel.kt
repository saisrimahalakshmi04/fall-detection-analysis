package com.example.simats.ui.device_connection

import androidx.lifecycle.ViewModel
import com.example.simats.data.repository.DeviceConnectionRepository
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class DeviceConnectionViewModel(
    repository: DeviceConnectionRepository = DeviceConnectionRepository(),
) : ViewModel() {

    private val data = repository.getNetworkDevicesData()

    private val _uiState = MutableStateFlow(
        DeviceConnectionUiState(
            devicesData = data,
        ),
    )
    val uiState: StateFlow<DeviceConnectionUiState> = _uiState.asStateFlow()

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
