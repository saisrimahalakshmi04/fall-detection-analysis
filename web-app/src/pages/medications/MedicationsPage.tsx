import {
  Bell,
  Calendar,
  CheckCircle2,
  Clock,
  Edit3,
  History,
  Pill,
  Plus,
  RefreshCw,
  Search,
  SkipForward,
  Trash2,
} from 'lucide-react'
import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  CardHeader,
  CardSkeleton,
  ConfirmDialog,
  EmptyState,
  Input,
  PageHeader,
  ToggleSwitch,
  type BadgeVariant,
} from '../../components'
import {
  clearDashboardCache,
  fetchDashboardOutcome,
  getTodayIsoDate,
  useAuth,
  useDebounce,
  useToast,
} from '../../hooks'
import { medicationService } from '../../services'
import type { DoseStatus, MedicationDoseLogDto, MedicationDto } from '../../types/backend.types'
import { cn, getApiErrorMessage } from '../../utils'

function formatIsoOffset(offsetDays: number): { iso: string; weekdayShort: string; dayNum: string } {
  const date = new Date()
  date.setDate(date.getDate() + offsetDays)
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return {
    iso: `${year}-${month}-${day}`,
    weekdayShort: date.toLocaleDateString(undefined, { weekday: 'short' }),
    dayNum: day,
  }
}

function getDoseBadgeVariant(status: DoseStatus): BadgeVariant {
  if (status === 'TAKEN') return 'safe'
  if (status === 'SKIPPED') return 'warning'
  if (status === 'MISSED') return 'emergency'
  return 'info'
}

export function MedicationsPage() {
  const { user } = useAuth()
  const { showToast } = useToast()
  const email = user?.email?.trim() ?? ''

  const [medications, setMedications] = useState<MedicationDto[]>([])
  const [doseLogs, setDoseLogs] = useState<MedicationDoseLogDto[]>([])
  const [remindersEnabled, setRemindersEnabled] = useState(true)
  const [selectedDate, setSelectedDate] = useState<string>(() => getTodayIsoDate())
  const [searchQuery, setSearchQuery] = useState('')
  const debouncedSearch = useDebounce(searchQuery, 200)
  const [isLoading, setIsLoading] = useState<boolean>(() => Boolean(email))
  const [isRefreshing, setIsRefreshing] = useState(false)
  const [isSavingPrefs, setIsSavingPrefs] = useState(false)
  const [busyDoseKey, setBusyDoseKey] = useState<string | null>(null)
  const [deletingMed, setDeletingMed] = useState<MedicationDto | null>(null)
  const [isDeleting, setIsDeleting] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const dateStrip = useMemo(
    () => [-3, -2, -1, 0, 1, 2, 3].map((offset) => formatIsoOffset(offset)),
    [],
  )

  const loadMedications = useCallback(
    async (mode: 'initial' | 'refresh') => {
      if (!email) return
      if (mode === 'refresh') setIsRefreshing(true)
      setError(null)
      try {
        const res = await medicationService.listMedications(email)
        setMedications(res.medications ?? [])
        setDoseLogs(res.dose_logs ?? [])
        setRemindersEnabled(res.reminder_prefs?.reminders_enabled ?? true)
      } catch (err) {
        setError(getApiErrorMessage(err, 'Failed to load medications.'))
      } finally {
        setIsLoading(false)
        setIsRefreshing(false)
      }
    },
    [email],
  )

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadMedications('initial')
    }, 0)
    return () => window.clearTimeout(timer)
  }, [loadMedications])

  const doseStatusForMed = useCallback(
    (med: MedicationDto): { status: DoseStatus; actualTime: string | null } => {
      const log = doseLogs.find(
        (item) =>
          String(item.medication_id) === String(med.id) && item.dose_date === selectedDate,
      )
      if (log) {
        const norm = (log.status || 'PENDING').toUpperCase() as DoseStatus
        return { status: norm, actualTime: log.actual_taken_time }
      }
      if (selectedDate === getTodayIsoDate() && med.is_taken) {
        return { status: 'TAKEN', actualTime: null }
      }
      return { status: 'PENDING', actualTime: null }
    },
    [doseLogs, selectedDate],
  )

  const filteredMedications = useMemo(() => {
    const q = debouncedSearch.trim().toLowerCase()
    if (!q) return medications
    return medications.filter((med) =>
      [med.name, med.dosage, med.instructions, med.notes, med.scheduled_time]
        .filter(Boolean)
        .some((v) => v.toLowerCase().includes(q)),
    )
  }, [medications, debouncedSearch])

  const adherenceSummary = useMemo(() => {
    const total = medications.length
    const taken = medications.filter((m) => doseStatusForMed(m).status === 'TAKEN').length
    const percent = total > 0 ? Math.round((taken / total) * 100) : 0
    return { total, taken, percent }
  }, [medications, doseStatusForMed])

  const handleTogglePrefs = async (next: boolean) => {
    if (!email || isSavingPrefs) return
    setIsSavingPrefs(true)
    setRemindersEnabled(next)
    try {
      await medicationService.setReminderPrefs(email, next)
      clearDashboardCache(email)
      showToast({
        variant: 'info',
        title: next ? 'Reminders enabled' : 'Reminders paused',
        description: 'Medication reminder preferences saved.',
      })
    } catch (err) {
      setRemindersEnabled(!next)
      showToast({
        variant: 'error',
        title: 'Preference update failed',
        description: getApiErrorMessage(err, 'Could not update reminder setting.'),
      })
    } finally {
      setIsSavingPrefs(false)
    }
  }

  const handleDoseStatus = async (med: MedicationDto, status: DoseStatus) => {
    if (!email || busyDoseKey) return
    const key = `${med.id}-${status}`
    setBusyDoseKey(key)
    try {
      const actualTime =
        status === 'TAKEN'
          ? new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
          : ''
      await medicationService.setDoseStatus({
        email,
        medication_id: med.id,
        dose_date: selectedDate,
        status,
        actual_taken_time: actualTime,
        medication_name: med.name,
        dosage: med.dosage,
        tablet_count: med.tablet_count || '1 tablet',
        instructions: med.instructions,
        scheduled_time: med.scheduled_time || med.time,
      })
      showToast({
        variant: status === 'TAKEN' ? 'success' : 'info',
        title: `Dose marked ${status.toLowerCase()}`,
        description: `${med.name} updated for ${selectedDate}.`,
      })
      clearDashboardCache(email)
      void fetchDashboardOutcome(email, { force: true })
      await loadMedications('refresh')
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Could not log dose',
        description: getApiErrorMessage(err, 'Failed to update dose status.'),
      })
    } finally {
      setBusyDoseKey(null)
    }
  }

  const handleDelete = async () => {
    if (!email || !deletingMed || isDeleting) return
    setIsDeleting(true)
    try {
      await medicationService.deleteMedication(deletingMed.id, email)
      showToast({
        variant: 'info',
        title: 'Medication archived',
        description: `${deletingMed.name} removed from active schedule (history preserved).`,
      })
      setDeletingMed(null)
      clearDashboardCache(email)
      void fetchDashboardOutcome(email, { force: true })
      await loadMedications('refresh')
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Delete failed',
        description: getApiErrorMessage(err, 'Could not remove medication.'),
      })
    } finally {
      setIsDeleting(false)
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

  return (
    <div className="space-y-6">
      {/* Header */}
      <PageHeader
        eyebrow="Health & Adherence"
        title="Medication Reminders"
        description="Daily prescription schedule, taken/skip logging, and dosage adherence tracking."
        actions={
          <>
            <Button
              variant="outline"
              isLoading={isRefreshing}
              onClick={() => void loadMedications('refresh')}
              leftIcon={<RefreshCw className="h-4 w-4" />}
            >
              Refresh
            </Button>
            <Link to="/medications/history">
              <Button variant="outline" leftIcon={<History className="h-4 w-4" />}>
                Dose History
              </Button>
            </Link>
            <Link to="/medications/new">
              <Button variant="primary" leftIcon={<Plus className="h-4 w-4" />}>
                Add Medication
              </Button>
            </Link>
          </>
        }
      />

      {error && <AlertBanner variant="error" message={error} />}

      {/* Date Strip, Global Reminder Pref & Adherence Bar */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <Card padding="md" className="lg:col-span-8">
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-2 text-xs font-bold text-[#1E293B]">
              <Calendar className="h-4 w-4 text-[#2563EB]" />
              <span>Select Day · {selectedDate}</span>
            </div>
            <div className="text-xs font-semibold text-[#0F766E]">
              {adherenceSummary.taken}/{adherenceSummary.total} taken ({adherenceSummary.percent}%)
            </div>
          </div>

          <div className="mt-3 flex gap-2 overflow-x-auto pb-1 sm:grid sm:grid-cols-7 sm:overflow-visible sm:pb-0">
            {dateStrip.map((item) => {
              const active = item.iso === selectedDate
              return (
                <button
                  key={item.iso}
                  type="button"
                  onClick={() => setSelectedDate(item.iso)}
                  className={cn(
                    'flex min-w-[52px] flex-1 cursor-pointer flex-col items-center rounded-xl border py-2 text-xs transition-all sm:min-w-0',
                    active
                      ? 'border-[#2563EB] bg-[#2563EB] text-white shadow-xs'
                      : 'border-[#E2ECF6] bg-[#F8FBFF] text-[#475569] hover:border-[#CBD5E1] hover:bg-white',
                  )}
                >
                  <span className="text-[10px] font-semibold uppercase opacity-80">
                    {item.weekdayShort}
                  </span>
                  <span className="mt-0.5 text-sm font-bold">{item.dayNum}</span>
                </button>
              )
            })}
          </div>

          <div className="mt-4 h-2 w-full overflow-hidden rounded-full bg-[#EBF3FE]">
            <div
              className="h-full rounded-full bg-[#0D9488] transition-all duration-300"
              style={{ width: `${adherenceSummary.percent}%` }}
            />
          </div>
        </Card>

        <Card padding="md" className="flex flex-col justify-between gap-4 lg:col-span-4">
          <div className="flex items-start gap-2.5">
            <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-[#CCFBF1] text-[#0F766E]">
              <Bell className="h-4 w-4" />
            </div>
            <div>
              <div className="text-sm font-bold text-[#1E293B]">Reminder Alerts</div>
              <p className="text-xs text-[#64748B]">
                Synced with MySQL reminder preferences.
              </p>
            </div>
          </div>

          <ToggleSwitch
            checked={remindersEnabled}
            disabled={isSavingPrefs}
            onChange={(val) => void handleTogglePrefs(val)}
            label="Enable schedule reminders"
          />
        </Card>
      </div>

      {/* Search & Medications List */}
      <Card padding="md">
        <CardHeader
          eyebrow="Active Prescriptions"
          title="Scheduled Medications"
          subtitle={`${medications.length} active medication(s)`}
          action={
            <div className="w-full sm:w-64">
              <Input
                placeholder="Search medication or dosage..."
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                leftIcon={<Search className="h-4 w-4" />}
              />
            </div>
          }
        />

        {filteredMedications.length === 0 ? (
          <div className="mt-4 rounded-xl border border-dashed border-[#D6E4F0] bg-[#F8FBFF]">
            <EmptyState
              icon={<Pill className="h-5 w-5" />}
              title={medications.length === 0 ? 'No medications scheduled' : 'No matches found'}
              description={
                medications.length === 0
                  ? 'Add daily prescriptions or supplements to track doses and reminders.'
                  : 'Try another search keyword.'
              }
              action={
                <Link to="/medications/new">
                  <Button size="sm">Add Medication</Button>
                </Link>
              }
            />
          </div>
        ) : (
          <div className="mt-4 space-y-3">
            {filteredMedications.map((med) => {
              const { status, actualTime } = doseStatusForMed(med)
              return (
                <div
                  key={med.id}
                  className="flex flex-col justify-between gap-4 rounded-2xl border border-[#E2ECF6] bg-white p-4 sm:flex-row sm:items-center"
                >
                  <div className="flex min-w-0 items-start gap-3.5">
                    <div
                      className={cn(
                        'flex h-11 w-11 shrink-0 items-center justify-center rounded-xl',
                        status === 'TAKEN'
                          ? 'bg-[#DCFCE7] text-[#15803D]'
                          : 'bg-[#EBF3FE] text-[#2563EB]',
                      )}
                    >
                      <Pill className="h-5 w-5" />
                    </div>

                    <div className="min-w-0 space-y-1">
                      <div className="flex flex-wrap items-center gap-2">
                        <span className="text-sm font-bold text-[#1E293B]">{med.name}</span>
                        <Badge variant={getDoseBadgeVariant(status)}>{status}</Badge>
                        <Badge variant="neutral">{med.frequency || 'DAILY'}</Badge>
                      </div>
                      <div className="flex flex-wrap items-center gap-3 text-xs text-[#475569]">
                        <span className="font-semibold">
                          {med.dosage || 'Dose'} · {med.tablet_count || '1 tablet'}
                        </span>
                        <span className="inline-flex items-center gap-1 text-[#0F766E]">
                          <Clock className="h-3.5 w-3.5" />
                          <span>{med.scheduled_time || med.time}</span>
                        </span>
                        {actualTime && <span>Logged at {actualTime}</span>}
                      </div>
                      {(med.instructions || med.notes) && (
                        <p className="text-xs text-[#64748B]">
                          {med.instructions}
                          {med.instructions && med.notes ? ' · ' : ''}
                          {med.notes}
                        </p>
                      )}
                    </div>
                  </div>

                  <div className="flex flex-wrap items-center gap-2 sm:shrink-0">
                    <Button
                      size="sm"
                      variant={status === 'TAKEN' ? 'outline' : 'teal'}
                      isLoading={busyDoseKey === `${med.id}-TAKEN` || busyDoseKey === `${med.id}-PENDING`}
                      onClick={() =>
                        void handleDoseStatus(med, status === 'TAKEN' ? 'PENDING' : 'TAKEN')
                      }
                      leftIcon={<CheckCircle2 className="h-3.5 w-3.5" />}
                    >
                      {status === 'TAKEN' ? 'Undo Taken' : 'Mark Taken'}
                    </Button>

                    {status !== 'TAKEN' && status !== 'SKIPPED' && (
                      <Button
                        size="sm"
                        variant="outline"
                        isLoading={busyDoseKey === `${med.id}-SKIPPED`}
                        onClick={() => void handleDoseStatus(med, 'SKIPPED')}
                        leftIcon={<SkipForward className="h-3.5 w-3.5" />}
                      >
                        Skip
                      </Button>
                    )}

                    <Link to={`/medications/${med.id}/edit`}>
                      <Button size="sm" variant="ghost" leftIcon={<Edit3 className="h-3.5 w-3.5" />}>
                        Edit
                      </Button>
                    </Link>

                    <button
                      type="button"
                      onClick={() => setDeletingMed(med)}
                      className="cursor-pointer rounded-lg p-1.5 text-[#64748B] hover:bg-[#FEF2F2] hover:text-[#DC2626]"
                      aria-label={`Delete ${med.name}`}
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  </div>
                </div>
              )
            })}
          </div>
        )}
      </Card>

      <ConfirmDialog
        open={Boolean(deletingMed)}
        onClose={() => setDeletingMed(null)}
        onConfirm={() => void handleDelete()}
        title="Remove Medication"
        description={`Remove "${deletingMed?.name ?? ''}" from your active medication schedule? Past dose history logs are kept safely.`}
        confirmLabel="Remove"
        variant="danger"
        isLoading={isDeleting}
      />
    </div>
  )
}

