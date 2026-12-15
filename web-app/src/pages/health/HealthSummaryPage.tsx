import { Activity, ClipboardList, HeartPulse, Pill, Plus, RefreshCw, ShieldAlert, Trash2 } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertBanner,
  Avatar,
  Badge,
  Button,
  Card,
  CardHeader,
  CardSkeleton,
  ConfirmDialog,
  EmptyState,
  PageHeader,
  StatCard,
  Textarea,
} from '../../components'
import { isActiveFallIncident, useDashboardData, useToast } from '../../hooks'

interface LocalCareNote {
  id: string
  author: string
  text: string
  createdAt: string
}

function loadNotes(key: string): LocalCareNote[] {
  try {
    const raw = window.localStorage.getItem(key)
    return raw ? (JSON.parse(raw) as LocalCareNote[]) : []
  } catch {
    return []
  }
}

export function HealthSummaryPage() {
  const { showToast } = useToast()
  const { user, dataset, computed, isLoading, isRefreshing, failedSources, refresh } =
    useDashboardData()

  const storageKey = `safe_fall_care_notes_${user?.email?.trim() || 'user'}`
  const [notes, setNotes] = useState<LocalCareNote[]>(() => loadNotes(storageKey))
  const [noteInput, setNoteInput] = useState('')
  const [deletingNote, setDeletingNote] = useState<LocalCareNote | null>(null)

  const handleAddNote = (e: FormEvent) => {
    e.preventDefault()
    const trimmed = noteInput.trim()
    if (!trimmed) return
    const nextNote: LocalCareNote = {
      id: String(Date.now()),
      author: dataset.profile?.fullname || user?.fullname || 'Caregiver',
      text: trimmed,
      createdAt: new Date().toLocaleString(),
    }
    const nextList = [nextNote, ...notes]
    setNotes(nextList)
    setNoteInput('')
    try {
      window.localStorage.setItem(storageKey, JSON.stringify(nextList))
    } catch {
      // Ignore storage error
    }
    showToast({
      variant: 'success',
      title: 'Care note added',
      description: 'Saved to local caregiver care notes.',
    })
  }

  const handleDeleteNote = (id: string) => {
    const nextList = notes.filter((n) => n.id !== id)
    setNotes(nextList)
    try {
      window.localStorage.setItem(storageKey, JSON.stringify(nextList))
    } catch {
      // Ignore storage error
    }
  }

  if (isLoading) {
    return (
      <div className="space-y-6">
        <CardSkeleton lines={3} />
        <CardSkeleton lines={5} />
      </div>
    )
  }

  const displayName = dataset.profile?.fullname || user?.fullname || 'Patient'

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Consolidated Care View"
        title={`Patient Health Summary · ${displayName}`}
        leading={<Avatar name={displayName} src={dataset.profile?.resolvedPhotoUrl} size="lg" />}
        description={
          <span className="text-xs">
            {user?.email}
            {dataset.profile?.home_address ? ` · ${dataset.profile.home_address}` : ''}
          </span>
        }
        actions={
          <>
            <Button
              variant="outline"
              isLoading={isRefreshing}
              onClick={refresh}
              leftIcon={<RefreshCw className="h-4 w-4" />}
            >
              Refresh
            </Button>
            <Link to="/reports">
              <Button variant="primary">Care Reports</Button>
            </Link>
          </>
        }
      />

      {failedSources.length > 0 && <AlertBanner variant="warning" message={failedSources[0]} />}

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard
          label="Heart Rate"
          value={dataset.vitals?.heart_rate || '—'}
          unit="bpm"
          helper={dataset.vitals?.heart_rate_status}
          icon={<HeartPulse className="h-5 w-5" />}
          accent="teal"
        />
        <StatCard
          label="SpO2"
          value={dataset.vitals?.blood_oxygen || '—'}
          unit="%"
          helper={dataset.vitals?.blood_oxygen_status}
          icon={<Activity className="h-5 w-5" />}
          accent="blue"
        />
        <StatCard
          label="Medications Today"
          value={`${computed.takenTodayCount}/${computed.totalMedicationsCount}`}
          unit="taken"
          helper="From today's dose logs"
          icon={<Pill className="h-5 w-5" />}
          accent="blue"
        />
        <StatCard
          label="Active / Total Falls"
          value={`${computed.activeFalls.length}/${dataset.falls.length}`}
          unit="events"
          helper={computed.activeFalls.length > 0 ? 'Unresolved incident present' : 'All clear'}
          icon={<ShieldAlert className="h-5 w-5" />}
          accent={computed.activeFalls.length > 0 ? 'danger' : 'teal'}
        />
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* Recent Incidents + Medications */}
        <Card padding="md" className="lg:col-span-6">
          <CardHeader
            eyebrow="Clinical Timeline"
            title="Recent Incidents & Medications"
            subtitle="Live snapshot from MySQL"
          />

          <div className="mt-4 space-y-4">
            <div>
              <div className="mb-2 flex items-center justify-between text-xs font-bold text-[#1E293B]">
                <span>Latest Fall History</span>
                <Link to="/fall-history" className="text-[#2563EB]">
                  All records →
                </Link>
              </div>
              {dataset.falls.length === 0 ? (
                <p className="text-xs text-[#64748B]">No fall incidents recorded.</p>
              ) : (
                <div className="space-y-2">
                  {dataset.falls.slice(0, 3).map((f) => (
                    <div
                      key={f.id || f.incident_id}
                      className="flex items-center justify-between rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] px-3 py-2 text-xs"
                    >
                      <span className="font-medium text-[#1E293B]">
                        {f.location} · {f.event_time || f.created_at}
                      </span>
                      <Badge variant={isActiveFallIncident(f) ? 'emergency' : 'safe'}>
                        {f.status}
                      </Badge>
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div className="border-t border-[#E2ECF6] pt-3">
              <div className="mb-2 flex items-center justify-between text-xs font-bold text-[#1E293B]">
                <span>Scheduled Medications</span>
                <Link to="/medications" className="text-[#2563EB]">
                  Manage →
                </Link>
              </div>
              {computed.medicationsWithTodayStatus.length === 0 ? (
                <p className="text-xs text-[#64748B]">No active medications configured.</p>
              ) : (
                <div className="space-y-2">
                  {computed.medicationsWithTodayStatus.slice(0, 4).map(({ medication, isTakenToday }) => (
                    <div
                      key={medication.id}
                      className="flex items-center justify-between rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] px-3 py-2 text-xs"
                    >
                      <span className="font-medium text-[#1E293B]">
                        {medication.name} ({medication.dosage}) · {medication.scheduled_time}
                      </span>
                      <Badge variant={isTakenToday ? 'safe' : 'warning'}>
                        {isTakenToday ? 'Taken' : 'Pending'}
                      </Badge>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        </Card>

        {/* Caregiver Notes (Browser-persisted, transparent notice) */}
        <Card padding="md" className="lg:col-span-6">
          <CardHeader
            eyebrow="Observations"
            title="Caregiver Care Notes"
            subtitle="Session/browser observations saved locally per account"
            action={<ClipboardList className="h-5 w-5 text-[#0F766E]" />}
          />

          <form onSubmit={handleAddNote} className="mt-4 space-y-3">
            <Textarea
              label="Add clinical / observation note"
              rows={2}
              placeholder="e.g. Walking steady today; reminded to hydrate after afternoon dose."
              value={noteInput}
              onChange={(e) => setNoteInput(e.target.value)}
            />
            <Button type="submit" size="sm" leftIcon={<Plus className="h-3.5 w-3.5" />}>
              Save Note
            </Button>
          </form>

          {notes.length === 0 ? (
            <div className="mt-4 rounded-xl border border-dashed border-[#D6E4F0] bg-[#F8FBFF]">
              <EmptyState
                icon={<ClipboardList className="h-5 w-5" />}
                title="No care notes yet"
                description="Record caregiver observations or doctor follow-up reminders above."
              />
            </div>
          ) : (
            <div className="mt-4 space-y-2.5">
              {notes.map((n) => (
                <div
                  key={n.id}
                  className="flex items-start justify-between gap-3 rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] px-3.5 py-2.5 text-xs"
                >
                  <div>
                    <div className="font-medium text-[#1E293B]">{n.text}</div>
                    <div className="mt-1 text-[11px] text-[#64748B]">
                      {n.author} · {n.createdAt}
                    </div>
                  </div>
                  <button
                    type="button"
                    onClick={() => setDeletingNote(n)}
                    className="cursor-pointer rounded-md p-1 text-[#64748B] transition-colors hover:bg-white hover:text-[#DC2626]"
                    aria-label="Delete care note"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                </div>
              ))}
            </div>
          )}
        </Card>
      </div>

      <ConfirmDialog
        open={Boolean(deletingNote)}
        onClose={() => setDeletingNote(null)}
        onConfirm={() => {
          if (deletingNote) {
            handleDeleteNote(deletingNote.id)
            showToast({
              variant: 'info',
              title: 'Care note deleted',
              description: 'Observation note removed.',
            })
            setDeletingNote(null)
          }
        }}
        title="Delete Care Note"
        description="Remove this care note from your local observation log?"
        confirmLabel="Delete Note"
        variant="danger"
      />
    </div>
  )
}

