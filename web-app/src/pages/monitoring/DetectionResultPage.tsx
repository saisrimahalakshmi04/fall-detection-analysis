import {
  Activity,
  CheckCircle2,
  Clock,
  HeartPulse,
  MapPin,
  ShieldAlert,
  ShieldCheck,
  Siren,
  XCircle,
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
  EmptyState,
  PageHeader,
} from '../../components'
import { isActiveFallIncident, useAuth, useToast } from '../../hooks'
import { dashboardService, fallService, type NormalizedFallRecord } from '../../services'
import type { DashboardVitalsDto } from '../../types/backend.types'
import { getApiErrorMessage } from '../../utils'

interface DetectionLocationState {
  incidentId?: string
}

export function DetectionResultPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const state = (location.state as DetectionLocationState | null) ?? null
  const targetIncidentId = state?.incidentId ?? ''
  const { user } = useAuth()
  const { showToast } = useToast()
  const email = user?.email?.trim() ?? ''

  const [incident, setIncident] = useState<NormalizedFallRecord | null>(null)
  const [vitals, setVitals] = useState<DashboardVitalsDto | null>(null)
  const [isLoading, setIsLoading] = useState<boolean>(() => Boolean(email))
  const [busyAction, setBusyAction] = useState<'acknowledge' | 'resolve' | 'dismiss' | null>(null)
  const [error, setError] = useState<string | null>(null)

  const loadLatest = useCallback(async () => {
    if (!email) return
    setError(null)
    try {
      const [history, vitalsData] = await Promise.all([
        fallService.listHistory(email),
        dashboardService.fetchVitals(email),
      ])
      const target =
        (targetIncidentId
          ? history.find(
              (r) => r.incident_id === targetIncidentId || String(r.id) === targetIncidentId,
            )
          : undefined) ??
        history.find(isActiveFallIncident) ??
        history[0] ??
        null
      setIncident(target)
      setVitals(vitalsData)
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to load detection result details.'))
    } finally {
      setIsLoading(false)
    }
  }, [email, targetIncidentId])

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadLatest()
    }, 0)
    return () => window.clearTimeout(timer)
  }, [loadLatest])

  const handleAction = async (action: 'acknowledge' | 'resolve' | 'dismiss') => {
    if (!incident || !email || busyAction) return
    setBusyAction(action)
    try {
      const actor = user?.fullname || 'User'
      if (action === 'acknowledge') {
        await fallService.acknowledgeEvent({
          email,
          id: incident.id,
          incident_id: incident.incident_id,
          acknowledged_by: actor,
        })
      } else if (action === 'resolve') {
        await fallService.resolveEvent({
          email,
          id: incident.id,
          incident_id: incident.incident_id,
          resolved_by: actor,
          resolution_notes: 'Confirmed safe via Detection Result review.',
        })
      } else {
        await fallService.dismissEvent({
          email,
          id: incident.id,
          incident_id: incident.incident_id,
          resolution_notes: 'Dismissed as false alert.',
        })
      }

      showToast({
        variant: 'success',
        title: `Incident ${action === 'acknowledge' ? 'acknowledged' : action === 'resolve' ? 'resolved' : 'dismissed'}`,
        description: `${incident.location || 'Incident'} status updated in MySQL.`,
      })
      await loadLatest()
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Action failed',
        description: getApiErrorMessage(err, 'Could not update incident status.'),
      })
    } finally {
      setBusyAction(null)
    }
  }

  if (isLoading) {
    return (
      <div className="space-y-6">
        <CardSkeleton lines={4} />
        <CardSkeleton lines={5} />
      </div>
    )
  }

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Incident Review"
        title="Fall Detection Result"
        actions={
          <>
            <Link to="/fall-history">
              <Button variant="outline">View All Incidents</Button>
            </Link>
            <Link to="/monitoring">
              <Button variant="outline">Back to Monitor</Button>
            </Link>
          </>
        }
      />

      {error && <AlertBanner variant="error" message={error} />}

      {!incident ? (
        <Card padding="lg">
          <EmptyState
            icon={<ShieldCheck className="h-6 w-6 text-[#16A34A]" />}
            title="No fall detections recorded"
            description="No incident records were found in MySQL for your account."
            action={
              <Link to="/monitoring">
                <Button>Open Live Monitor</Button>
              </Link>
            }
          />
        </Card>
      ) : (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
          <div className="space-y-6 lg:col-span-7">
            <Card
              padding="lg"
              className={
                isActiveFallIncident(incident)
                  ? 'border-[#FECACA] bg-[#FFF1F2]'
                  : 'border-[#BBF7D0] bg-[#F0FDF4]'
              }
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                <Badge
                  variant={isActiveFallIncident(incident) ? 'emergency' : 'safe'}
                  dot={isActiveFallIncident(incident)}
                  pulse={isActiveFallIncident(incident)}
                >
                  {incident.status || 'Recorded'}
                </Badge>
                <span className="font-mono text-xs text-[#475569]">
                  {incident.incident_id || `Record #${incident.id}`}
                </span>
              </div>

              <h2 className="mt-3 text-xl font-bold text-[#1E293B]">
                {incident.detection_result || 'Detection Event Recorded'}
              </h2>
              <p className="mt-1 text-sm text-[#475569]">
                {incident.details || 'Review incident context and confirm patient safety below.'}
              </p>

              <div className="mt-4 grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div className="flex items-center gap-2.5 rounded-xl bg-white/85 px-3.5 py-2.5 text-xs">
                  <MapPin className="h-4 w-4 text-[#2563EB]" />
                  <div>
                    <div className="text-[#64748B]">Location</div>
                    <div className="font-bold text-[#1E293B]">
                      {incident.location || 'Unspecified'}
                    </div>
                  </div>
                </div>
                <div className="flex items-center gap-2.5 rounded-xl bg-white/85 px-3.5 py-2.5 text-xs">
                  <Clock className="h-4 w-4 text-[#0F766E]" />
                  <div>
                    <div className="text-[#64748B]">Detected Time</div>
                    <div className="font-bold text-[#1E293B]">
                      {incident.event_time || incident.created_at}
                    </div>
                  </div>
                </div>
              </div>

              <div className="mt-5 flex flex-wrap gap-2.5">
                <Button
                  type="button"
                  variant="teal"
                  isLoading={busyAction === 'resolve'}
                  onClick={() => void handleAction('resolve')}
                  leftIcon={<CheckCircle2 className="h-4 w-4" />}
                >
                  I&apos;m Safe · Resolve
                </Button>
                <Button
                  type="button"
                  variant="secondary"
                  isLoading={busyAction === 'acknowledge'}
                  onClick={() => void handleAction('acknowledge')}
                  leftIcon={<ShieldAlert className="h-4 w-4" />}
                >
                  Acknowledge
                </Button>
                <Button
                  type="button"
                  variant="outline"
                  isLoading={busyAction === 'dismiss'}
                  onClick={() => void handleAction('dismiss')}
                  leftIcon={<XCircle className="h-4 w-4" />}
                >
                  False Alert
                </Button>
                <Button
                  type="button"
                  variant="danger"
                  onClick={() =>
                    navigate('/emergency-alert', {
                      state: { incidentId: incident.incident_id },
                    })
                  }
                  leftIcon={<Siren className="h-4 w-4" />}
                >
                  Trigger Emergency SOS
                </Button>
              </div>
            </Card>

            {/* Current Vitals Context */}
            <Card padding="md">
              <CardHeader
                eyebrow="Vitals Context"
                title="Patient Readings"
                subtitle="Fetched from dashboard_fetch.php"
              />
              <div className="mt-4 grid grid-cols-2 gap-4">
                <div className="flex items-center gap-3 rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] p-3.5">
                  <HeartPulse className="h-5 w-5 text-[#0F766E]" />
                  <div>
                    <div className="text-xs text-[#64748B]">Heart Rate</div>
                    <div className="text-lg font-bold text-[#1E293B]">
                      {vitals?.heart_rate || '—'} {vitals?.heart_rate ? 'bpm' : ''}
                    </div>
                  </div>
                </div>
                <div className="flex items-center gap-3 rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] p-3.5">
                  <Activity className="h-5 w-5 text-[#2563EB]" />
                  <div>
                    <div className="text-xs text-[#64748B]">Blood Oxygen</div>
                    <div className="text-lg font-bold text-[#1E293B]">
                      {vitals?.blood_oxygen || '—'} {vitals?.blood_oxygen ? '%' : ''}
                    </div>
                  </div>
                </div>
              </div>
            </Card>
          </div>

          {/* Evidence Preview */}
          <Card padding="md" className="lg:col-span-5">
            <CardHeader
              eyebrow="Captured Media"
              title="Photo & Video Evidence"
              subtitle={`Source: ${incident.source_type || 'Monitoring'}`}
            />

            <div className="mt-4 space-y-4">
              {incident.resolvedPhotoUrl ? (
                <img
                  src={incident.resolvedPhotoUrl}
                  alt="Captured fall incident frame"
                  loading="lazy"
                  decoding="async"
                  className="aspect-video w-full rounded-xl border border-[#E2ECF6] object-cover"
                />
              ) : (
                <div className="rounded-xl border border-dashed border-[#D6E4F0] bg-[#F8FBFF] px-4 py-10 text-center text-xs text-[#64748B]">
                  No captured photo attached to this incident.
                </div>
              )}

              {incident.resolvedVideoUrl && (
                <video
                  src={incident.resolvedVideoUrl}
                  controls
                  className="aspect-video w-full rounded-xl border border-[#E2ECF6] bg-black"
                />
              )}
            </div>
          </Card>
        </div>
      )}
    </div>
  )
}
