import { Camera, CheckCircle2, Cpu, Laptop, Plus, RefreshCw, Watch } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  CardHeader,
  CardSkeleton,
  EmptyState,
  Input,
  PageHeader,
  Select,
} from '../../components'
import { useDashboardData, useToast } from '../../hooks'
import { authService } from '../../services'
import { getApiErrorMessage, getWebDeviceId } from '../../utils'

export function DevicesPage() {
  const { showToast } = useToast()
  const { user, dataset, isLoading, isRefreshing, failedSources, refresh, updateVitals } =
    useDashboardData()

  const [deviceName, setDeviceName] = useState(
    dataset.vitals?.connected_device || 'Smart Watch Series 9',
  )
  const [deviceType, setDeviceType] = useState('Wearable')
  const [isRegistering, setIsRegistering] = useState(false)
  const [lastRegisteredId, setLastRegisteredId] = useState<string | null>(null)

  const handleRegisterDevice = async (e: FormEvent) => {
    e.preventDefault()
    if (!user?.email || isRegistering) return
    setIsRegistering(true)
    const deviceId = `${getWebDeviceId()}-${deviceType.toLowerCase()}`
    try {
      const res = await authService.registerDevice({
        email: user.email,
        device_id: deviceId,
        device_name: deviceName.trim() || 'Safe Fall Device',
        device_type: deviceType,
      })
      if (deviceType === 'Wearable') {
        await updateVitals({ connected_device: deviceName.trim() || 'Smart Watch Series 9' })
      }
      setLastRegisteredId(res.device_id || deviceId)
      showToast({
        variant: 'success',
        title: 'Device registered',
        description: `${deviceName.trim()} synced in user_devices.`,
      })
    } catch (err) {
      showToast({
        variant: 'error',
        title: 'Registration failed',
        description: getApiErrorMessage(err, 'Could not register monitoring device.'),
      })
    } finally {
      setIsRegistering(false)
    }
  }

  if (isLoading) {
    return <CardSkeleton lines={6} />
  }

  const aiOnline = Boolean(dataset.cctvServiceStatus?.service_online)

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Hardware & Stations"
        title="Connected Devices"
        description="Manage your wearable monitor, browser session registration, and CCTV camera stations."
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
            <Link to="/monitoring">
              <Button variant="primary" leftIcon={<Camera className="h-4 w-4" />}>
                Manage CCTV Cameras
              </Button>
            </Link>
          </>
        }
      />

      {failedSources.length > 0 && <AlertBanner variant="warning" message={failedSources[0]} />}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* Wearable & Web Registration */}
        <Card padding="md" className="lg:col-span-6">
          <CardHeader
            eyebrow="Wearable & Web Session"
            title="Primary Monitoring Device"
            subtitle="Registered in dashboard_vitals & user_devices"
            action={<Watch className="h-5 w-5 text-[#2563EB]" />}
          />

          <div className="mt-4 rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] p-4 text-xs">
            <div className="flex items-center justify-between">
              <span className="font-bold text-[#1E293B]">
                {dataset.vitals?.connected_device || 'Not linked'}
              </span>
              <Badge variant={(dataset.vitals?.monitoring_active ?? 1) === 1 ? 'safe' : 'warning'}>
                {(dataset.vitals?.monitoring_active ?? 1) === 1 ? 'Active' : 'Paused'}
              </Badge>
            </div>
            <div className="mt-1 text-[#64748B]">
              Browser ID: <span className="font-mono">{getWebDeviceId()}</span>
            </div>
          </div>

          {lastRegisteredId && (
            <AlertBanner
              variant="success"
              className="mt-3"
              title="Device token updated"
              message={`Registered device ID: ${lastRegisteredId}`}
            />
          )}

          <form onSubmit={handleRegisterDevice} className="mt-4 space-y-3.5">
            <Input
              label="Device display name"
              value={deviceName}
              onChange={(e) => setDeviceName(e.target.value)}
              disabled={isRegistering}
              required
            />
            <Select
              label="Device category"
              value={deviceType}
              onChange={(e) => setDeviceType(e.target.value)}
              options={[
                { value: 'Wearable', label: 'Wearable Watch / Fall Band' },
                { value: 'Web', label: 'Web Browser Portal' },
                { value: 'Home Sensor', label: 'Radar / Room Sensor' },
              ]}
              disabled={isRegistering}
            />
            <Button
              type="submit"
              isLoading={isRegistering}
              leftIcon={<Plus className="h-4 w-4" />}
            >
              Register / Update Device
            </Button>
          </form>
        </Card>

        {/* CCTV Cameras List */}
        <Card padding="md" className="lg:col-span-6">
          <CardHeader
            eyebrow="CCTV Stations"
            title="Configured Room Cameras"
            subtitle="Managed through /api/cctv/cameras_list.php"
            action={
              <Badge variant={aiOnline ? 'safe' : 'warning'}>
                {aiOnline ? 'AI Daemon Online' : 'AI Daemon Offline'}
              </Badge>
            }
          />

          {dataset.cameras.length === 0 ? (
            <div className="mt-4 rounded-xl border border-dashed border-[#D6E4F0] bg-[#F8FBFF]">
              <EmptyState
                icon={<Camera className="h-5 w-5" />}
                title="No CCTV stations configured"
                description="Add IP/RTSP cameras inside Live CCTV & AI Monitoring."
                action={
                  <Link to="/monitoring">
                    <Button size="sm">Add Camera</Button>
                  </Link>
                }
              />
            </div>
          ) : (
            <div className="mt-4 space-y-2.5">
              {dataset.cameras.map((cam) => {
                const connected = (cam.connection_status || '').toUpperCase() === 'CONNECTED'
                return (
                  <div
                    key={cam.id}
                    className="flex items-center justify-between gap-3 rounded-xl border border-[#E2ECF6] bg-[#F8FBFF] px-3.5 py-3 text-xs"
                  >
                    <div className="flex min-w-0 items-center gap-2.5">
                      <Cpu className="h-4 w-4 shrink-0 text-[#2563EB]" />
                      <div className="min-w-0">
                        <div className="truncate font-bold text-[#1E293B]">{cam.camera_name}</div>
                        <div className="truncate text-[#64748B]">
                          {cam.room_name} · {cam.ip_address || cam.stream_type}
                        </div>
                      </div>
                    </div>
                    <Badge variant={connected ? 'safe' : 'neutral'}>
                      {cam.connection_status || 'DISCONNECTED'}
                    </Badge>
                  </div>
                )
              })}

              <div className="flex items-center justify-between pt-2 text-xs text-[#64748B]">
                <span className="inline-flex items-center gap-1.5">
                  <Laptop className="h-3.5 w-3.5 text-[#0F766E]" />
                  <CheckCircle2 className="h-3.5 w-3.5 text-[#16A34A]" />
                  <span>Web browser session linked</span>
                </span>
                <Link to="/monitoring" className="font-semibold text-[#2563EB]">
                  Configure →
                </Link>
              </div>
            </div>
          )}
        </Card>
      </div>
    </div>
  )
}

