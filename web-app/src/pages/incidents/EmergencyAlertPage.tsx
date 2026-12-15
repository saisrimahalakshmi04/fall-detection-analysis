import {
  CheckCircle2,
  MapPin,
  PauseCircle,
  PlayCircle,
  ShieldAlert,
  Siren,
  Users,
} from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  CardHeader,
  CardSkeleton,
  PageHeader,
  Textarea,
} from '../../components'
import { clearDashboardCache, fetchDashboardOutcome, isActiveFallIncident, useAuth, useToast } from '../../hooks'
import { dashboardService, fallService, sosService, type NormalizedFallRecord } from '../../services'
import type { EmergencyContactDto } from '../../types/backend.types'
import { getApiErrorMessage } from '../../utils'

interface EmergencyLocationState {
  incidentId?: string
}

const INITIAL_COUNTDOWN_SECONDS = 26

export function EmergencyAlertPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const state = (location.state as EmergencyLocationState | null) ?? null
  const targetIncidentId = state?.incidentId ?? ''

  const { user } = useAuth()
  const { showToast } = useToast()
  const email = user?.email?.trim() ?? ''

  const [incident, setIncident] = useState<NormalizedFallRecord | null>(null)
  const [contacts, setContacts] = useState<EmergencyContactDto[]>([])
  const [isLoading, setIsLoading] = useState<boolean>(() => Boolean(email))
  const [countdownSeconds, setCountdownSeconds] = useState(INITIAL_COUNTDOWN_SECONDS)
  const [countdownPaused, setCountdownPaused] = useState(true)
  const [customMessage, setCustomMessage] = useState(
    'Emergency SOS triggered! Please check in with me immediately.',
  )
  const [attachGps, setAttachGps] = useState(true)
  const [isSending, setIsSending] = useState(false)
  const [isCancelling, setIsCancelling] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const loadContext = useCallback(async () => {
    if (!email) return
    setError(null)
    try {
      const [history, contactList] = await Promise.all([
        fallService.listHistory(email),
        sosService.listContacts(email),
      ])
      const match =
        (targetIncidentId
          ? history.find(
              (r) => r.incident_id === targetIncidentId || String(r.id) === targetIncidentId,
            )
          : undefined) ??
        history.find(isActiveFallIncident) ??
        null
      setIncident(match)
      setContacts(contactList)
      if (match) {
        setCountdownPaused(false)
      }
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to load emergency alert workspace.'))
    } finally {
      setIsLoading(false)
    }
  }, [email, targetIncidentId])

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadContext()
    }, 0)
    return () => window.clearTimeout(timer)
  }, [loadContext])

  const incidentLocation = incident?.location ?? ''
  const senderName = user?.fullname ?? email

  const sendSosNow = useCallback(async () => {
    if (!email || isSending) return
    setIsSending(true)
    setError(null)

    let latitude: number | null = null
    let longitude: number | null = null
    let locationText = incidentLocation || 'Web Emergency Alert'

    if (attachGps && typeof navigator !== 'undefined' && navigator.geolocation) {
      try {
        const pos = await new Promise<GeolocationPosition>((resolve, reject) => {
          navigator.geolocation.getCurrentPosition(resolve, reject, { timeout: 3000 })
        })
        latitude = pos.coords.latitude
        longitude = pos.coords.longitude
        locationText = `${incidentLocation ? `${incidentLocation} · ` : ''}Lat ${latitude.toFixed(5)}, Lng ${longitude.toFixed(5)}`
      } catch {
        // Proceed smoothly even if geolocation permission is declined
      }
    }

    try {
      const response = await sosService.sendSosAlert({
        email,
        user_name: senderName,
        message: customMessage.trim(),
        latitude,
        longitude,
        location_text: locationText,
      })

      clearDashboardCache(email)
      void fetchDashboardOutcome(email, { force: true })

      showToast({
        variant: response.success ? 'success' : 'warning',
        title: `SOS Status: ${response.delivery_status}`,
        description: response.message,
      })

      navigate('/sos-confirmation', {
        replace: true,
        state: { sosResult: response },
      })
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to dispatch SOS emergency alert.'))
      setCountdownPaused(true)
    } finally {
      setIsSending(false)
    }
  }, [email, isSending, attachGps, incidentLocation, senderName, customMessage, showToast, navigate])

  // Active 1s countdown matching Android's 26-second emergency alert escalation
  useEffect(() => {
    if (isLoading || countdownPaused || isSending) return
    if (countdownSeconds <= 0) {
      const autoTimer = window.setTimeout(() => {
        void sendSosNow()
      }, 0)
      return () => window.clearTimeout(autoTimer)
    }
    const timer = window.setTimeout(() => {
      setCountdownSeconds((prev) => Math.max(0, prev - 1))
    }, 1000)
    return () => window.clearTimeout(timer)
  }, [isLoading, countdownPaused, countdownSeconds, isSending, sendSosNow])

  const handleSafeCancel = async () => {
    if (!email || isCancelling) return
    setCountdownPaused(true)
    setIsCancelling(true)
    try {
      if (incident) {
        await fallService.resolveEvent({
          email,
          id: incident.id,
          incident_id: incident.incident_id,
          resolved_by: user?.fullname || 'Patient',
          resolution_notes: 'User confirmed safe and cancelled SOS escalation.',
        })
      }
      await dashboardService.updateVitals({
        email,
        safety_status: 'Safe',
        safety_headline: 'All is well at home.',
        safety_subtext: 'Alert cancelled by user. Monitoring remains active.',
        monitoring_active: 1,
      })
      clearDashboardCache(email)
      void fetchDashboardOutcome(email, { force: true })
      showToast({
        variant: 'success',
        title: 'Alert cancelled',
        description: 'Status reset to Safe.',
      })
      navigate('/dashboard', { replace: true })
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Cancel failed',
        description: getApiErrorMessage(err, 'Could not cancel alert.'),
      })
    } finally {
      setIsCancelling(false)
    }
  }

  if (isLoading) {
    return <CardSkeleton lines={6} />
  }

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Emergency Response"
        eyebrowTone="danger"
        title="Emergency Fall Alert & SOS Countdown"
        actions={
          <Link to="/sos-confirmation">
            <Button variant="outline">View SOS Delivery Log</Button>
          </Link>
        }
      />

      {error && <AlertBanner variant="error" message={error} />}

      {contacts.length === 0 && (
        <AlertBanner
          variant="warning"
          title="No emergency contacts saved"
          message={
            <span>
              Add at least one trusted contact before triggering SOS alerts.{' '}
              <Link to="/contacts" className="font-bold underline">
                Add emergency contacts
              </Link>
            </span>
          }
        />
      )}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <Card padding="lg" className="border-[#FECACA] bg-[#FFF1F2] lg:col-span-7">
          <div className="flex flex-col items-center text-center">
            <div className="flex h-24 w-24 flex-col items-center justify-center rounded-full border-4 border-[#DC2626] bg-white shadow-sm">
              <span className="font-mono text-3xl font-extrabold text-[#DC2626]">
                {countdownSeconds}s
              </span>
              <span className="text-[10px] font-bold tracking-wider text-[#991B1B] uppercase">
                {countdownPaused ? 'Ready' : 'Auto SOS'}
              </span>
            </div>

            <h2 className="mt-4 text-xl font-bold text-[#7F1D1D]">
              {incident
                ? `Active Fall Alert · ${incident.location || 'Monitored Area'}`
                : 'Manual Emergency SOS Trigger'}
            </h2>
            <p className="mt-1 max-w-md text-xs leading-relaxed text-[#991B1B]">
              {incident
                ? `${incident.event_time || incident.created_at} — Confirm you are safe before the timer completes, or send the SOS alert immediately.`
                : 'Start the countdown or send an SOS emergency alert directly to your saved contacts.'}
            </p>
          </div>

          <div className="mt-6 space-y-4">
            <Textarea
              label="SOS alert message"
              rows={2}
              value={customMessage}
              onChange={(e) => setCustomMessage(e.target.value)}
              disabled={isSending}
            />

            <label className="flex cursor-pointer items-center gap-2 text-xs text-[#7F1D1D]">
              <input
                type="checkbox"
                checked={attachGps}
                onChange={(e) => setAttachGps(e.target.checked)}
                disabled={isSending}
                className="h-4 w-4 rounded border-[#FCA5A5] text-[#DC2626]"
              />
              <MapPin className="h-3.5 w-3.5" />
              <span>Attach current browser GPS coordinates if available</span>
            </label>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <Button
                type="button"
                variant="danger"
                size="lg"
                isLoading={isSending}
                onClick={() => void sendSosNow()}
                leftIcon={<Siren className="h-5 w-5" />}
              >
                Send SOS Now
              </Button>

              <Button
                type="button"
                variant="teal"
                size="lg"
                isLoading={isCancelling}
                onClick={() => void handleSafeCancel()}
                leftIcon={<CheckCircle2 className="h-5 w-5" />}
              >
                I&apos;m Safe · Cancel Alert
              </Button>
            </div>

            <div className="flex justify-center">
              <Button
                type="button"
                size="sm"
                variant="outline"
                onClick={() => setCountdownPaused((p) => !p)}
                leftIcon={
                  countdownPaused ? (
                    <PlayCircle className="h-4 w-4" />
                  ) : (
                    <PauseCircle className="h-4 w-4" />
                  )
                }
              >
                {countdownPaused ? 'Start 26s Auto-Countdown' : 'Pause Countdown'}
              </Button>
            </div>
          </div>
        </Card>

        {/* Right: Target Contacts + Attached Evidence */}
        <div className="space-y-6 lg:col-span-5">
          <Card padding="md">
            <CardHeader
              eyebrow="Notification Recipients"
              title={`${contacts.length} Saved Contact(s)`}
              subtitle="Contacts notified when SOS dispatches"
              action={
                <Link to="/contacts" className="text-xs font-semibold text-[#2563EB]">
                  Manage →
                </Link>
              }
            />
            <div className="mt-4 space-y-2.5">
              {contacts.length === 0 ? (
                <div className="rounded-xl border border-dashed border-[#D6E4F0] bg-[#F8FBFF] p-4 text-center text-xs text-[#64748B]">
                  <Users className="mx-auto mb-1.5 h-5 w-5 text-[#94A3B8]" />
                  No emergency contacts registered yet.
                </div>
              ) : (
                contacts.map((c) => (
                  <div
                    key={c.id}
                    className="flex items-center justify-between rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] px-3.5 py-2.5 text-xs"
                  >
                    <div>
                      <div className="font-bold text-[#1E293B]">{c.contact_name}</div>
                      <div className="text-[#64748B]">
                        {c.relationship} · {c.full_phone}
                      </div>
                    </div>
                    {c.is_primary && <Badge variant="info">Primary</Badge>}
                  </div>
                ))
              )}
            </div>
          </Card>

          {incident && (
            <Card padding="md">
              <CardHeader
                eyebrow="Active Incident Context"
                title={incident.location || 'Detected Room'}
                subtitle={incident.incident_id}
                action={
                  <Badge variant="emergency">
                    <ShieldAlert className="mr-1 inline h-3 w-3" />
                    {incident.status}
                  </Badge>
                }
              />
              {incident.resolvedPhotoUrl && (
                <img
                  src={incident.resolvedPhotoUrl}
                  alt="Captured incident evidence"
                  loading="lazy"
                  decoding="async"
                  className="mt-4 aspect-video w-full rounded-xl border border-[#E2ECF6] object-cover"
                />
              )}
              {incident.resolvedVideoUrl && (
                <video
                  src={incident.resolvedVideoUrl}
                  controls
                  className="mt-3 aspect-video w-full rounded-xl border border-[#E2ECF6] bg-black"
                />
              )}
            </Card>
          )}
        </div>
      </div>
    </div>
  )
}
