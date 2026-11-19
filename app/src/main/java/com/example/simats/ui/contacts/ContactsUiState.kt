package com.example.simats.ui.contacts

import com.example.simats.data.repository.ContactsData
import com.example.simats.ui.dashboard.DashboardTab

data class ContactsUiState(
    val contactsData: ContactsData = ContactsData(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val selectedTab: DashboardTab = DashboardTab.PROFILE,
)
