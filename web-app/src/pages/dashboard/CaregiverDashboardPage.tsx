import {
  Activity,
  Bell,
  Camera,
  Check,
  CheckCircle2,
  Cpu,
  FileText,
  HeartPulse,
  MapPin,
  Phone,
  Pill,
  RefreshCw,
  Shield,
  ShieldAlert,
  ShieldCheck,
  Users,
  Video,
  XCircle,
} from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertBanner,
  Avatar,
  Badge,
  Button,
  Card,
  CardHeader,
  CardSkeleton,
  DataTable,
  EmptyState,
  PageHeader,
  SafeFallLogo,
  StatCard,
  TableSkeleton,
  type BadgeVariant,
  type TableColumn,
} from '../../components'
import {
  EditSafetyStatusDialog,
  EditVitalsDialog,
  FallActivityChart,
  SosConfirmDialog,
} from '../../components/dashboard'
import { isActiveFallIncident, useDashboardData, useToast } from '../../hooks'
import type { NormalizedFallRecord } from '../../services'
import { cn, getApiErrorMessage } from '../../utils'

function getFallBadgeVariant(record: NormalizedFallRecord): BadgeVariant {
  if (isActiveFallIncident(record)) return 'emergency'
  const status = (record.status || '').toLowerCase()
  if (status.includes('acknowledg')) return 'warning'
  if (status.includes('resolv') || status.includes('safe')) return 'safe'
  return 'neutral'
}

export function CaregiverDashboardPage() {
  const { showToast } = useToast()
  const {
    user,
    dataset,
    computed,
    isLoading,
    isRefreshing,
    failedSources,
    sosCooldownSeconds,
    refresh,
    updateVitals,
    logMedicationDose,
    handleFallAction,
    markNotificationRead,
    markAllNotificationsRead,
    dispatchSosAlert,
  } = useDashboardData()

  const [showSafetyDialog, setShowSafetyDialog] = useState(false)
  const [showVitalsDialog, setShowVitalsDialog] = useState(false)
  const [showSosDialog, setShowSosDialog] = useState(false)
  const [busyFallKey, setBusyFallKey] = useState<string | null>(null)
  const [busyMedId, setBusyMedId] = useState<string | null>(null)

  const displayName = dataset.profile?.fullname || user?.fullname || 'Caregiver'
  const vitals = dataset.vitals
  const latestActiveFall = computed.activeFalls[0] ?? null
  const aiOnline = Boolean(dataset.cctvServiceStatus?.service_online)
  const aiCameras = dataset.cctvServiceStatus?.details?.cameras
    ? Object.values(dataset.cctvServiceStatus.details.cameras)
    : []

  const runFallAction = async (
    action: 'acknowledge' | 'resolve' | 'dismiss',
    record: NormalizedFallRecord,
  ) => {
    const key = `${action}-${record.id || record.incident_id}`
    if (busyFallKey) return
    setBusyFallKey(key)
    try {
      await handleFallAction(action, record)
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Action failed',
        description: getApiErrorMessage(err, 'Could not update fall incident status.'),
      })
    } finally {
      setBusyFallKey(null)
    }
  }

  const incidentColumns: TableColumn<NormalizedFallRecord>[] = [
    {
      key: 'incident',
      header: 'Incident & Time',
      render: (row) => (
        <div>
          <div className="font-semibold text-[#1E293B]">
            {row.event_time || row.created_at || 'Recorded event'}
          </div>
          <div className="font-mono text-[11px] text-[#64748B]">
            {row.incident_id || `Record #${row.id}`}
          </div>
        </div>
      ),
    },
    {
      key: 'location',
      header: 'Room & Source',
      render: (row) => (
        <div>
          <div className="font-medium text-[#1E293B]">{row.location || 'Unspecified room'}</div>
          <div className="text-[11px] text-[#64748B]">
            {row.source_type || 'Monitoring'}
            {row.details ? ` · ${row.details}` : ''}
          </div>
        </div>
      ),
    },
    {
      key: 'status',
      header: 'Status',
      render: (row) => (
        <Badge
          variant={getFallBadgeVariant(row)}
          dot={isActiveFallIncident(row)}
          pulse={isActiveFallIncident(row)}
        >
          {row.status || 'Recorded'}
        </Badge>
      ),
    },
    {
      key: 'response',
      header: 'Caregiver Actions',
      align: 'right',
      render: (row) => {
        const statusLower = (row.status || '').toLowerCase()
        const isResolved = statusLower.includes('resolv') || statusLower.includes('dismiss')
        const rowId = row.id || row.incident_id
        return (
          <div className="flex flex-wrap items-center justify-end gap-1.5">
            {!isResolved && !statusLower.includes('acknowledg') && (
              <Button
                type="button"
                size="sm"
                variant="secondary"
                isLoading={busyFallKey === `acknowledge-${rowId}`}
                onClick={() => void runFallAction('acknowledge', row)}
              >
                Acknowledge
              </Button>
            )}
            {!isResolved && (
              <Button
                type="button"
                size="sm"
                variant="teal"
                isLoading={busyFallKey === `resolve-${rowId}`}
                onClick={() => void runFallAction('resolve', row)}
              >
                Resolve
              </Button>
            )}
            <Link
              to="/fall-history"
              className="px-2 py-1 text-xs font-semibold text-[#2563EB] hover:text-[#1D4ED8]"
            >
              Details
            </Link>
          </div>
        )
      },
    },
  ]

  if (isLoading) {
    return (
      <div className="space-y-6">
        <CardSkeleton lines={2} />
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
          <CardSkeleton lines={2} />
          <CardSkeleton lines={2} />
          <CardSkeleton lines={2} />
          <CardSkeleton lines={2} />
        </div>
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
          <div className="lg:col-span-7">
            <TableSkeleton rows={4} columns={4} />
          </div>
          <div className="lg:col-span-5">
            <CardSkeleton lines={5} />
          </div>
        </div>
      </div>
    )
  }

  return (
    <div className="space-y-6">
      {/* Caregiver Header Bar */}
      <PageHeader
        eyebrow="Caregiver Workspace"
        title={`Hello, ${displayName}`}
        leading={<SafeFallLogo size="md" />}
        badges={
          <Badge variant={aiOnline ? 'safe' : 'warning'} dot={aiOnline}>
            {aiOnline ? 'AI CCTV Online' : 'AI CCTV Offline'}
          </Badge>
        }
        description={
          <span className="text-xs">
            Monitoring account: <span className="font-semibold text-[#1E293B]">{user?.email}</span>
            {dataset.profile?.home_address ? ` · ${dataset.profile.home_address}` : ''}
          </span>
        }
        actions={
          <>
            <Button
              type="button"
              variant="outline"
              size="md"
              isLoading={isRefreshing}
              onClick={refresh}
              leftIcon={<RefreshCw className="h-4 w-4" />}
            >
              Sync data
            </Button>
            <Link to="/health-summary">
              <Button variant="outline" size="md" leftIcon={<Activity className="h-4 w-4 text-[#0D9488]" />}>
                Health Summary
              </Button>
            </Link>
            <Link to="/monitoring">
              <Button variant="primary" size="md" leftIcon={<Video className="h-4 w-4" />}>
                Live CCTV
              </Button>
            </Link>
          </>
        }
      />

      {failedSources.length > 0 && (
        <AlertBanner
          variant="warning"
          title="Some backend endpoints returned an error"
          message={
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span>{failedSources[0]}</span>
              <Button size="sm" variant="outline" onClick={refresh} isLoading={isRefreshing}>
                Retry
              </Button>
            </div>
          }
        />
      )}

      {/* Urgent Alert Check-In Panel OR Calm All-Clear Status */}
      {latestActiveFall ? (
        <Card padding="lg" className="border-[#FECACA] bg-[#FFF1F2] shadow-(--shadow-sf-elevated)">
          <div className="flex flex-col gap-5 lg:flex-row lg:items-center lg:justify-between">
            <div className="flex items-start gap-4">
              <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl bg-[#DC2626] text-white shadow-xs">
                <ShieldAlert className="h-6 w-6" aria-hidden="true" />
              </div>

              <div className="min-w-0 space-y-1.5">
                <div className="flex flex-wrap items-center gap-2">
                  <Badge variant="emergency" dot pulse>
                    {computed.activeFalls.length} Active Alert
                    {computed.activeFalls.length > 1 ? 's' : ''}
                  </Badge>
                  <span className="font-mono text-xs text-[#991B1B]">
                    {latestActiveFall.incident_id || `ID #${latestActiveFall.id}`}
                  </span>
                </div>

                <h2 className="text-lg font-bold text-[#7F1D1D] sm:text-xl">
                  Check-in needed · {latestActiveFall.location || 'Monitored area'}
                </h2>
                <p className="text-xs leading-relaxed text-[#991B1B]">
                  {latestActiveFall.event_time || latestActiveFall.created_at} ·{' '}
                  {latestActiveFall.source_type || 'Monitoring'}
                  {latestActiveFall.details ? ` — ${latestActiveFall.details}` : ''}
                </p>
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-2.5 lg:shrink-0">
              <Button
                type="button"
                variant="secondary"
                size="md"
                isLoading={
                  busyFallKey ===
                  `acknowledge-${latestActiveFall.id || latestActiveFall.incident_id}`
                }
                onClick={() => void runFallAction('acknowledge', latestActiveFall)}
                leftIcon={<Check className="h-4 w-4" />}
              >
                Acknowledge
              </Button>
              <Button
                type="button"
                variant="teal"
                size="md"
                isLoading={
                  busyFallKey === `resolve-${latestActiveFall.id || latestActiveFall.incident_id}`
                }
                onClick={() => void runFallAction('resolve', latestActiveFall)}
                leftIcon={<CheckCircle2 className="h-4 w-4" />}
              >
                Mark Safe / Resolve
              </Button>
              <Button
                type="button"
                variant="outline"
                size="md"
                isLoading={
                  busyFallKey === `dismiss-${latestActiveFall.id || latestActiveFall.incident_id}`
                }
                onClick={() => void runFallAction('dismiss', latestActiveFall)}
                leftIcon={<XCircle className="h-4 w-4" />}
              >
                Dismiss
              </Button>
              <Link to="/emergency-alert">
                <Button type="button" variant="danger" size="md">
                  Emergency SOS
                </Button>
              </Link>
            </div>
          </div>
        </Card>
      ) : (
        <Card padding="md" className="border-[#BBF7D0] bg-[#F0FDF4]">
          <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
            <div className="flex items-center gap-3">
              <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl bg-[#16A34A] text-white">
                <ShieldCheck className="h-5 w-5" aria-hidden="true" />
              </div>
              <div>
                <div className="flex items-center gap-2">
                  <h2 className="text-base font-bold text-[#14532D]">
                    {vitals?.safety_headline || 'All clear — No unacknowledged fall alerts'}
                  </h2>
                  <Badge variant="safe">{vitals?.safety_status || 'Safe'}</Badge>
                </div>
                <p className="text-xs text-[#166534]">
                  {vitals?.safety_subtext ||
                    'Monitoring status is healthy across configured devices and incident logs.'}
                </p>
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-2">
              <Button size="sm" variant="outline" onClick={() => setShowSafetyDialog(true)}>
                Update status
              </Button>
              <Button
                size="sm"
                variant="danger"
                disabled={sosCooldownSeconds > 0}
                onClick={() => setShowSosDialog(true)}
              >
                {sosCooldownSeconds > 0 ? `SOS (${sosCooldownSeconds}s)` : 'Dispatch SOS'}
              </Button>
            </div>
          </div>
        </Card>
      )}

      {/* 4-Card Caregiver KPI Overview */}
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard
          label="Heart Rate & SpO2 (click to edit)"
          value={vitals ? `${vitals.heart_rate} bpm` : '—'}
          unit={vitals ? `· ${vitals.blood_oxygen}% SpO2` : undefined}
          helper={vitals?.heart_rate_status || 'Latest wearable sync'}
          accent="teal"
          icon={<HeartPulse className="h-5 w-5" />}
          badge={<Badge variant="teal">{vitals?.connected_device || 'Sensor'}</Badge>}
          onClick={() => setShowVitalsDialog(true)}
        />

        <Link to="/fall-history" className="block">
          <StatCard
            interactive
            label="Fall Response Queue"
            value={String(computed.activeFalls.length)}
            unit={`active / ${dataset.falls.length} total`}
            helper={
              computed.activeFalls.length > 0
                ? 'Active alert awaiting caregiver resolution'
                : 'No pending fall events in queue'
            }
            accent={computed.activeFalls.length > 0 ? 'danger' : 'blue'}
            icon={<ShieldAlert className="h-5 w-5" />}
            badge={
              <Badge variant={computed.activeFalls.length > 0 ? 'emergency' : 'safe'}>
                {computed.activeFalls.length > 0 ? 'Action needed' : 'Clear'}
              </Badge>
            }
          />
        </Link>

        <Link to="/medications" className="block">
          <StatCard
            interactive
            label="Medication Adherence Today"
            value={`${computed.takenTodayCount}/${computed.totalMedicationsCount}`}
            unit="doses taken"
            helper={
              computed.totalMedicationsCount > 0
                ? `${Math.round((computed.takenTodayCount / computed.totalMedicationsCount) * 100)}% completed today`
                : 'No medications scheduled yet'
            }
            accent="blue"
            icon={<Pill className="h-5 w-5" />}
            badge={
              <Badge
                variant={
                  computed.totalMedicationsCount > 0 &&
                  computed.takenTodayCount === computed.totalMedicationsCount
                    ? 'safe'
                    : 'info'
                }
              >
                Schedule
              </Badge>
            }
          />
        </Link>

        <Link to="/monitoring" className="block">
          <StatCard
            interactive
            label="Cameras & Alerts"
            value={`${computed.connectedCamerasCount}/${dataset.cameras.length}`}
            unit="cameras online"
            helper={`${computed.unreadNotificationsCount} unread notification(s) · ${dataset.contacts.length} SOS contact(s)`}
            accent={computed.connectedCamerasCount > 0 ? 'teal' : 'amber'}
            icon={<Camera className="h-5 w-5" />}
            badge={
              <Badge variant={aiOnline ? 'safe' : 'warning'}>
                {aiOnline ? 'Service Online' : 'Offline'}
              </Badge>
            }
          />
        </Link>
      </div>

      {/* Main Caregiver Operations Grid: Incident Queue Table + Real Chart */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <div className="lg:col-span-7">
          <Card padding="md" className="h-full">
            <CardHeader
              eyebrow="Caregiver Triage"
              title="Fall Incident Response Queue"
              subtitle="Acknowledge, resolve, or review captured fall history directly"
              action={
                <Link
                  to="/fall-history"
                  className="text-xs font-semibold text-[#2563EB] hover:text-[#1D4ED8]"
                >
                  Open full history →
                </Link>
              }
              className="mb-4"
            />
            <DataTable
              columns={incidentColumns}
              data={dataset.falls.slice(0, 6)}
              rowKey={(row) => String(row.id || row.incident_id)}
              emptyTitle="No fall incidents logged"
              emptyDescription="No fall alerts have been recorded for this account yet."
              emptyAction={
                <Link to="/monitoring">
                  <Button size="sm" variant="outline">
                    Open CCTV Monitor
                  </Button>
                </Link>
              }
            />
          </Card>
        </div>

        <div className="lg:col-span-5">
          <FallActivityChart falls={dataset.falls} />
        </div>
      </div>

      {/* Bottom Caregiver Grid: CCTV Stations, Medication Check & Care Circle, Notifications */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* CCTV & AI Telemetry */}
        <Card padding="md" className="lg:col-span-4">
          <CardHeader
            eyebrow="Station Status"
            title="Cameras & AI Posture"
            subtitle="Configured CCTV stations & Python AI stream health"
            action={
              <Link to="/monitoring" className="text-xs font-semibold text-[#2563EB] hover:text-[#1D4ED8]">
                Manage →
              </Link>
            }
          />

          {dataset.cameras.length === 0 ? (
            <div className="mt-4 rounded-xl border border-dashed border-[#D6E4F0] bg-[#F8FBFF]">
              <EmptyState
                icon={<Camera className="h-5 w-5" />}
                title="No cameras configured"
                description="Add an RTSP camera in Live CCTV & AI to monitor rooms in real time."
                action={
                  <Link to="/monitoring">
                    <Button size="sm">Add camera</Button>
                  </Link>
                }
              />
            </div>
          ) : (
            <div className="mt-4 space-y-2.5">
              {dataset.cameras.slice(0, 4).map((cam) => {
                const connected = (cam.connection_status || '').toUpperCase() === 'CONNECTED'
                const liveTelemetry = aiCameras.find(
                  (t) =>
                    t.camera_name.toLowerCase() === cam.camera_name.toLowerCase() ||
                    t.room_name.toLowerCase() === cam.room_name.toLowerCase(),
                )
                return (
                  <div
                    key={cam.id}
                    className="flex items-center justify-between gap-3 rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] px-3.5 py-2.5"
                  >
                    <div className="min-w-0">
                      <div className="truncate text-xs font-bold text-[#1E293B]">
                        {cam.camera_name}
                      </div>
                      <div className="truncate text-[11px] text-[#64748B]">
                        {cam.room_name || 'Room'}
                        {liveTelemetry?.actions?.posture
                          ? ` · Posture: ${liveTelemetry.actions.posture}`
                          : cam.resolution
                            ? ` · ${cam.resolution}`
                            : ''}
                      </div>
                    </div>
                    <Badge variant={connected ? 'safe' : 'neutral'}>
                      {cam.connection_status || 'DISCONNECTED'}
                    </Badge>
                  </div>
                )
              })}
              <Link
                to="/ai-analysis"
                className="inline-flex items-center gap-1.5 pt-1 text-xs font-semibold text-[#0F766E] hover:text-[#0D9488]"
              >
                <Cpu className="h-3.5 w-3.5" />
                <span>Inspect AI movement analysis →</span>
              </Link>
            </div>
          )}
        </Card>

        {/* Care Overview: Location, Contacts & Medication Adherence */}
        <Card padding="md" className="lg:col-span-4">
          <CardHeader
            eyebrow="Care Overview"
            title="Home, Contacts & Meds"
            subtitle="Verified patient context & today's medication doses"
            action={
              <Link to="/reports" className="text-xs font-semibold text-[#2563EB] hover:text-[#1D4ED8]">
                Reports →
              </Link>
            }
          />

          <div className="mt-4 space-y-3">
            {/* Home & Location Link */}
            <Link
              to="/safe-zone"
              className="flex items-center justify-between rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] p-3 transition-colors hover:border-[#2563EB]/40"
            >
              <div className="flex min-w-0 items-center gap-2.5">
                <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-[#EBF3FE] text-[#2563EB]">
                  <MapPin className="h-4 w-4" />
                </div>
                <div className="min-w-0">
                  <div className="truncate text-xs font-bold text-[#1E293B]">
                    Safe Zone &amp; Location
                  </div>
                  <div className="truncate text-[11px] text-[#64748B]">
                    {dataset.profile?.home_address || 'Configure home address & geofence'}
                  </div>
                </div>
              </div>
              <Shield className="h-4 w-4 shrink-0 text-[#0F766E]" />
            </Link>

            {/* Primary Contact Summary */}
            <Link
              to="/contacts"
              className="flex items-center justify-between rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] p-3 transition-colors hover:border-[#2563EB]/40"
            >
              <div className="flex min-w-0 items-center gap-2.5">
                {computed.primaryContact ? (
                  <Avatar name={computed.primaryContact.contact_name} size="sm" />
                ) : (
                  <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-[#FEE2E2] text-[#DC2626]">
                    <Users className="h-4 w-4" />
                  </div>
                )}
                <div className="min-w-0">
                  <div className="truncate text-xs font-bold text-[#1E293B]">
                    {computed.primaryContact
                      ? computed.primaryContact.contact_name
                      : 'Emergency Contacts'}
                  </div>
                  <div className="truncate text-[11px] text-[#64748B]">
                    {computed.primaryContact
                      ? `${computed.primaryContact.relationship} · ${computed.primaryContact.full_phone}`
                      : 'No contacts saved yet'}
                  </div>
                </div>
              </div>
              <Phone className="h-4 w-4 shrink-0 text-[#2563EB]" />
            </Link>

            {/* Medication Quick List */}
            <div className="space-y-2 border-t border-[#E2ECF6] pt-2">
              <div className="flex items-center justify-between text-xs">
                <span className="font-bold text-[#1E293B]">Today&apos;s Doses</span>
                <Link to="/medications" className="font-semibold text-[#2563EB]">
                  Full schedule
                </Link>
              </div>
              {computed.medicationsWithTodayStatus.length === 0 ? (
                <p className="text-xs text-[#64748B]">No medications configured for today.</p>
              ) : (
                computed.medicationsWithTodayStatus.slice(0, 3).map(({ medication, isTakenToday }) => (
                  <div
                    key={medication.id}
                    className="flex items-center justify-between gap-2 text-xs"
                  >
                    <div className="min-w-0">
                      <span className="truncate font-semibold text-[#1E293B]">
                        {medication.name}
                      </span>
                      <span className="ml-1.5 text-[#64748B]">
                        {medication.scheduled_time || medication.time}
                      </span>
                    </div>
                    <Button
                      type="button"
                      size="sm"
                      variant={isTakenToday ? 'outline' : 'teal'}
                      isLoading={busyMedId === String(medication.id)}
                      onClick={() => {
                        if (busyMedId) return
                        setBusyMedId(String(medication.id))
                        void logMedicationDose(
                          medication,
                          isTakenToday ? 'PENDING' : 'TAKEN',
                        ).finally(() => setBusyMedId(null))
                      }}
                    >
                      {isTakenToday ? 'Taken' : 'Log Taken'}
                    </Button>
                  </div>
                ))
              )}
            </div>

            <div className="flex items-center justify-between border-t border-[#E2ECF6] pt-2 text-[11px] text-[#64748B]">
              <Link to="/care-notes" className="inline-flex items-center gap-1 font-semibold text-[#2563EB]">
                <FileText className="h-3.5 w-3.5" />
                <span>Care notes</span>
              </Link>
              <Link to="/live-location" className="inline-flex items-center gap-1 font-semibold text-[#0F766E]">
                <MapPin className="h-3.5 w-3.5" />
                <span>Live location</span>
              </Link>
            </div>
          </div>
        </Card>

        {/* Recent Alerts & Notifications */}
        <Card padding="md" className="lg:col-span-4">
          <CardHeader
            eyebrow="Alerts Feed"
            title="Notifications"
            subtitle={
              computed.unreadNotificationsCount > 0
                ? `${computed.unreadNotificationsCount} unread alert(s)`
                : 'All alerts reviewed'
            }
            action={
              <div className="flex items-center gap-2">
                {computed.unreadNotificationsCount > 0 && (
                  <Button
                    type="button"
                    size="sm"
                    variant="ghost"
                    onClick={() => void markAllNotificationsRead()}
                  >
                    Read all
                  </Button>
                )}
                <Link to="/notifications" className="text-xs font-semibold text-[#2563EB]">
                  View all →
                </Link>
              </div>
            }
          />

          {dataset.notifications.length === 0 ? (
            <div className="mt-4 rounded-xl border border-dashed border-[#D6E4F0] bg-[#F8FBFF]">
              <EmptyState
                icon={<Bell className="h-5 w-5" />}
                title="No alerts yet"
                description="Caregiver notifications and SOS delivery updates will appear here."
              />
            </div>
          ) : (
            <div className="mt-4 space-y-2.5">
              {dataset.notifications.slice(0, 4).map((note) => (
                <div
                  key={note.id}
                  className={cn(
                    'rounded-xl border px-3 py-2.5 text-xs',
                    note.is_read
                      ? 'border-[#E2ECF6] bg-white'
                      : 'border-[#BFDBFE] bg-[#EBF3FE]/60',
                  )}
                >
                  <div className="flex items-start justify-between gap-2">
                    <span className="font-bold text-[#1E293B]">{note.title}</span>
                    <Badge
                      variant={
                        note.tag_type === 'EMERGENCY'
                          ? 'emergency'
                          : note.tag_type === 'SAFE'
                            ? 'safe'
                            : 'info'
                      }
                    >
                      {note.tag_text || note.tag_type || 'Alert'}
                    </Badge>
                  </div>
                  {note.description && (
                    <p className="mt-1 line-clamp-2 text-[#64748B]">{note.description}</p>
                  )}
                  <div className="mt-1.5 flex items-center justify-between text-[11px] text-[#64748B]">
                    <span>{note.time_text || note.created_at || 'Recent'}</span>
                    {!note.is_read && (
                      <button
                        type="button"
                        onClick={() => void markNotificationRead(note.id)}
                        className="cursor-pointer font-semibold text-[#2563EB] hover:text-[#1D4ED8]"
                      >
                        Mark read
                      </button>
                    )}
                  </div>
                </div>
              ))}
            </div>
          )}
        </Card>
      </div>

      {/* Dialogs */}
      <EditSafetyStatusDialog
        open={showSafetyDialog}
        vitals={vitals}
        onClose={() => setShowSafetyDialog(false)}
        onSave={updateVitals}
      />

      <EditVitalsDialog
        open={showVitalsDialog}
        vitals={vitals}
        onClose={() => setShowVitalsDialog(false)}
        onSave={updateVitals}
      />

      <SosConfirmDialog
        open={showSosDialog}
        contactsCount={dataset.contacts.length}
        primaryPhone={computed.primaryContact?.full_phone ?? null}
        cooldownSeconds={sosCooldownSeconds}
        onClose={() => setShowSosDialog(false)}
        onSendSos={dispatchSosAlert}
      />
    </div>
  )
}

