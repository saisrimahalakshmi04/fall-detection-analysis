import { ArrowRight, CheckCircle2, Cpu, Laptop, Radio, Watch } from 'lucide-react'
import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { AlertBanner, Badge, Button, Card } from '../../components'
import { useAuth, useToast } from '../../hooks'
import { AuthLayout } from '../../layouts'
import { authService } from '../../services'
import { cn, getApiErrorMessage, getRoleHomeRoute, getWebDeviceId } from '../../utils'

interface DeviceChoice {
  id: string
  name: string
  type: string
  subtitle: string
  icon: typeof Laptop
}

const DEVICE_CHOICES: DeviceChoice[] = [
  {
    id: 'web-browser',
    name: 'Safe Fall Web Portal',
    type: 'Web',
    subtitle: 'Register this browser session for live caregiver & patient monitoring alerts.',
    icon: Laptop,
  },
  {
    id: 'watch-s1',
    name: 'FallGuard Smart Band S1',
    type: 'Wearable',
    subtitle: 'Continuous heart-rate, movement velocity, and SOS fall wrist telemetry.',
    icon: Watch,
  },
  {
    id: 'radar-pod',
    name: 'FallGuard Home Radar Pod',
    type: 'Home Sensor',
    subtitle: 'Privacy-preserving room radar & CCTV camera station companion.',
    icon: Radio,
  },
]

export function ConnectDevicePage() {
  const navigate = useNavigate()
  const { user } = useAuth()
  const { showToast } = useToast()

  const [selectedIds, setSelectedIds] = useState<string[]>(['web-browser'])
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)

  const homeRoute = getRoleHomeRoute(user?.role)

  const toggleChoice = (id: string) => {
    setSelectedIds((prev) =>
      prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id],
    )
  }

  const handleConnect = async () => {
    if (isSubmitting || !user) return
    if (selectedIds.length === 0) {
      navigate(homeRoute, { replace: true })
      return
    }

    setIsSubmitting(true)
    setFormError(null)

    try {
      const baseDeviceId = getWebDeviceId()
      const selectedDevices = DEVICE_CHOICES.filter((choice) => selectedIds.includes(choice.id))

      await Promise.all(
        selectedDevices.map((device) =>
          authService.registerDevice({
            email: user.email,
            device_id: device.id === 'web-browser' ? baseDeviceId : `${baseDeviceId}-${device.id}`,
            device_name: device.name,
            device_type: device.type,
          }),
        ),
      )

      showToast({
        variant: 'success',
        title: 'Monitoring connected',
        description: `${selectedDevices.length} device${selectedDevices.length > 1 ? 's' : ''} registered to your Safe Fall account.`,
      })
      navigate(homeRoute, { replace: true })
    } catch (err) {
      setFormError(
        getApiErrorMessage(err, 'Could not register the selected monitoring device.'),
      )
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <AuthLayout>
      <Card padding="lg" className="shadow-(--shadow-sf-elevated)">
        <div className="mb-5">
          <div className="flex items-center justify-between gap-2">
            <Badge variant="teal">STEP 2 OF 2 · DEVICES</Badge>
            <button
              type="button"
              onClick={() => navigate(homeRoute, { replace: true })}
              className="cursor-pointer text-xs font-semibold text-[#64748B] hover:text-[#1E293B]"
            >
              Skip to workspace
            </button>
          </div>
          <div className="mt-2 h-1.5 w-full overflow-hidden rounded-full bg-[#E2ECF6]">
            <div className="h-full w-full rounded-full bg-[#0D9488]" />
          </div>

          <h1 className="mt-4 text-2xl font-bold tracking-tight text-[#1E293B]">
            Connect monitoring devices
          </h1>
          <p className="mt-1 text-sm text-[#64748B]">
            Select the devices you want registered in your Safe Fall monitoring profile.
          </p>
        </div>

        {formError && (
          <AlertBanner
            variant="error"
            title="Device registration failed"
            message={formError}
            onDismiss={() => setFormError(null)}
            className="mb-4"
          />
        )}

        <div className="space-y-3">
          {DEVICE_CHOICES.map((device) => {
            const Icon = device.icon
            const selected = selectedIds.includes(device.id)
            return (
              <button
                key={device.id}
                type="button"
                onClick={() => toggleChoice(device.id)}
                disabled={isSubmitting}
                className={cn(
                  'flex w-full cursor-pointer items-start gap-3.5 rounded-2xl border p-4 text-left transition-all duration-150',
                  selected
                    ? 'border-[#2563EB] bg-[#EBF3FE]/60 ring-2 ring-[#2563EB]/15'
                    : 'border-[#E2ECF6] bg-white hover:border-[#CBD5E1] hover:bg-[#F8FBFF]',
                )}
              >
                <div
                  className={cn(
                    'flex h-10 w-10 shrink-0 items-center justify-center rounded-xl',
                    selected ? 'bg-[#2563EB] text-white' : 'bg-[#EBF3FE] text-[#2563EB]',
                  )}
                >
                  <Icon className="h-5 w-5" aria-hidden="true" />
                </div>

                <div className="min-w-0 flex-1">
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-sm font-bold text-[#1E293B]">{device.name}</span>
                    {selected ? (
                      <CheckCircle2 className="h-4 w-4 shrink-0 text-[#2563EB]" />
                    ) : (
                      <Cpu className="h-4 w-4 shrink-0 text-[#94A3B8]" />
                    )}
                  </div>
                  <p className="mt-1 text-xs leading-relaxed text-[#64748B]">{device.subtitle}</p>
                </div>
              </button>
            )
          })}
        </div>

        <div className="mt-6 space-y-2.5">
          <Button
            type="button"
            size="lg"
            fullWidth
            isLoading={isSubmitting}
            onClick={handleConnect}
            rightIcon={<ArrowRight className="h-4 w-4" />}
          >
            {selectedIds.length > 0 ? 'Connect & enter workspace' : 'Continue to workspace'}
          </Button>
        </div>
      </Card>
    </AuthLayout>
  )
}
