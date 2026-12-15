import { ArrowLeft, Pill, Save } from 'lucide-react'
import { useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import {
  AlertBanner,
  Button,
  Card,
  CardHeader,
  CardSkeleton,
  Input,
  PageHeader,
  Select,
  Textarea,
  ToggleSwitch,
} from '../../components'
import { clearDashboardCache, fetchDashboardOutcome, getTodayIsoDate, useAuth, useToast } from '../../hooks'
import { medicationService } from '../../services'
import type { MedicationDto, MedicationFrequency } from '../../types/backend.types'
import { cn, getApiErrorMessage } from '../../utils'

const WEEKDAYS = [
  { key: '1', label: 'Mon' },
  { key: '2', label: 'Tue' },
  { key: '3', label: 'Wed' },
  { key: '4', label: 'Thu' },
  { key: '5', label: 'Fri' },
  { key: '6', label: 'Sat' },
  { key: '7', label: 'Sun' },
]

export function MedicationFormPage() {
  const navigate = useNavigate()
  const { id } = useParams<{ id?: string }>()
  const isEditing = Boolean(id)

  const { user } = useAuth()
  const { showToast } = useToast()
  const email = user?.email?.trim() ?? ''

  const [existingMed, setExistingMed] = useState<MedicationDto | null>(null)
  const [isLoading, setIsLoading] = useState<boolean>(() => Boolean(isEditing && email))
  const [loadError, setLoadError] = useState<string | null>(null)

  const [name, setName] = useState('')
  const [dosage, setDosage] = useState('')
  const [tabletCount, setTabletCount] = useState('1 tablet')
  const [scheduledTime, setScheduledTime] = useState('08:00 AM')
  const [startDate, setStartDate] = useState(() => getTodayIsoDate())
  const [endDate, setEndDate] = useState('')
  const [frequency, setFrequency] = useState<MedicationFrequency>('DAILY')
  const [selectedDays, setSelectedDays] = useState<string[]>(['1', '2', '3', '4', '5', '6', '7'])
  const [instructions, setInstructions] = useState('')
  const [notes, setNotes] = useState('')
  const [reminderEnabled, setReminderEnabled] = useState(true)
  const [isSaving, setIsSaving] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)

  useEffect(() => {
    if (!isEditing || !email || !id) return
    let cancelled = false

    const loadTarget = async () => {
      try {
        const res = await medicationService.listMedications(email)
        if (cancelled) return
        const found = (res.medications ?? []).find((m) => String(m.id) === String(id)) ?? null
        if (!found) {
          setLoadError('Medication record was not found.')
          return
        }
        setExistingMed(found)
        setName(found.name)
        setDosage(found.dosage)
        setTabletCount(found.tablet_count || '1 tablet')
        setScheduledTime(found.scheduled_time || found.time || '08:00 AM')
        setStartDate(found.start_date || getTodayIsoDate())
        setEndDate(found.end_date || '')
        const freq = (found.frequency || 'DAILY').toUpperCase()
        setFrequency(
          freq === 'WEEKLY' || freq === 'SELECTED_DAYS' ? freq : 'DAILY',
        )
        const parsedDays = (found.selected_days || '1,2,3,4,5,6,7')
          .split(',')
          .map((d) => d.trim())
          .filter(Boolean)
        setSelectedDays(parsedDays.length > 0 ? parsedDays : ['1', '2', '3', '4', '5', '6', '7'])
        setInstructions(found.instructions || '')
        setNotes(found.notes || '')
        setReminderEnabled(Boolean(found.reminder_enabled))
      } catch (err) {
        if (!cancelled) {
          setLoadError(getApiErrorMessage(err, 'Failed to load medication details.'))
        }
      } finally {
        if (!cancelled) setIsLoading(false)
      }
    }

    const timer = window.setTimeout(() => {
      void loadTarget()
    }, 0)
    return () => {
      cancelled = true
      window.clearTimeout(timer)
    }
  }, [isEditing, email, id])

  const toggleDay = (dayKey: string) => {
    setSelectedDays((prev) =>
      prev.includes(dayKey) ? prev.filter((k) => k !== dayKey) : [...prev, dayKey].sort(),
    )
  }

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault()
    if (isSaving || !email) return
    if (!name.trim()) {
      setFormError('Medication name is required.')
      return
    }
    if (frequency === 'SELECTED_DAYS' && selectedDays.length === 0) {
      setFormError('Select at least one day of the week.')
      return
    }

    setFormError(null)
    setIsSaving(true)

    const payloadBase = {
      email,
      name: name.trim(),
      dosage: dosage.trim() || 'Standard dose',
      tablet_count: tabletCount.trim() || '1 tablet',
      scheduled_time: scheduledTime.trim() || '08:00 AM',
      start_date: startDate.trim(),
      end_date: endDate.trim(),
      frequency,
      selected_days: selectedDays.join(','),
      instructions: instructions.trim(),
      notes: notes.trim(),
      reminder_enabled: reminderEnabled ? (1 as const) : (0 as const),
    }

    try {
      if (isEditing && existingMed) {
        await medicationService.editMedication({
          ...payloadBase,
          id: existingMed.id,
        })
      } else {
        await medicationService.addMedication(payloadBase)
      }

      clearDashboardCache(email)
      void fetchDashboardOutcome(email, { force: true })
      showToast({
        variant: 'success',
        title: isEditing ? 'Medication updated' : 'Medication added',
        description: `${payloadBase.name} saved to schedule.`,
      })
      navigate('/medications', { replace: true })
    } catch (err) {
      setFormError(getApiErrorMessage(err, 'Unable to save medication schedule.'))
    } finally {
      setIsSaving(false)
    }
  }

  if (isLoading) {
    return <CardSkeleton lines={6} />
  }

  return (
    <div className="mx-auto max-w-2xl space-y-6">
      <PageHeader
        eyebrow="Schedule Editor"
        title={isEditing ? 'Edit Medication' : 'Add Medication'}
        actions={
          <Link to="/medications">
            <Button variant="outline" leftIcon={<ArrowLeft className="h-4 w-4" />}>
              Back to Schedule
            </Button>
          </Link>
        }
      />

      {loadError ? (
        <AlertBanner variant="error" title="Unable to edit" message={loadError} />
      ) : (
        <Card padding="lg">
          <CardHeader
            eyebrow="Prescription Details"
            title={isEditing ? existingMed?.name || 'Update Medication' : 'New Medication Schedule'}
            subtitle="Changes persist directly to /api/medication/medication_save.php"
            action={<Pill className="h-5 w-5 text-[#2563EB]" />}
          />

          <form onSubmit={handleSubmit} className="mt-5 space-y-4">
            {formError && <AlertBanner variant="error" message={formError} />}

            <Input
              label="Medication name"
              placeholder="e.g. Amlodipine"
              value={name}
              onChange={(e) => setName(e.target.value)}
              disabled={isSaving}
              required
            />

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
              <Input
                label="Dosage"
                placeholder="5 mg"
                value={dosage}
                onChange={(e) => setDosage(e.target.value)}
                disabled={isSaving}
              />
              <Input
                label="Tablet / dose count"
                placeholder="1 tablet"
                value={tabletCount}
                onChange={(e) => setTabletCount(e.target.value)}
                disabled={isSaving}
              />
              <Input
                label="Scheduled time"
                placeholder="08:00 AM"
                value={scheduledTime}
                onChange={(e) => setScheduledTime(e.target.value)}
                disabled={isSaving}
              />
            </div>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
              <Select
                label="Frequency"
                value={frequency}
                onChange={(e) => setFrequency(e.target.value as MedicationFrequency)}
                options={[
                  { value: 'DAILY', label: 'Daily' },
                  { value: 'WEEKLY', label: 'Weekly' },
                  { value: 'SELECTED_DAYS', label: 'Selected Days' },
                ]}
                disabled={isSaving}
              />
              <Input
                label="Start date"
                type="date"
                value={startDate}
                onChange={(e) => setStartDate(e.target.value)}
                disabled={isSaving}
              />
              <Input
                label="End date (optional)"
                type="date"
                value={endDate}
                onChange={(e) => setEndDate(e.target.value)}
                disabled={isSaving}
              />
            </div>

            {frequency !== 'DAILY' && (
              <div className="space-y-1.5">
                <span className="block text-xs font-semibold text-[#1E293B]">Active days</span>
                <div className="flex flex-wrap gap-2">
                  {WEEKDAYS.map((day) => {
                    const selected = selectedDays.includes(day.key)
                    return (
                      <button
                        key={day.key}
                        type="button"
                        onClick={() => toggleDay(day.key)}
                        className={cn(
                          'cursor-pointer rounded-xl border px-3 py-1.5 text-xs font-semibold transition-colors',
                          selected
                            ? 'border-[#2563EB] bg-[#2563EB] text-white'
                            : 'border-[#E2ECF6] bg-[#F8FBFF] text-[#475569]',
                        )}
                      >
                        {day.label}
                      </button>
                    )
                  })}
                </div>
              </div>
            )}

            <Input
              label="Meal / intake instructions"
              placeholder="Take after breakfast with water"
              value={instructions}
              onChange={(e) => setInstructions(e.target.value)}
              disabled={isSaving}
            />

            <Textarea
              label="Additional notes (optional)"
              rows={2}
              placeholder="Prescribing doctor or refill notes"
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              disabled={isSaving}
            />

            <div className="rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] px-4 py-3">
              <ToggleSwitch
                checked={reminderEnabled}
                onChange={setReminderEnabled}
                label="Enable reminder for this medication"
                disabled={isSaving}
              />
            </div>

            <div className="flex justify-end gap-2.5 pt-2">
              <Link to="/medications">
                <Button type="button" variant="outline" disabled={isSaving}>
                  Cancel
                </Button>
              </Link>
              <Button type="submit" isLoading={isSaving} leftIcon={<Save className="h-4 w-4" />}>
                {isEditing ? 'Save Changes' : 'Add Medication'}
              </Button>
            </div>
          </form>
        </Card>
      )}
    </div>
  )
}

