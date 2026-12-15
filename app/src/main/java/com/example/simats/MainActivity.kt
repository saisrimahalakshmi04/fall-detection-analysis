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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.example.simats.data.notifications.FcmTokenManager
import com.example.simats.data.notifications.MedicationReminderScheduler
import com.example.simats.data.repository.BackendConfig
import com.example.simats.data.repository.CareLinkRepository
import com.example.simats.data.repository.CctvRepository
import com.example.simats.data.repository.ContactsRepository
import com.example.simats.data.repository.DashboardRepository
import com.example.simats.data.repository.EmergencyRepository
import com.example.simats.data.repository.HealthReadingsRepository
import com.example.simats.data.repository.HistoryRepository
import com.example.simats.data.repository.LocationHelper
import com.example.simats.data.repository.MedicalQrRepository
import com.example.simats.data.repository.MedicationRepository
import com.example.simats.data.repository.NotificationsRepository
import com.example.simats.data.repository.PatientLocationSyncRepository
import com.example.simats.data.repository.ProfileRepository
import com.example.simats.data.repository.SessionManager
import com.example.simats.ui.auth.UserRole
import com.example.simats.data.safezone.SafeZoneMonitoringService
import com.example.simats.data.safezone.SafeZoneRepository
import com.example.simats.ui.safezone.SafeZoneMonitoringScreen
import com.example.simats.ui.safezone.SafeZoneViewModel
import com.example.simats.ui.analysis.AiAnalysisScreen
import com.example.simats.ui.analysis.AiAnalysisViewModel
import com.example.simats.ui.analytics_reports.AnalyticsViewModel
import com.example.simats.ui.analytics_reports.DetectionAnalyticsScreen
import com.example.simats.ui.auth.CaregiverLoginScreen
import com.example.simats.ui.auth.LoggedInUser
import com.example.simats.ui.auth.LoginViewModel
import com.example.simats.ui.auth.PatientLoginScreen
import com.example.simats.ui.auth.RegisterScreen
import com.example.simats.ui.auth.ResetPasswordScreen
import com.example.simats.ui.auth.RoleSelectionScreen
import com.example.simats.ui.caregiver.CaregiverDashboardScreen
import com.example.simats.ui.caregiver.CaregiverDashboardViewModel
import com.example.simats.ui.caregiver.MedicalQrScannerScreen
import com.example.simats.ui.caregiver.MedicalQrScannerViewModel
import com.example.simats.ui.caregiver.ScannedPatientMedicalScreen
import com.example.simats.ui.contacts.ContactsScreen
import com.example.simats.ui.contacts.ContactsViewModel
import com.example.simats.ui.dashboard.DashboardScreen
import com.example.simats.ui.dashboard.DashboardTab
import com.example.simats.ui.dashboard.DashboardViewModel
import com.example.simats.ui.device.ConnectDeviceScreen
import com.example.simats.ui.device_connection.DeviceConnectionScreen
import com.example.simats.ui.device_connection.DeviceConnectionViewModel
import com.example.simats.ui.emergency.EmergencyAlertScreen
import com.example.simats.ui.emergency.EmergencyAlertViewModel
import com.example.simats.ui.health.HealthSummaryViewModel
import com.example.simats.ui.health.PatientHealthSummaryScreen
import com.example.simats.ui.help_support.HelpSupportScreen
import com.example.simats.ui.help_support.HelpSupportViewModel
import com.example.simats.ui.history.FallHistoryScreen
import com.example.simats.ui.history.HistoryViewModel
import com.example.simats.ui.location.LiveLocationScreen
import com.example.simats.ui.location.LiveLocationViewModel
import com.example.simats.ui.medication.AddEditMedicationScreen
import com.example.simats.ui.medication.MedicationHistoryScreen
import com.example.simats.ui.medication.MedicationReminderScreen
import com.example.simats.ui.medication.MedicationViewModel
import com.example.simats.ui.monitoring.LiveMonitoringScreen
import com.example.simats.ui.monitoring.LiveMonitoringViewModel
import com.example.simats.ui.notifications.NotificationsScreen
import com.example.simats.ui.notifications.NotificationsViewModel
import com.example.simats.ui.onboarding.OnboardingScreen
import com.example.simats.ui.profile.ProfileSetupScreen
import com.example.simats.ui.reports.ReportsScreen
import com.example.simats.ui.reports.ReportsViewModel
import com.example.simats.ui.result.DetectionResultScreen
import com.example.simats.ui.result.DetectionResultViewModel
import com.example.simats.ui.risk.AiRiskPredictionScreen
import com.example.simats.ui.risk.RiskPredictionViewModel
import com.example.simats.ui.safety.SafetyTipsScreen
import com.example.simats.ui.safety.SafetyTipsViewModel
import com.example.simats.ui.settings.SettingsScreen
import com.example.simats.ui.settings.SettingsViewModel
import com.example.simats.ui.sos.SosConfirmationScreen
import com.example.simats.ui.sos.SosConfirmationViewModel
import com.example.simats.ui.splash.SplashScreen
import com.example.simats.ui.theme.FallTheme
import com.example.simats.ui.user_profile.PatientMedicalQrScreen
import com.example.simats.ui.user_profile.UserProfileScreen
import com.example.simats.ui.user_profile.UserProfileViewModel
import com.example.simats.ui.vitals.VitalSignsScreen
import com.example.simats.ui.vitals.VitalsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppScreen {
    SPLASH,
    ONBOARDING,
    ROLE_SELECTION,
    PATIENT_LOGIN,
    CAREGIVER_LOGIN,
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
    CAREGIVER_LIVE_MONITORING,
    CAREGIVER_GPS_TRACKING,
    CAREGIVER_FALL_HISTORY,
    CAREGIVER_REPORTS,
    CAREGIVER_SAFE_ZONE,
    CAREGIVER_MEDICATIONS,
    CAREGIVER_ADD_MEDICATION,
    CAREGIVER_EDIT_MEDICATION,
    CAREGIVER_MEDICATION_HISTORY,
    CAREGIVER_VITALS,
    CAREGIVER_SOS,
    CAREGIVER_CONTACTS,
    CAREGIVER_ALERTS,
    CAREGIVER_PROFILE,
    CAREGIVER_EDIT_PROFILE,
    CAREGIVER_MEDICAL_SCANNER,
    CAREGIVER_PATIENT_MEDICAL_DETAILS,
    LIVE_LOCATION,
    HEALTH_SUMMARY,
    VITAL_SIGNS,
    FALL_HISTORY,
    PATIENT_FALL_VIDEOS,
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
    PATIENT_MEDICAL_QR,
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
                val historyRepo = remember { HistoryRepository(sessionManager) }
                val notificationsRepo = remember { NotificationsRepository(sessionManager) }
                val cctvRepo = remember { CctvRepository(sessionManager) }
                val safeZoneRepo = remember { SafeZoneRepository(sessionManager) }

                // Bump on logout to cleanly reset all retained ViewModels for the next session
                var sessionRevision by remember { mutableIntStateOf(0) }
                val retainedViewModels = remember(sessionRevision) { mutableMapOf<Class<*>, Any>() }
                fun <T : Any> retainedVm(clazz: Class<T>, factory: () -> T): T {
                    @Suppress("UNCHECKED_CAST")
                    return retainedViewModels.getOrPut(clazz) { factory() } as T
                }

                val medicationViewModel = remember(sessionRevision) { MedicationViewModel(medicationRepo) }
                val liveMonitoringViewModel = remember(sessionRevision) {
                    LiveMonitoringViewModel(
                        dashboardRepository = dashboardRepo,
                        historyRepository = historyRepo,
                        notificationsRepository = notificationsRepo,
                        cctvRepository = cctvRepo,
                    )
                }

                fun launchAccountSync(userEmail: String) {
                    if (userEmail.isBlank()) return
                    coroutineScope.launch(Dispatchers.IO) {
                        val currentSession = sessionManager.getSession()
                        val actorEmail = currentSession.actorEmail.ifBlank { userEmail }
                        val careLinkRepo = CareLinkRepository(sessionManager)

                        BackendConfig.discoverWorkingBaseUrl()
                        try {
                            careLinkRepo.loadConnections(actorEmail)
                        } catch (_: Exception) {}

                        val refreshedSession = sessionManager.getSession()
                        val patientEmail = refreshedSession.effectivePatientEmail.ifBlank { userEmail }

                        launch { try { safeZoneRepo.loadSafeZoneData(patientEmail, forceRefresh = true) } catch (_: Exception) {} }
                        launch {
                            try {
                                val backendProfile = ProfileRepository().fetchProfileFromBackend(actorEmail, actorEmail = actorEmail)
                                if (backendProfile != null) {
                                    ProfileRepository.setCurrentProfile(backendProfile)
                                    sessionManager.saveUserProfile(backendProfile)
                                }
                            } catch (_: Exception) {}
                        }
                        launch { try { notificationsRepo.loadNotifications(actorEmail, forceRefresh = true) } catch (_: Exception) {} }
                        launch {
                            try {
                                FcmTokenManager.syncTokenIfLoggedIn(applicationContext, actorEmail)
                            } catch (_: Exception) {}
                        }
                        if (patientEmail.isNotBlank()) {
                            launch { try { dashboardRepo.loadSavedVitals(patientEmail, forceRefresh = true) } catch (_: Exception) {} }
                            launch { try { HealthReadingsRepository(sessionManager).loadReadings(patientEmail, actorEmail) } catch (_: Exception) {} }
                            launch { try { PatientLocationSyncRepository().fetchPatientLocations(patientEmail, actorEmail, limit = 15) } catch (_: Exception) {} }
                            launch { try { contactsRepo.loadContacts(patientEmail, forceRefresh = true) } catch (_: Exception) {} }
                            launch { try { contactsRepo.loadSosHistory(patientEmail, forceRefresh = true) } catch (_: Exception) {} }
                            launch { try { medicationRepo.loadMedications(patientEmail, forceRefresh = true) } catch (_: Exception) {} }
                            launch { try { historyRepo.loadHistory(patientEmail, forceRefresh = true) } catch (_: Exception) {} }
                            launch { try { cctvRepo.loadCameras(patientEmail, forceRefresh = true) } catch (_: Exception) {} }
                        }
                    }
                }

                var isCheckingSession by remember { mutableStateOf(true) }
                var currentScreen by remember { mutableStateOf(AppScreen.SPLASH) }
                var selectedAuthRole by remember { mutableStateOf(UserRole.PATIENT) }
                var currentSessionIsCaregiver by remember { mutableStateOf(false) }
                val screenHistory = remember { mutableStateListOf<AppScreen>() }

                val caregiverOnlyScreens = remember {
                    setOf(
                        AppScreen.CAREGIVER_DASHBOARD,
                        AppScreen.CAREGIVER_LIVE_MONITORING,
                        AppScreen.CAREGIVER_GPS_TRACKING,
                        AppScreen.CAREGIVER_FALL_HISTORY,
                        AppScreen.CAREGIVER_REPORTS,
                        AppScreen.CAREGIVER_SAFE_ZONE,
                        AppScreen.CAREGIVER_MEDICATIONS,
                        AppScreen.CAREGIVER_ADD_MEDICATION,
                        AppScreen.CAREGIVER_EDIT_MEDICATION,
                        AppScreen.CAREGIVER_MEDICATION_HISTORY,
                        AppScreen.CAREGIVER_VITALS,
                        AppScreen.CAREGIVER_SOS,
                        AppScreen.CAREGIVER_CONTACTS,
                        AppScreen.CAREGIVER_ALERTS,
                        AppScreen.CAREGIVER_PROFILE,
                        AppScreen.CAREGIVER_EDIT_PROFILE,
                        AppScreen.CAREGIVER_MEDICAL_SCANNER,
                        AppScreen.CAREGIVER_PATIENT_MEDICAL_DETAILS,
                    )
                }

                val patientOnlyScreens = remember {
                    setOf(
                        AppScreen.HOME_DASHBOARD,
                        AppScreen.LIVE_MONITORING,
                        AppScreen.VITAL_SIGNS,
                        AppScreen.HEALTH_SUMMARY,
                        AppScreen.MEDICATION_REMINDERS,
                        AppScreen.ADD_MEDICATION,
                        AppScreen.EDIT_MEDICATION,
                        AppScreen.MEDICATION_HISTORY,
                        AppScreen.FALL_HISTORY,
                        AppScreen.PATIENT_FALL_VIDEOS,
                        AppScreen.CARE_REPORTS,
                        AppScreen.NOTIFICATIONS,
                        AppScreen.USER_PROFILE,
                        AppScreen.PATIENT_MEDICAL_QR,
                        AppScreen.EDIT_PROFILE,
                        AppScreen.LIVE_LOCATION,
                        AppScreen.SAFE_ZONE_MONITORING,
                    )
                }

                fun guardRoleRoute(requested: AppScreen): AppScreen {
                    val session = sessionManager.getSession()
                    val isCaregiver = if (session.isLoggedIn) session.isCaregiver else currentSessionIsCaregiver
                    if (isCaregiver && requested in patientOnlyScreens) {
                        return when (requested) {
                            AppScreen.LIVE_MONITORING -> AppScreen.CAREGIVER_LIVE_MONITORING
                            AppScreen.LIVE_LOCATION -> AppScreen.CAREGIVER_GPS_TRACKING
                            AppScreen.FALL_HISTORY, AppScreen.PATIENT_FALL_VIDEOS -> AppScreen.CAREGIVER_FALL_HISTORY
                            AppScreen.CARE_REPORTS -> AppScreen.CAREGIVER_REPORTS
                            AppScreen.SAFE_ZONE_MONITORING -> AppScreen.CAREGIVER_SAFE_ZONE
                            AppScreen.MEDICATION_REMINDERS -> AppScreen.CAREGIVER_MEDICATIONS
                            AppScreen.VITAL_SIGNS, AppScreen.HEALTH_SUMMARY -> AppScreen.CAREGIVER_VITALS
                            AppScreen.NOTIFICATIONS -> AppScreen.CAREGIVER_ALERTS
                            AppScreen.USER_PROFILE -> AppScreen.CAREGIVER_PROFILE
                            else -> AppScreen.CAREGIVER_DASHBOARD
                        }
                    }
                    if (!isCaregiver && requested in caregiverOnlyScreens) {
                        return AppScreen.HOME_DASHBOARD
                    }
                    return requested
                }

                fun navigateTo(screen: AppScreen) {
                    val target = guardRoleRoute(screen)
                    if (currentScreen == target) return
                    when (target) {
                        AppScreen.HOME_DASHBOARD,
                        AppScreen.CAREGIVER_DASHBOARD,
                        AppScreen.ROLE_SELECTION,
                        AppScreen.LOGIN,
                        AppScreen.SPLASH -> {
                            screenHistory.clear()
                        }
                        AppScreen.VITAL_SIGNS,
                        AppScreen.MEDICATION_REMINDERS,
                        AppScreen.FALL_HISTORY,
                        AppScreen.PATIENT_FALL_VIDEOS,
                        AppScreen.CARE_REPORTS,
                        AppScreen.NOTIFICATIONS,
                        AppScreen.USER_PROFILE -> {
                            screenHistory.clear()
                            screenHistory.add(AppScreen.HOME_DASHBOARD)
                        }
                        else -> {
                            screenHistory.removeAll { it == target }
                            if (screenHistory.lastOrNull() != currentScreen) {
                                screenHistory.add(currentScreen)
                            }
                        }
                    }
                    currentScreen = target
                }

                fun performLogout() {
                    coroutineScope.launch {
                        MedicationRepository.clearInMemoryCache()
                        ContactsRepository.clearInMemoryCache()
                        HistoryRepository.clearInMemoryCache()
                        CctvRepository.clearInMemoryCache()
                        NotificationsRepository.clearInMemoryCache()
                        DashboardRepository.clearInMemoryCache()
                        CareLinkRepository.clearInMemoryCache()
                        HealthReadingsRepository.clearInMemoryCache()
                        PatientLocationSyncRepository.clearInMemoryCache()
                        SafeZoneRepository.clearInMemoryCache()
                        MedicalQrRepository.clearAll()
                        SafeZoneMonitoringService.stopService(applicationContext)
                        EmergencyRepository.clearActiveIncident()
                        sessionManager.clearSession()
                        LoggedInUser.name = ""
                        currentSessionIsCaregiver = false
                        ProfileRepository.setCurrentProfile(com.example.simats.data.repository.UserProfile())
                        sessionRevision++
                        screenHistory.clear()
                        currentScreen = AppScreen.ROLE_SELECTION
                    }
                }

                fun navigateToTab(tab: DashboardTab) {
                    val target = when (tab) {
                        DashboardTab.HOME -> AppScreen.HOME_DASHBOARD
                        DashboardTab.HEALTH, DashboardTab.REPORTS -> AppScreen.VITAL_SIGNS
                        DashboardTab.MEDICATIONS -> AppScreen.MEDICATION_REMINDERS
                        DashboardTab.HISTORY -> AppScreen.FALL_HISTORY
                        DashboardTab.NOTIFICATIONS, DashboardTab.ALERTS -> AppScreen.NOTIFICATIONS
                        DashboardTab.PROFILE -> AppScreen.USER_PROFILE
                    }
                    navigateTo(target)
                }

                fun navigateBack() {
                    if (screenHistory.isNotEmpty()) {
                        val previous = screenHistory.removeAt(screenHistory.lastIndex)
                        currentScreen = guardRoleRoute(previous)
                    } else {
                        val isCg = sessionManager.getSession().isCaregiver || currentSessionIsCaregiver
                        when (currentScreen) {
                            AppScreen.EDIT_PROFILE -> currentScreen = AppScreen.USER_PROFILE
                            AppScreen.CAREGIVER_EDIT_PROFILE -> currentScreen = AppScreen.CAREGIVER_PROFILE
                            AppScreen.ADD_MEDICATION,
                            AppScreen.EDIT_MEDICATION,
                            AppScreen.MEDICATION_HISTORY -> currentScreen = AppScreen.MEDICATION_REMINDERS
                            AppScreen.CAREGIVER_ADD_MEDICATION,
                            AppScreen.CAREGIVER_EDIT_MEDICATION,
                            AppScreen.CAREGIVER_MEDICATION_HISTORY -> currentScreen = AppScreen.CAREGIVER_MEDICATIONS
                            in caregiverOnlyScreens -> currentScreen = AppScreen.CAREGIVER_DASHBOARD
                            in patientOnlyScreens -> currentScreen = AppScreen.HOME_DASHBOARD
                            AppScreen.EMERGENCY_ALERT,
                            AppScreen.DETECTION_RESULT,
                            AppScreen.AI_ANALYSIS,
                            AppScreen.SOS_CONFIRMATION,
                            AppScreen.EMERGENCY_CONTACTS,
                            AppScreen.SETTINGS_PREFERENCES,
                            AppScreen.HELP_SUPPORT,
                            AppScreen.DETECTION_ANALYTICS,
                            AppScreen.AI_RISK_PREDICTION,
                            AppScreen.SAFETY_TIPS,
                            AppScreen.DEVICE_CONNECTION -> {
                                currentScreen = if (isCg) AppScreen.CAREGIVER_DASHBOARD else AppScreen.HOME_DASHBOARD
                            }
                            AppScreen.REGISTER,
                            AppScreen.RESET_PASSWORD,
                            AppScreen.PROFILE_SETUP -> {
                                currentScreen = if (selectedAuthRole == UserRole.CAREGIVER) AppScreen.CAREGIVER_LOGIN else AppScreen.PATIENT_LOGIN
                            }
                            AppScreen.PATIENT_LOGIN,
                            AppScreen.CAREGIVER_LOGIN,
                            AppScreen.LOGIN -> {
                                currentScreen = AppScreen.ROLE_SELECTION
                            }
                            AppScreen.ROLE_SELECTION -> {
                                currentScreen = AppScreen.ONBOARDING
                            }
                            else -> {}
                        }
                    }
                }

                // Handle Android system back button consistently
                val canGoBack = currentScreen !in listOf(
                    AppScreen.HOME_DASHBOARD,
                    AppScreen.CAREGIVER_DASHBOARD,
                    AppScreen.ROLE_SELECTION,
                    AppScreen.SPLASH,
                    AppScreen.ONBOARDING,
                )
                BackHandler(enabled = canGoBack) {
                    navigateBack()
                }

                LaunchedEffect(Unit) {
                    val session = withContext(Dispatchers.IO) { sessionManager.getSession() }
                    if (session.isLoggedIn) {
                        currentSessionIsCaregiver = session.isCaregiver
                        if (session.userName.isNotBlank()) {
                            LoggedInUser.name = session.userName
                        }
                        val savedProfile = withContext(Dispatchers.IO) {
                            sessionManager.loadUserProfileForUser(session.userEmail)
                        }
                        if (savedProfile.fullName.isNotBlank()) {
                            ProfileRepository.setCurrentProfile(savedProfile)
                        } else if (session.userName.isNotBlank()) {
                            ProfileRepository.updateInitialName(session.userName, session.userEmail)
                        }

                        val notifTarget = intent?.getStringExtra("navigate_to")
                        currentScreen = if (session.isCaregiver) {
                            when (notifTarget) {
                                "safe_zone" -> AppScreen.CAREGIVER_SAFE_ZONE
                                "fall_history" -> AppScreen.CAREGIVER_FALL_HISTORY
                                "notifications" -> AppScreen.CAREGIVER_ALERTS
                                "emergency" -> AppScreen.CAREGIVER_SOS
                                else -> AppScreen.CAREGIVER_DASHBOARD
                            }
                        } else {
                            when (notifTarget) {
                                "safe_zone" -> AppScreen.SAFE_ZONE_MONITORING
                                "fall_history" -> AppScreen.FALL_HISTORY
                                "medications" -> AppScreen.MEDICATION_REMINDERS
                                "notifications" -> AppScreen.NOTIFICATIONS
                                "emergency" -> AppScreen.EMERGENCY_ALERT
                                else -> AppScreen.HOME_DASHBOARD
                            }
                        }
                        if (!session.isCaregiver && LocationHelper.hasLocationPermission(applicationContext) &&
                            LocationHelper.isGpsEnabled(applicationContext)
                        ) {
                            val sharingOn = PatientLocationSyncRepository(sessionManager).loadSharingPreference(session.userEmail)
                            if (sharingOn) {
                                SafeZoneMonitoringService.startService(applicationContext)
                            }
                        } else if (session.isCaregiver) {
                            SafeZoneMonitoringService.stopService(applicationContext)
                        }
                        isCheckingSession = false
                        launchAccountSync(session.userEmail)
                    } else {
                        currentScreen = AppScreen.ROLE_SELECTION
                        isCheckingSession = false
                        coroutineScope.launch(Dispatchers.IO) {
                            BackendConfig.discoverWorkingBaseUrl()
                        }
                    }
                }

                // Real-time background sync every 15s while authenticated (Patient <-> Caregiver sync)
                LaunchedEffect(sessionRevision) {
                    while (true) {
                        kotlinx.coroutines.delay(15_000L)
                        val active = withContext(Dispatchers.IO) { sessionManager.getSession() }
                        if (active.isLoggedIn && active.userEmail.isNotBlank()) {
                            launchAccountSync(active.userEmail)
                        }
                    }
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
                            navigateTo(AppScreen.ROLE_SELECTION)
                        },
                    )
                } else {
                    when (currentScreen) {
                        AppScreen.SPLASH -> {
                            SplashScreen {
                                navigateTo(AppScreen.ROLE_SELECTION)
                            }
                        }
                        AppScreen.ONBOARDING -> {
                            OnboardingScreen {
                                navigateTo(AppScreen.ROLE_SELECTION)
                            }
                        }
                        AppScreen.ROLE_SELECTION -> {
                            RoleSelectionScreen(
                                onContinueAsPatient = {
                                    selectedAuthRole = UserRole.PATIENT
                                    navigateTo(AppScreen.PATIENT_LOGIN)
                                },
                                onContinueAsCaregiver = {
                                    selectedAuthRole = UserRole.CAREGIVER
                                    navigateTo(AppScreen.CAREGIVER_LOGIN)
                                },
                            )
                        }
                        AppScreen.PATIENT_LOGIN, AppScreen.LOGIN -> {
                            PatientLoginScreen(
                                viewModel = remember(sessionRevision) { LoginViewModel(expectedRole = UserRole.PATIENT) },
                                onNavigateBack = {
                                    navigateTo(AppScreen.ROLE_SELECTION)
                                },
                                onNavigateRegister = {
                                    selectedAuthRole = UserRole.PATIENT
                                    navigateTo(AppScreen.REGISTER)
                                },
                                onNavigateResetPassword = {
                                    navigateTo(AppScreen.RESET_PASSWORD)
                                },
                                onNavigatePatientDashboard = {
                                    currentSessionIsCaregiver = false
                                    coroutineScope.launch(Dispatchers.IO) {
                                        val session = sessionManager.getSession()
                                        launchAccountSync(session.userEmail)
                                    }
                                    navigateTo(AppScreen.HOME_DASHBOARD)
                                },
                            )
                        }
                        AppScreen.CAREGIVER_LOGIN -> {
                            CaregiverLoginScreen(
                                viewModel = remember(sessionRevision) { LoginViewModel(expectedRole = UserRole.CAREGIVER) },
                                onNavigateBack = {
                                    navigateTo(AppScreen.ROLE_SELECTION)
                                },
                                onNavigateRegister = {
                                    selectedAuthRole = UserRole.CAREGIVER
                                    navigateTo(AppScreen.REGISTER)
                                },
                                onNavigateResetPassword = {
                                    navigateTo(AppScreen.RESET_PASSWORD)
                                },
                                onNavigateCaregiverDashboard = {
                                    currentSessionIsCaregiver = true
                                    coroutineScope.launch(Dispatchers.IO) {
                                        val session = sessionManager.getSession()
                                        launchAccountSync(session.userEmail)
                                    }
                                    navigateTo(AppScreen.CAREGIVER_DASHBOARD)
                                },
                            )
                        }
                        AppScreen.REGISTER -> {
                            RegisterScreen(
                                initialRole = selectedAuthRole,
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateLogin = { role ->
                                    selectedAuthRole = role
                                    navigateTo(if (role == UserRole.CAREGIVER) AppScreen.CAREGIVER_LOGIN else AppScreen.PATIENT_LOGIN)
                                },
                                onNavigateAfterRegister = { role ->
                                    currentSessionIsCaregiver = (role == UserRole.CAREGIVER)
                                    coroutineScope.launch(Dispatchers.IO) {
                                        val session = sessionManager.getSession()
                                        launchAccountSync(session.userEmail)
                                    }
                                    if (role == UserRole.CAREGIVER) {
                                        navigateTo(AppScreen.CAREGIVER_DASHBOARD)
                                    } else {
                                        navigateTo(AppScreen.PROFILE_SETUP)
                                    }
                                },
                            )
                        }
                        AppScreen.RESET_PASSWORD -> {
                            ResetPasswordScreen(
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateLogin = {
                                    navigateTo(if (selectedAuthRole == UserRole.CAREGIVER) AppScreen.CAREGIVER_LOGIN else AppScreen.PATIENT_LOGIN)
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
                                viewModel = retainedVm(DashboardViewModel::class.java) {
                                    DashboardViewModel(dashboardRepo)
                                },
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
                                onNavigateHealth = {
                                    navigateTo(AppScreen.VITAL_SIGNS)
                                },
                                onNavigateFallVideos = {
                                    navigateTo(AppScreen.PATIENT_FALL_VIDEOS)
                                },
                                onNavigateMedicalQr = {
                                    navigateTo(AppScreen.PATIENT_MEDICAL_QR)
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
                                viewModel = retainedVm(AiAnalysisViewModel::class.java) {
                                    AiAnalysisViewModel()
                                },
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
                                viewModel = retainedVm(DetectionResultViewModel::class.java) {
                                    DetectionResultViewModel()
                                },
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
                                viewModel = retainedVm(EmergencyAlertViewModel::class.java) {
                                    EmergencyAlertViewModel()
                                },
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
                                viewModel = retainedVm(SosConfirmationViewModel::class.java) {
                                    SosConfirmationViewModel()
                                },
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
                                viewModel = retainedVm(ContactsViewModel::class.java) {
                                    ContactsViewModel(contactsRepo)
                                },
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
                                viewModel = retainedVm(CaregiverDashboardViewModel::class.java) {
                                    CaregiverDashboardViewModel()
                                },
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onNavigateReviewAlert = {
                                    navigateTo(AppScreen.CAREGIVER_FALL_HISTORY)
                                },
                                onNavigateVitals = {
                                    navigateTo(AppScreen.CAREGIVER_VITALS)
                                },
                                onNavigateLocation = {
                                    navigateTo(AppScreen.CAREGIVER_GPS_TRACKING)
                                },
                                onNavigateMedication = {
                                    navigateTo(AppScreen.CAREGIVER_MEDICATIONS)
                                },
                                onNavigateLiveMonitor = {
                                    navigateTo(AppScreen.CAREGIVER_LIVE_MONITORING)
                                },
                                onNavigateSafeZone = {
                                    navigateTo(AppScreen.CAREGIVER_SAFE_ZONE)
                                },
                                onNavigateHistory = {
                                    navigateTo(AppScreen.CAREGIVER_FALL_HISTORY)
                                },
                                onNavigateReports = {
                                    navigateTo(AppScreen.CAREGIVER_REPORTS)
                                },
                                onNavigateSos = {
                                    navigateTo(AppScreen.CAREGIVER_SOS)
                                },
                                onNavigateContacts = {
                                    navigateTo(AppScreen.CAREGIVER_CONTACTS)
                                },
                                onNavigateAlerts = {
                                    navigateTo(AppScreen.CAREGIVER_ALERTS)
                                },
                                onNavigateProfile = {
                                    navigateTo(AppScreen.CAREGIVER_PROFILE)
                                },
                                onNavigateMedicalScanner = {
                                    navigateTo(AppScreen.CAREGIVER_MEDICAL_SCANNER)
                                },
                            )
                        }
                        AppScreen.CAREGIVER_MEDICAL_SCANNER -> {
                            MedicalQrScannerScreen(
                                viewModel = retainedVm(MedicalQrScannerViewModel::class.java) {
                                    MedicalQrScannerViewModel()
                                },
                                onNavigateBack = { navigateTo(AppScreen.CAREGIVER_DASHBOARD) },
                                onScanSuccess = { navigateTo(AppScreen.CAREGIVER_PATIENT_MEDICAL_DETAILS) },
                            )
                        }
                        AppScreen.CAREGIVER_PATIENT_MEDICAL_DETAILS -> {
                            ScannedPatientMedicalScreen(
                                onNavigateBack = { navigateTo(AppScreen.CAREGIVER_DASHBOARD) },
                                onRescanQr = { navigateTo(AppScreen.CAREGIVER_MEDICAL_SCANNER) },
                            )
                        }
                        AppScreen.CAREGIVER_LIVE_MONITORING -> {
                            LiveMonitoringScreen(
                                viewModel = liveMonitoringViewModel,
                                onNavigateBack = { navigateTo(AppScreen.CAREGIVER_DASHBOARD) },
                                onNavigateAiAnalysis = { navigateTo(AppScreen.AI_ANALYSIS) },
                                onNavigateDetectionResult = { navigateTo(AppScreen.DETECTION_RESULT) },
                                onNavigateEmergencyAlert = { navigateTo(AppScreen.CAREGIVER_SOS) },
                                isCaregiverMode = true,
                                showBottomBar = false,
                            )
                        }
                        AppScreen.CAREGIVER_GPS_TRACKING -> {
                            LiveLocationScreen(
                                viewModel = retainedVm(LiveLocationViewModel::class.java) { LiveLocationViewModel() },
                                onNavigateBack = { navigateTo(AppScreen.CAREGIVER_DASHBOARD) },
                                onNavigateContacts = { navigateTo(AppScreen.CAREGIVER_CONTACTS) },
                                isCaregiverMode = true,
                                showBottomBar = false,
                            )
                        }
                        AppScreen.CAREGIVER_FALL_HISTORY -> {
                            FallHistoryScreen(
                                viewModel = retainedVm(HistoryViewModel::class.java) { HistoryViewModel(historyRepo) },
                                onNavigateBack = { navigateTo(AppScreen.CAREGIVER_DASHBOARD) },
                                onNavigateHome = { navigateTo(AppScreen.CAREGIVER_DASHBOARD) },
                                isCaregiverMode = true,
                                videosOnlyMode = false,
                                showBottomBar = false,
                            )
                        }
                        AppScreen.PATIENT_FALL_VIDEOS -> {
                            FallHistoryScreen(
                                viewModel = retainedVm(HistoryViewModel::class.java) { HistoryViewModel(historyRepo) },
                                onNavigateBack = { navigateBack() },
                                onNavigateHome = { navigateTo(AppScreen.HOME_DASHBOARD) },
                                onBottomTabSelected = ::navigateToTab,
                                isCaregiverMode = false,
                                videosOnlyMode = true,
                                showBottomBar = true,
                            )
                        }
                        AppScreen.CAREGIVER_REPORTS -> {
                            ReportsScreen(
                                viewModel = retainedVm(ReportsViewModel::class.java) { ReportsViewModel() },
                                onNavigateBack = { navigateTo(AppScreen.CAREGIVER_DASHBOARD) },
                                onNavigateHome = { navigateTo(AppScreen.CAREGIVER_DASHBOARD) },
                                showBottomBar = false,
                                isCaregiverMode = true,
                            )
                        }
                        AppScreen.CAREGIVER_SAFE_ZONE -> {
                            SafeZoneMonitoringScreen(
                                viewModel = retainedVm(SafeZoneViewModel::class.java) { SafeZoneViewModel(safeZoneRepo) },
                                onNavigateBack = { navigateTo(AppScreen.CAREGIVER_DASHBOARD) },
                            )
                        }
                        AppScreen.CAREGIVER_MEDICATIONS -> {
                            MedicationReminderScreen(
                                viewModel = medicationViewModel,
                                onNavigateBack = { navigateTo(AppScreen.CAREGIVER_DASHBOARD) },
                                onNavigateHome = { navigateTo(AppScreen.CAREGIVER_DASHBOARD) },
                                onNavigateAddMedication = { navigateTo(AppScreen.CAREGIVER_ADD_MEDICATION) },
                                onNavigateEditMedication = { navigateTo(AppScreen.CAREGIVER_EDIT_MEDICATION) },
                                onNavigateMedicationHistory = { navigateTo(AppScreen.CAREGIVER_MEDICATION_HISTORY) },
                                showBottomBar = false,
                                isCaregiverMode = true,
                            )
                        }
                        AppScreen.CAREGIVER_ADD_MEDICATION -> {
                            AddEditMedicationScreen(
                                viewModel = medicationViewModel,
                                isEditMode = false,
                                onNavigateBack = { navigateTo(AppScreen.CAREGIVER_MEDICATIONS) },
                            )
                        }
                        AppScreen.CAREGIVER_EDIT_MEDICATION -> {
                            AddEditMedicationScreen(
                                viewModel = medicationViewModel,
                                isEditMode = true,
                                onNavigateBack = { navigateTo(AppScreen.CAREGIVER_MEDICATIONS) },
                            )
                        }
                        AppScreen.CAREGIVER_MEDICATION_HISTORY -> {
                            MedicationHistoryScreen(
                                viewModel = medicationViewModel,
                                onNavigateBack = { navigateTo(AppScreen.CAREGIVER_MEDICATIONS) },
                                onJumpToDateOnCalendar = { navigateTo(AppScreen.CAREGIVER_MEDICATIONS) },
                            )
                        }
                        AppScreen.CAREGIVER_VITALS -> {
                            VitalSignsScreen(
                                viewModel = retainedVm(VitalsViewModel::class.java) { VitalsViewModel() },
                                onNavigateBack = { navigateTo(AppScreen.CAREGIVER_DASHBOARD) },
                                showBottomBar = false,
                                isCaregiverMode = true,
                                onOpenNotifications = { navigateTo(AppScreen.CAREGIVER_ALERTS) },
                            )
                        }
                        AppScreen.CAREGIVER_SOS -> {
                            SosConfirmationScreen(
                                viewModel = retainedVm(SosConfirmationViewModel::class.java) { SosConfirmationViewModel() },
                                onNavigateBack = { navigateTo(AppScreen.CAREGIVER_DASHBOARD) },
                                onNavigateContacts = { navigateTo(AppScreen.CAREGIVER_CONTACTS) },
                                onNavigateHome = { navigateTo(AppScreen.CAREGIVER_DASHBOARD) },
                            )
                        }
                        AppScreen.CAREGIVER_CONTACTS -> {
                            ContactsScreen(
                                viewModel = retainedVm(ContactsViewModel::class.java) { ContactsViewModel(contactsRepo) },
                                onNavigateBack = { navigateTo(AppScreen.CAREGIVER_DASHBOARD) },
                                onNavigateHome = { navigateTo(AppScreen.CAREGIVER_DASHBOARD) },
                                onNavigateHistory = { navigateTo(AppScreen.CAREGIVER_FALL_HISTORY) },
                                onNavigateReports = { navigateTo(AppScreen.CAREGIVER_REPORTS) },
                                onNavigateAlerts = { navigateTo(AppScreen.CAREGIVER_ALERTS) },
                                onNavigateProfile = { navigateTo(AppScreen.CAREGIVER_PROFILE) },
                            )
                        }
                        AppScreen.CAREGIVER_ALERTS -> {
                            NotificationsScreen(
                                viewModel = retainedVm(NotificationsViewModel::class.java) { NotificationsViewModel(notificationsRepo) },
                                onNavigateBack = { navigateTo(AppScreen.CAREGIVER_DASHBOARD) },
                                onNavigateHome = { navigateTo(AppScreen.CAREGIVER_DASHBOARD) },
                                showBottomBar = false,
                                isCaregiverMode = true,
                            )
                        }
                        AppScreen.CAREGIVER_PROFILE -> {
                            UserProfileScreen(
                                viewModel = retainedVm(UserProfileViewModel::class.java) { UserProfileViewModel() },
                                onNavigateBack = { navigateTo(AppScreen.CAREGIVER_DASHBOARD) },
                                onNavigateEditProfile = { navigateTo(AppScreen.CAREGIVER_EDIT_PROFILE) },
                                onNavigateContacts = { navigateTo(AppScreen.CAREGIVER_CONTACTS) },
                                onNavigateSettings = { navigateTo(AppScreen.SETTINGS_PREFERENCES) },
                                onNavigateHome = { navigateTo(AppScreen.CAREGIVER_DASHBOARD) },
                                onLogout = ::performLogout,
                                showBottomBar = false,
                            )
                        }
                        AppScreen.CAREGIVER_EDIT_PROFILE -> {
                            ProfileSetupScreen(
                                isEditMode = true,
                                onNavigateBack = { navigateTo(AppScreen.CAREGIVER_PROFILE) },
                                onCancel = { navigateTo(AppScreen.CAREGIVER_PROFILE) },
                                onNavigateNext = { navigateTo(AppScreen.CAREGIVER_PROFILE) },
                            )
                        }
                        AppScreen.LIVE_LOCATION -> {
                            LiveLocationScreen(
                                viewModel = retainedVm(LiveLocationViewModel::class.java) {
                                    LiveLocationViewModel()
                                },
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
                                viewModel = retainedVm(HealthSummaryViewModel::class.java) {
                                    HealthSummaryViewModel()
                                },
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onBottomTabSelected = ::navigateToTab,
                            )
                        }
                        AppScreen.VITAL_SIGNS -> {
                            VitalSignsScreen(
                                viewModel = retainedVm(VitalsViewModel::class.java) {
                                    VitalsViewModel()
                                },
                                onNavigateBack = {
                                    navigateBack()
                                },
                                onBottomTabSelected = ::navigateToTab,
                            )
                        }
                        AppScreen.FALL_HISTORY -> {
                            FallHistoryScreen(
                                viewModel = retainedVm(HistoryViewModel::class.java) {
                                    HistoryViewModel(historyRepo)
                                },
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
                                viewModel = retainedVm(AnalyticsViewModel::class.java) {
                                    AnalyticsViewModel()
                                },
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
                                viewModel = retainedVm(ReportsViewModel::class.java) {
                                    ReportsViewModel()
                                },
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
                                viewModel = retainedVm(NotificationsViewModel::class.java) {
                                    NotificationsViewModel(notificationsRepo)
                                },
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
                                onNavigateHealth = {
                                    navigateTo(AppScreen.VITAL_SIGNS)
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
                                viewModel = retainedVm(RiskPredictionViewModel::class.java) {
                                    RiskPredictionViewModel()
                                },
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
                                viewModel = retainedVm(SafetyTipsViewModel::class.java) {
                                    SafetyTipsViewModel()
                                },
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
                                viewModel = retainedVm(DeviceConnectionViewModel::class.java) {
                                    DeviceConnectionViewModel()
                                },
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
                                viewModel = retainedVm(SettingsViewModel::class.java) {
                                    SettingsViewModel()
                                },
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
                                onLogout = ::performLogout,
                            )
                        }
                        AppScreen.USER_PROFILE -> {
                            UserProfileScreen(
                                viewModel = retainedVm(UserProfileViewModel::class.java) {
                                    UserProfileViewModel()
                                },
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
                                onLogout = ::performLogout,
                            )
                        }
                        AppScreen.PATIENT_MEDICAL_QR -> {
                            PatientMedicalQrScreen(
                                onNavigateBack = { navigateBack() },
                                onNavigateProfileMedicalRecords = { navigateTo(AppScreen.USER_PROFILE) },
                            )
                        }
                        AppScreen.HELP_SUPPORT -> {
                            HelpSupportScreen(
                                viewModel = retainedVm(HelpSupportViewModel::class.java) {
                                    HelpSupportViewModel()
                                },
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
                                viewModel = retainedVm(SafeZoneViewModel::class.java) {
                                    SafeZoneViewModel(safeZoneRepo)
                                },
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
