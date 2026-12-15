package com.example.simats.ui.sos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.ContactsRepository
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.SessionManager
import com.example.simats.data.repository.SosConfirmationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SosConfirmationViewModel(
    private val sosRepository: SosConfirmationRepository = SosConfirmationRepository(),
    private val contactsRepository: ContactsRepository = ContactsRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SosConfirmationUiState(
            confirmationData = sosRepository.buildConfirmationData(
                contacts = ContactsRepository.getCurrentContacts(),
                latestDispatch = ContactsRepository.latestSosDispatchFlow.value,
                isSending = false,
            ),
        ),
    )
    val uiState: StateFlow<SosConfirmationUiState> = _uiState.asStateFlow()

    init {
        // React immediately whenever emergency contacts are added, edited, deleted, or SOS is dispatched
        viewModelScope.launch {
            combine(
                ContactsRepository.contactsFlow,
                ContactsRepository.latestSosDispatchFlow,
            ) { contacts, dispatch ->
                sosRepository.buildConfirmationData(
                    contacts = contacts,
                    latestDispatch = dispatch,
                    isSending = _uiState.value.isSendingSos,
                )
            }.collect { updated ->
                _uiState.update { it.copy(confirmationData = updated) }
            }
        }
        refreshContacts()
    }

    fun refreshContacts() {
        val email = SessionManager.getInstance()?.getSession()?.effectivePatientEmail?.takeIf { it.isNotBlank() }
            ?: ProfileRepository.getCurrentProfile().email.trim()
        if (email.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            contactsRepository.loadContacts(email)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    confirmationData = sosRepository.buildConfirmationData(
                        contacts = ContactsRepository.getCurrentContacts(),
                        latestDispatch = ContactsRepository.latestSosDispatchFlow.value,
                        isSending = false,
                    ),
                )
            }
        }
    }
}
