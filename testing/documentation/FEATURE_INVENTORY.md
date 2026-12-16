# FEATURE INVENTORY — Safe Fall Application

| Module | Feature | Web Route / Page | Android Screen | Backend Endpoint(s) | Roles |
|---|---|---|---|---|---|
| Authentication | Splash & Onboarding | `/splash`, `/onboarding` | `SplashScreen`, `OnboardingScreen` | `index.php` | Public |
| Authentication | Sign Up (Patient / Caregiver) | `/register` | `RegisterScreen` | `auth/signup.php` | Public |
| Authentication | Sign In (Email / Phone / Role check) | `/login` | `PatientLoginScreen`, `CaregiverLoginScreen` | `auth/login.php` | Public |
| Authentication | Password Reset | `/forgot-password` | `ResetPasswordScreen` | `auth/forgotpassword.php` | Public |
| Device & Onboarding | Profile Setup & Device Registration | `/profile-setup`, `/connect-device` | `ProfileSetupScreen`, `ConnectDeviceScreen` | `profile/profile_add.php`, `device/register_token.php`, `auth/update_fcm_token.php` | Patient, Caregiver |
| Dashboard | Patient Home & Vitals Summary | `/dashboard` | `DashboardScreen` | `dashboard/dashboard_fetch.php`, `dashboard/dashboard_update.php` | Patient, Caregiver |
| Caregiver | Caregiver Hub & Patient Linking | `/caregiver` | `CaregiverDashboardScreen` | `care/link_patient.php` | Caregiver |
| CCTV & AI | Camera CRUD & Stream Test | `/monitoring` | `LiveMonitoringScreen` | `cctv/cameras_list.php`, `cameras_add.php`, `cameras_update.php`, `cameras_delete.php`, `test_connection.php`, `update_status.php` | Patient, Caregiver |
| CCTV & AI | Live MJPEG / Snapshot / Status Proxy | `/monitoring`, `/ai-analysis` | `LiveMonitoringScreen`, `AiAnalysisScreen` | `cctv/service_status.php`, `cctv/stream.php`, Python `:8080` | Patient, Caregiver |
| Fall Incidents | Fall Recording, Ack, Resolve, Dismiss, Delete | `/fall-history`, `/detection-result` | `FallHistoryScreen`, `DetectionResultScreen` | `fall/fall_action.php`, `fall/fall_history.php`, `fall/upload_evidence.php` | Patient, Caregiver |
| SOS & Contacts | Emergency Contacts CRUD | `/contacts` | `ContactsScreen` | `sos/contacts_fetch.php`, `contacts_add.php`, `contacts_update.php`, `contacts_delete.php` | Patient, Caregiver |
| SOS & Contacts | Emergency SOS Dispatch & History | `/emergency-alert`, `/sos-confirmation` | `EmergencyAlertScreen`, `SosConfirmationScreen` | `sos/send_sos.php`, `sos/sos_history.php` | Patient, Caregiver |
| Location & Safe Zone | GPS Sync & Safe Zone Geofence | `/live-location`, `/safe-zone` | `LiveLocationScreen`, `SafeZoneMonitoringScreen` | `location/location_sync.php`, `location/safe_zone_sync.php` | Patient, Caregiver |
| Medications | Medication CRUD, Schedule, Dose Status, Prefs | `/medications`, `/medications/new`, `/medications/:id/edit`, `/medications/history` | `MedicationReminderScreen`, `AddEditMedicationScreen`, `MedicationHistoryScreen` | `medication/medication_list.php`, `medication_save.php`, `medication_history.php` | Patient, Caregiver |
| Health & Medical | Vitals Readings History & Logging | `/vitals` | `VitalSignsScreen` | `vitals/readings.php` | Patient, Caregiver |
| Health & Medical | Medical Conditions, Treatments, Appointments | `/health-summary`, `/reports`, `/analytics`, `/risk-prediction`, `/safety-tips` | `PatientHealthSummaryScreen`, `ReportsScreen`, `DetectionAnalyticsScreen`, `AiRiskPredictionScreen`, `SafetyTipsScreen` | `medical/patient_medical_records.php` | Patient, Caregiver |
| Medical QR | Patient QR Generation/Revoke & Caregiver Scan | API / Android | `PatientMedicalQrScreen`, `MedicalQrScannerScreen`, `ScannedPatientMedicalScreen` | `medical/medical_qr_token.php`, `medical/scan_medical_qr.php` | Patient (issue), Caregiver (scan) |
| Account | Profile Fetch/Edit, Notifications, Devices, Settings, Help | `/profile`, `/profile/edit`, `/notifications`, `/devices`, `/settings`, `/help` | `UserProfileScreen`, `NotificationsScreen`, `DeviceConnectionScreen`, `SettingsScreen`, `HelpSupportScreen` | `profile/profile_fetch.php`, `profile_edit.php`, `notifications/notifications_list.php`, `notifications_action.php` | Patient, Caregiver |
