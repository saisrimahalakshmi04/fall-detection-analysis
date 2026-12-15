import { Bell, LogOut, Shield, ShieldCheck } from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import {
  AlertBanner,
  Button,
  Card,
  CardHeader,
  CardSkeleton,
  ConfirmDialog,
  PageHeader,
  ToggleSwitch,
} from '../../components'
import { clearDashboardCache, fetchDashboardOutcome, useAuth, useToast } from '../../hooks'
import { dashboardService, medicationService } from '../../services'
import { getApiErrorMessage } from '../../utils'

export function SettingsPage() {
  const navigate = useNavigate()
  const { user, logout } = useAuth()
  const { showToast } = useToast()
  const email = user?.email?.trim() ?? ''

  const [monitoringActive, setMonitoringActive] = useState(true)
  const [medRemindersEnabled, setMedRemindersEnabled] = useState(true)
  const [shareLocationPrompt, setShareLocationPrompt] = useState<boolean>(() => {
    try {
      return window.localStorage.getItem(`safe_fall_loc_pref_${email}`) !== '0'
    } catch {
      return true
    }
  })

  const [isLoading, setIsLoading] = useState<boolean>(() => Boolean(email))
  const [isUpdatingMonitoring, setIsUpdatingMonitoring] = useState(false)
  const [isUpdatingMeds, setIsUpdatingMeds] = useState(false)
  const [showLogoutDialog, setShowLogoutDialog] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const loadSettings = useCallback(async () => {
    if (!email) return
    setError(null)
    try {
      const [vitals, meds] = await Promise.all([
        dashboardService.fetchVitals(email),
        medicationService.listMedications(email),
      ])
      if (vitals) {
        setMonitoringActive((vitals.monitoring_active ?? 1) === 1)
      }
      setMedRemindersEnabled(meds.reminder_prefs?.reminders_enabled ?? true)
    } catch (err) {
      setError(getApiErrorMessage(err, 'Could not load current backend preferences.'))
    } finally {
      setIsLoading(false)
    }
  }, [email])

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadSettings()
    }, 0)
    return () => window.clearTimeout(timer)
  }, [loadSettings])

  const handleToggleMonitoring = async (next: boolean) => {
    if (!email || isUpdatingMonitoring) return
    setIsUpdatingMonitoring(true)
    setMonitoringActive(next)
    try {
      await dashboardService.updateVitals({
        email,
        monitoring_active: next ? 1 : 0,
        safety_status: next ? 'Safe' : 'Monitoring Paused',
      })
      clearDashboardCache(email)
      void fetchDashboardOutcome(email, { force: true })
      showToast({
        variant: 'info',
        title: next ? 'Monitoring enabled' : 'Monitoring paused',
        description: 'Safety monitoring preference updated in MySQL.',
      })
    } catch (err) {
      setMonitoringActive(!next)
      showToast({
        variant: 'error',
        title: 'Update failed',
        description: getApiErrorMessage(err, 'Could not save monitoring preference.'),
      })
    } finally {
      setIsUpdatingMonitoring(false)
    }
  }

  const handleToggleMedReminders = async (next: boolean) => {
    if (!email || isUpdatingMeds) return
    setIsUpdatingMeds(true)
    setMedRemindersEnabled(next)
    try {
      await medicationService.setReminderPrefs(email, next)
      clearDashboardCache(email)
      showToast({
        variant: 'info',
        title: next ? 'Medication reminders enabled' : 'Medication reminders paused',
        description: 'Preference saved in medication_reminder_prefs.',
      })
    } catch (err) {
      setMedRemindersEnabled(!next)
      showToast({
        variant: 'error',
        title: 'Update failed',
        description: getApiErrorMessage(err, 'Could not save reminder preference.'),
      })
    } finally {
      setIsUpdatingMeds(false)
    }
  }

  const handleToggleLocationPref = (next: boolean) => {
    setShareLocationPrompt(next)
    try {
      window.localStorage.setItem(`safe_fall_loc_pref_${email}`, next ? '1' : '0')
    } catch {
      // Ignore storage errors
    }
    showToast({
      variant: 'info',
      title: 'Browser preference saved',
      description: next
        ? 'Browser GPS will be requested automatically for SOS & Safe Zone checks.'
        : 'Browser GPS requests disabled until manually triggered.',
    })
  }

  const handleLogoutConfirm = () => {
    setShowLogoutDialog(false)
    logout()
    showToast({
      variant: 'info',
      title: 'Signed out',
      description: 'Your Safe Fall session has been closed.',
    })
    navigate('/login', { replace: true })
  }

  if (isLoading) {
    return <CardSkeleton lines={6} />
  }

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <PageHeader
        eyebrow="Preferences & Security"
        title="Settings & Preferences"
        description="Control fall alert sharing, medication reminders, location permissions, and device session."
      />

      {error && <AlertBanner variant="warning" message={error} />}

      <Card padding="md" className="space-y-4">
        <CardHeader
          eyebrow="Synced Preferences"
          title="Monitoring & Alert Controls"
          subtitle={`Configured for ${email}`}
          action={<ShieldCheck className="h-5 w-5 text-[#0F766E]" />}
        />

        <div className="divide-y divide-[#E2ECF6]">
          <div className="py-3.5">
            <ToggleSwitch
              checked={monitoringActive}
              disabled={isUpdatingMonitoring}
              onChange={(val) => void handleToggleMonitoring(val)}
              label="Fall detection monitoring active"
              description="Updates monitoring_active in dashboard_vitals."
            />
          </div>

          <div className="py-3.5">
            <ToggleSwitch
              checked={medRemindersEnabled}
              disabled={isUpdatingMeds}
              onChange={(val) => void handleToggleMedReminders(val)}
              label="Medication reminder schedule"
              description="Synced with medication_reminder_prefs in MySQL."
            />
          </div>

          <div className="py-3.5">
            <ToggleSwitch
              checked={shareLocationPrompt}
              onChange={handleToggleLocationPref}
              label="Share browser GPS during SOS alerts"
              description="Attaches coordinates when browser geolocation access is granted."
            />
          </div>
        </div>
      </Card>

      <Card padding="md">
        <CardHeader
          eyebrow="Quick Links"
          title="Account & Hardware Management"
          action={<Bell className="h-5 w-5 text-[#2563EB]" />}
        />
        <div className="mt-4 flex flex-wrap gap-2.5">
          <Link to="/profile/edit">
            <Button variant="outline" size="sm">
              Edit Profile
            </Button>
          </Link>
          <Link to="/contacts">
            <Button variant="outline" size="sm">
              Emergency Contacts
            </Button>
          </Link>
          <Link to="/devices">
            <Button variant="outline" size="sm">
              Connected Devices
            </Button>
          </Link>
        </div>
      </Card>

      <Card padding="md" className="border-[#FECACA] bg-[#FEF2F2]/50">
        <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
          <div className="flex items-start gap-3">
            <Shield className="mt-0.5 h-5 w-5 shrink-0 text-[#DC2626]" />
            <div>
              <h2 className="text-sm font-bold text-[#1E293B]">Sign out of this browser session?</h2>
              <p className="text-xs text-[#64748B]">
                Your care circle settings and saved records remain safely stored in MySQL.
              </p>
            </div>
          </div>

          <Button
            type="button"
            variant="danger"
            onClick={() => setShowLogoutDialog(true)}
            leftIcon={<LogOut className="h-4 w-4" />}
          >
            Sign Out
          </Button>
        </div>
      </Card>

      <ConfirmDialog
        open={showLogoutDialog}
        onClose={() => setShowLogoutDialog(false)}
        onConfirm={handleLogoutConfirm}
        title="Sign out of Safe Fall"
        description="Close your active session in this browser and return to the Sign In screen?"
        confirmLabel="Sign Out"
        variant="danger"
      />
    </div>
  )
}

