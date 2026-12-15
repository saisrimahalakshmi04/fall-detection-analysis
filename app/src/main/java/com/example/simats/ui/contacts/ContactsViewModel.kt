package com.example.simats.ui.contacts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.simats.data.repository.ContactsRepository
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.SessionManager
import com.example.simats.ui.dashboard.DashboardTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ContactsViewModel(
    private val repository: ContactsRepository = ContactsRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ContactsUiState(
            contactsData = repository.getContactsData(),
        ),
    )
    val uiState: StateFlow<ContactsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                ContactsRepository.contactsFlow,
                ContactsRepository.sosHistoryFlow,
            ) { _, _ ->
                repository.getContactsData()
            }.collect { updatedData ->
                _uiState.update { it.copy(contactsData = updatedData) }
            }
        }
        refreshData()
    }

    private fun currentEmail(): String {
        val sessionEmail = SessionManager.getInstance()?.getSession()?.effectivePatientEmail.orEmpty().trim()
        return sessionEmail.ifBlank { ProfileRepository.getCurrentProfile().email.trim() }
    }

    fun refreshData() {
        val email = currentEmail()
        if (email.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val contactsRes = repository.loadContacts(email)
            repository.loadSosHistory(email)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    contactsData = repository.getContactsData(),
                    errorMessage = if (contactsRes.isFailure && ContactsRepository.getCurrentContacts().isEmpty()) {
                        contactsRes.exceptionOrNull()?.message
                    } else {
                        null
                    },
                )
            }
        }
    }

    fun addContact(
        name: String,
        countryCode: String,
        phoneNumber: String,
        relationship: String,
        isPrimary: Boolean,
        shareLocation: Boolean = true,
        onSuccess: () -> Unit,
    ) {
        val validationError = validate(name, countryCode, phoneNumber, relationship)
        if (validationError != null) {
            _uiState.update { it.copy(errorMessage = validationError) }
            return
        }
        val email = currentEmail()
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null, successMessage = null) }
            val result = repository.addContact(
                email = email,
                contactName = name,
                countryCode = countryCode,
                phoneNumber = phoneNumber,
                relationship = relationship,
                isPrimary = isPrimary,
                shareLocation = shareLocation,
            )
            _uiState.update {
                it.copy(
                    isSaving = false,
                    successMessage = result.getOrNull(),
                    errorMessage = result.exceptionOrNull()?.message,
                )
            }
            if (result.isSuccess) onSuccess()
        }
    }

    fun updateContact(
        id: String,
        name: String,
        countryCode: String,
        phoneNumber: String,
        relationship: String,
        isPrimary: Boolean,
        shareLocation: Boolean = true,
        onSuccess: () -> Unit,
    ) {
        val validationError = validate(name, countryCode, phoneNumber, relationship)
        if (validationError != null) {
            _uiState.update { it.copy(errorMessage = validationError) }
            return
        }
        val email = currentEmail()
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null, successMessage = null) }
            val result = repository.updateContact(
                email = email,
                id = id,
                contactName = name,
                countryCode = countryCode,
                phoneNumber = phoneNumber,
                relationship = relationship,
                isPrimary = isPrimary,
                shareLocation = shareLocation,
            )
            _uiState.update {
                it.copy(
                    isSaving = false,
                    successMessage = result.getOrNull(),
                    errorMessage = result.exceptionOrNull()?.message,
                )
            }
            if (result.isSuccess) onSuccess()
        }
    }

    fun deleteContact(id: String, onSuccess: () -> Unit) {
        val email = currentEmail()
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null, successMessage = null) }
            val result = repository.deleteContact(email, id)
            _uiState.update {
                it.copy(
                    isSaving = false,
                    successMessage = result.getOrNull(),
                    errorMessage = result.exceptionOrNull()?.message,
                )
            }
            if (result.isSuccess) onSuccess()
        }
    }

    private fun validate(
        name: String,
        countryCode: String,
        phoneNumber: String,
        relationship: String,
    ): String? {
        if (name.trim().isEmpty()) return "Please enter the contact name."
        if (!Regex("^\\+[0-9]{1,4}$").matches(countryCode.trim())) {
            return "Country code must start with + followed by 1–4 digits (e.g. +91, +1)."
        }
        val digits = phoneNumber.replace(Regex("\\D+"), "")
        if (digits.length < 7 || digits.length > 15) {
            return "Please enter a valid mobile number (7 to 15 digits)."
        }
        if (relationship.trim().isEmpty()) return "Please specify the relationship."
        return null
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    fun onTabSelected(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
