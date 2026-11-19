package com.example.simats.ui.notifications

import com.example.simats.data.repository.NotificationFilter
import com.example.simats.data.repository.NotificationsData
import com.example.simats.ui.dashboard.DashboardTab

data class NotificationsUiState(
    val notificationsData: NotificationsData = NotificationsData(),
    val selectedFilter: NotificationFilter = NotificationFilter.ALL,
    val selectedTab: DashboardTab = DashboardTab.ALERTS,
)
