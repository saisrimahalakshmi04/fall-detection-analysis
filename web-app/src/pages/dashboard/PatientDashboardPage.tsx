import {
  Activity,
  ArrowRight,
  Bell,
  Camera,
  CheckCircle2,
  Clock,
  FileText,
  HeartPulse,
  MapPin,
  Pill,
  Shield,
  ShieldAlert,
  Siren,
  Users,
  Video,
} from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertBanner,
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
  SafetyHeroCard,
  SosConfirmDialog,
} from '../../components/dashboard'
import { isActiveFallIncident, useDashboardData, useToast } from '../../hooks'
import type { NormalizedFallRecord } from '../../services'
import { cn, getApiErrorMessage } from '../../utils'

function getFallStatusBadgeVariant(record: NormalizedFallRecord): BadgeVariant {
  if (isActiveFallIncident(record)) return 'emergency'
  const status = (record.status || '').toLowerCase()
  if (status.includes('acknowledg')) return 'warning'
  if (status.includes('resolv') || status.includes('safe')) return 'safe'
  return 'neutral'
}

export function PatientDashboardPage() {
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
    markNotificationRead,
    markAllNotificationsRead,
    dispatchSosAlert,
  } = useDashboardData()

  const [showSafetyDialog, setShowSafetyDialog] = useState(false)
  const [showVitalsDialog, setShowVitalsDialog] = useState(false)
  const [showSosDialog, setShowSosDialog] = useState(false)
  const [isTogglingMonitoring, setIsTogglingMonitoring] = useState(false)
  const [busyMedId, setBusyMedId] = useState<string | null>(null)
  const [busyNotificationId, setBusyNotificationId] = useState<string | null>(null)

  const displayName = dataset.profile?.fullname || user?.fullname || 'Patient'
  const vitals = dataset.vitals
  const monitoringActive = (vitals?.monitoring_active ?? 1) === 1
  const aiOnline = Boolean(dataset.cctvServiceStatus?.service_online)

  const [formattedDate] = useState(() =>
    new Date().toLocaleDateString(undefined, {
      weekday: 'long',
      month: 'long',
      day: 'numeric',
    }),
  )

  const handleToggleMonitoring = async () => {
    if (isTogglingMonitoring) return
    setIsTogglingMonitoring(true)
    try {
      const nextActive = monitoringActive ? 0 : 1
      await updateVitals({
        monitoring_active: nextActive,
        safety_status: nextActive === 1 ? 'Safe' : 'Monitoring Paused',
        safety_headline:
          nextActive === 1 ? 'All is well at home.' : 'Home monitoring is temporarily paused.',
        safety_subtext:
          nextActive === 1
            ? 'Monitoring is active. Your care circle is connected and ready.'
            : 'Resume monitoring anytime to receive real-time fall alerts.',
      })
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Update failed',
        description: getApiErrorMessage(err, 'Could not change monitoring state.'),
      })
    } finally {
      setIsTogglingMonitoring(false)
    }
  }

  const handleMedicationToggle = async (
    med: (typeof dataset.medications)[number],
    currentlyTaken: boolean,
  ) => {
    if (busyMedId) return
    setBusyMedId(String(med.id))
    try {
      await logMedicationDose(med, currentlyTaken ? 'PENDING' : 'TAKEN')
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Medication update failed',
        description: getApiErrorMessage(err, 'Could not update medication status.'),
      })
    } finally {
      setBusyMedId(null)
    }
  }

  const handleMarkNotificationRead = async (id: string) => {
    if (busyNotificationId) return
    setBusyNotificationId(id)
    try {
      await markNotificationRead(id)
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Could not mark notification',
        description: getApiErrorMessage(err, 'Failed to update notification.'),
      })
    } finally {
      setBusyNotificationId(null)
    }
  }

  const fallColumns: TableColumn<NormalizedFallRecord>[] = [
    {
      key: 'event_time',
      header: 'Detected Time',
      render: (row) => (
        <div>
          <div className="font-semibold text-[#1E293B]">
            {row.event_time || row.created_at || 'Recorded event'}
          </div>
          <div className="font-mono text-[11px] text-[#64748B]">
            {row.incident_id || `ID #${row.id}`}
          </div>
        </div>
      ),
    },
    {
      key: 'location',
      header: 'Location',
      render: (row) => (
        <div>
          <div className="font-medium text-[#1E293B]">{row.location || 'Unspecified room'}</div>
          <div className="text-[11px] text-[#64748B]">{row.source_type || 'Monitoring'}</div>
        </div>
      ),
    },
    {
      key: 'status',
      header: 'Status',
      render: (row) => (
        <Badge
          variant={getFallStatusBadgeVariant(row)}
          dot={isActiveFallIncident(row)}
          pulse={isActiveFallIncident(row)}
        >
          {row.status || 'Recorded'}
        </Badge>
      ),
    },
    {
      key: 'action',
      header: 'Details',
      align: 'right',
      render: () => (
        <Link
          to="/fall-history"
          className="inline-flex items-center gap-1 text-xs font-semibold text-[#2563EB] hover:text-[#1D4ED8]"
        >
          <span>Inspect</span>
          <ArrowRight className="h-3 w-3" />
        </Link>
      ),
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
      {/* Greeting & Primary Clinical Actions */}
      <PageHeader
        eyebrow={formattedDate}
        title={`Hello, ${displayName}`}
        leading={<SafeFallLogo size="md" />}
        description={
          dataset.profile?.home_address ? (
            <span className="inline-flex items-center gap-1.5 text-xs">
              <MapPin className="h-3.5 w-3.5 shrink-0 text-[#2563EB]" />
              <span>{dataset.profile.home_address}</span>
            </span>
          ) : undefined
        }
        actions={
          <>
            <Link to="/monitoring">
              <Button variant="outline" size="md" leftIcon={<Video className="h-4 w-4 text-[#2563EB]" />}>
                Live Monitor
              </Button>
            </Link>
            <Button
              type="button"
              variant="danger"
              size="md"
              disabled={sosCooldownSeconds > 0}
              onClick={() => setShowSosDialog(true)}
              leftIcon={<Siren className="h-4 w-4" />}
            >
              {sosCooldownSeconds > 0 ? `SOS Cooldown (${sosCooldownSeconds}s)` : 'SOS Emergency'}
            </Button>
          </>
        }
      />

      {failedSources.length > 0 && (
        <AlertBanner
          variant="warning"
          title="Some live data sources could not be reached"
          message={
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span>{failedSources[0]}</span>
              <Button size="sm" variant="outline" onClick={refresh} isLoading={isRefreshing}>
                Retry sync
              </Button>
            </div>
          }
        />
      )}

      {/* Safety Status Hero Card */}
      <SafetyHeroCard
        vitals={vitals}
        activeFallCount={computed.activeFalls.length}
        isRefreshing={isRefreshing}
        isUpdatingMonitoring={isTogglingMonitoring}
        onRefresh={refresh}
        onEditStatus={() => setShowSafetyDialog(true)}
        onToggleMonitoring={handleToggleMonitoring}
      />

      {/* 4-Card Clinical KPI Grid */}
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard
          label="Heart Rate (click to update)"
          value={vitals?.heart_rate ?? '—'}
          unit={vitals?.heart_rate ? 'bpm' : undefined}
          helper={vitals?.heart_rate_status || 'Latest recorded pulse'}
          accent="teal"
          icon={<HeartPulse className="h-5 w-5" />}
          badge={<Badge variant="teal">{vitals?.heart_rate_time || 'Synced'}</Badge>}
          onClick={() => setShowVitalsDialog(true)}
        />

        <StatCard
          label="Blood Oxygen · SpO2 (click to update)"
          value={vitals?.blood_oxygen ?? '—'}
          unit={vitals?.blood_oxygen ? '%' : undefined}
          helper={vitals?.blood_oxygen_status || 'Oxygen saturation'}
          accent="blue"
          icon={<Activity className="h-5 w-5" />}
          badge={<Badge variant="info">SpO2</Badge>}
          onClick={() => setShowVitalsDialog(true)}
        />

        <Link to="/monitoring" className="block">
          <StatCard
            interactive
            label="CCTV Cameras & AI Service"
            value={`${computed.connectedCamerasCount}/${dataset.cameras.length}`}
            unit="online"
            helper={
              aiOnline
                ? 'Python YOLOv8 fall detection service ONLINE'
                : 'AI detection service offline · Open Live Monitor'
            }
            accent={aiOnline ? 'teal' : 'amber'}
            icon={<Camera className="h-5 w-5" />}
            badge={
              <Badge variant={aiOnline ? 'safe' : 'warning'} dot={aiOnline}>
                {aiOnline ? 'AI Online' : 'AI Offline'}
              </Badge>
            }
          />
        </Link>

        <Link to="/contacts" className="block">
          <StatCard
            interactive
            label="Emergency Care Circle"
            value={String(dataset.contacts.length)}
            unit={dataset.contacts.length === 1 ? 'contact' : 'contacts'}
            helper={
              computed.primaryContact
                ? `Primary: ${computed.primaryContact.contact_name} (${computed.primaryContact.full_phone})`
                : 'No contacts added yet · Manage contacts'
            }
            accent={dataset.contacts.length === 0 ? 'danger' : 'blue'}
            icon={<Users className="h-5 w-5" />}
            badge={
              <Badge variant={dataset.contacts.length > 0 ? 'safe' : 'warning'}>
                {dataset.contacts.length > 0 ? 'Ready' : 'Setup needed'}
              </Badge>
            }
          />
        </Link>
      </div>

      {/* Middle Section: Quick Care Hub + Today's Medications + SOS & Cameras */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <div className="space-y-6 lg:col-span-7">
          {/* Quick Care Hub Shortcuts */}
          <Card padding="md">
            <CardHeader
              eyebrow="Care Hub"
              title="Monitoring & Safety Shortcuts"
              subtitle="Direct access to patient tools synced with your Safe Fall account"
            />
            <div className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-3">
              {[
                {
                  to: '/monitoring',
                  label: 'Live CCTV & AI',
                  meta: `${dataset.cameras.length} camera(s)`,
                  icon: Camera,
                },
                {
                  to: '/fall-history',
                  label: 'Fall History',
                  meta: `${dataset.falls.length} record(s)`,
                  icon: Clock,
                },
                {
                  to: '/safe-zone',
                  label: 'Safe Zone Map',
                  meta: 'Geofence alerts',
                  icon: Shield,
                },
                {
                  to: '/medications',
                  label: 'Medications',
                  meta: `${computed.takenTodayCount}/${computed.totalMedicationsCount} taken today`,
                  icon: Pill,
                },
                {
                  to: '/vitals',
                  label: 'Vital Signs',
                  meta: 'Trends & logs',
                  icon: HeartPulse,
                },
                {
                  to: '/reports',
                  label: 'Care Reports',
                  meta: 'Export & share',
                  icon: FileText,
                },
              ].map((shortcut) => {
                const Icon = shortcut.icon
                return (
                  <Link
                    key={shortcut.to}
                    to={shortcut.to}
                    className="group flex flex-col justify-between rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] p-3.5 transition-all hover:border-[#2563EB]/40 hover:bg-white hover:shadow-xs"
                  >
                    <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-[#EBF3FE] text-[#2563EB] transition-colors group-hover:bg-[#2563EB] group-hover:text-white">
                      <Icon className="h-4 w-4" aria-hidden="true" />
                    </div>
                    <div className="mt-3">
                      <div className="text-xs font-bold text-[#1E293B]">{shortcut.label}</div>
                      <div className="text-[11px] text-[#64748B]">{shortcut.meta}</div>
                    </div>
                  </Link>
                )
              })}
            </div>
          </Card>

          {/* Medication Schedule Today */}
          <Card padding="md">
            <CardHeader
              eyebrow="Daily Adherence"
              title="Today's Medications"
              subtitle={
                computed.totalMedicationsCount > 0
                  ? `${computed.takenTodayCount} of ${computed.totalMedicationsCount} scheduled medication(s) marked taken today`
                  : 'No medications scheduled yet'
              }
              action={
                <Link to="/medications" className="text-xs font-semibold text-[#2563EB] hover:text-[#1D4ED8]">
                  Manage schedule →
                </Link>
              }
            />

            {computed.medicationsWithTodayStatus.length === 0 ? (
              <div className="mt-4 rounded-xl border border-dashed border-[#D6E4F0] bg-[#F8FBFF]">
                <EmptyState
                  icon={<Pill className="h-5 w-5" />}
                  title="No medications scheduled"
                  description="Add your prescriptions or daily supplements so Safe Fall can track dose adherence."
                  action={
                    <Link to="/medications">
                      <Button size="sm">Add medication</Button>
                    </Link>
                  }
                />
              </div>
            ) : (
              <div className="mt-4 space-y-2.5">
                {computed.medicationsWithTodayStatus.slice(0, 4).map(({ medication, isTakenToday }) => (
                  <div
                    key={medication.id}
                    className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[#E2ECF6] bg-white px-4 py-3"
                  >
                    <div className="flex min-w-0 items-center gap-3">
                      <div
                        className={cn(
                          'flex h-9 w-9 shrink-0 items-center justify-center rounded-xl',
                          isTakenToday
                            ? 'bg-[#DCFCE7] text-[#15803D]'
                            : 'bg-[#EBF3FE] text-[#2563EB]',
                        )}
                      >
                        {isTakenToday ? (
                          <CheckCircle2 className="h-4 w-4" />
                        ) : (
                          <Pill className="h-4 w-4" />
                        )}
                      </div>
                      <div className="min-w-0">
                        <div className="truncate text-sm font-bold text-[#1E293B]">
                          {medication.name}
                        </div>
                        <div className="truncate text-xs text-[#64748B]">
                          {medication.dosage || 'Dose'} · {medication.scheduled_time || medication.time || 'Scheduled'}
                          {medication.instructions ? ` · ${medication.instructions}` : ''}
                        </div>
                      </div>
                    </div>

                    <div className="flex items-center gap-2">
                      <Badge variant={isTakenToday ? 'safe' : 'warning'}>
                        {isTakenToday ? 'Taken' : 'Pending'}
                      </Badge>
                      <Button
                        type="button"
                        size="sm"
                        variant={isTakenToday ? 'outline' : 'teal'}
                        isLoading={busyMedId === String(medication.id)}
                        onClick={() => handleMedicationToggle(medication, isTakenToday)}
                      >
                        {isTakenToday ? 'Undo' : 'Mark Taken'}
                      </Button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </Card>
        </div>

        {/* Right Column: SOS Dispatch + Connected Cameras + Notifications */}
        <div className="space-y-6 lg:col-span-5">
          {/* Emergency Dispatch Panel */}
          <Card padding="md" className="border-[#FECACA] bg-[#FEF2F2]/60">
            <CardHeader
              eyebrow="Emergency Response"
              title="SOS Emergency Dispatch"
              subtitle="Send immediate SMS/alert coordinates to your emergency contacts"
              action={
                <Link
                  to="/emergency-alert"
                  className="text-xs font-semibold text-[#DC2626] hover:text-[#B91C1C]"
                >
                  Countdown mode →
                </Link>
              }
            />

            <div className="mt-4 space-y-3">
              <Button
                type="button"
                variant="danger"
                size="lg"
                fullWidth
                disabled={sosCooldownSeconds > 0}
                onClick={() => setShowSosDialog(true)}
                leftIcon={<Siren className="h-5 w-5" />}
              >
                {sosCooldownSeconds > 0
                  ? `SOS Cooldown Active (${sosCooldownSeconds}s)`
                  : 'TRIGGER SOS EMERGENCY'}
              </Button>

              <div className="flex items-center justify-between rounded-xl border border-[#FECACA] bg-white px-3.5 py-2.5 text-xs">
                <div>
                  <div className="font-bold text-[#1E293B]">
                    {dataset.contacts.length} Emergency Contact{dataset.contacts.length === 1 ? '' : 's'}
                  </div>
                  <div className="text-[#64748B]">
                    {dataset.sosHistory.length > 0
                      ? `Last SOS logged: ${dataset.sosHistory[0].created_at} (${dataset.sosHistory[0].delivery_status})`
                      : 'No SOS dispatches recorded yet'}
                  </div>
                </div>
                <Link to="/contacts" className="font-semibold text-[#2563EB] hover:text-[#1D4ED8]">
                  Manage
                </Link>
              </div>
            </div>
          </Card>

          {/* Recent Alerts & Notifications Feed */}
          <Card padding="md">
            <CardHeader
              eyebrow="Activity & Alerts"
              title="Recent Notifications"
              subtitle={
                computed.unreadNotificationsCount > 0
                  ? `${computed.unreadNotificationsCount} unread notification(s)`
                  : 'All notifications read'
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
                      Mark all read
                    </Button>
                  )}
                  <Link
                    to="/notifications"
                    className="text-xs font-semibold text-[#2563EB] hover:text-[#1D4ED8]"
                  >
                    All →
                  </Link>
                </div>
              }
            />

            {dataset.notifications.length === 0 ? (
              <div className="mt-4 rounded-xl border border-dashed border-[#D6E4F0] bg-[#F8FBFF]">
                <EmptyState
                  icon={<Bell className="h-5 w-5" />}
                  title="No notifications yet"
                  description="Fall detections, caregiver messages, and SOS delivery alerts will appear here."
                />
              </div>
            ) : (
              <div className="mt-4 space-y-2.5">
                {dataset.notifications.slice(0, 4).map((note) => (
                  <div
                    key={note.id}
                    className={cn(
                      'rounded-xl border px-3.5 py-3 text-xs transition-colors',
                      note.is_read
                        ? 'border-[#E2ECF6] bg-white'
                        : 'border-[#BFDBFE] bg-[#EBF3FE]/50',
                    )}
                  >
                    <div className="flex items-start justify-between gap-2">
                      <div className="min-w-0">
                        <div className="flex items-center gap-1.5">
                          {!note.is_read && (
                            <span className="h-2 w-2 shrink-0 rounded-full bg-[#2563EB]" />
                          )}
                          <span className="truncate font-bold text-[#1E293B]">{note.title}</span>
                        </div>
                        {note.description && (
                          <p className="mt-0.5 line-clamp-2 text-[#64748B]">{note.description}</p>
                        )}
                      </div>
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
                    <div className="mt-2 flex items-center justify-between text-[11px] text-[#64748B]">
                      <span>{note.time_text || note.created_at || 'Recent'}</span>
                      {!note.is_read && (
                        <button
                          type="button"
                          disabled={busyNotificationId === note.id}
                          onClick={() => void handleMarkNotificationRead(note.id)}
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
      </div>

      {/* Bottom Analytics & Recent Fall History Table */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <div className="lg:col-span-5">
          <FallActivityChart falls={dataset.falls} />
        </div>

        <div className="lg:col-span-7">
          <Card padding="md" className="h-full">
            <CardHeader
              eyebrow="Incident Log"
              title="Recent Fall Events"
              subtitle="Latest records from MySQL fall_events"
              action={
                <Link
                  to="/fall-history"
                  className="text-xs font-semibold text-[#2563EB] hover:text-[#1D4ED8]"
                >
                  Full history →
                </Link>
              }
              className="mb-4"
            />
            <DataTable
              columns={fallColumns}
              data={dataset.falls.slice(0, 6)}
              rowKey={(row) => String(row.id || row.incident_id)}
              emptyTitle="No fall incidents recorded"
              emptyDescription="Your fall incident history is clear. Continuous monitoring alerts will log automatically here."
              emptyAction={
                <Link to="/monitoring">
                  <Button size="sm" variant="outline" leftIcon={<ShieldAlert className="h-3.5 w-3.5" />}>
                    Check Live Monitor
                  </Button>
                </Link>
              }
            />
          </Card>
        </div>
      </div>

      {/* Interactive Edit & SOS Dialogs */}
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
