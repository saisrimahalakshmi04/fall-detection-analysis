import { Activity, Edit3, HeartPulse, RefreshCw, Scale, Watch } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  CardHeader,
  CardSkeleton,
  Input,
  PageHeader,
  Select,
  StatCard,
} from '../../components'
import { EditVitalsDialog } from '../../components/dashboard'
import { useDashboardData, useToast } from '../../hooks'
import { profileService } from '../../services'
import { getApiErrorMessage } from '../../utils'

export function VitalSignsPage() {
  const { showToast } = useToast()
  const {
    user,
    dataset,
    isLoading,
    isRefreshing,
    failedSources,
    refresh,
    updateVitals,
  } = useDashboardData()

  const [showVitalsModal, setShowVitalsModal] = useState(false)

  // Optional body metrics synced via /api/profile/profile_add.php
  const [age, setAge] = useState('')
  const [gender, setGender] = useState(dataset.profile?.gender || 'Female')
  const [heightCm, setHeightCm] = useState('')
  const [weightKg, setWeightKg] = useState('')
  const [isSavingMetrics, setIsSavingMetrics] = useState(false)
  const [metricsError, setMetricsError] = useState<string | null>(null)

  const vitals = dataset.vitals

  const handleSaveBodyMetrics = async (e: FormEvent) => {
    e.preventDefault()
    if (!user?.email || isSavingMetrics) return

    const ageNum = Number(age)
    const heightNum = Number(heightCm)
    const weightNum = Number(weightKg)

    if (!Number.isFinite(ageNum) || ageNum < 1 || ageNum > 120) {
      setMetricsError('Enter a valid age between 1 and 120.')
      return
    }
    if (!Number.isFinite(heightNum) || heightNum < 50 || heightNum > 250) {
      setMetricsError('Enter height in centimeters (50 – 250 cm).')
      return
    }
    if (!Number.isFinite(weightNum) || weightNum < 15 || weightNum > 300) {
      setMetricsError('Enter weight in kilograms (15 – 300 kg).')
      return
    }

    setMetricsError(null)
    setIsSavingMetrics(true)
    try {
      await profileService.addHealthMetrics({
        email: user.email,
        age: Math.round(ageNum),
        gender,
        height: heightNum,
        weight: weightNum,
      })
      showToast({
        variant: 'success',
        title: 'Health metrics saved',
        description: 'Age, gender, height, and weight synced via profile_add.php.',
      })
      await refresh()
    } catch (err) {
      setMetricsError(getApiErrorMessage(err, 'Failed to save health metrics.'))
    } finally {
      setIsSavingMetrics(false)
    }
  }

  if (isLoading) {
    return (
      <div className="space-y-6">
        <CardSkeleton lines={2} />
        <CardSkeleton lines={5} />
      </div>
    )
  }

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Health Metrics"
        title="Vital Signs & Wearable Readings"
        description="Live heart rate, SpO2 saturation, connected device info, and baseline clinical metrics."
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
            <Button
              variant="primary"
              onClick={() => setShowVitalsModal(true)}
              leftIcon={<Edit3 className="h-4 w-4" />}
            >
              Update Vitals
            </Button>
          </>
        }
      />

      {failedSources.length > 0 && <AlertBanner variant="warning" message={failedSources[0]} />}

      <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
        <StatCard
          label="Heart Rate"
          value={vitals?.heart_rate || '—'}
          unit={vitals?.heart_rate ? 'bpm' : undefined}
          helper={vitals?.heart_rate_status || 'Latest wearable value'}
          icon={<HeartPulse className="h-5 w-5" />}
          badge={<Badge variant="teal">{vitals?.heart_rate_time || 'Synced'}</Badge>}
          accent="teal"
          onClick={() => setShowVitalsModal(true)}
        />

        <StatCard
          label="Blood Oxygen (SpO2)"
          value={vitals?.blood_oxygen || '—'}
          unit={vitals?.blood_oxygen ? '%' : undefined}
          helper={vitals?.blood_oxygen_status || 'Oxygen saturation'}
          icon={<Activity className="h-5 w-5" />}
          badge={<Badge variant="info">SpO2</Badge>}
          accent="blue"
          onClick={() => setShowVitalsModal(true)}
        />

        <StatCard
          label="Connected Device"
          value={vitals?.connected_device || 'Not linked'}
          helper={`Monitoring ${(vitals?.monitoring_active ?? 1) === 1 ? 'Active' : 'Paused'}`}
          icon={<Watch className="h-5 w-5" />}
          badge={
            <Badge variant={(vitals?.monitoring_active ?? 1) === 1 ? 'safe' : 'warning'}>
              {(vitals?.monitoring_active ?? 1) === 1 ? 'Active' : 'Paused'}
            </Badge>
          }
          accent="amber"
          onClick={() => setShowVitalsModal(true)}
        />
      </div>

      <Card padding="md" className="max-w-2xl">
        <CardHeader
          eyebrow="Clinical Baseline"
          title="Update Physical Health Metrics"
          subtitle="Saved to users table via /api/profile/profile_add.php"
          action={<Scale className="h-5 w-5 text-[#2563EB]" />}
        />

        <form onSubmit={handleSaveBodyMetrics} className="mt-4 space-y-4">
          {metricsError && <AlertBanner variant="error" message={metricsError} />}

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <Input
              label="Age (years)"
              type="number"
              min={1}
              max={120}
              placeholder="68"
              value={age}
              onChange={(e) => setAge(e.target.value)}
              disabled={isSavingMetrics}
              required
            />
            <Select
              label="Gender"
              value={gender}
              onChange={(e) => setGender(e.target.value)}
              options={[
                { value: 'Female', label: 'Female' },
                { value: 'Male', label: 'Male' },
                { value: 'Other', label: 'Other' },
              ]}
              disabled={isSavingMetrics}
            />
          </div>

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <Input
              label="Height (cm)"
              type="number"
              step="0.1"
              placeholder="165"
              value={heightCm}
              onChange={(e) => setHeightCm(e.target.value)}
              disabled={isSavingMetrics}
              required
            />
            <Input
              label="Weight (kg)"
              type="number"
              step="0.1"
              placeholder="62"
              value={weightKg}
              onChange={(e) => setWeightKg(e.target.value)}
              disabled={isSavingMetrics}
              required
            />
          </div>

          <Button type="submit" isLoading={isSavingMetrics}>
            Save Baseline Metrics
          </Button>
        </form>
      </Card>

      <EditVitalsDialog
        open={showVitalsModal}
        vitals={vitals}
        onClose={() => setShowVitalsModal(false)}
        onSave={updateVitals}
      />
    </div>
  )
}

