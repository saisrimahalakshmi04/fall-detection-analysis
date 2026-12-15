import { MapPin, ShieldAlert } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { AlertBanner, Badge, Button, Dialog, Input, Select, Textarea } from '..'
import type {
  DashboardUpdatePayload,
  DashboardVitalsDto,
  SendSosResponse,
} from '../../types/backend.types'
import { getApiErrorMessage } from '../../utils'

const SAFETY_STATUS_OPTIONS = [
  { value: 'Safe', label: 'Safe' },
  { value: 'Needs Check-in', label: 'Needs Check-in' },
  { value: 'Fall Detected', label: 'Fall Detected' },
  { value: 'Monitoring Paused', label: 'Monitoring Paused' },
]

export interface EditSafetyStatusDialogProps {
  open: boolean
  vitals: DashboardVitalsDto | null
  onClose: () => void
  onSave: (payload: Omit<DashboardUpdatePayload, 'email'>) => Promise<void>
}

export function EditSafetyStatusDialog({
  open,
  vitals,
  onClose,
  onSave,
}: EditSafetyStatusDialogProps) {
  if (!open) return null
  return (
    <EditSafetyStatusDialogContent vitals={vitals} onClose={onClose} onSave={onSave} />
  )
}

function EditSafetyStatusDialogContent({
  vitals,
  onClose,
  onSave,
}: Omit<EditSafetyStatusDialogProps, 'open'>) {
  const [status, setStatus] = useState(vitals?.safety_status || 'Safe')
  const [headline, setHeadline] = useState(vitals?.safety_headline || 'All is well at home.')
  const [subtext, setSubtext] = useState(
    vitals?.safety_subtext || 'Monitoring is active. Your care circle is connected and ready.',
  )
  const [monitoringActive, setMonitoringActive] = useState(
    (vitals?.monitoring_active ?? 1) === 1,
  )
  const [isSaving, setIsSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault()
    if (isSaving) return
    setError(null)
    setIsSaving(true)
    try {
      await onSave({
        safety_status: status.trim() || 'Safe',
        safety_headline: headline.trim() || 'All is well at home.',
        safety_subtext: subtext.trim(),
        monitoring_active: monitoringActive ? 1 : 0,
      })
      onClose()
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to save safety status.'))
    } finally {
      setIsSaving(false)
    }
  }

  return (
    <Dialog
      open
      onClose={onClose}
      title="Update Safety Status"
      subtitle="Changes are saved to your live Safe Fall dashboard in MySQL."
      size="sm"
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        {error && <AlertBanner variant="error" message={error} />}

        <Select
          label="Current status"
          value={status}
          onChange={(e) => setStatus(e.target.value)}
          options={SAFETY_STATUS_OPTIONS}
          disabled={isSaving}
        />

        <Input
          label="Headline"
          value={headline}
          onChange={(e) => setHeadline(e.target.value)}
          placeholder="All is well at home."
          disabled={isSaving}
          required
        />

        <Textarea
          label="Status note"
          rows={3}
          value={subtext}
          onChange={(e) => setSubtext(e.target.value)}
          placeholder="Add context for your caregivers"
          disabled={isSaving}
        />

        <label className="flex cursor-pointer items-center gap-2.5 rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] px-3.5 py-2.5 text-xs font-medium text-[#1E293B]">
          <input
            type="checkbox"
            checked={monitoringActive}
            onChange={(e) => setMonitoringActive(e.target.checked)}
            disabled={isSaving}
            className="h-4 w-4 rounded border-[#CBD5E1] text-[#2563EB]"
          />
          <span>Monitoring active</span>
        </label>

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="outline" onClick={onClose} disabled={isSaving}>
            Cancel
          </Button>
          <Button type="submit" isLoading={isSaving}>
            Save status
          </Button>
        </div>
      </form>
    </Dialog>
  )
}

export interface EditVitalsDialogProps {
  open: boolean
  vitals: DashboardVitalsDto | null
  onClose: () => void
  onSave: (payload: Omit<DashboardUpdatePayload, 'email'>) => Promise<void>
}

export function EditVitalsDialog({ open, vitals, onClose, onSave }: EditVitalsDialogProps) {
  if (!open) return null
  return <EditVitalsDialogContent vitals={vitals} onClose={onClose} onSave={onSave} />
}

function EditVitalsDialogContent({
  vitals,
  onClose,
  onSave,
}: Omit<EditVitalsDialogProps, 'open'>) {
  const [heartRate, setHeartRate] = useState(vitals?.heart_rate || '72')
  const [heartRateStatus, setHeartRateStatus] = useState(
    vitals?.heart_rate_status || 'Within your usual range',
  )
  const [bloodOxygen, setBloodOxygen] = useState(vitals?.blood_oxygen || '98')
  const [bloodOxygenStatus, setBloodOxygenStatus] = useState(
    vitals?.blood_oxygen_status || 'Updated just now',
  )
  const [device, setDevice] = useState(vitals?.connected_device || 'Smart Watch Series 9')
  const [isSaving, setIsSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault()
    if (isSaving) return
    const hrNum = Number(heartRate)
    const spo2Num = Number(bloodOxygen)
    if (!Number.isFinite(hrNum) || hrNum < 30 || hrNum > 220) {
      setError('Enter a valid heart rate between 30 and 220 bpm.')
      return
    }
    if (!Number.isFinite(spo2Num) || spo2Num < 50 || spo2Num > 100) {
      setError('Enter a valid blood oxygen (SpO2) value between 50% and 100%.')
      return
    }

    setError(null)
    setIsSaving(true)
    try {
      await onSave({
        heart_rate: String(Math.round(hrNum)),
        heart_rate_status: heartRateStatus.trim() || 'Recorded manually',
        heart_rate_time: 'Just now',
        blood_oxygen: String(Math.round(spo2Num)),
        blood_oxygen_status: bloodOxygenStatus.trim() || 'Recorded manually',
        connected_device: device.trim() || 'Smart Watch Series 9',
      })
      onClose()
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to update vital readings.'))
    } finally {
      setIsSaving(false)
    }
  }

  return (
    <Dialog
      open
      onClose={onClose}
      title="Update Vital Readings"
      subtitle="Update latest heart rate, SpO2, and wearable device name in MySQL."
      size="sm"
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        {error && <AlertBanner variant="error" message={error} />}

        <div className="grid grid-cols-2 gap-3">
          <Input
            label="Heart rate (bpm)"
            type="number"
            min={30}
            max={220}
            value={heartRate}
            onChange={(e) => setHeartRate(e.target.value)}
            disabled={isSaving}
            required
          />
          <Input
            label="SpO2 (%)"
            type="number"
            min={50}
            max={100}
            value={bloodOxygen}
            onChange={(e) => setBloodOxygen(e.target.value)}
            disabled={isSaving}
            required
          />
        </div>

        <Input
          label="Heart rate note"
          value={heartRateStatus}
          onChange={(e) => setHeartRateStatus(e.target.value)}
          disabled={isSaving}
        />

        <Input
          label="Blood oxygen note"
          value={bloodOxygenStatus}
          onChange={(e) => setBloodOxygenStatus(e.target.value)}
          disabled={isSaving}
        />

        <Input
          label="Connected wearable / sensor"
          value={device}
          onChange={(e) => setDevice(e.target.value)}
          disabled={isSaving}
        />

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="outline" onClick={onClose} disabled={isSaving}>
            Cancel
          </Button>
          <Button type="submit" isLoading={isSaving}>
            Save vitals
          </Button>
        </div>
      </form>
    </Dialog>
  )
}

export interface SosConfirmDialogProps {
  open: boolean
  contactsCount: number
  primaryPhone: string | null
  cooldownSeconds: number
  onClose: () => void
  onSendSos: (params: {
    message?: string
    latitude?: number | null
    longitude?: number | null
    locationText?: string
  }) => Promise<SendSosResponse | null>
}

export function SosConfirmDialog({
  open,
  contactsCount,
  primaryPhone,
  cooldownSeconds,
  onClose,
  onSendSos,
}: SosConfirmDialogProps) {
  const [message, setMessage] = useState('Emergency SOS triggered from Safe Fall web dashboard.')
  const [includeLocation, setIncludeLocation] = useState(true)
  const [isSending, setIsSending] = useState(false)
  const [result, setResult] = useState<SendSosResponse | null>(null)
  const [error, setError] = useState<string | null>(null)

  const handleDispatch = async () => {
    if (isSending || cooldownSeconds > 0) return
    setError(null)
    setIsSending(true)

    let latitude: number | null = null
    let longitude: number | null = null
    let locationText = 'Web Dashboard'

    if (includeLocation && typeof navigator !== 'undefined' && navigator.geolocation) {
      try {
        const position = await new Promise<GeolocationPosition>((resolve, reject) => {
          navigator.geolocation.getCurrentPosition(resolve, reject, { timeout: 3500 })
        })
        latitude = position.coords.latitude
        longitude = position.coords.longitude
        locationText = `Lat ${latitude.toFixed(5)}, Lng ${longitude.toFixed(5)}`
      } catch {
        // Optional browser location declined or unavailable
      }
    }

    try {
      const response = await onSendSos({
        message: message.trim(),
        latitude,
        longitude,
        locationText,
      })
      setResult(response)
    } catch (err) {
      setError(getApiErrorMessage(err, 'Unable to send SOS alert.'))
    } finally {
      setIsSending(false)
    }
  }

  return (
    <Dialog
      open={open}
      onClose={() => {
        setResult(null)
        setError(null)
        onClose()
      }}
      title="SOS Emergency Alert"
      subtitle="Dispatch an immediate emergency notification to your saved contacts."
      size="sm"
    >
      <div className="space-y-4">
        {error && <AlertBanner variant="error" message={error} />}

        {result ? (
          <div className="space-y-3">
            <AlertBanner
              variant={result.success ? 'success' : 'warning'}
              title={`Delivery status: ${result.delivery_status}`}
              message={result.message}
            />
            {typeof result.total_contacts === 'number' && (
              <div className="flex flex-wrap gap-2 text-xs">
                <Badge variant="info">Contacts targeted: {result.total_contacts}</Badge>
                <Badge variant="safe">Delivered: {result.delivered_count ?? 0}</Badge>
              </div>
            )}
            <div className="flex justify-end gap-2 pt-2">
              <Link to="/sos-confirmation">
                <Button variant="outline" size="sm">
                  View SOS log
                </Button>
              </Link>
              <Button size="sm" onClick={onClose}>
                Done
              </Button>
            </div>
          </div>
        ) : (
          <>
            {contactsCount === 0 ? (
              <AlertBanner
                variant="warning"
                title="No emergency contacts saved"
                message={
                  <span>
                    Add at least one family or caregiver contact first so SMS/call alerts reach them.{' '}
                    <Link to="/contacts" className="font-bold underline">
                      Manage contacts
                    </Link>
                  </span>
                }
              />
            ) : (
              <div className="flex items-start gap-3 rounded-xl border border-[#FECACA] bg-[#FEF2F2] p-3.5 text-xs text-[#991B1B]">
                <ShieldAlert className="mt-0.5 h-4 w-4 shrink-0 text-[#DC2626]" />
                <div>
                  <div className="font-bold">
                    Will notify {contactsCount} emergency contact{contactsCount > 1 ? 's' : ''}
                  </div>
                  {primaryPhone && (
                    <div className="mt-0.5 text-[#B91C1C]">Primary number: {primaryPhone}</div>
                  )}
                </div>
              </div>
            )}

            <Textarea
              label="Alert message"
              rows={2}
              value={message}
              onChange={(e) => setMessage(e.target.value)}
              disabled={isSending}
            />

            <label className="flex cursor-pointer items-center gap-2 text-xs text-[#475569]">
              <input
                type="checkbox"
                checked={includeLocation}
                onChange={(e) => setIncludeLocation(e.target.checked)}
                disabled={isSending}
                className="h-4 w-4 rounded border-[#CBD5E1] text-[#2563EB]"
              />
              <MapPin className="h-3.5 w-3.5 text-[#2563EB]" />
              <span>Attach browser coordinates if permission is granted</span>
            </label>

            <div className="flex justify-end gap-2 pt-2">
              <Button type="button" variant="outline" onClick={onClose} disabled={isSending}>
                Cancel
              </Button>
              <Button
                type="button"
                variant="danger"
                isLoading={isSending}
                disabled={cooldownSeconds > 0}
                onClick={handleDispatch}
              >
                {cooldownSeconds > 0 ? `Cooldown (${cooldownSeconds}s)` : 'Send SOS Now'}
              </Button>
            </div>
          </>
        )}
      </div>
    </Dialog>
  )
}
