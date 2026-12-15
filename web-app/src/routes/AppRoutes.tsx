import { lazy, Suspense } from 'react'
import { Route, Routes } from 'react-router-dom'
import { CardSkeleton, Skeleton } from '../components'
import { AppLayout } from '../layouts'
import { ProtectedRoute, PublicOnlyRoute, RootRedirect } from './ProtectedRoute'

const SplashPage = lazy(() =>
  import('../pages/auth/SplashPage').then((m) => ({ default: m.SplashPage })),
)
const OnboardingPage = lazy(() =>
  import('../pages/auth/OnboardingPage').then((m) => ({ default: m.OnboardingPage })),
)
const LoginPage = lazy(() =>
  import('../pages/auth/LoginPage').then((m) => ({ default: m.LoginPage })),
)
const RegisterPage = lazy(() =>
  import('../pages/auth/RegisterPage').then((m) => ({ default: m.RegisterPage })),
)
const ForgotPasswordPage = lazy(() =>
  import('../pages/auth/ForgotPasswordPage').then((m) => ({ default: m.ForgotPasswordPage })),
)
const ProfileSetupPage = lazy(() =>
  import('../pages/auth/ProfileSetupPage').then((m) => ({ default: m.ProfileSetupPage })),
)
const ConnectDevicePage = lazy(() =>
  import('../pages/auth/ConnectDevicePage').then((m) => ({ default: m.ConnectDevicePage })),
)

const DesignSystemPage = lazy(() =>
  import('../pages/DesignSystemPage').then((m) => ({ default: m.DesignSystemPage })),
)
const PatientDashboardPage = lazy(() =>
  import('../pages/dashboard/PatientDashboardPage').then((m) => ({
    default: m.PatientDashboardPage,
  })),
)
const CaregiverDashboardPage = lazy(() =>
  import('../pages/dashboard/CaregiverDashboardPage').then((m) => ({
    default: m.CaregiverDashboardPage,
  })),
)

const LiveMonitoringPage = lazy(() =>
  import('../pages/monitoring/LiveMonitoringPage').then((m) => ({
    default: m.LiveMonitoringPage,
  })),
)
const AiAnalysisPage = lazy(() =>
  import('../pages/monitoring/AiAnalysisPage').then((m) => ({ default: m.AiAnalysisPage })),
)
const DetectionResultPage = lazy(() =>
  import('../pages/monitoring/DetectionResultPage').then((m) => ({
    default: m.DetectionResultPage,
  })),
)

const EmergencyAlertPage = lazy(() =>
  import('../pages/incidents/EmergencyAlertPage').then((m) => ({
    default: m.EmergencyAlertPage,
  })),
)
const SosConfirmationPage = lazy(() =>
  import('../pages/incidents/SosConfirmationPage').then((m) => ({
    default: m.SosConfirmationPage,
  })),
)
const FallHistoryPage = lazy(() =>
  import('../pages/incidents/FallHistoryPage').then((m) => ({ default: m.FallHistoryPage })),
)

const SafeZonePage = lazy(() =>
  import('../pages/carecircle/SafeZonePage').then((m) => ({ default: m.SafeZonePage })),
)
const LiveLocationPage = lazy(() =>
  import('../pages/carecircle/LiveLocationPage').then((m) => ({ default: m.LiveLocationPage })),
)
const ContactsPage = lazy(() =>
  import('../pages/carecircle/ContactsPage').then((m) => ({ default: m.ContactsPage })),
)

const MedicationsPage = lazy(() =>
  import('../pages/medications/MedicationsPage').then((m) => ({ default: m.MedicationsPage })),
)
const MedicationFormPage = lazy(() =>
  import('../pages/medications/MedicationFormPage').then((m) => ({
    default: m.MedicationFormPage,
  })),
)
const MedicationHistoryPage = lazy(() =>
  import('../pages/medications/MedicationHistoryPage').then((m) => ({
    default: m.MedicationHistoryPage,
  })),
)

const CareReportsPage = lazy(() =>
  import('../pages/health/CareReportsPage').then((m) => ({ default: m.CareReportsPage })),
)
const DetectionAnalyticsPage = lazy(() =>
  import('../pages/health/DetectionAnalyticsPage').then((m) => ({
    default: m.DetectionAnalyticsPage,
  })),
)
const VitalSignsPage = lazy(() =>
  import('../pages/health/VitalSignsPage').then((m) => ({ default: m.VitalSignsPage })),
)
const HealthSummaryPage = lazy(() =>
  import('../pages/health/HealthSummaryPage').then((m) => ({ default: m.HealthSummaryPage })),
)
const RiskPredictionPage = lazy(() =>
  import('../pages/health/RiskPredictionPage').then((m) => ({ default: m.RiskPredictionPage })),
)
const SafetyTipsPage = lazy(() =>
  import('../pages/health/SafetyTipsPage').then((m) => ({ default: m.SafetyTipsPage })),
)

const NotificationsPage = lazy(() =>
  import('../pages/account/NotificationsPage').then((m) => ({ default: m.NotificationsPage })),
)
const DevicesPage = lazy(() =>
  import('../pages/account/DevicesPage').then((m) => ({ default: m.DevicesPage })),
)
const ProfilePage = lazy(() =>
  import('../pages/account/ProfilePage').then((m) => ({ default: m.ProfilePage })),
)
const ProfileEditPage = lazy(() =>
  import('../pages/account/ProfileEditPage').then((m) => ({ default: m.ProfileEditPage })),
)
const SettingsPage = lazy(() =>
  import('../pages/account/SettingsPage').then((m) => ({ default: m.SettingsPage })),
)
const HelpSupportPage = lazy(() =>
  import('../pages/account/HelpSupportPage').then((m) => ({ default: m.HelpSupportPage })),
)

function RouteLoadingFallback() {
  return (
    <div className="mx-auto max-w-7xl space-y-6 p-4 sm:p-6">
      <div className="space-y-2">
        <Skeleton className="h-3 w-28" />
        <Skeleton className="h-7 w-56" />
      </div>
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
        <CardSkeleton lines={3} />
        <CardSkeleton lines={3} />
        <CardSkeleton lines={3} />
      </div>
    </div>
  )
}

export function AppRoutes() {
  return (
    <Suspense fallback={<RouteLoadingFallback />}>
      <Routes>
        {/* Pre-auth flow */}
        <Route
          path="/splash"
          element={
            <PublicOnlyRoute>
              <SplashPage />
            </PublicOnlyRoute>
          }
        />
        <Route
          path="/onboarding"
          element={
            <PublicOnlyRoute>
              <OnboardingPage />
            </PublicOnlyRoute>
          }
        />
        <Route
          path="/login"
          element={
            <PublicOnlyRoute>
              <LoginPage />
            </PublicOnlyRoute>
          }
        />
        <Route
          path="/register"
          element={
            <PublicOnlyRoute>
              <RegisterPage />
            </PublicOnlyRoute>
          }
        />
        <Route
          path="/forgot-password"
          element={
            <PublicOnlyRoute>
              <ForgotPasswordPage />
            </PublicOnlyRoute>
          }
        />
        <Route
          path="/profile-setup"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <ProfileSetupPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/connect-device"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <ConnectDevicePage />
            </ProtectedRoute>
          }
        />

        {/* Authenticated Responsive App Shell Routes */}
        <Route
          path="/design-system"
          element={
            <ProtectedRoute enforceAuth={false}>
              <AppLayout>
                <DesignSystemPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/dashboard"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <PatientDashboardPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/caregiver"
          element={
            <ProtectedRoute allowedRoles={['CAREGIVER', 'PATIENT']}>
              <AppLayout>
                <CaregiverDashboardPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/monitoring"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <LiveMonitoringPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/ai-analysis"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <AiAnalysisPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/detection-result"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <DetectionResultPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/emergency-alert"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <EmergencyAlertPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/sos-confirmation"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <SosConfirmationPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/fall-history"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <FallHistoryPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/safe-zone"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <SafeZonePage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/live-location"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <LiveLocationPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/medications"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <MedicationsPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/medications/new"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <MedicationFormPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/medications/:id/edit"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <MedicationFormPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/medications/history"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <MedicationHistoryPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/reports"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <CareReportsPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/analytics"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <DetectionAnalyticsPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/vitals"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <VitalSignsPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/health-summary"
          element={
            <ProtectedRoute allowedRoles={['CAREGIVER', 'PATIENT']}>
              <AppLayout>
                <HealthSummaryPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/care-notes"
          element={
            <ProtectedRoute allowedRoles={['CAREGIVER', 'PATIENT']}>
              <AppLayout>
                <HealthSummaryPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/risk-prediction"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <RiskPredictionPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/safety-tips"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <SafetyTipsPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/contacts"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <ContactsPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/notifications"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <NotificationsPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/devices"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <DevicesPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/profile"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <ProfilePage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/profile/edit"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <ProfileEditPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/settings"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <SettingsPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />
        <Route
          path="/help"
          element={
            <ProtectedRoute allowedRoles={['PATIENT', 'CAREGIVER']}>
              <AppLayout>
                <HelpSupportPage />
              </AppLayout>
            </ProtectedRoute>
          }
        />

        {/* Default & fallback routes */}
        <Route path="/" element={<RootRedirect />} />
        <Route path="*" element={<RootRedirect />} />
      </Routes>
    </Suspense>
  )
}
