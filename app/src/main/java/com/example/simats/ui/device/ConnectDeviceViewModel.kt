package com.example.simats.ui.device

import androidx.lifecycle.ViewModel
import com.example.simats.data.repository.DeviceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class ConnectDeviceViewModel(
    deviceRepository: DeviceRepository = DeviceRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ConnectDeviceUiState(
            devices = deviceRepository.getDiscoveredDevices(),
        ),
    )
    val uiState: StateFlow<ConnectDeviceUiState> = _uiState.asStateFlow()

    fun onSelectDevice(id: String) {
        _uiState.update { it.copy(selectedDeviceId = id) }
    }

    fun onContinueClicked(onSuccess: () -> Unit) {
        onSuccess()
    }
}
