package com.example.simats

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.example.simats.data.notifications.FcmTokenManager
import com.example.simats.data.notifications.MedicationReminderScheduler
import com.example.simats.data.repository.CctvRepository
import com.example.simats.data.repository.ContactsRepository
import com.example.simats.data.repository.DashboardRepository
import com.example.simats.data.repository.EmergencyRepository
import com.example.simats.data.repository.HistoryRepository
import com.example.simats.data.repository.MedicationRepository
import com.example.simats.data.repository.NotificationsRepository
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.SessionManager
import com.example.simats.data.safezone.SafeZoneRepository
import com.example.simats.ui.safezone.SafeZoneMonitoringScreen
import com.example.simats.ui.analysis.AiAnalysisScreen
import com.example.simats.ui.analytics_reports.DetectionAnalyticsScreen
import com.example.simats.ui.auth.LoggedInUser
import com.example.simats.ui.auth.LoginScreen
import com.example.simats.ui.auth.RegisterScreen
import com.example.simats.ui.auth.ResetPasswordScreen
import com.example.simats.ui.caregiver.CaregiverDashboardScreen
import com.example.simats.ui.contacts.ContactsScreen
import com.example.simats.ui.dashboard.DashboardScreen
import com.example.simats.ui.dashboard.DashboardTab
import com.example.simats.ui.device.ConnectDeviceScreen
import com.example.simats.ui.device_connection.DeviceConnectionScreen
import com.example.simats.ui.emergency.EmergencyAlertScreen
import com.example.simats.ui.health.PatientHealthSummaryScreen
import com.example.simats.ui.help_support.HelpSupportScreen
import com.example.simats.ui.history.FallHistoryScreen
import com.example.simats.ui.location.LiveLocationScreen
import com.example.simats.ui.medication.AddEditMedicationScreen
import com.example.simats.ui.medication.MedicationHistoryScreen
import com.example.simats.ui.medication.MedicationReminderScreen
import com.example.simats.ui.medication.MedicationViewModel
import com.example.simats.ui.monitoring.LiveMonitoringScreen
import com.example.simats.ui.notifications.NotificationsScreen
import com.example.simats.ui.onboarding.OnboardingScreen
import com.example.simats.ui.profile.ProfileSetupScreen
import com.example.simats.ui.reports.ReportsScreen
import com.example.simats.ui.result.DetectionResultScreen
import com.example.simats.ui.risk.AiRiskPredictionScreen
import com.example.simats.ui.safety.SafetyTipsScreen
import com.example.simats.ui.settings.SettingsScreen
import com.example.simats.ui.sos.SosConfirmationScreen
import com.example.simats.ui.splash.SplashScreen
import com.example.simats.ui.theme.FallTheme
import com.example.simats.ui.user_profile.UserProfileScreen
import com.example.simats.ui.vitals.VitalSignsScreen
import kotlinx.coroutines.launch

enum class AppScreen {
    SPLASH,
    ONBOARDING,
    LOGIN,
    REGISTER,
    RESET_PASSWORD,
    PROFILE_SETUP,
    EDIT_PROFILE,
    CONNECT_DEVICE,
    HOME_DASHBOARD,
    LIVE_MONITORING,
    AI_ANALYSIS,
    DETECTION_RESULT,
    EMERGENCY_ALERT,
    SOS_CONFIRMATION,
    EMERGENCY_CONTACTS,
    CAREGIVER_DASHBOARD,
    LIVE_LOCATION,
    HEALTH_SUMMARY,
    VITAL_SIGNS,
    FALL_HISTORY,
    DETECTION_ANALYTICS,
    CARE_REPORTS,
    NOTIFICATIONS,
    MEDICATION_REMINDERS,
    ADD_MEDICATION,
    EDIT_MEDICATION,
    MEDICATION_HISTORY,
    AI_RISK_PREDICTION,
    SAFETY_TIPS,
    DEVICE_CONNECTION,
    SETTINGS_PREFERENCES,
    USER_PROFILE,
    HELP_SUPPORT,
    SAFE_ZONE_MONITORING,
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SessionManager.initialize(applicationContext)
        MedicationReminderScheduler.initialize(applicationContext)
        enableEdgeToEdge()
        setContent {
            FallTheme {
                val sessionManager = remember { SessionManager.getInstance(applicationContext) }
                val coroutineScope = rememberCoroutineScope()
                val dashboardRepo = remember { DashboardRepository(sessionManager) }
                val contactsRepo = remember { ContactsRepository(sessionManager) }
                val medicationRepo = remember { MedicationRepository(sessionManager) }
                val medicationViewModel = remember { MedicationViewModel(medicationRepo) }
                val historyRepo = remember { HistoryRepository(sessionManager) }
                val notificationsRepo = remember { NotificationsRepository(sessionManager) }
                val cctvRepo = remember { CctvRepository(sessionManager) }
                val safeZoneRepo = remember { SafeZoneRepository(sessionManager) }
                val liveMonitoringViewModel = remember {
                    com.example.simats.ui.monitoring.LiveMonitoringViewModel(
                        dashboardRepository = dashboardRepo,
                        historyRepository = historyRepo,
                        notificationsRepository = notificationsRepo,
                        cctvRepository = cctvRepo,
                    )
                }

                var isCheckingSession by remember { mutableStateOf(true) }
                var currentScreen by remember { mutableStateOf(AppScreen.SPLASH) }
                val screenHistory = remember { mutableStateListOf<AppScreen>() }

                fun navigateTo(screen: AppScreen) {
                    if (currentScreen == screen) return
                    when (screen) {
                        AppScreen.HOME_DASHBOARD,
                        AppScreen.LOGIN,
                        AppScreen.SPLASH -> {
                            screenHistory.clear()
                        }
                        AppScreen.FALL_HISTORY,
                        AppScreen.CARE_REPORTS,
                        AppScreen.NOTIFICATIONS,
                        AppScreen.USER_PROFILE -> {
                            // Top-level main tabs keep HOME_DASHBOARD as clean root to prevent tab loops
                            screenHistory.clear()
                            screenHistory.add(AppScreen.HOME_DASHBOARD)
                        }
                        else -> {
                            // Inner screen: remove any prior duplicate to prevent loops, then push previous screen
                            screenHistory.removeAll { it == screen }
                            if (screenHistory.lastOrNull() != currentScreen) {
                                screenHistory.add(currentScreen)
                            }
                        }
                    }
                    currentScreen = screen
                }

                fun navigateToTab(tab: DashboardTab) {
                    val target = when (tab) {
                        DashboardTab.HOME -> AppScreen.HOME_DASHBOARD
                        DashboardTab.HISTORY -> AppScreen.FALL_HISTORY
                        DashboardTab.REPORTS -> AppScreen.CARE_REPORTS
                        DashboardTab.ALERTS -> AppScreen.NOTIFICATIONS
                        DashboardTab.PROFILE -> AppScreen.USER_PROFILE
                    }
                    navigateTo(target)
                }

                fun navigateBack() {
                    if (screenHistory.isNotEmpty()) {
                        currentScreen = screenHistory.removeAt(screenHistory.lastIndex)
                    } else {
                        when (currentScreen) {
                            AppScreen.EDIT_PROFILE -> currentScreen = AppScreen.USER_PROFILE
                            AppScreen.ADD_MEDICATION,
                            AppScreen.EDIT_MEDICATION,
                            AppScreen.MEDICATION_HISTORY -> currentScreen = AppScreen.MEDICATION_REMINDERS
                            AppScreen.USER_PROFILE,
                            AppScreen.SETTINGS_PREFERENCES,
                            AppScreen.HELP_SUPPORT,
                            AppScreen.LIVE_MONITORING,
                            AppScreen.FALL_HISTORY,
                            AppScreen.CARE_REPORTS,
                            AppScreen.EMERGENCY_ALERT,
                            AppScreen.DETECTION_RESULT,
                            AppScreen.AI_ANALYSIS,
                            AppScreen.SOS_CONFIRMATION,
                            AppScreen.EMERGENCY_CONTACTS,
                            AppScreen.CAREGIVER_DASHBOARD,
                            AppScreen.LIVE_LOCATION,
                            AppScreen.HEALTH_SUMMARY,
                            AppScreen.VITAL_SIGNS,
                            AppScreen.DETECTION_ANALYTICS,
                            AppScreen.NOTIFICATIONS,
                            AppScreen.MEDICATION_REMINDERS,
                            AppScreen.AI_RISK_PREDICTION,
                            AppScreen.SAFETY_TIPS,
                            AppScreen.DEVICE_CONNECTION,
                            AppScreen.SAFE_ZONE_MONITORING -> {
                                currentScreen = AppScreen.HOME_DASHBOARD
                            }
                            AppScreen.REGISTER,
                            AppScreen.RESET_PASSWORD,
                            AppScreen.PROFILE_SETUP -> {
                                currentScreen = AppScreen.LOGIN
                            }
                            AppScreen.LOGIN -> {
                                currentScreen = AppScreen.ONBOARDING
                            }
                            else -> {}
                        }
                    }
                }

                // Handle Android system back button consistently
                val canGoBack = currentScreen !in listOf(
                    AppScreen.HOME_DASHBOARD,
                    AppScreen.LOGIN,
                    AppScreen.SPLASH,
                    AppScreen.ONBOARDING,
                )
                BackHandler(enabled = canGoBack) {
                    navigateBack()
                }

                LaunchedEffect(Unit) {
                    val session = sessionManager.getSession()
                    if (session.isLoggedIn) {
                        if (session.userName.isNotBlank()) {
                            LoggedInUser.name = session.userName
                        }
                        val savedProfile = sessionManager.loadUserProfileForUser(session.userEmail)
                        if (savedProfile.fullName.isNotBlank()) {
                            ProfileRepository.setCurrentProfile(savedProfile)
                        } else if (session.userName.isNotBlank()) {
                            ProfileRepository.updateInitialName(session.userName, session.userEmail)
                        }

                        try {
                            val backendProfile = ProfileRepository().fetchProfileFromBackend(session.userEmail)
                            if (backendProfile != null) {
                                ProfileRepository.setCurrentProfile(backendProfile)
                                sessionManager.saveUserProfile(backendProfile)
                            }
                        } catch (_: Exception) {}

                        // Load saved dashboard vitals, contacts, medications, fall records, and notifications
                        try {
                            dashboardRepo.loadSavedVitals(session.userEmail)
                            contactsRepo.loadContacts(session.userEmail)
                            contactsRepo.loadSosHistory(session.userEmail)
                            medicationRepo.loadMedications(session.userEmail)
                            historyRepo.loadHistory(session.userEmail)
                            notificationsRepo.loadNotifications(session.userEmail)
                            cctvRepo.loadCameras(session.userEmail)
                            safeZoneRepo.loadSafeZoneData(session.userEmail)
                        } catch (_: Exception) {}

                        // Sync FCM token with backend
                        FcmTokenManager.syncTokenIfLoggedIn(applicationContext, session.userEmail)

                        val notifTarget = intent?.getStringExtra("navigate_to")
                        currentScreen = when (notifTarget) {
                            "safe_zone" -> AppScreen.SAFE_ZONE_MONITORING
                            "fall_history" -> AppScreen.FALL_HISTORY
                            "notifications" -> AppScreen.NOTIFICATIONS
                            "emergency" -> AppScreen.EMERGENCY_ALERT
                            else -> AppScreen.HOME_DASHBOARD
                        }
                    } else {
                        currentScreen = AppScreen.LOGIN
                    }
                    isCheckingSession = false
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val notifLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.RequestPermission(),
                        onResult = {},
                    )
                    LaunchedEffect(Unit) {
                        if (ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                if (isCheckingSession) {
                    SplashScreen(
                        onGetStarted = {
                            navigateTo(AppScreen.LOGIN)
                        },
                    )
                } else {
                    when (currentScreen) {
                        AppScreen.SPLASH -> {
                            SplashScreen {
                                navigateTo(AppScreen.LOGIN)
                            }
                        }
                        AppScreen.ONBOARDING -> {
                            OnboardingScreen {
                                navigateTo(AppScreen.LOGIN)
                            }
                        }
                        AppScreen.LOGIN -> {
                            LoginScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateRegister = {
                                    navigateTo(AppScreen.REGISTER)
                                },
                                onNavigateResetPassword = {
                                    navigateTo(AppScreen.RESET_PASSWORD)
                                },
                            ) {
                                coroutineScope.launch {
                                    val session = sessionManager.getSession()
                                    dashboardRepo.loadSavedVitals(session.userEmail)
                                    contactsRepo.loadContacts(session.userEmail)
                                    contactsRepo.loadSosHistory(session.userEmail)
                                    medicationRepo.loadMedications(session.userEmail)
                                    historyRepo.loadHistory(session.userEmail)
                                    notificationsRepo.loadNotifications(session.userEmail)
                                    cctvRepo.loadCameras(session.userEmail)
                                    safeZoneRepo.loadSafeZoneData(session.userEmail)
                                }
                                navigateTo(AppScreen.HOME_DASHBOARD)
                            }
                        }
                        AppScreen.REGISTER -> {
                            RegisterScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateLogin = {
                                    navigateTo(AppScreen.LOGIN)
                                },
                            ) {
                                navigateTo(AppScreen.PROFILE_SETUP)
                            }
                        }
                        AppScreen.RESET_PASSWORD -> {
                            ResetPasswordScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateLogin = {
                                    navigateTo(AppScreen.LOGIN)
                                },
                            )
                        }
                        AppScreen.PROFILE_SETUP -> {
                            ProfileSetupScreen(
                                isEditMode = false,
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onCancel = {
                                    navigateBack()
                                },
                                onNavigateNext = {
                                    navigateTo(AppScreen.CONNECT_DEVICE)
                                },
                            )
                        }
                        AppScreen.EDIT_PROFILE -> {
                            ProfileSetupScreen(
                                isEditMode = true,
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onCancel = {
                                    navigateBack()
                                },
                                onNavigateNext = {
                                    navigateBack()
                                },
                            )
                        }
                        AppScreen.CONNECT_DEVICE -> {
                            ConnectDeviceScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                            ) {
                                navigateTo(AppScreen.HOME_DASHBOARD)
                            }
                        }
                        AppScreen.HOME_DASHBOARD -> {
                            DashboardScreen(
                                onNavigateLiveMonitor = {
                                    navigateTo(AppScreen.LIVE_MONITORING)
                                },
                                onNavigateProfile = {
                                    navigateTo(AppScreen.USER_PROFILE)
                                },
                                onNavigateHistory = {
                                    navigateTo(AppScreen.FALL_HISTORY)
                                },
                                onNavigateReports = {
                                    navigateTo(AppScreen.CARE_REPORTS)
                                },
                                onNavigateAlerts = {
                                    navigateTo(AppScreen.NOTIFICATIONS)
                                },
                                onNavigateMedication = {
                                    navigateTo(AppScreen.MEDICATION_REMINDERS)
                                },
                                onNavigateContacts = {
                                    navigateTo(AppScreen.EMERGENCY_CONTACTS)
                                },
                                onNavigateSosConfirmation = {
                                    navigateTo(AppScreen.SOS_CONFIRMATION)
                                },
                                onNavigateSafeZone = {
                                    navigateTo(AppScreen.SAFE_ZONE_MONITORING)
                                },
                            )
                        }
                        AppScreen.LIVE_MONITORING -> {
                            LiveMonitoringScreen(
                                viewModel = liveMonitoringViewModel,
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateAiAnalysis = {
                                    navigateTo(AppScreen.AI_ANALYSIS)
                                },
                                onNavigateDetectionResult = {
                                    navigateTo(AppScreen.DETECTION_RESULT)
                                },
                                onNavigateEmergencyAlert = {
                                    navigateTo(AppScreen.EMERGENCY_ALERT)
                                },
                                onBottomTabSelected = ::navigateToTab,
                            )
                        }
                        AppScreen.AI_ANALYSIS -> {
                            AiAnalysisScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateDetectionResult = {
                                    navigateTo(AppScreen.DETECTION_RESULT)
                                },
                                onBottomTabSelected = ::navigateToTab,
                            )
                        }
                        AppScreen.DETECTION_RESULT -> {
                            DetectionResultScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateEmergency = {
                                    navigateTo(AppScreen.EMERGENCY_ALERT)
                                },
                                onNavigateHome = {
                                    navigateTo(AppScreen.HOME_DASHBOARD)
                                },
                                onBottomTabSelected = ::navigateToTab,
                            )
                        }
                        AppScreen.EMERGENCY_ALERT -> {
                            EmergencyAlertScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateSosConfirmation = {
                                    navigateTo(AppScreen.SOS_CONFIRMATION)
                                },
                                onNavigateHome = {
                                    navigateTo(AppScreen.HOME_DASHBOARD)
                                },
                            )
                        }
                        AppScreen.SOS_CONFIRMATION -> {
                            SosConfirmationScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateContacts = {
                                    navigateTo(AppScreen.EMERGENCY_CONTACTS)
                                },
                                onNavigateLocation = {
                                    navigateTo(AppScreen.LIVE_LOCATION)
                                },
                                onNavigateHome = {
                                    navigateTo(AppScreen.HOME_DASHBOARD)
                                },
                            )
                        }
                        AppScreen.EMERGENCY_CONTACTS -> {
                            ContactsScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateCaregiver = {
                                    navigateTo(AppScreen.CAREGIVER_DASHBOARD)
                                },
                                onNavigateHome = {
                                    navigateTo(AppScreen.HOME_DASHBOARD)
                                },
                                onNavigateHistory = {
                                    navigateTo(AppScreen.FALL_HISTORY)
                                },
                                onNavigateReports = {
                                    navigateTo(AppScreen.CARE_REPORTS)
                                },
                                onNavigateAlerts = {
                                    navigateTo(AppScreen.NOTIFICATIONS)
                                },
                                onNavigateProfile = {
                                    navigateTo(AppScreen.USER_PROFILE)
                                },
                            )
                        }
                        AppScreen.CAREGIVER_DASHBOARD -> {
                            CaregiverDashboardScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateReviewAlert = {
                                    navigateTo(AppScreen.DETECTION_RESULT)
                                },
                                onNavigateLocation = {
                                    navigateTo(AppScreen.LIVE_LOCATION)
                                },
                                onNavigateHealthSummary = {
                                    navigateTo(AppScreen.HEALTH_SUMMARY)
                                },
                                onBottomTabSelected = ::navigateToTab,
                            )
                        }
                        AppScreen.LIVE_LOCATION -> {
                            LiveLocationScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateContacts = {
                                    navigateTo(AppScreen.EMERGENCY_CONTACTS)
                                },
                                onBottomTabSelected = ::navigateToTab,
                            )
                        }
                        AppScreen.HEALTH_SUMMARY -> {
                            PatientHealthSummaryScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onBottomTabSelected = ::navigateToTab,
                            )
                        }
                        AppScreen.VITAL_SIGNS -> {
                            VitalSignsScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onBottomTabSelected = ::navigateToTab,
                            )
                        }
                        AppScreen.FALL_HISTORY -> {
                            FallHistoryScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateHome = {
                                    navigateTo(AppScreen.HOME_DASHBOARD)
                                },
                                onBottomTabSelected = ::navigateToTab,
                            )
                        }
                        AppScreen.DETECTION_ANALYTICS -> {
                            DetectionAnalyticsScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateHome = {
                                    navigateTo(AppScreen.HOME_DASHBOARD)
                                },
                                onBottomTabSelected = ::navigateToTab,
                            )
                        }
                        AppScreen.CARE_REPORTS -> {
                            ReportsScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateHome = {
                                    navigateTo(AppScreen.HOME_DASHBOARD)
                                },
                                onBottomTabSelected = ::navigateToTab,
                            )
                        }
                        AppScreen.NOTIFICATIONS -> {
                            NotificationsScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateHome = {
                                    navigateTo(AppScreen.HOME_DASHBOARD)
                                },
                                onBottomTabSelected = ::navigateToTab,
                            )
                        }
                        AppScreen.MEDICATION_REMINDERS -> {
                            MedicationReminderScreen(
                                viewModel = medicationViewModel,
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateHome = {
                                    navigateTo(AppScreen.HOME_DASHBOARD)
                                },
                                onNavigateHistory = {
                                    navigateTo(AppScreen.FALL_HISTORY)
                                },
                                onNavigateReports = {
                                    navigateTo(AppScreen.CARE_REPORTS)
                                },
                                onNavigateAlerts = {
                                    navigateTo(AppScreen.NOTIFICATIONS)
                                },
                                onNavigateProfile = {
                                    navigateTo(AppScreen.USER_PROFILE)
                                },
                                onNavigateAddMedication = {
                                    navigateTo(AppScreen.ADD_MEDICATION)
                                },
                                onNavigateEditMedication = {
                                    navigateTo(AppScreen.EDIT_MEDICATION)
                                },
                                onNavigateMedicationHistory = {
                                    navigateTo(AppScreen.MEDICATION_HISTORY)
                                },
                            )
                        }
                        AppScreen.ADD_MEDICATION -> {
                            AddEditMedicationScreen(
                                viewModel = medicationViewModel,
                                isEditMode = false,
                                onNavigateBack = {
                                    navigateBack()
                                },
                            )
                        }
                        AppScreen.EDIT_MEDICATION -> {
                            AddEditMedicationScreen(
                                viewModel = medicationViewModel,
                                isEditMode = true,
                                onNavigateBack = {
                                    navigateBack()
                                },
                            )
                        }
                        AppScreen.MEDICATION_HISTORY -> {
                            MedicationHistoryScreen(
                                viewModel = medicationViewModel,
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onJumpToDateOnCalendar = {
                                    navigateBack()
                                },
                            )
                        }
                        AppScreen.AI_RISK_PREDICTION -> {
                            AiRiskPredictionScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateHome = {
                                    navigateTo(AppScreen.HOME_DASHBOARD)
                                },
                                onBottomTabSelected = ::navigateToTab,
                            )
                        }
                        AppScreen.SAFETY_TIPS -> {
                            SafetyTipsScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateHome = {
                                    navigateTo(AppScreen.HOME_DASHBOARD)
                                },
                                onBottomTabSelected = ::navigateToTab,
                            )
                        }
                        AppScreen.DEVICE_CONNECTION -> {
                            DeviceConnectionScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateHome = {
                                    navigateTo(AppScreen.HOME_DASHBOARD)
                                },
                                onBottomTabSelected = ::navigateToTab,
                            )
                        }
                        AppScreen.SETTINGS_PREFERENCES -> {
                            SettingsScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateHelp = {
                                    navigateTo(AppScreen.HELP_SUPPORT)
                                },
                                onStaySignedIn = {
                                    navigateBack()
                                },
                                onBottomTabSelected = ::navigateToTab,
                                onLogout = {
                                    coroutineScope.launch {
                                        MedicationRepository.clearInMemoryCache()
                                        ContactsRepository.clearInMemoryCache()
                                        HistoryRepository.clearInMemoryCache()
                                        CctvRepository.clearInMemoryCache()
                                        EmergencyRepository.clearActiveIncident()
                                        sessionManager.clearSession()
                                        LoggedInUser.name = ""
                                        ProfileRepository.setCurrentProfile(com.example.simats.data.repository.UserProfile())
                                        navigateTo(AppScreen.LOGIN)
                                    }
                                },
                            )
                        }
                        AppScreen.USER_PROFILE -> {
                            UserProfileScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateEditProfile = {
                                    navigateTo(AppScreen.EDIT_PROFILE)
                                },
                                onNavigateContacts = {
                                    navigateTo(AppScreen.EMERGENCY_CONTACTS)
                                },
                                onNavigateSettings = {
                                    navigateTo(AppScreen.SETTINGS_PREFERENCES)
                                },
                                onNavigateHome = {
                                    navigateTo(AppScreen.HOME_DASHBOARD)
                                },
                                onBottomTabSelected = ::navigateToTab,
                                onLogout = {
                                    coroutineScope.launch {
                                        MedicationRepository.clearInMemoryCache()
                                        ContactsRepository.clearInMemoryCache()
                                        HistoryRepository.clearInMemoryCache()
                                        CctvRepository.clearInMemoryCache()
                                        EmergencyRepository.clearActiveIncident()
                                        sessionManager.clearSession()
                                        LoggedInUser.name = ""
                                        ProfileRepository.setCurrentProfile(com.example.simats.data.repository.UserProfile())
                                        navigateTo(AppScreen.LOGIN)
                                    }
                                },
                            )
                        }
                        AppScreen.HELP_SUPPORT -> {
                            HelpSupportScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateHome = {
                                    navigateTo(AppScreen.HOME_DASHBOARD)
                                },
                                onBottomTabSelected = ::navigateToTab,
                            )
                        }
                        AppScreen.SAFE_ZONE_MONITORING -> {
                            SafeZoneMonitoringScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
